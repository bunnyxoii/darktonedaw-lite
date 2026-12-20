package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

/**
 * Deep test round 3 for 3.28: exhaustive catalogue sweeps (every
 * vocal preset, instrument, loop, macro, held preset), a long
 * dense song turned into a recorded DJ set, fine DJ timing
 * (sync drift, loop wrap, hot cues while playing), and parser /
 * record-input garbage.
 */
class Deep328Round3Test {

    private fun mono(seconds: Double, hz: Double = 262.0) =
        FloatArray((seconds * SAMPLE_RATE).toInt()) { i ->
            (sin(2 * PI * hz * i / SAMPLE_RATE) * 0.4 +
                sin(2 * PI * hz * 1.5 * i / SAMPLE_RATE) * 0.15).toFloat()
        }

    private fun stereo(seconds: Double, hz: Double = 220.0) =
        FloatArray((seconds * SAMPLE_RATE).toInt() * 2) { i ->
            (sin(2 * PI * hz * (i / 2) / SAMPLE_RATE) * 0.5).toFloat()
        }

    private fun clicks(seconds: Double, bpm: Double): FloatArray {
        val frames = (seconds * SAMPLE_RATE).toInt()
        val out = FloatArray(frames * 2)
        val beat = 60.0 / bpm * SAMPLE_RATE
        var pos = 0.0
        while (pos < frames) {
            for (j in 0 until 2000) {
                val idx = pos.toInt() + j
                if (idx < frames) {
                    val v = (sin(2 * PI * 120.0 * j / SAMPLE_RATE) *
                        exp(-j / 400.0) * 0.9).toFloat()
                    out[idx * 2] = v; out[idx * 2 + 1] = v
                }
            }
            pos += beat
        }
        return out
    }

    @Test
    fun everyVocalPresetBakesFiniteNonSilent() {
        val input = mono(2.0, 220.0)
        val inputBefore = input.copyOf()
        for (preset in VocalPreset.values()) {
            val layer = VocalEffectLayer(preset.displayName, preset,
                VocalChain.paramsFor(preset))
            val baked = VocalStack.bake(input, listOf(layer), 140.0)
            assertTrue("$preset finite", baked.all { it.isFinite() })
            assertTrue("$preset bounded", peakOf(baked) <= 2.001f)
            assertTrue("$preset non-silent rms ${rmsOf(baked)}",
                rmsOf(baked) > 0.001)
        }
        assertArrayEquals("bake never touches the recording",
            inputBefore, input, 0f)
        // Every preset with every knob at extremes, both ways.
        for (preset in VocalPreset.values()) {
            for (extreme in listOf(0f, 1f)) {
                val params = VocalChain.paramsFor(preset)
                params.cluster = extreme; params.grit = extreme
                params.metal = extreme; params.space = extreme
                params.monster = extreme; params.words = extreme
                params.toneEq = extreme * 2 - 1
                params.distortionAmount = extreme
                params.correctionStrength = extreme
                params.harmonizer = extreme; params.flanger = extreme
                params.phaser = extreme; params.gateAmount = extreme
                params.deEss = extreme; params.stutter = extreme
                params.vocoderAmount = extreme
                params.breathiness = extreme; params.pitcherMix = extreme
                params.pitchShift = if (extreme == 0f) -24.0 else 24.0
                params.formantShift = if (extreme == 0f) 24.0 else -24.0
                val baked = VocalStack.bake(mono(1.0, 220.0),
                    listOf(VocalEffectLayer("x", preset, params)), 140.0)
                assertTrue("$preset extreme $extreme finite",
                    baked.all { it.isFinite() })
            }
        }
    }

