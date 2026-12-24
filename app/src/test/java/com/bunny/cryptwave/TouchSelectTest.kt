package com.bunny.cryptwave

import com.bunny.cryptwave.engine.Block
import com.bunny.cryptwave.engine.Channel
import com.bunny.cryptwave.engine.GridClipboardEngine
import com.bunny.cryptwave.engine.GridSelection
import com.bunny.cryptwave.engine.ManualSelectUnit
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.TouchGesture
import com.bunny.cryptwave.engine.TouchSelect
import com.bunny.cryptwave.engine.VocalGridRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Touch selection (Bunny, Dec 18): highlighting must move the
 * screen with it. Select Mode ON = drag highlights, OFF = drag
 * scrolls; two fingers always pan; holding a highlight at a
 * screen edge auto-scrolls both directions, speed by edge
 * distance, and the selection extends across everything that
 * scrolls past — far beyond one screenful. Manual start/end
 * step/bar numbers select exactly. Copy/cut/paste work from
 * every method.
 */
class TouchSelectTest {

    private fun project(): Project {
        val project = Project("T", 120.0)
        project.patterns.clear()
        project.patterns.add(
            Pattern("Grid", 256, Channel.defaultChannels())
        )
        for (bar in 0 until 16) project.blocks.add(Block(0, bar))
        VocalGridRows.ensure(project)
        return project
    }

    // ---- Which gesture wins ----

    @Test
    fun selectOnOneFingerHighlightsOffScrolls() {
        assertEquals(
            TouchGesture.HIGHLIGHT,
            TouchSelect.gesture(selectMode = true, 1, draggingBlock = false)
        )
        assertEquals(
            TouchGesture.SCROLL_OR_TAP,
            TouchSelect.gesture(selectMode = false, 1, draggingBlock = false)
        )
    }

    @Test
    fun twoFingersAlwaysPanEvenMidHighlight() {
        assertEquals(
            TouchGesture.TWO_FINGER_PAN,
            TouchSelect.gesture(selectMode = true, 2, draggingBlock = false)
        )
        assertEquals(
            TouchGesture.TWO_FINGER_PAN,
            TouchSelect.gesture(selectMode = false, 2, draggingBlock = false)
        )
        assertEquals(
            TouchGesture.TWO_FINGER_PAN,
            TouchSelect.gesture(selectMode = true, 3, draggingBlock = true)
        )
        assertEquals(
            TouchGesture.DRAG_BLOCK,
            TouchSelect.gesture(selectMode = false, 1, draggingBlock = true)
        )
    }

    @Test
    fun twoFingerPanFollowsTheFingers() {
        // Fingers move right+down: content follows, scroll goes
        // left+up (negative). Fingers move left: scroll right.
        val delta = TouchSelect.panScrollDelta(500f, 500f, 560f, 530f)
        assertEquals(-60f, delta.first, 0.001f)
        assertEquals(-30f, delta.second, 0.001f)
        val back = TouchSelect.panScrollDelta(560f, 530f, 200f, 900f)
        assertEquals(360f, back.first, 0.001f)
        assertEquals(-370f, back.second, 0.001f)
        val still = TouchSelect.panScrollDelta(10f, 10f, 10f, 10f)
        assertEquals(0f, still.first, 0.001f)
        assertEquals(0f, still.second, 0.001f)
    }

    // ---- Edge auto-scroll: both directions, speed by distance ----

    @Test
    fun edgeVelocityZeroInTheMiddle() {
        // Visible 1000..2000, edge band 200.
        assertEquals(
            0f, TouchSelect.edgeVelocity(1500f, 1000f, 2000f, 200f, 30f),
            0.001f
        )
        assertEquals(
            0f, TouchSelect.edgeVelocity(1200f, 1000f, 2000f, 200f, 30f),
            0.001f
        )
        assertEquals(
            0f, TouchSelect.edgeVelocity(1800f, 1000f, 2000f, 200f, 30f),
            0.001f
        )
    }

    @Test
    fun edgeVelocityGrowsTowardEachEdge() {
        fun v(pos: Float) =
            TouchSelect.edgeVelocity(pos, 1000f, 2000f, 200f, 30f)
        // Right edge: gentle, then faster, then full speed at/past it.
        assertTrue(v(1850f) > 0f)
        assertTrue(v(1950f) > v(1850f))
        assertEquals(30f, v(2000f), 0.001f)
        assertEquals(30f, v(2400f), 0.001f)
        // Left edge mirrors it.
        assertTrue(v(1150f) < 0f)
        assertTrue(v(1050f) < v(1150f))
        assertEquals(-30f, v(1000f), 0.001f)
        assertEquals(-30f, v(600f), 0.001f)
        // Halfway into the band is half speed — proportional.
        assertEquals(15f, v(1900f), 0.001f)
        assertEquals(-15f, v(1100f), 0.001f)
    }

