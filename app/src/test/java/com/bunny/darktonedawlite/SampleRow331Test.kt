package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.AudioClip
import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.Engine
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.ProjectIO
import com.bunny.darktonedawlite.engine.SAMPLE_RATE
import com.bunny.darktonedawlite.engine.SampleRows
import com.bunny.darktonedawlite.engine.GridClipboard
import com.bunny.darktonedawlite.engine.VocalGridRows
import com.bunny.darktonedawlite.engine.peakOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

/**
 * 3.31 sample-row parity: a whole imported song/sample on its own
 * grid row like a vocal row — blocks, move/copy/trim, row
 * volume/pan/mute/solo, save/load, undo, export, pattern manual,
 * old songs unchanged. No DJ decks, no synth studio.
 */
class SampleRow331Test {

    private fun song(): Project {
        val pattern = Pattern("Grid", 32)
        for (step in listOf(0, 4, 8, 12)) {
            pattern.channels[0].notes.add(NoteEvent(step.toDouble(), 1.0, 36, 0.9f))
        }
        val project = Project(
            name = "SampleRows", bpm = 120.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0), Block(0, 2))
        )
        VocalGridRows.ensureDefaultRows(project)
        return project
    }

    private fun stereo(seconds: Double, hz: Double = 330.0): FloatArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(n * 2) { i ->
            (sin(2.0 * Math.PI * hz * (i / 2) / SAMPLE_RATE) * 0.5).toFloat()
        }
    }

    private fun wholeSongBlock(project: Project): AudioClip {
        val row = SampleRows.ensureDefaultRow(project).first()
        val clip = AudioClip(
            fileName = "whole-song.wav", displayName = "whole-song",
            durationSec = 8.0
        )
        assertTrue(SampleRows.placeOnRow(project, clip, row.id, 0.0))
        return clip
    }

    @Test
    fun rowCrudAndRemoveKeepsBlocksOnPlaylist() {
        val project = song()
        val clip = wholeSongBlock(project)
        assertEquals(1, project.sampleTracks.size)
        val second = SampleRows.addRow(project)
        assertEquals(2, project.sampleTracks.size)
        assertTrue(second.id != clip.rowId)
        val copy = SampleRows.duplicateRow(project, clip.rowId, true)
        assertNotNull(copy)
        assertEquals(1, SampleRows.blocksOnRow(project, copy!!.id).size)
        val kept = SampleRows.removeRow(project, clip.rowId)
        assertEquals(1, kept)
        assertEquals(0, clip.rowId) // kept as playlist clip, not deleted
        assertTrue(project.audioClips.contains(clip))
    }

    @Test
    fun moveCopyTrimBlocksPatternUntouched() {
        val project = song()
        val notesBefore = project.patterns[0].channels
            .sumOf { it.notes.size }
        val clip = wholeSongBlock(project)
        val row2 = SampleRows.addRow(project)
        assertTrue(SampleRows.moveBlock(project, clip, row2.id, 20.0))
        assertEquals(20.0, SampleRows.blockStartStep(project, clip), 0.001)
        assertEquals(row2.id, clip.rowId)
        val copy = SampleRows.copyBlock(project, clip, row2.id, 52.0)
        assertNotNull(copy)
        assertEquals(2, SampleRows.blocksOnRow(project, row2.id).size)
        // 120 BPM: step = 0.125 s; 8 s block = 64 squares.
        assertEquals(64.0, SampleRows.blockDurationSteps(project, clip), 0.01)
        assertTrue(SampleRows.trimBlockEnd(project, clip, 32.0) > 0)
        assertEquals(32.0, SampleRows.blockDurationSteps(project, clip), 0.01)
        assertTrue(SampleRows.trimBlockStart(project, clip, 4.0))
        assertEquals(24.0, SampleRows.blockStartStep(project, clip), 0.001)
        assertTrue(SampleRows.removeBlock(project, copy!!))
        // Pattern only changes by hand: notes identical.
        assertEquals(notesBefore, project.patterns[0].channels
            .sumOf { it.notes.size })
    }

    @Test
    fun saveLoadRoundTripAndUndoRestore() {
        val project = song()
        val clip = wholeSongBlock(project)
        val row = project.sampleTracks.first()
        row.name = "Whole Songs"; row.volume = 0.7f; row.pan = -0.5f
        clip.volume = 0.8f; clip.trimStartSec = 1.0; clip.mute = false
        val json = ProjectIO.save(project)
        val loaded = ProjectIO.load(json)
        assertEquals(1, loaded.sampleTracks.size)
        assertEquals("Whole Songs", loaded.sampleTracks[0].name)
        assertEquals(0.7f, loaded.sampleTracks[0].volume, 0.001f)
        assertEquals(1, loaded.audioClips.size)
        assertEquals(loaded.sampleTracks[0].id, loaded.audioClips[0].rowId)
        assertEquals(1.0, loaded.audioClips[0].trimStartSec, 0.001)
        // Undo snapshot restore brings rows + blocks back in place.
        val snapshot = GridClipboard.snapshot(project)
        SampleRows.removeRow(project, row.id)
        assertEquals(0, project.sampleTracks.size)
        assertTrue(GridClipboard.restore(project, snapshot))
        assertEquals(1, project.sampleTracks.size)
        assertEquals(row.id, project.audioClips[0].rowId)
    }

    @Test
    fun oldSongWithoutSampleRowsLoadsUnchanged() {
        val project = song()
        project.audioClips.add(AudioClip(
            fileName = "old-clip.wav", displayName = "old-clip",
            durationSec = 2.0))
        val json = ProjectIO.save(project)
            .replace(Regex("\"sampleTracks\": \\[[^]]*],"), "")
            .replace(Regex(", \"rowId\": \\d+, \"mute\": (true|false), \"solo\": (true|false)"), "")
        val loaded = ProjectIO.load(json)
        assertEquals(0, loaded.sampleTracks.size)
        assertEquals(1, loaded.audioClips.size)
        assertEquals(0, loaded.audioClips[0].rowId)
        assertTrue(SampleRows.audible(loaded, loaded.audioClips[0]))
    }

    @Test
    fun exportPlaysSampleRowAndMuteSoloVolumeBite() {
        val audio = mapOf("whole-song.wav" to stereo(8.0))
        val project = song()
        // Silence the music so only the sample row is measured.
        project.patterns[0].channels.forEach { it.notes.clear() }
        val clip = wholeSongBlock(project)
        val loud = Engine.renderProject(project, emptyMap(), audio)
        assertTrue("sample row audible in export", peakOf(loud) > 0.05f)
        project.sampleTracks[0].mute = true
        val muted = Engine.renderProject(project, emptyMap(), audio)
        assertTrue("row mute silences export", peakOf(muted) < 0.01f)
        project.sampleTracks[0].mute = false
        clip.mute = true
        val blockMuted = Engine.renderProject(project, emptyMap(), audio)
        assertTrue("block mute silences export", peakOf(blockMuted) < 0.01f)
        clip.mute = false
        project.sampleTracks[0].volume = 0.1f
        val quiet = Engine.renderProject(project, emptyMap(), audio)
        assertTrue("row volume lowers export",
            peakOf(quiet) < peakOf(loud) * 0.5f)
        // Solo another (empty) row: this row goes silent.
        project.sampleTracks[0].volume = 0.9f
        val other = SampleRows.addRow(project)
        other.solo = true
        val soloedOut = Engine.renderProject(project, emptyMap(), audio)
        assertTrue("other row solo silences this row",
            peakOf(soloedOut) < 0.01f)
    }

    @Test
    fun patternModePlaysSampleRowBlock() {
        val audio = mapOf("whole-song.wav" to stereo(8.0))
        val project = song()
        project.patterns[0].channels.forEach { it.notes.clear() }
        wholeSongBlock(project)
        val out = Engine.renderPatternLoop(project, 0, 2, emptyMap(), audio)
        assertTrue("sample block plays with the grid",
            peakOf(out) > 0.05f)
    }

    @Test
    fun garbageNumbersRefusedPlainly() {
        val project = song()
        val clip = wholeSongBlock(project)
        assertFalse(SampleRows.moveBlock(project, clip, 99999, 0.0))
        assertFalse(SampleRows.moveBlock(
            project, clip, clip.rowId, Double.NaN))
        assertEquals(-1.0, SampleRows.trimBlockEnd(project, clip, 0.0), 0.0)
        assertFalse(SampleRows.trimBlockStart(project, clip, -4.0))
    }
}
