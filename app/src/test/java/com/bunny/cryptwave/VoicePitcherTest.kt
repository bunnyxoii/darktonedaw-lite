package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

/**
 * Voice Pitcher (Bunny, Dec 18): Feminine / Masculine / Childlike /
 * Monster (+ Soft / Deep, aggrotech / hellektro / harsh variants),
 * pitch + formant together, Pitch / Formant / Breathiness / Mix
 * each its own live control, and ALL other adjustments in that one
 * panel. Layerable, bakeable, project round-trip, old songs load.
 */
class VoicePitcherTest {

    private fun vocalLike(seconds: Double = 1.0, hz: Double = 150.0) =
        FloatArray((seconds * SAMPLE_RATE).toInt()) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = 0.75 + 0.25 * sin(2 * PI * 4.0 * t)
            ((sin(2 * PI * hz * t) * 0.55 +
                sin(2 * PI * hz * 2 * t) * 0.25 +
                sin(2 * PI * hz * 3.01 * t) * 0.12) * env * 0.6).toFloat()
        }

    private fun diffRms(a: FloatArray, b: FloatArray): Double {
        val n = minOf(a.size, b.size)
        var sum = 0.0
        for (i in 0 until n) {
            val d = (a[i] - b[i]).toDouble(); sum += d * d
        }
        return sqrt(sum / maxOf(1, n))
    }

    private fun projectWithClip(): Pair<Project, VocalClip> {
        val project = Project("T", 120.0)
        project.patterns.clear()
        project.patterns.add(Pattern("Grid", 32, Channel.defaultChannels()))
        project.blocks.add(Block(0, 0))
        VocalGridRows.ensure(project)
        val row = project.vocalRows[0]
        val clip = VocalClip(
            "take.wav", 0, row.preset, 0.9f, row.params.copy(),
            name = "Take 1", trackId = row.id, durationSteps = 32.0
        )
        project.vocalClips.add(clip)
        VocalGridRows.applyRowToClips(project, row)
        return project to clip
    }

    @Test
    fun presetsLabelledWithSensiblePitchFormantRatios() {
        assertEquals(9, VoicePitcher.PRESETS.size)
        for (preset in VoicePitcher.PRESETS) {
            assertTrue(preset.displayName.startsWith("Voice Pitcher — "))
            assertTrue(VoicePitcher.isVoicePitcher(preset))
            assertTrue(VoicePitcher.description(preset).isNotBlank())
            val p = VocalChain.paramsFor(preset)
            // Pitch and formant move the SAME way, formant roughly
            // half to two-thirds as far (never farther than pitch).
            assertTrue(p.pitchShift != 0.0)
            assertEquals(
                sign(p.pitchShift), sign(p.formantShift), 0.0
            )
            assertTrue(abs(p.formantShift) <= abs(p.pitchShift))
            assertTrue(abs(p.formantShift) >= abs(p.pitchShift) * 0.4)
            assertTrue(p.breathiness in 0f..1f)
        }
        fun pitch(preset: VocalPreset) =
            VocalChain.paramsFor(preset).pitchShift
        assertTrue(pitch(VocalPreset.VOICE_PITCHER_FEMININE) > 0)
        assertTrue(
            pitch(VocalPreset.VOICE_PITCHER_SOFT_FEMININE) in
                0.0..pitch(VocalPreset.VOICE_PITCHER_FEMININE)
        )
        assertTrue(pitch(VocalPreset.VOICE_PITCHER_MASCULINE) < 0)
        assertTrue(
            pitch(VocalPreset.VOICE_PITCHER_DEEP_MASCULINE) <
                pitch(VocalPreset.VOICE_PITCHER_MASCULINE)
        )
        assertTrue(
            pitch(VocalPreset.VOICE_PITCHER_CHILDLIKE) >
                pitch(VocalPreset.VOICE_PITCHER_FEMININE)
        )
        assertTrue(
            pitch(VocalPreset.VOICE_PITCHER_MONSTER) <
                pitch(VocalPreset.VOICE_PITCHER_DEEP_MASCULINE)
        )
        // Appended only: old presets keep their places.
        assertEquals(
            VocalPreset.HARSH_EBM_COMMAND_SCREAM,
            VocalPreset.values()[VoicePitcher.PRESETS[0].ordinal - 1]
        )
    }

    @Test
    fun genreVariantsCarryTheFullChain() {
        for (preset in listOf(
            VocalPreset.VOICE_PITCHER_AGGROTECH,
            VocalPreset.VOICE_PITCHER_HELLEKTRO,
            VocalPreset.VOICE_PITCHER_HARSH
        )) {
            val p = VocalChain.paramsFor(preset)
            assertTrue(p.distortionAmount > 0.1f)
            assertTrue(p.cluster > 0.3f)
            assertTrue(p.grit > 0.2f)
            assertTrue(p.chorusAmount > 0f)
            assertTrue(p.delayAmount > 0f)
            assertTrue(p.reverbAmount > 0f)
            assertTrue(p.ringModAmount > 0f)
            assertTrue(p.bitcrushAmount > 0f)
            assertTrue(p.gateAmount > 0f)
        }
        // Panel pins every knob: pitch/formant/breathiness/mix plus
        // distortion kind+drive, scream, chorus/reverb/delay/ring/
        // crush, tone/EQ, gate and the rest of the chain.
        for (control in listOf(
            "pitch", "formant", "breathiness", "mix", "tone",
            "distortionAmount", "distortionKind", "grit", "cluster",
            "monster", "chorusAmount", "delayAmount", "reverbAmount",
            "ringModAmount", "bitcrushAmount", "noiseGate",
            "harmonizer", "vocoder", "flanger", "phaser",
            "correctionStrength"
        )) assertTrue(control, control in VoicePitcher.CONTROLS)
        assertTrue("voicePitcher" in GridVocalPanel.CONTROLS)
        assertTrue("breathiness" in GridVocalPanel.CONTROLS)
        assertTrue("breathiness" in GridVocalPanel.PARAM_FIELDS)
    }

    @Test
    fun eachPresetSoundsDifferentAndBreathinessWorks() {
        val input = vocalLike()
        val outs = VoicePitcher.PRESETS.map { preset ->
            VocalStacks.bakeStack(
                input,
                listOf(VocalEffectLayer(preset.displayName, preset)),
                120.0
            )
        }
        for (out in outs) {
            assertTrue(out.all { it.isFinite() && abs(it) <= 1.0f })
            assertTrue(out.any { abs(it) > 0.01f })
        }
        for (i in outs.indices) for (j in i + 1 until outs.size) {
            assertTrue(
                "presets $i/$j too alike",
                diffRms(outs[i], outs[j]) > 0.005
            )
        }
        // Breathiness alone changes the sound, offline and live.
        fun bakeBreath(amount: Float): FloatArray {
            val params = VocalChain.paramsFor(
                VocalPreset.VOICE_PITCHER_FEMININE
            ).apply { breathiness = amount }
            return VocalStacks.bakeStack(
                input, listOf(VocalEffectLayer(
                    "VP", VocalPreset.VOICE_PITCHER_FEMININE, params
                )), 120.0
            )
        }
        assertTrue(diffRms(bakeBreath(0f), bakeBreath(1f)) > 0.003)
        // Silence stays silent even at full breathiness.
        val silent = VocalStacks.bakeStack(
            FloatArray(SAMPLE_RATE / 2),
            listOf(VocalEffectLayer(
                "VP", VocalPreset.VOICE_PITCHER_FEMININE,
                VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE)
                    .apply { breathiness = 1f }
            )), 120.0
        )
        assertTrue(silent.all { abs(it) < 0.001f })
    }

    @Test
    fun layerableReorderBypassMixEditRemoveAndBake() {
        val (project, clip) = projectWithClip()
        val input = vocalLike()
        val original = input.copyOf()
        VocalStacks.addLayer(clip, VocalPreset.VOICE_PITCHER_FEMININE)
        VocalStacks.addLayer(clip, VocalPreset.VOICE_PITCHER_AGGROTECH)
        assertEquals(
            listOf(
                "Voice Pitcher — Feminine",
                "Voice Pitcher — Aggrotech"
            ),
            clip.effectStack.map { it.name }
        )
        // Edit one layer's own knobs; the other is untouched.
        clip.effectStack[0].params.breathiness = 0.9f
        clip.effectStack[0].params.pitchShift = 5.0
        assertTrue(clip.effectStack[1].params.breathiness < 0.2f)
        assertTrue(VocalStacks.setMix(clip, 1, 0.5f))
        assertTrue(VocalStacks.moveLayer(clip, 1, -1))
        assertEquals(
            "Voice Pitcher — Aggrotech", clip.effectStack[0].name
        )
        assertTrue(VocalStacks.setBypass(clip, 0, true))
        val bypassed = VocalStacks.bakeStack(input, clip.effectStack, 120.0)
        val feminineOnly = VocalStacks.bakeStack(
            input, listOf(clip.effectStack[1]), 120.0
        )
        assertEquals(0.0, diffRms(bypassed, feminineOnly), 1e-6)
        assertTrue(VocalStacks.setBypass(clip, 0, false))
        val bakedStereo = VocalStacks.bakeStack(
            input, clip.effectStack, 120.0
        )
        assertTrue(bakedStereo.any { abs(it) > 0.01f })
        val baked = VocalStacks.placeBakedTake(
            project, clip, "take baked.wav", 1.0
        )
        // Original kept (muted as a take), input never modified.
        assertTrue(project.vocalClips.contains(clip))
        assertTrue(clip.takeMute)
        assertFalse(baked.takeMute)
        assertTrue(baked.bakedTake)
        assertArrayEquals(original, input, 0f)
        // Layer more Voice Pitcher on the baked take, remove it.
        VocalStacks.addLayer(baked, VocalPreset.VOICE_PITCHER_MONSTER)
        assertEquals(1, baked.effectStack.size)
        assertTrue(VocalStacks.removeLayer(baked, 0))
        assertTrue(baked.effectStack.isEmpty())
    }

    @Test
    fun projectRoundTripAndOldSongsLoad() {
        val (project, clip) = projectWithClip()
        val row = project.vocalRows[0]
        row.preset = VocalPreset.VOICE_PITCHER_SOFT_FEMININE
        row.params = VocalChain.paramsFor(row.preset).apply {
            breathiness = 0.42f; pitchShift = 3.0
        }
        VocalStacks.addLayer(clip, VocalPreset.VOICE_PITCHER_HELLEKTRO)
        clip.effectStack[0].params.breathiness = 0.33f
        clip.effectStack[0].mix = 0.6f
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val loadedRow = loaded.vocalRows[0]
        assertEquals(
            VocalPreset.VOICE_PITCHER_SOFT_FEMININE, loadedRow.preset
        )
        assertEquals(0.42f, loadedRow.params.breathiness, 0.0001f)
        assertEquals(3.0, loadedRow.params.pitchShift, 0.0)
        val loadedClip = loaded.vocalClips.single()
        assertEquals(1, loadedClip.effectStack.size)
        assertEquals(
            VocalPreset.VOICE_PITCHER_HELLEKTRO,
            loadedClip.effectStack[0].preset
        )
        assertEquals(
            0.33f, loadedClip.effectStack[0].params.breathiness, 0.0001f
        )
        assertEquals(0.6f, loadedClip.effectStack[0].mix, 0.0001f)
        // Old song: no breathiness field anywhere. An old preset
        // falls back to its own default (0 for every pre-3.24
        // preset, so old songs sound exactly as before); a Voice
        // Pitcher layer falls back to its preset starting point.
        val oldJson = ProjectIO.save(project)
            .replace(Regex(", \"breathiness\": [0-9.]+"), "")
        val old = ProjectIO.load(oldJson)
        assertEquals(
            0.25f, old.vocalClips.single().effectStack[0]
                .params.breathiness, 0.0001f
        )
        assertEquals(
            0f,
            VocalChain.paramsFor(VocalPreset.CLASSIC_HELLEKTRO)
                .breathiness, 0f
        )
        // copyParamsInto (preset apply / grid panel) carries it.
        val dst = VocalChain.paramsFor(VocalPreset.CLEAN)
        GridVocalPanel.copyParamsInto(
            dst,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE)
        )
        assertEquals(0.35f, dst.breathiness, 0.0001f)
        assertEquals(4.0, dst.pitchShift, 0.0)
    }

    @Test
    fun livePitchFormantBreathinessHeardWhilePlaying() {
        val input = vocalLike(2.0)
        fun stream(changeAtHalf: (VocalParams) -> Unit): FloatArray {
            val params = VocalChain.paramsFor(
                VocalPreset.VOICE_PITCHER_FEMININE
            )
            val processor = LiveVocalProcessor(
                VocalPreset.VOICE_PITCHER_FEMININE
            )
            val out = FloatArray(input.size * 2)
            val block = 1024
            var pos = 0
            var changed = false
            while (pos < input.size) {
                if (!changed && pos >= input.size / 2) {
                    changeAtHalf(params); changed = true
                }
                val count = minOf(block, input.size - pos)
                val buf = FloatArray(count * 2)
                processor.processBlock(
                    input, pos, count, params, 120.0, buf, 0
                )
                buf.copyInto(out, pos * 2)
                pos += count
            }
            return out
        }
        val steady = stream { }
        val moved = stream {
            it.pitchShift = -6.0; it.formantShift = -3.5
            it.breathiness = 1f; it.distortionAmount = 0.7f
        }
        // First half identical, second half clearly different: the
        // knobs landed live, mid-playback, no restart.
        val half = input.size
        assertEquals(
            0.0, diffRms(
                steady.copyOfRange(0, half),
                moved.copyOfRange(0, half)
            ), 1e-6
        )
        assertTrue(
            diffRms(
                steady.copyOfRange(half, steady.size),
                moved.copyOfRange(half, moved.size)
            ) > 0.01
        )
        assertTrue(moved.all { it.isFinite() && abs(it) <= 1.0f })
    }
}
