package com.bunny.darktonedawlite.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * DJ Decks for DarkToneDAW Lite Android (free app: no synth here,
 * so the decks play audio the user already has — their own song
 * renders/exports, vocals, samples, clips, recent files).
 *
 * Isolation law: this engine holds NO reference to the Project
 * and copies audio on load, so nothing done on the decks can
 * change the song being worked on. Pure maths, unit-tested;
 * the app only feeds it blocks and finger movements.
 */
enum class DjSourceKind(val plainWords: String) {
    SONG("Your song"),
    EXPORT("Export"),
    VOCAL("Vocal"),
    SAMPLE("Sample"),
    CLIP("Clip"),
    RECENT("Recent"),
    FILE("File")
}

data class DjLibraryEntry(
    val name: String,
    val kind: DjSourceKind,
    val key: String = name
)

object DjLibrary {
    /** One tidy list: deduped, grouped by kind in deck-friendly
     *  order, alphabetical inside a group. Blank names dropped. */
    fun tidy(entries: List<DjLibraryEntry>): List<DjLibraryEntry> {
        val seen = mutableSetOf<String>()
        val clean = entries.filter {
            it.name.isNotBlank() && seen.add(it.kind.name + "|" + it.key)
        }
        return clean.sortedWith(
            compareBy<DjLibraryEntry> { it.kind.ordinal }
                .thenBy { it.name.lowercase() }
        )
    }

    fun describe(entry: DjLibraryEntry): String =
        "${entry.kind.plainWords}: ${entry.name}"
}

class DjDeck(val label: String) {
    var trackName: String = ""
        private set
    var sourceKind: DjSourceKind? = null
        private set
    /** Interleaved stereo at [SAMPLE_RATE]; a private copy. */
    private var audio: FloatArray = FloatArray(0)
    val frames: Int get() = audio.size / 2
    val loaded: Boolean get() = frames > 0
    val durationSec: Double get() = frames.toDouble() / SAMPLE_RATE

    @Volatile var playing: Boolean = false
    /** Playhead in frames (fractional: tempo/pitch/scratch). */
    @Volatile var positionFrames: Double = 0.0
    var cueFrames: Double = 0.0
        private set
    val hotCues = DoubleArray(4) { -1.0 }

    /** Tempo 0.5..1.5 (1 = normal). Pitch follows tempo like vinyl. */
    @Volatile var tempoRate: Double = 1.0
    /** Extra pitch -12..+12 semitones; playback rate follows. */
    @Volatile var pitchSemitones: Double = 0.0
    @Volatile var volume: Float = 0.9f
    /** 3-band EQ, -1 cut .. +1 boost, 0 flat. */
    @Volatile var eqLow: Float = 0f
    @Volatile var eqMid: Float = 0f
    @Volatile var eqHigh: Float = 0f
    /** Filter sweep -1 (lowpass dark) .. 0 off .. +1 (highpass thin). */
    @Volatile var filter: Float = 0f
    /** Track tempo for sync; 0 = unknown. */
    @Volatile var bpm: Double = 0.0

    @Volatile var loopOn: Boolean = false
    var loopStartFrames: Double = 0.0
        private set
    var loopEndFrames: Double = 0.0
        private set

    /** While a finger holds the platter: playback rate override. */
    @Volatile var scratchRate: Double? = null

    // DSP state (audio thread only).
    private var lowStateL = 0.0; private var lowStateR = 0.0
    private var highStateL = 0.0; private var highStateR = 0.0
    private var filterStateL = 0.0; private var filterStateR = 0.0

    val effectiveRate: Double
        get() {
            val tempo = if (tempoRate.isFinite()) tempoRate else 1.0
            val pitch = if (pitchSemitones.isFinite()) pitchSemitones else 0.0
            return tempo.coerceIn(0.5, 1.5) *
                2.0.pow(pitch.coerceIn(-12.0, 12.0) / 12.0)
        }

    val effectiveBpm: Double
        get() = if (bpm.isFinite() && bpm > 0) bpm * effectiveRate else 0.0
    val positionSec: Double get() = finiteOr(positionFrames, 0.0) / SAMPLE_RATE

