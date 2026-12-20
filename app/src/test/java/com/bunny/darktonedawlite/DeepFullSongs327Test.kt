package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

/**
 * Deep full-song tests (Bunny Dec 19: test every function deeply,
 * full songs built and edited, lots going on at once). Three
 * songs built from scratch combining: grid rows/patterns/blocks,
 * synth shaping + loaded sample row + audio clip, Held Tone,
 * groove/fill/roll/chord/arp/velocity tools, overdub, beatbox,
 * grid clipboard + drag + touch-select logic, vocals on several
 * rows (chop/paste/match/pitcher/layers/bake), Section Loop,
 * automation/sections/swing/master settings, save/load folders,
 * export + stems + MIDI, undo/redo, then heavy combined editing.
 */
class DeepFullSongs327Test {

    private fun voice(seconds: Int, base: Double = 220.0) = FloatArray(seconds * SAMPLE_RATE) { i ->
        val t = i.toDouble() / SAMPLE_RATE
        val hz = base * (1.0 + 0.25 * (t.toInt() % 4))
        (sin(2 * PI * hz * t) * 0.4 + sin(2 * PI * hz * 2 * t) * 0.15).toFloat()
    }

    private fun good(audio: FloatArray, what: String) {
        assertTrue("$what empty", audio.isNotEmpty())
        assertTrue("$what finite", audio.all { it.isFinite() })
        assertTrue("$what peak ${peakOf(audio)}", peakOf(audio) <= 1.001f)
        assertTrue("$what rms ${rmsOf(audio)}", rmsOf(audio) > 0.003)
    }

    private fun addVoice(p: Project, row: Int, start: Double, dur: Double,
        file: String = "take.wav", trimEnd: Double = 8.0): VocalClip {
        val track = p.vocalTracks[row]
        val clip = VocalClip(file, 0, track.preset, 0.85f, track.params.copy(),
            trackId = track.id, durationSteps = dur, trimStartSec = 0.0,
            trimEndSec = trimEnd)
        VocalGridRows.setBlockStartStep(p, clip, start)
        p.vocalClips.add(clip)
        return clip
    }

