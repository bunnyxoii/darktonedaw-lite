package com.bunny.cryptwave.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Finishing tools, all our own DSP: pitch correction (generic name),
 * vocal cleanup, vocoder filterbank, time-stretch keeping pitch,
 * mastering, swing/humanize, fills/rolls, chord stamp, arpeggiator.
 */
object StudioTools {

    // ---------- Pitch detection + correction ----------

    /** Autocorrelation pitch estimate in Hz, or 0 if unvoiced.
     *  3.37: same estimate, a fraction of the cost — norms come
     *  from one prefix-sum pass, each lag is scored once and the
     *  scores are reused for the fundamental search and the
     *  parabolic fit, and nothing is allocated per estimate.
     *  (The old form re-ran the whole autocorrelation three
     *  times in Double every 1024 samples per vocal layer: a
     *  block-sized CPU spike inside the audio thread.) */
    fun estimatePitchHz(frameIn: FloatArray, sampleRateIn: Int): Double {
        val sampleRate = if (sampleRateIn in 4000..384000) sampleRateIn else SAMPLE_RATE
        val n = frameIn.size
        val minLag = sampleRate / 600
        val maxLag = minOf(n - 1, sampleRate / 60)
        if (maxLag <= minLag || n <= 0) return 0.0
        // Cleaned copy + energy prefix sums in reused scratch.
        if (pitchScratch.size < n) pitchScratch = FloatArray(n)
        if (pitchPrefix.size < n + 1) pitchPrefix = DoubleArray(n + 1)
        val frame = pitchScratch
        val prefix = pitchPrefix
        var energy = 0.0
        for (i in 0 until n) {
            val v = cleanSample(frameIn[i])
            frame[i] = v
            energy += v.toDouble() * v
            prefix[i + 1] = energy
        }
        if (energy / n < 1e-6) return 0.0
        if (pitchScores.size < maxLag + 1) {
            pitchScores = DoubleArray(maxLag + 1)
        }
        val scores = pitchScores
        var bestLag = -1
        var bestCorr = 0.0
        for (lag in minLag..maxLag) {
            var corr = 0.0
            val limit = n - lag
            for (i in 0 until limit) {
                corr += frame[i] * frame[i + lag]
            }
            val norm = prefix[limit]
            val score = if (norm > 0) corr / norm else 0.0
            scores[lag] = score
            if (score > bestCorr) { bestCorr = score; bestLag = lag }
        }
        if (bestLag <= 0 || bestCorr < 0.45) return 0.0
        // Earliest lag nearly as good as the best = fundamental,
        // not subharmonic (stored scores, no second pass).
        for (lag in minLag..bestLag) {
            if (scores[lag] > bestCorr * 0.92) { bestLag = lag; break }
        }
        // Parabolic interpolation for cents accuracy.
        val a = scores[maxOf(minLag, bestLag - 1)]
        val b = scores[bestLag]
        val c = scores[minOf(maxLag, bestLag + 1)]
        val denom = a - 2 * b + c
        val shift = if (abs(denom) > 1e-9) 0.5 * (a - c) / denom else 0.0
        val hz = sampleRate / (bestLag + finD(shift, -1.0, 1.0, 0.0))
        return if (hz.isFinite()) hz else 0.0
    }

    // Reused estimator scratch. The estimator runs on audio
    // threads (monitor, preview, song) and offline threads, so
    // scratch is per-thread: no lock, no allocation, no sharing.
    private val pitchScratchTl = ThreadLocal<FloatArray>()
    private val pitchPrefixTl = ThreadLocal<DoubleArray>()
    private val pitchScoresTl = ThreadLocal<DoubleArray>()
    private var pitchScratch: FloatArray
        get() = pitchScratchTl.get() ?: FloatArray(0).also {
            pitchScratchTl.set(it)
        }
        set(v) { pitchScratchTl.set(v) }
    private var pitchPrefix: DoubleArray
        get() = pitchPrefixTl.get() ?: DoubleArray(0).also {
            pitchPrefixTl.set(it)
        }
        set(v) { pitchPrefixTl.set(v) }
    private var pitchScores: DoubleArray
        get() = pitchScoresTl.get() ?: DoubleArray(0).also {
            pitchScoresTl.set(it)
        }
        set(v) { pitchScoresTl.set(v) }

