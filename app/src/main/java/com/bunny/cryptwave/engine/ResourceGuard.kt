package com.bunny.cryptwave.engine

/**
 * Resource guards (Dec 18 2026, DarkFamiliar metal-crash family):
 * a long session of songs, tweaks and playback must not pile up
 * memory until a basic phone kills the app. Pure logic here so
 * the guards are unit-tested; MainActivity/AudioPlayer apply them.
 */
object ResourceGuard {

    /** Undo/redo: at most this many snapshots each. */
    const val HISTORY_MAX_COUNT = 30

    /** Undo/redo: at most this many total JSON chars each. */
    const val HISTORY_MAX_CHARS = 6_000_000

    /**
     * Cap undo/redo snapshot stacks by total size as well as
     * count. Always keeps the newest two, so Undo still works
     * even with a huge project.
     */
    fun trimHistory(
        undoStack: MutableList<String>,
        redoStack: MutableList<String>
    ) {
        while (undoStack.size > HISTORY_MAX_COUNT ||
            (undoStack.size > 2 &&
                undoStack.sumOf { it.length } > HISTORY_MAX_CHARS)
        ) undoStack.removeAt(0)
        while (redoStack.size > HISTORY_MAX_COUNT ||
            (redoStack.size > 2 &&
                redoStack.sumOf { it.length } > HISTORY_MAX_CHARS)
        ) redoStack.removeAt(0)
    }

    /**
     * Drop decoded-media entries the current song does not
     * reference, when their file is still on disk so a later
     * undo/load can reload them. Entries with no file on disk
     * are kept (they exist only in memory).
     */
    fun <T> retainReferenced(
        cache: MutableMap<String, T>,
        keep: Set<String>,
        reloadable: (String) -> Boolean
    ) {
        cache.keys.retainAll { name -> name in keep || !reloadable(name) }
    }
}
