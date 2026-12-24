package com.bunny.cryptwave.ui

import com.bunny.cryptwave.engine.Channel
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.VocalPreset

/**
 * StaticBlack DAW visual identity: dark goth/industrial, glassy panels, glowing
 * accents. Four themes, chosen in the Project tab and remembered.
 * All colours are ours; no third-party icon packs or assets.
 */
object CryptColors {
    var themeName: String = "Violet Crypt"
        private set

    var BG: Int = 0xFF050208.toInt()
    var BG_TOP: Int = 0xFF150826.toInt()
    var PANEL: Int = 0xFF1E0D38.toInt()
    var PANEL_DARK: Int = 0xFF0D0518.toInt()
    var PANEL_GLASS: Int = 0xFF2A1450.toInt()
    var PURPLE: Int = 0xFF7B2CBF.toInt()
    var PURPLE_BRIGHT: Int = 0xFFB388FF.toInt()
    var MAGENTA: Int = 0xFFB5179E.toInt()
    var RED: Int = 0xFFE01E37.toInt()
    var RED_DARK: Int = 0xFF6E0E1E.toInt()
    var ACCENT: Int = 0xFF9D4EDD.toInt()
    var ACCENT_SOFT: Int = 0xFF3A1C66.toInt()
    var TEXT: Int = 0xFFF5EEFF.toInt()
    var MUTED: Int = 0xFFC9B8E8.toInt()
    var PLAYHEAD: Int = 0xFFFFD60A.toInt()
    var KEY_WHITE: Int = 0xFFEDE6F7.toInt()
    var KEY_BLACK: Int = 0xFF12081F.toInt()

    val THEMES: List<String> = listOf("Violet Crypt", "Blood Red", "Toxic Teal", "Mono", "Cathedral Gold", "Ultraviolet")

