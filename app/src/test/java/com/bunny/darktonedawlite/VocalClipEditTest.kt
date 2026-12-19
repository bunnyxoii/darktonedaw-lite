package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.Engine
import com.bunny.darktonedawlite.engine.GridClipboard
import com.bunny.darktonedawlite.engine.GridSelection
import com.bunny.darktonedawlite.engine.GridVocalPanel
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.ProjectIO
import com.bunny.darktonedawlite.engine.SAMPLE_RATE
import com.bunny.darktonedawlite.engine.VocalChain
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalClipEdit
import com.bunny.darktonedawlite.engine.VocalGridRows
import com.bunny.darktonedawlite.engine.VocalPreset
import com.bunny.darktonedawlite.engine.peakOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

/**
 * 3.26 voice clip editing: cut at a chosen point/playhead, trim,
 * copy a certain part, paste insert/overwrite/overlay, take a
 * part out (gap or close gap), edit a small part with its own
 * effects, fades/crossfade, volume. Non-destructive, no partial
 * edits on failure, pattern never touched, old songs load.
 * 120 BPM: one step = 0.125 s. A 32-step clip = 4 s.
 */
class VocalClipEditTest {

    private fun song(): Project {
        val pattern = Pattern("Grid", 32)
        for (step in listOf(0, 4, 8, 12)) {
            pattern.channels[0].notes.add(
                NoteEvent(step.toDouble(), 1.0, 36, 0.9f))
        }
        val project = Project(
            name = "ClipEdit", bpm = 120.0,
            patterns = mutableListOf(pattern),
            blocks = mutableListOf(Block(0, 0), Block(0, 2), Block(0, 4))
        )
        VocalGridRows.ensureDefaultRows(project)
        return project
    }

    private fun clip(
        project: Project, row: Int = 0, startStep: Double = 0.0,
        durationSteps: Double = 32.0, file: String = "take.wav"
    ): VocalClip {
        val track = project.vocalTracks[row]
        val c = VocalClip(
            file, 0, track.preset, 0.9f, track.params.copy(),
            trackId = track.id, durationSteps = durationSteps,
            trimStartSec = 0.0,
            trimEndSec = durationSteps * 0.125
        )
        VocalGridRows.setBlockStartStep(project, c, startStep)
        project.vocalClips.add(c)
        return c
    }

    private fun sine(seconds: Double, hz: Double = 220.0): FloatArray {
        val n = (seconds * SAMPLE_RATE).toInt()
        return FloatArray(n) {
            (sin(2.0 * Math.PI * hz * it / SAMPLE_RATE) * 0.5).toFloat()
        }
    }

    private fun starts(project: Project, row: Int = 0): List<Double> =
        VocalGridRows.blocksOnRow(project, project.vocalTracks[row].id)
            .map { VocalClipEdit.startStep(project, it) }

    @Test
    fun splitAtChosenPointAndPlayhead() {
        val project = song(); val c = clip(project)
        val r = VocalClipEdit.splitAtStep(project, c, 10.0, 4.0)
        assertTrue(r.ok)
        assertEquals(2, project.vocalClips.size)
        assertEquals(10.0, c.durationSteps, 0.001)
        assertEquals(1.25, c.trimEndSec, 0.001)
        val second = r.clip!!
        assertEquals(10.0, VocalClipEdit.startStep(project, second), 0.001)
        assertEquals(22.0, second.durationSteps, 0.001)
        assertEquals(1.25, second.trimStartSec, 0.001)
        assertEquals(4.0, second.trimEndSec, 0.001)
        // Playhead split of the second piece.
        val r2 = VocalClipEdit.splitAtPlayhead(project, second, 20.0, 4.0)
        assertTrue(r2.ok)
        assertEquals(3, project.vocalClips.size)
        // Original recording numbers still cover the whole take.
        assertEquals(0.0, project.vocalClips.minOf { it.trimStartSec }, 0.001)
        assertEquals(4.0, project.vocalClips.maxOf { it.trimEndSec }, 0.001)
    }

