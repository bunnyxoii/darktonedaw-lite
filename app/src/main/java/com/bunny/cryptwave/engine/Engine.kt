package com.bunny.cryptwave.engine

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import java.util.IdentityHashMap

const val SAMPLE_RATE = 48000
const val STEPS_PER_BAR = 16

enum class PlayMode { PATTERN, SONG }

/** A note injected from outside the sequencer (live keys / one-shot render). */
data class LiveNote(
    val instrument: InstrumentId,
    val midi: Int,
    val startSampleOffset: Int = 0,
    val velocity: Float = 0.9f,
    val held: Boolean = true
)

private class ScheduledNote(
    val offsetSamples: Int,
    val channel: Channel,
    val channelIndex: Int,
    val note: NoteEvent,
    /** Kick onsets scheduled only to drive bass sidechain ducking in a bass stem. */
    val duckOnly: Boolean = false,
    /** Held Tone joining mid-hold: samples already into the hold. */
    val ageOffsetSamples: Long = 0
)

/**
 * A vocal clip playing through the LIVE processor: raw recording in,
 * params read fresh every block, so slider/preset moves are heard
 * mid-playback with no stop or re-render (Bunny, Dec 12). The raw
 * recording is never modified. posSamples may be negative (starts
 * mid-block) and runs past the raw end into the effect tail.
 */
private class VocalPlayback(
    val clip: VocalClip,
    val raw: FloatArray,         // mono original recording, untouched
    /** Position in raw samples; fractional because of per-track speed. */
    var posSamples: Double,
    /**
     * Muted when this playback started. Explicit Play Vocals /
     * Record Over Music sounds a muted row on purpose; a NEW mute
     * tap in the grid vocal panel after that must still silence it
     * on the very next block (live law, Dec 17), and unmuting
     * brings it back mid-block — no restart either way.
     */
    val startedMuted: Boolean = false,
    // Whole effect stack, read fresh every block (Dec 18); no
    // stack = the old single row preset, exactly as before.
    // Pooled + reset per play (3.37): a fresh processor per
    // cycle/play allocated megabytes of delay/reverb buffers
    // and the GC churn crackled on repeat plays.
    val processor: LiveVocalStackProcessor =
        LiveVocalStackProcessor()
) {
    init {
        processor.rawPeak = raw.maxOfOrNull {
            if (it.isFinite()) abs(it) else 0f
        } ?: 0f
    }
}

private class ClipPlayback(
    val audio: FloatArray,       // processed stereo
    var posSamples: Int,
    val clip: AudioClip
)

/**
 * Stateful renderer: persistent voices, delay/reverb/chorus tails and
 * sidechain envelope across blocks. The realtime player calls renderBlock()
 * from its audio thread; offline export uses the same code path, so what
 * you hear is what you export.
 */
