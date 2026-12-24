package com.bunny.cryptwave

import com.bunny.cryptwave.engine.Engine
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.rmsOf
import com.bunny.cryptwave.ui.KeyboardLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bunny's A16 keyboard/status bug + per-sound volume + scroll law:
 * keys guaranteed height, panel minimums, scroll never auto-jumps,
 * every sound (and every block) keeps its own saved volume.
 */
class KeyboardLayoutTest {

    @Test
    fun keysTabKeyboardGuaranteedHeight() {
        assertEquals(280, KeyboardLayout.keysTabKeyboardHeightDp(landscape = false))
        assertEquals(150, KeyboardLayout.keysTabKeyboardHeightDp(landscape = true))
        assertTrue(KeyboardLayout.keysTabKeyboardHeightDp(false) > 0)
        assertTrue(KeyboardLayout.keysTabKeyboardHeightDp(true) > 0)
    }

    @Test
    fun keysTabFitsShortPhoneContentBothRotations() {
        // V3.4 regression: full record bar + 4 rows above the keys
        // pushed the piano off Bunny's A16 screen. Compact rows only.
        assertTrue(KeyboardLayout.keysTabFitsContent(470, landscape = false))
        assertTrue(KeyboardLayout.keysTabFitsContent(297, landscape = true))
        assertTrue(KeyboardLayout.keysTabAboveKeyboardDp(false) <= 190)
        assertTrue(KeyboardLayout.keysTabAboveKeyboardDp(true) <= 140)
    }

    @Test
    fun synthFirstScreenFitsA16BothRotations() {
        // 3.31 (Bunny A16): picker + all five record/play buttons
        // fixed above the keys; keys fitted, never off the bottom;
        // transport/tabs/status chrome counted; scroll peek kept
        // so sliders below stay reachable.
        assertEquals(218, KeyboardLayout.synthAboveKeyboardDp(false))
        assertEquals(98, KeyboardLayout.synthAboveKeyboardDp(true))
        assertEquals(36, KeyboardLayout.synthPerformanceStripDp(false))
        assertEquals(32, KeyboardLayout.synthPerformanceStripDp(true))
        assertEquals(292, KeyboardLayout.synthNonKeyDp(false))
        assertEquals(168, KeyboardLayout.synthNonKeyDp(true))
        assertEquals(198, KeyboardLayout.synthChromeDp(false))
        assertEquals(110, KeyboardLayout.synthChromeDp(true))
        // A16 portrait, usable window 700..800dp: content is
        // window - 198 chrome; default 280dp keys shrink to fit.
        assertEquals(
            210, KeyboardLayout.synthKeyHeightForWindowDp(700, false, 280)
        )
        assertEquals(
            240, KeyboardLayout.synthKeyHeightForWindowDp(730, false, 280)
        )
        assertEquals(
            280, KeyboardLayout.synthKeyHeightForWindowDp(800, false, 280)
        )
        // Even the tallest remembered choice fits the short window.
        assertEquals(
            210, KeyboardLayout.synthKeyHeightForWindowDp(700, false, 340)
        )
        // A16 landscape, usable height 360dp (411dp at the wider
        // density): content 250/301, default 140dp keys shrink.
        assertEquals(
            82, KeyboardLayout.synthKeyHeightForWindowDp(360, true, 140)
        )
        assertEquals(
            133, KeyboardLayout.synthKeyHeightForWindowDp(411, true, 140)
        )
        assertEquals(
            82, KeyboardLayout.synthKeyHeightForWindowDp(360, true, 180)
        )
        // Header + record + keys + strip + peek <= content, and
        // keys stay playable, across the whole A16 range.
        for (window in 700..800 step 10) {
            val content = window - KeyboardLayout.synthChromeDp(false)
            assertTrue(
                "portrait window $window",
                KeyboardLayout.synthKeysFitContent(content, false, 280)
            )
            assertTrue(
                KeyboardLayout.synthKeyHeightForContentDp(
                    content, false, 280
                ) >= 190
            )
        }
        for (window in 360..411 step 5) {
            val content = window - KeyboardLayout.synthChromeDp(true)
            assertTrue(
                "landscape window $window",
                KeyboardLayout.synthKeysFitContent(content, true, 140)
            )
            assertTrue(
                KeyboardLayout.synthKeyHeightForContentDp(
                    content, true, 140
                ) >= 80
            )
        }
        // Extra room goes to the scroll area, not past preference.
        assertEquals(
            280, KeyboardLayout.synthKeyHeightForContentDp(900, false, 280)
        )
        assertEquals(
            140, KeyboardLayout.synthKeyHeightForContentDp(600, true, 140)
        )
    }

