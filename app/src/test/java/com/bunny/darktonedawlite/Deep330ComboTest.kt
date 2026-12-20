package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Combinatorial deep test for 3.30 (Bunny Dec 20 2026: "check
 * everything and combinations of everything", test-fix-test until
 * perfect). The same real operations — chopped vocals (copy /
 * paste insert / overwrite / overlay, delete-close-gap, trim,
 * fades), Vocal Music Match, Voice Pitcher layers + bake, own
 * effects on a part, grid copy/paste, rows, groove, section loop,
 * undo restore, export round trips, save/load — are run in many
 * different ORDERS on a complex song, pairwise order swaps are
 * compared, save/load is interleaved between every operation vs
 * only at the end, and a 400-op mixed storm runs last. After every
 * combination: render finite + non-silent, stems finite, MIDI
 * parses, save/load exact, whole-mix capture works.
 */
class Deep330ComboTest {

    private fun mono(seconds: Double, hz: Double = 220.0) =
        FloatArray((seconds * SAMPLE_RATE).toInt()) { i ->
            (sin(2 * PI * hz * i / SAMPLE_RATE) * 0.38 +
                sin(2 * PI * hz * 2 * i / SAMPLE_RATE) * 0.14).toFloat()
        }

    private fun buildSong(): Pair<Project, MutableMap<String, FloatArray>> {
        val project = Project(name = "Combo330", bpm = 142.0)
        project.patterns.clear()
        val loops = Loops.library()
        for (i in 0 until 4) project.patterns.add(loops[i].copy("C$i"))
        val chorus = Pattern("Chorus", 32)
        for (s in 0 until 32 step 4)
            chorus.channel(InstrumentId.KICK).notes.add(
                NoteEvent(s.toDouble(), 1.0, 36, 1f))
        for (s in 0 until 32 step 2)
            chorus.channel(InstrumentId.BASS).notes.add(
                NoteEvent(s.toDouble(), 1.5, if (s % 16 == 14) 41 else 38, 0.9f))
        for (midi in listOf(50, 53, 57, 62))
            chorus.channel(InstrumentId.PAD).notes.add(
                NoteEvent(0.0, 32.0, midi, 0.6f))
        project.patterns.add(chorus)
        ChannelRows.normalizeRows(project)
        for (bar in 0 until 8 step 2) project.blocks.add(Block(bar / 2 % 5, bar))
        VocalGridRows.ensureDefaultRows(project)
        repeat(2) { VocalGridRows.addVocalRow(project) }
        val audio = mutableMapOf(
            "take.wav" to mono(16.0, 220.0), "harm.wav" to mono(16.0, 330.0),
            "scream.wav" to mono(8.0, 174.0), "loop.wav" to mono(4.0, 110.0))
        fun addVoice(row: Int, start: Double, dur: Double, file: String,
            trimEnd: Double) {
            val track = project.vocalTracks[row]
            val clip = VocalClip(file, 0, track.preset, 0.85f,
                track.params.copy(), trackId = track.id,
                durationSteps = dur, trimStartSec = 0.0, trimEndSec = trimEnd)
            VocalGridRows.setBlockStartStep(project, clip, start)
            project.vocalClips.add(clip)
        }
        addVoice(0, 0.0, 32.0, "take.wav", 4.0)
        addVoice(1, 32.0, 32.0, "harm.wav", 4.0)
        addVoice(2, 64.0, 32.0, "scream.wav", 4.0)
        addVoice(0, 96.0, 32.0, "take.wav", 4.0)
        project.audioClips.add(AudioClip("loop.wav", "Loop", startBar = 4,
            trimEndSec = 2.0, loopCount = 4, volume = 0.5f, durationSec = 4.0,
            fadeInSec = 0.2, fadeOutSec = 0.2))
        project.swing = 0.1f; project.humanize = 0.06f
        project.masterPreset = "Club Loud"; project.masterVolume = 0.85f
        return project to audio
    }

