package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Bunny's Dec 19 end-to-end ask, as one realistic session in order:
 * put a voice in, chop it up, modify it, play it with the music,
 * edit the music, Vocal Music Match, then edit voice + music
 * again — no crashes, works as intended, before she tries it.
 * Plus the same flow stressed long/dense and at the edges.
 * Engine-level (what playback and export both render); her A16
 * finger/ears test is still the device proof.
 */
class EndToEndVoiceMusic326Test {

    // ---------- helpers ----------

    /** Voice-like take: phrase pitch changes, harmonics, breath. */
    private fun voice(seconds: Double = 10.0): FloatArray {
        val phrases = doubleArrayOf(
            293.66, 349.23, 440.0, 523.25, 440.0,
            349.23, 293.66, 220.0, 261.63, 293.66
        )
        return FloatArray((SAMPLE_RATE * seconds).toInt()) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val f = phrases[(t.toInt()).coerceIn(0, phrases.size - 1)]
            val env = 0.75 + 0.25 * sin(2 * PI * 2.0 * t)
            ((sin(2 * PI * f * t) * 0.45 +
                sin(2 * PI * f * 2 * t) * 0.18 +
                sin(2 * PI * f * 3 * t) * 0.07) * env).toFloat()
        }
    }

    private fun channel(
        inst: InstrumentId, notes: List<NoteEvent>,
        tweak: Channel.() -> Unit = {}
    ): Channel {
        val ch = Channel.defaultFor(inst)
        ch.notes.addAll(notes)
        ch.tweak()
        return ch
    }

    /** D-minor grid incl. synth rows, held tone, shaped sounds. */
    private fun musicProject(bpm: Double = 120.0): Project {
        val channels = mutableListOf(
            channel(InstrumentId.KICK,
                (0 until 64 step 4).map { NoteEvent(it.toDouble(), 1.0, 36, 1f) }),
            channel(InstrumentId.SNARE,
                (4 until 64 step 8).map { NoteEvent(it.toDouble(), 1.0, 38, 0.9f) }),
            channel(InstrumentId.HAT,
                (0 until 64 step 2).map { NoteEvent(it.toDouble(), 0.5, 42, 0.5f) }),
            channel(InstrumentId.HK_ROLLING_BASS,
                (0 until 64 step 2).map {
                    NoteEvent(it.toDouble(), 2.0, if (it % 16 == 12) 41 else 38, 0.9f)
                }) {
                volume = 0.9f; cutoff = 0.9f; reverbSend = 0.35f
                delaySend = 0.25f; shape.distortion = 0.4f
            },
            channel(InstrumentId.LEAD,
                listOf(62, 65, 69, 72, 69, 65, 62, 65).mapIndexed { i, midi ->
                    NoteEvent(i * 8.0, 6.0, midi, 0.75f)
                }) {
                volume = 0.8f; cutoff = 0.95f; eqHigh = 0.5f
                reverbSend = 0.5f; delaySend = 0.35f
                shape.glide = 0.3f; shape.detuneWidth = 1.4f
            },
            channel(InstrumentId.PAD,
                listOf(50, 53, 57).map { NoteEvent(0.0, 64.0, it, 0.55f) }) {
                reverbSend = 0.6f; chorusSend = 0.3f
            },
            channel(InstrumentId.PLUCK,
                (0 until 64 step 4).map {
                    NoteEvent(it.toDouble(), 1.5, 74 + (it / 4) % 3 * 3, 0.55f)
                }),
            channel(InstrumentId.POWER_CHORD,
                listOf(NoteEvent(0.0, 16.0, 50, 0.7f),
                    NoteEvent(32.0, 16.0, 53, 0.7f))) {
                shape.distortion = 0.6f; drive = 0.7f
            },
            // Held synth tone bending across the bar.
            channel(InstrumentId.HK_DARK_SUPERSAW,
                listOf(NoteEvent(16.0, 32.0, 57, 0.5f).apply {
                    heldTone = true; heldBendSemitones = 3.0
                    heldBendShape = HeldBendShape.GLIDE
                }))
        )
        val project = Project("E2E", bpm)
        project.patterns.clear()
        project.patterns.add(Pattern("Grid", 64, channels))
        project.blocks.add(Block(0, 0))
        project.blocks.add(Block(0, 4)) // 8 bars = 128 steps
        VocalGridRows.ensure(project)
        for (row in project.vocalRows) {
            row.preset = VocalPreset.CLEAN
            row.params = VocalChain.paramsFor(VocalPreset.CLEAN)
            row.volume = 0.9f
        }
        return project
    }

    private fun clipOn(
        project: Project, rowIndex: Int = 0, startStep: Double = 0.0,
        durationSteps: Double = 64.0, name: String = "Lead voice",
        file: String = "lead.wav"
    ): VocalClip {
        val clip = VocalClip(file, 0, VocalPreset.CLEAN, name = name,
            durationSteps = durationSteps)
        project.vocalClips.add(clip)
        VocalGridRows.moveBlock(project, clip, rowIndex, startStep)
        return clip
    }

    private fun pieces(project: Project, rowIndex: Int = 0) =
        VocalGridRows.clipsOnRow(project, project.vocalRows[rowIndex])
            .sortedBy { it.startStep(project) }

    private fun starts(project: Project, rowIndex: Int = 0) =
        pieces(project, rowIndex).map { it.startStep(project) }

    private fun pieceAt(project: Project, rowIndex: Int, start: Double) =
        pieces(project, rowIndex).first {
            abs(it.startStep(project) - start) < 0.001
        }

    private fun rmsSteps(
        audio: FloatArray, fromStep: Double, toStep: Double,
        bpm: Double = 120.0
    ): Double {
        val secPerStep = 60.0 / bpm / 4.0
        val from = (fromStep * secPerStep * SAMPLE_RATE * 2).toInt()
            .coerceIn(0, audio.size)
        val to = (toStep * secPerStep * SAMPLE_RATE * 2).toInt()
            .coerceIn(from, audio.size)
        return rmsOf(audio.copyOfRange(from, to))
    }

    private fun assertFiniteAudible(audio: FloatArray, what: String) {
        assertTrue("$what empty", audio.isNotEmpty())
        assertTrue("$what not finite", audio.all { it.isFinite() })
        assertTrue("$what silent peak=${peakOf(audio)}", peakOf(audio) > 0.02f)
        assertTrue("$what rms=${rmsOf(audio)}", rmsOf(audio) > 0.005)
    }

    private fun assertInvariants(project: Project) {
        assertTrue(project.vocalClips.size <= VocalClipEdit.MAX_BLOCKS)
        for (clip in project.vocalClips) {
            assertTrue("start ${clip.startStep(project)}",
                clip.startStep(project).isFinite() &&
                    clip.startStep(project) >= 0.0)
            assertTrue("duration ${clip.durationSteps}",
                VocalClipEdit.durationStepsOf(project, clip) > 0.0)
            assertTrue(clip.trimStartSec >= 0.0)
            assertTrue(clip.fadeInSec.isFinite() && clip.fadeInSec >= 0.0)
            assertTrue(clip.fadeOutSec.isFinite() && clip.fadeOutSec >= 0.0)
            assertTrue(clip.takeVolume.isFinite())
            for (layer in clip.effectStack) {
                assertTrue(layer.params.pitchShift.isFinite())
                assertTrue(layer.params.formantShift.isFinite())
                assertTrue(layer.params.distortionAmount.isFinite())
            }
        }
        for (row in project.vocalRows) {
            assertTrue(row.volume.isFinite() && row.speed.isFinite())
            assertTrue(row.params.pitchShift.isFinite())
        }
    }

    private fun playBlocks(
        project: Project, audio: Map<String, FloatArray>,
        mode: PlayMode, seek: Double, blocks: Int,
        patternVocals: Set<Int> = emptySet()
    ): Float {
        val session = RenderSession(project, audio)
        session.mode = mode
        session.patternVocalIndices = patternVocals
        session.seekStep(seek)
        var peak = 0f
        repeat(blocks) {
            val block = session.renderBlock(4096)
            assertTrue(block.all { it.isFinite() })
            peak = maxOf(peak, peakOf(block))
            assertTrue(session.voiceCountForTest() <=
                RenderSession.MAX_VOICES)
        }
        return peak
    }

    // ---------- the session, in Bunny's order ----------

    @Test
    fun bunnySessionVoiceChopModifyMusicMatchEditAgain() {
        val steps = mutableListOf<String>()
        fun step(name: String) { steps.add(name); println("E2E step: $name") }
        val project = musicProject()
        val raw = voice(10.0)
        val rawBefore = raw.copyOf()
        val audio = mutableMapOf("lead.wav" to raw, "harmony.wav" to raw)
        val undo = mutableListOf<String>()
        val redo = mutableListOf<String>()
        fun snapshot() {
            undo.add(ProjectIO.save(project))
            ResourceGuard.trimHistory(undo, redo)
        }
        val musicNotesBefore = project.patterns[0].channels
            .sumOf { it.notes.size }

        step("1 voice in on row 1, harmony on row 2")
        snapshot()
        val lead = clipOn(project, 0, 0.0, 64.0)
        project.vocalRows[1].volume = 0.45f
        val harmony = clipOn(project, 1, 0.0, 32.0, "Harmony", "harmony.wav")
        assertEquals(listOf(0.0), starts(project, 0))
        assertInvariants(project)

        step("2 play voice with music (song + grid cycle)")
        assertTrue(playBlocks(project, audio, PlayMode.SONG, 0.0, 40) > 0.05f)
        assertTrue(playBlocks(project, audio, PlayMode.PATTERN, 0.0, 40,
            setOf(project.vocalClips.indexOf(lead))) > 0.05f)

        step("3 split, copy a part, paste insert / drop-over / overlay")
        snapshot()
        assertTrue(VocalClipEdit.splitAt(project, lead, 32.0).ok)
        val board = VocalClipEdit.copySection(project, lead, 8.0, 16.0)
        assertTrue(board.ok)
        assertTrue(VocalClipEdit.pasteInsert(
            project, board.clip, 0, 64.0).ok)
        assertTrue(VocalClipEdit.pasteOverwrite(
            project, board.clip, 0, 56.0).ok)
        val overlay = VocalClipEdit.pasteOverlay(
            project, board.clip, 0, 64.0)
        assertTrue(overlay.ok)
        assertTrue(overlay.clip!!.fadeInSec > 0.0)
        assertEquals(listOf(0.0, 32.0, 56.0, 64.0, 64.0), starts(project))
        // Vocal edits never touch the music pattern.
        assertEquals(musicNotesBefore, project.patterns[0].channels
            .sumOf { it.notes.size })

        step("4 take a part out (gap), crop + trim + cut-close harmony")
        snapshot()
        assertTrue(VocalClipEdit.deleteSection(
            project, 0, 40.0, 48.0, closeGap = false).ok)
        assertEquals(listOf(0.0, 32.0, 48.0, 56.0, 64.0, 64.0),
            starts(project))
        assertTrue(VocalClipEdit.cropToSection(
            project, harmony, 4.0, 20.0).ok)
        assertTrue(VocalGridRows.trimBlock(harmony,
            harmony.trimStartSec + 0.1, harmony.trimEndSec - 0.1))
        val cut = VocalClipEdit.cutSection(
            project, harmony, 8.0, 12.0, closeGap = true)
        assertTrue(cut.ok)
        assertEquals(listOf(4.0, 8.0), starts(project, 1))
        assertTrue(VocalClipEdit.pasteOverlay(
            project, cut.clip, 2, 16.0).ok)
        assertInvariants(project)

        step("5 edit just a small part: Voice Pitcher/pitch/formant/" +
            "distortion/volume/fades, neighbours unchanged")
        snapshot()
        val rowPitchBefore = project.vocalRows[0].params.pitchShift
        val small = VocalClipEdit.isolateSection(
            project, pieceAt(project, 0, 0.0), 16.0, 24.0)
        assertTrue(small.ok)
        val piece = small.clip!!
        assertTrue(VocalStacks.setLayerPreset(piece, 0,
            VocalPreset.VOICE_PITCHER_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE)))
        assertEquals(5.0, VocalClipEdit.nudgePiecePitch(
            project, piece, 1.0), 0.001) // 4 + 1
        assertEquals(3.0, VocalClipEdit.nudgePieceFormant(
            project, piece, 0.5), 0.001) // 2.5 + 0.5
        VocalClipEdit.setPieceDistortion(project, piece, 0.35f)
        VocalClipEdit.setPieceVolume(piece, 0.55f)
        VocalClipEdit.setFades(project, piece, 0.2, 0.3)
        assertEquals(rowPitchBefore,
            project.vocalRows[0].params.pitchShift, 0.0)
        assertTrue(pieces(project).filter { it !== piece }
            .all { it.effectStack.isEmpty() || it === piece })

        step("6 layers on the piece (add/duplicate/move/bypass/mix) + bake")
        snapshot()
        assertNotNull(VocalStacks.addLayer(piece, VocalPreset.CHOIR))
        assertTrue(VocalStacks.duplicateLayer(piece, 1))
        assertTrue(VocalStacks.setBypass(piece, 2, true))
        assertTrue(VocalStacks.setMix(piece, 1, 0.6f))
        assertTrue(VocalStacks.moveLayer(piece, 1, -1))
        assertTrue(VocalStacks.moveLayer(piece, 0, 1))
        assertEquals(3, piece.effectStack.size)
        val segment = raw.copyOfRange(
            (piece.trimStartSec * SAMPLE_RATE).toInt(),
            (piece.trimEndSec * SAMPLE_RATE).toInt())
        val bakedStereo = VocalStacks.bakeStack(
            segment, piece.effectStack, project.bpm)
        assertFiniteAudible(bakedStereo, "baked piece")
        val bakedMono = FloatArray(bakedStereo.size / 2) { f ->
            (bakedStereo[f * 2] + bakedStereo[f * 2 + 1]) * 0.5f
        }
        audio["baked-piece.wav"] = bakedMono
        val baked = VocalStacks.placeBakedTake(project, piece,
            "baked-piece.wav", bakedStereo.size / 2.0 / SAMPLE_RATE)
        assertTrue(piece.takeMute) // original kept, not doubling
        assertTrue(baked.bakedTake)
        assertEquals(16.0, baked.startStep(project), 0.001)
        assertEquals(0.2, baked.fadeInSec, 0.001)
        assertEquals(0.3, baked.fadeOutSec, 0.001)
        assertTrue("baked duration ${baked.durationSteps}",
            baked.durationSteps >= 8.0)

        step("7 crossfade into the next part")
        snapshot()
        val beforeNext = pieceAt(project, 0, 24.0)
        val cross = VocalClipEdit.crossfadeWithNext(
            project, beforeNext, 0.25)
        assertTrue(cross.ok)
        assertEquals(30.0, cross.clip!!.startStep(project), 0.001)
        assertEquals(0.25, beforeNext.fadeOutSec, 0.001)
        assertEquals(0.25, cross.clip!!.fadeInSec, 0.001)
        assertInvariants(project)
        // The recording itself was never rewritten by any edit.
        assertArrayEquals(rawBefore, raw, 0.0f)

        step("8 Vocal Music Match over the chopped voice")
        snapshot()
        val preMatch = undo.last()
        val countBeforeMatch = project.vocalClips.size
        val analysis = VocalMusicMatch.analyze(project)
        assertEquals("D Minor", analysis.keyName)
        val match = VocalMusicMatch.apply(project)
        assertTrue(match.summary, match.changed)
        assertEquals(countBeforeMatch, project.vocalClips.size)
        assertEquals(2, project.vocalRows[0].params.correctionKey)
        assertEquals(CorrectionScale.MINOR,
            project.vocalRows[0].params.correctionScale)
        assertTrue(project.vocalRows[0].params.correctionStrength >= 0.7f)
        // Crossfade overlap and overlay survive the match.
        assertTrue("starts=${starts(project)}",
            starts(project).any { abs(it - 30.0) < 0.001 })
        assertEquals(2, starts(project).count { it == 64.0 })
        // The small piece keeps its own pitch through the match.
        assertEquals(5.0, piece.effectStack[0].params.pitchShift, 0.001)
        assertInvariants(project)

        step("9 edit the music after the match")
        snapshot()
        val pattern = project.patterns[0]
        val leadCh = pattern.channels.first {
            it.instrument == InstrumentId.LEAD }
        leadCh.notes.removeAll { it.startStep >= 48.0 }
        leadCh.notes.add(NoteEvent(48.0, 6.0, 69, 0.8f))
        leadCh.notes.add(NoteEvent(56.0, 6.0, 65, 0.8f))
        val bassCh = pattern.channels.first {
            it.instrument == InstrumentId.HK_ROLLING_BASS }
        bassCh.shape.distortion = 0.75f
        bassCh.cutoff = 0.7f
        bassCh.volume = 0.8f
        pattern.channels.first { it.instrument == InstrumentId.HAT }
            .notes.removeAll { it.startStep % 8.0 == 6.0 }
        project.swing = 0.08f
        project.masterVolume = 0.85f
        project.automation.add(AutomationLane(4, "volume").apply {
            points.add(AutoPoint(0.0, 0.7f))
            points.add(AutoPoint(64.0, 1.0f))
            points.add(AutoPoint(127.0, 0.8f))
        })

        step("10 render/export windows: voice+music, gap, overlay, baked")
        val full = Engine.renderProject(project, audio)
        assertFiniteAudible(full, "full render")
        assertTrue("early window", rmsSteps(full, 1.0, 7.0) > 0.02)
        assertTrue("late window", rmsSteps(full, 65.0, 71.0) > 0.02)
        val vocalStem = Engine.renderVocalStem(project, audio)
        assertFiniteAudible(vocalStem, "vocal stem")
        val gap = rmsSteps(vocalStem, 44.0, 47.5)
        val kept = rmsSteps(vocalStem, 49.0, 55.0)
        assertTrue("gap $gap kept $kept", kept > gap * 2.5)
        val solo = rmsSteps(vocalStem, 57.0, 63.0)
        val both = rmsSteps(vocalStem, 65.0, 71.0)
        // Limiter ceiling compresses the doubled overlay; it is
        // still plainly louder than the solo piece (clean-ratio
        // proof lives in VocalClipEditTest).
        assertTrue("overlay $both solo $solo", both > solo * 1.02)
        assertTrue("baked window",
            rmsSteps(vocalStem, 17.0, 23.0) > 0.01)

        step("11 edit voice again after match + music edit")
        snapshot()
        val preSecondEdit = undo.last()
        assertTrue(VocalClipEdit.splitAt(
            project, pieceAt(project, 0, 48.0), 52.0).ok)
        val board3 = VocalClipEdit.copySection(
            project, pieceAt(project, 0, 48.0), 48.0, 52.0).clip
        assertTrue(VocalClipEdit.pasteInsert(
            project, board3, 0, 80.0).ok)
        assertTrue(VocalClipEdit.pasteOverwrite(
            project, board3, 0, 88.0).ok)
        assertTrue(VocalClipEdit.pasteOverlay(
            project, board3, 1, 80.0).ok)
        // Close the 84-88 hole: the 88 piece pulls to 84.
        assertTrue(VocalClipEdit.deleteSection(
            project, 0, 84.0, 88.0, closeGap = true).ok)
        assertTrue(starts(project).contains(84.0))
        val small2 = VocalClipEdit.isolateSection(
            project, pieceAt(project, 0, 80.0), 81.0, 83.0)
        assertTrue(small2.ok)
        val piece2 = small2.clip!!
        assertTrue(VocalStacks.setLayerPreset(piece2, 0,
            VocalPreset.VOICE_PITCHER_MASCULINE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_MASCULINE)))
        assertEquals(-5.0, VocalClipEdit.nudgePiecePitch(
            project, piece2, -1.0), 0.001)
        assertEquals(-3.0, VocalClipEdit.nudgePieceFormant(
            project, piece2, -0.5), 0.001)
        VocalClipEdit.setPieceDistortion(project, piece2, 0.5f)
        VocalClipEdit.setPieceVolume(piece2, 0.7f)
        VocalClipEdit.setFades(project, piece2, 0.1, 0.1)
        val cross2 = VocalClipEdit.crossfadeWithNext(
            project, pieceAt(project, 0, 80.0), 0.0625)
        assertTrue(cross2.ok)
        assertEquals(80.5, cross2.clip!!.startStep(project), 0.001)
        assertInvariants(project)
        assertArrayEquals(rawBefore, raw, 0.0f)

        step("12 edit music again, save/load, WAV + MIDI export")
        project.bpm = 124.0
        pattern.channels.first { it.instrument == InstrumentId.KICK }
            .notes.add(NoteEvent(62.0, 1.0, 36, 1f))
        val saved = ProjectIO.save(project)
        val loaded = ProjectIO.load(saved)
        assertEquals(saved, ProjectIO.save(loaded))
        assertEquals(project.vocalClips.size, loaded.vocalClips.size)
        val loadedRender = Engine.renderProject(loaded, audio)
        assertFiniteAudible(loadedRender, "loaded render")
        assertTrue(rmsSteps(loadedRender, 81.0, 87.0, 124.0) > 0.01)
        val wav = WavIO.write(loadedRender)
        val wavBack = WavIO.readFull(wav)
        assertEquals(2, wavBack.channels)
        assertEquals(SAMPLE_RATE, wavBack.sampleRate)
        assertEquals(loadedRender.size, wavBack.samples.size)
        assertFiniteAudible(wavBack.samples, "wav round trip")
        val midi = MidiExport.exportSong(loaded)
        assertTrue(midi.size > 100)
        assertEquals("MThd", String(midi.copyOfRange(0, 4),
            Charsets.US_ASCII))

        step("13 undo second edit + undo match, redo by reloading")
        val undone = ProjectIO.load(preSecondEdit)
        assertEquals(preSecondEdit, ProjectIO.save(undone))
        assertFalse(starts(undone).contains(84.0))
        val unMatched = ProjectIO.load(preMatch)
        assertEquals(preMatch, ProjectIO.save(unMatched))
        assertEquals(0, unMatched.vocalRows[0].params.correctionKey)
        assertTrue(starts(unMatched).any { abs(it - 30.0) < 0.001 })
        // Redo = the saved final song, still renders.
        assertFiniteAudible(
            Engine.renderProject(ProjectIO.load(saved), audio), "redo")

        step("14 loop-region + pattern playback of the final song")
        project.loopRegionOn = true
        project.loopStartStep = 64
        project.loopEndStep = 80
        val session = RenderSession(project, audio)
        session.mode = PlayMode.SONG
        session.loopRegionPlayback = true
        session.seekStep(64.0)
        var peak = 0f
        repeat(300) {
            val block = session.renderBlock(4096)
            assertTrue(block.all { it.isFinite() })
            peak = maxOf(peak, peakOf(block))
        }
        assertTrue(peak > 0.05f)
        assertTrue("playhead ${session.playheadStep}",
            session.playheadStep < 81.0)
        println("E2E session steps=${steps.size} " +
            "clips=${project.vocalClips.size} undoSnapshots=${undo.size}")
        assertEquals(14, steps.size)
    }

    // ---------- match after chopping must not tear the arrangement ----------

    @Test
    fun matchAfterChoppingKeepsPiecesContiguousAndCrossfade() {
        // A 34-step take (near 2 bars) chopped in half, plus a
        // separate later take: tempo fit must land the chopped
        // take on 32 steps with NO hole between its pieces, and
        // must not drag the separate take off its bar.
        val project = musicProject()
        val clip = clipOn(project, 0, 0.0, 34.0)
        assertTrue(VocalClipEdit.splitAt(project, clip, 17.0).ok)
        clipOn(project, 0, 64.0, 34.0, "Later take")
        val result = VocalMusicMatch.apply(project)
        assertTrue(result.changed)
        val row = pieces(project)
        println("match-chop starts=${row.map { it.startStep(project) }} " +
            "durs=${row.map { it.durationSteps }} " +
            "speed=${project.vocalRows[0].speed}")
        assertEquals(0.0, row[0].startStep(project), 0.01)
        assertEquals(row[0].startStep(project) + row[0].durationSteps,
            row[1].startStep(project), 0.01)
        assertEquals(32.0,
            row[1].startStep(project) + row[1].durationSteps, 0.05)
        assertEquals(64.0, row[2].startStep(project), 0.01)
        assertInvariants(project)

        // A deliberate crossfade overlap (fractional start, fades
        // on) is arrangement, not sloppy timing: match keeps it.
        val project2 = musicProject(140.0)
        val a = clipOn(project2, 0, 0.0, 32.0)
        clipOn(project2, 0, 32.0, 32.0, "Next")
        val cross = VocalClipEdit.crossfadeWithNext(project2, a, 0.25)
        assertTrue(cross.ok)
        val overlapStart = cross.clip!!.startStep(project2)
        assertTrue(overlapStart % 1.0 != 0.0)
        VocalMusicMatch.apply(project2)
        assertEquals(overlapStart,
            cross.clip!!.startStep(project2), 0.01)
        assertEquals(0.25, cross.clip!!.fadeInSec, 0.001)
    }

    @Test
    fun bakeAndSeekRespectRowSpeedAfterMatch() {
        // After a tempo fit the row speed is not 1: a baked take
        // must span the steps its audio really occupies at that
        // speed, and seeking into the middle of a sped-up clip
        // must land on the right part of the recording.
        val project = musicProject()
        project.vocalRows[0].speed = 2.0
        val clip = clipOn(project, 0, 16.0, 8.0)
        val baked = VocalStacks.placeBakedTake(
            project, clip, "baked.wav", 2.0)
        // 2 s at 120 BPM = 16 steps of audio; at speed 2 it
        // occupies 8 grid steps, same as the piece it came from.
        assertEquals(8.0, baked.durationSteps, 0.01)
        assertEquals(16.0, baked.startStep(project), 0.001)

        // Seek: first half of the recording sings, second half is
        // silence. Speed 2, 16-step block: step 8 is raw 2.0 s in
        // (the silent half), step 4 is raw 1.0 s (still singing).
        val seekProject = musicProject()
        seekProject.patterns[0].channels.forEach { it.notes.clear() }
        seekProject.vocalRows[0].speed = 2.0
        clipOn(seekProject, 0, 0.0, 16.0, "Seek", "seek.wav")
        val half = FloatArray(SAMPLE_RATE * 4) { i ->
            if (i < SAMPLE_RATE * 2)
                (sin(2 * PI * 330.0 * i / SAMPLE_RATE) * 0.6).toFloat()
            else 0f
        }
        val audio = mapOf("seek.wav" to half)
        fun seekPeak(step: Double): Float {
            val session = RenderSession(seekProject, audio)
            session.mode = PlayMode.SONG
            session.muteInstruments = true
            session.seekStep(step)
            var peak = 0f
            repeat(12) {
                peak = maxOf(peak, peakOf(session.renderBlock(4096)))
            }
            return peak
        }
        assertTrue("seek 4 sings", seekPeak(4.0) > 0.05f)
        assertTrue("seek 8 is the silent half, peak=${seekPeak(8.0)}",
            seekPeak(8.0) < 0.02f)
    }

    // ---------- edges: bad edits change nothing, clamps hold ----------

    @Test
    fun edgeCasesBadEditsChangeNothingAndClampsHold() {
        val project = musicProject()
        val clip = clipOn(project, 0, 0.0, 32.0)
        val before = ProjectIO.save(project)
        val bad = listOf(
            VocalClipEdit.splitAt(project, clip, 0.0),
            VocalClipEdit.splitAt(project, clip, 32.0),
            VocalClipEdit.splitAt(project, clip, Double.NaN),
            VocalClipEdit.splitAt(project, clip, Double.POSITIVE_INFINITY),
            VocalClipEdit.copySection(project, clip, 8.0, 8.0),
            VocalClipEdit.copySection(project, clip, 8.0, 99.0),
            VocalClipEdit.copySection(project, clip, Double.NaN, 8.0),
            VocalClipEdit.cropToSection(project, clip, -4.0, 8.0),
            VocalClipEdit.deleteSection(project, 0, 8.0, 4.0, true),
            VocalClipEdit.deleteSection(project, 99, 4.0, 8.0, false),
            VocalClipEdit.deleteSection(project, 0, -4.0, 8.0, false),
            VocalClipEdit.pasteInsert(project, null, 0, 4.0),
            VocalClipEdit.pasteOverwrite(project, null, 0, 4.0),
            VocalClipEdit.pasteOverlay(project, null, 0, -1.0),
            VocalClipEdit.crossfadeWithNext(project, clip, 0.25),
            VocalClipEdit.isolateSection(project, clip, 30.0, 40.0)
        )
        for (result in bad) {
            assertFalse(result.ok)
            assertTrue(result.error!!.contains("Nothing changed"))
        }
        assertFalse(VocalGridRows.trimBlock(clip, -1.0, 2.0))
        assertFalse(VocalGridRows.trimBlock(clip, 2.0, 1.0))
        assertEquals(before, ProjectIO.save(project))

        // Crossfade must not drag a far-away next take across the
        // song: it says so plainly and changes nothing.
        clipOn(project, 0, 96.0, 16.0, "Chorus")
        val beforeFar = ProjectIO.save(project)
        val far = VocalClipEdit.crossfadeWithNext(project, clip, 0.25)
        assertFalse("far crossfade: ${far.error}", far.ok)
        assertTrue(far.error!!.contains("Nothing changed"))
        assertEquals(beforeFar, ProjectIO.save(project))

        // Extreme / non-finite knob values clamp to finite ranges.
        val piece = VocalClipEdit.isolateSection(
            project, clip, 8.0, 16.0).clip!!
        assertEquals(24.0, VocalClipEdit.setPiecePitch(
            project, piece, 999.0), 0.0)
        assertTrue(VocalClipEdit.setPiecePitch(
            project, piece, Double.NaN).isFinite())
        assertTrue(VocalClipEdit.nudgePieceFormant(
            project, piece, Double.NaN).isFinite())
        assertTrue(VocalClipEdit.setPieceDistortion(
            project, piece, Float.NaN).isFinite())
        assertTrue(VocalClipEdit.setPieceVolume(
            piece, Float.NaN).isFinite())
        VocalClipEdit.setFades(project, piece, Double.NaN, 999.0)
        assertTrue(piece.fadeInSec.isFinite())
        assertTrue(piece.fadeOutSec <=
            VocalClipEdit.durationStepsOf(project, piece) *
                VocalClipEdit.secPerStep(project) + 0.001)
        val nanCross = VocalClipEdit.crossfadeWithNext(
            project, pieceAt(project, 0, 0.0), Double.NaN)
        assertTrue(!nanCross.ok ||
            nanCross.clip!!.startStep(project).isFinite())
        assertInvariants(project)
        assertFiniteAudible(Engine.renderVocalStem(
            project, mapOf("lead.wav" to voice(6.0))), "edge render")

        // Missing recording, silent recording, tiny piece, piece
        // past the song end: render stays finite, music still plays.
        val odd = musicProject()
        clipOn(odd, 0, 0.0, 16.0, "Missing", "gone.wav")
        clipOn(odd, 1, 16.0, 16.0, "Silent", "silent.wav")
        clipOn(odd, 2, 200.0, 0.25, "Tiny far", "silent.wav")
        val oddRender = Engine.renderProject(odd,
            mapOf("silent.wav" to FloatArray(SAMPLE_RATE * 2)))
        assertFiniteAudible(oddRender, "missing/silent render")
    }

    @Test
    fun blockBoundIsHonestForIsolateAndDelete() {
        // At the 1000-block safety bound, an edit that needs a
        // split must refuse plainly — never quietly edit/delete
        // the whole clip instead of the picked part.
        val project = musicProject()
        val clip = clipOn(project, 0, 0.0, 16.0)
        repeat(VocalClipEdit.MAX_BLOCKS - 1) { i ->
            clipOn(project, 1, (i % 64) * 2.0, 1.0, "Filler $i")
        }
        assertEquals(VocalClipEdit.MAX_BLOCKS, project.vocalClips.size)
        val isolate = VocalClipEdit.isolateSection(
            project, clip, 0.0, 8.0)
        assertFalse("isolate at bound: ${isolate.error}", isolate.ok)
        assertTrue(clip.effectStack.isEmpty())
        assertEquals(16.0, clip.durationSteps, 0.0)
        val delete = VocalClipEdit.deleteSection(
            project, 0, 4.0, 8.0, closeGap = false)
        assertFalse("delete at bound: ${delete.error}", delete.ok)
        assertTrue(project.vocalClips.contains(clip))
        assertEquals(16.0, clip.durationSteps, 0.0)
        assertEquals(VocalClipEdit.MAX_BLOCKS, project.vocalClips.size)
    }

    // ---------- Voice Pitcher every preset on a small part ----------

    @Test
    fun voicePitcherEveryPresetBakesFiniteOnSmallPart() {
        val segment = voice(1.0)
        for (preset in VoicePitcher.PRESETS) {
            val params = VocalChain.paramsFor(preset)
            assertTrue(preset.name, params.pitchShift.isFinite())
            assertTrue(preset.name, params.formantShift.isFinite())
            val layer = VocalEffectLayer(preset.displayName, preset, params)
            val baked = VocalStacks.bakeStack(segment, listOf(layer), 120.0)
            assertFiniteAudible(baked, "pitcher ${preset.name}")
        }
        // Direction sanity: feminine up, masculine down, together.
        val fem = VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE)
        val masc = VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_MASCULINE)
        assertTrue(fem.pitchShift > 0 && fem.formantShift > 0)
        assertTrue(masc.pitchShift < 0 && masc.formantShift < 0)
        assertTrue(VoicePitcher.CONTROLS.containsAll(
            listOf("pitch", "formant", "breathiness", "mix")))
    }

    // ---------- random edit stress with match + music edits ----------

    @Test
    fun randomSessionStressWithMatchMusicEditsSaveLoad() {
        val project = musicProject(140.0)
        clipOn(project, 0, 0.0, 64.0)
        clipOn(project, 1, 16.0, 48.0, "Harmony", "harmony.wav")
        val audio = mapOf("lead.wav" to voice(10.0),
            "harmony.wav" to voice(10.0))
        val random = Random(32619)
        var board: VocalClip? = null
        var okOps = 0
        repeat(500) { i ->
            val rowIndex = random.nextInt(3)
            val rowPieces = pieces(project, rowIndex)
            if (rowPieces.isEmpty()) {
                clipOn(project, rowIndex, random.nextInt(0, 96).toDouble(),
                    16.0, "Again $i")
            } else {
                val clip = rowPieces[random.nextInt(rowPieces.size)]
                val start = clip.startStep(project)
                val length = VocalClipEdit.durationStepsOf(project, clip)
                val from = start + length * 0.25
                val to = start + length * 0.75
                val result = when (random.nextInt(10)) {
                    0 -> VocalClipEdit.splitAt(project, clip,
                        start + length / 2)
                    1 -> VocalClipEdit.copySection(project, clip, from, to)
                        .also { if (it.ok) board = it.clip }
                    2 -> VocalClipEdit.pasteInsert(project, board,
                        rowIndex, random.nextInt(0, 112).toDouble())
                    3 -> VocalClipEdit.pasteOverwrite(project, board,
                        rowIndex, random.nextInt(0, 112).toDouble())
                    4 -> VocalClipEdit.pasteOverlay(project, board,
                        rowIndex, random.nextInt(0, 112).toDouble())
                    5 -> VocalClipEdit.deleteSection(project, rowIndex,
                        from, to, random.nextBoolean())
                    6 -> VocalClipEdit.cutSection(project, clip, from, to,
                        random.nextBoolean())
                        .also { if (it.ok) board = it.clip }
                    7 -> {
                        val piece = VocalClipEdit.isolateSection(
                            project, clip, from, to)
                        if (piece.ok) {
                            VocalClipEdit.nudgePiecePitch(project,
                                piece.clip!!, random.nextInt(-6, 7).toDouble())
                            VocalClipEdit.nudgePieceFormant(project,
                                piece.clip!!, random.nextInt(-3, 4).toDouble())
                            VocalClipEdit.setPieceVolume(piece.clip!!,
                                random.nextFloat() * 1.2f)
                            VocalClipEdit.setFades(project, piece.clip!!,
                                0.1, 0.1)
                        }
                        piece
                    }
                    8 -> VocalClipEdit.crossfadeWithNext(project, clip, 0.2)
                    else -> VocalClipEdit.cropToSection(
                        project, clip, from, to)
                }
                if (result.ok) okOps++
            }
            if (project.vocalClips.size > 280) {
                // Keep the stress about editing, not about
                // rendering a thousand stacked playbacks.
                VocalClipEdit.deleteSection(
                    project, random.nextInt(3), 0.0, 64.0, true)
            }
            if (i % 100 == 99) {
                // Match + a music edit in the middle of the chaos,
                // then save/load and render what she would hear.
                VocalMusicMatch.apply(project)
                val ch = project.patterns[0].channels[
                    random.nextInt(project.patterns[0].channels.size)]
                ch.volume = (0.5f + random.nextFloat() * 0.5f)
                ch.shape.distortion = random.nextFloat() * 0.8f
                val loaded = ProjectIO.load(ProjectIO.save(project))
                assertEquals(project.vocalClips.size,
                    loaded.vocalClips.size)
                assertFiniteAudible(Engine.renderVocalStem(
                    loaded, audio), "stress vocal stem $i")
            }
            assertInvariants(project)
        }
        println("random stress okOps=$okOps/500 " +
            "clips=${project.vocalClips.size}")
        assertTrue("most ops should land: $okOps", okOps > 300)
        assertTrue(playBlocks(project, audio, PlayMode.SONG,
            0.0, 160) > 0.02f)
    }

    // ---------- long / complex / dense synth + edited voice ----------

    @Test
    fun longComplexDenseSynthWithEditedVoiceStress() {
        // 8 sections x 64 steps, repeated to 64 bars at 150 BPM
        // (~102 s), dense synth rows, held tones, automation, and
        // a chopped/overlaid/layered voice all through it.
        val project = Project("Long E2E", 150.0)
        project.patterns.clear()
        val instruments = listOf(
            InstrumentId.KICK, InstrumentId.SNARE, InstrumentId.HAT,
            InstrumentId.HK_ROLLING_BASS, InstrumentId.EBM_BASS,
            InstrumentId.LEAD, InstrumentId.HK_AGGRO_LEAD,
            InstrumentId.PAD, InstrumentId.CHOIR, InstrumentId.PLUCK,
            InstrumentId.POWER_CHORD, InstrumentId.PALM_MUTE,
            InstrumentId.HK_DARK_SUPERSAW, InstrumentId.ACID_BASS,
            InstrumentId.TRANCE_LEAD, InstrumentId.BELL,
            InstrumentId.DARK_PIANO, InstrumentId.HK_HORROR_PAD,
            InstrumentId.FM_GROWL, InstrumentId.SQUARE_LEAD,
            InstrumentId.OPEN_HAT, InstrumentId.CLAP,
            InstrumentId.INDUSTRIAL, InstrumentId.CATHEDRAL_CHOIR
        )
        for (section in 0 until 8) {
            val root = 38 + (section % 4) * 2
            val channels = instruments.mapIndexed { row, inst ->
                val notes = when {
                    inst.isDrum -> (0 until 64 step 2).map {
                        NoteEvent(it.toDouble(), 0.5, 36, 0.8f)
                    }
                    inst.category == InstrumentCategory.PADS ->
                        listOf(root + 12, root + 15, root + 19).map {
                            NoteEvent(0.0, 64.0, it, 0.5f)
                        }
                    row % 5 == 0 -> listOf(
                        NoteEvent(0.0, 64.0, root + 24, 0.5f).apply {
                            heldTone = true
                            heldBendSemitones =
                                if (section % 2 == 0) 5.0 else -4.0
                            heldBendShape = HeldBendShape.WOBBLE
                        })
                    else -> (0 until 64 step 2).map {
                        NoteEvent(it.toDouble(), 2.0,
                            root + 12 + (it / 2 + row) % 12, 0.65f)
                    }
                }
                channel(inst, notes) {
                    shape.distortion = 0.5f; drive = 0.6f
                    reverbSend = 0.35f; delaySend = 0.2f
                }
            }.toMutableList()
            project.patterns.add(Pattern("Section ${section + 1}",
                64, channels))
        }
        var bar = 0
        repeat(2) {
            for (section in 0 until 8) {
                project.blocks.add(Block(section, bar)); bar += 4
            }
        }
        assertEquals(64, bar)
        for (lane in 0 until 8) {
            project.automation.add(AutomationLane(lane,
                listOf("volume", "tone", "distortion",
                    "reverb", "delay")[lane % 5]).apply {
                for (point in 0 until 32) {
                    points.add(AutoPoint(point * 32.0,
                        0.3f + (point % 7) * 0.1f))
                }
            })
        }
        VocalGridRows.ensure(project)
        for (row in project.vocalRows) {
            row.preset = VocalPreset.CLEAN
            row.params = VocalChain.paramsFor(VocalPreset.CLEAN)
        }
        // Edited voice through the whole song: chop, paste the
        // hook everywhere, overlay, pitch a piece, match.
        val audio = mutableMapOf("lead.wav" to voice(10.0))
        val lead = clipOn(project, 0, 0.0, 64.0)
        val hook = VocalClipEdit.copySection(
            project, lead, 8.0, 24.0).clip
        for (at in 64 until 1024 step 64) {
            assertTrue(VocalClipEdit.pasteInsert(
                project, hook, 0, at.toDouble()).ok)
            assertTrue(VocalClipEdit.pasteOverlay(
                project, hook, 1, at.toDouble()).ok)
        }
        val piece = VocalClipEdit.isolateSection(
            project, pieceAt(project, 0, 128.0), 132.0, 140.0).clip!!
        VocalStacks.setLayerPreset(piece, 0,
            VocalPreset.VOICE_PITCHER_AGGROTECH,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_AGGROTECH))
        VocalClipEdit.setFades(project, piece, 0.15, 0.15)
        assertTrue(VocalMusicMatch.apply(project).changed)
        assertInvariants(project)
        val notes = project.patterns.sumOf { p ->
            p.channels.sumOf { it.notes.size } }
        println("long stress bars=$bar notes=$notes " +
            "clips=${project.vocalClips.size} " +
            "jsonKB=${ProjectIO.save(project).length / 1024}")

        // Play 30 s of it in blocks: finite, audible, capped.
        val session = RenderSession(project, audio)
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.seekStep(0.0)
        var peak = 0f
        var maxVoices = 0
        var maxPlaybacks = 0
        val started = System.nanoTime()
        repeat(SAMPLE_RATE * 30 / 4096) {
            val block = session.renderBlock(4096)
            assertTrue(block.all { it.isFinite() })
            peak = maxOf(peak, peakOf(block))
            maxVoices = maxOf(maxVoices, session.voiceCountForTest())
            maxPlaybacks = maxOf(maxPlaybacks,
                session.playbackCountForTest())
        }
        val ms = (System.nanoTime() - started) / 1_000_000
        println("long stress 30s peak=$peak maxVoices=$maxVoices " +
            "maxPlaybacks=$maxPlaybacks renderMs=$ms")
        assertTrue(peak > 0.05f)
        assertTrue(maxVoices <= RenderSession.MAX_VOICES)
        assertTrue("playbacks $maxPlaybacks",
            maxPlaybacks <= project.vocalClips.size + 2)
        // Save/load the monster and render its tail window.
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(project.vocalClips.size, loaded.vocalClips.size)
        assertTrue(playBlocks(loaded, audio, PlayMode.SONG,
            900.0, 60) > 0.02f)

        // Dense layered synth on its own: many live notes, song
        // offline render + MIDI, voices capped.
        val player = SynthPlayer()
        player.voiceCap = 24
        val layered = LayeredPresets.byName(
            LayeredPresets.ALL.first().name)
        for (midi in 36..84 step 2) {
            player.noteOn(layered, midi, 0.9f)
        }
        val synthOut = FloatArray(4096 * 2)
        var synthPeak = 0f
        repeat(40) {
            synthOut.fill(0f)
            player.renderInto(synthOut, 4096)
            assertTrue(synthOut.all { it.isFinite() })
            synthPeak = maxOf(synthPeak, peakOf(synthOut))
            assertTrue(player.activeVoiceCount() <= 24)
        }
        assertTrue(synthPeak > 0.02f)
        player.allNotesOff()
        val song = SynthSong("E2E synth", SynthPresets.byName(
            SynthPresets.ALL.first().name),
            (0 until 64 step 2).map {
                SynthNote(50 + it % 12, it.toDouble(), 2.0, 0.9f)
            }.toMutableList(), bpm = 150.0, lengthSteps = 64,
            layered = layered)
        assertFiniteAudible(player.renderSongOffline(song),
            "synth song offline")
        assertTrue(player.midiBytes(song).size > 100)
        val songRoundTrip = SynthSongIO.decodeSongs(
            SynthSongIO.encodeSongs(listOf(song)))
        assertEquals(1, songRoundTrip.size)
        assertEquals(song.notes.size, songRoundTrip[0].notes.size)
    }

    // ---------- DJ decks: load everything she made, play, mix ----------

    private fun clickTrack(bpm: Double, seconds: Double = 8.0): FloatArray {
        val out = FloatArray((SAMPLE_RATE * seconds).toInt() * 2)
        val beatFrames = (SAMPLE_RATE * 60.0 / bpm).toInt()
        var frame = 0
        while (frame < out.size / 2) {
            for (i in 0 until 1200) {
                if (frame + i < out.size / 2) {
                    val v = (sin(2 * PI * 180.0 * i / SAMPLE_RATE) *
                        0.8 * (1.0 - i / 1200.0)).toFloat()
                    out[(frame + i) * 2] = v
                    out[(frame + i) * 2 + 1] = v
                }
            }
            frame += beatFrames
        }
        return out
    }

    @Test
    fun djLoadsEveryKindPlaysBothCrossfadesScratchesSyncs() {
        // The song she just made in the DAW, with chopped voice.
        val project = musicProject(128.0)
        clipOn(project, 0, 0.0, 64.0)
        val audio = mapOf("lead.wav" to voice(10.0))
        val songBefore = ProjectIO.save(project)

        // Load each kind the picker offers.
        val currentSong = DjTracks.fromSong(project, audio)
        assertEquals(DjSourceKind.CURRENT_SONG, currentSong.kind)
        assertEquals(128.0, currentSong.bpm!!, 0.01)
        assertFiniteAudible(currentSong.stereo, "dj current song")
        val savedProject = ProjectIO.load(songBefore)
        val savedSong = DjTracks.fromSong(savedProject, audio,
            kind = DjSourceKind.SAVED_SONG)
        assertEquals(DjSourceKind.SAVED_SONG, savedSong.kind)
        val vocal = DjTracks.fromVocal("Lead take.wav", voice(4.0))
        assertEquals(DjSourceKind.VOCAL, vocal.kind)
        val exportWav = WavIO.write(clickTrack(120.0))
        val export = DjTracks.fromWavBytes(
            "Export.wav", exportWav, DjSourceKind.EXPORT)
        assertEquals(DjSourceKind.EXPORT, export.kind)
        assertNotNull("export bpm estimated", export.bpm)
        assertEquals(120.0, export.bpm!!, 6.0)
        val sample = DjTracks.fromStereo(
            "sample.wav", clickTrack(140.0, 4.0), DjSourceKind.SAMPLE)
        val clip = DjTracks.fromStereo(
            "loop.wav", clickTrack(100.0, 4.0), DjSourceKind.CLIP)
        val recent = DjTracks.fromStereo(
            "recent.wav", clickTrack(128.0, 4.0), DjSourceKind.RECENT)
        for (track in listOf(vocal, export, sample, clip, recent)) {
            assertFiniteAudible(track.stereo, "dj ${track.kind}")
            assertTrue(track.describe().contains(track.name))
        }
        // Library ordering: this song first, recent last.
        val items = DjLibrary.ordered(listOf(
            DjLibraryItem("r", DjSourceKind.RECENT),
            DjLibraryItem("v", DjSourceKind.VOCAL),
            DjLibraryItem("now", DjSourceKind.CURRENT_SONG),
            DjLibraryItem("e", DjSourceKind.EXPORT),
            DjLibraryItem("s", DjSourceKind.SAVED_SONG),
            DjLibraryItem("sample", DjSourceKind.SAMPLE)
        ))
        assertEquals(
            listOf(DjSourceKind.CURRENT_SONG, DjSourceKind.SAVED_SONG,
                DjSourceKind.VOCAL, DjSourceKind.EXPORT,
                DjSourceKind.SAMPLE, DjSourceKind.RECENT),
            items.map { it.kind })
        assertEquals(DjSourceKind.VOCAL,
            DjLibrary.kindForFolder("vocals", "take.wav"))
        assertEquals(DjSourceKind.EXPORT,
            DjLibrary.kindForFolder("exports", "song.wav"))
        assertTrue(DjLibrary.isDeckAudio("song.mp3"))
        assertFalse(DjLibrary.isDeckAudio("song.json"))

        // Play both decks, crossfade A -> both -> B.
        val mixer = DjMixer()
        mixer.deckA.load(currentSong)
        mixer.deckB.load(export)
        assertTrue(mixer.deckA.play())
        assertTrue(mixer.deckB.play())
        mixer.crossfader = -1f
        val onlyA = mixer.renderBlock(8192)
        assertFiniteAudible(onlyA, "dj only A")
        val posA = mixer.deckA.positionFrames
        assertTrue(posA > 0)
        mixer.crossfader = 0f
        assertFiniteAudible(mixer.renderBlock(8192), "dj both")
        mixer.crossfader = 1f
        // B alone now: A still advances (it is playing), mix hears B.
        val onlyB = mixer.renderBlock(8192)
        assertFiniteAudible(onlyB, "dj only B")
        assertTrue(mixer.deckA.positionFrames > posA)
        val (gainA, gainB) = mixer.crossfadeGains()
        assertEquals(0f, gainA, 0.001f)
        assertEquals(1f, gainB, 0.001f)

        // Cue / set cue / pause / stop / seek / nudge / loop.
        mixer.deckA.seekSeconds(2.0)
        mixer.deckA.setCueHere()
        mixer.deckA.seekSeconds(5.0)
        assertTrue(mixer.deckA.cueButton()) // playing -> cue + pause
        assertFalse(mixer.deckA.playing)
        assertEquals(2.0, mixer.deckA.positionSec, 0.05)
        assertTrue(mixer.deckA.cueButton()) // paused -> play from cue
        assertTrue(mixer.deckA.playing)
        mixer.deckA.nudgeSeconds(5.0)
        assertEquals(7.0, mixer.deckA.positionSec, 0.1)
        mixer.deckA.nudgeSeconds(-100.0)
        assertEquals(0.0, mixer.deckA.positionSec, 0.01)
        mixer.deckA.pause()
        val heldPos = mixer.deckA.positionFrames
        mixer.renderBlock(4096)
        assertEquals(heldPos, mixer.deckA.positionFrames, 0.0)
        mixer.deckA.stop()
        assertEquals(2.0, mixer.deckA.positionSec, 0.05)

        // Tempo / pitch / EQ / filter / volume all audible + finite.
        mixer.deckA.play()
        mixer.crossfader = -1f
        val plain = DjMixer.rms(mixer.renderBlock(16384))
        mixer.deckA.tempoPercent = 25.0
        assertEquals(160.0, mixer.deckA.effectiveBpm!!, 1.0)
        mixer.deckA.pitchSemitones = 5.0
        mixer.deckA.eqLowDb = -24f
        mixer.deckA.eqMidDb = 6f
        mixer.deckA.eqHighDb = -12f
        mixer.deckA.filter = -0.8f
        val shaped = mixer.renderBlock(16384)
        assertFiniteAudible(shaped, "dj shaped")
        assertTrue(abs(DjMixer.rms(shaped) - plain) > 0.001)
        mixer.deckA.filter = 0.8f
        assertFiniteAudible(mixer.renderBlock(16384), "dj highpass")
        mixer.deckA.volume = 0f
        val silent = mixer.renderBlock(16384)
        assertTrue("volume 0 rms=${DjMixer.rms(silent)}",
            DjMixer.rms(silent) < 0.01)
        mixer.deckA.volume = 0.9f
        mixer.deckA.filter = 0f
        mixer.deckA.eqLowDb = 0f; mixer.deckA.eqMidDb = 0f
        mixer.deckA.eqHighDb = 0f; mixer.deckA.pitchSemitones = 0.0
        mixer.deckA.tempoPercent = 0.0

        // Bend + scratch (forwards, backwards, release).
        mixer.deckA.seekSeconds(4.0)
        mixer.deckA.bendFactor = 0.5
        val beforeBend = mixer.deckA.positionFrames
        mixer.renderBlock(4800)
        val bentAdvance = mixer.deckA.positionFrames - beforeBend
        assertEquals(2400.0, bentAdvance, 50.0)
        mixer.deckA.bendFactor = 1.0
        mixer.deckA.pause()
        mixer.deckA.scratchVelocity = -2.0
        val beforeScratch = mixer.deckA.positionFrames
        val scratchAudio = mixer.renderBlock(4800)
        assertTrue(scratchAudio.all { it.isFinite() })
        assertTrue(mixer.deckA.positionFrames < beforeScratch - 9000)
        mixer.deckA.scratchVelocity = 3.0
        mixer.renderBlock(4800)
        assertTrue(mixer.deckA.positionFrames > beforeScratch)
        mixer.deckA.scratchVelocity = null
        val afterScratch = mixer.deckA.positionFrames
        mixer.renderBlock(4800)
        assertEquals(afterScratch, mixer.deckA.positionFrames, 0.0)

        // Sync B (120) to A (128), then honest unknown-BPM refusal.
        val syncWords = mixer.deckB.syncTo(mixer.deckA)
        assertTrue(syncWords, syncWords.contains("synced"))
        assertEquals(128.0, mixer.deckB.effectiveBpm!!, 2.0)
        val vocalDeck = DjDeck("Deck A")
        vocalDeck.load(vocal)
        val noSync = vocalDeck.syncTo(mixer.deckA)
        assertTrue(noSync.contains("Nothing changed"))
        assertEquals(0.0, vocalDeck.tempoPercent, 0.0)

        // Loop wraps; without loop the deck stops at the end.
        val loopMixer = DjMixer()
        loopMixer.deckA.load(DjTracks.fromStereo(
            "short.wav", clickTrack(120.0, 1.0), DjSourceKind.CLIP))
        loopMixer.deckA.loop = true
        loopMixer.deckA.play()
        repeat(30) { loopMixer.renderBlock(8192) }
        assertTrue(loopMixer.deckA.playing)
        loopMixer.deckA.loop = false
        repeat(30) { loopMixer.renderBlock(8192) }
        assertFalse(loopMixer.deckA.playing)

        // Empty deck: every control is a plain no-op, no crash.
        val empty = DjMixer()
        assertFalse(empty.deckA.play())
        assertFalse(empty.deckA.cueButton())
        empty.deckA.seekFraction(0.5)
        empty.deckA.nudgeSeconds(5.0)
        empty.deckA.scratchVelocity = Double.NaN
        assertTrue(empty.renderBlock(4096).all { it == 0f })
        // Non-finite knobs clamp.
        mixer.deckA.tempoPercent = Double.NaN
        mixer.deckA.pitchSemitones = Double.POSITIVE_INFINITY
        mixer.deckA.volume = Float.NaN
        mixer.crossfader = Float.NaN
        assertTrue(mixer.deckA.tempoPercent.isFinite())
        assertTrue(mixer.deckA.pitchSemitones.isFinite())
        assertTrue(mixer.deckA.volume.isFinite())
        assertTrue(mixer.crossfader.isFinite())
        assertTrue(DjMixer.CONTROLS.containsAll(listOf(
            "exitDj", "loadDeckA", "loadDeckB", "crossfader",
            "scratchPlatterA", "scratchPlatterB", "syncA", "syncB")))

        // DJ use never touched the DAW song.
        assertEquals(songBefore, ProjectIO.save(project))
        println("DJ kinds loaded, crossfade/cue/scratch/sync ok")
    }

    @Test
    fun djIsolatedFromDawPlaybackExportSaveAndExitRestores() {
        // Together with the DAW: decks mix over song playback;
        // separate: song/vocals/export/save are byte-identical
        // whether or not she DJed, and stopping decks restores
        // exactly the DAW render.
        val project = musicProject(140.0)
        val lead = clipOn(project, 0, 0.0, 64.0)
        assertTrue(VocalClipEdit.splitAt(project, lead, 32.0).ok)
        val audio = mapOf("lead.wav" to voice(10.0))
        val savedBefore = ProjectIO.save(project)
        val dawBefore = Engine.renderProject(project, audio)
        assertFiniteAudible(dawBefore, "daw before dj")

        val mixer = DjMixer()
        mixer.deckA.load(DjTracks.fromSong(project, audio))
        mixer.deckB.load(DjTracks.fromVocal("Lead take.wav", voice(6.0)))
        mixer.deckA.play(); mixer.deckB.play()
        mixer.crossfader = 0.3f
        // Mix DJ over a DAW block the way AudioPlayer does.
        val session = RenderSession(project, audio)
        session.mode = PlayMode.SONG
        session.seekStep(0.0)
        val dawBlock = session.renderBlock(8192)
        val dawBlockCopy = dawBlock.copyOf()
        mixer.renderInto(dawBlock, 8192)
        assertTrue(dawBlock.all { it.isFinite() })
        assertTrue("dj audible over daw",
            DjMixer.rms(dawBlock) != DjMixer.rms(dawBlockCopy))
        // Scratch + crossfade + tempo while DAW plays on.
        mixer.deckB.scratchVelocity = -3.0
        mixer.renderInto(session.renderBlock(4096), 4096)
        mixer.deckB.scratchVelocity = null
        mixer.crossfader = -1f
        mixer.deckA.tempoPercent = 10.0
        mixer.renderInto(session.renderBlock(4096), 4096)

        // Exit DJ (stop both): DAW state exactly as before.
        mixer.stopBoth()
        assertFalse(mixer.anyPlaying)
        assertEquals(savedBefore, ProjectIO.save(project))
        val dawAfter = Engine.renderProject(
            ProjectIO.load(savedBefore), audio)
        assertEquals(dawBefore.size, dawAfter.size)
        assertEquals(rmsOf(dawBefore), rmsOf(dawAfter), 0.001)
        // Export after DJing still works and hears the song.
        val wav = WavIO.write(dawAfter)
        assertFiniteAudible(WavIO.readFull(wav).samples, "export after dj")
        assertTrue(MidiExport.exportSong(project).size > 100)
        // Save/load after DJing round-trips.
        assertEquals(savedBefore,
            ProjectIO.save(ProjectIO.load(savedBefore)))
        // Decks still hold their tracks after exit/re-enter.
        assertNotNull(mixer.deckA.track)
        assertNotNull(mixer.deckB.track)
        assertTrue(mixer.deckA.play())
        assertFiniteAudible(mixer.renderBlock(8192), "dj re-enter")
    }
}