    @Test
    fun synthFitsScreenshotChromeEstimate() {
        // A16 screenshots: whole chrome+tabs ~340dp portrait
        // (menu+BPM hide on Synth, saving ~118dp, so ~222dp).
        // Usable 730 -> content 508 -> keys 216dp, in Bunny's
        // 180-230dp target; usable 700 -> keys 186dp, still whole.
        assertEquals(
            216, KeyboardLayout.synthKeyHeightForContentDp(508, false, 280)
        )
        assertEquals(
            186, KeyboardLayout.synthKeyHeightForContentDp(478, false, 280)
        )
        assertTrue(KeyboardLayout.synthKeysFitContent(508, false, 280))
        assertTrue(KeyboardLayout.synthKeysFitContent(478, false, 280))
    }

    @Test
    fun keyLabelsLettersOctaveOnCSharpsOnBlack() {
        // White keys: letter, octave number on every C.
        assertEquals("C4", KeyboardLayout.keyLabel(60))
        assertEquals("D", KeyboardLayout.keyLabel(62))
        assertEquals("E", KeyboardLayout.keyLabel(64))
        assertEquals("F", KeyboardLayout.keyLabel(65))
        assertEquals("G", KeyboardLayout.keyLabel(67))
        assertEquals("A", KeyboardLayout.keyLabel(69))
        assertEquals("B", KeyboardLayout.keyLabel(71))
        assertEquals("C5", KeyboardLayout.keyLabel(72))
        assertEquals("C3", KeyboardLayout.keyLabel(48))
        // Black keys: sharp names.
        assertEquals("C#", KeyboardLayout.keyLabel(61))
        assertEquals("D#", KeyboardLayout.keyLabel(63))
        assertEquals("F#", KeyboardLayout.keyLabel(66))
        assertEquals("G#", KeyboardLayout.keyLabel(68))
        assertEquals("A#", KeyboardLayout.keyLabel(70))
        assertTrue(KeyboardLayout.isBlackKeyLabel(61))
        assertTrue(!KeyboardLayout.isBlackKeyLabel(60))
        // Label size fits the key: wide keys cap, narrow shrink,
        // very narrow rotate instead of overflowing.
        assertEquals(
            17f, KeyboardLayout.keyLabelSizeSp(51f, false), 0.01f
        )
        assertEquals(
            13f, KeyboardLayout.keyLabelSizeSp(32f, true), 0.01f
        )
        assertTrue(KeyboardLayout.keyLabelSizeSp(20f, true) in 12f..13f)
        assertTrue(!KeyboardLayout.keyLabelNeedsRotation(32f, false))
        assertTrue(!KeyboardLayout.keyLabelNeedsRotation(20f, true))
        assertTrue(KeyboardLayout.keyLabelNeedsRotation(11f, true))
        assertTrue(KeyboardLayout.keyLabelNeedsRotation(14f, false))
        // Whole keys fill the width: no cropped partial key.
        assertEquals(11, KeyboardLayout.synthVisibleWhiteKeys(11, 1.0f))
        assertEquals(8, KeyboardLayout.synthVisibleWhiteKeys(11, 1.4f))
        assertEquals(7, KeyboardLayout.synthVisibleWhiteKeys(11, 1.6f))
        assertEquals(18, KeyboardLayout.synthVisibleWhiteKeys(11, 0.6f))
    }

    @Test
    fun panelHeightMinimumsHoldOnShortScreens() {
        // A16-ish portrait and a very short landscape window.
        for ((root, landscape) in listOf(800 to false, 700 to false, 360 to true, 300 to true)) {
            for (fraction in listOf(1.0 / 3.0, 0.5, 1.0)) {
                val panel = KeyboardLayout.panelHeightDp(root, fraction, landscape)
                val header = KeyboardLayout.panelHeaderHeightDp(landscape)
                assertTrue(
                    "panel $panel < header+180 for root=$root f=$fraction land=$landscape",
                    panel >= header + if (landscape) KeyboardLayout.PANEL_EXTRA_MIN_LANDSCAPE_DP else KeyboardLayout.PANEL_EXTRA_MIN_DP
                )
                assertTrue(
                    "keys below 160 for root=$root f=$fraction land=$landscape",
                    KeyboardLayout.panelKeyboardHeightDp(panel, landscape) >=
                        if (landscape) 150 else KeyboardLayout.PANEL_KEYBOARD_MIN_DP
                )
                assertTrue("panel taller than root", panel <= maxOf(root, header + 180))
            }
        }
    }

