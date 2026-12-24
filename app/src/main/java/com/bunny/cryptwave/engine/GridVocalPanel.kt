package com.bunny.cryptwave.engine

/**
 * The full vocal panel on the Grid (Bunny, Dec 17 01:57): selecting
 * a vocal row or block on the grid opens the SAME adjustments as the
 * Vocals page — every filter / voice-changing effect, all presets,
 * pitch/tone, macros, distortion, reverb/delay/EQ, volume/pan,
 * Save Vocals This Way and My Vocals — for THAT row, worked on
 * while the grid music plays.
 *
 * Live law (Bunny, Dec 17): every adjustment applies immediately,
 * audible right there with the music after every change. No Apply
 * button, no restarting playback. That works because:
 *  - panel sliders mutate the row's own [VocalParams] object, which
 *    every block on the row shares (see [VocalGridRows.syncClipFromRow]);
 *  - [RenderSession] re-reads the row's preset, params, volume, pan,
 *    speed and mute/solo on EVERY audio block and feeds them to the
 *    live processor, so the next block already sounds the new way;
 *  - preset/reset changes copy values INTO the same params object
 *    ([copyParamsInto]) so nothing holding the old object goes stale.
 *
 * This object is the panel's binding logic, unit-tested: which row a
 * block opens, applying a preset/reset/correction/EQ choice to one
 * row only, and keeping the Vocals-page sliders and the grid panel
 * in sync both ways. It never touches the music pattern.
 */
object GridVocalPanel {

    /**
     * Every control the grid panel must carry — the Vocals page and
     * Vocal Rack, nothing left behind. The UI builds exactly these;
     * the test suite pins the list so a control can never quietly
     * drop off the grid panel.
     */
    val CONTROLS: List<String> = listOf(
        // Grouped record/play, heard with the grid music.
        "playVocalsWithMusic", "playThisRow", "stopVocals",
        "recordOverMusic", "recordAlone", "loopPreview", "hearOriginal",
        // Parity with DarkFamiliar's panel (Bunny, Dec 17 04:17:
        // everything non-AI-assist in all of them).
        "playBoth", "justVocals", "playVocalsPattern",
        "stopVocalsAndMusic", "recordWholeMix", "playVocalWithEffect",
        "aloneCountIn", "aloneMetronome", "overMusicCountIn",
        "trackChooser", "newVocalRow", "syncAlignAll",
        "presetDescription", "timingOffset", "trackSpeed",
        "syncAlignRow", "vocalStartsAtBar", "addVocalToSong",
        "takePlay", "useThisTake", "takeMute", "takeSolo",
        "renameTake", "moveTake", "deleteTake", "takeVolume",
        "hearAllTakes", "recordKeysOverVocals", "beatboxOverVocals",
        // Presets: all built-ins + her saved versions.
        "presetChoice", "saveVocalsThisWay", "myVocals",
        "saveMyVersion", "deleteSavedPreset",
        "resetToPreset", "undoVoiceChanges",
        // Row boxes.
        "volume", "pan", "mute", "solo",
        // Pitch + tone + macros.
        "pitch", "tone", "cluster", "monster", "grit", "metal",
        "space", "words",
        // Distortion.
        "distortionAmount", "distortionKind",
        // Pitch correction.
        "correctionStrength", "correctionSpeed", "correctionKey",
        "correctionScale", "correctionFormantKeep",
        "correctionPreset",
        // Separate effect amounts + voice layers.
        "chorusAmount", "delayAmount", "reverbAmount",
        "ringModAmount", "bitcrushAmount",
        "voiceLayers", "addLayer", "bakeLayers", "voicePitcher", "voiceClipEdit",
        "vocalMusicMatch",
        "breathiness",
        // Cleanup / EQ.
        "noiseGate", "deEsser", "breathReducer", "humRemover",
        "mouthClickReducer", "cleanupEqPreset", "normalize",
        // Shape + effects.
        "formant", "harmonizer", "vocoder", "flanger", "phaser",
        "telephone", "megaphone", "whisperEnhancer", "growlEnhancer",
        "stutter", "reverse",
        // Song-side vocal settings, same as the Vocals page.
        "vocalTimingLatency", "musicMute", "vocalsMute",
        "loadVoiceFile", "voiceSafety",
        // Row housekeeping.
        "renameRow", "duplicateRow", "removeRow"
    )

    /** Every [VocalParams] field a panel slider/choice drives. */
    val PARAM_FIELDS: List<String> = listOf(
        "cluster", "grit", "metal", "space", "monster", "words",
        "pitchShift", "formantShift", "toneEq", "distortionAmount",
        "distortionType", "correctionStrength", "correctionSpeed",
        "correctionKey", "correctionMinor", "correctionScale",
        "correctionFormantKeep", "harmonizer", "flanger",
        "phaser", "gateAmount", "deEss", "breathReduce", "humRemove",
        "clickReduce", "telephone", "megaphone", "whisperEnhance",
        "growlEnhance", "reverse", "stutter", "vocoderAmount",
        "normalize", "chorusAmount", "delayAmount", "reverbAmount",
        "ringModAmount", "bitcrushAmount", "breathiness"
    )

    /** Which row's panel a tapped block opens; -1 if it has no row. */
    fun rowIndexForBlock(project: Project, clip: VocalClip): Int {
        VocalGridRows.ensure(project)
        return VocalGridRows.rowIndexOf(project, clip)
    }

