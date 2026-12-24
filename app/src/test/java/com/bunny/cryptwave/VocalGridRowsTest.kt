package com.bunny.cryptwave

import com.bunny.cryptwave.engine.Block
import com.bunny.cryptwave.engine.Channel
import com.bunny.cryptwave.engine.Engine
import com.bunny.cryptwave.engine.GridClipboardEngine
import com.bunny.cryptwave.engine.GridSelection
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.PlayMode
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.RenderSession
import com.bunny.cryptwave.engine.SAMPLE_RATE
import com.bunny.cryptwave.engine.VocalChain
import com.bunny.cryptwave.engine.VocalClip
import com.bunny.cryptwave.engine.VocalGridRows
import com.bunny.cryptwave.engine.VocalPreset
import com.bunny.cryptwave.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

/**
 * Vocal grid rows + highlight/copy/paste (Dec 17): 3 vocal lines on
 * the grid, per-row adjustment boxes, blocks that move/copy/split/
 * trim, and rectangle copy across music + vocal rows. Old songs
 * migrate with every take's settings exact and the pattern intact.
 */
class VocalGridRowsTest {

    private fun tone(seconds: Double = 1.0, hz: Double = 220.0): FloatArray =
        FloatArray((SAMPLE_RATE * seconds).toInt()) { i ->
            (sin(2 * PI * hz * i / SAMPLE_RATE) * 0.6).toFloat()
        }

    /** Silence, then tone — for timing/trim windows. */
    private fun lateTone(silenceSec: Double, toneSec: Double): FloatArray {
        val silence = (SAMPLE_RATE * silenceSec).toInt()
        val total = silence + (SAMPLE_RATE * toneSec).toInt()
        return FloatArray(total) { i ->
            if (i < silence) 0f
            else (sin(2 * PI * 220.0 * i / SAMPLE_RATE) * 0.6).toFloat()
        }
    }

    private fun project(bars: Int = 4): Project {
        val project = Project("T", 120.0)
        project.patterns.clear()
        project.patterns.add(
            Pattern("Grid", 32, Channel.defaultChannels())
        )
        for (bar in 0 until bars) project.blocks.add(Block(0, bar))
        return project
    }

    private fun clipOn(
        project: Project, rowIndex: Int, file: String = "vox.wav",
        startStep: Double = 0.0, durationSteps: Double = 16.0,
        name: String = "Take"
    ): VocalClip {
        VocalGridRows.ensure(project)
        val clip = VocalClip(
            file, 0, VocalPreset.CLEAN, name = name,
            durationSteps = durationSteps
        )
        project.vocalClips.add(clip)
        VocalGridRows.moveBlock(project, clip, rowIndex, startStep)
        return clip
    }

    private fun rmsWindow(audio: FloatArray, fromSec: Double, toSec: Double): Double {
        val from = (fromSec * SAMPLE_RATE * 2).toInt().coerceIn(0, audio.size)
        val to = (toSec * SAMPLE_RATE * 2).toInt().coerceIn(from, audio.size)
        return rmsOf(audio.copyOfRange(from, to))
    }

    @Test
    fun freshSongHasThreeVocalRows() {
        val project = Project("New", 140.0)
        assertEquals(3, project.vocalRows.size)
        assertEquals(
            listOf("Vocals 1", "Vocals 2", "Vocals 3"),
            project.vocalRows.map { it.name }
        )
    }

