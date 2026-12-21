package com.bunny.darktonedawlite.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ScrollView
import com.bunny.darktonedawlite.engine.GridDrag
import com.bunny.darktonedawlite.engine.HeldTone
import com.bunny.darktonedawlite.engine.GridSelection
import com.bunny.darktonedawlite.engine.TouchSelect
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.StepInputMode
import com.bunny.darktonedawlite.engine.StepInputState
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalGridRows
import com.bunny.darktonedawlite.engine.AudioClip
import com.bunny.darktonedawlite.engine.SampleRows
import kotlin.math.floor

/**
 * The step grid, drawn on canvas so it can be LONG ENOUGH FOR A
 * WHOLE 3-MINUTE SONG (thousands of squares) without thousands of
 * buttons eating a low-end phone. Only the squares on screen are
 * drawn. Every step is numbered the whole way across the top.
 *
 * Full-size always: [shownSteps] squares (at least 64; Full = the
 * whole-song length). Squares past the 16/32/64 start-over point
 * are dimmed but tappable; the start-over point is marked red.
 * Tap a square = note on/off, hold = adjust that block only.
 * Sideways scrolling is the parent HorizontalScrollView's job.
 *
 * Rows are uncapped (v2.3.4), so drawing only ever touches the
 * rows and steps inside the clip bounds: 60+ rows cost the same
 * per frame as 10, because off-screen rows are never scanned.
 *
 * Vocal rows (v2.3.5) are drawn IN this same canvas under the
 * music rows, same squares, same columns: each vocal block spans
 * the squares it lasts and shows its name. Highlight mode drags a
 * rectangle over music and vocal rows together; paste mode takes
 * the next tap as "paste here". Outside those modes taps work
 * exactly as before (note on/off, block tap, hold to adjust).
 *
 * Touch (v3.21): "Select blocks" ON = one finger highlights, and
 * holding that finger near any screen edge auto-scrolls the grid
 * that way (both ways at once, faster nearer the edge) while the
 * highlight keeps growing across everything that scrolls past,
 * so one drag can capture as much of the whole grid as wanted.
 * Two fingers ALWAYS pan/scroll the screen, even with Select on,
 * and never change the highlight. Select OFF = one finger
 * scrolls and taps edit, exactly as before. The rules live in
 * [TouchSelect]; this view feeds it finger positions.
 */
class StepGridView(context: Context) : View(context) {

    var pattern: Pattern? = null
    var shownSteps: Int = 64
    var selectedRow: Int = 0
    var playheadColumn: Int = -1
    var stepInputOn: Boolean = false
    var stepInput: StepInputState? = null

    var onToggle: ((row: Int, step: Int) -> Unit)? = null
    var onLongPress: ((row: Int, step: Int) -> Unit)? = null

    // ---- Vocal rows on the grid (v2.3.5) ----
    /** The song, for vocal rows/blocks under the music rows. */
    var project: Project? = null
    /** Recording lengths by file name, seconds (block widths). */
    var vocalAudioSeconds: Map<String, Double> = emptyMap()
    /** Unified row of the chosen vocal row, or -1. */
    var selectedVocalRow: Int = -1
    /** The tapped vocal block, drawn with a bright outline. */
    var selectedBlock: VocalClip? = null
    /** Loop Region (v2.3.6): steps [start, end) replay; -1 = off. */
    var loopRegionStart: Int = -1
    var loopRegionEnd: Int = -1
    var onVocalBlockTap: ((clip: VocalClip, row: Int, step: Int) -> Unit)? = null
    var onVocalEmptyTap: ((row: Int, step: Int) -> Unit)? = null
    // ---- Sample rows under the vocal rows (3.31) ----
    var selectedSampleBlock: AudioClip? = null
    var onSampleBlockTap: ((clip: AudioClip, row: Int, step: Int) -> Unit)? = null
    var onSampleEmptyTap: ((row: Int, step: Int) -> Unit)? = null

    // ---- Highlight / copy / paste (v2.3.5) ----
    /** Dragging a finger highlights a rectangle instead of tapping. */
    var selectMode: Boolean = false
    /** Next tap chooses where Paste lands. */
    var pasteTapMode: Boolean = false
    var selection: GridSelection? = null
    var onSelectionChanged: ((GridSelection) -> Unit)? = null
    var onPasteTap: ((row: Int, step: Int) -> Unit)? = null

    private var dragStartRow = -1
    private var dragStartStep = -1

    // ---- Touch: edge auto-scroll + two-finger pan (v3.21) ----
    /** One finger is down highlighting right now. */
    private var selecting = false
    /** Highlighting finger, screen coordinates (survives scrolling). */
    private var selectRawX = 0f
    private var selectRawY = 0f
    private val autoScrollHandler = Handler(Looper.getMainLooper())
    private var autoScrollRunning = false
    private val autoScrollTick = object : Runnable {
        override fun run() {
            autoScrollRunning = false
            if (!selecting) return
            if (autoScrollOnce()) {
                autoScrollRunning = true
                autoScrollHandler.postDelayed(this, 30L)
            }
        }
    }
    /** Two fingers are panning the screen right now. */
    private var panning = false
    /** A pan happened; swallow touches until every finger lifts. */
    private var panSuppress = false
    private var panStartMidX = 0f
    private var panStartMidY = 0f
    private var panStartScrollX = 0
    private var panStartScrollY = 0