    fun applyTheme(name: String) {
        themeName = if (name in THEMES) name else "Violet Crypt"
        when (themeName) {
            "Blood Red" -> {
                BG = 0xFF0A0203.toInt(); BG_TOP = 0xFF26060B.toInt()
                PANEL = 0xFF330A12.toInt(); PANEL_DARK = 0xFF180408.toInt()
                PANEL_GLASS = 0xFF47101C.toInt()
                PURPLE = 0xFF9E1230.toInt(); PURPLE_BRIGHT = 0xFFFF6B81.toInt()
                MAGENTA = 0xFFD90429.toInt(); RED = 0xFFE01E37.toInt()
                RED_DARK = 0xFF6E0E1E.toInt(); ACCENT = 0xFFEF233C.toInt()
                ACCENT_SOFT = 0xFF57101F.toInt()
                TEXT = 0xFFFFF0F2.toInt(); MUTED = 0xFFE8B8C0.toInt()
                PLAYHEAD = 0xFFFFD60A.toInt()
                KEY_WHITE = 0xFFF7E6E9.toInt(); KEY_BLACK = 0xFF1F050A.toInt()
            }
            "Toxic Teal" -> {
                BG = 0xFF020A0A.toInt(); BG_TOP = 0xFF062626.toInt()
                PANEL = 0xFF0A3333.toInt(); PANEL_DARK = 0xFF041818.toInt()
                PANEL_GLASS = 0xFF0E4747.toInt()
                PURPLE = 0xFF0E7C7B.toInt(); PURPLE_BRIGHT = 0xFF5EEAD4.toInt()
                MAGENTA = 0xFF14B8A6.toInt(); RED = 0xFFE01E37.toInt()
                RED_DARK = 0xFF6E0E1E.toInt(); ACCENT = 0xFF2DD4BF.toInt()
                ACCENT_SOFT = 0xFF0F3D3D.toInt()
                TEXT = 0xFFECFDF9.toInt(); MUTED = 0xFFA7D8D0.toInt()
                PLAYHEAD = 0xFFFFD60A.toInt()
                KEY_WHITE = 0xFFE6F7F2.toInt(); KEY_BLACK = 0xFF051F1C.toInt()
            }
            "Mono" -> {
                BG = 0xFF050505.toInt(); BG_TOP = 0xFF1C1C1C.toInt()
                PANEL = 0xFF262626.toInt(); PANEL_DARK = 0xFF101010.toInt()
                PANEL_GLASS = 0xFF383838.toInt()
                PURPLE = 0xFF525252.toInt(); PURPLE_BRIGHT = 0xFFE5E5E5.toInt()
                MAGENTA = 0xFFA3A3A3.toInt(); RED = 0xFFE01E37.toInt()
                RED_DARK = 0xFF6E0E1E.toInt(); ACCENT = 0xFFD4D4D4.toInt()
                ACCENT_SOFT = 0xFF2E2E2E.toInt()
                TEXT = 0xFFFAFAFA.toInt(); MUTED = 0xFFBDBDBD.toInt()
                PLAYHEAD = 0xFFFFD60A.toInt()
                KEY_WHITE = 0xFFF5F5F5.toInt(); KEY_BLACK = 0xFF0A0A0A.toInt()
            }
            "Cathedral Gold" -> {
                BG = 0xFF0A0602.toInt(); BG_TOP = 0xFF241605.toInt()
                PANEL = 0xFF33200A.toInt(); PANEL_DARK = 0xFF170D03.toInt()
                PANEL_GLASS = 0xFF45300F.toInt()
                PURPLE = 0xFFB8860B.toInt(); PURPLE_BRIGHT = 0xFFFFD60A.toInt()
                MAGENTA = 0xFFD4A017.toInt(); RED = 0xFFE01E37.toInt()
                RED_DARK = 0xFF6E0E1E.toInt(); ACCENT = 0xFFF2C14E.toInt()
                ACCENT_SOFT = 0xFF59400F.toInt()
                TEXT = 0xFFFFF6E0.toInt(); MUTED = 0xFFE8D5A8.toInt()
                PLAYHEAD = 0xFFFFD60A.toInt()
                KEY_WHITE = 0xFFF7ECD2.toInt(); KEY_BLACK = 0xFF1F1405.toInt()
            }
            "Ultraviolet" -> {
                BG = 0xFF02020F.toInt(); BG_TOP = 0xFF0B0B33.toInt()
                PANEL = 0xFF141452.toInt(); PANEL_DARK = 0xFF06061F.toInt()
                PANEL_GLASS = 0xFF1E1E6E.toInt()
                PURPLE = 0xFF4F46E5.toInt(); PURPLE_BRIGHT = 0xFFA5B4FC.toInt()
                MAGENTA = 0xFF7C3AED.toInt(); RED = 0xFFE01E37.toInt()
                RED_DARK = 0xFF6E0E1E.toInt(); ACCENT = 0xFF818CF8.toInt()
                ACCENT_SOFT = 0xFF2A2A7A.toInt()
                TEXT = 0xFFEEF0FF.toInt(); MUTED = 0xFFB9BEE8.toInt()
                PLAYHEAD = 0xFFFFD60A.toInt()
                KEY_WHITE = 0xFFE6E8F7.toInt(); KEY_BLACK = 0xFF08081F.toInt()
            }
            else -> { // Violet Crypt
                BG = 0xFF050208.toInt(); BG_TOP = 0xFF150826.toInt()
                PANEL = 0xFF1E0D38.toInt(); PANEL_DARK = 0xFF0D0518.toInt()
                PANEL_GLASS = 0xFF2A1450.toInt()
                PURPLE = 0xFF7B2CBF.toInt(); PURPLE_BRIGHT = 0xFFB388FF.toInt()
                MAGENTA = 0xFFB5179E.toInt(); RED = 0xFFE01E37.toInt()
                RED_DARK = 0xFF6E0E1E.toInt(); ACCENT = 0xFF9D4EDD.toInt()
                ACCENT_SOFT = 0xFF3A1C66.toInt()
                TEXT = 0xFFF5EEFF.toInt(); MUTED = 0xFFC9B8E8.toInt()
                PLAYHEAD = 0xFFFFD60A.toInt()
                KEY_WHITE = 0xFFEDE6F7.toInt(); KEY_BLACK = 0xFF12081F.toInt()
            }
        }
    }

    /** Aero glass tint presets (name to tint colour), ours. */
    val GLASS_TINTS: List<Pair<String, Int>> = listOf(
        "Crypt Violet Glass" to 0xFF7B2CBF.toInt(),
        "Blood Glass" to 0xFFC1122F.toInt(),
        "Toxic Teal Glass" to 0xFF0E9C8C.toInt(),
        "Cathedral Gold Glass" to 0xFFD9A514.toInt(),
        "Ultraviolet Glass" to 0xFF4F46E5.toInt(),
        "Ice Glass" to 0xFF38BDF8.toInt(),
        "Rose Glass" to 0xFFEC4899.toInt(),
        "Smoke Glass" to 0xFF6B7280.toInt()
    )

    var customTint: Int = 0xFF7B2CBF.toInt()
        private set

