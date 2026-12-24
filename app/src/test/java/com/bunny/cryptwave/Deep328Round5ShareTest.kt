package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

/** SHARE-WITH-ALL from DarkTone Android: all 17 repros in StaticBlackDAW. */
class Deep328Round5ShareTest {
    private fun tone(freq: Double, sec: Double, stereo: Boolean = true): FloatArray {
        val frames = (SAMPLE_RATE * sec).toInt()
        val out = FloatArray(if (stereo) frames * 2 else frames)
        for (i in 0 until frames) {
            val v = (sin(2 * PI * freq * i / SAMPLE_RATE) * 0.6).toFloat()
            if (stereo) { out[i * 2] = v; out[i * 2 + 1] = v } else out[i] = v
        }
        return out
    }
    private fun finite(a: FloatArray, what: String) {
        val bad = a.indexOfFirst { !it.isFinite() }
        assertTrue("$what nonfinite at $bad/${a.size}", bad < 0)
    }

    @Test fun share01to05DjAndTouch() {
        // 1 NaN knobs
        val m = DjMixer()
        m.deckA.load(DjTracks.fromStereo("a.wav", tone(220.0, 4.0), DjSourceKind.EXPORT, estimateBpm = false))
        m.crossfader = Float.NaN
        val (ga, gb) = m.crossfadeGains()
        assertTrue(ga.isFinite() && gb.isFinite())
        m.deckA.tempoPercent = Double.NaN; m.deckA.pitchSemitones = Double.NaN
        m.deckA.volume = Float.NaN; m.deckA.eqLowDb = Float.NaN
        m.deckA.filter = Float.NaN; m.masterVolume = Float.NaN
        m.deckA.play(); finite(m.renderBlock(8192), "nan knobs")
        assertTrue(m.deckA.positionFrames.isFinite())
        // 2 renderInto invalid frames/gain (StaticBlackDAW signature: out, frames, gain)
        val small = FloatArray(100)
        m.deckA.renderInto(small, 100000, Float.NaN); finite(small, "renderInto huge frames")
        m.deckA.renderInto(small, -100, 1e9f); finite(small, "renderInto negative")
        val buf = FloatArray(16384 * 2)
        m.deckA.renderInto(buf, 16384, 1f); finite(buf, "renderInto after")
        assertTrue(peakOf(buf) > 0.01f)
        // 3 NaN samples load + sync NaN bpm + renderBlock MAX
        val dirty = tone(330.0, 4.0)
        for (i in dirty.indices step 7) dirty[i] = Float.NaN
        for (i in dirty.indices step 11) dirty[i] = Float.POSITIVE_INFINITY
        val m2 = DjMixer()
        m2.deckA.load(DjTracks.fromStereo("d.wav", dirty, DjSourceKind.EXPORT, estimateBpm = false))
        m2.deckA.play(); finite(m2.renderBlock(16384), "dirty load")
        val nanDeck = DjDeck("Deck A")
        nanDeck.load(DjTrack("x", DjSourceKind.EXPORT, tone(220.0, 2.0), bpm = Double.NaN))
        assertTrue(nanDeck.syncTo(m2.deckA).contains("Nothing changed"))
        assertTrue(nanDeck.positionFrames.isFinite())
        val bounded = m2.renderBlock(Int.MAX_VALUE)
        assertTrue("renderBlock MAX bounded ${bounded.size}", bounded.size <= SAMPLE_RATE * 60 * 2)
        finite(bounded, "renderBlock MAX")
        // 4 record-mix leak: engine-level exit stops decks; capture
        // source separation is in AudioPlayer (mixCaptureForDj) +
        // exit finishes DJ recording in MainActivity. Here: stopBoth
        // silences even mid-scratch so nothing leaks after Exit.
        m2.deckA.scratchVelocity = 2.0; m2.stopBoth()
        assertFalse(m2.anyPlaying)
        assertTrue(m2.renderBlock(4096).all { it == 0f })
        // 5 touch-select zeros refuse plainly, never inverted
        val zero = TouchSelect.manual("0", "0", ManualSelectUnit.STEPS, 16, 20, 128)
        assertNotNull(zero.selection)
        assertEquals(0, zero.selection!!.firstStep)
        assertEquals(0, zero.selection!!.lastStep)
        assertTrue(zero.clamped)
        val zeroBars = TouchSelect.manual("0", "0", ManualSelectUnit.BARS, 16, 20, 128)
        assertNotNull(zeroBars.selection)
        assertTrue(zeroBars.selection!!.firstStep <= zeroBars.selection!!.lastStep)
        println("share 1-5 ok")
    }

