package com.bunny.cryptwave

import com.bunny.cryptwave.engine.Block
import com.bunny.cryptwave.engine.CapturedKey
import com.bunny.cryptwave.engine.ChannelRows
import com.bunny.cryptwave.engine.Engine
import com.bunny.cryptwave.engine.GridLength
import com.bunny.cryptwave.engine.GridViewState
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.MidiExport
import com.bunny.cryptwave.engine.MidiKeyboardCallbacks
import com.bunny.cryptwave.engine.MidiKeyboardEvent
import com.bunny.cryptwave.engine.MidiKeyboardRouter
import com.bunny.cryptwave.engine.MidiKeyboardTarget
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.PlayMode
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.ProjectNormalize
import com.bunny.cryptwave.engine.QuantizeStrength
import com.bunny.cryptwave.engine.RecordMyKeys
import com.bunny.cryptwave.engine.RecordMyKeysMode
import com.bunny.cryptwave.engine.RenderSession
import com.bunny.cryptwave.engine.SAMPLE_RATE
import com.bunny.cryptwave.engine.SynthNote
import com.bunny.cryptwave.engine.SynthPlayer
import com.bunny.cryptwave.engine.SynthPresets
import com.bunny.cryptwave.engine.SynthRecorder
import com.bunny.cryptwave.engine.SynthSong
import com.bunny.cryptwave.engine.VocalClip
import com.bunny.cryptwave.engine.VocalPreset
import com.bunny.cryptwave.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

/**
 * V3.13 combination tests (Bunny, Dec 16 2026: "Test combinations of
 * things also to make sure it all works"). Uncapped rows combined with
 * recording, vocals, synth, playback edits, grid lengths, view state,
 * export and MIDI keyboard — in different orders. The DAW must not
 * break: her songs, pattern and settings stay exactly as she left them.
 */
class UncappedComboTest {

    private fun project(rows: Int = 40, patterns: Int = 2): Project {
        val project = Project("Combo", 120.0)
        project.patterns.clear()
        repeat(patterns) { project.patterns.add(Pattern("Pattern ${it + 1}", 32)) }
        project.blocks.clear()
        project.blocks.add(Block(0, 0))
        project.blocks.add(Block(1 % patterns, 2))
        val instruments = InstrumentId.values()
        var i = 0
        while (ChannelRows.rowCount(project) < rows) {
            ChannelRows.add(project, instruments[i % instruments.size])
            i++
        }
        // Kick on row 1 and a note on the highest row, both patterns.
        for (pattern in project.patterns) {
            for (step in listOf(0, 4, 8, 12)) {
                pattern.channels[0].notes.add(NoteEvent(step.toDouble(), 1.0, 36, 1.0f))
            }
            pattern.channels[rows - 1].volume = 0.5f
            pattern.channels[rows - 1].notes.add(
                NoteEvent(0.0, 2.0, pattern.channels[rows - 1].instrument.defaultMidi, 0.9f))
        }
        return project
    }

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

    private fun tone(hz: Double = 440.0): FloatArray =
        FloatArray(2 * SAMPLE_RATE) { i ->
            (sin(2 * PI * hz * i / SAMPLE_RATE) * 0.8).toFloat()
        }

    @Test
    fun recordKeysIntoHighRowWhileGridPlayingThenUndo() {
        val project = project()
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.seekStep(0.0)
        assertTrue(rmsOf(render(session, 0.25)) > 0.005)
        val before = ProjectIO.save(project)
        val take = RecordMyKeys.applyTake(
            project, project.patterns[0],
            listOf(
                CapturedKey(39, 60, 0.9f, 4.0, 1.0),
                CapturedKey(39, 64, 0.9f, 8.0, 1.0),
                CapturedKey(0, 36, 0.9f, 0.0, 1.0)
            ),
            RecordMyKeysMode.LAYER, QuantizeStrength.OFF, "High row take"
        )
        assertTrue(take != null)
        // Take landed on row 40 (index 39) plus the kick row; playback
        // continues and the chart now plays the new notes.
        assertEquals(3, project.patterns[0].channels[39].notes.size)
        assertTrue(rmsOf(render(session, 0.5)) > 0.005)
        RecordMyKeys.undoTake(project, project.patterns[0], take!!)
        assertEquals(before, ProjectIO.save(project))
    }

    @Test
    fun vocalsOverFortyRowGridStopVocalsMusicKeepsPlaying() {
        val project = project()
        project.vocalClips.add(VocalClip("one.wav", 0, VocalPreset.CLEAN, name = "One"))
        val session = RenderSession(project, mapOf("one.wav" to tone()))
        session.mode = PlayMode.PATTERN
        session.patternVocalIndices = setOf(0)
        session.seekStep(0.0)
        assertTrue("vocals + 40-row grid", rmsOf(render(session, 0.5)) > 0.05)
        assertEquals(1, session.stopAllVocals())
        val after = render(session, 1.0)
        assertTrue("music keeps playing", rmsOf(after) > 0.005)
        // Saved settings and rows untouched by stopping.
        assertEquals(false, project.vocalsMuted)
        assertEquals(40, ChannelRows.rowCount(project))
    }

