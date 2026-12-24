package com.bunny.cryptwave.engine

import kotlin.math.floor

/**
 * Highlight / copy / paste on the grid (Bunny, Dec 17): drag a
 * rectangle over one row or many rows — music rows and vocal rows
 * together — then Copy, Cut, Duplicate or Paste it somewhere else,
 * like copying a chorus to later in the song.
 *
 * Unified rows: music rows first (0..music-1, the pattern's
 * channels), then vocal rows. Notes only ever paste onto music
 * rows and vocal blocks only onto vocal rows; a mismatch is a
 * plain error and NOTHING is pasted (never half a paste).
 */
enum class GridRowKind { MUSIC, VOCAL }

/** A highlighted rectangle: unified rows x steps, always normalised. */
data class GridSelection(
    val firstRow: Int,
    val lastRow: Int,
    val firstStep: Int,
    val lastStep: Int
) {
    val widthSteps: Int get() = lastStep - firstStep + 1
    val rowCount: Int get() = lastRow - firstRow + 1

    companion object {
        fun of(rowA: Int, stepA: Int, rowB: Int, stepB: Int): GridSelection =
            GridSelection(
                minOf(rowA, rowB).coerceAtLeast(0),
                maxOf(rowA, rowB).coerceIn(0, 4096),
                minOf(stepA, stepB).coerceIn(0, 4096),
                maxOf(stepA, stepB).coerceIn(0, 4096)
            )
    }
}

/** One clipboard row: notes (music) or vocal blocks, steps relative. */
class ClipboardRow(
    val kind: GridRowKind,
    val notes: List<NoteEvent> = emptyList(),
    /** Blocks with startStep relative to the selection's first step. */
    val blocks: List<Pair<Double, VocalClip>> = emptyList()
)

class GridClipboard(
    val widthSteps: Int,
    val rows: List<ClipboardRow>
) {
    val noteCount: Int get() = rows.sumOf { it.notes.size }
    val blockCount: Int get() = rows.sumOf { it.blocks.size }
    val isEmpty: Boolean get() = noteCount == 0 && blockCount == 0

    fun summary(): String = when {
        isEmpty -> "nothing (empty squares)"
        blockCount == 0 -> "$noteCount note(s) over ${rows.size} row(s)"
        noteCount == 0 -> "$blockCount vocal block(s) over ${rows.size} row(s)"
        else -> "$noteCount note(s) and $blockCount vocal block(s) " +
            "over ${rows.size} row(s)"
    }
}

object GridClipboardEngine {

    fun musicRowCount(project: Project, patternIndex: Int): Int =
        project.patterns.getOrNull(patternIndex)?.channels?.size ?: 0

    fun unifiedRowCount(project: Project, patternIndex: Int): Int {
        VocalGridRows.ensure(project)
        return musicRowCount(project, patternIndex) + project.vocalRows.size
    }

    fun kindOf(project: Project, patternIndex: Int, unifiedRow: Int): GridRowKind =
        if (unifiedRow < musicRowCount(project, patternIndex)) {
            GridRowKind.MUSIC
        } else GridRowKind.VOCAL

    private fun blocksIn(
        project: Project, row: VocalRow, selection: GridSelection
    ): List<VocalClip> = project.vocalClips.filter { clip ->
        clip.trackId == row.id &&
            clip.startStep(project) <= selection.lastStep.toDouble() &&
            clip.endStep(project) > selection.firstStep.toDouble()
    }

    /** Copy the highlighted rectangle (the song is not changed). */
    /** A damaged/huge selection must not loop over billions of rows. */
    private fun clampSelection(
        project: Project, patternIndex: Int, selection: GridSelection
    ): GridSelection {
        val total = unifiedRowCount(project, patternIndex)
        val firstRow = selection.firstRow.coerceIn(0, maxOf(0, total - 1))
        val lastRow = selection.lastRow.coerceIn(firstRow, maxOf(firstRow, total - 1))
        val firstStep = selection.firstStep.coerceIn(0, 4096)
        val lastStep = selection.lastStep.coerceIn(firstStep, 4096)
        return GridSelection(firstRow, lastRow, firstStep, lastStep)
    }

    fun capture(
        project: Project, patternIndex: Int, selection: GridSelection
    ): GridClipboard {
        VocalGridRows.ensure(project)
        val selection = clampSelection(project, patternIndex, selection)
        val pattern = project.patterns.getOrNull(patternIndex)
        val music = musicRowCount(project, patternIndex)
        val rows = mutableListOf<ClipboardRow>()
        for (unified in selection.firstRow..selection.lastRow) {
            if (unified < music) {
                val channel = pattern?.channels?.getOrNull(unified)
                val notes = channel?.notes?.filter { note ->
                    floor(note.startStep).toInt() in
                        selection.firstStep..selection.lastStep
                }?.map { note ->
                    note.copy().apply {
                        startStep = note.startStep - selection.firstStep
                    }
                } ?: emptyList()
                rows.add(ClipboardRow(GridRowKind.MUSIC, notes = notes))
            } else {
                val row = project.vocalRows.getOrNull(unified - music)
                val blocks = if (row == null) emptyList() else
                    blocksIn(project, row, selection).map { clip ->
                        (clip.startStep(project) - selection.firstStep) to clip.copy()
                    }
                rows.add(ClipboardRow(GridRowKind.VOCAL, blocks = blocks))
            }
        }
        return GridClipboard(selection.widthSteps, rows)
    }