    /**
     * Custom Aero glass tint: derive the whole palette from one colour
     * Bunny picks (presets or her own RGB sliders), remembered in prefs.
     */
    fun applyCustomTint(tint: Int) {
        customTint = tint
        themeName = "Custom Glass"
        fun mix(c: Int, target: Int, amount: Float): Int {
            fun ch(shift: Int): Int {
                val a = (c shr shift) and 0xFF
                val b = (target shr shift) and 0xFF
                return (a + (b - a) * amount).toInt().coerceIn(0, 255)
            }
            return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        BG = mix(tint, black, 0.88f); BG_TOP = mix(tint, black, 0.62f)
        PANEL = mix(tint, black, 0.68f); PANEL_DARK = mix(tint, black, 0.82f)
        PANEL_GLASS = mix(tint, black, 0.48f)
        PURPLE = tint; PURPLE_BRIGHT = mix(tint, white, 0.45f)
        MAGENTA = mix(tint, 0xFFFF2E88.toInt(), 0.45f)
        ACCENT = mix(tint, white, 0.25f); ACCENT_SOFT = mix(tint, black, 0.55f)
        TEXT = mix(tint, white, 0.92f); MUTED = mix(tint, white, 0.68f)
        KEY_WHITE = mix(tint, white, 0.88f); KEY_BLACK = mix(tint, black, 0.86f)
    }

    /** Channel colour coding: a stable pretty colour per row. */
    fun channelColor(index: Int): Int {
        val palette = intArrayOf(
            0xFFE01E37.toInt(), 0xFF9D4EDD.toInt(), 0xFF2DD4BF.toInt(),
            0xFFFF8FA3.toInt(), 0xFFFFD60A.toInt(), 0xFF7B2CBF.toInt(),
            0xFF38BDF8.toInt(), 0xFFB5179E.toInt(), 0xFF84CC16.toInt(),
            0xFFF97316.toInt(), 0xFF818CF8.toInt(), 0xFF34D399.toInt()
        )
        return palette[((index % palette.size) + palette.size) % palette.size]
    }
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
        "HELLEKTRO_SCREAM" ->
            "The defining hellektro scream: forced whisper through the pitch cluster, " +
                "a little tube grit, dotted echo and dark plate. Record quieter than you think."
        "AGGROTECH_TERROR" ->
            "Modern maximal terror: pitched down, fuzz mids, bitcrush, ring, vocoder layer."
        "DARK_ELECTRO_WHISPER" ->
            "Close murmur, formant dropped, overdriven mids, long dark reverb."
        "INDUSTRIAL_SHOUT" ->
            "Rhythmic barked shout, tight cluster, slapback, words stay clear."
        "CYBER_DEMON" ->
            "Octave-monster growl: pitch and formant dropped hard, fuzz and ring."
        "TERROR_CLUSTER_WIDE" ->
            "Purist four-voice cluster, no distortion at all — the cluster IS the sound."
        "CLUB_STOMP_SHOUT" ->
            "Club shout hooks: crunch mids, vocoder layer, gated reverb, ducked echo."
        "PIERCING_HIGH_SCREAM" ->
            "High and bright but big: presence kept, de-essed, pierce survives."
        "RAW_EXCESS_SCREAM" ->
            "Dirty excess: fuzz everywhere, ring, crush, flanger. Raw takes welcome."
        "ALIEN_ROBOT" ->
            "Vocoder-forward alien: hard pitch correction, pitched down, ring and crush."
        "EBM_COMMAND" ->
            "Dry centred commands, micro-pitch double, slapback. Words first."
        "GANG_CHANT" ->
            "Choir of the damned: harmonizer stack and big dark hall for chants."
        "MID_RIOT_SCREAM" ->
            "Mid scream, a little higher than your voice: cluster copies, crunch, " +
                "dotted echo. Shout or forced-whisper close to the mic — let the " +
                "processing do the violence, stop if it hurts."
        "MID_CLUSTER_SHOUT" ->
            "Mid cluster shout at your own pitch: thick pitched copies above and " +
                "below, tube grit, dark space. Words stay in the middle."
        "FACTORY_MID_GROWL" ->
            "Lower mid growl: fuzz, metal ring, growl weight and a deep layer " +
                "underneath. Factory-floor shouting."
        "HIGH_TERROR_SCREAM" ->
            "High distorted scream, pitched well up with an octave copy on top, " +
                "crunch and dotted echo. Record quieter than you think."
        "HIGH_CLUSTER_BANSHEE" ->
            "Highest cluster: pitched-up voice multiplied into a banshee stack " +
                "with big dark space. De-essed so the top does not tear."
        "GLASS_SHRIEK" ->
            "Glass-thin shriek: very high, bright, a little telephone and crush. " +
                "For the top layer over a mid scream."
        "SIREN_RIOT" ->
            "Megaphone siren shout: high, harsh-clipped, band-limited like a " +
                "riot loudspeaker, words still clear."
        "HIGH_BANSHEE_SHRIEK" ->
            "High distorted shriek: pitched way up, cluster copies and an " +
                "octave on top, crunch, chorus, echo and big reverb. " +
                "Record quieter than you think; stop if it hurts."
        "WITCH_HOUSE_SHRIEK" ->
            "Witch house shriek: high and haunted, whisper air, slow echo " +
                "and a huge dark hall around it."
        "SIREN_TERROR_SCREAM" ->
            "Siren terror scream: high, harsh-clipped and band-limited " +
                "like a riot loudspeaker, ring and crush on the edges."
        "HELLEKTRO_HIGH_SCREAM" ->
            "Hellektro cluster pitched up: the classic copies, higher and " +
                "brighter, crunch and dotted echo."
        "DEMON_GROWL" ->
            "Demon growl: pitch and formant dropped hard, monster octave, " +
                "fuzz and low growl weight."
        "GRAVE_MONSTER_GROWL" ->
            "Grave monster growl: lowest and biggest, huge dark reverb, " +
                "like something singing under the floor."
        "FACTORY_BEAST_GROWL" ->
            "Factory beast growl: bitcrushed, ring-mod metal and fuzz, " +
                "tight and mechanical."
        "MID_DEMON_SHOUT" ->
            "Mid demon shout: near your own pitch but bigger, cluster " +
                "copies, crunch and a deep layer underneath."
        "AGGROTECH_BANSHEE_SHRIEK" ->
            "Aggrotech banshee shriek: high and maximal — wide cluster, " +
                "fuzz, ring and crush, chorus, dotted echo and dark " +
                "reverb. Every knob is yours to tweak or stack."
        "AGGROTECH_FACTORY_SHRIEK" ->
            "Aggrotech factory shriek: bitcrushed and ring-modded, " +
                "vocoder layer, tight gated space. Mechanical terror."
        "HELLEKTRO_TERROR_SHRIEK" ->
            "Hellektro terror shriek: the classic pitch cluster pitched " +
                "up, tube grit, big chorus and echo. Forced whisper " +
                "close to the mic; let the cluster do the violence."
        "HELLEKTRO_CLUSTER_SCREAM" ->
            "Hellektro cluster scream: purist four-voice cluster near " +
                "your own pitch, gentle grit, wide chorus. The cluster " +
                "IS the sound."
        "HARSH_EBM_SHRIEK" ->
            "Harsh EBM shriek: dry, barked and harsh-clipped with " +
                "slapback echo and a megaphone edge. Words in your face."
        "HARSH_EBM_COMMAND_SCREAM" ->
            "Harsh EBM command scream: micro-pitch double, crunch, " +
                "tight gate and slapback. Orders you can understand."
        "VOICE_PITCHER_FEMININE", "VOICE_PITCHER_SOFT_FEMININE",
        "VOICE_PITCHER_MASCULINE", "VOICE_PITCHER_DEEP_MASCULINE",
        "VOICE_PITCHER_CHILDLIKE", "VOICE_PITCHER_MONSTER",
        "VOICE_PITCHER_AGGROTECH", "VOICE_PITCHER_HELLEKTRO",
        "VOICE_PITCHER_HARSH" ->
            com.bunny.cryptwave.engine.VoicePitcher.description(preset)
        else ->
            "A vocal effect preset. Use the adjustment sliders to shape it: " +
                "Pitch, Tone, Cluster, Monster, Grit, Metal, Space and Words."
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

    fun defaultChannel(instrument: InstrumentId): Channel =
        Channel.defaultFor(instrument)

    fun emptyPattern(name: String, lengthSteps: Int = com.bunny.cryptwave.engine.PatternLengths.DEFAULT_STEPS): Pattern {
        val channels = InstrumentId.CORE.map { defaultChannel(it) }.toMutableList()
        return Pattern(name, lengthSteps, channels)
    }

    fun emptyProject(name: String = "Untitled Song"): Project {
        return Project(
            name,
            140.0,
            mutableListOf(emptyPattern("Pattern 1")),
            mutableListOf(),
            mutableListOf(),
            0.9f
        )
    }

    /** Starter songs with rows/sections ready. Ours, composed in code. */
    fun template(index: Int): Project {
        val project = when (index) {
            1 -> Project("Goth Rock Starter", 110.0)
            2 -> Project("Emo Starter", 96.0)
            3 -> Project("Dark Electro Starter", 128.0)
            else -> Project("Hellektro Club Starter", 140.0)
        }
        val rows = when (index) {
            1 -> listOf(
                InstrumentId.KICK, InstrumentId.SNARE, InstrumentId.HAT,
                InstrumentId.BASS, InstrumentId.DARK_PIANO, InstrumentId.CHOIR,
                InstrumentId.POWER_CHORD, InstrumentId.PAD
            )
            2 -> listOf(
                InstrumentId.KICK, InstrumentId.SNARE, InstrumentId.HAT,
                InstrumentId.BASS, InstrumentId.CLEAN_PICKED, InstrumentId.DARK_PIANO,
                InstrumentId.PLUCK, InstrumentId.PAD
            )
            3 -> listOf(
                InstrumentId.HK_KICK, InstrumentId.HK_SNARE, InstrumentId.HK_HAT,
                InstrumentId.HK_ROLLING_BASS, InstrumentId.HK_DARK_ARP,
                InstrumentId.HK_HORROR_PAD, InstrumentId.HK_DIST_CHOIR
            )
            else -> listOf(
                InstrumentId.HK_KICK, InstrumentId.HK_SNARE, InstrumentId.HK_HAT,
                InstrumentId.HK_CLAP, InstrumentId.HK_ROLLING_BASS,
                InstrumentId.HK_AGGRO_LEAD, InstrumentId.HK_DARK_SUPERSAW,
                InstrumentId.HK_METAL_PERC
            )
        }
        fun makePattern(name: String): Pattern {
            // 32 steps (2 bars), the new default grid. The starter
            // beat plays in both bars so the loop is even, no empty
            // second bar.
            val pattern = Pattern(
                name, com.bunny.cryptwave.engine.PatternLengths.DEFAULT_STEPS,
                rows.map { Channel.defaultFor(it) }.toMutableList()
            )
            val kick = pattern.channels[0]
            val snare = pattern.channels[1]
            val bass = pattern.channels[4]
            for (barStart in listOf(0, 16)) {
                for (step in listOf(0, 4, 8, 12)) {
                    kick.notes.add(com.bunny.cryptwave.engine.NoteEvent(
                        (barStart + step).toDouble(), 1.0,
                        kick.instrument.defaultMidi, 0.95f))
                }
                for (step in listOf(4, 12)) {
                    snare.notes.add(com.bunny.cryptwave.engine.NoteEvent(
                        (barStart + step).toDouble(), 1.0,
                        snare.instrument.defaultMidi, 0.9f))
                }
                for (step in 0 until 16 step 2) {
                    bass.notes.add(com.bunny.cryptwave.engine.NoteEvent(
                        (barStart + step).toDouble(), 1.0, 38, 0.85f))
                }
            }
            return pattern
        }
        project.patterns.clear()
        project.patterns.add(makePattern("Intro"))
        project.patterns.add(makePattern("Verse"))
        project.patterns.add(makePattern("Chorus"))
        // 32-step patterns cover 2 bars each: sections start on
        // even bars (1, 3, 5...) so nothing overlaps.
        project.blocks.add(com.bunny.cryptwave.engine.Block(0, 0))
        project.blocks.add(com.bunny.cryptwave.engine.Block(1, 2))
        project.blocks.add(com.bunny.cryptwave.engine.Block(2, 4))
        project.blocks.add(com.bunny.cryptwave.engine.Block(1, 6))
        project.blocks.add(com.bunny.cryptwave.engine.Block(2, 8))
        project.sections.add(com.bunny.cryptwave.engine.SectionLabel(0, "Intro"))
        project.sections.add(com.bunny.cryptwave.engine.SectionLabel(2, "Verse"))
        project.sections.add(com.bunny.cryptwave.engine.SectionLabel(4, "Chorus"))
        if (index == 2) project.stepsPerBar = 12
        return project
    }

    /** Default note pitch when a step is tapped on (from the engine). */
    fun defaultMidi(instrument: InstrumentId): Int = instrument.defaultMidi

    /** Default note length in steps when a step is tapped on (from the engine). */
    fun defaultLength(instrument: InstrumentId): Double = instrument.defaultLengthSteps
}
