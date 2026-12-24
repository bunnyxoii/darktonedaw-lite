package com.bunny.cryptwave.engine

import kotlin.math.abs
import kotlin.math.min

/**
 * Voice clip editing (Bunny, Dec 19): cut a voice clip, copy a
 * certain part and paste it, take a part out, edit just a small
 * part with its own effects, and drop a part over another part.
 *
 * Every edit is non-destructive: pieces are [VocalClip]s pointing
 * into the SAME untouched recording file with trim points, so the
 * original recording is never changed and Undo (whole-song
 * snapshots in the UI) always brings the exact song back. The
 * music pattern is never touched — only vocal blocks on a vocal
 * row move. Playback, export, Vocal Music Match, voice layers /
 * Bake and Section Loop all see ordinary vocal blocks, so edits
 * work with all of them.
 *
 * Positions are song steps (grid squares). A section is
 * [fromStep, toStep). Plain-words errors: a bad section changes
 * nothing and says why.
 */
data class VocalEditResult(
    val clip: VocalClip? = null,
    val count: Int = 0,
    val error: String? = null
) {
    val ok: Boolean get() = error == null
}

object VocalClipEdit {

    /** Crash-safety bound on vocal blocks in one song. */
    const val MAX_BLOCKS = 1000
    /** Furthest paste/delete step (256 bars at 16 steps/bar). */
    const val MAX_STEP = 4096.0
    private const val EPS = 1e-6

    fun secPerStep(project: Project): Double {
        // A damaged file can carry a non-finite BPM; coerceIn
        // passes NaN straight through, so guard it plainly.
        val bpm = if (project.bpm.isFinite()) {
            project.bpm.coerceIn(30.0, 300.0)
        } else 120.0
        return 60.0 / bpm / 4.0
    }

    fun speedOf(project: Project, clip: VocalClip): Double {
        val speed = VocalGridRows.rowFor(project, clip)?.speed
            ?: clip.speed
        return if (speed.isFinite()) speed.coerceIn(0.25, 4.0)
        else 1.0
    }

    /**
     * How many grid steps this block really spans. Old songs may
     * not know (durationSteps 0): work it out from the trim, or
     * the recording length when the caller knows it.
     */
    fun durationStepsOf(
        project: Project, clip: VocalClip, audioSec: Double? = null
    ): Double {
        if (clip.durationSteps.isFinite() &&
            clip.durationSteps > 0.0) return clip.durationSteps
        val playedSec = when {
            clip.trimEndSec > clip.trimStartSec ->
                clip.trimEndSec - clip.trimStartSec
            audioSec != null && audioSec > clip.trimStartSec ->
                audioSec - clip.trimStartSec
            else -> return project.stepsPerBar.coerceIn(4, 32).toDouble()
        }
        val steps = playedSec / speedOf(project, clip) /
            secPerStep(project)
        return if (steps.isFinite()) steps.coerceAtLeast(0.25)
        else project.stepsPerBar.coerceIn(4, 32).toDouble()
    }

    fun endStepOf(
        project: Project, clip: VocalClip, audioSec: Double? = null
    ): Double = clip.startStep(project) +
        durationStepsOf(project, clip, audioSec)

    /** Pin a known length onto the block so splits are exact. */
    fun ensureDuration(
        project: Project, clip: VocalClip, audioSec: Double? = null
    ): Double {
        if (clip.durationSteps <= 0.0) {
            clip.durationSteps = durationStepsOf(project, clip, audioSec)
            if (clip.trimEndSec <= clip.trimStartSec) {
                clip.trimEndSec = clip.trimStartSec +
                    clip.durationSteps * secPerStep(project) *
                    speedOf(project, clip)
            }
        }
        return clip.durationSteps
    }

