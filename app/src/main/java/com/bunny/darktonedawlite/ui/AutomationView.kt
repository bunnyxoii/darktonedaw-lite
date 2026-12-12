package com.bunny.darktonedawlite.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import com.bunny.darktonedawlite.engine.AutoPoint
import com.bunny.darktonedawlite.engine.AutomationLane
import kotlin.math.abs

/**
 * Finger-drawn automation lane: drag across to draw the curve over the
 * song. X = song steps, Y = value (top = most). Our own canvas drawing.
 */
class AutomationView(context: Context) : View(context) {
    var lane: AutomationLane? = null
    var songSteps: Double = 64.0
    var minValue: Float = 0f
    var maxValue: Float = 1f
    var onChanged: (() -> Unit)? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        paint.style = Paint.Style.FILL
        paint.color = DarkColors.PANEL_DARK
        canvas.drawRoundRect(0f, 0f, w, h, 18f, 18f, paint)
        // Bar grid lines.
        paint.color = DarkColors.PURPLE
        paint.strokeWidth = 1.5f
        val bars = (songSteps / 16).toInt().coerceAtLeast(1)
        for (bar in 0..bars) {
            val x = w * bar / bars
            canvas.drawLine(x, 0f, x, h, paint)
        }
        canvas.drawLine(0f, h / 2, w, h / 2, paint)
        val current = lane ?: return
        if (current.points.isEmpty()) {
            paint.color = DarkColors.MUTED
            paint.textSize = 40f
            canvas.drawText("Drag here to draw the curve", 28f, h / 2, paint)
            return
        }
        val path = Path()
        val steps = 96
        for (i in 0..steps) {
            val step = songSteps * i / steps
            val value = current.valueAt(step) ?: minValue
            val x = w * i / steps
            val y = h - (value - minValue) / (maxValue - minValue) * h
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        paint.style = Paint.Style.STROKE
        paint.color = DarkColors.ACCENT
        paint.strokeWidth = 7f
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawPath(path, paint)
        paint.color = android.graphics.Color.WHITE
        paint.strokeWidth = 2.5f
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
        paint.color = DarkColors.ACCENT
        for (point in current.points) {
            val x = (w * point.songStep / songSteps).toFloat()
            val y = h - (point.value - minValue) / (maxValue - minValue) * h
            canvas.drawCircle(x, y, 11f, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val current = lane ?: return false
        if (event.action != MotionEvent.ACTION_DOWN &&
            event.action != MotionEvent.ACTION_MOVE
        ) return true
        val step = (event.x / width.coerceAtLeast(1)) * songSteps
        val value = minValue + (1f - event.y / height.coerceAtLeast(1)) *
            (maxValue - minValue)
        val clamped = value.coerceIn(minValue, maxValue)
        val near = current.points.firstOrNull { abs(it.songStep - step) < songSteps / 48 }
        if (near != null) {
            near.songStep = step.coerceIn(0.0, songSteps)
            near.value = clamped
        } else {
            current.points.add(AutoPoint(step.coerceIn(0.0, songSteps), clamped))
        }
        current.points.sortBy { it.songStep }
        invalidate()
        onChanged?.invoke()
        return true
    }
}
