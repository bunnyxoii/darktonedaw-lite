package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

/**
 * Deep test round 1 for 3.28 (Bunny Dec 19 loop order), adapted
 * for 3.30 (DJ Decks removed from the free edition): whole-mix
 * capture + WAV round trip, render/export isolation byte-identical,
 * plus a dense full song with clip-edit/match/pitcher/layers/
 * touch-select edge cases, save/load exact, export/stems, undo
 * snapshots, and a 500-op combined random edit storm.
 */
class Deep328Round1Test {

    private fun stereo(seconds: Double, hz: Double = 220.0, amp: Double = 0.5): FloatArray {
        val frames = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(frames * 2) { i ->
            (sin(2 * PI * hz * (i / 2).toDouble() / SAMPLE_RATE) * amp).toFloat()
        }
    }

    private fun mono(seconds: Double, hz: Double = 262.0, amp: Double = 0.4) =
        FloatArray((seconds * SAMPLE_RATE).toInt()) { i ->
            (sin(2 * PI * hz * i / SAMPLE_RATE) * amp +
                sin(2 * PI * hz * 2 * i / SAMPLE_RATE) * amp * 0.4).toFloat()
        }

    private fun good(audio: FloatArray, what: String, nonSilent: Boolean = true) {
        assertTrue("$what empty", audio.isNotEmpty())
        assertTrue("$what finite", audio.all { it.isFinite() })
        assertTrue("$what peak ${peakOf(audio)}", peakOf(audio) <= 1.001f)
        if (nonSilent) assertTrue("$what rms ${rmsOf(audio)}", rmsOf(audio) > 0.003)
    }

    // ---------- Whole-mix capture ----------

