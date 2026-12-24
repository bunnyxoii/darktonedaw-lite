package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3.39 TEST (Bunny Dec 23, A16): music + vocals together
 * distorted/choppy sometimes — plain recorded voice with NO
 * effects over music playback, and maxed vocal FX too.
 * Root causes (probe musicvocals339/cryptwave): each side
 * budgeted CPU and gain as if the other was silent — poly
 * gain ignored vocals so the sum pumped the master
 * limiter (peak pinned 0.990, combined-vs-sum diffRms
 * 0.116), grid quality ignored vocal load and this-block
 * onsets, vocal tier ignored the grid until 64 voices,
 * and the live CPU guard never shed vocal DSP.
 * Fix: combined-load deterministic tiers + gain, smoother
 * gain/limiter, guard sheds vocals too. No sound dropped.
 */
class MusicVocals339Test {

    private fun heavyParams(): VocalParams =
        VocalChain.paramsFor(VocalPreset.CLASSIC_HELLEKTRO).apply {
            cluster = 1f; grit = 1f; metal = 1f; space = 1f
            monster = 1f; words = 0.5f
            pitchShift = -5.0; formantShift = -3.0
            distortionAmount = 0.8f; correctionStrength = 0.8f
            harmonizer = 0.8f; vocoderAmount = 0.6f
            flanger = 0.6f; phaser = 0.6f; stutter = 0.3f
            breathiness = 0.5f; chorusAmount = 1f
            delayAmount = 1f; reverbAmount = 1f
            ringModAmount = 0.8f; bitcrushAmount = 0.6f
            humRemove = 1f; clickReduce = 0.8f
            gateAmount = 0.5f; deEss = 0.8f
            telephone = 0.3f; whisperEnhance = 0.4f
            growlEnhance = 0.5f; normalize = true
        }

