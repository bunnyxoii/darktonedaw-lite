package com.bunny.cryptwave.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Synth Studio: a real, playable synthesizer built natively for the
 * the paid edition.
 *
 * Design (researched standard subtractive/FM synth architecture,
 * written from scratch, generic names only, no third-party code,
 * samples or presets):
 *  - 2 oscillators (saw / square / pulse / sine / triangle /
 *    supersaw / FM / harmonic "wavetable" / noise) + sub + noise
 *  - state-variable filter (low-pass / band-pass / high-pass)
 *    with cutoff, resonance and filter-envelope amount
 *  - amp ADSR + filter ADSR, LFO (rate/depth/target), glide
 *  - unison voices with detune spread, chord mode, arpeggiator
 *  - distortion (generic kinds), chorus, tempo delay, reverb
 *  - a library of original presets across bass / lead / pad /
 *    pluck / arp / keys / industrial / FX
 *  - record what you play into a saved synth song (notes + patch),
 *    play it back on its own lane while the grid/other tabs keep
 *    working, send it into a grid row, export WAV / MIDI.
 *
 * Pure Kotlin, no Android imports: unit-testable on the JVM.
 */

enum class SynthWave(val displayName: String) {
    SAW("Saw"), SQUARE("Square"), PULSE("Pulse"), SINE("Sine"),
    TRIANGLE("Triangle"), SUPERSAW("Supersaw"), FM("FM Bell"),
    HARMONIC("Harmonic"), WAVETABLE("Wavetable"), NOISE("Noise")
}

enum class SynthFilterType(val displayName: String) {
    LOWPASS("Low-pass (dark)"), BANDPASS("Band-pass (thin)"),
    HIGHPASS("High-pass (bright)")
}

enum class SynthLfoTarget(val displayName: String) {
    FILTER("Filter wobble"), PITCH("Pitch vibrato"),
    VOLUME("Volume tremolo"), PULSE("Pulse width")
}

enum class SynthChord(val displayName: String, val intervals: List<Int>) {
    OFF("Off (single notes)", listOf(0)),
    POWER("Power chord", listOf(0, 7, 12)),
    MINOR("Minor chord", listOf(0, 3, 7)),
    MAJOR("Major chord", listOf(0, 4, 7)),
    MINOR7("Minor 7 chord", listOf(0, 3, 7, 10)),
    OCTAVES("Octaves", listOf(0, 12, 24))
}

enum class SynthArpMode(val displayName: String) {
    OFF("Off"), UP("Up"), DOWN("Down"), UPDOWN("Up-down"),
    RANDOM("Random"), OCTAVE("Octave bounce")
}

/** How hard you have to hit a key for loud notes (V3.8). */
enum class SynthVelocityCurve(val displayName: String) {
    SOFT("Soft touch (easy loud)"), LINEAR("Normal"),
    HARD("Hard touch (needs a hit)"), FIXED("Fixed (always same)")
}

/** When glide/portamento slides between notes (V3.8). */
enum class SynthPortamento(val displayName: String) {
    OFF("Off"), ALWAYS("Always slide"),
    LEGATO("Legato (slide while holding)")
}

/** Step pattern over an arpeggio: gate/accent per step, 0 = rest. */
enum class SynthArpPattern(val displayName: String, val steps: List<Float>) {
    ALL("Every step", listOf(1f,1f,1f,1f,1f,1f,1f,1f)),
    OFFBEAT("Offbeat", listOf(0f,1f,0f,1f,0f,1f,0f,1f)),
    GALLOP("Gallop", listOf(1f,0f,0.8f,1f,0f,0.8f,1f,0.8f)),
    SPARSE("Sparse", listOf(1f,0f,0f,0.8f,0f,0f,1f,0f)),
    ACCENTS("Accents", listOf(1f,0.45f,0.6f,0.45f,0.9f,0.45f,0.6f,0.7f)),
    ECHO("Echo fade", listOf(1f,0.75f,0.55f,0.4f,0.3f,0.22f,0.16f,0.12f))
}

/** One synth sound: every knob, plain names, safe ranges. */
class SynthPatch(
    var name: String = "Init Synth",
    var category: String = "Lead",
    var wave1: SynthWave = SynthWave.SAW,
    var wave2: SynthWave = SynthWave.SQUARE,
    var osc2Semitones: Int = 0,
    var osc2DetuneCents: Double = 7.0,
    var oscMix: Float = 0.35f,          // 0 = osc1 only, 1 = osc2 only
    var pulseWidth: Float = 0.5f,       // 0.05..0.95
    var subLevel: Float = 0.25f,
    var noiseLevel: Float = 0f,
    var fmAmount: Float = 0.4f,
    var unisonVoices: Int = 1,          // 1..7
    var unisonDetune: Float = 0.35f,
    var octave: Int = 0,                // -2..2
    var glide: Float = 0f,              // 0..1 portamento
    var filterType: SynthFilterType = SynthFilterType.LOWPASS,
    var cutoff: Float = 0.72f,          // 0..1
    var resonance: Float = 0.3f,        // 0..1
    var filterEnvAmount: Float = 0.35f, // -1..1
    var keyTrack: Float = 0.5f,         // filter follows pitch
    var attack: Float = 0.01f,          // seconds-ish 0..2
    var decay: Float = 0.25f,
    var sustain: Float = 0.7f,          // 0..1
    var release: Float = 0.3f,
    var filterAttack: Float = 0.01f,
    var filterDecay: Float = 0.3f,
    var filterSustain: Float = 0.4f,
    var filterRelease: Float = 0.3f,
    var lfoRate: Float = 0.35f,         // 0..1 -> 0.05..14 Hz
    var lfoDepth: Float = 0f,
    var lfoTarget: SynthLfoTarget = SynthLfoTarget.FILTER,
    var distortion: Float = 0f,
    var distortionType: DistortionType = DistortionType.GRIT,
    var chorus: Float = 0.15f,
    var delay: Float = 0.12f,
    var reverb: Float = 0.2f,
    var volume: Float = 0.8f,
    var pan: Float = 0f,
    var chord: SynthChord = SynthChord.OFF,
    var arpMode: SynthArpMode = SynthArpMode.OFF,
    var arpRateSteps: Double = 0.5,     // arp note every half step etc.
    var transpose: Int = 0,             // -12..12 semitones
    var touchSensitivity: Float = 0.7f, // 0 fixed .. 1 full velocity
    // ---- V3.8 performance ----
    var wavetablePosition: Float = 0.5f, // 0 mellow .. 1 bright morph
    var detuneCents: Double = 0.0,       // whole-sound pitch offset
    var velocityCurve: SynthVelocityCurve = SynthVelocityCurve.LINEAR,
    var portamento: SynthPortamento = SynthPortamento.ALWAYS,
    var strumMs: Float = 0f,             // chord notes stagger, ms each
    var humanize: Float = 0f,            // 0..1 timing/velocity looseness
    var arpPattern: SynthArpPattern = SynthArpPattern.ALL,
    var aftertouchAmount: Float = 0.6f   // pressure opens filter/volume
) {
    fun copy(): SynthPatch = SynthPatch(
        name, category, wave1, wave2, osc2Semitones, osc2DetuneCents,
        oscMix, pulseWidth, subLevel, noiseLevel, fmAmount,
        unisonVoices, unisonDetune, octave, glide, filterType, cutoff,
        resonance, filterEnvAmount, keyTrack, attack, decay, sustain,
        release, filterAttack, filterDecay, filterSustain, filterRelease,
        lfoRate, lfoDepth, lfoTarget, distortion, distortionType,
        chorus, delay, reverb, volume, pan, chord, arpMode, arpRateSteps, transpose, touchSensitivity,
        wavetablePosition, detuneCents, velocityCurve, portamento,
        strumMs, humanize, arpPattern, aftertouchAmount
    )

    fun clampAll(): SynthPatch {
        osc2Semitones = osc2Semitones.coerceIn(-24, 24)
        osc2DetuneCents = if (osc2DetuneCents.isFinite()) osc2DetuneCents.coerceIn(-100.0, 100.0) else -100.0
        oscMix = if (oscMix.isFinite()) oscMix.coerceIn(0f, 1f) else 0f
        pulseWidth = if (pulseWidth.isFinite()) pulseWidth.coerceIn(0.05f, 0.95f) else 0.05f
        subLevel = if (subLevel.isFinite()) subLevel.coerceIn(0f, 1f) else 0f
        noiseLevel = if (noiseLevel.isFinite()) noiseLevel.coerceIn(0f, 1f) else 0f
        fmAmount = if (fmAmount.isFinite()) fmAmount.coerceIn(0f, 1f) else 0f
        unisonVoices = unisonVoices.coerceIn(1, 7)
        unisonDetune = if (unisonDetune.isFinite()) unisonDetune.coerceIn(0f, 1f) else 0f
        octave = octave.coerceIn(-2, 2)
        glide = if (glide.isFinite()) glide.coerceIn(0f, 1f) else 0f
        cutoff = if (cutoff.isFinite()) cutoff.coerceIn(0f, 1f) else 0.75f
        resonance = if (resonance.isFinite()) resonance.coerceIn(0f, 0.98f) else 0f
        filterEnvAmount = if (filterEnvAmount.isFinite()) filterEnvAmount.coerceIn(-1f, 1f) else -1f
        keyTrack = if (keyTrack.isFinite()) keyTrack.coerceIn(0f, 1f) else 0f
        attack = if (attack.isFinite()) attack.coerceIn(0.001f, 2f) else 0.001f
        decay = if (decay.isFinite()) decay.coerceIn(0.01f, 3f) else 0.01f
        sustain = if (sustain.isFinite()) sustain.coerceIn(0f, 1f) else 0f
        release = if (release.isFinite()) release.coerceIn(0.01f, 4f) else 0.01f
        filterAttack = if (filterAttack.isFinite()) filterAttack.coerceIn(0.001f, 2f) else 0.001f
        filterDecay = if (filterDecay.isFinite()) filterDecay.coerceIn(0.01f, 3f) else 0.01f
        filterSustain = if (filterSustain.isFinite()) filterSustain.coerceIn(0f, 1f) else 0f
        filterRelease = if (filterRelease.isFinite()) filterRelease.coerceIn(0.01f, 4f) else 0.01f
        lfoRate = if (lfoRate.isFinite()) lfoRate.coerceIn(0f, 1f) else 0f
        lfoDepth = if (lfoDepth.isFinite()) lfoDepth.coerceIn(0f, 1f) else 0f
        distortion = if (distortion.isFinite()) distortion.coerceIn(0f, 1f) else 0f
        chorus = if (chorus.isFinite()) chorus.coerceIn(0f, 1f) else 0f
        delay = if (delay.isFinite()) delay.coerceIn(0f, 1f) else 0f
        reverb = if (reverb.isFinite()) reverb.coerceIn(0f, 1f) else 0f
        volume = if (volume.isFinite()) volume.coerceIn(0f, 1.2f) else 0.85f
        pan = if (pan.isFinite()) pan.coerceIn(-1f, 1f) else -1f
        arpRateSteps = if (arpRateSteps.isFinite()) arpRateSteps.coerceIn(0.25, 4.0) else 1.0
        transpose = transpose.coerceIn(-12, 12)
        touchSensitivity = if (touchSensitivity.isFinite()) touchSensitivity.coerceIn(0f, 1f) else 0f
        wavetablePosition = if (wavetablePosition.isFinite()) wavetablePosition.coerceIn(0f, 1f) else 0f
        detuneCents = if (detuneCents.isFinite()) detuneCents.coerceIn(-1200.0, 1200.0) else -1200.0
        strumMs = if (strumMs.isFinite()) strumMs.coerceIn(0f, 250f) else 0f
        humanize = if (humanize.isFinite()) humanize.coerceIn(0f, 1f) else 0f
        aftertouchAmount = if (aftertouchAmount.isFinite()) aftertouchAmount.coerceIn(0f, 1f) else 0f
        return this
    }
}

object SynthPresets {
    private fun p(
        name: String, category: String,
        block: SynthPatch.() -> Unit
    ): SynthPatch = SynthPatch(name, category).apply(block).clampAll()

