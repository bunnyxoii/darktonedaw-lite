package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

/**
 * 3.22: vocal effect layers — change the voice, put more changes
 * on top in order, reorder/remove/bypass, hear the whole stack
 * live, bake into a new take (original kept), add more layers on
 * the baked take and bake again. Plus each effect its own knob
 * (chorus/reverb/delay/ring/bitcrush, pitch vs formant) and the
 * new high distorted scream presets, all stackable.
 */
class VocalStackTest {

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

    @Test fun addRemoveReorderBypass() {
        val stack = mutableListOf<VocalEffectLayer>()
        assertTrue(VocalStack.addLayer(stack, "A", VocalPreset.ROBOT,
            VocalChain.paramsFor(VocalPreset.ROBOT)))
        assertTrue(VocalStack.addLayer(stack, "B", VocalPreset.CHOIR,
            VocalChain.paramsFor(VocalPreset.CHOIR)))
        assertTrue(VocalStack.addLayer(stack, "C", VocalPreset.CLEAN,
            VocalChain.paramsFor(VocalPreset.CLEAN)))
        assertEquals(listOf("A", "B", "C"), stack.map { it.name })
        // Reorder up/down, edges refuse.
        assertFalse(VocalStack.moveLayer(stack, 0, -1))
        assertTrue(VocalStack.moveLayer(stack, 2, -1))
        assertEquals(listOf("A", "C", "B"), stack.map { it.name })
        assertTrue(VocalStack.moveLayer(stack, 0, 1))
        assertEquals(listOf("C", "A", "B"), stack.map { it.name })
        assertFalse(VocalStack.moveLayer(stack, 2, 1))
        // Bypass keeps the layer, skips it when heard.
        assertTrue(VocalStack.setBypass(stack, 1, true))
        assertEquals(listOf("C", "B"),
            VocalStack.active(stack).map { it.name })
        assertTrue(VocalStack.setBypass(stack, 1, false))
        assertEquals(3, VocalStack.active(stack).size)
        // Remove.
        assertTrue(VocalStack.removeLayer(stack, 0))
        assertEquals(listOf("A", "B"), stack.map { it.name })
        assertFalse(VocalStack.removeLayer(stack, 9))
        // Full stack refuses more, changing nothing.
        val full = mutableListOf<VocalEffectLayer>()
        repeat(VocalStack.MAX_LAYERS) {
            assertTrue(VocalStack.addLayer(full, "L$it",
                VocalPreset.CLEAN, VocalChain.paramsFor(VocalPreset.CLEAN)))
        }
        assertFalse(VocalStack.addLayer(full, "one too many",
            VocalPreset.CLEAN, VocalChain.paramsFor(VocalPreset.CLEAN)))
        assertEquals(VocalStack.MAX_LAYERS, full.size)
    }

    @Test fun stackOrderMatters() {
        val input = vocalLike()
        val robotThenChoir = VocalStack.bake(input, listOf(
            layer(VocalPreset.ROBOT), layer(VocalPreset.GOTH_CATHEDRAL)))
        val choirThenRobot = VocalStack.bake(input, listOf(
            layer(VocalPreset.GOTH_CATHEDRAL), layer(VocalPreset.ROBOT)))
        assertTrue("order must change the sound",
            diffRms(robotThenChoir, choirThenRobot) > 0.01)
        // And a stack is not the same as either layer alone.
        val robotOnly = VocalStack.bake(input, listOf(layer(VocalPreset.ROBOT)))
        assertTrue(diffRms(robotThenChoir, robotOnly) > 0.01)
    }

    @Test fun bypassAndRemoveChangeBake() {
        val input = vocalLike()
        val both = listOf(layer(VocalPreset.ROBOT), layer(VocalPreset.CHOIR))
        val bypassed = listOf(layer(VocalPreset.ROBOT),
            layer(VocalPreset.CHOIR).apply { bypass = true })
        val oneOnly = listOf(layer(VocalPreset.ROBOT))
        assertTrue(diffRms(VocalStack.bake(input, both),
            VocalStack.bake(input, bypassed)) > 0.005)
        // Bypassed bake = the remaining layer alone (same chain).
        assertTrue(diffRms(VocalStack.bake(input, bypassed),
            VocalStack.bake(input, oneOnly)) < 0.0001)
    }

