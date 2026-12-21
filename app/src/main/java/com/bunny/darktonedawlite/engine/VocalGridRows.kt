package com.bunny.darktonedawlite.engine

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Vocal grid rows (v2.3.5): vocals live ON the grid, under the
 * music rows, adjusted like every other sound. There are always
 * at least [DEFAULT_ROWS] vocal rows (lines) so a lead, a harmony
 * and a double each have their own line with their own volume,
 * pan, mute/solo and voice boxes. More rows can be added; rows
 * can be removed down to one (the app asks first, and says the
 * blocks on the row go too). Old songs gain the extra rows on
 * load without their takes or pattern changing.
 *
 * A vocal block is a [VocalClip]: it starts on a grid square
 * (bar + step offset), spans [VocalClip.durationSteps] squares,
 * and can be moved, copied, removed, split and trimmed. Trimming
 * only moves numbers — the recording file is never changed.
 */
object VocalGridRows {

    /** Vocal lines every song starts with. */
    const val DEFAULT_ROWS = 3

    /** Block length shown when nothing is known about the audio. */
    const val FALLBACK_DURATION_STEPS = 16.0

    private fun stepsPerBar(project: Project): Int =
        project.stepsPerBar.coerceIn(4, 32)

    /** Seconds one grid step lasts at the song tempo. */
    fun secondsPerStep(project: Project): Double =
        60.0 / finiteOr(project.bpm, 140.0).coerceIn(30.0, 300.0) / 4.0

    /** Next free row id; never wraps past Int.MAX_VALUE into a
     *  duplicate/negative id (cross-share, Dec 20). */
    private fun nextRowId(project: Project): Int {
        val used = project.vocalTracks.map { it.id }.toHashSet()
        val maxId = used.maxOrNull() ?: 0
        if (maxId < Int.MAX_VALUE) return maxId + 1
        var id = 1
        while (id in used) id++
        return id
    }

    /**
     * Make sure the song has at least [DEFAULT_ROWS] vocal rows.
     * Rows that already exist are preserved exactly (name, volume,
     * pan, mute/solo, preset, boxes, timing, speed) and takes keep
     * pointing at their row. Added rows get sensible distinct
     * defaults: row 2 a harmony (cleaner, a little left), row 3 a
     * double/ad-lib (a little right, more space), later rows clean.
     */
    fun ensureDefaultRows(project: Project): List<VocalTrack> {
        TrackMix.ensureTracks(project)
        while (project.vocalTracks.size < DEFAULT_ROWS) {
            addVocalRow(project)
        }
        return project.vocalTracks
    }

    private fun defaultRow(project: Project, id: Int, number: Int): VocalTrack {
        val existingNames = project.vocalTracks.map { it.name }.toSet()
        var name = when (number) {
            1 -> "Vocals 1"
            2 -> "Vocals 2"
            3 -> "Vocals 3"
            else -> "Vocals $number"
        }
        if (name in existingNames) {
            var n = number
            while ("Vocals $n" in existingNames) n++
            name = "Vocals $n"
        }
        return when (number) {
            2 -> VocalTrack(
                id = id, name = name, volume = 0.8f, pan = -0.25f,
                preset = VocalPreset.EMO_CLEAN,
                params = VocalChain.paramsFor(VocalPreset.EMO_CLEAN)
            )
            3 -> VocalTrack(
                id = id, name = name, volume = 0.8f, pan = 0.25f,
                preset = VocalPreset.CHOIR,
                params = VocalChain.paramsFor(VocalPreset.CHOIR)
            )
            else -> VocalTrack(
                id = id, name = name, volume = 0.85f, pan = 0f,
                preset = VocalPreset.CLEAN,
                params = VocalChain.paramsFor(VocalPreset.CLEAN)
            )
        }
    }

    /** Add one more vocal row under the others. No limit. */
    fun addVocalRow(project: Project, name: String? = null): VocalTrack {
        TrackMix.ensureTracks(project)
        val id = nextRowId(project)
        val track = defaultRow(project, id, project.vocalTracks.size + 1)
        if (!name.isNullOrBlank()) track.name = name.trim()
        project.vocalTracks.add(track)
        return track
    }

    /**
     * Duplicate a vocal row: same volume/pan/mute/solo/preset/boxes/
     * timing/speed on a new row. With [copyBlocks] its blocks are
     * copied onto the new row too (same squares). Returns the new
     * row, or null if there is no such row.
     */
    fun duplicateVocalRow(
        project: Project, trackId: Int, copyBlocks: Boolean = true
    ): VocalTrack? {
        ensureDefaultRows(project)
        val source = project.vocalTracks.firstOrNull { it.id == trackId }
            ?: return null
        if (copyBlocks && project.vocalClips.size +
            blocksOnRow(project, trackId).size >
            GridClipboard.MAX_VOCAL_BLOCKS) return null
        val id = nextRowId(project)
        val copy = source.copy()
        copy.id = id
        val names = project.vocalTracks.map { it.name }.toSet()
        var name = source.name + " copy"
        var n = 2
        while (name in names) { name = source.name + " copy $n"; n++ }
        copy.name = name
        val at = project.vocalTracks.indexOf(source)
        project.vocalTracks.add(at + 1, copy)
        if (copyBlocks) {
            val blocks = blocksOnRow(project, trackId).map {
                it.copy().apply { this.trackId = id }
            }
            project.vocalClips.addAll(blocks)
        }
        return copy
    }

    /**
     * Remove a vocal row AND the blocks on it (the app asks first
     * and says so in plain words). The last vocal row can never be
     * removed — a song always keeps at least one vocal line.
     * Returns how many blocks went with it, or -1 if refused.
     */
    fun removeVocalRow(project: Project, trackId: Int): Int {
        TrackMix.ensureTracks(project)
        if (project.vocalTracks.size <= 1) return -1
        val track = project.vocalTracks.firstOrNull { it.id == trackId }
            ?: return -1
        val blocks = project.vocalClips.count { it.trackId == trackId }
        project.vocalClips.removeAll { it.trackId == trackId }
        project.vocalTracks.remove(track)
        return blocks
    }