    val ALL: List<SynthPatch> = listOf(
        // ---- Bass ----
        p("Factory Reese Bass", "Bass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW
            osc2DetuneCents = 18.0; oscMix = 0.5f; subLevel = 0.5f
            cutoff = 0.45f; resonance = 0.45f; distortion = 0.35f
            sustain = 0.85f; octave = -1
        },
        p("Sub Pulse Bass", "Bass") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.TRIANGLE
            subLevel = 0.8f; cutoff = 0.5f; sustain = 0.9f; octave = -1
            attack = 0.005f; decay = 0.4f
        },
        p("Acid Squelch Bass", "Bass") {
            wave1 = SynthWave.SAW; oscMix = 0f; subLevel = 0.2f
            cutoff = 0.35f; resonance = 0.85f; filterEnvAmount = 0.8f
            filterDecay = 0.18f; glide = 0.45f; distortion = 0.25f
            distortionType = DistortionType.CRUNCH; octave = -1
        },
        p("Dark Club Bass", "Bass") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SINE
            osc2Semitones = -12; oscMix = 0.4f; subLevel = 0.6f
            cutoff = 0.55f; sustain = 0.8f; octave = -1; chorus = 0.05f
        },
        p("Growl Bass", "Bass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE
            osc2Semitones = 7; oscMix = 0.45f
            lfoTarget = SynthLfoTarget.FILTER; lfoDepth = 0.65f; lfoRate = 0.55f
            cutoff = 0.6f; resonance = 0.6f; distortion = 0.5f
            distortionType = DistortionType.FUZZ; octave = -1
        },
        p("Hollow Square Bass", "Bass") {
            wave1 = SynthWave.PULSE; pulseWidth = 0.25f; oscMix = 0.15f
            wave2 = SynthWave.SINE; subLevel = 0.45f; cutoff = 0.65f
            sustain = 0.75f; octave = -1
        },
        p("Terror Sub Drop", "Bass") {
            wave1 = SynthWave.SINE; subLevel = 1f; oscMix = 0f
            cutoff = 0.4f; sustain = 1f; release = 1.2f; octave = -2
            distortion = 0.15f
        },
        p("Rust Bass", "Bass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.NOISE
            oscMix = 0.18f; noiseLevel = 0.12f; cutoff = 0.5f
            distortion = 0.65f; distortionType = DistortionType.BITCRUSH
            sustain = 0.8f; octave = -1
        },
        // ---- Lead ----
        p("Cathedral Scream Lead", "Lead") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW
            unisonVoices = 5; unisonDetune = 0.5f; oscMix = 0.5f
            cutoff = 0.85f; reverb = 0.55f; delay = 0.3f
            sustain = 0.9f; release = 0.8f; glide = 0.2f
        },
        p("Supersaw Anthem", "Lead") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.SUPERSAW
            unisonVoices = 7; unisonDetune = 0.7f; oscMix = 0.5f
            cutoff = 0.9f; chorus = 0.35f; reverb = 0.4f; sustain = 0.9f
            chord = SynthChord.POWER
        },
        p("Glass Lead", "Lead") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; fmAmount = 0.55f
            oscMix = 0.3f; cutoff = 0.9f; delay = 0.35f; reverb = 0.45f
            sustain = 0.65f; release = 0.9f
        },
        p("Riot Lead", "Lead") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SAW
            osc2Semitones = 12; oscMix = 0.4f; cutoff = 0.8f
            distortion = 0.45f; distortionType = DistortionType.HARSH_CLIP
            sustain = 0.85f
        },
        p("Widow Lead", "Lead") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE
            osc2Semitones = 12; oscMix = 0.35f; glide = 0.55f
            lfoTarget = SynthLfoTarget.PITCH; lfoDepth = 0.25f; lfoRate = 0.45f
            reverb = 0.5f; delay = 0.25f; sustain = 0.9f
        },
        p("Neon Square Lead", "Lead") {
            wave1 = SynthWave.SQUARE; oscMix = 0.2f; wave2 = SynthWave.SQUARE
            osc2DetuneCents = 9.0; cutoff = 0.85f; chorus = 0.3f
            sustain = 0.8f
        },
        p("Siren Lead", "Lead") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.TRIANGLE; oscMix = 0.4f
            lfoTarget = SynthLfoTarget.PITCH; lfoDepth = 0.8f; lfoRate = 0.3f
            glide = 0.7f; sustain = 1f; reverb = 0.3f
        },
        p("Bitcrush Lead", "Lead") {
            wave1 = SynthWave.PULSE; pulseWidth = 0.35f; oscMix = 0.25f
            distortion = 0.7f; distortionType = DistortionType.BITCRUSH
            cutoff = 0.75f; sustain = 0.8f
        },
        // ---- Pad ----
        p("Crypt Pad", "Pad") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW
            unisonVoices = 5; unisonDetune = 0.45f; oscMix = 0.5f
            attack = 0.7f; decay = 1.2f; sustain = 0.8f; release = 1.8f
            cutoff = 0.45f; chorus = 0.5f; reverb = 0.65f
            chord = SynthChord.MINOR
        },
        p("Funeral Pad", "Pad") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE
            osc2Semitones = 12; oscMix = 0.4f; attack = 0.9f
            sustain = 0.85f; release = 2.2f; cutoff = 0.5f
            reverb = 0.7f; chord = SynthChord.MINOR7
        },
        p("Terror Choir Pad", "Pad") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SAW
            unisonVoices = 5; unisonDetune = 0.35f; oscMix = 0.45f
            attack = 0.5f; sustain = 0.85f; release = 1.6f
            filterType = SynthFilterType.BANDPASS; cutoff = 0.55f
            resonance = 0.55f; reverb = 0.6f; chord = SynthChord.MINOR
        },
        p("Moonlight Pad", "Pad") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.FM; fmAmount = 0.3f
            oscMix = 0.4f; attack = 0.6f; sustain = 0.8f; release = 2f
            chorus = 0.45f; reverb = 0.65f; delay = 0.25f
        },
        p("Dark Strings", "Pad") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW
            unisonVoices = 7; unisonDetune = 0.55f; oscMix = 0.5f
            attack = 0.35f; sustain = 0.85f; release = 1.2f
            cutoff = 0.55f; chorus = 0.4f; reverb = 0.5f
        },
        p("Ghost Pad", "Pad") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.SINE
            osc2DetuneCents = 14.0; oscMix = 0.5f; attack = 1.1f
            sustain = 0.9f; release = 2.5f; noiseLevel = 0.05f
            reverb = 0.75f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.3f; lfoRate = 0.2f
        },
        // ---- Pluck / Arp ----
        p("Crypt Pluck", "Pluck") {
            wave1 = SynthWave.SAW; oscMix = 0.25f; wave2 = SynthWave.SQUARE
            cutoff = 0.4f; filterEnvAmount = 0.85f; filterDecay = 0.22f
            decay = 0.35f; sustain = 0.15f; release = 0.4f
            delay = 0.3f; reverb = 0.35f
        },
        p("Glass Pluck", "Pluck") {
            wave1 = SynthWave.FM; fmAmount = 0.6f; oscMix = 0.2f
            decay = 0.5f; sustain = 0.1f; release = 0.7f
            delay = 0.4f; reverb = 0.5f
        },
        p("Factory Arp", "Arp") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SAW; oscMix = 0.4f
            cutoff = 0.65f; resonance = 0.5f; decay = 0.25f
            sustain = 0.3f; arpMode = SynthArpMode.UP; arpRateSteps = 0.5
            chord = SynthChord.MINOR; delay = 0.25f
        },
        p("Midnight Arp", "Arp") {
            wave1 = SynthWave.SAW; unisonVoices = 3; unisonDetune = 0.4f
            cutoff = 0.55f; filterEnvAmount = 0.6f; filterDecay = 0.2f
            decay = 0.3f; sustain = 0.25f; arpMode = SynthArpMode.UPDOWN
            arpRateSteps = 0.5; chord = SynthChord.MINOR7
            delay = 0.35f; reverb = 0.4f
        },
        p("Siren Arp", "Arp") {
            wave1 = SynthWave.PULSE; pulseWidth = 0.3f; oscMix = 0.3f
            cutoff = 0.8f; decay = 0.2f; sustain = 0.35f
            arpMode = SynthArpMode.OCTAVE; arpRateSteps = 0.25
            delay = 0.2f
        },
        p("Random Machine Arp", "Arp") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SQUARE
            oscMix = 0.4f; cutoff = 0.6f; decay = 0.22f; sustain = 0.3f
            arpMode = SynthArpMode.RANDOM; arpRateSteps = 0.5
            chord = SynthChord.MINOR; distortion = 0.25f
        },
        // ---- Keys ----
        p("Moonlit Piano Keys", "Keys") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE
            osc2Semitones = 12; oscMix = 0.25f; attack = 0.004f
            decay = 0.9f; sustain = 0.35f; release = 0.8f
            cutoff = 0.7f; reverb = 0.4f
        },
        p("Crypt Bell Keys", "Keys") {
            wave1 = SynthWave.FM; fmAmount = 0.75f; oscMix = 0.15f
            decay = 1.4f; sustain = 0.08f; release = 1.6f
            delay = 0.3f; reverb = 0.6f
        },
        p("Funeral Organ", "Keys") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE
            osc2Semitones = -12; oscMix = 0.45f; subLevel = 0.4f
            attack = 0.03f; sustain = 0.95f; release = 0.5f
            cutoff = 0.6f; reverb = 0.55f; chord = SynthChord.MINOR
        },
        p("Tape Keys", "Keys") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE
            oscMix = 0.35f; decay = 0.8f; sustain = 0.4f; release = 0.7f
            lfoTarget = SynthLfoTarget.PITCH; lfoDepth = 0.12f; lfoRate = 0.25f
            chorus = 0.35f; cutoff = 0.55f
        },
        p("Harpsichord Crypt", "Keys") {
            wave1 = SynthWave.PULSE; pulseWidth = 0.18f; oscMix = 0.3f
            wave2 = SynthWave.SAW; osc2Semitones = 12
            decay = 0.55f; sustain = 0.12f; release = 0.35f
            cutoff = 0.8f; reverb = 0.35f
        },
        // ---- Industrial / FX ----
        p("Factory Drone", "Industrial") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE
            osc2Semitones = 7; oscMix = 0.5f; subLevel = 0.5f
            attack = 0.8f; sustain = 1f; release = 2f; cutoff = 0.4f
            distortion = 0.55f; distortionType = DistortionType.FUZZ
            noiseLevel = 0.08f; octave = -1; reverb = 0.5f
        },
        p("Steam Hiss Synth", "Industrial") {
            wave1 = SynthWave.NOISE; wave2 = SynthWave.SINE; oscMix = 0.25f
            noiseLevel = 0.7f; filterType = SynthFilterType.BANDPASS
            cutoff = 0.7f; resonance = 0.6f; attack = 0.25f
            sustain = 0.8f; release = 1f
            lfoTarget = SynthLfoTarget.FILTER; lfoDepth = 0.5f; lfoRate = 0.4f
        },
        p("Metal Clang Synth", "Industrial") {
            wave1 = SynthWave.FM; fmAmount = 0.95f; wave2 = SynthWave.NOISE
            oscMix = 0.2f; noiseLevel = 0.25f; decay = 0.7f
            sustain = 0.05f; release = 0.9f; distortion = 0.35f
            distortionType = DistortionType.CRUNCH; reverb = 0.45f
        },
        p("Alarm Synth", "Industrial") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SQUARE
            osc2Semitones = 12; oscMix = 0.45f; sustain = 0.9f
            lfoTarget = SynthLfoTarget.PITCH; lfoDepth = 0.45f; lfoRate = 0.65f
            cutoff = 0.85f; distortion = 0.3f
        },
        p("Breakdown Chug Synth", "Industrial") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE
            osc2Semitones = -12; oscMix = 0.45f; subLevel = 0.55f
            cutoff = 0.5f; distortion = 0.7f
            distortionType = DistortionType.HARSH_CLIP; decay = 0.3f
            sustain = 0.55f; octave = -1
        },
        p("Comb Terror", "FX") {
            wave1 = SynthWave.SAW; unisonVoices = 3; unisonDetune = 0.25f
            filterType = SynthFilterType.BANDPASS; cutoff = 0.5f
            resonance = 0.9f; sustain = 0.85f; release = 1.1f
            lfoTarget = SynthLfoTarget.FILTER; lfoDepth = 0.7f; lfoRate = 0.5f
            reverb = 0.5f
        },
        p("Space Drone", "FX") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE
            osc2DetuneCents = 11.0; oscMix = 0.45f; attack = 1.4f
            sustain = 1f; release = 3f; chorus = 0.55f
            delay = 0.45f; reverb = 0.8f
        },
        p("Wobble Machine", "FX") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE; oscMix = 0.45f
            cutoff = 0.65f; resonance = 0.65f
            lfoTarget = SynthLfoTarget.FILTER; lfoDepth = 0.9f; lfoRate = 0.6f
            sustain = 0.9f; distortion = 0.35f; octave = -1
        },
        p("Pulse Ghost", "FX") {
            wave1 = SynthWave.PULSE; pulseWidth = 0.5f; oscMix = 0.2f
            lfoTarget = SynthLfoTarget.PULSE; lfoDepth = 0.8f; lfoRate = 0.35f
            attack = 0.4f; sustain = 0.85f; release = 1.4f
            chorus = 0.4f; reverb = 0.6f
        },

        // ---- Piano / Organ / Strings / Brass / Guitar / Choir ----
        // (the big keyboard tone families, all original recipes)
        p("Grand Hall Piano", "Piano") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.HARMONIC
            oscMix = 0.35f; attack = 0.003f; decay = 1.1f
            sustain = 0.3f; release = 0.9f; cutoff = 0.75f; reverb = 0.45f
        },
        p("Dark Pop Piano", "Piano") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE
            osc2Semitones = 12; oscMix = 0.3f; decay = 0.8f
            sustain = 0.35f; release = 0.6f; cutoff = 0.65f
            chorus = 0.15f; reverb = 0.3f
        },
        p("Electric Piano Glow", "Piano") {
            wave1 = SynthWave.FM; fmAmount = 0.35f; wave2 = SynthWave.SINE
            oscMix = 0.4f; decay = 1f; sustain = 0.35f; release = 0.8f
            chorus = 0.4f; reverb = 0.35f
        },
        p("Piano and Pad", "Piano") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SAW
            unisonVoices = 5; unisonDetune = 0.4f; oscMix = 0.45f
            attack = 0.02f; decay = 1.2f; sustain = 0.55f; release = 1.6f
            cutoff = 0.55f; chorus = 0.4f; reverb = 0.55f
            chord = SynthChord.MINOR
        },
        p("Chapel Organ", "Organ") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE
            osc2Semitones = -12; oscMix = 0.4f; subLevel = 0.35f
            attack = 0.04f; sustain = 0.95f; release = 0.7f
            cutoff = 0.6f; reverb = 0.65f
        },
        p("Rock Organ", "Organ") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SQUARE
            oscMix = 0.35f; attack = 0.01f; sustain = 0.92f
            release = 0.25f; cutoff = 0.75f; distortion = 0.3f
            distortionType = DistortionType.TUBE; chorus = 0.3f
        },
        p("Percussive Organ", "Organ") {
            wave1 = SynthWave.HARMONIC; oscMix = 0.2f
            attack = 0.003f; decay = 0.35f; sustain = 0.65f
            release = 0.3f; cutoff = 0.8f; reverb = 0.3f
        },
        p("String Ensemble", "Strings") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW
            unisonVoices = 7; unisonDetune = 0.6f; oscMix = 0.5f
            attack = 0.25f; sustain = 0.88f; release = 1.1f
            cutoff = 0.6f; chorus = 0.45f; reverb = 0.5f
        },
        p("Staccato Strings", "Strings") {
            wave1 = SynthWave.SAW; unisonVoices = 5; unisonDetune = 0.45f
            attack = 0.01f; decay = 0.3f; sustain = 0.2f; release = 0.35f
            cutoff = 0.7f; reverb = 0.4f
        },
        p("Pizzicato Strings", "Strings") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE
            oscMix = 0.3f; attack = 0.003f; decay = 0.28f
            sustain = 0.05f; release = 0.3f; cutoff = 0.65f
        },
        p("Synth Strings 80s", "Strings") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.SAW
            unisonVoices = 5; unisonDetune = 0.5f; oscMix = 0.45f
            attack = 0.3f; sustain = 0.9f; release = 1.3f
            cutoff = 0.5f; chorus = 0.55f; reverb = 0.45f
        },
        p("Dark Brass", "Brass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW
            osc2DetuneCents = 8.0; oscMix = 0.45f; attack = 0.06f
            sustain = 0.85f; release = 0.4f; cutoff = 0.45f
            filterEnvAmount = 0.65f; filterAttack = 0.05f
            filterDecay = 0.4f; reverb = 0.35f; chord = SynthChord.POWER
        },
        p("Synth Brass Stab", "Brass") {
            wave1 = SynthWave.SAW; unisonVoices = 3; unisonDetune = 0.3f
            attack = 0.01f; decay = 0.35f; sustain = 0.45f; release = 0.3f
            cutoff = 0.55f; filterEnvAmount = 0.8f; filterDecay = 0.25f
            chorus = 0.25f; chord = SynthChord.MINOR
        },
        p("Soft Horn", "Brass") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SAW
            oscMix = 0.4f; attack = 0.12f; sustain = 0.85f
            release = 0.6f; cutoff = 0.45f; reverb = 0.5f
        },
        p("Clean Guitar-ish", "Guitar") {
            wave1 = SynthWave.PULSE; pulseWidth = 0.3f; wave2 = SynthWave.TRIANGLE
            oscMix = 0.35f; attack = 0.004f; decay = 0.7f
            sustain = 0.25f; release = 0.5f; cutoff = 0.7f
            chorus = 0.25f; reverb = 0.3f
        },
        p("Distortion Guitar-ish", "Guitar") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE
            osc2Semitones = -12; oscMix = 0.4f; subLevel = 0.3f
            cutoff = 0.55f; distortion = 0.75f
            distortionType = DistortionType.CRUNCH; sustain = 0.7f
            chord = SynthChord.POWER; octave = -1
        },
        p("Muted Chug Guitar-ish", "Guitar") {
            wave1 = SynthWave.SAW; oscMix = 0.3f; wave2 = SynthWave.SQUARE
            cutoff = 0.4f; filterEnvAmount = 0.5f; filterDecay = 0.12f
            decay = 0.18f; sustain = 0.25f; release = 0.15f
            distortion = 0.65f; octave = -1
        },
        p("Choir Aahs", "Choir") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SAW
            unisonVoices = 5; unisonDetune = 0.3f; oscMix = 0.4f
            attack = 0.45f; sustain = 0.9f; release = 1.5f
            filterType = SynthFilterType.BANDPASS; cutoff = 0.5f
            resonance = 0.45f; chorus = 0.4f; reverb = 0.65f
            chord = SynthChord.MINOR
        },
        p("Dark Choir Oohs", "Choir") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.HARMONIC
            oscMix = 0.45f; attack = 0.6f; sustain = 0.9f
            release = 1.8f; cutoff = 0.45f; reverb = 0.7f
            lfoTarget = SynthLfoTarget.VOLUME; lfoDepth = 0.25f
            lfoRate = 0.22f
        },
        p("Flute-ish Lead", "Lead") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.TRIANGLE
            oscMix = 0.35f; noiseLevel = 0.06f; attack = 0.05f
            sustain = 0.9f; release = 0.4f; cutoff = 0.7f
            lfoTarget = SynthLfoTarget.PITCH; lfoDepth = 0.18f
            lfoRate = 0.5f; reverb = 0.4f
        },
        p("Clarinet-ish", "Lead") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SINE
            oscMix = 0.35f; attack = 0.04f; sustain = 0.88f
            release = 0.3f; cutoff = 0.45f; reverb = 0.35f
        },
        p("Music Box", "Keys") {
            wave1 = SynthWave.FM; fmAmount = 0.5f; oscMix = 0.1f
            decay = 1.2f; sustain = 0.03f; release = 1.4f
            delay = 0.35f; reverb = 0.55f; octave = 1
        },
        p("Vibraphone Glow", "Keys") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.FM; fmAmount = 0.25f
            oscMix = 0.35f; decay = 1.3f; sustain = 0.15f
            release = 1.5f; chorus = 0.35f; reverb = 0.5f
            lfoTarget = SynthLfoTarget.VOLUME; lfoDepth = 0.35f
            lfoRate = 0.45f
        },
        p("Harpsichord Bright", "Keys") {
            wave1 = SynthWave.PULSE; pulseWidth = 0.15f
            wave2 = SynthWave.SAW; osc2Semitones = 12; oscMix = 0.35f
            decay = 0.5f; sustain = 0.1f; release = 0.3f; cutoff = 0.85f
        },
        p("Dance Piano", "Piano") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SQUARE
            oscMix = 0.3f; decay = 0.45f; sustain = 0.3f; release = 0.35f
            cutoff = 0.8f; chorus = 0.2f; delay = 0.2f
            chord = SynthChord.MINOR
        },
        p("Trance Gate Synth", "Arp") {
            wave1 = SynthWave.SUPERSAW; unisonVoices = 5
            unisonDetune = 0.5f; cutoff = 0.75f; sustain = 0.9f
            arpMode = SynthArpMode.UP; arpRateSteps = 0.25
            chord = SynthChord.MINOR; delay = 0.3f; reverb = 0.4f
        },
        p("House Organ Bass", "Bass") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE
            osc2Semitones = -12; oscMix = 0.4f; subLevel = 0.5f
            decay = 0.4f; sustain = 0.6f; release = 0.25f
            cutoff = 0.6f; octave = -1
        },
        p("Finger Bass-ish", "Bass") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE
            oscMix = 0.35f; subLevel = 0.45f; attack = 0.004f
            decay = 0.5f; sustain = 0.55f; release = 0.3f
            cutoff = 0.6f; octave = -1
        },
        // ---- 260-sound expansion (Dec 15): 189 new original recipes ----
        p("Coffin Sub Bass", "Bass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.35f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 1; unisonDetune = 0.2f; octave = -1
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.32f
            resonance = 0.3f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.003f; decay = 0.25f; sustain = 0.55f
            release = 0.2f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; distortion = 0.18f
            distortionType = DistortionType.GRIT; chorus = 0.05f; delay = 0.0f
            reverb = 0.15f; volume = 0.65f; pan = -0.35f
        },
        p("EBM Stomp Bass", "Bass") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.475f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 3; unisonDetune = 0.521f; octave = -1
            glide = 0.271f; filterType = SynthFilterType.LOWPASS; cutoff = 0.47f
            resonance = 0.592f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.01f; decay = 0.512f; sustain = 0.917f
            release = 0.325f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; distortion = 0.748f
            distortionType = DistortionType.CRUNCH; chorus = 0.371f; delay = 0.208f
            reverb = 0.746f; volume = 0.725f; pan = 0.058f
        },
        p("Aggro Growl Bass", "Bass") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.6f; noiseLevel = 0.09f; fmAmount = 0.433f
            unisonVoices = 1; unisonDetune = 0.246f; octave = -1
            glide = 0.542f; filterType = SynthFilterType.LOWPASS; cutoff = 0.62f
            resonance = 0.342f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.017f; decay = 0.287f; sustain = 0.85f
            release = 0.45f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; distortion = 0.645f
            distortionType = DistortionType.FUZZ; chorus = 0.096f; delay = 0.417f
            reverb = 0.638f; volume = 0.8f; pan = -0.292f
        },
        p("Velvet Sub Bass", "Bass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.725f; noiseLevel = 0.07f; fmAmount = 0.167f
            unisonVoices = 3; unisonDetune = 0.567f; octave = -1
            glide = 0.108f; filterType = SynthFilterType.LOWPASS; cutoff = 0.38f
            resonance = 0.633f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.006f; decay = 0.55f; sustain = 0.783f
            release = 0.575f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f
        },
        p("Iron Pulse Bass", "Bass") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.TRIANGLE; osc2Semitones = 0
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.85f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 1; unisonDetune = 0.292f; octave = -1
            glide = 0.379f; filterType = SynthFilterType.LOWPASS; cutoff = 0.53f
            resonance = 0.383f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.013f; decay = 0.325f; sustain = 0.717f
            release = 0.7f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Night Drive Bass", "Bass") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.433f; noiseLevel = 0.03f; fmAmount = 0.5f
            unisonVoices = 3; unisonDetune = 0.613f; octave = -1
            glide = 0.65f; filterType = SynthFilterType.LOWPASS; cutoff = 0.68f
            resonance = 0.675f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 0.02f; decay = 0.587f; sustain = 0.65f
            release = 0.283f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; distortion = 0.335f
            distortionType = DistortionType.TUBE; chorus = 0.462f; delay = 0.5f
            reverb = 0.312f; volume = 0.7f; pan = 0.175f
        },
        p("Squelch Machine Bass", "Bass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -11.0; oscMix = 0.3f; pulseWidth = 0.302f
            subLevel = 0.558f; noiseLevel = 0.01f; fmAmount = 0.233f
            unisonVoices = 1; unisonDetune = 0.338f; octave = -1
            glide = 0.217f; filterType = SynthFilterType.LOWPASS; cutoff = 0.44f
            resonance = 0.425f; filterEnvAmount = -0.113f; keyTrack = 0.45f
            attack = 0.009f; decay = 0.362f; sustain = 0.583f
            release = 0.408f; filterAttack = 0.102f; filterDecay = 0.38f
            filterSustain = 0.196f; filterRelease = 0.617f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.312f; lfoRate = 0.33f; distortion = 0.232f
            distortionType = DistortionType.HARSH_CLIP; chorus = 0.188f; delay = 0.167f
            reverb = 0.204f; volume = 0.775f; pan = -0.175f
        },
        p("Hollow Tomb Bass", "Bass") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = 7.0; oscMix = 0.487f; pulseWidth = 0.728f
            subLevel = 0.683f; noiseLevel = 0.12f; fmAmount = 0.4f
            unisonVoices = 3; unisonDetune = 0.658f; octave = -1
            glide = 0.488f; filterType = SynthFilterType.LOWPASS; cutoff = 0.59f
            resonance = 0.717f; filterEnvAmount = 0.85f; keyTrack = 0.6f
            attack = 0.016f; decay = 0.625f; sustain = 0.95f
            release = 0.533f; filterAttack = 0.334f; filterDecay = 0.705f
            filterSustain = 0.7f; filterRelease = 0.867f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.692f; lfoRate = 0.593f; chorus = 0.508f
            delay = 0.375f; reverb = 0.8f; volume = 0.85f
            pan = 0.233f
        },
        p("Rubber Dark Bass", "Bass") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.188f; pulseWidth = 0.363f
            subLevel = 0.808f; noiseLevel = 0.1f; fmAmount = 0.133f
            unisonVoices = 1; unisonDetune = 0.383f; octave = -1
            glide = 0.054f; filterType = SynthFilterType.LOWPASS; cutoff = 0.35f
            resonance = 0.467f; filterEnvAmount = 0.675f; keyTrack = 0.75f
            attack = 0.004f; decay = 0.4f; sustain = 0.883f
            release = 0.658f; filterAttack = 0.135f; filterDecay = 0.185f
            filterSustain = 0.608f; filterRelease = 1.117f; distortion = 0.697f
            distortionType = DistortionType.CRUNCH; chorus = 0.233f; delay = 0.042f
            reverb = 0.692f; volume = 0.925f; pan = -0.117f
        },
        p("Sawtooth Menace Bass", "Bass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE; osc2Semitones = 7
            osc2DetuneCents = -7.0; oscMix = 0.375f; pulseWidth = 0.789f
            subLevel = 0.392f; noiseLevel = 0.08f; fmAmount = 0.3f
            unisonVoices = 3; unisonDetune = 0.704f; octave = -1
            glide = 0.325f; filterType = SynthFilterType.LOWPASS; cutoff = 0.5f
            resonance = 0.758f; filterEnvAmount = 0.5f; keyTrack = 0.25f
            attack = 0.011f; decay = 0.662f; sustain = 0.817f
            release = 0.242f; filterAttack = 0.367f; filterDecay = 0.51f
            filterSustain = 0.517f; filterRelease = 0.283f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.746f; lfoRate = 0.435f; distortion = 0.593f
            distortionType = DistortionType.FUZZ; chorus = 0.554f; delay = 0.25f
            reverb = 0.583f; volume = 0.675f; pan = 0.292f
        },
        p("Deep Pressure Bass", "Bass") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.TRIANGLE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.562f; pulseWidth = 0.424f
            subLevel = 0.517f; noiseLevel = 0.06f; fmAmount = 0.467f
            unisonVoices = 1; unisonDetune = 0.429f; octave = -1
            glide = 0.596f; filterType = SynthFilterType.LOWPASS; cutoff = 0.65f
            resonance = 0.508f; filterEnvAmount = 0.325f; keyTrack = 0.4f
            attack = 0.019f; decay = 0.438f; sustain = 0.75f
            release = 0.367f; filterAttack = 0.168f; filterDecay = 0.835f
            filterSustain = 0.425f; filterRelease = 0.533f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.421f; lfoRate = 0.698f; distortion = 0.49f
            distortionType = DistortionType.BITCRUSH; chorus = 0.279f; delay = 0.458f
            reverb = 0.475f; volume = 0.75f; pan = -0.058f
        },
        p("Gravel Bass", "Bass") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = -5
            osc2DetuneCents = 9.0; oscMix = 0.262f; pulseWidth = 0.85f
            subLevel = 0.642f; noiseLevel = 0.04f; fmAmount = 0.2f
            unisonVoices = 3; unisonDetune = 0.75f; octave = -1
            glide = 0.163f; filterType = SynthFilterType.LOWPASS; cutoff = 0.41f
            resonance = 0.8f; filterEnvAmount = 0.15f; keyTrack = 0.55f
            attack = 0.007f; decay = 0.7f; sustain = 0.683f
            release = 0.492f; filterAttack = 0.4f; filterDecay = 0.315f
            filterSustain = 0.333f; filterRelease = 0.783f; chorus = 0.6f
            delay = 0.125f; reverb = 0.367f; volume = 0.825f
            pan = 0.35f
        },
        p("Mono Club Bass", "Bass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = 13.0; oscMix = 0.45f; pulseWidth = 0.485f
            subLevel = 0.767f; noiseLevel = 0.02f; fmAmount = 0.367f
            unisonVoices = 1; unisonDetune = 0.475f; octave = -1
            glide = 0.433f; filterType = SynthFilterType.LOWPASS; cutoff = 0.56f
            resonance = 0.55f; filterEnvAmount = -0.025f; keyTrack = 0.7f
            attack = 0.014f; decay = 0.475f; sustain = 0.617f
            release = 0.617f; filterAttack = 0.202f; filterDecay = 0.64f
            filterSustain = 0.242f; filterRelease = 1.033f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.475f; lfoRate = 0.54f; distortion = 0.283f
            distortionType = DistortionType.TUBE; chorus = 0.325f; delay = 0.333f
            reverb = 0.258f; volume = 0.9f; pan = 0.0f
        },
        p("Wobble Tomb Bass", "Bass") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = 18.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.35f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 3; unisonDetune = 0.2f; octave = -1
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.32f
            resonance = 0.3f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.003f; decay = 0.25f; sustain = 0.55f
            release = 0.2f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.15f; lfoRate = 0.12f; distortion = 0.18f
            distortionType = DistortionType.HARSH_CLIP; chorus = 0.05f; delay = 0.0f
            reverb = 0.15f; volume = 0.65f; pan = -0.35f
        },
        p("Analog Dread Bass", "Bass") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -11.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.475f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 1; unisonDetune = 0.521f; octave = -1
            glide = 0.271f; filterType = SynthFilterType.LOWPASS; cutoff = 0.47f
            resonance = 0.592f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.01f; decay = 0.512f; sustain = 0.917f
            release = 0.325f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; distortion = 0.748f
            distortionType = DistortionType.GRIT; chorus = 0.371f; delay = 0.208f
            reverb = 0.746f; volume = 0.725f; pan = 0.058f
        },
        p("Pulse Hammer Bass", "Bass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE; osc2Semitones = 7
            osc2DetuneCents = 7.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.6f; noiseLevel = 0.09f; fmAmount = 0.433f
            unisonVoices = 3; unisonDetune = 0.246f; octave = -1
            glide = 0.542f; filterType = SynthFilterType.LOWPASS; cutoff = 0.62f
            resonance = 0.342f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.017f; decay = 0.287f; sustain = 0.85f
            release = 0.45f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.204f; lfoRate = 0.645f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f
        },
        p("Sub Cathedral Bass", "Bass") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.TRIANGLE; osc2Semitones = 0
            osc2DetuneCents = -14.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.725f; noiseLevel = 0.07f; fmAmount = 0.167f
            unisonVoices = 1; unisonDetune = 0.567f; octave = -1
            glide = 0.108f; filterType = SynthFilterType.LOWPASS; cutoff = 0.38f
            resonance = 0.633f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.006f; decay = 0.55f; sustain = 0.783f
            release = 0.575f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.583f; lfoRate = 0.225f; distortion = 0.542f
            distortionType = DistortionType.FUZZ; chorus = 0.417f; delay = 0.083f
            reverb = 0.529f; volume = 0.875f; pan = 0.117f
        },
        p("Fifth Shadow Bass", "Bass") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = -5
            osc2DetuneCents = -7.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.85f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 3; unisonDetune = 0.292f; octave = -1
            glide = 0.379f; filterType = SynthFilterType.LOWPASS; cutoff = 0.53f
            resonance = 0.383f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.013f; decay = 0.325f; sustain = 0.717f
            release = 0.7f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; distortion = 0.438f
            distortionType = DistortionType.BITCRUSH; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Banshee Lead", "Lead") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 1; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.6f
            resonance = 0.2f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.004f; decay = 0.3f; sustain = 0.65f
            release = 0.35f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; distortion = 0.18f
            distortionType = DistortionType.GRIT; chorus = 0.05f; delay = 0.0f
            reverb = 0.15f; volume = 0.65f; pan = -0.35f
        },
        p("Laser Funeral Lead", "Lead") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 3; unisonDetune = 0.521f; octave = 0
            glide = 0.271f; filterType = SynthFilterType.LOWPASS; cutoff = 0.746f
            resonance = 0.433f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.036f; decay = 0.65f; sustain = 0.925f
            release = 0.537f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; distortion = 0.748f
            distortionType = DistortionType.CRUNCH; chorus = 0.371f; delay = 0.208f
            reverb = 0.746f; volume = 0.725f; pan = 0.058f
        },
        p("Velvet Knife Lead", "Lead") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SQUARE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.433f
            unisonVoices = 5; unisonDetune = 0.246f; octave = 0
            glide = 0.542f; filterType = SynthFilterType.LOWPASS; cutoff = 0.892f
            resonance = 0.233f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.067f; decay = 0.35f; sustain = 0.875f
            release = 0.725f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; distortion = 0.645f
            distortionType = DistortionType.FUZZ; chorus = 0.096f; delay = 0.417f
            reverb = 0.638f; volume = 0.8f; pan = -0.292f
        },
        p("Ghost Siren Lead", "Lead") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.07f; fmAmount = 0.533f
            unisonVoices = 7; unisonDetune = 0.567f; octave = 0
            glide = 0.108f; filterType = SynthFilterType.LOWPASS; cutoff = 0.658f
            resonance = 0.467f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.017f; decay = 0.7f; sustain = 0.825f
            release = 0.913f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f
        },
        p("Chrome Widow Lead", "Lead") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SAW; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 1; unisonDetune = 0.292f; octave = 1
            glide = 0.379f; filterType = SynthFilterType.LOWPASS; cutoff = 0.804f
            resonance = 0.267f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.048f; decay = 0.4f; sustain = 0.775f
            release = 1.1f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Analog Scream Lead", "Lead") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.TRIANGLE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.067f; noiseLevel = 0.03f; fmAmount = 0.5f
            unisonVoices = 3; unisonDetune = 0.613f; octave = 0
            glide = 0.65f; filterType = SynthFilterType.LOWPASS; cutoff = 0.95f
            resonance = 0.5f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 0.08f; decay = 0.75f; sustain = 0.725f
            release = 0.475f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; distortion = 0.335f
            distortionType = DistortionType.TUBE; chorus = 0.462f; delay = 0.5f
            reverb = 0.312f; volume = 0.7f; pan = 0.175f
        },
        p("Frozen Star Lead", "Lead") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.3f; pulseWidth = 0.302f
            subLevel = 0.167f; noiseLevel = 0.01f; fmAmount = 0.233f
            unisonVoices = 5; unisonDetune = 0.338f; octave = 0
            glide = 0.217f; filterType = SynthFilterType.LOWPASS; cutoff = 0.717f
            resonance = 0.3f; filterEnvAmount = -0.113f; keyTrack = 0.45f
            attack = 0.029f; decay = 0.45f; sustain = 0.675f
            release = 0.663f; filterAttack = 0.102f; filterDecay = 0.38f
            filterSustain = 0.196f; filterRelease = 0.617f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.312f; lfoRate = 0.33f; distortion = 0.232f
            distortionType = DistortionType.HARSH_CLIP; chorus = 0.188f; delay = 0.167f
            reverb = 0.204f; volume = 0.775f; pan = -0.175f
        },
        p("Razor Choir Lead", "Lead") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.SAW; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.487f; pulseWidth = 0.728f
            subLevel = 0.267f; noiseLevel = 0.12f; fmAmount = 0.4f
            unisonVoices = 7; unisonDetune = 0.658f; octave = 0
            glide = 0.488f; filterType = SynthFilterType.LOWPASS; cutoff = 0.862f
            resonance = 0.533f; filterEnvAmount = 0.85f; keyTrack = 0.6f
            attack = 0.061f; decay = 0.8f; sustain = 0.95f
            release = 0.85f; filterAttack = 0.334f; filterDecay = 0.705f
            filterSustain = 0.7f; filterRelease = 0.867f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.692f; lfoRate = 0.593f; chorus = 0.508f
            delay = 0.375f; reverb = 0.8f; volume = 0.85f
            pan = 0.233f
        },
        p("Midnight Razor Lead", "Lead") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SQUARE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.188f; pulseWidth = 0.363f
            subLevel = 0.367f; noiseLevel = 0.1f; fmAmount = 0.133f
            unisonVoices = 1; unisonDetune = 0.383f; octave = 0
            glide = 0.054f; filterType = SynthFilterType.LOWPASS; cutoff = 0.629f
            resonance = 0.333f; filterEnvAmount = 0.675f; keyTrack = 0.75f
            attack = 0.01f; decay = 0.5f; sustain = 0.9f
            release = 1.038f; filterAttack = 0.135f; filterDecay = 0.185f
            filterSustain = 0.608f; filterRelease = 1.117f; distortion = 0.697f
            distortionType = DistortionType.CRUNCH; chorus = 0.233f; delay = 0.042f
            reverb = 0.692f; volume = 0.925f; pan = -0.117f
        },
        p("Pulse Phantom Lead", "Lead") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.375f; pulseWidth = 0.789f
            subLevel = 0.033f; noiseLevel = 0.08f; fmAmount = 0.7f
            unisonVoices = 3; unisonDetune = 0.704f; octave = 1
            glide = 0.325f; filterType = SynthFilterType.LOWPASS; cutoff = 0.775f
            resonance = 0.567f; filterEnvAmount = 0.5f; keyTrack = 0.25f
            attack = 0.042f; decay = 0.85f; sustain = 0.85f
            release = 0.412f; filterAttack = 0.367f; filterDecay = 0.51f
            filterSustain = 0.517f; filterRelease = 0.283f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.746f; lfoRate = 0.435f; distortion = 0.593f
            distortionType = DistortionType.FUZZ; chorus = 0.554f; delay = 0.25f
            reverb = 0.583f; volume = 0.675f; pan = 0.292f
        },
        p("Distant Alarm Lead", "Lead") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.562f; pulseWidth = 0.424f
            subLevel = 0.133f; noiseLevel = 0.06f; fmAmount = 0.467f
            unisonVoices = 5; unisonDetune = 0.429f; octave = 0
            glide = 0.596f; filterType = SynthFilterType.LOWPASS; cutoff = 0.921f
            resonance = 0.367f; filterEnvAmount = 0.325f; keyTrack = 0.4f
            attack = 0.074f; decay = 0.55f; sustain = 0.8f
            release = 0.6f; filterAttack = 0.168f; filterDecay = 0.835f
            filterSustain = 0.425f; filterRelease = 0.533f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.421f; lfoRate = 0.698f; distortion = 0.49f
            distortionType = DistortionType.BITCRUSH; chorus = 0.279f; delay = 0.458f
            reverb = 0.475f; volume = 0.75f; pan = -0.058f
        },
        p("Velour Lead", "Lead") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.TRIANGLE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.262f; pulseWidth = 0.85f
            subLevel = 0.233f; noiseLevel = 0.04f; fmAmount = 0.2f
            unisonVoices = 7; unisonDetune = 0.75f; octave = 0
            glide = 0.163f; filterType = SynthFilterType.LOWPASS; cutoff = 0.688f
            resonance = 0.6f; filterEnvAmount = 0.15f; keyTrack = 0.55f
            attack = 0.023f; decay = 0.9f; sustain = 0.75f
            release = 0.788f; filterAttack = 0.4f; filterDecay = 0.315f
            filterSustain = 0.333f; filterRelease = 0.783f; chorus = 0.6f
            delay = 0.125f; reverb = 0.367f; volume = 0.825f
            pan = 0.35f
        },
        p("Iron Butterfly Lead", "Lead") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.45f; pulseWidth = 0.485f
            subLevel = 0.333f; noiseLevel = 0.02f; fmAmount = 0.367f
            unisonVoices = 1; unisonDetune = 0.475f; octave = 0
            glide = 0.433f; filterType = SynthFilterType.LOWPASS; cutoff = 0.833f
            resonance = 0.4f; filterEnvAmount = -0.025f; keyTrack = 0.7f
            attack = 0.055f; decay = 0.6f; sustain = 0.7f
            release = 0.975f; filterAttack = 0.202f; filterDecay = 0.64f
            filterSustain = 0.242f; filterRelease = 1.033f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.475f; lfoRate = 0.54f; distortion = 0.283f
            distortionType = DistortionType.TUBE; chorus = 0.325f; delay = 0.333f
            reverb = 0.258f; volume = 0.9f; pan = 0.0f
        },
        p("Hollow Crown Lead", "Lead") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.SAW; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 3; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.6f
            resonance = 0.2f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.004f; decay = 0.3f; sustain = 0.65f
            release = 0.35f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.15f; lfoRate = 0.12f; distortion = 0.18f
            distortionType = DistortionType.HARSH_CLIP; chorus = 0.05f; delay = 0.0f
            reverb = 0.15f; volume = 0.65f; pan = -0.35f
        },
        p("Static Angel Lead", "Lead") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SQUARE; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 5; unisonDetune = 0.521f; octave = 1
            glide = 0.271f; filterType = SynthFilterType.LOWPASS; cutoff = 0.746f
            resonance = 0.433f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.036f; decay = 0.65f; sustain = 0.925f
            release = 0.537f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; distortion = 0.748f
            distortionType = DistortionType.GRIT; chorus = 0.371f; delay = 0.208f
            reverb = 0.746f; volume = 0.725f; pan = 0.058f
        },
        p("Dagger Lead", "Lead") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.867f
            unisonVoices = 7; unisonDetune = 0.246f; octave = 0
            glide = 0.542f; filterType = SynthFilterType.LOWPASS; cutoff = 0.892f
            resonance = 0.233f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.067f; decay = 0.35f; sustain = 0.875f
            release = 0.725f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.204f; lfoRate = 0.645f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f
        },
        p("Moon Razor Lead", "Lead") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.07f; fmAmount = 0.167f
            unisonVoices = 1; unisonDetune = 0.567f; octave = 0
            glide = 0.108f; filterType = SynthFilterType.LOWPASS; cutoff = 0.658f
            resonance = 0.467f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.017f; decay = 0.7f; sustain = 0.825f
            release = 0.913f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.583f; lfoRate = 0.225f; distortion = 0.542f
            distortionType = DistortionType.FUZZ; chorus = 0.417f; delay = 0.083f
            reverb = 0.529f; volume = 0.875f; pan = 0.117f
        },
        p("Cathedral Laser Lead", "Lead") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.TRIANGLE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 3; unisonDetune = 0.292f; octave = 0
            glide = 0.379f; filterType = SynthFilterType.LOWPASS; cutoff = 0.804f
            resonance = 0.267f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.048f; decay = 0.4f; sustain = 0.775f
            release = 1.1f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; distortion = 0.438f
            distortionType = DistortionType.BITCRUSH; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Emo Heart Lead", "Lead") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.067f; noiseLevel = 0.03f; fmAmount = 0.5f
            unisonVoices = 5; unisonDetune = 0.613f; octave = 0
            glide = 0.65f; filterType = SynthFilterType.LOWPASS; cutoff = 0.95f
            resonance = 0.5f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 0.08f; decay = 0.75f; sustain = 0.725f
            release = 0.475f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.638f; lfoRate = 0.75f; distortion = 0.335f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.462f; delay = 0.5f
            reverb = 0.312f; volume = 0.7f; pan = 0.175f
        },
        p("Black Velvet Pad", "Pad") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 3; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.35f
            resonance = 0.2f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.35f; decay = 0.8f; sustain = 0.7f
            release = 1.2f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f; chord = SynthChord.MINOR
        },
        p("Ashes Pad", "Pad") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 5; unisonDetune = 0.521f; octave = 0
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.475f
            resonance = 0.433f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.787f; decay = 1.383f; sustain = 0.929f
            release = 1.65f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; chorus = 0.371f
            delay = 0.208f; reverb = 0.746f; volume = 0.725f
            pan = 0.058f; chord = SynthChord.MINOR7
        },
        p("Frozen Cathedral Pad", "Pad") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.433f
            unisonVoices = 7; unisonDetune = 0.246f; octave = 0
            glide = 0.167f; filterType = SynthFilterType.LOWPASS; cutoff = 0.6f
            resonance = 0.233f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 1.225f; decay = 0.883f; sustain = 0.887f
            release = 2.1f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f
        },
        p("Slow Drowning Pad", "Pad") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.FM; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.07f; fmAmount = 0.533f
            unisonVoices = 3; unisonDetune = 0.567f; octave = 0
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.4f
            resonance = 0.467f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.525f; decay = 1.467f; sustain = 0.846f
            release = 2.55f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f; chord = SynthChord.OCTAVES
        },
        p("Velvet Fog Pad", "Pad") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.TRIANGLE; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 5; unisonDetune = 0.292f; octave = 0
            glide = 0.117f; filterType = SynthFilterType.LOWPASS; cutoff = 0.525f
            resonance = 0.267f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.962f; decay = 0.967f; sustain = 0.804f
            release = 3.0f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
            chord = SynthChord.MINOR
        },
        p("Iron Mist Pad", "Pad") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SINE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.067f; noiseLevel = 0.03f; fmAmount = 0.5f
            unisonVoices = 7; unisonDetune = 0.613f; octave = 0
            glide = 0.2f; filterType = SynthFilterType.LOWPASS; cutoff = 0.65f
            resonance = 0.5f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 1.4f; decay = 1.55f; sustain = 0.762f
            release = 1.5f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; chorus = 0.462f
            delay = 0.5f; reverb = 0.312f; volume = 0.7f
            pan = 0.175f
        },
        p("Dusk Prayer Pad", "Pad") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.3f; pulseWidth = 0.302f
            subLevel = 0.167f; noiseLevel = 0.01f; fmAmount = 0.233f
            unisonVoices = 3; unisonDetune = 0.338f; octave = 0
            glide = 0.067f; filterType = SynthFilterType.LOWPASS; cutoff = 0.45f
            resonance = 0.3f; filterEnvAmount = -0.113f; keyTrack = 0.45f
            attack = 0.7f; decay = 1.05f; sustain = 0.721f
            release = 1.95f; filterAttack = 0.102f; filterDecay = 0.38f
            filterSustain = 0.196f; filterRelease = 0.617f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.312f; lfoRate = 0.33f; chorus = 0.188f
            delay = 0.167f; reverb = 0.204f; volume = 0.775f
            pan = -0.175f; chord = SynthChord.MINOR
        },
        p("Hollow Heaven Pad", "Pad") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.487f; pulseWidth = 0.728f
            subLevel = 0.267f; noiseLevel = 0.12f; fmAmount = 0.4f
            unisonVoices = 5; unisonDetune = 0.658f; octave = 0
            glide = 0.15f; filterType = SynthFilterType.LOWPASS; cutoff = 0.575f
            resonance = 0.533f; filterEnvAmount = 0.85f; keyTrack = 0.6f
            attack = 1.137f; decay = 1.633f; sustain = 0.95f
            release = 2.4f; filterAttack = 0.334f; filterDecay = 0.705f
            filterSustain = 0.7f; filterRelease = 0.867f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.692f; lfoRate = 0.593f; chorus = 0.508f
            delay = 0.375f; reverb = 0.8f; volume = 0.85f
            pan = 0.233f; chord = SynthChord.OCTAVES
        },
        p("Static Snow Pad", "Pad") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.188f; pulseWidth = 0.363f
            subLevel = 0.367f; noiseLevel = 0.1f; fmAmount = 0.133f
            unisonVoices = 7; unisonDetune = 0.383f; octave = 0
            glide = 0.017f; filterType = SynthFilterType.LOWPASS; cutoff = 0.375f
            resonance = 0.333f; filterEnvAmount = 0.675f; keyTrack = 0.75f
            attack = 0.437f; decay = 1.133f; sustain = 0.908f
            release = 2.85f; filterAttack = 0.135f; filterDecay = 0.185f
            filterSustain = 0.608f; filterRelease = 1.117f; chorus = 0.233f
            delay = 0.042f; reverb = 0.692f; volume = 0.925f
            pan = -0.117f
        },
        p("Deep Water Pad", "Pad") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.FM; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.375f; pulseWidth = 0.789f
            subLevel = 0.033f; noiseLevel = 0.08f; fmAmount = 0.7f
            unisonVoices = 3; unisonDetune = 0.704f; octave = 0
            glide = 0.1f; filterType = SynthFilterType.LOWPASS; cutoff = 0.5f
            resonance = 0.567f; filterEnvAmount = 0.5f; keyTrack = 0.25f
            attack = 0.875f; decay = 1.717f; sustain = 0.867f
            release = 1.35f; filterAttack = 0.367f; filterDecay = 0.51f
            filterSustain = 0.517f; filterRelease = 0.283f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.746f; lfoRate = 0.435f; distortion = 0.593f
            distortionType = DistortionType.FUZZ; chorus = 0.554f; delay = 0.25f
            reverb = 0.583f; volume = 0.675f; pan = 0.292f
            chord = SynthChord.MINOR7
        },
        p("Candle Smoke Pad", "Pad") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.TRIANGLE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.562f; pulseWidth = 0.424f
            subLevel = 0.133f; noiseLevel = 0.06f; fmAmount = 0.467f
            unisonVoices = 5; unisonDetune = 0.429f; octave = 0
            glide = 0.183f; filterType = SynthFilterType.LOWPASS; cutoff = 0.625f
            resonance = 0.367f; filterEnvAmount = 0.325f; keyTrack = 0.4f
            attack = 1.312f; decay = 1.217f; sustain = 0.825f
            release = 1.8f; filterAttack = 0.168f; filterDecay = 0.835f
            filterSustain = 0.425f; filterRelease = 0.533f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.421f; lfoRate = 0.698f; chorus = 0.279f
            delay = 0.458f; reverb = 0.475f; volume = 0.75f
            pan = -0.058f; chord = SynthChord.MINOR
        },
        p("Night Garden Pad", "Pad") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SINE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.262f; pulseWidth = 0.85f
            subLevel = 0.233f; noiseLevel = 0.04f; fmAmount = 0.2f
            unisonVoices = 7; unisonDetune = 0.75f; octave = 0
            glide = 0.05f; filterType = SynthFilterType.LOWPASS; cutoff = 0.425f
            resonance = 0.6f; filterEnvAmount = 0.15f; keyTrack = 0.55f
            attack = 0.612f; decay = 1.8f; sustain = 0.783f
            release = 2.25f; filterAttack = 0.4f; filterDecay = 0.315f
            filterSustain = 0.333f; filterRelease = 0.783f; chorus = 0.6f
            delay = 0.125f; reverb = 0.367f; volume = 0.825f
            pan = 0.35f
        },
        p("Glass Tomb Pad", "Pad") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.45f; pulseWidth = 0.485f
            subLevel = 0.333f; noiseLevel = 0.02f; fmAmount = 0.367f
            unisonVoices = 3; unisonDetune = 0.475f; octave = 0
            glide = 0.133f; filterType = SynthFilterType.LOWPASS; cutoff = 0.55f
            resonance = 0.4f; filterEnvAmount = -0.025f; keyTrack = 0.7f
            attack = 1.05f; decay = 1.3f; sustain = 0.742f
            release = 2.7f; filterAttack = 0.202f; filterDecay = 0.64f
            filterSustain = 0.242f; filterRelease = 1.033f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.475f; lfoRate = 0.54f; chorus = 0.325f
            delay = 0.333f; reverb = 0.258f; volume = 0.9f
            pan = 0.0f; chord = SynthChord.MINOR
        },
        p("Slow Machine Pad", "Pad") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 5; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.35f
            resonance = 0.2f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.35f; decay = 0.8f; sustain = 0.7f
            release = 1.2f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f; chord = SynthChord.MINOR7
        },
        p("Winter Veil Pad", "Pad") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 7; unisonDetune = 0.521f; octave = 0
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.475f
            resonance = 0.433f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.787f; decay = 1.383f; sustain = 0.929f
            release = 1.65f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; distortion = 0.748f
            distortionType = DistortionType.GRIT; chorus = 0.371f; delay = 0.208f
            reverb = 0.746f; volume = 0.725f; pan = 0.058f
        },
        p("Dread Bloom Pad", "Pad") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.FM; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.867f
            unisonVoices = 3; unisonDetune = 0.246f; octave = 0
            glide = 0.167f; filterType = SynthFilterType.LOWPASS; cutoff = 0.6f
            resonance = 0.233f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 1.225f; decay = 0.883f; sustain = 0.887f
            release = 2.1f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.204f; lfoRate = 0.645f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f; chord = SynthChord.OCTAVES
        },
        p("Widow Ensemble Strings", "Strings") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 5; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.45f
            resonance = 0.15f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.08f; decay = 0.5f; sustain = 0.7f
            release = 0.7f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f
        },
        p("Frozen Strings", "Strings") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 7; unisonDetune = 0.521f; octave = 0
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.575f
            resonance = 0.325f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.255f; decay = 0.908f; sustain = 0.902f
            release = 0.975f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; chorus = 0.371f
            delay = 0.208f; reverb = 0.746f; volume = 0.725f
            pan = 0.058f
        },
        p("Candlelit Strings", "Strings") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.TRIANGLE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.433f
            unisonVoices = 5; unisonDetune = 0.246f; octave = 0
            glide = 0.167f; filterType = SynthFilterType.LOWPASS; cutoff = 0.7f
            resonance = 0.175f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.43f; decay = 0.558f; sustain = 0.865f
            release = 1.25f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f
        },
        p("Iron Curtain Strings", "Strings") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SAW; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.07f; fmAmount = 0.167f
            unisonVoices = 7; unisonDetune = 0.567f; octave = 0
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.5f
            resonance = 0.35f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.15f; decay = 0.967f; sustain = 0.828f
            release = 1.525f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f
        },
        p("Slow Funeral Strings", "Strings") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 5; unisonDetune = 0.292f; octave = 0
            glide = 0.117f; filterType = SynthFilterType.LOWPASS; cutoff = 0.625f
            resonance = 0.2f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.325f; decay = 0.617f; sustain = 0.792f
            release = 1.8f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Glass Strings", "Strings") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.SAW; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.067f; noiseLevel = 0.03f; fmAmount = 0.5f
            unisonVoices = 7; unisonDetune = 0.613f; octave = 0
            glide = 0.2f; filterType = SynthFilterType.LOWPASS; cutoff = 0.75f
            resonance = 0.375f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 0.5f; decay = 1.025f; sustain = 0.755f
            release = 0.883f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; chorus = 0.462f
            delay = 0.5f; reverb = 0.312f; volume = 0.7f
            pan = 0.175f
        },
        p("Night Strings", "Strings") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.TRIANGLE; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.3f; pulseWidth = 0.302f
            subLevel = 0.167f; noiseLevel = 0.01f; fmAmount = 0.233f
            unisonVoices = 5; unisonDetune = 0.338f; octave = 0
            glide = 0.067f; filterType = SynthFilterType.LOWPASS; cutoff = 0.55f
            resonance = 0.225f; filterEnvAmount = -0.113f; keyTrack = 0.45f
            attack = 0.22f; decay = 0.675f; sustain = 0.718f
            release = 1.158f; filterAttack = 0.102f; filterDecay = 0.38f
            filterSustain = 0.196f; filterRelease = 0.617f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.312f; lfoRate = 0.33f; chorus = 0.188f
            delay = 0.167f; reverb = 0.204f; volume = 0.775f
            pan = -0.175f
        },
        p("Velvet Strings", "Strings") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SAW; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.487f; pulseWidth = 0.728f
            subLevel = 0.267f; noiseLevel = 0.12f; fmAmount = 0.4f
            unisonVoices = 7; unisonDetune = 0.658f; octave = 0
            glide = 0.15f; filterType = SynthFilterType.LOWPASS; cutoff = 0.675f
            resonance = 0.4f; filterEnvAmount = 0.85f; keyTrack = 0.6f
            attack = 0.395f; decay = 1.083f; sustain = 0.92f
            release = 1.433f; filterAttack = 0.334f; filterDecay = 0.705f
            filterSustain = 0.7f; filterRelease = 0.867f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.692f; lfoRate = 0.593f; chorus = 0.508f
            delay = 0.375f; reverb = 0.8f; volume = 0.85f
            pan = 0.233f
        },
        p("Trembling Strings", "Strings") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.188f; pulseWidth = 0.363f
            subLevel = 0.367f; noiseLevel = 0.1f; fmAmount = 0.133f
            unisonVoices = 5; unisonDetune = 0.383f; octave = 0
            glide = 0.017f; filterType = SynthFilterType.LOWPASS; cutoff = 0.475f
            resonance = 0.25f; filterEnvAmount = 0.675f; keyTrack = 0.75f
            attack = 0.115f; decay = 0.733f; sustain = 0.883f
            release = 1.708f; filterAttack = 0.135f; filterDecay = 0.185f
            filterSustain = 0.608f; filterRelease = 1.117f; chorus = 0.233f
            delay = 0.042f; reverb = 0.692f; volume = 0.925f
            pan = -0.117f
        },
        p("Cathedral Strings", "Strings") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.375f; pulseWidth = 0.789f
            subLevel = 0.033f; noiseLevel = 0.08f; fmAmount = 0.3f
            unisonVoices = 7; unisonDetune = 0.704f; octave = 0
            glide = 0.1f; filterType = SynthFilterType.LOWPASS; cutoff = 0.6f
            resonance = 0.425f; filterEnvAmount = 0.5f; keyTrack = 0.25f
            attack = 0.29f; decay = 1.142f; sustain = 0.847f
            release = 0.792f; filterAttack = 0.367f; filterDecay = 0.51f
            filterSustain = 0.517f; filterRelease = 0.283f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.746f; lfoRate = 0.435f; distortion = 0.593f
            distortionType = DistortionType.FUZZ; chorus = 0.554f; delay = 0.25f
            reverb = 0.583f; volume = 0.675f; pan = 0.292f
        },
        p("Ash Choir", "Choir") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 3; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.38f
            resonance = 0.35f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.3f; decay = 0.8f; sustain = 0.75f
            release = 1.2f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f; chord = SynthChord.MINOR
        },
        p("Frozen Choir", "Choir") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.HARMONIC; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 5; unisonDetune = 0.521f; octave = 0
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.472f
            resonance = 0.525f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.55f; decay = 1.267f; sustain = 0.933f
            release = 1.55f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; chorus = 0.371f
            delay = 0.208f; reverb = 0.746f; volume = 0.725f
            pan = 0.058f; chord = SynthChord.MINOR7
        },
        p("Distant Chapel Choir", "Choir") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.HARMONIC; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.433f
            unisonVoices = 7; unisonDetune = 0.246f; octave = 0
            glide = 0.167f; filterType = SynthFilterType.BANDPASS; cutoff = 0.563f
            resonance = 0.375f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.8f; decay = 0.867f; sustain = 0.9f
            release = 1.9f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f
        },
        p("Iron Choir", "Choir") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.07f; fmAmount = 0.167f
            unisonVoices = 3; unisonDetune = 0.567f; octave = 0
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.417f
            resonance = 0.55f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.4f; decay = 1.333f; sustain = 0.867f
            release = 2.25f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f; chord = SynthChord.MAJOR
        },
        p("Whisper Choir", "Choir") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SAW; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 5; unisonDetune = 0.292f; octave = 0
            glide = 0.117f; filterType = SynthFilterType.HIGHPASS; cutoff = 0.508f
            resonance = 0.4f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.65f; decay = 0.933f; sustain = 0.833f
            release = 2.6f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
            chord = SynthChord.OCTAVES
        },
        p("Night Mass Choir", "Choir") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.HARMONIC; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.067f; noiseLevel = 0.03f; fmAmount = 0.5f
            unisonVoices = 7; unisonDetune = 0.613f; octave = 0
            glide = 0.2f; filterType = SynthFilterType.LOWPASS; cutoff = 0.6f
            resonance = 0.575f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 0.9f; decay = 1.4f; sustain = 0.8f
            release = 1.433f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; chorus = 0.462f
            delay = 0.5f; reverb = 0.312f; volume = 0.7f
            pan = 0.175f
        },
        p("Glass Choir", "Choir") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.HARMONIC; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.3f; pulseWidth = 0.302f
            subLevel = 0.167f; noiseLevel = 0.01f; fmAmount = 0.233f
            unisonVoices = 3; unisonDetune = 0.338f; octave = 0
            glide = 0.067f; filterType = SynthFilterType.LOWPASS; cutoff = 0.453f
            resonance = 0.425f; filterEnvAmount = -0.113f; keyTrack = 0.45f
            attack = 0.5f; decay = 1.0f; sustain = 0.767f
            release = 1.783f; filterAttack = 0.102f; filterDecay = 0.38f
            filterSustain = 0.196f; filterRelease = 0.617f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.312f; lfoRate = 0.33f; chorus = 0.188f
            delay = 0.167f; reverb = 0.204f; volume = 0.775f
            pan = -0.175f; chord = SynthChord.MINOR7
        },
        p("Slow Dread Choir", "Choir") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.487f; pulseWidth = 0.728f
            subLevel = 0.267f; noiseLevel = 0.12f; fmAmount = 0.4f
            unisonVoices = 5; unisonDetune = 0.658f; octave = 0
            glide = 0.15f; filterType = SynthFilterType.BANDPASS; cutoff = 0.545f
            resonance = 0.6f; filterEnvAmount = 0.85f; keyTrack = 0.6f
            attack = 0.75f; decay = 1.467f; sustain = 0.95f
            release = 2.133f; filterAttack = 0.334f; filterDecay = 0.705f
            filterSustain = 0.7f; filterRelease = 0.867f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.692f; lfoRate = 0.593f; chorus = 0.508f
            delay = 0.375f; reverb = 0.8f; volume = 0.85f
            pan = 0.233f; chord = SynthChord.POWER
        },
        p("Velvet Choir", "Choir") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.188f; pulseWidth = 0.363f
            subLevel = 0.367f; noiseLevel = 0.1f; fmAmount = 0.133f
            unisonVoices = 7; unisonDetune = 0.383f; octave = 0
            glide = 0.017f; filterType = SynthFilterType.LOWPASS; cutoff = 0.398f
            resonance = 0.45f; filterEnvAmount = 0.675f; keyTrack = 0.75f
            attack = 0.35f; decay = 1.067f; sustain = 0.917f
            release = 2.483f; filterAttack = 0.135f; filterDecay = 0.185f
            filterSustain = 0.608f; filterRelease = 1.117f; chorus = 0.233f
            delay = 0.042f; reverb = 0.692f; volume = 0.925f
            pan = -0.117f
        },
        p("Stone Angel Choir", "Choir") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.HARMONIC; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.375f; pulseWidth = 0.789f
            subLevel = 0.033f; noiseLevel = 0.08f; fmAmount = 0.3f
            unisonVoices = 3; unisonDetune = 0.704f; octave = 0
            glide = 0.1f; filterType = SynthFilterType.HIGHPASS; cutoff = 0.49f
            resonance = 0.625f; filterEnvAmount = 0.5f; keyTrack = 0.25f
            attack = 0.6f; decay = 1.533f; sustain = 0.883f
            release = 1.317f; filterAttack = 0.367f; filterDecay = 0.51f
            filterSustain = 0.517f; filterRelease = 0.283f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.746f; lfoRate = 0.435f; distortion = 0.593f
            distortionType = DistortionType.FUZZ; chorus = 0.554f; delay = 0.25f
            reverb = 0.583f; volume = 0.675f; pan = 0.292f
            chord = SynthChord.OCTAVES
        },
        p("Funeral Bell", "Bells") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.45f
            unisonVoices = 1; unisonDetune = 0.2f; octave = 1
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.65f
            resonance = 0.1f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.002f; decay = 0.7f; sustain = 0.02f
            release = 0.9f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f
        },
        p("Glass Coffin Bell", "Bells") {
            wave1 = SynthWave.FM; wave2 = SynthWave.TRIANGLE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.658f
            unisonVoices = 3; unisonDetune = 0.521f; octave = 1
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.775f
            resonance = 0.275f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.005f; decay = 1.575f; sustain = 0.139f
            release = 1.375f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; chorus = 0.371f
            delay = 0.208f; reverb = 0.746f; volume = 0.725f
            pan = 0.058f
        },
        p("Frozen Bell", "Bells") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.FM; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.867f
            unisonVoices = 1; unisonDetune = 0.246f; octave = 1
            glide = 0.167f; filterType = SynthFilterType.LOWPASS; cutoff = 0.9f
            resonance = 0.125f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.009f; decay = 0.825f; sustain = 0.118f
            release = 1.85f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f
        },
        p("Iron Chapel Bell", "Bells") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.FM; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.07f; fmAmount = 0.533f
            unisonVoices = 3; unisonDetune = 0.567f; octave = 1
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.7f
            resonance = 0.3f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.003f; decay = 1.7f; sustain = 0.096f
            release = 2.325f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f
        },
        p("Distant Tower Bell", "Bells") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.05f; fmAmount = 0.742f
            unisonVoices = 1; unisonDetune = 0.292f; octave = 2
            glide = 0.117f; filterType = SynthFilterType.LOWPASS; cutoff = 0.825f
            resonance = 0.15f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.007f; decay = 0.95f; sustain = 0.074f
            release = 2.8f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Crystal Tomb Bell", "Bells") {
            wave1 = SynthWave.FM; wave2 = SynthWave.TRIANGLE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.067f; noiseLevel = 0.03f; fmAmount = 0.95f
            unisonVoices = 3; unisonDetune = 0.613f; octave = 1
            glide = 0.2f; filterType = SynthFilterType.LOWPASS; cutoff = 0.95f
            resonance = 0.325f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 0.01f; decay = 1.825f; sustain = 0.053f
            release = 1.217f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; chorus = 0.462f
            delay = 0.5f; reverb = 0.312f; volume = 0.7f
            pan = 0.175f
        },
        p("Night Bell", "Bells") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.FM; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.3f; pulseWidth = 0.302f
            subLevel = 0.167f; noiseLevel = 0.01f; fmAmount = 0.617f
            unisonVoices = 1; unisonDetune = 0.338f; octave = 1
            glide = 0.067f; filterType = SynthFilterType.LOWPASS; cutoff = 0.75f
            resonance = 0.175f; filterEnvAmount = -0.113f; keyTrack = 0.45f
            attack = 0.005f; decay = 1.075f; sustain = 0.031f
            release = 1.692f; filterAttack = 0.102f; filterDecay = 0.38f
            filterSustain = 0.196f; filterRelease = 0.617f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.312f; lfoRate = 0.33f; chorus = 0.188f
            delay = 0.167f; reverb = 0.204f; volume = 0.775f
            pan = -0.175f
        },
        p("Hollow Bell", "Bells") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.FM; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.487f; pulseWidth = 0.728f
            subLevel = 0.267f; noiseLevel = 0.12f; fmAmount = 0.825f
            unisonVoices = 3; unisonDetune = 0.658f; octave = 1
            glide = 0.15f; filterType = SynthFilterType.LOWPASS; cutoff = 0.875f
            resonance = 0.35f; filterEnvAmount = 0.85f; keyTrack = 0.6f
            attack = 0.008f; decay = 1.95f; sustain = 0.15f
            release = 2.167f; filterAttack = 0.334f; filterDecay = 0.705f
            filterSustain = 0.7f; filterRelease = 0.867f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.692f; lfoRate = 0.593f; chorus = 0.508f
            delay = 0.375f; reverb = 0.8f; volume = 0.85f
            pan = 0.233f
        },
        p("Silver Dread Bell", "Bells") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.188f; pulseWidth = 0.363f
            subLevel = 0.367f; noiseLevel = 0.1f; fmAmount = 0.492f
            unisonVoices = 1; unisonDetune = 0.383f; octave = 1
            glide = 0.017f; filterType = SynthFilterType.LOWPASS; cutoff = 0.675f
            resonance = 0.2f; filterEnvAmount = 0.675f; keyTrack = 0.75f
            attack = 0.003f; decay = 1.2f; sustain = 0.128f
            release = 2.642f; filterAttack = 0.135f; filterDecay = 0.185f
            filterSustain = 0.608f; filterRelease = 1.117f; chorus = 0.233f
            delay = 0.042f; reverb = 0.692f; volume = 0.925f
            pan = -0.117f
        },
        p("Moon Bell", "Bells") {
            wave1 = SynthWave.FM; wave2 = SynthWave.TRIANGLE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.375f; pulseWidth = 0.789f
            subLevel = 0.033f; noiseLevel = 0.08f; fmAmount = 0.7f
            unisonVoices = 3; unisonDetune = 0.704f; octave = 2
            glide = 0.1f; filterType = SynthFilterType.LOWPASS; cutoff = 0.8f
            resonance = 0.375f; filterEnvAmount = 0.5f; keyTrack = 0.25f
            attack = 0.006f; decay = 2.075f; sustain = 0.107f
            release = 1.058f; filterAttack = 0.367f; filterDecay = 0.51f
            filterSustain = 0.517f; filterRelease = 0.283f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.746f; lfoRate = 0.435f; distortion = 0.593f
            distortionType = DistortionType.FUZZ; chorus = 0.554f; delay = 0.25f
            reverb = 0.583f; volume = 0.675f; pan = 0.292f
        },
        p("Ash Bell", "Bells") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.FM; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.562f; pulseWidth = 0.424f
            subLevel = 0.133f; noiseLevel = 0.06f; fmAmount = 0.908f
            unisonVoices = 1; unisonDetune = 0.429f; octave = 1
            glide = 0.183f; filterType = SynthFilterType.LOWPASS; cutoff = 0.925f
            resonance = 0.225f; filterEnvAmount = 0.325f; keyTrack = 0.4f
            attack = 0.009f; decay = 1.325f; sustain = 0.085f
            release = 1.533f; filterAttack = 0.168f; filterDecay = 0.835f
            filterSustain = 0.425f; filterRelease = 0.533f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.421f; lfoRate = 0.698f; chorus = 0.279f
            delay = 0.458f; reverb = 0.475f; volume = 0.75f
            pan = -0.058f
        },
        p("Velvet Bell", "Bells") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.FM; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.262f; pulseWidth = 0.85f
            subLevel = 0.233f; noiseLevel = 0.04f; fmAmount = 0.575f
            unisonVoices = 3; unisonDetune = 0.75f; octave = 1
            glide = 0.05f; filterType = SynthFilterType.LOWPASS; cutoff = 0.725f
            resonance = 0.4f; filterEnvAmount = 0.15f; keyTrack = 0.55f
            attack = 0.004f; decay = 2.2f; sustain = 0.063f
            release = 2.008f; filterAttack = 0.4f; filterDecay = 0.315f
            filterSustain = 0.333f; filterRelease = 0.783f; chorus = 0.6f
            delay = 0.125f; reverb = 0.367f; volume = 0.825f
            pan = 0.35f
        },
        p("Stone Bell", "Bells") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.45f; pulseWidth = 0.485f
            subLevel = 0.333f; noiseLevel = 0.02f; fmAmount = 0.783f
            unisonVoices = 1; unisonDetune = 0.475f; octave = 1
            glide = 0.133f; filterType = SynthFilterType.LOWPASS; cutoff = 0.85f
            resonance = 0.25f; filterEnvAmount = -0.025f; keyTrack = 0.7f
            attack = 0.007f; decay = 1.45f; sustain = 0.042f
            release = 2.483f; filterAttack = 0.202f; filterDecay = 0.64f
            filterSustain = 0.242f; filterRelease = 1.033f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.475f; lfoRate = 0.54f; chorus = 0.325f
            delay = 0.333f; reverb = 0.258f; volume = 0.9f
            pan = 0.0f
        },
        p("Winter Bell", "Bells") {
            wave1 = SynthWave.FM; wave2 = SynthWave.TRIANGLE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.45f
            unisonVoices = 3; unisonDetune = 0.2f; octave = 1
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.65f
            resonance = 0.1f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.002f; decay = 0.7f; sustain = 0.02f
            release = 0.9f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f
        },
        p("Coffin Arp", "Arp") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 1; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.5f
            resonance = 0.35f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.003f; decay = 0.15f; sustain = 0.15f
            release = 0.25f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f; chord = SynthChord.MINOR; arpMode = SynthArpMode.UP
            arpRateSteps = 0.25
        },
        p("Laser Rain Arp", "Arp") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.PULSE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 3; unisonDetune = 0.521f; octave = 0
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.646f
            resonance = 0.583f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.01f; decay = 0.325f; sustain = 0.425f
            release = 0.362f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; chorus = 0.371f
            delay = 0.208f; reverb = 0.746f; volume = 0.725f
            pan = 0.058f; chord = SynthChord.MINOR7; arpMode = SynthArpMode.DOWN
            arpRateSteps = 0.5
        },
        p("Iron Steps Arp", "Arp") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SQUARE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.433f
            unisonVoices = 1; unisonDetune = 0.246f; octave = 0
            glide = 0.167f; filterType = SynthFilterType.LOWPASS; cutoff = 0.792f
            resonance = 0.383f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.017f; decay = 0.175f; sustain = 0.375f
            release = 0.475f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f; arpMode = SynthArpMode.UPDOWN; arpRateSteps = 0.5
            chord = SynthChord.POWER
        },
        p("Frozen Arp", "Arp") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SQUARE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.07f; fmAmount = 0.167f
            unisonVoices = 3; unisonDetune = 0.567f; octave = 0
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.558f
            resonance = 0.617f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.006f; decay = 0.35f; sustain = 0.325f
            release = 0.587f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f; chord = SynthChord.MAJOR; arpMode = SynthArpMode.RANDOM
            arpRateSteps = 1.0
        },
        p("Night Machine Arp", "Arp") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.05f; fmAmount = 0.742f
            unisonVoices = 1; unisonDetune = 0.292f; octave = 0
            glide = 0.117f; filterType = SynthFilterType.LOWPASS; cutoff = 0.704f
            resonance = 0.417f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.013f; decay = 0.2f; sustain = 0.275f
            release = 0.7f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
            chord = SynthChord.OCTAVES; arpMode = SynthArpMode.OCTAVE; arpRateSteps = 0.25
        },
        p("Glass Stairs Arp", "Arp") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.SAW; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.067f; noiseLevel = 0.03f; fmAmount = 0.5f
            unisonVoices = 3; unisonDetune = 0.613f; octave = 0
            glide = 0.2f; filterType = SynthFilterType.LOWPASS; cutoff = 0.85f
            resonance = 0.65f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 0.02f; decay = 0.375f; sustain = 0.225f
            release = 0.325f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; chorus = 0.462f
            delay = 0.5f; reverb = 0.312f; volume = 0.7f
            pan = 0.175f; arpMode = SynthArpMode.UP; arpRateSteps = 0.25
            chord = SynthChord.POWER
        },
        p("Dread Arp", "Arp") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.3f; pulseWidth = 0.302f
            subLevel = 0.167f; noiseLevel = 0.01f; fmAmount = 0.233f
            unisonVoices = 1; unisonDetune = 0.338f; octave = 0
            glide = 0.067f; filterType = SynthFilterType.LOWPASS; cutoff = 0.617f
            resonance = 0.45f; filterEnvAmount = -0.113f; keyTrack = 0.45f
            attack = 0.009f; decay = 0.225f; sustain = 0.175f
            release = 0.438f; filterAttack = 0.102f; filterDecay = 0.38f
            filterSustain = 0.196f; filterRelease = 0.617f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.312f; lfoRate = 0.33f; chorus = 0.188f
            delay = 0.167f; reverb = 0.204f; volume = 0.775f
            pan = -0.175f; chord = SynthChord.MINOR7; arpMode = SynthArpMode.DOWN
            arpRateSteps = 0.5
        },
        p("Pulse Garden Arp", "Arp") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.PULSE; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.487f; pulseWidth = 0.728f
            subLevel = 0.267f; noiseLevel = 0.12f; fmAmount = 0.4f
            unisonVoices = 3; unisonDetune = 0.658f; octave = 0
            glide = 0.15f; filterType = SynthFilterType.LOWPASS; cutoff = 0.762f
            resonance = 0.683f; filterEnvAmount = 0.85f; keyTrack = 0.6f
            attack = 0.016f; decay = 0.4f; sustain = 0.45f
            release = 0.55f; filterAttack = 0.334f; filterDecay = 0.705f
            filterSustain = 0.7f; filterRelease = 0.867f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.692f; lfoRate = 0.593f; chorus = 0.508f
            delay = 0.375f; reverb = 0.8f; volume = 0.85f
            pan = 0.233f; chord = SynthChord.POWER; arpMode = SynthArpMode.UPDOWN
            arpRateSteps = 0.5
        },
        p("Static Arp", "Arp") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SQUARE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.188f; pulseWidth = 0.363f
            subLevel = 0.367f; noiseLevel = 0.1f; fmAmount = 0.133f
            unisonVoices = 1; unisonDetune = 0.383f; octave = 0
            glide = 0.017f; filterType = SynthFilterType.LOWPASS; cutoff = 0.529f
            resonance = 0.483f; filterEnvAmount = 0.675f; keyTrack = 0.75f
            attack = 0.004f; decay = 0.25f; sustain = 0.4f
            release = 0.662f; filterAttack = 0.135f; filterDecay = 0.185f
            filterSustain = 0.608f; filterRelease = 1.117f; chorus = 0.233f
            delay = 0.042f; reverb = 0.692f; volume = 0.925f
            pan = -0.117f; arpMode = SynthArpMode.RANDOM; arpRateSteps = 1.0
            chord = SynthChord.POWER
        },
        p("Cathedral Arp", "Arp") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SQUARE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.375f; pulseWidth = 0.789f
            subLevel = 0.033f; noiseLevel = 0.08f; fmAmount = 0.3f
            unisonVoices = 3; unisonDetune = 0.704f; octave = 0
            glide = 0.1f; filterType = SynthFilterType.LOWPASS; cutoff = 0.675f
            resonance = 0.717f; filterEnvAmount = 0.5f; keyTrack = 0.25f
            attack = 0.011f; decay = 0.425f; sustain = 0.35f
            release = 0.287f; filterAttack = 0.367f; filterDecay = 0.51f
            filterSustain = 0.517f; filterRelease = 0.283f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.746f; lfoRate = 0.435f; distortion = 0.593f
            distortionType = DistortionType.FUZZ; chorus = 0.554f; delay = 0.25f
            reverb = 0.583f; volume = 0.675f; pan = 0.292f
            chord = SynthChord.OCTAVES; arpMode = SynthArpMode.OCTAVE; arpRateSteps = 0.25
        },
        p("Velvet Arp", "Arp") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.562f; pulseWidth = 0.424f
            subLevel = 0.133f; noiseLevel = 0.06f; fmAmount = 0.908f
            unisonVoices = 1; unisonDetune = 0.429f; octave = 0
            glide = 0.183f; filterType = SynthFilterType.LOWPASS; cutoff = 0.821f
            resonance = 0.517f; filterEnvAmount = 0.325f; keyTrack = 0.4f
            attack = 0.019f; decay = 0.275f; sustain = 0.3f
            release = 0.4f; filterAttack = 0.168f; filterDecay = 0.835f
            filterSustain = 0.425f; filterRelease = 0.533f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.421f; lfoRate = 0.698f; chorus = 0.279f
            delay = 0.458f; reverb = 0.475f; volume = 0.75f
            pan = -0.058f; chord = SynthChord.MINOR; arpMode = SynthArpMode.UP
            arpRateSteps = 0.25
        },
        p("Razor Arp", "Arp") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.SAW; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.262f; pulseWidth = 0.85f
            subLevel = 0.233f; noiseLevel = 0.04f; fmAmount = 0.2f
            unisonVoices = 3; unisonDetune = 0.75f; octave = 0
            glide = 0.05f; filterType = SynthFilterType.LOWPASS; cutoff = 0.588f
            resonance = 0.75f; filterEnvAmount = 0.15f; keyTrack = 0.55f
            attack = 0.007f; decay = 0.45f; sustain = 0.25f
            release = 0.512f; filterAttack = 0.4f; filterDecay = 0.315f
            filterSustain = 0.333f; filterRelease = 0.783f; chorus = 0.6f
            delay = 0.125f; reverb = 0.367f; volume = 0.825f
            pan = 0.35f; arpMode = SynthArpMode.DOWN; arpRateSteps = 0.5
            chord = SynthChord.POWER
        },
        p("Moon Steps Arp", "Arp") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SAW; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.45f; pulseWidth = 0.485f
            subLevel = 0.333f; noiseLevel = 0.02f; fmAmount = 0.367f
            unisonVoices = 1; unisonDetune = 0.475f; octave = 0
            glide = 0.133f; filterType = SynthFilterType.LOWPASS; cutoff = 0.733f
            resonance = 0.55f; filterEnvAmount = -0.025f; keyTrack = 0.7f
            attack = 0.014f; decay = 0.3f; sustain = 0.2f
            release = 0.625f; filterAttack = 0.202f; filterDecay = 0.64f
            filterSustain = 0.242f; filterRelease = 1.033f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.475f; lfoRate = 0.54f; chorus = 0.325f
            delay = 0.333f; reverb = 0.258f; volume = 0.9f
            pan = 0.0f; chord = SynthChord.POWER; arpMode = SynthArpMode.UPDOWN
            arpRateSteps = 0.5
        },
        p("Black Earth Drone", "Drone") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.35f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 3; unisonDetune = 0.2f; octave = -1
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.28f
            resonance = 0.3f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.8f; decay = 1.0f; sustain = 0.85f
            release = 1.8f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f
        },
        p("Iron Lung Drone", "Drone") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.475f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 5; unisonDetune = 0.521f; octave = -1
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.393f
            resonance = 0.533f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 1.217f; decay = 1.583f; sustain = 0.988f
            release = 2.25f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; chorus = 0.371f
            delay = 0.208f; reverb = 0.746f; volume = 0.725f
            pan = 0.058f
        },
        p("Frozen Sea Drone", "Drone") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.6f; noiseLevel = 0.09f; fmAmount = 0.433f
            unisonVoices = 3; unisonDetune = 0.246f; octave = -1
            glide = 0.167f; filterType = SynthFilterType.LOWPASS; cutoff = 0.505f
            resonance = 0.333f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 1.633f; decay = 1.083f; sustain = 0.963f
            release = 2.7f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f
        },
        p("Cathedral Floor Drone", "Drone") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.HARMONIC; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.725f; noiseLevel = 0.07f; fmAmount = 0.167f
            unisonVoices = 5; unisonDetune = 0.567f; octave = -2
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.325f
            resonance = 0.567f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.967f; decay = 1.667f; sustain = 0.938f
            release = 3.15f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f
        },
        p("Static Field Drone", "Drone") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SINE; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.85f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 3; unisonDetune = 0.292f; octave = -1
            glide = 0.117f; filterType = SynthFilterType.LOWPASS; cutoff = 0.438f
            resonance = 0.367f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 1.383f; decay = 1.167f; sustain = 0.912f
            release = 3.6f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Deep Machine Drone", "Drone") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.433f; noiseLevel = 0.03f; fmAmount = 0.5f
            unisonVoices = 5; unisonDetune = 0.613f; octave = -1
            glide = 0.2f; filterType = SynthFilterType.LOWPASS; cutoff = 0.55f
            resonance = 0.6f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 1.8f; decay = 1.75f; sustain = 0.887f
            release = 2.1f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; chorus = 0.462f
            delay = 0.5f; reverb = 0.312f; volume = 0.7f
            pan = 0.175f
        },
        p("Night Air Drone", "Drone") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.3f; pulseWidth = 0.302f
            subLevel = 0.558f; noiseLevel = 0.01f; fmAmount = 0.233f
            unisonVoices = 3; unisonDetune = 0.338f; octave = -1
            glide = 0.067f; filterType = SynthFilterType.LOWPASS; cutoff = 0.37f
            resonance = 0.4f; filterEnvAmount = -0.113f; keyTrack = 0.45f
            attack = 1.133f; decay = 1.25f; sustain = 0.862f
            release = 2.55f; filterAttack = 0.102f; filterDecay = 0.38f
            filterSustain = 0.196f; filterRelease = 0.617f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.312f; lfoRate = 0.33f; chorus = 0.188f
            delay = 0.167f; reverb = 0.204f; volume = 0.775f
            pan = -0.175f
        },
        p("Stone Hum Drone", "Drone") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.SAW; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.487f; pulseWidth = 0.728f
            subLevel = 0.683f; noiseLevel = 0.12f; fmAmount = 0.4f
            unisonVoices = 5; unisonDetune = 0.658f; octave = -2
            glide = 0.15f; filterType = SynthFilterType.LOWPASS; cutoff = 0.483f
            resonance = 0.633f; filterEnvAmount = 0.85f; keyTrack = 0.6f
            attack = 1.55f; decay = 1.833f; sustain = 1.0f
            release = 3.0f; filterAttack = 0.334f; filterDecay = 0.705f
            filterSustain = 0.7f; filterRelease = 0.867f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.692f; lfoRate = 0.593f; chorus = 0.508f
            delay = 0.375f; reverb = 0.8f; volume = 0.85f
            pan = 0.233f
        },
        p("Velvet Void Drone", "Drone") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.HARMONIC; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.188f; pulseWidth = 0.363f
            subLevel = 0.808f; noiseLevel = 0.1f; fmAmount = 0.133f
            unisonVoices = 3; unisonDetune = 0.383f; octave = -1
            glide = 0.017f; filterType = SynthFilterType.LOWPASS; cutoff = 0.303f
            resonance = 0.433f; filterEnvAmount = 0.675f; keyTrack = 0.75f
            attack = 0.883f; decay = 1.333f; sustain = 0.975f
            release = 3.45f; filterAttack = 0.135f; filterDecay = 0.185f
            filterSustain = 0.608f; filterRelease = 1.117f; chorus = 0.233f
            delay = 0.042f; reverb = 0.692f; volume = 0.925f
            pan = -0.117f
        },
        p("Ash Cloud Drone", "Drone") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.375f; pulseWidth = 0.789f
            subLevel = 0.392f; noiseLevel = 0.08f; fmAmount = 0.3f
            unisonVoices = 5; unisonDetune = 0.704f; octave = -1
            glide = 0.1f; filterType = SynthFilterType.LOWPASS; cutoff = 0.415f
            resonance = 0.667f; filterEnvAmount = 0.5f; keyTrack = 0.25f
            attack = 1.3f; decay = 1.917f; sustain = 0.95f
            release = 1.95f; filterAttack = 0.367f; filterDecay = 0.51f
            filterSustain = 0.517f; filterRelease = 0.283f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.746f; lfoRate = 0.435f; distortion = 0.593f
            distortionType = DistortionType.FUZZ; chorus = 0.554f; delay = 0.25f
            reverb = 0.583f; volume = 0.675f; pan = 0.292f
        },
        p("Slow Reactor Drone", "Drone") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.562f; pulseWidth = 0.424f
            subLevel = 0.517f; noiseLevel = 0.06f; fmAmount = 0.467f
            unisonVoices = 3; unisonDetune = 0.429f; octave = -1
            glide = 0.183f; filterType = SynthFilterType.LOWPASS; cutoff = 0.528f
            resonance = 0.467f; filterEnvAmount = 0.325f; keyTrack = 0.4f
            attack = 1.717f; decay = 1.417f; sustain = 0.925f
            release = 2.4f; filterAttack = 0.168f; filterDecay = 0.835f
            filterSustain = 0.425f; filterRelease = 0.533f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.421f; lfoRate = 0.698f; chorus = 0.279f
            delay = 0.458f; reverb = 0.475f; volume = 0.75f
            pan = -0.058f
        },
        p("Hollow Earth Drone", "Drone") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.262f; pulseWidth = 0.85f
            subLevel = 0.642f; noiseLevel = 0.04f; fmAmount = 0.2f
            unisonVoices = 5; unisonDetune = 0.75f; octave = -2
            glide = 0.05f; filterType = SynthFilterType.LOWPASS; cutoff = 0.348f
            resonance = 0.7f; filterEnvAmount = 0.15f; keyTrack = 0.55f
            attack = 1.05f; decay = 2.0f; sustain = 0.9f
            release = 2.85f; filterAttack = 0.4f; filterDecay = 0.315f
            filterSustain = 0.333f; filterRelease = 0.783f; chorus = 0.6f
            delay = 0.125f; reverb = 0.367f; volume = 0.825f
            pan = 0.35f
        },
        p("Creaking Door Horror", "Horror") {
            wave1 = SynthWave.FM; wave2 = SynthWave.NOISE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.08f; fmAmount = 0.45f
            unisonVoices = 1; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.3f
            resonance = 0.5f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.02f; decay = 0.6f; sustain = 0.3f
            release = 1.0f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; distortion = 0.18f
            distortionType = DistortionType.GRIT; chorus = 0.05f; delay = 0.0f
            reverb = 0.15f; volume = 0.65f; pan = -0.35f
            transpose = -12
        },
        p("Distant Scream Horror", "Horror") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.511f; fmAmount = 0.658f
            unisonVoices = 3; unisonDetune = 0.521f; octave = 0
            glide = 0.271f; filterType = SynthFilterType.LOWPASS; cutoff = 0.467f
            resonance = 0.733f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.387f; decay = 1.417f; sustain = 0.85f
            release = 1.55f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; distortion = 0.748f
            distortionType = DistortionType.CRUNCH; chorus = 0.371f; delay = 0.208f
            reverb = 0.746f; volume = 0.725f; pan = 0.058f
        },
        p("Breathing Wall Horror", "Horror") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.NOISE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.433f; fmAmount = 0.867f
            unisonVoices = 5; unisonDetune = 0.246f; octave = 0
            glide = 0.542f; filterType = SynthFilterType.BANDPASS; cutoff = 0.633f
            resonance = 0.533f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.753f; decay = 0.717f; sustain = 0.75f
            release = 2.1f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; distortion = 0.645f
            distortionType = DistortionType.FUZZ; chorus = 0.096f; delay = 0.417f
            reverb = 0.638f; volume = 0.8f; pan = -0.292f
        },
        p("Broken Music Box Horror", "Horror") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.HARMONIC; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.354f; fmAmount = 0.533f
            unisonVoices = 1; unisonDetune = 0.567f; octave = 0
            glide = 0.108f; filterType = SynthFilterType.LOWPASS; cutoff = 0.367f
            resonance = 0.767f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.167f; decay = 1.533f; sustain = 0.65f
            release = 2.65f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f; transpose = -5
        },
        p("Whispering Dark Horror", "Horror") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.FM; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.276f; fmAmount = 0.742f
            unisonVoices = 3; unisonDetune = 0.292f; octave = 0
            glide = 0.379f; filterType = SynthFilterType.HIGHPASS; cutoff = 0.533f
            resonance = 0.567f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.533f; decay = 0.833f; sustain = 0.55f
            release = 3.2f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Iron Teeth Horror", "Horror") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.NOISE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.067f; noiseLevel = 0.198f; fmAmount = 0.95f
            unisonVoices = 5; unisonDetune = 0.613f; octave = 0
            glide = 0.65f; filterType = SynthFilterType.LOWPASS; cutoff = 0.7f
            resonance = 0.8f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 0.9f; decay = 1.65f; sustain = 0.45f
            release = 1.367f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; distortion = 0.335f
            distortionType = DistortionType.TUBE; chorus = 0.462f; delay = 0.5f
            reverb = 0.312f; volume = 0.7f; pan = 0.175f
        },
        p("Slow Heartbeat Horror", "Horror") {
            wave1 = SynthWave.FM; wave2 = SynthWave.NOISE; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.3f; pulseWidth = 0.302f
            subLevel = 0.167f; noiseLevel = 0.119f; fmAmount = 0.617f
            unisonVoices = 1; unisonDetune = 0.338f; octave = 0
            glide = 0.217f; filterType = SynthFilterType.LOWPASS; cutoff = 0.433f
            resonance = 0.6f; filterEnvAmount = -0.113f; keyTrack = 0.45f
            attack = 0.313f; decay = 0.95f; sustain = 0.35f
            release = 1.917f; filterAttack = 0.102f; filterDecay = 0.38f
            filterSustain = 0.196f; filterRelease = 0.617f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.312f; lfoRate = 0.33f; distortion = 0.232f
            distortionType = DistortionType.HARSH_CLIP; chorus = 0.188f; delay = 0.167f
            reverb = 0.204f; volume = 0.775f; pan = -0.175f
            transpose = 6
        },
        p("Frozen Child Horror", "Horror") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SAW; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.487f; pulseWidth = 0.728f
            subLevel = 0.267f; noiseLevel = 0.55f; fmAmount = 0.825f
            unisonVoices = 3; unisonDetune = 0.658f; octave = 0
            glide = 0.488f; filterType = SynthFilterType.BANDPASS; cutoff = 0.6f
            resonance = 0.833f; filterEnvAmount = 0.85f; keyTrack = 0.6f
            attack = 0.68f; decay = 1.767f; sustain = 0.9f
            release = 2.467f; filterAttack = 0.334f; filterDecay = 0.705f
            filterSustain = 0.7f; filterRelease = 0.867f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.692f; lfoRate = 0.593f; chorus = 0.508f
            delay = 0.375f; reverb = 0.8f; volume = 0.85f
            pan = 0.233f
        },
        p("Static Face Horror", "Horror") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.NOISE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.188f; pulseWidth = 0.363f
            subLevel = 0.367f; noiseLevel = 0.472f; fmAmount = 0.492f
            unisonVoices = 5; unisonDetune = 0.383f; octave = 0
            glide = 0.054f; filterType = SynthFilterType.LOWPASS; cutoff = 0.333f
            resonance = 0.633f; filterEnvAmount = 0.675f; keyTrack = 0.75f
            attack = 0.093f; decay = 1.067f; sustain = 0.8f
            release = 3.017f; filterAttack = 0.135f; filterDecay = 0.185f
            filterSustain = 0.608f; filterRelease = 1.117f; distortion = 0.697f
            distortionType = DistortionType.CRUNCH; chorus = 0.233f; delay = 0.042f
            reverb = 0.692f; volume = 0.925f; pan = -0.117f
        },
        p("Dripping Cave Horror", "Horror") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.HARMONIC; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.375f; pulseWidth = 0.789f
            subLevel = 0.033f; noiseLevel = 0.393f; fmAmount = 0.7f
            unisonVoices = 1; unisonDetune = 0.704f; octave = 0
            glide = 0.325f; filterType = SynthFilterType.HIGHPASS; cutoff = 0.5f
            resonance = 0.867f; filterEnvAmount = 0.5f; keyTrack = 0.25f
            attack = 0.46f; decay = 1.883f; sustain = 0.7f
            release = 1.183f; filterAttack = 0.367f; filterDecay = 0.51f
            filterSustain = 0.517f; filterRelease = 0.283f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.746f; lfoRate = 0.435f; distortion = 0.593f
            distortionType = DistortionType.FUZZ; chorus = 0.554f; delay = 0.25f
            reverb = 0.583f; volume = 0.675f; pan = 0.292f
            transpose = -7
        },
        p("Bent Piano Horror", "Horror") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.FM; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.562f; pulseWidth = 0.424f
            subLevel = 0.133f; noiseLevel = 0.315f; fmAmount = 0.908f
            unisonVoices = 3; unisonDetune = 0.429f; octave = 0
            glide = 0.596f; filterType = SynthFilterType.LOWPASS; cutoff = 0.667f
            resonance = 0.667f; filterEnvAmount = 0.325f; keyTrack = 0.4f
            attack = 0.827f; decay = 1.183f; sustain = 0.6f
            release = 1.733f; filterAttack = 0.168f; filterDecay = 0.835f
            filterSustain = 0.425f; filterRelease = 0.533f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.421f; lfoRate = 0.698f; distortion = 0.49f
            distortionType = DistortionType.BITCRUSH; chorus = 0.279f; delay = 0.458f
            reverb = 0.475f; volume = 0.75f; pan = -0.058f
        },
        p("Reverse Choir Horror", "Horror") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.NOISE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.262f; pulseWidth = 0.85f
            subLevel = 0.233f; noiseLevel = 0.237f; fmAmount = 0.575f
            unisonVoices = 5; unisonDetune = 0.75f; octave = 0
            glide = 0.163f; filterType = SynthFilterType.LOWPASS; cutoff = 0.4f
            resonance = 0.9f; filterEnvAmount = 0.15f; keyTrack = 0.55f
            attack = 0.24f; decay = 2.0f; sustain = 0.5f
            release = 2.283f; filterAttack = 0.4f; filterDecay = 0.315f
            filterSustain = 0.333f; filterRelease = 0.783f; chorus = 0.6f
            delay = 0.125f; reverb = 0.367f; volume = 0.825f
            pan = 0.35f
        },
        p("Scraping Metal Horror", "Horror") {
            wave1 = SynthWave.FM; wave2 = SynthWave.NOISE; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.45f; pulseWidth = 0.485f
            subLevel = 0.333f; noiseLevel = 0.158f; fmAmount = 0.783f
            unisonVoices = 1; unisonDetune = 0.475f; octave = 0
            glide = 0.433f; filterType = SynthFilterType.BANDPASS; cutoff = 0.567f
            resonance = 0.7f; filterEnvAmount = -0.025f; keyTrack = 0.7f
            attack = 0.607f; decay = 1.3f; sustain = 0.4f
            release = 2.833f; filterAttack = 0.202f; filterDecay = 0.64f
            filterSustain = 0.242f; filterRelease = 1.033f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.475f; lfoRate = 0.54f; distortion = 0.283f
            distortionType = DistortionType.TUBE; chorus = 0.325f; delay = 0.333f
            reverb = 0.258f; volume = 0.9f; pan = 0.0f
            transpose = -12
        },
        p("Empty Hall Horror", "Horror") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SAW; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.08f; fmAmount = 0.45f
            unisonVoices = 3; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.3f
            resonance = 0.5f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.02f; decay = 0.6f; sustain = 0.3f
            release = 1.0f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.15f; lfoRate = 0.12f; distortion = 0.18f
            distortionType = DistortionType.HARSH_CLIP; chorus = 0.05f; delay = 0.0f
            reverb = 0.15f; volume = 0.65f; pan = -0.35f
        },
        p("Coffin Pluck", "Pluck") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 1; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.45f
            resonance = 0.3f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.002f; decay = 0.2f; sustain = 0.05f
            release = 0.3f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f
        },
        p("Glass Thorn Pluck", "Pluck") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.658f
            unisonVoices = 3; unisonDetune = 0.521f; octave = 0
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.617f
            resonance = 0.533f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.005f; decay = 0.433f; sustain = 0.233f
            release = 0.425f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; chorus = 0.371f
            delay = 0.208f; reverb = 0.746f; volume = 0.725f
            pan = 0.058f
        },
        p("Iron Harp Pluck", "Pluck") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.TRIANGLE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.433f
            unisonVoices = 1; unisonDetune = 0.246f; octave = 0
            glide = 0.167f; filterType = SynthFilterType.LOWPASS; cutoff = 0.783f
            resonance = 0.333f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.009f; decay = 0.233f; sustain = 0.2f
            release = 0.55f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f
        },
        p("Night Pluck", "Pluck") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.07f; fmAmount = 0.167f
            unisonVoices = 3; unisonDetune = 0.567f; octave = 0
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.517f
            resonance = 0.567f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.003f; decay = 0.467f; sustain = 0.167f
            release = 0.675f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f
        },
        p("Velvet Pluck", "Pluck") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.PULSE; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 1; unisonDetune = 0.292f; octave = 0
            glide = 0.117f; filterType = SynthFilterType.LOWPASS; cutoff = 0.683f
            resonance = 0.367f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.007f; decay = 0.267f; sustain = 0.133f
            release = 0.8f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Frozen Pluck", "Pluck") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.067f; noiseLevel = 0.03f; fmAmount = 0.5f
            unisonVoices = 3; unisonDetune = 0.613f; octave = 0
            glide = 0.2f; filterType = SynthFilterType.LOWPASS; cutoff = 0.85f
            resonance = 0.6f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 0.01f; decay = 0.5f; sustain = 0.1f
            release = 0.383f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; chorus = 0.462f
            delay = 0.5f; reverb = 0.312f; volume = 0.7f
            pan = 0.175f
        },
        p("Dagger Pluck", "Pluck") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.3f; pulseWidth = 0.302f
            subLevel = 0.167f; noiseLevel = 0.01f; fmAmount = 0.617f
            unisonVoices = 1; unisonDetune = 0.338f; octave = 0
            glide = 0.067f; filterType = SynthFilterType.LOWPASS; cutoff = 0.583f
            resonance = 0.4f; filterEnvAmount = -0.113f; keyTrack = 0.45f
            attack = 0.005f; decay = 0.3f; sustain = 0.067f
            release = 0.508f; filterAttack = 0.102f; filterDecay = 0.38f
            filterSustain = 0.196f; filterRelease = 0.617f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.312f; lfoRate = 0.33f; chorus = 0.188f
            delay = 0.167f; reverb = 0.204f; volume = 0.775f
            pan = -0.175f
        },
        p("Moon Pluck", "Pluck") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.TRIANGLE; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.487f; pulseWidth = 0.728f
            subLevel = 0.267f; noiseLevel = 0.12f; fmAmount = 0.4f
            unisonVoices = 3; unisonDetune = 0.658f; octave = 0
            glide = 0.15f; filterType = SynthFilterType.LOWPASS; cutoff = 0.75f
            resonance = 0.633f; filterEnvAmount = 0.85f; keyTrack = 0.6f
            attack = 0.008f; decay = 0.533f; sustain = 0.25f
            release = 0.633f; filterAttack = 0.334f; filterDecay = 0.705f
            filterSustain = 0.7f; filterRelease = 0.867f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.692f; lfoRate = 0.593f; chorus = 0.508f
            delay = 0.375f; reverb = 0.8f; volume = 0.85f
            pan = 0.233f
        },
        p("Static Pluck", "Pluck") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.188f; pulseWidth = 0.363f
            subLevel = 0.367f; noiseLevel = 0.1f; fmAmount = 0.133f
            unisonVoices = 1; unisonDetune = 0.383f; octave = 0
            glide = 0.017f; filterType = SynthFilterType.LOWPASS; cutoff = 0.483f
            resonance = 0.433f; filterEnvAmount = 0.675f; keyTrack = 0.75f
            attack = 0.003f; decay = 0.333f; sustain = 0.217f
            release = 0.758f; filterAttack = 0.135f; filterDecay = 0.185f
            filterSustain = 0.608f; filterRelease = 1.117f; chorus = 0.233f
            delay = 0.042f; reverb = 0.692f; volume = 0.925f
            pan = -0.117f
        },
        p("Stone Pluck", "Pluck") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.PULSE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.375f; pulseWidth = 0.789f
            subLevel = 0.033f; noiseLevel = 0.08f; fmAmount = 0.3f
            unisonVoices = 3; unisonDetune = 0.704f; octave = 0
            glide = 0.1f; filterType = SynthFilterType.LOWPASS; cutoff = 0.65f
            resonance = 0.667f; filterEnvAmount = 0.5f; keyTrack = 0.25f
            attack = 0.006f; decay = 0.567f; sustain = 0.183f
            release = 0.342f; filterAttack = 0.367f; filterDecay = 0.51f
            filterSustain = 0.517f; filterRelease = 0.283f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.746f; lfoRate = 0.435f; distortion = 0.593f
            distortionType = DistortionType.FUZZ; chorus = 0.554f; delay = 0.25f
            reverb = 0.583f; volume = 0.675f; pan = 0.292f
        },
        p("Broken Toy Keys", "Keys") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 1; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.5f
            resonance = 0.1f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.003f; decay = 0.5f; sustain = 0.15f
            release = 0.5f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f
        },
        p("Velvet Electric Keys", "Keys") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.658f
            unisonVoices = 3; unisonDetune = 0.521f; octave = 0
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.646f
            resonance = 0.275f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.018f; decay = 0.967f; sustain = 0.517f
            release = 0.725f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; chorus = 0.371f
            delay = 0.208f; reverb = 0.746f; volume = 0.725f
            pan = 0.058f
        },
        p("Frozen Keys", "Keys") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.433f
            unisonVoices = 1; unisonDetune = 0.246f; octave = 0
            glide = 0.167f; filterType = SynthFilterType.LOWPASS; cutoff = 0.792f
            resonance = 0.125f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.034f; decay = 0.567f; sustain = 0.45f
            release = 0.95f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f
        },
        p("Night Drive Keys", "Keys") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.TRIANGLE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.07f; fmAmount = 0.167f
            unisonVoices = 3; unisonDetune = 0.567f; octave = 0
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.558f
            resonance = 0.3f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.009f; decay = 1.033f; sustain = 0.383f
            release = 1.175f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f
        },
        p("Glass Organ Keys", "Keys") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.TRIANGLE; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 1; unisonDetune = 0.292f; octave = 0
            glide = 0.117f; filterType = SynthFilterType.LOWPASS; cutoff = 0.704f
            resonance = 0.15f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.025f; decay = 0.633f; sustain = 0.317f
            release = 1.4f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Dusty Chapel Keys", "Keys") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.067f; noiseLevel = 0.03f; fmAmount = 0.5f
            unisonVoices = 3; unisonDetune = 0.613f; octave = 0
            glide = 0.2f; filterType = SynthFilterType.LOWPASS; cutoff = 0.85f
            resonance = 0.325f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 0.04f; decay = 1.1f; sustain = 0.25f
            release = 0.65f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; chorus = 0.462f
            delay = 0.5f; reverb = 0.312f; volume = 0.7f
            pan = 0.175f
        },
        p("Iron Music Keys", "Keys") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.3f; pulseWidth = 0.302f
            subLevel = 0.167f; noiseLevel = 0.01f; fmAmount = 0.617f
            unisonVoices = 1; unisonDetune = 0.338f; octave = 0
            glide = 0.067f; filterType = SynthFilterType.LOWPASS; cutoff = 0.617f
            resonance = 0.175f; filterEnvAmount = -0.113f; keyTrack = 0.45f
            attack = 0.015f; decay = 0.7f; sustain = 0.183f
            release = 0.875f; filterAttack = 0.102f; filterDecay = 0.38f
            filterSustain = 0.196f; filterRelease = 0.617f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.312f; lfoRate = 0.33f; chorus = 0.188f
            delay = 0.167f; reverb = 0.204f; volume = 0.775f
            pan = -0.175f
        },
        p("Slow Waltz Keys", "Keys") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.487f; pulseWidth = 0.728f
            subLevel = 0.267f; noiseLevel = 0.12f; fmAmount = 0.4f
            unisonVoices = 3; unisonDetune = 0.658f; octave = 0
            glide = 0.15f; filterType = SynthFilterType.LOWPASS; cutoff = 0.762f
            resonance = 0.35f; filterEnvAmount = 0.85f; keyTrack = 0.6f
            attack = 0.031f; decay = 1.167f; sustain = 0.55f
            release = 1.1f; filterAttack = 0.334f; filterDecay = 0.705f
            filterSustain = 0.7f; filterRelease = 0.867f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.692f; lfoRate = 0.593f; chorus = 0.508f
            delay = 0.375f; reverb = 0.8f; volume = 0.85f
            pan = 0.233f
        },
        p("Crystal Keys", "Keys") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.TRIANGLE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.188f; pulseWidth = 0.363f
            subLevel = 0.367f; noiseLevel = 0.1f; fmAmount = 0.133f
            unisonVoices = 1; unisonDetune = 0.383f; octave = 0
            glide = 0.017f; filterType = SynthFilterType.LOWPASS; cutoff = 0.529f
            resonance = 0.2f; filterEnvAmount = 0.675f; keyTrack = 0.75f
            attack = 0.006f; decay = 0.767f; sustain = 0.483f
            release = 1.325f; filterAttack = 0.135f; filterDecay = 0.185f
            filterSustain = 0.608f; filterRelease = 1.117f; chorus = 0.233f
            delay = 0.042f; reverb = 0.692f; volume = 0.925f
            pan = -0.117f
        },
        p("Hollow Keys", "Keys") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.TRIANGLE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.375f; pulseWidth = 0.789f
            subLevel = 0.033f; noiseLevel = 0.08f; fmAmount = 0.3f
            unisonVoices = 3; unisonDetune = 0.704f; octave = 0
            glide = 0.1f; filterType = SynthFilterType.LOWPASS; cutoff = 0.675f
            resonance = 0.375f; filterEnvAmount = 0.5f; keyTrack = 0.25f
            attack = 0.021f; decay = 1.233f; sustain = 0.417f
            release = 0.575f; filterAttack = 0.367f; filterDecay = 0.51f
            filterSustain = 0.517f; filterRelease = 0.283f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.746f; lfoRate = 0.435f; distortion = 0.593f
            distortionType = DistortionType.FUZZ; chorus = 0.554f; delay = 0.25f
            reverb = 0.583f; volume = 0.675f; pan = 0.292f
        },
        p("Assembly Line Synth", "Industrial") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.NOISE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.35f; noiseLevel = 0.08f; fmAmount = 0.1f
            unisonVoices = 1; unisonDetune = 0.2f; octave = -1
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.35f
            resonance = 0.4f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.003f; decay = 0.25f; sustain = 0.4f
            release = 0.4f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; distortion = 0.18f
            distortionType = DistortionType.GRIT; chorus = 0.05f; delay = 0.0f
            reverb = 0.15f; volume = 0.65f; pan = -0.35f
        },
        p("Hydraulic Synth", "Industrial") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.475f; noiseLevel = 0.511f; fmAmount = 0.267f
            unisonVoices = 3; unisonDetune = 0.521f; octave = -1
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.537f
            resonance = 0.663f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.168f; decay = 0.688f; sustain = 0.904f
            release = 0.7f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; distortion = 0.748f
            distortionType = DistortionType.CRUNCH; chorus = 0.371f; delay = 0.208f
            reverb = 0.746f; volume = 0.725f; pan = 0.058f
        },
        p("Welding Spark Synth", "Industrial") {
            wave1 = SynthWave.FM; wave2 = SynthWave.NOISE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.6f; noiseLevel = 0.433f; fmAmount = 0.867f
            unisonVoices = 1; unisonDetune = 0.246f; octave = -1
            glide = 0.167f; filterType = SynthFilterType.BANDPASS; cutoff = 0.725f
            resonance = 0.438f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.334f; decay = 0.312f; sustain = 0.812f
            release = 1.0f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; distortion = 0.645f
            distortionType = DistortionType.FUZZ; chorus = 0.096f; delay = 0.417f
            reverb = 0.638f; volume = 0.8f; pan = -0.292f
        },
        p("Conveyor Synth", "Industrial") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SQUARE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.725f; noiseLevel = 0.354f; fmAmount = 0.167f
            unisonVoices = 3; unisonDetune = 0.567f; octave = -1
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.425f
            resonance = 0.7f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.069f; decay = 0.75f; sustain = 0.721f
            release = 1.3f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f
        },
        p("Rivet Gun Synth", "Industrial") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.NOISE; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.85f; noiseLevel = 0.276f; fmAmount = 0.333f
            unisonVoices = 1; unisonDetune = 0.292f; octave = -1
            glide = 0.117f; filterType = SynthFilterType.HIGHPASS; cutoff = 0.613f
            resonance = 0.475f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.235f; decay = 0.375f; sustain = 0.629f
            release = 1.6f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Steam Hammer Synth", "Industrial") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.NOISE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.433f; noiseLevel = 0.198f; fmAmount = 0.5f
            unisonVoices = 3; unisonDetune = 0.613f; octave = -1
            glide = 0.2f; filterType = SynthFilterType.LOWPASS; cutoff = 0.8f
            resonance = 0.738f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 0.4f; decay = 0.812f; sustain = 0.537f
            release = 0.6f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; distortion = 0.335f
            distortionType = DistortionType.TUBE; chorus = 0.462f; delay = 0.5f
            reverb = 0.312f; volume = 0.7f; pan = 0.175f
        },
        p("Grinder Synth", "Industrial") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.3f; pulseWidth = 0.302f
            subLevel = 0.558f; noiseLevel = 0.119f; fmAmount = 0.233f
            unisonVoices = 1; unisonDetune = 0.338f; octave = -1
            glide = 0.067f; filterType = SynthFilterType.LOWPASS; cutoff = 0.5f
            resonance = 0.512f; filterEnvAmount = -0.113f; keyTrack = 0.45f
            attack = 0.135f; decay = 0.438f; sustain = 0.446f
            release = 0.9f; filterAttack = 0.102f; filterDecay = 0.38f
            filterSustain = 0.196f; filterRelease = 0.617f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.312f; lfoRate = 0.33f; distortion = 0.232f
            distortionType = DistortionType.HARSH_CLIP; chorus = 0.188f; delay = 0.167f
            reverb = 0.204f; volume = 0.775f; pan = -0.175f
        },
        p("Alarm Factory Synth", "Industrial") {
            wave1 = SynthWave.FM; wave2 = SynthWave.NOISE; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.487f; pulseWidth = 0.728f
            subLevel = 0.683f; noiseLevel = 0.55f; fmAmount = 0.825f
            unisonVoices = 3; unisonDetune = 0.658f; octave = -1
            glide = 0.15f; filterType = SynthFilterType.BANDPASS; cutoff = 0.688f
            resonance = 0.775f; filterEnvAmount = 0.85f; keyTrack = 0.6f
            attack = 0.301f; decay = 0.875f; sustain = 0.95f
            release = 1.2f; filterAttack = 0.334f; filterDecay = 0.705f
            filterSustain = 0.7f; filterRelease = 0.867f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.692f; lfoRate = 0.593f; chorus = 0.508f
            delay = 0.375f; reverb = 0.8f; volume = 0.85f
            pan = 0.233f
        },
        p("Metal Press Synth", "Industrial") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SQUARE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.188f; pulseWidth = 0.363f
            subLevel = 0.808f; noiseLevel = 0.472f; fmAmount = 0.133f
            unisonVoices = 1; unisonDetune = 0.383f; octave = -1
            glide = 0.017f; filterType = SynthFilterType.LOWPASS; cutoff = 0.387f
            resonance = 0.55f; filterEnvAmount = 0.675f; keyTrack = 0.75f
            attack = 0.036f; decay = 0.5f; sustain = 0.858f
            release = 1.5f; filterAttack = 0.135f; filterDecay = 0.185f
            filterSustain = 0.608f; filterRelease = 1.117f; distortion = 0.697f
            distortionType = DistortionType.CRUNCH; chorus = 0.233f; delay = 0.042f
            reverb = 0.692f; volume = 0.925f; pan = -0.117f
        },
        p("Chain Drag Synth", "Industrial") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.NOISE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.375f; pulseWidth = 0.789f
            subLevel = 0.392f; noiseLevel = 0.393f; fmAmount = 0.3f
            unisonVoices = 3; unisonDetune = 0.704f; octave = -1
            glide = 0.1f; filterType = SynthFilterType.HIGHPASS; cutoff = 0.575f
            resonance = 0.812f; filterEnvAmount = 0.5f; keyTrack = 0.25f
            attack = 0.202f; decay = 0.938f; sustain = 0.767f
            release = 0.5f; filterAttack = 0.367f; filterDecay = 0.51f
            filterSustain = 0.517f; filterRelease = 0.283f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.746f; lfoRate = 0.435f; distortion = 0.593f
            distortionType = DistortionType.FUZZ; chorus = 0.554f; delay = 0.25f
            reverb = 0.583f; volume = 0.675f; pan = 0.292f
        },
        p("Furnace Synth", "Industrial") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.NOISE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.562f; pulseWidth = 0.424f
            subLevel = 0.517f; noiseLevel = 0.315f; fmAmount = 0.467f
            unisonVoices = 1; unisonDetune = 0.429f; octave = -1
            glide = 0.183f; filterType = SynthFilterType.LOWPASS; cutoff = 0.762f
            resonance = 0.588f; filterEnvAmount = 0.325f; keyTrack = 0.4f
            attack = 0.367f; decay = 0.562f; sustain = 0.675f
            release = 0.8f; filterAttack = 0.168f; filterDecay = 0.835f
            filterSustain = 0.425f; filterRelease = 0.533f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.421f; lfoRate = 0.698f; distortion = 0.49f
            distortionType = DistortionType.BITCRUSH; chorus = 0.279f; delay = 0.458f
            reverb = 0.475f; volume = 0.75f; pan = -0.058f
        },
        p("Siren Factory Synth", "Industrial") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.SAW; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.262f; pulseWidth = 0.85f
            subLevel = 0.642f; noiseLevel = 0.237f; fmAmount = 0.2f
            unisonVoices = 3; unisonDetune = 0.75f; octave = -1
            glide = 0.05f; filterType = SynthFilterType.LOWPASS; cutoff = 0.463f
            resonance = 0.85f; filterEnvAmount = 0.15f; keyTrack = 0.55f
            attack = 0.102f; decay = 1.0f; sustain = 0.583f
            release = 1.1f; filterAttack = 0.4f; filterDecay = 0.315f
            filterSustain = 0.333f; filterRelease = 0.783f; chorus = 0.6f
            delay = 0.125f; reverb = 0.367f; volume = 0.825f
            pan = 0.35f
        },
        p("Bolt Cutter Synth", "Industrial") {
            wave1 = SynthWave.FM; wave2 = SynthWave.NOISE; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.45f; pulseWidth = 0.485f
            subLevel = 0.767f; noiseLevel = 0.158f; fmAmount = 0.783f
            unisonVoices = 1; unisonDetune = 0.475f; octave = -1
            glide = 0.133f; filterType = SynthFilterType.BANDPASS; cutoff = 0.65f
            resonance = 0.625f; filterEnvAmount = -0.025f; keyTrack = 0.7f
            attack = 0.268f; decay = 0.625f; sustain = 0.492f
            release = 1.4f; filterAttack = 0.202f; filterDecay = 0.64f
            filterSustain = 0.242f; filterRelease = 1.033f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.475f; lfoRate = 0.54f; distortion = 0.283f
            distortionType = DistortionType.TUBE; chorus = 0.325f; delay = 0.333f
            reverb = 0.258f; volume = 0.9f; pan = 0.0f
        },
        p("Pressure Valve Synth", "Industrial") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SQUARE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.35f; noiseLevel = 0.08f; fmAmount = 0.1f
            unisonVoices = 3; unisonDetune = 0.2f; octave = -1
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.35f
            resonance = 0.4f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.003f; decay = 0.25f; sustain = 0.4f
            release = 0.4f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.15f; lfoRate = 0.12f; distortion = 0.18f
            distortionType = DistortionType.HARSH_CLIP; chorus = 0.05f; delay = 0.0f
            reverb = 0.15f; volume = 0.65f; pan = -0.35f
        },
        p("Reverse Ghost FX", "FX") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.08f; fmAmount = 0.1f
            unisonVoices = 1; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.35f
            resonance = 0.45f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.05f; decay = 0.6f; sustain = 0.4f
            release = 1.0f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f
        },
        p("Frozen Sweep FX", "FX") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.511f; fmAmount = 0.267f
            unisonVoices = 3; unisonDetune = 0.521f; octave = 0
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.537f
            resonance = 0.713f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.529f; decay = 1.3f; sustain = 0.95f
            release = 1.6f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; chorus = 0.371f
            delay = 0.208f; reverb = 0.746f; volume = 0.725f
            pan = 0.058f
        },
        p("Iron Rain FX", "FX") {
            wave1 = SynthWave.FM; wave2 = SynthWave.NOISE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.433f; fmAmount = 0.867f
            unisonVoices = 5; unisonDetune = 0.246f; octave = 0
            glide = 0.167f; filterType = SynthFilterType.BANDPASS; cutoff = 0.725f
            resonance = 0.487f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 1.008f; decay = 0.7f; sustain = 0.85f
            release = 2.2f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f
        },
        p("Static Bloom FX", "FX") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.TRIANGLE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.354f; fmAmount = 0.167f
            unisonVoices = 1; unisonDetune = 0.567f; octave = 0
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.425f
            resonance = 0.75f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.242f; decay = 1.4f; sustain = 0.75f
            release = 2.8f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f
        },
        p("Deep Space FX", "FX") {
            wave1 = SynthWave.SINE; wave2 = SynthWave.HARMONIC; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.276f; fmAmount = 0.333f
            unisonVoices = 3; unisonDetune = 0.292f; octave = 0
            glide = 0.117f; filterType = SynthFilterType.HIGHPASS; cutoff = 0.613f
            resonance = 0.525f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.721f; decay = 0.8f; sustain = 0.65f
            release = 3.4f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Glass Shards FX", "FX") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.067f; noiseLevel = 0.198f; fmAmount = 0.5f
            unisonVoices = 5; unisonDetune = 0.613f; octave = 0
            glide = 0.2f; filterType = SynthFilterType.LOWPASS; cutoff = 0.8f
            resonance = 0.788f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 1.2f; decay = 1.5f; sustain = 0.55f
            release = 1.4f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; chorus = 0.462f
            delay = 0.5f; reverb = 0.312f; volume = 0.7f
            pan = 0.175f
        },
        p("Slow Siren FX", "FX") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = -11.0; oscMix = 0.3f; pulseWidth = 0.302f
            subLevel = 0.167f; noiseLevel = 0.119f; fmAmount = 0.233f
            unisonVoices = 1; unisonDetune = 0.338f; octave = 0
            glide = 0.067f; filterType = SynthFilterType.LOWPASS; cutoff = 0.5f
            resonance = 0.562f; filterEnvAmount = -0.113f; keyTrack = 0.45f
            attack = 0.433f; decay = 0.9f; sustain = 0.45f
            release = 2.0f; filterAttack = 0.102f; filterDecay = 0.38f
            filterSustain = 0.196f; filterRelease = 0.617f; lfoTarget = SynthLfoTarget.VOLUME
            lfoDepth = 0.312f; lfoRate = 0.33f; chorus = 0.188f
            delay = 0.167f; reverb = 0.204f; volume = 0.775f
            pan = -0.175f
        },
        p("Void Pulse FX", "FX") {
            wave1 = SynthWave.FM; wave2 = SynthWave.NOISE; osc2Semitones = 19
            osc2DetuneCents = 7.0; oscMix = 0.487f; pulseWidth = 0.728f
            subLevel = 0.267f; noiseLevel = 0.55f; fmAmount = 0.825f
            unisonVoices = 3; unisonDetune = 0.658f; octave = 0
            glide = 0.15f; filterType = SynthFilterType.BANDPASS; cutoff = 0.688f
            resonance = 0.825f; filterEnvAmount = 0.85f; keyTrack = 0.6f
            attack = 0.912f; decay = 1.6f; sustain = 1.0f
            release = 2.6f; filterAttack = 0.334f; filterDecay = 0.705f
            filterSustain = 0.7f; filterRelease = 0.867f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.692f; lfoRate = 0.593f; chorus = 0.508f
            delay = 0.375f; reverb = 0.8f; volume = 0.85f
            pan = 0.233f
        },
        p("Rainy Window Piano", "Piano") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.HARMONIC; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 1; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.55f
            resonance = 0.1f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.003f; decay = 0.6f; sustain = 0.2f
            release = 0.6f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f
        },
        p("Broken Upright Piano", "Piano") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 3; unisonDetune = 0.521f; octave = 0
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.675f
            resonance = 0.246f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.006f; decay = 1.067f; sustain = 0.429f
            release = 0.75f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; chorus = 0.371f
            delay = 0.208f; reverb = 0.746f; volume = 0.725f
            pan = 0.058f
        },
        p("Velvet Piano", "Piano") {
            wave1 = SynthWave.FM; wave2 = SynthWave.SINE; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.867f
            unisonVoices = 1; unisonDetune = 0.246f; octave = 0
            glide = 0.167f; filterType = SynthFilterType.LOWPASS; cutoff = 0.8f
            resonance = 0.121f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.009f; decay = 0.667f; sustain = 0.388f
            release = 0.9f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f
        },
        p("Frozen Lake Piano", "Piano") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.TRIANGLE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.07f; fmAmount = 0.167f
            unisonVoices = 3; unisonDetune = 0.567f; octave = 0
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.6f
            resonance = 0.267f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.004f; decay = 1.133f; sustain = 0.346f
            release = 1.05f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f
        },
        p("Night Train Piano", "Piano") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.HARMONIC; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 1; unisonDetune = 0.292f; octave = 0
            glide = 0.117f; filterType = SynthFilterType.LOWPASS; cutoff = 0.725f
            resonance = 0.142f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.007f; decay = 0.733f; sustain = 0.304f
            release = 1.2f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Candle Piano", "Piano") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.SINE; osc2Semitones = -5
            osc2DetuneCents = 18.0; oscMix = 0.6f; pulseWidth = 0.667f
            subLevel = 0.067f; noiseLevel = 0.03f; fmAmount = 0.5f
            unisonVoices = 3; unisonDetune = 0.613f; octave = 0
            glide = 0.2f; filterType = SynthFilterType.LOWPASS; cutoff = 0.85f
            resonance = 0.287f; filterEnvAmount = 0.062f; keyTrack = 0.3f
            attack = 0.01f; decay = 1.2f; sustain = 0.263f
            release = 0.7f; filterAttack = 0.301f; filterDecay = 0.9f
            filterSustain = 0.287f; filterRelease = 0.367f; chorus = 0.462f
            delay = 0.5f; reverb = 0.312f; volume = 0.7f
            pan = 0.175f
        },
        p("Dusty Chapel Organ", "Organ") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 1; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.45f
            resonance = 0.1f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.01f; decay = 0.3f; sustain = 0.85f
            release = 0.3f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f
        },
        p("Iron Pipe Organ", "Organ") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SQUARE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 3; unisonDetune = 0.521f; octave = 0
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.575f
            resonance = 0.275f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.039f; decay = 0.592f; sustain = 0.96f
            release = 0.45f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; chorus = 0.371f
            delay = 0.208f; reverb = 0.746f; volume = 0.725f
            pan = 0.058f
        },
        p("Slow Mass Organ", "Organ") {
            wave1 = SynthWave.SQUARE; wave2 = SynthWave.HARMONIC; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.433f
            unisonVoices = 1; unisonDetune = 0.246f; octave = 0
            glide = 0.167f; filterType = SynthFilterType.LOWPASS; cutoff = 0.7f
            resonance = 0.125f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.068f; decay = 0.342f; sustain = 0.94f
            release = 0.6f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f
        },
        p("Velvet Organ", "Organ") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SINE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.07f; fmAmount = 0.167f
            unisonVoices = 3; unisonDetune = 0.567f; octave = 0
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.5f
            resonance = 0.3f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.022f; decay = 0.633f; sustain = 0.92f
            release = 0.75f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f
        },
        p("Frozen Organ", "Organ") {
            wave1 = SynthWave.HARMONIC; wave2 = SynthWave.SQUARE; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 1; unisonDetune = 0.292f; octave = 0
            glide = 0.117f; filterType = SynthFilterType.LOWPASS; cutoff = 0.625f
            resonance = 0.15f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.051f; decay = 0.383f; sustain = 0.9f
            release = 0.9f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Iron Fanfare Brass", "Brass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 3; unisonDetune = 0.2f; octave = 0
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.4f
            resonance = 0.2f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.02f; decay = 0.35f; sustain = 0.65f
            release = 0.3f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; chorus = 0.05f
            delay = 0.0f; reverb = 0.15f; volume = 0.65f
            pan = -0.35f; chord = SynthChord.MINOR
        },
        p("Frozen Brass", "Brass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.TRIANGLE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 5; unisonDetune = 0.521f; octave = 0
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.525f
            resonance = 0.375f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.07f; decay = 0.613f; sustain = 0.897f
            release = 0.425f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; chorus = 0.371f
            delay = 0.208f; reverb = 0.746f; volume = 0.725f
            pan = 0.058f; chord = SynthChord.MINOR7
        },
        p("Night Parade Brass", "Brass") {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.433f
            unisonVoices = 3; unisonDetune = 0.246f; octave = 0
            glide = 0.167f; filterType = SynthFilterType.LOWPASS; cutoff = 0.65f
            resonance = 0.225f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.12f; decay = 0.387f; sustain = 0.853f
            release = 0.55f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; chorus = 0.096f
            delay = 0.417f; reverb = 0.638f; volume = 0.8f
            pan = -0.292f
        },
        p("Velvet Brass", "Brass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SAW; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.07f; fmAmount = 0.167f
            unisonVoices = 5; unisonDetune = 0.567f; octave = 0
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.45f
            resonance = 0.4f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.04f; decay = 0.65f; sustain = 0.808f
            release = 0.675f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f; chord = SynthChord.MAJOR
        },
        p("Dread Brass", "Brass") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.TRIANGLE; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 3; unisonDetune = 0.292f; octave = 0
            glide = 0.117f; filterType = SynthFilterType.LOWPASS; cutoff = 0.575f
            resonance = 0.25f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.09f; decay = 0.425f; sustain = 0.763f
            release = 0.8f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
            chord = SynthChord.OCTAVES
        },
        p("Velvet Clean Guitar-ish", "Guitar") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.TRIANGLE; osc2Semitones = -12
            osc2DetuneCents = -14.0; oscMix = 0.15f; pulseWidth = 0.12f
            subLevel = 0.0f; noiseLevel = 0.0f; fmAmount = 0.1f
            unisonVoices = 1; unisonDetune = 0.2f; octave = -1
            glide = 0.0f; filterType = SynthFilterType.LOWPASS; cutoff = 0.45f
            resonance = 0.15f; filterEnvAmount = -0.2f; keyTrack = 0.2f
            attack = 0.003f; decay = 0.35f; sustain = 0.2f
            release = 0.3f; filterAttack = 0.003f; filterDecay = 0.12f
            filterSustain = 0.15f; filterRelease = 0.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.15f; lfoRate = 0.12f; distortion = 0.18f
            distortionType = DistortionType.GRIT; chorus = 0.05f; delay = 0.0f
            reverb = 0.15f; volume = 0.65f; pan = -0.35f
        },
        p("Iron Rhythm Guitar-ish", "Guitar") {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE; osc2Semitones = 0
            osc2DetuneCents = -7.0; oscMix = 0.338f; pulseWidth = 0.546f
            subLevel = 0.1f; noiseLevel = 0.11f; fmAmount = 0.267f
            unisonVoices = 3; unisonDetune = 0.521f; octave = -1
            glide = 0.083f; filterType = SynthFilterType.LOWPASS; cutoff = 0.596f
            resonance = 0.325f; filterEnvAmount = 0.762f; keyTrack = 0.35f
            attack = 0.006f; decay = 0.671f; sustain = 0.613f
            release = 0.425f; filterAttack = 0.235f; filterDecay = 0.445f
            filterSustain = 0.654f; filterRelease = 0.45f; lfoTarget = SynthLfoTarget.PITCH
            lfoDepth = 0.529f; lfoRate = 0.383f; distortion = 0.748f
            distortionType = DistortionType.CRUNCH; chorus = 0.371f; delay = 0.208f
            reverb = 0.746f; volume = 0.725f; pan = 0.058f
        },
        p("Frozen Guitar-ish", "Guitar") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.SAW; osc2Semitones = 0
            osc2DetuneCents = 5.0; oscMix = 0.525f; pulseWidth = 0.181f
            subLevel = 0.2f; noiseLevel = 0.09f; fmAmount = 0.433f
            unisonVoices = 1; unisonDetune = 0.246f; octave = -1
            glide = 0.167f; filterType = SynthFilterType.LOWPASS; cutoff = 0.742f
            resonance = 0.175f; filterEnvAmount = 0.588f; keyTrack = 0.5f
            attack = 0.009f; decay = 0.396f; sustain = 0.538f
            release = 0.55f; filterAttack = 0.036f; filterDecay = 0.77f
            filterSustain = 0.562f; filterRelease = 0.7f; distortion = 0.645f
            distortionType = DistortionType.FUZZ; chorus = 0.096f; delay = 0.417f
            reverb = 0.638f; volume = 0.8f; pan = -0.292f
        },
        p("Night Drive Guitar-ish", "Guitar") {
            wave1 = SynthWave.TRIANGLE; wave2 = SynthWave.PULSE; osc2Semitones = 7
            osc2DetuneCents = 9.0; oscMix = 0.225f; pulseWidth = 0.607f
            subLevel = 0.3f; noiseLevel = 0.07f; fmAmount = 0.167f
            unisonVoices = 3; unisonDetune = 0.567f; octave = -1
            glide = 0.033f; filterType = SynthFilterType.LOWPASS; cutoff = 0.508f
            resonance = 0.35f; filterEnvAmount = 0.413f; keyTrack = 0.65f
            attack = 0.004f; decay = 0.717f; sustain = 0.463f
            release = 0.675f; filterAttack = 0.268f; filterDecay = 0.25f
            filterSustain = 0.471f; filterRelease = 0.95f; lfoTarget = SynthLfoTarget.PULSE
            lfoDepth = 0.583f; lfoRate = 0.225f; chorus = 0.417f
            delay = 0.083f; reverb = 0.529f; volume = 0.875f
            pan = 0.117f
        },
        p("Hollow Guitar-ish", "Guitar") {
            wave1 = SynthWave.PULSE; wave2 = SynthWave.TRIANGLE; osc2Semitones = 12
            osc2DetuneCents = 13.0; oscMix = 0.412f; pulseWidth = 0.242f
            subLevel = 0.4f; noiseLevel = 0.05f; fmAmount = 0.333f
            unisonVoices = 1; unisonDetune = 0.292f; octave = -1
            glide = 0.117f; filterType = SynthFilterType.LOWPASS; cutoff = 0.654f
            resonance = 0.2f; filterEnvAmount = 0.238f; keyTrack = 0.8f
            attack = 0.007f; decay = 0.442f; sustain = 0.388f
            release = 0.8f; filterAttack = 0.069f; filterDecay = 0.575f
            filterSustain = 0.379f; filterRelease = 1.2f; lfoTarget = SynthLfoTarget.FILTER
            lfoDepth = 0.258f; lfoRate = 0.488f; distortion = 0.438f
            distortionType = DistortionType.WAVEFOLD; chorus = 0.142f; delay = 0.292f
            reverb = 0.421f; volume = 0.95f; pan = -0.233f
        },
        p("Init Synth", "Lead") { }
    )

    val CATEGORIES: List<String> =
        listOf("Piano", "Organ", "Strings", "Brass", "Guitar", "Choir",
            "Bass", "Lead", "Pad", "Pluck", "Arp", "Keys", "Bells",
            "Drone", "Horror", "Industrial", "FX")

    /** Search the whole library by name or category word. */
    fun search(query: String, extra: List<SynthPatch> = emptyList()): List<SynthPatch> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return ALL + extra
        return (ALL + extra).filter {
            q in it.name.lowercase() || q in it.category.lowercase()
        }
    }

    fun byName(name: String): SynthPatch =
        (ALL.firstOrNull { it.name == name } ?: ALL.last()).copy()
}

