package com.bunny.cryptwave

import com.bunny.cryptwave.engine.Block
import com.bunny.cryptwave.engine.Channel
import com.bunny.cryptwave.engine.Engine
import com.bunny.cryptwave.engine.GridBlockDrag
import com.bunny.cryptwave.engine.GridClipboardEngine
import com.bunny.cryptwave.engine.GridSelection
import com.bunny.cryptwave.engine.HeldBendShape
import com.bunny.cryptwave.engine.HeldTone
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.MidiExport
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.PlayMode
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.RenderSession
import com.bunny.cryptwave.engine.SAMPLE_RATE
import com.bunny.cryptwave.engine.peakOf
import com.bunny.cryptwave.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Held Tone / Long Tone (Bunny, Dec 17 12:49): one tone through
 * as many blocks as she chooses, constant sound, pitch bending
 * up/down during the hold — industrial / witch house. Live
 * tweaks, Section Loop, drag/copy/paste, save/load, export, old
 * songs, and combinations with the rest of the DAW.
 */
class HeldToneTest {

    private fun project(
        instrument: InstrumentId = InstrumentId.WHISTLE,
        patternSteps: Int = 32
    ): Project {
        val project = Project("Held", 120.0)
        project.patterns.clear()
        val channel = Channel(instrument).apply {
            volume = 0.9f; reverbSend = 0f; delaySend = 0f; chorusSend = 0f
        }
        val pattern = Pattern("Grid", patternSteps, mutableListOf(channel))
        project.patterns.add(pattern)
        for (bar in 0 until 4) project.blocks.add(Block(0, bar))
        return project
    }

