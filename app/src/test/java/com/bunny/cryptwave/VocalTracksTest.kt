package com.bunny.cryptwave

import com.bunny.cryptwave.engine.Block
import com.bunny.cryptwave.engine.Engine
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.VocalClip
import com.bunny.cryptwave.engine.VocalPreset
import com.bunny.cryptwave.engine.VocalTracks
import com.bunny.cryptwave.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Named vocal tracks overlaying: own volume/pan/effects/mute/solo,
 * comp takes, music and vocals as separate sides, latency nudge
 * actually applied, and everything saved with the song.
 */
class VocalTracksTest {

    private fun tone(seconds: Double = 1.0, freq: Double = 220.0): FloatArray =
        FloatArray((48000 * seconds).toInt()) { i ->
            (sin(2.0 * PI * freq * i / 48000.0) * 0.5).toFloat()
        }

    private fun songProject(): Project {
        val project = Project("Song", 120.0)
        val pattern = project.patterns[0]
        pattern.channel(InstrumentId.KICK).notes.add(NoteEvent(0.0, 1.0, 36, 1f))
        pattern.channel(InstrumentId.KICK).notes.add(NoteEvent(4.0, 1.0, 36, 1f))
        pattern.channel(InstrumentId.KICK).notes.add(NoteEvent(8.0, 1.0, 36, 1f))
        pattern.channel(InstrumentId.KICK).notes.add(NoteEvent(12.0, 1.0, 36, 1f))
        project.blocks.add(Block(0, 0))
        project.blocks.add(Block(0, 1))
        return project
    }

    private fun track(
        file: String, name: String, bar: Int = 0,
        pan: Float = 0f, mute: Boolean = false, solo: Boolean = false
    ) = VocalClip(
        file, bar, VocalPreset.CLEAN, 0.9f,
        name = name, pan = pan, mute = mute, solo = solo
    )

    @Test
    fun takeNamesNeverReuse() {
        val project = songProject()
        assertEquals("Take 1", VocalTracks.nextTakeName(project))
        project.vocalClips.add(track("a.wav", "Take 1"))
        project.vocalClips.add(track("b.wav", "take 3"))
        assertEquals("Take 2", VocalTracks.nextTakeName(project))
        project.vocalClips.add(track("c.wav", "Chorus harmony"))
        assertEquals("Take 2", VocalTracks.nextTakeName(project))
        assertEquals("Chorus harmony", VocalTracks.displayName(project.vocalClips[2], 2))
        assertEquals("Vocal take 1", VocalTracks.displayName(track("x.wav", ""), 0))
    }

    @Test
    fun muteSoloAndSideMuteExact() {
        val project = songProject()
        val a = track("a.wav", "Take 1")
        val b = track("b.wav", "Take 2")
        project.vocalClips.addAll(listOf(a, b))
        assertTrue(VocalTracks.isAudible(a, project))
        assertTrue(VocalTracks.isAudible(b, project))
        a.mute = true
        assertFalse(VocalTracks.isAudible(a, project))
        assertTrue(VocalTracks.isAudible(b, project))
        a.mute = false; b.solo = true
        assertFalse(VocalTracks.isAudible(a, project))
        assertTrue(VocalTracks.isAudible(b, project))
        project.vocalsMuted = true
        assertFalse(VocalTracks.isAudible(b, project))
    }

    @Test
    fun compKeepsThisTakeMutesSameBarOnly() {
        val project = songProject()
        val a = track("a.wav", "Take 1", bar = 0)
        val b = track("b.wav", "Take 2", bar = 0, mute = true)
        val harmony = track("h.wav", "Harmony", bar = 1)
        project.vocalClips.addAll(listOf(a, b, harmony))
        val muted = VocalTracks.compKeepOnly(project, b)
        assertEquals(1, muted)
        assertTrue(a.mute)
        assertFalse(b.mute)
        assertFalse(harmony.mute)
        // Nothing deleted; comping back restores the other take.
        assertEquals(3, project.vocalClips.size)
        assertEquals(1, VocalTracks.compKeepOnly(project, a))
        assertFalse(a.mute)
        assertTrue(b.mute)
    }

    @Test
    fun latencyAndPanExact() {
        // 100 ms at 120 BPM: 0.1 s x 2 beats/s x 4 steps = 0.8 steps.
        assertEquals(0.8, VocalTracks.latencySteps(100.0, 120.0), 0.0001)
        assertEquals(4800, VocalTracks.latencySamples(100.0))
        assertEquals(0, VocalTracks.latencySamples(0.0))
        val project = songProject()
        project.vocalLatencyMs = 100.0
        assertEquals(
            16.0 - 0.8,
            VocalTracks.clipStartStep(track("a.wav", "Take 1", bar = 1), project),
            0.0001
        )
        assertEquals(-1f, VocalTracks.panPercentToPan(-100), 0f)
        assertEquals(0.5f, VocalTracks.panPercentToPan(50), 0f)
        assertEquals(50, VocalTracks.panToPercent(0.5f))
        assertEquals("Centre", VocalTracks.panWords(0f))
        assertEquals("Left 100%", VocalTracks.panWords(-1f))
        assertEquals("Right 50%", VocalTracks.panWords(0.5f))
    }