    @Test fun share06to13FilesRenderToolsStepMidiResample() {
        // 6 bpm 1e999 + NaN save
        val evil = """{"name":"E","bpm":1e999,"patterns":[{"name":"P","lengthSteps":16,
            "channels":[{"instrument":"KICK","notes":[{"start":0,"length":1,"midi":36,"velocity":0.9}]}]}],
            "blocks":[{"pattern":0,"bar":0}]}"""
        val ep = ProjectIO.load(evil)
        assertTrue(ep.bpm.isFinite())
        ep.bpm = Double.NaN; ep.masterVolume = Float.POSITIVE_INFINITY
        val saved = ProjectIO.save(ep)
        assertFalse(saved.contains("NaN")); assertFalse(saved.contains("Infinity"))
        assertTrue(ProjectIO.load(saved).bpm.isFinite())
        // 7 renderPatternLoop negative bars
        val p = Project("S", 120.0)
        p.patterns[0].channels[0].notes.add(NoteEvent(0.0, 1.0, 36, 1f))
        p.blocks.add(Block(0, 0))
        finite(Engine.renderPatternLoop(p, 0, -5), "loop -5")
        finite(Engine.renderPatternLoop(p, 0, 0), "loop 0")
        finite(Engine.renderPatternLoop(p, 99, 2), "loop bad pattern")
        // 8 normalize/timeStretch NaN
        finite(StudioTools.normalize(FloatArray(100) { Float.NaN }), "normalize nan")
        finite(StudioTools.timeStretch(tone(300.0, 1.0, stereo = false), Double.NaN), "stretch nan")
        finite(StudioTools.timeStretch(tone(300.0, 1.0, stereo = false), 100.0), "stretch 100")
        // 9 bake NaN params
        val params = VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE)
        params.pitchShift = Double.NaN; params.formantShift = Double.NaN
        params.breathiness = Float.NaN; params.grit = Float.NaN
        params.cluster = Float.POSITIVE_INFINITY
        val baked = bakeAdjustedVocal(tone(300.0, 2.0, stereo = false),
            VocalPreset.VOICE_PITCHER_FEMININE, params, 120.0)
        finite(baked, "bake nan params")
        assertTrue("bake nan params silent", peakOf(baked) > 0.01f)
        val chainOut = VocalChain.process(tone(300.0, 1.0, stereo = false),
            SAMPLE_RATE, VocalPreset.CLEAN, params, 120.0)
        finite(chainOut, "chain nan params")
        // 10 step input 999/NaN + fill
        val pat = Pattern("T", 16, mutableListOf(Channel.defaultFor(InstrumentId.LEAD)))
        val state = StepInputState(channelIndex = 0, step = 0)
        state.writeKey(pat, 999, Float.NaN)
        state.fillRow(pat, 999, Float.NaN)
        state.step = 3; state.fillColumn(pat, -50, Float.POSITIVE_INFINITY)
        for (n in pat.channels[0].notes) {
            assertTrue(n.midi in 0..127 && n.velocity.isFinite())
        }
        // 11 MIDI export NaN bpm
        p.bpm = Double.NaN
        val midi = MidiExport.exportSong(p)
        assertEquals("MThd", String(midi.copyOfRange(0, 4), Charsets.US_ASCII))
        p.bpm = Double.POSITIVE_INFINITY
        assertTrue(MidiExport.exportPattern(p, 0).isNotEmpty())
        // 12 renderBlock 0/negative
        val session = RenderSession(p)
        assertEquals(0, session.renderBlock(0).size)
        assertEquals(0, session.renderBlock(-10).size)
        finite(session.renderBlock(1024), "renderBlock after 0")
        // 13 resample to 0 / NaN samples
        try {
            val out = AudioTools.resample(tone(440.0, 1.0), 2, 44100, 0)
            finite(out, "resample to 0")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("sample rate"))
        }
        val dirty = tone(440.0, 1.0)
        for (i in dirty.indices step 5) dirty[i] = Float.NaN
        finite(AudioTools.resample(dirty, 2, 44100, 48000), "resample nan samples")
        finite(AudioTools.toStereo48k(dirty, 2, 44100), "toStereo nan")
        println("share 6-13 ok")
    }

    @Test fun share14to17BeatboxSeekSimpleOverdub() {
        // 14 beatbox NaN hit
        val hits = listOf(
            BeatboxHit(Double.NaN, BeatboxKind.KICK, 0.9f, Float.NaN, 0.5f, 0.3f, 0.2f, 0.1),
            BeatboxHit(0.0, BeatboxKind.KICK, 0.9f, 0.9f, 0.5f, 0.3f, 0.2f, 0.1),
            BeatboxHit(0.5, BeatboxKind.SNARE, 0.9f, Float.NaN, 0.5f, 0.3f, 0.2f, 0.1),
            BeatboxHit(Double.POSITIVE_INFINITY, BeatboxKind.HAT, 0.9f, 0.5f, 0.5f, 0.3f, 0.2f, 0.1)
        )
        val notes = Beatbox.toNotes(hits, Double.NaN, 4, Float.NaN, Float.NaN)
        for ((_, list) in notes) for (n in list) {
            assertTrue(n.startStep.isFinite() && n.velocity.isFinite() && n.midi in 0..127)
        }
        // 15 seekStep NaN/huge
        val p = Project("S", 120.0)
        val session = RenderSession(p)
        session.seekStep(Double.NaN)
        assertTrue(session.playheadStep.isFinite())
        session.seekStep(1e18)
        assertTrue(session.playheadStep.isFinite() && session.playheadStep <= 100000.0)
        session.seekStep(-50.0)
        assertTrue(session.playheadStep >= 0.0)
        finite(session.renderBlock(1024), "after seeks")
        // 16 SimpleRecord: not present in StaticBlackDAW (no such engine
        // file/object); equivalent RecordMyKeys helpers guarded.
        assertTrue(RecordMyKeys.stepsForElapsed(1000, Double.NaN).isFinite())
        assertTrue(RecordMyKeys.stepAtElapsed(1000, Double.NaN, 64).isFinite())
        assertTrue(RecordMyKeys.heldSteps(1000, Double.NaN, 64).isFinite())
        // 17 overdub NaN/999
        val pat = Pattern("T", 64, mutableListOf(Channel.defaultFor(InstrumentId.LEAD)))
        assertNull(Overdub.recordNote(pat, 0, 999, Float.NaN, Double.NaN, Double.NaN, 1, QuantizeStrength.FULL))
        val note = Overdub.recordNote(pat, 0, 999, Float.NaN, 4.0, Double.NaN, 1, QuantizeStrength.FULL)
        assertNotNull(note)
        assertTrue(note!!.midi in 0..127 && note.velocity.isFinite() &&
            note.startStep.isFinite() && note.lengthSteps.isFinite())
        println("share 14-17 ok (16 SimpleRecord not present; RecordMyKeys equivalent ok)")
    }
}
