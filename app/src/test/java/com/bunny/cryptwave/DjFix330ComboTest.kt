package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** 3.30 combinatorial: decks + voice + music + Match + Pitcher +
 *  clip edit + save/load/export + undo, in different orderings.
 *  Decks must never change the song; undo restores exactly. */
class DjFix330ComboTest {
    private fun voice(sec: Double, base: Double = 300.0) =
        FloatArray((SAMPLE_RATE * sec).toInt()) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            (sin(2 * PI * base * t) * 0.45 +
                sin(2 * PI * base * 2 * t) * 0.15).toFloat()
        }
    private fun song(): Project {
        fun ch(inst: InstrumentId, notes: List<NoteEvent>): Channel {
            val c = Channel.defaultFor(inst); c.notes.addAll(notes)
            return c
        }
        val p = Project("Combo", 132.0); p.patterns.clear()
        p.patterns.add(Pattern("Verse", 64, mutableListOf(
            ch(InstrumentId.KICK,
                (0 until 64 step 4).map { NoteEvent(it.toDouble(), 1.0, 36, 1f) }),
            ch(InstrumentId.SNARE,
                (4 until 64 step 8).map { NoteEvent(it.toDouble(), 1.0, 38, 0.9f) }),
            ch(InstrumentId.HK_ROLLING_BASS,
                (0 until 64 step 2).map { NoteEvent(it.toDouble(), 2.0, 38, 0.9f) }),
            ch(InstrumentId.LEAD,
                listOf(0, 3, 7, 12).mapIndexed { i, iv ->
                    NoteEvent(i * 16.0, 8.0, 62 + iv, 0.75f) })
        )))
        p.blocks.add(Block(0, 0)); p.blocks.add(Block(0, 4))
        VocalGridRows.ensure(p)
        val clip = VocalClip("lead.wav", 0, VocalPreset.CLEAN,
            name = "Lead", durationSteps = 64.0)
        p.vocalClips.add(clip)
        VocalGridRows.moveBlock(p, clip, 0, 0.0)
        return p
    }
    private fun audible(a: FloatArray, what: String) {
        assertTrue("$what empty", a.isNotEmpty())
        assertTrue("$what nonfinite", a.all { it.isFinite() })
        assertTrue("$what silent peak=${peakOf(a)}", peakOf(a) > 0.02f)
    }

    @Test fun orderingsDecksVoiceMusicMatchPitcherClipSaveExportUndo() {
        val audio = mapOf("lead.wav" to voice(8.0, 330.0))
        // Four orderings of the same op set.
        val orderings = listOf(
            listOf("match", "pitcher", "clip", "decks", "export"),
            listOf("decks", "clip", "match", "export", "pitcher"),
            listOf("clip", "export", "pitcher", "decks", "match"),
            listOf("pitcher", "decks", "export", "match", "clip")
        )
        for ((round, order) in orderings.withIndex()) {
            val project = song()
            val undo = mutableListOf<String>()
            fun snap() { undo.add(ProjectIO.save(project)) }
            snap()
            for (op in order) {
                when (op) {
                    "match" -> { VocalMusicMatch.apply(project); snap() }
                    "pitcher" -> {
                        val row = project.vocalRows[0]
                        row.preset = VocalPreset.VOICE_PITCHER_FEMININE
                        row.params = VocalChain.paramsFor(row.preset)
                        audible(bakeAdjustedVocal(voice(2.0), row.preset,
                            row.params, project.bpm), "pitcher r$round")
                        snap()
                    }
                    "clip" -> {
                        val lead = project.vocalClips.first()
                        val r = VocalClipEdit.splitAt(project, lead,
                            lead.startStep(project) + 16.0)
                        assertTrue("clip r$round ${r.error}", r.ok)
                        snap()
                    }
                    "decks" -> {
                        val before = ProjectIO.save(project)
                        val m = DjMixer()
                        m.deckA.load(DjTracks.fromSong(project, audio))
                        m.deckB.load(DjTracks.fromVocal("lead.wav",
                            audio.getValue("lead.wav")))
                        m.deckA.play(); m.deckB.play()
                        m.deckA.seekSeconds(1.0); m.deckA.hotCueButton(0)
                        m.deckA.seekSeconds(3.0); m.deckA.hotCueButton(0)
                        assertTrue(m.deckA.playing)
                        m.crossfader = -0.5f
                        audible(m.renderDeckBlock(SAMPLE_RATE / 2),
                            "deck block r$round")
                        val syncWords = m.deckB.syncTo(m.deckA)
                        assertTrue(syncWords, syncWords.isNotBlank())
                        m.deckB.eject(); assertNull(m.deckB.track)
                        m.stopBoth(); assertFalse(m.anyPlaying)
                        // Decks never change the song.
                        assertEquals("decks changed song r$round",
                            before, ProjectIO.save(project))
                    }
                    "export" -> {
                        audible(Engine.renderProject(project, audio),
                            "export r$round")
                        assertTrue(MidiExport.exportSong(project).size > 100)
                        val wav = WavIO.write(
                            Engine.renderProject(project, audio))
                        audible(WavIO.readFull(wav).samples, "wav r$round")
                    }
                }
            }
            // Save/load exact; undo snapshots restore exactly.
            val saved = ProjectIO.save(project)
            assertEquals(saved, ProjectIO.save(ProjectIO.load(saved)))
            for (s in undo.reversed()) {
                assertEquals(s, ProjectIO.save(ProjectIO.load(s)))
            }
            audible(Engine.renderProject(
                ProjectIO.load(undo.first()), audio), "undo-first r$round")
            println("ordering $round $order ok clips=${project.vocalClips.size}")
        }
    }

    @Test fun randomDeckOpsWhileSongEditsInterleave() {
        val project = song()
        val audio = mapOf("lead.wav" to voice(8.0, 330.0))
        val m = DjMixer()
        m.deckA.load(DjTracks.fromSong(project, audio))
        m.deckB.load(DjTracks.fromVocal("lead.wav",
            audio.getValue("lead.wav")))
        val rnd = Random(330)
        var captured = FloatArray(0)
        repeat(200) { step ->
            val deck = if (rnd.nextBoolean()) m.deckA else m.deckB
            when (rnd.nextInt(12)) {
                0 -> deck.togglePlay()
                1 -> deck.hotCueButton(rnd.nextInt(6) - 1)
                2 -> deck.clearHotCue(rnd.nextInt(4))
                3 -> deck.seekFraction(rnd.nextDouble(-0.5, 1.5))
                4 -> deck.tempoPercent = rnd.nextDouble(-80.0, 80.0)
                5 -> deck.pitchSemitones = rnd.nextDouble(-20.0, 20.0)
                6 -> deck.scratchVelocity =
                    if (rnd.nextBoolean()) rnd.nextDouble(-9.0, 9.0) else null
                7 -> m.crossfader = rnd.nextFloat() * 2f - 1f
                8 -> deck.syncTo(if (deck === m.deckA) m.deckB else m.deckA)
                9 -> deck.loop = rnd.nextBoolean()
                10 -> { // song edit interleaved with DJing
                    project.patterns[0].channels[0].notes.add(
                        NoteEvent((step % 64).toDouble(), 1.0, 36, 0.8f))
                }
                else -> deck.cueButton()
            }
            val block = m.renderDeckBlock(1024)
            assertTrue("nonfinite step $step", block.all { it.isFinite() })
            for (d in listOf(m.deckA, m.deckB)) {
                assertTrue(d.positionFrames.isFinite() &&
                    d.positionFrames >= 0)
            }
            if (step % 40 == 0) captured += block
        }
        m.stopBoth(); assertFalse(m.anyPlaying)
        // Song still saves/loads/renders after the interleaving.
        val saved = ProjectIO.save(project)
        assertEquals(saved, ProjectIO.save(ProjectIO.load(saved)))
        audible(Engine.renderProject(project, audio), "post-random song")
        // Eject both, scratch empties: silence, not playing.
        m.deckA.eject(); m.deckB.eject()
        m.deckA.scratchVelocity = 3.0; m.deckB.scratchVelocity = -3.0
        assertFalse(m.anyPlaying)
        assertEquals(0f, peakOf(m.renderDeckBlock(4096)), 0f)
        println("random interleave ok captured=${captured.size}")
    }
}
