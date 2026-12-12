package com.bunny.darktonedawlite.ui

import com.bunny.darktonedawlite.engine.Channel
import com.bunny.darktonedawlite.engine.InstrumentId
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.VocalPreset

/** Dark goth palette: black / purple / red. Deliberately not any other DAW's look. */
object CryptColors {
    val BG: Int = 0xFF050208.toInt()
    val PANEL: Int = 0xFF1A0B2E.toInt()
    val PANEL_DARK: Int = 0xFF0D0518.toInt()
    val PURPLE: Int = 0xFF7B2CBF.toInt()
    val PURPLE_BRIGHT: Int = 0xFF9D4EDD.toInt()
    val MAGENTA: Int = 0xFFB5179E.toInt()
    val RED: Int = 0xFFE01E37.toInt()
    val RED_DARK: Int = 0xFF6E0E1E.toInt()
    val TEXT: Int = 0xFFF5EEFF.toInt()
    val MUTED: Int = 0xFFC9B8E8.toInt()
    val PLAYHEAD: Int = 0xFFFFD60A.toInt()
    val KEY_WHITE: Int = 0xFFEDE6F7.toInt()
    val KEY_BLACK: Int = 0xFF12081F.toInt()
}

/** Plain-word display names (generic, our own — no borrowed product names). */
object Names {
    fun instrument(id: InstrumentId): String = id.displayName

    fun vocalPreset(preset: VocalPreset): String = preset.displayName

    /**
     * Plain description per preset. Keyed by enum name (not an exhaustive
     * when) so newly added engine presets always work, with a sensible
     * fallback description.
     */
    fun vocalPresetDescription(preset: VocalPreset): String = when (preset.name) {
        "CLASSIC_HELLEKTRO" ->
            "The classic hellektro voice: your voice plus pitched copies a little above and below, " +
                "wide in stereo, with grit, echo and dark reverb."
        "MODERN_AGGROTECH" ->
            "Harder and more modern: tighter pitch copies, more grit and metal, less space."
        "DARK_WHISPER", "DARK_ELECTRO_WHISPER" ->
            "Quiet and close, with soft pitch copies and a lot of dark space around it."
        "EBM_SHOUT" ->
            "Loud, dry and in your face, made for shouting over a stomping beat."
        "GOTH_CATHEDRAL" ->
            "Big and spacious, like singing in a stone cathedral, with gentle pitch copies."
        "FUTUREPOP" ->
            "Bright and smooth with gentle pitch copies and shiny space, for melodic singing."
        "EMO_CLEAN" ->
            "Clean and emotional, close to your real voice with soft space around it."
        "EMO_METAL_SCREAM" ->
            "Raw and torn, made for screaming: heavy grit and a deep monster layer underneath."
        "ROBOT", "ROBOT_VOICE" ->
            "Metallic robot voice: ring-mod metal and crushed edges, words still clear."
        "CHOIR" ->
            "Your voice multiplied into a dark choir, wide and spacious."
        "CLEAN" ->
            "Just your voice, tidied up: gentle compression, a little chorus, echo and reverb. " +
                "No pitch copies."
        else ->
            "A vocal effect preset. Use the adjustment sliders to shape it: " +
                "Cluster, Monster, Grit, Metal, Space and Words."
    }

    val ROOT_NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    /** Scale name -> semitone intervals from the root. */
    val SCALES: List<Pair<String, Set<Int>>> = listOf(
        "Minor" to setOf(0, 2, 3, 5, 7, 8, 10),
        "Harmonic Minor" to setOf(0, 2, 3, 5, 7, 8, 11),
        "Phrygian" to setOf(0, 1, 3, 5, 7, 8, 10),
        "Major" to setOf(0, 2, 4, 5, 7, 9, 11)
    )

    fun noteName(midi: Int): String {
        val pc = ((midi % 12) + 12) % 12
        val octave = midi / 12 - 1
        return ROOT_NAMES[pc] + octave
    }

    fun isBlackKey(midi: Int): Boolean {
        val pc = ((midi % 12) + 12) % 12
        return pc == 1 || pc == 3 || pc == 6 || pc == 8 || pc == 10
    }

    fun inScale(midi: Int, rootPc: Int, intervals: Set<Int>): Boolean {
        val pc = (((midi - rootPc) % 12) + 12) % 12
        return intervals.contains(pc)
    }
}

/** Factories for empty patterns/projects and per-instrument defaults. */
object ProjectFactory {

    fun defaultChannel(instrument: InstrumentId): Channel {
        val reverb = when (instrument) {
            InstrumentId.PAD, InstrumentId.CHOIR -> 0.35f
            InstrumentId.SNARE, InstrumentId.CLAP -> 0.2f
            else -> 0.1f
        }
        val delay = when (instrument) {
            InstrumentId.LEAD, InstrumentId.PLUCK -> 0.25f
            else -> 0.0f
        }
        return Channel(
            instrument,
            mutableListOf(),
            0.85f,  // volume (engine default)
            0.0f,   // pan
            false,  // mute
            false,  // solo
            0.25f,  // drive (engine default)
            0.75f,  // cutoff (engine default)
            delay,  // delaySend
            reverb, // reverbSend
            0.0f    // chorusSend
        )
    }

    fun emptyPattern(name: String, lengthSteps: Int = 16): Pattern {
        val channels = InstrumentId.values().map { defaultChannel(it) }.toMutableList()
        return Pattern(name, lengthSteps, channels)
    }

    fun emptyProject(name: String = "Untitled Song"): Project {
        return Project(
            name,
            140.0,
            mutableListOf(emptyPattern("Pattern 1", 16)),
            mutableListOf(),
            mutableListOf(),
            0.9f
        )
    }

    /** Default note pitch when a step is tapped on (from the engine). */
    fun defaultMidi(instrument: InstrumentId): Int = instrument.defaultMidi

    /** Default note length in steps when a step is tapped on (from the engine). */
    fun defaultLength(instrument: InstrumentId): Double = instrument.defaultLengthSteps
}
