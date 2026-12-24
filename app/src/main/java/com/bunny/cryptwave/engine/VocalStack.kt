package com.bunny.cryptwave.engine

import java.util.IdentityHashMap
import kotlin.math.abs

/**
 * Vocal effect stack (Bunny, Dec 18): record your voice, change it,
 * then layer MORE changes on top of the change.
 *
 * Each take ([VocalClip]) can carry an ordered stack of layers.
 * Layer 1 hears the recording, layer 2 hears what layer 1 made,
 * and so on — presets and every tweak, each layer with its own
 * amount (mix), bypass, and place in the order. The whole stack is
 * heard live while it plays and in the export, the same chain.
 *
 * Apply / Bake renders the whole stack into a NEW take placed with
 * the original: the original take and its recording file are kept
 * (muted as a take so the two do not double; unmute it any time to
 * compare). The baked take starts clean — its sound is already in
 * it — so more layers go on top of the baked sound, and it can be
 * baked again, as many times as she wants.
 *
 * An empty stack on a normal take means the row's single preset
 * sounds, exactly as old songs always did. An empty stack on a
 * baked take means the baked recording itself, untouched.
 */
object VocalStacks {

    /** Crash-safety bound; Bake frees the stack to keep layering. */
    const val MAX_LAYERS = 12

    fun enabledLayers(clip: VocalClip): List<VocalEffectLayer> =
        clip.effectStack.filter { !it.bypass }

    fun hasStack(clip: VocalClip): Boolean = clip.effectStack.isNotEmpty()

    /**
     * Start a stack from the sound the take has right now (its row
     * preset + tweaks), so opening the stack changes nothing she
     * hears. A baked take starts empty: its sound is already in it.
     * Returns true when a first layer was made.
     */
    fun seedFromCurrentSound(
        project: Project, clip: VocalClip
    ): Boolean {
        if (clip.effectStack.isNotEmpty() || clip.bakedTake) return false
        val row = VocalGridRows.rowFor(project, clip)
        val preset = row?.preset ?: clip.preset
        val params = (row?.params ?: clip.params).copy()
        clip.effectStack = listOf(
            VocalEffectLayer(preset.displayName, preset, params)
        )
        return true
    }

    /**
     * Add a preset (or her saved version of one) as a new layer ON
     * TOP of the stack. Returns the layer, or null at the bound.
     */
    fun addLayer(
        clip: VocalClip,
        preset: VocalPreset,
        params: VocalParams = VocalChain.paramsFor(preset),
        name: String = preset.displayName
    ): VocalEffectLayer? {
        if (clip.effectStack.size >= MAX_LAYERS) return null
        val layer = VocalEffectLayer(name, preset, params.copy())
        clip.effectStack = clip.effectStack + layer
        return layer
    }

    /** Copy a layer and put the copy right on top of it. */
    fun duplicateLayer(clip: VocalClip, index: Int): Boolean {
        val layer = clip.effectStack.getOrNull(index) ?: return false
        if (clip.effectStack.size >= MAX_LAYERS) return false
        val copy = layer.copy()
        copy.name = layer.name + " copy"
        clip.effectStack = clip.effectStack.toMutableList()
            .also { it.add(index + 1, copy) }
        return true
    }

    /** Move a layer one place earlier (-1) or later (+1) in order. */
    fun moveLayer(clip: VocalClip, index: Int, direction: Int): Boolean {
        if (direction != -1 && direction != 1) return false
        val target = index + direction
        if (index !in clip.effectStack.indices ||
            target !in clip.effectStack.indices
        ) return false
        val list = clip.effectStack.toMutableList()
        val layer = list.removeAt(index)
        list.add(target, layer)
        clip.effectStack = list
        return true
    }

    fun removeLayer(clip: VocalClip, index: Int): Boolean {
        if (index !in clip.effectStack.indices) return false
        clip.effectStack = clip.effectStack.toMutableList()
            .also { it.removeAt(index) }
        return true
    }

    fun setBypass(clip: VocalClip, index: Int, bypass: Boolean): Boolean {
        val layer = clip.effectStack.getOrNull(index) ?: return false
        layer.bypass = bypass
        return true
    }

    fun setMix(clip: VocalClip, index: Int, mix: Float): Boolean {
        val layer = clip.effectStack.getOrNull(index) ?: return false
        layer.mix = if (mix.isFinite()) mix.coerceIn(0f, 1f) else 1f
        return true
    }

