package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** Deep 3.28 round 2: different angles than round 1. */
class Deep328Round2Test {
    private fun tone(freq: Double, sec: Double, stereo: Boolean = true): FloatArray {
        val frames = (SAMPLE_RATE * sec).toInt()
        val out = FloatArray(if (stereo) frames * 2 else frames)
        for (i in 0 until frames) {
            val v = (sin(2 * PI * freq * i / SAMPLE_RATE) * 0.6).toFloat()
            if (stereo) { out[i * 2] = v; out[i * 2 + 1] = v } else out[i] = v
        }
        return out
    }
    private fun clicks(bpm: Double, sec: Double = 10.0): FloatArray {
        val out = FloatArray((SAMPLE_RATE * sec).toInt() * 2)
        val beat = (SAMPLE_RATE * 60.0 / bpm).toInt(); var f = 0
        while (f < out.size / 2) {
            for (i in 0 until 800) if (f + i < out.size / 2) {
                val v = (sin(2 * PI * 180.0 * i / SAMPLE_RATE) * 0.85 * (1 - i / 800.0)).toFloat()
                out[(f + i) * 2] = v; out[(f + i) * 2 + 1] = v
            }; f += beat
        }; return out
    }
    private fun audible(a: FloatArray, what: String) {
        assertTrue("$what empty", a.isNotEmpty())
        assertTrue("$what nonfinite", a.all { it.isFinite() })
        assertTrue("$what silent peak=${peakOf(a)}", peakOf(a) > 0.02f)
    }

