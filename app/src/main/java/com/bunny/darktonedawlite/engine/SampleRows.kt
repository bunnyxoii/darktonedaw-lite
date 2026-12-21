package com.bunny.darktonedawlite.engine

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Sample rows in the grid (3.31, Bunny Dec 20): a whole imported
 * song or sample lives on its own row under the vocal rows, like
 * a vocal row — blocks on squares, move/copy/trim/remove, row
 * volume/pan/mute/solo, and every clip edit (trim, pitch, speed,
 * stretch, fades, reverse, effect sends, optional vocal preset)
 * through the existing clip editor. Blocks are [AudioClip]s with
 * rowId set, so stereo, save/load, undo (project JSON), export
 * and the playlist all keep working exactly as before. Playlist
 * clips (rowId 0) and the music pattern are never touched here:
 * the pattern only ever changes by hand.
 */
object SampleRows {

    fun secondsPerStep(project: Project): Double =
        VocalGridRows.secondsPerStep(project)

    private fun nextRowId(project: Project): Int {
        val used = project.sampleTracks.map { it.id }.toHashSet()
        val maxId = used.maxOrNull() ?: 0
        if (maxId < Int.MAX_VALUE) return maxId + 1
        var id = 1
        while (id in used) id++
        return id
    }

    /** One sample row ready to use; existing rows kept exactly. */
    fun ensureDefaultRow(project: Project): List<SampleTrack> {
        if (project.sampleTracks.isEmpty()) addRow(project)
        return project.sampleTracks
    }

    fun addRow(project: Project, name: String? = null): SampleTrack {
        val names = project.sampleTracks.map { it.name }.toSet()
        var n = project.sampleTracks.size + 1
        var rowName = name?.trim()?.takeIf { it.isNotEmpty() } ?: "Samples $n"
        while (rowName in names) { n++; rowName = "Samples $n" }
        val track = SampleTrack(nextRowId(project), rowName)
        project.sampleTracks.add(track)
        return track
    }

    fun rowFor(project: Project, clip: AudioClip): SampleTrack? =
        if (clip.rowId == 0) null
        else project.sampleTracks.firstOrNull { it.id == clip.rowId }

    fun blocksOnRow(project: Project, rowId: Int): List<AudioClip> =
        project.audioClips.filter { it.rowId == rowId }
            .sortedBy { blockStartStep(project, it) }

    /**
     * Remove a row. Its blocks are NOT deleted: they go back to
     * being playlist clips (rowId 0), so no imported song/sample
     * is ever lost by removing a row. Returns blocks kept, or -1.
     */
    fun removeRow(project: Project, rowId: Int): Int {
        val track = project.sampleTracks.firstOrNull { it.id == rowId }
            ?: return -1
        var kept = 0
        for (clip in project.audioClips) if (clip.rowId == rowId) {
            clip.rowId = 0; kept++
        }
        project.sampleTracks.remove(track)
        return kept
    }

    fun duplicateRow(
        project: Project, rowId: Int, copyBlocks: Boolean = true
    ): SampleTrack? {
        val source = project.sampleTracks.firstOrNull { it.id == rowId }
            ?: return null
        val copy = source.copy()
        copy.id = nextRowId(project)
        val names = project.sampleTracks.map { it.name }.toSet()
        var name = source.name + " copy"
        var n = 2
        while (name in names) { name = source.name + " copy $n"; n++ }
        copy.name = name
        val at = project.sampleTracks.indexOf(source)
        project.sampleTracks.add(at + 1, copy)
        if (copyBlocks) for (block in blocksOnRow(project, rowId)) {
            val b = block.copy(); b.rowId = copy.id
            project.audioClips.add(b)
        }
        return copy
    }

    fun blockStartStep(project: Project, clip: AudioClip): Double =
        clip.startBar.coerceIn(0, 1023) *
            project.stepsPerBar.coerceIn(4, 32).toDouble() +
            finiteOr(clip.startStepOffset, 0.0).coerceIn(-4096.0, 4096.0)

    /** Squares the block spans at the song tempo (at least 1). */
    fun blockDurationSteps(project: Project, clip: AudioClip): Double {
        val sec = finiteOr(clip.playLengthSec(), 0.0)
        if (sec <= 0.0) return VocalGridRows.FALLBACK_DURATION_STEPS
        return maxOf(1.0, sec / secondsPerStep(project))
    }

    /** Move a block to a row + square. Pattern never touched. */
    fun moveBlock(
        project: Project, clip: AudioClip, newRowId: Int, newStartStep: Double
    ): Boolean {
        if (newRowId != 0 &&
            project.sampleTracks.none { it.id == newRowId }) return false
        if (!newStartStep.isFinite()) return false
        val spb = project.stepsPerBar.coerceIn(4, 32)
        val step = floor(newStartStep).coerceIn(0.0, 1023.0 * spb)
        clip.rowId = newRowId
        clip.startBar = (step / spb).toInt().coerceIn(0, 1023)
        clip.startStepOffset = step - clip.startBar * spb
        return true
    }

