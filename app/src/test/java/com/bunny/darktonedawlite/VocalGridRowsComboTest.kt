package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.Engine
import com.bunny.darktonedawlite.engine.GridClipboard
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
import com.bunny.darktonedawlite.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

/**
 * v2.3.5 combinations: vocal grid rows + highlight/copy/paste
 * together with playing, recording, Stop Vocals, save/load and
 * export — in different orders, the way the app is really used.
 * The grid pattern only ever changes by hand: vocal work must
 * never change the music fingerprint.
 */
class VocalGridRowsComboTest {

    private fun sine(seconds: Double, hz: Double = 220.0): FloatArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(n) {
            (sin(2.0 * Math.PI * hz * it / SAMPLE_RATE) * 0.5).toFloat()
        }
    }

    /** 120 BPM, 32-step grid, kick+bass, 3 vocal rows, clean voices. */
    private fun song(): Project {
        val pattern = Pattern("Grid", 32)
        for (step in listOf(0, 4, 8, 12, 16, 20, 24, 28)) {
            pattern.channels[0].notes.add(NoteEvent(step.toDouble(), 1.0, 36, 0.8f))
        }
        pattern.channels[5].notes.add(NoteEvent(0.0, 2.0, 38, 0.8f))
        val project = Project(
            name = "Combo", bpm = 120.0,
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
            file, 0, VocalPreset.CLEAN, 0.9f,
            VocalChain.paramsFor(VocalPreset.CLEAN).apply { space = 0f },
            trackId = track.id, durationSteps = durationSteps
        )
        VocalGridRows.setBlockStartStep(project, clip, startStep)
        project.vocalClips.add(clip)
        return clip
    }

    private fun render(session: RenderSession, seconds: Double): FloatArray {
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

    @Test
    fun pasteWhilePlayingSoundsAndPatternStays() {
        val project = song()
        block(project, 0, 0.0)
        val pattern = project.patterns[0]
        val fingerprint = MusicFingerprint.of(project)
        val session = RenderSession(
            project, mapOf("take.wav" to sine(2.0)))
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.seekStep(0.0)
        // Play the first second (steps 0-7), then paste the vocal
        // block to step 16 (2 s) while it is playing.
        render(session, 1.0)
        val vocalRow = pattern.channels.size
        val clipboard = GridClipboard.copy(
            project, pattern, GridSelection(vocalRow, vocalRow, 0, 15))
        val result = GridClipboard.paste(
            project, pattern, clipboard, vocalRow, 16)
        assertNull(result.problem)
        assertEquals(1, result.blocks)
        // Vocal paste never changes the music.
        assertEquals(fingerprint, MusicFingerprint.of(project))
        // The pasted block sounds when the playhead reaches it.
        val after = render(session, 3.0)
        val pastedWindow = after.copyOfRange(
            SAMPLE_RATE * 2, SAMPLE_RATE * 4) // 1-2 s into this chunk
        assertTrue("pasted block peak ${peakOf(pastedWindow)}",
            peakOf(pastedWindow) > 0.05f)
    }

    @Test
    fun vocalRecordStopAndRowWorkLeavePatternUnchanged() {
        val project = song()
        val fingerprint = MusicFingerprint.of(project)
        // A take lands on the chosen row at bar+step, like recording.
        val clip = block(project, 1, 20.0)
        clip.durationSteps = 24.0
        assertEquals(fingerprint, MusicFingerprint.of(project))
        // Stop Vocals on a playing session: vocals silent, music on.
        val session = RenderSession(
            project, mapOf("take.wav" to sine(3.0)))
        session.mode = PlayMode.PATTERN
        session.patternVocals = true
        session.seekStep(0.0)
        val withVocals = render(session, 2.0)
        session.stopVocalPlaybacks()
        session.vocalsOverride = false
        // Same window from the start, vocals stopped: only the
        // grid music remains, so it must be quieter than with vocals.
        session.seekStep(0.0)
        val musicOnly = render(session, 2.0)
        assertTrue(rmsOf(withVocals) > rmsOf(musicOnly))
        assertTrue(rmsOf(musicOnly) > 0.001) // grid keeps playing
        assertEquals(fingerprint, MusicFingerprint.of(project))
        // Row add/duplicate/remove + block moves: still no music change.
        val added = VocalGridRows.addVocalRow(project)
        VocalGridRows.moveBlock(project, clip, added.id, 32.0)
        VocalGridRows.duplicateVocalRow(project, added.id)
        VocalGridRows.removeVocalRow(project, project.vocalTracks[2].id)
        assertEquals(fingerprint, MusicFingerprint.of(project))
    }

    @Test
    fun chorusPasteSaveLoadExportStemsContainVocalRows() {
        val project = song()
        block(project, 0, 0.0)
        block(project, 1, 0.0, file = "harmony.wav")
        val pattern = project.patterns[0]
        val musicRows = pattern.channels.size
        // Copy the whole chorus and paste it at step 64 (bar 5).
        val clipboard = GridClipboard.copy(
            project, pattern, GridSelection(0, musicRows + 1, 0, 15))
        val result = GridClipboard.paste(project, pattern, clipboard, 0, 64)
        assertNull(result.problem)

        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(4, loaded.vocalClips.size)
        assertEquals(3, loaded.vocalTracks.size)

        val audio = mapOf(
            "take.wav" to sine(2.0), "harmony.wav" to sine(2.0, 330.0))
        // Full mix has the pasted chorus vocals in it.
        val mix = Engine.renderProject(loaded, audio)
        assertTrue(rmsOf(mix) > 0.001)
        // Each vocal row's own stem contains its blocks (both choruses).
        for (row in 0..1) {
            val stem = Engine.renderVocalTrackStem(
                loaded, loaded.vocalTracks[row].id, audio)
            assertTrue("row $row stem rms ${rmsOf(stem)}",
                rmsOf(stem) > 0.001)
            // Second chorus (step 64 = 8 s) is in the stem too.
            val at = 8 * SAMPLE_RATE * 2
            if (stem.size > at + SAMPLE_RATE * 2) {
                val window = stem.copyOfRange(at, at + SAMPLE_RATE * 2)
                assertTrue("row $row pasted chorus peak ${peakOf(window)}",
                    peakOf(window) > 0.03f)
            }
        }
        // The empty third row's stem is silent, not broken.
        val emptyStem = Engine.renderVocalTrackStem(
            loaded, loaded.vocalTracks[2].id, audio)
        assertTrue(peakOf(emptyStem) < 0.02f)
        // All-vocals stem contains every row.
        val vocalStem = Engine.renderVocalStem(loaded, audio)
        assertTrue(rmsOf(vocalStem) > 0.001)
    }

    @Test
    fun splitCopyPasteTrimInDifferentOrders() {
        val project = song()
        val pattern = project.patterns[0]
        val clip = block(project, 0, 0.0, durationSteps = 32.0)
        // Split at step 16, copy second half to row 2 at step 64,
        // trim it, then duplicate the row with its blocks.
        val second = VocalGridRows.splitBlock(project, clip, 16.0, 4.0)!!
        val copied = VocalGridRows.copyBlock(
            project, second, project.vocalTracks[1].id, 64.0)!!
        assertTrue(VocalGridRows.trimBlock(
            project, copied, copied.trimStartSec, copied.trimStartSec + 1.0, 4.0))
        assertEquals(8.0, copied.durationSteps, 0.001)
        val dupRow = VocalGridRows.duplicateVocalRow(
            project, project.vocalTracks[1].id, copyBlocks = true)!!
        assertEquals(1, VocalGridRows.blocksOnRow(project, dupRow.id).size)
        // Highlight everything vocal and cut it, then undo.
        val before = GridClipboard.snapshot(project)
        val vocalFirst = pattern.channels.size
        val vocalLast = GridClipboard.totalRows(project, pattern) - 1
        GridClipboard.cut(
            project, pattern, GridSelection(vocalFirst, vocalLast, 0, 127))
        assertTrue(project.vocalClips.isEmpty())
        assertTrue(GridClipboard.restore(project, before))
        assertEquals(4, project.vocalClips.size)
        // Save/load keeps split trims exact.
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val loadedSecond = loaded.vocalClips.first {
            VocalGridRows.blockStartStep(loaded, it) == 16.0
        }
        assertEquals(2.0, loadedSecond.trimStartSec, 0.001)
        assertEquals(16.0, loadedSecond.durationSteps, 0.0)
    }

    @Test
    fun manyMusicRowsPlusVocalRowsSelection() {
        val project = song()
        val pattern = project.patterns[0]
        // Grow to 30 music rows (uncapped) + 3 vocal rows.
        while (pattern.channels.size < 30) {
            com.bunny.darktonedawlite.engine.ChannelRows.addRow(
                project,
                com.bunny.darktonedawlite.engine.InstrumentId.BASS,
                currentPattern = pattern)
        }
        pattern.channels[29].notes.add(NoteEvent(0.0, 1.0, 38, 0.9f))
        block(project, 2, 0.0)
        // Highlight the last music row + all vocal rows, paste later.
        val sel = GridSelection(29, 32, 0, 15)
        val clipboard = GridClipboard.copy(project, pattern, sel)
        assertEquals(1, clipboard.notes.size)
        assertEquals(1, clipboard.blocks.size)
        val result = GridClipboard.paste(project, pattern, clipboard, 29, 32)
        assertNull(result.problem)
        assertTrue(pattern.channels[29].notes.any { it.startStep == 32.0 })
        assertEquals(2, project.vocalClips.size)
        // Save/load with 30 music rows + 3 vocal rows round-trips.
        val saved = ProjectIO.save(project)
        assertEquals(saved, ProjectIO.save(ProjectIO.load(saved)))
    }

    @Test
    fun removeVocalRowWhilePlayingKeepsMusic() {
        val project = song()
        block(project, 0, 0.0)
        block(project, 1, 0.0, file = "harmony.wav")
        val fingerprint = MusicFingerprint.of(project)
        val session = RenderSession(
            project,
            mapOf("take.wav" to sine(2.0), "harmony.wav" to sine(2.0, 330.0)))
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.seekStep(0.0)
        render(session, 0.5)
        // Remove row 2 (and its block) mid-play; music keeps going.
        val removed = VocalGridRows.removeVocalRow(
            project, project.vocalTracks[1].id)
        assertEquals(1, removed)
        assertEquals(2, project.vocalTracks.size)
        val after = render(session, 1.5)
        assertTrue(rmsOf(after) > 0.001)
        assertEquals(fingerprint, MusicFingerprint.of(project))
        // Adding rows back up to 3+ is always allowed.
        VocalGridRows.ensureDefaultRows(project)
        assertEquals(3, project.vocalTracks.size)
    }
}
