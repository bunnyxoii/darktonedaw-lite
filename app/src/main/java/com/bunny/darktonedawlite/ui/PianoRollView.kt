package com.bunny.darktonedawlite.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.util.TypedValue
import android.view.View
import android.os.Handler
import android.os.Looper
import com.bunny.darktonedawlite.engine.Channel
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import kotlin.math.abs
import kotlin.math.floor

/**
 * Piano roll for one channel of one pattern.
 *
 * - Tap an empty square: add a note there (length = [newNoteLength]).
 * - Tap a note: delete it.
 * - Drag a note: move it (snaps to steps and semitones).
 * - Rows in the chosen scale are tinted purple, the root row red-tinted,
 *   black-key rows darker, so melodies are easy to place.
 * - [startStep]/[visibleSteps] page through long patterns;
 *   [topMidi]/[visibleRows] scroll through pitches (buttons in the activity).
 * - [playheadStep] draws the moving playhead line (-1 = hidden).
 */
class PianoRollView(context: Context) : View(context) {

    var pattern: Pattern? = null
    var channel: Channel? = null
    var startStep: Int = 0
    var visibleSteps: Int = 16
    var fullSteps: Int = 64
    var topMidi: Int = 83 // bottom row = topMidi - visibleRows + 1 = 60 (C4)
    var visibleRows: Int = 24
    var rootPc: Int = 0
    var scaleIntervals: Set<Int> = Names.SCALES[0].second
    var newNoteLength: Double = 2.0
    var playheadStep: Double = -1.0