    /** Load stereo audio (copied: the caller's array/project media
     *  can never be changed by the deck). Returns plain problem or null. */
    fun load(name: String, kind: DjSourceKind, stereo: FloatArray,
        knownBpm: Double = 0.0): String? {
        if (stereo.size < 2) return "That sound is empty — nothing was loaded on Deck $label."
        // Private copy, cleaned: a NaN/Infinity sample (corrupt
        // file, odd export) must never poison the EQ/filter state
        // and silence the deck for the rest of the track.
        audio = FloatArray(stereo.size) { i ->
            val v = stereo[i]
            if (v.isFinite()) v.coerceIn(-8f, 8f) else 0f
        }
        trackName = name.ifBlank { "Untitled" }
        sourceKind = kind
        positionFrames = 0.0
        cueFrames = 0.0
        hotCues.fill(-1.0)
        loopOn = false; loopStartFrames = 0.0; loopEndFrames = 0.0
        playing = false
        scratchRate = null
        bpm = if (knownBpm.isFinite() && knownBpm > 0) knownBpm else estimateBpm(audio)
        resetDsp()
        return null
    }

    /** Load mono audio (vocals/samples) as centred stereo. */
    fun loadMono(name: String, kind: DjSourceKind, mono: FloatArray,
        knownBpm: Double = 0.0): String? {
        if (mono.isEmpty()) return "That sound is empty — nothing was loaded on Deck $label."
        val stereo = FloatArray(mono.size * 2)
        for (i in mono.indices) { stereo[i * 2] = mono[i]; stereo[i * 2 + 1] = mono[i] }
        return load(name, kind, stereo, knownBpm)
    }

    fun eject() {
        audio = FloatArray(0); trackName = ""; sourceKind = null
        playing = false; positionFrames = 0.0; cueFrames = 0.0
        hotCues.fill(-1.0); loopOn = false; bpm = 0.0; scratchRate = null
        resetDsp()
    }

    private fun resetDsp() {
        lowStateL = 0.0; lowStateR = 0.0
        highStateL = 0.0; highStateR = 0.0
        filterStateL = 0.0; filterStateR = 0.0
    }

    /** A loop that can really wrap (corrupt fields cannot). */
    private fun validLoop(): Boolean =
        loopOn && loopStartFrames.isFinite() && loopEndFrames.isFinite() &&
            loopEndFrames > loopStartFrames + 1 &&
            loopStartFrames >= 0.0 && loopStartFrames < frames - 1

    fun play(): Boolean {
        if (!loaded) return false
        if (!positionFrames.isFinite() || positionFrames >= frames - 1) {
            // Cue-at-the-very-end + Play must restart audibly, not
            // sit silent at the end (cross-share, Dec 20): loop
            // start if looping, else cue, else the beginning.
            val cue = finiteOr(cueFrames, 0.0)
            positionFrames = when {
                validLoop() -> loopStartFrames
                cue >= 0.0 && cue < frames - 1 -> cue
                else -> 0.0
            }
        }
        playing = true
        return true
    }

    fun pause() { playing = false }

    fun togglePlay(): Boolean = if (playing) { pause(); false } else play()

    /** Cue: while playing, jump back to cue and pause (CDJ style);
     *  while paused, set cue here. */
    fun cue() {
        if (!loaded) return
        if (playing) {
            positionFrames = finiteOr(cueFrames, 0.0)
                .coerceIn(0.0, max(0.0, frames - 1.0))
            playing = false
        } else {
            cueFrames = finiteOr(positionFrames, 0.0)
                .coerceIn(0.0, max(0.0, frames - 1.0))
        }
    }

    fun setCueAt(seconds: Double) {
        if (!loaded || !seconds.isFinite()) return
        cueFrames = (seconds * SAMPLE_RATE).coerceIn(0.0, max(0.0, frames - 1.0))
    }

    fun seekSeconds(seconds: Double) {
        if (!loaded || !seconds.isFinite()) return
        positionFrames = (seconds * SAMPLE_RATE).coerceIn(0.0, max(0.0, frames - 1.0))
    }

    fun seekFraction(fraction: Double) {
        if (!loaded || !fraction.isFinite()) return
        positionFrames = (fraction.coerceIn(0.0, 1.0) * frames)
            .coerceIn(0.0, max(0.0, frames - 1.0))
    }

    /** Set hot cue [index] here, or jump to it if already set. */
    fun hotCue(index: Int): Boolean {
        if (!loaded || index !in hotCues.indices) return false
        return if (!hotCues[index].isFinite() || hotCues[index] < 0) {
            hotCues[index] = finiteOr(positionFrames, 0.0)
                .coerceIn(0.0, max(0.0, frames - 1.0))
            true
        } else {
            positionFrames = hotCues[index]
                .coerceIn(0.0, max(0.0, frames - 1.0))
            true
        }
    }

