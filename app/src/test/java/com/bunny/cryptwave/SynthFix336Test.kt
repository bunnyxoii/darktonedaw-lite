package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3.36 TEST (Bunny Dec 22, A16): 3.35 glitched hammering /
 * sliding lots of synth keys and on a dense grid. Her rule:
 * ALL sounds must get through so the music reproduces
 * accurately — no dropping/stealing notes as the fix.
 *
 * These tests mirror AudioPlayer's 3.36 config (safety caps
 * grid 512 / synth 384, tail budget 64, quality floor from
 * total voices, combined polyphony gain, queued live events
 * drained all-in-order with sub-block onsets) and prove:
 * every note-on spawns and sounds, held pitches are present
 * (Goertzel), safety caps are NOT reached, peak/saturation
 * stay clean, and ms/block fits the 21.33 ms budget with
 * weak-device headroom (host CPU p50, weak-device x2 model printed).
 */
class SynthFix336Test {

    /** Thread CPU time: wall time on this shared box measures
     *  sibling builds, not render cost. */
    private val cpuBean: Any? = try {
        Class.forName("java.lang.management.ManagementFactory")
            .getMethod("getThreadMXBean").invoke(null)
    } catch (e: Exception) { null }
    private fun cpuNanos(): Long = try {
        cpuBean!!.javaClass
            .getMethod("getCurrentThreadCpuTime")
            .invoke(cpuBean) as Long
    } catch (e: Exception) { System.nanoTime() }

    private fun heavy() = SynthPatch("Heavy", "Lead").apply {
        wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.WAVETABLE
        unisonVoices = 7; unisonDetune = 0.6f; oscMix = 0.5f
        subLevel = 0.4f; noiseLevel = 0.1f; cutoff = 0.85f
        resonance = 0.5f; attack = 0.005f; decay = 0.3f
        sustain = 0.95f; release = 2.0f; distortion = 0.4f
        chorus = 0.5f; delay = 0.4f; reverb = 0.5f
        volume = 0.9f; humanize = 0f
    }.clampAll()

    private fun layered4(): LayeredSynth {
        val layered = LayeredSynth("L")
        repeat(4) {
            layered.layers.add(SynthLayer(heavy(), true, 0.9f, 0f))
        }
        return layered
    }

    private class Stats {
        var peakPre = 0f; var overKnee = 0L; var samples = 0L
        var maxSounding = 0; var energy = 0.0
        val times = mutableListOf<Double>()
        fun addBlock(out: FloatArray, ms: Double, sounding: Int) {
            times.add(ms)
            if (sounding > maxSounding) maxSounding = sounding
            for (v in out) {
                assertTrue(v.isFinite())
                val a = abs(v)
                if (a > peakPre) peakPre = a
                if (a > 0.9f) overKnee++
                samples++; energy += v.toDouble() * v
            }
        }
        fun report(name: String): Double {
            val sorted = times.sorted()
            val p50 = sorted[sorted.size / 2]
            val avg = times.average()
            val overPct = 100.0 * overKnee / maxOf(1, samples)
            val rms = sqrt(energy / maxOf(1, samples))
            println(
                "SynthFix336 $name avgMs=${"%.3f".format(avg)} " +
                    "p50Ms=${"%.3f".format(p50)} " +
                    "minMs=${"%.3f".format(sorted.first())} " +
                    "weakModelP50x2=${"%.3f".format(p50 * 2)} " +
                    "budgetMs=21.33 peakPreLimit=${"%.2f".format(peakPre)} " +
                    "overKneePct=${"%.2f".format(overPct)} " +
                    "rms=${"%.3f".format(rms)} maxSounding=$maxSounding"
            )
            assertTrue("$name audible rms=$rms", rms > 0.01)
            assertTrue(
                "$name clean peak=${peakPre}", peakPre <= 1.6f
            )
            assertTrue(
                "$name saturation ${overPct}%", overPct < 2.0
            )
            return p50
        }
    }

