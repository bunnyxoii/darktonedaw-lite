package com.bunny.cryptwave

import com.bunny.cryptwave.engine.LiveVocalProcessor
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.SAMPLE_RATE
import com.bunny.cryptwave.engine.VocalChain
import com.bunny.cryptwave.engine.VocalClip
import com.bunny.cryptwave.engine.VocalPreset
import com.bunny.cryptwave.engine.peakOf
import com.bunny.cryptwave.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * V3.5 mid + high distorted screams (MID-HIGH-SCREAM-RESEARCH.md):
 * generic names, mid pitch near the voice, high pitch layers up,
 * and Pitch/Tone moves heard live while listening.
 */
class MidHighScreamTest {

    private val mid = listOf(
        VocalPreset.MID_RIOT_SCREAM,
        VocalPreset.MID_CLUSTER_SHOUT,
        VocalPreset.FACTORY_MID_GROWL
    )
    private val high = listOf(
        VocalPreset.HIGH_TERROR_SCREAM,
        VocalPreset.HIGH_CLUSTER_BANSHEE,
        VocalPreset.GLASS_SHRIEK,
        VocalPreset.SIREN_RIOT
    )

    private fun vocalLike(seconds: Double = 1.0, hz: Double = 196.0): FloatArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = 0.75 + 0.25 * sin(2 * PI * 4.0 * t)
            ((sin(2 * PI * hz * t) * 0.55 +
                sin(2 * PI * hz * 2 * t) * 0.25 +
                sin(2 * PI * hz * 3.01 * t) * 0.12) * env * 0.6).toFloat()
        }
    }

    @Test
    fun namesAreExactAndGeneric() {
        assertEquals(
            listOf("Mid Riot Scream", "Mid Cluster Shout", "Factory Mid Growl"),
            mid.map { it.displayName }
        )
        assertEquals(
            listOf(
                "High Terror Scream", "High Cluster Banshee",
                "Glass Shriek", "Siren Riot"
            ),
            high.map { it.displayName }
        )
        assertEquals(59, VocalPreset.values().size) // +9 Voice Pitcher (3.24)
    }

    @Test
    fun midPitchNearVoiceHighPitchUp() {
        for (preset in mid) {
            val params = VocalChain.paramsFor(preset)
            assertTrue(
                "$preset mid pitch ${params.pitchShift}",
                params.pitchShift in -2.0..2.0
            )
            assertTrue("$preset cluster", params.cluster >= 0.65f)
            assertTrue("$preset distorted", params.grit >= 0.55f)
            assertTrue("$preset de-essed", params.deEss >= 0.5f)
            assertTrue("$preset formant down", params.formantShift < 0.0)
        }
        for (preset in high) {
            val params = VocalChain.paramsFor(preset)
            assertTrue(
                "$preset high pitch ${params.pitchShift}",
                params.pitchShift in 5.0..10.0
            )
            assertTrue("$preset cluster", params.cluster >= 0.70f)
            assertTrue("$preset distorted", params.grit >= 0.45f)
            assertTrue("$preset strong de-ess", params.deEss >= 0.75f)
            assertTrue("$preset formant up", params.formantShift > 0.0)
            assertTrue("$preset bright tone", params.toneEq > 0f)
        }
        // Every preset is its own sound, not a copy of another.
        val all = (mid + high).map { VocalChain.paramsFor(it) }
        for (i in all.indices) for (j in i + 1 until all.size) {
            assertTrue(
                "presets $i/$j identical",
                all[i].pitchShift != all[j].pitchShift ||
                    all[i].cluster != all[j].cluster ||
                    all[i].grit != all[j].grit ||
                    all[i].toneEq != all[j].toneEq
            )
        }
    }

    @Test
    fun everyNewPresetSoundsSafeAndDifferentFromClean() {
        val input = vocalLike()
        val clean = VocalChain.process(input, SAMPLE_RATE, VocalPreset.CLEAN)
        for (preset in mid + high) {
            val out = VocalChain.process(input, SAMPLE_RATE, preset)
            assertTrue("$preset silent", rmsOf(out) > 0.01)
            assertTrue("$preset clipped ${peakOf(out)}", peakOf(out) <= 0.99f)
            assertTrue("$preset not finite", out.all { it.isFinite() })
            val n = minOf(clean.size, out.size)
            var diff = 0.0
            for (i in 0 until n) {
                val d = (clean[i] - out[i]).toDouble()
                diff += d * d
            }
            assertTrue(
                "$preset sounds like clean",
                sqrt(diff / n) > 0.02
            )
        }
    }

    @Test
    fun pitchAndToneMovesAreHeardLive() {
        val input = vocalLike(2.0)
        fun stream(moveAtBlock: Int): FloatArray {
            val params = VocalChain.paramsFor(VocalPreset.HIGH_TERROR_SCREAM)
            val processor = LiveVocalProcessor(VocalPreset.HIGH_TERROR_SCREAM)
            processor.rawPeak = input.maxOfOrNull { abs(it) } ?: 0f
            val block = 1024
            val out = FloatArray(input.size * 2)
            val inBuf = FloatArray(block)
            val outBuf = FloatArray(block * 2)
            var pos = 0
            var blockIndex = 0
            while (pos < input.size) {
                if (blockIndex == moveAtBlock) {
                    // Bunny drags Pitch down and Tone dark, mid-play.
                    params.pitchShift = -4.0
                    params.toneEq = -0.9f
                }
                val n = minOf(block, input.size - pos)
                inBuf.fill(0f)
                input.copyInto(inBuf, 0, pos, pos + n)
                processor.processBlock(inBuf, 0, block, params, 140.0, outBuf, 0)
                outBuf.copyInto(out, pos * 2, 0, n * 2)
                pos += n
                blockIndex++
            }
            return out
        }
        val control = stream(-1)
        val live = stream(40)
        fun diffRms(from: Int, to: Int): Double {
            var sum = 0.0
            for (i in from until minOf(to, control.size)) {
                val d = (control[i] - live[i]).toDouble()
                sum += d * d
            }
            return sqrt(sum / maxOf(1, minOf(to, control.size) - from))
        }
        val before = diffRms(SAMPLE_RATE / 2, 40 * 1024 * 2 - 2048)
        val after = diffRms((40 * 1024 + 8192) * 2, live.size)
        assertTrue("same before the move: $before", before < 0.01)
        assertTrue("pitch/tone move heard right away: $after", after > 0.03)
        assertTrue("peak safe", peakOf(live) <= 0.99f)
    }

    @Test
    fun newPresetsSaveAndLoadExactly() {
        val project = Project("T", 140.0)
        for ((index, preset) in (mid + high).withIndex()) {
            val clip = VocalClip("take$index.wav", 0, preset)
            clip.params.pitchShift += 1.0
            clip.params.toneEq = -0.25f
            project.vocalClips.add(clip)
        }
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(mid + high, loaded.vocalClips.map { it.preset })
        for ((index, preset) in (mid + high).withIndex()) {
            val expected = VocalChain.paramsFor(preset)
            assertEquals(
                expected.pitchShift + 1.0,
                loaded.vocalClips[index].params.pitchShift, 0.0
            )
            assertEquals(-0.25f, loaded.vocalClips[index].params.toneEq, 0f)
        }
    }
}