    // ---------- Song A: industrial, everything at once ----------
    @Test
    fun songAIndustrialEverythingCombined() {
        val undo = mutableListOf<String>()
        val project = Project(name = "Deep A", bpm = 150.0)
        project.patterns.clear()
        // Patterns from the loop library + one hand-built.
        val loops = Loops.library()
        assertTrue(loops.size >= 8)
        project.patterns.add(loops[0].copy("Intro"))
        project.patterns.add(loops[1].copy("Verse"))
        val chorus = Pattern("Chorus", 32)
        for (s in 0 until 32 step 4)
            chorus.channel(InstrumentId.KICK).notes.add(NoteEvent(s.toDouble(), 1.0, 36, 1f))
        for (s in 0 until 32 step 2)
            chorus.channel(InstrumentId.BASS).notes.add(
                NoteEvent(s.toDouble(), 1.5, if (s % 16 == 14) 41 else 38, 0.9f))
        for (midi in listOf(50, 53, 57))
            chorus.channel(InstrumentId.PAD).notes.add(NoteEvent(0.0, 32.0, midi, 0.7f))
        project.patterns.add(chorus)
        ChannelRows.normalizeRows(project)
        project.blocks.addAll(listOf(Block(0, 0), Block(1, 2), Block(2, 4), Block(1, 6)))
        VocalGridRows.ensureDefaultRows(project)

        // Rows: add, duplicate, remove (song-wide).
        val rowsBefore = project.patterns[0].channels.size
        val newRow = ChannelRows.addRow(project, InstrumentId.ANVIL)
        assertEquals(rowsBefore, newRow)
        project.patterns[2].channels[newRow].notes.add(NoteEvent(0.0, 1.0, 60, 0.8f))
        val dupRow = ChannelRows.duplicateRow(project, newRow, project.patterns[2])
        assertTrue(dupRow > newRow)
        assertTrue(ChannelRows.removeRow(project, dupRow))
        assertEquals(rowsBefore + 1, project.patterns[0].channels.size)
        assertTrue(project.patterns.all { it.channels.size == rowsBefore + 1 })

        // Synth shaping on every chorus channel + a loaded-sample row.
        for ((i, ch) in chorus.channels.withIndex()) {
            ch.volume = 0.5f + (i % 5) * 0.1f
            ch.pan = ((i % 3) - 1) * 0.4f
            ch.drive = (i % 4) * 0.2f; ch.cutoff = 0.3f + (i % 6) * 0.1f
            ch.delaySend = (i % 3) * 0.15f; ch.reverbSend = (i % 4) * 0.12f
            ch.chorusSend = (i % 2) * 0.25f
            ch.eqLow = ((i % 3) - 1) * 0.4f; ch.eqMid = 0.1f; ch.eqHigh = -0.2f
            ch.compAmount = (i % 3) * 0.3f
            ch.bus = if (ch.instrument.isDrum) "Drums" else "Music"
        }
        val sampleRow = chorus.channel(InstrumentId.PLUCK)
        sampleRow.sampleFileName = "pluck-sample.wav"
        sampleRow.sampleDisplayName = "My pluck"; sampleRow.sampleRootMidi = 62
        for (s in listOf(0, 6, 12, 22))
            sampleRow.notes.add(NoteEvent(s.toDouble(), 2.0, 62 + (s % 3) * 3, 0.8f))
        val sampleAudio = mapOf("pluck-sample.wav" to voice(1, 440.0))

        // Held Tone with preset bend on the pad, plus a second held.
        val padNote = chorus.channel(InstrumentId.PAD).notes.first()
        HeldTone.makeHeld(padNote, 32.0)
        HeldTonePresets.byName("Falling Doom")!!.applyTo(padNote)
        assertTrue(padNote.held)
        assertTrue(HeldTone.endPitch(padNote) < padNote.midi)
        val lead = chorus.channel(InstrumentId.LEAD)
        val heldLead = HeldTone.newFor(lead, 0.0)
        heldLead.midi = 74; lead.notes.add(heldLead)

        // Studio tools on the verse: groove, fill, roll, chord, arp, velocity.
        val verse = project.patterns[1]
        assertTrue(StudioTools.applyGroove(verse, 0.25f, 0.3f, seed = 7) >= 0)
        val snareIdx = verse.channels.indexOfFirst { it.instrument == InstrumentId.SNARE }
        assertTrue(StudioTools.addFill(verse, snareIdx, 2) > 0)
        val kickIdx = verse.channels.indexOfFirst { it.instrument == InstrumentId.KICK }
        if (verse.channels[kickIdx].notes.isNotEmpty())
            assertTrue(StudioTools.makeRoll(verse, kickIdx,
                floor(verse.channels[kickIdx].notes.first().startStep).toInt(), 4) in 0..8)
        val padIdx = verse.channels.indexOfFirst { it.instrument == InstrumentId.PAD }
        assertEquals(3, StudioTools.chordStamp(verse, padIdx, 16, 50,
            StudioTools.CHORDS["Minor (dark)"]!!))
        val pluckIdx = verse.channels.indexOfFirst { it.instrument == InstrumentId.PLUCK }
        assertTrue(StudioTools.arpeggiate(verse, pluckIdx, listOf(62, 65, 69),
            "Up-Down", 2.0, 2) > 0)
        assertTrue(StudioTools.velocityPaint(verse, kickIdx, 0, 31, 0.4f, 1.0f) >= 0)
        for (macro in DarkTools.MACROS) macro.apply(chorus.channel(InstrumentId.BASS))

        // Overdub two passes, undo one.
        val pass1 = Overdub.beginPass(project, "live bass")
        Overdub.recordNote(chorus, chorus.channels.indexOfFirst {
            it.instrument == InstrumentId.BASS }, 38, 0.9f, 1.1, 1.0, pass1,
            QuantizeStrength.FULL)
        val pass2 = Overdub.beginPass(project, "live lead")
        Overdub.recordNote(chorus, chorus.channels.indexOfFirst {
            it.instrument == InstrumentId.LEAD }, 69, 0.8f, 4.2, 1.0, pass2,
            QuantizeStrength.LIGHT)
        assertTrue(Overdub.layerNoteCount(project, pass1) >= 0)
        Overdub.undoLastPass(project)

        // Beatbox hits into the intro pattern.
        val hits = listOf(
            BeatboxHit(0.0, BeatboxKind.KICK, 0.9f, 0.9f, 0.8f, 0.1f, 0.1f, 0.2),
            BeatboxHit(0.4, BeatboxKind.HAT, 0.8f, 0.6f, 0.1f, 0.2f, 0.7f, 0.05),
            BeatboxHit(0.8, BeatboxKind.SNARE, 0.85f, 0.8f, 0.2f, 0.6f, 0.2f, 0.15))
        val notesBeforeBeatbox = project.patterns[0].channels.sumOf { it.notes.size }
        Beatbox.applyToPattern(project, project.patterns[0], hits, bars = 1,
            layerName = "mouth drums")
        assertTrue(project.patterns[0].channels.sumOf { it.notes.size } >= notesBeforeBeatbox)

        // Vocals on 3 rows + audio clip + settings/automation/sections.
        val audio = mutableMapOf("take.wav" to voice(8), "harm.wav" to voice(8, 330.0))
        addVoice(project, 0, 0.0, 64.0)
        addVoice(project, 1, 32.0, 32.0, file = "harm.wav", trimEnd = 4.0)
        addVoice(project, 2, 64.0, 32.0, trimEnd = 4.0)
        project.audioClips.add(AudioClip("loop.wav", "Loop", startBar = 4,
            trimEndSec = 2.0, loopCount = 2, volume = 0.5f, durationSec = 2.0,
            fadeInSec = 0.2, fadeOutSec = 0.2))
        audio["loop.wav"] = voice(2, 110.0)
        project.swing = 0.15f; project.humanize = 0.1f
        project.masterPreset = "Club Loud"; project.masterVolume = 0.85f
        project.exportNormalize = true; project.exportFadeOut = true
        project.sections.addAll(listOf(SectionLabel(0, "Intro"),
            SectionLabel(2, "Verse"), SectionLabel(4, "Chorus")))
        project.automation.add(AutomationLane(kickIdx, "volume",
            mutableListOf(AutoPoint(0.0, 0.6f), AutoPoint(64.0, 1.0f))))
        project.busLevels["Drums"] = 0.9f; project.busLevels["Music"] = 0.8f
        undo.add(ProjectIO.save(project))

        // Grid clipboard: copy chorus music+vocal rectangle, paste later,
        // duplicate, cut/delete, mismatch refused with nothing changed.
        val musicRows = chorus.channels.size
        val sel = GridSelection(0, musicRows, 0, 15) // all music + vocal row 1
        val clip = GridClipboard.copy(project, chorus, sel)
        assertFalse(clip.isEmpty)
        val paste = GridClipboard.paste(project, chorus, clip, 0, 16)
        assertTrue(paste.problem ?: "", paste.notes + paste.blocks > 0)
        val dup = GridClipboard.duplicate(project, chorus,
            GridSelection(0, 2, 0, 7))
        assertTrue(dup.problem == null || dup.notes >= 0)
        val beforeMismatch = ProjectIO.save(project)
        val badPaste = GridClipboard.paste(project, chorus, clip, musicRows, 0)
        assertTrue("mismatch refused", badPaste.problem != null)
        assertEquals(beforeMismatch, ProjectIO.save(project))
        GridClipboard.cut(project, chorus, GridSelection(0, 0, 28, 31))

        // Drag: note to another row, vocal block to another row/square,
        // selection drag copy.
        val dragNote = chorus.channels[kickIdx].notes.firstOrNull()
        if (dragNote != null) {
            val target = GridDrag.noteTarget(project, chorus, snareIdx, 30)
            assertTrue(target.valid)
            GridDrag.dropNote(chorus, kickIdx, dragNote, target, copy = true)
        }
        val vocalClip = project.vocalClips.first()
        val vTarget = GridDrag.vocalTarget(project, chorus, vocalClip, 0,
            musicRows + 1, 96)
        assertTrue(vTarget.valid)
        assertTrue(GridDrag.vocalTargetText(project, vTarget, false).isNotBlank())
        assertNotNull(GridDrag.dropVocal(project, vocalClip, vTarget, copy = true))
        val badTarget = GridDrag.vocalTarget(project, chorus, vocalClip, 0, 0, 0)
        assertFalse(badTarget.valid)
        assertNull(GridDrag.dropVocal(project, vocalClip, badTarget, copy = false))

        // Touch-select logic: routes, edge scroll, manual numbers.
        assertEquals(TouchSelect.Route.SELECT, TouchSelect.route(true, 1))
        assertEquals(TouchSelect.Route.TWO_FINGER_PAN, TouchSelect.route(true, 2))
        assertEquals(TouchSelect.Route.NORMAL, TouchSelect.route(false, 1))
        assertNotNull(TouchSelect.manualBySquares("1", "16", "1", "4",
            musicRows + 3, 128).selection)
        assertNotNull(TouchSelect.manualBySquares("abc", "16", "", "",
            musicRows + 3, 128).problem)
        assertNotNull(TouchSelect.manualByBars("1", "2", "", "",
            musicRows + 3, 128, 16).selection)
        assertNotNull(TouchSelect.cellClamped(120f, 88f, 60f, 44f, 128, musicRows + 3))

        // Vocal edits + match + layers/bake on top of everything.
        val main = project.vocalClips.first { it.trackId == project.vocalTracks[0].id }
        assertTrue(VocalClipEdit.splitAtStep(project, main,
            VocalClipEdit.startStep(project, main) + 16.0, 8.0).ok)
        val row0 = project.vocalTracks[0]
        assertTrue(VocalStack.addLayer(row0.effectStack, "Scream",
            VocalPreset.HELLEKTRO_SCREAM, VocalChain.paramsFor(VocalPreset.HELLEKTRO_SCREAM)))
        val match = VocalMusicMatch.apply(project, row0, row0.preset, row0.params)
        assertTrue(match.reason, match.applied)
        val baked = VocalStack.mixDown(VocalStack.bake(voice(1), row0.effectStack, 150.0))
        assertTrue(baked.all { it.isFinite() } && rmsOf(baked) > 0.001)

        // Section Loop: playback wraps inside the region.
        project.loopRegionOn = true
        project.loopRegionStartStep = 32; project.loopRegionEndStep = 64
        val session = RenderSession(project, audio, audio, sampleAudio)
        session.mode = PlayMode.SONG; session.loopSong = true
        session.seekStep(32.0)
        val block = session.renderBlock(SAMPLE_RATE * 6)
        good(block, "section loop playback")
        assertTrue("playhead wrapped in region: ${session.playheadStep}",
            session.playheadStep >= 32.0 && session.playheadStep < 64.0)
        project.loopRegionOn = false

        // Save/load exact, undo/redo, folders, export/stems/MIDI.
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        assertTrue(GridClipboard.restore(project, undo.last()))
        assertTrue(project.loopRegionOn.not())
        assertTrue(GridClipboard.restore(project, json))
        assertEquals(json, ProjectIO.save(project))

        val folders = SaveLoadFolders()
        for (kind in SaveKind.values()) {
            folders.setChoice(kind, FolderChoice("content://tree/$kind", "My $kind"))
            assertTrue(folders.decide(kind, true).useChosenFolder)
            assertFalse(folders.decide(kind, false).useChosenFolder)
            folders.addRecent(RecentItem(RecentKind.FILE, kind,
                "content://file/$kind", "song-$kind", 1234L))
        }
        val foldersBack = SaveLoadFolders.decode(folders.encode())
        for (kind in SaveKind.values()) {
            assertEquals("My $kind", foldersBack.folderLabel(kind))
            assertEquals(1, foldersBack.recentsFor(kind).size)
        }
        assertTrue(SaveLoadFolders.isSongFile("Deep A.json"))
        assertEquals("take (2).wav",
            SaveLoadFolders.uniqueName(listOf("take.wav"), "take.wav"))

        val full = Engine.renderProject(project, audio)
        good(full, "song A full")
        good(Engine.renderMusicStem(project, audio), "song A music stem")
        good(Engine.renderVocalStem(project, audio), "song A vocal stem")
        good(Engine.renderVocalTrackStem(project, row0.id, audio), "song A row stem")
        good(Engine.renderStem(project, InstrumentId.KICK, audio), "song A kick stem")
        good(Engine.renderPatternLoop(project, 2, 2, audio), "song A pattern loop")
        val wav = WavIO.write(full)
        assertEquals(full.size, WavIO.readFull(wav).samples.size)
        val midi = MidiExport.exportSong(project)
        assertEquals("MThd", String(midi, 0, 4, Charsets.US_ASCII))
        assertEquals(ImportKind.MIDI, ImportDetect.detect(midi, "x.bin"))
        val imported = MidiImport.parse(midi)
        assertTrue(imported.tracks.isNotEmpty())
    }