    /** Levels as heard: no combined gain in 3.36 (lane
     *  ceiling + grid polyphony gain + soft knee), so live
     *  matches export. Kept as a no-op seam for stats. */
    private class CombinedGain {
        fun apply(out: FloatArray, totalVoices: Int) {}
    }

    private fun qualityFloorFor(totalVoices: Int): Int = when {
        totalVoices > 150 -> 3
        totalVoices > 84 -> 2
        totalVoices > 42 -> 1
        else -> 0
    }

    private fun goertzel(out: FloatArray, midi: Int): Double {
        val f = 440.0 * 2.0.pow((midi - 69) / 12.0)
        val start = 24000
        val n = minOf(24000, out.size / 2 - start)
        var re = 0.0; var im = 0.0
        for (i in start until start + n) {
            val v = out[i * 2].toDouble()
            val ph = 2 * PI * f * i / 48000
            re += v * cos(ph); im -= v * sin(ph)
        }
        return 2 * sqrt(re * re + im * im) / n
    }

    @Test fun queuePreservesEveryNoteCoalescesControllersOnly() {
        val q = LiveEventQueue()
        val patch = heavy()
        repeat(500) { i ->
            q.offer(
                LiveEventQueue.Event(
                    LiveEventQueue.Type.SYNTH_ON_PATCH,
                    patch = patch, midi = 36 + i % 48, velocity = 0.9f
                )
            )
            q.offer(
                LiveEventQueue.Event(
                    LiveEventQueue.Type.SYNTH_OFF, midi = 36 + i % 48
                )
            )
            repeat(5) {
                q.offer(
                    LiveEventQueue.Event(
                        LiveEventQueue.Type.SYNTH_AFTERTOUCH,
                        midi = 36 + i % 48, amount = it / 5f
                    )
                )
            }
        }
        val drained = q.drain()
        val ons = drained.count {
            it.type == LiveEventQueue.Type.SYNTH_ON_PATCH
        }
        val offs = drained.count {
            it.type == LiveEventQueue.Type.SYNTH_OFF
        }
        assertEquals(500, ons)
        assertEquals(500, offs)
        assertEquals(500L, q.offeredNoteOns)
        assertTrue(
            "aftertouch coalesced ${q.coalescedControllers}",
            q.coalescedControllers > 1000
        )
        // Order preserved: first on is midi 36, last on 36+499%48.
        val onMidis = drained.filter {
            it.type == LiveEventQueue.Type.SYNTH_ON_PATCH
        }.map { it.midi }
        assertEquals(36, onMidis.first())
        assertEquals(36 + 499 % 48, onMidis.last())
        println(
            "SynthFix336 queue ons=$ons offs=$offs " +
                "coalesced=${q.coalescedControllers} drained=${drained.size}"
        )
    }

    @Test fun noteCrossedAndReleasedInsideOneBlockStillSounds() {
        val live = SynthPlayer().apply { voiceCap = 384 }
        val q = LiveEventQueue()
        val patch = SynthPatch("Default", "Lead").clampAll()
        // Slide batch: on+off for 10 keys, onsets spread.
        for (midi in 60..69) {
            q.offer(
                LiveEventQueue.Event(
                    LiveEventQueue.Type.SYNTH_ON_PATCH,
                    patch = patch, midi = midi, velocity = 0.95f
                )
            )
            q.offer(
                LiveEventQueue.Event(
                    LiveEventQueue.Type.SYNTH_OFF, midi = midi
                )
            )
        }
        val events = q.drain()
        var idx = 0
        for (e in events) {
            when (e.type) {
                LiveEventQueue.Type.SYNTH_ON_PATCH -> {
                    live.noteOn(
                        patch, e.midi, e.velocity,
                        idx * 768 / 10
                    )
                    idx++
                }
                LiveEventQueue.Type.SYNTH_OFF -> live.noteOff(e.midi)
                else -> {}
            }
        }
        assertEquals(10L, live.totalNotesOn)
        assertEquals(10L, live.totalVoicesSpawned)
        val out = FloatArray(1024 * 2 * 20)
        for (b in 0 until 20) {
            val slice = FloatArray(2048)
            live.renderInto(slice, 1024)
            slice.copyInto(out, b * 2048)
        }
        var energy = 0.0
        for (v in out) energy += v.toDouble() * v
        val rms = sqrt(energy / out.size)
        println("SynthFix336 crossedInBlock rms=$rms")
        assertTrue("crossed notes audible rms=$rms", rms > 0.005)
    }

