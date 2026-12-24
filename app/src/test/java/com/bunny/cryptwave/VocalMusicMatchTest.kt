package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

/**
 * Vocal Music Match (Bunny, Dec 19): auto sync/tone/pitch — vocals
 * matched to the music (tempo/grid align, key pitch-correction,
 * tone EQ/reverb/level), non-destructive, everything still
 * adjustable after, undoable via the project snapshot.
 */
class VocalMusicMatchTest {

    /** D-minor music: bass on D, lead D/F/A/C, bright + reverby. */
    private fun musicProject(): Project {
        val project = Project("T", 140.0)
        project.patterns.clear()
        val channels = Channel.defaultChannels()
        val pattern = Pattern("Grid", 32, channels)
        project.patterns.add(pattern)
        project.blocks.add(Block(0, 0))
        fun channel(id: InstrumentId) =
            channels.first { it.instrument == id }
        val bass = channel(InstrumentId.BASS)
        bass.volume = 0.9f; bass.cutoff = 0.9f
        bass.reverbSend = 0.5f; bass.delaySend = 0.3f
        for (step in listOf(0.0, 4.0, 8.0, 12.0)) {
            bass.notes.add(NoteEvent(step, 4.0, 38)) // D2
        }
        val lead = channel(InstrumentId.LEAD)
        lead.volume = 0.9f; lead.cutoff = 0.95f; lead.eqHigh = 0.6f
        lead.reverbSend = 0.6f; lead.delaySend = 0.4f
        for ((step, midi) in listOf(
            0.0 to 62, 4.0 to 65, 8.0 to 69, 12.0 to 72, // D F A C
            16.0 to 62, 20.0 to 65, 24.0 to 69, 28.0 to 62
        )) lead.notes.add(NoteEvent(step, 4.0, midi))
        // Drums + a muted row must not vote on the key.
        channel(InstrumentId.KICK).notes.add(NoteEvent(0.0, 1.0, 36))
        val muted = channel(InstrumentId.PAD)
        muted.mute = true
        muted.notes.add(NoteEvent(0.0, 16.0, 61)) // C# would poison it
        VocalGridRows.ensure(project)
        return project
    }

    private fun addClip(
        project: Project, rowIndex: Int = 0,
        startStepOffset: Double = 0.0, durationSteps: Double = 32.0
    ): VocalClip {
        val row = project.vocalRows[rowIndex]
        val clip = VocalClip(
            "take$rowIndex.wav", 0, row.preset, row.volume,
            row.params.copy(), name = "Take ${rowIndex + 1}",
            trackId = row.id, startStepOffset = startStepOffset,
            durationSteps = durationSteps
        )
        project.vocalClips.add(clip)
        VocalGridRows.applyRowToClips(project, row)
        return clip
    }

    @Test
    fun labelIsExactAndButtonPinnedInGridPanel() {
        assertEquals("Vocal Music Match", VocalMusicMatch.LABEL)
        assertTrue("vocalMusicMatch" in GridVocalPanel.CONTROLS)
    }

    @Test
    fun keyReadFromMusicNotesBassRootDrumsAndMutedIgnored() {
        val analysis = VocalMusicMatch.analyze(musicProject())
        assertEquals(2, analysis.keyRoot) // D
        assertEquals(CorrectionScale.MINOR, analysis.scale)
        assertTrue(analysis.keyConfidence > 0.9)
        assertEquals("D Minor", analysis.keyName)
        assertTrue(analysis.hasMusic)
    }

    @Test
    fun matchSetsCorrectionToneReverbLevelAndKeepsPreset() {
        val project = musicProject()
        val row = project.vocalRows[0]
        row.preset = VocalPreset.CLASSIC_HELLEKTRO
        row.params = VocalChain.paramsFor(row.preset)
        row.params.toneEq = -0.8f
        row.params.reverbAmount = 0.05f
        row.params.correctionStrength = 0f
        row.params.correctionKey = 0
        row.volume = 0.4f
        val clip = addClip(project)
        val result = VocalMusicMatch.apply(project)
        assertTrue(result.changed)
        assertEquals(2, row.params.correctionKey)
        assertEquals(CorrectionScale.MINOR, row.params.correctionScale)
        assertTrue(row.params.correctionMinor)
        assertTrue(row.params.correctionFormantKeep)
        assertTrue(row.params.correctionStrength >= 0.7f)
        // Bright, reverby, loud music pulls tone/reverb/level up.
        assertTrue(row.params.toneEq > -0.8f)
        assertTrue(row.params.reverbAmount > 0.05f)
        assertTrue(row.params.delayAmount >= 0f)
        assertTrue(row.volume > 0.4f)
        // Non-destructive: preset, recording, trim untouched.
        assertEquals(VocalPreset.CLASSIC_HELLEKTRO, row.preset)
        assertEquals("take0.wav", clip.fileName)
        assertEquals(0.0, clip.trimStartSec, 0.0)
        assertTrue(result.summary.contains("Vocal Music Match"))
        assertTrue(result.summary.contains("Undo"))
    }

