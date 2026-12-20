package com.bunny.darktonedawlite.engine

import kotlin.math.max
import kotlin.math.min

/**
 * Voice clip editing (3.26): cut a clip at a chosen point, trim
 * its start/end, copy just a certain part and paste it somewhere
 * else (pushing later clips along, dropping it over a part so
 * that part is replaced, or layering it over so both play),
 * take a certain part out (leaving a gap, or closing the gap),
 * and give one small part its own voice effects while the rest
 * keeps the row sound. Fades in/out per clip make crossfades.
 *
 * Everything here is non-destructive: a clip is only numbers
 * (start square, trim start/end seconds into the recording,
 * fades, own effects). The recording file is never changed, so
 * every edit can be undone or re-trimmed. Every operation
 * checks everything BEFORE changing anything — on a problem it
 * returns plain words and the song is left exactly as it was,
 * never half-edited. The app takes an Undo snapshot before
 * calling these. Music pattern notes are never touched: the
 * pattern only changes by hand.
 */
object VocalClipEdit {

    enum class PasteMode {
        /** Push later clips on the row along, make room. */
        INSERT,
        /** Drop over a part: what was under it is replaced. */
        OVERWRITE,
        /** Drop over a part and hear BOTH together. */
        OVERLAY
    }

    data class Result(
        val problem: String?,
        val clip: VocalClip? = null,
        val clips: List<VocalClip> = emptyList()
    ) {
        val ok: Boolean get() = problem == null
    }

    private fun fail(words: String) = Result(words)

    fun durationSteps(
        project: Project, clip: VocalClip, audioSeconds: Double = 0.0
    ): Double = VocalGridRows.blockDurationSteps(project, clip, audioSeconds)

    fun startStep(project: Project, clip: VocalClip): Double =
        VocalGridRows.blockStartStep(project, clip)

    fun endStep(
        project: Project, clip: VocalClip, audioSeconds: Double = 0.0
    ): Double = startStep(project, clip) + durationSteps(project, clip, audioSeconds)

    private fun secondsPerStep(project: Project): Double =
        VocalGridRows.secondsPerStep(project)

    /** Plain-words check of a part picked inside a clip, in steps
     *  from the clip's start. Null = the part is fine. */
    fun partProblem(
        project: Project, clip: VocalClip,
        partStartSteps: Double, partEndSteps: Double,
        audioSeconds: Double = 0.0
    ): String? {
        if (clip !in project.vocalClips) {
            return "That voice clip is not in the song any more. " +
                "Tap a voice clip first. Nothing was changed."
        }
        val dur = durationSteps(project, clip, audioSeconds)
        if (partStartSteps.isNaN() || partEndSteps.isNaN() ||
            partStartSteps < 0.0 || partEndSteps <= partStartSteps
        ) {
            return "Pick a part first: the end square must be after " +
                "the start square. Nothing was changed."
        }
        if (partStartSteps >= dur) {
            return "That part starts after this clip ends " +
                "(${dur.toInt()} squares long). Pick squares inside " +
                "the clip. Nothing was changed."
        }
        return null
    }

    private fun clampedPart(
        project: Project, clip: VocalClip,
        partStartSteps: Double, partEndSteps: Double,
        audioSeconds: Double
    ): Pair<Double, Double> {
        val dur = durationSteps(project, clip, audioSeconds)
        return partStartSteps to min(partEndSteps, dur)
    }