    @Test
    fun oldSongMigratesExactNothingLostPatternUnchanged() {
        // A pre-vocal-rows save: takes carry their own settings,
        // no vocalRows, no placement fields.
        val json = """
        {"format": "cryptwave-project", "version": 3, "name": "Old",
         "bpm": 120.0, "masterVolume": 0.9,
         "patterns": [{"name": "P", "lengthSteps": 32, "channels": [
           {"instrument": "KICK", "volume": 1.0, "notes": [
             {"start": 0.0, "length": 1.0, "midi": 36, "velocity": 1.0},
             {"start": 8.0, "length": 1.0, "midi": 36, "velocity": 0.9}]}]}],
         "blocks": [{"pattern": 0, "bar": 0}, {"pattern": 0, "bar": 2}],
         "vocalClips": [
           {"file": "lead.wav", "bar": 1, "preset": "ROBOT", "volume": 0.63,
            "name": "Lead", "pan": -0.4, "mute": false, "solo": false,
            "offsetMs": 25.0, "speed": 1.0,
            "params": {"cluster": 0.31, "grit": 0.72, "space": 0.11}},
           {"file": "harm.wav", "bar": 1, "preset": "CHOIR", "volume": 1.0,
            "name": "Harmony", "pan": 0.5, "mute": true, "solo": false,
            "offsetMs": 0.0, "speed": 0.5,
            "params": {"cluster": 0.9, "grit": 0.05, "space": 0.8}}]}
        """.trimIndent()
        val loaded = ProjectIO.load(json)
        assertEquals(2, loaded.vocalClips.size)
        assertTrue("at least 3 rows", loaded.vocalRows.size >= 3)
        val lead = loaded.vocalClips[0]
        val leadRow = VocalGridRows.rowFor(loaded, lead)
        assertNotNull(leadRow)
        assertEquals("Lead", leadRow!!.name)
        assertEquals(VocalPreset.ROBOT, leadRow.preset)
        assertEquals(0.63f, leadRow.volume, 0.0001f)
        assertEquals(-0.4f, leadRow.pan, 0.0001f)
        assertEquals(25.0, leadRow.offsetMs, 0.0001)
        assertEquals(0.31f, leadRow.params.cluster, 0.0001f)
        assertEquals(0.72f, leadRow.params.grit, 0.0001f)
        assertEquals(16.0, lead.startStep(loaded), 0.0001)
        val harmRow = VocalGridRows.rowFor(loaded, loaded.vocalClips[1])!!
        assertTrue(harmRow.mute)
        assertEquals(0.5, harmRow.speed, 0.0001)
        assertTrue("each take its own row", leadRow.id != harmRow.id)
        // Pattern exactly as saved.
        val notes = loaded.patterns[0].channels[0].notes
        assertEquals(2, notes.size)
        assertEquals(8.0, notes[1].startStep, 0.0001)
        // And it still sounds.
        loaded.musicMuted = true
        val audio = mapOf("lead.wav" to tone(), "harm.wav" to tone(hz = 330.0))
        assertTrue(rmsOf(Engine.renderProject(loaded, audio)) > 0.01)
    }

    @Test
    fun rowsAddDuplicateRemoveRenameNeverBelowOne() {
        val project = project()
        clipOn(project, 0, name = "Lead")
        val added = VocalGridRows.add(project)
        assertEquals(3, added)
        assertEquals(4, project.vocalRows.size)
        assertTrue(VocalGridRows.rename(project, added, "Backing"))
        assertEquals("Backing", project.vocalRows[added].name)
        assertFalse(VocalGridRows.rename(project, added, "  "))

        val dup = VocalGridRows.duplicate(project, 0)
        assertEquals(5, project.vocalRows.size)
        assertEquals(1, VocalGridRows.clipsOnRow(project, project.vocalRows[dup]).size)
        assertEquals(2, project.vocalClips.size)

        // Remove takes its blocks with it.
        assertTrue(VocalGridRows.remove(project, dup))
        assertEquals(1, project.vocalClips.size)
        while (project.vocalRows.size > 1) {
            assertTrue(VocalGridRows.remove(project, project.vocalRows.size - 1))
        }
        assertFalse("last row stays", VocalGridRows.remove(project, 0))
        assertEquals(1, project.vocalRows.size)
        // Saved with 1 row, loads with 1 row (not refilled).
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(1, loaded.vocalRows.size)
        assertEquals(1, loaded.vocalClips.size)
    }

