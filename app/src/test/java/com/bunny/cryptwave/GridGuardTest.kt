package com.bunny.cryptwave

import com.bunny.cryptwave.engine.Block
import com.bunny.cryptwave.engine.Channel
import com.bunny.cryptwave.engine.GridViewState
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.ProjectNormalize
import com.bunny.cryptwave.engine.VocalClip
import com.bunny.cryptwave.engine.VocalPreset
import com.bunny.cryptwave.engine.VocalTakeGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * V3.6 Bunny law: the grid pattern ONLY changes when she changes it
 * herself. Recording vocals (alone or over music), naming/saving a
 * take, switching tabs, rotating and restoring must return the
 * exact pattern/song/view she left — snapshot before, identical
 * after, except the new vocal track. Autosave round-trips exact.
 */
class GridGuardTest {

    /** A song with something to lose in every corner. */
    private fun richProject(): Project {
        val kick = Channel.defaultFor(InstrumentId.KICK)
        kick.notes.add(NoteEvent(0.0, 1.0, 36, 1.0f))
        kick.notes.add(NoteEvent(31.0, 1.0, 36, 0.7f))
        val bass = Channel.defaultFor(InstrumentId.BASS)
        bass.volume = 0.42f
        bass.notes.add(
            NoteEvent(
                17.0, 2.0, 38, 0.9f,
                blockPitch = 3.0, blockTone = 0.25f
            )
        )
        // Note past a shrunk length: kept, silent, never deleted.
        bass.notes.add(NoteEvent(40.0, 1.0, 41, 0.8f))
        val verse = Pattern("Verse Grid", 32, mutableListOf(kick, bass))
        val chorusKick = Channel.defaultFor(InstrumentId.KICK)
        chorusKick.notes.add(NoteEvent(4.0, 1.0, 36, 0.9f))
        val chorusBass = Channel.defaultFor(InstrumentId.BASS)
        val chorus = Pattern("Chorus", 16, mutableListOf(chorusKick, chorusBass))
        val project = Project("My Song", 137.0)
        project.patterns.clear()
        project.patterns.add(verse)
        project.patterns.add(chorus)
        project.blocks.add(Block(0, 0))
        project.blocks.add(Block(1, 2))
        project.blocks.add(Block(0, 4))
        project.musicMuted = true
        project.vocalsMuted = true
        project.swing = 0.12f
        project.vocalClips.add(
            VocalClip("old.wav", 1, VocalPreset.CLEAN, name = "Old Take")
        )
        return project
    }

    @Test
    fun vocalTakeAlonePreservesExactPatternAndSong() {
        val project = richProject()
        val view = GridViewState(
            patternIndex = 0, stepPage = 1,
            selectedChannelIndex = 1, modeSong = false
        )
        val before = VocalTakeGuard.canonicalSongSide(project)
        val guard = VocalTakeGuard.capture(project, view)
        // Alone take: no playback mutation at all, then the take is
        // added, named and saved.
        project.vocalClips.add(
            VocalClip("new.wav", 0, VocalPreset.CLEAN, name = "Take 2")
        )
        project.vocalClips.last().name = "Chorus Harmony"
        project.vocalClips.last().fileName = "Chorus Harmony.wav"
        val restored = guard.restoreAfterTake(project)
        assertEquals(view, restored)
        assertEquals(before, VocalTakeGuard.canonicalSongSide(project))
        assertTrue(guard.songSideUnchanged(project))
        assertEquals(2, project.vocalClips.size)
        assertTrue(project.musicMuted)
        assertTrue(project.vocalsMuted)
    }

    @Test
    fun vocalTakeOverMusicRestoresModeMutesAndGrid() {
        val project = richProject()
        // She is on the Verse grid, page 2, Pattern mode, both sides
        // muted by her own choice.
        val view = GridViewState(0, 1, 1, modeSong = false)
        val before = VocalTakeGuard.canonicalSongSide(project)
        val guard = VocalTakeGuard.capture(project, view)
        // Simulate the OLD buggy flow's mutations to prove the guard
        // puts her settings back: mode flipped to Song, both sides
        // unmuted for good. (V3.6 playback no longer does this at
        // all — force-audible is player-only — but the guard is the
        // belt to that braces.)
        var modeSongDuringTake = true
        project.musicMuted = false
        project.vocalsMuted = false
        assertTrue(modeSongDuringTake)
        project.vocalClips.add(
            VocalClip("over.wav", 2, VocalPreset.CLEAN, name = "Over Take")
        )
        val restored = guard.restoreAfterTake(project)
        modeSongDuringTake = restored.modeSong
        assertFalse(modeSongDuringTake)
        assertEquals(view, restored)
        assertEquals(before, VocalTakeGuard.canonicalSongSide(project))
        assertTrue(guard.songSideUnchanged(project))
        assertEquals("Verse Grid", project.patterns[restored.patternIndex].name)
        assertEquals(32, project.patterns[0].lengthSteps)
        assertEquals(16, project.patterns[1].lengthSteps)
    }