    fun clearHotCue(index: Int) {
        if (index in hotCues.indices) hotCues[index] = -1.0
    }

    /** Loop the next [beats] beats from here (needs BPM; falls back
     *  to 4 seconds at 120). Toggling off keeps playing through. */
    fun loopBeats(beats: Double) {
        if (!loaded) return
        if (loopOn) { loopOn = false; return }
        if (!beats.isFinite()) return
        val useBpm = if (bpm.isFinite() && bpm > 0) bpm else 120.0
        val length = beats.coerceIn(0.25, 64.0) * 60.0 / useBpm * SAMPLE_RATE
        val pos = finiteOr(positionFrames, 0.0)
            .coerceIn(0.0, max(0.0, frames - 1.0))
        loopStartFrames = pos
        loopEndFrames = min(frames.toDouble(), pos + length)
        if (loopEndFrames <= loopStartFrames + 1) {
            // Asked for a loop at the very end: loop the last
            // stretch instead of a silent one-frame loop.
            loopEndFrames = frames.toDouble()
            loopStartFrames = max(0.0, frames - length)
            if (pos >= frames - 1) positionFrames = loopStartFrames
        }
        loopOn = loopEndFrames > loopStartFrames + 1
    }

    fun setLoop(startSec: Double, endSec: Double): Boolean {
        if (!loaded || !startSec.isFinite() || !endSec.isFinite()) return false
        val start = (startSec * SAMPLE_RATE).coerceIn(0.0, frames.toDouble())
        val end = (endSec * SAMPLE_RATE).coerceIn(0.0, frames.toDouble())
        if (end <= start + 1) return false
        loopStartFrames = start; loopEndFrames = end; loopOn = true
        return true
    }

    fun exitLoop() { loopOn = false }

    /** Nudge tempo briefly (pitch bend buttons): returns new rate. */
    fun nudge(amount: Double): Double {
        if (amount.isFinite()) {
            tempoRate = (finiteOr(tempoRate, 1.0) + amount)
                .coerceIn(0.5, 1.5)
        } else if (!tempoRate.isFinite()) {
            tempoRate = 1.0
        }
        return tempoRate
    }

    /** Sync this deck to [other]: same effective BPM (tempo adjusted,
     *  pitch knob left alone) and beat phase aligned. Plain result. */
    fun syncTo(other: DjDeck): String {
        if (!loaded) return "Load a track on Deck $label first — nothing was synced."
        if (!other.loaded) return "The other deck is empty — nothing was synced."
        if (!bpm.isFinite() || bpm <= 0 || other.effectiveBpm <= 0) {
            return "BPM is not known for both decks — set BPM first, nothing was synced."
        }
        val pitch = if (pitchSemitones.isFinite()) pitchSemitones else 0.0
        val pitchFactor = 2.0.pow(pitch.coerceIn(-12.0, 12.0) / 12.0)
        tempoRate = (other.effectiveBpm / bpm / pitchFactor).coerceIn(0.5, 1.5)
        // Align beat phase: move to the same place inside the beat.
        val beatFrames = 60.0 / bpm * SAMPLE_RATE
        val otherBeat = 60.0 / other.bpm * SAMPLE_RATE
        val otherPos = finiteOr(other.positionFrames, 0.0)
        val myPos = finiteOr(positionFrames, 0.0)
        val otherPhase = (otherPos % otherBeat) / otherBeat
        val myBeatStart = myPos - (myPos % beatFrames)
        positionFrames = (myBeatStart + otherPhase * beatFrames)
            .coerceIn(0.0, max(0.0, frames - 1.0))
        return "Deck $label synced to ${"%.1f".format(effectiveBpm)} BPM."
    }

    /** Finger on the platter: [rate] 1 = normal forward, 0 = held,
     *  negative = backwards. Null releases back to normal play. */
    fun scratch(rate: Double?) {
        scratchRate = rate?.takeIf { it.isFinite() }?.coerceIn(-4.0, 4.0)
    }

