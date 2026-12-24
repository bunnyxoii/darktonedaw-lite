package com.bunny.cryptwave.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/** Small DSP building blocks, written from scratch. No allocations in process loops. */

/** Finite-or-default helpers (coerceIn alone passes NaN through). */
internal fun finF(v: Float, lo: Float, hi: Float, dflt: Float): Float =
    if (v.isFinite()) v.coerceIn(lo, hi) else dflt
internal fun finD(v: Double, lo: Double, hi: Double, dflt: Double): Double =
    if (v.isFinite()) v.coerceIn(lo, hi) else dflt
internal fun cleanSample(v: Float): Float =
    if (v.isFinite()) v.coerceIn(-4f, 4f) else 0f

/** Frames that fit both interleaved buffers from the given offsets. */
internal fun boundedFrames(
    a: FloatArray, aOffset: Int, b: FloatArray, bOffset: Int, count: Int
): Int {
    if (count <= 0 || aOffset < 0 || bOffset < 0) return 0
    val aFrames = a.size / 2 - aOffset
    val bFrames = b.size / 2 - bOffset
    return minOf(count, aFrames, bFrames).coerceAtLeast(0)
}

/** Fast tanh (Pade): same shape, a fraction of the cost.
 *  Per-sample tanh in every voice was a dense-song CPU sink. */
internal fun fastTanh(x: Float): Float {
    val c = if (x.isFinite()) x.coerceIn(-4f, 4f) else 0f
    val x2 = c * c
    return c * (27f + x2) / (27f + 9f * x2)
}

/** Division-free tanh approximation for crowded tiers. */
internal inline fun fastTanhApprox(x: Float): Float {
    val c = if (x.isFinite()) x.coerceIn(-3f, 3f) else 0f
    val x2 = c * c
    // Pade-like polynomial, saturates smoothly, no division.
    return c * (1f - x2 * 0.111111f + x2 * x2 * 0.004115f)
        .coerceIn(-1f, 1f)
}

object Dsp {
    fun clamp(x: Float, lo: Float, hi: Float): Float =
        if (!x.isFinite()) lo else if (x < lo) lo else if (x > hi) hi else x
    fun midiToFreq(midi: Double): Double =
        440.0 * 2.0.pow((finD(midi, -48.0, 200.0, 69.0) - 69.0) / 12.0)
    fun midiToFreq(midi: Int): Double = midiToFreq(midi.toDouble())

    /** tanh drive: amount 0..1. Output stays inside +-1. */
    fun drive(x: Float, amountIn: Float): Float {
        val amount = finF(amountIn, 0f, 1f, 0f)
        val clean = cleanSample(x)
        if (amount <= 0.001f) return clean
        val g = 1f + amount * 9f
        return fastTanh(clean * g) * (0.68f + 0.32f * amount)
    }

    fun softClip(x: Float): Float = fastTanh(cleanSample(x))

    /** Crowded-tier drive: same amount, cheaper saturation. */
    internal inline fun driveFast(x: Float, amountIn: Float): Float {
        val amount = if (amountIn.isFinite()) {
            amountIn.coerceIn(0f, 1f)
        } else 0f
        val clean = if (x.isFinite()) x.coerceIn(-4f, 4f) else 0f
        if (amount <= 0.001f) return clean
        val g = 1f + amount * 9f
        return fastTanhApprox(clean * g) * (0.68f + 0.32f * amount)
    }

    /** Equal-power pan gains. Returns via out[0]=L, out[1]=R. */
    fun panGains(pan: Float, out: FloatArray) {
        if (out.size < 2) return
        val a = (clamp(pan, -1f, 1f) + 1f) * (PI / 4).toFloat() // 0..pi/2
        out[0] = cos(a.toDouble()).toFloat()
        out[1] = sin(a.toDouble()).toFloat()
    }
}

/**
 * Final output stage (3.31 grid-glitch fix): the grid limiter
 * only sees the grid; synth lanes and DJ decks are added after
 * it, and the old final stage hard-clamped at +-1 — loud sums
 * clipped flat and sounded distorted/glitchy. This soft knee
 * is untouched below 0.9 and bends smoothly toward 1.0 above
 * it, so peaks round off instead of squaring off.
 */
