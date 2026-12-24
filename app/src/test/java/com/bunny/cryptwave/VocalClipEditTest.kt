package com.bunny.cryptwave

import com.bunny.cryptwave.engine.Block
import com.bunny.cryptwave.engine.Channel
import com.bunny.cryptwave.engine.Engine
import com.bunny.cryptwave.engine.GridVocalPanel
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.PlayMode
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.RenderSession
import com.bunny.cryptwave.engine.SAMPLE_RATE
import com.bunny.cryptwave.engine.VocalClip
import com.bunny.cryptwave.engine.VocalClipEdit
import com.bunny.cryptwave.engine.VocalGridRows
import com.bunny.cryptwave.engine.VocalMusicMatch
import com.bunny.cryptwave.engine.VocalPreset
import com.bunny.cryptwave.engine.VocalStacks
import com.bunny.cryptwave.engine.rmsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Voice clip editing (Dec 19): split, trim/crop, copy a part and
 * paste it insert / drop-over / overlay, take a part out leaving
 * or closing the gap, edit just a small part with its own
 * effects/pitch/volume, fades + crossfade. Non-destructive,
 * pattern untouched, old songs load unchanged, export hears it.
 */
class VocalClipEditTest {

    private fun tone(seconds: Double = 4.0): FloatArray =
        FloatArray((SAMPLE_RATE * seconds).toInt()) { i ->
            (sin(2 * PI * 220.0 * i / SAMPLE_RATE) * 0.6).toFloat()
        }

    /** 120 bpm: one step = 0.125 s, 16 steps = 2 s. */
    private fun project(): Project {
        val project = Project("T", 120.0)
        project.patterns.clear()
        val pattern = Pattern("Grid", 32, Channel.defaultChannels())
        pattern.channels[0].notes.add(NoteEvent(0.0, 4.0, 36))
        project.patterns.add(pattern)
        for (bar in 0 until 4) project.blocks.add(Block(0, bar))
        VocalGridRows.ensure(project)
        for (row in project.vocalRows) {
            row.preset = VocalPreset.CLEAN
            row.params = com.bunny.cryptwave.engine.VocalChain
                .paramsFor(VocalPreset.CLEAN)
        }
        return project
    }

    private fun clipOn(
        project: Project, rowIndex: Int = 0, startStep: Double = 0.0,
        durationSteps: Double = 16.0, name: String = "Take"
    ): VocalClip {
        val clip = VocalClip(
            "vox.wav", 0, VocalPreset.CLEAN, name = name,
            durationSteps = durationSteps
        )
        project.vocalClips.add(clip)
        VocalGridRows.moveBlock(project, clip, rowIndex, startStep)
        return clip
    }

    private fun starts(project: Project, rowIndex: Int = 0): List<Double> =
        VocalGridRows.clipsOnRow(project, project.vocalRows[rowIndex])
            .map { it.startStep(project) }.sorted()

    private fun rmsWindow(
        audio: FloatArray, fromSec: Double, toSec: Double
    ): Double {
        val from = (fromSec * SAMPLE_RATE * 2).toInt()
            .coerceIn(0, audio.size)
        val to = (toSec * SAMPLE_RATE * 2).toInt()
            .coerceIn(from, audio.size)
        return rmsOf(audio.copyOfRange(from, to))
    }

    @Test
    fun splitAtPointMakesTwoPiecesSameRecording() {
        val project = project()
        val clip = clipOn(project)
        clip.fadeInSec = 0.2
        clip.fadeOutSec = 0.3
        val result = VocalClipEdit.splitAt(project, clip, 6.0)
        assertTrue(result.ok)
        assertEquals(2, project.vocalClips.size)
        assertEquals(6.0, clip.durationSteps, 0.001)
        assertEquals(0.75, clip.trimEndSec, 0.001)
        val second = result.clip!!
        assertEquals(6.0, second.startStep(project), 0.001)
        assertEquals(0.75, second.trimStartSec, 0.001)
        assertEquals(10.0, second.durationSteps, 0.001)
        assertEquals("vox.wav", second.fileName)
        // Fades stay with their own edges.
        assertEquals(0.2, clip.fadeInSec, 0.001)
        assertEquals(0.0, clip.fadeOutSec, 0.001)
        assertEquals(0.0, second.fadeInSec, 0.001)
        assertEquals(0.3, second.fadeOutSec, 0.001)
    }

