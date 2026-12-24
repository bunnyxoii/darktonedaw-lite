package com.bunny.cryptwave

// cpuNanos() helper lives in ComplexLongSongStressTest.kt (same package).

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

/**
 * Bunny Dec 18 2026: look into all other versions for the
 * DarkFamiliar resource pile-up family (long session, many
 * tweaks/instrument swaps/per-block + whole-grid sound changes,
 * then dense metal playback crashing ~20 s in on her A16).
 * StaticBlackDAW has no song generator, so the session here is:
 * dense metal pattern, repeated edits x10 with playback each
 * time, then 35 s of metal. Guards: voice cap 40 + CPU
 * shedding caps, retrigger choke, undo size cap, bounded
 * processed-clip cache, media-cache pruning, no vocal/clip
 * stacking over a looping song, synth-lane voice cap.
 */
class MetalCrashStressTest {

    private fun bundled(): Map<InstrumentId, Pair<FloatArray, Int>> {
        val dir = listOf(
            File("src/main/assets/bundled"),
            File("app/src/main/assets/bundled")
        ).firstOrNull { it.isDirectory } ?: return emptyMap()
        val result = mutableMapOf<InstrumentId, Pair<FloatArray, Int>>()
        for (f in dir.listFiles().orEmpty()) {
            val base = f.name.removeSuffix(".wav")
            val split = base.lastIndexOf('_')
            if (split <= 0) continue
            val inst = try {
                InstrumentId.valueOf(base.substring(0, split))
            } catch (e: IllegalArgumentException) { continue }
            val root = base.substring(split + 1).toIntOrNull() ?: continue
            val mono = AudioTools.decodeWavToMono48k(f.readBytes())
            if (mono.isNotEmpty()) result[inst] = mono to root
        }
        return result
    }

