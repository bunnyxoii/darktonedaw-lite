package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.AutomationLane
import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.ChannelRows
import com.bunny.darktonedawlite.engine.Engine
import com.bunny.darktonedawlite.engine.InstrumentId
import com.bunny.darktonedawlite.engine.MAX_LOAD_CHANNELS_PER_PATTERN
import com.bunny.darktonedawlite.engine.MidiExport
import com.bunny.darktonedawlite.engine.MidiImport
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.ProjectIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.math.abs

/**
 * v2.3.4: channel rows are uncapped. Add/duplicate/remove as many
 * as you want; save/load/export keep every row; normalising only
 * pads, never truncates. The only bound is load-safety against a
 * damaged file claiming thousands of rows.
 */
class UncappedRowsTest {

    private fun projectWithRows(rows: Int, patterns: Int = 1): Project {
        val project = Project("Rows", 140.0)
        project.patterns.clear()
        repeat(patterns) { p ->
            project.patterns.add(Pattern("Pattern ${p + 1}", 32))
        }
        while (project.patterns[0].channels.size < rows) {
            ChannelRows.addRow(
                project, InstrumentId.BASS,
                currentPattern = project.patterns[0])
        }
        project.blocks.clear()
        project.blocks.add(Block(0, 0))
        return project
    }

    private fun noteEveryRow(project: Project) {
        for ((index, channel) in project.patterns[0].channels.withIndex()) {
            channel.name = "Row ${index + 1}"
            channel.notes.add(
                NoteEvent(0.0, 1.0, channel.instrument.defaultMidi, 0.8f))
            channel.notes.add(
                NoteEvent(4.0, 1.0, channel.instrument.defaultMidi, 0.8f))
        }
    }

    @Test
    fun addRowsToFortyAcrossEveryPattern() {
        val project = projectWithRows(10, patterns = 3)
        assertEquals(10, project.patterns[0].channels.size)
        var lastIndex = -1
        repeat(30) {
            lastIndex = ChannelRows.addRow(
                project, InstrumentId.LEAD,
                currentPattern = project.patterns[0])
        }
        assertEquals(39, lastIndex)
        for (pattern in project.patterns) {
            assertEquals(40, pattern.channels.size)
        }
    }

    @Test
    fun addRowsPastSixtyWithoutRefusing() {
        val project = projectWithRows(64)
        assertEquals(64, project.patterns[0].channels.size)
        // And still going: the 65th, 100th row add just the same.
        repeat(36) {
            ChannelRows.addRow(project, InstrumentId.PAD,
                currentPattern = project.patterns[0])
        }
        assertEquals(100, project.patterns[0].channels.size)
    }

    @Test
    fun removeRowsDownToOneAndLastRowStays() {
        val project = projectWithRows(40, patterns = 2)
        noteEveryRow(project)
        while (project.patterns[0].channels.size > 1) {
            assertTrue(ChannelRows.removeRow(project, 0))
        }
        assertEquals(1, project.patterns[0].channels.size)
        assertEquals(1, project.patterns[1].channels.size)
        // The last row cannot be removed.
        assertFalse(ChannelRows.removeRow(project, 0))
        assertEquals(1, project.patterns[0].channels.size)
    }

    @Test
    fun removeRowShiftsAutomationLanes() {
        val project = projectWithRows(40)
        project.automation.add(AutomationLane(5, "volume"))
        project.automation.add(AutomationLane(39, "tone"))
        assertTrue(ChannelRows.removeRow(project, 5))
        // Lane for the removed row is gone; the row-40 lane follows
        // its row down to index 38.
        assertEquals(1, project.automation.size)
        assertEquals(38, project.automation[0].channelIndex)
    }

    @Test
    fun duplicatePastTheOldCap() {
        val project = projectWithRows(24, patterns = 2)
        project.patterns[0].channels[3].notes.add(
            NoteEvent(0.0, 1.0, 36, 0.9f))
        var index = -1
        repeat(16) {
            index = ChannelRows.duplicateRow(
                project, 3, currentPattern = project.patterns[0])
        }
        assertEquals(39, index)
        assertEquals(40, project.patterns[0].channels.size)
        assertEquals(40, project.patterns[1].channels.size)
        // Duplicated notes land in the current pattern only.
        assertEquals(1, project.patterns[0].channels[39].notes.size)
        assertEquals(0, project.patterns[1].channels[39].notes.size)
    }

    @Test
    fun saveLoadFortyRowsRoundTripExact() {
        val project = projectWithRows(40, patterns = 2)
        noteEveryRow(project)
        val saved = ProjectIO.save(project)
        val loaded = ProjectIO.load(saved)
        assertEquals(40, loaded.patterns[0].channels.size)
        assertEquals(40, loaded.patterns[1].channels.size)
        assertEquals("Row 40", loaded.patterns[0].channels[39].name)
        assertEquals(2, loaded.patterns[0].channels[39].notes.size)
        assertEquals(saved, ProjectIO.save(loaded))
    }

    @Test
    fun loadNormalizationPadsButNeverTruncates() {
        val project = projectWithRows(40, patterns = 2)
        noteEveryRow(project)
        // Second pattern shrinks to 10 rows (e.g. an older pattern in
        // the same song): normalising pads it back to 40 empty rows
        // and leaves the 40-row pattern completely alone.
        while (project.patterns[1].channels.size > 10) {
            project.patterns[1].channels.removeAt(
                project.patterns[1].channels.size - 1)
        }
        val rowCount = ChannelRows.normalizeRows(project)
        assertEquals(40, rowCount)
        assertEquals(40, project.patterns[0].channels.size)
        assertEquals(40, project.patterns[1].channels.size)
        assertEquals(2, project.patterns[0].channels[39].notes.size)
        assertEquals(0, project.patterns[1].channels[39].notes.size)
        assertEquals("Row 40", project.patterns[1].channels[39].name)
    }

