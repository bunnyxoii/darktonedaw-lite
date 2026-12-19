package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

/**
 * 3.24 Voice Pitcher: pitch + formant moved together (Feminine,
 * Masculine, Childlike, Monster, Robot and harsh aggrotech /
 * hellektro / industrial variants), breathiness and mix on their
 * own sliders, the full chain in the panel, layerable in the
 * Effect Layers stack, bakeable into a new take (original kept),
 * saved with the song, old songs unchanged.
 */
class VoicePitcherTest {

    private fun vocalLike(seconds: Double = 1.0, hz: Double = 220.0): FloatArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = 0.75 + 0.25 * sin(2 * PI * 4.0 * t)
            ((sin(2 * PI * hz * t) * 0.55 +
                sin(2 * PI * hz * 2 * t) * 0.25 +
                sin(2 * PI * hz * 3.01 * t) * 0.12) * env * 0.6).toFloat()
        }
    }

    private fun rms(a: FloatArray): Double {
        var sum = 0.0
        for (v in a) sum += v.toDouble() * v
        return sqrt(sum / maxOf(1, a.size))
    }

    private fun diffRms(a: FloatArray, b: FloatArray): Double {
        val n = minOf(a.size, b.size)
        var sum = 0.0
        for (i in 0 until n) {
            val d = (a[i] - b[i]).toDouble()
            sum += d * d
        }
        return sqrt(sum / maxOf(1, n))
    }

    private fun layer(preset: VocalPreset, tweak: VocalParams.() -> Unit = {}) =
        VocalEffectLayer(preset.displayName, preset,
            VocalChain.paramsFor(preset).apply(tweak))

    /** Dominant pitch of the middle of a stereo bake, mono-mixed. */
    private fun bakedPitchHz(stereo: FloatArray): Double {
        val mono = VocalStack.mixDown(stereo)
        val start = mono.size / 3
        val frame = mono.copyOfRange(start, minOf(mono.size, start + 4096))
        return StudioTools.estimatePitchHz(frame, SAMPLE_RATE)
    }

    @Test fun presetsExistWithSensiblePitchAndFormant() {
        assertEquals(58, VocalPreset.values().size)
        assertEquals(10, VoicePitcher.presets.size)
        for (preset in VoicePitcher.presets) {
            assertTrue(preset.displayName.startsWith("Voice Pitcher: "))
            assertTrue(VoicePitcher.isVoicePitcher(preset))
            assertFalse(VoicePitcher.shortName(preset).contains("Voice Pitcher"))
        }
        fun p(preset: VocalPreset) = VocalChain.paramsFor(preset)
        // Feminine: pitch up 4, formant up more.
        assertEquals(4.0, p(VocalPreset.VOICE_PITCHER_FEMININE).pitchShift, 0.001)
        assertTrue(p(VocalPreset.VOICE_PITCHER_FEMININE).formantShift >
            p(VocalPreset.VOICE_PITCHER_FEMININE).pitchShift)
        assertTrue(p(VocalPreset.VOICE_PITCHER_FEMININE).breathiness > 0.2f)
        // Soft Feminine: gentler, breathier.
        assertTrue(p(VocalPreset.VOICE_PITCHER_SOFT_FEMININE).pitchShift in 2.0..3.5)
        assertTrue(p(VocalPreset.VOICE_PITCHER_SOFT_FEMININE).breathiness >
            p(VocalPreset.VOICE_PITCHER_FEMININE).breathiness)
        // Masculine / Deep Masculine: pitch and formant down.
        assertTrue(p(VocalPreset.VOICE_PITCHER_MASCULINE).pitchShift <= -3.0)
        assertTrue(p(VocalPreset.VOICE_PITCHER_MASCULINE).formantShift <= -4.0)
        assertTrue(p(VocalPreset.VOICE_PITCHER_DEEP_MASCULINE).pitchShift <
            p(VocalPreset.VOICE_PITCHER_MASCULINE).pitchShift)
        // Childlike: up more than Feminine. Monster: down most.
        assertTrue(p(VocalPreset.VOICE_PITCHER_CHILDLIKE).pitchShift >
            p(VocalPreset.VOICE_PITCHER_FEMININE).pitchShift)
        assertTrue(p(VocalPreset.VOICE_PITCHER_CHILDLIKE).formantShift >= 5.0)
        assertTrue(p(VocalPreset.VOICE_PITCHER_MONSTER).pitchShift <= -7.0)
        assertTrue(p(VocalPreset.VOICE_PITCHER_MONSTER).formantShift <= -5.0)
        assertTrue(p(VocalPreset.VOICE_PITCHER_MONSTER).monster > 0.4f)
        // Robot: hard tune + ring/bitcrush.
        val robot = p(VocalPreset.VOICE_PITCHER_ROBOT)
        assertTrue(robot.correctionStrength > 0.7f)
        assertTrue(robot.ringModAmount > 0.4f && robot.bitcrushAmount > 0.3f)
        // Harsh variants: pitch+formant up WITH distortion chain.
        for (preset in listOf(
            VocalPreset.VOICE_PITCHER_AGGROTECH,
            VocalPreset.VOICE_PITCHER_HELLEKTRO,
            VocalPreset.VOICE_PITCHER_HARSH)) {
            val hp = p(preset)
            assertTrue("$preset pitch up", hp.pitchShift >= 3.0)
            assertTrue("$preset formant up", hp.formantShift >= 1.0)
            assertTrue("$preset distorted", hp.distortionAmount >= 0.5f)
            assertTrue("$preset cluster", hp.cluster >= 0.7f)
            assertTrue("$preset own knobs set",
                hp.chorusAmount >= 0f && hp.reverbAmount >= 0f &&
                    hp.delayAmount >= 0f && hp.ringModAmount >= 0f &&
                    hp.bitcrushAmount >= 0f)
        }
        // Every Voice Pitcher preset renders audible bounded audio,
        // live chain and offline chain.
        val input = vocalLike(0.5)
        for (preset in VoicePitcher.presets) {
            val baked = VocalStack.bake(input, listOf(layer(preset)))
            assertTrue("$preset audible", rms(baked) > 0.005)
            assertTrue("$preset bounded", baked.all { abs(it) <= 1.001f })
            val offline = VocalChain.process(
                input, SAMPLE_RATE, preset, VocalChain.paramsFor(preset))
            assertTrue("$preset offline audible", rms(offline) > 0.005)
            assertTrue("$preset offline bounded",
                offline.all { abs(it) <= 1.001f })
        }
    }

    @Test fun pitchDirectionIsHeardInAudio() {
        val input = vocalLike(1.0, 220.0)
        val feminine = bakedPitchHz(VocalStack.bake(
            input, listOf(layer(VocalPreset.VOICE_PITCHER_FEMININE) {
                space = 0f; chorusAmount = 0f; reverbAmount = 0f
                delayAmount = 0f; breathiness = 0f
            })))
        val masculine = bakedPitchHz(VocalStack.bake(
            input, listOf(layer(VocalPreset.VOICE_PITCHER_MASCULINE) {
                space = 0f; chorusAmount = 0f; reverbAmount = 0f
                delayAmount = 0f; breathiness = 0f
            })))
        // +4 st from 220 Hz is about 277 Hz; -4 st about 175 Hz.
        assertTrue("feminine $feminine up", feminine > 245.0)
        assertTrue("masculine $masculine down", masculine in 120.0..205.0)
        assertTrue(feminine > masculine * 1.3)
    }

    @Test fun breathinessAndMixChangeSound() {
        val input = vocalLike()
        fun bakeWith(tweak: VocalParams.() -> Unit) = VocalStack.bake(
            input, listOf(layer(VocalPreset.VOICE_PITCHER_FEMININE) {
                space = 0f; chorusAmount = 0f; reverbAmount = 0f
                delayAmount = 0f
                tweak()
            }))
        val noAir = bakeWith { breathiness = 0f }
        val airy = bakeWith { breathiness = 1f }
        assertTrue("breathiness heard", diffRms(noAir, airy) > 0.002)
        // Mix 0 = original voice back (close to the input, mono).
        val original = bakeWith { breathiness = 0f; pitcherMix = 0f }
        val monoOriginal = VocalStack.mixDown(original)
        var err = 0.0
        for (i in input.indices) {
            val d = (monoOriginal[i] - input[i]).toDouble()
            err += d * d
        }
        assertTrue("mix 0 is the original", sqrt(err / input.size) < 0.01)
        val half = bakeWith { breathiness = 0f; pitcherMix = 0.5f }
        assertTrue("half mix differs from both",
            diffRms(half, noAir) > 0.003 && diffRms(half, original) > 0.003)
        // Offline chain agrees: breathiness + mix change the sound.
        val offNoAir = VocalChain.process(input, SAMPLE_RATE,
            VocalPreset.VOICE_PITCHER_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE)
                .apply { breathiness = 0f })
        val offAiry = VocalChain.process(input, SAMPLE_RATE,
            VocalPreset.VOICE_PITCHER_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE)
                .apply { breathiness = 1f })
        assertTrue(diffRms(offNoAir, offAiry) > 0.002)
        // Defaults keep old presets untouched by the finish stage.
        val clean = VocalChain.paramsFor(VocalPreset.CLEAN)
        assertEquals(0f, clean.breathiness, 0f)
        assertEquals(1f, clean.pitcherMix, 0f)
    }

    @Test fun stackLayerAddReorderBypassBake() {
        val input = vocalLike()
        val original = input.copyOf()
        val stack = mutableListOf<VocalEffectLayer>()
        assertTrue(VocalStack.addLayer(stack, "Clean",
            VocalPreset.CLEAN, VocalChain.paramsFor(VocalPreset.CLEAN)))
        assertTrue(VocalStack.addLayer(stack,
            VocalPreset.VOICE_PITCHER_FEMININE.displayName,
            VocalPreset.VOICE_PITCHER_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE)
                .apply { breathiness = 0.6f; pitcherMix = 0.85f }))
        assertTrue(VocalStack.addLayer(stack,
            VocalPreset.VOICE_PITCHER_AGGROTECH.displayName,
            VocalPreset.VOICE_PITCHER_AGGROTECH,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_AGGROTECH)))
        assertEquals(3, stack.size)
        val baked = VocalStack.bake(input, stack)
        assertTrue(rms(baked) > 0.01)
        assertTrue(baked.all { abs(it) <= 1.001f })
        assertArrayEquals(original, input, 0f)
        // Reorder changes the sound; bypass skips the layer.
        assertTrue(VocalStack.moveLayer(stack, 2, -1))
        val reordered = VocalStack.bake(input, stack)
        assertTrue(diffRms(baked, reordered) > 0.002)
        assertTrue(VocalStack.setBypass(stack, 1, true))
        val bypassed = VocalStack.bake(input, stack)
        assertTrue(diffRms(reordered, bypassed) > 0.002)
        assertTrue(VocalStack.removeLayer(stack, 1))
        assertEquals(2, stack.size)
        // Live stack hears Voice Pitcher layers too.
        val live = LiveVocalStackProcessor()
        val out = FloatArray(1024 * 2)
        live.processBlock(input, 0, 1024, stack, 140.0, out, 0)
        assertTrue(rms(out) > 0.001)
        assertTrue(out.all { abs(it) <= 1.001f })
        // Bake again on top of the baked take (layer more changes).
        val bakedMono = VocalStack.mixDown(baked)
        val rebaked = VocalStack.bake(bakedMono, listOf(
            layer(VocalPreset.VOICE_PITCHER_MONSTER)))
        assertTrue(rms(rebaked) > 0.005)
        assertTrue(rebaked.all { abs(it) <= 1.001f })
    }

    @Test fun projectRoundTripAndOldSongLoad() {
        val project = Project(name = "pitcher")
        VocalGridRows.ensureDefaultRows(project)
        val track = project.vocalTracks[0]
        track.preset = VocalPreset.VOICE_PITCHER_FEMININE
        track.params = VocalChain.paramsFor(
            VocalPreset.VOICE_PITCHER_FEMININE).apply {
            breathiness = 0.62f; pitcherMix = 0.77f
            pitchShift = 5.0; formantShift = 6.0
            distortionAmount = 0.44f
            distortionType = DistortionType.FUZZ
        }
        track.effectStack.add(layer(VocalPreset.VOICE_PITCHER_HELLEKTRO) {
            breathiness = 0.33f; pitcherMix = 0.9f
        })
        val clip = VocalClip("take.wav", 0,
            VocalPreset.VOICE_PITCHER_MASCULINE, trackId = track.id)
        clip.params = VocalChain.paramsFor(
            VocalPreset.VOICE_PITCHER_MASCULINE).apply {
            breathiness = 0.21f; pitcherMix = 0.66f
        }
        clip.effectStack.addAll(VocalStack.copyOf(track.effectStack))
        project.vocalClips.add(clip)
        project.userVocalPresets.add(UserVocalPreset(
            "My pitcher", VocalPreset.VOICE_PITCHER_CHILDLIKE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_CHILDLIKE)
                .apply { breathiness = 0.5f; pitcherMix = 0.8f }))

        val loaded = ProjectIO.load(ProjectIO.save(project))
        val lt = loaded.vocalTracks[0]
        assertEquals(VocalPreset.VOICE_PITCHER_FEMININE, lt.preset)
        assertEquals(0.62f, lt.params.breathiness, 0.001f)
        assertEquals(0.77f, lt.params.pitcherMix, 0.001f)
        assertEquals(5.0, lt.params.pitchShift, 0.001)
        assertEquals(6.0, lt.params.formantShift, 0.001)
        assertEquals(1, lt.effectStack.size)
        assertEquals(VocalPreset.VOICE_PITCHER_HELLEKTRO,
            lt.effectStack[0].preset)
        assertEquals(0.33f, lt.effectStack[0].params.breathiness, 0.001f)
        assertEquals(0.9f, lt.effectStack[0].params.pitcherMix, 0.001f)
        assertEquals(VocalPreset.VOICE_PITCHER_MASCULINE,
            loaded.vocalClips[0].preset)
        assertEquals(0.21f, loaded.vocalClips[0].params.breathiness, 0.001f)
        assertEquals(0.66f, loaded.vocalClips[0].params.pitcherMix, 0.001f)
        assertEquals(1, loaded.vocalClips[0].effectStack.size)
        assertEquals(0.5f,
            loaded.userVocalPresets[0].params.breathiness, 0.001f)
        assertEquals(0.8f,
            loaded.userVocalPresets[0].params.pitcherMix, 0.001f)

        // Old song (no breathiness/pitcherMix, no stack) loads with
        // defaults that sound exactly as before.
        val oldJson = """{"name":"old","bpm":140,"patterns":[],"blocks":[],
            "vocalTracks":[{"id":1,"name":"Vocals 1","preset":"CLEAN",
            "params":{"cluster":0.25}}],
            "vocalClips":[{"fileName":"a.wav","startBar":0,
            "preset":"CLEAN","track":1,"params":{"cluster":0.25}}]}"""
        val old = ProjectIO.load(oldJson)
        assertEquals(0f, old.vocalTracks[0].params.breathiness, 0f)
        assertEquals(1f, old.vocalTracks[0].params.pitcherMix, 0f)
        assertEquals(0f, old.vocalClips[0].params.breathiness, 0f)
        assertEquals(1f, old.vocalClips[0].params.pitcherMix, 0f)
        assertTrue(old.vocalTracks[0].effectStack.isEmpty())
        // Copy keeps the new knobs (layers copy params constantly).
        val copied = track.params.copy()
        assertEquals(0.62f, copied.breathiness, 0.001f)
        assertEquals(0.77f, copied.pitcherMix, 0.001f)
    }

    @Test fun combinationWithScreamPitchFixAndFullChain() {
        val input = vocalLike()
        // Voice Pitcher + scream layer + Pitch Fix layer, baked.
        val stack = listOf(
            layer(VocalPreset.VOICE_PITCHER_FEMININE),
            layer(VocalPreset.HARPY_SCREAM),
            layer(VocalPreset.CLEAN) {
                correctionStrength = 0.8f; correctionSpeed = 0.9f
                correctionKey = 9; correctionMinor = true
            },
            layer(VocalPreset.VOICE_PITCHER_AGGROTECH) {
                gateAmount = 0.4f; chorusAmount = 0.6f
                reverbAmount = 0.6f; delayAmount = 0.5f
                ringModAmount = 0.5f; bitcrushAmount = 0.5f
                toneEq = 0.4f; breathiness = 0.3f; pitcherMix = 0.9f
            })
        val baked = VocalStack.bake(input, stack)
        assertTrue(rms(baked) > 0.01)
        assertTrue(baked.all { abs(it) <= 1.001f })
        // Full-chain knobs each change the Voice Pitcher sound.
        fun bakeWith(tweak: VocalParams.() -> Unit) = VocalStack.bake(
            input, listOf(layer(VocalPreset.VOICE_PITCHER_AGGROTECH) {
                space = 0f; chorusAmount = 0f; reverbAmount = 0f
                delayAmount = 0f; ringModAmount = 0f; bitcrushAmount = 0f
                distortionAmount = 0f; grit = 0f; cluster = 0f
                metal = 0f; breathiness = 0f
                tweak()
            }))
        val plain = bakeWith { }
        assertTrue("distortion drive",
            diffRms(plain, bakeWith {
                distortionAmount = 0.9f
                distortionType = DistortionType.FUZZ }) > 0.003)
        assertTrue("distortion kind differs",
            diffRms(
                bakeWith { distortionAmount = 0.9f
                    distortionType = DistortionType.FUZZ },
                bakeWith { distortionAmount = 0.9f
                    distortionType = DistortionType.BITCRUSH }) > 0.003)
        assertTrue("chorus", diffRms(plain,
            bakeWith { chorusAmount = 1f }) > 0.0005)
        assertTrue("reverb", diffRms(plain,
            bakeWith { reverbAmount = 1f }) > 0.003)
        assertTrue("delay", diffRms(plain,
            bakeWith { delayAmount = 1f }) > 0.003)
        assertTrue("ring", diffRms(plain,
            bakeWith { ringModAmount = 1f }) > 0.003)
        assertTrue("bitcrush", diffRms(plain,
            bakeWith { bitcrushAmount = 1f }) > 0.003)
        assertTrue("eq/tone", diffRms(plain,
            bakeWith { toneEq = 1f }) > 0.001)
        assertTrue("gate", diffRms(plain,
            bakeWith { gateAmount = 1f }) > 0.001)
        // Panel inventory carries the Voice Pitcher controls.
        for (id in listOf("voice-pitcher", "voice-pitcher-presets",
            "voice-pitcher-pitch", "voice-pitcher-formant",
            "breathiness", "pitcher-mix", "scream-shriek-amount",
            "eq-tone", "effect-stack-voice-pitcher")) {
            assertTrue(id, id in GridVocalPanel.CONTROL_IDS)
        }
        assertEquals("breathiness",
            GridVocalPanel.PARAM_CONTROL_FIELDS["breathiness"])
        assertEquals("pitcherMix",
            GridVocalPanel.PARAM_CONTROL_FIELDS["pitcher-mix"])
    }
}