    fun renameVocalRow(project: Project, trackId: Int, name: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty()) return false
        val track = project.vocalTracks.firstOrNull { it.id == trackId }
            ?: return false
        track.name = clean
        return true
    }

    /** Blocks on one vocal row, in start order. */
    fun blocksOnRow(project: Project, trackId: Int): List<VocalClip> =
        project.vocalClips.filter { it.trackId == trackId }
            .sortedBy { it.startStep(project.stepsPerBar) }

    /** Where a block starts, in song steps. */
    fun blockStartStep(project: Project, clip: VocalClip): Double =
        clip.startStep(project.stepsPerBar)

    /**
     * How many squares a block spans on the grid: its saved
     * duration, else the recording length at this tempo, else one
     * bar. Trimmed blocks span only the kept piece.
     */
    fun blockDurationSteps(
        project: Project, clip: VocalClip, audioSeconds: Double = 0.0
    ): Double {
        val saved = finiteOr(clip.durationSteps, 0.0)
        if (saved > 0) return saved.coerceAtMost(GridLength.MAX_STEPS.toDouble())
        val kept = keptSeconds(clip, audioSeconds)
        if (kept > 0) return max(1.0, kept / secondsPerStep(project))
            .coerceAtMost(GridLength.MAX_STEPS.toDouble())
        return FALLBACK_DURATION_STEPS
    }

    /** Seconds of the recording that play (trim honoured). */
    fun keptSeconds(clip: VocalClip, audioSeconds: Double): Double {
        val start = finiteOr(clip.trimStartSec, 0.0).coerceIn(0.0, 86400.0)
        val trimEnd = finiteOr(clip.trimEndSec, 0.0).coerceIn(0.0, 86400.0)
        val audio = finiteOr(audioSeconds, 0.0).coerceIn(0.0, 86400.0)
        if (audio <= 0) {
            return if (trimEnd > start) trimEnd - start else 0.0
        }
        val end = if (trimEnd > start) min(trimEnd, audio) else audio
        return max(0.0, end - start)
    }

    /** Put a block's start on an exact song step (never before 0,
     *  never past the grid; NaN lands at the start). */
    fun setBlockStartStep(project: Project, clip: VocalClip, step: Double) {
        val spb = stepsPerBar(project)
        val at = finiteOr(step, 0.0)
            .coerceIn(0.0, GridLength.MAX_STEPS.toDouble())
        clip.startBar = floor(at / spb).toInt()
        clip.startStepOffset = at - clip.startBar * spb
    }

    /**
     * The full vocal panel on the grid (v2.3.6) shapes ONE vocal
     * row: the row's preset + every voice box. Applying panel
     * settings writes them to the row AND to every block on that
     * row, so what is heard live (the engine reads the row every
     * audio block), what is saved, and what exports/stems render
     * are always the same sound. Other rows are never touched.
     * Returns how many blocks were synced.
     */
    fun applyPanelSettings(
        project: Project, track: VocalTrack,
        preset: VocalPreset, params: VocalParams
    ): Int {
        track.preset = preset
        track.params = params.sanitizedCopy()
        var synced = 0
        for (clip in project.vocalClips) {
            // A small part given its own effects (3.26) keeps
            // them; the row boxes shape the rest of the row.
            if (clip.trackId == track.id && !clip.ownEffects) {
                clip.preset = preset
                clip.params = params.sanitizedCopy()
                // The row's effect stack rides along, so preview,
                // song, save/load and export all hear the same layers.
                clip.effectStack.clear()
                clip.effectStack.addAll(VocalStack.copyOf(track.effectStack))
                synced++
            }
        }
        return synced
    }

    /**
     * Make one block carry its row's panel settings exactly. Used
     * when a block lands on a row (move / copy / paste): the row
     * it lands on is the voice it gets, plainly — never a hidden
     * leftover sound from the row it came from.
     */
    fun syncBlockToRow(project: Project, clip: VocalClip): Boolean {
        // A part with its own effects keeps its own sound wherever
        // it lands; only plain blocks take the row voice.
        if (clip.ownEffects) return true
        val track = project.vocalTracks.firstOrNull { it.id == clip.trackId }
            ?: return false
        clip.preset = track.preset
        clip.params = track.params.sanitizedCopy()
        clip.effectStack.clear()
        clip.effectStack.addAll(VocalStack.copyOf(track.effectStack))
        return true
    }

    /** Move a block to another vocal row and/or another square. */
    fun moveBlock(
        project: Project, clip: VocalClip,
        newTrackId: Int, newStartStep: Double
    ): Boolean {
        if (project.vocalTracks.none { it.id == newTrackId }) return false
        if (!newStartStep.isFinite() || newStartStep < 0.0 ||
            newStartStep > GridLength.MAX_STEPS) return false
        clip.trackId = newTrackId
        setBlockStartStep(project, clip, newStartStep)
        syncBlockToRow(project, clip)
        return true
    }

    /** Copy a block onto a row at a square; returns the new block. */
    fun copyBlock(
        project: Project, clip: VocalClip,
        newTrackId: Int = clip.trackId,
        newStartStep: Double = blockStartStep(project, clip)
    ): VocalClip? {
        if (project.vocalTracks.none { it.id == newTrackId }) return null
        if (!newStartStep.isFinite() || newStartStep < 0.0 ||
            newStartStep > GridLength.MAX_STEPS) return null
        if (project.vocalClips.size >= GridClipboard.MAX_VOCAL_BLOCKS) {
            return null
        }
        val copy = clip.copy()
        copy.trackId = newTrackId
        setBlockStartStep(project, copy, newStartStep)
        syncBlockToRow(project, copy)
        project.vocalClips.add(copy)
        return copy
    }

    /** Take one block off the grid. The recording stays in My Vocals. */
    fun removeBlock(project: Project, clip: VocalClip): Boolean =
        project.vocalClips.remove(clip)

    /**
     * Split a block at a song step inside it: the first piece keeps
     * the start, the second piece starts at the split square and
     * plays the rest of the recording. Both pieces are trims of the
     * same recording, so the sound is unchanged. Returns the new
     * second piece, or null if the split square is not inside.
     */
    fun splitBlock(
        project: Project, clip: VocalClip, atStep: Double,
        audioSeconds: Double = 0.0
    ): VocalClip? {
        if (!atStep.isFinite()) return null
        if (project.vocalClips.size >= GridClipboard.MAX_VOCAL_BLOCKS) {
            return null
        }
        val start = blockStartStep(project, clip)
        val duration = blockDurationSteps(project, clip, audioSeconds)
        if (atStep <= start || atStep >= start + duration) return null
        val intoSteps = atStep - start
        val intoSec = intoSteps * secondsPerStep(project)
        val second = clip.copy()
        setBlockStartStep(project, second, atStep)
        second.trimStartSec = finiteOr(clip.trimStartSec, 0.0)
            .coerceIn(0.0, 86400.0) + intoSec
        second.durationSteps = duration - intoSteps
        // Fades stay with the edge they belonged to (3.26).
        second.fadeInSec = 0.0
        // First piece now ends where the split is.
        clip.trimEndSec = finiteOr(clip.trimStartSec, 0.0)
            .coerceIn(0.0, 86400.0) + intoSec
        clip.durationSteps = intoSteps
        clip.fadeOutSec = 0.0
        project.vocalClips.add(second)
        return second
    }

    /**
     * Trim a block: keep [trimStartSec]..[trimEndSec] of the
     * recording (-1 end = to the end). The block's grid length
     * follows the kept piece when the audio length is known.
     */
    fun trimBlock(
        project: Project, clip: VocalClip,
        trimStartSec: Double, trimEndSec: Double,
        audioSeconds: Double = 0.0
    ): Boolean {
        if (!trimStartSec.isFinite() || !trimEndSec.isFinite()) return false
        val start = trimStartSec.coerceIn(0.0, 86400.0)
        val end = if (trimEndSec > 0) trimEndSec.coerceAtMost(86400.0) else -1.0
        if (end > 0 && end <= start) return false
        val audio = finiteOr(audioSeconds, 0.0)
        if (audio > 0 && start >= audio) return false
        clip.trimStartSec = start
        clip.trimEndSec = end
        val kept = keptSeconds(clip, audio)
        if (kept > 0) {
            clip.durationSteps = max(1.0, kept / secondsPerStep(project))
                .coerceAtMost(GridLength.MAX_STEPS.toDouble())
        }
        return true
    }

    /** Grid columns needed to show every vocal block (whole bars). */
    fun columnsToShowBlocks(project: Project): Int {
        val spb = stepsPerBar(project)
        var end = 0.0
        for (clip in project.vocalClips) {
            end = max(end, finiteOr(blockStartStep(project, clip), 0.0) +
                finiteOr(blockDurationSteps(project, clip), 0.0))
        }
        if (!end.isFinite() || end <= 0) return 0
        return (ceil(end / spb) * spb).toInt().coerceAtMost(GridLength.MAX_STEPS)
    }
}

