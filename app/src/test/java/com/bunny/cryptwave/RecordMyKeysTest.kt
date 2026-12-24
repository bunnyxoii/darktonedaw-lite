package com.bunny.cryptwave

import com.bunny.cryptwave.engine.CapturedKey
import com.bunny.cryptwave.engine.Channel
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.QuantizeStrength
import com.bunny.cryptwave.engine.RecordMyKeys
import com.bunny.cryptwave.engine.RecordMyKeysMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Record My Keys, exact numbers: tempo timing when nothing is
 * playing, playhead timing when it is, light tidy by default with
 * Off as an option, Add on top vs Replace row in plain words, and
 * Undo Last Take putting everything back exactly.
 */
class RecordMyKeysTest {

    private fun projectWithRows(): Pair<Project, Pattern> {
        val bass = Channel.defaultFor(InstrumentId.BASS)
        val lead = Channel.defaultFor(InstrumentId.LEAD)
        val pattern = Pattern("P", 16, mutableListOf(bass, lead))
        val project = Project("T", 120.0)
        project.patterns.clear()
        project.patterns.add(pattern)
        return project to pattern
    }

    @Test
    fun tempoTimingWhenNothingPlayingExact() {
        // 120 BPM: one beat = 500 ms = 4 steps, one step = 125 ms.
        assertEquals(0.0, RecordMyKeys.stepsForElapsed(0, 120.0), 0.0)
        assertEquals(1.0, RecordMyKeys.stepsForElapsed(125, 120.0), 0.0)
        assertEquals(4.0, RecordMyKeys.stepsForElapsed(500, 120.0), 0.0)
        assertEquals(16.0, RecordMyKeys.stepsForElapsed(2000, 120.0), 0.0)
        // 60 BPM: one beat = 1000 ms = 4 steps.
        assertEquals(4.0, RecordMyKeys.stepsForElapsed(1000, 60.0), 0.0)
        // 140 BPM for a whole minute: 140 beats x 4 steps.
        assertEquals(560.0, RecordMyKeys.stepsForElapsed(60000, 140.0), 0.0)
        // Places wrap round the 16-step pattern.
        assertEquals(0.0, RecordMyKeys.stepAtElapsed(2000, 120.0, 16), 0.0)
        assertEquals(1.0, RecordMyKeys.stepAtElapsed(2125, 120.0, 16), 0.0)
        assertEquals(15.0, RecordMyKeys.stepAtElapsed(1875, 120.0, 16), 0.0)
        // A 64-step pattern wraps at 64, not 16.
        assertEquals(17.0, RecordMyKeys.stepAtElapsed(2125, 120.0, 64), 0.0)
    }

    @Test
    fun playheadTimingWhenPlayingExact() {
        assertEquals(0.0, RecordMyKeys.stepAtPlayhead(0.0, 16), 0.0)
        assertEquals(1.5, RecordMyKeys.stepAtPlayhead(17.5, 16), 0.0)
        assertEquals(15.5, RecordMyKeys.stepAtPlayhead(-0.5, 16), 0.0)
        assertEquals(0.25, RecordMyKeys.stepAtPlayhead(64.25, 64), 0.0)
    }

    @Test
    fun heldLengthExactAndClamped() {
        // A tap still gets a quarter step so it can be heard/seen.
        assertEquals(0.25, RecordMyKeys.heldSteps(0, 120.0, 16), 0.0)
        assertEquals(2.0, RecordMyKeys.heldSteps(250, 120.0, 16), 0.0)
        assertEquals(4.0, RecordMyKeys.heldSteps(500, 120.0, 16), 0.0)
        // Held longer than the pattern: capped at the pattern length.
        assertEquals(16.0, RecordMyKeys.heldSteps(10000, 120.0, 16), 0.0)
    }

    @Test
    fun rowPickerClampsToRealRows() {
        assertEquals(0, RecordMyKeys.clampRow(-3, 10))
        assertEquals(5, RecordMyKeys.clampRow(5, 10))
        assertEquals(9, RecordMyKeys.clampRow(99, 10))
        assertEquals(0, RecordMyKeys.clampRow(3, 0))
    }

    @Test
    fun lightTidyIsDefaultOffIsExact() {
        assertEquals(QuantizeStrength.LIGHT, RecordMyKeys.DEFAULT_QUANTIZE)
        val (project, pattern) = projectWithRows()
        val take = RecordMyKeys.applyTake(
            project, pattern,
            listOf(CapturedKey(0, 41, 0.9f, 2.4, 1.0)),
            RecordMyKeysMode.LAYER, RecordMyKeys.DEFAULT_QUANTIZE, "Take 1"
        )!!
        assertEquals(1, take.addedCount)
        // Light: halfway from 2.4 to the block at 2.
        assertEquals(2.2, pattern.channels[0].notes.single().startStep, 0.001)

        val (project2, pattern2) = projectWithRows()
        RecordMyKeys.applyTake(
            project2, pattern2,
            listOf(CapturedKey(0, 41, 0.9f, 2.4, 1.0)),
            RecordMyKeysMode.LAYER, QuantizeStrength.OFF, "Take 1"
        )
        // Off: exactly as played.
        assertEquals(2.4, pattern2.channels[0].notes.single().startStep, 0.0)

        val (project3, pattern3) = projectWithRows()
        RecordMyKeys.applyTake(
            project3, pattern3,
            listOf(CapturedKey(0, 41, 0.9f, 17.4, 1.0)),
            RecordMyKeysMode.LAYER, QuantizeStrength.LIGHT, "Take 1"
        )
        // Past the end wraps first (17.4 -> 1.4), then light tidy.
        assertEquals(1.2, pattern3.channels[0].notes.single().startStep, 0.001)
    }

