package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

/**
 * Deep test round 2 for 3.28: different angles from round 1 —
 * corrupt/huge project files, WAV/MIDI/import abuse, render entry
 * points with nonsense arguments, grid clipboard / rows / studio
 * tools extremes, DJ capture separation + finer deck behaviour,
 * and a slow 3/4 song with a different 400-op storm.
 */
class Deep328Round2Test {

    private fun mono(seconds: Double, hz: Double = 262.0) =
        FloatArray((seconds * SAMPLE_RATE).toInt()) { i ->
            (sin(2 * PI * hz * i / SAMPLE_RATE) * 0.4).toFloat()
        }

    private fun stereo(seconds: Double, hz: Double = 220.0) =
        FloatArray((seconds * SAMPLE_RATE).toInt() * 2) { i ->
            (sin(2 * PI * hz * (i / 2) / SAMPLE_RATE) * 0.5).toFloat()
        }

    private fun smallSong(): Pair<Project, MutableMap<String, FloatArray>> {
        val project = Project(name = "Deep328 B", bpm = 100.0)
        val pattern = project.patterns[0]
        for (s in 0 until 32 step 4)
            pattern.channel(InstrumentId.KICK).notes.add(
                NoteEvent(s.toDouble(), 1.0, 36, 0.9f))
        for (s in 0 until 32 step 2)
            pattern.channel(InstrumentId.BASS).notes.add(
                NoteEvent(s.toDouble(), 1.5, 38, 0.9f))
        project.blocks.addAll(listOf(Block(0, 0), Block(0, 2)))
        VocalGridRows.ensureDefaultRows(project)
        val audio = mutableMapOf("take.wav" to mono(8.0))
        val track = project.vocalTracks[0]
        val clip = VocalClip("take.wav", 0, track.preset, 0.85f,
            track.params.copy(), trackId = track.id,
            durationSteps = 32.0, trimStartSec = 0.0, trimEndSec = 4.0)
        VocalGridRows.setBlockStartStep(project, clip, 0.0)
        project.vocalClips.add(clip)
        return project to audio
    }

    @Test
    fun corruptProjectNumbersLoadRenderSaveReload() {
        val (project, audio) = smallSong()
        val json = ProjectIO.save(project)
        // Hand-corrupted numbers: overflow to Infinity, huge, tiny.
        val corrupt = json
            .replace(Regex("\"bpm\":[^,}]+"), "\"bpm\":1e999")
            .replace(Regex("\"masterVolume\":[^,}]+"), "\"masterVolume\":-1e999")
            .replace(Regex("\"swing\":[^,}]+"), "\"swing\":1e999")
        assertNotEquals(json, corrupt)
        val loaded = ProjectIO.load(corrupt)
        assertTrue("bpm finite ${loaded.bpm}", loaded.bpm.isFinite())
        assertTrue(loaded.masterVolume.isFinite())
        assertTrue(loaded.swing.isFinite())
        val rendered = Engine.renderProject(loaded, audio)
        assertTrue(rendered.all { it.isFinite() })
        assertTrue(rmsOf(rendered) > 0.001)
        // Saving the repaired project must produce loadable JSON,
        // byte-stable from then on.
        val saved = ProjectIO.save(loaded)
        assertFalse(saved.contains("Infinity"))
        assertFalse(saved.contains("NaN"))
        assertEquals(saved, ProjectIO.save(ProjectIO.load(saved)))
        // A project whose fields were poisoned in memory (any path)
        // must still save to loadable JSON, never "NaN"/"Infinity".
        val (poisoned, _) = smallSong()
        poisoned.bpm = Double.NaN
        poisoned.masterVolume = Float.POSITIVE_INFINITY
        poisoned.swing = Float.NaN
        poisoned.vocalTracks[0].params.grit = Float.NaN
        poisoned.vocalTracks[0].params.pitchShift = Double.POSITIVE_INFINITY
        poisoned.patterns[0].channels[0].volume = Float.NaN
        val poisonedJson = ProjectIO.save(poisoned)
        assertFalse(poisonedJson.contains("NaN"))
        assertFalse(poisonedJson.contains("Infinity"))
        val reloaded = ProjectIO.load(poisonedJson)
        assertTrue(reloaded.bpm.isFinite())
        val out = Engine.renderProject(reloaded, audio)
        assertTrue(out.all { it.isFinite() })
    }

