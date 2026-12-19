package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

/**
 * 3.25 Vocal Music Match: one button syncs/tunes/tones the vocal
 * to the music (beat snap, Pitch Fix to the song key, EQ/reverb/
 * level from the music channels), as a non-destructive layer on
 * top. Everything stays adjustable after, Undo puts it back, the
 * original recording is never changed, old songs load unchanged.
 */
class VocalMusicMatchTest {

    /** D minor music: bass on D, pad D-F-A, lead in D minor. */
    private fun dMinorProject(): Project {
        val project = Project(name = "Match test", bpm = 140.0)
        val pattern = project.patterns[0]
        val bass = pattern.channel(InstrumentId.BASS)
        bass.cutoff = 0.4f; bass.reverbSend = 0.0f
        bass.delaySend = 0.0f; bass.chorusSend = 0.0f; bass.volume = 0.9f
        for (step in 0 until 16 step 2) {
            bass.notes.add(NoteEvent(step.toDouble(), 1.0, 38)) // D2
        }
        val pad = pattern.channel(InstrumentId.PAD)
        pad.cutoff = 0.35f; pad.shape.tone = -0.4f
        pad.reverbSend = 0.5f; pad.delaySend = 0.1f
        pad.chorusSend = 0.4f; pad.volume = 0.55f
        pad.notes.add(NoteEvent(0.0, 16.0, 50)) // D3
        pad.notes.add(NoteEvent(0.0, 16.0, 53)) // F3
        pad.notes.add(NoteEvent(0.0, 16.0, 57)) // A3
        val lead = pattern.channel(InstrumentId.LEAD)
        lead.cutoff = 0.5f; lead.reverbSend = 0.25f
        lead.delaySend = 0.3f; lead.chorusSend = 0.25f; lead.volume = 0.62f
        // D F G A C D (all D minor)
        val melody = listOf(62, 65, 67, 69, 72, 74)
        for ((i, midi) in melody.withIndex()) {
            lead.notes.add(NoteEvent(i * 2.0, 2.0, midi))
        }
        val kick = pattern.channel(InstrumentId.KICK)
        for (step in 0 until 16 step 4) {
            kick.notes.add(NoteEvent(step.toDouble(), 1.0, 36))
        }
        return project
    }

    private fun addTrackAndClip(
        project: Project,
        startBar: Int = 1,
        startStepOffset: Double = 1.3,
        durationSteps: Double = 33.6
    ): Pair<VocalTrack, VocalClip> {
        val track = VocalTrack(
            id = 1, name = "Vocal 1", volume = 0.4f,
            preset = VocalPreset.CLASSIC_HELLEKTRO,
            params = VocalChain.paramsFor(VocalPreset.CLASSIC_HELLEKTRO),
            offsetMs = 85.0, speed = 1.0
        )
        project.vocalTracks.add(track)
        val clip = VocalClip(
            fileName = "take1.wav", startBar = startBar,
            preset = VocalPreset.CLASSIC_HELLEKTRO,
            volume = 0.9f, trackId = 1,
            startStepOffset = startStepOffset,
            durationSteps = durationSteps,
            trimStartSec = 0.25, trimEndSec = 7.5
        )
        project.vocalClips.add(clip)
        return track to clip
    }

    @Test fun detectsSongKeyFromMusicNotes() {
        val profile = VocalMusicMatch.analyzeMusic(dMinorProject())
        assertEquals(2, profile.keyRoot) // D
        assertTrue(profile.minor)
        assertEquals("D minor", profile.keyName())
        assertTrue(profile.melodicNotes > 10)
        // C major music reads as C major.
        val project = Project()
        val lead = project.patterns[0].channel(InstrumentId.LEAD)
        val bass = project.patterns[0].channel(InstrumentId.BASS)
        for ((i, midi) in listOf(60, 64, 67, 72, 69, 65).withIndex()) {
            lead.notes.add(NoteEvent(i * 2.0, 2.0, midi))
        }
        for (step in 0 until 16 step 4) {
            bass.notes.add(NoteEvent(step.toDouble(), 2.0, 36)) // C2
        }
        val major = VocalMusicMatch.analyzeMusic(project)
        assertEquals(0, major.keyRoot)
        assertFalse(major.minor)
        // No music: fallback key kept, nothing crashes.
        val empty = VocalMusicMatch.analyzeMusic(
            Project(), fallbackRoot = 9, fallbackMinor = true)
        assertEquals(9, empty.keyRoot)
        assertTrue(empty.minor)
        assertEquals(0, empty.melodicNotes)
    }