    @Test
    fun splitOutsideIsPlainErrorAndChangesNothing() {
        val project = project()
        val clip = clipOn(project)
        for (at in listOf(0.0, 16.0, 40.0, -2.0)) {
            val result = VocalClipEdit.splitAt(project, clip, at)
            assertFalse(result.ok)
            assertTrue(result.error!!.contains("Nothing changed"))
        }
        assertEquals(1, project.vocalClips.size)
        assertEquals(16.0, clip.durationSteps, 0.001)
    }

    @Test
    fun copySectionTrimsExactlyAndLeavesOriginalAlone() {
        val project = project()
        val clip = clipOn(project, startStep = 16.0)
        val result = VocalClipEdit.copySection(project, clip, 20.0, 24.0)
        assertTrue(result.ok)
        val piece = result.clip!!
        assertEquals(0.5, piece.trimStartSec, 0.001)
        assertEquals(1.0, piece.trimEndSec, 0.001)
        assertEquals(4.0, piece.durationSteps, 0.001)
        assertEquals(1, project.vocalClips.size)
        assertEquals(0.0, clip.trimStartSec, 0.001)
        assertEquals(16.0, clip.durationSteps, 0.001)
        val bad = VocalClipEdit.copySection(project, clip, 24.0, 20.0)
        assertFalse(bad.ok)
        assertTrue(bad.error!!.contains("end step"))
        val outside = VocalClipEdit.copySection(project, clip, 0.0, 4.0)
        assertFalse(outside.ok)
        assertTrue(outside.error!!.contains("outside this clip"))
    }

    @Test
    fun cropKeepsOnlyTheSection() {
        val project = project()
        val clip = clipOn(project)
        val result = VocalClipEdit.cropToSection(project, clip, 4.0, 12.0)
        assertTrue(result.ok)
        assertEquals(4.0, clip.startStep(project), 0.001)
        assertEquals(0.5, clip.trimStartSec, 0.001)
        assertEquals(1.5, clip.trimEndSec, 0.001)
        assertEquals(8.0, clip.durationSteps, 0.001)
        assertEquals(1, project.vocalClips.size)
    }

    @Test
    fun deleteSectionLeavesGapOrClosesIt() {
        val project = project()
        clipOn(project)
        val left = VocalClipEdit.deleteSection(
            project, 0, 4.0, 8.0, closeGap = false
        )
        assertTrue(left.ok)
        assertEquals(1, left.count)
        assertEquals(listOf(0.0, 8.0), starts(project))

        val project2 = project()
        clipOn(project2)
        clipOn(project2, startStep = 32.0, name = "Later")
        val closed = VocalClipEdit.deleteSection(
            project2, 0, 4.0, 8.0, closeGap = true
        )
        assertTrue(closed.ok)
        // Tail pulled to 4, later clip pulled from 32 to 28.
        assertEquals(listOf(0.0, 4.0, 28.0), starts(project2))
    }

    @Test
    fun cutSectionCopiesAndRemoves() {
        val project = project()
        val clip = clipOn(project)
        val result = VocalClipEdit.cutSection(
            project, clip, 4.0, 8.0, closeGap = true
        )
        assertTrue(result.ok)
        assertNotNull(result.clip)
        assertEquals(4.0, result.clip!!.durationSteps, 0.001)
        assertEquals(listOf(0.0, 4.0), starts(project))
    }

    @Test
    fun pasteInsertPushesLaterPartsRightAndSplitsSpanning() {
        val project = project()
        val clip = clipOn(project)
        val board = VocalClipEdit.copySection(project, clip, 0.0, 4.0).clip
        val result = VocalClipEdit.pasteInsert(project, board, 0, 6.0)
        assertTrue(result.ok)
        // Original split at 6, tail pushed to 10, insert at 6.
        assertEquals(listOf(0.0, 6.0, 10.0), starts(project))
        assertEquals(4.0, result.clip!!.durationSteps, 0.001)
        // Music pattern untouched.
        assertEquals(1, project.patterns[0].channels[0].notes.size)
    }