/** Synth sound browser logic: filter + previous/next (testable). */
object SynthBrowser {
    /**
     * Category "All" + empty search = the whole library, always.
     * Search words all have to match (name or category), so
     * "dark pad" finds dark pads instead of nothing.
     */
    fun filter(
        all: List<SynthPatch>, query: String, category: String
    ): List<SynthPatch> {
        val words = query.trim().lowercase()
            .split(Regex("\\s+")).filter { it.isNotEmpty() }
        return all.filter { patch ->
            (category == "All" || patch.category == category) &&
                words.all { word ->
                    word in patch.name.lowercase() ||
                        word in patch.category.lowercase()
                }
        }
    }

    fun neighbor(all: List<SynthPatch>, currentName: String, dir: Int): SynthPatch {
        if (all.isEmpty()) return SynthPresets.byName("Init Synth")
        val idx = all.indexOfFirst { it.name == currentName }
        val next = if (idx < 0) 0 else
            ((idx + dir) % all.size + all.size) % all.size
        return all[next]
    }
}

/** One recorded synth note, in musical steps (16ths). */
data class SynthNote(
    var midi: Int,
    var startStep: Double,
    var lengthSteps: Double,
    var velocity: Float = 0.9f
)

/** A saved piece of synth music: patch + notes + tempo/length. */
class SynthSong(
    var name: String = "My Synth Song",
    var patch: SynthPatch = SynthPresets.byName("Cathedral Scream Lead"),
    val notes: MutableList<SynthNote> = mutableListOf(),
    var bpm: Double = 140.0,
    var lengthSteps: Int = 32,
    var volume: Float = 0.85f,
    var loop: Boolean = true,
    /** V3.8: layered setup this song was played with, if any. */
    var layered: LayeredSynth? = null
) {
    fun copy(): SynthSong = SynthSong(
        name, patch.copy(),
        notes.map { it.copy() }.toMutableList(),
        bpm, lengthSteps, volume, loop, layered?.copy()
    )
}

