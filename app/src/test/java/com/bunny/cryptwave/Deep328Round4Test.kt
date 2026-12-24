package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Deep 3.28 round 4: library/DSP/presets/mute-solo/old files. */
class Deep328Round4Test {
    private fun tone(freq: Double, sec: Double): FloatArray =
        FloatArray((SAMPLE_RATE * sec).toInt()) {
            (sin(2 * PI * freq * it / SAMPLE_RATE) * 0.6).toFloat()
        }
    private fun finite(a: FloatArray, what: String) {
        val bad = a.indexOfFirst { !it.isFinite() }
        assertTrue("$what nonfinite at $bad/${a.size}", bad < 0)
    }

    @Test fun djLibraryOrderingKindsDescribe() {
        val items = listOf(
            DjLibraryItem("old export", DjSourceKind.EXPORT, modifiedMs = 100),
            DjLibraryItem("new export", DjSourceKind.EXPORT, modifiedMs = 200),
            DjLibraryItem("song", DjSourceKind.CURRENT_SONG),
            DjLibraryItem("vocal", DjSourceKind.VOCAL),
            DjLibraryItem("recent", DjSourceKind.RECENT, modifiedMs = 999),
            DjLibraryItem("saved", DjSourceKind.SAVED_SONG),
            DjLibraryItem("sample", DjSourceKind.SAMPLE),
            DjLibraryItem("clip", DjSourceKind.CLIP)
        )
        val ordered = DjLibrary.ordered(items)
        assertEquals(DjSourceKind.CURRENT_SONG, ordered[0].kind)
        assertEquals(DjSourceKind.SAVED_SONG, ordered[1].kind)
        assertEquals(DjSourceKind.VOCAL, ordered[2].kind)
        assertEquals("new export", ordered[3].name)
        assertEquals("old export", ordered[4].name)
        assertEquals(DjSourceKind.RECENT, ordered.last().kind)
        assertEquals(DjSourceKind.SAVED_SONG, DjLibrary.kindForFolder("projects", "a.wav"))
        assertEquals(DjSourceKind.SAVED_SONG, DjLibrary.kindForFolder("exports", "a.json"))
        assertEquals(DjSourceKind.VOCAL, DjLibrary.kindForFolder("vocals", "a.wav"))
        assertEquals(DjSourceKind.CLIP, DjLibrary.kindForFolder("clips", "a.wav"))
        assertTrue(DjLibrary.isDeckAudio("A.WAV"))
        assertTrue(DjLibrary.isDeckAudio("a.flac"))
        assertFalse(DjLibrary.isDeckAudio("a.json"))
        assertFalse(DjLibrary.isDeckAudio("a.wav.txt"))
        // Describe damaged track.
        val damaged = DjTrack("x", DjSourceKind.EXPORT, FloatArray(4), bpm = Double.NaN)
        assertTrue(damaged.describe().contains("BPM unknown"))
        assertFalse(damaged.describe().contains("NaN"))
        // Crossfade equal power.
        val m = DjMixer()
        for (x in listOf(-1f, -0.5f, 0f, 0.5f, 1f)) {
            m.crossfader = x
            val (a, b) = m.crossfadeGains()
            assertEquals("power at $x", 1.0, (a * a + b * b).toDouble(), 0.01)
        }
        // Knobs survive loading a new track (her settings), loop does not.
        m.deckA.volume = 0.5f; m.deckA.eqLowDb = 6f; m.deckA.tempoPercent = 10.0
        m.deckA.loop = true
        val stereo = FloatArray(96000) { 0.3f }
        m.deckA.load(DjTracks.fromStereo("n.wav", stereo, DjSourceKind.CLIP, estimateBpm = false))
        assertEquals(0.5f, m.deckA.volume, 0f)
        assertEquals(6f, m.deckA.eqLowDb, 0f)
        assertEquals(10.0, m.deckA.tempoPercent, 0.0)
        assertFalse(m.deckA.loop)
        // Damaged wav bytes plain refusal.
        try {
            DjTracks.fromWavBytes("bad.wav", byteArrayOf(1, 2, 3), DjSourceKind.RECENT)
            fail("damaged wav accepted on deck")
        } catch (e: Exception) {
            assertTrue(!e.message.isNullOrBlank())
        }
        println("dj library ok")
    }

    @Test fun dspDamagedRecovery() {
        val input = tone(440.0, 1.0)
        // Biquad NaN input / NaN settings must recover, not poison forever.
        val bq = Biquad(); bq.setLowpass(1000.0)
        var out = FloatArray(input.size) { bq.process(if (it == 100) Float.NaN else input[it]) }
        finite(out, "biquad nan in")
        assertTrue("biquad recovered peak=${peakOf(out.copyOfRange(24000, 48000))}",
            peakOf(out.copyOfRange(24000, 48000)) > 0.05f)
        val bq2 = Biquad(); bq2.setPeaking(Double.NaN, Double.NaN, Double.NaN)
        out = FloatArray(input.size) { bq2.process(input[it]) }
        finite(out, "biquad nan settings")
        val op = OnePole(); op.setCutoff(Double.NaN)
        out = FloatArray(input.size) { op.process(if (it == 10) Float.POSITIVE_INFINITY else input[it]) }
        finite(out, "onepole nan")
        val ps = PitchShifter(Double.NaN)
        out = FloatArray(input.size) { ps.process(input[it]) }
        finite(out, "pitchshifter nan semis")
        ps.semitones = 12.0
        out = FloatArray(input.size) { ps.process(if (it == 10) Float.NaN else input[it]) }
        finite(out, "pitchshifter nan in")
        val delay = DelayLine(4800); delay.delaySamples = 2400
        out = FloatArray(input.size) { delay.process(if (it == 0) Float.NaN else input[it]) }
        finite(out, "delay nan")
        println("dsp ok")
    }

