package com.bunny.cryptwave.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Live (streaming) vocal processor: the same chain as [VocalChain.process]
 * but stateful and block-by-block, reading [VocalParams] fresh every block.
 *
 * Bunny's rule (Dec 12): adjust the voice WHILE listening and hear the
 * change right that second — no stop, no re-render wait. So playback and
 * preview run the raw recording through this processor in real time;
 * moving any slider changes the very next block (~21 ms at 1024 frames).
 * The original recording is never touched: params are just settings.
 *
 * Export uses the same processor through RenderSession, so what she hears
 * while tweaking is what lands in the exported song.
 *
 * Honest approximations vs the offline chain: cleanup stages are causal
 * streaming versions of the same recipes; pitch correction estimates from
 * the last ~21 ms and shifts the live stream; formant is the same
 * shelf-pair tone shaping as offline. Reverse is handled by the caller
 * reading the raw clip backwards. Normalize uses the raw clip peak the
 * caller supplies.
 */
class LiveVocalProcessor(
    preset: VocalPreset,
    private val sampleRate: Int = SAMPLE_RATE
) {
    var preset: VocalPreset = preset
        private set

    private var cfg = VocalChain.configFor(preset)

    /** Peak of the raw clip, for the normalize knob. Caller sets it. */
    var rawPeak: Float = 0f

    /**
     * Crowded tier (3.37), set from how much vocal/grid load is
     * sounding — never from wall-clock CPU, so live playback and
     * export make the same choice at the same musical moment.
     * 0 = full chain exactly as before (normal songs, one vocal).
     * Higher tiers render the SAME layers/voices/pitches more
     * cheaply inside: control-rate compressor gain, fast
     * saturation, fewer vocoder bands, stride sends, slower
     * pitch-correction estimates. No layer or voice is dropped.
     */
    var quality: Int = 0
        set(value) {
            field = value.coerceIn(0, 3)
            comp1.quality = field
            comp2.quality = field
            val fast = field >= 1
            pitchShifter.fast = fast
            correctionShifter.fast = fast
            for (shifter in voiceShifters) shifter.fast = fast
            for (shifter in harmonizerShifters) shifter.fast = fast
            ring.fast = field >= 2
        }

    /** Crowded serial stack: only the last layer runs the
     *  chorus/delay/reverb sends (shared tail); every layer's
     *  own voice still sounds through the next (3.37). */
    var sendsEnabled: Boolean = true

    // Reused per-block work objects: allocating params/arrays
    // every block per layer was GC churn on the audio thread.
    private val workParams = VocalParams()
    private val semisArr = DoubleArray(7)
    private val gainsArr = FloatArray(7)
    private val gainsLArr = FloatArray(7)
    private val gainsRArr = FloatArray(7)
    private val panTmpArr = FloatArray(2)
    private val panGainL = FloatArray(7)
    private val panGainR = FloatArray(7)
    private var panCacheHarmony: Boolean? = null
    private val pitchFrameCopy = FloatArray(1024)
    private var flangerHeldDelay = 0
    private var flangerCounter = 0

    // Envelope coefficients, computed once (were exp() per block).
    private val gateAttackC = exp(-1.0 / (0.005 * sampleRate))
    private val gateReleaseC = exp(-1.0 / (0.120 * sampleRate))
    private val cleanupAttackC =
        exp(-1.0 / (0.003 * sampleRate)).toFloat()
    private val cleanupReleaseC =
        exp(-1.0 / (0.09 * sampleRate)).toFloat()
    private val deEssCoeffC =
        exp(-1.0 / (0.004 * sampleRate)).toFloat()
    private val vocoderCoeffC =
        exp(-1.0 / (0.008 * sampleRate)).toFloat()
    private val breathAttackC =
        exp(-1.0 / (0.004 * sampleRate)).toFloat()
    private val breathReleaseC =
        exp(-1.0 / (0.090 * sampleRate)).toFloat()

    // ---- cleanup state ----
    private val humNotches = doubleArrayOf(50.0, 60.0, 100.0, 120.0).map {
        Biquad(sampleRate).apply { setNotch(it, 22.0) }
    }
    private val cleanupHp = Biquad(sampleRate).apply { setHighpass(75.0) }
    private var clickLocal = 0f
    private var cleanupEnv = 0f
    private val deEssBand = Biquad(sampleRate).apply { setBandpass(6500.0, 1.1) }
    private var deEssEnv = 0f

    // ---- pitch correction state ----
    private val pitchFrame = FloatArray(1024)
    private var pitchFramePos = 0
    private var sinceEstimate = 0
    private var correctionShift = 0.0
    private val correctionShifter = PitchShifter(0.0, sampleRate)
    // Formant travel when formant-keep is off (shelf pair, live).
    private val correctionShelf1 = Biquad(sampleRate)
    private val correctionShelf2 = Biquad(sampleRate)
    private var lastCorrectionShelfShift = Double.NaN

    // ---- pitch / formant state ----
    private val pitchShifter = PitchShifter(0.0, sampleRate)
    private var lastPitchShift = Double.NaN
    private val formantShelf1 = Biquad(sampleRate)
    private val formantShelf2 = Biquad(sampleRate)
    private var lastFormantShift = Double.NaN

    // ---- base chain state ----
    private val hp = Biquad(sampleRate)
    private val mudCut = Biquad(sampleRate).apply { setBandpass(300.0, 0.8) }
    private val comp1 = Compressor(sampleRate)
    private val comp2 = Compressor(sampleRate).apply {
        ratio = 4.0; thresholdDb = -14.0; attackMs = 3.0; releaseMs = 140.0; makeupDb = 2.0
    }
    private val lpL = Biquad(sampleRate)
    private val lpR = Biquad(sampleRate)
    private var gateEnv = 0.0

    // Voice slots: 0 dry/base, 1..4 cluster or harmony copies,
    // 5 monster octave, 6 preset extra layer.
    private val voiceShifters = Array(7) { PitchShifter(0.0, sampleRate) }
    private val voicePredelays = Array(7) { DelayLine(sampleRate / 10) }
    private val voiceSemis = DoubleArray(7) { Double.NaN }

    private val ring = RingMod(sampleRate)
    private val crush = Bitcrush()
    private val gritLpL = OnePole(sampleRate).apply { setCutoff(6500.0) }
    private val gritLpR = OnePole(sampleRate).apply { setCutoff(6500.0) }

    private val chorus = Chorus(sampleRate).apply { rateHz = 0.7; depthMs = 7.0 }
    private val tempoDelay = TempoDelay(sampleRate)
    private val reverb = SchroederReverb(sampleRate).apply { damping = 0.55f }
    private val limiter = Limiter(sampleRate).apply { ceiling = 0.97f }

    // ---- rack state ----
    private val harmonizerShifters = arrayOf(
        PitchShifter(4.0, sampleRate), PitchShifter(7.0, sampleRate),
        PitchShifter(12.0, sampleRate), PitchShifter(-12.0, sampleRate)
    )
    private val harmonizerPans = floatArrayOf(-0.5f, 0.5f, 0f, 0f)

    private class VocoderBand(sampleRate: Int, freq: Double) {
        val analysis = Biquad(sampleRate).apply { setBandpass(freq, 2.2) }
        val synthesis = Biquad(sampleRate).apply { setBandpass(freq, 2.2) }
        var env = 0f
    }
    private val vocoderBands: List<VocoderBand> = run {
        val list = ArrayList<VocoderBand>()
        for (band in 0 until 16) {
            val freq = 180.0 * Math.pow(1.32, band.toDouble())
            if (freq > 9000) break
            list.add(VocoderBand(sampleRate, freq))
        }
        list
    }
    private val vocoderHp = Biquad(sampleRate).apply { setHighpass(6500.0) }
    private var vocoderPhase = 0.0
    private var vocoderNoise = 987654321

    private val flangerLine = DelayLine(sampleRate / 10)
    private var flangerTime = 0.0
    private val phaserStages = Array(4) { Biquad(sampleRate) }
    private var phaserTime = 0.0
    private val telephoneHp = Biquad(sampleRate).apply { setHighpass(500.0) }
    private val telephoneLp = Biquad(sampleRate).apply { setLowpass(3200.0) }
    private val whisperHp = Biquad(sampleRate).apply { setHighpass(4500.0) }
    // Voice Pitcher breathiness state (airy breath, follows level).
    private val breathHp = Biquad(sampleRate).apply { setHighpass(5200.0) }
    private var breathEnv = 0f
    private var breathNoise = 22222222
    private val growlLp = Biquad(sampleRate).apply { setLowpass(500.0) }
    private val toneShelfL = Biquad(sampleRate)
    private val toneShelfR = Biquad(sampleRate)
    private var lastToneEq = Float.NaN

    // Stutter: ping-pong slice buffers (stereo interleaved).
    private var stutterPrev = FloatArray(0)
    private var stutterCurr = FloatArray(0)
    private var stutterPos = 0
    private var stutterSlice = 0
    private var stutterOdd = false

    // Smoothed macro values so slider moves glide instead of zippering.
    private var sCluster = -1f
    private var sGrit = 0f
    private var sMetal = 0f
    private var sSpace = 0f
    private var sMonster = 0f
    private var sWords = 0f
    private var sDistortion = 0f
    private var sHarmonizer = 0f
    private var sVocoder = 0f
    private var sNormalizeGain = 1f
    // Rack amounts ramp smoothly too (Bunny: slider ramps, no clicks).
    private var sFlanger = 0f
    private var sPhaser = 0f
    private var sTelephone = 0f
    private var sMegaphone = 0f
    private var sWhisper = 0f
    private var sGrowl = 0f
    private var sBreathiness = 0f
    private var sStutter = 0f
    private var sGate = 0f
    private var sDeEss = 0f
    // Separate Chorus/Delay/Reverb/Ring/Bitcrush amounts, smoothed
    // like the macros. -1 = first block not seen yet.
    private var sChorusAmt = -1f
    private var sDelayAmt = 0f
    private var sReverbAmt = 0f
    private var sRingAmt = 0f
    private var sCrushAmt = 0f
    private var sPitchShift = Double.NaN
    private var sFormantShift = Double.NaN
    private var sToneEq = Float.NaN

    // Reused send buffers, grown as needed.
    private var chorusBus = FloatArray(0)
    private var delayBus = FloatArray(0)
    private var reverbBus = FloatArray(0)
    private var monoDry = FloatArray(0)

    init {
        applyConfig()
    }

    private fun applyConfig() {
        hp.setHighpass(cfg.hpHz)
        lpL.setLowpass(cfg.lpHz)
        lpR.setLowpass(cfg.lpHz)
        comp1.ratio = cfg.compRatio
        comp1.thresholdDb = cfg.compThresholdDb
        comp1.attackMs = 4.0; comp1.releaseMs = 110.0; comp1.makeupDb = 5.0
        ring.carrierHz = cfg.ringHz
        crush.bits = cfg.crushBits
        crush.holdSamples = cfg.crushHold
        tempoDelay.beats = cfg.delayBeats
        tempoDelay.feedback = cfg.delayFeedback
        reverb.roomSize = cfg.reverbRoom
        // Predelays per slot; harmony copies use their own spacing.
        val predelayMs = if (cfg.harmony) doubleArrayOf(0.0, 5.0, 11.0, 17.0, 9.0, 4.0, 9.0)
            else doubleArrayOf(0.0, 7.0, 13.0, 19.0, 0.0, 4.0, 9.0)
        for (i in 0 until 7) {
            voicePredelays[i].delaySamples =
                (predelayMs[i] * sampleRate / 1000.0).toInt()
            voiceSemis[i] = Double.NaN
        }
    }

    /** Change preset mid-playback: chain shape swaps, stream keeps going. */
    fun setPreset(newPreset: VocalPreset) {
        if (newPreset == preset) return
        preset = newPreset
        cfg = VocalChain.configFor(newPreset)
        applyConfig()
    }

    /**
     * Back to exactly-fresh state (3.37): every filter, delay
     * line, pitch shifter, send and smoothed knob cleared, so a
     * pooled processor starting a new play sounds identical to
     * a brand-new one — no leftover echo/gain/static from the
     * last play, and no fresh megabyte of buffers per play.
     */
    fun reset() {
        rawPeak = 0f
        for (notch in humNotches) notch.reset()
        cleanupHp.reset(); clickLocal = 0f; cleanupEnv = 0f
        deEssBand.reset(); deEssEnv = 0f
        pitchFrame.fill(0f); pitchFramePos = 0; sinceEstimate = 0
        correctionShift = 0.0; correctionShifter.reset()
        correctionShifter.semitones = 0.0
        correctionShelf1.reset(); correctionShelf2.reset()
        lastCorrectionShelfShift = Double.NaN
        pitchShifter.reset(); pitchShifter.semitones = 0.0
        lastPitchShift = Double.NaN
        formantShelf1.reset(); formantShelf2.reset()
        lastFormantShift = Double.NaN
        hp.reset(); mudCut.reset(); comp1.reset(); comp2.reset()
        lpL.reset(); lpR.reset(); gateEnv = 0.0
        for (i in 0 until 7) {
            voiceShifters[i].reset()
            voiceShifters[i].semitones = 0.0
            voicePredelays[i].reset()
            voiceSemis[i] = Double.NaN
        }
        ring.reset(); crush.reset()
        gritLpL.reset(); gritLpR.reset()
        chorus.reset(); tempoDelay.reset(); reverb.reset()
        limiter.reset()
        for (shifter in harmonizerShifters) shifter.reset()
        for (band in vocoderBands) {
            band.analysis.reset(); band.synthesis.reset()
            band.env = 0f
        }
        vocoderHp.reset(); vocoderPhase = 0.0
        vocoderNoise = 987654321
        flangerLine.reset(); flangerTime = 0.0
        flangerHeldDelay = 0; flangerCounter = 0
        for (stage in phaserStages) stage.reset()
        phaserTime = 0.0
        telephoneHp.reset(); telephoneLp.reset()
        whisperHp.reset(); breathHp.reset()
        breathEnv = 0f; breathNoise = 22222222
        growlLp.reset(); toneShelfL.reset(); toneShelfR.reset()
        lastToneEq = Float.NaN
        stutterPrev.fill(0f); stutterCurr.fill(0f)
        stutterPos = 0; stutterOdd = false
        // Smoothed knobs back to first-block sentinels.
        sCluster = -1f; sGrit = 0f; sMetal = 0f; sSpace = 0f
        sMonster = 0f; sWords = 0f; sDistortion = 0f
        sHarmonizer = 0f; sVocoder = 0f; sNormalizeGain = 1f
        sFlanger = 0f; sPhaser = 0f; sTelephone = 0f
        sMegaphone = 0f; sWhisper = 0f; sGrowl = 0f
        sBreathiness = 0f; sStutter = 0f; sGate = 0f; sDeEss = 0f
        sChorusAmt = -1f; sDelayAmt = 0f; sReverbAmt = 0f
        sRingAmt = 0f; sCrushAmt = 0f
        sPitchShift = Double.NaN; sFormantShift = Double.NaN
        sToneEq = Float.NaN
        chorusBus.fill(0f); delayBus.fill(0f); reverbBus.fill(0f)
        monoDry.fill(0f)
        panCacheHarmony = null
        applyConfig()
    }

    /** Samples of effect tail after the raw clip ends. */
    fun tailSamples(params: VocalParams): Int =
        (sampleRate * VocalChain.tailSeconds(params)).toInt()

    // ~30 ms glide, time-based so live (1024) and export (4096) blocks
    // land on the same sound.
    private var smoothAlpha = 0.35f
    private fun smooth(current: Float, target: Float): Float =
        current + (target - current) * smoothAlpha

    /**
     * Process [count] mono input samples (from [input] at [inputOffset];
     * feed zeros past the clip end for the tail) into interleaved stereo
     * [out] starting at frame [outOffset]. [params] is read fresh, so a
     * slider move lands on this very block. [bypass] = hear the original.
     */
    fun processBlock(
        input: FloatArray, inputOffset: Int, countIn: Int,
        paramsIn: VocalParams, bpmIn: Double,
        out: FloatArray, outOffset: Int = 0,
        bypass: Boolean = false
    ) {
        // Bounds + finite guards: never throw on the audio path.
        if (countIn <= 0 || inputOffset < 0 || outOffset < 0) return
        val count = minOf(
            countIn,
            input.size - inputOffset,
            out.size / 2 - outOffset
        )
        if (count <= 0) return
        val params = paramsIn.sanitizeInto(workParams)
        val bpm = if (bpmIn.isFinite()) bpmIn.coerceIn(30.0, 300.0) else 140.0
        smoothAlpha = (1.0 - exp(-count / (0.030 * sampleRate))).toFloat()
        if (chorusBus.size < count * 2) {
            chorusBus = FloatArray(count * 2)
            delayBus = FloatArray(count * 2)
            reverbBus = FloatArray(count * 2)
            monoDry = FloatArray(count)
        }
        if (bypass) {
            for (i in 0 until count) {
                val x = cleanSample(input[inputOffset + i])
                out[(outOffset + i) * 2] = x
                out[(outOffset + i) * 2 + 1] = x
            }
            return
        }

        // Smooth macros toward the live slider values.
        if (sCluster < 0f) {
            sCluster = params.cluster; sGrit = params.grit; sMetal = params.metal
            sSpace = params.space; sMonster = params.monster; sWords = params.words
            sDistortion = params.distortionAmount; sHarmonizer = params.harmonizer
            sVocoder = params.vocoderAmount
            sFlanger = params.flanger; sPhaser = params.phaser
            sTelephone = params.telephone; sMegaphone = params.megaphone
            sWhisper = params.whisperEnhance; sGrowl = params.growlEnhance
            sBreathiness = params.breathiness
            sStutter = params.stutter; sGate = params.gateAmount
            sDeEss = params.deEss
        } else {
            sCluster = smooth(sCluster, params.cluster.coerceIn(0f, 1f))
            sGrit = smooth(sGrit, params.grit.coerceIn(0f, 1f))
            sMetal = smooth(sMetal, params.metal.coerceIn(0f, 1f))
            sSpace = smooth(sSpace, params.space.coerceIn(0f, 1f))
            sMonster = smooth(sMonster, params.monster.coerceIn(0f, 1f))
            sWords = smooth(sWords, params.words.coerceIn(0f, 1f))
            sDistortion = smooth(sDistortion, params.distortionAmount.coerceIn(0f, 1f))
            sHarmonizer = smooth(sHarmonizer, params.harmonizer.coerceIn(0f, 1f))
            sVocoder = smooth(sVocoder, params.vocoderAmount.coerceIn(0f, 1f))
            sFlanger = smooth(sFlanger, params.flanger.coerceIn(0f, 1f))
            sPhaser = smooth(sPhaser, params.phaser.coerceIn(0f, 1f))
            sTelephone = smooth(sTelephone, params.telephone.coerceIn(0f, 1f))
            sMegaphone = smooth(sMegaphone, params.megaphone.coerceIn(0f, 1f))
            sWhisper = smooth(sWhisper, params.whisperEnhance.coerceIn(0f, 1f))
            sGrowl = smooth(sGrowl, params.growlEnhance.coerceIn(0f, 1f))
            sBreathiness = smooth(sBreathiness, params.breathiness.coerceIn(0f, 1f))
            sStutter = smooth(sStutter, params.stutter.coerceIn(0f, 1f))
            sGate = smooth(sGate, params.gateAmount.coerceIn(0f, 1f))
            sDeEss = smooth(sDeEss, params.deEss.coerceIn(0f, 1f))
        }
        // Separate effect amounts glide too. Untouched (-1) they
        // follow the preset/Space/Metal exactly as before.
        // Effective send amounts, inline (effectAmounts allocated
        // a config + result object every block per layer).
        fun own(value: Float, fallback: Float): Float =
            if (value >= 0f) value.coerceIn(0f, 1f) else fallback
        val amtChorus = own(params.chorusAmount, cfg.chorusMix)
        val amtDelay = own(params.delayAmount, params.space)
        val amtReverb = own(params.reverbAmount, params.space)
        val amtRing = own(params.ringModAmount, params.metal)
        val amtCrush = own(params.bitcrushAmount, params.metal)
        if (sChorusAmt < 0f) {
            sChorusAmt = amtChorus; sDelayAmt = amtDelay
            sReverbAmt = amtReverb; sRingAmt = amtRing
            sCrushAmt = amtCrush
        } else {
            sChorusAmt = smooth(sChorusAmt, amtChorus)
            sDelayAmt = smooth(sDelayAmt, amtDelay)
            sReverbAmt = smooth(sReverbAmt, amtReverb)
            sRingAmt = smooth(sRingAmt, amtRing)
            sCrushAmt = smooth(sCrushAmt, amtCrush)
        }
        // Pitch/formant/tone glide toward the slider value each block.
        sPitchShift = if (sPitchShift.isNaN()) params.pitchShift
            else sPitchShift + (params.pitchShift - sPitchShift) * smoothAlpha
        sFormantShift = if (sFormantShift.isNaN()) params.formantShift
            else sFormantShift + (params.formantShift - sFormantShift) * smoothAlpha
        sToneEq = if (sToneEq.isNaN()) params.toneEq
            else smooth(sToneEq, params.toneEq.coerceIn(-1f, 1f))
        val cluster = sCluster; val grit = sGrit; val metal = sMetal
        val space = sSpace; val monster = sMonster; val words = sWords

        // Voice slot semitones + gains for this block.
        val lowBoost = 1f + monster * 0.5f
        val semis = semisArr
        val gains = gainsArr
        val pans = if (cfg.harmony) HARMONY_PANS else CLUSTER_PANS
        semis[0] = cfg.baseShiftSt; gains[0] = 1.0f
        if (cfg.harmony) {
            semis[1] = cfg.baseShiftSt + 4.0; gains[1] = 0.38f * cluster
            semis[2] = cfg.baseShiftSt + 7.0; gains[2] = 0.38f * cluster
            semis[3] = cfg.baseShiftSt + 12.0; gains[3] = 0.26f * cluster
            semis[4] = cfg.baseShiftSt - 12.0; gains[4] = 0.18f * cluster
        } else {
            semis[1] = cfg.baseShiftSt - 1.0 * cfg.clusterScale
            gains[1] = 0.60f * cluster * lowBoost
            semis[2] = cfg.baseShiftSt + 1.0 * cfg.clusterScale
            gains[2] = 0.60f * cluster
            semis[3] = cfg.baseShiftSt - 2.0 * cfg.clusterScale
            gains[3] = 0.50f * cluster * lowBoost
            semis[4] = cfg.baseShiftSt + 2.0 * cfg.clusterScale
            gains[4] = 0.50f * cluster
        }
        semis[5] = cfg.baseShiftSt - 12.0; gains[5] = 0.45f * monster
        semis[6] = cfg.baseShiftSt + cfg.extraLayerSt; gains[6] = cfg.extraLayerGain
        val gainsL = gainsLArr; val gainsR = gainsRArr
        // Pan gains only change with harmony/cluster shape:
        // cache the trig instead of 7 cos/sin pairs per block.
        if (panCacheHarmony != cfg.harmony) {
            panCacheHarmony = cfg.harmony
            for (v in 0 until 7) {
                Dsp.panGains(pans[v], panTmpArr)
                panGainL[v] = panTmpArr[0] * 1.4142f
                panGainR[v] = panTmpArr[1] * 1.4142f
            }
        }
        for (v in 0 until 7) {
            if (voiceSemis[v] != semis[v]) {
                voiceShifters[v].semitones = semis[v]
                voiceSemis[v] = semis[v]
            }
            gainsL[v] = gains[v] * panGainL[v]
            gainsR[v] = gains[v] * panGainR[v]
        }
        val clusterNorm = 1f / (1f + cluster * 0.9f + monster * 0.3f)

        if (abs(sPitchShift - lastPitchShift) > 0.001 || lastPitchShift.isNaN()) {
            pitchShifter.semitones = sPitchShift
            lastPitchShift = sPitchShift
        }
        if (abs(sFormantShift - lastFormantShift) > 0.01 || lastFormantShift.isNaN()) {
            formantShelf1.setPeaking(900.0, 0.7, sFormantShift * 1.6)
            formantShelf2.setPeaking(2600.0, 0.7, -sFormantShift * 1.2)
            lastFormantShift = sFormantShift
        }
        if (abs(sToneEq - lastToneEq) > 0.005f || lastToneEq.isNaN()) {
            toneShelfL.setHighShelf(5000.0, sToneEq * 9.0)
            toneShelfR.setHighShelf(5000.0, sToneEq * 9.0)
            lastToneEq = sToneEq
        }
        tempoDelay.bpm = bpm

        val gateAttack = gateAttackC
        val gateRelease = gateReleaseC
        val cleanupAttack = cleanupAttackC
        val cleanupRelease = cleanupReleaseC
        val deEssCoeff = deEssCoeffC
        val vocoderCoeff = vocoderCoeffC

        for (i in 0 until count) {
            var x = input[inputOffset + i]

            // ---- cleanup (streaming versions of the offline recipes) ----
            if (params.humRemove > 0.001f) {
                var wet = x
                val notchCount = if (quality >= 2) 2 else humNotches.size
                for (ni in 0 until notchCount) {
                    wet = humNotches[ni].process(wet)
                }
                x = x * (1 - params.humRemove) + wet * params.humRemove
            }
            x = cleanupHp.process(x)
            if (params.clickReduce > 0.001f) {
                clickLocal += (abs(x) - clickLocal) * 0.002f
                if (abs(x) > clickLocal * 6f + 0.25f) {
                    x *= (1f - params.clickReduce * 0.85f)
                }
            }
            if (sGate > 0.001f || params.breathReduce > 0.001f) {
                val threshold = 0.004f + sGate * 0.05f
                val floorGain = 1f - maxOf(sGate, params.breathReduce * 0.7f) * 0.9f
                val level = abs(x)
                cleanupEnv = if (level > cleanupEnv) {
                    cleanupAttack * cleanupEnv + (1 - cleanupAttack) * level
                } else {
                    cleanupRelease * cleanupEnv + (1 - cleanupRelease) * level
                }
                val gain = if (cleanupEnv >= threshold) 1f
                else floorGain + (1f - floorGain) * (cleanupEnv / threshold)
                x *= gain
            }
            if (sDeEss > 0.001f) {
                val sibilant = deEssBand.process(x)
                deEssEnv = deEssCoeff * deEssEnv + (1 - deEssCoeff) * abs(sibilant)
                val reduction = (deEssEnv * 60f).coerceIn(0f, 1f) * sDeEss
                x -= sibilant * reduction * 3.0f
            }
            if (abs(x) > 0.95f) x = (0.95f * tanh(x / 0.95f)).toFloat()

            // ---- pitch correction (estimate from recent audio, shift live) ----
            if (params.correctionStrength > 0.001f) {
                pitchFrame[pitchFramePos] = x
                pitchFramePos = (pitchFramePos + 1) % pitchFrame.size
                sinceEstimate++
                val estimateEvery = when (quality) {
                    0 -> 1024; 1 -> 2048; 2 -> 4096; else -> 8192
                }
                if (sinceEstimate >= estimateEvery) {
                    sinceEstimate = 0
                    val frame = pitchFrameCopy
                    for (j in frame.indices) {
                        frame[j] = pitchFrame[(pitchFramePos + j) % pitchFrame.size]
                    }
                    val hz = StudioTools.estimatePitchHz(frame, sampleRate)
                    var shift = 0.0
                    if (hz > 0) {
                        val midi = StudioTools.hzToMidi(hz)
                        val target = StudioTools.nearestScaleMidi(
                            midi, params.correctionKey,
                            params.correctionScale
                        )
                        shift = (target - midi) * params.correctionStrength
                    }
                    val coeff = 1.0 - params.correctionSpeed.coerceIn(0f, 1f) * 0.92
                    correctionShift += (shift - correctionShift) * coeff
                    correctionShifter.semitones = correctionShift
                }
                x = correctionShifter.process(x)
                if (!params.correctionFormantKeep &&
                    abs(correctionShift) > 0.01
                ) {
                    if (abs(correctionShift -
                            lastCorrectionShelfShift) > 0.01 ||
                        lastCorrectionShelfShift.isNaN()
                    ) {
                        correctionShelf1.setPeaking(
                            900.0, 0.7, correctionShift * 1.6
                        )
                        correctionShelf2.setPeaking(
                            2600.0, 0.7, -correctionShift * 1.2
                        )
                        lastCorrectionShelfShift = correctionShift
                    }
                    x = correctionShelf2.process(
                        correctionShelf1.process(x)
                    )
                }
            }
            if (abs(sPitchShift) > 0.01) x = pitchShifter.process(x)
            if (abs(sFormantShift) > 0.01) {
                x = formantShelf2.process(formantShelf1.process(x))
            }
            monoDry[i] = x

            // ---- base chain ----
            var v = hp.process(x)
            v -= mudCut.process(v) * 0.25f
            val level = abs(v).toDouble()
            val gc = if (level > gateEnv) gateAttack else gateRelease
            gateEnv = gc * gateEnv + (1.0 - gc) * level
            val gateThresh = 0.004 + sGate * 0.25
            val gateFloor = cfg.gateFloor * (1f - sGate * 0.9f)
            val gateGain = if (gateEnv > gateThresh) 1f
                else gateFloor + (1f - gateFloor) * (gateEnv / gateThresh).toFloat()
            v = comp1.processMono(v * gateGain)

            var l = 0f
            var r = 0f
            for (slot in 0 until 7) {
                if (gains[slot] <= 0.0005f) continue
                val shifted = if (abs(semis[slot]) < 0.001) v
                    else voiceShifters[slot].process(v)
                val delayed = voicePredelays[slot].process(shifted)
                l += delayed * gainsL[slot]
                r += delayed * gainsR[slot]
            }
            l *= clusterNorm
            r *= clusterNorm
            if (words > 0.01f) {
                val dry = v * words * 0.5f
                l += dry
                r += dry
            }
            if (grit > 0.01f) {
                val mixAmt = grit * 0.55f
                if (quality == 0) {
                    l += gritLpL.process(Dsp.drive(l, 0.35f + grit * 0.6f)) * mixAmt
                    r += gritLpR.process(Dsp.drive(r, 0.35f + grit * 0.6f)) * mixAmt
                } else {
                    l += gritLpL.process(Dsp.driveFast(l, 0.35f + grit * 0.6f)) * mixAmt
                    r += gritLpR.process(Dsp.driveFast(r, 0.35f + grit * 0.6f)) * mixAmt
                }
            }
            if (sRingAmt > 0.01f || sCrushAmt > 0.01f) {
                val mono = (l + r) * 0.5f
                var metalSig = 0f
                if (sRingAmt > 0.01f) {
                    metalSig += ring.process(mono) * 0.7f * sRingAmt
                }
                if (sCrushAmt > 0.01f) {
                    metalSig += crush.process(mono) * 0.5f * sCrushAmt
                }
                l += metalSig * cfg.metalScale
                r -= metalSig * cfg.metalScale
            }
            l = lpL.process(l)
            r = lpR.process(r)

            val idx = (outOffset + i) * 2
            out[idx] = l
            out[idx + 1] = r
            chorusBus[i * 2] = l
            chorusBus[i * 2 + 1] = r
            delayBus[i * 2] = l * sDelayAmt
            delayBus[i * 2 + 1] = r * sDelayAmt
            reverbBus[i * 2] = l * sReverbAmt
            reverbBus[i * 2 + 1] = r * sReverbAmt
        }

        // Sends (stateful, so tails ring across blocks like offline).
        if (sendsEnabled) {
        val sendStride = if (quality >= 3) 8 else if (quality == 2) 2 else 1
        chorus.processSend(
            chorusBus, out, outOffset, count, sChorusAmt, 0,
            stride = if (quality >= 3) 4 else if (quality == 2) 2 else 1
        )
        tempoDelay.processSend(
            delayBus, out, outOffset, count, 0.55f, 0,
            stride = if (quality >= 3) 4 else if (quality == 2) 2 else 1
        )
        reverb.processSend(
            reverbBus, out, outOffset, count, 0.85f, 0,
            stride = sendStride
        )
        }
        comp2.process(out, outOffset, count)

        applyRack(out, outOffset, count, params, bpm, vocoderCoeff)

        // Normalize toward the raw peak, gliding so toggling doesn't jump.
        val targetGain = if (params.normalize && rawPeak > 0.001f) {
            (0.95f / rawPeak).coerceIn(0.1f, 8f)
        } else 1f
        sNormalizeGain = smooth(sNormalizeGain, targetGain)
        if (abs(sNormalizeGain - 1f) > 0.001f) {
            for (i in 0 until count * 2) out[outOffset * 2 + i] *= sNormalizeGain
        }
        limiter.process(out, outOffset, count)
    }

    /** Post-chain rack effects, streaming. Reads params fresh each block. */
    private fun applyRack(
        out: FloatArray, outOffset: Int, count: Int,
        params: VocalParams, bpm: Double, vocoderCoeff: Float
    ) {
        val panTmp = panTmpArr
        fun mixMonoAt(i: Int, wet: Float, amount: Float, pan: Float) {
            Dsp.panGains(pan, panTmp)
            val idx = (outOffset + i) * 2
            out[idx] += wet * amount * panTmp[0] * 1.4142f
            out[idx + 1] += wet * amount * panTmp[1] * 1.4142f
        }

        if (sHarmonizer > 0.001f) {
            if (quality < 2) {
                for (i in 0 until count) {
                    for (h in 0 until 4) {
                        val wet = harmonizerShifters[h]
                            .process(monoDry[i])
                        mixMonoAt(
                            i, wet, sHarmonizer * 0.32f,
                            harmonizerPans[h]
                        )
                    }
                }
            } else {
                // Crowded: shifters advance on averaged pairs,
                // wet held for the pair. Same harmony pitches.
                var held0 = 0f; var held1 = 0f
                var held2 = 0f; var held3 = 0f
                var i = 0
                while (i < count) {
                    val pair = if (i + 1 < count) {
                        (monoDry[i] + monoDry[i + 1]) * 0.5f
                    } else monoDry[i]
                    held0 = harmonizerShifters[0].process(pair)
                    held1 = harmonizerShifters[1].process(pair)
                    held2 = harmonizerShifters[2].process(pair)
                    held3 = harmonizerShifters[3].process(pair)
                    val amt = sHarmonizer * 0.32f
                    mixMonoAt(i, held0, amt, harmonizerPans[0])
                    mixMonoAt(i, held1, amt, harmonizerPans[1])
                    mixMonoAt(i, held2, amt, harmonizerPans[2])
                    mixMonoAt(i, held3, amt, harmonizerPans[3])
                    if (i + 1 < count) {
                        mixMonoAt(i + 1, held0, amt, harmonizerPans[0])
                        mixMonoAt(i + 1, held1, amt, harmonizerPans[1])
                        mixMonoAt(i + 1, held2, amt, harmonizerPans[2])
                        mixMonoAt(i + 1, held3, amt, harmonizerPans[3])
                    }
                    i += 2
                }
            }
        }
        if (sVocoder > 0.001f) {
            for (i in 0 until count) {
                vocoderPhase += 110.0 / sampleRate
                if (vocoderPhase >= 1.0) vocoderPhase -= 1.0
                vocoderNoise = vocoderNoise * 1664525 + 1013904223
                val noise = ((vocoderNoise ushr 9) / 8388608f) - 1f
                val carrier = ((2.0 * vocoderPhase - 1.0) * 0.8 + noise * 0.12).toFloat()
                var wet = 0f
                // Crowded tiers run every 2nd/4th band of the
                // same filterbank (gain compensated): the robot
                // voice stays, the inside gets cheaper.
                val bandStep = when (quality) {
                    0 -> 1; 1 -> 2; 2 -> 4; else -> 7
                }
                var bi = 0
                while (bi < vocoderBands.size) {
                    val band = vocoderBands[bi]
                    val a = band.analysis.process(monoDry[i])
                    band.env = vocoderCoeff * band.env + (1 - vocoderCoeff) * abs(a)
                    wet += band.synthesis.process(carrier) * band.env * 3.2f
                    bi += bandStep
                }
                if (bandStep > 1) wet *= when (bandStep) {
                    2 -> 1.5f; 4 -> 2.2f; else -> 3.0f
                }
                wet += vocoderHp.process(monoDry[i]) * 0.35f
                mixMonoAt(i, wet, sVocoder * 0.9f, 0f)
            }
        }
        if (sDistortion > 0.001f) {
            val a = sDistortion
            for (i in 0 until count * 2) {
                val idx = outOffset * 2 + i
                val x = out[idx]
                val wet = when (params.distortionType) {
                    DistortionType.FUZZ -> if (quality == 0) {
                        tanh((x * (1f + a * 24f)).toDouble()).toFloat()
                    } else fastTanh(x * (1f + a * 24f))
                    DistortionType.HARSH_CLIP -> (x * (1f + a * 14f)).coerceIn(-1f, 1f)
                    DistortionType.BITCRUSH -> {
                        val levels = 64f - a * 56f
                        kotlin.math.round(x * levels) / levels
                    }
                    DistortionType.WAVEFOLD -> {
                        val y = x * (1f + a * 4f)
                        1f - abs(((y + 1f) % 4f + 4f) % 4f - 2f)
                    }
                    DistortionType.TUBE -> if (quality == 0) {
                        tanh((x * (1f + a * 3f)).toDouble()).toFloat()
                    } else fastTanh(x * (1f + a * 3f))
                    else -> if (quality == 0) Dsp.drive(x, a * 0.85f)
                        else Dsp.driveFast(x, a * 0.85f)
                }
                out[idx] = x * (1f - a * 0.7f) + wet * a * 0.7f
            }
        }
        if (sFlanger > 0.001f) {
            for (i in 0 until count) {
                val idx = (outOffset + i) * 2
                val mono = (out[idx] + out[idx + 1]) * 0.5f
                if (quality == 0 || flangerCounter % 16 == 0) {
                    flangerHeldDelay =
                        (sampleRate * (0.002 + 0.0018 * sin(2 * PI * 0.7 * flangerTime))).toInt()
                    flangerLine.delaySamples = flangerHeldDelay
                }
                flangerCounter++
                flangerTime += 1.0 / sampleRate
                mixMonoAt(i, flangerLine.process(mono), sFlanger * 0.55f, 0f)
            }
        }
        if (sPhaser > 0.001f) {
            var heldPhaser = 0f
            for (i in 0 until count) {
                if (i % 256 == 0) {
                    val freq = 600.0 + 500.0 * sin(2 * PI * 0.35 * phaserTime)
                    for ((index, stage) in phaserStages.withIndex()) {
                        stage.setNotch(freq * (1.0 + index * 0.7), 2.5)
                    }
                }
                phaserTime += 1.0 / sampleRate
                val idx = (outOffset + i) * 2
                if (quality < 2 || i % 2 == 0) {
                    var v = (out[idx] + out[idx + 1]) * 0.5f
                    for (stage in phaserStages) v = stage.process(v)
                    heldPhaser = v
                }
                mixMonoAt(i, heldPhaser, sPhaser * 0.6f, 0f)
            }
        }
        if (sTelephone > 0.001f || sMegaphone > 0.001f) {
            val amount = maxOf(sTelephone, sMegaphone)
            for (i in 0 until count) {
                val idx = (outOffset + i) * 2
                val mono = (out[idx] + out[idx + 1]) * 0.5f
                var wet = telephoneLp.process(telephoneHp.process(mono))
                if (sMegaphone > 0.001f) {
                    wet = Dsp.drive(wet, sMegaphone * 0.7f)
                }
                out[idx] = out[idx] * (1 - amount) + wet * amount
                out[idx + 1] = out[idx + 1] * (1 - amount) + wet * amount
            }
        }
        if (sWhisper > 0.001f || sGrowl > 0.001f) {
            for (i in 0 until count) {
                val idx = (outOffset + i) * 2
                val mono = (out[idx] + out[idx + 1]) * 0.5f
                val air = whisperHp.process(mono) * sWhisper * 2.2f +
                    mono * sWhisper * 0.12f
                val growl = Dsp.drive(growlLp.process(mono), sGrowl * 0.8f) *
                    sGrowl * 0.7f
                out[idx] += air + growl
                out[idx + 1] += air + growl
            }
        }
        if (sBreathiness > 0.001f) {
            // Same breathiness recipe as offline: voice air plus
            // soft level-following noise, gliding with the slider.
            val attack = breathAttackC
            val release = breathReleaseC
            for (i in 0 until count) {
                val idx = (outOffset + i) * 2
                val mono = (out[idx] + out[idx + 1]) * 0.5f
                val level = abs(mono)
                val coeff = if (level > breathEnv) attack else release
                breathEnv = coeff * breathEnv + (1f - coeff) * level
                breathNoise = breathNoise * 1664525 + 1013904223
                val noise = ((breathNoise ushr 9) / 8388608f) - 1f
                val air = breathHp.process(mono) * 1.6f +
                    noise * breathEnv * 0.55f
                val add = air * sBreathiness
                out[idx] += add
                out[idx + 1] += add
            }
        }
        if (abs(sToneEq) > 0.001f) {
            for (i in 0 until count) {
                val idx = (outOffset + i) * 2
                out[idx] = toneShelfL.process(out[idx])
                out[idx + 1] = toneShelfR.process(out[idx + 1])
            }
        }
        if (sStutter > 0.001f) {
            val slice = (sampleRate * 60.0 / bpm.coerceIn(30.0, 300.0) / 4.0)
                .toInt().coerceAtLeast(256)
            if (slice != stutterSlice) {
                stutterSlice = slice
                stutterPrev = FloatArray(slice * 2)
                stutterCurr = FloatArray(slice * 2)
                stutterPos = 0
                stutterOdd = false
            }
            for (i in 0 until count) {
                val idx = (outOffset + i) * 2
                stutterCurr[stutterPos * 2] = out[idx]
                stutterCurr[stutterPos * 2 + 1] = out[idx + 1]
                if (stutterOdd) {
                    out[idx] = out[idx] * (1 - sStutter) +
                        stutterPrev[stutterPos * 2] * sStutter
                    out[idx + 1] = out[idx + 1] * (1 - sStutter) +
                        stutterPrev[stutterPos * 2 + 1] * sStutter
                }
                stutterPos++
                if (stutterPos >= stutterSlice) {
                    stutterPos = 0
                    val tmp = stutterPrev
                    stutterPrev = stutterCurr
                    stutterCurr = tmp
                    stutterOdd = !stutterOdd
                }
            }
        }
    }
}