    /** Change one layer to another preset, keeping its place/mix. */
    fun setLayerPreset(
        clip: VocalClip, index: Int,
        preset: VocalPreset, params: VocalParams,
        name: String = preset.displayName
    ): Boolean {
        val layer = clip.effectStack.getOrNull(index) ?: return false
        layer.preset = preset
        layer.params = params.copy()
        layer.name = name
        return true
    }

    /** Plain-words stack, in order, for labels and status lines. */
    fun describe(clip: VocalClip): String {
        if (clip.effectStack.isEmpty()) {
            return if (clip.bakedTake) {
                "Baked take — add a layer to change it more"
            } else {
                "No layers yet — the row preset sounds"
            }
        }
        return clip.effectStack.mapIndexed { index, layer ->
            "${index + 1}. ${layer.name}" +
                (if (layer.bypass) " (bypassed)" else "") +
                (if (layer.mix < 0.999f) {
                    " at ${(layer.mix * 100).toInt()}%"
                } else "")
        }.joinToString("  →  ")
    }

    /** Reverse is read backwards by the caller: first live layer. */
    fun effectiveReverse(clip: VocalClip, legacy: VocalParams): Boolean {
        val first = enabledLayers(clip).firstOrNull()
        return if (first != null) first.params.reverse
        else if (clip.bakedTake && clip.effectStack.isEmpty()) false
        else legacy.reverse
    }

    /** Tail samples for the whole stack (each layer rings into next). */
    fun tailSamples(
        clip: VocalClip, legacy: VocalParams,
        sampleRate: Int = SAMPLE_RATE
    ): Int {
        val layers = enabledLayers(clip)
        if (layers.isEmpty()) {
            return if (clip.bakedTake) 0
            else (sampleRate * VocalChain.tailSeconds(legacy)).toInt()
        }
        var total = 0.0
        for (layer in layers) total += VocalChain.tailSeconds(layer.params)
        // Honest ring-out, bounded so a huge stack cannot hang a take.
        return (sampleRate * total.coerceAtMost(12.0)).toInt()
    }

    /**
     * Bake the whole stack to interleaved stereo, layer by layer in
     * order, using the same live chain she hears. The input is never
     * modified. No enabled layers = the recording itself, dry stereo.
     * Each layer's tail feeds the next layer, like hearing it live.
     */
    fun bakeStack(
        input: FloatArray,
        layers: List<VocalEffectLayer>,
        bpm: Double = 140.0,
        sampleRate: Int = SAMPLE_RATE
    ): FloatArray {
        val enabled = layers.filter { !it.bypass }
        if (enabled.isEmpty()) {
            val dry = FloatArray(input.size * 2)
            for (i in input.indices) {
                val v = if (input[i].isFinite()) input[i] else 0f
                dry[i * 2] = v
                dry[i * 2 + 1] = v
            }
            return dry
        }
        var mono = input.copyOf()
        var stereo = FloatArray(0)
        // Same crowded tier live preview of this stack uses,
        // so what she hears tweaking is what the bake makes.
        val bakeQuality = VocalQuality.forLoad(enabled.size)
        for (layer in enabled) {
            val wet = bakeAdjustedVocal(
                mono, layer.preset, layer.params.copy(), bpm,
                sampleRate, quality = bakeQuality
            )
            val mix = if (layer.mix.isFinite()) layer.mix.coerceIn(0f, 1f) else 1f
            stereo = FloatArray(wet.size)
            for (frame in 0 until wet.size / 2) {
                val dryRaw = if (frame < mono.size) mono[frame] else 0f
                val drySample = if (dryRaw.isFinite()) dryRaw else 0f
                stereo[frame * 2] =
                    drySample * (1f - mix) + wet[frame * 2] * mix
                stereo[frame * 2 + 1] =
                    drySample * (1f - mix) + wet[frame * 2 + 1] * mix
            }
            // The next layer hears this layer's sound (mono fold-down,
            // the same way the live stack feeds layer to layer).
            mono = FloatArray(stereo.size / 2) { frame ->
                (stereo[frame * 2] + stereo[frame * 2 + 1]) * 0.5f
            }
        }
        return stereo
    }

