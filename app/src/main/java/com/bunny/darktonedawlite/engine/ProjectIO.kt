package com.bunny.darktonedawlite.engine

/**
 * Project save/load as JSON (hand-written, no dependencies) and 16-bit PCM
 * WAV read/write. Vocal clips are referenced by file name only; the audio
 * files themselves live next to the project.
 */
object ProjectIO {

    // Cross-share (Dec 20): save writes the same clamped values
    // load accepts, so even a corrupt in-memory song saves to a
    // file that reloads and re-saves byte-identically. Normal
    // values pass through exactly.
    private fun d(v: Double, fallback: Double, lo: Double, hi: Double): Double =
        finiteOr(v, fallback).coerceIn(lo, hi)
    private fun f(v: Float, fallback: Float, lo: Float, hi: Float): Float =
        finiteOr(v, fallback).coerceIn(lo, hi)
    private fun i(v: Int, lo: Int, hi: Int): Int = v.coerceIn(lo, hi)

    fun save(project: Project): String {
        // A saved song always carries its 3+ vocal grid rows, so
        // save -> load -> save reproduces the identical file.
        VocalGridRows.ensureDefaultRows(project)
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"format\": \"darktonedaw-project\", \"version\": 3,\n")
        sb.append("  \"name\": ").append(jsonString(project.name)).append(",\n")
        sb.append("  \"bpm\": ").append(d(project.bpm, 140.0, 10.0, 1000.0)).append(",\n")
        sb.append("  \"masterVolume\": ").append(f(project.masterVolume, 0.9f, 0f, 10f)).append(",\n")
        sb.append("  \"swing\": ").append(f(project.swing, 0f, 0f, 0.6f))
            .append(", \"humanize\": ").append(f(project.humanize, 0f, 0f, 1f))
            .append(", \"masterPreset\": ").append(jsonString(project.masterPreset))
            .append(", \"exportNormalize\": ").append(project.exportNormalize)
            .append(", \"exportFadeOut\": ").append(project.exportFadeOut)
            .append(", \"stepsPerBar\": ").append(i(project.stepsPerBar, 4, 32))
            .append(", \"vocalLatencyMs\": ").append(d(project.vocalLatencyMs, 0.0, -4000.0, 4000.0))
            .append(", \"musicMute\": ").append(project.musicMute)
            .append(", \"musicSolo\": ").append(project.musicSolo)
            .append(", \"vocalMute\": ").append(project.vocalMute)
            .append(", \"vocalSolo\": ").append(project.vocalSolo)
            .append(", \"musicOffsetMs\": ").append(d(project.musicOffsetMs, 0.0, -4000.0, 4000.0))
            .append(", \"loopRegionOn\": ").append(project.loopRegionOn)
            .append(", \"loopRegionStartStep\": ")
            .append(i(project.loopRegionStartStep, 0, 4096))
            .append(", \"loopRegionEndStep\": ")
            .append(i(project.loopRegionEndStep, 1, 4096))
            .append(",\n")
        sb.append("  \"sections\": [")
        for ((si, sec) in project.sections.withIndex()) {
            if (si > 0) sb.append(", ")
            sb.append("{\"bar\": ").append(i(sec.bar, 0, 1023))
                .append(", \"name\": ").append(jsonString(sec.name)).append("}")
        }
        sb.append("],\n  \"automation\": [")
        for ((ai, lane) in project.automation.withIndex()) {
            if (ai > 0) sb.append(", ")
            sb.append("{\"channel\": ").append(i(lane.channelIndex, 0, 4095))
                .append(", \"param\": ").append(jsonString(lane.param))
                .append(", \"points\": [")
            for ((pi2, pt) in lane.points.withIndex()) {
                if (pi2 > 0) sb.append(", ")
                sb.append("{\"step\": ")
                    .append(d(pt.songStep, 0.0, 0.0, 1000000.0))
                    .append(", \"value\": ")
                    .append(f(pt.value, 0f, -10f, 10f)).append("}")
            }
            sb.append("]}")
        }
        sb.append("],\n  \"busLevels\": {")
        for ((bi2, entry) in project.busLevels.entries.withIndex()) {
            if (bi2 > 0) sb.append(", ")
            sb.append(jsonString(entry.key)).append(": ")
                .append(f(entry.value, 0f, 0f, 10f))
        }
        sb.append("},\n")
        sb.append("  \"patterns\": [\n")
        for ((pi, pattern) in project.patterns.withIndex()) {
            sb.append("    {\"name\": ").append(jsonString(pattern.name))
                .append(", \"lengthSteps\": ").append(i(pattern.lengthSteps, 1, 4096))
                .append(", \"channels\": [\n")
            for ((ci, ch) in pattern.channels.withIndex()) {
                sb.append("      {\"instrument\": ").append(jsonString(ch.instrument.name))
                    .append(", \"volume\": ").append(f(ch.volume, 0.85f, 0f, 10f))
                    .append(", \"pan\": ").append(f(ch.pan, 0f, -1f, 1f))
                    .append(", \"mute\": ").append(ch.mute)
                    .append(", \"solo\": ").append(ch.solo)
                    .append(", \"drive\": ").append(f(ch.drive, 0.25f, 0f, 1f))
                    .append(", \"cutoff\": ").append(f(ch.cutoff, 0.75f, 0f, 1f))
                    .append(", \"delaySend\": ").append(f(ch.delaySend, 0f, 0f, 1f))
                    .append(", \"reverbSend\": ").append(f(ch.reverbSend, 0.12f, 0f, 1f))
                    .append(", \"chorusSend\": ").append(f(ch.chorusSend, 0f, 0f, 1f))
                    .append(", \"sampleFile\": ")
                    .append(if (ch.sampleFileName == null) "null" else jsonString(ch.sampleFileName!!))
                    .append(", \"sampleName\": ").append(jsonString(ch.sampleDisplayName))
                    .append(", \"sampleRoot\": ").append(i(ch.sampleRootMidi, 0, 127))
                    .append(", \"name\": ").append(jsonString(ch.name))
                    .append(", \"eqLow\": ").append(f(ch.eqLow, 0f, -1f, 1f))
                    .append(", \"eqMid\": ").append(f(ch.eqMid, 0f, -1f, 1f))
                    .append(", \"eqHigh\": ").append(f(ch.eqHigh, 0f, -1f, 1f))
                    .append(", \"compAmount\": ").append(f(ch.compAmount, 0f, 0f, 1f))
                    .append(", \"bus\": ").append(jsonString(ch.bus))
                    .append(", \"shape\": ").append(shapeJson(ch.shape))
                    .append(", \"notes\": [")
                for ((ni, n) in ch.notes.withIndex()) {
                    if (ni > 0) sb.append(", ")
                    sb.append("{\"start\": ")
                        .append(d(n.startStep, 0.0, 0.0, 4096.0))
                        .append(", \"length\": ")
                        .append(d(n.lengthSteps, 1.0, 0.01, 4096.0))
                        .append(", \"midi\": ").append(i(n.midi, 0, 127))
                        .append(", \"velocity\": ")
                        .append(f(n.velocity, 0.9f, 0f, 2f))
                    // Default-valued fields are left out (v2.3.9):
                    // the loader has always defaulted every one of
                    // these (old songs lack them), and writing all
                    // 17 for every note made a complex long song's
                    // autosave/undo snapshots megabytes bigger —
                    // serialised on the UI thread after every tweak.
                    // Non-default values are written exactly as
                    // before, and save->load->save is identical.
                    val sampleOffset = d(n.sampleOffsetSec, -1.0, -1.0, 86400.0)
                    if (sampleOffset != -1.0) sb.append(", \"sampleOffset\": ")
                        .append(sampleOffset)
                    val layer = i(n.layerId, -100000, 100000)
                    if (layer != 0) sb.append(", \"layer\": ").append(layer)
                    val blockPitch = d(n.blockPitch, 0.0, -24.0, 24.0)
                    if (blockPitch != 0.0) sb.append(", \"blockPitch\": ")
                        .append(blockPitch)
                    val blockTone = f(n.blockTone, 0f, -1f, 1f)
                    if (blockTone != 0f) sb.append(", \"blockTone\": ")
                        .append(blockTone)
                    val blockDistortion = f(n.blockDistortion, -1f, -1f, 1f)
                    if (blockDistortion != -1f)
                        sb.append(", \"blockDistortion\": ").append(blockDistortion)
                    val blockLength = d(n.blockLength, 1.0, 0.05, 8.0)
                    if (blockLength != 1.0) sb.append(", \"blockLength\": ")
                        .append(blockLength)
                    val blockPan = f(n.blockPan, 0f, -1f, 1f)
                    if (blockPan != 0f) sb.append(", \"blockPan\": ")
                        .append(blockPan)
                    if (n.blockDistortionType != null) {
                        sb.append(", \"blockDistortionType\": \"")
                            .append(n.blockDistortionType!!.name).append("\"")
                    }
                    if (n.held) sb.append(", \"held\": true")
                    val heldBend = d(n.heldBendSemitones, 0.0, -36.0, 36.0)
                    if (heldBend != 0.0) sb.append(", \"heldBend\": ")
                        .append(heldBend)
                    if (n.heldBendShape != HeldBendShape.STRAIGHT) {
                        sb.append(", \"heldShape\": \"")
                            .append(n.heldBendShape.name).append("\"")
                    }
                    val heldSustain = f(n.heldSustain, 0.92f, 0f, 1f)
                    if (heldSustain != 0.92f) sb.append(", \"heldSustain\": ")
                        .append(heldSustain)
                    val heldAttack = d(n.heldAttackSec, 0.05, 0.001, 4.0)
                    if (heldAttack != 0.05) sb.append(", \"heldAttack\": ")
                        .append(heldAttack)
                    val heldRelease = d(n.heldReleaseSec, 0.45, 0.01, 6.0)
                    if (heldRelease != 0.45) sb.append(", \"heldRelease\": ")
                        .append(heldRelease)
                    val heldVibrato = f(n.heldVibrato, 0f, 0f, 1f)
                    if (heldVibrato != 0f) sb.append(", \"heldVibrato\": ")
                        .append(heldVibrato)
                    val heldVibratoRate = d(n.heldVibratoRateHz, 5.0, 0.1, 12.0)
                    if (heldVibratoRate != 5.0)
                        sb.append(", \"heldVibratoRate\": ").append(heldVibratoRate)
                    if (!n.heldLoopSample)
                        sb.append(", \"heldLoopSample\": false")
                    sb.append("}")
                }
                sb.append("]}")
                if (ci < pattern.channels.size - 1) sb.append(",")
                sb.append("\n")
            }
            sb.append("    ]}")
            if (pi < project.patterns.size - 1) sb.append(",")
            sb.append("\n")
        }
        sb.append("  ],\n  \"blocks\": [")
        for ((bi, b) in project.blocks.withIndex()) {
            if (bi > 0) sb.append(", ")
            sb.append("{\"pattern\": ").append(i(b.patternIndex, 0, 100000))
                .append(", \"bar\": ").append(i(b.startBar, 0, 1023)).append("}")
        }
        sb.append("],\n  \"vocalTracks\": [")
        for ((ti, t) in project.vocalTracks.withIndex()) {
            if (ti > 0) sb.append(", ")
            sb.append("{\"id\": ").append(t.id)
                .append(", \"name\": ").append(jsonString(t.name))
                .append(", \"volume\": ").append(f(t.volume, 0.9f, 0f, 10f))
                .append(", \"pan\": ").append(f(t.pan, 0f, -1f, 1f))
                .append(", \"mute\": ").append(t.mute)
                .append(", \"solo\": ").append(t.solo)
                .append(", \"preset\": ").append(jsonString(t.preset.name))
                .append(", \"offsetMs\": ").append(d(t.offsetMs, 0.0, -4000.0, 4000.0))
                .append(", \"speed\": ").append(d(t.speed, 1.0, 0.5, 1.5))
                .append(", \"params\": ").append(paramsJson(t.params))
                .append(", \"effectStack\": ").append(stackJson(t.effectStack)).append("}")
        }
        sb.append("],\n  \"vocalClips\": [")
        for ((vi, v) in project.vocalClips.withIndex()) {
            if (vi > 0) sb.append(", ")
            sb.append("{\"file\": ").append(jsonString(v.fileName))
                .append(", \"bar\": ").append(i(v.startBar, 0, 1023))
                .append(", \"preset\": ").append(jsonString(v.preset.name))
                .append(", \"volume\": ").append(f(v.volume, 0.9f, 0f, 10f))
                .append(", \"track\": ").append(v.trackId)
                .append(", \"mute\": ").append(v.mute)
                .append(", \"solo\": ").append(v.solo)
                .append(", \"stepOffset\": ")
                .append(d(v.startStepOffset, 0.0, -4096.0, 4096.0))
                .append(", \"durationSteps\": ")
                .append(d(v.durationSteps, 0.0, 0.0, 4096.0))
                .append(", \"trimStart\": ")
                .append(d(v.trimStartSec, 0.0, 0.0, 86400.0))
                .append(", \"trimEnd\": ")
                .append(if (v.trimEndSec < 0) -1.0
                    else d(v.trimEndSec, -1.0, 0.0, 86400.0))
                .append(", \"params\": ").append(paramsJson(v.params))
                .append(", \"effectStack\": ").append(stackJson(v.effectStack))
                .append(", \"fadeIn\": ").append(d(v.fadeInSec, 0.0, 0.0, 30.0))
                .append(", \"fadeOut\": ").append(d(v.fadeOutSec, 0.0, 0.0, 30.0))
                .append(", \"ownEffects\": ").append(v.ownEffects).append("}")
        }
        sb.append("],\n  \"userVocalPresets\": [")
        for ((ui, u) in project.userVocalPresets.withIndex()) {
            if (ui > 0) sb.append(", ")
            sb.append("{\"name\": ").append(jsonString(u.name))
                .append(", \"basePreset\": ").append(jsonString(u.basePreset.name))
                .append(", \"params\": ").append(paramsJson(u.params)).append("}")
        }
        sb.append("],\n  \"sampleTracks\": [")
        for ((si, s) in project.sampleTracks.withIndex()) {
            if (si > 0) sb.append(", ")
            sb.append("{\"id\": ").append(s.id)
                .append(", \"name\": ").append(jsonString(s.name))
                .append(", \"volume\": ").append(f(s.volume, 0.9f, 0f, 10f))
                .append(", \"pan\": ").append(f(s.pan, 0f, -1f, 1f))
                .append(", \"mute\": ").append(s.mute)
                .append(", \"solo\": ").append(s.solo).append("}")
        }
        sb.append("],\n  \"audioClips\": [")
        for ((ai, a) in project.audioClips.withIndex()) {
            if (ai > 0) sb.append(", ")
            sb.append("{\"file\": ").append(jsonString(a.fileName))
                .append(", \"name\": ").append(jsonString(a.displayName))
                .append(", \"bar\": ").append(i(a.startBar, 0, 1023))
                .append(", \"stepOffset\": ")
                .append(d(a.startStepOffset, 0.0, -4096.0, 4096.0))
                .append(", \"trimStart\": ")
                .append(d(a.trimStartSec, 0.0, 0.0, 86400.0))
                .append(", \"trimEnd\": ")
                .append(if (a.trimEndSec < 0) -1.0
                    else d(a.trimEndSec, -1.0, 0.0, 86400.0))
                .append(", \"loops\": ").append(i(a.loopCount, 1, 64))
                .append(", \"volume\": ").append(f(a.volume, 0.9f, 0f, 10f))
                .append(", \"pan\": ").append(f(a.pan, 0f, -1f, 1f))
                .append(", \"pitch\": ").append(d(a.pitchSemitones, 0.0, -24.0, 24.0))
                .append(", \"speed\": ").append(d(a.speed, 1.0, 0.25, 4.0))
                .append(", \"useVocalPreset\": ").append(a.useVocalPreset)
                .append(", \"preset\": ").append(jsonString(a.preset.name))
                .append(", \"params\": ").append(paramsJson(a.params))
                .append(", \"delaySend\": ").append(f(a.delaySend, 0f, 0f, 1f))
                .append(", \"reverbSend\": ").append(f(a.reverbSend, 0f, 0f, 1f))
                .append(", \"chorusSend\": ").append(f(a.chorusSend, 0f, 0f, 1f))
                .append(", \"duration\": ").append(d(a.durationSec, 0.0, 0.0, 86400.0))
                .append(", \"fadeIn\": ").append(d(a.fadeInSec, 0.0, 0.0, 86400.0))
                .append(", \"fadeOut\": ").append(d(a.fadeOutSec, 0.0, 0.0, 86400.0))
                .append(", \"reversed\": ").append(a.reversed)
                .append(", \"stretch\": ").append(d(a.stretch, 1.0, 0.25, 4.0))
                .append(", \"rowId\": ").append(a.rowId)
                .append(", \"mute\": ").append(a.mute)
                .append(", \"solo\": ").append(a.solo).append("}")
        }
        sb.append("],\n  \"beatboxLayers\": [")
        for ((li, layer) in project.beatboxLayers.withIndex()) {
            if (li > 0) sb.append(", ")
            sb.append("{\"id\": ").append(layer.id)
                .append(", \"name\": ").append(jsonString(layer.name))
                .append(", \"mute\": ").append(layer.mute)
                .append(", \"solo\": ").append(layer.solo).append("}")
        }
        sb.append("],\n  \"userSoundPresets\": [")
        for ((ui, u) in project.userSoundPresets.withIndex()) {
            if (ui > 0) sb.append(", ")
            sb.append("{\"name\": ").append(jsonString(u.name))
                .append(", \"instrument\": ").append(jsonString(u.instrument.name))
                .append(", \"shape\": ").append(shapeJson(u.shape))
                .append(", \"drive\": ").append(f(u.drive, 0.25f, 0f, 1f))
                .append(", \"cutoff\": ").append(f(u.cutoff, 0.75f, 0f, 1f))
                .append(", \"delaySend\": ").append(f(u.delaySend, 0f, 0f, 1f))
                .append(", \"reverbSend\": ").append(f(u.reverbSend, 0.12f, 0f, 1f))
                .append(", \"chorusSend\": ").append(f(u.chorusSend, 0f, 0f, 1f)).append("}")
        }
        sb.append("]\n}\n")
        return cleanJsonNumbers(sb.toString())
    }

    /**
     * A poisoned in-memory value (NaN/Infinity from any path)
     * must never be written as invalid JSON that load() then
     * refuses. Only bare number tokens are replaced — quoted
     * names like "NaN" are untouched.
     */
    private fun cleanJsonNumbers(json: String): String =
        json.replace(
            Regex("(?<=[:\\[,])\\s*-?(?:NaN|Infinity)(?=[,\\]}])"), " 0")

    /** Effect layers in order (3.22). Old songs have none: empty. */
    private fun stackJson(layers: List<VocalEffectLayer>): String {
        val sb = StringBuilder("[")
        for ((i, layer) in layers.take(VocalStack.MAX_LAYERS).withIndex()) {
            if (i > 0) sb.append(", ")
            sb.append("{\"name\": ").append(jsonString(layer.name))
                .append(", \"preset\": ").append(jsonString(layer.preset.name))
                .append(", \"bypass\": ").append(layer.bypass)
                .append(", \"params\": ").append(paramsJson(layer.params))
                .append("}")
        }
        return sb.append("]").toString()
    }

    private fun stackFrom(value: Any?): MutableList<VocalEffectLayer> {
        val out = mutableListOf<VocalEffectLayer>()
        val list = value as? List<*> ?: return out
        for (item in list) {
            if (out.size >= VocalStack.MAX_LAYERS) break
            val map = item as? Map<*, *> ?: continue
            val preset = try {
                VocalPreset.valueOf(map.str("preset", "CLEAN"))
            } catch (e: IllegalArgumentException) {
                VocalPreset.CLEAN
            }
            out.add(
                VocalEffectLayer(
                    name = map.str("name", preset.displayName),
                    preset = preset,
                    params = paramsFrom(
                        map["params"] as? Map<*, *>,
                        VocalChain.paramsFor(preset)
                    ),
                    bypass = map.bool("bypass", false)
                )
            )
        }
        return out
    }

    private fun paramsJson(raw: VocalParams): String {
        val p = raw.sanitizedCopy()
        return ("{\"cluster\": ${p.cluster}, \"grit\": ${p.grit}, \"metal\": ${p.metal}, " +
            "\"space\": ${p.space}, \"monster\": ${p.monster}, \"words\": ${p.words}, " +
            "\"pitchShift\": ${p.pitchShift}, \"formantShift\": ${p.formantShift}, " +
            "\"toneEq\": ${p.toneEq}, \"distortionAmount\": ${p.distortionAmount}, " +
            "\"distortionType\": " + jsonString(p.distortionType.name) + ", " +
            "\"correctionStrength\": ${p.correctionStrength}, " +
            "\"correctionSpeed\": ${p.correctionSpeed}, " +
            "\"correctionKey\": ${p.correctionKey}, " +
            "\"correctionMinor\": ${p.correctionMinor}, " +
            "\"harmonizer\": ${p.harmonizer}, \"flanger\": ${p.flanger}, " +
            "\"phaser\": ${p.phaser}, \"gateAmount\": ${p.gateAmount}, " +
            "\"deEss\": ${p.deEss}, \"breathReduce\": ${p.breathReduce}, " +
            "\"humRemove\": ${p.humRemove}, \"clickReduce\": ${p.clickReduce}, " +
            "\"telephone\": ${p.telephone}, \"megaphone\": ${p.megaphone}, " +
            "\"whisperEnhance\": ${p.whisperEnhance}, " +
            "\"growlEnhance\": ${p.growlEnhance}, \"reverse\": ${p.reverse}, " +
            "\"stutter\": ${p.stutter}, \"vocoderAmount\": ${p.vocoderAmount}, " +
            "\"normalize\": ${p.normalize}, " +
            "\"chorusAmount\": ${p.chorusAmount}, " +
            "\"reverbAmount\": ${p.reverbAmount}, " +
            "\"delayAmount\": ${p.delayAmount}, " +
            "\"ringModAmount\": ${p.ringModAmount}, " +
            "\"bitcrushAmount\": ${p.bitcrushAmount}, " +
            "\"correctionKeepFormant\": ${p.correctionKeepFormant}, " +
            "\"breathiness\": ${p.breathiness}, " +
            "\"pitcherMix\": ${p.pitcherMix}}")
    }

    private fun shapeJson(raw: SoundShape): String {
        val sh = raw.sanitized()
        return ("{\"distortion\": ${sh.distortion}, \"distortionType\": " +
            jsonString(sh.distortionType.name) +
            ", \"pitchSemitones\": ${sh.pitchSemitones}, \"fineCents\": ${sh.fineCents}" +
            ", \"octave\": ${sh.octave}, \"tone\": ${sh.tone}" +
            ", \"resonance\": ${sh.resonance}, \"attackScale\": ${sh.attackScale}" +
            ", \"lengthScale\": ${sh.lengthScale}, \"warmth\": ${sh.warmth}" +
            ", \"glide\": ${sh.glide}, \"detuneWidth\": ${sh.detuneWidth}" +
            ", \"sidechain\": ${sh.sidechain}, \"sustain\": ${sh.sustain}" +
            ", \"lfoAmount\": ${sh.lfoAmount}, \"lfoRate\": ${sh.lfoRate}" +
            ", \"gateAmount\": ${sh.gateAmount}, \"stutterAmount\": ${sh.stutterAmount}}")
    }

    private fun shapeFrom(map: Map<*, *>?): SoundShape {
        if (map == null) return SoundShape()
        val type = try {
            DistortionType.valueOf(map.str("distortionType", "GRIT"))
        } catch (e: IllegalArgumentException) {
            DistortionType.GRIT
        }
        return SoundShape(
            distortion = map.dbl("distortion", 0.0).toFloat().coerceIn(0f, 1f),
            distortionType = type,
            pitchSemitones = map.dbl("pitchSemitones", 0.0).coerceIn(-24.0, 24.0),
            fineCents = map.dbl("fineCents", 0.0).coerceIn(-100.0, 100.0),
            octave = map.dbl("octave", 0.0).toInt().coerceIn(-2, 2),
            tone = map.dbl("tone", 0.0).toFloat().coerceIn(-1f, 1f),
            resonance = map.dbl("resonance", 0.25).toFloat().coerceIn(0f, 1f),
            attackScale = map.dbl("attackScale", 1.0).toFloat().coerceIn(0.05f, 8f),
            lengthScale = map.dbl("lengthScale", 1.0).toFloat().coerceIn(0.05f, 6f),
            warmth = map.dbl("warmth", 0.0).toFloat().coerceIn(0f, 1f),
            glide = map.dbl("glide", 0.0).toFloat().coerceIn(0f, 1f),
            detuneWidth = map.dbl("detuneWidth", 1.0).toFloat().coerceIn(0f, 2.5f),
            sidechain = map.dbl("sidechain", 0.68).toFloat().coerceIn(0f, 1f),
            sustain = map.dbl("sustain", -1.0).toFloat().coerceIn(-1f, 1f),
            lfoAmount = map.dbl("lfoAmount", 0.0).toFloat().coerceIn(0f, 1f),
            lfoRate = map.dbl("lfoRate", 0.35).toFloat().coerceIn(0f, 1f),
            gateAmount = map.dbl("gateAmount", 0.0).toFloat().coerceIn(0f, 1f),
            stutterAmount = map.dbl("stutterAmount", 0.0).toFloat().coerceIn(0f, 1f)
        )
    }

    /** "My Sounds" as standalone JSON, so they can live outside one song. */
    fun saveUserSoundPresets(presets: List<UserSoundPreset>): String {
        val holder = Project(userSoundPresets = presets.map { it.copy() }.toMutableList())
        return save(holder)
    }

    fun loadUserSoundPresets(json: String): List<UserSoundPreset> =
        load(json).userSoundPresets

    private fun paramsFrom(map: Map<*, *>?, fallback: VocalParams): VocalParams {
        if (map == null) return fallback
        val p = fallback.copy()
        p.cluster = map.dbl("cluster", p.cluster.toDouble()).toFloat()
        p.grit = map.dbl("grit", p.grit.toDouble()).toFloat()
        p.metal = map.dbl("metal", p.metal.toDouble()).toFloat()
        p.space = map.dbl("space", p.space.toDouble()).toFloat()
        p.monster = map.dbl("monster", p.monster.toDouble()).toFloat()
        p.words = map.dbl("words", p.words.toDouble()).toFloat()
        p.pitchShift = map.dbl("pitchShift", p.pitchShift)
        p.formantShift = map.dbl("formantShift", p.formantShift)
        p.toneEq = map.dbl("toneEq", p.toneEq.toDouble()).toFloat()
        p.distortionAmount = map.dbl("distortionAmount", p.distortionAmount.toDouble()).toFloat()
        p.distortionType = try {
            DistortionType.valueOf(map.str("distortionType", p.distortionType.name))
        } catch (e: Exception) { p.distortionType }
        p.correctionStrength = map.dbl("correctionStrength", p.correctionStrength.toDouble()).toFloat()
        p.correctionSpeed = map.dbl("correctionSpeed", p.correctionSpeed.toDouble()).toFloat()
        p.correctionKey = map.dbl("correctionKey", p.correctionKey.toDouble()).toInt().coerceIn(0, 11)
        p.correctionMinor = map.bool("correctionMinor", p.correctionMinor)
        p.harmonizer = map.dbl("harmonizer", p.harmonizer.toDouble()).toFloat()
        p.flanger = map.dbl("flanger", p.flanger.toDouble()).toFloat()
        p.phaser = map.dbl("phaser", p.phaser.toDouble()).toFloat()
        p.gateAmount = map.dbl("gateAmount", p.gateAmount.toDouble()).toFloat()
        p.deEss = map.dbl("deEss", p.deEss.toDouble()).toFloat()
        p.breathReduce = map.dbl("breathReduce", p.breathReduce.toDouble()).toFloat()
        p.humRemove = map.dbl("humRemove", p.humRemove.toDouble()).toFloat()
        p.clickReduce = map.dbl("clickReduce", p.clickReduce.toDouble()).toFloat()
        p.telephone = map.dbl("telephone", p.telephone.toDouble()).toFloat()
        p.megaphone = map.dbl("megaphone", p.megaphone.toDouble()).toFloat()
        p.whisperEnhance = map.dbl("whisperEnhance", p.whisperEnhance.toDouble()).toFloat()
        p.growlEnhance = map.dbl("growlEnhance", p.growlEnhance.toDouble()).toFloat()
        p.reverse = map.bool("reverse", p.reverse)
        p.stutter = map.dbl("stutter", p.stutter.toDouble()).toFloat()
        p.vocoderAmount = map.dbl("vocoderAmount", p.vocoderAmount.toDouble()).toFloat()
        p.normalize = map.bool("normalize", p.normalize)
        // Own-knob amounts: old songs have none, so they keep
        // following the preset (-1), sounding exactly as before.
        p.chorusAmount = map.dbl("chorusAmount", p.chorusAmount.toDouble()).toFloat()
        p.reverbAmount = map.dbl("reverbAmount", p.reverbAmount.toDouble()).toFloat()
        p.delayAmount = map.dbl("delayAmount", p.delayAmount.toDouble()).toFloat()
        p.ringModAmount = map.dbl("ringModAmount", p.ringModAmount.toDouble()).toFloat()
        p.bitcrushAmount = map.dbl("bitcrushAmount", p.bitcrushAmount.toDouble()).toFloat()
        p.correctionKeepFormant = map.bool(
            "correctionKeepFormant", p.correctionKeepFormant)
        // Voice Pitcher (3.24): old songs have none, so they keep
        // no added air and full effect mix, sounding as before.
        p.breathiness = map.dbl("breathiness", p.breathiness.toDouble())
            .toFloat().coerceIn(0f, 1f)
        p.pitcherMix = map.dbl("pitcherMix", p.pitcherMix.toDouble())
            .toFloat().coerceIn(0f, 1f)
        return p.sanitizedCopy()
    }

    fun toJson(project: Project): String = save(project)
    fun fromJson(json: String): Project = load(json)

    fun load(json: String): Project {
        val root = JsonParser(json).parse() as? Map<*, *>
            ?: throw IllegalArgumentException("Project file is not a JSON object")
        // List caps (cross-share, Dec 20): a damaged/fake file
        // claiming hundreds of thousands of things is refused
        // plainly before it can freeze or OOM the phone. Real
        // songs are nowhere near these ceilings.
        fun cap(key: String, max: Int) {
            if (root.list(key).size > max) {
                throw IllegalArgumentException(
                    "This project file claims ${root.list(key).size} " +
                        "$key, which is not a real song file — it " +
                        "looks damaged. Nothing was loaded."
                )
            }
        }
        cap("patterns", 1024)
        cap("blocks", 8192)
        cap("sections", 4096)
        cap("automation", 1024)
        cap("vocalTracks", 512)
        cap("vocalClips", 4096)
        cap("userVocalPresets", 1024)
        cap("audioClips", 4096)
        cap("sampleTracks", 512)
        cap("beatboxLayers", 1024)
        cap("userSoundPresets", 1024)
        if ((root["busLevels"] as? Map<*, *>)?.size?.let { it > 1024 } == true) {
            throw IllegalArgumentException(
                "This project file claims too many bus levels — " +
                    "it looks damaged. Nothing was loaded."
            )
        }
        val project = Project(
            name = root.str("name", "Untitled"),
            bpm = root.dbl("bpm", 140.0).coerceIn(10.0, 1000.0),
            patterns = mutableListOf(),
            blocks = mutableListOf(),
            vocalClips = mutableListOf(),
            masterVolume = root.dbl("masterVolume", 0.9).toFloat().coerceIn(0f, 10f),
            swing = root.dbl("swing", 0.0).toFloat().coerceIn(0f, 0.6f),
            humanize = root.dbl("humanize", 0.0).toFloat().coerceIn(0f, 1f),
            masterPreset = root.str("masterPreset", "Streaming"),
            exportNormalize = root.bool("exportNormalize", true),
            exportFadeOut = root.bool("exportFadeOut", false),
            stepsPerBar = root.dbl("stepsPerBar", 16.0).toInt().coerceIn(4, 32),
            vocalLatencyMs = root.dbl("vocalLatencyMs", 0.0).coerceIn(-4000.0, 4000.0),
            musicMute = root.bool("musicMute", false),
            musicSolo = root.bool("musicSolo", false),
            vocalMute = root.bool("vocalMute", false),
            vocalSolo = root.bool("vocalSolo", false),
            musicOffsetMs = root.dbl("musicOffsetMs", 0.0).coerceIn(-4000.0, 4000.0),
            loopRegionOn = root.bool("loopRegionOn", false),
            loopRegionStartStep = root.dbl("loopRegionStartStep", 0.0)
                .toInt().coerceIn(0, 4096),
            loopRegionEndStep = root.dbl("loopRegionEndStep", 16.0)
                .toInt().coerceIn(1, 4096)
        )
        for (sAny in root.list("sections")) {
            val sec = sAny as? Map<*, *> ?: continue
            project.sections.add(
                SectionLabel(sec.dbl("bar", 0.0).toInt().coerceIn(0, 1023), sec.str("name", "Section"))
            )
        }
        for (aAny in root.list("automation")) {
            val laneMap = aAny as? Map<*, *> ?: continue
            if (laneMap.list("points").size > 100000) {
                throw IllegalArgumentException(
                    "This project file claims too many automation " +
                        "points — it looks damaged. Nothing was loaded."
                )
            }
            val lane = AutomationLane(
                laneMap.dbl("channel", 0.0).toInt().coerceIn(0, 4095),
                laneMap.str("param", "volume")
            )
            for (pAny in laneMap.list("points")) {
                val pt = pAny as? Map<*, *> ?: continue
                lane.points.add(
                    AutoPoint(
                        pt.dbl("step", 0.0).coerceIn(0.0, 1000000.0),
                        pt.dbl("value", 0.0).toFloat().coerceIn(-10f, 10f)
                    )
                )
            }
            project.automation.add(lane)
        }
        (root["busLevels"] as? Map<*, *>)?.forEach { (k, v) ->
            if (k is String && v is Number) {
                val level = v.toFloat()
                project.busLevels[k] =
                    if (level.isFinite()) level.coerceIn(0f, 10f) else 0f
            }
        }
        var totalLoadedChannels = 0
        for (pAny in root.list("patterns")) {
            val p = pAny as? Map<*, *> ?: continue
            // Load safety only (v2.3.4): rows are uncapped when you
            // make music, but a damaged/fake file claiming millions
            // of rows must not freeze the phone. Refuse it plainly.
            val claimedChannels = p.list("channels").size
            totalLoadedChannels += claimedChannels
            if (claimedChannels > MAX_LOAD_CHANNELS_PER_PATTERN ||
                totalLoadedChannels > MAX_LOAD_CHANNELS_TOTAL
            ) {
                throw IllegalArgumentException(
                    "This project file claims $claimedChannels channel " +
                        "rows in one pattern, which is not a real song " +
                        "file — it looks damaged. Nothing was loaded."
                )
            }
            val pattern = Pattern(
                name = p.str("name", "Pattern"),
                // A saved length is preserved exactly (old 16-step
                // songs stay 16); a missing one is an old file, so
                // it means the old 16-step grid, not the new default.
                lengthSteps = p.dbl("lengthSteps", 16.0).toInt().coerceIn(1, 4096),
                channels = mutableListOf()
            )
            for (cAny in p.list("channels")) {
                val c = cAny as? Map<*, *> ?: continue
                val instrument = try {
                    InstrumentId.valueOf(c.str("instrument", "KICK"))
                } catch (e: IllegalArgumentException) {
                    InstrumentId.KICK
                }
                val channel = Channel(
                    instrument = instrument,
                    notes = mutableListOf(),
                    volume = c.dbl("volume", 0.85).toFloat().coerceIn(0f, 10f),
                    pan = c.dbl("pan", 0.0).toFloat().coerceIn(-1f, 1f),
                    mute = c.bool("mute", false),
                    solo = c.bool("solo", false),
                    drive = c.dbl("drive", 0.25).toFloat().coerceIn(0f, 1f),
                    cutoff = c.dbl("cutoff", 0.75).toFloat().coerceIn(0f, 1f),
                    delaySend = c.dbl("delaySend", 0.0).toFloat().coerceIn(0f, 1f),
                    reverbSend = c.dbl("reverbSend", 0.12).toFloat().coerceIn(0f, 1f),
                    chorusSend = c.dbl("chorusSend", 0.0).toFloat().coerceIn(0f, 1f),
                    sampleFileName = (c["sampleFile"] as? String)?.takeIf { it.isNotBlank() },
                    sampleDisplayName = c.str("sampleName", ""),
                    sampleRootMidi = c.dbl("sampleRoot", 60.0).toInt().coerceIn(0, 127),
                    name = c.str("name", ""),
                    shape = shapeFrom(c["shape"] as? Map<*, *>),
                    eqLow = c.dbl("eqLow", 0.0).toFloat().coerceIn(-1f, 1f),
                    eqMid = c.dbl("eqMid", 0.0).toFloat().coerceIn(-1f, 1f),
                    eqHigh = c.dbl("eqHigh", 0.0).toFloat().coerceIn(-1f, 1f),
                    compAmount = c.dbl("compAmount", 0.0).toFloat().coerceIn(0f, 1f),
                    bus = c.str("bus", "")
                )
                if (c.list("notes").size > 100000) {
                    throw IllegalArgumentException(
                        "This project file claims " +
                            "${c.list("notes").size} notes on one row, " +
                            "which is not a real song file — it looks " +
                            "damaged. Nothing was loaded."
                    )
                }
                for (nAny in c.list("notes")) {
                    val n = nAny as? Map<*, *> ?: continue
                    channel.notes.add(
                        NoteEvent(
                            startStep = n.dbl("start", 0.0)
                                .coerceIn(0.0, 4096.0),
                            lengthSteps = n.dbl("length", 1.0)
                                .coerceIn(0.01, 4096.0),
                            midi = n.dbl("midi", 36.0).toInt()
                                .coerceIn(0, 127),
                            velocity = n.dbl("velocity", 0.9).toFloat()
                                .coerceIn(0f, 2f),
                            sampleOffsetSec = n.dbl("sampleOffset", -1.0)
                                .coerceIn(-1.0, 86400.0),
                            layerId = n.dbl("layer", 0.0).toInt()
                                .coerceIn(-100000, 100000),
                            blockPitch = n.dbl("blockPitch", 0.0).coerceIn(-24.0, 24.0),
                            blockTone = n.dbl("blockTone", 0.0).toFloat().coerceIn(-1f, 1f),
                            blockDistortion = n.dbl("blockDistortion", -1.0).toFloat()
                                .coerceIn(-1f, 1f),
                            blockLength = n.dbl("blockLength", 1.0).coerceIn(0.05, 8.0),
                            blockPan = n.dbl("blockPan", 0.0).toFloat().coerceIn(-1f, 1f),
                            blockDistortionType = try {
                                val t = n["blockDistortionType"] as? String
                                if (t.isNullOrEmpty()) null else DistortionType.valueOf(t)
                            } catch (e: Exception) { null },
                            // Held Tone (v2.3.7). Old songs have none
                            // of these and load as normal blocks.
                            held = n.bool("held", false),
                            heldBendSemitones = n.dbl("heldBend", 0.0)
                                .coerceIn(-36.0, 36.0),
                            heldBendShape = try {
                                HeldBendShape.valueOf(
                                    n.str("heldShape", "STRAIGHT"))
                            } catch (e: Exception) {
                                HeldBendShape.STRAIGHT
                            },
                            heldSustain = n.dbl("heldSustain", 0.92)
                                .toFloat().coerceIn(0f, 1f),
                            heldAttackSec = n.dbl("heldAttack", 0.05)
                                .coerceIn(0.001, 4.0),
                            heldReleaseSec = n.dbl("heldRelease", 0.45)
                                .coerceIn(0.01, 6.0),
                            heldVibrato = n.dbl("heldVibrato", 0.0)
                                .toFloat().coerceIn(0f, 1f),
                            heldVibratoRateHz = n.dbl("heldVibratoRate", 5.0)
                                .coerceIn(0.1, 12.0),
                            heldLoopSample = n.bool("heldLoopSample", true)
                        )
                    )
                }
                pattern.channels.add(channel)
            }
            // Channels are rows: as many as the song has (no limit),
            // any instruments, duplicates allowed. Old projects have
            // the ten core rows and load as-is; a 40-row song loads
            // with all 40 rows — loading never truncates rows.
            if (pattern.channels.isEmpty()) {
                pattern.channels.addAll(Channel.defaultChannels())
            }
            // Pre-V3 projects always had the ten core rows; pad missing ones
            // so old songs open with the full grid they were made on.
            if (root.dbl("version", 1.0) < 3.0) {
                for (core in InstrumentId.CORE) {
                    if (pattern.channels.none { it.instrument == core }) {
                        pattern.channels.add(Channel.defaultFor(core))
                    }
                }
            }
            project.patterns.add(pattern)
        }
        if (project.patterns.isEmpty()) project.patterns.add(Pattern())
        for (bAny in root.list("blocks")) {
            val b = bAny as? Map<*, *> ?: continue
            project.blocks.add(
                Block(
                    b.dbl("pattern", 0.0).toInt().coerceIn(0, 100000),
                    b.dbl("bar", 0.0).toInt().coerceIn(0, 1023)
                )
            )
        }
        for (tAny in root.list("vocalTracks")) {
            val t = tAny as? Map<*, *> ?: continue
            val preset = try {
                VocalPreset.valueOf(t.str("preset", "CLASSIC_HELLEKTRO"))
            } catch (e: IllegalArgumentException) {
                VocalPreset.CLASSIC_HELLEKTRO
            }
            project.vocalTracks.add(
                VocalTrack(
                    id = t.dbl("id", 1.0).toInt(),
                    name = t.str("name", "Vocal"),
                    volume = t.dbl("volume", 0.9).toFloat().coerceIn(0f, 10f),
                    pan = t.dbl("pan", 0.0).toFloat().coerceIn(-1f, 1f),
                    mute = t.bool("mute", false),
                    solo = t.bool("solo", false),
                    preset = preset,
                    params = paramsFrom(
                        t["params"] as? Map<*, *>, VocalChain.paramsFor(preset)
                    ),
                    offsetMs = t.dbl("offsetMs", 0.0).coerceIn(-4000.0, 4000.0),
                    speed = t.dbl("speed", 1.0).coerceIn(0.5, 1.5),
                    effectStack = stackFrom(t["effectStack"])
                )
            )
        }
        for (vAny in root.list("vocalClips")) {
            val v = vAny as? Map<*, *> ?: continue
            val preset = try {
                VocalPreset.valueOf(v.str("preset", "CLASSIC_HELLEKTRO"))
            } catch (e: IllegalArgumentException) {
                VocalPreset.CLASSIC_HELLEKTRO
            }
            project.vocalClips.add(
                VocalClip(
                    fileName = v.str("file", ""),
                    startBar = v.dbl("bar", 0.0).toInt().coerceIn(0, 1023),
                    preset = preset,
                    volume = v.dbl("volume", 0.9).toFloat().coerceIn(0f, 10f),
                    params = paramsFrom(v["params"] as? Map<*, *>, VocalChain.paramsFor(preset)),
                    trackId = v.dbl("track", 1.0).toInt(),
                    mute = v.bool("mute", false),
                    solo = v.bool("solo", false),
                    // Old files have none of these: on the bar,
                    // whole recording, length from the audio.
                    startStepOffset = v.dbl("stepOffset", 0.0)
                        .coerceIn(-4096.0, 4096.0),
                    durationSteps = v.dbl("durationSteps", 0.0)
                        .coerceIn(0.0, 4096.0),
                    trimStartSec = v.dbl("trimStart", 0.0)
                        .coerceIn(0.0, 86400.0),
                    trimEndSec = v.dbl("trimEnd", -1.0)
                        .let { if (it < 0) -1.0 else it.coerceAtMost(86400.0) },
                    effectStack = stackFrom(v["effectStack"]),
                    // 3.26 clip editing; old songs have none of
                    // these and load exactly as before.
                    fadeInSec = v.dbl("fadeIn", 0.0).coerceIn(0.0, 30.0),
                    fadeOutSec = v.dbl("fadeOut", 0.0).coerceIn(0.0, 30.0),
                    ownEffects = v.bool("ownEffects", false)
                )
            )
        }
        for (uAny in root.list("userVocalPresets")) {
            val u = uAny as? Map<*, *> ?: continue
            val base = try {
                VocalPreset.valueOf(u.str("basePreset", "CLASSIC_HELLEKTRO"))
            } catch (e: IllegalArgumentException) {
                VocalPreset.CLASSIC_HELLEKTRO
            }
            project.userVocalPresets.add(
                UserVocalPreset(
                    name = u.str("name", "My Preset"),
                    basePreset = base,
                    params = paramsFrom(u["params"] as? Map<*, *>, VocalChain.paramsFor(base))
                )
            )
        }
        for (sAny in root.list("sampleTracks")) {
            val s = sAny as? Map<*, *> ?: continue
            val id = s.dbl("id", 0.0).toInt()
            if (id == 0 || project.sampleTracks.any { it.id == id }) continue
            project.sampleTracks.add(
                SampleTrack(
                    id = id,
                    name = s.str("name", "Samples"),
                    volume = s.dbl("volume", 0.9).toFloat().coerceIn(0f, 10f),
                    pan = s.dbl("pan", 0.0).toFloat().coerceIn(-1f, 1f),
                    mute = s.bool("mute", false),
                    solo = s.bool("solo", false)
                )
            )
        }
        for (aAny in root.list("audioClips")) {
            val a = aAny as? Map<*, *> ?: continue
            val preset = try {
                VocalPreset.valueOf(a.str("preset", "CLEAN"))
            } catch (e: IllegalArgumentException) {
                VocalPreset.CLEAN
            }
            val fileName = a.str("file", "")
            if (fileName.isBlank()) continue
            project.audioClips.add(
                AudioClip(
                    fileName = fileName,
                    displayName = a.str("name", fileName),
                    startBar = a.dbl("bar", 0.0).toInt().coerceIn(0, 1023),
                    startStepOffset = a.dbl("stepOffset", 0.0)
                        .coerceIn(-4096.0, 4096.0),
                    trimStartSec = a.dbl("trimStart", 0.0)
                        .coerceIn(0.0, 86400.0),
                    trimEndSec = a.dbl("trimEnd", -1.0)
                        .let { if (it < 0) -1.0 else it.coerceAtMost(86400.0) },
                    loopCount = a.dbl("loops", 1.0).toInt().coerceIn(1, 64),
                    volume = a.dbl("volume", 0.9).toFloat().coerceIn(0f, 10f),
                    pan = a.dbl("pan", 0.0).toFloat().coerceIn(-1f, 1f),
                    pitchSemitones = a.dbl("pitch", 0.0).coerceIn(-24.0, 24.0),
                    speed = a.dbl("speed", 1.0).coerceIn(0.25, 4.0),
                    useVocalPreset = a.bool("useVocalPreset", false),
                    preset = preset,
                    params = paramsFrom(a["params"] as? Map<*, *>, VocalChain.paramsFor(preset)),
                    delaySend = a.dbl("delaySend", 0.0).toFloat().coerceIn(0f, 1f),
                    reverbSend = a.dbl("reverbSend", 0.0).toFloat().coerceIn(0f, 1f),
                    chorusSend = a.dbl("chorusSend", 0.0).toFloat().coerceIn(0f, 1f),
                    durationSec = a.dbl("duration", 0.0).coerceIn(0.0, 86400.0),
                    fadeInSec = a.dbl("fadeIn", 0.0).coerceIn(0.0, 86400.0),
                    fadeOutSec = a.dbl("fadeOut", 0.0).coerceIn(0.0, 86400.0),
                    reversed = a.bool("reversed", false),
                    stretch = a.dbl("stretch", 1.0).coerceIn(0.25, 4.0),
                    // 3.31 sample rows; old songs: rowId 0 playlist.
                    rowId = a.dbl("rowId", 0.0).toInt().let { rid ->
                        if (project.sampleTracks.any { it.id == rid }) rid else 0
                    },
                    mute = a.bool("mute", false),
                    solo = a.bool("solo", false)
                )
            )
        }
        for (lAny in root.list("beatboxLayers")) {
            val l = lAny as? Map<*, *> ?: continue
            project.beatboxLayers.add(
                BeatboxLayer(
                    id = l.dbl("id", 0.0).toInt(),
                    name = l.str("name", "Beatbox take"),
                    mute = l.bool("mute", false),
                    solo = l.bool("solo", false)
                )
            )
        }
        for (uAny in root.list("userSoundPresets")) {
            val u = uAny as? Map<*, *> ?: continue
            val inst = try {
                InstrumentId.valueOf(u.str("instrument", "BASS"))
            } catch (e: IllegalArgumentException) {
                InstrumentId.BASS
            }
            project.userSoundPresets.add(
                UserSoundPreset(
                    name = u.str("name", "My Sound"),
                    instrument = inst,
                    shape = shapeFrom(u["shape"] as? Map<*, *>),
                    drive = u.dbl("drive", 0.25).toFloat().coerceIn(0f, 1f),
                    cutoff = u.dbl("cutoff", 0.75).toFloat().coerceIn(0f, 1f),
                    delaySend = u.dbl("delaySend", 0.0).toFloat().coerceIn(0f, 1f),
                    reverbSend = u.dbl("reverbSend", 0.12).toFloat().coerceIn(0f, 1f),
                    chorusSend = u.dbl("chorusSend", 0.0).toFloat().coerceIn(0f, 1f)
                )
            )
        }
        // Old songs gain the 3 vocal grid rows here; their takes,
        // pattern and settings are not changed.
        VocalGridRows.ensureDefaultRows(project)
        return project
    }

    private fun Map<*, *>.str(key: String, default: String): String =
        (this[key] as? String) ?: default

    private fun Map<*, *>.dbl(key: String, default: Double): Double {
        // A hand-edited/corrupt file can carry 1e999, which parses
        // to Infinity; that must never enter the project (it
        // poisons renders and saves back as invalid JSON).
        val value = (this[key] as? Number)?.toDouble() ?: return default
        return if (value.isFinite()) value else default
    }

    private fun Map<*, *>.bool(key: String, default: Boolean): Boolean =
        (this[key] as? Boolean) ?: default

    private fun Map<*, *>.list(key: String): List<*> =
        (this[key] as? List<*>) ?: emptyList<Any>()

    private fun jsonString(s: String): String {
        val sb = StringBuilder()
        sb.append('"')
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c.code < 0x20) sb.append("\\u%04x".format(c.code)) else sb.append(c)
            }
        }
        sb.append('"')
        return sb.toString()
    }
}

