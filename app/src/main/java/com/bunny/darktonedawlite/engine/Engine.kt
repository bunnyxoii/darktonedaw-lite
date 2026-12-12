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
    val note: NoteEvent,
    /** Kick onsets scheduled only to drive bass sidechain ducking in a bass stem. */
    val duckOnly: Boolean = false
)

private class VocalPlayback(
    val audio: FloatArray,       // processed stereo
    var posSamples: Int,
    val volume: Float
)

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
    /** When false, song mode stops scheduling at the song end (offline tail). */
    var loopSong: Boolean = true

    /**
     * Stem rendering: when set, only channels whose instrument is this one
     * sound (sequenced and live). Null = full mix. Note: if the user swapped
     * two channels to the same instrument, both land in that stem.
     */
    var soloChannel: InstrumentId? = null
    /** When true, no instrument notes sound (vocal stem). */
    var muteInstruments: Boolean = false
    /** When false, vocal clips are not scheduled (instrument stems). */
    var includeVocalClips: Boolean = true
    /** When false, imported audio clips are not scheduled. */
    var includeAudioClips: Boolean = true
    /** Stem mode: skip master volume + master compressor (limiter stays). */
    var bypassMaster: Boolean = false

    var vocalAudio: Map<String, FloatArray> = vocalAudio
        set(value) {
            field = value
            processedVocalCache.clear()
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
    private val processedVocalCache = HashMap<String, FloatArray>()
    private val processedClipCache = HashMap<String, FloatArray>()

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

    fun samplesPerStep(): Double = SAMPLE_RATE * 60.0 / project.bpm.coerceIn(30.0, 300.0) / 4.0

    fun currentPattern(): Pattern? = project.patterns.getOrNull(patternIndex)

    fun seekStep(step: Double) {
        playheadStep = step.coerceAtLeast(0.0)
        voices.clear()
        liveVoices.clear()
        vocalPlaybacks.clear()
        clipPlaybacks.clear()
        duckEnv = 0f
        // If seeking into the middle of a vocal clip, start it mid-clip.
        if (mode == PlayMode.SONG && includeVocalClips) {
            for (clip in project.vocalClips) {
                val clipStart = clip.startBar * STEPS_PER_BAR.toDouble()
                val audio = processedVocal(clip) ?: continue
                val offsetSteps = playheadStep - clipStart
                if (offsetSteps > 0) {
                    val offsetSamples = (offsetSteps * samplesPerStep()).roundToInt()
                    if (offsetSamples < audio.size / 2) {
                        vocalPlaybacks.add(VocalPlayback(audio, offsetSamples, clip.volume))
                    }
                }
            }
            if (includeAudioClips) for (clip in project.audioClips) {
                val clipStart = clip.startBar * STEPS_PER_BAR + clip.startStepOffset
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
        seekStep(0.0)
        chorus.reset(); delay.reset(); reverb.reset()
        masterComp.reset(); limiter.reset()
    }

    fun stopAllNotes() {
        for (v in voices) v.noteOff()
        liveVoices.clear()
        vocalPlaybacks.clear()
        clipPlaybacks.clear()
    }

    fun liveNoteOn(instrument: InstrumentId, midi: Int, velocity: Float = 0.9f) {
        val key = instrument.ordinal * 1000L + midi
        liveVoices.remove(key)?.noteOff()
        if (!muteInstruments && (soloChannel == null || soloChannel == instrument)) {
            val channel = channelFor(instrument)
            val voice = Voice.fromChannel(
                channel, midi, velocity, Long.MAX_VALUE,
                sampleData = channel.sampleFileName?.let { sampleAudio[it] }
            )
            addVoice(voice)
            liveVoices[key] = voice
        }
        if (instrument == InstrumentId.KICK) duckEnv = 1f
        liveNoteCallback?.invoke(instrument, midi, velocity, playheadStep, true)
    }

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

    private fun addVoice(voice: Voice) {
        if (voices.size >= MAX_VOICES) {
            // Steal the oldest voice that is not a held live note.
            var victim: Voice? = null
            for (v in voices) if (!v.isLiveHeld) { victim = v; break }
            voices.remove(victim ?: voices[0])
        }
        voices.add(voice)
    }

    private fun processedVocal(clip: VocalClip): FloatArray? {
        val raw = vocalAudio[clip.fileName] ?: return null
        val p = clip.params
        val key = clip.fileName + "|" + clip.preset.name + "|" +
            "${p.cluster},${p.grit},${p.metal},${p.space},${p.monster},${p.words}"
        return processedVocalCache.getOrPut(key) {
            VocalChain.process(raw, SAMPLE_RATE, clip.preset, p, project.bpm)
        }
    }

    private fun processedClip(clip: AudioClip): FloatArray? {
        val raw = clipAudio[clip.fileName] ?: return null
        val p = clip.params
        val key = clip.fileName + "|" + clip.trimStartSec + "|" + clip.trimEndSec + "|" +
            clip.loopCount + "|" + clip.pitchSemitones + "|" + clip.speed + "|" +
            clip.useVocalPreset + "|" + clip.preset.name + "|" +
            "${p.cluster},${p.grit},${p.metal},${p.space},${p.monster},${p.words}" +
            "|" + project.bpm
        return processedClipCache.getOrPut(key) {
            AudioTools.renderClip(clip, raw, project.bpm)
        }
    }

    /** Drop cached processed clips/vocals after an edit. */
    fun invalidateProcessed() {
        processedClipCache.clear()
        processedVocalCache.clear()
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
        if (mode == PlayMode.PATTERN) {
            val pattern = currentPattern() ?: return
            val len = pattern.lengthSteps.coerceAtLeast(1).toDouble()
            var cycleStart = Math.floor(startStep / len) * len
            while (cycleStart < endStep) {
                collectPatternNotes(pattern, cycleStart, startStep, endStep, sps)
                cycleStart += len
            }
        } else {
            val songSteps = project.songLengthBars() * STEPS_PER_BAR.toDouble()
            if (songSteps <= 0) return
            var cycleStart = if (loopSong) Math.floor(startStep / songSteps) * songSteps else 0.0
            while (cycleStart < endStep) {
                for (block in project.blocks) {
                    val pattern = project.patterns.getOrNull(block.patternIndex) ?: continue
                    val blockStart = cycleStart + block.startBar * STEPS_PER_BAR
                    collectPatternNotes(pattern, blockStart, startStep, endStep, sps)
                }
                // Imported audio clip starts.
                if (includeAudioClips) for (clip in project.audioClips) {
                    val clipStep = cycleStart + clip.startBar * STEPS_PER_BAR +
                        clip.startStepOffset
                    if (clipStep >= startStep && clipStep < endStep) {
                        val audio = processedClip(clip) ?: continue
                        val offset = ((clipStep - startStep) * sps).roundToInt()
                        clipPlaybacks.add(ClipPlayback(audio, -offset, clip))
                    }
                }
                // Vocal clip starts.
                if (includeVocalClips) for (clip in project.vocalClips) {
                    val clipStep = cycleStart + clip.startBar * STEPS_PER_BAR
                    if (clipStep >= startStep && clipStep < endStep) {
                        val audio = processedVocal(clip) ?: continue
                        val offset = ((clipStep - startStep) * sps).roundToInt()
                        vocalPlaybacks.add(VocalPlayback(audio, -offset, clip.volume))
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
        if (muteInstruments) return
        val anySolo = pattern.channels.any { it.solo }
        for (channel in pattern.channels) {
            // In a bass stem the kick still drives the sidechain duck,
            // silently, so the stem pumps exactly like it does in the mix.
            val duckSource = soloChannel == InstrumentId.BASS &&
                channel.instrument == InstrumentId.KICK
            if (soloChannel != null && channel.instrument != soloChannel && !duckSource) continue
            if (channel.mute) continue
            if (anySolo && !channel.solo && !duckSource) continue
            val anyLayerSolo = project.beatboxLayers.any { it.solo }
            for (note in channel.notes) {
                if (note.layerId != 0) {
                    val layer = project.beatboxLayers.firstOrNull { it.id == note.layerId }
                    if (layer != null && (layer.mute || (anyLayerSolo && !layer.solo))) continue
                }
                val noteStep = patternStartStep + note.startStep
                if (noteStep >= startStep && noteStep < endStep) {
                    val offset = ((noteStep - startStep) * sps).roundToInt()
                    scheduled.add(ScheduledNote(offset, channel, note, duckOnly = duckSource))
                }
            }
        }
    }

    /** Render one block of interleaved stereo and advance the playhead. */
    fun renderBlock(numSamples: Int): FloatArray {
        require(numSamples > 0) { "numSamples must be positive" }
        ensureBuffers(numSamples)
        mixBuf.fill(0f, 0, numSamples * 2)
        delayBus.fill(0f, 0, numSamples * 2)
        reverbBus.fill(0f, 0, numSamples * 2)
        chorusBus.fill(0f, 0, numSamples * 2)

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
                if (scheduled[kickPtr].channel.instrument == InstrumentId.KICK) duckEnv = 1f
                kickPtr++
            }
            duckBuf[i] = 1f - 0.68f * duckEnv   // up to ~ -10 dB on the bass
            duckEnv *= duckDecay
        }

        // Existing voices render the whole block.
        val iter = voices.iterator()
        while (iter.hasNext()) {
            val voice = iter.next()
            voice.render(mixBuf, delayBus, reverbBus, chorusBus, 0, numSamples, duckBuf)
            if (voice.finished) iter.remove()
        }

        // New voices (sequenced + queued live) start at their sample offset.
        for (s in scheduled) {
            if (s.duckOnly) continue
            val gate = (s.note.lengthSteps * sps).roundToLong().coerceAtLeast(1)
            val voice = Voice.fromChannel(
                s.channel, s.note.midi, s.note.velocity, gate,
                sampleData = s.channel.sampleFileName?.let { sampleAudio[it] },
                sampleOffsetSec = s.note.sampleOffsetSec
            )
            val offset = s.offsetSamples.coerceIn(0, numSamples - 1)
            voice.render(mixBuf, delayBus, reverbBus, chorusBus, offset, numSamples - offset, duckBuf)
            if (!voice.finished) addVoice(voice)
        }
        for (live in pendingLive) {
            val channel = channelFor(live.instrument)
            val gate = if (live.held) Long.MAX_VALUE else (sps * 2).roundToLong()
            val voice = Voice.fromChannel(
                channel, live.midi, live.velocity, gate,
                sampleData = channel.sampleFileName?.let { sampleAudio[it] }
            )
            val offset = live.startSampleOffset.coerceIn(0, numSamples - 1)
            voice.render(mixBuf, delayBus, reverbBus, chorusBus, offset, numSamples - offset, duckBuf)
            if (!voice.finished) addVoice(voice)
            if (live.instrument == InstrumentId.KICK) duckEnv = 1f
        }
        pendingLive.clear()

        // Vocal clip playback (posSamples may be negative = starts mid-block).
        val vIter = vocalPlaybacks.iterator()
        while (vIter.hasNext()) {
            val vp = vIter.next()
            val totalSamples = vp.audio.size / 2
            for (i in 0 until numSamples) {
                val pos = vp.posSamples + i
                if (pos in 0 until totalSamples) {
                    mixBuf[i * 2] += vp.audio[pos * 2] * vp.volume
                    mixBuf[i * 2 + 1] += vp.audio[pos * 2 + 1] * vp.volume
                }
            }
            vp.posSamples += numSamples
            if (vp.posSamples >= totalSamples) vIter.remove()
        }

        // Imported audio clip playback (volume/pan + effect sends).
        val cIter = clipPlaybacks.iterator()
        while (cIter.hasNext()) {
            val cp = cIter.next()
            val clip = cp.clip
            val totalSamples = cp.audio.size / 2
            val panTmp = FloatArray(2)
            Dsp.panGains(clip.pan.coerceIn(-1f, 1f), panTmp)
            val gainL = clip.volume * panTmp[0] * 1.4142f
            val gainR = clip.volume * panTmp[1] * 1.4142f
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

        // Send effects with persistent state.
        chorus.processSend(chorusBus, mixBuf, 0, numSamples, 0.55f)
        delay.bpm = project.bpm
        delay.processSend(delayBus, mixBuf, 0, numSamples, 0.6f)
        reverb.processSend(reverbBus, mixBuf, 0, numSamples, 0.9f)

        // Master chain (stems bypass volume+comp so they sum honestly;
        // the limiter always stays as a safety ceiling).
        val master = project.masterVolume.coerceIn(0f, 1.5f)
        for (i in 0 until numSamples * 2) mixBuf[i] *= master
        if (!bypassMaster) masterComp.process(mixBuf, 0, numSamples)
        limiter.process(mixBuf, 0, numSamples)

        playheadStep = endStep
        // Wrap the playhead for display/looping (scheduling uses absolute steps
        // within a block; wrapping here keeps numbers small over long sessions).
        if (mode == PlayMode.PATTERN) {
            val len = (currentPattern()?.lengthSteps ?: 16).coerceAtLeast(1).toDouble()
            if (playheadStep >= len) playheadStep %= len
        } else if (loopSong) {
            val songSteps = project.songLengthBars() * STEPS_PER_BAR.toDouble()
            if (songSteps > 0 && playheadStep >= songSteps) playheadStep %= songSteps
        }

        return mixBuf.copyOf(numSamples * 2)
    }

    companion object {
        const val MAX_VOICES = 64
    }
}

/** Offline rendering + one-shot range rendering, same code path as live. */
object Engine {

    /** Full song + 2 s effect tail, interleaved stereo at 48 kHz. */
    fun renderProject(
        project: Project,
        vocalAudio: Map<String, FloatArray> = emptyMap(),
        clipAudio: Map<String, FloatArray> = emptyMap(),
        sampleAudio: Map<String, FloatArray> = emptyMap()
    ): FloatArray {
        val session = RenderSession(project, vocalAudio, clipAudio, sampleAudio)
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.seekStep(0.0)
        val songSamples = (project.songLengthBars() * STEPS_PER_BAR * session.samplesPerStep()).roundToInt()
        val total = songSamples + SAMPLE_RATE * 2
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
        sampleAudio: Map<String, FloatArray> = emptyMap()
    ): FloatArray {
        val session = RenderSession(project, vocalAudio, clipAudio, sampleAudio)
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.soloChannel = channel
        session.includeVocalClips = false
        session.includeAudioClips = false
        session.bypassMaster = true
        session.seekStep(0.0)
        val songSamples = (project.songLengthBars() * STEPS_PER_BAR * session.samplesPerStep()).roundToInt()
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
        session.includeVocalClips = true
        session.includeAudioClips = false
        session.bypassMaster = true
        session.seekStep(0.0)
        val songSamples = (project.songLengthBars() * STEPS_PER_BAR * session.samplesPerStep()).roundToInt()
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
        session.includeVocalClips = false
        session.includeAudioClips = true
        session.bypassMaster = true
        session.seekStep(0.0)
        val songSamples = (project.songLengthBars() * STEPS_PER_BAR * session.samplesPerStep()).roundToInt()
        return renderSession(session, songSamples + SAMPLE_RATE * 2)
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
        session.seekStep(0.0)
        val total = (bars * STEPS_PER_BAR * session.samplesPerStep()).roundToInt()
        return renderSession(session, total)
    }

    private fun renderSession(session: RenderSession, totalSamples: Int): FloatArray {
        Voice.resetSeeds()
        val out = FloatArray(totalSamples * 2)
        var done = 0
        val block = 4096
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