/** One highlighted rectangle on the unified grid. */
data class GridSelection(
    val firstRow: Int,
    val lastRow: Int,
    val firstStep: Int,
    val lastStep: Int
) {
    val rowCount: Int
        get() = (lastRow.toLong() - firstRow + 1)
            .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
    val stepCount: Int
        get() = (lastStep.toLong() - firstStep + 1)
            .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

    companion object {
        /** Rectangle between two touched squares, either way round. */
        fun between(rowA: Int, stepA: Int, rowB: Int, stepB: Int) =
            GridSelection(
                min(rowA, rowB), max(rowA, rowB),
                min(stepA, stepB), max(stepA, stepB)
            )
    }
}

/**
 * Highlight / copy / paste / cut / duplicate on the unified grid
 * (v2.3.5): music rows first, then the vocal rows under them, one
 * rectangle over both. Copy remembers notes and vocal blocks
 * relative to the rectangle's top-left square, so a chorus (many
 * rows, music + vocals) can be pasted further along, again and
 * again. Music notes only paste onto music rows and vocal blocks
 * only onto vocal rows — a mismatch is refused in plain words
 * with nothing pasted at all, never a half-paste.
 */
object GridClipboard {

    /** Paste/drag landing squares never pass the grid end. */
    const val MAX_PASTE_STEP = GridLength.MAX_STEPS
    /** Whole-song vocal block ceiling (paste/copy/duplicate). */
    const val MAX_VOCAL_BLOCKS = 1000
    /** Notes in one pattern ceiling for paste. */
    const val MAX_PATTERN_NOTES = 50000

    /** Music rows in the unified grid (the pattern's channels). */
    fun musicRowCount(pattern: Pattern): Int = pattern.channels.size

    /** All rows in the unified grid: music rows + vocal rows. */
    fun totalRows(project: Project, pattern: Pattern): Int =
        pattern.channels.size + project.vocalTracks.size

    fun isVocalRow(project: Project, pattern: Pattern, row: Int): Boolean =
        row >= pattern.channels.size &&
            row < pattern.channels.size + project.vocalTracks.size

    /** The vocal row a unified row number means, or null for music. */
    fun vocalTrackAt(project: Project, pattern: Pattern, row: Int): VocalTrack? =
        project.vocalTracks.getOrNull(row - pattern.channels.size)

