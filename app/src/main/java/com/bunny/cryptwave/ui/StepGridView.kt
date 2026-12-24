package com.bunny.cryptwave.ui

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
import android.view.ViewParent
import android.widget.HorizontalScrollView
import android.widget.ScrollView
import com.bunny.cryptwave.engine.GridSelection
import com.bunny.cryptwave.engine.TouchSelect
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.StepInputMode
import com.bunny.cryptwave.engine.StepInputState
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.VocalClip
import com.bunny.cryptwave.engine.VocalRow
import kotlin.math.floor
import kotlin.math.roundToInt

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
 * Under the music rows sit the vocal rows (Dec 17), same columns:
 * vocal blocks span their length, tap a block for
 * Adjust/Move/Copy/Remove/Split/Trim. In Select mode a drag
 * highlights a rectangle over music + vocal rows, and holding
 * the drag at a screen edge auto-scrolls the grid under the
 * finger — sideways and up/down, faster nearer the edge — so
 * the highlight grows across as much of the whole grid as she
 * wants (Dec 18). Two fingers always move the screen, in every
 * mode. Outside Select mode one-finger drags scroll as always.
 *
 * Drag-and-drop (Dec 17): HOLD a vocal block, or turn on Drag
 * Blocks, then drag — the block follows snapped to whole steps
 * and rows with a ghost (green good, yellow overlaps, red cannot
 * land). Let go to drop (move, or copy in copy mode). Dragging
 * pauses scrolling only while a block is held; Select mode and
 * paste always win over dragging, so nothing fights.
 */

/** Ghost feedback from the activity: may it land, does it overlap. */
class DragFeedback(val valid: Boolean, val overlaps: Boolean)

/** One drag in progress / dropped, in unified grid rows. */
class BlockDrag(
    val vocalClip: VocalClip?,
    val note: NoteEvent?,
    val fromUnifiedRow: Int,
    val grabOffsetSteps: Int,
    val durationSteps: Double,
    val label: String
) {
    var toUnifiedRow: Int = fromUnifiedRow
    var toStep: Int = 0
    var feedback: DragFeedback = DragFeedback(true, false)
}

/** A vocal block ready to draw: row, start step, span in steps. */
class VocalBlockView(
    val clip: VocalClip,
    val rowIndex: Int,
    val startStep: Double,
    val durationSteps: Double,
    val label: String,
    val muted: Boolean
)
class StepGridView(context: Context) : View(context) {

    var pattern: Pattern? = null
    var shownSteps: Int = 64
    var selectedRow: Int = 0
    var playheadColumn: Int = -1
    var stepInputOn: Boolean = false
    var stepInput: StepInputState? = null

    var onToggle: ((row: Int, step: Int) -> Unit)? = null
    var onLongPress: ((row: Int, step: Int) -> Unit)? = null

    // ---- Vocal rows under the music rows ----
    var vocalRows: List<VocalRow> = emptyList()
    var vocalBlocks: List<VocalBlockView> = emptyList()
    var selectedVocalRow: Int = 0
    /** Tap on a vocal row: (vocal row index, step). */
    var onVocalTap: ((row: Int, step: Int) -> Unit)? = null

    // ---- Highlight / copy / paste ----
    var selectMode: Boolean = false
    var selection: GridSelection? = null
    var onSelectionDrag: ((GridSelection) -> Unit)? = null
    /** Paste is armed: the next tap chooses where it lands. */
    var pasteArmed: Boolean = false
    var onPasteTap: ((unifiedRow: Int, step: Int) -> Unit)? = null

    /** Loop Region highlight: steps [loopStartStep, loopEndStep). */
    var loopRegionOn: Boolean = false
    var loopStartStep: Int = 0
    var loopEndStep: Int = 16