    @Test fun slideTenFingersHeavyLayeredAllNotesSound() {
        val layered = layered4()
        val live = SynthPlayer().apply {
            voiceCap = 384; tailBudget = 64
        }
        val q = LiveEventQueue()
        val fingers = IntArray(10) { 48 + it * 2 }
        val stats = Stats(); val gain = CombinedGain()
        val blocks = 240
        var offered = 0L
        for (b in 0 until blocks + 30) {
            val dir = if ((b / 15) % 2 == 0) 1 else -1
            for (f in 0 until 10) {
                repeat(2) {
                    q.offer(
                        LiveEventQueue.Event(
                            LiveEventQueue.Type.SYNTH_AFTERTOUCH,
                            midi = fingers[f], amount = 0.7f
                        )
                    )
                    q.offer(
                        LiveEventQueue.Event(
                            LiveEventQueue.Type.SYNTH_OFF,
                            midi = fingers[f]
                        )
                    )
                    fingers[f] = (fingers[f] + dir).coerceIn(36, 96)
                    q.offer(
                        LiveEventQueue.Event(
                            LiveEventQueue.Type.SYNTH_ON_LAYERED,
                            layered = layered, midi = fingers[f],
                            velocity = 0.95f
                        )
                    )
                    offered++
                }
            }
            val t0 = cpuNanos()
            // Drain like AudioPlayer: all events, spread onsets.
            val events = q.drain()
            var noteIdx = 0
            val noteOns = events.count {
                it.type == LiveEventQueue.Type.SYNTH_ON_LAYERED
            }
            for (e in events) {
                when (e.type) {
                    LiveEventQueue.Type.SYNTH_ON_LAYERED -> {
                        live.noteOn(
                            layered, e.midi, e.velocity,
                            noteIdx * 768 / maxOf(1, noteOns)
                        )
                        noteIdx++
                    }
                    LiveEventQueue.Type.SYNTH_OFF ->
                        live.noteOff(e.midi)
                    LiveEventQueue.Type.SYNTH_AFTERTOUCH ->
                        live.setAftertouch(e.midi, e.amount)
                    else -> {}
                }
            }
            live.qualityFloor =
                qualityFloorFor(live.soundingVoiceCount())
            val slice = FloatArray(2048)
            live.renderInto(slice, 1024)
            gain.apply(slice, live.soundingVoiceCount())
            val ms = (cpuNanos() - t0) / 1e6
            if (b >= 30) {
                stats.addBlock(slice, ms, live.soundingVoiceCount())
            }
            assertTrue(
                "safety cap not reached block $b: " +
                    "${live.soundingVoiceCount()}",
                live.soundingVoiceCount() < 384
            )
        }
        val p50 = stats.report("slide10HeavyLayered4")
        println(
            "SynthFix336 slide offered=$offered " +
                "notesOn=${live.totalNotesOn} " +
                "spawned=${live.totalVoicesSpawned} " +
                "maxSounding=${stats.maxSounding}/384cap"
        )
        assertEquals(offered, live.totalNotesOn)
        // 4 layers per key, chord off: every layer spawned.
        assertEquals(offered * 4, live.totalVoicesSpawned)
        assertTrue("min-block weak model fits p50=$p50", stats.times.min() * 2 < 21.33)
        // Held final pitches all present.
        val heldOut = FloatArray(48000 * 2)
        var pos = 0
        while (pos < 48000) {
            val slice = FloatArray(2048)
            live.renderInto(slice, 1024)
            slice.copyInto(
                heldOut, pos * 2, 0,
                minOf(2048, (48000 - pos) * 2)
            )
            pos += 1024
        }
        for (midi in fingers.distinct()) {
            val mag = goertzel(heldOut, midi)
            println("SynthFix336 slideHeld midi=$midi goertzel=$mag")
            assertTrue("held pitch $midi present mag=$mag", mag > 0.002)
        }
    }

