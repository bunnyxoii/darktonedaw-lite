package com.bunny.darktonedawlite.engine

import kotlin.math.abs
import kotlin.math.exp

/**
 * Vocal processing chains, built from scratch.
 *
 * Classic Hellektro recipe (our implementation of the classic pitch-cluster
 * technique): HP 120 Hz -> hard compression -> pitch cluster
 * (dry 100%, -1 st 60% pan -0.4 predelay 7 ms, +1 st 60% pan +0.4 predelay
 * 13 ms, -2 st 50% pan -0.7 predelay 19 ms, +2 st 50% pan +0.7 predelay 0)
 * -> chorus -> parallel saturation grit -> LP 9.5 kHz -> compression ->
 * dotted-8th delay + dark reverb sends. The copies 1-2 semitones apart comb
 * against each other: that metallic monstrous-voice interference IS the sound.
 * Best fed with a forced whisper, not a scream.
 */
object VocalChain {

    fun paramsFor(preset: VocalPreset): VocalParams = when (preset) {
        VocalPreset.CLASSIC_HELLEKTRO -> VocalParams(cluster = 0.85f, grit = 0.30f, metal = 0.15f, space = 0.45f, monster = 0.25f, words = 0.35f)
        VocalPreset.MODERN_AGGROTECH -> VocalParams(cluster = 0.90f, grit = 0.75f, metal = 0.55f, space = 0.40f, monster = 0.60f, words = 0.30f)
        VocalPreset.DARK_WHISPER -> VocalParams(cluster = 0.55f, grit = 0.45f, metal = 0.20f, space = 0.65f, monster = 0.45f, words = 0.25f)
        VocalPreset.EBM_SHOUT -> VocalParams(cluster = 0.35f, grit = 0.35f, metal = 0.10f, space = 0.25f, monster = 0.10f, words = 0.60f)
        VocalPreset.GOTH_CATHEDRAL -> VocalParams(cluster = 0.25f, grit = 0.10f, metal = 0.0f, space = 0.85f, monster = 0.15f, words = 0.55f)
        // Clean doubled melodic vocal: micro-pitch unison, clear words, dotted delay + hall.
        VocalPreset.FUTUREPOP -> VocalParams(cluster = 0.50f, grit = 0.05f, metal = 0.0f, space = 0.55f, monster = 0.0f, words = 0.85f)
        // Intimate clean: serial compression feel, micro-shift, ducked space.
        VocalPreset.EMO_CLEAN -> VocalParams(cluster = 0.30f, grit = 0.10f, metal = 0.0f, space = 0.50f, monster = 0.0f, words = 0.80f)
        // Screamed verse: hard comp, saturation, fake-low layer, parallel grit.
        VocalPreset.EMO_METAL_SCREAM -> VocalParams(cluster = 0.50f, grit = 0.65f, metal = 0.30f, space = 0.35f, monster = 0.50f, words = 0.45f)
        // Robot Voice: ring-mod + bitcrush heavy. NOT a vocoder (no filterbank);
        // it is honestly a ring-modulated, crushed voice.
        VocalPreset.ROBOT -> VocalParams(cluster = 0.25f, grit = 0.35f, metal = 0.95f, space = 0.20f, monster = 0.20f, words = 0.30f)
        // Harmonizer choir: +4/+7/+12 st copies low under the dry voice + big reverb.
        VocalPreset.CHOIR -> VocalParams(cluster = 0.80f, grit = 0.0f, metal = 0.0f, space = 0.80f, monster = 0.0f, words = 0.60f)
        VocalPreset.CLEAN -> VocalParams(cluster = 0.0f, grit = 0.05f, metal = 0.0f, space = 0.30f, monster = 0.0f, words = 0.25f)
    }