    /**
     * Render [frameCount] stereo frames into [out] at [outOffset],
     * scaled by [gain] (crossfader/volume already worked out by
     * the mixer). Adds into out. Always finite and bounded.
     */
    fun renderInto(out: FloatArray, outOffset: Int, frameCountIn: Int, gain: Float) {
        // Bounded like renderBlock: one call never runs for hours.
        val frameCount = frameCountIn.coerceIn(0, SAMPLE_RATE * 60)
        if (frameCount <= 0) return
        if (!positionFrames.isFinite()) positionFrames =
            finiteOr(cueFrames, 0.0).coerceIn(0.0, max(0.0, frames - 1.0))
        val safeGain = if (gain.isFinite()) gain.coerceIn(0f, 2f) else 0f
        if (!loaded || safeGain == 0f || outOffset < 0 || outOffset >= out.size) {
            // Still advance a playing deck under a closed fader
            // (or with nowhere safe to write), so timing is kept.
            if (loaded && (playing || scratchRate != null)) advance(frameCount)
            return
        }
        val rate = scratchRate ?: if (playing) effectiveRate else 0.0
        if (rate == 0.0 || !rate.isFinite()) return
        val safeVolume = if (volume.isFinite()) volume else 0.9f
        val vol = safeVolume.coerceIn(0f, 1.5f) * safeGain
        // One-pole coefficients: low ~200 Hz, high ~4 kHz.
        val lowCoef = 1.0 - kotlin.math.exp(-2.0 * PI * 200.0 / SAMPLE_RATE)
        val highCoef = 1.0 - kotlin.math.exp(-2.0 * PI * 4000.0 / SAMPLE_RATE)
        fun eqGain(v: Float) = 1.0 + (if (v.isFinite()) v else 0f).coerceIn(-1f, 1f)
        val gLow = eqGain(eqLow)
        val gHigh = eqGain(eqHigh)
        val gMid = eqGain(eqMid)
        val filterAmt = (if (filter.isFinite()) filter else 0f)
            .coerceIn(-1f, 1f).toDouble()
        val filterCoef = when {
            filterAmt < -0.01 -> // lowpass, darker as it goes left
                1.0 - kotlin.math.exp(-2.0 * PI * (18000.0 * (1.0 + filterAmt) + 120.0) / SAMPLE_RATE)
            filterAmt > 0.01 -> // highpass tracking
                1.0 - kotlin.math.exp(-2.0 * PI * (40.0 + 3000.0 * filterAmt) / SAMPLE_RATE)
            else -> 0.0
        }
        for (i in 0 until frameCount) {
            val pos = positionFrames
            if (pos < 0.0 || pos >= frames - 1) {
                if (rate > 0 && pos >= frames - 1) {
                    if (validLoop()) {
                        positionFrames = loopStartFrames
                    } else {
                        playing = false
                        positionFrames = max(0.0, frames - 1.0)
                        return
                    }
                } else if (rate < 0 && pos < 0.0) {
                    positionFrames = 0.0
                    return
                }
            }
            if (validLoop() && rate > 0 && positionFrames >= loopEndFrames) {
                positionFrames = loopStartFrames +
                    (positionFrames - loopEndFrames) % max(1.0, loopEndFrames - loopStartFrames)
            }
            val idx = positionFrames.toInt().coerceIn(0, frames - 2)
            val frac = (positionFrames - idx).coerceIn(0.0, 1.0)
            var left = audio[idx * 2] * (1 - frac) + audio[idx * 2 + 2] * frac
            var right = audio[idx * 2 + 1] * (1 - frac) + audio[idx * 2 + 3] * frac
            // 3-band EQ: low + mid(residual) + high.
            lowStateL += lowCoef * (left - lowStateL)
            lowStateR += lowCoef * (right - lowStateR)
            highStateL += highCoef * (left - highStateL)
            highStateR += highCoef * (right - highStateR)
            val midL = highStateL - lowStateL
            val midR = highStateR - lowStateR
            left = lowStateL * gLow + midL * gMid + (left - highStateL) * gHigh
            right = lowStateR * gLow + midR * gMid + (right - highStateR) * gHigh
            if (filterCoef > 0.0) {
                filterStateL += filterCoef * (left - filterStateL)
                filterStateR += filterCoef * (right - filterStateR)
                if (filterAmt < 0) {
                    left = filterStateL; right = filterStateR
                } else {
                    left -= filterStateL; right -= filterStateR
                }
            }
            val o = outOffset + i * 2
            if (o >= 0 && o + 1 < out.size) {
                out[o] += (left * vol).toFloat()
                out[o + 1] += (right * vol).toFloat()
            }
            positionFrames += rate
        }
    }

