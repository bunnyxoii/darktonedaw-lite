package com.bunny.cryptwave.engine

/**
 * StaticBlack DAW data model. Pure Kotlin, no Android imports.
 * All loops/patterns here are composed by us in code (clean-room).
 * Steps are 16th notes: 16 steps = 1 bar of 4/4.
 */

enum class InstrumentCategory(val displayName: String) {
    HELLEKTRO("Dark Industrial / Hellektro"),
    DRUMS("Drums"), BASS("Bass"), LEADS("Leads"), PADS("Pads"),
    PLUCKS("Plucks and Arps"), GUITAR("Guitar-ish (synth)"),
    FX("FX and Atmosphere"), KEYS("Keys")
}

enum class InstrumentId(val displayName: String, val category: InstrumentCategory) {
    // Original ten (names/order kept so old projects load exactly).
    KICK("Club Kick", InstrumentCategory.DRUMS),
    SNARE("Dark Snare", InstrumentCategory.DRUMS),
    HAT("Metal Hat", InstrumentCategory.DRUMS),
    CLAP("Industrial Clap", InstrumentCategory.DRUMS),
    INDUSTRIAL("Pipe Hit", InstrumentCategory.DRUMS),
    BASS("Hellektro Bass", InstrumentCategory.BASS),
    LEAD("Supersaw Lead", InstrumentCategory.LEADS),
    PAD("Dark Pad", InstrumentCategory.PADS),
    PLUCK("Goth Pluck", InstrumentCategory.PLUCKS),
    CHOIR("Dark Choir", InstrumentCategory.PADS),
    // Drums
    EBM_KICK("EBM Kick", InstrumentCategory.DRUMS),
    GABBER_KICK("Gabber Kick", InstrumentCategory.DRUMS),
    INDUSTRIAL_KICK("Industrial Kick", InstrumentCategory.DRUMS),
    STEEL_SNARE("Steel Snare", InstrumentCategory.DRUMS),
    SNAP_CLAP("Snap Clap", InstrumentCategory.DRUMS),
    OPEN_HAT("Open Hat", InstrumentCategory.DRUMS),
    TICK_HAT("Tick Hat", InstrumentCategory.DRUMS),
    RIDE("Ride Cymbal", InstrumentCategory.DRUMS),
    CRASH("Crash Cymbal", InstrumentCategory.DRUMS),
    LOW_TOM("Low Tom", InstrumentCategory.DRUMS),
    HIGH_TOM("High Tom", InstrumentCategory.DRUMS),
    ANVIL("Anvil Hit", InstrumentCategory.DRUMS),
    CHAIN("Chain Rattle", InstrumentCategory.DRUMS),
    NOISE_SWEEP("Noise Sweep", InstrumentCategory.DRUMS),
    RIM("Rim Click", InstrumentCategory.DRUMS),
    SHAKER("Shaker", InstrumentCategory.DRUMS),
    // Bass
    EBM_BASS("EBM Rolling Bass", InstrumentCategory.BASS),
    ACID_BASS("Acid Bass", InstrumentCategory.BASS),
    REESE_BASS("Reese Bass", InstrumentCategory.BASS),
    SUB_BASS("Sub Bass", InstrumentCategory.BASS),
    DIST_SAW_BASS("Distorted Saw Bass", InstrumentCategory.BASS),
    FM_GROWL("FM Growl Bass", InstrumentCategory.BASS),
    PLUCK_BASS("Pluck Bass", InstrumentCategory.BASS),
    // Leads
    TRANCE_LEAD("Trance Lead", InstrumentCategory.LEADS),
    HARSH_LEAD("Harsh Lead", InstrumentCategory.LEADS),
    SQUARE_LEAD("Square Lead", InstrumentCategory.LEADS),
    PWM_LEAD("PWM Lead", InstrumentCategory.LEADS),
    SYNC_LEAD("Sync Lead", InstrumentCategory.LEADS),
    WHISTLE("Whistle Lead", InstrumentCategory.LEADS),
    // Pads
    CATHEDRAL_CHOIR("Cathedral Choir", InstrumentCategory.PADS),
    STRINGS("Dark Strings", InstrumentCategory.PADS),
    HORROR_CLUSTER("Horror Cluster", InstrumentCategory.PADS),
    GLASS_PAD("Glass Pad", InstrumentCategory.PADS),
    // Plucks / arps
    BELL("Dark Bell", InstrumentCategory.PLUCKS),
    MUSIC_BOX("Music Box", InstrumentCategory.PLUCKS),
    KALIMBA("Kalimba-ish", InstrumentCategory.PLUCKS),
    HARP("Harp Pluck", InstrumentCategory.PLUCKS),
    // Guitar-ish (honestly synth, no guitar samples)
    POWER_CHORD("Power Chord Synth", InstrumentCategory.GUITAR),
    PALM_MUTE("Palm Mute Chug Synth", InstrumentCategory.GUITAR),
    CLEAN_PICKED("Clean Picked Synth", InstrumentCategory.GUITAR),
    // FX / atmosphere
    RISER("Riser", InstrumentCategory.FX),
    DOWNLIFTER("Downlifter", InstrumentCategory.FX),
    IMPACT("Impact Hit", InstrumentCategory.FX),
    REVERSE_CYMBAL("Reverse Cymbal", InstrumentCategory.FX),
    DRONE("Dark Drone", InstrumentCategory.FX),
    WIND("Wind", InstrumentCategory.FX),
    HEARTBEAT("Heartbeat", InstrumentCategory.FX),
    SIREN("Siren", InstrumentCategory.FX),
    // Keys
    DARK_PIANO("Dark Piano-ish", InstrumentCategory.KEYS),
    HARPSICHORD("Harpsichord-ish", InstrumentCategory.KEYS),
    CHURCH_ORGAN("Church Organ", InstrumentCategory.KEYS),
    DRAWBAR_ORGAN("Drawbar Organ", InstrumentCategory.KEYS),
    RHODES("Rhodes-ish Keys", InstrumentCategory.KEYS),
    // Dark Industrial / Hellektro: pre-shaped, THAT sound from the start.
    HK_ROLLING_BASS("Hellektro Rolling Bass", InstrumentCategory.HELLEKTRO),
    HK_STOMP_BASS("Hellektro Stomping Bass", InstrumentCategory.HELLEKTRO),
    HK_ACID_BASS("Acid Hellektro Bass", InstrumentCategory.HELLEKTRO),
    HK_MONSTER_BASS("Monster Hellektro Bass", InstrumentCategory.HELLEKTRO),
    HK_TERROR_BASS("Terror EBM Bass", InstrumentCategory.HELLEKTRO),
    HK_SUB_DROP("Sub Drop", InstrumentCategory.HELLEKTRO),
    HK_AGGRO_LEAD("Aggrotech Lead", InstrumentCategory.HELLEKTRO),
    HK_FUTUREPOP_LEAD("Futurepop Lead", InstrumentCategory.HELLEKTRO),
    HK_DARK_ARP("Dark Electro Arp", InstrumentCategory.HELLEKTRO),
    HK_GATED_SYNTH("Gated Synth", InstrumentCategory.HELLEKTRO),
    HK_DARK_SUPERSAW("Dark Supersaw", InstrumentCategory.HELLEKTRO),
    HK_FM_TERROR("FM Terror", InstrumentCategory.HELLEKTRO),
    HK_BITCRUSH_LEAD("Bitcrush Lead", InstrumentCategory.HELLEKTRO),
    HK_RING_CLANG("Ring-Mod Clang", InstrumentCategory.HELLEKTRO),
    HK_NOISE_STAB("Harsh Noise Stab", InstrumentCategory.HELLEKTRO),
    HK_DIST_CHOIR("Distorted Choir", InstrumentCategory.HELLEKTRO),
    HK_HORROR_PAD("Horror Pad", InstrumentCategory.HELLEKTRO),
    HK_SIREN_SYNTH("Siren Synth", InstrumentCategory.HELLEKTRO),
    HK_KICK("Industrial Hellektro Kick", InstrumentCategory.HELLEKTRO),
    HK_SNARE("Industrial Snare", InstrumentCategory.HELLEKTRO),
    HK_HAT("Industrial Hat", InstrumentCategory.HELLEKTRO),
    HK_CLAP("Industrial Clap Hit", InstrumentCategory.HELLEKTRO),
    HK_METAL_PERC("Metal Percussion", InstrumentCategory.HELLEKTRO),
    HK_CHAIN_HIT("Chain Hit", InstrumentCategory.HELLEKTRO),
    HK_ANVIL_HIT("Anvil Hit Dark", InstrumentCategory.HELLEKTRO),
    HK_TOM("Industrial Tom", InstrumentCategory.HELLEKTRO),
    HK_CRASH("Industrial Crash", InstrumentCategory.HELLEKTRO),
    HK_RIDE("Industrial Ride", InstrumentCategory.HELLEKTRO),
    // V3.3 paid-edition dedicated sounds (appended; old projects load exactly).
    CATHEDRAL_SCREAM_LEAD("Cathedral Scream Lead", InstrumentCategory.HELLEKTRO),
    FACTORY_BASS("Factory Bass", InstrumentCategory.HELLEKTRO),
    STEAM_HISS("Steam Hiss", InstrumentCategory.HELLEKTRO),
    COMB_CLANG("Comb Clang", InstrumentCategory.HELLEKTRO),
    RUST_DRONE("Rust Drone", InstrumentCategory.HELLEKTRO),
    TERROR_CHOIR("Terror Choir", InstrumentCategory.HELLEKTRO),
    CLUB_STAB("Club Stab", InstrumentCategory.HELLEKTRO),
    SUB_PULSE("Sub Pulse", InstrumentCategory.HELLEKTRO),
    FUNERAL_ORGAN("Funeral Organ", InstrumentCategory.HELLEKTRO),
    WIDOW_STRINGS("Widow Strings", InstrumentCategory.HELLEKTRO),
    CRYPT_BELL("Crypt Bell", InstrumentCategory.HELLEKTRO),
    MOONLIT_PIANO("Moonlit Piano", InstrumentCategory.HELLEKTRO),
    FACTORY_KICK("Factory Kick", InstrumentCategory.HELLEKTRO),
    FACTORY_SNARE("Factory Snare", InstrumentCategory.HELLEKTRO),
    SHEET_METAL("Sheet Metal", InstrumentCategory.HELLEKTRO),
    STEAM_HAT("Steam Hat", InstrumentCategory.HELLEKTRO),
    BREAKDOWN_CHUG("Breakdown Chug", InstrumentCategory.HELLEKTRO),
    TWINKLE_LEAD("Twinkle Lead", InstrumentCategory.HELLEKTRO);

