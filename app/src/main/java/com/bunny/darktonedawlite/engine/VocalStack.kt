package com.bunny.darktonedawlite.engine

import kotlin.math.abs

/**
 * Vocal effect stack (3.22): change the voice, then put MORE changes
 * on top of that sound, in order. Layer 1 hears the recording,
 * layer 2 hears layer 1's sound, and so on — order matters, the
 * same way plugging boxes in a different order sounds different.
 *
 * Each layer is one whole voice sound (a preset, or one of the
 * user's own saved presets, plus its slider tweaks). Layers can be
 * moved up/down, removed, or bypassed (skipped, kept in the list).
 * Nothing here ever changes the original recording: the stack is
 * just settings, heard live, and Bake renders it into a NEW vocal
 * take while the original take stays in the song.
 *
 * An empty stack means the old single-preset sound, exactly as
 * before, so old songs load and play unchanged.
 */
class VocalEffectLayer(
    var name: String,
    @Volatile var preset: VocalPreset,
    @Volatile var params: VocalParams = VocalChain.paramsFor(preset),
    @Volatile var bypass: Boolean = false
) {
    fun copy(): VocalEffectLayer =
        VocalEffectLayer(name, preset, params.copy(), bypass)
}

object VocalStack {

    /** Plenty of layers, without letting a weak phone pile up. */
    const val MAX_LAYERS = 12

    fun copyOf(layers: List<VocalEffectLayer>): MutableList<VocalEffectLayer> =
        layers.take(MAX_LAYERS).map { it.copy() }.toMutableList()

    fun active(layers: List<VocalEffectLayer>): List<VocalEffectLayer> =
        layers.filter { !it.bypass }.take(MAX_LAYERS)

    /**
     * Add a layer on top (end of the list = last heard). Returns
     * false, changing nothing, when the stack is already full.
     */
    fun addLayer(
        layers: MutableList<VocalEffectLayer>,
        name: String, preset: VocalPreset, params: VocalParams
    ): Boolean {
        if (layers.size >= MAX_LAYERS) return false
        layers.add(VocalEffectLayer(name, preset, params.sanitizedCopy()))
        return true
    }

    fun removeLayer(layers: MutableList<VocalEffectLayer>, index: Int): Boolean {
        if (index !in layers.indices) return false
        layers.removeAt(index)
        return true
    }

    /** Move a layer one step earlier (-1) or later (+1) in the chain. */
    fun moveLayer(
        layers: MutableList<VocalEffectLayer>, index: Int, direction: Int
    ): Boolean {
        // Only one step at a time; anything else refuses plainly
        // instead of jumping rows (cross-share, Dec 20).
        if (direction != -1 && direction != 1) return false
        val to = index.toLong() + direction
        if (index !in layers.indices || to !in layers.indices) return false
        val layer = layers.removeAt(index)
        layers.add(to.toInt(), layer)
        return true
    }

    fun setBypass(
        layers: MutableList<VocalEffectLayer>, index: Int, bypass: Boolean
    ): Boolean {
        if (index !in layers.indices) return false
        layers[index].bypass = bypass
        return true
    }

    /** Effect tail after the recording ends, whole stack. */
    fun tailSamples(layers: List<VocalEffectLayer>, sampleRate: Int = SAMPLE_RATE): Int {
        val rate = safeSampleRate(sampleRate)
        var tail = 0L
        for (layer in active(layers)) {
            fun amt(v: Float) = finiteOr(v, 0f).coerceIn(0f, 1f)
            val space = maxOf(
                amt(layer.params.space),
                amt(layer.params.delayAmount),
                amt(layer.params.reverbAmount)
            )
            tail += (rate * (0.6 + 1.8 * space)).toLong()
        }
        return tail.coerceIn(0L, (rate * 60).toLong()).toInt()
    }

    /** True when the first heard layer wants the recording backwards. */
    fun reverseFirst(layers: List<VocalEffectLayer>): Boolean =
        active(layers).firstOrNull()?.params?.reverse ?: false

    /** Stereo interleaved -> mono mixdown (what the next layer hears). */
    fun mixDown(stereo: FloatArray): FloatArray {
        val frames = stereo.size / 2
        return FloatArray(frames) {
            (cleanSample(stereo[it * 2]) +
                cleanSample(stereo[it * 2 + 1])) * 0.5f
        }
    }

