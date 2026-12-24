package com.bunny.cryptwave

import com.bunny.cryptwave.engine.Block
import com.bunny.cryptwave.engine.Channel
import com.bunny.cryptwave.engine.CorrectionScale
import com.bunny.cryptwave.engine.DistortionType
import com.bunny.cryptwave.engine.GridBlockDrag
import com.bunny.cryptwave.engine.GridVocalPanel
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.PlayMode
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.RenderSession
import com.bunny.cryptwave.engine.SAMPLE_RATE
import com.bunny.cryptwave.engine.VocalChain
import com.bunny.cryptwave.engine.VocalClip
import com.bunny.cryptwave.engine.VocalGridRows
import com.bunny.cryptwave.engine.VocalParams
import com.bunny.cryptwave.engine.VocalPreset
import com.bunny.cryptwave.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Full vocal panel on the Grid + live changes + drag-and-drop
 * (Bunny, Dec 17 01:57/01:59): selecting a vocal row/block opens
 * the SAME panel as the Vocals page for that row; every adjustment
 * is heard immediately with the music, no Apply, no restart;
 * blocks drag with snap/ghost/copy/undo. Combinations included.
 */
class GridVocalPanelTest {

    private fun tone(seconds: Double = 2.0, hz: Double = 220.0): FloatArray =
        FloatArray((SAMPLE_RATE * seconds).toInt()) { i ->
            (sin(2 * PI * hz * i / SAMPLE_RATE) * 0.6).toFloat()
        }

    private fun project(): Project {
        val project = Project("T", 120.0)
        project.patterns.clear()
        val pattern = Pattern("Grid", 32, Channel.defaultChannels())
        // One music note so "music keeps playing" is measurable.
        pattern.channels[0].notes.add(NoteEvent(0.0, 1.0, 36, 1.0f))
        pattern.channels[0].notes.add(NoteEvent(16.0, 1.0, 36, 1.0f))
        project.patterns.add(pattern)
        for (bar in 0 until 4) project.blocks.add(Block(0, bar))
        VocalGridRows.ensure(project)
        for (row in project.vocalRows) {
            row.preset = VocalPreset.CLEAN
            row.params = VocalChain.paramsFor(VocalPreset.CLEAN)
        }
        return project
    }

    private fun clipOn(
        project: Project, rowIndex: Int, file: String = "vox.wav",
        startStep: Double = 0.0, durationSteps: Double = 32.0,
        name: String = "Take"
    ): VocalClip {
        val clip = VocalClip(
            file, 0, VocalPreset.CLEAN, name = name,
            durationSteps = durationSteps
        )
        project.vocalClips.add(clip)
        VocalGridRows.moveBlock(project, clip, rowIndex, startStep)
        return clip
    }

    private fun render(session: RenderSession, seconds: Double): FloatArray {
        val total = (SAMPLE_RATE * seconds).toInt()
        val out = FloatArray(total * 2)
        var done = 0
        while (done < total) {
            val n = minOf(1024, total - done)
            session.renderBlock(n).copyInto(out, done * 2)
            done += n
        }
        return out
    }

    private fun patternNotes(project: Project): String =
        project.patterns[0].channels.joinToString("|") { ch ->
            ch.notes.joinToString(",") { "${it.startStep}:${it.midi}" }
        }

    // ---- Panel completeness ----

