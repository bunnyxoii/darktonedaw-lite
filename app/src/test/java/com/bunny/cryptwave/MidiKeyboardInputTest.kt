package com.bunny.cryptwave

import com.bunny.cryptwave.engine.MidiKeyboardCallbacks
import com.bunny.cryptwave.engine.MidiKeyboardEvent
import com.bunny.cryptwave.engine.MidiKeyboardParser
import com.bunny.cryptwave.engine.MidiKeyboardRouter
import com.bunny.cryptwave.engine.MidiKeyboardTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import com.bunny.cryptwave.engine.CapturedKey
import com.bunny.cryptwave.engine.Channel
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.QuantizeStrength
import com.bunny.cryptwave.engine.RecordMyKeys
import com.bunny.cryptwave.engine.RecordMyKeysMode
import com.bunny.cryptwave.engine.SynthRecorder
import org.junit.Test

class MidiKeyboardInputTest {
    private class Sink : MidiKeyboardCallbacks {
        val events = mutableListOf<String>()
        override fun noteOn(target: MidiKeyboardTarget, note: Int, velocity: Float) {
            events.add("on:$target:$note:$velocity")
        }
        override fun noteOff(target: MidiKeyboardTarget, note: Int) {
            events.add("off:$target:$note")
        }
        override fun sustain(target: MidiKeyboardTarget, on: Boolean) {
            events.add("sustain:$target:$on")
        }
        override fun pitchBend(value: Float) { events.add("bend:$value") }
        override fun modWheel(value: Float) { events.add("mod:$value") }
        override fun masterVolume(value: Float) { events.add("master:$value") }
        override fun learnCaptured(controller: Int) { events.add("learn:$controller") }
    }

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test fun noteVelocityAndVelocityZeroRelease() {
        val parser = MidiKeyboardParser()
        assertEquals(
            listOf(
                MidiKeyboardEvent.NoteOn(0, 60, 127),
                MidiKeyboardEvent.NoteOff(0, 60, 0)
            ),
            parser.feed(bytes(0x90, 60, 127, 0x90, 60, 0))
        )
    }

    @Test fun runningStatusAndMultipleMessagesInOnePacket() {
        val parser = MidiKeyboardParser()
        assertEquals(
            listOf(
                MidiKeyboardEvent.NoteOn(2, 60, 100),
                MidiKeyboardEvent.NoteOn(2, 64, 90),
                MidiKeyboardEvent.NoteOff(2, 60, 40)
            ),
            parser.feed(bytes(0x92, 60, 100, 64, 90, 0x82, 60, 40))
        )
    }

    @Test fun messageSplitAcrossPackets() {
        val parser = MidiKeyboardParser()
        assertTrue(parser.feed(bytes(0x90, 60)).isEmpty())
        assertEquals(
            listOf(MidiKeyboardEvent.NoteOn(0, 60, 80)),
            parser.feed(bytes(80))
        )
    }

    @Test fun sysexClockAndActiveSensingAreIgnoredSafely() {
        val parser = MidiKeyboardParser()
        val events = parser.feed(
            bytes(0xF0, 0x7E, 1, 2, 0xF8, 3, 0xF7, 0xFE, 0x90, 62, 0xF8, 70)
        )
        assertEquals(listOf(MidiKeyboardEvent.NoteOn(0, 62, 70)), events)
    }

    @Test fun malformedBytesDoNotPoisonLaterNotes() {
        val parser = MidiKeyboardParser()
        val events = parser.feed(bytes(12, 34, 0x90, 60, 0xB0, 64, 127, 0x90, 65, 99))
        assertEquals(
            listOf(
                MidiKeyboardEvent.ControlChange(0, 64, 127),
                MidiKeyboardEvent.NoteOn(0, 65, 99)
            ),
            events
        )
    }

    @Test fun systemCommonClearsRunningStatus() {
        val parser = MidiKeyboardParser()
        parser.feed(bytes(0x90, 60, 100))
        assertTrue(parser.feed(bytes(0xF6, 64, 90)).isEmpty())
    }

