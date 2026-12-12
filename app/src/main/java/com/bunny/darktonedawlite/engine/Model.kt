package com.bunny.darktonedawlite.engine

/**
 * DarkToneDAW Lite data model. Pure Kotlin, no Android imports.
 * All loops/patterns here are composed by us in code (clean-room).
 * Steps are 16th notes: 16 steps = 1 bar of 4/4.
 */

enum class InstrumentId(val displayName: String) {
    KICK("Club Kick"),
    SNARE("Dark Snare"),
    HAT("Metal Hat"),
    CLAP("Industrial Clap"),
    INDUSTRIAL("Pipe Hit"),
    BASS("Hellektro Bass"),
    LEAD("Supersaw Lead"),
    PAD("Dark Pad"),
    PLUCK("Goth Pluck"),
    CHOIR("Dark Choir");

    val isDrum: Boolean get() = ordinal <= INDUSTRIAL.ordinal

    /** Sensible default note when the user taps a step / key for this instrument. */
    val defaultMidi: Int
        get() = when (this) {
            BASS -> 38        // D2
            LEAD -> 62        // D4
            PAD -> 57         // A3
            PLUCK -> 64       // E4
            CHOIR -> 57       // A3
            else -> 36
        }

    val defaultLengthSteps: Double
        get() = when (this) {
            LEAD -> 2.0
            PAD, CHOIR -> 16.0
            else -> 1.0
        }
}

data class NoteEvent(
    var startStep: Double,
    var lengthSteps: Double,
    var midi: Int,
    var velocity: Float = 0.9f,
    /**
     * For chopped audio: where inside the channel's loaded sample this note
     * starts, in seconds. -1 = play the sample from its start (normal).
     */
    var sampleOffsetSec: Double = -1.0,
    /** Beatbox layer this note came from (0 = not beatbox / always plays). */
    var layerId: Int = 0
)

/** One mouth-beatbox take layered into a pattern. Mute/solo per layer. */
class BeatboxLayer(
    var id: Int,
    var name: String,
    var mute: Boolean = false,
    var solo: Boolean = false
) {
    fun copy(): BeatboxLayer = BeatboxLayer(id, name, mute, solo)
}

class Channel(
    var instrument: InstrumentId,
    val notes: MutableList<NoteEvent> = mutableListOf(),
    var volume: Float = 0.85f,
    var pan: Float = 0f,            // -1 left .. +1 right
    var mute: Boolean = false,
    var solo: Boolean = false,
    var drive: Float = 0.25f,       // 0..1
    var cutoff: Float = 0.75f,      // 0..1
    var delaySend: Float = 0f,      // 0..1
    var reverbSend: Float = 0.12f,  // 0..1
    var chorusSend: Float = 0f,     // 0..1
    /**
     * A sound the user loaded from their own files. When set (and the audio
     * is loaded), notes on this channel play this sample instead of the
     * built-in synthesized instrument. The notes stay fully editable.
     */
    var sampleFileName: String? = null,
    /** Plain name of the loaded sound, shown in the app. */
    var sampleDisplayName: String = "",
    /** The note the sample was recorded at; other notes pitch it up/down. */
    var sampleRootMidi: Int = 60
) {
    fun copy(): Channel {
        val c = Channel(instrument, mutableListOf(), volume, pan, mute, solo,
            drive, cutoff, delaySend, reverbSend, chorusSend,
            sampleFileName, sampleDisplayName, sampleRootMidi)
        for (n in notes) c.notes.add(n.copy())
        return c
    }

    companion object {
        /** One channel per instrument, fixed order. */
        fun defaultChannels(): MutableList<Channel> =
            InstrumentId.values().map { inst ->
                Channel(inst).apply {
                    when (inst) {
                        InstrumentId.KICK -> { volume = 1.0f; drive = 0.35f; reverbSend = 0f }
                        InstrumentId.SNARE -> { volume = 0.8f; reverbSend = 0.25f }
                        InstrumentId.HAT -> { volume = 0.55f; pan = 0.15f; reverbSend = 0.08f }
                        InstrumentId.CLAP -> { volume = 0.7f; pan = -0.1f; reverbSend = 0.3f }
                        InstrumentId.INDUSTRIAL -> { volume = 0.6f; pan = -0.25f; reverbSend = 0.35f; delaySend = 0.15f }
                        InstrumentId.BASS -> { volume = 0.9f; drive = 0.55f; cutoff = 0.55f; reverbSend = 0f }
                        InstrumentId.LEAD -> { volume = 0.62f; drive = 0.3f; cutoff = 0.8f; delaySend = 0.3f; reverbSend = 0.25f; chorusSend = 0.25f }
                        InstrumentId.PAD -> { volume = 0.55f; cutoff = 0.5f; reverbSend = 0.45f; chorusSend = 0.4f }
                        InstrumentId.PLUCK -> { volume = 0.65f; delaySend = 0.4f; reverbSend = 0.3f; chorusSend = 0.2f }
                        InstrumentId.CHOIR -> { volume = 0.6f; cutoff = 0.65f; reverbSend = 0.55f; chorusSend = 0.35f }
                    }
                }
            }.toMutableList()
    }
}