private val CLUSTER_PANS =
    floatArrayOf(0f, -0.4f, 0.4f, -0.7f, 0.7f, 0f, 0f)
private val HARMONY_PANS =
    floatArrayOf(0f, -0.5f, 0.5f, 0f, 0f, 0f, 0f)

/**
 * How much vocal load is sounding -> crowded tier (3.37).
 * [layerUnits] = enabled vocal layers sounding at once
 * (1 = one plain vocal track); [gridVoices] = grid/synth
 * voices sounding alongside. Deterministic in the music, so
 * live and export choose the same tier at the same moment.
 * A normal song (one vocal, ordinary grid) stays tier 0:
 * the full chain, sample for sample as before.
 */
object VocalQuality {
    fun forLoad(layerUnits: Int, gridVoices: Int = 0): Int {
        // 3.39: grid voices count sooner (was /64, so a plain
        // recorded voice over a busy grid stayed full-cost
        // tier 0 and the pair missed the phone deadline).
        // Voice alone (gridVoices 0) is unchanged tier-for-tier.
        val units = layerUnits + gridVoices / 24
        return when {
            units <= 1 -> 0
            units <= 2 -> 1
            units <= 3 -> 2
            else -> 3
        }
    }
}

/**
 * Bake the adjusted vocal to stereo audio (effect tail included) using
 * the same live chain she hears while tweaking. The raw [input] is
 * never modified. Used by "Save Vocals This Way": bake a new clip and
 * export the adjusted vocal WAV, original recording kept.
 */
