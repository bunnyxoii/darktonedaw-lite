package com.bunny.cryptwave.engine

/**
 * Record My Keys: tap Record, play the keys, tap Done, and what was
 * played is put into the chart (the pattern grid) for the row that was
 * picked. Pure (no Android), unit-tested with exact numbers.
 *
 * Timing works two ways, and the UI picks per note:
 *  - music playing: the note's place is the playhead step;
 *  - nothing playing: the note's place is worked out from the tempo —
 *    how long after Record (after the count-in) the key was pressed,
 *    at the song's BPM. 16 steps = 1 bar = 4 beats, so one beat is
 *    4 steps.
 * Either way the place wraps round the pattern, like playing over a
 * loop, and how long the key was held is measured on the clock.
 *
 * Nothing is written into the chart until Done. That is what makes
 * Cancel safe and Replace safe: old notes only come out at Done, and
 * Undo Last Take can put them back exactly.
 */

/** What Done does with notes that are already in the row. Plain words. */
enum class RecordMyKeysMode(val displayName: String, val plainWords: String) {
    LAYER(
        "Add on top",
        "Add on top — keep the notes that are already there"
    ),
    REPLACE(
        "Replace row",
        "Replace row — old notes come out of every row you play in this take"
    )
}

/** One key press captured during a take, before Done fills the chart. */
data class CapturedKey(
    val channelIndex: Int,
    val midi: Int,
    val velocity: Float,
    /** Place in the pattern, in steps (fractional, wraps at Done). */
    val startStep: Double,
    /** How long the key was held, in steps. */
    val lengthSteps: Double
)

/**
 * What one finished take did, kept so Undo Last Take can reverse it
 * exactly: the take's layer notes come out and, for Replace, the old
 * notes that were taken out go back in.
 */
class AppliedTake(
    val layerId: Int,
    val name: String,
    val addedCount: Int,
    /** Old notes removed by Replace, by channel row (copies). */
    val removedByChannel: Map<Int, List<NoteEvent>>
)

object RecordMyKeys {

    /** Gentle tidy by default; Off (exactly as played) is an option. */
    val DEFAULT_QUANTIZE: QuantizeStrength = QuantizeStrength.LIGHT

    /** Steps in one beat: 16 steps a bar, 4 beats a bar. */
    const val STEPS_PER_BEAT: Double = 4.0

    /** How many steps pass in [elapsedMs] at [bpm]. Exact tempo maths. */
    fun stepsForElapsed(elapsedMs: Long, bpm: Double): Double {
        val safeBpm = if (bpm.isFinite()) bpm.coerceIn(40.0, 240.0) else 120.0
        return elapsedMs.coerceAtLeast(0L) / 1000.0 *
            safeBpm / 60.0 * STEPS_PER_BEAT
    }

    /**
     * Where a key pressed [elapsedMs] after recording started lands in
     * a pattern of [patternLengthSteps], when nothing is playing.
     * Wraps round the loop.
     */
    fun stepAtElapsed(elapsedMs: Long, bpm: Double, patternLengthSteps: Int): Double {
        val length = maxOf(1, patternLengthSteps)
        val step = stepsForElapsed(elapsedMs, bpm) % length
        return if (step < 0) step + length else step
    }

    /** Where a key pressed at playhead [playheadStep] lands. Wraps. */
    fun stepAtPlayhead(playheadStep: Double, patternLengthSteps: Int): Double {
        val length = maxOf(1, patternLengthSteps)
        val step = playheadStep % length
        return if (step < 0) step + length else step
    }

    /**
     * How long a key held for [heldMs] is, in steps at [bpm]. Never
     * shorter than a quarter step, never longer than the pattern.
     */
    fun heldSteps(heldMs: Long, bpm: Double, patternLengthSteps: Int): Double =
        stepsForElapsed(heldMs, bpm)
            .coerceIn(0.25, maxOf(1, patternLengthSteps).toDouble())

    /** Keep a picked row inside the rows that exist. */
    fun clampRow(rowIndex: Int, rowCount: Int): Int =
        rowIndex.coerceIn(0, maxOf(0, rowCount - 1))

    /**
     * Done: fill the chart from a captured take.
     *
     * LAYER adds the take on top as its own layer (old notes stay).
     * REPLACE first takes the old notes out of every row the take
     * played in — only those rows — then puts the take in.
     *
     * An empty take changes nothing at all (Replace never erases a row
     * for a take with no notes) and returns null.
     */
    fun applyTake(
        project: Project,
        pattern: Pattern,
        captured: List<CapturedKey>,
        mode: RecordMyKeysMode,
        quantize: QuantizeStrength,
        takeName: String
    ): AppliedTake? {
        val usable = captured.filter { it.channelIndex in pattern.channels.indices }
        if (usable.isEmpty()) return null
        val removedByChannel = mutableMapOf<Int, List<NoteEvent>>()
        if (mode == RecordMyKeysMode.REPLACE) {
            for (channelIndex in usable.map { it.channelIndex }.distinct()) {
                val channel = pattern.channels[channelIndex]
                removedByChannel[channelIndex] = channel.notes.map { it.copy() }
                channel.notes.clear()
            }
        }
        val layerId = Overdub.beginPass(project, takeName)
        for (key in usable) {
            Overdub.recordNote(
                pattern, key.channelIndex, key.midi, key.velocity,
                key.startStep, key.lengthSteps, layerId, quantize
            )
        }
        // Count what is really in the chart (playing the same key in
        // the same block twice in one take keeps the last one).
        val added = Overdub.layerNoteCount(project, layerId)
        if (added == 0) {
            // Should not happen (rows were checked), but never leave a
            // Replace half-done: put the old notes back.
            Overdub.removeLayer(project, layerId)
            restoreRemoved(pattern, removedByChannel)
            return null
        }
        return AppliedTake(layerId, takeName, added, removedByChannel)
    }

