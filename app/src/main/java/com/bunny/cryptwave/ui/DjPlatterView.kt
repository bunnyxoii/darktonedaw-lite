package com.bunny.cryptwave.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import com.bunny.cryptwave.engine.DjDeck
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * One digital turntable (Bunny, Dec 19): a big vinyl platter at
 * the bottom of the DJ tab. It turns while the deck plays, the
 * marker shows where she is in the track, and dragging it round
 * scratches — her finger's movement moves the audio, forwards
 * or backwards, and letting go hands it back to Play.
 */
class DjPlatterView(context: Context) : View(context) {

    var deck: DjDeck? = null
    var accent: Int = CryptColors.PURPLE_BRIGHT
    /** Scratch velocity in audio frames per output frame. */
    var onScratch: ((Double?) -> Unit)? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var lastAngle: Double? = null
    private var lastTimeMs: Long = 0L
    private var smoothedVelocity: Double = 0.0

    init {
        isClickable = true
        contentDescription = "Turntable platter. Drag round to scratch."
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val cx = width / 2.0
        val cy = height / 2.0
        val dx = event.x - cx
        val dy = event.y - cy
        if (dx * dx + dy * dy < 24.0 * 24.0 &&
            event.action == MotionEvent.ACTION_DOWN
        ) {
            // Centre label: not a scratch grab.
            return false
        }
        val angle = atan2(dy, dx)
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastAngle = angle
                lastTimeMs = event.eventTime
                smoothedVelocity = 0.0
                onScratch?.invoke(0.0)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val previous = lastAngle ?: angle
                var delta = angle - previous
                while (delta > PI) delta -= 2 * PI
                while (delta < -PI) delta += 2 * PI
                val dtMs = (event.eventTime - lastTimeMs)
                    .coerceIn(1L, 200L)
                // One platter turn = 1.8 s of audio at 33 rpm.
                val movedFrames = delta / (2 * PI) * 1.8 * 48000.0
                val velocity = movedFrames / (dtMs / 1000.0 * 48000.0)
                smoothedVelocity =
                    smoothedVelocity * 0.55 + velocity * 0.45
                lastAngle = angle
                lastTimeMs = event.eventTime
                onScratch?.invoke(
                    smoothedVelocity.coerceIn(-8.0, 8.0))
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                lastAngle = null
                onScratch?.invoke(null)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) / 2f - 6f
        if (radius <= 10f) return
        val current = deck
        val playing = current?.playing == true
        val scratching = current?.scratching == true

        // Platter rim + vinyl.
        paint.style = Paint.Style.FILL
        paint.color = CryptColors.PANEL_GLASS
        canvas.drawCircle(cx, cy, radius, paint)
        paint.color = 0xFF0A0A12.toInt()
        canvas.drawCircle(cx, cy, radius * 0.94f, paint)
        // Grooves.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        for (ring in 1..7) {
            paint.color = Color.argb(
                70, 255, 255, 255)
            canvas.drawCircle(
                cx, cy, radius * (0.42f + ring * 0.07f), paint)
        }
        // Progress ring: how far through the track she is.
        val progress = current?.progress ?: 0.0
        paint.strokeWidth = radius * 0.055f
        paint.color = CryptColors.ACCENT_SOFT
        canvas.drawArc(
            RectF(cx - radius * 0.97f, cy - radius * 0.97f,
                cx + radius * 0.97f, cy + radius * 0.97f),
            -90f, 360f, false, paint)
        paint.color = accent
        canvas.drawArc(
            RectF(cx - radius * 0.97f, cy - radius * 0.97f,
                cx + radius * 0.97f, cy + radius * 0.97f),
            -90f, (360.0 * progress).toFloat(), false, paint)
        // Spinning marker dot + line to the label.
        val angle = current?.platterAngle ?: 0.0
        val markerX = cx + cos(angle).toFloat() * radius * 0.82f
        val markerY = cy + sin(angle).toFloat() * radius * 0.82f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = radius * 0.035f
        paint.color = accent
        canvas.drawLine(cx, cy, markerX, markerY, paint)
        paint.style = Paint.Style.FILL
        paint.color = if (scratching) CryptColors.RED else accent
        canvas.drawCircle(markerX, markerY, radius * 0.07f, paint)
        // Centre label.
        paint.color = if (playing) CryptColors.PURPLE
            else CryptColors.PANEL
        canvas.drawCircle(cx, cy, radius * 0.34f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = accent
        canvas.drawCircle(cx, cy, radius * 0.34f, paint)
        paint.style = Paint.Style.FILL
        paint.color = CryptColors.TEXT
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = radius * 0.20f
        paint.isFakeBoldText = true
        canvas.drawText(
            current?.deckName?.removePrefix("Deck ") ?: "?",
            cx, cy + radius * 0.07f, paint)
        paint.isFakeBoldText = false
        paint.textSize = radius * 0.11f
        paint.color = CryptColors.MUTED
        canvas.drawText(
            when {
                current?.track == null -> "empty"
                scratching -> "scratch"
                playing -> "playing"
                else -> "paused"
            },
            cx, cy + radius * 0.22f, paint)
    }
}