    /** Unified row number of a vocal track, or -1. */
    fun rowOfVocalTrack(project: Project, pattern: Pattern, trackId: Int): Int {
        val at = project.vocalTracks.indexOfFirst { it.id == trackId }
        return if (at < 0) -1 else pattern.channels.size + at
    }

    /** What Copy picked up, relative to the rectangle's top-left. */
    class Clipboard(
        val rowCount: Int,
        val stepCount: Int,
        /** row offset -> notes (startStep relative to firstStep). */
        val notes: List<Pair<Int, NoteEvent>>,
        /** row offset -> blocks (start relative, in steps). */
        val blocks: List<Pair<Int, VocalClip>>,
        /** True when the copied rows included a music row. */
        val hasMusicRows: Boolean,
        /** True when the copied rows included a vocal row. */
        val hasVocalRows: Boolean,
        /** First copied row was a vocal row (for plain messages). */
        val firstRowWasVocal: Boolean
    ) {
        val isEmpty: Boolean get() = notes.isEmpty() && blocks.isEmpty()
        fun describe(): String {
            val parts = mutableListOf<String>()
            if (notes.isNotEmpty()) {
                parts.add("${notes.size} ${if (notes.size == 1) "note" else "notes"}")
            }
            if (blocks.isNotEmpty()) {
                parts.add(
                    "${blocks.size} vocal " +
                        if (blocks.size == 1) "block" else "blocks"
                )
            }
            return if (parts.isEmpty()) "nothing (empty squares)"
            else parts.joinToString(" and ")
        }
    }

    /** Clamp a rectangle to the real grid; null if it misses entirely. */
    fun clamp(
        project: Project, pattern: Pattern, selection: GridSelection
    ): GridSelection? {
        val rows = totalRows(project, pattern)
        if (rows <= 0) return null
        // A rectangle entirely off the grid misses entirely; it
        // must not clamp onto row 0 / square 4096 and copy that.
        if (selection.lastRow < 0 || selection.firstRow >= rows) return null
        if (selection.lastStep < 0 ||
            selection.firstStep > GridLength.MAX_STEPS) return null
        val firstRow = selection.firstRow.coerceIn(0, rows - 1)
        val lastRow = selection.lastRow.coerceIn(0, rows - 1)
        val firstStep = selection.firstStep
            .coerceIn(0, GridLength.MAX_STEPS)
        val lastStep = selection.lastStep
            .coerceIn(firstStep, GridLength.MAX_STEPS)
        if (lastRow < firstRow) return null
        return GridSelection(firstRow, lastRow, firstStep, lastStep)
    }

    /**
     * Copy everything inside the rectangle. Notes whose square is
     * inside are copied whole; vocal blocks that START inside are
     * copied whole (a block starting before the rectangle is not
     * cut in half by copying).
     */
    fun copy(
        project: Project, pattern: Pattern, selection: GridSelection
    ): Clipboard {
        val sel = clamp(project, pattern, selection)
            ?: return Clipboard(0, 0, emptyList(), emptyList(),
                hasMusicRows = false, hasVocalRows = false,
                firstRowWasVocal = false)
        val notes = mutableListOf<Pair<Int, NoteEvent>>()
        val blocks = mutableListOf<Pair<Int, VocalClip>>()
        var hasMusic = false
        var hasVocal = false
        for (row in sel.firstRow..sel.lastRow) {
            val offset = row - sel.firstRow
            val track = vocalTrackAt(project, pattern, row)
            if (track == null) {
                hasMusic = true
                val channel = pattern.channels.getOrNull(row) ?: continue
                for (note in channel.notes) {
                    if (!note.startStep.isFinite()) continue
                    val at = floor(note.startStep).toInt()
                    if (at in sel.firstStep..sel.lastStep) {
                        val copy = note.copy()
                        copy.startStep = note.startStep - sel.firstStep
                        notes.add(offset to copy)
                    }
                }
            } else {
                hasVocal = true
                for (clip in VocalGridRows.blocksOnRow(project, track.id)) {
                    val at = VocalGridRows.blockStartStep(project, clip)
                    if (floor(at).toInt() in sel.firstStep..sel.lastStep) {
                        val copy = clip.copy()
                        // Relative start rides in startStepOffset;
                        // paste turns it back into bar + offset.
                        copy.startBar = 0
                        copy.startStepOffset = at - sel.firstStep
                        blocks.add(offset to copy)
                    }
                }
            }
        }
        return Clipboard(
            sel.rowCount, sel.stepCount, notes, blocks, hasMusic, hasVocal,
            firstRowWasVocal = isVocalRow(project, pattern, sel.firstRow)
        )
    }