/** Minimal JSON parser: objects, arrays, strings, numbers, booleans, null. */
private class JsonParser(private val text: String) {
    private var pos = 0

    fun parse(): Any? {
        val value = readValue(0)
        skipWhitespace()
        if (pos < text.length) {
            throw IllegalArgumentException(
                "Project file has extra data after the song (at $pos)")
        }
        return value
    }

    private fun skipWhitespace() {
        while (pos < text.length && text[pos].isWhitespace()) pos++
    }

    private fun readValue(depth: Int): Any? {
        if (depth > 100) {
            throw IllegalArgumentException(
                "Project file is nested too deeply — it looks damaged")
        }
        skipWhitespace()
        if (pos >= text.length) throw IllegalArgumentException("Unexpected end of JSON")
        return when (text[pos]) {
            '{' -> readObject(depth)
            '[' -> readArray(depth)
            '"' -> readString()
            't' -> { expect("true"); true }
            'f' -> { expect("false"); false }
            'n' -> { expect("null"); null }
            else -> readNumber()
        }
    }

    private fun expect(word: String) {
        if (!text.startsWith(word, pos)) throw IllegalArgumentException("Bad JSON at $pos")
        pos += word.length
    }

    private fun readObject(depth: Int): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        pos++ // {
        skipWhitespace()
        if (pos < text.length && text[pos] == '}') { pos++; return map }
        while (true) {
            skipWhitespace()
            val key = readString()
            skipWhitespace()
            if (pos >= text.length || text[pos] != ':') throw IllegalArgumentException("Expected ':' at $pos")
            pos++
            map[key] = readValue(depth + 1)
            skipWhitespace()
            if (pos < text.length && text[pos] == ',') { pos++; continue }
            if (pos < text.length && text[pos] == '}') { pos++; return map }
            throw IllegalArgumentException("Expected ',' or '}' at $pos")
        }
    }

    private fun readArray(depth: Int): List<Any?> {
        val list = ArrayList<Any?>()
        pos++ // [
        skipWhitespace()
        if (pos < text.length && text[pos] == ']') { pos++; return list }
        while (true) {
            list.add(readValue(depth + 1))
            skipWhitespace()
            if (pos < text.length && text[pos] == ',') { pos++; continue }
            if (pos < text.length && text[pos] == ']') { pos++; return list }
            throw IllegalArgumentException("Expected ',' or ']' at $pos")
        }
    }

    private fun readString(): String {
        if (pos >= text.length || text[pos] != '"') {
            throw IllegalArgumentException("Expected string at $pos")
        }
        pos++
        val sb = StringBuilder()
        while (pos < text.length) {
            val c = text[pos++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= text.length) break
                    when (val e = text[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('')
                        'u' -> {
                            if (pos + 4 > text.length) {
                                throw IllegalArgumentException(
                                    "Damaged \\u escape in project file")
                            }
                            val hex = text.substring(pos, pos + 4)
                            val code = hex.toIntOrNull(16)
                                ?: throw IllegalArgumentException(
                                    "Damaged \\u escape in project file")
                            sb.append(code.toChar())
                            pos += 4
                        }
                        else -> throw IllegalArgumentException(
                            "Damaged escape in project file at $pos")
                    }
                }
                else -> sb.append(c)
            }
        }
        throw IllegalArgumentException("Unterminated JSON string")
    }

    private fun readNumber(): Double {
        val start = pos
        while (pos < text.length && text[pos] in "-+0123456789.eE") pos++
        if (start == pos) throw IllegalArgumentException("Bad JSON value at $pos")
        return text.substring(start, pos).toDoubleOrNull()
            ?: throw IllegalArgumentException("Bad number in project file at $start")
    }
}