    @Test
    fun blockMoveCopyRemoveSplitTrim() {
        val project = project()
        val clip = clipOn(project, 0, startStep = 0.0, durationSteps = 32.0)
        assertTrue(VocalGridRows.moveBlock(project, clip, 1, 20.0))
        assertEquals(1, clip.startBar)
        assertEquals(4.0, clip.startStepOffset, 0.0001)
        assertEquals(project.vocalRows[1].id, clip.trackId)

        val copy = VocalGridRows.copyBlock(project, clip, 2, 48.0)
        assertNotNull(copy)
        assertEquals(2, project.vocalClips.size)
        assertEquals(48.0, copy!!.startStep(project), 0.0001)

        // Split the copy halfway: 120 BPM step = 0.125 s, 16 steps = 2 s.
        val second = VocalGridRows.splitBlock(project, copy, 64.0)
        assertNotNull(second)
        assertEquals(16.0, copy.durationSteps, 0.0001)
        assertEquals(16.0, second!!.durationSteps, 0.0001)
        assertEquals(64.0, second.startStep(project), 0.0001)
        assertEquals(2.0, second.trimStartSec, 0.001)
        assertEquals(2.0, copy.trimEndSec, 0.001)
        assertNull(VocalGridRows.splitBlock(project, copy, 48.0))

        assertTrue(VocalGridRows.trimBlock(second, 2.5, 3.5, 8.0))
        assertFalse(VocalGridRows.trimBlock(second, 3.5, 2.5))
        assertEquals(2.5, second.trimStartSec, 0.0001)

        assertTrue(VocalGridRows.removeBlock(project, second))
        assertEquals(2, project.vocalClips.size)
    }

    @Test
    fun perRowFxIndependentAndSaved() {
        val project = project()
        project.musicMuted = true
        val a = clipOn(project, 0, "a.wav", name = "A")
        val b = clipOn(project, 1, "b.wav", name = "B")
        val rowA = project.vocalRows[0]
        val rowB = project.vocalRows[1]
        rowA.volume = 0.3f; rowA.pan = -1f
        rowA.preset = VocalPreset.ROBOT
        rowA.params = VocalChain.paramsFor(VocalPreset.ROBOT).apply {
            cluster = 0.2f; pitchShift = -5.0; space = 0.1f
        }
        rowB.volume = 1.0f; rowB.pan = 1f
        rowB.preset = VocalPreset.CHOIR
        rowB.params = VocalChain.paramsFor(VocalPreset.CHOIR).apply {
            cluster = 0.95f; pitchShift = 7.0; space = 0.9f
        }
        VocalGridRows.applyRowToClips(project, rowA)
        VocalGridRows.applyRowToClips(project, rowB)
        assertEquals(0.3f, a.volume, 0.0001f)
        assertEquals(1.0f, b.volume, 0.0001f)

        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(0.3f, loaded.vocalRows[0].volume, 0.0001f)
        assertEquals(-5.0, loaded.vocalRows[0].params.pitchShift, 0.0001)
        assertEquals(7.0, loaded.vocalRows[1].params.pitchShift, 0.0001)
        assertEquals(VocalPreset.CHOIR, loaded.vocalRows[1].preset)
        assertEquals(
            loaded.vocalRows[0].id,
            loaded.vocalClips.first { it.fileName == "a.wav" }.trackId
        )

        // Row stems pan opposite ways.
        val audio = mapOf("a.wav" to tone(), "b.wav" to tone(hz = 330.0))
        fun lr(stem: FloatArray): Pair<Double, Double> {
            var l = 0.0; var r = 0.0
            for (i in stem.indices step 2) {
                l += stem[i].toDouble() * stem[i]
                r += stem[i + 1].toDouble() * stem[i + 1]
            }
            return l to r
        }
        val (al, ar) = lr(Engine.renderVocalRowStem(project, 0, audio))
        val (bl, br) = lr(Engine.renderVocalRowStem(project, 1, audio))
        assertTrue("row A left", al > ar * 4)
        assertTrue("row B right", br > bl * 4)
    }

