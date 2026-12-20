package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

/**
 * 3.27 re-check (Bunny Dec 19: do another test like before, make
 * sure everything is fixed for sure). Targeted regression tests
 * for the six 3.27 fixes, the full voice-over-music flow in her
 * order, 500-op stress, a long dense song, and edge cases.
 * 120 BPM: 1 step = 0.125 s, 16 steps = 1 bar.
 */
class EndToEnd327RecheckTest {

    private fun voiceTake(seconds: Int = 8): FloatArray {
        val freqs = listOf(220.0, 262.0, 294.0, 330.0, 349.0, 392.0, 440.0, 494.0)
        return FloatArray(seconds * SAMPLE_RATE) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val hz = freqs[minOf(seconds - 1, t.toInt()) % freqs.size]
            (sin(2 * PI * hz * t) * 0.4 + sin(2 * PI * hz * 2 * t) * 0.15).toFloat()
        }
    }

    private fun songWithMusic(): Project {
        val pattern = Pattern("Verse", 32)
        for (s in 0 until 32 step 4)
            pattern.channel(InstrumentId.KICK).notes.add(NoteEvent(s.toDouble(), 1.0, 36, 0.9f))
        for (s in listOf(4, 12, 20, 28))
            pattern.channel(InstrumentId.SNARE).notes.add(NoteEvent(s.toDouble(), 1.0, 38, 0.8f))
        val bass = pattern.channel(InstrumentId.BASS); bass.volume = 0.9f
        for (s in 0 until 32 step 2)
            bass.notes.add(NoteEvent(s.toDouble(), 1.5, if (s % 16 == 14) 41 else 38, 0.9f))
        val pad = pattern.channel(InstrumentId.PAD)
        pad.reverbSend = 0.5f; pad.volume = 0.55f
        for (midi in listOf(50, 53, 57)) pad.notes.add(NoteEvent(0.0, 32.0, midi, 0.7f))
        val lead = pattern.channel(InstrumentId.LEAD); lead.volume = 0.6f
        val melody = listOf(62, 65, 67, 69, 72, 74, 72, 69, 65, 67, 69, 65, 62, 60, 62, 65)
        for ((i, midi) in melody.withIndex())
            lead.notes.add(NoteEvent(i * 2.0, 1.8, midi, 0.8f))
        val project = Project(name = "327 recheck", bpm = 120.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0), Block(0, 2)))
        VocalGridRows.ensureDefaultRows(project)
        return project
    }

    private fun addVoice(project: Project, row: Int = 0, startStep: Double = 0.0,
        durationSteps: Double = 64.0, file: String = "take.wav",
        trimStart: Double = 0.0, trimEnd: Double = 8.0): VocalClip {
        val track = project.vocalTracks[row]
        val clip = VocalClip(file, 0, track.preset, 0.85f, track.params.copy(),
            trackId = track.id, durationSteps = durationSteps,
            trimStartSec = trimStart, trimEndSec = trimEnd)
        VocalGridRows.setBlockStartStep(project, clip, startStep)
        project.vocalClips.add(clip)
        return clip
    }

    private fun starts(project: Project, row: Int): List<Double> =
        VocalGridRows.blocksOnRow(project, project.vocalTracks[row].id)
            .map { VocalClipEdit.startStep(project, it) }

    private fun at(project: Project, row: Int, start: Double): VocalClip =
        VocalGridRows.blocksOnRow(project, project.vocalTracks[row].id)
            .first { abs(VocalClipEdit.startStep(project, it) - start) < 0.001 }

    private fun windowRms(audio: FloatArray, fromSec: Double, toSec: Double): Double {
        val from = maxOf(0, (fromSec * SAMPLE_RATE).toInt() * 2)
        val to = minOf(audio.size, (toSec * SAMPLE_RATE).toInt() * 2)
        if (to <= from) return 0.0
        var sum = 0.0
        for (i in from until to) sum += audio[i].toDouble() * audio[i]
        return sqrt(sum / (to - from))
    }

    private fun assertGoodAudio(audio: FloatArray, what: String) {
        assertTrue("$what empty", audio.isNotEmpty())
        assertTrue("$what finite", audio.all { it.isFinite() })
        assertTrue("$what bounded ${peakOf(audio)}", peakOf(audio) <= 1.001f)
        assertTrue("$what non-silent ${rmsOf(audio)}", rmsOf(audio) > 0.005)
    }

    private fun assertInvariants(project: Project) {
        for (clip in project.vocalClips) {
            assertTrue(project.vocalTracks.any { it.id == clip.trackId })
            val start = VocalClipEdit.startStep(project, clip)
            assertTrue("start $start", start.isFinite() && start >= 0.0)
            assertTrue("dur ${clip.durationSteps}",
                clip.durationSteps.isFinite() && clip.durationSteps > 0.0)
            assertTrue("end within grid ${start + clip.durationSteps}",
                start + clip.durationSteps <= GridLength.MAX_STEPS + 0.001)
            assertTrue("trim ${clip.trimStartSec}..${clip.trimEndSec}",
                clip.trimStartSec.isFinite() && clip.trimStartSec >= 0.0 &&
                    clip.trimEndSec > clip.trimStartSec)
            assertTrue(clip.fadeInSec in 0.0..30.0 && clip.fadeOutSec in 0.0..30.0)
            assertTrue(clip.volume in 0f..1.5f)
        }
    }

    // ---- 3.27 fix 1: huge/infinite paste square refused plainly ----
    @Test
    fun fix1HugeOrInfinitePasteSquareRefused() {
        val project = songWithMusic()
        val clip = addVoice(project, durationSteps = 32.0, trimEnd = 4.0)
        val part = VocalClipEdit.copyPart(project, clip, 0.0, 8.0, 4.0).clip!!
        val before = ProjectIO.save(project)
        for (mode in VocalClipEdit.PasteMode.values()) {
            for (dest in listOf(1_000_000.0, Double.POSITIVE_INFINITY,
                Double.NaN, -8.0, GridLength.MAX_STEPS - 4.0)) {
                val r = VocalClipEdit.pastePart(project, part,
                    project.vocalTracks[0].id, dest, mode)
                assertFalse("paste $mode at $dest", r.ok)
                assertTrue(r.problem!!.isNotBlank())
            }
        }
        assertEquals(before, ProjectIO.save(project))
        // Exactly at the grid top is allowed; INSERT that would push
        // a later clip past the top is refused, song unchanged.
        val edge = VocalClipEdit.pastePart(project, part,
            project.vocalTracks[1].id, GridLength.MAX_STEPS - 8.0,
            VocalClipEdit.PasteMode.OVERLAY)
        assertTrue(edge.problem ?: "", edge.ok)
        val beforeInsert = ProjectIO.save(project)
        val push = VocalClipEdit.pastePart(project, part,
            project.vocalTracks[1].id, GridLength.MAX_STEPS - 16.0,
            VocalClipEdit.PasteMode.INSERT)
        assertFalse("insert pushing past top: ${push.problem}", push.ok)
        assertEquals(beforeInsert, ProjectIO.save(project))
    }

    // ---- 3.27 fix 2: empty part must not paste the whole take ----
    @Test
    fun fix2EmptyPartNeverPastesWholeTake() {
        val project = songWithMusic()
        val clip = addVoice(project, durationSteps = 32.0, trimEnd = 4.0)
        val part = VocalClipEdit.copyPart(project, clip, 0.0, 8.0, 4.0).clip!!
        val before = ProjectIO.save(project)
        val empties = listOf(
            part.copy().apply { durationSteps = 0.0 },
            part.copy().apply { durationSteps = -8.0 },
            part.copy().apply { durationSteps = Double.NaN },
            part.copy().apply { durationSteps = Double.POSITIVE_INFINITY },
            part.copy().apply { trimEndSec = trimStartSec },
            part.copy().apply { trimEndSec = trimStartSec - 1.0 }
        )
        for (empty in empties) for (mode in VocalClipEdit.PasteMode.values()) {
            val r = VocalClipEdit.pastePart(project, empty,
                project.vocalTracks[0].id, 64.0, mode)
            assertFalse("empty paste $mode dur=${empty.durationSteps}", r.ok)
        }
        assertEquals(before, ProjectIO.save(project))
        assertEquals(1, project.vocalClips.size)
    }

    // ---- 3.27 fix 3: infinite/nonsense trim refused ----
    @Test
    fun fix3InfiniteAndNonsenseTrimRefused() {
        val project = songWithMusic()
        val clip = addVoice(project)
        val before = ProjectIO.save(project)
        for ((a, b) in listOf(
            Double.POSITIVE_INFINITY to 0.0, 0.0 to Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY to 0.0, 0.0 to Double.NEGATIVE_INFINITY,
            Double.NaN to 0.0, 0.0 to Double.NaN,
            // Huge finite pair that cancels out: would move the clip
            // to square 100000 with trim far past the recording.
            100_000.0 to -100_000.0,
            // Putting squares back at the end with the recording
            // length unknown must not grow the clip without limit.
            0.0 to -100_000.0
        )) {
            val r = VocalClipEdit.trimClipSteps(project, clip, a, b, 8.0)
            assertFalse("trim $a,$b audio known", r.ok)
            val r2 = VocalClipEdit.trimClipSteps(project, clip, a, b, 0.0)
            assertFalse("trim $a,$b audio unknown", r2.ok)
        }
        assertEquals(before, ProjectIO.save(project))
        // Normal trim still works both ways.
        assertTrue(VocalClipEdit.trimClipSteps(project, clip, 4.0, 4.0, 8.0).ok)
        assertEquals(56.0, clip.durationSteps, 0.001)
        assertTrue(VocalClipEdit.trimClipSteps(project, clip, -4.0, -4.0, 8.0).ok)
        assertEquals(64.0, clip.durationSteps, 0.001)
        assertEquals(0.0, VocalClipEdit.startStep(project, clip), 0.001)
    }

    // ---- 3.27 fix 4: close-gap pulls same-row overlay with it ----
    @Test
    fun fix4CloseGapPullsLaterOverlayOnSameRow() {
        val project = songWithMusic()
        val main = addVoice(project)
        addVoice(project, startStep = 40.0, durationSteps = 16.0, trimEnd = 2.0)
        addVoice(project, startStep = 16.0, durationSteps = 8.0, trimEnd = 1.0)
        addVoice(project, row = 1, startStep = 40.0, durationSteps = 16.0, trimEnd = 2.0)
        val r = VocalClipEdit.deletePart(project, main, 8.0, 16.0, true, 8.0)
        assertTrue(r.problem ?: "", r.ok)
        // Head 0..8, tail 8..56; overlay at exactly the removed
        // part's end (16) -> 8; overlay at 40 -> 32; other row 40.
        assertEquals(listOf(0.0, 8.0, 8.0, 32.0), starts(project, 0).sorted())
        assertEquals(listOf(40.0), starts(project, 1))
        assertInvariants(project)
    }

    // ---- 3.27 fix 5: Match tempo-fit keeps chop joins joined ----
    @Test
    fun fix5MatchTempoFitScalesEveryClipAndStaysInSyncAtSpeedCap() {
        // Joins: two chopped pieces both scale by the same ratio.
        val project = songWithMusic()
        val row = project.vocalTracks[0]
        addVoice(project, startStep = 0.0, durationSteps = 33.6)
        addVoice(project, startStep = 32.0, durationSteps = 33.6)
        val result = VocalMusicMatch.apply(project, row, row.preset, row.params)
        assertTrue(result.reason, result.applied)
        assertEquals(1.05, row.speed, 0.001)
        assertEquals(listOf(32.0, 32.0),
            VocalGridRows.blocksOnRow(project, row.id).map { it.durationSteps })
        assertEquals(listOf(0.0, 32.0), starts(project, 0))

        // Speed already near the 1.5 slider top: the fit is capped,
        // so block lengths must scale by the speed change that
        // actually happened, or blocks desync from the audio.
        val p2 = songWithMusic(); val row2 = p2.vocalTracks[0]
        row2.speed = 1.4
        addVoice(p2, startStep = 0.0, durationSteps = 36.0) // ratio 1.125
        addVoice(p2, startStep = 36.0, durationSteps = 18.0)
        assertTrue(VocalMusicMatch.apply(p2, row2, row2.preset, row2.params).applied)
        assertEquals(1.5, row2.speed, 0.001)
        val eff = 1.5 / 1.4
        assertEquals(36.0 / eff,
            VocalGridRows.blocksOnRow(p2, row2.id)[0].durationSteps, 0.001)
        assertEquals(18.0 / eff,
            VocalGridRows.blocksOnRow(p2, row2.id)[1].durationSteps, 0.001)

        // Same at the 0.5 slider bottom.
        val p3 = songWithMusic(); val row3 = p3.vocalTracks[0]
        row3.speed = 0.54
        addVoice(p3, startStep = 0.0, durationSteps = 28.8) // ratio 0.9
        assertTrue(VocalMusicMatch.apply(p3, row3, row3.preset, row3.params).applied)
        assertEquals(0.5, row3.speed, 0.001)
        assertEquals(28.8 / (0.5 / 0.54),
            VocalGridRows.blocksOnRow(p3, row3.id)[0].durationSteps, 0.001)
    }

    // ---- 3.27 fix 6: Undo restores the loop region (and all else) ----
    @Test
    fun fix6UndoRestoresLoopRegionAndEverything() {
        val project = songWithMusic()
        addVoice(project)
        project.loopRegionOn = true
        project.loopRegionStartStep = 16
        project.loopRegionEndStep = 48
        project.bpm = 132.0; project.swing = 0.2f; project.masterVolume = 0.7f
        project.musicMute = true; project.vocalSolo = true
        project.musicOffsetMs = 25.0; project.vocalLatencyMs = 12.0
        val snapshot = GridClipboard.snapshot(project)
        // Change everything, then Undo.
        project.loopRegionOn = false
        project.loopRegionStartStep = 0; project.loopRegionEndStep = 16
        project.bpm = 90.0; project.swing = 0f; project.masterVolume = 1f
        project.musicMute = false; project.vocalSolo = false
        project.musicOffsetMs = 0.0; project.vocalLatencyMs = 0.0
        project.vocalClips.clear()
        assertTrue(GridClipboard.restore(project, snapshot))
        assertTrue(project.loopRegionOn)
        assertEquals(16, project.loopRegionStartStep)
        assertEquals(48, project.loopRegionEndStep)
        assertEquals(snapshot, ProjectIO.save(project))
        assertFalse(GridClipboard.restore(project, "not json at all"))
        assertEquals(snapshot, ProjectIO.save(project))
    }

    // ---- Full flow in Bunny's order ----
    @Test
    fun fullFlowVoiceMusicChopMatchEditRenderSaveUndo() {
        val project = songWithMusic()
        val take = voiceTake(8); val takeBefore = take.copyOf()
        val audio = mutableMapOf("take.wav" to take)
        val undo = mutableListOf<String>()
        fun snapshot() { undo.add(ProjectIO.save(project)) }

        snapshot()
        val whole = addVoice(project)
        assertGoodAudio(Renderer.renderRange(project, 0.0, SAMPLE_RATE * 2, audio),
            "voice+music together")

        snapshot()
        assertTrue(VocalClipEdit.splitAtPlayhead(project, whole, 16.0, 8.0).ok)
        assertTrue(VocalClipEdit.splitAtStep(project, at(project, 0, 16.0), 32.0, 8.0).ok)
        assertEquals(listOf(0.0, 16.0, 32.0), starts(project, 0))

        val part = VocalClipEdit.copyPart(project, at(project, 0, 16.0), 4.0, 12.0, 8.0).clip!!
        assertTrue(VocalClipEdit.pastePart(project, part,
            project.vocalTracks[0].id, 64.0, VocalClipEdit.PasteMode.INSERT).ok)
        assertTrue(VocalClipEdit.pastePart(project, part,
            project.vocalTracks[0].id, 8.0, VocalClipEdit.PasteMode.OVERWRITE).ok)
        val over = VocalClipEdit.pastePart(project, part,
            project.vocalTracks[1].id, 40.0, VocalClipEdit.PasteMode.OVERLAY,
            fadeInSec = 0.5, fadeOutSec = 0.5)
        assertTrue(over.ok)
        assertTrue(VocalClipEdit.deletePart(project, at(project, 0, 32.0),
            8.0, 16.0, closeGap = false, 8.0).ok) // gap left
        assertTrue(VocalClipEdit.deletePart(project, at(project, 0, 16.0),
            4.0, 8.0, closeGap = true, 8.0).ok) // gap closed
        assertTrue(VocalClipEdit.trimClipSteps(project, at(project, 0, 0.0),
            2.0, 0.0, 8.0).ok) // crop
        assertTrue(VocalClipEdit.trimClipSteps(project,
            VocalGridRows.blocksOnRow(project, project.vocalTracks[0].id)[0],
            -2.0, 0.0, 8.0).ok) // put back

        // Small part, own Voice Pitcher pitch/formant/volume/fades.
        val row0 = project.vocalTracks[0]
        val own = VocalClipEdit.editPartOwnEffects(project, at(project, 0, 20.0),
            0.0, 4.0, VocalPreset.VOICE_PITCHER_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE),
            audioSeconds = 8.0)
        assertTrue(own.problem ?: "", own.ok)
        val ownClip = own.clip!!
        ownClip.params.pitchShift = 6.0
        ownClip.params.formantShift = 8.0
        assertTrue(VocalClipEdit.setFades(project, ownClip, 0.25, 0.25).ok)
        assertTrue(VocalClipEdit.setClipVolume(project, ownClip, 0.7f).ok)

        // Effect layers + bake; original take untouched.
        assertTrue(VocalStack.addLayer(row0.effectStack, "Scream",
            VocalPreset.HELLEKTRO_SCREAM, VocalChain.paramsFor(VocalPreset.HELLEKTRO_SCREAM)))
        assertTrue(VocalStack.addLayer(row0.effectStack, "Cathedral",
            VocalPreset.GOTH_CATHEDRAL, VocalChain.paramsFor(VocalPreset.GOTH_CATHEDRAL)))
        VocalGridRows.applyPanelSettings(project, row0, VocalPreset.HELLEKTRO_SCREAM,
            VocalChain.paramsFor(VocalPreset.HELLEKTRO_SCREAM))
        assertEquals(VocalPreset.VOICE_PITCHER_FEMININE, ownClip.preset)
        val baked = VocalStack.mixDown(VocalStack.bake(
            take.copyOfRange(SAMPLE_RATE, SAMPLE_RATE * 2), row0.effectStack, 120.0))
        assertTrue(baked.all { it.isFinite() && abs(it) <= 1.001f })
        assertTrue(rmsOf(baked) > 0.003)
        audio["baked.wav"] = baked
        addVoice(project, row = 2, startStep = 36.0, durationSteps = 8.0,
            file = "baked.wav", trimEnd = 1.0)

        // Vocal Music Match.
        project.loopRegionOn = true
        project.loopRegionStartStep = 0; project.loopRegionEndStep = 64
        snapshot(); val preMatch = undo.last()
        val match = VocalMusicMatch.apply(project, row0, row0.preset, row0.params)
        assertTrue(match.reason, match.applied)
        assertEquals(2, match.profile!!.keyRoot); assertTrue(match.profile!!.minor)
        assertEquals("Vocal Music Match", row0.effectStack.last().name)
        assertEquals(VocalPreset.VOICE_PITCHER_FEMININE, ownClip.preset)

        // Edit music, then voice again.
        val lead = project.patterns[0].channel(InstrumentId.LEAD)
        lead.notes.add(NoteEvent(30.0, 2.0, 74, 0.9f))
        project.patterns[0].channel(InstrumentId.HAT).mute = true
        assertTrue(VocalClipEdit.splitAtStep(project, at(project, 0, 60.0), 64.0, 8.0).ok)
        ownClip.params.pitchShift = 5.0
        assertInvariants(project)
        assertArrayEquals(takeBefore, take, 0f)

        // Save/load exact; Undo to pre-match (loop region too); redo.
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        project.loopRegionOn = false
        assertTrue(GridClipboard.restore(project, preMatch))
        assertTrue(project.loopRegionOn)
        assertTrue(GridClipboard.restore(project, json))
        assertEquals(json, ProjectIO.save(project))

        // Render/export/stems: finite, non-silent, right windows.
        val full = Engine.renderProject(project, audio)
        val vocal = Engine.renderVocalStem(project, audio)
        val music = Engine.renderMusicStem(project, audio)
        assertGoodAudio(full, "full"); assertGoodAudio(vocal, "vocal stem")
        assertGoodAudio(music, "music stem")
        assertEquals(full.size, vocal.size); assertEquals(full.size, music.size)
        assertTrue("voice at start", windowRms(vocal, 0.05, 0.45) > 0.01)
        assertTrue("voice near end", windowRms(vocal, 7.2, 7.9) > 0.005)
        val wav = WavIO.write(full)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        val back = WavIO.readFull(wav)
        assertEquals(full.size, back.samples.size)
        assertTrue(back.samples.all { it.isFinite() && abs(it) <= 1.0f })
        assertTrue(rmsOf(back.samples) > 0.005)
    }

    // ---- Edge cases ----
    @Test
    fun edgeEmptyReversedNaNHugePastePastEndDeleteAll() {
        val project = songWithMusic()
        val audio = mapOf("take.wav" to voiceTake(4))
        assertGoodAudio(Engine.renderProject(project, audio), "music only")
        val clip = addVoice(project, durationSteps = 32.0, trimEnd = 4.0)
        val before = ProjectIO.save(project)
        for ((a, b) in listOf(16.0 to 8.0, 8.0 to 8.0, -4.0 to 8.0,
            Double.NaN to 8.0, 0.0 to Double.NaN,
            Double.POSITIVE_INFINITY to Double.POSITIVE_INFINITY)) {
            assertFalse(VocalClipEdit.copyPart(project, clip, a, b, 4.0).ok)
            assertFalse(VocalClipEdit.deletePart(project, clip, a, b, true, 4.0).ok)
            assertFalse(VocalClipEdit.editPartOwnEffects(project, clip, a, b,
                VocalPreset.ROBOT, VocalChain.paramsFor(VocalPreset.ROBOT),
                audioSeconds = 4.0).ok)
        }
        assertFalse(VocalClipEdit.copyPartSeconds(project, clip,
            Double.NaN, 1.0, 4.0).ok)
        assertFalse(VocalClipEdit.splitAtStep(project, clip,
            Double.POSITIVE_INFINITY, 4.0).ok)
        assertFalse(VocalClipEdit.setFades(project, clip, Double.NaN, 0.0).ok)
        assertFalse(VocalClipEdit.setClipVolume(project, clip, Float.NaN).ok)
        assertEquals(before, ProjectIO.save(project))
        // Infinite fades/volume clamp to finite sane values.
        assertTrue(VocalClipEdit.setFades(project, clip,
            Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY).ok)
        assertEquals(30.0, clip.fadeInSec, 0.001)
        assertTrue(VocalClipEdit.setClipVolume(project, clip,
            Float.POSITIVE_INFINITY).ok)
        assertEquals(1.5f, clip.volume, 0.001f)
        assertTrue(VocalClipEdit.setFades(project, clip, 0.0, 0.0).ok)

        // Reasonable paste past the end, every mode.
        val part = VocalClipEdit.copyPart(project, clip, 0.0, 8.0, 4.0).clip!!
        for ((i, mode) in VocalClipEdit.PasteMode.values().withIndex()) {
            assertTrue(VocalClipEdit.pastePart(project, part,
                project.vocalTracks[i].id, 96.0 + i * 16.0, mode).ok)
        }
        assertInvariants(project)
        val grown = Engine.renderVocalStem(project, audio)
        assertGoodAudio(grown, "after paste past end")
        assertTrue(windowRms(grown, 12.2, 12.9) > 0.003)

        // Delete everything; vocal stem silent, music still plays.
        var guard = 0
        while (project.vocalClips.isNotEmpty() && guard++ < 50) {
            val c = project.vocalClips.first()
            val dur = VocalClipEdit.durationSteps(project, c, 4.0)
            assertTrue(VocalClipEdit.deletePart(project, c, 0.0, dur, true, 4.0).ok)
        }
        assertTrue(project.vocalClips.isEmpty())
        assertTrue(rmsOf(Engine.renderVocalStem(project, audio)) < 0.0005)
        assertGoodAudio(Engine.renderProject(project, audio), "music after delete all")
        assertEquals(ProjectIO.save(project),
            ProjectIO.save(ProjectIO.load(ProjectIO.save(project))))
    }

    // ---- Stress: 500 random ops ----
    @Test
    fun stress500RandomOpsStaySane() {
        val project = songWithMusic()
        val audio = mapOf("take.wav" to voiceTake(8))
        addVoice(project)
        addVoice(project, row = 1, startStep = 16.0, durationSteps = 32.0, trimEnd = 4.0)
        val notesBefore = project.patterns.map { p ->
            p.channels.map { ch -> ch.notes.map { Triple(it.startStep, it.midi, it.lengthSteps) } } }
        val random = Random(32720261219)
        val presets = listOf(VocalPreset.CLEAN, VocalPreset.ROBOT,
            VocalPreset.VOICE_PITCHER_FEMININE, VocalPreset.HELLEKTRO_SCREAM,
            VocalPreset.GOTH_CATHEDRAL, VocalPreset.CHOIR)
        var okOps = 0; var refused = 0
        repeat(500) { i ->
            if (project.vocalClips.isEmpty())
                addVoice(project, row = random.nextInt(3),
                    startStep = (random.nextInt(8) * 8).toDouble(),
                    durationSteps = 32.0, trimEnd = 4.0)
            val clip = project.vocalClips[random.nextInt(project.vocalClips.size)]
            val dur = VocalClipEdit.durationSteps(project, clip, 8.0)
            val a = random.nextDouble(0.0, maxOf(1.0, dur))
            val b = a + random.nextDouble(0.5, 16.0)
            val result: VocalClipEdit.Result = when (random.nextInt(10)) {
                0 -> VocalClipEdit.splitAtStep(project, clip,
                    VocalClipEdit.startStep(project, clip) + a, 8.0)
                1 -> {
                    val p = VocalClipEdit.copyPart(project, clip, a, b, 8.0)
                    if (p.ok) VocalClipEdit.pastePart(project, p.clip!!,
                        project.vocalTracks[random.nextInt(3)].id,
                        (random.nextInt(24) * 4).toDouble(),
                        VocalClipEdit.PasteMode.values()[random.nextInt(3)],
                        fadeInSec = random.nextDouble(0.0, 0.5),
                        fadeOutSec = random.nextDouble(0.0, 0.5))
                    else p
                }
                2 -> VocalClipEdit.deletePart(project, clip, a, b,
                    random.nextBoolean(), 8.0)
                3 -> VocalClipEdit.trimClipSteps(project, clip,
                    random.nextInt(-2, 4).toDouble(),
                    random.nextInt(-2, 4).toDouble(), 8.0)
                4 -> {
                    val preset = presets[random.nextInt(presets.size)]
                    VocalClipEdit.editPartOwnEffects(project, clip, a, b, preset,
                        VocalChain.paramsFor(preset), audioSeconds = 8.0)
                }
                5 -> VocalClipEdit.setFades(project, clip,
                    random.nextDouble(0.0, 1.0), random.nextDouble(0.0, 1.0))
                6 -> VocalClipEdit.setClipVolume(project, clip,
                    random.nextFloat() * 1.2f)
                7 -> VocalClipEdit.setOwnEffects(project, clip, random.nextBoolean())
                8 -> { // nonsense op must refuse, never corrupt
                    VocalClipEdit.pastePart(project,
                        clip.copy().apply { durationSteps = 0.0 },
                        project.vocalTracks[0].id,
                        listOf(Double.NaN, 1e9, -5.0)[random.nextInt(3)],
                        VocalClipEdit.PasteMode.INSERT)
                }
                else -> {
                    val row = project.vocalTracks[random.nextInt(3)]
                    val m = VocalMusicMatch.apply(project, row, row.preset, row.params)
                    if (m.applied && row.effectStack.size > 2)
                        VocalStack.removeLayer(row.effectStack, 0)
                    if (m.applied) VocalClipEdit.Result(null, clip)
                    else VocalClipEdit.Result(m.reason)
                }
            }
            if (result.ok) okOps++ else refused++
            if (i % 25 == 24) {
                assertInvariants(project)
                assertEquals(notesBefore, project.patterns.map { p ->
                    p.channels.map { ch ->
                        ch.notes.map { Triple(it.startStep, it.midi, it.lengthSteps) } } })
            }
            while (project.vocalClips.size > 80)
                project.vocalClips.removeAt(random.nextInt(project.vocalClips.size))
        }
        assertTrue("ok=$okOps refused=$refused", okOps > 250)
        assertInvariants(project)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertInvariants(loaded)
        for (step in listOf(0.0, 32.0, 64.0)) {
            val w = Renderer.renderRange(loaded, step, SAMPLE_RATE, audio)
            assertTrue(w.all { it.isFinite() && abs(it) <= 1.001f })
        }
    }

    // ---- Long dense song ----
    @Test
    fun longDenseSongMatchEditRenderWindows() {
        val project = Project(name = "Long dense", bpm = 140.0)
        val melody = listOf(62, 65, 67, 69, 72, 74, 69, 65)
        for (p in 0 until 8) {
            val pattern = Pattern("P$p", 32)
            for (s in 0 until 32 step 4)
                pattern.channel(InstrumentId.KICK).notes.add(NoteEvent(s.toDouble(), 1.0, 36, 0.9f))
            for (s in 0 until 32 step 2) {
                pattern.channel(InstrumentId.BASS).notes.add(NoteEvent(s.toDouble(), 1.5, 38, 0.9f))
                pattern.channel(InstrumentId.HAT).notes.add(NoteEvent(s.toDouble(), 0.5, 42, 0.4f))
            }
            for ((i, midi) in melody.withIndex())
                pattern.channel(InstrumentId.LEAD).notes.add(
                    NoteEvent(i * 4.0, 3.0, midi + (p % 3), 0.7f))
            for (midi in listOf(50, 53, 57))
                pattern.channel(InstrumentId.PAD).notes.add(NoteEvent(0.0, 32.0, midi, 0.6f))
            project.patterns.add(pattern)
        }
        project.patterns.removeAt(0)
        for (bar in 0 until 64 step 2) project.blocks.add(Block((bar / 2) % 8, bar))
        VocalGridRows.ensureDefaultRows(project)
        for (i in 0 until 120) {
            addVoice(project, row = i % 3,
                startStep = (i * 11 % 1000 / 4 * 4).toDouble(),
                durationSteps = 16.0, trimStart = (i % 4).toDouble(),
                trimEnd = (i % 4).toDouble() + 2.0)
        }
        assertTrue(project.songLengthBars() >= 64)
        val audio = mapOf("take.wav" to voiceTake(8))
        repeat(10) { i ->
            val clip = project.vocalClips[i * 7]
            VocalClipEdit.splitAtStep(project, clip,
                VocalClipEdit.startStep(project, clip) + 8.0, 8.0)
        }
        val hook = VocalClipEdit.copyPart(project, project.vocalClips.first(),
            0.0, 8.0, 8.0).clip!!
        repeat(10) { i ->
            assertTrue(VocalClipEdit.pastePart(project, hook,
                project.vocalTracks[i % 3].id, (i * 96).toDouble(),
                VocalClipEdit.PasteMode.values()[i % 3]).ok)
        }
        for (row in project.vocalTracks)
            assertTrue(VocalMusicMatch.apply(project, row, row.preset, row.params).applied)
        assertInvariants(project)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(project.vocalClips.size, loaded.vocalClips.size)
        for (step in listOf(0.0, 256.0, 512.0, 960.0)) {
            val w = Renderer.renderRange(loaded, step, SAMPLE_RATE * 2, audio)
            assertTrue("window $step", w.all { it.isFinite() && abs(it) <= 1.001f })
            assertTrue("window $step non-silent", rmsOf(w) > 0.003)
        }
    }
}