    /**
     * A detached copy of just [partStartSteps]..[partEndSteps]
     * inside [clip] (steps from its start), ready to paste.
     * The copy keeps the clip's own sound/fades/volume; pasting
     * decides its row and square. Null + words on a problem.
     */
    fun copyPart(
        project: Project, clip: VocalClip,
        partStartSteps: Double, partEndSteps: Double,
        audioSeconds: Double = 0.0
    ): Result {
        partProblem(project, clip, partStartSteps, partEndSteps, audioSeconds)
            ?.let { return fail(it) }
        val (from, to) = clampedPart(
            project, clip, partStartSteps, partEndSteps, audioSeconds)
        val sps = secondsPerStep(project)
        val part = clip.copy()
        val baseTrim = finiteOr(clip.trimStartSec, 0.0).coerceIn(0.0, 86400.0)
        part.trimStartSec = (baseTrim + from * sps).coerceIn(0.0, 86400.0)
        part.trimEndSec = (baseTrim + to * sps).coerceIn(0.0, 86400.0)
        part.volume = finiteOr(part.volume, 0.9f).coerceIn(0f, 10f)
        part.fadeInSec = finiteOr(part.fadeInSec, 0.0).coerceIn(0.0, 30.0)
        part.fadeOutSec = finiteOr(part.fadeOutSec, 0.0).coerceIn(0.0, 30.0)
        part.params = part.params.sanitizedCopy()
        part.durationSteps = to - from
        part.startBar = 0
        part.startStepOffset = 0.0
        // Fades only belong to the piece that had the edge.
        if (from > 0.0) part.fadeInSec = 0.0
        val dur = durationSteps(project, clip, audioSeconds)
        if (to < dur) part.fadeOutSec = 0.0
        part.mute = false
        part.solo = false
        return Result(null, part, listOf(part))
    }

    /** Copy a part by seconds inside the kept piece of the clip. */
    fun copyPartSeconds(
        project: Project, clip: VocalClip,
        partStartSec: Double, partEndSec: Double,
        audioSeconds: Double = 0.0
    ): Result {
        val sps = secondsPerStep(project)
        return copyPart(
            project, clip, partStartSec / sps, partEndSec / sps, audioSeconds)
    }

    /**
     * Cut/split a clip at a chosen song square (the playhead, or
     * any square inside it). Two clips, same sound, recording
     * untouched. Returns the new second piece.
     */
    fun splitAtStep(
        project: Project, clip: VocalClip, atStep: Double,
        audioSeconds: Double = 0.0
    ): Result {
        if (clip !in project.vocalClips) {
            return fail(
                "That voice clip is not in the song any more. " +
                    "Nothing was changed.")
        }
        val start = startStep(project, clip)
        val dur = durationSteps(project, clip, audioSeconds)
        if (atStep.isNaN() || atStep <= start || atStep >= start + dur) {
            return fail(
                "The cut point must be inside the clip. Move the " +
                    "playhead into the clip, or pick a square inside " +
                    "it. Nothing was changed.")
        }
        val second = VocalGridRows.splitBlock(project, clip, atStep, audioSeconds)
            ?: return fail("That clip is too short to cut there. " +
                "Nothing was changed.")
        return Result(null, second, listOf(clip, second))
    }

    /** Cut at the playhead square. */
    fun splitAtPlayhead(
        project: Project, clip: VocalClip, playheadStep: Double,
        audioSeconds: Double = 0.0
    ): Result = splitAtStep(project, clip, playheadStep, audioSeconds)

    /**
     * Trim/crop a clip by squares: [cropStartSteps] squares off
     * the front (negative puts squares back, as far as the
     * recording allows), [cropEndSteps] off the back. The audio
     * that stays keeps its place in the song — cropping the
     * front moves the block start later by the same amount.
     * Adjustable again afterwards; the recording is untouched.
     */
    fun trimClipSteps(
        project: Project, clip: VocalClip,
        cropStartSteps: Double, cropEndSteps: Double,
        audioSeconds: Double = 0.0
    ): Result {
        if (clip !in project.vocalClips) {
            return fail("That voice clip is not in the song any " +
                "more. Nothing was changed.")
        }
        if (!cropStartSteps.isFinite() || !cropEndSteps.isFinite()) {
            return fail("That trim does not make sense. " +
                "Nothing was changed.")
        }
        val sps = secondsPerStep(project)
        val dur = durationSteps(project, clip, audioSeconds)
        val newDur = dur - cropStartSteps - cropEndSteps
        if (newDur < 0.25) {
            return fail("That trim would leave almost nothing to " +
                "play. Trim less. Nothing was changed.")
        }
        val newTrimStart = clip.trimStartSec + cropStartSteps * sps
        if (newTrimStart < -0.0001) {
            return fail("There is no more recording before this " +
                "clip's start to put back. Nothing was changed.")
        }
        val keptEnd = if (clip.trimEndSec > clip.trimStartSec) {
            clip.trimEndSec
        } else if (audioSeconds > 0) audioSeconds
        else clip.trimStartSec + dur * sps
        val newTrimEnd = keptEnd - cropEndSteps * sps
        if (audioSeconds > 0 && newTrimEnd > audioSeconds + 0.0001) {
            return fail("There is no more recording after this " +
                "clip's end to put back. Nothing was changed.")
        }
        if (newTrimEnd <= newTrimStart) {
            return fail("That trim would leave nothing to play. " +
                "Nothing was changed.")
        }
        val newStart = startStep(project, clip) + cropStartSteps
        if (newStart < 0.0) {
            return fail("That would push the clip before the start " +
                "of the song. Nothing was changed.")
        }
        // Even with the recording length unknown (file not loaded
        // yet), a trim must never grow/move the clip past the end
        // of the grid — export renders the whole song, so an
        // enormous clip would make an enormous export. Huge
        // crop numbers that cancel out land here too.
        if (!newDur.isFinite() || !newTrimStart.isFinite() ||
            !newTrimEnd.isFinite() ||
            newStart + newDur > GridLength.MAX_STEPS) {
            return fail("That trim would push the clip past the " +
                "end of the song (square ${GridLength.MAX_STEPS}). " +
                "Trim less. Nothing was changed.")
        }
        clip.trimStartSec = max(0.0, newTrimStart)
        clip.trimEndSec = newTrimEnd
        clip.durationSteps = newDur
        VocalGridRows.setBlockStartStep(project, clip, newStart)
        return Result(null, clip, listOf(clip))
    }