    val isDrum: Boolean
        get() = category == InstrumentCategory.DRUMS || this in HELLEKTRO_DRUMS

    val isBassLike: Boolean
        get() = category == InstrumentCategory.BASS || this in HELLEKTRO_BASSES

    /** Sensible default note when the user taps a step / key for this instrument. */
    val defaultMidi: Int
        get() = when {
            isDrum -> 36
            isBassLike -> 38
            category == InstrumentCategory.HELLEKTRO -> 57
            category == InstrumentCategory.BASS -> 38
            category == InstrumentCategory.LEADS -> 62
            category == InstrumentCategory.PADS -> 57
            category == InstrumentCategory.PLUCKS -> 64
            category == InstrumentCategory.GUITAR -> 45
            category == InstrumentCategory.FX -> 48
            else -> 60
        }

    val defaultLengthSteps: Double
        get() = when (this) {
            LEAD, TRANCE_LEAD, HARSH_LEAD -> 2.0
            PAD, CHOIR, CATHEDRAL_CHOIR, STRINGS, HORROR_CLUSTER, GLASS_PAD,
            HK_DIST_CHOIR, HK_HORROR_PAD, HK_DARK_SUPERSAW,
            RUST_DRONE, TERROR_CHOIR, FUNERAL_ORGAN, WIDOW_STRINGS,
            DRONE, WIND, RISER, DOWNLIFTER, REVERSE_CYMBAL, NOISE_SWEEP -> 16.0
            else -> if (category == InstrumentCategory.PADS) 16.0 else 1.0
        }

    companion object {
        /** The ten channels a fresh pattern starts with. */
        val CORE: List<InstrumentId> =
            listOf(KICK, SNARE, HAT, CLAP, INDUSTRIAL, BASS, LEAD, PAD, PLUCK, CHOIR)

        val HELLEKTRO_DRUMS: Set<InstrumentId> = setOf(
            HK_KICK, HK_SNARE, HK_HAT, HK_CLAP, HK_METAL_PERC, HK_CHAIN_HIT,
            HK_ANVIL_HIT, HK_TOM, HK_CRASH, HK_RIDE,
            FACTORY_KICK, FACTORY_SNARE, SHEET_METAL, STEAM_HAT, STEAM_HISS
        )
        val HELLEKTRO_BASSES: Set<InstrumentId> = setOf(
            HK_ROLLING_BASS, HK_STOMP_BASS, HK_ACID_BASS, HK_MONSTER_BASS,
            HK_TERROR_BASS, HK_SUB_DROP, FACTORY_BASS, SUB_PULSE
        )
    }
}

/**
 * Rows are UNCAPPED (Bunny, Dec 16 2026): add/duplicate/remove as many
 * channel rows as you want — there is no user-facing limit anywhere.
 * This bound exists ONLY so a corrupt or hostile project file cannot
 * make the loader build an absurd number of rows and run the phone out
 * of memory. It is applied on load only, never to adding rows in the app.
 */
const val LOAD_SAFETY_MAX_CHANNELS = 10000

enum class DistortionType(val displayName: String) {
    GRIT("Grit"), CRUNCH("Crunch"), FUZZ("Fuzz"), BITCRUSH("Bitcrush"),
    WAVEFOLD("Wavefold"), TUBE("Tube Warmth"), HARSH_CLIP("Harsh Clip")
}

/**
 * Per-channel sound shaping (Shape Sound pop-up). Every default is neutral,
 * so a channel nobody shaped sounds exactly like it did before V3.
 * Volume/pan/drive/cutoff/sends live on [Channel] itself; this holds the rest.
 */
class SoundShape(
    var distortion: Float = 0f,                 // 0..1 amount
    var distortionType: DistortionType = DistortionType.GRIT,
    var pitchSemitones: Double = 0.0,           // -24..24
    var fineCents: Double = 0.0,                // -100..100
    var octave: Int = 0,                        // -2..2
    var tone: Float = 0f,                       // -1 dark .. +1 bright (0 = original)
    var resonance: Float = 0.25f,               // 0..1 (0.25 = original filter Q)
    var attackScale: Float = 1f,                // 0.1..6 (1 = original)
    var lengthScale: Float = 1f,                // 0.08..5 decay/length (1 = original)
    var warmth: Float = 0f,                     // 0..1 low warmth
    var glide: Float = 0f,                      // 0..1 portamento (melodic)
    var detuneWidth: Float = 1f,                // 0..2.5 spread (supersaw/pad/choir)
    var sidechain: Float = 0.68f,               // 0..1 kick duck amount (bass)
    var sustain: Float = -1f,                   // -1 = instrument's own, else 0..1
    var lfoAmount: Float = 0f,                  // 0..1 wobble/tremolo depth
    var lfoRate: Float = 0.35f,                 // 0..1 -> 0.2..12 Hz
    var gateAmount: Float = 0f,                 // 0..1 trance gate depth
    var stutterAmount: Float = 0f               // 0..1 beat-repeat stutter
) {
    fun copy(): SoundShape = SoundShape(
        distortion, distortionType, pitchSemitones, fineCents, octave, tone,
        resonance, attackScale, lengthScale, warmth, glide, detuneWidth, sidechain,
        sustain, lfoAmount, lfoRate, gateAmount, stutterAmount
    )

    fun isNeutral(): Boolean =
        distortion == 0f && pitchSemitones == 0.0 && fineCents == 0.0 && octave == 0 &&
            tone == 0f && resonance == 0.25f && attackScale == 1f && lengthScale == 1f &&
            warmth == 0f && glide == 0f && detuneWidth == 1f && sidechain == 0.68f

    /** Total pitch offset in semitones (finite even if corrupt). */
    fun pitchOffset(): Double {
        val p = if (pitchSemitones.isFinite()) pitchSemitones else 0.0
        val f = if (fineCents.isFinite()) fineCents else 0.0
        return (p + octave.coerceIn(-2, 2) * 12.0 + f / 100.0).coerceIn(-48.0, 48.0)
    }

    /** Copy with every knob finite and in its slider range. */
    fun sanitized(): SoundShape {
        fun f(v: Float, lo: Float, hi: Float, dflt: Float) =
            if (v.isFinite()) v.coerceIn(lo, hi) else dflt
        fun d(v: Double, lo: Double, hi: Double, dflt: Double) =
            if (v.isFinite()) v.coerceIn(lo, hi) else dflt
        return SoundShape(
            distortion = f(distortion, 0f, 1f, 0f),
            distortionType = distortionType,
            pitchSemitones = d(pitchSemitones, -24.0, 24.0, 0.0),
            fineCents = d(fineCents, -100.0, 100.0, 0.0),
            octave = octave.coerceIn(-2, 2),
            tone = f(tone, -1f, 1f, 0f),
            resonance = f(resonance, 0f, 1f, 0.25f),
            attackScale = f(attackScale, 0.05f, 8f, 1f),
            lengthScale = f(lengthScale, 0.05f, 6f, 1f),
            warmth = f(warmth, 0f, 1f, 0f),
            glide = f(glide, 0f, 1f, 0f),
            detuneWidth = f(detuneWidth, 0f, 2.5f, 1f),
            sidechain = f(sidechain, 0f, 1f, 0.68f),
            sustain = if (sustain.isFinite()) sustain.coerceIn(-1f, 1f) else -1f,
            lfoAmount = f(lfoAmount, 0f, 1f, 0f),
            lfoRate = f(lfoRate, 0f, 1f, 0.35f),
            gateAmount = f(gateAmount, 0f, 1f, 0f),
            stutterAmount = f(stutterAmount, 0f, 1f, 0f)
        )
    }
}

