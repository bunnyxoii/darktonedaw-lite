package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.PI
import kotlin.math.sin

/**
 * Cross-share final check (Dec 20): same-family bugs found by the
 * CryptWave and DarkTone PC deep tests, plus the DarkFamiliar
 * engine items (row 0 / index -1, held-tone bend direction),
 * checked against this tree. Every test here is a repro from a
 * sibling SHARE-WITH-ALL list, adapted to this app's APIs.
 */
class Deep328CrossTest {

    private fun stereo(seconds: Double, hz: Double = 220.0): FloatArray {
        val frames = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(frames * 2) { i ->
            (sin(2 * PI * hz * (i / 2) / SAMPLE_RATE) * 0.5).toFloat()
        }
    }

    private fun mono(seconds: Double, hz: Double = 262.0): FloatArray =
        FloatArray((seconds * SAMPLE_RATE).toInt()) { i ->
            (sin(2 * PI * hz * i / SAMPLE_RATE) * 0.4).toFloat()
        }

    private fun finite(audio: FloatArray, what: String) {
        assertTrue("$what not finite", audio.all { it.isFinite() })
    }

    private fun song(): Project {
        val pattern = Pattern("Cross", 32)
        for (step in listOf(0, 4, 8, 12)) {
            pattern.channels[0].notes.add(NoteEvent(step.toDouble(), 1.0, 36, 0.9f))
        }
        pattern.channels[5].notes.add(NoteEvent(0.0, 2.0, 38, 0.9f))
        val project = Project(
            name = "Cross", bpm = 120.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0), Block(0, 2))
        )
        VocalGridRows.ensureDefaultRows(project)
        return project
    }

    private fun vocalBlock(
        project: Project, row: Int, startStep: Double, durationSteps: Double = 16.0
    ): VocalClip {
        val track = project.vocalTracks[row]
        val clip = VocalClip(
            "take.wav", 0, track.preset, 0.9f, track.params.copy(),
            trackId = track.id, durationSteps = durationSteps
        )
        VocalGridRows.setBlockStartStep(project, clip, startStep)
        project.vocalClips.add(clip)
        return clip
    }

    // ---- CryptWave 1/5/6: DJ exit scratch/bend, cue-at-end loop, BPM NaN ----

    @Test
    fun djExitClearsScratchAndCueAtEndLoops() {
        val decks = DjDecks()
        decks.deckA.load("A", DjSourceKind.SONG, stereo(8.0), 120.0)
        decks.deckA.play()
        decks.deckA.scratch(2.0)
        decks.stopAll()
        assertNull("scratch cleared on exit", decks.deckA.scratchRate)
        assertFalse(decks.deckA.playing)
        finite(decks.renderBlock(4096), "silent after exit")
        assertEquals(0.0, rmsOf(decks.renderBlock(4096)), 0.0001)

        // Cue at the exact end + loop on + play must wrap, not spin silent.
        val d2 = DjDecks()
        d2.deckA.load("A", DjSourceKind.SONG, stereo(4.0), 120.0)
        d2.crossfader = -1f
        assertTrue(d2.deckA.setLoop(0.0, 4.0))
        d2.deckA.seekSeconds(4.0)
        d2.deckA.cue() // paused: cue here, at the end
        assertTrue(d2.deckA.play())
        val out = d2.renderBlock(SAMPLE_RATE)
        finite(out, "cue-at-end loop")
        assertTrue("cue-at-end loop audible rms=${rmsOf(out)}", rmsOf(out) > 0.003)
        assertTrue(d2.deckA.positionFrames.isFinite())

        // Loop set at the very end (degenerate) then play: still audible.
        val d3 = DjDecks()
        d3.deckA.load("A", DjSourceKind.SONG, stereo(4.0), 120.0)
        d3.crossfader = -1f
        d3.deckA.seekSeconds(4.0)
        d3.deckA.loopBeats(4.0)
        assertTrue(d3.deckA.play())
        val out3 = d3.renderBlock(SAMPLE_RATE)
        finite(out3, "loop-at-end")
        assertTrue("loop-at-end audible", rmsOf(out3) > 0.003)

        // BPM estimate with NaN samples: finite or unknown, never NaN.
        val spiked = stereo(8.0)
        for (i in spiked.indices step 101) spiked[i] = Float.NaN
        val est = DjDeck.estimateBpm(spiked)
        assertTrue("estimate finite $est", est.isFinite())
        val allNan = FloatArray(SAMPLE_RATE * 16) { Float.NaN }
        assertTrue(DjDeck.estimateBpm(allNan).isFinite())
        // NaN-BPM deck: effectiveBpm finite, sync refuses plainly.
        decks.deckA.bpm = Double.NaN
        assertTrue(decks.deckA.effectiveBpm.isFinite())
        decks.deckB.load("B", DjSourceKind.SONG, stereo(4.0), 120.0)
        val msg = decks.deckA.syncTo(decks.deckB)
        assertTrue(msg.contains("not known"))
        assertTrue(decks.deckA.positionFrames.isFinite())
        // Nudge with NaN tempo heals instead of staying NaN.
        decks.deckA.tempoRate = Double.NaN
        assertTrue(decks.deckA.nudge(0.01).isFinite())
    }

    // ---- CryptWave 7: DJ record-mix exists / only decks / exit finishes ----
    // (UI wiring is compile-checked by assemble; engine capture rules here.)

    @Test
    fun djRecordMixCaptureRules() {
        val capture = MixCapture(SAMPLE_RATE)
        capture.start(forDjDecks = true)
        assertTrue(capture.accepts(djActive = true, projectPlaying = false))
        assertFalse(capture.accepts(djActive = false, projectPlaying = true))
        capture.addBlock(ShortArray(2048) { 8000 })
        val mix = capture.stopToStereoFloat()
        assertEquals(2048, mix.size)
        assertFalse(capture.capturing)
        // Project capture never takes decks.
        capture.start(forDjDecks = false)
        assertFalse(capture.accepts(djActive = true, projectPlaying = true))
        assertTrue(capture.accepts(djActive = false, projectPlaying = true))
        capture.stopToStereoFloat()
        // Corrupt capture bounds cannot allocate nonsense.
        val odd = MixCapture(sampleRate = -5, maxFrames = -10)
        odd.start()
        odd.addBlock(ShortArray(100) { 1000 })
        assertTrue(odd.stopToStereoFloat().size <= 100)
    }

    // ---- CryptWave 8 / PC 2/17: paste + drag bounds ----

    @Test
    fun pasteAndDragBoundsRefusePlainly() {
        val project = song()
        val pattern = project.patterns[0]
        vocalBlock(project, 0, 0.0)
        val clip = GridClipboard.copy(
            project, pattern,
            GridSelection(0, pattern.channels.size, 0, 15)
        )
        assertFalse(clip.isEmpty)
        val notesBefore = pattern.channels.sumOf { it.notes.size }
        val blocksBefore = project.vocalClips.size
        for (dest in listOf(4097, 100000, Int.MAX_VALUE)) {
            val r = GridClipboard.paste(project, pattern, clip, 0, dest)
            assertNotNull("paste at $dest refused", r.problem)
            assertEquals(0, r.notes); assertEquals(0, r.blocks)
        }
        assertEquals(notesBefore, pattern.channels.sumOf { it.notes.size })
        assertEquals(blocksBefore, project.vocalClips.size)

        // Paste that would push past 1000 vocal blocks refuses first.
        val big = song()
        val bigPattern = big.patterns[0]
        repeat(1000) { vocalBlock(big, 0, (it % 64).toDouble(), 1.0) }
        val vocalOnly = GridClipboard.copy(
            big, bigPattern,
            GridSelection(bigPattern.channels.size, bigPattern.channels.size, 0, 15)
        )
        val refused = GridClipboard.paste(
            big, bigPattern, vocalOnly, bigPattern.channels.size, 32)
        assertNotNull("1000-block paste refused", refused.problem)
        assertEquals(1000, big.vocalClips.size)

        // Paste that would push a pattern past 50,000 notes refuses first.
        val dense = song()
        val densePattern = dense.patterns[0]
        repeat(50000) {
            densePattern.channels[0].notes.add(NoteEvent(0.0, 1.0, 36, 0.5f))
        }
        val noteClip = GridClipboard.copy(
            dense, densePattern, GridSelection(0, 0, 0, 15))
        val refused2 = GridClipboard.paste(dense, densePattern, noteClip, 0, 16)
        assertNotNull("50000-note paste refused", refused2.problem)
        assertEquals(50004, densePattern.channels[0].notes.size)

        // Vocal clip paste at a huge step refuses (already guarded; pin it).
        val part = VocalClipEdit.copyPart(
            project, project.vocalClips[0], 0.0, 8.0).clip!!
        val pasteHuge = VocalClipEdit.pastePart(
            project, part, project.vocalTracks[0].id, 1e12,
            VocalClipEdit.PasteMode.OVERLAY)
        assertNotNull(pasteHuge.problem)
        assertTrue(project.vocalClips.all { it.startBar < 10000 })

        // Drag targets past the grid end are invalid, never wrap negative.
        val vocalRow = pattern.channels.size
        val vt = GridDrag.vocalTarget(
            project, pattern, project.vocalClips[0], 0, vocalRow, Int.MAX_VALUE)
        assertFalse("vocal drag to MAX invalid", vt.valid)
        // Past the start clamps to square 0 (existing contract),
        // never wraps negative.
        val vt2 = GridDrag.vocalTarget(
            project, pattern, project.vocalClips[0], Int.MAX_VALUE, vocalRow, Int.MIN_VALUE)
        assertTrue(vt2.valid)
        assertEquals(0, vt2.startStep)
        val nt = GridDrag.noteTarget(project, pattern, 0, Int.MAX_VALUE)
        assertFalse("note drag to MAX invalid", nt.valid)

        // Dragging a selection past the end changes nothing (no delete-first).
        val before = ProjectIO.save(project)
        val drop = GridDrag.dropSelection(
            project, pattern, GridSelection(0, 0, 0, 15), 0, Int.MAX_VALUE, false)
        assertNotNull(drop.problem)
        assertEquals(before, ProjectIO.save(project))

        // Move/copy block to NaN/huge steps refused, block unmoved.
        val block = project.vocalClips[0]
        val startBefore = VocalGridRows.blockStartStep(project, block)
        assertFalse(VocalGridRows.moveBlock(
            project, block, project.vocalTracks[0].id, Double.NaN))
        assertFalse(VocalGridRows.moveBlock(
            project, block, project.vocalTracks[0].id, 1e12))
        assertEquals(startBefore, VocalGridRows.blockStartStep(project, block), 0.0)
        assertNull(VocalGridRows.copyBlock(
            project, block, project.vocalTracks[0].id, Double.POSITIVE_INFINITY))
        // setBlockStartStep itself never stores NaN/huge.
        val stray = vocalBlock(project, 1, 0.0)
        VocalGridRows.setBlockStartStep(project, stray, Double.NaN)
        assertTrue(VocalGridRows.blockStartStep(project, stray).isFinite())
        VocalGridRows.setBlockStartStep(project, stray, 1e12)
        assertTrue(VocalGridRows.blockStartStep(project, stray) <= GridLength.MAX_STEPS)
    }

    // ---- CryptWave 13/16: moveLayer, setMix-equivalent, synth NaN ----

    @Test
    fun moveLayerAndSynthNan() {
        val layers = mutableListOf(
            VocalEffectLayer("a", VocalPreset.CLEAN),
            VocalEffectLayer("b", VocalPreset.CLEAN),
            VocalEffectLayer("c", VocalPreset.CLEAN)
        )
        for (dir in listOf(0, 2, -2, -99, Int.MAX_VALUE, Int.MIN_VALUE)) {
            assertFalse("moveLayer dir $dir refused",
                VocalStack.moveLayer(layers, 1, dir))
            assertEquals(listOf("a", "b", "c"), layers.map { it.name })
        }
        assertTrue(VocalStack.moveLayer(layers, 1, -1))
        assertEquals(listOf("b", "a", "c"), layers.map { it.name })

        // No setMix / synth patch in this tree; equivalents: shape
        // sanitize, preset apply, voice render with NaN everywhere.
        val shape = SoundShape(
            distortion = Float.NaN, pitchSemitones = Double.NaN,
            fineCents = Double.POSITIVE_INFINITY, octave = 99,
            tone = Float.NaN, resonance = Float.NaN,
            attackScale = Float.NaN, lengthScale = Float.NaN,
            warmth = Float.NaN, glide = Float.NaN,
            detuneWidth = Float.NaN, sidechain = Float.NaN,
            sustain = Float.NaN, lfoAmount = Float.NaN,
            lfoRate = Float.NaN, gateAmount = Float.NaN,
            stutterAmount = Float.NaN
        )
        val clean = shape.sanitized()
        assertTrue(clean.pitchOffset().isFinite())
        assertTrue(clean.distortion.isFinite() && clean.tone.isFinite())
        assertTrue(shape.pitchOffset().isFinite())

        val project = song()
        val channel = project.patterns[0].channels[0]
        channel.shape = shape
        channel.volume = Float.NaN; channel.pan = Float.NaN
        channel.drive = Float.NaN; channel.cutoff = Float.NaN
        channel.delaySend = Float.NaN; channel.reverbSend = Float.NaN
        channel.chorusSend = Float.NaN; channel.eqLow = Float.NaN
        channel.eqMid = Float.NaN; channel.eqHigh = Float.NaN
        channel.compAmount = Float.NaN
        channel.notes.clear()
        channel.notes.add(NoteEvent(0.0, 4.0, 9999, Float.NaN).apply {
            blockPitch = Double.NaN; blockTone = Float.NaN
            blockDistortion = Float.NaN; blockLength = Double.NaN
            blockPan = Float.NaN
        })
        project.masterVolume = Float.NaN
        project.busLevels[channel.bus] = Float.NaN
        val rendered = Engine.renderProject(project)
        finite(rendered, "NaN channel render")
        // And the next clean song still sings (no poisoned state).
        finite(Engine.renderProject(song()), "clean after NaN")
        assertTrue(rmsOf(Engine.renderProject(song())) > 0.001)
    }

    // ---- CryptWave 14 / PC 29: ZIP song.json + path strip ----

    @Test
    fun zipSongJsonAndTraversal() {
        fun zipOf(entries: List<Pair<String, ByteArray>>): ByteArray {
            val out = ByteArrayOutputStream()
            ZipOutputStream(out).use { zip ->
                for ((name, data) in entries) {
                    zip.putNextEntry(ZipEntry(name)); zip.write(data); zip.closeEntry()
                }
            }
            return out.toByteArray()
        }
        val projectJson = ProjectIO.save(song())
        val result = ZipImport.read(zipOf(listOf(
            "song.json" to projectJson.toByteArray(),
            "../../evil.wav" to WavIO.write(stereo(0.5)),
            "info.json" to "{\"hello\":1}".toByteArray()
        )))
        assertNotNull("song.json recognised", result.projectJson)
        assertEquals("Cross", ProjectIO.load(result.projectJson!!).name)
        assertEquals(listOf("evil.wav"), result.media.map { it.name })
        // Garbage ZIP: plain error.
        try {
            ZipImport.read(byteArrayOf(1, 2, 3, 4, 5))
            fail("garbage zip should refuse")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.isNotBlank())
        }
    }

    // ---- CryptWave 15 / PC 22: DSP NaN recovery ----

    @Test
    fun dspNanRecovery() {
        val sine = mono(0.5, 440.0)
        fun recovered(out: FloatArray, what: String) {
            finite(out, what)
            assertTrue("$what audible rms=${rmsOf(out)}", rmsOf(out) > 0.001)
        }
        val biquad = Biquad().apply { setLowpass(1000.0) }
        biquad.process(Float.NaN); biquad.process(Float.POSITIVE_INFINITY)
        recovered(FloatArray(sine.size) { biquad.process(sine[it]) }, "biquad")
        biquad.setLowpass(Double.NaN, Double.NaN)
        recovered(FloatArray(sine.size) { biquad.process(sine[it]) }, "biquad NaN coeffs")
        biquad.setPeaking(Double.NaN, Double.NaN, Double.NaN)
        recovered(FloatArray(sine.size) { biquad.process(sine[it]) }, "biquad NaN peaking")
        biquad.setLowShelf(Double.NaN, Double.POSITIVE_INFINITY)
        recovered(FloatArray(sine.size) { biquad.process(sine[it]) }, "biquad NaN shelf")

        val onePole = OnePole().apply { setCutoff(1000.0) }
        onePole.process(Float.NaN)
        recovered(FloatArray(sine.size) { onePole.process(sine[it]) }, "onepole")
        onePole.setCutoff(Double.NaN)
        recovered(FloatArray(sine.size) { onePole.process(sine[it]) }, "onepole NaN cutoff")

        val delay = DelayLine(4800).apply { delaySamples = 2400 }
        delay.process(Float.NaN)
        val delayOut = FloatArray(sine.size) { delay.process(sine[it]) }
        finite(delayOut, "delay")
        assertTrue("delay audible", rmsOf(delayOut) > 0.001)

        val shifter = PitchShifter(Double.NaN)
        shifter.process(Float.NaN)
        recovered(FloatArray(sine.size) { shifter.process(sine[it]) }, "pitchshifter NaN")
        shifter.semitones = 1e9
        recovered(FloatArray(sine.size) { shifter.process(sine[it]) }, "pitchshifter huge")
        shifter.semitones = Double.NaN
        recovered(FloatArray(sine.size) { shifter.process(sine[it]) }, "pitchshifter NaN set")

        // Dsp helpers.
        assertTrue(Dsp.clamp(Float.NaN, -1f, 1f).isFinite())
        assertTrue(Dsp.midiToFreq(Double.NaN).isFinite())
        assertTrue(Dsp.midiToFreq(9999).isFinite())
        assertTrue(Dsp.drive(Float.NaN, Float.NaN).isFinite())
        assertTrue(Dsp.softClip(Float.NaN).isFinite())
        val pan = FloatArray(2)
        Dsp.panGains(Float.NaN, pan)
        assertTrue(pan.all { it.isFinite() })

        // Send processors with NaN input/knobs and bad offsets.
        val send = FloatArray(4096) { if (it % 97 == 0) Float.NaN else 0.3f }
        val mix = FloatArray(4096)
        val chorus = Chorus().apply {
            rateHz = Double.NaN; depthMs = Double.NaN; baseMs = Double.NaN
        }
        chorus.processSend(send, mix, 0, 2048, Float.NaN)
        chorus.processSend(send, mix, -100, 100000, 0.5f)
        finite(mix, "chorus")
        val tempoDelay = TempoDelay().apply {
            bpm = Double.NaN; beats = Double.NaN; feedback = Float.NaN
        }
        tempoDelay.processSend(send, mix, 0, 2048, 0.5f)
        tempoDelay.processSend(send, mix, 0, 2048, 0.5f)
        finite(mix, "tempo delay")
        val reverb = SchroederReverb().apply {
            roomSize = Float.NaN; damping = Float.NaN
        }
        reverb.processSend(send, mix, 0, 2048, 0.5f)
        finite(mix, "reverb")
        val comp = Compressor().apply {
            thresholdDb = Double.NaN; ratio = Double.NaN
            attackMs = Double.NaN; releaseMs = Double.NaN; makeupDb = Double.NaN
        }
        val compBuf = FloatArray(4096) { 0.4f }
        compBuf[10] = Float.NaN
        comp.process(compBuf, 0, 2048)
        comp.process(compBuf, -5, 100000)
        finite(compBuf, "compressor")
        assertTrue(comp.processMono(Float.NaN).isFinite())
        assertTrue(comp.processMono(0.4f).isFinite())
        val limiter = Limiter().apply { ceiling = Float.NaN }
        val limBuf = FloatArray(4096) { 0.9f }
        limBuf[3] = Float.NaN; limBuf[4] = Float.POSITIVE_INFINITY
        limiter.process(limBuf, 0, 2048)
        finite(limBuf, "limiter")
        val crush = Bitcrush().apply { bits = 99; holdSamples = -5 }
        assertTrue(crush.process(Float.NaN).isFinite())
        assertTrue(crush.process(0.5f).isFinite())
        val ring = RingMod().apply { carrierHz = Double.NaN }
        assertTrue(ring.process(Float.NaN).isFinite())
        assertTrue(ring.process(0.5f).isFinite())
    }

    // ---- PC 1: synth/user-sound name escaping ----

    @Test
    fun userSoundNameEscapingExact() {
        val project = song()
        val hostile = "Mine \\s \\e \\n = ; \"quoted\" \\u0041 tab\tnewline\n"
        project.name = hostile
        project.userSoundPresets.add(
            UserSoundPreset(hostile, InstrumentId.BASS, SoundShape()))
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(hostile, loaded.name)
        assertEquals(hostile, loaded.userSoundPresets[0].name)
        // Quoted NaN/Infinity names survive the number cleaner.
        project.name = "Exact \"NaN\" Infinity Song"
        val loaded2 = ProjectIO.load(ProjectIO.save(project))
        assertEquals("Exact \"NaN\" Infinity Song", loaded2.name)
    }

    // ---- PC 3/13: typed numbers overflow (manualByBars, loop, grid length) ----

    @Test
    fun typedNumbersOverflow() {
        // Bar numbers whose square maths would wrap Int positive.
        val r = TouchSelect.manualByBars(
            "200000000", "200000001", "1", "2", totalRows = 20, shownSteps = 128,
            stepsPerBar = 16)
        assertNotNull(r.selection)
        assertTrue(r.selection!!.firstStep in 0..127)
        assertTrue(r.selection.lastStep in r.selection.firstStep..127)
        val r2 = TouchSelect.manualByBars(
            "0", "0", "0", "0", totalRows = 20, shownSteps = 128, stepsPerBar = 16)
        assertNotNull(r2.selection)
        assertEquals(0, r2.selection!!.firstStep)
        assertEquals(0, r2.selection.firstRow)
        // Edge scroll / pan / cell with NaN.
        assertEquals(0, TouchSelect.edgeScroll(
            Float.NaN, Float.NaN, 0f, 0f, 100f, 100f, 20f, 10f).dx)
        val pan = TouchSelect.panTarget(
            Int.MAX_VALUE, 0, 0f, 0f, -1e9f, Float.NaN, 1000, 1000)
        assertTrue(pan.first in 0..1000 && pan.second in 0..1000)
        val cell = TouchSelect.cellClamped(
            Float.NaN, Float.NaN, Float.NaN, Float.NaN, 128, 20)
        assertTrue(cell == null || (cell.first in 0..19 && cell.second in 0..127))
        // GridLength extremes.
        assertTrue(GridLength.normalize(Int.MAX_VALUE) in 1..GridLength.MAX_STEPS)
        assertTrue(GridLength.bars(Int.MAX_VALUE) > 0)
        assertTrue(GridLength.wholeSongSteps(
            Int.MAX_VALUE, Int.MAX_VALUE, Double.NaN) in 1..GridLength.MAX_STEPS)
        assertTrue(GridLength.vocalLoopSteps(32, Double.NaN) >= 32)
        assertTrue(GridLength.vocalLoopSteps(32, 1e18) <= GridLength.MAX_STEPS * 2)
        assertTrue(GridLength.widthUnits(Int.MAX_VALUE, Int.MAX_VALUE) >= 0)
        assertTrue(GridLength.label(Int.MAX_VALUE).isNotBlank())
    }

    // ---- PC 4/6/8/9: corrupt project numbers, song length, render caps ----

    @Test
    fun corruptProjectNumbersAndSongLength() {
        val json = """{"format":"darktonedaw-project","version":3,
          "name":"Bad","bpm":1e308,"masterVolume":1e30,"swing":9,
          "vocalLatencyMs":1e30,"musicOffsetMs":1e30,
          "loopRegionStartStep":-5,"loopRegionEndStep":2147483647,
          "sections":[{"bar":2147483647,"name":"X"}],
          "automation":[{"channel":99,"param":"volume",
            "points":[{"step":1e30,"value":1e30}]}],
          "busLevels":{"main":1e999},
          "patterns":[{"name":"P","lengthSteps":2147483647,"channels":[
            {"instrument":"KICK","volume":1e30,"pan":1e30,"drive":1e30,
             "cutoff":-9,"delaySend":1e30,"reverbSend":1e30,"chorusSend":1e30,
             "shape":{"tone":1e30,"pitchSemitones":1e30},
             "notes":[{"start":1e30,"length":1e30,"midi":9999,"velocity":1e30,
                       "held":true,"heldBend":1e30,"heldAttack":0,
                       "heldRelease":-5,"heldSustain":9}]}]}],
          "blocks":[{"pattern":0,"bar":2147483647}],
          "vocalClips":[{"file":"a.wav","bar":2147483647,"volume":1e30,
            "stepOffset":1e30,"durationSteps":1e30,"trimStart":1e30,
            "params":{"pitchShift":1e9,"cluster":1e30}}],
          "audioClips":[{"file":"b.wav","bar":2147483647,"volume":1e30,
            "stepOffset":1e30,"duration":1e30,"fadeIn":1e30,"speed":1e30}],
          "userSoundPresets":[{"name":"S","instrument":"BASS","drive":1e30,
            "shape":{"tone":1e30}}]}"""
        val loaded = ProjectIO.load(json)
        assertTrue(loaded.bpm.isFinite() && loaded.bpm <= 1000.0)
        assertTrue(loaded.masterVolume.isFinite() && loaded.masterVolume <= 10f)
        assertTrue(loaded.songLengthBars() in 0..1024)
        finite(Engine.renderProject(loaded), "corrupt project render")
        // Save -> load -> save exact after clamping.
        val once = ProjectIO.save(loaded)
        assertEquals(once, ProjectIO.save(ProjectIO.load(once)))
        // In-memory corrupt held tone saves clamped and exact.
        val project = song()
        val note = NoteEvent(0.0, 1e9, 60, 0.9f).apply {
            held = true; heldBendSemitones = 1e9
            heldAttackSec = 0.0; heldReleaseSec = -5.0; heldSustain = 9f
        }
        project.patterns[0].channels[5].notes.add(note)
        val saved = ProjectIO.save(project)
        assertEquals(saved, ProjectIO.save(ProjectIO.load(saved)))
        // Song length overflow in memory.
        val huge = song()
        huge.blocks.clear(); huge.blocks.add(Block(0, Int.MAX_VALUE))
        assertTrue(huge.songLengthBars() in 0..1024)
        // renderBlock MAX bounded to 60 s, no giant allocation.
        val session = RenderSession(song())
        val block = session.renderBlock(Int.MAX_VALUE)
        assertTrue(block.size <= SAMPLE_RATE * 60 * 2)
        finite(block, "renderBlock MAX")
    }

    // ---- PC 11/12/14/26: corrupt WAV / JSON / MIDI, empty mp3 detect ----

    @Test
    fun corruptFilesPlainErrors() {
        assertEquals(ImportKind.AUDIO, ImportDetect.detect(ByteArray(0), "song.mp3"))
        assertEquals(ImportKind.AUDIO, ImportDetect.detect(ByteArray(0), "song.wav"))
        assertEquals(ImportKind.MIDI, ImportDetect.detect(ByteArray(0), "song.mid"))
        // Corrupt JSON: truncated string, deep nesting, trailing garbage.
        for (bad in listOf(
            "{\"name\":\"abc", "{\"name\":", "{", "{\"a\":[1,2}",
            "{\"name\":\"x\"} garbage", "[".repeat(5000) + "]".repeat(5000),
            "{\"name\":\"\\u12\"}", "{\"name\":\"\\uzzzz\"}"
        )) {
            try {
                ProjectIO.load(bad)
                // Loading sanitized is acceptable only if it re-saves clean.
                ProjectIO.save(ProjectIO.load(bad))
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message!!.isNotBlank())
            }
        }
        // Corrupt WAV: negative data size, huge chunk, bad rate, float NaN.
        fun wavHeader(format: Int, channels: Int, rate: Int, bits: Int,
                      dataSize: Int, data: ByteArray): ByteArray {
            val out = ByteArray(44 + data.size)
            fun ascii(o: Int, s: String) { for (i in s.indices) out[o + i] = s[i].code.toByte() }
            fun int32(o: Int, v: Int) {
                out[o] = (v and 0xFF).toByte(); out[o + 1] = ((v shr 8) and 0xFF).toByte()
                out[o + 2] = ((v shr 16) and 0xFF).toByte(); out[o + 3] = ((v shr 24) and 0xFF).toByte()
            }
            fun int16(o: Int, v: Int) {
                out[o] = (v and 0xFF).toByte(); out[o + 1] = ((v shr 8) and 0xFF).toByte()
            }
            ascii(0, "RIFF"); int32(4, 36 + data.size); ascii(8, "WAVE")
            ascii(12, "fmt "); int32(16, 16); int16(20, format); int16(22, channels)
            int32(24, rate); int32(28, rate * channels * bits / 8)
            int16(32, channels * bits / 8); int16(34, bits)
            ascii(36, "data"); int32(40, dataSize)
            data.copyInto(out, 44)
            return out
        }
        for (bad in listOf(
            wavHeader(1, 2, 48000, 16, -100, ByteArray(100)),
            wavHeader(1, 2, 0, 16, 100, ByteArray(100)),
            wavHeader(1, 2, -48000, 16, 100, ByteArray(100)),
            wavHeader(1, 99, 48000, 16, 100, ByteArray(100)),
            wavHeader(1, 2, 48000, 16, Int.MAX_VALUE, ByteArray(100))
        )) {
            try {
                val data = WavIO.readFull(bad)
                finite(data.samples, "corrupt wav samples")
                assertTrue(data.sampleRate in 4000..384000)
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message!!.isNotBlank())
            }
        }
        // Float WAV with NaN/Inf/huge samples loads finite + clamped.
        val floatData = ByteArray(16)
        fun putFloat(o: Int, v: Float) {
            val bits = v.toRawBits()
            for (i in 0..3) floatData[o + i] = ((bits shr (8 * i)) and 0xFF).toByte()
        }
        putFloat(0, Float.NaN); putFloat(4, Float.POSITIVE_INFINITY)
        putFloat(8, 1e30f); putFloat(12, 0.5f)
        val floatWav = WavIO.readFull(wavHeader(3, 1, 48000, 32, 16, floatData))
        finite(floatWav.samples, "float wav")
        assertTrue(floatWav.samples.all { it in -8f..8f })
        // Corrupt MIDI lengths: huge track/meta lengths refuse or load safe.
        val midi = MidiExport.exportSong(song())
        val corrupt = midi.copyOf()
        // Track length field of first MTrk -> 0xFFFFFFFF.
        var at = -1
        for (i in 0 until corrupt.size - 4) {
            if (corrupt[i] == 'M'.code.toByte() && corrupt[i + 1] == 'T'.code.toByte()) {
                at = i; break
            }
        }
        assertTrue(at >= 0)
        for (i in 0..3) corrupt[at + 4 + i] = 0xFF.toByte()
        try {
            MidiImport.parse(corrupt)
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.isNotBlank())
        }
        try {
            MidiExport.readInfo(corrupt)
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.isNotBlank())
        }
        // MIDI export with NaN note fields / channel knobs.
        val nanSong = song()
        nanSong.bpm = Double.NaN
        val ch = nanSong.patterns[0].channels[0]
        ch.volume = Float.NaN; ch.pan = Float.NaN; ch.cutoff = Float.NaN
        ch.shape.pitchSemitones = Double.NaN
        ch.notes.add(NoteEvent(Double.NaN, Double.NaN, 9999, Float.NaN).apply {
            blockPitch = Double.NaN; blockPan = Float.NaN
            held = true; heldBendSemitones = Double.NaN; lengthSteps = 1e9
        })
        val exported = MidiExport.exportSong(nanSong)
        assertEquals("MThd", String(exported, 0, 4, Charsets.US_ASCII))
        assertTrue(MidiExport.readInfo(exported).noteOnCount >= 0)
    }

    // ---- PC 18/19: MIDI apply OOM, load list caps ----

    @Test
    fun midiApplyAndLoadCaps() {
        val project = song()
        val huge = MidiImportResult(
            format = 1, bpm = Double.NaN, tempoChanges = 0,
            tracks = listOf(MidiTrackImport(
                0, "T", 0, -1,
                listOf(NoteEvent(Double.NaN, Double.NaN, 9999, Float.NaN)),
                false)),
            durationSteps = 1e12, warnings = emptyList()
        )
        val patternsBefore = project.patterns.size
        try {
            MidiImport.applyToProject(
                project, huge, mapOf(0 to InstrumentId.LEAD))
            fail("huge MIDI apply should refuse")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.isNotBlank())
        }
        assertEquals(patternsBefore, project.patterns.size)
        assertTrue(project.bpm.isFinite())

        // Load caps: absurd list counts refuse plainly.
        fun projectJsonWith(field: String, item: String, count: Int): String =
            "{\"format\":\"darktonedaw-project\",\"version\":3,\"name\":\"Cap\"," +
                "\"patterns\":[{\"name\":\"P\",\"lengthSteps\":32,\"channels\":[]}]," +
                "\"$field\":[" + List(count) { item }.joinToString(",") + "]}"
        for ((field, item, count) in listOf(
            Triple("blocks", "{\"pattern\":0,\"bar\":0}", 200000),
            Triple("vocalClips", "{\"file\":\"a.wav\",\"bar\":0}", 200000),
            Triple("sections", "{\"bar\":0,\"name\":\"S\"}", 200000)
        )) {
            try {
                ProjectIO.load(projectJsonWith(field, item, count))
                fail("$field cap should refuse")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message!!.isNotBlank())
            }
        }
        // Notes per channel cap.
        val notesJson = "{\"format\":\"darktonedaw-project\",\"version\":3," +
            "\"patterns\":[{\"name\":\"P\",\"lengthSteps\":32,\"channels\":[" +
            "{\"instrument\":\"KICK\",\"notes\":[" +
            List(200000) { "{\"start\":0,\"length\":1,\"midi\":36}" }
                .joinToString(",") + "]}]}]}"
        try {
            ProjectIO.load(notesJson)
            fail("notes cap should refuse")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.isNotBlank())
        }
    }

    // ---- PC 20/21/24/25: tools NaN ----

    @Test
    fun toolsNan() {
        val input = mono(1.0)
        val spiked = input.copyOf()
        for (i in spiked.indices step 331) spiked[i] = Float.NaN
        spiked[100] = 1e30f
        finite(DarkTools.ringMod(spiked, SAMPLE_RATE, Double.NaN, Float.NaN), "ringMod")
        finite(DarkTools.combResonance(spiked, SAMPLE_RATE, Double.NaN, Float.NaN, Float.NaN), "comb")
        finite(DarkTools.formantShape(spiked, SAMPLE_RATE, Double.NaN, Float.NaN), "formant")
        finite(DarkTools.deEss(spiked, SAMPLE_RATE, Float.NaN), "deEss")
        finite(DarkTools.gate(spiked, SAMPLE_RATE, Double.NaN, Float.NaN), "gate")
        finite(DarkTools.telephone(spiked, SAMPLE_RATE, Float.NaN), "telephone")
        finite(DarkTools.multibandDistortion(spiked, SAMPLE_RATE, Float.NaN), "multiband")
        finite(DarkTools.convolve(spiked, spiked.copyOf(1024)), "convolve")
        finite(DarkTools.convolutionReverb(
            spiked, SAMPLE_RATE, DarkTools.Room.CATHEDRAL, Float.NaN), "conv reverb")
        // Stutter last partial slice (PC 24).
        val odd = FloatArray(100003) { 0.3f }
        finite(DarkTools.stutter(odd, SAMPLE_RATE, Double.NaN, 4, Float.NaN), "stutter")
        finite(DarkTools.stutter(odd, SAMPLE_RATE, 140.0, 4, 1f), "stutter partial")

        finite(StudioTools.vocalCleanup(
            spiked, SAMPLE_RATE, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN),
            "cleanup")
        finite(StudioTools.vocalEqPreset(spiked, SAMPLE_RATE, "Bright Pop"), "eq")
        finite(StudioTools.vocoder(spiked, SAMPLE_RATE, Double.NaN), "vocoder")
        finite(StudioTools.pitchCorrect(
            spiked, SAMPLE_RATE, 99, true, Float.NaN, Float.NaN, true), "pitchCorrect")
        val mastered = StudioTools.master(spiked, SAMPLE_RATE, "Streaming", true, true)
        finite(mastered.audio, "master")
        assertTrue(mastered.peakDb.isFinite() && mastered.rmsDb.isFinite())
        assertTrue(StudioTools.estimatePitchHz(spiked, SAMPLE_RATE).isFinite())
        assertTrue(StudioTools.estimatePitchHz(input, -5).isFinite())
        assertTrue(StudioTools.hzToMidi(Double.NaN).isFinite())
        assertTrue(StudioTools.nearestScaleMidi(Double.NaN, 99, true).isFinite())
        assertTrue(StudioTools.sliceByHits(spiked, SAMPLE_RATE, 16)
            .all { it in spiked.indices })
        assertTrue(StudioTools.sliceByHits(spiked, -5, -1).isNotEmpty())

        // Pattern tools with bad channel/step/density/rate.
        val project = song()
        val pattern = project.patterns[0]
        StudioTools.applyGroove(pattern, Float.NaN, Float.NaN)
        assertTrue(pattern.channels.all { ch ->
            ch.notes.all { it.startStep.isFinite() && it.velocity.isFinite() }
        })
        assertEquals(0, StudioTools.addFill(pattern, 9999, 2))
        assertTrue(StudioTools.addFill(pattern, 0, Int.MAX_VALUE) in 0..64)
        assertEquals(0, StudioTools.makeRoll(pattern, 0, Int.MAX_VALUE, 4))
        assertEquals(0, StudioTools.chordStamp(
            pattern, 0, Int.MAX_VALUE, 60, listOf(0, 4, 7), Float.NaN))
        // Arp rate NaN/0 must not loop forever.
        val arpPattern = Pattern("Arp", 32)
        val written = StudioTools.arpeggiate(
            arpPattern, 0, listOf(60, 64, 67), "Up", Double.NaN, 1)
        assertTrue(written in 1..128)
        assertTrue(arpPattern.channels[0].notes.all {
            it.startStep.isFinite() && it.lengthSteps.isFinite() && it.midi in 0..127
        })
        val written0 = StudioTools.arpeggiate(
            Pattern("Arp0", 32), 0, listOf(60), "Up", 0.0, 1)
        assertTrue(written0 in 1..128)
        StudioTools.velocityPaint(pattern, 0, 0, 31, Float.NaN, Float.NaN)
        assertTrue(pattern.channels[0].notes.all { it.velocity.isFinite() })

        // Beatbox NaN strength/swing/hits.
        val hits = listOf(
            BeatboxHit(0.0, BeatboxKind.KICK, 0.9f, Float.NaN, 0.5f, 0.3f, 0.2f, 0.1),
            BeatboxHit(Double.NaN, BeatboxKind.SNARE, 0.9f, 0.9f, 0.5f, 0.3f, 0.2f, 0.1),
            BeatboxHit(-5.0, BeatboxKind.HAT, 0.9f, 0.9f, 0.5f, 0.3f, 0.2f, 0.1)
        )
        val notes = Beatbox.toNotes(hits, Double.NaN, 2, Float.NaN, Float.NaN)
        assertTrue(notes.values.flatten().all {
            it.startStep.isFinite() && it.velocity.isFinite() && it.midi in 0..127
        })
        val analysed = Beatbox.analyse(spiked)
        assertTrue(analysed.hits.all {
            it.timeSec.isFinite() && it.velocity.isFinite()
        })

        // TrackMix / KeyboardLayout NaN.
        assertTrue(TrackMix.beatMs(Double.NaN).isFinite())
        assertTrue(TrackMix.offsetSteps(Double.NaN, Double.NaN).isFinite())
        assertTrue(KeyboardLayout.panelTargetHeightDp(800, Double.NaN, false) > 0)
        assertTrue(ResourceGuards.voiceCapForCpu(Float.NaN) in 1..40)
    }

    // ---- PC 15/28 + DarkFamiliar held bend: HeldTone NaN + direction ----

    @Test
    fun heldToneNanAndBendDirection() {
        val up = NoteEvent(0.0, 16.0, 60, 0.9f).apply {
            held = true; heldBendSemitones = 12.0
        }
        val down = NoteEvent(0.0, 16.0, 60, 0.9f).apply {
            held = true; heldBendSemitones = -12.0
        }
        assertEquals(72.0, HeldTone.endPitch(up), 0.001)
        assertEquals(48.0, HeldTone.endPitch(down), 0.001)
        assertTrue(HeldTone.pitchAt(up, 1.0) > HeldTone.pitchAt(up, 0.0))
        assertTrue(HeldTone.pitchAt(down, 1.0) < HeldTone.pitchAt(down, 0.0))

        val nan = NoteEvent(Double.NaN, Double.NaN, 60, Float.NaN).apply {
            held = true; heldBendSemitones = Double.NaN
        }
        assertTrue(HeldTone.bendSemitonesAt(nan, Double.NaN).isFinite())
        assertTrue(HeldTone.bendSemitonesAt(up, Double.NaN).isFinite())
        assertTrue(HeldTone.pitchAt(nan, Double.POSITIVE_INFINITY).isFinite())
        assertTrue(HeldTone.endPitch(nan).isFinite())
        val covered = HeldTone.coveredSteps(nan)
        assertTrue(covered.first <= covered.last)
        assertTrue(HeldTone.describe(nan).isNotBlank())
        val made = HeldTone.makeHeld(
            NoteEvent(0.0, Double.NaN, 60, 0.9f), Double.NaN)
        assertTrue(made.lengthSteps.isFinite() && made.lengthSteps >= 1.0)
        val fresh = HeldTone.newFor(song().patterns[0].channels[0], Double.NaN)
        assertTrue(fresh.startStep.isFinite())
        // Corrupt preset apply clamps.
        val preset = HeldTonePreset(
            "Bad", "bad", 1e9, 1e9, HeldBendShape.STRAIGHT,
            Float.NaN, 0.0, -5.0, Float.NaN, Double.NaN)
        val target = NoteEvent(0.0, 1.0, 60, 0.9f)
        preset.applyTo(target)
        assertTrue(target.lengthSteps <= HeldTone.MAX_LENGTH_STEPS)
        assertTrue(target.heldBendSemitones <= HeldTone.MAX_BEND_SEMITONES)
        assertTrue(target.heldSustain.isFinite())
        assertTrue(target.heldAttackSec >= 0.001)
        assertTrue(target.heldReleaseSec >= 0.01)
    }

    // ---- DarkFamiliar row-0 / index -1 equivalents ----

    @Test
    fun rowZeroAndNegativeIndexRefused() {
        val project = song()
        val pattern = project.patterns[0]
        // Touch row 0 (typed) pulls to row 1, never index -1.
        val manual = TouchSelect.manualBySquares(
            "0", "0", "0", "0", totalRows = 20, shownSteps = 128)
        assertNotNull(manual.selection)
        assertEquals(0, manual.selection!!.firstRow)
        assertEquals(0, manual.selection.firstStep)
        // Negative indexes refused everywhere.
        val layers = mutableListOf(VocalEffectLayer("a", VocalPreset.CLEAN))
        assertFalse(VocalStack.removeLayer(layers, -1))
        assertFalse(VocalStack.moveLayer(layers, -1, 1))
        assertFalse(VocalStack.setBypass(layers, -1, true))
        assertEquals(1, layers.size)
        assertFalse(VocalGridRows.moveBlock(
            project, vocalBlock(project, 0, 0.0), -1, 0.0))
        val paste = GridClipboard.paste(
            project, pattern,
            GridClipboard.copy(project, pattern, GridSelection(0, 0, 0, 15)),
            -1, 0)
        assertNotNull(paste.problem)
        // Loop region 0 / inverted is off, unchanged.
        project.loopRegionOn = true
        project.loopRegionStartStep = 0
        project.loopRegionEndStep = 0
        assertNull(RenderSession(project).loopRegion())
        project.loopRegionStartStep = 16
        project.loopRegionEndStep = 16
        assertNull(RenderSession(project).loopRegion())
    }

    // ---- Live vocal / stack bounds + NaN (PC 25) ----

    @Test
    fun liveVocalNanAndBounds() {
        val params = VocalChain.paramsFor(VocalPreset.CLEAN).apply {
            cluster = Float.NaN; pitchShift = 1e9; formantShift = Double.NaN
            breathiness = Float.NaN; pitcherMix = Float.NaN
        }
        val processor = LiveVocalProcessor(VocalPreset.CLEAN)
        processor.rawPeak = Float.NaN
        val input = mono(0.25)
        for (i in input.indices step 97) input[i] = Float.NaN
        val out = FloatArray(4096)
        processor.processBlock(input, 0, 1024, params, Double.NaN, out, 0)
        finite(out, "live vocal NaN")
        // Bad offsets/counts never throw.
        processor.processBlock(input, -100, 100000, params, 140.0, out, -5)
        processor.processBlock(input, 0, Int.MAX_VALUE, params, 140.0, out, 0)
        assertTrue(processor.tailSamples(params) in 0..SAMPLE_RATE * 4)

        val stack = LiveVocalStackProcessor()
        val layers = List(50) { VocalEffectLayer("l$it", VocalPreset.CLEAN, params) }
        val stackOut = FloatArray(4096)
        stack.processBlock(input, 0, 1024, layers, Double.NaN, stackOut, 0)
        finite(stackOut, "live stack NaN")
        stack.processBlock(input, -10, 100000, layers, 140.0, stackOut, -2)
        assertTrue(VocalStack.tailSamples(layers, -5) >= 0)
        finite(VocalStack.mixDown(floatArrayOf(Float.NaN, 0.5f, 0.5f, Float.NaN)),
            "mixDown")
        finite(VocalStack.bake(input, layers, Double.NaN, -5), "bake bad rate")
        finite(bakeAdjustedVocal(input, VocalPreset.CLEAN, params, Double.NaN, -5),
            "bakeAdjusted bad rate")
        finite(VocalChain.process(input, -5, VocalPreset.CLEAN, params, Double.NaN),
            "vocal chain bad rate")
    }

    // ---- Vocal match / clip render / resample NaN (PC 7/25) ----

    @Test
    fun vocalMatchAndClipRenderNan() {
        val project = song()
        val channel = project.patterns[0].channels[5]
        channel.cutoff = Float.NaN; channel.volume = Float.NaN
        channel.shape.tone = Float.NaN
        channel.notes.add(NoteEvent(0.0, Double.NaN, 9999, Float.NaN))
        val profile = VocalMusicMatch.analyzeMusic(project)
        assertTrue(profile.brightness.isFinite() && profile.tone.isFinite())
        assertTrue(profile.volume.isFinite())
        assertTrue(VocalMusicMatch.snapStepToBeat(Double.NaN, 16).isFinite())
        val track = project.vocalTracks[0]
        track.speed = Double.NaN; track.volume = Float.NaN
        val clip = vocalBlock(project, 0, Double.NaN, Double.NaN)
        clip.startBar = 0; clip.startStepOffset = Double.NaN
        val result = VocalMusicMatch.apply(
            project, track, VocalPreset.CLEAN,
            VocalChain.paramsFor(VocalPreset.CLEAN))
        assertTrue(result.applied)
        assertTrue(track.speed.isFinite() && track.volume.isFinite())
        assertTrue(clip.startStepOffset.isFinite())

        // renderClip with NaN trim/speed/stretch/pitch/fades.
        val audioClip = AudioClip("b.wav", "b", 0).apply {
            trimStartSec = Double.NaN; trimEndSec = Double.NaN
            speed = Double.NaN; stretch = Double.NaN
            pitchSemitones = Double.NaN; fadeInSec = Double.NaN
            fadeOutSec = Double.POSITIVE_INFINITY; loopCount = 64
            volume = Float.NaN
        }
        finite(AudioTools.renderClip(audioClip, stereo(1.0), Double.NaN),
            "renderClip NaN")
        assertTrue(audioClip.playLengthSec().isFinite())
        // Resample same-rate still validates + cleans.
        val cleaned = AudioTools.resample(
            floatArrayOf(Float.NaN, 0.5f), 1, 48000, 48000)
        finite(cleaned, "resample same rate")
        try {
            AudioTools.resample(FloatArray(10), 3, 48000, 48000)
            fail("3-channel resample should refuse")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.isNotBlank())
        }
        finite(AudioTools.toStereo48k(
            floatArrayOf(Float.NaN, 0.5f), 1, 48000), "toStereo NaN")
        // Fade gain NaN.
        assertTrue(VocalClipEdit.fadeGain(
            Double.NaN, Double.NaN, Double.NaN, Double.NaN).isFinite())
    }
}