    /** Plain-words check of a section inside one clip, or null. */
    fun sectionError(
        project: Project, clip: VocalClip,
        fromStep: Double, toStep: Double, audioSec: Double? = null
    ): String? {
        val start = clip.startStep(project)
        val end = endStepOf(project, clip, audioSec)
        return when {
            !fromStep.isFinite() || !toStep.isFinite() ->
                "Those step numbers are not numbers I can use. " +
                    "Nothing changed."
            toStep <= fromStep ->
                "The end step must be after the start step. " +
                    "Nothing changed."
            fromStep < start - EPS || toStep > end + EPS ->
                "That part is outside this clip (it runs from step " +
                    "${start.toInt() + 1} to step ${end.toInt()}). " +
                    "Pick steps inside it. Nothing changed."
            else -> null
        }
    }

    /**
     * Split a clip at a song step (playhead or a picked point):
     * two blocks, same row, second starts exactly there. The
     * original fade-in stays on the first, fade-out on the second.
     */
    fun splitAt(
        project: Project, clip: VocalClip, atStep: Double,
        audioSec: Double? = null
    ): VocalEditResult {
        VocalGridRows.ensure(project)
        if (project.vocalClips.size >= MAX_BLOCKS) return VocalEditResult(
            error = "That is a lot of voice pieces already " +
                "($MAX_BLOCKS). Bake or remove some first. " +
                "Nothing changed."
        )
        val start = clip.startStep(project)
        val end = endStepOf(project, clip, audioSec)
        if (!atStep.isFinite() ||
            atStep <= start + EPS || atStep >= end - EPS) {
            return VocalEditResult(
                error = "Split inside the clip, not on its very " +
                    "first or last square (it runs step " +
                    "${start.toInt() + 1} to ${end.toInt()}). " +
                    "Nothing changed."
            )
        }
        ensureDuration(project, clip, audioSec)
        val oldFadeOut = clip.fadeOutSec
        val second = VocalGridRows.splitBlock(project, clip, atStep)
            ?: return VocalEditResult(
                error = "Could not split there. Nothing changed."
            )
        clip.fadeOutSec = 0.0
        second.fadeInSec = 0.0
        second.fadeOutSec = oldFadeOut
        return VocalEditResult(clip = second, count = 2)
    }

    /** Split every block on a row that spans [atStep]. */
    private fun splitRowAt(
        project: Project, row: VocalRow, atStep: Double
    ) {
        val spanning = VocalGridRows.clipsOnRow(project, row).filter {
            val s = it.startStep(project)
            atStep > s + EPS &&
                atStep < s + durationStepsOf(project, it) - EPS
        }
        for (clip in spanning) splitAt(project, clip, atStep)
    }

    /** How many new blocks splitting a row at [points] would make. */
    private fun splitsNeeded(
        project: Project, row: VocalRow, points: List<Double>
    ): Int {
        var needed = 0
        for (atStep in points) {
            needed += VocalGridRows.clipsOnRow(project, row).count {
                val start = it.startStep(project)
                atStep > start + EPS &&
                    atStep < start + durationStepsOf(project, it) - EPS
            }
        }
        return needed
    }

    private fun boundError(): VocalEditResult = VocalEditResult(
        error = "That is a lot of voice pieces already " +
            "($MAX_BLOCKS). Bake or remove some first. " +
            "Nothing changed."
    )

    /** A copy of just [fromStep, toStep) of a clip, not inserted. */
    fun copySection(
        project: Project, clip: VocalClip,
        fromStep: Double, toStep: Double, audioSec: Double? = null
    ): VocalEditResult {
        sectionError(project, clip, fromStep, toStep, audioSec)
            ?.let { return VocalEditResult(error = it) }
        ensureDuration(project, clip, audioSec)
        val start = clip.startStep(project)
        val speed = speedOf(project, clip)
        val copy = clip.copy()
        copy.trimStartSec = clip.trimStartSec +
            (fromStep - start) * secPerStep(project) * speed
        copy.trimEndSec = clip.trimStartSec +
            (toStep - start) * secPerStep(project) * speed
        copy.durationSteps = toStep - fromStep
        VocalGridRows.placeAtStep(project, copy, fromStep)
        // Fades only travel with the edge they belong to.
        if (fromStep > start + EPS) copy.fadeInSec = 0.0
        if (toStep < endStepOf(project, clip) - EPS) copy.fadeOutSec = 0.0
        val base = clip.name.ifBlank { "Voice" }
        if (!base.endsWith(" part")) copy.name = "$base part"
        return VocalEditResult(clip = copy, count = 1)
    }