    @Test
    fun synthSongOverGridAndVocalsManyRows() {
        val project = project()
        project.vocalClips.add(VocalClip("one.wav", 0, VocalPreset.CLEAN, name = "One"))
        val before = ProjectIO.save(project)
        // Record a synth note the way Record Synth does, then play the
        // synth song together with grid + vocals (Record Everything
        // Together hears all three sides at once).
        val note = SynthRecorder.makeNote(60, 0.0, 4.0, 0.9f, 0.0)
        val song = SynthSong(
            "Together", SynthPresets.ALL.first(),
            mutableListOf(note, SynthNote(64, 4.0, 4.0, 0.9f)),
            bpm = 120.0, lengthSteps = 32
        )
        val synth = SynthPlayer()
        synth.playSong(song)
        val synthOut = FloatArray(SAMPLE_RATE) // 0.5 s stereo
        synth.renderInto(synthOut, SAMPLE_RATE / 2)
        assertTrue("synth sounds", rmsOf(synthOut) > 0.005)
        val session = RenderSession(project, mapOf("one.wav" to tone()))
        session.mode = PlayMode.PATTERN
        session.patternVocalIndices = setOf(0)
        session.seekStep(0.0)
        assertTrue("grid + vocals sound", rmsOf(render(session, 0.5)) > 0.05)
        // Playing synth over it never edits her song or rows.
        assertEquals(before, ProjectIO.save(project))
        assertEquals(40, ChannelRows.rowCount(project))
    }

    @Test
    fun addRemoveDuplicateWhilePlaying() {
        val project = project()
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.seekStep(0.0)
        assertTrue(rmsOf(render(session, 0.25)) > 0.005)
        // Add, duplicate the highest row, remove a middle row — all
        // while the session is mid-playback, rendering between edits.
        assertEquals(40, ChannelRows.add(project, InstrumentId.BASS))
        assertTrue(rmsOf(render(session, 0.25)) > 0.005)
        assertEquals(41, ChannelRows.duplicate(project, 39, 0))
        assertTrue(rmsOf(render(session, 0.25)) > 0.005)
        assertTrue(ChannelRows.remove(project, 10))
        assertTrue("still playing after edits", rmsOf(render(session, 0.5)) > 0.005)
        assertEquals(41, ChannelRows.rowCount(project))
        for (pattern in project.patterns) assertEquals(41, pattern.channels.size)
        // Kick notes and the high-row note survived every edit.
        assertEquals(4, project.patterns[0].channels[0].notes.size)
        assertTrue(project.patterns[0].channels.any { it.notes.isNotEmpty() })
    }

    @Test
    fun removeSelectedRowClearsItsNotesEverywhereOthersKept() {
        val project = project()
        project.patterns[0].channels[20].notes.add(NoteEvent(0.0, 1.0, 50, 0.9f))
        project.patterns[1].channels[20].notes.add(NoteEvent(4.0, 1.0, 52, 0.9f))
        project.patterns[1].channels[20].notes.add(NoteEvent(8.0, 1.0, 53, 0.9f))
        assertEquals(3, ChannelRows.noteCount(project, 20))
        assertTrue(ChannelRows.remove(project, 20))
        assertEquals(39, ChannelRows.rowCount(project))
        // Neighbouring rows kept their notes in both patterns.
        assertEquals(4, project.patterns[0].channels[0].notes.size)
        assertEquals(1, project.patterns[1].channels[38].notes.size)
        // Save/load after the removal is exact.
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(39, loaded.patterns[0].channels.size)
        assertEquals(39, loaded.patterns[1].channels.size)
    }

    @Test
    fun gridLengths16_32_64FullWithFortyRows() {
        val project = project()
        // A note far out, kept (silent) when the grid shrinks.
        project.patterns[0].channels[39].notes.add(NoteEvent(100.0, 1.0, 60, 0.9f))
        for (length in listOf(16, 32, 64)) {
            project.patterns[0].lengthSteps = length
            val (_, selected) = ProjectNormalize.normalize(project, 0, 39)
            assertEquals(length, project.patterns[0].lengthSteps)
            assertEquals(39, selected)
            assertEquals(40, ChannelRows.rowCount(project))
            assertEquals(2, project.patterns[0].channels[39].notes.size)
        }
        val full = GridLength.wholeSongSteps(64, 100, 120.0)
        assertTrue(GridLength.isFull(full))
        project.patterns[0].lengthSteps = full
        ProjectNormalize.normalize(project, 0, 39)
        assertEquals(full, project.patterns[0].lengthSteps)
        assertEquals(40, ChannelRows.rowCount(project))
        // And back down again: nothing lost in either direction.
        project.patterns[0].lengthSteps = 16
        ProjectNormalize.normalize(project, 0, 39)
        assertEquals(2, project.patterns[0].channels[39].notes.size)
    }