    fun copyBlock(
        project: Project, clip: AudioClip, newRowId: Int, newStartStep: Double
    ): AudioClip? {
        val copy = clip.copy()
        if (!moveBlock(project, copy, newRowId, newStartStep)) return null
        project.audioClips.add(copy)
        return copy
    }

    /**
     * Trim the block's end to [steps] squares by moving only the
     * trim numbers — the audio file is never changed. Returns the
     * new trim end seconds, or -1 when it cannot be trimmed.
     */
    fun trimBlockEnd(project: Project, clip: AudioClip, steps: Double): Double {
        if (!steps.isFinite() || steps < 1.0) return -1.0
        val dur = finiteOr(clip.durationSec, 0.0)
        if (dur <= 0.0) return -1.0
        val speed = finiteOr(clip.speed, 1.0).coerceIn(0.25, 4.0)
        val stretch = finiteOr(clip.stretch, 1.0).coerceIn(0.25, 4.0)
        val loops = clip.loopCount.coerceIn(1, 64)
        val playSec = steps * secondsPerStep(project)
        val trimmedSec = playSec * speed / stretch / loops
        val start = finiteOr(clip.trimStartSec, 0.0).coerceIn(0.0, dur)
        val end = (start + trimmedSec).coerceIn(start + 0.01, dur)
        clip.trimEndSec = end
        return end
    }

    /** Trim the start later by [steps] squares and move the block
     *  later the same amount, so what you hear stays in place. */
    fun trimBlockStart(project: Project, clip: AudioClip, steps: Double): Boolean {
        if (!steps.isFinite() || steps <= 0.0) return false
        val dur = finiteOr(clip.durationSec, 0.0)
        if (dur <= 0.0) return false
        val speed = finiteOr(clip.speed, 1.0).coerceIn(0.25, 4.0)
        val stretch = finiteOr(clip.stretch, 1.0).coerceIn(0.25, 4.0)
        val addSec = steps * secondsPerStep(project) * speed / stretch
        val end = if (clip.trimEndSec > clip.trimStartSec)
            clip.trimEndSec else dur
        val newStart = clip.trimStartSec + addSec
        if (newStart >= end - 0.01) return false
        val oldStep = blockStartStep(project, clip)
        clip.trimStartSec = newStart
        return moveBlock(project, clip, clip.rowId, oldStep + steps)
    }

    fun removeBlock(project: Project, clip: AudioClip): Boolean =
        project.audioClips.remove(clip)

    /** Row + block mute/solo. Playlist clips: block mute/solo only
     *  among themselves is NOT applied (old songs sound the same);
     *  solo/mute only bite on sample-row blocks. */
    fun audible(project: Project, clip: AudioClip): Boolean {
        if (clip.rowId == 0) return true
        val row = rowFor(project, clip) ?: return true
        if (row.mute || clip.mute) return false
        val anyRowSolo = project.sampleTracks.any { it.solo }
        if (anyRowSolo && !row.solo) return false
        val anyBlockSolo = project.audioClips.any {
            it.rowId == clip.rowId && it.solo
        }
        if (anyBlockSolo && !clip.solo) return false
        return true
    }

    fun rowVolume(project: Project, clip: AudioClip): Float =
        rowFor(project, clip)?.let {
            finiteOr(it.volume, 0.9f).coerceIn(0f, 2f)
        } ?: 1f

    fun combinedPan(project: Project, clip: AudioClip): Float {
        val rowPan = rowFor(project, clip)?.let {
            finiteOr(it.pan, 0f).coerceIn(-1f, 1f)
        } ?: 0f
        return (finiteOr(clip.pan, 0f) + rowPan).coerceIn(-1f, 1f)
    }

    /** Put an imported clip on a row at a square (whole song/sample). */
    fun placeOnRow(
        project: Project, clip: AudioClip, rowId: Int, startStep: Double = 0.0
    ): Boolean {
        if (clip !in project.audioClips) project.audioClips.add(clip)
        return moveBlock(project, clip, rowId, startStep)
    }

    /** Squares needed to show every sample block. */
    fun columnsToShowBlocks(project: Project): Int {
        var end = 0.0
        for (clip in project.audioClips) if (clip.rowId != 0) {
            end = maxOf(end, blockStartStep(project, clip) +
                blockDurationSteps(project, clip))
        }
        return ceil(end).toInt().coerceAtLeast(0)
    }
}
