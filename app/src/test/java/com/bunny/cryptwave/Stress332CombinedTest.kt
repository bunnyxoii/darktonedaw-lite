package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3.32 combined stress (Bunny Dec 21 01:59): play synth WHILE
 * the song is playing — dense grid + vocal tracks + saved
 * synth songs, with rapid/many live synth keys on top, all
 * summed on the one audio thread like AudioPlayer does.
 * Caps/gain mirror the app config of the version under test,
 * passed as system properties so the same harness measures
 * old and new: defaults are the 3.36 config (grid 512,
 * synth 384, song lanes 256, no combined gain — lane
 * ceiling + polyphony gain + final soft limiter instead,
 * quality floor from total voices like AudioPlayer).
 *   -Dstress.gridCap -Dstress.synthCap -Dstress.laneCap
 *   -Dstress.combinedGain=0/1
 */
class Stress332CombinedTest {

    private fun worstPatch(name: String = "Worst") =
        SynthPatch(name, "Lead").apply {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.WAVETABLE
            unisonVoices = 7; unisonDetune = 0.6f; oscMix = 0.5f
            subLevel = 0.4f; noiseLevel = 0.1f
            cutoff = 0.85f; resonance = 0.5f
            attack = 0.005f; decay = 0.3f; sustain = 0.95f
            release = 2.0f
            distortion = 0.4f; chorus = 0.5f; delay = 0.4f
            reverb = 0.5f; volume = 0.9f
        }.clampAll()