    @Test
    fun pasteOverwriteDropsOverAndSplitsUnderlying() {
        val project = project()
        val clip = clipOn(project)
        val otherRow = clipOn(project, rowIndex = 1, name = "Harmony")
        val board = VocalClipEdit.copySection(project, clip, 12.0, 16.0).clip
        val result = VocalClipEdit.pasteOverwrite(project, board, 0, 4.0)
        assertTrue(result.ok)
        // Underlying split at 4 and 8, middle replaced.
        assertEquals(listOf(0.0, 4.0, 8.0), starts(project))
        val placed = result.clip!!
        assertEquals(1.5, placed.trimStartSec, 0.001)
        // Other row untouched.
        assertEquals(16.0, otherRow.durationSteps, 0.001)
        assertEquals(listOf(0.0), starts(project, 1))
    }

    @Test
    fun pasteOverlayKeepsBothAndFadesInOut() {
        val project = project()
        val clip = clipOn(project)
        val board = VocalClipEdit.copySection(project, clip, 0.0, 8.0).clip
        val result = VocalClipEdit.pasteOverlay(project, board, 0, 4.0)
        assertTrue(result.ok)
        assertEquals(listOf(0.0, 4.0), starts(project))
        assertEquals(16.0, clip.durationSteps, 0.001)
        assertTrue(result.clip!!.fadeInSec > 0.0)
        assertTrue(result.clip!!.fadeOutSec > 0.0)
        // Both heard: overlay window is louder than solo window.
        val audio = Engine.renderVocalStem(
            project, mapOf("vox.wav" to tone())
        )
        val solo = rmsWindow(audio, 0.1, 0.4)
        val both = rmsWindow(audio, 0.7, 1.0)
        assertTrue("both $both solo $solo", both > solo * 1.2)
    }

    @Test
    fun pasteWithNothingCopiedIsPlainError() {
        val project = project()
        clipOn(project)
        for (result in listOf(
            VocalClipEdit.pasteInsert(project, null, 0, 4.0),
            VocalClipEdit.pasteOverwrite(project, null, 0, 4.0),
            VocalClipEdit.pasteOverlay(project, null, 0, 4.0),
            VocalClipEdit.pasteInsert(project, null, 99, 4.0)
        )) {
            assertFalse(result.ok)
            assertTrue(result.error!!.contains("Nothing changed"))
        }
        assertEquals(1, project.vocalClips.size)
    }

    @Test
    fun editJustASmallPartHasOwnEffectsPitchAndVolume() {
        val project = project()
        val clip = clipOn(project)
        val rowPitch = project.vocalRows[0].params.pitchShift
        val result = VocalClipEdit.isolateSection(project, clip, 4.0, 8.0)
        assertTrue(result.ok)
        val piece = result.clip!!
        assertEquals(listOf(0.0, 4.0, 8.0), starts(project))
        assertEquals(1, piece.effectStack.size)
        VocalClipEdit.nudgePiecePitch(project, piece, 5.0)
        VocalClipEdit.nudgePieceFormant(project, piece, 3.0)
        VocalClipEdit.setPieceDistortion(project, piece, 0.7f)
        VocalClipEdit.setPieceVolume(piece, 0.4f)
        val params = piece.effectStack.last().params
        assertEquals(5.0, params.pitchShift, 0.001)
        assertEquals(3.0, params.formantShift, 0.001)
        assertEquals(0.7f, params.distortionAmount, 0.001f)
        assertEquals(0.4f, piece.takeVolume, 0.001f)
        // Row and the other pieces did not change.
        assertEquals(rowPitch, project.vocalRows[0].params.pitchShift, 0.001)
        val others = project.vocalClips.filter { it !== piece }
        assertTrue(others.all { it.effectStack.isEmpty() })
        assertTrue(others.all { it.takeVolume == 1f })
        // Heard in export, still singing in its window.
        val audio = Engine.renderVocalStem(
            project, mapOf("vox.wav" to tone())
        )
        assertTrue(rmsWindow(audio, 0.55, 0.95) > 0.02)
    }

    @Test
    fun crossfadeOverlapsAndFadesBothWays() {
        val project = project()
        val clip = clipOn(project, durationSteps = 8.0)
        val next = clipOn(project, startStep = 8.0, name = "Next")
        val result = VocalClipEdit.crossfadeWithNext(project, clip, 0.25)
        assertTrue(result.ok)
        assertEquals(0.25, clip.fadeOutSec, 0.001)
        assertEquals(0.25, next.fadeInSec, 0.001)
        // Next pulled 2 steps earlier so they overlap.
        assertEquals(6.0, next.startStep(project), 0.001)
        val lonely = project()
        val only = clipOn(lonely)
        val none = VocalClipEdit.crossfadeWithNext(lonely, only, 0.25)
        assertFalse(none.ok)
        assertTrue(none.error!!.contains("no next part"))
    }