    /** Trim/crop: keep only [fromStep, toStep) of this clip. */
    fun cropToSection(
        project: Project, clip: VocalClip,
        fromStep: Double, toStep: Double, audioSec: Double? = null
    ): VocalEditResult {
        val section = copySection(project, clip, fromStep, toStep, audioSec)
        val copy = section.clip ?: return section
        clip.trimStartSec = copy.trimStartSec
        clip.trimEndSec = copy.trimEndSec
        clip.durationSteps = copy.durationSteps
        clip.fadeInSec = copy.fadeInSec
        clip.fadeOutSec = copy.fadeOutSec
        VocalGridRows.placeAtStep(project, clip, fromStep)
        return VocalEditResult(clip = clip, count = 1)
    }

    /**
     * Take a section out of a row: blocks spanning the edges are
     * split first, everything inside goes. [closeGap] pulls the
     * later parts on this row earlier to close the hole; without
     * it the hole stays as silence. Other rows and the music
     * pattern are untouched. Returns pieces removed.
     */
    fun deleteSection(
        project: Project, rowIndex: Int,
        fromStep: Double, toStep: Double, closeGap: Boolean
    ): VocalEditResult {
        VocalGridRows.ensure(project)
        val row = project.vocalRows.getOrNull(rowIndex)
            ?: return VocalEditResult(
                error = "That vocal row is not there any more. " +
                    "Nothing changed."
            )
        if (!fromStep.isFinite() || !toStep.isFinite() ||
            toStep <= fromStep || fromStep < 0.0 || toStep > MAX_STEP
        ) return VocalEditResult(
            error = "The end step must be after the start step. " +
                "Nothing changed."
        )
        // At the block bound a split that cannot happen must
        // refuse plainly, never delete the whole spanning clip
        // instead of just the picked section.
        if (project.vocalClips.size +
            splitsNeeded(project, row, listOf(fromStep, toStep)) >
            MAX_BLOCKS) return boundError()
        splitRowAt(project, row, fromStep)
        splitRowAt(project, row, toStep)
        val doomed = VocalGridRows.clipsOnRow(project, row).filter {
            val s = it.startStep(project)
            s >= fromStep - EPS &&
                s + durationStepsOf(project, it) <= toStep + EPS
        }
        project.vocalClips.removeAll(doomed.toSet())
        if (closeGap) {
            val shift = toStep - fromStep
            for (clip in VocalGridRows.clipsOnRow(project, row)) {
                val s = clip.startStep(project)
                if (s >= toStep - EPS) {
                    VocalGridRows.placeAtStep(project, clip, s - shift)
                }
            }
        }
        return VocalEditResult(count = doomed.size)
    }

    /** Cut = copy the section, then take it out of the row. */
    fun cutSection(
        project: Project, clip: VocalClip,
        fromStep: Double, toStep: Double, closeGap: Boolean,
        audioSec: Double? = null
    ): VocalEditResult {
        val copied = copySection(project, clip, fromStep, toStep, audioSec)
        val piece = copied.clip ?: return copied
        val rowIndex = VocalGridRows.rowIndexOf(project, clip)
        if (rowIndex < 0) return VocalEditResult(
            error = "That clip is not on a vocal row. Nothing changed."
        )
        val deleted = deleteSection(
            project, rowIndex, fromStep, toStep, closeGap
        )
        if (!deleted.ok) return deleted
        return VocalEditResult(clip = piece, count = deleted.count)
    }

    private fun insertCopy(
        project: Project, board: VocalClip, row: VocalRow,
        atStep: Double
    ): VocalClip {
        val copy = board.copy()
        copy.trackId = row.id
        VocalGridRows.placeAtStep(project, copy, atStep)
        // Sounds like its new row — unless it carries its own
        // effect layers, which always win (edit-just-this-part).
        VocalGridRows.syncClipFromRow(copy, row)
        project.vocalClips.add(copy)
        return copy
    }