    @Test fun synthOverPlayingSongSustained() {
        val gridCap = System.getProperty("stress.gridCap", "512").toInt()
        val synthCap = System.getProperty("stress.synthCap", "384").toInt()
        val laneCap = System.getProperty("stress.laneCap", "256").toInt()
        val combinedGainOn =
            System.getProperty("stress.combinedGain", "0") == "1"

        // Dense complex grid, 25 rows (same as probe grid).
        val channels = mutableListOf<Channel>()
        fun row(inst: InstrumentId, notes: List<NoteEvent>) {
            val ch = Channel.defaultFor(inst); ch.notes.addAll(notes)
            ch.shape.distortion = 0.55f; ch.shape.warmth = 0.3f
            ch.drive = 0.65f; channels.add(ch)
        }
        val root = 38
        repeat(4) { r ->
            row(InstrumentId.PALM_MUTE, (0 until 64).map {
                NoteEvent(it.toDouble(), 2.0, root + r * 7, 0.95f) })
        }
        for (midi in listOf(root, root + 7, root + 12, root + 19)) {
            row(InstrumentId.POWER_CHORD,
                listOf(NoteEvent(0.0, 64.0, midi, 0.9f)))
            row(InstrumentId.PAD,
                listOf(NoteEvent(0.0, 64.0, midi + 12, 0.8f)))
            row(InstrumentId.CHOIR,
                listOf(NoteEvent(0.0, 64.0, midi + 12, 0.8f)))
            row(InstrumentId.LEAD, (0 until 64 step 2).map {
                NoteEvent(it.toDouble(), 2.0, midi + 24, 0.85f) })
        }
        row(InstrumentId.BASS, (0 until 64).map {
            NoteEvent(it.toDouble(), 1.0, root - 12, 0.95f) })
        row(InstrumentId.KICK, (0 until 64 step 2).map {
            NoteEvent(it.toDouble(), 1.0, 36, 1f) })
        row(InstrumentId.SNARE, (4 until 64 step 8).map {
            NoteEvent(it.toDouble(), 1.0, 38, 0.95f) })
        row(InstrumentId.HAT, (0 until 64).map {
            NoteEvent(it.toDouble(), 0.5, 42, 0.6f) })
        row(InstrumentId.CRASH, (0 until 64 step 16).map {
            NoteEvent(it.toDouble(), 8.0, 49, 0.9f) })
        val pattern = Pattern("Dense", 64, channels)
        val project = Project(name = "Dense", bpm = 180.0,
            patterns = mutableListOf(pattern), masterVolume = 0.9f)
        // Vocal tracks over the song (song mode blocks so the
        // clips play; pattern repeats as song bars).
        project.blocks.add(Block(0, 0)); project.blocks.add(Block(0, 4))
        project.blocks.add(Block(0, 8)); project.blocks.add(Block(0, 12))
        val vocalAudio = mutableMapOf<String, FloatArray>()
        val presets = VocalPreset.values()
        for (take in 0 until 4) {
            val name = "take-$take.wav"
            vocalAudio[name] = FloatArray(SAMPLE_RATE * 12) { i ->
                (sin(i * 0.021 + take) * 0.25f +
                    sin(i * 0.043) * 0.15f).toFloat()
            }
            val clip = VocalClip(name, take * 4,
                presets[take % presets.size])
            clip.durationSteps = 256.0
            project.vocalClips.add(clip)
        }
        val session = RenderSession(project, vocalAudio)
        session.mode = PlayMode.SONG; session.loopSong = true
        session.voiceCap = gridCap; session.seekStep(0.0)

        // Two saved synth songs playing together.
        fun denseSong(name: String, rootNote: Int): SynthSong {
            val notes = mutableListOf<SynthNote>()
            for (step in 0 until 64) {
                notes.add(SynthNote(rootNote + step % 12,
                    step.toDouble(), 3.0, 0.9f))
                if (step % 2 == 0) notes.add(SynthNote(
                    rootNote - 12, step.toDouble(), 2.0, 0.85f))
            }
            return SynthSong(name, worstPatch(name), notes,
                160.0, 64, 0.9f, true, null)
        }
        val ceiling = (0.99f / 3 * 0.9f).coerceIn(0.35f, 0.99f)
        val lanes = (0 until 2).map {
            SynthPlayer().apply {
                voiceCap = laneCap; tailBudget = 64
                laneCeiling = ceiling
                playSong(denseSong("Lane $it", 48 + it * 5))
            }
        }
        // Live synth keys hammered over everything: layered
        // worst-case, 4 new keys per block, released late.
        val layered = LayeredSynth("Stress Layers")
        repeat(4) {
            layered.layers.add(SynthLayer(worstPatch("L$it"),
                true, 0.9f, 0f))
        }
        val live = SynthPlayer().apply {
            voiceCap = synthCap; tailBudget = 64
            laneCeiling = ceiling
        }
        val held = ArrayDeque<Int>()

        var blocks = 0; var cpuMs = 0.0; var worstMs = 0.0
        var peak = 0f; var overKnee = 0L; var samples = 0L
        var maxVoices = 0; var silent = 0; var energy = 0.0
        var combinedGain = 1f; var spawnMsTotal = 0.0
        val totalBlocks = 1880 // ~40 s sustained
        repeat(totalBlocks) { block ->
            val t0 = cpuNanos()
            repeat(4) { k ->
                val midi = 36 + ((block * 4 + k) % 61)
                live.noteOn(layered, midi, 0.95f)
                held.addLast(midi)
            }
            while (held.size > 48) live.noteOff(held.removeFirst())
            spawnMsTotal += (cpuNanos() - t0) / 1e6

            // Mirrors AudioPlayer 3.36 quality floor from
            // last block's total sounding voices.
            val q = when {
                maxVoices > 150 -> 3
                maxVoices > 84 -> 2
                maxVoices > 42 -> 1
                else -> 0
            }
            session.qualityFloor = q
            live.qualityFloor = q
            for (lane in lanes) lane.qualityFloor = q
            val start = cpuNanos()
            val out = session.renderBlock(1024)
            live.renderInto(out, 1024)
            for (lane in lanes) lane.renderInto(out, 1024)
            val totalVoices = session.voiceCountForTest() +
                live.activeVoiceCount() +
                lanes.sumOf { it.activeVoiceCount() }
            if (combinedGainOn) {
                // Mirrors AudioPlayer 3.32 combined gain.
                val target = if (totalVoices <= 14) 1f
                    else maxOf(0.22f,
                        Math.pow(14.0 / totalVoices, 0.75).toFloat())
                val coeff = if (target < combinedGain) 0.02f
                    else 0.0002f
                for (frame in 0 until 1024) {
                    combinedGain += (target - combinedGain) * coeff
                    out[frame * 2] *= combinedGain
                    out[frame * 2 + 1] *= combinedGain
                }
            }
            // Final output stage, as AudioPlayer applies it.
            for (i in out.indices) {
                out[i] = OutputStage.softLimitSample(out[i])
            }
            val ms = (cpuNanos() - start) / 1e6
            if (block >= 20) {
                blocks++; cpuMs += ms
                if (ms > worstMs) worstMs = ms
                if (totalVoices > maxVoices) maxVoices = totalVoices
                var bp = 0f
                for (v in out) {
                    assertTrue(v.isFinite())
                    val a = abs(v)
                    if (a > peak) peak = a
                    if (a > bp) bp = a
                    if (a > 0.9f) overKnee++
                    samples++; energy += v.toDouble() * v
                }
                if (bp < 0.001f) silent++
            }
        }
        val avgMs = cpuMs / blocks
        val overPct = 100.0 * overKnee / samples
        val rms = sqrt(energy / samples)
        println("STRESS332 combined gridCap=$gridCap synthCap=$synthCap " +
            "laneCap=$laneCap combinedGain=$combinedGainOn " +
            "blocks=$blocks avgMs=${"%.3f".format(avgMs)} " +
            "worstMs=${"%.3f".format(worstMs)} budgetMs=21.33 " +
            "peakPreLimit=${"%.2f".format(peak)} " +
            "rms=${"%.3f".format(rms)} " +
            "overKneePct=${"%.2f".format(overPct)} " +
            "maxVoices=$maxVoices silent=$silent " +
            "spawnMsPerBlock=${"%.3f".format(spawnMsTotal / totalBlocks)}")
        // 3.36 contract for synth-over-song: every note
        // through, clean, inside the block budget.
        assertTrue("combined avg ${avgMs}ms over budget",
            avgMs < 21.33)
        assertTrue("combined peak $peak", peak <= 1.0f)
        assertTrue("combined overKnee $overPct%", overPct < 8.0)
        assertEquals(0, silent)
    }
}