    @Test
    fun edgeVelocitySameMathUpDown() {
        // Vertical axis: visible rows 44..900 in grid coords.
        fun v(pos: Float) =
            TouchSelect.edgeVelocity(pos, 44f, 900f, 150f, 24f)
        assertEquals(0f, v(450f), 0.001f)
        assertTrue(v(850f) > 0f)          // toward bottom rows
        assertEquals(24f, v(900f), 0.001f)
        assertTrue(v(100f) < 0f)          // toward top rows
        assertEquals(-24f, v(44f), 0.001f)
    }

    // ---- Selection extends across the scrolled area ----

    @Test
    fun extendFarBeyondOneScreenful() {
        // Cell 60px, header 44. Anchor row 1 step 4 (on screen);
        // after auto-scrolling, the finger sits over step 400,
        // row 12 — many screenfuls away. Highlight covers it all.
        val sel = TouchSelect.extend(
            anchorRow = 1, anchorStep = 4,
            x = 400 * 60f + 30f, y = 44f + 12 * 60f + 30f,
            cellPx = 60f, headerPx = 44f,
            totalRows = 16, shownSteps = 1024
        )
        assertEquals(1, sel.firstRow)
        assertEquals(12, sel.lastRow)
        assertEquals(4, sel.firstStep)
        assertEquals(400, sel.lastStep)
        assertEquals(397, sel.widthSteps)
    }

    @Test
    fun extendBackwardsAndClampedToGrid() {
        // Drag up-left past the start: normalised and clamped.
        val sel = TouchSelect.extend(
            anchorRow = 5, anchorStep = 100,
            x = -500f, y = -500f,
            cellPx = 60f, headerPx = 44f,
            totalRows = 16, shownSteps = 256
        )
        assertEquals(0, sel.firstRow)
        assertEquals(5, sel.lastRow)
        assertEquals(0, sel.firstStep)
        assertEquals(100, sel.lastStep)
        // Drag past the far end: clamped to the last square/row.
        val far = TouchSelect.extend(
            anchorRow = 0, anchorStep = 0,
            x = 99999f, y = 99999f,
            cellPx = 60f, headerPx = 44f,
            totalRows = 16, shownSteps = 256
        )
        assertEquals(15, far.lastRow)
        assertEquals(255, far.lastStep)
    }

    @Test
    fun longSelectionBeyondScreenCopiesCutsPastesExact() {
        val project = project()
        val kick = project.patterns[0].channels[0]
        val snare = project.patterns[0].channels[1]
        // Notes spread over 200 steps — way past one screen.
        for (step in 0..196 step 4) {
            kick.notes.add(NoteEvent(step.toDouble(), 1.0, 36))
        }
        for (step in 2..198 step 8) {
            snare.notes.add(NoteEvent(step.toDouble(), 1.0, 38))
        }
        val music = project.patterns[0].channels.size
        val totalRows = music + project.vocalRows.size
        // One long highlight, anchor step 1 to step 200, all rows,
        // as an edge auto-scroll drag would grow it.
        val sel = TouchSelect.extend(
            anchorRow = 0, anchorStep = 0,
            x = 199 * 60f + 30f,
            y = 44f + (totalRows - 1) * 60f + 30f,
            cellPx = 60f, headerPx = 44f,
            totalRows = totalRows, shownSteps = 256
        )
        assertEquals(200, sel.widthSteps)
        val clipboard = GridClipboardEngine.capture(project, 0, sel)
        assertEquals(50, clipboard.rows[0].notes.size)
        assertEquals(25, clipboard.rows[1].notes.size)
        // Cut removes exactly those; paste at step 201 restores
        // them shifted by exactly 200.
        val cut = GridClipboardEngine.cut(project, 0, sel)
        assertEquals(75, cut.noteCount)
        assertTrue(kick.notes.isEmpty())
        assertTrue(snare.notes.isEmpty())
        assertNull(GridClipboardEngine.paste(project, 0, cut, 0, 200))
        assertEquals(
            (200..396 step 4).map { it.toDouble() },
            kick.notes.map { it.startStep }.sorted()
        )
        assertEquals(
            (202..398 step 8).map { it.toDouble() },
            snare.notes.map { it.startStep }.sorted()
        )
    }

    // ---- Manual numbers: exact, validated, clamped ----

    @Test
    fun manualStepsExactAllRows() {
        val result = TouchSelect.manual(
            "17", "32", ManualSelectUnit.STEPS,
            stepsPerBar = 16, totalRows = 13, shownSteps = 256
        )
        assertNotNull(result.selection)
        assertFalse(result.clamped)
        val sel = result.selection!!
        assertEquals(0, sel.firstRow)
        assertEquals(12, sel.lastRow)
        assertEquals(16, sel.firstStep)
        assertEquals(31, sel.lastStep)
        assertTrue(result.message.contains("steps 17–32"))
    }