    // ---------- Song B: 3/4 goth ballad, slow, held tones ----------
    @Test
    fun songBGothBalladThreeFour() {
        val project = Project(name = "Deep B", bpm = 72.0)
        project.stepsPerBar = 12
        project.patterns.clear()
        for (p in 0 until 3) {
            val pattern = Pattern("Ballad $p", 24)
            for (midi in listOf(45, 48, 52, 57)) {
                val n = NoteEvent(0.0, 24.0, midi + p, 0.6f)
                HeldTone.makeHeld(n, 24.0)
                pattern.channel(InstrumentId.PAD).notes.add(n)
            }
            val melody = listOf(69, 72, 76, 74, 72, 69)
            for ((i, midi) in melody.withIndex())
                pattern.channel(InstrumentId.PLUCK).notes.add(
                    NoteEvent(i * 4.0, 3.5, midi + p, 0.7f))
            for (s in listOf(0, 12))
                pattern.channel(InstrumentId.KICK).notes.add(
                    NoteEvent(s.toDouble(), 1.0, 36, 0.7f))
            val pad = pattern.channel(InstrumentId.PAD)
            pad.reverbSend = 0.7f; pad.chorusSend = 0.4f; pad.cutoff = 0.35f
            project.patterns.add(pattern)
        }
        ChannelRows.normalizeRows(project)
        for (bar in 0 until 12 step 2) project.blocks.add(Block((bar / 2) % 3, bar))
        VocalGridRows.ensureDefaultRows(project)
        val audio = mapOf("take.wav" to voice(12, 262.0))
        addVoice(project, 0, 0.0, 48.0, trimEnd = 12.0)
        addVoice(project, 1, 48.0, 48.0, trimEnd = 12.0)
        // Chop, own-effects part, match in 3/4.
        val main = project.vocalClips[0]
        assertTrue(VocalClipEdit.splitAtStep(project, main, 24.0, 12.0).ok)
        val own = VocalClipEdit.editPartOwnEffects(project,
            project.vocalClips.first { VocalClipEdit.startStep(project, it) == 24.0 },
            0.0, 12.0, VocalPreset.VOICE_PITCHER_SOFT_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_SOFT_FEMININE),
            audioSeconds = 12.0)
        assertTrue(own.problem ?: "", own.ok)
        val row0 = project.vocalTracks[0]
        val match = VocalMusicMatch.apply(project, row0, row0.preset, row0.params)
        assertTrue(match.reason, match.applied)
        project.loopRegionOn = true
        project.loopRegionStartStep = 24; project.loopRegionEndStep = 48
        val session = RenderSession(project, audio)
        session.mode = PlayMode.SONG; session.seekStep(24.0)
        good(session.renderBlock(SAMPLE_RATE * 4), "ballad section loop")
        assertTrue(session.playheadStep in 24.0..48.0)
        project.loopRegionOn = false
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        good(Engine.renderProject(project, audio), "ballad full")
        good(Engine.renderVocalStem(project, audio), "ballad vocal")
        good(Engine.renderMusicStem(project, audio), "ballad music")
    }

    // ---------- Song C: dense long, heavy combined editing ----------
    @Test
    fun songCDenseLongHeavyCombinedEditing() {
        val project = Project(name = "Deep C", bpm = 168.0)
        project.patterns.clear()
        val loops = Loops.library()
        for (i in 0 until 6) project.patterns.add(loops[i % loops.size].copy("P$i"))
        ChannelRows.normalizeRows(project)
        // Extra rows with notes in every pattern.
        repeat(6) { r ->
            val idx = ChannelRows.addRow(project,
                InstrumentId.values()[(r * 7) % InstrumentId.values().size])
            for (pattern in project.patterns)
                for (s in 0 until 32 step 4)
                    pattern.channels[idx].notes.add(
                        NoteEvent(s.toDouble(), 1.0, 50 + r * 2, 0.5f))
        }
        for (bar in 0 until 48 step 2) project.blocks.add(Block((bar / 2) % 6, bar))
        VocalGridRows.ensureDefaultRows(project)
        repeat(3) { VocalGridRows.addVocalRow(project) }
        val audio = mapOf("take.wav" to voice(8))
        for (i in 0 until 60) {
            addVoice(project, i % project.vocalTracks.size,
                (i * 13 % 700 / 4 * 4).toDouble(), 16.0, trimEnd = 2.0)
        }
        project.swing = 0.2f; project.humanize = 0.2f
        project.masterPreset = "Streaming"
        val random = Random(987654321)
        var okOps = 0
        repeat(300) { i ->
            val pattern = project.patterns[random.nextInt(project.patterns.size)]
            val channel = pattern.channels[random.nextInt(pattern.channels.size)]
            when (random.nextInt(8)) {
                0 -> channel.notes.add(NoteEvent(
                    (random.nextInt(32)).toDouble(), 1.0,
                    36 + random.nextInt(48), 0.8f))
                1 -> if (channel.notes.isNotEmpty())
                    channel.notes.removeAt(random.nextInt(channel.notes.size))
                2 -> {
                    channel.volume = random.nextFloat()
                    channel.cutoff = random.nextFloat()
                    channel.pan = random.nextFloat() * 2 - 1
                    channel.mute = random.nextInt(10) == 0
                }
                3 -> StudioTools.applyGroove(pattern, 0.1f, 0.1f, seed = i)
                4 -> if (project.vocalClips.isNotEmpty()) {
                    val clip = project.vocalClips[
                        random.nextInt(project.vocalClips.size)]
                    val dur = VocalClipEdit.durationSteps(project, clip, 8.0)
                    val a = random.nextDouble(0.0, maxOf(1.0, dur))
                    val r = when (random.nextInt(3)) {
                        0 -> VocalClipEdit.splitAtStep(project, clip,
                            VocalClipEdit.startStep(project, clip) + a, 8.0)
                        1 -> VocalClipEdit.deletePart(project, clip, a,
                            a + random.nextDouble(0.5, 8.0),
                            random.nextBoolean(), 8.0)
                        else -> {
                            val part = VocalClipEdit.copyPart(project, clip,
                                a, a + random.nextDouble(0.5, 8.0), 8.0)
                            if (part.ok) VocalClipEdit.pastePart(project,
                                part.clip!!,
                                project.vocalTracks[
                                    random.nextInt(project.vocalTracks.size)].id,
                                (random.nextInt(48) * 16).toDouble(),
                                VocalClipEdit.PasteMode.values()[random.nextInt(3)])
                            else part
                        }
                    }
                    if (r.ok) okOps++
                }
                5 -> {
                    val row = project.vocalTracks[
                        random.nextInt(project.vocalTracks.size)]
                    if (VocalMusicMatch.apply(project, row, row.preset,
                            row.params).applied) {
                        okOps++
                        if (row.effectStack.size > 2)
                            VocalStack.removeLayer(row.effectStack, 0)
                    }
                }
                6 -> GridClipboard.duplicate(project, pattern,
                    GridSelection(0, 3, 0, 7))
                else -> {
                    project.bpm = 120.0 + random.nextInt(80)
                    project.loopRegionOn = random.nextBoolean()
                    project.loopRegionStartStep = random.nextInt(32)
                    project.loopRegionEndStep =
                        project.loopRegionStartStep + 16 + random.nextInt(32)
                }
            }
            while (project.vocalClips.size > 120)
                project.vocalClips.removeAt(random.nextInt(project.vocalClips.size))
            for (p in project.patterns) for (ch in p.channels)
                while (ch.notes.size > 200) ch.notes.removeAt(0)
        }
        assertTrue("combined ops landed $okOps", okOps > 20)
        for (clip in project.vocalClips) {
            assertTrue(clip.durationSteps.isFinite() && clip.durationSteps > 0)
            assertTrue(VocalClipEdit.startStep(project, clip) >= 0.0)
        }
        val json = ProjectIO.save(project)
        val loaded = ProjectIO.load(json)
        assertEquals(json, ProjectIO.save(loaded))
        for (step in listOf(0.0, 128.0, 384.0, 700.0)) {
            val w = Renderer.renderRange(loaded, step, SAMPLE_RATE * 2, audio)
            assertTrue("window $step finite/bounded",
                w.all { it.isFinite() && abs(it) <= 1.001f })
        }
        val session = RenderSession(loaded, audio)
        session.mode = PlayMode.SONG; session.seekStep(0.0)
        good(session.renderBlock(SAMPLE_RATE * 3), "dense song playback")
    }
}