    @Test fun everyVocalPresetBakesAndParamsCopyIndependent() {
        val input = tone(300.0, 2.0)
        var audible = 0
        for (preset in VocalPreset.values()) {
            val params = VocalChain.paramsFor(preset)
            val out = bakeAdjustedVocal(input, preset, params, 128.0)
            finite(out, "preset $preset")
            if (peakOf(out) > 0.01f) audible++
        }
        assertTrue("audible presets $audible/${VocalPreset.values().size}",
            audible >= VocalPreset.values().size - 2)
        val a = VocalChain.paramsFor(VocalPreset.CLEAN)
        val b = a.copy(); b.pitchShift = 9.0
        assertTrue(a.pitchShift != 9.0)
        println("vocal presets ok audible=$audible/${VocalPreset.values().size}")
    }

    @Test fun muteSoloBusAutomationLoopRegionSampleMissing() {
        fun song(): Project {
            val p = Project("MS", 128.0); p.patterns.clear()
            val kick = Channel.defaultFor(InstrumentId.KICK)
            kick.notes.addAll((0 until 64 step 4).map { NoteEvent(it.toDouble(), 1.0, 36, 1f) })
            val lead = Channel.defaultFor(InstrumentId.LEAD)
            lead.notes.addAll((0 until 64 step 8).map { NoteEvent(it.toDouble(), 4.0, 60, 0.8f) })
            p.patterns.add(Pattern("M", 64, mutableListOf(kick, lead)))
            p.blocks.clear(); p.blocks.add(Block(0, 0)); p.blocks.add(Block(0, 4))
            return p
        }
        val base = Engine.renderProject(song())
        assertTrue(peakOf(base) > 0.02f); finite(base, "base")
        val muted = song(); muted.patterns[0].channels[0].mute = true
        muted.patterns[0].channels[1].mute = true
        val mutedOut = Engine.renderProject(muted)
        finite(mutedOut, "muted")
        assertTrue("all muted still loud ${peakOf(mutedOut)}", peakOf(mutedOut) < peakOf(base) * 0.5f)
        val solo = song(); solo.patterns[0].channels[1].solo = true
        finite(Engine.renderProject(solo), "solo")
        assertTrue(peakOf(Engine.renderProject(solo)) > 0.01f)
        val bus = song(); bus.busLevels["Drums"] = 0f; bus.busLevels["Music"] = Float.NaN
        finite(Engine.renderProject(bus), "bus nan")
        val auto = song()
        val lane = AutomationLane(0, "volume")
        lane.points.add(AutoPoint(0.0, Float.NaN)); lane.points.add(AutoPoint(32.0, 5f))
        auto.automation.add(lane)
        finite(Engine.renderProject(auto), "automation nan")
        val loop = song(); loop.loopRegionOn = true
        loop.loopStartStep = 16; loop.loopEndStep = 8 // reversed
        finite(Engine.renderProject(loop), "loop reversed")
        // Sample channel with missing / NaN sample audio falls back finite.
        val sampleSong = song()
        sampleSong.patterns[0].channels[0].sampleFileName = "missing.wav"
        finite(Engine.renderProject(sampleSong), "missing sample")
        finite(Engine.renderProject(sampleSong, emptyMap(), emptyMap(),
            mapOf("missing.wav" to FloatArray(48000) { Float.NaN })), "nan sample")
        // Music/vocals muted flags.
        val mm = song(); mm.musicMuted = true
        finite(Engine.renderProject(mm), "music muted")
        println("mute/solo/bus/auto/loop/sample ok")
    }

    @Test fun oldVersionAndUserPresetsStandalone() {
        val old = """{"name":"Old Song","bpm":120,"version":1,
          "patterns":[{"name":"P","lengthSteps":16,"channels":[
            {"instrument":"KICK","notes":[{"start":0,"length":1,"midi":36,"velocity":0.9}]}]}],
          "blocks":[{"pattern":0,"bar":0}]}"""
        val p = ProjectIO.load(old)
        assertEquals("Old Song", p.name)
        assertTrue("old channels padded ${p.patterns[0].channels.size}",
            p.patterns[0].channels.size >= 10)
        finite(Engine.renderProject(p), "old render")
        val saved = ProjectIO.save(p)
        assertEquals(saved, ProjectIO.save(ProjectIO.load(saved)))
        // User sound presets standalone round trip.
        val shape = SoundShape(); shape.distortion = 0.5f
        val presets = listOf(UserSoundPreset("Mine", InstrumentId.BASS, shape, 0.4f, 0.6f, 0.1f, 0.2f, 0.0f))
        val loaded = ProjectIO.loadUserSoundPresets(ProjectIO.saveUserSoundPresets(presets))
        assertEquals(1, loaded.size); assertEquals("Mine", loaded[0].name)
        assertEquals(0.5f, loaded[0].shape.distortion, 0.001f)
        // Empty/garbage project text plain error.
        for (bad in listOf("", "not json", "[]", "{\"bpm\":}")) {
            try {
                ProjectIO.load(bad); fail("garbage project accepted: $bad")
            } catch (e: Exception) {
                assertTrue(!e.message.isNullOrBlank())
            }
        }
        println("old/presets ok")
    }
}
