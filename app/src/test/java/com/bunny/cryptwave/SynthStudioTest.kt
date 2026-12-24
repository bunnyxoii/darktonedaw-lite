package com.bunny.cryptwave

import com.bunny.cryptwave.engine.SynthArpMode
import com.bunny.cryptwave.engine.SynthChord
import com.bunny.cryptwave.engine.SynthExpand
import com.bunny.cryptwave.engine.SynthNote
import com.bunny.cryptwave.engine.SynthPlayer
import com.bunny.cryptwave.engine.SynthPresets
import com.bunny.cryptwave.engine.SynthRecorder
import com.bunny.cryptwave.engine.SynthSong
import com.bunny.cryptwave.engine.SynthSongIO
import com.bunny.cryptwave.engine.SynthVoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SynthStudioTest {

    @Test
    fun presetsCoverCategories() {
        assertTrue(SynthPresets.ALL.size >= 250)
        for (category in SynthPresets.CATEGORIES) {
            assertTrue(
                "missing $category",
                SynthPresets.ALL.any { it.category == category }
            )
        }
        // Every preset renders audible, finite audio.
        for (preset in SynthPresets.ALL) {
            val voice = SynthVoice(preset.copy(), 60, 0.9f, 48000)
            val out = FloatArray(4800 * 2)
            voice.renderInto(out, 4800)
            assertTrue(preset.name, out.all { it.isFinite() })
            assertTrue(
                preset.name + " silent",
                out.maxOf { abs(it) } > 0.001f
            )
        }
    }

    @Test
    fun patchAndSongRoundTrip() {
        val patch = SynthPresets.byName("Acid Squelch Bass")
        patch.cutoff = 0.33f
        patch.chord = SynthChord.MINOR7
        patch.arpMode = SynthArpMode.UPDOWN
        val decoded = SynthSongIO.decodePatch(SynthSongIO.encodePatch(patch))
        assertEquals(patch.name, decoded.name)
        assertEquals(patch.wave1, decoded.wave1)
        assertEquals(0.33f, decoded.cutoff, 0.001f)
        assertEquals(SynthChord.MINOR7, decoded.chord)
        assertEquals(SynthArpMode.UPDOWN, decoded.arpMode)

        val song = SynthSong(
            name = "Test = Song\nOne", patch = patch,
            bpm = 132.0, lengthSteps = 64, volume = 0.7f, loop = false
        )
        song.notes.add(SynthNote(45, 0.0, 3.5, 0.9f))
        song.notes.add(SynthNote(57, 16.5, 2.0, 0.6f))
        val songs = SynthSongIO.decodeSongs(SynthSongIO.encodeSongs(listOf(song)))
        assertEquals(1, songs.size)
        assertEquals(song.name, songs[0].name)
        assertEquals(132.0, songs[0].bpm, 0.001)
        assertEquals(64, songs[0].lengthSteps)
        assertEquals(2, songs[0].notes.size)
        assertEquals(57, songs[0].notes[1].midi)
        assertEquals(false, songs[0].loop)
    }

    @Test
    fun chordAndArpExpansion() {
        val patch = SynthPresets.byName("Crypt Pad")
        assertEquals(listOf(60, 63, 67), SynthExpand.chordNotes(patch, 60))
        assertEquals(
            listOf(0, 1, 2, 1),
            SynthExpand.arpSequence(SynthArpMode.UPDOWN, 3)
        )
        assertEquals(
            listOf(2, 1, 0),
            SynthExpand.arpSequence(SynthArpMode.DOWN, 3)
        )
    }

    @Test
    fun recorderQuantizeAndEvenLength() {
        assertEquals(4.0, SynthRecorder.quantize(3.6, 1.0), 0.001)
        assertEquals(3.8, SynthRecorder.quantize(3.6, 0.5), 0.001)
        val note = SynthRecorder.makeNote(60, 3.6, 5.6, 0.9f, 0.5)
        assertTrue(note.lengthSteps >= 0.25)
        assertEquals(16, SynthRecorder.evenLength(listOf(note)))
        assertEquals(
            16,
            SynthRecorder.evenLength(listOf(SynthNote(60, 0.0, 4.0)))
        )
    }

    @Test
    fun songPlaysLoopsAndStops() {
        val player = SynthPlayer(48000)
        val song = SynthSong(
            name = "Loop Test",
            patch = SynthPresets.byName("Sub Pulse Bass"),
            bpm = 240.0, lengthSteps = 16, loop = true
        )
        song.notes.add(SynthNote(36, 0.0, 4.0, 1f))
        player.playSong(song)
        assertTrue(player.songPlaying)
        var peak = 0f
        repeat(40) {
            val out = FloatArray(1024 * 2)
            player.renderInto(out, 1024)
            peak = maxOf(peak, out.maxOf { abs(it) })
        }
        assertTrue("song silent", peak > 0.01f)
        assertTrue(player.songPlaying) // loops
        player.stopSong()
        assertTrue(!player.songPlaying)
    }

    @Test
    fun multipleSongsRenderTogetherOfflineAndMidi() {
        val player = SynthPlayer(48000)
        val a = SynthSong(
            name = "A", patch = SynthPresets.byName("Factory Reese Bass"),
            bpm = 140.0, lengthSteps = 32
        )
        a.notes.add(SynthNote(33, 0.0, 8.0, 1f))
        val b = SynthSong(
            name = "B", patch = SynthPresets.byName("Glass Lead"),
            bpm = 140.0, lengthSteps = 32
        )
        b.notes.add(SynthNote(72, 0.0, 8.0, 0.9f))
        val outA = player.renderSongOffline(a)
        val outB = player.renderSongOffline(b)
        assertTrue(outA.maxOf { abs(it) } > 0.01f)
        assertTrue(outB.maxOf { abs(it) } > 0.01f)
        assertTrue(outA.all { abs(it) <= 1f })
        val midi = player.midiBytes(a)
        assertEquals("MThd", String(midi.copyOfRange(0, 4)))
        assertTrue(midi.size > 30)
    }

    @Test
    fun liveNoteOnOffReleases() {
        val player = SynthPlayer(48000)
        val patch = SynthPresets.byName("Cathedral Scream Lead")
        player.noteOn(patch, 60, 0.95f)
        val out = FloatArray(4096 * 2)
        player.renderInto(out, 4096)
        assertTrue(out.maxOf { abs(it) } > 0.01f)
        player.noteOff(60)
        // Render past release + tail; voices finish and clear.
        repeat(200) {
            val block = FloatArray(1024 * 2)
            player.renderInto(block, 1024)
        }
        assertEquals(0, player.activeVoiceCount())
    }
}