    @Test fun matchAlignsBlockToBeatAndFitsTempo() {
        val project = dMinorProject()
        val (track, clip) = addTrackAndClip(project)
        val result = VocalMusicMatch.apply(
            project, track, track.preset, track.params)
        assertTrue(result.applied)
        // Bar 2 (index 1) + 1.3 steps = step 17.3 -> nearest beat
        // is step 16, exactly on bar 2: snapped to the beat.
        assertEquals(1, clip.startBar)
        assertEquals(0.0, clip.startStepOffset, 0.001)
        assertEquals(0.0, clip.startStep(16) % 4.0, 0.001)
        assertEquals(1, result.clipsMoved)
        // Timing nudge back to exactly on the bar.
        assertEquals(0.0, track.offsetMs, 0.001)
        // 33.6 steps is close to 2 bars (32): speed nudged up so
        // the block lands on whole bars, pitch kept by speed.
        assertEquals(1.05, track.speed, 0.001)
        assertEquals(32.0, clip.durationSteps, 0.001)
        // Snap helper: beats in 4/4, 3/4 and 6/8.
        assertEquals(0.0, VocalMusicMatch.snapStepToBeat(1.4, 16), 0.001)
        assertEquals(4.0, VocalMusicMatch.snapStepToBeat(2.6, 16), 0.001)
        assertEquals(3.0, VocalMusicMatch.snapStepToBeat(2.2, 12), 0.001)
        assertEquals(6.0, VocalMusicMatch.snapStepToBeat(4.4, 24), 0.001)
        assertEquals(0.0, VocalMusicMatch.snapStepToBeat(-3.0, 16), 0.001)
    }

    @Test fun matchSetsPitchFixToSongKeyAndToneToMusic() {
        val project = dMinorProject()
        val (track, _) = addTrackAndClip(project)
        val result = VocalMusicMatch.apply(
            project, track, track.preset, track.params)
        assertTrue(result.applied)
        val params = result.params!!
        assertEquals(2, params.correctionKey) // D
        assertTrue(params.correctionMinor)
        assertTrue(params.correctionStrength > 0.5f)
        assertTrue(params.correctionKeepFormant)
        // Dark music (low cutoff, dark pad) -> darker vocal tone.
        assertTrue("toneEq ${params.toneEq}", params.toneEq < 0f)
        // Music has real reverb/delay/chorus -> vocal gets some.
        assertTrue(params.reverbAmount > 0.1f)
        assertTrue(params.delayAmount > 0f)
        assertTrue(params.chorusAmount > 0f)
        assertTrue(params.normalize)
        // Level moved up toward the music (was 0.4, music ~0.7).
        assertTrue(track.volume > 0.55f)
        assertTrue(track.volume <= 1.0f)
        // Bright, dry music -> brighter, drier match.
        val bright = Project()
        val lead = bright.patterns[0].channel(InstrumentId.LEAD)
        lead.cutoff = 0.95f; lead.shape.tone = 0.6f
        lead.eqHigh = 0.6f; lead.eqLow = -0.2f
        lead.reverbSend = 0.0f; lead.delaySend = 0.0f
        lead.chorusSend = 0.0f; lead.volume = 0.8f
        lead.notes.add(NoteEvent(0.0, 8.0, 69))
        val brightParams = VocalMusicMatch.matchedParams(
            VocalMusicMatch.analyzeMusic(bright))
        assertTrue(brightParams.toneEq > 0.3f)
        assertTrue(brightParams.reverbAmount < params.reverbAmount)
    }

