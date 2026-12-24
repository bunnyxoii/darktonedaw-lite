package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.PI
import kotlin.math.sin

/** Cross-share final check: DarkTone PC 30 bugs probed in StaticBlackDAW. */
class Deep328CrossPcTest {
    private fun tone(sec: Double = 1.0, stereo: Boolean = false): FloatArray {
        val frames = (SAMPLE_RATE * sec).toInt()
        val out = FloatArray(if (stereo) frames * 2 else frames)
        for (i in 0 until frames) {
            val v = (sin(2 * PI * 220.0 * i / SAMPLE_RATE) * 0.6).toFloat()
            if (stereo) { out[i * 2] = v; out[i * 2 + 1] = v } else out[i] = v
        }
        return out
    }
    private fun dirty(a: FloatArray): FloatArray {
        for (i in a.indices step 7) a[i] = Float.NaN
        for (i in a.indices step 11) a[i] = Float.POSITIVE_INFINITY
        for (i in a.indices step 13) a[i] = 1e30f
        return a
    }
    private fun finite(a: FloatArray, what: String) {
        val bad = a.indexOfFirst { !it.isFinite() }
        assertTrue("$what nonfinite at $bad/${a.size}", bad < 0)
    }
    private fun plain(block: () -> Unit) {
        try { block() } catch (e: IllegalArgumentException) { return }
    }

    @Test fun pc01SynthNameEscaping() {
        for (name in listOf("Mine \\e \\n = ;", "a\\eb", "a\\nb", "back\\slash", "eq=sign", "line\nbreak", "\\e\\n\\\\=")) {
            val p = SynthPatch(name = name, category = name)
            val back = SynthSongIO.decodePatch(SynthSongIO.encodePatch(p))
            assertEquals("name <$name>", name, back.name)
            assertEquals("cat <$name>", name, back.category)
        }
    }

    @Test fun pc02PasteBounds() { // already fixed round2; reprove
        val p = Project(); p.patterns[0].channels[0].notes.add(NoteEvent(0.0, 1.0, 36))
        val sel = GridSelection.of(0, 0, 0, 15)
        val clip = GridClipboardEngine.capture(p, 0, sel)
        val before = ProjectIO.save(p)
        val r = GridClipboardEngine.paste(p, 0, clip, 0, Int.MAX_VALUE, 100000)
        assertNotNull(r); assertEquals(before, ProjectIO.save(p))
    }

    @Test fun pc04MidiExportNan() {
        val p = Project(bpm = Double.NaN)
        p.patterns[0].channels[0].notes.add(
            NoteEvent(Double.NaN, Double.NaN, 9999, Float.NaN).apply {
                blockPitch = Double.NaN
            })
        val bytes = MidiExport.exportSong(p)
        assertEquals("MThd", String(bytes, 0, 4, Charsets.US_ASCII))
    }

    @Test fun pc05VocalChainNan() {
        val params = VocalParams().apply {
            pitchShift = 1e9; breathiness = Float.NaN; formantShift = Double.NaN
        }
        val out = bakeAdjustedVocal(dirty(tone(1.0)), VocalPreset.CLASSIC_HELLEKTRO, params, Double.NaN)
        finite(out, "bake nan")
    }

    @Test fun pc06_09OverflowAndNanProject() {
        val p = Project(bpm = Double.NaN)
        p.blocks.add(Block(0, Int.MAX_VALUE))
        val bars = p.songLengthBars()
        assertTrue("songLengthBars=$bars", bars in 0..1024)
        assertTrue(AudioClip("a.wav", "a", 0, durationSec = 4.0).apply {
            speed = Double.NaN; stretch = Double.NaN
        }.playLengthSec().isFinite())
        p.masterVolume = Float.NaN
        val saved = ProjectIO.save(p)
        assertFalse(saved.contains(": NaN")); assertFalse(saved.contains(": Infinity"))
        assertEquals(saved, ProjectIO.save(ProjectIO.load(saved)))
        // synth text inside project with corrupt numbers re-saves clean
        val evil = """{"name":"E","bpm":140,"synthSongs":"song\nname=X\nbpm=NaN\n","patterns":[],"blocks":[]}"""
        try {
            val loaded = ProjectIO.load(evil)
            val s2 = ProjectIO.save(loaded)
            assertEquals(s2, ProjectIO.save(ProjectIO.load(s2)))
        } catch (e: IllegalArgumentException) { /* plain refusal ok */ }
    }