    @Test fun bakeTwiceOriginalUnchanged() {
        val input = vocalLike()
        val original = input.copyOf()
        // Bake 1: two layers cooked into a new take (mono, like the app).
        val baked1Stereo = VocalStack.bake(input, listOf(
            layer(VocalPreset.HARPY_SCREAM), layer(VocalPreset.ROBOT)))
        val baked1 = VocalStack.mixDown(baked1Stereo)
        assertArrayEquals(original, input, 0f)
        assertTrue(rms(baked1) > 0.01)
        assertTrue("baked differs from original",
            diffRms(baked1, input) > 0.01)
        // Add more layers on the baked copy, bake again.
        val baked1Copy = baked1.copyOf()
        val baked2 = VocalStack.mixDown(VocalStack.bake(baked1, listOf(
            layer(VocalPreset.MONSTER_SHRIEK),
            layer(VocalPreset.GOTH_CATHEDRAL))))
        assertArrayEquals(baked1Copy, baked1, 0f)
        assertArrayEquals(original, input, 0f)
        assertTrue(rms(baked2) > 0.01)
        assertTrue("second bake changes it further",
            diffRms(baked2, baked1) > 0.01)
        // No active layers = plain copy, original untouched.
        val plain = VocalStack.bake(input, emptyList())
        assertEquals(input.size * 2, plain.size)
        assertEquals(input[100], plain[200], 0f)
        assertArrayEquals(original, input, 0f)
    }

    @Test fun liveStackHearsWholeStackAndBypass() {
        val input = vocalLike()
        fun stream(layers: List<VocalEffectLayer>): FloatArray {
            val processor = LiveVocalStackProcessor()
            processor.rawPeak = input.maxOfOrNull { abs(it) } ?: 0f
            val block = 1024
            val out = FloatArray(input.size * 2)
            val inBuf = FloatArray(block)
            val outBuf = FloatArray(block * 2)
            var pos = 0
            while (pos < input.size) {
                val n = minOf(block, input.size - pos)
                inBuf.fill(0f)
                for (i in 0 until n) inBuf[i] = input[pos + i]
                processor.processBlock(inBuf, 0, n, layers, 140.0, outBuf, 0)
                for (i in 0 until n * 2) out[pos * 2 + i] = outBuf[i]
                pos += n
            }
            return out
        }
        val stack = listOf(layer(VocalPreset.HARPY_SCREAM),
            layer(VocalPreset.ROBOT))
        val heard = stream(stack)
        assertTrue(rms(heard) > 0.01)
        assertTrue("live stack differs from one layer",
            diffRms(heard, stream(listOf(layer(VocalPreset.HARPY_SCREAM)))) > 0.005)
        assertTrue("live order matters",
            diffRms(heard, stream(stack.reversed())) > 0.005)
        // Bypass everything = original, plain.
        val bypassed = stack.map { it.copy().apply { bypass = true } }
        val dry = stream(bypassed)
        for (i in input.indices) assertEquals(input[i], dry[i * 2], 0.0001f)
    }

    @Test fun stackSaveLoadAndOldSong() {
        val project = Project(name = "layers")
        VocalGridRows.ensureDefaultRows(project)
        val track = project.vocalTracks[0]
        track.effectStack.add(layer(VocalPreset.HARPY_SCREAM) {
            chorusAmount = 0.11f; ringModAmount = 0.22f
        })
        track.effectStack.add(layer(VocalPreset.ROBOT).apply { bypass = true })
        val clip = VocalClip("take.wav", 0, VocalPreset.HARPY_SCREAM)
        clip.effectStack.addAll(VocalStack.copyOf(track.effectStack))
        project.vocalClips.add(clip)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val loadedTrack = loaded.vocalTracks.first { it.id == track.id }
        assertEquals(2, loadedTrack.effectStack.size)
        assertEquals(VocalPreset.HARPY_SCREAM,
            loadedTrack.effectStack[0].preset)
        assertEquals(0.11f, loadedTrack.effectStack[0].params.chorusAmount, 0.001f)
        assertEquals(0.22f, loadedTrack.effectStack[0].params.ringModAmount, 0.001f)
        assertTrue(loadedTrack.effectStack[1].bypass)
        assertEquals(2, loaded.vocalClips[0].effectStack.size)
        // Old song JSON (no effectStack, no own-knob amounts) loads
        // with an empty stack and preset-following knobs.
        val oldJson = """{"name":"old","bpm":140,"patterns":[],"blocks":[],
            "vocalTracks":[{"id":1,"name":"Vocals 1","preset":"ROBOT",
            "params":{"cluster":0.25}}],
            "vocalClips":[{"file":"a.wav","bar":0,"preset":"ROBOT",
            "track":1,"params":{"cluster":0.25}}]}"""
        val old = ProjectIO.load(oldJson)
        assertTrue(old.vocalTracks[0].effectStack.isEmpty())
        assertTrue(old.vocalClips[0].effectStack.isEmpty())
        assertEquals(-1f, old.vocalTracks[0].params.chorusAmount, 0f)
        assertEquals(-1f, old.vocalTracks[0].params.bitcrushAmount, 0f)
    }