    @Test
    fun fadeGainShape() {
        assertEquals(1f, VocalClipEdit.fadeGain(0.5, 2.0, 0.0, 0.0), 0.001f)
        assertEquals(0f, VocalClipEdit.fadeGain(0.0, 2.0, 0.5, 0.0), 0.001f)
        assertEquals(0.5f, VocalClipEdit.fadeGain(0.25, 2.0, 0.5, 0.0), 0.001f)
        assertEquals(0.5f, VocalClipEdit.fadeGain(1.75, 2.0, 0.0, 0.5), 0.001f)
        assertEquals(0f, VocalClipEdit.fadeGain(-1.0, 2.0, 0.0, 0.0), 0.001f)
        assertEquals(0f, VocalClipEdit.fadeGain(3.0, 2.0, 0.0, 0.0), 0.001f)
    }

    @Test
    fun exportHearsDeleteAndFades() {
        val project = project()
        clipOn(project)
        VocalClipEdit.deleteSection(project, 0, 4.0, 8.0, false)
        val audio = Engine.renderVocalStem(
            project, mapOf("vox.wav" to tone())
        )
        // Steps 4-8 = 0.5-1.0 s: vocal gone there (only the
        // first piece's effect tail, decaying into the gap).
        val gap = rmsWindow(audio, 0.82, 0.98)
        val kept = rmsWindow(audio, 1.1, 1.4)
        assertTrue("gap $gap kept $kept", kept > gap * 3)

        val faded = project()
        val clip = clipOn(faded)
        VocalClipEdit.setFades(faded, clip, 1.0, 0.0)
        val fadedAudio = Engine.renderVocalStem(
            faded, mapOf("vox.wav" to tone())
        )
        val plain = project()
        clipOn(plain)
        val plainAudio = Engine.renderVocalStem(
            plain, mapOf("vox.wav" to tone())
        )
        assertTrue(
            rmsWindow(fadedAudio, 0.0, 0.25) <
                rmsWindow(plainAudio, 0.0, 0.25) * 0.6
        )
    }

    @Test
    fun saveLoadKeepsPiecesFadesAndOwnEffects() {
        val project = project()
        val clip = clipOn(project)
        val piece = VocalClipEdit.isolateSection(
            project, clip, 4.0, 8.0
        ).clip!!
        VocalClipEdit.nudgePiecePitch(project, piece, -4.0)
        VocalClipEdit.setFades(project, piece, 0.2, 0.3)
        VocalClipEdit.setPieceVolume(piece, 0.6f)
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(3, loaded.vocalClips.size)
        val loadedPiece = loaded.vocalClips
            .first { it.startStep(loaded) == 4.0 }
        assertEquals(0.2, loadedPiece.fadeInSec, 0.001)
        assertEquals(0.3, loadedPiece.fadeOutSec, 0.001)
        assertEquals(0.6f, loadedPiece.takeVolume, 0.001f)
        assertEquals(
            -4.0, loadedPiece.effectStack.last().params.pitchShift, 0.001
        )
        assertEquals(0.5, loadedPiece.trimStartSec, 0.001)
    }

    @Test
    fun oldSongWithoutFadesLoadsUnchanged() {
        val project = project()
        clipOn(project)
        val old = ProjectIO.save(project)
            .replace(Regex(", \"fadeIn\": [^,}]+"), "")
            .replace(Regex(", \"fadeOut\": [^,}]+"), "")
        val loaded = ProjectIO.load(old)
        val clip = loaded.vocalClips.first()
        assertEquals(0.0, clip.fadeInSec, 0.0)
        assertEquals(0.0, clip.fadeOutSec, 0.0)
        assertEquals(16.0, clip.durationSteps, 0.001)
        val audio = Engine.renderVocalStem(
            loaded, mapOf("vox.wav" to tone())
        )
        assertTrue(rmsWindow(audio, 0.1, 0.5) > 0.05)
    }

    @Test
    fun unknownLengthOldClipSplitsFromRecordingLength() {
        val project = project()
        val clip = clipOn(project, durationSteps = 0.0)
        val result = VocalClipEdit.splitAt(
            project, clip, 8.0, audioSec = 2.0
        )
        assertTrue(result.ok)
        assertEquals(8.0, clip.durationSteps, 0.001)
        assertEquals(8.0, result.clip!!.durationSteps, 0.001)
    }

