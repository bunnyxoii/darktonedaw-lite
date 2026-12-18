package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.GridClipboard
import com.bunny.darktonedawlite.engine.GridSelection
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.TouchSelect
import com.bunny.darktonedawlite.engine.VocalChain
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalGridRows
import com.bunny.darktonedawlite.engine.VocalPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v3.21 touch selection: Select blocks ON/OFF routing, two-finger
 * pan that never touches the highlight, edge auto-scroll (both
 * directions, speed by edge distance, clamped at the grid ends)
 * capturing a highlight far beyond the visible screen in one
 * held drag, and Select by numbers (squares/bars/rows, either way
 * round, clamped) feeding Copy/Cut/Paste/Duplicate/Delete exactly
 * like a dragged highlight.
 */
class TouchSelectTest {

    // ---- Mode routing ----

    @Test
    fun selectOffOneFingerIsNormalScrollAndEdit() {
        assertEquals(
            TouchSelect.Route.NORMAL,
            TouchSelect.route(selectMode = false, pointerCount = 1)
        )
    }

    @Test
    fun selectOnOneFingerHighlights() {
        assertEquals(
            TouchSelect.Route.SELECT,
            TouchSelect.route(selectMode = true, pointerCount = 1)
        )
    }

    @Test
    fun twoFingersAlwaysPanEvenWithSelectOn() {
        assertEquals(
            TouchSelect.Route.TWO_FINGER_PAN,
            TouchSelect.route(selectMode = true, pointerCount = 2)
        )
        assertEquals(
            TouchSelect.Route.TWO_FINGER_PAN,
            TouchSelect.route(selectMode = false, pointerCount = 2)
        )
        assertEquals(
            TouchSelect.Route.TWO_FINGER_PAN,
            TouchSelect.route(
                selectMode = true, pointerCount = 3,
                dragMode = true, pasteTapMode = true
            )
        )
    }

    @Test
    fun pasteTapModeOneFingerIsNotSelect() {
        assertEquals(
            TouchSelect.Route.NORMAL,
            TouchSelect.route(
                selectMode = true, pointerCount = 1,
                pasteTapMode = true
            )
        )
    }

    // ---- Two-finger pan maths ----

    @Test
    fun panPullsGridWithFingersAndClamps() {
        // Fingers drag right/down: grid follows, scroll goes back.
        val (x, y) = TouchSelect.panTarget(
            startScrollX = 500, startScrollY = 300,
            startMidX = 200f, startMidY = 200f,
            midX = 260f, midY = 170f,
            maxScrollX = 4000, maxScrollY = 2000
        )
        assertEquals(440, x)
        assertEquals(330, y)
        // Past the ends: clamped, never negative or beyond.
        val (x2, y2) = TouchSelect.panTarget(
            100, 100, 0f, 0f, 500f, -5000f, 4000, 2000
        )
        assertEquals(0, x2)
        assertEquals(2000, y2)
        val (x3, y3) = TouchSelect.panTarget(
            3900, 1900, 500f, 500f, 0f, 0f, 4000, 2000
        )
        assertEquals(4000, x3)
        assertEquals(2000, y3)
    }

    @Test
    fun panDoesNotAlterSelection() {
        // The view keeps the highlight untouched while panning;
        // the maths it uses has no selection input at all, and a
        // pan there-and-back returns the scroll exactly.
        val selection = GridSelection(1, 3, 4, 20)
        var scroll = 800 to 400
        scroll = TouchSelect.panTarget(
            scroll.first, scroll.second, 100f, 100f, 40f, 160f,
            4000, 2000
        )
        scroll = TouchSelect.panTarget(
            scroll.first, scroll.second, 40f, 160f, 100f, 100f,
            4000, 2000
        )
        assertEquals(800 to 400, scroll)
        assertEquals(GridSelection(1, 3, 4, 20), selection)
    }

    // ---- Edge auto-scroll ----