/**
 * Plain-text save format (one song per block), stable and
 * human-readable so saved synth music is never locked away.
 */
object SynthSongIO {
    private fun esc(s: String): String =
        s.replace("\\", "\\\\").replace("\n", "\\n").replace("=", "\\e").replace(";", "\\s")

    private fun unesc(s: String): String {
        // Single pass: chained replaces corrupted literal \e / \n in
        // names (DarkTone PC share). Old files read the same.
        val out = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    'e' -> { out.append('='); i += 2 }
                    's' -> { out.append(';'); i += 2 }
                    'n' -> { out.append('\n'); i += 2 }
                    'r' -> { out.append('\r'); i += 2 }
                    '\\' -> { out.append('\\'); i += 2 }
                    else -> { out.append(c); i++ }
                }
            } else { out.append(c); i++ }
        }
        return out.toString()
    }

    fun encodePatch(p: SynthPatch): String {
        val fields = linkedMapOf<String, String>(
            "name" to esc(p.name), "category" to esc(p.category),
            "wave1" to p.wave1.name, "wave2" to p.wave2.name,
            "osc2Semi" to p.osc2Semitones.toString(),
            "osc2Detune" to p.osc2DetuneCents.toString(),
            "oscMix" to p.oscMix.toString(),
            "pulseWidth" to p.pulseWidth.toString(),
            "sub" to p.subLevel.toString(), "noise" to p.noiseLevel.toString(),
            "fm" to p.fmAmount.toString(),
            "unison" to p.unisonVoices.toString(),
            "unisonDetune" to p.unisonDetune.toString(),
            "octave" to p.octave.toString(), "glide" to p.glide.toString(),
            "filterType" to p.filterType.name,
            "cutoff" to p.cutoff.toString(),
            "resonance" to p.resonance.toString(),
            "filterEnv" to p.filterEnvAmount.toString(),
            "keyTrack" to p.keyTrack.toString(),
            "attack" to p.attack.toString(), "decay" to p.decay.toString(),
            "sustain" to p.sustain.toString(), "release" to p.release.toString(),
            "fAttack" to p.filterAttack.toString(),
            "fDecay" to p.filterDecay.toString(),
            "fSustain" to p.filterSustain.toString(),
            "fRelease" to p.filterRelease.toString(),
            "lfoRate" to p.lfoRate.toString(), "lfoDepth" to p.lfoDepth.toString(),
            "lfoTarget" to p.lfoTarget.name,
            "distortion" to p.distortion.toString(),
            "distortionType" to p.distortionType.name,
            "chorus" to p.chorus.toString(), "delay" to p.delay.toString(),
            "reverb" to p.reverb.toString(), "volume" to p.volume.toString(),
            "pan" to p.pan.toString(), "chord" to p.chord.name,
            "arpMode" to p.arpMode.name, "arpRate" to p.arpRateSteps.toString(),
            "transpose" to p.transpose.toString(),
            "touch" to p.touchSensitivity.toString(),
            "wavePos" to p.wavetablePosition.toString(),
            "detune" to p.detuneCents.toString(),
            "velCurve" to p.velocityCurve.name,
            "porta" to p.portamento.name,
            "strum" to p.strumMs.toString(),
            "humanize" to p.humanize.toString(),
            "arpPattern" to p.arpPattern.name,
            "aftertouch" to p.aftertouchAmount.toString()
        )
        return fields.entries.joinToString(";") { "${it.key}=${it.value}" }
    }

    fun decodePatch(text: String): SynthPatch {
        val map = text.split(";").mapNotNull {
            val i = it.indexOf('=')
            if (i <= 0) null else it.substring(0, i) to it.substring(i + 1)
        }.toMap()
        fun f(k: String, d: Float): Float =
            map[k]?.toFloatOrNull()?.takeIf { it.isFinite() } ?: d
        fun d(k: String, def: Double): Double =
            map[k]?.toDoubleOrNull()?.takeIf { it.isFinite() } ?: def
        fun i(k: String, def: Int): Int = map[k]?.toIntOrNull() ?: def
        val p = SynthPatch()
        p.name = unesc(map["name"] ?: p.name)
        p.category = unesc(map["category"] ?: p.category)
        p.wave1 = runCatching { SynthWave.valueOf(map["wave1"] ?: "") }
            .getOrDefault(p.wave1)
        p.wave2 = runCatching { SynthWave.valueOf(map["wave2"] ?: "") }
            .getOrDefault(p.wave2)
        p.osc2Semitones = i("osc2Semi", p.osc2Semitones)
        p.osc2DetuneCents = d("osc2Detune", p.osc2DetuneCents)
        p.oscMix = f("oscMix", p.oscMix)
        p.pulseWidth = f("pulseWidth", p.pulseWidth)
        p.subLevel = f("sub", p.subLevel)
        p.noiseLevel = f("noise", p.noiseLevel)
        p.fmAmount = f("fm", p.fmAmount)
        p.unisonVoices = i("unison", p.unisonVoices)
        p.unisonDetune = f("unisonDetune", p.unisonDetune)
        p.octave = i("octave", p.octave)
        p.glide = f("glide", p.glide)
        p.filterType = runCatching { SynthFilterType.valueOf(map["filterType"] ?: "") }
            .getOrDefault(p.filterType)
        p.cutoff = f("cutoff", p.cutoff)
        p.resonance = f("resonance", p.resonance)
        p.filterEnvAmount = f("filterEnv", p.filterEnvAmount)
        p.keyTrack = f("keyTrack", p.keyTrack)
        p.attack = f("attack", p.attack); p.decay = f("decay", p.decay)
        p.sustain = f("sustain", p.sustain); p.release = f("release", p.release)
        p.filterAttack = f("fAttack", p.filterAttack)
        p.filterDecay = f("fDecay", p.filterDecay)
        p.filterSustain = f("fSustain", p.filterSustain)
        p.filterRelease = f("fRelease", p.filterRelease)
        p.lfoRate = f("lfoRate", p.lfoRate); p.lfoDepth = f("lfoDepth", p.lfoDepth)
        p.lfoTarget = runCatching { SynthLfoTarget.valueOf(map["lfoTarget"] ?: "") }
            .getOrDefault(p.lfoTarget)
        p.distortion = f("distortion", p.distortion)
        p.distortionType = runCatching {
            DistortionType.valueOf(map["distortionType"] ?: "")
        }.getOrDefault(p.distortionType)
        p.chorus = f("chorus", p.chorus); p.delay = f("delay", p.delay)
        p.reverb = f("reverb", p.reverb); p.volume = f("volume", p.volume)
        p.pan = f("pan", p.pan)
        p.chord = runCatching { SynthChord.valueOf(map["chord"] ?: "") }
            .getOrDefault(p.chord)
        p.arpMode = runCatching { SynthArpMode.valueOf(map["arpMode"] ?: "") }
            .getOrDefault(p.arpMode)
        p.arpRateSteps = d("arpRate", p.arpRateSteps)
        p.transpose = i("transpose", p.transpose)
        p.touchSensitivity = f("touch", p.touchSensitivity)
        p.wavetablePosition = f("wavePos", p.wavetablePosition)
        p.detuneCents = d("detune", p.detuneCents)
        p.velocityCurve = runCatching {
            SynthVelocityCurve.valueOf(map["velCurve"] ?: "")
        }.getOrDefault(p.velocityCurve)
        p.portamento = runCatching {
            SynthPortamento.valueOf(map["porta"] ?: "")
        }.getOrDefault(p.portamento)
        p.strumMs = f("strum", p.strumMs)
        p.humanize = f("humanize", p.humanize)
        p.arpPattern = runCatching {
            SynthArpPattern.valueOf(map["arpPattern"] ?: "")
        }.getOrDefault(p.arpPattern)
        p.aftertouchAmount = f("aftertouch", p.aftertouchAmount)
        return p.clampAll()
    }

    fun encodeSong(song: SynthSong): String {
        val sb = StringBuilder()
        sb.appendLine("SYNTHSONG1")
        sb.appendLine("name=${esc(song.name)}")
        sb.appendLine("bpm=${song.bpm}")
        sb.appendLine("lengthSteps=${song.lengthSteps}")
        sb.appendLine("volume=${song.volume}")
        sb.appendLine("loop=${song.loop}")
        sb.appendLine("patch=${encodePatch(song.patch)}")
        song.layered?.let { sb.append(encodeLayered(it)) }
        for (n in song.notes) {
            sb.appendLine(
                "note=${n.midi},${n.startStep},${n.lengthSteps},${n.velocity}"
            )
        }
        sb.appendLine("END")
        return sb.toString()
    }

    fun decodeSongs(text: String): List<SynthSong> {
        val songs = mutableListOf<SynthSong>()
        var current: SynthSong? = null
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line == "SYNTHSONG1" -> current = SynthSong()
                line == "END" -> current?.let { songs.add(it); current = null }
                current != null && line.startsWith("name=") ->
                    current!!.name = unesc(line.substring(5))
                current != null && line.startsWith("bpm=") ->
                    current!!.bpm = (line.substring(4).toDoubleOrNull()
                        ?.takeIf { it.isFinite() } ?: 140.0)
                        .coerceIn(30.0, 300.0)
                current != null && line.startsWith("lengthSteps=") ->
                    current!!.lengthSteps =
                        (line.substring(12).toIntOrNull() ?: 32).coerceIn(16, 4096)
                current != null && line.startsWith("volume=") ->
                    current!!.volume =
                        (line.substring(7).toFloatOrNull()
                            ?.takeIf { it.isFinite() } ?: 0.85f)
                            .coerceIn(0f, 1.2f)
                current != null && line.startsWith("loop=") ->
                    current!!.loop = line.substring(5).toBoolean()
                current != null && line.startsWith("patch=") ->
                    current!!.patch = decodePatch(line.substring(6))
                current != null && line.startsWith("layeredname=") ->
                    current!!.layered =
                        LayeredSynth(unesc(line.substring(12)))
                current != null && line.startsWith("layer=") -> {
                    val setup = current!!.layered
                        ?: LayeredSynth().also { current!!.layered = it }
                    decodeLayer(line.substring(6))?.let { setup.layers.add(it) }
                }
                current != null && line.startsWith("layerpatch=") -> {
                    current!!.layered?.layers?.lastOrNull()?.patch =
                        decodePatch(line.substring(11))
                }
                current != null && line.startsWith("note=") -> {
                    val parts = line.substring(5).split(",")
                    if (parts.size >= 4) {
                        val midi = parts[0].toIntOrNull()
                        val start = parts[1].toDoubleOrNull()
                            ?.takeIf { it.isFinite() }
                        val len = parts[2].toDoubleOrNull()
                            ?.takeIf { it.isFinite() }
                        val vel = parts[3].toFloatOrNull()
                            ?.takeIf { it.isFinite() }
                        if (midi != null && start != null && len != null && vel != null) {
                            current!!.notes.add(
                                SynthNote(
                                    midi.coerceIn(0, 127),
                                    start.coerceAtLeast(0.0),
                                    len.coerceIn(0.05, 256.0),
                                    vel.coerceIn(0.05f, 1f)
                                )
                            )
                        }
                    }
                }
            }
        }
        return songs
    }

    fun encodeSongs(songs: List<SynthSong>): String =
        songs.joinToString("\n") { encodeSong(it) }

    private fun encodeLayer(layer: SynthLayer): String = listOf(
        layer.enabled, layer.volume, layer.pan, layer.detuneCents,
        layer.octave, layer.velocityLow, layer.velocityHigh,
        layer.zoneLow, layer.zoneHigh
    ).joinToString(",")

    private fun decodeLayer(text: String): SynthLayer? {
        val v = text.split(",")
        if (v.size < 9) return null
        return SynthLayer(
            enabled = v[0].toBoolean(),
            volume = v[1].toFloatOrNull()?.takeIf { it.isFinite() } ?: 0.85f,
            pan = v[2].toFloatOrNull()?.takeIf { it.isFinite() } ?: 0f,
            detuneCents = v[3].toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0,
            octave = v[4].toIntOrNull() ?: 0,
            velocityLow = v[5].toFloatOrNull()?.takeIf { it.isFinite() } ?: 0f,
            velocityHigh = v[6].toFloatOrNull()?.takeIf { it.isFinite() } ?: 1f,
            zoneLow = v[7].toIntOrNull() ?: 0,
            zoneHigh = v[8].toIntOrNull() ?: 127
        ).clampAll()
    }

    /** One layered setup as text (also used inside synth songs). */
    fun encodeLayered(setup: LayeredSynth): String {
        val sb = StringBuilder()
        sb.appendLine("layeredname=${esc(setup.name)}")
        for (layer in setup.layers.take(LayeredSynth.MAX_LAYERS)) {
            sb.appendLine("layer=${encodeLayer(layer)}")
            sb.appendLine("layerpatch=${encodePatch(layer.patch)}")
        }
        return sb.toString()
    }

    fun decodeLayered(text: String): LayeredSynth? {
        var setup: LayeredSynth? = null
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("layeredname=") ->
                    setup = LayeredSynth(unesc(line.substring(12)))
                line.startsWith("layerpatch=") ->
                    setup?.layers?.lastOrNull()?.patch =
                        decodePatch(line.substring(11))
                line.startsWith("layer=") -> {
                    val target = setup ?: LayeredSynth().also { setup = it }
                    decodeLayer(line.substring(6))?.let {
                        if (target.layers.size < LayeredSynth.MAX_LAYERS) {
                            target.layers.add(it)
                        }
                    }
                }
            }
        }
        return setup
    }
}