class Pattern(
    var name: String = "Pattern 1",
    var lengthSteps: Int = 16,      // 16 / 32 / 64
    val channels: MutableList<Channel> = Channel.defaultChannels()
) {
    fun channel(instrument: InstrumentId): Channel =
        channels.firstOrNull { it.instrument == instrument } ?: channels[instrument.ordinal]

    fun copy(newName: String = name): Pattern {
        val p = Pattern(newName, lengthSteps, mutableListOf())
        for (c in channels) p.channels.add(c.copy())
        return p
    }

    val lengthBars: Int get() = maxOf(1, (lengthSteps + 15) / 16)
}

data class Block(var patternIndex: Int, var startBar: Int)

enum class VocalPreset(val displayName: String) {
    CLASSIC_HELLEKTRO("Classic Hellektro"),
    MODERN_AGGROTECH("Modern Aggrotech"),
    DARK_WHISPER("Dark Whisper"),
    EBM_SHOUT("EBM Shout"),
    GOTH_CATHEDRAL("Goth Cathedral"),
    FUTUREPOP("Futurepop"),
    EMO_CLEAN("Emo Clean"),
    EMO_METAL_SCREAM("Emo-Metal Scream"),
    ROBOT("Robot Voice"),
    CHOIR("Choir"),
    CLEAN("Clean")
}

class VocalClip(
    var fileName: String,
    var startBar: Int,
    var preset: VocalPreset,
    var volume: Float = 0.9f,
    /** The user's own macro tweaks for this clip; starts at the preset defaults. */
    var params: VocalParams = VocalChain.paramsFor(preset)
)

class VocalParams(
    var cluster: Float = 0.85f,   // pitch-cluster voice level
    var grit: Float = 0.3f,       // parallel saturation
    var metal: Float = 0.15f,     // ring mod + bitcrush
    var space: Float = 0.45f,     // delay + reverb sends
    var monster: Float = 0.25f,   // extra -12 st layer + heavier low cluster
    var words: Float = 0.5f       // dry/clean blend so the words stay understandable
) {
    fun copy(): VocalParams = VocalParams(cluster, grit, metal, space, monster, words)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VocalParams) return false
        return cluster == other.cluster && grit == other.grit && metal == other.metal &&
            space == other.space && monster == other.monster && words == other.words
    }

    override fun hashCode(): Int {
        var r = cluster.hashCode()
        r = 31 * r + grit.hashCode()
        r = 31 * r + metal.hashCode()
        r = 31 * r + space.hashCode()
        r = 31 * r + monster.hashCode()
        r = 31 * r + words.hashCode()
        return r
    }
}

/** A vocal preset the user saved themselves: a base chain plus their macro tweaks. */
class UserVocalPreset(
    var name: String,
    var basePreset: VocalPreset,
    var params: VocalParams
) {
    fun copy(): UserVocalPreset = UserVocalPreset(name, basePreset, params.copy())
}

/**
 * An audio file the user loaded from somewhere else (their own recording, a
 * loop, a stem from another music maker...) placed on the playlist.
 * The audio itself lives in a WAV file next to the project; this is the
 * editable placement: where it starts, trim, looping, pitch, speed,
 * volume/pan, effect sends, and optionally a vocal preset over it.
 */
