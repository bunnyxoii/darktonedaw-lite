package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.Engine
import com.bunny.darktonedawlite.engine.GridClipboard
import com.bunny.darktonedawlite.engine.GridSelection
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.ProjectIO
import com.bunny.darktonedawlite.engine.SAMPLE_RATE
import com.bunny.darktonedawlite.engine.TrackMix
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
 * v2.3.5: vocals on the grid. Three vocal rows by default, blocks
 * that move/copy/remove/split/trim like other sounds, per-row
 * adjustment boxes, and highlight/copy/paste over music + vocal
 * rows together (one row or many, chorus included).
 */
class VocalGridRowsTest {

    /** 120 BPM (one step = 0.125 s), 32-step grid, kick + bass. */
    private fun song(): Project {
        val pattern = Pattern("Grid", 32)
        for (step in listOf(0, 4, 8, 12)) {
            pattern.channels[0].notes.add(NoteEvent(step.toDouble(), 1.0, 36, 0.9f))
        }
        pattern.channels[5].notes.add(NoteEvent(0.0, 2.0, 38, 0.9f))
        pattern.channels[5].notes.add(NoteEvent(8.0, 2.0, 41, 0.9f))
        val project = Project(
            name = "Rows", bpm = 120.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0), Block(0, 2))
        )
        VocalGridRows.ensureDefaultRows(project)
        return project
    }

    private fun block(
        project: Project, row: Int, startStep: Double,
        durationSteps: Double = 16.0, file: String = "take.wav"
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

    private fun sine(seconds: Double, hz: Double = 220.0): FloatArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(n) {
            (sin(2.0 * Math.PI * hz * it / SAMPLE_RATE) * 0.5).toFloat()
        }
    }

    @Test
    fun ensureDefaultRowsGivesThreeDistinctRows() {
        val project = Project(bpm = 120.0)
        val rows = VocalGridRows.ensureDefaultRows(project)
        assertEquals(3, rows.size)
        assertEquals(3, rows.map { it.id }.toSet().size)
        assertEquals(3, rows.map { it.name }.toSet().size)
        // Distinct sensible defaults: harmony left, double right.
        assertTrue(rows[1].pan < 0f)
        assertTrue(rows[2].pan > 0f)
        // Ensuring again changes nothing.
        val names = rows.map { it.name }
        VocalGridRows.ensureDefaultRows(project)
        assertEquals(3, project.vocalTracks.size)
        assertEquals(names, project.vocalTracks.map { it.name })
    }

    @Test
    fun oldSongMigrationKeepsClipsPatternAndSettings() {
        // An old song: one vocal track with her settings + a take.
        val old = Project(name = "Old", bpm = 140.0)
        old.patterns[0].channels[0].notes.add(NoteEvent(0.0, 1.0, 36, 0.9f))
        val track = TrackMix.ensureTracks(old).first()
        track.name = "Lead scream"
        track.volume = 0.66f; track.pan = 0.3f
        track.preset = VocalPreset.ROBOT
        track.params = VocalChain.paramsFor(VocalPreset.ROBOT)
        track.params.grit = 0.77f
        old.vocalClips.add(
            VocalClip("old.wav", 2, VocalPreset.ROBOT, 0.8f,
                track.params.copy(), trackId = track.id)
        )
        // Strip the new fields to look like an old file, then load.
        val json = ProjectIO.save(old)
            .replace(Regex(", \"stepOffset\": [0-9.]+"), "")
            .replace(Regex(", \"durationSteps\": [0-9.]+"), "")
            .replace(Regex(", \"trimStart\": [0-9.]+"), "")
            .replace(Regex(", \"trimEnd\": -?[0-9.]+"), "")
        val loaded = ProjectIO.load(json)
        assertEquals(3, loaded.vocalTracks.size)
        val first = loaded.vocalTracks[0]
        assertEquals("Lead scream", first.name)
        assertEquals(0.66f, first.volume)
        assertEquals(0.3f, first.pan)
        assertEquals(VocalPreset.ROBOT, first.preset)
        assertEquals(0.77f, first.params.grit)
        assertEquals(1, loaded.vocalClips.size)
        val clip = loaded.vocalClips[0]
        assertEquals(2, clip.startBar)
        assertEquals(0.0, clip.startStepOffset, 0.0)
        assertEquals(first.id, clip.trackId)
        // Pattern untouched by the migration.
        assertEquals(1, loaded.patterns[0].channels[0].notes.size)
        assertEquals(140.0, loaded.bpm, 0.0)
    }

    @Test
    fun addDuplicateRenameRemoveVocalRows() {
        val project = song()
        block(project, 0, 0.0)
        val added = VocalGridRows.addVocalRow(project)
        assertEquals(4, project.vocalTracks.size)
        assertTrue(VocalGridRows.renameVocalRow(project, added.id, "Ad-libs"))
        assertEquals("Ad-libs", added.name)
        assertFalse(VocalGridRows.renameVocalRow(project, added.id, "  "))

        val dup = VocalGridRows.duplicateVocalRow(
            project, project.vocalTracks[0].id, copyBlocks = true)
        assertNotNull(dup)
        assertEquals(5, project.vocalTracks.size)
        assertEquals(1, VocalGridRows.blocksOnRow(project, dup!!.id).size)
        // Duplicate sits right under its source row.
        assertEquals(dup.id, project.vocalTracks[1].id)

        val noBlocks = VocalGridRows.duplicateVocalRow(
            project, project.vocalTracks[0].id, copyBlocks = false)
        assertEquals(0, VocalGridRows.blocksOnRow(project, noBlocks!!.id).size)

        // Remove: blocks on the row go too, counted plainly.
        val removed = VocalGridRows.removeVocalRow(project, dup.id)
        assertEquals(1, removed)
        assertEquals(5, project.vocalTracks.size)
        assertTrue(project.vocalClips.none { it.trackId == dup.id })

        // Down to one row is allowed; the last row stays.
        while (project.vocalTracks.size > 1) {
            assertTrue(
                VocalGridRows.removeVocalRow(
                    project, project.vocalTracks.last().id) >= 0)
        }
        assertEquals(-1, VocalGridRows.removeVocalRow(
            project, project.vocalTracks[0].id))
        assertEquals(1, project.vocalTracks.size)
    }

    @Test
    fun blockMoveCopyRemove() {
        val project = song()
        val clip = block(project, 0, 0.0)
        val row2 = project.vocalTracks[1].id
        assertTrue(VocalGridRows.moveBlock(project, clip, row2, 20.0))
        assertEquals(row2, clip.trackId)
        assertEquals(1, clip.startBar)
        assertEquals(4.0, clip.startStepOffset, 0.0)
        assertEquals(20.0, VocalGridRows.blockStartStep(project, clip), 0.0)
        assertFalse(VocalGridRows.moveBlock(project, clip, 9999, 0.0))

        val copy = VocalGridRows.copyBlock(
            project, clip, project.vocalTracks[2].id, 48.0)
        assertNotNull(copy)
        assertEquals(48.0, VocalGridRows.blockStartStep(project, copy!!), 0.0)
        assertEquals(clip.fileName, copy.fileName)
        assertEquals(clip.durationSteps, copy.durationSteps, 0.0)
        assertEquals(2, project.vocalClips.size)

        assertTrue(VocalGridRows.removeBlock(project, clip))
        assertEquals(1, project.vocalClips.size)
        assertFalse(VocalGridRows.removeBlock(project, clip))
    }

    @Test
    fun blockSplitAndTrimKeepTheSound() {
        val project = song()
        // 2 s recording = 16 steps at 120 BPM, starting at step 16.
        val clip = block(project, 0, 16.0, durationSteps = 16.0)
        val second = VocalGridRows.splitBlock(project, clip, 24.0, 2.0)
        assertNotNull(second)
        assertEquals(8.0, clip.durationSteps, 0.0)
        assertEquals(0.0, clip.trimStartSec, 0.0)
        assertEquals(1.0, clip.trimEndSec, 0.001)
        assertEquals(24.0, VocalGridRows.blockStartStep(project, second!!), 0.0)
        assertEquals(8.0, second.durationSteps, 0.0)
        assertEquals(1.0, second.trimStartSec, 0.001)
        assertEquals(-1.0, second.trimEndSec, 0.0)
        // Split outside the block is refused.
        assertNull(VocalGridRows.splitBlock(project, clip, 16.0, 2.0))
        assertNull(VocalGridRows.splitBlock(project, clip, 40.0, 2.0))

        // Trim the second piece to its first half second.
        assertTrue(VocalGridRows.trimBlock(project, second, 1.0, 1.5, 2.0))
        assertEquals(4.0, second.durationSteps, 0.001)
        assertFalse(VocalGridRows.trimBlock(project, second, 1.5, 1.0, 2.0))
        assertFalse(VocalGridRows.trimBlock(project, second, 5.0, -1.0, 2.0))
    }

    @Test
    fun trimmedBlockRendersOnlyTheKeptPiece() {
        val project = song()
        // Loud first second, silent second second.
        val audio = FloatArray(2 * SAMPLE_RATE) {
            if (it < SAMPLE_RATE) {
                (sin(2.0 * Math.PI * 220.0 * it / SAMPLE_RATE) * 0.5).toFloat()
            } else 0f
        }
        val clip = block(project, 0, 0.0, durationSteps = 16.0)
        clip.preset = VocalPreset.CLEAN
        clip.params = VocalChain.paramsFor(VocalPreset.CLEAN)
            .apply { space = 0f }
        project.vocalTracks[0].preset = VocalPreset.CLEAN
        project.vocalTracks[0].params =
            VocalChain.paramsFor(VocalPreset.CLEAN).apply { space = 0f }
        val whole = Engine.renderVocalStem(project, mapOf("take.wav" to audio))
        assertTrue(peakOf(whole) > 0.05f)
        // Keep only the silent second: the stem goes quiet.
        VocalGridRows.trimBlock(project, clip, 1.0, 2.0, 2.0)
        val trimmed = Engine.renderVocalStem(project, mapOf("take.wav" to audio))
        assertTrue("trimmed stem peak ${peakOf(trimmed)}",
            peakOf(trimmed) < 0.02f)
    }

    @Test
    fun blockStartStepOffsetIsHonouredInRender() {
        val project = song()
        project.patterns[0].channels.forEach { it.notes.clear() }
        val clip = block(project, 0, 8.0, durationSteps = 8.0) // step 8 = 1 s
        clip.preset = VocalPreset.CLEAN
        clip.params = VocalChain.paramsFor(VocalPreset.CLEAN)
            .apply { space = 0f }
        project.vocalTracks[0].preset = VocalPreset.CLEAN
        project.vocalTracks[0].params =
            VocalChain.paramsFor(VocalPreset.CLEAN).apply { space = 0f }
        val stem = Engine.renderVocalStem(
            project, mapOf("take.wav" to sine(1.0)))
        val firstSecond = stem.copyOfRange(0, SAMPLE_RATE * 2)
        val secondSecond = stem.copyOfRange(SAMPLE_RATE * 2, SAMPLE_RATE * 4)
        assertTrue("before block peak ${peakOf(firstSecond)}",
            peakOf(firstSecond) < 0.02f)
        assertTrue(peakOf(secondSecond) > 0.05f)
    }

    @Test
    fun perRowParamsAreIndependentAndSaveLoad() {
        val project = song()
        val rows = project.vocalTracks
        rows[0].volume = 0.5f; rows[0].pan = -0.5f
        rows[0].preset = VocalPreset.ROBOT
        rows[0].params = VocalChain.paramsFor(VocalPreset.ROBOT)
        rows[0].params.cluster = 0.11f
        rows[1].volume = 1.1f; rows[1].pan = 0.5f; rows[1].mute = true
        rows[1].params.cluster = 0.99f
        rows[2].solo = true; rows[2].params.pitchShift = 5.0
        val clip = block(project, 1, 4.0, durationSteps = 12.0)
        clip.trimStartSec = 0.25; clip.trimEndSec = 1.75

        val saved = ProjectIO.save(project)
        val loaded = ProjectIO.load(saved)
        assertEquals(saved, ProjectIO.save(loaded)) // exact round-trip
        assertEquals(0.5f, loaded.vocalTracks[0].volume)
        assertEquals(-0.5f, loaded.vocalTracks[0].pan)
        assertEquals(0.11f, loaded.vocalTracks[0].params.cluster)
        assertEquals(1.1f, loaded.vocalTracks[1].volume)
        assertTrue(loaded.vocalTracks[1].mute)
        assertEquals(0.99f, loaded.vocalTracks[1].params.cluster)
        assertTrue(loaded.vocalTracks[2].solo)
        assertEquals(5.0, loaded.vocalTracks[2].params.pitchShift, 0.0)
        val loadedClip = loaded.vocalClips[0]
        assertEquals(4.0, loadedClip.startStepOffset, 0.0)
        assertEquals(12.0, loadedClip.durationSteps, 0.0)
        assertEquals(0.25, loadedClip.trimStartSec, 0.0)
        assertEquals(1.75, loadedClip.trimEndSec, 0.0)
        // Changing one row never touches another.
        loaded.vocalTracks[0].params.cluster = 0.5f
        assertEquals(0.99f, loaded.vocalTracks[1].params.cluster)
    }

    @Test
    fun selectionCopyOneMusicRowAndPasteRepeat() {
        val project = song()
        val pattern = project.patterns[0]
        val sel = GridSelection(0, 0, 0, 15) // kick row, first bar
        val clipboard = GridClipboard.copy(project, pattern, sel)
        assertEquals(4, clipboard.notes.size)
        assertTrue(clipboard.blocks.isEmpty())
        // Paste onto the snare row at step 16, twice.
        val first = GridClipboard.paste(project, pattern, clipboard, 1, 16)
        assertNull(first.problem)
        assertEquals(4, first.notes)
        assertEquals(
            listOf(16.0, 20.0, 24.0, 28.0),
            pattern.channels[1].notes.map { it.startStep }.sorted())
        val again = GridClipboard.paste(project, pattern, clipboard, 1, 32)
        assertEquals(4, again.notes)
        assertEquals(8, pattern.channels[1].notes.size)
        // Pasting over the same squares does not double notes.
        val same = GridClipboard.paste(project, pattern, clipboard, 1, 16)
        assertEquals(0, same.notes)
        assertEquals(8, pattern.channels[1].notes.size)
    }

    @Test
    fun selectionCopyManyRowsChorusMixedMusicAndVocal() {
        val project = song()
        val pattern = project.patterns[0]
        block(project, 0, 0.0)
        block(project, 1, 0.0, file = "harmony.wav")
        val musicRows = pattern.channels.size
        // Whole chorus: every music row + first two vocal rows.
        val sel = GridSelection(0, musicRows + 1, 0, 15)
        val clipboard = GridClipboard.copy(project, pattern, sel)
        assertEquals(6, clipboard.notes.size) // 4 kick + 2 bass
        assertEquals(2, clipboard.blocks.size)
        // Paste the chorus 4 bars later (step 64).
        val result = GridClipboard.paste(project, pattern, clipboard, 0, 64)
        assertNull(result.problem)
        assertEquals(6, result.notes)
        assertEquals(2, result.blocks)
        val pasted = project.vocalClips.filter {
            VocalGridRows.blockStartStep(project, it) == 64.0
        }
        assertEquals(2, pasted.size)
        assertEquals(
            setOf(project.vocalTracks[0].id, project.vocalTracks[1].id),
            pasted.map { it.trackId }.toSet())
        assertTrue(pattern.channels[0].notes.any { it.startStep == 64.0 })
        // Song length now covers the pasted chorus for export.
        assertTrue(project.songLengthBars() >= 5)
    }

    @Test
    fun selectionCopyVocalBlocksOnly() {
        val project = song()
        val pattern = project.patterns[0]
        block(project, 0, 0.0)
        block(project, 0, 16.0, file = "take2.wav")
        val vocalRow = pattern.channels.size
        val clipboard = GridClipboard.copy(
            project, pattern, GridSelection(vocalRow, vocalRow, 0, 31))
        assertEquals(2, clipboard.blocks.size)
        assertTrue(clipboard.notes.isEmpty())
        // Paste onto vocal row 3 at step 64.
        val result = GridClipboard.paste(
            project, pattern, clipboard, vocalRow + 2, 64)
        assertNull(result.problem)
        assertEquals(2, result.blocks)
        val starts = VocalGridRows.blocksOnRow(
            project, project.vocalTracks[2].id)
            .map { VocalGridRows.blockStartStep(project, it) }
        assertEquals(listOf(64.0, 80.0), starts)
    }

    @Test
    fun pasteMismatchRefusedWithNoPartialPaste() {
        val project = song()
        val pattern = project.patterns[0]
        block(project, 0, 0.0)
        val vocalRow = pattern.channels.size
        val notesBefore = pattern.channels.sumOf { it.notes.size }
        val clipsBefore = project.vocalClips.size

        // Music notes onto a vocal row: refused, nothing changes.
        val musicClip = GridClipboard.copy(
            project, pattern, GridSelection(0, 0, 0, 15))
        val bad1 = GridClipboard.paste(
            project, pattern, musicClip, vocalRow, 32)
        assertNotNull(bad1.problem)
        assertTrue(bad1.problem!!.contains("music rows"))
        assertEquals(notesBefore, pattern.channels.sumOf { it.notes.size })
        assertEquals(clipsBefore, project.vocalClips.size)

        // Vocal blocks onto a music row: refused, nothing changes.
        val vocalClip = GridClipboard.copy(
            project, pattern, GridSelection(vocalRow, vocalRow, 0, 15))
        val bad2 = GridClipboard.paste(project, pattern, vocalClip, 0, 32)
        assertNotNull(bad2.problem)
        assertTrue(bad2.problem!!.contains("vocal rows"))
        assertEquals(clipsBefore, project.vocalClips.size)

        // Mixed chorus shifted down three rows: the vocal part
        // would land past the last vocal row — refused whole, no
        // partial paste of the music part.
        val chorus = GridClipboard.copy(
            project, pattern, GridSelection(0, vocalRow, 0, 15))
        val bad3 = GridClipboard.paste(project, pattern, chorus, 3, 64)
        assertNotNull(bad3.problem)
        assertEquals(notesBefore, pattern.channels.sumOf { it.notes.size })
        assertEquals(clipsBefore, project.vocalClips.size)

        // Empty clipboard says so plainly.
        val empty = GridClipboard.copy(
            project, pattern, GridSelection(2, 2, 0, 15))
        val bad4 = GridClipboard.paste(project, pattern, empty, 2, 32)
        assertNotNull(bad4.problem)
    }

    @Test
    fun cutDeleteDuplicateSelection() {
        val project = song()
        val pattern = project.patterns[0]
        block(project, 0, 0.0)
        val vocalRow = pattern.channels.size

        // Duplicate the first bar (kick + vocal) right after itself.
        val dup = GridClipboard.duplicate(
            project, pattern, GridSelection(0, vocalRow, 0, 15))
        // Rows between kick and vocal are empty, so this is the
        // mixed case: kick notes + vocal block repeat at step 16.
        assertNull(dup.problem)
        assertTrue(pattern.channels[0].notes.any { it.startStep == 16.0 })
        assertEquals(2, project.vocalClips.size)

        // Cut the kick bar: notes gone, clipboard holds them.
        val cut = GridClipboard.cut(
            project, pattern, GridSelection(0, 0, 0, 15))
        assertEquals(4, cut.notes.size)
        assertTrue(pattern.channels[0].notes.none { it.startStep < 16.0 })
        val back = GridClipboard.paste(project, pattern, cut, 0, 0)
        assertEquals(4, back.notes)

        // Delete the vocal row's blocks in the first two bars.
        val (notesGone, blocksGone) = GridClipboard.delete(
            project, pattern, GridSelection(vocalRow, vocalRow, 0, 31))
        assertEquals(0, notesGone)
        assertEquals(2, blocksGone)
        assertTrue(project.vocalClips.isEmpty())
    }

    @Test
    fun undoSnapshotRestoresGridOperations() {
        val project = song()
        val pattern = project.patterns[0]
        block(project, 0, 0.0)
        val before = GridClipboard.snapshot(project)
        val clipboard = GridClipboard.cut(
            project, pattern,
            GridSelection(0, pattern.channels.size, 0, 15))
        assertTrue(project.vocalClips.isEmpty())
        GridClipboard.paste(project, pattern, clipboard, 0, 64)
        assertEquals(1, project.vocalClips.size)
        // Undo: everything back exactly as before the cut.
        assertTrue(GridClipboard.restore(project, before))
        assertEquals(1, project.vocalClips.size)
        assertEquals(0.0,
            VocalGridRows.blockStartStep(project, project.vocalClips[0]), 0.0)
        assertEquals(4, project.patterns[0].channels[0].notes.size)
        assertEquals(3, project.vocalTracks.size)
        assertFalse(GridClipboard.restore(project, "not json"))
    }

    @Test
    fun selectionClampsToTheGrid() {
        val project = song()
        val pattern = project.patterns[0]
        val clamped = GridClipboard.clamp(
            project, pattern, GridSelection(-5, 999, -3, 20))
        assertNotNull(clamped)
        assertEquals(0, clamped!!.firstRow)
        assertEquals(GridClipboard.totalRows(project, pattern) - 1,
            clamped.lastRow)
        assertEquals(0, clamped.firstStep)
        // Dragging up-left makes the same rectangle.
        assertEquals(
            GridSelection(1, 3, 4, 9),
            GridSelection.between(3, 9, 1, 4))
    }
}