/**
 * V3.8 layered synth: up to 4 sounds on the same key at once.
 * Each layer has its own sound plus volume / pan / detune / octave,
 * an on/off switch, a velocity range (soft hits one sound, hard hits
 * another) and a key zone (low keys one sound, high keys another —
 * splits and layers together). Zone/velocity edges crossfade a
 * little so splits do not click or jump. All original, generic names.
 */
class SynthLayer(
    var patch: SynthPatch = SynthPresets.byName("Cathedral Scream Lead"),
    var enabled: Boolean = true,
    var volume: Float = 0.85f,
    var pan: Float = 0f,               // added to the sound's own pan
    var detuneCents: Double = 0.0,     // whole-layer pitch offset
    var octave: Int = 0,               // -3..3
    var velocityLow: Float = 0f,
    var velocityHigh: Float = 1f,
    var zoneLow: Int = 0,              // MIDI note, inclusive
    var zoneHigh: Int = 127
) {
    fun copy(): SynthLayer = SynthLayer(
        patch.copy(), enabled, volume, pan, detuneCents, octave,
        velocityLow, velocityHigh, zoneLow, zoneHigh
    )

    fun clampAll(): SynthLayer {
        volume = if (volume.isFinite()) volume.coerceIn(0f, 1.2f) else 0.85f
        pan = if (pan.isFinite()) pan.coerceIn(-1f, 1f) else -1f
        detuneCents = if (detuneCents.isFinite()) detuneCents.coerceIn(-1200.0, 1200.0) else -1200.0
        octave = octave.coerceIn(-3, 3)
        velocityLow = if (velocityLow.isFinite()) velocityLow.coerceIn(0f, 1f) else 0f
        velocityHigh = if (velocityHigh.isFinite()) velocityHigh.coerceIn(0f, 1f) else 0f
        if (velocityHigh < velocityLow) {
            val t = velocityLow; velocityLow = velocityHigh; velocityHigh = t
        }
        zoneLow = zoneLow.coerceIn(0, 127)
        zoneHigh = zoneHigh.coerceIn(0, 127)
        if (zoneHigh < zoneLow) {
            val t = zoneLow; zoneLow = zoneHigh; zoneHigh = t
        }
        patch.clampAll()
        return this
    }

    /**
     * How much this layer sounds for a key hit: 0 outside its zone /
     * velocity range, 1 well inside, crossfading at the edges.
     */
    fun gainFor(midi: Int, velocity: Float): Float {
        if (!enabled) return 0f
        if (midi < zoneLow || midi > zoneHigh) return 0f
        if (velocity < velocityLow || velocity > velocityHigh) return 0f
        var gain = 1f
        // 3-semitone crossfade inside zone edges (full-range = no fade).
        if (zoneLow > 0) gain = min(gain, (midi - zoneLow + 1) / 3f)
        if (zoneHigh < 127) gain = min(gain, (zoneHigh - midi + 1) / 3f)
        // Velocity crossfade inside range edges.
        if (velocityLow > 0f) {
            gain = min(gain, (velocity - velocityLow) / 0.12f + 0.25f)
        }
        if (velocityHigh < 1f) {
            gain = min(gain, (velocityHigh - velocity) / 0.12f + 0.25f)
        }
        return gain.coerceIn(0f, 1f)
    }

    /** The sound as this layer plays it (volume/pan/detune/octave). */
    fun adjustedPatch(gain: Float, normalize: Float): SynthPatch {
        val p = patch.copy()
        p.volume = (p.volume * volume * gain * normalize).coerceIn(0f, 1.2f)
        p.pan = (p.pan + pan).coerceIn(-1f, 1f)
        p.detuneCents = (p.detuneCents + detuneCents).coerceIn(-1200.0, 1200.0)
        p.transpose = (p.transpose + octave * 12).coerceIn(-36, 36)
        return p
    }
}

