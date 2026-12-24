package com.bunny.cryptwave.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.PlayMode
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.RenderSession
import com.bunny.cryptwave.engine.LayeredSynth
import com.bunny.cryptwave.engine.SynthPatch
import com.bunny.cryptwave.engine.SynthPlayer
import com.bunny.cryptwave.engine.SynthSong
import com.bunny.cryptwave.engine.DjMixer
import com.bunny.cryptwave.engine.OutputStage
import com.bunny.cryptwave.engine.LiveEventQueue

/**
 * Real-time player: AudioTrack 48 kHz stereo PCM16, low-latency where available,
 * rendering blocks through the engine's RenderSession on a dedicated thread.
 *
 * Two sessions are kept:
 *  - [session]: the real project, rendered while the transport is playing.
 *  - [liveSession]: an empty pattern, rendered while stopped so live keyboard
 *    notes still sound without the pattern playing underneath.
 * Live notes are sent to whichever session is currently being rendered
 * (note-off is sent to both, which is harmless).
 *
 * Engine API used (SPEC.md): RenderSession(project, vocalAudio),
 * renderBlock(numSamples): FloatArray stereo interleaved, seekStep(Double),
 * var mode (PlayMode.PATTERN / SONG), var patternIndex,
 * liveNoteOn(instrument, midi, velocity), liveNoteOff(instrument, midi),
 * and currentStep: Double for the playhead.
 */