    @Test
    fun wholeMixCaptureAndWavRoundTrip() {
        val (project, audio) = buildSong()
        val rendered = Engine.renderProject(project, audio)
        good(rendered, "song render for whole-mix capture")
        val capture = MixCapture(SAMPLE_RATE)
        capture.start()
        // Capture only taps while the project is playing.
        assertTrue(capture.accepts(projectPlaying = true))
        assertFalse(capture.accepts(projectPlaying = false))
        var at = 0
        repeat(60) {
            val block = FloatArray(4096 * 2) { j ->
                rendered[(at + j) % rendered.size]
            }
            at += block.size
            if (capture.accepts(projectPlaying = true)) {
                capture.addBlock(ShortArray(block.size) { j ->
                    (block[j].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                })
            }
        }
        assertTrue(capture.capturing)
        assertEquals(60 * 4096, capture.frames)
        val mix = capture.stopToStereoFloat()
        assertEquals(60 * 4096 * 2, mix.size)
        good(mix, "recorded whole mix")
        val wav = WavIO.write(mix)
        val back = WavIO.readFull(wav)
        assertEquals(mix.size, back.samples.size)
        assertTrue(back.samples.all { it.isFinite() })
        assertTrue(rmsOf(back.samples) > 0.01)
        // Empty capture stops clean; capture cap honoured.
        val tiny = MixCapture(SAMPLE_RATE, maxFrames = 1000)
        tiny.start()
        tiny.addBlock(ShortArray(4000) { 1000 })
        assertFalse(tiny.capturing)
        assertEquals(2000, tiny.stopToStereoFloat().size)
        assertEquals(0, MixCapture().stopToStereoFloat().size)
    }


    // ---------- Full song + every function, edge storm ----------

    private fun buildSong(): Pair<Project, MutableMap<String, FloatArray>> {
        val project = Project(name = "Deep328 A", bpm = 145.0)
        project.patterns.clear()
        val loops = Loops.library()
        for (i in 0 until 4) project.patterns.add(loops[i].copy("P$i"))
        val chorus = Pattern("Chorus", 32)
        for (s in 0 until 32 step 4)
            chorus.channel(InstrumentId.KICK).notes.add(NoteEvent(s.toDouble(), 1.0, 36, 1f))
        for (s in 0 until 32 step 2)
            chorus.channel(InstrumentId.BASS).notes.add(
                NoteEvent(s.toDouble(), 1.5, if (s % 16 == 14) 41 else 38, 0.9f))
        for (midi in listOf(50, 53, 57, 62))
            chorus.channel(InstrumentId.PAD).notes.add(NoteEvent(0.0, 32.0, midi, 0.6f))
        for (s in listOf(0, 3, 6, 10, 14, 20, 26))
            chorus.channel(InstrumentId.LEAD).notes.add(
                NoteEvent(s.toDouble(), 2.0, 69 + (s % 5), 0.8f))
        project.patterns.add(chorus)
        ChannelRows.normalizeRows(project)
        for (bar in 0 until 32 step 2)
            project.blocks.add(Block(bar / 2 % 5, bar))
        VocalGridRows.ensureDefaultRows(project)
        repeat(2) { VocalGridRows.addVocalRow(project) }
        val audio = mutableMapOf(
            "take.wav" to mono(16.0, 220.0), "harm.wav" to mono(16.0, 330.0),
            "scream.wav" to mono(8.0, 180.0), "loop.wav" to mono(4.0, 110.0))
        fun addVoice(row: Int, start: Double, dur: Double, file: String,
            trimEnd: Double): VocalClip {
            val track = project.vocalTracks[row]
            val clip = VocalClip(file, 0, track.preset, 0.85f,
                track.params.copy(), trackId = track.id,
                durationSteps = dur, trimStartSec = 0.0, trimEndSec = trimEnd)
            VocalGridRows.setBlockStartStep(project, clip, start)
            project.vocalClips.add(clip)
            return clip
        }
        addVoice(0, 0.0, 64.0, "take.wav", 8.0)
        addVoice(1, 64.0, 64.0, "harm.wav", 8.0)
        addVoice(2, 128.0, 32.0, "scream.wav", 4.0)
        addVoice(0, 192.0, 64.0, "take.wav", 8.0)
        addVoice(3, 256.0, 64.0, "harm.wav", 8.0)
        project.audioClips.add(AudioClip("loop.wav", "Loop", startBar = 8,
            trimEndSec = 2.0, loopCount = 4, volume = 0.5f, durationSec = 4.0,
            fadeInSec = 0.2, fadeOutSec = 0.2))
        project.swing = 0.12f; project.humanize = 0.08f
        project.masterPreset = "Club Loud"; project.masterVolume = 0.85f
        project.sections.addAll(listOf(SectionLabel(0, "Intro"),
            SectionLabel(8, "Verse"), SectionLabel(16, "Chorus")))
        val kickIdx = chorus.channels.indexOfFirst { it.instrument == InstrumentId.KICK }
        project.automation.add(AutomationLane(kickIdx, "volume",
            mutableListOf(AutoPoint(0.0, 0.6f), AutoPoint(128.0, 1.0f),
                AutoPoint(256.0, 0.7f))))
        return project to audio
    }

    @Test
    fun fullSongRenderExportCaptureByteIdentical() {
        val (project, audio) = buildSong()
        val audioBefore = audio.mapValues { it.value.copyOf() }
        val before = ProjectIO.save(project)
        // Rendering, exporting and capturing must never change
        // the project or the source audio.
        val rendered = Engine.renderProject(project, audio)
        good(rendered, "full song render")
        good(Engine.renderMusicStem(project, audio), "music stem")
        good(Engine.renderVocalStem(project, audio), "vocal stem")
        val wavBack = WavIO.readFull(WavIO.write(rendered))
        assertEquals(rendered.size, wavBack.samples.size)
        val midi = MidiExport.exportSong(project)
        assertTrue(MidiImport.parse(midi).tracks.isNotEmpty())
        val capture = MixCapture(SAMPLE_RATE)
        capture.start()
        var at = 0
        repeat(50) {
            val block = FloatArray(4096 * 2) { j ->
                rendered[(at + j) % rendered.size]
            }
            at += block.size
            capture.addBlock(ShortArray(block.size) { j ->
                (block[j].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
            })
        }
        good(capture.stopToStereoFloat(), "captured whole mix")
        assertEquals("project byte-identical after render/export/capture",
            before, ProjectIO.save(project))
        assertEquals(before, ProjectIO.save(ProjectIO.load(before)))
        for ((name, samples) in audio)
            assertArrayEquals("$name untouched", audioBefore[name], samples, 0f)
    }


    @Test
    fun clipEditEdgeStormRefusalsChangeNothing() {
        val (project, audio) = buildSong()
        val clip = project.vocalClips[0]
        val dur = VocalClipEdit.durationSteps(project, clip, 16.0)
        assertTrue(dur > 0)
        fun unchanged(what: String, block: () -> VocalClipEdit.Result) {
            val snap = ProjectIO.save(project)
            val result = block()
            assertFalse("$what should refuse: ${result.problem}", result.ok)
            assertEquals("$what changed nothing", snap, ProjectIO.save(project))
        }
        unchanged("copy reversed") {
            VocalClipEdit.copyPart(project, clip, 20.0, 10.0, 16.0) }
        unchanged("copy NaN") {
            VocalClipEdit.copyPart(project, clip, Double.NaN, 10.0, 16.0) }
        unchanged("copy past end") {
            VocalClipEdit.copyPart(project, clip, dur + 10, dur + 20, 16.0) }
        unchanged("copy empty") {
            VocalClipEdit.copyPart(project, clip, 5.0, 5.0, 16.0) }
        unchanged("delete reversed") {
            VocalClipEdit.deletePart(project, clip, 30.0, 10.0, true, 16.0) }
        unchanged("split at start") {
            VocalClipEdit.splitAtStep(project, clip,
                VocalClipEdit.startStep(project, clip), 16.0) }
        unchanged("split NaN") {
            VocalClipEdit.splitAtStep(project, clip, Double.NaN, 16.0) }
        unchanged("split huge") {
            VocalClipEdit.splitAtStep(project, clip, 1e12, 16.0) }
        unchanged("trim NaN") {
            VocalClipEdit.trimClipSteps(project, clip, Double.NaN, 0.0, 16.0) }
        unchanged("trim all") {
            VocalClipEdit.trimClipSteps(project, clip, dur, 0.0, 16.0) }
        unchanged("trim huge cancel") {
            VocalClipEdit.trimClipSteps(project, clip, 1e9, -1e9, 16.0) }
        unchanged("fades negative") {
            VocalClipEdit.setFades(project, clip, -1.0, 0.0) }
        unchanged("fades NaN") {
            VocalClipEdit.setFades(project, clip, Double.NaN, 0.0) }
        unchanged("volume NaN") {
            VocalClipEdit.setClipVolume(project, clip, Float.NaN) }
        // Paste past the end of the song (inside grid) works; past
        // the grid refuses and changes nothing.
        val part = VocalClipEdit.copyPart(project, clip, 0.0, 16.0, 16.0)
        assertTrue(part.ok)
        val rowId = project.vocalTracks[1].id
        for (mode in VocalClipEdit.PasteMode.values()) {
            val pasted = VocalClipEdit.pastePart(project, part.clip!!,
                rowId, 400.0, mode)
            assertTrue("paste past end $mode: ${pasted.problem}", pasted.ok)
        }
        unchanged("paste past grid") {
            VocalClipEdit.pastePart(project, part.clip!!, rowId,
                GridLength.MAX_STEPS.toDouble() + 100,
                VocalClipEdit.PasteMode.OVERLAY) }
        unchanged("paste NaN square") {
            VocalClipEdit.pastePart(project, part.clip!!, rowId,
                Double.NaN, VocalClipEdit.PasteMode.INSERT) }
        unchanged("paste missing row") {
            VocalClipEdit.pastePart(project, part.clip!!, 99999, 0.0,
                VocalClipEdit.PasteMode.OVERLAY) }
        // Delete all of a clip, both gap modes; delete everything.
        val victim = project.vocalClips.first()
        val vDur = VocalClipEdit.durationSteps(project, victim, 16.0)
        assertTrue(VocalClipEdit.deletePart(project, victim, 0.0,
            vDur + 100, true, 16.0).ok)
        assertFalse(victim in project.vocalClips)
        // Fades/volume clamps, fadeGain edges incl NaN duration.
        assertTrue(VocalClipEdit.setFades(project,
            project.vocalClips.first(), 1e9, 1e9).ok)
        assertTrue(project.vocalClips.first().fadeInSec <= 30.0)
        assertTrue(VocalClipEdit.setClipVolume(project,
            project.vocalClips.first(), 99f).ok)
        assertTrue(project.vocalClips.first().volume <= 1.5f)
        for (gain in listOf(
            VocalClipEdit.fadeGain(0.0, 4.0, 1.0, 1.0),
            VocalClipEdit.fadeGain(2.0, 4.0, 1.0, 1.0),
            VocalClipEdit.fadeGain(Double.NaN, 4.0, 1.0, 1.0),
            VocalClipEdit.fadeGain(1.0, Double.NaN, 1.0, 1.0),
            VocalClipEdit.fadeGain(1.0, 4.0, Double.NaN, Double.NaN),
            VocalClipEdit.fadeGain(-5.0, 4.0, 1.0, 1.0),
            VocalClipEdit.fadeGain(99.0, 4.0, 1.0, 1.0),
            VocalClipEdit.fadeGain(1.0, 0.0, 1.0, 1.0),
            VocalClipEdit.fadeGain(1.0, -4.0, 1.0, 1.0))) {
            assertTrue("fadeGain finite $gain", gain.isFinite())
            assertTrue("fadeGain in range $gain", gain in 0f..1f)
        }
        // Song still renders + saves exact after all that.
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        good(Engine.renderProject(project, audio), "after clip storm")
    }

    @Test
    fun matchPitcherLayersBakeEdgeCases() {
        val (project, audio) = buildSong()
        // Vocal Music Match on every row, twice (idempotent-ish),
        // plus a song with no music at all.
        for (row in project.vocalTracks) {
            val first = VocalMusicMatch.apply(project, row, row.preset, row.params)
            assertTrue(first.reason, first.applied)
            val second = VocalMusicMatch.apply(project, row, row.preset, row.params)
            assertTrue(second.reason, second.applied)
            assertTrue(row.params.pitchShift.isFinite())
        }
        val empty = Project(name = "Empty", bpm = 120.0)
        VocalGridRows.ensureDefaultRows(empty)
        val emptyMatch = VocalMusicMatch.apply(empty, empty.vocalTracks[0],
            empty.vocalTracks[0].preset, empty.vocalTracks[0].params)
        assertTrue("empty song match still applies sensibly", emptyMatch.applied)
        // Voice Pitcher: every preset as a layer, reorder, bypass,
        // bake, remove; NaN/huge params baked stay finite.
        val row = project.vocalTracks[0]
        row.effectStack.clear() // match layers baked away first
        for (preset in VoicePitcher.presets) {
            assertTrue(VoicePitcher.isVoicePitcher(preset))
            assertTrue(VocalStack.addLayer(row.effectStack,
                VoicePitcher.shortName(preset), preset,
                VocalChain.paramsFor(preset)))
        }
        assertTrue(row.effectStack.size >= VoicePitcher.presets.size)
        VocalStack.moveLayer(row.effectStack, 0, row.effectStack.size - 1)
        VocalStack.setBypass(row.effectStack, 0, true)
        val baked = VocalStack.mixDown(
            VocalStack.bake(mono(2.0, 220.0), row.effectStack, project.bpm))
        assertTrue(baked.all { it.isFinite() })
        assertTrue(rmsOf(baked) > 0.001)
        while (row.effectStack.isNotEmpty())
            VocalStack.removeLayer(row.effectStack, 0)
        // NaN params into bake + render.
        val nanParams = VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE)
        nanParams.pitchShift = Double.NaN
        nanParams.formantShift = Double.POSITIVE_INFINITY
        nanParams.breathiness = Float.NaN
        nanParams.pitcherMix = Float.NaN
        nanParams.grit = Float.NaN
        val nanLayer = VocalEffectLayer("nan",
            VocalPreset.VOICE_PITCHER_FEMININE, nanParams)
        val nanBaked = VocalStack.mixDown(VocalStack.bake(
            mono(1.0, 220.0), mutableListOf(nanLayer), 145.0))
        assertTrue("NaN params bake finite", nanBaked.all { it.isFinite() })
        // Empty / silent bake.
        assertTrue(VocalStack.bake(FloatArray(0), row.effectStack, 120.0)
            .all { it.isFinite() })
        val silentBake = VocalStack.mixDown(VocalStack.bake(
            FloatArray(SAMPLE_RATE), row.effectStack, 120.0))
        assertTrue(silentBake.all { it.isFinite() })
        good(Engine.renderProject(project, audio), "after pitcher/layers")
    }

    @Test
    fun touchSelectEdgeCases() {
        assertEquals(TouchSelect.Route.SELECT, TouchSelect.route(true, 1))
        assertEquals(TouchSelect.Route.TWO_FINGER_PAN, TouchSelect.route(true, 2))
        assertEquals(TouchSelect.Route.NORMAL, TouchSelect.route(false, 1))
        assertEquals(TouchSelect.Route.TWO_FINGER_PAN, TouchSelect.route(false, 3))
        // Manual numbers: reversed, huge, junk, empty, zero/negative.
        val reversed = TouchSelect.manualBySquares("16", "1", "4", "1", 20, 128)
        assertTrue(reversed.selection != null || reversed.problem != null)
        if (reversed.selection != null) {
            val s = reversed.selection!!
            assertTrue(s.firstStep <= s.lastStep && s.firstRow <= s.lastRow)
        }
        for (bad in listOf(
            TouchSelect.manualBySquares("999999999999", "16", "1", "4", 20, 128),
            TouchSelect.manualBySquares("-5", "16", "1", "4", 20, 128),
            TouchSelect.manualBySquares("0", "0", "0", "0", 20, 128),
            TouchSelect.manualBySquares("", "", "", "", 20, 128),
            TouchSelect.manualBySquares("1.5", "16", "1", "4", 20, 128),
            TouchSelect.manualByBars("99", "1", "", "", 20, 128, 16),
            TouchSelect.manualByBars("a", "b", "c", "d", 20, 128, 16))) {
            assertTrue("manual selection or plain problem",
                bad.selection != null || !bad.problem.isNullOrBlank())
            bad.selection?.let { s ->
                assertTrue(s.firstStep in 0..128 && s.lastStep in 0..128)
                assertTrue(s.firstRow in 0..20 && s.lastRow in 0..20)
            }
        }
        assertNull(TouchSelect.parseNumber("abc"))
        assertNull(TouchSelect.parseNumber(""))
        assertNull(TouchSelect.parseNumber("99999999999999999999"))
        // Cell clamping far outside, NaN coords.
        for ((x, y) in listOf(-1e6f to -1e6f, 1e6f to 1e6f,
            Float.NaN to 10f, 10f to Float.NaN)) {
            val cell = TouchSelect.cellClamped(x, y, 60f, 44f, 128, 20)
            if (cell != null) {
                // cellClamped returns (row, step).
                assertTrue(cell.first in 0 until 20)
                assertTrue(cell.second in 0 until 128)
            }
        }
        // Edge scroll + pan + clampScroll extremes.
        assertTrue(TouchSelect.clampScroll(-100, 50) >= 0)
        assertTrue(TouchSelect.clampScroll(100, 50) <= 50)
        assertTrue(TouchSelect.clampScroll(10, -5) >= 0)
    }

    @Test
    fun denseSongSaveLoadExportStemsUndo() {
        val (project, audio) = buildSong()
        // Held tones, tools, macros on top.
        val chorus = project.patterns[4]
        for (note in chorus.channel(InstrumentId.PAD).notes)
            HeldTone.makeHeld(note, 32.0)
        HeldTonePresets.byName("Falling Doom")?.applyTo(
            chorus.channel(InstrumentId.PAD).notes.first())
        for (macro in DarkTools.MACROS)
            macro.apply(chorus.channel(InstrumentId.BASS))
        StudioTools.applyGroove(chorus, 0.2f, 0.2f, seed = 3)
        // Undo snapshots (the app's mechanism: JSON stack).
        val undo = mutableListOf<String>()
        undo.add(ProjectIO.save(project))
        val clip = project.vocalClips[0]
        VocalClipEdit.splitAtStep(project, clip, 32.0, 16.0)
        undo.add(ProjectIO.save(project))
        project.bpm = 90.0
        project.blocks.clear()
        assertTrue(GridClipboard.restore(project, undo[1]))
        assertEquals(undo[1], ProjectIO.save(project))
        assertTrue(GridClipboard.restore(project, undo[0]))
        assertEquals(undo[0], ProjectIO.save(project))
        assertFalse(GridClipboard.restore(project, "not json at all {{{"))
        assertEquals(undo[0], ProjectIO.save(project))
        // Save/load exact twice; corrupt loads refused or repaired
        // without crashing the caller path (load throws plainly).
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        assertEquals(json, ProjectIO.save(ProjectIO.load(
            ProjectIO.save(ProjectIO.load(json)))))
        // Export + every stem finite non-silent (where content is).
        val full = Engine.renderProject(project, audio)
        good(full, "dense full export")
        good(Engine.renderMusicStem(project, audio), "music stem")
        good(Engine.renderVocalStem(project, audio), "vocal stem")
        for (row in project.vocalTracks) {
            val stem = Engine.renderVocalTrackStem(project, row.id, audio)
            assertTrue(stem.all { it.isFinite() })
        }
        good(Engine.renderStem(project, InstrumentId.KICK, audio), "kick stem")
        good(Engine.renderStem(project, InstrumentId.BASS, audio), "bass stem")
        val clipStem = Engine.renderClipStem(project, audio)
        assertTrue(clipStem.all { it.isFinite() })
        val wav = WavIO.write(full)
        assertEquals(full.size, WavIO.readFull(wav).samples.size)
        val midi = MidiExport.exportSong(project)
        assertEquals("MThd", String(midi, 0, 4, Charsets.US_ASCII))
        assertTrue(MidiImport.parse(midi).tracks.isNotEmpty())
        // Empty project export: finite, no crash.
        val empty = Project(name = "Empty", bpm = 120.0)
        val emptyRender = Engine.renderProject(empty, emptyMap())
        assertTrue(emptyRender.all { it.isFinite() })
        // Delete everything, then render/save.
        project.vocalClips.clear(); project.audioClips.clear()
        project.blocks.clear()
        for (pattern in project.patterns)
            for (channel in pattern.channels) channel.notes.clear()
        val gutted = Engine.renderProject(project, audio)
        assertTrue(gutted.all { it.isFinite() })
        val guttedJson = ProjectIO.save(project)
        assertEquals(guttedJson, ProjectIO.save(ProjectIO.load(guttedJson)))
    }

    @Test
    fun combinedRandomStorm500Ops() {
        val (project, audio) = buildSong()
        val random = Random(20261219)
        var landed = 0
        repeat(500) { i ->
            when (random.nextInt(12)) {
                0 -> {
                    val pattern = project.patterns[
                        random.nextInt(project.patterns.size)]
                    val channel = pattern.channels[
                        random.nextInt(pattern.channels.size)]
                    if (random.nextBoolean()) channel.notes.add(NoteEvent(
                        random.nextInt(32).toDouble(), 1.0,
                        30 + random.nextInt(60), random.nextFloat()))
                    else if (channel.notes.isNotEmpty())
                        channel.notes.removeAt(
                            random.nextInt(channel.notes.size))
                    landed++
                }
                1 -> if (project.vocalClips.isNotEmpty()) {
                    val clip = project.vocalClips[
                        random.nextInt(project.vocalClips.size)]
                    val dur = VocalClipEdit.durationSteps(project, clip, 16.0)
                    val a = random.nextDouble(0.0, maxOf(1.0, dur))
                    val r = when (random.nextInt(4)) {
                        0 -> VocalClipEdit.splitAtStep(project, clip,
                            VocalClipEdit.startStep(project, clip) + a, 16.0)
                        1 -> VocalClipEdit.deletePart(project, clip, a,
                            a + random.nextDouble(0.5, 16.0),
                            random.nextBoolean(), 16.0)
                        2 -> {
                            val part = VocalClipEdit.copyPart(project, clip,
                                a, a + random.nextDouble(0.5, 16.0), 16.0)
                            if (part.ok) VocalClipEdit.pastePart(project,
                                part.clip!!,
                                project.vocalTracks[random.nextInt(
                                    project.vocalTracks.size)].id,
                                (random.nextInt(40) * 16).toDouble(),
                                VocalClipEdit.PasteMode.values()[
                                    random.nextInt(3)])
                            else part
                        }
                        else -> VocalClipEdit.trimClipSteps(project, clip,
                            random.nextDouble(-2.0, 4.0),
                            random.nextDouble(-2.0, 4.0), 16.0)
                    }
                    if (r.ok) landed++
                }
                2 -> {
                    val row = project.vocalTracks[
                        random.nextInt(project.vocalTracks.size)]
                    if (VocalMusicMatch.apply(project, row, row.preset,
                            row.params).applied) landed++
                }
                3 -> {
                    val row = project.vocalTracks[
                        random.nextInt(project.vocalTracks.size)]
                    if (random.nextBoolean() && row.effectStack.size < 4) {
                        val preset = VoicePitcher.presets[
                            random.nextInt(VoicePitcher.presets.size)]
                        if (VocalStack.addLayer(row.effectStack, "L",
                                preset, VocalChain.paramsFor(preset))) landed++
                    } else if (row.effectStack.isNotEmpty()) {
                        VocalStack.removeLayer(row.effectStack,
                            random.nextInt(row.effectStack.size)); landed++
                    }
                }
                4 -> {
                    // Section loop on/off + render a window inside it.
                    if (random.nextBoolean()) {
                        project.loopRegionOn = true
                        project.loopRegionStartStep = random.nextInt(64)
                        project.loopRegionEndStep =
                            project.loopRegionStartStep + 16 + random.nextInt(64)
                    } else {
                        project.loopRegionOn = false
                    }
                    val window = Renderer.renderRange(project, 0.0,
                        SAMPLE_RATE, audio)
                    assertTrue(window.all { it.isFinite() })
                    landed++
                }
                5 -> {
                    val channel = project.patterns[
                        random.nextInt(project.patterns.size)].channels[
                        random.nextInt(8)]
                    channel.eqLow = random.nextFloat() * 2 - 1
                    channel.eqMid = random.nextFloat() * 2 - 1
                    channel.eqHigh = random.nextFloat() * 2 - 1
                    channel.cutoff = random.nextFloat()
                    channel.volume = random.nextFloat() * 1.2f
                    channel.pan = random.nextFloat() * 2 - 1
                    landed++
                }
                6 -> {
                    val pattern = project.patterns[
                        random.nextInt(project.patterns.size)]
                    GridClipboard.duplicate(project, pattern,
                        GridSelection(0, 3, 0, 7))
                    landed++
                }
                7 -> {
                    project.bpm = 60.0 + random.nextInt(140)
                    project.swing = random.nextFloat() * 0.4f
                    landed++
                }
                8 -> {
                    val pattern = project.patterns[
                        random.nextInt(project.patterns.size)]
                    StudioTools.applyGroove(pattern, 0.1f, 0.1f, seed = i)
                    landed++
                }
                9 -> {
                    val channel = project.patterns[
                        random.nextInt(project.patterns.size)].channels[
                        random.nextInt(8)]
                    channel.volume = random.nextFloat() * 1.2f
                    channel.pan = random.nextFloat() * 2 - 1
                    channel.cutoff = random.nextFloat()
                    channel.mute = random.nextInt(12) == 0
                    landed++
                }
                10 -> {
                    val json = ProjectIO.save(project)
                    assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
                    landed++
                }
                else -> {
                    val block = Renderer.renderRange(project, 0.0,
                        4096, audio)
                    assertTrue(block.all { it.isFinite() })
                    landed++
                }
            }
            while (project.vocalClips.size > 80)
                project.vocalClips.removeAt(
                    random.nextInt(project.vocalClips.size))
            for (p in project.patterns) for (ch in p.channels)
                while (ch.notes.size > 160) ch.notes.removeAt(0)
            if (i % 100 == 99) {
                val json = ProjectIO.save(project)
                assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
                val window = Renderer.renderRange(project, 0.0,
                    SAMPLE_RATE * 2, audio)
                assertTrue("storm window $i finite",
                    window.all { it.isFinite() && abs(it) <= 1.001f })
            }
        }
        assertTrue("storm ops landed $landed", landed > 300)
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        val full = Engine.renderProject(project, audio)
        assertTrue(full.all { it.isFinite() && abs(it) <= 1.001f })
    }
}