    /** Delete what is highlighted. Returns (notes, blocks) removed. */
    fun delete(
        project: Project, patternIndex: Int, selection: GridSelection
    ): Pair<Int, Int> {
        VocalGridRows.ensure(project)
        val selection = clampSelection(project, patternIndex, selection)
        val pattern = project.patterns.getOrNull(patternIndex)
        val music = musicRowCount(project, patternIndex)
        var notes = 0
        var blocks = 0
        for (unified in selection.firstRow..selection.lastRow) {
            if (unified < music) {
                val channel = pattern?.channels?.getOrNull(unified) ?: continue
                val before = channel.notes.size
                channel.notes.removeAll { note ->
                    floor(note.startStep).toInt() in
                        selection.firstStep..selection.lastStep
                }
                notes += before - channel.notes.size
            } else {
                val row = project.vocalRows.getOrNull(unified - music) ?: continue
                val doomed = blocksIn(project, row, selection)
                project.vocalClips.removeAll(doomed)
                blocks += doomed.size
            }
        }
        return notes to blocks
    }

    /** Cut = copy, then delete the highlighted part. */
    fun cut(
        project: Project, patternIndex: Int, selection: GridSelection
    ): GridClipboard {
        val clipboard = capture(project, patternIndex, selection)
        delete(project, patternIndex, selection)
        return clipboard
    }

    /**
     * Paste at a unified row + step, optionally repeating the whole
     * thing [repeat] times end to end. Returns null on success, or
     * a plain-words error — and on error NOTHING has changed.
     * Notes landing on a square replace the note already there;
     * vocal blocks overlay like takes always have, sounding like
     * the row they land on.
     */
    fun paste(
        project: Project, patternIndex: Int, clipboard: GridClipboard,
        targetRow: Int, targetStep: Int, repeat: Int = 1
    ): String? {
        VocalGridRows.ensure(project)
        val pattern = project.patterns.getOrNull(patternIndex)
            ?: return "There is no pattern to paste into."
        if (clipboard.rows.isEmpty()) return "Nothing copied yet. Highlight some squares and tap Copy first."
        if (repeat < 1 || repeat > 64) {
            return "Paste repeat must be 1 to 64. Nothing was pasted."
        }
        if (targetStep < 0 || targetStep > 4096) {
            return "That paste spot is outside the song. Nothing was pasted."
        }
        // Vocal block bound, checked before anything changes:
        // pasting must never push the song past MAX_BLOCKS.
        // Note bound too: endless paste-repeat must not make a
        // pattern the phone cannot render.
        val newNotes = clipboard.rows.sumOf { it.notes.size } * repeat
        val existingNotes = pattern.channels.sumOf { it.notes.size }
        if (existingNotes + newNotes > 50000) {
            return "That paste would make too many notes in this " +
                "pattern (50000 max). Nothing was pasted."
        }
        val newBlocks = clipboard.rows.sumOf { it.blocks.size } * repeat
        if (project.vocalClips.size + newBlocks >
            VocalClipEdit.MAX_BLOCKS) {
            return "That paste would make too many voice pieces " +
                "(${VocalClipEdit.MAX_BLOCKS} max). Bake or remove " +
                "some first. Nothing was pasted."
        }
        val music = musicRowCount(project, patternIndex)
        val total = music + project.vocalRows.size
        // Validate EVERYTHING before changing anything.
        for ((offset, row) in clipboard.rows.withIndex()) {
            val unified = targetRow + offset
            if (unified !in 0 until total) {
                return "That paste would fall off the bottom of the grid. " +
                    "Tap a higher row to paste, or add more rows first."
            }
            val targetKind = kindOf(project, patternIndex, unified)
            if (row.kind != targetKind) {
                return if (row.kind == GridRowKind.MUSIC) {
                    "Those are music notes — they can only paste onto music rows, " +
                        "not vocal rows. Nothing was pasted."
                } else {
                    "Those are vocal blocks — they can only paste onto vocal rows, " +
                        "not music rows. Nothing was pasted."
                }
            }
            for ((relativeStart, _) in row.blocks) {
                if (targetStep + relativeStart < 0.0) {
                    return "That vocal block would start before the song. " +
                        "Paste it a little later. Nothing was pasted."
                }
            }
        }
        for (rep in 0 until repeat) {
            val stepBase = targetStep + rep * clipboard.widthSteps
            for ((offset, row) in clipboard.rows.withIndex()) {
                val unified = targetRow + offset
                if (row.kind == GridRowKind.MUSIC) {
                    val channel = pattern.channels[unified]
                    for (note in row.notes) {
                        val start = stepBase + note.startStep
                        channel.notes.removeAll { it.startStep == start }
                        channel.notes.add(note.copy().apply { startStep = start })
                    }
                } else {
                    val vocalRow = project.vocalRows[unified - music]
                    for ((relativeStart, block) in row.blocks) {
                        val copy = block.copy()
                        copy.trackId = vocalRow.id
                        VocalGridRows.placeAtStep(
                            project, copy, stepBase + relativeStart
                        )
                        VocalGridRows.syncClipFromRow(copy, vocalRow)
                        project.vocalClips.add(copy)
                    }
                }
            }
        }
        return null
    }

    /**
     * Duplicate the highlighted part right after itself (same rows,
     * starting the step after the highlight ends). Null = done,
     * otherwise the plain error, nothing changed.
     */
    fun duplicate(
        project: Project, patternIndex: Int, selection: GridSelection
    ): String? {
        val clipboard = capture(project, patternIndex, selection)
        if (clipboard.isEmpty) {
            return "Nothing highlighted to duplicate — those squares are empty."
        }
        return paste(
            project, patternIndex, clipboard,
            selection.firstRow, selection.lastStep + 1
        )
    }

    /** Undo snapshot of the whole song (rows, blocks, notes, all). */
    fun snapshot(project: Project): String = ProjectIO.save(project)

    fun restore(snapshot: String): Project = ProjectIO.load(snapshot)
}
