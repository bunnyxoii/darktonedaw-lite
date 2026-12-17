package com.bunny.darktonedawlite.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import com.bunny.darktonedawlite.engine.GridSelection
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.StepInputMode
import com.bunny.darktonedawlite.engine.StepInputState
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalGridRows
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
    var onVocalBlockTap: ((clip: VocalClip, row: Int, step: Int) -> Unit)? = null
    var onVocalEmptyTap: ((row: Int, step: Int) -> Unit)? = null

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

    /** Music rows + vocal rows. */
    fun totalRows(): Int =
        (pattern?.channels?.size ?: 0) + (project?.vocalTracks?.size ?: 0)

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
                val cell = cellAt(e.x, e.y) ?: return false
                tapCell(cell.first, cell.second)
                return true
            }
            override fun onLongPress(e: MotionEvent) {
                if (selectMode || pasteTapMode) return
                val cell = cellAt(e.x, e.y) ?: return
                val musicRows = pattern?.channels?.size ?: 0
                if (cell.first < musicRows) {
                    onLongPress?.invoke(cell.first, cell.second)
                } else {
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

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (selectMode) {
            // Highlight mode: the drag is ours, parents must not
            // scroll the grid out from under the finger.
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    val cell = cellAt(event.x, event.y)
                    if (cell != null) {
                        dragStartRow = cell.first
                        dragStartStep = cell.second
                        selection = GridSelection(
                            cell.first, cell.first, cell.second, cell.second)
                        onSelectionChanged?.invoke(selection!!)
                        invalidate()
                    }
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val cell = cellAt(
                        event.x.coerceIn(0f, shownSteps * cellPx - 1f),
                        event.y.coerceIn(
                            headerPx, headerPx + totalRows() * cellPx - 1f))
                    if (cell != null && dragStartRow >= 0) {
                        selection = GridSelection.between(
                            dragStartRow, dragStartStep,
                            cell.first, cell.second)
                        onSelectionChanged?.invoke(selection!!)
                        invalidate()
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    dragStartRow = -1
                    dragStartStep = -1
                    return true
                }
            }
            return true
        }
        // Let the parent scroll sideways on a drag; taps/holds are ours.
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
        text.textSize = dp(13)
        for (step in firstStep..lastStep) {
            val number = step + 1
            text.color = when {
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
        drawSelection(canvas)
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
}
