package com.bunny.darktonedawlite.engine

/**
 * Long-session resource guards (v2.3.9).
 *
 * A long session of tweaking — swapping instruments, changing
 * sounds per block and across the whole grid, over and over —
 * must not pile up memory until a low-end phone gives up.
 * These pure helpers bound the two piles that grew without a
 * size limit: undo/redo snapshots (whole-project JSON strings,
 * previously capped by count only, so a big song meant tens of
 * megabytes retained) and the number of simultaneous voices
 * the phone is asked to render when it is already struggling.
 */
object ResourceGuards {

    /** Undo + redo snapshots together stay under this many chars. */
    const val MAX_HISTORY_CHARS = 6_000_000

    /** …and under this many snapshots, as before. */
    const val MAX_HISTORY_COUNT = 30

    /** Hard ceiling on simultaneous voices, however fast the phone. */
    const val MAX_VOICES = 40

    /**
     * Voice cap for a given render load (percent of real time).
     * A dense chorus sheds its oldest voices instead of starving
     * the screen and the audio thread.
     */
    fun voiceCapForCpu(cpuPercent: Float): Int = when {
        // Unknown load: shed voices rather than starve the phone.
        !cpuPercent.isFinite() -> 20
        cpuPercent > 85f -> 20
        cpuPercent > 65f -> 28
        cpuPercent > 45f -> 34
        else -> MAX_VOICES
    }

    /**
     * Trim undo/redo in place to the count and total-size caps.
     * Redo (the future she may never revisit) goes first, then
     * the oldest undo entries. The newest two undo entries are
     * always kept, even if one snapshot alone is over the cap,
     * so Undo itself never stops working on a huge song.
     */
    fun trimHistory(
        undo: MutableList<String>,
        redo: MutableList<String>,
        maxChars: Int = MAX_HISTORY_CHARS,
        maxCount: Int = MAX_HISTORY_COUNT
    ) {
        val countCap = maxCount.coerceAtLeast(2)
        val charsCap = maxChars.coerceAtLeast(0)
        while (undo.size > countCap) undo.removeAt(0)
        while (redo.size > countCap) redo.removeAt(0)
        fun total(): Long =
            undo.sumOf { it.length.toLong() } + redo.sumOf { it.length.toLong() }
        while (total() > charsCap && redo.isNotEmpty()) redo.removeAt(0)
        while (total() > charsCap && undo.size > 2) undo.removeAt(0)
    }
}
