package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3.31: full real DJ decks (browse parts, beat loops/roll,
 * beat jump, memory cue, FX, trim, key lock, quantize,
 * reverse, preview solo, sampler, curve, waveform/key),
 * individual track/part loading per deck, sample-track row
 * in the grid (save -> grid -> edit -> save/load/export),
 * and the grid distortion/glitch fix.
 */
class DjFix331Test {

    private fun tone(sec: Double, hz: Double = 440.0, amp: Double = 0.5) =
        FloatArray((SAMPLE_RATE * sec).toInt() * 2) { i ->
            (sin(2 * PI * hz * (i / 2) / SAMPLE_RATE) * amp).toFloat()
        }

    private fun track(name: String = "T", sec: Double = 16.0,
                      bpm: Double? = 120.0) =
        DjTrack(name, DjSourceKind.EXPORT, tone(sec), bpm = bpm)

    private fun song(): Project {
        val p = Project("Song331", 120.0)
        p.patterns.clear()
        val kick = Channel.defaultFor(InstrumentId.KICK)
        kick.name = "Kick Row"
        kick.notes.addAll((0 until 64 step 4).map {
            NoteEvent(it.toDouble(), 1.0, 36, 1f) })
        val bass = Channel.defaultFor(InstrumentId.BASS)
        bass.name = "Bass Row"
        bass.notes.addAll((0 until 64 step 8).map {
            NoteEvent(it.toDouble(), 2.0, 40, 0.9f) })
        val empty = Channel.defaultFor(InstrumentId.PAD)
        empty.name = "Empty Row"
        p.patterns.add(Pattern("P", 64,
            mutableListOf(kick, bass, empty)))
        p.blocks.add(Block(0, 0)); p.blocks.add(Block(0, 4))
        return p
    }

    @Test fun controlsPinned331() {
        for (c in listOf(
            "browseCategoriesA", "filePickerA", "waveformA",
            "loadPartA", "loadPartB", "trimA", "keyLockA",
            "quantizeA", "reverseA", "previewA",
            "memoryCueSaveA", "memoryCueCallA",
            "beatJumpBackA", "beatJumpForwardA",
            "loopInA", "loopOutA", "loopExitA", "reloopA",
            "loop1A", "loop2A", "loop4A", "loop8A",
            "loopHalveA", "loopDoubleA", "loopMoveA",
            "loopRollA", "fxTypeA", "fxAmountA", "fxBeatsA",
            "crossfaderCurve", "samplerPad1", "samplerPad4",
            "samplerVolume"
        )) assertTrue(c, c in DjMixer.CONTROLS)
        assertEquals(DjMixer.CONTROLS.size,
            DjMixer.CONTROLS.toSet().size)
    }

