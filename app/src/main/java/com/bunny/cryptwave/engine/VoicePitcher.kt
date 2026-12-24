package com.bunny.cryptwave.engine

/**
 * Voice Pitcher (Bunny, Dec 18): "effects that make men sound like
 * women and stuff? ... Just label it like voice pitcher" — plus, in
 * that one panel, ALL the other adjustments: the full aggrotech /
 * industrial / hellektro chain (distortion kind + drive, scream
 * cluster, chorus, reverb, delay, ring-mod, bitcrush, tone/EQ,
 * gate, and every other vocal knob), each its own live control.
 *
 * A Voice Pitcher preset is a starting point, not a promise: pitch
 * and formant (voice size) move TOGETHER in a sensible ratio —
 * formant moves roughly half to two-thirds as far as pitch, the
 * way a smaller or bigger voice actually differs — with a little
 * breathiness and tone to match. She then moves Pitch, Formant,
 * Breathiness and Mix (the layer amount) herself, live, and any
 * other knob in the panel. Neutral labels only, no brand names.
 *
 * Presets are ordinary [VocalPreset]s, so a Voice Pitcher sound
 * works everywhere a preset works: on a vocal row, as a layer in
 * the Voice Layers stack (add / reorder / bypass / remove / edit),
 * baked into a new take with the original kept, saved in the
 * project, and old songs load exactly as before.
 */
object VoicePitcher {

    /** Every Voice Pitcher starting point, in panel order. */
    val PRESETS: List<VocalPreset> = listOf(
        VocalPreset.VOICE_PITCHER_FEMININE,
        VocalPreset.VOICE_PITCHER_SOFT_FEMININE,
        VocalPreset.VOICE_PITCHER_MASCULINE,
        VocalPreset.VOICE_PITCHER_DEEP_MASCULINE,
        VocalPreset.VOICE_PITCHER_CHILDLIKE,
        VocalPreset.VOICE_PITCHER_MONSTER,
        VocalPreset.VOICE_PITCHER_AGGROTECH,
        VocalPreset.VOICE_PITCHER_HELLEKTRO,
        VocalPreset.VOICE_PITCHER_HARSH
    )

    fun isVoicePitcher(preset: VocalPreset): Boolean = preset in PRESETS

    /** Short plain name without the "Voice Pitcher —" prefix. */
    fun shortName(preset: VocalPreset): String =
        preset.displayName.removePrefix("Voice Pitcher — ")

    /** Plain-words starting point, shown in the panel. */
    fun description(preset: VocalPreset): String = when (preset) {
        VocalPreset.VOICE_PITCHER_FEMININE ->
            "Pitch up and voice size smaller together, a little " +
                "breath and brightness. A starting point — move " +
                "Pitch and Formant until it sounds like you want."
        VocalPreset.VOICE_PITCHER_SOFT_FEMININE ->
            "A gentler move up: smaller pitch and formant step, " +
                "more breath, soft and close."
        VocalPreset.VOICE_PITCHER_MASCULINE ->
            "Pitch down and voice size bigger together, a little " +
                "darker. A starting point — move Pitch and Formant " +
                "until it sounds like you want."
        VocalPreset.VOICE_PITCHER_DEEP_MASCULINE ->
            "A bigger move down: deeper pitch, bigger voice size, " +
                "dark tone and low weight underneath."
        VocalPreset.VOICE_PITCHER_CHILDLIKE ->
            "Pitch and voice size way up, bright and breathy — " +
                "small, young-sounding voice."
        VocalPreset.VOICE_PITCHER_MONSTER ->
            "Pitch and voice size way down with growl weight and " +
                "a deep copy underneath — big monster voice."
        VocalPreset.VOICE_PITCHER_AGGROTECH ->
            "Voice Pitcher with the aggrotech chain on top: " +
                "pitched copies, fuzz drive, ring and crush, " +
                "dotted echo. Every knob below is yours, live."
        VocalPreset.VOICE_PITCHER_HELLEKTRO ->
            "Voice Pitcher with the classic hellektro cluster: " +
                "pitched copies above and below, chorus, echo and " +
                "dark reverb. Forced whisper close to the mic."
        VocalPreset.VOICE_PITCHER_HARSH ->
            "Voice Pitcher with the harsh industrial chain: " +
                "hard-clipped drive, tight gate, slapback echo, " +
                "words in your face."
        else -> "A vocal effect preset."
    }

    /**
     * The panel's controls, pinned so a knob can never quietly drop
     * off the Voice Pitcher panel: pitch/formant/breathiness/mix
     * first, then the WHOLE chain, each its own live control.
     */
    val CONTROLS: List<String> = listOf(
        "presetChoice", "pitch", "formant", "breathiness", "mix",
        "tone", "distortionAmount", "distortionKind", "grit",
        "cluster", "monster", "words", "chorusAmount",
        "delayAmount", "reverbAmount", "ringModAmount",
        "bitcrushAmount", "metal", "space", "harmonizer",
        "vocoder", "flanger", "phaser", "telephone", "megaphone",
        "whisperEnhancer", "growlEnhancer", "stutter", "reverse",
        "noiseGate", "deEsser", "breathReducer", "humRemover",
        "mouthClickReducer", "normalize",
        "correctionStrength", "correctionSpeed", "correctionKey",
        "correctionScale", "correctionFormantKeep",
        "correctionPreset", "playPreview", "stopVocals"
    )
}