object OutputStage {
    const val KNEE = 0.9f
    fun softLimitSample(x: Float): Float {
        if (!x.isFinite()) return 0f
        val a = abs(x)
        if (a <= KNEE) return x
        // Asymptote 0.99, never full scale: tanh rounding
        // to exactly 1.0 was still a clipped plateau.
        val over = (a - KNEE) / 0.09f
        val bent = KNEE + 0.09f *
            tanh(over.toDouble()).toFloat()
        return if (x < 0f) -bent else bent
    }
    fun softLimitInPlace(buf: FloatArray) {
        for (i in buf.indices) buf[i] = softLimitSample(buf[i])
    }

    /**
     * Combined polyphony gain (3.32): grid + live synth +
     * synth-song lanes each turn down on their own, but their
     * SUM can still saturate the soft knee when everything
     * plays at once. Past [reference] total sounding voices
     * the combined mix turns down as sqrt(reference/n).
     */
    // Reference 14 / exponent 0.75 (measured): many small
    // lanes each sit under their own polyphony knee, so the
    // SUM stage has to do the real work — at 40 total voices
    // the gentler curve still peaked 2.46x full scale.
    // 3.36: every note sounds, so very dense sums turn
    // down further (floor 0.07) instead of saturating.
    fun polyGainTarget(sounding: Int, reference: Int = 14): Float =
        if (sounding <= reference) 1f
        else maxOf(0.07f,
            (reference.toFloat() / sounding.toFloat())
                .pow(0.8f))
}

/** RBJ biquad. Call a setter, then process() per sample. */
class Biquad(private val sampleRate: Int = SAMPLE_RATE) {
    private var b0 = 1f; private var b1 = 0f; private var b2 = 0f
    private var a1 = 0f; private var a2 = 0f
    private var x1 = 0f; private var x2 = 0f; private var y1 = 0f; private var y2 = 0f

    fun reset() { x1 = 0f; x2 = 0f; y1 = 0f; y2 = 0f }

    private fun set(b0: Double, b1: Double, b2: Double, a0: Double, a1: Double, a2: Double) {
        this.b0 = (b0 / a0).toFloat(); this.b1 = (b1 / a0).toFloat(); this.b2 = (b2 / a0).toFloat()
        this.a1 = (a1 / a0).toFloat(); this.a2 = (a2 / a0).toFloat()
    }

    private var scratchC = 0.0
    private var scratchAlpha = 0.0
    private fun coeffs(freq: Double, q: Double) {
        val f = if (freq.isFinite()) {
            freq.coerceIn(10.0, sampleRate * 0.49)
        } else 1000.0
        val safeQ = if (q.isFinite()) q.coerceIn(0.1, 20.0) else 0.707
        val w = 2.0 * PI * f / sampleRate
        scratchC = cos(w)
        scratchAlpha = sin(w) / (2.0 * safeQ)
    }