class AudioClip(
    var fileName: String,
    var displayName: String,
    var startBar: Int = 0,
    /** Extra offset inside the bar, in 16th-note steps (0 = on the bar). */
    var startStepOffset: Double = 0.0,
    /** Trim: play only from trimStartSec to trimEndSec (-1 = to the end). */
    var trimStartSec: Double = 0.0,
    var trimEndSec: Double = -1.0,
    /** How many times the trimmed piece plays (1 = once, 2 = twice...). */
    var loopCount: Int = 1,
    var volume: Float = 0.9f,
    var pan: Float = 0f,
    /** Pitch up/down in semitones, length stays the same (granular shift). */
    var pitchSemitones: Double = 0.0,
    /**
     * Speed: 1 = normal, 2 = twice as fast, 0.5 = half speed.
     * Like tape/vinyl, changing speed changes the pitch too.
     */
    var speed: Double = 1.0,
    /** When true, the clip runs through the vocal preset chain below. */
    var useVocalPreset: Boolean = false,
    var preset: VocalPreset = VocalPreset.CLEAN,
    var params: VocalParams = VocalChain.paramsFor(VocalPreset.CLEAN),
    var delaySend: Float = 0f,
    var reverbSend: Float = 0f,
    var chorusSend: Float = 0f,
    /** Length of the loaded audio in seconds (for display/song length). */
    var durationSec: Double = 0.0
) {
    fun copy(): AudioClip = AudioClip(
        fileName, displayName, startBar, startStepOffset, trimStartSec, trimEndSec,
        loopCount, volume, pan, pitchSemitones, speed, useVocalPreset, preset,
        params.copy(), delaySend, reverbSend, chorusSend, durationSec
    )

    /** Seconds one play-through of the trimmed, speed-adjusted piece lasts. */
    fun playLengthSec(): Double {
        val end = if (trimEndSec > trimStartSec) trimEndSec else durationSec
        val trimmed = maxOf(0.0, end - trimStartSec)
        return trimmed / speed.coerceIn(0.25, 4.0) * loopCount.coerceIn(1, 64)
    }
}

class Project(
    var name: String = "Untitled",
    var bpm: Double = 140.0,
    val patterns: MutableList<Pattern> = mutableListOf(Pattern()),
    val blocks: MutableList<Block> = mutableListOf(),
    val vocalClips: MutableList<VocalClip> = mutableListOf(),
    var masterVolume: Float = 0.9f,
    val userVocalPresets: MutableList<UserVocalPreset> = mutableListOf(),
    /** Audio files loaded from other places, placed on the playlist. */
    val audioClips: MutableList<AudioClip> = mutableListOf(),
    /** Mouth-beatbox takes layered into patterns (mute/solo per take). */
    val beatboxLayers: MutableList<BeatboxLayer> = mutableListOf()
) {
    fun songLengthBars(): Int {
        var end = 0
        for (b in blocks) {
            val bars = if (b.patternIndex in patterns.indices) patterns[b.patternIndex].lengthBars else 1
            end = maxOf(end, b.startBar + bars)
        }
        for (v in vocalClips) end = maxOf(end, v.startBar + 1)
        val barSec = 4.0 * 60.0 / bpm.coerceIn(30.0, 300.0)
        for (clip in audioClips) {
            val clipBars = kotlin.math.ceil(clip.playLengthSec() / barSec).toInt()
            end = maxOf(end, clip.startBar + maxOf(1, clipBars))
        }
        return end
    }
}

// ---------------------------------------------------------------------------
// Built-in editable loops. Every call returns fresh, independent copies so the
// user can edit a loaded loop without touching the library.
// ---------------------------------------------------------------------------

object Loops {

    private class B(val name: String, val len: Int = 16) {
        val p = Pattern(name, len)
        fun n(inst: InstrumentId, step: Double, midi: Int, length: Double = 1.0, vel: Float = 0.9f): B {
            p.channel(inst).notes.add(NoteEvent(step, length, midi, vel)); return this
        }
        /** Notes on each listed step, same pitch. */
        fun steps(inst: InstrumentId, steps: IntArray, midi: Int, length: Double = 1.0, vel: Float = 0.9f): B {
            for (s in steps) n(inst, s.toDouble(), midi, length, vel); return this
        }
        /** One note per step from a pitch list; -1 = rest. */
        fun line(inst: InstrumentId, midis: IntArray, length: Double = 1.0, vel: Float = 0.9f, start: Int = 0): B {
            for (i in midis.indices) if (midis[i] >= 0) n(inst, (start + i).toDouble(), midis[i], length, vel)
            return this
        }
        fun chord(inst: InstrumentId, step: Double, midis: IntArray, length: Double, vel: Float = 0.8f): B {
            for (m in midis) n(inst, step, m, length, vel); return this
        }
        fun build(): Pattern = p
    }

    private val fourFloor = intArrayOf(0, 4, 8, 12)
    private val backBeat = intArrayOf(4, 12)
    private val offBeat = intArrayOf(2, 6, 10, 14)

