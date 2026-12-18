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
        layers.map { it.copy() }.toMutableList()

    fun active(layers: List<VocalEffectLayer>): List<VocalEffectLayer> =
        layers.filter { !it.bypass }

    /**
     * Add a layer on top (end of the list = last heard). Returns
     * false, changing nothing, when the stack is already full.
     */
    fun addLayer(
        layers: MutableList<VocalEffectLayer>,
        name: String, preset: VocalPreset, params: VocalParams
    ): Boolean {
        if (layers.size >= MAX_LAYERS) return false
        layers.add(VocalEffectLayer(name, preset, params.copy()))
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
        val to = index + direction
        if (index !in layers.indices || to !in layers.indices) return false
        val layer = layers.removeAt(index)
        layers.add(to, layer)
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
        var tail = 0
        for (layer in active(layers)) {
            val space = maxOf(
                layer.params.space.coerceIn(0f, 1f),
                if (layer.params.delayAmount >= 0f)
                    layer.params.delayAmount.coerceIn(0f, 1f) else 0f,
                if (layer.params.reverbAmount >= 0f)
                    layer.params.reverbAmount.coerceIn(0f, 1f) else 0f
            )
            tail += (sampleRate * (0.6 + 1.8 * space)).toInt()
        }
        return tail
    }

    /** True when the first heard layer wants the recording backwards. */
    fun reverseFirst(layers: List<VocalEffectLayer>): Boolean =
        active(layers).firstOrNull()?.params?.reverse ?: false

    /** Stereo interleaved -> mono mixdown (what the next layer hears). */
    fun mixDown(stereo: FloatArray): FloatArray {
        val frames = stereo.size / 2
        return FloatArray(frames) { (stereo[it * 2] + stereo[it * 2 + 1]) * 0.5f }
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
        val heard = active(layers)
        if (heard.isEmpty()) {
            val out = FloatArray(input.size * 2)
            for (i in input.indices) {
                out[i * 2] = input[i]
                out[i * 2 + 1] = input[i]
            }
            return out
        }
        var mono = input.copyOf()
        var stereo = FloatArray(0)
        for ((index, layer) in heard.withIndex()) {
            val params = layer.params.copy()
            if (index > 0) params.reverse = false
            stereo = bakeAdjustedVocal(mono, layer.preset, params, bpm, sampleRate)
            mono = mixDown(stereo)
        }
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
    private val sampleRate: Int = SAMPLE_RATE
) {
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
        if (count <= 0) return
        val heard = if (bypassAll) emptyList() else VocalStack.active(layers)
        if (heard.isEmpty()) {
            for (i in 0 until count) {
                val x = input[inputOffset + i]
                out[(outOffset + i) * 2] = x
                out[(outOffset + i) * 2 + 1] = x
            }
            return
        }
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
            processors[i].rawPeak = if (i == 0) rawPeak else 0.9f
        }
        // Layer 1 hears the recording.
        processors[0].processBlock(
            input, inputOffset, count, heard[0].params, bpm, stereoA, 0)
        var current = stereoA
        var next = stereoB
        for (layerIndex in 1 until heard.size) {
            for (i in 0 until count) {
                monoBuf[i] = (current[i * 2] + current[i * 2 + 1]) * 0.5f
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
            out[outOffset * 2 + i] = current[i]
        }
        // Keep the whole stack from clipping harder than one layer.
        var peak = 0f
        for (i in 0 until count * 2) {
            val a = abs(out[outOffset * 2 + i])
            if (a > peak) peak = a
        }
        if (peak > 0.98f) {
            val gain = 0.98f / peak
            for (i in 0 until count * 2) out[outOffset * 2 + i] *= gain
        }
    }
}