    @Test fun pitchBendCentreAndEnds() {
        val parser = MidiKeyboardParser()
        val events = parser.feed(bytes(0xE0, 0, 64, 0xE0, 0, 0, 0xE0, 127, 127))
        assertEquals(0f, (events[0] as MidiKeyboardEvent.PitchBend).value, 0.001f)
        assertEquals(-1f, (events[1] as MidiKeyboardEvent.PitchBend).value, 0.001f)
        assertTrue((events[2] as MidiKeyboardEvent.PitchBend).value > 0.999f)
    }

    @Test fun routerVelocityPedalAndAllNotesOff() {
        val sink = Sink()
        val router = MidiKeyboardRouter(sink)
        router.handleAll(MidiKeyboardParser().feed(bytes(
            0x90, 60, 127, 0xB0, 64, 127, 0x80, 60, 0,
            0x90, 62, 64, 0xB0, 123, 0
        )))
        assertEquals(
            listOf(
                "on:KEYS:60:1.0", "sustain:KEYS:true", "off:KEYS:60",
                "on:KEYS:62:${64 / 127f}", "off:KEYS:62", "sustain:KEYS:false"
            ),
            sink.events
        )
        assertEquals(0, router.heldNoteCount)
    }

    @Test fun targetSwitchReleasesHeldNotesBeforeSynthSounds() {
        val sink = Sink()
        val router = MidiKeyboardRouter(sink)
        router.handle(MidiKeyboardEvent.NoteOn(0, 60, 100))
        router.setTarget(MidiKeyboardTarget.SYNTH)
        router.handle(MidiKeyboardEvent.NoteOn(0, 60, 100))
        router.handle(MidiKeyboardEvent.NoteOff(0, 60, 0))
        assertEquals(
            listOf(
                "on:KEYS:60:${100 / 127f}", "off:KEYS:60",
                "on:SYNTH:60:${100 / 127f}", "off:SYNTH:60"
            ),
            sink.events
        )
    }

    @Test fun disconnectReleasesNotesPedalBendAndMod() {
        val sink = Sink()
        val router = MidiKeyboardRouter(sink, MidiKeyboardTarget.SYNTH)
        router.handle(MidiKeyboardEvent.NoteOn(0, 60, 100))
        router.handle(MidiKeyboardEvent.ControlChange(0, 64, 127))
        router.releaseAll()
        assertTrue(sink.events.contains("off:SYNTH:60"))
        assertTrue(sink.events.contains("sustain:SYNTH:false"))
        assertTrue(sink.events.contains("bend:0.0"))
        assertTrue(sink.events.contains("mod:0.0"))
        assertEquals(0, router.heldNoteCount)
    }

    @Test fun bendAndModOnlyReachSynthSide() {
        val sink = Sink()
        val router = MidiKeyboardRouter(sink)
        router.handle(MidiKeyboardEvent.PitchBend(0, 0.5f))
        router.handle(MidiKeyboardEvent.ControlChange(0, 1, 127))
        assertTrue(sink.events.isEmpty())
        router.setTarget(MidiKeyboardTarget.SYNTH)
        router.handle(MidiKeyboardEvent.PitchBend(0, 0.5f))
        router.handle(MidiKeyboardEvent.ControlChange(0, 1, 127))
        assertEquals(listOf("bend:0.5", "mod:1.0"), sink.events)
    }

    @Test fun learnIgnoresNotesAndPedalThenRemembersKnob() {
        val sink = Sink()
        val router = MidiKeyboardRouter(sink)
        router.startLearningMasterVolume()
        router.handle(MidiKeyboardEvent.NoteOn(0, 60, 100))
        router.handle(MidiKeyboardEvent.ControlChange(0, 64, 127))
        assertTrue(router.learningMasterVolume)
        router.handle(MidiKeyboardEvent.ControlChange(0, 21, 64))
        assertEquals(21, router.learnedMasterVolumeCc)
        router.handle(MidiKeyboardEvent.ControlChange(0, 21, 127))
        assertTrue(sink.events.contains("learn:21"))
        assertTrue(sink.events.contains("master:1.0"))
        router.clearLearnedMasterVolume()
        assertEquals(-1, router.learnedMasterVolumeCc)
    }