    @Test
    fun strongerCorrectionSheChoseIsNeverWeakened() {
        val project = musicProject()
        project.vocalRows[0].params.correctionStrength = 0.95f
        addClip(project)
        VocalMusicMatch.apply(project)
        assertEquals(
            0.95f, project.vocalRows[0].params.correctionStrength, 0.001f
        )
    }

    @Test
    fun blocksSnapToBeatAndOffsetBakedIn() {
        val project = musicProject()
        val row = project.vocalRows[0]
        // Block at step 3.4 with +30ms row offset (~0.28 step at
        // 140 BPM): effectively 3.68, near beat 4 -> snaps to 4.
        row.offsetMs = 30.0
        val clip = addClip(project, startStepOffset = 3.4)
        val result = VocalMusicMatch.apply(project)
        assertEquals(1, result.clipsAligned)
        assertEquals(4.0, clip.startStep(project), 0.001)
        assertEquals(0.0, row.offsetMs, 0.001)
        assertEquals(0.0, clip.offsetMs, 0.001)
    }

    @Test
    fun farOffGridBlockIsLeftWhereShePutIt() {
        val project = musicProject()
        // Step 6.5: 2.5 from a beat, 0.5 from a step -> intentional.
        val clip = addClip(project, startStepOffset = 6.5)
        VocalMusicMatch.apply(project)
        assertEquals(6.5, clip.startStep(project), 0.001)
    }

    @Test
    fun tempoFitNearWholeBarsLandsExactly() {
        val project = musicProject()
        val row = project.vocalRows[0]
        // 33.6 steps = 5% over 2 bars: speed 1.05, length 32.
        val clip = addClip(project, durationSteps = 33.6)
        val result = VocalMusicMatch.apply(project)
        assertEquals(1, result.rowsTempoFitted)
        assertEquals(1.05, row.speed, 0.001)
        assertEquals(32.0, clip.durationSteps, 0.01)
        // Second run: already fitted, no further speed change.
        VocalMusicMatch.apply(project)
        assertEquals(1.05, row.speed, 0.001)
        assertEquals(32.0, clip.durationSteps, 0.01)
    }

    @Test
    fun wildLengthIsNotTempoFitted() {
        val project = musicProject()
        addClip(project, durationSteps = 40.0) // 25% over 2 bars
        val result = VocalMusicMatch.apply(project)
        assertEquals(0, result.rowsTempoFitted)
        assertEquals(1.0, project.vocalRows[0].speed, 0.001)
    }

    @Test
    fun layersFollowKeyButAreNotDoubleCorrected() {
        val project = musicProject()
        val clip = addClip(project)
        val layer = VocalEffectLayer(
            "Scream", VocalPreset.EMO_METAL_SCREAM
        )
        layer.params.correctionStrength = 0f
        val bypassed = VocalEffectLayer("Off", VocalPreset.CLEAN)
        bypassed.bypass = true
        bypassed.params.correctionKey = 7
        clip.effectStack = listOf(layer, bypassed)
        VocalMusicMatch.apply(project)
        assertEquals(2, layer.params.correctionKey)
        assertEquals(0f, layer.params.correctionStrength, 0.001f)
        assertEquals(7, bypassed.params.correctionKey) // untouched
        assertEquals(2, clip.effectStack.size) // nothing removed
    }

    @Test
    fun rowOnlyMatchLeavesOtherRowsAlone() {
        val project = musicProject()
        addClip(project, 0)
        addClip(project, 1)
        val otherBefore = project.vocalRows[1].params.correctionKey
        val otherVolume = project.vocalRows[1].volume
        val result = VocalMusicMatch.apply(project, rowIndex = 0)
        assertEquals(1, result.rowsMatched)
        assertEquals(2, project.vocalRows[0].params.correctionKey)
        assertEquals(otherBefore, project.vocalRows[1].params.correctionKey)
        assertEquals(otherVolume, project.vocalRows[1].volume, 0.001f)
    }

