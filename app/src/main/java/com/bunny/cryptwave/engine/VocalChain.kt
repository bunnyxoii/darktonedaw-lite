package com.bunny.cryptwave.engine

import kotlin.math.abs
import kotlin.math.exp

/**
 * Vocal processing chains, built from scratch.
 *
 * Classic Hellektro recipe (our implementation of the classic pitch-cluster
 * technique): HP 120 Hz -> hard compression -> pitch cluster
 * (dry 100%, -1 st 60% pan -0.4 predelay 7 ms, +1 st 60% pan +0.4 predelay
 * 13 ms, -2 st 50% pan -0.7 predelay 19 ms, +2 st 50% pan +0.7 predelay 0)
 * -> chorus -> parallel saturation grit -> LP 9.5 kHz -> compression ->
 * dotted-8th delay + dark reverb sends. The copies 1-2 semitones apart comb
 * against each other: that metallic monstrous-voice interference IS the sound.
 * Best fed with a forced whisper, not a scream.
 */
object VocalChain {

    fun paramsFor(preset: VocalPreset): VocalParams = when (preset) {
        VocalPreset.CLASSIC_HELLEKTRO -> VocalParams(cluster = 0.85f, grit = 0.30f, metal = 0.15f, space = 0.45f, monster = 0.25f, words = 0.35f)
        VocalPreset.MODERN_AGGROTECH -> VocalParams(cluster = 0.90f, grit = 0.75f, metal = 0.55f, space = 0.40f, monster = 0.60f, words = 0.30f)
        VocalPreset.DARK_WHISPER -> VocalParams(cluster = 0.55f, grit = 0.45f, metal = 0.20f, space = 0.65f, monster = 0.45f, words = 0.25f)
        VocalPreset.EBM_SHOUT -> VocalParams(cluster = 0.35f, grit = 0.35f, metal = 0.10f, space = 0.25f, monster = 0.10f, words = 0.60f)
        VocalPreset.GOTH_CATHEDRAL -> VocalParams(cluster = 0.25f, grit = 0.10f, metal = 0.0f, space = 0.85f, monster = 0.15f, words = 0.55f)
        // Clean doubled melodic vocal: micro-pitch unison, clear words, dotted delay + hall.
        VocalPreset.FUTUREPOP -> VocalParams(cluster = 0.50f, grit = 0.05f, metal = 0.0f, space = 0.55f, monster = 0.0f, words = 0.85f)
        // Intimate clean: serial compression feel, micro-shift, ducked space.
        VocalPreset.EMO_CLEAN -> VocalParams(cluster = 0.30f, grit = 0.10f, metal = 0.0f, space = 0.50f, monster = 0.0f, words = 0.80f)
        // Screamed verse: hard comp, saturation, fake-low layer, parallel grit.
        VocalPreset.EMO_METAL_SCREAM -> VocalParams(cluster = 0.50f, grit = 0.65f, metal = 0.30f, space = 0.35f, monster = 0.50f, words = 0.45f)
        // Robot Voice: ring-mod + bitcrush heavy. NOT a vocoder (no filterbank);
        // it is honestly a ring-modulated, crushed voice.
        VocalPreset.ROBOT -> VocalParams(cluster = 0.25f, grit = 0.35f, metal = 0.95f, space = 0.20f, monster = 0.20f, words = 0.30f)
        // Harmonizer choir: +4/+7/+12 st copies low under the dry voice + big reverb.
        VocalPreset.CHOIR -> VocalParams(cluster = 0.80f, grit = 0.0f, metal = 0.0f, space = 0.80f, monster = 0.0f, words = 0.60f)
        VocalPreset.CLEAN -> VocalParams(cluster = 0.0f, grit = 0.05f, metal = 0.0f, space = 0.30f, monster = 0.0f, words = 0.25f)
        // Research presets: macros exactly as specified (Cluster/Monster/
        // Grit/Metal/Space/Words), rack fields from the chain recipes.
        VocalPreset.HELLEKTRO_SCREAM -> VocalParams(
            cluster = 0.70f, grit = 0.20f, metal = 0.10f, space = 0.45f,
            monster = 0.40f, words = 0.50f, formantShift = -1.0,
            distortionAmount = 0.15f, distortionType = DistortionType.TUBE,
            deEss = 0.4f, gateAmount = 0.35f)
        VocalPreset.AGGROTECH_TERROR -> VocalParams(
            cluster = 0.85f, grit = 0.80f, metal = 0.55f, space = 0.50f,
            monster = 0.75f, words = 0.35f, pitchShift = -2.0, formantShift = -3.0,
            distortionAmount = 0.60f, distortionType = DistortionType.FUZZ,
            flanger = 0.15f, vocoderAmount = 0.25f, deEss = 0.6f, gateAmount = 0.4f)
        VocalPreset.DARK_ELECTRO_WHISPER -> VocalParams(
            cluster = 0.50f, grit = 0.45f, metal = 0.05f, space = 0.70f,
            monster = 0.55f, words = 0.40f, formantShift = -2.0,
            distortionAmount = 0.45f, distortionType = DistortionType.TUBE,
            whisperEnhance = 0.5f, deEss = 0.5f, gateAmount = 0.2f)
        VocalPreset.INDUSTRIAL_SHOUT -> VocalParams(
            cluster = 0.60f, grit = 0.55f, metal = 0.15f, space = 0.30f,
            monster = 0.35f, words = 0.65f, formantShift = -1.0,
            distortionAmount = 0.35f, distortionType = DistortionType.HARSH_CLIP,
            gateAmount = 0.5f)
        VocalPreset.CYBER_DEMON -> VocalParams(
            cluster = 0.75f, grit = 0.70f, metal = 0.45f, space = 0.55f,
            monster = 0.95f, words = 0.25f, pitchShift = -5.0, formantShift = -4.0,
            distortionAmount = 0.55f, distortionType = DistortionType.FUZZ,
            growlEnhance = 0.6f)
        VocalPreset.TERROR_CLUSTER_WIDE -> VocalParams(
            cluster = 1.0f, grit = 0.0f, metal = 0.50f, space = 0.45f,
            monster = 0.45f, words = 0.45f, flanger = 0.45f, deEss = 0.4f)
        VocalPreset.CLUB_STOMP_SHOUT -> VocalParams(
            cluster = 0.70f, grit = 0.65f, metal = 0.25f, space = 0.35f,
            monster = 0.60f, words = 0.50f, pitchShift = -2.0, formantShift = -2.0,
            distortionAmount = 0.50f, distortionType = DistortionType.CRUNCH,
            vocoderAmount = 0.20f)
        VocalPreset.PIERCING_HIGH_SCREAM -> VocalParams(
            cluster = 0.75f, grit = 0.40f, metal = 0.30f, space = 0.55f,
            monster = 0.30f, words = 0.55f, pitchShift = 1.0, formantShift = -2.0,
            distortionAmount = 0.30f, distortionType = DistortionType.TUBE,
            toneEq = 0.35f, deEss = 0.7f)
        VocalPreset.RAW_EXCESS_SCREAM -> VocalParams(
            cluster = 0.80f, grit = 0.90f, metal = 0.65f, space = 0.45f,
            monster = 0.80f, words = 0.30f, pitchShift = -3.0, formantShift = -3.0,
            distortionAmount = 0.70f, distortionType = DistortionType.FUZZ,
            flanger = 0.2f, deEss = 0.6f)
        VocalPreset.ALIEN_ROBOT -> VocalParams(
            cluster = 0.40f, grit = 0.35f, metal = 0.80f, space = 0.40f,
            monster = 0.65f, words = 0.20f, pitchShift = -7.0, formantShift = -2.0,
            correctionStrength = 0.9f, correctionSpeed = 0.95f,
            vocoderAmount = 0.45f)
        VocalPreset.EBM_COMMAND -> VocalParams(
            cluster = 0.15f, grit = 0.25f, metal = 0.0f, space = 0.25f,
            monster = 0.10f, words = 0.90f,
            distortionAmount = 0.25f, distortionType = DistortionType.TUBE)
        VocalPreset.GANG_CHANT -> VocalParams(
            cluster = 0.55f, grit = 0.30f, metal = 0.10f, space = 0.75f,
            monster = 0.50f, words = 0.40f, harmonizer = 0.7f,
            distortionAmount = 0.25f, distortionType = DistortionType.CRUNCH)
        // V3.3 paid voice tools presets.
        VocalPreset.CATHEDRAL_SCREAM -> VocalParams(
            cluster = 0.65f, grit = 0.25f, metal = 0.05f, space = 0.95f,
            monster = 0.35f, words = 0.50f, formantShift = -1.0,
            distortionAmount = 0.20f, distortionType = DistortionType.TUBE,
            deEss = 0.5f)
        VocalPreset.FACTORY_ROBOT -> VocalParams(
            cluster = 0.35f, grit = 0.55f, metal = 0.90f, space = 0.30f,
            monster = 0.45f, words = 0.35f, pitchShift = -3.0, formantShift = -2.0,
            distortionAmount = 0.45f, distortionType = DistortionType.BITCRUSH,
            vocoderAmount = 0.35f, gateAmount = 0.45f)
        VocalPreset.TERROR_WHISPER -> VocalParams(
            cluster = 0.60f, grit = 0.50f, metal = 0.15f, space = 0.80f,
            monster = 0.65f, words = 0.35f, pitchShift = -2.0, formantShift = -3.0,
            distortionAmount = 0.40f, distortionType = DistortionType.TUBE,
            whisperEnhance = 0.65f, deEss = 0.55f, gateAmount = 0.3f)
        VocalPreset.MEGAPHONE_RIOT -> VocalParams(
            cluster = 0.30f, grit = 0.70f, metal = 0.35f, space = 0.20f,
            monster = 0.30f, words = 0.70f,
            distortionAmount = 0.55f, distortionType = DistortionType.HARSH_CLIP,
            toneEq = 0.3f, gateAmount = 0.4f)
        VocalPreset.GRAVE_CHOIR -> VocalParams(
            cluster = 0.85f, grit = 0.10f, metal = 0.0f, space = 0.95f,
            monster = 0.55f, words = 0.45f, pitchShift = -4.0, formantShift = -3.0,
            harmonizer = 0.85f)
        VocalPreset.CLUB_TERROR_SHOUT -> VocalParams(
            cluster = 0.80f, grit = 0.75f, metal = 0.40f, space = 0.40f,
            monster = 0.70f, words = 0.45f, pitchShift = -2.0, formantShift = -2.0,
            distortionAmount = 0.60f, distortionType = DistortionType.CRUNCH,
            vocoderAmount = 0.25f, deEss = 0.5f, gateAmount = 0.5f)
        // V3.5 mid screams: pitch -2..+2 (in pitchShift, so the Pitch
        // slider shows it and she can move it live), cluster copies
        // +-1/+-2 around it, formant a little down, de-essed, dotted
        // delay + dark reverb. Let the processing do the violence:
        // forced whisper/shout close to the mic, stop if it hurts.
        VocalPreset.MID_RIOT_SCREAM -> VocalParams(
            cluster = 0.80f, grit = 0.75f, metal = 0.25f, space = 0.40f,
            monster = 0.35f, words = 0.50f, pitchShift = 1.0, formantShift = -1.0,
            distortionAmount = 0.55f, distortionType = DistortionType.CRUNCH,
            toneEq = 0.15f, deEss = 0.6f, gateAmount = 0.35f, growlEnhance = 0.3f)
        VocalPreset.MID_CLUSTER_SHOUT -> VocalParams(
            cluster = 0.95f, grit = 0.55f, metal = 0.15f, space = 0.45f,
            monster = 0.45f, words = 0.45f, pitchShift = 0.0, formantShift = -1.0,
            distortionAmount = 0.40f, distortionType = DistortionType.TUBE,
            harmonizer = 0.25f, deEss = 0.5f, gateAmount = 0.3f)
        VocalPreset.FACTORY_MID_GROWL -> VocalParams(
            cluster = 0.65f, grit = 0.85f, metal = 0.50f, space = 0.30f,
            monster = 0.65f, words = 0.40f, pitchShift = -2.0, formantShift = -2.0,
            distortionAmount = 0.65f, distortionType = DistortionType.FUZZ,
            toneEq = -0.2f, vocoderAmount = 0.2f, deEss = 0.5f,
            gateAmount = 0.45f, growlEnhance = 0.7f)
        // V3.5 high screams: pitched-up layers (+5..+10, cluster and
        // octave copies on top), formant up, strong de-ess, limiter
        // in the chain keeps the top from tearing. Telephone /
        // megaphone flavours on Glass Shriek and Siren Riot.
        VocalPreset.HIGH_TERROR_SCREAM -> VocalParams(
            cluster = 0.85f, grit = 0.70f, metal = 0.35f, space = 0.50f,
            monster = 0.15f, words = 0.45f, pitchShift = 6.0, formantShift = 2.0,
            distortionAmount = 0.50f, distortionType = DistortionType.CRUNCH,
            toneEq = 0.35f, deEss = 0.8f, gateAmount = 0.35f)
        VocalPreset.HIGH_CLUSTER_BANSHEE -> VocalParams(
            cluster = 0.95f, grit = 0.55f, metal = 0.30f, space = 0.60f,
            monster = 0.05f, words = 0.40f, pitchShift = 8.0, formantShift = 3.0,
            distortionAmount = 0.40f, distortionType = DistortionType.TUBE,
            toneEq = 0.45f, harmonizer = 0.5f, deEss = 0.85f, gateAmount = 0.3f)
        VocalPreset.GLASS_SHRIEK -> VocalParams(
            cluster = 0.70f, grit = 0.45f, metal = 0.55f, space = 0.55f,
            monster = 0.0f, words = 0.35f, pitchShift = 10.0, formantShift = 3.0,
            distortionAmount = 0.35f, distortionType = DistortionType.BITCRUSH,
            toneEq = 0.6f, telephone = 0.25f, deEss = 0.9f, gateAmount = 0.3f)
        VocalPreset.SIREN_RIOT -> VocalParams(
            cluster = 0.80f, grit = 0.80f, metal = 0.45f, space = 0.35f,
            monster = 0.25f, words = 0.55f, pitchShift = 5.0, formantShift = 1.0,
            distortionAmount = 0.60f, distortionType = DistortionType.HARSH_CLIP,
            toneEq = 0.3f, megaphone = 0.55f, deEss = 0.75f, gateAmount = 0.4f)
        // V3.22 scream / shriek / growl voices. High ones: pitch and
        // formant up, cluster copies, crunch/fuzz, de-essed hard.
        // Growls: pitch and formant down, monster octave, fuzz.
        // Chorus / delay / reverb / ring / crush are set one by one.
        VocalPreset.HIGH_BANSHEE_SHRIEK -> VocalParams(
            cluster = 0.90f, grit = 0.65f, metal = 0.35f, space = 0.60f,
            monster = 0.05f, words = 0.40f, pitchShift = 9.0, formantShift = 3.0,
            distortionAmount = 0.55f, distortionType = DistortionType.CRUNCH,
            toneEq = 0.45f, harmonizer = 0.45f, deEss = 0.9f, gateAmount = 0.35f,
            chorusAmount = 0.45f, delayAmount = 0.55f, reverbAmount = 0.70f,
            ringModAmount = 0.20f, bitcrushAmount = 0.35f)
        VocalPreset.WITCH_HOUSE_SHRIEK -> VocalParams(
            cluster = 0.70f, grit = 0.50f, metal = 0.20f, space = 0.85f,
            monster = 0.30f, words = 0.35f, pitchShift = 7.0, formantShift = 2.0,
            distortionAmount = 0.40f, distortionType = DistortionType.TUBE,
            toneEq = 0.2f, whisperEnhance = 0.45f, deEss = 0.8f, gateAmount = 0.3f,
            chorusAmount = 0.55f, delayAmount = 0.65f, reverbAmount = 0.95f,
            ringModAmount = 0.10f, bitcrushAmount = 0.15f)
        VocalPreset.SIREN_TERROR_SCREAM -> VocalParams(
            cluster = 0.85f, grit = 0.85f, metal = 0.50f, space = 0.45f,
            monster = 0.20f, words = 0.50f, pitchShift = 6.0, formantShift = 2.0,
            distortionAmount = 0.70f, distortionType = DistortionType.HARSH_CLIP,
            toneEq = 0.4f, megaphone = 0.35f, deEss = 0.85f, gateAmount = 0.4f,
            chorusAmount = 0.25f, delayAmount = 0.45f, reverbAmount = 0.50f,
            ringModAmount = 0.45f, bitcrushAmount = 0.40f)
        VocalPreset.HELLEKTRO_HIGH_SCREAM -> VocalParams(
            cluster = 0.95f, grit = 0.55f, metal = 0.30f, space = 0.50f,
            monster = 0.35f, words = 0.45f, pitchShift = 4.0, formantShift = 1.0,
            distortionAmount = 0.45f, distortionType = DistortionType.CRUNCH,
            toneEq = 0.3f, deEss = 0.75f, gateAmount = 0.35f,
            chorusAmount = 0.35f, delayAmount = 0.50f, reverbAmount = 0.55f,
            ringModAmount = 0.25f, bitcrushAmount = 0.30f)
        VocalPreset.DEMON_GROWL -> VocalParams(
            cluster = 0.70f, grit = 0.80f, metal = 0.45f, space = 0.55f,
            monster = 0.95f, words = 0.30f, pitchShift = -6.0, formantShift = -4.0,
            distortionAmount = 0.65f, distortionType = DistortionType.FUZZ,
            toneEq = -0.3f, growlEnhance = 0.85f, gateAmount = 0.35f,
            chorusAmount = 0.20f, delayAmount = 0.40f, reverbAmount = 0.65f,
            ringModAmount = 0.50f, bitcrushAmount = 0.30f)
        VocalPreset.GRAVE_MONSTER_GROWL -> VocalParams(
            cluster = 0.60f, grit = 0.65f, metal = 0.25f, space = 0.90f,
            monster = 1.0f, words = 0.25f, pitchShift = -8.0, formantShift = -5.0,
            distortionAmount = 0.55f, distortionType = DistortionType.FUZZ,
            toneEq = -0.45f, growlEnhance = 0.9f, harmonizer = 0.35f,
            chorusAmount = 0.40f, delayAmount = 0.55f, reverbAmount = 0.95f,
            ringModAmount = 0.25f, bitcrushAmount = 0.20f)
        VocalPreset.FACTORY_BEAST_GROWL -> VocalParams(
            cluster = 0.65f, grit = 0.90f, metal = 0.65f, space = 0.35f,
            monster = 0.80f, words = 0.40f, pitchShift = -4.0, formantShift = -3.0,
            distortionAmount = 0.75f, distortionType = DistortionType.BITCRUSH,
            toneEq = -0.15f, growlEnhance = 0.75f, vocoderAmount = 0.25f,
            gateAmount = 0.5f,
            chorusAmount = 0.15f, delayAmount = 0.30f, reverbAmount = 0.40f,
            ringModAmount = 0.70f, bitcrushAmount = 0.80f)
        VocalPreset.MID_DEMON_SHOUT -> VocalParams(
            cluster = 0.85f, grit = 0.75f, metal = 0.40f, space = 0.45f,
            monster = 0.65f, words = 0.55f, pitchShift = -2.0, formantShift = -2.0,
            distortionAmount = 0.60f, distortionType = DistortionType.CRUNCH,
            toneEq = 0.1f, growlEnhance = 0.55f, deEss = 0.55f, gateAmount = 0.4f,
            chorusAmount = 0.30f, delayAmount = 0.45f, reverbAmount = 0.50f,
            ringModAmount = 0.35f, bitcrushAmount = 0.35f)
        // V3.22 genre scream chains. Each is a whole chain she can
        // tweak knob by knob and stack: distortion kind + formant +
        // cluster + chorus/delay/reverb/ring/crush set one by one.
        // Aggrotech: modern, tight, maximal. Hellektro: the classic
        // pitch cluster doing the violence. Harsh EBM: dry, barked,
        // slapback, words in your face.
        VocalPreset.AGGROTECH_BANSHEE_SHRIEK -> VocalParams(
            cluster = 0.92f, grit = 0.85f, metal = 0.55f, space = 0.55f,
            monster = 0.45f, words = 0.40f, pitchShift = 7.0, formantShift = 2.0,
            distortionAmount = 0.70f, distortionType = DistortionType.FUZZ,
            toneEq = 0.35f, flanger = 0.20f, vocoderAmount = 0.20f,
            deEss = 0.8f, gateAmount = 0.45f,
            chorusAmount = 0.40f, delayAmount = 0.55f, reverbAmount = 0.60f,
            ringModAmount = 0.50f, bitcrushAmount = 0.45f)
        VocalPreset.AGGROTECH_FACTORY_SHRIEK -> VocalParams(
            cluster = 0.75f, grit = 0.90f, metal = 0.80f, space = 0.35f,
            monster = 0.60f, words = 0.45f, pitchShift = 5.0, formantShift = 1.0,
            distortionAmount = 0.80f, distortionType = DistortionType.BITCRUSH,
            toneEq = 0.25f, telephone = 0.20f, vocoderAmount = 0.35f,
            deEss = 0.7f, gateAmount = 0.55f,
            chorusAmount = 0.20f, delayAmount = 0.35f, reverbAmount = 0.40f,
            ringModAmount = 0.75f, bitcrushAmount = 0.85f)
        VocalPreset.HELLEKTRO_TERROR_SHRIEK -> VocalParams(
            cluster = 1.0f, grit = 0.45f, metal = 0.30f, space = 0.55f,
            monster = 0.55f, words = 0.45f, pitchShift = 5.0, formantShift = 1.0,
            distortionAmount = 0.35f, distortionType = DistortionType.TUBE,
            toneEq = 0.3f, deEss = 0.75f, gateAmount = 0.4f,
            chorusAmount = 0.50f, delayAmount = 0.60f, reverbAmount = 0.65f,
            ringModAmount = 0.25f, bitcrushAmount = 0.25f)
        VocalPreset.HELLEKTRO_CLUSTER_SCREAM -> VocalParams(
            cluster = 1.0f, grit = 0.25f, metal = 0.15f, space = 0.50f,
            monster = 0.40f, words = 0.50f, pitchShift = 2.0, formantShift = -1.0,
            distortionAmount = 0.20f, distortionType = DistortionType.GRIT,
            toneEq = 0.15f, deEss = 0.6f, gateAmount = 0.35f,
            chorusAmount = 0.60f, delayAmount = 0.50f, reverbAmount = 0.55f,
            ringModAmount = 0.10f, bitcrushAmount = 0.10f)
        VocalPreset.HARSH_EBM_SHRIEK -> VocalParams(
            cluster = 0.45f, grit = 0.85f, metal = 0.35f, space = 0.20f,
            monster = 0.30f, words = 0.70f, pitchShift = 4.0, formantShift = 0.0,
            distortionAmount = 0.70f, distortionType = DistortionType.HARSH_CLIP,
            toneEq = 0.4f, megaphone = 0.30f, deEss = 0.65f, gateAmount = 0.6f,
            chorusAmount = 0.10f, delayAmount = 0.25f, reverbAmount = 0.20f,
            ringModAmount = 0.30f, bitcrushAmount = 0.30f)
        VocalPreset.HARSH_EBM_COMMAND_SCREAM -> VocalParams(
            cluster = 0.30f, grit = 0.65f, metal = 0.15f, space = 0.25f,
            monster = 0.35f, words = 0.85f, pitchShift = 1.0, formantShift = -1.0,
            distortionAmount = 0.50f, distortionType = DistortionType.CRUNCH,
            toneEq = 0.2f, growlEnhance = 0.35f, deEss = 0.5f,
            gateAmount = 0.55f,
            chorusAmount = 0.15f, delayAmount = 0.30f, reverbAmount = 0.25f,
            ringModAmount = 0.15f, bitcrushAmount = 0.20f)
        // V3.24 Voice Pitcher: pitch + formant together (formant
        // roughly half to two-thirds of the pitch move), breathiness
        // and tone to match, clean chain so the voice itself is the
        // change. Pitch lives in params, so the Pitch slider is
        // truthful. Genre variants add the full chain on top.
        VocalPreset.VOICE_PITCHER_FEMININE -> VocalParams(
            cluster = 0.12f, grit = 0.05f, metal = 0.0f, space = 0.25f,
            monster = 0.0f, words = 0.75f, pitchShift = 4.0, formantShift = 2.5,
            toneEq = 0.25f, deEss = 0.35f, breathiness = 0.35f,
            chorusAmount = 0.10f, delayAmount = 0.12f, reverbAmount = 0.20f,
            ringModAmount = 0.0f, bitcrushAmount = 0.0f)
        VocalPreset.VOICE_PITCHER_SOFT_FEMININE -> VocalParams(
            cluster = 0.10f, grit = 0.03f, metal = 0.0f, space = 0.35f,
            monster = 0.0f, words = 0.80f, pitchShift = 2.5, formantShift = 1.5,
            toneEq = 0.20f, deEss = 0.30f, breathiness = 0.55f,
            chorusAmount = 0.15f, delayAmount = 0.18f, reverbAmount = 0.32f,
            ringModAmount = 0.0f, bitcrushAmount = 0.0f)
        VocalPreset.VOICE_PITCHER_MASCULINE -> VocalParams(
            cluster = 0.12f, grit = 0.08f, metal = 0.0f, space = 0.22f,
            monster = 0.05f, words = 0.75f, pitchShift = -4.0, formantShift = -2.5,
            toneEq = -0.20f, growlEnhance = 0.15f, breathiness = 0.10f,
            chorusAmount = 0.08f, delayAmount = 0.10f, reverbAmount = 0.18f,
            ringModAmount = 0.0f, bitcrushAmount = 0.0f)
        VocalPreset.VOICE_PITCHER_DEEP_MASCULINE -> VocalParams(
            cluster = 0.15f, grit = 0.12f, metal = 0.0f, space = 0.28f,
            monster = 0.20f, words = 0.70f, pitchShift = -6.0, formantShift = -3.5,
            toneEq = -0.35f, growlEnhance = 0.35f, breathiness = 0.05f,
            chorusAmount = 0.08f, delayAmount = 0.12f, reverbAmount = 0.24f,
            ringModAmount = 0.0f, bitcrushAmount = 0.0f)
        VocalPreset.VOICE_PITCHER_CHILDLIKE -> VocalParams(
            cluster = 0.10f, grit = 0.03f, metal = 0.0f, space = 0.30f,
            monster = 0.0f, words = 0.80f, pitchShift = 7.0, formantShift = 4.0,
            toneEq = 0.35f, deEss = 0.45f, breathiness = 0.30f,
            chorusAmount = 0.12f, delayAmount = 0.15f, reverbAmount = 0.26f,
            ringModAmount = 0.0f, bitcrushAmount = 0.0f)
        VocalPreset.VOICE_PITCHER_MONSTER -> VocalParams(
            cluster = 0.35f, grit = 0.35f, metal = 0.15f, space = 0.45f,
            monster = 0.55f, words = 0.55f, pitchShift = -8.0, formantShift = -4.5,
            toneEq = -0.40f, distortionAmount = 0.25f,
            distortionType = DistortionType.TUBE,
            growlEnhance = 0.65f, breathiness = 0.15f,
            chorusAmount = 0.20f, delayAmount = 0.30f, reverbAmount = 0.45f,
            ringModAmount = 0.15f, bitcrushAmount = 0.10f)
        // Genre variants: the pitch move PLUS the full chain.
        VocalPreset.VOICE_PITCHER_AGGROTECH -> VocalParams(
            cluster = 0.85f, grit = 0.80f, metal = 0.50f, space = 0.45f,
            monster = 0.55f, words = 0.40f, pitchShift = -2.0, formantShift = -2.0,
            toneEq = 0.15f, distortionAmount = 0.60f,
            distortionType = DistortionType.FUZZ, flanger = 0.15f,
            vocoderAmount = 0.20f, deEss = 0.55f, gateAmount = 0.40f,
            breathiness = 0.10f,
            chorusAmount = 0.35f, delayAmount = 0.50f, reverbAmount = 0.50f,
            ringModAmount = 0.45f, bitcrushAmount = 0.40f)
        VocalPreset.VOICE_PITCHER_HELLEKTRO -> VocalParams(
            cluster = 0.90f, grit = 0.30f, metal = 0.15f, space = 0.50f,
            monster = 0.35f, words = 0.45f, pitchShift = 2.0, formantShift = 1.0,
            toneEq = 0.15f, distortionAmount = 0.20f,
            distortionType = DistortionType.TUBE, deEss = 0.50f,
            gateAmount = 0.30f, breathiness = 0.25f,
            chorusAmount = 0.45f, delayAmount = 0.55f, reverbAmount = 0.60f,
            ringModAmount = 0.12f, bitcrushAmount = 0.12f)
        VocalPreset.VOICE_PITCHER_HARSH -> VocalParams(
            cluster = 0.45f, grit = 0.85f, metal = 0.35f, space = 0.22f,
            monster = 0.35f, words = 0.70f, pitchShift = -3.0, formantShift = -2.0,
            toneEq = 0.25f, distortionAmount = 0.70f,
            distortionType = DistortionType.HARSH_CLIP, megaphone = 0.25f,
            deEss = 0.60f, gateAmount = 0.55f, breathiness = 0.08f,
            chorusAmount = 0.12f, delayAmount = 0.28f, reverbAmount = 0.22f,
            ringModAmount = 0.30f, bitcrushAmount = 0.30f)
    }

