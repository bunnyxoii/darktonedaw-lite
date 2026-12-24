package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

/**
 * 3.32 stress probe, updated to the 3.36 app config (Bunny
 * Dec 22: ALL sounds through, no dropping/stealing): safety
 * caps grid 512 / synth 384, crowded quality tiers, lane
 * ceiling + final soft limiter. Prints measurements;
 * assertions are the every-note-clean contract.
 * Block = 1024 frames @48k = 21.33 ms budget. Host CPU is much
 * faster than a Galaxy A16, so voice counts / peaks / saturation
 * (device-independent) are the primary evidence; block ms here
 * is a relative before/after measure.
 */
class Stress332ProbeTest {

    private fun worstPatch(name: String = "Worst") = SynthPatch(name, "Lead").apply {
        wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.WAVETABLE
        unisonVoices = 7; unisonDetune = 0.6f; oscMix = 0.5f
        subLevel = 0.4f; noiseLevel = 0.1f
        cutoff = 0.85f; resonance = 0.5f
        attack = 0.005f; decay = 0.3f; sustain = 0.95f; release = 2.0f
        distortion = 0.4f; chorus = 0.5f; delay = 0.4f; reverb = 0.5f
        volume = 0.9f
    }.clampAll()

    private fun typicalPatch() = SynthPresets.byName("Cathedral Scream Lead")

    private class Stats {
        var blocks = 0; var cpuMs = 0.0; var worstMs = 0.0
        var peak = 0f; var overKnee = 0L; var samples = 0L
        var maxVoices = 0; var silent = 0; var energy = 0.0
        fun add(out: FloatArray, ms: Double, voices: Int) {
            blocks++; cpuMs += ms; if (ms > worstMs) worstMs = ms
            if (voices > maxVoices) maxVoices = voices
            var bp = 0f
            for (v in out) {
                val a = abs(v); if (a > peak) peak = a; if (a > bp) bp = a
                if (a > 0.9f) overKnee++; samples++; energy += v.toDouble() * v
            }
            if (bp < 0.001f) silent++
        }
        val avgMs: Double get() = cpuMs / maxOf(1, blocks)
        val overKneePct: Double get() = 100.0 * overKnee / maxOf(1L, samples)
        fun report(tag: String) {
            val rms = kotlin.math.sqrt(energy / maxOf(1L, samples))
            println("STRESS332 $tag blocks=$blocks avgMs=${"%.3f".format(cpuMs / maxOf(1, blocks))} " +
                "worstMs=${"%.3f".format(worstMs)} budgetMs=21.33 peakPreLimit=${"%.2f".format(peak)} " +
                "rms=${"%.3f".format(rms)} overKneePct=${"%.2f".format(100.0 * overKnee / maxOf(1L, samples))} " +
                "maxVoices=$maxVoices silent=$silent")
        }
    }

    @Test fun probeSynthHeldStacks() {
        for (n in listOf(10, 20, 40, 80)) {
            val player = SynthPlayer().apply { voiceCap = 384; tailBudget = 64 }
            val patch = worstPatch()
            val t0 = cpuNanos()
            for (i in 0 until n) player.noteOn(patch, 36 + (i % 60), 0.95f)
            val spawnMs = (cpuNanos() - t0) / 1e6
            val st = Stats()
            repeat(200) {
                val out = FloatArray(2048)
                val s = cpuNanos(); player.renderInto(out, 1024)
                st.add(out, (cpuNanos() - s) / 1e6, player.activeVoiceCount())
            }
            println("STRESS332 held n=$n spawnMs=${"%.2f".format(spawnMs)} voicesAfterSpawn=${player.activeVoiceCount()}")
            st.report("held-worst n=$n")
            assertTrue("held n=$n peak ${st.peak}", st.peak < 2.0f)
            assertTrue("held n=$n overKnee ${st.overKneePct}%",
                st.overKneePct < 8.0)
            assertTrue("held n=$n avg ${st.avgMs}ms over budget",
                st.avgMs < 21.33)
        }
        // Typical preset, 20 held: normal-polyphony quality reference.
        val player = SynthPlayer().apply { voiceCap = 384; tailBudget = 64 }
        for (i in 0 until 20) player.noteOn(typicalPatch(), 48 + i, 0.9f)
        val st = Stats()
        repeat(200) {
            val out = FloatArray(2048)
            val s = cpuNanos(); player.renderInto(out, 1024)
            st.add(out, (cpuNanos() - s) / 1e6, player.activeVoiceCount())
        }
        st.report("held-typical n=20")
        assertTrue("typical peak ${st.peak}", st.peak < 2.0f)
        assertTrue("typical overKnee ${st.overKneePct}%",
            st.overKneePct < 5.0)
    }