    fun library(): List<Pattern> = listOf(
        hellektroClub(), ebmStomp(), darkElectro(), futurepop(), gothRock(),
        emoTwinkle(), breakdown(), rollingBassline(), midnightArp(), cathedralPad(),
        industrialPercussion()
    )

    // 140 BPM centre: saturated 4-floor, rolling 16th bass in D minor,
    // tritone-tinged supersaw stabs, pipe hits.
    private fun hellektroClub(): Pattern {
        val b = B("Hellektro Club 140")
        b.steps(InstrumentId.KICK, fourFloor, 36, 1.0, 1.0f)
        b.steps(InstrumentId.CLAP, backBeat, 36, 1.0, 0.85f)
        b.steps(InstrumentId.HAT, offBeat, 42, 1.0, 0.7f)
        b.steps(InstrumentId.HAT, intArrayOf(15), 46, 2.0, 0.5f) // open hat pickup
        // Rolling bass: D D D D ... with octave pops and a tritone jab (Ab).
        b.line(InstrumentId.BASS, intArrayOf(38, 38, 38, 50, 38, 38, 38, 50, 38, 38, 41, 38, 44, 38, 50, 38), 0.9, 0.95f)
        b.n(InstrumentId.LEAD, 0.0, 74, 3.0, 0.8f).n(InstrumentId.LEAD, 6.0, 73, 2.0, 0.75f)
            .n(InstrumentId.LEAD, 8.0, 74, 3.0, 0.8f).n(InstrumentId.LEAD, 14.0, 68, 2.0, 0.8f)
        b.n(InstrumentId.INDUSTRIAL, 7.0, 50, 1.0, 0.6f).n(InstrumentId.INDUSTRIAL, 15.0, 45, 1.0, 0.55f)
        return b.build()
    }

    // Rigid sequenced root/octave bass, dry kick, clap 2&4, metallic perc.
    private fun ebmStomp(): Pattern {
        val b = B("EBM Stomp 124")
        b.steps(InstrumentId.KICK, fourFloor, 36, 1.0, 0.95f)
        b.steps(InstrumentId.SNARE, backBeat, 36, 1.0, 0.8f)
        b.steps(InstrumentId.HAT, intArrayOf(0, 2, 4, 6, 8, 10, 12, 14), 42, 1.0, 0.45f)
        b.line(InstrumentId.BASS, intArrayOf(33, 45, 33, 45, 33, 45, 33, 48, 33, 45, 33, 45, 36, 45, 40, 45), 0.85, 0.95f)
        b.n(InstrumentId.INDUSTRIAL, 3.0, 57, 1.0, 0.45f).n(InstrumentId.INDUSTRIAL, 11.0, 57, 1.0, 0.45f)
        b.chord(InstrumentId.PAD, 0.0, intArrayOf(57, 60, 64), 16.0, 0.5f)
        return b.build()
    }

    // Dry kick, long-reverb snare, minor bass arp, icy pad, pitched choir.
    private fun darkElectro(): Pattern {
        val b = B("Dark Electro 128", 32)
        for (bar in 0..1) {
            val o = bar * 16
            b.steps(InstrumentId.KICK, intArrayOf(o, o + 8, o + 10), 36, 1.0, 0.9f)
            b.steps(InstrumentId.SNARE, intArrayOf(o + 4, o + 12), 36, 1.0, 0.85f)
            b.steps(InstrumentId.HAT, intArrayOf(o + 2, o + 6, o + 14), 42, 1.0, 0.5f)
        }
        b.line(InstrumentId.BASS, intArrayOf(38, -1, 38, 50, -1, 38, -1, 41, 38, -1, 38, 50, -1, 44, 41, -1), 0.9, 0.9f)
        b.line(InstrumentId.BASS, intArrayOf(36, -1, 36, 48, -1, 36, -1, 39, 36, -1, 36, 48, -1, 43, 39, -1), 0.9, 0.9f, start = 16)
        b.chord(InstrumentId.PAD, 0.0, intArrayOf(62, 65, 69), 32.0, 0.55f)
        b.chord(InstrumentId.CHOIR, 16.0, intArrayOf(50, 53, 57), 16.0, 0.55f)
        b.n(InstrumentId.INDUSTRIAL, 15.0, 62, 1.0, 0.5f).n(InstrumentId.INDUSTRIAL, 31.0, 58, 1.0, 0.5f)
        return b.build()
    }