    @Test
    fun splitOutsideFailsWithNoChange() {
        val project = song(); val c = clip(project)
        val before = ProjectIO.save(project)
        assertFalse(VocalClipEdit.splitAtStep(project, c, 0.0, 4.0).ok)
        assertFalse(VocalClipEdit.splitAtStep(project, c, 32.0, 4.0).ok)
        assertFalse(VocalClipEdit.splitAtStep(project, c, 99.0, 4.0).ok)
        assertEquals(before, ProjectIO.save(project))
    }

    @Test
    fun trimCropAndPutBackKeepsAudioInPlace() {
        val project = song(); val c = clip(project, startStep = 16.0)
        assertTrue(VocalClipEdit.trimClipSteps(
            project, c, 4.0, 8.0, 4.0).ok)
        // Start moved later with the crop; kept audio unmoved.
        assertEquals(20.0, VocalClipEdit.startStep(project, c), 0.001)
        assertEquals(20.0, c.durationSteps, 0.001)
        assertEquals(0.5, c.trimStartSec, 0.001)
        assertEquals(3.0, c.trimEndSec, 0.001)
        // Adjustable after: put it all back.
        assertTrue(VocalClipEdit.trimClipSteps(
            project, c, -4.0, -8.0, 4.0).ok)
        assertEquals(16.0, VocalClipEdit.startStep(project, c), 0.001)
        assertEquals(32.0, c.durationSteps, 0.001)
        assertEquals(0.0, c.trimStartSec, 0.001)
        assertEquals(4.0, c.trimEndSec, 0.001)
        // Too much / past the recording: plain failure, no change.
        val before = ProjectIO.save(project)
        assertFalse(VocalClipEdit.trimClipSteps(
            project, c, 40.0, 0.0, 4.0).ok)
        assertFalse(VocalClipEdit.trimClipSteps(
            project, c, -4.0, 0.0, 4.0).ok)
        assertFalse(VocalClipEdit.trimClipSteps(
            project, c, 0.0, -4.0, 4.0).ok)
        assertEquals(before, ProjectIO.save(project))
    }

    @Test
    fun copyCertainPartByStepsAndSeconds() {
        val project = song(); val c = clip(project)
        val part = VocalClipEdit.copyPart(project, c, 8.0, 16.0, 4.0)
        assertTrue(part.ok)
        assertEquals(8.0, part.clip!!.durationSteps, 0.001)
        assertEquals(1.0, part.clip.trimStartSec, 0.001)
        assertEquals(2.0, part.clip.trimEndSec, 0.001)
        // Copying changes nothing in the song.
        assertEquals(1, project.vocalClips.size)
        val bySec = VocalClipEdit.copyPartSeconds(project, c, 1.0, 2.0, 4.0)
        assertTrue(bySec.ok)
        assertEquals(8.0, bySec.clip!!.durationSteps, 0.001)
        assertFalse(VocalClipEdit.copyPart(project, c, 16.0, 8.0, 4.0).ok)
        assertFalse(VocalClipEdit.copyPart(project, c, 40.0, 48.0, 4.0).ok)
    }

    @Test
    fun pasteInsertPushesLaterClipsAndSplitsSpanning() {
        val project = song()
        val a = clip(project, startStep = 0.0)
        clip(project, startStep = 32.0, file = "later.wav")
        clip(project, row = 1, startStep = 32.0, file = "other.wav")
        val part = VocalClipEdit.copyPart(project, a, 0.0, 8.0, 4.0).clip!!
        // Insert inside clip a at step 16: a splits, its second
        // half and the later clip slide 8 steps; other row stays.
        val r = VocalClipEdit.pastePart(
            project, part, project.vocalTracks[0].id, 16.0,
            VocalClipEdit.PasteMode.INSERT)
        assertTrue(r.ok)
        assertEquals(listOf(0.0, 16.0, 24.0, 40.0), starts(project))
        assertEquals(listOf(32.0), starts(project, 1))
        assertEquals(16.0, VocalClipEdit.startStep(project, r.clip!!), 0.001)
        // Paste again elsewhere (copied part kept).
        val r2 = VocalClipEdit.pastePart(
            project, part, project.vocalTracks[1].id, 0.0,
            VocalClipEdit.PasteMode.INSERT)
        assertTrue(r2.ok)
        assertEquals(listOf(0.0, 40.0), starts(project, 1))
    }

