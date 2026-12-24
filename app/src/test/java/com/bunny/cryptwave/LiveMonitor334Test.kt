package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3.34 TEST Hear Myself Live: simulated mic loopback. A fake sung
 * voice streams in 256-frame blocks through LiveMonitorProcessor
 * exactly as the phone mic will; settings mutate mid-stream and
 * must be heard on the next blocks. Combos: monitor + recording +
 * grid playing share one mic, stopping one never stops the other,
 * pattern never changes. Real mic/headphones/latency on her A16
 * are the device proof still owed.
 */
class LiveMonitor334Test {

    private fun sung(seconds: Double = 2.0, hz: Double = 220.0): ShortArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val env = 0.8 + 0.2 * sin(2 * PI * 4.0 * t)
            val v = (sin(2 * PI * hz * t) * 0.55 +
                sin(2 * PI * hz * 2 * t) * 0.25 +
                sin(2 * PI * hz * 3.01 * t) * 0.12) * env * 0.6
            (v * 32767).toInt().toShort()
        }
    }

    /** Stream shorts in monitor blocks; mutate settings by block. */
    private fun loopback(
        input: ShortArray,
        preset: () -> VocalPreset = { VocalPreset.CLEAN },
        params: VocalParams = VocalChain.paramsFor(VocalPreset.CLEAN),
        clip: VocalClip? = null,
        volume: Float = 0.8f,
        bypass: Boolean = false,
        atBlock: (Int, VocalParams) -> Unit = { _, _ -> }
    ): FloatArray {
        val processor = LiveMonitorProcessor()
        val block = LiveMonitor.BLOCK_FRAMES
        val out = FloatArray(input.size * 2)
        val inBuf = ShortArray(block)
        val outBuf = ShortArray(block * 2)
        var pos = 0
        var blockIndex = 0
        while (pos < input.size) {
            atBlock(blockIndex, params)
            val n = minOf(block, input.size - pos)
            for (i in 0 until block) {
                inBuf[i] = if (i < n) input[pos + i] else 0
            }
            processor.processBlock(
                inBuf, block, clip, preset(), params, 140.0,
                volume, outBuf, bypass = bypass
            )
            for (i in 0 until n * 2) {
                out[pos * 2 + i] = outBuf[i] / 32768f
            }
            pos += n
            blockIndex++
        }
        return out
    }

    private fun rms(a: FloatArray, from: Int, to: Int): Double {
        var sum = 0.0
        var count = 0
        for (i in from until minOf(to, a.size)) {
            sum += a[i].toDouble() * a[i]; count++
        }
        return sqrt(sum / maxOf(1, count))
    }

    private fun diffRms(a: FloatArray, b: FloatArray): Double {
        val from = a.size / 2
        var sum = 0.0
        for (i in from until a.size) {
            val d = (a[i] - b[i]).toDouble()
            sum += d * d
        }
        return sqrt(sum / (a.size - from))
    }

    private fun binAmp(a: FloatArray, freq: Double): Double {
        val start = a.size / 2
        val n = (a.size - start) / 2
        val w = 2.0 * PI * freq / SAMPLE_RATE
        val coeff = 2.0 * cos(w)
        var s0 = 0.0; var s1 = 0.0; var s2 = 0.0
        for (i in 0 until n) {
            val x = (a[start + i * 2] + a[start + i * 2 + 1]) * 0.5
            s0 = x + coeff * s1 - s2
            s2 = s1; s1 = s0
        }
        return sqrt(s1 * s1 + s2 * s2 - coeff * s1 * s2) / n * 2
    }

    private fun assertClean(name: String, a: FloatArray) {
        var peak = 0f
        for (v in a) {
            assertTrue("$name finite", v.isFinite())
            if (abs(v) > peak) peak = abs(v)
        }
        println("LiveMonitor334 $name peak=$peak rms=${rms(a, a.size / 2, a.size)}")
        assertTrue("$name ceiling peak=$peak", peak <= LiveMonitor.CEILING + 0.01f)
        assertTrue("$name audible", rms(a, a.size / 2, a.size) > 0.02)
    }

    @Test
    fun cleanLoopbackHearsVoiceAndBypassIsNearRaw() {
        val input = sung()
        val clean = loopback(input)
        assertClean("clean", clean)
        val bypass = loopback(input, bypass = true, volume = 1f)
        // Bypass after fade-in tracks the raw voice closely.
        var sum = 0.0; var count = 0
        for (i in input.size / 2 until input.size) {
            val raw = input[i] / 32768.0
            val d = bypass[i * 2] - raw
            sum += d * d; count++
        }
        val err = sqrt(sum / count)
        println("LiveMonitor334 bypass err=$err")
        assertTrue("bypass near raw err=$err", err < 0.05)
    }

    @Test
    fun presetChangeMidSingIsHeardNextBlocks() {
        val input = sung()
        var preset = VocalPreset.CLEAN
        val params = VocalChain.paramsFor(VocalPreset.CLEAN)
        val out = loopback(input, preset = { preset }, params = params) { block, _ ->
            if (block == 100) {
                preset = VocalPreset.CLASSIC_HELLEKTRO
                val p = VocalChain.paramsFor(preset)
                params.cluster = p.cluster; params.grit = p.grit
                params.metal = p.metal; params.space = p.space
                params.monster = p.monster; params.words = p.words
            }
        }
        assertClean("preset-swap", out)
        val plain = loopback(input)
        assertTrue(
            "hellektro half differs diff=${diffRms(out, plain)}",
            diffRms(out, plain) > 0.03
        )
    }

    @Test
    fun everyKnobFamilyChangesLiveSound() {
        val input = sung()
        val base = loopback(input)
        val knobs: List<Pair<String, (VocalParams) -> Unit>> = listOf(
            "pitch+7" to { it.pitchShift = 7.0 },
            "formant+8" to { it.formantShift = 8.0 },
            "cluster" to { it.cluster = 1f },
            "monster" to { it.monster = 1f },
            "grit" to { it.grit = 1f },
            "metal" to { it.metal = 1f },
            "space" to { it.space = 1f },
            "distortion" to {
                it.distortionAmount = 1f
                it.distortionType = DistortionType.FUZZ
            },
            "harmonizer" to { it.harmonizer = 1f },
            "chorus" to { it.chorusAmount = 1f },
            "delay" to { it.delayAmount = 1f },
            "reverb" to { it.reverbAmount = 1f },
            "ring" to { it.ringModAmount = 1f },
            "bitcrush" to { it.bitcrushAmount = 1f },
            "flanger" to { it.flanger = 1f },
            "phaser" to { it.phaser = 1f },
            "telephone" to { it.telephone = 1f },
            "megaphone" to { it.megaphone = 1f },
            "whisper" to { it.whisperEnhance = 1f },
            "growl" to { it.growlEnhance = 1f },
            "breathiness" to { it.breathiness = 1f },
            "tone-bright" to { it.toneEq = 1f },
            "vocoder" to { it.vocoderAmount = 1f },
            "correction" to {
                it.correctionStrength = 1f; it.correctionSpeed = 1f
            },
            "stutter" to { it.stutter = 1f },
            "words0" to { it.words = 0f; it.cluster = 1f }
        )
        for ((name, tweak) in knobs) {
            val params = VocalChain.paramsFor(VocalPreset.CLEAN)
            tweak(params)
            val out = loopback(input, params = params)
            assertClean(name, out)
            val d = diffRms(out, base)
            println("LiveMonitor334 knob $name diff=$d")
            assertTrue("knob $name heard live diff=$d", d > 0.004)
        }
    }

    @Test
    fun pitchUpMovesSungNoteUp() {
        val input = sung(hz = 220.0)
        val plain = loopback(input)
        val params = VocalChain.paramsFor(VocalPreset.CLEAN)
        params.pitchShift = 12.0
        val up = loopback(input, params = params)
        println(
            "LiveMonitor334 pitch plain220=${binAmp(plain, 220.0)} " +
                "up440=${binAmp(up, 440.0)} up220=${binAmp(up, 220.0)}"
        )
        assertTrue("440 present when pitched up", binAmp(up, 440.0) > 0.008)
        assertTrue(
            "220 gone, voice moved up: 440=${binAmp(up, 440.0)} " +
                "220=${binAmp(up, 220.0)}",
            binAmp(up, 440.0) > binAmp(up, 220.0) * 20
        )
    }

    @Test
    fun layerStackHeardLiveAndBypassLayerRestores() {
        val input = sung()
        val clip = VocalClip(
            "take.wav", 0, VocalPreset.CLEAN,
            params = VocalChain.paramsFor(VocalPreset.CLEAN)
        )
        val layerParams = VocalChain.paramsFor(VocalPreset.ROBOT)
        val layer = VocalEffectLayer("robot", VocalPreset.ROBOT, layerParams)
        clip.effectStack = listOf(layer)
        val stacked = loopback(input, clip = clip)
        assertClean("stacked", stacked)
        val plain = loopback(input)
        assertTrue("stack heard diff=${diffRms(stacked, plain)}",
            diffRms(stacked, plain) > 0.03)
        layer.bypass = true
        val bypassed = loopback(input, clip = clip)
        assertTrue(
            "bypassed layer back near plain diff=${diffRms(bypassed, plain)}",
            diffRms(bypassed, plain) < diffRms(stacked, plain) / 2
        )
    }

    @Test
    fun spaceTailRingsAfterSingingStops() {
        val voice = sung(seconds = 1.0)
        val input = ShortArray(SAMPLE_RATE * 2)
        voice.copyInto(input)
        val dryParams = VocalChain.paramsFor(VocalPreset.CLEAN)
        dryParams.space = 0f; dryParams.reverbAmount = 0f
        dryParams.delayAmount = 0f
        val dry = loopback(input, params = dryParams)
        val wetParams = VocalChain.paramsFor(VocalPreset.GOTH_CATHEDRAL)
        wetParams.space = 1f; wetParams.reverbAmount = 1f
        wetParams.delayAmount = 1f
        val wet = loopback(
            input,
            preset = { VocalPreset.GOTH_CATHEDRAL },
            params = wetParams
        )
        val tailFrom = (SAMPLE_RATE * 1.3).toInt() * 2
        println(
            "LiveMonitor334 tail dry=${rms(dry, tailFrom, dry.size)} " +
                "wet=${rms(wet, tailFrom, wet.size)}"
        )
        assertTrue(
            "reverb/delay tail after stop",
            rms(wet, tailFrom, wet.size) >
                rms(dry, tailFrom, dry.size) + 0.005
        )
    }

    @Test
    fun volumeSliderAndCeilingAndFadeIn() {
        val input = sung()
        val quiet = loopback(input, volume = 0.2f)
        val loud = loopback(input, volume = 1.5f)
        assertTrue(
            "volume slider works",
            rms(loud, loud.size / 2, loud.size) >
                rms(quiet, quiet.size / 2, quiet.size) * 2
        )
        var peak = 0f
        for (v in loud) if (abs(v) > peak) peak = abs(v)
        assertTrue("never past ceiling peak=$peak",
            peak <= LiveMonitor.CEILING + 0.01f)
        // Fade-in: first block much quieter than steady state.
        val first = rms(loud, 0, LiveMonitor.BLOCK_FRAMES * 2)
        val steady = rms(loud, loud.size / 2, loud.size)
        assertTrue("fade-in first=$first steady=$steady", first < steady)
        val silent = loopback(input, volume = 0f)
        assertEquals(0.0, rms(silent, 0, silent.size), 1e-9)
    }

    @Test
    fun feedbackBlastIsCappedAndDucked() {
        // Simulated speaker->mic howl: full-scale square-ish blast.
        val input = ShortArray(SAMPLE_RATE) { i ->
            if ((i / 24) % 2 == 0) 32767 else -32768
        }
        val processor = LiveMonitorProcessor()
        val inBuf = ShortArray(LiveMonitor.BLOCK_FRAMES)
        val outBuf = ShortArray(LiveMonitor.BLOCK_FRAMES * 2)
        val params = VocalChain.paramsFor(VocalPreset.CLASSIC_HELLEKTRO)
        var peak = 0
        var pos = 0
        while (pos < input.size) {
            input.copyInto(inBuf, 0, pos, minOf(input.size, pos + LiveMonitor.BLOCK_FRAMES))
            processor.processBlock(
                inBuf, LiveMonitor.BLOCK_FRAMES, null,
                VocalPreset.CLASSIC_HELLEKTRO, params, 140.0, 1.5f, outBuf
            )
            for (v in outBuf) if (abs(v.toInt()) > peak) peak = abs(v.toInt())
            pos += LiveMonitor.BLOCK_FRAMES
        }
        println(
            "LiveMonitor334 blast peak=$peak duck=${processor.duck} " +
                "lastPeak=${processor.lastOutputPeak}"
        )
        assertTrue(
            "blast capped peak=$peak",
            peak <= (LiveMonitor.CEILING * 32767).toInt() + 64
        )
        assertTrue("howl guard ducked duck=${processor.duck}",
            processor.duck > 0f)
    }

    @Test
    fun reverseIgnoredLiveNotSilent() {
        val input = sung()
        val params = VocalChain.paramsFor(VocalPreset.CLEAN)
        params.reverse = true
        val out = loopback(input, params = params)
        assertClean("reverse-live", out)
        assertTrue("reverse flag itself untouched", params.reverse)
    }

    @Test
    fun combosShareOneMicAndStoppingOneKeepsOther() {
        // Monitor first, then record over playing grid.
        val a = LiveMonitorState()
        a.gridPlaying = true
        assertEquals(
            LiveMonitorState.StartAction.OPEN_MIC, a.startMonitor()
        )
        assertEquals(
            LiveMonitorState.StartAction.TAP_EXISTING_MIC,
            a.startRecording()
        )
        assertTrue(a.monitorOn && a.recording && a.gridPlaying)
        assertEquals(
            LiveMonitorState.StopAction.KEEP_MIC_FOR_OTHER,
            a.stopMonitor()
        )
        assertTrue("take keeps recording", a.recording)
        assertEquals(
            LiveMonitorState.MicOwner.RECORDING, a.micOwner
        )
        assertEquals(
            LiveMonitorState.StopAction.RELEASE_MIC, a.stopRecording()
        )
        assertTrue(a.gridPlaying)

        // Record first, then monitor; stop take, monitor keeps mic.
        val b = LiveMonitorState()
        b.gridPlaying = true
        assertEquals(
            LiveMonitorState.StartAction.OPEN_MIC, b.startRecording()
        )
        assertEquals(
            LiveMonitorState.StartAction.TAP_EXISTING_MIC,
            b.startMonitor()
        )
        assertEquals(
            LiveMonitorState.StopAction.KEEP_MIC_FOR_OTHER,
            b.stopRecording()
        )
        assertTrue("monitor keeps hearing", b.monitorOn)
        assertEquals(LiveMonitorState.MicOwner.MONITOR, b.micOwner)
        assertEquals(
            LiveMonitorState.StopAction.RELEASE_MIC, b.stopMonitor()
        )
        assertTrue(b.gridPlaying)

        // Double-taps and stop-when-off are safe no-ops.
        val c = LiveMonitorState()
        assertEquals(LiveMonitorState.StopAction.WAS_OFF, c.stopMonitor())
        c.startMonitor()
        assertEquals(
            LiveMonitorState.StartAction.ALREADY_ON, c.startMonitor()
        )
        // Mic failure rolls back cleanly, retry can open.
        val d = LiveMonitorState()
        d.startMonitor()
        d.micOpenFailed(forMonitor = true)
        assertFalse(d.monitorOn)
        assertEquals(
            LiveMonitorState.StartAction.OPEN_MIC, d.startMonitor()
        )
    }

    @Test
    fun tapQueueDropsOldestNeverGrowsDelay() {
        val tap = LiveMonitorTap(capacityFrames = 8)
        tap.offer(shortArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), 10)
        assertEquals(8, tap.queued())
        assertEquals(2L, tap.droppedFrames)
        val out = ShortArray(8)
        assertEquals(8, tap.poll(out))
        assertArrayEquals(shortArrayOf(3, 4, 5, 6, 7, 8, 9, 10), out)
        assertEquals(0, tap.poll(out))
    }

    @Test
    fun monitorNeverTouchesPattern() {
        val project = Project()
        val pattern = project.patterns[0]
        val before = pattern.channels.map { ch ->
            ch.notes.map { it.startStep to it.midi }
        }
        val state = LiveMonitorState()
        state.gridPlaying = true
        state.startMonitor(); state.startRecording()
        val out = loopback(sung(seconds = 0.5))
        assertClean("pattern-guard", out)
        state.stopRecording(); state.stopMonitor()
        val after = pattern.channels.map { ch ->
            ch.notes.map { it.startStep to it.midi }
        }
        assertEquals("pattern manual only", before, after)
        assertEquals(1, project.patterns.size)
        assertTrue(project.vocalClips.isEmpty())
    }

    @Test
    fun blockIsSmallForLowDelay() {
        println("LiveMonitor334 blockMs=${LiveMonitor.blockMs()}")
        assertEquals(256, LiveMonitor.BLOCK_FRAMES)
        assertTrue(LiveMonitor.blockMs() < 6.0)
        assertTrue(LiveMonitor.latencyWords().contains("Bluetooth"))
    }
}
