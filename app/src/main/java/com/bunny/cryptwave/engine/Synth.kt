package com.bunny.cryptwave.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Synthesized voices. Every sound is generated here in code; no samples
 * (except sounds the user loads themselves, or our own bundled renders
 * passed in as sampleData). A Voice renders into interleaved stereo mix
 * + three send buses. Oscillators are polyBLEP anti-aliased; the Shape
 * Sound distortion stage is 2x oversampled. No allocations after construction.
 *
 * Instruments map onto a smaller set of synthesis recipes with per-instrument
 * parameter tweaks (pitch, decay, brightness, noise mix...), so the whole
 * 60+ sound library stays small and every sound still works with Shape
 * Sound and per-block adjustments.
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
    private val sampleOffsetSec: Double = -1.0,
    /** Shape Sound + per-block effective settings (neutral = original sound). */
    private val shape: SoundShape = SoundShape(),
    private val blockPitch: Double = 0.0,
    private val blockTone: Float = 0f,
    private val blockDistortion: Float = -1f,
    private val blockDistortionType: DistortionType? = null,
    private val eqLow: Float = 0f,
    private val eqMid: Float = 0f,
    private val eqHigh: Float = 0f,
    private val compAmount: Float = 0f,
    private val blockLength: Double = 1.0,
    /** Previous note pitch on this channel, for glide/portamento. */
    private val glideFromMidi: Double? = null,
    /** The block itself, for Held Tone live tweaks (read each block). */
    private val liveNote: NoteEvent? = null,
    /** Start part-way into the sound (seek / loop joining mid-hold). */
    private val initialAgeSamples: Long = 0,
    /** Sub-block onset delay (queued live keys, 3.36). */
    startDelaySamples: Int = 0
) {
    private var delayLeft: Int = startDelaySamples.coerceAtLeast(0)
    private var releaseAfterOnset: Int = -1
    private enum class Recipe {
        KICK, SNARE, HAT, CLAP, METAL, TOM, NOISE, BASS, LEAD, PAD, PLUCK,
        CHOIR, BELL, GUITAR, FX_SWEEP, FX_HIT, DRONE, KEYS
    }

    // Every input sanitized once (DarkTone PC share): a corrupt
    // channel shape / knob must never render non-finite.
    private val safeShape: SoundShape = shape.sanitized()
    private val safeMidi: Int = midi.coerceIn(0, 127)
    private val safeVelocity: Float = finF(velocity, 0f, 1.5f, 0f)
    private val safeDrive: Float = finF(drive, 0f, 1f, 0f)
    private val safeCutoff: Float = finF(cutoff, 0f, 1f, 0.75f)
    private val safeEqLow: Float = finF(eqLow, -1f, 1f, 0f)
    private val safeEqMid: Float = finF(eqMid, -1f, 1f, 0f)
    private val safeEqHigh: Float = finF(eqHigh, -1f, 1f, 0f)
    private val safeComp: Float = finF(compAmount, 0f, 1f, 0f)
    private val safeBlockPitch: Double = finD(blockPitch, -24.0, 24.0, 0.0)
    private val safeBlockTone: Float = finF(blockTone, -1f, 1f, 0f)
    private val safeBlockDistortion: Float = finF(blockDistortion, -1f, 1f, -1f)
    private val safeBlockLength: Double = finD(blockLength, 0.05, 8.0, 1.0)
    private val safeGlideFrom: Double? =
        glideFromMidi?.let { finD(it, 0.0, 127.0, 60.0) }
    private val safeSampleRoot: Int = sampleRootMidi.coerceIn(0, 127)
    private val safeSampleOffset: Double = finD(sampleOffsetSec, -1.0, 3600.0, -1.0)

    private val recipe: Recipe = recipeFor(instrument)
    private val tweak: Tweak = tweakFor(instrument)
    private val gate: Long = gateSamples
    private var age: Long = initialAgeSamples.coerceAtLeast(0)
    private var releasedAt: Long = -1
    var finished: Boolean = false
        private set
    val isLiveHeld: Boolean get() = gate == Long.MAX_VALUE && releasedAt < 0
    /** Age in samples + rough loudness, for quietest-first
     *  voice stealing when the grid is crowded (3.32). */
    val ageSamples: Long get() = age
    fun loudness(): Float = envLevel * safeVelocity *
        maxOf(gainL, gainR)
    /** Fading out (released/choked): safe to let it finish. */
    val isReleasing: Boolean get() = releasedAt >= 0
    /** Gate ended (release tail only): a same-pitch
     *  retrigger may fade this tail in a dense grid. */
    val isGateEnded: Boolean
        get() = gate != Long.MAX_VALUE && age >= gate

    /** Effective pitch offset: channel safeShape + this block. */
    private val pitchOffset: Double = safeShape.pitchOffset() + safeBlockPitch
    private val pitchRatio: Double = Math.pow(2.0, pitchOffset / 12.0)
    private val targetFreq: Double = Dsp.midiToFreq(safeMidi + pitchOffset) * tweak.pitchMult
    private var freq: Double = if (safeShape.glide > 0f && safeGlideFrom != null &&
        !instrument.isDrum
    ) {
        Dsp.midiToFreq(safeGlideFrom + pitchOffset) * tweak.pitchMult
    } else targetFreq
    private val glideCoeff: Double = if (safeShape.glide > 0f) {
        // 0..1 -> roughly 15 ms .. 450 ms glide time.
        val glideSec = 0.015 + safeShape.glide * safeShape.glide * 0.435
        exp(-1.0 / (glideSec * sampleRate))
    } else 0.0

    // ---- Held Tone (Dec 17): constant sustain + pitch bend ----
    private val held: Boolean = liveNote?.heldTone == true
    private var heldBend: Double =
        finD(liveNote?.heldBendSemitones ?: 0.0, -24.0, 24.0, 0.0)
    private var heldShape: HeldBendShape =
        liveNote?.heldBendShape ?: HeldBendShape.GLIDE
    private var heldVolumeScale: Float = 1f
    private val heldBaseVelocity: Float = safeVelocity
    private var heldFadeInSec: Double =
        finD(liveNote?.heldFadeInSec ?: 0.05, 0.0, 8.0, 0.05)
    private var heldFadeOutSec: Double =
        finD(liveNote?.heldFadeOutSec ?: 0.25, 0.0, 8.0, 0.25)
    /** Exposed for the engine: which block this held voice belongs to. */
    val heldNoteRef: NoteEvent? get() = if (held) liveNote else null

    private val phases = DoubleArray(8)
    private val phaseInc = DoubleArray(8)
    /** Oscillator frequency ratios relative to [freq], for glide updates. */
    private val oscRatios = DoubleArray(8)
    // Deterministic seed: same voice sequence renders identically every time
    // (stems match the mix, exports are reproducible).
    private var noiseState: Int = run {
        val n = seedCounter.incrementAndGet()
        val seed = 0x2545F491 xor (safeMidi * 2654435761L).toInt() xor (n * 0x9E3779B9.toInt()) xor
            (instrument.ordinal * 0x85EBCA6B.toInt())
        if (seed == 0) 0x1234567 else seed
    }

    private val filter = Biquad(sampleRate)
    // 3.36 lazy: only recipes/stages that use these build
    // them. Spawning 160 grid voices at a step used to build
    // six biquads per voice whether used or not.
    private val filter2: Biquad? =
        if (recipe == Recipe.CHOIR) Biquad(sampleRate) else null
    private val filter3: Biquad? =
        if (recipe == Recipe.CHOIR) Biquad(sampleRate) else null
    private val hp: Biquad? = if (recipe == Recipe.HAT ||
        recipe == Recipe.NOISE || recipe == Recipe.SNARE ||
        recipe == Recipe.CHOIR
    ) Biquad(sampleRate) else null
    private val toneLp: Biquad? =
        if ((safeShape.tone + safeBlockTone) < 0f) Biquad(sampleRate) else null
    private val toneHp: Biquad? =
        if ((safeShape.tone + safeBlockTone) > 0f) Biquad(sampleRate) else null
    // Crash fix (Dec 17 2026, same as DarkFamiliar 1.21): these
    // five processors were built for EVERY note even when
    // EQ/comp/warmth were off — pure allocation churn on a
    // low-end phone. Build them only when actually used.
    private val warmthLp: OnePole? = if (safeShape.warmth > 0.001f) {
        OnePole(sampleRate).apply { setCutoff(900.0) }
    } else null
    private val eqLowF: Biquad? = if (safeEqLow != 0f) {
        Biquad(sampleRate).apply { setLowShelf(160.0, safeEqLow * 12.0) }
    } else null
    private val eqMidF: Biquad? = if (safeEqMid != 0f) {
        Biquad(sampleRate).apply { setPeaking(1000.0, 0.8, safeEqMid * 12.0) }
    } else null
    private val eqHighF: Biquad? = if (safeEqHigh != 0f) {
        Biquad(sampleRate).apply { setHighShelf(6500.0, safeEqHigh * 12.0) }
    } else null
    private val voiceComp: Compressor? = if (safeComp > 0.001f) {
        Compressor(sampleRate).apply {
            ratio = 1.0 + safeComp * 9.0
            thresholdDb = -10.0 - safeComp * 14.0
            makeupDb = safeComp * 5.0
            attackMs = 3.0; releaseMs = 120.0
        }
    } else null
    /** Oscillator quality tier this block (3.32 crowded shed). */
    private var quality = 0
    /** Samples per render step: 2 at quality 3 (3.36 stride
     *  rendering — the voice computes every second sample and
     *  holds it for two frames, phases/envelope/age advancing
     *  the full stride so pitch and timing stay exact; only
     *  internal waveform resolution sheds in a dense mix). */
    private var stride = 1
    private var stutterHold = 0f
    private var stutterCount = 0
    private val crush = Bitcrush()

    private val effectiveTone: Float = (safeShape.tone + safeBlockTone).coerceIn(-1f, 1f)
    private val effectiveDistortion: Float =
        (if (safeBlockDistortion >= 0f) safeBlockDistortion else safeShape.distortion).coerceIn(0f, 1f)
    private val lengthScale: Double =
        (safeShape.lengthScale * safeBlockLength).coerceIn(0.03, 8.0)
    private val resonanceQ: Double = 0.5 + safeShape.resonance.coerceIn(0f, 1f) * 2.0

    private val panTmp = FloatArray(2)
    private val gainL: Float
    private val gainR: Float
    private val sendDelay: Float
    private val sendReverb: Float
    private val sendChorus: Float

    // Envelope safeShape per instrument (seconds).
    private var attackSec: Double
    private var decaySec: Double
    private var sustainLevel: Float
    private var releaseSec: Double
    private var oneShot: Boolean

    private var envStage = 0
    private var envLevel = 0f
    private var attackInc = 0f
    private var decayCoeff = 1f
    private var releaseCoeff = 1f
    private var samplePos: Double =
        if (safeSampleOffset > 0.0) safeSampleOffset * sampleRate else 0.0
    private var sampleRateRatio: Double =
        Math.pow(2.0, (safeMidi + pitchOffset - safeSampleRoot) / 12.0)
    private val sampleTargetRatio: Double = sampleRateRatio
    private val sampleFilter: Biquad? =
        if (sampleData != null) Biquad(sampleRate) else null
    private var sampleGateGain = 1f
    private var sampleAttackGain = 0f
    private var kickFreq = 155.0 * pitchRatio * tweak.pitchMult
    private var bodyEnv = 1f
    private var clapTail = 1f
    private var modEnv = 1f
    private var prevShaped = 0f
    private var distLpState = 0f

    init {
        Dsp.panGains(finF(pan, -1f, 1f, 0f), panTmp)
        // Damaged-file values can be non-finite; one NaN gain
        // would poison the whole mix and the effect tails.
        val level = finF(volume, 0f, 10f, 0f) * safeVelocity *
            instrumentLevel(instrument)
        gainL = level * panTmp[0] * 1.4142f
        gainR = level * panTmp[1] * 1.4142f
        sendDelay = finF(delaySend, 0f, 1f, 0f)
        sendReverb = finF(reverbSend, 0f, 1f, 0f)
        sendChorus = finF(chorusSend, 0f, 1f, 0f)

        val base = envelopeFor(instrument, recipe, safeMidi, gateSamples, sampleRate)
        attackSec = (base.attack * safeShape.attackScale.coerceIn(0.05f, 8f) *
            tweak.attackMult).coerceIn(0.0005, 4.0)
        decaySec = (base.decay * lengthScale * tweak.decayMult).coerceIn(0.01, 12.0)
        sustainLevel = if (safeShape.sustain >= 0f) safeShape.sustain.coerceIn(0f, 1f) else base.sustain
        releaseSec = (base.release * lengthScale.coerceIn(0.2, 3.0)).coerceIn(0.01, 4.0)
        oneShot = base.oneShot
        if (held) {
            // Constant sound for the whole hold: never a decaying
            // one-shot, sustain stays up until the gate ends.
            oneShot = false
            if (safeShape.sustain < 0f) {
                sustainLevel = maxOf(sustainLevel, 0.88f)
            }
        }

        attackInc = (1.0 / (attackSec * sampleRate)).toFloat()
        decayCoeff = exp(-1.0 / ((if (oneShot) decaySec * 0.38 else decaySec * 0.4) * sampleRate)).toFloat()
        releaseCoeff = exp(-1.0 / (releaseSec * 0.35 * sampleRate)).toFloat()

        if (held && age > 0) {
            envStage = 1
            envLevel = sustainLevel
            sampleAttackGain = 1f
        }
        if (recipe == Recipe.TOM) kickFreq = freq * 1.6
        if (instrument == InstrumentId.IMPACT) kickFreq = 150.0 * pitchRatio
        setupOscillators()
        setupFilters()
        // Tone stage: dark = lowpass sweeping down, bright = high shelf lift.
        if (effectiveTone < 0f) {
            val hz = 14000.0 * Math.pow(250.0 / 14000.0, -effectiveTone.toDouble())
            toneLp?.setLowpass(hz, 0.707)
        } else if (effectiveTone > 0f) {
            toneHp?.setHighpass(3200.0, 0.707)
        }
        sampleFilter?.setLowpass(cutoffHz(400.0, 16000.0), 0.707)
        crush.bits = (14 - effectiveDistortion * 10).toInt().coerceIn(3, 14)
        crush.holdSamples = (1 + effectiveDistortion * 7).toInt().coerceIn(1, 8)
    }

    private fun cutoffHz(lo: Double, hi: Double): Double {
        val c = (safeCutoff + tweak.brightAdd).coerceIn(0f, 1f)
        return lo * Math.pow(hi / lo, c.toDouble())
    }

    private fun setOsc(i: Int, ratio: Double) {
        oscRatios[i] = ratio
        phaseInc[i] = freq * ratio / sampleRate
    }

    private fun setupOscillators() {
        val width = safeShape.detuneWidth.coerceIn(0f, 2.5f).toDouble() * tweak.detuneMult
        when (recipe) {
            Recipe.LEAD -> {
                val cents = doubleArrayOf(-18.0, -12.0, -6.0, 0.0, 6.0, 12.0, 18.0)
                for (i in 0..6) setOsc(i, Math.pow(2.0, cents[i] * width / 1200.0))
                phases[0] = 0.0; phases[1] = 0.13; phases[2] = 0.37; phases[3] = 0.51
                phases[4] = 0.67; phases[5] = 0.83; phases[6] = 0.29
            }
            Recipe.HAT, Recipe.NOISE -> {
                val ratios = doubleArrayOf(1.0, 1.34, 1.47, 1.78, 2.23, 3.21)
                // Metallic cluster anchored near 1052 Hz * pitch, like the original hat.
                for (i in 0..5) {
                    oscRatios[i] = ratios[i]
                    phaseInc[i] = 263.0 * ratios[i] * 4.0 * pitchRatio * tweak.pitchMult / sampleRate
                }
            }
            Recipe.PAD, Recipe.CHOIR, Recipe.DRONE -> {
                val spread = 7.0 * width
                setOsc(0, Math.pow(2.0, -spread / 1200.0))
                setOsc(1, 1.0)
                setOsc(2, Math.pow(2.0, spread / 1200.0))
                setOsc(3, 0.5)
                setOsc(4, Math.pow(2.0, -spread * 2.1 / 1200.0))
                setOsc(5, Math.pow(2.0, spread * 2.1 / 1200.0))
                phases[1] = 0.33; phases[2] = 0.66; phases[4] = 0.21; phases[5] = 0.79
            }
            Recipe.METAL, Recipe.BELL -> {
                setOsc(3, 2.76); setOsc(4, 5.41); setOsc(5, 2.0)
                setOsc(6, 3.76); setOsc(7, 1.0)
            }
            Recipe.KEYS -> {
                setOsc(0, 1.0); setOsc(1, 2.0); setOsc(2, 3.0); setOsc(3, 4.0)
                setOsc(4, 0.5); setOsc(5, 6.0)
            }
            Recipe.GUITAR -> {
                // Root + fifth + octave: a power chord from one note.
                setOsc(0, 1.0); setOsc(1, 1.4983); setOsc(2, 2.0); setOsc(3, 0.5)
                setOsc(4, 2.9966)
            }
            else -> {
                setOsc(0, 1.0)
                setOsc(1, 0.5)   // sub
                setOsc(2, 2.0)
                setOsc(3, Math.pow(2.0, 6.0 * width / 1200.0))
                setOsc(4, Math.pow(2.0, -6.0 * width / 1200.0))
            }
        }
    }

    private fun setupFilters() {
        val q = resonanceQ
        when (recipe) {
            Recipe.HAT, Recipe.NOISE -> hp?.setHighpass(6800.0 * tweak.pitchMult.coerceIn(0.4, 1.6))
            Recipe.SNARE -> { hp?.setHighpass(1400.0); filter.setBandpass(190.0 * pitchRatio, 1.2) }
            Recipe.CLAP -> filter.setBandpass(1150.0 * pitchRatio * tweak.pitchMult, 1.1)
            Recipe.CHOIR -> {
                filter.setBandpass(730.0, 4.0)
                filter2?.setBandpass(1090.0, 6.0)
                filter3?.setBandpass(2440.0, 8.0)
                hp?.setLowpass(cutoffHz(900.0, 9000.0), 0.707)
            }
            Recipe.PAD, Recipe.DRONE -> filter.setLowpass(cutoffHz(400.0, 5200.0), 0.8 * q)
            Recipe.LEAD -> filter.setLowpass(cutoffHz(600.0, 11000.0), 1.1 * q)
            Recipe.BASS, Recipe.PLUCK, Recipe.GUITAR ->
                filter.setLowpass(cutoffHz(180.0, 6500.0), 2.2 * q)
            Recipe.KEYS, Recipe.BELL -> filter.setLowpass(cutoffHz(500.0, 12000.0), 0.707 * q)
            else -> filter.setLowpass(cutoffHz(500.0, 12000.0), 0.707 * q)
        }
    }

    fun noteOff() {
        // Off before sub-block onset: still sound, release
        // ~2 ms after onset (3.36 slide inside one block).
        if (delayLeft > 0 && age == 0L && releasedAt < 0) {
            releaseAfterOnset = delayLeft + 96
            return
        }
        if (releasedAt < 0) releasedAt = age
    }
    val isScheduled: Boolean get() = delayLeft > 0

    /**
     * Same sound + same note retriggered (metal chugs, 16th bass,
     * kick/snare repeats): fade the old voice out in ~30 ms
     * instead of stacking full processors on a low-end phone.
     * Dec 18 2026 resource guard (DarkFamiliar metal crash family).
     */
    fun choke(fadeSec: Double = 0.03) {
        if (finished || heldNoteRef != null) return
        releaseCoeff = exp(-1.0 / (fadeSec * sampleRate)).toFloat()
        if (releasedAt < 0) releasedAt = age
        if (envLevel < 0.05f) envLevel = 0.05f
    }

    private fun driveQ(x: Float, amount: Float): Float =
        if (quality >= 2) Dsp.driveFast(x, amount)
        else Dsp.drive(x, amount)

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
        val v = 2.0 * t - 1.0 - polyBlep(t, phaseInc[i] * stride)
        phases[i] += phaseInc[i] * stride
        if (phases[i] >= 1.0) phases[i] -= phases[i].toInt().toDouble()
        return v.toFloat()
    }

    private fun square(i: Int, pulseWidth: Double = 0.5): Float {
        val t = phases[i]
        var v = if (t < pulseWidth) 1.0 else -1.0
        v += polyBlep(t, phaseInc[i] * stride)
        var t2 = t + (1.0 - pulseWidth)
        if (t2 >= 1.0) t2 -= 1.0
        v -= polyBlep(t2, phaseInc[i] * stride)
        phases[i] += phaseInc[i] * stride
        if (phases[i] >= 1.0) phases[i] -= phases[i].toInt().toDouble()
        return v.toFloat()
    }

    private fun sine(i: Int): Float {
        // Crowded tiers use the sine table (3.36): Math.sin
        // per oscillator per sample was a dense-grid sink.
        // Sparse quality 0/1 keep the exact 3.32 sound.
        val v = if (quality >= 2) SynthVoice.fastSin(phases[i])
            else sin(2.0 * PI * phases[i]).toFloat()
        phases[i] += phaseInc[i] * stride
        if (phases[i] >= 1.0) phases[i] -= phases[i].toInt().toDouble()
        return v
    }

    /** Held fade in/out gain at the current age (1 = full). */
    private fun heldFadeGain(): Float {
        if (!held) return 1f
        var g = 1f
        val fadeIn = (heldFadeInSec.coerceIn(0.0, 8.0) * sampleRate)
        if (fadeIn > 1.0 && age < fadeIn) {
            g = minOf(g, (age / fadeIn).toFloat())
        }
        if (gate != Long.MAX_VALUE) {
            val fadeOut = (heldFadeOutSec.coerceIn(0.0, 8.0) * sampleRate)
            val left = gate - age
            if (fadeOut > 1.0 && left < fadeOut) {
                g = minOf(g, (left.coerceAtLeast(0) / fadeOut).toFloat())
            }
        }
        return g.coerceIn(0f, 1f)
    }

    private fun envelope(): Float {
        if (sampleData != null) {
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
                if (oneShot && envLevel <
                    if (quality >= 3) 0.02f else 0.0008f
                ) finished = true
            }
            else -> {
                envLevel *= releaseCoeff
                if (envLevel <
                    if (quality >= 3) 0.02f else 0.0008f
                ) finished = true
            }
        }
        return envLevel
    }

    private fun sample(env: Float): Float {
        val t = if (recipe == Recipe.KICK || recipe == Recipe.NOISE ||
            recipe == Recipe.CLAP || recipe == Recipe.FX_SWEEP ||
            recipe == Recipe.FX_HIT || recipe == Recipe.LEAD
        ) age.toDouble() / sampleRate else 0.0
        val data = sampleData
        if (data != null) {
            if (samplePos >= data.size - 1) {
                if (held && gate != Long.MAX_VALUE && age < gate) {
                    // Constant sound: loop the sample for the hold.
                    samplePos = safeSampleOffset.coerceAtLeast(0.0) * sampleRate
                    if (samplePos >= data.size - 1) samplePos = 0.0
                } else {
                    finished = true
                    return 0f
                }
            }
            // Glide for samples: playback rate eases to the target rate.
            if (glideCoeff > 0.0 && sampleRateRatio != sampleTargetRatio) {
                sampleRateRatio = sampleTargetRatio +
                    (sampleRateRatio - sampleTargetRatio) * glideCoeff
            }
            val i0 = samplePos.toInt()
            val frac = (samplePos - i0).toFloat()
            val v = data[i0] + (data[i0 + 1] - data[i0]) * frac
            samplePos += sampleRateRatio * stride
            val edge = minOf(samplePos, data.size - samplePos)
            val edgeGain = if (edge < 96.0) (edge / 96.0).toFloat().coerceIn(0f, 1f) else 1f
            val shaped = (sampleFilter?.process(driveQ(v, safeDrive * 0.5f))
                ?: driveQ(v, safeDrive * 0.5f))
            // Shape attack/length on samples: fade in / fade out earlier or later.
            if (sampleAttackGain < 1f) {
                sampleAttackGain = minOf(1f, sampleAttackGain + attackInc * stride)
            }
            var lengthGain = 1f
            if (lengthScale < 1.0) {
                val fadeStart = data.size * lengthScale
                if (samplePos > fadeStart) {
                    lengthGain = (1.0 - (samplePos - fadeStart) /
                        maxOf(1.0, data.size - fadeStart)).toFloat().coerceIn(0f, 1f)
                }
            }
            if (releasedAt >= 0) {
                sampleGateGain = env
            } else if (gate != Long.MAX_VALUE && age >= gate) {
                val gg = if (held) 0.9990f else 0.9993f
                sampleGateGain *= if (stride == 2) gg * gg else gg
                if (sampleGateGain < 0.001f) finished = true
            }
            return shaped * edgeGain * sampleGateGain * sampleAttackGain * lengthGain * 1.15f
        }
        val driveAmt = (safeDrive + tweak.driveAdd).coerceIn(0f, 1f)
        return when (recipe) {
            Recipe.KICK -> {
                phaseInc[0] = kickFreq / sampleRate
                val floor = 44.0 * pitchRatio * tweak.pitchMult
                kickFreq = floor + (kickFreq - floor) *
                    if (stride == 2) tweak.kickDecay * tweak.kickDecay else tweak.kickDecay
                var v = sine(0)
                if (t < 0.006) v += noise() * tweak.noiseMix * (1f - (t / 0.006).toFloat())
                driveQ(v * env, 0.25f + driveAmt * 0.6f)
            }
            Recipe.TOM -> {
                phaseInc[0] = kickFreq / sampleRate
                val floor = freq * 0.72
                kickFreq = floor + (kickFreq - floor) *
                    if (stride == 2) 0.99965 * 0.99965 else 0.99965
                val v = sine(0) + sine(2) * 0.25f
                driveQ(v * env, driveAmt * 0.4f)
            }
            Recipe.SNARE -> {
                phaseInc[0] = 192.0 * pitchRatio * tweak.pitchMult / sampleRate
                val body = filter.process(sine(0)) * 1.6f * bodyEnv
                bodyEnv *= if (stride == 2) 0.999537f * 0.999537f else 0.999537f
                if (held) bodyEnv = maxOf(bodyEnv, 0.55f)
                val snap = (hp?.process(noise()) ?: noise()) * (0.8f * tweak.noiseMix)
                driveQ((body + snap) * env, driveAmt * 0.5f)
            }
            Recipe.HAT -> {
                var v = 0f
                if (quality >= 2) {
                    for (i in 0..2) v += square(i)
                    v *= 2f
                } else for (i in 0..5) v += square(i)
                (hp?.process(v * 0.16f + noise() * tweak.noiseMix * 0.10f) ?: (v * 0.16f)) * env
            }
            Recipe.NOISE -> {
                // Noise sweep / shaker / chain / wind-ish: filtered noise,
                // filter sweeping with the envelope for sweeps.
                val sweep = tweak.sweep
                if (sweep != 0f && age % 64L == 0L) {
                    val progress = (t / maxOf(0.05, decaySec)).coerceIn(0.0, 1.0)
                    val hz = if (sweep > 0) 400.0 * Math.pow(30.0, progress)
                        else 12000.0 * Math.pow(0.04, progress)
                    filter.setBandpass(hz * pitchRatio, 1.4)
                }
                val metallic = if (tweak.metalMix > 0f) {
                    var m = 0f
                    if (quality >= 2) {
                        for (i in 0..2) m += square(i)
                        m *= 2f
                    } else for (i in 0..5) m += square(i)
                    (hp?.process(m * 0.10f) ?: (m * 0.10f)) * tweak.metalMix
                } else 0f
                (filter.process(noise()) * 1.8f * tweak.noiseMix + metallic) * env
            }
            Recipe.CLAP -> {
                val burst = when {
                    t < 0.012 -> 1f
                    t < 0.024 -> 0.25f
                    t < 0.036 -> 0.9f
                    t < 0.048 -> 0.25f
                    t < 0.060 -> 0.8f
                    else -> if (held) 0.8f else { clapTail *= if (stride == 2) 0.999769f * 0.999769f else 0.999769f; clapTail }
                }
                filter.process(noise()) * 2.2f * burst * env
            }
            Recipe.METAL -> {
                val mod = sine(3) * 2.4f * modEnv + sine(4) * 1.1f * modEnv
                modEnv *= if (stride == 2) tweak.modDecay * tweak.modDecay else tweak.modDecay
                if (held) modEnv = maxOf(modEnv, 0.45f)
                val v = sin(2.0 * PI * phases[5] + mod).toFloat()
                phases[5] += phaseInc[5] * stride
                if (phases[5] >= 1.0) phases[5] -= phases[5].toInt().toDouble()
                driveQ(v * env, driveAmt * 0.6f)
            }
            Recipe.BELL -> {
                val mod = sine(3) * 1.8f * modEnv + sine(6) * 0.7f * modEnv
                modEnv *= if (stride == 2) tweak.modDecay * tweak.modDecay else tweak.modDecay
                if (held) modEnv = maxOf(modEnv, 0.45f)
                val v = sin(2.0 * PI * phases[7] + mod).toFloat() +
                    sine(5) * 0.18f * modEnv
                phases[7] += phaseInc[7] * stride
                if (phases[7] >= 1.0) phases[7] -= phases[7].toInt().toDouble()
                filter.process(v) * env
            }
            Recipe.BASS -> {
                val raw = when (tweak.wave) {
                    Wave.SQUARE -> square(0) * 0.7f + sine(1) * tweak.subMix
                    Wave.SINE -> sine(0) * 0.9f + sine(1) * tweak.subMix
                    Wave.FM -> {
                        val mod = sine(2) * (1.5f + 3.5f * env) * modEnv
                        modEnv *= if (stride == 2) 0.99990f * 0.99990f else 0.99990f
                        sin(2.0 * PI * phases[0] + mod).toFloat() * 0.85f +
                            sine(1) * tweak.subMix
                    }
                    Wave.RESE -> (saw(3) + saw(4)) * 0.5f + sine(1) * tweak.subMix
                    else -> saw(0) * 0.75f + sine(1) * tweak.subMix
                }
                val driven = driveQ(raw, 0.2f + driveAmt * 0.75f)
                filter.process(driven) * env
            }
            Recipe.LEAD -> {
                var v = 0f
                when (tweak.wave) {
                    Wave.SQUARE -> v = square(3) * 0.8f
                    Wave.PWM -> {
                        val pw = 0.5 + 0.32 * sin(2.0 * PI * 0.4 * t)
                        v = square(3, pw) * 0.8f
                    }
                    Wave.SYNC -> {
                        // Hard-sync-ish: slave saw reset by master phase.
                        val master = phases[3]
                        phases[3] += phaseInc[3] * stride
                        if (phases[3] >= 1.0) { phases[3] -= 1.0; phases[4] = 0.0 }
                        val slaveInc = phaseInc[4] * 2.99 * stride
                        val st = phases[4]
                        v = (2.0 * st - 1.0 - polyBlep(st, slaveInc)).toFloat() * 0.8f
                        phases[4] += slaveInc
                        if (phases[4] >= 1.0) phases[4] -= 1.0
                        if (master < 0.0) v = v // keep compiler quiet about master
                    }
                    Wave.SINE -> v = sine(3) * 0.9f + sine(2) * 0.12f * env
                    else -> {
                        // Crowded grid: fewer detuned saws,
                        // level matched so the note stays.
                        when (quality) {
                            0 -> { for (i in 0..6) v += saw(i); v *= 0.22f }
                            1 -> {
                                v = saw(0) + saw(2) + saw(3) + saw(5)
                                v *= 0.36f
                            }
                            2 -> { v = saw(1) + saw(3); v *= 0.62f }
                            else -> { v = saw(3); v *= 0.95f }
                        }
                    }
                }
                val driven = driveQ(v, driveAmt * 0.55f)
                filter.process(driven) * env * 1.5f
            }
            Recipe.PAD, Recipe.DRONE -> {
                val v = when (quality) {
                    0 -> (saw(0) + saw(1) + saw(2) +
                        saw(4) * tweak.extraMix +
                        saw(5) * tweak.extraMix) * 0.26f
                    1, 2 -> (saw(0) + saw(1) + saw(2)) * 0.34f
                    else -> saw(1) * 0.62f
                } + sine(3) * 0.25f +
                    if (quality < 3) noise() * tweak.noiseMix * 0.02f
                    else 0f
                filter.process(driveQ(v, driveAmt * 0.35f)) * env
            }
            Recipe.PLUCK -> {
                val v = saw(0) * 0.6f + square(2) * 0.25f
                filter.process(driveQ(v, driveAmt * 0.4f)) * env
            }
            Recipe.CHOIR -> {
                val src = if (quality >= 3) saw(1) * 0.62f
                    else (saw(0) + saw(1) + saw(2)) * 0.34f +
                        noise() * 0.015f
                val v = filter.process(src) * 1.9f +
                    if (quality >= 3) 0f
                    else (filter2?.process(src) ?: 0f) * 1.2f +
                    if (quality < 2) (filter3?.process(src) ?: 0f) * 0.55f else 0f
                (hp?.process(v) ?: v) * env
            }
            Recipe.GUITAR -> {
                // Power chord / chug / clean picked, all synth.
                // Crowded tiers keep root+fifth+octave pitch
                // content with fewer oscillators (3.36).
                val v = when (quality) {
                    0, 1 -> saw(0) * 0.5f + saw(1) * 0.42f +
                        saw(2) * 0.3f + sine(3) * tweak.subMix +
                        saw(4) * 0.16f +
                        noise() * tweak.noiseMix * 0.05f * env
                    2 -> saw(0) * 0.55f + saw(1) * 0.42f +
                        sine(3) * tweak.subMix
                    else -> saw(0) * 0.7f + saw(1) * 0.42f
                }
                filter.process(driveQ(v, 0.15f + driveAmt * 0.8f)) * env
            }
            Recipe.KEYS -> {
                // Harmonic stack with decaying brightness: piano/organ/Rhodes-ish.
                val bright = 0.25f + 0.75f * env
                val v = when (quality) {
                    0, 1 -> sine(0) * 0.8f + sine(1) * 0.35f * bright +
                        sine(2) * tweak.extraMix * bright +
                        sine(3) * 0.10f * bright +
                        sine(4) * tweak.subMix +
                        sine(5) * 0.05f * env +
                        noise() * tweak.noiseMix * 0.03f * env
                    2 -> sine(0) * 0.85f + sine(1) * 0.35f * bright +
                        sine(4) * tweak.subMix
                    else -> sine(0) * 0.9f + sine(4) * tweak.subMix
                }
                filter.process(driveQ(v, driveAmt * 0.3f)) * env
            }
            Recipe.FX_SWEEP -> {
                // Riser/downlifter/reverse cymbal: pitch + noise sweep over decay.
                val progress = (t / maxOf(0.05, decaySec)).coerceIn(0.0, 1.0)
                if (age % 64L == 0L) {
                    val mult = if (tweak.sweep > 0) Math.pow(8.0, progress)
                        else Math.pow(0.125, progress)
                    phaseInc[0] = freq * mult / sampleRate
                    filter.setBandpass(
                        (500.0 * mult * pitchRatio).coerceIn(60.0, 16000.0), 1.2)
                }
                val v = saw(0) * tweak.extraMix + filter.process(noise()) * 1.6f
                v * env
            }
            Recipe.FX_HIT -> {
                // Impact / heartbeat / siren.
                when (instrument) {
                    InstrumentId.HEARTBEAT -> {
                        val beat = t % 0.85
                        val thump = when {
                            beat < 0.16 -> sin(2.0 * PI * 52.0 * pitchRatio * beat).toFloat() *
                                exp(-beat * 22.0).toFloat()
                            beat in 0.22..0.38 -> sin(
                                2.0 * PI * 46.0 * pitchRatio * (beat - 0.22)).toFloat() *
                                exp(-(beat - 0.22) * 26.0).toFloat() * 0.8f
                            else -> 0f
                        }
                        thump * env * 1.4f
                    }
                    InstrumentId.SIREN -> {
                        val wail = 0.75 + 0.45 * sin(2.0 * PI * 0.22 * t)
                        phaseInc[0] = freq * 2.0 * wail / sampleRate
                        filter.process(sine(0) * 0.8f + sine(2) * 0.15f) * env
                    }
                    else -> { // IMPACT
                        phaseInc[0] = kickFreq / sampleRate
                        val floor = 34.0 * pitchRatio
                        kickFreq = floor + (kickFreq - floor) *
                    if (stride == 2) 0.9995 * 0.9995 else 0.9995
                        val v = sine(0) + noise() * tweak.noiseMix * 0.5f * env
                        driveQ(v * env, 0.3f + driveAmt * 0.6f)
                    }
                }
            }
        }
    }

    /**
     * Shape stage: warmth, oversampled distortion, tone. Neutral settings
     * pass the sample through untouched (exact original sound).
     */
    private fun shapeStage(x: Float): Float {
        var s = x
        if (safeShape.warmth > 0.001f && warmthLp != null) {
            val low = warmthLp.process(s)
            s = s * (1f - safeShape.warmth * 0.35f) +
                driveQ(low, safeShape.warmth * 0.6f) * safeShape.warmth * 0.8f
        }
        if (effectiveDistortion > 0.001f) {
            // Crowded: single-rate distortion, same amount.
            s = if (quality == 0) distortOversampled(s)
                else distortSample(s)
        }
        if (effectiveTone < -0.001f) {
            s = toneLp?.process(s) ?: s
        } else if (effectiveTone > 0.001f) {
            s += (toneHp?.process(s) ?: 0f) * effectiveTone * 1.4f
        }
        if (eqLowF != null) s = eqLowF.process(s)
        if (eqMidF != null) s = eqMidF.process(s)
        if (eqHighF != null) s = eqHighF.process(s)
        if (voiceComp != null) s = voiceComp.processMono(s)
        val tSec = if (safeShape.lfoAmount > 0.001f ||
            safeShape.gateAmount > 0.001f
        ) age.toDouble() / sampleRate else 0.0
        if (safeShape.lfoAmount > 0.001f) {
            val rateHz = 0.2 + safeShape.lfoRate * 11.8
            val lfo = 0.5 + 0.5 * if (quality >= 2)
                SynthVoice.fastSin(rateHz * tSec).toDouble()
                else sin(2.0 * PI * rateHz * tSec)
            s *= (1f - safeShape.lfoAmount * 0.75f * lfo.toFloat())
        }
        if (safeShape.gateAmount > 0.001f) {
            // Trance gate: 16th-note chopping at a nominal 140 BPM grid
            // scaled by gate amount (depth), hard edges softened 2 ms.
            val gatePhase = (tSec * 140.0 / 60.0 * 4.0) % 1.0
            val open = if (gatePhase < 0.55) 1f else 1f - safeShape.gateAmount
            s *= open
        }
        if (safeShape.stutterAmount > 0.001f) {
            val holdSamples = (sampleRate * 0.045).toInt()
            if (stutterCount % holdSamples == 0) stutterHold = s
            stutterCount++
            s = s * (1f - safeShape.stutterAmount) + stutterHold * safeShape.stutterAmount
        }
        return s
    }

    private fun distortSample(x: Float): Float {
        val a = effectiveDistortion
        return when (blockDistortionType ?: safeShape.distortionType) {
            DistortionType.GRIT -> driveQ(x, a * 0.85f)
            DistortionType.CRUNCH -> {
                val g = 1f + a * 14f
                tanh((x * g + 0.12f * a).toDouble()).toFloat() * (0.72f + 0.28f * a)
            }
            DistortionType.FUZZ -> {
                val g = 1f + a * 30f
                val y = tanh((x * g).toDouble()).toFloat()
                // Slight gate/sag so fuzz feels torn, not just loud.
                y * (0.65f + 0.35f * abs(x).coerceIn(0f, 1f))
            }
            DistortionType.BITCRUSH -> crush.process(driveQ(x, a * 0.4f))
            DistortionType.WAVEFOLD -> {
                // Fold the waveform back on itself: metallic, clangy harmonics.
                val g = 1f + a * 5f
                var y = x * g
                // Triangle fold into [-1, 1].
                y = 1f - abs(((y + 1f) % 4f + 4f) % 4f - 2f)
                y * (0.75f + 0.25f * a)
            }
            DistortionType.TUBE -> {
                // Warm asymmetric soft saturation with a low-end lift feel.
                val g = 1f + a * 4f
                val y = tanh((x * g + 0.18f * a * x * abs(x)).toDouble()).toFloat()
                y * (0.8f + 0.2f * a) + 0.12f * a * x
            }
            DistortionType.HARSH_CLIP -> {
                // Hard digital clipping, deliberately nasty.
                val g = 1f + a * 18f
                (x * g).coerceIn(-1f, 1f) * (0.7f + 0.3f * a)
            }
        }
    }

    /** 2x oversampled distortion: interpolate, distort, lowpass, decimate. */
    private fun distortOversampled(x: Float): Float {
        if ((blockDistortionType ?: safeShape.distortionType) == DistortionType.BITCRUSH) {
            prevShaped = x
            return distortSample(x)
        }
        val mid = (prevShaped + x) * 0.5f
        val y1 = distortSample(mid)
        val y2 = distortSample(x)
        // One-pole anti-alias filter at the oversampled rate.
        distLpState += 0.42f * (y1 - distLpState)
        distLpState += 0.42f * (y2 - distLpState)
        prevShaped = x
        return distLpState
    }

    /**
     * Render [count] samples starting at [offsetSamples] in the interleaved buffers.
     * [duckEnv] (optional, per-sample 0..1 kick envelope) ducks bass-category
     * voices by this channel's sidechain amount.
     */
    fun render(
        mix: FloatArray, delayBus: FloatArray, reverbBus: FloatArray, chorusBus: FloatArray,
        offsetSamples: Int, countIn: Int, duckEnv: FloatArray?,
        qualityIn: Int = 0
    ) {
        quality = qualityIn.coerceIn(0, 3)
        if (finished) return
        // Sub-block onset: skip silently until due (O(1)).
        var startOffset = offsetSamples
        var startCount = countIn
        if (delayLeft > 0) {
            if (delayLeft >= countIn) {
                delayLeft -= countIn
                if (releaseAfterOnset > 0) releaseAfterOnset -= countIn
                return
            }
            startOffset += delayLeft
            startCount -= delayLeft
            if (releaseAfterOnset > 0) releaseAfterOnset -= delayLeft
            delayLeft = 0
        }
        var count = boundedFrames(mix, startOffset, delayBus, startOffset, startCount)
        count = minOf(count, boundedFrames(mix, startOffset, reverbBus, startOffset, startCount))
        count = minOf(count, boundedFrames(mix, startOffset, chorusBus, startOffset, startCount))
        if (count <= 0) return
        if (held && liveNote != null) {
            // Live tweaks heard right away, mid-hold, no restart.
            heldBend = finD(liveNote.heldBendSemitones, -24.0, 24.0, 0.0)
            heldShape = liveNote.heldBendShape
            heldFadeInSec = finD(liveNote.heldFadeInSec, 0.0, 8.0, 0.05)
            heldFadeOutSec = finD(liveNote.heldFadeOutSec, 0.0, 8.0, 0.25)
            heldVolumeScale = if (heldBaseVelocity > 0.001f) {
                finF(liveNote.velocity / heldBaseVelocity, 0f, 3f, 1f)
            } else 1f
        }
        val ducked = instrument.category == InstrumentCategory.BASS && duckEnv != null &&
            safeShape.sidechain > 0.001f
        val filterEnv = recipe == Recipe.BASS || recipe == Recipe.PLUCK ||
            recipe == Recipe.GUITAR
        // Quality 3 stride: compute every second sample, hold
        // it for two frames (see stride field). Envelope still
        // advances per sample so attack/decay/release timing
        // is unchanged.
        stride = if (quality >= 3) 2 else 1
        var i = 0
        while (i < count) {
            val framesHere = minOf(stride, count - i)
            if (releaseAfterOnset > 0) {
                releaseAfterOnset -= framesHere
                if (releaseAfterOnset <= 0) noteOff()
            }
            var env = envelope()
            if (framesHere == 2) env = envelope()
            if (filterEnv && i % 64 == 0) {
                filter.setLowpass(cutoffHz(180.0, 6500.0) * (0.30 + 0.70 * env), 2.2 * resonanceQ)
            }
            // Held Tone bend: pitch moves over the hold while the
            // sound itself stays constant (updated every 32 samples).
            if (held && gate != Long.MAX_VALUE && i % 32 == 0) {
                val progress = (age.toDouble() / gate.toDouble())
                    .coerceIn(0.0, 1.0)
                val semis = HeldTone.bendSemitonesAt(
                    heldShape, heldBend, progress
                )
                val ratio = Math.pow(2.0, semis / 12.0)
                freq = targetFreq * ratio
                for (o in 0..7) {
                    if (oscRatios[o] != 0.0) {
                        phaseInc[o] = freq * oscRatios[o] / sampleRate
                    }
                }
                if (sampleData != null) {
                    sampleRateRatio = sampleTargetRatio * ratio
                }
            }
            // Glide: ease oscillator frequency toward the target.
            if (!held && glideCoeff > 0.0 && freq != targetFreq && sampleData == null) {
                val gc = if (stride == 2) glideCoeff * glideCoeff else glideCoeff
                freq = targetFreq + (freq - targetFreq) * gc
                if (abs(freq - targetFreq) < 0.01) freq = targetFreq
                for (o in 0..7) {
                    if (oscRatios[o] != 0.0) phaseInc[o] = freq * oscRatios[o] / sampleRate
                }
            }
            if (finished) return
            var s = shapeStage(sample(env)) * heldFadeGain() * heldVolumeScale
            if (ducked && startOffset + i < duckEnv!!.size) {
                s *= 1f - safeShape.sidechain.coerceIn(0f, 1f) *
                    cleanSample(duckEnv[startOffset + i])
            }
            if (!s.isFinite()) s = 0f
            val l = s * gainL
            val r = s * gainR
            val dl = l * sendDelay; val dr = r * sendDelay
            val rl = l * sendReverb; val rr = r * sendReverb
            val cl = l * sendChorus; val cr = r * sendChorus
            for (j in 0 until framesHere) {
                val idx = (startOffset + i + j) * 2
                mix[idx] += l
                mix[idx + 1] += r
                if (sendDelay > 0f) {
                    delayBus[idx] += dl
                    delayBus[idx + 1] += dr
                }
                if (sendReverb > 0f) {
                    reverbBus[idx] += rl
                    reverbBus[idx + 1] += rr
                }
                if (sendChorus > 0f) {
                    chorusBus[idx] += cl
                    chorusBus[idx + 1] += cr
                }
            }
            age += framesHere
            i += framesHere
        }
        if (!oneShot && releasedAt < 0 && gate == Long.MAX_VALUE && sustainLevel < 0.06f &&
            age > sampleRate * 2L
        ) finished = true
    }

    private enum class Wave { SAW, SQUARE, SINE, PWM, SYNC, FM, RESE }

    private class Tweak(
        val pitchMult: Double = 1.0,
        val decayMult: Double = 1.0,
        val attackMult: Double = 1.0,
        val brightAdd: Float = 0f,
        val driveAdd: Float = 0f,
        val noiseMix: Float = 0.35f,
        val subMix: Float = 0.85f,
        val extraMix: Float = 0.3f,
        val metalMix: Float = 0f,
        val sweep: Float = 0f,
        val detuneMult: Double = 1.0,
        val kickDecay: Double = 0.999256,
        val modDecay: Float = 0.999769f,
        val wave: Wave = Wave.SAW
    )

    private class EnvSpec(
        val attack: Double, val decay: Double, val sustain: Float,
        val release: Double, val oneShot: Boolean
    )

    companion object {
        private val seedCounter = java.util.concurrent.atomic.AtomicInteger(0)

        /** Reset deterministic noise seeding (offline renders call this). */
        fun resetSeeds() { seedCounter.set(0) }

        private fun recipeFor(inst: InstrumentId): Recipe = when (inst) {
            InstrumentId.KICK, InstrumentId.EBM_KICK, InstrumentId.GABBER_KICK,
            InstrumentId.INDUSTRIAL_KICK, InstrumentId.HK_KICK -> Recipe.KICK
            InstrumentId.SNARE, InstrumentId.STEEL_SNARE, InstrumentId.HK_SNARE -> Recipe.SNARE
            InstrumentId.HAT, InstrumentId.OPEN_HAT, InstrumentId.TICK_HAT,
            InstrumentId.RIDE, InstrumentId.CRASH, InstrumentId.HK_HAT,
            InstrumentId.HK_CRASH, InstrumentId.HK_RIDE -> Recipe.HAT
            InstrumentId.CLAP, InstrumentId.SNAP_CLAP, InstrumentId.HK_CLAP -> Recipe.CLAP
            InstrumentId.INDUSTRIAL, InstrumentId.ANVIL, InstrumentId.HK_METAL_PERC,
            InstrumentId.HK_ANVIL_HIT, InstrumentId.HK_RING_CLANG -> Recipe.METAL
            InstrumentId.LOW_TOM, InstrumentId.HIGH_TOM, InstrumentId.HK_TOM -> Recipe.TOM
            InstrumentId.CHAIN, InstrumentId.NOISE_SWEEP, InstrumentId.RIM,
            InstrumentId.SHAKER, InstrumentId.WIND, InstrumentId.HK_CHAIN_HIT,
            InstrumentId.HK_NOISE_STAB -> Recipe.NOISE
            InstrumentId.BASS, InstrumentId.EBM_BASS, InstrumentId.ACID_BASS,
            InstrumentId.REESE_BASS, InstrumentId.SUB_BASS,
            InstrumentId.DIST_SAW_BASS, InstrumentId.FM_GROWL,
            InstrumentId.PLUCK_BASS, InstrumentId.HK_ROLLING_BASS,
            InstrumentId.HK_STOMP_BASS, InstrumentId.HK_ACID_BASS,
            InstrumentId.HK_MONSTER_BASS, InstrumentId.HK_TERROR_BASS,
            InstrumentId.HK_SUB_DROP -> Recipe.BASS
            InstrumentId.LEAD, InstrumentId.TRANCE_LEAD, InstrumentId.HARSH_LEAD,
            InstrumentId.SQUARE_LEAD, InstrumentId.PWM_LEAD,
            InstrumentId.SYNC_LEAD, InstrumentId.WHISTLE,
            InstrumentId.HK_AGGRO_LEAD, InstrumentId.HK_FUTUREPOP_LEAD,
            InstrumentId.HK_DARK_ARP, InstrumentId.HK_GATED_SYNTH,
            InstrumentId.HK_DARK_SUPERSAW, InstrumentId.HK_FM_TERROR,
            InstrumentId.HK_BITCRUSH_LEAD -> Recipe.LEAD
            InstrumentId.PAD, InstrumentId.STRINGS, InstrumentId.HORROR_CLUSTER,
            InstrumentId.GLASS_PAD, InstrumentId.HK_HORROR_PAD -> Recipe.PAD
            InstrumentId.CHOIR, InstrumentId.CATHEDRAL_CHOIR, InstrumentId.HK_DIST_CHOIR -> Recipe.CHOIR
            InstrumentId.PLUCK, InstrumentId.HARP -> Recipe.PLUCK
            InstrumentId.BELL, InstrumentId.MUSIC_BOX, InstrumentId.KALIMBA -> Recipe.BELL
            InstrumentId.POWER_CHORD, InstrumentId.PALM_MUTE,
            InstrumentId.CLEAN_PICKED -> Recipe.GUITAR
            InstrumentId.RISER, InstrumentId.DOWNLIFTER,
            InstrumentId.REVERSE_CYMBAL -> Recipe.FX_SWEEP
            InstrumentId.IMPACT, InstrumentId.HEARTBEAT,
            InstrumentId.SIREN, InstrumentId.HK_SIREN_SYNTH -> Recipe.FX_HIT
            InstrumentId.DRONE -> Recipe.DRONE
            InstrumentId.DARK_PIANO, InstrumentId.HARPSICHORD,
            InstrumentId.CHURCH_ORGAN, InstrumentId.DRAWBAR_ORGAN,
            InstrumentId.RHODES, InstrumentId.FUNERAL_ORGAN,
            InstrumentId.MOONLIT_PIANO -> Recipe.KEYS
            InstrumentId.CATHEDRAL_SCREAM_LEAD, InstrumentId.CLUB_STAB,
            InstrumentId.TWINKLE_LEAD -> Recipe.LEAD
            InstrumentId.FACTORY_BASS, InstrumentId.SUB_PULSE -> Recipe.BASS
            InstrumentId.STEAM_HISS, InstrumentId.STEAM_HAT,
            InstrumentId.SHEET_METAL -> Recipe.NOISE
            InstrumentId.COMB_CLANG -> Recipe.METAL
            InstrumentId.RUST_DRONE -> Recipe.DRONE
            InstrumentId.TERROR_CHOIR -> Recipe.CHOIR
            InstrumentId.WIDOW_STRINGS -> Recipe.PAD
            InstrumentId.CRYPT_BELL -> Recipe.BELL
            InstrumentId.FACTORY_KICK -> Recipe.KICK
            InstrumentId.FACTORY_SNARE -> Recipe.SNARE
            InstrumentId.BREAKDOWN_CHUG -> Recipe.GUITAR
        }

        private fun tweakFor(inst: InstrumentId): Tweak = when (inst) {
            InstrumentId.EBM_KICK -> Tweak(pitchMult = 1.12, decayMult = 0.8, noiseMix = 0.22f, kickDecay = 0.99905)
            InstrumentId.GABBER_KICK -> Tweak(pitchMult = 1.35, decayMult = 1.25, driveAdd = 0.45f, noiseMix = 0.18f, kickDecay = 0.99945)
            InstrumentId.INDUSTRIAL_KICK -> Tweak(pitchMult = 0.85, decayMult = 1.1, driveAdd = 0.3f, noiseMix = 0.55f)
            InstrumentId.STEEL_SNARE -> Tweak(pitchMult = 1.3, decayMult = 0.75, noiseMix = 1.15f, brightAdd = 0.15f)
            InstrumentId.SNAP_CLAP -> Tweak(pitchMult = 1.45, decayMult = 0.55)
            InstrumentId.OPEN_HAT -> Tweak(decayMult = 6.0, noiseMix = 0.3f)
            InstrumentId.TICK_HAT -> Tweak(pitchMult = 1.5, decayMult = 0.55, noiseMix = 0.15f)
            InstrumentId.RIDE -> Tweak(pitchMult = 0.62, decayMult = 7.0, noiseMix = 0.55f)
            InstrumentId.CRASH -> Tweak(pitchMult = 0.8, decayMult = 10.0, noiseMix = 0.95f)
            InstrumentId.LOW_TOM -> Tweak(pitchMult = 0.55)
            InstrumentId.HIGH_TOM -> Tweak(pitchMult = 1.15, decayMult = 0.8)
            InstrumentId.ANVIL -> Tweak(pitchMult = 2.6, decayMult = 0.7, modDecay = 0.99990f)
            InstrumentId.CHAIN -> Tweak(pitchMult = 1.8, decayMult = 1.4, noiseMix = 1.2f, metalMix = 0.8f)
            InstrumentId.NOISE_SWEEP -> Tweak(decayMult = 6.0, noiseMix = 1.1f, sweep = 1f)
            InstrumentId.RIM -> Tweak(pitchMult = 2.2, decayMult = 0.35, noiseMix = 0.9f)
            InstrumentId.SHAKER -> Tweak(pitchMult = 1.6, decayMult = 0.8, noiseMix = 1.0f)
            InstrumentId.EBM_BASS -> Tweak(wave = Wave.SQUARE, subMix = 0.5f, brightAdd = -0.1f)
            InstrumentId.ACID_BASS -> Tweak(wave = Wave.SQUARE, subMix = 0.35f, brightAdd = 0.25f)
            InstrumentId.REESE_BASS -> Tweak(wave = Wave.RESE, subMix = 0.7f, detuneMult = 2.4)
            InstrumentId.SUB_BASS -> Tweak(wave = Wave.SINE, subMix = 0.4f, brightAdd = -0.35f)
            InstrumentId.DIST_SAW_BASS -> Tweak(driveAdd = 0.4f, subMix = 0.55f)
            InstrumentId.FM_GROWL -> Tweak(wave = Wave.FM, subMix = 0.6f)
            InstrumentId.PLUCK_BASS -> Tweak(decayMult = 0.45, subMix = 0.6f)
            InstrumentId.TRANCE_LEAD -> Tweak(detuneMult = 1.5, brightAdd = 0.12f)
            InstrumentId.HARSH_LEAD -> Tweak(driveAdd = 0.45f, detuneMult = 0.6)
            InstrumentId.SQUARE_LEAD -> Tweak(wave = Wave.SQUARE)
            InstrumentId.PWM_LEAD -> Tweak(wave = Wave.PWM)
            InstrumentId.SYNC_LEAD -> Tweak(wave = Wave.SYNC)
            InstrumentId.WHISTLE -> Tweak(wave = Wave.SINE, brightAdd = 0.2f)
            InstrumentId.CATHEDRAL_CHOIR -> Tweak(decayMult = 1.5, attackMult = 1.5)
            InstrumentId.STRINGS -> Tweak(detuneMult = 1.7, brightAdd = -0.08f, extraMix = 0.5f)
            InstrumentId.HORROR_CLUSTER -> Tweak(detuneMult = 3.2, driveAdd = 0.25f, extraMix = 0.65f, noiseMix = 0.5f)
            InstrumentId.GLASS_PAD -> Tweak(detuneMult = 0.5, brightAdd = 0.3f, extraMix = 0.15f)
            InstrumentId.BELL -> Tweak(modDecay = 0.99993f)
            InstrumentId.MUSIC_BOX -> Tweak(pitchMult = 2.0, modDecay = 0.99988f)
            InstrumentId.KALIMBA -> Tweak(pitchMult = 0.75, modDecay = 0.99982f)
            InstrumentId.HARP -> Tweak(brightAdd = 0.18f, decayMult = 1.3)
            InstrumentId.POWER_CHORD -> Tweak(driveAdd = 0.35f, subMix = 0.5f, noiseMix = 0.4f)
            InstrumentId.PALM_MUTE -> Tweak(driveAdd = 0.3f, decayMult = 0.4, subMix = 0.65f, noiseMix = 0.7f)
            InstrumentId.CLEAN_PICKED -> Tweak(driveAdd = -0.15f, decayMult = 1.1, subMix = 0.35f, noiseMix = 0.25f, brightAdd = 0.15f)
            InstrumentId.RISER -> Tweak(sweep = 1f, extraMix = 0.35f)
            InstrumentId.DOWNLIFTER -> Tweak(sweep = -1f, extraMix = 0.3f)
            InstrumentId.REVERSE_CYMBAL -> Tweak(sweep = 1f, extraMix = 0.05f, attackMult = 40.0)
            InstrumentId.DRONE -> Tweak(pitchMult = 0.5, detuneMult = 1.3, noiseMix = 0.6f, extraMix = 0.45f)
            InstrumentId.WIND -> Tweak(decayMult = 8.0, noiseMix = 0.8f, sweep = -1f)
            InstrumentId.HEARTBEAT -> Tweak()
            InstrumentId.SIREN -> Tweak()
            InstrumentId.IMPACT -> Tweak(noiseMix = 0.8f, driveAdd = 0.2f)
            InstrumentId.DARK_PIANO -> Tweak(extraMix = 0.22f, subMix = 0.3f, noiseMix = 0.5f, brightAdd = -0.12f)
            InstrumentId.HARPSICHORD -> Tweak(extraMix = 0.4f, subMix = 0.1f, noiseMix = 0.8f, brightAdd = 0.22f, decayMult = 0.8)
            InstrumentId.CHURCH_ORGAN -> Tweak(extraMix = 0.35f, subMix = 0.55f, noiseMix = 0.1f)
            InstrumentId.DRAWBAR_ORGAN -> Tweak(extraMix = 0.18f, subMix = 0.7f, noiseMix = 0.25f)
            InstrumentId.RHODES -> Tweak(extraMix = 0.28f, subMix = 0.4f, noiseMix = 0.35f, brightAdd = -0.05f)
            InstrumentId.HK_ROLLING_BASS -> Tweak(wave = Wave.SQUARE, subMix = 0.55f, driveAdd = 0.25f)
            InstrumentId.HK_STOMP_BASS -> Tweak(subMix = 0.7f, driveAdd = 0.35f, decayMult = 0.8)
            InstrumentId.HK_ACID_BASS -> Tweak(wave = Wave.SQUARE, subMix = 0.3f, brightAdd = 0.3f)
            InstrumentId.HK_MONSTER_BASS -> Tweak(wave = Wave.RESE, subMix = 0.8f, driveAdd = 0.45f, detuneMult = 1.8)
            InstrumentId.HK_TERROR_BASS -> Tweak(wave = Wave.FM, subMix = 0.65f, driveAdd = 0.4f)
            InstrumentId.HK_SUB_DROP -> Tweak(wave = Wave.SINE, subMix = 0.5f, brightAdd = -0.4f, decayMult = 2.4)
            InstrumentId.HK_AGGRO_LEAD -> Tweak(driveAdd = 0.5f, detuneMult = 0.55)
            InstrumentId.HK_FUTUREPOP_LEAD -> Tweak(detuneMult = 1.35, brightAdd = 0.18f)
            InstrumentId.HK_DARK_ARP -> Tweak(wave = Wave.SQUARE, decayMult = 0.5, brightAdd = -0.05f)
            InstrumentId.HK_GATED_SYNTH -> Tweak(wave = Wave.PWM, decayMult = 0.35, driveAdd = 0.2f)
            InstrumentId.HK_DARK_SUPERSAW -> Tweak(detuneMult = 1.9, brightAdd = -0.12f)
            InstrumentId.HK_FM_TERROR -> Tweak(wave = Wave.FM, driveAdd = 0.3f, brightAdd = 0.1f)
            InstrumentId.HK_BITCRUSH_LEAD -> Tweak(wave = Wave.SQUARE, brightAdd = 0.15f)
            InstrumentId.HK_RING_CLANG -> Tweak(pitchMult = 1.9, modDecay = 0.99985f, metalMix = 1.1f)
            InstrumentId.HK_NOISE_STAB -> Tweak(decayMult = 0.5, noiseMix = 1.25f, driveAdd = 0.3f)
            InstrumentId.HK_DIST_CHOIR -> Tweak(driveAdd = 0.35f, detuneMult = 1.4, decayMult = 1.3)
            InstrumentId.HK_HORROR_PAD -> Tweak(detuneMult = 2.8, driveAdd = 0.3f, extraMix = 0.7f, noiseMix = 0.55f)
            InstrumentId.HK_SIREN_SYNTH -> Tweak(pitchMult = 1.4)
            InstrumentId.HK_KICK -> Tweak(pitchMult = 0.92, decayMult = 1.15, driveAdd = 0.4f, noiseMix = 0.45f)
            InstrumentId.HK_SNARE -> Tweak(pitchMult = 0.9, decayMult = 1.1, noiseMix = 1.05f, driveAdd = 0.25f)
            InstrumentId.HK_HAT -> Tweak(pitchMult = 1.25, decayMult = 0.7, noiseMix = 0.5f)
            InstrumentId.HK_CLAP -> Tweak(pitchMult = 0.85, decayMult = 1.25)
            InstrumentId.HK_METAL_PERC -> Tweak(pitchMult = 1.7, decayMult = 0.9, metalMix = 1.0f, noiseMix = 0.7f)
            InstrumentId.HK_CHAIN_HIT -> Tweak(pitchMult = 1.5, decayMult = 1.2, noiseMix = 1.3f, metalMix = 0.9f)
            InstrumentId.HK_ANVIL_HIT -> Tweak(pitchMult = 2.2, decayMult = 0.85, modDecay = 0.99992f)
            InstrumentId.HK_TOM -> Tweak(pitchMult = 0.7, driveAdd = 0.25f)
            InstrumentId.HK_CRASH -> Tweak(pitchMult = 0.7, decayMult = 9.0, noiseMix = 1.05f)
            InstrumentId.HK_RIDE -> Tweak(pitchMult = 0.55, decayMult = 6.0, noiseMix = 0.65f)
            InstrumentId.CATHEDRAL_SCREAM_LEAD -> Tweak(driveAdd = 0.35f, detuneMult = 1.25, brightAdd = 0.1f, decayMult = 1.4)
            InstrumentId.FACTORY_BASS -> Tweak(wave = Wave.SQUARE, subMix = 0.65f, driveAdd = 0.4f, noiseMix = 0.35f)
            InstrumentId.STEAM_HISS -> Tweak(decayMult = 5.0, noiseMix = 1.3f, sweep = -1f, brightAdd = 0.25f)
            InstrumentId.COMB_CLANG -> Tweak(pitchMult = 1.35, modDecay = 0.99994f, metalMix = 1.25f, decayMult = 1.5)
            InstrumentId.RUST_DRONE -> Tweak(pitchMult = 0.42, detuneMult = 1.6, noiseMix = 0.75f, extraMix = 0.55f, driveAdd = 0.2f)
            InstrumentId.TERROR_CHOIR -> Tweak(driveAdd = 0.3f, detuneMult = 2.0, decayMult = 1.6, noiseMix = 0.3f)
            InstrumentId.CLUB_STAB -> Tweak(wave = Wave.SQUARE, decayMult = 0.32, driveAdd = 0.3f, brightAdd = 0.15f)
            InstrumentId.SUB_PULSE -> Tweak(wave = Wave.SINE, subMix = 0.75f, brightAdd = -0.45f, decayMult = 0.7)
            InstrumentId.FUNERAL_ORGAN -> Tweak(extraMix = 0.45f, subMix = 0.65f, noiseMix = 0.05f, brightAdd = -0.2f)
            InstrumentId.WIDOW_STRINGS -> Tweak(detuneMult = 1.9, brightAdd = -0.18f, extraMix = 0.6f, attackMult = 1.8)
            InstrumentId.CRYPT_BELL -> Tweak(pitchMult = 0.62, modDecay = 0.99996f, decayMult = 1.8)
            InstrumentId.MOONLIT_PIANO -> Tweak(extraMix = 0.18f, subMix = 0.25f, noiseMix = 0.35f, brightAdd = 0.05f, decayMult = 1.5)
            InstrumentId.FACTORY_KICK -> Tweak(pitchMult = 0.8, decayMult = 1.2, driveAdd = 0.5f, noiseMix = 0.65f)
            InstrumentId.FACTORY_SNARE -> Tweak(pitchMult = 0.82, decayMult = 1.15, noiseMix = 1.2f, driveAdd = 0.4f, metalMix = 0.5f)
            InstrumentId.SHEET_METAL -> Tweak(pitchMult = 1.1, decayMult = 2.2, noiseMix = 1.15f, metalMix = 1.0f)
            InstrumentId.STEAM_HAT -> Tweak(pitchMult = 1.35, decayMult = 1.6, noiseMix = 0.85f, brightAdd = 0.2f)
            InstrumentId.BREAKDOWN_CHUG -> Tweak(driveAdd = 0.5f, decayMult = 0.3, subMix = 0.75f, noiseMix = 0.8f, pitchMult = 0.75)
            InstrumentId.TWINKLE_LEAD -> Tweak(wave = Wave.SINE, brightAdd = 0.3f, decayMult = 0.8, detuneMult = 0.4)
            else -> Tweak()
        }

        private fun envelopeFor(
            inst: InstrumentId, recipe: Recipe, midi: Int,
            gateSamples: Long, sampleRate: Int
        ): EnvSpec = when (inst) {
            InstrumentId.KICK -> EnvSpec(0.001, 0.30, 0f, 0.03, true)
            InstrumentId.SNARE -> EnvSpec(0.001, 0.20, 0f, 0.03, true)
            InstrumentId.HAT -> EnvSpec(
                0.001, if (midi == 46 || gateSamples > sampleRate / 4) 0.35 else 0.055,
                0f, 0.02, true)
            InstrumentId.CLAP -> EnvSpec(0.001, 0.28, 0f, 0.03, true)
            InstrumentId.INDUSTRIAL -> EnvSpec(0.001, 0.55, 0f, 0.05, true)
            InstrumentId.BASS -> EnvSpec(0.003, 0.18, 0.75f, 0.06, false)
            InstrumentId.LEAD -> EnvSpec(0.005, 0.25, 0.8f, 0.12, false)
            InstrumentId.PAD -> EnvSpec(0.45, 0.8, 0.85f, 0.6, false)
            InstrumentId.PLUCK -> EnvSpec(0.002, 0.45, 0.05f, 0.08, false)
            InstrumentId.CHOIR -> EnvSpec(0.35, 0.7, 0.85f, 0.55, false)
            else -> when (recipe) {
                Recipe.KICK -> EnvSpec(0.001, 0.30, 0f, 0.03, true)
                Recipe.SNARE -> EnvSpec(0.001, 0.20, 0f, 0.03, true)
                Recipe.HAT -> EnvSpec(0.001, 0.09, 0f, 0.03, true)
                Recipe.CLAP -> EnvSpec(0.001, 0.28, 0f, 0.03, true)
                Recipe.METAL -> EnvSpec(0.001, 0.55, 0f, 0.05, true)
                Recipe.TOM -> EnvSpec(0.001, 0.42, 0f, 0.04, true)
                Recipe.NOISE -> EnvSpec(0.004, 0.30, 0f, 0.05, true)
                Recipe.BASS -> EnvSpec(0.003, 0.18, 0.75f, 0.06, false)
                Recipe.LEAD -> EnvSpec(0.005, 0.25, 0.8f, 0.12, false)
                Recipe.PAD, Recipe.DRONE -> EnvSpec(0.5, 0.9, 0.85f, 0.7, false)
                Recipe.PLUCK -> EnvSpec(0.002, 0.45, 0.05f, 0.08, false)
                Recipe.CHOIR -> EnvSpec(0.4, 0.8, 0.85f, 0.65, false)
                Recipe.BELL -> EnvSpec(0.001, 1.4, 0.02f, 0.25, false)
                Recipe.GUITAR -> EnvSpec(0.002, 0.7, 0.35f, 0.09, false)
                Recipe.FX_SWEEP -> EnvSpec(0.01, 2.2, 0f, 0.2, true)
                Recipe.FX_HIT -> when (inst) {
                    InstrumentId.HEARTBEAT -> EnvSpec(0.005, 3.4, 0f, 0.1, true)
                    InstrumentId.SIREN -> EnvSpec(0.08, 1.2, 0.85f, 0.3, false)
                    else -> EnvSpec(0.001, 1.1, 0f, 0.1, true)
                }
                Recipe.KEYS -> when (inst) {
                    InstrumentId.CHURCH_ORGAN, InstrumentId.DRAWBAR_ORGAN ->
                        EnvSpec(0.03, 0.4, 0.9f, 0.25, false)
                    else -> EnvSpec(0.002, 1.6, 0.04f, 0.3, false)
                }
            }
        }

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
            else -> when (inst.category) {
                InstrumentCategory.DRUMS -> 0.68f
                InstrumentCategory.BASS -> 0.60f
                InstrumentCategory.LEADS -> 0.68f
                InstrumentCategory.PADS -> 0.72f
                InstrumentCategory.PLUCKS -> 0.72f
                InstrumentCategory.GUITAR -> 0.66f
                InstrumentCategory.FX -> 0.7f
                InstrumentCategory.KEYS -> 0.72f
                InstrumentCategory.HELLEKTRO -> 0.68f
            }
        }

        /** Convenience factory from a channel's current settings. */
        fun fromChannel(
            channel: Channel, midi: Int, velocity: Float, gateSamples: Long,
            sampleRate: Int = SAMPLE_RATE,
            sampleData: FloatArray? = null,
            sampleOffsetSec: Double = -1.0,
            note: NoteEvent? = null,
            glideFromMidi: Double? = null,
            sampleRootOverride: Int? = null,
            initialAgeSamples: Long = 0,
            startDelaySamples: Int = 0
        ): Voice = Voice(
            channel.instrument, midi, velocity, gateSamples,
            channel.drive, channel.cutoff, channel.volume,
            (channel.pan + (note?.blockPan ?: 0f)).coerceIn(-1f, 1f),
            channel.delaySend, channel.reverbSend, channel.chorusSend, sampleRate,
            sampleData, sampleRootOverride ?: channel.sampleRootMidi, sampleOffsetSec,
            shape = channel.shape,
            blockPitch = note?.blockPitch ?: 0.0,
            blockTone = note?.blockTone ?: 0f,
            blockDistortion = note?.blockDistortion ?: -1f,
            blockDistortionType = note?.blockDistortionType,
            eqLow = channel.eqLow, eqMid = channel.eqMid, eqHigh = channel.eqHigh,
            compAmount = channel.compAmount,
            blockLength = note?.blockLength ?: 1.0,
            glideFromMidi = glideFromMidi,
            liveNote = note,
            initialAgeSamples = initialAgeSamples,
            startDelaySamples = startDelaySamples
        )
    }
}