    @Test
    fun manualBarsExact() {
        // Bars 2–3 at 16 steps/bar = steps 17–48 exactly.
        val result = TouchSelect.manual(
            "2", "3", ManualSelectUnit.BARS,
            stepsPerBar = 16, totalRows = 13, shownSteps = 256
        )
        val sel = result.selection!!
        assertEquals(16, sel.firstStep)
        assertEquals(47, sel.lastStep)
        assertTrue(result.message.contains("bars 2–3"))
        assertTrue(result.message.contains("steps 17–48"))
        // 12-step bars (3/4): bar 2 alone = steps 13–24.
        val waltz = TouchSelect.manual(
            "2", "2", ManualSelectUnit.BARS,
            stepsPerBar = 12, totalRows = 5, shownSteps = 64
        ).selection!!
        assertEquals(12, waltz.firstStep)
        assertEquals(23, waltz.lastStep)
    }

    @Test
    fun manualClampsInsideGridAndSaysSo() {
        val result = TouchSelect.manual(
            "0", "9999", ManualSelectUnit.STEPS,
            stepsPerBar = 16, totalRows = 13, shownSteps = 256
        )
        val sel = result.selection!!
        assertTrue(result.clamped)
        assertEquals(0, sel.firstStep)
        assertEquals(255, sel.lastStep)
        assertTrue(result.message.contains("kept inside the grid"))
        // Bars clamp to the last bar; partial last bar ends at
        // the last shown step, not past it.
        val bars = TouchSelect.manual(
            "1", "99", ManualSelectUnit.BARS,
            stepsPerBar = 16, totalRows = 13, shownSteps = 250
        )
        assertTrue(bars.clamped)
        assertEquals(249, bars.selection!!.lastStep)
    }

    @Test
    fun manualReversedNumbersStillExact() {
        val sel = TouchSelect.manual(
            "48", "17", ManualSelectUnit.STEPS,
            stepsPerBar = 16, totalRows = 13, shownSteps = 256
        ).selection!!
        assertEquals(16, sel.firstStep)
        assertEquals(47, sel.lastStep)
    }

    @Test
    fun manualBadInputChangesNothing() {
        for ((start, end) in listOf(
            "" to "32", "17" to "", "abc" to "32", "1.5" to "32",
            "  " to "  "
        )) {
            val result = TouchSelect.manual(
                start, end, ManualSelectUnit.STEPS,
                stepsPerBar = 16, totalRows = 13, shownSteps = 256
            )
            assertNull("'$start'..'$end'", result.selection)
            assertTrue(result.message.contains("Nothing was highlighted"))
        }
        // Spaces around good numbers are fine.
        assertNotNull(
            TouchSelect.manual(
                " 17 ", " 32 ", ManualSelectUnit.STEPS,
                stepsPerBar = 16, totalRows = 13, shownSteps = 256
            ).selection
        )
    }

    @Test
    fun manualSelectionCopyCutPasteWorks() {
        val project = project()
        val kick = project.patterns[0].channels[0]
        for (step in listOf(16, 20, 24, 28)) {
            kick.notes.add(NoteEvent(step.toDouble(), 1.0, 36))
        }
        kick.notes.add(NoteEvent(100.0, 1.0, 36)) // outside
        val totalRows = project.patterns[0].channels.size +
            project.vocalRows.size
        // Manual: bars 2–2 (steps 17–32), all rows.
        val sel = TouchSelect.manual(
            "2", "2", ManualSelectUnit.BARS,
            project.stepsPerBar, totalRows, shownSteps = 256
        ).selection!!
        val clipboard = GridClipboardEngine.cut(project, 0, sel)
        assertEquals(4, clipboard.noteCount)
        assertEquals(
            listOf(100.0), kick.notes.map { it.startStep }
        )
        // Paste at bar 9 start (step 129): exact landing.
        assertNull(GridClipboardEngine.paste(project, 0, clipboard, 0, 128))
        assertEquals(
            listOf(100.0, 128.0, 132.0, 136.0, 140.0),
            kick.notes.map { it.startStep }.sorted()
        )
    }

    @Test
    fun dragSelectionAndManualSelectionAgree() {
        // Dragging steps 17–32 all rows == typing steps 17–32.
        val totalRows = 13
        val dragged = GridSelection.of(0, 16, totalRows - 1, 31)
        val manual = TouchSelect.manual(
            "17", "32", ManualSelectUnit.STEPS,
            stepsPerBar = 16, totalRows = totalRows, shownSteps = 256
        ).selection!!
        assertEquals(dragged, manual)
    }
}
