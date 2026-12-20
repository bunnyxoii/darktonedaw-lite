package com.bunny.darktonedawlite.engine

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/**
 * Held Tone / Long Tone (v2.3.7, Bunny Dec 17 2026): one block whose
 * tone sustains CONSTANTLY through as many squares as chosen — no
 * retrigger per square — while the pitch glides/bends up or down
 * through the whole length. Industrial / witch-house long tones.
 *
 * It is not a new synth and adds no new sounds: a held block plays
 * the row's existing sound (built-in oscillator sound, or the
 * user's loaded sample looped smoothly) with a sustained envelope
 * and a pitch-bend curve over its length. Every control is the
 * user's: length in squares, start pitch, end pitch / bend amount
 * in semitones, bend shape, sustain level, attack, release,
 * volume, pan, tone, distortion, vibrato amount + speed, and
 * whether a loaded sample loops to fill the length.
 *
 * A held tone is just a [NoteEvent] with held = true, so drag,
 * copy/paste, duplicate row, save/load and export carry it whole.
 * Old songs have no held fields and load exactly as before.
 */

/** How the pitch travels from start to end over the held length. */
enum class HeldBendShape(val displayName: String, val plainWords: String) {
    STRAIGHT("Straight glide", "steady slide the whole way"),
    SLOW_START("Curve — slow start", "barely moves at first, then slides faster"),
    FAST_START("Curve — fast start", "slides fast at first, then settles"),
    S_CURVE("S-curve — smooth", "gentle start, steady middle, gentle landing"),
    DIP("Dip down and back", "sinks below, then comes back up to the end pitch"),
    RISE_FALL("Rise then fall", "climbs above, then falls to the end pitch"),
    FALL_RISE("Fall then rise", "drops below, then climbs to the end pitch")
}

object HeldTone {
    const val MIN_LENGTH_STEPS = 1.0
    const val MAX_LENGTH_STEPS = 256.0
    const val MAX_BEND_SEMITONES = 36.0

    /** Every control the Held Tone panel carries (test-pinned). */
    val CONTROL_IDS: List<String> = listOf(
        "presets", "length-squares", "length-steppers",
        "start-pitch", "end-pitch", "bend-amount", "bend-shape",
        "sustain-level", "attack-time", "release-time",
        "volume", "pan", "tone", "distortion", "distortion-kind",
        "vibrato-amount", "vibrato-speed", "loop-loaded-sample",
        "hear-preview", "stop-preview", "new-held-tone",
        "duplicate-held-tone", "turn-off-held", "delete-held-tone",
        "held-tones-on-row"
    )

    /**
     * Bend in semitones at [progress] (0 = start square, 1 = end of
     * the chosen length). Straight/curves travel start -> end; dip /
     * rise-fall / fall-rise swing a full bend-amount past the line
     * and land exactly on the end pitch. With bend 0 every shape is
     * a constant pitch (a plain long hold).
     */
    fun bendSemitonesAt(note: NoteEvent, progress: Double): Double {
        // NaN progress/bend reads as the start / no bend, never NaN
        // pitch (cross-share, Dec 20). Direction: + bends UP.
        val p = finiteOr(progress, 0.0).coerceIn(0.0, 1.0)
        val amount = finiteOr(note.heldBendSemitones, 0.0).coerceIn(
            -MAX_BEND_SEMITONES, MAX_BEND_SEMITONES)
        val shaped = when (note.heldBendShape) {
            HeldBendShape.STRAIGHT -> p
            HeldBendShape.SLOW_START -> p * p
            HeldBendShape.FAST_START -> 1.0 - (1.0 - p) * (1.0 - p)
            HeldBendShape.S_CURVE -> p * p * (3.0 - 2.0 * p)
            // Swing shapes: straight line plus a hump of one full
            // bend amount (dip = below the line, rise-fall = above).
            // With a negative amount the hump flips with it, so the
            // shape always swings toward/away as named relative to
            // the bend direction; amount 0 = constant.
            HeldBendShape.DIP -> p - sin(PI * p)
            HeldBendShape.RISE_FALL -> p + sin(PI * p)
            HeldBendShape.FALL_RISE -> p - sin(2.0 * PI * p) * 0.75
        }
        return amount * shaped
    }