    /** What each separate effect amount really is right now. */
    class EffectAmounts(
        val chorus: Float, val delay: Float, val reverb: Float,
        val ringMod: Float, val bitcrush: Float
    )

    /**
     * Effective Chorus / Delay / Reverb / Ring Mod / Bitcrush amounts
     * (Dec 18): her own slider when she set one (0..1), otherwise
     * what the preset + Space + Metal always did — old songs and
     * untouched presets sound exactly as before.
     */
    fun effectAmounts(preset: VocalPreset, params: VocalParams): EffectAmounts {
        val cfg = configFor(preset)
        fun own(value: Float, fallback: Float): Float =
            if (value >= 0f) value.coerceIn(0f, 1f) else fallback
        return EffectAmounts(
            chorus = own(params.chorusAmount, cfg.chorusMix),
            delay = own(params.delayAmount, params.space.coerceIn(0f, 1f)),
            reverb = own(params.reverbAmount, params.space.coerceIn(0f, 1f)),
            ringMod = own(params.ringModAmount, params.metal.coerceIn(0f, 1f)),
            bitcrush = own(params.bitcrushAmount, params.metal.coerceIn(0f, 1f))
        )
    }

    /** Seconds of effect tail: Space, or her own delay/reverb if bigger. */
    fun tailSeconds(params: VocalParams): Double {
        var space = params.space.coerceIn(0f, 1f)
        if (params.delayAmount > space) space = params.delayAmount.coerceIn(0f, 1f)
        if (params.reverbAmount > space) space = params.reverbAmount.coerceIn(0f, 1f)
        return 0.6 + 1.8 * space
    }