    /**
     * Undo one finished take exactly: its notes come out, and any old
     * notes Replace took out go back in. Returns notes removed.
     * Undoing the same take twice does nothing the second time.
     */
    fun undoTake(project: Project, pattern: Pattern, take: AppliedTake): Int {
        val removed = Overdub.removeLayer(project, take.layerId)
        restoreRemoved(pattern, take.removedByChannel)
        return removed
    }

    private fun restoreRemoved(
        pattern: Pattern,
        removedByChannel: Map<Int, List<NoteEvent>>
    ) {
        for ((channelIndex, notes) in removedByChannel) {
            val channel = pattern.channels.getOrNull(channelIndex) ?: continue
            // Count identical notes already in the row, so restoring
            // never doubles a note up (undo twice, or a note the user
            // put back by hand) but real duplicates still come back.
            fun keyOf(note: NoteEvent) =
                "${note.layerId}|${note.midi}|${note.startStep}|${note.lengthSteps}"
            val alreadyThere = mutableMapOf<String, Int>()
            for (note in channel.notes) {
                alreadyThere[keyOf(note)] = (alreadyThere[keyOf(note)] ?: 0) + 1
            }
            for (note in notes) {
                val key = keyOf(note)
                val count = alreadyThere[key] ?: 0
                if (count > 0) {
                    alreadyThere[key] = count - 1
                } else {
                    channel.notes.add(note.copy())
                }
            }
        }
    }
}

/** Result of putting a synth take into the grid. */
class SynthGridTake(
    val channelIndex: Int,
    val createdChannel: Boolean,
    val applied: AppliedTake
) {
    val addedCount: Int get() = applied.addedCount
}

/**
 * Record Keys to Grid (Bunny, Dec 20): synth keys become editable
 * grid blocks on a dedicated row carrying the exact synth sound.
 * Same capture timing/quantize/wrap as Record My Keys; notes are
 * added on top (never replace), undoable as one take. An empty
 * take creates no row and changes nothing.
 */
object SynthGridRecord {

    fun rowName(patchName: String, layeredName: String?): String =
        "Synth: " + (layeredName?.takeIf { it.isNotBlank() }
            ?: patchName.ifBlank { "Synth" })

    fun applySynthTake(
        project: Project,
        pattern: Pattern,
        captured: List<CapturedKey>,
        patchEncoded: String?,
        layeredEncoded: String?,
        rowName: String,
        quantize: QuantizeStrength,
        takeName: String
    ): SynthGridTake? {
        if (captured.isEmpty()) return null
        if (patchEncoded.isNullOrBlank() && layeredEncoded.isNullOrBlank()) {
            return null
        }
        // Same sound already has a row in this pattern: reuse it,
        // so repeated takes stack on one row per sound.
        var channelIndex = pattern.channels.indexOfFirst {
            it.synthPatchEncoded == patchEncoded &&
                it.synthLayeredEncoded == layeredEncoded
        }
        val created = channelIndex < 0
        if (created) {
            pattern.channels.add(
                Channel(
                    instrument = InstrumentId.LEAD,
                    name = rowName,
                    volume = 0.85f,
                    synthPatchEncoded = patchEncoded,
                    synthLayeredEncoded = layeredEncoded
                )
            )
            channelIndex = pattern.channels.size - 1
        }
        val remapped = captured.map { it.copy(channelIndex = channelIndex) }
        val applied = RecordMyKeys.applyTake(
            project, pattern, remapped, RecordMyKeysMode.LAYER,
            quantize, takeName
        )
        if (applied == null) {
            // Never leave an empty new row behind a failed take.
            if (created) pattern.channels.removeAt(channelIndex)
            return null
        }
        return SynthGridTake(channelIndex, created, applied)
    }

    /**
     * Undo a synth grid take: its blocks come out; a row this take
     * created is removed too when it is left empty. Returns true
     * when the row was removed (row indices after it shift).
     */
    fun undoSynthTake(
        project: Project, pattern: Pattern, take: SynthGridTake
    ): Boolean {
        RecordMyKeys.undoTake(project, pattern, take.applied)
        if (!take.createdChannel) return false
        val channel = pattern.channels.getOrNull(take.channelIndex)
            ?: return false
        if (channel.isSynthGridRow && channel.notes.isEmpty()) {
            pattern.channels.removeAt(take.channelIndex)
            return true
        }
        return false
    }
}

/**
 * Auto-naming for synth recordings (Bunny, Dec 20): no naming
 * prompt — "Synth Recording 1", 2, 3... in the same library as
 * every other synth song. Next unused number across existing
 * names (gaps fill), so reloads never overwrite a recording.
 * Grid rows named "Synth Recording N — <patch>" count too.
 */
object SynthRecordingNames {
    private val pattern = Regex("""^Synth Recording (\d+)(?:\s.*)?$""")

    fun nextNumber(existingNames: Collection<String>): Int {
        val used = existingNames.mapNotNull {
            pattern.matchEntire(it.trim())?.groupValues?.get(1)?.toIntOrNull()
        }.toSet()
        var n = 1
        while (n in used) n++
        return n
    }

    fun nextName(existingNames: Collection<String>): String =
        "Synth Recording ${nextNumber(existingNames)}"
}