    /** Fades for one clip (seconds, 0..30). Crossfade = fade one
     *  clip out while the next or overlaid clip fades in. */
    fun setFades(
        project: Project, clip: VocalClip,
        fadeInSec: Double, fadeOutSec: Double
    ): Result {
        if (clip !in project.vocalClips) {
            return fail("That voice clip is not in the song any " +
                "more. Nothing was changed.")
        }
        if (fadeInSec.isNaN() || fadeOutSec.isNaN() ||
            fadeInSec < 0.0 || fadeOutSec < 0.0
        ) {
            return fail("Fades cannot be less than nothing. " +
                "Nothing was changed.")
        }
        clip.fadeInSec = fadeInSec.coerceIn(0.0, 30.0)
        clip.fadeOutSec = fadeOutSec.coerceIn(0.0, 30.0)
        return Result(null, clip, listOf(clip))
    }

    /** Volume for one clip only, 0..150%. */
    fun setClipVolume(
        project: Project, clip: VocalClip, volume: Float
    ): Result {
        if (clip !in project.vocalClips) {
            return fail("That voice clip is not in the song any " +
                "more. Nothing was changed.")
        }
        if (volume.isNaN() || volume < 0f) {
            return fail("That volume does not make sense. " +
                "Nothing was changed.")
        }
        clip.volume = volume.coerceIn(0f, 1.5f)
        return Result(null, clip, listOf(clip))
    }

    /**
     * How loud a clip is [posSec] into its kept piece: fade in
     * from silence, fade out to silence, full in between. The
     * engine multiplies every sample by this, live and in
     * export, so what is heard is what is exported.
     */
    fun fadeGain(
        posSec: Double, durationSec: Double,
        fadeInSec: Double, fadeOutSec: Double
    ): Float {
        if (!durationSec.isFinite() || durationSec <= 0.0) return 1f
        val posSec = finiteOr(posSec, 0.0)
        var gain = 1.0
        val fadeIn = finiteOr(fadeInSec, 0.0).coerceIn(0.0, durationSec)
        val fadeOut = finiteOr(fadeOutSec, 0.0).coerceIn(0.0, durationSec)
        if (fadeIn > 0.0 && posSec < fadeIn) {
            gain = min(gain, (posSec / fadeIn).coerceIn(0.0, 1.0))
        }
        val fromEnd = durationSec - posSec
        if (fadeOut > 0.0 && fromEnd < fadeOut) {
            gain = min(gain, (fromEnd / fadeOut).coerceIn(0.0, 1.0))
        }
        return finiteOr(gain, 1.0).coerceIn(0.0, 1.0).toFloat()
    }

    // ---- Taking a part out -------------------------------------