    @Test
    fun renderEntryPointsWithNonsenseArguments() {
        val (project, audio) = smallSong()
        // Pattern loop: negative / zero / huge bars, bad index.
        for (bars in listOf(-5, 0, 1, 2)) {
            val loop = Engine.renderPatternLoop(project, 0, bars, audio)
            assertTrue("bars $bars finite", loop.all { it.isFinite() })
            if (bars <= 0) assertEquals(0, loop.size)
        }
        val badIndex = Engine.renderPatternLoop(project, 999, 1, audio)
        assertTrue(badIndex.all { it.isFinite() })
        val negIndex = Engine.renderPatternLoop(project, -3, 1, audio)
        assertTrue(negIndex.all { it.isFinite() })
        // Render range: NaN / huge start, negative / zero samples.
        for ((start, count) in listOf(
            Double.NaN to 4096, Double.POSITIVE_INFINITY to 4096,
            -100.0 to 4096, 1e12 to 4096, 0.0 to -100, 0.0 to 0)) {
            val range = Renderer.renderRange(project, start, count, audio)
            assertTrue("range $start/$count finite",
                range.all { it.isFinite() })
            if (count <= 0) assertEquals(0, range.size)
        }
        // Session seek/block nonsense.
        val session = RenderSession(project, audio)
        session.mode = PlayMode.SONG
        session.seekStep(Double.NaN)
        assertTrue(session.renderBlock(4096).all { it.isFinite() })
        assertTrue(session.playheadStep.isFinite())
        session.seekStep(1e12)
        assertTrue(session.renderBlock(4096).all { it.isFinite() })
        assertTrue(session.playheadStep.isFinite())
        assertEquals(0, session.renderBlock(-10).size)
        assertEquals(0, session.renderBlock(0).size)
        // Stems for missing row / channel index.
        assertTrue(Engine.renderVocalTrackStem(project, 99999, audio)
            .all { it.isFinite() })
        assertTrue(Engine.renderStemByIndex(project, 99999, audio)
            .all { it.isFinite() })
        assertTrue(Engine.renderStemByIndex(project, -1, audio)
            .all { it.isFinite() })
    }

    @Test
    fun wavMidiImportAbuse() {
        // WAV write with NaN/Inf/huge samples reads back finite.
        val nasty = floatArrayOf(Float.NaN, Float.POSITIVE_INFINITY,
            Float.NEGATIVE_INFINITY, 1e30f, -1e30f, 0.5f, -0.5f, 0f)
        val wav = WavIO.write(nasty)
        val back = WavIO.readFull(wav)
        assertEquals(nasty.size, back.samples.size)
        assertTrue(back.samples.all { it.isFinite() && abs(it) <= 1.001f })
        // Truncated / garbage WAV: plain failure, never a crash loop.
        for (bytes in listOf(ByteArray(0), ByteArray(10) { 65 },
            wav.copyOf(20), wav.copyOf(wav.size / 2),
            ByteArray(200) { (it * 37 % 256).toByte() })) {
            try {
                val read = WavIO.readFull(bytes)
                assertTrue(read.samples.all { it.isFinite() })
            } catch (e: Exception) {
                assertTrue(e.message?.isNotBlank() ?: true)
            }
        }
        // Import detection on garbage / empty / lying extensions.
        // Cross-share (PC, Dec 20): an empty file with a known
        // audio name still detects as audio; loading refuses it
        // plainly instead of the picker calling it unknown.
        assertEquals(ImportKind.AUDIO,
            ImportDetect.detect(ByteArray(0), "x.wav"))
        assertEquals(ImportKind.AUDIO,
            ImportDetect.detect(ByteArray(0), "song.mp3"))
        assertEquals(ImportKind.UNKNOWN,
            ImportDetect.detect(ByteArray(100) { 7 }, "x.bin"))
        // A known audio extension is trusted by name (some formats
        // have no magic bytes); the decoder refuses plainly later.
        assertEquals(ImportKind.AUDIO,
            ImportDetect.detect(ByteArray(100) { 7 }, "x.wav"))
        // MIDI parse garbage.
        for (bytes in listOf(ByteArray(0), "MThd".toByteArray(),
            ByteArray(500) { (it * 91 % 256).toByte() })) {
            try {
                val parsed = MidiImport.parse(bytes)
                assertTrue(parsed.tracks.size >= 0)
            } catch (e: Exception) {
                assertTrue(true) // plain refusal is fine
            }
        }
        // AudioTools decode of garbage WAV bytes.
        try {
            val decoded = AudioTools.decodeWavToStereo48k(ByteArray(100) { 3 })
            assertTrue(decoded.all { it.isFinite() })
        } catch (e: Exception) {
            assertTrue(true)
        }
        // Empty-song MIDI export still a valid header.
        val emptyMidi = MidiExport.exportSong(Project(name = "E", bpm = 120.0))
        assertEquals("MThd", String(emptyMidi, 0, 4, Charsets.US_ASCII))
        // NaN bpm MIDI export.
        val nanProject = Project(name = "N", bpm = Double.NaN)
        val nanMidi = MidiExport.exportSong(nanProject)
        assertEquals("MThd", String(nanMidi, 0, 4, Charsets.US_ASCII))
    }

