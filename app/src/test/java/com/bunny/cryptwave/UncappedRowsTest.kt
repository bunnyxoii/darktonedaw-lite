package com.bunny.cryptwave

import com.bunny.cryptwave.engine.AutomationLane
import com.bunny.cryptwave.engine.Block
import com.bunny.cryptwave.engine.ChannelRows
import com.bunny.cryptwave.engine.Engine
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.LOAD_SAFETY_MAX_CHANNELS
import com.bunny.cryptwave.engine.MidiExport
import com.bunny.cryptwave.engine.MidiImport
import com.bunny.cryptwave.engine.MidiImportResult
import com.bunny.cryptwave.engine.MidiTrackImport
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.ProjectNormalize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * V3.13 Bunny order (Dec 16 2026): grid rows are UNCAPPED. The grid
 * starts at 10 rows; add / duplicate / remove as many as she wants.
 * The old 24-row cap must not truncate add, duplicate, import, load,
 * normalize, save/autosave or export. Only a corrupt-load safety bound
 * (LOAD_SAFETY_MAX_CHANNELS) remains, far past any real song.
 */
class UncappedRowsTest {

    private fun projectWithPatterns(count: Int = 2): Project {
        val project = Project("Rows", 140.0)
        project.patterns.clear()
        repeat(count) { project.patterns.add(Pattern("Pattern ${it + 1}")) }
        project.blocks.clear()
        project.blocks.add(Block(0, 0))
        return project
    }

    private fun growTo(project: Project, rows: Int) {
        val instruments = InstrumentId.values()
        var i = 0
        while (ChannelRows.rowCount(project) < rows) {
            ChannelRows.add(project, instruments[i % instruments.size])
            i++
        }
    }

    @Test
    fun addFortyRowsPastOldCap() {
        val project = projectWithPatterns()
        assertEquals(10, ChannelRows.rowCount(project)) // default grid
        growTo(project, 40)
        assertEquals(40, ChannelRows.rowCount(project))
        for (pattern in project.patterns) {
            assertEquals(40, pattern.channels.size)
        }
        // The 41st add still works and reports its own index.
        assertEquals(40, ChannelRows.add(project, InstrumentId.BASS))
        assertEquals(41, ChannelRows.rowCount(project))
    }

    @Test
    fun addSeventyRowsNoCap() {
        val project = projectWithPatterns(1)
        growTo(project, 70)
        assertEquals(70, project.patterns[0].channels.size)
    }

    @Test
    fun removeDownToOneRowAndLastRowRefused() {
        val project = projectWithPatterns()
        growTo(project, 40)
        project.patterns[0].channels[39].notes.add(NoteEvent(0.0, 1.0, 36, 0.9f))
        assertEquals(1, ChannelRows.noteCount(project, 39))
        while (ChannelRows.rowCount(project) > 1) {
            assertTrue(ChannelRows.remove(project, ChannelRows.rowCount(project) - 1))
        }
        assertEquals(1, ChannelRows.rowCount(project))
        for (pattern in project.patterns) assertEquals(1, pattern.channels.size)
        // The last row cannot be removed, and refusing changes nothing.
        assertFalse(ChannelRows.canRemove(project, 0))
        assertFalse(ChannelRows.remove(project, 0))
        assertEquals(1, ChannelRows.rowCount(project))
        // Out-of-range removal also changes nothing.
        assertFalse(ChannelRows.remove(project, 5))
        assertEquals(1, ChannelRows.rowCount(project))
    }

    @Test
    fun duplicatePastOldCap() {
        val project = projectWithPatterns()
        growTo(project, 24)
        project.patterns[0].channels[5].notes.add(NoteEvent(0.0, 1.0, 38, 0.9f))
        var lastIndex = -1
        repeat(16) { lastIndex = ChannelRows.duplicate(project, 5, 0) }
        assertEquals(40, ChannelRows.rowCount(project))
        assertEquals(39, lastIndex)
        // Notes copied in the current pattern only; other patterns get
        // the same sound empty, ready to fill.
        assertEquals(1, project.patterns[0].channels[39].notes.size)
        assertEquals(0, project.patterns[1].channels[39].notes.size)
        assertEquals(
            project.patterns[0].channels[5].instrument,
            project.patterns[0].channels[39].instrument
        )
        assertTrue(project.patterns[0].channels[39].displayName().contains("copy"))
    }

    @Test
    fun saveLoadFortyRowsNoTruncate() {
        val project = projectWithPatterns()
        growTo(project, 40)
        project.patterns[0].channels[39].name = "Row Forty"
        project.patterns[0].channels[39].volume = 0.33f
        project.patterns[0].channels[39].notes.add(NoteEvent(4.0, 2.0, 50, 0.8f))
        project.patterns[1].channels[25].notes.add(NoteEvent(8.0, 1.0, 45, 0.7f))
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(2, loaded.patterns.size)
        for (pattern in loaded.patterns) assertEquals(40, pattern.channels.size)
        assertEquals("Row Forty", loaded.patterns[0].channels[39].displayName())
        assertEquals(0.33f, loaded.patterns[0].channels[39].volume, 0.001f)
        assertEquals(1, loaded.patterns[0].channels[39].notes.size)
        assertEquals(50, loaded.patterns[0].channels[39].notes[0].midi)
        assertEquals(1, loaded.patterns[1].channels[25].notes.size)
    }