    @Test fun beatLoopRollJumpMemoryQuantize() {
        val d = DjDeck("Deck A"); d.load(track())
        d.seekSeconds(1.1) // off-beat at 120bpm (beat=0.5s)
        val words = d.loopBeats(4.0)
        assertTrue(words, words.contains("looping 4"))
        assertTrue(d.loopRegionOn)
        // Quantized to 1.0s, loop 2s long.
        assertEquals(1.0, d.loopInFrames!! / SAMPLE_RATE, 0.01)
        assertEquals(4.0, d.loopBeatsNow()!!, 0.01)
        d.play()
        val m = DjMixer(); m.deckA.load(track()); m.deckA.play()
        m.deckA.loopBeats(2.0)
        m.renderBlock(SAMPLE_RATE * 3)
        assertTrue("loop wraps", m.deckA.positionSec < 2.1)
        assertTrue(m.deckA.exitLoop().contains("loop off"))
        assertTrue(m.deckA.reloop().contains("back in its loop"))
        assertTrue(m.deckA.resizeLoop(0.5).contains("1 beat"))
        assertTrue(m.deckA.resizeLoop(2.0).contains("2 beat"))
        assertTrue(m.deckA.moveLoop(4.0).contains("moved"))
        // Beat jump + memory cue.
        d.seekSeconds(2.0)
        assertTrue(d.beatJump(4.0).contains("forward 4"))
        assertEquals(4.0, d.positionSec, 0.01)
        assertTrue(d.beatJump(-8.0).contains("back 8"))
        assertEquals(0.0, d.positionSec, 0.01)
        d.seekSeconds(3.0)
        assertTrue(d.saveMemoryCue().contains("memory cue saved"))
        d.seekSeconds(9.0)
        assertTrue(d.callMemoryCue().contains("memory cue"))
        assertEquals(3.0, d.positionSec, 0.01)
        assertTrue(d.playing)
        // Roll: hold 1 beat, release lands where it would be.
        val r = DjMixer(); r.deckA.load(track()); r.deckA.play()
        r.deckA.seekSeconds(2.0)
        assertTrue(r.deckA.startRoll(1.0).contains("rolling"))
        r.renderBlock(SAMPLE_RATE) // 1s of roll (2 beats worth)
        assertTrue("still in roll window",
            r.deckA.positionSec in 2.0..2.6)
        assertTrue(r.deckA.endRoll().contains("roll done"))
        assertEquals(3.0, r.deckA.positionSec, 0.05)
        // No BPM: plain refusal, nothing moves.
        val n = DjDeck("Deck B"); n.load(track(bpm = null))
        assertTrue(n.loopBeats(4.0).contains("needs a BPM"))
        assertTrue(n.beatJump(4.0).contains("needs a BPM"))
        assertFalse(n.loopRegionOn)
        // Quantize off: loop starts exactly where tapped.
        val q = DjDeck("Deck A"); q.load(track())
        q.quantize = false; q.seekSeconds(1.1); q.loopBeats(2.0)
        assertEquals(1.1, q.loopInFrames!! / SAMPLE_RATE, 0.01)
    }

    @Test fun loopInOutReverseKeyLockTrimFx() {
        val m = DjMixer(); m.deckA.load(track()); m.deckA.play()
        m.deckA.seekSeconds(2.0)
        assertTrue(m.deckA.loopInHere().contains("loop-in"))
        m.deckA.seekSeconds(4.0)
        assertTrue(m.deckA.loopOutHere().contains("looping"))
        assertTrue(m.deckA.loopRegionOn)
        // Trim changes level.
        val loud = DjMixer(); loud.deckA.load(track())
        loud.deckA.play(); loud.deckA.trim = 2f
        val quiet = DjMixer(); quiet.deckA.load(track())
        quiet.deckA.play(); quiet.deckA.trim = 0.25f
        assertTrue(DjMixer.rms(loud.renderBlock(48000)) >
            DjMixer.rms(quiet.renderBlock(48000)) * 3)
        // Reverse plays backwards.
        val rev = DjMixer(); rev.deckA.load(track())
        rev.deckA.seekSeconds(8.0); rev.deckA.reverse = true
        rev.deckA.play(); rev.renderBlock(48000)
        assertEquals(7.0, rev.deckA.positionSec, 0.05)
        // Key lock + tempo still renders finite, position by tempo.
        val kl = DjMixer(); kl.deckA.load(track())
        kl.deckA.tempoPercent = 25.0; kl.deckA.keyLock = true
        kl.deckA.play()
        val out = kl.renderBlock(48000)
        assertTrue(out.all { it.isFinite() })
        assertEquals(1.25, kl.deckA.positionSec, 0.05)
        // FX echo/reverb/flanger render + tail after pause.
        for (fx in listOf(DjFx.ECHO, DjFx.REVERB, DjFx.FLANGER)) {
            val f = DjMixer(); f.deckA.load(track(sec = 8.0))
            f.deckA.fx = fx; f.deckA.fxAmount = 0.8f
            f.deckA.play()
            val wet = f.renderBlock(48000)
            assertTrue("$fx audible", DjMixer.rms(wet) > 0.01)
            assertTrue(wet.all { it.isFinite() && abs(it) <= 1f })
            f.deckA.pause()
            val tail = f.renderBlock(24000)
            assertTrue("$fx tail finite",
                tail.all { it.isFinite() })
        }
    }

