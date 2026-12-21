package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.Channel
import com.bunny.darktonedawlite.engine.InstrumentId
import com.bunny.darktonedawlite.engine.Limiter
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.PlayMode
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.RenderSession
import com.bunny.darktonedawlite.engine.SAMPLE_RATE
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalGridRows
import com.bunny.darktonedawlite.engine.VocalPreset
import com.bunny.darktonedawlite.engine.Voice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3.32 stress fix (Dec 21 2026): lots of keys fast/at once
 * over a playing dense grid + vocals went distorted/choppy.
 * Measured before: voices were removed instantly at the cap
 * (click/chop), dense sums were crushed at the ceiling, and
 * a very hot sum flat-clipped in the limiter. These tests
 * pin the fix: smooth quietest-voice stealing, polyphony
 * gain, lookahead limiter, reused render buffer, and normal
 * songs untouched.
 */
class Stress332Test {

    private fun denseProject(rows: Int): Project {
        val p = Project(name = "Dense", bpm = 200.0)
        val pat = Pattern("Dense", 64, mutableListOf())
        val ids = InstrumentId.values()
        for (r in 0 until rows) {
            val ch = Channel.defaultFor(ids[r % ids.size])
            ch.delaySend = 0.3f; ch.reverbSend = 0.3f; ch.chorusSend = 0.2f
            for (s in 0 until 64) ch.notes.add(
                NoteEvent(s.toDouble(), 4.0,
                    ch.instrument.defaultMidi + (s / 4) % 5, 0.95f))
            pat.channels.add(ch)
        }
        p.patterns.clear(); p.patterns.add(pat); p.blocks.clear()
        for (b in 0 until 32) p.blocks.add(Block(0, b * 4))
        VocalGridRows.ensureDefaultRows(p)
        return p
    }

    private fun peak(a: FloatArray): Float = a.maxOfOrNull { abs(it) } ?: 0f
    private fun rms(a: FloatArray): Double =
        sqrt(a.sumOf { it.toDouble() * it } / maxOf(1, a.size))
    private fun ceilPct(a: FloatArray): Double =
        100.0 * a.count { abs(it) >= 0.989f } / maxOf(1, a.size)

    @Test fun keysOverPlayingSongWithVocalsStayClean() {
        val p = denseProject(24)
        val tone = FloatArray(48000 * 4) { i ->
            (sin(2.0 * Math.PI * 220 * i / 48000.0) * 0.35).toFloat()
        }
        for (i in 0 until 6) {
            val vc = VocalClip("v.wav", 0, VocalPreset.CLASSIC_HELLEKTRO)
            vc.durationSteps = 64.0
            p.vocalClips.add(vc)
            VocalGridRows.moveBlock(p, vc, i % 3, (i % 4) * 16.0)
        }
        val s = RenderSession(p, mapOf("v.wav" to tone), emptyMap(), emptyMap())
        s.mode = PlayMode.SONG; s.loopSong = true
        val out = ArrayList<Float>()
        val offs = ArrayList<Triple<Int, InstrumentId, Int>>()
        for (block in 0 until 750) {
            if (block % 4 == 0) for (c in 0 until 4) {
                val inst = InstrumentId.values()[
                    (block + c * 11) % InstrumentId.values().size]
                val midi = 36 + (block * 3 + c * 7) % 48
                s.liveNoteOn(inst, midi, 0.95f, -1)
                offs.add(Triple(block + 10, inst, midi))
            }
            val it = offs.iterator()
            while (it.hasNext()) {
                val (at, inst, midi) = it.next()
                if (block >= at) { s.liveNoteOff(inst, midi); it.remove() }
            }
            for (v in s.renderBlock(1024)) out.add(v)
            assertTrue("voices bounded ${s.activeVoiceCount}",
                s.activeVoiceCount <= 48)
        }
        val a = out.toFloatArray()
        assertTrue("finite", a.all { it.isFinite() })
        assertTrue("peak ${peak(a)}", peak(a) <= 0.9901f)
        assertTrue("ceiling samples ${ceilPct(a)}%", ceilPct(a) < 0.05)
        assertTrue("audible ${rms(a)}", rms(a) > 0.03)
    }

    @Test fun denseGridCleanAndNormalSongUntouched() {
        fun render(rows: Int): FloatArray {
            val s = RenderSession(denseProject(rows))
            s.mode = PlayMode.SONG; s.loopSong = true
            Voice.resetSeeds()
            val out = FloatArray(1024 * 2 * 400)
            for (b in 0 until 400) {
                s.renderBlock(1024).copyInto(out, b * 2048)
            }
            return out
        }
        val dense = render(32)
        assertTrue("dense peak ${peak(dense)}", peak(dense) <= 0.9901f)
        assertTrue("dense ceiling ${ceilPct(dense)}%", ceilPct(dense) < 0.05)
        assertTrue("dense audible ${rms(dense)}", rms(dense) > 0.03)
        val normal = render(6)
        assertTrue("normal peak ${peak(normal)}", peak(normal) <= 0.9901f)
        assertTrue("normal still loud ${rms(normal)}", rms(normal) > 0.05)
    }

    @Test fun limiterHotSumsStayClean() {
        for (amp in floatArrayOf(1.5f, 4f, 10f)) {
            val n = 48000
            val hot = FloatArray(n * 2) { i ->
                (sin(2.0 * Math.PI * 1000.0 * (i / 2) / SAMPLE_RATE) * amp).toFloat()
            }
            Limiter(SAMPLE_RATE).apply { ceiling = 0.99f }
                .process(hot, 0, n)
            assertTrue("amp $amp peak ${peak(hot)}", peak(hot) <= 0.9901f)
            fun mag(hz: Double): Double {
                var re = 0.0; var im = 0.0
                for (i in 0 until n) {
                    val ph = 2.0 * Math.PI * hz * i / SAMPLE_RATE
                    re += hot[i * 2] * cos(ph); im += hot[i * 2] * sin(ph)
                }
                return sqrt(re * re + im * im) * 2.0 / n
            }
            val fund = mag(1000.0)
            var harm = 0.0
            for (h in 2..7) { val m = mag(1000.0 * h); harm += m * m }
            val thd = 100.0 * sqrt(harm) / fund
            assertTrue("amp $amp limiter THD $thd%", thd < 1.0)
        }
    }

    @Test fun renderBlockIntoMatchesRenderBlock() {
        fun blocked(into: Boolean): FloatArray {
            val s = RenderSession(denseProject(8))
            s.mode = PlayMode.SONG; s.loopSong = true
            Voice.resetSeeds()
            val out = FloatArray(1024 * 2 * 100)
            val buf = FloatArray(1024 * 2)
            for (b in 0 until 100) {
                if (into) {
                    assertEquals(1024, s.renderBlockInto(buf, 1024))
                    buf.copyInto(out, b * 2048)
                } else {
                    s.renderBlock(1024).copyInto(out, b * 2048)
                }
            }
            return out
        }
        val a = blocked(false); val b = blocked(true)
        for (i in a.indices) assertEquals("sample $i",
            a[i].toDouble(), b[i].toDouble(), 1e-6)
    }
}