/** A sound the user saved themselves ("My Sounds"), reusable across songs. */
class UserSoundPreset(
    var name: String,
    var instrument: InstrumentId,
    var shape: SoundShape,
    var drive: Float = 0.25f,
    var cutoff: Float = 0.75f,
    var delaySend: Float = 0f,
    var reverbSend: Float = 0.12f,
    var chorusSend: Float = 0f
) {
    fun copy(): UserSoundPreset = UserSoundPreset(
        name, instrument, shape.copy(), drive, cutoff, delaySend, reverbSend, chorusSend
    )

    fun applyTo(channel: Channel) {
        channel.instrument = instrument
        channel.shape = shape.copy()
        channel.drive = drive; channel.cutoff = cutoff
        channel.delaySend = delaySend; channel.reverbSend = reverbSend
        channel.chorusSend = chorusSend
    }

    companion object {
        fun fromChannel(name: String, channel: Channel): UserSoundPreset = UserSoundPreset(
            name, channel.instrument, channel.shape.copy(), channel.drive, channel.cutoff,
            channel.delaySend, channel.reverbSend, channel.chorusSend
        )
    }
}

/** Built-in starting-point sound presets, per instrument. Ours, in code. */
object SoundPresets {
    fun forInstrument(inst: InstrumentId): List<UserSoundPreset> {
        fun preset(name: String, drive: Float, cutoff: Float, block: SoundShape.() -> Unit) =
            UserSoundPreset(name, inst, SoundShape().apply(block), drive, cutoff,
                delaySend = 0f, reverbSend = 0.12f, chorusSend = 0f)
        return when (inst.category) {
            InstrumentCategory.HELLEKTRO -> listOf(
                preset("As Designed", 0.6f, 0.6f) {
                    distortion = 0.55f; distortionType = DistortionType.CRUNCH
                    sidechain = 0.8f
                },
                preset("Cleaner", 0.3f, 0.7f) {
                    distortion = 0.2f; distortionType = DistortionType.GRIT
                },
                preset("Monster", 0.85f, 0.45f) {
                    distortion = 0.85f; distortionType = DistortionType.FUZZ
                    pitchSemitones = -12.0; tone = -0.2f; sidechain = 0.9f
                },
                preset("Torn Digital", 0.5f, 0.65f) {
                    distortion = 0.75f; distortionType = DistortionType.BITCRUSH
                }
            )
            InstrumentCategory.DRUMS -> listOf(
                preset("Punch", 0.35f, 0.8f) { lengthScale = 0.8f; tone = 0.15f },
                preset("Boom", 0.3f, 0.55f) { lengthScale = 1.8f; tone = -0.3f; pitchSemitones = -2.0 },
                preset("Industrial", 0.6f, 0.7f) {
                    distortion = 0.55f; distortionType = DistortionType.CRUNCH; tone = 0.2f
                },
                preset("Crushed", 0.4f, 0.6f) {
                    distortion = 0.7f; distortionType = DistortionType.BITCRUSH
                }
            )
            InstrumentCategory.BASS -> listOf(
                preset("Clean", 0.15f, 0.6f) { sidechain = 0.68f },
                preset("Gritty", 0.65f, 0.55f) {
                    distortion = 0.45f; distortionType = DistortionType.GRIT; warmth = 0.3f
                },
                preset("Monster", 0.85f, 0.45f) {
                    distortion = 0.8f; distortionType = DistortionType.FUZZ
                    pitchSemitones = -12.0; tone = -0.2f; sidechain = 0.85f
                },
                preset("Acid Squelch", 0.5f, 0.85f) { resonance = 0.95f; glide = 0.35f }
            )
            InstrumentCategory.LEADS -> listOf(
                preset("Clean", 0.2f, 0.8f) { },
                preset("Wide", 0.3f, 0.85f) { detuneWidth = 2.0f; tone = 0.2f },
                preset("Harsh", 0.7f, 0.7f) {
                    distortion = 0.6f; distortionType = DistortionType.CRUNCH
                },
                preset("Glide", 0.3f, 0.75f) { glide = 0.6f }
            )
            InstrumentCategory.PADS -> listOf(
                preset("Dark", 0.15f, 0.4f) { tone = -0.35f; attackScale = 1.6f },
                preset("Cathedral", 0.1f, 0.6f) { lengthScale = 1.8f; detuneWidth = 1.4f },
                preset("Horror", 0.4f, 0.5f) {
                    distortion = 0.35f; distortionType = DistortionType.GRIT
                    detuneWidth = 2.2f; pitchSemitones = -5.0
                }
            )
            InstrumentCategory.PLUCKS -> listOf(
                preset("Clean", 0.15f, 0.8f) { },
                preset("Echo Dark", 0.25f, 0.55f) { tone = -0.25f; lengthScale = 1.5f },
                preset("Crushed", 0.35f, 0.65f) {
                    distortion = 0.55f; distortionType = DistortionType.BITCRUSH
                }
            )
            InstrumentCategory.GUITAR -> listOf(
                preset("Clean", 0.15f, 0.75f) { },
                preset("Crunch", 0.6f, 0.65f) {
                    distortion = 0.5f; distortionType = DistortionType.CRUNCH
                },
                preset("Doom", 0.85f, 0.45f) {
                    distortion = 0.8f; distortionType = DistortionType.FUZZ
                    pitchSemitones = -12.0; tone = -0.3f
                }
            )
            InstrumentCategory.FX -> listOf(
                preset("Plain", 0.15f, 0.7f) { },
                preset("Huge", 0.4f, 0.6f) { lengthScale = 2.0f; tone = -0.2f },
                preset("Torn", 0.6f, 0.65f) {
                    distortion = 0.65f; distortionType = DistortionType.FUZZ
                }
            )
            InstrumentCategory.KEYS -> listOf(
                preset("Clean", 0.1f, 0.75f) { },
                preset("Dark Room", 0.2f, 0.5f) { tone = -0.3f; warmth = 0.4f },
                preset("Old Tape", 0.35f, 0.55f) {
                    distortion = 0.3f; distortionType = DistortionType.GRIT
                    fineCents = -18.0; warmth = 0.5f
                }
            )
        }
    }
}

