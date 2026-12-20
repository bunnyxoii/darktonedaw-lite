package com.bunny.darktonedawlite.engine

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

    // Cross-share (Dec 20): NaN input/knobs never poison a tool.
    private fun clean(input: FloatArray): FloatArray =
        FloatArray(input.size) { cleanSample(input[it]) }
    private fun amt(v: Float, fallback: Float = 0f): Float =
        finiteOr(v, fallback).coerceIn(0f, 1f)

    // ---------- Pitch detection + correction ----------

    /** Autocorrelation pitch estimate in Hz, or 0 if unvoiced. */
    fun estimatePitchHz(frameIn: FloatArray, sampleRate: Int): Double {
        val frame = clean(frameIn)
        val rate = safeSampleRate(sampleRate)
        val minLag = rate / 600
        val maxLag = minOf(frame.size - 1, rate / 60)
        if (maxLag <= minLag) return 0.0
        var energy = 0.0
        for (v in frame) energy += v * v
        if (energy / frame.size < 1e-6) return 0.0
        var bestLag = -1
        var bestCorr = 0.0
        for (lag in minLag..maxLag) {
            var corr = 0.0
            var norm = 0.0
            for (i in 0 until frame.size - lag) {
                corr += frame[i] * frame[i + lag]
                norm += frame[i] * frame[i]
            }
            val score = if (norm > 0) corr / norm else 0.0
            if (score > bestCorr) { bestCorr = score; bestLag = lag }
        }
        if (bestLag <= 0 || bestCorr < 0.45) return 0.0
        // Earliest lag nearly as good as the best = fundamental, not subharmonic.
        for (lag in minLag..bestLag) {
            var corr = 0.0; var norm = 0.0
            for (i in 0 until frame.size - lag) {
                corr += frame[i] * frame[i + lag]
                norm += frame[i] * frame[i]
            }
            val score = if (norm > 0) corr / norm else 0.0
            if (score > bestCorr * 0.98) { bestLag = lag; break }
        }
        // Parabolic interpolation for cents accuracy.
        fun corrAt(lag: Int): Double {
            var c = 0.0; var n = 0.0
            for (i in 0 until frame.size - lag) {
                c += frame[i] * frame[i + lag]; n += frame[i] * frame[i]
            }
            return if (n > 0) c / n else 0.0
        }
        val a = corrAt(maxOf(minLag, bestLag - 1))
        val b = corrAt(bestLag)
        val c = corrAt(minOf(maxLag, bestLag + 1))
        val denom = a - 2 * b + c
        val shift = if (abs(denom) > 1e-9) 0.5 * (a - c) / denom else 0.0
        return rate / (bestLag + finiteOr(shift, 0.0).coerceIn(-1.0, 1.0))
    }

    fun hzToMidi(hz: Double): Double =
        69.0 + 12.0 * (ln(finiteOr(hz, 440.0).coerceIn(1.0, 20000.0) /
            440.0) / ln(2.0))

    /** Nearest scale note (midi float) for a pitch, key root + major/minor. */
    fun nearestScaleMidi(midiIn: Double, rootPc: Int, minor: Boolean): Double {
        val midi = finiteOr(midiIn, 69.0).coerceIn(0.0, 127.0)
        val root = ((rootPc % 12) + 12) % 12
        val scale = if (minor) intArrayOf(0, 2, 3, 5, 7, 8, 10)
        else intArrayOf(0, 2, 4, 5, 7, 9, 11)
        var best = midi.roundToInt().toDouble()
        var bestDist = Double.MAX_VALUE
        for (candidate in (midi.roundToInt() - 6)..(midi.roundToInt() + 6)) {
            val pc = ((candidate - root) % 12 + 12) % 12
            if (pc in scale) {
                val dist = abs(candidate - midi)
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
        strength: Float, speed: Float, keepFormant: Boolean = false
    ): FloatArray {
        val src = clean(input)
        val rate = safeSampleRate(sampleRate)
        val strengthAmt = amt(strength)
        if (strengthAmt <= 0.001f || src.isEmpty()) return src
        val frameSize = 2048
        val hop = 512
        val out = FloatArray(src.size)
        var smoothedShift = 0.0
        val smoothCoeff = 1.0 - amt(speed, 0.5f) * 0.92
        // One continuous shifter: the note glides/snaps without the
        // phase restarting every frame.
        val shifter = PitchShifter(0.0, rate)
        val shelf1 = Biquad(rate)
        val shelf2 = Biquad(rate)
        var lastShelfShift = Double.NaN
        var start = 0
        while (start < src.size) {
            val frame = FloatArray(frameSize)
            val copyLen = minOf(frameSize, src.size - start)
            System.arraycopy(src, start, frame, 0, copyLen)
            val hz = estimatePitchHz(frame, rate)
            var shiftSemis = 0.0
            if (hz > 0) {
                val midi = hzToMidi(hz)
                val target = nearestScaleMidi(midi, rootPc, minor)
                shiftSemis = (target - midi) * strengthAmt
            }
            if (!smoothedShift.isFinite()) smoothedShift = 0.0
            smoothedShift += (finiteOr(shiftSemis, 0.0) -
                smoothedShift) * smoothCoeff
            shifter.semitones = smoothedShift
            if (keepFormant &&
                (lastShelfShift.isNaN() ||
                    abs(smoothedShift - lastShelfShift) > 0.01)) {
                // Keep voice size: shelf pair opposite the tuning
                // shift, so the throat size stays put while the
                // note snaps to the scale (honest approximation).
                shelf1.setPeaking(900.0, 0.7, -smoothedShift * 1.6)
                shelf2.setPeaking(2600.0, 0.7, smoothedShift * 1.2)
                lastShelfShift = smoothedShift
            }
            val n = minOf(hop, src.size - start)
            for (i in 0 until n) {
                var v = shifter.process(src[start + i])
                if (keepFormant && abs(smoothedShift) > 0.01) {
                    v = shelf2.process(shelf1.process(v))
                }
                out[start + i] = cleanSample(v)
            }
            start += hop
        }
        return out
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
        val rate = safeSampleRate(sampleRate)
        val gateAmt = amt(gate); val deEssAmt = amt(deEss)
        val breathAmt = amt(breath); val humAmt = amt(hum)
        val clickAmt = amt(click)
        var x = clean(input)
        if (humAmt > 0.001f) {
            for (freq in doubleArrayOf(50.0, 60.0, 100.0, 120.0)) {
                val notch = Biquad(rate).apply { setNotch(freq, 22.0) }
                val wet = FloatArray(x.size) { notch.process(x[it]) }
                for (i in x.indices) {
                    x[i] = cleanSample(x[i] * (1 - humAmt) + wet[i] * humAmt)
                }
            }
        }
        // De-plosive high-pass always gentle.
        val hp = Biquad(rate).apply { setHighpass(75.0) }
        for (i in x.indices) x[i] = hp.process(x[i])
        if (clickAmt > 0.001f) {
            // Mouth clicks: very short spikes far above local level.
            val out = x.copyOf()
            var local = 0f
            for (i in x.indices) {
                local += (abs(x[i]) - local) * 0.002f
                if (abs(x[i]) > local * 6f + 0.25f) {
                    out[i] = cleanSample(x[i] * (1f - clickAmt * 0.85f))
                }
            }
            x = out
        }
        if (gateAmt > 0.001f || breathAmt > 0.001f) {
            val threshold = 0.004f + gateAmt * 0.05f
            val floorGain = 1f - maxOf(gateAmt, breathAmt * 0.7f) * 0.9f
            var env = 0f
            val attack = exp(-1.0 / (0.003 * rate)).toFloat()
            val release = exp(-1.0 / (0.09 * rate)).toFloat()
            for (i in x.indices) {
                val level = abs(cleanSample(x[i]))
                if (!env.isFinite()) env = 0f
                env = if (level > env) {
                    attack * env + (1 - attack) * level
                } else {
                    release * env + (1 - release) * level
                }
                val gain = if (env >= threshold) 1f
                else floorGain + (1f - floorGain) * (env / threshold)
                x[i] = cleanSample(x[i] * gain)
            }
        }
        if (deEssAmt > 0.001f) {
            val band = Biquad(rate).apply { setBandpass(6500.0, 1.1) }
            var env = 0f
            val coeff = exp(-1.0 / (0.004 * rate)).toFloat()
            for (i in x.indices) {
                val sibilant = band.process(x[i])
                env = coeff * env + (1 - coeff) * abs(sibilant)
                val reduction = (finiteOr(env, 0f) * 14f).coerceIn(0f, 1f) * deEssAmt * 0.95f
                x[i] = cleanSample(x[i] - sibilant * reduction)
            }
        }
        // Gentle ceiling so cleanup never clips.
        for (i in x.indices) {
            val v = cleanSample(x[i])
            x[i] = if (abs(v) > 0.95f) {
                (0.95f * kotlin.math.tanh(v / 0.95f)).toFloat()
            } else v
        }
        return x
    }

    /** EQ preset curves for vocals. Returns processed mono. */
    fun vocalEqPreset(input: FloatArray, sampleRateIn: Int, preset: String): FloatArray {
        val sampleRate = safeSampleRate(sampleRateIn)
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
        val out = clean(input)
        for (stage in stages) {
            for (i in out.indices) out[i] = cleanSample(stage.process(out[i]))
        }
        return out
    }

    fun normalize(input: FloatArray, ceiling: Float = 0.95f): FloatArray {
        val cleaned = clean(input)
        val peak = cleaned.maxOfOrNull { abs(it) } ?: 0f
        if (peak <= 0.0001f) return cleaned
        val safeCeiling = finiteOr(ceiling, 0.95f).coerceIn(0.01f, 2f)
        val gain = safeCeiling / peak
        return FloatArray(cleaned.size) { cleanSample(cleaned[it] * gain) }
    }

    // ---------- Vocoder (true filterbank) ----------

    /**
     * 16-band filterbank vocoder: voice (modulator) shapes a saw+noise
     * carrier at [carrierHz]. Sibilance path keeps consonants.
     */
    fun vocoder(
        voice: FloatArray, sampleRate: Int, carrierHz: Double = 110.0
    ): FloatArray {
        val src = clean(voice)
        val rate = safeSampleRate(sampleRate)
        val carrierHzSafe = finiteOr(carrierHz, 110.0).coerceIn(20.0, 1000.0)
        val bands = 16
        val out = FloatArray(src.size)
        var phase = 0.0
        var noiseState = 987654321
        fun noise(): Float {
            noiseState = noiseState * 1664525 + 1013904223
            return ((noiseState ushr 9) / 8388608f) - 1f
        }
        val carrier = FloatArray(src.size)
        for (i in src.indices) {
            phase += carrierHzSafe / rate
            if (phase >= 1.0) phase -= 1.0
            carrier[i] = ((2.0 * phase - 1.0) * 0.8 + noise() * 0.12).toFloat()
        }
        for (band in 0 until bands) {
            val freq = 180.0 * Math.pow(1.32, band.toDouble())
            if (freq > 9000) break
            val analysis = Biquad(rate).apply { setBandpass(freq, 2.2) }
            val synthesis = Biquad(rate).apply { setBandpass(freq, 2.2) }
            var env = 0f
            val coeff = exp(-1.0 / (0.008 * rate)).toFloat()
            for (i in src.indices) {
                val a = analysis.process(src[i])
                if (!env.isFinite()) env = 0f
                env = coeff * env + (1 - coeff) * abs(a)
                out[i] = cleanSample(out[i] +
                    synthesis.process(carrier[i]) * env * 3.2f)
            }
        }
        // Sibilance bypass: high-passed voice at low level.
        val hp = Biquad(rate).apply { setHighpass(6500.0) }
        for (i in src.indices) {
            out[i] = cleanSample(out[i] + hp.process(src[i]) * 0.35f)
        }
        val peak = out.maxOfOrNull { abs(it) } ?: 1f
        if (peak.isFinite() && peak > 0.95f) {
            for (i in out.indices) out[i] = cleanSample(out[i] * 0.95f / peak)
        }
        return out
    }

    // ---------- Time-stretch keeping pitch (granular OLA) ----------

    /** Stretch mono audio by [ratio] (2 = twice as long), pitch kept. */
    fun timeStretch(input: FloatArray, ratio: Double): FloatArray {
        val cleanRatio = if (ratio.isFinite()) ratio.coerceIn(0.1, 8.0) else 1.0
        val cleanInput = FloatArray(input.size) {
            if (input[it].isFinite()) input[it] else 0f
        }
        if (cleanInput.isEmpty() || abs(cleanRatio - 1.0) < 0.01) {
            return cleanInput
        }
        @Suppress("NAME_SHADOWING") val ratio = cleanRatio
        @Suppress("NAME_SHADOWING") val input = cleanInput
        val grain = 2048
        val hopOut = 512
        val hopIn = hopOut / ratio
        val outLen = ((input.size * ratio).toLong() + grain)
            .coerceAtMost(64_000_000L).toInt()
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
        val result = FloatArray(minOf(outLen.toLong(),
            (input.size * ratio).toLong() + hopOut).toInt())
        for (i in result.indices) {
            result[i] = if (windowSum[i] > 0.001f) {
                cleanSample(out[i] / windowSum[i])
            } else 0f
        }
        return result
    }

    /** Slice points by detected hits (transients), in samples. */
    fun sliceByHits(monoIn: FloatArray, sampleRate: Int, maxSlices: Int = 16): List<Int> {
        val mono = clean(monoIn)
        val rate = safeSampleRate(sampleRate)
        val cap = maxSlices.coerceIn(1, 1024)
        val points = mutableListOf(0)
        val hop = maxOf(1, rate / 100)
        var prevEnergy = 0.0
        var lastPoint = -rate / 8
        var i = 0
        while (i + hop < mono.size && points.size < cap) {
            var energy = 0.0
            for (j in i until i + hop) energy += mono[j] * mono[j]
            energy /= hop
            if (!energy.isFinite()) energy = 0.0
            if (energy > prevEnergy * 4.0 + 0.002 && i - lastPoint > rate / 10) {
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
        val rate = safeSampleRate(sampleRate)
        val out = clean(stereo)
        val (compRatio, threshold, makeup, ceiling) = when (preset) {
            "Club Loud" -> listOf(3.0, -14.0, 4.0, 0.97)
            "Raw Demo" -> listOf(2.0, -12.0, 0.0, 0.95)
            else -> listOf(2.5, -13.0, 2.5, 0.95) // Streaming
        }
        val comp = Compressor(rate).apply {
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
        val limiter = Limiter(rate).apply { this.ceiling = ceiling.toFloat() }
        limiter.process(out, 0, out.size / 2)
        if (normalize) {
            val peakAfter = out.maxOfOrNull { abs(it) } ?: 0f
            if (peakAfter > 0.001f && peakAfter < ceiling) {
                val gain = (ceiling / peakAfter).toFloat()
                for (j in out.indices) out[j] *= gain
            }
        }
        if (fadeOut && out.size > rate) {
            val fade = rate * 2
            for (j in 0 until minOf(fade, out.size)) {
                val idx = out.size - 1 - j
                out[idx] *= (j.toFloat() / fade)
            }
        }
        for (i in out.indices) out[i] = cleanSample(out[i])
        val peak = out.maxOfOrNull { abs(it) } ?: 0f
        var sum = 0.0
        for (v in out) sum += v * v
        val rms = sqrt(sum / maxOf(1, out.size))
        fun db(x: Double) = if (x.isFinite() && x > 0) {
            (20.0 * (ln(x) / ln(10.0))).coerceIn(-90.0, 24.0)
        } else -90.0
        return MasterResult(out, db(peak.toDouble()), db(rms))
    }

    // ---------- Groove / pattern tools ----------

    /**
     * Apply swing + humanize to a pattern's notes in place (deterministic
     * seed so exports match). Swing delays odd 16ths; humanize adds small
     * timing/velocity variation. Returns notes moved.
     */
    fun applyGroove(pattern: Pattern, swingIn: Float, humanizeIn: Float, seed: Int = 42): Int {
        val swing = finiteOr(swingIn, 0f).coerceIn(0f, 0.6f)
        val humanize = amt(humanizeIn)
        var state = seed * 2654435761L
        fun rnd(): Double {
            state = state * 6364136223846793005L + 1442695040888963407L
            return ((state ushr 33) % 10000) / 10000.0
        }
        var moved = 0
        for (channel in pattern.channels) {
            for (note in channel.notes) {
                if (!note.startStep.isFinite()) continue
                val whole = floor(note.startStep).toInt()
                var start = note.startStep
                if (whole % 2 == 1) start += swing
                if (humanize > 0.001f) {
                    start += (rnd() - 0.5) * 0.24 * humanize
                    note.velocity = (finiteOr(note.velocity, 0.9f) *
                        (1.0 + (rnd() - 0.5) * 0.5 * humanize)).toFloat()
                        .coerceIn(0.05f, 1.5f)
                }
                if (start != note.startStep) moved++
                note.startStep = finiteOr(start, 0.0).coerceIn(0.0, 4096.0)
            }
        }
        return moved
    }

    /** Add a drum fill: fast hits on a channel over the last bar. */
    fun addFill(pattern: Pattern, channelIndex: Int, density: Int = 2): Int {
        val channel = pattern.channels.getOrNull(channelIndex) ?: return 0
        val length = pattern.lengthSteps.coerceIn(1, 4096)
        val startStep = maxOf(0, length - 16)
        var added = 0
        var step = startStep.toDouble()
        while (step < length && added < 64) {
            channel.notes.removeAll {
                it.startStep.isFinite() &&
                    floor(it.startStep).toInt() == floor(step).toInt() &&
                    it.midi == channel.instrument.defaultMidi
            }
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
        if (step !in 0..4096) return 0
        val channel = pattern.channels.getOrNull(channelIndex) ?: return 0
        val original = channel.notes.firstOrNull {
            it.startStep.isFinite() && floor(it.startStep).toInt() == step
        } ?: return 0
        channel.notes.remove(original)
        val n = hits.coerceIn(2, 8)
        for (i in 0 until n) {
            val copy = original.copy()
            copy.startStep = step + i.toDouble() / n
            copy.lengthSteps = 1.0 / n
            copy.velocity = finiteOr(original.velocity, 0.9f) * (0.7f + 0.3f * i / n)
            channel.notes.add(copy)
        }
        return n
    }

    /** Chord stamp: write a chord (intervals) at a step. */
    fun chordStamp(
        pattern: Pattern, channelIndex: Int, step: Int, rootMidi: Int,
        intervals: List<Int>, velocity: Float = 0.85f
    ): Int {
        if (step !in 0..4096) return 0
        val channel = pattern.channels.getOrNull(channelIndex) ?: return 0
        var written = 0
        for (interval in intervals.take(64)) {
            val midi = (rootMidi.toLong() + interval)
                .coerceIn(0L, 127L).toInt()
            channel.notes.removeAll {
                it.midi == midi && it.startStep.isFinite() &&
                    floor(it.startStep).toInt() == step
            }
            channel.notes.add(
                NoteEvent(step.toDouble(), channel.instrument.defaultLengthSteps,
                    midi, finiteOr(velocity, 0.85f).coerceIn(0f, 2f))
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
        val rate = finiteOr(rateSteps, 1.0).coerceIn(0.25, 16.0)
        val length = pattern.lengthSteps.coerceIn(1, 4096)
        val notes = mutableListOf<Int>()
        for (oct in 0 until octaves.coerceIn(1, 3)) {
            for (midi in chordMidis.take(64).sorted()) {
                notes.add((midi.toLong() + oct * 12L)
                    .coerceIn(0L, 127L).toInt())
            }
        }
        val sequence = when (mode) {
            "Down" -> notes.reversed()
            "Up-Down" -> notes + notes.reversed().drop(1).dropLast(1)
            "Random" -> notes.shuffled(kotlin.random.Random(7))
            else -> notes
        }
        var written = 0
        var step = 0.0
        var index = 0
        while (step < length && written < 16384) {
            val midi = sequence[index % sequence.size].coerceIn(0, 127)
            channel.notes.add(NoteEvent(step, rate, midi, 0.85f))
            written++
            step += rate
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
        val from = fromStep.coerceIn(0, 4096)
        val to = toStep.coerceIn(0, 4096)
        val velFrom = finiteOr(fromVel, 0.9f).coerceIn(0f, 2f)
        val velTo = finiteOr(toVel, 0.9f).coerceIn(0f, 2f)
        var painted = 0
        for (note in channel.notes) {
            if (!note.startStep.isFinite()) continue
            val step = floor(note.startStep).toInt()
            if (step in from..to) {
                val t = if (to > from) {
                    (step - from).toDouble() / (to - from)
                } else 0.0
                note.velocity = (velFrom + (velTo - velFrom) * t).toFloat()
                    .coerceIn(0.05f, 1.5f)
                painted++
            }
        }
        return painted
    }
}