    /** Densest metal: chugs + kick locked, long chords/pads/choir. */
    private fun metalProject(): Project {
        val channels = mutableListOf<Channel>()
        fun row(inst: InstrumentId, notes: List<NoteEvent>): Channel {
            val ch = Channel.defaultFor(inst)
            ch.notes.addAll(notes)
            ch.shape.distortion = 0.6f
            ch.shape.warmth = 0.3f
            ch.drive = 0.7f
            channels.add(ch)
            return ch
        }
        // Palm-mute chugs every 16th, same note, long gate.
        row(InstrumentId.PALM_MUTE, (0 until 64).map {
            NoteEvent(it.toDouble(), 2.0, 40, 0.95f)
        })
        row(InstrumentId.PALM_MUTE, (0 until 64 step 2).map {
            NoteEvent(it.toDouble(), 2.0, 47, 0.8f)
        })
        // Three long power chords.
        for (midi in listOf(40, 47, 52)) {
            row(InstrumentId.POWER_CHORD, listOf(
                NoteEvent(0.0, 32.0, midi, 0.9f),
                NoteEvent(32.0, 32.0, midi + 3, 0.9f)
            ))
        }
        // Three pads + three choirs held over the top.
        for (midi in listOf(52, 59, 64)) {
            row(InstrumentId.PAD, listOf(NoteEvent(0.0, 64.0, midi, 0.7f)))
            row(InstrumentId.CHOIR, listOf(NoteEvent(0.0, 64.0, midi, 0.7f)))
        }
        // 16th bass, drums.
        row(InstrumentId.BASS, (0 until 64).map {
            NoteEvent(it.toDouble(), 1.0, 28, 0.9f)
        })
        row(InstrumentId.KICK, (0 until 64 step 2).map {
            NoteEvent(it.toDouble(), 1.0, 36, 1.0f)
        })
        row(InstrumentId.SNARE, (4 until 64 step 8).map {
            NoteEvent(it.toDouble(), 1.0, 38, 0.9f)
        })
        row(InstrumentId.HAT, (0 until 64).map {
            NoteEvent(it.toDouble(), 0.5, 42, 0.6f)
        })
        row(InstrumentId.OPEN_HAT, (2 until 64 step 4).map {
            NoteEvent(it.toDouble(), 1.0, 46, 0.6f)
        })
        row(InstrumentId.CRASH, listOf(
            NoteEvent(0.0, 4.0, 49, 0.9f),
            NoteEvent(32.0, 4.0, 49, 0.9f)
        ))
        row(InstrumentId.LEAD, (0 until 64 step 4).map {
            NoteEvent(it.toDouble(), 3.0, 64 + (it / 4) % 5, 0.7f)
        })
        val pattern = Pattern("Metal Stress", 64, channels)
        return Project(
            name = "Metal Stress", bpm = 180.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0))
        )
    }

    private fun playSeconds(
        session: RenderSession, seconds: Int
    ): Triple<Float, Int, Double> {
        var peak = 0f
        var maxVoices = 0
        var totalMs = 0.0
        val blocks = SAMPLE_RATE * seconds / 1024
        repeat(blocks) {
            val t0 = cpuNanos()
            val out = session.renderBlock(1024)
            totalMs += (cpuNanos() - t0) / 1e6
            if (session.voiceCountForTest() > maxVoices) {
                maxVoices = session.voiceCountForTest()
            }
            for (v in out) {
                assertTrue(v.isFinite())
                if (abs(v) > peak) peak = abs(v)
            }
        }
        return Triple(peak, maxVoices, totalMs / blocks)
    }

    @Test
    fun longTweakSessionThenDenseMetalStaysLight() {
        val project = metalProject()
        val instruments = InstrumentId.values()
        val undo = mutableListOf<String>()
        val redo = mutableListOf<String>()
        // Her repro x10: mess sounds, change instruments, change
        // sounds per block, change whole-grid sounds, play, repeat.
        repeat(10) { cycle ->
            val pat = project.patterns[0]
            for ((i, ch) in pat.channels.withIndex()) {
                if (cycle > 0 && i % 3 == 0) {
                    ch.instrument =
                        instruments[(cycle * 7 + i * 13) % instruments.size]
                }
                ch.shape.distortion = (i % 5) * 0.2f
                ch.shape.warmth = (i % 3) * 0.3f
                ch.shape.tone = ((i + cycle) % 5 - 2) * 0.2f
                ch.drive = 0.3f + (i % 4) * 0.15f
                for ((j, n) in ch.notes.withIndex()) {
                    if (j % 3 == 0) {
                        n.blockDistortion = 0.7f
                        n.blockTone = -0.3f
                        n.blockPitch = 2.0
                    }
                }
            }
            // Autosave/undo snapshot each cycle, guard applied.
            undo.add(ProjectIO.save(project))
            ResourceGuard.trimHistory(undo, redo)
            assertTrue(undo.size <= ResourceGuard.HISTORY_MAX_COUNT)
            assertTrue(
                undo.sumOf { it.length } <=
                    ResourceGuard.HISTORY_MAX_CHARS ||
                    undo.size <= 2
            )
            val session = RenderSession(project)
            session.bundledSamples = bundled()
            session.mode = PlayMode.PATTERN
            session.patternIndex = 0
            session.seekStep(0.0)
            val (peak, maxVoices, avgMs) = playSeconds(session, 6)
            println("cycle $cycle peak=$peak maxVoices=$maxVoices " +
                "avgBlockMs=$avgMs jsonKB=" +
                "${ProjectIO.save(project).length / 1024}")
            assertTrue("audible cycle $cycle", peak > 0.01f)
            assertTrue("voices capped cycle $cycle: $maxVoices",
                maxVoices <= RenderSession.MAX_VOICES)
            assertTrue("avg block ${avgMs}ms cycle $cycle", avgMs < 21.3)
        }

        // Then dense metal, 35 s straight (past her ~20 s crash).
        val fresh = metalProject()
        val session = RenderSession(fresh)
        session.bundledSamples = bundled()
        session.mode = PlayMode.PATTERN
        session.patternIndex = 0
        session.seekStep(0.0)
        val (peak, maxVoices, avgMs) = playSeconds(session, 35)
        println("metal 35s peak=$peak maxVoices=$maxVoices " +
            "avgBlockMs=$avgMs")
        assertTrue("metal audible", peak > 0.01f)
        assertTrue("metal voices capped: $maxVoices",
            maxVoices <= RenderSession.MAX_VOICES)
        assertTrue("metal avg block ${avgMs}ms", avgMs < 21.3)

        // CPU shedding cap actually sheds.
        val shed = RenderSession(metalProject())
        shed.bundledSamples = bundled()
        shed.mode = PlayMode.PATTERN
        shed.voiceCap = 20
        shed.seekStep(0.0)
        val (_, shedVoices, shedMs) = playSeconds(shed, 10)
        println("shed cap20 maxVoices=$shedVoices avgBlockMs=$shedMs")
        assertTrue("shed voices <= 20: $shedVoices", shedVoices <= 20)
        // Shedding must actually bring render cost well under
        // real time (21.3 ms block), not just cap the count.
        assertTrue("shed avg block ${shedMs}ms", shedMs < 14.0)
    }

    @Test
    fun undoHistoryCappedBySizeAndCount() {
        val undo = mutableListOf<String>()
        val redo = mutableListOf<String>()
        // 40 snapshots of ~500 KB each = ~20 MB unguarded.
        repeat(40) {
            undo.add("x".repeat(500_000) + it)
            ResourceGuard.trimHistory(undo, redo)
        }
        assertTrue(undo.size <= ResourceGuard.HISTORY_MAX_COUNT)
        assertTrue("undo chars ${undo.sumOf { it.length }}",
            undo.sumOf { it.length } <= ResourceGuard.HISTORY_MAX_CHARS)
        assertTrue("newest kept", undo.last().endsWith("39"))
        // Huge single project: newest two always kept for Undo.
        val big = mutableListOf("a".repeat(5_000_000),
            "b".repeat(5_000_000), "c".repeat(5_000_000))
        ResourceGuard.trimHistory(big, redo)
        assertEquals(2, big.size)
        assertTrue(big.last().startsWith("c"))
    }

    @Test
    fun mediaCachePrunesUnreferencedReloadableOnly() {
        val cache = mutableMapOf(
            "keep.wav" to FloatArray(4),
            "old-song.wav" to FloatArray(4),
            "memory-only.wav" to FloatArray(4)
        )
        ResourceGuard.retainReferenced(
            cache, setOf("keep.wav")
        ) { name -> name != "memory-only.wav" }
        assertEquals(setOf("keep.wav", "memory-only.wav"), cache.keys)
    }

    @Test
    fun processedClipCacheBoundedAcrossTweaks() {
        val project = metalProject()
        project.blocks.clear()
        project.blocks.add(Block(0, 0))
        val raw = FloatArray(SAMPLE_RATE * 2) { i ->
            (sin(i * 0.05) * 0.3f).toFloat()
        }
        // One clip, tweaked 40 ways across a session: each tweak
        // is a new cache key; the cache must stay bounded.
        val clip = AudioClip("clip.wav", "clip", 0)
        project.audioClips.add(clip)
        val session = RenderSession(
            project, emptyMap(), mapOf("clip.wav" to raw)
        )
        session.mode = PlayMode.SONG
        session.loopSong = true
        repeat(40) { tweak ->
            clip.pitchSemitones = tweak * 0.5
            session.seekStep(0.0)
            session.renderBlock(1024)
            assertTrue(
                "cache ${session.processedCacheSizeForTest()}",
                session.processedCacheSizeForTest() <= 16
            )
        }
    }

    @Test
    fun longVocalOverLoopingSongDoesNotStack() {
        val project = metalProject()
        project.bpm = 240.0
        // 1-bar song block; vocal take is 20 s, far longer than
        // the loop, so an unguarded engine stacks a new vocal
        // processor every cycle.
        project.patterns[0].lengthSteps = 16
        val vocal = VocalClip("take.wav", 0, VocalPreset.CLEAN)
        project.vocalClips.add(vocal)
        val raw = FloatArray(SAMPLE_RATE * 20) { i ->
            (sin(i * 0.03) * 0.3f).toFloat()
        }
        val session = RenderSession(
            project, mapOf("take.wav" to raw)
        )
        session.mode = PlayMode.SONG
        session.loopSong = true
        session.seekStep(0.0)
        var maxPlaybacks = 0
        repeat(SAMPLE_RATE * 30 / 1024) {
            val out = session.renderBlock(1024)
            for (v in out) assertTrue(v.isFinite())
            if (session.playbackCountForTest() > maxPlaybacks) {
                maxPlaybacks = session.playbackCountForTest()
            }
        }
        println("looping song maxPlaybacks=$maxPlaybacks")
        assertTrue("vocal playbacks stacked: $maxPlaybacks",
            maxPlaybacks <= 1)
    }

    @Test
    fun synthLaneVoiceCapSheds() {
        val player = SynthPlayer(SAMPLE_RATE)
        player.voiceCap = 24
        val patch = SynthPresets.byName("Cathedral Scream Lead")
        for (midi in 36..84) player.noteOn(patch, midi, 0.9f)
        val out = FloatArray(1024 * 2)
        player.renderInto(out, 1024)
        println("synth voices=${player.activeVoiceCount()}")
        assertTrue(player.activeVoiceCount() <= 24)
        for (v in out) assertTrue(v.isFinite())
    }
}