    @Test fun pc07ResampleClipEdges() {
        plain { AudioTools.resample(tone(0.1), 3, SAMPLE_RATE, SAMPLE_RATE) }
        // 3-channel same-rate must not silently bypass or must be finite
        try {
            val r = AudioTools.resample(dirty(tone(0.1)), 3, SAMPLE_RATE, SAMPLE_RATE)
            finite(r, "3ch same rate")
        } catch (e: IllegalArgumentException) { }
        finite(AudioTools.resample(dirty(tone(0.1)), 1, SAMPLE_RATE, 44100), "resample dirty")
        plain { AudioTools.resample(tone(0.1), 1, SAMPLE_RATE, 0) }
        plain { AudioTools.resample(tone(0.1), 1, SAMPLE_RATE, Int.MAX_VALUE) }
    }

    @Test fun pc08CorruptVocalParamsLoad() {
        val evil = """{"name":"E","bpm":140,"patterns":[{"name":"P","lengthSteps":16,"channels":[]}],
            "blocks":[],"vocalClips":[{"file":"v.wav","name":"V","startBar":0,"preset":"CLASSIC_HELLEKTRO",
            "params":{"pitchShift":1e9,"formantShift":-1e9,"breathiness":1e9}}],
            "userSoundPresets":[{"name":"U","instrument":"KICK","drive":1e9,"cutoff":-1e9,
            "shape":{"tone":1e9,"pitchSemitones":1e9}}]}"""
        val loaded = ProjectIO.load(evil)
        val s = ProjectIO.save(loaded)
        assertEquals(s, ProjectIO.save(ProjectIO.load(s)))
        if (loaded.vocalClips.isNotEmpty()) {
            val out = bakeAdjustedVocal(tone(0.5), VocalPreset.CLASSIC_HELLEKTRO,
                loaded.vocalClips[0].params, 140.0)
            finite(out, "corrupt params bake")
        }
    }

    @Test fun pc10PatternLoopNegative() {
        finite(Engine.renderPatternLoop(Project(), 0, -5), "loop -5")
        finite(Engine.renderPatternLoop(Project(), 0, Int.MAX_VALUE), "loop MAX bounded")
    }

    @Test fun pc11CorruptWav() {
        val good = WavIO.write(tone(0.2, stereo = true))
        // negative data chunk size
        val neg = good.copyOf(); neg[40] = 0xFF.toByte(); neg[41] = 0xFF.toByte()
        neg[42] = 0xFF.toByte(); neg[43] = 0xFF.toByte()
        plain { WavIO.readFull(neg) }
        // huge chunk size in a junk chunk before data
        val huge = good.copyOf()
        huge[36] = 'J'.code.toByte(); huge[37] = 'U'.code.toByte()
        huge[38] = 'N'.code.toByte(); huge[39] = 'K'.code.toByte()
        huge[40] = 0xFF.toByte(); huge[41] = 0xFF.toByte(); huge[42] = 0xFF.toByte(); huge[43] = 0x7F
        plain { val r = WavIO.readFull(huge); finite(r.samples, "huge chunk") }
        // sample rate 0 / negative
        val sr = good.copyOf(); for (i in 24..27) sr[i] = 0
        plain { val r = WavIO.readFull(sr); assertTrue(r.sampleRate in 4000..384000) }
        // float WAV NaN/Inf/huge samples
        val fl = good.copyOf()
        fl[20] = 3; fl[21] = 0; fl[34] = 32; fl[35] = 0
        // write NaN float bits into first samples
        val nanBits = java.lang.Float.floatToRawIntBits(Float.NaN)
        for (k in 0 until 4) fl[44 + k] = ((nanBits shr (8 * k)) and 0xFF).toByte()
        val infBits = java.lang.Float.floatToRawIntBits(Float.POSITIVE_INFINITY)
        for (k in 0 until 4) fl[48 + k] = ((infBits shr (8 * k)) and 0xFF).toByte()
        val r = WavIO.readFull(fl); finite(r.samples, "float wav nan")
    }