class AudioPlayer(
    initialProject: Project,
    initialVocals: Map<String, FloatArray>,
    initialClips: Map<String, FloatArray> = emptyMap(),
    initialSamples: Map<String, FloatArray> = emptyMap()
) {

    companion object {
        const val SAMPLE_RATE = 48000
        private const val BLOCK_FRAMES = 1024
        /** Whole-mix bounce cap: 3 minutes of stereo. */
        const val MIX_CAPTURE_MAX_FRAMES = SAMPLE_RATE * 180
    }

    @Volatile
    var playing: Boolean = false
        private set

    /** Playhead position in steps (16ths), updated by the render thread. */
    @Volatile
    var currentStep: Double = 0.0
        private set

    @Volatile
    var modeSong: Boolean = false
        private set

    @Volatile
    var patternIndex: Int = 0
        private set

    /**
     * How hard the phone is working to render audio, 0..100+ percent of
     * real time. Over about 70% the phone may start to struggle.
     */
    @Volatile
    var cpuPercent: Float = 0f
        private set

    private var bundled: Map<InstrumentId, Pair<FloatArray, Int>> = emptyMap()

    /** Our own bundled rendered sounds (loaded from app assets by the UI). */
    fun setBundledSamples(samples: Map<InstrumentId, Pair<FloatArray, Int>>) {
        synchronized(lock) {
            bundled = samples
            session.bundledSamples = samples
            liveSession.bundledSamples = samples
        }
    }

    private val lock = Any()

    /**
     * Run [block] while the audio thread cannot render. Crash fix
     * (Dec 17 2026, same as DarkFamiliar 1.21): loading a loop
     * pattern mutated the project (add pattern, pad every
     * pattern's rows) on the UI thread while the audio thread was
     * iterating those same lists to play — a race that can kill
     * the app on a low-end phone. Pattern loads now take this lock.
     */
    fun <T> withAudioLock(block: () -> T): T = synchronized(lock, block)
    private var project: Project = initialProject
    private var vocals: Map<String, FloatArray> = initialVocals
    private var clips: Map<String, FloatArray> = initialClips
    private var samples: Map<String, FloatArray> = initialSamples
    private var session: RenderSession =
        RenderSession(initialProject, initialVocals, initialClips, initialSamples).apply { loopRegionPlayback = true }
    private var liveSession: RenderSession =
        RenderSession(ProjectFactory.emptyProject("Live Keys"), emptyMap())

    /** Live keys/synth events: UI offers, audio thread drains
     *  ALL of them each block (3.36). UI never blocks on the
     *  render lock during a slide/hammer flood. */
    private val liveQueue = LiveEventQueue()

    init {
        // Safety caps far above real playing (3.36): every
        // note sounds; crowded quality tiers + shared FX +
        // polyphony gain keep it clean instead of stealing.
        session.voiceCap = 512
        liveSession.voiceCap = 512
    }

    @Volatile
    private var running: Boolean = false
    private var thread: Thread? = null

    @Volatile
    private var track: AudioTrack? = null

    /** Replace the whole project (load / new). Stops the transport. */
    fun updateProject(
        newProject: Project,
        newVocals: Map<String, FloatArray>,
        newClips: Map<String, FloatArray> = clips,
        newSamples: Map<String, FloatArray> = samples
    ) {
        liveQueue.clear()
        synchronized(lock) {
            project = newProject
            vocals = newVocals
            clips = newClips
            samples = newSamples
            session.stopAllNotes()
            session.project = newProject
            session.vocalAudio = newVocals
            session.clipAudio = newClips
            session.sampleAudio = newSamples
            session.patternIndex = patternIndex.coerceIn(0, maxOf(0, newProject.patterns.size - 1))
            session.mode = if (modeSong) PlayMode.SONG else PlayMode.PATTERN
            playing = false
            currentStep = 0.0
        }
    }

    /**
     * Refresh the vocal-audio map (a vocal was recorded / added / removed).
     * The session's vocalAudio setter clears its processed-vocal cache, and
     * playback continues without a hiccup.
     */
    fun refreshVocals(newVocals: Map<String, FloatArray>) {
        synchronized(lock) {
            vocals = newVocals
            session.vocalAudio = newVocals
        }
    }

    /** Refresh imported clips/samples after a load or edit. */
    fun refreshMedia(
        newVocals: Map<String, FloatArray>,
        newClips: Map<String, FloatArray>,
        newSamples: Map<String, FloatArray>
    ) {
        synchronized(lock) {
            vocals = newVocals
            clips = newClips
            samples = newSamples
            session.vocalAudio = newVocals
            session.clipAudio = newClips
            session.sampleAudio = newSamples
            session.invalidateProcessed()
            liveSession.sampleAudio = newSamples
            val current = project.patterns.getOrNull(patternIndex)
            if (current != null) {
                val silent = Pattern(current.name, current.lengthSteps, mutableListOf())
                for (channel in current.channels) {
                    val copy = channel.copy()
                    copy.notes.clear()
                    silent.channels.add(copy)
                }
                liveSession.project = Project(
                    name = "Live Keys", bpm = project.bpm,
                    patterns = mutableListOf(silent),
                    masterVolume = project.masterVolume
                )
                liveSession.patternIndex = 0
            }
        }
    }

    /**
     * Point the live-keys session at a silent copy of the current pattern
     * (same channels/sounds/samples, no notes), so playing the keys while
     * stopped uses the loaded sample and channel settings.
     */
    fun syncLivePattern(pattern: Pattern) {
        synchronized(lock) {
            val silent = Pattern(pattern.name, pattern.lengthSteps, mutableListOf())
            for (channel in pattern.channels) {
                val copy = channel.copy()
                copy.notes.clear()
                silent.channels.add(copy)
            }
            liveSession.project = Project(
                name = "Live Keys", bpm = project.bpm,
                patterns = mutableListOf(silent),
                masterVolume = project.masterVolume
            )
            liveSession.patternIndex = 0
            liveSession.sampleAudio = samples
        }
    }

    fun play(songMode: Boolean, patternIdx: Int) {
        cpuPercent = 0f
        session.qualityFloor = 0
        session.vocalQualityFloor = 0
        synchronized(lock) {
            modeSong = songMode
            patternIndex = patternIdx
            session.mode = if (songMode) PlayMode.SONG else PlayMode.PATTERN
            session.patternIndex = patternIdx
            // Plain Play honours her saved mute settings exactly.
            session.forceMusicAudible = false
            session.forceVocalsAudible = false
            session.suppressMusic = false
            session.seekStep(0.0)
            currentStep = 0.0
        }
        playing = true
    }

    /** Play the song from a bar (section jump). */
    fun playFromBar(bar: Int, stepsPerBar: Int) {
        cpuPercent = 0f
        session.qualityFloor = 0
        session.vocalQualityFloor = 0
        synchronized(lock) {
            modeSong = true
            session.mode = PlayMode.SONG
            session.forceMusicAudible = false
            session.forceVocalsAudible = false
            session.suppressMusic = false
            val step = bar.coerceAtLeast(0) * stepsPerBar.coerceIn(4, 32).toDouble()
            session.seekStep(step)
            currentStep = step
        }
        playing = true
    }

    /**
     * Play Vocals + Music / Play All Vocal Tracks: vocals sound even
     * if that side (or a track) is muted in her saved settings —
     * playback only, her settings are never changed (V3.6).
     * With song blocks it plays the song from [bar]; without blocks
     * the caller plays the pattern grid with the tracks instead.
     */
    fun playSongWithVocals(bar: Int, stepsPerBar: Int) {
        cpuPercent = 0f
        session.qualityFloor = 0
        session.vocalQualityFloor = 0
        synchronized(lock) {
            modeSong = true
            session.mode = PlayMode.SONG
            session.forceMusicAudible = false
            session.forceVocalsAudible = true
            session.suppressMusic = false
            val step = bar.coerceAtLeast(0) * stepsPerBar.coerceIn(4, 32).toDouble()
            session.seekStep(step)
            currentStep = step
        }
        playing = true
    }

    /**
     * Record Over Music / keys / beatbox over the song: music AND
     * other vocal tracks sound while she records, whatever her
     * saved mutes say — playback only, settings untouched, and
     * plain Play afterwards honours her mutes again.
     */
    fun playForRecordingOver(bar: Int, stepsPerBar: Int, songMode: Boolean, patternIdx: Int) {
        synchronized(lock) {
            modeSong = songMode
            patternIndex = patternIdx
            session.mode = if (songMode) PlayMode.SONG else PlayMode.PATTERN
            session.patternIndex = patternIdx
            session.forceMusicAudible = true
            session.forceVocalsAudible = true
            session.suppressMusic = false
            val step = if (songMode) {
                bar.coerceAtLeast(0) * stepsPerBar.coerceIn(4, 32).toDouble()
            } else 0.0
            session.seekStep(step)
            currentStep = step
        }
        playing = true
    }

    /**
     * Stop Vocals: all vocal tracks stop immediately, music keeps
     * playing. Her saved mute settings are not changed; pressing
     * Play / Play Vocals again brings the vocals back.
     */
    /** Just Vocals: vocals sound, music silent — playback only,
     *  her saved music/vocals mutes are never changed. */
    fun playJustVocals(bar: Int, stepsPerBar: Int) {
        cpuPercent = 0f
        session.qualityFloor = 0
        session.vocalQualityFloor = 0
        synchronized(lock) {
            modeSong = true
            session.mode = PlayMode.SONG
            session.forceMusicAudible = false
            session.forceVocalsAudible = true
            session.suppressMusic = true
            val step = bar.coerceAtLeast(0) *
                stepsPerBar.coerceIn(4, 32).toDouble()
            session.seekStep(step)
            currentStep = step
        }
        playing = true
    }

    /** Play Vocals + Pattern: this grid pattern cycles with every
     *  vocal track on, whatever the saved Pattern/Song choice. */
    fun playVocalsWithPattern(patternIdx: Int, vocalIndices: Set<Int>) {
        cpuPercent = 0f
        session.qualityFloor = 0
        session.vocalQualityFloor = 0
        synchronized(lock) {
            modeSong = false
            patternIndex = patternIdx
            session.mode = PlayMode.PATTERN
            session.patternIndex = patternIdx
            session.patternVocalIndices = vocalIndices.toSet()
            session.forceMusicAudible = true
            session.forceVocalsAudible = true
            session.suppressMusic = false
            session.seekStep(0.0)
            currentStep = 0.0
        }
        playing = true
    }

    fun stopVocalsOnly() {
        synchronized(lock) {
            session.stopAllVocals()
        }
    }

    /** Vocal tracks that play with the pattern grid (Play Vocal Track buttons). */
    fun setPatternVocals(indices: Set<Int>) {
        synchronized(lock) {
            session.patternVocalIndices = indices.toSet()
        }
    }

    /** Stop one grid vocal track immediately; the grid keeps playing. */
    fun stopPatternVocal(index: Int) {
        synchronized(lock) {
            session.removePatternVocal(index)
        }
    }

    // ---- Record Whole Mix (bounce): capture exactly what is heard ----
    @Volatile
    var mixCapturing: Boolean = false
        private set

    /** True when a mix capture hit the length cap and stopped itself. */
    @Volatile
    var mixCaptureFull: Boolean = false
        private set

    /** True when the running capture is a DJ mix (decks only). */
    @Volatile
    var mixCaptureForDj: Boolean = false
        private set

    private val mixCaptureChunks = ArrayList<ShortArray>()
    private var mixCaptureFrames = 0

    /**
     * Start the grid + chosen vocal tracks together from the top of
     * the cycle and record the whole mix from that exact first
     * block — what she hears is what the bounce file gets.
     */
    fun beginMixCapture(patternIdx: Int, vocalIndices: Set<Int>) {
        synchronized(lock) {
            modeSong = false
            patternIndex = patternIdx
            session.mode = PlayMode.PATTERN
            session.patternIndex = patternIdx
            session.patternVocalIndices = vocalIndices.toSet()
            // The bounce is grid + vocals together as heard; her
            // saved mute settings are not changed to do it.
            session.forceMusicAudible = true
            session.forceVocalsAudible = true
            session.suppressMusic = false
            session.seekStep(0.0)
            currentStep = 0.0
            mixCaptureChunks.clear()
            mixCaptureFrames = 0
            mixCaptureFull = false
            mixCaptureForDj = false
            mixCapturing = true
        }
        playing = true
    }

    /**
     * Record the DJ mix exactly as heard (decks + crossfader),
     * without starting the song transport. Capture runs while
     * a deck is playing/scratching; the song is not changed.
     */
    fun beginDjMixCapture() {
        synchronized(lock) {
            mixCaptureChunks.clear()
            mixCaptureFrames = 0
            mixCaptureFull = false
            mixCaptureForDj = true
            mixCapturing = true
        }
        startThread()
    }

    /**
     * Stop recording the mix and hand back the captured stereo PCM.
     * Playback itself keeps going; only the recording stops.
     */
    fun finishMixCapture(): ShortArray {
        synchronized(lock) {
            mixCapturing = false
            val out = ShortArray(mixCaptureFrames * 2)
            var pos = 0
            for (chunk in mixCaptureChunks) {
                chunk.copyInto(out, pos)
                pos += chunk.size
            }
            mixCaptureChunks.clear()
            mixCaptureFrames = 0
            return out
        }
    }

    fun stopTransport() {
        liveQueue.clear()
        playing = false
        cpuPercent = 0f
        session.qualityFloor = 0
        session.vocalQualityFloor = 0
        synchronized(lock) {
            session.forceMusicAudible = false
            session.forceVocalsAudible = false
            session.suppressMusic = false
            try {
                session.stopAllNotes()
                session.seekStep(0.0)
            } catch (e: Exception) {
                // Session may not like seeking while stopped; ignore.
            }
        }
        currentStep = 0.0
    }

    /** Change Pattern/Song mode. If playing, restart from the beginning. */
    fun setMode(songMode: Boolean, patternIdx: Int) {
        synchronized(lock) {
            modeSong = songMode
            patternIndex = patternIdx
            session.mode = if (songMode) PlayMode.SONG else PlayMode.PATTERN
            session.patternIndex = patternIdx
            if (playing) {
                session.seekStep(0.0)
                currentStep = 0.0
            }
        }
    }

    fun setPattern(patternIdx: Int) {
        synchronized(lock) {
            patternIndex = patternIdx
            session.patternIndex = patternIdx
        }
    }

    fun liveNoteOn(
        instrument: InstrumentId, midi: Int, velocity: Float,
        channelIndex: Int = -1
    ) {
        liveQueue.offer(
            LiveEventQueue.Event(
                LiveEventQueue.Type.LIVE_ON,
                instrument = instrument, midi = midi,
                velocity = velocity, channelIndex = channelIndex
            )
        )
    }

    /**
     * DJ decks lane (Dec 19, StaticBlack DAW only): two turntables mixed
     * over everything else, whatever tab/transport state. Loading
     * or playing a deck never changes the song or its settings.
     */
    val djMixer = DjMixer()

    // ---- Synth Studio lane: live synth keys + saved synth song ----
    // Independent of transport: a saved synth song keeps playing
    // (and looping) while Bunny uses the grid or any other tab,
    // mixed over grid music and vocals. Whole-mix capture hears it.
    private val synthPlayer = SynthPlayer(SAMPLE_RATE).apply {
        voiceCap = 384; tailBudget = 64
    }
    /** Saved synth songs playing together, one lane each by name. */
    private val synthSongPlayers = mutableMapOf<String, SynthPlayer>()

    val synthSongPlaying: Boolean
        get() = synthSongPlayers.values.any { it.songPlaying }
    val synthSongName: String
        get() = synthSongPlayers.entries
            .filter { it.value.songPlaying }.joinToString(", ") { it.key }
    val playingSynthSongs: Set<String>
        get() = synthSongPlayers.entries
            .filter { it.value.songPlaying }.map { it.key }.toSet()

    fun synthNoteOn(patch: SynthPatch, midi: Int, velocity: Float) {
        liveQueue.offer(
            LiveEventQueue.Event(
                LiveEventQueue.Type.SYNTH_ON_PATCH,
                patch = patch, midi = midi, velocity = velocity
            )
        )
    }

    /** Layered synth keys (V3.8): up to 4 sounds on one key. */
    fun synthNoteOn(setup: LayeredSynth, midi: Int, velocity: Float): Int {
        liveQueue.offer(
            LiveEventQueue.Event(
                LiveEventQueue.Type.SYNTH_ON_LAYERED,
                layered = setup, midi = midi, velocity = velocity
            )
        )
        return setup.activeFor(midi, velocity).size
    }

    fun synthPitchBend(semitones: Float) {
        liveQueue.offer(
            LiveEventQueue.Event(
                LiveEventQueue.Type.SYNTH_BEND, amount = semitones
            )
        )
    }

    fun synthModWheel(amount: Float) {
        liveQueue.offer(
            LiveEventQueue.Event(
                LiveEventQueue.Type.SYNTH_MOD, amount = amount
            )
        )
    }

    fun synthAftertouch(midi: Int, amount: Float) {
        liveQueue.offer(
            LiveEventQueue.Event(
                LiveEventQueue.Type.SYNTH_AFTERTOUCH,
                midi = midi, amount = amount
            )
        )
    }

    fun synthNoteOff(midi: Int) {
        liveQueue.offer(
            LiveEventQueue.Event(
                LiveEventQueue.Type.SYNTH_OFF, midi = midi
            )
        )
    }

    fun synthAllNotesOff() {
        liveQueue.offer(
            LiveEventQueue.Event(LiveEventQueue.Type.SYNTH_ALL_OFF)
        )
    }

    /** Play one saved synth song; others keep playing (multi-track). */
    fun playSynthSong(song: SynthSong) {
        liveQueue.offer(
            LiveEventQueue.Event(
                LiveEventQueue.Type.SONG_PLAY, song = song
            )
        )
    }

    /**
     * Resource guard (Dec 18 2026): lanes for songs played long
     * ago are not retained forever. Playing lanes are never
     * pruned; beyond 8 retained lanes the oldest stopped go.
     */
    private fun pruneSynthLanes() {
        if (synthSongPlayers.size <= 8) return
        val iter = synthSongPlayers.entries.iterator()
        while (iter.hasNext() && synthSongPlayers.size > 8) {
            val entry = iter.next()
            if (!entry.value.songPlaying) iter.remove()
        }
    }

    /** Play several saved synth songs together from the top. */
    fun playSynthSongs(songs: List<SynthSong>) {
        for (song in songs) playSynthSong(song)
    }

    fun stopSynthSong(name: String? = null) {
        liveQueue.offer(
            LiveEventQueue.Event(
                LiveEventQueue.Type.SONG_STOP, name = name
            )
        )
    }

    fun setSynthSongVolume(volume: Float, name: String? = null) {
        liveQueue.offer(
            LiveEventQueue.Event(
                LiveEventQueue.Type.SONG_VOLUME,
                amount = volume, name = name
            )
        )
    }

    fun liveNoteOff(instrument: InstrumentId, midi: Int) {
        liveQueue.offer(
            LiveEventQueue.Event(
                LiveEventQueue.Type.LIVE_OFF,
                instrument = instrument, midi = midi
            )
        )
    }

    /**
     * Drain ALL queued live events in order (audio thread,
     * caller holds [lock]). Note onsets spread across the
     * block when a slide/hammer batch arrives, preserving
     * order and approximate timing; every note sounds, even
     * one crossed and released inside the same block.
     */
    private fun drainLiveQueue() {
        val events = liveQueue.drain()
        if (events.isEmpty()) return
        var noteOns = 0
        for (e in events) {
            if (e.type == LiveEventQueue.Type.SYNTH_ON_PATCH ||
                e.type == LiveEventQueue.Type.SYNTH_ON_LAYERED ||
                e.type == LiveEventQueue.Type.LIVE_ON
            ) noteOns++
        }
        var noteIndex = 0
        for (e in events) {
            val isOn = e.type == LiveEventQueue.Type.SYNTH_ON_PATCH ||
                e.type == LiveEventQueue.Type.SYNTH_ON_LAYERED ||
                e.type == LiveEventQueue.Type.LIVE_ON
            val offset = if (isOn && noteOns > 4) {
                (noteIndex * (BLOCK_FRAMES * 3 / 4) / noteOns)
                    .coerceIn(0, BLOCK_FRAMES - 1)
            } else 0
            if (isOn) noteIndex++
            when (e.type) {
                LiveEventQueue.Type.SYNTH_ON_PATCH ->
                    e.patch?.let {
                        synthPlayer.noteOn(it, e.midi, e.velocity, offset)
                    }
                LiveEventQueue.Type.SYNTH_ON_LAYERED ->
                    e.layered?.let {
                        synthPlayer.noteOn(it, e.midi, e.velocity, offset)
                    }
                LiveEventQueue.Type.SYNTH_OFF ->
                    synthPlayer.noteOff(e.midi)
                LiveEventQueue.Type.SYNTH_AFTERTOUCH ->
                    synthPlayer.setAftertouch(e.midi, e.amount)
                LiveEventQueue.Type.SYNTH_BEND ->
                    synthPlayer.setPitchBend(e.amount)
                LiveEventQueue.Type.SYNTH_MOD ->
                    synthPlayer.setModWheel(e.amount)
                LiveEventQueue.Type.SYNTH_ALL_OFF ->
                    synthPlayer.allNotesOff()
                LiveEventQueue.Type.LIVE_ON -> {
                    val target = if (playing) session else liveSession
                    e.instrument?.let {
                        target.liveNoteOn(
                            it, e.midi, e.velocity,
                            e.channelIndex, offset
                        )
                    }
                }
                LiveEventQueue.Type.LIVE_OFF -> {
                    e.instrument?.let {
                        try { session.liveNoteOff(it, e.midi) }
                        catch (ex: Exception) { /* ignore */ }
                        try { liveSession.liveNoteOff(it, e.midi) }
                        catch (ex: Exception) { /* ignore */ }
                    }
                }
                LiveEventQueue.Type.SONG_PLAY -> e.song?.let { song ->
                    val lane = synthSongPlayers.getOrPut(song.name) {
                        SynthPlayer(SAMPLE_RATE).apply {
                            voiceCap = 256; tailBudget = 64
                        }
                    }
                    lane.playSong(song)
                    pruneSynthLanes()
                }
                LiveEventQueue.Type.SONG_STOP -> {
                    if (e.name == null) {
                        synthSongPlayers.values.forEach { it.stopSong() }
                    } else {
                        synthSongPlayers[e.name]?.stopSong()
                    }
                }
                LiveEventQueue.Type.SONG_VOLUME -> {
                    if (e.name == null) {
                        synthSongPlayers.values.forEach {
                            it.songVolume = e.amount.coerceIn(0f, 1.2f)
                        }
                    } else {
                        synthSongPlayers[e.name]?.songVolume =
                            e.amount.coerceIn(0f, 1.2f)
                    }
                }
            }
        }
    }

    /** Start the render thread + AudioTrack. Safe to call when already running. */
    fun startThread() {
        if (running) return
        running = true
        val t = Thread({ runLoop() }, "cryptwave-audio")
        t.isDaemon = true
        // Audio thread should not be starved by UI work.
        t.priority = Thread.MAX_PRIORITY
        thread = t
        t.start()
    }

    /** Stop the render thread and release the AudioTrack. Safe to call twice. */
    fun stopThread() {
        playing = false
        // Leaving the app stops the decks too (tracks stay
        // loaded); a DJ recording is finished by the UI first.
        djMixer.stopBoth()
        running = false
        // Pause/flush first so a blocking write() returns and the loop can exit.
        try {
            track?.pause()
            track?.flush()
        } catch (e: Exception) {
            // ignore
        }
        try {
            thread?.join(700)
        } catch (e: InterruptedException) {
            // ignore
        }
        thread = null
        // runLoop releases the track in its finally block; if it somehow did
        // not, release here as a backstop.
        try {
            track?.release()
        } catch (e: Exception) {
            // ignore
        }
        track = null
    }

    /**
     * Append one float block to the running mix capture as PCM16,
     * honouring the length cap. Caller holds [lock] and passes
     * ONLY the source being recorded: the whole mix before the
     * decks are added, or the decks-only block — never the full
     * output, so neither recording leaks the other (Dec 20 fix;
     * the old capture took the finished output shorts).
     */
    private fun captureBlock(block: FloatArray) {
        if (!mixCapturing) return
        val frames = block.size / 2
        if (mixCaptureFrames + frames > MIX_CAPTURE_MAX_FRAMES) {
            mixCapturing = false
            mixCaptureFull = true
            return
        }
        val chunk = ShortArray(frames * 2)
        for (i in chunk.indices) {
            val v = block[i]
            chunk[i] = (OutputStage.softLimitSample(v) *
                32767f).toInt().toShort()
        }
        mixCaptureChunks.add(chunk)
        mixCaptureFrames += frames
    }

    private fun runLoop() {
        // 3.35 TEST monitor coexistence: real Android audio
        // priority, same as the Hear Myself Live monitor
        // thread. Java MAX_PRIORITY alone left this synth
        // thread preemptible by the monitor, so dense synth
        // could starve while monitoring.
        try {
            android.os.Process.setThreadPriority(
                android.os.Process.THREAD_PRIORITY_AUDIO
            )
        } catch (e: Exception) {
            // ignore: priority is a hint, not a requirement
        }
        var localTrack: AudioTrack? = null
        try {
            val minBuffer = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            // DarkFamiliar 3.32 (clean on Bunny's A16) holds
            // 12 blocks and grows under sustained load;
            // StaticBlack DAW held 8. A bigger queue absorbs a
            // heavy block instead of underrunning audibly;
            // it only adds latency if it actually fills.
            val bufferBytes = maxOf(minBuffer, BLOCK_FRAMES * 2 * 2 * 12)
            val builder = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
            if (Build.VERSION.SDK_INT >= 26) {
                // DarkFamiliar 3.32 uses PERFORMANCE_MODE_NONE:
                // the low-latency path underran on dense
                // playing on a basic phone. Smooth playback
                // of everything she plays matters more than
                // the last few ms of key latency.
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_NONE)
            }
            localTrack = builder.build()
            track = localTrack
            localTrack.play()

            val shorts = ShortArray(BLOCK_FRAMES * 2)
            // One reused output buffer (DarkFamiliar 3.32):
            // allocating a fresh block array 47x/second was
            // GC churn on the audio thread.
            val reusedSamples = FloatArray(BLOCK_FRAMES * 2)
            var bufferBlocks = 12
            var heavyBlocks = 0
            var renderFailures = 0
            while (running) {
                var samples: FloatArray = reusedSamples
                try {
                synchronized(lock) {
                    val renderStart = System.nanoTime()
                    drainLiveQueue()
                if (playing) {
                        session.renderBlockInto(
                            reusedSamples, 0, BLOCK_FRAMES
                        )
                        currentStep = session.playheadStep
                        if (session.patternFinished) {
                            // Full whole-song grid: played through, stop.
                            playing = false
                        }
                    } else {
                        liveSession.renderBlockInto(
                            reusedSamples, 0, BLOCK_FRAMES
                        )
                    }
                samples = reusedSamples
                // Synth lane always mixes in (live keys + saved
                // synth song), whatever tab/transport state.
                // Lane ceiling (DarkFamiliar 3.32): lanes +
                // grid headroom share one clean ceiling.
                val playingLanes = 1 + synthSongPlayers.values
                    .count { it.songPlaying }
                val ceiling = (0.99f / playingLanes *
                    if (playing) 0.9f else 1f)
                    .coerceIn(0.35f, 0.99f)
                synthPlayer.laneCeiling = ceiling
                for (lane in synthSongPlayers.values) {
                    lane.laneCeiling = ceiling
                }
                synthPlayer.renderInto(samples, BLOCK_FRAMES)
                for (lane in synthSongPlayers.values) {
                    lane.renderInto(samples, BLOCK_FRAMES)
                }
                // No extra combined gain (3.36, DarkFamiliar
                // 3.32 behaviour): grid polyphony gain + synth
                // lane ceiling + final soft knee keep the sum
                // clean, and live levels match export levels
                // (combined gain made dense live much quieter
                // than the exported song).
                val totalVoices = (if (playing) session
                    else liveSession).soundingCountForTest() +
                    synthPlayer.soundingVoiceCount() +
                    synthSongPlayers.values.sumOf {
                        it.soundingVoiceCount()
                    }
                // Record Whole Mix hears exactly this: grid music,
                // vocal tracks and synth together, as played —
                // captured BEFORE the decks are added, so the
                // whole mix never contains DJ decks.
                if (playing && mixCapturing && !mixCaptureForDj) {
                    captureBlock(samples)
                }
                // DJ decks on top, even while the transport is
                // stopped (she is DJing, not editing). Their own
                // block: added to the output, and Record DJ Mix
                // captures that block only — never the song.
                // Gated on anyPlaying, so scratching an empty
                // platter records no silence.
                if (djMixer.anyPlaying) {
                    val deckBlock =
                        djMixer.renderDeckBlock(BLOCK_FRAMES)
                    if (mixCapturing && mixCaptureForDj) {
                        captureBlock(deckBlock)
                    }
                    val n = minOf(samples.size, deckBlock.size)
                    for (i in 0 until n) {
                        val v = samples[i] + deckBlock[i]
                        samples[i] = if (v.isFinite()) v else 0f
                    }
                }
                val renderMs = (System.nanoTime() - renderStart) / 1_000_000.0
                val blockMs = BLOCK_FRAMES * 1000.0 / SAMPLE_RATE
                val instant = (renderMs / blockMs * 100.0).toFloat()
                // 3.36 CPU guard: fast attack, slow release,
                // and it sheds QUALITY (oscillator stacks, FX
                // resolution, tail length) — never notes.
                // Safety caps stay far above real playing.
                cpuPercent = if (instant > cpuPercent) {
                    cpuPercent * 0.35f + instant * 0.65f
                } else {
                    cpuPercent * 0.94f + instant * 0.06f
                }
                // React to THIS block too (DarkFamiliar 3.32
                // load = max(instant, average)), not only a
                // slow average.
                val load = maxOf(instant, cpuPercent)
                val qFloor = when {
                    load > 75f || totalVoices > 150 -> 3
                    load > 55f || totalVoices > 84 -> 2
                    load > 35f || totalVoices > 42 -> 1
                    else -> 0
                }
                // Grow the output queue under sustained load
                // (DarkFamiliar 3.32); never shrink mid-session.
                // 3.39: grow the queue sooner (was load>85
                // for 24 blocks): choppy sometimes is a spike
                // (note pile-up + voice start + GC) emptying
                // the queue before the old guard reacted.
                if (load > 70f) {
                    heavyBlocks++
                    if (heavyBlocks >= 8 && bufferBlocks < 24) {
                        bufferBlocks += 4
                        heavyBlocks = 0
                        try {
                            localTrack.setBufferSizeInFrames(
                                BLOCK_FRAMES * bufferBlocks
                            )
                        } catch (t: Throwable) {
                            // Keep the buffer we have.
                        }
                    }
                } else {
                    heavyBlocks = 0
                }
                session.qualityFloor = qFloor
                liveSession.qualityFloor = qFloor
                // 3.39: the guard sheds vocal DSP too, not
                // only the grid — plain voice + music on a
                // struggling phone renders the same sounds
                // cheaper inside instead of underrunning.
                session.vocalQualityFloor = qFloor
                liveSession.vocalQualityFloor = qFloor
                synthPlayer.qualityFloor = qFloor
                for (lane in synthSongPlayers.values) {
                    lane.qualityFloor = qFloor
                }
                // Released-tail budget tightens under load;
                // held notes are never faded.
                synthPlayer.tailBudget = when {
                    load > 75f -> 48
                    load > 55f -> 56
                    else -> 64
                }
                }
                renderFailures = 0
                } catch (t: Throwable) {
                    // Crash fix (Dec 17 2026): one bad render block
                    // (even an Error like OutOfMemoryError on a
                    // low-end phone) must never kill the app.
                    // Play silence for this block and keep going;
                    // only give up after many failures in a row.
                    renderFailures++
                    reusedSamples.fill(0f)
                    samples = reusedSamples
                    if (renderFailures > 100) {
                        playing = false
                        renderFailures = 0
                    }
                }
                val count = minOf(shorts.size, samples.size)
                for (i in 0 until count) {
                    // Soft knee, never hard clamp: grid+synth+
                    // decks can sum past 1.0 and squaring off
                    // is the distortion she heard (3.31).
                    val v = OutputStage.softLimitSample(samples[i])
                    shorts[i] = (v * 32767f).toInt().toShort()
                }
                for (i in count until shorts.size) {
                    shorts[i] = 0
                }
                // Blocking write paces the loop to real time.
                val written = localTrack.write(shorts, 0, shorts.size)
                if (written < 0 && !running) break
            }
        } catch (t: Throwable) {
            // Audio device trouble: stop quietly; UI status is handled by caller
            // checks of `playing`. Never crash the app from the audio thread —
            // Throwable, not just Exception, so Errors cannot kill it either.
            playing = false
        } finally {
            try {
                localTrack?.stop()
            } catch (t: Throwable) {
                // ignore
            }
            try {
                localTrack?.release()
            } catch (t: Throwable) {
                // ignore
            }
            if (track === localTrack) track = null
        }
    }
}
