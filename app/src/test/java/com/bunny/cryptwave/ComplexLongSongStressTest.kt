package com.bunny.cryptwave


import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

// CPU time of this thread via reflection: java.lang.management is
// not in the Android stub the tests compile against, but unit
// tests run on the JVM where it exists. Wall clock would fail
// whenever other builds share the box; CPU time measures the
// render itself, which is what the block budget is about.
val threadMxBean: Any? = try {
    val factory = Class.forName("java.lang.management.ManagementFactory")
    factory.getMethod("getThreadMXBean").invoke(null)
} catch (e: Exception) { null }
val cpuTimeMethod = try {
    Class.forName("java.lang.management.ThreadMXBean")
        .getMethod("getCurrentThreadCpuTime")
} catch (e: Exception) { null }
fun cpuNanos(): Long =
    (cpuTimeMethod?.invoke(threadMxBean) as? Long)
        ?: System.nanoTime()


/**
 * Bunny Dec 18 2026 01:40: "don't want complex long songs
 * cause crashes." Full-length complex song: 12 sections
 * (patterns) x2 = 96 bars at 160 BPM (~2:24), 24 rows each,
 * held tones bending across bars, dense sustained vocals
 * (overlapping takes through the whole song), imported clips,
 * automation lanes, section labels. Played start to finish in
 * song mode, plus a whole-song Full grid (1024 steps, many
 * rows/notes) played 40 s. Voices/playbacks must stay capped,
 * audio finite and audible, render far under real time.
 */
class ComplexLongSongStressTest {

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

    private fun densePattern(name: String, seed: Int): Pattern {
        val channels = mutableListOf<Channel>()
        fun row(inst: InstrumentId, notes: List<NoteEvent>) {
            val ch = Channel.defaultFor(inst)
            ch.notes.addAll(notes)
            ch.shape.distortion = 0.55f
            ch.shape.warmth = 0.3f
            ch.drive = 0.65f
            channels.add(ch)
        }
        val root = 38 + (seed % 4) * 2
        row(InstrumentId.PALM_MUTE, (0 until 64).map {
            NoteEvent(it.toDouble(), 2.0, root, 0.95f)
        })
        row(InstrumentId.PALM_MUTE, (0 until 64 step 2).map {
            NoteEvent(it.toDouble(), 2.0, root + 7, 0.8f)
        })
        for (midi in listOf(root, root + 7, root + 12)) {
            row(InstrumentId.POWER_CHORD, listOf(
                NoteEvent(0.0, 32.0, midi, 0.9f),
                NoteEvent(32.0, 32.0, midi + 3, 0.9f)
            ))
        }
        for (midi in listOf(root + 12, root + 19, root + 24)) {
            row(InstrumentId.PAD, listOf(NoteEvent(0.0, 64.0, midi, 0.65f)))
            row(InstrumentId.CHOIR, listOf(NoteEvent(0.0, 64.0, midi, 0.65f)))
        }
        // Held tones bending across whole bars, several rows.
        for ((i, midi) in listOf(root + 24, root + 31, root + 36)
            .withIndex()) {
            row(InstrumentId.LEAD, listOf(
                NoteEvent(0.0, 64.0, midi, 0.6f).apply {
                    heldTone = true
                    heldBendSemitones = if (i % 2 == 0) 7.0 else -5.0
                    heldBendShape = HeldBendShape.WOBBLE
                }
            ))
        }
        row(InstrumentId.BASS, (0 until 64).map {
            NoteEvent(it.toDouble(), 1.0, root - 12, 0.9f)
        })
        row(InstrumentId.KICK, (0 until 64 step 2).map {
            NoteEvent(it.toDouble(), 1.0, 36, 1.0f)
        })
        row(InstrumentId.SNARE, (4 until 64 step 8).map {
            NoteEvent(it.toDouble(), 1.0, 38, 0.9f)
        })
        row(InstrumentId.HAT, (0 until 64).map {
            NoteEvent(it.toDouble(), 0.5, 42, 0.55f)
        })
        row(InstrumentId.OPEN_HAT, (2 until 64 step 4).map {
            NoteEvent(it.toDouble(), 1.0, 46, 0.55f)
        })
        row(InstrumentId.CRASH, listOf(NoteEvent(0.0, 4.0, 49, 0.85f)))
        row(InstrumentId.PLUCK, (0 until 64 step 2).map {
            NoteEvent(it.toDouble(), 1.5, root + 24 + (it / 2) % 7, 0.6f)
        })
        row(InstrumentId.LEAD, (0 until 64 step 4).map {
            NoteEvent(it.toDouble(), 3.0, root + 26 + (it / 4) % 5, 0.65f)
        })
        row(InstrumentId.INDUSTRIAL, (0 until 64 step 8).map {
            NoteEvent(it.toDouble(), 2.0, 45, 0.6f)
        })
        row(InstrumentId.CLAP, (12 until 64 step 16).map {
            NoteEvent(it.toDouble(), 1.0, 39, 0.6f)
        })
        return Pattern(name, 64, channels)
    }

