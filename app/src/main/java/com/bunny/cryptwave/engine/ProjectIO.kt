package com.bunny.cryptwave.engine

/**
 * Project save/load as JSON (hand-written, no dependencies) and 16-bit PCM
 * WAV read/write. Vocal clips are referenced by file name only; the audio
 * files themselves live next to the project.
 */
object ProjectIO {

    fun save(project: Project): String {
        // Vocal rows/blocks are always saved placed (old songs
        // migrate on their first save, settings exact).
        VocalGridRows.reconcileAll(project)
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"format\": \"cryptwave-project\", \"version\": 3,\n")
        sb.append("  \"name\": ").append(jsonString(project.name)).append(",\n")
        sb.append("  \"bpm\": ").append(project.bpm).append(",\n")
        sb.append("  \"masterVolume\": ").append(project.masterVolume).append(",\n")
        sb.append("  \"swing\": ").append(project.swing)
            .append(", \"humanize\": ").append(project.humanize)
            .append(", \"masterPreset\": ").append(jsonString(project.masterPreset))
            .append(", \"exportNormalize\": ").append(project.exportNormalize)
            .append(", \"exportFadeOut\": ").append(project.exportFadeOut)
            .append(", \"stepsPerBar\": ").append(project.stepsPerBar)
            .append(", \"vocalLatencyMs\": ").append(project.vocalLatencyMs)
            .append(", \"musicMuted\": ").append(project.musicMuted)
            .append(", \"vocalsMuted\": ").append(project.vocalsMuted)
            .append(", \"loopRegionOn\": ").append(project.loopRegionOn)
            .append(", \"loopStartStep\": ").append(project.loopStartStep)
            .append(", \"loopEndStep\": ").append(project.loopEndStep)
            .append(",\n")
        sb.append("  \"sections\": [")
        for ((si, sec) in project.sections.withIndex()) {
            if (si > 0) sb.append(", ")
            sb.append("{\"bar\": ").append(sec.bar.coerceIn(0, 255))
                .append(", \"name\": ").append(jsonString(sec.name)).append("}")
        }
        sb.append("],\n  \"automation\": [")
        for ((ai, lane) in project.automation.withIndex()) {
            if (ai > 0) sb.append(", ")
            sb.append("{\"channel\": ").append(lane.channelIndex)
                .append(", \"param\": ").append(jsonString(lane.param))
                .append(", \"points\": [")
            for ((pi2, pt) in lane.points.withIndex()) {
                if (pi2 > 0) sb.append(", ")
                sb.append("{\"step\": ").append(pt.songStep)
                    .append(", \"value\": ").append(pt.value).append("}")
            }
            sb.append("]}")
        }
        sb.append("],\n  \"busLevels\": {")
        for ((bi2, entry) in project.busLevels.entries.withIndex()) {
            if (bi2 > 0) sb.append(", ")
            sb.append(jsonString(entry.key)).append(": ").append(entry.value)
        }
        sb.append("},\n")
        sb.append("  \"patterns\": [\n")
        for ((pi, pattern) in project.patterns.withIndex()) {
            sb.append("    {\"name\": ").append(jsonString(pattern.name))
                .append(", \"lengthSteps\": ").append(pattern.lengthSteps.coerceIn(1, 4096))
                .append(", \"channels\": [\n")
            for ((ci, ch) in pattern.channels.withIndex()) {
                sb.append("      {\"instrument\": ").append(jsonString(ch.instrument.name))
                    .append(", \"volume\": ").append(ch.volume)
                    .append(", \"pan\": ").append(ch.pan)
                    .append(", \"mute\": ").append(ch.mute)
                    .append(", \"solo\": ").append(ch.solo)
                    .append(", \"drive\": ").append(ch.drive)
                    .append(", \"cutoff\": ").append(ch.cutoff)
                    .append(", \"delaySend\": ").append(ch.delaySend)
                    .append(", \"reverbSend\": ").append(ch.reverbSend)
                    .append(", \"chorusSend\": ").append(ch.chorusSend)
                    .append(", \"sampleFile\": ")
                    .append(if (ch.sampleFileName == null) "null" else jsonString(ch.sampleFileName!!))
                    .append(", \"sampleName\": ").append(jsonString(ch.sampleDisplayName))
                    .append(", \"sampleRoot\": ").append(ch.sampleRootMidi)
                    .append(", \"name\": ").append(jsonString(ch.name))
                    .append(", \"eqLow\": ").append(ch.eqLow)
                    .append(", \"eqMid\": ").append(ch.eqMid)
                    .append(", \"eqHigh\": ").append(ch.eqHigh)
                    .append(", \"compAmount\": ").append(ch.compAmount)
                    .append(", \"bus\": ").append(jsonString(ch.bus))
                    .append(", \"synthPatch\": ")
                    .append(if (ch.synthPatchEncoded == null) "null"
                        else jsonString(ch.synthPatchEncoded!!))
                    .append(", \"synthLayered\": ")
                    .append(if (ch.synthLayeredEncoded == null) "null"
                        else jsonString(ch.synthLayeredEncoded!!))
                    .append(", \"shape\": ").append(shapeJson(ch.shape))
                    .append(", \"notes\": [")
                for ((ni, nRaw) in ch.notes.withIndex()) {
                    if (ni > 0) sb.append(", ")
                    // Write the same clamped values load produces, so a
                    // corrupt in-memory note (held end 1e9 etc.) saves
                    // exact save->load->save (DarkTone PC share).
                    val n = nRaw.copy().also { HeldTone.sanitize(it) }
                    fun finD(v: Double, lo: Double, hi: Double, dflt: Double) =
                        if (v.isFinite()) v.coerceIn(lo, hi) else dflt
                    fun finF(v: Float, lo: Float, hi: Float, dflt: Float) =
                        if (v.isFinite()) v.coerceIn(lo, hi) else dflt
                    sb.append("{\"start\": ").append(finD(n.startStep, 0.0, 8192.0, 0.0))
                        .append(", \"length\": ").append(finD(n.lengthSteps, 0.01, 8192.0, 1.0))
                        .append(", \"midi\": ").append(n.midi.coerceIn(0, 127))
                        .append(", \"velocity\": ").append(finF(n.velocity, 0f, 1.5f, 0.9f))
                        .append(", \"sampleOffset\": ").append(finD(n.sampleOffsetSec, -1.0, 3600.0, -1.0))
                        .append(", \"layer\": ").append(n.layerId.coerceIn(0, 4096))
                        .append(", \"blockPitch\": ").append(finD(n.blockPitch, -24.0, 24.0, 0.0))
                        .append(", \"blockTone\": ").append(finF(n.blockTone, -1f, 1f, 0f))
                        .append(", \"blockDistortion\": ").append(finF(n.blockDistortion, -1f, 1f, -1f))
                        .append(", \"blockLength\": ").append(finD(n.blockLength, 0.05, 8.0, 1.0))
                        .append(", \"blockPan\": ").append(finF(n.blockPan, -1f, 1f, 0f))
                        .append(", \"blockDistortionType\": \"")
                        .append(n.blockDistortionType?.name ?: "").append("\"")
                        .append(", \"heldTone\": ").append(n.heldTone)
                        .append(", \"heldBend\": ").append(n.heldBendSemitones)
                        .append(", \"heldShape\": \"")
                        .append(n.heldBendShape.name).append("\"")
                        .append(", \"heldFadeIn\": ").append(n.heldFadeInSec)
                        .append(", \"heldFadeOut\": ").append(n.heldFadeOutSec)
                        .append("}")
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
            sb.append("{\"pattern\": ")
                .append(b.patternIndex.coerceIn(0, maxOf(0, project.patterns.size - 1)))
                .append(", \"bar\": ").append(b.startBar.coerceIn(0, 255)).append("}")
        }
        sb.append("],\n  \"vocalRows\": [")
        for ((ri, r) in project.vocalRows.withIndex()) {
            if (ri > 0) sb.append(", ")
            sb.append("{\"id\": ").append(r.id)
                .append(", \"name\": ").append(jsonString(r.name))
                .append(", \"preset\": ").append(jsonString(r.preset.name))
                .append(", \"volume\": ").append(r.volume)
                .append(", \"pan\": ").append(r.pan)
                .append(", \"mute\": ").append(r.mute)
                .append(", \"solo\": ").append(r.solo)
                .append(", \"offsetMs\": ").append(r.offsetMs)
                .append(", \"speed\": ").append(r.speed)
                .append(", \"params\": ").append(paramsJson(r.params)).append("}")
        }
        sb.append("],\n  \"vocalClips\": [")
        for ((vi, v) in project.vocalClips.withIndex()) {
            if (vi > 0) sb.append(", ")
            sb.append("{\"file\": ").append(jsonString(v.fileName))
                .append(", \"bar\": ").append(v.startBar)
                .append(", \"preset\": ").append(jsonString(v.preset.name))
                .append(", \"volume\": ").append(v.volume)
                .append(", \"name\": ").append(jsonString(v.name))
                .append(", \"pan\": ").append(v.pan)
                .append(", \"mute\": ").append(v.mute)
                .append(", \"solo\": ").append(v.solo)
                .append(", \"offsetMs\": ").append(v.offsetMs)
                .append(", \"speed\": ").append(v.speed)
                .append(", \"trackId\": ").append(v.trackId)
                .append(", \"startStepOffset\": ").append(v.startStepOffset)
                .append(", \"durationSteps\": ").append(v.durationSteps)
                .append(", \"trimStart\": ").append(v.trimStartSec)
                .append(", \"trimEnd\": ").append(v.trimEndSec)
                .append(", \"takeMute\": ").append(v.takeMute)
                .append(", \"takeSolo\": ").append(v.takeSolo)
                .append(", \"takeVolume\": ").append(v.takeVolume)
                .append(", \"bakedTake\": ").append(v.bakedTake)
                .append(", \"fadeIn\": ").append(v.fadeInSec)
                .append(", \"fadeOut\": ").append(v.fadeOutSec)
                .append(", \"effectStack\": [")
            for ((li, layer) in v.effectStack.withIndex()) {
                if (li > 0) sb.append(", ")
                sb.append("{\"name\": ").append(jsonString(layer.name))
                    .append(", \"preset\": ")
                    .append(jsonString(layer.preset.name))
                    .append(", \"bypass\": ").append(layer.bypass)
                    .append(", \"mix\": ").append(layer.mix)
                    .append(", \"params\": ")
                    .append(paramsJson(layer.params)).append("}")
            }
            sb.append("]")
                .append(", \"params\": ").append(paramsJson(v.params)).append("}")
        }
        sb.append("],\n  \"userVocalPresets\": [")
        for ((ui, u) in project.userVocalPresets.withIndex()) {
            if (ui > 0) sb.append(", ")
            sb.append("{\"name\": ").append(jsonString(u.name))
                .append(", \"basePreset\": ").append(jsonString(u.basePreset.name))
                .append(", \"params\": ").append(paramsJson(u.params)).append("}")
        }
        sb.append("],\n  \"audioClips\": [")
        for ((ai, a) in project.audioClips.withIndex()) {
            if (ai > 0) sb.append(", ")
            sb.append("{\"file\": ").append(jsonString(a.fileName))
                .append(", \"name\": ").append(jsonString(a.displayName))
                .append(", \"bar\": ").append(a.startBar)
                .append(", \"stepOffset\": ").append(a.startStepOffset)
                .append(", \"trimStart\": ").append(a.trimStartSec)
                .append(", \"trimEnd\": ").append(a.trimEndSec)
                .append(", \"loops\": ").append(a.loopCount)
                .append(", \"volume\": ").append(a.volume)
                .append(", \"pan\": ").append(a.pan)
                .append(", \"pitch\": ").append(a.pitchSemitones)
                .append(", \"speed\": ").append(a.speed)
                .append(", \"useVocalPreset\": ").append(a.useVocalPreset)
                .append(", \"preset\": ").append(jsonString(a.preset.name))
                .append(", \"params\": ").append(paramsJson(a.params))
                .append(", \"delaySend\": ").append(a.delaySend)
                .append(", \"reverbSend\": ").append(a.reverbSend)
                .append(", \"chorusSend\": ").append(a.chorusSend)
                .append(", \"duration\": ").append(a.durationSec)
                .append(", \"fadeIn\": ").append(a.fadeInSec)
                .append(", \"fadeOut\": ").append(a.fadeOutSec)
                .append(", \"reversed\": ").append(a.reversed)
                .append(", \"stretch\": ").append(a.stretch)
                .append(if (a.sampleTrackId >= 0) {
                    ", \"sampleTrackId\": " + a.sampleTrackId
                } else "").append("}")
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
                .append(", \"drive\": ").append(u.drive)
                .append(", \"cutoff\": ").append(u.cutoff)
                .append(", \"delaySend\": ").append(u.delaySend)
                .append(", \"reverbSend\": ").append(u.reverbSend)
                .append(", \"chorusSend\": ").append(u.chorusSend).append("}")
        }
                // Only written when she has sample tracks, so old
        // songs save byte-for-byte as before.
        if (project.sampleTracks.isNotEmpty()) {
        sb.append("],\n  \"sampleTracks\": [")
        for ((si, row) in project.sampleTracks.withIndex()) {
            if (si > 0) sb.append(", ")
            sb.append("{\"id\": ").append(row.id)
                .append(", \"name\": ").append(jsonString(row.name))
                .append(", \"volume\": ").append(row.volume)
                .append(", \"pan\": ").append(row.pan)
                .append(", \"mute\": ").append(row.mute)
                .append(", \"solo\": ").append(row.solo)
                .append(", \"useEffects\": ").append(row.useEffects)
                .append(", \"preset\": ").append(jsonString(row.preset.name))
                .append(", \"params\": ").append(paramsJson(row.params))
                .append("}")
        }
        }
        sb.append("]\n}\n")
        return finiteJson(sb.toString())
    }


    /**
     * A damaged in-memory value (NaN/Infinity) must never be
     * written as a bare JSON token: the file would not load
     * back (autosave included). Replace non-finite numbers
     * outside strings with a plain default for that field.
     */
    private fun finiteJson(json: String): String {
        if (!json.contains("NaN") && !json.contains("Infinity")) {
            return json
        }
        val defaults = mapOf(
            "bpm" to "120.0", "masterVolume" to "0.9",
            "volume" to "0.9", "velocity" to "0.9",
            "speed" to "1.0", "stretch" to "1.0",
            "blockLength" to "1.0", "length" to "1.0",
            "trimEnd" to "-1.0", "sampleOffset" to "-1.0",
            "sustain" to "-1.0", "blockDistortion" to "-1.0",
            "chorusAmount" to "-1.0", "delayAmount" to "-1.0",
            "reverbAmount" to "-1.0", "ringModAmount" to "-1.0",
            "bitcrushAmount" to "-1.0", "cutoff" to "0.75",
            "drive" to "0.25", "takeVolume" to "1.0",
            "mix" to "1.0", "attackScale" to "1.0",
            "lengthScale" to "1.0", "detuneWidth" to "1.0",
            "sidechain" to "0.68", "resonance" to "0.25",
            "lfoRate" to "0.35", "heldFadeIn" to "0.05",
            "heldFadeOut" to "0.25"
        )
        val out = StringBuilder(json.length)
        var i = 0
        var inString = false
        var lastKey = ""
        var lastString = ""
        var stringStart = -1
        while (i < json.length) {
            val c = json[i]
            if (inString) {
                out.append(c)
                if (c == '\\' && i + 1 < json.length) {
                    out.append(json[i + 1]); i += 2; continue
                }
                if (c == '"') {
                    inString = false
                    lastString = if (stringStart >= 0) {
                        json.substring(stringStart, i)
                    } else ""
                }
                i++; continue
            }
            if (c == '"') {
                inString = true; stringStart = i + 1
                out.append(c); i++; continue
            }
            // "key": — remember it so its value gets its default.
            if (c == ':') lastKey = lastString
            val token = when {
                json.startsWith("-Infinity", i) -> "-Infinity"
                json.startsWith("Infinity", i) -> "Infinity"
                json.startsWith("NaN", i) -> "NaN"
                else -> null
            }
            if (token != null) {
                out.append(defaults[lastKey] ?: "0.0")
                i += token.length
            } else {
                out.append(c); i++
            }
        }
        return out.toString()
    }

    private fun paramsJson(p: VocalParams): String =
        "{\"cluster\": ${p.cluster}, \"grit\": ${p.grit}, \"metal\": ${p.metal}, " +
            "\"space\": ${p.space}, \"monster\": ${p.monster}, \"words\": ${p.words}, " +
            "\"pitchShift\": ${p.pitchShift}, \"formantShift\": ${p.formantShift}, " +
            "\"toneEq\": ${p.toneEq}, \"distortionAmount\": ${p.distortionAmount}, " +
            "\"distortionType\": " + jsonString(p.distortionType.name) + ", " +
            "\"correctionStrength\": ${p.correctionStrength}, " +
            "\"correctionSpeed\": ${p.correctionSpeed}, " +
            "\"correctionKey\": ${p.correctionKey}, " +
            "\"correctionMinor\": ${p.correctionMinor}, " +
            "\"correctionScale\": " +
            jsonString(p.correctionScale.name) + ", " +
            "\"correctionFormantKeep\": ${p.correctionFormantKeep}, " +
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
            "\"delayAmount\": ${p.delayAmount}, " +
            "\"reverbAmount\": ${p.reverbAmount}, " +
            "\"ringModAmount\": ${p.ringModAmount}, " +
            "\"bitcrushAmount\": ${p.bitcrushAmount}, " +
            "\"breathiness\": ${p.breathiness}}"

    private fun shapeJson(shIn: SoundShape): String =
        shIn.sanitized().let { sh ->
        "{\"distortion\": ${sh.distortion}, \"distortionType\": " +
            jsonString(sh.distortionType.name) +
            ", \"pitchSemitones\": ${sh.pitchSemitones}, \"fineCents\": ${sh.fineCents}" +
            ", \"octave\": ${sh.octave}, \"tone\": ${sh.tone}" +
            ", \"resonance\": ${sh.resonance}, \"attackScale\": ${sh.attackScale}" +
            ", \"lengthScale\": ${sh.lengthScale}, \"warmth\": ${sh.warmth}" +
            ", \"glide\": ${sh.glide}, \"detuneWidth\": ${sh.detuneWidth}" +
            ", \"sidechain\": ${sh.sidechain}, \"sustain\": ${sh.sustain}" +
            ", \"lfoAmount\": ${sh.lfoAmount}, \"lfoRate\": ${sh.lfoRate}" +
            ", \"gateAmount\": ${sh.gateAmount}, \"stutterAmount\": ${sh.stutterAmount}}" }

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
        // Old songs have no scale: minor/major exactly as before.
        p.correctionScale = try {
            val name = map["correctionScale"] as? String
            if (name.isNullOrEmpty()) {
                if (p.correctionMinor) CorrectionScale.MINOR
                else CorrectionScale.MAJOR
            } else CorrectionScale.valueOf(name)
        } catch (e: Exception) {
            if (p.correctionMinor) CorrectionScale.MINOR
            else CorrectionScale.MAJOR
        }
        p.correctionMinor = p.correctionScale == CorrectionScale.MINOR ||
            p.correctionScale == CorrectionScale.HARMONIC_MINOR ||
            p.correctionScale == CorrectionScale.MELODIC_MINOR ||
            p.correctionScale == CorrectionScale.MINOR_PENTATONIC
        p.correctionFormantKeep =
            map.bool("correctionFormantKeep", p.correctionFormantKeep)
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
        // Separate effect amounts: missing in old songs = -1, the
        // preset/Space/Metal drives them exactly as before.
        fun ownAmount(key: String, fallback: Float): Float {
            val value = map.dbl(key, fallback.toDouble()).toFloat()
            return if (value < 0f) -1f else value.coerceIn(0f, 1f)
        }
        p.chorusAmount = ownAmount("chorusAmount", p.chorusAmount)
        p.delayAmount = ownAmount("delayAmount", p.delayAmount)
        p.reverbAmount = ownAmount("reverbAmount", p.reverbAmount)
        p.ringModAmount = ownAmount("ringModAmount", p.ringModAmount)
        p.bitcrushAmount = ownAmount("bitcrushAmount", p.bitcrushAmount)
        // Voice Pitcher breathiness: missing in old songs = 0.
        p.breathiness = map.dbl("breathiness", p.breathiness.toDouble())
            .toFloat().coerceIn(0f, 1f)
        return p
    }