    @Test
    fun gridClipboardAndRowsExtremes() {
        val (project, audio) = smallSong()
        val pattern = project.patterns[0]
        val rows = pattern.channels.size + project.vocalTracks.size
        // Reversed / OOB selections copy safely.
        for (sel in listOf(
            GridSelection(5, 0, 15, 0),
            GridSelection(-10, 999, -50, 9999),
            GridSelection(0, 0, 0, 0),
            GridSelection(rows + 5, rows + 9, 0, 15))) {
            val clip = GridClipboard.copy(project, pattern, sel)
            val before = ProjectIO.save(project)
            val paste = GridClipboard.paste(project, pattern, clip, 0, 16)
            assertTrue(paste.problem != null || paste.notes + paste.blocks >= 0)
            if (paste.problem != null)
                assertEquals(before, ProjectIO.save(project))
        }
        // Paste at huge / negative steps refused, nothing changes.
        val clip = GridClipboard.copy(project, pattern,
            GridSelection(0, 1, 0, 15))
        for ((row, step) in listOf(0 to 100000, 0 to -16, 999 to 0, -1 to 0)) {
            val before = ProjectIO.save(project)
            val paste = GridClipboard.paste(project, pattern, clip, row, step)
            if (paste.problem != null)
                assertEquals("paste $row/$step refused clean",
                    before, ProjectIO.save(project))
        }
        // Cut/delete everything in the rectangle, then undo by JSON.
        val snap = ProjectIO.save(project)
        GridClipboard.cut(project, pattern,
            GridSelection(0, rows - 1, 0, 31))
        val afterCut = Engine.renderProject(project, audio)
        assertTrue(afterCut.all { it.isFinite() })
        assertTrue(GridClipboard.restore(project, snap))
        assertEquals(snap, ProjectIO.save(project))
        // Rows: add many, duplicate/remove OOB, remove down to few.
        repeat(10) { ChannelRows.addRow(project, InstrumentId.PLUCK) }
        val countAfterAdd = project.patterns[0].channels.size
        assertTrue(project.patterns.all { it.channels.size == countAfterAdd })
        ChannelRows.duplicateRow(project, 99999, pattern)
        ChannelRows.duplicateRow(project, -1, pattern)
        assertFalse(ChannelRows.removeRow(project, 99999))
        assertFalse(ChannelRows.removeRow(project, -1))
        assertTrue(project.patterns.all {
            it.channels.size == project.patterns[0].channels.size })
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        val rendered = Engine.renderProject(project, audio)
        assertTrue(rendered.all { it.isFinite() })
        assertTrue(rmsOf(rendered) > 0.001)
    }