    fun hzToMidi(hz: Double): Double =
        69.0 + 12.0 * (ln(finD(hz, 1.0, 20000.0, 440.0) / 440.0) / ln(2.0))

    /** Nearest scale note (midi float) for a pitch, key root + major/minor. */
    fun nearestScaleMidi(midi: Double, rootPc: Int, minor: Boolean): Double =
        nearestScaleMidi(
            midi, rootPc,
            if (minor) CorrectionScale.MINOR else CorrectionScale.MAJOR
        )

    /** Nearest note of [scale] in the key rooted at [rootPc]. */
    fun nearestScaleMidi(
        midi: Double, rootPc: Int, scale: CorrectionScale
    ): Double {
        val safeMidi = finD(midi, 0.0, 127.0, 60.0)
        val intervals = scale.intervals
        var best = safeMidi.roundToInt().toDouble()
        var bestDist = Double.MAX_VALUE
        for (candidate in (safeMidi.roundToInt() - 6)..(safeMidi.roundToInt() + 6)) {
            val pc = ((candidate - rootPc) % 12 + 12) % 12
            if (pc in intervals) {
                val dist = abs(candidate - safeMidi)
                if (dist < bestDist) { bestDist = dist; best = candidate.toDouble() }
            }
        }
        return best
    }

    /**
     * Pitch correction: analyse in frames, shift each frame toward the
     * nearest scale note by [strength]; [speed] 0 = smooth/natural
     * (correction eases), 1 = hard/robotic (instant). Formant keep is
     * approximated by granular shifting (formants move less than resample).
     * Returns corrected mono audio, same length.
     */
    fun pitchCorrect(
        input: FloatArray, sampleRate: Int, rootPc: Int, minor: Boolean,
        strength: Float, speed: Float
    ): FloatArray = pitchCorrect(
        input, sampleRate, rootPc,
        if (minor) CorrectionScale.MINOR else CorrectionScale.MAJOR,
        strength, speed, formantKeep = true
    )

    /**
     * Pitch correction to a key + scale. [strength] is how far each
     * note snaps toward the scale, [speed] how fast: low = natural,
     * easing in; high = hard-tune robot, instant snap. With
     * [formantKeep] the voice size stays put while the pitch moves;
     * without it the formants travel with the correction (bigger /
     * smaller voice), approximated with tone shaping.
     */
    fun pitchCorrect(
        input: FloatArray, sampleRate: Int, rootPc: Int,
        scale: CorrectionScale,
        strength: Float, speed: Float,
        formantKeep: Boolean = true
    ): FloatArray {
        val strength = if (strength.isFinite()) strength.coerceIn(0f, 1f) else 0f
        val speed = if (speed.isFinite()) speed.coerceIn(0f, 1f) else 0.5f
        val input = FloatArray(input.size) {
            if (input[it].isFinite()) input[it] else 0f
        }
        if (strength <= 0.001f || input.isEmpty()) return input.copyOf()
        val frameSize = 2048
        val hop = 512
        val out = FloatArray(input.size)
        val windowSum = FloatArray(input.size)
        var smoothedShift = 0.0
        val smoothCoeff = 1.0 - speed.coerceIn(0f, 1f) * 0.92
        var start = 0
        while (start < input.size) {
            val frame = FloatArray(frameSize)
            val copyLen = minOf(frameSize, input.size - start)
            System.arraycopy(input, start, frame, 0, copyLen)
            val hz = estimatePitchHz(frame, sampleRate)
            var shiftSemis = 0.0
            if (hz > 0) {
                val midi = hzToMidi(hz)
                val target = nearestScaleMidi(midi, rootPc, scale)
                shiftSemis = (target - midi) * strength
            }
            smoothedShift += (shiftSemis - smoothedShift) * smoothCoeff
            val shifter = PitchShifter(smoothedShift, sampleRate)
            val shifted = FloatArray(frameSize)
            for (i in 0 until frameSize) shifted[i] = shifter.process(frame[i])
            for (i in 0 until copyLen) {
                val w = 0.5 - 0.5 * cos(2 * PI * i / frameSize)
                out[start + i] += (shifted[i] * w).toFloat()
                windowSum[start + i] += w.toFloat()
            }
            start += hop
        }
        for (i in out.indices) {
            if (windowSum[i] > 0.001f) out[i] /= windowSum[i]
        }
        if (!formantKeep && abs(smoothedShift) > 0.01) {
            // Formants travel with the correction: shelf pair in the
            // direction of the final shift (honest approximation).
            val shelf1 = Biquad(sampleRate).apply {
                setPeaking(900.0, 0.7, smoothedShift * 1.6)
            }
            val shelf2 = Biquad(sampleRate).apply {
                setPeaking(2600.0, 0.7, -smoothedShift * 1.2)
            }
            for (i in out.indices) {
                out[i] = shelf2.process(shelf1.process(out[i]))
            }
        }
        return out
    }

