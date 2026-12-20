package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

/**
 * DJ Decks in DarkToneDAW Lite Android (separate from CryptWave,
 * tested separately). Free Android has no synth, so decks load
 * the user's own audio: song renders/exports, vocals, samples,
 * clips, recent, files. Isolation: project untouched by DJ work.
 */
class DjDecksTest {

    private fun stereo(seconds: Double, hz: Double = 220.0, amp: Double = 0.5): FloatArray {
        val frames = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(frames * 2) { i ->
            val t = (i / 2).toDouble() / SAMPLE_RATE
            (sin(2 * PI * hz * t) * amp).toFloat()
        }
    }

    private fun clicks(seconds: Double, bpm: Double): FloatArray {
        val frames = (seconds * SAMPLE_RATE).toInt()
        val out = FloatArray(frames * 2)
        val beat = 60.0 / bpm * SAMPLE_RATE
        var pos = 0.0
        while (pos < frames) {
            for (j in 0 until 2000) {
                val idx = pos.toInt() + j
                if (idx < frames) {
                    val v = (sin(2 * PI * 120.0 * j / SAMPLE_RATE) *
                        exp(-j / 400.0) * 0.9).toFloat()
                    out[idx * 2] = v; out[idx * 2 + 1] = v
                }
            }
            pos += beat
        }
        return out
    }

    private fun good(audio: FloatArray, what: String) {
        assertTrue("$what finite", audio.all { it.isFinite() })
        assertTrue("$what bounded ${peakOf(audio)}", peakOf(audio) <= 1.001f)
    }

    @Test
    fun loadPlayPauseCueEjectAndCopyIsolation() {
        val decks = DjDecks()
        val source = stereo(4.0)
        val sourceBefore = source.copyOf()
        assertNull(decks.deckA.load("My Song", DjSourceKind.SONG, source, 128.0))
        assertTrue(decks.deckA.loaded)
        assertEquals(4.0, decks.deckA.durationSec, 0.01)
        assertEquals(128.0, decks.deckA.bpm, 0.001)
        assertTrue(decks.deckA.play())
        val block = decks.renderBlock(SAMPLE_RATE)
        good(block, "deck A play")
        assertTrue(rmsOf(block) > 0.05)
        assertEquals(1.0, decks.deckA.positionSec, 0.02)
        // Cue while playing: back to cue, paused.
        decks.deckA.cue()
        assertFalse(decks.deckA.playing)
        assertEquals(0.0, decks.deckA.positionSec, 0.001)
        // Set cue while paused, play, cue returns there.
        decks.deckA.seekSeconds(2.0); decks.deckA.cue()
        assertTrue(decks.deckA.play())
        decks.renderBlock(SAMPLE_RATE / 2)
        decks.deckA.cue()
        assertEquals(2.0, decks.deckA.positionSec, 0.001)
        // Source array never changed by deck work; mutating it
        // afterwards does not change the deck's private copy.
        assertArrayEquals(sourceBefore, source, 0f)
        source.fill(0f)
        decks.deckA.seekSeconds(0.0); decks.deckA.play()
        assertTrue(rmsOf(decks.renderBlock(SAMPLE_RATE / 2)) > 0.05)
        decks.deckA.eject()
        assertFalse(decks.deckA.loaded)
        assertFalse(decks.deckA.play())
        assertEquals(0.0, rmsOf(decks.renderBlock(1024)), 0.0001)
        // Empty loads refused plainly.
        assertNotNull(decks.deckB.load("x", DjSourceKind.FILE, FloatArray(0)))
        assertNotNull(decks.deckB.loadMono("x", DjSourceKind.VOCAL, FloatArray(0)))
    }

    @Test
    fun monoVocalsSamplesAndStereoClipsLoad() {
        val decks = DjDecks()
        val mono = FloatArray(SAMPLE_RATE * 2) { i ->
            (sin(2 * PI * 330.0 * i / SAMPLE_RATE) * 0.4).toFloat()
        }
        assertNull(decks.deckA.loadMono("take.wav", DjSourceKind.VOCAL, mono))
        assertNull(decks.deckB.load("clip.wav", DjSourceKind.CLIP, stereo(2.0, 440.0)))
        decks.deckA.play(); decks.deckB.play()
        val block = decks.renderBlock(SAMPLE_RATE)
        good(block, "mono+stereo decks")
        assertTrue(rmsOf(block) > 0.05)
        // Mono is centred: left == right from deck A alone.
        val solo = DjDecks()
        solo.deckA.loadMono("take.wav", DjSourceKind.SAMPLE, mono)
        solo.crossfader = -1f
        solo.deckA.play()
        val centred = solo.renderBlock(4096)
        for (i in 0 until 4096) {
            assertEquals(centred[i * 2], centred[i * 2 + 1], 0.0001f)
        }
    }

