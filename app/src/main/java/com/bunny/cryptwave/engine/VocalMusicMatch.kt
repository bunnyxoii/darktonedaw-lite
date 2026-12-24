package com.bunny.cryptwave.engine

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Vocal Music Match (Bunny, Dec 19 2026): one big button that makes
 * the vocals sit with the music automatically —
 *  - sync: vocal blocks nudge onto the beat / grid step they were
 *    already nearly on, and a take whose length is nearly a whole
 *    number of bars/beats is tempo-fitted (row speed) to land
 *    exactly on the grid at the song tempo;
 *  - pitch: the key + scale are read from the music's own notes
 *    (bass notes count extra for the root) and pitch correction is
 *    set to that key, natural speed, voice size kept;
 *  - tone: vocal Tone/EQ, reverb and delay move toward the music's
 *    brightness and space;
 *  - level: vocal row volume moves toward the music's level so the
 *    voice sits on top without burying it.
 *
 * Non-destructive by design: it only moves the same settings she
 * can already adjust by hand (block place, row speed/offset,
 * correction key/scale/strength, tone, reverb/delay amounts, row
 * volume). No recording is rewritten, no preset is replaced, no
 * effect layer is removed. Everything stays adjustable after, and
 * the UI takes an undo snapshot first, so Undo takes the whole
 * match back in one step.
 */
object VocalMusicMatch {

    const val LABEL = "Vocal Music Match"

