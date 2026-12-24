package com.bunny.cryptwave.engine

/**
 * Bunny's law (Dec 12, 2026): the grid pattern ONLY changes when she
 * changes it herself, by hand. Recording vocals, switching tabs,
 * rotating the phone, opening menus/dialogs, autosaving and restoring
 * must never swap, reset or edit the pattern/song underneath her.
 *
 * This file is the pure, testable core of that law:
 *  - [GridViewState] is everything about "where she is" on the grid.
 *    Navigation returns it unchanged; only [GridViewState.manualSelect]
 *    (her tapping a pattern name) changes the pattern, and only an
 *    explicit length change may clamp the step page.
 *  - [VocalTakeGuard] snapshots the song side (patterns, blocks, tempo,
 *    mutes, everything except the vocal tracks themselves) before a
 *    vocal take, and restores her view + mute settings exactly after
 *    it — alone or over music, named/saved or cancelled. The only
 *    difference allowed afterwards is the new vocal track.
 *  - [ProjectNormalize] is the load/restore tidy-up, extracted from the
 *    UI so tests can prove it preserves lengths/notes/rows exactly
 *    (only out-of-range values are pulled back into range, and shorter
 *    patterns are padded with empty copies of the song's own rows).
 */
data class GridViewState(
    val patternIndex: Int,
    val stepPage: Int,
    val selectedChannelIndex: Int,
    val modeSong: Boolean
) {
    /**
     * Tab switches, rotation, dialogs, menus, returning to the grid:
     * the view is EXACTLY as she left it. Navigation changes nothing.
     */
    fun navigation(): GridViewState = this

    /**
     * The one and only way the grid pattern changes: she tapped that
     * pattern's name herself. Step page goes back to the first page
     * of the pattern she chose (her choice, plainly shown).
     */
    fun manualSelect(index: Int, patternCount: Int): GridViewState =
        copy(
            patternIndex = index.coerceIn(0, maxOf(0, patternCount - 1)),
            stepPage = 0
        )

    /** Step page clamped only when it is genuinely past the pattern end. */
    fun clampedToPattern(lengthSteps: Int): GridViewState {
        val pageCount = maxOf(1, (lengthSteps + 15) / 16)
        return if (stepPage in 0 until pageCount) this
        else copy(stepPage = stepPage.coerceIn(0, pageCount - 1))
    }
}

/**
 * Snapshot taken before a vocal take (alone or over music) so the
 * take can never change the pattern/song she returns to.
 *
 * The song side is compared canonically: the project JSON with the
 * vocal tracks removed. That covers patterns (names, lengths, rows,
 * every note and block adjustment), song blocks, tempo, swing,
 * sections, automation, audio clips, layers and mute settings.
 */
class VocalTakeGuard private constructor(
    val view: GridViewState,
    val musicMuted: Boolean,
    val vocalsMuted: Boolean,
    val vocalClipCountBefore: Int,
    private val songSideBefore: String
) {
    /**
     * Put her view and mute settings back exactly as they were and
     * report whether the song side is untouched. Playback-only
     * overrides (hearing music/vocals during the take) never touch
     * the project, so this should always be true; if some future
     * code path mutates the song during a take, [songSideUnchanged]
     * catches it in tests instead of Bunny finding a changed grid.
     */
    fun restoreAfterTake(project: Project): GridViewState {
        project.musicMuted = musicMuted
        project.vocalsMuted = vocalsMuted
        return view
    }

    /** True when patterns/song/mutes are identical to before the take. */
    fun songSideUnchanged(project: Project): Boolean =
        canonicalSongSide(project) == songSideBefore

    companion object {
        fun capture(project: Project, view: GridViewState): VocalTakeGuard =
            VocalTakeGuard(
                view = view,
                musicMuted = project.musicMuted,
                vocalsMuted = project.vocalsMuted,
                vocalClipCountBefore = project.vocalClips.size,
                songSideBefore = canonicalSongSide(project)
            )

        /**
         * Project JSON with vocal tracks removed, via a save/load
         * round-trip copy so the live project is never mutated.
         * Mute settings are part of the song side on purpose: a take
         * must not silently unmute (or mute) anything she set.
         */
        fun canonicalSongSide(project: Project): String {
            val copy = ProjectIO.load(ProjectIO.save(project))
            copy.vocalClips.clear()
            // Vocal rows are the vocal side too: a take landing on
            // its row must not look like a song-side change.
            copy.vocalRows.clear()
            return ProjectIO.save(copy)
        }
    }
}

/**
 * Load/restore tidy-up (was inline in the UI). Preserves the song
 * exactly: pattern lengths stay as saved (16 stays 16, 32 stays 32),
 * notes/rows/blocks are never edited. Only genuinely out-of-range
 * values are pulled back, and a pattern with fewer rows than the
 * song's widest pattern is padded with empty copies of those rows
 * (rows are song-wide: row 3 means the same sound in every pattern).
 */
object ProjectNormalize {
    /**
     * Normalise [target] in place. Returns the (possibly clamped)
     * pattern index and selected channel — clamped only when they
     * point outside the loaded song, never reset to a default.
     */
    fun normalize(
        target: Project,
        currentPatternIndex: Int,
        selectedChannelIndex: Int
    ): Pair<Int, Int> {
        if (target.patterns.isEmpty()) {
            target.patterns.add(Pattern("Pattern 1"))
        }
        var rowCount = target.patterns.maxOfOrNull { it.channels.size } ?: 10
        // Rows are uncapped; only the corrupt-load safety bound applies.
        rowCount = rowCount.coerceIn(1, LOAD_SAFETY_MAX_CHANNELS)
        val template = target.patterns.firstOrNull { it.channels.size == rowCount }
        for (eachPattern in target.patterns) {
            eachPattern.lengthSteps =
                PatternLengths.preserved(eachPattern.lengthSteps)
            while (eachPattern.channels.size > rowCount) {
                eachPattern.channels.removeAt(eachPattern.channels.size - 1)
            }
            while (eachPattern.channels.size < rowCount) {
                val idx = eachPattern.channels.size
                val copy = template?.channels?.getOrNull(idx)?.copy()
                    ?: Channel.defaultFor(
                        InstrumentId.CORE[idx % InstrumentId.CORE.size]
                    )
                copy.notes.clear()
                eachPattern.channels.add(copy)
            }
        }
        target.blocks.removeAll { it.patternIndex !in target.patterns.indices }
        target.bpm = target.bpm.coerceIn(40.0, 240.0)
        return currentPatternIndex.coerceIn(0, target.patterns.size - 1) to
            selectedChannelIndex.coerceIn(0, rowCount - 1)
    }
}
