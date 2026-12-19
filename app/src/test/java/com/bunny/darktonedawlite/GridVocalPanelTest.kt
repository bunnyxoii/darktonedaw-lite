package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.DistortionType
import com.bunny.darktonedawlite.engine.Engine
import com.bunny.darktonedawlite.engine.GridClipboard
import com.bunny.darktonedawlite.engine.GridSelection
import com.bunny.darktonedawlite.engine.MusicFingerprint
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.PlayMode
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.ProjectIO
import com.bunny.darktonedawlite.engine.RenderSession
import com.bunny.darktonedawlite.engine.SAMPLE_RATE
import com.bunny.darktonedawlite.engine.UserVocalPreset
import com.bunny.darktonedawlite.engine.VocalChain
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalGridRows
import com.bunny.darktonedawlite.engine.VocalParams
import com.bunny.darktonedawlite.engine.VocalPreset
import com.bunny.darktonedawlite.engine.bakeAdjustedVocal
import com.bunny.darktonedawlite.engine.peakOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

/**
 * v2.3.6: the FULL Vocals-page panel on the Grid. Selecting a
 * vocal row/block shapes that row with every adjustment (36
 * presets, pitch/tone, macros, distortion, reverb/delay/EQ, the
 * whole rack, vol/pan, Save Vocals This Way, My Vocals). Every
 * change applies immediately and is heard live with the music —
 * no apply button, no restarting playback. The Vocals page and
 * the grid panel are the same row/settings, synced both ways;
 * the pattern only ever changes by hand.
 */
class GridVocalPanelTest {