    // Clean kick, rolling bass, i-VI-III-VII pads (Am F C G), supersaw arp.
    private fun futurepop(): Pattern {
        val b = B("Futurepop 132", 64)
        val roots = intArrayOf(33, 29, 36, 31)                 // A F C G (bass)
        val chords = arrayOf(
            intArrayOf(57, 60, 64), intArrayOf(53, 57, 60),
            intArrayOf(60, 64, 67), intArrayOf(55, 59, 62))
        for (bar in 0..3) {
            val o = bar * 16
            b.steps(InstrumentId.KICK, intArrayOf(o, o + 4, o + 8, o + 12), 36, 1.0, 0.9f)
            b.steps(InstrumentId.CLAP, intArrayOf(o + 4, o + 12), 36, 1.0, 0.7f)
            b.steps(InstrumentId.HAT, intArrayOf(o + 2, o + 6, o + 10, o + 14), 42, 1.0, 0.55f)
            for (s in 0..15) b.n(InstrumentId.BASS, (o + s).toDouble(),
                roots[bar] + if (s % 4 == 3) 12 else 0, 0.9, 0.85f)
            b.chord(InstrumentId.PAD, o.toDouble(), chords[bar], 16.0, 0.6f)
            val arp = chords[bar]
            for (s in 0..7) b.n(InstrumentId.LEAD, (o + s * 2).toDouble(),
                arp[s % 3] + 12, 1.8, 0.6f)
        }
        return b.build()
    }

    // Chorused pluck arpeggio over a melodic bass, tribal-ish toms via pipe.
    private fun gothRock(): Pattern {
        val b = B("Goth Rock 110", 32)
        for (bar in 0..1) {
            val o = bar * 16
            b.steps(InstrumentId.KICK, intArrayOf(o, o + 8), 36, 1.0, 0.9f)
            b.steps(InstrumentId.SNARE, intArrayOf(o + 4, o + 12), 36, 1.0, 0.8f)
            b.steps(InstrumentId.HAT, intArrayOf(o, o + 2, o + 4, o + 6, o + 8, o + 10, o + 12, o + 14), 42, 1.0, 0.4f)
        }
        // Em - C arpeggio, twinkly but dark.
        b.line(InstrumentId.PLUCK, intArrayOf(64, 71, 67, 71, 64, 71, 67, 74, 64, 71, 67, 71, 76, 74, 71, 67), 1.5, 0.75f)
        b.line(InstrumentId.PLUCK, intArrayOf(60, 67, 64, 67, 60, 67, 64, 71, 60, 67, 64, 67, 72, 71, 67, 64), 1.5, 0.75f, start = 16)
        b.n(InstrumentId.BASS, 0.0, 40, 7.0, 0.9f).n(InstrumentId.BASS, 8.0, 47, 7.0, 0.85f)
            .n(InstrumentId.BASS, 16.0, 36, 7.0, 0.9f).n(InstrumentId.BASS, 24.0, 43, 7.0, 0.85f)
        b.chord(InstrumentId.PAD, 0.0, intArrayOf(52, 55, 59), 32.0, 0.45f)
        return b.build()
    }

    // Maj7/add9 twinkle arp, quiet/loud feel, dotted-delay pluck.
    private fun emoTwinkle(): Pattern {
        val b = B("Emo Twinkle 120", 32)
        b.steps(InstrumentId.KICK, intArrayOf(0, 8, 16, 24), 36, 1.0, 0.75f)
        b.steps(InstrumentId.SNARE, intArrayOf(4, 12, 20, 28), 36, 1.0, 0.7f)
        b.steps(InstrumentId.HAT, intArrayOf(2, 6, 10, 14, 18, 22, 26, 30), 42, 1.0, 0.4f)
        // Cmaj7 -> Am9 voicings picked one note at a time.
        b.line(InstrumentId.PLUCK, intArrayOf(72, 76, 71, 79, 76, 71, 72, 76, 69, 76, 71, 79, 76, 71, 69, -1), 1.8, 0.8f)
        b.line(InstrumentId.PLUCK, intArrayOf(69, 72, 76, 83, 76, 72, 69, 72, 65, 72, 76, 81, 76, 72, 69, -1), 1.8, 0.8f, start = 16)
        b.n(InstrumentId.BASS, 0.0, 36, 15.0, 0.8f).n(InstrumentId.BASS, 16.0, 33, 15.0, 0.8f)
        b.chord(InstrumentId.PAD, 0.0, intArrayOf(60, 64, 71), 16.0, 0.4f)
        b.chord(InstrumentId.PAD, 16.0, intArrayOf(57, 60, 71), 16.0, 0.4f)
        return b.build()
    }

