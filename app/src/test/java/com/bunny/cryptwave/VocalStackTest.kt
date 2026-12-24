package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

/**
 * Voice Layers (Bunny, Dec 18): stack effect layers on top of each
 * other in order, reorder / remove / bypass, hear the whole stack
 * live, Apply / Bake into a new take with the original kept, then
 * layer more and bake again. Plus more voice changing: high
 * distorted scream / shriek / growl presets, pitch + formant,
 * distortion kinds, and Chorus / Delay / Reverb / Ring Mod /
 * Bitcrush each its own live control. Old songs load unchanged.
 */
class VocalStackTest {

    private fun vocalLike(seconds: Double = 1.0, hz: Double = 196.0): FloatArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = 0.75 + 0.25 * sin(2 * PI * 4.0 * t)
            ((sin(2 * PI * hz * t) * 0.55 +
                sin(2 * PI * hz * 2 * t) * 0.25 +
                sin(2 * PI * hz * 3.01 * t) * 0.12) * env * 0.6).toFloat()
        }
    }

    private fun rms(a: FloatArray, from: Int = 0, to: Int = a.size): Double {
        var sum = 0.0
        var count = 0
        for (i in from until minOf(to, a.size)) {
            sum += a[i].toDouble() * a[i]; count++
        }
        return sqrt(sum / maxOf(1, count))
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

    private fun quietParams(): VocalParams =
        VocalChain.paramsFor(VocalPreset.CLEAN).apply {
            cluster = 0f; grit = 0f; metal = 0f; space = 0f
            monster = 0f; words = 0f
            chorusAmount = 0f; delayAmount = 0f; reverbAmount = 0f
            ringModAmount = 0f; bitcrushAmount = 0f
        }

    private fun projectWithClip(): Pair<Project, VocalClip> {
        val project = Project("T", 120.0)
        project.patterns.clear()
        project.patterns.add(Pattern("Grid", 32, Channel.defaultChannels()))
        project.blocks.add(Block(0, 0))
        project.blocks.add(Block(0, 2))
        VocalGridRows.ensure(project)
        val row = project.vocalRows[0]
        row.preset = VocalPreset.CLASSIC_HELLEKTRO
        row.params = VocalChain.paramsFor(VocalPreset.CLASSIC_HELLEKTRO)
        val clip = VocalClip(
            "take.wav", 0, row.preset, 0.9f, row.params.copy(),
            name = "Take 1", trackId = row.id, durationSteps = 32.0
        )
        project.vocalClips.add(clip)
        VocalGridRows.applyRowToClips(project, row)
        return project to clip
    }

    @Test
    fun seedKeepsCurrentSoundAsLayerOne() {
        val (project, clip) = projectWithClip()
        val row = project.vocalRows[0]
        row.params.grit = 0.77f
        assertTrue(VocalStacks.seedFromCurrentSound(project, clip))
        assertEquals(1, clip.effectStack.size)
        val layer = clip.effectStack[0]
        assertEquals(VocalPreset.CLASSIC_HELLEKTRO, layer.preset)
        assertEquals(0.77f, layer.params.grit, 0.0001f)
        // A copy: later row tweaks do not rewrite the layer.
        row.params.grit = 0.1f
        assertEquals(0.77f, layer.params.grit, 0.0001f)
        // Seeding again changes nothing.
        assertFalse(VocalStacks.seedFromCurrentSound(project, clip))
        assertEquals(1, clip.effectStack.size)
    }

    @Test
    fun addLayersOnTopInOrderPresetsAndSavedVersions() {
        val (project, clip) = projectWithClip()
        VocalStacks.seedFromCurrentSound(project, clip)
        val second = VocalStacks.addLayer(clip, VocalPreset.ROBOT)
        val mine = VocalChain.paramsFor(VocalPreset.CHOIR).apply {
            pitchShift = 3.0
        }
        val third = VocalStacks.addLayer(
            clip, VocalPreset.CHOIR, mine, "My Choir"
        )
        assertNotNull(second); assertNotNull(third)
        assertEquals(
            listOf("Classic Hellektro", "Robot Voice", "My Choir"),
            clip.effectStack.map { it.name }
        )
        assertEquals(3.0, clip.effectStack[2].params.pitchShift, 0.0)
        // Layer params are copies, not the caller's object.
        mine.pitchShift = 9.0
        assertEquals(3.0, clip.effectStack[2].params.pitchShift, 0.0)
        assertTrue(VocalStacks.describe(clip).contains("1. Classic"))
        assertTrue(VocalStacks.describe(clip).contains("3. My Choir"))
    }

    @Test
    fun reorderRemoveBypassMixDuplicateAndBound() {
        val (_, clip) = projectWithClip()
        VocalStacks.addLayer(clip, VocalPreset.ROBOT)
        VocalStacks.addLayer(clip, VocalPreset.CHOIR)
        VocalStacks.addLayer(clip, VocalPreset.CLEAN)
        assertTrue(VocalStacks.moveLayer(clip, 2, -1))
        assertEquals(
            listOf("Robot Voice", "Clean", "Choir"),
            clip.effectStack.map { it.name }
        )
        assertFalse(VocalStacks.moveLayer(clip, 0, -1))
        assertFalse(VocalStacks.moveLayer(clip, 2, 1))
        assertTrue(VocalStacks.setBypass(clip, 1, true))
        assertEquals(
            listOf("Robot Voice", "Choir"),
            VocalStacks.enabledLayers(clip).map { it.name }
        )
        assertTrue(VocalStacks.setMix(clip, 0, 0.4f))
        assertEquals(0.4f, clip.effectStack[0].mix, 0.0001f)
        assertTrue(VocalStacks.duplicateLayer(clip, 0))
        assertEquals("Robot Voice copy", clip.effectStack[1].name)
        assertTrue(VocalStacks.removeLayer(clip, 1))
        assertEquals(3, clip.effectStack.size)
        assertFalse(VocalStacks.removeLayer(clip, 9))
        while (clip.effectStack.size < VocalStacks.MAX_LAYERS) {
            assertNotNull(VocalStacks.addLayer(clip, VocalPreset.CLEAN))
        }
        assertNull(VocalStacks.addLayer(clip, VocalPreset.CLEAN))
        assertFalse(VocalStacks.duplicateLayer(clip, 0))
    }

    @Test
    fun stackOrderChangesTheSound() {
        val input = vocalLike()
        val distort = VocalEffectLayer(
            "Distort", VocalPreset.CLEAN,
            quietParams().apply {
                distortionAmount = 0.9f
                distortionType = DistortionType.FUZZ
            }
        )
        val pitchDown = VocalEffectLayer(
            "Pitch down", VocalPreset.CLEAN,
            quietParams().apply { pitchShift = -12.0 }
        )
        val distortFirst = VocalStacks.bakeStack(
            input, listOf(distort.copy(), pitchDown.copy()), 120.0
        )
        val pitchFirst = VocalStacks.bakeStack(
            input, listOf(pitchDown.copy(), distort.copy()), 120.0
        )
        assertTrue(rms(distortFirst) > 0.01)
        assertTrue(rms(pitchFirst) > 0.01)
        assertTrue(
            "order must matter: ${diffRms(distortFirst, pitchFirst)}",
            diffRms(distortFirst, pitchFirst) > 0.01
        )
    }

    @Test
    fun bypassedLayersAreSkippedAndAllBypassedIsDry() {
        val input = vocalLike()
        val robot = VocalEffectLayer(
            "Robot", VocalPreset.ROBOT,
            VocalChain.paramsFor(VocalPreset.ROBOT)
        )
        val bypassed = robot.copy().apply { bypass = true }
        val dry = VocalStacks.bakeStack(input, listOf(bypassed), 120.0)
        assertEquals(input.size * 2, dry.size)
        for (i in input.indices) {
            assertEquals(input[i], dry[i * 2], 0.0f)
            assertEquals(input[i], dry[i * 2 + 1], 0.0f)
        }
        // One bypassed + one live = just the live one.
        val choir = VocalEffectLayer(
            "Choir", VocalPreset.CHOIR,
            VocalChain.paramsFor(VocalPreset.CHOIR)
        )
        val both = VocalStacks.bakeStack(
            input, listOf(bypassed.copy(), choir.copy()), 120.0
        )
        val onlyChoir = VocalStacks.bakeStack(
            input, listOf(choir.copy()), 120.0
        )
        assertEquals(0.0, diffRms(both, onlyChoir), 0.000001)
        // Mix 0 = what came into the layer, untouched.
        val zeroMix = VocalEffectLayer(
            "Robot", VocalPreset.ROBOT,
            VocalChain.paramsFor(VocalPreset.ROBOT), mix = 0f
        )
        val zeroOut = VocalStacks.bakeStack(input, listOf(zeroMix), 120.0)
        for (i in input.indices) {
            assertEquals(input[i], zeroOut[i * 2], 0.000001f)
        }
    }

    @Test
    fun bakeTwiceOriginalKeptAndUnchanged() {
        val (project, clip) = projectWithClip()
        val input = vocalLike()
        val originalAudio = input.copyOf()
        VocalStacks.seedFromCurrentSound(project, clip)
        VocalStacks.addLayer(clip, VocalPreset.HIGH_BANSHEE_SHRIEK)

        // First bake.
        val bakedStereo = VocalStacks.bakeStack(
            input, clip.effectStack, project.bpm
        )
        assertTrue(rms(bakedStereo) > 0.01)
        assertArrayEquals(originalAudio, input, 0.0f)
        val baked = VocalStacks.placeBakedTake(
            project, clip, "Take 1 baked.wav",
            bakedStereo.size / 2.0 / SAMPLE_RATE
        )
        // Original kept in the song, muted as a take, stack intact.
        assertTrue(project.vocalClips.contains(clip))
        assertTrue(clip.takeMute)
        assertEquals(2, clip.effectStack.size)
        assertEquals("take.wav", clip.fileName)
        // Baked take: same place/row, clean, ready for more layers.
        assertEquals("Take 1 baked", baked.name)
        assertTrue(baked.bakedTake)
        assertTrue(baked.effectStack.isEmpty())
        assertFalse(baked.takeMute)
        assertEquals(clip.startBar, baked.startBar)
        assertEquals(clip.trackId, baked.trackId)
        assertEquals(
            project.vocalClips.indexOf(clip) + 1,
            project.vocalClips.indexOf(baked)
        )
        // Seeding a baked take must not put the row preset back on.
        assertFalse(VocalStacks.seedFromCurrentSound(project, baked))
        assertTrue(baked.effectStack.isEmpty())

        // Layer more on top of the baked sound and bake again.
        val bakedMono = FloatArray(bakedStereo.size / 2) { frame ->
            (bakedStereo[frame * 2] + bakedStereo[frame * 2 + 1]) * 0.5f
        }
        val bakedMonoBefore = bakedMono.copyOf()
        VocalStacks.addLayer(baked, VocalPreset.DEMON_GROWL)
        VocalStacks.addLayer(baked, VocalPreset.FACTORY_ROBOT)
        val secondStereo = VocalStacks.bakeStack(
            bakedMono, baked.effectStack, project.bpm
        )
        assertArrayEquals(bakedMonoBefore, bakedMono, 0.0f)
        assertTrue(rms(secondStereo) > 0.01)
        assertTrue(diffRms(secondStereo, bakedStereo) > 0.01)
        val baked2 = VocalStacks.placeBakedTake(
            project, baked, "Take 1 baked-2.wav",
            secondStereo.size / 2.0 / SAMPLE_RATE
        )
        assertEquals("Take 1 baked 2", baked2.name)
        assertTrue(baked.takeMute)
        assertEquals(3, project.vocalClips.size)
        assertTrue(project.vocalClips.contains(clip))
    }

    @Test
    fun saveLoadStackOrderBypassMixAndAmounts() {
        val (project, clip) = projectWithClip()
        VocalStacks.seedFromCurrentSound(project, clip)
        val layer = VocalStacks.addLayer(
            clip, VocalPreset.HIGH_BANSHEE_SHRIEK
        )!!
        layer.mix = 0.65f
        layer.params.chorusAmount = 0.11f
        layer.params.delayAmount = 0.22f
        layer.params.reverbAmount = 0.33f
        layer.params.ringModAmount = 0.44f
        layer.params.bitcrushAmount = 0.55f
        VocalStacks.addLayer(clip, VocalPreset.DEMON_GROWL)
        VocalStacks.setBypass(clip, 2, true)
        val baked = VocalStacks.placeBakedTake(
            project, clip, "baked.wav", 2.0
        )
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val loadedClip = loaded.vocalClips.first { it.fileName == "take.wav" }
        assertEquals(
            listOf(
                "Classic Hellektro", "High Banshee Shriek", "Demon Growl"
            ),
            loadedClip.effectStack.map { it.name }
        )
        assertEquals(
            VocalPreset.HIGH_BANSHEE_SHRIEK,
            loadedClip.effectStack[1].preset
        )
        assertEquals(0.65f, loadedClip.effectStack[1].mix, 0.0001f)
        assertTrue(loadedClip.effectStack[2].bypass)
        val p = loadedClip.effectStack[1].params
        assertEquals(0.11f, p.chorusAmount, 0.0001f)
        assertEquals(0.22f, p.delayAmount, 0.0001f)
        assertEquals(0.33f, p.reverbAmount, 0.0001f)
        assertEquals(0.44f, p.ringModAmount, 0.0001f)
        assertEquals(0.55f, p.bitcrushAmount, 0.0001f)
        assertEquals(9.0, p.pitchShift, 0.0)
        val loadedBaked = loaded.vocalClips.first { it.fileName == "baked.wav" }
        assertTrue(loadedBaked.bakedTake)
        assertTrue(loadedBaked.effectStack.isEmpty())
        assertEquals(baked.name, loadedBaked.name)
    }

    @Test
    fun oldSongWithoutStackLoadsExactlyAsBefore() {
        val (project, clip) = projectWithClip()
        val json = ProjectIO.save(project)
        // Strip everything V3.22 added, like a V3.21 song file.
        val old = json
            .replace(Regex(", \"effectStack\": \\[[^]]*]"), "")
            .replace(Regex(", \"bakedTake\": (true|false)"), "")
            .replace(Regex(", \"chorusAmount\": [^,}]+"), "")
            .replace(Regex(", \"delayAmount\": [^,}]+"), "")
            .replace(Regex(", \"reverbAmount\": [^,}]+"), "")
            .replace(Regex(", \"ringModAmount\": [^,}]+"), "")
            .replace(Regex(", \"bitcrushAmount\": [^,}]+"), "")
        assertFalse(old.contains("effectStack"))
        val loaded = ProjectIO.load(old)
        val loadedClip = loaded.vocalClips.first()
        assertTrue(loadedClip.effectStack.isEmpty())
        assertFalse(loadedClip.bakedTake)
        assertEquals(-1f, loadedClip.params.chorusAmount, 0.0f)
        assertEquals(-1f, loadedClip.params.delayAmount, 0.0f)
        assertEquals(-1f, loadedClip.params.reverbAmount, 0.0f)
        assertEquals(-1f, loadedClip.params.ringModAmount, 0.0f)
        assertEquals(-1f, loadedClip.params.bitcrushAmount, 0.0f)
        assertEquals(clip.preset, loadedClip.preset)
        // Untouched amounts follow preset/Space/Metal as before.
        val amounts = VocalChain.effectAmounts(
            loadedClip.preset, loadedClip.params
        )
        assertEquals(loadedClip.params.space, amounts.delay, 0.0001f)
        assertEquals(loadedClip.params.space, amounts.reverb, 0.0001f)
        assertEquals(loadedClip.params.metal, amounts.ringMod, 0.0001f)
        assertEquals(loadedClip.params.metal, amounts.bitcrush, 0.0001f)
    }

    private fun streamStack(
        input: FloatArray, clip: VocalClip,
        legacyPreset: VocalPreset, legacyParams: VocalParams,
        atBlock: (Int) -> Unit = {}
    ): FloatArray {
        val processor = LiveVocalStackProcessor()
        processor.rawPeak = input.maxOfOrNull { abs(it) } ?: 0f
        val block = 1024
        val out = FloatArray(input.size * 2)
        val inBuf = FloatArray(block)
        val outBuf = FloatArray(block * 2)
        var pos = 0
        var blockIndex = 0
        while (pos < input.size) {
            atBlock(blockIndex)
            val n = minOf(block, input.size - pos)
            inBuf.fill(0f)
            input.copyInto(inBuf, 0, pos, pos + n)
            processor.processBlock(
                inBuf, 0, block, clip, legacyPreset, legacyParams,
                120.0, outBuf, 0
            )
            outBuf.copyInto(out, pos * 2, 0, n * 2)
            pos += n
            blockIndex++
        }
        return out
    }

    @Test
    fun liveWholeStackAndBypassHeardWhilePlaying() {
        val (project, clip) = projectWithClip()
        val input = vocalLike(2.0)
        val row = project.vocalRows[0]
        val single = streamStack(input, clip, row.preset, row.params)
        VocalStacks.seedFromCurrentSound(project, clip)
        VocalStacks.addLayer(clip, VocalPreset.FACTORY_ROBOT)
        val stacked = streamStack(input, clip, row.preset, row.params)
        assertTrue(rms(stacked) > 0.01)
        assertTrue(diffRms(stacked, single) > 0.01)
        // Bypass the top layer mid-play: the sound changes at once,
        // no restart, and lands back near the single-layer sound.
        val liveClip = clip.copy()
        val live = streamStack(input, liveClip, row.preset, row.params) { block ->
            if (block == 45) {
                VocalStacks.setBypass(liveClip, 1, true)
            }
        }
        val lateFrom = (1.6 * SAMPLE_RATE).toInt() * 2
        val lateDiff = diffRms(
            live.copyOfRange(lateFrom, live.size),
            stacked.copyOfRange(lateFrom, stacked.size)
        )
        assertTrue("bypass heard live: $lateDiff", lateDiff > 0.005)
    }

    @Test
    fun songRenderUsesStackAndBakedTakeIsDry() {
        val (project, clip) = projectWithClip()
        val input = vocalLike(2.0)
        val audio = mapOf("take.wav" to input)
        val plain = Engine.renderProject(project, audio)
        VocalStacks.seedFromCurrentSound(project, clip)
        VocalStacks.addLayer(clip, VocalPreset.HIGH_BANSHEE_SHRIEK)
        VocalStacks.addLayer(clip, VocalPreset.DEMON_GROWL)
        val stacked = Engine.renderProject(project, audio)
        assertTrue(rms(stacked) > 0.005)
        assertTrue(diffRms(stacked, plain) > 0.005)
        // Baked take, no layers: the row preset is not re-applied.
        val bakedProject = projectWithClip().first
        val bakedClip = bakedProject.vocalClips[0]
        bakedClip.bakedTake = true
        val bakedRender = Engine.renderProject(bakedProject, audio)
        assertTrue(rms(bakedRender) > 0.005)
        assertTrue(diffRms(bakedRender, plain) > 0.005)
        assertEquals(
            0, VocalStacks.tailSamples(bakedClip, bakedClip.params)
        )
        assertTrue(
            VocalStacks.tailSamples(clip, clip.params) >
                VocalStacks.tailSamples(bakedClip, bakedClip.params)
        )
    }

    @Test
    fun clipCopyAndRowDuplicateDeepCopyStack() {
        val (project, clip) = projectWithClip()
        VocalStacks.addLayer(clip, VocalPreset.ROBOT)
        val copy = clip.copy()
        copy.effectStack[0].params.grit = 0.99f
        copy.effectStack[0].bypass = true
        assertNotEquals(0.99f, clip.effectStack[0].params.grit)
        assertFalse(clip.effectStack[0].bypass)
        val dupIndex = VocalGridRows.duplicate(project, 0)
        val dupClip = project.vocalClips.last()
        assertTrue(dupIndex > 0)
        assertEquals(1, dupClip.effectStack.size)
        dupClip.effectStack[0].mix = 0.2f
        assertEquals(1f, clip.effectStack[0].mix, 0.0001f)
    }

    @Test
    fun eachSeparateEffectAmountChangesTheSound() {
        val input = vocalLike()
        fun bakeWith(change: VocalParams.() -> Unit): FloatArray {
            val params = quietParams().apply(change)
            return bakeAdjustedVocal(
                input, VocalPreset.CLEAN, params, 120.0
            )
        }
        val base = bakeWith { }
        val chorus = bakeWith { chorusAmount = 1f }
        val delay = bakeWith { delayAmount = 1f }
        val reverb = bakeWith { reverbAmount = 1f }
        val ring = bakeWith { ringModAmount = 1f }
        val crush = bakeWith { bitcrushAmount = 1f }
        for ((name, out) in listOf(
            "chorus" to chorus, "delay" to delay, "reverb" to reverb,
            "ring" to ring, "bitcrush" to crush
        )) {
            assertTrue("$name silent", rms(out) > 0.005)
            assertTrue(
                "$name must change the sound: ${diffRms(out, base)}",
                diffRms(out, base) > 0.003
            )
        }
        // Ring and crush are truly separate from each other.
        assertTrue(diffRms(ring, crush) > 0.003)
        // Delay/reverb tails ring past the dry end.
        val tailFrom = input.size * 2
        assertTrue(rms(delay, tailFrom) > rms(base, tailFrom) + 0.001)
        assertTrue(rms(reverb, tailFrom) > rms(base, tailFrom) + 0.001)
        // Explicit amounts win over Space/Metal; untouched follow.
        val params = VocalChain.paramsFor(VocalPreset.ROBOT).apply {
            delayAmount = 0f; ringModAmount = 0f
        }
        val amounts = VocalChain.effectAmounts(VocalPreset.ROBOT, params)
        assertEquals(0f, amounts.delay, 0.0f)
        assertEquals(0f, amounts.ringMod, 0.0f)
        assertEquals(params.space, amounts.reverb, 0.0001f)
        assertEquals(params.metal, amounts.bitcrush, 0.0001f)
    }

    @Test
    fun newScreamShriekGrowlPresets() {
        val input = vocalLike(0.7)
        val high = listOf(
            VocalPreset.HIGH_BANSHEE_SHRIEK,
            VocalPreset.WITCH_HOUSE_SHRIEK,
            VocalPreset.SIREN_TERROR_SCREAM,
            VocalPreset.HELLEKTRO_HIGH_SCREAM
        )
        val growl = listOf(
            VocalPreset.DEMON_GROWL,
            VocalPreset.GRAVE_MONSTER_GROWL,
            VocalPreset.FACTORY_BEAST_GROWL,
            VocalPreset.MID_DEMON_SHOUT
        )
        assertEquals(59, VocalPreset.values().size) // +9 Voice Pitcher (3.24)
        for (preset in high) {
            val params = VocalChain.paramsFor(preset)
            assertTrue("$preset pitch up", params.pitchShift >= 4.0)
            assertTrue("$preset formant up", params.formantShift >= 1.0)
            assertTrue("$preset distorted", params.distortionAmount > 0.3f)
        }
        for (preset in growl) {
            val params = VocalChain.paramsFor(preset)
            assertTrue("$preset pitch down", params.pitchShift <= -2.0)
            assertTrue("$preset formant down", params.formantShift <= -2.0)
            assertTrue("$preset growl", params.growlEnhance > 0.4f)
        }
        for (preset in high + growl) {
            val params = VocalChain.paramsFor(preset)
            // Each separate amount is set on the new presets.
            assertTrue(params.chorusAmount >= 0f)
            assertTrue(params.delayAmount >= 0f)
            assertTrue(params.reverbAmount >= 0f)
            assertTrue(params.ringModAmount >= 0f)
            assertTrue(params.bitcrushAmount >= 0f)
            val out = VocalStacks.bakeStack(
                input,
                listOf(VocalEffectLayer(preset.displayName, preset, params)),
                120.0
            )
            assertTrue("$preset silent", rms(out) > 0.005)
            assertTrue(
                "$preset finite",
                out.all { it.isFinite() && abs(it) <= 1.0f }
            )
        }
    }

    @Test
    fun pitchFormantAndDistortionKindsChangeTheSound() {
        val input = vocalLike()
        fun bakeWith(change: VocalParams.() -> Unit): FloatArray =
            bakeAdjustedVocal(
                input, VocalPreset.CLEAN,
                quietParams().apply(change), 120.0
            )
        val base = bakeWith { }
        val pitched = bakeWith { pitchShift = 9.0 }
        val formant = bakeWith { formantShift = -5.0 }
        assertTrue(diffRms(pitched, base) > 0.01)
        assertTrue(diffRms(formant, base) > 0.003)
        val kinds = DistortionType.values().map { kind ->
            kind to bakeWith {
                distortionAmount = 0.85f
                distortionType = kind
            }
        }
        for ((kind, out) in kinds) {
            assertTrue("$kind silent", rms(out) > 0.005)
            assertTrue(
                "$kind must distort: ${diffRms(out, base)}",
                diffRms(out, base) > 0.003
            )
        }
        // Kinds are not all the same sound.
        val fuzz = kinds.first { it.first == DistortionType.FUZZ }.second
        val tube = kinds.first { it.first == DistortionType.TUBE }.second
        val crush = kinds.first { it.first == DistortionType.BITCRUSH }.second
        assertTrue(diffRms(fuzz, tube) > 0.003)
        assertTrue(diffRms(fuzz, crush) > 0.003)
    }

    @Test
    fun pitchCorrectionScalesSnapToKeyNotes() {
        // A minor (root 9): A B C D E F G. 58.4 (A# +40c) -> A or B.
        assertEquals(
            57.0,
            StudioTools.nearestScaleMidi(57.4, 9, CorrectionScale.MINOR),
            0.0
        )
        assertEquals(
            59.0,
            StudioTools.nearestScaleMidi(58.6, 9, CorrectionScale.MINOR),
            0.0
        )
        // Phrygian in E (root 4) has F: 65.4 -> F 65, not E.
        assertEquals(
            65.0,
            StudioTools.nearestScaleMidi(65.4, 4, CorrectionScale.PHRYGIAN),
            0.0
        )
        // Minor pentatonic in A has no B or F.
        val penta = StudioTools.nearestScaleMidi(
            59.0, 9, CorrectionScale.MINOR_PENTATONIC
        )
        assertTrue(penta == 57.0 || penta == 60.0)
        // Chromatic snaps to the nearest note, any key.
        assertEquals(
            61.0,
            StudioTools.nearestScaleMidi(60.6, 3, CorrectionScale.CHROMATIC),
            0.0
        )
        // Harmonic minor in A has G# (56/68), natural minor has G.
        assertEquals(
            68.0,
            StudioTools.nearestScaleMidi(
                67.6, 9, CorrectionScale.HARMONIC_MINOR
            ),
            0.0
        )
        assertEquals(
            67.0,
            StudioTools.nearestScaleMidi(67.4, 9, CorrectionScale.MINOR),
            0.0
        )
        // Every scale, every root: result is always a scale note.
        for (scale in CorrectionScale.values()) {
            for (root in 0..11) {
                var midi = 50.0
                while (midi < 75.0) {
                    val snapped =
                        StudioTools.nearestScaleMidi(midi, root, scale)
                    val pc = ((snapped.toInt() - root) % 12 + 12) % 12
                    assertTrue(
                        "$scale root $root midi $midi -> $snapped",
                        pc in scale.intervals
                    )
                    midi += 0.37
                }
            }
        }
    }

    @Test
    fun pitchCorrectionStrengthSpeedFormantKeepAndPresets() {
        // Detuned +45 cents from A3, like the old V3 test.
        val detuned = FloatArray((1.5 * SAMPLE_RATE).toInt()) { i ->
            val freq = 220.0 * 2.0.pow(45.0 / 1200.0)
            val env = minOf(1.0, i / 2000.0) *
                minOf(1.0, (1.5 * SAMPLE_RATE - i) / 4000.0)
            ((sin(2 * PI * freq * i / SAMPLE_RATE) * 0.6 +
                sin(2 * PI * freq * 2 * i / SAMPLE_RATE) * 0.25) *
                env * 0.8).toFloat()
        }
        fun centsFromA(audio: FloatArray): Double {
            val hz = StudioTools.estimatePitchHz(
                audio.copyOfRange(
                    SAMPLE_RATE / 2, SAMPLE_RATE / 2 + 8192
                ), SAMPLE_RATE
            )
            return (StudioTools.hzToMidi(hz) - 57.0) * 100
        }
        val before = centsFromA(detuned)
        assertTrue(abs(before) > 20)
        // Strength 0 = untouched, exactly.
        val off = StudioTools.pitchCorrect(
            detuned, SAMPLE_RATE, 9, CorrectionScale.MINOR, 0f, 1f
        )
        assertArrayEquals(detuned, off, 0.0f)
        // Hard snap pulls it onto A.
        val hard = StudioTools.pitchCorrect(
            detuned, SAMPLE_RATE, 9, CorrectionScale.MINOR, 1f, 1f
        )
        assertTrue(
            "hard ${centsFromA(hard)} vs before $before",
            abs(centsFromA(hard)) < abs(before)
        )
        // Half strength lands between.
        val half = StudioTools.pitchCorrect(
            detuned, SAMPLE_RATE, 9, CorrectionScale.MINOR, 0.5f, 1f
        )
        assertTrue(diffRms(half, hard) > 0.001)
        assertTrue(diffRms(half, detuned) > 0.001)
        // Natural speed eases in: early audio differs from hard.
        val natural = StudioTools.pitchCorrect(
            detuned, SAMPLE_RATE, 9, CorrectionScale.MINOR, 1f, 0f
        )
        assertTrue(diffRms(natural, hard) > 0.001)
        // Formant keep on/off are different sounds, both finite.
        val keep = StudioTools.pitchCorrect(
            detuned, SAMPLE_RATE, 9, CorrectionScale.MINOR, 1f, 1f,
            formantKeep = true
        )
        val travel = StudioTools.pitchCorrect(
            detuned, SAMPLE_RATE, 9, CorrectionScale.MINOR, 1f, 1f,
            formantKeep = false
        )
        assertTrue(diffRms(keep, travel) > 0.0005)
        assertTrue(travel.all { it.isFinite() })
        // Presets: natural to hard robot, key/scale untouched.
        val params = VocalParams().apply {
            correctionKey = 4
            correctionScale = CorrectionScale.PHRYGIAN
        }
        for (index in StudioTools.CORRECTION_PRESET_NAMES.indices) {
            assertTrue(StudioTools.applyCorrectionPreset(params, index))
            assertEquals(4, params.correctionKey)
            assertEquals(CorrectionScale.PHRYGIAN, params.correctionScale)
        }
        assertFalse(StudioTools.applyCorrectionPreset(params, 99))
        StudioTools.applyCorrectionPreset(params, 2)
        assertEquals(1f, params.correctionStrength, 0.0f)
        assertTrue(params.correctionSpeed > 0.9f)
        StudioTools.applyCorrectionPreset(params, 5)
        assertTrue(params.correctionSpeed < 0.2f)
        assertTrue(params.correctionFormantKeep)
        // Generic name only, in every preset/layer name we ship.
        for (name in StudioTools.CORRECTION_PRESET_NAMES +
            VocalPreset.values().map { it.displayName }) {
            assertFalse(name.lowercase().contains("auto" + "-tune"))
            assertFalse(name.lowercase().contains("auto" + "tune"))
        }
    }

    @Test
    fun pitchCorrectionLayerableLiveAndBake() {
        val (project, clip) = projectWithClip()
        val input = vocalLike(1.5, 220.0 * 2.0.pow(45.0 / 1200.0))
        val row = project.vocalRows[0]
        // A correction layer under a scream layer.
        val correction = VocalStacks.addLayer(
            clip, VocalPreset.CLEAN,
            quietParams().apply {
                correctionStrength = 1f
                correctionSpeed = 0.98f
                correctionKey = 9
                correctionScale = CorrectionScale.MINOR
                correctionFormantKeep = true
            },
            "Pitch Correction"
        )!!
        VocalStacks.addLayer(clip, VocalPreset.HELLEKTRO_TERROR_SHRIEK)
        val baked = VocalStacks.bakeStack(
            input, clip.effectStack, project.bpm
        )
        assertTrue(rms(baked) > 0.005)
        // Bypassing the correction layer changes the bake.
        VocalStacks.setBypass(clip, 0, true)
        val noCorrection = VocalStacks.bakeStack(
            input, clip.effectStack, project.bpm
        )
        assertTrue(diffRms(baked, noCorrection) > 0.003)
        VocalStacks.setBypass(clip, 0, false)
        // Live whole stack hears the correction layer too.
        val live = streamStack(input, clip, row.preset, row.params)
        assertTrue(rms(live) > 0.005)
        assertTrue(diffRms(live, noCorrection) > 0.003)
        // Save/load keeps key, scale, strength, speed, formant keep.
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val loadedLayer = loaded.vocalClips[0].effectStack[0]
        assertEquals(9, loadedLayer.params.correctionKey)
        assertEquals(
            CorrectionScale.MINOR, loadedLayer.params.correctionScale
        )
        assertEquals(1f, loadedLayer.params.correctionStrength, 0.0f)
        assertTrue(loadedLayer.params.correctionFormantKeep)
        assertEquals(correction.name, loadedLayer.name)
    }

    @Test
    fun genreScreamChainsDistinctDeepAndStackable() {
        val input = vocalLike(0.8)
        val genre = listOf(
            VocalPreset.AGGROTECH_BANSHEE_SHRIEK,
            VocalPreset.AGGROTECH_FACTORY_SHRIEK,
            VocalPreset.HELLEKTRO_TERROR_SHRIEK,
            VocalPreset.HELLEKTRO_CLUSTER_SCREAM,
            VocalPreset.HARSH_EBM_SHRIEK,
            VocalPreset.HARSH_EBM_COMMAND_SCREAM
        )
        val renders = genre.map { preset ->
            val params = VocalChain.paramsFor(preset)
            // Deep chains: distortion + formant + chorus chain set.
            assertTrue("$preset distortion", params.distortionAmount > 0.15f)
            assertTrue(params.chorusAmount >= 0f)
            assertTrue(params.delayAmount >= 0f)
            assertTrue(params.reverbAmount >= 0f)
            assertTrue(params.ringModAmount >= 0f)
            assertTrue(params.bitcrushAmount >= 0f)
            val out = VocalStacks.bakeStack(
                input,
                listOf(VocalEffectLayer(preset.displayName, preset, params)),
                140.0
            )
            assertTrue("$preset silent", rms(out) > 0.005)
            assertTrue(out.all { it.isFinite() && abs(it) <= 1.0f })
            preset to out
        }
        var minDiff = Double.MAX_VALUE
        for (i in renders.indices) for (j in i + 1 until renders.size) {
            minDiff = minOf(
                minDiff, diffRms(renders[i].second, renders[j].second)
            )
        }
        assertTrue("genre chains too similar: $minDiff", minDiff > 0.01)
        // Genre character: Hellektro cluster is widest, Harsh EBM
        // driest, Aggrotech most crushed/ringed.
        val hellektro = VocalChain.paramsFor(
            VocalPreset.HELLEKTRO_CLUSTER_SCREAM
        )
        val harsh = VocalChain.paramsFor(VocalPreset.HARSH_EBM_SHRIEK)
        val aggro = VocalChain.paramsFor(
            VocalPreset.AGGROTECH_FACTORY_SHRIEK
        )
        assertTrue(hellektro.cluster >= 1.0f)
        assertTrue(harsh.reverbAmount < hellektro.reverbAmount)
        assertTrue(aggro.bitcrushAmount > hellektro.bitcrushAmount)
        assertTrue(aggro.ringModAmount > harsh.ringModAmount)
        // Stack two genre chains and bake: different from either alone.
        val (_, clip) = projectWithClip()
        VocalStacks.addLayer(clip, VocalPreset.HELLEKTRO_TERROR_SHRIEK)
        VocalStacks.addLayer(clip, VocalPreset.AGGROTECH_BANSHEE_SHRIEK)
        val stacked = VocalStacks.bakeStack(
            input, clip.effectStack, 140.0
        )
        assertTrue(rms(stacked) > 0.005)
        for ((_, single) in renders) {
            assertTrue(diffRms(stacked, single) > 0.005)
        }
    }

}
