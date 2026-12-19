package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

/**
 * 3.26 end-to-end scenario, the way Bunny will actually use it:
 * put a voice in over music, chop it up, copy/paste parts
 * (insert / replace / layer over), take parts out, trim, give
 * one small part its own effects (Voice Pitcher pitch/formant),
 * layer effects and bake, Vocal Music Match, edit the MUSIC
 * after the match, edit the voice AGAIN, then play / render /
 * export and check the audio is finite, bounded, non-silent
 * where the voice should be and quiet where a gap was left.
 * Save/load round-trip and Undo (snapshot restore) included.
 * Plus edge cases (empty, reversed, out-of-range, paste past
 * the end, delete everything, absurd paste squares) and stress
 * (rapid random ops, a long complex song).
 *
 * 120 BPM: one step = 0.125 s, 16 steps = 1 bar = 2 s.
 * The simulated voice is 8 one-second phrases at rising pitches,
 * so every second of the take is recognisably different audio.
 */
class EndToEndVoiceMusic326Test {

    // ---------- helpers ----------

    private fun voiceTake(seconds: Int = 8): FloatArray {
        val freqs = listOf(220.0, 262.0, 294.0, 330.0,
            349.0, 392.0, 440.0, 494.0)
        val n = seconds * SAMPLE_RATE
        return FloatArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val phrase = minOf(seconds - 1, t.toInt())
            val hz = freqs[phrase % freqs.size]
            val inPhrase = t - phrase
            // Little breath gap at each phrase edge, like singing.
            val env = when {
                inPhrase < 0.05 -> inPhrase / 0.05
                inPhrase > 0.92 -> (1.0 - inPhrase) / 0.08
                else -> 1.0
            } * (0.8 + 0.2 * sin(2 * PI * 5.0 * t))
            ((sin(2 * PI * hz * t) * 0.55 +
                sin(2 * PI * hz * 2 * t) * 0.22 +
                sin(2 * PI * hz * 3.01 * t) * 0.10) * env * 0.6).toFloat()
        }
    }

    /** D minor music, 32-step pattern placed at bars 1 and 3. */
    private fun songWithMusic(): Project {
        val pattern = Pattern("Verse", 32)
        val kick = pattern.channel(InstrumentId.KICK)
        for (s in 0 until 32 step 4) kick.notes.add(NoteEvent(s.toDouble(), 1.0, 36, 0.9f))
        val snare = pattern.channel(InstrumentId.SNARE)
        for (s in listOf(4, 12, 20, 28)) snare.notes.add(NoteEvent(s.toDouble(), 1.0, 38, 0.8f))
        val hat = pattern.channel(InstrumentId.HAT)
        for (s in 0 until 32 step 2) hat.notes.add(NoteEvent(s.toDouble(), 0.5, 42, 0.5f))
        val bass = pattern.channel(InstrumentId.BASS)
        bass.cutoff = 0.4f; bass.volume = 0.9f
        for (s in 0 until 32 step 2) {
            bass.notes.add(NoteEvent(s.toDouble(), 1.5,
                if (s % 16 == 14) 41 else 38, 0.9f)) // D, touch of F
        }
        val pad = pattern.channel(InstrumentId.PAD)
        pad.cutoff = 0.35f; pad.shape.tone = -0.4f
        pad.reverbSend = 0.5f; pad.delaySend = 0.1f; pad.chorusSend = 0.4f
        pad.volume = 0.55f
        for (midi in listOf(50, 53, 57)) pad.notes.add(NoteEvent(0.0, 32.0, midi, 0.7f))
        val lead = pattern.channel(InstrumentId.LEAD)
        lead.cutoff = 0.5f; lead.reverbSend = 0.25f
        lead.delaySend = 0.3f; lead.chorusSend = 0.25f; lead.volume = 0.6f
        val melody = listOf(62, 65, 67, 69, 72, 74, 72, 69,
            65, 67, 69, 65, 62, 60, 62, 65)
        for ((i, midi) in melody.withIndex()) {
            lead.notes.add(NoteEvent(i * 2.0, 1.8, midi, 0.8f))
        }
        val project = Project(
            name = "E2E voice+music", bpm = 120.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0), Block(0, 2))
        )
        VocalGridRows.ensureDefaultRows(project)
        return project
    }

    private fun addVoice(
        project: Project, row: Int = 0, startStep: Double = 0.0,
        durationSteps: Double = 64.0, file: String = "take.wav",
        trimStart: Double = 0.0, trimEnd: Double = 8.0
    ): VocalClip {
        val track = project.vocalTracks[row]
        val clip = VocalClip(
            file, 0, track.preset, 0.85f, track.params.copy(),
            trackId = track.id, durationSteps = durationSteps,
            trimStartSec = trimStart, trimEndSec = trimEnd
        )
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

    private fun notesOf(project: Project) =
        project.patterns.map { p ->
            p.channels.map { ch -> ch.notes.map { Triple(it.startStep, it.midi, it.lengthSteps) } }
        }

    /** RMS of interleaved stereo between two seconds. */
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
        assertTrue("$what bounded peak ${peakOf(audio)}", peakOf(audio) <= 1.001f)
        assertTrue("$what non-silent rms ${rmsOf(audio)}", rmsOf(audio) > 0.005)
    }

    private fun assertInvariants(project: Project) {
        for (clip in project.vocalClips) {
            assertTrue("clip on a real row",
                project.vocalTracks.any { it.id == clip.trackId })
            val start = VocalClipEdit.startStep(project, clip)
            assertTrue("start finite >= 0: $start", start.isFinite() && start >= 0.0)
            assertTrue("duration positive finite: ${clip.durationSteps}",
                clip.durationSteps.isFinite() && clip.durationSteps > 0.0)
            assertTrue("trim sane ${clip.trimStartSec}..${clip.trimEndSec}",
                clip.trimStartSec.isFinite() && clip.trimStartSec >= 0.0 &&
                    clip.trimEndSec > clip.trimStartSec)
            assertTrue("fades sane", clip.fadeInSec in 0.0..30.0 &&
                clip.fadeOutSec in 0.0..30.0)
            assertTrue("volume sane", clip.volume in 0f..1.5f)
        }
    }

    // ---------- the full scenario ----------

    @Test
    fun voiceInChopModifyMatchEditMusicEditVoiceAgainExport() {
        val project = songWithMusic()
        val take = voiceTake(8)
        val takeBefore = take.copyOf()
        val audio = mutableMapOf("take.wav" to take)
        val undo = mutableListOf<String>()
        fun snapshot() { undo.add(ProjectIO.save(project)) }

        // 1) Voice in, placed on the grid with the music.
        snapshot()
        val whole = addVoice(project)
        assertEquals(listOf(0.0), starts(project, 0))
        assertEquals(4, project.songLengthBars())
        // Play with music: first 2 seconds, voice + music together.
        val played = Renderer.renderRange(project, 0.0, SAMPLE_RATE * 2, audio)
        assertGoodAudio(played, "play voice+music")
        assertTrue("voice heard in bar 1", windowRms(played, 0.2, 1.8) > 0.01)
        val musicOnly = Engine.renderMusicStem(project, audio)
        assertGoodAudio(musicOnly, "music stem before edits")
        val notesBeforeChop = notesOf(project)

        // 2) Chop it up: cut at the playhead, then at a chosen square.
        snapshot()
        val secondHalf = VocalClipEdit.splitAtPlayhead(project, whole, 16.0, 8.0)
        assertTrue(secondHalf.problem ?: "", secondHalf.ok)
        val third = VocalClipEdit.splitAtStep(project, secondHalf.clip!!, 32.0, 8.0)
        assertTrue(third.ok)
        assertEquals(listOf(0.0, 16.0, 32.0), starts(project, 0))

        // 3) Trim/crop and put squares back (audio stays in place).
        val first = at(project, 0, 0.0)
        assertTrue(VocalClipEdit.trimClipSteps(project, first, 4.0, 0.0, 8.0).ok)
        assertEquals(4.0, VocalClipEdit.startStep(project, first), 0.001)
        assertEquals(0.5, first.trimStartSec, 0.001)
        assertTrue(VocalClipEdit.trimClipSteps(project, first, -4.0, 0.0, 8.0).ok)
        assertEquals(0.0, VocalClipEdit.startStep(project, first), 0.001)
        val last = at(project, 0, 32.0)
        assertTrue(VocalClipEdit.trimClipSteps(project, last, 0.0, 8.0, 8.0).ok)
        assertEquals(24.0, last.durationSteps, 0.001)
        assertTrue(VocalClipEdit.trimClipSteps(project, last, 0.0, -4.0, 8.0).ok)
        assertEquals(28.0, last.durationSteps, 0.001) // 32..60, gap 60..64
        assertEquals(7.5, last.trimEndSec, 0.001)

        // 4) Copy just a certain part (squares 5..12 of clip at 16).
        val middle = at(project, 0, 16.0)
        val part = VocalClipEdit.copyPart(project, middle, 4.0, 12.0, 8.0)
        assertTrue(part.ok)
        val copied = part.clip!!
        assertEquals(8.0, copied.durationSteps, 0.001)
        assertEquals(2.5, copied.trimStartSec, 0.001)
        assertEquals(3.5, copied.trimEndSec, 0.001)
        assertEquals(3, project.vocalClips.size) // copy alone changes nothing

        // 5) Paste INSERT past the end of the song (extends it).
        snapshot()
        val inserted = VocalClipEdit.pastePart(project, copied,
            project.vocalTracks[0].id, 64.0, VocalClipEdit.PasteMode.INSERT)
        assertTrue(inserted.problem ?: "", inserted.ok)
        assertEquals(listOf(0.0, 16.0, 32.0, 64.0), starts(project, 0))
        assertTrue("song grew past 4 bars", project.songLengthBars() >= 5)

        // 6) Paste OVERWRITE: drop the part over squares 8..16.
        val overwritten = VocalClipEdit.pastePart(project, copied,
            project.vocalTracks[0].id, 8.0, VocalClipEdit.PasteMode.OVERWRITE)
        assertTrue(overwritten.ok)
        assertEquals(listOf(0.0, 8.0, 16.0, 32.0, 64.0), starts(project, 0))
        assertEquals(8.0, at(project, 0, 0.0).durationSteps, 0.001)
        assertEquals(2.5, at(project, 0, 8.0).trimStartSec, 0.001)

        // 7) Paste OVERLAY on another row with crossfade fades: both play.
        val overlaid = VocalClipEdit.pastePart(project, copied,
            project.vocalTracks[1].id, 40.0, VocalClipEdit.PasteMode.OVERLAY,
            fadeInSec = 0.5, fadeOutSec = 0.5)
        assertTrue(overlaid.ok)
        assertEquals(listOf(40.0), starts(project, 1))
        assertTrue(VocalClipEdit.setClipVolume(project, overlaid.clip!!, 0.6f).ok)
        // Nothing on row 1 (row index 0) moved or vanished.
        assertEquals(listOf(0.0, 8.0, 16.0, 32.0, 64.0), starts(project, 0))

        // 8) Take a part out, leave a gap (clip 32..60, out 40..48).
        val gapResult = VocalClipEdit.deletePart(
            project, at(project, 0, 32.0), 8.0, 16.0, closeGap = false, 8.0)
        assertTrue(gapResult.ok)
        assertEquals(listOf(0.0, 8.0, 16.0, 32.0, 48.0, 64.0), starts(project, 0))
        assertEquals(listOf(40.0), starts(project, 1)) // other row unmoved

        // 9) Take a part out, close the gap (clip 16..32, out 20..24):
        // tail joins at 20, later row-0 clips pull 4 squares earlier,
        // the overlay row and the music never move.
        val closeResult = VocalClipEdit.deletePart(
            project, at(project, 0, 16.0), 4.0, 8.0, closeGap = true, 8.0)
        assertTrue(closeResult.ok)
        assertEquals(listOf(0.0, 8.0, 16.0, 20.0, 28.0, 44.0, 60.0), starts(project, 0))
        assertEquals(listOf(40.0), starts(project, 1))
        assertEquals("pattern only changes by hand", notesBeforeChop, notesOf(project))

        // 10) Edit a small part: squares 20..24 get Voice Pitcher
        // Feminine as OWN effects; pitch/formant/volume/fades of
        // just that part; the rest keeps the row sound.
        snapshot()
        val pitcherParams = VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE)
        val edited = VocalClipEdit.editPartOwnEffects(
            project, at(project, 0, 20.0), 0.0, 4.0,
            VocalPreset.VOICE_PITCHER_FEMININE, pitcherParams, audioSeconds = 8.0)
        assertTrue(edited.problem ?: "", edited.ok)
        val ownPart = edited.clip!!
        assertTrue(ownPart.ownEffects)
        assertEquals(20.0, VocalClipEdit.startStep(project, ownPart), 0.001)
        ownPart.params.pitchShift = 6.0
        ownPart.params.formantShift = 8.0
        ownPart.params.correctionStrength = 0.8f
        ownPart.params.correctionKey = 2 // D
        ownPart.params.correctionMinor = true
        assertTrue(VocalClipEdit.setFades(project, ownPart, 0.25, 0.25).ok)
        assertTrue(VocalClipEdit.setClipVolume(project, ownPart, 0.7f).ok)
        assertEquals(listOf(0.0, 8.0, 16.0, 20.0, 24.0, 28.0, 44.0, 60.0),
            starts(project, 0))
        assertTrue(project.vocalClips.filter { it !== ownPart && it.trackId ==
            project.vocalTracks[0].id }.none { it.ownEffects })

        // 11) Layer effects on the row + bake. Row panel change must
        // shape the row clips and leave the own-effects part alone.
        val row0 = project.vocalTracks[0]
        assertTrue(VocalStack.addLayer(row0.effectStack, "Scream",
            VocalPreset.HELLEKTRO_SCREAM,
            VocalChain.paramsFor(VocalPreset.HELLEKTRO_SCREAM)))
        assertTrue(VocalStack.addLayer(row0.effectStack, "Cathedral",
            VocalPreset.GOTH_CATHEDRAL,
            VocalChain.paramsFor(VocalPreset.GOTH_CATHEDRAL)))
        VocalGridRows.applyPanelSettings(project, row0,
            VocalPreset.HELLEKTRO_SCREAM,
            VocalChain.paramsFor(VocalPreset.HELLEKTRO_SCREAM))
        assertEquals(VocalPreset.VOICE_PITCHER_FEMININE, ownPart.preset)
        assertEquals(6.0, ownPart.params.pitchShift, 0.001)
        assertTrue(at(project, 0, 0.0).effectStack.size == 2)
        // Bake the copied phrase through the stack into a new take;
        // original recording untouched, then layer+bake again.
        val phrase = take.copyOfRange(
            (2.5 * SAMPLE_RATE).toInt(), (3.5 * SAMPLE_RATE).toInt())
        val phraseBefore = phrase.copyOf()
        val bakedStereo = VocalStack.bake(phrase, row0.effectStack, 120.0)
        assertGoodAudio(bakedStereo, "baked stack")
        assertArrayEquals(phraseBefore, phrase, 0f)
        val bakedMono = VocalStack.mixDown(bakedStereo)
        val rebaked = VocalStack.mixDown(VocalStack.bake(bakedMono,
            listOf(VocalEffectLayer("Pitcher",
                VocalPreset.VOICE_PITCHER_FEMININE,
                VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE))), 120.0))
        assertTrue(rebaked.all { it.isFinite() && abs(it) <= 1.001f })
        assertTrue(rmsOf(rebaked) > 0.003)
        // Put the baked take on row 3 in the 36..44 gap.
        audio["baked.wav"] = bakedMono
        addVoice(project, row = 2, startStep = 36.0, durationSteps = 8.0,
            file = "baked.wav", trimStart = 0.0, trimEnd = 1.0)
        assertInvariants(project)

        // Play/render before the match: voice where placed, quiet
        // in the deliberate 56..60 gap (7.0..7.5 s).
        val vocalBeforeMatch = Engine.renderVocalStem(project, audio)
        assertGoodAudio(vocalBeforeMatch, "vocal stem before match")
        assertTrue("voice at start", windowRms(vocalBeforeMatch, 0.2, 0.9) > 0.01)
        assertTrue("overlay+baked region sounds",
            windowRms(vocalBeforeMatch, 4.7, 5.4) > 0.005)
        // The 56..60 gap holds only scream/cathedral echo tail
        // (measured rms ~0.16 — cathedral delay is loud). The
        // dry proof below that the edited-out region is really
        // silent, with no echo to fill it, is the definitive one.
        assertTrue("gap 56..60 bounded echo: ${windowRms(vocalBeforeMatch, 7.05, 7.45)}",
            windowRms(vocalBeforeMatch, 7.05, 7.45) < 0.3)
        assertTrue("inserted part at 60..68 sounds",
            windowRms(vocalBeforeMatch, 7.7, 8.3) > 0.005)

        // 12) Vocal Music Match on the chopped row. Chops sit on
        // beats, so the arrangement must survive; match layer goes
        // on top of the scream/cathedral layers, key = D minor.
        project.loopRegionOn = true
        project.loopRegionStartStep = 0
        project.loopRegionEndStep = 64
        row0.offsetMs = 60.0
        row0.volume = 0.4f
        snapshot()
        val preMatchJson = undo.last()
        val startsPreMatch = starts(project, 0)
        val match = VocalMusicMatch.apply(project, row0, row0.preset, row0.params)
        assertTrue(match.reason, match.applied)
        assertEquals(2, match.profile!!.keyRoot) // D
        assertTrue(match.profile.minor)
        assertEquals(startsPreMatch, starts(project, 0))
        assertEquals(0.0, row0.offsetMs, 0.001)
        assertTrue("level lifted toward music", row0.volume > 0.4f)
        assertEquals(3, row0.effectStack.size)
        assertEquals("Vocal Music Match", row0.effectStack.last().name)
        assertEquals(2, row0.effectStack.last().params.correctionKey)
        assertTrue(row0.effectStack.last().params.correctionMinor)
        // Own-effects part keeps its own sound through the match;
        // plain row clips carry the matched stack.
        assertEquals(VocalPreset.VOICE_PITCHER_FEMININE, ownPart.preset)
        assertEquals(3, at(project, 0, 0.0).effectStack.size)
        assertEquals("music untouched by match", notesBeforeChop, notesOf(project))
        assertInvariants(project)

        // 13) Edit the MUSIC after the match, by hand: new lead
        // notes, a bass change, hat muted, channel tweaks.
        val pattern = project.patterns[0]
        val lead = pattern.channel(InstrumentId.LEAD)
        lead.notes.add(NoteEvent(30.0, 2.0, 74, 0.9f))
        lead.notes.removeAll { it.startStep == 0.0 }
        pattern.channel(InstrumentId.BASS).notes
            .first { it.startStep == 0.0 }.midi = 50 // D3 octave up
        pattern.channel(InstrumentId.HAT).mute = true
        pattern.channel(InstrumentId.PAD).volume = 0.7f
        pattern.channel(InstrumentId.LEAD).cutoff = 0.7f
        assertEquals("voice arrangement unmoved by music edit",
            startsPreMatch, starts(project, 0))
        assertNotEquals(notesBeforeChop, notesOf(project))

        // 14) Edit the voice AGAIN after match + music edit.
        snapshot()
        // Split the inserted part, copy a piece of the 44..56 clip
        // and layer it over 56..64 with a crossfade.
        assertTrue(VocalClipEdit.splitAtStep(
            project, at(project, 0, 60.0), 64.0, 8.0).ok)
        val hook = VocalClipEdit.copyPart(
            project, at(project, 0, 44.0), 0.0, 8.0, 8.0).clip!!
        val hookPaste = VocalClipEdit.pastePart(project, hook,
            project.vocalTracks[1].id, 56.0, VocalClipEdit.PasteMode.OVERLAY,
            fadeInSec = 0.4, fadeOutSec = 0.4)
        assertTrue(hookPaste.ok)
        // Take the second half of the first clip out (gap 4..8),
        // crop the next clip's start by 2 squares (starts at 10).
        assertTrue(VocalClipEdit.deletePart(
            project, at(project, 0, 0.0), 4.0, 8.0, closeGap = false, 8.0).ok)
        assertTrue(VocalClipEdit.trimClipSteps(
            project, at(project, 0, 8.0), 2.0, 0.0, 8.0).ok)
        assertEquals(10.0, VocalClipEdit.startStep(project,
            VocalGridRows.blocksOnRow(project, row0.id)[1]), 0.001)
        // Tweak the own-effects part again, and give the 28..36
        // clip its own effects then hand it back to the row.
        ownPart.params.pitchShift = 5.0
        ownPart.params.formantShift = 7.0
        val handBack = VocalClipEdit.setOwnEffects(
            project, at(project, 0, 28.0), true)
        assertTrue(handBack.ok)
        assertTrue(at(project, 0, 28.0).ownEffects)
        assertTrue(VocalClipEdit.setOwnEffects(
            project, at(project, 0, 28.0), false).ok)
        assertFalse(at(project, 0, 28.0).ownEffects)
        assertEquals(3, at(project, 0, 28.0).effectStack.size)
        assertInvariants(project)
        assertArrayEquals("original take never changed", takeBefore, take, 0f)

        // 15) Save / load round-trip of the whole edited song.
        val json = ProjectIO.save(project)
        val loaded = ProjectIO.load(json)
        assertEquals(json, ProjectIO.save(loaded))
        assertEquals(project.vocalClips.size, loaded.vocalClips.size)
        assertEquals(3, loaded.vocalTracks[0].effectStack.size)
        assertTrue(loaded.vocalClips.any {
            it.ownEffects && it.preset == VocalPreset.VOICE_PITCHER_FEMININE })
        assertTrue(loaded.vocalClips.any { it.fadeInSec == 0.4 })
        assertInvariants(loaded)

        // 16) Undo: restore the pre-match snapshot in place (loop
        // region included), then redo back to the final song.
        project.loopRegionOn = false
        project.loopRegionStartStep = 16
        project.loopRegionEndStep = 32
        assertTrue(GridClipboard.restore(project, preMatchJson))
        assertEquals(2, project.vocalTracks[0].effectStack.size)
        assertEquals(60.0, project.vocalTracks[0].offsetMs, 0.001)
        assertTrue("undo restores loop region", project.loopRegionOn)
        assertEquals(0, project.loopRegionStartStep)
        assertEquals(64, project.loopRegionEndStep)
        assertTrue(GridClipboard.restore(project, json))
        assertEquals(json, ProjectIO.save(project))
        // App-style undo (load the snapshot as the project) agrees.
        val undone = ProjectIO.load(undo.first())
        assertTrue("first snapshot was before the voice went in",
            undone.vocalClips.isEmpty())

        // 17) Play / render / export the final song.
        val full = Engine.renderProject(project, audio)
        assertGoodAudio(full, "final full render")
        val vocalStem = Engine.renderVocalStem(project, audio)
        val musicStem = Engine.renderMusicStem(project, audio)
        val rowStem = Engine.renderVocalTrackStem(project, row0.id, audio)
        assertEquals(full.size, vocalStem.size)
        assertEquals(full.size, musicStem.size)
        assertEquals(full.size, rowStem.size)
        assertGoodAudio(vocalStem, "final vocal stem")
        assertGoodAudio(musicStem, "final music stem")
        assertGoodAudio(rowStem, "final row-1 vocal stem")
        // Expected windows: voice at 0..4 (0..0.5 s), quiet gap
        // 4..10 squares (0.5..1.25 s), hook overlay at 56 (7 s).
        assertTrue("voice starts the song",
            windowRms(vocalStem, 0.05, 0.45) > 0.01)
        assertTrue("edited-out gap bounded echo: ${windowRms(vocalStem, 0.65, 1.1)}",
            windowRms(vocalStem, 0.65, 1.1) < 0.3)
        // Dry proof of the arrangement: same song, effects
        // stripped, so no echo tail can fill the edited-out gap.
        val dry = ProjectIO.load(json)
        fun dryParams() = VocalChain.paramsFor(VocalPreset.CLEAN).apply {
            cluster = 0f; grit = 0f; metal = 0f; space = 0f
            monster = 0f; words = 1f; pitchShift = 0.0
            formantShift = 0.0; correctionStrength = 0f
            reverbAmount = 0f; delayAmount = 0f; chorusAmount = 0f
            ringModAmount = 0f; bitcrushAmount = 0f; normalize = false
        }
        for (track in dry.vocalTracks) {
            track.preset = VocalPreset.CLEAN
            track.params = dryParams()
            track.effectStack.clear()
            track.speed = 1.0; track.offsetMs = 0.0
        }
        for (clip in dry.vocalClips) {
            clip.preset = VocalPreset.CLEAN
            clip.params = dryParams()
            clip.effectStack.clear()
            clip.ownEffects = false
        }
        val dryStem = Engine.renderVocalStem(dry, audio)
        assertTrue("dry voice at start",
            windowRms(dryStem, 0.05, 0.45) > 0.01)
        assertTrue("dry edited-out gap is silent: " +
            "${windowRms(dryStem, 0.65, 1.1)}",
            windowRms(dryStem, 0.65, 1.1) <
                windowRms(dryStem, 0.05, 0.45) * 0.25)
        assertTrue("dry hook sounds near the end",
            windowRms(dryStem, 7.2, 7.9) > 0.005)
        assertTrue("hook sounds near the end",
            windowRms(vocalStem, 7.2, 7.9) > 0.005)
        assertTrue("music plays under the voice",
            windowRms(full, 0.2, 1.8) > windowRms(vocalStem, 0.2, 1.8) * 0.5)
        // Export WAV bytes and read them back.
        val wav = WavIO.write(full)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        val readBack = WavIO.readFull(wav)
        assertEquals(2, readBack.channels)
        assertEquals(SAMPLE_RATE, readBack.sampleRate)
        assertEquals(full.size, readBack.samples.size)
        assertTrue(readBack.samples.all { it.isFinite() && abs(it) <= 1.0f })
        assertTrue(rmsOf(readBack.samples) > 0.005)
        // MIDI export of the edited music also works.
        val midi = MidiExport.exportSong(project)
        assertTrue(midi.size > 14)
        assertEquals("MThd", String(midi, 0, 4, Charsets.US_ASCII))
    }

    // ---------- edge cases ----------

    @Test
    fun edgeCasesEmptyReversedOutOfRangePastePastEndDeleteAll() {
        val project = songWithMusic()
        val audio = mapOf("take.wav" to voiceTake(4))
        // Empty: no voice yet — render is music only, match on an
        // empty row still applies cleanly, edits refuse plainly.
        assertGoodAudio(Engine.renderProject(project, audio), "music-only render")
        val emptyMatch = VocalMusicMatch.apply(project, project.vocalTracks[0],
            VocalPreset.CLEAN, VocalChain.paramsFor(VocalPreset.CLEAN))
        assertTrue(emptyMatch.reason, emptyMatch.applied)
        val detached = VocalClip("take.wav", 0, VocalPreset.CLEAN,
            trackId = project.vocalTracks[0].id, durationSteps = 32.0,
            trimStartSec = 0.0, trimEndSec = 4.0)
        val before = ProjectIO.save(project)
        assertFalse(VocalClipEdit.copyPart(project, detached, 0.0, 8.0, 4.0).ok)
        assertFalse(VocalClipEdit.deletePart(project, detached, 0.0, 8.0, true, 4.0).ok)
        assertFalse(VocalClipEdit.splitAtStep(project, detached, 8.0, 4.0).ok)
        assertFalse(VocalClipEdit.trimClipSteps(project, detached, 1.0, 0.0, 4.0).ok)
        assertFalse(VocalClipEdit.setFades(project, detached, 0.5, 0.5).ok)
        assertEquals(before, ProjectIO.save(project))

        val clip = addVoice(project, durationSteps = 32.0, trimEnd = 4.0)
        val withClip = ProjectIO.save(project)
        // Reversed / empty / NaN / out-of-range parts: refused, no change.
        for ((a, b) in listOf(16.0 to 8.0, 8.0 to 8.0, -4.0 to 8.0,
            32.0 to 40.0, Double.NaN to 8.0, 0.0 to Double.NaN)) {
            assertFalse("copy $a..$b",
                VocalClipEdit.copyPart(project, clip, a, b, 4.0).ok)
            assertFalse("delete $a..$b",
                VocalClipEdit.deletePart(project, clip, a, b, true, 4.0).ok)
            assertFalse("edit $a..$b", VocalClipEdit.editPartOwnEffects(
                project, clip, a, b, VocalPreset.ROBOT,
                VocalChain.paramsFor(VocalPreset.ROBOT), audioSeconds = 4.0).ok)
        }
        assertFalse(VocalClipEdit.splitAtStep(project, clip, 0.0, 4.0).ok)
        assertFalse(VocalClipEdit.splitAtStep(project, clip, 32.0, 4.0).ok)
        assertFalse(VocalClipEdit.splitAtPlayhead(
            project, clip, Double.POSITIVE_INFINITY, 4.0).ok)
        assertFalse(VocalClipEdit.trimClipSteps(project, clip, 32.0, 0.0, 4.0).ok)
        assertFalse(VocalClipEdit.trimClipSteps(
            project, clip, Double.NEGATIVE_INFINITY, 0.0, 4.0).ok)
        assertFalse(VocalClipEdit.trimClipSteps(
            project, clip, 0.0, Double.NEGATIVE_INFINITY, 0.0).ok)
        assertFalse(VocalClipEdit.setFades(project, clip, -1.0, 0.0).ok)
        assertFalse(VocalClipEdit.setClipVolume(project, clip, Float.NaN).ok)
        assertEquals(withClip, ProjectIO.save(project))

        // Paste problems: empty part, missing row, negative/NaN/
        // infinite/absurd squares — all refused with no change, so
        // a typed square can never make export try to render an
        // enormous song.
        val part = VocalClipEdit.copyPart(project, clip, 0.0, 8.0, 4.0).clip!!
        val emptyPart = part.copy().apply { durationSteps = 0.0; trimEndSec = trimStartSec }
        for (mode in VocalClipEdit.PasteMode.values()) {
            assertFalse(VocalClipEdit.pastePart(project, emptyPart,
                project.vocalTracks[0].id, 0.0, mode).ok)
            assertFalse(VocalClipEdit.pastePart(project, part,
                99999, 0.0, mode).ok)
            for (dest in listOf(-1.0, Double.NaN,
                Double.POSITIVE_INFINITY, 1_000_000.0)) {
                val r = VocalClipEdit.pastePart(project, part,
                    project.vocalTracks[0].id, dest, mode)
                assertFalse("paste $mode at $dest: ${r.problem}", r.ok)
            }
        }
        assertEquals(withClip, ProjectIO.save(project))

        // Paste reasonably past the end works in every mode and
        // the song/render grow to include it.
        for ((i, mode) in VocalClipEdit.PasteMode.values().withIndex()) {
            val r = VocalClipEdit.pastePart(project, part,
                project.vocalTracks[i].id, 96.0 + i * 16.0, mode)
            assertTrue("$mode past end: ${r.problem}", r.ok)
        }
        assertInvariants(project)
        val grown = Engine.renderVocalStem(project, audio)
        assertGoodAudio(grown, "vocal stem after paste past end")
        assertTrue("pasted voice sounds past the old end",
            windowRms(grown, 12.2, 12.9) > 0.003)

        // Delete everything, piece by piece, then render silence
        // on the vocal stem while the music still plays.
        var guard = 0
        while (project.vocalClips.isNotEmpty() && guard++ < 50) {
            val c = project.vocalClips.first()
            val dur = VocalClipEdit.durationSteps(project, c, 4.0)
            val r = VocalClipEdit.deletePart(
                project, c, 0.0, dur, closeGap = true, 4.0)
            assertTrue(r.problem ?: "", r.ok)
        }
        assertTrue(project.vocalClips.isEmpty())
        val silentVocals = Engine.renderVocalStem(project, audio)
        assertTrue(silentVocals.all { it.isFinite() })
        assertTrue("no voice left: rms ${rmsOf(silentVocals)}",
            rmsOf(silentVocals) < 0.0005)
        assertGoodAudio(Engine.renderProject(project, audio),
            "music still plays after deleting all voice")
        // Save/load the emptied song.
        assertEquals(ProjectIO.save(project),
            ProjectIO.save(ProjectIO.load(ProjectIO.save(project))))
    }

    @Test
    fun closeGapPullsLaterOverlayOnSameRowEarlier() {
        // An overlay clip starting after the removed part (but
        // before the edited clip ends) is part of "the rest of
        // the row" and must pull earlier with the tail, keeping
        // its place relative to the tail.
        val project = songWithMusic()
        val main = addVoice(project, durationSteps = 64.0)
        addVoice(project, startStep = 40.0, durationSteps = 16.0,
            file = "take.wav", trimStart = 0.0, trimEnd = 2.0)
        addVoice(project, row = 1, startStep = 40.0, durationSteps = 16.0,
            trimStart = 0.0, trimEnd = 2.0)
        val r = VocalClipEdit.deletePart(
            project, main, 8.0, 16.0, closeGap = true, 8.0)
        assertTrue(r.problem ?: "", r.ok)
        // Head 0..8, tail 8..56, same-row overlay 40 -> 32,
        // other row stays at 40.
        assertEquals(listOf(0.0, 8.0, 32.0), starts(project, 0))
        assertEquals(listOf(40.0), starts(project, 1))
        assertInvariants(project)
    }

    @Test
    fun matchTempoFitScalesEveryClipOnTheRow() {
        // Two takes both a touch long for 2 bars: the tempo fit
        // must shrink every block on the row by the same ratio,
        // not just the longest, or joins/gaps break.
        val project = songWithMusic()
        val row = project.vocalTracks[0]
        addVoice(project, startStep = 0.0, durationSteps = 33.6, trimEnd = 8.0)
        addVoice(project, startStep = 32.0, durationSteps = 33.6, trimEnd = 8.0)
        val result = VocalMusicMatch.apply(project, row, row.preset, row.params)
        assertTrue(result.reason, result.applied)
        assertEquals(1.05, row.speed, 0.001)
        val durations = VocalGridRows.blocksOnRow(project, row.id)
            .map { it.durationSteps }
        assertEquals(listOf(32.0, 32.0), durations.map { (it * 1000).roundToInt() / 1000.0 })
        assertEquals(listOf(0.0, 32.0), starts(project, 0))
    }

    // ---------- stress ----------

    @Test
    fun stressRapidRandomOpsStaySaneAndRenderable() {
        val project = songWithMusic()
        val audio = mapOf("take.wav" to voiceTake(8),
            "baked.wav" to voiceTake(2))
        addVoice(project)
        addVoice(project, row = 1, startStep = 16.0, durationSteps = 32.0,
            trimEnd = 4.0)
        val random = Random(3262026)
        val presets = listOf(VocalPreset.CLEAN, VocalPreset.ROBOT,
            VocalPreset.VOICE_PITCHER_FEMININE, VocalPreset.HELLEKTRO_SCREAM,
            VocalPreset.GOTH_CATHEDRAL, VocalPreset.CHOIR)
        var okOps = 0
        var refusedOps = 0
        val started = System.nanoTime()
        repeat(300) { i ->
            if (project.vocalClips.isEmpty()) {
                addVoice(project, row = random.nextInt(3),
                    startStep = (random.nextInt(8) * 8).toDouble(),
                    durationSteps = 32.0, trimEnd = 4.0)
            }
            val clip = project.vocalClips[random.nextInt(project.vocalClips.size)]
            val dur = VocalClipEdit.durationSteps(project, clip, 8.0)
            val a = random.nextDouble(0.0, maxOf(1.0, dur))
            val b = a + random.nextDouble(0.5, 16.0)
            val result: VocalClipEdit.Result = when (random.nextInt(9)) {
                0 -> VocalClipEdit.splitAtStep(project, clip,
                    VocalClipEdit.startStep(project, clip) + a, 8.0)
                1 -> {
                    val part = VocalClipEdit.copyPart(project, clip, a, b, 8.0)
                    if (part.ok) VocalClipEdit.pastePart(project, part.clip!!,
                        project.vocalTracks[random.nextInt(3)].id,
                        (random.nextInt(24) * 4).toDouble(),
                        VocalClipEdit.PasteMode.values()[random.nextInt(3)],
                        fadeInSec = random.nextDouble(0.0, 0.5),
                        fadeOutSec = random.nextDouble(0.0, 0.5))
                    else part
                }
                2 -> VocalClipEdit.deletePart(project, clip, a, b,
                    closeGap = random.nextBoolean(), 8.0)
                3 -> VocalClipEdit.trimClipSteps(project, clip,
                    random.nextInt(-2, 4).toDouble(),
                    random.nextInt(-2, 4).toDouble(), 8.0)
                4 -> {
                    val preset = presets[random.nextInt(presets.size)]
                    VocalClipEdit.editPartOwnEffects(project, clip, a, b,
                        preset, VocalChain.paramsFor(preset), audioSeconds = 8.0)
                }
                5 -> VocalClipEdit.setFades(project, clip,
                    random.nextDouble(0.0, 1.0), random.nextDouble(0.0, 1.0))
                6 -> VocalClipEdit.setClipVolume(project, clip,
                    random.nextFloat() * 1.2f)
                7 -> VocalClipEdit.setOwnEffects(project, clip,
                    random.nextBoolean())
                else -> {
                    // Occasionally match a row mid-chaos.
                    val row = project.vocalTracks[random.nextInt(3)]
                    val m = VocalMusicMatch.apply(
                        project, row, row.preset, row.params)
                    if (m.applied) {
                        // Free a layer so matching can happen again.
                        if (row.effectStack.size > 2) {
                            VocalStack.removeLayer(row.effectStack, 0)
                        }
                        VocalClipEdit.Result(null, clip)
                    } else VocalClipEdit.Result(m.reason)
                }
            }
            if (result.ok) okOps++ else refusedOps++
            if (i % 25 == 24) {
                assertInvariants(project)
                // Music pattern never touched by voice ops/match.
                assertEquals(notesOf(songWithMusic()), notesOf(project))
            }
            // Keep the pile bounded like a real song would be.
            while (project.vocalClips.size > 80) {
                project.vocalClips.removeAt(
                    random.nextInt(project.vocalClips.size))
            }
        }
        assertTrue("many ops landed: ok=$okOps refused=$refusedOps", okOps > 150)
        assertInvariants(project)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(project.vocalClips.size, loaded.vocalClips.size)
        assertInvariants(loaded)
        // Render windows at the start/middle/end of the chaos.
        for (step in listOf(0.0, 32.0, 64.0)) {
            val window = Renderer.renderRange(
                loaded, step, SAMPLE_RATE, audio)
            assertTrue(window.all { it.isFinite() && abs(it) <= 1.001f })
        }
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertTrue("stress took ${elapsedMs}ms", elapsedMs < 120_000)
    }

    @Test
    fun stressLongComplexSongMatchEditRenderWindows() {
        // Long complex song: 8 patterns, 64 bars of blocks, dense
        // notes, 90 voice clips across 3 rows, then chop/match/
        // edit and render windows (not one giant export).
        val project = Project(name = "Long complex", bpm = 140.0)
        val melody = listOf(62, 65, 67, 69, 72, 74, 69, 65)
        for (p in 0 until 8) {
            val pattern = Pattern("P$p", 32)
            for (s in 0 until 32 step 4) {
                pattern.channel(InstrumentId.KICK)
                    .notes.add(NoteEvent(s.toDouble(), 1.0, 36, 0.9f))
            }
            for (s in 0 until 32 step 2) {
                pattern.channel(InstrumentId.BASS)
                    .notes.add(NoteEvent(s.toDouble(), 1.5, 38, 0.9f))
                pattern.channel(InstrumentId.HAT)
                    .notes.add(NoteEvent(s.toDouble(), 0.5, 42, 0.4f))
            }
            for ((i, midi) in melody.withIndex()) {
                pattern.channel(InstrumentId.LEAD).notes.add(
                    NoteEvent(i * 4.0, 3.0, midi + (p % 3), 0.7f))
            }
            for (midi in listOf(50, 53, 57)) {
                pattern.channel(InstrumentId.PAD)
                    .notes.add(NoteEvent(0.0, 32.0, midi, 0.6f))
            }
            project.patterns.add(pattern)
        }
        project.patterns.removeAt(0) // drop the default empty pattern
        for (bar in 0 until 64 step 2) {
            project.blocks.add(Block((bar / 2) % 8, bar))
        }
        VocalGridRows.ensureDefaultRows(project)
        for (i in 0 until 90) {
            addVoice(project, row = i % 3,
                startStep = (i * 11 % 1000 / 4 * 4).toDouble(),
                durationSteps = 16.0, trimStart = (i % 4).toDouble(),
                trimEnd = (i % 4).toDouble() + 2.0)
        }
        assertEquals(90, project.vocalClips.size)
        assertTrue(project.songLengthBars() >= 64)
        val audio = mapOf("take.wav" to voiceTake(8))
        // Chop a few, paste a few, match every row.
        repeat(10) { i ->
            val clip = project.vocalClips[i * 7]
            VocalClipEdit.splitAtStep(project, clip,
                VocalClipEdit.startStep(project, clip) + 8.0, 8.0)
        }
        val hook = VocalClipEdit.copyPart(
            project, project.vocalClips.first(), 0.0, 8.0, 8.0).clip!!
        repeat(10) { i ->
            assertTrue(VocalClipEdit.pastePart(project, hook,
                project.vocalTracks[i % 3].id, (i * 96).toDouble(),
                VocalClipEdit.PasteMode.values()[i % 3]).ok)
        }
        for (row in project.vocalTracks) {
            val m = VocalMusicMatch.apply(project, row, row.preset, row.params)
            assertTrue(m.reason, m.applied)
        }
        assertInvariants(project)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(project.vocalClips.size, loaded.vocalClips.size)
        assertInvariants(loaded)
        for (step in listOf(0.0, 256.0, 512.0, 960.0)) {
            val window = Renderer.renderRange(loaded, step, SAMPLE_RATE * 2, audio)
            assertTrue("window $step finite/bounded",
                window.all { it.isFinite() && abs(it) <= 1.001f })
            assertTrue("window $step non-silent", rmsOf(window) > 0.003)
        }
    }
}