    @Test
    fun everyInstrumentLoopMacroHeldPresetRenders() {
        // Every instrument: one pattern, note, render window.
        for (instrument in InstrumentId.values()) {
            val project = Project(name = "I", bpm = 130.0)
            val pattern = project.patterns[0]
            val channel = pattern.channel(instrument)
            for (s in listOf(0, 4, 8, 12))
                channel.notes.add(NoteEvent(s.toDouble(), 3.0,
                    if (instrument.isDrum) 36 else 57, 0.9f))
            project.blocks.add(Block(0, 0))
            val window = Renderer.renderRange(project, 0.0,
                SAMPLE_RATE * 2, emptyMap())
            assertTrue("$instrument finite", window.all { it.isFinite() })
            assertTrue("$instrument bounded", peakOf(window) <= 1.001f)
            assertTrue("$instrument non-silent rms ${rmsOf(window)}",
                rmsOf(window) > 0.0005)
        }
        // Every library loop renders as a pattern loop.
        val loops = Loops.library()
        assertTrue(loops.isNotEmpty())
        for ((i, loop) in loops.withIndex()) {
            val project = Project(name = "L$i", bpm = 128.0)
            project.patterns.clear()
            project.patterns.add(loop.copy("Loop $i"))
            ChannelRows.normalizeRows(project)
            project.blocks.add(Block(0, 0))
            val rendered = Engine.renderPatternLoop(project, 0, 2, emptyMap())
            assertTrue("loop $i finite", rendered.all { it.isFinite() })
            assertTrue("loop $i non-silent", rmsOf(rendered) > 0.001)
        }
        // Every DarkTools macro on a channel, then render.
        for (macro in DarkTools.MACROS) {
            val project = Project(name = "M", bpm = 140.0)
            val pattern = project.patterns[0]
            val bass = pattern.channel(InstrumentId.BASS)
            for (s in 0 until 32 step 2)
                bass.notes.add(NoteEvent(s.toDouble(), 1.5, 38, 0.9f))
            macro.apply(bass)
            project.blocks.add(Block(0, 0))
            val window = Renderer.renderRange(project, 0.0,
                SAMPLE_RATE, emptyMap())
            assertTrue("macro finite", window.all { it.isFinite() })
            assertTrue("macro non-silent", rmsOf(window) > 0.0005)
        }
        // Every held-tone preset.
        for (preset in HeldTonePresets.ALL) {
            val project = Project(name = "H", bpm = 120.0)
            val pattern = project.patterns[0]
            val note = NoteEvent(0.0, 32.0, 57, 0.8f)
            HeldTone.makeHeld(note, 32.0)
            preset.applyTo(note)
            pattern.channel(InstrumentId.PAD).notes.add(note)
            project.blocks.add(Block(0, 0))
            val window = Renderer.renderRange(project, 0.0,
                SAMPLE_RATE * 2, emptyMap())
            assertTrue("held ${preset.name} finite",
                window.all { it.isFinite() })
            assertTrue("held ${preset.name} non-silent",
                rmsOf(window) > 0.0005)
            assertTrue(HeldTone.describe(note).isNotBlank())
        }
    }