    @Test
    fun panelCarriesEveryVocalsControlAndAll59Presets() {
        assertEquals(59, VocalPreset.values().size) // +9 Voice Pitcher (3.24)
        val controls = GridVocalPanel.CONTROLS
        // The Vocals page + Vocal Rack, nothing left behind.
        for (needed in listOf(
            "playVocalsWithMusic", "playThisRow", "stopVocals",
            "recordOverMusic", "recordAlone", "loopPreview",
            "hearOriginal", "presetChoice", "saveVocalsThisWay",
            "myVocals", "saveMyVersion", "deleteSavedPreset",
            "resetToPreset", "undoVoiceChanges", "volume", "pan",
            "mute", "solo", "pitch", "tone", "cluster", "monster",
            "grit", "metal", "space", "words", "distortionAmount",
            "distortionKind", "correctionStrength", "correctionSpeed",
            "correctionKey", "correctionScale", "correctionFormantKeep",
            "correctionPreset", "chorusAmount", "delayAmount",
            "reverbAmount", "ringModAmount", "bitcrushAmount",
            "voiceLayers", "addLayer", "bakeLayers", "noiseGate",
            "deEsser", "breathReducer", "humRemover",
            "mouthClickReducer", "cleanupEqPreset", "normalize",
            "formant", "harmonizer", "vocoder", "flanger", "phaser",
            "telephone", "megaphone", "whisperEnhancer",
            "growlEnhancer", "stutter", "reverse",
            "vocalTimingLatency", "musicMute", "vocalsMute",
            "loadVoiceFile", "voiceSafety"
        )) {
            assertTrue("missing control $needed", needed in controls)
        }
        assertEquals(
            "no duplicate controls",
            controls.size, controls.toSet().size
        )
        // Every VocalParams field is driven by the panel.
        assertEquals(39, GridVocalPanel.PARAM_FIELDS.size) // +breathiness (3.24)
    }

    @Test
    fun everyParamFieldCopiesIntoSameObject() {
        val dst = VocalParams()
        val src = VocalParams().apply {
            cluster = 0.11f; grit = 0.22f; metal = 0.33f
            space = 0.44f; monster = 0.55f; words = 0.66f
            pitchShift = 5.0; formantShift = -3.0; toneEq = 0.7f
            distortionAmount = 0.8f
            distortionType = DistortionType.values().last()
            correctionStrength = 0.9f; correctionSpeed = 0.15f
            correctionKey = 7; correctionMinor = false
            correctionScale = CorrectionScale.PHRYGIAN
            correctionFormantKeep = false
            chorusAmount = 0.61f; delayAmount = 0.62f
            reverbAmount = 0.63f; ringModAmount = 0.64f
            bitcrushAmount = 0.65f
            harmonizer = 0.21f; flanger = 0.22f; phaser = 0.23f
            gateAmount = 0.24f; deEss = 0.25f; breathReduce = 0.26f
            humRemove = 0.27f; clickReduce = 0.28f
            telephone = 0.29f; megaphone = 0.31f
            whisperEnhance = 0.32f; growlEnhance = 0.33f
            reverse = true; stutter = 0.34f; vocoderAmount = 0.35f
            normalize = true
        }
        GridVocalPanel.copyParamsInto(dst, src)
        assertEquals(src.cluster, dst.cluster, 0.0001f)
        assertEquals(src.pitchShift, dst.pitchShift, 0.0001)
        assertEquals(src.formantShift, dst.formantShift, 0.0001)
        assertEquals(src.toneEq, dst.toneEq, 0.0001f)
        assertEquals(src.distortionType, dst.distortionType)
        assertEquals(src.correctionKey, dst.correctionKey)
        assertEquals(src.correctionMinor, dst.correctionMinor)
        assertEquals(src.correctionScale, dst.correctionScale)
        assertEquals(src.correctionFormantKeep, dst.correctionFormantKeep)
        assertEquals(src.chorusAmount, dst.chorusAmount, 0.0001f)
        assertEquals(src.delayAmount, dst.delayAmount, 0.0001f)
        assertEquals(src.reverbAmount, dst.reverbAmount, 0.0001f)
        assertEquals(src.ringModAmount, dst.ringModAmount, 0.0001f)
        assertEquals(src.bitcrushAmount, dst.bitcrushAmount, 0.0001f)
        assertEquals(src.breathReduce, dst.breathReduce, 0.0001f)
        assertEquals(src.humRemove, dst.humRemove, 0.0001f)
        assertEquals(src.clickReduce, dst.clickReduce, 0.0001f)
        assertEquals(src.vocoderAmount, dst.vocoderAmount, 0.0001f)
        assertTrue(dst.reverse)
        assertTrue(dst.normalize)
    }

