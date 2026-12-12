package com.bunny.darktonedawlite.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.util.TypedValue
import android.view.View

/**
 * Wide multi-touch piano keyboard.
 *
 * - [whiteKeyCount] controls how wide the keys are (fewer keys = wider keys):
 *   7 = 1 octave, 11 = about 1.5 octaves, 14 = 2 octaves.
 * - [baseMidi] is the C at the left edge (octave shift changes it).
 * - Scale-lock: notes outside the chosen scale snap to the nearest scale note;
 *   scale notes get a purple dot so the scale is easy to see.
 * - Velocity comes from where on the key you touch: high on the key = softer,
 *   low on the key = louder.
 * - Multi-touch with glissando (slide across keys).
 */
class KeyboardView(context: Context) : View(context) {

    var baseMidi: Int = 60 // C4
    var whiteKeyCount: Int = 14
    /** Key-width zoom: 1.0 = keys exactly fill the width for [whiteKeyCount]
     *  keys; larger = wider keys (fewer fit), smaller = narrower keys. */
    var keyWidthScale: Float = 1.0f
    var showLabels: Boolean = true
    var scaleLock: Boolean = false
    var rootPc: Int = 0
    var scaleIntervals: Set<Int> = Names.SCALES[0].second

    var onNoteOn: ((midi: Int, velocity: Float) -> Unit)? = null
    var onNoteOff: ((midi: Int) -> Unit)? = null