    var onChanged: (() -> Unit)? = null
    var onPreviewNote: ((midi: Int) -> Unit)? = null
    /** Long-press a note: adjust that block only. */
    var onEditNote: ((note: NoteEvent) -> Unit)? = null
    /** Colour for this channel's notes. */
    var noteColor: Int = DarkColors.PURPLE_BRIGHT
    /** Ghost notes: other channels faintly behind, to write against. */
    var showGhosts: Boolean = true

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1f }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    private var downX = 0f
    private var downY = 0f
    private var downNote: NoteEvent? = null
    private var dragging = false
    private var dragStep = 0
    private var dragMidi = 60
    private val longPressHandler = Handler(Looper.getMainLooper())
    private var longPressFired = false
    private val longPressRunnable = Runnable {
        val note = downNote
        if (note != null && !dragging) {
            longPressFired = true
            onEditNote?.invoke(note)
        }
    }

    private fun sp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)
    private fun dp(value: Float): Float = value * resources.displayMetrics.density
    private fun gutter(): Float = dp(56f)

    fun refresh() {
        invalidate()
    }

    private fun cellW(): Float {
        val usable = width - gutter()
        return if (visibleSteps > 0) usable / visibleSteps else usable
    }

    private fun cellH(): Float = if (visibleRows > 0) height.toFloat() / visibleRows else height.toFloat()

    private fun stepAt(x: Float): Int {
        val cw = cellW()
        if (cw <= 0f) return startStep
        return startStep + floor(((x - gutter()) / cw).toDouble()).toInt()
    }

    private fun midiAt(y: Float): Int {
        val ch = cellH()
        if (ch <= 0f) return topMidi
        return topMidi - floor((y / ch).toDouble()).toInt()
    }

    private fun noteAt(step: Int, midi: Int): NoteEvent? {
        val ch = channel ?: return null
        return ch.notes.firstOrNull { note ->
            note.midi == midi && step.toDouble() >= note.startStep &&
                step.toDouble() < note.startStep + note.lengthSteps
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val pat = pattern ?: return true
        val ch = channel ?: return true
        parent?.requestDisallowInterceptTouchEvent(true)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                dragging = false
                val step = stepAt(event.x)
                val midi = midiAt(event.y)
                downNote = if (event.x >= gutter()) noteAt(step, midi) else null
                dragStep = step
                dragMidi = midi
                longPressFired = false
                if (downNote != null) {
                    longPressHandler.postDelayed(longPressRunnable, 450)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (downNote != null &&
                    (abs(event.x - downX) > dp(14f) || abs(event.y - downY) > dp(14f))
                ) {
                    dragging = true
                }
                if (dragging) {
                    longPressHandler.removeCallbacks(longPressRunnable)
                    dragStep = stepAt(event.x).coerceIn(0, maxOf(0, fullSteps - 1))
                    dragMidi = midiAt(event.y).coerceIn(0, 127)
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP -> {
                longPressHandler.removeCallbacks(longPressRunnable)
                if (longPressFired) {
                    longPressFired = false
                    downNote = null
                    dragging = false
                    invalidate()
                    return true
                }
                val step = stepAt(event.x)
                val midi = midiAt(event.y)
                when {
                    dragging && downNote != null -> {
                        val note = downNote!!
                        note.startStep = dragStep.toDouble()
                        note.midi = dragMidi
                        onChanged?.invoke()
                        onPreviewNote?.invoke(dragMidi)
                    }
                    event.x < gutter() -> {
                        // Tapped the note-name gutter: just hear that pitch.
                        onPreviewNote?.invoke(midi.coerceIn(0, 127))
                    }
                    downNote != null -> {
                        ch.notes.remove(downNote)
                        onChanged?.invoke()
                    }
                    step in 0 until fullSteps && midi in 0..127 -> {
                        // Do not stack a second note on the same square.
                        if (noteAt(step, midi) == null) {
                            ch.notes.add(
                                NoteEvent(step.toDouble(), newNoteLength, midi, 0.9f)
                            )
                            onChanged?.invoke()
                            onPreviewNote?.invoke(midi)
                        }
                    }
                }
                downNote = null
                dragging = false
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                longPressHandler.removeCallbacks(longPressRunnable)
                downNote = null
                dragging = false
                invalidate()
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pat = pattern
        val ch = channel
        if (width <= 0 || height <= 0) return
        val cw = cellW()
        val chH = cellH()
        val g = gutter()

        // Background.
        fillPaint.color = DarkColors.PANEL_DARK
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fillPaint)

        // Rows.
        for (row in 0 until visibleRows) {
            val midi = topMidi - row
            val top = row * chH
            val pc = ((midi % 12) + 12) % 12
            fillPaint.color = when {
                pc == rootPc -> 0xFF3A0E22.toInt() // root row, red tint
                Names.inScale(midi, rootPc, scaleIntervals) -> 0xFF241040.toInt()
                Names.isBlackKey(midi) -> 0xFF0A0414.toInt()
                else -> 0xFF140826.toInt()
            }
            canvas.drawRect(g, top, width.toFloat(), top + chH, fillPaint)
            // Gutter label for C notes and the root note.
            if (pc == 0 || pc == rootPc) {
                textPaint.textSize = sp(15f)
                textPaint.color = if (pc == rootPc) DarkColors.RED else DarkColors.MUTED
                canvas.drawText(Names.noteName(midi), g / 2f, top + chH * 0.72f, textPaint)
            }
            linePaint.color = 0xFF2A1450.toInt()
            canvas.drawLine(g, top, width.toFloat(), top, linePaint)
        }

        // Step columns; every 4th step (a beat) is brighter.
        for (i in 0..visibleSteps) {
            val step = startStep + i
            val x = g + i * cw
            linePaint.color = when {
                pat != null && step >= pat.lengthSteps -> 0xFF1A0B2E.toInt()
                step % 16 == 0 -> DarkColors.PURPLE_BRIGHT
                step % 4 == 0 -> DarkColors.PURPLE
                else -> 0xFF2A1450.toInt()
            }
            linePaint.strokeWidth = if (step % 4 == 0) 2f else 1f
            canvas.drawLine(x, 0f, x, height.toFloat(), linePaint)
        }
        linePaint.strokeWidth = 1f

        // Ghost notes from other channels (faint, behind).
        if (pat != null && ch != null && showGhosts) {
            for (other in pat.channels) {
                if (other === ch) continue
                for (note in other.notes) {
                    val row = topMidi - note.midi
                    if (row < 0 || row >= visibleRows) continue
                    if (note.startStep + note.lengthSteps <= startStep ||
                        note.startStep >= startStep + visibleSteps
                    ) continue
                    val left = g + ((note.startStep - startStep) * cw).toFloat()
                    val right = g + ((note.startStep + note.lengthSteps - startStep) * cw).toFloat()
                    fillPaint.color = 0x553A2A55
                    canvas.drawRoundRect(
                        RectF(left, row * chH + 2f, maxOf(right, left + dp(8f)), (row + 1) * chH - 2f),
                        dp(4f), dp(4f), fillPaint
                    )
                }
            }
        }

        // Notes.
        if (pat != null && ch != null) {
            for (note in ch.notes) {
                val row = topMidi - note.midi
                if (row < 0 || row >= visibleRows) continue
                val noteStart = note.startStep
                val noteEnd = note.startStep + note.lengthSteps
                if (noteEnd <= startStep || noteStart >= startStep + visibleSteps) continue
                val left = g + ((noteStart - startStep) * cw).toFloat()
                val right = g + ((noteEnd - startStep) * cw).toFloat()
                val top = row * chH + 1f
                val bottom = (row + 1) * chH - 1f
                val isDragged = dragging && note === downNote
                val rect = if (isDragged) {
                    val dRow = topMidi - dragMidi
                    RectF(
                        g + (dragStep - startStep) * cw,
                        dRow * chH + 1f,
                        g + (dragStep - startStep + note.lengthSteps.toFloat()) * cw,
                        (dRow + 1) * chH - 1f
                    )
                } else {
                    RectF(left, top, maxOf(right, left + dp(10f)), bottom)
                }
                fillPaint.color = if (isDragged) DarkColors.RED else noteColor
                canvas.drawRoundRect(rect, dp(4f), dp(4f), fillPaint)
                linePaint.color = DarkColors.MAGENTA
                linePaint.style = Paint.Style.STROKE
                canvas.drawRoundRect(rect, dp(4f), dp(4f), linePaint)
                linePaint.style = Paint.Style.FILL
                if (note.hasBlockAdjustments()) {
                    textPaint.textSize = sp(16f)
                    textPaint.color = DarkColors.PLAYHEAD
                    textPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText("★", rect.right - dp(3f), rect.centerY() + sp(6f), textPaint)
                    textPaint.textAlign = Paint.Align.CENTER
                }
                if (rect.width() >= dp(44f)) {
                    textPaint.textSize = sp(14f)
                    textPaint.color = DarkColors.TEXT
                    textPaint.textAlign = Paint.Align.LEFT
                    canvas.drawText(
                        Names.noteName(note.midi),
                        rect.left + dp(5f),
                        rect.centerY() + sp(5f),
                        textPaint
                    )
                    textPaint.textAlign = Paint.Align.CENTER
                }
            }
        }

        // Playhead.
        if (playheadStep >= startStep && playheadStep < startStep + visibleSteps) {
            val x = g + ((playheadStep - startStep) * cw).toFloat()
            linePaint.color = DarkColors.PLAYHEAD
            linePaint.strokeWidth = dp(3f)
            canvas.drawLine(x, 0f, x, height.toFloat(), linePaint)
            linePaint.strokeWidth = 1f
        }
    }
}