    private fun edge(fx: Float, fy: Float) = TouchSelect.edgeScroll(
        fx, fy,
        visibleLeft = 0f, visibleTop = 0f,
        visibleRight = 360f, visibleBottom = 640f,
        edgeZonePx = 80f, maxStepPx = 30f
    )

    @Test
    fun middleOfScreenDoesNotAutoScroll() {
        val e = edge(180f, 320f)
        assertEquals(0, e.dx)
        assertEquals(0, e.dy)
        assertTrue(e.isZero)
    }

    @Test
    fun eachEdgeScrollsItsOwnWay() {
        assertTrue(edge(355f, 320f).dx > 0)   // right edge -> later squares
        assertTrue(edge(5f, 320f).dx < 0)     // left edge -> earlier squares
        assertTrue(edge(180f, 635f).dy > 0)   // bottom -> lower rows
        assertTrue(edge(180f, 5f).dy < 0)     // top -> upper rows
        assertEquals(0, edge(355f, 320f).dy)
        assertEquals(0, edge(180f, 635f).dx)
    }

    @Test
    fun cornerScrollsBothWaysAtOnce() {
        val e = edge(358f, 638f)
        assertTrue(e.dx > 0)
        assertTrue(e.dy > 0)
        val e2 = edge(2f, 2f)
        assertTrue(e2.dx < 0)
        assertTrue(e2.dy < 0)
    }

    @Test
    fun nearerTheEdgeScrollsFaster() {
        val justInside = edge(290f, 320f).dx
        val nearer = edge(330f, 320f).dx
        val atEdge = edge(360f, 320f).dx
        val pastEdge = edge(500f, 320f).dx
        assertTrue(justInside > 0)
        assertTrue(nearer > justInside)
        assertTrue(atEdge > nearer)
        assertEquals(30, atEdge)       // capped at max step
        assertEquals(30, pastEdge)     // past the edge stays capped
        val slowUp = edge(180f, 60f).dy
        val fastUp = edge(180f, 0f).dy
        assertTrue(slowUp < 0)
        assertTrue(fastUp < slowUp)
        assertEquals(-30, fastUp)
    }

    @Test
    fun heldFingerCapturesFarBeyondVisibleScreen() {
        // One held drag: finger starts at square 3 (cell 60px),
        // screen shows 6 squares wide. Holding at the right edge
        // auto-scrolls tick after tick; the highlight must grow
        // across everything that scrolls past, way past the 6
        // squares first visible, and clamp at the last square.
        val cellPx = 60f
        val headerPx = 44f
        val shownSteps = 64
        val totalRows = 13
        var scrollX = 0
        val maxScrollX = shownSteps * 60 - 360
        val fingerScreenX = 355f
        val fingerScreenY = 200f
        val start = TouchSelect.cellClamped(
            2 * cellPx + 10f, headerPx + 10f,
            cellPx, headerPx, shownSteps, totalRows
        )!!
        var selection = GridSelection(
            start.first, start.first, start.second, start.second)
        var ticks = 0
        while (ticks < 500) {
            val fingerGridX = scrollX + fingerScreenX
            val e = TouchSelect.edgeScroll(
                fingerGridX, fingerScreenY,
                visibleLeft = scrollX.toFloat(), visibleTop = 0f,
                visibleRight = scrollX + 360f, visibleBottom = 640f,
                edgeZonePx = 80f, maxStepPx = 30f
            )
            if (e.isZero) break
            val next = TouchSelect.clampScroll(scrollX + e.dx, maxScrollX)
            if (next == scrollX) break
            scrollX = next
            val cell = TouchSelect.cellClamped(
                scrollX + fingerScreenX, fingerScreenY,
                cellPx, headerPx, shownSteps, totalRows
            )!!
            selection = GridSelection.between(
                start.first, start.second, cell.first, cell.second)
            ticks++
        }
        assertTrue("auto-scroll kept going", ticks > 20)
        assertEquals(maxScrollX, scrollX)
        assertEquals(2, selection.firstStep)
        assertEquals(shownSteps - 1, selection.lastStep)
        assertTrue(
            "captured far beyond the 6 visible squares",
            selection.stepCount > 50
        )
    }