    @Test
    fun crossfaderEqualPowerAndMaster() {
        val decks = DjDecks()
        decks.deckA.load("A", DjSourceKind.EXPORT, stereo(4.0, 220.0))
        decks.deckB.load("B", DjSourceKind.EXPORT, stereo(4.0, 440.0))
        decks.crossfader = -1f
        var (gainA, gainB) = decks.crossfadeGains()
        assertEquals(1f, gainA, 0.001f); assertEquals(0f, gainB, 0.001f)
        decks.crossfader = 1f
        val gains = decks.crossfadeGains(); gainA = gains.first; gainB = gains.second
        assertEquals(0f, gainA, 0.001f); assertEquals(1f, gainB, 0.001f)
        decks.crossfader = 0f
        val mid = decks.crossfadeGains()
        assertEquals(mid.first, mid.second, 0.001f)
        assertEquals(1.0, (mid.first * mid.first + mid.second * mid.second).toDouble(), 0.01)
        // Closed fader still advances the hidden deck.
        decks.crossfader = -1f
        decks.deckA.play(); decks.deckB.play()
        decks.renderBlock(SAMPLE_RATE)
        assertEquals(1.0, decks.deckB.positionSec, 0.02)
        // Master at zero = silence; nonsense values stay bounded.
        decks.masterVolume = 0f
        assertEquals(0.0, rmsOf(decks.renderBlock(4096)), 0.0001)
        decks.masterVolume = Float.NaN
        decks.crossfader = Float.POSITIVE_INFINITY
        good(decks.renderBlock(4096), "nonsense mixer values")
    }

    @Test
    fun tempoPitchNudgeAndEndBehaviour() {
        val decks = DjDecks()
        decks.deckA.load("A", DjSourceKind.SONG, stereo(8.0), 120.0)
        decks.deckA.tempoRate = 1.25
        assertEquals(150.0, decks.deckA.effectiveBpm, 0.01)
        decks.deckA.play()
        decks.renderBlock(SAMPLE_RATE)
        assertEquals(1.25, decks.deckA.positionSec, 0.02)
        decks.deckA.pitchSemitones = 12.0
        assertEquals(2.5, decks.deckA.effectiveRate, 0.001)
        decks.deckA.pitchSemitones = 0.0
        decks.deckA.nudge(0.05)
        assertEquals(1.30, decks.deckA.tempoRate, 0.001)
        decks.deckA.nudge(10.0)
        assertEquals(1.5, decks.deckA.tempoRate, 0.001)
        decks.deckA.nudge(Double.NaN)
        assertEquals(1.5, decks.deckA.tempoRate, 0.001)
        // Runs off the end: stops, does not wrap or crash.
        decks.deckA.seekSeconds(7.9)
        decks.renderBlock(SAMPLE_RATE)
        assertFalse(decks.deckA.playing)
        assertTrue(decks.deckA.positionSec <= 8.0)
        // Play again from cue after the end.
        assertTrue(decks.deckA.play())
        assertTrue(decks.deckA.positionSec < 1.0)
    }

    @Test
    fun scratchForwardBackwardsAndHold() {
        val decks = DjDecks()
        decks.deckA.load("A", DjSourceKind.FILE, stereo(8.0))
        decks.deckA.seekSeconds(4.0)
        decks.deckA.scratch(2.0) // double-speed forward by hand
        val fwd = decks.renderBlock(SAMPLE_RATE / 2)
        good(fwd, "scratch forward")
        assertTrue(rmsOf(fwd) > 0.03)
        assertEquals(5.0, decks.deckA.positionSec, 0.02)
        decks.deckA.scratch(-1.0) // backwards
        decks.renderBlock(SAMPLE_RATE / 2)
        assertEquals(4.5, decks.deckA.positionSec, 0.02)
        decks.deckA.scratch(0.0) // held still: silence, no drift
        val held = decks.renderBlock(SAMPLE_RATE / 2)
        assertEquals(0.0, rmsOf(held), 0.0001)
        assertEquals(4.5, decks.deckA.positionSec, 0.001)
        decks.deckA.scratch(null)
        assertFalse(decks.deckA.playing)
        // Scratch past the start clamps at zero.
        decks.deckA.seekSeconds(0.1)
        decks.deckA.scratch(-4.0)
        decks.renderBlock(SAMPLE_RATE)
        assertTrue(decks.deckA.positionSec >= 0.0)
        decks.deckA.scratch(Double.NaN)
        assertNull(decks.deckA.scratchRate)
    }

