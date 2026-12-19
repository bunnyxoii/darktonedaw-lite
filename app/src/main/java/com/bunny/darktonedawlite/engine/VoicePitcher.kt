package com.bunny.darktonedawlite.engine

/**
 * Voice Pitcher (3.24): change how high or low and how big or
 * small a voice sounds — pitch and formant moved together, with
 * breathiness (air) and mix on their own sliders.
 *
 * The presets are starting points only. Pick one, then move any
 * slider — Pitch, Formant, Breathiness, Mix, and the whole vocal
 * chain (distortion kind and drive, scream/shriek, chorus,
 * reverb, delay, ring-mod, bitcrush, EQ/tone, gate and more) —
 * heard live while the vocal plays. A Voice Pitcher sound works
 * as an Effect Layer on top of other layers, can be reordered,
 * bypassed, removed and adjusted, and bakes into a new take with
 * the original kept, exactly like every other vocal effect.
 * Settings save with the song; old songs load unchanged.
 */
object VoicePitcher {

    /** Every Voice Pitcher preset, in plain display order. */
    val presets: List<VocalPreset> = listOf(
        VocalPreset.VOICE_PITCHER_FEMININE,
        VocalPreset.VOICE_PITCHER_SOFT_FEMININE,
        VocalPreset.VOICE_PITCHER_MASCULINE,
        VocalPreset.VOICE_PITCHER_DEEP_MASCULINE,
        VocalPreset.VOICE_PITCHER_CHILDLIKE,
        VocalPreset.VOICE_PITCHER_MONSTER,
        VocalPreset.VOICE_PITCHER_ROBOT,
        VocalPreset.VOICE_PITCHER_AGGROTECH,
        VocalPreset.VOICE_PITCHER_HELLEKTRO,
        VocalPreset.VOICE_PITCHER_HARSH
    )

    fun isVoicePitcher(preset: VocalPreset): Boolean = preset in presets

    /** Short plain name without the "Voice Pitcher: " part. */
    fun shortName(preset: VocalPreset): String =
        preset.displayName.removePrefix("Voice Pitcher: ")
}