class LayeredSynth(
    var name: String = "My Layered Sound",
    val layers: MutableList<SynthLayer> = mutableListOf()
) {
    fun copy(): LayeredSynth =
        LayeredSynth(name, layers.map { it.copy() }.toMutableList())

    /** Layers that sound for this hit, with their gains. */
    fun activeFor(midi: Int, velocity: Float): List<Pair<SynthLayer, Float>> =
        layers.take(MAX_LAYERS).mapNotNull { layer ->
            val gain = layer.gainFor(midi, velocity)
            if (gain > 0.001f) layer to gain else null
        }

    companion object { const val MAX_LAYERS = 4 }
}

/** Ready-made layered combinations (original recipes). */
object LayeredPresets {
    private fun layer(
        sound: String, volume: Float = 0.85f, pan: Float = 0f,
        detune: Double = 0.0, octave: Int = 0,
        velLow: Float = 0f, velHigh: Float = 1f,
        zoneLow: Int = 0, zoneHigh: Int = 127
    ): SynthLayer = SynthLayer(
        patch = SynthPresets.byName(sound), enabled = true,
        volume = volume, pan = pan, detuneCents = detune, octave = octave,
        velocityLow = velLow, velocityHigh = velHigh,
        zoneLow = zoneLow, zoneHigh = zoneHigh
    ).clampAll()

    val ALL: List<LayeredSynth> = listOf(
        LayeredSynth("Piano + Strings", mutableListOf(
            layer("Grand Hall Piano", 0.9f),
            layer("String Ensemble", 0.55f)
        )),
        LayeredSynth("Piano + Pad Glow", mutableListOf(
            layer("Moonlit Piano Keys", 0.9f),
            layer("Moonlight Pad", 0.5f, octave = 1)
        )),
        LayeredSynth("Cathedral Choir Keys", mutableListOf(
            layer("Chapel Organ", 0.8f),
            layer("Choir Aahs", 0.6f),
            layer("Crypt Bell Keys", 0.35f, octave = 1)
        )),
        LayeredSynth("Bass Split Lead", mutableListOf(
            layer("Factory Reese Bass", 0.95f, zoneHigh = 59),
            layer("Cathedral Scream Lead", 0.85f, zoneLow = 60)
        )),
        LayeredSynth("Bass Split Arp", mutableListOf(
            layer("Dark Club Bass", 0.95f, zoneHigh = 55),
            layer("Midnight Arp", 0.8f, zoneLow = 56)
        )),
        LayeredSynth("Soft Piano Hard Brass", mutableListOf(
            layer("Dark Pop Piano", 0.9f, velHigh = 0.65f),
            layer("Synth Brass Stab", 0.85f, velLow = 0.55f)
        )),
        LayeredSynth("Wide Supersaw Stack", mutableListOf(
            layer("Supersaw Anthem", 0.8f, pan = -0.45f, detune = -9.0),
            layer("Supersaw Anthem", 0.8f, pan = 0.45f, detune = 9.0),
            layer("Sub Pulse Bass", 0.55f, octave = -1)
        )),
        LayeredSynth("Guitar + Organ Rock", mutableListOf(
            layer("Distortion Guitar-ish", 0.85f, pan = -0.3f),
            layer("Rock Organ", 0.7f, pan = 0.3f)
        )),
        LayeredSynth("Funeral Split", mutableListOf(
            layer("Funeral Organ", 0.9f, zoneHigh = 59),
            layer("Widow Lead", 0.8f, zoneLow = 60),
            layer("Ghost Pad", 0.4f)
        )),
        LayeredSynth("Terror Stack", mutableListOf(
            layer("Factory Drone", 0.75f, octave = -1),
            layer("Terror Choir Pad", 0.65f),
            layer("Metal Clang Synth", 0.4f, velLow = 0.6f),
            layer("Steam Hiss Synth", 0.3f, pan = 0.4f)
        )),
        LayeredSynth("Glass + Choir", mutableListOf(
            layer("Glass Lead", 0.8f),
            layer("Dark Choir Oohs", 0.6f, octave = -1),
            layer("Music Box", 0.35f, octave = 1)
        )),
        LayeredSynth("Club Bass + Stab", mutableListOf(
            layer("House Organ Bass", 0.9f, zoneHigh = 59),
            layer("Synth Brass Stab", 0.8f, zoneLow = 48)
        ))
    )

    fun byName(name: String): LayeredSynth =
        (ALL.firstOrNull { it.name == name } ?: ALL.first()).copy()
}

/** Live performance controls shared by sounding voices (V3.8). */
class SynthPerformance {
    @Volatile var pitchBendSemitones: Float = 0f  // -2..2
    @Volatile var modWheel: Float = 0f            // 0..1 vibrato+filter
}

/** Velocity curves, morphing and other performance math (testable). */
object SynthPerform {
    fun applyVelocityCurve(curve: SynthVelocityCurve, velocity: Float): Float {
        val v = velocity.coerceIn(0.05f, 1f)
        return when (curve) {
            SynthVelocityCurve.SOFT -> (0.35f + 0.65f * v).coerceIn(0.05f, 1f)
            SynthVelocityCurve.LINEAR -> v
            SynthVelocityCurve.HARD -> (v * v * 1.15f).coerceIn(0.05f, 1f)
            SynthVelocityCurve.FIXED -> 0.9f
        }
    }

    /** Blend two sounds: 0 = all [a], 1 = all [b]. Knobs slide, switches flip halfway. */
    fun morph(a: SynthPatch, b: SynthPatch, amountIn: Float): SynthPatch {
        val t = amountIn.coerceIn(0f, 1f)
        val out = if (t < 0.5f) a.copy() else b.copy()
        fun lerp(x: Float, y: Float): Float = x + (y - x) * t
        out.oscMix = lerp(a.oscMix, b.oscMix)
        out.pulseWidth = lerp(a.pulseWidth, b.pulseWidth)
        out.subLevel = lerp(a.subLevel, b.subLevel)
        out.noiseLevel = lerp(a.noiseLevel, b.noiseLevel)
        out.fmAmount = lerp(a.fmAmount, b.fmAmount)
        out.unisonDetune = lerp(a.unisonDetune, b.unisonDetune)
        out.glide = lerp(a.glide, b.glide)
        out.cutoff = lerp(a.cutoff, b.cutoff)
        out.resonance = lerp(a.resonance, b.resonance)
        out.filterEnvAmount = lerp(a.filterEnvAmount, b.filterEnvAmount)
        out.attack = lerp(a.attack, b.attack)
        out.decay = lerp(a.decay, b.decay)
        out.sustain = lerp(a.sustain, b.sustain)
        out.release = lerp(a.release, b.release)
        out.lfoRate = lerp(a.lfoRate, b.lfoRate)
        out.lfoDepth = lerp(a.lfoDepth, b.lfoDepth)
        out.distortion = lerp(a.distortion, b.distortion)
        out.chorus = lerp(a.chorus, b.chorus)
        out.delay = lerp(a.delay, b.delay)
        out.reverb = lerp(a.reverb, b.reverb)
        out.volume = lerp(a.volume, b.volume)
        out.pan = lerp(a.pan, b.pan)
        out.wavetablePosition = lerp(a.wavetablePosition, b.wavetablePosition)
        out.strumMs = lerp(a.strumMs, b.strumMs)
        out.humanize = lerp(a.humanize, b.humanize)
        out.name = when {
            t <= 0.01f -> a.name
            t >= 0.99f -> b.name
            else -> "${a.name} → ${b.name}"
        }
        out.category = if (t < 0.5f) a.category else b.category
        return out.clampAll()
    }

    /** A random layered combination from the preset library. */
    fun randomLayered(random: Random = Random.Default): LayeredSynth {
        val picks = SynthPresets.ALL.shuffled(random).take(3)
        val setup = LayeredSynth("Random Layers")
        setup.layers.add(SynthLayer(picks[0].copy(), true, 0.9f, -0.25f))
        setup.layers.add(
            SynthLayer(picks[1].copy(), true, 0.65f, 0.25f,
                detuneCents = random.nextDouble(-12.0, 12.0))
        )
        setup.layers.add(
            SynthLayer(picks[2].copy(), true, 0.5f, 0f,
                octave = listOf(-1, 0, 1).random(random),
                velocityLow = 0.55f)
        )
        setup.layers.forEach { it.clampAll() }
        return setup
    }
}


/** Expand one played key into chord/arp notes (plain, testable). */
object SynthExpand {
    fun chordNotes(patch: SynthPatch, midi: Int): List<Int> =
        patch.chord.intervals.map { (midi + it).coerceIn(0, 127) }.distinct()

    /** Arp pattern over held/chord notes, one cycle of indices. */
    fun arpSequence(mode: SynthArpMode, count: Int): List<Int> {
        if (count <= 0) return emptyList()
        return when (mode) {
            SynthArpMode.OFF -> listOf(0)
            SynthArpMode.UP -> (0 until count).toList()
            SynthArpMode.DOWN -> (count - 1 downTo 0).toList()
            SynthArpMode.UPDOWN ->
                if (count == 1) listOf(0)
                else (0 until count).toList() + (count - 2 downTo 1).toList()
            SynthArpMode.RANDOM -> (0 until count).toList() // shuffled live
            SynthArpMode.OCTAVE -> listOf(0, 0) // +12 handled by caller flag
        }
    }
}

/**
 * One sounding synth voice. Renders stereo samples into a block.
 * Effects (chorus/delay/reverb) are per-voice and deliberately
 * simple/cheap so a Galaxy A16 can run many voices.
 */