    @Test
    fun pasteOverwriteReplacesCoveredPartOnly() {
        val project = song()
        val a = clip(project, startStep = 0.0)
        val part = VocalClipEdit.copyPart(
            project, a, 24.0, 32.0, 4.0).clip!!
        // Drop the last 8 steps over steps 8..16 of the same clip.
        val r = VocalClipEdit.pastePart(
            project, part, project.vocalTracks[0].id, 8.0,
            VocalClipEdit.PasteMode.OVERWRITE)
        assertTrue(r.ok)
        val row = VocalGridRows.blocksOnRow(
            project, project.vocalTracks[0].id)
        assertEquals(3, row.size)
        assertEquals(listOf(0.0, 8.0, 16.0), starts(project))
        // Head keeps 0..1s, pasted is 3..4s, tail keeps 2..4s.
        assertEquals(1.0, row[0].trimEndSec, 0.001)
        assertEquals(3.0, row[1].trimStartSec, 0.001)
        assertEquals(2.0, row[2].trimStartSec, 0.001)
        assertEquals(16.0, row[2].durationSteps, 0.001)
        // Overwrite a whole clip away.
        val whole = VocalClipEdit.copyPart(
            project, row[2], 0.0, 16.0, 4.0).clip!!
        assertTrue(VocalClipEdit.pastePart(
            project, whole, project.vocalTracks[0].id, 0.0,
            VocalClipEdit.PasteMode.OVERWRITE).ok)
        assertEquals(listOf(0.0, 16.0), starts(project))
    }

    @Test
    fun pasteOverlayBothPlayWithCrossfadeAndVolume() {
        val project = song()
        val a = clip(project, startStep = 0.0)
        val part = VocalClipEdit.copyPart(project, a, 0.0, 16.0, 4.0).clip!!
        val r = VocalClipEdit.pastePart(
            project, part, project.vocalTracks[0].id, 8.0,
            VocalClipEdit.PasteMode.OVERLAY,
            fadeInSec = 0.5, fadeOutSec = 0.5)
        assertTrue(r.ok)
        // Nothing moved or removed: both clips overlap and play.
        assertEquals(2, project.vocalClips.size)
        assertEquals(0.5, r.clip!!.fadeInSec, 0.001)
        assertEquals(0.5, r.clip.fadeOutSec, 0.001)
        assertTrue(VocalClipEdit.setClipVolume(project, r.clip, 0.5f).ok)
        assertEquals(0.5f, r.clip.volume, 0.001f)
        // Fade curve: silent at edges, full in the middle.
        assertEquals(0f, VocalClipEdit.fadeGain(0.0, 2.0, 0.5, 0.5), 0.001f)
        assertEquals(0.5f, VocalClipEdit.fadeGain(0.25, 2.0, 0.5, 0.5), 0.001f)
        assertEquals(1f, VocalClipEdit.fadeGain(1.0, 2.0, 0.5, 0.5), 0.001f)
        assertEquals(0f, VocalClipEdit.fadeGain(2.0, 2.0, 0.5, 0.5), 0.001f)
        assertEquals(1f, VocalClipEdit.fadeGain(0.0, 2.0, 0.0, 0.0), 0.001f)
        // Overlay renders louder than one clip alone (both heard).
        // A different-pitch copy so the two really add up
        // (same sine in phase just hits the limiter harder).
        r.clip.fileName = "take2.wav"
        // Quiet levels so the master compressor/limiter does not
        // squash the difference away (peak is 0.99 either way).
        a.volume = 0.15f
        r.clip.volume = 0.15f
        val audio = mapOf(
            "take.wav" to sine(4.0), "take2.wav" to sine(4.0, 331.0))
        // Vocals only in the measurement: no music notes.
        project.patterns[0].channels.forEach { it.notes.clear() }
        val both = Engine.renderProject(project, audio)
        val soloProject = song(); clip(soloProject).volume = 0.15f
        soloProject.patterns[0].channels.forEach { it.notes.clear() }
        val one = Engine.renderProject(soloProject, audio)
        // Limiter caps the peak either way; compare energy in
        // the overlap (steps 8..24 = 1..3 s) instead.
        fun energy(x: FloatArray): Double {
            var sum = 0.0
            val from = SAMPLE_RATE * 2
            val to = minOf(x.size, SAMPLE_RATE * 6)
            for (i in from until to) sum += x[i].toDouble() * x[i]
            return sum
        }
        assertTrue(energy(both) > energy(one) * 1.2)
    }