    @Test
    fun addOnTopKeepsOldNotesUndoRemovesOnlyTake() {
        val (project, pattern) = projectWithRows()
        pattern.channels[0].notes.add(NoteEvent(0.0, 1.0, 36, 0.8f))
        val take = RecordMyKeys.applyTake(
            project, pattern,
            listOf(
                CapturedKey(0, 41, 0.9f, 4.0, 2.0),
                CapturedKey(0, 43, 0.7f, 8.0, 1.0)
            ),
            RecordMyKeysMode.LAYER, QuantizeStrength.OFF, "Take 1"
        )!!
        assertEquals(2, take.addedCount)
        assertEquals(3, pattern.channels[0].notes.size)
        assertTrue(pattern.channels[0].notes.any { it.midi == 36 && it.layerId == 0 })
        assertEquals(
            listOf(41, 43),
            pattern.channels[0].notes.filter { it.layerId == take.layerId }
                .map { it.midi }.sorted()
        )
        val removed = RecordMyKeys.undoTake(project, pattern, take)
        assertEquals(2, removed)
        assertEquals(1, pattern.channels[0].notes.size)
        assertEquals(36, pattern.channels[0].notes.single().midi)
        assertTrue(project.beatboxLayers.none { it.id == take.layerId })
    }

    @Test
    fun replaceRowOnlyPlayedRowsUndoPutsOldBackExact() {
        val (project, pattern) = projectWithRows()
        pattern.channels[0].notes.add(NoteEvent(0.0, 2.0, 36, 0.8f))
        pattern.channels[0].notes.add(NoteEvent(4.5, 1.0, 38, 0.6f))
        pattern.channels[1].notes.add(NoteEvent(0.0, 4.0, 65, 0.9f))
        val take = RecordMyKeys.applyTake(
            project, pattern,
            listOf(CapturedKey(0, 41, 0.95f, 1.0, 1.0)),
            RecordMyKeysMode.REPLACE, QuantizeStrength.OFF, "Take 1"
        )!!
        // Played row: only the take. Other row: untouched.
        assertEquals(listOf(41), pattern.channels[0].notes.map { it.midi })
        assertEquals(listOf(65), pattern.channels[1].notes.map { it.midi })

        RecordMyKeys.undoTake(project, pattern, take)
        val restored = pattern.channels[0].notes.sortedBy { it.startStep }
        assertEquals(2, restored.size)
        assertEquals(36, restored[0].midi)
        assertEquals(0.0, restored[0].startStep, 0.0)
        assertEquals(2.0, restored[0].lengthSteps, 0.0)
        assertEquals(0.8f, restored[0].velocity, 0.0f)
        assertEquals(38, restored[1].midi)
        assertEquals(4.5, restored[1].startStep, 0.0)
        assertEquals(listOf(65), pattern.channels[1].notes.map { it.midi })
        // Undoing the same take again changes nothing, no duplicates.
        RecordMyKeys.undoTake(project, pattern, take)
        assertEquals(2, pattern.channels[0].notes.size)
    }

    @Test
    fun emptyTakeChangesNothingEvenReplace() {
        val (project, pattern) = projectWithRows()
        pattern.channels[0].notes.add(NoteEvent(0.0, 1.0, 36, 0.8f))
        val take = RecordMyKeys.applyTake(
            project, pattern, emptyList(),
            RecordMyKeysMode.REPLACE, QuantizeStrength.LIGHT, "Take 1"
        )
        assertNull(take)
        assertEquals(1, pattern.channels[0].notes.size)
        assertTrue(project.beatboxLayers.isEmpty())
        // A take aimed at a row that does not exist is also a no-op.
        val bad = RecordMyKeys.applyTake(
            project, pattern,
            listOf(CapturedKey(99, 41, 0.9f, 0.0, 1.0)),
            RecordMyKeysMode.REPLACE, QuantizeStrength.LIGHT, "Take 2"
        )
        assertNull(bad)
        assertEquals(1, pattern.channels[0].notes.size)
        assertTrue(project.beatboxLayers.isEmpty())
    }

    @Test
    fun sameKeySameBlockTwiceKeepsLast() {
        val (project, pattern) = projectWithRows()
        val take = RecordMyKeys.applyTake(
            project, pattern,
            listOf(
                CapturedKey(0, 41, 0.5f, 4.1, 1.0),
                CapturedKey(0, 41, 0.95f, 4.2, 2.0),
                CapturedKey(0, 43, 0.9f, 4.2, 1.0)
            ),
            RecordMyKeysMode.LAYER, QuantizeStrength.OFF, "Take 1"
        )!!
        // Chord note 43 stays; 41 appears once, the last one played.
        assertEquals(2, take.addedCount)
        assertEquals(2, pattern.channels[0].notes.size)
        val kept = pattern.channels[0].notes.single { it.midi == 41 }
        assertEquals(0.95f, kept.velocity, 0.0f)
        assertEquals(4.2, kept.startStep, 0.0)
    }

    @Test
    fun plainWordsForLayerAndReplace() {
        assertEquals("Add on top", RecordMyKeysMode.LAYER.displayName)
        assertEquals("Replace row", RecordMyKeysMode.REPLACE.displayName)
        assertTrue(RecordMyKeysMode.LAYER.plainWords.contains("keep"))
        assertTrue(RecordMyKeysMode.REPLACE.plainWords.contains("old notes come out"))
    }
}