    @Test
    fun guardDetectsSongSideMutationDuringTake() {
        val project = richProject()
        val guard = VocalTakeGuard.capture(
            project, GridViewState(0, 0, 0, modeSong = false)
        )
        // If anything ever edits the pattern during a take again,
        // the guard must see it (this is the regression tripwire).
        project.patterns[0].channels[0].notes.clear()
        assertFalse(guard.songSideUnchanged(project))
    }

    @Test
    fun navigationNeverChangesGridOnlyManualSelectDoes() {
        val view = GridViewState(1, 1, 3, modeSong = true)
        // Tabs, rotation, dialogs, returning to the grid: identical.
        assertEquals(view, view.navigation())
        assertEquals(view, view.navigation().navigation())
        // Her tap on a pattern name: that pattern, first page,
        // everything else hers stays.
        val chosen = view.manualSelect(0, patternCount = 2)
        assertEquals(0, chosen.patternIndex)
        assertEquals(0, chosen.stepPage)
        assertEquals(3, chosen.selectedChannelIndex)
        assertEquals(true, chosen.modeSong)
        // Out-of-range manual picks clamp, never crash/reset.
        assertEquals(1, view.manualSelect(99, 2).patternIndex)
        // Step page clamps only past the pattern's real end.
        assertEquals(1, view.clampedToPattern(32).stepPage)
        assertEquals(0, view.clampedToPattern(16).stepPage)
    }

    @Test
    fun autosaveRoundTripIsExact() {
        val project = richProject()
        val saved = ProjectIO.save(project)
        val restored = ProjectIO.load(saved)
        // Save -> load -> save must be byte-identical: restoring an
        // autosave can never change the pattern/song.
        assertEquals(saved, ProjectIO.save(restored))
        assertEquals("Verse Grid", restored.patterns[0].name)
        assertEquals(32, restored.patterns[0].lengthSteps)
        assertEquals(16, restored.patterns[1].lengthSteps)
        assertEquals(2, restored.patterns[0].channels.size)
        assertEquals(
            listOf(0.0, 31.0),
            restored.patterns[0].channels[0].notes.map { it.startStep }
        )
        assertEquals(3, restored.blocks.size)
        assertTrue(restored.musicMuted)
        assertTrue(restored.vocalsMuted)
        assertEquals("Old Take", restored.vocalClips[0].name)
    }

    @Test
    fun normalizePreservesLengthsNotesAndIndex() {
        val project = richProject()
        val before = ProjectIO.save(project)
        val (patternIndex, channelIndex) = ProjectNormalize.normalize(
            project, currentPatternIndex = 1, selectedChannelIndex = 1
        )
        assertEquals(1, patternIndex)
        assertEquals(1, channelIndex)
        assertEquals(before, ProjectIO.save(project))
        // Out-of-range restore values clamp to the song, not to 0
        // unless the song really is that small.
        val (clampedPattern, clampedChannel) = ProjectNormalize.normalize(
            project, currentPatternIndex = 99, selectedChannelIndex = 99
        )
        assertEquals(1, clampedPattern)
        assertEquals(1, clampedChannel)
    }

    @Test
    fun normalizePadsRowsWithEmptyCopiesOnly() {
        val project = richProject()
        // Second pattern loses a row (old save): padding adds an
        // empty copy of the song's row, notes elsewhere untouched.
        project.patterns[1].channels.removeAt(1)
        val verseNotesBefore =
            project.patterns[0].channels.sumOf { it.notes.size }
        ProjectNormalize.normalize(project, 0, 0)
        assertEquals(2, project.patterns[1].channels.size)
        assertEquals(0, project.patterns[1].channels[1].notes.size)
        assertEquals(
            InstrumentId.BASS, project.patterns[1].channels[1].instrument
        )
        assertEquals(
            verseNotesBefore,
            project.patterns[0].channels.sumOf { it.notes.size }
        )
        assertEquals(16, project.patterns[1].lengthSteps)
    }
}