    @Test
    fun heldFingerCapturesRowsBelowVisibleScreen() {
        // Same, downwards: many rows, finger held at bottom edge.
        val cellPx = 60f
        val headerPx = 44f
        val shownSteps = 64
        val totalRows = 40
        var scrollY = 0
        val maxScrollY = (44 + totalRows * 60) - 640
        val fingerScreenY = 635f
        val start = TouchSelect.cellClamped(
            10f, headerPx + 10f, cellPx, headerPx, shownSteps, totalRows
        )!!
        var selection = GridSelection(
            start.first, start.first, start.second, start.second)
        var ticks = 0
        while (ticks < 500) {
            val e = TouchSelect.edgeScroll(
                100f, scrollY + fingerScreenY,
                visibleLeft = 0f, visibleTop = scrollY.toFloat(),
                visibleRight = 360f, visibleBottom = scrollY + 640f,
                edgeZonePx = 80f, maxStepPx = 30f
            )
            if (e.isZero) break
            val next = TouchSelect.clampScroll(scrollY + e.dy, maxScrollY)
            if (next == scrollY) break
            scrollY = next
            val cell = TouchSelect.cellClamped(
                100f, scrollY + fingerScreenY,
                cellPx, headerPx, shownSteps, totalRows
            )!!
            selection = GridSelection.between(
                start.first, start.second, cell.first, cell.second)
            ticks++
        }
        assertEquals(maxScrollY, scrollY)
        assertEquals(0, selection.firstRow)
        assertEquals(totalRows - 1, selection.lastRow)
    }

    @Test
    fun cellClampedKeepsFingerPastEdgesOnGrid() {
        assertEquals(
            0 to 0,
            TouchSelect.cellClamped(-500f, -500f, 60f, 44f, 64, 13)
        )
        assertEquals(
            12 to 63,
            TouchSelect.cellClamped(99999f, 99999f, 60f, 44f, 64, 13)
        )
        assertNull(TouchSelect.cellClamped(0f, 0f, 60f, 44f, 0, 13))
    }

    // ---- Select by numbers ----

    @Test
    fun manualSquaresExactRange() {
        val r = TouchSelect.manualBySquares(
            "17", "32", "2", "4", totalRows = 13, shownSteps = 64
        )
        assertNull(r.problem)
        assertEquals(GridSelection(1, 3, 16, 31), r.selection)
    }

    @Test
    fun manualSquaresBlankRowsMeansAllRows() {
        val r = TouchSelect.manualBySquares(
            "1", "16", "", "", totalRows = 13, shownSteps = 64
        )
        assertEquals(GridSelection(0, 12, 0, 15), r.selection)
    }

    @Test
    fun manualReverseNumbersSwap() {
        val r = TouchSelect.manualBySquares(
            "32", "17", "4", "2", totalRows = 13, shownSteps = 64
        )
        assertEquals(GridSelection(1, 3, 16, 31), r.selection)
        val bars = TouchSelect.manualByBars(
            "4", "2", "", "", totalRows = 13, shownSteps = 64,
            stepsPerBar = 16
        )
        assertEquals(GridSelection(0, 12, 16, 63), bars.selection)
    }

    @Test
    fun manualBarsAreWholeBars() {
        val r = TouchSelect.manualByBars(
            "2", "3", "1", "1", totalRows = 13, shownSteps = 64,
            stepsPerBar = 16
        )
        // Bar 2 = squares 17-32, bar 3 = 33-48.
        assertEquals(GridSelection(0, 0, 16, 47), r.selection)
        val one = TouchSelect.manualByBars(
            "1", "1", "", "", 13, 64, 16
        )
        assertEquals(GridSelection(0, 12, 0, 15), one.selection)
    }