/** How a Held Tone's pitch moves while it sustains (Dec 17). */
enum class HeldBendShape(val displayName: String, val plain: String) {
    GLIDE("Glide", "smoothly slides to the end pitch and stays there"),
    STRAIGHT("Straight", "moves in a straight line to the end pitch"),
    RISE_FALL("Rise and fall", "bends away and comes back by the end"),
    FALL_RISE("Fall and rise", "dips the other way first, then comes back"),
    WOBBLE("Wobble", "waves up and down around the pitch, siren-like")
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
    var layerId: Int = 0,
    // ---- Per-block adjustments (this hit only; defaults = channel settings) ----
    /** Pitch offset for this block only, in semitones. */
    var blockPitch: Double = 0.0,
    /** Tone offset for this block only, -1 dark .. +1 bright, added to channel tone. */
    var blockTone: Float = 0f,
    /** Distortion amount for this block only; -1 = use the channel's amount. */
    var blockDistortion: Float = -1f,
    /** Length/gate multiplier for this block only (1 = normal). */
    var blockLength: Double = 1.0,
    /** Pan offset for this block only, added to channel pan. */
    var blockPan: Float = 0f,
    /** Distortion kind for this block only; null = use the channel's kind. */
    var blockDistortionType: DistortionType? = null,
    // ---- Held Tone / Long Tone (Bunny, Dec 17 2026) ----
    /**
     * Held Tone: this block sustains ONE constant sound across
     * [lengthSteps] blocks — no retrigger per block — while its
     * pitch bends by [heldBendSemitones] in [heldBendShape].
     * Industrial / witch house drones, sirens, detuned holds.
     */
    var heldTone: Boolean = false,
    /** Bend amount in semitones (-24..+24; end pitch = midi + this). */
    var heldBendSemitones: Double = 0.0,
    var heldBendShape: HeldBendShape = HeldBendShape.GLIDE,
    /** Fade in / out of the held sound, seconds. */
    var heldFadeInSec: Double = 0.05,
    var heldFadeOutSec: Double = 0.25
) {
    fun hasBlockAdjustments(): Boolean =
        blockPitch != 0.0 || blockTone != 0f || blockDistortion >= 0f ||
            blockLength != 1.0 || blockPan != 0f || blockDistortionType != null ||
            heldTone

    fun clearBlockAdjustments() {
        blockPitch = 0.0; blockTone = 0f; blockDistortion = -1f
        blockLength = 1.0; blockPan = 0f; blockDistortionType = null
        heldTone = false; heldBendSemitones = 0.0
        heldBendShape = HeldBendShape.GLIDE
        heldFadeInSec = 0.05; heldFadeOutSec = 0.25
    }

    /** End pitch of a Held Tone (start pitch is [midi] + blockPitch). */
    fun heldEndMidi(): Double = midi + blockPitch + heldBendSemitones
}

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
    var sampleRootMidi: Int = 60,
    /** User name for this row ("" = just the instrument name). */
    var name: String = "",
    /** Shape Sound settings for this channel. */
    var shape: SoundShape = SoundShape(),
    /** 3-band EQ, -1 cut .. +1 boost (0 = flat). */
    var eqLow: Float = 0f,
    var eqMid: Float = 0f,
    var eqHigh: Float = 0f,
    /** Compressor amount 0..1 (0 = off). */
    var compAmount: Float = 0f,
    /** Mixer bus/group name ("Drums", "Bass", "Music", "Vocals", ""). */
    var bus: String = "",
    /**
     * Record Keys to Grid (3.31): exact synth sound for this row,
     * encoded with SynthSongIO.encodePatch. When set, grid notes
     * on this row render through the synth with this patch (not
     * the generic instrument). Null on every old song / normal row.
     */
    var synthPatchEncoded: String? = null,
    /** Layered synth setup for this row, when recorded layered. */
    var synthLayeredEncoded: String? = null
) {
    val isSynthGridRow: Boolean
        get() = !synthPatchEncoded.isNullOrBlank() ||
            !synthLayeredEncoded.isNullOrBlank()
    fun displayName(): String =
        if (name.isNotBlank()) name else instrument.displayName

    fun copy(): Channel = copyWithNotes(true)

    /**
     * Copy settings only, no notes. Long-song guard (Dec 18
     * 2026): automation/bus copies happen per note onset, and
     * copying a whole long grid's notes each time made dense
     * long songs heavier the longer they got.
     */
    fun copyWithoutNotes(): Channel = copyWithNotes(false)

    private fun copyWithNotes(withNotes: Boolean): Channel {
        val c = Channel(instrument, mutableListOf(), volume, pan, mute, solo,
            drive, cutoff, delaySend, reverbSend, chorusSend,
            sampleFileName, sampleDisplayName, sampleRootMidi, name, shape.copy(),
            eqLow, eqMid, eqHigh, compAmount, bus,
            synthPatchEncoded, synthLayeredEncoded)
        if (withNotes) for (n in notes) c.notes.add(n.copy())
        return c
    }

    companion object {
        /** The ten core channels a fresh pattern starts with. */
        fun defaultChannels(): MutableList<Channel> =
            InstrumentId.CORE.map { inst ->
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
                        else -> { }
                    }
                }
            }.toMutableList()

        /** A fresh channel for any instrument, sensible starting settings. */
        fun defaultFor(inst: InstrumentId): Channel {
            defaultChannels().firstOrNull { it.instrument == inst }?.let { return it }
            return Channel(inst).apply {
                if (inst.category == InstrumentCategory.HELLEKTRO) {
                    // Pre-shaped: THAT sound from the start. All of this is
                    // the row's main sound, fully changeable in Shape Sound.
                    when (inst) {
                        InstrumentId.HK_ROLLING_BASS -> {
                            volume = 0.92f; drive = 0.65f; cutoff = 0.52f
                            shape.distortion = 0.5f
                            shape.distortionType = DistortionType.CRUNCH
                            shape.sidechain = 0.82f; shape.tone = -0.1f
                        }
                        InstrumentId.HK_STOMP_BASS -> {
                            volume = 0.95f; drive = 0.7f; cutoff = 0.45f
                            shape.distortion = 0.62f
                            shape.distortionType = DistortionType.GRIT
                            shape.sidechain = 0.9f; shape.lengthScale = 0.8f
                        }
                        InstrumentId.HK_ACID_BASS -> {
                            volume = 0.88f; drive = 0.55f; cutoff = 0.85f
                            shape.distortion = 0.42f
                            shape.distortionType = DistortionType.GRIT
                            shape.resonance = 0.95f; shape.glide = 0.3f
                            shape.sidechain = 0.75f
                        }
                        InstrumentId.HK_MONSTER_BASS -> {
                            volume = 0.95f; drive = 0.85f; cutoff = 0.42f
                            shape.distortion = 0.85f
                            shape.distortionType = DistortionType.FUZZ
                            shape.pitchSemitones = -12.0; shape.tone = -0.25f
                            shape.sidechain = 0.88f; shape.warmth = 0.4f
                        }
                        InstrumentId.HK_TERROR_BASS -> {
                            volume = 0.92f; drive = 0.8f; cutoff = 0.5f
                            shape.distortion = 0.78f
                            shape.distortionType = DistortionType.HARSH_CLIP
                            shape.sidechain = 0.85f; shape.tone = 0.1f
                        }
                        InstrumentId.HK_SUB_DROP -> {
                            volume = 0.95f; drive = 0.4f; cutoff = 0.35f
                            shape.distortion = 0.3f
                            shape.distortionType = DistortionType.TUBE
                            shape.lengthScale = 2.2f; shape.tone = -0.4f
                            shape.sidechain = 0.5f
                        }
                        InstrumentId.HK_AGGRO_LEAD -> {
                            volume = 0.66f; drive = 0.7f; cutoff = 0.68f
                            delaySend = 0.22f; reverbSend = 0.28f; chorusSend = 0.15f
                            shape.distortion = 0.65f
                            shape.distortionType = DistortionType.CRUNCH
                            shape.detuneWidth = 0.7f
                        }
                        InstrumentId.HK_FUTUREPOP_LEAD -> {
                            volume = 0.64f; drive = 0.35f; cutoff = 0.85f
                            delaySend = 0.35f; reverbSend = 0.35f; chorusSend = 0.35f
                            shape.distortion = 0.28f
                            shape.distortionType = DistortionType.GRIT
                            shape.detuneWidth = 1.6f; shape.tone = 0.2f
                        }
                        InstrumentId.HK_DARK_ARP -> {
                            volume = 0.66f; drive = 0.45f; cutoff = 0.62f
                            delaySend = 0.45f; reverbSend = 0.3f
                            shape.distortion = 0.4f
                            shape.distortionType = DistortionType.GRIT
                            shape.lengthScale = 0.7f; shape.tone = -0.1f
                        }
                        InstrumentId.HK_GATED_SYNTH -> {
                            volume = 0.68f; drive = 0.5f; cutoff = 0.6f
                            reverbSend = 0.2f
                            shape.distortion = 0.45f
                            shape.distortionType = DistortionType.CRUNCH
                            shape.lengthScale = 0.45f; shape.attackScale = 0.5f
                        }
                        InstrumentId.HK_DARK_SUPERSAW -> {
                            volume = 0.6f; drive = 0.45f; cutoff = 0.55f
                            reverbSend = 0.4f; chorusSend = 0.3f
                            shape.distortion = 0.38f
                            shape.distortionType = DistortionType.GRIT
                            shape.detuneWidth = 2.1f; shape.tone = -0.2f
                        }
                        InstrumentId.HK_FM_TERROR -> {
                            volume = 0.68f; drive = 0.6f; cutoff = 0.6f
                            delaySend = 0.25f; reverbSend = 0.3f
                            shape.distortion = 0.55f
                            shape.distortionType = DistortionType.WAVEFOLD
                        }
                        InstrumentId.HK_BITCRUSH_LEAD -> {
                            volume = 0.64f; drive = 0.4f; cutoff = 0.7f
                            delaySend = 0.3f; reverbSend = 0.25f
                            shape.distortion = 0.72f
                            shape.distortionType = DistortionType.BITCRUSH
                        }
                        InstrumentId.HK_RING_CLANG -> {
                            volume = 0.62f; drive = 0.5f; cutoff = 0.75f
                            delaySend = 0.35f; reverbSend = 0.45f
                            shape.distortion = 0.45f
                            shape.distortionType = DistortionType.GRIT
                            shape.tone = 0.25f
                        }
                        InstrumentId.HK_NOISE_STAB -> {
                            volume = 0.7f; drive = 0.65f; cutoff = 0.8f
                            reverbSend = 0.35f
                            shape.distortion = 0.7f
                            shape.distortionType = DistortionType.HARSH_CLIP
                            shape.lengthScale = 0.6f
                        }
                        InstrumentId.HK_DIST_CHOIR -> {
                            volume = 0.6f; drive = 0.55f; cutoff = 0.55f
                            reverbSend = 0.6f; chorusSend = 0.3f
                            shape.distortion = 0.5f
                            shape.distortionType = DistortionType.FUZZ
                            shape.tone = -0.15f; shape.detuneWidth = 1.5f
                        }
                        InstrumentId.HK_HORROR_PAD -> {
                            volume = 0.58f; drive = 0.45f; cutoff = 0.45f
                            reverbSend = 0.6f; chorusSend = 0.35f
                            shape.distortion = 0.42f
                            shape.distortionType = DistortionType.GRIT
                            shape.detuneWidth = 2.4f; shape.tone = -0.3f
                            shape.pitchSemitones = -5.0
                        }
                        InstrumentId.HK_SIREN_SYNTH -> {
                            volume = 0.6f; drive = 0.4f; cutoff = 0.75f
                            delaySend = 0.4f; reverbSend = 0.4f
                            shape.distortion = 0.35f
                            shape.distortionType = DistortionType.GRIT
                            shape.glide = 0.55f
                        }
                        InstrumentId.HK_KICK -> {
                            volume = 1.0f; drive = 0.6f; cutoff = 0.7f; reverbSend = 0.05f
                            shape.distortion = 0.55f
                            shape.distortionType = DistortionType.CRUNCH
                            shape.tone = 0.1f
                        }
                        InstrumentId.HK_SNARE -> {
                            volume = 0.85f; drive = 0.55f; reverbSend = 0.3f
                            shape.distortion = 0.5f
                            shape.distortionType = DistortionType.GRIT
                        }
                        InstrumentId.HK_HAT -> {
                            volume = 0.55f; pan = 0.15f; reverbSend = 0.1f
                            shape.distortion = 0.35f
                            shape.distortionType = DistortionType.BITCRUSH
                            shape.tone = 0.2f
                        }
                        InstrumentId.HK_CLAP -> {
                            volume = 0.72f; pan = -0.1f; reverbSend = 0.35f
                            shape.distortion = 0.45f
                            shape.distortionType = DistortionType.CRUNCH
                        }
                        InstrumentId.HK_METAL_PERC, InstrumentId.HK_CHAIN_HIT,
                        InstrumentId.HK_ANVIL_HIT -> {
                            volume = 0.62f; pan = -0.2f; reverbSend = 0.4f
                            delaySend = 0.2f
                            shape.distortion = 0.5f
                            shape.distortionType = DistortionType.GRIT
                            shape.tone = 0.15f
                        }
                        InstrumentId.HK_TOM -> {
                            volume = 0.85f; drive = 0.5f; reverbSend = 0.3f
                            shape.distortion = 0.45f
                            shape.distortionType = DistortionType.TUBE
                            shape.pitchSemitones = -3.0
                        }
                        InstrumentId.HK_CRASH, InstrumentId.HK_RIDE -> {
                            volume = 0.6f; reverbSend = 0.35f
                            shape.distortion = 0.4f
                            shape.distortionType = DistortionType.GRIT
                            shape.tone = 0.1f
                        }
                        else -> { volume = 0.7f }
                    }
                } else when (inst.category) {
                    InstrumentCategory.DRUMS -> { volume = 0.8f; reverbSend = 0.15f }
                    InstrumentCategory.BASS -> { volume = 0.9f; drive = 0.5f; cutoff = 0.55f; reverbSend = 0f }
                    InstrumentCategory.LEADS -> { volume = 0.62f; delaySend = 0.25f; reverbSend = 0.25f; chorusSend = 0.2f }
                    InstrumentCategory.PADS -> { volume = 0.55f; cutoff = 0.55f; reverbSend = 0.5f; chorusSend = 0.35f }
                    InstrumentCategory.PLUCKS -> { volume = 0.65f; delaySend = 0.35f; reverbSend = 0.3f }
                    InstrumentCategory.GUITAR -> { volume = 0.7f; drive = 0.55f; cutoff = 0.6f; reverbSend = 0.15f }
                    InstrumentCategory.FX -> { volume = 0.7f; reverbSend = 0.4f }
                    InstrumentCategory.KEYS -> { volume = 0.7f; reverbSend = 0.3f; chorusSend = 0.15f }
                    InstrumentCategory.HELLEKTRO -> { volume = 0.7f }
                }
            }
        }
    }
}