    @Test fun pc12CorruptJson() {
        plain { ProjectIO.load("{\"name\":\"truncated") }
        plain { ProjectIO.load("{\"name\":\"E\"} trailing garbage") }
        plain { ProjectIO.load("[".repeat(5000) + "]".repeat(5000)) }
        plain { ProjectIO.load("{\"name\":\"\\u12\"}") }
        plain { ProjectIO.load("{\"name\":\"\\uzzzz\"}") }
    }

    @Test fun pc13TypedNumbers() {
        val r = TouchSelect.manual("99999999999999999999", "5", ManualSelectUnit.BARS, 16, 20, 128)
        if (r.selection != null) assertTrue(r.selection!!.firstStep <= r.selection!!.lastStep)
        val r2 = TouchSelect.manual("2147483647", "2147483647", ManualSelectUnit.BARS, 16, 20, 128)
        if (r2.selection != null) {
            assertTrue(r2.selection!!.lastStep < 100000)
            assertTrue(r2.selection!!.firstStep <= r2.selection!!.lastStep)
        }
    }

    @Test fun pc14ZipAndMidiLengths() {
        // zip entry bigger than total cap must refuse plainly (streaming fix
        // verified by code; here a >cap entry via zeros compresses small)
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zip ->
            zip.putNextEntry(ZipEntry("big.wav"))
            val chunk = ByteArray(1024 * 1024)
            repeat(301) { zip.write(chunk) }
            zip.closeEntry()
        }
        plain { ZipImport.read(bos.toByteArray()) }
        // corrupt MIDI track/meta lengths
        val midi = MidiExport.exportSong(Project())
        val bad = midi.copyOf()
        if (bad.size > 22) { for (i in 18..21) bad[i] = 0xFF.toByte() }
        plain { MidiImport.parse(bad) }
    }

    @Test fun pc15HeldAndShapeNan() {
        val note = NoteEvent(0.0, Double.NaN, 60).apply {
            heldTone = true; heldBendSemitones = Double.NaN
            heldFadeInSec = Double.NaN; heldFadeOutSec = Double.POSITIVE_INFINITY
        }
        HeldTone.sanitize(note)
        assertTrue(note.lengthSteps.isFinite() && note.heldBendSemitones.isFinite())
        assertTrue(note.heldFadeInSec.isFinite() && note.heldFadeOutSec.isFinite())
        val shape = SoundShape(pitchSemitones = Double.NaN, fineCents = Double.NaN, tone = Float.NaN)
        assertTrue("pitchOffset=${shape.pitchOffset()}", shape.pitchOffset().isFinite())
    }

    @Test fun pc17GridDragBounds() {
        val p = Project()
        val clip = VocalClip("v.wav", 0, VocalPreset.CLASSIC_HELLEKTRO, name = "V", durationSteps = 16.0)
        p.vocalClips.add(clip)
        val t = GridBlockDrag.vocalTarget(p, clip, 0, 0, Int.MAX_VALUE, -1, 128)
        assertFalse("drag MAX valid", t.valid)
        val t2 = GridBlockDrag.vocalTarget(p, clip, 0, 0, Int.MAX_VALUE, 0, Int.MAX_VALUE)
        assertFalse("drag MAX shownMAX valid step=${t2.startStep}", t2.valid && t2.startStep > 4096)
    }

    @Test fun pc18MidiApplyCaps() {
        val track = MidiTrackImport(0, "T", 0, -1,
            listOf(NoteEvent(0.0, 1.0, 60, 0.9f)), false)
        val huge = MidiImportResult(1, Double.NaN, 0, listOf(track), 64.0 * 300, emptyList())
        val p = Project(); val before = ProjectIO.save(p)
        try {
            MidiImport.applyToProject(p, huge, mapOf(0 to InstrumentId.LEAD))
            fail("huge MIDI apply should refuse plainly, patterns=${p.patterns.size}")
        } catch (e: IllegalArgumentException) {
            assertEquals(before, ProjectIO.save(p))
        }
        val nanNote = MidiImportResult(1, 120.0, 0,
            listOf(MidiTrackImport(0, "T", 0, -1,
                listOf(NoteEvent(Double.NaN, Double.NaN, 9999, Float.NaN)), false)),
            Double.NaN, emptyList())
        val p2 = Project()
        try {
            MidiImport.applyToProject(p2, nanNote, mapOf(0 to InstrumentId.LEAD))
            val s = ProjectIO.save(p2)
            assertEquals(s, ProjectIO.save(ProjectIO.load(s)))
            assertTrue(p2.bpm.isFinite())
        } catch (e: IllegalArgumentException) { }
    }

    @Test fun pc19LoadListCaps() {
        val blocks = (0 until 200000).joinToString(",") { "{\"pattern\":0,\"bar\":0}" }
        val evil = "{\"name\":\"E\",\"bpm\":140,\"patterns\":[{\"name\":\"P\",\"lengthSteps\":16,\"channels\":[]}],\"blocks\":[$blocks]}"
        val loaded = ProjectIO.load(evil)
        assertTrue("blocks loaded=${loaded.blocks.size}", loaded.blocks.size <= 8192)
        val notes = (0 until 200000).joinToString(",") {
            "{\"start\":0,\"length\":1,\"midi\":36,\"velocity\":0.9}" }
        val evil2 = "{\"name\":\"E\",\"bpm\":140,\"patterns\":[{\"name\":\"P\",\"lengthSteps\":16," +
            "\"channels\":[{\"instrument\":\"KICK\",\"notes\":[$notes]}]}],\"blocks\":[]}"
        val loaded2 = ProjectIO.load(evil2)
        val n = loaded2.patterns.sumOf { pat -> pat.channels.sumOf { it.notes.size } }
        assertTrue("notes loaded=$n", n <= 100000)
    }

    @Test fun pc20PaidAndStudioToolsNan() {
        val input = dirty(tone(0.5)); val stereo = dirty(tone(0.5, stereo = true))
        finite(PaidTools.ringMod(input, SAMPLE_RATE, Double.NaN, Float.NaN), "ringMod")
        finite(PaidTools.combResonance(input, SAMPLE_RATE, Double.NaN, Float.NaN, Float.NaN), "comb")
        finite(PaidTools.formantShape(input, SAMPLE_RATE, Double.NaN, Float.NaN), "formant")
        finite(PaidTools.deEss(input, SAMPLE_RATE, Float.NaN), "deEss")
        finite(PaidTools.gate(input, SAMPLE_RATE, Double.NaN, Float.NaN), "gate")
        finite(PaidTools.stutter(input, SAMPLE_RATE, Double.NaN, 0, Float.NaN), "stutter")
        finite(PaidTools.telephone(input, SAMPLE_RATE, Float.NaN), "telephone")
        finite(PaidTools.multibandDistortion(input, SAMPLE_RATE, Float.NaN), "multiband")
        finite(PaidTools.convolve(input, dirty(tone(0.05))), "convolve")
        finite(StudioTools.vocoder(dirty(tone(0.5)), SAMPLE_RATE, Double.NaN), "vocoder")
        finite(StudioTools.vocalEqPreset(input, SAMPLE_RATE, "bogus"), "eqPreset")
        assertTrue(StudioTools.estimatePitchHz(input, SAMPLE_RATE).isFinite())
        assertTrue(StudioTools.hzToMidi(Double.NaN).isFinite() ||
            StudioTools.hzToMidi(Double.NaN).isNaN()) // documented either; pitchCorrect covered round3
        val pat = Pattern(); pat.channels[0].notes.add(NoteEvent(0.0, 1.0, 36))
        StudioTools.addFill(pat, 99999, Int.MAX_VALUE)
        StudioTools.makeRoll(pat, -5, Int.MAX_VALUE, Int.MAX_VALUE)
        StudioTools.chordStamp(pat, 0, Int.MAX_VALUE, 9999, listOf(0, 4, 7), Float.NaN)
        StudioTools.arpeggiate(pat, 0, listOf(60, 64), "Up", Double.NaN, Int.MAX_VALUE)
        StudioTools.velocityPaint(pat, 0, 0, 15, Float.NaN, Float.NaN)
        for (ch in pat.channels) for (n in ch.notes) {
            assertTrue(n.startStep.isFinite() && n.midi in 0..127 && n.velocity.isFinite())
        }
        assertTrue("pattern notes=${pat.channels.sumOf { it.notes.size }}",
            pat.channels.sumOf { it.notes.size } <= 100000)
    }

    @Test fun pc22DspNan() {
        assertTrue(Dsp.clamp(Float.NaN, 0f, 1f).isFinite())
        assertTrue(Dsp.midiToFreq(Double.NaN).isFinite())
        assertTrue(Dsp.drive(Float.NaN, Float.NaN).isFinite())
        val gains = FloatArray(2); Dsp.panGains(Float.NaN, gains); finite(gains, "panGains")
        val send = dirty(tone(0.2, stereo = true)); val mix = FloatArray(send.size)
        val chorus = Chorus().apply { rateHz = Double.NaN; depthMs = Double.NaN; baseMs = 1e9 }
        chorus.processSend(send, mix, 0, 4096, Float.NaN); finite(mix, "chorus")
        chorus.processSend(tone(0.2, stereo = true), mix, 0, 4096, 0.5f); finite(mix, "chorus after")
        val delay = TempoDelay().apply { bpm = Double.NaN; beats = Double.NaN; feedback = Float.NaN }
        val mix2 = FloatArray(send.size)
        delay.processSend(send, mix2, 0, 4096, 0.5f); finite(mix2, "delay")
        val verb = SchroederReverb(); val mix3 = FloatArray(send.size)
        verb.processSend(send, mix3, 0, 4096, Float.NaN); finite(mix3, "reverb")
        verb.processSend(tone(0.2, stereo = true), mix3, 0, 4096, 0.5f); finite(mix3, "reverb after")
        val comp = Compressor().apply {
            thresholdDb = Double.NaN; ratio = Double.NaN; attackMs = Double.NaN
            releaseMs = -5.0; makeupDb = Double.NaN }
        val buf = dirty(tone(0.2, stereo = true))
        comp.process(buf, 0, buf.size / 2); finite(buf, "comp")
        assertTrue(comp.processMono(Float.NaN).isFinite())
        val lim = Limiter().apply { ceiling = Float.NaN }
        val buf2 = dirty(tone(0.2, stereo = true))
        lim.process(buf2, 0, buf2.size / 2); finite(buf2, "limiter")
        val bc = Bitcrush().apply { bits = Int.MAX_VALUE; holdSamples = Int.MAX_VALUE }
        assertTrue(bc.process(Float.NaN).isFinite())
        val rm = RingMod().apply { carrierHz = Double.NaN }
        assertTrue(rm.process(0.5f).isFinite()); assertTrue(rm.process(0.5f).isFinite())
        // bounds: offset/count past buffer must not crash
        val small = FloatArray(200)
        Chorus().processSend(small, small, 100000, 100000, 0.5f)
        TempoDelay().processSend(small, small, -100, 100000, 0.5f)
        SchroederReverb().processSend(small, small, 0, Int.MAX_VALUE, 0.5f)
        Compressor().process(small, 100000, 100000)
        Limiter().process(small, -100, Int.MAX_VALUE)
        finite(small, "dsp bounds")
    }

    @Test fun pc23GridLengthEtc() {
        assertTrue(GridLength.bars(Int.MAX_VALUE) in 1..100000)
        assertTrue(GridLength.widthUnits(Int.MAX_VALUE, Int.MAX_VALUE) >= 0)
        assertTrue(GridLength.vocalLoopSteps(16, Double.NaN) in 1..100000)
        assertTrue(GridLength.vocalLoopSteps(16, 1e18) in 1..100000)
        assertTrue(GridLength.wholeSongSteps(16, Int.MAX_VALUE, Double.NaN) >= 0)
    }

    @Test fun pc25PitcherMatchLiveNan() {
        val params = VocalParams().apply { breathiness = Float.NaN }
        val preset = VoicePitcher.PRESETS.first()
        val out = bakeAdjustedVocal(dirty(tone(0.5)), preset, params, 140.0)
        finite(out, "pitcher breathiness nan ($preset)")
        val p = Project(bpm = Double.NaN)
        p.patterns[0].channels[0].notes.add(NoteEvent(Double.NaN, 1.0, 9999, Float.NaN))
        val a = VocalMusicMatch.analyze(p)
        assertTrue(a.bpm.isFinite() && a.keyConfidence.isFinite())
        VocalMusicMatch.apply(p)
        val proc = LiveVocalProcessor(VocalPreset.CLASSIC_HELLEKTRO)
        val input = dirty(tone(0.2, stereo = true)); val outBuf = FloatArray(input.size)
        val nanParams = VocalParams().apply { pitchShift = Double.NaN; breathiness = Float.NaN }
        proc.processBlock(input, 0, 4096, nanParams, Double.NaN, outBuf, 0)
        finite(outBuf, "live nan")
        proc.processBlock(input, 100000, 100000, nanParams, 140.0, outBuf, 100000)
        proc.processBlock(tone(0.2, stereo = true), 0, 4096, VocalParams(), 140.0, outBuf, 0)
        finite(outBuf, "live after")
    }

    @Test fun pc26EmptyMp3Detect() {
        assertEquals(ImportKind.AUDIO, ImportDetect.detect(ByteArray(0), "song.mp3"))
        assertEquals(ImportKind.AUDIO, ImportDetect.detect(ByteArray(0), "song.wav"))
        assertEquals(ImportKind.MIDI, ImportDetect.detect(ByteArray(0), "song.mid"))
        assertEquals(ImportKind.UNKNOWN, ImportDetect.detect(ByteArray(0), "song.xyz"))
        assertEquals(ImportKind.UNKNOWN, ImportDetect.detect(ByteArray(0), ""))
    }

    @Test fun pc27SoundShapeKick() {
        val shape = SoundShape(
            distortion = Float.NaN, pitchSemitones = Double.NaN, fineCents = Double.NaN,
            octave = Int.MAX_VALUE, tone = Float.NaN, resonance = Float.NaN,
            attackScale = Float.NaN, lengthScale = Float.NaN, warmth = Float.NaN,
            glide = Float.NaN, detuneWidth = Float.NaN, sidechain = Float.NaN,
            sustain = Float.NaN, lfoAmount = Float.NaN, lfoRate = Float.NaN,
            gateAmount = Float.NaN, stutterAmount = Float.NaN)
        val voice = Voice(InstrumentId.KICK, 9999, Float.NaN, 48000,
            Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN,
            shape = shape, blockPitch = Double.NaN, blockTone = Float.NaN,
            blockDistortion = Float.NaN, eqLow = Float.NaN, eqMid = Float.NaN,
            eqHigh = Float.NaN, compAmount = Float.NaN, blockLength = Double.NaN,
            glideFromMidi = Double.NaN)
        val mix = FloatArray(16384 * 2); val bus = FloatArray(16384 * 2)
        voice.render(mix, bus, bus, bus, 0, 16384, null)
        finite(mix, "kick nan shape")
        // bounds
        val small = FloatArray(200)
        Voice(InstrumentId.LEAD, 60, 0.9f, 48000, 0.2f, 0.7f, 0.8f, 0f, 0f, 0f, 0f)
            .render(small, small, small, small, 100000, 100000, FloatArray(10))
        finite(small, "voice bounds")
    }

    @Test fun pc28HeldSaveExact() {
        val p = Project()
        p.patterns[0].channels[0].notes.add(NoteEvent(0.0, 1e9, 36).apply {
            heldTone = true; heldBendSemitones = 1e9
            heldFadeInSec = -5.0; heldFadeOutSec = 1e9
        })
        val s1 = ProjectIO.save(p)
        val s2 = ProjectIO.save(ProjectIO.load(s1))
        assertEquals("held save/load/save exact", s1, s2)
    }

    @Test fun pc29ZipSongJson() {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zip ->
            zip.putNextEntry(ZipEntry("info.json")); zip.write("{}".toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("song.json"))
            zip.write(ProjectIO.save(Project(name = "ZipSong")).toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("../../evil.wav"))
            zip.write(WavIO.write(tone(0.1, stereo = true))); zip.closeEntry()
        }
        val r = ZipImport.read(bos.toByteArray())
        assertNotNull(r.projectJson)
        assertTrue(r.media.all { !it.name.contains("/") && !it.name.contains("..") })
    }

    @Test fun pc30RenderBlockMax() {
        val p = Project()
        p.patterns[0].channels[0].notes.add(NoteEvent(0.0, 1.0, 36))
        val session = RenderSession(p, emptyMap())
        val out = session.renderBlock(Int.MAX_VALUE)
        assertTrue("renderBlock MAX size=${out.size}", out.size <= SAMPLE_RATE * 60 * 2)
        finite(out, "renderBlock MAX")
        finite(session.renderBlock(4096), "renderBlock after")
    }
}