    /**
     * Why a paste cannot go at [destRow], in plain words, or null
     * when it can. Checked for EVERY copied row before anything is
     * pasted, so a mismatch never leaves a half-paste behind.
     */
    fun pasteProblem(
        project: Project, pattern: Pattern,
        clipboard: Clipboard, destRow: Int, destStep: Int = 0
    ): String? {
        if (clipboard.isEmpty) {
            return "Nothing to paste yet. Highlight some squares and tap Copy first."
        }
        if (destStep < 0 || destStep > MAX_PASTE_STEP) {
            return "That square is past the end of the grid. " +
                "Tap a square inside the song first. Nothing was pasted."
        }
        if (clipboard.rowCount < 0 || clipboard.rowCount > 10000 ||
            clipboard.notes.size > MAX_PATTERN_NOTES ||
            clipboard.blocks.size > MAX_VOCAL_BLOCKS) {
            return "That is too much to paste at once. " +
                "Highlight a smaller part first. Nothing was pasted."
        }
        if (project.vocalClips.size + clipboard.blocks.size >
            MAX_VOCAL_BLOCKS) {
            return "This song already has $MAX_VOCAL_BLOCKS vocal " +
                "blocks, which is the most it can hold. Nothing was pasted."
        }
        val patternNotes = pattern.channels.sumOf { it.notes.size }
        if (patternNotes + clipboard.notes.size > MAX_PATTERN_NOTES) {
            return "This pattern already has too many notes to paste " +
                "more in. Nothing was pasted."
        }
        // Every landing square checked before anything changes.
        for ((_, note) in clipboard.notes) {
            val landing = note.startStep + destStep
            if (!landing.isFinite() || landing < 0.0 ||
                landing > MAX_PASTE_STEP) {
                return "Some of those notes would land past the end " +
                    "of the grid. Tap an earlier square. Nothing was pasted."
            }
        }
        for ((_, block) in clipboard.blocks) {
            val landing = block.startStepOffset + destStep
            if (!landing.isFinite() || landing < 0.0 ||
                landing > MAX_PASTE_STEP) {
                return "Some of those vocal blocks would land past " +
                    "the end of the grid. Tap an earlier square. " +
                    "Nothing was pasted."
            }
        }
        val rows = totalRows(project, pattern)
        if (destRow < 0 || destRow >= rows) {
            return "That square is not on the grid. Tap a square on a row first."
        }
        for (offset in 0 until clipboard.rowCount) {
            val dest = destRow + offset
            val copiedVocal = clipboard.notes.none { it.first == offset } &&
                clipboard.blocks.any { it.first == offset }
            val copiedMusic = clipboard.notes.any { it.first == offset }
            if (dest >= rows) {
                if (copiedMusic || copiedVocal) {
                    return "There are not enough rows under that square for " +
                        "everything you copied. Tap a higher row, or add " +
                        "more rows first. Nothing was pasted."
                }
                continue
            }
            val destVocal = isVocalRow(project, pattern, dest)
            if (copiedMusic && destVocal) {
                return "Music notes can only paste onto music rows, not " +
                    "vocal rows. Tap a music row square. Nothing was pasted."
            }
            if (copiedVocal && !destVocal) {
                return "Vocal blocks can only paste onto vocal rows, not " +
                    "music rows. Tap a vocal row square. Nothing was pasted."
            }
        }
        return null
    }

    /**
     * Paste at a unified row + step. Returns a plain-words result:
     * null problem + counts, or the problem and nothing changed.
     * The clipboard is kept, so Paste can be tapped again and again.
     * Notes landing on a square that already has the same note are
     * not doubled.
     */
    data class PasteResult(val problem: String?, val notes: Int, val blocks: Int)

    fun paste(
        project: Project, pattern: Pattern,
        clipboard: Clipboard, destRow: Int, destStep: Int
    ): PasteResult {
        val problem = pasteProblem(
            project, pattern, clipboard, destRow, destStep)
        if (problem != null) return PasteResult(problem, 0, 0)
        val atStep = destStep
        var notesPasted = 0
        var blocksPasted = 0
        for ((offset, note) in clipboard.notes) {
            val channel = pattern.channels.getOrNull(destRow + offset)
                ?: continue
            val copy = note.copy()
            copy.startStep = note.startStep + atStep
            copy.midi = copy.midi.coerceIn(0, 127)
            copy.velocity = finiteOr(copy.velocity, 0.9f)
                .coerceIn(0f, 2f)
            copy.lengthSteps = finiteOr(copy.lengthSteps, 1.0)
                .coerceIn(0.01, 256.0)
            val already = channel.notes.any {
                it.startStep == copy.startStep && it.midi == copy.midi
            }
            if (!already) {
                channel.notes.add(copy)
                notesPasted++
            }
        }
        for ((offset, block) in clipboard.blocks) {
            val track = vocalTrackAt(project, pattern, destRow + offset)
                ?: continue
            val copy = block.copy()
            copy.trackId = track.id
            VocalGridRows.setBlockStartStep(
                project, copy, block.startStepOffset + atStep
            )
            // The row it lands on is the voice it gets (v2.3.6).
            VocalGridRows.syncBlockToRow(project, copy)
            project.vocalClips.add(copy)
            blocksPasted++
        }
        return PasteResult(null, notesPasted, blocksPasted)
    }

    /** Delete everything inside the rectangle. Returns counts removed. */
    fun delete(
        project: Project, pattern: Pattern, selection: GridSelection
    ): Pair<Int, Int> {
        val sel = clamp(project, pattern, selection) ?: return 0 to 0
        var notesRemoved = 0
        var blocksRemoved = 0
        for (row in sel.firstRow..sel.lastRow) {
            val track = vocalTrackAt(project, pattern, row)
            if (track == null) {
                val channel = pattern.channels.getOrNull(row) ?: continue
                val before = channel.notes.size
                channel.notes.removeAll {
                    it.startStep.isFinite() &&
                        floor(it.startStep).toInt() in
                        sel.firstStep..sel.lastStep
                }
                notesRemoved += before - channel.notes.size
            } else {
                val doomed = VocalGridRows.blocksOnRow(project, track.id)
                    .filter {
                        floor(VocalGridRows.blockStartStep(project, it))
                            .toInt() in sel.firstStep..sel.lastStep
                    }
                project.vocalClips.removeAll(doomed.toSet())
                blocksRemoved += doomed.size
            }
        }
        return notesRemoved to blocksRemoved
    }

    /** Cut = copy, then delete. Returns what was picked up. */
    fun cut(
        project: Project, pattern: Pattern, selection: GridSelection
    ): Clipboard {
        val clipboard = copy(project, pattern, selection)
        delete(project, pattern, selection)
        return clipboard
    }