/**
 * Pattern (grid) lengths, V3.5: new patterns are 32 steps (2 bars) by
 * default, with 16 / 32 / 64 as the choices. Songs saved before this
 * keep the length they were saved with — [preserved] never stretches
 * an old 16-step pattern to the new default, it only keeps a length
 * inside the range the grid can show. Notes past a pattern's length
 * (e.g. after shrinking 64 -> 16) stay saved in the song but do not
 * sound or export until the pattern is lengthened again.
 */
object PatternLengths {
    const val DEFAULT_STEPS = 32
    val CHOICES: List<Int> = listOf(16, 32, 64)

    /** An existing song's length, kept as saved (clamped to the grid range). */
    fun preserved(lengthSteps: Int): Int = GridLength.normalize(lengthSteps)

    /** Whole bars a pattern covers in the song (32 steps = 2 bars). */
    fun bars(lengthSteps: Int): Int = maxOf(1, (lengthSteps + 15) / 16)

    /** A note sounds/exports only inside its pattern's length. */
    fun noteInside(startStep: Double, lengthSteps: Int): Boolean =
        startStep >= 0.0 && startStep < maxOf(1, lengthSteps).toDouble()
}

class Pattern(
    var name: String = "Pattern 1",
    var lengthSteps: Int = PatternLengths.DEFAULT_STEPS, // 16 / 32 / 64
    val channels: MutableList<Channel> = Channel.defaultChannels()
) {
    fun channel(instrument: InstrumentId): Channel =
        channels.firstOrNull { it.instrument == instrument }
            ?: channels.getOrElse(instrument.ordinal) { channels.first() }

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
    CLEAN("Clean"),
    // Hellektro research presets (generic names only, our own settings).
    HELLEKTRO_SCREAM("Classic Hellektro Scream"),
    AGGROTECH_TERROR("Aggrotech Terror"),
    DARK_ELECTRO_WHISPER("Dark Electro Whisper"),
    INDUSTRIAL_SHOUT("Industrial Shout"),
    CYBER_DEMON("Cyber Demon"),
    TERROR_CLUSTER_WIDE("Terror Cluster Wide"),
    CLUB_STOMP_SHOUT("Club Stomp Shout"),
    PIERCING_HIGH_SCREAM("Piercing High Scream"),
    RAW_EXCESS_SCREAM("Raw Excess Scream"),
    ALIEN_ROBOT("Alien Robot"),
    EBM_COMMAND("EBM Command"),
    GANG_CHANT("Gang Chant"),
    // V3.3 paid-edition voice tools presets (generic names, our settings).
    CATHEDRAL_SCREAM("Cathedral Scream"),
    FACTORY_ROBOT("Factory Robot"),
    TERROR_WHISPER("Terror Whisper"),
    MEGAPHONE_RIOT("Megaphone Riot"),
    GRAVE_CHOIR("Grave Choir"),
    CLUB_TERROR_SHOUT("Club Terror Shout"),
    // V3.5 mid + high distorted screams (MID-HIGH-SCREAM-RESEARCH.md;
    // generic names only, our own settings). Mid = pitch near your
    // own voice, cluster copies around it. High = pitched-up layers.
    MID_RIOT_SCREAM("Mid Riot Scream"),
    MID_CLUSTER_SHOUT("Mid Cluster Shout"),
    FACTORY_MID_GROWL("Factory Mid Growl"),
    HIGH_TERROR_SCREAM("High Terror Scream"),
    HIGH_CLUSTER_BANSHEE("High Cluster Banshee"),
    GLASS_SHRIEK("Glass Shriek"),
    SIREN_RIOT("Siren Riot"),
    // V3.22 more scream / shriek / growl voices (generic names, our
    // own settings). Appended only, so old songs keep their preset.
    HIGH_BANSHEE_SHRIEK("High Banshee Shriek"),
    WITCH_HOUSE_SHRIEK("Witch House Shriek"),
    SIREN_TERROR_SCREAM("Siren Terror Scream"),
    HELLEKTRO_HIGH_SCREAM("Hellektro High Scream"),
    DEMON_GROWL("Demon Growl"),
    GRAVE_MONSTER_GROWL("Grave Monster Growl"),
    FACTORY_BEAST_GROWL("Factory Beast Growl"),
    MID_DEMON_SHOUT("Mid Demon Shout"),
    // V3.22 genre scream chains (generic names, our own settings):
    // Aggrotech / Hellektro / Harsh EBM shrieks, each a different
    // distortion + formant + chorus/delay/reverb chain.
    AGGROTECH_BANSHEE_SHRIEK("Aggrotech Banshee Shriek"),
    AGGROTECH_FACTORY_SHRIEK("Aggrotech Factory Shriek"),
    HELLEKTRO_TERROR_SHRIEK("Hellektro Terror Shriek"),
    HELLEKTRO_CLUSTER_SCREAM("Hellektro Cluster Scream"),
    HARSH_EBM_SHRIEK("Harsh EBM Shriek"),
    HARSH_EBM_COMMAND_SCREAM("Harsh EBM Command Scream"),
    // V3.24 Voice Pitcher (Bunny, Dec 18): pitch + formant moved
    // together in sensible ratios, neutral labels, starting points
    // she tweaks with Pitch / Formant / Breathiness / Mix and the
    // whole chain in the Voice Pitcher panel. Appended only, so old
    // songs keep their preset. Genre variants carry the full
    // aggrotech / hellektro / harsh chain on top of the pitch move.
    VOICE_PITCHER_FEMININE("Voice Pitcher — Feminine"),
    VOICE_PITCHER_SOFT_FEMININE("Voice Pitcher — Soft Feminine"),
    VOICE_PITCHER_MASCULINE("Voice Pitcher — Masculine"),
    VOICE_PITCHER_DEEP_MASCULINE("Voice Pitcher — Deep Masculine"),
    VOICE_PITCHER_CHILDLIKE("Voice Pitcher — Childlike"),
    VOICE_PITCHER_MONSTER("Voice Pitcher — Monster"),
    VOICE_PITCHER_AGGROTECH("Voice Pitcher — Aggrotech"),
    VOICE_PITCHER_HELLEKTRO("Voice Pitcher — Hellektro"),
    VOICE_PITCHER_HARSH("Voice Pitcher — Harsh Industrial")
}