    @Test
    fun tracksOverlayAndMuteSoloInRender() {
        val audio = mapOf("a.wav" to tone(), "b.wav" to tone(freq = 330.0))
        val one = songProject()
        one.musicMuted = true
        one.vocalClips.add(track("a.wav", "Take 1"))
        val oneRms = rmsOf(Engine.renderProject(one, audio))
        assertTrue("one vocal silent rms=$oneRms", oneRms > 0.01)

        val two = songProject()
        two.musicMuted = true
        two.vocalClips.add(track("a.wav", "Take 1"))
        two.vocalClips.add(track("b.wav", "Take 2"))
        val twoRms = rmsOf(Engine.renderProject(two, audio))
        assertTrue("overlay not louder: one=$oneRms two=$twoRms", twoRms > oneRms * 1.03)

        val muted = songProject()
        muted.musicMuted = true
        muted.vocalClips.add(track("a.wav", "Take 1"))
        muted.vocalClips.add(track("b.wav", "Take 2", mute = true))
        val mutedRms = rmsOf(Engine.renderProject(muted, audio))
        assertEquals(oneRms, mutedRms, 0.01)

        val soloed = songProject()
        soloed.musicMuted = true
        soloed.vocalClips.add(track("a.wav", "Take 1"))
        soloed.vocalClips.add(track("b.wav", "Take 2", solo = true))
        val soloRms = rmsOf(Engine.renderProject(soloed, audio))
        assertTrue("solo should drop take 1: solo=$soloRms two=$twoRms", soloRms < twoRms)
    }

    @Test
    fun musicAndVocalsSeparateSides() {
        val audio = mapOf("a.wav" to tone())
        val both = songProject()
        both.vocalClips.add(track("a.wav", "Take 1"))
        val bothRms = rmsOf(Engine.renderProject(both, audio))

        val noMusic = songProject()
        noMusic.musicMuted = true
        noMusic.vocalClips.add(track("a.wav", "Take 1"))
        val noMusicRms = rmsOf(Engine.renderProject(noMusic, audio))
        assertTrue("vocals should still sound rms=$noMusicRms", noMusicRms > 0.01)
        assertTrue("music mute changed nothing", noMusicRms < bothRms)

        val noVocals = songProject()
        noVocals.vocalsMuted = true
        noVocals.vocalClips.add(track("a.wav", "Take 1"))
        val musicOnly = songProject()
        assertEquals(
            rmsOf(Engine.renderProject(musicOnly, audio)),
            rmsOf(Engine.renderProject(noVocals, audio)),
            0.01
        )
    }

    @Test
    fun panPutsTrackLeftOrRight() {
        val audio = mapOf("a.wav" to tone())
        fun channelRms(pan: Float): Pair<Double, Double> {
            val project = songProject()
            project.musicMuted = true
            project.vocalClips.add(track("a.wav", "Take 1", pan = pan))
            val out = Engine.renderProject(project, audio)
            var l = 0.0; var r = 0.0
            for (i in out.indices step 2) {
                l += out[i].toDouble() * out[i]
                r += out[i + 1].toDouble() * out[i + 1]
            }
            return sqrt(l / (out.size / 2)) to sqrt(r / (out.size / 2))
        }
        val (leftL, leftR) = channelRms(-1f)
        assertTrue("pan left: L=$leftL R=$leftR", leftL > leftR * 3)
        val (rightL, rightR) = channelRms(1f)
        assertTrue("pan right: L=$rightL R=$rightR", rightR > rightL * 3)
    }

    @Test
    fun latencyNudgeTrimsLateStart() {
        // Take with 100 ms of silence before the voice starts.
        val late = FloatArray(48000) { i ->
            if (i < 4800) 0f
            else (sin(2.0 * PI * 220.0 * i / 48000.0) * 0.5).toFloat()
        }
        val audio = mapOf("a.wav" to late)
        fun firstWindowRms(latencyMs: Double): Double {
            val project = songProject()
            project.musicMuted = true
            project.vocalLatencyMs = latencyMs
            project.vocalClips.add(track("a.wav", "Take 1"))
            val out = Engine.renderProject(project, audio)
            return rmsOf(out.copyOf(4800 * 2))
        }
        val nudged = firstWindowRms(100.0)
        val plain = firstWindowRms(0.0)
        assertTrue(
            "latency nudge did not bring voice earlier: nudged=$nudged plain=$plain",
            nudged > plain * 2 && nudged > 0.01
        )
    }