    internal class Config(
        val hpHz: Double,
        val compRatio: Double,
        val compThresholdDb: Double,
        val clusterScale: Double,     // multiplies the +/-1, +/-2 st offsets (EBM = micro-pitch)
        val baseShiftSt: Double,      // whole-voice shift incl. dry (dark whisper)
        val extraLayerSt: Double,     // fixed extra layer, 0 = none
        val extraLayerGain: Float,
        val chorusMix: Float,
        val lpHz: Double,
        val delayBeats: Double,
        val delayFeedback: Float,
        val reverbRoom: Float,
        val gateFloor: Float,
        val ringHz: Double = 90.0,
        val metalScale: Float = 0.45f,
        val crushBits: Int = 9,
        val crushHold: Int = 2,
        val harmony: Boolean = false   // CHOIR: +4/+7/+12 st copies instead of cluster
    )

    internal fun configFor(preset: VocalPreset): Config = when (preset) {
        VocalPreset.CLASSIC_HELLEKTRO -> Config(120.0, 8.0, -20.0, 1.0, 0.0, 0.0, 0f, 0.35f, 9500.0, 0.75, 0.34f, 0.82f, 0.30f)
        VocalPreset.MODERN_AGGROTECH -> Config(100.0, 10.0, -22.0, 1.0, 0.0, -7.0, 0.28f, 0.30f, 9000.0, 0.75, 0.36f, 0.80f, 0.25f)
        VocalPreset.DARK_WHISPER -> Config(110.0, 10.0, -24.0, 0.8, -2.0, 0.0, 0f, 0.30f, 8500.0, 0.75, 0.40f, 0.90f, 0.20f)
        VocalPreset.EBM_SHOUT -> Config(100.0, 6.0, -18.0, 0.08, 0.0, 0.0, 0f, 0.18f, 10000.0, 0.25, 0.22f, 0.55f, 0.40f) // slapback-ish
        VocalPreset.GOTH_CATHEDRAL -> Config(85.0, 4.0, -16.0, 0.5, 0.0, -12.0, 0.12f, 0.40f, 10500.0, 1.0, 0.42f, 0.95f, 0.50f)
        // Micro-pitch unison double (clusterScale 0.07 = ~7 cents), bright, hall + dotted delay.
        VocalPreset.FUTUREPOP -> Config(90.0, 6.0, -18.0, 0.07, 0.0, 0.0, 0f, 0.30f, 12000.0, 0.75, 0.32f, 0.85f, 0.55f)
        VocalPreset.EMO_CLEAN -> Config(90.0, 6.0, -20.0, 0.05, 0.0, 0.0, 0f, 0.22f, 11500.0, 0.75, 0.30f, 0.80f, 0.45f)
        // Fake-low -7 st layer under the scream, darker top, tighter space.
        VocalPreset.EMO_METAL_SCREAM -> Config(100.0, 6.0, -18.0, 0.6, 0.0, -7.0, 0.22f, 0.20f, 9000.0, 0.5, 0.26f, 0.70f, 0.30f)
        // Ring carrier in the android range, coarse crush, band-limited top.
        VocalPreset.ROBOT -> Config(150.0, 8.0, -20.0, 0.5, 0.0, 0.0, 0f, 0.10f, 6500.0, 0.5, 0.20f, 0.60f, 0.35f,
            ringHz = 180.0, metalScale = 0.95f, crushBits = 6, crushHold = 4)
        VocalPreset.CHOIR -> Config(90.0, 4.0, -16.0, 1.0, 0.0, 0.0, 0f, 0.35f, 10500.0, 1.0, 0.38f, 0.95f, 0.50f,
            harmony = true)
        VocalPreset.CLEAN -> Config(90.0, 4.0, -16.0, 1.0, 0.0, 0.0, 0f, 0.16f, 12000.0, 0.75, 0.28f, 0.78f, 0.60f)
        VocalPreset.HELLEKTRO_SCREAM -> Config(120.0, 8.0, -20.0, 1.0, 0.0, 0.0, 0f, 0.22f, 9500.0, 0.75, 0.28f, 0.82f, 0.30f)
        VocalPreset.AGGROTECH_TERROR -> Config(100.0, 6.0, -20.0, 1.4, -2.0, -12.0, 0.3f, 0.30f, 9000.0, 0.75, 0.36f, 0.85f, 0.25f,
            ringHz = 85.0, metalScale = 0.6f, crushBits = 9, crushHold = 2)
        VocalPreset.DARK_ELECTRO_WHISPER -> Config(110.0, 10.0, -24.0, 0.8, 0.0, 0.0, 0f, 0.18f, 9000.0, 1.0, 0.32f, 0.92f, 0.20f)
        VocalPreset.INDUSTRIAL_SHOUT -> Config(100.0, 6.0, -18.0, 1.0, 0.0, 0.0, 0f, 0.15f, 10000.0, 0.12, 0.18f, 0.55f, 0.40f)
        VocalPreset.CYBER_DEMON -> Config(80.0, 8.0, -20.0, 1.0, -5.0, -12.0, 0.45f, 0.15f, 8000.0, 0.75, 0.34f, 0.88f, 0.22f,
            ringHz = 65.0, metalScale = 0.55f, crushBits = 8, crushHold = 2)
        VocalPreset.TERROR_CLUSTER_WIDE -> Config(130.0, 10.0, -20.0, 1.0, 0.0, 0.0, 0f, 0.25f, 10000.0, 0.75, 0.30f, 0.80f, 0.35f)
        VocalPreset.CLUB_STOMP_SHOUT -> Config(110.0, 8.0, -20.0, 1.6, -2.0, 0.0, 0f, 0.20f, 9500.0, 0.75, 0.28f, 0.60f, 0.35f)
        VocalPreset.PIERCING_HIGH_SCREAM -> Config(140.0, 6.0, -18.0, 1.0, 1.0, 0.0, 0f, 0.28f, 11000.0, 0.75, 0.35f, 0.82f, 0.40f,
            crushBits = 10, crushHold = 2)
        VocalPreset.RAW_EXCESS_SCREAM -> Config(90.0, 6.0, -20.0, 1.5, -3.0, -12.0, 0.35f, 0.20f, 8500.0, 0.12, 0.22f, 0.85f, 0.22f,
            ringHz = 110.0, metalScale = 0.7f, crushBits = 8, crushHold = 3)
        VocalPreset.ALIEN_ROBOT -> Config(100.0, 8.0, -20.0, 0.6, -7.0, 0.0, 0f, 0.15f, 8000.0, 1.0, 0.30f, 0.70f, 0.30f,
            ringHz = 240.0, metalScale = 0.8f, crushBits = 9, crushHold = 2)
        VocalPreset.EBM_COMMAND -> Config(100.0, 5.0, -16.0, 0.04, 0.0, 0.0, 0f, 0.12f, 11000.0, 0.11, 0.16f, 0.55f, 0.55f)
        VocalPreset.GANG_CHANT -> Config(110.0, 6.0, -18.0, 0.7, 0.0, -12.0, 0.25f, 0.35f, 9000.0, 0.75, 0.34f, 0.92f, 0.35f,
            harmony = true)
        VocalPreset.CATHEDRAL_SCREAM -> Config(90.0, 6.0, -18.0, 0.9, 0.0, -12.0, 0.18f, 0.35f, 10000.0, 1.0, 0.40f, 0.98f, 0.40f)
        VocalPreset.FACTORY_ROBOT -> Config(140.0, 9.0, -20.0, 0.6, -3.0, 0.0, 0f, 0.12f, 7000.0, 0.5, 0.22f, 0.65f, 0.30f,
            ringHz = 150.0, metalScale = 0.9f, crushBits = 7, crushHold = 3)
        VocalPreset.TERROR_WHISPER -> Config(105.0, 10.0, -24.0, 0.9, -2.0, -12.0, 0.25f, 0.25f, 8800.0, 1.0, 0.38f, 0.95f, 0.18f)
        VocalPreset.MEGAPHONE_RIOT -> Config(380.0, 8.0, -18.0, 0.25, 0.0, 0.0, 0f, 0.08f, 3400.0, 0.12, 0.15f, 0.45f, 0.35f,
            crushBits = 10, crushHold = 2)
        VocalPreset.GRAVE_CHOIR -> Config(80.0, 5.0, -17.0, 0.8, -4.0, -12.0, 0.35f, 0.40f, 9200.0, 1.0, 0.42f, 0.98f, 0.45f,
            harmony = true)
        VocalPreset.CLUB_TERROR_SHOUT -> Config(115.0, 9.0, -21.0, 1.5, -2.0, -12.0, 0.28f, 0.22f, 9400.0, 0.75, 0.30f, 0.70f, 0.28f,
            ringHz = 95.0, metalScale = 0.55f, crushBits = 8, crushHold = 2)
        // V3.5 mid/high screams. baseShiftSt stays 0: the preset pitch
        // lives in params.pitchShift so the Pitch slider is truthful.
        // Mid: HP 100-130, comp 8-10:1, top cut 8.5-9.5 kHz, dotted
        // (0.75-beat) delay. High: tighter HP, octave/fifth extra
        // layer, bandpass-ish top on the telephone/megaphone ones.
        VocalPreset.MID_RIOT_SCREAM -> Config(120.0, 9.0, -20.0, 1.0, 0.0, 0.0, 0f, 0.22f, 9500.0, 0.75, 0.32f, 0.80f, 0.30f,
            crushBits = 9, crushHold = 2)
        VocalPreset.MID_CLUSTER_SHOUT -> Config(110.0, 8.0, -20.0, 1.0, 0.0, 0.0, 0f, 0.30f, 9000.0, 0.75, 0.34f, 0.85f, 0.30f)
        VocalPreset.FACTORY_MID_GROWL -> Config(100.0, 10.0, -21.0, 1.0, 0.0, -7.0, 0.25f, 0.15f, 8500.0, 0.5, 0.26f, 0.75f, 0.25f,
            ringHz = 95.0, metalScale = 0.55f, crushBits = 8, crushHold = 2)
        VocalPreset.HIGH_TERROR_SCREAM -> Config(160.0, 8.0, -19.0, 1.0, 0.0, 12.0, 0.25f, 0.25f, 10000.0, 0.75, 0.32f, 0.85f, 0.32f,
            crushBits = 9, crushHold = 2)
        VocalPreset.HIGH_CLUSTER_BANSHEE -> Config(200.0, 7.0, -18.0, 1.0, 0.0, 0.0, 0f, 0.35f, 11000.0, 0.75, 0.36f, 0.90f, 0.35f,
            harmony = true)
        VocalPreset.GLASS_SHRIEK -> Config(400.0, 7.0, -18.0, 0.8, 0.0, 12.0, 0.20f, 0.20f, 6000.0, 0.5, 0.28f, 0.88f, 0.35f,
            ringHz = 220.0, metalScale = 0.7f, crushBits = 7, crushHold = 3)
        VocalPreset.SIREN_RIOT -> Config(350.0, 9.0, -20.0, 1.0, 0.0, 7.0, 0.30f, 0.12f, 3800.0, 0.25, 0.20f, 0.65f, 0.30f,
            ringHz = 140.0, metalScale = 0.6f, crushBits = 9, crushHold = 2)
        // V3.22 scream / shriek / growl chain shapes. baseShiftSt
        // stays 0: pitch lives in params.pitchShift, slider truthful.
        VocalPreset.HIGH_BANSHEE_SHRIEK -> Config(220.0, 8.0, -18.0, 1.0, 0.0, 12.0, 0.30f, 0.45f, 11000.0, 0.75, 0.36f, 0.92f, 0.32f,
            ringHz = 200.0, metalScale = 0.65f, crushBits = 8, crushHold = 2)
        VocalPreset.WITCH_HOUSE_SHRIEK -> Config(180.0, 7.0, -19.0, 0.8, 0.0, 7.0, 0.20f, 0.55f, 9500.0, 1.0, 0.42f, 0.97f, 0.28f,
            ringHz = 160.0, metalScale = 0.5f, crushBits = 9, crushHold = 2)
        VocalPreset.SIREN_TERROR_SCREAM -> Config(300.0, 9.0, -20.0, 1.1, 0.0, 7.0, 0.30f, 0.25f, 5200.0, 0.375, 0.28f, 0.75f, 0.30f,
            ringHz = 150.0, metalScale = 0.7f, crushBits = 8, crushHold = 3)
        VocalPreset.HELLEKTRO_HIGH_SCREAM -> Config(140.0, 9.0, -20.0, 1.0, 0.0, 12.0, 0.20f, 0.35f, 10000.0, 0.75, 0.34f, 0.85f, 0.30f,
            ringHz = 120.0, metalScale = 0.6f, crushBits = 9, crushHold = 2)
        VocalPreset.DEMON_GROWL -> Config(75.0, 9.0, -21.0, 1.0, 0.0, -12.0, 0.45f, 0.20f, 8200.0, 0.75, 0.34f, 0.88f, 0.22f,
            ringHz = 60.0, metalScale = 0.6f, crushBits = 8, crushHold = 2)
        VocalPreset.GRAVE_MONSTER_GROWL -> Config(65.0, 8.0, -20.0, 0.8, 0.0, -12.0, 0.50f, 0.40f, 7800.0, 1.0, 0.42f, 0.98f, 0.25f,
            ringHz = 50.0, metalScale = 0.5f, crushBits = 9, crushHold = 2)
        VocalPreset.FACTORY_BEAST_GROWL -> Config(90.0, 10.0, -22.0, 1.0, 0.0, -12.0, 0.35f, 0.15f, 7600.0, 0.5, 0.26f, 0.72f, 0.22f,
            ringHz = 85.0, metalScale = 0.85f, crushBits = 6, crushHold = 4)
        VocalPreset.MID_DEMON_SHOUT -> Config(110.0, 9.0, -20.0, 1.0, 0.0, -7.0, 0.28f, 0.30f, 9200.0, 0.75, 0.32f, 0.82f, 0.28f,
            ringHz = 95.0, metalScale = 0.6f, crushBits = 8, crushHold = 2)
        // V3.22 genre chains: Aggrotech wide cluster + low layer,
        // Hellektro purist cluster, Harsh EBM micro-pitch + slapback.
        VocalPreset.AGGROTECH_BANSHEE_SHRIEK -> Config(160.0, 10.0, -21.0, 1.5, 0.0, 12.0, 0.28f, 0.40f, 9800.0, 0.75, 0.38f, 0.88f, 0.25f,
            ringHz = 110.0, metalScale = 0.65f, crushBits = 8, crushHold = 2)
        VocalPreset.AGGROTECH_FACTORY_SHRIEK -> Config(200.0, 10.0, -22.0, 1.2, 0.0, -12.0, 0.30f, 0.20f, 7600.0, 0.375, 0.26f, 0.70f, 0.22f,
            ringHz = 175.0, metalScale = 0.9f, crushBits = 6, crushHold = 4)
        VocalPreset.HELLEKTRO_TERROR_SHRIEK -> Config(130.0, 9.0, -20.0, 1.0, 0.0, 12.0, 0.22f, 0.50f, 10200.0, 0.75, 0.36f, 0.90f, 0.30f,
            ringHz = 100.0, metalScale = 0.55f, crushBits = 9, crushHold = 2)
        VocalPreset.HELLEKTRO_CLUSTER_SCREAM -> Config(120.0, 8.0, -20.0, 1.0, 0.0, 0.0, 0f, 0.60f, 9500.0, 0.75, 0.34f, 0.85f, 0.30f,
            ringHz = 90.0, metalScale = 0.45f, crushBits = 10, crushHold = 2)
        VocalPreset.HARSH_EBM_SHRIEK -> Config(260.0, 9.0, -19.0, 0.15, 0.0, 7.0, 0.20f, 0.10f, 6400.0, 0.125, 0.20f, 0.55f, 0.32f,
            ringHz = 140.0, metalScale = 0.6f, crushBits = 8, crushHold = 3)
        VocalPreset.HARSH_EBM_COMMAND_SCREAM -> Config(140.0, 8.0, -18.0, 0.06, 0.0, -7.0, 0.22f, 0.15f, 9800.0, 0.125, 0.18f, 0.60f, 0.38f,
            ringHz = 95.0, metalScale = 0.5f, crushBits = 9, crushHold = 2)
        // V3.24 Voice Pitcher chain shapes. Clean ones: gentle comp,
        // micro-pitch copies only, bright top, baseShiftSt 0 (pitch
        // lives in params). Genre ones mirror their chain family.
        VocalPreset.VOICE_PITCHER_FEMININE -> Config(95.0, 5.0, -18.0, 0.05, 0.0, 0.0, 0f, 0.10f, 12500.0, 0.75, 0.26f, 0.80f, 0.55f)
        VocalPreset.VOICE_PITCHER_SOFT_FEMININE -> Config(90.0, 5.0, -19.0, 0.05, 0.0, 0.0, 0f, 0.15f, 12000.0, 0.75, 0.28f, 0.85f, 0.50f)
        VocalPreset.VOICE_PITCHER_MASCULINE -> Config(85.0, 5.0, -18.0, 0.05, 0.0, 0.0, 0f, 0.08f, 11500.0, 0.75, 0.26f, 0.78f, 0.55f)
        VocalPreset.VOICE_PITCHER_DEEP_MASCULINE -> Config(75.0, 6.0, -19.0, 0.06, 0.0, 0.0, 0f, 0.08f, 10500.0, 0.75, 0.28f, 0.85f, 0.50f)
        VocalPreset.VOICE_PITCHER_CHILDLIKE -> Config(120.0, 5.0, -18.0, 0.05, 0.0, 0.0, 0f, 0.12f, 13000.0, 0.75, 0.26f, 0.82f, 0.55f)
        VocalPreset.VOICE_PITCHER_MONSTER -> Config(70.0, 8.0, -20.0, 0.7, 0.0, -12.0, 0.35f, 0.20f, 8500.0, 0.75, 0.32f, 0.90f, 0.28f,
            ringHz = 60.0, metalScale = 0.5f, crushBits = 9, crushHold = 2)
        VocalPreset.VOICE_PITCHER_AGGROTECH -> Config(110.0, 10.0, -21.0, 1.4, 0.0, -12.0, 0.28f, 0.35f, 9200.0, 0.75, 0.36f, 0.85f, 0.26f,
            ringHz = 95.0, metalScale = 0.6f, crushBits = 8, crushHold = 2)
        VocalPreset.VOICE_PITCHER_HELLEKTRO -> Config(120.0, 8.0, -20.0, 1.0, 0.0, 0.0, 0f, 0.45f, 10000.0, 0.75, 0.34f, 0.86f, 0.30f,
            ringHz = 100.0, metalScale = 0.5f, crushBits = 9, crushHold = 2)
        VocalPreset.VOICE_PITCHER_HARSH -> Config(180.0, 9.0, -19.0, 0.25, 0.0, -7.0, 0.20f, 0.12f, 7500.0, 0.125, 0.20f, 0.60f, 0.34f,
            ringHz = 130.0, metalScale = 0.6f, crushBits = 8, crushHold = 3)
    }