    @Test fun sameNoteOnTwoChannelsReleasesIndependently() {
        val sink = Sink()
        val router = MidiKeyboardRouter(sink)
        router.handle(MidiKeyboardEvent.NoteOn(0, 60, 100))
        router.handle(MidiKeyboardEvent.NoteOn(1, 60, 90))
        router.handle(MidiKeyboardEvent.NoteOff(0, 60, 0))
        assertEquals(1, router.heldNoteCount)
        router.handle(MidiKeyboardEvent.NoteOff(1, 60, 0))
        assertEquals(0, router.heldNoteCount)
    }

    @Test fun midiKeysRecordIntoChosenRowLikeTouchKeys() {
        val bass = Channel.defaultFor(InstrumentId.BASS)
        val lead = Channel.defaultFor(InstrumentId.LEAD)
        val pattern = Pattern("P", 16, mutableListOf(bass, lead))
        val project = Project("T", 120.0)
        project.patterns.clear(); project.patterns.add(pattern)
        var now = 0L
        val held = mutableMapOf<Int, Pair<Double, Float>>()
        val captured = mutableListOf<CapturedKey>()
        val sink = object : MidiKeyboardCallbacks {
            override fun noteOn(target: MidiKeyboardTarget, note: Int, velocity: Float) {
                assertEquals(MidiKeyboardTarget.KEYS, target)
                held[note] = RecordMyKeys.stepAtElapsed(now, 120.0, 16) to velocity
            }
            override fun noteOff(target: MidiKeyboardTarget, note: Int) {
                val start = held.remove(note) ?: return
                captured.add(CapturedKey(
                    0, note, start.second, start.first,
                    RecordMyKeys.heldSteps(now - (start.first * 125).toLong(), 120.0, 16)
                ))
            }
        }
        val router = MidiKeyboardRouter(sink)
        val parser = MidiKeyboardParser()
        router.handleAll(parser.feed(bytes(0x90, 60, 127)))
        now = 250
        router.handleAll(parser.feed(bytes(0x80, 60, 0, 0x90, 64, 64)))
        now = 500
        router.handleAll(parser.feed(bytes(0x90, 64, 0)))
        val take = RecordMyKeys.applyTake(
            project, pattern, captured, RecordMyKeysMode.LAYER,
            QuantizeStrength.OFF, "MIDI take"
        )!!
        assertEquals(2, take.addedCount)
        val notes = pattern.channels[0].notes.sortedBy { it.startStep }
        assertEquals(listOf(60, 64), notes.map { it.midi })
        assertEquals(listOf(0.0, 2.0), notes.map { it.startStep })
        assertTrue(pattern.channels[1].notes.isEmpty())
    }

    @Test fun midiSynthNotesRecordThroughSynthRecorderPath() {
        var now = 0L
        val held = mutableMapOf<Int, Pair<Double, Float>>()
        val notes = mutableListOf<com.bunny.cryptwave.engine.SynthNote>()
        val sink = object : MidiKeyboardCallbacks {
            override fun noteOn(target: MidiKeyboardTarget, note: Int, velocity: Float) {
                assertEquals(MidiKeyboardTarget.SYNTH, target)
                held[note] = SynthRecorder.stepAtElapsed(now, 120.0) to velocity
            }
            override fun noteOff(target: MidiKeyboardTarget, note: Int) {
                val start = held.remove(note) ?: return
                notes.add(SynthRecorder.makeNote(
                    note, start.first, SynthRecorder.stepAtElapsed(now, 120.0),
                    start.second, quantizeStrength = 0.0
                ))
            }
        }
        val router = MidiKeyboardRouter(sink, MidiKeyboardTarget.SYNTH)
        val parser = MidiKeyboardParser()
        router.handleAll(parser.feed(bytes(0x90, 65, 100)))
        now = 500
        router.handleAll(parser.feed(bytes(0x80, 65, 0)))
        assertEquals(1, notes.size)
        assertEquals(65, notes[0].midi)
        assertEquals(0.0, notes[0].startStep, 0.0)
        assertEquals(4.0, notes[0].lengthSteps, 0.0)
        assertEquals(100 / 127f, notes[0].velocity, 0.0001f)
    }
}