    @Test
    fun rotationAndTabLogicKeepHighRowSelection() {
        // Navigation (tab switch / rotation / dialog) changes nothing,
        // even with the chosen row past the old cap.
        val view = GridViewState(patternIndex = 1, stepPage = 1,
            selectedChannelIndex = 39, modeSong = false)
        assertEquals(view, view.navigation())
        assertEquals(view, view.navigation().navigation())
        // Only her tapping a pattern name changes the pattern; the
        // chosen high row stays chosen.
        val picked = view.manualSelect(0, patternCount = 2)
        assertEquals(0, picked.patternIndex)
        assertEquals(39, picked.selectedChannelIndex)
        // Step page clamps only when genuinely past the end.
        assertEquals(1, view.clampedToPattern(32).stepPage)
        assertEquals(0, view.clampedToPattern(16).stepPage)
        assertEquals(39, view.clampedToPattern(16).selectedChannelIndex)
    }

    @Test
    fun saveLoadExportMidiAndStemsOver24Rows() {
        val project = project()
        for (channel in project.patterns[0].channels) {
            if (channel.notes.isEmpty()) {
                channel.notes.add(
                    NoteEvent(0.0, 1.0, channel.instrument.defaultMidi, 0.7f))
            }
            channel.volume = minOf(channel.volume, 0.5f)
        }
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(40, loaded.patterns[0].channels.size)
        val info = MidiExport.readInfo(MidiExport.exportSong(loaded))
        assertEquals(41, info.trackCount) // conductor + 40 rows
        // Stems: highest row and first row each render their own audio.
        val highStem = Engine.renderStemByIndex(loaded, 39)
        assertTrue("row 40 stem sounds", rmsOf(highStem) > 0.001)
        val kickStem = Engine.renderStemByIndex(loaded, 0)
        assertTrue("row 1 stem sounds", rmsOf(kickStem) > 0.001)
    }

    @Test
    fun midiKeyboardKeysHighRowThenSynthTarget() {
        val project = project()
        val events = mutableListOf<String>()
        val router = MidiKeyboardRouter(object : MidiKeyboardCallbacks {
            override fun noteOn(target: MidiKeyboardTarget, note: Int, velocity: Float) {
                events.add("on:$target:$note")
            }
            override fun noteOff(target: MidiKeyboardTarget, note: Int) {
                events.add("off:$target:$note")
            }
            override fun sustain(target: MidiKeyboardTarget, on: Boolean) {}
            override fun pitchBend(value: Float) { events.add("bend") }
            override fun modWheel(value: Float) {}
            override fun masterVolume(value: Float) {}
            override fun learnCaptured(controller: Int) {}
        })
        // Keys target: MIDI note recorded into the highest row.
        router.handle(MidiKeyboardEvent.NoteOn(0, 60, 100))
        router.handle(MidiKeyboardEvent.NoteOff(0, 60, 0))
        val take = RecordMyKeys.applyTake(
            project, project.patterns[0],
            listOf(CapturedKey(39, 60, 100 / 127f, 0.0, 1.0)),
            RecordMyKeysMode.LAYER, QuantizeStrength.OFF, "MIDI high row"
        )
        assertTrue(take != null)
        assertTrue(project.patterns[0].channels[39].notes.any { it.midi == 60 })
        // Switch to Synth target: held notes release, new notes go to
        // the synth only, pitch bend reaches it, grid rows untouched.
        router.handle(MidiKeyboardEvent.NoteOn(0, 62, 100))
        router.setTarget(MidiKeyboardTarget.SYNTH)
        router.handle(MidiKeyboardEvent.NoteOn(0, 65, 100))
        router.handle(MidiKeyboardEvent.PitchBend(0, 0.5f))
        router.handle(MidiKeyboardEvent.NoteOff(0, 65, 0))
        assertEquals(
            listOf(
                "on:KEYS:60", "off:KEYS:60",
                "on:KEYS:62", "off:KEYS:62",
                "on:SYNTH:65", "bend", "off:SYNTH:65"
            ),
            events
        )
        assertEquals(40, ChannelRows.rowCount(project))
    }

    @Test
    fun differentOrderRemoveThenAddThenRecordThenExport() {
        // Same operations, different order: shrink below the old cap,
        // grow past it again, record, then save/export — exact.
        val project = project(rows = 30)
        while (ChannelRows.rowCount(project) > 5) {
            assertTrue(ChannelRows.remove(project, ChannelRows.rowCount(project) - 1))
        }
        val instruments = InstrumentId.values()
        var i = 0
        while (ChannelRows.rowCount(project) < 45) {
            ChannelRows.add(project, instruments[i % instruments.size]); i++
        }
        val take = RecordMyKeys.applyTake(
            project, project.patterns[0],
            listOf(CapturedKey(44, 67, 0.9f, 2.0, 1.0)),
            RecordMyKeysMode.LAYER, QuantizeStrength.OFF, "Order test"
        )
        assertTrue(take != null)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(45, loaded.patterns[0].channels.size)
        assertTrue(loaded.patterns[0].channels[44].notes.any { it.midi == 67 })
        val info = MidiExport.readInfo(MidiExport.exportPattern(loaded, 0))
        assertTrue("midi notes ${info.noteOnCount}", info.noteOnCount >= 2)
    }
}