/**
 * Scales pitch correction can snap to (generic names only).
 * Intervals are semitones from the key root.
 */
enum class CorrectionScale(
    val displayName: String,
    val intervals: IntArray
) {
    MINOR("Minor", intArrayOf(0, 2, 3, 5, 7, 8, 10)),
    MAJOR("Major", intArrayOf(0, 2, 4, 5, 7, 9, 11)),
    HARMONIC_MINOR("Harmonic Minor", intArrayOf(0, 2, 3, 5, 7, 8, 11)),
    MELODIC_MINOR("Melodic Minor", intArrayOf(0, 2, 3, 5, 7, 9, 11)),
    DORIAN("Dorian", intArrayOf(0, 2, 3, 5, 7, 9, 10)),
    PHRYGIAN("Phrygian", intArrayOf(0, 1, 3, 5, 7, 8, 10)),
    MINOR_PENTATONIC("Minor Pentatonic", intArrayOf(0, 3, 5, 7, 10)),
    MAJOR_PENTATONIC("Major Pentatonic", intArrayOf(0, 2, 4, 7, 9)),
    CHROMATIC("Chromatic (every note)", intArrayOf(
        0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11
    ))
}

/**
 * One layer in a vocal take's effect stack (Bunny, Dec 18): a whole
 * preset + every tweak, heard in list order — layer 1 changes the
 * recording, layer 2 changes what layer 1 made, and so on. Layers
 * can be added on top, moved up/down, bypassed (skipped, kept) and
 * removed. [mix] blends this layer's sound with what came into it.
 */
class VocalEffectLayer(
    var name: String,
    @Volatile var preset: VocalPreset,
    @Volatile var params: VocalParams = VocalChain.paramsFor(preset),
    @Volatile var bypass: Boolean = false,
    @Volatile var mix: Float = 1f
) {
    fun copy(): VocalEffectLayer =
        VocalEffectLayer(name, preset, params.copy(), bypass, mix)
}

/**
 * One named vocal track/take in the song. Several can overlay at the
 * same bar (harmonies, doubles, comp takes); each has its own name,
 * volume, pan, effect preset + tweaks, mute and solo.
 */
class VocalClip(
    var fileName: String,
    var startBar: Int,
    // Volatile: the audio thread reads these every block while the UI
    // thread tweaks them live (adjust-while-listening).
    @Volatile var preset: VocalPreset,
    @Volatile var volume: Float = 0.9f,
    /** The user's own macro tweaks for this clip; starts at the preset defaults. */
    @Volatile var params: VocalParams = VocalChain.paramsFor(preset),
    /** Track name she gave it ("Take 2", "Chorus harmony"...). */
    var name: String = "",
    /** Stereo place: -1 left .. +1 right. */
    @Volatile var pan: Float = 0f,
    @Volatile var mute: Boolean = false,
    @Volatile var solo: Boolean = false,
    /** Timing offset for this track only, ms. + later, - earlier. */
    @Volatile var offsetMs: Double = 0.0,
    /** Speed for this track only: 1 normal, 0.5 half, 2 double. */
    @Volatile var speed: Double = 1.0,
    /** Vocal grid row this block sits on ([VocalRow.id]); -1 = not placed yet. */
    var trackId: Int = -1,
    /** Extra offset inside the bar, in steps (0 = on the bar line). */
    var startStepOffset: Double = 0.0,
    /**
     * How long the block is on the grid, in steps. 0 = length not
     * known yet (old songs): the whole take plays, never truncated.
     * New recordings, splits and trims set the real length.
     */
    var durationSteps: Double = 0.0,
    /** Trim inside the recording: play from here, in seconds. */
    var trimStartSec: Double = 0.0,
    /** Trim end in seconds; -1 = to the end of the recording. */
    var trimEndSec: Double = -1.0,
    // Per-take comping (parity with DarkFamiliar, Dec 17): these are
    // THIS take only and never change the row's boxes. takeMute
    // silences just this take; if any take on the row is takeSolo,
    // only those takes sound on that row; takeVolume multiplies
    // the row volume for this take only.
    @Volatile var takeMute: Boolean = false,
    @Volatile var takeSolo: Boolean = false,
    @Volatile var takeVolume: Float = 1f,
    /**
     * Effect stack for THIS take, in order (empty = the row's single
     * preset sounds, exactly as before). Replaced whole on every
     * add/move/remove so the audio thread always reads one whole
     * list, never a half-edited one.
     */
    @Volatile var effectStack: List<VocalEffectLayer> = emptyList(),
    /**
     * True for a take made by Apply / Bake: its sound is already in
     * the recording, so with an empty stack it plays exactly as
     * baked — the row preset is NOT put on it again. Adding layers
     * puts new changes on top of the baked sound.
     */
    var bakedTake: Boolean = false,
    /**
     * Fades for THIS piece only (Dec 19 clip editing): seconds to
     * melt in / out. 0 = no fade, old songs sound exactly as
     * before. A crossfade is fade-out + next piece's fade-in
     * over an overlap, both heard together.
     */
    @Volatile var fadeInSec: Double = 0.0,
    @Volatile var fadeOutSec: Double = 0.0
) {
    // Last settings this block and its row agreed on (not saved):
    // tells a row-box change from a direct block tweak.
    @Transient var syncedPreset: VocalPreset = preset
    @Transient var syncedVolume: Float = volume
    @Transient var syncedPan: Float = pan
    @Transient var syncedMute: Boolean = mute
    @Transient var syncedSolo: Boolean = solo
    @Transient var syncedOffsetMs: Double = offsetMs
    @Transient var syncedSpeed: Double = speed
    @Transient var syncedParamsRef: VocalParams = params

    /** Where this block starts, in song steps. */
    fun startStep(project: Project): Double =
        startBar.coerceAtLeast(0) * project.stepsPerBar.coerceIn(4, 32).toDouble() +
            startStepOffset

    /** Where this block ends, in song steps (unknown length = 1 bar shown). */
    fun endStep(project: Project): Double =
        startStep(project) + if (durationSteps > 0.0) durationSteps
        else project.stepsPerBar.coerceIn(4, 32).toDouble()

    fun copy(): VocalClip = VocalClip(
        fileName, startBar, preset, volume, params.copy(), name, pan,
        mute, solo, offsetMs, speed, trackId, startStepOffset,
        durationSteps, trimStartSec, trimEndSec,
        takeMute, takeSolo, takeVolume,
        effectStack.map { it.copy() }, bakedTake, fadeInSec, fadeOutSec
    )
}

/**
 * One vocal grid row (Bunny, Dec 17): its own name and its own
 * adjustment boxes — volume, pan, mute, solo, preset and every
 * vocal effect tweak — exactly like a music row has its own sound.
 * Vocal blocks ([VocalClip]) sit on a row and sound through the
 * row's settings. The clip keeps a synced copy of the settings so
 * older screens and older app versions still read them right.
 */
class VocalRow(
    var id: Int,
    var name: String,
    @Volatile var preset: VocalPreset = VocalPreset.CLASSIC_HELLEKTRO,
    @Volatile var volume: Float = 0.9f,
    @Volatile var params: VocalParams = VocalChain.paramsFor(preset),
    @Volatile var pan: Float = 0f,
    @Volatile var mute: Boolean = false,
    @Volatile var solo: Boolean = false,
    @Volatile var offsetMs: Double = 0.0,
    @Volatile var speed: Double = 1.0
) {
    fun copy(newId: Int = id, newName: String = name): VocalRow = VocalRow(
        newId, newName, preset, volume, params.copy(), pan, mute, solo,
        offsetMs, speed
    )

    /** A row carrying exactly this old clip's settings (migration). */
    companion object {
        fun fromClip(id: Int, name: String, clip: VocalClip): VocalRow = VocalRow(
            id, name, clip.preset, clip.volume, clip.params.copy(), clip.pan,
            clip.mute, clip.solo, clip.offsetMs, clip.speed
        )
    }
}