    @Test
    fun blockOpensItsOwnRowsPanel() {
        val project = project()
        val a = clipOn(project, 0, name = "Lead")
        val b = clipOn(project, 2, file = "harm.wav", name = "Harm")
        assertEquals(0, GridVocalPanel.rowIndexForBlock(project, a))
        assertEquals(2, GridVocalPanel.rowIndexForBlock(project, b))
    }

    @Test
    fun presetOnOneRowLeavesOtherRowsAndPatternAlone() {
        val project = project()
        val a = clipOn(project, 0)
        clipOn(project, 1, file = "harm.wav")
        val notesBefore = patternNotes(project)
        val row1Before = project.vocalRows[1].params.copy()
        val paramsBefore = project.vocalRows[0].params
        assertTrue(
            GridVocalPanel.applyPreset(
                project, 0, VocalPreset.ROBOT,
                VocalChain.paramsFor(VocalPreset.ROBOT)
            )
        )
        // Same params object: live playback/sliders never go stale.
        assertSame(paramsBefore, project.vocalRows[0].params)
        assertSame(project.vocalRows[0].params, a.params)
        assertEquals(VocalPreset.ROBOT, a.preset)
        assertEquals(VocalPreset.CLEAN, project.vocalRows[1].preset)
        assertEquals(
            row1Before.cluster, project.vocalRows[1].params.cluster, 0.0001f
        )
        assertEquals(notesBefore, patternNotes(project))
        assertFalse(
            GridVocalPanel.applyPreset(
                project, 99, VocalPreset.CLEAN, VocalParams()
            )
        )
    }

    @Test
    fun resetAndCorrectionAndEqPresets() {
        val project = project()
        clipOn(project, 0)
        project.vocalRows[0].params.grit = 0.99f
        project.vocalRows[0].params.pitchShift = 9.0
        assertTrue(GridVocalPanel.resetRowToPreset(project, 0))
        val plain = VocalChain.paramsFor(project.vocalRows[0].preset)
        assertEquals(plain.grit, project.vocalRows[0].params.grit, 0.0001f)
        assertEquals(
            plain.pitchShift, project.vocalRows[0].params.pitchShift, 0.0001
        )
        val params = project.vocalRows[0].params
        assertTrue(GridVocalPanel.applyCorrectionPreset(params, 2))
        assertEquals(1f, params.correctionStrength, 0.0001f)
        assertEquals(0.98f, params.correctionSpeed, 0.0001f)
        assertFalse(GridVocalPanel.applyCorrectionPreset(params, 9))
        assertTrue(GridVocalPanel.applyCleanupEqPreset(params, 1))
        assertEquals(0.45f, params.toneEq, 0.0001f)
        assertFalse(GridVocalPanel.applyCleanupEqPreset(params, -1))
    }