    private fun assertHealthy(project: Project,
        audio: Map<String, FloatArray>, what: String, fullRender: Boolean) {
        val json = ProjectIO.save(project)
        assertEquals("$what save/load exact", json,
            ProjectIO.save(ProjectIO.load(json)))
        val rendered = if (fullRender) Engine.renderProject(project, audio)
            else Renderer.renderRange(project, 0.0, SAMPLE_RATE * 2, audio)
        assertTrue("$what render finite",
            rendered.all { it.isFinite() && abs(it) <= 1.001f })
        assertTrue("$what render non-silent rms=${rmsOf(rendered)}",
            rmsOf(rendered) > 0.002)
        if (fullRender) {
            assertTrue("$what music stem finite",
                Engine.renderMusicStem(project, audio).all { it.isFinite() })
            assertTrue("$what vocal stem finite",
                Engine.renderVocalStem(project, audio).all { it.isFinite() })
        }
        assertTrue("$what midi parses",
            MidiImport.parse(MidiExport.exportSong(project)).tracks.isNotEmpty())
        assertTrue("$what clips bounded", project.vocalClips.size <= 200)
    }

    // ---- The operations, each safe in any order ----

    private fun opChopPasteAllModes(p: Project, a: Map<String, FloatArray>) {
        val clip = p.vocalClips.firstOrNull() ?: return
        val part = VocalClipEdit.copyPart(p, clip, 0.0, 16.0, 16.0)
        if (!part.ok) return
        for ((i, mode) in VocalClipEdit.PasteMode.values().withIndex()) {
            val row = p.vocalTracks[(i + 1) % p.vocalTracks.size].id
            VocalClipEdit.pastePart(p, part.clip!!, row,
                128.0 + i * 16.0, mode, fadeInSec = 0.2, fadeOutSec = 0.2)
        }
    }

    private fun opDeleteTrimFades(p: Project, a: Map<String, FloatArray>) {
        val clip = p.vocalClips.lastOrNull() ?: return
        VocalClipEdit.deletePart(p, clip, 0.0, 8.0,
            closeGap = true, audioSeconds = 16.0)
        val next = p.vocalClips.firstOrNull() ?: return
        VocalClipEdit.trimClipSteps(p, next, 1.0, 1.0, 16.0)
        VocalClipEdit.setFades(p, next, 0.3, 0.3)
        VocalClipEdit.setClipVolume(p, next, 0.9f)
        val split = p.vocalClips.firstOrNull() ?: return
        VocalClipEdit.splitAtStep(p, split,
            VocalClipEdit.startStep(p, split) + 16.0, 16.0)
    }

    private fun opMatchAllRows(p: Project, a: Map<String, FloatArray>) {
        for (row in p.vocalTracks) {
            VocalMusicMatch.apply(p, row, row.preset, row.params)
            while (row.effectStack.size > 4)
                VocalStack.removeLayer(row.effectStack, 0)
        }
    }

