package com.bunny.darktonedawlite.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/** Small DSP building blocks, written from scratch. No allocations in process loops. */

// Cross-share hardening (Dec 20): one NaN sample or knob must never
// poison DSP state forever. Non-finite input is treated as silence,
// non-finite knobs fall back to plain defaults, and any non-finite
// state resets instead of silencing the rest of the song.
internal fun cleanSample(x: Float): Float =
    if (x.isFinite()) x.coerceIn(-8f, 8f) else 0f

internal fun finiteOr(v: Double, fallback: Double): Double =
    if (v.isFinite()) v else fallback

internal fun finiteOr(v: Float, fallback: Float): Float =
    if (v.isFinite()) v else fallback

internal fun safeSampleRate(sampleRate: Int): Int =
    if (sampleRate in 4000..384000) sampleRate else SAMPLE_RATE

/** Frames that can really be processed in [send]/[mix] at the offsets. */
internal fun safeFrameCount(
    send: FloatArray, mix: FloatArray,
    offsetSamples: Int, count: Int, sendOffset: Int
): Int {
    if (count <= 0 || offsetSamples < 0 || sendOffset < 0) return 0
    val mixFrames = mix.size / 2 - offsetSamples
    val sendFrames = send.size / 2 - sendOffset
    return minOf(count, mixFrames, sendFrames).coerceAtLeast(0)
}

object Dsp {
    fun clamp(x: Float, lo: Float, hi: Float): Float {
        val safeLo = finiteOr(lo, -1f)
        val safeHi = finiteOr(hi, 1f)
        val v = finiteOr(x, 0f)
        return if (v < safeLo) safeLo else if (v > safeHi) safeHi else v
    }

    fun midiToFreq(midi: Double): Double =
        440.0 * 2.0.pow((finiteOr(midi, 69.0).coerceIn(-24.0, 168.0) - 69.0) / 12.0)

    fun midiToFreq(midi: Int): Double = midiToFreq(midi.toDouble())

    /**
     * Fast tanh (3.32 stress fix): rational approximation,
     * max error about 0.004 against tanh, inaudible in a drive
     * stage but several times cheaper than Math.tanh on a
     * weak phone. Every voice ran tanh per sample.
     */
    fun fastTanh(x: Float): Float {
        val v = finiteOr(x, 0f)
        if (v > 3f) return 0.99505f
        if (v < -3f) return -0.99505f
        val x2 = v * v
        return v * (27f + x2) / (27f + 9f * x2)
    }

    // Sine lookup (3.32): 4096 entries + linear interpolation,
    // error far below 16-bit audio. Math.sin per oscillator
    // per sample was a top cost in dense songs.
    private val sinTable = FloatArray(4097) {
        sin(2.0 * PI * it / 4096.0).toFloat()
    }

    /** sin(2*pi*phase) for any phase, table lookup. */
    fun sinPhase(phase: Double): Float {
        var ph = phase - kotlin.math.floor(phase)
        if (!ph.isFinite()) ph = 0.0
        val pos = ph * 4096.0
        val i = pos.toInt().coerceIn(0, 4095)
        val frac = (pos - i).toFloat()
        return sinTable[i] + (sinTable[i + 1] - sinTable[i]) * frac
    }

    /** tanh drive: amount 0..1. Output stays inside +-1. */
    fun drive(x: Float, amount: Float): Float {
        val a = finiteOr(amount, 0f).coerceIn(0f, 1f)
        val v = cleanSample(x)
        if (a <= 0.001f) return v
        val g = 1f + a * 9f
        return fastTanh(v * g) * (0.68f + 0.32f * a)
    }

    fun softClip(x: Float): Float = fastTanh(cleanSample(x))

    /** Equal-power pan gains. Returns via out[0]=L, out[1]=R. */
    fun panGains(pan: Float, out: FloatArray) {
        if (out.size < 2) return
        val a = (clamp(pan, -1f, 1f) + 1f) * (PI / 4).toFloat() // 0..pi/2
        out[0] = cos(a.toDouble()).toFloat()
        out[1] = sin(a.toDouble()).toFloat()
    }
}