    @Test
    fun comboCopyPasteEditDeleteThenMatchLayersBake() {
        val project = project()
        val clip = clipOn(project)
        val board = VocalClipEdit.cutSection(
            project, clip, 4.0, 8.0, closeGap = true
        ).clip
        val dropped = VocalClipEdit.pasteOverlay(
            project, board, 1, 16.0
        ).clip!!
        VocalClipEdit.nudgePiecePitch(project, dropped, 7.0)
        // Voice layers on the piece + bake its segment.
        VocalStacks.addLayer(dropped, VocalPreset.CLEAN)
        val segment = tone(0.5)
        val baked = VocalStacks.bakeStack(segment, dropped.effectStack)
        assertTrue(baked.isNotEmpty())
        assertTrue(baked.all { it.isFinite() })
        // Vocal Music Match runs over edited pieces, keeps them.
        val before = project.vocalClips.size
        VocalMusicMatch.apply(project)
        assertEquals(before, project.vocalClips.size)
        // Section Loop playback wraps and still hears vocals.
        project.loopRegionOn = true
        project.loopStartStep = 0
        project.loopEndStep = 16
        val session = RenderSession(
            project, mapOf("vox.wav" to tone())
        )
        session.mode = PlayMode.SONG
        session.loopRegionPlayback = true
        session.seekStep(0.0)
        var peak = 0f
        repeat(200) {
            val block = session.renderBlock(4096)
            for (s in block) {
                assertTrue(s.isFinite())
                if (kotlin.math.abs(s) > peak) peak = kotlin.math.abs(s)
            }
        }
        assertTrue(peak > 0.05f)
        assertTrue(session.playheadStep < 17.0)
    }

    @Test
    fun stressManyEditsStayBoundedAndRenderFinite() {
        val project = project()
        var clip = clipOn(project, durationSteps = 64.0)
        val random = Random(326)
        var board: VocalClip? = null
        repeat(300) {
            val rowClips = VocalGridRows.clipsOnRow(
                project, project.vocalRows[0]
            )
            if (rowClips.isEmpty()) {
                clip = clipOn(project, durationSteps = 32.0)
            } else {
                clip = rowClips[random.nextInt(rowClips.size)]
            }
            val start = clip.startStep(project)
            val length = VocalClipEdit.durationStepsOf(project, clip)
            val from = start + length * 0.25
            val to = start + length * 0.75
            when (random.nextInt(7)) {
                0 -> VocalClipEdit.splitAt(
                    project, clip, start + length / 2
                )
                1 -> board = VocalClipEdit.copySection(
                    project, clip, from, to
                ).clip ?: board
                2 -> VocalClipEdit.pasteInsert(
                    project, board, 0, start
                )
                3 -> VocalClipEdit.pasteOverwrite(
                    project, board, 0, start
                )
                4 -> VocalClipEdit.pasteOverlay(
                    project, board, 1, start
                )
                5 -> VocalClipEdit.deleteSection(
                    project, 0, from, to, random.nextBoolean()
                )
                else -> {
                    val piece = VocalClipEdit.isolateSection(
                        project, clip, from, to
                    ).clip
                    if (piece != null) {
                        VocalClipEdit.nudgePiecePitch(
                            project, piece, 1.0
                        )
                        VocalClipEdit.setFades(
                            project, piece, 0.1, 0.1
                        )
                    }
                }
            }
            assertTrue(
                project.vocalClips.size <= VocalClipEdit.MAX_BLOCKS
            )
            for (c in project.vocalClips) {
                assertTrue(c.startStep(project) >= 0.0)
                assertTrue(
                    VocalClipEdit.durationStepsOf(project, c) > 0.0
                )
                assertTrue(c.trimStartSec >= 0.0)
            }
        }
        // Pattern never touched by any of it.
        assertEquals(1, project.patterns[0].channels[0].notes.size)
        val audio = Engine.renderVocalStem(
            project, mapOf("vox.wav" to tone(8.0))
        )
        assertTrue(audio.all { it.isFinite() })
        // And it all survives save/load.
        val loaded = ProjectIO.load(ProjectIO.save(project))
        assertEquals(project.vocalClips.size, loaded.vocalClips.size)
    }

    @Test
    fun gridPanelCarriesClipEditControl() {
        assertTrue("voiceClipEdit" in GridVocalPanel.CONTROLS)
        assertNull(null)
    }
}