    private fun pasteGuard(
        project: Project, board: VocalClip?, rowIndex: Int,
        atStep: Double
    ): Pair<VocalRow?, String?> {
        VocalGridRows.ensure(project)
        if (board == null) return null to
            "Copy or cut a part first, then paste it. Nothing changed."
        if (project.vocalClips.size >= MAX_BLOCKS) return null to
            "That is a lot of voice pieces already ($MAX_BLOCKS). " +
            "Bake or remove some first. Nothing changed."
        val row = project.vocalRows.getOrNull(rowIndex)
            ?: return null to
                "That vocal row is not there any more. Nothing changed."
        if (!atStep.isFinite() || atStep < 0.0 || atStep > MAX_STEP)
            return null to
            "Paste inside the song (step 1 to ${MAX_STEP.toInt()}). " +
            "Nothing changed."
        val boardLength = durationStepsOf(project, board)
        if (!boardLength.isFinite() || boardLength <= 0.0 ||
            boardLength > MAX_STEP) return null to
            "That copied part has no length. Copy a part again. " +
            "Nothing changed."
        return row to null
    }

    /**
     * Paste insert: the part lands at [atStep] and later parts on
     * this row are pushed right to make room (a block spanning
     * the point is split, its tail pushed too).
     */
    fun pasteInsert(
        project: Project, board: VocalClip?, rowIndex: Int,
        atStep: Double
    ): VocalEditResult {
        val (row, error) = pasteGuard(project, board, rowIndex, atStep)
        if (row == null || board == null) {
            return VocalEditResult(error = error)
        }
        val length = durationStepsOf(project, board)
        if (project.vocalClips.size +
            splitsNeeded(project, row, listOf(atStep)) + 1 >
            MAX_BLOCKS) return boundError()
        splitRowAt(project, row, atStep)
        for (clip in VocalGridRows.clipsOnRow(project, row)) {
            val s = clip.startStep(project)
            if (s >= atStep - EPS) {
                VocalGridRows.placeAtStep(project, clip, s + length)
            }
        }
        return VocalEditResult(
            clip = insertCopy(project, board, row, atStep), count = 1
        )
    }

    /**
     * Drop over / paste overwrite: the part lands at [atStep] and
     * replaces what was under it on this row — underlying blocks
     * are split at both edges and the covered middle is removed.
     */
    fun pasteOverwrite(
        project: Project, board: VocalClip?, rowIndex: Int,
        atStep: Double
    ): VocalEditResult {
        val (row, error) = pasteGuard(project, board, rowIndex, atStep)
        if (row == null || board == null) {
            return VocalEditResult(error = error)
        }
        val length = durationStepsOf(project, board)
        if (project.vocalClips.size + splitsNeeded(
                project, row, listOf(atStep, atStep + length)) + 1 >
            MAX_BLOCKS) return boundError()
        val deleted = deleteSection(
            project, rowIndex, atStep, atStep + length, false)
        if (!deleted.ok) return deleted
        return VocalEditResult(
            clip = insertCopy(project, board, row, atStep), count = 1
        )
    }

    /**
     * Overlay: the part lands at [atStep] and BOTH are heard —
     * nothing underneath is removed. Optional short fades on the
     * dropped part so it melts in and out over the other voice.
     */
    fun pasteOverlay(
        project: Project, board: VocalClip?, rowIndex: Int,
        atStep: Double, fadeSec: Double = 0.15
    ): VocalEditResult {
        val (row, error) = pasteGuard(project, board, rowIndex, atStep)
        if (row == null || board == null) {
            return VocalEditResult(error = error)
        }
        val placed = insertCopy(project, board, row, atStep)
        val durSec = durationStepsOf(project, placed) *
            secPerStep(project)
        val fade = fadeSec.coerceIn(0.0, durSec / 2.0)
        if (fade > 0.0) {
            placed.fadeInSec = fade
            placed.fadeOutSec = fade
        }
        return VocalEditResult(clip = placed, count = 1)
    }