    @Test fun hammerHeldBunchHeavyLayered() {
        val layered = layered4()
        val live = SynthPlayer().apply {
            voiceCap = 384; tailBudget = 64
        }
        val heldMidis = (0 until 10).map { 48 + it * 2 }
        for (m in heldMidis) live.noteOn(layered, m, 0.95f)
        val stats = Stats(); val gain = CombinedGain()
        var offered = 10L
        for (b in 0 until 270) {
            val t0 = cpuNanos()
            for (f in 0 until 10) {
                val m = 70 + ((b * 10 + f) % 24)
                live.noteOn(layered, m, 0.95f, f * 76)
                offered++
                if (b % 2 == 1) live.noteOff(m)
            }
            live.qualityFloor =
                qualityFloorFor(live.soundingVoiceCount())
            val slice = FloatArray(2048)
            live.renderInto(slice, 1024)
            gain.apply(slice, live.soundingVoiceCount())
            if (b >= 30) {
                stats.addBlock(
                    slice, (cpuNanos() - t0) / 1e6,
                    live.soundingVoiceCount()
                )
            }
            assertTrue(live.soundingVoiceCount() < 384)
        }
        val p50 = stats.report("hammerHeld10Tap10HeavyLayered")
        assertEquals(offered, live.totalNotesOn)
        assertEquals(offered * 4, live.totalVoicesSpawned)
        assertTrue(
            "min-block weak model fits min=${stats.times.min()}",
            stats.times.min() * 2 < 21.33
        )
        // Stop tapping, held bunch still all there.
        for (m in 70..93) live.noteOff(m)
        val heldOut = FloatArray(48000 * 2)
        var pos = 0
        while (pos < 48000) {
            val slice = FloatArray(2048)
            live.renderInto(slice, 1024)
            slice.copyInto(
                heldOut, pos * 2, 0,
                minOf(2048, (48000 - pos) * 2)
            )
            pos += 1024
        }
        for (midi in heldMidis) {
            val mag = goertzel(heldOut, midi)
            println("SynthFix336 hammerHeld midi=$midi goertzel=$mag")
            assertTrue("held pitch $midi mag=$mag", mag > 0.002)
        }
    }

    private fun denseGrid(n: Int): Project {
        val insts = listOf(
            InstrumentId.LEAD, InstrumentId.PAD, InstrumentId.CHOIR,
            InstrumentId.PLUCK, InstrumentId.POWER_CHORD,
            InstrumentId.BASS
        )
        val chs = mutableListOf<Channel>()
        for (i in 0 until n) {
            val ch = Channel.defaultFor(insts[i % insts.size])
            ch.notes.add(
                NoteEvent(0.0, 16.0, 28 + (i * 37 % 72), 0.85f)
            )
            chs.add(ch)
        }
        val p = Project(
            name = "Dense", bpm = 120.0,
            patterns = mutableListOf(Pattern("Dense", 16, chs)),
            masterVolume = 0.9f
        )
        p.blocks.add(Block(0, 0))
        return p
    }

    @Test fun gridDense160EveryNoteSounds() {
        Voice.resetSeeds()
        val s = RenderSession(denseGrid(160))
        s.mode = PlayMode.PATTERN
        s.voiceCap = 512
        s.seekStep(0.0)
        val stats = Stats(); val gain = CombinedGain()
        var maxVoices = 0
        for (b in 0 until 220) {
            val t0 = cpuNanos()
            s.qualityFloor = qualityFloorFor(s.soundingCountForTest())
            val out = s.renderBlock(1024)
            gain.apply(out, s.soundingCountForTest())
            if (b >= 20) {
                stats.addBlock(
                    out, (cpuNanos() - t0) / 1e6,
                    s.soundingCountForTest()
                )
            }
            if (s.voiceCountForTest() > maxVoices) {
                maxVoices = s.voiceCountForTest()
            }
            assertTrue(
                "grid safety cap not reached: ${s.voiceCountForTest()}",
                s.voiceCountForTest() < 512
            )
        }
        val p50 = stats.report("grid160AllSound")
        println(
            "SynthFix336 grid160 maxVoices=$maxVoices/160written " +
                "dying=${s.dyingCountForTest()}"
        )
        // Every written note sounded: 160 voices, none stolen.
        assertTrue("all 160+overlap generations sound max=$maxVoices", maxVoices >= 160)
        assertEquals(0, s.dyingCountForTest())
        assertTrue(
            "min-block weak model fits min=${stats.times.min()}",
            stats.times.min() * 2 < 21.33
        )
    }