    @Test
    fun deletePartLeaveGapAndCloseGap() {
        val project = song()
        val a = clip(project, startStep = 0.0)
        clip(project, startStep = 32.0, file = "later.wav")
        clip(project, row = 1, startStep = 32.0, file = "other.wav")
        val r = VocalClipEdit.deletePart(
            project, a, 8.0, 16.0, closeGap = false, 4.0)
        assertTrue(r.ok)
        // Head 0..8, tail still at 16, later clip unmoved.
        assertEquals(listOf(0.0, 16.0, 32.0), starts(project))

        val project2 = song()
        val b = clip(project2, startStep = 0.0)
        clip(project2, startStep = 32.0, file = "later.wav")
        clip(project2, row = 1, startStep = 32.0, file = "other.wav")
        val r2 = VocalClipEdit.deletePart(
            project2, b, 8.0, 16.0, closeGap = true, 4.0)
        assertTrue(r2.ok)
        // Tail joins at 8, later clip on the row pulled to 24,
        // other row never moves.
        assertEquals(listOf(0.0, 8.0, 24.0), starts(project2))
        assertEquals(listOf(32.0), starts(project2, 1))
        // Front / back / whole deletions.
        val p3 = song(); val c3 = clip(p3)
        assertTrue(VocalClipEdit.deletePart(
            p3, c3, 0.0, 8.0, closeGap = true, 4.0).ok)
        assertEquals(listOf(0.0), starts(p3))
        assertEquals(24.0, p3.vocalClips[0].durationSteps, 0.001)
        assertTrue(VocalClipEdit.deletePart(
            p3, p3.vocalClips[0], 16.0, 24.0, closeGap = false, 4.0).ok)
        assertEquals(16.0, p3.vocalClips[0].durationSteps, 0.001)
        assertTrue(VocalClipEdit.deletePart(
            p3, p3.vocalClips[0], 0.0, 16.0, closeGap = false, 4.0).ok)
        assertTrue(p3.vocalClips.isEmpty())
        // Bad part: no change.
        val p4 = song(); val c4 = clip(p4)
        val before = ProjectIO.save(p4)
        assertFalse(VocalClipEdit.deletePart(
            p4, c4, 20.0, 10.0, closeGap = true, 4.0).ok)
        assertEquals(before, ProjectIO.save(p4))
    }