    /**
     * Edit just a small part: split the clip at both edges of the
     * section and give the middle piece its OWN effect layer,
     * seeded from the sound it has now — changing the piece never
     * changes the rest of the clip or the row.
     */
    fun isolateSection(
        project: Project, clip: VocalClip,
        fromStep: Double, toStep: Double, audioSec: Double? = null
    ): VocalEditResult {
        sectionError(project, clip, fromStep, toStep, audioSec)
            ?.let { return VocalEditResult(error = it) }
        val start = clip.startStep(project)
        val end = endStepOf(project, clip, audioSec)
        val splits = (if (toStep < end - EPS) 1 else 0) +
            (if (fromStep > start + EPS) 1 else 0)
        if (project.vocalClips.size + splits > MAX_BLOCKS) {
            return boundError()
        }
        ensureDuration(project, clip, audioSec)
        if (toStep < end - EPS) {
            val split = splitAt(project, clip, toStep)
            if (!split.ok) return split
        }
        val piece = if (fromStep > start + EPS) {
            splitAt(project, clip, fromStep).clip
                ?: return VocalEditResult(
                    error = "Could not cut that part out. " +
                        "Nothing changed."
                )
        } else clip
        ensureOwnLayer(project, piece)
        return VocalEditResult(clip = piece, count = 1)
    }

    /**
     * Make sure a piece has its own editable layer. A normal take
     * seeds from its current row sound (no audible change); a
     * baked take gets a clean layer on top of the baked sound.
     */
    fun ensureOwnLayer(project: Project, clip: VocalClip): VocalEffectLayer {
        clip.effectStack.lastOrNull()?.let { return it }
        if (!VocalStacks.seedFromCurrentSound(project, clip)) {
            VocalStacks.addLayer(
                clip, VocalPreset.CLEAN,
                VocalChain.paramsFor(VocalPreset.CLEAN),
                "This part only"
            )
        }
        return clip.effectStack.last()
    }

    /** Pitch just this piece (Voice Pitcher pitch), semitones. */
    fun setPiecePitch(
        project: Project, clip: VocalClip, semitones: Double
    ): Double {
        val layer = ensureOwnLayer(project, clip)
        if (semitones.isFinite()) {
            layer.params.pitchShift = semitones.coerceIn(-24.0, 24.0)
        }
        return layer.params.pitchShift
    }

    fun nudgePiecePitch(
        project: Project, clip: VocalClip, delta: Double
    ): Double {
        val layer = ensureOwnLayer(project, clip)
        return setPiecePitch(project, clip, layer.params.pitchShift + delta)
    }

    /** Voice size / formant just this piece (feminine↔masculine). */
    fun nudgePieceFormant(
        project: Project, clip: VocalClip, delta: Double
    ): Double {
        val layer = ensureOwnLayer(project, clip)
        if (delta.isFinite()) {
            layer.params.formantShift =
                (layer.params.formantShift + delta).coerceIn(-12.0, 12.0)
        }
        return layer.params.formantShift
    }

    /** Distortion just this piece, 0..1. */
    fun setPieceDistortion(
        project: Project, clip: VocalClip, amount: Float
    ): Float {
        val layer = ensureOwnLayer(project, clip)
        if (amount.isFinite()) {
            layer.params.distortionAmount = amount.coerceIn(0f, 1f)
        }
        return layer.params.distortionAmount
    }

    /** Volume just this piece (multiplies the row volume). */
    fun setPieceVolume(clip: VocalClip, volume: Float): Float {
        if (volume.isFinite()) {
            clip.takeVolume = volume.coerceIn(0f, 1.5f)
        }
        return clip.takeVolume
    }

    /** Fades just this piece, seconds, clamped to its length. */
    fun setFades(
        project: Project, clip: VocalClip,
        fadeInSec: Double, fadeOutSec: Double
    ) {
        val durSec = durationStepsOf(project, clip) * secPerStep(project)
        clip.fadeInSec = if (fadeInSec.isFinite())
            fadeInSec.coerceIn(0.0, durSec) else 0.0
        clip.fadeOutSec = if (fadeOutSec.isFinite())
            fadeOutSec.coerceIn(0.0, durSec) else 0.0
    }