    @Test
    fun noVocalOrNoMusicIsHonest() {
        val empty = musicProject()
        val noVocal = VocalMusicMatch.apply(empty)
        assertFalse(noVocal.changed)
        assertTrue(noVocal.summary.contains("record or load"))

        val silent = Project("S", 120.0)
        VocalGridRows.ensure(silent)
        val row = silent.vocalRows[0]
        row.params.correctionKey = 5
        val clip = VocalClip(
            "t.wav", 0, row.preset, 0.9f, row.params.copy(),
            trackId = row.id, startStepOffset = 3.8,
            durationSteps = 16.0
        )
        silent.vocalClips.add(clip)
        VocalGridRows.applyRowToClips(silent, row)
        val result = VocalMusicMatch.apply(silent)
        assertTrue(result.changed) // grid align still happens
        assertEquals(4.0, clip.startStep(silent), 0.001)
        // No key invented: correction left exactly as she had it.
        assertEquals(5, row.params.correctionKey)
        assertTrue(result.summary.contains("no music notes"))
    }

    @Test
    fun undoSnapshotRestoresExactPreMatchSong() {
        val project = musicProject()
        project.vocalRows[0].offsetMs = 30.0
        addClip(project, startStepOffset = 3.4, durationSteps = 33.6)
        val before = ProjectIO.save(project)
        VocalMusicMatch.apply(project)
        val matched = ProjectIO.save(project)
        assertNotEquals(before, matched)
        // Undo = load the pre-match snapshot (what the UI does).
        val restored = ProjectIO.load(before)
        assertEquals(before, ProjectIO.save(restored))
        // Matched settings round-trip too (saved with the song).
        val reloaded = ProjectIO.load(matched)
        assertEquals(
            2, reloaded.vocalRows[0].params.correctionKey
        )
        assertEquals(matched, ProjectIO.save(reloaded))
    }

    @Test
    fun stillAdjustableAfterMatch() {
        val project = musicProject()
        val row = project.vocalRows[0]
        addClip(project)
        VocalMusicMatch.apply(project)
        // Every matched knob is a plain hand setting afterwards.
        row.params.toneEq = -0.5f
        row.params.reverbAmount = 0.1f
        row.params.correctionStrength = 0f
        row.volume = 0.5f
        row.speed = 1.0
        VocalGridRows.applyRowToClips(project, row)
        val clip = project.vocalClips[0]
        assertEquals(-0.5f, clip.params.toneEq, 0.001f)
        assertEquals(0.5f, clip.volume, 0.001f)
    }

    @Test
    fun stressManyRowsClipsAndNotes() {
        val project = musicProject()
        // Dense music: 8 patterns placed, hundreds of notes.
        repeat(7) {
            val p = Pattern("P$it", 64, Channel.defaultChannels())
            for (ch in p.channels) {
                if (ch.instrument.isDrum) continue
                for (step in 0 until 64 step 2) {
                    ch.notes.add(
                        NoteEvent(step.toDouble(), 2.0, 50 + (step % 12))
                    )
                }
            }
            project.patterns.add(p)
            project.blocks.add(Block(project.patterns.size - 1, it + 1))
        }
        repeat(12) { r ->
            while (project.vocalRows.size <= r) VocalGridRows.add(project)
            repeat(10) { c ->
                val row = project.vocalRows[r]
                val clip = VocalClip(
                    "t$r-$c.wav", c * 2, row.preset, 0.9f,
                    row.params.copy(), trackId = row.id,
                    startStepOffset = (c % 4) + 0.3,
                    durationSteps = 16.0 + (c % 3) * 0.5
                )
                clip.effectStack = listOf(
                    VocalEffectLayer("L", VocalPreset.CHOIR)
                )
                project.vocalClips.add(clip)
            }
            VocalGridRows.applyRowToClips(project, project.vocalRows[r])
        }
        val started = System.nanoTime()
        val result = VocalMusicMatch.apply(project)
        val second = VocalMusicMatch.apply(project)
        val ms = (System.nanoTime() - started) / 1_000_000
        assertTrue(result.changed && second.changed)
        assertEquals(12, result.rowsMatched)
        assertTrue("match took ${ms}ms", ms < 5000)
        for (row in project.vocalRows) {
            assertTrue(row.volume.isFinite())
            assertTrue(row.speed in 0.5..2.0)
            assertTrue(abs(row.params.toneEq) <= 1f)
            assertTrue(row.params.reverbAmount in 0f..1f)
        }
        for (clip in project.vocalClips) {
            assertTrue(clip.durationSteps > 0.0)
            assertTrue(clip.startStep(project) >= 0.0)
        }
        // Saved song still loads after the stress match.
        val json = ProjectIO.save(project)
        assertEquals(json, ProjectIO.save(ProjectIO.load(json)))
    }
}
