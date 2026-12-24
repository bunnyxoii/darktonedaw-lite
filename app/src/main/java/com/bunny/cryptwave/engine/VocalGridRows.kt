package com.bunny.cryptwave.engine

import kotlin.math.floor

/**
 * Vocal grid rows (Bunny, Dec 17): vocals sit on the grid like the
 * other sounds — 3 grid lines just for vocals to start, more can be
 * added, each row adjusted with its own boxes. A vocal block is a
 * [VocalClip] placed on a row at a step, spanning its duration.
 *
 * Migration law: an old song's takes keep sounding EXACTLY as they
 * did. Each old take gets its own row carrying its exact settings
 * (volume, pan, mute, solo, preset, every tweak, offset, speed),
 * then empty rows fill up to 3. Nothing is lost, the pattern is
 * never touched. A song saved with rows keeps exactly those rows —
 * removing rows down to 1 stays removed.
 */
object VocalGridRows {

    const val START_ROWS = 3

    fun rowFor(project: Project, clip: VocalClip): VocalRow? =
        project.vocalRows.firstOrNull { it.id == clip.trackId }

    fun rowIndexOf(project: Project, clip: VocalClip): Int =
        project.vocalRows.indexOfFirst { it.id == clip.trackId }

    fun clipsOnRow(project: Project, row: VocalRow): List<VocalClip> =
        project.vocalClips.filter { it.trackId == row.id }

    private fun nextId(project: Project): Int =
        (project.vocalRows.maxOfOrNull { it.id } ?: -1) + 1

    private fun freshName(project: Project): String {
        val used = project.vocalRows.map { it.name.trim().lowercase() }.toSet()
        var n = 1
        while ("vocals $n" in used) n++
        return "Vocals $n"
    }

    /**
     * Make sure every block sits on a row and a fresh/old song has
     * its 3 vocal lines. Idempotent; safe to call on load, save,
     * render and screen build. Existing rows/blocks are preserved
     * exactly — only unplaced blocks gain a row of their own.
     */
    fun ensure(project: Project) {
        // Repair duplicate/negative ids without touching settings.
        val seen = mutableSetOf<Int>()
        for (row in project.vocalRows) {
            if (row.id < 0 || row.id in seen) row.id = nextId(project)
            seen.add(row.id)
        }
        val hadRows = project.vocalRows.isNotEmpty()
        // Unplaced blocks (old songs, or a take added by an older
        // screen): each gets its own row with its exact settings.
        for (clip in project.vocalClips) {
            if (rowFor(project, clip) == null) {
                val row = VocalRow.fromClip(
                    nextId(project),
                    clip.name.ifBlank { freshName(project) },
                    clip
                )
                project.vocalRows.add(row)
                clip.trackId = row.id
                syncClipFromRow(clip, row)
            }
        }
        if (!hadRows) {
            while (project.vocalRows.size < START_ROWS) {
                project.vocalRows.add(VocalRow(nextId(project), freshName(project)))
            }
        }
        if (project.vocalRows.isEmpty()) {
            project.vocalRows.add(VocalRow(0, "Vocals 1"))
        }
    }

    /** Add a fresh empty vocal row. Returns its index. */
    fun add(project: Project, name: String? = null): Int {
        ensure(project)
        val row = VocalRow(nextId(project), name?.ifBlank { null } ?: freshName(project))
        project.vocalRows.add(row)
        return project.vocalRows.size - 1
    }

    /**
     * Duplicate a row: same settings, and its blocks come along as
     * copies in the same places (like duplicating a music row with
     * its notes). Returns the new row index, or -1.
     */
    fun duplicate(project: Project, index: Int): Int {
        ensure(project)
        val source = project.vocalRows.getOrNull(index) ?: return -1
        val used = project.vocalRows.map { it.name.trim().lowercase() }.toSet()
        var name = source.name + " copy"
        if (name.lowercase() in used) {
            var n = 2
            while ("$name $n".lowercase() in used) n++
            name = "$name $n"
        }
        val row = source.copy(nextId(project), name)
        project.vocalRows.add(row)
        for (clip in clipsOnRow(project, source)) {
            val copy = clip.copy()
            copy.trackId = row.id
            syncClipFromRow(copy, row)
            project.vocalClips.add(copy)
        }
        return project.vocalRows.size - 1
    }

    fun canRemove(project: Project, index: Int): Boolean =
        project.vocalRows.size > 1 && index in project.vocalRows.indices