    private class Config(
        val hpHz: Double,
        val compRatio: Double,
        val compThresholdDb: Double,
        val clusterScale: Double,     // multiplies the +/-1, +/-2 st offsets (EBM = micro-pitch)
        val baseShiftSt: Double,      // whole-voice shift incl. dry (dark whisper)
        val extraLayerSt: Double,     // fixed extra layer, 0 = none
        val extraLayerGain: Float,
        val chorusMix: Float,
        val lpHz: Double,
        val delayBeats: Double,
        val delayFeedback: Float,
        val reverbRoom: Float,
        val gateFloor: Float,
        val ringHz: Double = 90.0,
        val metalScale: Float = 0.45f,
        val crushBits: Int = 9,
        val crushHold: Int = 2,
        val harmony: Boolean = false   // CHOIR: +4/+7/+12 st copies instead of cluster
    )

    private fun configFor(preset: VocalPreset): Config = when (preset) {
        VocalPreset.CLASSIC_HELLEKTRO -> Config(120.0, 8.0, -20.0, 1.0, 0.0, 0.0, 0f, 0.35f, 9500.0, 0.75, 0.34f, 0.82f, 0.30f)
        VocalPreset.MODERN_AGGROTECH -> Config(100.0, 10.0, -22.0, 1.0, 0.0, -7.0, 0.28f, 0.30f, 9000.0, 0.75, 0.36f, 0.80f, 0.25f)
        VocalPreset.DARK_WHISPER -> Config(110.0, 10.0, -24.0, 0.8, -2.0, 0.0, 0f, 0.30f, 8500.0, 0.75, 0.40f, 0.90f, 0.20f)
        VocalPreset.EBM_SHOUT -> Config(100.0, 6.0, -18.0, 0.08, 0.0, 0.0, 0f, 0.18f, 10000.0, 0.25, 0.22f, 0.55f, 0.40f) // slapback-ish
        VocalPreset.GOTH_CATHEDRAL -> Config(85.0, 4.0, -16.0, 0.5, 0.0, -12.0, 0.12f, 0.40f, 10500.0, 1.0, 0.42f, 0.95f, 0.50f)
        // Micro-pitch unison double (clusterScale 0.07 = ~7 cents), bright, hall + dotted delay.
        VocalPreset.FUTUREPOP -> Config(90.0, 6.0, -18.0, 0.07, 0.0, 0.0, 0f, 0.30f, 12000.0, 0.75, 0.32f, 0.85f, 0.55f)
        VocalPreset.EMO_CLEAN -> Config(90.0, 6.0, -20.0, 0.05, 0.0, 0.0, 0f, 0.22f, 11500.0, 0.75, 0.30f, 0.80f, 0.45f)
        // Fake-low -7 st layer under the scream, darker top, tighter space.
        VocalPreset.EMO_METAL_SCREAM -> Config(100.0, 6.0, -18.0, 0.6, 0.0, -7.0, 0.22f, 0.20f, 9000.0, 0.5, 0.26f, 0.70f, 0.30f)
        // Ring carrier in the android range, coarse crush, band-limited top.
        VocalPreset.ROBOT -> Config(150.0, 8.0, -20.0, 0.5, 0.0, 0.0, 0f, 0.10f, 6500.0, 0.5, 0.20f, 0.60f, 0.35f,
            ringHz = 180.0, metalScale = 0.95f, crushBits = 6, crushHold = 4)
        VocalPreset.CHOIR -> Config(90.0, 4.0, -16.0, 1.0, 0.0, 0.0, 0f, 0.35f, 10500.0, 1.0, 0.38f, 0.95f, 0.50f,
            harmony = true)
        VocalPreset.CLEAN -> Config(90.0, 4.0, -16.0, 1.0, 0.0, 0.0, 0f, 0.16f, 12000.0, 0.75, 0.28f, 0.78f, 0.60f)
    }

    fun process(input: FloatArray, sampleRate: Int, preset: VocalPreset): FloatArray =
        process(input, sampleRate, preset, paramsFor(preset))

