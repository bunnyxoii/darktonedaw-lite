package com.bunny.darktonedawlite.engine

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Vocal Music Match (3.25): one plain button that makes the vocal
 * fit the music that is already in the song, then leaves every
 * knob in the user's hands.
 *
 * What it does, all reusing what the app already had:
 *  - Timing: each vocal block on the row is snapped to the nearest
 *    beat of the grid (bar/beat align, the same startBar +
 *    startStepOffset the grid already uses), the row timing nudge
 *    goes back to exactly on the bar (like Sync / Align All), and
 *    if the longest block is close to a whole number of bars the
 *    row speed is nudged (pitch kept, the existing speed control)
 *    so the block lands on whole bars at the song tempo.
 *  - Pitch: the song key/scale is read from the melodic notes in
 *    the patterns (bass counts most, drums do not count), and
 *    Pitch Fix is set to that key (the existing correctionStrength
 *    / correctionKey / correctionMinor controls, heard live and
 *    bakeable like any other vocal setting).
 *  - Tone/level: EQ/tone, reverb, delay and chorus amounts are set
 *    from the music channels that actually play (their cutoff,
 *    tone, EQ and effect sends), and the vocal row level is moved
 *    toward the music level so the voice sits with the music.
 *
 * Non-destructive: the match is added as a new Effect Layer named
 * "Vocal Music Match" on top of the sound the user already had
 * (that sound becomes Layer 1 when there were no layers yet), so
 * it can be bypassed, removed, moved, baked, or adjusted slider
 * by slider afterwards. The original recording file, trim and
 * takes are never changed. Undo (the song snapshot taken before
 * the tap) puts everything back.
 */
object VocalMusicMatch {

    const val LAYER_NAME = "Vocal Music Match"

    val ROOT_NAMES = listOf(
        "C", "C#", "D", "D#", "E", "F",
        "F#", "G", "G#", "A", "A#", "B"
    )

    /** What the music in the song looks like, for matching. */
    class MusicProfile(
        val keyRoot: Int,
        val minor: Boolean,
        val melodicNotes: Int,
        /** Weighted average channel cutoff 0..1 (brightness). */
        val brightness: Float,
        /** Weighted average channel tone -1 dark .. +1 bright. */
        val tone: Float,
        /** Weighted average (eqHigh - eqLow). */
        val eqTilt: Float,
        val reverbSend: Float,
        val delaySend: Float,
        val chorusSend: Float,
        /** Weighted average music channel volume. */
        val volume: Float
    ) {
        fun keyName(): String =
            "${ROOT_NAMES[keyRoot.coerceIn(0, 11)]} " +
                if (minor) "minor" else "major"
    }

    class Result(
        val applied: Boolean,
        val reason: String = "",
        val profile: MusicProfile? = null,
        val params: VocalParams? = null,
        val clipsAligned: Int = 0,
        val clipsMoved: Int = 0,
        val speedBefore: Double = 1.0,
        val speedAfter: Double = 1.0,
        val volumeBefore: Float = 0f,
        val volumeAfter: Float = 0f,
        val layersAfter: Int = 0
    )

    private fun noteWeight(channel: Channel, note: NoteEvent): Double {
        val categoryWeight = when {
            channel.instrument.isDrum -> 0.0
            channel.instrument.isBassLike -> 2.0
            channel.instrument.category == InstrumentCategory.PADS -> 1.5
            channel.instrument.category == InstrumentCategory.FX -> 0.3
            else -> 1.0
        }
        if (categoryWeight <= 0.0) return 0.0
        val length = finiteOr(note.lengthSteps, 1.0).coerceIn(0.25, 16.0)
        return categoryWeight * length *
            finiteOr(note.velocity, 0.8f).coerceIn(0.05f, 1f).toDouble()
    }