    fun toJson(project: Project): String = save(project)
    fun fromJson(json: String): Project = load(json)

    fun load(json: String): Project {
        val root = JsonParser(json).parse() as? Map<*, *>
            ?: throw IllegalArgumentException("Project file is not a JSON object")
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
            vocalLatencyMs = root.dbl("vocalLatencyMs", 0.0).coerceIn(-2000.0, 2000.0),
            musicMuted = root.bool("musicMuted", false),
            vocalsMuted = root.bool("vocalsMuted", false),
            loopRegionOn = root.bool("loopRegionOn", false),
            loopStartStep = root.dbl("loopStartStep", 0.0).toInt()
                .coerceIn(0, 4096),
            loopEndStep = root.dbl("loopEndStep", 16.0).toInt()
                .coerceIn(1, 4097)
        )
        for (sAny in root.list("sections").take(4096)) {
            val sec = sAny as? Map<*, *> ?: continue
            project.sections.add(
                SectionLabel(sec.dbl("bar", 0.0).toInt().coerceIn(0, 255), sec.str("name", "Section"))
            )
        }
        for (aAny in root.list("automation").take(4096)) {
            val laneMap = aAny as? Map<*, *> ?: continue
            val lane = AutomationLane(
                laneMap.dbl("channel", 0.0).toInt().coerceIn(0, 4096), laneMap.str("param", "volume")
            )
            for (pAny in laneMap.list("points").take(100000)) {
                val pt = pAny as? Map<*, *> ?: continue
                lane.points.add(
                    AutoPoint(pt.dbl("step", 0.0).coerceIn(0.0, 100000.0), pt.dbl("value", 0.0).toFloat().coerceIn(-2f, 2f))
                )
            }
            project.automation.add(lane)
        }
        (root["busLevels"] as? Map<*, *>)?.forEach { (k, v) ->
            if (k is String && v is Number && v.toDouble().isFinite())
                project.busLevels[k] = v.toFloat().coerceIn(0f, 10f)
        }
        for (pAny in root.list("patterns").take(1024)) {
            val p = pAny as? Map<*, *> ?: continue
            val pattern = Pattern(
                name = p.str("name", "Pattern"),
                lengthSteps = p.dbl("lengthSteps", 16.0).toInt().coerceIn(1, 4096),
                channels = mutableListOf()
            )
            for (cAny in p.list("channels").take(LOAD_SAFETY_MAX_CHANNELS)) {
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
                    bus = c.str("bus", ""),
                    // Old songs have neither: null = normal row,
                    // loads exactly as before.
                    synthPatchEncoded = (c["synthPatch"] as? String)
                        ?.takeIf { it.isNotBlank() },
                    synthLayeredEncoded = (c["synthLayered"] as? String)
                        ?.takeIf { it.isNotBlank() }
                )
                for (nAny in c.list("notes").take(100000)) {
                    val n = nAny as? Map<*, *> ?: continue
                    channel.notes.add(
                        NoteEvent(
                            startStep = n.dbl("start", 0.0).coerceIn(0.0, 8192.0),
                            lengthSteps = n.dbl("length", 1.0).coerceIn(0.01, 8192.0),
                            midi = n.dbl("midi", 36.0).toInt().coerceIn(0, 127),
                            velocity = n.dbl("velocity", 0.9).toFloat().coerceIn(0f, 1.5f),
                            sampleOffsetSec = n.dbl("sampleOffset", -1.0).coerceIn(-1.0, 3600.0),
                            layerId = n.dbl("layer", 0.0).toInt().coerceIn(0, 4096),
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
                            // Old songs have none of these: defaults
                            // load them exactly as before.
                            heldTone = n["heldTone"] as? Boolean ?: false,
                            heldBendSemitones = n.dbl("heldBend", 0.0)
                                .coerceIn(-24.0, 24.0),
                            heldBendShape = try {
                                val t = n["heldShape"] as? String
                                if (t.isNullOrEmpty()) HeldBendShape.GLIDE
                                else HeldBendShape.valueOf(t)
                            } catch (e: Exception) { HeldBendShape.GLIDE },
                            heldFadeInSec = n.dbl("heldFadeIn", 0.05)
                                .coerceIn(0.0, 8.0),
                            heldFadeOutSec = n.dbl("heldFadeOut", 0.25)
                                .coerceIn(0.0, 8.0)
                        ).also { HeldTone.sanitize(it) }
                    )
                }
                pattern.channels.add(channel)
            }
            // Channels are rows: any number (uncapped), any instruments,
            // duplicates allowed. Old projects have the ten core rows and
            // load as-is. Only a corrupt file past the safety bound is cut.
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
            while (pattern.channels.size > LOAD_SAFETY_MAX_CHANNELS) {
                pattern.channels.removeAt(pattern.channels.size - 1)
            }
            project.patterns.add(pattern)
        }
        if (project.patterns.isEmpty()) project.patterns.add(Pattern())
        for (bAny in root.list("blocks").take(8192)) {
            val b = bAny as? Map<*, *> ?: continue
            project.blocks.add(
                Block(
                    b.dbl("pattern", 0.0).toInt()
                        .coerceIn(0, maxOf(0, project.patterns.size - 1)),
                    // 256-bar song bound (grid precedent): a damaged bar must not
                    // make export allocate hours of silence.
                    b.dbl("bar", 0.0).toInt().coerceIn(0, 255)
                )
            )
        }
        // The constructor made starter rows; the file's rows (or
        // migration from its clips) replace them exactly.
        project.vocalRows.clear()
        for (rAny in root.list("vocalRows").take(4096)) {
            val r = rAny as? Map<*, *> ?: continue
            val preset = try {
                VocalPreset.valueOf(r.str("preset", "CLASSIC_HELLEKTRO"))
            } catch (e: IllegalArgumentException) {
                VocalPreset.CLASSIC_HELLEKTRO
            }
            project.vocalRows.add(
                VocalRow(
                    id = r.dbl("id", 0.0).toInt(),
                    name = r.str("name", "Vocals"),
                    preset = preset,
                    volume = r.dbl("volume", 0.9).toFloat().coerceIn(0f, 10f),
                    params = paramsFrom(
                        r["params"] as? Map<*, *>, VocalChain.paramsFor(preset)
                    ),
                    pan = r.dbl("pan", 0.0).toFloat().coerceIn(-1f, 1f),
                    mute = r.bool("mute", false),
                    solo = r.bool("solo", false),
                    offsetMs = r.dbl("offsetMs", 0.0).coerceIn(-2000.0, 2000.0),
                    speed = r.dbl("speed", 1.0).coerceIn(0.25, 4.0)
                )
            )
        }
        for (vAny in root.list("vocalClips").take(4096)) {
            val v = vAny as? Map<*, *> ?: continue
            val preset = try {
                VocalPreset.valueOf(v.str("preset", "CLASSIC_HELLEKTRO"))
            } catch (e: IllegalArgumentException) {
                VocalPreset.CLASSIC_HELLEKTRO
            }
            project.vocalClips.add(
                VocalClip(
                    fileName = v.str("file", ""),
                    startBar = v.dbl("bar", 0.0).toInt().coerceIn(0, 255),
                    preset = preset,
                    volume = v.dbl("volume", 0.9).toFloat().coerceIn(0f, 10f),
                    params = paramsFrom(v["params"] as? Map<*, *>, VocalChain.paramsFor(preset)),
                    name = v.str("name", ""),
                    pan = v.dbl("pan", 0.0).toFloat().coerceIn(-1f, 1f),
                    mute = v.bool("mute", false),
                    solo = v.bool("solo", false),
                    offsetMs = v.dbl("offsetMs", 0.0).coerceIn(-2000.0, 2000.0),
                    speed = v.dbl("speed", 1.0).coerceIn(0.25, 4.0),
                    trackId = v.dbl("trackId", -1.0).toInt(),
                    startStepOffset = v.dbl("startStepOffset", 0.0)
                        .coerceIn(0.0, 1024.0),
                    durationSteps = v.dbl("durationSteps", 0.0)
                        .coerceIn(0.0, 100000.0),
                    trimStartSec = v.dbl("trimStart", 0.0).coerceIn(0.0, 3600.0),
                    trimEndSec = v.dbl("trimEnd", -1.0).coerceIn(-1.0, 3600.0),
                    takeMute = v.bool("takeMute", false),
                    takeSolo = v.bool("takeSolo", false),
                    takeVolume = v.dbl("takeVolume", 1.0).toFloat()
                        .coerceIn(0f, 1.5f),
                    // Old songs have no stack: empty, row preset
                    // sounds exactly as it always did.
                    effectStack = v.list("effectStack").mapNotNull { lAny ->
                        val l = lAny as? Map<*, *> ?: return@mapNotNull null
                        val layerPreset = try {
                            VocalPreset.valueOf(
                                l.str("preset", "CLASSIC_HELLEKTRO")
                            )
                        } catch (e: IllegalArgumentException) {
                            VocalPreset.CLASSIC_HELLEKTRO
                        }
                        VocalEffectLayer(
                            name = l.str("name", layerPreset.displayName),
                            preset = layerPreset,
                            params = paramsFrom(
                                l["params"] as? Map<*, *>,
                                VocalChain.paramsFor(layerPreset)
                            ),
                            bypass = l.bool("bypass", false),
                            mix = l.dbl("mix", 1.0).toFloat()
                                .coerceIn(0f, 1f)
                        )
                    }.take(VocalStacks.MAX_LAYERS),
                    bakedTake = v.bool("bakedTake", false),
                    fadeInSec = v.dbl("fadeIn", 0.0).coerceIn(0.0, 30.0),
                    fadeOutSec = v.dbl("fadeOut", 0.0).coerceIn(0.0, 30.0)
                )
            )
        }
        for (uAny in root.list("userVocalPresets").take(4096)) {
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
        for (aAny in root.list("audioClips").take(4096)) {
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
                    startBar = a.dbl("bar", 0.0).toInt().coerceIn(0, 255),
                    startStepOffset = a.dbl("stepOffset", 0.0).coerceIn(0.0, 1024.0),
                    trimStartSec = a.dbl("trimStart", 0.0).coerceIn(0.0, 3600.0),
                    trimEndSec = a.dbl("trimEnd", -1.0).coerceIn(-1.0, 3600.0),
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
                    durationSec = a.dbl("duration", 0.0).coerceIn(0.0, 3600.0),
                    fadeInSec = a.dbl("fadeIn", 0.0).coerceIn(0.0, 30.0),
                    fadeOutSec = a.dbl("fadeOut", 0.0).coerceIn(0.0, 30.0),
                    reversed = a.bool("reversed", false),
                    stretch = a.dbl("stretch", 1.0).coerceIn(0.25, 4.0),
                    sampleTrackId = a.dbl("sampleTrackId", -1.0).toInt()
                )
            )
        }
        for (rAny in root.list("sampleTracks").take(256)) {
            val r = rAny as? Map<*, *> ?: continue
            val preset = try {
                VocalPreset.valueOf(r.str("preset", "CLEAN"))
            } catch (e: IllegalArgumentException) {
                VocalPreset.CLEAN
            }
            project.sampleTracks.add(SampleTrackRow(
                id = r.dbl("id", 0.0).toInt(),
                name = r.str("name", "Sample track"),
                volume = r.dbl("volume", 0.9).toFloat()
                    .coerceIn(0f, 1.5f),
                pan = r.dbl("pan", 0.0).toFloat().coerceIn(-1f, 1f),
                mute = r.bool("mute", false),
                solo = r.bool("solo", false),
                useEffects = r.bool("useEffects", false),
                preset = preset,
                params = paramsFrom(
                    r["params"] as? Map<*, *>,
                    VocalChain.paramsFor(preset))
            ))
        }
        for (lAny in root.list("beatboxLayers").take(4096)) {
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
        for (uAny in root.list("userSoundPresets").take(4096)) {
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
        // Old songs: takes gain rows with their exact settings,
        // filled to 3 lines. New songs keep their saved rows, and
        // the saved row boxes are the truth for their blocks.
        VocalGridRows.ensure(project)
        for (row in project.vocalRows) {
            VocalGridRows.applyRowToClips(project, row)
        }
        return project
    }

    private fun Map<*, *>.str(key: String, default: String): String =
        (this[key] as? String) ?: default

    private fun Map<*, *>.dbl(key: String, default: Double): Double {
        val value = (this[key] as? Number)?.toDouble() ?: return default
        // 1e999 in a damaged file parses as Infinity: use the
        // field default instead of poisoning the whole song.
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
            throw IllegalArgumentException("Extra data after the project JSON at $pos")
        }
        return value
    }

    private fun skipWhitespace() {
        while (pos < text.length && text[pos].isWhitespace()) pos++
    }

    private fun readValue(depth: Int): Any? {
        if (depth > 100) throw IllegalArgumentException("Project JSON is nested too deep")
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
                                throw IllegalArgumentException("Bad unicode escape in JSON string")
                            }
                            val hex = text.substring(pos, pos + 4)
                            val code = hex.toIntOrNull(16)
                                ?: throw IllegalArgumentException("Bad unicode escape in JSON string")
                            sb.append(code.toChar())
                            pos += 4
                        }
                        else -> sb.append(e)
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
        return text.substring(start, pos).toDouble()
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
            val clamped = OutputStage.softLimitSample(s)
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
            val chunkSize = intAt(pos + 4)
            val body = pos + 8
            if (chunkSize < 0) {
                throw IllegalArgumentException("WAV file is damaged (bad chunk size)")
            }
            when (chunkId) {
                "fmt " -> {
                    require(body + 16 <= bytes.size) { "WAV format chunk is damaged" }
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
                    dataSize = minOf(chunkSize, bytes.size - body)
                }
            }
            val next = body.toLong() + chunkSize + (chunkSize % 2)
            if (next > bytes.size) break
            pos = next.toInt()
        }
        require(dataOffset >= 0) { "WAV has no data chunk" }
        require(channels in 1..2) { "Only mono/stereo WAV supported" }
        require(sampleRate in 4000..384000) {
            "WAV file has a strange sample rate ($sampleRate)"
        }

        val bytesPerSample = bitsPerSample / 8
        require(bytesPerSample > 0) { "Bad bits per sample: $bitsPerSample" }
        val count = dataSize / bytesPerSample
        val samples = FloatArray(count)
        for (i in 0 until count) {
            val o = dataOffset + i * bytesPerSample
            samples[i] = when {
                audioFormat == 3 && bitsPerSample == 32 -> {
                    val v = Float.fromBits(intAt(o))
                    if (v.isFinite()) v.coerceIn(-1f, 1f) else 0f
                }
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
                bitsPerSample == 64 && audioFormat == 3 -> {
                    val v = Double.fromBits(
                        (intAt(o).toLong() and 0xFFFFFFFFL) or (intAt(o + 4).toLong() shl 32)
                    )
                    if (v.isFinite()) v.toFloat().coerceIn(-1f, 1f) else 0f
                }
                bitsPerSample == 8 -> ((bytes[o].toInt() and 0xFF) - 128) / 128f
                else -> throw IllegalArgumentException(
                    "Unsupported WAV format: format=$audioFormat bits=$bitsPerSample")
            }
        }
        return WavData(samples, sampleRate, channels)
    }
}