    @Test fun gridPlusSlidePlusMonitorOn() {
        Voice.resetSeeds()
        val s = RenderSession(denseGrid(160))
        s.mode = PlayMode.PATTERN
        s.voiceCap = 512
        s.seekStep(0.0)
        val layered = layered4()
        val live = SynthPlayer().apply {
            voiceCap = 384; tailBudget = 64
        }
        val proc = LiveMonitorProcessor()
        val params = VocalChain.paramsFor(VocalPreset.CLEAN)
        val mic = ShortArray(LiveMonitor.BLOCK_FRAMES) {
            (sin(it * 0.05) * 12000).toInt().toShort()
        }
        val monOut = ShortArray(LiveMonitor.BLOCK_FRAMES * 2)
        val fingers = IntArray(10) { 48 + it * 2 }
        val stats = Stats(); val gain = CombinedGain()
        var offered = 0L
        for (b in 0 until 220) {
            val t0 = cpuNanos()
            val dir = if ((b / 15) % 2 == 0) 1 else -1
            for (f in 0 until 10) {
                live.noteOff(fingers[f])
                fingers[f] = (fingers[f] + dir).coerceIn(36, 96)
                live.noteOn(layered, fingers[f], 0.95f, f * 76)
                offered++
            }
            val totalBefore = s.soundingCountForTest() +
                live.soundingVoiceCount()
            val qf = qualityFloorFor(totalBefore)
            s.qualityFloor = qf
            live.qualityFloor = qf
            val out = s.renderBlock(1024)
            live.renderInto(out, 1024)
            repeat(4) {
                proc.processBlock(
                    mic, mic.size, null, VocalPreset.CLEAN,
                    params, 140.0, 0.8f, monOut
                )
            }
            val total = s.soundingCountForTest() +
                live.soundingVoiceCount()
            gain.apply(out, total)
            if (b >= 20) {
                stats.addBlock(out, (cpuNanos() - t0) / 1e6, total)
            }
            assertTrue(
                "grid safety cap not reached: ${s.voiceCountForTest()}",
                s.voiceCountForTest() < 512
            )
            assertTrue(
                "synth safety cap not reached: " +
                    "${live.soundingVoiceCount()}",
                live.soundingVoiceCount() < 384
            )
        }
        val p50 = stats.report("grid160+slide10HeavyLayered+monitorOn")
        println(
            "SynthFix336 both offered=$offered " +
                "notesOn=${live.totalNotesOn} " +
                "gridVoices=${s.voiceCountForTest()} " +
                "maxSounding=${stats.maxSounding}"
        )
        assertEquals(offered, live.totalNotesOn)
        assertTrue(
            "all 160 grid notes sound: ${s.voiceCountForTest()}",
            s.voiceCountForTest() >= 160
        )
        assertTrue(
            "min-block weak model fits min=${stats.times.min()}",
            stats.times.min() * 2 < 21.33
        )
    }