class SynthVoice(
    val patch: SynthPatch,
    midiIn: Int,
    val velocity: Float,
    private val sampleRate: Int = 48000,
    startDelaySamples: Int = 0,
    gateSamples: Int = -1,
    private val performance: SynthPerformance? = null,
    startMidiIn: Int = -1
) {
    val midi: Int = (midiIn + patch.octave * 12 + patch.transpose).coerceIn(0, 127)
    /** Finger pressure / slide while held, 0..1 (aftertouch-ish). */
    @Volatile var aftertouch: Float = 0f
    private var delayLeft = startDelaySamples
    private var gateLeft = gateSamples
    private var released = false
    private var finished = false
    val isFinished: Boolean get() = finished

    private val baseFreq = 440.0 * 2.0.pow((midi - 69) / 12.0) *
        2.0.pow(patch.detuneCents / 1200.0)
    private var freq = if (startMidiIn >= 0 &&
        patch.portamento != SynthPortamento.OFF && patch.glide > 0.001f
    ) {
        440.0 * 2.0.pow(
            ((startMidiIn + patch.octave * 12 + patch.transpose)
                .coerceIn(0, 127) - 69) / 12.0
        ) * 2.0.pow(patch.detuneCents / 1200.0)
    } else baseFreq
    private var targetFreq = baseFreq
    private val phases = DoubleArray(16)
    private var noiseState = (midi * 2654435761L).toInt() or 1
    private var ageSamples = 0L
    private var ageSec = 0.0
    private val secPerSample = 1.0 / sampleRate
    private var releaseStartLevel = 1f
    private var releaseAge = 0L

    // State-variable filter state.
    private var svLow = 0.0
    private var svBand = 0.0

    // Per-voice FX buffers, allocated LAZILY on first render
    // at quality < 3 (3.36). A slide spawns ~80 voices/block;
    // allocating ~110 KB of delay/reverb/chorus buffers for
    // every one was an allocation/GC storm that glitched the
    // A16 even though most slide voices are released at once.
    // Crowded (quality 3) voices never allocate them at all:
    // the lane's shared FX bus carries chorus/delay/reverb.
    private var delayBuf: FloatArray? = null
    private var delayPos = 0
    private var combBufs: Array<FloatArray>? = null
    private val combPos = IntArray(4)
    private var chorusBuf: FloatArray? = null
    private var chorusPos = 0
    private var fxReady = false
    private fun ensureFx() {
        if (fxReady) return
        fxReady = true
        if (patch.delay > 0.001f) delayBuf = FloatArray(sampleRate / 2)
        if (patch.reverb > 0.001f) combBufs = arrayOf(
            FloatArray(1557), FloatArray(1617),
            FloatArray(1491), FloatArray(1422)
        )
        if (patch.chorus > 0.001f) chorusBuf = FloatArray(4096)
    }
    /** Rough render cost of this patch, for the CPU guard. */
    val costUnits: Int = run {
        fun waveCost(w: SynthWave): Int = when (w) {
            SynthWave.SUPERSAW, SynthWave.WAVETABLE,
            SynthWave.HARMONIC -> 4
            SynthWave.FM -> 2
            else -> 1
        }
        2 + waveCost(patch.wave1) + waveCost(patch.wave2) +
            (if (patch.chorus > 0.001f) 1 else 0) +
            (if (patch.delay > 0.001f) 1 else 0) +
            (if (patch.reverb > 0.001f) 2 else 0) +
            (if (patch.distortion > 0.001f) 1 else 0)
    }

    // Invariants computed once (3.32): these were recomputed
    // (and unisonMul re-allocated) on every block per voice.
    private val unisonFull = patch.unisonVoices.coerceIn(1, 7)
    private val unisonMul = DoubleArray(7) { u ->
        val spread = if (unisonFull == 1) 0.0
            else (u.toDouble() / (unisonFull - 1) - 0.5) *
                patch.unisonDetune * 36.0
        2.0.pow(spread / 1200.0)
    }
    private val osc2Mul = 2.0.pow(patch.osc2Semitones / 12.0) *
        2.0.pow(patch.osc2DetuneCents / 1200.0)
    private val lfoHz = 0.05 * (280.0.pow(patch.lfoRate.toDouble()))
    private val filterQ = 1.6 - patch.resonance * 1.45
    private val keyTrackTerm = ((midi - 60) / 48f) * patch.keyTrack * 0.35f
    private val leftGain = cos((patch.pan + 1f) * PI / 4).toFloat()
    private val rightGain = sin((patch.pan + 1f) * PI / 4).toFloat()
    private val glideCoeff = if (patch.glide <= 0.001f ||
        patch.portamento == SynthPortamento.OFF) 1.0
        else 1.0 - exp(-1.0 / (sampleRate * (0.01 + patch.glide * 0.35)))
    private val fxTailSec = if (patch.chorus > 0.001f ||
        patch.delay > 0.001f || patch.reverb > 0.001f) 0.6f else 0.05f

    /** Held by a finger right now (steal these last). */
    var liveHeld: Boolean = false
    val isReleased: Boolean get() = released
    val isScheduled: Boolean get() = delayLeft > 0
    val age: Long get() = ageSamples
    /** Rough current loudness, for quietest-first stealing. */
    fun loudness(): Float =
        ampLevel() * velocity * patch.volume *
            if (delayLeft > 0) 0f else 1f

    // Fade-out (3.32 steal fade, 3.36 tail fade): a voice
    // leaving early fades instead of cutting mid-waveform.
    private var stealGain = 1f
    private var stealRate = 1f / (0.025f * sampleRate)
    var isStealing: Boolean = false
        private set
    fun beginStealFade(fadeSec: Float = 0.025f) {
        if (!isStealing) {
            isStealing = true; liveHeld = false
            stealRate = 1f / (fadeSec.coerceIn(0.005f, 1f) * sampleRate)
        }
    }
    /** Released tail that may fade early under extreme load.
     *  Held notes are never tail-faded (3.36: every held
     *  pitch keeps sounding). */
    val isTailFadable: Boolean
        get() = released && !liveHeld && !isStealing && delayLeft <= 0

    // Note-off arriving before the (sub-block) onset: the
    // note must still sound. Release is deferred until
    // ~2 ms after onset instead of silencing it (3.36 slide:
    // a finger can cross a key inside one render block).
    private var releaseAfterOnset = -1

    fun noteOff() {
        if (delayLeft > 0 && ageSamples == 0L && !released) {
            releaseAfterOnset = delayLeft + 96
            return
        }
        if (!released) {
            released = true
            releaseStartLevel = ampLevel()
            releaseAge = 0
        }
    }

    fun glideTo(newMidi: Int) {
        targetFreq = 440.0 * 2.0.pow(
            ((newMidi + patch.octave * 12 + patch.transpose)
                .coerceIn(0, 127) - 69) / 12.0
        ) * 2.0.pow(patch.detuneCents / 1200.0)
    }

    private fun adsr(
        ageSec: Double, a: Float, d: Float, s: Float,
        releasedNow: Boolean, relAgeSec: Double, r: Float,
        releaseFrom: Float
    ): Float {
        if (releasedNow) {
            val t = (relAgeSec / max(0.01f, r)).toFloat()
            return if (t >= 1f) 0f else releaseFrom * (1f - t)
        }
        return when {
            ageSec < a -> (ageSec / max(0.001f, a)).toFloat()
            ageSec < a + d -> {
                val t = ((ageSec - a) / max(0.01f, d)).toFloat()
                1f - (1f - s) * t
            }
            else -> s
        }
    }

    private fun ampLevel(): Float = adsr(
        ageSec, patch.attack, patch.decay, patch.sustain,
        released, releaseAge * secPerSample,
        patch.release, releaseStartLevel
    )

    private fun noise(): Float {
        // xorshift, deterministic per voice.
        var x = noiseState
        x = x xor (x shl 13); x = x xor (x ushr 17); x = x xor (x shl 5)
        noiseState = x
        return (x / Int.MAX_VALUE.toFloat()).coerceIn(-1f, 1f)
    }

    /** Quality tier for this block (0 full, 1 reduced, 2
     *  minimal): set by the player when many voices sound, so
     *  a crowded synth sheds oscillator work instead of
     *  dropping audio. Normal polyphony stays full quality. */
    private var quality = 0

    private fun osc(wave: SynthWave, phase: Double, freqHz: Double, pw: Float): Float {
        val t = phase - floor(phase)
        return when (wave) {
            SynthWave.SINE -> fastSin(t)
            SynthWave.TRIANGLE ->
                (2.0 * abs(2.0 * t - 1.0) - 1.0).toFloat() * -1f
            SynthWave.SAW -> {
                var v = 2.0 * t - 1.0
                // Soft edge to tame aliasing harshness a little.
                v -= 0.18 * fastSin(t)
                v.toFloat()
            }
            SynthWave.SQUARE -> if (t < 0.5) 0.82f else -0.82f
            SynthWave.PULSE -> if (t < pw) 0.85f else -0.85f
            SynthWave.SUPERSAW -> {
                // Crowded: fewer stack saws, same centre pitch.
                val half = when (quality) { 0 -> 3; 1 -> 2; 2 -> 1; else -> 0 }
                var sum = 0.0
                for (k in -half..half) {
                    val tt = (phase * (1.0 + k * 0.0018) + k * 0.13)
                    val frac = tt - floor(tt)
                    sum += 2.0 * frac - 1.0
                }
                (sum / (2.0 * half + 1.0) * 1.35).toFloat()
            }
            SynthWave.FM -> {
                val mod = fastSin(t * 2.0) * patch.fmAmount * 3.2f
                fastSin(t + mod / (2.0 * PI))
            }
            SynthWave.HARMONIC -> {
                var sum = 0.0
                val bright = 0.15 + patch.wavetablePosition * 0.8
                val harmonics = when (quality) { 0 -> 8; 1 -> 5; 2 -> 3; else -> 2 }
                var amp = 1.0
                for (h in 1..harmonics) {
                    sum += fastSin(t * h) * amp / h
                    amp *= bright
                }
                (sum * 0.75).toFloat()
            }
            SynthWave.WAVETABLE -> {
                // Morph through a small original wavetable: mellow
                // sine+octave -> hollow odd harmonics -> bright stack.
                val pos = patch.wavetablePosition.coerceIn(0f, 1f)
                var sum = 0.0
                val harmonics = when (quality) { 0 -> 12; 1 -> 7; 2 -> 4; else -> 2 }
                for (h in 1..harmonics) {
                    val mellow = if (h <= 2) 1.0 / h else 0.0
                    val hollow = if (h % 2 == 1) 1.0 / h else 0.08 / h
                    val bright = 1.0 / h.toDouble().pow(0.65)
                    val amp = if (pos < 0.5f) {
                        mellow + (hollow - mellow) * (pos * 2.0)
                    } else {
                        hollow + (bright - hollow) * ((pos - 0.5f) * 2.0)
                    }
                    sum += fastSin(t * h) * amp
                }
                (sum * 0.62).toFloat()
            }
            SynthWave.NOISE -> noise()
        }
    }

    private fun distort(x: Float): Float {
        val amt = patch.distortion
        if (amt <= 0.001f) return x
        val drive = 1f + amt * 9f
        val wet = when (patch.distortionType) {
            DistortionType.BITCRUSH -> {
                val steps = max(4f, 64f * (1f - amt) + 4f)
                floor(x * steps) / steps
            }
            DistortionType.FUZZ -> if (quality >= 3) fastTanhApprox(x * drive * 1.6f) else fastTanh(x * drive * 1.6f)
            DistortionType.HARSH_CLIP -> (x * drive).coerceIn(-0.9f, 0.9f)
            DistortionType.WAVEFOLD -> {
                var v = x * drive
                while (v > 1f || v < -1f) {
                    v = if (v > 1f) 2f - v else -2f - v
                }
                v
            }
            DistortionType.TUBE -> {
                val v = x * drive
                (v / (1f + abs(v) * 0.7f)).coerceIn(-1f, 1f)
            }
            else -> if (quality >= 3) fastTanhApprox(x * drive) else fastTanh(x * drive)
        }
        return x * (1f - amt * 0.75f) + wet * amt * 0.75f
    }

    /** Add this voice into interleaved stereo [out].
     *  [qualityIn] 0 full / 1 reduced / 2 minimal oscillator
     *  work when the lane is crowded (3.32 graceful shed). */
    fun renderInto(out: FloatArray, frames: Int, qualityIn: Int = 0) {
        if (finished) return
        quality = qualityIn.coerceIn(0, 3)
        // Scheduled (arp/strum/sub-block onset) voices that do
        // not start in this block cost O(1), not a frame loop.
        if (delayLeft > frames) {
            delayLeft -= frames
            if (releaseAfterOnset > 0) releaseAfterOnset -= frames
            return
        }
        if (quality >= 3) { renderQ3(out, frames); return }
        ensureFx()
        // Supersaw/wavetable/harmonic are already stacks of
        // oscillators; unison 7 on top was 49 saws per voice
        // for no audible gain. Cap the multiplier for those
        // waves, and shed further when crowded (3.32).
        val stacked = patch.wave1 == SynthWave.SUPERSAW ||
            patch.wave1 == SynthWave.WAVETABLE ||
            patch.wave1 == SynthWave.HARMONIC
        val unison = when {
            quality >= 3 -> 1
            quality == 2 -> min(unisonFull, if (stacked) 1 else 2)
            quality == 1 -> min(unisonFull, if (stacked) 2 else 3)
            stacked -> min(unisonFull, 3)
            else -> unisonFull
        }
        var cachedFCoeff = 0.0
        // Control-rate caches for crowded tiers (3.36): LFO,
        // vibrato/bend and filter coeff move slowly; updating
        // them every 16-32 samples instead of per sample is
        // inaudible in a dense mix and much cheaper. Quality
        // 0/1 keep the exact 3.32 per-sample path.
        val controlRate = quality >= 2
        var cachedLfo = 0f
        var cachedPitchMul = 1.0
        val bend0 = performance?.pitchBendSemitones ?: 0f
        val mod0 = performance?.modWheel ?: 0f
        for (frame in 0 until frames) {
            if (releaseAfterOnset > 0) {
                releaseAfterOnset--
                if (releaseAfterOnset == 0) noteOff()
            }
            if (delayLeft > 0) { delayLeft--; continue }
            if (gateLeft == 0 && !released) noteOff()
            if (gateLeft > 0) gateLeft--
            ageSamples++
            ageSec += secPerSample
            if (released) releaseAge++
            val amp = ampLevel()
            if (released && amp <= 0.0005f &&
                releaseAge > sampleRate * 0.05
            ) {
                // Let delay/reverb tail ring a little, then
                // finish. Crowded tiers use the shared lane
                // FX tail, so the voice itself ends sooner.
                val tail = if (quality >= 3) 0.02f
                    else if (quality == 2) min(fxTailSec, 0.15f)
                    else fxTailSec
                if (releaseAge > sampleRate *
                    (patch.release + tail)
                ) {
                    finished = true
                    return
                }
            }
            // LFO (control-rate when crowded)
            if (!controlRate || frame % 16 == 0) {
                cachedLfo = if (patch.lfoDepth > 0.001f)
                    fastSin(lfoHz * ageSec) else 0f
                var pm = 1.0
                if (patch.lfoTarget == SynthLfoTarget.PITCH) {
                    pm = 2.0.pow(
                        (cachedLfo * patch.lfoDepth * 1.5) / 12.0
                    )
                }
                if (bend0 != 0f || mod0 > 0.001f) {
                    val vibrato = fastSin(5.5 * ageSec) * mod0 * 0.35
                    pm *= 2.0.pow((bend0 + vibrato) / 12.0)
                }
                cachedPitchMul = pm
            }
            val lfo = cachedLfo
            val mod = mod0
            freq += (targetFreq - freq) * glideCoeff
            val pitchMul = cachedPitchMul
            val pw = if (patch.lfoTarget == SynthLfoTarget.PULSE) {
                (patch.pulseWidth + lfo * patch.lfoDepth * 0.35f)
                    .coerceIn(0.05f, 0.95f)
            } else patch.pulseWidth

            // Release tail: once the amp is silent, only the
            // chorus/delay/reverb ring below still matters.
            // Skipping oscillators+filter for tail voices is a
            // big saving when dense songs stack up releases.
            val tailOnly = released && amp <= 0.001f
            var filtered = 0f
            if (!tailOnly) {
                var sample = 0f
                // Oscillator 1 with unison spread.
                var osc1 = 0f
                for (u in 0 until unison) {
                    val f = freq * pitchMul * unisonMul[u]
                    phases[u] += f / sampleRate
                    osc1 += osc(patch.wave1, phases[u], f, pw)
                }
                osc1 /= max(1f, unison * 0.72f)
                // Oscillator 2.
                val f2 = freq * pitchMul * osc2Mul
                phases[8] += f2 / sampleRate
                val osc2 = osc(patch.wave2, phases[8], f2, pw)
                sample = osc1 * (1f - patch.oscMix) + osc2 * patch.oscMix
                // Sub oscillator (sine, one octave down).
                if (patch.subLevel > 0.001f) {
                    phases[9] += (freq * pitchMul * 0.5) / sampleRate
                    sample += fastSin(phases[9]) *
                        patch.subLevel * 0.65f
                }
                if (patch.noiseLevel > 0.001f && quality < 3) {
                    sample += noise() * patch.noiseLevel * 0.5f
                }
                sample *= amp * velocity

                // Filter (state-variable), cutoff in Hz from 0..1
                // knob. Coefficient at control rate (every 16
                // samples): envelope/LFO move slowly, and pow+sin
                // per sample per voice was a dense-song cost.
                if (frame % (if (controlRate) 32 else 16) == 0 || cachedFCoeff == 0.0) {
                    val fEnv = adsr(
                        ageSec, patch.filterAttack, patch.filterDecay,
                        patch.filterSustain, released,
                        releaseAge * secPerSample,
                        patch.filterRelease, 1f
                    )
                    var cutoffNorm = patch.cutoff +
                        fEnv * patch.filterEnvAmount * 0.55f
                    if (patch.lfoTarget == SynthLfoTarget.FILTER) {
                        cutoffNorm += lfo * patch.lfoDepth * 0.35f
                    }
                    cutoffNorm += keyTrackTerm
                    cutoffNorm += mod * 0.22f +
                        aftertouch * patch.aftertouchAmount * 0.35f
                    cutoffNorm = if (cutoffNorm.isFinite()) cutoffNorm.coerceIn(0.01f, 1f) else 0.01f
                    val cutoffHz = 55.0 * (220.0.pow(cutoffNorm.toDouble()))
                    cachedFCoeff = (2.0 * sin(PI * min(cutoffHz, sampleRate * 0.45) /
                        sampleRate)).coerceIn(0.001, 0.85)
                }
                val fCoeff = cachedFCoeff
                val q = filterQ
                if (!svLow.isFinite() || !svBand.isFinite()) {
                    svLow = 0.0; svBand = 0.0
                }
                val high = sample - svLow - q * svBand
                svBand += fCoeff * high
                svLow += fCoeff * svBand
                filtered = when (patch.filterType) {
                    SynthFilterType.LOWPASS -> svLow.toFloat()
                    SynthFilterType.BANDPASS -> (svBand * 1.4).toFloat()
                    SynthFilterType.HIGHPASS -> high.toFloat()
                }
                if (!filtered.isFinite()) filtered = 0f
                filtered = distort(filtered)
                if (patch.lfoTarget == SynthLfoTarget.VOLUME) {
                    filtered *= (1f - patch.lfoDepth * 0.5f +
                        lfo * patch.lfoDepth * 0.5f)
                }
                filtered *= patch.volume * 0.55f *
                    (1f + aftertouch * patch.aftertouchAmount * 0.35f)
            }
            // Chorus (modulated short delay).
            var wet = filtered
            val cBuf = chorusBuf
            if (cBuf != null && quality < 2) {
                cBuf[chorusPos] = filtered
                val mod = (fastSin(0.35 * ageSec) * 0.5f + 0.5f)
                val back = (240 + mod * 700).toInt()
                val idx = (chorusPos - back + cBuf.size) % cBuf.size
                wet += cBuf[idx] * patch.chorus * 0.45f
                chorusPos = (chorusPos + 1) % cBuf.size
            }
            // Tempo-ish dotted delay. Quality 3: shared lane FX.
            val dBuf = delayBuf
            if (dBuf != null && quality < 3) {
                val delayed = dBuf[delayPos]
                dBuf[delayPos] = wet + delayed * 0.38f
                wet += delayed * patch.delay * 0.5f
                delayPos = (delayPos + 1) % dBuf.size
            }
            // Small comb reverb.
            val combs = combBufs
            if (combs != null && quality < 3) {
                var verb = 0f
                val combCount = if (quality == 0) combs.size else 2
                for (c in 0 until combCount) {
                    val buf = combs[c]
                    val pos = combPos[c]
                    val v = buf[pos]
                    buf[pos] = wet * 0.35f + v * 0.72f
                    combPos[c] = (pos + 1) % buf.size
                    verb += v
                }
                wet += verb * patch.reverb * if (quality == 0) 0.22f else 0.34f
            }
            if (isStealing) {
                stealGain -= stealRate
                if (stealGain <= 0f) { finished = true; return }
                wet *= stealGain
            }
            out[frame * 2] += wet * leftGain
            out[frame * 2 + 1] += wet * rightGain
        }
    }


    /**
     * Lean crowded-tier render (3.36 quality 3): float math,
     * control-rate envelope/LFO/filter, simplified oscillator
     * stacks, no per-voice FX (shared lane FX instead), and
     * stride-2 rendering: compute every second sample and
     * hold it for two frames, phases/envelope/age advancing
     * the full stride so pitch and timing stay exact. Every
     * note/pitch/envelope still sounds; only internal
     * waveform resolution sheds so hundreds of voices fit.
     */
    private fun renderQ3(out: FloatArray, frames: Int) {
        val p = patch
        var phase1 = (phases[0] - floor(phases[0])).toFloat()
        var phase2 = (phases[8] - floor(phases[8])).toFloat()
        var phaseSub = (phases[9] - floor(phases[9])).toFloat()
        var low = svLow.toFloat()
        var band = svBand.toFloat()
        val q = filterQ.toFloat()
        val oscMix = p.oscMix
        val subLevel = p.subLevel * 0.65f
        val pw = p.pulseWidth
        val bend = performance?.pitchBendSemitones ?: 0f
        val mod = performance?.modWheel ?: 0f
        var amp = 0f
        var ampStep = 0f
        var inc1 = 0f
        var inc2 = 0f
        var fCoeff = 0.1f
        var volFactor = p.volume * 0.55f
        // Distortion coefficients hoisted out of the loop:
        // distort() re-derived them and re-branched on type
        // per sample per voice (profiled hot in dense lanes).
        val distAmt = p.distortion
        val distDrive = 1f + distAmt * 9f
        val distDry = 1f - distAmt * 0.75f
        val distWet = distAmt * 0.75f
        val distSimple = distAmt > 0.001f &&
            p.distortionType != DistortionType.BITCRUSH &&
            p.distortionType != DistortionType.HARSH_CLIP &&
            p.distortionType != DistortionType.WAVEFOLD &&
            p.distortionType != DistortionType.TUBE
        val distGain = if (p.distortionType ==
            DistortionType.FUZZ) distDrive * 1.6f else distDrive
        var lfo = 0f
        var frame = 0
        var sinceControl = 64
        while (frame < frames) {
            val framesHere = min(2, frames - frame)
            sinceControl += framesHere
            if (sinceControl >= 64) {
                sinceControl = 0
                if (!low.isFinite() || !band.isFinite()) {
                    low = 0f; band = 0f
                }
                ageSec = ageSamples * secPerSample
                val newAmp = ampLevel()
                ampStep = (newAmp - amp) / 32f
                if (frame == 0) { amp = newAmp; ampStep = 0f }
                if (released && newAmp <= 0.0005f &&
                    releaseAge > sampleRate * (p.release + 0.02f)
                ) {
                    finished = true
                    break
                }
                lfo = if (p.lfoDepth > 0.001f) {
                    fastSin(lfoHz * ageSec)
                } else 0f
                freq += (targetFreq - freq) *
                    (1.0 - (1.0 - glideCoeff).let {
                        val g16 = it * it * it * it * it * it * it * it *
                            it * it * it * it * it * it * it * it
                        val g32 = g16 * g16
                        g32 * g32
                    })
                var pitchMul = 1.0
                if (p.lfoTarget == SynthLfoTarget.PITCH) {
                    pitchMul = 2.0.pow(
                        (lfo * p.lfoDepth * 1.5) / 12.0
                    )
                }
                if (bend != 0f || mod > 0.001f) {
                    val vibrato = fastSin(5.5 * ageSec) * mod * 0.35
                    pitchMul *= 2.0.pow((bend + vibrato) / 12.0)
                }
                // Stride 2: phase advances two samples per step.
                inc1 = (freq * pitchMul * 2.0 / sampleRate).toFloat()
                inc2 = (freq * pitchMul * osc2Mul * 2.0 / sampleRate)
                    .toFloat()
                val fEnv = adsr(
                    ageSec, p.filterAttack, p.filterDecay,
                    p.filterSustain, released,
                    releaseAge * secPerSample, p.filterRelease, 1f
                )
                var cutoffNorm = p.cutoff +
                    fEnv * p.filterEnvAmount * 0.55f
                if (p.lfoTarget == SynthLfoTarget.FILTER) {
                    cutoffNorm += lfo * p.lfoDepth * 0.35f
                }
                cutoffNorm += keyTrackTerm + mod * 0.22f +
                    aftertouch * p.aftertouchAmount * 0.35f
                cutoffNorm = if (cutoffNorm.isFinite()) {
                    cutoffNorm.coerceIn(0.01f, 1f)
                } else 0.01f
                val cutoffHz = 55.0 *
                    (220.0.pow(cutoffNorm.toDouble()))
                // Filter runs at half rate under stride 2, so
                // the coefficient uses the half rate to keep
                // the same cutoff frequency.
                fCoeff = (2.0 * sin(
                    PI * min(cutoffHz, sampleRate * 0.225) /
                        (sampleRate / 2.0)
                )).toFloat().coerceIn(0.001f, 0.85f)
                volFactor = p.volume * 0.55f *
                    (1f + aftertouch * p.aftertouchAmount * 0.35f)
                if (p.lfoTarget == SynthLfoTarget.VOLUME) {
                    volFactor *= (1f - p.lfoDepth * 0.5f +
                        lfo * p.lfoDepth * 0.5f)
                }
            }
            if (releaseAfterOnset > 0) {
                releaseAfterOnset -= framesHere
                if (releaseAfterOnset <= 0) noteOff()
            }
            if (delayLeft > 0) {
                val skip = min(framesHere, delayLeft)
                delayLeft -= skip; frame += skip; continue
            }
            if (gateLeft == 0 && !released) noteOff()
            if (gateLeft > 0) gateLeft -= framesHere
            ageSamples += framesHere
            if (released) releaseAge += framesHere
            amp += ampStep
            val tailOnly = released && amp <= 0.001f
            var wet = 0f
            if (!tailOnly) {
                phase1 += inc1
                if (phase1 >= 1f) phase1 -= phase1.toInt().toFloat()
                phase2 += inc2
                if (phase2 >= 1f) phase2 -= phase2.toInt().toFloat()
                val osc1 = oscQ3(p.wave1, phase1, pw)
                val osc2 = oscQ3(p.wave2, phase2, pw)
                var sample = osc1 * (1f - oscMix) + osc2 * oscMix
                if (subLevel > 0.001f) {
                    phaseSub += inc1 * 0.5f
                    if (phaseSub >= 1f) {
                        phaseSub -= phaseSub.toInt().toFloat()
                    }
                    sample += fastSinF(phaseSub) * subLevel
                }
                sample *= amp * velocity
                val high = sample - low - q * band
                band += fCoeff * high
                low += fCoeff * band
                var filtered = when (p.filterType) {
                    SynthFilterType.LOWPASS -> low
                    SynthFilterType.BANDPASS -> band * 1.4f
                    SynthFilterType.HIGHPASS -> high
                }
                if (distSimple) {
                    filtered = filtered * distDry +
                        fastTanhApprox(filtered * distGain) * distWet
                } else if (distAmt > 0.001f) {
                    filtered = distort(filtered)
                }
                wet = filtered * volFactor
            }
            if (isStealing) {
                stealGain -= stealRate * framesHere
                if (stealGain <= 0f) { finished = true; break }
                wet *= stealGain
            }
            val wl = wet * leftGain
            val wr = wet * rightGain
            for (j in 0 until framesHere) {
                val idx = (frame + j) * 2
                if (idx + 1 < out.size) {
                    out[idx] += wl
                    out[idx + 1] += wr
                }
            }
            frame += framesHere
        }
        phases[0] = phase1.toDouble()
        phases[8] = phase2.toDouble()
        phases[9] = phaseSub.toDouble()
        svLow = low.toDouble()
        svBand = band.toDouble()
        ageSec = ageSamples * secPerSample
    }

    private fun oscQ3(wave: SynthWave, t: Float, pw: Float): Float =
        when (wave) {
            SynthWave.SINE -> fastSinF(t)
            SynthWave.TRIANGLE ->
                (2f * abs(2f * t - 1f) - 1f) * -1f
            // Naive saw at q3: the sine edge-softening cost a
            // table lookup per sample per voice; in a dense
            // mix the centre pitch is what carries.
            SynthWave.SAW, SynthWave.SUPERSAW -> 2f * t - 1f
            SynthWave.SQUARE -> if (t < 0.5f) 0.82f else -0.82f
            SynthWave.PULSE -> if (t < pw) 0.85f else -0.85f
            SynthWave.FM -> {
                val mod = fastSinF(t * 2f) *
                    patch.fmAmount * 3.2f
                fastSinF(t + mod * 0.15915494f)
            }
            SynthWave.HARMONIC ->
                (fastSinF(t) + fastSinF(t * 2f) * 0.3f) * 0.75f
            SynthWave.WAVETABLE ->
                (fastSinF(t) + fastSinF(t * 2f) * 0.35f) * 0.62f
            SynthWave.NOISE -> noise()
        }

    companion object {
        // Sine table (3.32): sin() per sample per harmonic per
        // voice was the single biggest dense-synth cost.
        // 8192 entries + linear interpolation is inaudibly
        // close and several times cheaper on a basic phone.
        private val SINE_TABLE = FloatArray(8192) {
            sin(2.0 * PI * it / 8192.0).toFloat()
        }
        /** Float sine of [cycles] for the lean q3 path. */
        fun fastSinF(cycles: Float): Float {
            var t = cycles - kotlin.math.floor(cycles)
            if (!t.isFinite()) t = 0f
            val pos = t * 8192f
            val i0 = pos.toInt() and 8191
            val frac = pos - pos.toInt()
            val a = SINE_TABLE[i0]
            val b = SINE_TABLE[(i0 + 1) and 8191]
            return a + (b - a) * frac
        }
        /** Sine of [cycles] (1.0 = one full cycle). */
        fun fastSin(cycles: Double): Float {
            var t = cycles - floor(cycles)
            if (!t.isFinite()) t = 0.0
            val pos = (t * 8192.0).toFloat()
            val i0 = pos.toInt() and 8191
            val frac = pos - pos.toInt()
            val a = SINE_TABLE[i0]
            val b = SINE_TABLE[(i0 + 1) and 8191]
            return a + (b - a) * frac
        }
    }
}

/**
 * The synth's own playback lane: live keys + a saved synth song
 * playing/looping independently, mixed over whatever else the app
 * is doing (grid, vocals, other tabs). Thread-safe via caller lock
 * in AudioPlayer; also used standalone for offline rendering.
 */