    /**
     * Copy every value of [src] into [dst], keeping [dst]'s identity.
     * Live playback and open sliders hold [dst], so a preset/reset
     * change is heard on the very next block with no restart.
     */
    fun copyParamsInto(dst: VocalParams, src: VocalParams) {
        dst.cluster = src.cluster; dst.grit = src.grit
        dst.metal = src.metal; dst.space = src.space
        dst.monster = src.monster; dst.words = src.words
        dst.pitchShift = src.pitchShift
        dst.formantShift = src.formantShift
        dst.toneEq = src.toneEq
        dst.distortionAmount = src.distortionAmount
        dst.distortionType = src.distortionType
        dst.correctionStrength = src.correctionStrength
        dst.correctionSpeed = src.correctionSpeed
        dst.correctionKey = src.correctionKey
        dst.correctionMinor = src.correctionMinor
        dst.correctionScale = src.correctionScale
        dst.correctionFormantKeep = src.correctionFormantKeep
        dst.harmonizer = src.harmonizer; dst.flanger = src.flanger
        dst.phaser = src.phaser; dst.gateAmount = src.gateAmount
        dst.deEss = src.deEss; dst.breathReduce = src.breathReduce
        dst.humRemove = src.humRemove; dst.clickReduce = src.clickReduce
        dst.telephone = src.telephone; dst.megaphone = src.megaphone
        dst.whisperEnhance = src.whisperEnhance
        dst.growlEnhance = src.growlEnhance
        dst.reverse = src.reverse; dst.stutter = src.stutter
        dst.vocoderAmount = src.vocoderAmount
        dst.normalize = src.normalize
        dst.chorusAmount = src.chorusAmount
        dst.delayAmount = src.delayAmount
        dst.reverbAmount = src.reverbAmount
        dst.ringModAmount = src.ringModAmount
        dst.bitcrushAmount = src.bitcrushAmount
        dst.breathiness = src.breathiness
    }

    /**
     * Put a preset (built-in or her saved version) on ONE row, live:
     * same params object, blocks synced, other rows untouched, the
     * music pattern untouched. False if the row is gone.
     */
    fun applyPreset(
        project: Project, rowIndex: Int,
        preset: VocalPreset, params: VocalParams
    ): Boolean {
        VocalGridRows.ensure(project)
        val row = project.vocalRows.getOrNull(rowIndex) ?: return false
        row.preset = preset
        copyParamsInto(row.params, params)
        VocalGridRows.applyRowToClips(project, row)
        return true
    }

    /** Reset one row to its preset's plain settings, live. */
    fun resetRowToPreset(project: Project, rowIndex: Int): Boolean {
        VocalGridRows.ensure(project)
        val row = project.vocalRows.getOrNull(rowIndex) ?: return false
        copyParamsInto(row.params, VocalChain.paramsFor(row.preset))
        VocalGridRows.applyRowToClips(project, row)
        return true
    }

    /** Pitch-correction starting points, same as the Vocal Rack. */
    fun applyCorrectionPreset(params: VocalParams, index: Int): Boolean =
        StudioTools.applyCorrectionPreset(params, index)

    /** Cleanup EQ starting points, same four as the Vocal Rack. */
    fun applyCleanupEqPreset(params: VocalParams, index: Int): Boolean {
        val tone = listOf(0.1f, 0.45f, -0.3f, 0.25f).getOrNull(index)
            ?: return false
        params.toneEq = tone
        return true
    }

    /**
     * Vocals-page sliders -> grid panel, and back: the page's global
     * preset/params land on the row they belong to. Identity wins:
     * if [params] IS a row's params object (the grid panel opened
     * that row), that row takes the tweak — never some other row
     * whose clip happened to be last. Otherwise the fallback row
     * (the clip being adjusted / the chosen row) takes a copy.
     * Returns the row index tweaked, or -1.
     */
    fun applyGlobalTweaks(
        project: Project, preset: VocalPreset, params: VocalParams,
        fallbackRowIndex: Int
    ): Int {
        VocalGridRows.ensure(project)
        val byIdentity = project.vocalRows.indexOfFirst { it.params === params }
        val index = if (byIdentity >= 0) byIdentity else fallbackRowIndex
        val row = project.vocalRows.getOrNull(index) ?: return -1
        row.preset = preset
        if (row.params !== params) copyParamsInto(row.params, params)
        VocalGridRows.applyRowToClips(project, row)
        return index
    }

    /**
     * Use This Take (comping, like DarkFamiliar): only this take
     * sounds on its row; other takes stay saved, row boxes and
     * other rows untouched. Returns takes silenced by the comp.
     */
    fun useThisTake(project: Project, clip: VocalClip): Int {
        VocalGridRows.ensure(project)
        clip.takeSolo = true
        clip.takeMute = false
        return project.vocalClips.count {
            it.trackId == clip.trackId && it !== clip && !it.takeSolo
        }
    }

    /** Hear All Takes Again: clear the comp on one row. */
    fun clearComp(project: Project, row: VocalRow): Int {
        var cleared = 0
        for (clip in VocalGridRows.clipsOnRow(project, row)) {
            if (clip.takeSolo) { clip.takeSolo = false; cleared++ }
        }
        return cleared
    }

    /** Sync Align This Row: its blocks line up at [bar], offset 0. */
    fun alignRow(project: Project, row: VocalRow, bar: Int): Int {
        val clips = VocalGridRows.clipsOnRow(project, row)
        for (clip in clips) {
            clip.startBar = bar.coerceAtLeast(0)
            clip.startStepOffset = 0.0
        }
        row.offsetMs = 0.0
        VocalGridRows.applyRowToClips(project, row)
        return clips.size
    }
}