/** 16-bit PCM WAV write; read handles 16/24-bit PCM and 32-bit float, mono or stereo. */
object WavIO {

    data class WavData(val samples: FloatArray, val sampleRate: Int, val channels: Int)

    /** Interleaved stereo -> WAV bytes. */
    fun write(stereo: FloatArray, sampleRate: Int = SAMPLE_RATE): ByteArray =
        writeInterleaved(stereo, sampleRate, 2)

    fun writeMono(mono: FloatArray, sampleRate: Int = SAMPLE_RATE): ByteArray =
        writeInterleaved(mono, sampleRate, 1)

    fun writeInterleaved(samples: FloatArray, sampleRate: Int, channels: Int): ByteArray {
        require(channels in 1..2) { "Only mono or stereo WAV can be written." }
        require(sampleRate in 4000..384000) {
            "That sample rate ($sampleRate) cannot be written to a WAV."
        }
        require(samples.size <= 200_000_000) { "That audio is too long to write." }
        val dataSize = samples.size * 2
        val out = ByteArray(44 + dataSize)
        fun putAscii(offset: Int, s: String) {
            for (i in s.indices) out[offset + i] = s[i].code.toByte()
        }
        fun putInt(offset: Int, v: Int) {
            out[offset] = (v and 0xFF).toByte()
            out[offset + 1] = ((v shr 8) and 0xFF).toByte()
            out[offset + 2] = ((v shr 16) and 0xFF).toByte()
            out[offset + 3] = ((v shr 24) and 0xFF).toByte()
        }
        fun putShort(offset: Int, v: Int) {
            out[offset] = (v and 0xFF).toByte()
            out[offset + 1] = ((v shr 8) and 0xFF).toByte()
        }
        putAscii(0, "RIFF"); putInt(4, 36 + dataSize); putAscii(8, "WAVE")
        putAscii(12, "fmt "); putInt(16, 16)
        putShort(20, 1)                       // PCM
        putShort(22, channels)
        putInt(24, sampleRate)
        putInt(28, sampleRate * channels * 2) // byte rate
        putShort(32, channels * 2)            // block align
        putShort(34, 16)                      // bits per sample
        putAscii(36, "data"); putInt(40, dataSize)
        var o = 44
        for (s in samples) {
            val clamped = cleanSample(s).coerceIn(-1f, 1f)
            val v = (clamped * 32767f).toInt()
            out[o] = (v and 0xFF).toByte()
            out[o + 1] = ((v shr 8) and 0xFF).toByte()
            o += 2
        }
        return out
    }

