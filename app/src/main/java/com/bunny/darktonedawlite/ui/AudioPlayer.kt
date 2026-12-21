package com.bunny.darktonedawlite.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import com.bunny.darktonedawlite.engine.InstrumentId
import com.bunny.darktonedawlite.engine.MixCapture
import com.bunny.darktonedawlite.engine.PlayMode
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.RenderSession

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
        private const val MAX_BLOCK_FRAMES = 4096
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
     * True while Play Vocals on the grid is the thing playing
     * (vocals + grid music together, Pattern tab). Any other Play
     * clears it, so the button always says what tapping it does.
     */
    @Volatile
    var patternVocalsPlaying: Boolean = false
        private set

    /** Which vocal track Play Vocals is playing; null = all tracks. */
    @Volatile
    var patternVocalTrackIdPlaying: Int? = null
        private set

    /** Session-only playback overrides (never saved; see RenderSession). */
    val musicOverride: Boolean? get() = session.musicOverride
    val vocalsOverride: Boolean? get() = session.vocalsOverride
    val auditionTrackId: Int? get() = session.auditionTrackId

    /**
     * Stop Vocals while music + vocals play together: silence the
     * vocal takes right now, keep the music playing exactly where
     * it is (same mode, same playhead), change nothing saved.
     */
    fun stopVocalsKeepMusic() {
        synchronized(lock) {
            session.vocalsOverride = false
            session.auditionTrackId = null
            session.patternVocals = false
            session.patternVocalTrackId = null
            session.stopVocalPlaybacks()
            patternVocalsPlaying = false
            patternVocalTrackIdPlaying = null
        }
    }

    /** Set session-only overrides without moving the playhead
     *  (punch-in recording over what is already playing). */
    fun setAuditionOverrides(
        music: Boolean?, vocals: Boolean?, trackId: Int? = null
    ) {
        synchronized(lock) {
            session.musicOverride = music
            session.vocalsOverride = vocals
            session.auditionTrackId = trackId
        }
    }

    /** Record Whole Mix (bounce) capture of what is playing. */
    private val mixCapture = MixCapture(SAMPLE_RATE)
    val mixCapturing: Boolean get() = mixCapture.capturing

    val mixCaptureSeconds: Int get() = mixCapture.seconds

    fun startMixCapture() = mixCapture.start()

    /** Stop capturing; returns the mix as interleaved stereo floats. */
    fun stopMixCapture(): FloatArray = mixCapture.stopToStereoFloat()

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
     * Run [block] while the audio thread cannot render. Loading a
     * pattern changes the project (add pattern, pad rows) and must
     * not happen while the audio thread is reading those same
     * lists to play, so pattern loads take this lock.
     */
    fun <T> withAudioLock(block: () -> T): T = synchronized(lock, block)
    private var project: Project = initialProject
    private var vocals: Map<String, FloatArray> = initialVocals
    private var clips: Map<String, FloatArray> = initialClips
    private var samples: Map<String, FloatArray> = initialSamples
    private var session: RenderSession =
        RenderSession(initialProject, initialVocals, initialClips, initialSamples)
    private var liveSession: RenderSession =
        RenderSession(ProjectFactory.emptyProject("Live Keys"), emptyMap())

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
            session.patternVocals = false
            session.patternVocalTrackId = null
            session.clearAuditionOverrides()
            patternVocalsPlaying = false
            patternVocalTrackIdPlaying = null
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
        synchronized(lock) {
            modeSong = songMode
            patternIndex = patternIdx
            session.mode = if (songMode) PlayMode.SONG else PlayMode.PATTERN
            session.patternIndex = patternIdx
            session.patternVocals = false
            session.patternVocalTrackId = null
            session.clearAuditionOverrides()
            patternVocalsPlaying = false
            patternVocalTrackIdPlaying = null
            session.seekStep(0.0)
            currentStep = 0.0
        }
        playing = true
    }

    /**
     * Play Vocals on the grid: this pattern's grid music and the
     * vocal clips together from the start, looping evenly (the grid
     * repeats under longer vocals; both restart together). The
     * playlist/song arrangement is not used and not changed.
     */
    fun playPatternVocals(patternIdx: Int, vocalTrackId: Int? = null) {
        synchronized(lock) {
            modeSong = false
            patternIndex = patternIdx
            session.mode = PlayMode.PATTERN
            session.patternIndex = patternIdx
            session.patternVocals = true
            session.patternVocalTrackId = vocalTrackId
            // Both sides sound for this play only; saved mute/solo
            // and the chosen Pattern/Song mode are not changed.
            session.musicOverride = true
            session.vocalsOverride = true
            session.auditionTrackId = vocalTrackId
            patternVocalsPlaying = true
            patternVocalTrackIdPlaying = vocalTrackId
            session.seekStep(0.0)
            currentStep = 0.0
        }
        playing = true
    }

    /**
     * Play the song from a bar (section jump, Play Both / Just
     * Music / Just Vocals, record over music). The music/vocals
     * overrides are session-only: saved mute/solo never changes.
     */
    fun playFromBar(
        bar: Int, stepsPerBar: Int,
        musicOverride: Boolean? = null,
        vocalsOverride: Boolean? = null,
        auditionTrackId: Int? = null
    ) {
        synchronized(lock) {
            modeSong = true
            session.mode = PlayMode.SONG
            session.patternVocals = false
            session.patternVocalTrackId = null
            session.musicOverride = musicOverride
            session.vocalsOverride = vocalsOverride
            session.auditionTrackId = auditionTrackId
            patternVocalsPlaying = false
            patternVocalTrackIdPlaying = null
            val step = bar.coerceAtLeast(0) * stepsPerBar.coerceIn(4, 32).toDouble()
            session.seekStep(step)
            currentStep = step
        }
        playing = true
    }

    fun stopTransport() {
        playing = false
        patternVocalsPlaying = false
            patternVocalTrackIdPlaying = null
        synchronized(lock) {
            session.patternVocals = false
            session.patternVocalTrackId = null
            session.clearAuditionOverrides()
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
            session.patternVocals = false
            session.patternVocalTrackId = null
            session.clearAuditionOverrides()
            patternVocalsPlaying = false
            patternVocalTrackIdPlaying = null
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
        synchronized(lock) {
            val target = if (playing) session else liveSession
            target.liveNoteOn(instrument, midi, velocity, channelIndex)
        }
    }

    /** Hear one Held Tone alone, full length + bend, sliders live. */
    fun previewHeldTone(
        channel: com.bunny.darktonedawlite.engine.Channel,
        note: com.bunny.darktonedawlite.engine.NoteEvent
    ) {
        synchronized(lock) {
            val target = if (playing) session else liveSession
            target.previewHeld(channel, note)
        }
    }

    fun stopHeldTonePreview() {
        synchronized(lock) {
            try { session.stopHeldPreviews() } catch (e: Exception) { }
            try { liveSession.stopHeldPreviews() } catch (e: Exception) { }
        }
    }

    fun liveNoteOff(instrument: InstrumentId, midi: Int) {
        synchronized(lock) {
            try {
                session.liveNoteOff(instrument, midi)
            } catch (e: Exception) {
                // ignore
            }
            try {
                liveSession.liveNoteOff(instrument, midi)
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    /** Start the render thread + AudioTrack. Safe to call when already running. */
    fun startThread() {
        if (running) return
        running = true
        val t = Thread({ runLoop() }, "darktonedaw-audio")
        t.isDaemon = true
        // Audio thread should not be starved by UI work.
        t.priority = Thread.MAX_PRIORITY
        thread = t
        t.start()
    }

    /** Stop the render thread and release the AudioTrack. Safe to call twice. */
    fun stopThread() {
        playing = false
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

    private fun runLoop() {
        var localTrack: AudioTrack? = null
        try {
            val minBuffer = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            // Cushion for the biggest adaptive block (3.32):
            // growing the block under load must never starve
            // the track into a glitch.
            val bufferBytes = maxOf(minBuffer, MAX_BLOCK_FRAMES * 2 * 2 * 2)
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
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }
            localTrack = builder.build()
            track = localTrack
            localTrack.play()

            // Adaptive block size (3.32): start at 1024 frames;
            // if rendering keeps eating most of the realtime
            // budget on a weak phone, grow the block (a little
            // more latency, no chopping) and shrink back when
            // there is headroom. Buffers are reused, never
            // allocated per block.
            val shorts = ShortArray(MAX_BLOCK_FRAMES * 2)
            val samples = FloatArray(MAX_BLOCK_FRAMES * 2)
            var blockFrames = BLOCK_FRAMES
            var renderFailures = 0
            var hotBlocks = 0
            var coolBlocks = 0
            while (running) {
                try {
                synchronized(lock) {
                    val renderStart = System.nanoTime()
                    if (playing) {
                        session.renderBlockInto(samples, blockFrames)
                        currentStep = session.playheadStep
                        if (session.patternFinished) {
                            // Full whole-song grid: played through, stop.
                            playing = false
                            patternVocalsPlaying = false
                            patternVocalTrackIdPlaying = null
                        }
                    } else {
                        liveSession.renderBlockInto(samples, blockFrames)
                    }
                val renderMs = (System.nanoTime() - renderStart) / 1_000_000.0
                val blockMs = blockFrames * 1000.0 / SAMPLE_RATE
                val instant = (renderMs / blockMs * 100.0).toFloat()
                // React fast to over-budget blocks (3.32: the
                // old slow average let a dense chorus chop for
                // seconds before voices shed), recover slowly.
                cpuPercent = if (instant > cpuPercent) {
                    cpuPercent * 0.5f + instant * 0.5f
                } else {
                    cpuPercent * 0.95f + instant * 0.05f
                }
                // Resource guard: when rendering eats too much
                // of the phone, shed simultaneous voices
                // (40 -> 34/28/20) instead of starving the
                // screen and audio thread in a dense chorus.
                session.setVoiceCapForCpu(cpuPercent)
                liveSession.setVoiceCapForCpu(cpuPercent)
                if (cpuPercent > 72f && blockFrames < MAX_BLOCK_FRAMES) {
                    if (++hotBlocks >= 24) {
                        blockFrames = minOf(MAX_BLOCK_FRAMES, blockFrames * 2)
                        hotBlocks = 0; coolBlocks = 0
                    }
                } else hotBlocks = 0
                if (cpuPercent < 22f && blockFrames > BLOCK_FRAMES) {
                    if (++coolBlocks >= 480) {
                        blockFrames = maxOf(BLOCK_FRAMES, blockFrames / 2)
                        coolBlocks = 0
                    }
                } else coolBlocks = 0
                }
                renderFailures = 0
                } catch (t: Throwable) {
                    // One bad render block (even an Error such as
                    // OutOfMemoryError) must never kill the app.
                    // Play silence for this block and keep going;
                    // only give up after many failures in a row.
                    renderFailures++
                    samples.fill(0f, 0, blockFrames * 2)
                    if (renderFailures > 100) {
                        playing = false
                        patternVocalsPlaying = false
                        patternVocalTrackIdPlaying = null
                        renderFailures = 0
                    }
                }
                val count = blockFrames * 2
                for (i in 0 until count) {
                    val v = samples[i].coerceIn(-1f, 1f)
                    shorts[i] = (v * 32767f).toInt().toShort()
                }
                // Record Whole Mix: tap exactly what is heard,
                // only while the transport is playing.
                if (mixCapture.accepts(playing)) {
                    mixCapture.addBlock(shorts, count)
                }
                // Blocking write paces the loop to real time.
                val written = localTrack.write(shorts, 0, count)
                if (written < 0 && !running) break
            }
        } catch (t: Throwable) {
            // Audio device trouble: stop quietly; UI status is handled by caller
            // checks of `playing`. Never crash the app from the audio thread:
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