    @Test
    fun manualClampsToGridWithPlainNote() {
        val r = TouchSelect.manualBySquares(
            "-5", "999", "0", "999", totalRows = 13, shownSteps = 64
        )
        assertNull(r.problem)
        assertEquals(GridSelection(0, 12, 0, 63), r.selection)
        assertNotNull(r.note)
        val bars = TouchSelect.manualByBars(
            "1", "99", "", "", 13, 64, 16
        )
        assertEquals(GridSelection(0, 12, 0, 63), bars.selection)
        assertNotNull(bars.note)
    }

    @Test
    fun manualBadNumbersRefusePlainly() {
        assertNotNull(
            TouchSelect.manualBySquares("", "16", "", "", 13, 64).problem
        )
        assertNotNull(
            TouchSelect.manualBySquares("1", "", "", "", 13, 64).problem
        )
        assertNotNull(
            TouchSelect.manualBySquares("abc", "16", "", "", 13, 64).problem
        )
        assertNotNull(
            TouchSelect.manualByBars("", "2", "", "", 13, 64, 16).problem
        )
        assertNotNull(
            TouchSelect.manualBySquares("1", "16", "x", "", 13, 64).problem
        )
        assertNull(
            TouchSelect.manualBySquares("", "16", "", "", 13, 64).selection
        )
    }

    @Test
    fun manualSingleSquareSingleRow() {
        val r = TouchSelect.manualBySquares(
            "5", "5", "3", "3", totalRows = 13, shownSteps = 64
        )
        assertEquals(GridSelection(2, 2, 4, 4), r.selection)
        assertEquals(1, r.selection!!.stepCount)
        assertEquals(1, r.selection!!.rowCount)
    }

    // ---- Copy/paste/etc from manual and dragged highlights ----