    // Palm-mute style 3-3-2 chugs, kick locked to chugs, choir stab.
    private fun breakdown(): Pattern {
        val b = B("Breakdown 160")
        val chugs = intArrayOf(0, 1, 2, 4, 5, 6, 8, 9, 11, 12, 13, 14)
        b.steps(InstrumentId.KICK, chugs, 36, 1.0, 1.0f)
        b.steps(InstrumentId.BASS, chugs, 31, 0.8, 1.0f)   // low G chug
        b.steps(InstrumentId.SNARE, intArrayOf(8), 36, 1.0, 0.95f)
        b.n(InstrumentId.BASS, 15.0, 37, 0.8, 0.9f)         // tritone pickup
        b.chord(InstrumentId.CHOIR, 0.0, intArrayOf(55, 58, 62), 4.0, 0.6f)
        b.n(InstrumentId.INDUSTRIAL, 8.0, 43, 1.0, 0.7f)
        b.steps(InstrumentId.HAT, intArrayOf(0, 8), 46, 3.0, 0.6f)
        return b.build()
    }

    private fun rollingBassline(): Pattern {
        val b = B("Rolling Bassline")
        b.line(InstrumentId.BASS, intArrayOf(36, 36, 48, 36, 36, 36, 48, 39, 36, 36, 48, 36, 41, 39, 36, 34), 0.9, 0.95f)
        return b.build()
    }

    private fun midnightArp(): Pattern {
        val b = B("Midnight Arp")
        b.line(InstrumentId.LEAD, intArrayOf(62, 65, 69, 74, 69, 65, 62, 65, 60, 65, 69, 74, 77, 74, 69, 65), 0.9, 0.7f)
        b.line(InstrumentId.PLUCK, intArrayOf(74, -1, -1, 77, -1, -1, 74, -1, -1, 72, -1, -1, 69, -1, -1, -1), 1.5, 0.6f)
        return b.build()
    }

    private fun cathedralPad(): Pattern {
        val b = B("Cathedral Pad", 32)
        b.chord(InstrumentId.PAD, 0.0, intArrayOf(50, 53, 57, 62), 32.0, 0.6f)
        b.chord(InstrumentId.CHOIR, 0.0, intArrayOf(57, 62, 65), 16.0, 0.6f)
        b.chord(InstrumentId.CHOIR, 16.0, intArrayOf(55, 58, 62), 16.0, 0.6f)
        b.n(InstrumentId.BASS, 0.0, 38, 31.0, 0.7f)
        return b.build()
    }

    private fun industrialPercussion(): Pattern {
        val b = B("Industrial Percussion")
        b.steps(InstrumentId.KICK, intArrayOf(0, 8, 11), 36, 1.0, 0.95f)
        b.steps(InstrumentId.INDUSTRIAL, intArrayOf(2, 7, 10, 14), 50, 1.0, 0.7f)
        b.n(InstrumentId.INDUSTRIAL, 5.0, 57, 1.0, 0.55f).n(InstrumentId.INDUSTRIAL, 13.0, 45, 1.0, 0.6f)
        b.steps(InstrumentId.CLAP, intArrayOf(4, 12), 36, 1.0, 0.8f)
        b.steps(InstrumentId.HAT, intArrayOf(0, 3, 6, 8, 11, 14), 42, 1.0, 0.5f)
        return b.build()
    }
}

object DemoProject {
    /** Starter song: 8 bars at 140 BPM built from the loop library. */
    fun create(): Project {
        val lib = Loops.library()
        val hellektro = lib[0].copy("Hellektro Club 140")
        val dark = lib[2].copy("Dark Electro 128")       // 32 steps = 2 bars
        val perc = lib[10].copy("Industrial Percussion")
        val p = Project(
            name = "DarkToneDAW Demo",
            bpm = 140.0,
            patterns = mutableListOf(hellektro, dark, perc),
            blocks = mutableListOf(
                Block(0, 0), Block(0, 1), Block(0, 2), Block(0, 3), // bars 0-3
                Block(1, 4),                                          // bars 4-5 (2-bar pattern)
                Block(2, 6), Block(0, 7)                              // bars 6-7
            ),
            vocalClips = mutableListOf()
        )
        return p
    }
}