    /**
     * Process mono vocal audio to interleaved stereo.
     * Output is longer than the input by a reverb/delay tail (~2 s).
     */
    fun process(
        input: FloatArray,
        sampleRate: Int,
        preset: VocalPreset,
        params: VocalParams,
        bpm: Double = 140.0
    ): FloatArray {
        val cfg = configFor(preset)
        val cluster = params.cluster.coerceIn(0f, 1f)
        val grit = params.grit.coerceIn(0f, 1f)
        val metal = params.metal.coerceIn(0f, 1f)
        val space = params.space.coerceIn(0f, 1f)
        val monster = params.monster.coerceIn(0f, 1f)
        val words = params.words.coerceIn(0f, 1f)

        val tail = (sampleRate * (0.6 + 1.8 * space)).toInt()
        val total = input.size + tail
        val out = FloatArray(total * 2)
        val chorusBus = FloatArray(total * 2)
        val delayBus = FloatArray(total * 2)
        val reverbBus = FloatArray(total * 2)

        val hp = Biquad(sampleRate).apply { setHighpass(cfg.hpHz) }
        val mudCut = Biquad(sampleRate).apply { setBandpass(300.0, 0.8) } // subtracted lightly
        val comp1 = Compressor(sampleRate).apply {
            ratio = cfg.compRatio; thresholdDb = cfg.compThresholdDb
            attackMs = 4.0; releaseMs = 110.0; makeupDb = 5.0
        }
        val comp2 = Compressor(sampleRate).apply {
            ratio = 4.0; thresholdDb = -14.0; attackMs = 3.0; releaseMs = 140.0; makeupDb = 2.0
        }
        val lpL = Biquad(sampleRate).apply { setLowpass(cfg.lpHz) }
        val lpR = Biquad(sampleRate).apply { setLowpass(cfg.lpHz) }

        // Pitch cluster voices: semitones, gain, pan, predelay ms.
        data class VoiceSpec(val st: Double, val gain: Float, val pan: Float, val predelayMs: Double)
        val specs = ArrayList<VoiceSpec>()
        // Dry (or base-shifted) centre voice.
        specs.add(VoiceSpec(cfg.baseShiftSt, 1.0f, 0f, 0.0))
        if (cluster > 0.01f && cfg.harmony) {
            // Harmonizer choir: major third, fifth and octave copies, low.
            specs.add(VoiceSpec(cfg.baseShiftSt + 4.0, 0.38f * cluster, -0.5f, 5.0))
            specs.add(VoiceSpec(cfg.baseShiftSt + 7.0, 0.38f * cluster, 0.5f, 11.0))
            specs.add(VoiceSpec(cfg.baseShiftSt + 12.0, 0.26f * cluster, 0f, 17.0))
            specs.add(VoiceSpec(cfg.baseShiftSt - 12.0, 0.18f * cluster, 0f, 9.0))
        } else if (cluster > 0.01f) {
            val lowBoost = 1f + monster * 0.5f   // monster fattens the low copies
            specs.add(VoiceSpec(cfg.baseShiftSt - 1.0 * cfg.clusterScale, 0.60f * cluster * lowBoost, -0.4f, 7.0))
            specs.add(VoiceSpec(cfg.baseShiftSt + 1.0 * cfg.clusterScale, 0.60f * cluster, 0.4f, 13.0))
            specs.add(VoiceSpec(cfg.baseShiftSt - 2.0 * cfg.clusterScale, 0.50f * cluster * lowBoost, -0.7f, 19.0))
            specs.add(VoiceSpec(cfg.baseShiftSt + 2.0 * cfg.clusterScale, 0.50f * cluster, 0.7f, 0.0))
        }
        if (monster > 0.01f) {
            specs.add(VoiceSpec(cfg.baseShiftSt - 12.0, 0.45f * monster, 0f, 4.0))
        }
        if (cfg.extraLayerGain > 0f) {
            specs.add(VoiceSpec(cfg.baseShiftSt + cfg.extraLayerSt, cfg.extraLayerGain, 0f, 9.0))
        }

        val shifters = specs.map { s ->
            if (abs(s.st) < 0.001) null else PitchShifter(s.st, sampleRate)
        }
        val predelays = specs.map { s ->
            DelayLine(sampleRate / 10).apply {
                delaySamples = (s.predelayMs * sampleRate / 1000.0).toInt()
            }
        }
        val panTmp = FloatArray(2)
        val gainsL = FloatArray(specs.size)
        val gainsR = FloatArray(specs.size)
        for (i in specs.indices) {
            Dsp.panGains(specs[i].pan, panTmp)
            gainsL[i] = specs[i].gain * panTmp[0] * 1.4142f
            gainsR[i] = specs[i].gain * panTmp[1] * 1.4142f
        }
        // Keep the summed cluster from exploding before the second compressor.
        val clusterNorm = 1f / (1f + cluster * 0.9f + monster * 0.3f)

        val ring = RingMod(sampleRate).apply { carrierHz = cfg.ringHz }
        val crush = Bitcrush().apply { bits = cfg.crushBits; holdSamples = cfg.crushHold }
        val gritLpL = OnePole(sampleRate).apply { setCutoff(6500.0) }
        val gritLpR = OnePole(sampleRate).apply { setCutoff(6500.0) }

        // Gentle downward expander so room noise between phrases drops away
        // without chopping quiet whispers.
        var gateEnv = 0.0
        val gateAttack = exp(-1.0 / (0.005 * sampleRate))
        val gateRelease = exp(-1.0 / (0.120 * sampleRate))

        for (i in 0 until total) {
            var x = if (i < input.size) input[i] else 0f
            x = hp.process(x)
            x -= mudCut.process(x) * 0.25f
            val level = abs(x).toDouble()
            val gc = if (level > gateEnv) gateAttack else gateRelease
            gateEnv = gc * gateEnv + (1.0 - gc) * level
            val gateGain = if (gateEnv > 0.004) 1f
                else cfg.gateFloor + (1f - cfg.gateFloor) * (gateEnv / 0.004).toFloat()
            x = comp1.processMono(x * gateGain)

            var l = 0f
            var r = 0f
            for (v in specs.indices) {
                val shifted = shifters[v]?.process(x) ?: x
                val delayed = predelays[v].process(shifted)
                l += delayed * gainsL[v]
                r += delayed * gainsR[v]
            }
            l *= clusterNorm
            r *= clusterNorm
            // Words: clean dry layer blended back so lyrics stay understandable.
            if (words > 0.01f) {
                val dry = x * words * 0.5f
                l += dry
                r += dry
            }

            // Parallel grit: saturated copy blended under the cluster.
            if (grit > 0.01f) {
                val mixAmt = grit * 0.55f
                l += gritLpL.process(Dsp.drive(l, 0.35f + grit * 0.6f)) * mixAmt
                r += gritLpR.process(Dsp.drive(r, 0.35f + grit * 0.6f)) * mixAmt
            }
            // Metal: ring-mod + bitcrush layers.
            if (metal > 0.01f) {
                val mono = (l + r) * 0.5f
                val ringed = ring.process(mono)
                val crushed = crush.process(mono)
                val metalSig = ringed * 0.7f + crushed * 0.5f
                l += metalSig * metal * cfg.metalScale
                r -= metalSig * metal * cfg.metalScale   // opposite phase = wider, more android
            }

            l = lpL.process(l)
            r = lpR.process(r)

            val idx = i * 2
            out[idx] = l
            out[idx + 1] = r
            chorusBus[idx] = l
            chorusBus[idx + 1] = r
            delayBus[idx] = l * space
            delayBus[idx + 1] = r * space
            reverbBus[idx] = l * space
            reverbBus[idx + 1] = r * space
        }

        // Chorus after the cluster, then tempo delay + dark reverb sends.
        Chorus(sampleRate).apply { rateHz = 0.7; depthMs = 7.0 }
            .processSend(chorusBus, out, 0, total, cfg.chorusMix)
        TempoDelay(sampleRate).apply {
            this.bpm = bpm; beats = cfg.delayBeats; feedback = cfg.delayFeedback
        }.processSend(delayBus, out, 0, total, 0.55f)
        SchroederReverb(sampleRate).apply {
            roomSize = cfg.reverbRoom; damping = 0.55f
        }.processSend(reverbBus, out, 0, total, 0.85f)

        comp2.process(out, 0, total)
        Limiter(sampleRate).apply { ceiling = 0.97f }.process(out, 0, total)
        return out
    }
}