fun bakeAdjustedVocal(
    input: FloatArray,
    preset: VocalPreset,
    params: VocalParams,
    bpm: Double = 140.0,
    sampleRate: Int = SAMPLE_RATE,
    quality: Int = 0
): FloatArray {
    val params = params.sanitizedCopy()
    val safeBpm = if (bpm.isFinite()) bpm.coerceIn(30.0, 300.0) else 140.0
    val processor = LiveVocalProcessor(preset, sampleRate)
    processor.quality = quality
    processor.rawPeak = input.maxOfOrNull {
        if (it.isFinite()) abs(it) else 0f
    } ?: 0f
    val total = input.size + processor.tailSamples(params)
    val out = FloatArray(total * 2)
    val block = 1024
    val inBuf = FloatArray(block)
    var pos = 0
    while (pos < total) {
        val n = minOf(block, total - pos)
        inBuf.fill(0f)
        for (i in 0 until n) {
            val at = pos + i
            if (at in input.indices) {
                val raw = if (params.reverse) input[input.size - 1 - at]
                    else input[at]
                inBuf[i] = if (raw.isFinite()) raw else 0f
            }
        }
        processor.processBlock(inBuf, 0, n, params, safeBpm, out, pos)
        pos += n
    }
    for (i in out.indices) if (!out[i].isFinite()) out[i] = 0f
    return out
}