    // ---------- Pitch correction starting points ----------

    /** Plain-words pitch correction presets, natural to hard robot. */
    val CORRECTION_PRESET_NAMES: List<String> = listOf(
        "Clean & Natural", "Pop Polish", "Hard Tune Robot",
        "Emo Clean", "Off", "Natural Gentle",
        "Dark Electro Snap", "Robot Voice Snap"
    )

    /**
     * Apply a pitch correction starting point by index. Indices
     * 0..3 keep their old meanings; the rest are new. Key and scale
     * are hers and are never changed by a preset.
     */
    fun applyCorrectionPreset(params: VocalParams, index: Int): Boolean {
        when (index) {
            0 -> { params.correctionStrength = 0.45f
                params.correctionSpeed = 0.25f
                params.correctionFormantKeep = true }
            1 -> { params.correctionStrength = 0.75f
                params.correctionSpeed = 0.55f
                params.correctionFormantKeep = true }
            2 -> { params.correctionStrength = 1f
                params.correctionSpeed = 0.98f
                params.correctionFormantKeep = true }
            3 -> { params.correctionStrength = 0.35f
                params.correctionSpeed = 0.2f
                params.correctionFormantKeep = true }
            4 -> { params.correctionStrength = 0f }
            5 -> { params.correctionStrength = 0.3f
                params.correctionSpeed = 0.1f
                params.correctionFormantKeep = true }
            6 -> { params.correctionStrength = 0.9f
                params.correctionSpeed = 0.85f
                params.correctionFormantKeep = false }
            7 -> { params.correctionStrength = 1f
                params.correctionSpeed = 1f
                params.correctionFormantKeep = false }
            else -> return false
        }
        return true
    }

    // ---------- Vocal cleanup ----------

    /**
     * Cleanup rack on mono audio: hum notch (50+60 Hz), high-pass
     * de-plosive, noise gate, de-esser, breath reducer, click reducer.
     * Amounts 0..1; 0 = stage off.
     */
    fun vocalCleanup(
        input: FloatArray, sampleRate: Int,
        gate: Float, deEss: Float, breath: Float, hum: Float, click: Float
    ): FloatArray {
        var x = input.copyOf()
        if (hum > 0.001f) {
            for (freq in doubleArrayOf(50.0, 60.0, 100.0, 120.0)) {
                val notch = Biquad(sampleRate).apply { setNotch(freq, 22.0) }
                val wet = FloatArray(x.size) { notch.process(x[it]) }
                for (i in x.indices) x[i] = x[i] * (1 - hum) + wet[i] * hum
            }
        }
        // De-plosive high-pass always gentle.
        val hp = Biquad(sampleRate).apply { setHighpass(75.0) }
        for (i in x.indices) x[i] = hp.process(x[i])
        if (click > 0.001f) {
            // Mouth clicks: very short spikes far above local level.
            val out = x.copyOf()
            var local = 0f
            for (i in x.indices) {
                local += (abs(x[i]) - local) * 0.002f
                if (abs(x[i]) > local * 6f + 0.25f) {
                    out[i] = x[i] * (1f - click * 0.85f)
                }
            }
            x = out
        }
        if (gate > 0.001f || breath > 0.001f) {
            val threshold = 0.004f + gate * 0.05f
            val floorGain = 1f - maxOf(gate, breath * 0.7f) * 0.9f
            var env = 0f
            val attack = exp(-1.0 / (0.003 * sampleRate)).toFloat()
            val release = exp(-1.0 / (0.09 * sampleRate)).toFloat()
            for (i in x.indices) {
                val level = abs(x[i])
                env = if (level > env) {
                    attack * env + (1 - attack) * level
                } else {
                    release * env + (1 - release) * level
                }
                val gain = if (env >= threshold) 1f
                else floorGain + (1f - floorGain) * (env / threshold)
                x[i] *= gain
            }
        }
        if (deEss > 0.001f) {
            val band = Biquad(sampleRate).apply { setBandpass(6500.0, 1.1) }
            var env = 0f
            val coeff = exp(-1.0 / (0.004 * sampleRate)).toFloat()
            for (i in x.indices) {
                val sibilant = band.process(x[i])
                env = coeff * env + (1 - coeff) * abs(sibilant)
                val reduction = (env * 14f).coerceIn(0f, 1f) * deEss * 0.95f
                x[i] -= sibilant * reduction
            }
        }
        // Gentle ceiling so cleanup never clips.
        for (i in x.indices) {
            val v = x[i]
            x[i] = if (abs(v) > 0.95f) (0.95f * kotlin.math.tanh(v / 0.95f)).toFloat() else v
        }
        return x
    }