    @Test
    fun editSmallPartOwnEffectsRestUnchanged() {
        val project = song()
        val a = clip(project)
        val rowPreset = project.vocalTracks[0].preset
        val pitcher = VocalChain.paramsFor(
            VocalPreset.VOICE_PITCHER_FEMININE)
        val r = VocalClipEdit.editPartOwnEffects(
            project, a, 8.0, 16.0,
            VocalPreset.VOICE_PITCHER_FEMININE, pitcher,
            audioSeconds = 4.0)
        assertTrue(r.ok)
        assertEquals(3, project.vocalClips.size)
        assertEquals(listOf(0.0, 8.0, 16.0), starts(project))
        val middle = r.clip!!
        assertTrue(middle.ownEffects)
        assertEquals(VocalPreset.VOICE_PITCHER_FEMININE, middle.preset)
        val others = project.vocalClips.filter { it !== middle }
        assertTrue(others.none { it.ownEffects })
        assertTrue(others.all { it.preset == rowPreset })
        // Row panel changes shape the row, never the edited part.
        val newParams = VocalChain.paramsFor(VocalPreset.ROBOT)
        VocalGridRows.applyPanelSettings(
            project, project.vocalTracks[0], VocalPreset.ROBOT, newParams)
        assertEquals(VocalPreset.VOICE_PITCHER_FEMININE, middle.preset)
        assertTrue(others.all { it.preset == VocalPreset.ROBOT })
        // Moving the edited part keeps its own sound.
        assertTrue(VocalGridRows.moveBlock(
            project, middle, project.vocalTracks[1].id, 32.0))
        assertEquals(VocalPreset.VOICE_PITCHER_FEMININE, middle.preset)
        // Handing it back re-syncs to its (new) row.
        assertTrue(VocalClipEdit.setOwnEffects(
            project, middle, false).ok)
        assertFalse(middle.ownEffects)
        assertEquals(project.vocalTracks[1].preset, middle.preset)
        // Rendered export includes the edited part (audible).
        val audio = mapOf("take.wav" to sine(4.0))
        assertTrue(peakOf(Engine.renderProject(project, audio)) > 0.01f)
    }

    @Test
    fun saveLoadRoundTripAndOldSongLoadsUnchanged() {
        val project = song()
        val a = clip(project)
        val part = VocalClipEdit.copyPart(project, a, 0.0, 8.0, 4.0).clip!!
        VocalClipEdit.pastePart(
            project, part, project.vocalTracks[1].id, 8.0,
            VocalClipEdit.PasteMode.OVERLAY,
            fadeInSec = 0.25, fadeOutSec = 0.75)
        VocalClipEdit.editPartOwnEffects(
            project, a, 8.0, 16.0, VocalPreset.ROBOT,
            VocalChain.paramsFor(VocalPreset.ROBOT), audioSeconds = 4.0)
        val json = ProjectIO.save(project)
        val loaded = ProjectIO.load(json)
        assertEquals(project.vocalClips.size, loaded.vocalClips.size)
        val overlaid = loaded.vocalClips.first {
            it.trackId == loaded.vocalTracks[1].id }
        assertEquals(0.25, overlaid.fadeInSec, 0.001)
        assertEquals(0.75, overlaid.fadeOutSec, 0.001)
        assertTrue(loaded.vocalClips.any {
            it.ownEffects && it.preset == VocalPreset.ROBOT })
        assertEquals(json, ProjectIO.save(loaded))
        // Old song JSON (no fade/ownEffects fields) loads exactly.
        val oldJson = json
            .replace(Regex(", \"fadeIn\": [0-9.]+"), "")
            .replace(Regex(", \"fadeOut\": [0-9.]+"), "")
            .replace(Regex(", \"ownEffects\": (true|false)"), "")
        val old = ProjectIO.load(oldJson)
        assertEquals(project.vocalClips.size, old.vocalClips.size)
        assertTrue(old.vocalClips.all {
            it.fadeInSec == 0.0 && it.fadeOutSec == 0.0 && !it.ownEffects })
    }