    @Test
    fun syncBothWaysIdentityWinsOverLastClip() {
        val project = project()
        clipOn(project, 0, name = "Lead")
        clipOn(project, 1, file = "harm.wav", name = "Harm")
        // Grid panel opened row 1: its params object IS the global.
        val row1Params = project.vocalRows[1].params
        row1Params.grit = 0.77f
        // Fallback wrongly points at row 0 (last clip) — identity wins.
        val tweaked = GridVocalPanel.applyGlobalTweaks(
            project, VocalPreset.CHOIR, row1Params, fallbackRowIndex = 0
        )
        assertEquals(1, tweaked)
        assertEquals(VocalPreset.CHOIR, project.vocalRows[1].preset)
        assertEquals(VocalPreset.CLEAN, project.vocalRows[0].preset)
        assertEquals(0.77f, project.vocalRows[1].params.grit, 0.0001f)
        // Vocals page copy lands on the fallback row, same object kept.
        val pageParams = VocalParams().apply { space = 0.13f }
        val row0Params = project.vocalRows[0].params
        assertEquals(
            0,
            GridVocalPanel.applyGlobalTweaks(
                project, VocalPreset.ROBOT, pageParams, 0
            )
        )
        assertSame(row0Params, project.vocalRows[0].params)
        assertEquals(0.13f, row0Params.space, 0.0001f)
        // Save/load keeps both rows exact.
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(VocalPreset.ROBOT, loaded.vocalRows[0].preset)
        assertEquals(VocalPreset.CHOIR, loaded.vocalRows[1].preset)
        assertEquals(0.77f, loaded.vocalRows[1].params.grit, 0.0001f)
    }

    // ---- Live changes while playing with the music ----

    @Test
    fun volumeMuteSoloPresetHeardLiveNoRestart() {
        val project = project()
        clipOn(project, 0)
        val audio = mapOf("vox.wav" to tone())
        val session = RenderSession(project, audio)
        session.mode = PlayMode.SONG
        session.forceVocalsAudible = true
        session.seekStep(0.0)
        val before = rmsOf(render(session, 0.4))
        assertTrue("vocals+music sounding: $before", before > 0.05)
        // Volume to zero mid-playback: next blocks drop, no seek.
        project.vocalRows[0].volume = 0f
        VocalGridRows.applyRowToClips(project, project.vocalRows[0])
        val quiet = rmsOf(render(session, 0.4))
        assertTrue("volume live: $quiet < $before", quiet < before * 0.7)
        // Volume back + mute tap: silenced live even under
        // force-play (the mute arrived after playback started).
        project.vocalRows[0].volume = 1f
        project.vocalRows[0].mute = true
        VocalGridRows.applyRowToClips(project, project.vocalRows[0])
        val muted = rmsOf(render(session, 0.4))
        assertTrue("mute live: $muted", muted < before * 0.7)
        // Unmute rejoins in place, still no restart.
        project.vocalRows[0].mute = false
        VocalGridRows.applyRowToClips(project, project.vocalRows[0])
        val back = rmsOf(render(session, 0.4))
        assertTrue("unmute live: $back", back > muted * 1.3)
        // Preset change mid-playback changes the sound.
        val cleanBlock = render(session, 0.3)
        GridVocalPanel.applyPreset(
            project, 0, VocalPreset.ROBOT,
            VocalChain.paramsFor(VocalPreset.ROBOT)
        )
        val robotBlock = render(session, 0.3)
        var diff = 0.0
        for (i in cleanBlock.indices) {
            diff += abs(cleanBlock[i] - robotBlock[i])
        }
        assertTrue("preset live, diff=$diff", diff > 1.0)
        assertTrue("still sounding", rmsOf(robotBlock) > 0.02)
    }

    @Test
    fun sliderTweakLiveAndMusicKeepsPlaying() {
        val project = project()
        clipOn(project, 0)
        val audio = mapOf("vox.wav" to tone())
        // Music-only reference for the same timeline.
        val musicOnly = RenderSession(project, audio).apply {
            mode = PlayMode.SONG
            includeVocalClips = false
            seekStep(0.0)
        }
        render(musicOnly, 0.4)
        val musicRms = rmsOf(render(musicOnly, 0.4))
        val session = RenderSession(project, audio)
        session.mode = PlayMode.SONG
        session.seekStep(0.0)
        render(session, 0.4)
        // Pan hard left live: right channel drops next block.
        project.vocalRows[0].pan = -1f
        VocalGridRows.applyRowToClips(project, project.vocalRows[0])
        val panned = render(session, 0.4)
        var left = 0.0; var right = 0.0
        for (i in panned.indices step 2) {
            left += abs(panned[i]); right += abs(panned[i + 1])
        }
        assertTrue("pan live L=$left R=$right", left > right * 1.2)
        // Vocals side mute live: music alone remains.
        project.vocalsMuted = true
        val after = rmsOf(render(session, 0.4))
        assertTrue(
            "vocals gone live after=${after} music=${musicRms}",
            after < musicRms * 0.5
        )
        // Music keeps playing: the next note onset still lands.
        val nextNote = rmsOf(render(session, 1.0))
        assertTrue(
            "music keeps playing nextNote=${nextNote}",
            nextNote > after * 3
        )
    }