    // ---- Drag-and-drop blocks ----
    /** Drag Blocks mode: a plain drag moves blocks (scroll pauses). */
    var dragMode: Boolean = false
    /** Preview: where would it land? Returns ghost feedback. */
    var onDragPreview: ((BlockDrag) -> DragFeedback)? = null
    /** Dropped: move/copy it (activity does undo + autosave). */
    var onDragDrop: ((BlockDrag) -> Unit)? = null
    /** Drag cancelled / dropped where it cannot land. */
    var onDragCancel: ((BlockDrag) -> Unit)? = null
    private var dragging: BlockDrag? = null

    private val musicRows: Int get() = pattern?.channels?.size ?: 0
    private val totalRows: Int get() = musicRows + vocalRows.size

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
        setMeasuredDimension(
            (shownSteps * cellPx).toInt(),
            (headerPx + totalRows * cellPx).toInt()
        )
    }

    /** Unified cell: music rows first, then vocal rows. */
    private fun cellAt(x: Float, y: Float): Pair<Int, Int>? {
        if (y < headerPx) return null
        val step = floor((x / cellPx).toDouble()).toInt()
        val row = floor(((y - headerPx) / cellPx).toDouble()).toInt()
        if (step !in 0 until shownSteps || row !in 0 until totalRows) return null
        return row to step
    }

    private val gestures = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                val cell = cellAt(e.x, e.y) ?: return false
                when {
                    pasteArmed -> onPasteTap?.invoke(cell.first, cell.second)
                    cell.first >= musicRows ->
                        onVocalTap?.invoke(cell.first - musicRows, cell.second)
                    else -> onToggle?.invoke(cell.first, cell.second)
                }
                return true
            }
            override fun onLongPress(e: MotionEvent) {
                val cell = cellAt(e.x, e.y) ?: return
                if (cell.first >= musicRows) {
                    // Hold a vocal block = pick it up and drag it.
                    // Hold empty vocal squares = the row panel.
                    if (!startDragAt(e.x, e.y)) {
                        onVocalTap?.invoke(cell.first - musicRows, cell.second)
                    }
                } else {
                    onLongPress?.invoke(cell.first, cell.second)
                }
            }
        }
    )

    private var selectAnchor: Pair<Int, Int>? = null

    // ---- Screen moves WITH the highlight (Dec 18) ----
    private val touchHandler = Handler(Looper.getMainLooper())
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var autoScrolling = false
    private var panning = false
    private var panCenterX = 0f
    private var panCenterY = 0f
    private var swallowUntilUp = false

    private fun hScrollParent(): HorizontalScrollView? {
        var node: ViewParent? = parent
        while (node != null) {
            if (node is HorizontalScrollView) return node
            node = (node as? View)?.parent
        }
        return null
    }

    private fun vScrollParent(): ScrollView? {
        var node: ViewParent? = parent
        while (node != null) {
            if (node is ScrollView) return node
            node = (node as? View)?.parent
        }
        return null
    }

    /** Finger position in grid coordinates, even while scrolling. */
    private fun fingerInGrid(): Pair<Float, Float> {
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        return (lastRawX - loc[0]) to (lastRawY - loc[1])
    }

    private fun extendSelectionToFinger() {
        val anchor = selectAnchor ?: return
        val finger = fingerInGrid()
        val sel = TouchSelect.extend(
            anchor.first, anchor.second, finger.first, finger.second,
            cellPx, headerPx, totalRows, shownSteps
        )
        if (sel != selection) {
            selection = sel
            onSelectionDrag?.invoke(sel)
        }
        invalidate()
    }

    /**
     * While a highlight drag is held at a screen edge, keep
     * scrolling the grid under the finger (both directions,
     * speed by edge distance) and grow the highlight across
     * everything that scrolls past — the whole grid, as much
     * as she wants, in one drag.
     */
    private val autoScrollTick = object : Runnable {
        override fun run() {
            if (selectAnchor == null || panning) {
                autoScrolling = false
                return
            }
            val visible = Rect()
            if (!getLocalVisibleRect(visible)) {
                autoScrolling = false
                return
            }
            val finger = fingerInGrid()
            val edgePx = dp(72)
            val maxPerTick = dp(30)
            val vx = TouchSelect.edgeVelocity(
                finger.first, visible.left.toFloat(),
                visible.right.toFloat(), edgePx, maxPerTick
            )
            val vy = TouchSelect.edgeVelocity(
                finger.second, visible.top.toFloat(),
                visible.bottom.toFloat(), edgePx, maxPerTick
            )
            if (vx == 0f && vy == 0f) {
                autoScrolling = false
                return
            }
            fun step(v: Float): Int {
                val rounded = v.roundToInt()
                return if (rounded == 0 && v != 0f) {
                    if (v > 0f) 1 else -1
                } else rounded
            }
            val dx = step(vx)
            val dy = step(vy)
            val hScroll = hScrollParent()
            val vScroll = vScrollParent()
            val canX = dx != 0 && hScroll != null &&
                hScroll.canScrollHorizontally(if (dx > 0) 1 else -1)
            val canY = dy != 0 && vScroll != null &&
                vScroll.canScrollVertically(if (dy > 0) 1 else -1)
            if (!canX && !canY) {
                // At the very end of the grid: highlight already
                // reaches the last square. Next finger move can
                // start scrolling again the other way.
                extendSelectionToFinger()
                autoScrolling = false
                return
            }
            if (canX) hScroll?.scrollBy(dx, 0)
            if (canY) vScroll?.scrollBy(0, dy)
            extendSelectionToFinger()
            touchHandler.postDelayed(this, 16)
        }
    }

    private fun maybeStartAutoScroll() {
        if (!autoScrolling && selectAnchor != null && !panning) {
            autoScrolling = true
            touchHandler.post(autoScrollTick)
        }
    }

    private fun stopAutoScroll() {
        autoScrolling = false
        touchHandler.removeCallbacks(autoScrollTick)
    }

    override fun onDetachedFromWindow() {
        stopAutoScroll()
        super.onDetachedFromWindow()
    }

    /** Stop tap/hold detection when a pan or highlight takes over. */
    private fun cancelGestures(event: MotionEvent) {
        val cancel = MotionEvent.obtain(event)
        cancel.action = MotionEvent.ACTION_CANCEL
        gestures.onTouchEvent(cancel)
        cancel.recycle()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Two fingers ALWAYS move the screen — Select mode on or
        // off, even in the middle of highlighting. The highlight
        // made so far stays; lift and drag again to grow it, or
        // hold one finger at an edge and the screen scrolls by
        // itself under the highlight.
        if (event.pointerCount >= 2 || panning) {
            when (event.actionMasked) {
                MotionEvent.ACTION_POINTER_DOWN,
                MotionEvent.ACTION_DOWN -> {
                    if (!panning) {
                        panning = true
                        stopAutoScroll()
                        selectAnchor = null
                        dragging?.let { drag ->
                            dragging = null
                            onDragCancel?.invoke(drag)
                        }
                        cancelGestures(event)
                        parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    val center = pointerCenterOnScreen(event)
                    panCenterX = center.first
                    panCenterY = center.second
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!panning) return true
                    val center = pointerCenterOnScreen(event)
                    val delta = TouchSelect.panScrollDelta(
                        panCenterX, panCenterY, center.first, center.second
                    )
                    panCenterX = center.first
                    panCenterY = center.second
                    hScrollParent()?.scrollBy(delta.first.roundToInt(), 0)
                    vScrollParent()?.scrollBy(0, delta.second.roundToInt())
                    return true
                }
                MotionEvent.ACTION_POINTER_UP -> {
                    // One finger left: it must not jump the
                    // highlight or tap a square. Swallow the rest
                    // of this touch; the next touch starts clean.
                    panning = false
                    swallowUntilUp = true
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    panning = false
                    swallowUntilUp = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    return true
                }
            }
            return true
        }
        if (swallowUntilUp) {
            if (event.actionMasked == MotionEvent.ACTION_UP ||
                event.actionMasked == MotionEvent.ACTION_CANCEL
            ) {
                swallowUntilUp = false
                parent?.requestDisallowInterceptTouchEvent(false)
            }
            return true
        }
        if (selectMode) {
            // Drag = highlight, and the screen drags WITH it:
            // hold at any edge and the grid auto-scrolls under
            // the finger while the highlight keeps growing.
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val cell = cellAt(event.x, event.y) ?: return false
                    cancelGestures(event)
                    selectAnchor = cell
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    parent?.requestDisallowInterceptTouchEvent(true)
                    val sel = GridSelection.of(
                        cell.first, cell.second, cell.first, cell.second
                    )
                    selection = sel
                    onSelectionDrag?.invoke(sel)
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (selectAnchor == null) return false
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    extendSelectionToFinger()
                    maybeStartAutoScroll()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    selectAnchor = null
                    stopAutoScroll()
                    parent?.requestDisallowInterceptTouchEvent(false)
                    return true
                }
            }
            return true
        }
        // A block is being dragged: moves follow the finger
        // (snapped), up drops, cancel puts it back. Scrolling is
        // paused only for this hold.
        if (dragging != null) {
            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    updateDrag(event.x, event.y)
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val drag = dragging!!
                    updateDrag(event.x, event.y)
                    dragging = null
                    parent?.requestDisallowInterceptTouchEvent(false)
                    if (drag.feedback.valid) onDragDrop?.invoke(drag)
                    else onDragCancel?.invoke(drag)
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    val drag = dragging!!
                    dragging = null
                    parent?.requestDisallowInterceptTouchEvent(false)
                    onDragCancel?.invoke(drag)
                    invalidate()
                    return true
                }
            }
            return true
        }
        if (dragMode && !pasteArmed &&
            event.actionMasked == MotionEvent.ACTION_DOWN &&
            startDragAt(event.x, event.y)
        ) {
            return true
        }
        // Let the parent scroll sideways on a drag; taps/holds are ours.
        return gestures.onTouchEvent(event) || super.onTouchEvent(event)
    }

    /** Centre of the first two fingers, in screen coordinates. */
    private fun pointerCenterOnScreen(
        event: MotionEvent
    ): Pair<Float, Float> {
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        val count = minOf(2, event.pointerCount)
        var x = 0f
        var y = 0f
        for (i in 0 until count) {
            x += loc[0] + event.getX(i)
            y += loc[1] + event.getY(i)
        }
        return (x / count) to (y / count)
    }

    /** Pick up the block under the finger, if there is one. */
    private fun startDragAt(x: Float, y: Float): Boolean {
        if (selectMode || pasteArmed) return false
        val cell = cellAt(x, y) ?: return false
        val drag: BlockDrag
        if (cell.first >= musicRows) {
            val vocalRow = cell.first - musicRows
            val block = vocalBlocks.lastOrNull {
                it.rowIndex == vocalRow &&
                    cell.second >= floor(it.startStep).toInt() &&
                    cell.second < it.startStep + maxOf(1.0, it.durationSteps)
            } ?: return false
            drag = BlockDrag(
                vocalClip = block.clip,
                note = null,
                fromUnifiedRow = cell.first,
                grabOffsetSteps = cell.second -
                    floor(block.startStep).toInt(),
                durationSteps = maxOf(1.0, block.durationSteps),
                label = block.label
            )
            drag.toStep = floor(block.startStep).toInt() +
                drag.grabOffsetSteps
        } else {
            // Music notes drag in Drag Blocks mode; a hold on a
            // music square keeps opening Adjust, as always.
            if (!dragMode) return false
            val channel = pattern?.channels?.getOrNull(cell.first)
                ?: return false
            val note = channel.notes.lastOrNull {
                floor(it.startStep).toInt() == cell.second
            } ?: channel.notes.lastOrNull {
                // Held Tone: grab it anywhere along its long bar.
                it.heldTone && cell.second >= floor(it.startStep).toInt() &&
                    cell.second < it.startStep + it.lengthSteps
            } ?: return false
            val grab = cell.second - floor(note.startStep).toInt()
            drag = BlockDrag(
                vocalClip = null,
                note = note,
                fromUnifiedRow = cell.first,
                grabOffsetSteps = grab,
                durationSteps = maxOf(1.0, note.lengthSteps),
                label = if (note.heldTone) {
                    "〰 Held Tone — " + channel.displayName()
                } else channel.displayName()
            )
            drag.toStep = cell.second
        }
        dragging = drag
        parent?.requestDisallowInterceptTouchEvent(true)
        drag.feedback = onDragPreview?.invoke(drag)
            ?: DragFeedback(true, false)
        invalidate()
        return true
    }

    /** Snap the ghost to whole steps/rows under the finger. */
    private fun updateDrag(x: Float, y: Float) {
        val drag = dragging ?: return
        drag.toStep = (x / cellPx).roundToInt()
            .coerceIn(-drag.grabOffsetSteps, shownSteps)
        drag.toUnifiedRow = floor(((y - headerPx) / cellPx).toDouble())
            .toInt().coerceIn(0, maxOf(0, totalRows - 1))
        drag.feedback = onDragPreview?.invoke(drag)
            ?: DragFeedback(true, false)
        invalidate()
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
        // Loop Region band behind the numbers and squares.
        if (loopRegionOn) {
            val ls = loopStartStep.coerceIn(0, shownSteps)
            val le = loopEndStep.coerceIn(ls, shownSteps)
            if (le > ls) {
                fill.color = 0x5533CC88.toInt()
                canvas.drawRect(
                    ls * cellPx, 0f, le * cellPx,
                    headerPx + totalRows * cellPx, fill
                )
                stroke.color = 0xFF33CC88.toInt()
                canvas.drawRect(
                    ls * cellPx + dp(2), dp(2),
                    le * cellPx - dp(2),
                    headerPx + totalRows * cellPx - dp(2), stroke
                )
            }
        }
        // Numbers the whole way across.
        text.textSize = dp(13)
        for (step in firstStep..lastStep) {
            val number = step + 1
            text.color = when {
                number == loop + 1 -> CryptColors.RED
                number > loop -> 0xFF6E5A8A.toInt()
                step % 4 == 0 -> CryptColors.PURPLE_BRIGHT
                else -> CryptColors.MUTED
            }
            val label = if (number == loop + 1) "↩$number" else number.toString()
            canvas.drawText(
                label, step * cellPx + cellPx / 2f,
                headerPx - dp(14), text
            )
        }
        // Note lookup for visible steps only.
        for ((row, channel) in pat.channels.withIndex()) {
            val notesHere = HashMap<Int, Boolean>()
            for (note in channel.notes) {
                val s = floor(note.startStep).toInt()
                if (s in firstStep..lastStep) {
                    notesHere[s] = note.hasBlockAdjustments()
                }
            }
            val top = headerPx + row * cellPx
            if (row == selectedRow) {
                fill.color = CryptColors.ACCENT_SOFT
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
                    active && isPlayhead -> CryptColors.RED
                    beyond && active -> 0xFF4A3A5E.toInt()
                    beyond -> 0xFF171021.toInt()
                    active -> CryptColors.channelColor(row)
                    isPlayhead -> 0xFF4A2A6E.toInt()
                    step % 4 == 0 -> CryptColors.PANEL
                    else -> CryptColors.PANEL_DARK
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
                    step == loop -> CryptColors.RED
                    isSelected -> 0xFFFFD54F.toInt()
                    inSelected -> CryptColors.ACCENT
                    isPlayhead -> CryptColors.PLAYHEAD
                    active -> CryptColors.MAGENTA
                    else -> 0xFF3A1C66.toInt()
                }
                canvas.drawRoundRect(rect, dp(8), dp(8), stroke)
                if (active) {
                    text.textSize = dp(18)
                    text.color = if (adjusted == true) {
                        0xFFFFD54F.toInt()
                    } else {
                        CryptColors.TEXT
                    }
                    canvas.drawText(
                        if (adjusted == true) "★" else "●",
                        step * cellPx + cellPx / 2f,
                        top + cellPx / 2f + dp(7), text
                    )
                }
            }
        }
        drawHeldTones(canvas, firstStep, lastStep)
        drawVocalRows(canvas, firstStep, lastStep, loop)
        drawSelection(canvas)
        drawDragGhost(canvas)
    }

    /**
     * Held Tones draw as one long bar across every block they
     * cover, with a bend arrow: ↗ rises, ↘ falls, ∿ wobbles,
     * → steady. One constant sound, seen at a glance.
     */
    private fun drawHeldTones(canvas: Canvas, firstStep: Int, lastStep: Int) {
        val pat = pattern ?: return
        for ((row, channel) in pat.channels.withIndex()) {
            val top = headerPx + row * cellPx
            for (note in channel.notes) {
                if (!note.heldTone) continue
                val start = note.startStep
                val end = start + maxOf(1.0, note.lengthSteps)
                if (end < firstStep || start > lastStep + 1) continue
                val left = (start * cellPx).toFloat() + dp(2)
                val right = (end * cellPx).toFloat() - dp(2)
                fill.color = CryptColors.channelColor(row)
                rect.set(left, top + dp(10), right, top + cellPx - dp(10))
                canvas.drawRoundRect(rect, dp(12), dp(12), fill)
                stroke.color = 0xFFFFD54F.toInt()
                stroke.strokeWidth = dp(3)
                canvas.drawRoundRect(rect, dp(12), dp(12), stroke)
                stroke.strokeWidth = dp(2)
                val arrow = when {
                    note.heldBendShape.name == "WOBBLE" -> "∿"
                    note.heldBendSemitones > 0.25 -> "↗"
                    note.heldBendSemitones < -0.25 -> "↘"
                    else -> "→"
                }
                text.textSize = dp(17)
                text.color = CryptColors.TEXT
                text.textAlign = Paint.Align.LEFT
                val blocks = maxOf(1, note.lengthSteps.toInt())
                canvas.drawText(
                    "〰 $arrow $blocks",
                    left + dp(8), top + cellPx / 2f + dp(6), text
                )
                text.textAlign = Paint.Align.CENTER
            }
        }
    }

    /**
     * The dragged block's ghost at its snapped landing place:
     * green = good, yellow = overlaps (both play, said plainly),
     * red = cannot land there. The original stays visible until
     * the drop, so cancelling loses nothing.
     */
    private fun drawDragGhost(canvas: Canvas) {
        val drag = dragging ?: return
        val startStep = drag.toStep - drag.grabOffsetSteps
        val left = startStep * cellPx + dp(2)
        val right = (startStep + drag.durationSteps).toFloat() * cellPx -
            dp(2)
        val top = headerPx + drag.toUnifiedRow * cellPx
        fill.color = when {
            !drag.feedback.valid -> 0xAAE01E37.toInt()
            drag.feedback.overlaps -> 0xAAFFD60A.toInt()
            else -> 0xAA2ECC71.toInt()
        }
        rect.set(left, top + dp(4), maxOf(right, left + dp(40)),
            top + cellPx - dp(4))
        canvas.drawRoundRect(rect, dp(10), dp(10), fill)
        stroke.color = CryptColors.TEXT
        stroke.strokeWidth = dp(3)
        canvas.drawRoundRect(rect, dp(10), dp(10), stroke)
        stroke.strokeWidth = dp(2)
        text.textSize = dp(15)
        text.color = 0xFF14041F.toInt()
        text.textAlign = Paint.Align.LEFT
        val label = drag.label + " → step ${startStep + 1}"
        canvas.drawText(label, left + dp(8), top + cellPx / 2f + dp(5), text)
        text.textAlign = Paint.Align.CENTER
    }

    /** Vocal lines under the music, aligned to the same columns. */
    private fun drawVocalRows(
        canvas: Canvas, firstStep: Int, lastStep: Int, loop: Int
    ) {
        val music = musicRows
        for ((vocalIndex, vocalRow) in vocalRows.withIndex()) {
            val top = headerPx + (music + vocalIndex) * cellPx
            if (vocalIndex == selectedVocalRow) {
                fill.color = CryptColors.ACCENT_SOFT
                canvas.drawRect(
                    firstStep * cellPx, top,
                    (lastStep + 1) * cellPx, top + cellPx, fill
                )
            }
            for (step in firstStep..lastStep) {
                val beyond = step >= loop
                val isPlayhead = step == playheadColumn
                fill.color = when {
                    isPlayhead -> 0xFF4A2A6E.toInt()
                    beyond -> 0xFF171021.toInt()
                    step % 4 == 0 -> 0xFF2A1030.toInt()
                    else -> CryptColors.PANEL_DARK
                }
                val left = step * cellPx + dp(2)
                rect.set(left, top + dp(2), left + dp(56), top + dp(58))
                canvas.drawRoundRect(rect, dp(8), dp(8), fill)
                stroke.color = when {
                    step == loop -> CryptColors.RED
                    isPlayhead -> CryptColors.PLAYHEAD
                    else -> 0xFF5E2A6E.toInt()
                }
                canvas.drawRoundRect(rect, dp(8), dp(8), stroke)
            }
            if (vocalRow.mute) {
                text.textSize = dp(13)
                text.color = CryptColors.RED
                text.textAlign = Paint.Align.LEFT
                canvas.drawText(
                    "muted", firstStep * cellPx + dp(6), top + dp(18), text
                )
                text.textAlign = Paint.Align.CENTER
            }
        }
        // Blocks span their duration, name inside.
        for (block in vocalBlocks) {
            val start = block.startStep
            val end = start + maxOf(1.0, block.durationSteps)
            if (end < firstStep || start > lastStep + 1) continue
            val top = headerPx + (music + block.rowIndex) * cellPx
            val left = (start * cellPx).toFloat() + dp(2)
            val right = (end * cellPx).toFloat() - dp(2)
            fill.color = if (block.muted) 0xFF4A3A5E.toInt()
                else CryptColors.MAGENTA
            rect.set(left, top + dp(6), right, top + cellPx - dp(6))
            canvas.drawRoundRect(rect, dp(10), dp(10), fill)
            stroke.color = CryptColors.PURPLE_BRIGHT
            canvas.drawRoundRect(rect, dp(10), dp(10), stroke)
            val widthDp = (right - left) / density
            if (widthDp > 70) {
                text.textSize = dp(15)
                text.color = CryptColors.TEXT
                text.textAlign = Paint.Align.LEFT
                val maxChars = (widthDp / 9).toInt().coerceAtLeast(3)
                val label = if (block.label.length > maxChars) {
                    block.label.take(maxChars - 1) + "…"
                } else block.label
                canvas.drawText(label, left + dp(8), top + cellPx / 2f + dp(5), text)
                text.textAlign = Paint.Align.CENTER
            }
        }
    }

    /** The highlighted rectangle, over music + vocal rows alike. */
    private fun drawSelection(canvas: Canvas) {
        val sel = selection ?: return
        val left = sel.firstStep * cellPx
        val right = (sel.lastStep + 1) * cellPx
        val top = headerPx + sel.firstRow * cellPx
        val bottom = headerPx + (sel.lastRow + 1) * cellPx
        fill.color = 0x55FFD60A.toInt()
        canvas.drawRect(left, top, right, bottom, fill)
        stroke.color = CryptColors.PLAYHEAD
        stroke.strokeWidth = dp(3)
        canvas.drawRect(left, top, right, bottom, stroke)
        stroke.strokeWidth = dp(2)
    }
}