    @Test
    fun loopBeatsSetLoopAndExit() {
        val decks = DjDecks()
        decks.deckA.load("A", DjSourceKind.EXPORT, clicks(16.0, 120.0), 120.0)
        decks.deckA.seekSeconds(2.0)
        decks.deckA.loopBeats(4.0) // 2 seconds at 120 BPM
        assertTrue(decks.deckA.loopOn)
        decks.deckA.play()
        decks.renderBlock(SAMPLE_RATE * 5)
        assertTrue("still inside loop: ${decks.deckA.positionSec}",
            decks.deckA.positionSec in 2.0..4.01)
        assertTrue(decks.deckA.playing)
        decks.deckA.loopBeats(4.0) // toggle off
        assertFalse(decks.deckA.loopOn)
        assertTrue(decks.deckA.setLoop(6.0, 7.0))
        decks.deckA.seekSeconds(6.5); decks.deckA.play()
        decks.renderBlock(SAMPLE_RATE * 3)
        assertTrue(decks.deckA.positionSec in 6.0..7.01)
        decks.deckA.exitLoop()
        assertFalse(decks.deckA.setLoop(7.0, 6.0))
        assertFalse(decks.deckA.setLoop(Double.NaN, 7.0))
    }

    @Test
    fun hotCuesSetJumpClear() {
        val decks = DjDecks()
        decks.deckA.load("A", DjSourceKind.VOCAL, stereo(8.0))
        decks.deckA.seekSeconds(1.0); assertTrue(decks.deckA.hotCue(0))
        decks.deckA.seekSeconds(3.0); assertTrue(decks.deckA.hotCue(1))
        decks.deckA.seekSeconds(6.0)
        assertTrue(decks.deckA.hotCue(0))
        assertEquals(1.0, decks.deckA.positionSec, 0.001)
        assertTrue(decks.deckA.hotCue(1))
        assertEquals(3.0, decks.deckA.positionSec, 0.001)
        decks.deckA.clearHotCue(0)
        decks.deckA.seekSeconds(5.0)
        assertTrue(decks.deckA.hotCue(0)) // sets again here
        assertEquals(5.0, decks.deckA.positionSec, 0.001)
        assertFalse(decks.deckA.hotCue(9))
        assertFalse(decks.deckA.hotCue(-1))
    }

    @Test
    fun syncMatchesBpmAndPhasePlainRefusals() {
        val decks = DjDecks()
        decks.deckA.load("A", DjSourceKind.SONG, clicks(16.0, 128.0), 128.0)
        decks.deckB.load("B", DjSourceKind.EXPORT, clicks(16.0, 120.0), 120.0)
        decks.deckA.seekSeconds(1.0)
        decks.deckB.seekSeconds(0.25) // half a beat in at 120
        val words = decks.deckB.syncTo(decks.deckA)
        assertTrue(words, words.contains("128"))
        assertEquals(128.0, decks.deckB.effectiveBpm, 0.1)
        // Phase: B now sits at the same place inside the beat as A.
        val beatSec = 60.0 / 120.0
        val phase = (decks.deckB.positionSec % beatSec) / beatSec
        val otherBeatSec = 60.0 / 128.0
        val otherPhase = (decks.deckA.positionSec % otherBeatSec) / otherBeatSec
        assertEquals(otherPhase, phase, 0.05)
        // Refusals change nothing.
        val empty = DjDecks()
        assertTrue(empty.deckA.syncTo(empty.deckB).contains("Load"))
        decks.deckB.bpm = 0.0
        val tempoBefore = decks.deckB.tempoRate
        assertTrue(decks.deckB.syncTo(decks.deckA).contains("BPM"))
        assertEquals(tempoBefore, decks.deckB.tempoRate, 0.0001)
    }