    @Test fun probeSynthRapidRetriggerLayered() {
        val layered = LayeredSynth("Stress Layers")
        repeat(4) { layered.layers.add(SynthLayer(worstPatch("L$it"), true, 0.9f, 0f)) }
        val player = SynthPlayer().apply { voiceCap = 384; tailBudget = 64 }
        val st = Stats(); var spawnMsTotal = 0.0; var noteOns = 0
        // ~20 s: 4 new keys every block (~187 keys/s), keys released
        // 12 blocks later, long release tails pile up underneath.
        val held = ArrayDeque<Int>()
        repeat(1880) { block -> // ~40 s sustained
            val t0 = cpuNanos()
            repeat(4) { k ->
                val midi = 36 + ((block * 4 + k) % 61)
                player.noteOn(layered, midi, 0.95f); noteOns++
                held.addLast(midi)
            }
            while (held.size > 48) player.noteOff(held.removeFirst())
            spawnMsTotal += (cpuNanos() - t0) / 1e6
            val out = FloatArray(2048)
            val s = cpuNanos(); player.renderInto(out, 1024)
            if (block >= 20) st.add(out, (cpuNanos() - s) / 1e6, player.activeVoiceCount())
        }
        println("STRESS332 rapid-layered noteOns=$noteOns spawnMsTotal=${"%.1f".format(spawnMsTotal)} spawnMsPerBlock=${"%.3f".format(spawnMsTotal / 1880)}")
        st.report("rapid-layered-40s")
        assertTrue("rapid peak ${st.peak}", st.peak < 2.0f)
        assertTrue("rapid overKnee ${st.overKneePct}%",
            st.overKneePct < 8.0)
        assertTrue("rapid avg ${st.avgMs}ms", st.avgMs < 15.0)
        assertEquals(0, st.silent)
    }

    @Test fun probeArpChordSpawn() {
        val patch = worstPatch().apply {
            chord = SynthChord.MINOR7; arpMode = SynthArpMode.UP
        }
        val player = SynthPlayer().apply { voiceCap = 384; tailBudget = 64 }
        val t0 = cpuNanos()
        player.noteOn(patch, 60, 0.95f)
        println("STRESS332 arp-chord one key voices=${player.activeVoiceCount()} spawnMs=${"%.2f".format((cpuNanos() - t0) / 1e6)}")
        val layered = LayeredSynth("Arp Layers")
        repeat(4) { layered.layers.add(SynthLayer(patch.copy(), true, 0.9f, 0f)) }
        val p2 = SynthPlayer().apply { voiceCap = 384; tailBudget = 64 }
        val t1 = cpuNanos(); p2.noteOn(layered, 60, 0.95f)
        val layeredSpawnMs = (cpuNanos() - t1) / 1e6
        println("STRESS332 arp-chord layered4 one key voices=${p2.activeVoiceCount()} spawnMs=${"%.2f".format(layeredSpawnMs)}")
        // 3.36: one layered arp key may schedule up to the
        // 192-voice key budget (scheduled voices are O(1)
        // until due and hold no FX buffers); bounded, and
        // every scheduled note still sounds in turn.
        assertTrue("arp spawn unbounded: ${p2.activeVoiceCount()}",
            p2.activeVoiceCount() <= 192)
        assertTrue("arp spawn slow: ${layeredSpawnMs}ms",
            layeredSpawnMs < 20.0)
    }