    fun setLowpass(freq: Double, q: Double = 0.707) {
        coeffs(freq, q)
        val c = scratchC; val alpha = scratchAlpha
        set((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + alpha, -2 * c, 1 - alpha)
    }

    fun setHighpass(freq: Double, q: Double = 0.707) {
        coeffs(freq, q)
        val c = scratchC; val alpha = scratchAlpha
        set((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + alpha, -2 * c, 1 - alpha)
    }

    /** Constant 0 dB peak-gain bandpass. */
    fun setBandpass(freq: Double, q: Double = 1.0) {
        coeffs(freq, q)
        val c = scratchC; val alpha = scratchAlpha
        set(alpha, 0.0, -alpha, 1 + alpha, -2 * c, 1 - alpha)
    }

    fun setPeaking(freq: Double, q: Double, gainDb: Double) {
        coeffs(freq, q)
        val c = scratchC; val alpha = scratchAlpha
        val a = Math.pow(10.0, finD(gainDb, -24.0, 24.0, 0.0) / 40.0)
        set(1 + alpha * a, -2 * c, 1 - alpha * a, 1 + alpha / a, -2 * c, 1 - alpha / a)
    }

    fun setLowShelf(freq: Double, gainDb: Double) {
        val a = Math.pow(10.0, finD(gainDb, -24.0, 24.0, 0.0) / 40.0)
        val w = 2.0 * PI * finD(freq, 10.0, sampleRate * 0.49, 1000.0) / sampleRate
        val c = cos(w); val sn = sin(w)
        val alpha = sn / 2.0 * kotlin.math.sqrt(2.0)
        val t = 2.0 * kotlin.math.sqrt(a) * alpha
        set(
            a * ((a + 1) - (a - 1) * c + t), 2 * a * ((a - 1) - (a + 1) * c),
            a * ((a + 1) - (a - 1) * c - t), (a + 1) + (a - 1) * c + t,
            -2 * ((a - 1) + (a + 1) * c), (a + 1) + (a - 1) * c - t
        )
    }

    fun setHighShelf(freq: Double, gainDb: Double) {
        val a = Math.pow(10.0, finD(gainDb, -24.0, 24.0, 0.0) / 40.0)
        val w = 2.0 * PI * finD(freq, 10.0, sampleRate * 0.49, 1000.0) / sampleRate
        val c = cos(w); val sn = sin(w)
        val alpha = sn / 2.0 * kotlin.math.sqrt(2.0)
        val t = 2.0 * kotlin.math.sqrt(a) * alpha
        set(
            a * ((a + 1) + (a - 1) * c + t), -2 * a * ((a - 1) + (a + 1) * c),
            a * ((a + 1) + (a - 1) * c - t), (a + 1) - (a - 1) * c + t,
            2 * ((a - 1) - (a + 1) * c), (a + 1) - (a - 1) * c - t
        )
    }

    fun setNotch(freq: Double, q: Double = 18.0) {
        coeffs(freq, q)
        val c = scratchC; val alpha = scratchAlpha
        set(1.0, -2 * c, 1.0, 1 + alpha, -2 * c, 1 - alpha)
    }

    fun process(xIn: Float): Float {
        val x = if (xIn.isFinite()) xIn else 0f
        var y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        if (!y.isFinite()) { reset(); y = 0f }
        x2 = x1; x1 = x; y2 = y1; y1 = y
        return y
    }
}

/** Simple one-pole lowpass, handy inside feedback loops. */
class OnePole(private val sampleRate: Int = SAMPLE_RATE) {
    private var a = 1f
    private var z = 0f
    fun setCutoff(freq: Double) {
        val safe = if (freq.isFinite()) {
            freq.coerceIn(10.0, sampleRate * 0.49)
        } else 1000.0
        a = (1.0 - exp(-2.0 * PI * safe / sampleRate)).toFloat()
    }
    fun process(xIn: Float): Float {
        val x = if (xIn.isFinite()) xIn else 0f
        z += a * (x - z)
        if (!z.isFinite()) z = 0f
        return z
    }
    fun reset() { z = 0f }
}

/** Fixed circular delay line (mono), for predelays. */
class DelayLine(maxSamples: Int) {
    private val buf = FloatArray(maxOf(1, maxSamples))
    private var write = 0
    var delaySamples: Int = 0
        set(v) { field = v.coerceIn(0, buf.size - 1) }

    fun reset() { buf.fill(0f); write = 0 }

    fun process(x: Float): Float {
        buf[write] = if (x.isFinite()) x else 0f
        var read = write - delaySamples
        if (read < 0) read += buf.size
        val y = buf[read]
        write++
        if (write >= buf.size) write = 0
        return y
    }
}

/**
 * Granular/delay-line pitch shifter: two read taps half a window apart,
 * triangular crossfade. Artifacts are part of the hellektro sound.
 */
class PitchShifter(
    semitones: Double,
    private val sampleRate: Int = SAMPLE_RATE,
    windowMs: Double = 45.0
) {
    private var ratio = 2.0.pow(
        (if (semitones.isFinite()) semitones.coerceIn(-24.0, 24.0) else 0.0) / 12.0)

    /** Live-adjustable shift; delay state carries over, no click/reset. */
    var semitones: Double = semitones
        set(value) {
            field = if (value.isFinite()) value.coerceIn(-24.0, 24.0) else 0.0
            ratio = 2.0.pow(field / 12.0)
        }
    private val window = maxOf(64, (finD(windowMs, 5.0, 500.0, 45.0) * sampleRate / 1000.0).toInt())
    private val buf = FloatArray(window + 4096)
    private var write = 0
    private var delay = window * 0.5

    /** Crowded tier: float delay math (vocal stacks under
     *  load). Same taps/weights, cheaper inside. */
    var fast: Boolean = false
        set(value) {
            if (value == field) return
            // Keep the delay position across a tier change
            // mid-stream: no jump, no stale tap.
            if (value) delayF = delay.toFloat()
            else delay = delayF.toDouble()
            field = value
        }
    private val windowF = window.toFloat()
    private var delayF = window * 0.5f

    fun reset() {
        buf.fill(0f); write = 0
        delay = window * 0.5; delayF = window * 0.5f
    }

    private fun readAt(d: Double): Float {
        var pos = write - d
        val size = buf.size
        if (pos < 0) pos += size
        val i0 = minOf(pos.toInt(), size - 1)
        val frac = (pos - i0).toFloat()
        val i1 = if (i0 + 1 >= size) 0 else i0 + 1
        return buf[i0] * (1f - frac) + buf[i1] * frac
    }

    fun process(x: Float): Float {
        if (fast) return processFast(x)
        buf[write] = if (x.isFinite()) x else 0f
        // Read rate = 1 - d(delay)/dt = ratio  =>  delay moves by (1 - ratio).
        delay += (1.0 - ratio)
        if (delay >= window) delay -= window
        if (delay < 0) delay += window
        var delay2 = delay + window * 0.5
        if (delay2 >= window) delay2 -= window
        // Triangular weights: a tap fades out as its delay nears 0/window (wrap point).
        val w1 = (1.0 - abs(2.0 * delay / window - 1.0)).toFloat()
        val w2 = 1f - w1
        val y = readAt(delay) * w1 + readAt(delay2) * w2
        write++
        if (write >= buf.size) write = 0
        return if (y.isFinite()) y else 0f
    }

    private fun readAtFast(d: Float): Float {
        var pos = write - d
        val size = buf.size
        if (pos < 0f) pos += size
        val i0 = minOf(pos.toInt(), size - 1)
        val frac = (pos - i0).coerceIn(0f, 1f)
        val i1 = if (i0 + 1 >= size) 0 else i0 + 1
        return buf[i0] * (1f - frac) + buf[i1] * frac
    }

    private fun processFast(x: Float): Float {
        buf[write] = if (x.isFinite()) x else 0f
        delayF += (1f - ratio.toFloat())
        if (delayF >= windowF) delayF -= windowF
        if (delayF < 0f) delayF += windowF
        var delay2 = delayF + windowF * 0.5f
        if (delay2 >= windowF) delay2 -= windowF
        val w1 = 1f - abs(2f * delayF / windowF - 1f)
        val y = readAtFast(delayF) * w1 +
            readAtFast(delay2) * (1f - w1)
        write++
        if (write >= buf.size) write = 0
        return if (y.isFinite()) y else 0f
    }
}

/** Stereo chorus: modulated delay, opposite LFO phase per side. Adds wet into mix. */
class Chorus(private val sampleRate: Int = SAMPLE_RATE) {
    private val size = sampleRate / 10 // 100 ms
    private val bufL = FloatArray(size)
    private val bufR = FloatArray(size)
    private var write = 0
    private var phase = 0.0
    var rateHz: Double = 0.6
    var depthMs: Double = 6.0
    var baseMs: Double = 14.0

    fun reset() {
        bufL.fill(0f); bufR.fill(0f); write = 0; phase = 0.0
        heldWetL = 0f; heldWetR = 0f; strideCount = 0
    }

    private fun read(buf: FloatArray, delaySamples: Double): Float {
        var pos = write - finD(delaySamples, 0.0, size.toDouble(), 0.0)
        if (pos < 0) pos += size
        val i0 = minOf(pos.toInt(), size - 1)
        val frac = (pos - i0).toFloat()
        val i1 = if (i0 + 1 >= size) 0 else i0 + 1
        return buf[i0] * (1f - frac) + buf[i1] * frac
    }

    /** send = interleaved stereo input, mix = interleaved stereo output (wet added). */
    private var heldWetL = 0f
    private var heldWetR = 0f
    private var strideCount = 0

    fun processSend(send: FloatArray, mix: FloatArray, offsetSamples: Int, countIn: Int, wetGainIn: Float, sendOffsetSamples: Int = offsetSamples, stride: Int = 1) {
        val count = boundedFrames(mix, offsetSamples, send, sendOffsetSamples, countIn)
        val wetGain = finF(wetGainIn, -2f, 2f, 0f)
        val inc = 2.0 * PI * finD(rateHz, 0.0, 20.0, 0.6) / sampleRate
        val base = finD(baseMs, 0.0, 90.0, 14.0) * sampleRate / 1000.0
        val depth = finD(depthMs, 0.0, 40.0, 6.0) * sampleRate / 1000.0
        val step = stride.coerceIn(1, 8)
        for (i in 0 until count) {
            val idx = (offsetSamples + i) * 2
            val sidx = (sendOffsetSamples + i) * 2
            bufL[write] = cleanSample(send[sidx])
            bufR[write] = cleanSample(send[sidx + 1])
            if (step == 1 || strideCount % step == 0) {
                val lfo = sin(phase)
                heldWetL = read(bufL, base + depth * lfo) * wetGain
                heldWetR = read(bufR, base - depth * lfo) * wetGain
            }
            strideCount++
            if (heldWetL.isFinite()) mix[idx] += heldWetL
            if (heldWetR.isFinite()) mix[idx + 1] += heldWetR
            phase += inc
            if (phase > 2.0 * PI) phase -= 2.0 * PI
            write++
            if (write >= size) write = 0
        }
    }
}

/** Tempo delay (dotted 8th by default) with lowpassed feedback. Send -> wet into mix. */
class TempoDelay(private val sampleRate: Int = SAMPLE_RATE) {
    private val size = sampleRate * 2
    private val bufL = FloatArray(size)
    private val bufR = FloatArray(size)
    private val lpL = OnePole(sampleRate).apply { setCutoff(3800.0) }
    private val lpR = OnePole(sampleRate).apply { setCutoff(3800.0) }
    private var write = 0
    var bpm: Double = 140.0
    var beats: Double = 0.75          // dotted 8th
    var feedback: Float = 0.38f

    private var heldWetL = 0f
    private var heldWetR = 0f
    private var strideCount = 0

    fun reset() {
        bufL.fill(0f); bufR.fill(0f); write = 0; lpL.reset(); lpR.reset()
        heldWetL = 0f; heldWetR = 0f; strideCount = 0
    }

    fun delaySamples(): Int =
        ((60.0 / finD(bpm, 30.0, 300.0, 140.0)) *
            finD(beats, 0.01, 8.0, 0.75) * sampleRate).toInt().coerceIn(1, size - 1)

    fun processSend(send: FloatArray, mix: FloatArray, offsetSamples: Int, countIn: Int, wetGainIn: Float, sendOffsetSamples: Int = offsetSamples, stride: Int = 1) {
        val count = boundedFrames(mix, offsetSamples, send, sendOffsetSamples, countIn)
        val wetGain = finF(wetGainIn, -2f, 2f, 0f)
        val safeFeedback = finF(feedback, -0.95f, 0.95f, 0.38f)
        val d = delaySamples()
        val step = stride.coerceIn(1, 8)
        for (i in 0 until count) {
            val idx = (offsetSamples + i) * 2
            var read = write - d
            if (read < 0) read += size
            val wetL = cleanSample(bufL[read])
            val wetR = cleanSample(bufR[read])
            if (step == 1 || strideCount % step == 0) {
                heldWetL = wetL; heldWetR = wetR
            }
            strideCount++
            mix[idx] += heldWetL * wetGain
            mix[idx + 1] += heldWetR * wetGain
            val sidx = (sendOffsetSamples + i) * 2
            bufL[write] = cleanSample(send[sidx]) + lpL.process(wetL) * safeFeedback
            bufR[write] = cleanSample(send[sidx + 1]) + lpR.process(wetR) * safeFeedback
            write++
            if (write >= size) write = 0
        }
    }
}

/** Schroeder reverb: parallel damped combs into series allpasses, per side. */
class SchroederReverb(private val sampleRate: Int = SAMPLE_RATE) {
    private class Comb(size: Int) {
        val buf = FloatArray(size)
        var idx = 0
        var lp = 0f
        fun process(x: Float, feedback: Float, damp: Float): Float {
            val y = cleanSample(buf[idx])
            lp += (1f - damp) * (y - lp)
            if (!lp.isFinite()) lp = 0f
            buf[idx] = cleanSample(x) + lp * feedback
            idx++
            if (idx >= buf.size) idx = 0
            return y
        }
        fun reset() { buf.fill(0f); idx = 0; lp = 0f }
    }

    private class Allpass(size: Int) {
        val buf = FloatArray(size)
        var idx = 0
        fun process(x: Float, gain: Float): Float {
            val buffered = cleanSample(buf[idx])
            val clean = cleanSample(x)
            val y = -gain * clean + buffered
            buf[idx] = clean + buffered * gain
            idx++
            if (idx >= buf.size) idx = 0
            return y
        }
        fun reset() { buf.fill(0f); idx = 0 }
    }

    // Tunings scaled from the classic 44.1k set to the actual sample rate.
    private fun scaled(n: Int): Int = maxOf(16, (n.toDouble() * sampleRate / 44100.0).toInt())
    private val combTunings = intArrayOf(1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617)
    private val combsL = combTunings.map { Comb(scaled(it)) }
    private val combsR = combTunings.map { Comb(scaled(it + 23)) }
    private val apL = listOf(Allpass(scaled(556)), Allpass(scaled(441)), Allpass(scaled(341)), Allpass(scaled(225)))
    private val apR = listOf(Allpass(scaled(579)), Allpass(scaled(464)), Allpass(scaled(364)), Allpass(scaled(248)))

    var roomSize: Float = 0.84f   // feedback-ish, 0..1
    var damping: Float = 0.35f    // 0 bright .. 1 dark

    fun reset() {
        combsL.forEach { it.reset() }; combsR.forEach { it.reset() }
        apL.forEach { it.reset() }; apR.forEach { it.reset() }
        heldOutL = 0f; heldOutR = 0f
        strideCount = 0; strideAccL = 0f; strideAccR = 0f
    }

    private var heldOutL = 0f
    private var heldOutR = 0f
    private var strideCount = 0
    private var strideAccL = 0f
    private var strideAccR = 0f

    fun processSend(send: FloatArray, mix: FloatArray, offsetSamples: Int, countIn: Int, wetGain: Float, sendOffsetSamples: Int = offsetSamples, stride: Int = 1) {
        val count = boundedFrames(mix, offsetSamples, send, sendOffsetSamples, countIn)
        val feedback = 0.70f + finF(roomSize, 0f, 1f, 0.84f) * 0.28f
        val damp = finF(damping, 0f, 1f, 0.35f) * 0.7f
        val scale = finF(wetGain, -2f, 2f, 0f) * 0.16f
        val step = stride.coerceIn(1, 8)
        for (i in 0 until count) {
            val idx = (offsetSamples + i) * 2
            val sidx = (sendOffsetSamples + i) * 2
            if (step == 1) {
                val inL = cleanSample(send[sidx])
                val inR = cleanSample(send[sidx + 1])
                var outL = 0f
                var outR = 0f
                for (c in combsL) outL += c.process(inL, feedback, damp)
                for (c in combsR) outR += c.process(inR, feedback, damp)
                for (a in apL) outL = a.process(outL, 0.5f)
                for (a in apR) outR = a.process(outR, 0.5f)
                heldOutL = outL; heldOutR = outR
            } else {
                // Crowded tier: average the stride into the combs
                // once, hold the wet pair. Same room, coarser
                // inside a dense mix; every sound still rings.
                strideAccL += cleanSample(send[sidx])
                strideAccR += cleanSample(send[sidx + 1])
                strideCount++
                if (strideCount >= step) {
                    val inL = strideAccL / step
                    val inR = strideAccR / step
                    strideAccL = 0f; strideAccR = 0f; strideCount = 0
                    var outL = 0f
                    var outR = 0f
                    for (c in combsL) outL += c.process(inL, feedback, damp)
                    for (c in combsR) outR += c.process(inR, feedback, damp)
                    for (a in apL) outL = a.process(outL, 0.5f)
                    for (a in apR) outR = a.process(outR, 0.5f)
                    heldOutL = outL; heldOutR = outR
                }
            }
            if (heldOutL.isFinite()) mix[idx] += heldOutL * scale
            if (heldOutR.isFinite()) mix[idx + 1] += heldOutR * scale
        }
    }
}

/** Stereo-linked feed-forward compressor, in place on interleaved audio. */
class Compressor(private val sampleRate: Int = SAMPLE_RATE) {
    var thresholdDb: Double = -18.0
    var ratio: Double = 4.0
    var attackMs: Double = 5.0
    var releaseMs: Double = 120.0
    var makeupDb: Double = 0.0
    var gainReductionDb: Double = 0.0
        private set

    private var env = 0.0

    /** 0 = exact per-sample gain. >=1 = crowded tier: gain at
     *  control rate, interpolated (vocal stacks under load). */
    var quality: Int = 0
        set(value) { field = value.coerceIn(0, 3) }
    private var ctrlGain = 1f
    private var ctrlGainFrom = 1f
    private var ctrlPos = 0
    private var cachedAttackMs = Double.NaN
    private var cachedReleaseMs = Double.NaN
    private var cachedAttack = 0.0
    private var cachedRelease = 0.0

    fun reset() {
        env = 0.0; gainReductionDb = 0.0
        ctrlGain = 1f; ctrlGainFrom = 1f; ctrlPos = 0
    }

    private fun attackCoeff(): Double {
        if (attackMs != cachedAttackMs) {
            cachedAttackMs = attackMs; cachedAttack = coeff(attackMs)
        }
        return cachedAttack
    }

    private fun releaseCoeff(): Double {
        if (releaseMs != cachedReleaseMs) {
            cachedReleaseMs = releaseMs; cachedRelease = coeff(releaseMs)
        }
        return cachedRelease
    }

    private fun gainForEnv(makeupDbSafe: Double): Float {
        val envDb = 8.685889638065035 * kotlin.math.ln(env + 1e-9)
        val over = envDb - finD(thresholdDb, -80.0, 0.0, -18.0)
        val grDb = if (over > 0) {
            -over * (1.0 - 1.0 / finD(ratio, 1.0, 100.0, 4.0))
        } else 0.0
        gainReductionDb = if (grDb.isFinite()) grDb else 0.0
        return exp((gainReductionDb + makeupDbSafe) *
            0.1151292546497023).toFloat()
    }

    private fun coeff(ms: Double): Double =
        exp(-1.0 / (finD(ms, 0.01, 5000.0, 5.0) * 0.001 * sampleRate))

    fun process(buf: FloatArray, offsetSamples: Int, countIn: Int) {
        val count = boundedFrames(buf, offsetSamples, buf, offsetSamples, countIn)
        val attack = attackCoeff()
        val release = releaseCoeff()
        val makeupSafe = finD(makeupDb, -24.0, 24.0, 0.0)
        for (i in 0 until count) {
            val idx = (offsetSamples + i) * 2
            buf[idx] = cleanSample(buf[idx])
            buf[idx + 1] = cleanSample(buf[idx + 1])
            val level = maxOf(abs(buf[idx]), abs(buf[idx + 1])).toDouble()
            val c = if (level > env) attack else release
            env = c * env + (1.0 - c) * level
            if (!env.isFinite()) env = 0.0
            val g = if (quality == 0) {
                gainForEnv(makeupSafe)
            } else {
                if (ctrlPos == 0) {
                    ctrlGainFrom = ctrlGain
                    ctrlGain = gainForEnv(makeupSafe)
                }
                val t = (ctrlPos + 1) / 16f
                ctrlPos = (ctrlPos + 1) % 16
                ctrlGainFrom + (ctrlGain - ctrlGainFrom) * t
            }
            buf[idx] *= g
            buf[idx + 1] *= g
        }
    }

    /** Mono version for the vocal chain. Returns processed sample. */
    fun processMono(xIn: Float): Float {
        val x = cleanSample(xIn)
        val level = abs(x).toDouble()
        val c = if (level > env) attackCoeff() else releaseCoeff()
        env = c * env + (1.0 - c) * level
        if (!env.isFinite()) env = 0.0
        val makeupSafe = finD(makeupDb, -24.0, 24.0, 0.0)
        val g = if (quality == 0) {
            gainForEnv(makeupSafe)
        } else {
            if (ctrlPos == 0) {
                ctrlGainFrom = ctrlGain
                ctrlGain = gainForEnv(makeupSafe)
            }
            val t = (ctrlPos + 1) / 16f
            ctrlPos = (ctrlPos + 1) % 16
            ctrlGainFrom + (ctrlGain - ctrlGainFrom) * t
        }
        val y = x * g
        return if (y.isFinite()) y else 0f
    }
}

/** Fast limiter: envelope gain reduction + hard ceiling, guarantees |x| <= ceiling. */
class Limiter(private val sampleRate: Int = SAMPLE_RATE) {
    var ceiling: Float = 0.99f
    private var gain = 1f
    // 3.39: release ~80 ms (was 30): fast release pumped
    // audibly when music and voice hit the ceiling together.
    private val releaseCoeff = exp(-1.0 / (0.08 * sampleRate)).toFloat()
    // 3.32: gain used to jump to ceiling/peak in ONE sample,
    // which waveshapes (distorts) dense sums. Attack over
    // ~0.5 ms instead; the soft ceiling below catches the
    // brief overshoot without squaring it off.
    // 3.39: attack ~1 ms (was 0.5): less waveshaping of
    // dense music+voice sums; soft ceiling catches overshoot.
    private val attackCoeff = exp(-1.0 / (0.001 * sampleRate)).toFloat()

    fun reset() { gain = 1f }

    private fun softCeil(x: Float, ceil: Float): Float {
        val a = abs(x)
        if (a <= ceil) return x
        // Bend toward ceil, never past it, never flat-clipped.
        val bent = ceil - 0.01f * exp(-(a - ceil) / 0.01f)
        return if (x < 0f) -bent else bent
    }

    fun process(buf: FloatArray, offsetSamples: Int, countIn: Int) {
        val count = boundedFrames(buf, offsetSamples, buf, offsetSamples, countIn)
        val ceil = finF(ceiling, 0.01f, 1f, 0.99f)
        if (!gain.isFinite()) gain = 1f
        for (i in 0 until count) {
            val idx = (offsetSamples + i) * 2
            buf[idx] = cleanSample(buf[idx])
            buf[idx + 1] = cleanSample(buf[idx + 1])
            val peak = maxOf(abs(buf[idx]), abs(buf[idx + 1]))
            val target = if (peak > ceil) ceil / peak else 1f
            gain = if (target < gain) {
                target + (gain - target) * attackCoeff
            } else gain + (1f - releaseCoeff) * (target - gain)
            if (!gain.isFinite()) gain = 1f
            buf[idx] = softCeil(buf[idx] * gain, ceil)
            buf[idx + 1] = softCeil(buf[idx + 1] * gain, ceil)
        }
    }
}

/** Bit-depth reduction + sample-rate hold. */
class Bitcrush {
    var bits: Int = 9
    var holdSamples: Int = 2
    private var held = 0f
    private var counter = 0

    fun reset() { held = 0f; counter = 0 }

    fun process(x: Float): Float {
        if (counter <= 0) {
            val levels = (1 shl bits.coerceIn(2, 16)).toFloat()
            held = kotlin.math.round(cleanSample(x) * levels) / levels
            counter = holdSamples.coerceIn(1, 100000)
        }
        counter--
        return if (held.isFinite()) held else 0f
    }
}

/** Ring modulator: multiply by a carrier sine. */
class RingMod(private val sampleRate: Int = SAMPLE_RATE) {
    var carrierHz: Double = 90.0
    /** Crowded tier: polynomial sine instead of Math.sin. */
    var fast: Boolean = false
    private var phase = 0.0
    private var cachedHz = Double.NaN
    private var cachedInc = 0.0
    fun reset() { phase = 0.0 }
    fun process(x: Float): Float {
        if (!phase.isFinite()) phase = 0.0
        val carrier = if (fast) {
            // Parabolic sine approximation, phase in 0..2PI.
            val t = (phase / PI).toFloat() // 0..2
            val u = if (t < 1f) t else t - 2f // -1..1
            4f * u * (1f - abs(u))
        } else sin(phase).toFloat()
        val y = cleanSample(x) * carrier
        if (carrierHz != cachedHz) {
            cachedHz = carrierHz
            cachedInc = 2.0 * PI *
                finD(carrierHz, 0.0, 20000.0, 90.0) / sampleRate
        }
        phase += cachedInc
        if (phase > 2.0 * PI) phase %= 2.0 * PI
        return if (y.isFinite()) y else 0f
    }
}
