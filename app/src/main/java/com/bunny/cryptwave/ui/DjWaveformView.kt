package com.bunny.cryptwave.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import com.bunny.cryptwave.engine.DjDeck

/**
 * Waveform overview for a deck (3.31): the whole track as
 * peaks, playhead line, cue / hot-cue / loop markers.
 * Tap or drag to jump to that place in the track.
 */
class DjWaveformView(context: Context) : View(context) {
    var deck: DjDeck? = null
    var accent: Int = CryptColors.PURPLE_BRIGHT
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isClickable = true
        contentDescription =
            "Track waveform. Tap or drag to jump in the track."
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val current = deck ?: return false
        if (current.track == null || width <= 0) return false
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                current.seekFraction(
                    (event.x / width).toDouble().coerceIn(0.0, 1.0))
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 10f || h <= 10f) return
        paint.style = Paint.Style.FILL
        paint.color = CryptColors.PANEL_GLASS
        canvas.drawRect(0f, 0f, w, h, paint)
        val current = deck
        val track = current?.track
        if (current == null || track == null) {
            paint.color = CryptColors.MUTED
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = h * 0.32f
            canvas.drawText("no track — tap Load", w / 2f,
                h * 0.62f, paint)
            return
        }
        val peaks = track.peaks(120)
        val barW = w / peaks.size
        val mid = h / 2f
        // Loop region shading.
        val loopIn = current.loopInFrames
        val loopOut = current.loopOutFrames
        if (current.loopRegionOn && loopIn != null &&
            loopOut != null && track.frames > 0) {
            paint.color = CryptColors.ACCENT_SOFT
            canvas.drawRect(
                (loopIn / track.frames * w).toFloat(), 0f,
                (loopOut / track.frames * w).toFloat(), h, paint)
        }
        for (i in peaks.indices) {
            val played = i.toDouble() / peaks.size <=
                current.progress
            paint.color = if (played) accent else CryptColors.MUTED
            val half = maxOf(1.5f, peaks[i] * mid * 0.92f)
            canvas.drawRect(i * barW + 0.5f, mid - half,
                (i + 1) * barW - 0.5f, mid + half, paint)
        }
        fun marker(framesPos: Double, color: Int, widthPx: Float) {
            if (track.frames <= 0) return
            val x = (framesPos / track.frames * w).toFloat()
            paint.color = color
            canvas.drawRect(x - widthPx / 2f, 0f,
                x + widthPx / 2f, h, paint)
        }
        marker(current.cueFrames, CryptColors.RED, 3f)
        current.memoryCueFrames?.let {
            marker(it, CryptColors.ACCENT, 3f)
        }
        for (i in 0 until DjDeck.HOT_CUES) {
            current.hotCue(i)?.let { marker(it, accent, 2f) }
        }
        // Playhead last, on top.
        marker(current.positionFrames, CryptColors.TEXT, 3.5f)
    }
}