    private fun voice(seconds: Double = 8.0): FloatArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val f = 196.0 + 40.0 * sin(2 * PI * 0.7 * t)
            val env = 0.55 + 0.45 * sin(2 * PI * 2.3 * t)
            ((sin(2 * PI * f * t) * 0.6 +
                sin(2 * PI * f * 2.01 * t) * 0.25 +
                sin(2 * PI * f * 3.02 * t) * 0.12) *
                env * 0.85).toFloat()
        }
    }

    /** rows x staggered notes; plain = Clean preset, no stack. */
    private fun project(
        rows: Int, notesPerRow: Int, layers: Int,
        tracks: Int, heavy: Boolean
    ): Project {
        val insts = listOf(
            InstrumentId.LEAD, InstrumentId.PAD,
            InstrumentId.CHOIR, InstrumentId.PLUCK,
            InstrumentId.POWER_CHORD, InstrumentId.BASS,
            InstrumentId.KICK, InstrumentId.HAT
        )
        val chs = mutableListOf<Channel>()
        for (r in 0 until rows) {
            val ch = Channel.defaultFor(insts[r % insts.size])
            for (k in 0 until notesPerRow) {
                ch.notes.add(
                    NoteEvent(
                        k * 16.0 / notesPerRow, 4.0,
                        28 + ((r * 7 + k * 5) % 60), 0.85f
                    )
                )
            }
            chs.add(ch)
        }
        val p = Project(
            name = "MV339", bpm = 140.0,
            patterns = mutableListOf(Pattern("G", 16, chs)),
            masterVolume = 0.9f
        )
        p.blocks.add(Block(0, 0))
        for (t in 0 until tracks) {
            val clip = VocalClip(
                "v$t.wav", 0,
                if (heavy) VocalPreset.CLASSIC_HELLEKTRO
                else VocalPreset.CLEAN,
                params = if (heavy) heavyParams()
                else VocalChain.paramsFor(VocalPreset.CLEAN),
                name = "Take $t"
            )
            if (layers > 0) {
                clip.effectStack = (0 until layers).map {
                    VocalEffectLayer(
                        "L$it", VocalPreset.CLASSIC_HELLEKTRO,
                        heavyParams()
                    )
                }
            }
            p.vocalClips.add(clip)
        }
        return p
    }

    private class Res(
        val out: FloatArray, val minMs: Double,
        val maxPb: Int, val maxUnits: Int
    )

    private fun play(
        p: Project, tracks: Int, blocks: Int,
        monitorLayers: Int = -1
    ): Res {
        val audio = (0 until tracks).associate {
            "v$it.wav" to voice()
        }
        val s = RenderSession(p, audio)
        s.mode = PlayMode.PATTERN
        s.patternVocalIndices = (0 until tracks).toSet()
        s.voiceCap = 512
        s.seekStep(0.0)
        var mon: LiveMonitorProcessor? = null
        var monClip: VocalClip? = null
        val mic = ShortArray(256) {
            (sin(it * 0.05) * 20000).toInt().toShort()
        }
        val monOut = ShortArray(512)
        if (monitorLayers >= 0) {
            mon = LiveMonitorProcessor()
            mon.externalGridVoices = 24
            monClip = VocalClip(
                "m.wav", 0, VocalPreset.CLASSIC_HELLEKTRO,
                params = heavyParams()
            )
            if (monitorLayers > 0) {
                monClip.effectStack =
                    (0 until monitorLayers).map {
                        VocalEffectLayer(
                            "M$it",
                            VocalPreset.CLASSIC_HELLEKTRO,
                            heavyParams()
                        )
                    }
            }
        }
        val out = FloatArray(blocks * 2048)
        val buf = FloatArray(2048)
        var minMs = Double.MAX_VALUE
        var maxPb = 0
        var maxUnits = 0
        for (b in 0 until blocks) {
            val t0 = System.nanoTime()
            // Live CPU guard, as AudioPlayer drives it.
            val tv = s.soundingCountForTest()
            val q = when {
                tv > 150 -> 3; tv > 84 -> 2; tv > 42 -> 1
                else -> 0
            }
            s.qualityFloor = q
            s.vocalQualityFloor = q
            s.renderBlockInto(buf, 0, 1024)
            if (mon != null) repeat(4) {
                mon.processBlock(
                    mic, 256, monClip,
                    VocalPreset.CLASSIC_HELLEKTRO,
                    heavyParams(), 140.0, 0.8f, monOut
                )
            }
            if (b >= 30) {
                val ms = (System.nanoTime() - t0) / 1e6
                if (ms < minMs) minMs = ms
            }
            buf.copyInto(out, b * 2048)
            maxPb = maxOf(maxPb, s.playbackCountForTest())
            maxUnits = maxOf(maxUnits, s.vocalLayerUnitsForTest())
        }
        return Res(out, minMs, maxPb, maxUnits)
    }

    private fun rms(a: FloatArray): Double {
        var e = 0.0
        for (v in a) {
            assertTrue("finite", v.isFinite())
            e += v.toDouble() * v
        }
        return sqrt(e / a.size)
    }

    private fun peak(a: FloatArray): Float {
        var p = 0f
        for (v in a) if (abs(v) > p) p = abs(v)
        return p
    }

    private fun diffRms(a: FloatArray, b: FloatArray): Double {
        var e = 0.0
        for (i in a.indices) {
            val d = (a[i] - b[i]).toDouble()
            e += d * d
        }
        return sqrt(e / a.size)
    }

    /** Plain recorded voice + music, and maxed FX + music:
     *  clean peak, audible, every track/layer sounding,
     *  CPU fits with weak-device headroom. */
    @Test fun plainAndMaxedVoiceWithMusicClean() {
        data class Case(
            val name: String, val rows: Int, val npr: Int,
            val layers: Int, val tracks: Int,
            val heavy: Boolean, val mon: Int = -1
        )
        val cases = listOf(
            Case("plain grid16x4+1v", 16, 4, 0, 1, false),
            Case("plain grid32x8+1v", 32, 8, 0, 1, false),
            Case("plain grid64x4+2v", 64, 4, 0, 2, false),
            Case("maxed grid32x8+4L", 32, 8, 4, 1, true),
            Case("plain+monitor", 16, 4, 0, 1, false, 1),
            Case("maxed+monitor4", 32, 8, 4, 1, true, 4)
        )
        // Warm JIT.
        play(project(16, 4, 2, 1, true), 1, 94)
        for (c in cases) {
            val r = play(
                project(c.rows, c.npr, c.layers, c.tracks, c.heavy),
                c.tracks, 282, c.mon
            )
            var over = 0
            for (v in r.out) if (abs(v) > 0.985f) over++
            val overPct = 100.0 * over / r.out.size
            val crest = 20 * log10(peak(r.out) / rms(r.out))
            println(
                "MV339 ${c.name} minMs=${"%.2f".format(r.minMs)} " +
                    "weakX2=${"%.2f".format(r.minMs * 2)} " +
                    "peak=${"%.3f".format(peak(r.out))} " +
                    "rms=${"%.4f".format(rms(r.out))} " +
                    "crest=${"%.1f".format(crest)}dB " +
                    ">0.985=${"%.3f".format(overPct)}% " +
                    "pb=${r.maxPb} units=${r.maxUnits}"
            )
            assertTrue("${c.name} audible", rms(r.out) > 0.05)
            assertTrue(
                "${c.name} peak ${peak(r.out)}",
                peak(r.out) <= 0.995f
            )
            assertTrue(
                "${c.name} limiter-pinned samples $overPct%",
                overPct < 0.05
            )
            assertEquals(
                "${c.name} every track sounding",
                c.tracks, r.maxPb
            )
            assertEquals(
                "${c.name} every layer sounding",
                c.tracks * maxOf(1, c.layers), r.maxUnits
            )
            // Monitor runs on its own thread/core on the
            // phone; here it is interleaved on one thread as
            // a contention proxy, so that case asserts the
            // box budget and reports the weak model.
            if (c.mon >= 0) {
                assertTrue(
                    "${c.name} box fit min=${r.minMs}",
                    r.minMs < 21.33
                )
            } else {
                assertTrue(
                    "${c.name} weak-device fit min=${r.minMs}",
                    r.minMs * 2 < 21.33
                )
            }
        }
    }

    /** Combined sum takes headroom instead of slamming
     *  the limiter (3.38 probe: peak pinned 0.990, crest
     *  11.7 dB plain / 11.1 maxed, voice ducked by fast
     *  poly-gain attack). */
    @Test fun combinedGainStaging() {
        val both = play(project(16, 4, 0, 1, false), 1, 282).out
        val mus = play(project(16, 4, 0, 0, false), 0, 282).out
        val voc = play(project(0, 0, 0, 1, false), 1, 282).out
        val sum = FloatArray(both.size) { mus[it] + voc[it] }
        val d = diffRms(both, sum)
        println(
            "MV339 combinedVsSum diffRms=${"%.4f".format(d)} " +
                "bothRms=${"%.4f".format(rms(both))} " +
                "sumRms=${"%.4f".format(rms(sum))}"
        )
        assertTrue("voice alone untouched-ish", rms(voc) > 0.1)
        // The combined mix now takes headroom instead of
        // slamming the limiter: quieter than the raw sum,
        // with more crest (less squashing) than the 3.38
        // probe's 11.7 dB. Deviation from the unscaled sum
        // is the headroom itself, not distortion.
        val crest = 20 * log10(peak(both) / rms(both))
        println("MV339 combined crest=${"%.1f".format(crest)}dB")
        assertTrue("headroom taken", rms(both) < rms(sum))
        assertTrue("crest improved $crest", crest > 11.7)
    }

    /** Repeat plays identical (3.37 reset kept), live =
     *  export on the deterministic path. */
    @Test fun repeatIdenticalAndLiveEqualsExport() {
        val audio = mapOf("v0.wav" to voice())
        fun songSession(): RenderSession {
            val s = RenderSession(
                project(32, 8, 0, 1, false), audio
            )
            s.mode = PlayMode.SONG
            s.loopSong = false
            s.seekStep(0.0)
            return s
        }
        val s = songSession()
        val buf = FloatArray(2048)
        fun render(sess: RenderSession, blocks: Int): FloatArray {
            val out = FloatArray(blocks * 2048)
            for (b in 0 until blocks) {
                sess.renderBlockInto(buf, 0, 1024)
                buf.copyInto(out, b * 2048)
            }
            return out
        }
        val first = render(s, 188)
        for (play in 2..5) {
            s.stopAllNotes(); s.seekStep(0.0)
            val again = render(s, 188)
            assertEquals(
                "play$play identical",
                0.0, diffRms(again, first), 0.0
            )
        }
        val exported = Engine.renderProject(
            project(32, 8, 0, 1, false), audio
        )
        val n = minOf(first.size, exported.size)
        val d = diffRms(
            first.copyOf(n), exported.copyOf(n)
        )
        println("MV339 liveVsExport diffRms=$d")
        assertTrue("live = export $d", d < 0.001)
    }

    /** Tier choices: voice alone full quality, busy grid
     *  sheds vocal cost, guard floor sheds further. */
    @Test fun combinedTierChoices() {
        assertEquals(0, VocalQuality.forLoad(1, 0))
        assertEquals(1, VocalQuality.forLoad(1, 24))
        assertEquals(2, VocalQuality.forLoad(1, 48))
        assertEquals(3, VocalQuality.forLoad(4, 48))
        assertEquals(0, VocalQuality.forLoad(1, 12))
    }
}
