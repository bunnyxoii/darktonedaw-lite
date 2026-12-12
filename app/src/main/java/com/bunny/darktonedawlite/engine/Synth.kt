package com.bunny.darktonedawlite.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesized voices. Every sound is generated here in code; no samples.
 * A Voice renders into interleaved stereo mix + three send buses.
 * No allocations after construction.
 */
class Voice(
    val instrument: InstrumentId,
    val midi: Int,
    val velocity: Float,
    /** Gate length in samples; Long.MAX_VALUE = held until noteOff(). Drums ignore it. */
    gateSamples: Long,
    private val drive: Float,
    private val cutoff: Float,          // 0..1
    volume: Float,
    pan: Float,
    delaySend: Float,
    reverbSend: Float,
    chorusSend: Float,
    private val sampleRate: Int = SAMPLE_RATE,
    /** User-loaded one-shot (mono 48 kHz). When set, it replaces the synth. */
    private val sampleData: FloatArray? = null,
    private val sampleRootMidi: Int = 60,
    private val sampleOffsetSec: Double = -1.0
) {
    private val gate: Long = gateSamples
    private var age: Long = 0
    private var releasedAt: Long = -1
    var finished: Boolean = false
        private set
    val isLiveHeld: Boolean get() = gate == Long.MAX_VALUE && releasedAt < 0

    private val freq = Dsp.midiToFreq(midi)
    private val phases = DoubleArray(8)
    private val phaseInc = DoubleArray(8)
    // Deterministic seed: same voice sequence renders identically every time
    // (stems match the mix, exports are reproducible).
    private var noiseState: Int = run {
        val n = seedCounter.incrementAndGet()
        val seed = 0x2545F491 xor (midi * 2654435761L).toInt() xor (n * 0x9E3779B9.toInt())
        if (seed == 0) 0x1234567 else seed
    }

    private val filter = Biquad(sampleRate)
    private val filter2 = Biquad(sampleRate)
    private val filter3 = Biquad(sampleRate)
    private val hp = Biquad(sampleRate)

    private val panTmp = FloatArray(2)
    private val gainL: Float
    private val gainR: Float
    private val sendDelay: Float
    private val sendReverb: Float
    private val sendChorus: Float

    // Envelope shape per instrument (seconds).
    private val attackSec: Double
    private val decaySec: Double     // one-shot decay / decay-to-sustain time
    private val sustainLevel: Float
    private val releaseSec: Double
    private val oneShot: Boolean

    // Incremental envelope state (no exp() per sample).
    private var envStage = 0          // 0 attack, 1 decay/sustain, 2 release
    private var envLevel = 0f
    private var attackInc = 0f
    private var decayCoeff = 1f
    private var releaseCoeff = 1f
    // Per-instrument decay states.
    private var samplePos: Double =
        if (sampleOffsetSec > 0.0) sampleOffsetSec * sampleRate else 0.0
    private val sampleRateRatio: Double =
        Math.pow(2.0, (midi - sampleRootMidi) / 12.0)
    private val sampleFilter = Biquad(sampleRate)
    private var sampleGateGain = 1f
    private var kickFreq = 155.0
    private var bodyEnv = 1f
    private var clapTail = 1f
    private var modEnv = 1f

    init {
        Dsp.panGains(pan, panTmp)
        val level = volume * velocity * instrumentLevel(instrument)
        gainL = level * panTmp[0] * 1.4142f
        gainR = level * panTmp[1] * 1.4142f
        sendDelay = delaySend
        sendReverb = reverbSend
        sendChorus = chorusSend

        when (instrument) {
            InstrumentId.KICK -> { attackSec = 0.001; decaySec = 0.30; sustainLevel = 0f; releaseSec = 0.03; oneShot = true }
            InstrumentId.SNARE -> { attackSec = 0.001; decaySec = 0.20; sustainLevel = 0f; releaseSec = 0.03; oneShot = true }
            InstrumentId.HAT -> {
                attackSec = 0.001
                decaySec = if (midi == 46 || gateSamples > sampleRate / 4) 0.35 else 0.055
                sustainLevel = 0f; releaseSec = 0.02; oneShot = true
            }
            InstrumentId.CLAP -> { attackSec = 0.001; decaySec = 0.28; sustainLevel = 0f; releaseSec = 0.03; oneShot = true }
            InstrumentId.INDUSTRIAL -> { attackSec = 0.001; decaySec = 0.55; sustainLevel = 0f; releaseSec = 0.05; oneShot = true }
            InstrumentId.BASS -> { attackSec = 0.003; decaySec = 0.18; sustainLevel = 0.75f; releaseSec = 0.06; oneShot = false }
            InstrumentId.LEAD -> { attackSec = 0.005; decaySec = 0.25; sustainLevel = 0.8f; releaseSec = 0.12; oneShot = false }
            InstrumentId.PAD -> { attackSec = 0.45; decaySec = 0.8; sustainLevel = 0.85f; releaseSec = 0.6; oneShot = false }
            InstrumentId.PLUCK -> { attackSec = 0.002; decaySec = 0.45; sustainLevel = 0.05f; releaseSec = 0.08; oneShot = false }
            InstrumentId.CHOIR -> { attackSec = 0.35; decaySec = 0.7; sustainLevel = 0.85f; releaseSec = 0.55; oneShot = false }
        }

        attackInc = (1.0 / (attackSec * sampleRate)).toFloat()
        decayCoeff = exp(-1.0 / ((if (oneShot) decaySec * 0.38 else decaySec * 0.4) * sampleRate)).toFloat()
        releaseCoeff = exp(-1.0 / (releaseSec * 0.35 * sampleRate)).toFloat()

        // Oscillator tunings.
        when (instrument) {
            InstrumentId.LEAD -> {
                // 7-voice supersaw, ~18 cents total spread.
                val cents = doubleArrayOf(-18.0, -12.0, -6.0, 0.0, 6.0, 12.0, 18.0)
                for (i in 0..6) phaseInc[i] = freq * Math.pow(2.0, cents[i] / 1200.0) / sampleRate
                phases[0] = 0.0; phases[1] = 0.13; phases[2] = 0.37; phases[3] = 0.51
                phases[4] = 0.67; phases[5] = 0.83; phases[6] = 0.29
            }
            InstrumentId.HAT -> {
                // Metallic square cluster (inharmonic partials), highpassed hard.
                val ratios = doubleArrayOf(1.0, 1.34, 1.47, 1.78, 2.23, 3.21)
                for (i in 0..5) phaseInc[i] = 263.0 * ratios[i] * 4.0 / sampleRate
            }
            InstrumentId.PAD, InstrumentId.CHOIR -> {
                phaseInc[0] = freq * Math.pow(2.0, -7.0 / 1200.0) / sampleRate
                phaseInc[1] = freq / sampleRate
                phaseInc[2] = freq * Math.pow(2.0, 7.0 / 1200.0) / sampleRate
                phaseInc[3] = freq * 0.5 / sampleRate
                phases[1] = 0.33; phases[2] = 0.66
            }
            InstrumentId.INDUSTRIAL -> {
                val base = freq * 2.0
                phaseInc[3] = base * 2.76 / sampleRate
                phaseInc[4] = base * 5.41 / sampleRate
                phaseInc[5] = base / sampleRate
            }
            else -> {
                phaseInc[0] = freq / sampleRate
                phaseInc[1] = freq * 0.5 / sampleRate   // sub
                phaseInc[2] = freq * 2.0 / sampleRate
            }
        }

        // Static filter setup; envelope-driven ones update per block chunk.
        when (instrument) {
            InstrumentId.HAT -> hp.setHighpass(6800.0)
            InstrumentId.SNARE -> { hp.setHighpass(1400.0); filter.setBandpass(190.0, 1.2) }
            InstrumentId.CLAP -> filter.setBandpass(1150.0, 1.1)
            InstrumentId.CHOIR -> {
                // "Ah" vowel formants.
                filter.setBandpass(730.0, 4.0)
                filter2.setBandpass(1090.0, 6.0)
                filter3.setBandpass(2440.0, 8.0)
                hp.setLowpass(cutoffHz(900.0, 9000.0), 0.707)
            }
            InstrumentId.PAD -> filter.setLowpass(cutoffHz(400.0, 5200.0), 0.8)
            InstrumentId.LEAD -> filter.setLowpass(cutoffHz(600.0, 11000.0), 1.1)
            InstrumentId.BASS, InstrumentId.PLUCK -> filter.setLowpass(cutoffHz(180.0, 6500.0), 2.2)
            else -> filter.setLowpass(cutoffHz(500.0, 12000.0), 0.707)
        }
        sampleFilter.setLowpass(cutoffHz(400.0, 16000.0), 0.707)
    }

    private fun cutoffHz(lo: Double, hi: Double): Double =
        lo * Math.pow(hi / lo, cutoff.coerceIn(0f, 1f).toDouble())

    fun noteOff() {
        if (releasedAt < 0) releasedAt = age
    }

    private fun noise(): Float {
        var x = noiseState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        noiseState = x
        return (x ushr 8) / 8388608f - 1f
    }

    private fun polyBlep(t: Double, dt: Double): Double {
        if (t < dt) {
            val x = t / dt
            return x + x - x * x - 1.0
        }
        if (t > 1.0 - dt) {
            val x = (t - 1.0) / dt
            return x * x + x + x + 1.0
        }
        return 0.0
    }

    private fun saw(i: Int): Float {
        val t = phases[i]
        val v = 2.0 * t - 1.0 - polyBlep(t, phaseInc[i])
        phases[i] += phaseInc[i]
        if (phases[i] >= 1.0) phases[i] -= 1.0
        return v.toFloat()
    }

    private fun square(i: Int): Float {
        val t = phases[i]
        var v = if (t < 0.5) 1.0 else -1.0
        v += polyBlep(t, phaseInc[i])
        var t2 = t + 0.5
        if (t2 >= 1.0) t2 -= 1.0
        v -= polyBlep(t2, phaseInc[i])
        phases[i] += phaseInc[i]
        if (phases[i] >= 1.0) phases[i] -= 1.0
        return v.toFloat()
    }

    private fun sine(i: Int): Float {
        val v = sin(2.0 * PI * phases[i]).toFloat()
        phases[i] += phaseInc[i]
        if (phases[i] >= 1.0) phases[i] -= 1.0
        return v
    }

    /** Envelope value at current age; also decides finished. */
    private fun envelope(): Float {
        if (sampleData != null) {
            // Samples end when the audio ends (see sample()) or on release.
            if (releasedAt >= 0) {
                envLevel *= releaseCoeff
                if (envLevel < 0.0008f) finished = true
                return envLevel
            }
            envLevel = 1f
            return envLevel
        }
        if (!oneShot && envStage < 2 &&
            (releasedAt >= 0 || (gate != Long.MAX_VALUE && age >= gate))
        ) {
            envStage = 2
            if (envLevel < 0.05f) envLevel = 0.05f
        }
        when (envStage) {
            0 -> {
                envLevel += attackInc
                if (envLevel >= 1f) { envLevel = 1f; envStage = 1 }
            }
            1 -> {
                envLevel = if (oneShot) envLevel * decayCoeff
                    else sustainLevel + (envLevel - sustainLevel) * decayCoeff
                if (oneShot && envLevel < 0.0008f) finished = true
            }
            else -> {
                envLevel *= releaseCoeff
                if (envLevel < 0.0008f) finished = true
            }
        }
        return envLevel
    }

    private fun sample(env: Float): Float {
        val t = age.toDouble() / sampleRate
        val data = sampleData
        if (data != null) {
            if (samplePos >= data.size - 1) {
                finished = true
                return 0f
            }
            val i0 = samplePos.toInt()
            val frac = (samplePos - i0).toFloat()
            val v = data[i0] + (data[i0 + 1] - data[i0]) * frac
            samplePos += sampleRateRatio
            // Short fade at the very start/end of the sample kills clicks.
            val edge = minOf(samplePos, data.size - samplePos)
            val edgeGain = if (edge < 96.0) (edge / 96.0).toFloat().coerceIn(0f, 1f) else 1f
            val shaped = sampleFilter.process(Dsp.drive(v, drive * 0.5f))
            // Sample notes ring until the sample ends; a finite gate
            // (sequencer note length, e.g. a chop slice) fades them out
            // quickly at the gate end instead of cutting with a click.
            if (releasedAt >= 0) {
                sampleGateGain = env
            } else if (gate != Long.MAX_VALUE && age >= gate) {
                sampleGateGain *= 0.9993f // ~30 ms fade
                if (sampleGateGain < 0.001f) finished = true
            }
            return shaped * edgeGain * sampleGateGain * 1.15f
        }
        return when (instrument) {
            InstrumentId.KICK -> {
                // Pitch envelope 155 -> 44 Hz, click transient, saturation.
                phaseInc[0] = kickFreq / sampleRate
                kickFreq = 44.0 + (kickFreq - 44.0) * 0.999256
                var v = sine(0)
                if (t < 0.006) v += noise() * 0.35f * (1f - (t / 0.006).toFloat())
                Dsp.drive(v * env, 0.25f + drive * 0.6f)
            }
            InstrumentId.SNARE -> {
                phaseInc[0] = 192.0 / sampleRate
                val body = filter.process(sine(0)) * 1.6f * bodyEnv
                bodyEnv *= 0.999537f
                val snap = hp.process(noise()) * 0.8f
                Dsp.drive((body + snap) * env, drive * 0.5f)
            }
            InstrumentId.HAT -> {
                var v = 0f
                for (i in 0..5) v += square(i)
                hp.process(v * 0.16f) * env
            }
            InstrumentId.CLAP -> {
                // Three quick bursts then a tail.
                val burst = when {
                    t < 0.012 -> 1f
                    t < 0.024 -> 0.25f
                    t < 0.036 -> 0.9f
                    t < 0.048 -> 0.25f
                    t < 0.060 -> 0.8f
                    else -> { clapTail *= 0.999769f; clapTail }
                }
                filter.process(noise()) * 2.2f * burst * env
            }
            InstrumentId.INDUSTRIAL -> {
                // FM pipe: inharmonic modulator ratios, metallic decay.
                val mod = sine(3) * 2.4f * modEnv + sine(4) * 1.1f * modEnv
                modEnv *= 0.999769f   // exp(-1/(0.09*48000))
                val v = sin(2.0 * PI * phases[5] + mod).toFloat()
                phases[5] += phaseInc[5]
                if (phases[5] >= 1.0) phases[5] -= 1.0
                Dsp.drive(v * env, drive * 0.6f)
            }
            InstrumentId.BASS -> {
                val raw = saw(0) * 0.75f + sine(1) * 0.85f   // saw + clean sub
                val driven = Dsp.drive(raw, 0.2f + drive * 0.75f)
                filter.process(driven) * env
            }
            InstrumentId.LEAD -> {
                var v = 0f
                for (i in 0..6) v += saw(i)
                val driven = Dsp.drive(v * 0.22f, drive * 0.55f)
                filter.process(driven) * env * 1.5f
            }
            InstrumentId.PAD -> {
                val v = (saw(0) + saw(1) + saw(2)) * 0.30f + sine(3) * 0.25f
                filter.process(v) * env
            }
            InstrumentId.PLUCK -> {
                val v = saw(0) * 0.6f + square(2) * 0.25f
                filter.process(Dsp.drive(v, drive * 0.4f)) * env
            }
            InstrumentId.CHOIR -> {
                val src = (saw(0) + saw(1) + saw(2)) * 0.34f + noise() * 0.015f
                val v = filter.process(src) * 1.9f + filter2.process(src) * 1.2f +
                    filter3.process(src) * 0.55f
                hp.process(v) * env
            }
        }
    }

    /**
     * Render [count] samples starting at [offsetSamples] in the interleaved buffers.
     * [duck] (optional, per-sample gain) is applied to BASS voices for sidechain.
     */
    fun render(
        mix: FloatArray, delayBus: FloatArray, reverbBus: FloatArray, chorusBus: FloatArray,
        offsetSamples: Int, count: Int, duck: FloatArray?
    ) {
        if (finished) return
        val ducked = instrument == InstrumentId.BASS && duck != null
        val filterEnv = instrument == InstrumentId.BASS || instrument == InstrumentId.PLUCK
        for (i in 0 until count) {
            val env = envelope()
            // Filter envelope: cutoff opens on the attack, settles with the amp env.
            if (filterEnv && i % 64 == 0) {
                filter.setLowpass(cutoffHz(180.0, 6500.0) * (0.30 + 0.70 * env), 2.2)
            }
            if (finished) return
            var s = sample(env)
            if (ducked) s *= duck!![offsetSamples + i]
            val idx = (offsetSamples + i) * 2
            val l = s * gainL
            val r = s * gainR
            mix[idx] += l
            mix[idx + 1] += r
            if (sendDelay > 0f) {
                delayBus[idx] += l * sendDelay
                delayBus[idx + 1] += r * sendDelay
            }
            if (sendReverb > 0f) {
                reverbBus[idx] += l * sendReverb
                reverbBus[idx + 1] += r * sendReverb
            }
            if (sendChorus > 0f) {
                chorusBus[idx] += l * sendChorus
                chorusBus[idx + 1] += r * sendChorus
            }
            age++
        }
        // Long held notes with near-zero envelope can retire early.
        if (!oneShot && releasedAt < 0 && gate == Long.MAX_VALUE && sustainLevel < 0.06f &&
            age > sampleRate * 2L
        ) finished = true
    }

    companion object {
        private val seedCounter = java.util.concurrent.atomic.AtomicInteger(0)

        /** Reset deterministic noise seeding (offline renders call this). */
        fun resetSeeds() { seedCounter.set(0) }

        private fun instrumentLevel(inst: InstrumentId): Float = when (inst) {
            InstrumentId.KICK -> 0.82f
            InstrumentId.SNARE -> 0.75f
            InstrumentId.HAT -> 0.5f
            InstrumentId.CLAP -> 0.7f
            InstrumentId.INDUSTRIAL -> 0.65f
            InstrumentId.BASS -> 0.60f
            InstrumentId.LEAD -> 0.7f
            InstrumentId.PAD -> 0.75f
            InstrumentId.PLUCK -> 0.75f
            InstrumentId.CHOIR -> 0.8f
        }

        /** Convenience factory from a channel's current settings. */
        fun fromChannel(
            channel: Channel, midi: Int, velocity: Float, gateSamples: Long,
            sampleRate: Int = SAMPLE_RATE,
            sampleData: FloatArray? = null,
            sampleOffsetSec: Double = -1.0
        ): Voice = Voice(
            channel.instrument, midi, velocity, gateSamples,
            channel.drive, channel.cutoff, channel.volume, channel.pan,
            channel.delaySend, channel.reverbSend, channel.chorusSend, sampleRate,
            sampleData, channel.sampleRootMidi, sampleOffsetSec
        )
    }
}