    @Test fun panelSyncCarriesStackToClips() {
        val project = Project(name = "sync")
        VocalGridRows.ensureDefaultRows(project)
        val track = project.vocalTracks[0]
        val clip = VocalClip("take.wav", 0, VocalPreset.CLEAN, trackId = track.id)
        project.vocalClips.add(clip)
        track.effectStack.add(layer(VocalPreset.WITCH_SHRIEK))
        VocalGridRows.applyPanelSettings(project, track,
            VocalPreset.WITCH_SHRIEK,
            VocalChain.paramsFor(VocalPreset.WITCH_SHRIEK))
        assertEquals(1, clip.effectStack.size)
        assertEquals(VocalPreset.WITCH_SHRIEK, clip.effectStack[0].preset)
        // Deep copy: editing the clip copy never edits the row.
        clip.effectStack[0].params.grit = 0.01f
        assertTrue(track.effectStack[0].params.grit > 0.5f)
        // Row copy (duplicate) carries its own stack copy.
        val dup = VocalGridRows.duplicateVocalRow(project, track.id)
        assertNotNull(dup)
        assertEquals(1, dup!!.effectStack.size)
        dup.effectStack[0].bypass = true
        assertFalse(track.effectStack[0].bypass)
    }

    @Test fun newScreamPresetsAreHighDistortedAndSeparate() {
        val screams = listOf(
            VocalPreset.HARPY_SCREAM, VocalPreset.WITCH_SHRIEK,
            VocalPreset.DEMON_SHRIEK, VocalPreset.MONSTER_SHRIEK,
            VocalPreset.TORN_THROAT_SCREAM, VocalPreset.AIR_RAID_SCREAM)
        assertEquals(58, VocalPreset.values().size) // 48 + 10 Voice Pitcher (3.24)
        for (preset in screams) {
            val p = VocalChain.paramsFor(preset)
            assertTrue("$preset pitched up", p.pitchShift >= 4.0)
            assertTrue("$preset formant moved separately",
                abs(p.formantShift) >= 2.0)
            assertTrue("$preset distorted", p.distortionAmount >= 0.6f)
            assertTrue("$preset cluster strong", p.cluster >= 0.8f)
            // Each effect set on purpose, own knob.
            assertTrue(p.chorusAmount >= 0f && p.reverbAmount >= 0f &&
                p.delayAmount >= 0f && p.ringModAmount >= 0f &&
                p.bitcrushAmount >= 0f)
            // Every preset renders audible, bounded audio.
            val out = VocalStack.bake(vocalLike(0.5), listOf(layer(preset)))
            assertTrue(rms(out) > 0.005)
            assertTrue(out.all { abs(it) <= 1.001f })
        }
        // Pitch and formant are separate knobs: same pitch, formant
        // down vs up sounds different.
        val input = vocalLike()
        val big = VocalStack.bake(input, listOf(
            layer(VocalPreset.HARPY_SCREAM) { formantShift = -5.0 }))
        val small = VocalStack.bake(input, listOf(
            layer(VocalPreset.HARPY_SCREAM) { formantShift = 5.0 }))
        assertTrue(diffRms(big, small) > 0.003)
    }