class VocalParams(
    var cluster: Float = 0.85f,   // pitch-cluster voice level
    var grit: Float = 0.3f,       // parallel saturation
    var metal: Float = 0.15f,     // ring mod + bitcrush
    var space: Float = 0.45f,     // delay + reverb sends
    var monster: Float = 0.25f,   // extra -12 st layer + heavier low cluster
    var words: Float = 0.5f,      // dry/clean blend so the words stay understandable
    // ---- Vocal rack (every knob adjustable; defaults = preset as before) ----
    var pitchShift: Double = 0.0,        // semitones, whole voice
    var formantShift: Double = 0.0,      // semitones-ish formant move
    var toneEq: Float = 0f,              // -1 dark .. +1 bright
    var distortionAmount: Float = 0f,    // extra distortion 0..1
    var distortionType: DistortionType = DistortionType.GRIT,
    var correctionStrength: Float = 0f,  // pitch correction 0..1
    var correctionSpeed: Float = 0.5f,   // 0 natural .. 1 hard robotic
    var correctionKey: Int = 0,          // root pitch class 0=C
    var correctionMinor: Boolean = true, // kept in step with scale
    var correctionScale: CorrectionScale = CorrectionScale.MINOR,
    /** Keep the voice size while correcting (formants stay put). */
    var correctionFormantKeep: Boolean = true,
    var harmonizer: Float = 0f,          // interval copies level
    var flanger: Float = 0f,
    var phaser: Float = 0f,
    var gateAmount: Float = 0f,         // noise gate
    var deEss: Float = 0f,
    var breathReduce: Float = 0f,
    var humRemove: Float = 0f,          // 50/60 Hz notch amount
    var clickReduce: Float = 0f,
    var telephone: Float = 0f,
    var megaphone: Float = 0f,
    var whisperEnhance: Float = 0f,
    var growlEnhance: Float = 0f,
    var reverse: Boolean = false,
    var stutter: Float = 0f,
    var vocoderAmount: Float = 0f,       // true filterbank vocoder mix
    var normalize: Boolean = false,
    // ---- Each its own live control (Dec 18). -1 = not set by hand:
    // the preset / Space / Metal amount drives it, exactly as old
    // songs sounded. 0..1 = her own amount for just this effect.
    var chorusAmount: Float = -1f,
    var delayAmount: Float = -1f,
    var reverbAmount: Float = -1f,
    var ringModAmount: Float = -1f,
    var bitcrushAmount: Float = -1f,
    // Voice Pitcher breathiness (Dec 18): airy breath added around
    // the pitched voice, 0..1. 0 in every old song / old preset, so
    // nothing old changes sound. Its own live slider.
    var breathiness: Float = 0f
) {
    fun copy(): VocalParams = VocalParams(
        cluster, grit, metal, space, monster, words, pitchShift, formantShift,
        toneEq, distortionAmount, distortionType, correctionStrength,
        correctionSpeed, correctionKey, correctionMinor, correctionScale,
        correctionFormantKeep, harmonizer, flanger,
        phaser, gateAmount, deEss, breathReduce, humRemove, clickReduce,
        telephone, megaphone, whisperEnhance, growlEnhance, reverse, stutter,
            vocoderAmount, normalize, chorusAmount, delayAmount, reverbAmount,
            ringModAmount, bitcrushAmount, breathiness
        )

    /** Copy with every knob finite and in range; normal values unchanged. */
    fun sanitizedCopy(): VocalParams = sanitizeInto(copy())

    /** Same sanitising into a caller-owned object: the audio
     *  thread reuses one per processor instead of allocating a
     *  fresh params object every block per vocal layer (3.37). */
    fun sanitizeInto(p: VocalParams): VocalParams {
        p.cluster = cluster; p.grit = grit; p.metal = metal
        p.space = space; p.monster = monster; p.words = words
        p.pitchShift = pitchShift; p.formantShift = formantShift
        p.toneEq = toneEq; p.distortionAmount = distortionAmount
        p.distortionType = distortionType
        p.correctionStrength = correctionStrength
        p.correctionSpeed = correctionSpeed
        p.correctionKey = correctionKey
        p.correctionMinor = correctionMinor
        p.correctionScale = correctionScale
        p.correctionFormantKeep = correctionFormantKeep
        p.harmonizer = harmonizer; p.flanger = flanger
        p.phaser = phaser; p.gateAmount = gateAmount
        p.deEss = deEss; p.breathReduce = breathReduce
        p.humRemove = humRemove; p.clickReduce = clickReduce
        p.telephone = telephone; p.megaphone = megaphone
        p.whisperEnhance = whisperEnhance
        p.growlEnhance = growlEnhance; p.reverse = reverse
        p.stutter = stutter; p.vocoderAmount = vocoderAmount
        p.normalize = normalize; p.chorusAmount = chorusAmount
        p.delayAmount = delayAmount; p.reverbAmount = reverbAmount
        p.ringModAmount = ringModAmount
        p.bitcrushAmount = bitcrushAmount
        p.breathiness = breathiness
        fun f(v: Float, lo: Float, hi: Float, def: Float): Float =
            if (v.isFinite()) v.coerceIn(lo, hi) else def
        fun d(v: Double, lo: Double, hi: Double, def: Double): Double =
            if (v.isFinite()) v.coerceIn(lo, hi) else def
        p.cluster = f(p.cluster, 0f, 1f, 0.85f)
        p.grit = f(p.grit, 0f, 1f, 0.3f)
        p.metal = f(p.metal, 0f, 1f, 0.15f)
        p.space = f(p.space, 0f, 1f, 0.45f)
        p.monster = f(p.monster, 0f, 1f, 0.25f)
        p.words = f(p.words, 0f, 1f, 0.5f)
        p.pitchShift = d(p.pitchShift, -24.0, 24.0, 0.0)
        p.formantShift = d(p.formantShift, -24.0, 24.0, 0.0)
        p.toneEq = f(p.toneEq, -1f, 1f, 0f)
        p.distortionAmount = f(p.distortionAmount, 0f, 1f, 0f)
        p.correctionStrength = f(p.correctionStrength, 0f, 1f, 0f)
        p.correctionSpeed = f(p.correctionSpeed, 0f, 1f, 0.5f)
        p.correctionKey = p.correctionKey.coerceIn(0, 11)
        p.harmonizer = f(p.harmonizer, 0f, 1f, 0f)
        p.flanger = f(p.flanger, 0f, 1f, 0f)
        p.phaser = f(p.phaser, 0f, 1f, 0f)
        p.gateAmount = f(p.gateAmount, 0f, 1f, 0f)
        p.deEss = f(p.deEss, 0f, 1f, 0f)
        p.breathReduce = f(p.breathReduce, 0f, 1f, 0f)
        p.humRemove = f(p.humRemove, 0f, 1f, 0f)
        p.clickReduce = f(p.clickReduce, 0f, 1f, 0f)
        p.telephone = f(p.telephone, 0f, 1f, 0f)
        p.megaphone = f(p.megaphone, 0f, 1f, 0f)
        p.whisperEnhance = f(p.whisperEnhance, 0f, 1f, 0f)
        p.growlEnhance = f(p.growlEnhance, 0f, 1f, 0f)
        p.stutter = f(p.stutter, 0f, 1f, 0f)
        p.vocoderAmount = f(p.vocoderAmount, 0f, 1f, 0f)
        p.chorusAmount = f(p.chorusAmount, -1f, 1f, -1f)
        p.delayAmount = f(p.delayAmount, -1f, 1f, -1f)
        p.reverbAmount = f(p.reverbAmount, -1f, 1f, -1f)
        p.ringModAmount = f(p.ringModAmount, -1f, 1f, -1f)
        p.bitcrushAmount = f(p.bitcrushAmount, -1f, 1f, -1f)
        p.breathiness = f(p.breathiness, 0f, 1f, 0f)
        return p
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VocalParams) return false
        return cluster == other.cluster && grit == other.grit && metal == other.metal &&
            space == other.space && monster == other.monster && words == other.words &&
            pitchShift == other.pitchShift && correctionStrength == other.correctionStrength &&
            distortionAmount == other.distortionAmount && reverse == other.reverse &&
            correctionScale == other.correctionScale &&
            correctionFormantKeep == other.correctionFormantKeep &&
            chorusAmount == other.chorusAmount && delayAmount == other.delayAmount &&
            reverbAmount == other.reverbAmount && ringModAmount == other.ringModAmount &&
            bitcrushAmount == other.bitcrushAmount &&
            breathiness == other.breathiness && formantShift == other.formantShift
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
    var durationSec: Double = 0.0,
    var fadeInSec: Double = 0.0,
    var fadeOutSec: Double = 0.0,
    var reversed: Boolean = false,
    /** Time-stretch keeping pitch: 1 = normal, 2 = twice as long. */
    var stretch: Double = 1.0,
    /** Sample Track row this block belongs to (-1 = playlist
     *  clip, exactly as old songs). Last so old calls stay. */
    var sampleTrackId: Int = -1
) {
    fun copy(): AudioClip = AudioClip(
        fileName, displayName, startBar, startStepOffset, trimStartSec, trimEndSec,
        loopCount, volume, pan, pitchSemitones, speed, useVocalPreset, preset,
        params.copy(), delaySend, reverbSend, chorusSend, durationSec,
        fadeInSec, fadeOutSec, reversed, stretch, sampleTrackId
    )

    /** Seconds one play-through of the trimmed, speed-adjusted piece lasts. */
    fun playLengthSec(): Double {
        fun fin(v: Double, dflt: Double) = if (v.isFinite()) v else dflt
        val start = fin(trimStartSec, 0.0)
        val endRaw = fin(trimEndSec, -1.0)
        val end = if (endRaw > start) endRaw else fin(durationSec, 0.0)
        val trimmed = maxOf(0.0, end - start)
        val result = trimmed / fin(speed, 1.0).coerceIn(0.25, 4.0) *
            fin(stretch, 1.0).coerceIn(0.25, 4.0) * loopCount.coerceIn(1, 64)
        return if (result.isFinite()) result.coerceIn(0.0, 86400.0) else 0.0
    }
}

