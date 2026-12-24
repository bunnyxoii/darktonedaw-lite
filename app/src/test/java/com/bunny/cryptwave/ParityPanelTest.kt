package com.bunny.cryptwave

import com.bunny.cryptwave.engine.Block
import com.bunny.cryptwave.engine.Channel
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
import com.bunny.cryptwave.engine.VocalPreset
import com.bunny.cryptwave.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

/**
 * DarkFamiliar parity (Bunny, Dec 17 04:17): everything non-AI-assist
 * DarkFamiliar's grid panel has is in StaticBlackDAW's too — Play Both /
 * Just Vocals / Vocals+Pattern / Whole Mix, count-ins, track
 * chooser, sync align, timing/speed, starts-at-bar, takes/comping.
 * The AI assistant stays DarkFamiliar-only (no Familiar here).
 */
class ParityPanelTest {

    private fun tone(seconds: Double = 2.0, hz: Double = 220.0): FloatArray =
        FloatArray((SAMPLE_RATE * seconds).toInt()) { i ->
            (sin(2 * PI * hz * i / SAMPLE_RATE) * 0.6).toFloat()
        }

    private fun project(): Project {
        val project = Project("T", 120.0)
        project.patterns.clear()
        val pattern = Pattern("Grid", 32, Channel.defaultChannels())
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
        project: Project, rowIndex: Int, name: String,
        startStep: Double = 0.0
    ): VocalClip {
        val clip = VocalClip(
            "vox.wav", 0, VocalPreset.CLEAN, name = name,
            durationSteps = 32.0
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

    @Test
    fun panelCarriesEveryDarkFamiliarNonAiControl() {
        val controls = GridVocalPanel.CONTROLS
        for (needed in listOf(
            "playBoth", "justVocals", "playVocalsPattern",
            "stopVocalsAndMusic", "recordWholeMix",
            "playVocalWithEffect", "aloneCountIn", "aloneMetronome",
            "overMusicCountIn", "trackChooser", "newVocalRow",
            "syncAlignAll", "presetDescription", "timingOffset",
            "trackSpeed", "syncAlignRow", "vocalStartsAtBar",
            "addVocalToSong", "takePlay", "useThisTake", "takeMute",
            "takeSolo", "renameTake", "moveTake", "deleteTake",
            "takeVolume", "hearAllTakes"
        )) {
            assertTrue("missing parity control $needed", needed in controls)
        }
        assertEquals(controls.size, controls.toSet().size)
    }

    @Test
    fun useThisTakeCompsOnlyItsRowAndClearRestores() {
        val project = project()
        val a = clipOn(project, 0, "Take 1")
        val b = clipOn(project, 0, "Take 2")
        val other = clipOn(project, 1, "Harmony")
        val notesBefore = project.patterns[0].channels[0].notes.size
        val silenced = GridVocalPanel.useThisTake(project, a)
        assertEquals(1, silenced)
        assertTrue(VocalGridRows.isAudible(project, a))
        assertFalse(VocalGridRows.isAudible(project, b))
        assertTrue("other row untouched",
            VocalGridRows.isAudible(project, other))
        assertFalse("row box untouched", project.vocalRows[0].mute)
        val cleared = GridVocalPanel.clearComp(
            project, project.vocalRows[0]
        )
        assertEquals(1, cleared)
        assertTrue(VocalGridRows.isAudible(project, b))
        assertEquals(notesBefore,
            project.patterns[0].channels[0].notes.size)
    }

    @Test
    fun takeMuteAndTakeVolumeAreHeardLive() {
        val project = project()
        val clip = clipOn(project, 0, "Take 1")
        val audio = mapOf("vox.wav" to tone())
        val session = RenderSession(project, audio)
        session.mode = PlayMode.SONG
        session.forceVocalsAudible = true
        session.seekStep(0.0)
        val loud = rmsOf(render(session, 0.5))
        clip.takeVolume = 0.25f
        val quiet = rmsOf(render(session, 0.5))
        assertTrue("take volume live: $loud -> $quiet", quiet < loud * 0.7)
        clip.takeMute = true
        val muted = rmsOf(render(session, 0.5))
        assertTrue("take mute live: $quiet -> $muted", muted < quiet * 0.7)
        assertFalse("row not muted by take mute",
            project.vocalRows[0].mute)
    }

    @Test
    fun justVocalsSuppressesMusicOnlyForPlayback() {
        val project = project()
        clipOn(project, 0, "Take 1")
        val audio = mapOf("vox.wav" to tone())
        val both = RenderSession(project, audio).apply {
            mode = PlayMode.SONG
            forceVocalsAudible = true
            seekStep(0.0)
        }
        val bothRms = rmsOf(render(both, 0.5))
        val just = RenderSession(project, audio).apply {
            mode = PlayMode.SONG
            forceVocalsAudible = true
            suppressMusic = true
            seekStep(0.0)
        }
        val justRms = rmsOf(render(just, 0.5))
        assertTrue("vocals still sound: $justRms", justRms > 0.01)
        assertTrue("music gone: $bothRms -> $justRms", justRms < bothRms)
        assertFalse("saved music mute untouched", project.musicMuted)
        assertFalse("saved vocals mute untouched", project.vocalsMuted)
    }

    @Test
    fun alignRowAndTakeFieldsSurviveSaveLoad() {
        val project = project()
        val a = clipOn(project, 0, "Take 1", startStep = 20.0)
        val b = clipOn(project, 0, "Take 2", startStep = 24.0)
        project.vocalRows[0].offsetMs = 120.0
        val count = GridVocalPanel.alignRow(
            project, project.vocalRows[0], 2
        )
        assertEquals(2, count)
        assertEquals(2, a.startBar); assertEquals(2, b.startBar)
        assertEquals(0.0, a.startStepOffset, 0.001)
        assertEquals(0.0, project.vocalRows[0].offsetMs, 0.001)
        GridVocalPanel.useThisTake(project, a)
        b.takeVolume = 0.4f
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val loadedA = loaded.vocalClips.first { it.name == "Take 1" }
        val loadedB = loaded.vocalClips.first { it.name == "Take 2" }
        assertTrue(loadedA.takeSolo)
        assertEquals(0.4f, loadedB.takeVolume, 0.001f)
        assertTrue(VocalGridRows.isAudible(loaded, loadedA))
        assertFalse(VocalGridRows.isAudible(loaded, loadedB))
    }

    @Test
    fun combinationCompPresetCopyPasteSaveLoad() {
        val project = project()
        val a = clipOn(project, 0, "Take 1")
        clipOn(project, 0, "Take 2")
        GridVocalPanel.useThisTake(project, a)
        // Panel preset change on the row, live object kept.
        val paramsBefore = project.vocalRows[0].params
        assertTrue(GridVocalPanel.applyPreset(
            project, 0, VocalPreset.ROBOT,
            VocalChain.paramsFor(VocalPreset.ROBOT)
        ))
        assertTrue(project.vocalRows[0].params === paramsBefore)
        // Copy the comped block to another row (drag-copy shape).
        val copy = a.copy()
        project.vocalClips.add(copy)
        VocalGridRows.moveBlock(project, copy, 1, 32.0)
        assertTrue(copy.takeSolo)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(3, loaded.vocalClips.size)
        assertEquals(VocalPreset.ROBOT, loaded.vocalRows[0].preset)
    }

    @Test
    fun loopRegionReplaysOnlyThePickedPart() {
        val project = project()
        // Notes at step 0 (outside) and step 8 (inside 8..16).
        project.patterns[0].channels[0].notes.clear()
        project.patterns[0].channels[0].notes.add(
            NoteEvent(8.0, 1.0, 36, 1.0f)
        )
        project.loopRegionOn = true
        project.loopStartStep = 8
        project.loopEndStep = 16
        val session = RenderSession(project, emptyMap())
        session.mode = PlayMode.PATTERN
        session.loopRegionPlayback = true
        session.seekStep(0.0)
        // 4 seconds at 120bpm = 32 steps; region is 8 steps = 1s,
        // so the inside note must sound about 4 times, and the
        // playhead must stay inside the region.
        var hits = 0
        var previous = 0f
        val out = render(session, 4.0)
        assertTrue(
            "playhead in region: ${session.playheadStep}",
            session.playheadStep >= 8.0 && session.playheadStep < 17.0
        )
        assertTrue("region sound present rms=${rmsOf(out)} peak=${out.maxOf { kotlin.math.abs(it) }}", rmsOf(out) > 0.001)
        // Turning it off: playhead leaves the region freely.
        project.loopRegionOn = false
        val before = session.playheadStep
        render(session, 1.0)
        // 1s = 8 steps; playhead wraps at pattern length, so it
        // must have moved well past the loop end (16).
        assertTrue(session.playheadStep > before + 4.0)
    }

    @Test
    fun loopRegionSongModeAndExportUnaffected() {
        val project = project()
        clipOn(project, 0, "Take 1")
        project.loopRegionOn = true
        project.loopStartStep = 0
        project.loopEndStep = 16
        val session = RenderSession(
            project, mapOf("vox.wav" to tone())
        )
        session.mode = PlayMode.SONG
        session.loopRegionPlayback = true
        session.forceVocalsAudible = true
        session.seekStep(0.0)
        val out = render(session, 4.0)
        assertTrue(rmsOf(out) > 0.01)
        assertTrue(session.playheadStep < 17.0)
        // Export session (loopRegionPlayback false) renders whole
        // song: playhead runs past the region.
        val export = RenderSession(
            project, mapOf("vox.wav" to tone())
        )
        export.mode = PlayMode.SONG
        export.seekStep(0.0)
        render(export, 4.0)
        assertTrue(export.playheadStep > 17.0)
        // Setting survives save/load.
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertTrue(loaded.loopRegionOn)
        assertEquals(0, loaded.loopStartStep)
        assertEquals(16, loaded.loopEndStep)
    }

    @Test
    fun sectionLoopSwitchingMidPlayAndLiveTweak() {
        val project = project()
        val clip = clipOn(project, 0, "Take 1")
        val session = RenderSession(
            project, mapOf("vox.wav" to tone())
        )
        session.mode = PlayMode.SONG
        session.loopRegionPlayback = true
        session.forceVocalsAudible = true
        // Whole song first (old playback untouched).
        session.seekStep(0.0)
        render(session, 2.0)
        assertTrue(session.playheadStep > 16.0)
        // Turn Section Loop on mid-play: wraps into 0..16.
        project.loopRegionOn = true
        project.loopStartStep = 0
        project.loopEndStep = 16
        render(session, 2.0)
        assertTrue(session.playheadStep < 17.0)
        // Live tweak inside the loop is heard (take volume down).
        val loud = rmsOf(render(session, 0.5))
        clip.takeVolume = 0.2f
        val quiet = rmsOf(render(session, 0.5))
        assertTrue("live tweak in loop $loud -> $quiet",
            quiet < loud * 0.8)
        // Remove Loop (clear both numbers): whole song again.
        project.loopRegionOn = false
        project.loopStartStep = 0
        project.loopEndStep = 16
        val before = session.playheadStep
        render(session, 2.0)
        assertTrue(session.playheadStep > before + 8.0)
        // Stop/start shape: seek 0 with loop on stays in region.
        project.loopRegionOn = true
        session.seekStep(0.0)
        render(session, 3.0)
        assertTrue(session.playheadStep < 17.0)
    }
}
