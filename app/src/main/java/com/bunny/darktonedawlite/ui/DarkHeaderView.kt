package com.bunny.darktonedawlite.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import kotlin.math.sin

/**
 * StaticBlack DAW Lite header art, drawn by us in code: a crescent moon over a
 * glowing waveform in a dark crypt arch. No third-party art.
 */
class DarkHeaderView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        // Rich dark gradient sky.
        paint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(DarkColors.BG_TOP, DarkColors.BG, 0xFF050208.toInt()),
            null, Shader.TileMode.CLAMP
        )
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(RectF(0f, 0f, w, h), 28f, 28f, paint)
        paint.shader = null
        // Stars.
        paint.color = 0xCCFFFFFF.toInt()
        var seed = 1234567
        fun rnd(): Float {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            return seed / 2147483648f
        }
        for (i in 0 until 70) {
            val x = rnd() * w
            val y = rnd() * h * 0.72f
            paint.alpha = (90 + rnd() * 150).toInt()
            canvas.drawCircle(x, y, 1.2f + rnd() * 1.8f, paint)
        }
        paint.alpha = 255
        // Crescent moon with glow.
        val moonX = w * 0.80f
        val moonY = h * 0.34f
        val moonR = h * 0.24f
        paint.color = DarkColors.ACCENT
        paint.alpha = 36
        canvas.drawCircle(moonX, moonY, moonR * 1.9f, paint)
        paint.alpha = 70
        canvas.drawCircle(moonX, moonY, moonR * 1.45f, paint)
        paint.alpha = 255
        paint.color = 0xFFF3E9FF.toInt()
        canvas.drawCircle(moonX, moonY, moonR, paint)
        paint.color = DarkColors.BG_TOP
        canvas.drawCircle(moonX + moonR * 0.45f, moonY - moonR * 0.28f, moonR * 0.88f, paint)
        // Crypt arch silhouette.
        paint.color = 0xE60A0314.toInt()
        val arch = Path()
        arch.moveTo(0f, h)
        arch.lineTo(0f, h * 0.62f)
        arch.quadTo(w * 0.16f, h * 0.30f, w * 0.34f, h * 0.62f)
        arch.lineTo(w * 0.34f, h)
        arch.close()
        canvas.drawPath(arch, paint)
        val arch2 = Path()
        arch2.moveTo(w * 0.58f, h)
        arch2.lineTo(w * 0.58f, h * 0.70f)
        arch2.quadTo(w * 0.76f, h * 0.44f, w * 0.94f, h * 0.70f)
        arch2.lineTo(w * 0.94f, h)
        arch2.close()
        canvas.drawPath(arch2, paint)
        // Glowing waveform across the bottom.
        val wave = Path()
        val midY = h * 0.82f
        var x = 0f
        while (x <= w) {
            val t = x / w
            val amp = h * 0.13f * (0.25f + 0.75f * sin(t * Math.PI).toFloat())
            val y = midY + sin(t * 46.0).toFloat() * amp *
                (0.55f + 0.45f * sin(t * 9.0).toFloat())
            if (x == 0f) wave.moveTo(x, y) else wave.lineTo(x, y)
            x += 4f
        }
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = DarkColors.ACCENT
        paint.alpha = 70
        paint.strokeWidth = 11f
        canvas.drawPath(wave, paint)
        paint.alpha = 255
        paint.strokeWidth = 4.5f
        canvas.drawPath(wave, paint)
        paint.color = Color.WHITE
        paint.strokeWidth = 1.6f
        canvas.drawPath(wave, paint)
        // Title.
        paint.style = Paint.Style.FILL
        paint.color = DarkColors.TEXT
        paint.textSize = h * 0.30f
        paint.isFakeBoldText = true
        paint.setShadowLayer(18f, 0f, 0f, DarkColors.ACCENT)
        canvas.drawText("StaticBlack DAW Lite", w * 0.045f, h * 0.42f, paint)
        paint.textSize = h * 0.19f
        paint.color = DarkColors.ACCENT
        canvas.drawText("STUDIO", w * 0.05f, h * 0.66f, paint)
        paint.clearShadowLayer()
        paint.isFakeBoldText = false
    }
}