    @Test fun eachEffectOwnKnobChangesSound() {
        val input = vocalLike()
        fun bakeWith(tweak: VocalParams.() -> Unit) = VocalStack.bake(
            input, listOf(layer(VocalPreset.CLEAN) {
                space = 0f; metal = 0f; cluster = 0f; grit = 0f
                chorusAmount = 0f; reverbAmount = 0f; delayAmount = 0f
                ringModAmount = 0f; bitcrushAmount = 0f
                tweak()
            }))
        val dry = bakeWith { }
        assertTrue("chorus knob", diffRms(dry, bakeWith { chorusAmount = 1f }) > 0.0005)
        assertTrue("reverb knob", diffRms(dry, bakeWith { reverbAmount = 1f }) > 0.003)
        assertTrue("delay knob", diffRms(dry, bakeWith { delayAmount = 1f }) > 0.003)
        assertTrue("ring knob", diffRms(dry, bakeWith { ringModAmount = 1f }) > 0.003)
        assertTrue("bitcrush knob", diffRms(dry, bakeWith { bitcrushAmount = 1f }) > 0.003)
        // Ring and bitcrush are really separate sounds.
        assertTrue(diffRms(bakeWith { ringModAmount = 1f },
            bakeWith { bitcrushAmount = 1f }) > 0.003)
        // Reverb and delay are really separate sounds.
        assertTrue(diffRms(bakeWith { reverbAmount = 1f },
            bakeWith { delayAmount = 1f }) > 0.003)
        // Distortion kinds differ.
        assertTrue(diffRms(
            bakeWith { distortionAmount = 0.9f; distortionType = DistortionType.FUZZ },
            bakeWith { distortionAmount = 0.9f; distortionType = DistortionType.BITCRUSH }
        ) > 0.003)
        // Copy keeps every knob (layers copy params constantly).
        val copied = VocalChain.paramsFor(VocalPreset.HARPY_SCREAM).copy()
        assertEquals(0.45f, copied.chorusAmount, 0.001f)
        assertEquals(0.30f, copied.bitcrushAmount, 0.001f)
        // Knobs save/load with the song.
        val project = Project(name = "knobs")
        VocalGridRows.ensureDefaultRows(project)
        project.vocalTracks[0].params.apply {
            chorusAmount = 0.31f; reverbAmount = 0.42f; delayAmount = 0.53f
            ringModAmount = 0.64f; bitcrushAmount = 0.75f
        }
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val p = loaded.vocalTracks[0].params
        assertEquals(0.31f, p.chorusAmount, 0.001f)
        assertEquals(0.42f, p.reverbAmount, 0.001f)
        assertEquals(0.53f, p.delayAmount, 0.001f)
        assertEquals(0.64f, p.ringModAmount, 0.001f)
        assertEquals(0.75f, p.bitcrushAmount, 0.001f)
    }

    @Test fun screamPresetsStackAndBake() {
        val input = vocalLike()
        val original = input.copyOf()
        val stack = listOf(
            layer(VocalPreset.AIR_RAID_SCREAM),
            layer(VocalPreset.MONSTER_SHRIEK) { delayAmount = 0.9f },
            layer(VocalPreset.GOTH_CATHEDRAL))
        val baked = VocalStack.bake(input, stack)
        assertTrue(rms(baked) > 0.01)
        assertTrue(baked.all { abs(it) <= 1.001f })
        assertArrayEquals(original, input, 0f)
        // Panel inventory carries the new controls.
        for (id in listOf("effect-stack-add", "effect-stack-layer",
            "effect-stack-bake", "chorus", "reverb", "delay-echo",
            "ring-mod", "bitcrush", "formant")) {
            assertTrue(id, id in GridVocalPanel.CONTROL_IDS)
        }
        assertEquals("chorusAmount",
            GridVocalPanel.PARAM_CONTROL_FIELDS["chorus"])
        assertEquals("bitcrushAmount",
            GridVocalPanel.PARAM_CONTROL_FIELDS["bitcrush"])
    }