    @Test
    fun eqAndFilterShapeTheSound() {
        fun renderWith(configure: (DjDeck) -> Unit): FloatArray {
            val decks = DjDecks()
            // Low + high tones together.
            val frames = SAMPLE_RATE * 2
            val audio = FloatArray(frames * 2) { i ->
                val t = (i / 2).toDouble() / SAMPLE_RATE
                ((sin(2 * PI * 60.0 * t) + sin(2 * PI * 8000.0 * t)) * 0.3).toFloat()
            }
            decks.deckA.load("A", DjSourceKind.FILE, audio)
            decks.crossfader = -1f
            configure(decks.deckA)
            decks.deckA.play()
            decks.renderBlock(SAMPLE_RATE / 2) // settle filters
            return decks.renderBlock(SAMPLE_RATE / 2)
        }
        fun bandEnergy(audio: FloatArray, hz: Double): Double {
            var re = 0.0; var im = 0.0
            for (i in 0 until audio.size / 2) {
                val t = i.toDouble() / SAMPLE_RATE
                re += audio[i * 2] * cos(2 * PI * hz * t)
                im += audio[i * 2] * sin(2 * PI * hz * t)
            }
            return sqrt(re * re + im * im) / (audio.size / 2)
        }
        val flat = renderWith { }
        val lowCut = renderWith { it.eqLow = -1f }
        val highCut = renderWith { it.eqHigh = -1f }
        val dark = renderWith { it.filter = -1f }
        val thin = renderWith { it.filter = 1f }
        for (a in listOf(flat, lowCut, highCut, dark, thin)) good(a, "eq/filter")
        assertTrue("low EQ cut removes bass",
            bandEnergy(lowCut, 60.0) < bandEnergy(flat, 60.0) * 0.5)
        assertTrue("high EQ cut removes treble",
            bandEnergy(highCut, 8000.0) < bandEnergy(flat, 8000.0) * 0.5)
        assertTrue("filter dark removes treble",
            bandEnergy(dark, 8000.0) < bandEnergy(flat, 8000.0) * 0.5)
        assertTrue("filter thin removes bass",
            bandEnergy(thin, 60.0) < bandEnergy(flat, 60.0) * 0.5)
    }

    @Test
    fun bpmEstimateFromClicksAndHonestUnknown() {
        val est120 = DjDeck.estimateBpm(clicks(16.0, 120.0))
        assertTrue("120 estimate was $est120", est120 in 115.0..125.0)
        val est140 = DjDeck.estimateBpm(clicks(16.0, 140.0))
        assertTrue("140 estimate was $est140", est140 in 133.0..147.0)
        assertEquals(0.0, DjDeck.estimateBpm(FloatArray(SAMPLE_RATE * 2)), 0.001)
        assertEquals(0.0, DjDeck.estimateBpm(stereo(2.0)), 0.001)
    }

    @Test
    fun libraryTidyGroupsDedupesAndDescribes() {
        val entries = listOf(
            DjLibraryEntry("take2.wav", DjSourceKind.VOCAL),
            DjLibraryEntry("mix.wav", DjSourceKind.EXPORT),
            DjLibraryEntry("take1.wav", DjSourceKind.VOCAL),
            DjLibraryEntry("mix.wav", DjSourceKind.EXPORT),
            DjLibraryEntry("", DjSourceKind.FILE),
            DjLibraryEntry("My Song", DjSourceKind.SONG),
            DjLibraryEntry("old.wav", DjSourceKind.RECENT, "content://x")
        )
        val tidy = DjLibrary.tidy(entries)
        assertEquals(5, tidy.size)
        assertEquals(DjSourceKind.SONG, tidy[0].kind)
        assertEquals("take1.wav", tidy.first { it.kind == DjSourceKind.VOCAL }.name)
        assertEquals("Export: mix.wav",
            DjLibrary.describe(tidy.first { it.kind == DjSourceKind.EXPORT }))
    }

