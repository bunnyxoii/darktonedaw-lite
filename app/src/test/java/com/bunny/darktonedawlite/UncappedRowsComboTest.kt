package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.ChannelRows
import com.bunny.darktonedawlite.engine.Engine
import com.bunny.darktonedawlite.engine.GridLength
import com.bunny.darktonedawlite.engine.InstrumentId
import com.bunny.darktonedawlite.engine.MidiExport
import com.bunny.darktonedawlite.engine.MidiKeyboardCallbacks
import com.bunny.darktonedawlite.engine.MidiKeyboardParser
import com.bunny.darktonedawlite.engine.MidiKeyboardRouter
import com.bunny.darktonedawlite.engine.MidiKeyboardTarget
import com.bunny.darktonedawlite.engine.MusicFingerprint
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.PlayMode
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.ProjectIO
import com.bunny.darktonedawlite.engine.QuantizeStrength
import com.bunny.darktonedawlite.engine.RenderSession
import com.bunny.darktonedawlite.engine.SAMPLE_RATE
import com.bunny.darktonedawlite.engine.ScrollMemory
import com.bunny.darktonedawlite.engine.ScrollPosition
import com.bunny.darktonedawlite.engine.SimpleRecord
import com.bunny.darktonedawlite.engine.SimpleRecordSession
import com.bunny.darktonedawlite.engine.TakeMode
import com.bunny.darktonedawlite.engine.TrackMix
import com.bunny.darktonedawlite.engine.VocalChain
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalPreset
import com.bunny.darktonedawlite.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

/**
 * Combination testing for uncapped rows (v2.3.4): many rows together
 * with recording, vocals, Stop Vocals, grid-length switching, MIDI
 * keyboard, save/load/export — in different orders — must all keep
 * working, and the pattern must only change when changed by hand.
 */
class UncappedRowsComboTest {

    private fun projectWithRows(rows: Int, patterns: Int = 1): Project {
        val project = Project("Combo", 120.0)
        project.patterns.clear()
        repeat(patterns) { project.patterns.add(Pattern("Pattern ${it + 1}", 32)) }
        while (project.patterns[0].channels.size < rows) {
            ChannelRows.addRow(project, InstrumentId.BASS,
                currentPattern = project.patterns[0])
        }
        project.blocks.clear()
        project.blocks.add(Block(0, 0))
        project.blocks.add(Block(0, 2))
        return project
    }

    private fun noteEveryRow(project: Project, patternIndex: Int = 0) {
        for ((index, channel) in
            project.patterns[patternIndex].channels.withIndex()) {
            channel.name = "Row ${index + 1}"
            channel.volume = 0.25f
            channel.notes.add(NoteEvent(
                (index % 16).toDouble(), 1.0,
                channel.instrument.defaultMidi, 0.7f))
        }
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

    private fun sine(seconds: Double): FloatArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(n) {
            (sin(2.0 * Math.PI * 220.0 * it / SAMPLE_RATE) * 0.5).toFloat()
        }
    }

    @Test
    fun recordKeysIntoHighRowWhilePatternPlays() {
        val project = projectWithRows(40)
        noteEveryRow(project)
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.patternIndex = 0
        session.seekStep(0.0)
        assertTrue(rmsOf(render(session, 0.5)) > 0.001)
        // Record My Keys into row 40 (index 39) while it plays.
        val record = SimpleRecordSession(120.0, 0, 39, tappedAtMs = 0)
        record.noteOn(45, 0.9f, 39, 0)
        record.noteOff(45, 125)
        record.noteOn(48, 0.9f, 39, 250)
        record.noteOff(48, 375)
        assertTrue(rmsOf(render(session, 0.5)) > 0.001)
        val played = record.finish(500)
        val result = SimpleRecord.applyTake(
            project, 0, played, 120.0, TakeMode.LAYER,
            QuantizeStrength.LIGHT, 0.0, "Combo take")
        assertEquals(setOf(39), result!!.channelIndices)
        val row40 = project.patterns[0].channels[39]
        assertTrue(row40.notes.any { it.midi == 45 })
        assertTrue(row40.notes.any { it.midi == 48 })
        // Playback still works with the take in the high row.
        session.seekStep(0.0)
        assertTrue(rmsOf(render(session, 0.5)) > 0.001)
    }