    @Test
    fun startOffsetTrimAndDurationHonouredInRender() {
        val project = project()
        project.musicMuted = true
        // Tone only after 1 s of silence; trim the silence away and
        // place the block 8 steps in (1 s at 120 BPM).
        val clip = clipOn(project, 0, startStep = 8.0, durationSteps = 8.0)
        clip.trimStartSec = 1.0
        val audio = mapOf("vox.wav" to lateTone(1.0, 2.0))
        val out = Engine.renderProject(project, audio)
        assertTrue("quiet before block", rmsWindow(out, 0.1, 0.9) < 0.01)
        assertTrue("tone at block", rmsWindow(out, 1.1, 1.9) > 0.05)
        // Duration 8 steps = 1 s: after 2 s only the effect tail.
        assertTrue(
            "duration caps block",
            rmsWindow(out, 2.6, 3.4) < rmsWindow(out, 1.1, 1.9) * 0.4
        )
    }

    @Test
    fun oldUnknownDurationPlaysWholeTake() {
        val project = project(bars = 2)
        project.musicMuted = true
        clipOn(project, 0, durationSteps = 0.0)
        val out = Engine.renderProject(project, mapOf("vox.wav" to tone(3.0)))
        assertTrue("still singing at 2.5 s", rmsWindow(out, 2.4, 2.9) > 0.03)
    }

    @Test
    fun selectionOneRowChorusCopyAndRepeat() {
        val project = project()
        val kick = project.patterns[0].channels[0]
        for (step in listOf(0, 4, 8, 12)) {
            kick.notes.add(NoteEvent(step.toDouble(), 1.0, 36))
        }
        val clipboard = GridClipboardEngine.capture(
            project, 0, GridSelection.of(0, 0, 0, 15)
        )
        assertEquals(4, clipboard.noteCount)
        val error = GridClipboardEngine.paste(project, 0, clipboard, 0, 32, repeat = 2)
        assertNull(error)
        val starts = kick.notes.map { it.startStep }.sorted()
        assertEquals(
            listOf(0.0, 4.0, 8.0, 12.0, 32.0, 36.0, 40.0, 44.0, 48.0, 52.0, 56.0, 60.0),
            starts
        )
    }

    @Test
    fun selectionManyRowsMixedMusicAndVocal() {
        val project = project()
        val music = project.patterns[0].channels.size
        project.patterns[0].channels[0].notes.add(NoteEvent(0.0, 1.0, 36))
        project.patterns[0].channels[5].notes.add(NoteEvent(2.0, 2.0, 38))
        clipOn(project, 0, startStep = 0.0, durationSteps = 16.0, name = "Chorus vox")
        // Highlight rows 0..music (kick through first vocal row), steps 0-15.
        val selection = GridSelection.of(0, 0, music, 15)
        val clipboard = GridClipboardEngine.capture(project, 0, selection)
        assertEquals(2, clipboard.noteCount)
        assertEquals(1, clipboard.blockCount)
        assertNull(GridClipboardEngine.paste(project, 0, clipboard, 0, 32))
        assertEquals(
            listOf(0.0, 32.0),
            project.patterns[0].channels[0].notes.map { it.startStep }.sorted()
        )
        assertEquals(2, project.vocalClips.size)
        assertEquals(32.0, project.vocalClips[1].startStep(project), 0.0001)
        assertEquals(project.vocalRows[0].id, project.vocalClips[1].trackId)
    }

    @Test
    fun vocalSelectionCopyToAnotherVocalRowSoundsLikeThatRow() {
        val project = project()
        val music = project.patterns[0].channels.size
        clipOn(project, 0, startStep = 0.0, name = "Lead")
        project.vocalRows[1].volume = 0.25f
        val clipboard = GridClipboardEngine.capture(
            project, 0, GridSelection.of(music, 0, music, 15)
        )
        assertEquals(1, clipboard.blockCount)
        assertNull(
            GridClipboardEngine.paste(project, 0, clipboard, music + 1, 16)
        )
        val pasted = project.vocalClips[1]
        assertEquals(project.vocalRows[1].id, pasted.trackId)
        assertEquals(16.0, pasted.startStep(project), 0.0001)
        assertEquals(0.25f, pasted.volume, 0.0001f)
    }