    @Test fun matchIsLayerOnTopOriginalKeptAndAdjustableAfter() {
        val project = dMinorProject()
        val (track, clip) = addTrackAndClip(project)
        val result = VocalMusicMatch.apply(
            project, track, track.preset, track.params)
        assertTrue(result.applied)
        // Old sound kept as Layer 1, match on top as Layer 2.
        assertEquals(2, track.effectStack.size)
        assertEquals(
            VocalPreset.CLASSIC_HELLEKTRO, track.effectStack[0].preset)
        assertEquals("Vocal Music Match", track.effectStack[1].name)
        // Original recording untouched.
        assertEquals("take1.wav", clip.fileName)
        assertEquals(0.25, clip.trimStartSec, 0.001)
        assertEquals(7.5, clip.trimEndSec, 0.001)
        // Every knob still adjustable after: move the match layer's
        // sliders and the block, exactly like any other setting.
        val layer = track.effectStack[1]
        layer.params.correctionStrength = 0.2f
        layer.params.toneEq = 0.5f
        layer.params.reverbAmount = 0.9f
        layer.params.pitchShift = 3.0
        track.volume = 0.3f
        track.speed = 0.95
        clip.startStepOffset = 7.0
        assertEquals(0.2f, layer.params.correctionStrength, 0.001f)
        assertEquals(0.5f, layer.params.toneEq, 0.001f)
        // Bypass/remove the match layer: old sound is back.
        VocalStack.setBypass(track.effectStack, 1, true)
        assertEquals(1, VocalStack.active(track.effectStack).size)
        VocalStack.removeLayer(track.effectStack, 1)
        assertEquals(1, track.effectStack.size)
        assertEquals(
            VocalPreset.CLASSIC_HELLEKTRO, track.effectStack[0].preset)
    }

    @Test fun matchWithExistingLayersAddsOnTopOnly() {
        val project = dMinorProject()
        val (track, _) = addTrackAndClip(project)
        VocalStack.addLayer(
            track.effectStack, "Scream",
            VocalPreset.HELLEKTRO_SCREAM,
            VocalChain.paramsFor(VocalPreset.HELLEKTRO_SCREAM))
        val result = VocalMusicMatch.apply(
            project, track, VocalPreset.HELLEKTRO_SCREAM,
            VocalChain.paramsFor(VocalPreset.HELLEKTRO_SCREAM))
        assertTrue(result.applied)
        assertEquals(2, track.effectStack.size)
        assertEquals("Scream", track.effectStack[0].name)
        assertEquals("Vocal Music Match", track.effectStack[1].name)
        // Full stack: nothing changes, plain reason given.
        while (track.effectStack.size < VocalStack.MAX_LAYERS) {
            VocalStack.addLayer(
                track.effectStack, "Filler", VocalPreset.CLEAN,
                VocalChain.paramsFor(VocalPreset.CLEAN))
        }
        val full = VocalMusicMatch.apply(
            project, track, VocalPreset.CLEAN,
            VocalChain.paramsFor(VocalPreset.CLEAN))
        assertFalse(full.applied)
        assertTrue(full.reason.contains("bake"))
        assertEquals(VocalStack.MAX_LAYERS, track.effectStack.size)
    }

    @Test fun undoSnapshotAndSaveLoadRoundTrip() {
        val project = dMinorProject()
        val (track, clip) = addTrackAndClip(project)
        // The button snapshots the song first; Undo loads it back.
        val before = ProjectIO.save(project)
        val result = VocalMusicMatch.apply(
            project, track, track.preset, track.params)
        assertTrue(result.applied)
        val undone = ProjectIO.load(before)
        assertEquals(1.3, undone.vocalClips[0].startStepOffset, 0.001)
        assertTrue(undone.vocalTracks[0].effectStack.isEmpty())
        assertEquals(85.0, undone.vocalTracks[0].offsetMs, 0.001)
        // Matched song saves and loads with the layer and settings.
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val loadedTrack = loaded.vocalTracks[0]
        assertEquals(2, loadedTrack.effectStack.size)
        assertEquals("Vocal Music Match", loadedTrack.effectStack[1].name)
        assertEquals(
            2, loadedTrack.effectStack[1].params.correctionKey)
        assertTrue(loadedTrack.effectStack[1].params.correctionMinor)
        assertEquals(0.0, loaded.vocalClips[0].startStepOffset, 0.001)
        assertEquals(clip.fileName, loaded.vocalClips[0].fileName)
    }

    @Test fun oldSongWithoutMatchLoadsUnchanged() {
        // A pre-3.25 song: no layers, plain clip. Loading and
        // re-saving must not invent a match or move anything.
        val project = dMinorProject()
        val (track, clip) = addTrackAndClip(
            project, startBar = 2, startStepOffset = 1.3,
            durationSteps = 0.0)
        track.offsetMs = 40.0
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertTrue(loaded.vocalTracks[0].effectStack.isEmpty())
        assertEquals(2, loaded.vocalClips[0].startBar)
        assertEquals(1.3, loaded.vocalClips[0].startStepOffset, 0.001)
        assertEquals(40.0, loaded.vocalTracks[0].offsetMs, 0.001)
        assertEquals(clip.fileName, loaded.vocalClips[0].fileName)
    }