    /**
     * Duplicate the rectangle right after itself (same rows, one
     * rectangle-width later) — the quick way to repeat a chorus.
     */
    fun duplicate(
        project: Project, pattern: Pattern, selection: GridSelection
    ): PasteResult {
        val sel = clamp(project, pattern, selection)
            ?: return PasteResult("Highlight some squares first.", 0, 0)
        val clipboard = copy(project, pattern, sel)
        if (clipboard.isEmpty) {
            return PasteResult(
                "Those squares are empty, so there is nothing to duplicate.",
                0, 0
            )
        }
        return paste(
            project, pattern, clipboard,
            sel.firstRow, sel.firstStep + sel.stepCount
        )
    }

    // ---- Undo snapshots (project JSON, same as the app history) ----

    /** Snapshot before a grid operation, for Undo. */
    fun snapshot(project: Project): String = ProjectIO.save(project)

    /**
     * Put a snapshot back INTO [project] in place, so every
     * reference the app and audio thread hold stays valid.
     */
    fun restore(project: Project, snapshotJson: String): Boolean {
        val before = try {
            ProjectIO.load(snapshotJson)
        } catch (e: Exception) {
            return false
        }
        project.name = before.name
        project.bpm = before.bpm
        project.patterns.clear(); project.patterns.addAll(before.patterns)
        project.blocks.clear(); project.blocks.addAll(before.blocks)
        project.vocalClips.clear()
        project.vocalClips.addAll(before.vocalClips)
        project.vocalTracks.clear()
        project.vocalTracks.addAll(before.vocalTracks)
        project.masterVolume = before.masterVolume
        project.userVocalPresets.clear()
        project.userVocalPresets.addAll(before.userVocalPresets)
        project.audioClips.clear()
        project.audioClips.addAll(before.audioClips)
        project.sampleTracks.clear()
        project.sampleTracks.addAll(before.sampleTracks)
        project.beatboxLayers.clear()
        project.beatboxLayers.addAll(before.beatboxLayers)
        project.userSoundPresets.clear()
        project.userSoundPresets.addAll(before.userSoundPresets)
        project.swing = before.swing
        project.humanize = before.humanize
        project.masterPreset = before.masterPreset
        project.exportNormalize = before.exportNormalize
        project.exportFadeOut = before.exportFadeOut
        project.stepsPerBar = before.stepsPerBar
        project.sections.clear(); project.sections.addAll(before.sections)
        project.automation.clear()
        project.automation.addAll(before.automation)
        project.vocalLatencyMs = before.vocalLatencyMs
        project.busLevels.clear(); project.busLevels.putAll(before.busLevels)
        project.musicMute = before.musicMute
        project.musicSolo = before.musicSolo
        project.vocalMute = before.vocalMute
        project.vocalSolo = before.vocalSolo
        project.musicOffsetMs = before.musicOffsetMs
        project.loopRegionOn = before.loopRegionOn
        project.loopRegionStartStep = before.loopRegionStartStep
        project.loopRegionEndStep = before.loopRegionEndStep
        return true
    }
}

/**
 * Drag-and-drop on the grid (v2.3.6): hold a vocal block (or turn
 * on Drag mode) and slide it to another square / vocal row. The
 * ghost snaps to whole squares and whole rows. Landing on a
 * music row is refused in plain words; landing over another
 * vocal block is allowed and plainly said — vocals layer, both
 * blocks play. Copy mode drops a duplicate and keeps the
 * original. Music notes and a highlighted selection drag the
 * same way. All of this is pure grid maths; the app adds undo
 * snapshots and autosave around a drop.
 */
object GridDrag {

    /** Where a dragged vocal block would land, and if it can. */
    data class VocalTarget(
        val trackId: Int,
        val startStep: Int,
        val valid: Boolean,
        val problem: String?,
        /** Blocks it would layer over (allowed, said plainly). */
        val overlaps: List<VocalClip>
    )

    /**
     * Snap a vocal drag: [grabOffsetSteps] is how far into the
     * block the finger grabbed it, so the block does not jump.
     * [fingerRow] is a unified grid row, [fingerStep] a square.
     */
    fun vocalTarget(
        project: Project, pattern: Pattern, clip: VocalClip,
        grabOffsetSteps: Int, fingerRow: Int, fingerStep: Int,
        audioSeconds: Double = 0.0, copy: Boolean = false
    ): VocalTarget {
        val startLong = fingerStep.toLong() -
            grabOffsetSteps.coerceAtLeast(0)
        val start = startLong.coerceIn(
            0L, GridClipboard.MAX_PASTE_STEP.toLong()).toInt()
        if (startLong > GridClipboard.MAX_PASTE_STEP) {
            return VocalTarget(
                clip.trackId, start, valid = false,
                problem = "That square is past the end of the grid. " +
                    "Slide back inside the song.",
                overlaps = emptyList()
            )
        }
        val track = GridClipboard.vocalTrackAt(project, pattern, fingerRow)
        if (track == null) {
            val musicRows = pattern.channels.size
            return VocalTarget(
                clip.trackId, start, valid = false,
                problem = if (fingerRow in 0 until musicRows) {
                    "Vocal blocks can only land on vocal rows, not " +
                        "music rows. Slide down to a vocal row."
                } else {
                    "That is off the grid. Slide back onto a vocal row."
                },
                overlaps = emptyList()
            )
        }
        val duration = VocalGridRows.blockDurationSteps(
            project, clip, audioSeconds)
        val overlaps = VocalGridRows.blocksOnRow(project, track.id)
            .filter { other ->
                (copy || other !== clip) &&
                    start.toDouble() <
                        VocalGridRows.blockStartStep(project, other) +
                        VocalGridRows.blockDurationSteps(project, other) &&
                    VocalGridRows.blockStartStep(project, other) <
                        start + duration
            }
        return VocalTarget(track.id, start, valid = true,
            problem = null, overlaps = overlaps)
    }