    private fun sine(seconds: Double, hz: Double = 220.0): FloatArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(n) {
            (sin(2.0 * Math.PI * hz * it / SAMPLE_RATE) * 0.5).toFloat()
        }
    }

    private fun song(): Project {
        val pattern = Pattern("Grid", 32)
        for (step in listOf(0, 4, 8, 12, 16, 20, 24, 28)) {
            pattern.channels[0].notes.add(NoteEvent(step.toDouble(), 1.0, 36, 0.8f))
        }
        pattern.channels[5].notes.add(NoteEvent(0.0, 2.0, 38, 0.8f))
        val project = Project(
            name = "Panel", bpm = 120.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0), Block(0, 2), Block(0, 4))
        )
        VocalGridRows.ensureDefaultRows(project)
        for (track in project.vocalTracks) {
            track.preset = VocalPreset.CLEAN
            track.params = VocalChain.paramsFor(VocalPreset.CLEAN)
                .apply { space = 0f }
            track.volume = 0.9f; track.pan = 0f
            track.mute = false; track.solo = false
        }
        return project
    }

    private fun block(
        project: Project, row: Int, startStep: Double,
        file: String = "take.wav", durationSteps: Double = 32.0
    ): VocalClip {
        val track = project.vocalTracks[row]
        val clip = VocalClip(
            file, 0, track.preset, 0.9f, track.params.copy(),
            trackId = track.id, durationSteps = durationSteps
        )
        VocalGridRows.setBlockStartStep(project, clip, startStep)
        project.vocalClips.add(clip)
        return clip
    }

    private fun render(session: RenderSession, seconds: Double): FloatArray {
        val total = (seconds * SAMPLE_RATE).toInt()
        val out = FloatArray(total * 2)
        var done = 0
        while (done < total) {
            val n = minOf(4096, total - done)
            session.renderBlock(n).copyInto(out, done * 2)
            done += n
        }
        return out
    }

    private fun diff(a: FloatArray, b: FloatArray): Double {
        var sum = 0.0
        for (i in 0 until minOf(a.size, b.size)) sum += abs(a[i] - b[i])
        return sum / maxOf(1, minOf(a.size, b.size))
    }

    private fun wildParams(): VocalParams = VocalParams(
        cluster = 0.61f, grit = 0.62f, metal = 0.63f, space = 0.64f,
        monster = 0.65f, words = 0.66f, pitchShift = 5.0,
        formantShift = -3.0, toneEq = 0.7f, distortionAmount = 0.8f,
        distortionType = DistortionType.FUZZ, correctionStrength = 0.9f,
        correctionSpeed = 0.8f, correctionKey = 7, correctionMinor = false,
        harmonizer = 0.4f, flanger = 0.3f, phaser = 0.35f,
        gateAmount = 0.2f, deEss = 0.45f, breathReduce = 0.25f,
        humRemove = 0.55f, clickReduce = 0.15f, telephone = 0.1f,
        megaphone = 0.12f, whisperEnhance = 0.5f, growlEnhance = 0.6f,
        reverse = false, stutter = 0.22f, vocoderAmount = 0.33f,
        normalize = true
    )

    @Test
    fun panelApplySyncsRowAndEveryBlockOnly() {
        val project = song()
        val a1 = block(project, 0, 0.0)
        val a2 = block(project, 0, 32.0, file = "take2.wav")
        val b1 = block(project, 1, 0.0, file = "harm.wav")
        val params = wildParams()
        val synced = VocalGridRows.applyPanelSettings(
            project, project.vocalTracks[0], VocalPreset.CYBER_DEMON, params)
        assertEquals(2, synced)
        val row = project.vocalTracks[0]
        assertEquals(VocalPreset.CYBER_DEMON, row.preset)
        assertEquals(0.61f, row.params.cluster)
        for (clip in listOf(a1, a2)) {
            assertEquals(VocalPreset.CYBER_DEMON, clip.preset)
            assertEquals(0.8f, clip.params.distortionAmount)
            assertEquals(5.0, clip.params.pitchShift, 0.0)
            assertEquals(DistortionType.FUZZ, clip.params.distortionType)
        }
        // Other row untouched, plainly per-row.
        assertEquals(VocalPreset.CLEAN, project.vocalTracks[1].preset)
        assertEquals(VocalPreset.CLEAN, b1.preset)
        assertNotEquals(0.61f, b1.params.cluster)
        // Copies are independent: later slider moves cannot leak
        // into a block or another row through a shared object.
        params.cluster = 0.01f
        row.params.grit = 0.02f
        assertEquals(0.61f, a1.params.cluster)
        assertEquals(0.62f, a1.params.grit)
    }

    @Test
    fun all48PresetsApplyThroughPanel() {
        assertEquals(58, VocalPreset.values().size) // 48 + 10 Voice Pitcher (3.24)
        val project = song()
        val clip = block(project, 2, 0.0)
        for (preset in VocalPreset.values()) {
            val params = VocalChain.paramsFor(preset)
            VocalGridRows.applyPanelSettings(
                project, project.vocalTracks[2], preset, params)
            assertEquals(preset, project.vocalTracks[2].preset)
            assertEquals(preset, clip.preset)
            assertEquals(params.cluster, clip.params.cluster)
            assertEquals(params.pitchShift, clip.params.pitchShift, 0.0)
        }
    }

    @Test
    fun everyPanelBoxRoundTripsSaveLoad() {
        val project = song()
        val clip = block(project, 0, 0.0)
        project.vocalTracks[0].volume = 0.77f
        project.vocalTracks[0].pan = -0.4f
        project.vocalTracks[0].offsetMs = 35.0
        project.vocalTracks[0].speed = 1.1
        VocalGridRows.applyPanelSettings(
            project, project.vocalTracks[0],
            VocalPreset.HIGH_TERROR_SCREAM, wildParams())
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val row = loaded.vocalTracks[0]
        val loadedClip = loaded.vocalClips.first { it.trackId == row.id }
        for (p in listOf(row.params, loadedClip.params)) {
            assertEquals(0.61f, p.cluster); assertEquals(0.62f, p.grit)
            assertEquals(0.63f, p.metal); assertEquals(0.64f, p.space)
            assertEquals(0.65f, p.monster); assertEquals(0.66f, p.words)
            assertEquals(5.0, p.pitchShift, 0.0)
            assertEquals(-3.0, p.formantShift, 0.0)
            assertEquals(0.7f, p.toneEq)
            assertEquals(0.8f, p.distortionAmount)
            assertEquals(DistortionType.FUZZ, p.distortionType)
            assertEquals(0.9f, p.correctionStrength)
            assertEquals(0.8f, p.correctionSpeed)
            assertEquals(7, p.correctionKey); assertFalse(p.correctionMinor)
            assertEquals(0.4f, p.harmonizer); assertEquals(0.3f, p.flanger)
            assertEquals(0.35f, p.phaser); assertEquals(0.2f, p.gateAmount)
            assertEquals(0.45f, p.deEss); assertEquals(0.25f, p.breathReduce)
            assertEquals(0.55f, p.humRemove); assertEquals(0.15f, p.clickReduce)
            assertEquals(0.1f, p.telephone); assertEquals(0.12f, p.megaphone)
            assertEquals(0.5f, p.whisperEnhance)
            assertEquals(0.6f, p.growlEnhance)
            assertEquals(0.22f, p.stutter); assertEquals(0.33f, p.vocoderAmount)
            assertTrue(p.normalize)
        }
        assertEquals(VocalPreset.HIGH_TERROR_SCREAM, row.preset)
        assertEquals(0.77f, row.volume); assertEquals(-0.4f, row.pan)
        assertEquals(35.0, row.offsetMs, 0.0)
        assertEquals(1.1, row.speed, 0.0)
        assertEquals(clip.fileName, loadedClip.fileName)
    }

    @Test
    fun switchingRowsKeepsEachRowsPanel() {
        val project = song()
        block(project, 0, 0.0); block(project, 1, 0.0, file = "h.wav")
        VocalGridRows.applyPanelSettings(
            project, project.vocalTracks[0], VocalPreset.ROBOT,
            VocalChain.paramsFor(VocalPreset.ROBOT).apply { metal = 0.9f })
        VocalGridRows.applyPanelSettings(
            project, project.vocalTracks[1], VocalPreset.CHOIR,
            VocalChain.paramsFor(VocalPreset.CHOIR).apply { space = 0.9f })
        // "Switch back": row 0 still exactly as left (Vocals page
        // reads the same track the grid panel wrote, and back).
        assertEquals(VocalPreset.ROBOT, project.vocalTracks[0].preset)
        assertEquals(0.9f, project.vocalTracks[0].params.metal)
        assertEquals(VocalPreset.CHOIR, project.vocalTracks[1].preset)
        assertEquals(0.9f, project.vocalTracks[1].params.space)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(VocalPreset.ROBOT, loaded.vocalTracks[0].preset)
        assertEquals(VocalPreset.CHOIR, loaded.vocalTracks[1].preset)
    }

    @Test
    fun moveCopyPasteBlockAdoptsDestinationRowVoice() {
        val project = song()
        val pattern = project.patterns[0]
        VocalGridRows.applyPanelSettings(
            project, project.vocalTracks[0], VocalPreset.ROBOT,
            VocalChain.paramsFor(VocalPreset.ROBOT).apply { metal = 0.95f })
        VocalGridRows.applyPanelSettings(
            project, project.vocalTracks[1], VocalPreset.CHOIR,
            VocalChain.paramsFor(VocalPreset.CHOIR).apply { space = 0.95f })
        val clip = block(project, 0, 0.0)
        // Copy to row 2: lands with row 2's voice, source kept.
        val copy = VocalGridRows.copyBlock(
            project, clip, project.vocalTracks[1].id, 16.0)!!
        assertEquals(VocalPreset.CHOIR, copy.preset)
        assertEquals(0.95f, copy.params.space)
        assertEquals(VocalPreset.ROBOT, clip.preset)
        // Move original to row 3 (clean): adopts clean.
        assertTrue(VocalGridRows.moveBlock(
            project, clip, project.vocalTracks[2].id, 0.0))
        assertEquals(VocalPreset.CLEAN, clip.preset)
        // Highlight-copy/paste onto row 1: adopts row 1's voice.
        val vocalRow2 = pattern.channels.size + 1
        val clipboard = GridClipboard.copy(
            project, pattern, GridSelection(vocalRow2, vocalRow2, 16, 31))
        val result = GridClipboard.paste(
            project, pattern, clipboard, pattern.channels.size, 32)
        assertEquals(1, result.blocks)
        val pasted = VocalGridRows.blocksOnRow(
            project, project.vocalTracks[0].id).last()
        assertEquals(VocalPreset.ROBOT, pasted.preset)
        assertEquals(0.95f, pasted.params.metal)
    }

    @Test
    fun duplicateRowCopiesPanelThenIndependent() {
        val project = song()
        block(project, 0, 0.0)
        VocalGridRows.applyPanelSettings(
            project, project.vocalTracks[0], VocalPreset.GRAVE_CHOIR,
            wildParams())
        val dup = VocalGridRows.duplicateVocalRow(
            project, project.vocalTracks[0].id, copyBlocks = true)!!
        assertEquals(VocalPreset.GRAVE_CHOIR, dup.preset)
        assertEquals(0.61f, dup.params.cluster)
        assertEquals(1, VocalGridRows.blocksOnRow(project, dup.id).size)
        VocalGridRows.applyPanelSettings(
            project, dup, VocalPreset.CLEAN,
            VocalChain.paramsFor(VocalPreset.CLEAN))
        assertEquals(VocalPreset.GRAVE_CHOIR, project.vocalTracks[0].preset)
        assertEquals(0.61f, project.vocalTracks[0].params.cluster)
    }

    @Test
    fun myPresetAndSaveVocalsThisWayBake() {
        val project = song()
        block(project, 0, 0.0)
        // Save My Version: a named user preset inside the song.
        project.userVocalPresets.add(
            UserVocalPreset("My scream", VocalPreset.CYBER_DEMON, wildParams()))
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(1, loaded.userVocalPresets.size)
        assertEquals("My scream", loaded.userVocalPresets[0].name)
        // Applying it through the panel syncs row + blocks.
        val mine = loaded.userVocalPresets[0]
        VocalGridRows.applyPanelSettings(
            loaded, loaded.vocalTracks[0], mine.basePreset, mine.params)
        assertEquals(0.8f, loaded.vocalClips[0].params.distortionAmount)
        // Save Vocals This Way bake: adjusted audio is real,
        // non-silent, and different from the clean original.
        val input = sine(1.0)
        val baked = bakeAdjustedVocal(
            input, VocalPreset.CYBER_DEMON, wildParams(), 120.0)
        val clean = bakeAdjustedVocal(
            input, VocalPreset.CLEAN,
            VocalChain.paramsFor(VocalPreset.CLEAN).apply { space = 0f },
            120.0)
        assertTrue(peakOf(baked) > 0.05f)
        assertTrue(diff(baked, clean) > 0.001)
    }

    @Test
    fun livePanelChangeHeardWithoutRestart() {
        // Control: clean the whole way. Live: same song, panel
        // slammed mid-playback, NO seek/restart/new session.
        fun run(changeMidway: Boolean): Pair<FloatArray, Double> {
            val project = song()
            block(project, 0, 0.0, durationSteps = 64.0)
            val session = RenderSession(
                project, mapOf("take.wav" to sine(6.0)))
            session.mode = PlayMode.SONG
            session.loopSong = false
            session.seekStep(0.0)
            render(session, 1.0)
            val stepBefore = session.playheadStep
            if (changeMidway) {
                VocalGridRows.applyPanelSettings(
                    project, project.vocalTracks[0],
                    VocalPreset.CYBER_DEMON, wildParams())
                project.vocalTracks[0].volume = 0.5f
                project.vocalTracks[0].pan = 0.8f
            }
            val after = render(session, 1.0)
            // Playhead only ever moved forward: no restart.
            assertTrue(session.playheadStep > stepBefore)
            return after to session.playheadStep
        }
        val fingerprintProject = song()
        val fingerprint = MusicFingerprint.of(fingerprintProject)
        val (control, controlStep) = run(false)
        val (live, liveStep) = run(true)
        assertEquals(controlStep, liveStep, 0.001)
        assertTrue("live change must be audible, diff=${diff(control, live)}",
            diff(control, live) > 0.001)
        assertEquals(fingerprint, MusicFingerprint.of(fingerprintProject))
    }

    @Test
    fun livePresetVolPanMuteSoloImmediate() {
        val project = song()
        block(project, 0, 0.0, durationSteps = 96.0)
        val session = RenderSession(
            project, mapOf("take.wav" to sine(8.0)))
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.muteInstruments = true // vocals only, hear the row
        session.seekStep(0.0)
        val clean = render(session, 0.75)
        assertTrue(peakOf(clean) > 0.05f)
        // Preset change mid-playback.
        VocalGridRows.applyPanelSettings(
            project, project.vocalTracks[0], VocalPreset.ROBOT,
            VocalChain.paramsFor(VocalPreset.ROBOT).apply { space = 0f })
        val robot = render(session, 0.75)
        assertTrue(diff(clean, robot) > 0.0005)
        // Pan hard left: right channel drops away immediately.
        project.vocalTracks[0].pan = -1f
        val left = render(session, 0.5)
        var l = 0.0; var r = 0.0
        for (i in left.indices step 2) {
            l += abs(left[i]); r += abs(left[i + 1])
        }
        assertTrue("pan left l=$l r=$r", l > r * 3)
        project.vocalTracks[0].pan = 0f
        // Mute: next chunk silent; unmute: sounds again, same run.
        project.vocalTracks[0].mute = true
        val muted = render(session, 0.5)
        assertTrue("muted peak ${peakOf(muted)}", peakOf(muted) < 0.02f)
        project.vocalTracks[0].mute = false
        val back = render(session, 0.5)
        assertTrue(peakOf(back) > 0.05f)
        // Volume to zero and back, same run.
        project.vocalTracks[0].volume = 0f
        assertTrue(peakOf(render(session, 0.5)) < 0.02f)
        project.vocalTracks[0].volume = 0.9f
        assertTrue(peakOf(render(session, 0.5)) > 0.05f)
    }

    @Test
    fun adjustWhileNewTakeLandsPatternUntouched() {
        // Recording itself is mic/UI; the engine side of
        // adjust-while-recording is: a take lands on the row
        // mid-playback while panel boxes move, music untouched.
        val project = song()
        block(project, 0, 0.0, durationSteps = 64.0)
        val fingerprint = MusicFingerprint.of(project)
        val session = RenderSession(
            project, mapOf("take.wav" to sine(6.0), "new.wav" to sine(6.0, 330.0)))
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.seekStep(0.0)
        render(session, 1.0)
        // New take lands at step 16 (2 s) on row 2 while playing,
        // and row 1's panel is adjusted at the same time.
        block(project, 1, 16.0, file = "new.wav", durationSteps = 32.0)
        VocalGridRows.applyPanelSettings(
            project, project.vocalTracks[0], VocalPreset.CYBER_DEMON,
            wildParams())
        val after = render(session, 2.0)
        assertTrue(peakOf(after) > 0.05f)
        assertEquals(fingerprint, MusicFingerprint.of(project))
    }

    @Test
    fun exportAndStemsCarryPanelSettings() {
        fun rendered(wild: Boolean): Pair<FloatArray, FloatArray> {
            val project = song()
            block(project, 0, 0.0, durationSteps = 32.0)
            if (wild) {
                VocalGridRows.applyPanelSettings(
                    project, project.vocalTracks[0],
                    VocalPreset.CYBER_DEMON, wildParams())
            }
            val audio = mapOf("take.wav" to sine(4.0))
            val mix = Engine.renderProject(project, audio)
            val stem = Engine.renderVocalTrackStem(
                project, project.vocalTracks[0].id, audio)
            return mix to stem
        }
        val (cleanMix, cleanStem) = rendered(false)
        val (wildMix, wildStem) = rendered(true)
        assertTrue(peakOf(wildMix) > 0.05f)
        assertTrue(diff(cleanMix, wildMix) > 0.001)
        assertTrue(diff(cleanStem, wildStem) > 0.001)
        // An empty row's stem stays silent.
        val project = song()
        block(project, 0, 0.0)
        val empty = Engine.renderVocalTrackStem(
            project, project.vocalTracks[2].id,
            mapOf("take.wav" to sine(2.0)))
        assertTrue(peakOf(empty) < 0.001f)
    }

    @Test
    fun oldSongLoadsThenPanelWorks() {
        val old = Project(name = "Old", bpm = 140.0)
        old.patterns[0].channels[0].notes.add(NoteEvent(0.0, 1.0, 36, 0.9f))
        val track = com.bunny.darktonedawlite.engine.TrackMix
            .ensureTracks(old).first()
        track.name = "Lead"
        track.preset = VocalPreset.ROBOT
        track.params = VocalChain.paramsFor(VocalPreset.ROBOT)
        old.vocalClips.add(
            VocalClip("old.wav", 1, VocalPreset.ROBOT, 0.8f,
                track.params.copy(), trackId = track.id))
        val json = ProjectIO.save(old)
            .replace(Regex(", \"stepOffset\": [0-9.]+"), "")
            .replace(Regex(", \"durationSteps\": [0-9.]+"), "")
            .replace(Regex(", \"trimStart\": [0-9.]+"), "")
            .replace(Regex(", \"trimEnd\": -?[0-9.]+"), "")
        val loaded = ProjectIO.load(json)
        assertEquals(3, loaded.vocalTracks.size)
        assertEquals("Lead", loaded.vocalTracks[0].name)
        val synced = VocalGridRows.applyPanelSettings(
            loaded, loaded.vocalTracks[0], VocalPreset.CHOIR, wildParams())
        assertEquals(1, synced)
        assertEquals(VocalPreset.CHOIR, loaded.vocalClips[0].preset)
        assertEquals(1, loaded.patterns[0].channels[0].notes.size)
    }
}