    @Test
    fun manyRowsVocalsOverGridThenStopVocals() {
        val project = projectWithRows(40)
        noteEveryRow(project)
        val track = TrackMix.ensureTracks(project).first()
        track.preset = VocalPreset.CLEAN
        track.params = VocalChain.paramsFor(VocalPreset.CLEAN)
            .apply { space = 0f }
        project.vocalClips.add(VocalClip(
            "take.wav", 0, VocalPreset.CLEAN,
            params = VocalChain.paramsFor(VocalPreset.CLEAN)
                .apply { space = 0f },
            trackId = track.id))
        val before = MusicFingerprint.of(project)
        val session = RenderSession(project, mapOf("take.wav" to sine(4.0)))
        session.mode = PlayMode.PATTERN
        session.patternIndex = 0
        session.patternVocals = true
        session.musicOverride = true
        session.vocalsOverride = true
        session.seekStep(0.0)
        val withVocals = render(session, 1.0)
        assertTrue(rmsOf(withVocals) > 0.01)
        // ■ Stop Vocals: vocals stop, 40-row grid music keeps playing,
        // pattern untouched.
        session.vocalsOverride = false
        session.patternVocals = false
        session.stopVocalPlaybacks()
        val gridOnly = render(session, 1.0)
        assertTrue("grid music keeps playing", rmsOf(gridOnly) > 0.001)
        assertTrue(rmsOf(gridOnly) < rmsOf(withVocals) * 0.9)
        assertEquals(before, MusicFingerprint.of(project))
        assertEquals(40, project.patterns[0].channels.size)
    }

    @Test
    fun addRemoveDuplicateWhilePlaying() {
        val project = projectWithRows(30, patterns = 2)
        noteEveryRow(project)
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.patternIndex = 0
        session.seekStep(0.0)
        render(session, 0.25)
        // Add, duplicate and remove between audio blocks, as the UI
        // does while the transport runs.
        ChannelRows.addRow(project, InstrumentId.LEAD,
            currentPattern = project.patterns[0])
        render(session, 0.25)
        ChannelRows.duplicateRow(project, 29,
            currentPattern = project.patterns[0])
        render(session, 0.25)
        assertEquals(32, project.patterns[0].channels.size)
        assertTrue(ChannelRows.removeRow(project, 31))
        val audio = render(session, 0.5)
        assertEquals(31, project.patterns[0].channels.size)
        assertEquals(31, project.patterns[1].channels.size)
        assertTrue(rmsOf(audio) > 0.001)
    }

    @Test
    fun removeSelectedPlayingRowWithNotesInOtherPatterns() {
        val project = projectWithRows(40, patterns = 3)
        noteEveryRow(project, 0)
        noteEveryRow(project, 1)
        noteEveryRow(project, 2)
        val session = RenderSession(project)
        session.mode = PlayMode.SONG
        session.seekStep(0.0)
        render(session, 0.25)
        // Remove row 40 (the "selected" high row) mid-playback.
        assertTrue(ChannelRows.removeRow(project, 39))
        for (pattern in project.patterns) {
            assertEquals(39, pattern.channels.size)
            assertEquals("Row 39", pattern.channels[38].name)
            assertEquals(1, pattern.channels[38].notes.size)
        }
        assertTrue(rmsOf(render(session, 0.5)) > 0.001)
        // Removing a middle row keeps every other row's notes.
        assertTrue(ChannelRows.removeRow(project, 0))
        assertEquals("Row 2", project.patterns[0].channels[0].name)
        assertEquals(38, project.patterns[0].channels.size)
    }