    /**
     * Take [partStartSteps]..[partEndSteps] out of a clip.
     * [closeGap] false leaves a silent gap where the part was;
     * true pulls the rest of the clip and every later clip on
     * the same row earlier by that much, so the song joins up.
     * Other rows and the music never move.
     */
    fun deletePart(
        project: Project, clip: VocalClip,
        partStartSteps: Double, partEndSteps: Double,
        closeGap: Boolean,
        audioSeconds: Double = 0.0
    ): Result {
        partProblem(project, clip, partStartSteps, partEndSteps, audioSeconds)
            ?.let { return fail(it) }
        val (from, to) = clampedPart(
            project, clip, partStartSteps, partEndSteps, audioSeconds)
        val removed = to - from
        val dur = durationSteps(project, clip, audioSeconds)
        val start = startStep(project, clip)
        val pieces = mutableListOf<VocalClip>()
        // Work out the whole plan before touching anything.
        // Closing the gap pulls the rest of the row earlier:
        // every clip starting at/after the removed part's end,
        // including an overlay clip that starts before this
        // clip ends — it keeps its place relative to the tail.
        val laterOnRow = if (closeGap) {
            project.vocalClips.filter {
                it !== clip && it.trackId == clip.trackId &&
                    startStep(project, it) >= start + to - 0.0001
            }
        } else emptyList()
        if (from <= 0.0 && to >= dur) {
            project.vocalClips.remove(clip)
        } else if (from <= 0.0) {
            // Front taken out: what is left starts where the part
            // ended (gap), or slides back to the clip start.
            val rest = copyPart(project, clip, to, dur, audioSeconds).clip!!
            rest.trackId = clip.trackId
            rest.mute = clip.mute; rest.solo = clip.solo
            VocalGridRows.setBlockStartStep(
                project, rest, if (closeGap) start else start + to)
            project.vocalClips.remove(clip)
            project.vocalClips.add(rest)
            pieces.add(rest)
        } else if (to >= dur) {
            val head = copyPart(project, clip, 0.0, from, audioSeconds).clip!!
            head.trackId = clip.trackId
            head.mute = clip.mute; head.solo = clip.solo
            VocalGridRows.setBlockStartStep(project, head, start)
            project.vocalClips.remove(clip)
            project.vocalClips.add(head)
            pieces.add(head)
        } else {
            val head = copyPart(project, clip, 0.0, from, audioSeconds).clip!!
            head.trackId = clip.trackId
            head.mute = clip.mute; head.solo = clip.solo
            VocalGridRows.setBlockStartStep(project, head, start)
            val tail = copyPart(project, clip, to, dur, audioSeconds).clip!!
            tail.trackId = clip.trackId
            tail.mute = clip.mute; tail.solo = clip.solo
            VocalGridRows.setBlockStartStep(
                project, tail,
                if (closeGap) start + from else start + to)
            project.vocalClips.remove(clip)
            project.vocalClips.add(head)
            project.vocalClips.add(tail)
            pieces.add(head); pieces.add(tail)
        }
        if (closeGap) {
            for (later in laterOnRow) {
                VocalGridRows.setBlockStartStep(
                    project, later, startStep(project, later) - removed)
            }
        }
        return Result(null, pieces.firstOrNull(), pieces)
    }

    // ---- Pasting a copied part ---------------------------------