    /**
     * Bake / Apply: render the whole stack, in order, into new
     * stereo audio. The [input] recording is never modified, and
     * the result can be baked again after more layers are added
     * on top of it, as many times as wanted. Bypassed layers are
     * skipped. No active layers = a plain copy of the recording.
     * Only the first heard layer's Reverse counts (the live chain
     * reads the recording backwards for it, the same way).
     */
    fun bake(
        input: FloatArray,
        layers: List<VocalEffectLayer>,
        bpm: Double = 140.0,
        sampleRate: Int = SAMPLE_RATE
    ): FloatArray {
        val rate = safeSampleRate(sampleRate)
        val safeBpm = finiteOr(bpm, 140.0).coerceIn(30.0, 300.0)
        val heard = active(layers)
        if (heard.isEmpty()) {
            val out = FloatArray(input.size * 2)
            for (i in input.indices) {
                val v = if (input[i].isFinite()) input[i] else 0f
                out[i * 2] = v
                out[i * 2 + 1] = v
            }
            return out
        }
        var mono = FloatArray(input.size) {
            if (input[it].isFinite()) input[it] else 0f
        }
        var stereo = FloatArray(0)
        for ((index, layer) in heard.withIndex()) {
            val params = layer.params.sanitizedCopy()
            if (index > 0) params.reverse = false
            stereo = bakeAdjustedVocal(mono, layer.preset, params, safeBpm, rate)
            mono = mixDown(stereo)
        }
        for (i in stereo.indices) stereo[i] = cleanSample(stereo[i])
        return stereo
    }
}

/**
 * Live stack: one [LiveVocalProcessor] per heard layer, chained
 * block by block, so adding / moving / bypassing a layer or moving
 * a slider is heard on the very next block while the vocal plays.
 * Processors are kept by position and re-preset as the list
 * changes, so reordering does not restart the sound from silence.
 */
class LiveVocalStackProcessor(
    sampleRateIn: Int = SAMPLE_RATE
) {
    private val sampleRate: Int = safeSampleRate(sampleRateIn)
    var rawPeak: Float = 0f
    private val processors = ArrayList<LiveVocalProcessor>()
    private var monoBuf = FloatArray(0)
    private var stereoA = FloatArray(0)
    private var stereoB = FloatArray(0)

    fun tailSamples(layers: List<VocalEffectLayer>): Int =
        VocalStack.tailSamples(layers, sampleRate)

    /**
     * Process [count] mono samples through every heard layer in
     * order into interleaved stereo [out] at frame [outOffset].
     * [bypassAll] = hear the original recording. With no heard
     * layers the original passes through unchanged.
     */
    fun processBlock(
        input: FloatArray, inputOffset: Int, count: Int,
        layers: List<VocalEffectLayer>, bpm: Double,
        out: FloatArray, outOffset: Int = 0,
        bypassAll: Boolean = false
    ) {
        // Bounds first: a corrupt offset/count can never read or
        // write outside the buffers (cross-share, Dec 20).
        if (count <= 0 || inputOffset < 0 || outOffset < 0) return
        val frames = minOf(
            count, input.size - inputOffset, out.size / 2 - outOffset
        ).coerceAtLeast(0)
        if (frames <= 0) return
        val heard = if (bypassAll) emptyList() else VocalStack.active(layers)
        if (heard.isEmpty()) {
            for (i in 0 until frames) {
                val x = cleanSample(input[inputOffset + i])
                out[(outOffset + i) * 2] = x
                out[(outOffset + i) * 2 + 1] = x
            }
            return
        }
        val count = frames
        if (monoBuf.size < count) {
            monoBuf = FloatArray(count)
            stereoA = FloatArray(count * 2)
            stereoB = FloatArray(count * 2)
        }
        while (processors.size < heard.size) {
            processors.add(LiveVocalProcessor(heard[processors.size].preset, sampleRate))
        }
        for (i in heard.indices) {
            processors[i].setPreset(heard[i].preset)
            processors[i].rawPeak = if (i == 0) {
                finiteOr(rawPeak, 0f).coerceIn(0f, 8f)
            } else 0.9f
        }
        // Layer 1 hears the recording.
        processors[0].processBlock(
            input, inputOffset, count, heard[0].params, bpm, stereoA, 0)
        var current = stereoA
        var next = stereoB
        for (layerIndex in 1 until heard.size) {
            for (i in 0 until count) {
                monoBuf[i] = (cleanSample(current[i * 2]) +
                    cleanSample(current[i * 2 + 1])) * 0.5f
            }
            val params = heard[layerIndex].params
            // Reverse only counts on the first heard layer (the
            // caller reads the recording backwards for it).
            val useParams = if (params.reverse) {
                params.copy().apply { reverse = false }
            } else params
            processors[layerIndex].processBlock(
                monoBuf, 0, count, useParams, bpm, next, 0)
            val swap = current; current = next; next = swap
        }
        for (i in 0 until count * 2) {
            out[outOffset * 2 + i] = cleanSample(current[i])
        }
        // Keep the whole stack from clipping harder than one layer.
        var peak = 0f
        for (i in 0 until count * 2) {
            val a = abs(out[outOffset * 2 + i])
            if (a > peak) peak = a
        }
        if (peak.isFinite() && peak > 0.98f) {
            val gain = 0.98f / peak
            for (i in 0 until count * 2) out[outOffset * 2 + i] *= gain
        }
    }
}