    // ---- Drag-and-drop ----

    @Test
    fun dragSnapGhostValidOverlapInvalid() {
        val project = project()
        val music = project.patterns[0].channels.size
        val a = clipOn(project, 0, durationSteps = 16.0, name = "Lead")
        clipOn(
            project, 1, file = "harm.wav", startStep = 16.0,
            durationSteps = 16.0, name = "Harm"
        )
        // Grabbed 4 steps inside, pointer at step 20 on row 1:
        // lands at 16, overlapping Harm — valid, said plainly.
        val overlap = GridBlockDrag.vocalTarget(
            project, a, music, music + 1, 20, 4, 64
        )
        assertTrue(overlap.valid)
        assertTrue(overlap.overlaps)
        assertEquals(16, overlap.startStep)
        assertTrue(overlap.message.contains("both will sing"))
        // Onto a music row: invalid, plain words.
        val musicRow = GridBlockDrag.vocalTarget(
            project, a, music, 0, 20, 4, 64
        )
        assertFalse(musicRow.valid)
        assertTrue(musicRow.message.contains("vocal row"))
        // Past the edge: invalid.
        val edge = GridBlockDrag.vocalTarget(
            project, a, music, music, 60, 0, 64
        )
        assertFalse(edge.valid)
        // Clean landing.
        val clean = GridBlockDrag.vocalTarget(
            project, a, music, music + 2, 36, 4, 64
        )
        assertTrue(clean.valid)
        assertFalse(clean.overlaps)
        assertEquals(32, clean.startStep)
    }

    @Test
    fun dragDropMoveCopyInvalidUndoShape() {
        val project = project()
        val music = project.patterns[0].channels.size
        val a = clipOn(project, 0, durationSteps = 16.0, name = "Lead")
        val notesBefore = patternNotes(project)
        // Invalid drop changes nothing.
        val bad = GridBlockDrag.vocalTarget(project, a, music, 0, 8, 0, 64)
        assertNull(GridBlockDrag.dropVocal(project, a, bad, copy = false))
        assertEquals(0, GridVocalPanel.rowIndexForBlock(project, a))
        assertEquals(0.0, a.startStep(project), 0.0001)
        // Move to row 2 step 33 (index 32): sounds like that row.
        project.vocalRows[2].preset = VocalPreset.CHOIR
        val target = GridBlockDrag.vocalTarget(
            project, a, music, music + 2, 32, 0, 64
        )
        val words = GridBlockDrag.dropVocal(project, a, target, false)
        assertNotNull(words)
        assertTrue(words!!.contains("Moved"))
        assertEquals(2, GridVocalPanel.rowIndexForBlock(project, a))
        assertEquals(32.0, a.startStep(project), 0.0001)
        assertEquals(VocalPreset.CHOIR, a.preset)
        // Copy mode: original stays, copy lands.
        val copyTarget = GridBlockDrag.vocalTarget(
            project, a, music, music + 1, 0, 0, 64
        )
        val copyWords = GridBlockDrag.dropVocal(
            project, a, copyTarget, copy = true
        )
        assertTrue(copyWords!!.contains("Copied"))
        assertEquals(2, project.vocalClips.size)
        assertEquals(32.0, a.startStep(project), 0.0001)
        assertEquals(notesBefore, patternNotes(project))
        // Save/load exact after drags (autosave shape).
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(2, loaded.vocalClips.size)
        assertEquals(
            32.0,
            loaded.vocalClips.first { it.name == "Lead" }
                .startStep(loaded),
            0.0001
        )
    }