    /**
     * Paste a copied part (from [copyPart]) onto a vocal row at
     * a song square.
     *  - INSERT: clips at/after the square on that row slide
     *    later to make room (a clip spanning the square is cut
     *    there first, so its second half slides too).
     *  - OVERWRITE (drop over a part): whatever was under the
     *    pasted part on that row is replaced — clips are cut
     *    at the edges, the covered middle goes, the rest stays.
     *  - OVERLAY: nothing is moved or removed; both play
     *    together. Give it fades for a crossfade.
     * A part with its own effects keeps them; a plain part takes
     * the row it lands on's voice, like every other paste.
     * The copied part itself is kept, so it can paste again.
     */
    fun pastePart(
        project: Project, part: VocalClip,
        destTrackId: Int, destStep: Double, mode: PasteMode,
        fadeInSec: Double? = null, fadeOutSec: Double? = null
    ): Result {
        if (project.vocalTracks.none { it.id == destTrackId }) {
            return fail("That vocal row is not in the song any " +
                "more. Pick a vocal row first. Nothing was pasted.")
        }
        if (project.vocalClips.size >= 4096) {
            return fail("That is 4096 voice clips — the most a song " +
                "can hold. Nothing was pasted.")
        }
        if (!destStep.isFinite() || destStep < 0.0) {
            return fail("Paste needs a square in the song. " +
                "Nothing was pasted.")
        }
        // A copied part always carries its length and kept
        // piece. Without them it is empty — never fall back to
        // a whole-take block (the grid fallback for old clips
        // whose length is unknown).
        if (!part.durationSteps.isFinite() ||
            part.durationSteps <= 0.0 ||
            !part.trimStartSec.isFinite() ||
            !part.trimEndSec.isFinite() ||
            part.trimStartSec < 0.0 ||
            part.trimEndSec <= part.trimStartSec) {
            return fail("That copied part is empty. Copy a part " +
                "first. Nothing was pasted.")
        }
        val length = durationSteps(project, part)
        if (!length.isFinite() || length <= 0.0) {
            return fail("That copied part is empty. Copy a part " +
                "first. Nothing was pasted.")
        }
        // A typed paste square must never make the song (and
        // export, which renders it whole) enormous. The grid
        // itself tops out at GridLength.MAX_STEPS squares;
        // pasting past the end inside that is fine.
        if (destStep + length > GridLength.MAX_STEPS) {
            return fail("That paste square is too far into the " +
                "song (past square ${GridLength.MAX_STEPS}). " +
                "Pick a square nearer the start. " +
                "Nothing was pasted.")
        }
        if (mode == PasteMode.INSERT) {
            val furthestEnd = VocalGridRows
                .blocksOnRow(project, destTrackId)
                // Clips at/after the square slide, and so does
                // the second half of a clip spanning it.
                .filter { endStep(project, it) > destStep + 0.0001 }
                .maxOfOrNull { endStep(project, it) }
            if (furthestEnd != null &&
                furthestEnd + length > GridLength.MAX_STEPS) {
                return fail("Pasting there would push later clips " +
                    "past square ${GridLength.MAX_STEPS}. Paste " +
                    "nearer the start, or drop it over instead. " +
                    "Nothing was pasted.")
            }
        }
        if ((fadeInSec != null && (fadeInSec.isNaN() || fadeInSec < 0.0)) ||
            (fadeOutSec != null && (fadeOutSec.isNaN() || fadeOutSec < 0.0))
        ) {
            return fail("Fades cannot be less than nothing. " +
                "Nothing was pasted.")
        }
        val destEnd = destStep + length
        val onRow = VocalGridRows.blocksOnRow(project, destTrackId)

        // Plan first, change after: no half-pastes.
        when (mode) {
            PasteMode.INSERT -> {
                val spanning = onRow.filter {
                    startStep(project, it) < destStep - 0.0001 &&
                        endStep(project, it) > destStep + 0.0001
                }
                val toShift = onRow.filter {
                    startStep(project, it) >= destStep - 0.0001
                }
                for (clip in spanning) {
                    splitAtStep(project, clip, destStep)
                }
                val shiftNow = project.vocalClips.filter {
                    it.trackId == destTrackId &&
                        (it in toShift ||
                            startStep(project, it) >= destStep - 0.0001 &&
                            it !in onRow)
                }
                for (clip in shiftNow) {
                    VocalGridRows.setBlockStartStep(
                        project, clip, startStep(project, clip) + length)
                }
            }
            PasteMode.OVERWRITE -> {
                val overlapped = onRow.filter {
                    startStep(project, it) < destEnd - 0.0001 &&
                        endStep(project, it) > destStep + 0.0001
                }
                for (clip in overlapped) {
                    val clipStart = startStep(project, clip)
                    val clipEnd = endStep(project, clip)
                    val keepHead = clipStart < destStep - 0.0001
                    val keepTail = clipEnd > destEnd + 0.0001
                    val head = if (keepHead) {
                        copyPart(project, clip, 0.0, destStep - clipStart)
                            .clip!!.also {
                                it.trackId = clip.trackId
                                it.mute = clip.mute; it.solo = clip.solo
                                VocalGridRows.setBlockStartStep(
                                    project, it, clipStart)
                            }
                    } else null
                    val tail = if (keepTail) {
                        copyPart(
                            project, clip,
                            destEnd - clipStart, clipEnd - clipStart
                        ).clip!!.also {
                            it.trackId = clip.trackId
                            it.mute = clip.mute; it.solo = clip.solo
                            VocalGridRows.setBlockStartStep(
                                project, it, destEnd)
                        }
                    } else null
                    project.vocalClips.remove(clip)
                    if (head != null) project.vocalClips.add(head)
                    if (tail != null) project.vocalClips.add(tail)
                }
            }
            PasteMode.OVERLAY -> Unit // both play; nothing moves
        }

        val pasted = part.copy()
        pasted.volume = finiteOr(pasted.volume, 0.9f).coerceIn(0f, 10f)
        pasted.fadeInSec = finiteOr(pasted.fadeInSec, 0.0).coerceIn(0.0, 30.0)
        pasted.fadeOutSec = finiteOr(pasted.fadeOutSec, 0.0).coerceIn(0.0, 30.0)
        pasted.params = pasted.params.sanitizedCopy()
        pasted.trackId = destTrackId
        pasted.mute = false
        pasted.solo = false
        VocalGridRows.setBlockStartStep(project, pasted, destStep)
        if (fadeInSec != null) pasted.fadeInSec = fadeInSec.coerceIn(0.0, 30.0)
        if (fadeOutSec != null) pasted.fadeOutSec = fadeOutSec.coerceIn(0.0, 30.0)
        if (!pasted.ownEffects) {
            VocalGridRows.syncBlockToRow(project, pasted)
        }
        project.vocalClips.add(pasted)
        return Result(null, pasted, listOf(pasted))
    }