    @Test
    fun padLoopWithMoreRowsThanSong() {
        val project = projectWithRows(10)
        val loop = Pattern("Loop", 32)
        while (loop.channels.size < 40) {
            loop.channels.add(
                com.bunny.darktonedawlite.engine.Channel.defaultFor(
                    InstrumentId.BASS))
        }
        loop.channels[39].notes.add(NoteEvent(0.0, 1.0, 38, 0.9f))
        val rowCount = ChannelRows.padPatternToSongRows(project, loop)
        assertEquals(40, rowCount)
        assertEquals(40, project.patterns[0].channels.size)
        assertEquals(1, loop.channels[39].notes.size)
    }

    @Test
    fun oldTenRowProjectStillLoads() {
        val project = projectWithRows(10)
        noteEveryRow(project)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(10, loaded.patterns[0].channels.size)
        assertEquals(10, ChannelRows.normalizeRows(loaded))
    }

    @Test
    fun damagedFileClaimingThousandsOfRowsIsRefusedPlainly() {
        val oneChannel =
            "{\"instrument\": \"KICK\", \"notes\": []}"
        val channels = (0..MAX_LOAD_CHANNELS_PER_PATTERN)
            .joinToString(",") { oneChannel }
        val json = "{\"format\": \"darktonedaw-project\", \"version\": 3," +
            "\"name\": \"Fake\", \"bpm\": 140, \"patterns\": [" +
            "{\"name\": \"P\", \"lengthSteps\": 32, \"channels\": [" +
            channels + "]}], \"blocks\": []}"
        try {
            ProjectIO.load(json)
            fail("a file claiming ${MAX_LOAD_CHANNELS_PER_PATTERN + 1} " +
                "rows in one pattern must be refused")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("damaged"))
        }
    }

    @Test
    fun midiExportKeepsAllFortyRows() {
        val project = projectWithRows(40)
        noteEveryRow(project)
        val info = MidiExport.readInfo(MidiExport.exportSong(project))
        // Conductor + one track per row with notes.
        assertEquals(41, info.trackCount)
        assertEquals(80, info.noteOnCount)
        // And it loads back in: every note survives the round trip.
        val parsed = MidiImport.parse(MidiExport.exportSong(project))
        assertEquals(80, parsed.totalNotes)
    }

    @Test
    fun midiImportAddsRowsForInstrumentsNotInTheSong() {
        // A MIDI file whose tracks map to instruments the 10-row song
        // does not have yet: import adds rows instead of borrowing
        // the wrong row or dropping notes.
        val source = projectWithRows(40)
        noteEveryRow(source)
        val parsed = MidiImport.parse(MidiExport.exportSong(source))
        val target = projectWithRows(10)
        val mapping = parsed.tracks.associate { track ->
            track.index to MidiImport.suggestInstrument(track)
        }
        MidiImport.applyToProject(target, parsed, mapping)
        val totalNotes = target.patterns.sumOf { pattern ->
            pattern.channels.sumOf { it.notes.size }
        }
        assertTrue("imported notes kept: $totalNotes", totalNotes >= 80)
        // Every pattern padded to the same uncapped row count.
        val counts = target.patterns.map { it.channels.size }.toSet()
        assertEquals(1, counts.size)
        assertTrue(counts.first() >= 10)
    }

    @Test
    fun renderAndStemsBeyondTwentyFourRows() {
        val project = projectWithRows(40)
        noteEveryRow(project)
        val audio = Engine.renderProject(project)
        assertTrue(audio.isNotEmpty())
        assertTrue(audio.maxOf { abs(it) } > 0.01f)
        // One stem per row with notes, row 40 included.
        for (row in listOf(0, 23, 24, 39)) {
            val stem = Engine.renderStemByIndex(
                project, row, emptyMap(), emptyMap(), emptyMap())
            assertTrue("stem row ${row + 1}", stem.isNotEmpty())
            assertTrue("stem row ${row + 1} sounds",
                stem.maxOf { abs(it) } > 0.001f)
        }
    }

    @Test
    fun cpuWarningWarnsButNeverBlocks() {
        // Comfortable: no warning however many rows exist.
        assertNull(ChannelRows.cpuWarningText(100, 60, 40f))
        // Many rows playing + hard-working phone: plain warning.
        val warning = ChannelRows.cpuWarningText(64, 60, 72f)
        assertNotNull(warning)
        assertTrue(warning!!.contains("nothing is blocked"))
        val hard = ChannelRows.cpuWarningText(64, 60, 92f)
        assertNotNull(hard)
        assertTrue(hard!!.contains("60 rows playing"))
        // Playing-row count respects mute/solo/notes.
        val project = projectWithRows(40)
        noteEveryRow(project)
        assertEquals(40, ChannelRows.playingRowCount(project.patterns[0]))
        project.patterns[0].channels[0].mute = true
        assertEquals(39, ChannelRows.playingRowCount(project.patterns[0]))
        project.patterns[0].channels[1].solo = true
        assertEquals(1, ChannelRows.playingRowCount(project.patterns[0]))
    }
}