    private fun advance(frameCountIn: Int) {
        val frameCount = frameCountIn.coerceIn(0, SAMPLE_RATE * 60)
        if (frameCount <= 0) return
        if (!positionFrames.isFinite()) positionFrames =
            finiteOr(cueFrames, 0.0).coerceIn(0.0, max(0.0, frames - 1.0))
        val rate = scratchRate ?: if (playing) effectiveRate else 0.0
        if (rate == 0.0 || !rate.isFinite()) return
        positionFrames += rate * frameCount
        if (validLoop() && rate > 0 && positionFrames >= loopEndFrames) {
            val len = max(1.0, loopEndFrames - loopStartFrames)
            positionFrames = loopStartFrames +
                (positionFrames - loopEndFrames) % len
        }
        if (positionFrames >= frames - 1) {
            if (validLoop()) positionFrames = loopStartFrames
            else { positionFrames = max(0.0, frames - 1.0); playing = false }
        }
        if (positionFrames < 0.0) positionFrames = 0.0
    }

    companion object {
        /**
         * Rough BPM from onset energy autocorrelation, 70..180.
         * 0 when there is not enough signal to say honestly.
         */
        fun estimateBpm(stereo: FloatArray): Double {
            val frames = stereo.size / 2
            if (frames < SAMPLE_RATE * 4) return 0.0
            val hop = 512
            val envSize = frames / hop
            if (envSize < 200) return 0.0
            val env = DoubleArray(envSize)
            var peak = 0.0
            for (i in 0 until envSize) {
                var sum = 0.0
                val base = i * hop * 2
                var j = 0
                while (j < hop && base + j * 2 + 1 < stereo.size) {
                    // NaN samples read as silence, not "no BPM".
                    val raw = (cleanSample(stereo[base + j * 2]) +
                        cleanSample(stereo[base + j * 2 + 1])) * 0.5
                    val v = raw
                    sum += v * v
                    j += 8
                }
                env[i] = sqrt(sum)
                if (env[i] > peak) peak = env[i]
            }
            if (peak <= 0.001) return 0.0
            // Onset strength = positive energy rise.
            val onset = DoubleArray(envSize)
            for (i in 1 until envSize) onset[i] = max(0.0, env[i] - env[i - 1])
            val hopSec = hop.toDouble() / SAMPLE_RATE
            var bestBpm = 0.0
            var bestScore = 0.0
            var bpm = 70.0
            while (bpm <= 180.0) {
                val lag = (60.0 / bpm / hopSec).toInt()
                if (lag in 1 until envSize / 2) {
                    var score = 0.0
                    var count = 0
                    var i = lag
                    while (i < envSize) {
                        score += onset[i] * onset[i - lag]
                        count++
                        i++
                    }
                    if (count > 0) score /= count
                    // Gentle preference for the middle of the range
                    // so half/double-time ties land sensibly.
                    val centred = score * (1.0 - abs(bpm - 125.0) / 400.0)
                    if (centred > bestScore) { bestScore = centred; bestBpm = bpm }
                }
                bpm += 0.5
            }
            return if (bestScore > 0) bestBpm else 0.0
        }
    }
}

/** Two decks + crossfader + master. No project, no synth. */
class DjDecks {
    val deckA = DjDeck("A")
    val deckB = DjDeck("B")
    /** -1 = only A, 0 = both, +1 = only B (equal-power curve). */
    @Volatile var crossfader: Float = 0f
    @Volatile var masterVolume: Float = 0.9f

    fun deck(index: Int): DjDeck = if (index == 0) deckA else deckB

    fun crossfadeGains(): Pair<Float, Float> {
        val safe = if (crossfader.isFinite()) crossfader else 0f
        val x = safe.coerceIn(-1f, 1f).toDouble()
        val angle = (x + 1.0) / 2.0 * PI / 2.0
        return cos(angle).toFloat() to sin(angle).toFloat()
    }

    fun stopAll() {
        deckA.pause(); deckB.pause()
        deckA.scratch(null); deckB.scratch(null)
    }

    /** One stereo block, finite and bounded, like the main engine. */
    fun renderBlock(frameCount: Int): FloatArray {
        // Bounded block: a nonsense frame count must never try to
        // allocate gigabytes on the audio thread.
        val frames = frameCount.coerceIn(0, SAMPLE_RATE * 60)
        val out = FloatArray(frames * 2)
        if (frames <= 0) return out
        val (gainA, gainB) = crossfadeGains()
        deckA.renderInto(out, 0, frames, gainA)
        deckB.renderInto(out, 0, frames, gainB)
        val master = (if (masterVolume.isFinite()) masterVolume else 0.9f)
            .coerceIn(0f, 1.5f)
        for (i in out.indices) {
            val v = out[i] * master
            out[i] = if (v.isFinite()) tanh(v.toDouble()).toFloat() else 0f
        }
        return out
    }
}
