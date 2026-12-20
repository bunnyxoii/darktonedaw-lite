package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

/**
 * Deep test round 4 for 3.28: fresh combination — export WAV
 * decoded back onto a deck like the Load menu does, every deck
 * source kind in one set, a 6/8 song edited end-to-end (clip
 * paste modes, delete-close-gap, own effects, match, pitcher,
 * bake, undo, stems, MIDI), and a different-seed 300-op storm.
 */
class Deep328Round4Test {

    private fun mono(seconds: Double, hz: Double = 262.0) =
        FloatArray((seconds * SAMPLE_RATE).toInt()) { i ->
            (sin(2 * PI * hz * i / SAMPLE_RATE) * 0.4).toFloat()
        }

    @Test
    fun exportWavBackOntoDeckAndEveryKindSet() {
        val project = Project(name = "Deep328 Export", bpm = 136.0)
        val pattern = project.patterns[0]
        for (s in 0 until 32 step 4)
            pattern.channel(InstrumentId.KICK).notes.add(
                NoteEvent(s.toDouble(), 1.0, 36, 0.95f))
        for (s in 0 until 32 step 2)
            pattern.channel(InstrumentId.BASS).notes.add(
                NoteEvent(s.toDouble(), 1.5, 38, 0.9f))
        project.blocks.addAll(listOf(Block(0, 0), Block(0, 2), Block(0, 4)))
        VocalGridRows.ensureDefaultRows(project)
        val audio = mutableMapOf("take.wav" to mono(8.0, 220.0))
        val track = project.vocalTracks[0]
        val clip = VocalClip("take.wav", 0, track.preset, 0.85f,
            track.params.copy(), trackId = track.id,
            durationSteps = 32.0, trimStartSec = 0.0, trimEndSec = 4.0)
        VocalGridRows.setBlockStartStep(project, clip, 0.0)
        project.vocalClips.add(clip)
        val before = ProjectIO.save(project)
        // Export WAV -> decode like the DJ Load menu -> deck A.
        val exported = Engine.renderProject(project, audio)
        val wavBytes = WavIO.write(exported)
        val decoded = AudioTools.decodeWavToStereo48k(wavBytes)
        assertTrue(decoded.isNotEmpty())
        assertTrue(decoded.all { it.isFinite() })
        val decks = DjDecks()
        assertNull(decks.deckA.load("dj-mix.wav", DjSourceKind.EXPORT,
            decoded, project.bpm))
        // Every other kind through the same set, both decks.
        val kinds = listOf(
            DjSourceKind.SONG to exported,
            DjSourceKind.CLIP to exported.copyOf(SAMPLE_RATE * 4),
            DjSourceKind.RECENT to decoded.copyOf(SAMPLE_RATE * 4),
            DjSourceKind.FILE to decoded.copyOf(SAMPLE_RATE * 4))
        decks.deckA.play()
        for ((kind, samples) in kinds) {
            assertNull(decks.deckB.load("kind", kind, samples, 136.0))
            decks.deckB.play()
            decks.deckB.syncTo(decks.deckA)
            decks.crossfader = 0.5f
            val block = decks.renderBlock(SAMPLE_RATE)
            assertTrue("$kind finite", block.all { it.isFinite() })
            assertTrue("$kind non-silent", rmsOf(block) > 0.005)
        }
        for (kind in listOf(DjSourceKind.VOCAL, DjSourceKind.SAMPLE)) {
            assertNull(decks.deckB.loadMono("mono", kind, audio["take.wav"]!!))
            decks.deckB.play()
            val block = decks.renderBlock(SAMPLE_RATE / 2)
            assertTrue(block.all { it.isFinite() })
            assertTrue(rmsOf(block) > 0.005)
        }
        decks.stopAll()
        assertFalse(decks.deckA.playing)
        assertFalse(decks.deckB.playing)
        assertEquals(before, ProjectIO.save(project))
        // Empty song rendered onto a deck: loads, plays silence, safe.
        val emptyRender = Engine.renderProject(
            Project(name = "Empty", bpm = 120.0), emptyMap())
        assertNull(decks.deckA.load("Empty", DjSourceKind.SONG, emptyRender))
        assertTrue(decks.deckA.play())
        val silent = decks.renderBlock(SAMPLE_RATE / 2)
        assertTrue(silent.all { it.isFinite() })
    }