    @Test
    fun mismatchPastePlainErrorNothingPartial() {
        val project = project()
        val music = project.patterns[0].channels.size
        project.patterns[0].channels[0].notes.add(NoteEvent(0.0, 1.0, 36))
        clipOn(project, 0, startStep = 0.0)
        val notesOnly = GridClipboardEngine.capture(
            project, 0, GridSelection.of(0, 0, 0, 15)
        )
        val err1 = GridClipboardEngine.paste(project, 0, notesOnly, music, 16)
        assertNotNull(err1)
        assertTrue(err1!!.contains("music"))
        assertEquals(1, project.vocalClips.size)
        assertEquals(1, project.patterns[0].channels[0].notes.size)

        val vocalOnly = GridClipboardEngine.capture(
            project, 0, GridSelection.of(music, 0, music, 15)
        )
        val err2 = GridClipboardEngine.paste(project, 0, vocalOnly, 0, 16)
        assertNotNull(err2)
        assertTrue(err2!!.contains("vocal"))
        assertEquals(1, project.vocalClips.size)

        // Mixed clipboard pasted one row too low: also nothing.
        val mixed = GridClipboardEngine.capture(
            project, 0, GridSelection.of(music - 1, 0, music, 15)
        )
        val err3 = GridClipboardEngine.paste(project, 0, mixed, music, 16)
        assertNotNull(err3)
        assertEquals(1, project.vocalClips.size)
    }

    @Test
    fun cutDeleteDuplicateAndUndoSnapshot() {
        val project = project()
        val music = project.patterns[0].channels.size
        project.patterns[0].channels[0].notes.add(NoteEvent(0.0, 1.0, 36))
        project.patterns[0].channels[0].notes.add(NoteEvent(4.0, 1.0, 36))
        clipOn(project, 0, startStep = 0.0)
        val before = GridClipboardEngine.snapshot(project)

        val selection = GridSelection.of(0, 0, music, 15)
        assertNull(GridClipboardEngine.duplicate(project, 0, selection))
        assertEquals(4, project.patterns[0].channels[0].notes.size)
        assertEquals(2, project.vocalClips.size)

        val cut = GridClipboardEngine.cut(project, 0, selection)
        assertEquals(2, cut.noteCount)
        assertEquals(1, cut.blockCount)
        assertEquals(2, project.patterns[0].channels[0].notes.size)
        assertEquals(1, project.vocalClips.size)

        val (notes, blocks) = GridClipboardEngine.delete(
            project, 0, GridSelection.of(0, 16, music, 31)
        )
        assertEquals(2, notes)
        assertEquals(1, blocks)
        assertTrue(project.vocalClips.isEmpty())

        val restored = GridClipboardEngine.restore(before)
        assertEquals(2, restored.patterns[0].channels[0].notes.size)
        assertEquals(1, restored.vocalClips.size)
        assertEquals(3, restored.vocalRows.size)
    }

    @Test
    fun pasteWhilePlayingLandsAndSounds() {
        val project = project(bars = 4)
        project.musicMuted = true
        val session = RenderSession(project, mapOf("vox.wav" to tone(0.5)))
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.seekStep(0.0)
        // Play 1 second (8 steps), then paste a vocal block at step 16.
        session.renderBlock(SAMPLE_RATE)
        val source = project()
        clipOn(source, 0, startStep = 0.0, durationSteps = 4.0)
        val music = project.patterns[0].channels.size
        val clipboard = GridClipboardEngine.capture(
            source, 0, GridSelection.of(music, 0, music, 15)
        )
        assertNull(GridClipboardEngine.paste(project, 0, clipboard, music, 16))
        val rest = session.renderBlock(SAMPLE_RATE * 2)
        // Block starts at step 16 = 2 s; we are at 1 s, so it lands
        // 1 s into this render.
        assertTrue("quiet before pasted block", rmsWindow(rest, 0.1, 0.8) < 0.01)
        assertTrue("pasted block sounds", rmsWindow(rest, 1.1, 1.5) > 0.03)
    }

