package com.bunny.cryptwave.engine

/**
 * The two ways to record a vocal (V3.5, Bunny: she only saw
 * "record vocals with music" and the music played no matter what).
 *
 *  - [ALONE]: NO music playback and NO other vocal tracks while
 *    recording. Silent by default: no count-in, no metronome unless
 *    she turns them on herself. Nothing auto-plays after the take
 *    either; she presses Play when she is ready to hear it in place.
 *  - [OVER_MUSIC]: the song (music + other vocal tracks) plays
 *    while she sings over it. Done stops everything (V3.6): the
 *    old auto-replay blasted the song on while she named the take
 *    and left a different pattern playing than the grid showed.
 *    She presses Play Vocals + Music herself to hear it in place.
 *
 * Pure and unit-tested: the UI asks [VocalRecordModes.plan] what may
 * sound, so "alone" can never quietly turn into "over music".
 */
enum class VocalRecordMode {
    ALONE,
    OVER_MUSIC
}

/** What may sound while one vocal take is being recorded. */
data class VocalRecordPlan(
    val mode: VocalRecordMode,
    /** Song music plays while recording. */
    val playMusic: Boolean,
    /** Other vocal tracks play while recording. */
    val playOtherVocals: Boolean,
    /** 4 clicks before recording starts. */
    val countIn: Boolean,
    /** Click on every beat while recording. */
    val metronome: Boolean,
    /** Song auto-plays after Done so the take is heard in place. */
    val replayAfterTake: Boolean
) {
    /** Nothing at all sounds while recording (the alone default). */
    val silentWhileRecording: Boolean
        get() = !playMusic && !playOtherVocals && !countIn && !metronome
}

object VocalRecordModes {

    /** Beats of count-in clicks before a take. */
    const val COUNT_IN_BEATS = 4

    /**
     * Alone is silent by default: count-in and metronome both start
     * OFF and only sound if she turns them on. Over Music keeps its
     * old default: count-in on, no metronome (the music is the guide).
     */
    fun defaultCountIn(mode: VocalRecordMode): Boolean =
        mode == VocalRecordMode.OVER_MUSIC

    fun defaultMetronome(mode: VocalRecordMode): Boolean = false

    /**
     * The plan for one take. In ALONE mode music and other vocals
     * NEVER play, whatever the count-in/metronome choices are, and
     * nothing auto-plays afterwards. In OVER_MUSIC mode the music
     * and other takes play; nothing auto-plays after Done.
     */
    fun plan(
        mode: VocalRecordMode,
        countIn: Boolean,
        metronome: Boolean
    ): VocalRecordPlan = when (mode) {
        VocalRecordMode.ALONE -> VocalRecordPlan(
            mode = mode,
            playMusic = false,
            playOtherVocals = false,
            countIn = countIn,
            metronome = metronome,
            replayAfterTake = false
        )
        VocalRecordMode.OVER_MUSIC -> VocalRecordPlan(
            mode = mode,
            playMusic = true,
            playOtherVocals = true,
            countIn = countIn,
            metronome = metronome,
            replayAfterTake = false
        )
    }

    /** Milliseconds per beat at [bpm] (clamped like the song tempo). */
    fun beatMs(bpm: Double): Long =
        (60000.0 / bpm.coerceIn(40.0, 240.0)).toLong()

    /**
     * Which metronome beat [elapsedMs] into a take falls on
     * (0-based), or -1 before the take starts. The UI clicks when
     * this number changes; beat 0 is the downbeat she starts on.
     */
    fun metronomeBeat(elapsedMs: Long, bpm: Double): Int {
        if (elapsedMs < 0L) return -1
        val beat = beatMs(bpm).coerceAtLeast(1L)
        return (elapsedMs / beat).toInt()
    }

    /** Accent the first beat of each 4-beat bar. */
    fun isAccentBeat(beat: Int): Boolean = beat >= 0 && beat % 4 == 0
}