    private val pointerNotes = mutableMapOf<Int, Int>() // pointerId -> sounding midi
    private val pressed = mutableSetOf<Int>()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun sp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)
    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    fun refresh() {
        invalidate()
    }

    /** Release every sounding note (e.g. when leaving the Keys tab). */
    fun releaseAll() {
        val notes = pressed.toList()
        pointerNotes.clear()
        pressed.clear()
        for (midi in notes) onNoteOff?.invoke(midi)
        invalidate()
    }

    private fun whiteMidis(): List<Int> {
        val result = mutableListOf<Int>()
        var midi = baseMidi
        // Start on a white key: baseMidi is always a C from the octave control,
        // but guard anyway.
        while (Names.isBlackKey(midi)) midi++
        while (result.size < whiteKeyCount && midi <= 127) {
            if (!Names.isBlackKey(midi)) result.add(midi)
            midi++
        }
        return result
    }

    private fun snapToScale(midi: Int): Int {
        if (!scaleLock) return midi
        if (Names.inScale(midi, rootPc, scaleIntervals)) return midi
        for (distance in 1..6) {
            val lower = midi - distance
            if (lower >= 0 && Names.inScale(lower, rootPc, scaleIntervals)) return lower
            val upper = midi + distance
            if (upper <= 127 && Names.inScale(upper, rootPc, scaleIntervals)) return upper
        }
        return midi
    }

    private fun whiteKeyWidth(whiteCount: Int): Float {
        if (whiteCount <= 0 || width <= 0) return 0f
        return width.toFloat() / whiteCount * keyWidthScale.coerceIn(0.5f, 2.0f)
    }

    private fun velocityForY(y: Float): Float {
        if (height <= 0) return 0.9f
        val fraction = (y / height.toFloat()).coerceIn(0f, 1f)
        // High on the key = softer (0.35), low on the key = louder (1.0).
        return (0.35f + 0.65f * fraction).coerceIn(0.05f, 1f)
    }

    /** Which midi note is under this point (before scale snapping), or null. */
    private fun hitTest(x: Float, y: Float): Int? {
        if (width <= 0 || height <= 0) return null
        val whites = whiteMidis()
        if (whites.isEmpty()) return null
        val whiteW = whiteKeyWidth(whites.size)
        val blackW = whiteW * 0.62f
        val blackH = height * 0.62f
        if (y < blackH) {
            for (i in whites.indices) {
                val whiteMidi = whites[i]
                val pc = ((whiteMidi % 12) + 12) % 12
                // Black key exists above C, D, F, G, A.
                if (pc == 0 || pc == 2 || pc == 5 || pc == 7 || pc == 9) {
                    val centerX = (i + 1) * whiteW
                    if (x >= centerX - blackW / 2f && x <= centerX + blackW / 2f) {
                        val blackMidi = whiteMidi + 1
                        if (blackMidi <= 127) return blackMidi
                    }
                }
            }
        }
        if (whiteW <= 0f) return null
        val index = (x / whiteW).toInt()
        if (index !in whites.indices) return null
        return whites[index]
    }

    private fun pointerDown(pointerId: Int, x: Float, y: Float) {
        val raw = hitTest(x, y) ?: return
        val midi = snapToScale(raw)
        pointerNotes[pointerId] = midi
        if (pressed.add(midi)) {
            onNoteOn?.invoke(midi, velocityForY(y))
        }
        invalidate()
    }

    private fun pointerMove(pointerId: Int, x: Float, y: Float) {
        val current = pointerNotes[pointerId] ?: return
        val raw = hitTest(x, y) ?: return
        val midi = snapToScale(raw)
        if (midi == current) return
        pointerNotes[pointerId] = midi
        if (!pointerNotes.values.contains(current)) {
            pressed.remove(current)
            onNoteOff?.invoke(current)
        }
        if (pressed.add(midi)) {
            onNoteOn?.invoke(midi, velocityForY(y))
        }
        invalidate()
    }

    private fun pointerUp(pointerId: Int) {
        val midi = pointerNotes.remove(pointerId) ?: return
        if (!pointerNotes.values.contains(midi)) {
            pressed.remove(midi)
            onNoteOff?.invoke(midi)
        }
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                pointerDown(event.getPointerId(index), event.getX(index), event.getY(index))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    pointerMove(event.getPointerId(i), event.getX(i), event.getY(i))
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                pointerUp(event.getPointerId(event.actionIndex))
            }
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val whites = whiteMidis()
        if (whites.isEmpty() || width <= 0 || height <= 0) return
        val whiteW = whiteKeyWidth(whites.size)
        val blackW = whiteW * 0.62f
        val blackH = height * 0.62f
        val corner = dp(6f)

        // White keys.
        for (i in whites.indices) {
            val midi = whites[i]
            val rect = RectF(i * whiteW + 1f, 0f, (i + 1) * whiteW - 1f, height.toFloat())
            fillPaint.color = if (pressed.contains(midi)) CryptColors.RED else CryptColors.KEY_WHITE
            canvas.drawRoundRect(rect, corner, corner, fillPaint)
            strokePaint.color = CryptColors.PURPLE
            canvas.drawRoundRect(rect, corner, corner, strokePaint)

            // Scale dot.
            if (scaleLock && Names.inScale(midi, rootPc, scaleIntervals)) {
                dotPaint.color = if (pressed.contains(midi)) CryptColors.TEXT else CryptColors.PURPLE
                canvas.drawCircle(rect.centerX(), height - dp(52f), dp(6f), dotPaint)
            }
            // Note label, big and readable (can be turned off).
            if (showLabels) {
                textPaint.textSize = sp(16f)
                textPaint.color =
                    if (pressed.contains(midi)) CryptColors.TEXT else CryptColors.PANEL
                canvas.drawText(Names.noteName(midi), rect.centerX(), height - dp(14f), textPaint)
            }
        }

        // Black keys on top.
        for (i in whites.indices) {
            val whiteMidi = whites[i]
            val pc = ((whiteMidi % 12) + 12) % 12
            if (pc != 0 && pc != 2 && pc != 5 && pc != 7 && pc != 9) continue
            val midi = whiteMidi + 1
            if (midi > 127) continue
            val centerX = (i + 1) * whiteW
            val rect = RectF(centerX - blackW / 2f, 0f, centerX + blackW / 2f, blackH)
            fillPaint.color = if (pressed.contains(midi)) CryptColors.RED else CryptColors.KEY_BLACK
            canvas.drawRoundRect(rect, corner, corner, fillPaint)
            strokePaint.color = CryptColors.PURPLE_BRIGHT
            canvas.drawRoundRect(rect, corner, corner, strokePaint)
            if (scaleLock && Names.inScale(midi, rootPc, scaleIntervals)) {
                dotPaint.color = CryptColors.PURPLE_BRIGHT
                canvas.drawCircle(rect.centerX(), blackH - dp(34f), dp(5f), dotPaint)
            }
            if (showLabels && blackW >= dp(40f)) {
                textPaint.textSize = sp(13f)
                textPaint.color = CryptColors.MUTED
                canvas.drawText(Names.noteName(midi), rect.centerX(), blackH - dp(10f), textPaint)
            }
        }
    }
}