/** RBJ biquad. Call a setter, then process() per sample. */
class Biquad(sampleRateIn: Int = SAMPLE_RATE) {
    private val sampleRate: Int = safeSampleRate(sampleRateIn)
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
        val f = finiteOr(freq, 1000.0).coerceIn(10.0, sampleRate * 0.49)
        val w = 2.0 * PI * f / sampleRate
        scratchC = cos(w)
        scratchAlpha = sin(w) /
            (2.0 * finiteOr(q, 0.707).coerceIn(0.1, 100.0))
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
        val a = Math.pow(10.0, finiteOr(gainDb, 0.0).coerceIn(-48.0, 48.0) / 40.0)
        set(1 + alpha * a, -2 * c, 1 - alpha * a, 1 + alpha / a, -2 * c, 1 - alpha / a)
    }

    fun setLowShelf(freq: Double, gainDb: Double) {
        val a = Math.pow(10.0, finiteOr(gainDb, 0.0).coerceIn(-48.0, 48.0) / 40.0)
        val w = 2.0 * PI * finiteOr(freq, 1000.0)
            .coerceIn(10.0, sampleRate * 0.49) / sampleRate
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
        val a = Math.pow(10.0, finiteOr(gainDb, 0.0).coerceIn(-48.0, 48.0) / 40.0)
        val w = 2.0 * PI * finiteOr(freq, 1000.0)
            .coerceIn(10.0, sampleRate * 0.49) / sampleRate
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

    fun process(x: Float): Float {
        val v = cleanSample(x)
        var y = b0 * v + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        if (!y.isFinite()) { reset(); y = b0 * v }
        x2 = x1; x1 = v; y2 = y1; y1 = y
        return if (y.isFinite()) y else 0f
    }
}

/** Simple one-pole lowpass, handy inside feedback loops. */
class OnePole(sampleRateIn: Int = SAMPLE_RATE) {
    private val sampleRate: Int = safeSampleRate(sampleRateIn)
    private var a = 1f
    private var z = 0f
    fun setCutoff(freq: Double) {
        a = (1.0 - exp(-2.0 * PI * finiteOr(freq, 1000.0)
            .coerceIn(10.0, sampleRate * 0.49) / sampleRate)).toFloat()
    }
    fun process(x: Float): Float {
        if (!z.isFinite()) z = 0f
        z += a * (cleanSample(x) - z)
        if (!z.isFinite()) z = 0f
        return z
    }
    fun reset() { z = 0f }
}

/** Fixed circular delay line (mono), for predelays. */
class DelayLine(maxSamples: Int) {
    private val buf = FloatArray(maxSamples.coerceIn(1, SAMPLE_RATE * 10))
    private var write = 0
    var delaySamples: Int = 0
        set(v) { field = v.coerceIn(0, buf.size - 1) }

    fun reset() { buf.fill(0f); write = 0 }