    // ---- Drag-and-drop blocks (v2.3.6) ----
    /** Drag mode: touching a block/note/selection grabs it. */
    var dragMode: Boolean = false
    /** Drop a duplicate instead of moving the original. */
    var dragCopyMode: Boolean = false
    var onDragStatus: ((String) -> Unit)? = null
    var onVocalDrop: ((clip: VocalClip, target: GridDrag.VocalTarget,
        copy: Boolean) -> Unit)? = null
    var onNoteDrop: ((fromRow: Int, note: NoteEvent,
        target: GridDrag.NoteTarget, copy: Boolean) -> Unit)? = null
    var onSelectionDrop: ((selection: GridSelection, destRow: Int,
        destStep: Int, copy: Boolean) -> Unit)? = null

    private var dragClip: VocalClip? = null
    private var dragNote: NoteEvent? = null
    private var dragNoteFromRow = -1
    private var dragSel: GridSelection? = null
    private var dragGrabOffset = 0
    private var dragGrabRowOffset = 0
    private var dragFingerRow = -1
    private var dragFingerStep = -1
    private val dragging: Boolean
        get() = dragClip != null || dragNote != null || dragSel != null

    /** Music rows + vocal rows + sample rows. */
    fun totalRows(): Int =
        (pattern?.channels?.size ?: 0) + (project?.vocalTracks?.size ?: 0) +
            (project?.sampleTracks?.size ?: 0)

    private val density = resources.displayMetrics.density
    private fun dp(v: Int): Float = v * density

