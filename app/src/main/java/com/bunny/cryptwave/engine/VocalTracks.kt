package com.bunny.cryptwave.engine

/**
 * Named vocal tracks: several takes overlay in the song, each with
 * its own volume, pan, effects, mute and solo. Music and vocals are
 * separate sides, each muteable on its own. Pure, unit-tested.
 */
object VocalTracks {

    /** Name shown for a track: hers, or a plain take number. */
    fun displayName(clip: VocalClip, index: Int): String =
        clip.name.ifBlank { "Vocal take ${index + 1}" }

    /**
     * Next free take name: "Take 1", "Take 2"... never reusing a name
     * that is already on a track, so takes stay tellable-apart.
     */
    fun nextTakeName(project: Project): String {
        val used = project.vocalClips.map { it.name.trim().lowercase() }.toSet()
        var n = 1
        while ("take $n" in used) n++
        return "Take $n"
    }

    /**
     * Does this track sound? Muted tracks don't; if any track is
     * soloed, only soloed tracks sound; the vocals side mute
     * silences every track.
     */
    fun isAudible(clip: VocalClip, project: Project): Boolean =
        VocalGridRows.isAudible(project, clip)

    /**
     * Comp takes, plainly: keep this take, mute the other takes that
     * start at the same bar (they were other tries at the same part).
     * Tracks at other bars — harmonies, later sections — are left
     * alone. Nothing is deleted; unmute any take to bring it back.
     * Returns how many takes were muted.
     */
    fun compKeepOnly(project: Project, keep: VocalClip): Int {
        var muted = 0
        keep.mute = false
        VocalGridRows.rowFor(project, keep)?.mute = false
        for (clip in project.vocalClips) {
            if (clip !== keep && clip.startBar == keep.startBar && !clip.mute) {
                clip.mute = true
                clip.solo = false
                muted++
            }
        }
        return muted
    }

    /** Latency nudge in steps: vocals land this much earlier. */
    fun latencySteps(latencyMs: Double, bpm: Double): Double =
        latencyMs.coerceIn(0.0, 1000.0) / 1000.0 *
            bpm.coerceIn(30.0, 300.0) / 60.0 * 4.0

    /** Where a vocal track starts, in song steps, latency applied. */
    fun clipStartStep(clip: VocalClip, project: Project): Double =
        clip.startStep(project) -
            latencySteps(project.vocalLatencyMs, project.bpm)

    /**
     * Latency nudge in samples. The engine starts the raw take this
     * many samples in, at the bar line — so a take at bar 1 with a
     * nudge still plays (its late start is trimmed), instead of
     * being scheduled before the song begins and lost.
     */
    fun latencySamples(latencyMs: Double): Int =
        (latencyMs.coerceIn(0.0, 1000.0) * SAMPLE_RATE / 1000.0).toInt()

    /** Pan slider percent (-100 left .. +100 right) to stored pan. */
    fun panPercentToPan(percent: Int): Float =
        percent.coerceIn(-100, 100) / 100f

    fun panToPercent(pan: Float): Int =
        (pan.coerceIn(-1f, 1f) * 100f).toInt()

    /** Offset in samples (signed): + starts later, - starts earlier. */
    fun offsetSamples(offsetMs: Double): Int =
        (offsetMs.coerceIn(-2000.0, 2000.0) * SAMPLE_RATE / 1000.0).toInt()

    fun offsetWords(offsetMs: Double): String = when {
        offsetMs > 0.5 -> "${offsetMs.toInt()} ms late"
        offsetMs < -0.5 -> "${(-offsetMs).toInt()} ms early"
        else -> "in time"
    }

    fun speedWords(speed: Double): String =
        if (speed == 1.0) "normal speed" else "${speed}x speed"

    /**
     * Sync align: put every vocal track at the same bar, offsets
     * cleared, so all takes load/play at the same time. Speeds,
     * volumes, pans, effects, mute/solo are left alone.
     */
    fun alignAllToBar(project: Project, bar: Int): Int {
        for (clip in project.vocalClips) {
            clip.startBar = bar.coerceAtLeast(0)
            clip.startStepOffset = 0.0
            clip.offsetMs = 0.0
            VocalGridRows.rowFor(project, clip)?.offsetMs = 0.0
        }
        return project.vocalClips.size
    }

    fun panWords(pan: Float): String = when {
        pan < -0.05f -> "Left ${(-pan * 100).toInt()}%"
        pan > 0.05f -> "Right ${(pan * 100).toInt()}%"
        else -> "Centre"
    }
}