    @Test
    fun studioToolsBeatboxOverdubExtremes() {
        val (project, audio) = smallSong()
        val pattern = project.patterns[0]
        // Groove / fill / roll / chord / arp / velocity nonsense.
        StudioTools.applyGroove(pattern, Float.NaN, Float.NaN, seed = 1)
        StudioTools.applyGroove(pattern, 99f, -99f, seed = 2)
        StudioTools.addFill(pattern, 99999, 2)
        StudioTools.addFill(pattern, -1, 2)
        StudioTools.makeRoll(pattern, 0, -5, 4)
        StudioTools.makeRoll(pattern, 0, 99999, 4)
        StudioTools.makeRoll(pattern, 0, 0, -3)
        StudioTools.chordStamp(pattern, 0, 0, 999,
            StudioTools.CHORDS.values.first())
        StudioTools.chordStamp(pattern, 0, 0, -50,
            StudioTools.CHORDS.values.first())
        StudioTools.arpeggiate(pattern, 0, emptyList(), "Up", 2.0, 2)
        StudioTools.arpeggiate(pattern, 99999, listOf(60), "Up", 2.0, 2)
        StudioTools.velocityPaint(pattern, 0, 31, 0, Float.NaN, 99f)
        for (ch in pattern.channels) for (n in ch.notes) {
            assertTrue(n.startStep.isFinite())
            assertTrue(n.midi in 0..127)
            assertTrue(n.velocity.isFinite())
        }
        // Pitch helpers on silence / NaN.
        assertTrue(StudioTools.estimatePitchHz(FloatArray(4096), SAMPLE_RATE)
            .isFinite())
        assertTrue(StudioTools.estimatePitchHz(
            FloatArray(4096) { Float.NaN }, SAMPLE_RATE).isFinite())
        assertTrue(StudioTools.hzToMidi(0.0).let { it.isFinite() || it < 0 })
        // Normalize / stretch / cleanup on empty, NaN, silent.
        for (input in listOf(FloatArray(0), FloatArray(1000),
            FloatArray(1000) { Float.NaN }, mono(1.0))) {
            assertTrue(StudioTools.normalize(input).all { it.isFinite() })
            assertTrue(StudioTools.timeStretch(input, Double.NaN)
                .all { it.isFinite() })
            assertTrue(StudioTools.timeStretch(input, 100.0)
                .all { it.isFinite() })
            assertTrue(StudioTools.timeStretch(input, 0.001)
                .all { it.isFinite() })
        }
        // Beatbox analyse silence/NaN, apply NaN hits.
        assertTrue(Beatbox.analyse(FloatArray(SAMPLE_RATE)).hits.size >= 0)
        assertTrue(Beatbox.analyse(
            FloatArray(SAMPLE_RATE) { Float.NaN }).hits.size >= 0)
        val notesBefore = pattern.channels.sumOf { it.notes.size }
        Beatbox.applyToPattern(project, pattern, listOf(
            BeatboxHit(Double.NaN, BeatboxKind.KICK, Float.NaN, 0.5f,
                0.5f, 0.1f, 0.1f, 0.2),
            BeatboxHit(99.0, BeatboxKind.SNARE, 0.8f, 0.5f,
                0.5f, 0.1f, 0.1f, 0.2)), bars = 1, layerName = "nan hits")
        for (ch in pattern.channels) for (n in ch.notes)
            assertTrue(n.startStep.isFinite() && n.velocity.isFinite())
        assertTrue(pattern.channels.sumOf { it.notes.size } >= notesBefore)
        // Overdub NaN note, undo empty passes.
        val pass = Overdub.beginPass(project, "nan pass")
        Overdub.recordNote(pattern, 0, 999, Float.NaN, Double.NaN,
            Double.NaN, pass, QuantizeStrength.FULL)
        for (ch in pattern.channels) for (n in ch.notes) {
            assertTrue(n.startStep.isFinite())
            assertTrue(n.midi in 0..127)
        }
        Overdub.undoLastPass(project)
        Overdub.undoLastPass(project)
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        assertTrue(Engine.renderProject(project, audio)
            .all { it.isFinite() })
    }

