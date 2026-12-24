package com.bunny.cryptwave.engine

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Touch selection that moves WITH the screen (Bunny, Dec 18):
 * highlighting must never trap her on one screenful. While she
 * drags a highlight to the edge of the screen the grid keeps
 * scrolling under her finger — sideways AND up/down, faster the
 * closer to (or past) the edge — so the highlighted area grows
 * across as much of the whole grid as she wants. Two fingers
 * always move the screen, in every mode. And there is a manual
 * way: type the start and end numbers (steps or bars) and tap
 * Select — exact, no dragging needed.
 *
 * All of the deciding math lives here, plain and testable; the
 * view only feeds it finger positions and scrolls what it says.
 */

enum class ManualSelectUnit { STEPS, BARS }

enum class TouchGesture { HIGHLIGHT, TWO_FINGER_PAN, SCROLL_OR_TAP, DRAG_BLOCK }

class ManualSelectResult(
    val selection: GridSelection?,
    val message: String,
    val clamped: Boolean
)

object TouchSelect {

    /**
     * Which gesture wins. Two fingers ALWAYS pan the screen —
     * Select mode on or off, mid-highlight or not — so the screen
     * can always be moved. One finger highlights only in Select
     * mode; otherwise one finger scrolls / taps / edits as always.
     */
    fun gesture(
        selectMode: Boolean,
        pointerCount: Int,
        draggingBlock: Boolean
    ): TouchGesture = when {
        pointerCount >= 2 -> TouchGesture.TWO_FINGER_PAN
        draggingBlock -> TouchGesture.DRAG_BLOCK
        selectMode -> TouchGesture.HIGHLIGHT
        else -> TouchGesture.SCROLL_OR_TAP
    }

    /**
     * Auto-scroll speed for one tick along one axis. [pos] is the
     * finger in grid coordinates, [visibleStart]..[visibleEnd] is
     * the part of the grid actually on screen. Inside the safe
     * middle the speed is 0. Inside the [edgePx] band at either
     * edge the screen scrolls toward that edge, faster the deeper
     * into the band (or past the screen edge) the finger is, up
     * to [maxPerTick]. Works the same sideways and up/down.
     */
    fun edgeVelocity(
        pos: Float,
        visibleStart: Float,
        visibleEnd: Float,
        edgePx: Float,
        maxPerTick: Float
    ): Float {
        if (edgePx <= 0f || maxPerTick <= 0f || visibleEnd <= visibleStart) {
            return 0f
        }
        val leftDepth = (visibleStart + edgePx - pos) / edgePx
        val rightDepth = (pos - (visibleEnd - edgePx)) / edgePx
        return when {
            leftDepth > 0f && leftDepth >= rightDepth ->
                -maxPerTick * leftDepth.coerceIn(0f, 1f)
            rightDepth > 0f ->
                maxPerTick * rightDepth.coerceIn(0f, 1f)
            else -> 0f
        }
    }

    /** The grid cell under a point, clamped onto the grid. */
    fun cellClamped(
        x: Float,
        y: Float,
        cellPx: Float,
        headerPx: Float,
        totalRows: Int,
        shownSteps: Int
    ): Pair<Int, Int> {
        val step = floor((x / cellPx).toDouble()).toInt()
            .coerceIn(0, maxOf(0, shownSteps - 1))
        val row = floor(((y - headerPx) / cellPx).toDouble()).toInt()
            .coerceIn(0, maxOf(0, totalRows - 1))
        return row to step
    }

    /**
     * The highlight from its anchor cell to wherever the finger
     * is now — including cells that only came on screen because
     * the grid auto-scrolled under a held finger. Always clamped
     * to the grid, never smaller than the anchor square.
     */
    fun extend(
        anchorRow: Int,
        anchorStep: Int,
        x: Float,
        y: Float,
        cellPx: Float,
        headerPx: Float,
        totalRows: Int,
        shownSteps: Int
    ): GridSelection {
        val cell = cellClamped(x, y, cellPx, headerPx, totalRows, shownSteps)
        return GridSelection.of(anchorRow, anchorStep, cell.first, cell.second)
    }

    /**
     * Two-finger pan: how far to scroll so the grid follows the
     * fingers. Fingers drag the screen content with them, so the
     * scroll moves opposite to the finger movement.
     */
    fun panScrollDelta(
        prevCenterX: Float,
        prevCenterY: Float,
        centerX: Float,
        centerY: Float
    ): Pair<Float, Float> =
        (prevCenterX - centerX) to (prevCenterY - centerY)

    /**
     * The manual way: type start and end numbers, tap Select.
     * Numbers are the ones printed on the grid (1-based). Steps
     * pick those exact squares; bars pick whole bars
     * ([stepsPerBar] steps each). Every row is highlighted —
     * music and vocal together — so a whole chorus can be copied
     * without dragging. Numbers outside the grid are kept inside
     * it (clamped) and said plainly; typing letters or leaving a
     * box empty changes nothing and says why.
     */
    fun manual(
        startText: String,
        endText: String,
        unit: ManualSelectUnit,
        stepsPerBar: Int,
        totalRows: Int,
        shownSteps: Int
    ): ManualSelectResult {
        if (totalRows <= 0 || shownSteps <= 0) {
            return ManualSelectResult(
                null, "There is no grid to highlight yet.", false
            )
        }
        val startRaw = startText.trim().toIntOrNull()
        val endRaw = endText.trim().toIntOrNull()
        if (startRaw == null || endRaw == null) {
            return ManualSelectResult(
                null,
                "Type a start number and an end number first — " +
                    "numbers only, like the numbers on top of the grid. " +
                    "Nothing was highlighted.",
                false
            )
        }
        // 0 or negative numbers clamp up to 1 (the first
        // square) and the message says so — never an inverted
        // or empty highlight (DarkTone share, Dec 19).
        val spb = stepsPerBar.coerceIn(1, 64)
        val maxNumber = when (unit) {
            ManualSelectUnit.STEPS -> shownSteps
            ManualSelectUnit.BARS ->
                ceil(shownSteps.toDouble() / spb).toInt().coerceAtLeast(1)
        }
        var start = startRaw.coerceIn(1, maxNumber)
        var end = endRaw.coerceIn(1, maxNumber)
        var clamped = start != startRaw || end != endRaw
        if (end < start) {
            val swap = start; start = end; end = swap
            clamped = true
        }
        val firstStep: Int
        val lastStep: Int
        when (unit) {
            ManualSelectUnit.STEPS -> {
                firstStep = start - 1
                lastStep = end - 1
            }
            ManualSelectUnit.BARS -> {
                firstStep = (start - 1) * spb
                lastStep = minOf(end * spb, shownSteps) - 1
            }
        }
        val selection = GridSelection(
            0, totalRows - 1, firstStep, lastStep
        )
        val unitWord = when (unit) {
            ManualSelectUnit.STEPS -> "steps"
            ManualSelectUnit.BARS -> "bars"
        }
        val message = "Highlighted $unitWord $start–$end " +
            "(steps ${firstStep + 1}–${lastStep + 1}, all rows — " +
            "music and vocal together). Tap Copy, Cut or Duplicate." +
            if (clamped) {
                " The numbers were kept inside the grid (1–$maxNumber)."
            } else ""
        return ManualSelectResult(selection, message, clamped)
    }
}
