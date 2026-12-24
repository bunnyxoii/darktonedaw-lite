package com.bunny.cryptwave

import com.bunny.cryptwave.ui.KeyboardLayout
import com.bunny.cryptwave.ui.KeyboardSeparation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardSeparationTest {
    @Test fun popUpOpensOnSideSheIsOn() {
        assertEquals(KeyboardSeparation.Side.SYNTH,
            KeyboardSeparation.defaultSide(onSynthTab = true, synthRecording = false))
        assertEquals(KeyboardSeparation.Side.SYNTH,
            KeyboardSeparation.defaultSide(onSynthTab = false, synthRecording = true))
        assertEquals(KeyboardSeparation.Side.KEYS,
            KeyboardSeparation.defaultSide(onSynthTab = false, synthRecording = false))
    }
    @Test fun onlySelectedSideSounds() {
        assertTrue(KeyboardSeparation.panelCanSound(
            KeyboardSeparation.Side.SYNTH, KeyboardSeparation.Side.SYNTH))
        assertFalse(KeyboardSeparation.panelCanSound(
            KeyboardSeparation.Side.SYNTH, KeyboardSeparation.Side.KEYS))
        assertFalse(KeyboardSeparation.panelCanSound(
            KeyboardSeparation.Side.KEYS, KeyboardSeparation.Side.SYNTH))
    }
    @Test fun inlineKeyboardsOnlyOnOwnTab() {
        assertTrue(KeyboardSeparation.inlineCanSound(
            KeyboardSeparation.Side.SYNTH, onSynthTab = true, onKeysTab = false))
        assertFalse(KeyboardSeparation.inlineCanSound(
            KeyboardSeparation.Side.SYNTH, onSynthTab = false, onKeysTab = true))
        assertTrue(KeyboardSeparation.inlineCanSound(
            KeyboardSeparation.Side.KEYS, onSynthTab = false, onKeysTab = true))
        assertFalse(KeyboardSeparation.inlineCanSound(
            KeyboardSeparation.Side.KEYS, onSynthTab = true, onKeysTab = false))
    }
    @Test fun bothPanelsGuaranteeKeyHeight() {
        assertTrue(KeyboardLayout.PANEL_KEYBOARD_MIN_DP >= 160)
        assertTrue(KeyboardLayout.keysTabKeyboardHeightDp(false) >= 280)
    }
}