    @Test
    fun dragMusicNoteMoveCopyInvalid() {
        val project = project()
        val pattern = project.patterns[0]
        val note = pattern.channels[0].notes[0]
        note.blockPitch = 3.0
        // Onto a vocal row: invalid.
        val bad = GridBlockDrag.noteTarget(
            pattern, pattern.channels.size, 4, 64, exclude = note
        )
        assertFalse(bad.valid)
        assertNull(GridBlockDrag.dropNote(pattern, 0, note, bad, false))
        assertTrue(note in pattern.channels[0].notes)
        // Move to channel 1 step 5, adjustments ride along.
        val target = GridBlockDrag.noteTarget(
            pattern, 1, 4, 64, exclude = note
        )
        assertTrue(target.valid)
        val words = GridBlockDrag.dropNote(pattern, 0, note, target, false)
        assertTrue(words!!.contains("Moved"))
        assertTrue(note in pattern.channels[1].notes)
        assertEquals(4.0, note.startStep, 0.0001)
        assertEquals(3.0, note.blockPitch, 0.0001)
        // Copy onto an occupied square: overlap said plainly.
        val clash = GridBlockDrag.noteTarget(
            pattern, 0, 16, 64, exclude = note
        )
        assertTrue(clash.valid)
        assertTrue(clash.overlaps)
        val before = pattern.channels[0].notes.size
        GridBlockDrag.dropNote(pattern, 1, note, clash, copy = true)
        assertEquals(before + 1, pattern.channels[0].notes.size)
        assertTrue("original stays", note in pattern.channels[1].notes)
    }

    @Test
    fun combinationDragThenPanelThenLiveThenSave() {
        val project = project()
        val music = project.patterns[0].channels.size
        val a = clipOn(project, 0, durationSteps = 32.0, name = "Lead")
        val notesBefore = patternNotes(project)
        // Drag to row 1, open its panel, preset + sliders, play:
        // every step heard live, pattern manual-only throughout.
        val target = GridBlockDrag.vocalTarget(
            project, a, music, music + 1, 0, 0, 64
        )
        assertNotNull(GridBlockDrag.dropVocal(project, a, target, false))
        val rowIndex = GridVocalPanel.rowIndexForBlock(project, a)
        assertEquals(1, rowIndex)
        GridVocalPanel.applyPreset(
            project, rowIndex, VocalPreset.HELLEKTRO_SCREAM,
            VocalChain.paramsFor(VocalPreset.HELLEKTRO_SCREAM)
        )
        project.vocalRows[rowIndex].params.space = 0.9f
        project.vocalRows[rowIndex].volume = 0.8f
        VocalGridRows.applyRowToClips(
            project, project.vocalRows[rowIndex]
        )
        val session = RenderSession(project, mapOf("vox.wav" to tone()))
        session.mode = PlayMode.SONG
        session.seekStep(0.0)
        assertTrue(rmsOf(render(session, 0.5)) > 0.02)
        project.vocalRows[rowIndex].mute = true
        VocalGridRows.applyRowToClips(
            project, project.vocalRows[rowIndex]
        )
        val muted = rmsOf(render(session, 0.5))
        project.vocalRows[rowIndex].mute = false
        VocalGridRows.applyRowToClips(
            project, project.vocalRows[rowIndex]
        )
        assertTrue(rmsOf(render(session, 0.5)) > muted)
        assertEquals(notesBefore, patternNotes(project))
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(
            VocalPreset.HELLEKTRO_SCREAM, loaded.vocalRows[1].preset
        )
        assertEquals(0.9f, loaded.vocalRows[1].params.space, 0.0001f)
    }
}