    /** Square pitch: 56dp square + 4dp gap, same as the old buttons. */
    val cellPx: Float get() = dp(60)
    val headerPx: Float get() = dp(44)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2)
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val rect = RectF()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val rows = totalRows()
        setMeasuredDimension(
            (shownSteps * cellPx).toInt(),
            (headerPx + rows * cellPx).toInt()
        )
    }

    private fun cellAt(x: Float, y: Float): Pair<Int, Int>? {
        val rows = totalRows()
        if (rows == 0) return null
        if (y < headerPx) return null
        val step = floor((x / cellPx).toDouble()).toInt()
        val row = floor(((y - headerPx) / cellPx).toDouble()).toInt()
        if (step !in 0 until shownSteps || row !in 0 until rows) return null
        return row to step
    }

    private val gestures = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                if (panning || panSuppress) return false
                val cell = cellAt(e.x, e.y) ?: return false
                tapCell(cell.first, cell.second)
                return true
            }
            override fun onLongPress(e: MotionEvent) {
                if (panning || panSuppress) return
                if (selectMode || pasteTapMode) return
                val cell = cellAt(e.x, e.y) ?: return
                val musicRows = pattern?.channels?.size ?: 0
                if (cell.first < musicRows) {
                    onLongPress?.invoke(cell.first, cell.second)
                } else if (!startDragAt(cell.first, cell.second)) {
                    tapCell(cell.first, cell.second)
                }
            }
        }
    )

    /** A tap on a unified row: paste point, vocal block, or note. */
    private fun tapCell(row: Int, step: Int) {
        if (pasteTapMode) {
            onPasteTap?.invoke(row, step)
            return
        }
        if (selectMode) {
            selection = GridSelection(row, row, step, step)
            onSelectionChanged?.invoke(selection!!)
            invalidate()
            return
        }
        val musicRows = pattern?.channels?.size ?: 0
        if (row < musicRows) {
            onToggle?.invoke(row, step)
            return
        }
        val proj = project ?: return
        val vocalCount = proj.vocalTracks.size
        if (row >= musicRows + vocalCount) {
            val sTrack = proj.sampleTracks.getOrNull(
                row - musicRows - vocalCount) ?: return
            val sClip = SampleRows.blocksOnRow(proj, sTrack.id).firstOrNull {
                val start = SampleRows.blockStartStep(proj, it)
                val dur = SampleRows.blockDurationSteps(proj, it)
                step.toDouble() >= floor(start) && step.toDouble() < start + dur
            }
            if (sClip != null) onSampleBlockTap?.invoke(sClip, row, step)
            else onSampleEmptyTap?.invoke(row, step)
            return
        }
        val track = proj.vocalTracks.getOrNull(row - musicRows) ?: return
        val clip = VocalGridRows.blocksOnRow(proj, track.id).firstOrNull {
            val start = VocalGridRows.blockStartStep(proj, it)
            val dur = VocalGridRows.blockDurationSteps(
                proj, it, vocalAudioSeconds[it.fileName] ?: 0.0)
            step.toDouble() >= floor(start) && step.toDouble() < start + dur
        }
        if (clip != null) onVocalBlockTap?.invoke(clip, row, step)
        else onVocalEmptyTap?.invoke(row, step)
    }


    /** Vocal block under a unified cell, or null. */
    private fun vocalBlockAt(row: Int, step: Int): VocalClip? {
        val proj = project ?: return null
        val musicRows = pattern?.channels?.size ?: 0
        val track = proj.vocalTracks.getOrNull(row - musicRows)
            ?: return null
        return VocalGridRows.blocksOnRow(proj, track.id).firstOrNull {
            val start = VocalGridRows.blockStartStep(proj, it)
            val dur = VocalGridRows.blockDurationSteps(
                proj, it, vocalAudioSeconds[it.fileName] ?: 0.0)
            step.toDouble() >= floor(start) && step.toDouble() < start + dur
        }
    }

    /**
     * Grab whatever is under the finger for dragging: a
     * highlighted selection first, then a vocal block, then a
     * music note. Returns false when there is nothing to grab.
     * While dragging, parents must not scroll the grid away.
     */
    private fun startDragAt(row: Int, step: Int): Boolean {
        val pat = pattern ?: return false
        val proj = project
        val sel = selection
        if (sel != null && row in sel.firstRow..sel.lastRow &&
            step in sel.firstStep..sel.lastStep) {
            dragSel = sel
            dragGrabOffset = step - sel.firstStep
            dragGrabRowOffset = row - sel.firstRow
        } else if (row >= pat.channels.size) {
            val clip = vocalBlockAt(row, step) ?: return false
            dragClip = clip
            selectedBlock = clip
            dragGrabOffset = step - floor(
                VocalGridRows.blockStartStep(proj!!, clip)).toInt()
            dragGrabRowOffset = 0
        } else {
            val note = pat.channels[row].notes.firstOrNull {
                floor(it.startStep).toInt() == step
            } ?: HeldTone.covering(pat.channels[row], step)
                ?: return false
            dragNote = note
            dragNoteFromRow = row
            dragGrabOffset = step - floor(note.startStep).toInt()
            dragGrabRowOffset = 0
        }
        dragFingerRow = row
        dragFingerStep = step
        parent?.requestDisallowInterceptTouchEvent(true)
        performHapticFeedback(
            android.view.HapticFeedbackConstants.LONG_PRESS)
        updateDragStatus()
        invalidate()
        return true
    }

    private fun vocalTargetNow(): GridDrag.VocalTarget? {
        val proj = project ?: return null
        val pat = pattern ?: return null
        val clip = dragClip ?: return null
        return GridDrag.vocalTarget(
            proj, pat, clip, dragGrabOffset,
            dragFingerRow, dragFingerStep,
            vocalAudioSeconds[clip.fileName] ?: 0.0, dragCopyMode)
    }

    private fun updateDragStatus() {
        val proj = project
        val pat = pattern
        val text = when {
            dragClip != null && proj != null -> {
                val target = vocalTargetNow()
                if (target == null) "" else
                    GridDrag.vocalTargetText(proj, target, dragCopyMode) +
                        " Let go to drop."
            }
            dragNote != null && pat != null && proj != null -> {
                val target = GridDrag.noteTarget(
                    proj, pat, dragFingerRow, dragFingerStep - dragGrabOffset)
                if (target.valid) {
                    (if (dragCopyMode) "Copy note to " else "Move note to ") +
                        "row ${target.row + 1}, square ${target.step + 1}. " +
                        "Let go to drop."
                } else target.problem ?: ""
            }
            dragSel != null ->
                (if (dragCopyMode) "Copy highlighted squares to "
                 else "Move highlighted squares to ") +
                    "row ${dragFingerRow - dragGrabRowOffset + 1}, " +
                    "square ${maxOf(0, dragFingerStep - dragGrabOffset) + 1}. " +
                    "Let go to drop."
            else -> ""
        }
        if (text.isNotEmpty()) onDragStatus?.invoke(text)
    }

    private fun finishDrag(drop: Boolean) {
        val proj = project
        val pat = pattern
        if (drop && proj != null && pat != null) {
            when {
                dragClip != null -> vocalTargetNow()?.let {
                    onVocalDrop?.invoke(dragClip!!, it, dragCopyMode)
                }
                dragNote != null -> onNoteDrop?.invoke(
                    dragNoteFromRow, dragNote!!,
                    GridDrag.noteTarget(
                        proj, pat, dragFingerRow,
                        dragFingerStep - dragGrabOffset),
                    dragCopyMode)
                dragSel != null -> onSelectionDrop?.invoke(
                    dragSel!!,
                    dragFingerRow - dragGrabRowOffset,
                    maxOf(0, dragFingerStep - dragGrabOffset),
                    dragCopyMode)
            }
        } else if (!drop) {
            onDragStatus?.invoke("Drag cancelled. Nothing moved.")
        }
        dragClip = null
        dragNote = null
        dragNoteFromRow = -1
        dragSel = null
        parent?.requestDisallowInterceptTouchEvent(false)
        invalidate()
    }

    // ---- Touch helpers: ancestors, pan, edge auto-scroll (v3.21) ----

    private fun horizontalScroller(): HorizontalScrollView? {
        var node = parent
        while (node != null) {
            if (node is HorizontalScrollView) return node
            node = (node as? View)?.parent
        }
        return null
    }

    private fun verticalScroller(): ScrollView? {
        var node = parent
        while (node != null) {
            if (node is ScrollView) return node
            node = (node as? View)?.parent
        }
        return null
    }

    private fun maxScrollX(scroller: HorizontalScrollView): Int {
        val child = scroller.getChildAt(0) ?: return 0
        return (child.width - scroller.width +
            scroller.paddingLeft + scroller.paddingRight).coerceAtLeast(0)
    }

    private fun maxScrollY(scroller: ScrollView): Int {
        val child = scroller.getChildAt(0) ?: return 0
        return (child.height - scroller.height +
            scroller.paddingTop + scroller.paddingBottom).coerceAtLeast(0)
    }

    /** Finger midpoint in screen coordinates, skipping one pointer. */
    private fun pointerMidpoint(
        event: MotionEvent, skipIndex: Int = -1
    ): Pair<Float, Float> {
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        var sumX = 0f
        var sumY = 0f
        var count = 0
        for (i in 0 until event.pointerCount) {
            if (i == skipIndex) continue
            sumX += event.getX(i) + loc[0]
            sumY += event.getY(i) + loc[1]
            count++
        }
        if (count == 0) return selectRawX to selectRawY
        return (sumX / count) to (sumY / count)
    }

    /**
     * Two fingers down: pan the screen. Whatever one finger was
     * doing (highlighting, dragging a block) stops where it is —
     * the highlight is NOT created or changed by panning.
     */
    private fun startPan(event: MotionEvent) {
        stopAutoScroll()
        selecting = false
        if (dragging) finishDrag(drop = false)
        panning = true
        panSuppress = true
        val mid = pointerMidpoint(event)
        panStartMidX = mid.first
        panStartMidY = mid.second
        panStartScrollX = horizontalScroller()?.scrollX ?: 0
        panStartScrollY = verticalScroller()?.scrollY ?: 0
        parent?.requestDisallowInterceptTouchEvent(true)
        onDragStatus?.invoke(
            "Two fingers: moving the screen. Your highlight " +
                "stays exactly as it is.")
    }

    private fun movePan(event: MotionEvent) {
        val mid = pointerMidpoint(event)
        val h = horizontalScroller()
        val v = verticalScroller()
        val target = TouchSelect.panTarget(
            panStartScrollX, panStartScrollY,
            panStartMidX, panStartMidY, mid.first, mid.second,
            h?.let { maxScrollX(it) } ?: 0,
            v?.let { maxScrollY(it) } ?: 0
        )
        h?.scrollTo(target.first, h.scrollY)
        v?.scrollTo(v.scrollX, target.second)
    }

    private fun endPan() {
        panning = false
        panSuppress = false
        parent?.requestDisallowInterceptTouchEvent(false)
        // Put the highlight's plain-words status back after panning.
        val sel = selection
        if (sel != null && selectMode) onSelectionChanged?.invoke(sel)
    }

    /** Grow the highlight to the square under the finger now. */
    private fun updateSelectionToFinger() {
        if (dragStartRow < 0) return
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        val cell = TouchSelect.cellClamped(
            selectRawX - loc[0], selectRawY - loc[1],
            cellPx, headerPx, shownSteps, totalRows()
        ) ?: return
        val next = GridSelection.between(
            dragStartRow, dragStartStep, cell.first, cell.second)
        if (next != selection) {
            selection = next
            onSelectionChanged?.invoke(next)
            invalidate()
        }
    }

    private fun ensureAutoScroll() {
        if (!autoScrollRunning && selecting) {
            autoScrollRunning = true
            autoScrollHandler.postDelayed(autoScrollTick, 30L)
        }
    }

    private fun stopAutoScroll() {
        autoScrollHandler.removeCallbacks(autoScrollTick)
        autoScrollRunning = false
    }

    /**
     * One auto-scroll tick while highlighting: if the finger is
     * near a screen edge, scroll the grid that way (both axes at
     * once, faster nearer the edge) and grow the highlight across
     * whatever scrolled under the finger — even if the finger is
     * held perfectly still. Returns false when there is nothing
     * (more) to scroll, so the ticker stops instead of spinning.
     */
    private fun autoScrollOnce(): Boolean {
        val visible = Rect()
        if (!getLocalVisibleRect(visible)) return false
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        val fingerX = selectRawX - loc[0]
        val fingerY = selectRawY - loc[1]
        val want = TouchSelect.edgeScroll(
            fingerX, fingerY,
            visible.left.toFloat(), visible.top.toFloat(),
            visible.right.toFloat(), visible.bottom.toFloat(),
            edgeZonePx = dp(80), maxStepPx = dp(30)
        )
        if (want.isZero) return false
        val h = horizontalScroller()
        val v = verticalScroller()
        var dx = want.dx
        var dy = want.dy
        // Only scroll ways the grid can actually still move.
        if (h == null || (dx < 0 && h.scrollX <= 0) ||
            (dx > 0 && h.scrollX >= maxScrollX(h))) dx = 0
        if (v == null || (dy < 0 && v.scrollY <= 0) ||
            (dy > 0 && v.scrollY >= maxScrollY(v))) dy = 0
        if (dx == 0 && dy == 0) return false
        val beforeX = h?.scrollX ?: 0
        val beforeY = v?.scrollY ?: 0
        if (dx != 0) h?.scrollBy(dx, 0)
        if (dy != 0) v?.scrollBy(0, dy)
        val moved = (h?.scrollX ?: 0) != beforeX ||
            (v?.scrollY ?: 0) != beforeY
        if (moved) updateSelectionToFinger()
        return moved
    }

    override fun onDetachedFromWindow() {
        stopAutoScroll()
        selecting = false
        panning = false
        panSuppress = false
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Two fingers ALWAYS pan the screen — Select on or off —
        // and panning never touches the highlight (v3.21).
        if (event.actionMasked == MotionEvent.ACTION_POINTER_DOWN &&
            TouchSelect.route(
                selectMode, event.pointerCount,
                dragMode, pasteTapMode
            ) == TouchSelect.Route.TWO_FINGER_PAN
        ) {
            startPan(event)
            return true
        }
        if (panning || panSuppress) {
            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    if (panning && event.pointerCount >= 2) movePan(event)
                }
                MotionEvent.ACTION_POINTER_UP -> {
                    if (event.pointerCount - 1 >= 2) {
                        // Still panning with the fingers left: re-anchor
                        // on them so the screen does not jump.
                        val mid = pointerMidpoint(event, event.actionIndex)
                        panStartMidX = mid.first
                        panStartMidY = mid.second
                        panStartScrollX = horizontalScroller()?.scrollX ?: 0
                        panStartScrollY = verticalScroller()?.scrollY ?: 0
                    } else {
                        // One finger left: it must not suddenly start
                        // highlighting or tapping. Wait for all-up.
                        panning = false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> endPan()
            }
            return true
        }
        if (dragging) {
            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    // Snap to whole squares/rows; row may go off
                    // the grid so the ghost can show invalid.
                    dragFingerStep = floor(
                        (event.x / cellPx).toDouble()).toInt()
                    dragFingerRow = floor(
                        ((event.y - headerPx) / cellPx).toDouble()).toInt()
                    updateDragStatus()
                    invalidate()
                }
                MotionEvent.ACTION_UP -> finishDrag(drop = true)
                MotionEvent.ACTION_CANCEL -> finishDrag(drop = false)
            }
            return true
        }
        if (dragMode && !selectMode && !pasteTapMode &&
            event.actionMasked == MotionEvent.ACTION_DOWN) {
            val cell = cellAt(event.x, event.y)
            if (cell != null && startDragAt(cell.first, cell.second)) {
                return true
            }
            onDragStatus?.invoke(
                "Drag is ON: touch a vocal block, a music note, or " +
                    "highlighted squares and slide. Turn Drag off " +
                    "to tap and scroll as normal.")
            // Fall through so scrolling still works on empty squares.
        }
        if (selectMode && !pasteTapMode) {
            // Select blocks ON: one finger highlights. Parents must
            // not steal the drag, but the screen still moves: two
            // fingers pan (above), and holding near an edge
            // auto-scrolls while the highlight keeps growing.
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    selectRawX = event.rawX
                    selectRawY = event.rawY
                    val cell = TouchSelect.cellClamped(
                        event.x, event.y, cellPx, headerPx,
                        shownSteps, totalRows())
                    if (cell != null) {
                        selecting = true
                        dragStartRow = cell.first
                        dragStartStep = cell.second
                        val next = GridSelection(
                            cell.first, cell.first, cell.second, cell.second)
                        if (next != selection) {
                            selection = next
                            onSelectionChanged?.invoke(next)
                        }
                        invalidate()
                        ensureAutoScroll()
                    }
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (selecting) {
                        selectRawX = event.rawX
                        selectRawY = event.rawY
                        updateSelectionToFinger()
                        ensureAutoScroll()
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    selecting = false
                    stopAutoScroll()
                    parent?.requestDisallowInterceptTouchEvent(false)
                    dragStartRow = -1
                    dragStartStep = -1
                    return true
                }
            }
            return true
        }
        // Select OFF: let the parents scroll on a drag (sideways
        // and up/down); taps/holds are ours, as before.
        return gestures.onTouchEvent(event) || super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        val pat = pattern ?: return
        val clip = canvas.clipBounds
        val firstStep = maxOf(0, floor((clip.left / cellPx).toDouble()).toInt() - 1)
        val lastStep = minOf(
            shownSteps - 1,
            floor((clip.right / cellPx).toDouble()).toInt() + 1
        )
        val loop = pat.lengthSteps
        // Numbers the whole way across.
        // Loop Region highlight: green band over the numbers and
        // a tint down the columns between the two numbers.
        if (loopRegionStart >= 0 && loopRegionEnd > loopRegionStart) {
            fill.color = 0x5535D465
            canvas.drawRect(
                loopRegionStart * cellPx, 0f,
                loopRegionEnd * cellPx, headerPx, fill
            )
            fill.color = 0x2235D465
            canvas.drawRect(
                loopRegionStart * cellPx, headerPx,
                loopRegionEnd * cellPx,
                headerPx + totalRows() * cellPx, fill
            )
            stroke.color = 0xFF35D465.toInt()
            canvas.drawLine(
                loopRegionStart * cellPx, 0f,
                loopRegionStart * cellPx,
                headerPx + totalRows() * cellPx, stroke
            )
            canvas.drawLine(
                loopRegionEnd * cellPx, 0f,
                loopRegionEnd * cellPx,
                headerPx + totalRows() * cellPx, stroke
            )
        }
        text.textSize = dp(13)
        for (step in firstStep..lastStep) {
            val number = step + 1
            text.color = when {
                loopRegionStart >= 0 && step in loopRegionStart until loopRegionEnd ->
                    0xFF35D465.toInt()
                number == loop + 1 -> DarkColors.RED
                number > loop -> 0xFF6E5A8A.toInt()
                step % 4 == 0 -> DarkColors.PURPLE_BRIGHT
                else -> DarkColors.MUTED
            }
            val label = if (number == loop + 1) "↩$number" else number.toString()
            canvas.drawText(
                label, step * cellPx + cellPx / 2f,
                headerPx - dp(14), text
            )
        }
        // Visible rows only: with uncapped rows the grid can be
        // thousands of dp tall, and off-screen rows must not be
        // scanned on every playhead frame.
        val firstRow = maxOf(
            0, floor(((clip.top - headerPx) / cellPx).toDouble()).toInt() - 1)
        val lastRow = minOf(
            pat.channels.size - 1,
            floor(((clip.bottom - headerPx) / cellPx).toDouble()).toInt() + 1)
        if (lastRow >= firstRow) drawMusicRows(
            canvas, pat, firstStep, lastStep, firstRow, lastRow)
        drawVocalRows(canvas, pat, firstStep, lastStep, clip)
        drawSampleRows(canvas, pat, firstStep, lastStep, clip)
        drawSelection(canvas)
        drawDragGhost(canvas)
    }

    private fun drawMusicRows(
        canvas: Canvas, pat: Pattern,
        firstStep: Int, lastStep: Int, firstRow: Int, lastRow: Int
    ) {
        val loop = pat.lengthSteps
        // Note lookup for visible steps only.
        for (row in firstRow..lastRow) {
            val channel = pat.channels[row]
            val notesHere = HashMap<Int, Boolean>()
            for (note in channel.notes) {
                val s = floor(note.startStep).toInt()
                if (s in firstStep..lastStep) {
                    notesHere[s] = note.hasBlockAdjustments()
                }
            }
            val top = headerPx + row * cellPx
            if (row == selectedRow) {
                fill.color = DarkColors.ACCENT_SOFT
                canvas.drawRect(
                    firstStep * cellPx, top,
                    (lastStep + 1) * cellPx, top + cellPx, fill
                )
            }
            for (step in firstStep..lastStep) {
                val adjusted = notesHere[step]
                val active = adjusted != null
                val beyond = step >= loop
                val isPlayhead = step == playheadColumn
                fill.color = when {
                    active && isPlayhead -> DarkColors.RED
                    beyond && active -> 0xFF4A3A5E.toInt()
                    beyond -> 0xFF171021.toInt()
                    active -> DarkColors.channelColor(row)
                    isPlayhead -> 0xFF4A2A6E.toInt()
                    step % 4 == 0 -> DarkColors.PANEL
                    else -> DarkColors.PANEL_DARK
                }
                val left = step * cellPx + dp(2)
                rect.set(left, top + dp(2), left + dp(56), top + dp(58))
                canvas.drawRoundRect(rect, dp(8), dp(8), fill)
                val si = stepInput
                val isSelected = stepInputOn && si != null && when (si.mode) {
                    StepInputMode.BLOCK, StepInputMode.ROW ->
                        row == si.channelIndex && step == si.step
                    StepInputMode.COLUMN -> step == si.step
                }
                val inSelected = stepInputOn && si != null && when (si.mode) {
                    StepInputMode.ROW -> row == si.channelIndex
                    StepInputMode.COLUMN -> step == si.step
                    StepInputMode.BLOCK -> false
                }
                stroke.color = when {
                    step == loop -> DarkColors.RED
                    isSelected -> 0xFFFFD54F.toInt()
                    inSelected -> DarkColors.ACCENT
                    isPlayhead -> DarkColors.PLAYHEAD
                    active -> DarkColors.MAGENTA
                    else -> 0xFF3A1C66.toInt()
                }
                canvas.drawRoundRect(rect, dp(8), dp(8), stroke)
                if (active) {
                    text.textSize = dp(18)
                    text.color = if (adjusted == true) {
                        0xFFFFD54F.toInt()
                    } else {
                        DarkColors.TEXT
                    }
                    canvas.drawText(
                        if (adjusted == true) "★" else "●",
                        step * cellPx + cellPx / 2f,
                        top + cellPx / 2f + dp(7), text
                    )
                }
            }
            // Held Tones: one long bar across every square they
            // cover, with the bend direction written on it.
            for (note in channel.notes) {
                if (!note.held) continue
                val covered = HeldTone.coveredSteps(note)
                if (covered.last < firstStep || covered.first > lastStep) continue
                val left = maxOf(covered.first, firstStep) * cellPx + dp(2)
                val right = (minOf(covered.last, lastStep) + 1) * cellPx - dp(2)
                fill.color = 0xCC7B1FA2.toInt()
                rect.set(left, top + dp(14), right, top + dp(46))
                canvas.drawRoundRect(rect, dp(10), dp(10), fill)
                stroke.color = 0xFFFFD54F.toInt()
                stroke.strokeWidth = dp(3)
                canvas.drawRoundRect(rect, dp(10), dp(10), stroke)
                stroke.strokeWidth = dp(2)
                val arrow = when {
                    note.heldBendSemitones > 0.05 -> "↗"
                    note.heldBendSemitones < -0.05 -> "↘"
                    else -> "→"
                }
                val label = "🎵 Held $arrow ${note.lengthSteps.toInt()}"
                text.textSize = dp(15)
                text.color = DarkColors.TEXT
                text.textAlign = Paint.Align.LEFT
                val maxChars = ((right - left - dp(12)) / dp(8)).toInt()
                if (maxChars >= 4) {
                    canvas.drawText(
                        if (label.length > maxChars) label.take(maxChars) else label,
                        left + dp(8), top + dp(36), text)
                }
                text.textAlign = Paint.Align.CENTER
            }
        }
    }

    /**
     * Vocal rows under the music rows: same squares, blocks span
     * the squares they last with the take name inside. Only the
     * visible rows/steps are drawn, like the music rows.
     */
    private fun drawVocalRows(
        canvas: Canvas, pat: Pattern,
        firstStep: Int, lastStep: Int, clip: android.graphics.Rect
    ) {
        val proj = project ?: return
        val musicRows = pat.channels.size
        val loop = pat.lengthSteps
        for ((vocalIndex, track) in proj.vocalTracks.withIndex()) {
            val row = musicRows + vocalIndex
            val top = headerPx + row * cellPx
            if (top + cellPx < clip.top || top > clip.bottom) continue
            if (row == selectedVocalRow) {
                fill.color = DarkColors.ACCENT_SOFT
                canvas.drawRect(
                    firstStep * cellPx, top,
                    (lastStep + 1) * cellPx, top + cellPx, fill
                )
            }
            // Empty squares first, so blocks sit on top of them.
            for (step in firstStep..lastStep) {
                val beyond = step >= loop
                fill.color = when {
                    step == playheadColumn -> 0xFF4A2A6E.toInt()
                    beyond -> 0xFF140A20.toInt()
                    step % 4 == 0 -> 0xFF241040.toInt()
                    else -> DarkColors.PANEL_DARK
                }
                val left = step * cellPx + dp(2)
                rect.set(left, top + dp(2), left + dp(56), top + dp(58))
                canvas.drawRoundRect(rect, dp(8), dp(8), fill)
                stroke.color = when {
                    step == loop -> DarkColors.RED
                    step == playheadColumn -> DarkColors.PLAYHEAD
                    else -> 0xFF5E2A84.toInt()
                }
                canvas.drawRoundRect(rect, dp(8), dp(8), stroke)
            }
            // The blocks themselves, spanning their squares.
            for (block in VocalGridRows.blocksOnRow(proj, track.id)) {
                val start = VocalGridRows.blockStartStep(proj, block)
                val duration = VocalGridRows.blockDurationSteps(
                    proj, block, vocalAudioSeconds[block.fileName] ?: 0.0)
                if (start + duration < firstStep || start > lastStep + 1) {
                    continue
                }
                val left = (start * cellPx).toFloat() + dp(2)
                val right = ((start + duration) * cellPx).toFloat() - dp(2)
                rect.set(left, top + dp(6), maxOf(right, left + dp(20)),
                    top + dp(54))
                fill.color = when {
                    block.mute -> 0xFF3A3A44.toInt()
                    track.mute -> 0xFF4A3A5E.toInt()
                    else -> DarkColors.MAGENTA
                }
                canvas.drawRoundRect(rect, dp(10), dp(10), fill)
                stroke.color = if (block === selectedBlock) {
                    0xFFFFD54F.toInt()
                } else {
                    DarkColors.PURPLE_BRIGHT
                }
                stroke.strokeWidth = if (block === selectedBlock) {
                    dp(4)
                } else {
                    dp(2)
                }
                canvas.drawRoundRect(rect, dp(10), dp(10), stroke)
                stroke.strokeWidth = dp(2)
                // Take name inside the block, trimmed to fit.
                val name = block.fileName.removeSuffix(".wav")
                text.textSize = dp(14)
                text.color = DarkColors.TEXT
                text.textAlign = Paint.Align.LEFT
                val maxChars = ((rect.width() - dp(12)) / dp(8)).toInt()
                if (maxChars >= 3) {
                    val shown = if (name.length > maxChars) {
                        name.take(maxChars - 1) + "…"
                    } else name
                    canvas.drawText(
                        "🎤 $shown", left + dp(8),
                        top + cellPx / 2f + dp(5), text)
                }
                text.textAlign = Paint.Align.CENTER
            }
        }
    }

    /** Sample rows under the vocal rows (3.31): whole imported
     *  songs/samples as blocks spanning their squares. */
    private fun drawSampleRows(
        canvas: Canvas, pat: Pattern,
        firstStep: Int, lastStep: Int, clip: android.graphics.Rect
    ) {
        val proj = project ?: return
        val baseRow = pat.channels.size + proj.vocalTracks.size
        val loop = pat.lengthSteps
        for ((index, track) in proj.sampleTracks.withIndex()) {
            val row = baseRow + index
            val top = headerPx + row * cellPx
            if (top + cellPx < clip.top || top > clip.bottom) continue
            for (step in firstStep..lastStep) {
                val beyond = step >= loop
                fill.color = when {
                    step == playheadColumn -> 0xFF0E3A3A.toInt()
                    beyond -> 0xFF081414.toInt()
                    step % 4 == 0 -> 0xFF0E2A2A.toInt()
                    else -> DarkColors.PANEL_DARK
                }
                val left = step * cellPx + dp(2)
                rect.set(left, top + dp(2), left + dp(56), top + dp(58))
                canvas.drawRoundRect(rect, dp(8), dp(8), fill)
                stroke.color = when {
                    step == loop -> DarkColors.RED
                    step == playheadColumn -> DarkColors.PLAYHEAD
                    else -> 0xFF1F6E6E.toInt()
                }
                canvas.drawRoundRect(rect, dp(8), dp(8), stroke)
            }
            for (block in SampleRows.blocksOnRow(proj, track.id)) {
                val start = SampleRows.blockStartStep(proj, block)
                val duration = SampleRows.blockDurationSteps(proj, block)
                if (start + duration < firstStep || start > lastStep + 1) {
                    continue
                }
                val left = (start * cellPx).toFloat() + dp(2)
                val right = ((start + duration) * cellPx).toFloat() - dp(2)
                rect.set(left, top + dp(6), maxOf(right, left + dp(20)),
                    top + dp(54))
                fill.color = when {
                    block.mute -> 0xFF3A3A44.toInt()
                    track.mute -> 0xFF2A4A4A.toInt()
                    else -> 0xFF0E7C7B.toInt()
                }
                canvas.drawRoundRect(rect, dp(10), dp(10), fill)
                stroke.color = if (block === selectedSampleBlock) {
                    0xFFFFD54F.toInt()
                } else {
                    0xFF35D4C5.toInt()
                }
                stroke.strokeWidth = if (block === selectedSampleBlock) {
                    dp(4)
                } else {
                    dp(2)
                }
                canvas.drawRoundRect(rect, dp(10), dp(10), stroke)
                stroke.strokeWidth = dp(2)
                text.textSize = dp(14)
                text.color = DarkColors.TEXT
                text.textAlign = Paint.Align.LEFT
                val maxChars = ((rect.width() - dp(12)) / dp(8)).toInt()
                if (maxChars >= 3) {
                    val name = block.displayName
                    val shown = if (name.length > maxChars) {
                        name.take(maxChars - 1) + "…"
                    } else name
                    canvas.drawText(
                        "🎧 $shown", left + dp(8),
                        top + cellPx / 2f + dp(5), text)
                }
                text.textAlign = Paint.Align.CENTER
            }
        }
    }

    /** The highlighted rectangle, drawn over everything. */
    private fun drawSelection(canvas: Canvas) {
        val sel = selection ?: return
        val left = sel.firstStep * cellPx
        val right = (sel.lastStep + 1) * cellPx
        val top = headerPx + sel.firstRow * cellPx
        val bottom = headerPx + (sel.lastRow + 1) * cellPx
        fill.color = 0x55FFD60A
        canvas.drawRect(left, top, right, bottom, fill)
        stroke.color = 0xFFFFD60A.toInt()
        stroke.strokeWidth = dp(4)
        rect.set(left + dp(2), top + dp(2), right - dp(2), bottom - dp(2))
        canvas.drawRoundRect(rect, dp(8), dp(8), stroke)
        stroke.strokeWidth = dp(2)
    }

    /**
     * The drag ghost: where the block/note/selection would land,
     * snapped to squares. Green = lands clean, amber = layers
     * over another vocal block (both play), red = cannot land
     * there. The plain-words reason is in the status line.
     */
    private fun drawDragGhost(canvas: Canvas) {
        if (!dragging) return
        val proj = project ?: return
        val pat = pattern ?: return
        var ghostRow = dragFingerRow
        var ghostStep = dragFingerStep
        var ghostSteps = 1.0
        var ghostRows = 1
        var color = 0xFF35D465.toInt()
        var label = if (dragCopyMode) "⧉ copy" else "✋ move"
        when {
            dragClip != null -> {
                val clip = dragClip!!
                val target = vocalTargetNow() ?: return
                ghostStep = target.startStep
                ghostSteps = VocalGridRows.blockDurationSteps(
                    proj, clip, vocalAudioSeconds[clip.fileName] ?: 0.0)
                color = when {
                    !target.valid -> DarkColors.RED
                    target.overlaps.isNotEmpty() -> 0xFFFFB300.toInt()
                    else -> 0xFF35D465.toInt()
                }
                label = (if (dragCopyMode) "⧉ " else "🎤 ") +
                    clip.fileName.removeSuffix(".wav") +
                    if (target.overlaps.isNotEmpty() && target.valid) {
                        " (layers over)"
                    } else ""
            }
            dragNote != null -> {
                val target = GridDrag.noteTarget(
                    proj, pat, dragFingerRow, dragFingerStep - dragGrabOffset)
                ghostStep = target.step
                ghostSteps = dragNote!!.lengthSteps.coerceIn(1.0, 256.0)
                if (!target.valid) color = DarkColors.RED
                label = when {
                    dragNote!!.held && dragCopyMode -> "⧉ Held Tone"
                    dragNote!!.held -> "🎵 Held Tone"
                    dragCopyMode -> "⧉ note"
                    else -> "● note"
                }
            }
            dragSel != null -> {
                val sel = dragSel!!
                ghostRow = dragFingerRow - dragGrabRowOffset
                ghostStep = maxOf(0, dragFingerStep - dragGrabOffset)
                ghostSteps = sel.stepCount.toDouble()
                ghostRows = sel.rowCount
                val clipboard = com.bunny.darktonedawlite.engine
                    .GridClipboard.copy(proj, pat, sel)
                val problem = com.bunny.darktonedawlite.engine
                    .GridClipboard.pasteProblem(proj, pat, clipboard, ghostRow)
                if (problem != null) color = DarkColors.RED
                label = if (dragCopyMode) "⧉ highlighted" else "✋ highlighted"
            }
        }
        val left = ghostStep * cellPx + dp(2)
        val top = headerPx + ghostRow * cellPx + dp(4)
        val right = ((ghostStep + ghostSteps) * cellPx).toFloat() - dp(2)
        val bottom = headerPx + (ghostRow + ghostRows) * cellPx - dp(4)
        fill.color = (color and 0x00FFFFFF) or 0x66000000
        rect.set(left, top, maxOf(right, left + dp(24)), bottom)
        canvas.drawRoundRect(rect, dp(10), dp(10), fill)
        stroke.color = color
        stroke.strokeWidth = dp(4)
        canvas.drawRoundRect(rect, dp(10), dp(10), stroke)
        stroke.strokeWidth = dp(2)
        text.textSize = dp(14)
        text.color = DarkColors.TEXT
        text.textAlign = Paint.Align.LEFT
        val maxChars = ((rect.width() - dp(12)) / dp(8)).toInt()
        if (maxChars >= 3) {
            val shown = if (label.length > maxChars) {
                label.take(maxChars - 1) + "…"
            } else label
            canvas.drawText(shown, left + dp(8), top + dp(22), text)
        }
        text.textAlign = Paint.Align.CENTER
    }
}
