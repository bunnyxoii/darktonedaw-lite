package com.bunny.cryptwave

import com.bunny.cryptwave.ui.KeyboardLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 3.38 Key Height toggle (Bunny: a button to adjust the height
 * of the synth keys, full or 2/3 size). Full must be the fitted
 * height exactly as before; 2/3 must be two thirds of that same
 * fitted height on every screen; black keys stay in proportion;
 * note letters stay readable; the choice is remembered, with
 * Full as the never-saved default.
 */
class KeyHeight338Test {

    @Test
    fun fullIsTheFittedHeightUnchanged() {
        // A16 portrait/landscape fitted heights from the 3.31
        // first-screen fit, plus the plain defaults.
        for (full in listOf(280, 240, 216, 210, 186, 140, 133, 82)) {
            assertEquals(
                full,
                KeyboardLayout.synthKeyHeightToggleDp(full, twoThirds = false)
            )
        }
        // Through the real fit: window 730 portrait, 411 landscape.
        assertEquals(
            240,
            KeyboardLayout.synthKeyHeightToggleDp(
                KeyboardLayout.synthKeyHeightForWindowDp(730, false, 280),
                twoThirds = false
            )
        )
        assertEquals(
            133,
            KeyboardLayout.synthKeyHeightToggleDp(
                KeyboardLayout.synthKeyHeightForWindowDp(411, true, 140),
                twoThirds = false
            )
        )
    }

    @Test
    fun twoThirdsIsTwoThirdsOfFull() {
        assertEquals(187, KeyboardLayout.synthKeyHeightToggleDp(280, true))
        assertEquals(160, KeyboardLayout.synthKeyHeightToggleDp(240, true))
        assertEquals(140, KeyboardLayout.synthKeyHeightToggleDp(210, true))
        assertEquals(124, KeyboardLayout.synthKeyHeightToggleDp(186, true))
        assertEquals(93, KeyboardLayout.synthKeyHeightToggleDp(140, true))
        assertEquals(55, KeyboardLayout.synthKeyHeightToggleDp(82, true))
        for (full in 56..340 step 7) {
            val two = KeyboardLayout.synthKeyHeightToggleDp(full, true)
            assertTrue(
                "full=$full two=$two",
                abs(two - full * 2.0 / 3.0) <= 0.51
            )
            assertTrue(two < full)
        }
    }

    @Test
    fun twoThirdsFreesRoomAndStillFitsFirstScreen() {
        // Portrait content 508 (A16 estimate): full keys 216,
        // 2/3 keys 144, and the 72dp freed goes to the scroll
        // area below — first screen still fits, nothing overlaps.
        val content = 508
        val full = KeyboardLayout.synthKeyHeightForContentDp(
            content, false, 280
        )
        val two = KeyboardLayout.synthKeyHeightToggleDp(full, true)
        assertEquals(216, full)
        assertEquals(144, two)
        assertTrue(
            KeyboardLayout.synthNonKeyDp(false) + two <= content
        )
        assertEquals(72, full - two)
        // Landscape short window too.
        val landContent = 411 - KeyboardLayout.synthChromeDp(true)
        val landFull = KeyboardLayout.synthKeyHeightForContentDp(
            landContent, true, 140
        )
        val landTwo = KeyboardLayout.synthKeyHeightToggleDp(landFull, true)
        assertTrue(
            KeyboardLayout.synthNonKeyDp(true) + landTwo <= landContent
        )
        assertTrue(landTwo >= 80)
    }

    @Test
    fun blackKeysStayInProportion() {
        for (full in listOf(280, 216, 140, 93, 82)) {
            val two = KeyboardLayout.synthKeyHeightToggleDp(full, true)
            val blackFull = KeyboardLayout.blackKeyHeightDp(full)
            val blackTwo = KeyboardLayout.blackKeyHeightDp(two)
            // Same fraction of the white height in both sizes.
            assertTrue(
                "full=$full black=$blackFull",
                abs(blackFull - full * 0.62) <= 0.51
            )
            assertTrue(
                "two=$two black=$blackTwo",
                abs(blackTwo - two * 0.62) <= 0.51
            )
            assertTrue(blackTwo < blackFull)
            // Black key still leaves white key showing below it.
            assertTrue(blackTwo < two)
        }
        assertEquals(
            0.62f, KeyboardLayout.BLACK_KEY_HEIGHT_FRACTION, 0.0001f
        )
    }

    @Test
    fun noteLettersStayReadableAtTwoThirds() {
        // Label size is chosen from key WIDTH, which the toggle
        // does not change: 11 white keys across a ~348dp synth
        // column = ~31.6dp white, ~19.6dp black. Same readable
        // size, no rotation needed, in Full and 2/3 alike.
        val whiteSize = KeyboardLayout.keyLabelSizeSp(31.6f, black = false)
        val blackSize = KeyboardLayout.keyLabelSizeSp(19.6f, black = true)
        assertTrue("white label $whiteSize", whiteSize >= 17f - 0.01f)
        assertTrue("black label $blackSize", blackSize >= 12f)
        assertFalse(KeyboardLayout.keyLabelNeedsRotation(31.6f, false))
        assertFalse(KeyboardLayout.keyLabelNeedsRotation(19.6f, true))
        // And the letters themselves are unchanged.
        assertEquals("C4", KeyboardLayout.keyLabel(60))
        assertEquals("C#", KeyboardLayout.keyLabel(61))
    }

    @Test
    fun toggleWordsAndRememberedChoice() {
        assertEquals(
            "Key Height: Full",
            KeyboardLayout.synthKeyHeightToggleLabel(twoThirds = false)
        )
        assertEquals(
            "Key Height: 2/3",
            KeyboardLayout.synthKeyHeightToggleLabel(twoThirds = true)
        )
        // Never saved -> Full (current look unchanged by default).
        assertFalse(KeyboardLayout.synthKeyHeightTwoThirdsFromSaved(null))
        // Saved choice comes back exactly, across restarts.
        assertTrue(KeyboardLayout.synthKeyHeightTwoThirdsFromSaved(true))
        assertFalse(KeyboardLayout.synthKeyHeightTwoThirdsFromSaved(false))
    }

    @Test
    fun popupKeysFollowSameToggle() {
        assertEquals(
            1f, KeyboardLayout.synthPopupKeyHeightFraction(false), 0.0001f
        )
        assertEquals(
            2f / 3f,
            KeyboardLayout.synthPopupKeyHeightFraction(true),
            0.0001f
        )
    }
}