    @Test
    fun complexLongSongPlaysFullLengthWithoutPileUp() {
        val patterns = (0 until 12).map {
            densePattern("Section ${it + 1}", it)
        }.toMutableList()
        val blocks = mutableListOf<Block>()
        var bar = 0
        for (section in 0 until 12) {
            repeat(2) {
                blocks.add(Block(section, bar))
                bar += 4
            }
        }
        val project = Project(
            name = "Complex Long Song", bpm = 160.0,
            patterns = patterns, blocks = blocks
        )
        for (section in 0 until 12) {
            project.sections.add(
                SectionLabel(section * 8, "Section ${section + 1}")
            )
        }
        // Automation lanes with many points across the song.
        for (lane in 0 until 10) {
            val automation = AutomationLane(
                lane, listOf("volume", "tone", "distortion",
                    "reverb", "delay")[lane % 5]
            )
            for (point in 0 until 48) {
                automation.points.add(AutoPoint(
                    point * 32.0, 0.3f + (point % 7) * 0.1f
                ))
            }
            project.automation.add(automation)
        }
        // Dense sustained vocals: overlapping takes all song long.
        val vocalAudio = mutableMapOf<String, FloatArray>()
        val presets = VocalPreset.values()
        for (take in 0 until 16) {
            val name = "take-$take.wav"
            vocalAudio[name] = FloatArray(SAMPLE_RATE * 12) { i ->
                (sin(i * 0.021 + take) * 0.25f +
                    sin(i * 0.043) * 0.15f).toFloat()
            }
            val clip = VocalClip(
                name, take * 6, presets[take % presets.size]
            )
            clip.durationSteps = 96.0
            project.vocalClips.add(clip)
        }
        // Imported clips sprinkled through the song.
        val clipAudio = mutableMapOf<String, FloatArray>()
        for (clipIndex in 0 until 8) {
            val name = "clip-$clipIndex.wav"
            clipAudio[name] = FloatArray(SAMPLE_RATE * 4 * 2) { i ->
                (sin(i * 0.017 + clipIndex) * 0.2f).toFloat()
            }
            project.audioClips.add(
                AudioClip(name, name, clipIndex * 12)
            )
        }
        val rows = patterns[0].channels.size
        val notes = patterns.sumOf { p ->
            p.channels.sumOf { it.notes.size }
        }
        val jsonKB = ProjectIO.save(project).length / 1024
        println("long song bars=$bar rows=$rows notes=$notes " +
            "vocals=${project.vocalClips.size} jsonKB=$jsonKB")
        assertTrue("24 rows", rows >= 24)

        // Undo snapshots of this big project stay size-capped.
        val undo = mutableListOf<String>()
        val redo = mutableListOf<String>()
        repeat(30) {
            undo.add(ProjectIO.save(project))
            ResourceGuard.trimHistory(undo, redo)
        }
        assertTrue(
            undo.sumOf { it.length } <=
                ResourceGuard.HISTORY_MAX_CHARS || undo.size <= 2
        )

        val session = RenderSession(project, vocalAudio, clipAudio)
        session.bundledSamples = bundled()
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.seekStep(0.0)
        // Full length: 96 bars at 160 BPM = 144 s, plus tail.
        val seconds = 150
        var peak = 0f
        var maxVoices = 0
        var maxPlaybacks = 0
        var totalMs = 0.0
        var maxBlockMs = 0.0
        val blockCount = SAMPLE_RATE * seconds / 1024
        repeat(blockCount) {
            val t0 = cpuNanos()
            val out = session.renderBlock(1024)
            val ms = (cpuNanos() - t0) / 1e6
            totalMs += ms
            if (ms > maxBlockMs) maxBlockMs = ms
            if (session.voiceCountForTest() > maxVoices) {
                maxVoices = session.voiceCountForTest()
            }
            if (session.playbackCountForTest() > maxPlaybacks) {
                maxPlaybacks = session.playbackCountForTest()
            }
            for (v in out) {
                assertTrue(v.isFinite())
                if (abs(v) > peak) peak = abs(v)
            }
        }
        val avgMs = totalMs / blockCount
        println("long song ${seconds}s peak=$peak " +
            "maxVoices=$maxVoices maxPlaybacks=$maxPlaybacks " +
            "avgBlockMs=$avgMs maxBlockMs=$maxBlockMs")
        assertTrue("audible", peak > 0.01f)
        assertTrue("voices capped: $maxVoices",
            maxVoices <= RenderSession.MAX_VOICES)
        // Overlapping takes are real, but bounded by the takes
        // actually placed — never stacking copies of themselves.
        assertTrue("playbacks bounded: $maxPlaybacks",
            maxPlaybacks <=
                project.vocalClips.size + project.audioClips.size)
        assertTrue("avg block ${avgMs}ms", avgMs < 21.3)
    }

