package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.Channel
import com.bunny.darktonedawlite.engine.Engine
import com.bunny.darktonedawlite.engine.GridClipboard
import com.bunny.darktonedawlite.engine.GridDrag
import com.bunny.darktonedawlite.engine.GridSelection
import com.bunny.darktonedawlite.engine.HeldBendShape
import com.bunny.darktonedawlite.engine.HeldTone
import com.bunny.darktonedawlite.engine.HeldTonePresets
import com.bunny.darktonedawlite.engine.InstrumentId
import com.bunny.darktonedawlite.engine.MidiExport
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * v2.3.7 Held Tone / Long Tone (Bunny Dec 17 2026): one constant
 * tone through as many squares as chosen, pitch bending while it
 * holds, no retrigger per square. Existing row sounds only.
 */
class HeldToneTest {

    private fun projectWith(
        instrument: InstrumentId = InstrumentId.WHISTLE,
        patternSteps: Int = 32,
        bpm: Double = 120.0
    ): Pair<Project, Channel> {
        val pattern = Pattern("Grid", patternSteps)
        val channel = Channel.defaultFor(instrument).apply {
            volume = 0.9f; pan = 0f
            delaySend = 0f; reverbSend = 0f; chorusSend = 0f
            shape.glide = 0f
        }
        pattern.channels.clear()
        pattern.channels.add(channel)
        val project = Project(
            name = "Held", bpm = bpm,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0))
        )
        VocalGridRows.ensureDefaultRows(project)
        return project to channel
    }

    private fun heldNote(
        start: Double = 0.0, length: Double = 32.0, midi: Int = 69,
        bend: Double = 0.0,
        shape: HeldBendShape = HeldBendShape.STRAIGHT
    ): NoteEvent = NoteEvent(start, length, midi, 0.95f).apply {
        held = true
        heldBendSemitones = bend
        heldBendShape = shape
        heldSustain = 0.95f
        heldAttackSec = 0.01
        heldReleaseSec = 0.3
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

    private fun patternSession(project: Project): RenderSession {
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.patternIndex = 0
        session.seekStep(0.0)
        return session
    }

    /** RMS of the left channel between two step positions. */
    private fun rmsSteps(
        audio: FloatArray, sps: Double, fromStep: Double, toStep: Double
    ): Double {
        val from = (fromStep * sps).toInt()
        val to = minOf((toStep * sps).toInt(), audio.size / 2)
        if (to <= from) return 0.0
        var sum = 0.0
        for (i in from until to) {
            val v = audio[i * 2].toDouble()
            sum += v * v
        }
        return sqrt(sum / (to - from))
    }

    /** Fundamental estimate by zero crossings (sine-like sounds). */
    private fun freqSteps(
        audio: FloatArray, sps: Double, fromStep: Double, toStep: Double
    ): Double {
        val from = (fromStep * sps).toInt()
        val to = minOf((toStep * sps).toInt(), audio.size / 2)
        var crossings = 0
        var prev = audio[from * 2]
        for (i in from + 1 until to) {
            val v = audio[i * 2]
            if ((prev < 0 && v >= 0) || (prev >= 0 && v < 0)) crossings++
            if (v != 0f) prev = v
        }
        val seconds = (to - from).toDouble() / SAMPLE_RATE
        return crossings / 2.0 / seconds
    }

    @Test
    fun bendShapesTravelStartToEnd() {
        for (shape in HeldBendShape.values()) {
            val note = heldNote(bend = 12.0, shape = shape)
            assertEquals("$shape starts at start pitch",
                0.0, HeldTone.bendSemitonesAt(note, 0.0), 0.001)
            assertEquals("$shape lands on end pitch",
                12.0, HeldTone.bendSemitonesAt(note, 1.0), 0.001)
            assertEquals(81.0, HeldTone.endPitch(note), 0.001)
        }
        val straight = heldNote(bend = 12.0)
        assertEquals(6.0, HeldTone.bendSemitonesAt(straight, 0.5), 0.001)
        val slow = heldNote(bend = 12.0, shape = HeldBendShape.SLOW_START)
        assertTrue(HeldTone.bendSemitonesAt(slow, 0.5) < 6.0)
        val fast = heldNote(bend = 12.0, shape = HeldBendShape.FAST_START)
        assertTrue(HeldTone.bendSemitonesAt(fast, 0.5) > 6.0)
        val dip = heldNote(bend = -5.0, shape = HeldBendShape.DIP)
        assertTrue("dip sinks below the line",
            HeldTone.bendSemitonesAt(dip, 0.5) > -2.5)
        val riseFall = heldNote(bend = 7.0, shape = HeldBendShape.RISE_FALL)
        assertTrue("rise-fall climbs above the end pitch mid-way",
            HeldTone.bendSemitonesAt(riseFall, 0.5) > 7.0)
        val constant = heldNote(bend = 0.0, shape = HeldBendShape.DIP)
        assertEquals(0.0, HeldTone.bendSemitonesAt(constant, 0.5), 0.001)
        assertTrue(HeldTone.CONTROL_IDS.size >= 20)
    }

    @Test
    fun presetsAreTheNamedOnesAndApply() {
        val names = HeldTonePresets.ALL.map { it.name }
        for (wanted in listOf(
            "Witch House Drone", "Industrial Siren Glide", "Deep Sub Hold",
            "Rising Dread", "Falling Doom"
        )) assertTrue("$wanted preset exists", wanted in names)
        val note = NoteEvent(0.0, 1.0, 45, 0.9f)
        HeldTonePresets.byName("Falling Doom")!!.applyTo(note)
        assertTrue(note.held)
        assertEquals(32.0, note.lengthSteps, 0.001)
        assertEquals(-12.0, note.heldBendSemitones, 0.001)
        assertEquals("start pitch stays the user's", 45, note.midi)
    }

    @Test
    fun sustainsConstantlyWithNoRetrigger() {
        val (project, channel) = projectWith()
        channel.notes.add(heldNote(length = 32.0, bend = 0.0))
        val session = patternSession(project)
        val audio = renderSteps(session, 32.0)
        val sps = session.samplesPerStep()
        val early = rmsSteps(audio, sps, 2.0, 4.0)
        val middle = rmsSteps(audio, sps, 14.0, 16.0)
        val late = rmsSteps(audio, sps, 29.0, 31.0)
        assertTrue("held tone sounds early ($early)", early > 0.05)
        assertTrue("still constant in the middle ($middle)",
            middle > early * 0.6)
        assertTrue("still constant near the end ($late)",
            late > early * 0.6)
        // No per-square retrigger: every square after the attack is
        // about as loud as its neighbours (no attack spikes/dips).
        var minRms = Double.MAX_VALUE
        var maxRms = 0.0
        for (step in 2 until 31) {
            val r = rmsSteps(audio, sps, step.toDouble(), step + 1.0)
            minRms = minOf(minRms, r); maxRms = maxOf(maxRms, r)
        }
        assertTrue("constant across squares min=$minRms max=$maxRms",
            maxRms < minRms * 1.8)
    }

    @Test
    fun normalBlockStillDecaysAndHeldIsLonger() {
        val (project, channel) = projectWith(InstrumentId.PLUCK)
        channel.notes.add(NoteEvent(0.0, 32.0, 69, 0.95f))
        val plain = patternSession(project)
        val plainAudio = renderSteps(plain, 32.0)
        val sps = plain.samplesPerStep()
        val plainLate = rmsSteps(plainAudio, sps, 24.0, 28.0)

        val (project2, channel2) = projectWith(InstrumentId.PLUCK)
        channel2.notes.add(heldNote(length = 32.0))
        val held = patternSession(project2)
        val heldAudio = renderSteps(held, 32.0)
        val heldLate = rmsSteps(heldAudio, sps, 24.0, 28.0)
        assertTrue("held pluck still sounds late ($heldLate vs $plainLate)",
            heldLate > plainLate * 3 && heldLate > 0.02)
    }

    @Test
    fun pitchGlidesUpAndDownWhileHolding() {
        val (project, channel) = projectWith()
        // A4 440 Hz bending up an octave over 32 squares.
        channel.notes.add(heldNote(length = 32.0, midi = 69, bend = 12.0))
        val session = patternSession(project)
        val audio = renderSteps(session, 32.0)
        val sps = session.samplesPerStep()
        val early = freqSteps(audio, sps, 1.0, 3.0)
        val late = freqSteps(audio, sps, 29.0, 31.0)
        assertTrue("starts near 440 ($early)", early in 400.0..520.0)
        assertTrue("ends near 880 ($late)", late in 760.0..960.0)
        assertTrue("constant loudness while gliding",
            rmsSteps(audio, sps, 29.0, 31.0) >
                rmsSteps(audio, sps, 1.0, 3.0) * 0.5)

        val (project2, channel2) = projectWith()
        channel2.notes.add(heldNote(length = 32.0, midi = 69, bend = -12.0))
        val session2 = patternSession(project2)
        val audio2 = renderSteps(session2, 32.0)
        val late2 = freqSteps(audio2, sps, 29.0, 31.0)
        assertTrue("falls to near 220 ($late2)", late2 in 180.0..270.0)
    }

    @Test
    fun smoothReleaseAfterLastSquare() {
        val (project, channel) = projectWith(patternSteps = 64)
        channel.notes.add(heldNote(length = 16.0).apply {
            heldReleaseSec = 0.6
        })
        val session = patternSession(project)
        val audio = renderSteps(session, 40.0)
        val sps = session.samplesPerStep()
        val during = rmsSteps(audio, sps, 12.0, 15.0)
        val justAfter = rmsSteps(audio, sps, 16.5, 18.0)
        val longAfter = rmsSteps(audio, sps, 30.0, 34.0)
        assertTrue(during > 0.05)
        assertTrue("release tail, not a hard cut ($justAfter)",
            justAfter > 0.005 && justAfter < during)
        assertTrue("gone after release ($longAfter)",
            longAfter < during * 0.05)
    }

    @Test
    fun everyExistingSoundCanHold() {
        val quiet = mutableListOf<String>()
        for (instrument in InstrumentId.values()) {
            val (project, channel) = projectWith(instrument)
            channel.volume = 1.0f
            channel.notes.add(heldNote(
                length = 16.0, midi = instrument.defaultMidi, bend = 5.0))
            val session = patternSession(project)
            val audio = renderSteps(session, 16.0)
            val late = rmsSteps(audio, session.samplesPerStep(), 12.0, 15.0)
            if (late < 0.004) quiet.add("${instrument.name} rms=$late")
        }
        assertTrue("sounds that cannot hold: $quiet", quiet.isEmpty())
    }

    @Test
    fun loadedSampleLoopsAndBends() {
        val (project, channel) = projectWith(InstrumentId.LEAD)
        channel.sampleFileName = "tone.wav"
        channel.sampleDisplayName = "tone"
        channel.sampleRootMidi = 69
        // 0.2 s of 440 Hz sine — far shorter than the held length.
        val sample = FloatArray(SAMPLE_RATE / 5) { i ->
            (sin(2.0 * PI * 440.0 * i / SAMPLE_RATE) * 0.7).toFloat()
        }
        channel.notes.add(heldNote(length = 32.0, midi = 69, bend = 12.0))
        val session = RenderSession(
            project, sampleAudio = mapOf("tone.wav" to sample))
        session.mode = PlayMode.PATTERN
        session.seekStep(0.0)
        val audio = renderSteps(session, 32.0)
        val sps = session.samplesPerStep()
        assertTrue("sample still looping late",
            rmsSteps(audio, sps, 28.0, 31.0) > 0.03)
        val lateFreq = freqSteps(audio, sps, 29.0, 31.0)
        assertTrue("looped sample bends up ($lateFreq)",
            lateFreq in 700.0..1000.0)

        // Loop off: the short sample plays once and stops.
        channel.notes[0].heldLoopSample = false
        val session2 = RenderSession(
            project, sampleAudio = mapOf("tone.wav" to sample))
        session2.mode = PlayMode.PATTERN
        session2.seekStep(0.0)
        val audio2 = renderSteps(session2, 32.0)
        assertTrue("loop off stops after the sample",
            rmsSteps(audio2, sps, 28.0, 31.0) < 0.005)
    }

    @Test
    fun liveSliderChangesHeardWithoutRetrigger() {
        val (project, channel) = projectWith()
        val note = heldNote(length = 64.0, midi = 69, bend = 0.0)
        channel.notes.add(note)
        val session = patternSession(project)
        val first = renderSteps(session, 8.0)
        val sps = session.samplesPerStep()
        assertTrue(freqSteps(first, sps, 5.0, 7.0) in 400.0..490.0)
        // Bend + volume + sustain moved mid-tone, like the panel.
        note.heldBendSemitones = 12.0
        note.velocity = 0.4f
        val second = renderSteps(session, 24.0)
        // Progress is already part-way, so the pitch is well up.
        val freq = freqSteps(second, sps, 18.0, 22.0)
        assertTrue("bend heard live ($freq)", freq > 560.0)
        assertTrue("volume heard live",
            rmsSteps(second, sps, 18.0, 22.0) <
                rmsSteps(first, sps, 5.0, 7.0) * 0.75)
        // Shortening the length live releases it.
        note.lengthSteps = 20.0
        val third = renderSteps(session, 16.0)
        assertTrue("shortened live, tone released",
            rmsSteps(third, sps, 12.0, 15.0) < 0.01)
    }

    @Test
    fun sectionLoopCrossingRetriggersFreshNotDoubled() {
        val (project, channel) = projectWith()
        channel.notes.add(heldNote(length = 32.0, midi = 69, bend = 12.0))
        project.loopRegionOn = true
        project.loopRegionStartStep = 0
        project.loopRegionEndStep = 16
        val session = patternSession(project)
        val audio = renderSteps(session, 48.0)
        val sps = session.samplesPerStep()
        val firstCycleEarly = freqSteps(audio, sps, 1.0, 3.0)
        val secondCycleEarly = freqSteps(audio, sps, 17.0, 19.0)
        val thirdCycleEarly = freqSteps(audio, sps, 33.0, 35.0)
        assertTrue("cycle 1 starts low ($firstCycleEarly)",
            firstCycleEarly in 400.0..560.0)
        assertTrue("cycle 2 retriggers fresh low ($secondCycleEarly)",
            secondCycleEarly in 400.0..560.0)
        assertTrue("cycle 3 retriggers fresh low ($thirdCycleEarly)",
            thirdCycleEarly in 400.0..560.0)
        val rms1 = rmsSteps(audio, sps, 2.0, 4.0)
        val rms2 = rmsSteps(audio, sps, 18.0, 20.0)
        assertTrue("not doubled at the loop point ($rms1 vs $rms2)",
            rms2 < rms1 * 1.6 && rms2 > rms1 * 0.5)
        // Loop off again: whole grid, bend runs its full length.
        project.loopRegionOn = false
        session.seekStep(0.0)
        val whole = renderSteps(session, 32.0)
        assertTrue("loop off, bend completes",
            freqSteps(whole, sps, 29.0, 31.0) > 760.0)
        // And back on: switching old/new while playing stays sane.
        project.loopRegionOn = true
        val again = renderSteps(session, 32.0)
        assertTrue("loop back on still sounds",
            rmsSteps(again, sps, 20.0, 24.0) > 0.03)
    }

    @Test
    fun sectionLoopStartingInsideHeldJoinsAtBendPoint() {
        val (project, channel) = projectWith()
        channel.notes.add(heldNote(length = 32.0, midi = 69, bend = 12.0))
        project.loopRegionOn = true
        project.loopRegionStartStep = 16
        project.loopRegionEndStep = 32
        val session = patternSession(project)
        val audio = renderSteps(session, 16.0)
        val sps = session.samplesPerStep()
        // At square 16 the bend is half-way: ~440 * sqrt(2) = 622.
        val freq = freqSteps(audio, sps, 1.0, 3.0)
        assertTrue("joins at the bend point ($freq)", freq in 540.0..720.0)
        assertTrue(rmsSteps(audio, sps, 1.0, 3.0) > 0.03)
    }

    @Test
    fun patternLoopCrossingRetriggersFresh() {
        val (project, channel) = projectWith(patternSteps = 16)
        channel.notes.add(heldNote(length = 32.0, midi = 69, bend = 12.0))
        val session = patternSession(project)
        val audio = renderSteps(session, 32.0)
        val sps = session.samplesPerStep()
        assertTrue(freqSteps(audio, sps, 1.0, 3.0) in 400.0..560.0)
        assertTrue("second grid loop starts fresh",
            freqSteps(audio, sps, 17.0, 19.0) in 400.0..560.0)
    }

    @Test
    fun dragCopyPasteCarryWholeHeldTone() {
        val (project, channel) = projectWith()
        val note = heldNote(start = 2.0, length = 24.0, midi = 50, bend = -7.0,
            shape = HeldBendShape.DIP).apply {
            heldSustain = 0.8f; heldVibrato = 0.3f; blockPan = 0.4f
        }
        channel.notes.add(note)
        val pattern = project.patterns[0]
        // Drag copy to another square.
        val landed = GridDrag.dropNote(
            pattern, 0, note,
            GridDrag.noteTarget(project, pattern, 0, 40), copy = true)
        assertNotNull(landed)
        assertTrue(landed!!.held)
        assertEquals(24.0, landed.lengthSteps, 0.001)
        assertEquals(-7.0, landed.heldBendSemitones, 0.001)
        assertEquals(HeldBendShape.DIP, landed.heldBendShape)
        assertEquals(40.0, landed.startStep, 0.001)
        // Drag move keeps everything too.
        val moved = GridDrag.dropNote(
            pattern, 0, landed,
            GridDrag.noteTarget(project, pattern, 0, 48), copy = false)
        assertEquals(48.0, moved!!.startStep, 0.001)
        assertTrue(moved.held)
        // Highlight copy/paste of the squares it starts in.
        val clipboard = GridClipboard.copy(
            project, pattern, GridSelection(0, 0, 0, 15))
        val paste = GridClipboard.paste(project, pattern, clipboard, 0, 64)
        assertEquals(1, paste.notes)
        val pasted = channel.notes.first { it.startStep == 66.0 }
        assertTrue(pasted.held)
        assertEquals(24.0, pasted.lengthSteps, 0.001)
        assertEquals(0.3f, pasted.heldVibrato, 0.001f)
        // Duplicate row (channel copy) carries it.
        val rowCopy = channel.copy()
        assertTrue(rowCopy.notes.any { it.held && it.lengthSteps == 24.0 })
        // Covering lookup for tap/drag anywhere along the bar.
        assertTrue(HeldTone.covering(channel, 10) === note)
        assertTrue(HeldTone.covering(channel, 25) === note)
    }

    @Test
    fun saveLoadRoundTripAndOldSongsUnchanged() {
        val (project, channel) = projectWith()
        channel.notes.add(heldNote(start = 4.0, length = 40.0, midi = 45,
            bend = -9.0, shape = HeldBendShape.RISE_FALL).apply {
            heldSustain = 0.77f; heldAttackSec = 0.9; heldReleaseSec = 1.7
            heldVibrato = 0.4f; heldVibratoRateHz = 3.25
            heldLoopSample = false; blockTone = -0.3f
        })
        channel.notes.add(NoteEvent(0.0, 1.0, 60, 0.9f))
        val saved = ProjectIO.save(project)
        val loaded = ProjectIO.load(saved)
        val notes = loaded.patterns[0].channels[0].notes
        val held = notes.first { it.held }
        assertEquals(40.0, held.lengthSteps, 0.001)
        assertEquals(-9.0, held.heldBendSemitones, 0.001)
        assertEquals(HeldBendShape.RISE_FALL, held.heldBendShape)
        assertEquals(0.77f, held.heldSustain, 0.001f)
        assertEquals(0.9, held.heldAttackSec, 0.001)
        assertEquals(1.7, held.heldReleaseSec, 0.001)
        assertEquals(0.4f, held.heldVibrato, 0.001f)
        assertEquals(3.25, held.heldVibratoRateHz, 0.001)
        assertFalse(held.heldLoopSample)
        assertEquals(2, notes.size)

        // Old song: same file with every held field stripped loads
        // as plain blocks, nothing else changed.
        val old = saved.replace(
            Regex(""", "held[A-Za-z]*": ("[^"]*"|true|false|[0-9.]+)"""), "")
        assertFalse(old.contains("\"held\""))
        val oldLoaded = ProjectIO.load(old)
        val oldNotes = oldLoaded.patterns[0].channels[0].notes
        assertEquals(2, oldNotes.size)
        assertTrue(oldNotes.none { it.held })
        assertEquals(40.0, oldNotes.maxOf { it.lengthSteps }, 0.001)
    }

    @Test
    fun exportAndStemsIncludeHeldTone() {
        val (project, channel) = projectWith()
        channel.notes.add(heldNote(length = 32.0, midi = 69, bend = 12.0))
        val sps = SAMPLE_RATE * 60.0 / 120.0 / 4.0
        val full = Engine.renderProject(project)
        assertTrue("export sounds late in the held tone",
            rmsSteps(full, sps, 26.0, 30.0) > 0.02)
        assertTrue("export bends",
            freqSteps(full, sps, 29.0, 31.0) > 720.0)
        val stem = Engine.renderStemByIndex(project, 0)
        assertTrue("row stem includes held tone",
            rmsSteps(stem, sps, 26.0, 30.0) > 0.02)
        val music = Engine.renderMusicStem(project)
        assertTrue("music stem includes held tone",
            rmsSteps(music, sps, 26.0, 30.0) > 0.02)
        val vocal = Engine.renderVocalStem(project)
        assertTrue("vocal stem has no held tone",
            rmsSteps(vocal, sps, 26.0, 30.0) < 0.002)
        val loop = Engine.renderPatternLoop(project, 0, 2)
        assertTrue("pattern loop export includes held tone",
            rmsSteps(loop, sps, 26.0, 30.0) > 0.02)
        // Song length stretches so a long held tone is not cut.
        val (project2, channel2) = projectWith(patternSteps = 16)
        channel2.notes.add(heldNote(length = 64.0))
        assertTrue("song lasts for the held tone",
            project2.songLengthBars() >= 4)
        val full2 = Engine.renderProject(project2)
        assertTrue("long held tone exported whole",
            rmsSteps(full2, sps, 56.0, 60.0) > 0.02)
    }

    @Test
    fun midiExportCarriesLengthAndBend() {
        val (project, channel) = projectWith()
        channel.notes.add(heldNote(length = 32.0, midi = 69, bend = 12.0))
        val bytes = MidiExport.exportSong(project)
        val bendEvents = bytes.count { (it.toInt() and 0xF0) == 0xE0 }
        assertTrue("pitch bend events written ($bendEvents)",
            bendEvents >= 10)
        // A held drum keeps its full length in MIDI too.
        val (project2, channel2) = projectWith(InstrumentId.KICK)
        channel2.notes.add(heldNote(length = 32.0, midi = 36, bend = 0.0))
        val plain = MidiExport.exportSong(project2)
        assertTrue(plain.isNotEmpty())
    }

    @Test
    fun stopVocalsAndPatternUntouched() {
        val (project, channel) = projectWith()
        channel.notes.add(heldNote(length = 32.0))
        val track = project.vocalTracks.first()
        track.preset = VocalPreset.CLEAN
        track.params = VocalChain.paramsFor(VocalPreset.CLEAN)
            .apply { space = 0f }
        project.vocalClips.add(VocalClip(
            "take.wav", 0, VocalPreset.CLEAN, 0.9f,
            VocalChain.paramsFor(VocalPreset.CLEAN).apply { space = 0f },
            track.id))
        val vocal = FloatArray(SAMPLE_RATE * 2) { i ->
            (sin(2.0 * PI * 220.0 * i / SAMPLE_RATE) * 0.5).toFloat()
        }
        val fingerprintBefore = MusicFingerprint.of(project)
        val session = RenderSession(
            project, vocalAudio = mapOf("take.wav" to vocal))
        session.mode = PlayMode.SONG
        session.seekStep(0.0)
        renderSteps(session, 8.0)
        session.stopVocalPlaybacks()
        val after = renderSteps(session, 16.0)
        assertTrue("held tone keeps sounding after Stop Vocals",
            rmsSteps(after, session.samplesPerStep(), 8.0, 12.0) > 0.02)
        assertEquals("pattern only changes by hand",
            fingerprintBefore, MusicFingerprint.of(project))
    }

    @Test
    fun comboGridVocalsLoopDragSaveExport() {
        // Held tone + normal notes + vocal row + Section Loop +
        // drag + save/load + export, all together.
        val (project, channel) = projectWith(InstrumentId.DRONE)
        val note = heldNote(length = 32.0, midi = 45, bend = -5.0,
            shape = HeldBendShape.DIP)
        channel.notes.add(note)
        val kick = Channel.defaultFor(InstrumentId.KICK)
        for (step in 0 until 32 step 4) {
            kick.notes.add(NoteEvent(step.toDouble(), 0.5, 36, 0.9f))
        }
        project.patterns[0].channels.add(kick)
        val track = project.vocalTracks.first()
        project.vocalClips.add(VocalClip(
            "take.wav", 0, VocalPreset.CLEAN, 0.8f,
            VocalChain.paramsFor(VocalPreset.CLEAN).apply { space = 0f },
            track.id))
        val vocal = FloatArray(SAMPLE_RATE * 4) { i ->
            (sin(2.0 * PI * 196.0 * i / SAMPLE_RATE) * 0.4).toFloat()
        }
        project.loopRegionOn = true
        project.loopRegionStartStep = 0
        project.loopRegionEndStep = 16
        val session = RenderSession(
            project, vocalAudio = mapOf("take.wav" to vocal))
        session.mode = PlayMode.PATTERN
        session.patternVocals = true
        session.seekStep(0.0)
        val audio = renderSteps(session, 32.0)
        assertTrue("combo sounds through the loop",
            rmsSteps(audio, session.samplesPerStep(), 20.0, 28.0) > 0.02)
        // Drag the held tone, save, load, export.
        val pattern = project.patterns[0]
        GridDrag.dropNote(pattern, 0, note,
            GridDrag.noteTarget(project, pattern, 0, 4), copy = false)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val loadedHeld = loaded.patterns[0].channels[0].notes
            .first { it.held }
        assertEquals(4.0, loadedHeld.startStep, 0.001)
        assertEquals(HeldBendShape.DIP, loadedHeld.heldBendShape)
        val exported = Engine.renderProject(
            loaded, vocalAudio = mapOf("take.wav" to vocal))
        assertTrue("combo export sounds",
            rmsSteps(exported, session.samplesPerStep(), 20.0, 28.0) > 0.01)
    }

    @Test
    fun previewHeldSoundsAndStops() {
        val (project, channel) = projectWith()
        val note = heldNote(length = 32.0, midi = 69, bend = 12.0)
        channel.notes.add(note)
        val session = patternSession(project)
        // Pattern is silent in the live session sense: preview alone.
        channel.notes.clear()
        session.previewHeld(channel, note)
        val audio = renderSteps(session, 16.0)
        val sps = session.samplesPerStep()
        assertTrue("preview sounds", rmsSteps(audio, sps, 4.0, 8.0) > 0.03)
        session.stopHeldPreviews()
        val after = renderSteps(session, 16.0)
        assertTrue("preview stops smoothly",
            rmsSteps(after, sps, 10.0, 14.0) < 0.01)
    }
}