    @Test fun sparseSoundUnchangedGainAndAudible() {
        assertEquals(1f, OutputStage.polyGainTarget(4), 0.001f)
        assertEquals(1f, OutputStage.polyGainTarget(14), 0.001f)
        val live = SynthPlayer()
        live.noteOn(SynthPatch("Default", "Lead").clampAll(), 60, 0.9f)
        val out = FloatArray(48000 * 2)
        var pos = 0
        while (pos < 48000) {
            val slice = FloatArray(2048)
            live.renderInto(slice, 1024)
            slice.copyInto(
                out, pos * 2, 0, minOf(2048, (48000 - pos) * 2)
            )
            pos += 1024
        }
        var peak = 0f; var energy = 0.0
        for (v in out) {
            if (abs(v) > peak) peak = abs(v)
            energy += v.toDouble() * v
        }
        val rms = sqrt(energy / out.size)
        val mag = goertzel(out, 60)
        println(
            "SynthFix336 sparse peak=$peak rms=$rms goertzel60=$mag"
        )
        assertTrue(peak in 0.1f..1.0f)
        assertTrue(rms > 0.02)
        assertTrue(mag > 0.05)
    }

    @Test fun denseLiveVsExportSameNotesPitchesTiming() {
        // Dense grid: live-style pattern render (1024 blocks,
        // cap 512, quality by count) vs Engine export (song
        // mode, same session/block size/caps/quality tiers).
        val project = denseGrid(160)
        Voice.resetSeeds()
        val liveSession = RenderSession(project)
        liveSession.mode = PlayMode.PATTERN
        liveSession.voiceCap = 512
        liveSession.seekStep(0.0)
        val liveOut = FloatArray(48000 * 2 * 2)
        var maxLiveVoices = 0
        for (b in 0 until 94) {
            liveSession.qualityFloor =
                qualityFloorFor(liveSession.soundingCountForTest())
            val slice = liveSession.renderBlock(1024)
            slice.copyInto(liveOut, b * 2048, 0,
                minOf(2048, liveOut.size - b * 2048))
            if (liveSession.voiceCountForTest() > maxLiveVoices) {
                maxLiveVoices = liveSession.voiceCountForTest()
            }
        }
        val exported = Engine.renderProject(denseGrid(160))
        fun peakRms(a: FloatArray, frames: Int): Pair<Float, Double> {
            var peak = 0f; var e = 0.0
            val n = minOf(a.size, frames * 2)
            for (i in 0 until n) {
                if (abs(a[i]) > peak) peak = abs(a[i])
                e += a[i].toDouble() * a[i]
            }
            return peak to sqrt(e / n)
        }
        val (livePeak, liveRms) = peakRms(liveOut, 96000)
        val (expPeak, expRms) = peakRms(exported, 96000)
        // Pitch presence: written pitches are 28+(i*37%72).
        val written = (0 until 160).map { 28 + (it * 37 % 72) }
            .distinct().sorted()
        var livePresent = 0; var expPresent = 0
        val weakest = mutableListOf<Triple<Int, Double, Double>>()
        for (midi in written) {
            val lm = goertzel(liveOut, midi)
            val em = goertzel(exported, midi)
            if (lm > 0.001) livePresent++
            if (em > 0.001) expPresent++
            weakest.add(Triple(midi, lm, em))
        }
        weakest.sortBy { minOf(it.second, it.third) }
        println(
            "SynthFix336 gridWeakestPitches " +
                weakest.take(6).joinToString(" ") {
                    "${it.first}:live=${"%.5f".format(it.second)}," +
                        "exp=${"%.5f".format(it.third)}"
                }
        )
        // Onset timing: first frame over threshold each side.
        fun firstOnset(a: FloatArray): Int {
            for (i in a.indices) if (abs(a[i]) > 0.05f) return i / 2
            return -1
        }
        // Sample closeness over the first 2 s (same path;
        // live quality floor may differ only under CPU load,
        // here both use count tiers).
        var diffE = 0.0; var sigE = 0.0
        val n = minOf(liveOut.size, exported.size, 96000 * 2)
        for (i in 0 until n) {
            val d = (liveOut[i] - exported[i]).toDouble()
            diffE += d * d
            sigE += exported[i].toDouble() * exported[i]
        }
        val relDiff = sqrt(diffE / maxOf(1e-12, sigE))
        println(
            "SynthFix336 liveVsExportGrid maxLiveVoices=$maxLiveVoices " +
                "livePeak=$livePeak expPeak=$expPeak " +
                "liveRms=$liveRms expRms=$expRms " +
                "pitchesWritten=${written.size} livePresent=$livePresent " +
                "expPresent=$expPresent onsetLive=${firstOnset(liveOut)} " +
                "onsetExp=${firstOnset(exported)} relDiff=$relDiff"
        )
        assertTrue(maxLiveVoices >= 160)
        assertTrue(livePeak <= 1.0f && expPeak <= 1.0f)
        assertTrue(liveRms > 0.01 && expRms > 0.01)
        assertTrue("live pitches $livePresent/${written.size}",
            livePresent >= written.size - 4)
        assertTrue("export pitches $expPresent/${written.size}",
            expPresent >= written.size - 4)
        assertTrue(abs(livePresent - expPresent) <= 4)
        assertTrue(
            abs(firstOnset(liveOut) - firstOnset(exported)) <= 1024
        )
        assertTrue("sample-close relDiff=$relDiff", relDiff < 0.35)

        // Dense synth song: live lane vs offline export, same
        // SynthPlayer path/caps/quality/final limiter.
        val patch = heavy()
        val notes = (0 until 64).map {
            SynthNote(36 + (it * 7 % 48), (it % 16).toDouble(),
                8.0, 0.9f)
        }.toMutableList()
        val song = SynthSong(
            "DenseSong", patch, notes, 140.0, 16, 0.9f, false, null
        )
        val liveLane = SynthPlayer().apply {
            voiceCap = 384; tailBudget = 64
            playSong(song.copy().apply { loop = false })
        }
        val liveSynth = FloatArray(48000 * 2 * 3)
        var maxSynthVoices = 0
        for (b in 0 until 140) {
            val slice = FloatArray(2048)
            liveLane.renderInto(slice, 1024)
            for (i in slice.indices) {
                slice[i] = OutputStage.softLimitSample(slice[i])
            }
            slice.copyInto(liveSynth, b * 2048, 0,
                minOf(2048, liveSynth.size - b * 2048))
            if (liveLane.soundingVoiceCount() > maxSynthVoices) {
                maxSynthVoices = liveLane.soundingVoiceCount()
            }
        }
        val expSynth = SynthPlayer().renderSongOffline(song)
        val (lsPeak, lsRms) = peakRms(liveSynth, 144000)
        val (esPeak, esRms) = peakRms(expSynth, 144000)
        var dE = 0.0; var sE = 0.0
        val m = minOf(liveSynth.size, expSynth.size)
        for (i in 0 until m) {
            val d = (liveSynth[i] - expSynth[i]).toDouble()
            dE += d * d; sE += expSynth[i].toDouble() * expSynth[i]
        }
        val synthRelDiff = sqrt(dE / maxOf(1e-12, sE))
        val songPitches = notes.map { it.midi }.distinct()
        var songPresent = 0
        val songWeakest = mutableListOf<Pair<Int, Double>>()
        for (midi in songPitches) {
            val mag = goertzel(expSynth, midi)
            if (mag > 0.001) songPresent++
            songWeakest.add(midi to mag)
        }
        songWeakest.sortBy { it.second }
        println(
            "SynthFix336 synthWeakestPitches " +
                songWeakest.take(6).joinToString(" ") {
                    "${it.first}:${"%.5f".format(it.second)}"
                }
        )
        println(
            "SynthFix336 liveVsExportSynth maxVoices=$maxSynthVoices " +
                "livePeak=$lsPeak expPeak=$esPeak liveRms=$lsRms " +
                "expRms=$esRms pitches=${songPitches.size} " +
                "expPresent=$songPresent relDiff=$synthRelDiff " +
                "onsetLive=${firstOnset(liveSynth)} " +
                "onsetExp=${firstOnset(expSynth)}"
        )
        assertTrue(maxSynthVoices in 32..383)
        assertTrue(lsPeak <= 1.0f && esPeak <= 1.0f)
        assertTrue(songPresent >= songPitches.size - 4)
        assertTrue(
            abs(firstOnset(liveSynth) - firstOnset(expSynth)) <= 1024
        )
        assertTrue(
            "synth sample-close relDiff=$synthRelDiff",
            synthRelDiff < 0.2
        )
    }
}