data class SectionLabel(var bar: Int, var name: String)

data class AutoPoint(var songStep: Double, var value: Float)

/** Finger-drawn automation lane for one channel parameter over the song. */
class AutomationLane(
    var channelIndex: Int,
    /** "volume", "tone", "distortion", "reverb", "delay" */
    var param: String,
    val points: MutableList<AutoPoint> = mutableListOf()
) {
    fun copy(): AutomationLane = AutomationLane(
        channelIndex, param, points.map { it.copy() }.toMutableList()
    )

    /**
     * Value at a song step, linear between points; null if no
     * points. Long-song guard (Dec 18 2026): this is called per
     * note onset, so it must not sort/allocate per call. Points
     * are normally in step order (binary search, no allocation);
     * an out-of-order lane falls back to the sorted scan.
     */
    fun valueAt(songStep: Double): Float? {
        if (points.isEmpty()) return null
        var ordered = true
        for (i in 1 until points.size) {
            if (points[i].songStep < points[i - 1].songStep) {
                ordered = false; break
            }
        }
        val sorted = if (ordered) points
            else points.sortedBy { it.songStep }
        if (songStep <= sorted.first().songStep) return sorted.first().value
        if (songStep >= sorted.last().songStep) return sorted.last().value
        var lo = 0
        var hi = sorted.size - 1
        while (hi - lo > 1) {
            val mid = (lo + hi) / 2
            if (sorted[mid].songStep <= songStep) lo = mid else hi = mid
        }
        val a = sorted[lo]; val b = sorted[hi]
        val t = if (b.songStep > a.songStep) {
            (songStep - a.songStep) / (b.songStep - a.songStep)
        } else 0.0
        return (a.value + (b.value - a.value) * t).toFloat()
    }
}

/** One whole-song Sample Track row in the grid (3.31). */
class SampleTrackRow(
    var id: Int,
    var name: String,
    @Volatile var volume: Float = 0.9f,
    @Volatile var pan: Float = 0f,
    @Volatile var mute: Boolean = false,
    @Volatile var solo: Boolean = false,
    @Volatile var useEffects: Boolean = false,
    @Volatile var preset: VocalPreset = VocalPreset.CLEAN,
    @Volatile var params: VocalParams =
        VocalChain.paramsFor(VocalPreset.CLEAN)
) {
    fun copy(): SampleTrackRow = SampleTrackRow(
        id, name, volume, pan, mute, solo, useEffects,
        preset, params.copy())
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
    val beatboxLayers: MutableList<BeatboxLayer> = mutableListOf(),
    /** "My Sounds": sound presets the user saved, reusable across songs. */
    val userSoundPresets: MutableList<UserSoundPreset> = mutableListOf(),
    /** Global swing 0..0.6 (delays odd 16ths) and humanize 0..1. */
    var swing: Float = 0f,
    var humanize: Float = 0f,
    /** Mastering preset name: Raw Demo / Streaming / Club Loud. */
    var masterPreset: String = "Streaming",
    var exportNormalize: Boolean = true,
    var exportFadeOut: Boolean = false,
    /** Steps per bar: 16 = 4/4, 12 = 3/4, 24 = 6/8. */
    var stepsPerBar: Int = 16,
    val sections: MutableList<SectionLabel> = mutableListOf(),
    val automation: MutableList<AutomationLane> = mutableListOf(),
    /** Vocal latency compensation in milliseconds (calibration). */
    var vocalLatencyMs: Double = 0.0,
    /** Music and vocals are separate: mute either side on its own. */
    var musicMuted: Boolean = false,
    var vocalsMuted: Boolean = false,
    /** Bus/group fader levels by bus name. */
    val busLevels: MutableMap<String, Float> = mutableMapOf(),
    /** Vocal grid rows; blocks sit on these (at least 3 to start). */
    val vocalRows: MutableList<VocalRow> = mutableListOf(),
    /**
     * Loop Region (Bunny, Dec 17): replay just the part between two
     * numbers at the top of the grid, over and over, music+vocals.
     * Steps are 0-based; end is exclusive (numbers shown are +1).
     * Playback only — exports always render the whole song.
     */
    /** Whole-song Sample Track rows (3.31); old songs: none. */
    val sampleTracks: MutableList<SampleTrackRow> = mutableListOf(),
    var loopRegionOn: Boolean = false,
    var loopStartStep: Int = 0,
    var loopEndStep: Int = 16
) {
    init {
        // Fresh/migrated songs always have their vocal grid rows;
        // a song saved with fewer rows (she removed some) keeps
        // exactly the rows it was saved with.
        VocalGridRows.ensure(this)
    }

    fun songLengthBars(): Int {
        // Long maths + cap: a corrupt block at bar Int.MAX_VALUE must
        // not wrap the song length negative (DarkTone PC share).
        var end = 0L
        for (b in blocks) {
            val bars = if (b.patternIndex in patterns.indices) patterns[b.patternIndex].lengthBars else 1
            end = maxOf(end, b.startBar.toLong() + bars)
        }
        for (v in vocalClips) {
            val spb = stepsPerBar.coerceIn(4, 32)
            val endStep = v.endStep(this)
            val endBar = if (v.durationSteps.isFinite() && v.durationSteps > 0.0 &&
                endStep.isFinite()
            ) {
                kotlin.math.ceil(endStep / spb).toLong()
            } else v.startBar.toLong() + 1
            end = maxOf(end, maxOf(v.startBar.toLong() + 1, endBar))
        }
        val safeBpm = if (bpm.isFinite()) bpm.coerceIn(30.0, 300.0) else 140.0
        val barSec = 4.0 * 60.0 / safeBpm
        for (clip in audioClips) {
            val clipBars = kotlin.math.ceil(clip.playLengthSec() / barSec).toLong()
            end = maxOf(end, clip.startBar.toLong() + maxOf(1L, clipBars))
        }
        return end.coerceIn(0L, 1024L).toInt()
    }
}

/**
 * Channel rows, song-wide: row N is the same sound in every pattern, so
 * add / duplicate / remove always touch every pattern together.
 * UNCAPPED (Bunny, Dec 16 2026) — no limit on how many rows she adds.
 * The only refusal is removing the very last row: a song needs one.
 */
object ChannelRows {
    /** How many rows the song has (patterns are kept the same width). */
    fun rowCount(project: Project): Int =
        project.patterns.maxOfOrNull { it.channels.size } ?: 0

    /** Add a fresh row with [instrument] to every pattern. Returns its index. */
    fun add(project: Project, instrument: InstrumentId): Int {
        if (project.patterns.isEmpty()) project.patterns.add(Pattern())
        for (pattern in project.patterns) {
            pattern.channels.add(Channel.defaultFor(instrument))
        }
        return project.patterns[0].channels.size - 1
    }

    /**
     * Duplicate row [index] as a new row at the end, in every pattern.
     * Notes come along only in [currentPatternIndex] (the pattern she is
     * looking at); other patterns get the same sound, empty, ready to fill.
     * Returns the new row index, or -1 if [index] is not a row.
     */
    fun duplicate(project: Project, index: Int, currentPatternIndex: Int): Int {
        val current = project.patterns.getOrNull(currentPatternIndex)
            ?: project.patterns.firstOrNull() ?: return -1
        if (index !in current.channels.indices) return -1
        val existing = current.channels.map { it.displayName() }.toSet()
        var name = current.channels[index].displayName() + " copy"
        if (name in existing) {
            var n = 2
            while ("$name $n" in existing) n++
            name = "$name $n"
        }
        for ((patternIndex, pattern) in project.patterns.withIndex()) {
            val source = pattern.channels.getOrNull(index)
                ?: current.channels[index]
            val copy = source.copy()
            if (patternIndex != currentPatternIndex) copy.notes.clear()
            copy.name = name
            pattern.channels.add(copy)
        }
        return current.channels.size - 1
    }

    /** Notes on row [index] across the whole song (for the remove confirm). */
    fun noteCount(project: Project, index: Int): Int =
        project.patterns.sumOf { it.channels.getOrNull(index)?.notes?.size ?: 0 }

    /** True when row [index] may be removed (never the last row). */
    fun canRemove(project: Project, index: Int): Boolean =
        rowCount(project) > 1 &&
            project.patterns.any { index in it.channels.indices }

    /**
     * Remove row [index] from every pattern. Automation lanes for that
     * row go with it; lanes for rows below shift up one so they keep
     * pointing at the same sound. Returns false (changing nothing) when
     * it is the last row or not a row at all.
     */
    fun remove(project: Project, index: Int): Boolean {
        if (!canRemove(project, index)) return false
        for (pattern in project.patterns) {
            if (index in pattern.channels.indices) pattern.channels.removeAt(index)
        }
        project.automation.removeAll { it.channelIndex == index }
        for (lane in project.automation) {
            if (lane.channelIndex > index) lane.channelIndex--
        }
        return true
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
            name = "StaticBlack DAW Demo",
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