    private fun heldNote(
        start: Double = 0.0, blocks: Double = 16.0, midi: Int = 69,
        bend: Double = 0.0, shape: HeldBendShape = HeldBendShape.GLIDE
    ): NoteEvent = NoteEvent(start, blocks, midi, 0.9f).apply {
        heldTone = true
        heldBendSemitones = bend
        heldBendShape = shape
        heldFadeInSec = 0.02
        heldFadeOutSec = 0.1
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

    private fun window(
        audio: FloatArray, fromSec: Double, toSec: Double
    ): FloatArray {
        val from = (fromSec * SAMPLE_RATE).toInt() * 2
        val to = minOf(audio.size, (toSec * SAMPLE_RATE).toInt() * 2)
        return audio.copyOfRange(from.coerceAtLeast(0), to)
    }

    /** Rough fundamental by zero crossings on the left channel. */
    private fun freqOf(audio: FloatArray): Double {
        var crossings = 0
        var prev = 0f
        var frames = 0
        var i = 0
        while (i < audio.size) {
            val v = audio[i]
            if ((prev <= 0f && v > 0f) || (prev >= 0f && v < 0f)) {
                crossings++
            }
            prev = v
            frames++
            i += 2
        }
        if (frames == 0) return 0.0
        return crossings / 2.0 / (frames.toDouble() / SAMPLE_RATE)
    }

    @Test
    fun bendShapesMovePitchAsDescribed() {
        // Glide/straight: start at 0, end at the full amount.
        for (shape in listOf(HeldBendShape.GLIDE, HeldBendShape.STRAIGHT)) {
            assertEquals(0.0, HeldTone.bendSemitonesAt(shape, 12.0, 0.0), 0.001)
            assertEquals(12.0, HeldTone.bendSemitonesAt(shape, 12.0, 1.0), 0.001)
            assertEquals(-5.0, HeldTone.bendSemitonesAt(shape, -5.0, 1.0), 0.001)
        }
        // Rise-fall peaks mid-hold and returns; fall-rise mirrors it.
        assertEquals(
            7.0,
            HeldTone.bendSemitonesAt(HeldBendShape.RISE_FALL, 7.0, 0.5),
            0.001
        )
        assertEquals(
            0.0,
            HeldTone.bendSemitonesAt(HeldBendShape.RISE_FALL, 7.0, 1.0),
            0.001
        )
        assertEquals(
            -7.0,
            HeldTone.bendSemitonesAt(HeldBendShape.FALL_RISE, 7.0, 0.5),
            0.001
        )
        // Wobble waves both ways and ends centred.
        assertTrue(
            HeldTone.bendSemitonesAt(HeldBendShape.WOBBLE, 3.0, 0.125) > 2.9
        )
        assertTrue(
            HeldTone.bendSemitonesAt(HeldBendShape.WOBBLE, 3.0, 0.375) < -2.9
        )
        assertEquals(
            0.0,
            HeldTone.bendSemitonesAt(HeldBendShape.WOBBLE, 3.0, 1.0),
            0.001
        )
        // Amount is clamped, progress is clamped.
        assertEquals(
            24.0,
            HeldTone.bendSemitonesAt(HeldBendShape.GLIDE, 99.0, 2.0),
            0.001
        )
    }

    @Test
    fun presetsAreIndustrialAndWitchHouseReady() {
        assertTrue(HeldTone.PRESETS.size >= 6)
        val names = HeldTone.PRESETS.map { it.name }
        assertTrue(names.any { it.contains("Industrial") })
        assertTrue(names.any { it.contains("Witch House") })
        for (preset in HeldTone.PRESETS) {
            val note = NoteEvent(0.0, 1.0, 57, 0.9f)
            HeldTone.applyPreset(note, preset)
            assertTrue(note.heldTone)
            assertEquals(preset.blocks.toDouble(), note.lengthSteps, 0.001)
            assertEquals(57, note.midi) // start pitch stays hers
            assertTrue(HeldTone.describe(note).contains("Held Tone"))
        }
    }

    @Test
    fun heldToneSustainsConstantlyAcrossAllItsBlocks() {
        val project = project()
        project.patterns[0].channels[0].notes.add(heldNote(blocks = 16.0))
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.seekStep(0.0)
        // 16 steps at 120 BPM = 2 seconds of hold.
        val audio = render(session, 2.0)
        // Every block of the hold sounds — no gaps, no decay away.
        for (step in 0 until 16) {
            val rms = rmsOf(window(audio, step * 0.125 + 0.02, (step + 1) * 0.125))
            assertTrue("step $step silent (rms=$rms)", rms > 0.02)
        }
        val early = rmsOf(window(audio, 0.25, 0.75))
        val late = rmsOf(window(audio, 1.4, 1.85))
        assertTrue(
            "held sound decayed: early=$early late=$late",
            late > early * 0.55
        )
    }

    @Test
    fun heldToneDoesNotRetriggerEveryBlock() {
        // A decaying one-shot recipe held: if it retriggered per
        // block there would be attack spikes each step; a true
        // hold is smooth. Pluck sustain is tiny normally.
        val project = project(InstrumentId.PLUCK)
        project.patterns[0].channels[0].notes.add(heldNote(blocks = 16.0))
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.seekStep(0.0)
        val audio = render(session, 2.0)
        val late = rmsOf(window(audio, 1.5, 1.9))
        assertTrue("pluck hold died away (rms=$late)", late > 0.015)
    }

    @Test
    fun pitchBendsUpAndDownDuringHold() {
        // Up an octave over the hold.
        val up = project()
        up.patterns[0].channels[0].notes.add(
            heldNote(bend = 12.0, shape = HeldBendShape.STRAIGHT)
        )
        val upSession = RenderSession(up)
        upSession.mode = PlayMode.PATTERN
        upSession.seekStep(0.0)
        val upAudio = render(upSession, 2.0)
        val startFreq = freqOf(window(upAudio, 0.05, 0.35))
        val endFreq = freqOf(window(upAudio, 1.65, 1.95))
        assertTrue("start freq $startFreq", startFreq in 380.0..520.0)
        assertTrue(
            "bend up failed: $startFreq -> $endFreq",
            endFreq > startFreq * 1.7
        )

        // Down an octave.
        val down = project()
        down.patterns[0].channels[0].notes.add(
            heldNote(bend = -12.0, shape = HeldBendShape.GLIDE)
        )
        val downSession = RenderSession(down)
        downSession.mode = PlayMode.PATTERN
        downSession.seekStep(0.0)
        val downAudio = render(downSession, 2.0)
        val dStart = freqOf(window(downAudio, 0.05, 0.35))
        val dEnd = freqOf(window(downAudio, 1.65, 1.95))
        assertTrue(
            "bend down failed: $dStart -> $dEnd",
            dEnd < dStart * 0.62
        )
    }

    @Test
    fun liveTweaksAreHeardMidHold() {
        val project = project()
        val note = heldNote(blocks = 32.0, bend = 0.0)
        project.patterns[0].channels[0].notes.add(note)
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.seekStep(0.0)
        val before = render(session, 0.5)
        val freqBefore = freqOf(window(before, 0.2, 0.5))
        // Twist the knobs while it plays: bend + volume.
        note.heldBendSemitones = 12.0
        note.heldBendShape = HeldBendShape.STRAIGHT
        val after = render(session, 1.5)
        val freqAfter = freqOf(window(after, 1.1, 1.45))
        assertTrue(
            "live bend not heard: $freqBefore -> $freqAfter",
            freqAfter > freqBefore * 1.35
        )
        val rmsBefore = rmsOf(window(after, 1.1, 1.45))
        note.velocity = 0.15f
        val quiet = render(session, 0.5)
        assertTrue(
            "live volume not heard",
            rmsOf(window(quiet, 0.1, 0.45)) < rmsBefore * 0.6
        )
    }

    @Test
    fun sectionLoopJoinsHeldToneMidHoldAndRepeats() {
        val project = project()
        project.patterns[0].channels[0].notes.add(
            heldNote(blocks = 16.0, bend = 12.0, shape = HeldBendShape.STRAIGHT)
        )
        project.loopRegionOn = true
        project.loopStartStep = 8
        project.loopEndStep = 16
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.loopRegionPlayback = true
        session.seekStep(0.0)
        // Two loop passes = 2 x 8 steps = 2 seconds.
        val audio = render(session, 2.0)
        // Sound is there from the very start of the loop region
        // (joined mid-hold, already bent up), both passes.
        assertTrue(rmsOf(window(audio, 0.02, 0.4)) > 0.02)
        assertTrue(rmsOf(window(audio, 1.02, 1.4)) > 0.02)
        val freq = freqOf(window(audio, 0.1, 0.4))
        assertTrue("loop join pitch wrong: $freq", freq > 560.0)
        // Not doubled up on itself.
        assertTrue("held doubled in loop", peakOf(audio) < 1.05f)
    }

    @Test
    fun seekIntoMiddleOfHoldJoinsAtRightBend() {
        val project = project()
        // One song block only, so the 32-block hold is not
        // re-triggered by the pattern repeating in the next bar.
        project.blocks.clear()
        project.blocks.add(Block(0, 0))
        project.blocks.add(Block(0, 2))
        project.patterns[0].channels[0].notes.add(
            heldNote(blocks = 32.0, bend = 12.0, shape = HeldBendShape.STRAIGHT)
        )
        val session = RenderSession(project)
        session.mode = PlayMode.SONG
        session.seekStep(24.0) // 3/4 through the hold
        val audio = render(session, 0.6)
        assertTrue(rmsOf(window(audio, 0.02, 0.4)) > 0.02)
        val freq = freqOf(window(audio, 0.05, 0.4))
        assertTrue("seek bend wrong: $freq", freq > 700.0)
    }

    @Test
    fun saveLoadRoundTripAndOldSongsUnchanged() {
        val project = project()
        val note = heldNote(
            start = 4.0, blocks = 24.0, midi = 50, bend = -3.5,
            shape = HeldBendShape.WOBBLE
        )
        note.heldFadeInSec = 0.7
        note.heldFadeOutSec = 1.3
        project.patterns[0].channels[0].notes.add(note)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val back = loaded.patterns[0].channels[0].notes.single()
        assertTrue(back.heldTone)
        assertEquals(24.0, back.lengthSteps, 0.001)
        assertEquals(-3.5, back.heldBendSemitones, 0.001)
        assertEquals(HeldBendShape.WOBBLE, back.heldBendShape)
        assertEquals(0.7, back.heldFadeInSec, 0.001)
        assertEquals(1.3, back.heldFadeOutSec, 0.001)
        assertEquals(50, back.midi)

        // An old song (no held fields at all) loads as normal notes.
        val oldJson = ProjectIO.save(project)
            .replace(Regex(", \"heldTone\": (true|false)"), "")
            .replace(Regex(", \"heldBend\": [^,}]+"), "")
            .replace(Regex(", \"heldShape\": \"[^\"]*\""), "")
            .replace(Regex(", \"heldFadeIn\": [^,}]+"), "")
            .replace(Regex(", \"heldFadeOut\": [^,}]+"), "")
        val old = ProjectIO.load(oldJson)
        val oldNote = old.patterns[0].channels[0].notes.single()
        assertFalse(oldNote.heldTone)
        assertEquals(0.0, oldNote.heldBendSemitones, 0.001)
    }

    @Test
    fun dragCopyAndPasteKeepHeldTone() {
        val project = project()
        val note = heldNote(
            blocks = 16.0, bend = 7.0, shape = HeldBendShape.RISE_FALL
        )
        project.patterns[0].channels[0].notes.add(note)
        // Drag copy to step 16.
        val target = GridBlockDrag.noteTarget(
            project.patterns[0], 0, 16, 64, exclude = note
        )
        assertTrue(target.valid)
        assertNotNull(
            GridBlockDrag.dropNote(project.patterns[0], 0, note, target, true)
        )
        val dragged = project.patterns[0].channels[0].notes
            .first { it.startStep == 16.0 }
        assertTrue(dragged.heldTone)
        assertEquals(16.0, dragged.lengthSteps, 0.001)
        assertEquals(7.0, dragged.heldBendSemitones, 0.001)

        // Highlight copy/paste of the held block.
        val clipboard = GridClipboardEngine.capture(
            project, 0, GridSelection.of(0, 0, 0, 15)
        )
        assertEquals(1, clipboard.noteCount)
        val error = GridClipboardEngine.paste(project, 0, clipboard, 0, 16)
        assertNull(error)
        val pasted = project.patterns[0].channels[0].notes
            .filter { it.heldTone }
        assertTrue(pasted.size >= 2)
        assertTrue(pasted.all { it.heldBendShape == HeldBendShape.RISE_FALL })
    }

    @Test
    fun exportAndStemAndMidiCarryHeldTone() {
        val project = project()
        project.patterns[0].channels[0].notes.add(
            heldNote(blocks = 32.0, bend = 12.0, shape = HeldBendShape.GLIDE)
        )
        val mix = Engine.renderProject(project)
        // Still sounding near the end of the 2-bar hold (4 s in
        // song mode the pattern repeats per bar block; check a
        // late window inside the first hold).
        assertTrue(rmsOf(window(mix, 3.2, 3.8)) > 0.01)
        val stem = Engine.renderStemByIndex(project, 0)
        assertTrue(rmsOf(window(stem, 3.2, 3.8)) > 0.01)

        val midi = MidiExport.exportSong(project)
        // Pitch-bend status byte on some channel + bend-range RPN.
        assertTrue(midi.any { (it.toInt() and 0xF0) == 0xE0 })
        assertTrue(midi.isNotEmpty())
    }

    @Test
    fun heldPlusNormalNotesAndLoopCombination() {
        val project = project()
        val channel = project.patterns[0].channels[0]
        channel.notes.add(
            heldNote(blocks = 32.0, bend = -2.0)
        )
        // Normal hits on top of the drone, plus a second held tone.
        for (step in listOf(0, 8, 16, 24)) {
            channel.notes.add(NoteEvent(step.toDouble(), 1.0, 81, 0.7f))
        }
        val second = heldNote(
            start = 16.0, blocks = 16.0, midi = 57, bend = 0.7,
            shape = HeldBendShape.WOBBLE
        )
        channel.notes.add(second)
        project.loopRegionOn = true
        project.loopStartStep = 0
        project.loopEndStep = 32
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.loopRegionPlayback = true
        session.seekStep(0.0)
        val audio = render(session, 8.0) // two full passes
        for (sec in 0 until 8) {
            val rms = rmsOf(window(audio, sec + 0.1, sec + 0.9))
            assertTrue("second $sec silent", rms > 0.015)
        }
        assertTrue(peakOf(audio) <= 1.0f)
        // And it all survives save/load.
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val held = loaded.patterns[0].channels[0].notes.filter { it.heldTone }
        assertEquals(2, held.size)
    }

    @Test
    fun turningHeldOffRestoresNormalBlock() {
        val note = heldNote(blocks = 16.0, bend = 5.0)
        assertTrue(note.hasBlockAdjustments())
        HeldTone.makeNormal(note)
        assertFalse(note.heldTone)
        note.clearBlockAdjustments()
        assertEquals(0.0, note.heldBendSemitones, 0.001)
        assertFalse(note.hasBlockAdjustments())
        // Sanitize clamps wild values.
        val wild = heldNote(blocks = 9999.0, bend = 99.0)
        HeldTone.sanitize(wild)
        assertEquals(
            HeldTone.MAX_BLOCKS.toDouble(), wild.lengthSteps, 0.001
        )
        assertEquals(24.0, wild.heldBendSemitones, 0.001)
        assertTrue(abs(wild.heldEndMidi() - (69 + 24)) < 0.001)
    }

    @Test
    fun anySoundCanBeHeldNotJustPresets() {
        // Bunny Dec 17 14:31: any sound, all DAWs. Every
        // instrument in the picker must sustain as a Held Tone
        // on its own row — presets only set bend/length.
        var checked = 0
        for (inst in InstrumentId.values()) {
            val project = project(inst, patternSteps = 16)
            val channel = project.patterns[0].channels[0]
            val note = NoteEvent(
                0.0, 1.0, inst.defaultMidi, 0.9f
            )
            HeldTone.makeHeld(note, 16)
            channel.notes.add(note)
            assertEquals(inst, channel.instrument)
            val session = RenderSession(project)
            session.mode = PlayMode.PATTERN
            session.seekStep(0.0)
            val audio = render(session, 2.0)
            val late = rmsOf(window(audio, 1.5, 1.9))
            assertTrue(
                "${inst.displayName} held tone silent late (rms=$late)",
                late > 0.004
            )
            checked++
        }
        assertTrue("only $checked sounds checked", checked >= 100)
        // A bend preset never changes the row's sound or pitch.
        val channel = Channel(InstrumentId.PLUCK)
        val note = NoteEvent(0.0, 1.0, 57, 0.9f)
        HeldTone.applyPreset(note, HeldTone.PRESETS[0])
        assertEquals(InstrumentId.PLUCK, channel.instrument)
        assertEquals(57, note.midi)
        assertTrue(note.heldTone)
    }
}