    /**
     * Read the song: key/scale from the melodic notes (every
     * pattern, bass weighted most), tone/space/level from the
     * channels that actually have notes. With no melodic notes the
     * key falls back to [fallbackRoot]/[fallbackMinor] (the Pitch
     * Fix key the user already picked) and tone/space use plain
     * middle values, so the button still does something sensible.
     */
    fun analyzeMusic(
        project: Project,
        fallbackRoot: Int = 0,
        fallbackMinor: Boolean = true
    ): MusicProfile {
        val pitchClassWeight = DoubleArray(12)
        var melodicNotes = 0
        var weightSum = 0.0
        var brightness = 0.0
        var tone = 0.0
        var eqTilt = 0.0
        var reverb = 0.0
        var delay = 0.0
        var chorus = 0.0
        var volume = 0.0
        for (pattern in project.patterns) {
            for (channel in pattern.channels) {
                if (channel.mute) continue
                var channelWeight = 0.0
                for (note in channel.notes) {
                    val w = noteWeight(channel, note)
                    if (w <= 0.0) continue
                    melodicNotes++
                    channelWeight += w
                    val pc = ((note.midi % 12) + 12) % 12
                    pitchClassWeight[pc] += w
                }
                if (channelWeight > 0.0) {
                    weightSum += channelWeight
                    brightness += finiteOr(channel.cutoff, 0.65f) * channelWeight
                    tone += finiteOr(channel.shape.tone, 0f) * channelWeight
                    eqTilt += (finiteOr(channel.eqHigh, 0f) -
                        finiteOr(channel.eqLow, 0f)) * channelWeight
                    reverb += finiteOr(channel.reverbSend, 0f) * channelWeight
                    delay += finiteOr(channel.delaySend, 0f) * channelWeight
                    chorus += finiteOr(channel.chorusSend, 0f) * channelWeight
                    volume += finiteOr(channel.volume, 0.7f) * channelWeight
                }
            }
        }
        var keyRoot = fallbackRoot.coerceIn(0, 11)
        var minor = fallbackMinor
        val totalPitch = pitchClassWeight.sum()
        if (totalPitch > 0.0) {
            var bestScore = Double.NEGATIVE_INFINITY
            for (root in 0..11) {
                for (isMinor in listOf(true, false)) {
                    val scale = if (isMinor) {
                        intArrayOf(0, 2, 3, 5, 7, 8, 10)
                    } else {
                        intArrayOf(0, 2, 4, 5, 7, 9, 11)
                    }
                    var score = 0.0
                    for (pc in 0..11) {
                        val rel = ((pc - root) % 12 + 12) % 12
                        val w = pitchClassWeight[pc]
                        score += if (rel in scale) w else -1.5 * w
                    }
                    // The root (and its fifth) being played a lot is
                    // what makes it feel like the home key.
                    score += pitchClassWeight[root] * 0.6
                    score += pitchClassWeight[(root + 7) % 12] * 0.2
                    // Dark music leans minor on a near tie.
                    if (isMinor) score += totalPitch * 0.01
                    if (score > bestScore) {
                        bestScore = score
                        keyRoot = root
                        minor = isMinor
                    }
                }
            }
        }
        fun avg(value: Double, fallback: Float): Float =
            if (weightSum > 0.0 && value.isFinite()) {
                finiteOr((value / weightSum).toFloat(), fallback)
            } else fallback
        return MusicProfile(
            keyRoot = keyRoot,
            minor = minor,
            melodicNotes = melodicNotes,
            brightness = avg(brightness, 0.65f),
            tone = avg(tone, 0f),
            eqTilt = avg(eqTilt, 0f),
            reverbSend = avg(reverb, 0.15f),
            delaySend = avg(delay, 0.08f),
            chorusSend = avg(chorus, 0.08f),
            volume = avg(volume, 0.7f)
        )
    }

    /** Steps in one beat for [stepsPerBar] (16 -> 4, 12 -> 3). */
    fun beatSteps(stepsPerBar: Int): Double =
        (stepsPerBar.coerceIn(4, 32) / 4).coerceAtLeast(1).toDouble()

    /** Nearest beat step at or after step 0. */
    fun snapStepToBeat(step: Double, stepsPerBar: Int): Double {
        val beat = beatSteps(stepsPerBar)
        if (!step.isFinite()) return 0.0
        val snapped = (step.coerceIn(0.0, 4096.0) / beat)
            .roundToInt() * beat
        return snapped.coerceIn(0.0, 4096.0)
    }

    /**
     * The matched vocal settings: a clean, clear layer whose Pitch
     * Fix key, EQ/tone, reverb, delay and chorus come from the
     * music. Every value is an ordinary vocal knob, so after the
     * match the user can move any of them and hear it live.
     */
    fun matchedParams(profile: MusicProfile): VocalParams {
        val params = VocalChain.paramsFor(VocalPreset.CLEAN)
        params.correctionStrength = 0.75f
        params.correctionSpeed = 0.45f
        params.correctionKey = profile.keyRoot.coerceIn(0, 11)
        params.correctionMinor = profile.minor
        params.correctionKeepFormant = true
        params.toneEq = finiteOr(
            (finiteOr(profile.brightness, 0.65f) - 0.65f) * 1.4f +
                finiteOr(profile.tone, 0f) * 0.6f +
                finiteOr(profile.eqTilt, 0f) * 0.35f, 0f)
            .coerceIn(-0.8f, 0.8f)
        params.reverbAmount =
            (finiteOr(profile.reverbSend, 0.15f) * 1.6f).coerceIn(0.08f, 0.8f)
        params.delayAmount =
            (finiteOr(profile.delaySend, 0.08f) * 1.4f).coerceIn(0f, 0.7f)
        params.chorusAmount =
            (finiteOr(profile.chorusSend, 0.08f) * 1.2f).coerceIn(0f, 0.7f)
        params.space = maxOf(params.reverbAmount, params.delayAmount)
        params.normalize = true
        params.words = 0.65f
        params.deEss = 0.25f
        params.gateAmount = 0.15f
        params.breathReduce = 0.15f
        return params
    }