    /**
     * Remove a row and the blocks on it (the UI asks first and says
     * how many blocks go). Never below 1 row. Returns false and
     * changes nothing when it is the last row.
     */
    fun remove(project: Project, index: Int): Boolean {
        if (!canRemove(project, index)) return false
        val row = project.vocalRows.removeAt(index)
        project.vocalClips.removeAll { it.trackId == row.id }
        return true
    }

    fun rename(project: Project, index: Int, name: String): Boolean {
        val row = project.vocalRows.getOrNull(index) ?: return false
        val clean = name.trim()
        if (clean.isEmpty()) return false
        row.name = clean
        return true
    }

    /** Row settings -> the block's synced legacy copy. */
    fun syncClipFromRow(clip: VocalClip, row: VocalRow) {
        clip.preset = row.preset
        clip.volume = row.volume
        // Shared object: a slider mutating either side is heard live.
        clip.params = row.params
        clip.pan = row.pan
        clip.mute = row.mute
        clip.solo = row.solo
        clip.offsetMs = row.offsetMs
        clip.speed = row.speed
        clip.syncedPreset = row.preset
        clip.syncedVolume = row.volume
        clip.syncedPan = row.pan
        clip.syncedMute = row.mute
        clip.syncedSolo = row.solo
        clip.syncedOffsetMs = row.offsetMs
        clip.syncedSpeed = row.speed
        clip.syncedParamsRef = row.params
    }

    /**
     * Row boxes vs an older screen tweaking a block directly
     * (clip.preset/params/volume/... assigned or mutated): whichever
     * side changed since they last agreed wins, then they agree
     * again. Called before rendering/saving so tweaks are always
     * heard live and never lost.
     */
    fun reconcile(project: Project, clip: VocalClip) {
        val row = rowFor(project, clip) ?: return
        if (clip.params !== row.params &&
            row.params === clip.syncedParamsRef
        ) {
            row.params = clip.params
        }
        if (row.preset == clip.syncedPreset && clip.preset != clip.syncedPreset) {
            row.preset = clip.preset
        }
        if (row.volume == clip.syncedVolume && clip.volume != clip.syncedVolume) {
            row.volume = clip.volume
        }
        if (row.pan == clip.syncedPan && clip.pan != clip.syncedPan) {
            row.pan = clip.pan
        }
        if (row.mute == clip.syncedMute && clip.mute != clip.syncedMute) {
            row.mute = clip.mute
        }
        if (row.solo == clip.syncedSolo && clip.solo != clip.syncedSolo) {
            row.solo = clip.solo
        }
        if (row.offsetMs == clip.syncedOffsetMs &&
            clip.offsetMs != clip.syncedOffsetMs
        ) {
            row.offsetMs = clip.offsetMs
        }
        if (row.speed == clip.syncedSpeed && clip.speed != clip.syncedSpeed) {
            row.speed = clip.speed
        }
        syncClipFromRow(clip, row)
    }

    fun reconcileAll(project: Project) {
        ensure(project)
        for (clip in project.vocalClips) reconcile(project, clip)
        for (row in project.vocalRows) applyRowToClips(project, row)
    }

    /** After a row's boxes change: every block on it follows. */
    fun applyRowToClips(project: Project, row: VocalRow) {
        for (clip in clipsOnRow(project, row)) syncClipFromRow(clip, row)
    }

    /**
     * An older screen changed this block's own settings (Vocals tab
     * sliders/mute/preset): the row takes them on, so the row boxes
     * and the block never disagree.
     */
    fun syncRowFromClip(project: Project, clip: VocalClip) {
        ensure(project)
        val row = rowFor(project, clip) ?: return
        row.preset = clip.preset
        row.volume = clip.volume
        row.params = clip.params
        row.pan = clip.pan
        row.mute = clip.mute
        row.solo = clip.solo
        row.offsetMs = clip.offsetMs
        row.speed = clip.speed
        applyRowToClips(project, row)
    }

    /** Place a block at a song step (bar + offset inside the bar). */
    fun placeAtStep(project: Project, clip: VocalClip, startStep: Double) {
        // A non-number step must never poison a block's place.
        if (!startStep.isFinite()) return
        val spb = project.stepsPerBar.coerceIn(4, 32)
        val step = startStep.coerceAtLeast(0.0)
        clip.startBar = floor(step / spb).toInt()
        clip.startStepOffset = step - clip.startBar * spb
    }