    /** EQ preset curves for vocals. Returns processed mono. */
    fun vocalEqPreset(inputIn: FloatArray, sampleRateIn: Int, preset: String): FloatArray {
        val sampleRate = if (sampleRateIn in 4000..384000) sampleRateIn else SAMPLE_RATE
        val input = FloatArray(inputIn.size) { cleanSample(inputIn[it]) }
        val stages: List<Biquad> = when (preset) {
            "Bright Pop" -> listOf(
                Biquad(sampleRate).apply { setHighpass(90.0) },
                Biquad(sampleRate).apply { setPeaking(300.0, 0.9, -3.0) },
                Biquad(sampleRate).apply { setHighShelf(6000.0, 4.0) }
            )
            "Warm" -> listOf(
                Biquad(sampleRate).apply { setHighpass(70.0) },
                Biquad(sampleRate).apply { setLowShelf(200.0, 2.5) },
                Biquad(sampleRate).apply { setHighShelf(8000.0, -2.5) }
            )
            "Podcast-ish" -> listOf(
                Biquad(sampleRate).apply { setHighpass(80.0) },
                Biquad(sampleRate).apply { setPeaking(250.0, 1.0, -2.0) },
                Biquad(sampleRate).apply { setPeaking(3500.0, 0.8, 2.5) },
                Biquad(sampleRate).apply { setHighShelf(10000.0, 1.5) }
            )
            else -> listOf( // Clean Vocal
                Biquad(sampleRate).apply { setHighpass(85.0) },
                Biquad(sampleRate).apply { setPeaking(300.0, 0.9, -2.5) },
                Biquad(sampleRate).apply { setPeaking(4500.0, 0.8, 1.5) }
            )
        }
        val out = input.copyOf()
        for (stage in stages) for (i in out.indices) out[i] = stage.process(out[i])
        return out
    }

    fun normalize(input: FloatArray, ceiling: Float = 0.95f): FloatArray {
        val safeCeiling = if (ceiling.isFinite()) {
            ceiling.coerceIn(0.01f, 1f)
        } else 0.95f
        val clean = FloatArray(input.size) {
            if (input[it].isFinite()) input[it] else 0f
        }
        val peak = clean.maxOfOrNull { abs(it) } ?: 0f
        if (peak <= 0.0001f) return clean
        val gain = safeCeiling / peak
        return FloatArray(clean.size) { clean[it] * gain }
    }

    // ---------- Vocoder (true filterbank) ----------

    /**
     * 16-band filterbank vocoder: voice (modulator) shapes a saw+noise
     * carrier at [carrierHz]. Sibilance path keeps consonants.
     */
    fun vocoder(
        voiceIn: FloatArray, sampleRateIn: Int, carrierHzIn: Double = 110.0
    ): FloatArray {
        val sampleRate = if (sampleRateIn in 4000..384000) sampleRateIn else SAMPLE_RATE
        val carrierHz = finD(carrierHzIn, 20.0, 2000.0, 110.0)
        val voice = FloatArray(voiceIn.size) { cleanSample(voiceIn[it]) }
        val bands = 16
        val out = FloatArray(voice.size)
        var phase = 0.0
        var noiseState = 987654321
        fun noise(): Float {
            noiseState = noiseState * 1664525 + 1013904223
            return ((noiseState ushr 9) / 8388608f) - 1f
        }
        val carrier = FloatArray(voice.size)
        for (i in voice.indices) {
            phase += carrierHz / sampleRate
            if (phase >= 1.0) phase -= 1.0
            carrier[i] = ((2.0 * phase - 1.0) * 0.8 + noise() * 0.12).toFloat()
        }
        for (band in 0 until bands) {
            val freq = 180.0 * Math.pow(1.32, band.toDouble())
            if (freq > 9000) break
            val analysis = Biquad(sampleRate).apply { setBandpass(freq, 2.2) }
            val synthesis = Biquad(sampleRate).apply { setBandpass(freq, 2.2) }
            var env = 0f
            val coeff = exp(-1.0 / (0.008 * sampleRate)).toFloat()
            for (i in voice.indices) {
                val a = analysis.process(voice[i])
                env = coeff * env + (1 - coeff) * abs(a)
                out[i] += synthesis.process(carrier[i]) * env * 3.2f
            }
        }
        // Sibilance bypass: high-passed voice at low level.
        val hp = Biquad(sampleRate).apply { setHighpass(6500.0) }
        for (i in voice.indices) out[i] += hp.process(voice[i]) * 0.35f
        for (i in out.indices) if (!out[i].isFinite()) out[i] = 0f
        val peak = out.maxOfOrNull { abs(it) } ?: 1f
        if (peak > 0.95f) for (i in out.indices) out[i] *= 0.95f / peak
        return out
    }