    @Test
    fun sixEightSongEditedEndToEnd() {
        val project = Project(name = "Deep328 SixEight", bpm = 92.0)
        project.stepsPerBar = 24
        project.patterns.clear()
        for (p in 0 until 3) {
            val pattern = Pattern("Six $p", 24)
            for (s in listOf(0, 6, 12, 18))
                pattern.channel(InstrumentId.KICK).notes.add(
                    NoteEvent(s.toDouble(), 1.0, 36, 0.9f))
            for (midi in listOf(47, 54, 59))
                pattern.channel(InstrumentId.PAD).notes.add(
                    NoteEvent(0.0, 24.0, midi + p, 0.55f))
            for (i in 0 until 8)
                pattern.channel(InstrumentId.PLUCK).notes.add(
                    NoteEvent(i * 3.0, 2.0, 66 + (i + p) % 4, 0.7f))
            project.patterns.add(pattern)
        }
        ChannelRows.normalizeRows(project)
        for (bar in 0 until 18 step 2) project.blocks.add(Block(bar / 2 % 3, bar))
        VocalGridRows.ensureDefaultRows(project)
        val audio = mutableMapOf("take.wav" to mono(12.0, 247.0),
            "harm.wav" to mono(12.0, 370.0))
        fun addVoice(row: Int, start: Double, file: String): VocalClip {
            val track = project.vocalTracks[row]
            val clip = VocalClip(file, 0, track.preset, 0.85f,
                track.params.copy(), trackId = track.id,
                durationSteps = 48.0, trimStartSec = 0.0, trimEndSec = 6.0)
            VocalGridRows.setBlockStartStep(project, clip, start)
            project.vocalClips.add(clip)
            return clip
        }
        val main = addVoice(0, 0.0, "take.wav")
        addVoice(1, 48.0, "harm.wav")
        addVoice(0, 96.0, "take.wav")
        val undo = mutableListOf(ProjectIO.save(project))
        // Clip editing sequence: copy part, paste all three modes,
        // split, delete with gap closed, trim, fades, own effects.
        val part = VocalClipEdit.copyPart(project, main, 0.0, 24.0, 12.0)
        assertTrue(part.ok)
        val row1 = project.vocalTracks[1].id
        for ((i, mode) in VocalClipEdit.PasteMode.values().withIndex()) {
            val pasted = VocalClipEdit.pastePart(project, part.clip!!,
                row1, 144.0 + i * 48.0, mode,
                fadeInSec = 0.3, fadeOutSec = 0.3)
            assertTrue("paste $mode ${pasted.problem}", pasted.ok)
        }
        assertTrue(VocalClipEdit.splitAtStep(project, main, 24.0, 12.0).ok)
        val secondHalf = project.vocalClips.first {
            VocalClipEdit.startStep(project, it) == 24.0 &&
                it.trackId == project.vocalTracks[0].id
        }
        assertTrue(VocalClipEdit.deletePart(project, secondHalf,
            0.0, 12.0, closeGap = true, audioSeconds = 12.0).ok)
        val own = VocalClipEdit.editPartOwnEffects(project,
            project.vocalClips.first(), 0.0, 24.0,
            VocalPreset.VOICE_PITCHER_SOFT_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_SOFT_FEMININE),
            audioSeconds = 12.0)
        assertTrue(own.problem ?: "", own.ok)
        // Match + pitcher layer + bake on row 0.
        val row0 = project.vocalTracks[0]
        assertTrue(VocalMusicMatch.apply(project, row0, row0.preset,
            row0.params).applied)
        assertTrue(VocalStack.addLayer(row0.effectStack, "Pitcher",
            VocalPreset.VOICE_PITCHER_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE)))
        val baked = VocalStack.bake(audio["take.wav"]!!, row0.effectStack,
            project.bpm)
        assertTrue(baked.all { it.isFinite() })
        assertTrue(rmsOf(baked) > 0.001)
        // Undo to the start, redo by restoring the edited snapshot.
        val edited = ProjectIO.save(project)
        assertTrue(GridClipboard.restore(project, undo[0]))
        assertEquals(undo[0], ProjectIO.save(project))
        assertTrue(GridClipboard.restore(project, edited))
        assertEquals(edited, ProjectIO.save(project))
        // Save/load exact, export + stems + MIDI round trip.
        assertEquals(edited, ProjectIO.save(ProjectIO.load(edited)))
        val full = Engine.renderProject(project, audio)
        assertTrue(full.all { it.isFinite() && abs(it) <= 1.001f })
        assertTrue(rmsOf(full) > 0.005)
        assertTrue(Engine.renderMusicStem(project, audio)
            .all { it.isFinite() })
        assertTrue(Engine.renderVocalStem(project, audio)
            .all { it.isFinite() })
        val midi = MidiExport.exportSong(project)
        assertTrue(MidiImport.parse(midi).tracks.isNotEmpty())
        // Delete everything: still renders/saves, no crash.
        project.vocalClips.clear()
        project.blocks.clear()
        for (pattern in project.patterns)
            for (channel in pattern.channels) channel.notes.clear()
        assertTrue(Engine.renderProject(project, audio)
            .all { it.isFinite() })
        val gutted = ProjectIO.save(project)
        assertEquals(gutted, ProjectIO.save(ProjectIO.load(gutted)))
    }

    @Test
    fun differentSeedStorm300WithDj() {
        val project = Project(name = "Deep328 Storm4", bpm = 158.0)
        project.patterns.clear()
        val loops = Loops.library()
        for (i in 0 until 4) project.patterns.add(loops[i].copy("Q$i"))
        ChannelRows.normalizeRows(project)
        for (bar in 0 until 32 step 2) project.blocks.add(Block(bar / 2 % 4, bar))
        VocalGridRows.ensureDefaultRows(project)
        val audio = mutableMapOf("take.wav" to mono(10.0, 233.0))
        for (i in 0 until 10) {
            val track = project.vocalTracks[i % project.vocalTracks.size]
            val clip = VocalClip("take.wav", 0, track.preset, 0.8f,
                track.params.copy(), trackId = track.id,
                durationSteps = 32.0, trimStartSec = 0.0, trimEndSec = 4.0)
            VocalGridRows.setBlockStartStep(project, clip, i * 32.0)
            project.vocalClips.add(clip)
        }
        val decks = DjDecks()
        decks.deckA.load("storm", DjSourceKind.SONG,
            Engine.renderProject(project, audio), project.bpm)
        decks.deckB.loadMono("take", DjSourceKind.VOCAL, audio["take.wav"]!!)
        decks.deckA.play(); decks.deckB.play()
        val random = Random(424242)
        var landed = 0
        repeat(300) { i ->
            when (random.nextInt(9)) {
                0 -> {
                    val pattern = project.patterns[
                        random.nextInt(project.patterns.size)]
                    val channel = pattern.channels[
                        random.nextInt(pattern.channels.size)]
                    channel.notes.add(NoteEvent(
                        random.nextInt(32).toDouble(), 1.0,
                        36 + random.nextInt(36), random.nextFloat()))
                    landed++
                }
                1 -> if (project.vocalClips.isNotEmpty()) {
                    val clip = project.vocalClips[
                        random.nextInt(project.vocalClips.size)]
                    if (VocalClipEdit.setClipVolume(project, clip,
                            random.nextFloat() * 1.5f).ok) landed++
                }
                2 -> {
                    val deck = decks.deck(random.nextInt(2))
                    when (random.nextInt(5)) {
                        0 -> deck.togglePlay()
                        1 -> deck.cue()
                        2 -> deck.loopBeats(
                            listOf(1.0, 2.0, 4.0)[random.nextInt(3)])
                        3 -> deck.scratch(if (random.nextBoolean())
                            random.nextDouble(-2.0, 2.0) else null)
                        else -> deck.seekFraction(random.nextDouble())
                    }
                    landed++
                }
                3 -> {
                    decks.crossfader = random.nextFloat() * 2 - 1
                    decks.masterVolume = random.nextFloat() * 1.5f
                    landed++
                }
                4 -> {
                    val pattern = project.patterns[
                        random.nextInt(project.patterns.size)]
                    StudioTools.applyGroove(pattern, 0.15f, 0.1f, seed = i)
                    landed++
                }
                5 -> {
                    val row = project.vocalTracks[
                        random.nextInt(project.vocalTracks.size)]
                    if (VocalMusicMatch.apply(project, row, row.preset,
                            row.params).applied) {
                        landed++
                        while (row.effectStack.size > 3)
                            VocalStack.removeLayer(row.effectStack, 0)
                    }
                }
                6 -> {
                    val sel = TouchSelect.manualBySquares(
                        "${random.nextInt(1, 64)}", "${random.nextInt(1, 64)}",
                        "", "", 24, 128)
                    assertTrue(sel.selection != null || sel.problem != null)
                    sel.selection?.let { s ->
                        assertTrue(s.firstStep <= s.lastStep)
                        assertTrue(s.firstRow <= s.lastRow)
                        assertTrue(s.firstStep >= 0 && s.firstRow >= 0)
                    }
                    landed++
                }
                7 -> {
                    val json = ProjectIO.save(project)
                    assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
                    landed++
                }
                else -> {
                    val block = decks.renderBlock(4096)
                    assertTrue(block.all { it.isFinite() })
                    landed++
                }
            }
            for (p in project.patterns) for (ch in p.channels)
                while (ch.notes.size > 140) ch.notes.removeAt(0)
            if (i % 100 == 99) {
                assertTrue(Renderer.renderRange(project, 0.0,
                    SAMPLE_RATE, audio).all { it.isFinite() })
                for (deck in listOf(decks.deckA, decks.deckB))
                    assertTrue(deck.positionFrames.isFinite())
            }
        }
        assertTrue("storm4 landed $landed", landed > 200)
        decks.stopAll()
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        assertTrue(Engine.renderProject(project, audio)
            .all { it.isFinite() })
    }
}