    /** Move a block to another row and/or step. It sounds like its new row. */
    fun moveBlock(
        project: Project, clip: VocalClip, rowIndex: Int, startStep: Double
    ): Boolean {
        // Place first, then ensure: a just-recorded block added to
        // the song a moment ago must not gain a spare row of its own.
        val row = project.vocalRows.getOrNull(rowIndex) ?: run {
            ensure(project)
            project.vocalRows.getOrNull(rowIndex) ?: return false
        }
        clip.trackId = row.id
        ensure(project)
        placeAtStep(project, clip, startStep)
        syncClipFromRow(clip, row)
        return true
    }

    /** Copy a block to a row/step; the original stays. Returns the copy. */
    fun copyBlock(
        project: Project, clip: VocalClip, rowIndex: Int, startStep: Double
    ): VocalClip? {
        val row = project.vocalRows.getOrNull(rowIndex) ?: run {
            ensure(project)
            project.vocalRows.getOrNull(rowIndex) ?: return null
        }
        val copy = clip.copy()
        copy.trackId = row.id
        ensure(project)
        placeAtStep(project, copy, startStep)
        syncClipFromRow(copy, row)
        project.vocalClips.add(copy)
        return copy
    }

    fun removeBlock(project: Project, clip: VocalClip): Boolean =
        project.vocalClips.remove(clip)

    /**
     * Split a block at a song step inside it: two blocks, same row,
     * the second starting exactly there with its trim moved on by
     * the part already played. Returns the new second block, or
     * null when the step is not inside the block.
     */
    fun splitBlock(project: Project, clip: VocalClip, atStep: Double): VocalClip? {
        if (!atStep.isFinite()) return null
        ensure(project)
        val start = clip.startStep(project)
        val duration = if (clip.durationSteps > 0.0) clip.durationSteps
            else project.stepsPerBar.coerceIn(4, 32).toDouble()
        val elapsed = atStep - start
        if (elapsed <= 0.0 || elapsed >= duration) return null
        val secPerStep = 60.0 / project.bpm.coerceIn(30.0, 300.0) / 4.0
        val speed = (rowFor(project, clip)?.speed ?: clip.speed).coerceIn(0.25, 4.0)
        val playedSec = elapsed * secPerStep * speed
        val second = clip.copy()
        placeAtStep(project, second, atStep)
        second.trimStartSec = clip.trimStartSec + playedSec
        second.durationSteps = duration - elapsed
        // First block now ends where the split is.
        clip.durationSteps = elapsed
        val newTrimEnd = clip.trimStartSec + playedSec
        if (clip.trimEndSec < 0.0 || newTrimEnd < clip.trimEndSec) {
            clip.trimEndSec = newTrimEnd
        }
        project.vocalClips.add(second)
        return second
    }

    /**
     * Trim a block: play only [trimStartSec]..[trimEndSec] of the
     * recording (-1 end = to the end), optionally setting how many
     * grid steps it spans. Invalid trims change nothing.
     */
    fun trimBlock(
        clip: VocalClip, trimStartSec: Double, trimEndSec: Double,
        durationSteps: Double = clip.durationSteps
    ): Boolean {
        if (!trimStartSec.isFinite() || !trimEndSec.isFinite() ||
            !durationSteps.isFinite()) return false
        if (trimStartSec < 0.0) return false
        if (trimEndSec >= 0.0 && trimEndSec <= trimStartSec) return false
        if (durationSteps < 0.0) return false
        clip.trimStartSec = trimStartSec
        clip.trimEndSec = trimEndSec
        clip.durationSteps = durationSteps
        return true
    }

    /** Grid length of a recording of [seconds] at the song tempo. */
    fun durationStepsFor(project: Project, seconds: Double): Double {
        val secPerStep = 60.0 / project.bpm.coerceIn(30.0, 300.0) / 4.0
        return (seconds.coerceAtLeast(0.0) / secPerStep).coerceAtLeast(1.0)
    }

    /** Does this block sound? Row + block mute/solo, side mute. */
    /** Per-take comping: muted take, or another take on the row is
     *  comp-soloed and this one is not. Row boxes untouched. */
    fun takeSilent(project: Project, clip: VocalClip): Boolean {
        if (clip.takeMute) return true
        val rowTakes = project.vocalClips.filter { it.trackId == clip.trackId }
        return rowTakes.any { it.takeSolo } && !clip.takeSolo
    }

    fun isAudible(project: Project, clip: VocalClip): Boolean {
        reconcile(project, clip)
        if (takeSilent(project, clip)) return false
        if (project.vocalsMuted || clip.mute) return false
        val row = rowFor(project, clip)
        if (row != null && row.mute) return false
        val anySolo = project.vocalClips.any { it.solo } ||
            project.vocalRows.any { it.solo }
        if (!anySolo) return true
        return clip.solo || (row?.solo == true)
    }
}