    private fun opPitcherLayersBake(p: Project, a: Map<String, FloatArray>) {
        val row = p.vocalTracks.firstOrNull() ?: return
        VocalStack.addLayer(row.effectStack, "Pitcher",
            VocalPreset.VOICE_PITCHER_SOFT_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_SOFT_FEMININE))
        VocalStack.addLayer(row.effectStack, "Harsh",
            VocalPreset.VOICE_PITCHER_HARSH,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_HARSH))
        if (row.effectStack.size >= 2) {
            VocalStack.moveLayer(row.effectStack,
                row.effectStack.size - 1, row.effectStack.size - 2)
            VocalStack.setBypass(row.effectStack,
                row.effectStack.size - 1, true)
            VocalStack.setBypass(row.effectStack,
                row.effectStack.size - 1, false)
        }
        val baked = VocalStack.bake(a["take.wav"]!!.copyOf(SAMPLE_RATE * 4), row.effectStack, p.bpm)
        assertTrue("bake finite", baked.all { it.isFinite() })
        assertTrue("bake non-silent", rmsOf(baked) > 0.001)
        while (row.effectStack.size > 4)
            VocalStack.removeLayer(row.effectStack, 0)
    }

    private fun opOwnEffectsPart(p: Project, a: Map<String, FloatArray>) {
        val clip = p.vocalClips.firstOrNull() ?: return
        VocalClipEdit.editPartOwnEffects(p, clip, 0.0, 16.0,
            VocalPreset.VOICE_PITCHER_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE),
            audioSeconds = 16.0)
    }

    private fun opGridRowsGrooveLoop(p: Project, a: Map<String, FloatArray>) {
        val pattern = p.patterns.firstOrNull() ?: return
        GridClipboard.duplicate(p, pattern, GridSelection(0, 3, 0, 15))
        if (pattern.channels.size < 24) {
            val idx = ChannelRows.addRow(p, InstrumentId.LEAD)
            for (pat in p.patterns)
                if (idx < pat.channels.size)
                    pat.channels[idx].notes.add(NoteEvent(0.0, 2.0, 69, 0.7f))
        }
        StudioTools.applyGroove(pattern, 0.12f, 0.1f, seed = 7)
        p.loopRegionOn = true
        p.loopRegionStartStep = 8
        p.loopRegionEndStep = 40
        val window = Renderer.renderRange(p, 0.0, SAMPLE_RATE * 2, a)
        assertTrue("section-loop window finite", window.all { it.isFinite() })
        p.loopRegionOn = false
    }

    private fun opUndoRestore(p: Project, a: Map<String, FloatArray>) {
        val snapshot = ProjectIO.save(p)
        p.bpm = 90.0
        p.masterVolume = 0.3f
        p.vocalClips.clear()
        assertTrue("undo restore works", GridClipboard.restore(p, snapshot))
        assertEquals("undo restores exact song", snapshot, ProjectIO.save(p))
    }

    private fun opExportRoundTrips(p: Project, a: Map<String, FloatArray>) {
        val before = ProjectIO.save(p)
        val rendered = Renderer.renderRange(p, 0.0, SAMPLE_RATE * 4, a)
        val back = WavIO.readFull(WavIO.write(rendered))
        assertEquals(rendered.size, back.samples.size)
        assertTrue(back.samples.all { it.isFinite() })
        val decoded = AudioTools.decodeWavToStereo48k(WavIO.write(rendered))
        assertTrue(decoded.isNotEmpty() && decoded.all { it.isFinite() })
        try {
            assertTrue(MidiImport.parse(MidiExport.exportSong(p))
                .tracks.isNotEmpty())
        } catch (e: Exception) {
            // An empty song exports a MIDI with no notes; loading
            // it back is refused in plain words, never a crash.
            assertTrue(e.message?.contains("no notes") == true)
        }
        // Whole-mix capture of the export, only while playing.
        val capture = MixCapture(SAMPLE_RATE)
        capture.start()
        assertFalse(capture.accepts(projectPlaying = false))
        var at = 0
        repeat(20) {
            val block = FloatArray(4096 * 2) { j ->
                rendered[(at + j) % rendered.size]
            }
            at += block.size
            if (capture.accepts(projectPlaying = true)) {
                capture.addBlock(ShortArray(block.size) { j ->
                    (block[j].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                })
            }
        }
        assertEquals(20 * 4096 * 2, capture.stopToStereoFloat().size)
        assertEquals("export/capture never changes the song",
            before, ProjectIO.save(p))
    }

    private fun allOps(): List<Pair<String,
        (Project, Map<String, FloatArray>) -> Unit>> = listOf(
        "chopPaste" to ::opChopPasteAllModes,
        "deleteTrim" to ::opDeleteTrimFades,
        "match" to ::opMatchAllRows,
        "pitcherBake" to ::opPitcherLayersBake,
        "ownEffects" to ::opOwnEffectsPart,
        "gridRowsGroove" to ::opGridRowsGrooveLoop,
        "undo" to ::opUndoRestore,
        "export" to ::opExportRoundTrips
    )

    @Test
    fun everyOperationInManyOrdersStaysHealthy() {
        val ops = allOps()
        val orderings = mutableListOf<List<Int>>()
        orderings.add(ops.indices.toList())
        orderings.add(ops.indices.toList().reversed())
        orderings.add(ops.indices.map { (it + 2) % ops.size })
        orderings.add(ops.indices.filter { it % 2 == 0 } +
            ops.indices.filter { it % 2 == 1 })
        orderings.add(ops.indices.filter { it % 2 == 1 } +
            ops.indices.filter { it % 2 == 0 })
        val random = Random(330330)
        repeat(2) { orderings.add(ops.indices.shuffled(random)) }
        for ((n, order) in orderings.withIndex()) {
            val (project, audio) = buildSong()
            val names = order.map { ops[it].first }
            for (i in order) ops[i].second(project, audio)
            assertHealthy(project, audio,
                "ordering $n $names", fullRender = n < 2)
        }
    }

    @Test
    fun pairwiseOrderSwapsStayHealthy() {
        // The pairs where order could plausibly matter.
        val pairs = listOf(
            "match" to "chopPaste", "pitcherBake" to "match",
            "ownEffects" to "deleteTrim", "chopPaste" to "deleteTrim",
            "match" to "pitcherBake", "undo" to "chopPaste",
            "export" to "match", "gridRowsGroove" to "chopPaste")
        val byName = allOps().toMap()
        for ((first, second) in pairs) {
            for (order in listOf(listOf(first, second), listOf(second, first))) {
                val (project, audio) = buildSong()
                for (name in order) byName[name]!!(project, audio)
                assertHealthy(project, audio,
                    "pair $order", fullRender = false)
            }
        }
    }

    @Test
    fun saveLoadBetweenEveryOperationVsOnlyAtEnd() {
        val ops = allOps()
        // Interleaved: save + load after every single operation,
        // continuing on the loaded copy (like closing/reopening).
        var (project, audio) = buildSong()
        for ((name, op) in ops) {
            op(project, audio)
            val json = ProjectIO.save(project)
            project = ProjectIO.load(json)
            assertEquals("interleaved $name exact", json,
                ProjectIO.save(project))
        }
        assertHealthy(project, audio, "interleaved save/load",
            fullRender = true)
        // Same ops, save/load only at the end.
        val (project2, audio2) = buildSong()
        for ((_, op) in ops) op(project2, audio2)
        assertHealthy(project2, audio2, "save/load at end",
            fullRender = true)
    }

    @Test
    fun emptyAndCorruptSongsSurviveEveryOperation() {
        val audio = mutableMapOf("take.wav" to mono(4.0))
        val empty = Project(name = "Empty", bpm = 120.0)
        VocalGridRows.ensureDefaultRows(empty)
        for ((name, op) in allOps()) {
            try {
                op(empty, audio)
            } catch (e: Exception) {
                fail("op $name on empty song threw: ${e.message}")
            }
        }
        val json = ProjectIO.save(empty)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        assertTrue(Engine.renderProject(empty, audio)
            .all { it.isFinite() })
        // Corrupt numbers + every operation.
        val (project, audio2) = buildSong()
        val corrupt = ProjectIO.save(project)
            .replace(Regex("\"bpm\":[^,}]+"), "\"bpm\":1e999")
            .replace(Regex("\"masterVolume\":[^,}]+"),
                "\"masterVolume\":-1e999")
        val loaded = ProjectIO.load(corrupt)
        assertTrue(loaded.bpm.isFinite())
        for ((name, op) in allOps()) {
            try {
                op(loaded, audio2)
            } catch (e: Exception) {
                fail("op $name on corrupt-loaded song threw: ${e.message}")
            }
        }
        assertHealthy(loaded, audio2, "corrupt then all ops",
            fullRender = false)
    }

    @Test
    fun mixedStorm400OpsCombinations() {
        val (project, audio) = buildSong()
        val ops = allOps().filter { it.first != "export" }
        val random = Random(20261220)
        var landed = 0
        repeat(400) { i ->
            when (random.nextInt(12)) {
                0, 1, 2, 3 -> {
                    ops[random.nextInt(ops.size)].second(project, audio)
                    landed++
                }
                4 -> {
                    val pattern = project.patterns[
                        random.nextInt(project.patterns.size)]
                    val channel = pattern.channels[
                        random.nextInt(pattern.channels.size)]
                    if (random.nextBoolean()) channel.notes.add(NoteEvent(
                        random.nextInt(32).toDouble(), 1.0,
                        30 + random.nextInt(60), random.nextFloat()))
                    else if (channel.notes.isNotEmpty())
                        channel.notes.removeAt(
                            random.nextInt(channel.notes.size))
                    landed++
                }
                5 -> {
                    project.bpm = 60.0 + random.nextInt(140)
                    project.swing = random.nextFloat() * 0.4f
                    project.masterVolume = random.nextFloat() * 1.2f
                    landed++
                }
                6 -> {
                    val row = project.vocalTracks[
                        random.nextInt(project.vocalTracks.size)]
                    row.volume = random.nextFloat() * 1.2f
                    row.pan = random.nextFloat() * 2 - 1
                    row.mute = random.nextInt(16) == 0
                    landed++
                }
                7 -> {
                    val json = ProjectIO.save(project)
                    assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
                    landed++
                }
                8 -> {
                    val window = Renderer.renderRange(project, 0.0,
                        SAMPLE_RATE, audio)
                    assertTrue(window.all { it.isFinite() })
                    landed++
                }
                9 -> {
                    val sel = TouchSelect.manualBySquares(
                        "${random.nextInt(1, 64)}", "${random.nextInt(1, 64)}",
                        "", "", 24, 128)
                    assertTrue(sel.selection != null || sel.problem != null)
                    landed++
                }
                10 -> {
                    if (project.vocalClips.isNotEmpty()) {
                        val clip = project.vocalClips[
                            random.nextInt(project.vocalClips.size)]
                        VocalClipEdit.setFades(project, clip,
                            random.nextDouble(0.0, 2.0),
                            random.nextDouble(0.0, 2.0))
                        VocalClipEdit.setClipVolume(project, clip,
                            random.nextFloat() * 1.5f)
                    }
                    landed++
                }
                else -> {
                    val pattern = project.patterns[
                        random.nextInt(project.patterns.size)]
                    StudioTools.applyGroove(pattern, 0.1f, 0.1f, seed = i)
                    landed++
                }
            }
            while (project.vocalClips.size > 80)
                project.vocalClips.removeAt(
                    random.nextInt(project.vocalClips.size))
            for (row in project.vocalTracks)
                while (row.effectStack.size > 5)
                    VocalStack.removeLayer(row.effectStack, 0)
            for (p in project.patterns) for (ch in p.channels)
                while (ch.notes.size > 160) ch.notes.removeAt(0)
            if (i % 100 == 99) {
                val json = ProjectIO.save(project)
                assertEquals("storm save/load at $i", json,
                    ProjectIO.save(ProjectIO.load(json)))
                assertTrue(Renderer.renderRange(project, 0.0,
                    SAMPLE_RATE * 2, audio).all { it.isFinite() })
            }
        }
        assertTrue("storm landed $landed", landed >= 350)
        // Unmute everything for the final audible check.
        for (row in project.vocalTracks) row.mute = false
        assertHealthy(project, audio, "400-op mixed storm",
            fullRender = true)
    }
}