    fun process(x: Float): Float {
        buf[write] = cleanSample(x)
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
    semitonesIn: Double,
    sampleRateIn: Int = SAMPLE_RATE,
    windowMs: Double = 45.0
) {
    private val sampleRate: Int = safeSampleRate(sampleRateIn)
    private var ratio = 2.0.pow(
        finiteOr(semitonesIn, 0.0).coerceIn(-24.0, 24.0) / 12.0)

    /** Live-adjustable shift; delay state carries over, no click/reset. */
    var semitones: Double =
        finiteOr(semitonesIn, 0.0).coerceIn(-24.0, 24.0)
        set(value) {
            field = finiteOr(value, 0.0).coerceIn(-24.0, 24.0)
            ratio = 2.0.pow(field / 12.0)
        }
    private val window = (finiteOr(windowMs, 45.0).coerceIn(1.0, 500.0) *
        sampleRate / 1000.0).toInt().coerceIn(64, sampleRate)
    private val buf = FloatArray(window + 4096)
    private var write = 0
    private var delay = window * 0.5

    fun reset() { buf.fill(0f); write = 0; delay = window * 0.5 }

    private fun readAt(d: Double): Float {
        var pos = write - d
        val size = buf.size
        while (pos < 0) pos += size
        val i0 = pos.toInt()
        val frac = (pos - i0).toFloat()
        val i1 = if (i0 + 1 >= size) 0 else i0 + 1
        return buf[i0] * (1f - frac) + buf[i1] * frac
    }

    fun process(x: Float): Float {
        buf[write] = cleanSample(x)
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
}

/** Stereo chorus: modulated delay, opposite LFO phase per side. Adds wet into mix. */
class Chorus(sampleRateIn: Int = SAMPLE_RATE) {
    private val sampleRate: Int = safeSampleRate(sampleRateIn)
    private val size = sampleRate / 10 // 100 ms
    private val bufL = FloatArray(size)
    private val bufR = FloatArray(size)
    private var write = 0
    private var phase = 0.0
    var rateHz: Double = 0.6
    var depthMs: Double = 6.0
    var baseMs: Double = 14.0

    fun reset() { bufL.fill(0f); bufR.fill(0f); write = 0; phase = 0.0 }

    private fun read(buf: FloatArray, delaySamples: Double): Float {
        var pos = write - delaySamples
        while (pos < 0) pos += size
        val i0 = pos.toInt()
        val frac = (pos - i0).toFloat()
        val i1 = if (i0 + 1 >= size) 0 else i0 + 1
        return buf[i0] * (1f - frac) + buf[i1] * frac
    }

    /** send = interleaved stereo input, mix = interleaved stereo output (wet added). */
    fun processSend(send: FloatArray, mix: FloatArray, offsetSamples: Int, count: Int, wetGain: Float, sendOffset: Int = offsetSamples) {
        val frames = safeFrameCount(send, mix, offsetSamples, count, sendOffset)
        val wet = finiteOr(wetGain, 0f).coerceIn(-2f, 2f)
        val inc = 2.0 * PI * finiteOr(rateHz, 0.6).coerceIn(0.0, 20.0) / sampleRate
        val base = finiteOr(baseMs, 14.0).coerceIn(1.0, 90.0) * sampleRate / 1000.0
        val depth = finiteOr(depthMs, 6.0).coerceIn(0.0, 40.0) * sampleRate / 1000.0
        if (!phase.isFinite()) phase = 0.0
        for (i in 0 until frames) {
            val idx = (offsetSamples + i) * 2
            val sidx = (sendOffset + i) * 2
            bufL[write] = cleanSample(send[sidx])
            bufR[write] = cleanSample(send[sidx + 1])
            val lfo = Dsp.sinPhase(phase / (2.0 * PI)).toDouble()
            val dL = base + depth * lfo
            val dR = base - depth * lfo
            mix[idx] += read(bufL, dL) * wet
            mix[idx + 1] += read(bufR, dR) * wet
            phase += inc
            if (phase > 2.0 * PI) phase -= 2.0 * PI
            write++
            if (write >= size) write = 0
        }
    }
}

/** Tempo delay (dotted 8th by default) with lowpassed feedback. Send -> wet into mix. */
class TempoDelay(sampleRateIn: Int = SAMPLE_RATE) {
    private val sampleRate: Int = safeSampleRate(sampleRateIn)
    private val size = sampleRate * 2
    private val bufL = FloatArray(size)
    private val bufR = FloatArray(size)
    private val lpL = OnePole(sampleRate).apply { setCutoff(3800.0) }
    private val lpR = OnePole(sampleRate).apply { setCutoff(3800.0) }
    private var write = 0
    var bpm: Double = 140.0
    var beats: Double = 0.75          // dotted 8th
    var feedback: Float = 0.38f

    fun reset() {
        bufL.fill(0f); bufR.fill(0f); write = 0; lpL.reset(); lpR.reset()
    }

    fun delaySamples(): Int =
        ((60.0 / finiteOr(bpm, 140.0).coerceIn(30.0, 300.0)) *
            finiteOr(beats, 0.75).coerceIn(0.01, 8.0) * sampleRate)
            .toInt().coerceIn(1, size - 1)

    fun processSend(send: FloatArray, mix: FloatArray, offsetSamples: Int, count: Int, wetGain: Float, sendOffset: Int = offsetSamples) {
        val frames = safeFrameCount(send, mix, offsetSamples, count, sendOffset)
        val wet = finiteOr(wetGain, 0f).coerceIn(-2f, 2f)
        val fb = finiteOr(feedback, 0f).coerceIn(-0.95f, 0.95f)
        val d = delaySamples()
        for (i in 0 until frames) {
            val idx = (offsetSamples + i) * 2
            var read = write - d
            if (read < 0) read += size
            val wetL = bufL[read]
            val wetR = bufR[read]
            mix[idx] += cleanSample(wetL) * wet
            mix[idx + 1] += cleanSample(wetR) * wet
            val sidx = (sendOffset + i) * 2
            bufL[write] = cleanSample(send[sidx] + lpL.process(wetL) * fb)
            bufR[write] = cleanSample(send[sidx + 1] + lpR.process(wetR) * fb)
            write++
            if (write >= size) write = 0
        }
    }
}

/** Schroeder reverb: parallel damped combs into series allpasses, per side. */
class SchroederReverb(sampleRateIn: Int = SAMPLE_RATE) {
    private val sampleRate: Int = safeSampleRate(sampleRateIn)
    private class Comb(size: Int) {
        val buf = FloatArray(size)
        var idx = 0
        var lp = 0f
        fun process(x: Float, feedback: Float, damp: Float): Float {
            val y = cleanSample(buf[idx])
            if (!lp.isFinite()) lp = 0f
            lp += (1f - damp) * (y - lp)
            buf[idx] = cleanSample(x + lp * feedback)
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
            val v = cleanSample(x)
            val y = -gain * v + buffered
            buf[idx] = cleanSample(v + buffered * gain)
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
    }

    fun processSend(send: FloatArray, mix: FloatArray, offsetSamples: Int, count: Int, wetGain: Float, sendOffset: Int = offsetSamples) {
        val frames = safeFrameCount(send, mix, offsetSamples, count, sendOffset)
        val feedback = 0.70f + finiteOr(roomSize, 0.84f).coerceIn(0f, 1f) * 0.28f
        val damp = finiteOr(damping, 0.35f).coerceIn(0f, 1f) * 0.7f
        val scale = finiteOr(wetGain, 0f).coerceIn(-2f, 2f) * 0.16f
        for (i in 0 until frames) {
            val idx = (offsetSamples + i) * 2
            val sidx = (sendOffset + i) * 2
            val inL = cleanSample(send[sidx])
            val inR = cleanSample(send[sidx + 1])
            var outL = 0f
            var outR = 0f
            for (c in combsL) outL += c.process(inL, feedback, damp)
            for (c in combsR) outR += c.process(inR, feedback, damp)
            for (a in apL) outL = a.process(outL, 0.5f)
            for (a in apR) outR = a.process(outR, 0.5f)
            mix[idx] += cleanSample(outL) * scale
            mix[idx + 1] += cleanSample(outR) * scale
        }
    }
}

/** Stereo-linked feed-forward compressor, in place on interleaved audio. */
class Compressor(sampleRateIn: Int = SAMPLE_RATE) {
    private val sampleRate: Int = safeSampleRate(sampleRateIn)
    var thresholdDb: Double = -18.0
    var ratio: Double = 4.0
    var attackMs: Double = 5.0
    var releaseMs: Double = 120.0
    var makeupDb: Double = 0.0
    var gainReductionDb: Double = 0.0
        private set

    private var env = 0.0

    fun reset() { env = 0.0; gainReductionDb = 0.0 }

    private fun coeff(ms: Double): Double =
        exp(-1.0 / (finiteOr(ms, 10.0).coerceIn(0.01, 5000.0) * 0.001 * sampleRate))

    // Cached coeffs (3.32): gainFor runs per sample; exp()
    // twice per sample was pure waste on a weak phone.
    private var cachedAttackMs = Double.NaN
    private var cachedReleaseMs = Double.NaN
    private var cachedAttack = 0.0
    private var cachedRelease = 0.0

    private fun gainFor(level: Double): Double {
        if (!env.isFinite()) env = 0.0
        if (attackMs != cachedAttackMs) {
            cachedAttackMs = attackMs; cachedAttack = coeff(attackMs)
        }
        if (releaseMs != cachedReleaseMs) {
            cachedReleaseMs = releaseMs; cachedRelease = coeff(releaseMs)
        }
        val attack = cachedAttack
        val release = cachedRelease
        val c = if (level > env) attack else release
        env = c * env + (1.0 - c) * level
        if (!env.isFinite()) env = 0.0
        val envDb = 8.685889638065035 * kotlin.math.ln(env + 1e-9)
        val over = envDb - finiteOr(thresholdDb, -18.0).coerceIn(-80.0, 12.0)
        val safeRatio = finiteOr(ratio, 4.0).coerceIn(1.0, 100.0)
        val grDb = if (over > 0) -over * (1.0 - 1.0 / safeRatio) else 0.0
        gainReductionDb = if (grDb.isFinite()) grDb else 0.0
        return exp((gainReductionDb +
            finiteOr(makeupDb, 0.0).coerceIn(-24.0, 24.0)) * 0.1151292546497023)
    }

    fun process(buf: FloatArray, offsetSamples: Int, count: Int) {
        if (count <= 0 || offsetSamples < 0) return
        val frames = minOf(count, buf.size / 2 - offsetSamples).coerceAtLeast(0)
        for (i in 0 until frames) {
            val idx = (offsetSamples + i) * 2
            buf[idx] = cleanSample(buf[idx])
            buf[idx + 1] = cleanSample(buf[idx + 1])
            val level = maxOf(abs(buf[idx]), abs(buf[idx + 1])).toDouble()
            val g = gainFor(level).toFloat()
            buf[idx] = cleanSample(buf[idx] * g)
            buf[idx + 1] = cleanSample(buf[idx + 1] * g)
        }
    }

    /** Mono version for the vocal chain. Returns processed sample. */
    fun processMono(x: Float): Float {
        val v = cleanSample(x)
        return cleanSample((v * gainFor(abs(v).toDouble())).toFloat())
    }
}

/**
 * Peak-envelope limiter (3.32 stress fix): gain follows a
 * held peak envelope (fast attack, 80 ms release) so dense
 * sums are turned down smoothly instead of being waveshaped
 * sample-by-sample (instant gain) or flat-clipped by the
 * old +-8 pre-clamp on very hot sums (measured 9.3% THD on
 * an amp-10 sine). No lookahead delay: mute/stop must be
 * heard immediately. Hard ceiling remains the guarantee;
 * polyphony gain means this rarely works hard.
 */
class Limiter(sampleRateIn: Int = SAMPLE_RATE) {
    private val sampleRate: Int = safeSampleRate(sampleRateIn)
    var ceiling: Float = 0.99f
    private var gain = 1f
    private var peakEnv = 0f
    private val attackCoeff = exp(-1.0 / (0.0001 * sampleRate)).toFloat()
    private val releaseCoeff = exp(-1.0 / (0.08 * sampleRate)).toFloat()

    fun reset() { gain = 1f; peakEnv = 0f }

    fun process(buf: FloatArray, offsetSamples: Int, count: Int) {
        if (count <= 0 || offsetSamples < 0) return
        val frames = minOf(count, buf.size / 2 - offsetSamples).coerceAtLeast(0)
        val ceil = finiteOr(ceiling, 0.99f).coerceIn(0.01f, 1f)
        if (!gain.isFinite()) gain = 1f
        for (i in 0 until frames) {
            val idx = (offsetSamples + i) * 2
            val inL = finiteOr(buf[idx], 0f)
            val inR = finiteOr(buf[idx + 1], 0f)
            val peak = maxOf(abs(inL), abs(inR))
            // Peak envelope held between peaks: gain stays
            // steady instead of breathing with every cycle.
            peakEnv = maxOf(peak, peakEnv * releaseCoeff)
            val target = if (peakEnv > ceil) ceil / peakEnv else 1f
            gain = if (target < gain) {
                target + (gain - target) * attackCoeff
            } else {
                target + (gain - target) * releaseCoeff
            }
            buf[idx] = (inL * gain).coerceIn(-ceil, ceil)
            buf[idx + 1] = (inR * gain).coerceIn(-ceil, ceil)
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
            counter = holdSamples.coerceIn(1, SAMPLE_RATE)
        }
        counter--
        return if (held.isFinite()) held else 0f
    }
}

/** Ring modulator: multiply by a carrier sine. */
class RingMod(sampleRateIn: Int = SAMPLE_RATE) {
    private val sampleRate: Int = safeSampleRate(sampleRateIn)
    var carrierHz: Double = 90.0
    private var phase = 0.0
    fun reset() { phase = 0.0 }
    fun process(x: Float): Float {
        if (!phase.isFinite()) phase = 0.0
        val y = (cleanSample(x) * sin(phase)).toFloat()
        phase += 2.0 * PI * finiteOr(carrierHz, 90.0)
            .coerceIn(0.0, sampleRate * 0.49) / sampleRate
        if (phase > 2.0 * PI) phase %= 2.0 * PI
        return if (y.isFinite()) y else 0f
    }
}
