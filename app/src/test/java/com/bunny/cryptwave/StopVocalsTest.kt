package com.bunny.cryptwave

import com.bunny.cryptwave.engine.Block
import com.bunny.cryptwave.engine.Channel
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.PlayMode
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.RenderSession
import com.bunny.cryptwave.engine.SAMPLE_RATE
import com.bunny.cryptwave.engine.VocalClip
import com.bunny.cryptwave.engine.VocalPreset
import com.bunny.cryptwave.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

/**
 * V3.6 Stop Vocals: vocals stop immediately, music keeps playing,
 * and her saved mute settings are never changed by playing or
 * stopping vocals. Force-audible (Play Vocals / Record Over Music)
 * is playback-only.
 */
class StopVocalsTest {

    private fun tone(seconds: Double = 2.0, hz: Double = 440.0): FloatArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(n) { i ->
            (sin(2 * PI * hz * i / SAMPLE_RATE) * 0.8).toFloat()
        }
    }

    /** Grid pattern with a kick every beat + two vocal tracks. */
    private fun project(): Project {
        val kick = Channel.defaultFor(InstrumentId.KICK)
        for (step in listOf(0, 4, 8, 12)) {
            kick.notes.add(NoteEvent(step.toDouble(), 1.0, 36, 1.0f))
        }
        val project = Project("T", 120.0)
        project.patterns.clear()
        project.patterns.add(Pattern("Grid", 16, mutableListOf(kick)))
        project.blocks.add(Block(0, 0))
        project.blocks.add(Block(0, 1))
        project.vocalClips.add(
            VocalClip("one.wav", 0, VocalPreset.CLEAN, name = "One")
        )
        project.vocalClips.add(
            VocalClip("two.wav", 0, VocalPreset.CLEAN, name = "Two")
        )
        return project
    }

    private fun audio() = mapOf("one.wav" to tone(), "two.wav" to tone(hz = 660.0))

    private fun render(session: RenderSession, seconds: Double): FloatArray {
        val total = (seconds * SAMPLE_RATE).toInt()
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
    fun stopVocalsSilencesVocalsMusicKeepsPlaying() {
        val project = project()
        val session = RenderSession(project, audio())
        session.mode = PlayMode.PATTERN
        session.patternVocalIndices = setOf(0, 1)
        session.seekStep(0.0)
        val withVocals = render(session, 0.5)
        assertTrue("vocals + music sounding", rmsOf(withVocals) > 0.05)
        val stopped = session.stopAllVocals()
        assertEquals(2, stopped)
        assertTrue(session.vocalsSuppressed())
        // Next cycle top: vocals must NOT come back on their own,
        // but the kick pattern keeps playing.
        val afterStop = render(session, 2.0)
        val musicOnly = RenderSession(project, audio()).apply {
            mode = PlayMode.PATTERN
            patternVocalIndices = emptySet()
            seekStep(0.0)
        }
        render(musicOnly, 0.5)
        val musicReference = render(musicOnly, 2.0)
        assertTrue("music still playing", rmsOf(afterStop) > 0.005)
        assertTrue(
            "after Stop Vocals it is music only, not vocals+music",
            rmsOf(afterStop) < rmsOf(musicReference) * 1.6
        )
        // Her saved settings untouched by stopping.
        assertEquals(false, project.vocalsMuted)
        assertEquals(false, project.vocalClips[0].mute)
    }

    @Test
    fun stopOneTrackLeavesOtherTrackAndMusic() {
        val project = project()
        val session = RenderSession(project, audio())
        session.mode = PlayMode.PATTERN
        session.patternVocalIndices = setOf(0, 1)
        session.seekStep(0.0)
        render(session, 0.25)
        session.removePatternVocal(0)
        session.patternVocalIndices = setOf(1)
        val after = render(session, 1.0)
        assertTrue("other track + music still sound", rmsOf(after) > 0.03)
        // Pressing Play again (seek) brings the stopped track back.
        session.patternVocalIndices = setOf(0, 1)
        session.seekStep(0.0)
        assertTrue("seek clears suppression", !session.vocalsSuppressed())
        assertTrue(rmsOf(render(session, 0.5)) > 0.05)
    }

    @Test
    fun forceAudiblePlaysMutedSidesWithoutChangingSettings() {
        val project = project()
        project.musicMuted = true
        project.vocalsMuted = true
        project.vocalClips[0].mute = true
        val before = ProjectIO.save(project)
        val session = RenderSession(project, audio())
        session.mode = PlayMode.SONG
        // Plain playback honours her mutes: silence.
        session.seekStep(0.0)
        assertTrue("muted sides silent", rmsOf(render(session, 0.5)) < 0.005)
        // Play Vocals / Record Over Music: both sides sound...
        session.forceMusicAudible = true
        session.forceVocalsAudible = true
        session.seekStep(0.0)
        assertTrue(
            "force-audible sounds",
            rmsOf(render(session, 0.5)) > 0.05
        )
        // ...and her saved song is byte-identical afterwards.
        assertEquals(before, ProjectIO.save(project))
        assertTrue(project.musicMuted)
        assertTrue(project.vocalsMuted)
        assertTrue(project.vocalClips[0].mute)
    }

    @Test
    fun stopVocalsInSongModeKeepsMusicAndStaysStoppedAtLoop() {
        val project = project()
        val session = RenderSession(project, audio())
        session.mode = PlayMode.SONG
        session.forceVocalsAudible = true
        session.seekStep(0.0)
        assertTrue(rmsOf(render(session, 0.5)) > 0.05)
        session.stopAllVocals()
        // Render past the song loop point (2 bars at 120 BPM = 4 s):
        // vocals stay stopped, music keeps cycling.
        val after = render(session, 4.5)
        assertTrue("music keeps playing", rmsOf(after) > 0.005)
        // Music-only reference over the same timeline: after Stop
        // Vocals (loop restart included) it must match music alone,
        // not vocals+music.
        val reference = RenderSession(project, audio()).apply {
            mode = PlayMode.SONG
            includeVocalClips = false
            seekStep(0.0)
        }
        render(reference, 0.5)
        val referenceAfter = render(reference, 4.5)
        assertTrue(
            "no vocal blast at loop restart: after=${rmsOf(after)} " +
                "musicOnly=${rmsOf(referenceAfter)}",
            rmsOf(after) < rmsOf(referenceAfter) * 1.6
        )
    }
}
