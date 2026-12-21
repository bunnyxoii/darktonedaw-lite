package com.bunny.darktonedawlite.engine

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
    /** Held Tone: live note + channel, read every few ms so panel
     *  sliders are heard while the tone sounds. Null = normal. */
    private val heldNote: NoteEvent? = null,
    private val heldChannel: Channel? = null,
    private val heldSamplesPerStep: Double = 0.0,
    /** Start part-way through a held tone (loop region / seek into
     *  the middle): bend + envelope begin at this age, no attack. */
    private val startAgeSamples: Long = 0
) {
    /** True while this voice is a sounding Held Tone. */
    val isHeldTone: Boolean get() = heldNote?.held == true

    private val shapeS: SoundShape = shape.sanitized()
    private val midiS: Int = midi.coerceIn(0, 127)
    private val velocityS: Float = finiteOr(velocity, 0.9f).coerceIn(0f, 2f)
    private val driveS: Float = finiteOr(drive, 0.25f).coerceIn(0f, 1f)
    private val cutoffS: Float = finiteOr(cutoff, 0.75f).coerceIn(0f, 1f)
    private val rateS: Int = safeSampleRate(sampleRate)
    private val rootS: Int = sampleRootMidi.coerceIn(0, 127)
    private val blockPitchS: Double =
        finiteOr(blockPitch, 0.0).coerceIn(-24.0, 24.0)
    private val blockToneS: Float = finiteOr(blockTone, 0f).coerceIn(-1f, 1f)
    private val blockDistortionS: Float =
        finiteOr(blockDistortion, -1f).coerceIn(-1f, 1f)
    private val eqLowS: Float = finiteOr(eqLow, 0f).coerceIn(-1f, 1f)
    private val eqMidS: Float = finiteOr(eqMid, 0f).coerceIn(-1f, 1f)
    private val eqHighS: Float = finiteOr(eqHigh, 0f).coerceIn(-1f, 1f)
    private val compS: Float = finiteOr(compAmount, 0f).coerceIn(0f, 1f)
    private val blockLengthS: Double =
        finiteOr(blockLength, 1.0).coerceIn(0.05, 8.0)
    private val heldSpsS: Double =
        finiteOr(heldSamplesPerStep, 0.0).coerceIn(0.0, 1000000.0)
    /** Panel preview: exempt from loop-boundary fade. */
    var isPreviewHeld: Boolean = false
    private var heldBendMult: Double = 1.0
    private var heldBaseFreq: Double = 0.0
    private enum class Recipe {
        KICK, SNARE, HAT, CLAP, METAL, TOM, NOISE, BASS, LEAD, PAD, PLUCK,
        CHOIR, BELL, GUITAR, FX_SWEEP, FX_HIT, DRONE, KEYS
    }

    private val recipe: Recipe = recipeFor(instrument)
    private val tweak: Tweak = tweakFor(instrument)
    private var gate: Long = gateSamples.coerceAtLeast(0)
    private var age: Long = startAgeSamples.coerceAtLeast(0)
    private var releasedAt: Long = -1
    var finished: Boolean = false
        private set
    val isLiveHeld: Boolean get() = gate == Long.MAX_VALUE && releasedAt < 0
    /** True once note-off / quick-release has begun (retrigger choke). */
    val isReleased: Boolean get() = releasedAt >= 0

    /** Effective pitch offset: channel shape + this block. */
    private val pitchOffset: Double = shapeS.pitchOffset() + blockPitchS
    private val pitchRatio: Double = Math.pow(2.0, pitchOffset / 12.0)
    private val targetFreq: Double =
        Dsp.midiToFreq(midiS + pitchOffset) * tweak.pitchMult
    private var freq: Double = if (shapeS.glide > 0f && glideFromMidi != null &&
        glideFromMidi.isFinite() && !instrument.isDrum
    ) {
        Dsp.midiToFreq(
            glideFromMidi.coerceIn(0.0, 127.0) + pitchOffset) * tweak.pitchMult
    } else targetFreq
    private val glideCoeff: Double = if (shapeS.glide > 0f) {
        // 0..1 -> roughly 15 ms .. 450 ms glide time.
        val glideSec = 0.015 + shapeS.glide * shapeS.glide * 0.435
        exp(-1.0 / (glideSec * rateS))
    } else 0.0

    private val phases = DoubleArray(8)
    private val phaseInc = DoubleArray(8)
    /** Oscillator frequency ratios relative to [freq], for glide updates. */
    private val oscRatios = DoubleArray(8)
    // Deterministic seed: same voice sequence renders identically every time
    // (stems match the mix, exports are reproducible).
    private var noiseState: Int = run {
        val n = seedCounter.incrementAndGet()
        val seed = 0x2545F491 xor (midi * 2654435761L).toInt() xor (n * 0x9E3779B9.toInt()) xor
            (instrument.ordinal * 0x85EBCA6B.toInt())
        if (seed == 0) 0x1234567 else seed
    }

    private val filter = Biquad(rateS)
    private val filter2 = Biquad(rateS)
    private val filter3 = Biquad(rateS)
    private val hp = Biquad(rateS)
    private val toneLp = Biquad(rateS)
    private val toneHp = Biquad(rateS)
    // These five processors are built only when actually used.
    // Building them for every note, even when warmth/EQ/comp are
    // off, is pure allocation churn on a low-end phone. Warmth is
    // read live from the channel shape, so its filter is created
    // on first use: turning warmth up while a note sounds still
    // works exactly as before.
    private var warmthLp: OnePole? = null
    private val eqLowF: Biquad? = if (eqLowS != 0f) {
        Biquad(rateS).apply { setLowShelf(160.0, eqLowS * 12.0) }
    } else null
    private val eqMidF: Biquad? = if (eqMidS != 0f) {
        Biquad(rateS).apply { setPeaking(1000.0, 0.8, eqMidS * 12.0) }
    } else null
    private val eqHighF: Biquad? = if (eqHighS != 0f) {
        Biquad(rateS).apply { setHighShelf(6500.0, eqHighS * 12.0) }
    } else null
    private val voiceComp: Compressor? = if (compS > 0.001f) {
        Compressor(rateS).apply {
            ratio = 1.0 + compS * 9.0
            thresholdDb = -10.0 - compS * 14.0
            makeupDb = compS * 5.0
            attackMs = 3.0; releaseMs = 120.0
        }
    } else null
    private var stutterHold = 0f
    private var stutterCount = 0
    private val crush = Bitcrush()

    private val effectiveTone: Float =
        (shapeS.tone + blockToneS).coerceIn(-1f, 1f)
    private val effectiveDistortion: Float =
        (if (blockDistortionS >= 0f) blockDistortionS
        else shapeS.distortion).coerceIn(0f, 1f)
    private val lengthScale: Double =
        (shapeS.lengthScale * blockLengthS).coerceIn(0.03, 8.0)
    private val resonanceQ: Double = 0.5 + shapeS.resonance.coerceIn(0f, 1f) * 2.0

    private val panTmp = FloatArray(2)
    private var gainL: Float
    private var gainR: Float
    private val sendDelay: Float
    private val sendReverb: Float
    private val sendChorus: Float

    // Envelope shape per instrument (seconds).
    private var attackSec: Double
    private val decaySec: Double
    private var sustainLevel: Float
    private var releaseSec: Double
    private var oneShot: Boolean

    private var envStage = 0
    private var envLevel = 0f
    private var attackInc = 0f
    private var decayCoeff = 1f
    private var releaseCoeff = 1f
    private var samplePos: Double =
        if (sampleOffsetSec.isFinite() && sampleOffsetSec > 0.0) {
            sampleOffsetSec.coerceAtMost(86400.0) * rateS
        } else 0.0
    private var sampleRateRatio: Double =
        Math.pow(2.0, (midiS + pitchOffset - rootS) / 12.0)
    private val sampleTargetRatio: Double = sampleRateRatio
    private val sampleFilter = Biquad(rateS)
    private var sampleGateGain = 1f
    private var sampleAttackGain = 0f
    private var kickFreq = 155.0 * pitchRatio * tweak.pitchMult
    private var bodyEnv = 1f
    private var clapTail = 1f
    private var modEnv = 1f
    private var prevShaped = 0f
    private var distLpState = 0f

    init {
        Dsp.panGains(finiteOr(pan, 0f).coerceIn(-1f, 1f), panTmp)
        val level = finiteOr(volume, 0.85f).coerceIn(0f, 10f) *
            velocityS * instrumentLevel(instrument)
        gainL = level * panTmp[0] * 1.4142f
        gainR = level * panTmp[1] * 1.4142f
        sendDelay = finiteOr(delaySend, 0f).coerceIn(0f, 1f)
        sendReverb = finiteOr(reverbSend, 0f).coerceIn(0f, 1f)
        sendChorus = finiteOr(chorusSend, 0f).coerceIn(0f, 1f)

        val base = envelopeFor(instrument, recipe, midiS, gate, rateS)
        attackSec = (base.attack * shapeS.attackScale.coerceIn(0.05f, 8f) *
            tweak.attackMult).coerceIn(0.0005, 4.0)
        decaySec = (base.decay * lengthScale * tweak.decayMult).coerceIn(0.01, 12.0)
        sustainLevel = if (shapeS.sustain >= 0f) shapeS.sustain.coerceIn(0f, 1f) else base.sustain
        releaseSec = (base.release * lengthScale.coerceIn(0.2, 3.0)).coerceIn(0.01, 4.0)
        oneShot = base.oneShot

        if (heldNote?.held == true) {
            // Held Tone: constant sustain for the whole chosen
            // length, whatever the sound normally does (one-shot
            // drums/keys included) — no retrigger, no decay away.
            oneShot = false
            attackSec = finiteOr(heldNote.heldAttackSec, 0.05)
                .coerceIn(0.001, 4.0)
            sustainLevel = finiteOr(heldNote.heldSustain, 0.92f)
                .coerceIn(0f, 1f)
            releaseSec = finiteOr(heldNote.heldReleaseSec, 0.45)
                .coerceIn(0.01, 6.0)
            heldBaseFreq = targetFreq
            if (age > 0) {
                envStage = 1
                envLevel = sustainLevel
                sampleAttackGain = 1f
                samplePos += age * sampleRateRatio
            }
        }
        attackInc = (1.0 / (attackSec * rateS)).toFloat()
        decayCoeff = exp(-1.0 / ((if (oneShot) decaySec * 0.38 else decaySec * 0.4) * rateS)).toFloat()
        releaseCoeff = exp(-1.0 / (releaseSec * 0.35 * rateS)).toFloat()

        if (recipe == Recipe.TOM) kickFreq = freq * 1.6
        if (instrument == InstrumentId.IMPACT) kickFreq = 150.0 * pitchRatio
        setupOscillators()
        setupFilters()
        // Tone stage: dark = lowpass sweeping down, bright = high shelf lift.
        if (effectiveTone < 0f) {
            val hz = 14000.0 * Math.pow(250.0 / 14000.0, -effectiveTone.toDouble())
            toneLp.setLowpass(hz, 0.707)
        } else if (effectiveTone > 0f) {
            toneHp.setHighpass(3200.0, 0.707)
        }
        sampleFilter.setLowpass(cutoffHz(400.0, 16000.0), 0.707)
        crush.bits = (14 - effectiveDistortion * 10).toInt().coerceIn(3, 14)
        crush.holdSamples = (1 + effectiveDistortion * 7).toInt().coerceIn(1, 8)
        if (heldNote?.held == true) updateHeld()
    }

    private fun cutoffHz(lo: Double, hi: Double): Double {
        val c = (cutoffS + tweak.brightAdd).coerceIn(0f, 1f)
        return lo * Math.pow(hi / lo, c.toDouble())
    }

    private fun setOsc(i: Int, ratio: Double) {
        oscRatios[i] = ratio
        phaseInc[i] = freq * ratio / rateS
    }

    private fun setupOscillators() {
        val width = shapeS.detuneWidth.coerceIn(0f, 2.5f).toDouble() * tweak.detuneMult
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
                    phaseInc[i] = 263.0 * ratios[i] * 4.0 * pitchRatio * tweak.pitchMult / rateS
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
            Recipe.HAT, Recipe.NOISE -> hp.setHighpass(6800.0 * tweak.pitchMult.coerceIn(0.4, 1.6))
            Recipe.SNARE -> { hp.setHighpass(1400.0); filter.setBandpass(190.0 * pitchRatio, 1.2) }
            Recipe.CLAP -> filter.setBandpass(1150.0 * pitchRatio * tweak.pitchMult, 1.1)
            Recipe.CHOIR -> {
                filter.setBandpass(730.0, 4.0)
                filter2.setBandpass(1090.0, 6.0)
                filter3.setBandpass(2440.0, 8.0)
                hp.setLowpass(cutoffHz(900.0, 9000.0), 0.707)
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
        if (releasedAt < 0) releasedAt = age
    }

    /**
     * How audible this voice is right now, for smooth voice
     * stealing (3.32): the quietest voice fades out first.
     */
    fun stealLevel(): Float {
        var level = envLevel * velocity
        if (releasedAt >= 0) level *= 0.25f
        if (finished) level = 0f
        return level
    }

    /** Fast smooth fade (loop boundary): no click, no double tone. */
    fun releaseQuick() {
        releaseCoeff = exp(-1.0 / (0.03 * rateS)).toFloat()
        if (envStage < 2) envStage = 2
        if (releasedAt < 0) releasedAt = age
    }

    /**
     * Held Tone live read: bend curve, length, sustain, attack,
     * release, volume and pan come fresh from the note/channel, so
     * every panel slider is heard while the tone sounds — no
     * restart, no retrigger. Called every 128 samples.
     */
    private fun updateHeld() {
        val note = heldNote ?: return
        if (!note.held) {
            // Turned off in the panel mid-tone: smooth release.
            if (releasedAt < 0) noteOff()
            return
        }
        if (heldSpsS > 0) {
            gate = (finiteOr(note.lengthSteps, 16.0).coerceIn(1.0, 256.0) *
                finiteOr(note.blockLength, 1.0).coerceIn(0.05, 8.0) *
                heldSpsS).toLong().coerceAtLeast(1)
        }
        sustainLevel = finiteOr(note.heldSustain, 0.92f).coerceIn(0f, 1f)
        attackInc = (1.0 / (finiteOr(note.heldAttackSec, 0.05)
            .coerceIn(0.001, 4.0) * rateS)).toFloat()
        if (releasedAt < 0) {
            releaseCoeff = exp(-1.0 / (finiteOr(note.heldReleaseSec, 0.45)
                .coerceIn(0.01, 6.0) * 0.35 * rateS)).toFloat()
        }
        val progress = if (gate == Long.MAX_VALUE || gate <= 0) 0.0
            else age.toDouble() / gate.toDouble()
        var bend = HeldTone.bendSemitonesAt(note, progress)
        val vibrato = finiteOr(note.heldVibrato, 0f).coerceIn(0f, 1f)
        if (vibrato > 0.001f) {
            bend += vibrato * 0.5 *
                sin(2.0 * PI * finiteOr(note.heldVibratoRateHz, 5.0)
                    .coerceIn(0.1, 12.0) * age / rateS)
        }
        heldBendMult = Math.pow(2.0,
            finiteOr(bend, 0.0).coerceIn(-48.0, 48.0) / 12.0)
        heldBaseFreq = Dsp.midiToFreq(
            note.midi.coerceIn(0, 127) + pitchOffset +
                (finiteOr(note.blockPitch, 0.0).coerceIn(-24.0, 24.0) -
                    blockPitchS)) * tweak.pitchMult
        freq = heldBaseFreq * heldBendMult
        if (sampleData != null) {
            sampleRateRatio = Math.pow(2.0,
                (note.midi.coerceIn(0, 127) + pitchOffset - rootS) / 12.0) *
                heldBendMult
        } else if (recipe == Recipe.HAT || recipe == Recipe.NOISE) {
            // Metallic cluster anchored near 1052 Hz, bent together.
            for (o in 0..5) {
                if (oscRatios[o] != 0.0) phaseInc[o] =
                    263.0 * oscRatios[o] * 4.0 * pitchRatio *
                        tweak.pitchMult * heldBendMult / rateS
            }
        } else {
            for (o in 0..7) {
                if (oscRatios[o] != 0.0) {
                    phaseInc[o] = freq * oscRatios[o] / rateS
                }
            }
        }
        val ch = heldChannel
        if (ch != null) {
            Dsp.panGains(
                (finiteOr(ch.pan, 0f) +
                    finiteOr(note.blockPan, 0f)).coerceIn(-1f, 1f), panTmp)
            val level = finiteOr(ch.volume, 0.85f).coerceIn(0f, 10f) *
                finiteOr(note.velocity, 0.9f).coerceIn(0f, 2f) *
                instrumentLevel(instrument)
            gainL = level * panTmp[0] * 1.4142f
            gainR = level * panTmp[1] * 1.4142f
        }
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

    private fun square(i: Int, pulseWidth: Double = 0.5): Float {
        val t = phases[i]
        var v = if (t < pulseWidth) 1.0 else -1.0
        v += polyBlep(t, phaseInc[i])
        var t2 = t + (1.0 - pulseWidth)
        if (t2 >= 1.0) t2 -= 1.0
        v -= polyBlep(t2, phaseInc[i])
        phases[i] += phaseInc[i]
        if (phases[i] >= 1.0) phases[i] -= 1.0
        return v.toFloat()
    }

    private fun sine(i: Int): Float {
        // Table sine (3.32): Math.sin per oscillator per sample
        // was a top dense-song cost on a weak phone.
        val v = Dsp.sinPhase(phases[i])
        phases[i] += phaseInc[i]
        if (phases[i] >= 1.0) phases[i] -= 1.0
        return v
    }

    private fun envelope(): Float {
        if (sampleData != null) {
            if (isHeldTone && releasedAt < 0 &&
                gate != Long.MAX_VALUE && age >= gate) {
                // Held sample reached its last square: smooth release.
                envLevel *= releaseCoeff
                if (envLevel < 0.0008f) finished = true
                return envLevel
            }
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
                val peak = if (isHeldTone) maxOf(sustainLevel, 0.05f) else 1f
                if (envLevel >= peak) { envLevel = peak; envStage = 1 }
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
        val t = age.toDouble() / rateS
        val data = sampleData
        if (data != null) {
            val heldLoop = isHeldTone && heldNote!!.heldLoopSample &&
                data.size > 4096
            if (!heldLoop && samplePos >= data.size - 1) {
                finished = true
                return 0f
            }
            // Glide for samples: playback rate eases to the target rate.
            if (glideCoeff > 0.0 && sampleRateRatio != sampleTargetRatio) {
                sampleRateRatio = sampleTargetRatio +
                    (sampleRateRatio - sampleTargetRatio) * glideCoeff
            }
            val v: Float
            if (heldLoop) {
                // Smooth loop: the last crossfade of the sample is
                // folded into the head, so it repeats with no click
                // and no retrigger for the whole held length.
                val xfade = minOf(4096, data.size / 4)
                val loopLen = (data.size - xfade).toDouble()
                var p = samplePos % loopLen
                if (p < 0) p += loopLen
                val i0 = p.toInt()
                val frac = (p - i0).toFloat()
                fun at(idx: Int): Float {
                    val base = cleanSample(data[idx.coerceIn(0, data.size - 1)])
                    return if (idx < xfade) {
                        val a = idx.toFloat() / xfade
                        base * a + cleanSample(
                            data[idx + loopLen.toInt()]) * (1f - a)
                    } else base
                }
                v = at(i0) + (at(i0 + 1) - at(i0)) * frac
            } else {
                val i0 = samplePos.toInt().coerceIn(0, data.size - 2)
                val frac = (samplePos - i0).toFloat().coerceIn(0f, 1f)
                val a = cleanSample(data[i0])
                v = a + (cleanSample(data[i0 + 1]) - a) * frac
            }
            samplePos += sampleRateRatio
            val edge = if (heldLoop) 96.0
                else minOf(samplePos, data.size - samplePos)
            val edgeGain = if (edge < 96.0) (edge / 96.0).toFloat().coerceIn(0f, 1f) else 1f
            val shaped = sampleFilter.process(Dsp.drive(v, driveS * 0.5f))
            // Shape attack/length on samples: fade in / fade out earlier or later.
            if (sampleAttackGain < 1f) {
                sampleAttackGain = minOf(1f, sampleAttackGain + attackInc)
            }
            var lengthGain = 1f
            if (lengthScale < 1.0 && !heldLoop) {
                val fadeStart = data.size * lengthScale
                if (samplePos > fadeStart) {
                    lengthGain = (1.0 - (samplePos - fadeStart) /
                        maxOf(1.0, data.size - fadeStart)).toFloat().coerceIn(0f, 1f)
                }
            }
            if (releasedAt >= 0 || (isHeldTone && gate != Long.MAX_VALUE &&
                    age >= gate)) {
                sampleGateGain = env
            } else if (gate != Long.MAX_VALUE && age >= gate) {
                sampleGateGain *= 0.9993f
                if (sampleGateGain < 0.001f) finished = true
            }
            return shaped * edgeGain * sampleGateGain * sampleAttackGain * lengthGain * 1.15f
        }
        val driveAmt = (driveS + tweak.driveAdd).coerceIn(0f, 1f)
        return when (recipe) {
            Recipe.KICK -> {
                if (isHeldTone) {
                    // Held kick = constant deep sine at the note pitch.
                    phaseInc[0] = freq / rateS
                    Dsp.drive(sine(0) * env, 0.25f + driveAmt * 0.6f)
                } else {
                    phaseInc[0] = kickFreq / rateS
                    val floor = 44.0 * pitchRatio * tweak.pitchMult
                    kickFreq = floor + (kickFreq - floor) * tweak.kickDecay
                    var v = sine(0)
                    if (t < 0.006) v += noise() * tweak.noiseMix * (1f - (t / 0.006).toFloat())
                    Dsp.drive(v * env, 0.25f + driveAmt * 0.6f)
                }
            }
            Recipe.TOM -> {
                if (isHeldTone) {
                    phaseInc[0] = freq / rateS
                } else {
                    phaseInc[0] = kickFreq / rateS
                    val floor = freq * 0.72
                    kickFreq = floor + (kickFreq - floor) * 0.99965
                }
                val v = sine(0) + sine(2) * 0.25f
                Dsp.drive(v * env, driveAmt * 0.4f)
            }
            Recipe.SNARE -> {
                phaseInc[0] = if (isHeldTone) freq / rateS
                    else 192.0 * pitchRatio * tweak.pitchMult / rateS
                val body = filter.process(sine(0)) * 1.6f * bodyEnv
                if (!isHeldTone) bodyEnv *= 0.999537f
                val snap = hp.process(noise()) * (0.8f * tweak.noiseMix)
                Dsp.drive((body + snap) * env, driveAmt * 0.5f)
            }
            Recipe.HAT -> {
                var v = 0f
                for (i in 0..5) v += square(i)
                hp.process(v * 0.16f + noise() * tweak.noiseMix * 0.10f) * env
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
                    for (i in 0..5) m += square(i)
                    hp.process(m * 0.10f) * tweak.metalMix
                } else 0f
                (filter.process(noise()) * 1.8f * tweak.noiseMix + metallic) * env
            }
            Recipe.CLAP -> {
                val burst = when {
                    isHeldTone -> 0.85f
                    t < 0.012 -> 1f
                    t < 0.024 -> 0.25f
                    t < 0.036 -> 0.9f
                    t < 0.048 -> 0.25f
                    t < 0.060 -> 0.8f
                    else -> { clapTail *= 0.999769f; clapTail }
                }
                filter.process(noise()) * 2.2f * burst * env
            }
            Recipe.METAL -> {
                val mod = sine(3) * 2.4f * modEnv + sine(4) * 1.1f * modEnv
                modEnv *= tweak.modDecay
                if (isHeldTone && modEnv < 0.45f) modEnv = 0.45f
                val v = Dsp.sinPhase(phases[5] + mod / (2.0 * PI))
                phases[5] += phaseInc[5]
                if (phases[5] >= 1.0) phases[5] -= 1.0
                Dsp.drive(v * env, driveAmt * 0.6f)
            }
            Recipe.BELL -> {
                val mod = sine(3) * 1.8f * modEnv + sine(6) * 0.7f * modEnv
                modEnv *= tweak.modDecay
                if (isHeldTone && modEnv < 0.4f) modEnv = 0.4f
                val v = Dsp.sinPhase(phases[7] + mod / (2.0 * PI)) +
                    sine(5) * 0.18f * modEnv
                phases[7] += phaseInc[7]
                if (phases[7] >= 1.0) phases[7] -= 1.0
                filter.process(v) * env
            }
            Recipe.BASS -> {
                val raw = when (tweak.wave) {
                    Wave.SQUARE -> square(0) * 0.7f + sine(1) * tweak.subMix
                    Wave.SINE -> sine(0) * 0.9f + sine(1) * tweak.subMix
                    Wave.FM -> {
                        val mod = sine(2) * (1.5f + 3.5f * env) * modEnv
                        modEnv *= 0.99990f
                        Dsp.sinPhase(phases[0] + mod / (2.0 * PI)) * 0.85f +
                            sine(1) * tweak.subMix
                    }
                    Wave.RESE -> (saw(3) + saw(4)) * 0.5f + sine(1) * tweak.subMix
                    else -> saw(0) * 0.75f + sine(1) * tweak.subMix
                }
                val driven = Dsp.drive(raw, 0.2f + driveAmt * 0.75f)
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
                        phases[3] += phaseInc[3]
                        if (phases[3] >= 1.0) { phases[3] -= 1.0; phases[4] = 0.0 }
                        val slaveInc = phaseInc[4] * 2.99
                        val st = phases[4]
                        v = (2.0 * st - 1.0 - polyBlep(st, slaveInc)).toFloat() * 0.8f
                        phases[4] += slaveInc
                        if (phases[4] >= 1.0) phases[4] -= 1.0
                        if (master < 0.0) v = v // keep compiler quiet about master
                    }
                    Wave.SINE -> v = sine(3) * 0.9f + sine(2) * 0.12f * env
                    else -> {
                        for (i in 0..6) v += saw(i)
                        v *= 0.22f
                    }
                }
                val driven = Dsp.drive(v, driveAmt * 0.55f)
                filter.process(driven) * env * 1.5f
            }
            Recipe.PAD, Recipe.DRONE -> {
                val v = (saw(0) + saw(1) + saw(2) + saw(4) * tweak.extraMix +
                    saw(5) * tweak.extraMix) * 0.26f + sine(3) * 0.25f +
                    noise() * tweak.noiseMix * 0.02f
                filter.process(Dsp.drive(v, driveAmt * 0.35f)) * env
            }
            Recipe.PLUCK -> {
                val v = saw(0) * 0.6f + square(2) * 0.25f
                filter.process(Dsp.drive(v, driveAmt * 0.4f)) * env
            }
            Recipe.CHOIR -> {
                val src = (saw(0) + saw(1) + saw(2)) * 0.34f + noise() * 0.015f
                val v = filter.process(src) * 1.9f + filter2.process(src) * 1.2f +
                    filter3.process(src) * 0.55f
                hp.process(v) * env
            }
            Recipe.GUITAR -> {
                // Power chord / chug / clean picked, all synth.
                val v = saw(0) * 0.5f + saw(1) * 0.42f + saw(2) * 0.3f +
                    sine(3) * tweak.subMix + saw(4) * 0.16f +
                    noise() * tweak.noiseMix * 0.05f * env
                filter.process(Dsp.drive(v, 0.15f + driveAmt * 0.8f)) * env
            }
            Recipe.KEYS -> {
                // Harmonic stack with decaying brightness: piano/organ/Rhodes-ish.
                val bright = 0.25f + 0.75f * env
                val v = sine(0) * 0.8f + sine(1) * 0.35f * bright +
                    sine(2) * tweak.extraMix * bright + sine(3) * 0.10f * bright +
                    sine(4) * tweak.subMix + sine(5) * 0.05f * env +
                    noise() * tweak.noiseMix * 0.03f * env
                filter.process(Dsp.drive(v, driveAmt * 0.3f)) * env
            }
            Recipe.FX_SWEEP -> {
                // Riser/downlifter/reverse cymbal: pitch + noise sweep over decay.
                val progress = (t / maxOf(0.05, decaySec)).coerceIn(0.0, 1.0)
                if (age % 64L == 0L) {
                    val mult = if (isHeldTone) heldBendMult
                        else if (tweak.sweep > 0) Math.pow(8.0, progress)
                        else Math.pow(0.125, progress)
                    phaseInc[0] = freq * mult / rateS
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
                        if (isHeldTone) {
                            phaseInc[0] = freq / rateS
                            sine(0) * env * 1.2f
                        } else {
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
                    }
                    InstrumentId.SIREN -> {
                        val wail = if (isHeldTone) 1.0
                            else 0.75 + 0.45 * sin(2.0 * PI * 0.22 * t)
                        phaseInc[0] = freq * 2.0 * wail / rateS
                        filter.process(sine(0) * 0.8f + sine(2) * 0.15f) * env
                    }
                    else -> { // IMPACT
                        if (isHeldTone) {
                            phaseInc[0] = freq / rateS
                            val v = sine(0) + noise() * tweak.noiseMix * 0.18f
                            Dsp.drive(v * env, 0.3f + driveAmt * 0.6f)
                        } else {
                            phaseInc[0] = kickFreq / rateS
                            val floor = 34.0 * pitchRatio
                            kickFreq = floor + (kickFreq - floor) * 0.9995
                            val v = sine(0) + noise() * tweak.noiseMix * 0.5f * env
                            Dsp.drive(v * env, 0.3f + driveAmt * 0.6f)
                        }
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
        var s = cleanSample(x)
        if (shapeS.warmth > 0.001f) {
            val lp = warmthLp ?: OnePole(rateS)
                .apply { setCutoff(900.0) }.also { warmthLp = it }
            val low = lp.process(s)
            s = s * (1f - shapeS.warmth * 0.35f) +
                Dsp.drive(low, shapeS.warmth * 0.6f) * shapeS.warmth * 0.8f
        }
        if (effectiveDistortion > 0.001f) {
            s = distortOversampled(s)
        }
        if (effectiveTone < -0.001f) {
            s = toneLp.process(s)
        } else if (effectiveTone > 0.001f) {
            s += toneHp.process(s) * effectiveTone * 1.4f
        }
        if (eqLowF != null) s = eqLowF.process(s)
        if (eqMidF != null) s = eqMidF.process(s)
        if (eqHighF != null) s = eqHighF.process(s)
        if (voiceComp != null) s = voiceComp.processMono(s)
        val tSec = age.toDouble() / rateS
        if (shapeS.lfoAmount > 0.001f) {
            val rateHz = 0.2 + shapeS.lfoRate * 11.8
            val lfo = 0.5 + 0.5 * sin(2.0 * PI * rateHz * tSec)
            s *= (1f - shapeS.lfoAmount * 0.75f * lfo.toFloat())
        }
        if (shapeS.gateAmount > 0.001f) {
            // Trance gate: 16th-note chopping at a nominal 140 BPM grid
            // scaled by gate amount (depth), hard edges softened 2 ms.
            val gatePhase = (tSec * 140.0 / 60.0 * 4.0) % 1.0
            val open = if (gatePhase < 0.55) 1f else 1f - shapeS.gateAmount
            s *= open
        }
        if (shapeS.stutterAmount > 0.001f) {
            val holdSamples = (rateS * 0.045).toInt()
            if (stutterCount % holdSamples == 0) stutterHold = s
            stutterCount++
            s = s * (1f - shapeS.stutterAmount) +
                cleanSample(stutterHold) * shapeS.stutterAmount
        }
        return cleanSample(s)
    }

    private fun distortSample(x: Float): Float {
        val a = effectiveDistortion
        return when (blockDistortionType ?: shapeS.distortionType) {
            DistortionType.GRIT -> Dsp.drive(x, a * 0.85f)
            DistortionType.CRUNCH -> {
                val g = 1f + a * 14f
                Dsp.fastTanh(x * g + 0.12f * a) * (0.72f + 0.28f * a)
            }
            DistortionType.FUZZ -> {
                val g = 1f + a * 30f
                val y = Dsp.fastTanh(x * g)
                // Slight gate/sag so fuzz feels torn, not just loud.
                y * (0.65f + 0.35f * abs(x).coerceIn(0f, 1f))
            }
            DistortionType.BITCRUSH -> crush.process(Dsp.drive(x, a * 0.4f))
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
                val y = Dsp.fastTanh(x * g + 0.18f * a * x * abs(x))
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
    private fun distortOversampled(xIn: Float): Float {
        val x = cleanSample(xIn)
        if (!prevShaped.isFinite()) prevShaped = 0f
        if (!distLpState.isFinite()) distLpState = 0f
        if ((blockDistortionType ?: shapeS.distortionType) == DistortionType.BITCRUSH) {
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
        offsetSamples: Int, count: Int, duckEnv: FloatArray?
    ) {
        if (finished || count <= 0 || offsetSamples < 0) return
        // Never read/write outside any buffer (cross-share).
        var frames = minOf(count, mix.size / 2 - offsetSamples,
            delayBus.size / 2 - offsetSamples,
            reverbBus.size / 2 - offsetSamples,
            chorusBus.size / 2 - offsetSamples)
        if (duckEnv != null) {
            frames = minOf(frames, duckEnv.size - offsetSamples)
        }
        if (frames <= 0) return
        val ducked = (instrument.category == InstrumentCategory.BASS ||
            instrument.isBassLike) && duckEnv != null &&
            shapeS.sidechain > 0.001f
        val filterEnv = recipe == Recipe.BASS || recipe == Recipe.PLUCK ||
            recipe == Recipe.GUITAR
        for (i in 0 until frames) {
            val env = envelope()
            if (filterEnv && age % 64L == 0L) {
                filter.setLowpass(cutoffHz(180.0, 6500.0) * (0.30 + 0.70 * env), 2.2 * resonanceQ)
            }
            if (heldNote != null && age % 128L == 0L) updateHeld()
            // Glide: ease oscillator frequency toward the target.
            if (heldNote == null && glideCoeff > 0.0 && freq != targetFreq && sampleData == null) {
                freq = targetFreq + (freq - targetFreq) * glideCoeff
                if (abs(freq - targetFreq) < 0.01) freq = targetFreq
                for (o in 0..7) {
                    if (oscRatios[o] != 0.0) phaseInc[o] = freq * oscRatios[o] / rateS
                }
            }
            if (finished) return
            var s = cleanSample(shapeStage(sample(env)))
            if (ducked) {
                val duck = cleanSample(duckEnv!![offsetSamples + i])
                    .coerceIn(0f, 1f)
                s *= 1f - shapeS.sidechain.coerceIn(0f, 1f) * duck
            }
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
        if (heldNote == null && !oneShot && releasedAt < 0 &&
            gate == Long.MAX_VALUE && sustainLevel < 0.06f &&
            age > rateS * 2L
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
            heldSamplesPerStep: Double = 0.0,
            startAgeSamples: Long = 0,
            heldChannelOverride: Channel? = null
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
            heldNote = if (note?.held == true) note else null,
            heldChannel = if (note?.held == true) (heldChannelOverride ?: channel) else null,
            heldSamplesPerStep = heldSamplesPerStep,
            startAgeSamples = startAgeSamples
        )
    }
}