class SynthPlayer(private val sampleRate: Int = 48000) {
    private val voices = mutableListOf<SynthVoice>()
    /** Stolen voices fading out (~25 ms), never cut (3.32). */
    private val dyingVoices = mutableListOf<SynthVoice>()
    private val liveVoices = mutableMapOf<Int, MutableList<SynthVoice>>()
    // Lane scratch + smoothed polyphony gain (3.32): voices
    // sum here first so the lane can turn itself down as
    // notes pile up, instead of saturating the output stage.
    private var scratch = FloatArray(0)
    private var polyGain = 1f
    // Lane peak limiter (ported from DarkFamiliar 3.32,
    // which sounded clean on Bunny's A16): if the lane
    // still peaks past the ceiling after polyphony gain,
    // turn the whole lane down smoothly for that block
    // instead of slamming the output soft-knee. Normal
    // playing peaks under it: sound unchanged.
    var laneCeiling: Float = 0.99f
        set(value) { field = value.coerceIn(0.2f, 0.99f) }
    private var laneGain = 1f

    @Volatile var songPlaying: Boolean = false
        private set
    @Volatile var songName: String = ""
        private set
    private var song: SynthSong? = null
    private var songStepPos = 0.0
    private var firedUpToStep = -1.0
    @Volatile var songVolume: Float = 0.85f

    fun activeVoiceCount(): Int = voices.size
    fun dyingVoiceCountForTest(): Int = dyingVoices.size
    /** Sounding incl. fading tails (what the CPU hears). */
    fun soundingVoiceCount(): Int =
        voices.count { !it.isScheduled } + dyingVoices.size
    fun costUnits(): Int =
        voices.sumOf { it.costUnits } +
            dyingVoices.sumOf { it.costUnits }
    /** Accounting: every note-on / voice ever spawned here.
     *  Tests prove no note is dropped (3.36). */
    var totalNotesOn: Long = 0
        private set
    var totalVoicesSpawned: Long = 0
        private set
    private fun soundingCount(): Int =
        voices.count { !it.isScheduled }

    /**
     * Resource guard (Dec 18 2026): live voice cap. Each synth
     * voice carries delay/reverb buffers (~120 KB), so the old
     * fixed 128 per lane could retain ~15 MB per lane and swamp
     * a basic phone. Offline rendering keeps the generous
     * default; the audio player lowers this live by render CPU.
     */
    // 3.36: this is a SAFETY cap only (anti-runaway), set far
    // above anything fingers/grid/songs produce. It is NOT
    // the glitch fix and must not be reached in dense tests:
    // every note sounds, crowded tiers just render cheaper.
    var voiceCap: Int = 384
        set(value) { field = value.coerceIn(4, 1024) }

    /** Soft tail budget: above this many sounding voices,
     *  already-released tails (never held notes) fade over
     *  ~120 ms, oldest/quietest first, so a long-release
     *  slide cannot pile up thousands of inaudible tails.
     *  Every note attack and every held pitch still sounds. */
    @Volatile var tailBudget: Int = 64
        set(value) { field = value.coerceIn(16, 1024) }

    /** Quality floor set by the mixer from TOTAL voices across
     *  grid+synth+lanes (3.32): one lane alone looks uncrowded
     *  while four lanes together overrun the block. */
    @Volatile var qualityFloor: Int = 0
        set(value) { field = value.coerceIn(0, 3) }

    /** Pitch bend + mod wheel, shared by live voices (V3.8). */
    val performance = SynthPerformance()
    private var lastLiveMidi = -1

    fun setPitchBend(semitones: Float) {
        performance.pitchBendSemitones = if (semitones.isFinite()) semitones.coerceIn(-2f, 2f) else 0f
    }

    fun setModWheel(amount: Float) {
        performance.modWheel = if (amount.isFinite()) amount.coerceIn(0f, 1f) else 0f
    }

    /** Finger pressure/slide on a held key opens its sound up. */
    fun setAftertouch(midi: Int, amount: Float) {
        liveVoices[midi]?.forEach {
            it.aftertouch = amount.coerceIn(0f, 1f)
        }
    }

    private fun shapedVelocity(patch: SynthPatch, velocityIn: Float): Float {
        val curved = SynthPerform.applyVelocityCurve(
            patch.velocityCurve, velocityIn
        )
        return (0.75f + (curved - 0.75f) *
            patch.touchSensitivity.coerceIn(0f, 1f)).coerceIn(0.05f, 1f)
    }

    private fun humanDelay(patch: SynthPatch): Int =
        if (patch.humanize <= 0.001f) 0
        else (Random.nextFloat() * patch.humanize * 0.03f * sampleRate).toInt()

    private fun humanVelocity(patch: SynthPatch, velocity: Float): Float =
        if (patch.humanize <= 0.001f) velocity
        else (velocity * (1f + (Random.nextFloat() - 0.5f) *
            patch.humanize * 0.35f)).coerceIn(0.05f, 1f)

    /**
     * Spawn voices for one sound at one key: chord expansion, strum
     * stagger, humanize looseness, arp with step pattern, portamento.
     */
    private fun spawn(
        patch: SynthPatch, midi: Int, velocity: Float,
        list: MutableList<SynthVoice>,
        gateSamples: Int = -1, baseDelaySamples: Int = 0,
        live: Boolean = true,
        // 3.32: one key must not allocate unbounded voices
        // (arp+chord+layers was hundreds, under the audio
        // lock). Earliest notes win; the rest never spawn.
        budget: Int = Int.MAX_VALUE
    ) {
        var remaining = budget
        if (patch.arpMode != SynthArpMode.OFF && live) {
            val notes = SynthExpand.chordNotes(patch, midi)
            val seq = SynthExpand.arpSequence(patch.arpMode, notes.size)
            val stepSamples = (sampleRate * 60.0 / 140.0 / 4.0 *
                patch.arpRateSteps).toInt().coerceAtLeast(256)
            var tick = 0
            repeat(16) {
                for (idx in seq) {
                    val gate = patch.arpPattern.steps[
                        tick % patch.arpPattern.steps.size
                    ]
                    if (gate > 0.001f && remaining > 0) {
                        remaining--
                        val note = if (patch.arpMode == SynthArpMode.OCTAVE &&
                            tick % 2 == 1
                        ) notes[0] + 12
                        else notes[idx.coerceIn(0, notes.size - 1)]
                        val v = SynthVoice(
                            patch.copy(), note,
                            humanVelocity(patch, velocity * gate),
                            sampleRate,
                            startDelaySamples = baseDelaySamples +
                                tick * stepSamples + humanDelay(patch),
                            gateSamples = (stepSamples * 0.9).toInt(),
                            performance = performance,
                            startMidiIn = lastLiveMidi
                        )
                        v.liveHeld = live
                        voices.add(v); list.add(v); totalVoicesSpawned++
                    }
                    tick++
                }
            }
        } else {
            for ((index, note) in SynthExpand.chordNotes(patch, midi)
                .withIndex()) {
                if (remaining <= 0) break
                remaining--
                val strumDelay = (index * patch.strumMs / 1000f *
                    sampleRate).toInt()
                val v = SynthVoice(
                    patch.copy(), note, humanVelocity(patch, velocity),
                    sampleRate,
                    startDelaySamples = baseDelaySamples + strumDelay +
                        humanDelay(patch),
                    gateSamples = gateSamples,
                    performance = if (live) performance else null,
                    startMidiIn = if (live) lastLiveMidi else -1
                )
                v.liveHeld = live
                voices.add(v); list.add(v); totalVoicesSpawned++
            }
        }
    }

    /** Voices one key may spawn across all its layers. */
    private fun keyBudget(): Int = 192

    /** Play one key now (chord mode expands it).
     *  [startDelaySamples] places the onset inside the next
     *  render block (queued slide events keep their order). */
    fun noteOn(
        patch: SynthPatch, midiIn: Int, velocityIn: Float,
        startDelaySamples: Int = 0
    ) {
        totalNotesOn++
        val midi = midiIn
        val velocity = shapedVelocity(patch, velocityIn)
        // Legato portamento: slide the held voice to the new key
        // instead of starting a new note (single-note sounds only).
        if (patch.portamento == SynthPortamento.LEGATO &&
            patch.glide > 0.001f && patch.arpMode == SynthArpMode.OFF &&
            patch.chord == SynthChord.OFF && liveVoices.isNotEmpty() &&
            midi !in liveVoices
        ) {
            val held = liveVoices.values.first()
            held.forEach { it.glideTo(midi) }
            liveVoices.clear()
            liveVoices[midi] = held
            lastLiveMidi = midi
            return
        }
        noteOff(midi)
        val list = mutableListOf<SynthVoice>()
        // Chord stack gain (DarkFamiliar 3.32): a key
        // expanding to >4 voices must not be that many
        // times as loud; <=4 voices unchanged.
        val stack = SynthExpand.chordNotes(patch, midi).size
        val stackVel = if (patch.arpMode != SynthArpMode.OFF ||
            stack <= 4
        ) velocity else velocity *
            kotlin.math.sqrt(4f / stack).coerceAtLeast(0.3f)
        spawn(
            patch, midi, stackVel, list, budget = keyBudget(),
            baseDelaySamples = startDelaySamples.coerceAtLeast(0)
        )
        liveVoices[midi] = list
        lastLiveMidi = midi
        trimVoices()
    }

    /**
     * Play one key through a layered setup: every layer whose key
     * zone and velocity range include this hit sounds together.
     * Returns how many layers sounded.
     */
    fun noteOn(
        setup: LayeredSynth, midiIn: Int, velocityIn: Float,
        startDelaySamples: Int = 0
    ): Int {
        totalNotesOn++
        val active = setup.activeFor(midiIn, velocityIn)
        noteOff(midiIn)
        val list = mutableListOf<SynthVoice>()
        val normalize = if (active.size <= 1) 1f
            else 1f / kotlin.math.sqrt(active.size.toFloat())
        val perLayer = max(32, keyBudget() / max(1, active.size))
        for ((layer, gain) in active) {
            val patch = layer.adjustedPatch(gain, normalize)
            spawn(
                patch, midiIn, shapedVelocity(patch, velocityIn), list,
                budget = perLayer,
                baseDelaySamples = startDelaySamples.coerceAtLeast(0)
            )
        }
        liveVoices[midiIn] = list
        lastLiveMidi = midiIn
        trimVoices()
        return active.size
    }

    fun noteOff(midi: Int) {
        liveVoices.remove(midi)?.forEach {
            it.liveHeld = false; it.noteOff()
        }
    }

    /**
     * One grid block on a synth row (Record Keys to Grid): spawn
     * the stored patch/layered sound with the block's gate length,
     * starting [delaySamples] into the current render block.
     * Chord/strum expansion works like a synth song note.
     */
    fun gridNoteOn(
        patch: SynthPatch?, layered: LayeredSynth?,
        midi: Int, velocity: Float,
        gateSamples: Int, delaySamples: Int
    ) {
        val sink = mutableListOf<SynthVoice>()
        if (layered != null) {
            val active = layered.activeFor(midi, velocity)
            val normalize = if (active.size <= 1) 1f
                else 1f / kotlin.math.sqrt(active.size.toFloat())
            for ((layer, gain) in active) {
                spawn(
                    layer.adjustedPatch(gain, normalize), midi,
                    velocity, sink, gateSamples = gateSamples,
                    baseDelaySamples = delaySamples, live = false
                )
            }
        } else if (patch != null) {
            spawn(
                patch, midi, velocity, sink,
                gateSamples = gateSamples,
                baseDelaySamples = delaySamples, live = false
            )
        }
        trimVoices()
    }

    fun allNotesOff() {
        voices.forEach { it.liveHeld = false; it.noteOff() }
        liveVoices.clear()
    }

    /**
     * Hard clear for a fresh Play (3.37): no releasing tails or
     * frozen polyphony/lane gain from the last play sounding
     * into the next one. Live-keys lanes never call this —
     * only the grid synth-row lane inside RenderSession.seek.
     */
    fun clearAllVoices() {
        voices.clear()
        dyingVoices.clear()
        liveVoices.clear()
        polyGain = 1f
        laneGain = 1f
    }

    fun playSong(newSong: SynthSong) {
        song = newSong.copy()
        songName = newSong.name
        songVolume = newSong.volume
        songStepPos = 0.0
        firedUpToStep = -0.0001
        songPlaying = true
    }

    fun stopSong() {
        songPlaying = false
        songName = ""
        // Song voices release naturally; live keys keep working.
    }

    fun currentSongStep(): Double = songStepPos

    /**
     * Graceful shed (3.32): when sounding voices pass the cap,
     * steal the quietest first (released tails before held
     * notes, oldest breaking ties) and fade it over ~25 ms.
     * The old code hard-cut the oldest voice mid-waveform.
     * Scheduled arp notes do not count as sounding, but the
     * total list is bounded too: farthest-future notes drop
     * silently (they have not sounded, so no click).
     */
    private fun trimVoices() {
        // Scheduled arp/strum voices are O(1) until due and
        // hold no FX buffers; only a runaway bound applies.
        while (voices.size > voiceCap + 1024) {
            var farthest: SynthVoice? = null
            for (v in voices) if (v.isScheduled) farthest = v
            val drop = farthest ?: break
            voices.remove(drop)
        }
        // Tail management (3.36): released tails fade over
        // ~120 ms when sounding passes the soft budget.
        // Held notes and note attacks are never touched, so
        // every pitch she plays gets through; only the
        // inaudible pile-up of old release tails thins out.
        var toFade = soundingCount() + dyingVoices.size - tailBudget
        while (toFade > 0) {
            var victim: SynthVoice? = null
            var victimScore = Float.MAX_VALUE
            for (v in voices) {
                if (!v.isTailFadable) continue
                var score = v.loudness()
                score -= min(1f, v.age / (sampleRate * 4f)) * 0.05f
                if (score < victimScore) {
                    victimScore = score; victim = v
                }
            }
            val tail = victim ?: break
            voices.remove(tail)
            // Fade faster the further over budget we are: a
            // slide spawning 80 voices/block needs tails gone
            // in ~30 ms or they pile past the safety cap.
            val excess = soundingCount() + dyingVoices.size -
                tailBudget
            tail.beginStealFade(when {
                excess > 64 -> 0.015f
                excess > 32 -> 0.025f
                excess > 16 -> 0.05f
                else -> 0.12f
            })
            dyingVoices.add(tail)
            while (dyingVoices.size > 192) dyingVoices.removeAt(0)
            toFade--
        }
        // Safety cap only: far above real playing. If it is
        // ever reached, quietest/released go first, held last.
        while (soundingCount() > voiceCap) {
            var victim: SynthVoice? = null
            var victimScore = Float.MAX_VALUE
            for (v in voices) {
                if (v.isScheduled || v.isStealing) continue
                var score = v.loudness()
                if (v.isReleased) score -= 10f
                if (v.liveHeld) score += 10f
                score -= min(1f, v.age / (sampleRate * 4f)) * 0.05f
                if (score < victimScore) {
                    victimScore = score; victim = v
                }
            }
            val stolen = victim ?: break
            voices.remove(stolen)
            stolen.beginStealFade(0.05f)
            dyingVoices.add(stolen)
            while (dyingVoices.size > 192) dyingVoices.removeAt(0)
        }
    }

    // Shared lane FX (3.36 quality 3): one chorus/delay/
    // reverb for the whole lane instead of per voice. Send
    // amounts are the sounding voices' average patch amounts,
    // so the effect character stays; only its cost collapses
    // from O(voices) to O(1). Sparse quality keeps the exact
    // per-voice FX sound.
    private var sharedDelay: Array<FloatArray>? = null
    private var sharedDelayPos = 0
    private var sharedCombs: Array<Array<FloatArray>>? = null
    private val sharedCombPos = Array(2) { IntArray(2) }
    private var sharedChorus: Array<FloatArray>? = null
    private var sharedChorusPos = 0
    private var sharedAgeSec = 0.0
    private var sharedTailActive = false

    private fun processSharedFx(scratch: FloatArray, frames: Int) {
        var chorusAmt = 0f; var delayAmt = 0f; var reverbAmt = 0f
        var count = 0
        for (v in voices) {
            if (v.isScheduled) continue
            chorusAmt += v.patch.chorus
            delayAmt += v.patch.delay
            reverbAmt += v.patch.reverb
            count++
        }
        if (count > 0) {
            chorusAmt /= count; delayAmt /= count
            reverbAmt /= count
        }
        val wantFx = chorusAmt > 0.001f || delayAmt > 0.001f ||
            reverbAmt > 0.001f
        if (!wantFx && !sharedTailActive) return
        if (sharedDelay == null) {
            sharedDelay = arrayOf(
                FloatArray(sampleRate / 2), FloatArray(sampleRate / 2)
            )
            sharedCombs = arrayOf(
                arrayOf(FloatArray(1557), FloatArray(1617)),
                arrayOf(FloatArray(1491), FloatArray(1422))
            )
            sharedChorus = arrayOf(FloatArray(4096), FloatArray(4096))
        }
        val dBufs = sharedDelay!!; val combs = sharedCombs!!
        val cBufs = sharedChorus!!
        var energy = 0f
        for (frame in 0 until frames) {
            sharedAgeSec += 1.0 / sampleRate
            for (ch in 0..1) {
                val idx = frame * 2 + ch
                if (idx >= scratch.size) continue
                var wet = scratch[idx]
                if (chorusAmt > 0.001f || sharedTailActive) {
                    val cBuf = cBufs[ch]
                    cBuf[sharedChorusPos] = wet
                    val m = (SynthVoice.fastSin(0.35 * sharedAgeSec) *
                        0.5f + 0.5f)
                    val back = (240 + m * 700).toInt()
                    val cIdx = (sharedChorusPos - back +
                        cBuf.size) % cBuf.size
                    wet += cBuf[cIdx] * chorusAmt * 0.45f
                }
                if (delayAmt > 0.001f || sharedTailActive) {
                    val dBuf = dBufs[ch]
                    val delayed = dBuf[sharedDelayPos]
                    dBuf[sharedDelayPos] = wet + delayed * 0.38f
                    wet += delayed * delayAmt * 0.5f
                    if (abs(delayed) > energy) energy = abs(delayed)
                }
                if (reverbAmt > 0.001f || sharedTailActive) {
                    var verb = 0f
                    for (c in 0..1) {
                        val buf = combs[ch][c]
                        val pos = sharedCombPos[ch][c]
                        val v = buf[pos]
                        buf[pos] = wet * 0.35f + v * 0.72f
                        sharedCombPos[ch][c] = (pos + 1) % buf.size
                        verb += v
                    }
                    wet += verb * reverbAmt * 0.34f
                    if (abs(verb) > energy) energy = abs(verb)
                }
                scratch[idx] = wet
            }
            sharedChorusPos = (sharedChorusPos + 1) % 4096
            sharedDelayPos = (sharedDelayPos + 1) % (sampleRate / 2)
        }
        // Keep processing the tail after quality drops back
        // down, until it has rung out.
        sharedTailActive = wantFx || energy > 0.0005f
    }

    /** Mix synth lane into interleaved stereo [out] (adds). */
    fun renderInto(out: FloatArray, frames: Int) {
        trimVoices()
        val currentSong = song
        if (songPlaying && currentSong != null) {
            val stepsPerSec = currentSong.bpm.coerceIn(30.0, 300.0) / 60.0 * 4.0
            val blockSteps = frames.toDouble() / sampleRate * stepsPerSec
            val startStep = songStepPos
            val endStep = startStep + blockSteps
            val length = currentSong.lengthSteps.coerceAtLeast(16).toDouble()
            // Fire notes whose start falls in this block (loop-aware).
            for (note in currentSong.notes) {
                var cycleStart = floor(startStep / length) * length
                while (cycleStart < endStep) {
                    val at = cycleStart + note.startStep
                    if (at >= startStep && at < endStep &&
                        at > firedUpToStep - length
                    ) {
                        val delaySamples = ((at - startStep) /
                            stepsPerSec * sampleRate).toInt()
                            .coerceIn(0, frames)
                        val gate = (note.lengthSteps / stepsPerSec *
                            sampleRate).toInt().coerceAtLeast(256)
                        val layered = currentSong.layered
                        if (layered != null) {
                            val active = layered.activeFor(
                                note.midi, note.velocity
                            )
                            val normalize = if (active.size <= 1) 1f
                                else 1f / kotlin.math.sqrt(
                                    active.size.toFloat()
                                )
                            val sink = mutableListOf<SynthVoice>()
                            for ((layer, gain) in active) {
                                spawn(
                                    layer.adjustedPatch(gain, normalize),
                                    note.midi,
                                    note.velocity * songVolume, sink,
                                    gateSamples = gate,
                                    baseDelaySamples = delaySamples,
                                    live = false
                                )
                            }
                        } else {
                            val sink = mutableListOf<SynthVoice>()
                            spawn(
                                currentSong.patch, note.midi,
                                note.velocity * songVolume, sink,
                                gateSamples = gate,
                                baseDelaySamples = delaySamples,
                                live = false
                            )
                        }
                    }
                    cycleStart += length
                }
            }
            firedUpToStep = endStep
            songStepPos = endStep
            if (!currentSong.loop && songStepPos >= length) {
                stopSong()
            }
            trimVoices()
        }
        // 3.32 graceful degradation: render the lane into
        // scratch, then add it at a polyphony-scaled gain.
        // Up to ~4 sounding voices nothing changes; beyond
        // that the lane turns down as sqrt(4/n) so adding
        // notes stays clean instead of saturating the output
        // stage into distortion. Oscillator quality also
        // sheds in tiers when crowded. Gain moves smoothly
        // (fast down, slow up) so there is no pumping step.
        val sounding = soundingCount() + dyingVoices.size
        val quality = maxOf(qualityFloor, when {
            sounding <= 8 -> 0
            sounding <= 18 -> 1
            sounding <= 56 -> 2
            else -> 3
        })
        if (scratch.size < frames * 2) scratch = FloatArray(frames * 2)
        scratch.fill(0f, 0, frames * 2)
        val dyingIter = dyingVoices.iterator()
        while (dyingIter.hasNext()) {
            val voice = dyingIter.next()
            voice.renderInto(scratch, frames, quality)
            if (voice.isFinished) dyingIter.remove()
        }
        val iterator = voices.iterator()
        while (iterator.hasNext()) {
            val voice = iterator.next()
            voice.renderInto(scratch, frames, quality)
            if (voice.isFinished) iterator.remove()
        }
        if (quality >= 3 || sharedTailActive) {
            processSharedFx(scratch, frames)
        }
        // Polyphony gain (3.36 stronger for very dense: every
        // note sounds, so the lane turns down cleanly instead
        // of saturating; sparse <=4 voices unchanged).
        val targetGain = if (sounding <= 4) 1f
            else max(0.07f,
                (4f / sounding.toFloat()).pow(0.62f))
        val coeff = if (targetGain < polyGain) 0.04f else 0.0002f
        // Peak after polyphony gain: gain moves toward the
        // target during the block, so the loudest moment is
        // at whichever of current/target is HIGHER (the first
        // dense chord starts near unity gain). Using the
        // lower underestimated the first-block peak ~4x and
        // let a 4.36 transient through (3.36 fix).
        val gainForPeak = max(polyGain, targetGain)
        var peak = 0f
        val scanLimit = min(scratch.size, frames * 2)
        for (i in 0 until scanLimit) {
            val a = abs(scratch[i]) * gainForPeak
            if (a > peak) peak = a
        }
        val ceiling = laneCeiling
        val laneTarget = if (peak > ceiling) ceiling / peak else 1f
        val laneFrom = min(laneGain, laneTarget)
        laneGain = if (laneTarget < laneGain) laneTarget
            else laneGain + (laneTarget - laneGain) * 0.05f
        val laneStep = if (frames > 0) {
            (laneGain - laneFrom) / frames
        } else 0f
        var lg = laneFrom
        val limit = min(out.size, frames * 2)
        var frame = 0
        while (frame * 2 < limit) {
            polyGain += (targetGain - polyGain) * coeff
            val idx = frame * 2
            val g = polyGain * lg
            out[idx] += scratch[idx] * g
            if (idx + 1 < limit) {
                out[idx + 1] += scratch[idx + 1] * g
            }
            lg += laneStep
            frame++
        }
    }

    /** Render a whole synth song offline to stereo PCM floats. */
    fun renderSongOffline(songToRender: SynthSong): FloatArray {
        // Same render path as live (3.36): same safety cap,
        // tail budget, quality tiers and final soft limiter,
        // so the exported song sounds like it does in the app.
        val offline = SynthPlayer(sampleRate).apply {
            voiceCap = 384; tailBudget = 64
        }
        val stepsPerSec = songToRender.bpm.coerceIn(30.0, 300.0) / 60.0 * 4.0
        val musicSec = songToRender.lengthSteps / stepsPerSec
        val totalSec = musicSec + 2.0 // release/reverb tail
        val totalFrames = (totalSec * sampleRate).toInt()
        val out = FloatArray(totalFrames * 2)
        val onePass = songToRender.copy().apply { loop = false }
        offline.playSong(onePass)
        var frame = 0
        val block = 1024
        while (frame < totalFrames) {
            val n = min(block, totalFrames - frame)
            val slice = FloatArray(n * 2)
            offline.renderInto(slice, n)
            slice.copyInto(out, frame * 2)
            frame += n
        }
        // Same final soft limiter as the live output stage.
        for (i in out.indices) {
            out[i] = OutputStage.softLimitSample(out[i])
        }
        return out
    }

    /** Standard MIDI file bytes for a synth song (format 0). */
    fun midiBytes(songToExport: SynthSong): ByteArray {
        val ticksPerStep = 120 // 480 ppq, 16th = 120 ticks
        data class Ev(val tick: Int, val bytes: ByteArray)
        val events = mutableListOf<Ev>()
        for (note in songToExport.notes) {
            // Layered songs export one MIDI channel per layer, with
            // each layer's octave shift; single sounds use channel 1.
            val layered = songToExport.layered
            val parts: List<Pair<Int, SynthPatch>> = if (layered != null) {
                layered.activeFor(note.midi, note.velocity)
                    .mapIndexed { index, (layer, gain) ->
                        index to layer.adjustedPatch(gain, 1f)
                    }
            } else {
                listOf(0 to songToExport.patch)
            }
            for ((channel, partPatch) in parts) {
                for (expanded in SynthExpand.chordNotes(partPatch, note.midi)) {
                    val shifted = (expanded + partPatch.transpose +
                        partPatch.octave * 12)
                        .coerceIn(0, 127)
                    val onTick = (note.startStep * ticksPerStep).toInt()
                    val offTick = onTick +
                        max(30, (note.lengthSteps * ticksPerStep).toInt())
                    val vel = (note.velocity * 110).toInt().coerceIn(1, 127)
                    events.add(Ev(onTick, byteArrayOf(
                        (0x90 or channel).toByte(), shifted.toByte(),
                        vel.toByte()
                    )))
                    events.add(Ev(offTick, byteArrayOf(
                        (0x80 or channel).toByte(), shifted.toByte(), 0
                    )))
                }
            }
        }
        events.sortBy { it.tick }
        val track = mutableListOf<Byte>()
        fun vlq(valueIn: Int) {
            var value = valueIn
            val stack = mutableListOf<Byte>()
            stack.add((value and 0x7F).toByte())
            value = value ushr 7
            while (value > 0) {
                stack.add(((value and 0x7F) or 0x80).toByte())
                value = value ushr 7
            }
            track.addAll(stack.reversed())
        }
        // Tempo meta event.
        val microsPerBeat = (60_000_000.0 /
            songToExport.bpm.coerceIn(30.0, 300.0)).toInt()
        vlq(0)
        track.addAll(listOf(
            0xFF.toByte(), 0x51.toByte(), 0x03.toByte(),
            (microsPerBeat shr 16).toByte(),
            (microsPerBeat shr 8).toByte(),
            microsPerBeat.toByte()
        ))
        var lastTick = 0
        for (ev in events) {
            vlq(max(0, ev.tick - lastTick))
            lastTick = ev.tick
            track.addAll(ev.bytes.toList())
        }
        vlq(0)
        track.addAll(listOf(0xFF.toByte(), 0x2F.toByte(), 0x00.toByte()))
        val out = mutableListOf<Byte>()
        fun ascii(s: String) { s.forEach { out.add(it.code.toByte()) } }
        fun int32(v: Int) {
            out.add((v shr 24).toByte()); out.add((v shr 16).toByte())
            out.add((v shr 8).toByte()); out.add(v.toByte())
        }
        fun int16(v: Int) {
            out.add((v shr 8).toByte()); out.add(v.toByte())
        }
        ascii("MThd"); int32(6); int16(0); int16(1); int16(480)
        ascii("MTrk"); int32(track.size); out.addAll(track)
        return out.toByteArray()
    }
}

/** Recording helper: turn key presses into synth-song notes. */
object SynthRecorder {
    fun stepAtElapsed(elapsedMs: Long, bpm: Double): Double {
        val stepsPerSec = bpm.coerceIn(30.0, 300.0) / 60.0 * 4.0
        return elapsedMs / 1000.0 * stepsPerSec
    }

    fun quantize(step: Double, strength: Double): Double {
        val snapped = floor(step + 0.5)
        return step + (snapped - step) * strength.coerceIn(0.0, 1.0)
    }

    fun makeNote(
        midi: Int, startStep: Double, endStep: Double,
        velocity: Float, quantizeStrength: Double = 0.5
    ): SynthNote {
        val start = quantize(max(0.0, startStep), quantizeStrength)
        val length = max(0.25, endStep - startStep)
        return SynthNote(midi.coerceIn(0, 127), start, length, velocity)
    }

    /** Length that keeps the loop musically even (16/32/64/128). */
    fun evenLength(notes: List<SynthNote>): Int {
        val end = notes.maxOfOrNull { it.startStep + it.lengthSteps } ?: 0.0
        return when {
            end <= 16 -> 16
            end <= 32 -> 32
            end <= 64 -> 64
            else -> 128
        }
    }
}
