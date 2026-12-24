package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Bunny Dec 19 repeat hunt on 3.27: the six fixed bugs again from
 * new angles, DJ Decks deeper, and several full songs built from
 * scratch with everything going on at once (synth, vocals, chop,
 * match, edit heavily, save/export/undo, then DJ those songs).
 * Engine-level; her A16 finger/ears test is still device proof.
 */
class Repeat327Test {

    private fun voice(seconds: Double = 8.0, base: Double = 330.0): FloatArray =
        FloatArray((SAMPLE_RATE * seconds).toInt()) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val f = base * (1.0 + 0.25 * ((t.toInt() % 4) - 1))
            ((sin(2 * PI * f * t) * 0.45 + sin(2 * PI * f * 2 * t) * 0.18) *
                (0.75 + 0.25 * sin(2 * PI * 2.0 * t))).toFloat()
        }

    private fun clickTrack(bpm: Double, seconds: Double = 8.0): FloatArray {
        val out = FloatArray((SAMPLE_RATE * seconds).toInt() * 2)
        val beatFrames = (SAMPLE_RATE * 60.0 / bpm).toInt()
        var frame = 0
        while (frame < out.size / 2) {
            for (i in 0 until 1200) {
                if (frame + i < out.size / 2) {
                    val v = (sin(2 * PI * 180.0 * i / SAMPLE_RATE) *
                        0.8 * (1.0 - i / 1200.0)).toFloat()
                    out[(frame + i) * 2] = v; out[(frame + i) * 2 + 1] = v
                }
            }
            frame += beatFrames
        }
        return out
    }

    /** Full song from scratch: drums, bass, lead, pad, held tone,
     *  shaped sounds, 2 patterns placed, vocal rows ready. */
    private fun fullSong(name: String, bpm: Double, root: Int): Project {
        fun ch(inst: InstrumentId, notes: List<NoteEvent>,
               tweak: Channel.() -> Unit = {}): Channel {
            val c = Channel.defaultFor(inst); c.notes.addAll(notes); c.tweak(); return c
        }
        val verse = Pattern("Verse", 64, mutableListOf(
            ch(InstrumentId.KICK, (0 until 64 step 4).map { NoteEvent(it.toDouble(), 1.0, 36, 1f) }),
            ch(InstrumentId.SNARE, (4 until 64 step 8).map { NoteEvent(it.toDouble(), 1.0, 38, 0.9f) }),
            ch(InstrumentId.HAT, (0 until 64 step 2).map { NoteEvent(it.toDouble(), 0.5, 42, 0.5f) }),
            ch(InstrumentId.HK_ROLLING_BASS, (0 until 64 step 2).map {
                NoteEvent(it.toDouble(), 2.0, root + if (it % 16 == 12) 3 else 0, 0.9f)
            }) { volume = 0.9f; cutoff = 0.9f; reverbSend = 0.3f; shape.distortion = 0.4f },
            ch(InstrumentId.LEAD, listOf(0, 3, 7, 12, 7, 3, 0, 3).mapIndexed { i, iv ->
                NoteEvent(i * 8.0, 6.0, root + 24 + iv, 0.75f)
            }) { volume = 0.8f; reverbSend = 0.5f; delaySend = 0.35f; shape.glide = 0.3f },
            ch(InstrumentId.PAD, listOf(0, 3, 7).map { NoteEvent(0.0, 64.0, root + 12 + it, 0.55f) }) {
                reverbSend = 0.6f; chorusSend = 0.3f
            },
            ch(InstrumentId.POWER_CHORD, listOf(
                NoteEvent(0.0, 16.0, root + 12, 0.7f),
                NoteEvent(32.0, 16.0, root + 15, 0.7f))) { shape.distortion = 0.6f; drive = 0.7f },
            ch(InstrumentId.HK_DARK_SUPERSAW, listOf(NoteEvent(16.0, 32.0, root + 19, 0.5f).apply {
                heldTone = true; heldBendSemitones = 3.0; heldBendShape = HeldBendShape.GLIDE
            }))
        ))
        val chorus = Pattern("Chorus", 64, mutableListOf(
            ch(InstrumentId.KICK, (0 until 64 step 2).map { NoteEvent(it.toDouble(), 1.0, 36, 1f) }),
            ch(InstrumentId.EBM_BASS, (0 until 64 step 2).map {
                NoteEvent(it.toDouble(), 1.5, root + (it / 16) * 2, 0.9f)
            }) { shape.distortion = 0.5f },
            ch(InstrumentId.HK_AGGRO_LEAD, (0 until 64 step 4).map {
                NoteEvent(it.toDouble(), 3.0, root + 24 + (it / 4 % 4) * 3, 0.7f)
            }) { delaySend = 0.4f }
        ))
        val project = Project(name, bpm)
        project.patterns.clear()
        project.patterns.add(verse); project.patterns.add(chorus)
        project.blocks.add(Block(0, 0)); project.blocks.add(Block(1, 4))
        project.blocks.add(Block(0, 8)); project.blocks.add(Block(1, 12))
        VocalGridRows.ensure(project)
        for (row in project.vocalRows) {
            row.preset = VocalPreset.CLEAN
            row.params = VocalChain.paramsFor(VocalPreset.CLEAN)
            row.volume = 0.9f
        }
        return project
    }

    private fun clipOn(project: Project, row: Int = 0, start: Double = 0.0,
                       dur: Double = 64.0, name: String = "Lead voice",
                       file: String = "lead.wav"): VocalClip {
        val clip = VocalClip(file, 0, VocalPreset.CLEAN, name = name, durationSteps = dur)
        project.vocalClips.add(clip)
        VocalGridRows.moveBlock(project, clip, row, start)
        return clip
    }

    private fun pieces(project: Project, row: Int = 0) =
        VocalGridRows.clipsOnRow(project, project.vocalRows[row])
            .sortedBy { it.startStep(project) }

    private fun assertFiniteAudible(audio: FloatArray, what: String) {
        assertTrue("$what empty", audio.isNotEmpty())
        assertTrue("$what not finite", audio.all { it.isFinite() })
        assertTrue("$what silent peak=${peakOf(audio)}", peakOf(audio) > 0.02f)
    }

    private fun assertInvariants(project: Project) {
        assertTrue(project.vocalClips.size <= VocalClipEdit.MAX_BLOCKS)
        for (clip in project.vocalClips) {
            assertTrue(clip.startStep(project).isFinite() && clip.startStep(project) >= 0.0)
            assertTrue(VocalClipEdit.durationStepsOf(project, clip).isFinite())
            assertTrue(VocalClipEdit.durationStepsOf(project, clip) > 0.0)
            assertTrue(clip.fadeInSec.isFinite() && clip.fadeOutSec.isFinite())
            assertTrue(clip.takeVolume.isFinite())
        }
        for (row in project.vocalRows) {
            assertTrue(row.volume.isFinite() && row.speed.isFinite())
        }
    }

    // ===== 1. 1000-block bound: every edit refuses, nothing moves =====
    @Test
    fun regressionBoundEveryEditRefusesUnchanged() {
        val project = fullSong("Bound", 120.0, 38)
        val clip = clipOn(project, 0, 0.0, 32.0)
        clipOn(project, 0, 32.0, 32.0, "Next")
        val board = VocalClipEdit.copySection(project, clip, 0.0, 8.0).clip!!
        repeat(VocalClipEdit.MAX_BLOCKS - project.vocalClips.size) { i ->
            clipOn(project, 1, (i % 64) * 2.0, 1.0, "Filler $i")
        }
        assertEquals(VocalClipEdit.MAX_BLOCKS, project.vocalClips.size)
        val before = ProjectIO.save(project)
        val refused = listOf(
            VocalClipEdit.splitAt(project, clip, 16.0),
            VocalClipEdit.isolateSection(project, clip, 8.0, 16.0),
            VocalClipEdit.deleteSection(project, 0, 8.0, 16.0, false),
            VocalClipEdit.deleteSection(project, 0, 8.0, 16.0, true),
            VocalClipEdit.cutSection(project, clip, 8.0, 16.0, false),
            VocalClipEdit.pasteInsert(project, board, 0, 8.0),
            VocalClipEdit.pasteOverwrite(project, board, 0, 8.0),
            VocalClipEdit.pasteOverlay(project, board, 0, 8.0)
        )
        for (r in refused) {
            assertFalse("should refuse: ${r.error}", r.ok)
            assertTrue(r.error!!.contains("Nothing changed"))
            assertEquals(before, ProjectIO.save(project))
        }
        // Crossfade adds no blocks: still allowed at the bound.
        assertTrue(VocalClipEdit.crossfadeWithNext(project, clip, 0.25).ok)
        assertEquals(VocalClipEdit.MAX_BLOCKS, project.vocalClips.size)
        println("bound: 8 edits refused unchanged, crossfade ok")
    }

    // ===== 2. NaN / Infinity poisoning from new doors =====
    @Test
    fun regressionNanPoisoningEveryDoor() {
        // Corrupt BPM (hand-edited / damaged file).
        val project = fullSong("Damaged bpm", Double.NaN, 38)
        clipOn(project, 0, 0.0, 34.0)
        assertTrue(VocalClipEdit.secPerStep(project).isFinite())
        val match = VocalMusicMatch.apply(project)
        assertFalse("summary must not say NaN: ${match.summary}",
            match.summary.contains("NaN"))
        assertTrue(match.analysis.bpm.isFinite())
        assertInvariants(project)
        val dj = DjTracks.fromSong(project, mapOf("lead.wav" to voice(4.0)))
        assertTrue("dj bpm ${dj.bpm}", dj.bpm!!.isFinite())
        assertFalse(dj.describe().contains("NaN"))
        // NaN row speed / Infinity duration.
        val p2 = fullSong("NaN speed", 120.0, 38)
        val c2 = clipOn(p2, 0, 0.0, 32.0)
        p2.vocalRows[0].speed = Double.NaN
        assertTrue(VocalClipEdit.speedOf(p2, c2).isFinite())
        c2.durationSteps = Double.POSITIVE_INFINITY
        assertTrue(VocalClipEdit.durationStepsOf(p2, c2).isFinite())
        c2.durationSteps = Double.NaN
        assertTrue(VocalClipEdit.durationStepsOf(p2, c2).isFinite())
        // NaN samples + NaN channel volume still render finite.
        val p3 = fullSong("NaN audio", 120.0, 38)
        clipOn(p3, 0, 0.0, 32.0)
        p3.patterns[0].channels[0].volume = Float.NaN
        val poisoned = voice(4.0).also { for (i in it.indices step 97) it[i] = Float.NaN }
        val render = Engine.renderProject(p3, mapOf("lead.wav" to poisoned))
        assertTrue(render.all { it.isFinite() })
        // DJ: NaN samples cleaned, NaN knobs clamp (again, combined).
        val mixer = DjMixer()
        mixer.deckA.load(DjTracks.fromStereo("nan.wav",
            clickTrack(120.0, 4.0).also { it[10] = Float.NaN; it[11] = Float.POSITIVE_INFINITY },
            DjSourceKind.EXPORT))
        mixer.deckA.play()
        mixer.deckA.tempoPercent = Double.NaN
        mixer.deckA.pitchSemitones = Double.NaN
        mixer.crossfader = Float.POSITIVE_INFINITY
        mixer.masterVolume = Float.NaN
        assertTrue(mixer.renderBlock(8192).all { it.isFinite() })
        assertTrue(mixer.masterVolume.isFinite() && mixer.crossfader.isFinite())
        println("nan: bpm/speed/duration/audio/knobs all finite")
    }

    // ===== 3. Crossfade must not drag (within a bar too) + repeat =====
    @Test
    fun regressionCrossfadeDragWithinBarAndRepeat() {
        // Next take a whole bar later, small fade: used to drag it
        // 18 steps earlier. Must refuse plainly, change nothing.
        val project = fullSong("Xfade", 120.0, 38)
        val clip = clipOn(project, 0, 0.0, 32.0)
        clipOn(project, 0, 48.0, 16.0, "Later")
        val before = ProjectIO.save(project)
        val far = VocalClipEdit.crossfadeWithNext(project, clip, 0.25)
        assertFalse("gap-16 crossfade: ${far.error}", far.ok)
        assertTrue(far.error!!.contains("Nothing changed"))
        assertEquals(before, ProjectIO.save(project))
        // Small gap, tiny fade: still a drag, still refuse.
        val p2 = fullSong("Xfade2", 120.0, 38)
        val a2 = clipOn(p2, 0, 0.0, 32.0)
        clipOn(p2, 0, 36.0, 16.0, "Gap4")
        assertFalse(VocalClipEdit.crossfadeWithNext(p2, a2, 0.25).ok)
        // Adjacent: works, and doing it again is a no-move repeat,
        // not "no next part" and not dragging a third part in.
        val p3 = fullSong("Xfade3", 120.0, 38)
        val a3 = clipOn(p3, 0, 0.0, 32.0)
        val b3 = clipOn(p3, 0, 32.0, 32.0, "Next")
        clipOn(p3, 0, 64.0, 32.0, "Third")
        assertTrue(VocalClipEdit.crossfadeWithNext(p3, a3, 0.25).ok)
        val overlappedAt = b3.startStep(p3)
        assertEquals(30.0, overlappedAt, 0.01)
        val again = VocalClipEdit.crossfadeWithNext(p3, a3, 0.25)
        assertTrue("repeat crossfade: ${again.error}", again.ok)
        assertEquals(overlappedAt, b3.startStep(p3), 0.01)
        assertEquals(64.0, pieces(p3)[2].startStep(p3), 0.01)
        // Fade longer than the piece clamps to the piece.
        val p4 = fullSong("Xfade4", 120.0, 38)
        val a4 = clipOn(p4, 0, 0.0, 4.0) // 0.5 s piece
        clipOn(p4, 0, 4.0, 32.0, "Next")
        assertTrue(VocalClipEdit.crossfadeWithNext(p4, a4, 2.0).ok)
        assertTrue("fadeOut ${a4.fadeOutSec}", a4.fadeOutSec <= 0.51)
        println("crossfade: drag refused, repeat idempotent, fade clamped")
    }

    // ===== 4. Match preserves deliberate chops/offsets, idempotent =====
    @Test
    fun regressionMatchDeliberateOffsetsAndRepeat() {
        val project = fullSong("Match offsets", 128.0, 41)
        // Deliberate fractional placement + crossfade overlap +
        // separate fractional later take.
        val a = clipOn(project, 0, 2.5, 32.0)
        val b = clipOn(project, 0, 34.5, 32.0, "Next")
        assertTrue(VocalClipEdit.crossfadeWithNext(project, a, 0.25).ok)
        val overlapAt = b.startStep(project)
        // 98.5 is deliberately off the beat (an isolated block
        // within 1 step of a beat snaps by design — that is the
        // match doing its job, and Undo takes it back).
        clipOn(project, 0, 98.5, 16.0, "Later fractional")
        clipOn(project, 1, 0.0, 34.0, "Harmony", "harmony.wav")
        VocalMusicMatch.apply(project)
        val row0 = pieces(project, 0)
        assertEquals(2.5, row0[0].startStep(project), 0.01)
        assertEquals(overlapAt, row0[1].startStep(project), 0.01)
        assertEquals(98.5, row0[2].startStep(project), 0.01)
        // Harmony row tempo-fitted 34 -> 32, speed moved.
        assertTrue(project.vocalRows[1].speed != 1.0)
        assertEquals(32.0, pieces(project, 1)[0].durationSteps, 0.05)
        // Second match: places and speeds do not drift again.
        val startsBefore = project.vocalClips.map { it.startStep(project) }
        val speedsBefore = project.vocalRows.map { it.speed }
        VocalMusicMatch.apply(project)
        assertEquals(startsBefore, project.vocalClips.map { it.startStep(project) })
        assertEquals(speedsBefore, project.vocalRows.map { it.speed })
        assertInvariants(project)
        // No vocals / empty music: plain no-change.
        val empty = fullSong("Empty", 120.0, 38)
        assertFalse(VocalMusicMatch.apply(empty).changed)
        val noMusic = Project("No music", 120.0)
        VocalGridRows.ensure(noMusic)
        clipOn(noMusic, 0, 0.0, 32.0)
        val r = VocalMusicMatch.apply(noMusic)
        assertTrue(r.summary.isNotBlank())
        assertInvariants(noMusic)
        println("match: offsets kept, repeat stable, empty plain")
    }

    // ===== 5. Bake + seek respect row speed (0.5 and tempo-fitted) =====
    @Test
    fun regressionBakeSeekSpeeds() {
        val project = fullSong("Bake slow", 120.0, 38)
        project.vocalRows[0].speed = 0.5
        val clip = clipOn(project, 0, 16.0, 16.0)
        val baked = VocalStacks.placeBakedTake(project, clip, "baked.wav", 2.0)
        // 2 s audio = 16 steps at speed 1; at row speed 0.5 it
        // occupies 32 grid steps.
        assertEquals(32.0, baked.durationSteps, 0.01)
        assertEquals(16.0, baked.startStep(project), 0.001)
        // Seek at speed 0.5: singing first 2 s of 4 s recording.
        // 32-step block: step 24 = grid 3 s = raw 1.5 s (singing);
        // step 8 = raw 0.5 s (singing); a speed-blind seek at
        // step 24 would land raw 3 s (silence).
        val seekProject = fullSong("Seek slow", 120.0, 38)
        seekProject.patterns.forEach { p -> p.channels.forEach { it.notes.clear() } }
        seekProject.vocalRows[0].speed = 0.5
        clipOn(seekProject, 0, 0.0, 32.0, "Seek", "seek.wav")
        val half = FloatArray(SAMPLE_RATE * 4) { i ->
            if (i < SAMPLE_RATE * 2) (sin(2 * PI * 330.0 * i / SAMPLE_RATE) * 0.6).toFloat() else 0f
        }
        fun seekPeak(step: Double): Float {
            val s = RenderSession(seekProject, mapOf("seek.wav" to half))
            s.mode = PlayMode.SONG; s.muteInstruments = true; s.seekStep(step)
            var peak = 0f
            repeat(12) { peak = maxOf(peak, peakOf(s.renderBlock(4096))) }
            return peak
        }
        assertTrue("seek 24 sings at speed 0.5", seekPeak(24.0) > 0.05f)
        // Tempo-fit then seek: 34-step take fitted to 32 (speed
        // 1.0625); seek near the end must hear the silent half.
        val fit = fullSong("Seek fit", 120.0, 38)
        fit.patterns.forEach { p -> p.channels.forEach { it.notes.clear() } }
        clipOn(fit, 0, 0.0, 34.0, "Fit", "seek.wav")
        VocalMusicMatch.apply(fit)
        assertEquals(1.0625, fit.vocalRows[0].speed, 0.001)
        val s2 = RenderSession(fit, mapOf("seek.wav" to half))
        s2.mode = PlayMode.SONG; s2.muteInstruments = true; s2.seekStep(28.0)
        var peak2 = 0f
        repeat(12) { peak2 = maxOf(peak2, peakOf(s2.renderBlock(4096))) }
        assertTrue("seek 28 after fit is silent half peak=$peak2", peak2 < 0.02f)
        println("bake/seek: speed 0.5 and tempo-fit both right")
    }

    // ===== 6. DJ: every kind on both decks, swap/eject/reload =====
    @Test
    fun djEveryKindBothDecksSwapEjectReload() {
        val songA = fullSong("Song A", 128.0, 38)
        clipOn(songA, 0, 0.0, 64.0)
        val audio = mapOf("lead.wav" to voice(8.0))
        val kinds = listOf(
            DjTracks.fromSong(songA, audio),
            DjTracks.fromSong(ProjectIO.load(ProjectIO.save(songA)), audio,
                kind = DjSourceKind.SAVED_SONG),
            DjTracks.fromVocal("take.wav", voice(4.0)),
            DjTracks.fromWavBytes("export.wav", WavIO.write(clickTrack(120.0)),
                DjSourceKind.EXPORT),
            DjTracks.fromStereo("sample.wav", clickTrack(140.0, 4.0), DjSourceKind.SAMPLE),
            DjTracks.fromStereo("loop.wav", clickTrack(100.0, 4.0), DjSourceKind.CLIP),
            DjTracks.fromStereo("recent.wav", clickTrack(128.0, 4.0), DjSourceKind.RECENT),
            DjTracks.fromPart(songA,
                DjTracks.partItems(songA).first {
                    it.part?.kind == DjPartKind.GRID_ROW }.part!!,
                audio)
        )
        assertEquals(DjSourceKind.values().toSet(), kinds.map { it.kind }.toSet())
        val mixer = DjMixer()
        for (track in kinds) {
            mixer.deckA.load(track); mixer.deckB.load(track)
            assertTrue(mixer.deckA.play()); assertTrue(mixer.deckB.play())
            mixer.crossfader = 0f
            assertFiniteAudible(mixer.renderBlock(8192), "both ${track.kind}")
        }
        // Swap while playing: new load pauses at 0, other keeps going.
        mixer.deckA.load(kinds[3]); mixer.deckB.load(kinds[0])
        mixer.deckA.play(); mixer.deckB.play()
        mixer.renderBlock(8192)
        val bPos = mixer.deckB.positionFrames
        mixer.deckA.load(kinds[2])
        assertFalse(mixer.deckA.playing)
        assertEquals(0.0, mixer.deckA.positionFrames, 0.0)
        mixer.renderBlock(4096)
        assertTrue(mixer.deckB.positionFrames > bPos)
        // Eject: silent, play refuses; reload works.
        mixer.deckA.eject()
        assertFalse(mixer.deckA.play())
        mixer.crossfader = -1f
        mixer.renderBlock(4096) // gain ramp settles (no click)
        assertTrue(mixer.renderBlock(4096).all { abs(it) < 0.001f })
        mixer.deckA.load(kinds[4]); assertTrue(mixer.deckA.play())
        assertFiniteAudible(mixer.renderBlock(8192), "reload after eject")
        // Loop does not carry onto the next track she loads.
        mixer.deckA.loop = true
        mixer.deckA.load(kinds[5])
        assertFalse("loop carried to new track", mixer.deckA.loop)
        println("dj kinds: all 7 kinds both decks, swap/eject/reload ok")
    }

    // ===== 7. DJ edges: messages, sync far, cue end, scratch ends =====
    @Test
    fun djEdgesMessagesSyncCueScratch() {
        // Empty track: plain words, not "longer than 8 minutes".
        try {
            DjTracks.fromVocal("empty.wav", FloatArray(0))
            fail("empty vocal should refuse")
        } catch (e: IllegalArgumentException) {
            assertFalse(e.message!!, e.message!!.contains("longer than"))
            assertTrue(e.message!!.contains("Nothing changed"))
        }
        // Too long: plain words.
        try {
            DjTracks.fromStereo("long.wav",
                FloatArray((DjTracks.MAX_FRAMES + 1) * 2), DjSourceKind.EXPORT)
            fail("too-long should refuse")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("longer than"))
        }
        // BPM estimate: silence none; 90 and 174 found near.
        assertNull(DjTracks.estimateBpm(FloatArray(SAMPLE_RATE * 8 * 2)))
        for (bpm in listOf(80.0, 90.0, 120.0, 174.0)) {
            val est = DjTracks.estimateBpm(clickTrack(bpm))
            assertNotNull("$bpm estimate", est)
            assertEquals(bpm, est!!.first, 7.0)
        }
        // Sync far apart (known song BPMs): clamps at +50, says
        // so plainly. (A uniform click file near 170 can read
        // as half-time — that is why file BPM is labelled an
        // estimate; song BPM is known exactly.)
        val mixer = DjMixer()
        mixer.deckA.load(DjTracks.fromSong(fullSong("Slow", 80.0, 38)))
        mixer.deckB.load(DjTracks.fromSong(fullSong("Fast", 170.0, 38)))
        val words = mixer.deckA.syncTo(mixer.deckB)
        assertEquals(50.0, mixer.deckA.tempoPercent, 0.01)
        assertTrue(words, words.contains("too far"))
        // Sync to self: no move.
        assertTrue(mixer.deckB.syncTo(mixer.deckB).contains("synced"))
        assertEquals(0.0, mixer.deckB.tempoPercent, 0.0)
        // Cue at the very end, play restarts from cue; scratch
        // past both ends clamps and comes back.
        val deck = DjDeck("Deck A")
        deck.load(DjTracks.fromStereo("short.wav", clickTrack(120.0, 2.0),
            DjSourceKind.CLIP))
        deck.seekFraction(1.0); deck.setCueHere()
        assertTrue(deck.play())
        deck.renderInto(FloatArray(8192), 4096, 1f)
        deck.seekSeconds(1.0)
        deck.scratchVelocity = -8.0
        deck.renderInto(FloatArray(16384), 8192, 1f)
        assertEquals(0.0, deck.positionFrames, 0.0)
        deck.scratchVelocity = 8.0
        deck.renderInto(FloatArray(32768), 16384, 1f)
        assertTrue(deck.positionFrames <= deck.track!!.frames - 1)
        deck.scratchVelocity = null
        // Master 0: silent but decks still advance.
        val m2 = DjMixer()
        m2.deckA.load(DjTracks.fromStereo("x.wav", clickTrack(120.0, 4.0),
            DjSourceKind.SAMPLE))
        m2.deckA.play(); m2.masterVolume = 0f; m2.crossfader = -1f
        val silent = m2.renderBlock(8192)
        assertTrue(DjMixer.rms(silent) < 0.001)
        assertTrue(m2.deckA.positionFrames > 0)
        // Crossfader equal power.
        for (x in listOf(-1f, -0.5f, 0f, 0.5f, 1f)) {
            m2.crossfader = x
            val (ga, gb) = m2.crossfadeGains()
            assertEquals(1.0, (ga * ga + gb * gb).toDouble(), 0.01)
        }
        println("dj edges: messages/sync/cue/scratch/master/crossfade ok")
    }

    // ===== 8. Exit DJ stops decks (UI wiring pinned) + isolation =====
    @Test
    fun djExitStopsDecksAndSongByteIdentical() {
        // The exit path lives in MainActivity.showTab: leaving the
        // DJ tab must stop both decks, or they keep playing over
        // the DAW with no visible stop. Pin the wiring in source.
        val candidates = listOf(
            File("src/main/java/com/bunny/cryptwave/MainActivity.kt"),
            File("app/src/main/java/com/bunny/cryptwave/MainActivity.kt"))
        val source = candidates.firstOrNull { it.exists() }?.readText()
        assertNotNull("MainActivity source not found", source)
        assertTrue("leaving DJ tab must stopBoth",
            source!!.contains("currentTab == Tab.DJ && tab != Tab.DJ") &&
                source.contains("djMixer.stopBoth()"))
        // Engine isolation, heavy DJ then exit: song byte-identical.
        val project = fullSong("Isolation", 140.0, 41)
        val lead = clipOn(project, 0, 0.0, 64.0)
        assertTrue(VocalClipEdit.splitAt(project, lead, 32.0).ok)
        val audio = mapOf("lead.wav" to voice(8.0))
        val savedBefore = ProjectIO.save(project)
        val dawBefore = Engine.renderProject(project, audio)
        val mixer = DjMixer()
        mixer.deckA.load(DjTracks.fromSong(project, audio))
        mixer.deckB.load(DjTracks.fromVocal("take.wav", voice(6.0)))
        mixer.deckA.play(); mixer.deckB.play()
        repeat(20) { i ->
            mixer.crossfader = -1f + i * 0.1f
            mixer.deckB.scratchVelocity = if (i % 3 == 0) -3.0 else null
            mixer.deckA.tempoPercent = i.toDouble()
            mixer.renderBlock(4096)
        }
        mixer.stopBoth()
        assertFalse(mixer.anyPlaying)
        assertEquals(savedBefore, ProjectIO.save(project))
        val dawAfter = Engine.renderProject(ProjectIO.load(savedBefore), audio)
        assertEquals(dawBefore.size, dawAfter.size)
        assertEquals(rmsOf(dawBefore), rmsOf(dawAfter), 0.0001)
        assertFiniteAudible(WavIO.readFull(WavIO.write(dawAfter)).samples, "export after dj")
        assertTrue(MidiExport.exportSong(project).size > 100)
        println("dj exit/isolation: stopBoth wired, song identical")
    }

    // ===== 9. Several full songs, everything at once, then DJ them =====
    @Test
    fun severalFullSongsEverythingThenDj() {
        val songs = listOf(
            Triple("Dark Verse", 120.0, 38),
            Triple("Fast Aggro", 150.0, 41),
            Triple("Slow Doom", 90.0, 36)
        )
        val djTracks = mutableListOf<DjTrack>()
        for ((name, bpm, root) in songs) {
            val project = fullSong(name, bpm, root)
            val audio = mapOf("lead.wav" to voice(10.0, 220.0 + root * 4),
                "harmony.wav" to voice(10.0, 330.0))
            val undo = mutableListOf<String>()
            fun snap() { undo.add(ProjectIO.save(project)) }
            // Vocals in on two rows, chop, copy/paste all ways.
            snap()
            val lead = clipOn(project, 0, 0.0, 64.0)
            clipOn(project, 1, 16.0, 48.0, "Harmony", "harmony.wav")
            assertTrue(VocalClipEdit.splitAt(project, lead, 32.0).ok)
            val board = VocalClipEdit.copySection(project, lead, 0.0, 16.0).clip!!
            assertTrue(VocalClipEdit.pasteOverlay(project, board, 2, 64.0).ok)
            assertTrue(VocalClipEdit.pasteInsert(project, board, 1, 64.0).ok)
            assertTrue(VocalClipEdit.pasteOverwrite(project, board, 2, 96.0).ok)
            // Edit just a small part: pitcher + volume + fades.
            val piece = VocalClipEdit.isolateSection(project, pieces(project)[0], 8.0, 16.0).clip!!
            VocalClipEdit.setPiecePitch(project, piece, 5.0)
            VocalClipEdit.nudgePieceFormant(project, piece, 2.0)
            VocalClipEdit.setPieceDistortion(project, piece, 0.4f)
            VocalClipEdit.setPieceVolume(piece, 1.1f)
            VocalClipEdit.setFades(project, piece, 0.1, 0.2)
            // Layers + bake a piece.
            val layered = pieces(project, 1)[0]
            VocalStacks.addLayer(layered, VocalPreset.VOICE_PITCHER_FEMININE,
                VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE), "Fem")
            val bakedAudio = VocalStacks.bakeStack(voice(2.0), layered.effectStack, bpm)
            assertFiniteAudible(bakedAudio, "$name bake")
            // Crossfade, match, edit music, match again.
            VocalClipEdit.crossfadeWithNext(project, pieces(project)[0], 0.25)
            snap()
            val match = VocalMusicMatch.apply(project)
            assertTrue(match.summary.isNotBlank())
            project.patterns[0].channels[3].volume = 0.7f
            project.patterns[1].channels[1].shape.distortion = 0.8f
            project.bpm = bpm + 4
            VocalMusicMatch.apply(project)
            project.bpm = bpm
            assertInvariants(project)
            // Play song + pattern + loop region blocks.
            for (mode in PlayMode.values()) {
                val s = RenderSession(project, audio)
                s.mode = mode; s.seekStep(0.0)
                var peak = 0f
                repeat(60) {
                    val block = s.renderBlock(4096)
                    assertTrue(block.all { it.isFinite() })
                    peak = maxOf(peak, peakOf(block))
                }
                assertTrue("$name $mode peak=$peak", peak > 0.02f)
            }
            // Export WAV + MIDI, save/load round-trip.
            val render = Engine.renderProject(project, audio)
            assertFiniteAudible(render, "$name render")
            assertFiniteAudible(WavIO.readFull(WavIO.write(render)).samples, "$name wav")
            assertTrue(MidiExport.exportSong(project).size > 100)
            val saved = ProjectIO.save(project)
            assertEquals(saved, ProjectIO.save(ProjectIO.load(saved)))
            // Undo twice (snapshot restore), redo by reloading.
            val restored = ProjectIO.load(undo[0])
            assertEquals(undo[0], ProjectIO.save(restored))
            assertEquals(saved, ProjectIO.save(ProjectIO.load(saved)))
            // This song onto a deck for the DJ round below.
            djTracks.add(DjTracks.fromSong(project, audio))
            println("full song $name bpm=$bpm clips=${project.vocalClips.size} ok")
        }
        // DJ the three songs against each other: both playing,
        // crossfade, cue, scratch, sync, loop, EQ/filter/pitch.
        val mixer = DjMixer()
        mixer.deckA.load(djTracks[0]); mixer.deckB.load(djTracks[1])
        mixer.deckA.play(); mixer.deckB.play()
        for (x in listOf(-1f, -0.5f, 0f, 0.5f, 1f, 0f)) {
            mixer.crossfader = x
            assertFiniteAudible(mixer.renderBlock(8192), "dj songs x=$x")
        }
        val syncWords = mixer.deckB.syncTo(mixer.deckA)
        assertTrue(syncWords, syncWords.contains("synced") || syncWords.contains("too far"))
        mixer.deckA.seekSeconds(2.0); mixer.deckA.setCueHere()
        mixer.deckA.seekSeconds(6.0)
        assertTrue(mixer.deckA.cueButton()); assertFalse(mixer.deckA.playing)
        assertTrue(mixer.deckA.cueButton()); assertTrue(mixer.deckA.playing)
        mixer.deckB.scratchVelocity = -2.0
        assertTrue(mixer.renderBlock(8192).all { it.isFinite() })
        mixer.deckB.scratchVelocity = 2.0
        assertTrue(mixer.renderBlock(8192).all { it.isFinite() })
        mixer.deckB.scratchVelocity = null
        mixer.deckA.eqLowDb = -12f; mixer.deckA.filter = -0.6f
        mixer.deckB.pitchSemitones = -3.0; mixer.deckB.loop = true
        assertFiniteAudible(mixer.renderBlock(16384), "dj shaped songs")
        mixer.deckA.load(djTracks[2]); mixer.deckA.play()
        mixer.crossfader = -1f
        assertFiniteAudible(mixer.renderBlock(8192), "dj slow doom")
        mixer.stopBoth(); assertFalse(mixer.anyPlaying)
        println("dj three full songs: crossfade/cue/scratch/sync ok")
    }

    // ===== 10. Combined fuzz: edits + match + DJ knobs, new seed =====
    @Test
    fun combinedFuzzEditsMatchDj() {
        val project = fullSong("Fuzz", 140.0, 38)
        clipOn(project, 0, 0.0, 64.0)
        clipOn(project, 1, 16.0, 48.0, "Harmony", "harmony.wav")
        val audio = mapOf("lead.wav" to voice(8.0), "harmony.wav" to voice(8.0, 440.0))
        val mixer = DjMixer()
        mixer.deckA.load(DjTracks.fromSong(project, audio))
        mixer.deckB.load(DjTracks.fromVocal("take.wav", voice(6.0)))
        mixer.deckA.play(); mixer.deckB.play()
        val random = Random(32719)
        var board: VocalClip? = null
        var okOps = 0
        repeat(400) { i ->
            val row = random.nextInt(3)
            val rowPieces = pieces(project, row)
            if (rowPieces.isNotEmpty()) {
                val clip = rowPieces[random.nextInt(rowPieces.size)]
                val start = clip.startStep(project)
                val len = VocalClipEdit.durationStepsOf(project, clip)
                val result = when (random.nextInt(9)) {
                    0 -> VocalClipEdit.splitAt(project, clip, start + len / 2)
                    1 -> VocalClipEdit.copySection(project, clip, start, start + len / 2)
                        .also { if (it.ok) board = it.clip }
                    2 -> VocalClipEdit.pasteInsert(project, board, row,
                        random.nextInt(0, 112).toDouble())
                    3 -> VocalClipEdit.pasteOverwrite(project, board, row,
                        random.nextInt(0, 112).toDouble())
                    4 -> VocalClipEdit.pasteOverlay(project, board, row,
                        random.nextInt(0, 112).toDouble())
                    5 -> VocalClipEdit.deleteSection(project, row,
                        start, start + len / 2, random.nextBoolean())
                    6 -> VocalClipEdit.crossfadeWithNext(project, clip, 0.2)
                    7 -> VocalClipEdit.isolateSection(project, clip,
                        start + len * 0.25, start + len * 0.75)
                    else -> VocalClipEdit.cropToSection(project, clip,
                        start, start + len * 0.75)
                }
                if (result.ok) okOps++
            }
            // DJ knobs fuzzed alongside, incl. non-finite values.
            mixer.crossfader = (random.nextFloat() * 2.4f - 1.2f)
            mixer.deckA.tempoPercent = random.nextDouble(-80.0, 80.0)
            mixer.deckB.pitchSemitones = random.nextDouble(-20.0, 20.0)
            mixer.deckA.filter = random.nextFloat() * 2.4f - 1.2f
            mixer.deckB.eqLowDb = random.nextFloat() * 60f - 40f
            if (i % 37 == 0) mixer.deckA.tempoPercent = Double.NaN
            if (i % 53 == 0) mixer.deckB.scratchVelocity =
                random.nextDouble(-10.0, 10.0)
            if (i % 53 == 26) mixer.deckB.scratchVelocity = null
            assertTrue(mixer.renderBlock(2048).all { it.isFinite() })
            if (project.vocalClips.size > 260) {
                VocalClipEdit.deleteSection(project, random.nextInt(3), 0.0, 64.0, true)
            }
            if (i % 100 == 99) {
                VocalMusicMatch.apply(project)
                val loaded = ProjectIO.load(ProjectIO.save(project))
                assertEquals(project.vocalClips.size, loaded.vocalClips.size)
                assertFiniteAudible(Engine.renderVocalStem(loaded, audio), "fuzz stem $i")
            }
            assertInvariants(project)
        }
        println("combined fuzz okOps=$okOps/400 clips=${project.vocalClips.size}")
        assertTrue("most ops land: $okOps", okOps > 200)
        mixer.stopBoth()
    }
}
