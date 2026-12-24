package com.bunny.cryptwave

import com.bunny.cryptwave.engine.Block
import com.bunny.cryptwave.engine.Channel
import com.bunny.cryptwave.engine.Engine
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.MidiExport
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.PatternLengths
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.RecordMyKeys
import com.bunny.cryptwave.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * V3.5 grid length: new patterns are 32 steps by default, 16/32/64
 * are the choices, and songs saved with another length keep it
 * exactly. Looping, even (2-bar) sections, export and Record My
 * Keys all follow the pattern's real length.
 */
class PatternLengthTest {

    private fun kickPattern(name: String, lengthSteps: Int, vararg steps: Double): Pattern {
        val kick = Channel.defaultFor(InstrumentId.KICK)
        for (step in steps) {
            kick.notes.add(NoteEvent(step, 1.0, kick.instrument.defaultMidi, 0.95f))
        }
        return Pattern(name, lengthSteps, mutableListOf(kick))
    }

    private fun projectOf(vararg patterns: Pattern): Project {
        val project = Project("T", 120.0)
        project.patterns.clear()
        project.patterns.addAll(patterns)
        return project
    }

    @Test
    fun newPatternsDefaultTo32Steps() {
        assertEquals(32, PatternLengths.DEFAULT_STEPS)
        assertEquals(listOf(16, 32, 64), PatternLengths.CHOICES)
        assertEquals(32, Pattern().lengthSteps)
        assertEquals(2, Pattern().lengthBars)
    }

    @Test
    fun savedSongsKeepTheirLengthExactly() {
        // The new default never stretches an old song.
        assertEquals(16, PatternLengths.preserved(16))
        assertEquals(32, PatternLengths.preserved(32))
        assertEquals(64, PatternLengths.preserved(64))
        // Only out-of-range lengths are pulled into the grid range.
        assertEquals(16, PatternLengths.preserved(8))
        assertEquals(128, PatternLengths.preserved(128)) // Full whole-song preserved
        assertEquals(1, PatternLengths.bars(16))
        assertEquals(2, PatternLengths.bars(32))
        assertEquals(4, PatternLengths.bars(64))

        val project = projectOf(
            kickPattern("Old16", 16, 0.0),
            kickPattern("New32", 32, 20.0),
            kickPattern("Long64", 64, 60.0)
        )
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(listOf(16, 32, 64), loaded.patterns.map { it.lengthSteps })
        assertEquals(0.0, loaded.patterns[0].channels[0].notes[0].startStep, 0.0)
        assertEquals(20.0, loaded.patterns[1].channels[0].notes[0].startStep, 0.0)
        assertEquals(60.0, loaded.patterns[2].channels[0].notes[0].startStep, 0.0)
    }

    @Test
    fun noteInsideBoundariesAreExact() {
        assertTrue(PatternLengths.noteInside(0.0, 32))
        assertTrue(PatternLengths.noteInside(31.5, 32))
        assertFalse(PatternLengths.noteInside(32.0, 32))
        assertFalse(PatternLengths.noteInside(-0.5, 32))
        assertTrue(PatternLengths.noteInside(15.0, 16))
        assertFalse(PatternLengths.noteInside(16.0, 16))
    }

    @Test
    fun loopPlaysSecondBarOf32AndShrunkNotesStaySilentButKept() {
        // 32-step pattern, kick only in bar 2 (step 20): bar 1 of
        // the loop is silent, bar 2 sounds.
        val project = projectOf(kickPattern("P32", 32, 20.0))
        val audio = Engine.renderPatternLoop(project, 0, 2)
        val half = audio.size / 2
        assertTrue("bar 1 should be silent", rmsOf(audio.copyOfRange(0, half)) < 0.0001)
        assertTrue("bar 2 should sound", rmsOf(audio.copyOfRange(half, audio.size)) > 0.005)

        // Shrink to 16: the step-20 note is kept in the song but
        // does not sound (and does not leak into the next loop).
        project.patterns[0].lengthSteps = 16
        val shrunk = Engine.renderPatternLoop(project, 0, 2)
        assertTrue("shrunk pattern leaked", rmsOf(shrunk) < 0.0001)
        assertEquals(1, project.patterns[0].channels[0].notes.size)

        // Lengthen back: it sounds again, exactly where it was.
        project.patterns[0].lengthSteps = 32
        val back = Engine.renderPatternLoop(project, 0, 2)
        assertTrue(rmsOf(back.copyOfRange(half, back.size)) > 0.005)
    }

    @Test
    fun evenSectionsAndExportFollow32Steps() {
        val project = projectOf(kickPattern("P32", 32, 0.0, 20.0))
        // Two 2-bar sections on even bars: song is exactly 4 bars.
        project.blocks.add(Block(0, 0))
        project.blocks.add(Block(0, 2))
        assertEquals(4, project.songLengthBars())
        // 120 BPM: one step = 6000 samples at 48 kHz; song + 2 s tail.
        val audio = Engine.renderProject(project)
        assertEquals((4 * 16 * 6000 + 96000) * 2, audio.size)
        assertTrue(rmsOf(audio) > 0.005)

        // MIDI export carries both notes at 32 steps, only the
        // inside note after shrinking to 16 (note itself is kept).
        assertEquals(2, MidiExport.readInfo(MidiExport.exportPattern(project, 0)).noteOnCount)
        assertEquals(4, MidiExport.readInfo(MidiExport.exportSong(project)).noteOnCount)
        project.patterns[0].lengthSteps = 16
        assertEquals(1, MidiExport.readInfo(MidiExport.exportPattern(project, 0)).noteOnCount)
        assertEquals(2, project.patterns[0].channels[0].notes.size)
    }

    @Test
    fun recordMyKeysWrapsAt32Not16() {
        // 120 BPM: one step = 125 ms. 2125 ms = step 17.
        assertEquals(17.0, RecordMyKeys.stepAtElapsed(2125, 120.0, 32), 0.0)
        assertEquals(0.0, RecordMyKeys.stepAtElapsed(4000, 120.0, 32), 0.0)
        assertEquals(1.0, RecordMyKeys.stepAtPlayhead(33.0, 32), 0.0)
        assertEquals(31.5, RecordMyKeys.stepAtPlayhead(63.5, 32), 0.0)
        // A key held for 10 s is capped at the 32-step pattern.
        assertEquals(32.0, RecordMyKeys.heldSteps(10000, 120.0, 32), 0.0)
    }
}