    @Test fun pitchFixSnapsToScale() {
        // Scale snap maths: A minor (root A=9), a note 40 cents
        // sharp of A snaps back to A; F# is not in A minor.
        assertEquals(69.0, StudioTools.nearestScaleMidi(69.4, 9, true), 0.001)
        assertEquals(69.0, StudioTools.nearestScaleMidi(68.6, 9, true), 0.001)
        val snapped = StudioTools.nearestScaleMidi(66.0, 9, true) // F#
        assertTrue(snapped == 65.0 || snapped == 67.0)
        // Audio: sing A4 40 cents sharp, Pitch Fix hard snaps it
        // closer to A4 than it started.
        val sharpHz = 440.0 * Math.pow(2.0, 0.4 / 12.0)
        // Pure tone + a little harmonic, like a held sung note.
        val input = FloatArray((1.5 * SAMPLE_RATE).toInt()) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            (sin(2 * PI * sharpHz * t) * 0.6 +
                sin(2 * PI * sharpHz * 2 * t) * 0.15).toFloat()
        }
        val fixed = StudioTools.pitchCorrect(
            input, SAMPLE_RATE, 9, true, 1f, 0.98f, keepFormant = true)
        fun centsOff(audio: FloatArray): Double {
            val frame = audio.copyOfRange(
                audio.size / 2, audio.size / 2 + 4096)
            val hz = StudioTools.estimatePitchHz(frame, SAMPLE_RATE)
            assertTrue("pitch found", hz > 0)
            return abs(StudioTools.hzToMidi(hz) - 69.0)
        }
        assertTrue("snapped closer: ${centsOff(fixed)} vs ${centsOff(input)}",
            centsOff(fixed) < centsOff(input))
        assertTrue(centsOff(fixed) < 0.25)
        // Natural vs hard-tune robot sound different; keep-formant
        // is its own setting and saves/loads.
        val natural = StudioTools.pitchCorrect(
            input, SAMPLE_RATE, 9, true, 0.5f, 0.1f, keepFormant = true)
        assertTrue(diffRms(natural, fixed) > 0.001)
        val project = Project(name = "pitchfix")
        VocalGridRows.ensureDefaultRows(project)
        project.vocalTracks[0].params.apply {
            correctionStrength = 1f; correctionSpeed = 0.98f
            correctionKey = 9; correctionMinor = true
            correctionKeepFormant = true
        }
        project.vocalTracks[0].effectStack.add(
            layer(VocalPreset.CLEAN) {
                correctionStrength = 1f; correctionSpeed = 0.98f
                correctionKey = 9; correctionKeepFormant = true
            })
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertTrue(loaded.vocalTracks[0].params.correctionKeepFormant)
        assertTrue(loaded.vocalTracks[0].effectStack[0]
            .params.correctionKeepFormant)
        // Pitch Fix as a stack layer bakes.
        val baked = VocalStack.bake(input, listOf(
            layer(VocalPreset.CLEAN) {
                correctionStrength = 1f; correctionSpeed = 0.98f
                correctionKey = 9; correctionKeepFormant = true
            },
            layer(VocalPreset.HELLEKTRO_SHRIEK)))
        assertTrue(rms(baked) > 0.005)
    }

    @Test fun genreScreamPresetsAreHarshHighNotDeep() {
        val genre = listOf(
            VocalPreset.AGGROTECH_SCREAM, VocalPreset.HELLEKTRO_SHRIEK,
            VocalPreset.HARSH_EBM_SCREAM, VocalPreset.TERROR_EBM_SHRIEK,
            VocalPreset.INDUSTRIAL_SHRIEK, VocalPreset.DARK_ELECTRO_SCREAM)
        for (preset in genre) {
            val p = VocalChain.paramsFor(preset)
            assertTrue("$preset pitch up", p.pitchShift >= 3.0)
            assertTrue("$preset formant UP not deep", p.formantShift >= 1.0)
            assertTrue("$preset monster low (not deep)", p.monster <= 0.25f)
            assertTrue("$preset cluster", p.cluster >= 0.7f)
            assertTrue("$preset distortion", p.distortionAmount >= 0.55f)
            assertTrue("$preset chorus/ring/bitcrush own knobs",
                p.chorusAmount > 0f && p.ringModAmount > 0f &&
                    p.bitcrushAmount > 0f)
            val out = VocalStack.bake(vocalLike(0.5), listOf(layer(preset)))
            assertTrue(rms(out) > 0.005)
            assertTrue(out.all { abs(it) <= 1.001f })
        }
        // Genre shriek stacked on genre shriek, then baked: audible.
        val stacked = VocalStack.bake(vocalLike(), listOf(
            layer(VocalPreset.HELLEKTRO_SHRIEK),
            layer(VocalPreset.AGGROTECH_SCREAM) { chorusAmount = 0.9f }))
        assertTrue(rms(stacked) > 0.01)
    }
}