    @Test
    fun gridLengthSwitchingWithManyRowsKeepsNotes() {
        val project = projectWithRows(40)
        noteEveryRow(project)
        // A note far out at step 60 (past 16/32, inside 64/Full).
        project.patterns[0].channels[39].notes.add(
            NoteEvent(60.0, 1.0, 45, 0.9f))
        val notesBefore = project.patterns[0].channels.sumOf { it.notes.size }
        for (steps in listOf(16, 32, 64,
            GridLength.wholeSongSteps(32, 4, 120.0), 32, 16)) {
            project.patterns[0].lengthSteps = steps
            val session = RenderSession(project)
            session.mode = PlayMode.PATTERN
            session.patternIndex = 0
            session.seekStep(0.0)
            render(session, 0.25)
            // Switching grid length never deletes rows or notes.
            assertEquals(40, project.patterns[0].channels.size)
            assertEquals(notesBefore,
                project.patterns[0].channels.sumOf { it.notes.size })
        }
        assertTrue(project.patterns[0].channels[39].notes
            .any { it.startStep == 60.0 })
    }

    @Test
    fun saveLoadExportMidiAndStemsInDifferentOrders() {
        val project = projectWithRows(40)
        noteEveryRow(project)
        // Export first, then save/load, then export again: same counts.
        val midiBefore = MidiExport.readInfo(MidiExport.exportSong(project))
        val saved = ProjectIO.save(project)
        val loaded = ProjectIO.load(saved)
        ChannelRows.normalizeRows(loaded)
        assertEquals(40, loaded.patterns[0].channels.size)
        val midiAfter = MidiExport.readInfo(MidiExport.exportSong(loaded))
        assertEquals(midiBefore.trackCount, midiAfter.trackCount)
        assertEquals(midiBefore.noteOnCount, midiAfter.noteOnCount)
        assertEquals(41, midiAfter.trackCount)
        // WAV render + stems from the loaded copy, high rows included.
        assertTrue(Engine.renderProject(loaded)
            .maxOf { abs(it) } > 0.01f)
        for (row in listOf(24, 39)) {
            val stem = Engine.renderStemByIndex(
                loaded, row, emptyMap(), emptyMap(), emptyMap())
            assertTrue(stem.maxOf { abs(it) } > 0.001f)
        }
        // And the loaded copy saves back byte-identical.
        assertEquals(saved, ProjectIO.save(loaded))
    }

    @Test
    fun midiKeyboardIntoHighRowRecords() {
        val project = projectWithRows(40)
        val record = SimpleRecordSession(120.0, 0, 39, tappedAtMs = 0)
        var now = 0L
        val callbacks = object : MidiKeyboardCallbacks {
            override fun noteOn(
                target: MidiKeyboardTarget, note: Int, velocity: Float
            ) {
                // Keys target = chosen row (row 40 here).
                record.noteOn(note, velocity, 39, now)
            }
            override fun noteOff(target: MidiKeyboardTarget, note: Int) {
                record.noteOff(note, now)
            }
        }
        val router = MidiKeyboardRouter(callbacks)
        val parser = MidiKeyboardParser()
        fun feed(vararg bytes: Int) {
            router.handleAll(parser.feed(
                ByteArray(bytes.size) { bytes[it].toByte() }))
        }
        now = 0; feed(0x90, 45, 110)
        now = 125; feed(0x80, 45, 0)
        now = 250; feed(0x90, 50, 100)
        now = 375; feed(0x90, 50, 0) // velocity 0 = release
        val result = SimpleRecord.applyTake(
            project, 0, record.finish(500), 120.0, TakeMode.LAYER,
            QuantizeStrength.LIGHT, 0.0, "MIDI take")
        assertEquals(setOf(39), result!!.channelIndices)
        val midis = project.patterns[0].channels[39].notes.map { it.midi }
        assertTrue(45 in midis && 50 in midis)
    }

    @Test
    fun removeRowBeforeRecordedRowMidTakeTakeFollowsItsRow() {
        val project = projectWithRows(40)
        project.patterns[0].channels[39].name = "Target row"
        val record = SimpleRecordSession(120.0, 0, 39, tappedAtMs = 0)
        record.noteOn(45, 0.9f, 39, 0)
        record.noteOff(45, 125)
        // Remove row 1 mid-take: target row slides 40 -> 39, and the
        // take must follow it, not land on the row after it.
        assertTrue(ChannelRows.removeRow(project, 0))
        record.onRowRemoved(0)
        val result = SimpleRecord.applyTake(
            project, 0, record.finish(250), 120.0, TakeMode.LAYER,
            QuantizeStrength.LIGHT, 0.0, "Shifted take")
        assertEquals(setOf(38), result!!.channelIndices)
        assertEquals("Target row", project.patterns[0].channels[38].name)
        assertTrue(project.patterns[0].channels[38].notes
            .any { it.midi == 45 })
    }