    // ---- Editing just a small part -----------------------------

    /**
     * Split a clip so the picked part is its own clip carrying
     * its OWN voice effects ([preset]/[params]/[stack] — the
     * current voice boxes, Voice Pitcher, pitch correction,
     * effect layers), while the parts before/after keep the row
     * sound exactly. Returns the edited part, ready to tweak
     * more. Row panel changes afterwards leave it alone.
     */
    fun editPartOwnEffects(
        project: Project, clip: VocalClip,
        partStartSteps: Double, partEndSteps: Double,
        preset: VocalPreset, params: VocalParams,
        stack: List<VocalEffectLayer> = emptyList(),
        audioSeconds: Double = 0.0
    ): Result {
        partProblem(project, clip, partStartSteps, partEndSteps, audioSeconds)
            ?.let { return fail(it) }
        val (from, to) = clampedPart(
            project, clip, partStartSteps, partEndSteps, audioSeconds)
        val dur = durationSteps(project, clip, audioSeconds)
        val start = startStep(project, clip)
        fun piece(a: Double, b: Double, atStep: Double): VocalClip {
            val p = copyPart(project, clip, a, b, audioSeconds).clip!!
            p.trackId = clip.trackId
            p.mute = clip.mute; p.solo = clip.solo
            VocalGridRows.setBlockStartStep(project, p, atStep)
            return p
        }
        val pieces = mutableListOf<VocalClip>()
        if (from > 0.0) pieces.add(piece(0.0, from, start))
        val middle = piece(from, to, start + from)
        middle.ownEffects = true
        middle.preset = preset
        middle.params = params.sanitizedCopy()
        middle.effectStack.clear()
        middle.effectStack.addAll(VocalStack.copyOf(stack))
        pieces.add(middle)
        if (to < dur) pieces.add(piece(to, dur, start + to))
        project.vocalClips.remove(clip)
        project.vocalClips.addAll(pieces)
        return Result(null, middle, pieces)
    }

    /** Give a whole clip its own effects, or hand it back to the
     *  row sound ([own] false re-syncs it to its row). */
    fun setOwnEffects(
        project: Project, clip: VocalClip, own: Boolean
    ): Result {
        if (clip !in project.vocalClips) {
            return fail("That voice clip is not in the song any " +
                "more. Nothing was changed.")
        }
        clip.ownEffects = own
        if (!own) VocalGridRows.syncBlockToRow(project, clip)
        return Result(null, clip, listOf(clip))
    }

    /** Clips on a row that overlap a square range (for plain
     *  "this will layer over / replace ..." messages). */
    fun overlapping(
        project: Project, trackId: Int,
        fromStep: Double, toStep: Double
    ): List<VocalClip> =
        VocalGridRows.blocksOnRow(project, trackId).filter {
            startStep(project, it) < toStep - 0.0001 &&
                endStep(project, it) > fromStep + 0.0001
        }
}