    @Test
    fun patternNeverTouchedAndGridClipboardStillWorks() {
        val project = song()
        val a = clip(project)
        val notesBefore = project.patterns[0].channels
            .map { ch -> ch.notes.map { it.startStep to it.midi } }
        val part = VocalClipEdit.copyPart(project, a, 0.0, 8.0, 4.0).clip!!
        VocalClipEdit.pastePart(
            project, part, project.vocalTracks[0].id, 0.0,
            VocalClipEdit.PasteMode.INSERT)
        VocalClipEdit.deletePart(
            project, project.vocalClips[0], 0.0, 4.0,
            closeGap = true, 4.0)
        val notesAfter = project.patterns[0].channels
            .map { ch -> ch.notes.map { it.startStep to it.midi } }
        assertEquals(notesBefore, notesAfter)
        // Section-loop numbers and grid copy/paste untouched.
        project.loopRegionOn = true
        project.loopRegionStartStep = 0
        project.loopRegionEndStep = 32
        val pattern = project.patterns[0]
        val vocalRow = pattern.channels.size
        val board = GridClipboard.copy(
            project, pattern, GridSelection(vocalRow, vocalRow, 0, 31))
        assertTrue(board.blocks.isNotEmpty())
        val pasted = GridClipboard.paste(
            project, pattern, board, vocalRow, 64)
        assertEquals(null, pasted.problem)
        assertTrue(pasted.blocks > 0)
        assertTrue(project.loopRegionOn)
        assertEquals(32, project.loopRegionEndStep)
    }

    @Test
    fun combinationsAndStressManyClips() {
        val project = song()
        var a = clip(project)
        // Cut into 16 pieces, copy/paste/delete/edit among them.
        repeat(15) {
            val target = project.vocalClips
                .maxByOrNull { it.durationSteps }!!
            val at = VocalClipEdit.startStep(project, target) +
                target.durationSteps / 2.0
            assertTrue(VocalClipEdit.splitAtStep(
                project, target, at, 4.0).ok)
        }
        assertEquals(16, project.vocalClips.size)
        val first = VocalGridRows.blocksOnRow(
            project, project.vocalTracks[0].id).first()
        val part = VocalClipEdit.copyPart(
            project, first, 0.0, first.durationSteps, 4.0).clip!!
        repeat(40) { i ->
            val mode = VocalClipEdit.PasteMode.values()[i % 3]
            val r = VocalClipEdit.pastePart(
                project, part,
                project.vocalTracks[i % 3].id,
                (i * 4).toDouble(), mode,
                fadeInSec = 0.1, fadeOutSec = 0.1)
            assertTrue("paste $i $mode: ${r.problem}", r.ok)
        }
        // Edit, trim and delete among the pile; nothing crashes,
        // every clip still has positive length and a real row.
        val some = project.vocalClips.take(10)
        for (c in some) {
            VocalClipEdit.setFades(project, c, 0.2, 0.2)
            VocalClipEdit.setClipVolume(project, c, 0.7f)
        }
        val editable = project.vocalClips.first { it.durationSteps >= 2.0 }
        assertTrue(VocalClipEdit.editPartOwnEffects(
            project, editable, 0.0, 1.0, VocalPreset.CLEAN,
            VocalChain.paramsFor(VocalPreset.CLEAN),
            audioSeconds = 4.0).ok)
        assertTrue(project.vocalClips.all { it.durationSteps > 0.0 })
        assertTrue(project.vocalClips.all { c ->
            project.vocalTracks.any { it.id == c.trackId } })
        // Save/load the whole pile and render it.
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(project.vocalClips.size, loaded.vocalClips.size)
        val audio = mapOf("take.wav" to sine(4.0))
        val rendered = Engine.renderProject(loaded, audio)
        assertTrue(rendered.isNotEmpty())
        assertTrue(peakOf(rendered) > 0.001f)
        assertTrue(abs(peakOf(rendered)) <= 1.0f)
        a = first // keep reference honest
        assertNotNull(a)
    }

    @Test
    fun panelInventoryHasClipEditControls() {
        for (id in listOf(
            "clip-edit-cut", "clip-edit-trim", "clip-edit-copy-part",
            "clip-edit-paste-insert", "clip-edit-paste-overwrite",
            "clip-edit-paste-overlay", "clip-edit-delete-part",
            "clip-edit-own-effects", "clip-fade-in", "clip-fade-out",
            "clip-volume"
        )) {
            assertTrue(id, id in GridVocalPanel.CONTROL_IDS)
        }
    }
}