    /**
     * Put a baked take into the song with its original. The original
     * clip stays exactly where it was, muted as a take so the pair
     * does not double (unmute to compare or layer them on purpose);
     * its recording file is never touched. The baked clip sits in
     * the same place on the same row, clean and ready for more
     * layers and another bake. Returns the baked clip.
     */
    fun placeBakedTake(
        project: Project,
        original: VocalClip,
        bakedFileName: String,
        bakedDurationSec: Double
    ): VocalClip {
        val baseName = original.name.ifBlank {
            original.fileName.removeSuffix(".wav")
        }
        // Baking a baked take numbers it (Take 1 baked 2), never
        // stacks the word (Take 1 baked baked).
        val rootName = baseName.replace(
            Regex("(?i) baked( \\d+)?$"), ""
        ).ifBlank { baseName }
        val used = project.vocalClips
            .map { it.name.trim().lowercase() }.toSet()
        var bakedName = "$rootName baked"
        if (bakedName.lowercase() in used) {
            var n = 2
            while ("$bakedName $n".lowercase() in used) n++
            bakedName = "$bakedName $n"
        }
        val baked = VocalClip(
            fileName = bakedFileName,
            startBar = original.startBar,
            preset = VocalPreset.CLEAN,
            volume = original.volume,
            params = VocalChain.paramsFor(VocalPreset.CLEAN),
            name = bakedName,
            pan = original.pan,
            mute = false,
            solo = false,
            offsetMs = original.offsetMs,
            speed = original.speed,
            trackId = original.trackId,
            startStepOffset = original.startStepOffset,
            // At the row's speed (e.g. after Vocal Music Match
            // tempo-fitted it), the baked audio occupies fewer /
            // more grid steps than its raw seconds suggest.
            durationSteps = VocalGridRows.durationStepsFor(
                project, bakedDurationSec
            ) / (VocalGridRows.rowFor(project, original)?.speed
                ?: original.speed).coerceIn(0.25, 4.0),
            trimStartSec = 0.0,
            trimEndSec = -1.0,
            takeMute = false,
            takeSolo = false,
            takeVolume = original.takeVolume,
            effectStack = emptyList(),
            bakedTake = true,
            fadeInSec = original.fadeInSec,
            fadeOutSec = original.fadeOutSec
        )
        val at = project.vocalClips.indexOf(original)
        if (at >= 0) project.vocalClips.add(at + 1, baked)
        else project.vocalClips.add(baked)
        // Original kept, silent for now so it does not double the
        // baked take. Nothing is deleted, ever.
        original.takeMute = true
        return baked
    }
}

/**
 * Live whole-stack processor: layers chained in order, block by
 * block, reading the take's stack fresh every block — adding,
 * moving, bypassing or tweaking a layer is heard on the next block
 * while the song or preview plays. Each layer keeps its own
 * processor state, following the layer when it moves. With no
 * stack it is the old single-preset chain, sample for sample; a
 * baked take with no layers is the baked recording, dry.
 */