    @Test
    fun trackSettingsSavedWithSongOldSongsLoad() {
        val project = songProject()
        project.musicMuted = true
        project.vocalClips.add(
            track("a.wav", "Chorus harmony", bar = 1, pan = -0.5f, mute = true)
        )
        project.vocalClips.add(track("b.wav", "Take 2", solo = true))
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertTrue(loaded.musicMuted)
        assertFalse(loaded.vocalsMuted)
        assertEquals("Chorus harmony", loaded.vocalClips[0].name)
        assertEquals(-0.5f, loaded.vocalClips[0].pan, 0f)
        assertTrue(loaded.vocalClips[0].mute)
        assertTrue(loaded.vocalClips[1].solo)

        // Old song JSON without the new fields still loads, defaults on.
        val old = ProjectIO.load(
            """{"format":"cryptwave-project","version":3,"name":"Old","bpm":120,
               "patterns":[],"blocks":[],
               "vocalClips":[{"file":"vox.wav","bar":0,
                 "preset":"CLEAN","volume":0.9}]}"""
        )
        assertEquals(1, old.vocalClips.size)
        assertEquals("", old.vocalClips[0].name)
        assertEquals(0f, old.vocalClips[0].pan, 0f)
        assertFalse(old.vocalClips[0].mute)
        assertFalse(old.musicMuted)
    }

    @Test
    fun offsetSpeedAlignExactAndSaved() {
        assertEquals(4800, VocalTracks.offsetSamples(100.0))
        assertEquals(-2400, VocalTracks.offsetSamples(-50.0))
        assertEquals("50 ms late", VocalTracks.offsetWords(50.0))
        assertEquals("50 ms early", VocalTracks.offsetWords(-50.0))
        assertEquals("in time", VocalTracks.offsetWords(0.0))
        assertEquals("normal speed", VocalTracks.speedWords(1.0))
        assertEquals("0.5x speed", VocalTracks.speedWords(0.5))

        val project = songProject()
        val a = track("a.wav", "Take 1", bar = 2)
        a.offsetMs = 120.0; a.speed = 1.5
        val b = track("b.wav", "Take 2", bar = 5)
        b.offsetMs = -30.0
        project.vocalClips.addAll(listOf(a, b))
        assertEquals(2, VocalTracks.alignAllToBar(project, 1))
        assertTrue(project.vocalClips.all { it.startBar == 1 && it.offsetMs == 0.0 })
        // Align does not touch speed.
        assertEquals(1.5, a.speed, 0.0)

        a.offsetMs = -75.0
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(-75.0, loaded.vocalClips[0].offsetMs, 0.0)
        assertEquals(1.5, loaded.vocalClips[0].speed, 0.0)
        assertEquals(1, loaded.vocalClips[0].startBar)
    }

    @Test
    fun offsetAndSpeedChangeRender() {
        val late = FloatArray(48000) { i ->
            if (i < 4800) 0f
            else (sin(2.0 * PI * 220.0 * i / 48000.0) * 0.5).toFloat()
        }
        val audio = mapOf("a.wav" to late)
        fun firstWindow(offsetMs: Double, speed: Double = 1.0): Double {
            val project = songProject()
            project.musicMuted = true
            val clip = track("a.wav", "Take 1")
            clip.offsetMs = offsetMs
            clip.speed = speed
            project.vocalClips.add(clip)
            val out = Engine.renderProject(project, audio)
            return rmsOf(out.copyOf(4800 * 2))
        }
        // Nudged 100 ms early, the voice is in the first window.
        assertTrue(firstWindow(-100.0) > firstWindow(0.0) * 2)
        // Pushed 100 ms later, even less in the first window.
        assertTrue(firstWindow(100.0) <= firstWindow(0.0) + 0.001)
        // Double speed reaches the voice twice as fast.
        assertTrue(firstWindow(0.0, speed = 2.0) > firstWindow(0.0) * 1.5)
    }

    @Test
    fun perTrackStemIsThatTrackOnlyEvenMuted() {
        val audio = mapOf("a.wav" to tone(), "b.wav" to tone(freq = 330.0))
        val project = songProject()
        project.vocalClips.add(track("a.wav", "Take 1", mute = true))
        project.vocalClips.add(track("b.wav", "Take 2"))
        val stemA = Engine.renderVocalTrackStem(project, 0, audio)
        assertTrue("muted track stem silent rms=${rmsOf(stemA)}", rmsOf(stemA) > 0.01)
        val onlyA = songProject()
        onlyA.musicMuted = true
        onlyA.vocalClips.add(track("a.wav", "Take 1"))
        // Stem (master bypassed) vs song render differ in level, but
        // the stem must not contain take 2: compare against a stem
        // rendered when take 2 is absent.
        val soloProject = songProject()
        soloProject.vocalClips.add(track("a.wav", "Take 1", mute = true))
        val stemSolo = Engine.renderVocalTrackStem(soloProject, 0, audio)
        assertEquals(rmsOf(stemSolo), rmsOf(stemA), 0.01)
    }
}
