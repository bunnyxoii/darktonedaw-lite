package com.bunny.cryptwave.engine

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Drag-and-drop grid blocks (Bunny, Dec 17 01:59): hold a vocal
 * block (or turn on Drag Blocks) and drag it to another step/row,
 * snapped to whole steps and rows, with a ghost showing where it
 * will land — green good, yellow overlaps another block (both
 * sing, said plainly), red cannot land there. Drop moves it, or
 * copies it in copy mode. Music note blocks drag the same way in
 * Drag Blocks mode. Undo and autosave cover every drop; an
 * invalid drop changes nothing.
 *
 * This is the pure geometry/drop logic, unit-tested. The canvas
 * (StepGridView) owns touches and the ghost drawing; it never
 * fights scrolling (drag starts on long-press or in Drag mode,
 * which pauses scroll) or Select mode (selection wins).
 */
object GridBlockDrag {

    /** Where a dragged vocal block would land. */
    data class VocalTarget(
        val rowIndex: Int,
        val startStep: Int,
        val valid: Boolean,
        val overlaps: Boolean,
        val message: String
    )

    /** Where a dragged music note would land. */
    data class NoteTarget(
        val channelIndex: Int,
        val startStep: Int,
        val valid: Boolean,
        val overlaps: Boolean,
        val message: String
    )

    /**
     * Snap a pointer position to a vocal row + whole step.
     * [unifiedRow] counts music rows first, then vocal rows (the
     * grid's own numbering); [grabOffsetSteps] is how far inside
     * the block she grabbed it, so the block does not jump.
     */
    fun vocalTarget(
        project: Project,
        clip: VocalClip,
        musicRows: Int,
        unifiedRow: Int,
        pointerStep: Int,
        grabOffsetSteps: Int,
        shownSteps: Int
    ): VocalTarget {
        VocalGridRows.ensure(project)
        val rowIndex = unifiedRow - musicRows
        val duration = maxOf(1.0, clip.durationSteps)
        val start = pointerStep - grabOffsetSteps
        if (rowIndex !in project.vocalRows.indices) {
            return VocalTarget(
                rowIndex, start, valid = false, overlaps = false,
                message = "Vocal blocks land on a 🎤 vocal row — " +
                    "drag it down to one of those rows."
            )
        }
        if (start < 0 || start + duration > shownSteps) {
            return VocalTarget(
                rowIndex, start, valid = false, overlaps = false,
                message = "That is past the edge of the grid — " +
                    "drag it back inside the squares."
            )
        }
        val row = project.vocalRows[rowIndex]
        val other = VocalGridRows.clipsOnRow(project, row)
            .firstOrNull { it !== clip && overlaps(it, project, start, duration) }
        return if (other != null) {
            VocalTarget(
                rowIndex, start, valid = true, overlaps = true,
                message = "Overlaps \"${other.name.ifBlank { row.name }}\" " +
                    "on ${row.name} — both will sing together. " +
                    "Let go to put it there."
            )
        } else {
            VocalTarget(
                rowIndex, start, valid = true, overlaps = false,
                message = "${row.name}, step ${start + 1}. Let go to drop it."
            )
        }
    }

    private fun overlaps(
        other: VocalClip, project: Project, start: Int, duration: Double
    ): Boolean {
        val otherStart = other.startStep(project)
        val otherEnd = otherStart + maxOf(1.0, other.durationSteps)
        return start < otherEnd && otherStart < start + duration
    }

    /**
     * Drop a vocal block at [target]: move, or copy in copy mode
     * (original stays). Invalid target changes nothing. The block
     * sounds like its new row. Returns plain words for the status
     * line, or null when nothing changed.
     */
    fun dropVocal(
        project: Project,
        clip: VocalClip,
        target: VocalTarget,
        copy: Boolean
    ): String? {
        if (!target.valid) return null
        val row = project.vocalRows.getOrNull(target.rowIndex) ?: return null
        val ok = if (copy) {
            VocalGridRows.copyBlock(
                project, clip, target.rowIndex, target.startStep.toDouble()
            ) != null
        } else {
            VocalGridRows.moveBlock(
                project, clip, target.rowIndex, target.startStep.toDouble()
            )
        }
        if (!ok) return null
        val name = clip.name.ifBlank { row.name }
        return (if (copy) "Copied" else "Moved") +
            " \"$name\" to ${row.name}, step ${target.startStep + 1}." +
            (if (target.overlaps) {
                " It overlaps another block — both will sing together."
            } else "") +
            " It sounds like that row now. Undo takes it back."
    }

    /** Snap a pointer position to a music row + whole step. */
    fun noteTarget(
        pattern: Pattern,
        unifiedRow: Int,
        pointerStep: Int,
        shownSteps: Int,
        exclude: NoteEvent? = null
    ): NoteTarget {
        if (unifiedRow !in pattern.channels.indices) {
            return NoteTarget(
                unifiedRow, pointerStep, valid = false, overlaps = false,
                message = "Music blocks land on a music row — " +
                    "drag it up to one of those rows."
            )
        }
        if (pointerStep < 0 || pointerStep >= shownSteps) {
            return NoteTarget(
                unifiedRow, pointerStep, valid = false, overlaps = false,
                message = "That is past the edge of the grid — " +
                    "drag it back inside the squares."
            )
        }
        val channel = pattern.channels[unifiedRow]
        val clash = channel.notes.any {
            it !== exclude && floor(it.startStep).toInt() == pointerStep
        }
        return NoteTarget(
            unifiedRow, pointerStep, valid = true, overlaps = clash,
            message = if (clash) {
                "A note is already on ${channel.displayName()} at " +
                    "step ${pointerStep + 1} — both will play. " +
                    "Let go to put it there."
            } else {
                "${channel.displayName()}, step ${pointerStep + 1}. " +
                    "Let go to drop it."
            }
        )
    }

    /**
     * Drop a music note at [target]: move, or copy in copy mode.
     * Every per-block adjustment rides along. Invalid changes
     * nothing. Returns plain words, or null.
     */
    fun dropNote(
        pattern: Pattern,
        fromChannel: Int,
        note: NoteEvent,
        target: NoteTarget,
        copy: Boolean
    ): String? {
        if (!target.valid) return null
        val source = pattern.channels.getOrNull(fromChannel) ?: return null
        val dest = pattern.channels.getOrNull(target.channelIndex)
            ?: return null
        if (!copy && note !in source.notes) return null
        val placed = if (copy) note.copy() else note
        if (!copy) source.notes.remove(note)
        placed.startStep = target.startStep.toDouble()
        dest.notes.add(placed)
        dest.notes.sortBy { it.startStep }
        return (if (copy) "Copied" else "Moved") +
            " the note to ${dest.displayName()}, " +
            "step ${target.startStep + 1}." +
            (if (target.overlaps) {
                " A note was already there — both will play."
            } else "") +
            " Undo takes it back."
    }

    /** Whole-step snap for a pointer x in steps (fractional). */
    fun snapStep(pointerStepFractional: Double): Int =
        if (pointerStepFractional.isFinite()) {
            pointerStepFractional.coerceIn(0.0, 4096.0).roundToInt()
        } else 0
}