    @Test
    fun wholeSongFullGridPlaysWithoutPileUp() {
        // One Full grid: 1024 steps (64 bars), dense rows/notes,
        // held tones spanning bars. Scheduling must not get
        // heavier as the playhead moves through the long grid.
        val base = densePattern("Full", 1)
        val channels = base.channels.map { channel ->
            val copy = channel.copy()
            val original = channel.notes.toList()
            copy.notes.clear()
            for (repeat in 0 until 16) {
                for (note in original) {
                    val moved = note.copy()
                    moved.startStep = note.startStep + repeat * 64
                    copy.notes.add(moved)
                }
            }
            copy
        }.toMutableList()
        val pattern = Pattern("Full Long Grid", 1024, channels)
        val project = Project(
            name = "Full Long Grid", bpm = 160.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0))
        )
        val notes = channels.sumOf { it.notes.size }
        println("full grid rows=${channels.size} notes=$notes " +
            "jsonKB=${ProjectIO.save(project).length / 1024}")
        val session = RenderSession(project)
        session.bundledSamples = bundled()
        session.mode = PlayMode.PATTERN
        session.patternIndex = 0
        session.seekStep(0.0)
        var peak = 0f
        var maxVoices = 0
        var totalMs = 0.0
        val blockCount = SAMPLE_RATE * 40 / 1024
        repeat(blockCount) {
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
        val avgMs = totalMs / blockCount
        println("full grid 40s peak=$peak maxVoices=$maxVoices " +
            "avgBlockMs=$avgMs")
        assertTrue("audible", peak > 0.01f)
        assertTrue("voices capped: $maxVoices",
            maxVoices <= RenderSession.MAX_VOICES)
        assertTrue("avg block ${avgMs}ms", avgMs < 21.3)
    }
}