    /** Plain-words ghost label while dragging a vocal block. */
    fun vocalTargetText(
        project: Project, target: VocalTarget, copy: Boolean
    ): String {
        if (!target.valid) return target.problem ?: "Cannot land there."
        val track = project.vocalTracks
            .firstOrNull { it.id == target.trackId }
        val bar = target.startStep /
            project.stepsPerBar.coerceIn(4, 32) + 1
        val base = (if (copy) "Copy to " else "Move to ") +
            "\"${track?.name ?: "Vocals"}\", bar $bar, " +
            "square ${target.startStep + 1}."
        return if (target.overlaps.isEmpty()) base
        else base + " It will layer over " +
            target.overlaps.joinToString(", ") {
                "\"${it.fileName.removeSuffix(".wav")}\""
            } + " — both will play."
    }

    /**
     * Drop a dragged vocal block: move it, or copy it when
     * [copy]. The row it lands on is the voice it gets. Returns
     * the landed block, or null when the target was invalid
     * (nothing changed).
     */
    fun dropVocal(
        project: Project, clip: VocalClip,
        target: VocalTarget, copy: Boolean
    ): VocalClip? {
        if (!target.valid) return null
        if (target.startStep < 0 ||
            target.startStep > GridClipboard.MAX_PASTE_STEP) return null
        return if (copy) {
            VocalGridRows.copyBlock(
                project, clip, target.trackId, target.startStep.toDouble())
        } else {
            if (VocalGridRows.moveBlock(
                    project, clip, target.trackId,
                    target.startStep.toDouble())) clip else null
        }
    }

    /** Where a dragged music note would land, and if it can. */
    data class NoteTarget(
        val row: Int, val step: Int,
        val valid: Boolean, val problem: String?
    )

    fun noteTarget(
        project: Project, pattern: Pattern,
        fingerRow: Int, fingerStep: Int
    ): NoteTarget {
        val step = fingerStep.coerceIn(0, GridClipboard.MAX_PASTE_STEP)
        if (fingerStep > GridClipboard.MAX_PASTE_STEP) {
            return NoteTarget(fingerRow, step, valid = false,
                problem = "That square is past the end of the grid. " +
                    "Slide back inside the song.")
        }
        return if (fingerRow in pattern.channels.indices) {
            NoteTarget(fingerRow, step, valid = true, problem = null)
        } else {
            NoteTarget(fingerRow, step, valid = false,
                problem = "Music notes can only land on music rows, " +
                    "not vocal rows. Slide up to a music row.")
        }
    }

    /**
     * Drop a dragged music note on a row/square. Copy keeps the
     * original. A note already on that square with the same
     * pitch is not doubled. Returns the landed note or null.
     */
    fun dropNote(
        pattern: Pattern, fromRow: Int, note: NoteEvent,
        target: NoteTarget, copy: Boolean
    ): NoteEvent? {
        if (!target.valid) return null
        if (target.step < 0 ||
            target.step > GridClipboard.MAX_PASTE_STEP) return null
        val dest = pattern.channels.getOrNull(target.row) ?: return null
        val already = dest.notes.any {
            it !== note && floor(it.startStep).toInt() == target.step &&
                it.midi == note.midi
        }
        if (already) return null
        val landed = if (copy) note.copy() else note
        if (!copy) {
            pattern.channels.getOrNull(fromRow)?.notes?.remove(note)
        }
        landed.startStep = target.step.toDouble()
        if (landed !in dest.notes) dest.notes.add(landed)
        return landed
    }

    /**
     * Drag a whole highlighted selection by whole rows/squares:
     * copy it, check the landing rows match (music to music,
     * vocals to vocals) BEFORE anything moves, then delete the
     * original squares and paste at the landing spot. With
     * [copy] the original stays. Returns the paste result; on a
     * problem nothing changed at all.
     */
    fun dropSelection(
        project: Project, pattern: Pattern,
        selection: GridSelection,
        destRow: Int, destStep: Int, copy: Boolean
    ): GridClipboard.PasteResult {
        val clipboard = GridClipboard.copy(project, pattern, selection)
        if (clipboard.isEmpty) {
            return GridClipboard.PasteResult(
                "Those squares are empty, so there is nothing to drag.",
                0, 0)
        }
        // Full landing check BEFORE the original is deleted, so a
        // refused drop never loses the selection (cross-share).
        val problem = GridClipboard.pasteProblem(
            project, pattern, clipboard, destRow, destStep)
        if (problem != null) {
            return GridClipboard.PasteResult(problem, 0, 0)
        }
        if (!copy) GridClipboard.delete(project, pattern, selection)
        return GridClipboard.paste(
            project, pattern, clipboard, destRow, destStep)
    }
}

/**
 * Every control the full vocal panel on the grid carries (v2.3.6).
 * Bunny Dec 17 2026: everything non-assistant that the paid studio
 * panel has goes in all of them — so this inventory matches that
 * panel control for control. The assistant itself stays in that
 * app only and is NOT here. The panel builder in MainActivity
 * (showVocalRowAdjust) adds exactly these, using the same shared
 * builders as the Vocals page; tests pin the inventory complete
 * against [VocalParams].
 */