    fun process(input: FloatArray, sampleRate: Int, preset: VocalPreset): FloatArray =
        process(input, sampleRate, preset, paramsFor(preset))

    /**
     * Process mono vocal audio to interleaved stereo.
     * Output is longer than the input by a reverb/delay tail (~2 s).
     */
    fun process(
        input: FloatArray,
        sampleRate: Int,
        preset: VocalPreset,
        params: VocalParams,
        bpm: Double = 140.0
    ): FloatArray {
        val params = params.sanitizedCopy()
        val bpm = if (bpm.isFinite()) bpm.coerceIn(30.0, 300.0) else 140.0
        // ---- Vocal rack: cleanup + correction before, effects after ----
        var mono = FloatArray(input.size) {
            if (input[it].isFinite()) input[it] else 0f
        }
        if (params.reverse) mono = mono.reversedArray()
        mono = StudioTools.vocalCleanup(
            mono, sampleRate, params.gateAmount, params.deEss,
            params.breathReduce, params.humRemove, params.clickReduce
        )
        if (params.correctionStrength > 0.001f) {
            mono = StudioTools.pitchCorrect(
                mono, sampleRate, params.correctionKey,
                params.correctionScale,
                params.correctionStrength, params.correctionSpeed,
                params.correctionFormantKeep
            )
        }
        if (kotlin.math.abs(params.pitchShift) > 0.01) {
            val shifter = PitchShifter(params.pitchShift, sampleRate)
            mono = FloatArray(mono.size) { shifter.process(mono[it]) }
        }
        if (kotlin.math.abs(params.formantShift) > 0.01) {
            // Formant move approximation: spectral tilt via shelf pair
            // opposite the shift direction (honest approximation, labelled
            // in the UI as formant-ish tone shaping).
            val shelf = Biquad(sampleRate).apply {
                setPeaking(900.0, 0.7, params.formantShift * 1.6)
            }
            val shelf2 = Biquad(sampleRate).apply {
                setPeaking(2600.0, 0.7, -params.formantShift * 1.2)
            }
            mono = FloatArray(mono.size) { shelf2.process(shelf.process(mono[it])) }
        }
        var stereo = processBase(mono, sampleRate, preset, params, bpm)
        stereo = applyRackEffects(stereo, mono, sampleRate, params, bpm)
        if (params.normalize) {
            val peak = stereo.maxOfOrNull { kotlin.math.abs(it) } ?: 0f
            if (peak > 0.001f) {
                val gain = 0.95f / peak
                for (i in stereo.indices) stereo[i] *= gain
            }
        }
        Limiter(sampleRate).apply { ceiling = 0.97f }
            .process(stereo, 0, stereo.size / 2)
        return stereo
    }

