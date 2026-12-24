package com.bunny.cryptwave

import com.bunny.cryptwave.engine.Channel
import com.bunny.cryptwave.engine.Engine
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.SAMPLE_RATE
import com.bunny.cryptwave.engine.VocalClip
import com.bunny.cryptwave.engine.VocalPreset
import com.bunny.cryptwave.engine.rmsOf
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

/**
 * V3.5 Play Vocal Track buttons under the grid: each chosen track
 * plays as the grid cycles, tracks are independent, and a long
 * vocal is never doubled up on itself. This is the same render
 * path Record Whole Mix captures.
 */
class GridVocalTracksTest {

    private fun burst(seconds: Double = 0.5, hz: Double = 440.0): FloatArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(n) { i ->
            if (i < SAMPLE_RATE / 5) {
                (sin(2 * PI * hz * i / SAMPLE_RATE) * 0.8).toFloat()
            } else 0f
        }
    }

    private fun projectWithTracks(): Project {
        val kick = Channel.defaultFor(InstrumentId.KICK)
        val project = Project("T", 120.0)
        project.patterns.clear()
        project.patterns.add(Pattern("Grid", 16, mutableListOf(kick)))
        project.vocalClips.add(
            VocalClip("one.wav", 0, VocalPreset.CLEAN, name = "One")
        )
        project.vocalClips.add(
            VocalClip("two.wav", 0, VocalPreset.CLEAN, name = "Two")
        )
        return project
    }

    private fun rmsWindow(audio: FloatArray, fromSec: Double, toSec: Double): Double {
        val from = (fromSec * SAMPLE_RATE * 2).toInt()
        val to = minOf(audio.size, (toSec * SAMPLE_RATE * 2).toInt())
        return rmsOf(audio.copyOfRange(from, to))
    }

    @Test
    fun chosenTrackPlaysAgainAsGridCycles() {
        // 120 BPM, 16 steps = one 2-second cycle. Burst at the top
        // of cycle 1 and again at the top of cycle 2, quiet between.
        val project = projectWithTracks()
        val audio = Engine.renderPatternLoop(
            project, 0, 2,
            vocalAudio = mapOf("one.wav" to burst(), "two.wav" to burst()),
            patternVocalIndices = setOf(0)
        )
        assertTrue("cycle 1 vocal", rmsWindow(audio, 0.0, 0.4) > 0.02)
        assertTrue(
            "quiet between cycles",
            rmsWindow(audio, 1.2, 1.9) < rmsWindow(audio, 0.0, 0.4) * 0.5
        )
        assertTrue("cycle 2 vocal again", rmsWindow(audio, 2.0, 2.4) > 0.02)
    }

    @Test
    fun unchosenTracksStaySilentAndChosenMutedTrackPlays() {
        val project = projectWithTracks()
        val audio = mapOf("one.wav" to burst(), "two.wav" to burst())
        val none = Engine.renderPatternLoop(
            project, 0, 1, vocalAudio = audio, patternVocalIndices = emptySet()
        )
        assertTrue("no tracks chosen, no vocal", rmsOf(none) < 0.001)

        // Explicit Play wins over mute: she tapped that track.
        project.vocalClips[1].mute = true
        project.vocalsMuted = true
        val secondOnly = Engine.renderPatternLoop(
            project, 0, 1, vocalAudio = audio, patternVocalIndices = setOf(1)
        )
        assertTrue("chosen track sounds", rmsWindow(secondOnly, 0.0, 0.4) > 0.02)
    }

    @Test
    fun longVocalIsNotDoubledOnItself() {
        val project = projectWithTracks()
        val long = FloatArray(SAMPLE_RATE * 3) { i ->
            (sin(2 * PI * 330.0 * i / SAMPLE_RATE) * 0.6).toFloat()
        }
        // 3-second vocal over a 2-second grid cycle, 4 bars total:
        // cycle 2 must not be roughly twice as loud as cycle 1.
        val audio = Engine.renderPatternLoop(
            project, 0, 4,
            vocalAudio = mapOf("one.wav" to long),
            patternVocalIndices = setOf(0)
        )
        val cycle1 = rmsWindow(audio, 0.5, 1.5)
        val cycle2 = rmsWindow(audio, 2.5, 3.5)
        assertTrue("vocal sounding", cycle1 > 0.02)
        assertTrue(
            "not doubled: cycle1=$cycle1 cycle2=$cycle2",
            cycle2 < cycle1 * 1.6
        )
        // After it ends (3 s voice + effect tail) it starts again
        // on the next cycle after that: the 6-second cycle top.
        assertTrue("starts again later", rmsWindow(audio, 6.0, 6.6) > 0.02)
    }
}
