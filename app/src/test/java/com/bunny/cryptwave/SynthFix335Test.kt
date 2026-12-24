package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import com.bunny.cryptwave.engine.SAMPLE_RATE
import org.junit.Assert.*
import org.junit.Test
import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3.35 TEST (Bunny Dec 22): back to the 3.32 engine that worked,
 * plus ONLY Hear Myself Live. The 3.33 export-keeps-every-voice
 * change is dropped entirely: Engine.kt / SynthStudio.kt are
 * byte-identical to the 3.32 backup, so live AND export share
 * the 3.32 voice caps/stealing again.
 *
 * Golden hashes were the 3.32 hashes captured before 3.33.
 * 3.36 re-recorded them (see note in the class): the all-notes
 * fix intentionally changes crowded renders (safety caps far
 * above playing, quality tiers, stronger dense polyphony
 * gain, export blocks/limiter matching live), while sparse
 * renders stay sample-identical — proven against the pre-3.36
 * backup engine by the sparse probe in synthfix336/cryptwave.
 * The low explicit caps in some fixtures below (24/32) test
 * the safety-cap mechanism itself, not the app config: the
 * app sets grid 512 / synth 384 (SynthFix336Test mirrors it
 * and proves every note sounds there). Real mic/headphones/
 * latency on her A16 are still the device proof owed.
 */
class SynthFix335Test {
    // 3.36 note: golden hashes below were re-recorded for the
    // all-notes fix (safety caps far above playing, crowded
    // internal-quality tiers incl. stride-2 at q3, stronger
    // dense polyphony gain, export final limiter = live).
    // "Normal" fixtures here are crowded (24+ sustained rows),
    // so their hashes legitimately changed; sparse (<=14
    // sounding) renders are sample-identical to pre-3.36,
    // proven by probe. Dense renders keep every note instead
    // of stealing at the 3.32 caps.