    @Test
    fun projectUntouchedByWholeDjSession() {
        // A real project, rendered onto a deck like the Load menu
        // does, then a full DJ session: project JSON identical.
        val project = Project(name = "Isolation", bpm = 132.0)
        val pattern = project.patterns[0]
        for (s in 0 until 32 step 4)
            pattern.channel(InstrumentId.KICK).notes.add(
                NoteEvent(s.toDouble(), 1.0, 36, 0.9f))
        for (s in 0 until 32 step 2)
            pattern.channel(InstrumentId.BASS).notes.add(
                NoteEvent(s.toDouble(), 1.5, 38, 0.9f))
        project.blocks.addAll(listOf(Block(0, 0), Block(0, 2)))
        VocalGridRows.ensureDefaultRows(project)
        val vocal = FloatArray(SAMPLE_RATE * 4) { i ->
            (sin(2 * PI * 262.0 * i / SAMPLE_RATE) * 0.4).toFloat()
        }
        val vocalBefore = vocal.copyOf()
        val before = ProjectIO.save(project)

        val decks = DjDecks()
        val rendered = Engine.renderProject(project, mapOf("take.wav" to vocal))
        assertNull(decks.deckA.load(project.name, DjSourceKind.SONG, rendered, project.bpm))
        assertNull(decks.deckB.loadMono("take.wav", DjSourceKind.VOCAL, vocal))
        decks.deckA.play(); decks.deckB.play()
        decks.deckB.syncTo(decks.deckA)
        decks.deckA.loopBeats(4.0)
        decks.deckA.scratch(1.5); decks.renderBlock(SAMPLE_RATE)
        decks.deckA.scratch(null)
        decks.crossfader = 0.7f
        decks.deckA.eqLow = -0.5f; decks.deckB.filter = 0.4f
        decks.deckA.hotCue(0); decks.deckA.cue()
        val mix = decks.renderBlock(SAMPLE_RATE * 2)
        good(mix, "dj session mix")
        assertTrue(rmsOf(mix) > 0.01)
        decks.stopAll()
        assertFalse(decks.deckA.playing); assertFalse(decks.deckB.playing)
        assertEquals(before, ProjectIO.save(project))
        assertArrayEquals(vocalBefore, vocal, 0f)
    }

    @Test
    fun stressRandomDjOpsStayFiniteAndBounded() {
        val decks = DjDecks()
        decks.deckA.load("A", DjSourceKind.SONG, clicks(32.0, 128.0), 128.0)
        decks.deckB.load("B", DjSourceKind.EXPORT, stereo(32.0, 330.0), 124.0)
        val random = Random(191919)
        decks.deckA.play(); decks.deckB.play()
        repeat(400) {
            val deck = decks.deck(random.nextInt(2))
            when (random.nextInt(12)) {
                0 -> deck.togglePlay()
                1 -> deck.cue()
                2 -> deck.hotCue(random.nextInt(4))
                3 -> deck.loopBeats(listOf(0.5, 1.0, 2.0, 4.0, 8.0)[random.nextInt(5)])
                4 -> deck.tempoRate = 0.5 + random.nextDouble()
                5 -> deck.pitchSemitones = random.nextDouble(-12.0, 12.0)
                6 -> {
                    deck.eqLow = random.nextFloat() * 2 - 1
                    deck.eqMid = random.nextFloat() * 2 - 1
                    deck.eqHigh = random.nextFloat() * 2 - 1
                    deck.filter = random.nextFloat() * 2 - 1
                }
                7 -> decks.crossfader = random.nextFloat() * 2 - 1
                8 -> deck.scratch(
                    if (random.nextBoolean()) random.nextDouble(-3.0, 3.0) else null)
                9 -> deck.syncTo(decks.deck(1 - random.nextInt(2)))
                10 -> deck.seekFraction(random.nextDouble())
                else -> deck.volume = random.nextFloat() * 1.5f
            }
            if (it % 10 == 9) {
                val block = decks.renderBlock(4096)
                good(block, "stress block $it")
                for (d in listOf(decks.deckA, decks.deckB)) {
                    assertTrue(d.positionFrames.isFinite())
                    assertTrue(d.positionFrames >= 0.0)
                    assertTrue(d.positionFrames <= d.frames.toDouble())
                }
            }
        }
        decks.stopAll()
        good(decks.renderBlock(SAMPLE_RATE), "after stop all")
    }

    @Test
    fun longTracksAndManyBlocksRenderWindows() {
        val decks = DjDecks()
        decks.deckA.load("Long A", DjSourceKind.EXPORT, clicks(120.0, 126.0), 126.0)
        decks.deckB.load("Long B", DjSourceKind.SONG, stereo(120.0, 196.0), 126.0)
        decks.deckA.play(); decks.deckB.play()
        decks.deckB.syncTo(decks.deckA)
        for (seek in listOf(0.0, 30.0, 60.0, 110.0)) {
            decks.deckA.seekSeconds(seek); decks.deckB.seekSeconds(seek)
            decks.crossfader = (seek / 60.0 - 1.0).toFloat().coerceIn(-1f, 1f)
            val block = decks.renderBlock(SAMPLE_RATE * 2)
            good(block, "long window $seek")
            assertTrue("window $seek non-silent", rmsOf(block) > 0.01)
        }
    }
}