    /** Post-chain rack effects on interleaved stereo. */
    private fun applyRackEffects(
        stereoIn: FloatArray, monoDry: FloatArray, sampleRate: Int,
        params: VocalParams, bpm: Double
    ): FloatArray {
        var stereo = stereoIn
        val frames = stereo.size / 2
        fun monoOf(): FloatArray =
            FloatArray(frames) { (stereo[it * 2] + stereo[it * 2 + 1]) * 0.5f }
        fun mixMono(wet: FloatArray, amount: Float, pan: Float = 0f) {
            val gains = FloatArray(2)
            Dsp.panGains(pan, gains)
            for (i in 0 until minOf(frames, wet.size)) {
                stereo[i * 2] += wet[i] * amount * gains[0] * 1.4142f
                stereo[i * 2 + 1] += wet[i] * amount * gains[1] * 1.4142f
            }
        }
        if (params.harmonizer > 0.001f) {
            for ((semis, pan) in listOf(4.0 to -0.5f, 7.0 to 0.5f, 12.0 to 0f, -12.0 to 0f)) {
                val shifter = PitchShifter(semis, sampleRate)
                val wet = FloatArray(monoDry.size) { shifter.process(monoDry[it]) }
                mixMono(wet, params.harmonizer * 0.32f, pan)
            }
        }
        if (params.vocoderAmount > 0.001f) {
            val wet = StudioTools.vocoder(monoDry, sampleRate)
            mixMono(wet, params.vocoderAmount * 0.9f)
        }
        if (params.distortionAmount > 0.001f) {
            val a = params.distortionAmount
            for (i in stereo.indices) {
                val x = stereo[i]
                val wet = when (params.distortionType) {
                    DistortionType.FUZZ -> kotlin.math.tanh((x * (1f + a * 24f)).toDouble()).toFloat()
                    DistortionType.HARSH_CLIP -> (x * (1f + a * 14f)).coerceIn(-1f, 1f)
                    DistortionType.BITCRUSH -> {
                        val levels = 64f - a * 56f
                        kotlin.math.round(x * levels) / levels
                    }
                    DistortionType.WAVEFOLD -> {
                        var y = x * (1f + a * 4f)
                        y = 1f - kotlin.math.abs(((y + 1f) % 4f + 4f) % 4f - 2f)
                        y
                    }
                    DistortionType.TUBE ->
                        kotlin.math.tanh((x * (1f + a * 3f)).toDouble()).toFloat()
                    else -> Dsp.drive(x, a * 0.85f)
                }
                stereo[i] = x * (1f - a * 0.7f) + wet * a * 0.7f
            }
        }
        if (params.flanger > 0.001f) {
            val mono = monoOf()
            val wet = FloatArray(frames)
            val delayLine = DelayLine(sampleRate / 10)
            for (i in 0 until frames) {
                val t = i.toDouble() / sampleRate
                delayLine.delaySamples =
                    (sampleRate * (0.002 + 0.0018 * kotlin.math.sin(2 * Math.PI * 0.7 * t))).toInt()
                wet[i] = delayLine.process(mono[i])
            }
            mixMono(wet, params.flanger * 0.55f)
        }
        if (params.phaser > 0.001f) {
            // Phaser: cascaded allpass-style notches sweeping slowly.
            val mono = monoOf()
            val wet = FloatArray(frames)
            val stages = Array(4) { Biquad(sampleRate) }
            for (i in 0 until frames) {
                if (i % 256 == 0) {
                    val t = i.toDouble() / sampleRate
                    val freq = 600.0 + 500.0 * kotlin.math.sin(2 * Math.PI * 0.35 * t)
                    for ((index, stage) in stages.withIndex()) {
                        stage.setNotch(freq * (1.0 + index * 0.7), 2.5)
                    }
                }
                var v = mono[i]
                for (stage in stages) v = stage.process(v)
                wet[i] = v
            }
            mixMono(wet, params.phaser * 0.6f)
        }
        if (params.telephone > 0.001f || params.megaphone > 0.001f) {
            val amount = maxOf(params.telephone, params.megaphone)
            val hp = Biquad(sampleRate).apply { setHighpass(500.0) }
            val lp = Biquad(sampleRate).apply { setLowpass(3200.0) }
            val mono = monoOf()
            val wet = FloatArray(frames) {
                var v = lp.process(hp.process(mono[it]))
                if (params.megaphone > 0.001f) v = Dsp.drive(v, params.megaphone * 0.7f)
                v
            }
            for (i in 0 until frames) {
                stereo[i * 2] = stereo[i * 2] * (1 - amount) + wet[i] * amount
                stereo[i * 2 + 1] = stereo[i * 2 + 1] * (1 - amount) + wet[i] * amount
            }
        }
        if (params.whisperEnhance > 0.001f || params.growlEnhance > 0.001f) {
            val hp = Biquad(sampleRate).apply { setHighpass(4500.0) }
            val lp = Biquad(sampleRate).apply { setLowpass(500.0) }
            val mono = monoOf()
            for (i in 0 until frames) {
                val air = hp.process(mono[i]) * params.whisperEnhance * 2.2f +
                    mono[i] * params.whisperEnhance * 0.12f
                val growl = Dsp.drive(lp.process(mono[i]), params.growlEnhance * 0.8f) *
                    params.growlEnhance * 0.7f
                stereo[i * 2] += air + growl
                stereo[i * 2 + 1] += air + growl
            }
        }
        if (params.breathiness > 0.001f) {
            // Breathiness: airy breath around the pitched voice —
            // highpassed voice air plus soft noise that follows the
            // voice level, so silence stays silent. Deterministic.
            val hp = Biquad(sampleRate).apply { setHighpass(5200.0) }
            val mono = monoOf()
            var env = 0f
            var noiseState = 22222222
            val attack = kotlin.math.exp(-1.0 / (0.004 * sampleRate)).toFloat()
            val release = kotlin.math.exp(-1.0 / (0.090 * sampleRate)).toFloat()
            for (i in 0 until frames) {
                val level = kotlin.math.abs(mono[i])
                val coeff = if (level > env) attack else release
                env = coeff * env + (1f - coeff) * level
                noiseState = noiseState * 1664525 + 1013904223
                val noise = ((noiseState ushr 9) / 8388608f) - 1f
                val air = hp.process(mono[i]) * 1.6f +
                    noise * env * 0.55f
                val add = air * params.breathiness.coerceIn(0f, 1f)
                stereo[i * 2] += add
                stereo[i * 2 + 1] += add
            }
        }
        if (params.toneEq != 0f) {
            val shelfL = Biquad(sampleRate).apply {
                setHighShelf(5000.0, params.toneEq * 9.0)
            }
            val shelfR = Biquad(sampleRate).apply {
                setHighShelf(5000.0, params.toneEq * 9.0)
            }
            for (i in 0 until frames) {
                stereo[i * 2] = shelfL.process(stereo[i * 2])
                stereo[i * 2 + 1] = shelfR.process(stereo[i * 2 + 1])
            }
        }
        if (params.stutter > 0.001f) {
            val slice = (sampleRate * 60.0 / bpm / 4.0).toInt().coerceAtLeast(256)
            val out = stereo.copyOf()
            var i = 0
            while (i < frames) {
                val repeatFrom = maxOf(0, i - slice)
                for (j in 0 until slice) {
                    if (i + j >= frames) break
                    val src = if (j % 2 == 0) i + j else repeatFrom + j
                    if (src in 0 until frames) {
                        out[(i + j) * 2] = stereo[(i + j) * 2] * (1 - params.stutter) +
                            stereo[src * 2] * params.stutter
                        out[(i + j) * 2 + 1] = stereo[(i + j) * 2 + 1] * (1 - params.stutter) +
                            stereo[src * 2 + 1] * params.stutter
                    }
                }
                i += slice
            }
            stereo = out
        }
        return stereo
    }