    @Test fun djCrossfaderSyncScratchLoopEjectEstimate() {
        val m = DjMixer()
        m.deckA.load(DjTracks.fromStereo("a.wav", tone(220.0, 6.0), DjSourceKind.EXPORT, estimateBpm = false))
        m.deckB.load(DjTracks.fromStereo("b.wav", tone(880.0, 6.0), DjSourceKind.EXPORT, estimateBpm = false))
        m.deckA.play(); m.deckB.play()
        m.crossfader = -1f
        val onlyA = m.renderBlock(16384); audible(onlyA, "only A")
        val (gA, gB) = m.crossfadeGains()
        assertTrue("gA=$gA gB=$gB", gA > 0.99f && gB < 0.01f)
        m.crossfader = 1f
        val (gA2, gB2) = m.crossfadeGains()
        assertTrue(gA2 < 0.01f && gB2 > 0.99f)
        audible(m.renderBlock(16384), "only B")
        // Sync exact: 120 -> 140 is +16.67%.
        val s1 = DjDeck("Deck A"); val s2 = DjDeck("Deck B")
        s1.load(DjTrack("x", DjSourceKind.EXPORT, clicks(120.0, 4.0), bpm = 120.0))
        s2.load(DjTrack("y", DjSourceKind.EXPORT, clicks(140.0, 4.0), bpm = 140.0))
        val words = s1.syncTo(s2)
        assertEquals(16.667, s1.tempoPercent, 0.01)
        assertEquals(140.0, s1.effectiveBpm!!, 0.1)
        assertTrue(words.contains("140"))
        // Sync beyond tempo range says so plainly, clamps.
        val s3 = DjDeck("Deck A")
        s3.load(DjTrack("z", DjSourceKind.EXPORT, clicks(60.0, 4.0), bpm = 60.0))
        val w3 = s3.syncTo(s2)
        assertEquals(50.0, s3.tempoPercent, 0.0)
        assertTrue(w3.contains("as far as it goes"))
        // Scratch backwards moves position back and sounds; release keeps playing state.
        val d = DjDeck("Deck A")
        d.load(DjTracks.fromStereo("t.wav", tone(330.0, 8.0), DjSourceKind.CLIP, estimateBpm = false))
        d.seekSeconds(4.0); val before = d.positionFrames
        d.scratchVelocity = -2.0
        val dm = DjMixer(); dm.deckA.load(d.track!!); dm.deckA.seekSeconds(4.0)
        dm.deckA.scratchVelocity = -2.0
        audible(dm.renderBlock(8192), "scratch back")
        assertTrue("pos ${dm.deckA.positionFrames} vs $before", dm.deckA.positionFrames < before - 8000)
        dm.deckA.scratchVelocity = null
        assertFalse(dm.deckA.playing)
        assertTrue(dm.renderBlock(4096).all { it == 0f })
        // Loop wraps to cue, keeps playing past track end.
        val lm = DjMixer()
        lm.deckA.load(DjTracks.fromStereo("l.wav", clicks(120.0, 2.0), DjSourceKind.CLIP))
        lm.deckA.seekSeconds(1.0); lm.deckA.setCueHere(); lm.deckA.loop = true; lm.deckA.play()
        var heard = 0.0; repeat(30) { heard += DjMixer.rms(lm.renderBlock(8192)) }
        assertTrue("loop heard=$heard", heard > 0.05); assertTrue(lm.deckA.playing)
        // No loop: ends, stops, play restarts from cue.
        lm.deckA.loop = false; lm.deckA.seekFraction(0.99)
        repeat(10) { lm.renderBlock(8192) }
        assertFalse(lm.deckA.playing)
        lm.deckA.play(); assertTrue(lm.deckA.playing)
        assertTrue("restart pos=${lm.deckA.positionSec}", lm.deckA.positionSec < 1.2)
        // Cue button toggles.
        lm.deckA.cueButton(); assertFalse(lm.deckA.playing)
        lm.deckA.cueButton(); assertTrue(lm.deckA.playing)
        // Eject: silent, empty, controls safe.
        lm.deckA.eject(); assertNull(lm.deckA.track)
        assertFalse(lm.deckA.play()); assertFalse(lm.deckA.cueButton())
        assertTrue(lm.renderBlock(4096).all { it == 0f })
        // Too long refuses plainly.
        try {
            DjTracks.fromStereo("long.wav", FloatArray(DjTracks.MAX_FRAMES * 2 + 2), DjSourceKind.EXPORT, estimateBpm = false)
            fail("too-long deck track accepted")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("Nothing changed"))
        }
        // BPM estimate accuracy on clear beats; silence/plain tone no guess.
        for (bpm in listOf(90.0, 120.0, 140.0)) {
            val est = DjTracks.estimateBpm(clicks(bpm))
            assertNotNull("no estimate for $bpm", est)
            assertEquals("bpm $bpm est ${est!!.first}", bpm, est.first, 4.0)
        }
        assertNull(DjTracks.estimateBpm(FloatArray(SAMPLE_RATE * 8 * 2)))
        // EQ/filter extremes finite; lowpass closed much quieter on high tone.
        val fm = DjMixer()
        fm.deckA.load(DjTracks.fromStereo("h.wav", tone(6000.0, 6.0), DjSourceKind.CLIP, estimateBpm = false))
        fm.deckA.play(); val open = DjMixer.rms(fm.renderBlock(16384))
        fm.deckA.filter = -1f; fm.deckA.eqHighDb = -24f
        repeat(4) { fm.renderBlock(16384) }
        val dark = DjMixer.rms(fm.renderBlock(16384))
        assertTrue("open=$open dark=$dark", dark < open * 0.5)
        fm.deckA.filter = 1f; fm.deckA.eqLowDb = 12f; fm.deckA.eqMidDb = 12f; fm.deckA.eqHighDb = 12f
        fm.deckA.pitchSemitones = 12.0; fm.deckA.tempoPercent = 50.0
        val hot = fm.renderBlock(16384)
        assertTrue(hot.all { it.isFinite() && abs(it) <= 1f })
        println("dj round2 ok open=$open dark=$dark")
    }

    @Test fun saveLoadExactAllFieldsAndStemsMidiWav() {
        val p = Project("Exact \"NaN\" Infinity Song", 128.0)
        p.masterVolume = 0.83f; p.swing = 0.12f; p.humanize = 0.2f
        p.sections.add(SectionLabel(4, "Chorus"))
        val lane = AutomationLane(0, "volume")
        lane.points.add(AutoPoint(0.0, 0.5f)); lane.points.add(AutoPoint(32.0, 1.0f))
        p.automation.add(lane)
        p.busLevels["Drums"] = 0.77f
        p.patterns.clear()
        val kick = Channel.defaultFor(InstrumentId.KICK)
        kick.notes.addAll((0 until 64 step 4).map { NoteEvent(it.toDouble(), 1.0, 36, 0.95f) })
        val bass = Channel.defaultFor(InstrumentId.EBM_BASS)
        bass.notes.addAll((0 until 64 step 2).map { NoteEvent(it.toDouble(), 1.5, 38 + (it / 16), 0.85f) })
        bass.shape.distortion = 0.55f; bass.reverbSend = 0.22f
        p.patterns.add(Pattern("Main", 64, mutableListOf(kick, bass)))
        p.blocks.clear(); p.blocks.add(Block(0, 0)); p.blocks.add(Block(0, 4))
        VocalGridRows.ensure(p)
        val clip = VocalClip("lead.wav", 0, VocalPreset.CLEAN, name = "Lead", durationSteps = 64.0)
        p.vocalClips.add(clip); VocalGridRows.moveBlock(p, clip, 0, 0.0)
        clip.effectStack = listOf(VocalEffectLayer("L1", VocalPreset.VOICE_PITCHER_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE), bypass = false, mix = 0.7f))
        p.audioClips.add(AudioClip(fileName = "loop.wav", displayName = "Loop", startBar = 2,
            durationSec = 4.0, volume = 0.6f, pitchSemitones = 2.0, reversed = true))
        p.beatboxLayers.add(BeatboxLayer(1, "Beatbox take"))
        p.userVocalPresets.add(UserVocalPreset("Mine", VocalPreset.CLEAN, VocalChain.paramsFor(VocalPreset.CLEAN)))
        val shape = SoundShape(); shape.distortion = 0.4f
        p.userSoundPresets.add(UserSoundPreset("My Bass", InstrumentId.EBM_BASS, shape, 0.3f, 0.7f, 0.1f, 0.2f, 0.05f))
        val audio = mapOf("lead.wav" to tone(300.0, 8.0, stereo = false))
        val clipAudio = mapOf("loop.wav" to tone(440.0, 4.0))
        val saved = ProjectIO.save(p)
        val loaded = ProjectIO.load(saved)
        assertEquals("save/load/save not exact", saved, ProjectIO.save(loaded))
        assertEquals(p.name, loaded.name)
        assertEquals(1, loaded.sections.size); assertEquals(1, loaded.automation.size)
        assertEquals(1, loaded.audioClips.size); assertTrue(loaded.audioClips[0].reversed)
        assertEquals(1, loaded.beatboxLayers.size)
        assertEquals(1, loaded.userVocalPresets.size); assertEquals(1, loaded.userSoundPresets.size)
        assertEquals(1, loaded.vocalClips[0].effectStack.size)
        // Render original vs loaded identical.
        val r1 = Engine.renderProject(p, audio, clipAudio)
        val r2 = Engine.renderProject(loaded, audio, clipAudio)
        audible(r1, "exact render"); assertTrue(r1.contentEquals(r2))
        // WAV header + round trip.
        val wav = WavIO.write(r1)
        assertEquals("RIFF", String(wav.copyOfRange(0, 4), Charsets.US_ASCII))
        assertEquals("WAVE", String(wav.copyOfRange(8, 12), Charsets.US_ASCII))
        audible(WavIO.readFull(wav).samples, "wav roundtrip")
        // MIDI header.
        val midi = MidiExport.exportSong(p)
        assertEquals("MThd", String(midi.copyOfRange(0, 4), Charsets.US_ASCII))
        assertTrue(midi.size > 100)
        // Stems.
        audible(Engine.renderStem(p, InstrumentId.KICK, audio), "kick stem")
        audible(Engine.renderStem(p, InstrumentId.EBM_BASS, audio), "bass stem")
        audible(Engine.renderVocalStem(p, audio), "vocal stem")
        val clipStem = Engine.renderClipStem(p, clipAudio)
        assertTrue(clipStem.all { it.isFinite() })
        println("exact fields ok saved=${saved.length} midi=${midi.size}")
    }

    @Test fun clipEditBoundariesMatchPitcherLayersEmpty() {
        val p = Project("Edges", 120.0); VocalGridRows.ensure(p)
        val clip = VocalClip("v.wav", 0, VocalPreset.CLEAN, name = "V", durationSteps = 32.0)
        p.vocalClips.add(clip); VocalGridRows.moveBlock(p, clip, 0, 16.0)
        val before = ProjectIO.save(p)
        // Split at exact start/end/outside refuses unchanged.
        for (at in listOf(16.0, 48.0, 0.0, 100.0, Double.POSITIVE_INFINITY)) {
            assertFalse("split $at", VocalClipEdit.splitAt(p, clip, at).ok)
            assertEquals(before, ProjectIO.save(p))
        }
        // Copy empty/reversed refuses.
        assertFalse(VocalClipEdit.copySection(p, clip, 20.0, 20.0).ok)
        assertFalse(VocalClipEdit.copySection(p, clip, 30.0, 20.0).ok)
        // Paste at exact song end area works; paste negative refuses.
        val board = VocalClipEdit.copySection(p, clip, 16.0, 32.0).clip!!
        assertFalse(VocalClipEdit.pasteOverlay(p, board, 0, -16.0).ok)
        assertTrue(VocalClipEdit.pasteOverlay(p, board, 1, 512.0).ok)
        // Fades longer than clip clamp finite; pitch/volume extremes clamp.
        val piece = p.vocalClips.last()
        VocalClipEdit.setFades(p, piece, 100.0, 100.0)
        assertTrue(piece.fadeInSec.isFinite() && piece.fadeOutSec.isFinite())
        VocalClipEdit.setPiecePitch(p, piece, 1000.0)
        VocalClipEdit.setPieceVolume(piece, 100f)
        assertTrue(piece.takeVolume in 0f..1.5f)
        val render = Engine.renderProject(p, mapOf("v.wav" to tone(280.0, 10.0, stereo = false)))
        assertTrue(render.all { it.isFinite() })
        // Match with no vocals / no music: plain, no crash, unchanged-ish.
        val empty = Project("Empty", 120.0)
        val rEmpty = VocalMusicMatch.apply(empty)
        println("match empty: ${rEmpty.summary}")
        val noMusic = Project("NoMusic", 120.0); noMusic.patterns.clear()
        noMusic.patterns.add(Pattern("E", 16, mutableListOf(Channel.defaultFor(InstrumentId.KICK))))
        VocalGridRows.ensure(noMusic)
        val nc = VocalClip("v.wav", 0, VocalPreset.CLEAN, durationSteps = 16.0)
        noMusic.vocalClips.add(nc); VocalGridRows.moveBlock(noMusic, nc, 0, 0.0)
        println("match no music: ${VocalMusicMatch.apply(noMusic).summary}")
        // Every Voice Pitcher preset bakes finite; empty/NaN input safe.
        val input = tone(300.0, 3.0, stereo = false)
        for (preset in VoicePitcher.PRESETS) {
            val out = bakeAdjustedVocal(input, preset, VocalChain.paramsFor(preset), 120.0)
            assertTrue("$preset nonfinite", out.all { it.isFinite() })
            assertTrue("$preset silent", peakOf(out) > 0.01f)
        }
        assertTrue(bakeAdjustedVocal(FloatArray(0), VocalPreset.VOICE_PITCHER_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE), 120.0).all { it.isFinite() })
        val nanIn = FloatArray(48000) { if (it % 7 == 0) Float.NaN else 0.3f }
        assertTrue(bakeAdjustedVocal(nanIn, VocalPreset.CLEAN,
            VocalChain.paramsFor(VocalPreset.CLEAN), Double.NaN).all { it.isFinite() })
        // Layers: bypass + mix 0, add/duplicate/move/remove bounds.
        val host = VocalClip("v.wav", 0, VocalPreset.CLEAN, durationSteps = 16.0)
        assertNotNull(VocalStacks.addLayer(host, VocalPreset.VOICE_PITCHER_AGGROTECH))
        assertTrue(VocalStacks.duplicateLayer(host, 0))
        assertFalse(VocalStacks.duplicateLayer(host, 99))
        assertTrue(VocalStacks.moveLayer(host, 0, 1))
        assertFalse(VocalStacks.moveLayer(host, 0, -5))
        assertTrue(VocalStacks.setBypass(host, 0, true))
        assertTrue(VocalStacks.setMix(host, 1, Float.NaN))
        assertTrue(host.effectStack[1].mix.isFinite())
        val baked = VocalStacks.bakeStack(input, host.effectStack, 120.0)
        audible(baked, "layer bake")
        assertTrue(VocalStacks.removeLayer(host, 0))
        assertFalse(VocalStacks.removeLayer(host, 99))
        println("clip edges/match/pitcher/layers ok")
    }

    @Test fun synthPresetsLayeredSongExactRandomNotes() {
        assertTrue("presets ${SynthPresets.ALL.size}", SynthPresets.ALL.size >= 20)
        var audibleCount = 0
        for (preset in SynthPresets.ALL) {
            val player = SynthPlayer()
            player.noteOn(preset.copy(), 60, 0.9f)
            val out = FloatArray(8192 * 2); player.renderInto(out, 8192)
            assertTrue("${preset.name} nonfinite", out.all { it.isFinite() })
            if (peakOf(out) > 0.01f) audibleCount++
            player.allNotesOff()
            val tail = FloatArray(8192 * 2); player.renderInto(tail, 8192)
            assertTrue(tail.all { it.isFinite() })
        }
        assertTrue("only $audibleCount/${SynthPresets.ALL.size} presets audible",
            audibleCount >= SynthPresets.ALL.size * 3 / 4)
        // Layered presets.
        for (setup in LayeredPresets.ALL) {
            val player = SynthPlayer()
            player.noteOn(setup, 48, 1f); player.noteOn(setup, 60, 0.5f)
            val out = FloatArray(8192 * 2); player.renderInto(out, 8192)
            assertTrue("${setup.name} nonfinite", out.all { it.isFinite() })
        }
        // Song encode/decode exact-ish + offline render + midi.
        val song = SynthSong(name = "Round2", bpm = 132.0, lengthSteps = 64,
            patch = SynthPresets.ALL.first().copy(), volume = 0.8f)
        for (i in 0 until 16) song.notes.add(SynthNote(48 + (i % 8) * 2, i * 4.0, 3.0, 0.85f))
        val decoded = SynthSongIO.decodeSongs(SynthSongIO.encodeSongs(listOf(song)))
        assertEquals(1, decoded.size)
        assertEquals(song.name, decoded[0].name)
        assertEquals(song.notes.size, decoded[0].notes.size)
        assertEquals(song.bpm, decoded[0].bpm, 0.001)
        val player = SynthPlayer()
        audible(player.renderSongOffline(song), "synth offline")
        assertEquals("MThd", String(player.midiBytes(song).copyOfRange(0, 4), Charsets.US_ASCII))
        // Random note storm with pitch bend/mod extremes.
        val rnd = Random(42); val storm = SynthPlayer(); storm.voiceCap = 16
        repeat(300) {
            storm.noteOn(SynthPresets.ALL.random(rnd).copy(), rnd.nextInt(0, 128),
                listOf(0f, 0.5f, 1f, Float.NaN, 5f).random(rnd))
            if (it % 50 == 0) {
                storm.setPitchBend(listOf(Float.NaN, -100f, 100f, 2f).random(rnd))
                storm.setModWheel(listOf(Float.NaN, -1f, 2f).random(rnd))
                val out = FloatArray(4096 * 2); storm.renderInto(out, 4096)
                assertTrue(out.all { v -> v.isFinite() })
            }
        }
        storm.allNotesOff()
        println("synth ok presets=${SynthPresets.ALL.size} audible=$audibleCount layered=${LayeredPresets.ALL.size}")
    }

    @Test fun gridTouchSelectDuplicateDeleteRandom400() {
        val p = Project("Grid2", 140.0); p.patterns.clear()
        val kick = Channel.defaultFor(InstrumentId.KICK)
        kick.notes.addAll((0 until 64 step 4).map { NoteEvent(it.toDouble(), 1.0, 36, 1f) })
        val bass = Channel.defaultFor(InstrumentId.EBM_BASS)
        bass.notes.addAll((0 until 64 step 2).map { NoteEvent(it.toDouble(), 2.0, 38, 0.9f) })
        p.patterns.add(Pattern("Main", 64, mutableListOf(kick, bass)))
        p.blocks.clear(); p.blocks.add(Block(0, 0))
        VocalGridRows.ensure(p)
        val clip = VocalClip("v.wav", 0, VocalPreset.CLEAN, durationSteps = 32.0)
        p.vocalClips.add(clip); VocalGridRows.moveBlock(p, clip, 0, 0.0)
        // Reversed selection normalises.
        val sel = GridSelection.of(1, 31, 0, 0)
        assertEquals(0, sel.firstRow); assertEquals(0, sel.firstStep)
        val cb = GridClipboardEngine.capture(p, 0, sel)
        assertNull(GridClipboardEngine.paste(p, 0, cb, 0, 32, repeat = 1))
        assertEquals(16, p.patterns[0].channels[0].notes.size)
        assertTrue(p.patterns[0].channels[0].notes.any { it.startStep == 32.0 })
        // Touch select manual units.
        val bars = TouchSelect.manual("1", "4", ManualSelectUnit.BARS, 16, 10, 64)
        assertNotNull(bars.selection)
        val steps = TouchSelect.manual("64", "1", ManualSelectUnit.STEPS, 16, 10, 64)
        assertNotNull(steps.selection)
        assertNull(TouchSelect.manual("", "", ManualSelectUnit.STEPS, 16, 10, 64).selection)
        val neg = TouchSelect.manual("-5", "-1", ManualSelectUnit.STEPS, 16, 10, 64)
        assertNotNull(neg.selection); assertTrue(neg.clamped)
        assertEquals(0, neg.selection!!.firstStep)
        // 400 random grid ops, invariants + save exact periodically.
        val rnd = Random(777)
        repeat(400) { step ->
            val s = GridSelection.of(rnd.nextInt(0, 6), rnd.nextInt(0, 64),
                rnd.nextInt(0, 6), rnd.nextInt(0, 64))
            when (rnd.nextInt(4)) {
                0 -> { val c = GridClipboardEngine.capture(p, 0, s)
                    GridClipboardEngine.paste(p, 0, c, s.firstRow, rnd.nextInt(0, 96), repeat = rnd.nextInt(1, 5)) }
                1 -> GridClipboardEngine.delete(p, 0, s)
                2 -> { val ch = p.patterns[0].channels.random(rnd)
                    ch.notes.add(NoteEvent(rnd.nextInt(0, 64).toDouble(), 1.0, rnd.nextInt(24, 96), 0.8f)) }
                else -> if (p.vocalClips.isNotEmpty()) {
                    val c = p.vocalClips.random(rnd)
                    VocalGridRows.moveBlock(p, c, rnd.nextInt(0, 3), rnd.nextInt(0, 128).toDouble())
                }
            }
            assertTrue(p.vocalClips.size <= VocalClipEdit.MAX_BLOCKS)
            for (c in p.vocalClips) assertTrue(c.startStep(p).isFinite() && c.startStep(p) >= 0)
            if (step % 100 == 99) {
                val saved = ProjectIO.save(p)
                assertEquals(saved, ProjectIO.save(ProjectIO.load(saved)))
            }
        }
        val render = Engine.renderProject(p, mapOf("v.wav" to tone(300.0, 8.0, stereo = false)))
        assertTrue(render.all { it.isFinite() })
        println("grid400 ok clips=${p.vocalClips.size} notes=${p.patterns[0].channels.sumOf { it.notes.size }}")
    }
}