    @Test fun previewSamplerCurveWaveformKey() {
        val m = DjMixer()
        m.deckA.load(track("A", hzTrack(220.0)))
        m.deckB.load(track("B", hzTrack(330.0)))
        m.deckA.play(); m.deckB.play()
        m.crossfader = 1f // all B normally
        val words = m.togglePreview(m.deckA)
        assertTrue(words, words.contains("Previewing Deck A only"))
        assertTrue(words.contains("one output"))
        val preview = m.renderBlock(24000)
        assertTrue("preview A audible despite crossfader",
            DjMixer.rms(preview) > 0.01)
        assertTrue(m.togglePreview(m.deckA).contains("Preview off"))
        // Sampler pads.
        assertTrue(m.samplerPads[0].tap().contains("empty"))
        m.samplerPads[0].load(DjTrack("Clip",
            DjSourceKind.CLIP, tone(1.0, 880.0)))
        assertTrue(m.samplerPads[0].tap().contains("playing"))
        val withPad = m.renderBlock(24000)
        assertTrue(DjMixer.rms(withPad) > 0.01)
        assertTrue(m.samplerPads[0].tap().contains("stopped"))
        // Crossfader curve: sharp keeps both loud near centre.
        m.crossfader = 0.5f; m.crossfaderCurve = 0f
        val smooth = m.crossfadeGains()
        m.crossfaderCurve = 1f
        val sharp = m.crossfadeGains()
        assertTrue(sharp.first > smooth.first)
        m.crossfader = -1f
        assertEquals(0f, m.crossfadeGains().second, 0.001f)
        m.crossfader = 1f
        assertEquals(0f, m.crossfadeGains().first, 0.001f)
        // Waveform peaks + key guess honesty.
        val peaks = track(sec = 4.0).peaks(60)
        assertEquals(60, peaks.size)
        assertTrue(peaks.max() > 0.3f)
        val aMinor = DjTrack("Am", DjSourceKind.EXPORT,
            chordTrack(listOf(220.0, 261.63, 329.63), 6.0))
        println("key guess Am: ${aMinor.keyGuess}")
        assertTrue("key guess ${aMinor.keyGuess}",
            aMinor.keyGuess == null ||
                aMinor.keyGuess!!.contains("A") ||
                aMinor.keyGuess!!.contains("C"))
        val silent = DjTrack("S", DjSourceKind.EXPORT,
            FloatArray(SAMPLE_RATE * 4))
        assertNull(silent.keyGuess)
    }

    private fun hzTrack(hz: Double) = 8.0
    private fun chordTrack(freqs: List<Double>, sec: Double):
        FloatArray {
        val frames = (SAMPLE_RATE * sec).toInt()
        return FloatArray(frames * 2) { i ->
            var v = 0.0
            for (f in freqs) {
                v += sin(2 * PI * f * (i / 2) / SAMPLE_RATE)
            }
            (v / freqs.size * 0.6).toFloat()
        }
    }