    private fun processBase(
        input: FloatArray,
        sampleRate: Int,
        preset: VocalPreset,
        params: VocalParams,
        bpm: Double = 140.0
    ): FloatArray {
        val cfg = configFor(preset)
        val cluster = params.cluster.coerceIn(0f, 1f)
        val grit = params.grit.coerceIn(0f, 1f)
        val metal = params.metal.coerceIn(0f, 1f)
        val space = params.space.coerceIn(0f, 1f)
        val monster = params.monster.coerceIn(0f, 1f)
        val words = params.words.coerceIn(0f, 1f)

        val amounts = effectAmounts(preset, params)
        val tail = (sampleRate * tailSeconds(params)).toInt()
        val total = input.size + tail
        val out = FloatArray(total * 2)
        val chorusBus = FloatArray(total * 2)
        val delayBus = FloatArray(total * 2)
        val reverbBus = FloatArray(total * 2)

        val hp = Biquad(sampleRate).apply { setHighpass(cfg.hpHz) }
        val mudCut = Biquad(sampleRate).apply { setBandpass(300.0, 0.8) } // subtracted lightly
        val comp1 = Compressor(sampleRate).apply {
            ratio = cfg.compRatio; thresholdDb = cfg.compThresholdDb
            attackMs = 4.0; releaseMs = 110.0; makeupDb = 5.0
        }
        val comp2 = Compressor(sampleRate).apply {
            ratio = 4.0; thresholdDb = -14.0; attackMs = 3.0; releaseMs = 140.0; makeupDb = 2.0
        }
        val lpL = Biquad(sampleRate).apply { setLowpass(cfg.lpHz) }
        val lpR = Biquad(sampleRate).apply { setLowpass(cfg.lpHz) }

        // Pitch cluster voices: semitones, gain, pan, predelay ms.
        data class VoiceSpec(val st: Double, val gain: Float, val pan: Float, val predelayMs: Double)
        val specs = ArrayList<VoiceSpec>()
        // Dry (or base-shifted) centre voice.
        specs.add(VoiceSpec(cfg.baseShiftSt, 1.0f, 0f, 0.0))
        if (cluster > 0.01f && cfg.harmony) {
            // Harmonizer choir: major third, fifth and octave copies, low.
            specs.add(VoiceSpec(cfg.baseShiftSt + 4.0, 0.38f * cluster, -0.5f, 5.0))
            specs.add(VoiceSpec(cfg.baseShiftSt + 7.0, 0.38f * cluster, 0.5f, 11.0))
            specs.add(VoiceSpec(cfg.baseShiftSt + 12.0, 0.26f * cluster, 0f, 17.0))
            specs.add(VoiceSpec(cfg.baseShiftSt - 12.0, 0.18f * cluster, 0f, 9.0))
        } else if (cluster > 0.01f) {
            val lowBoost = 1f + monster * 0.5f   // monster fattens the low copies
            specs.add(VoiceSpec(cfg.baseShiftSt - 1.0 * cfg.clusterScale, 0.60f * cluster * lowBoost, -0.4f, 7.0))
            specs.add(VoiceSpec(cfg.baseShiftSt + 1.0 * cfg.clusterScale, 0.60f * cluster, 0.4f, 13.0))
            specs.add(VoiceSpec(cfg.baseShiftSt - 2.0 * cfg.clusterScale, 0.50f * cluster * lowBoost, -0.7f, 19.0))
            specs.add(VoiceSpec(cfg.baseShiftSt + 2.0 * cfg.clusterScale, 0.50f * cluster, 0.7f, 0.0))
        }
        if (monster > 0.01f) {
            specs.add(VoiceSpec(cfg.baseShiftSt - 12.0, 0.45f * monster, 0f, 4.0))
        }
        if (cfg.extraLayerGain > 0f) {
            specs.add(VoiceSpec(cfg.baseShiftSt + cfg.extraLayerSt, cfg.extraLayerGain, 0f, 9.0))
        }

        val shifters = specs.map { s ->
            if (abs(s.st) < 0.001) null else PitchShifter(s.st, sampleRate)
        }
        val predelays = specs.map { s ->
            DelayLine(sampleRate / 10).apply {
                delaySamples = (s.predelayMs * sampleRate / 1000.0).toInt()
            }
        }
        val panTmp = FloatArray(2)
        val gainsL = FloatArray(specs.size)
        val gainsR = FloatArray(specs.size)
        for (i in specs.indices) {
            Dsp.panGains(specs[i].pan, panTmp)
            gainsL[i] = specs[i].gain * panTmp[0] * 1.4142f
            gainsR[i] = specs[i].gain * panTmp[1] * 1.4142f
        }
        // Keep the summed cluster from exploding before the second compressor.
        val clusterNorm = 1f / (1f + cluster * 0.9f + monster * 0.3f)

        val ring = RingMod(sampleRate).apply { carrierHz = cfg.ringHz }
        val crush = Bitcrush().apply { bits = cfg.crushBits; holdSamples = cfg.crushHold }
        val gritLpL = OnePole(sampleRate).apply { setCutoff(6500.0) }
        val gritLpR = OnePole(sampleRate).apply { setCutoff(6500.0) }

        // Gentle downward expander so room noise between phrases drops away
        // without chopping quiet whispers.
        var gateEnv = 0.0
        val gateAttack = exp(-1.0 / (0.005 * sampleRate))
        val gateRelease = exp(-1.0 / (0.120 * sampleRate))

        for (i in 0 until total) {
            var x = if (i < input.size) input[i] else 0f
            x = hp.process(x)
            x -= mudCut.process(x) * 0.25f
            val level = abs(x).toDouble()
            val gc = if (level > gateEnv) gateAttack else gateRelease
            gateEnv = gc * gateEnv + (1.0 - gc) * level
            val gateGain = if (gateEnv > 0.004) 1f
                else cfg.gateFloor + (1f - cfg.gateFloor) * (gateEnv / 0.004).toFloat()
            x = comp1.processMono(x * gateGain)

            var l = 0f
            var r = 0f
            for (v in specs.indices) {
                val shifted = shifters[v]?.process(x) ?: x
                val delayed = predelays[v].process(shifted)
                l += delayed * gainsL[v]
                r += delayed * gainsR[v]
            }
            l *= clusterNorm
            r *= clusterNorm
            // Words: clean dry layer blended back so lyrics stay understandable.
            if (words > 0.01f) {
                val dry = x * words * 0.5f
                l += dry
                r += dry
            }

            // Parallel grit: saturated copy blended under the cluster.
            if (grit > 0.01f) {
                val mixAmt = grit * 0.55f
                l += gritLpL.process(Dsp.drive(l, 0.35f + grit * 0.6f)) * mixAmt
                r += gritLpR.process(Dsp.drive(r, 0.35f + grit * 0.6f)) * mixAmt
            }
            // Metal, each its own amount: ring-mod and bitcrush.
            // Untouched, both follow Metal exactly as before.
            if (amounts.ringMod > 0.01f || amounts.bitcrush > 0.01f) {
                val mono = (l + r) * 0.5f
                var metalSig = 0f
                if (amounts.ringMod > 0.01f) {
                    metalSig += ring.process(mono) * 0.7f * amounts.ringMod
                }
                if (amounts.bitcrush > 0.01f) {
                    metalSig += crush.process(mono) * 0.5f * amounts.bitcrush
                }
                l += metalSig * cfg.metalScale
                r -= metalSig * cfg.metalScale   // opposite phase = wider, more android
            }

            l = lpL.process(l)
            r = lpR.process(r)

            val idx = i * 2
            out[idx] = l
            out[idx + 1] = r
            chorusBus[idx] = l
            chorusBus[idx + 1] = r
            delayBus[idx] = l * amounts.delay
            delayBus[idx + 1] = r * amounts.delay
            reverbBus[idx] = l * amounts.reverb
            reverbBus[idx + 1] = r * amounts.reverb
        }

        // Chorus after the cluster, then tempo delay + dark reverb sends.
        Chorus(sampleRate).apply { rateHz = 0.7; depthMs = 7.0 }
            .processSend(chorusBus, out, 0, total, amounts.chorus)
        TempoDelay(sampleRate).apply {
            this.bpm = bpm; beats = cfg.delayBeats; feedback = cfg.delayFeedback
        }.processSend(delayBus, out, 0, total, 0.55f)
        SchroederReverb(sampleRate).apply {
            roomSize = cfg.reverbRoom; damping = 0.55f
        }.processSend(reverbBus, out, 0, total, 0.85f)

        comp2.process(out, 0, total)
        Limiter(sampleRate).apply { ceiling = 0.97f }.process(out, 0, total)
        return out
    }
}