    @Test fun matchedLayerRendersAudibleBoundedAudio() {
        val project = dMinorProject()
        val (track, _) = addTrackAndClip(project)
        VocalMusicMatch.apply(project, track, track.preset, track.params)
        // Slightly sharp A (455 Hz) over D minor: Pitch Fix in the
        // match layer pulls it toward A; whole stack stays bounded.
        val n = SAMPLE_RATE
        val input = FloatArray(n) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            (sin(2 * PI * 455.0 * t) * 0.5 +
                sin(2 * PI * 910.0 * t) * 0.2).toFloat()
        }
        val baked = VocalStack.bake(input, track.effectStack, 140.0)
        var sum = 0.0
        for (v in baked) sum += v.toDouble() * v
        assertTrue(sqrt(sum / baked.size) > 0.005)
        assertTrue(baked.all { abs(it) <= 1.001f && it.isFinite() })
    }

    @Test fun stressManyClipsPatternsAndRepeatedMatch() {
        val project = dMinorProject()
        // Many patterns/notes and many vocal blocks, some far off.
        for (p in 1..20) {
            val pattern = Pattern("P$p", 32)
            val lead = pattern.channel(InstrumentId.LEAD)
            for (i in 0 until 32) {
                lead.notes.add(
                    NoteEvent(i.toDouble(), 1.0, 62 + (i % 5) * 2))
            }
            project.patterns.add(pattern)
        }
        val (track, _) = addTrackAndClip(project)
        for (i in 1..60) {
            project.vocalClips.add(VocalClip(
                fileName = "take$i.wav", startBar = i,
                preset = VocalPreset.CLEAN, trackId = 1,
                startStepOffset = (i % 13) + 0.37,
                durationSteps = 31.0 + (i % 4)))
        }
        val start = System.nanoTime()
        var result = VocalMusicMatch.apply(
            project, track, track.preset, track.params)
        assertTrue(result.applied)
        // Every block now starts exactly on a beat.
        for (clip in project.vocalClips) {
            assertEquals(
                0.0, clip.startStep(16) % 4.0, 0.001)
        }
        // Matching again (adjust after, match again) still works
        // and stays bounded in layers.
        repeat(3) {
            result = VocalMusicMatch.apply(
                project, track, VocalPreset.CLEAN,
                track.effectStack.last().params)
            assertTrue(result.applied)
        }
        assertTrue(track.effectStack.size <= VocalStack.MAX_LAYERS)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertTrue("stress took ${elapsedMs}ms", elapsedMs < 10_000)
        // Save/load the big matched song.
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(61, loaded.vocalClips.size)
        assertEquals(
            track.effectStack.size, loaded.vocalTracks[0].effectStack.size)
    }

    @Test fun combinationWithVoicePitcherLayerAndBake() {
        val project = dMinorProject()
        val (track, _) = addTrackAndClip(project)
        // Voice Pitcher layer first, then match on top, then bake.
        VocalStack.addLayer(
            track.effectStack, "Voice Pitcher: Feminine",
            VocalPreset.VOICE_PITCHER_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE))
        val result = VocalMusicMatch.apply(
            project, track, VocalPreset.VOICE_PITCHER_FEMININE,
            VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_FEMININE))
        assertTrue(result.applied)
        assertEquals(2, track.effectStack.size)
        val input = FloatArray(SAMPLE_RATE / 2) { i ->
            (sin(2 * PI * 220.0 * i / SAMPLE_RATE) * 0.5).toFloat()
        }
        val baked = VocalStack.bake(input, track.effectStack, 140.0)
        assertTrue(baked.all { abs(it) <= 1.001f && it.isFinite() })
        // Reorder: match first, pitcher on top — still fine.
        VocalStack.moveLayer(track.effectStack, 1, -1)
        assertEquals("Vocal Music Match", track.effectStack[0].name)
        val baked2 = VocalStack.bake(input, track.effectStack, 140.0)
        assertTrue(baked2.all { abs(it) <= 1.001f && it.isFinite() })
    }
}
