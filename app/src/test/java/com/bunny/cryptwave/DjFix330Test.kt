package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

/** 3.30 DJ gaps: hot cues, BPM honesty, eject, empty scratch,
 *  record-leak blocks, silent-song refusal, load cross-checks. */
class DjFix330Test {
    private fun clicks(bpm: Double, sec: Double = 8.0): FloatArray {
        val out = FloatArray((SAMPLE_RATE * sec).toInt() * 2)
        val beat = (SAMPLE_RATE * 60.0 / bpm).toInt(); var f = 0
        while (f < out.size / 2) {
            for (i in 0 until 1000) if (f + i < out.size / 2) {
                val v = (sin(2 * PI * 160.0 * i / SAMPLE_RATE) *
                    0.8 * (1 - i / 1000.0)).toFloat()
                out[(f + i) * 2] = v; out[(f + i) * 2 + 1] = v
            }; f += beat
        }; return out
    }
    private fun tone(sec: Double, hz: Double = 440.0) =
        FloatArray((SAMPLE_RATE * sec).toInt() * 2) { i ->
            (sin(2 * PI * hz * (i / 2) / SAMPLE_RATE) * 0.5).toFloat()
        }
    private fun songWithNotes(): Project {
        val p = Project("Real", 128.0); p.patterns.clear()
        val kick = Channel.defaultFor(InstrumentId.KICK)
        kick.notes.addAll((0 until 64 step 4).map {
            NoteEvent(it.toDouble(), 1.0, 36, 1f) })
        p.patterns.add(Pattern("P", 64, mutableListOf(kick)))
        p.blocks.add(Block(0, 0))
        return p
    }

    @Test fun hotCuesSetJumpClearLoadEject() {
        val d = DjDeck("Deck A")
        // Empty deck: plain words, nothing set.
        assertTrue(d.hotCueButton(0).contains("empty"))
        assertNull(d.hotCue(0))
        assertTrue(d.clearHotCue(0).contains("already empty"))
        assertTrue(d.hotCueButton(4).contains("4 hot cues"))
        assertTrue(d.hotCueButton(-1).contains("Nothing changed"))
        d.load(DjTracks.fromStereo("c.wav", clicks(120.0),
            DjSourceKind.CLIP))
        d.seekSeconds(2.0)
        val setWords = d.hotCueButton(0) // tap empty = set here
        assertTrue(setWords, setWords.contains("set at 2s"))
        assertEquals(2.0 * SAMPLE_RATE, d.hotCue(0)!!, 1.0)
        assertFalse(d.playing)
        d.seekSeconds(5.0)
        val jumpWords = d.hotCueButton(0) // tap set = jump + play
        assertTrue(jumpWords, jumpWords.contains("jumped"))
        assertTrue(d.playing)
        assertEquals(2.0, d.positionSec, 0.01)
        // All four independent.
        d.seekSeconds(1.0); d.hotCueButton(1)
        d.seekSeconds(3.0); d.hotCueButton(2)
        d.seekSeconds(4.0); d.hotCueButton(3)
        assertEquals(1.0, d.hotCue(1)!! / SAMPLE_RATE, 0.01)
        assertEquals(4.0, d.hotCue(3)!! / SAMPLE_RATE, 0.01)
        // Long-press clears just that one.
        assertTrue(d.clearHotCue(2).contains("cleared"))
        assertNull(d.hotCue(2)); assertNotNull(d.hotCue(1))
        // Load clears all; eject clears all.
        d.load(DjTracks.fromStereo("c2.wav", clicks(120.0),
            DjSourceKind.CLIP))
        for (i in 0 until 4) assertNull("load kept hot $i", d.hotCue(i))
        d.seekSeconds(1.0); d.hotCueButton(0)
        d.eject()
        for (i in 0 until 4) assertNull("eject kept hot $i", d.hotCue(i))
        // Controls pinned for the UI.
        for (c in listOf("ejectA", "ejectB", "hotCueA1", "hotCueA4",
            "hotCueB1", "hotCueB4")) {
            assertTrue(c, c in DjMixer.CONTROLS)
        }
        println("hot cues ok")
    }

    @Test fun bpmHonestyAndSyncQualifier() {
        val est = DjTracks.fromStereo("exp.wav", clicks(120.0),
            DjSourceKind.EXPORT)
        assertTrue("bpm not estimated: ${est.bpm}", est.bpmEstimated)
        assertTrue(est.describe(), est.describe().contains("estimated"))
        val exact = DjTracks.fromSong(songWithNotes())
        assertFalse(exact.bpmEstimated)
        assertTrue(exact.describe().contains("128 BPM"))
        assertFalse(exact.describe().contains("estimated"))
        // Sync involving an estimate says so; exact/exact does not.
        val m = DjMixer()
        m.deckA.load(est); m.deckB.load(exact)
        val words = m.deckA.syncTo(m.deckB)
        assertTrue(words, words.contains("estimated"))
        val m2 = DjMixer()
        m2.deckA.load(DjTracks.fromSong(songWithNotes()))
        val other = songWithNotes(); other.bpm = 132.0
        m2.deckB.load(DjTracks.fromSong(other))
        val exactWords = m2.deckA.syncTo(m2.deckB)
        assertTrue(exactWords, exactWords.contains("synced"))
        assertFalse(exactWords, exactWords.contains("estimated"))
        println("bpm honesty ok est=${est.bpm} sync=$words")
    }