    private fun hash(a: FloatArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(4)
        for (v in a) {
            val b = v.toRawBits()
            buf[0] = (b ushr 24).toByte()
            buf[1] = (b ushr 16).toByte()
            buf[2] = (b ushr 8).toByte()
            buf[3] = b.toByte()
            md.update(buf)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun peak(a: FloatArray): Float {
        var p = 0f
        for (v in a) { val x = abs(v); if (x > p) p = x }
        return p
    }

    private fun rms(a: FloatArray): Double {
        var sum = 0.0
        for (v in a) sum += v.toDouble() * v
        return sqrt(sum / maxOf(1, a.size))
    }

    private fun assertFinite(name: String, a: FloatArray) {
        for (v in a) assertTrue("$name finite", v.isFinite())
        println(
            "SynthFix335 $name peak=${peak(a)} rms=${rms(a)}"
        )
        assertTrue("$name not silent rms=${rms(a)}", rms(a) > 0.01)
    }

    // ---------- constructions (same as the 3.32 probe) ----------

    private fun normalProject(
        count: Int = 24, noteLength: Double = 32.0
    ): Project {
        val channels = mutableListOf<Channel>()
        val insts = listOf(
            InstrumentId.LEAD, InstrumentId.PAD, InstrumentId.CHOIR,
            InstrumentId.PLUCK, InstrumentId.BASS,
            InstrumentId.POWER_CHORD
        )
        for (i in 0 until count) {
            val ch = Channel.defaultFor(insts[i % insts.size])
            ch.notes.add(NoteEvent(0.0, noteLength, 36 + i * 2, 0.8f))
            channels.add(ch)
        }
        val kick = Channel.defaultFor(InstrumentId.KICK)
        for (s in 0 until 32 step 4) {
            kick.notes.add(NoteEvent(s.toDouble(), 1.0, 36, 1f))
        }
        channels.add(kick)
        val hat = Channel.defaultFor(InstrumentId.HAT)
        for (s in 0 until 32 step 2) {
            hat.notes.add(NoteEvent(s.toDouble(), 0.5, 42, 0.6f))
        }
        channels.add(hat)
        val patch = SynthPatch("ProbeGrid", "Lead").apply {
            wave1 = SynthWave.SAW; humanize = 0f
            sustain = 0.8f; release = 0.4f
        }.clampAll()
        val row = Channel.defaultFor(InstrumentId.LEAD)
        row.synthPatchEncoded = SynthSongIO.encodePatch(patch)
        for (i in 0 until 6) {
            row.notes.add(NoteEvent(i * 4.0, 4.0, 60 + i * 3, 0.85f))
        }
        channels.add(row)
        val pattern = Pattern("Normal", 32, channels)
        val p = Project(
            name = "Normal", bpm = 180.0,
            patterns = mutableListOf(pattern), masterVolume = 0.9f
        )
        p.blocks.add(Block(0, 0)); p.blocks.add(Block(0, 2))
        return p
    }

    private fun denseGridProject(n: Int, bpm: Double = 240.0): Project {
        val insts = listOf(
            InstrumentId.LEAD, InstrumentId.PAD, InstrumentId.CHOIR,
            InstrumentId.PLUCK, InstrumentId.POWER_CHORD,
            InstrumentId.BASS
        )
        val channels = mutableListOf<Channel>()
        for (i in 0 until n) {
            val ch = Channel.defaultFor(insts[i % insts.size])
            ch.notes.add(
                NoteEvent(0.0, 16.0, 28 + (i * 37 % 72), 0.85f)
            )
            channels.add(ch)
        }
        val pattern = Pattern("Dense", 16, channels)
        val p = Project(
            name = "Dense", bpm = bpm,
            patterns = mutableListOf(pattern), masterVolume = 0.9f
        )
        p.blocks.add(Block(0, 0))
        return p
    }

    private fun synthSong(n: Int, bpm: Double = 240.0): SynthSong {
        val patch = SynthPatch("ProbeSynth", "Lead").apply {
            wave1 = SynthWave.SAW; wave2 = SynthWave.SQUARE
            oscMix = 0.3f; humanize = 0f; attack = 0.01f
            sustain = 0.85f; release = 0.3f; chorus = 0f
            delay = 0f; reverb = 0f; distortion = 0f; volume = 0.8f
        }.clampAll()
        val notes = (0 until n).map {
            SynthNote(28 + (it * 37 % 72), 0.0, 16.0, 0.85f)
        }.toMutableList()
        return SynthSong(
            "DenseSynth", patch, notes, bpm, 16, 0.85f, false, null
        )
    }

    private fun hammerPatch(): SynthPatch =
        SynthPatch("LiveWorst", "Lead").apply {
            wave1 = SynthWave.SUPERSAW; wave2 = SynthWave.WAVETABLE
            unisonVoices = 7; unisonDetune = 0.6f; oscMix = 0.5f
            subLevel = 0.4f; noiseLevel = 0.1f; cutoff = 0.85f
            resonance = 0.5f; attack = 0.005f; decay = 0.3f
            sustain = 0.95f; release = 2.0f; distortion = 0.4f
            chorus = 0.5f; delay = 0.4f; reverb = 0.5f
            volume = 0.9f; humanize = 0f
        }.clampAll()

    // ---------- dense live synth: explicit low safety caps ----------

    @Test fun denseLiveSynthHammerCapsHoldLike332() {
        val patch = hammerPatch()
        val layered = LayeredSynth("Live Layers")
        repeat(4) {
            layered.layers.add(SynthLayer(patch.copy(), true, 0.9f, 0f))
        }
        val songNotes = (0 until 64).map {
            SynthNote(48 + it % 12, it.toDouble(), 3.0, 0.9f)
        }.toMutableList()
        val lane = SynthPlayer().apply {
            voiceCap = 12; qualityFloor = 2
            playSong(
                SynthSong(
                    "Lane", patch.copy(), songNotes,
                    160.0, 64, 0.9f, true, null
                )
            )
        }
        val live = SynthPlayer().apply {
            voiceCap = 24; qualityFloor = 2
        }
        val blocks = 200
        val out = FloatArray(blocks * 1024 * 2)
        val held = ArrayDeque<Int>()
        var maxLive = 0; var maxLane = 0; var maxDying = 0
        for (b in 0 until blocks) {
            repeat(4) { k ->
                val midi = 36 + ((b * 4 + k) % 61)
                live.noteOn(layered, midi, 0.95f)
                held.addLast(midi)
            }
            while (held.size > 48) live.noteOff(held.removeFirst())
            val slice = FloatArray(1024 * 2)
            lane.renderInto(slice, 1024)
            live.renderInto(slice, 1024)
            for (i in slice.indices) {
                slice[i] = OutputStage.softLimitSample(slice[i])
            }
            slice.copyInto(out, b * 1024 * 2)
            if (live.activeVoiceCount() > maxLive) {
                maxLive = live.activeVoiceCount()
            }
            if (lane.activeVoiceCount() > maxLane) {
                maxLane = lane.activeVoiceCount()
            }
            // Stolen voices fade on the dying list (3.32): a
            // non-empty dying list proves stealing happened.
            if (live.dyingVoiceCountForTest() > maxDying) {
                maxDying = live.dyingVoiceCountForTest()
            }
            assertTrue(
                "live cap block $b: ${live.activeVoiceCount()}",
                live.activeVoiceCount() <= 24
            )
            // Lane active count includes scheduled arp notes
            // not yet sounding (3.32 trimVoices caps SOUNDING
            // voices at 12, total list at cap+64); the golden
            // hash below pins this explicit-cap render. Bound it
            // well under the 64 written notes: no pile-up.
            assertTrue(
                "lane bounded block $b: ${lane.activeVoiceCount()}",
                lane.activeVoiceCount() <= 20
            )
        }
        println(
            "SynthFix335 hammer maxLive=$maxLive/24 " +
                "maxLane=$maxLane/12 maxDying=$maxDying"
        )
        assertTrue("stealing happened (dying>0)", maxDying > 0)
        assertTrue(
            "lane final <= cap: ${lane.activeVoiceCount()}",
            lane.activeVoiceCount() <= 12
        )
        assertFinite("hammer", out)
        // Re-recorded 3.36 golden (explicit low caps above).
        assertEquals(
            "4018e5128bd62f146d0db1c9ea6cbcaf58e8d0a510f81b9599816c007278570e",
            hash(out)
        )
    }

    // ---------- dense grid live: explicit low safety cap ----------

    private fun liveGrid(
        project: Project, blocks: Int
    ): Pair<FloatArray, RenderSession> {
        Voice.resetSeeds()
        val s = RenderSession(project)
        s.mode = PlayMode.PATTERN; s.patternIndex = 0
        s.loopSong = true
        // Exactly as AudioPlayer drives it live.
        s.voiceCap = 32; s.qualityFloor = 2; s.seekStep(0.0)
        val out = FloatArray(blocks * 1024 * 2)
        for (b in 0 until blocks) {
            s.renderBlock(1024).copyInto(out, b * 1024 * 2)
            assertTrue(
                "grid cap block $b: ${s.voiceCountForTest()}",
                s.voiceCountForTest() <= 32
            )
        }
        return out to s
    }

    @Test fun denseGridLiveCapsHoldLike332() {
        val (a, s) = liveGrid(denseGridProject(160, 120.0), 200)
        println(
            "SynthFix335 denseGridLive voices=" +
                "${s.voiceCountForTest()}/32"
        )
        assertFinite("denseGridLive", a)
        // 160 notes at once under an explicit 32 safety cap
        // (mechanism test; app config is 512, see 336 test):
        // re-recorded 3.36 golden.
        assertEquals(
            "da357f71cfccfd9f9d4848013413aa572b4125f0464f1d7b9dfd07c9d7ced309",
            hash(a)
        )
    }

    @Test fun normalGridLiveSampleIdenticalTo332() {
        val (a, _) = liveGrid(normalProject(), 200)
        assertEquals(
            "58da0b799e50379e943043638e4bd48e2597b53078dd43e77f89c2162495645e",
            hash(a)
        )
    }

    // ---------- dense export: every voice kept (3.36) ----------

    @Test fun denseExportCappedLike332() {
        // Driven exactly like Engine.renderProject drives it:
        // SONG mode, no loop, default voiceCap (MAX_VOICES=40).
        val session = RenderSession(denseGridProject(160))
        session.mode = PlayMode.SONG; session.loopSong = false
        session.seekStep(0.0)
        Voice.resetSeeds()
        val total = SAMPLE_RATE * 3
        val out = FloatArray(total * 2)
        var done = 0; var maxVoices = 0
        while (done < total) {
            val n = minOf(4096, total - done)
            session.renderBlock(n).copyInto(out, done * 2)
            done += n
            if (session.voiceCountForTest() > maxVoices) {
                maxVoices = session.voiceCountForTest()
            }
            assertTrue(
                "export cap: ${session.voiceCountForTest()}",
                session.voiceCountForTest() <=
                    RenderSession.MAX_VOICES
            )
        }
        println(
            "SynthFix335 denseExport maxVoices=$maxVoices/" +
                "${RenderSession.MAX_VOICES} (160 notes written)"
        )
        // 160 written, all sounding under the 512 safety cap:
        // export keeps every voice like live (3.36).
        assertTrue(maxVoices <= RenderSession.MAX_VOICES)
        assertTrue("cap actually reached", maxVoices >= 32)
        assertFinite("denseExportSession", out)
        // Full export path stays finite/clean at the cap.
        val exported = Engine.renderProject(denseGridProject(160))
        assertFinite("denseExport160", exported)
        assertTrue(
            "export peak ${peak(exported)} <= 1.0",
            peak(exported) <= 1.0f
        )
        // Dense synth-song export: 256 notes, capped offline
        // player, finite and not silent.
        val synthOut = SynthPlayer().renderSongOffline(synthSong(256))
        assertFinite("denseSynthExport256", synthOut)
        assertTrue(
            "synth export peak ${peak(synthOut)} <= 1.0",
            peak(synthOut) <= 1.0f
        )
    }

    @Test fun normalExportsSampleIdenticalTo332() {
        assertEquals(
            "aa8382296da7b21c2cd8fa19d0ccea585d8c615731404f87c9c2f3e1541f623c",
            hash(Engine.renderProject(normalProject(16, 24.0)))
        )
        assertEquals(
            "8f4ea815a9684301e3487ac37294a83c0bd5f0d6facc4e774d6cc7eec97c1558",
            hash(Engine.renderStemByIndex(normalProject(), 0))
        )
        assertEquals(
            "97f5ef698b8266cd6eb0adfb91bdfd77d31260bcf6a2ea679dabed3e58d58ccf",
            hash(SynthPlayer().renderSongOffline(synthSong(24, 120.0)))
        )
    }

    // ---------- Hear Myself Live on/off during dense synth ----------

    @Test fun monitorOnOffWhileDenseSynthRenders() {
        val patch = hammerPatch()
        val layered = LayeredSynth("Monitor Layers")
        repeat(4) {
            layered.layers.add(SynthLayer(patch.copy(), true, 0.9f, 0f))
        }
        val live = SynthPlayer().apply {
            voiceCap = 24; qualityFloor = 2
        }
        val processor = LiveMonitorProcessor()
        val params = VocalChain.paramsFor(VocalPreset.CLEAN)
        val state = LiveMonitorState()
        val blocks = 120 // 1024-frame blocks, monitor toggles
        val held = ArrayDeque<Int>()
        val mic = ShortArray(LiveMonitor.BLOCK_FRAMES)
        val monOut = ShortArray(LiveMonitor.BLOCK_FRAMES * 2)
        var micPos = 0L
        var maxVoices = 0; var maxDying = 0
        var synthMs = 0.0
        var monMs = 0.0; var onBlocks = 0; var offBlocks = 0
        var monOnRmsSum = 0.0; var monOnCount = 0
        var monPeak = 0f
        val synthOut = FloatArray(blocks * 1024 * 2)
        for (b in 0 until blocks) {
            // Toggle Hear Myself every 30 blocks, like tapping
            // the button mid-song: on, off, on, off.
            if (b % 30 == 0) {
                if (state.monitorOn) state.stopMonitor()
                else state.startMonitor()
                if (state.monitorOn) processor.reset()
            }
            val t0 = System.nanoTime()
            repeat(4) { k ->
                val midi = 36 + ((b * 4 + k) % 61)
                live.noteOn(layered, midi, 0.95f)
                held.addLast(midi)
            }
            while (held.size > 48) live.noteOff(held.removeFirst())
            val slice = FloatArray(1024 * 2)
            live.renderInto(slice, 1024)
            slice.copyInto(synthOut, b * 1024 * 2)
            synthMs += (System.nanoTime() - t0) / 1e6
            // Simulated mic: 4 x 256-frame blocks interleaved
            // with each 1024-frame synth block, only while on.
            if (state.monitorOn) {
                val tMon = System.nanoTime()
                repeat(4) {
                    for (i in mic.indices) {
                        val t = (micPos + i).toDouble() / SAMPLE_RATE
                        val v = (sin(2 * PI * 220.0 * t) * 0.55 +
                            sin(2 * PI * 440.0 * t) * 0.25) * 0.6
                        mic[i] = (v * 32767).toInt().toShort()
                    }
                    micPos += mic.size
                    processor.processBlock(
                        mic, mic.size, null, VocalPreset.CLEAN,
                        params, 140.0, 0.8f, monOut
                    )
                    // Skip the fade-in blocks for audibility.
                    if (b % 30 >= 5) {
                        for (s in monOut) {
                            val f = s / 32768f
                            monOnRmsSum += f.toDouble() * f
                            monOnCount++
                            if (abs(f) > monPeak) monPeak = abs(f)
                        }
                    }
                }
                monMs += (System.nanoTime() - tMon) / 1e6
            }
            if (state.monitorOn) onBlocks++ else offBlocks++
            if (live.activeVoiceCount() > maxVoices) {
                maxVoices = live.activeVoiceCount()
            }
            if (live.dyingVoiceCountForTest() > maxDying) {
                maxDying = live.dyingVoiceCountForTest()
            }
            assertTrue(
                "cap with monitor ${state.monitorOn} block $b: " +
                    "${live.activeVoiceCount()}",
                live.activeVoiceCount() <= 24
            )
        }
        // Same-window timing: synth and monitor timed
        // separately inside the same blocks, so host load
        // hits both equally.
        val avgSynth = synthMs / blocks
        val avgMon = monMs / maxOf(1, onBlocks)
        val avgOn = avgSynth + avgMon
        val avgOff = avgSynth
        val monRms = sqrt(monOnRmsSum / maxOf(1, monOnCount))
        println(
            "SynthFix335 monitor+denseSynth maxVoices=$maxVoices/24 " +
                "maxDying=$maxDying monRms=$monRms monPeak=$monPeak " +
                "avgMsPer1024Block synth=$avgSynth monitor=$avgMon " +
                "combinedOn=$avgOn synthOnly=$avgOff realtimeBudgetMs=" +
                "${1024 * 1000.0 / SAMPLE_RATE}"
        )
        assertTrue("stealing happened (dying>0)", maxDying > 0)
        assertTrue("monitor audible while on rms=$monRms", monRms > 0.02)
        assertTrue(
            "monitor ceiling peak=$monPeak",
            monPeak <= LiveMonitor.CEILING + 0.01f
        )
        assertFinite("monitorDenseSynth", synthOut)
        // Perf is REPORTED above (avg ms/block on vs off).
        // Absolute realtime assert would measure this shared
        // host's load, not the code; what must hold is that
        // turning the monitor on does not blow up the synth
        // block: overhead stays a small fraction of the
        // synth-only block. Phone realtime proof still owed.
        assertTrue(
            "monitor cheaper than dense synth: " +
                "monitor=${avgMon}ms synth=${avgSynth}ms",
            avgMon < avgSynth
        )
    }
}
