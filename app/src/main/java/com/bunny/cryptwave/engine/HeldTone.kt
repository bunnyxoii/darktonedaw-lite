package com.bunny.cryptwave.engine

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Held Tone / Long Tone (Bunny, Dec 17 2026): "make a tone or
 * sound go through all the blocks and adjust the sound and pitch
 * up and down a bit while still keeping it a constant sound for
 * as many blocks as you choose... lots of people use it in
 * industrial and witch house music."
 *
 * One block, stretched over as many grid blocks as she picks.
 * The sound sustains constantly — it does NOT retrigger on every
 * block — and its pitch bends during the hold. Pure bend math +
 * presets live here so they are unit-tested without audio.
 */
object HeldTone {

    const val MIN_BLOCKS = 1
    const val MAX_BLOCKS = 256
    const val MAX_BEND_SEMITONES = 24.0

    /**
     * Pitch offset in semitones at [progress] (0 = start of the
     * hold, 1 = end) for a bend of [amount] semitones.
     * GLIDE/STRAIGHT end at [amount]; RISE_FALL/FALL_RISE peak at
     * ±[amount] mid-hold and return to 0; WOBBLE waves ±[amount]
     * (two full waves over the hold, starting/ending centred).
     */
    fun bendSemitonesAt(
        shape: HeldBendShape, amount: Double, progress: Double
    ): Double {
        val p = if (progress.isFinite()) progress.coerceIn(0.0, 1.0) else 0.0
        val a = if (amount.isFinite()) {
            amount.coerceIn(-MAX_BEND_SEMITONES, MAX_BEND_SEMITONES)
        } else 0.0
        return when (shape) {
            HeldBendShape.STRAIGHT -> a * p
            HeldBendShape.GLIDE -> a * (p * p * (3.0 - 2.0 * p))
            HeldBendShape.RISE_FALL -> a * sin(PI * p)
            HeldBendShape.FALL_RISE -> -a * sin(PI * p)
            HeldBendShape.WOBBLE -> a * sin(2.0 * PI * 2.0 * p)
        }
    }

    /** Plain words for a held block, for status lines / labels. */
    fun describe(note: NoteEvent): String {
        if (!note.heldTone) return "normal block"
        val blocks = note.lengthSteps.roundToInt().coerceAtLeast(1)
        val bend = note.heldBendSemitones
        val bendWords = when {
            bend == 0.0 -> "steady pitch"
            else -> "${note.heldBendShape.displayName.lowercase()} " +
                "%+.1f notes".format(bend)
        }
        return "Held Tone, $blocks blocks, $bendWords"
    }

    /** A ready-made held sound. Start pitch stays the block's own. */
    class Preset(
        val name: String,
        val plain: String,
        val blocks: Int,
        val bendSemitones: Double,
        val shape: HeldBendShape,
        val fadeInSec: Double,
        val fadeOutSec: Double,
        val velocity: Float
    )

    val PRESETS: List<Preset> = listOf(
        Preset(
            "Industrial Drone",
            "Long dark hold sinking a little — factory floor hum",
            16, -2.0, HeldBendShape.GLIDE, 0.4, 0.8, 0.85f
        ),
        Preset(
            "Witch House Siren",
            "Slow siren swell up and back down over two bars",
            32, 7.0, HeldBendShape.RISE_FALL, 0.8, 1.2, 0.8f
        ),
        Preset(
            "Detuned Hold",
            "Slightly seasick wobble, never quite in tune",
            16, 0.7, HeldBendShape.WOBBLE, 0.3, 0.6, 0.85f
        ),
        Preset(
            "Alarm Rise",
            "Straight climb a whole octave — warning siren",
            16, 12.0, HeldBendShape.STRAIGHT, 0.05, 0.3, 0.8f
        ),
        Preset(
            "Sub Drop",
            "Deep tone gliding down an octave and staying there",
            16, -12.0, HeldBendShape.GLIDE, 0.05, 0.8, 0.95f
        ),
        Preset(
            "Ghost Wobble",
            "Wide slow wave, haunted and hollow",
            32, 3.0, HeldBendShape.WOBBLE, 1.0, 1.5, 0.75f
        ),
        Preset(
            "Funeral Hold",
            "One steady pitch, slow in, slower out — organ-like",
            32, 0.0, HeldBendShape.GLIDE, 1.2, 2.0, 0.8f
        ),
        Preset(
            "Terror Fall",
            "Dips down first then climbs back — dread drop",
            16, 5.0, HeldBendShape.FALL_RISE, 0.2, 0.6, 0.85f
        )
    )

    /** Put a preset onto a block (its start pitch is kept). */
    fun applyPreset(note: NoteEvent, preset: Preset) {
        note.heldTone = true
        note.lengthSteps = preset.blocks.toDouble()
        note.heldBendSemitones = preset.bendSemitones
        note.heldBendShape = preset.shape
        note.heldFadeInSec = preset.fadeInSec
        note.heldFadeOutSec = preset.fadeOutSec
        note.velocity = preset.velocity
    }

    /** Turn a plain block into a held tone of [blocks] blocks. */
    fun makeHeld(note: NoteEvent, blocks: Int) {
        note.heldTone = true
        note.lengthSteps = blocks.coerceIn(MIN_BLOCKS, MAX_BLOCKS).toDouble()
    }

    /** Back to a normal one-block hit (pitch/bend settings kept). */
    fun makeNormal(note: NoteEvent) {
        note.heldTone = false
    }

    /** Clamp every held field to safe ranges (load / UI safety). */
    fun sanitize(note: NoteEvent) {
        // coerceIn alone passes NaN through — guard finite first.
        fun fin(v: Double, lo: Double, hi: Double, dflt: Double) =
            if (v.isFinite()) v.coerceIn(lo, hi) else dflt
        if (note.heldTone) {
            note.lengthSteps = fin(
                note.lengthSteps, MIN_BLOCKS.toDouble(), MAX_BLOCKS.toDouble(),
                MIN_BLOCKS.toDouble()
            )
        }
        note.heldBendSemitones = fin(
            note.heldBendSemitones, -MAX_BEND_SEMITONES, MAX_BEND_SEMITONES, 0.0
        )
        note.heldFadeInSec = fin(note.heldFadeInSec, 0.0, 8.0, 0.05)
        note.heldFadeOutSec = fin(note.heldFadeOutSec, 0.0, 8.0, 0.25)
    }
}