    /**
     * Crossfade into the next part on the row: the next part is
     * pulled earlier so they overlap by [fadeSec], this part
     * fades out while the next fades in — both heard together.
     */
    fun crossfadeWithNext(
        project: Project, clip: VocalClip, fadeSec: Double
    ): VocalEditResult {
        VocalGridRows.ensure(project)
        val row = VocalGridRows.rowFor(project, clip)
            ?: return VocalEditResult(
                error = "That clip is not on a vocal row. Nothing changed."
            )
        if (!fadeSec.isFinite()) return VocalEditResult(
            error = "That fade length is not a number I can use. " +
                "Nothing changed."
        )
        val end = endStepOf(project, clip)
        // The fade never outlasts either piece it joins.
        val clipSec = durationStepsOf(project, clip) *
            secPerStep(project)
        val wantedFade = fadeSec.coerceIn(0.01, 2.0)
            .coerceAtMost(maxOf(0.01, clipSec))
        val wantedFadeSteps = wantedFade / secPerStep(project)
        // Next part: adjacent, or already overlapping by about
        // this fade (crossfading again must find the same part,
        // not skip it and drag a third part in).
        val next = VocalGridRows.clipsOnRow(project, row)
            .filter {
                it !== clip &&
                    it.startStep(project) > clip.startStep(project) + EPS &&
                    it.startStep(project) >= end - wantedFadeSteps - 1.0
            }
            .minByOrNull { it.startStep(project) }
            ?: return VocalEditResult(
                error = "There is no next part on this row to " +
                    "crossfade into. Nothing changed."
            )
        // Crossfade is into the NEXT part, not a way to drag a
        // later take across a gap to here: if the gap is bigger
        // than the fade itself, there is nothing right after
        // this part to crossfade into.
        val gapSteps = next.startStep(project) - end
        if (gapSteps > wantedFadeSteps + 1.0) {
            return VocalEditResult(
                error = "The next part on this row is a long way " +
                    "away, so there is nothing right after this " +
                    "part to crossfade into. Nothing changed."
            )
        }
        val nextSec = durationStepsOf(project, next) *
            secPerStep(project)
        val fade = wantedFade.coerceAtMost(maxOf(0.01, nextSec))
        val fadeSteps = fade / secPerStep(project)
        val nextStart = next.startStep(project)
        val newStart = maxOf(
            clip.startStep(project) + 0.25, end - fadeSteps
        )
        if (abs(newStart - nextStart) > EPS) {
            VocalGridRows.placeAtStep(project, next, newStart)
        }
        clip.fadeOutSec = fade
        next.fadeInSec = fade
        return VocalEditResult(clip = next, count = 2)
    }

    /**
     * Fade gain at a played position: 0 at the very start of a
     * fade-in, 1 in the middle, 0 at the end of a fade-out.
     * No fades = 1 everywhere (old songs sound exactly as before).
     */
    fun fadeGain(
        posSec: Double, durationSec: Double,
        fadeInSec: Double, fadeOutSec: Double
    ): Float {
        if (durationSec <= 0.0 || posSec < 0.0 || posSec >= durationSec) {
            return if (posSec in 0.0..durationSec &&
                fadeInSec <= 0.0 && fadeOutSec <= 0.0
            ) 1f else 0f
        }
        var gain = 1.0
        if (fadeInSec > 0.0 && posSec < fadeInSec) {
            gain = min(gain, posSec / fadeInSec)
        }
        if (fadeOutSec > 0.0 && posSec > durationSec - fadeOutSec) {
            gain = min(gain, (durationSec - posSec) / fadeOutSec)
        }
        return gain.coerceIn(0.0, 1.0).toFloat()
    }

    /** Plain words for a piece, for labels/status. */
    fun describe(project: Project, clip: VocalClip): String {
        val start = clip.startStep(project)
        val length = durationStepsOf(project, clip)
        return "\"${clip.name.ifBlank { "Voice" }}\" step " +
            "${start.toInt() + 1}, ${length.toInt().coerceAtLeast(1)} " +
            "square(s) long"
    }
}
