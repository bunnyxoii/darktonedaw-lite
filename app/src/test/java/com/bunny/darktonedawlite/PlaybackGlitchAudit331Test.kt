package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.AudioClip
import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.DemoProject
import com.bunny.darktonedawlite.engine.Engine
import com.bunny.darktonedawlite.engine.Limiter
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.PlayMode
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.RenderSession
import com.bunny.darktonedawlite.engine.SAMPLE_RATE
import com.bunny.darktonedawlite.engine.SampleRows
import com.bunny.darktonedawlite.engine.StudioTools
import com.bunny.darktonedawlite.engine.VocalChain
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalGridRows
import com.bunny.darktonedawlite.engine.VocalPreset
import com.bunny.darktonedawlite.engine.Voice
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3.31 playback glitch/distortion audit (grid, vocals, sample
 * rows, exports). Measured before the fix: rendering the same
 * song in 256-frame vs 4096-frame blocks differed by up to
 * 0.046 per sample (choke/retrigger landed differently), so
 * live playback could glitch differently from export. Fixed
 * 256-frame internal chunks make every caller identical.
 */
class PlaybackGlitchAudit331Test {

    private fun peak(a: FloatArray): Float =
        a.maxOfOrNull { abs(it) } ?: 0f

    private fun clippedPct(a: FloatArray): Double =
        100.0 * a.count { abs(it) >= 0.989f } / maxOf(1, a.size)

    private fun sineStereo(sec: Double, hz: Double, amp: Float): FloatArray {
        val n = (sec * SAMPLE_RATE).toInt()
        return FloatArray(n * 2) { i ->
            (sin(2.0 * Math.PI * hz * (i / 2) / SAMPLE_RATE) * amp).toFloat()
        }
    }

    private fun sineMono(sec: Double, hz: Double, amp: Float): FloatArray {
        val n = (sec * SAMPLE_RATE).toInt()
        return FloatArray(n) {
            (sin(2.0 * Math.PI * hz * it / SAMPLE_RATE) * amp).toFloat()
        }
    }

    @Test
    fun liveBlockSizeAndExportBlockSizeRenderIdentically() {
        fun blocked(block: Int): FloatArray {
            Voice.resetSeeds()
            val s = RenderSession(DemoProject.create())
            s.mode = PlayMode.PATTERN
            s.seekStep(0.0)
            val out = ArrayList<Float>()
            var done = 0
            while (done < SAMPLE_RATE * 2) {
                for (v in s.renderBlock(block)) out.add(v)
                done += block
            }
            return out.toFloatArray()
        }
        val small = blocked(1024)
        val live = blocked(1024)
        val export = blocked(4096)
        var maxDiff = 0f
        for (i in 0 until minOf(small.size, live.size, export.size)) {
            maxDiff = maxOf(maxDiff, abs(small[i] - live[i]),
                abs(small[i] - export[i]))
        }
        assertTrue("block-size max diff $maxDiff", maxDiff < 0.0001f)
    }

    @Test
    fun denseGridVocalsSampleRowAndExportsStayUnderCeiling() {
        val pat = Pattern("Dense", 32)
        for (ch in pat.channels) {
            ch.volume = 1.0f
            for (s in 0 until 32 step 2) {
                ch.notes.add(NoteEvent(s.toDouble(), 1.0, 48, 1.0f))
            }
        }
        val dense = Project(
            name = "Dense", bpm = 140.0,
            patterns = mutableListOf(pat),
            blocks = mutableListOf(Block(0, 0), Block(0, 2)))
        VocalGridRows.ensureDefaultRows(dense)
        val denseOut = Engine.renderProject(dense)
        assertTrue(peak(denseOut) <= 0.9901f)
        assertTrue("dense clipped ${clippedPct(denseOut)}%",
            clippedPct(denseOut) < 0.01)

        val vox = DemoProject.create()
        VocalGridRows.ensureDefaultRows(vox)
        vox.vocalClips.add(VocalClip(
            "vox.wav", 0, VocalPreset.CLASSIC_HELLEKTRO, 1.0f,
            VocalChain.paramsFor(VocalPreset.CLASSIC_HELLEKTRO),
            trackId = 1))
        val voxOut = Engine.renderProject(
            vox, mapOf("vox.wav" to sineMono(4.0, 220.0, 0.9f)))
        assertTrue(peak(voxOut) <= 0.9901f)
        assertTrue(clippedPct(voxOut) < 0.01)

        val sProject = DemoProject.create()
        val row = SampleRows.ensureDefaultRow(sProject).first()
        val clip = AudioClip(
            "song.wav", "song", durationSec = 8.0, volume = 1.0f)
        SampleRows.placeOnRow(sProject, clip, row.id, 0.0)
        val sampleOut = Engine.renderProject(
            sProject, emptyMap(),
            mapOf("song.wav" to sineStereo(8.0, 330.0, 0.95f)))
        assertTrue(peak(sampleOut) <= 0.9901f)
        assertTrue(clippedPct(sampleOut) < 0.01)

        val demoAudio = Engine.renderProject(DemoProject.create())
        for ((preset, ceiling) in listOf(
            "Streaming" to 0.95f, "Club Loud" to 0.97f,
            "Raw Demo" to 0.95f)) {
            val mastered = StudioTools.master(
                demoAudio, SAMPLE_RATE, preset, true, false).audio
            assertTrue("$preset peak ${peak(mastered)}",
                peak(mastered) <= ceiling + 0.0001f)
        }
    }

    @Test
    fun limiterHotSineStaysClean() {
        val hot = sineStereo(1.0, 1000.0, 1.5f)
        Limiter(SAMPLE_RATE).apply { ceiling = 0.99f }
            .process(hot, 0, hot.size / 2)
        assertTrue(peak(hot) <= 0.9901f)
        val n = hot.size / 2
        fun mag(hz: Double): Double {
            var re = 0.0; var im = 0.0
            for (i in 0 until n) {
                val ph = 2.0 * Math.PI * hz * i / SAMPLE_RATE
                re += hot[i * 2] * kotlin.math.cos(ph)
                im += hot[i * 2] * sin(ph)
            }
            return sqrt(re * re + im * im) * 2.0 / n
        }
        val fund = mag(1000.0)
        var harm = 0.0
        for (h in 2..7) { val m = mag(1000.0 * h); harm += m * m }
        val thdPct = 100.0 * sqrt(harm) / fund
        assertTrue("limiter THD $thdPct%", thdPct < 1.0)
    }
}