    @Test
    fun autosaveRoundTripAndNormalizeKeepFortyRowsAndSelection() {
        val project = projectWithPatterns()
        growTo(project, 40)
        project.patterns[0].channels[39].notes.add(NoteEvent(0.0, 1.0, 36, 1.0f))
        // Autosave is the same save/load the app restores from.
        val restored = ProjectIO.load(ProjectIO.save(project))
        val (patternIndex, channelIndex) =
            ProjectNormalize.normalize(restored, 0, 39)
        assertEquals(0, patternIndex)
        assertEquals(39, channelIndex) // selection past old cap kept
        for (pattern in restored.patterns) assertEquals(40, pattern.channels.size)
        assertEquals(1, restored.patterns[0].channels[39].notes.size)
    }

    @Test
    fun normalizePadsNarrowPatternToWidestNeverTruncatesWide() {
        val project = projectWithPatterns()
        growTo(project, 40)
        // A narrow pattern (e.g. an old loop) joins a 40-row song.
        project.patterns.add(Pattern("Narrow"))
        assertEquals(10, project.patterns[2].channels.size)
        ProjectNormalize.normalize(project, 0, 0)
        for (pattern in project.patterns) assertEquals(40, pattern.channels.size)
    }

    @Test
    fun oldProjectsStillLoad() {
        // A 10-row song and a 24-row song (the old maximum) load as-is.
        for (rows in listOf(10, 24)) {
            val project = projectWithPatterns(1)
            growTo(project, rows)
            project.patterns[0].channels[rows - 1].notes
                .add(NoteEvent(0.0, 1.0, 36, 0.9f))
            val loaded = ProjectIO.load(ProjectIO.save(project))
            assertEquals(rows, loaded.patterns[0].channels.size)
            assertEquals(1, loaded.patterns[0].channels[rows - 1].notes.size)
        }
    }

    @Test
    fun midiExportFortyRows() {
        val project = projectWithPatterns(1)
        growTo(project, 40)
        for (channel in project.patterns[0].channels) {
            channel.notes.add(
                NoteEvent(0.0, 1.0, channel.instrument.defaultMidi, 0.8f))
        }
        val info = MidiExport.readInfo(MidiExport.exportSong(project))
        // Conductor track + one track per row with notes: all 40 rows.
        assertEquals(41, info.trackCount)
        assertTrue("noteOns ${info.noteOnCount}", info.noteOnCount >= 40)
    }

    @Test
    fun renderSixtyRows() {
        val project = projectWithPatterns(1)
        growTo(project, 60)
        for ((index, channel) in project.patterns[0].channels.withIndex()) {
            channel.volume = 0.3f
            channel.notes.add(
                NoteEvent(
                    (index % 16).toDouble(), 1.0,
                    channel.instrument.defaultMidi, 0.7f
                )
            )
        }
        val start = System.nanoTime()
        val audio = Engine.renderProject(project)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        var peak = 0f
        for (sample in audio) {
            val a = kotlin.math.abs(sample)
            if (a > peak) peak = a
        }
        println("V3.13 60-row render ${elapsedMs}ms peak=$peak")
        assertTrue("peak $peak", peak > 0.01f)
        assertTrue("peak $peak", peak <= 1.2f)
    }

    @Test
    fun removeShiftsAutomationLanesWithTheirRows() {
        val project = projectWithPatterns(1)
        growTo(project, 12)
        project.automation.add(AutomationLane(5, "volume"))
        project.automation.add(AutomationLane(7, "tone"))
        assertTrue(ChannelRows.remove(project, 5))
        // Lane for the removed row is gone; the row-7 lane followed
        // its sound up to row 6.
        assertEquals(1, project.automation.size)
        assertEquals(6, project.automation[0].channelIndex)
        assertEquals("tone", project.automation[0].param)
    }

    @Test
    fun midiImportAddsRowForSoundWithNoRow() {
        val project = projectWithPatterns(1)
        growTo(project, 30) // already past the old cap
        val missing = InstrumentId.values().first { inst ->
            project.patterns[0].channels.none { it.instrument == inst }
        }
        val track = MidiTrackImport(
            index = 0, name = "Imported", channel = 0, program = -1,
            notes = listOf(NoteEvent(0.0, 1.0, 60, 0.9f)),
            isDrums = false
        )
        val result = MidiImportResult(1, 140.0, 0, listOf(track), 16.0, emptyList())
        MidiImport.applyToProject(
            project, result, mapOf(0 to missing),
            destination = MidiImport.Destination.CURRENT_PATTERN
        )
        // A new row was added for the imported sound; its note is on it,
        // not squeezed onto another row.
        assertEquals(31, ChannelRows.rowCount(project))
        val row = project.patterns[0].channels.first { it.instrument == missing }
        assertEquals(1, row.notes.size)
    }

    @Test
    fun corruptLoadSafetyBoundIsFarPastRealSongs() {
        // The only bound left, load-only, and nowhere near a real song.
        assertTrue(LOAD_SAFETY_MAX_CHANNELS >= 1000)
    }
}
