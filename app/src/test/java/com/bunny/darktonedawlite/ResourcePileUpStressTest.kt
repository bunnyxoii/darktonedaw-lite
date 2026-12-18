package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.AudioClip
import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.Channel
import com.bunny.darktonedawlite.engine.InstrumentId
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.PlayMode
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.ProjectIO
import com.bunny.darktonedawlite.engine.RenderSession
import com.bunny.darktonedawlite.engine.ResourceGuards
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalPreset
import com.bunny.darktonedawlite.engine.VocalTrack
import com.bunny.darktonedawlite.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

/**
 * Long-session resource pile-up stress (v2.3.9): a dense
 * metal-like pattern played while sounds are swapped and
 * tweaked per block and across the whole grid, over and over,
 * must stay bounded — voices capped and choked, caches
 * bounded, undo snapshots capped by total size, and no clip
 * stacking a fresh processor on itself every loop.
 */
class ResourcePileUpStressTest {

    /** Dense metal: chugs + kick locked, power chords, pad, choir. */
    private fun metalProject(): Project {
        val channels = mutableListOf<Channel>()
        fun ch(inst: InstrumentId, notes: List<NoteEvent>): Channel {
            val c = Channel(inst)
            c.notes.addAll(notes)
            c.shape.distortion = 0.6f
            channels.add(c)
            return c
        }
        fun every(step: Int, len: Double, midi: Int, from: Int = 0, to: Int = 64) =
            (from until to step step).map { NoteEvent(it.toDouble(), len, midi, 0.95f) }
        ch(InstrumentId.INDUSTRIAL_KICK, every(2, 1.0, 36))
        ch(InstrumentId.STEEL_SNARE, every(8, 1.0, 38, from = 4))
        ch(InstrumentId.HAT, every(1, 0.5, 42))
        ch(InstrumentId.OPEN_HAT, every(16, 2.0, 46, from = 14))
        ch(InstrumentId.CRASH, every(32, 4.0, 49))
        // Palm-mute chugs on every 16th, same note: retrigger city.
        ch(InstrumentId.PALM_MUTE, every(1, 2.0, 40))
        ch(InstrumentId.PALM_MUTE, every(1, 2.0, 47))
        ch(InstrumentId.DIST_SAW_BASS, every(1, 2.0, 28))
        // Long power chords + pad + choir stacking under the chugs.
        for (midi in listOf(40, 47, 52)) {
            ch(InstrumentId.POWER_CHORD, every(16, 16.0, midi))
            ch(InstrumentId.PAD, every(16, 16.0, midi + 12))
            ch(InstrumentId.CHOIR, every(16, 16.0, midi + 19))
        }
        ch(InstrumentId.HARSH_LEAD, every(2, 1.0, 64))
        val pattern = Pattern("Metal", 64, channels)
        val project = Project(
            name = "Metal Stress", bpm = 180.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0))
        )
        return project
    }

    private fun renderSeconds(session: RenderSession, seconds: Double): FloatArray {
        val blocks = (seconds * 48000 / 1024).toInt()
        var all = FloatArray(0)
        var maxVoices = 0
        repeat(blocks) {
            all += session.renderBlock(1024)
            if (session.activeVoiceCount > maxVoices) {
                maxVoices = session.activeVoiceCount
            }
            assertTrue(
                "voices ${session.activeVoiceCount} over cap ${session.voiceCap}",
                session.activeVoiceCount <= session.voiceCap
            )
        }
        assertTrue("never got dense (max $maxVoices voices)", maxVoices >= 15)
        return all
    }

    private fun assertCleanAudible(name: String, audio: FloatArray) {
        assertTrue("$name non-finite", audio.all { it.isFinite() })
        assertTrue("$name silent (rms ${rmsOf(audio)})", rmsOf(audio) > 0.001)
    }

    @Test
    fun denseMetalLongSessionWithTweaksStaysBounded() {
        val project = metalProject()
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.patternIndex = 0
        session.seekStep(0.0)
        val undo = mutableListOf<String>()
        val redo = mutableListOf<String>()
        val swaps = listOf(
            InstrumentId.PALM_MUTE, InstrumentId.POWER_CHORD,
            InstrumentId.DIST_SAW_BASS, InstrumentId.HK_AGGRO_LEAD,
            InstrumentId.FACTORY_BASS, InstrumentId.HARSH_LEAD
        )
        // Her session shape, x12: play, swap instruments, tweak
        // per-block sounds, tweak the whole grid, snapshot undo.
        repeat(12) { round ->
            assertCleanAudible("round $round", renderSeconds(session, 4.0))
            val pattern = project.patterns[0]
            for ((i, channel) in pattern.channels.withIndex()) {
                if (i % 3 == 0) {
                    channel.instrument = swaps[(round + i) % swaps.size]
                }
                // Whole-grid sound change.
                channel.shape.distortion = ((round * 7 + i) % 10) / 10f
                channel.shape.tone = ((round + i) % 5 - 2) / 2f
                channel.shape.pitchSemitones = ((round + i) % 3 - 1).toDouble()
                // Per-block sound changes.
                for (note in channel.notes) {
                    note.blockDistortion = ((round + note.midi) % 10) / 10f
                    note.blockTone = ((round % 5) - 2) / 2f
                    note.blockPitch = ((round % 3) - 1).toDouble()
                }
            }
            undo.add(ProjectIO.save(project))
            ResourceGuards.trimHistory(undo, redo)
            val historyChars = undo.sumOf { it.length } + redo.sumOf { it.length }
            assertTrue(
                "history $historyChars over cap",
                historyChars <= ResourceGuards.MAX_HISTORY_CHARS
            )
            assertTrue(undo.size <= ResourceGuards.MAX_HISTORY_COUNT)
        }
        // Project itself never grew: same patterns/rows/notes.
        assertEquals(1, project.patterns.size)
        println(
            "metal stress: project JSON ${ProjectIO.save(project).length} chars, " +
                "undo ${undo.size} snapshots " +
                "${undo.sumOf { it.length }} chars"
        )
    }

    @Test
    fun cpuSheddingLowersVoiceCapAndRenderStaysClean() {
        assertEquals(40, ResourceGuards.voiceCapForCpu(10f))
        assertEquals(34, ResourceGuards.voiceCapForCpu(50f))
        assertEquals(28, ResourceGuards.voiceCapForCpu(70f))
        assertEquals(20, ResourceGuards.voiceCapForCpu(90f))
        val session = RenderSession(metalProject())
        session.mode = PlayMode.PATTERN
        session.seekStep(0.0)
        session.setVoiceCapForCpu(95f)
        assertEquals(20, session.voiceCap)
        assertCleanAudible("shed metal", renderSeconds(session, 6.0))
        session.setVoiceCapForCpu(5f)
        assertEquals(40, session.voiceCap)
        assertCleanAudible("recovered metal", renderSeconds(session, 4.0))
    }

    @Test
    fun undoHistoryCappedByTotalSizeNotJustCount() {
        // A big song: many patterns of dense notes.
        val project = metalProject()
        repeat(39) {
            val copy = Pattern("Copy $it", 64, mutableListOf())
            for (channel in project.patterns[0].channels) {
                val c = Channel(channel.instrument)
                c.notes.addAll(channel.notes.map {
                    NoteEvent(it.startStep, it.lengthSteps, it.midi, it.velocity)
                })
                copy.channels.add(c)
            }
            project.patterns.add(copy)
        }
        val snapshot = ProjectIO.save(project)
        println("big project JSON: ${snapshot.length} chars x30 = " +
            "${snapshot.length * 30L} retained before the size cap")
        val undo = mutableListOf<String>()
        val redo = mutableListOf<String>()
        repeat(30) {
            undo.add(snapshot)
            ResourceGuards.trimHistory(undo, redo)
        }
        val total = undo.sumOf { it.length.toLong() }
        assertTrue("undo retained $total chars", total <=
            maxOf(ResourceGuards.MAX_HISTORY_CHARS.toLong(), snapshot.length * 2L))
        assertTrue("undo kept ${undo.size}", undo.size >= 2)
        // Redo is trimmed before undo.
        val undo2 = mutableListOf("u".repeat(2_000_000), "u".repeat(2_000_000))
        val redo2 = mutableListOf("r".repeat(2_000_000), "r".repeat(2_000_000))
        ResourceGuards.trimHistory(undo2, redo2)
        assertEquals(2, undo2.size)
        assertTrue(redo2.size < 2)
    }

    @Test
    fun processedClipAndStretchedVocalCachesAreBounded() {
        val project = metalProject()
        project.bpm = 140.0
        // One long imported clip, tweaked 40 ways (each tweak is
        // a new cache key: pitch/speed/params all count).
        val clipAudio = mapOf(
            "loop.wav" to FloatArray(48000 * 20 * 2) { i ->
                (sin(i * 0.01) * 0.5).toFloat()
            }
        )
        val clip = AudioClip("loop.wav", "Loop", 0)
        project.audioClips.add(clip)
        // One vocal on a track whose speed keeps changing.
        val vocalAudio = mapOf(
            "take.wav" to FloatArray(48000 * 10) { i ->
                (sin(i * 0.02) * 0.5).toFloat()
            }
        )
        val track = VocalTrack(1, "Vox")
        project.vocalTracks.add(track)
        project.vocalClips.add(
            VocalClip("take.wav", 0, VocalPreset.CLEAN, 0.9f, trackId = 1)
        )
        val session = RenderSession(project, vocalAudio, clipAudio)
        session.mode = PlayMode.SONG
        repeat(40) { round ->
            clip.pitchSemitones = (round % 13 - 6).toDouble()
            clip.speed = 0.8 + (round % 9) * 0.05
            clip.params.distortionAmount = (round % 10) / 10f
            track.speed = 0.6 + (round % 17) * 0.05
            session.seekStep(0.0)
            val audio = renderSeconds(session, 1.0)
            assertTrue("round $round non-finite", audio.all { it.isFinite() })
            assertTrue(
                "clip cache ${session.processedClipCacheSize} entries",
                session.processedClipCacheSize <= RenderSession.MAX_CACHE_ENTRIES
            )
            assertTrue(
                "clip cache ${session.processedClipCacheFloats} floats",
                session.processedClipCacheFloats <=
                    RenderSession.MAX_CACHE_FLOATS ||
                    session.processedClipCacheSize == 1
            )
            assertTrue(
                "stretch cache ${session.stretchedVocalCacheSize} entries",
                session.stretchedVocalCacheSize <= RenderSession.MAX_CACHE_ENTRIES
            )
            assertTrue(
                "stretch cache ${session.stretchedVocalCacheFloats} floats",
                session.stretchedVocalCacheFloats <=
                    RenderSession.MAX_CACHE_FLOATS ||
                    session.stretchedVocalCacheSize == 1
            )
            // Same clip/take never stacks a second playback.
            assertTrue(session.clipPlaybackCount <= 1)
            assertTrue(session.vocalPlaybackCount <= 1)
        }
        println(
            "caches after 40 tweaks: clip ${session.processedClipCacheSize} " +
                "entries/${session.processedClipCacheFloats} floats, stretch " +
                "${session.stretchedVocalCacheSize} entries/" +
                "${session.stretchedVocalCacheFloats} floats"
        )
    }

    @Test
    fun sameNoteRetriggerChokesInsteadOfStacking() {
        // One chug row, same note every 16th with a long gate:
        // without choke ~16 full voices stack; with choke the
        // old ones fade in ~30 ms, so only a few sound at once.
        val channel = Channel(InstrumentId.PALM_MUTE)
        channel.shape.distortion = 0.8f
        for (step in 0 until 64) {
            channel.notes.add(NoteEvent(step.toDouble(), 16.0, 40, 0.95f))
        }
        val project = Project(
            name = "Chug", bpm = 180.0,
            patterns = mutableListOf(Pattern("Chug", 64, mutableListOf(channel)))
        )
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.seekStep(0.0)
        var maxVoices = 0
        var all = FloatArray(0)
        repeat(300) {
            all += session.renderBlock(1024)
            maxVoices = maxOf(maxVoices, session.activeVoiceCount)
        }
        println("chug max simultaneous voices: $maxVoices")
        assertTrue("chugs stacked to $maxVoices voices", maxVoices <= 6)
        assertCleanAudible("chug", all)
    }

    /**
     * Complex long song (Bunny, Dec 18): a full-length
     * arrangement — 16 sections, 40 rows, held tones bending
     * through sections, two vocal tracks and an imported clip —
     * played start to finish (~3 minutes) must stay bounded and
     * clean the whole way, not just in the first chorus.
     */
    @Test
    fun complexLongSongPlaysStartToFinishBounded() {
        val sectionInstruments = listOf(
            InstrumentId.INDUSTRIAL_KICK, InstrumentId.STEEL_SNARE,
            InstrumentId.HAT, InstrumentId.OPEN_HAT, InstrumentId.CRASH,
            InstrumentId.PALM_MUTE, InstrumentId.POWER_CHORD,
            InstrumentId.DIST_SAW_BASS, InstrumentId.PAD,
            InstrumentId.CHOIR, InstrumentId.HARSH_LEAD,
            InstrumentId.DRONE, InstrumentId.STRINGS,
            InstrumentId.CATHEDRAL_CHOIR, InstrumentId.HK_ROLLING_BASS,
            InstrumentId.FACTORY_BASS
        )
        val patterns = mutableListOf<Pattern>()
        // 16 sections, each 64 steps (4 bars), 40 rows each.
        for (section in 0 until 16) {
            val channels = mutableListOf<Channel>()
            for (row in 0 until 40) {
                val inst = sectionInstruments[(row + section) %
                    sectionInstruments.size]
                val channel = Channel(inst)
                channel.shape.distortion = 0.5f
                channel.reverbSend = 0.3f
                channel.delaySend = 0.2f
                channel.chorusSend = 0.2f
                val baseMidi = 28 + (row % 24)
                when (row % 4) {
                    0 -> for (step in 0 until 64 step 2) {
                        channel.notes.add(
                            NoteEvent(step.toDouble(), 2.0, baseMidi, 0.9f)
                        )
                    }
                    1 -> for (step in 0 until 64 step 4) {
                        channel.notes.add(
                            NoteEvent(step.toDouble(), 4.0, baseMidi + 12, 0.85f)
                        )
                    }
                    2 -> {
                        // Held tone bending through the section.
                        val held = NoteEvent(0.0, 64.0, baseMidi + 24, 0.8f)
                        held.held = true
                        held.heldBendSemitones = if (section % 2 == 0) 7.0 else -5.0
                        channel.notes.add(held)
                    }
                    else -> for (step in 0 until 64 step 8) {
                        channel.notes.add(
                            NoteEvent(step.toDouble(), 8.0, baseMidi + 19, 0.85f)
                        )
                    }
                }
                channels.add(channel)
            }
            patterns.add(Pattern("Section ${section + 1}", 64, channels))
        }
        val project = Project(
            name = "Complex Long Song", bpm = 140.0,
            patterns = patterns,
            blocks = (0 until 16).map { Block(it, it * 4) }.toMutableList()
        )
        // Two vocal tracks with takes across the song + a clip.
        val vocalAudio = mutableMapOf<String, FloatArray>()
        for (trackId in 1..2) {
            project.vocalTracks.add(VocalTrack(trackId, "Vox $trackId"))
            for (take in 0 until 4) {
                val name = "vox$trackId-$take.wav"
                vocalAudio[name] = FloatArray(48000 * 6) { i ->
                    (sin(i * 0.03 + take) * 0.4).toFloat()
                }
                project.vocalClips.add(
                    VocalClip(
                        name, take * 16 + (trackId - 1) * 8,
                        VocalPreset.CLASSIC_HELLEKTRO, 0.9f, trackId = trackId
                    )
                )
            }
        }
        val clipAudio = mapOf(
            "loop.wav" to FloatArray(48000 * 8 * 2) { i ->
                (sin(i * 0.015) * 0.4).toFloat()
            }
        )
        project.audioClips.add(AudioClip("loop.wav", "Loop", 0))
        project.audioClips.add(AudioClip("loop.wav", "Loop 2", 32))

        val json = ProjectIO.save(project)
        // Compact note fields still round-trip exactly.
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
        val undo = mutableListOf<String>()
        repeat(30) {
            undo.add(json)
            ResourceGuards.trimHistory(undo, mutableListOf())
        }
        println(
            "long song: 16 sections, 40 rows, JSON ${json.length} chars, " +
                "undo retained ${undo.sumOf { it.length }} chars " +
                "in ${undo.size} snapshots"
        )
        assertTrue(
            undo.sumOf { it.length } <=
                maxOf(ResourceGuards.MAX_HISTORY_CHARS, json.length * 2)
        )

        val session = RenderSession(project, vocalAudio, clipAudio)
        session.mode = PlayMode.SONG
        session.loopSong = false
        session.seekStep(0.0)
        // 64 bars at 140 bpm ≈ 110 s + tail, in player blocks.
        val totalBlocks = (115.0 * 48000 / 1024).toInt()
        var maxVoices = 0
        var chunk = FloatArray(0)
        var chunks = 0
        for (block in 0 until totalBlocks) {
            chunk += session.renderBlock(1024)
            maxVoices = maxOf(maxVoices, session.activeVoiceCount)
            assertTrue(
                "voices ${session.activeVoiceCount} over cap",
                session.activeVoiceCount <= session.voiceCap
            )
            assertTrue(session.vocalPlaybackCount <= project.vocalClips.size)
            assertTrue(session.clipPlaybackCount <= project.audioClips.size)
            // Every ~10 s: still clean and audible, caches bounded.
            if (block % 469 == 468) {
                chunks++
                assertCleanAudible("long song chunk $chunks", chunk)
                assertTrue(
                    session.processedClipCacheSize <=
                        RenderSession.MAX_CACHE_ENTRIES
                )
                chunk = FloatArray(0)
            }
        }
        println("long song max voices: $maxVoices, chunks checked: $chunks")
        assertTrue("long song never got dense ($maxVoices)", maxVoices >= 20)
        assertTrue(chunks >= 10)
    }
}
