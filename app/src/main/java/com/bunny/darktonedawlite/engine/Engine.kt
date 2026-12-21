package com.bunny.darktonedawlite.engine

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.roundToLong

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
    /** Held Tone joining part-way (loop-region start inside it). */
    val startAgeSamples: Long = 0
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
    var posSamples: Int,
    /** The named vocal track this take sits on (own vol/pan/effects). */
    val track: VocalTrack? = null
) {
    val processor = LiveVocalProcessor(
        if (clip.ownEffects) clip.preset else track?.preset ?: clip.preset
    ).apply {
        rawPeak = raw.maxOfOrNull { abs(it) } ?: 0f
    }
    /** Effect layers chained live (3.22), when the row has a stack. */
    val stackProcessor = LiveVocalStackProcessor().apply {
        rawPeak = raw.maxOfOrNull { abs(it) } ?: 0f
    }
    /** The row's stack if it has one, else the take's own. A part
     *  with its own effects (3.26) always uses its own stack. */
    fun stack(): List<VocalEffectLayer> {
        if (clip.ownEffects) return clip.effectStack
        val rowStack = track?.effectStack
        return if (!rowStack.isNullOrEmpty()) rowStack else clip.effectStack
    }
    fun preset(): VocalPreset =
        if (clip.ownEffects) clip.preset else track?.preset ?: clip.preset
    fun params(): VocalParams =
        if (clip.ownEffects) clip.params else track?.params ?: clip.params
    fun tail(): Int {
        val layers = stack()
        return if (layers.isEmpty()) {
            processor.tailSamples(params())
        } else stackProcessor.tailSamples(layers)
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
    var mode: PlayMode = PlayMode.PATTERN
    var patternIndex: Int = 0
    /**
     * Play Vocals on the grid (Pattern tab): in PATTERN mode the
     * vocal clips play with the grid music. The earliest vocal starts
     * together with the grid, the grid repeats under longer vocals,
     * and both restart together after a whole number of grids (see
     * [GridLength.vocalLoopSteps]), so the loop is musically even.
     * Off (the normal Pattern Play) the grid plays alone, as before.
     */
    @Volatile var patternVocals: Boolean = false
    /**
     * Play ONE vocal track with the grid (Pattern tab track
     * buttons): when set, only this track's takes play over the
     * cycling grid. Null = every vocal track together.
     */
    @Volatile var patternVocalTrackId: Int? = null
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
    /** Stem mode: skip master volume + master compressor (limiter stays). */
    var bypassMaster: Boolean = false
    /**
     * Music/Vocals track mute+solo (v2.2). Live playback and the full
     * song render respect it (what you hear is what you export);
     * stem renders turn it off so each stem always contains its part.
     * Live keys are never silenced by it — playing is playing.
     */
    var respectTrackMix: Boolean = true
    /** Stem rendering: only this vocal track sounds (null = all). */
    var onlyVocalTrackId: Int? = null

    /**
     * Session-only playback overrides (v2.3.1, Bunny's law: the
     * pattern/song only changes by hand). Play Both / Just Vocals /
     * Play Vocal Track / Record Over Music used to flip the SAVED
     * music/vocal mute+solo flags and autosave them, so returning
     * to the grid the music was muted, soloed or in Song mode and
     * the pattern sounded changed or gone. These overrides live
     * only in this playback session, are never saved, and clearing
     * them brings back exactly the mute/solo state she chose.
     * Null = respect the saved state.
     */
    @Volatile var musicOverride: Boolean? = null
    @Volatile var vocalsOverride: Boolean? = null
    /** Audition one vocal track: only its takes sound, saved
     *  mute/solo flags on every track stay exactly as chosen. */
    @Volatile var auditionTrackId: Int? = null

    fun clearAuditionOverrides() {
        musicOverride = null
        vocalsOverride = null
        auditionTrackId = null
    }

    /**
     * Loop Region (v2.3.6): the two numbers at the top of the grid.
     * When on (and this is live playback, not offline export),
     * only steps [start, end) replay, over and over, music and
     * vocals together. Read fresh every block, so changing the
     * numbers while it plays takes effect right away. Returns
     * start to end (end exclusive), or null when off/invalid.
     */
    fun loopRegion(): Pair<Int, Int>? {
        if (!loopSong || !project.loopRegionOn) return null
        // An empty/inverted region is off, never clamped into a
        // one-square loop the user never asked for.
        if (project.loopRegionEndStep <= project.loopRegionStartStep) {
            return null
        }
        val start = project.loopRegionStartStep.coerceIn(0, 4095)
        val end = project.loopRegionEndStep.coerceIn(1, 4096)
        if (end <= start) return null
        return start to end
    }

    private val heldPreviews = ArrayList<Voice>()

    /**
     * Hear one Held Tone on its own (panel preview): the row's real
     * sound, full chosen length and bend, sliders live while it
     * sounds. Does not touch the pattern or playback position.
     */
    fun previewHeld(channel: Channel, note: NoteEvent) {
        stopHeldPreviews()
        val gate = (finiteOr(note.lengthSteps, 16.0).coerceIn(1.0, 256.0) *
            samplesPerStep()).roundToLong().coerceAtLeast(1)
        val voice = Voice.fromChannel(
            channel, note.midi, note.velocity, gate,
            sampleData = sampleFor(channel),
            sampleOffsetSec = note.sampleOffsetSec,
            note = note,
            sampleRootOverride = sampleRootFor(channel),
            heldSamplesPerStep = samplesPerStep()
        )
        voice.isPreviewHeld = true
        addVoice(voice)
        heldPreviews.add(voice)
    }

    fun stopHeldPreviews() {
        for (v in heldPreviews) v.noteOff()
        heldPreviews.clear()
    }

    /** Silence sounding vocal takes right now (Stop Vocals). */
    fun stopVocalPlaybacks() {
        vocalPlaybacks.clear()
    }
    // Bounded (v2.3.9): speed/trim tweaks each made a new full-size
    // copy and nothing ever evicted the old ones, so a long
    // tweaking session piled up copies until the phone gave up.
    private val stretchedVocalCache =
        LinkedHashMap<String, FloatArray>(16, 0.75f, true)

    /**
     * A take's audio at its track speed, pitch kept by granular
     * stretch (cached). Speed 110% = 10% shorter, same pitch; far
     * from 100% can sound grainy — the UI says so plainly.
     */
    private fun vocalAudioFor(clip: VocalClip, track: VocalTrack?): FloatArray? {
        val full = vocalAudio[clip.fileName] ?: return null
        // Trim (v2.3.5): only the kept piece of the recording plays.
        // The file itself is never changed; split/trim just move
        // these two numbers, so nothing is ever lost.
        val trimStart = finiteOr(clip.trimStartSec, 0.0)
            .coerceIn(0.0, 86400.0)
        val trimEnd = finiteOr(clip.trimEndSec, 0.0)
            .coerceIn(0.0, 86400.0)
        val raw = if (trimStart > 0.0 || trimEnd > 0.0) {
            val from = (trimStart * SAMPLE_RATE).roundToLong()
                .coerceIn(0L, full.size.toLong()).toInt()
            val to = if (trimEnd > trimStart) {
                (trimEnd * SAMPLE_RATE).roundToLong()
                    .coerceIn(from.toLong(), full.size.toLong()).toInt()
            } else full.size
            if (from == 0 && to == full.size) full
            else full.copyOfRange(from, to)
        } else full
        val speed = finiteOr(track?.speed ?: 1.0, 1.0).coerceIn(0.5, 1.5)
        if (kotlin.math.abs(speed - 1.0) < 0.001) return raw
        val key = clip.fileName + "|" + speed + "|" +
            clip.trimStartSec + "|" + clip.trimEndSec + "|" +
            System.identityHashCode(full) + "|" + raw.size
        stretchedVocalCache[key]?.let { return it }
        val stretched = StudioTools.timeStretch(raw, 1.0 / speed)
        putBounded(stretchedVocalCache, key, stretched)
        return stretched
    }

    private fun clipStartStep(clip: VocalClip, track: VocalTrack?): Double =
        clip.startStep(project.stepsPerBar) +
            TrackMix.offsetSteps(
                (track?.offsetMs ?: 0.0) - project.vocalLatencyMs, project.bpm
            )

    /** A clip Play Vocals on the grid should sound (track filter + mute/solo). */
    private fun patternClipIncluded(clip: VocalClip): Boolean =
        clipAudible(clip) &&
            (patternVocalTrackId == null || clip.trackId == patternVocalTrackId) &&
            (auditionTrackId == null || clip.trackId == auditionTrackId)

    /** Earliest audible vocal's bar: Play Vocals starts there, with the grid. */
    private fun patternVocalFromBar(): Int? =
        project.vocalClips.filter { patternClipIncluded(it) }
            .minOfOrNull {
                kotlin.math.floor(
                    it.startStep(project.stepsPerBar) /
                        project.stepsPerBar.coerceIn(4, 32)
                ).toInt()
            }

    /** Where a vocal starts inside the grid loop, in steps. */
    private fun patternVocalOffsetSteps(
        clip: VocalClip, track: VocalTrack?, fromBar: Int
    ): Double = clipStartStep(clip, track) -
        fromBar * project.stepsPerBar.coerceIn(4, 32).toDouble()

    /**
     * Length of the Play-Vocals grid loop in steps: one whole grid,
     * or a whole number of grids covering the vocals, whichever is
     * longer. Just the grid when there are no audible vocals.
     */
    fun patternVocalLoopSteps(): Int {
        val grid = currentPattern()?.lengthSteps ?: GridLength.DEFAULT_STEPS
        if (!patternVocals || !includeVocalClips || !vocalsAudible()) {
            return GridLength.normalize(grid)
        }
        val fromBar = patternVocalFromBar() ?: return GridLength.normalize(grid)
        var extent = 0.0
        for (clip in project.vocalClips) {
            if (!patternClipIncluded(clip)) continue
            val track = TrackMix.trackFor(project, clip)
            val raw = vocalAudioFor(clip, track) ?: continue
            val end = patternVocalOffsetSteps(clip, track, fromBar) +
                raw.size / samplesPerStep()
            if (end > extent) extent = end
        }
        return GridLength.vocalLoopSteps(grid, extent)
    }

    private fun musicAudible(): Boolean =
        !respectTrackMix || (musicOverride ?: TrackMix.audible(project).music)

    private fun vocalsAudible(): Boolean =
        !respectTrackMix || (vocalsOverride ?: TrackMix.audible(project).vocals)

    private fun clipAudible(clip: VocalClip): Boolean {
        if (respectTrackMix && vocalsOverride == false) return false
        if (respectTrackMix && auditionTrackId != null) {
            // Auditioning one track by its Play button: that track
            // sounds even if it (or the vocals side) is muted in the
            // saved state, every other track is silent, and comp
            // mute/solo inside the track still counts. Nothing in
            // the project is changed to make this happen.
            if (clip.trackId != auditionTrackId || clip.mute) return false
            val anySolo = project.vocalClips.any {
                it.trackId == clip.trackId && it.solo
            }
            return !anySolo || clip.solo
        }
        if (onlyVocalTrackId != null) {
            // One track's stem: comp choices (take mute/solo) still
            // count, master/track mute does not silence the stem.
            if (clip.trackId != onlyVocalTrackId || clip.mute) return false
            val anySolo = project.vocalClips.any {
                it.trackId == clip.trackId && it.solo
            }
            return !anySolo || clip.solo
        }
        if (respectTrackMix && vocalsOverride != null) {
            // Override on: the saved master Vocals mute/solo is
            // bypassed for this play only, but each track's own
            // mute/solo and take comp choices still count — those
            // are hers and playing never rewrites them.
            if (vocalsOverride == false) return false
            val track = TrackMix.trackFor(project, clip)
            if (track != null) {
                val anyTrackSolo = project.vocalTracks.any { it.solo }
                if (track.mute || (anyTrackSolo && !track.solo)) return false
            }
            if (clip.mute) return false
            val anyTakeSolo = project.vocalClips.any {
                it.trackId == clip.trackId && it.solo
            }
            return !anyTakeSolo || clip.solo
        }
        return !respectTrackMix || TrackMix.clipAudible(project, clip)
    }

    var vocalAudio: Map<String, FloatArray> = vocalAudio
        set(value) {
            field = value
            stretchedVocalCache.clear()
        }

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
    private val liveVoices = HashMap<Long, Voice>()
    private val vocalPlaybacks = ArrayList<VocalPlayback>()
    private val clipPlaybacks = ArrayList<ClipPlayback>()
    private val processedClipCache =
        LinkedHashMap<String, FloatArray>(16, 0.75f, true)
    private var vocalInBuf = FloatArray(0)
    private var vocalOutBuf = FloatArray(0)

    private val chorus = Chorus(SAMPLE_RATE)
    private val delay = TempoDelay(SAMPLE_RATE)
    private val reverb = SchroederReverb(SAMPLE_RATE).apply { roomSize = 0.85f; damping = 0.4f }
    // Attack/release eased in the 3.31 glitch audit: 4/160 ms
    // pumped audibly when a vocal entered (mix RMS dipped
    // instead of rising); 10/250 ms measured clean.
    private val masterComp = Compressor(SAMPLE_RATE).apply {
        thresholdDb = -12.0; ratio = 3.0; attackMs = 10.0; releaseMs = 250.0; makeupDb = 1.5
    }
    private val limiter = Limiter(SAMPLE_RATE).apply { ceiling = 0.99f }

    // Reused work buffers (grown as needed, never shrunk).
    private var mixBuf = FloatArray(0)
    private var delayBus = FloatArray(0)
    private var reverbBus = FloatArray(0)
    private var chorusBus = FloatArray(0)
    private var duckBuf = FloatArray(0)
    private var duckEnv = 0f
    // Polyphony gain (3.32): lots of voices/keys at once each
    // at full volume summed far past full scale, so the master
    // compressor + limiter crushed them into distortion. The
    // mix now eases down smoothly as the sounding count grows
    // (1/sqrt above 10, so normal songs are untouched) and
    // eases back as notes end — clean and still loud.
    private var polyGain = 1f
    // Stolen voices finish their fade here (3.32): the voice
    // cap stays a hard cap (tests + weak-device CPU), but a
    // steal never clicks. Bounded, oldest tail dropped.
    private val tailVoices = ArrayList<Voice>()
    // Polyphony-gain timeline (3.32): target changes land at
    // note-onset sample offsets, so live (1024) and export
    // (4096) blocks render identically. Gain eases down in
    // ~30 ms, back up in ~300 ms so muting/stopping never
    // pumps the effect tail up.
    private var polyEventOffsets = IntArray(256)
    private var polyEventCounts = IntArray(256)
    private var polyEventCount = 0
    private var polyBaseEnds = IntArray(64)
    private var polyBaseWeights = FloatArray(64)
    private var polyBaseCount = 0
    private var polyDensity = 0f
    private fun polyTargetFor(sounding: Float): Float =
        if (sounding <= 10f) 1f
        else maxOf(0.3f, kotlin.math.sqrt(10f / sounding))
    private fun polyBaseAdd(endOffset: Int, weight: Float) {
        if (endOffset <= 0) return
        if (polyBaseCount >= polyBaseEnds.size) {
            polyBaseEnds = polyBaseEnds.copyOf(polyBaseEnds.size * 2)
            polyBaseWeights = polyBaseWeights.copyOf(
                polyBaseWeights.size * 2)
        }
        polyBaseEnds[polyBaseCount] = endOffset
        polyBaseWeights[polyBaseCount] = weight
        polyBaseCount++
    }
    // Onset-density timeline (3.32): each note onset adds to a
    // density that decays with a ~0.35 s tail, so the estimate
    // of "how much is sounding" depends only on musical time,
    // never on the caller's block size (live 1024 and export
    // 4096 render identically). Long vocal/clip/synth parts
    // count by their exact end offset in the block.
    private fun buildPolyEvents(numSamples: Int) {
        polyEventCount = 0
        polyBaseCount = 0
        fun push(offset: Int, count: Int) {
            if (count <= 0) return
            if (polyEventCount >= polyEventOffsets.size) {
                polyEventOffsets = polyEventOffsets.copyOf(
                    polyEventOffsets.size * 2)
                polyEventCounts = polyEventCounts.copyOf(
                    polyEventCounts.size * 2)
            }
            polyEventOffsets[polyEventCount] = offset
            polyEventCounts[polyEventCount] = count
            polyEventCount++
        }
        var i = 0
        while (i < scheduled.size) {
            val offset = scheduled[i].offsetSamples
                .coerceIn(0, numSamples)
            var added = 0
            while (i < scheduled.size &&
                scheduled[i].offsetSamples.coerceIn(0, numSamples) == offset) {
                if (!scheduled[i].duckOnly) added++
                i++
            }
            push(offset, added)
        }
        for (live in pendingLive) {
            push(live.startSampleOffset
                .coerceIn(0, maxOf(0, numSamples - 1)), 1)
        }
        // Events must be in offset order for the master walk;
        // scheduled already is, live keys are appended after.
        var a = 1
        while (a < polyEventCount) {
            var b = a
            while (b > 0 &&
                polyEventOffsets[b] < polyEventOffsets[b - 1]) {
                val to = polyEventOffsets[b]
                polyEventOffsets[b] = polyEventOffsets[b - 1]
                polyEventOffsets[b - 1] = to
                val tc = polyEventCounts[b]
                polyEventCounts[b] = polyEventCounts[b - 1]
                polyEventCounts[b - 1] = tc
                b--
            }
            a++
        }
        for (vp in vocalPlaybacks) polyBaseAdd(
            vp.raw.size + vp.tail() - vp.posSamples, 1f)
        for (cp in clipPlaybacks) polyBaseAdd(
            cp.audio.size / 2 - cp.posSamples, 1f)
    }
    private val panTmp = FloatArray(2)
    private var splitsBuf = IntArray(64)

    private val scheduled = ArrayList<ScheduledNote>()
    private val pendingLive = ArrayList<LiveNote>()

    /**
     * Start a vocal take unless that exact take is already
     * sounding: a take longer than the loop/song must not stack
     * a fresh live processor on itself every cycle.
     */
    private fun addVocalPlayback(
        clip: VocalClip, raw: FloatArray, posSamples: Int, track: VocalTrack?
    ) {
        if (vocalPlaybacks.any { it.clip === clip }) return
        vocalPlaybacks.add(VocalPlayback(clip, raw, posSamples, track))
    }

    private fun addClipPlayback(audio: FloatArray, posSamples: Int, clip: AudioClip) {
        if (clipPlaybacks.any { it.clip === clip }) return
        clipPlaybacks.add(ClipPlayback(audio, posSamples, clip))
    }

    fun samplesPerStep(): Double {
        val bpm = if (project.bpm.isFinite()) project.bpm else 140.0
        return SAMPLE_RATE * 60.0 / bpm.coerceIn(30.0, 300.0) / 4.0
    }

    fun currentPattern(): Pattern? = project.patterns.getOrNull(patternIndex)

    fun seekStep(step: Double) {
        patternFinished = false
        playheadStep = if (step.isFinite()) {
            step.coerceIn(0.0, 1_000_000.0)
        } else 0.0
        voices.clear()
        liveVoices.clear()
        vocalPlaybacks.clear()
        clipPlaybacks.clear()
        duckEnv = 0f
        // If seeking into the middle of a vocal clip, start it mid-clip.
        if (mode == PlayMode.PATTERN && patternVocals &&
            includeVocalClips && vocalsAudible()
        ) {
            val fromBar = patternVocalFromBar()
            if (fromBar != null) for (clip in project.vocalClips) {
                if (!patternClipIncluded(clip)) continue
                val track = TrackMix.trackFor(project, clip)
                val raw = vocalAudioFor(clip, track) ?: continue
                val offsetSteps = playheadStep -
                    patternVocalOffsetSteps(clip, track, fromBar)
                if (offsetSteps > 0) {
                    val offsetSamples = (offsetSteps * samplesPerStep())
                        .roundToLong()
                    if (offsetSamples < raw.size + SAMPLE_RATE * 2L) {
                        addVocalPlayback(clip, raw,
                            offsetSamples.toInt(), track)
                    }
                }
            }
        }
        // Seeking into the middle of a Held Tone: it joins at the
        // right bend point, already sustaining (no attack, no
        // retrigger). At a loop-region start the scheduler does
        // this instead, so it is not doubled.
        val regionAtSeek = loopRegion()
        if (musicAudible() && !muteInstruments &&
            !(regionAtSeek != null && step == regionAtSeek.first.toDouble())) {
            val spsSeek = samplesPerStep()
            fun joinHeld(channel: Channel, channelIndex: Int,
                         note: NoteEvent, noteStep: Double) {
                val len = finiteOr(note.lengthSteps, 16.0)
                    .coerceIn(1.0, 256.0)
                if (noteStep.isFinite() && step > noteStep &&
                    step < noteStep + len) {
                    val voice = Voice.fromChannel(
                        automatedChannel(channel, channelIndex, step),
                        note.midi, note.velocity,
                        (len * finiteOr(note.blockLength, 1.0)
                            .coerceIn(0.05, 8.0) * spsSeek)
                            .roundToLong().coerceAtLeast(1),
                        sampleData = sampleFor(channel),
                        sampleOffsetSec = note.sampleOffsetSec,
                        note = note,
                        sampleRootOverride = sampleRootFor(channel),
                        heldSamplesPerStep = spsSeek,
                        startAgeSamples = ((step - noteStep) * spsSeek)
                            .roundToLong(),
                        heldChannelOverride = channel
                    )
                    addVoice(voice)
                }
            }
            if (mode == PlayMode.PATTERN) {
                currentPattern()?.let { pat ->
                    val anySolo = pat.channels.any { it.solo }
                    for ((ci, ch) in pat.channels.withIndex()) {
                        if (ch.mute || (anySolo && !ch.solo)) continue
                        if (soloChannelIndex != null && ci != soloChannelIndex) continue
                        if (soloChannel != null && ch.instrument != soloChannel) continue
                        for (n in ch.notes) if (n.held) {
                            joinHeld(ch, ci, n, n.startStep +
                                TrackMix.offsetSteps(project.musicOffsetMs, project.bpm))
                        }
                    }
                }
            } else {
                val spb = project.stepsPerBar.coerceIn(4, 32)
                for (block in project.blocks) {
                    val pat = project.patterns.getOrNull(block.patternIndex)
                        ?: continue
                    val anySolo = pat.channels.any { it.solo }
                    for ((ci, ch) in pat.channels.withIndex()) {
                        if (ch.mute || (anySolo && !ch.solo)) continue
                        if (soloChannelIndex != null && ci != soloChannelIndex) continue
                        if (soloChannel != null && ch.instrument != soloChannel) continue
                        for (n in ch.notes) if (n.held) {
                            joinHeld(ch, ci, n, block.startBar * spb +
                                n.startStep + TrackMix.offsetSteps(
                                    project.musicOffsetMs, project.bpm))
                        }
                    }
                }
            }
        }
        if (mode == PlayMode.SONG && includeVocalClips && vocalsAudible()) {
            for (clip in project.vocalClips) {
                if (!clipAudible(clip)) continue
                val track = TrackMix.trackFor(project, clip)
                val clipStart = clipStartStep(clip, track)
                val raw = vocalAudioFor(clip, track) ?: continue
                val offsetSteps = playheadStep - clipStart
                if (offsetSteps > 0) {
                    val offsetSamples = (offsetSteps * samplesPerStep())
                        .roundToLong()
                    if (offsetSamples < raw.size + SAMPLE_RATE * 2L) {
                        addVocalPlayback(clip, raw,
                            offsetSamples.toInt(), track)
                    }
                }
            }
            if (includeAudioClips && musicAudible()) for (clip in project.audioClips) {
                if (!SampleRows.audible(project, clip)) continue
                val clipStart = clip.startBar * project.stepsPerBar.coerceIn(4, 32) +
                    clip.startStepOffset +
                    TrackMix.offsetSteps(project.musicOffsetMs, project.bpm)
                val audio = processedClip(clip) ?: continue
                val offsetSteps = playheadStep - clipStart
                if (offsetSteps > 0) {
                    val offsetSamples = (offsetSteps * samplesPerStep())
                        .roundToLong()
                    if (offsetSamples < audio.size / 2) {
                        addClipPlayback(audio, offsetSamples.toInt(), clip)
                    }
                }
            }
        }
    }

    fun reset() {
        seekStep(0.0)
        chorus.reset(); delay.reset(); reverb.reset()
        masterComp.reset(); limiter.reset()
        polyGain = 1f
        tailVoices.clear()
        polyDensity = 0f
    }

    fun stopAllNotes() {
        for (v in voices) v.noteOff()
        liveVoices.clear()
        vocalPlaybacks.clear()
        clipPlaybacks.clear()
    }

    fun liveNoteOn(
        instrument: InstrumentId, midi: Int, velocity: Float = 0.9f,
        channelIndex: Int = -1
    ) {
        val midi = midi.coerceIn(0, 127)
        val velocity = finiteOr(velocity, 0.9f).coerceIn(0f, 2f)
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
                glideFromMidi = lastPitch[glideKey]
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

    fun liveNoteOff(instrument: InstrumentId, midiIn: Int) {
        val midi = midiIn.coerceIn(0, 127)
        val key = instrument.ordinal * 1000L + midi
        liveVoices.remove(key)?.noteOff()
        liveNoteCallback?.invoke(instrument, midi, 0f, playheadStep, false)
    }

    /** Queue a live note to start [LiveNote.startSampleOffset] into the next block. */
    fun queueLiveNote(note: LiveNote) {
        if (pendingLive.size < 1024) pendingLive.add(note)
    }

    private fun channelFor(instrument: InstrumentId): Channel {
        val pattern = currentPattern()
        return pattern?.channel(instrument) ?: Channel(instrument)
    }

    /**
     * Simultaneous-voice ceiling right now. Starts at
     * [MAX_VOICES]; the realtime player lowers it when rendering
     * is eating too much of the phone (see
     * [ResourceGuards.voiceCapForCpu]) so a dense chorus sheds
     * old voices instead of starving everything else.
     */
    @Volatile var voiceCap: Int = MAX_VOICES

    /** Shed voices adaptively by render load (percent of real time). */
    fun setVoiceCapForCpu(cpuPercent: Float) {
        voiceCap = ResourceGuards.voiceCapForCpu(cpuPercent)
    }

    internal val activeVoiceCount: Int get() = voices.size
    internal val processedClipCacheSize: Int get() = processedClipCache.size
    internal val processedClipCacheFloats: Long
        get() = processedClipCache.values.sumOf { it.size.toLong() }
    internal val stretchedVocalCacheSize: Int get() = stretchedVocalCache.size
    internal val stretchedVocalCacheFloats: Long
        get() = stretchedVocalCache.values.sumOf { it.size.toLong() }
    internal val vocalPlaybackCount: Int get() = vocalPlaybacks.size
    internal val clipPlaybackCount: Int get() = clipPlaybacks.size

    /**
     * Put into a bounded cache: at most [MAX_CACHE_ENTRIES]
     * entries and [MAX_CACHE_FLOATS] floats total, oldest
     * (least recently used) evicted first. A single entry bigger
     * than the whole budget is kept alone rather than dropped,
     * so a long clip still plays from cache.
     */
    private fun putBounded(
        cache: LinkedHashMap<String, FloatArray>, key: String, value: FloatArray
    ) {
        cache[key] = value
        var total = cache.values.sumOf { it.size.toLong() }
        val iter = cache.entries.iterator()
        while (iter.hasNext() &&
            (cache.size > MAX_CACHE_ENTRIES || total > MAX_CACHE_FLOATS)
        ) {
            val entry = iter.next()
            if (entry.key == key) break
            total -= entry.value.size
            iter.remove()
        }
    }

    /**
     * Retrigger choke (v2.3.9): the same sound at the same note
     * starting again (metal chugs, 16th bass, fast drums) fades
     * the old voice out in ~30 ms instead of stacking another
     * full processor chain on top of it. Held Tones, held live
     * keys and previews are never choked, and a Held Tone or
     * live key starting never chokes anything.
     */
    private fun chokeRetriggers(newVoice: Voice) {
        if (newVoice.isHeldTone || newVoice.isLiveHeld || newVoice.isPreviewHeld) return
        for (v in voices) {
            if (v !== newVoice && !v.finished && !v.isReleased &&
                !v.isHeldTone && !v.isLiveHeld && !v.isPreviewHeld &&
                v.instrument == newVoice.instrument && v.midi == newVoice.midi
            ) v.releaseQuick()
        }
    }

    private fun addVoice(voice: Voice) {
        val cap = voiceCap.coerceIn(1, MAX_VOICES)
        while (voices.size >= cap) {
            // Steal the QUIETEST voice that is not a held live
            // note and fade it out (3.32). The old code removed
            // the oldest voice instantly — a click/chop exactly
            // when the grid got dense — and could cut a loud
            // lead while a silent tail kept its slot. Only
            // force-remove when fading voices pile past a small
            // allowance, so CPU stays bounded on a weak phone.
            var victim: Voice? = null
            var victimLevel = Float.MAX_VALUE
            for (v in voices) {
                if (v.isLiveHeld) continue
                val level = v.stealLevel()
                if (level < victimLevel) { victimLevel = level; victim = v }
            }
            if (victim == null) {
                for (v in voices) {
                    val level = v.stealLevel()
                    if (level < victimLevel) { victimLevel = level; victim = v }
                }
            }
            val chosen = victim ?: voices[0]
            voices.remove(chosen)
            chosen.releaseQuick()
            if (tailVoices.size >= 8) tailVoices.removeAt(0)
            tailVoices.add(chosen)
        }
        voices.add(voice)
    }

    private fun processedClip(clip: AudioClip): FloatArray? {
        val raw = clipAudio[clip.fileName] ?: return null
        val p = clip.params
        val key = clip.fileName + "|" + clip.trimStartSec + "|" + clip.trimEndSec + "|" +
            clip.loopCount + "|" + clip.pitchSemitones + "|" + clip.speed + "|" +
            clip.useVocalPreset + "|" + clip.preset.name + "|" +
            "${p.cluster},${p.grit},${p.metal},${p.space},${p.monster},${p.words}," +
            "${p.pitchShift},${p.correctionStrength},${p.distortionAmount},${p.reverse}" +
            "|" + clip.reversed + "|" + clip.stretch + "|" + clip.fadeInSec +
            "|" + clip.fadeOutSec +
            "|" + project.bpm
        processedClipCache[key]?.let { return it }
        val processed = AudioTools.renderClip(clip, raw, project.bpm)
        putBounded(processedClipCache, key, processed)
        return processed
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
        scheduled.clear()
        val region = loopRegion()
        if (region == null) {
            scheduleInternal(startStep, endStep, sps, 0.0)
        } else {
            // Map this block onto the region, wrapping inside the
            // block when it crosses the end number: notes/vocals
            // after the end come from the start number again, at
            // exactly the right sample.
            var mapped = startStep
            var consumed = 0.0
            val total = endStep - startStep
            while (consumed < total - 1e-9) {
                val segLen = minOf(total - consumed, region.second - mapped)
                if (segLen <= 0.0) break
                scheduleInternal(mapped, mapped + segLen, sps, consumed,
                    regionStartSegment = mapped == region.first.toDouble())
                consumed += segLen
                mapped = region.first.toDouble()
            }
        }
        scheduled.sortBy { it.offsetSamples }
    }

    private fun scheduleInternal(
        startStep: Double, endStep: Double, sps: Double,
        offsetSteps: Double,
        regionStartSegment: Boolean = false
    ) {
        if (mode == PlayMode.PATTERN) {
            val pattern = currentPattern() ?: return
            // Even loop length: choices exact, odd lengths round up
            // (the UI normalizes on load; this keeps the engine
            // consistent even before that).
            val len = GridLength.normalize(pattern.lengthSteps).toDouble()
            if (GridLength.isFull(pattern.lengthSteps)) {
                // Full: whole-song grid, plays through ONCE, no loop.
                if (startStep < len) {
                    collectPatternNotes(pattern, 0.0, startStep, endStep, sps, offsetSteps, regionStartSegment)
                    scheduleSampleRows(0.0, startStep, endStep, sps, offsetSteps)
                    if (patternVocals && includeVocalClips && vocalsAudible()) {
                        val fromBar = patternVocalFromBar()
                        if (fromBar != null) for (clip in project.vocalClips) {
                            if (!patternClipIncluded(clip)) continue
                            val track = TrackMix.trackFor(project, clip)
                            val clipStep = patternVocalOffsetSteps(clip, track, fromBar)
                            if (clipStep >= startStep && clipStep < endStep) {
                                val raw = vocalAudioFor(clip, track) ?: continue
                                val offset = ((clipStep - startStep + offsetSteps) * sps).roundToInt()
                                addVocalPlayback(clip, raw, -offset, track)
                            }
                        }
                    }
                }
            } else if (patternVocals && includeVocalClips && vocalsAudible()) {
                // Vocals + grid together: the grid repeats every
                // [len] steps under the vocals, the vocals start
                // once per even loop, both restart together.
                val loop = patternVocalLoopSteps().toDouble()
                val fromBar = patternVocalFromBar()
                var cycleStart = Math.floor(startStep / loop) * loop
                while (cycleStart < endStep) {
                    var gridStart = cycleStart
                    while (gridStart < cycleStart + loop) {
                        collectPatternNotes(
                            pattern, gridStart, startStep, endStep, sps,
                            offsetSteps, regionStartSegment
                        )
                        gridStart += len
                    }
                    if (fromBar != null) for (clip in project.vocalClips) {
                        if (!patternClipIncluded(clip)) continue
                        val track = TrackMix.trackFor(project, clip)
                        val clipStep = cycleStart +
                            patternVocalOffsetSteps(clip, track, fromBar)
                        if (clipStep >= startStep && clipStep < endStep) {
                            val raw = vocalAudioFor(clip, track) ?: continue
                            val offset = ((clipStep - startStep + offsetSteps) * sps).roundToInt()
                            addVocalPlayback(clip, raw, -offset, track)
                        }
                    }
                    scheduleSampleRows(cycleStart, startStep, endStep, sps, offsetSteps)
                    cycleStart += loop
                }
            } else {
                var cycleStart = Math.floor(startStep / len) * len
                while (cycleStart < endStep) {
                    collectPatternNotes(pattern, cycleStart, startStep, endStep, sps, offsetSteps, regionStartSegment)
                    scheduleSampleRows(cycleStart, startStep, endStep, sps, offsetSteps)
                    cycleStart += len
                }
            }
        } else {
            val songSteps = project.songLengthBars() * project.stepsPerBar.coerceIn(4, 32).toDouble()
            if (songSteps <= 0) return
            var cycleStart = if (loopSong) Math.floor(startStep / songSteps) * songSteps else 0.0
            while (cycleStart < endStep) {
                for (block in project.blocks) {
                    val pattern = project.patterns.getOrNull(block.patternIndex) ?: continue
                    val blockStart = cycleStart + block.startBar * project.stepsPerBar.coerceIn(4, 32)
                    collectPatternNotes(pattern, blockStart, startStep, endStep, sps, offsetSteps, regionStartSegment)
                }
                // Imported audio clip starts.
                if (includeAudioClips && musicAudible()) for (clip in project.audioClips) {
                if (!SampleRows.audible(project, clip)) continue
                    val clipStep = cycleStart + clip.startBar * project.stepsPerBar.coerceIn(4, 32) +
                        clip.startStepOffset +
                        TrackMix.offsetSteps(project.musicOffsetMs, project.bpm)
                    if (clipStep >= startStep && clipStep < endStep) {
                        val audio = processedClip(clip) ?: continue
                        val offset = ((clipStep - startStep + offsetSteps) * sps).roundToInt()
                        addClipPlayback(audio, -offset, clip)
                    }
                }
                // Vocal clip starts.
                if (includeVocalClips && vocalsAudible()) for (clip in project.vocalClips) {
                    if (!clipAudible(clip)) continue
                    val track = TrackMix.trackFor(project, clip)
                    val clipStep = cycleStart + clipStartStep(clip, track)
                    if (clipStep >= startStep && clipStep < endStep) {
                        val raw = vocalAudioFor(clip, track) ?: continue
                        val offset = ((clipStep - startStep + offsetSteps) * sps).roundToInt()
                        addVocalPlayback(clip, raw, -offset, track)
                    }
                }
                if (!loopSong) break
                cycleStart += songSteps
            }
        }
    }

    /** Sample-row blocks (3.31) start on their grid square in
     *  Pattern mode too, like vocal blocks. Playlist clips
     *  (rowId 0) do not play in Pattern mode, as before. */
    private fun scheduleSampleRows(
        cycleStart: Double, startStep: Double, endStep: Double,
        sps: Double, offsetSteps: Double
    ) {
        if (!includeAudioClips || !musicAudible()) return
        for (clip in project.audioClips) {
            if (clip.rowId == 0) continue
            if (!SampleRows.audible(project, clip)) continue
            val clipStep = cycleStart + SampleRows.blockStartStep(project, clip)
            if (clipStep >= startStep && clipStep < endStep) {
                val audio = processedClip(clip) ?: continue
                val offset = ((clipStep - startStep + offsetSteps) * sps)
                    .roundToInt()
                addClipPlayback(audio, -offset, clip)
            }
        }
    }

    private fun collectPatternNotes(
        pattern: Pattern, patternStartStep: Double,
        startStep: Double, endStep: Double, sps: Double,
        offsetSteps: Double = 0.0,
        regionStartSegment: Boolean = false
    ) {
        if (muteInstruments) return
        if (!musicAudible()) return
        val anySolo = pattern.channels.any { it.solo }
        for ((channelIndex, channel) in pattern.channels.withIndex()) {
            // In a bass stem the kick still drives the sidechain duck,
            // silently, so the stem pumps exactly like it does in the mix.
            val bassStem = soloChannel?.category == InstrumentCategory.BASS ||
                (soloChannelIndex != null &&
                    pattern.channels.getOrNull(soloChannelIndex!!)?.instrument?.category ==
                    InstrumentCategory.BASS)
            val duckSource = bassStem && channel.instrument.name.contains("KICK")
            if (soloChannelIndex != null && channelIndex != soloChannelIndex &&
                !duckSource) continue
            if (soloChannel != null && channel.instrument != soloChannel && !duckSource) continue
            if (channel.mute) continue
            if (anySolo && !channel.solo && !duckSource) continue
            val anyLayerSolo = project.beatboxLayers.any { it.solo }
            for (note in channel.notes) {
                // Notes past the end of a shortened grid are kept in
                // the song but do not play (and never spill into the
                // next loop) until the grid is made longer again.
                if (!note.startStep.isFinite() || note.startStep < 0 ||
                    note.startStep >= pattern.lengthSteps) {
                    continue
                }
                if (note.layerId != 0) {
                    val layer = project.beatboxLayers.firstOrNull { it.id == note.layerId }
                    if (layer != null && (layer.mute || (anyLayerSolo && !layer.solo))) continue
                }
                var effectiveStart = note.startStep +
                    TrackMix.offsetSteps(project.musicOffsetMs, project.bpm)
                val wholeStep = kotlin.math.floor(note.startStep).toInt()
                if (wholeStep % 2 == 1) {
                    effectiveStart += finiteOr(project.swing, 0f)
                        .coerceIn(0f, 0.6f)
                }
                if (finiteOr(project.humanize, 0f) > 0.001f) {
                    // Deterministic per-note offset (exports match playback).
                    var h = (channelIndex * 1000003L + note.midi * 9176L +
                        (note.startStep * 100).toLong() * 131L)
                    h = h xor (h ushr 33); h *= -49064778989728563L
                    val rnd = ((h ushr 40) % 10000) / 10000.0
                    effectiveStart += (rnd - 0.5) * 0.24 *
                        finiteOr(project.humanize, 0f).coerceIn(0f, 1f)
                }
                val noteStep = patternStartStep + effectiveStart
                if (noteStep >= startStep && noteStep < endStep) {
                    val offset = ((noteStep - startStep + offsetSteps) * sps).roundToInt()
                    scheduled.add(ScheduledNote(offset, channel, channelIndex, note, duckOnly = duckSource))
                } else if (regionStartSegment && note.held && !duckSource &&
                    noteStep < startStep &&
                    noteStep + finiteOr(note.lengthSteps, 16.0)
                        .coerceIn(1.0, 256.0) > startStep
                ) {
                    // Held Tone started before the Section Loop's
                    // first number and runs into it: join at the
                    // loop start, at the right bend point, already
                    // sustaining — never silent, never doubled.
                    val offset = (offsetSteps * sps).roundToInt()
                    scheduled.add(ScheduledNote(
                        offset, channel, channelIndex, note,
                        startAgeSamples = ((startStep - noteStep) * sps)
                            .roundToLong()))
                }
            }
        }
    }

    /** Channel copy with automation lane + bus level applied at a song step. */
    private fun automatedChannel(channel: Channel, channelIndex: Int, songStep: Double): Channel {
        val busLevel = if (channel.bus.isNotEmpty()) {
            finiteOr(project.busLevels[channel.bus] ?: 1f, 1f)
                .coerceIn(0f, 10f)
        } else 1f
        if (project.automation.isEmpty() && busLevel == 1f) return channel
        val lanes = project.automation.filter { it.channelIndex == channelIndex }
        if (lanes.isEmpty() && busLevel == 1f) return channel
        val copy = channel.copy()
        copy.notes.clear()
        copy.volume = finiteOr(copy.volume, 0.85f).coerceIn(0f, 10f) *
            busLevel
        for (lane in lanes) {
            val rawValue = lane.valueAt(songStep) ?: continue
            val value = finiteOr(rawValue, 0f)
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
    /**
     * Render one block of any size. Voices are rendered in
     * segments split at note onsets and the loop boundary
     * (3.31 glitch audit): before, existing voices rendered
     * the whole block before new voices choked them, so
     * retrigger/choke landed differently in live 1024-frame
     * buffers than in 4096-frame export blocks (measured max
     * sample difference 0.046). Segmenting makes every block
     * size render the same audio, with no render-ahead delay
     * on live slider moves.
     */
    fun renderBlock(numSamplesIn: Int): FloatArray =
        renderBlockInternal(numSamplesIn, copyResult = true)

    /**
     * Render into a caller-owned buffer (3.32): the realtime
     * player reuses one array instead of allocating a fresh
     * block 47 times a second and feeding the GC mid-song.
     * Returns frames rendered.
     */
    fun renderBlockInto(out: FloatArray, numSamplesIn: Int): Int {
        val numSamples = numSamplesIn.coerceIn(0, SAMPLE_RATE * 60)
        if (numSamples <= 0 || out.size < numSamples * 2) return 0
        val view = renderBlockInternal(numSamples, copyResult = false)
        view.copyInto(out, 0, 0, numSamples * 2)
        return numSamples
    }

    private fun renderBlockInternal(
        numSamplesIn: Int, copyResult: Boolean
    ): FloatArray {
        // Never throw on the audio thread for a nonsense count.
        // Capped at 60 seconds (cross-share):
        // Int.MAX_VALUE used to overflow the buffer maths.
        val numSamples = numSamplesIn.coerceIn(0, SAMPLE_RATE * 60)
        if (numSamples <= 0) return FloatArray(0)
        ensureBuffers(numSamples)
        mixBuf.fill(0f, 0, numSamples * 2)
        delayBus.fill(0f, 0, numSamples * 2)
        reverbBus.fill(0f, 0, numSamples * 2)
        chorusBus.fill(0f, 0, numSamples * 2)

        val sps = samplesPerStep()
        // Loop Region: if the playhead is outside the two numbers
        // (just turned on, numbers changed live, or play pressed),
        // jump to the start number so music+vocals replay the part
        // in-between. seekStep starts vocals mid-clip, in sync.
        val regionNow = loopRegion()
        if (regionNow != null &&
            (playheadStep < regionNow.first || playheadStep >= regionNow.second)
        ) {
            seekStep(regionNow.first.toDouble())
        }
        val startStep = playheadStep
        val endStep = startStep + numSamples / sps
        schedule(startStep, endStep, sps)
        buildPolyEvents(numSamples)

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

        // Loop boundary inside this block (Section Loop end, grid
        // loop point, or song loop point): a Held Tone crossing it
        // fades smoothly at the boundary and retriggers fresh from
        // its start square on the next cycle (the scheduler adds
        // that retrigger) — one constant tone, never two stacked.
        // Normal notes' tails cross exactly as before. Offline
        // export (loopSong off, no region) has no boundary.
        val boundaryStep: Double? = when {
            regionNow != null -> regionNow.second.toDouble()
            !loopSong -> null
            mode == PlayMode.PATTERN -> {
                val pat = currentPattern()
                if (pat == null || GridLength.isFull(pat.lengthSteps)) null
                else GridLength.normalize(pat.lengthSteps).toDouble()
            }
            else -> {
                val ss = project.songLengthBars() *
                    project.stepsPerBar.coerceIn(4, 32).toDouble()
                if (ss > 0) ss else null
            }
        }
        // Inclusive end: the loop boundary can land exactly
        // on a block edge; it must still release/retrigger
        // there, not slip between blocks.
        val boundaryOffset: Int = if (boundaryStep != null &&
            startStep < boundaryStep && boundaryStep <= endStep) {
            ((boundaryStep - startStep) * sps).roundToInt()
                .coerceIn(1, numSamples)
        } else -1

        // Voices render in segments split at onsets + boundary,
        // so choke/retrigger/release land at the exact sample
        // whatever the caller's block size (see renderBlock).
        fun renderVoicesSegment(from: Int, to: Int) {
            if (to <= from) return
            val iter = voices.iterator()
            while (iter.hasNext()) {
                val voice = iter.next()
                voice.render(mixBuf, delayBus, reverbBus, chorusBus,
                    from, to - from, duckBuf)
                if (voice.finished) iter.remove()
            }
            val tailIter = tailVoices.iterator()
            while (tailIter.hasNext()) {
                val voice = tailIter.next()
                voice.render(mixBuf, delayBus, reverbBus, chorusBus,
                    from, to - from, duckBuf)
                if (voice.finished) tailIter.remove()
            }
        }
        fun releaseHeldAtBoundary() {
            for (voice in voices) {
                if (voice.isHeldTone && !voice.isPreviewHeld) {
                    voice.releaseQuick()
                }
            }
        }
        // Onset offsets in order, boundary included as a split.
        // Reused array + sort (3.32): a sorted set allocated
        // tree nodes on every audio block.
        var splitCount = 0
        fun addSplit(v: Int) {
            if (splitCount >= splitsBuf.size) {
                splitsBuf = splitsBuf.copyOf(splitsBuf.size * 2)
            }
            splitsBuf[splitCount++] = v
        }
        for (s in scheduled) {
            if (!s.duckOnly) addSplit(
                s.offsetSamples.coerceIn(0, numSamples))
        }
        for (live in pendingLive) {
            addSplit(live.startSampleOffset
                .coerceIn(0, maxOf(0, numSamples - 1)))
        }
        if (boundaryOffset in 1..numSamples) addSplit(boundaryOffset)
        java.util.Arrays.sort(splitsBuf, 0, splitCount)
        var segmentPos = 0
        var prevSplit = -1
        for (splitIndex in 0 until splitCount) {
            val split = splitsBuf[splitIndex]
            if (split == prevSplit) continue
            prevSplit = split
            renderVoicesSegment(segmentPos, split)
            segmentPos = split
            if (split == boundaryOffset) releaseHeldAtBoundary()
            // New sequenced voices starting exactly here.
            for (s in scheduled) {
                if (s.duckOnly || split >= numSamples) continue
                if (s.offsetSamples.coerceIn(0, numSamples) != split) {
                    continue
                }
                val gate = (finiteOr(s.note.lengthSteps, 1.0)
                    .coerceIn(0.01, 4096.0) *
                    finiteOr(s.note.blockLength, 1.0)
                        .coerceIn(0.05, 8.0) * sps)
                    .roundToLong().coerceAtLeast(1)
                val glideKey = glideKey(
                    s.channelIndex, s.channel.instrument)
                val voice = Voice.fromChannel(
                    automatedChannel(s.channel, s.channelIndex,
                        startStep + s.offsetSamples / sps),
                    s.note.midi, s.note.velocity, gate,
                    sampleData = sampleFor(s.channel),
                    sampleOffsetSec = s.note.sampleOffsetSec,
                    note = s.note,
                    glideFromMidi = lastPitch[glideKey],
                    sampleRootOverride = sampleRootFor(s.channel),
                    heldSamplesPerStep = sps,
                    startAgeSamples = s.startAgeSamples,
                    heldChannelOverride = s.channel
                )
                lastPitch[glideKey] =
                    s.note.midi.coerceIn(0, 127).toDouble()
                chokeRetriggers(voice)
                addVoice(voice)
            }
            // Queued live voices starting exactly here.
            for (live in pendingLive) {
                if (live.startSampleOffset.coerceIn(
                        0, maxOf(0, numSamples - 1)) != split) continue
                val channel = channelFor(live.instrument)
                val gate = if (live.held) Long.MAX_VALUE
                    else (sps * 2).roundToLong()
                val voice = Voice.fromChannel(
                    channel, live.midi, live.velocity, gate,
                    sampleData = sampleFor(channel),
                    sampleRootOverride = sampleRootFor(channel)
                )
                chokeRetriggers(voice)
                addVoice(voice)
                if (live.instrument.name.contains("KICK")) {
                    duckEnv = 1f
                }
            }
        }
        renderVoicesSegment(segmentPos, numSamples)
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
            val vIter = vocalPlaybacks.iterator()
            while (vIter.hasNext()) {
                val vp = vIter.next()
                if (!clipAudible(vp.clip)) {
                    // Muted/soloed away mid-play: keep time, stay silent,
                    // so unmuting lands back in place.
                    vp.posSamples += numSamples
                    if (vp.posSamples >= vp.raw.size + vp.tail()) vIter.remove()
                    continue
                }
                // The track's own effects shape every take on it.
                // With an effect stack, every layer is heard in
                // order, live; empty stack = single preset as before.
                val params = vp.params()
                val layers = vp.stack()
                val reverse = if (layers.isEmpty()) params.reverse
                    else VocalStack.reverseFirst(layers)
                vp.processor.setPreset(vp.preset())
                val raw = vp.raw
                for (i in 0 until numSamples) {
                    val pos = vp.posSamples + i
                    vocalInBuf[i] = if (pos in raw.indices) {
                        if (reverse) raw[raw.size - 1 - pos] else raw[pos]
                    } else 0f
                }
                if (layers.isEmpty()) {
                    vp.processor.processBlock(
                        vocalInBuf, 0, numSamples, params, project.bpm, vocalOutBuf, 0
                    )
                } else {
                    // Snapshot the list so a UI edit mid-block
                    // cannot change it under the audio thread.
                    vp.stackProcessor.processBlock(
                        vocalInBuf, 0, numSamples, layers.toList(),
                        project.bpm, vocalOutBuf, 0
                    )
                }
                val volume = finiteOr(vp.clip.volume, 0.9f)
                    .coerceIn(0f, 10f) *
                    finiteOr(vp.track?.volume ?: 1f, 1f).coerceIn(0f, 10f)
                Dsp.panGains(finiteOr(vp.track?.pan ?: 0f, 0f)
                    .coerceIn(-1f, 1f), panTmp)
                val gainL = volume * panTmp[0] * 1.4142f
                val gainR = volume * panTmp[1] * 1.4142f
                // Clip fades (3.26): fade in/out per clip, so an
                // overlaid part can crossfade over another. Same
                // code live and in export.
                val fadeIn = finiteOr(vp.clip.fadeInSec, 0.0)
                    .coerceIn(0.0, 86400.0)
                val fadeOut = finiteOr(vp.clip.fadeOutSec, 0.0)
                    .coerceIn(0.0, 86400.0)
                if (fadeIn <= 0.0 && fadeOut <= 0.0) {
                    for (i in 0 until numSamples) {
                        mixBuf[i * 2] += vocalOutBuf[i * 2] * gainL
                        mixBuf[i * 2 + 1] += vocalOutBuf[i * 2 + 1] * gainR
                    }
                } else {
                    val durSec = raw.size.toDouble() / SAMPLE_RATE
                    for (i in 0 until numSamples) {
                        val posSec = (vp.posSamples + i).toDouble() /
                            SAMPLE_RATE
                        val g = VocalClipEdit.fadeGain(
                            posSec, durSec, fadeIn, fadeOut)
                        mixBuf[i * 2] += vocalOutBuf[i * 2] * gainL * g
                        mixBuf[i * 2 + 1] +=
                            vocalOutBuf[i * 2 + 1] * gainR * g
                    }
                }
                vp.posSamples += numSamples
                if (vp.posSamples >= raw.size + vp.tail()) {
                    vIter.remove()
                }
            }
        }

        // Imported audio clip playback (volume/pan + effect sends).
        val cIter = clipPlaybacks.iterator()
        while (cIter.hasNext()) {
            val cp = cIter.next()
            if (!musicAudible()) {
                cp.posSamples += numSamples
                if (cp.posSamples >= cp.audio.size / 2) cIter.remove()
                continue
            }
            val clip = cp.clip
            val totalSamples = cp.audio.size / 2
            val panTmp = FloatArray(2)
            Dsp.panGains(SampleRows.combinedPan(project, clip), panTmp)
            val clipVolume = finiteOr(clip.volume, 0.9f).coerceIn(0f, 10f) *
                SampleRows.rowVolume(project, clip)
            val gainL = clipVolume * panTmp[0] * 1.4142f
            val gainR = clipVolume * panTmp[1] * 1.4142f
            val delaySend = finiteOr(clip.delaySend, 0f).coerceIn(0f, 1f)
            val reverbSend = finiteOr(clip.reverbSend, 0f).coerceIn(0f, 1f)
            val chorusSend = finiteOr(clip.chorusSend, 0f).coerceIn(0f, 1f)
            for (i in 0 until numSamples) {
                val pos = cp.posSamples + i
                if (pos in 0 until totalSamples) {
                    val l = cleanSample(cp.audio[pos * 2]) * gainL
                    val r = cleanSample(cp.audio[pos * 2 + 1]) * gainR
                    mixBuf[i * 2] += l
                    mixBuf[i * 2 + 1] += r
                    if (delaySend > 0f) {
                        delayBus[i * 2] += l * delaySend
                        delayBus[i * 2 + 1] += r * delaySend
                    }
                    if (reverbSend > 0f) {
                        reverbBus[i * 2] += l * reverbSend
                        reverbBus[i * 2 + 1] += r * reverbSend
                    }
                    if (chorusSend > 0f) {
                        chorusBus[i * 2] += l * chorusSend
                        chorusBus[i * 2 + 1] += r * chorusSend
                    }
                }
            }
            cp.posSamples += numSamples
            if (cp.posSamples >= totalSamples) cIter.remove()
        }

        // Send effects with persistent state.
        chorus.processSend(chorusBus, mixBuf, 0, numSamples, 0.55f)
        delay.bpm = finiteOr(project.bpm, 140.0).coerceIn(30.0, 300.0)
        delay.processSend(delayBus, mixBuf, 0, numSamples, 0.6f)
        reverb.processSend(reverbBus, mixBuf, 0, numSamples, 0.9f)

        // Master chain (stems bypass volume+comp so they sum honestly;
        // the limiter always stays as a safety ceiling).
        val master = finiteOr(project.masterVolume, 0.9f)
            .coerceIn(0f, 1.5f)
        // Polyphony gain (3.32, see state): stems bypass it so
        // they still sum honestly.
        val polyDown = 1f - exp(-1.0 / (0.03 * SAMPLE_RATE)).toFloat()
        val polyUp = 1f - exp(-1.0 / (0.30 * SAMPLE_RATE)).toFloat()
        val polyDecay = exp(-1.0 / (0.35 * SAMPLE_RATE)).toFloat()
        var polyEventIdx = 0
        for (i in 0 until numSamples) {
            while (polyEventIdx < polyEventCount &&
                polyEventOffsets[polyEventIdx] <= i) {
                polyDensity += polyEventCounts[polyEventIdx]
                polyEventIdx++
            }
            polyDensity *= polyDecay
            var sounding = polyDensity
            for (b in 0 until polyBaseCount) {
                if (polyBaseEnds[b] > i) sounding += polyBaseWeights[b]
            }
            val polyTarget = polyTargetFor(sounding)
            polyGain += (polyTarget - polyGain) *
                if (polyTarget < polyGain) polyDown else polyUp
            val g = master * if (bypassMaster) 1f else polyGain
            mixBuf[i * 2] *= g
            mixBuf[i * 2 + 1] *= g
        }
        if (!bypassMaster) masterComp.process(mixBuf, 0, numSamples)
        limiter.process(mixBuf, 0, numSamples)
        // Last line of defence: one corrupt sample/knob can never
        // poison the rest of the song. Sweep finite and reset the
        // send/master state if anything non-finite slipped through.
        var poisoned = false
        for (i in 0 until numSamples * 2) {
            if (!mixBuf[i].isFinite()) { mixBuf[i] = 0f; poisoned = true }
        }
        if (poisoned) {
            chorus.reset(); delay.reset(); reverb.reset()
            masterComp.reset(); limiter.reset()
            if (!duckEnv.isFinite()) duckEnv = 0f
        }

        playheadStep = endStep
        val regionWrap = loopRegion()
        if (regionWrap != null && playheadStep >= regionWrap.second) {
            val len = (regionWrap.second - regionWrap.first).toDouble()
            playheadStep = regionWrap.first +
                (playheadStep - regionWrap.second) % len
        }
        // Wrap the playhead for display/looping (scheduling uses absolute steps
        // within a block; wrapping here keeps numbers small over long sessions).
        // With a Loop Region on, the region wrap above is the only
        // wrap — the pattern/song wrap must not pull the playhead
        // out of the region.
        if (regionWrap != null) {
            // already wrapped into the region
        } else if (mode == PlayMode.PATTERN) {
            val len = if (patternVocals) {
                patternVocalLoopSteps().toDouble()
            } else {
                GridLength.normalize(
                    currentPattern()?.lengthSteps ?: GridLength.DEFAULT_STEPS
                ).toDouble()
            }
            val pat = currentPattern()
            if (pat != null && GridLength.isFull(pat.lengthSteps)) {
                // No loop: clamp at the end, finish after the tail.
                if (playheadStep >= len + SAMPLE_RATE * 2.0 / sps) {
                    patternFinished = true
                }
                // Playhead runs past the end through the tail;
                // the UI clamps its display column.
            } else if (playheadStep >= len) playheadStep %= len
        } else if (loopSong) {
            val songSteps = project.songLengthBars() * project.stepsPerBar.coerceIn(4, 32).toDouble()
            if (songSteps > 0 && playheadStep >= songSteps) playheadStep %= songSteps
        }

        return if (copyResult) mixBuf.copyOf(numSamples * 2) else mixBuf
    }

    companion object {
        const val MAX_VOICES = ResourceGuards.MAX_VOICES
        const val MAX_CACHE_ENTRIES = 16
        /** ~32 MB of cached audio per cache, worst case. */
        const val MAX_CACHE_FLOATS = 8_000_000L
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
        return renderSession(session, songTotalSamples(project, session))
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
        session.respectTrackMix = false
        session.includeAudioClips = false
        session.bypassMaster = true
        session.seekStep(0.0)
        return renderSession(session, songTotalSamples(project, session))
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
        session.respectTrackMix = false
        session.includeAudioClips = false
        session.bypassMaster = true
        session.seekStep(0.0)
        return renderSession(session, songTotalSamples(project, session))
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
        session.includeVocalClips = true
        session.respectTrackMix = false
        session.includeAudioClips = false
        session.bypassMaster = true
        session.seekStep(0.0)
        return renderSession(session, songTotalSamples(project, session))
    }

    /** All the music together (patterns + loaded audio), no vocals. */
    fun renderMusicStem(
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
        session.includeVocalClips = false
        session.respectTrackMix = false
        session.bypassMaster = true
        session.seekStep(0.0)
        return renderSession(session, songTotalSamples(project, session))
    }

    /** One named vocal track alone, with its volume/pan/effects/timing. */
    fun renderVocalTrackStem(
        project: Project,
        trackId: Int,
        vocalAudio: Map<String, FloatArray> = emptyMap(),
        clipAudio: Map<String, FloatArray> = emptyMap(),
        sampleAudio: Map<String, FloatArray> = emptyMap()
    ): FloatArray {
        val session = RenderSession(project, vocalAudio, clipAudio, sampleAudio)
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.muteInstruments = true
        session.includeVocalClips = true
        session.includeAudioClips = false
        session.onlyVocalTrackId = trackId
        session.respectTrackMix = false
        session.bypassMaster = true
        session.seekStep(0.0)
        return renderSession(session, songTotalSamples(project, session))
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
        session.includeVocalClips = false
        session.respectTrackMix = false
        session.includeAudioClips = true
        session.bypassMaster = true
        session.seekStep(0.0)
        return renderSession(session, songTotalSamples(project, session))
    }

    /** One pattern looped for [bars] bars, exactly that long (no tail). */
    fun renderPatternLoop(
        project: Project, patternIndex: Int, bars: Int,
        vocalAudio: Map<String, FloatArray> = emptyMap(),
        clipAudio: Map<String, FloatArray> = emptyMap(),
        sampleAudio: Map<String, FloatArray> = emptyMap()
    ): FloatArray {
        val session = RenderSession(project, vocalAudio, clipAudio, sampleAudio)
        session.mode = PlayMode.PATTERN
        session.patternIndex = patternIndex
        session.respectTrackMix = false
        session.seekStep(0.0)
        val safeBars = bars.coerceIn(0, 512)
        val total = (safeBars.toLong() * STEPS_PER_BAR *
            session.samplesPerStep()).roundToLong()
            .coerceIn(0L, SAMPLE_RATE * 3600L).toInt()
        return renderSession(session, total)
    }

    /**
     * Song length + 2 s tail in samples, Long maths capped at
     * 3600 seconds so a corrupt song can never try to allocate
     * gigabytes (cross-share, Dec 20). Normal songs exact.
     */
    private fun songTotalSamples(
        project: Project, session: RenderSession
    ): Int {
        val songSamples = (project.songLengthBars().toLong() *
            project.stepsPerBar.coerceIn(4, 32) *
            session.samplesPerStep()).roundToLong()
        return (songSamples + SAMPLE_RATE * 2L)
            .coerceIn(0L, SAMPLE_RATE * 3600L).toInt()
    }

    private fun renderSession(session: RenderSession, totalSamples: Int): FloatArray {
        Voice.resetSeeds()
        val safeTotal = totalSamples.coerceIn(0, SAMPLE_RATE * 3600)
        val out = FloatArray(safeTotal * 2)
        var done = 0
        val block = 4096
        while (done < safeTotal) {
            val n = minOf(block, safeTotal - done)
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
        val a = abs(cleanSample(s))
        if (a > peak) peak = a
    }
    return peak
}

/** RMS level of interleaved audio. */
fun rmsOf(audio: FloatArray): Double {
    if (audio.isEmpty()) return 0.0
    var sum = 0.0
    for (s in audio) {
        val v = cleanSample(s).toDouble()
        sum += v * v
    }
    return kotlin.math.sqrt(sum / audio.size)
}
