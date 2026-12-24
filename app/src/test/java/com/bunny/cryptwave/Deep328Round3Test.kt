package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Deep 3.28 round 3: import/beatbox/tools/step/held/folders. */
class Deep328Round3Test {
    private fun tone(freq: Double, sec: Double): FloatArray =
        FloatArray((SAMPLE_RATE * sec).toInt()) {
            (sin(2 * PI * freq * it / SAMPLE_RATE) * 0.6).toFloat()
        }
    private fun finite(a: FloatArray, what: String) {
        val bad = a.indexOfFirst { !it.isFinite() }
        assertTrue("$what nonfinite at $bad/${a.size}", bad < 0)
    }

    @Test fun importDetectMidiZipDamaged() {
        assertEquals(ImportKind.AUDIO, ImportDetect.detect(ByteArray(0), "x.wav")) // PC share: empty falls through to name
        assertEquals(ImportKind.AUDIO, ImportDetect.detect(WavIO.write(tone(440.0, 1.0).let {
            val s = FloatArray(it.size * 2); for (i in it.indices) { s[i * 2] = it[i]; s[i * 2 + 1] = it[i] }; s
        }), "x.wav"))
        val p = Project("MidiSong", 128.0)
        p.patterns[0].channels[0].notes.add(NoteEvent(0.0, 1.0, 36, 1f))
        p.blocks.add(Block(0, 0))
        val midi = MidiExport.exportSong(p)
        assertEquals(ImportKind.MIDI, ImportDetect.detect(midi, "x.mid"))
        val parsed = MidiImport.parse(midi)
        assertTrue("midi notes ${parsed.totalNotes}", parsed.totalNotes >= 1)
        assertTrue(parsed.bpm.isFinite())
        // Damaged midi: truncated, garbage, huge vlq-ish.
        for (bad in listOf(ByteArray(0), byteArrayOf(1, 2, 3),
            midi.copyOf(20), ByteArray(1000) { 0x7F })) {
            try {
                val r = MidiImport.parse(bad)
                assertTrue(r.bpm.isFinite() || r.totalNotes == 0)
            } catch (e: Exception) {
                assertTrue("plain error: ${e.message}", !e.message.isNullOrBlank())
            }
        }
        // Zip bundle round trip + damaged zip + path traversal names.
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zip ->
            zip.putNextEntry(ZipEntry("song.json"))
            zip.write(ProjectIO.save(p).toByteArray()); zip.closeEntry()
            zip.putNextEntry(ZipEntry("../../evil.wav"))
            zip.write(WavIO.write(FloatArray(9600) { 0.2f })); zip.closeEntry()
            zip.putNextEntry(ZipEntry("vocals/lead.wav"))
            zip.write(WavIO.write(FloatArray(9600) { 0.3f })); zip.closeEntry()
        }
        assertEquals(ImportKind.ZIP, ImportDetect.detect(bos.toByteArray(), "x.zip"))
        val zr = ZipImport.read(bos.toByteArray())
        assertNotNull(zr.projectJson)
        assertTrue("media ${zr.media.map { it.name }}",
            zr.media.none { it.name.contains("..") || it.name.contains("/") })
        try {
            ZipImport.read(byteArrayOf(0x50, 0x4B, 1, 2, 3))
            fail("damaged zip accepted")
        } catch (e: IllegalArgumentException) {
            assertTrue(!e.message.isNullOrBlank())
        }
        // AudioTools resample damaged rates/channels.
        for ((ch, rate) in listOf(1 to 8000, 2 to 44100, 1 to 192000)) {
            val input = FloatArray(4800 * ch) { 0.3f }
            val out = AudioTools.toStereo48k(input, ch, rate)
            finite(out, "resample $ch/$rate"); assertTrue(out.isNotEmpty())
        }
        for (badRate in listOf(0, -1, Int.MAX_VALUE)) {
            try {
                val out = AudioTools.toStereo48k(FloatArray(4800) { 0.3f }, 1, badRate)
                finite(out, "bad rate $badRate")
                assertTrue("bad rate $badRate huge out ${out.size}", out.size < SAMPLE_RATE * 2 * 60)
            } catch (e: Exception) {
                assertTrue(!e.message.isNullOrBlank())
            }
        }
        try {
            assertEquals(0, AudioTools.decodeWavToStereo48k(ByteArray(0)).size)
        } catch (e: IllegalArgumentException) {
            assertTrue(!e.message.isNullOrBlank())
        }
        try {
            finite(AudioTools.decodeWavToStereo48k(ByteArray(200) { it.toByte() }), "garbage wav")
        } catch (e: IllegalArgumentException) {
            assertTrue(!e.message.isNullOrBlank())
        }
        println("import ok midiNotes=${parsed.totalNotes} zipMedia=${zr.media.size}")
    }

    @Test fun beatboxStudioPaidToolsDamaged() {
        // Beatbox: silence, short, NaN, hit pattern.
        assertTrue(Beatbox.analyse(FloatArray(100)).hits.isEmpty())
        assertTrue(Beatbox.analyse(FloatArray(SAMPLE_RATE * 4)).hits.isEmpty())
        val nanAudio = FloatArray(SAMPLE_RATE * 4) { if (it % 11 == 0) Float.NaN else 0f }
        Beatbox.analyse(nanAudio) // must not crash
        val hitsAudio = FloatArray(SAMPLE_RATE * 4)
        for (beat in 0 until 8) {
            val at = beat * SAMPLE_RATE / 2
            for (i in 0 until 2000) if (at + i < hitsAudio.size) {
                hitsAudio[at + i] = (sin(2 * PI * (if (beat % 2 == 0) 80.0 else 3000.0) * i / SAMPLE_RATE) *
                    0.9 * (1 - i / 2000.0)).toFloat()
            }
        }
        val result = Beatbox.analyse(hitsAudio)
        println("beatbox hits=${result.hits.size} ${result.guidance}")
        val notes = Beatbox.toNotes(result.hits, Double.NaN, 4, Float.NaN, Float.NaN)
        for ((_, list) in notes) for (n in list) {
            assertTrue(n.startStep.isFinite() && n.velocity.isFinite() && n.midi in 0..127)
        }
        // Studio tools damaged inputs.
        val input = tone(300.0, 2.0)
        val nanIn = FloatArray(48000) { if (it % 5 == 0) Float.NaN else 0.4f }
        finite(StudioTools.normalize(nanIn, Float.NaN), "normalize nan")
        finite(StudioTools.normalize(input, -1f), "normalize neg ceiling")
        finite(StudioTools.timeStretch(input, Double.NaN), "stretch nan")
        finite(StudioTools.timeStretch(input, 1000.0), "stretch huge")
        finite(StudioTools.timeStretch(input, 0.0), "stretch zero")
        finite(StudioTools.timeStretch(nanIn, 2.0), "stretch nan in")
        finite(StudioTools.pitchCorrect(nanIn, SAMPLE_RATE, 0, true, Float.NaN, Float.NaN), "pitchcorrect nan")
        finite(StudioTools.vocalCleanup(nanIn, SAMPLE_RATE, 1f, 1f, 1f, 1f, 1f), "cleanup nan")
        val stereo = FloatArray(input.size * 2)
        for (i in input.indices) { stereo[i * 2] = input[i]; stereo[i * 2 + 1] = input[i] }
        val mastered = StudioTools.master(stereo, SAMPLE_RATE, "Club Loud", true, true)
        finite(mastered.audio, "master")
        assertTrue(peakOf(mastered.audio) > 0.05f)
        val masteredNan = StudioTools.master(
            FloatArray(96000) { if (it % 7 == 0) Float.NaN else 0.5f },
            SAMPLE_RATE, "No Such Preset", true, false)
        finite(masteredNan.audio, "master nan")
        // Groove/fill/roll/chord/arp on empty + dense pattern.
        val pat = Pattern("T", 64, mutableListOf(Channel.defaultFor(InstrumentId.KICK)))
        pat.channels[0].notes.add(NoteEvent(0.0, 1.0, 36, 1f))
        StudioTools.applyGroove(pat, Float.NaN, Float.NaN)
        StudioTools.addFill(pat, 0, 100)
        StudioTools.makeRoll(pat, 0, -5, 1000)
        StudioTools.makeRoll(pat, 99, 0, 4)
        for (n in pat.channels[0].notes) {
            assertTrue(n.startStep.isFinite() && n.velocity.isFinite())
        }
        assertTrue("roll/fill bounded ${pat.channels[0].notes.size}",
            pat.channels[0].notes.size < 5000)
        println("tools ok notes=${pat.channels[0].notes.size}")
    }

    @Test fun stepInputHeldToneOverdubRecordKeysFolders() {
        val pat = Pattern("T", 64, mutableListOf(
            Channel.defaultFor(InstrumentId.LEAD),
            Channel.defaultFor(InstrumentId.BASS)))
        val state = StepInputState(channelIndex = 0, step = 0)
        repeat(80) { state.writeKey(pat, 60 + (it % 12), 0.9f) }
        assertTrue(pat.channels[0].notes.isNotEmpty())
        state.channelIndex = 99; assertFalse(state.writeKey(pat, 60, 0.9f))
        state.channelIndex = 0; state.step = -5; assertFalse(state.writeKey(pat, 60, 0.9f))
        state.step = 100000; assertFalse(state.writeKey(pat, 60, 0.9f))
        state.step = 0; state.writeKey(pat, 999, Float.NaN)
        for (n in pat.channels[0].notes) {
            assertTrue("midi ${n.midi}", n.midi in 0..127)
            assertTrue(n.velocity.isFinite())
        }
        // Held tone sanitize + presets.
        val note = NoteEvent(0.0, 16.0, 60, 0.9f)
        HeldTone.makeHeld(note, 100000)
        HeldTone.sanitize(note)
        assertTrue(note.lengthSteps.isFinite() && note.lengthSteps <= HeldTone.MAX_BLOCKS * 16)
        for (preset in HeldTone.PRESETS) {
            val n2 = NoteEvent(0.0, 16.0, 60, 0.9f)
            HeldTone.applyPreset(n2, preset)
            assertTrue(HeldTone.describe(n2).isNotBlank())
            assertTrue(HeldTone.bendSemitonesAt(n2.heldBendShape, n2.heldBendSemitones, 0.5).isFinite())
            assertTrue(HeldTone.bendSemitonesAt(n2.heldBendShape, Double.NaN, Double.NaN).isFinite())
        }
        // Overdub quantize extremes.
        for (s in QuantizeStrength.values()) {
            assertTrue(Overdub.quantize(Double.NaN, s).isFinite())
            assertTrue(Overdub.quantize(1e12, s).isFinite())
        }
        assertEquals(0, GridBlockDrag.snapStep(Double.NaN))
        // RecordMyKeys timing extremes.
        assertTrue(RecordMyKeys.stepsForElapsed(-1000, Double.NaN).isFinite())
        assertTrue(RecordMyKeys.stepAtElapsed(Long.MAX_VALUE, 120.0, 64).isFinite())
        assertTrue(RecordMyKeys.heldSteps(-5, 0.0, 64).isFinite())
        assertEquals(0, RecordMyKeys.clampRow(-3, 4))
        assertEquals(3, RecordMyKeys.clampRow(99, 4))
        // Save folders encode/decode damaged.
        for (kind in SaveKind.values()) {
            val choice = SaveFolders.decodeChoice(null)
            assertTrue(SaveFolders.buttonWords(kind, choice).isNotBlank())
            assertTrue(SaveFolders.whereWords(kind, choice).isNotBlank())
        }
        val decoded = SaveFolders.decodeChoices("garbage\n\t=\n%zz")
        assertNotNull(decoded)
        assertEquals("a.wav", SaveFolders.nextFreeName("a.wav", emptySet()))
        assertTrue(SaveFolders.nextFreeName("a.wav", setOf("a.wav")) != "a.wav")
        val recents = RecentLoads.decode("garbage\n\n\t")
        assertNotNull(recents)
        println("step/held/overdub/keys/folders ok")
    }

    @Test fun fullSong3AllInstrumentsRandom600() {
        val p = Project("Round3 Song", 150.0); p.patterns.clear()
        val rnd = Random(31337)
        val channels = InstrumentId.values().take(16).map { inst ->
            val ch = Channel.defaultFor(inst)
            for (s in 0 until 64 step 4) {
                if (rnd.nextBoolean()) ch.notes.add(
                    NoteEvent(s.toDouble(), 2.0, 36 + rnd.nextInt(0, 36), 0.7f))
            }
            ch
        }.toMutableList()
        p.patterns.add(Pattern("All", 64, channels))
        p.blocks.clear(); for (b in 0 until 16 step 4) p.blocks.add(Block(0, b))
        VocalGridRows.ensure(p)
        val clip = VocalClip("v.wav", 0, VocalPreset.CLASSIC_HELLEKTRO, durationSteps = 128.0)
        p.vocalClips.add(clip); VocalGridRows.moveBlock(p, clip, 0, 0.0)
        val audio = mapOf("v.wav" to tone(260.0, 12.0))
        val undo = mutableListOf<String>()
        repeat(600) { step ->
            if (step % 50 == 0) undo.add(ProjectIO.save(p))
            when (rnd.nextInt(8)) {
                0 -> { val ch = channels.random(rnd)
                    ch.volume = listOf(0f, 0.5f, 1f, Float.NaN, 5f).random(rnd)
                    ch.pan = listOf(-1f, 0f, 1f, Float.NaN).random(rnd) }
                1 -> { val ch = channels.random(rnd)
                    ch.notes.add(NoteEvent(rnd.nextInt(0, 64).toDouble(), 1.0,
                        rnd.nextInt(0, 128), rnd.nextFloat())) }
                2 -> { val ch = channels.random(rnd)
                    if (ch.notes.isNotEmpty()) ch.notes.removeAt(rnd.nextInt(ch.notes.size)) }
                3 -> p.bpm = listOf(90.0, 150.0, 200.0, Double.NaN).random(rnd)
                4 -> VocalMusicMatch.apply(p)
                5 -> { val sel = GridSelection.of(rnd.nextInt(0, 30), rnd.nextInt(0, 64),
                        rnd.nextInt(0, 30), rnd.nextInt(0, 64))
                    val cb = GridClipboardEngine.capture(p, 0, sel)
                    GridClipboardEngine.paste(p, 0, cb, sel.firstRow,
                        rnd.nextInt(0, 64), repeat = rnd.nextInt(1, 4)) }
                6 -> if (p.vocalClips.isNotEmpty()) {
                    val c = p.vocalClips.random(rnd)
                    VocalClipEdit.splitAt(p, c, rnd.nextDouble(0.0, 256.0)) }
                else -> { val row = p.vocalRows.random(rnd)
                    row.preset = VocalPreset.values().random(rnd)
                    row.params = VocalChain.paramsFor(row.preset) }
            }
            assertTrue(p.vocalClips.size <= VocalClipEdit.MAX_BLOCKS)
            if (step % 150 == 149) {
                val saved = ProjectIO.save(p)
                assertEquals(saved, ProjectIO.save(ProjectIO.load(saved)))
                finite(Engine.renderPatternLoop(p, 0, 1, audio), "r3 loop $step")
            }
        }
        p.bpm = 150.0
        // Pattern loop, not whole-song: 600 random pastes make a
        // pathological song length for a shared test box.
        val render = Engine.renderPatternLoop(p, 0, 4, audio)
        finite(render, "r3 render")
        assertTrue("r3 peak finite", peakOf(render).isFinite())
        for (s in undo) assertEquals(s, ProjectIO.save(ProjectIO.load(s)))
        println("r3 song ok clips=${p.vocalClips.size} notes=${channels.sumOf { it.notes.size }}")
    }
}