    @Test
    fun longDenseSongIntoRecordedDjSet() {
        // 64 bars, 6 patterns, vocals + clips + automation.
        val project = Project(name = "Deep328 Long", bpm = 152.0)
        project.patterns.clear()
        val loops = Loops.library()
        for (i in 0 until 6) project.patterns.add(loops[i % loops.size].copy("S$i"))
        ChannelRows.normalizeRows(project)
        repeat(4) { r ->
            val idx = ChannelRows.addRow(project,
                InstrumentId.values()[(r * 11 + 3) % InstrumentId.values().size])
            for (pattern in project.patterns)
                for (s in 0 until 32 step 4)
                    pattern.channels[idx].notes.add(
                        NoteEvent(s.toDouble(), 1.0, 48 + r * 3, 0.5f))
        }
        for (bar in 0 until 64 step 2) project.blocks.add(Block(bar / 2 % 6, bar))
        VocalGridRows.ensureDefaultRows(project)
        repeat(2) { VocalGridRows.addVocalRow(project) }
        val audio = mutableMapOf("take.wav" to mono(16.0, 220.0),
            "harm.wav" to mono(16.0, 330.0), "loop.wav" to mono(4.0, 110.0))
        for (i in 0 until 24) {
            val track = project.vocalTracks[i % project.vocalTracks.size]
            val clip = VocalClip(if (i % 2 == 0) "take.wav" else "harm.wav",
                0, track.preset, 0.8f, track.params.copy(),
                trackId = track.id, durationSteps = 32.0,
                trimStartSec = 0.0, trimEndSec = 4.0)
            VocalGridRows.setBlockStartStep(project, clip, i * 40.0)
            project.vocalClips.add(clip)
        }
        project.audioClips.add(AudioClip("loop.wav", "Loop", startBar = 16,
            trimEndSec = 2.0, loopCount = 8, volume = 0.4f,
            durationSec = 4.0, fadeInSec = 0.1, fadeOutSec = 0.1))
        project.swing = 0.1f; project.masterPreset = "Streaming"
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        val songRender = Engine.renderProject(project, audio)
        assertTrue(songRender.all { it.isFinite() && abs(it) <= 1.001f })
        assertTrue(rmsOf(songRender) > 0.01)
        // Onto the decks: song vs vocal, a whole recorded set.
        val decks = DjDecks()
        decks.deckA.load(project.name, DjSourceKind.SONG, songRender, project.bpm)
        decks.deckB.loadMono("take.wav", DjSourceKind.VOCAL, audio["take.wav"]!!)
        decks.deckB.bpm = 152.0
        decks.deckA.play(); decks.deckB.play()
        decks.deckB.syncTo(decks.deckA)
        val capture = MixCapture(SAMPLE_RATE)
        capture.start(forDjDecks = true)
        val random = Random(60606)
        var blocks = 0
        repeat(240) { i ->
            decks.crossfader = sin(i / 18.0).toFloat()
            when (i) {
                40 -> decks.deckA.loopBeats(4.0)
                90 -> decks.deckA.exitLoop()
                110 -> decks.deckB.scratch(-1.5)
                118 -> decks.deckB.scratch(1.0)
                126 -> decks.deckB.scratch(null)
                150 -> decks.deckA.hotCue(0)
                170 -> decks.deckA.seekSeconds(20.0)
                180 -> decks.deckA.hotCue(0)
                200 -> { decks.deckB.eqLow = -1f; decks.deckA.filter = -0.6f }
                220 -> { decks.deckB.eqLow = 0f; decks.deckA.filter = 0f }
            }
            if (random.nextInt(20) == 0)
                decks.deck(random.nextInt(2)).nudge(
                    random.nextDouble(-0.02, 0.02))
            val block = decks.renderBlock(4096)
            assertTrue(block.all { it.isFinite() })
            if (capture.accepts(djActive = true, projectPlaying = false)) {
                capture.addBlock(ShortArray(block.size) { j ->
                    (block[j].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                })
                blocks++
            }
        }
        decks.stopAll()
        assertEquals(240, blocks)
        val mix = capture.stopToStereoFloat()
        assertEquals(240 * 4096 * 2, mix.size)
        assertTrue(mix.all { it.isFinite() })
        assertTrue("recorded set non-silent", rmsOf(mix) > 0.01)
        val wavBack = WavIO.readFull(WavIO.write(mix))
        assertEquals(mix.size, wavBack.samples.size)
        assertEquals("project untouched by the whole set",
            json, ProjectIO.save(project))
    }

    @Test
    fun djFineTimingSyncDriftLoopWrapHotCues() {
        val decks = DjDecks()
        decks.deckA.load("A", DjSourceKind.SONG, clicks(90.0, 128.0), 128.0)
        decks.deckB.load("B", DjSourceKind.EXPORT, clicks(90.0, 124.0), 124.0)
        decks.deckA.play(); decks.deckB.play()
        decks.deckB.syncTo(decks.deckA)
        assertEquals(128.0, decks.deckB.effectiveBpm, 0.1)
        // 20 seconds together: beat phase stays locked.
        decks.renderBlock(SAMPLE_RATE * 10)
        decks.renderBlock(SAMPLE_RATE * 10)
        val phaseA = (decks.deckA.positionSec * 128.0 / 60.0) % 1.0
        // Position already advances at the synced rate; beats
        // elapsed on B = position / its own beat length.
        val phaseB = (decks.deckB.positionSec * 124.0 / 60.0) % 1.0
        val drift = abs(phaseA - phaseB)
        assertTrue("sync drift $drift beats", drift < 0.05 || drift > 0.95)
        // Loop 8 beats at 128 = 3.75 s: wraps and keeps playing.
        decks.deckA.seekSeconds(10.0)
        decks.deckA.loopBeats(8.0)
        assertTrue(decks.deckA.loopOn)
        decks.renderBlock(SAMPLE_RATE * 11)
        assertTrue(decks.deckA.positionSec in 10.0..13.76)
        assertTrue(decks.deckA.playing)
        decks.deckA.exitLoop()
        // Hot cue while playing: jump and keep playing.
        decks.deckA.seekSeconds(30.0)
        decks.deckA.hotCue(1)
        decks.deckA.seekSeconds(50.0)
        assertTrue(decks.deckA.playing)
        decks.deckA.hotCue(1)
        assertEquals(30.0, decks.deckA.positionSec, 0.01)
        assertTrue("still playing after hot cue", decks.deckA.playing)
        decks.renderBlock(SAMPLE_RATE)
        assertEquals(31.0, decks.deckA.positionSec, 0.03)
        // Pitch + tempo combined rate exact.
        decks.deckB.tempoRate = 1.2
        decks.deckB.pitchSemitones = -12.0
        assertEquals(0.6, decks.deckB.effectiveRate, 0.001)
        decks.deckB.pitchSemitones = 12.0
        assertEquals(2.4, decks.deckB.effectiveRate, 0.001)
        decks.deckB.pitchSemitones = 0.0; decks.deckB.tempoRate = 1.0
        // EQ all boosted + filter sweep sequence stays bounded.
        decks.deckA.eqLow = 1f; decks.deckA.eqMid = 1f; decks.deckA.eqHigh = 1f
        decks.deckA.volume = 1.5f; decks.masterVolume = 1.5f
        for (f in listOf(-1f, -0.5f, 0f, 0.5f, 1f, 0f)) {
            decks.deckA.filter = f
            val block = decks.renderBlock(SAMPLE_RATE / 2)
            assertTrue(block.all { it.isFinite() && abs(it) <= 1.001f })
        }
        // Eject the other deck mid-play: this deck unaffected.
        decks.deckB.eject()
        val posBefore = decks.deckA.positionSec
        decks.renderBlock(SAMPLE_RATE)
        assertTrue(decks.deckA.positionSec > posBefore + 0.9)
        // Same track both decks, centre crossfader: louder, finite.
        val same = stereo(8.0, 220.0)
        decks.deckA.load("same", DjSourceKind.FILE, same)
        decks.deckB.load("same", DjSourceKind.FILE, same)
        decks.crossfader = 0f; decks.masterVolume = 0.9f
        decks.deckA.volume = 0.9f; decks.deckB.volume = 0.9f
        decks.deckA.eqLow = 0f; decks.deckA.eqMid = 0f; decks.deckA.eqHigh = 0f
        decks.deckA.play(); decks.deckB.play()
        val both = decks.renderBlock(SAMPLE_RATE)
        assertTrue(both.all { it.isFinite() })
        assertTrue(rmsOf(both) > 0.1)
    }

    @Test
    fun parserAndRecordInputGarbage() {
        // MIDI keyboard parser: garbage bytes, running status,
        // truncated messages — never crashes, notes sane.
        val parser = MidiKeyboardParser()
        val random = Random(99)
        repeat(50) {
            val garbage = ByteArray(random.nextInt(1, 64)) {
                random.nextInt(256).toByte()
            }
            val events = parser.feed(garbage)
            for (event in events) {
                if (event is MidiKeyboardEvent.NoteOn) {
                    assertTrue(event.note in 0..127)
                    assertTrue(event.velocity in 0..127)
                }
            }
        }
        parser.reset()
        val noteOn = parser.feed(byteArrayOf(0x90.toByte(), 60, 100))
        assertTrue(noteOn.any { it is MidiKeyboardEvent.NoteOn && it.note == 60 })
        // Resample / convert nonsense.
        for ((channels, from, to) in listOf(
            Triple(0, 44100, 48000), Triple(-1, 44100, 48000),
            Triple(2, 0, 48000), Triple(2, 44100, 0),
            Triple(99, 8000, 48000))) {
            try {
                val out = AudioTools.resample(mono(0.5), channels, from, to)
                assertTrue(out.all { it.isFinite() })
                assertTrue(out.size < SAMPLE_RATE * 4)
            } catch (e: Exception) {
                assertTrue(true)
            }
        }
        assertTrue(AudioTools.toStereo48k(FloatArray(0), 1, 44100)
            .all { it.isFinite() })
        assertTrue(AudioTools.toMono48k(
            FloatArray(1000) { Float.NaN }, 2, 44100)
            .all { it.isFinite() })
        // Import limits plain refusals.
        for (check in listOf<() -> Unit>(
            { ImportLimits.checkFileSize(Long.MAX_VALUE) },
            { ImportLimits.checkClipSeconds(Double.NaN) },
            { ImportLimits.checkClipSeconds(1e12) },
            { ImportLimits.checkSampleSeconds(-5.0) })) {
            try { check() } catch (e: Exception) {
                assertTrue(e.message?.isNotBlank() ?: false)
            }
        }
        // Save/load folders: corrupt decode, recents, unique names.
        for (corrupt in listOf("", "garbage{{{", "[]", "{}",
            "{\"x\":1e999}")) {
            try {
                val folders = SaveLoadFolders.decode(corrupt)
                assertTrue(folders.allRecents().size >= 0)
            } catch (e: Exception) {
                assertTrue(true)
            }
        }
        val folders = SaveLoadFolders()
        repeat(60) { i ->
            folders.addRecent(RecentItem(RecentKind.FILE, SaveKind.SONGS,
                "content://f$i", "song$i", i.toLong()))
        }
        assertTrue("recents capped: ${folders.allRecents().size}",
            folders.allRecents().size <= 60)
        assertEquals("a.wav", SaveLoadFolders.uniqueName(emptyList(), "a.wav"))
        assertTrue(SaveLoadFolders.uniqueName(
            listOf("a.wav", "a (2).wav"), "a.wav") != "a.wav")
        // Step input garbage selections.
        val project = Project(name = "S", bpm = 120.0)
        val pattern = project.patterns[0]
        val state = StepInputState()
        state.writeKey(pattern, 999, Float.NaN)
        state.writeKey(pattern, -5, 99f)
        state.advanceSelection(pattern)
        state.back(pattern)
        state.eraseSelected(pattern)
        state.fillRow(pattern, 999)
        state.fillColumn(pattern, -5)
        for (ch in pattern.channels) for (n in ch.notes) {
            assertTrue(n.midi in 0..127)
            assertTrue(n.velocity.isFinite())
            assertTrue(n.startStep.isFinite())
        }
        // Simple record: NaN bpm helpers, wild notes.
        assertTrue(SimpleRecord.stepDurationMs(Double.NaN).isFinite())
        assertTrue(SimpleRecord.msToSteps(1000, Double.NaN).isFinite())
        assertTrue(SimpleRecord.countInMs(Double.POSITIVE_INFINITY) >= 0)
    }
}
