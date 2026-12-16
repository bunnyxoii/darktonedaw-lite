package com.bunny.darktonedawlite.engine

/**
 * Channel rows (v2.3.4): add, duplicate and remove as many rows as
 * you want — there is NO row limit when you are making music.
 *
 * The only bound in the whole app is a load-safety one: a damaged
 * or fake project file claiming more than
 * [MAX_LOAD_CHANNELS_PER_PATTERN] rows in one pattern (or more than
 * [MAX_LOAD_CHANNELS_TOTAL] rows in the whole song) is refused with
 * a plain error instead of trying to build millions of rows and
 * freezing the phone. That bound only ever bites on loading a
 * broken file; adding rows by hand is never blocked.
 */
const val MAX_LOAD_CHANNELS_PER_PATTERN = 4096
const val MAX_LOAD_CHANNELS_TOTAL = 32768

object ChannelRows {

    /**
     * Add one row to every pattern (rows are song-wide, so a row
     * means the same sound everywhere). With [copyFromIndex] the new
     * row copies that row's sound; its notes are copied only in
     * [currentPattern] (the pattern being looked at), so duplicating
     * never silently fills the other patterns with notes.
     * Returns the new row's index. Never refuses for row count.
     */
    fun addRow(
        project: Project,
        instrument: InstrumentId,
        copyFromIndex: Int = -1,
        currentPattern: Pattern? = null
    ): Int {
        if (project.patterns.isEmpty()) project.patterns.add(Pattern())
        val reference = currentPattern ?: project.patterns.first()
        val existingNames = reference.channels.map { it.displayName() }.toSet()
        for (eachPattern in project.patterns) {
            val newChannel = if (copyFromIndex >= 0 &&
                copyFromIndex in eachPattern.channels.indices
            ) {
                val copy = eachPattern.channels[copyFromIndex].copy()
                if (eachPattern !== reference) copy.notes.clear()
                copy.name = uniqueName(copy.displayName() + " copy", existingNames)
                copy
            } else {
                Channel.defaultFor(instrument)
            }
            eachPattern.channels.add(newChannel)
        }
        return reference.channels.size - 1
    }

    /** Duplicate a row (sound + this pattern's notes). No limit. */
    fun duplicateRow(project: Project, index: Int, currentPattern: Pattern? = null): Int {
        val reference = currentPattern ?: project.patterns.firstOrNull()
            ?: return -1
        val source = reference.channels.getOrNull(index) ?: return -1
        return addRow(project, source.instrument, copyFromIndex = index,
            currentPattern = reference)
    }

    /**
     * Remove a row from every pattern. The last row can never be
     * removed (a song needs at least one channel). Automation lanes
     * for the removed row go with it and later lanes shift down, so
     * automation keeps pointing at the row it was drawn for.
     * Returns true when a row was removed.
     */
    fun removeRow(project: Project, index: Int): Boolean {
        val rowCount = project.patterns.maxOfOrNull { it.channels.size } ?: 0
        if (rowCount <= 1 || index !in 0 until rowCount) return false
        for (eachPattern in project.patterns) {
            if (index in eachPattern.channels.indices) {
                eachPattern.channels.removeAt(index)
            }
        }
        project.automation.removeAll { it.channelIndex == index }
        for (lane in project.automation) {
            if (lane.channelIndex > index) lane.channelIndex--
        }
        return true
    }

    /**
     * Make every pattern the same row count by PADDING the shorter
     * ones with empty rows. Never removes or truncates a row, however
     * many there are — a 40-row song stays 40 rows, a 400-row song
     * stays 400 rows. Returns the row count.
     */
    fun normalizeRows(project: Project): Int {
        if (project.patterns.isEmpty()) project.patterns.add(Pattern())
        var rowCount = project.patterns.maxOfOrNull { it.channels.size } ?: 0
        if (rowCount < 1) rowCount = 1
        val template = project.patterns.firstOrNull { it.channels.size == rowCount }
        for (eachPattern in project.patterns) {
            while (eachPattern.channels.size < rowCount) {
                val idx = eachPattern.channels.size
                val copy = template?.channels?.getOrNull(idx)?.copy()
                    ?: Channel.defaultFor(
                        InstrumentId.CORE[idx % InstrumentId.CORE.size])
                copy.notes.clear()
                eachPattern.channels.add(copy)
            }
        }
        return rowCount
    }

    /**
     * Pad [target] (e.g. a loaded loop) and every song pattern to the
     * same row count. Never removes a row and never changes notes:
     * if the loop has more rows than the song, the song gains empty
     * rows so a row still means the same sound everywhere.
     */
    fun padPatternToSongRows(project: Project, target: Pattern): Int {
        val rowCount = maxOf(
            project.patterns.maxOfOrNull { it.channels.size } ?: 0,
            target.channels.size, 1
        )
        while (target.channels.size < rowCount) {
            val idx = target.channels.size
            val copy = project.patterns.firstOrNull()
                ?.channels?.getOrNull(idx)?.copy()
                ?: Channel.defaultFor(
                    InstrumentId.CORE[idx % InstrumentId.CORE.size])
            copy.notes.clear()
            target.channels.add(copy)
        }
        for (eachPattern in project.patterns) {
            while (eachPattern.channels.size < rowCount) {
                val idx = eachPattern.channels.size
                val copy = target.channels.getOrNull(idx)?.copy()
                    ?: Channel.defaultFor(
                        InstrumentId.CORE[idx % InstrumentId.CORE.size])
                copy.notes.clear()
                eachPattern.channels.add(copy)
            }
        }
        return rowCount
    }

    /** Rows that would actually sound (not muted, solo respected, has notes). */
    fun playingRowCount(pattern: Pattern): Int {
        val anySolo = pattern.channels.any { it.solo }
        return pattern.channels.count { channel ->
            channel.notes.isNotEmpty() && !channel.mute &&
                (!anySolo || channel.solo)
        }
    }

    /**
     * Plain-words CPU guard for many rows playing. This only ever
     * WARNS — it never blocks adding or playing rows.
     */
    fun cpuWarningText(rowCount: Int, playingRows: Int, cpuPercent: Float): String? {
        if (cpuPercent <= 65f) return null
        return when {
            cpuPercent > 85f && playingRows >= 40 ->
                "The phone is working very hard (${cpuPercent.toInt()}%) " +
                    "with $playingRows rows playing. You can keep adding " +
                    "rows — nothing is blocked — but if the sound crackles, " +
                    "mute a row or freeze one to audio " +
                    "(Shape Sound → Freeze This Channel)."
            cpuPercent > 85f ->
                "The phone is working very hard (${cpuPercent.toInt()}%). " +
                    "If the sound crackles, mute a channel, or freeze one " +
                    "to audio (Shape Sound → Freeze This Channel)."
            playingRows >= 40 ->
                "Phone load: ${cpuPercent.toInt()}% with $playingRows rows " +
                    "playing (of $rowCount rows). That is a lot of rows " +
                    "sounding at once — you can keep adding, nothing is " +
                    "blocked, but muting or freezing a row helps if it " +
                    "starts to crackle."
            else -> null
        }
    }

    private fun uniqueName(base: String, existing: Set<String>): String {
        if (base !in existing) return base
        var n = 2
        while ("$base $n" in existing) n++
        return "$base $n"
    }
}
