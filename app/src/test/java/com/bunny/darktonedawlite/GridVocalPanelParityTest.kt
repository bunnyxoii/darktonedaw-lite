package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.Channel
import com.bunny.darktonedawlite.engine.Engine
import com.bunny.darktonedawlite.engine.InstrumentId
import com.bunny.darktonedawlite.engine.ShapeSoundPanel
import com.bunny.darktonedawlite.engine.SoundShape
import com.bunny.darktonedawlite.engine.UserSoundPreset
import com.bunny.darktonedawlite.engine.GridDrag
import com.bunny.darktonedawlite.engine.GridVocalPanel
import com.bunny.darktonedawlite.engine.MusicFingerprint
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.ProjectIO
import com.bunny.darktonedawlite.engine.TrackMix
import com.bunny.darktonedawlite.engine.VocalChain
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalGridRows
import com.bunny.darktonedawlite.engine.VocalParams
import com.bunny.darktonedawlite.engine.VocalPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.6 parity (Bunny Dec 17: "Why does dark familiar have so
 * much more? Put that in all of them... Just not the ai assist
 * stuff"): the grid vocal panel carries every non-assistant
 * control the paid studio panel has. These tests pin the control
 * inventory complete against VocalParams and prove the parity
 * behaviours (comp takes, Sync/Align All, music/vocals mute)
 * combine with panel apply + drag without touching the pattern.
 */
class GridVocalPanelParityTest {

    private fun song(): Project {
        val pattern = Pattern("Grid", 32)
        for (step in listOf(0, 4, 8, 12)) {
            pattern.channels[0].notes.add(
                NoteEvent(step.toDouble(), 1.0, 36, 0.8f))
        }
        val project = Project(
            name = "Parity", bpm = 120.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0), Block(0, 2))
        )
        VocalGridRows.ensureDefaultRows(project)
        for (track in project.vocalTracks) {
            track.preset = VocalPreset.CLEAN
            track.params = VocalChain.paramsFor(VocalPreset.CLEAN)
        }
        return project
    }

    private fun take(
        project: Project, row: Int, file: String, startStep: Double
    ): VocalClip {
        val track = project.vocalTracks[row]
        val clip = VocalClip(
            file, 0, track.preset, 0.9f, track.params.copy(),
            trackId = track.id, durationSteps = 16.0
        )
        VocalGridRows.setBlockStartStep(project, clip, startStep)
        project.vocalClips.add(clip)
        return clip
    }

    @Test
    fun panelInventoryCompleteAgainstVocalParams() {
        val ids = GridVocalPanel.CONTROL_IDS
        assertEquals("no duplicate controls", ids.size, ids.toSet().size)
        // Every VocalParams field has a live panel control
        // (correctionMinor rides the correction-key control).
        val fields = VocalParams::class.java.declaredFields
            .map { it.name }.toSet()
        val covered = GridVocalPanel.PARAM_CONTROL_FIELDS.values.toSet() +
            "correctionMinor"
        assertEquals(
            "panel must adjust every voice field",
            fields, covered
        )
        for (id in GridVocalPanel.PARAM_CONTROL_FIELDS.keys) {
            assertTrue("control $id in inventory", id in ids)
        }
        // The parity deck/takes/library controls are all present.
        for (id in listOf(
            "record-alone", "record-over-music", "alone-count-in",
            "alone-metronome", "over-music-count-in",
            "music-mute-toggle", "vocals-mute-toggle",
            "track-chooser", "new-vocal-row", "sync-align-all",
            "play-both", "just-vocals", "play-vocals-pattern",
            "play-this-row", "play-vocal-with-effect", "stop-vocals",
            "stop-vocals-and-music", "record-whole-mix",
            "loop-preview", "hear-original", "vocal-preset",
            "save-vocals-this-way", "save-my-version", "my-vocals",
            "load-voice-file", "vocal-starts-at-bar",
            "add-vocal-to-song", "take-play", "use-this-take",
            "take-mute", "take-solo", "rename-take", "move-take",
            "delete-take", "take-volume", "hear-all-takes",
            "latency-calibration", "voice-safety"
        )) {
            assertTrue("parity control $id present", id in ids)
        }
        assertTrue("70+ controls like the studio panel", ids.size >= 70)
    }

    @Test
    fun compTakesUseThisThenHearAllPatternUntouched() {
        val project = song()
        val before = MusicFingerprint.of(project)
        val a = take(project, 0, "a.wav", 0.0)
        val b = take(project, 0, "b.wav", 16.0)
        val other = take(project, 1, "c.wav", 0.0)
        b.solo = true
        val muted = TrackMix.useThisTake(project, a)
        assertEquals(1, muted)
        assertFalse(a.mute); assertFalse(a.solo)
        assertTrue(b.mute); assertFalse(b.solo)
        assertFalse("other row untouched", other.mute)
        val layered = TrackMix.layerAllTakes(
            project, project.vocalTracks[0].id)
        assertEquals(2, layered)
        assertFalse(a.mute); assertFalse(b.mute)
        assertEquals(before, MusicFingerprint.of(project))
    }

    @Test
    fun syncAlignAllZeroesNudgesOnly() {
        val project = song()
        project.musicOffsetMs = 120.0
        project.vocalTracks[0].offsetMs = -80.0
        project.vocalTracks[1].offsetMs = 45.0
        project.vocalTracks[0].speed = 1.2
        project.vocalTracks[0].volume = 0.5f
        val count = TrackMix.alignAll(project)
        assertEquals(project.vocalTracks.size, count)
        assertEquals(0.0, project.musicOffsetMs, 0.0)
        assertTrue(project.vocalTracks.all { it.offsetMs == 0.0 })
        assertEquals("speed kept", 1.2, project.vocalTracks[0].speed, 0.0)
        assertEquals("volume kept", 0.5f, project.vocalTracks[0].volume)
    }

    @Test
    fun musicVocalsMuteSoloAndTakeStateRoundTrip() {
        val project = song()
        val a = take(project, 0, "a.wav", 0.0)
        a.volume = 0.42f; a.mute = true
        project.musicMute = true
        project.vocalSolo = true
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertTrue(loaded.musicMute)
        assertFalse(loaded.musicSolo)
        assertFalse(loaded.vocalMute)
        assertTrue(loaded.vocalSolo)
        val loadedTake = loaded.vocalClips.first { it.fileName == "a.wav" }
        assertEquals(0.42f, loadedTake.volume)
        assertTrue(loadedTake.mute)
    }

    @Test
    fun parityComboPanelCompDragSaveLoad() {
        val project = song()
        val pattern = project.patterns[0]
        val before = MusicFingerprint.of(project)
        val a = take(project, 0, "a.wav", 0.0)
        val b = take(project, 0, "b.wav", 16.0)
        // Panel apply (live) on row 1, comp to take a, drag b to
        // row 2, Sync, then save/load exact.
        val params = VocalChain.paramsFor(VocalPreset.CLEAN).apply {
            monster = 0.9f; telephone = 0.7f; vocoderAmount = 0.5f
        }
        VocalGridRows.applyPanelSettings(
            project, project.vocalTracks[0], VocalPreset.CLEAN, params)
        assertEquals(0.9f, a.params.monster)
        TrackMix.useThisTake(project, a)
        val target = GridDrag.vocalTarget(
            project, pattern, b, 0,
            pattern.channels.size + 1, 0, 2.0, copy = false)
        assertTrue(target.valid)
        assertTrue(GridDrag.dropVocal(project, b, target, copy = false) != null)
        assertEquals(project.vocalTracks[1].id, b.trackId)
        project.vocalTracks[1].offsetMs = 30.0
        TrackMix.alignAll(project)
        assertEquals(0.0, project.vocalTracks[1].offsetMs, 0.0)
        assertEquals(before, MusicFingerprint.of(project))
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(2, loaded.vocalClips.size)
        assertEquals(
            0.9f,
            loaded.vocalTracks[0].params.monster
        )
        assertTrue(
            loaded.vocalClips.first { it.fileName == "a.wav" }
                .mute.not()
        )
    }

    @Test
    fun shapeSoundInventoryCompleteAgainstEngineParams() {
        // Every SoundShape field has its own Shape Sound control.
        val shapeFields = SoundShape::class.java.declaredFields
            .map { it.name }.toSet()
        assertEquals(
            shapeFields,
            ShapeSoundPanel.SHAPE_CONTROL_FIELDS.values.toSet()
        )
        // Every Channel shaping field has its own control too.
        val channelFields = Channel::class.java.declaredFields
            .map { it.name }.toSet()
        for (field in ShapeSoundPanel.CHANNEL_CONTROL_FIELDS.values) {
            assertTrue("channel field $field exists", field in channelFields)
        }
        for (field in listOf(
            "volume", "pan", "drive", "cutoff", "delaySend",
            "reverbSend", "chorusSend", "eqLow", "eqMid", "eqHigh",
            "compAmount", "bus", "sampleRootMidi"
        )) {
            assertTrue(
                "control for $field",
                field in ShapeSoundPanel.CHANNEL_CONTROL_FIELDS.values
            )
        }
    }

    @Test
    fun eqCompAndShapeControlsChangeRenderedOutput() {
        fun render(change: (Channel) -> Unit): FloatArray {
            val ch = Channel.defaultFor(InstrumentId.SUB_BASS)
            ch.notes.add(NoteEvent(0.0, 4.0, 36, 0.9f))
            change(ch)
            val project = Project("shape", 120.0)
            val pattern = Pattern("P", 16, mutableListOf(ch))
            project.patterns.clear(); project.patterns.add(pattern)
            project.blocks.clear(); project.blocks.add(Block(0, 0))
            return Engine.renderProject(project)
        }
        fun diff(a: FloatArray, b: FloatArray): Double {
            var sum = 0.0
            for (i in 0 until minOf(a.size, b.size)) {
                sum += kotlin.math.abs(a[i] - b[i])
            }
            return sum / maxOf(1, minOf(a.size, b.size))
        }
        val plain = render { }
        assertTrue("EQ low changes output",
            diff(plain, render { it.eqLow = 1f }) > 0.0001)
        assertTrue("EQ high changes output",
            diff(plain, render { it.eqHigh = -1f }) > 0.0001)
        assertTrue("compressor changes output",
            diff(plain, render { it.compAmount = 1f }) > 0.0001)
        assertTrue("warmth changes output",
            diff(plain, render { it.shape.warmth = 1f }) > 0.0001)
        assertTrue("resonance changes output",
            diff(plain, render { it.shape.resonance = 1f }) > 0.0001)
    }

    @Test
    fun mySoundPresetKeepsEveryShapingControl() {
        val ch = Channel.defaultFor(InstrumentId.SUB_BASS)
        ch.shape.distortion = 0.7f
        ch.shape.glide = 0.4f
        ch.shape.lfoAmount = 0.6f
        ch.drive = 0.8f; ch.cutoff = 0.3f
        ch.delaySend = 0.5f; ch.reverbSend = 0.6f; ch.chorusSend = 0.2f
        val saved = UserSoundPreset.fromChannel("mine", ch)
        val other = Channel.defaultFor(InstrumentId.KICK)
        saved.applyTo(other)
        assertEquals(0.7f, other.shape.distortion)
        assertEquals(0.4f, other.shape.glide)
        assertEquals(0.6f, other.shape.lfoAmount)
        assertEquals(0.8f, other.drive)
        assertEquals(0.3f, other.cutoff)
        assertEquals(0.5f, other.delaySend)
        assertEquals(0.6f, other.reverbSend)
        assertEquals(0.2f, other.chorusSend)
    }
}