    // ---------- Time-stretch keeping pitch (granular OLA) ----------

    /** Stretch mono audio by [ratio] (2 = twice as long), pitch kept. */
    fun timeStretch(input: FloatArray, ratio: Double): FloatArray {
        val ratio = if (ratio.isFinite()) ratio.coerceIn(0.25, 4.0) else 1.0
        val input = FloatArray(input.size) {
            if (input[it].isFinite()) input[it] else 0f
        }
        if (input.isEmpty() || abs(ratio - 1.0) < 0.01) return input.copyOf()
        val grain = 2048
        val hopOut = 512
        val hopIn = hopOut / ratio
        val outLen = (input.size * ratio).toInt() + grain
        val out = FloatArray(outLen)
        val windowSum = FloatArray(outLen)
        var inPos = 0.0
        var outPos = 0
        while (outPos + grain < outLen && inPos.toInt() + grain < input.size + grain) {
            val src = inPos.toInt()
            for (i in 0 until grain) {
                val srcIdx = src + i
                if (srcIdx in input.indices && outPos + i < outLen) {
                    val w = 0.5 - 0.5 * cos(2 * PI * i / grain)
                    out[outPos + i] += (input[srcIdx] * w).toFloat()
                    windowSum[outPos + i] += w.toFloat()
                }
            }
            inPos += hopIn
            outPos += hopOut
            if (src >= input.size) break
        }
        val result = FloatArray(minOf(outLen, (input.size * ratio).toInt() + hopOut))
        for (i in result.indices) {
            result[i] = if (windowSum[i] > 0.001f) out[i] / windowSum[i] else 0f
        }
        return result
    }

    /** Slice points by detected hits (transients), in samples. */
    fun sliceByHits(monoIn: FloatArray, sampleRateIn: Int, maxSlicesIn: Int = 16): List<Int> {
        val mono = FloatArray(monoIn.size) { cleanSample(monoIn[it]) }
        val sampleRate = if (sampleRateIn in 4000..384000) sampleRateIn else SAMPLE_RATE
        val maxSlices = maxSlicesIn.coerceIn(1, 4096)
        val points = mutableListOf(0)
        val hop = maxOf(1, sampleRate / 100)
        var prevEnergy = 0.0
        var lastPoint = -sampleRate / 8
        var i = 0
        while (i + hop < mono.size && points.size < maxSlices) {
            var energy = 0.0
            for (j in i until i + hop) energy += mono[j] * mono[j]
            energy /= hop
            if (energy > prevEnergy * 4.0 + 0.002 && i - lastPoint > sampleRate / 10) {
                points.add(i)
                lastPoint = i
            }
            prevEnergy = prevEnergy * 0.7 + energy * 0.3
            i += hop
        }
        return points
    }

    // ---------- Mastering ----------

    data class MasterResult(val audio: FloatArray, val peakDb: Double, val rmsDb: Double)