class RenderSession(
    var project: Project,
    vocalAudio: Map<String, FloatArray> = emptyMap(),
    clipAudio: Map<String, FloatArray> = emptyMap(),
    sampleAudio: Map<String, FloatArray> = emptyMap()
) {
    init {
        // Old songs gain their vocal rows here too, so a block
        // added by any screen sounds through its row.
        VocalGridRows.ensure(project)
    }

    var mode: PlayMode = PlayMode.PATTERN
    var patternIndex: Int = 0
    /** When false, song mode stops scheduling at the song end (offline tail). */
    var loopSong: Boolean = true
    /** Full whole-song pattern played through to its end (+tail). */
    @Volatile var patternFinished: Boolean = false

    /**
     * Stem rendering: when set, only channels whose instrument is this one
     * sound (sequenced and live). Null = full mix. Note: if the user swapped
     * two channels to the same instrument, both land in that stem.
     */
    var soloChannel: InstrumentId? = null
    /** Stem rendering by channel row (0-based, same row in every pattern). */
    var soloChannelIndex: Int? = null
    /** Bundled sounds we rendered ourselves: instrument -> mono 48 kHz + root. */
    var bundledSamples: Map<InstrumentId, Pair<FloatArray, Int>> = emptyMap()
    /** When true, no instrument notes sound (vocal stem). */
    var muteInstruments: Boolean = false
    /** When false, vocal clips are not scheduled (instrument stems). */
    var includeVocalClips: Boolean = true
    /** When false, imported audio clips are not scheduled. */
    var includeAudioClips: Boolean = true
    /** Stem renders ignore the song's music/vocals side mutes. */
    var ignoreMusicMute: Boolean = false
    var ignoreVocalsMute: Boolean = false
    /** Per-track stem: only this vocal track sounds, mute/solo aside. */
    var soloVocalIndex: Int? = null
    /** Per-row stem: only blocks on this vocal row sound. */
    var soloVocalRowId: Int? = null

    /**
     * Vocal tracks chosen to play WITH the pattern grid (V3.5 Play
     * Vocal Track buttons under the grid): in PATTERN mode each of
     * these tracks starts at the top of the grid cycle and starts
     * again on a later cycle once it has finished, so the vocals
     * play as the grid cycles. Explicit choice wins over mute/solo
     * and the vocals side mute — she tapped that track's Play.
     * Song mode is unchanged (tracks play at their song bars).
     */
    var patternVocalIndices: Set<Int> = emptySet()

    /** Stop one grid vocal track right now (its Play button tapped off). */
    fun removePatternVocal(index: Int) {
        suppressedVocalIndices.add(index)
        val clip = project.vocalClips.getOrNull(index) ?: return
        vocalPlaybacks.removeAll { it.clip === clip }
    }

    /**
     * Playback-only overrides (V3.6): Play Vocals / Record Over Music
     * must hear music and/or vocals even if she muted that side —
     * WITHOUT changing her saved mute settings. The old code flipped
     * project.musicMuted/vocalsMuted/clip.mute permanently, so the
     * song she returned to was not the song she left. These flags
     * live only in the player and reset on the next plain Play/seek
     * the UI asks for; the project is never touched.
     */
    var forceMusicAudible: Boolean = false
    var forceVocalsAudible: Boolean = false

    /** Playback-only: Just Vocals — music silent, saved mutes untouched. */
    var suppressMusic: Boolean = false

    /**
     * Loop Region applies only to live playback (AudioPlayer sets
     * this); export/stem sessions leave it false so renders always
     * cover the whole song, whatever the loop setting says.
     */
    var loopRegionPlayback: Boolean = false

    /** Wrap the playhead inside the loop region, if it is on. */
    private fun wrapLoopRegion() {
        if (!loopRegionPlayback || !project.loopRegionOn) return
        val start = project.loopStartStep.coerceAtLeast(0).toDouble()
        val end = maxOf(start + 1.0, project.loopEndStep.toDouble())
        if (mode == PlayMode.PATTERN) {
            val pattern = currentPattern() ?: return
            val len = GridLength.normalize(pattern.lengthSteps).toDouble()
            val s = start.coerceIn(0.0, len - 1.0)
            val e = end.coerceIn(s + 1.0, len)
            val cycle = Math.floor(playheadStep / len)
            val pos = playheadStep - cycle * len
            if (pos < s || pos >= e) {
                val overshoot = if (pos >= e) pos - e else 0.0
                playheadStep = cycle * len + s +
                    overshoot.coerceAtMost(maxOf(0.0, e - s - 0.001))
                vocalPlaybacks.clear()
                clipPlaybacks.clear()
                // Held Tones restart their bend each loop pass;
                // scheduling re-joins them at the region start.
                voices.removeAll { it.heldNoteRef != null }
            }
        } else {
            if (playheadStep < start || playheadStep >= end) {
                val overshoot = if (playheadStep >= end) {
                    playheadStep - end
                } else 0.0
                playheadStep = start +
                    overshoot.coerceAtMost(maxOf(0.0, end - start - 0.001))
                vocalPlaybacks.clear()
                clipPlaybacks.clear()
                voices.removeAll { it.heldNoteRef != null }
                // Vocals starting inside the region join at once.
                if (includeVocalClips) {
                    for (clip in project.vocalClips) {
                        if (!vocalAudible(clip)) continue
                        val clipStart = clip.startStep(project)
                        val raw = vocalAudio[clip.fileName] ?: continue
                        val offsetSteps = playheadStep - clipStart
                        if (offsetSteps > 0 &&
                            clipStart >= start && clipStart < end
                        ) {
                            val offsetSamples =
                                (offsetSteps * samplesPerStep()) +
                                    VocalTracks.latencySamples(
                                        project.vocalLatencyMs
                                    ) - VocalTracks.offsetSamples(
                                        offsetMsOf(clip)
                                    )
                            if (offsetSamples <
                                segmentSamples(clip, raw) +
                                SAMPLE_RATE * 2
                            ) {
                                vocalPlaybacks.add(
                                    newVocalPlayback(
                                        clip, raw, offsetSamples,
                                        mutedNow(clip)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Vocal tracks stopped with Stop Vocals (playback only): they
     * stay silent — including at loop/cycle restarts — until the
     * next seek/Play, which is her asking to hear them again.
     * Her saved mute/solo settings are not changed.
     */
    private val suppressedVocalIndices = mutableSetOf<Int>()

    /**
     * Stop Vocals: every vocal track stops right now, the music
     * keeps playing exactly as it was. Returns how many vocal
     * tracks were silenced (playing or scheduled to come back).
     */
    fun stopAllVocals(): Int {
        val count = project.vocalClips.size
        suppressedVocalIndices.addAll(project.vocalClips.indices)
        vocalPlaybacks.clear()
        return count
    }

    /** True while Stop Vocals suppression is holding tracks silent. */
    fun vocalsSuppressed(): Boolean = suppressedVocalIndices.isNotEmpty()

    private fun musicAudible(): Boolean =
        !suppressMusic &&
            (ignoreMusicMute || forceMusicAudible || !project.musicMuted)

    private fun vocalAudible(clip: VocalClip): Boolean {
        if (!includeVocalClips) return false
        val index = project.vocalClips.indexOf(clip)
        if (index in suppressedVocalIndices) return false
        soloVocalIndex?.let { return project.vocalClips.getOrNull(it) === clip }
        soloVocalRowId?.let { return clip.trackId == it }
        if (VocalGridRows.takeSilent(project, clip)) return false
        if (forceVocalsAudible) return true
        if (ignoreVocalsMute) {
            // Vocal stem: side mute ignored, row/block mute+solo kept.
            val row = VocalGridRows.rowFor(project, clip)
            if (clip.mute || row?.mute == true) return false
            val anySolo = project.vocalClips.any { it.solo } ||
                project.vocalRows.any { it.solo }
            return !anySolo || clip.solo || row?.solo == true
        }
        return VocalTracks.isAudible(clip, project)
    }

    /** Muted right now, by side, block or row. */
    private fun mutedNow(clip: VocalClip): Boolean =
        project.vocalsMuted || clip.mute ||
            VocalGridRows.takeSilent(project, clip) ||
            VocalGridRows.rowFor(project, clip)?.mute == true

    /**
     * Audible on THIS block for an already-playing vocal: mute/solo
     * taps in the grid panel are heard immediately while the music
     * keeps playing. Under explicit force-play, only a mute that
     * arrived after playback started silences it (see startedMuted).
     */
    private fun vocalAudibleLive(playback: VocalPlayback): Boolean {
        val clip = playback.clip
        if (!includeVocalClips) return false
        if (project.vocalClips.indexOf(clip) in suppressedVocalIndices) {
            return false
        }
        soloVocalIndex?.let { return project.vocalClips.getOrNull(it) === clip }
        soloVocalRowId?.let { return clip.trackId == it }
        // Explicit Play Vocals, or a track she switched on under
        // the grid, sounds even if muted in her saved settings;
        // only a NEW mute tap after it started silences it live.
        val explicit = forceVocalsAudible ||
            (mode == PlayMode.PATTERN &&
                project.vocalClips.indexOf(clip) in patternVocalIndices)
        if (explicit) {
            return !(mutedNow(clip) && !playback.startedMuted)
        }
        return vocalAudible(clip)
    }

    /** Effective settings: the row's boxes govern its blocks. */
    private fun rowOf(clip: VocalClip): VocalRow? =
        VocalGridRows.rowFor(project, clip)

    private fun offsetMsOf(clip: VocalClip): Double =
        rowOf(clip)?.offsetMs ?: clip.offsetMs

    private fun speedOf(clip: VocalClip): Double =
        (rowOf(clip)?.speed ?: clip.speed).coerceIn(0.25, 4.0)

    /**
     * Raw-recording position for a clip whose start is
     * [outputOffsetSamples] from now (negative = starts later
     * in this block). Playback advances raw samples at the row
     * speed, so the starting raw position scales by it too —
     * otherwise a tempo-fitted (sped-up) voice starts early
     * and seeking into it lands on the wrong words.
     */
    private fun initialRawPos(
        clip: VocalClip, outputOffsetSamples: Double
    ): Double = outputOffsetSamples * speedOf(clip)
    /** Stem mode: skip master volume + master compressor (limiter stays). */
    var bypassMaster: Boolean = false

    var vocalAudio: Map<String, FloatArray> = vocalAudio

    /** Imported audio clips: file name -> interleaved stereo 48 kHz. */
    var clipAudio: Map<String, FloatArray> = clipAudio
        set(value) {
            field = value
            processedClipCache.clear()
        }

    /** User-loaded one-shot samples: file name -> mono 48 kHz. */
    var sampleAudio: Map<String, FloatArray> = sampleAudio

    /** Current playhead position in steps (16ths). Song steps in SONG mode,
     *  steps within the pattern in PATTERN mode. */
    var playheadStep: Double = 0.0
        private set

    /** Called on liveNoteOn/Off with the playhead step, for UI recording. */
    var liveNoteCallback: ((instrument: InstrumentId, midi: Int, velocity: Float,
                             step: Double, noteOn: Boolean) -> Unit)? = null

    private val voices = ArrayList<Voice>()
    /** Synth-row grid blocks (Record Keys to Grid) render here. */
    private val synthGridPlayer = SynthPlayer(SAMPLE_RATE)
    private var synthGridBuf = FloatArray(0)
    private var synthGridDelaySend = 0f
    private var synthGridReverbSend = 0f
    private var synthGridChorusSend = 0f
    /** Stolen voices fading out (30 ms), never cut mid-wave. */
    private val dyingVoices = ArrayList<Voice>()
    private val liveVoices = HashMap<Long, Voice>()
    private val vocalPlaybacks = ArrayList<VocalPlayback>()
    /** One reset processor per clip, reused every play/cycle. */
    private val vocalProcessorPool =
        IdentityHashMap<VocalClip, LiveVocalStackProcessor>()

    private fun newVocalPlayback(
        clip: VocalClip, raw: FloatArray,
        posSamples: Double, startedMuted: Boolean
    ): VocalPlayback {
        if (vocalProcessorPool.size > project.vocalClips.size + 8) {
            val keep = IdentityHashMap<VocalClip, Boolean>()
            for (c in project.vocalClips) keep[c] = true
            vocalProcessorPool.keys.retainAll { it in keep }
        }
        // One active playback per clip is the invariant; if a
        // duplicate ever overlaps itself, it gets its own fresh
        // processor rather than sharing state.
        val pooled = if (vocalPlaybacks.any { it.clip === clip }) {
            null
        } else {
            vocalProcessorPool[clip]
        }
        val processor = pooled ?: LiveVocalStackProcessor().also {
            if (vocalPlaybacks.none { vp -> vp.clip === clip }) {
                vocalProcessorPool[clip] = it
            }
        }
        processor.reset(clip)
        return VocalPlayback(
            clip, raw, posSamples, startedMuted, processor
        )
    }
    private val clipPlaybacks = ArrayList<ClipPlayback>()
    private val processedClipCache = HashMap<String, FloatArray>()
    private var vocalInBuf = FloatArray(0)
    private var vocalOutBuf = FloatArray(0)
    private val panTmp = FloatArray(2)
    /** Smoothed polyphony gain for the whole grid (3.32). */
    private var gridPolyGain = 1f
    /** Mixer-set quality floor from total voices (3.32). */
    @Volatile var qualityFloor: Int = 0
        set(value) { field = value.coerceIn(0, 3) }
    /** Live CPU-guard floor for vocal DSP (3.39): the guard
     *  used to shed only grid quality, so a struggling phone
     *  kept rendering the full vocal chain at full cost while
     *  the music shed around it. Export leaves this 0; the
     *  deterministic tier below is the export choice, and
     *  this floor only ever renders the same sounds cheaper
     *  inside on a phone that is falling behind. */
    @Volatile var vocalQualityFloor: Int = 0
        set(value) { field = value.coerceIn(0, 3) }
    /** Vocal layer units sounding last block (cached so the
     *  player's CPU guard does not recount stacks per block). */
    @Volatile var lastVocalUnits: Int = 0
        private set
    // Decoded synth-row patches, cached by their encoded
    // text: decoding per note per block was allocation churn
    // in the audio path on synth-heavy grids (3.32).
    private val synthPatchCache = HashMap<String, SynthPatch?>()
    private val synthLayeredCache = HashMap<String, LayeredSynth?>()

    private val chorus = Chorus(SAMPLE_RATE)
    private val delay = TempoDelay(SAMPLE_RATE)
    private val reverb = SchroederReverb(SAMPLE_RATE).apply { roomSize = 0.85f; damping = 0.4f }
    private val masterComp = Compressor(SAMPLE_RATE).apply {
        thresholdDb = -12.0; ratio = 3.0; attackMs = 4.0; releaseMs = 160.0; makeupDb = 1.5
    }
    private val limiter = Limiter(SAMPLE_RATE).apply { ceiling = 0.99f }

    // Reused work buffers (grown as needed, never shrunk).
    private var mixBuf = FloatArray(0)
    private var delayBus = FloatArray(0)
    private var reverbBus = FloatArray(0)
    private var chorusBus = FloatArray(0)
    private var duckBuf = FloatArray(0)
    private var duckEnv = 0f

    private val scheduled = ArrayList<ScheduledNote>()
    private val pendingLive = ArrayList<LiveNote>()

    fun samplesPerStep(): Double {
        // Damaged-file BPM can be non-finite; coerceIn passes
        // NaN through and roundToInt(NaN) crashes the render.
        val bpm = if (project.bpm.isFinite()) {
            project.bpm.coerceIn(30.0, 300.0)
        } else 120.0
        return SAMPLE_RATE * 60.0 / bpm / 4.0
    }

    fun currentPattern(): Pattern? = project.patterns.getOrNull(patternIndex)

    /** Trim start in raw samples. */
    private fun trimStartSamples(clip: VocalClip, raw: FloatArray): Int =
        (clip.trimStartSec.coerceAtLeast(0.0) * SAMPLE_RATE).toInt()
            .coerceIn(0, raw.size)

    /** Trim end in raw samples (durationSteps caps it too). */
    private fun trimEndSamples(clip: VocalClip, raw: FloatArray): Int {
        var end = if (clip.trimEndSec > clip.trimStartSec) {
            (clip.trimEndSec * SAMPLE_RATE).toInt()
        } else raw.size
        if (clip.durationSteps > 0.0) {
            val speed = (rowOf(clip)?.speed ?: clip.speed).coerceIn(0.25, 4.0)
            val cap = trimStartSamples(clip, raw) +
                (clip.durationSteps * samplesPerStep() * speed).toInt()
            end = minOf(end, cap)
        }
        return end.coerceIn(trimStartSamples(clip, raw), raw.size)
    }

    /** Samples of trimmed audio this block plays (before tail). */
    private fun segmentSamples(clip: VocalClip, raw: FloatArray): Int =
        trimEndSamples(clip, raw) - trimStartSamples(clip, raw)

    fun seekStep(step: Double) {
        patternFinished = false
        // A seek is her pressing Play / jumping: Stop Vocals
        // suppression ends and vocals may sound again.
        suppressedVocalIndices.clear()
        playheadStep = if (step.isFinite()) {
            step.coerceIn(0.0, 100000.0)
        } else 0.0
        voices.clear()
        dyingVoices.clear()
        liveVoices.clear()
        vocalPlaybacks.clear()
        clipPlaybacks.clear()
        duckEnv = 0f
        // Fresh Play = fresh session (3.37). The send FX,
        // master chain and grid gain used to keep the last
        // play's frozen tails/envelopes while stopped, then
        // ring them into the next play: first play clear,
        // second play staticky. A seek only happens on Play /
        // Stop / jump (never on a musical loop wrap), and
        // export starts from a fresh session, so resetting
        // here makes every play identical to the first and
        // to the export.
        chorus.reset(); delay.reset(); reverb.reset()
        masterComp.reset(); limiter.reset()
        gridPolyGain = 1f
        lastVocalUnits = 0
        synthGridPlayer.clearAllVoices()
        synthGridDelaySend = 0f
        synthGridReverbSend = 0f
        synthGridChorusSend = 0f
        lastPitch.clear()
        pendingLive.clear()
        scheduled.clear()
        // Deterministic voice noise from the same seed every
        // play, like the offline render: play 2 is play 1.
        Voice.resetSeeds()
        // If seeking into the middle of a vocal clip, start it mid-clip.
        if (mode == PlayMode.SONG && includeVocalClips) {
            for (clip in project.vocalClips) {
                if (!vocalAudible(clip)) continue
                val clipStart = clip.startStep(project)
                val raw = vocalAudio[clip.fileName] ?: continue
                val offsetSteps = playheadStep - clipStart
                if (offsetSteps > 0) {
                    val offsetSamples = (offsetSteps * samplesPerStep()) +
                        VocalTracks.latencySamples(project.vocalLatencyMs) -
                        VocalTracks.offsetSamples(offsetMsOf(clip))
                    val rawPos = initialRawPos(clip, offsetSamples)
                    if (rawPos < segmentSamples(clip, raw) + SAMPLE_RATE * 2) {
                        vocalPlaybacks.add(
                            newVocalPlayback(clip, raw, rawPos, mutedNow(clip))
                        )
                    }
                }
            }
            if (includeAudioClips && musicAudible()) for (clip in project.audioClips) {
                val clipStart = clip.startBar * project.stepsPerBar.coerceIn(4, 32) + clip.startStepOffset
                val audio = processedClip(clip) ?: continue
                val offsetSteps = playheadStep - clipStart
                if (offsetSteps > 0) {
                    val offsetSamples = (offsetSteps * samplesPerStep()).roundToInt()
                    if (offsetSamples < audio.size / 2) {
                        clipPlaybacks.add(ClipPlayback(audio, offsetSamples, clip))
                    }
                }
            }
        }
    }

    fun reset() {
        // seekStep now resets all FX/gain state itself (3.37).
        seekStep(0.0)
    }

    fun stopAllNotes() {
        for (v in voices) v.noteOff()
        synthGridPlayer.allNotesOff()
        liveVoices.clear()
        vocalPlaybacks.clear()
        clipPlaybacks.clear()
    }

    fun liveNoteOn(
        instrument: InstrumentId, midi: Int, velocity: Float = 0.9f,
        channelIndex: Int = -1, startDelaySamples: Int = 0
    ) {
        val key = instrument.ordinal * 1000L + midi
        liveVoices.remove(key)?.noteOff()
        val indexOk = soloChannelIndex == null || channelIndex < 0 ||
            soloChannelIndex == channelIndex
        if (!muteInstruments && indexOk &&
            (soloChannel == null || soloChannel == instrument)) {
            val channel = if (channelIndex >= 0) {
                currentPattern()?.channels?.getOrNull(channelIndex) ?: channelFor(instrument)
            } else channelFor(instrument)
            val glideKey = glideKey(channelIndex, instrument)
            val voice = Voice.fromChannel(
                channel, midi, velocity, Long.MAX_VALUE,
                sampleData = sampleFor(channel),
                sampleRootOverride = sampleRootFor(channel),
                sampleOffsetSec = -1.0,
                note = null,
                glideFromMidi = lastPitch[glideKey],
                startDelaySamples = startDelaySamples
            )
            // Bundled renders carry their own root note.
            addVoice(voice)
            liveVoices[key] = voice
            lastPitch[glideKey] = midi.toDouble()
        }
        if (instrument.category == InstrumentCategory.DRUMS &&
            instrument.name.contains("KICK")) duckEnv = 1f
        liveNoteCallback?.invoke(instrument, midi, velocity, playheadStep, true)
    }

    private val lastPitch = HashMap<Long, Double>()
    private fun glideKey(channelIndex: Int, instrument: InstrumentId): Long =
        if (channelIndex >= 0) channelIndex.toLong() else 1000L + instrument.ordinal

    /** User sample wins; otherwise our bundled render for that instrument. */
    private fun sampleFor(channel: Channel): FloatArray? =
        channel.sampleFileName?.let { sampleAudio[it] }
            ?: bundledSamples[channel.instrument]?.first

    private fun sampleRootFor(channel: Channel): Int =
        if (channel.sampleFileName != null) channel.sampleRootMidi
        else bundledSamples[channel.instrument]?.second ?: channel.sampleRootMidi

    fun liveNoteOff(instrument: InstrumentId, midi: Int) {
        val key = instrument.ordinal * 1000L + midi
        liveVoices.remove(key)?.noteOff()
        liveNoteCallback?.invoke(instrument, midi, 0f, playheadStep, false)
    }

    /** Queue a live note to start [LiveNote.startSampleOffset] into the next block. */
    fun queueLiveNote(note: LiveNote) { pendingLive.add(note) }

    private fun channelFor(instrument: InstrumentId): Channel {
        val pattern = currentPattern()
        return pattern?.channel(instrument) ?: Channel(instrument)
    }

    /**
     * Resource guard (Dec 18 2026): how many voices may sound at
     * once. The audio player lowers this when the phone's render
     * CPU climbs, so a dense chorus sheds old voices instead of
     * starving the UI thread into a kill.
     */
    // 3.36: SAFETY cap only, far above real grids. Every
    // grid note sounds; crowded tiers render cheaper and
    // the polyphony gain turns the sum down cleanly. The
    // synth-row lane gets its own high safety cap too.
    var voiceCap: Int = MAX_VOICES
        set(value) {
            field = value.coerceIn(12, MAX_VOICES)
            synthGridPlayer.voiceCap =
                maxOf(24, field * 3 / 4)
            synthGridPlayer.tailBudget =
                maxOf(32, field / 8)
        }

    private fun addVoice(voice: Voice) {
        // Retrigger choke: same sound + same note (chugs, 16th
        // bass, drums) fades the previous voice fast instead of
        // stacking processors. Held tones / live keys untouched.
        // Retrigger choke: sparse = original sound. Dense:
        // only a gate-ended tail of the SAME pitch/row fades
        // when retriggered (standard synth behaviour, every
        // note attack still sounds); sounding notes in a
        // dense grid are never choked (3.36).
        if (voice.heldNoteRef == null && !voice.isLiveHeld) {
            val dense = voices.size >= 40
            for (v in voices) {
                if (v !== voice && v.instrument == voice.instrument &&
                    v.midi == voice.midi && !v.isLiveHeld &&
                    v.heldNoteRef == null &&
                    (!dense || v.isGateEnded || v.isReleasing)
                ) v.choke(if (dense) 0.008 else 0.03)
            }
        }
        while (voices.size >= voiceCap) {
            // Steal by fading, never by cutting (3.31 glitch
            // fix): removing a sounding voice mid-waveform is
            // a click, and dense grids steal constantly, so
            // the grid crackled. The victim moves to a short
            // dying list and fades (30 ms choke) while the
            // main voice count stays capped.
            // Quietest first (3.32): released tails, then
            // quiet/old voices; held tones and live keys last.
            var victim: Voice? = null
            var victimScore = Float.MAX_VALUE
            for (v in voices) {
                var score = v.loudness()
                if (v.isReleasing) score -= 10f
                if (v.isLiveHeld || v.heldNoteRef != null) score += 10f
                score -= minOf(1f,
                    v.ageSamples / (SAMPLE_RATE * 4f)) * 0.05f
                if (score < victimScore) {
                    victimScore = score; victim = v
                }
            }
            val stolen = victim ?: voices[0]
            voices.remove(stolen)
            stolen.choke()
            if (!stolen.finished) {
                dyingVoices.add(stolen)
                while (dyingVoices.size > 192) dyingVoices.removeAt(0)
            }
        }
        voices.add(voice)
    }

    private fun processedClip(clip: AudioClip): FloatArray? {
        val raw = clipAudio[clip.fileName] ?: return null
        // Sample Track row effects (3.31): the row's preset
        // chain shapes every block in the row.
        val row = SampleTracks.rowFor(project, clip)
        val effective = if (row != null && row.useEffects) {
            clip.copy().apply {
                useVocalPreset = true
                preset = row.preset
                params = row.params.copy()
            }
        } else clip
        val p = effective.params
        val key = clip.fileName + "|" + clip.trimStartSec + "|" + clip.trimEndSec + "|" +
            clip.loopCount + "|" + clip.pitchSemitones + "|" + clip.speed + "|" +
            effective.useVocalPreset + "|" + effective.preset.name + "|" +
            (row?.id ?: -1) + "|" + (row?.useEffects ?: false) + "|" +
            "${p.cluster},${p.grit},${p.metal},${p.space},${p.monster},${p.words}," +
            "${p.pitchShift},${p.correctionStrength},${p.distortionAmount},${p.reverse}" +
            "|" + clip.reversed + "|" + clip.stretch + "|" + clip.fadeInSec +
            "|" + clip.fadeOutSec +
            "|" + project.bpm
        // Bounded cache: tweaking clip settings all session must
        // not retain every rendered variant forever.
        if (key !in processedClipCache && processedClipCache.size >= 16) {
            processedClipCache.clear()
        }
        return processedClipCache.getOrPut(key) {
            AudioTools.renderClip(effective, raw, project.bpm)
        }
    }

    /** Drop cached processed clips after an edit. Vocals are live now. */
    fun invalidateProcessed() {
        processedClipCache.clear()
    }

    private fun ensureBuffers(numSamples: Int) {
        if (mixBuf.size < numSamples * 2) {
            mixBuf = FloatArray(numSamples * 2)
            delayBus = FloatArray(numSamples * 2)
            reverbBus = FloatArray(numSamples * 2)
            chorusBus = FloatArray(numSamples * 2)
            duckBuf = FloatArray(numSamples)
        }
    }

    /**
     * Collect note onsets whose start falls in [startStep, endStep).
     * Handles pattern looping and song blocks, including wraps inside a block.
     */
    private fun schedule(startStep: Double, endStep: Double, sps: Double) {
        // Row boxes or direct block tweaks: either is heard live.
        for (clip in project.vocalClips) VocalGridRows.reconcile(project, clip)
        scheduled.clear()
        if (mode == PlayMode.PATTERN) {
            val pattern = currentPattern() ?: return
            val len = GridLength.normalize(pattern.lengthSteps).toDouble()
            val full = GridLength.isFull(pattern.lengthSteps)
            var cycleStart = if (full) 0.0 else Math.floor(startStep / len) * len
            while (cycleStart < endStep) {
                collectPatternNotes(pattern, cycleStart, startStep, endStep, sps)
                // Chosen vocal tracks start at the top of the cycle.
                // A track still playing from an earlier cycle (longer
                // than the grid) is left to finish over the cycling
                // grid and starts again on the next cycle after it
                // ends — never doubled up on itself.
                if (cycleStart + len > startStep && cycleStart < endStep &&
                    includeVocalClips
                ) {
                    for (index in patternVocalIndices) {
                        if (index in suppressedVocalIndices) continue
                        val clip = project.vocalClips.getOrNull(index)
                            ?: continue
                        if (vocalPlaybacks.any { it.clip === clip }) continue
                        val raw = vocalAudio[clip.fileName] ?: continue
                        // The block's place inside its bar is honoured
                        // on the grid cycle too (0 = top, as before).
                        val inCycle = clip.startStepOffset
                            .coerceIn(0.0, maxOf(0.0, len - 1.0))
                        val clipStep = cycleStart + inCycle
                        if (clipStep < startStep || clipStep >= endStep) continue
                        val offset = ((clipStep - startStep) * sps)
                            .roundToInt()
                        vocalPlaybacks.add(
                            newVocalPlayback(
                                clip, raw,
                                initialRawPos(clip,
                                    -offset.toDouble() +
                                        VocalTracks.latencySamples(
                                            project.vocalLatencyMs
                                        ) -
                                        VocalTracks.offsetSamples(
                                            offsetMsOf(clip))),
                                mutedNow(clip)
                            )
                        )
                    }
                }
                // Sample Track blocks overlay the pattern too,
                // like vocal rows (whole-song row in the grid).
                if (includeAudioClips) for (clip in project.audioClips) {
                    if (clip.sampleTrackId < 0) continue
                    if (!SampleTracks.audible(project, clip)) continue
                    if (clipPlaybacks.any { it.clip === clip }) continue
                    val clipStart = clip.startBar *
                        project.stepsPerBar.coerceIn(4, 32) +
                        clip.startStepOffset
                    val inPattern = ((clipStart % len) + len) % len
                    val clipStep = cycleStart + inPattern
                    if (clipStep >= startStep && clipStep < endStep) {
                        val audio = processedClip(clip) ?: continue
                        val offset = ((clipStep - startStep) * sps)
                            .roundToInt()
                        clipPlaybacks.add(
                            ClipPlayback(audio, -offset, clip))
                    }
                }
                if (full) break // whole song once, no loop
                cycleStart += len
            }
        } else {
            val songSteps = project.songLengthBars() * project.stepsPerBar.coerceIn(4, 32).toDouble()
            if (songSteps <= 0) return
            var cycleStart = if (loopSong) Math.floor(startStep / songSteps) * songSteps else 0.0
            while (cycleStart < endStep) {
                for (block in project.blocks) {
                    val pattern = project.patterns.getOrNull(block.patternIndex) ?: continue
                    val blockStart = cycleStart + block.startBar * project.stepsPerBar.coerceIn(4, 32)
                    // Long-song guard (Dec 18 2026): do not scan
                    // every note of every section on every audio
                    // block. A block far in the future cannot
                    // start a note yet (swing/humanize shift by
                    // under a step); a block long past can only
                    // matter for a Held Tone still in progress
                    // (max 256 blocks). Scanning only the window
                    // keeps a complex long song the same cost at
                    // bar 90 as at bar 1.
                    val blockEnd = blockStart +
                        GridLength.normalize(pattern.lengthSteps)
                    if (blockStart > endStep + 1.0) continue
                    if (blockEnd + 256.0 < startStep) continue
                    collectPatternNotes(pattern, blockStart, startStep, endStep, sps)
                }
                // Imported audio clip starts.
                if (includeAudioClips && musicAudible()) for (clip in project.audioClips) {
                    if (!SampleTracks.audible(project, clip)) continue
                    val clipStep = cycleStart + clip.startBar * project.stepsPerBar.coerceIn(4, 32) +
                        clip.startStepOffset
                    if (clipStep >= startStep && clipStep < endStep) {
                        val audio = processedClip(clip) ?: continue
                        val offset = ((clipStep - startStep) * sps).roundToInt()
                        // A clip longer than the looping song must
                        // retrigger, not stack a new processor on
                        // itself every cycle (Dec 18 2026 guard).
                        clipPlaybacks.removeAll { it.clip === clip }
                        clipPlaybacks.add(ClipPlayback(audio, -offset, clip))
                    }
                }
                // Vocal clip starts.
                if (includeVocalClips) for (clip in project.vocalClips) {
                    if (!vocalAudible(clip)) continue
                    val clipStep = cycleStart + clip.startStep(project)
                    if (clipStep >= startStep && clipStep < endStep) {
                        val raw = vocalAudio[clip.fileName] ?: continue
                        val offset = ((clipStep - startStep) * sps).roundToInt()
                        // Same retrigger guard as audio clips: a
                        // take longer than the looping song replaces
                        // its old playback instead of stacking.
                        vocalPlaybacks.removeAll { it.clip === clip }
                        vocalPlaybacks.add(
                            newVocalPlayback(
                                clip, raw,
                                initialRawPos(clip,
                                    -offset.toDouble() +
                                        VocalTracks.latencySamples(
                                            project.vocalLatencyMs) -
                                        VocalTracks.offsetSamples(
                                            offsetMsOf(clip))),
                                mutedNow(clip)
                            )
                        )
                    }
                }
                if (!loopSong) break
                cycleStart += songSteps
            }
        }
        scheduled.sortBy { it.offsetSamples }
    }

    private fun collectPatternNotes(
        pattern: Pattern, patternStartStep: Double,
        startStep: Double, endStep: Double, sps: Double
    ) {
        if (muteInstruments || !musicAudible()) return
        val anySolo = pattern.channels.any { it.solo }
        val anyLayerSolo = project.beatboxLayers.any { it.solo }
        // In a bass stem the kick still drives the sidechain duck,
        // silently, so the stem pumps exactly like it does in the mix.
        val bassStem = soloChannel?.category == InstrumentCategory.BASS ||
            (soloChannelIndex != null &&
                pattern.channels.getOrNull(soloChannelIndex!!)?.instrument?.category ==
                InstrumentCategory.BASS)
        for ((channelIndex, channel) in pattern.channels.withIndex()) {
            val duckSource = bassStem && channel.instrument.name.contains("KICK")
            if (soloChannelIndex != null && channelIndex != soloChannelIndex &&
                !duckSource) continue
            if (soloChannel != null && channel.instrument != soloChannel && !duckSource) continue
            if (channel.mute) continue
            if (anySolo && !channel.solo && !duckSource) continue
            for (note in channel.notes) {
                // Past the pattern's length (shrunk grid): kept in the
                // song, silent until the pattern is lengthened again.
                if (!PatternLengths.noteInside(note.startStep, pattern.lengthSteps)) continue
                if (note.layerId != 0) {
                    val layer = project.beatboxLayers.firstOrNull { it.id == note.layerId }
                    if (layer != null && (layer.mute || (anyLayerSolo && !layer.solo))) continue
                }
                var effectiveStart = note.startStep
                val wholeStep = kotlin.math.floor(note.startStep).toInt()
                if (wholeStep % 2 == 1) effectiveStart += project.swing.coerceIn(0f, 0.6f)
                if (project.humanize > 0.001f) {
                    // Deterministic per-note offset (exports match playback).
                    var h = (channelIndex * 1000003L + note.midi * 9176L +
                        (note.startStep * 100).toLong() * 131L)
                    h = h xor (h ushr 33); h *= -49064778989728563L
                    val rnd = ((h ushr 40) % 10000) / 10000.0
                    effectiveStart += (rnd - 0.5) * 0.24 * project.humanize
                }
                val noteStep = patternStartStep + effectiveStart
                if (noteStep >= startStep && noteStep < endStep) {
                    val offset = ((noteStep - startStep) * sps).roundToInt()
                    scheduled.add(ScheduledNote(offset, channel, channelIndex, note, duckOnly = duckSource))
                } else if (note.heldTone && !duckSource &&
                    noteStep < startStep &&
                    noteStep + note.lengthSteps > startStep &&
                    voices.none { it.heldNoteRef === note }
                ) {
                    // Held Tone already in progress when playback
                    // starts / seeks / a Section Loop pass begins:
                    // join it mid-hold at the right bend point,
                    // constant sound, no retrigger attack.
                    val ageSteps = startStep - noteStep
                    scheduled.add(
                        ScheduledNote(
                            0, channel, channelIndex, note,
                            ageOffsetSamples = (ageSteps * sps)
                                .roundToLong().coerceAtLeast(0)
                        )
                    )
                }
            }
        }
    }

    /** Automation lanes grouped by row, rebuilt once per block. */
    private var automationByChannel: Map<Int, List<AutomationLane>> =
        emptyMap()

    /** Channel copy with automation lane + bus level applied at a song step. */
    private fun automatedChannel(channel: Channel, channelIndex: Int, songStep: Double): Channel {
        val busLevel = if (channel.bus.isNotEmpty()) {
            project.busLevels[channel.bus] ?: 1f
        } else 1f
        val lanes = automationByChannel[channelIndex].orEmpty()
        if (lanes.isEmpty() && busLevel == 1f) return channel
        val copy = channel.copyWithoutNotes()
        copy.volume *= busLevel
        for (lane in lanes) {
            val value = lane.valueAt(songStep) ?: continue
            when (lane.param) {
                "volume" -> copy.volume = value.coerceIn(0f, 1.5f)
                "tone" -> copy.shape.tone = value.coerceIn(-1f, 1f)
                "distortion" -> copy.shape.distortion = value.coerceIn(0f, 1f)
                "reverb" -> copy.reverbSend = value.coerceIn(0f, 1f)
                "delay" -> copy.delaySend = value.coerceIn(0f, 1f)
            }
        }
        return copy
    }

    /** Render one block of interleaved stereo and advance the playhead. */
    fun renderBlock(numSamplesIn: Int): FloatArray {
        if (numSamplesIn <= 0) return FloatArray(0)
        val out = FloatArray(
            minOf(numSamplesIn, SAMPLE_RATE * 60) * 2
        )
        renderBlockInto(out, 0, numSamplesIn)
        return out
    }

    /**
     * Render into a caller-owned buffer (DarkFamiliar 3.32
     * behaviour): the live player reuses one array instead
     * of allocating a fresh block 47x/second (GC churn).
     */
    fun renderBlockInto(
        out: FloatArray, offsetFrames: Int, numSamplesIn: Int
    ) {
        if (numSamplesIn <= 0) return
        val numSamples = minOf(numSamplesIn, SAMPLE_RATE * 60)
        ensureBuffers(numSamples)
        mixBuf.fill(0f, 0, numSamples * 2)
        delayBus.fill(0f, 0, numSamples * 2)
        reverbBus.fill(0f, 0, numSamples * 2)
        chorusBus.fill(0f, 0, numSamples * 2)

        wrapLoopRegion()
        automationByChannel = if (project.automation.isEmpty()) {
            emptyMap()
        } else {
            project.automation.groupBy { it.channelIndex }
        }
        val sps = samplesPerStep()
        val startStep = playheadStep
        val endStep = startStep + numSamples / sps
        schedule(startStep, endStep, sps)

        // Sidechain duck envelope: kick onsets slam it, ~100 ms release.
        // (scheduled is sorted by offset, so a single pointer walk suffices.)
        val duckDecay = exp(-1.0 / (0.100 * SAMPLE_RATE)).toFloat()
        var kickPtr = 0
        for (i in 0 until numSamples) {
            while (kickPtr < scheduled.size && scheduled[kickPtr].offsetSamples <= i) {
                if (scheduled[kickPtr].channel.instrument.name.contains("KICK")) duckEnv = 1f
                kickPtr++
            }
            duckBuf[i] = duckEnv   // voices apply their own sidechain amount
            duckEnv *= duckDecay
        }

        // Oscillator quality sheds in tiers when crowded
        // (3.32); normal grids render full quality.
        // 3.39: the load is the COMBINED load — grid voices
        // already sounding, notes starting this very block
        // (the old count missed the onset block, the most
        // expensive one), and vocal layers sounding alongside
        // (plain recorded voice + music was glitchy/choppy:
        // each side budgeted as if the other was silent, so
        // together they missed the phone's deadline).
        // Deterministic in the music: live = export.
        var vocalUnitsNow = 0
        for (vp in vocalPlaybacks) {
            vocalUnitsNow += vp.processor.layerUnits(vp.clip)
        }
        lastVocalUnits = vocalUnitsNow
        val totalSounding = voices.size + dyingVoices.size +
            synthGridPlayer.soundingVoiceCount()
        val combinedLoad = totalSounding + scheduled.size +
            vocalUnitsNow * 12 + clipPlaybacks.size * 8
        val quality = maxOf(qualityFloor, when {
            combinedLoad <= 16 -> 0
            combinedLoad <= 28 -> 1
            combinedLoad <= 72 -> 2
            else -> 3
        })
        synthGridPlayer.qualityFloor = quality
        // Stolen voices fade out here instead of clicking off.
        val dyingIter = dyingVoices.iterator()
        while (dyingIter.hasNext()) {
            val dying = dyingIter.next()
            dying.render(mixBuf, delayBus, reverbBus, chorusBus, 0, numSamples, duckBuf, quality)
            if (dying.finished) dyingIter.remove()
        }
        // Existing voices render the whole block.
        val iter = voices.iterator()
        while (iter.hasNext()) {
            val voice = iter.next()
            voice.render(mixBuf, delayBus, reverbBus, chorusBus, 0, numSamples, duckBuf, quality)
            if (voice.finished) iter.remove()
        }

        // New voices (sequenced + queued live) start at their sample offset.
        for (s in scheduled) {
            if (s.duckOnly) continue
            val gate = (s.note.lengthSteps * s.note.blockLength.coerceIn(0.05, 8.0) * sps)
                .roundToLong().coerceAtLeast(1)
            if (s.note.heldTone) {
                // One voice per held block: a new pass replaces
                // the old hold instead of doubling it.
                voices.removeAll { it.heldNoteRef === s.note }
            }
            if (s.channel.isSynthGridRow) {
                // Record Keys to Grid row: the block sounds with
                // its stored synth patch/layered setup, gate =
                // block length, row volume/pan/sends respected.
                val row = automatedChannel(
                    s.channel, s.channelIndex,
                    startStep + s.offsetSamples / sps
                )
                if (synthPatchCache.size > 32) synthPatchCache.clear()
                if (synthLayeredCache.size > 32) synthLayeredCache.clear()
                val patch = row.synthPatchEncoded?.let { encoded ->
                    synthPatchCache.getOrPut(encoded) {
                        runCatching {
                            SynthSongIO.decodePatch(encoded)
                        }.getOrNull()
                    }?.copy()
                }?.apply {
                    pan = (pan + row.pan + s.note.blockPan)
                        .coerceIn(-1f, 1f)
                }
                val layered = row.synthLayeredEncoded?.let { encoded ->
                    synthLayeredCache.getOrPut(encoded) {
                        runCatching {
                            SynthSongIO.decodeLayered(encoded)
                        }.getOrNull()
                    }
                }
                if (patch != null || layered != null) {
                    synthGridPlayer.gridNoteOn(
                        patch, layered,
                        (s.note.midi + s.note.blockPitch.toInt())
                            .coerceIn(0, 127),
                        (s.note.velocity * row.volume)
                            .coerceIn(0f, 1.5f),
                        gateSamples = gate.coerceIn(256, Int.MAX_VALUE.toLong())
                            .toInt(),
                        delaySamples = s.offsetSamples
                            .coerceIn(0, numSamples)
                    )
                    synthGridDelaySend = maxOf(
                        synthGridDelaySend, row.delaySend)
                    synthGridReverbSend = maxOf(
                        synthGridReverbSend, row.reverbSend)
                    synthGridChorusSend = maxOf(
                        synthGridChorusSend, row.chorusSend)
                }
                continue
            }
            val glideKey = glideKey(s.channelIndex, s.channel.instrument)
            val voice = Voice.fromChannel(
                automatedChannel(s.channel, s.channelIndex, startStep + s.offsetSamples / sps),
                s.note.midi, s.note.velocity, gate,
                sampleData = sampleFor(s.channel),
                sampleOffsetSec = s.note.sampleOffsetSec,
                note = s.note,
                glideFromMidi = lastPitch[glideKey],
                sampleRootOverride = sampleRootFor(s.channel),
                initialAgeSamples = s.ageOffsetSamples
            )
            lastPitch[glideKey] = s.note.midi.toDouble()
            val offset = s.offsetSamples.coerceIn(0, numSamples - 1)
            voice.render(mixBuf, delayBus, reverbBus, chorusBus, offset, numSamples - offset, duckBuf, quality)
            if (!voice.finished) addVoice(voice)
        }
        for (live in pendingLive) {
            val channel = channelFor(live.instrument)
            val gate = if (live.held) Long.MAX_VALUE else (sps * 2).roundToLong()
            val voice = Voice.fromChannel(
                channel, live.midi, live.velocity, gate,
                sampleData = sampleFor(channel),
                sampleRootOverride = sampleRootFor(channel)
            )
            val offset = live.startSampleOffset.coerceIn(0, numSamples - 1)
            voice.render(mixBuf, delayBus, reverbBus, chorusBus, offset, numSamples - offset, duckBuf, quality)
            if (!voice.finished) addVoice(voice)
            if (live.instrument.name.contains("KICK")) duckEnv = 1f
        }
        pendingLive.clear()

        // Vocal clip playback through the live processor: params and
        // preset are read fresh every block, so tweaks are heard while
        // the song plays. posSamples may be negative (starts mid-block)
        // and runs past the raw end into the effect tail.
        if (vocalPlaybacks.isNotEmpty()) {
            if (vocalInBuf.size < numSamples) {
                vocalInBuf = FloatArray(numSamples)
                vocalOutBuf = FloatArray(numSamples * 2)
            }
            // Crowded vocal tier from what is actually sounding
            // (layers + grid voices): same choice live and in
            // export, cheaper inside, no sound dropped (3.37).
            val vocalQuality = maxOf(
                vocalQualityFloor,
                VocalQuality.forLoad(
                    vocalUnitsNow,
                    totalSounding + scheduled.size
                )
            )
            val vIter = vocalPlaybacks.iterator()
            while (vIter.hasNext()) {
                val vp = vIter.next()
                val row = rowOf(vp.clip)
                val params = row?.params ?: vp.clip.params
                val reverse = VocalStacks.effectiveReverse(vp.clip, params)
                val raw = vp.raw
                val speed = (row?.speed ?: vp.clip.speed).coerceIn(0.25, 4.0)
                val trimStart = trimStartSamples(vp.clip, raw)
                val trimEnd = trimEndSamples(vp.clip, raw)
                val segment = trimEnd - trimStart
                // Per-piece fades / crossfade (Dec 19): gain by
                // played position, before the effect chain so
                // tails ring naturally. No fades = gain 1, old
                // songs sample-for-sample as before.
                val segmentSec = segment / SAMPLE_RATE.toDouble() / speed
                val hasFades = vp.clip.fadeInSec > 0.0 ||
                    vp.clip.fadeOutSec > 0.0
                if (!reverse && !hasFades && speed == 1.0) {
                    // Plain recorded voice (the common case):
                    // straight copy, no per-sample double math.
                    val startPos = vp.posSamples.toInt()
                    for (i in 0 until numSamples) {
                        val pos = startPos + i
                        vocalInBuf[i] = if (pos in 0 until segment) {
                            raw[trimStart + pos]
                        } else 0f
                    }
                } else {
                    for (i in 0 until numSamples) {
                        val pos = (vp.posSamples + i * speed).toInt()
                        vocalInBuf[i] = if (pos in 0 until segment) {
                            val sample = if (reverse) raw[trimEnd - 1 - pos]
                                else raw[trimStart + pos]
                            if (hasFades) sample * VocalClipEdit.fadeGain(
                                vp.posSamples / SAMPLE_RATE / speed +
                                    i / SAMPLE_RATE.toDouble(),
                                segmentSec,
                                vp.clip.fadeInSec, vp.clip.fadeOutSec
                            ) else sample
                        } else 0f
                    }
                }
                vp.processor.quality = vocalQuality
                vp.processor.processBlock(
                    vocalInBuf, 0, numSamples, vp.clip,
                    row?.preset ?: vp.clip.preset, params,
                    project.bpm, vocalOutBuf, 0
                )
                // Each vocal track's own volume and pan.
                Dsp.panGains((row?.pan ?: vp.clip.pan).coerceIn(-1f, 1f), panTmp)
                // Mute/solo heard on this very block; the block
                // keeps advancing so unmuting rejoins in place.
                val rawVolume = if (vocalAudibleLive(vp)) {
                    (row?.volume ?: vp.clip.volume) *
                        vp.clip.takeVolume.coerceIn(0f, 1.5f)
                } else 0f
                val volume = if (rawVolume.isFinite()) rawVolume else 0f
                val gainL = volume * panTmp[0] * 1.4142f
                val gainR = volume * panTmp[1] * 1.4142f
                for (i in 0 until numSamples) {
                    mixBuf[i * 2] += vocalOutBuf[i * 2] * gainL
                    mixBuf[i * 2 + 1] += vocalOutBuf[i * 2 + 1] * gainR
                }
                vp.posSamples += numSamples * speed
                if (vp.posSamples >= segment +
                    VocalStacks.tailSamples(vp.clip, params)) {
                    vIter.remove()
                }
            }
        }

        // Imported audio clip playback (volume/pan + effect sends).
        val cIter = clipPlaybacks.iterator()
        while (cIter.hasNext()) {
            val cp = cIter.next()
            val clip = cp.clip
            val totalSamples = cp.audio.size / 2
            val row = SampleTracks.rowFor(project, clip)
            Dsp.panGains(
                (clip.pan + (row?.pan ?: 0f)).coerceIn(-1f, 1f),
                panTmp)
            val clipVolume = (if (clip.volume.isFinite()) {
                clip.volume
            } else 0f) *
                (row?.volume?.takeIf { it.isFinite() } ?: 1f) *
                if (SampleTracks.audible(project, clip)) 1f else 0f
            val gainL = clipVolume * panTmp[0] * 1.4142f
            val gainR = clipVolume * panTmp[1] * 1.4142f
            for (i in 0 until numSamples) {
                val pos = cp.posSamples + i
                if (pos in 0 until totalSamples) {
                    val l = cp.audio[pos * 2] * gainL
                    val r = cp.audio[pos * 2 + 1] * gainR
                    mixBuf[i * 2] += l
                    mixBuf[i * 2 + 1] += r
                    if (clip.delaySend > 0f) {
                        delayBus[i * 2] += l * clip.delaySend
                        delayBus[i * 2 + 1] += r * clip.delaySend
                    }
                    if (clip.reverbSend > 0f) {
                        reverbBus[i * 2] += l * clip.reverbSend
                        reverbBus[i * 2 + 1] += r * clip.reverbSend
                    }
                    if (clip.chorusSend > 0f) {
                        chorusBus[i * 2] += l * clip.chorusSend
                        chorusBus[i * 2 + 1] += r * clip.chorusSend
                    }
                }
            }
            cp.posSamples += numSamples
            if (cp.posSamples >= totalSamples) cIter.remove()
        }

        // Synth grid lane into the mix + its row sends.
        if (synthGridPlayer.activeVoiceCount() > 0) {
            if (synthGridBuf.size < numSamples * 2) {
                synthGridBuf = FloatArray(numSamples * 2)
            }
            synthGridBuf.fill(0f, 0, numSamples * 2)
            synthGridPlayer.renderInto(synthGridBuf, numSamples)
            for (i in 0 until numSamples * 2) {
                val v = synthGridBuf[i]
                mixBuf[i] += v
                delayBus[i] += v * synthGridDelaySend
                reverbBus[i] += v * synthGridReverbSend
                chorusBus[i] += v * synthGridChorusSend
            }
        }

        // Polyphony gain (3.32): a complex grid used to sum
        // 40 full-gain voices into the compressor/limiter,
        // which pumped and distorted. Past ~16 voices the
        // whole grid (dry + sends) turns down smoothly as
        // sqrt(16/n); normal songs are untouched. Stems
        // (bypassMaster) keep honest levels.
        if (!bypassMaster) {
            // 3.39: vocals and clips count in the sum too.
            // The old target saw grid voices only, so plain
            // recorded voice (already near full scale from
            // its own chain) + music summed straight into
            // the master compressor/limiter, which pumped
            // and distorted whenever both were loud at once
            // — music alone and voice alone were each fine.
            // One plain vocal alone still sits under the
            // knee (weight 10 <= 16): sparse songs and
            // voice-only playback are untouched.
            var vocalWeight = 0
            for (vp in vocalPlaybacks) {
                if (vocalAudibleLive(vp)) {
                    vocalWeight += 8 +
                        2 * vp.processor.layerUnits(vp.clip)
                }
            }
            val sounding = voices.size + dyingVoices.size +
                synthGridPlayer.soundingVoiceCount() +
                vocalWeight + clipPlaybacks.size * 8
            // 3.36: all notes sound, so very dense grids turn
            // down further instead of saturating the limiter.
            val targetGain = if (sounding <= 16) 1f
                else maxOf(0.09f,
                    (16f / sounding.toFloat())
                        .pow(0.68f))
            // Attack ~5 ms, not 0.5 ms: the old 0.04/sample
            // ducked the whole mix (voice included) almost
            // instantly on every note pile-up, amplitude-
            // modulating the voice — heard as choppy. The
            // limiter's soft ceiling covers the brief
            // overshoot while the gain glides.
            val coeff = if (targetGain < gridPolyGain) 0.004f
                else 0.0002f
            if (gridPolyGain != targetGain || gridPolyGain < 0.999f) {
                for (i in 0 until numSamples) {
                    gridPolyGain += (targetGain - gridPolyGain) * coeff
                    val idx = i * 2
                    mixBuf[idx] *= gridPolyGain
                    mixBuf[idx + 1] *= gridPolyGain
                    delayBus[idx] *= gridPolyGain
                    delayBus[idx + 1] *= gridPolyGain
                    reverbBus[idx] *= gridPolyGain
                    reverbBus[idx + 1] *= gridPolyGain
                    chorusBus[idx] *= gridPolyGain
                    chorusBus[idx + 1] *= gridPolyGain
                }
            }
        }

        // Send effects with persistent state. 3.39: under
        // combined music+voice load the sends render at a
        // stride (same rooms/tails, coarser inside, exactly
        // like the vocal crowded tiers) instead of three
        // full-rate stereo effects on top of everything.
        val sendStride = when {
            combinedLoad > 72 -> 4
            combinedLoad > 28 -> 2
            else -> 1
        }
        chorus.processSend(chorusBus, mixBuf, 0, numSamples, 0.55f,
            stride = sendStride)
        delay.bpm = project.bpm
        delay.processSend(delayBus, mixBuf, 0, numSamples, 0.6f,
            stride = sendStride)
        reverb.processSend(reverbBus, mixBuf, 0, numSamples, 0.9f,
            stride = sendStride)

        // Master chain (stems bypass volume+comp so they sum honestly;
        // the limiter always stays as a safety ceiling).
        val master = if (project.masterVolume.isFinite()) {
            project.masterVolume.coerceIn(0f, 1.5f)
        } else 0.9f
        for (i in 0 until numSamples * 2) mixBuf[i] *= master
        // Master compressor gain at control rate when the
        // combined load is up (per-sample log/exp was part
        // of the plain-voice-plus-music cost); sparse songs
        // keep the exact per-sample gain.
        masterComp.quality = if (combinedLoad > 28) 1 else 0
        if (!bypassMaster) masterComp.process(mixBuf, 0, numSamples)
        limiter.process(mixBuf, 0, numSamples)
        // Last line of defence: nothing non-finite ever leaves
        // the render, whatever a damaged file carried in.
        for (i in 0 until numSamples * 2) {
            if (!mixBuf[i].isFinite()) mixBuf[i] = 0f
        }

        playheadStep = endStep
        // Wrap the playhead for display/looping (scheduling uses absolute steps
        // within a block; wrapping here keeps numbers small over long sessions).
        if (mode == PlayMode.PATTERN) {
            val pat = currentPattern()
            val len = GridLength.normalize(
                pat?.lengthSteps ?: GridLength.DEFAULT_STEPS
            ).toDouble()
            if (pat != null && GridLength.isFull(pat.lengthSteps)) {
                val sps = samplesPerStep()
                if (playheadStep >= len + SAMPLE_RATE * 2.0 / sps) {
                    patternFinished = true
                }
            } else if (playheadStep >= len) playheadStep %= len
        } else if (loopSong) {
            val songSteps = project.songLengthBars() * project.stepsPerBar.coerceIn(4, 32).toDouble()
            if (songSteps > 0 && playheadStep >= songSteps) playheadStep %= songSteps
        }

        val base = offsetFrames.coerceAtLeast(0) * 2
        val n = minOf(numSamples * 2, out.size - base)
            .coerceAtLeast(0)
        for (i in 0 until n) {
            val v = mixBuf[i]
            out[base + i] = if (v.isFinite()) v else 0f
        }
    }

    /** Live voice count (resource guard / tests). */
    fun voiceCountForTest(): Int = voices.size
    /** Sounding incl. dying + synth-row lane (3.36), plus
     *  vocal layer load weighted for the CPU guard (3.37):
     *  one heavy vocal layer costs like many grid voices, and
     *  the guard must see it to shed grid quality in time. */
    fun soundingCountForTest(): Int =
        voices.size + dyingVoices.size +
            synthGridPlayer.soundingVoiceCount() +
            lastVocalUnits * 16

    /** Enabled vocal layers sounding right now (tests). */
    fun vocalLayerUnitsForTest(): Int {
        var units = 0
        for (vp in vocalPlaybacks) {
            units += vp.processor.layerUnits(vp.clip)
        }
        return units
    }
    fun synthGridVoiceCountForTest(): Int =
        synthGridPlayer.activeVoiceCount()
    fun dyingCountForTest(): Int = dyingVoices.size

    /** Live vocal/clip playback count (resource guard / tests). */
    fun playbackCountForTest(): Int =
        vocalPlaybacks.size + clipPlaybacks.size

    /** Processed-clip cache size (resource guard / tests). */
    fun processedCacheSizeForTest(): Int = processedClipCache.size

    companion object {
        // 3.36 safety bound only (was 40 in 3.32, which
        // silently dropped dense-grid notes). Crowded tiers
        // + shared FX + gain make hundreds of voices fit;
        // this cap must not be reached in dense tests.
        const val MAX_VOICES = 512
    }
}

/** Offline rendering + one-shot range rendering, same code path as live. */
object Engine {

    /** Full song + 2 s effect tail, interleaved stereo at 48 kHz. */
    fun renderProject(
        project: Project,
        vocalAudio: Map<String, FloatArray> = emptyMap(),
        clipAudio: Map<String, FloatArray> = emptyMap(),
        sampleAudio: Map<String, FloatArray> = emptyMap(),
        bundledSamples: Map<InstrumentId, Pair<FloatArray, Int>> = emptyMap()
    ): FloatArray {
        val session = RenderSession(project, vocalAudio, clipAudio, sampleAudio)
        session.bundledSamples = bundledSamples
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.seekStep(0.0)
        val songSamples = (project.songLengthBars().toDouble() *
            project.stepsPerBar.coerceIn(4, 32) *
            session.samplesPerStep())
        // Damaged/huge songs must not allocate without bound.
        val total = (songSamples + SAMPLE_RATE * 2.0)
            .coerceIn(0.0, SAMPLE_RATE * 3600.0).roundToInt()
        return renderSession(session, total)
    }

    /**
     * One instrument's stem: same length and start as [renderProject]
     * (song + 2 s tail), only that channel sounding, no vocal clips,
     * master volume/comp bypassed so stems can be mixed elsewhere.
     */
    fun renderStem(
        project: Project, channel: InstrumentId,
        vocalAudio: Map<String, FloatArray> = emptyMap(),
        clipAudio: Map<String, FloatArray> = emptyMap(),
        sampleAudio: Map<String, FloatArray> = emptyMap(),
        bundledSamples: Map<InstrumentId, Pair<FloatArray, Int>> = emptyMap()
    ): FloatArray {
        val session = RenderSession(project, vocalAudio, clipAudio, sampleAudio)
        session.bundledSamples = bundledSamples
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.soloChannel = channel
        session.includeVocalClips = false
        session.includeAudioClips = false
        session.ignoreMusicMute = true
        session.bypassMaster = true
        session.seekStep(0.0)
        val songSamples = (project.songLengthBars() * project.stepsPerBar.coerceIn(4, 32) * session.samplesPerStep()).roundToInt()
        return renderSession(session, songSamples + SAMPLE_RATE * 2)
    }

    /** One channel row's stem (same row in every pattern), song + 2 s tail. */
    fun renderStemByIndex(
        project: Project, channelIndex: Int,
        vocalAudio: Map<String, FloatArray> = emptyMap(),
        clipAudio: Map<String, FloatArray> = emptyMap(),
        sampleAudio: Map<String, FloatArray> = emptyMap(),
        bundledSamples: Map<InstrumentId, Pair<FloatArray, Int>> = emptyMap()
    ): FloatArray {
        val session = RenderSession(project, vocalAudio, clipAudio, sampleAudio)
        session.bundledSamples = bundledSamples
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.soloChannelIndex = channelIndex
        session.includeVocalClips = false
        session.includeAudioClips = false
        session.ignoreMusicMute = true
        session.bypassMaster = true
        session.seekStep(0.0)
        val songSamples = (project.songLengthBars() * project.stepsPerBar.coerceIn(4, 32) * session.samplesPerStep()).roundToInt()
        return renderSession(session, songSamples + SAMPLE_RATE * 2)
    }

    /** Processed vocal clips alone, same length/start as [renderProject]. */
    fun renderVocalStem(
        project: Project,
        vocalAudio: Map<String, FloatArray> = emptyMap(),
        clipAudio: Map<String, FloatArray> = emptyMap(),
        sampleAudio: Map<String, FloatArray> = emptyMap()
    ): FloatArray {
        val session = RenderSession(project, vocalAudio, clipAudio, sampleAudio)
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.muteInstruments = true
        session.ignoreVocalsMute = true
        session.includeVocalClips = true
        session.includeAudioClips = false
        session.bypassMaster = true
        session.seekStep(0.0)
        val songSamples = (project.songLengthBars() * project.stepsPerBar.coerceIn(4, 32) * session.samplesPerStep()).roundToInt()
        return renderSession(session, songSamples + SAMPLE_RATE * 2)
    }

    /**
     * One named vocal track alone (its own volume/pan/effects/offset/
     * speed), same length/start as [renderProject], even if the track
     * is muted or comped out in the song.
     */
    fun renderVocalTrackStem(
        project: Project, clipIndex: Int,
        vocalAudio: Map<String, FloatArray> = emptyMap()
    ): FloatArray {
        val session = RenderSession(project, vocalAudio)
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.muteInstruments = true
        session.ignoreVocalsMute = true
        session.soloVocalIndex = clipIndex
        session.includeVocalClips = true
        session.includeAudioClips = false
        session.bypassMaster = true
        session.seekStep(0.0)
        val songSamples = (project.songLengthBars() * project.stepsPerBar.coerceIn(4, 32) * session.samplesPerStep()).roundToInt()
        return renderSession(session, songSamples + SAMPLE_RATE * 2)
    }

    /**
     * One vocal ROW alone: every block on that row through the
     * row's own boxes, same length/start as [renderProject], even
     * if the row is muted in the song.
     */
    fun renderVocalRowStem(
        project: Project, rowIndex: Int,
        vocalAudio: Map<String, FloatArray> = emptyMap()
    ): FloatArray {
        VocalGridRows.ensure(project)
        val row = project.vocalRows.getOrNull(rowIndex)
        val session = RenderSession(project, vocalAudio)
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.muteInstruments = true
        session.ignoreVocalsMute = true
        session.soloVocalRowId = row?.id ?: -999
        session.includeVocalClips = true
        session.includeAudioClips = false
        session.bypassMaster = true
        session.seekStep(0.0)
        val songSamples = (project.songLengthBars() * project.stepsPerBar.coerceIn(4, 32) * session.samplesPerStep()).roundToInt()
        return renderSession(session, songSamples + SAMPLE_RATE * 2)
    }

    /** Imported audio clips alone, same length/start as [renderProject]. */
    fun renderClipStem(
        project: Project,
        vocalAudio: Map<String, FloatArray> = emptyMap(),
        clipAudio: Map<String, FloatArray> = emptyMap(),
        sampleAudio: Map<String, FloatArray> = emptyMap()
    ): FloatArray {
        val session = RenderSession(project, vocalAudio, clipAudio, sampleAudio)
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.muteInstruments = true
        session.ignoreMusicMute = true
        session.includeVocalClips = false
        session.includeAudioClips = true
        session.bypassMaster = true
        session.seekStep(0.0)
        val songSamples = (project.songLengthBars() * project.stepsPerBar.coerceIn(4, 32) * session.samplesPerStep()).roundToInt()
        return renderSession(session, songSamples + SAMPLE_RATE * 2)
    }

    /** One pattern looped for [bars] bars, exactly that long (no tail). */
    fun renderPatternLoop(
        project: Project, patternIndex: Int, bars: Int,
        vocalAudio: Map<String, FloatArray> = emptyMap(),
        clipAudio: Map<String, FloatArray> = emptyMap(),
        sampleAudio: Map<String, FloatArray> = emptyMap(),
        patternVocalIndices: Set<Int> = emptySet()
    ): FloatArray {
        val session = RenderSession(project, vocalAudio, clipAudio, sampleAudio)
        session.mode = PlayMode.PATTERN
        session.patternIndex = patternIndex
        session.patternVocalIndices = patternVocalIndices
        session.ignoreMusicMute = true
        session.seekStep(0.0)
        val safeBars = bars.coerceIn(0, 512)
        val total = (safeBars * STEPS_PER_BAR * session.samplesPerStep()).roundToInt()
        return renderSession(session, total)
    }

    private fun renderSession(session: RenderSession, totalSamples: Int): FloatArray {
        Voice.resetSeeds()
        val out = FloatArray(totalSamples * 2)
        var done = 0
        // Same 1024-frame blocks as live playback, so
        // quality/gain decisions land at the same moments
        // in the export as in the app (3.36).
        val block = 1024
        while (done < totalSamples) {
            val n = minOf(block, totalSamples - done)
            val chunk = session.renderBlock(n)
            chunk.copyInto(out, done * 2)
            done += n
        }
        return out
    }
}

/** Stateless convenience wrapper kept for simple callers/tests. */
object Renderer {
    fun renderRange(
        project: Project,
        startStep: Double,
        numSamples: Int,
        vocalAudio: Map<String, FloatArray> = emptyMap(),
        liveNotes: List<LiveNote> = emptyList(),
        mode: PlayMode = PlayMode.SONG,
        patternIndex: Int = 0,
        soloChannel: InstrumentId? = null
    ): FloatArray {
        val session = RenderSession(project, vocalAudio)
        session.mode = mode
        session.patternIndex = patternIndex
        session.soloChannel = soloChannel
        if (soloChannel != null) session.includeVocalClips = false
        session.seekStep(startStep)
        for (note in liveNotes) session.queueLiveNote(note)
        return session.renderBlock(numSamples)
    }
}

/** Peak absolute value of interleaved audio. */
fun peakOf(audio: FloatArray): Float {
    var peak = 0f
    for (s in audio) {
        val a = abs(s)
        if (a > peak) peak = a
    }
    return peak
}

/** RMS level of interleaved audio. */
fun rmsOf(audio: FloatArray): Double {
    if (audio.isEmpty()) return 0.0
    var sum = 0.0
    for (s in audio) sum += s.toDouble() * s
    return kotlin.math.sqrt(sum / audio.size)
}