    @Test
    fun djCaptureSeparationAndFineBehaviour() {
        // Record-mix separation: DJ recording only taps decks,
        // project recording only taps the project.
        val djCapture = MixCapture(SAMPLE_RATE)
        djCapture.start(forDjDecks = true)
        assertTrue(djCapture.accepts(djActive = true, projectPlaying = false))
        assertFalse(djCapture.accepts(djActive = false, projectPlaying = true))
        assertFalse(djCapture.accepts(djActive = false, projectPlaying = false))
        val projectCapture = MixCapture(SAMPLE_RATE)
        projectCapture.start()
        assertTrue(projectCapture.accepts(djActive = false, projectPlaying = true))
        assertFalse(projectCapture.accepts(djActive = true, projectPlaying = false))
        assertFalse(projectCapture.accepts(djActive = true, projectPlaying = true))
        assertFalse(projectCapture.accepts(djActive = false, projectPlaying = false))
        // Crossfader curve monotonic, endpoints exact.
        val decks = DjDecks()
        var lastA = Float.MAX_VALUE
        var lastB = -1f
        for (i in 0..20) {
            decks.crossfader = -1f + i * 0.1f
            val (a, b) = decks.crossfadeGains()
            assertTrue(a <= lastA + 0.001f)
            assertTrue(b >= lastB - 0.001f)
            assertEquals(1.0, (a * a + b * b).toDouble(), 0.01)
            lastA = a; lastB = b
        }
        // Tiny loop at high BPM still loops, never sticks at end.
        decks.deckA.load("A", DjSourceKind.SONG, stereo(16.0), 240.0)
        decks.deckA.seekSeconds(4.0)
        decks.deckA.loopBeats(0.25)
        assertTrue(decks.deckA.loopOn)
        decks.deckA.play()
        val loopBlock = decks.renderBlock(SAMPLE_RATE * 3)
        assertTrue(loopBlock.all { it.isFinite() })
        assertTrue(decks.deckA.positionSec in 3.9..4.2)
        assertTrue(decks.deckA.playing)
        decks.deckA.exitLoop()
        // Load while scratching: scratch cleared, paused at start.
        decks.deckA.scratch(2.0)
        decks.deckA.load("B-side", DjSourceKind.EXPORT, stereo(4.0, 330.0))
        assertNull(decks.deckA.scratchRate)
        assertFalse(decks.deckA.playing)
        assertEquals(0.0, decks.deckA.positionSec, 0.001)
        // Tempo extremes: position advances at the set rate.
        decks.deckA.tempoRate = 0.5
        decks.deckA.play()
        decks.crossfader = -1f
        decks.renderBlock(SAMPLE_RATE * 2)
        assertEquals(1.0, decks.deckA.positionSec, 0.03)
        decks.deckA.tempoRate = 1.5
        decks.renderBlock(SAMPLE_RATE)
        assertEquals(2.5, decks.deckA.positionSec, 0.03)
        // Eject resets name/kind/loop/cues; deck reusable after.
        decks.deckA.hotCue(0)
        decks.deckA.loopBeats(2.0)
        decks.deckA.eject()
        assertEquals("", decks.deckA.trackName)
        assertNull(decks.deckA.sourceKind)
        assertFalse(decks.deckA.loopOn)
        assertTrue(decks.deckA.hotCues.all { it < 0 })
        decks.deckA.load("again", DjSourceKind.CLIP, stereo(2.0))
        decks.deckA.play()
        assertTrue(rmsOf(decks.renderBlock(SAMPLE_RATE / 2)) > 0.01)
        // renderBlock nonsense counts bounded.
        assertEquals(0, decks.renderBlock(0).size)
        assertEquals(0, decks.renderBlock(-100).size)
        val capped = decks.renderBlock(Int.MAX_VALUE)
        assertTrue(capped.size <= SAMPLE_RATE * 60 * 2)
        assertTrue(capped.all { it.isFinite() })
    }