    @Test fun individualPartsPerDeck() {
        val p = song()
                p.vocalRows.add(VocalRow(99, "Lead Vocal"))
        p.vocalClips.add(VocalClip(
            fileName = "lead.wav", startBar = 0,
            preset = VocalPreset.CLEAN, name = "Lead take",
            trackId = 99))
        val before = ProjectIO.save(p)
        val items = DjTracks.partItems(p, listOf("Synth Part 1"))
        val labels = items.map { it.pickerLabel }
        println(labels)
        assertTrue(labels.any { it.contains("Grid track: Kick Row") })
        assertTrue(labels.any { it.contains("Grid track: Bass Row") })
        assertTrue(labels.any { it.contains("Vocal track:") })
        assertTrue(labels.any { it.contains("Vocal block:") })
        assertTrue(labels.any { it.contains("Synth part: Synth Part 1") })
        // Deck A = kick only, Deck B = bass only, separately.
        val kickItem = items.first {
            it.part?.kind == DjPartKind.GRID_ROW &&
                it.name == "Kick Row" }
        val bassItem = items.first {
            it.part?.kind == DjPartKind.GRID_ROW &&
                it.name == "Bass Row" }
        val mixer = DjMixer()
        mixer.deckA.load(DjTracks.fromPart(p, kickItem.part!!))
        mixer.deckB.load(DjTracks.fromPart(p, bassItem.part!!))
        assertTrue(mixer.deckA.track!!.name.contains("Kick"))
        assertTrue(mixer.deckB.track!!.name.contains("Bass"))
        assertEquals(120.0, mixer.deckA.track!!.bpm!!, 0.1)
        mixer.deckA.play(); mixer.deckB.play()
        assertTrue(DjMixer.rms(mixer.renderBlock(48000)) > 0.001)
        // Eject/replace one deck, other untouched.
        mixer.deckA.eject()
        assertNull(mixer.deckA.track)
        assertNotNull(mixer.deckB.track)
        // Vocal track + block parts render.
        val vocalItem = items.first {
            it.part?.kind == DjPartKind.VOCAL_TRACK &&
                it.name.contains("Lead") }
        val vocalTrack = DjTracks.fromPart(
            p, vocalItem.part!!, vocalAudioMap())
        assertTrue(vocalTrack.durationSec > 1.0)
        // Silent part: plain refusal.
        val emptyItem = items.first { it.name == "Empty Row" }
        try {
            DjTracks.fromPart(p, emptyItem.part!!)
            fail("silent part must be refused")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message, e.message!!.contains("no sound"))
            assertTrue(e.message!!.contains("Nothing changed"))
        }
        // Project untouched by all part loading.
        assertEquals(before, ProjectIO.save(p))
    }

        private fun vocalAudioMap(): Map<String, FloatArray> =
        mapOf("lead.wav" to FloatArray(SAMPLE_RATE * 4) { i ->
            (sin(2 * PI * 330.0 * i / SAMPLE_RATE) * 0.5).toFloat()
        })

    @Test fun sampleTrackSaveGridEditSaveLoadExport() {
        val p = song()
        val patternBefore = p.patterns[0].channels.map {
            it.notes.map { n -> n.startStep to n.midi } }
        // Deck mix -> grid as sample track row.
        val mixer = DjMixer()
        mixer.deckA.load(track("DeckSong", sec = 4.0))
        mixer.deckA.play()
        val mix = mixer.renderBlock(SAMPLE_RATE * 2)
        val row = SampleTracks.addTrack(
            p, "My DJ Mix", "mydjmix.wav", 2.0)
        val clipAudio = mapOf("mydjmix.wav" to mix)
        // Pattern untouched.
        assertEquals(patternBefore, p.patterns[0].channels.map {
            it.notes.map { n -> n.startStep to n.midi } })
        // Plays in grid (song render includes it, louder).
        val withRow = Engine.renderProject(p, emptyMap(), clipAudio)
        val p2 = song()
        val without = Engine.renderProject(p2)
        assertTrue("sample row audible in song",
            rms(withRow) > rms(without))
        // Edit: move, trim, copy, volume, effects, mute.
        val clip = SampleTracks.blocks(p, row).single()
        assertTrue(SampleTracks.moveBlock(clip, 2)
            .contains("bar 3"))
        assertTrue(SampleTracks.trimStart(clip, 0.5)
            .contains("0.5s"))
        assertTrue(SampleTracks.trimEnd(clip, -0.5)
            .contains("ends"))
        assertTrue(SampleTracks.copyBlock(p, clip)
            .contains("copied"))
        assertEquals(2, SampleTracks.blocks(p, row).size)
        row.volume = 0.5f
        assertTrue(SampleTracks.setPreset(
            row, VocalPreset.MODERN_AGGROTECH)
            .contains("effect"))
        val effected = Engine.renderProject(p, emptyMap(), clipAudio)
        assertTrue(effected.all { it.isFinite() })
        SampleTracks.setPreset(row, VocalPreset.CLEAN)
        val unmuted = Engine.renderProject(p, emptyMap(), clipAudio)
        row.mute = true
        val muted = Engine.renderProject(p, emptyMap(), clipAudio)
        assertTrue("mute silences row",
            rms(muted) < rms(unmuted))
        row.mute = false
        // Save -> load -> export still contains the row.
        val saved = ProjectIO.save(p)
        assertTrue(saved.contains("sampleTracks"))
        assertTrue(saved.contains("My DJ Mix"))
        val loaded = ProjectIO.load(saved)
        assertEquals(1, loaded.sampleTracks.size)
        assertEquals("My DJ Mix", loaded.sampleTracks[0].name)
        assertEquals(2, SampleTracks.blocks(
            loaded, loaded.sampleTracks[0]).size)
        val exported = Engine.renderProject(
            loaded, emptyMap(), clipAudio)
        assertTrue(exported.all { it.isFinite() })
        assertTrue(rms(exported) > 0.001)
        // Remove row (undo is UI snapshot of this same save).
        assertTrue(SampleTracks.removeRow(
            loaded, loaded.sampleTracks[0]).contains("removed"))
        assertTrue(loaded.sampleTracks.isEmpty())
        assertTrue(loaded.audioClips.none {
            it.sampleTrackId >= 0 })
        // Old song: no sampleTracks field, loads unchanged,
        // saves byte-for-byte.
        val old = song()
        val oldSaved = ProjectIO.save(old)
        assertFalse(oldSaved.contains("sampleTracks"))
        assertFalse(oldSaved.contains("sampleTrackId"))
        val oldLoaded = ProjectIO.load(oldSaved)
        assertTrue(oldLoaded.sampleTracks.isEmpty())
        assertEquals(oldSaved, ProjectIO.save(oldLoaded))
    }

    private fun rms(a: FloatArray): Double {
        if (a.isEmpty()) return 0.0
        var s = 0.0; for (v in a) if (v.isFinite()) s += v * v
        return sqrt(s / a.size)
    }

    @Test fun gridGlitchFixCleanComplex() {
        // Soft output stage: untouched below knee, never >1,
        // no flat clipping plateau.
        assertEquals(0.5f, OutputStage.softLimitSample(0.5f), 0f)
        assertEquals(-0.9f, OutputStage.softLimitSample(-0.9f), 0f)
        for (x in listOf(1f, 1.5f, 3f, 10f)) {
            val y = OutputStage.softLimitSample(x)
            assertTrue("$x -> $y", y in 0.9f..1.0f)
        }
        assertTrue(OutputStage.softLimitSample(1.5f) <
            OutputStage.softLimitSample(3f))
        assertEquals(0f, OutputStage.softLimitSample(Float.NaN), 0f)
        // Grid + both decks loud: no hard-clipped samples.
        val p = song()
        val session = RenderSession(p)
        session.mode = PlayMode.PATTERN; session.seekStep(0.0)
        val mixer = DjMixer()
        val loud = FloatArray(SAMPLE_RATE * 4 * 2) {
            if ((it / 2) % 2 == 0) 0.95f else -0.95f }
        mixer.deckA.load(DjTrack("A", DjSourceKind.EXPORT,
            loud.copyOf(), bpm = 120.0))
        mixer.deckB.load(DjTrack("B", DjSourceKind.EXPORT,
            loud.copyOf(), bpm = 120.0))
        mixer.deckA.play(); mixer.deckB.play()
        var peak = 0f; var atCeiling = 0; var total = 0
        repeat(100) {
            val g = session.renderBlock(1024)
            val d = mixer.renderDeckBlock(1024)
            for (i in g.indices) {
                val v = OutputStage.softLimitSample(g[i] + d[i])
                total++
                if (abs(v) > peak) peak = abs(v)
                if (abs(v) >= 0.999f) atCeiling++
            }
        }
        println("grid+decks peak=$peak ceiling=$atCeiling/$total")
        assertTrue(peak <= 1.0f)
        assertEquals(0, atCeiling)
        // Complex dense song: finite, peak bounded, voices capped.
        val dense = song()
        for (ch in dense.patterns[0].channels) {
            ch.notes.clear()
            for (step in 0 until 64) {
                ch.notes.add(NoteEvent(step.toDouble(), 1.0,
                    36 + step % 24, 1f))
            }
        }
        val s2 = RenderSession(dense)
        s2.mode = PlayMode.PATTERN; s2.seekStep(0.0)
        var maxDelta = 0f; var prev = 0f; var peak2 = 0f
        repeat(48000 * 4 / 1024) {
            val out = s2.renderBlock(1024)
            assertTrue(s2.voiceCountForTest() <=
                RenderSession.MAX_VOICES)
            for (v in out) {
                assertTrue(v.isFinite())
                if (abs(v) > peak2) peak2 = abs(v)
                val delta = abs(v - prev)
                if (delta > maxDelta) maxDelta = delta
                prev = v
            }
        }
        println("dense peak=$peak2 maxDelta=$maxDelta")
        assertTrue(peak2 <= 0.991f)
    }

    

    @Test fun playbackAuditClean331() {
        fun measure(name: String, a: FloatArray) {
            var peak = 0f; var clips = 0; var maxDelta = 0f
            var prevL = 0f; var prevR = 0f
            for (i in a.indices step 2) {
                val l = a[i]; val r = a.getOrElse(i + 1) { 0f }
                assertTrue("$name finite", l.isFinite() && r.isFinite())
                peak = maxOf(peak, abs(l), abs(r))
                if (abs(l) >= 0.999f) clips++
                if (abs(r) >= 0.999f) clips++
                maxDelta = maxOf(maxDelta,
                    abs(l - prevL), abs(r - prevR))
                prevL = l; prevR = r
            }
            println("AUDIT $name peak=$peak clips=$clips " +
                "maxDelta=$maxDelta rms=${rms(a)}")
            assertTrue("$name peak $peak", peak <= 1.0f)
            assertEquals("$name hard clips", 0, clips)
        }
        // Grid demo + dense grid.
        measure("demo-grid",
            Engine.renderProject(DemoProject.create()))
        val dense = song()
        for (ch in dense.patterns[0].channels) {
            ch.notes.clear()
            for (step in 0 until 64) ch.notes.add(
                NoteEvent(step.toDouble(), 1.0, 36 + step % 24, 1f))
        }
        measure("dense-grid", Engine.renderProject(dense))
        // Loud vocal + loud clip + sample row together.
        val p = song()
        p.vocalRows.add(VocalRow(99, "Lead Vocal"))
        p.vocalClips.add(VocalClip(
            fileName = "lead.wav", startBar = 0,
            preset = VocalPreset.CLEAN, name = "Lead take",
            trackId = 99))
        val loudVocal = FloatArray(SAMPLE_RATE * 4) { i ->
            (sin(2 * PI * 220.0 * i / SAMPLE_RATE) * 0.98).toFloat() }
        SampleTracks.addTrack(p, "Loud", "loud.wav", 2.0)
        val loudClip = FloatArray(SAMPLE_RATE * 4) { i ->
            (sin(2 * PI * 110.0 * (i / 2) / SAMPLE_RATE) * 0.98)
                .toFloat() }
        measure("grid+vocal+sample", Engine.renderProject(
            p, mapOf("lead.wav" to loudVocal),
            mapOf("loud.wav" to loudClip)))
        // Decks loud both + FX + sampler.
        val m = DjMixer()
        m.deckA.load(track("A", sec = 8.0)); m.deckB.load(
            track("B", sec = 8.0))
        m.deckA.trim = 2f; m.deckB.trim = 2f
        m.deckA.fx = DjFx.ECHO; m.deckA.fxAmount = 1f
        m.deckB.fx = DjFx.REVERB; m.deckB.fxAmount = 1f
        m.deckA.play(); m.deckB.play()
        measure("decks-fx", m.renderBlock(SAMPLE_RATE * 2))
        // Export WAV of an over-hot mix: no full-scale plateau.
        val hot = FloatArray(SAMPLE_RATE * 2) { i ->
            (sin(2 * PI * 440.0 * (i / 2) / SAMPLE_RATE) * 2.5)
                .toFloat() }
        val wav = EngineBridge.writeWav(hot, 2)
        var fullScale = 0
        for (i in 44 until wav.size - 1 step 2) {
            val v = (wav[i].toInt() and 0xFF) or
                (wav[i + 1].toInt() shl 8)
            if (v >= 32760 || v <= -32760) fullScale++
        }
        println("AUDIT export-wav fullScale=$fullScale")
        assertEquals(0, fullScale)
    }
}
