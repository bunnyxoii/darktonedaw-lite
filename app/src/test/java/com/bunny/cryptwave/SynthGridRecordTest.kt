package com.bunny.cryptwave

import com.bunny.cryptwave.engine.CapturedKey
import com.bunny.cryptwave.engine.Engine
import com.bunny.cryptwave.engine.LayeredPresets
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.QuantizeStrength
import com.bunny.cryptwave.engine.SynthGridRecord
import com.bunny.cryptwave.engine.SynthRecordingNames
import com.bunny.cryptwave.engine.SynthPresets
import com.bunny.cryptwave.engine.SynthSongIO
import com.bunny.cryptwave.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Record Keys to Grid (Bunny, Dec 20): synth take -> editable grid
 * blocks on a dedicated row carrying the exact synth sound.
 * Capture steps/lengths exact, patch survives save/load, render
 * is non-silent and patch-dependent, old songs load unchanged,
 * empty take changes nothing, undo removes take (+ its new row).
 */
class SynthGridRecordTest {

    private fun captured() = listOf(
        CapturedKey(0, 60, 0.9f, 0.0, 4.0),
        CapturedKey(0, 64, 0.8f, 4.0, 2.0),
        CapturedKey(0, 67, 0.7f, 8.0, 8.0),
        // Past the end wraps round the pattern (default 32 steps).
        CapturedKey(0, 72, 0.85f, 66.0, 1.5)
    )

    private fun applyTake(
        project: Project, patchName: String = "Cathedral Scream Lead"
    ) = SynthGridRecord.applySynthTake(
        project, project.patterns[0], captured(),
        SynthSongIO.encodePatch(SynthPresets.byName(patchName)),
        null,
        SynthGridRecord.rowName(patchName, null),
        QuantizeStrength.FULL,
        "Synth to grid test"
    )

    @Test
    fun captureBecomesExactGridBlocksOnSynthRow() {
        val project = Project(bpm = 140.0)
        val rowsBefore = project.patterns[0].channels.size
        val take = applyTake(project)
        assertNotNull(take)
        assertEquals(rowsBefore + 1, project.patterns[0].channels.size)
        assertTrue(take!!.createdChannel)
        assertEquals(4, take.addedCount)
        val row = project.patterns[0].channels[take.channelIndex]
        assertEquals("Synth: Cathedral Scream Lead", row.displayName())
        assertTrue(row.isSynthGridRow)
        val notes = row.notes.sortedBy { it.startStep }
        assertEquals(listOf(0.0, 2.0, 4.0, 8.0), notes.map { it.startStep })
        assertEquals(listOf(60, 72, 64, 67), notes.map { it.midi })
        assertEquals(
            listOf(4.0, 1.5, 2.0, 8.0), notes.map { it.lengthSteps }
        )
        assertEquals(0.9f, notes[0].velocity, 0.001f)
        // Blocks are ordinary editable notes.
        notes[0].midi = 62
        notes[0].startStep = 1.0
        notes[0].lengthSteps = 3.0
        assertEquals(62, row.notes.first { it.startStep == 1.0 }.midi)
        row.notes.remove(notes[0])
        assertEquals(3, row.notes.size)
    }

    @Test
    fun sameSoundReusesRowDifferentSoundNewRow() {
        val project = Project(bpm = 140.0)
        val first = applyTake(project)!!
        val second = applyTake(project)!!
        assertEquals(first.channelIndex, second.channelIndex)
        assertTrue(!second.createdChannel)
        val other = applyTake(project, "Factory Reese Bass")!!
        assertTrue(other.createdChannel)
        assertTrue(other.channelIndex != first.channelIndex)
    }

    @Test
    fun emptyTakeCreatesNoRowAndChangesNothing() {
        val project = Project(bpm = 140.0)
        val rowsBefore = project.patterns[0].channels.size
        val take = SynthGridRecord.applySynthTake(
            project, project.patterns[0], emptyList(),
            SynthSongIO.encodePatch(
                SynthPresets.byName("Cathedral Scream Lead")
            ),
            null, "Synth: Cathedral Scream Lead",
            QuantizeStrength.LIGHT, "empty"
        )
        assertNull(take)
        assertEquals(rowsBefore, project.patterns[0].channels.size)
        assertTrue(project.beatboxLayers.isEmpty())
    }

    @Test
    fun undoRemovesTakeAndItsNewRow() {
        val project = Project(bpm = 140.0)
        val rowsBefore = project.patterns[0].channels.size
        val take = applyTake(project)!!
        val removedRow = SynthGridRecord.undoSynthTake(
            project, project.patterns[0], take
        )
        assertTrue(removedRow)
        assertEquals(rowsBefore, project.patterns[0].channels.size)
        assertTrue(
            project.patterns[0].channels.none { it.isSynthGridRow }
        )
    }