    /** Pitch (MIDI number, fractional) at a point in the held tone. */
    fun pitchAt(note: NoteEvent, progress: Double): Double =
        note.midi.coerceIn(0, 127) + bendSemitonesAt(note, progress)

    /** End pitch the bend lands on. */
    fun endPitch(note: NoteEvent): Double =
        note.midi.coerceIn(0, 127) +
            finiteOr(note.heldBendSemitones, 0.0).coerceIn(
                -MAX_BEND_SEMITONES, MAX_BEND_SEMITONES)

    /** Squares this held tone covers, start square included. */
    fun coveredSteps(note: NoteEvent): IntRange {
        val start = finiteOr(note.startStep, 0.0).coerceIn(0.0, 4096.0)
        val first = floor(start).toInt()
        val last = floor(start +
            finiteOr(note.lengthSteps, MIN_LENGTH_STEPS)
                .coerceIn(MIN_LENGTH_STEPS, MAX_LENGTH_STEPS) -
            0.0001).toInt()
        return first..maxOf(first, last)
    }

    /** The held tone covering [step] on this row, if any. */
    fun covering(channel: Channel, step: Int): NoteEvent? =
        channel.notes.firstOrNull { it.held && step in coveredSteps(it) }

    fun heldOnRow(channel: Channel): List<NoteEvent> =
        channel.notes.filter { it.held }.sortedBy { it.startStep }

    /** Turn a plain block into a held tone (keeps pitch + tweaks). */
    fun makeHeld(note: NoteEvent, lengthSteps: Double = 16.0): NoteEvent {
        note.held = true
        val current = finiteOr(note.lengthSteps, 0.0)
        if (current < 2.0) {
            note.lengthSteps = finiteOr(lengthSteps, 16.0).coerceIn(
                MIN_LENGTH_STEPS, MAX_LENGTH_STEPS)
        } else {
            note.lengthSteps = current.coerceIn(
                MIN_LENGTH_STEPS, MAX_LENGTH_STEPS)
        }
        // A corrupt bend/sustain/etc. is cleaned when Held turns on.
        note.heldBendSemitones = finiteOr(note.heldBendSemitones, 0.0)
            .coerceIn(-MAX_BEND_SEMITONES, MAX_BEND_SEMITONES)
        note.heldSustain = finiteOr(note.heldSustain, 0.9f).coerceIn(0f, 1f)
        note.heldAttackSec = finiteOr(note.heldAttackSec, 0.05)
            .coerceIn(0.001, 4.0)
        note.heldReleaseSec = finiteOr(note.heldReleaseSec, 0.4)
            .coerceIn(0.01, 6.0)
        note.heldVibrato = finiteOr(note.heldVibrato, 0f).coerceIn(0f, 1f)
        note.heldVibratoRateHz = finiteOr(note.heldVibratoRateHz, 5.0)
            .coerceIn(0.1, 12.0)
        return note
    }

    /** Back to a normal block. Held settings stay saved on it, so
     *  turning Held Tone back on brings the same long tone back. */
    fun turnOff(note: NoteEvent) {
        note.held = false
    }

    /** A fresh held tone for a row, at [step], row's normal pitch. */
    fun newFor(channel: Channel, step: Double = 0.0): NoteEvent {
        val note = NoteEvent(
            startStep = finiteOr(step, 0.0).coerceIn(0.0, 4096.0),
            lengthSteps = 16.0,
            midi = channel.instrument.defaultMidi,
            velocity = 0.9f
        )
        return makeHeld(note)
    }

    /** Plain-words summary, e.g. for status lines and the panel. */
    fun describe(note: NoteEvent): String {
        val squares = finiteOr(note.lengthSteps, MIN_LENGTH_STEPS)
            .coerceIn(MIN_LENGTH_STEPS, MAX_LENGTH_STEPS).toInt()
        val bend = finiteOr(note.heldBendSemitones, 0.0)
            .coerceIn(-MAX_BEND_SEMITONES, MAX_BEND_SEMITONES)
        val bendWords = when {
            bend > 0.05 -> "bending up ${trimNum(bend)} notes"
            bend < -0.05 -> "bending down ${trimNum(-bend)} notes"
            else -> "holding one pitch"
        }
        return "Held Tone: $squares squares long, $bendWords " +
            "(${note.heldBendShape.displayName.lowercase()}), " +
            "one constant tone, no retrigger."
    }