    private val NOTE_NAMES = listOf(
        "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    )

    /** What the music itself says: key, brightness, space, level. */
    data class Analysis(
        val bpm: Double,
        /** Pitch class 0=C .. 11=B, or -1 when the music has no notes. */
        val keyRoot: Int,
        val scale: CorrectionScale?,
        /** 0..1 share of music-note weight inside the chosen scale. */
        val keyConfidence: Double,
        val musicNotes: Int,
        /** Targets the vocals move toward (blended, never slammed). */
        val toneEqTarget: Float,
        val reverbTarget: Float,
        val delayTarget: Float,
        val volumeTarget: Float,
        val hasMusic: Boolean
    ) {
        val keyName: String
            get() = if (keyRoot in 0..11 && scale != null) {
                "${NOTE_NAMES[keyRoot]} ${scale.displayName}"
            } else "no key found (music has no notes yet)"
    }

    data class Result(
        val changed: Boolean,
        val analysis: Analysis,
        val rowsMatched: Int,
        val clipsAligned: Int,
        val rowsTempoFitted: Int,
        /** Plain words for the status line / dialog. */
        val summary: String
    )

    /**
     * Read the music: patterns placed in the song (each placement
     * counts), or every pattern once when nothing is placed yet.
     * Drums do not vote on the key; muted rows do not vote at all.
     */
    fun analyze(project: Project): Analysis {
        val patterns: List<Pattern> = if (project.blocks.isNotEmpty()) {
            project.blocks.mapNotNull {
                project.patterns.getOrNull(it.patternIndex)
            }
        } else project.patterns

        val hist = DoubleArray(12)
        var musicNotes = 0
        var weightSum = 0.0
        var brightnessSum = 0.0
        var reverbSum = 0.0
        var delaySum = 0.0
        var volumeSum = 0.0

        for (pattern in patterns) {
            for (channel in pattern.channels) {
                if (channel.mute || channel.notes.isEmpty()) continue
                for (note in channel.notes) {
                    val w = note.lengthSteps.coerceIn(0.25, 16.0) *
                        note.velocity.coerceIn(0.05f, 1f).toDouble()
                    musicNotes++
                    weightSum += w
                    val eqTilt = ((channel.eqHigh - channel.eqLow) + 1f) / 2f
                    brightnessSum += w *
                        (channel.cutoff.coerceIn(0f, 1f) * 0.7 + eqTilt * 0.3)
                    reverbSum += w * channel.reverbSend.coerceIn(0f, 1f)
                    delaySum += w * channel.delaySend.coerceIn(0f, 1f)
                    volumeSum += w * channel.volume.coerceIn(0f, 1.2f)
                    if (!channel.instrument.isDrum) {
                        val pc = ((note.midi + note.blockPitch.roundToInt()) % 12 + 12) % 12
                        // Bass notes say where home is: extra root vote.
                        hist[pc] += w * if (channel.instrument.isBassLike) 1.6 else 1.0
                    }
                }
            }
        }

        val totalHist = hist.sum()
        var bestRoot = -1
        var bestScale: CorrectionScale? = null
        var bestScore = Double.NEGATIVE_INFINITY
        var bestIn = 0.0
        if (totalHist > 0.0) {
            // Minor first: ties keep the darker key this music lives in.
            val scales = listOf(
                CorrectionScale.MINOR, CorrectionScale.HARMONIC_MINOR,
                CorrectionScale.MELODIC_MINOR, CorrectionScale.DORIAN,
                CorrectionScale.PHRYGIAN, CorrectionScale.MINOR_PENTATONIC,
                CorrectionScale.MAJOR, CorrectionScale.MAJOR_PENTATONIC
            )
            for (scale in scales) {
                for (root in 0..11) {
                    var inW = 0.0
                    for (interval in scale.intervals) {
                        inW += hist[(root + interval) % 12]
                    }
                    val outW = totalHist - inW
                    val score = inW - 1.5 * outW +
                        0.35 * hist[root] + 0.15 * hist[(root + 7) % 12]
                    if (score > bestScore + 1e-9) {
                        bestScore = score
                        bestRoot = root
                        bestScale = scale
                        bestIn = inW
                    }
                }
            }
        }

        val hasMusic = weightSum > 0.0
        val brightness = if (hasMusic) brightnessSum / weightSum else 0.6
        val musicReverb = if (hasMusic) reverbSum / weightSum else 0.12
        val musicDelay = if (hasMusic) delaySum / weightSum else 0.0
        val musicVolume = if (hasMusic) volumeSum / weightSum else 0.85

        return Analysis(
            bpm = if (project.bpm.isFinite()) {
                project.bpm.coerceIn(30.0, 300.0)
            } else 120.0,
            keyRoot = bestRoot,
            scale = bestScale,
            keyConfidence = if (totalHist > 0.0) bestIn / totalHist else 0.0,
            musicNotes = musicNotes,
            // Bright music -> brighter voice, dark music -> darker,
            // kept inside a musical range either way.
            toneEqTarget = ((brightness - 0.6) * 1.2)
                .toFloat().coerceIn(-0.45f, 0.55f),
            reverbTarget = (0.15 + musicReverb * 0.9)
                .toFloat().coerceIn(0.10f, 0.75f),
            delayTarget = (0.08 + musicDelay * 0.8)
                .toFloat().coerceIn(0.05f, 0.60f),
            volumeTarget = (musicVolume * 1.1)
                .toFloat().coerceIn(0.60f, 1.0f),
            hasMusic = hasMusic
        )
    }

    /**
     * Match vocals to the music. [rowIndex] null = every vocal row
     * that has blocks; otherwise just that row (grid panel). Only
     * hand-adjustable settings move; recordings are never touched.
     */
    fun apply(project: Project, rowIndex: Int? = null): Result {
        VocalGridRows.ensure(project)
        val analysis = analyze(project)
        val rows: List<VocalRow> = if (rowIndex != null) {
            listOfNotNull(project.vocalRows.getOrNull(rowIndex))
        } else {
            project.vocalRows.filter {
                VocalGridRows.clipsOnRow(project, it).isNotEmpty()
            }
        }
        if (rows.isEmpty() || rows.all {
                VocalGridRows.clipsOnRow(project, it).isEmpty()
            }
        ) {
            return Result(
                changed = false, analysis = analysis, rowsMatched = 0,
                clipsAligned = 0, rowsTempoFitted = 0,
                summary = "$LABEL: record or load a vocal first, " +
                    "then it can match it to the music."
            )
        }

        var clipsAligned = 0
        var rowsTempoFitted = 0
        val spb = project.stepsPerBar.coerceIn(4, 32)
        val beatSteps = maxOf(1, spb / 4)
        val stepMs = 60_000.0 / analysis.bpm / 4.0

        for (row in rows) {
            val clips = VocalGridRows.clipsOnRow(project, row)

            // ---- tone / space / level / pitch correction ----
            if (analysis.hasMusic) {
                matchParams(row.params, analysis, mainChain = true)
                // Layers keep their own sound; only their key follows
                // the music (and tone/space nudge gently), so a stack
                // never gets double-corrected by surprise.
                for (clip in clips) {
                    for (layer in clip.effectStack) {
                        if (!layer.bypass) {
                            matchParams(layer.params, analysis, mainChain = false)
                        }
                    }
                }
                row.volume = blend(row.volume, analysis.volumeTarget, 0.7f)
                    .coerceIn(0.05f, 1.2f)
            }

            // ---- sync: nudge blocks onto the beat/grid ----
            // Chopped pieces that touch/overlap each other (split,
            // paste, crossfade) are one arrangement: only the head
            // of each touching chain snaps, the rest keep their
            // exact place relative to it — a crossfade overlap or
            // a chop point is deliberate, not sloppy timing.
            val offsetSteps = row.offsetMs / stepMs
            var allSnapped = clips.isNotEmpty()
            val snappedAt = HashMap<VocalClip, Double>()
            val sorted = clips.sortedBy { it.startStep(project) }
            var chainHeadPos: Double? = null
            var chainHeadTarget: Double? = null
            var chainEnd = Double.NEGATIVE_INFINITY
            for (clip in sorted) {
                val pos = clip.startStep(project) + offsetSteps
                val duration = if (clip.durationSteps > 0.0)
                    clip.durationSteps else spb.toDouble()
                val inChain = chainHeadPos != null &&
                    pos <= chainEnd + 0.01
                if (!inChain) {
                    chainHeadPos = pos
                    val nearestBeat =
                        (pos / beatSteps).roundToInt() * beatSteps.toDouble()
                    val nearestStep = pos.roundToInt().toDouble()
                    chainHeadTarget = when {
                        abs(pos - nearestBeat) <= 1.0 -> nearestBeat
                        abs(pos - nearestStep) <= 0.4 -> nearestStep
                        else -> null
                    }
                }
                val headPos = chainHeadPos!!
                val headTarget = chainHeadTarget
                if (headTarget == null) {
                    allSnapped = false
                } else {
                    val target = headTarget + (pos - headPos)
                    snappedAt[clip] = target.coerceAtLeast(0.0)
                    if (!inChain && abs(target - pos) > 0.01) {
                        clipsAligned++
                    }
                }
                chainEnd = maxOf(chainEnd, pos + duration)
            }
            if (allSnapped) {
                // The row offset is baked into the snapped places.
                for ((clip, target) in snappedAt) {
                    VocalGridRows.placeAtStep(project, clip, target)
                }
                row.offsetMs = 0.0
            } else {
                // Offset stays for the un-snapped blocks; snapped
                // blocks are placed so they still land on the grid.
                for ((clip, target) in snappedAt) {
                    VocalGridRows.placeAtStep(
                        project, clip, (target - offsetSteps).coerceAtLeast(0.0)
                    )
                }
            }

            // ---- tempo fit: near-whole-bars take lands exactly ----
            val longest = clips.maxByOrNull { it.durationSteps }
            if (longest != null && longest.durationSteps >= beatSteps * 1.5) {
                val unit = if (longest.durationSteps >= spb * 0.75) {
                    spb.toDouble()
                } else beatSteps.toDouble()
                val targetSteps =
                    maxOf(unit, (longest.durationSteps / unit).roundToInt() * unit)
                val ratio = longest.durationSteps / targetSteps
                // A chopped arrangement whose whole span already
                // lands on whole bars is already fitted — fitting
                // one piece of it would tear holes between pieces.
                val spanStart = clips.minOf { it.startStep(project) }
                val spanEnd = clips.maxOf {
                    it.startStep(project) +
                        maxOf(it.durationSteps, 0.0)
                }
                val span = spanEnd - spanStart
                val spanTarget = maxOf(
                    unit, (span / unit).roundToInt() * unit)
                val spanAlreadyLands = span > 0.0 &&
                    abs(span / spanTarget - 1.0) < 0.01
                // A chopped arrangement of many different-sized
                // pieces must not be tempo-fitted just because its
                // longest piece is near a whole bar — that would
                // move her crossfades and paste places. Fit a
                // multi-piece row only when every piece is off the
                // grid by the same ratio (one take, chopped), so
                // scaling them all keeps the arrangement intact.
                val allSameRatio = clips.all { clip ->
                    val d = clip.durationSteps
                    if (d <= 0.0) true else {
                        val multiple = maxOf(
                            unit, (d / unit).roundToInt() * unit)
                        abs(d / multiple - ratio) < 0.015
                    }
                }
                if (!spanAlreadyLands && allSameRatio &&
                    abs(ratio - 1.0) in 0.01..0.10) {
                    val oldSpeed = row.speed.coerceIn(0.25, 4.0)
                    val newSpeed = (oldSpeed * ratio).coerceIn(0.5, 2.0)
                    if (abs(newSpeed - oldSpeed) > 0.001) {
                        // Same recording, new grid length: duration
                        // scales inverse to speed, nothing is cut.
                        // Pieces that touched each other stay
                        // touching (their starts move with the
                        // chain); a separate later take keeps its
                        // bar exactly where she put it.
                        val scale = oldSpeed / newSpeed
                        val ordered = clips
                            .sortedBy { it.startStep(project) }
                        var shift = 0.0
                        var prevEnd = Double.NEGATIVE_INFINITY
                        for (clip in ordered) {
                            val start = clip.startStep(project)
                            if (start > prevEnd + 0.01) shift = 0.0
                            val oldDuration = clip.durationSteps
                            if (shift != 0.0) {
                                VocalGridRows.placeAtStep(
                                    project, clip,
                                    (start + shift).coerceAtLeast(0.0))
                            }
                            if (oldDuration > 0.0) {
                                clip.durationSteps = oldDuration * scale
                                shift += clip.durationSteps - oldDuration
                            }
                            prevEnd = maxOf(prevEnd, start + oldDuration)
                        }
                        row.speed = newSpeed
                        rowsTempoFitted++
                    }
                }
            }

            VocalGridRows.applyRowToClips(project, row)
        }

        val keyWords = if (analysis.keyRoot >= 0) {
            "pitch correction set to ${analysis.keyName}"
        } else "no music notes yet, so pitch correction was left as-is"
        val summary = "$LABEL done: $keyWords at " +
            "${analysis.bpm.roundToInt()} BPM, tone/reverb/level matched " +
            "to the music, $clipsAligned block(s) lined up on the grid" +
            (if (rowsTempoFitted > 0) {
                ", $rowsTempoFitted row(s) tempo-fitted to whole bars"
            } else "") +
            ". Nothing was rewritten — every setting is still " +
            "adjustable, and Undo takes the whole match back."
        return Result(
            changed = true, analysis = analysis,
            rowsMatched = rows.size, clipsAligned = clipsAligned,
            rowsTempoFitted = rowsTempoFitted, summary = summary
        )
    }

    private fun blend(current: Float, target: Float, amount: Float): Float =
        if (current.isFinite()) current + (target - current) * amount
        else target

    /** Effective amount when a knob is still preset-driven (-1). */
    private fun effective(amount: Float, space: Float): Float =
        if (amount >= 0f) amount else (space * 0.8f).coerceIn(0f, 1f)

    private fun matchParams(
        params: VocalParams, analysis: Analysis, mainChain: Boolean
    ) {
        val amount = if (mainChain) 0.7f else 0.35f
        params.toneEq = blend(params.toneEq, analysis.toneEqTarget, amount)
            .coerceIn(-1f, 1f)
        params.reverbAmount = blend(
            effective(params.reverbAmount, params.space),
            analysis.reverbTarget, amount
        ).coerceIn(0f, 1f)
        params.delayAmount = blend(
            effective(params.delayAmount, params.space),
            analysis.delayTarget, amount
        ).coerceIn(0f, 1f)
        if (analysis.keyRoot in 0..11 && analysis.scale != null) {
            params.correctionKey = analysis.keyRoot
            params.correctionScale = analysis.scale
            params.correctionMinor =
                analysis.scale == CorrectionScale.MINOR ||
                    analysis.scale == CorrectionScale.HARMONIC_MINOR ||
                    analysis.scale == CorrectionScale.MELODIC_MINOR ||
                    analysis.scale == CorrectionScale.MINOR_PENTATONIC
            params.correctionFormantKeep = true
            if (mainChain) {
                // Turn correction on musically; never weaken a
                // stronger setting she already chose.
                params.correctionStrength =
                    maxOf(params.correctionStrength, 0.7f)
                params.correctionSpeed =
                    blend(params.correctionSpeed, 0.45f, 0.5f)
                        .coerceIn(0.1f, 0.9f)
            }
        }
    }
}