    @Test
    fun removeRecordedRowMidTakeDropsOnlyThoseNotes() {
        val project = projectWithRows(40)
        noteEveryRow(project)
        val record = SimpleRecordSession(120.0, 0, 39, tappedAtMs = 0)
        record.noteOn(45, 0.9f, 39, 0)
        record.noteOff(45, 125)
        record.noteOn(50, 0.9f, 38, 250)
        record.noteOff(50, 375)
        // The recorded row itself is removed mid-take.
        assertTrue(ChannelRows.removeRow(project, 39))
        record.onRowRemoved(39)
        val result = SimpleRecord.applyTake(
            project, 0, record.finish(500), 120.0, TakeMode.LAYER,
            QuantizeStrength.LIGHT, 0.0, "Partial take")
        assertEquals(setOf(38), result!!.channelIndices)
        assertTrue(project.patterns[0].channels[38].notes
            .any { it.midi == 50 })
        assertTrue(project.patterns[0].channels.none { channel ->
            channel.notes.any { it.midi == 45 }
        })
    }

    @Test
    fun scrollSelectionAndHighRowSurviveRebuildAndReload() {
        // Rotation/tab logic: scroll places and the chosen high row
        // are remembered, and reloading never truncates to 24.
        val project = projectWithRows(40)
        noteEveryRow(project)
        val memory = ScrollMemory()
        memory.save("tab:PATTERN", 0, 2400)
        memory.save("pattern:grid", 1800, 0)
        assertEquals(ScrollPosition(0, 2400), memory.restore("tab:PATTERN"))
        assertEquals(ScrollPosition(1800, 0), memory.restore("pattern:grid"))
        val before = MusicFingerprint.of(project)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val rowCount = ChannelRows.normalizeRows(loaded)
        assertEquals(40, rowCount)
        // A remembered selection of row 40 stays valid (no 24 clamp).
        assertEquals(39, 39.coerceIn(0, rowCount - 1))
        assertEquals(before, MusicFingerprint.of(loaded))
    }

    @Test
    fun addRowsWhileVocalsPlayThenStopVocalsThenRemove() {
        val project = projectWithRows(28)
        noteEveryRow(project)
        val track = TrackMix.ensureTracks(project).first()
        track.preset = VocalPreset.CLEAN
        track.params = VocalChain.paramsFor(VocalPreset.CLEAN)
            .apply { space = 0f }
        project.vocalClips.add(VocalClip(
            "take.wav", 0, VocalPreset.CLEAN,
            params = VocalChain.paramsFor(VocalPreset.CLEAN)
                .apply { space = 0f },
            trackId = track.id))
        val session = RenderSession(project, mapOf("take.wav" to sine(4.0)))
        session.mode = PlayMode.PATTERN
        session.patternIndex = 0
        session.patternVocals = true
        session.musicOverride = true
        session.vocalsOverride = true
        session.seekStep(0.0)
        render(session, 0.5)
        // Grow past the old cap while vocals + grid play...
        repeat(12) {
            ChannelRows.addRow(project, InstrumentId.PAD,
                currentPattern = project.patterns[0])
        }
        assertEquals(40, project.patterns[0].channels.size)
        render(session, 0.5)
        // ...stop the vocals (music keeps going)...
        session.vocalsOverride = false
        session.patternVocals = false
        session.stopVocalPlaybacks()
        assertTrue(rmsOf(render(session, 0.5)) > 0.001)
        // ...then remove rows and save: everything still consistent.
        assertTrue(ChannelRows.removeRow(project, 39))
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(39, loaded.patterns[0].channels.size)
        assertEquals(1, loaded.vocalClips.size)
    }
}