    private fun trimNum(v: Double): String =
        if (v == floor(v)) v.toInt().toString() else "%.1f".format(v)
}

/** One-tap starting points. They set the held controls only — the
 *  start pitch stays where the user put it, every value stays
 *  changeable afterwards, and nothing else in the song moves. */
class HeldTonePreset(
    val name: String,
    val plainWords: String,
    val lengthSteps: Double,
    val bendSemitones: Double,
    val shape: HeldBendShape,
    val sustain: Float,
    val attackSec: Double,
    val releaseSec: Double,
    val vibrato: Float = 0f,
    val vibratoRateHz: Double = 5.0
) {
    fun applyTo(note: NoteEvent) {
        note.held = true
        note.lengthSteps = finiteOr(lengthSteps, 16.0).coerceIn(
            HeldTone.MIN_LENGTH_STEPS, HeldTone.MAX_LENGTH_STEPS)
        note.heldBendSemitones = finiteOr(bendSemitones, 0.0).coerceIn(
            -HeldTone.MAX_BEND_SEMITONES, HeldTone.MAX_BEND_SEMITONES)
        note.heldBendShape = shape
        note.heldSustain = finiteOr(sustain, 0.9f).coerceIn(0f, 1f)
        note.heldAttackSec = finiteOr(attackSec, 0.05).coerceIn(0.001, 4.0)
        note.heldReleaseSec = finiteOr(releaseSec, 0.4).coerceIn(0.01, 6.0)
        note.heldVibrato = finiteOr(vibrato, 0f).coerceIn(0f, 1f)
        note.heldVibratoRateHz = finiteOr(vibratoRateHz, 5.0)
            .coerceIn(0.1, 12.0)
    }
}

object HeldTonePresets {
    val ALL: List<HeldTonePreset> = listOf(
        HeldTonePreset(
            "Witch House Drone",
            "32 squares, sinks down 5 notes and back, slow swell in",
            32.0, -5.0, HeldBendShape.DIP,
            sustain = 0.9f, attackSec = 0.8, releaseSec = 1.5,
            vibrato = 0.25f, vibratoRateHz = 3.5
        ),
        HeldTonePreset(
            "Industrial Siren Glide",
            "16 squares, slides up a whole octave, steady and harsh",
            16.0, 12.0, HeldBendShape.STRAIGHT,
            sustain = 1.0f, attackSec = 0.03, releaseSec = 0.25
        ),
        HeldTonePreset(
            "Deep Sub Hold",
            "32 squares, one deep constant pitch, barely moves",
            32.0, -2.0, HeldBendShape.S_CURVE,
            sustain = 1.0f, attackSec = 0.15, releaseSec = 0.8
        ),
        HeldTonePreset(
            "Rising Dread",
            "32 squares, climbs 7 notes, faster and faster",
            32.0, 7.0, HeldBendShape.SLOW_START,
            sustain = 0.95f, attackSec = 0.4, releaseSec = 1.0,
            vibrato = 0.15f, vibratoRateHz = 4.5
        ),
        HeldTonePreset(
            "Falling Doom",
            "32 squares, drops a whole octave and settles low",
            32.0, -12.0, HeldBendShape.FAST_START,
            sustain = 0.95f, attackSec = 0.05, releaseSec = 1.8
        ),
        HeldTonePreset(
            "Constant Hold",
            "16 squares, one pitch held flat the whole way",
            16.0, 0.0, HeldBendShape.STRAIGHT,
            sustain = 0.9f, attackSec = 0.05, releaseSec = 0.4
        ),
        HeldTonePreset(
            "Alarm Wail",
            "16 squares, rises above and falls back, like a siren",
            16.0, 7.0, HeldBendShape.RISE_FALL,
            sustain = 1.0f, attackSec = 0.08, releaseSec = 0.3,
            vibrato = 0.1f, vibratoRateHz = 6.0
        )
    )

    fun byName(name: String): HeldTonePreset? = ALL.firstOrNull { it.name == name }
}