    @Test
    fun synthRowAndVocalRowsCombo() {
        val project = project()
        // A synth row (paid synth sound) plus vocal rows together.
        val synth = Channel.defaultFor(InstrumentId.HK_GATED_SYNTH)
        synth.notes.add(NoteEvent(0.0, 4.0, 57))
        project.patterns[0].channels.add(synth)
        val music = project.patterns[0].channels.size
        clipOn(project, 0, startStep = 0.0, name = "Vox")
        val selection = GridSelection.of(music - 1, 0, music, 15)
        val clipboard = GridClipboardEngine.capture(project, 0, selection)
        assertEquals(1, clipboard.noteCount)
        assertEquals(1, clipboard.blockCount)
        assertNull(
            GridClipboardEngine.paste(project, 0, clipboard, music - 1, 16)
        )
        val out = Engine.renderProject(project, mapOf("vox.wav" to tone()))
        assertTrue("synth+vocal together", rmsWindow(out, 0.1, 0.9) > 0.02)
        assertTrue("copied chorus too", rmsWindow(out, 2.1, 2.9) > 0.02)
    }

    @Test
    fun recordingOntoSelectedRowLeavesPatternUnchanged() {
        val project = project()
        project.patterns[0].channels[0].notes.add(NoteEvent(0.0, 1.0, 36))
        project.patterns[0].channels[5].notes.add(NoteEvent(4.0, 2.0, 38))
        val patternBefore = project.patterns[0].channels.map { channel ->
            channel.instrument to channel.notes.map {
                Triple(it.startStep, it.lengthSteps, it.midi)
            }
        }
        // What the UI does when a take finishes: block on the
        // selected vocal row at the playhead step, real duration.
        val clip = VocalClip("take.wav", 0, VocalPreset.CLEAN, name = "Take 1")
        clip.durationSteps = VocalGridRows.durationStepsFor(project, 2.0)
        project.vocalClips.add(clip)
        VocalGridRows.moveBlock(project, clip, 2, 20.0)
        assertEquals(16.0, clip.durationSteps, 0.001)
        assertEquals(project.vocalRows[2].id, clip.trackId)
        val patternAfter = project.patterns[0].channels.map { channel ->
            channel.instrument to channel.notes.map {
                Triple(it.startStep, it.lengthSteps, it.midi)
            }
        }
        assertEquals(patternBefore, patternAfter)
    }

    @Test
    fun stemsPerRowOnlyThatRowEvenMuted() {
        val project = project()
        project.musicMuted = true
        clipOn(project, 0, "a.wav", startStep = 0.0, name = "Early")
        clipOn(project, 1, "b.wav", startStep = 32.0, name = "Late")
        project.vocalRows[1].mute = true
        VocalGridRows.applyRowToClips(project, project.vocalRows[1])
        val audio = mapOf("a.wav" to tone(0.5), "b.wav" to tone(0.5, 330.0))
        val stemA = Engine.renderVocalRowStem(project, 0, audio)
        val stemB = Engine.renderVocalRowStem(project, 1, audio)
        assertTrue("A early", rmsWindow(stemA, 0.05, 0.45) > 0.03)
        assertTrue("A not late", rmsWindow(stemA, 4.05, 4.45) < 0.01)
        assertTrue("B late even though muted", rmsWindow(stemB, 4.05, 4.45) > 0.03)
        assertTrue("B not early", rmsWindow(stemB, 0.05, 0.45) < 0.01)
        // Mix respects the mute.
        val mix = Engine.renderProject(project, audio)
        assertTrue("mix early", rmsWindow(mix, 0.05, 0.45) > 0.03)
        assertTrue("mix late muted", rmsWindow(mix, 4.05, 4.45) < 0.01)
    }

    @Test
    fun placementRoundtripExact() {
        val project = project()
        val clip = clipOn(project, 2, startStep = 37.0, durationSteps = 24.0)
        clip.trimStartSec = 0.25
        clip.trimEndSec = 2.75
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val back = loaded.vocalClips.single()
        assertEquals(37.0, back.startStep(loaded), 0.0001)
        assertEquals(24.0, back.durationSteps, 0.0001)
        assertEquals(0.25, back.trimStartSec, 0.0001)
        assertEquals(2.75, back.trimEndSec, 0.0001)
        assertEquals(loaded.vocalRows[2].id, back.trackId)
        assertEquals(3, loaded.vocalRows.size)
    }
}