    @Test
    fun patchAndNotesRoundTripSaveLoad() {
        val project = Project(bpm = 140.0)
        val patch = SynthPresets.byName("Cathedral Scream Lead")
        patch.cutoff = 0.31f
        patch.resonance = 0.77f
        val take = SynthGridRecord.applySynthTake(
            project, project.patterns[0], captured(),
            SynthSongIO.encodePatch(patch), null,
            "Synth: Cathedral Scream Lead",
            QuantizeStrength.FULL, "round trip"
        )!!
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val row = loaded.patterns[0].channels[take.channelIndex]
        assertTrue(row.isSynthGridRow)
        assertEquals("Synth: Cathedral Scream Lead", row.displayName())
        assertEquals(4, row.notes.size)
        val decoded = SynthSongIO.decodePatch(row.synthPatchEncoded!!)
        assertEquals("Cathedral Scream Lead", decoded.name)
        assertEquals(0.31f, decoded.cutoff, 0.001f)
        assertEquals(0.77f, decoded.resonance, 0.001f)
        // Save -> load -> save is stable.
        assertEquals(
            ProjectIO.save(loaded),
            ProjectIO.save(ProjectIO.load(ProjectIO.save(loaded)))
        )
    }

    @Test
    fun layeredSetupPreservedOnRow() {
        val project = Project(bpm = 140.0)
        val layered = LayeredPresets.byName("Piano + Strings")
        val take = SynthGridRecord.applySynthTake(
            project, project.patterns[0], captured(),
            SynthSongIO.encodePatch(
                SynthPresets.byName("Cathedral Scream Lead")
            ),
            SynthSongIO.encodeLayered(layered),
            SynthGridRecord.rowName("Cathedral Scream Lead", layered.name),
            QuantizeStrength.FULL, "layered"
        )!!
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val row = loaded.patterns[0].channels[take.channelIndex]
        assertNotNull(row.synthLayeredEncoded)
        val decoded = SynthSongIO.decodeLayered(row.synthLayeredEncoded!!)
        assertNotNull(decoded)
        assertEquals(layered.name, decoded!!.name)
        assertEquals(layered.layers.size, decoded.layers.size)
        assertTrue(rmsOf(Engine.renderPatternLoop(loaded, 0, 1)) > 0.005)
    }

    @Test
    fun renderNonSilentAndDependsOnPatch() {
        fun renderWith(patchName: String): FloatArray {
            val project = Project(bpm = 140.0)
            // Silence every default row note (fresh project has
            // none, but keep the synth row the only sound).
            applyTake(project, patchName)
            return Engine.renderPatternLoop(project, 0, 1)
        }
        val lead = renderWith("Cathedral Scream Lead")
        val bass = renderWith("Factory Reese Bass")
        println(
            "synth grid render rms lead=${rmsOf(lead)} bass=${rmsOf(bass)}"
        )
        assertTrue("lead silent", rmsOf(lead) > 0.005)
        assertTrue("bass silent", rmsOf(bass) > 0.005)
        var diff = 0.0
        for (i in lead.indices) diff += abs(lead[i] - bass[i])
        assertTrue(
            "patch made no difference diff=$diff",
            diff / lead.size > 0.002
        )
        // Muted synth row is silent.
        val muted = Project(bpm = 140.0)
        val take = applyTake(muted)!!
        muted.patterns[0].channels[take.channelIndex].mute = true
        assertTrue(
            rmsOf(Engine.renderPatternLoop(muted, 0, 1)) < 0.0005
        )
    }

    @Test
    fun autoNumberingNextUnusedGapsAndExisting() {
        assertEquals(
            "Synth Recording 1",
            SynthRecordingNames.nextName(emptyList())
        )
        assertEquals(
            "Synth Recording 2",
            SynthRecordingNames.nextName(listOf("Synth Recording 1"))
        )
        // Gap fills: 2 was deleted, next unused is 2.
        assertEquals(
            "Synth Recording 2",
            SynthRecordingNames.nextName(
                listOf("Synth Recording 1", "Synth Recording 3")
            )
        )
        assertEquals(
            "Synth Recording 4",
            SynthRecordingNames.nextName(
                listOf(
                    "Synth Recording 1", "Synth Recording 2",
                    "Synth Recording 3", "Cathedral Scream Lead Song"
                )
            )
        )
        // Grid rows "Synth Recording N — patch" count as used.
        assertEquals(
            "Synth Recording 2",
            SynthRecordingNames.nextName(
                listOf("Synth Recording 1 — Cathedral Scream Lead")
            )
        )
        // Lookalikes do not count.
        assertEquals(
            "Synth Recording 1",
            SynthRecordingNames.nextName(
                listOf("My Synth Recording 9", "Synth Recording X")
            )
        )
    }

    @Test
    fun oldProjectWithoutSynthFieldsLoadsUnchanged() {
        val project = Project(bpm = 140.0)
        val saved = ProjectIO.save(project)
        // Simulate an old song: no synth fields at all.
        val old = saved
            .replace(Regex(", \"synthPatch\": (null|\"[^\"]*\")"), "")
            .replace(Regex(", \"synthLayered\": (null|\"[^\"]*\")"), "")
        val loaded = ProjectIO.load(old)
        assertEquals(
            project.patterns[0].channels.size,
            loaded.patterns[0].channels.size
        )
        assertTrue(
            loaded.patterns[0].channels.none { it.isSynthGridRow }
        )
        assertEquals(saved, ProjectIO.save(loaded))
    }
}