    /** Read a WAV and mix down to mono. */
    fun read(bytes: ByteArray): FloatArray {
        val data = readFull(bytes)
        if (data.channels == 1) return data.samples
        val frames = data.samples.size / data.channels
        val mono = FloatArray(frames)
        for (i in 0 until frames) {
            var sum = 0f
            for (c in 0 until data.channels) sum += data.samples[i * data.channels + c]
            mono[i] = sum / data.channels
        }
        return mono
    }

    fun readStereo(bytes: ByteArray): FloatArray {
        val data = readFull(bytes)
        if (data.channels == 2) return data.samples
        if (data.channels == 1) {
            val stereo = FloatArray(data.samples.size * 2)
            for (i in data.samples.indices) {
                stereo[i * 2] = data.samples[i]
                stereo[i * 2 + 1] = data.samples[i]
            }
            return stereo
        }
        throw IllegalArgumentException("Unsupported channel count: ${data.channels}")
    }

    fun readFull(bytes: ByteArray): WavData {
        require(bytes.size >= 44) { "File too small to be a WAV" }
        fun ascii(offset: Int, len: Int): String =
            String(bytes, offset, len, Charsets.US_ASCII)
        fun intAt(offset: Int): Int =
            (bytes[offset].toInt() and 0xFF) or
                ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
                ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
                ((bytes[offset + 3].toInt() and 0xFF) shl 24)
        fun shortAt(offset: Int): Int =
            (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
        require(ascii(0, 4) == "RIFF" && ascii(8, 4) == "WAVE") { "Not a WAV file" }

        var audioFormat = 1
        var channels = 1
        var sampleRate = SAMPLE_RATE
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0

        var pos = 12
        while (pos + 8 <= bytes.size) {
            val chunkId = ascii(pos, 4)
            // Unsigned 32-bit size in Long maths: a damaged size
            // can never wrap negative or jump backwards.
            val chunkSize = intAt(pos + 4).toLong() and 0xFFFFFFFFL
            val body = pos + 8
            when (chunkId) {
                "fmt " -> {
                    require(chunkSize >= 16 && body + 16 <= bytes.size) {
                        "WAV format chunk is damaged"
                    }
                    audioFormat = shortAt(body)
                    channels = shortAt(body + 2)
                    sampleRate = intAt(body + 4)
                    bitsPerSample = shortAt(body + 14)
                    // WAVE_FORMAT_EXTENSIBLE (0xFFFE): real format is the
                    // first two bytes of the SubFormat GUID at offset 24.
                    if (audioFormat == 0xFFFE && chunkSize >= 40 && body + 26 <= bytes.size) {
                        audioFormat = shortAt(body + 24)
                    }
                }
                "data" -> {
                    dataOffset = body
                    dataSize = minOf(chunkSize,
                        (bytes.size - body).toLong()).toInt()
                }
            }
            val next = body + chunkSize + (chunkSize % 2)
            if (next <= pos || next > bytes.size) break
            pos = next.toInt()
        }
        require(dataOffset >= 0) { "WAV has no data chunk" }
        require(channels in 1..2) { "Only mono/stereo WAV supported" }
        require(sampleRate in 4000..384000) {
            "That WAV has a strange sample rate ($sampleRate)"
        }

        val bytesPerSample = bitsPerSample / 8
        require(bytesPerSample > 0) { "Bad bits per sample: $bitsPerSample" }
        val count = dataSize / bytesPerSample
        val samples = FloatArray(count)
        for (i in 0 until count) {
            val o = dataOffset + i * bytesPerSample
            samples[i] = when {
                audioFormat == 3 && bitsPerSample == 32 ->
                    cleanSample(Float.fromBits(intAt(o)))
                bitsPerSample == 16 -> {
                    val v = (bytes[o].toInt() and 0xFF) or (bytes[o + 1].toInt() shl 8)
                    v / 32768f
                }
                bitsPerSample == 24 -> {
                    val v = (bytes[o].toInt() and 0xFF) or
                        ((bytes[o + 1].toInt() and 0xFF) shl 8) or
                        (bytes[o + 2].toInt() shl 16)
                    v / 8388608f
                }
                bitsPerSample == 32 && audioFormat == 1 -> intAt(o) / 2147483648f
                bitsPerSample == 64 && audioFormat == 3 ->
                    Double.fromBits(
                        (intAt(o).toLong() and 0xFFFFFFFFL) or (intAt(o + 4).toLong() shl 32)
                    ).let { cleanSample(it.toFloat()) }
                bitsPerSample == 8 -> ((bytes[o].toInt() and 0xFF) - 128) / 128f
                else -> throw IllegalArgumentException(
                    "Unsupported WAV format: format=$audioFormat bits=$bitsPerSample")
            }
        }
        return WavData(samples, sampleRate, channels)
    }
}
