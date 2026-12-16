package com.bunny.darktonedawlite.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.StepInputMode
import com.bunny.darktonedawlite.engine.StepInputState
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
        val rows = pattern?.channels?.size ?: 0
        setMeasuredDimension(
            (shownSteps * cellPx).toInt(),
            (headerPx + rows * cellPx).toInt()
        )
    }

    private fun cellAt(x: Float, y: Float): Pair<Int, Int>? {
        val rows = pattern?.channels?.size ?: return null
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
                onToggle?.invoke(cell.first, cell.second)
                return true
            }
            override fun onLongPress(e: MotionEvent) {
                val cell = cellAt(e.x, e.y) ?: return
                onLongPress?.invoke(cell.first, cell.second)
            }
        }
    )

    override fun onTouchEvent(event: MotionEvent): Boolean {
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
        if (lastRow < firstRow) return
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
}