    private fun song(): Pair<Project, Pattern> {
        val pattern = Pattern("Grid", 64)
        for (step in listOf(0, 4, 8, 12)) {
            pattern.channels[0].notes.add(
                NoteEvent(step.toDouble(), 1.0, 36, 0.8f))
        }
        pattern.channels[1].notes.add(NoteEvent(0.0, 1.0, 38, 0.8f))
        val project = Project(
            name = "Touch", bpm = 120.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0))
        )
        VocalGridRows.ensureDefaultRows(project)
        for (track in project.vocalTracks) {
            track.preset = VocalPreset.CLEAN
            track.params = VocalChain.paramsFor(VocalPreset.CLEAN)
                .apply { space = 0f }
        }
        return project to pattern
    }

    @Test
    fun copyPasteFromManualSelection() {
        val (project, pattern) = song()
        val totalRows = GridClipboard.totalRows(project, pattern)
        val manual = TouchSelect.manualBySquares(
            "1", "16", "1", "2", totalRows, 64
        ).selection!!
        val clipboard = GridClipboard.copy(project, pattern, manual)
        assertEquals(5, clipboard.notes.size)
        val result = GridClipboard.paste(
            project, pattern, clipboard, destRow = 0, destStep = 32)
        assertNull(result.problem)
        assertEquals(5, result.notes)
        assertTrue(
            pattern.channels[0].notes.any { it.startStep == 32.0 })
        assertTrue(
            pattern.channels[0].notes.any { it.startStep == 44.0 })
        assertTrue(
            pattern.channels[1].notes.any { it.startStep == 32.0 })
    }

    @Test
    fun manualAndDraggedSelectionCopyTheSame() {
        val (project, pattern) = song()
        val totalRows = GridClipboard.totalRows(project, pattern)
        val manual = TouchSelect.manualByBars(
            "1", "1", "1", "2", totalRows, 64, project.stepsPerBar
        ).selection!!
        val dragged = GridSelection.between(0, 0, 1, 15)
        assertEquals(dragged, manual)
        val a = GridClipboard.copy(project, pattern, manual)
        val b = GridClipboard.copy(project, pattern, dragged)
        assertEquals(b.notes.size, a.notes.size)
        assertEquals(b.describe(), a.describe())
    }

    @Test
    fun cutDuplicateDeleteFromManualSelection() {
        val (project, pattern) = song()
        val totalRows = GridClipboard.totalRows(project, pattern)
        val manual = TouchSelect.manualBySquares(
            "1", "16", "1", "1", totalRows, 64
        ).selection!!
        val dup = GridClipboard.duplicate(project, pattern, manual)
        assertNull(dup.problem)
        assertEquals(4, dup.notes)
        assertTrue(
            pattern.channels[0].notes.any { it.startStep == 16.0 })
        val cut = GridClipboard.cut(project, pattern, manual)
        assertEquals(4, cut.notes.size)
        assertTrue(
            pattern.channels[0].notes.none { it.startStep < 16.0 })
        val second = TouchSelect.manualBySquares(
            "17", "32", "1", "1", totalRows, 64
        ).selection!!
        val (notesRemoved, _) =
            GridClipboard.delete(project, pattern, second)
        assertEquals(4, notesRemoved)
        assertTrue(pattern.channels[0].notes.isEmpty())
    }

    @Test
    fun manualSelectionAcrossMusicAndVocalRowsCopiesBoth() {
        val (project, pattern) = song()
        val track = project.vocalTracks[0]
        val clip = VocalClip(
            "take.wav", 0, track.preset, 0.9f, track.params.copy(),
            trackId = track.id, durationSteps = 16.0
        )
        VocalGridRows.setBlockStartStep(project, clip, 0.0)
        project.vocalClips.add(clip)
        val totalRows = GridClipboard.totalRows(project, pattern)
        // All rows, squares 1-16: music notes + the vocal block.
        val manual = TouchSelect.manualBySquares(
            "1", "16", "", "", totalRows, 64
        ).selection!!
        val clipboard = GridClipboard.copy(project, pattern, manual)
        assertEquals(5, clipboard.notes.size)
        assertEquals(1, clipboard.blocks.size)
        val result = GridClipboard.paste(
            project, pattern, clipboard, destRow = 0, destStep = 32)
        assertNull(result.problem)
        assertEquals(1, result.blocks)
    }

    @Test
    fun mismatchRulesUnchangedForManualSelection() {
        val (project, pattern) = song()
        val totalRows = GridClipboard.totalRows(project, pattern)
        val manual = TouchSelect.manualBySquares(
            "1", "16", "1", "1", totalRows, 64
        ).selection!!
        val clipboard = GridClipboard.copy(project, pattern, manual)
        // Music notes onto a vocal row: refused plainly, as before.
        val vocalRow = pattern.channels.size
        val problem = GridClipboard.pasteProblem(
            project, pattern, clipboard, vocalRow)
        assertNotNull(problem)
        val result = GridClipboard.paste(
            project, pattern, clipboard, vocalRow, 32)
        assertNotNull(result.problem)
        assertEquals(0, result.notes)
    }

    @Test
    fun longDraggedSelectionCopiesWholeCapture() {
        // Highlight captured by auto-scroll far past the screen
        // (squares 1-64, all rows) copies everything in it.
        val (project, pattern) = song()
        for (step in listOf(16, 32, 48, 60)) {
            pattern.channels[0].notes.add(
                NoteEvent(step.toDouble(), 1.0, 36, 0.8f))
        }
        val totalRows = GridClipboard.totalRows(project, pattern)
        val captured = GridSelection.between(0, 0, totalRows - 1, 63)
        val clipboard = GridClipboard.copy(project, pattern, captured)
        assertEquals(9, clipboard.notes.size)
        assertEquals(64, clipboard.stepCount)
    }
}
