package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.GridClipboard
import com.bunny.darktonedawlite.engine.GridDrag
import com.bunny.darktonedawlite.engine.GridSelection
import com.bunny.darktonedawlite.engine.MusicFingerprint
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.PlayMode
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.ProjectIO
import com.bunny.darktonedawlite.engine.RenderSession
import com.bunny.darktonedawlite.engine.SAMPLE_RATE
import com.bunny.darktonedawlite.engine.VocalChain
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalGridRows
import com.bunny.darktonedawlite.engine.VocalPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

/**
 * v2.3.6 Loop Region (Bunny Dec 17: "select 2 numbers at the top
 * and it just replay the part in-between them over and over").
 * Playback loops only between the two grid numbers, music and
 * vocals together; live number changes; Off restores whole;
 * saved with the song; old songs load off; pattern untouched.
 */
class LoopRegionTest {

    private fun song(): Project {
        val pattern = Pattern("Grid", 32)
        // Kick on every step so onsets mark time exactly.
        for (step in 0 until 32) {
            pattern.channels[0].notes.add(
                NoteEvent(step.toDouble(), 0.5, 36, 0.9f))
        }
        val project = Project(
            name = "Loop", bpm = 120.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0), Block(0, 2))
        )
        VocalGridRows.ensureDefaultRows(project)
        for (track in project.vocalTracks) {
            track.preset = VocalPreset.CLEAN
            track.params = VocalChain.paramsFor(VocalPreset.CLEAN)
                .apply { space = 0f }
            track.mute = false; track.solo = false
        }
        return project
    }

    private fun renderSteps(
        session: RenderSession, steps: Double
    ): FloatArray {
        val total = (steps * session.samplesPerStep()).toInt()
        val out = FloatArray(total * 2)
        var done = 0
        while (done < total) {
            val n = minOf(1024, total - done)
            session.renderBlock(n).copyInto(out, done * 2)
            done += n
        }
        return out
    }

    private fun peak(a: FloatArray, from: Int, to: Int): Float {
        var p = 0f
        for (i in from until minOf(to, a.size)) p = maxOf(p, abs(a[i]))
        return p
    }

    @Test
    fun loopWrapsExactlyAndPlayheadStaysInRegion() {
        val project = song()
        project.loopRegionOn = true
        project.loopRegionStartStep = 8
        project.loopRegionEndStep = 16
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.seekStep(0.0)
        // 24 steps of audio = 3 region cycles exactly.
        renderSteps(session, 24.0)
        assertTrue(
            "playhead ${session.playheadStep} inside [8,16)",
            session.playheadStep >= 8.0 && session.playheadStep < 16.0
        )
        assertEquals(8.0, session.playheadStep, 0.01)
    }

    @Test
    fun onlyRegionNotesSound() {
        val project = song()
        // Silence the kick inside the region; notes outside must
        // never sound while the region loops.
        project.patterns[0].channels[0].notes.removeAll {
            it.startStep in 8.0..15.0
        }
        project.loopRegionOn = true
        project.loopRegionStartStep = 8
        project.loopRegionEndStep = 16
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.seekStep(0.0)
        val audio = renderSteps(session, 32.0)
        // Skip the first cycle (seek/clear), then it must be quiet.
        val sps = session.samplesPerStep().toInt()
        assertTrue(
            "outside-region notes leaked: peak " +
                peak(audio, 16 * sps * 2, audio.size),
            peak(audio, 16 * sps * 2, audio.size) < 0.05f
        )
    }

    @Test
    fun vocalsAndMusicLoopTogetherInSync() {
        val project = song()
        val track = project.vocalTracks[0]
        val clip = VocalClip(
            "take.wav", 0, track.preset, 0.9f, track.params.copy(),
            trackId = track.id, durationSteps = 4.0
        )
        VocalGridRows.setBlockStartStep(project, clip, 8.0)
        project.vocalClips.add(clip)
        val sine = FloatArray((0.5 * SAMPLE_RATE).toInt()) {
            (sin(2.0 * Math.PI * 440.0 * it / SAMPLE_RATE) * 0.5)
                .toFloat()
        }
        project.loopRegionOn = true
        project.loopRegionStartStep = 8
        project.loopRegionEndStep = 16
        val session = RenderSession(
            project, mapOf("take.wav" to sine))
        session.mode = PlayMode.SONG
        session.seekStep(0.0)
        // Two region cycles: vocal must sound in BOTH cycles.
        val audio = renderSteps(session, 16.0)
        val sps = session.samplesPerStep().toInt()
        val first = peak(audio, 0, 8 * sps * 2)
        val second = peak(audio, 8 * sps * 2, 16 * sps * 2)
        assertTrue("vocal+music first cycle $first", first > 0.05f)
        assertTrue("vocal+music second cycle $second", second > 0.05f)
        assertEquals(8.0, session.playheadStep, 0.01)
    }

    @Test
    fun changeRegionLiveAndOffRestoresWhole() {
        val project = song()
        project.loopRegionOn = true
        project.loopRegionStartStep = 0
        project.loopRegionEndStep = 8
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.seekStep(0.0)
        renderSteps(session, 4.0)
        // Move the numbers while playing: jumps into new region.
        project.loopRegionStartStep = 16
        project.loopRegionEndStep = 24
        renderSteps(session, 2.0)
        assertTrue(
            "playhead ${session.playheadStep} in new region",
            session.playheadStep >= 16.0 && session.playheadStep < 24.0
        )
        // Off: whole pattern loops again (playhead passes 24).
        project.loopRegionOn = false
        renderSteps(session, 16.0)
        assertTrue(
            "whole pattern again, playhead ${session.playheadStep}",
            session.playheadStep >= 0.0 && session.playheadStep < 32.0
        )
    }

    @Test
    fun saveLoadRegionAndOldSongDefaultsOff() {
        val project = song()
        project.loopRegionOn = true
        project.loopRegionStartStep = 5
        project.loopRegionEndStep = 21
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertTrue(loaded.loopRegionOn)
        assertEquals(5, loaded.loopRegionStartStep)
        assertEquals(21, loaded.loopRegionEndStep)
        // Old song: no loop-region keys at all.
        val oldJson = ProjectIO.save(song())
            .replace(Regex(", \"loopRegion[^\"]*\": [^,}]+"), "")
        val old = ProjectIO.load(oldJson)
        assertFalse(old.loopRegionOn)
    }

    @Test
    fun copyPasteInsideRegionPatternOnlyChangesByHand() {
        val project = song()
        val pattern = project.patterns[0]
        project.loopRegionOn = true
        project.loopRegionStartStep = 8
        project.loopRegionEndStep = 16
        val before = MusicFingerprint.of(project)
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.seekStep(0.0)
        renderSteps(session, 16.0)
        assertEquals(
            "playing the region never changes the pattern",
            before, MusicFingerprint.of(project)
        )
        // Copy inside the region and paste inside it (clear the
        // landing squares first so the paste is visible).
        pattern.channels[0].notes.removeAll {
            it.startStep in 12.0..15.0
        }
        val sel = GridSelection(0, 0, 8, 11)
        val clip = GridClipboard.copy(project, pattern, sel)
        assertFalse(clip.isEmpty)
        val result = GridClipboard.paste(
            project, pattern, clip, 0, 12)
        assertTrue(result.problem ?: "", result.notes > 0)
        assertTrue(
            pattern.channels[0].notes.any { it.startStep == 12.0 }
        )
    }

    @Test
    fun invalidRegionIsIgnoredPlainly() {
        val project = song()
        project.loopRegionOn = true
        project.loopRegionStartStep = 16
        project.loopRegionEndStep = 16
        val session = RenderSession(project)
        assertEquals(null, session.loopRegion())
        project.loopRegionEndStep = 8
        assertEquals(null, session.loopRegion())
    }

    @Test
    fun oneTapClearWhilePlayingBackToWholeSong() {
        val project = song()
        project.loopRegionOn = true
        project.loopRegionStartStep = 8
        project.loopRegionEndStep = 16
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.seekStep(0.0)
        renderSteps(session, 12.0)
        assertTrue(session.playheadStep in 8.0..16.0)
        // Exactly what the big ✕ Clear Loop / Whole Song button
        // does, tapped while it is playing.
        project.loopRegionOn = false
        project.loopRegionStartStep = 0
        project.loopRegionEndStep = 16
        assertEquals(null, session.loopRegion())
        // Playback continues from where it is (no restart to 0)
        // and now runs past the old end number, whole pattern.
        val before = session.playheadStep
        renderSteps(session, 4.0)
        assertTrue(
            "continued without restart: $before -> " +
                session.playheadStep,
            session.playheadStep > before
        )
        renderSteps(session, 20.0)
        assertTrue(
            "whole pattern again: ${session.playheadStep}",
            session.playheadStep >= 0.0 &&
                session.playheadStep < 32.0
        )
        // Cleared state saves and loads cleared.
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertFalse(loaded.loopRegionOn)
        assertEquals(0, loaded.loopRegionStartStep)
        assertEquals(16, loaded.loopRegionEndStep)
    }

    @Test
    fun wholeSongPlayThenLoopThenWholeThenLoopSwitching() {
        val project = song()
        val before = MusicFingerprint.of(project)
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        // Whole-song/grid play first (loop off): passes step 16.
        session.seekStep(0.0)
        renderSteps(session, 20.0)
        assertTrue(session.playheadStep >= 16.0)
        // Switch to Section Loop while playing.
        project.loopRegionOn = true
        project.loopRegionStartStep = 8
        project.loopRegionEndStep = 16
        renderSteps(session, 10.0)
        assertTrue(session.playheadStep in 8.0..16.0)
        // Stop loop while playing: whole again, no restart.
        project.loopRegionOn = false
        val at = session.playheadStep
        renderSteps(session, 4.0)
        assertTrue(session.playheadStep > at)
        // Remove (numbers cleared), then set a new loop stopped.
        project.loopRegionStartStep = 0
        project.loopRegionEndStep = 16
        session.seekStep(0.0)
        project.loopRegionOn = true
        project.loopRegionStartStep = 16
        project.loopRegionEndStep = 24
        renderSteps(session, 20.0)
        assertTrue(session.playheadStep in 16.0..24.0)
        assertEquals(before, MusicFingerprint.of(project))
    }

    @Test
    fun liveTweaksDragAndStopVocalsDuringLoop() {
        val project = song()
        val pattern = project.patterns[0]
        val track = project.vocalTracks[0]
        val clip = VocalClip(
            "take.wav", 0, track.preset, 0.9f, track.params.copy(),
            trackId = track.id, durationSteps = 4.0
        )
        VocalGridRows.setBlockStartStep(project, clip, 8.0)
        project.vocalClips.add(clip)
        val sine = FloatArray((0.5 * SAMPLE_RATE).toInt()) {
            (sin(2.0 * Math.PI * 440.0 * it / SAMPLE_RATE) * 0.5)
                .toFloat()
        }
        project.loopRegionOn = true
        project.loopRegionStartStep = 8
        project.loopRegionEndStep = 16
        val session = RenderSession(
            project, mapOf("take.wav" to sine))
        session.mode = PlayMode.SONG
        session.seekStep(0.0)
        val plain = renderSteps(session, 8.0)
        // Live vocal + music tweaks during the loop.
        VocalGridRows.applyPanelSettings(
            project, track, VocalPreset.CLEAN,
            track.params.copy().apply { monster = 0.95f })
        pattern.channels[0].shape.distortion = 0.9f
        val tweaked = renderSteps(session, 8.0)
        var diff = 0.0
        for (i in plain.indices) diff += abs(plain[i] - tweaked[i])
        assertTrue("live tweaks audible in loop", diff / plain.size > 0.001)
        // Drag the vocal block inside the loop while playing.
        val target = GridDrag.vocalTarget(
            project, pattern, clip, 0,
            pattern.channels.size, 12, 0.5, copy = false)
        assertTrue(target.valid)
        assertTrue(GridDrag.dropVocal(project, clip, target, false) != null)
        assertEquals(
            12.0, VocalGridRows.blockStartStep(project, clip), 0.01)
        // Stop Vocals during loop: vocals silent, music loops on.
        session.vocalsOverride = false
        session.stopVocalPlaybacks()
        val musicOnly = renderSteps(session, 8.0)
        assertTrue(
            "music still loops after Stop Vocals",
            peak(musicOnly, 0, musicOnly.size) > 0.05f
        )
        assertTrue(session.playheadStep in 8.0..16.0)
    }
}