    @Test fun probeGridDenseComplex() {
        val channels = mutableListOf<Channel>()
        fun row(inst: InstrumentId, notes: List<NoteEvent>) {
            val ch = Channel.defaultFor(inst); ch.notes.addAll(notes)
            ch.shape.distortion = 0.55f; ch.shape.warmth = 0.3f; ch.drive = 0.65f
            channels.add(ch)
        }
        val root = 38
        repeat(4) { r -> row(InstrumentId.PALM_MUTE, (0 until 64).map { NoteEvent(it.toDouble(), 2.0, root + r * 7, 0.95f) }) }
        for (midi in listOf(root, root + 7, root + 12, root + 19)) {
            row(InstrumentId.POWER_CHORD, listOf(NoteEvent(0.0, 64.0, midi, 0.9f)))
            row(InstrumentId.PAD, listOf(NoteEvent(0.0, 64.0, midi + 12, 0.8f)))
            row(InstrumentId.CHOIR, listOf(NoteEvent(0.0, 64.0, midi + 12, 0.8f)))
            row(InstrumentId.LEAD, (0 until 64 step 2).map { NoteEvent(it.toDouble(), 2.0, midi + 24, 0.85f) })
        }
        row(InstrumentId.BASS, (0 until 64).map { NoteEvent(it.toDouble(), 1.0, root - 12, 0.95f) })
        row(InstrumentId.KICK, (0 until 64 step 2).map { NoteEvent(it.toDouble(), 1.0, 36, 1f) })
        row(InstrumentId.SNARE, (4 until 64 step 8).map { NoteEvent(it.toDouble(), 1.0, 38, 0.95f) })
        row(InstrumentId.HAT, (0 until 64).map { NoteEvent(it.toDouble(), 0.5, 42, 0.6f) })
        row(InstrumentId.CRASH, (0 until 64 step 16).map { NoteEvent(it.toDouble(), 8.0, 49, 0.9f) })
        val pattern = Pattern("Dense", 64, channels)
        val project = Project(name = "Dense", bpm = 180.0, patterns = mutableListOf(pattern), masterVolume = 0.9f)
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN; session.voiceCap = 512
        session.seekStep(0.0)
        val st = Stats()
        repeat(1880) { block -> // ~40 s sustained // ~20 s, pattern loops
            val s = cpuNanos(); val out = session.renderBlock(1024)
            if (block >= 20) st.add(out, (cpuNanos() - s) / 1e6, session.voiceCountForTest())
        }
        st.report("grid-dense-20s rows=${channels.size}")
        assertTrue("grid peak ${st.peak}", st.peak <= 0.99f)
        assertTrue("grid avg ${st.avgMs}ms", st.avgMs < 15.0)
        assertEquals(0, st.silent)
    }

    @Test fun probeSynthPlusGridSum() {
        // What AudioPlayer actually sums in 3.36: live synth
        // lane (cap 384) + 4 saved-song lanes (cap 256 each),
        // lane ceiling split across lanes, quality floor 3
        // from total voices, final soft limiter. Every held
        // note sounds: 30 live + 4x20 lane notes = 110.
        val ceiling = (0.99f / 5 * 0.9f).coerceIn(0.35f, 0.99f)
        val lanes = (0 until 4).map {
            SynthPlayer().apply {
                voiceCap = 256; tailBudget = 64
                qualityFloor = 3; laneCeiling = ceiling
            }.also { p ->
                for (i in 0 until 20) p.noteOn(worstPatch(), 40 + i + it * 3, 0.95f)
            }
        }
        val live = SynthPlayer().apply {
            voiceCap = 384; tailBudget = 64
            qualityFloor = 3; laneCeiling = ceiling
        }
        for (i in 0 until 30) live.noteOn(worstPatch(), 44 + i, 0.95f)
        val st = Stats()
        repeat(200) {
            val out = FloatArray(2048)
            val s = cpuNanos()
            live.renderInto(out, 1024)
            for (lane in lanes) lane.renderInto(out, 1024)
            val total = live.activeVoiceCount() +
                lanes.sumOf { it.activeVoiceCount() }
            for (i in out.indices) {
                out[i] = OutputStage.softLimitSample(out[i])
            }
            st.add(out, (cpuNanos() - s) / 1e6, total)
        }
        st.report("live-plus-four-lanes-336")
        assertTrue("lanes voices ${st.maxVoices} (all 110 held)",
            st.maxVoices == 110)
        assertTrue("lanes peak ${st.peak}", st.peak <= 1.0f)
        assertTrue("lanes overKnee ${st.overKneePct}%",
            st.overKneePct < 8.0)
        assertTrue("lanes avg ${st.avgMs}ms", st.avgMs < 21.33)
        assertEquals(0, st.silent)
        assertTrue(OutputStage.polyGainTarget(80) < 0.65f)
        assertEquals(1f, OutputStage.polyGainTarget(12), 0.001f)
    }
}