    /**
     * Match [track]'s vocals to the music in [project].
     * [currentPreset]/[currentParams] are the sound the user hears
     * now; with no layers yet that sound becomes Layer 1 and the
     * match goes on top, so nothing they dialled in is lost.
     * Changes nothing and says why when the layer list is full.
     */
    fun apply(
        project: Project,
        track: VocalTrack,
        currentPreset: VocalPreset,
        currentParams: VocalParams,
        currentName: String? = null
    ): Result {
        val needed = if (track.effectStack.isEmpty()) 2 else 1
        if (track.effectStack.size + needed > VocalStack.MAX_LAYERS) {
            return Result(
                applied = false,
                reason = "That is ${VocalStack.MAX_LAYERS} layers — " +
                    "bake them into a new take first, then tap " +
                    "Vocal Music Match again."
            )
        }
        val profile = analyzeMusic(
            project,
            fallbackRoot = currentParams.correctionKey,
            fallbackMinor = currentParams.correctionMinor
        )
        val params = matchedParams(profile)
        if (track.effectStack.isEmpty()) {
            VocalStack.addLayer(
                track.effectStack,
                currentName ?: currentPreset.displayName,
                currentPreset, currentParams
            )
        }
        VocalStack.addLayer(
            track.effectStack, LAYER_NAME, VocalPreset.CLEAN, params
        )

        // Timing: snap every block on the row to the nearest beat,
        // timing nudge back to exactly on the bar.
        val spb = project.stepsPerBar.coerceIn(4, 32)
        val clips = project.vocalClips.filter { it.trackId == track.id }
        var moved = 0
        for (clip in clips) {
            val before = clip.startStep(spb)
            val snapped = snapStepToBeat(before, spb)
            if (abs(snapped - before) > 0.001) moved++
            clip.startBar = (snapped / spb).toInt()
            clip.startStepOffset = snapped - clip.startBar * spb
        }
        track.offsetMs = 0.0

        // Tempo fit: if the longest block is close to whole bars,
        // nudge the row speed (pitch kept) so it lands exactly on
        // whole bars. Far-off lengths are left alone — the user
        // can still move the speed slider themselves.
        track.speed = finiteOr(track.speed, 1.0).coerceIn(0.5, 1.5)
        track.volume = finiteOr(track.volume, 0.9f).coerceIn(0f, 10f)
        val speedBefore = track.speed
        val longest = clips
            .filter { it.durationSteps.isFinite() }
            .maxByOrNull { it.durationSteps }
        if (longest != null && longest.durationSteps > 0 &&
            longest.durationSteps <= 4096.0) {
            val targetBars = maxOf(
                1, (longest.durationSteps / spb).roundToInt())
            val target = targetBars * spb.toDouble()
            val ratio = longest.durationSteps / target
            if (ratio in 0.88..1.14 && abs(ratio - 1.0) > 0.01) {
                val speedBeforeFit = track.speed
                track.speed = (track.speed * ratio)
                    .coerceIn(0.5, 1.5)
                // Every block on the row plays at the new speed,
                // so every block's grid length scales by the same
                // ratio — shrinking only the longest would break
                // the joins between chopped pieces. Scale by the
                // speed change that actually happened: near the
                // 0.5/1.5 slider ends the fit is capped, and
                // scaling by the full ratio would desync the
                // blocks from the audio they show.
                val effectiveRatio = if (speedBeforeFit > 0.0) {
                    track.speed / speedBeforeFit
                } else ratio
                if (effectiveRatio > 0.0 && effectiveRatio != 1.0) {
                    for (clip in clips) {
                        if (clip.durationSteps.isFinite() &&
                            clip.durationSteps > 0) {
                            clip.durationSteps = (clip.durationSteps /
                                effectiveRatio).coerceIn(0.0, 4096.0)
                        }
                    }
                }
            }
        }

        // Level: move the row level most of the way toward sitting
        // just over the music level. Still the plain volume slider.
        val volumeBefore = track.volume
        val targetVolume = (finiteOr(profile.volume, 0.7f) * 1.15f)
            .coerceIn(0.55f, 1.0f)
        track.volume = (track.volume +
            (targetVolume - track.volume) * 0.7f)
            .coerceIn(0.05f, 1.0f)

        // The sliders now shape the match layer; sync the row and
        // its blocks the same way the vocal panel always does.
        VocalGridRows.applyPanelSettings(
            project, track, VocalPreset.CLEAN, params
        )
        return Result(
            applied = true,
            profile = profile,
            params = params.copy(),
            clipsAligned = clips.size,
            clipsMoved = moved,
            speedBefore = speedBefore,
            speedAfter = track.speed,
            volumeBefore = volumeBefore,
            volumeAfter = track.volume,
            layersAfter = track.effectStack.size
        )
    }
}