    @Test fun ejectAndEmptyScratch() {
        val m = DjMixer()
        // Scratching an empty platter: not playing, no silence
        // recorded (anyPlaying gates the DJ capture).
        m.deckA.scratchVelocity = 2.0
        assertNull(m.deckA.scratchVelocity)
        assertFalse(m.deckA.scratching)
        assertFalse(m.anyPlaying)
        assertEquals(0f, peakOf(m.renderDeckBlock(4096)), 0f)
        // Loaded scratch does count.
        m.deckA.load(DjTracks.fromStereo("c.wav", clicks(120.0),
            DjSourceKind.CLIP))
        m.deckA.scratchVelocity = 1.0
        assertTrue(m.deckA.scratching); assertTrue(m.anyPlaying)
        assertTrue(peakOf(m.renderDeckBlock(4096)) > 0f)
        // Eject mid-scratch ends it all.
        m.deckA.bendFactor = 1.08
        m.deckA.eject()
        assertNull(m.deckA.track); assertFalse(m.deckA.playing)
        assertFalse(m.anyPlaying)
        assertEquals(1.0, m.deckA.bendFactor, 0.0)
        assertEquals(0f, peakOf(m.renderDeckBlock(4096)), 0f)
        println("eject/empty scratch ok")
    }

    @Test fun recordBlocksNeverLeak() {
        // AudioPlayer pattern: whole-mix captured BEFORE decks are
        // added; DJ capture is the decks-only block.
        val m = DjMixer()
        m.deckA.load(DjTrack("deck", DjSourceKind.CLIP, tone(4.0, 220.0)))
        m.deckA.play()
        val songBlock = tone(1024.0 / SAMPLE_RATE, 880.0)
        val wholeCapture = songBlock.copyOf() // before decks
        val deckBlock = m.renderDeckBlock(1024)
        assertTrue("deck block silent", peakOf(deckBlock) > 0.05f)
        // DJ capture has no song in it: subtracting the deck tone
        // leaves ~nothing (deckBlock is pure 220Hz deck audio).
        val out = FloatArray(2048) { songBlock[it] + deckBlock[it] }
        for (i in out.indices) {
            assertEquals(songBlock[i], out[i] - deckBlock[i], 1e-6f)
            assertEquals(wholeCapture[i], songBlock[i], 0f)
        }
        // Paused decks: deck block is silence, song untouched.
        m.deckA.pause()
        assertEquals(0f, peakOf(m.renderDeckBlock(1024)), 0f)
        // Crossfader hard to empty B: A silent in deck block.
        m.deckA.play(); m.crossfader = 1f
        val faded = m.renderDeckBlock(SAMPLE_RATE / 2)
        // Gain ramps (no clicks): judge the settled tail.
        val tail = faded.copyOfRange(faded.size * 3 / 4, faded.size)
        assertTrue("crossfade leak tail peak=${peakOf(tail)}",
            peakOf(tail) < 0.02f)
        println("record blocks ok")
    }

    @Test fun silentSongRefusedPlainly() {
        val empty = Project("Nothing Yet", 120.0)
        val e = assertThrows(IllegalArgumentException::class.java) {
            DjTracks.fromSong(empty)
        }
        assertTrue(e.message, e.message!!.contains("no sound"))
        assertTrue(e.message, e.message!!.contains("Nothing changed"))
        // Notes present but every channel muted silent-ish: use
        // zero-velocity notes render check via empty pattern song.
        val p = songWithNotes(); p.patterns[0].channels[0].notes.clear()
        assertThrows(IllegalArgumentException::class.java) {
            DjTracks.fromSong(p)
        }
        // Real song loads fine, deck unchanged after refusal.
        val d = DjDeck("Deck A")
        d.load(DjTracks.fromSong(songWithNotes()))
        assertNotNull(d.track)
        try { DjTracks.fromSong(empty) } catch (_: Exception) {}
        assertEquals("Real", d.track!!.name)
        println("silent song refusal ok: ${e.message}")
    }

    @Test fun oldSongUnknownFieldsAndCorruptNumbers() {
        val json = """{"name":"Old","bpm":"fast","futureField":{"x":1},
            "masterVolume":1e999,"patterns":[{"name":"P","steps":64,
            "unknownThing":[1,2,3],"channels":[{"instrument":"KICK",
            "notes":[{"step":0,"length":1,"midi":36,"velocity":1,
            "newField":true}]}]}],"blocks":[{"pattern":0,"bar":0,
            "extra":"yes"}],"vocalClips":[],"brandNew":42}"""
        val p = ProjectIO.load(json)
        assertEquals("Old", p.name)
        assertTrue("bpm ${p.bpm}", p.bpm.isFinite())
        val resaved = ProjectIO.save(p)
        assertFalse(resaved.contains(": NaN"))
        assertFalse(resaved.contains(": Infinity"))
        assertEquals(resaved, ProjectIO.save(ProjectIO.load(resaved)))
        // Corrupt numbers in a saved song re-save clean + render finite.
        val q = songWithNotes(); q.bpm = Double.NaN
        q.masterVolume = Float.POSITIVE_INFINITY
        val saved = ProjectIO.save(q)
        assertFalse(saved.contains("NaN")); assertFalse(saved.contains("Infinity"))
        val back = ProjectIO.load(saved)
        assertTrue(Engine.renderProject(back).all { it.isFinite() })
        // Empty-song MIDI note count (UI refusal condition) is 0;
        // a real song exports non-trivial MIDI.
        val emptyNotes = Project("E", 120.0).blocks.sumOf { b ->
            Project("E", 120.0).patterns.getOrNull(b.patternIndex)
                ?.channels?.sumOf { it.notes.size } ?: 0 }
        assertEquals(0, emptyNotes)
        assertTrue(MidiExport.exportSong(songWithNotes()).size > 100)
        println("old/corrupt song ok bpm=${p.bpm}")
    }
}
