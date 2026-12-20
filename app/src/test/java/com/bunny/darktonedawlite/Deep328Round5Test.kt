package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

/**
 * Deep test round 5 for 3.28: another fresh combination — a
 * fast aggrotech song with screams/layers, whole-mix record,
 * save/load/export/stems, and a 350-op storm with
 * yet another seed and op mix.
 */
class Deep328Round5Test {

    private fun mono(seconds: Double, hz: Double = 196.0) =
        FloatArray((seconds * SAMPLE_RATE).toInt()) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            (sin(2 * PI * hz * t) * 0.35 +
                sin(2 * PI * hz * 3 * t) * 0.12).toFloat()
        }

    @Test
    fun aggrotechSongScreamsLayersWholeMixRecord() {
        val project = Project(name = "Deep328 Aggro", bpm = 168.0)
        project.patterns.clear()
        val loops = Loops.library()
        for (i in 0 until 5) project.patterns.add(loops[i].copy("A$i"))
        ChannelRows.normalizeRows(project)
        for (bar in 0 until 40 step 2) project.blocks.add(Block(bar / 2 % 5, bar))
        VocalGridRows.ensureDefaultRows(project)
        val audio = mutableMapOf("scream.wav" to mono(12.0, 174.0),
            "whisper.wav" to mono(12.0, 392.0))
        val screamPresets = listOf(
            VocalPreset.HELLEKTRO_SCREAM, VocalPreset.MODERN_AGGROTECH,
            VocalPreset.CLASSIC_HELLEKTRO, VocalPreset.EBM_SHOUT)
        for (i in 0 until 12) {
            val track = project.vocalTracks[i % project.vocalTracks.size]
            val clip = VocalClip(
                if (i % 2 == 0) "scream.wav" else "whisper.wav",
                0, screamPresets[i % screamPresets.size], 0.85f,
                VocalChain.paramsFor(screamPresets[i % screamPresets.size]),
                trackId = track.id, durationSteps = 32.0,
                trimStartSec = 0.0, trimEndSec = 4.0)
            VocalGridRows.setBlockStartStep(project, clip, i * 40.0)
            project.vocalClips.add(clip)
        }
        for (row in project.vocalTracks) {
            assertTrue(VocalMusicMatch.apply(project, row, row.preset,
                row.params).applied)
            assertTrue(VocalStack.addLayer(row.effectStack, "Pitcher",
                VocalPreset.VOICE_PITCHER_HARSH,
                VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_HARSH)))
            val baked = VocalStack.bake(audio["scream.wav"]!!,
                row.effectStack, project.bpm)
            assertTrue(baked.all { it.isFinite() })
            assertTrue(rmsOf(baked) > 0.001)
        }
        project.swing = 0.05f; project.masterPreset = "Club Loud"
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        val full = Engine.renderProject(project, audio)
        assertTrue(full.all { it.isFinite() && abs(it) <= 1.001f })
        assertTrue(rmsOf(full) > 0.005)
        assertTrue(Engine.renderVocalStem(project, audio)
            .all { it.isFinite() })
        assertTrue(Engine.renderMusicStem(project, audio)
            .all { it.isFinite() })
        // Record the whole mix; halfway, capture the vocal stem
        // instead (source swap mid-record must stay finite/safe).
        val vocalStem = Engine.renderVocalStem(project, audio)
        val capture = MixCapture(SAMPLE_RATE)
        capture.start()
        var at = 0
        repeat(160) { i ->
            val source = if (i < 80) full else vocalStem
            val block = FloatArray(4096 * 2) { k ->
                if (source.isEmpty()) 0f else source[(at + k) % source.size]
            }
            at += block.size
            assertTrue(block.all { it.isFinite() })
            if (capture.accepts(projectPlaying = true)) {
                capture.addBlock(ShortArray(block.size) { k ->
                    (block[k].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                })
            }
        }
        val mix = capture.stopToStereoFloat()
        assertEquals(160 * 4096 * 2, mix.size)
        assertTrue(mix.all { it.isFinite() })
        assertTrue(rmsOf(mix) > 0.005)
        assertEquals("project untouched", json, ProjectIO.save(project))
    }

    @Test
    fun storm350AnotherSeedAndMix() {
        val project = Project(name = "Deep328 Storm5", bpm = 122.0)
        project.patterns.clear()
        val loops = Loops.library()
        for (i in 0 until 3) project.patterns.add(loops[i + 2].copy("R$i"))
        ChannelRows.normalizeRows(project)
        for (bar in 0 until 24 step 2) project.blocks.add(Block(bar / 2 % 3, bar))
        VocalGridRows.ensureDefaultRows(project)
        val audio = mutableMapOf("take.wav" to mono(10.0, 261.0))
        for (i in 0 until 8) {
            val track = project.vocalTracks[i % project.vocalTracks.size]
            val clip = VocalClip("take.wav", 0, track.preset, 0.8f,
                track.params.copy(), trackId = track.id,
                durationSteps = 32.0, trimStartSec = 0.0, trimEndSec = 4.0)
            VocalGridRows.setBlockStartStep(project, clip, i * 32.0)
            project.vocalClips.add(clip)
        }
        val random = Random(555777)
        var landed = 0
        repeat(350) { i ->
            when (random.nextInt(10)) {
                0 -> {
                    val pattern = project.patterns[
                        random.nextInt(project.patterns.size)]
                    val state = StepInputState(
                        channelIndex = random.nextInt(
                            pattern.channels.size),
                        step = random.nextInt(32))
                    if (state.writeKey(pattern,
                            36 + random.nextInt(48),
                            random.nextFloat())) landed++
                }
                1 -> {
                    val pattern = project.patterns[
                        random.nextInt(project.patterns.size)]
                    val clip = GridClipboard.copy(project, pattern,
                        GridSelection(0, 2, 0, 15))
                    if (GridClipboard.paste(project, pattern, clip, 0,
                            random.nextInt(4) * 16).problem == null) landed++
                }
                2 -> if (project.vocalClips.isNotEmpty()) {
                    val clip = project.vocalClips[
                        random.nextInt(project.vocalClips.size)]
                    val dur = VocalClipEdit.durationSteps(project, clip, 10.0)
                    val a = random.nextDouble(0.0, maxOf(1.0, dur))
                    val part = VocalClipEdit.copyPart(project, clip, a,
                        a + random.nextDouble(0.5, 12.0), 10.0)
                    if (part.ok && VocalClipEdit.pastePart(project,
                            part.clip!!,
                            project.vocalTracks[random.nextInt(
                                project.vocalTracks.size)].id,
                            (random.nextInt(24) * 16).toDouble(),
                            VocalClipEdit.PasteMode.values()[
                                random.nextInt(3)]).ok) landed++
                }
                3 -> {
                    val channel = project.patterns[
                        random.nextInt(project.patterns.size)].channels[
                        random.nextInt(8)]
                    channel.eqLow = random.nextFloat() * 2 - 1
                    channel.eqMid = random.nextFloat() * 2 - 1
                    channel.eqHigh = random.nextFloat() * 2 - 1
                    channel.cutoff = random.nextFloat()
                    channel.volume = random.nextFloat() * 1.2f
                    landed++
                }
                4 -> {
                    val sel = TouchSelect.manualBySquares(
                        "${random.nextInt(1, 64)}", "${random.nextInt(1, 64)}",
                        "", "", 24, 128)
                    assertTrue(sel.selection != null || sel.problem != null)
                    landed++
                }
                5 -> {
                    project.bpm = 80.0 + random.nextInt(100)
                    project.swing = random.nextFloat() * 0.3f
                    project.humanize = random.nextFloat() * 0.3f
                    landed++
                }
                6 -> {
                    val row = project.vocalTracks[
                        random.nextInt(project.vocalTracks.size)]
                    if (row.effectStack.size < 3) {
                        val preset = VocalPreset.values()[
                            random.nextInt(VocalPreset.values().size)]
                        if (VocalStack.addLayer(row.effectStack, "S",
                                preset, VocalChain.paramsFor(preset)))
                            landed++
                    } else {
                        VocalStack.moveLayer(row.effectStack, 0,
                            row.effectStack.size - 1)
                        landed++
                    }
                }
                7 -> {
                    val block = Renderer.renderRange(project, 0.0,
                        8192, audio)
                    assertTrue(block.all { it.isFinite() })
                    landed++
                }
                8 -> {
                    val json = ProjectIO.save(project)
                    assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
                    landed++
                }
                else -> {
                    val pattern = project.patterns[
                        random.nextInt(project.patterns.size)]
                    StudioTools.velocityPaint(pattern,
                        random.nextInt(pattern.channels.size),
                        0, 31, 0.3f, 1.0f)
                    landed++
                }
            }
            while (project.vocalClips.size > 60)
                project.vocalClips.removeAt(
                    random.nextInt(project.vocalClips.size))
            for (p in project.patterns) for (ch in p.channels)
                while (ch.notes.size > 140) ch.notes.removeAt(0)
            if (i % 100 == 99) {
                assertTrue(Renderer.renderRange(project, 0.0,
                    SAMPLE_RATE, audio).all { it.isFinite() })
            }
        }
        assertTrue("storm5 landed $landed", landed > 200)
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        assertTrue(Engine.renderProject(project, audio)
            .all { it.isFinite() })
        assertTrue(Engine.renderVocalStem(project, audio)
            .all { it.isFinite() })
    }
}