object GridVocalPanel {
    val CONTROL_IDS: List<String> = listOf(
        // Record / play deck (grouped, same as Vocals page)
        "record-alone", "record-over-music",
        "alone-count-in", "alone-metronome", "over-music-count-in",
        "music-mute-toggle", "vocals-mute-toggle",
        "track-chooser", "new-vocal-row", "sync-align-all",
        "play-both", "just-vocals", "just-music",
        "play-vocals-pattern",
        "play-this-row", "play-vocal-with-effect",
        "stop-vocals", "stop-vocals-and-music",
        "record-whole-mix", "loop-preview", "hear-original",
        // Preset + shape (voice-changing)
        "vocal-preset", "delete-saved-preset", "preset-description",
        // Voice Pitcher panel (3.24): presets + full chain in one place
        "voice-pitcher", "voice-pitcher-presets", "voice-pitcher-pitch",
        "voice-pitcher-formant", "breathiness", "pitcher-mix",
        "scream-shriek-amount", "eq-tone",
        "pitch", "tone", "cluster", "monster", "grit", "metal",
        "space", "chorus", "reverb", "delay-echo", "ring-mod", "bitcrush",
        "words", "distortion", "distortion-kind",
        "reset-to-preset", "undo-voice-changes",
        // Vocal Rack: pitch correction
        "correction-strength", "correction-speed", "correction-key",
        "pitch-fix-keep-formant",
        "correction-preset",
        // Vocal Rack: cleanup filters
        "noise-gate", "de-esser", "breath-reducer", "hum-remover",
        "mouth-click-reducer", "cleanup-eq-preset", "normalize",
        // Vocal Rack: shape more + effects
        "formant", "harmonizer", "vocoder", "flanger", "phaser",
        "telephone", "megaphone", "whisper-enhancer",
        "growl-enhancer", "stutter", "reverse",
        // Row itself
        "row-volume", "row-pan", "row-mute", "row-solo",
        "timing-offset", "track-speed", "sync-align-row",
        "rename-row", "duplicate-row", "remove-row",
        // Takes/blocks on this row (comping)
        "take-play", "use-this-take", "take-mute", "take-solo",
        "rename-take", "move-take", "delete-take", "take-volume",
        "hear-all-takes",
        // Save / library / safety / timing
        "effect-stack-add", "effect-stack-layer", "effect-stack-bake",
        "effect-stack-voice-pitcher",
        "clip-edit-cut", "clip-edit-trim", "clip-edit-copy-part",
        "clip-edit-paste-insert", "clip-edit-paste-overwrite",
        "clip-edit-paste-overlay", "clip-edit-delete-part",
        "clip-edit-own-effects", "clip-fade-in", "clip-fade-out",
        "clip-volume",
        "save-vocals-this-way", "save-my-version", "my-vocals",
        "load-voice-file", "vocal-starts-at-bar", "add-vocal-to-song",
        "latency-calibration", "voice-safety", "close-panel"
    )

    /** VocalParams fields the panel adjusts live, by control id. */
    val PARAM_CONTROL_FIELDS: Map<String, String> = mapOf(
        "pitch" to "pitchShift",
        "tone" to "toneEq",
        "cluster" to "cluster",
        "monster" to "monster",
        "grit" to "grit",
        "metal" to "metal",
        "space" to "space",
        "words" to "words",
        "distortion" to "distortionAmount",
        "distortion-kind" to "distortionType",
        "correction-strength" to "correctionStrength",
        "correction-speed" to "correctionSpeed",
        "correction-key" to "correctionKey",
        "noise-gate" to "gateAmount",
        "de-esser" to "deEss",
        "breath-reducer" to "breathReduce",
        "hum-remover" to "humRemove",
        "mouth-click-reducer" to "clickReduce",
        "normalize" to "normalize",
        "formant" to "formantShift",
        "harmonizer" to "harmonizer",
        "vocoder" to "vocoderAmount",
        "flanger" to "flanger",
        "phaser" to "phaser",
        "telephone" to "telephone",
        "megaphone" to "megaphone",
        "whisper-enhancer" to "whisperEnhance",
        "growl-enhancer" to "growlEnhance",
        "stutter" to "stutter",
        "reverse" to "reverse",
        "chorus" to "chorusAmount",
        "reverb" to "reverbAmount",
        "delay-echo" to "delayAmount",
        "ring-mod" to "ringModAmount",
        "bitcrush" to "bitcrushAmount",
        "pitch-fix-keep-formant" to "correctionKeepFormant",
        "breathiness" to "breathiness",
        "pitcher-mix" to "pitcherMix"
    )
}

/**
 * Every sound-shaping control in Shape Sound (per music row),
 * shown open — no hidden fold (Bunny Dec 17 2026: the user gets
 * as much ability to change things as possible to get just the
 * right sounds). Tests pin this inventory complete against
 * [SoundShape] + the shaping fields on [Channel], so a new
 * engine parameter cannot ship without its own easy control.
 * Save This Sound / My Sounds keep the whole set.
 */
object ShapeSoundPanel {
    /** Control id -> SoundShape field it adjusts live. */
    val SHAPE_CONTROL_FIELDS: Map<String, String> = mapOf(
        "distortion" to "distortion",
        "distortion-kind" to "distortionType",
        "pitch" to "pitchSemitones",
        "fine-pitch" to "fineCents",
        "octave" to "octave",
        "tone" to "tone",
        "resonance" to "resonance",
        "attack" to "attackScale",
        "length" to "lengthScale",
        "warmth" to "warmth",
        "glide" to "glide",
        "detune-width" to "detuneWidth",
        "sidechain" to "sidechain",
        "sustain" to "sustain",
        "lfo-wobble" to "lfoAmount",
        "lfo-speed" to "lfoRate",
        "trance-gate" to "gateAmount",
        "stutter" to "stutterAmount"
    )

    /** Control id -> Channel shaping field it adjusts live. */
    val CHANNEL_CONTROL_FIELDS: Map<String, String> = mapOf(
        "volume" to "volume",
        "pan" to "pan",
        "mute" to "mute",
        "solo" to "solo",
        "drive" to "drive",
        "filter-cutoff" to "cutoff",
        "delay-echo" to "delaySend",
        "reverb" to "reverbSend",
        "chorus" to "chorusSend",
        "eq-low" to "eqLow",
        "eq-mid" to "eqMid",
        "eq-high" to "eqHigh",
        "compressor" to "compAmount",
        "mixer-bus" to "bus",
        "sample-root-note" to "sampleRootMidi"
    )
}