    /**
     * Mastering presets on interleaved stereo: EQ tilt + compression +
     * limiter + optional normalize/fade-out. Plain loudness readout.
     */
    fun master(
        stereo: FloatArray, sampleRate: Int, preset: String,
        normalize: Boolean, fadeOut: Boolean
    ): MasterResult {
        val out = FloatArray(stereo.size) {
            if (stereo[it].isFinite()) stereo[it] else 0f
        }
        val (compRatio, threshold, makeup, ceiling) = when (preset) {
            "Club Loud" -> listOf(3.0, -14.0, 4.0, 0.97)
            "Raw Demo" -> listOf(2.0, -12.0, 0.0, 0.95)
            else -> listOf(2.5, -13.0, 2.5, 0.95) // Streaming
        }
        val comp = Compressor(sampleRate).apply {
            ratio = compRatio; thresholdDb = threshold; makeupDb = makeup
            attackMs = 1.0; releaseMs = 110.0
        }
        comp.process(out, 0, out.size / 2)
        if (normalize) {
            val peak = out.maxOfOrNull { abs(it) } ?: 0f
            if (peak > 0.001f) {
                val gain = (ceiling / peak).toFloat()
                for (j in out.indices) out[j] *= gain
            }
        }
        val limiter = Limiter(sampleRate).apply { this.ceiling = ceiling.toFloat() }
        limiter.process(out, 0, out.size / 2)
        if (normalize) {
            val peakAfter = out.maxOfOrNull { abs(it) } ?: 0f
            if (peakAfter > 0.001f && peakAfter < ceiling) {
                val gain = (ceiling / peakAfter).toFloat()
                for (j in out.indices) out[j] *= gain
            }
        }
        if (fadeOut && out.size > sampleRate) {
            val fade = sampleRate * 2
            for (j in 0 until minOf(fade, out.size)) {
                val idx = out.size - 1 - j
                out[idx] *= (j.toFloat() / fade)
            }
        }
        val peak = out.maxOfOrNull { abs(it) } ?: 0f
        var sum = 0.0
        for (v in out) sum += v * v
        val rms = sqrt(sum / maxOf(1, out.size))
        fun db(x: Double) = if (x > 0) 20.0 * (ln(x) / ln(10.0)) else -90.0
        return MasterResult(out, db(peak.toDouble()), db(rms))
    }

    // ---------- Groove / pattern tools ----------

    /**
     * Apply swing + humanize to a pattern's notes in place (deterministic
     * seed so exports match). Swing delays odd 16ths; humanize adds small
     * timing/velocity variation. Returns notes moved.
     */
    fun applyGroove(pattern: Pattern, swing: Float, humanize: Float, seed: Int = 42): Int {
        var state = seed * 2654435761L
        fun rnd(): Double {
            state = state * 6364136223846793005L + 1442695040888963407L
            return ((state ushr 33) % 10000) / 10000.0
        }
        var moved = 0
        for (channel in pattern.channels) {
            for (note in channel.notes) {
                val safeStart = finD(note.startStep, 0.0, 8192.0, 0.0)
                val whole = floor(safeStart).toInt()
                var start = safeStart
                if (whole % 2 == 1) start += finF(swing, 0f, 0.6f, 0f)
                val safeHumanize = finF(humanize, 0f, 1f, 0f)
                if (safeHumanize > 0.001f) {
                    start += (rnd() - 0.5) * 0.24 * safeHumanize
                    note.velocity = finF(
                        (finF(note.velocity, 0f, 1.5f, 0.9f) *
                            (1.0 + (rnd() - 0.5) * 0.5 * safeHumanize)).toFloat(),
                        0.05f, 1.5f, 0.9f
                    )
                }
                if (start != note.startStep) moved++
                note.startStep = finD(start, 0.0, 8192.0, 0.0)
            }
        }
        return moved
    }

    /** Add a drum fill: fast hits on a channel over the last bar. */
    fun addFill(pattern: Pattern, channelIndex: Int, density: Int = 2): Int {
        val channel = pattern.channels.getOrNull(channelIndex) ?: return 0
        val endStep = pattern.lengthSteps.coerceIn(0, 4096)
        val startStep = maxOf(0, endStep - 16)
        var added = 0
        var step = startStep.toDouble()
        while (step < endStep) {
            channel.notes.removeAll { floor(it.startStep).toInt() == floor(step).toInt() &&
                it.midi == channel.instrument.defaultMidi }
            channel.notes.add(
                NoteEvent(step, 0.5, channel.instrument.defaultMidi,
                    0.55f + 0.45f * ((step - startStep) / 16.0).toFloat())
            )
            added++
            step += 1.0 / density.coerceIn(1, 4)
        }
        return added
    }

