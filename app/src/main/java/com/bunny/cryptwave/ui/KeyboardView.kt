package com.bunny.cryptwave.ui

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
    /** V3.8 aftertouch-ish: finger pressure/size + slide while held. */
    var onAftertouch: ((midi: Int, amount: Float) -> Unit)? = null

    private val pointerNotes = mutableMapOf<Int, Int>() // pointerId -> sounding midi
    private val pointerStartY = mutableMapOf<Int, Float>()
    private val pointerAftertouch = mutableMapOf<Int, Float>()
    private val pointerLastX = mutableMapOf<Int, Float>()
    private val pointerLastY = mutableMapOf<Int, Float>()
    private val pressed = mutableSetOf<Int>()
    // Cached white-key list (3.36): hit-testing every move
    // event of every finger used to allocate a fresh list.
    private var cachedWhites: List<Int> = emptyList()
    private var cachedWhitesKey: Int = Int.MIN_VALUE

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
        pointerStartY.clear()
        pointerAftertouch.clear()
        pointerLastX.clear()
        pointerLastY.clear()
        pressed.clear()
        for (midi in notes) onNoteOff?.invoke(midi)
        invalidate()
    }

    /** Whole white keys that fill the width exactly (no cropped key). */
    private fun visibleWhiteCount(): Int =
        KeyboardLayout.synthVisibleWhiteKeys(whiteKeyCount, keyWidthScale)

    private fun whiteMidis(): List<Int> {
        val key = baseMidi * 100000 + whiteKeyCount * 100 +
            (keyWidthScale * 100).toInt()
        if (key == cachedWhitesKey && cachedWhites.isNotEmpty()) {
            return cachedWhites
        }
        val result = mutableListOf<Int>()
        var midi = baseMidi
        // Start on a white key: baseMidi is always a C from the octave control,
        // but guard anyway.
        while (Names.isBlackKey(midi)) midi++
        while (result.size < visibleWhiteCount() && midi <= 127) {
            if (!Names.isBlackKey(midi)) result.add(midi)
            midi++
        }
        cachedWhites = result
        cachedWhitesKey = key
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
        // Exactly fill the width with whole keys: the width scale
        // chooses HOW MANY whole keys (visibleWhiteCount), never
        // a cropped partial key at the right edge.
        return width.toFloat() / whiteCount
    }

    /**
     * Note-letter label inside a key (Bunny: label the keys).
     * Shrinks to fit the key width, rotates up the key when too
     * narrow to read horizontally, and is clipped to the key so
     * it can never overflow into the next key or off the bottom.
     */
    private fun drawKeyLabel(
        canvas: Canvas, midi: Int, rect: RectF, black: Boolean,
        color: Int
    ) {
        val label = KeyboardLayout.keyLabel(midi)
        val density = resources.displayMetrics.density
        val keyWidthDp = rect.width() / density
        textPaint.color = color
        textPaint.isFakeBoldText = true
        val rotate = KeyboardLayout.keyLabelNeedsRotation(keyWidthDp, black)
        textPaint.textSize = sp(
            if (rotate) 11f
            else KeyboardLayout.keyLabelSizeSp(keyWidthDp, black)
        )
        if (!rotate) {
            // Shrink further if a big system font still overflows.
            val maxWidth = rect.width() - dp(3f)
            val measured = textPaint.measureText(label)
            if (measured > maxWidth && measured > 0f) {
                textPaint.textSize *= maxWidth / measured
            }
        }
        canvas.save()
        canvas.clipRect(rect)
        if (rotate) {
            canvas.translate(rect.centerX(), rect.bottom - dp(6f))
            canvas.rotate(-90f)
            canvas.drawText(label, 0f, textPaint.textSize * 0.35f, textPaint)
        } else {
            canvas.drawText(
                label, rect.centerX(), rect.bottom - dp(9f), textPaint
            )
        }
        canvas.restore()
        textPaint.isFakeBoldText = false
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
        val blackH = height * KeyboardLayout.BLACK_KEY_HEIGHT_FRACTION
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
        pointerStartY[pointerId] = y
        pointerLastX[pointerId] = x
        pointerLastY[pointerId] = y
        if (pressed.add(midi)) {
            onNoteOn?.invoke(midi, velocityForY(y))
        }
        invalidate()
    }

    /** Move one finger, sounding every key it crosses.
     *  Fast slides used to skip keys between touch samples
     *  (only the latest point was hit-tested); now the path
     *  from the last point is walked in small steps so each
     *  crossed key gets its note-on/off in order (3.36). */
    private fun pointerMove(
        pointerId: Int, x: Float, y: Float,
        pressure: Float = 0f, size: Float = 0f
    ) {
        val lastX = pointerLastX[pointerId]
        val lastY = pointerLastY[pointerId]
        pointerLastX[pointerId] = x
        pointerLastY[pointerId] = y
        if (lastX != null && lastY != null && width > 0) {
            val whites = whiteMidis()
            val whiteW = if (whites.isNotEmpty()) {
                whiteKeyWidth(whites.size)
            } else 0f
            val stepPx = maxOf(4f, whiteW / 3f)
            val dx = x - lastX
            val dy = y - lastY
            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
            val steps = (dist / stepPx).toInt().coerceIn(0, 96)
            for (k in 1..steps) {
                val t = k.toFloat() / (steps + 1)
                pointerMovePoint(
                    pointerId, lastX + dx * t, lastY + dy * t,
                    pressure, size
                )
            }
        }
        pointerMovePoint(pointerId, x, y, pressure, size)
    }

    private fun pointerMovePoint(
        pointerId: Int, x: Float, y: Float,
        pressure: Float = 0f, size: Float = 0f
    ) {
        val current = pointerNotes[pointerId] ?: return
        val raw = hitTest(x, y) ?: return
        val midi = snapToScale(raw)
        if (midi == current) {
            // Aftertouch-ish: pressing harder (pressure/touch size
            // where the phone reports it) or sliding down the held
            // key opens the sound up.
            val slide = if (height > 0) {
                ((y - (pointerStartY[pointerId] ?: y)) / height)
                    .coerceIn(0f, 1f)
            } else 0f
            val amount = maxOf(
                (pressure - 0.35f).coerceIn(0f, 1f),
                (size * 1.6f).coerceIn(0f, 1f),
                slide
            )
            // 3.36: only report real changes. Every move
            // event of every finger used to flood the audio
            // lock with aftertouch; notes are never throttled.
            val last = pointerAftertouch[pointerId] ?: -1f
            if (kotlin.math.abs(amount - last) >= 0.03f) {
                pointerAftertouch[pointerId] = amount
                onAftertouch?.invoke(current, amount)
            }
            return
        }
        pointerStartY[pointerId] = y
        pointerAftertouch.remove(pointerId)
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
        pointerStartY.remove(pointerId)
        pointerAftertouch.remove(pointerId)
        pointerLastX.remove(pointerId)
        pointerLastY.remove(pointerId)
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
                    val pid = event.getPointerId(i)
                    // Batched historical points first, in order:
                    // a fast slide crosses keys inside one event.
                    for (h in 0 until event.historySize) {
                        pointerMove(
                            pid,
                            event.getHistoricalX(i, h),
                            event.getHistoricalY(i, h),
                            runCatching {
                                event.getHistoricalPressure(i, h)
                            }.getOrDefault(0f),
                            runCatching {
                                event.getHistoricalSize(i, h)
                            }.getOrDefault(0f)
                        )
                    }
                    pointerMove(
                        pid, event.getX(i), event.getY(i),
                        runCatching { event.getPressure(i) }.getOrDefault(0f),
                        runCatching { event.getSize(i) }.getOrDefault(0f)
                    )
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
        val blackH = height * KeyboardLayout.BLACK_KEY_HEIGHT_FRACTION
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
            // Note letter at the bottom of the white key
            // (C4 on every C), dark on white, readable.
            if (showLabels) {
                drawKeyLabel(
                    canvas, midi, rect, black = false,
                    color = if (pressed.contains(midi)) {
                        CryptColors.TEXT
                    } else {
                        CryptColors.PANEL
                    }
                )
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
            // Sharp name on every black key, bright on black,
            // shrunk/rotated to fit narrow keys (never hidden).
            if (showLabels) {
                drawKeyLabel(
                    canvas, midi, rect, black = true,
                    color = CryptColors.TEXT
                )
            }
        }
    }
}