    @Test
    fun panelFractionsScaleWithScreen() {
        val third = KeyboardLayout.panelHeightDp(900, 1.0 / 3.0, false)
        val half = KeyboardLayout.panelHeightDp(900, 0.5, false)
        val full = KeyboardLayout.panelHeightDp(900, 1.0, false)
        assertEquals(370, third) // min header(190: tabs+controls+row picker)+180 beats 300
        assertEquals(450, half)
        assertEquals(776, full) // 900 - 124 reserve
        assertTrue(third < half && half < full)
    }

    @Test
    fun scrollStaysExactlyWhereLeft() {
        // Same content: position is untouched, never reset to top.
        assertEquals(0, KeyboardLayout.clampScroll(0, 1000))
        assertEquals(640, KeyboardLayout.clampScroll(640, 1000))
        assertEquals(1000, KeyboardLayout.clampScroll(1000, 1000))
        // Content genuinely shorter (rotation): clamp to the new end,
        // not to 0.
        assertEquals(300, KeyboardLayout.clampScroll(640, 300))
        assertEquals(0, KeyboardLayout.clampScroll(640, 0))
        assertEquals(0, KeyboardLayout.clampScroll(-50, 300))
    }

    @Test
    fun volumePercentGainRoundTrip() {
        assertEquals(0f, KeyboardLayout.volumePercentToGain(0), 0.0001f)
        assertEquals(0.85f, KeyboardLayout.volumePercentToGain(85), 0.0001f)
        assertEquals(1.0f, KeyboardLayout.volumePercentToGain(100), 0.0001f)
        assertEquals(85, KeyboardLayout.volumeGainToPercent(0.85f))
        assertEquals(0, KeyboardLayout.volumeGainToPercent(0f))
        assertEquals(100, KeyboardLayout.volumeGainToPercent(1.0f))
    }

    private fun kickProject(channelVolume: Float, blockVelocity: Float): Project {
        val project = Project(bpm = 140.0)
        val kick = project.patterns[0].channel(InstrumentId.KICK)
        kick.volume = channelVolume
        kick.notes.add(NoteEvent(0.0, 1.0, 36, blockVelocity))
        return project
    }

    @Test
    fun perSoundVolumeChangesThatSoundOnly() {
        val loud = rmsOf(Engine.renderPatternLoop(kickProject(1.0f, 1.0f), 0, 1))
        val quiet = rmsOf(Engine.renderPatternLoop(kickProject(0.25f, 1.0f), 0, 1))
        val silent = rmsOf(Engine.renderPatternLoop(kickProject(0.0f, 1.0f), 0, 1))
        println("per-sound volume rms loud=$loud quiet=$quiet silent=$silent")
        assertTrue("loud kick silent rms=$loud", loud > 0.01)
        assertTrue("quarter volume not quieter: $quiet vs $loud", quiet < loud * 0.6)
        assertTrue("zero volume still audible rms=$silent", silent < 0.0005)
    }

    @Test
    fun perBlockVolumeChangesThatBlockOnly() {
        val loud = rmsOf(Engine.renderPatternLoop(kickProject(1.0f, 1.0f), 0, 1))
        val quiet = rmsOf(Engine.renderPatternLoop(kickProject(1.0f, 0.25f), 0, 1))
        println("per-block volume rms loud=$loud quiet=$quiet")
        assertTrue("block quarter volume not quieter: $quiet vs $loud", quiet < loud * 0.6)
    }

    @Test
    fun volumesSavedWithSong() {
        val project = kickProject(0.37f, 0.42f)
        project.patterns[0].channel(InstrumentId.SNARE).volume = 0.91f
        val loaded = ProjectIO.load(ProjectIO.save(project))
        val kick = loaded.patterns[0].channel(InstrumentId.KICK)
        assertEquals(0.37f, kick.volume, 0.0001f)
        assertEquals(0.42f, kick.notes[0].velocity, 0.0001f)
        assertEquals(
            0.91f,
            loaded.patterns[0].channel(InstrumentId.SNARE).volume,
            0.0001f
        )
    }
}