    /** Turn one block into a roll of [hits] fast repeats. */
    fun makeRoll(pattern: Pattern, channelIndex: Int, step: Int, hits: Int): Int {
        val channel = pattern.channels.getOrNull(channelIndex) ?: return 0
        val original = channel.notes.firstOrNull {
            floor(it.startStep).toInt() == step
        } ?: return 0
        channel.notes.remove(original)
        val n = hits.coerceIn(2, 8)
        for (i in 0 until n) {
            val copy = original.copy()
            copy.startStep = step + i.toDouble() / n
            copy.lengthSteps = 1.0 / n
            copy.velocity = finF(original.velocity, 0f, 1.5f, 0.9f) * (0.7f + 0.3f * i / n)
            channel.notes.add(copy)
        }
        return n
    }

    /** Chord stamp: write a chord (intervals) at a step. */
    fun chordStamp(
        pattern: Pattern, channelIndex: Int, step: Int, rootMidi: Int,
        intervals: List<Int>, velocity: Float = 0.85f
    ): Int {
        val channel = pattern.channels.getOrNull(channelIndex) ?: return 0
        val safeStep = step.coerceIn(0, 4096)
        var written = 0
        for (interval in intervals.take(64)) {
            val midi = (rootMidi.toLong() + interval).coerceIn(0L, 127L).toInt()
            channel.notes.removeAll {
                it.midi == midi && floor(it.startStep).toInt() == safeStep
            }
            channel.notes.add(
                NoteEvent(safeStep.toDouble(), channel.instrument.defaultLengthSteps,
                    midi, finF(velocity, 0f, 1.5f, 0.85f))
            )
            written++
        }
        return written
    }

    val CHORDS: Map<String, List<Int>> = linkedMapOf(
        "Minor (dark)" to listOf(0, 3, 7),
        "Major" to listOf(0, 4, 7),
        "Power chord" to listOf(0, 7, 12),
        "Minor 7" to listOf(0, 3, 7, 10),
        "Diminished (horror)" to listOf(0, 3, 6),
        "Suspended" to listOf(0, 5, 7),
        "Octave stack" to listOf(0, 12, 24)
    )

    /** Arpeggiator: turn held chord notes into a pattern of single notes. */
    fun arpeggiate(
        pattern: Pattern, channelIndex: Int, chordMidis: List<Int>,
        mode: String = "Up", rateSteps: Double = 1.0, octaves: Int = 1
    ): Int {
        val channel = pattern.channels.getOrNull(channelIndex) ?: return 0
        if (chordMidis.isEmpty()) return 0
        val notes = mutableListOf<Int>()
        for (oct in 0 until octaves.coerceIn(1, 3)) {
            for (midi in chordMidis.take(64).sorted()) {
                notes.add((midi.toLong() + oct * 12).coerceIn(0L, 127L).toInt())
            }
        }
        val sequence = when (mode) {
            "Down" -> notes.reversed()
            "Up-Down" -> notes + notes.reversed().drop(1).dropLast(1)
            "Random" -> notes.shuffled(kotlin.random.Random(7))
            else -> notes
        }
        val safeRate = finD(rateSteps, 0.25, 16.0, 1.0)
        val endStep = pattern.lengthSteps.coerceIn(0, 4096)
        var written = 0
        var step = 0.0
        var index = 0
        while (step < endStep && written < 100000) {
            val midi = sequence[index % sequence.size].coerceIn(0, 127)
            channel.notes.add(NoteEvent(step, safeRate, midi, 0.85f))
            written++
            step += safeRate
            index++
        }
        return written
    }

    /** Velocity paint: set velocities across a step range (ramp or flat). */
    fun velocityPaint(
        pattern: Pattern, channelIndex: Int, fromStep: Int, toStep: Int,
        fromVel: Float, toVel: Float
    ): Int {
        val channel = pattern.channels.getOrNull(channelIndex) ?: return 0
        var painted = 0
        for (note in channel.notes) {
            val step = floor(note.startStep).toInt()
            if (step in fromStep..toStep) {
                val t = if (toStep > fromStep) {
                    (step - fromStep).toDouble() / (toStep - fromStep)
                } else 0.0
                val a = finF(fromVel, 0f, 1.5f, 0.85f)
                val b = finF(toVel, 0f, 1.5f, 0.85f)
                note.velocity = finF((a + (b - a) * t).toFloat(), 0.05f, 1.5f, 0.85f)
                painted++
            }
        }
        return painted
    }
}