    @Test
    fun slowThreeFourSongDifferentStorm400() {
        val project = Project(name = "Deep328 Waltz", bpm = 66.0)
        project.stepsPerBar = 12
        project.patterns.clear()
        for (p in 0 until 4) {
            val pattern = Pattern("Waltz $p", 24)
            for (midi in listOf(45, 52, 57))
                pattern.channel(InstrumentId.PAD).notes.add(
                    NoteEvent(0.0, 24.0, midi + p, 0.55f))
            for (i in 0 until 6)
                pattern.channel(InstrumentId.PLUCK).notes.add(
                    NoteEvent(i * 4.0, 3.0, 69 + (i + p) % 5, 0.7f))
            pattern.channel(InstrumentId.KICK).notes.add(
                NoteEvent(0.0, 1.0, 36, 0.8f))
            project.patterns.add(pattern)
        }
        ChannelRows.normalizeRows(project)
        for (bar in 0 until 24 step 2) project.blocks.add(Block(bar / 2 % 4, bar))
        VocalGridRows.ensureDefaultRows(project)
        val audio = mutableMapOf("take.wav" to mono(12.0, 294.0))
        for (i in 0 until 6) {
            val track = project.vocalTracks[i % project.vocalTracks.size]
            val clip = VocalClip("take.wav", 0, track.preset, 0.85f,
                track.params.copy(), trackId = track.id,
                durationSteps = 24.0, trimStartSec = 0.0, trimEndSec = 6.0)
            VocalGridRows.setBlockStartStep(project, clip, i * 48.0)
            project.vocalClips.add(clip)
        }
        val decks = DjDecks()
        decks.deckA.load("waltz", DjSourceKind.SONG,
            Engine.renderProject(project, audio), project.bpm)
        decks.deckB.loadMono("take", DjSourceKind.VOCAL, audio["take.wav"]!!)
        decks.deckA.play(); decks.deckB.play()
        val random = Random(31337)
        val undo = mutableListOf(ProjectIO.save(project))
        var landed = 0
        repeat(400) { i ->
            when (random.nextInt(10)) {
                0 -> {
                    val pattern = project.patterns[
                        random.nextInt(project.patterns.size)]
                    val sel = GridSelection(
                        random.nextInt(4), random.nextInt(4) + 3,
                        random.nextInt(12), random.nextInt(12) + 11)
                    val clip = GridClipboard.copy(project, pattern, sel)
                    if (GridClipboard.paste(project, pattern, clip,
                            random.nextInt(4),
                            random.nextInt(24)).problem == null) landed++
                }
                1 -> {
                    val idx = ChannelRows.addRow(project,
                        InstrumentId.values()[
                            random.nextInt(InstrumentId.values().size)])
                    if (random.nextBoolean())
                        ChannelRows.removeRow(project, idx)
                    landed++
                }
                2 -> {
                    val row = project.vocalTracks[
                        random.nextInt(project.vocalTracks.size)]
                    val preset = VoicePitcher.presets[
                        random.nextInt(VoicePitcher.presets.size)]
                    if (row.effectStack.size < 3 &&
                        VocalStack.addLayer(row.effectStack, "W", preset,
                            VocalChain.paramsFor(preset))) landed++
                    else if (row.effectStack.isNotEmpty()) {
                        VocalStack.setBypass(row.effectStack, 0,
                            random.nextBoolean()); landed++
                    }
                }
                3 -> {
                    val deck = decks.deck(random.nextInt(2))
                    when (random.nextInt(5)) {
                        0 -> deck.seekSeconds(random.nextDouble(0.0, 30.0))
                        1 -> deck.setCueAt(random.nextDouble(0.0, 30.0))
                        2 -> deck.hotCue(random.nextInt(4))
                        3 -> deck.nudge(random.nextDouble(-0.1, 0.1))
                        else -> deck.clearHotCue(random.nextInt(4))
                    }
                    landed++
                }
                4 -> {
                    if (project.vocalClips.isNotEmpty()) {
                        val clip = project.vocalClips[
                            random.nextInt(project.vocalClips.size)]
                        val r = VocalClipEdit.setFades(project, clip,
                            random.nextDouble(0.0, 2.0),
                            random.nextDouble(0.0, 2.0))
                        if (r.ok) landed++
                        VocalClipEdit.setClipVolume(project, clip,
                            random.nextFloat() * 1.5f)
                    }
                }
                5 -> {
                    undo.add(ProjectIO.save(project))
                    if (undo.size > 6) undo.removeAt(0)
                    landed++
                }
                6 -> {
                    if (undo.size > 1) {
                        val snap = undo[random.nextInt(undo.size)]
                        if (GridClipboard.restore(project, snap)) landed++
                    }
                }
                7 -> {
                    project.bpm = 50.0 + random.nextInt(60)
                    project.masterVolume = random.nextFloat()
                    landed++
                }
                8 -> {
                    val block = decks.renderBlock(8192)
                    assertTrue(block.all { it.isFinite() })
                    landed++
                }
                else -> {
                    val pattern = project.patterns[
                        random.nextInt(project.patterns.size)]
                    val channel = pattern.channels[
                        random.nextInt(pattern.channels.size)]
                    channel.reverbSend = random.nextFloat()
                    channel.delaySend = random.nextFloat()
                    channel.chorusSend = random.nextFloat()
                    channel.eqLow = random.nextFloat() * 2 - 1
                    channel.eqHigh = random.nextFloat() * 2 - 1
                    landed++
                }
            }
            if (i % 100 == 99) {
                val json = ProjectIO.save(project)
                assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
                assertTrue(Renderer.renderRange(project, 0.0,
                    SAMPLE_RATE, audio).all { it.isFinite() })
            }
        }
        assertTrue("waltz storm landed $landed", landed > 250)
        decks.stopAll()
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        val full = Engine.renderProject(project, audio)
        assertTrue(full.all { it.isFinite() && abs(it) <= 1.001f })
        assertTrue(Engine.renderVocalStem(project, audio)
            .all { it.isFinite() })
        assertTrue(Engine.renderMusicStem(project, audio)
            .all { it.isFinite() })
    }
}