class LiveVocalStackProcessor(
    private val sampleRate: Int = SAMPLE_RATE
) {
    private var legacyProcessor: LiveVocalProcessor? = null
    private val layerProcessors =
        IdentityHashMap<VocalEffectLayer, LiveVocalProcessor>()

    /** Peak of the raw clip, for a layer's normalize knob. */
    var rawPeak: Float = 0f

    /** Crowded tier for every layer (see LiveVocalProcessor). */
    var quality: Int = 0
        set(value) { field = value.coerceIn(0, 3) }

    /** Enabled layers that would sound for [clip] (1 = plain). */
    fun layerUnits(clip: VocalClip?): Int {
        val stack = clip?.effectStack ?: return 1
        if (stack.isEmpty()) return if (clip.bakedTake) 0 else 1
        var n = 0
        for (layer in stack) if (!layer.bypass) n++
        return maxOf(1, n)
    }

    /**
     * Exactly-fresh state for a pooled processor (3.37): the
     * next play starts identical to a brand-new processor, and
     * processors for layers that left the stack are dropped.
     */
    fun reset(clip: VocalClip? = null) {
        rawPeak = 0f
        legacyProcessor?.reset()
        if (clip != null) {
            val keep = IdentityHashMap<VocalEffectLayer, Boolean>()
            for (layer in clip.effectStack) keep[layer] = true
            layerProcessors.keys.retainAll { it in keep }
        }
        for (processor in layerProcessors.values) processor.reset()
        monoBuf.fill(0f); nextMonoBuf.fill(0f); stereoBuf.fill(0f)
    }

    private var monoBuf = FloatArray(0)
    private var nextMonoBuf = FloatArray(0)
    private var stereoBuf = FloatArray(0)

    fun processBlock(
        input: FloatArray, inputOffset: Int, countIn: Int,
        clip: VocalClip?,
        legacyPreset: VocalPreset, legacyParams: VocalParams,
        bpm: Double,
        out: FloatArray, outOffset: Int = 0,
        bypassAll: Boolean = false
    ) {
        // Bounds guard: never throw on the audio path, whatever
        // a caller or a damaged project hands us (3.37).
        if (countIn <= 0 || inputOffset < 0 || outOffset < 0) return
        val count = minOf(
            countIn,
            input.size - inputOffset,
            out.size / 2 - outOffset
        )
        if (count <= 0) return
        // Enabled layers without allocating a filtered list
        // every block: count first, iterate the stack directly.
        val stack = clip?.effectStack ?: emptyList()
        var enabledCount = 0
        for (layer in stack) if (!layer.bypass) enabledCount++
        val layers: List<VocalEffectLayer> =
            if (enabledCount == stack.size) stack
            else stack.filter { !it.bypass }
        if (bypassAll || (layers.isEmpty() && clip?.bakedTake == true)) {
            for (i in 0 until count) {
                val raw = input[inputOffset + i]
                val x = if (raw.isFinite()) raw else 0f
                out[(outOffset + i) * 2] = x
                out[(outOffset + i) * 2 + 1] = x
            }
            return
        }
        if (layers.isEmpty()) {
            val processor = legacyProcessor
                ?: LiveVocalProcessor(legacyPreset, sampleRate)
                    .also { legacyProcessor = it }
            processor.rawPeak = rawPeak
            processor.quality = quality
            processor.sendsEnabled = true
            processor.setPreset(legacyPreset)
            processor.processBlock(
                input, inputOffset, count, legacyParams, bpm,
                out, outOffset
            )
            return
        }
        if (monoBuf.size < count) {
            monoBuf = FloatArray(count)
            nextMonoBuf = FloatArray(count)
            stereoBuf = FloatArray(count * 2)
        }
        for (i in 0 until count) {
            val raw = input[inputOffset + i]
            monoBuf[i] = if (raw.isFinite()) raw else 0f
        }
        // Drop processors for layers that left the stack.
        if (layerProcessors.size > layers.size + 4) {
            val keep = IdentityHashMap<VocalEffectLayer, Boolean>()
            for (layer in stack) keep[layer] = true
            layerProcessors.keys.retainAll { it in keep }
        }
        var peak = rawPeak
        for (layer in layers) {
            val processor = layerProcessors[layer]
                ?: LiveVocalProcessor(layer.preset, sampleRate)
                    .also { layerProcessors[layer] = it }
            processor.rawPeak = peak
            processor.quality = quality
            processor.sendsEnabled =
                quality < 3 || layer === layers.last()
            processor.setPreset(layer.preset)
            processor.processBlock(
                monoBuf, 0, count, layer.params, bpm, stereoBuf, 0
            )
            val mix = if (layer.mix.isFinite()) layer.mix.coerceIn(0f, 1f) else 1f
            var layerPeak = 0f
            for (i in 0 until count) {
                val dry = monoBuf[i]
                val l = dry * (1f - mix) + stereoBuf[i * 2] * mix
                val r = dry * (1f - mix) + stereoBuf[i * 2 + 1] * mix
                stereoBuf[i * 2] = l
                stereoBuf[i * 2 + 1] = r
                nextMonoBuf[i] = (l + r) * 0.5f
                val a = abs(nextMonoBuf[i])
                if (a > layerPeak) layerPeak = a
            }
            // Swap: this layer's sound is the next layer's input.
            val swap = monoBuf
            monoBuf = nextMonoBuf
            nextMonoBuf = swap
            if (layerPeak > 0.001f) peak = layerPeak
        }
        for (i in 0 until count * 2) {
            out[outOffset * 2 + i] = stereoBuf[i]
        }
    }
}
