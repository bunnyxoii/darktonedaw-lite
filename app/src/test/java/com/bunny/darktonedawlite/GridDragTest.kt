package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.GridClipboard
import com.bunny.darktonedawlite.engine.GridDrag
import com.bunny.darktonedawlite.engine.GridSelection
import com.bunny.darktonedawlite.engine.MusicFingerprint
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.PlayMode
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.ProjectIO
import com.bunny.darktonedawlite.engine.RenderSession
import com.bunny.darktonedawlite.engine.SAMPLE_RATE
import com.bunny.darktonedawlite.engine.VocalChain
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalGridRows
import com.bunny.darktonedawlite.engine.VocalPreset
import com.bunny.darktonedawlite.engine.peakOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

/**
 * v2.3.6 drag-and-drop: hold a vocal block (or Drag mode) and
 * slide it — ghost snaps to squares/rows, green lands clean,
 * amber layers over another vocal (both play, said plainly),
 * red cannot land there. Copy mode duplicates. Music notes and
 * highlighted selections drag too. Undo snapshot + autosave are
 * the app's job around a drop; the maths is proven here.
 */
class GridDragTest {

    private fun sine(seconds: Double, hz: Double = 220.0): FloatArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(n) {
            (sin(2.0 * Math.PI * hz * it / SAMPLE_RATE) * 0.5).toFloat()
        }
    }

    private fun song(): Project {
        val pattern = Pattern("Grid", 32)
        for (step in listOf(0, 4, 8, 12, 16, 20, 24, 28)) {
            pattern.channels[0].notes.add(NoteEvent(step.toDouble(), 1.0, 36, 0.8f))
        }
        pattern.channels[5].notes.add(NoteEvent(0.0, 2.0, 38, 0.8f))
        val project = Project(
            name = "Drag", bpm = 120.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0), Block(0, 2), Block(0, 4))
        )
        VocalGridRows.ensureDefaultRows(project)
        for (track in project.vocalTracks) {
            track.preset = VocalPreset.CLEAN
            track.params = VocalChain.paramsFor(VocalPreset.CLEAN)
                .apply { space = 0f }
        }
        return project
    }

    private fun block(
        project: Project, row: Int, startStep: Double,
        file: String = "take.wav", durationSteps: Double = 16.0
    ): VocalClip {
        val track = project.vocalTracks[row]
        val clip = VocalClip(
            file, 0, track.preset, 0.9f, track.params.copy(),
            trackId = track.id, durationSteps = durationSteps
        )
        VocalGridRows.setBlockStartStep(project, clip, startStep)
        project.vocalClips.add(clip)
        return clip
    }

    private fun vocalRow(project: Project, index: Int): Int =
        project.patterns[0].channels.size + index

    @Test
    fun snapKeepsGrabOffsetAndClampsToGridStart() {
        val project = song()
        val clip = block(project, 0, 16.0)
        // Grabbed 5 squares into the block, finger at square 37:
        // block start snaps to 32, it does not jump.
        val target = GridDrag.vocalTarget(
            project, project.patterns[0], clip,
            grabOffsetSteps = 5, fingerRow = vocalRow(project, 0),
            fingerStep = 37)
        assertTrue(target.valid)
        assertEquals(32, target.startStep)
        // Dragging past the start clamps to square 0.
        val clamped = GridDrag.vocalTarget(
            project, project.patterns[0], clip,
            grabOffsetSteps = 5, fingerRow = vocalRow(project, 0),
            fingerStep = 2)
        assertEquals(0, clamped.startStep)
        assertTrue(clamped.valid)
    }

    @Test
    fun musicRowAndOffGridAreInvalidPlainly() {
        val project = song()
        val clip = block(project, 0, 0.0)
        val music = GridDrag.vocalTarget(
            project, project.patterns[0], clip, 0,
            fingerRow = 0, fingerStep = 16)
        assertFalse(music.valid)
        assertTrue(music.problem!!.contains("vocal rows"))
        assertNull(GridDrag.dropVocal(project, clip, music, copy = false))
        assertEquals(0.0, VocalGridRows.blockStartStep(project, clip), 0.0)
        assertEquals(project.vocalTracks[0].id, clip.trackId)
        val off = GridDrag.vocalTarget(
            project, project.patterns[0], clip, 0,
            fingerRow = vocalRow(project, 2) + 5, fingerStep = 16)
        assertFalse(off.valid)
        assertNull(GridDrag.dropVocal(project, clip, off, copy = true))
        assertEquals(1, project.vocalClips.size)
    }

    @Test
    fun overlapLayersAndSaysSoPlainly() {
        val project = song()
        val clip = block(project, 0, 0.0)
        block(project, 1, 16.0, file = "harm.wav")
        val target = GridDrag.vocalTarget(
            project, project.patterns[0], clip, 0,
            fingerRow = vocalRow(project, 1), fingerStep = 20)
        assertTrue(target.valid)
        assertEquals(1, target.overlaps.size)
        val text = GridDrag.vocalTargetText(project, target, copy = false)
        assertTrue(text.contains("layer over"))
        assertTrue(text.contains("both will play"))
        val landed = GridDrag.dropVocal(project, clip, target, copy = false)
        assertNotNull(landed)
        assertEquals(2, VocalGridRows.blocksOnRow(
            project, project.vocalTracks[1].id).size)
        // Clean landing has no overlap warning.
        val clean = GridDrag.vocalTarget(
            project, project.patterns[0], clip, 0,
            fingerRow = vocalRow(project, 2), fingerStep = 48)
        assertTrue(clean.valid)
        assertTrue(clean.overlaps.isEmpty())
        assertFalse(GridDrag.vocalTargetText(project, clean, false)
            .contains("layer"))
    }

    @Test
    fun dragMoveAcrossRowsAdoptsVoiceUndoRestores() {
        val project = song()
        VocalGridRows.applyPanelSettings(
            project, project.vocalTracks[1], VocalPreset.CHOIR,
            VocalChain.paramsFor(VocalPreset.CHOIR).apply { space = 0.95f })
        val clip = block(project, 0, 0.0)
        val snapshot = GridClipboard.snapshot(project)
        val target = GridDrag.vocalTarget(
            project, project.patterns[0], clip, 0,
            fingerRow = vocalRow(project, 1), fingerStep = 32)
        val landed = GridDrag.dropVocal(project, clip, target, copy = false)!!
        assertEquals(project.vocalTracks[1].id, landed.trackId)
        assertEquals(32.0, VocalGridRows.blockStartStep(project, landed), 0.0)
        assertEquals(VocalPreset.CHOIR, landed.preset)
        assertEquals(0.95f, landed.params.space)
        assertEquals(0, VocalGridRows.blocksOnRow(
            project, project.vocalTracks[0].id).size)
        // Undo snapshot puts it back exactly.
        assertTrue(GridClipboard.restore(project, snapshot))
        assertEquals(1, project.vocalClips.size)
        assertEquals(project.vocalTracks[0].id, project.vocalClips[0].trackId)
        assertEquals(0.0,
            VocalGridRows.blockStartStep(project, project.vocalClips[0]), 0.0)
    }

    @Test
    fun dragCopyKeepsOriginal() {
        val project = song()
        val clip = block(project, 0, 0.0)
        val target = GridDrag.vocalTarget(
            project, project.patterns[0], clip, 0,
            fingerRow = vocalRow(project, 0), fingerStep = 32, copy = true)
        val landed = GridDrag.dropVocal(project, clip, target, copy = true)!!
        assertEquals(2, project.vocalClips.size)
        assertEquals(0.0, VocalGridRows.blockStartStep(project, clip), 0.0)
        assertEquals(32.0, VocalGridRows.blockStartStep(project, landed), 0.0)
        // Copying onto itself layers (overlap includes the original).
        val onto = GridDrag.vocalTarget(
            project, project.patterns[0], clip, 0,
            fingerRow = vocalRow(project, 0), fingerStep = 4, copy = true)
        assertTrue(onto.overlaps.isNotEmpty())
    }

    @Test
    fun noteDragMoveCopyInvalidDuplicate() {
        val project = song()
        val pattern = project.patterns[0]
        val note = pattern.channels[5].notes[0]
        // Move to another music row/square.
        val move = GridDrag.noteTarget(project, pattern, 2, 20)
        assertTrue(move.valid)
        val landed = GridDrag.dropNote(pattern, 5, note, move, copy = false)
        assertNotNull(landed)
        assertTrue(pattern.channels[5].notes.none { it === note })
        assertTrue(pattern.channels[2].notes.any { it === note })
        assertEquals(20.0, note.startStep, 0.0)
        // Copy keeps the original.
        val copyTarget = GridDrag.noteTarget(project, pattern, 2, 24)
        val copied = GridDrag.dropNote(pattern, 2, note, copyTarget, copy = true)
        assertNotNull(copied)
        assertEquals(2, pattern.channels[2].notes.count { it.midi == note.midi })
        // Vocal row is invalid, plainly, nothing moves.
        val bad = GridDrag.noteTarget(
            project, pattern, vocalRow(project, 0), 0)
        assertFalse(bad.valid)
        assertTrue(bad.problem!!.contains("music rows"))
        assertNull(GridDrag.dropNote(pattern, 2, note, bad, copy = false))
        assertEquals(20.0, note.startStep, 0.0)
        // Dropping onto an identical note does not double it.
        val dupe = GridDrag.noteTarget(project, pattern, 2, 24)
        assertNull(GridDrag.dropNote(pattern, 2, note, dupe, copy = true))
        assertEquals(2, pattern.channels[2].notes.count { it.midi == note.midi })
    }

    @Test
    fun selectionDragMoveCopyAndMismatchRefusal() {
        val project = song()
        val pattern = project.patterns[0]
        block(project, 0, 0.0)
        val musicRows = pattern.channels.size
        // Chorus: kick row + vocal row 1, squares 0..15 — not
        // contiguous, so use two drags: vocal selection and a
        // mixed contiguous selection (last music row + vocal).
        pattern.channels[musicRows - 1].notes.add(
            NoteEvent(0.0, 1.0, 60, 0.8f))
        val selection = GridSelection(musicRows - 1, musicRows, 0, 15)
        val moved = GridDrag.dropSelection(
            project, pattern, selection,
            destRow = musicRows - 1, destStep = 32, copy = false)
        assertNull(moved.problem)
        assertEquals(1, moved.notes)
        assertEquals(1, moved.blocks)
        assertTrue(pattern.channels[musicRows - 1].notes
            .any { it.startStep == 32.0 })
        assertTrue(pattern.channels[musicRows - 1].notes
            .none { it.startStep == 0.0 })
        assertEquals(32.0, VocalGridRows.blockStartStep(
            project, project.vocalClips[0]), 0.0)
        // Copy it back: original stays.
        val copied = GridDrag.dropSelection(
            project, pattern,
            GridSelection(musicRows - 1, musicRows, 32, 47),
            destRow = musicRows - 1, destStep = 0, copy = true)
        assertNull(copied.problem)
        assertEquals(2, project.vocalClips.size)
        // Mismatch: vocal selection onto a music row refuses all.
        val before = ProjectIO.save(project)
        val refused = GridDrag.dropSelection(
            project, pattern,
            GridSelection(musicRows, musicRows, 0, 15),
            destRow = 0, destStep = 48, copy = false)
        assertNotNull(refused.problem)
        assertEquals(before, ProjectIO.save(project))
    }

    @Test
    fun dragWhilePlayingSoundsAtNewPlace() {
        val project = song()
        val clip = block(project, 0, 0.0, durationSteps = 16.0)
        val fingerprint = MusicFingerprint.of(project)
        val session = RenderSession(
            project, mapOf("take.wav" to sine(2.0)))
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.seekStep(0.0)
        fun render(seconds: Double): FloatArray {
            val total = (seconds * SAMPLE_RATE).toInt()
            val out = FloatArray(total * 2)
            var done = 0
            while (done < total) {
                val n = minOf(4096, total - done)
                session.renderBlock(n).copyInto(out, done * 2)
                done += n
            }
            return out
        }
        render(0.5)
        // Drag the block to step 16 (2 s) while it is playing.
        val target = GridDrag.vocalTarget(
            project, project.patterns[0], clip, 0,
            fingerRow = vocalRow(project, 0), fingerStep = 16)
        assertNotNull(GridDrag.dropVocal(project, clip, target, copy = false))
        val after = render(3.0)
        val window = after.copyOfRange(SAMPLE_RATE * 3, SAMPLE_RATE * 5)
        assertTrue("dragged block peak ${peakOf(window)}",
            peakOf(window) > 0.05f)
        // Vocal drag never changes the music by itself.
        assertEquals(fingerprint, MusicFingerprint.of(project))
    }

    @Test
    fun dragThenPanelThenSaveLoadExact() {
        val project = song()
        val clip = block(project, 0, 0.0)
        val target = GridDrag.vocalTarget(
            project, project.patterns[0], clip, 0,
            fingerRow = vocalRow(project, 2), fingerStep = 40, copy = true)
        val landed = GridDrag.dropVocal(project, clip, target, copy = true)!!
        VocalGridRows.applyPanelSettings(
            project, project.vocalTracks[2], VocalPreset.ROBOT,
            VocalChain.paramsFor(VocalPreset.ROBOT).apply { metal = 0.88f })
        assertEquals(VocalPreset.ROBOT, landed.preset)
        // Source row/block keep their own sound.
        assertEquals(VocalPreset.CLEAN, clip.preset)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(2, loaded.vocalClips.size)
        val loadedLanded = loaded.vocalClips.first {
            it.trackId == loaded.vocalTracks[2].id
        }
        assertEquals(40.0,
            VocalGridRows.blockStartStep(loaded, loadedLanded), 0.0)
        assertEquals(VocalPreset.ROBOT, loadedLanded.preset)
        assertEquals(0.88f, loadedLanded.params.metal)
    }
}
