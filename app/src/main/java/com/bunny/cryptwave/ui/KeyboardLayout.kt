package com.bunny.cryptwave.ui

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure layout math for the Keys tab and the pop-up keyboard panel.
 *
 * Bunny's Galaxy A16 bug: the Keys tab put fixed control rows, pads and a
 * hint above a *weighted* KeyboardView, so on a short content area the
 * fixed rows ate everything and the piano keys collapsed to 0 height.
 * The fix guarantees the keyboard a fixed height first and lets the rest
 * scroll below it. The pop-up panel likewise guarantees a minimum
 * header + keys height instead of animating up from 0 via post{}, and
 * its Size controls sit first in the strip, never buried in scroll.
 *
 * All values are in dp so this is unit-testable without Android views.
 */
object KeyboardLayout {

    /** Guaranteed piano-key height on the Keys tab. */
    fun keysTabKeyboardHeightDp(landscape: Boolean): Int =
        if (landscape) 150 else 280

    /**
     * V3.4 (Bunny device: "Keys don't work in StaticBlack DAW"): the Keys tab
     * stacked the full Record bar (~300dp) + channel/volume/octave/scale
     * rows (~240dp) above a 300dp keyboard — over 800dp in a ~470dp
     * content area, so the piano was pushed off the bottom of the
     * screen. Only compact rows may sit above the keys now; everything
     * else scrolls below. Budget: record button+row picker, one
     * channel row, then the keys — must fit a short phone content area.
     */
    fun keysTabAboveKeyboardDp(landscape: Boolean): Int =
        if (landscape) 140 else 190

    /** Above-keys rows + keys must fit the content area, both rotations. */
    fun keysTabFitsContent(contentHeightDp: Int, landscape: Boolean): Boolean =
        keysTabAboveKeyboardDp(landscape) + keysTabKeyboardHeightDp(landscape) <=
            contentHeightDp

    /**
     * Control-strip height above the panel keys: tabs row + controls
     * row + row-picker row in portrait; one strip row + row-picker
     * row in landscape. The picker is part of the header so the keys
     * below it keep their guaranteed minimum.
     */
    fun panelHeaderHeightDp(landscape: Boolean): Int =
        if (landscape) 128 else 190

    /** The panel keys never get less than this, whatever the fraction says. */
    const val PANEL_KEYBOARD_MIN_DP = 160

    /** Whole panel never gets less than header + this (portrait). */
    const val PANEL_EXTRA_MIN_DP = 180

    /** Landscape panel minimum extra: shorter screen, keys still >=150. */
    const val PANEL_EXTRA_MIN_LANDSCAPE_DP = 150

    /**
     * Pop-up panel height for a size fraction (1/3, 1/2, or 1.0 = Full).
     * Full leaves [fullReserveDp] for the transport/tab bars above it.
     * The result is at least header + [PANEL_EXTRA_MIN_DP] (so the keys
     * keep >= [PANEL_KEYBOARD_MIN_DP]) and never taller than the root.
     */
    fun panelHeightDp(
        rootHeightDp: Int,
        fraction: Double,
        landscape: Boolean,
        fullReserveDp: Int = 124
    ): Int {
        val header = panelHeaderHeightDp(landscape)
        val minimum = header + if (landscape) PANEL_EXTRA_MIN_LANDSCAPE_DP else PANEL_EXTRA_MIN_DP
        val wanted = if (fraction >= 0.99) {
            rootHeightDp - fullReserveDp
        } else {
            (rootHeightDp * fraction).roundToInt()
        }
        return max(wanted, minimum).coerceAtMost(max(rootHeightDp, minimum))
    }

    /** Height left for the keys inside a panel of [panelHeightDp]. */
    fun panelKeyboardHeightDp(panelHeightDp: Int, landscape: Boolean): Int =
        max(panelHeightDp - panelHeaderHeightDp(landscape), PANEL_KEYBOARD_MIN_DP)

    /**
     * Clamp a saved scroll position into the range a rebuilt view can
     * actually scroll. Scroll/selection stay exactly where Bunny left
     * them across menus, dialogs, adjustments and rotation — manual
     * scrolling only, never an auto-jump to the top. The only change
     * allowed is clamping when the new content is genuinely shorter.
     */
    fun clampScroll(saved: Int, maxScroll: Int): Int =
        saved.coerceIn(0, max(maxScroll, 0))

    /**
     * Per-sound volume: slider percent (0..150) to the gain stored on a
     * channel/block. 100% = the sound's normal level; every sound keeps
     * its own value, saved with the project.
     */
    fun volumePercentToGain(percent: Int): Float =
        percent.coerceIn(0, 150) / 100f

    fun volumeGainToPercent(gain: Float): Int =
        (gain.coerceIn(0f, 1.5f) * 100f).roundToInt()

    // ---- V3.8 synth key sizes: height / width / count, remembered,
    // guaranteed visible in both rotations. The size controls sit
    // in the Keys section right below the keys, and the height is
    // clamped per rotation so picker + keys + bend/mod strip fit a
    // short phone content area with scroll room left below.
    fun synthKeyHeightRangeDp(landscape: Boolean): IntRange =
        if (landscape) 110..180 else 180..340

    fun synthDefaultKeyHeightDp(landscape: Boolean): Int =
        if (landscape) 140 else 280

    fun clampSynthKeyHeightDp(requestedDp: Int, landscape: Boolean): Int =
        requestedDp.coerceIn(synthKeyHeightRangeDp(landscape))

    // ---- 3.38 key-height toggle (Bunny: a button to adjust the
    // height of the synth keys, full or 2/3 size). Full is the
    // fitted height exactly as before; 2/3 is two thirds of that
    // same fitted height, applied AFTER the first-screen fit so
    // the ratio is true on every screen and rotation. The freed
    // room goes to the scroll area below the keys. Black keys
    // stay the same fraction of the key height, so they shrink
    // in proportion and hit-testing matches the drawing.
    /** Black-key height as a fraction of the white-key height. */
    const val BLACK_KEY_HEIGHT_FRACTION = 0.62f

    fun synthKeyHeightToggleDp(fullHeightDp: Int, twoThirds: Boolean): Int =
        if (!twoThirds) fullHeightDp
        else max((fullHeightDp * 2.0 / 3.0).roundToInt(), 1)

    /** Black-key height for a key height, same proportion always. */
    fun blackKeyHeightDp(keyHeightDp: Int): Int =
        (keyHeightDp * BLACK_KEY_HEIGHT_FRACTION).roundToInt()

    /** The toggle button words, plain: what size the keys are now. */
    fun synthKeyHeightToggleLabel(twoThirds: Boolean): String =
        if (twoThirds) "Key Height: 2/3" else "Key Height: Full"

    /**
     * Restore the saved toggle: nothing saved yet (null) means
     * Full, the look she already knows; a saved choice comes
     * back exactly as she left it across restarts.
     */
    fun synthKeyHeightTwoThirdsFromSaved(saved: Boolean?): Boolean =
        saved ?: false

    // Pop-up synth keys follow the same toggle: spacer weight
    // above and below the keys in the panel column. Full = no
    // spacers (fraction 1); 2/3 = keys 1 of 1.5 total weight.
    const val SYNTH_POPUP_KEY_WEIGHT = 1f
    const val SYNTH_POPUP_SPACER_WEIGHT = 0.25f

    fun synthPopupKeyHeightFraction(twoThirds: Boolean): Float =
        if (!twoThirds) 1f
        else SYNTH_POPUP_KEY_WEIGHT /
            (SYNTH_POPUP_KEY_WEIGHT + 2f * SYNTH_POPUP_SPACER_WEIGHT)

    // ---- 3.31 synth first screen (Bunny A16: record buttons were
    // buried in scroll under the keys and the keys ran off the
    // bottom). Picker + ALL record/play buttons are now fixed
    // ABOVE the keys, compact; sliders scroll below. Every row
    // height below includes its 3dp top+bottom margins, and
    // MainActivity builds exactly these heights, so this math is
    // the real layout, not an estimate.
    //
    // Portrait rows: pad 6 + Browse 42 + Now 22 (one line) +
    // Prev/Next/Random/Save 42 + two big red toggles (Record My
    // Synth Keys / Record Keys to Grid) 52 + Play Synth Songs /
    // Over Grid / Everything compact row 54.
    // Landscape (wide, short): pad 6 + one picker row 44 (Browse +
    // Now + Prev/Next/Random/Save) + one record row 48 (all five).
    fun synthAboveKeyboardDp(landscape: Boolean): Int =
        if (landscape) 98 else 218

    /** Pitch-bend / mod / sustain strip directly under the keys. */
    fun synthPerformanceStripDp(landscape: Boolean): Int =
        if (landscape) 32 else 36

    /** Keyboard top+bottom margins inside the synth column. */
    fun synthKeyMarginsDp(): Int = 6

    /**
     * Visible slice of the scroll area under the strip, reserved
     * in the fit math so the sliders below are always reachable
     * by scrolling that slice (never a 0-height scroll trap).
     */
    fun synthScrollPeekDp(landscape: Boolean): Int =
        if (landscape) 32 else 32

    /** Everything on the synth first screen except the keys. */
    fun synthNonKeyDp(landscape: Boolean): Int =
        synthAboveKeyboardDp(landscape) + synthKeyMarginsDp() +
            synthPerformanceStripDp(landscape) +
            synthScrollPeekDp(landscape)

    /**
     * Chrome above/below the synth content area, counted in the
     * fit: transport + tab bar (+ status row in portrait). The
     * menu bar and BPM row hide on the Synth tab (like the DJ
     * tab hides chrome) so the keys get that room; they return
     * on every other tab. Landscape already has no menu/BPM/
     * status rows.
     */
    fun synthChromeDp(landscape: Boolean): Int =
        if (landscape) 110 else 198

    /** Smallest fitted key height; below this the screen is unusable anyway. */
    const val SYNTH_KEY_MIN_FIT_DP = 56

    /**
     * Fitted synth key height for a real content height: the
     * remembered preference, shrunk when the screen is short so
     * picker + record + keys + strip + scroll peek always fit
     * the first screen. Never grows past the preference (extra
     * room goes to the scroll area below).
     */
    fun synthKeyHeightForContentDp(
        contentHeightDp: Int, landscape: Boolean, requestedHeightDp: Int
    ): Int {
        val available = contentHeightDp - synthNonKeyDp(landscape)
        val preferred = clampSynthKeyHeightDp(requestedHeightDp, landscape)
        return available.coerceIn(SYNTH_KEY_MIN_FIT_DP, preferred)
            .coerceAtMost(max(available, SYNTH_KEY_MIN_FIT_DP))
    }

    /** Fitted height from the whole usable window (chrome counted). */
    fun synthKeyHeightForWindowDp(
        windowHeightDp: Int, landscape: Boolean, requestedHeightDp: Int
    ): Int = synthKeyHeightForContentDp(
        windowHeightDp - synthChromeDp(landscape),
        landscape, requestedHeightDp
    )

    fun synthKeysFitContent(
        contentHeightDp: Int, landscape: Boolean, requestedHeightDp: Int
    ): Boolean = synthNonKeyDp(landscape) +
        synthKeyHeightForContentDp(
            contentHeightDp, landscape, requestedHeightDp
        ) <= contentHeightDp

    /** White-key counts Bunny can pick for the synth keys. */
    val SYNTH_WHITE_KEY_COUNTS = listOf(7, 10, 11, 14, 21)

    fun clampSynthWhiteKeyCount(count: Int): Int =
        SYNTH_WHITE_KEY_COUNTS.minByOrNull { kotlin.math.abs(it - count) } ?: 11

    fun clampSynthKeyWidthScale(scale: Float): Float =
        scale.coerceIn(0.6f, 1.8f)

    // ---- Key labels (Bunny, Dec 20: label the keys with the
    // note letter). White keys: letter, with the octave number
    // on every C (C4, C5...). Black keys: sharp name (C#, D#...).
    // Size shrinks to fit the key width; very narrow keys rotate
    // the label up the key instead of overflowing.
    private val KEY_LABEL_NAMES = listOf(
        "C", "C#", "D", "D#", "E", "F",
        "F#", "G", "G#", "A", "A#", "B"
    )

    fun keyLabel(midi: Int): String {
        val pc = ((midi % 12) + 12) % 12
        val name = KEY_LABEL_NAMES[pc]
        // Octave number on C only (MIDI 60 = C4), like a piano.
        return if (pc == 0) name + (midi / 12 - 1) else name
    }

    fun isBlackKeyLabel(midi: Int): Boolean {
        val pc = ((midi % 12) + 12) % 12
        return pc == 1 || pc == 3 || pc == 6 || pc == 8 || pc == 10
    }

    /**
     * Label text size (sp) that fits a key [keyWidthDp] wide:
     * two bold characters need about 1.24x the text size, plus
     * breathing room. White keys cap at 17sp, black at 13sp.
     */
    fun keyLabelSizeSp(keyWidthDp: Float, black: Boolean): Float {
        val cap = if (black) 13f else 17f
        val fitted = (keyWidthDp - 4f) / 1.24f
        return fitted.coerceIn(5f, cap)
    }

    /** Below ~9sp horizontal text is unreadable: run it up the key. */
    fun keyLabelNeedsRotation(keyWidthDp: Float, black: Boolean): Boolean =
        keyLabelSizeSp(keyWidthDp, black) < 9f

    /**
     * Whole white keys visible at a width scale. The keyboard
     * always fills its width with exactly this many WHOLE keys
     * (Bunny A16 screenshot: the rightmost key was cropped
     * mid-key). Wider keys = fewer whole keys; narrower keys =
     * more whole keys. Never a partial key at the edge.
     */
    fun synthVisibleWhiteKeys(count: Int, widthScale: Float): Int {
        val visible = (clampSynthWhiteKeyCount(count) /
            clampSynthKeyWidthScale(widthScale)).roundToInt()
        return visible.coerceIn(4, 35)
    }
}

/**
 * Keys vs Synth separation (Bunny: totally separate; the keyboard
 * works for both but only for the one it is on).
 */
object KeyboardSeparation {
    enum class Side { KEYS, SYNTH }
    /** Pop-up opens as Synth only on the Synth tab or mid synth take. */
    fun opensAsSynth(onSynthTab: Boolean, synthRecording: Boolean): Boolean =
        onSynthTab || synthRecording
    fun defaultSide(onSynthTab: Boolean, synthRecording: Boolean): Side =
        if (opensAsSynth(onSynthTab, synthRecording)) Side.SYNTH else Side.KEYS
    /** A pop-up keyboard may sound only its selected side. */
    fun panelCanSound(selected: Side, sounding: Side): Boolean =
        selected == sounding
    /** Inline tab keyboards sound only on their own tab. */
    fun inlineCanSound(side: Side, onSynthTab: Boolean, onKeysTab: Boolean): Boolean =
        when (side) {
            Side.SYNTH -> onSynthTab
            Side.KEYS -> onKeysTab
        }
}
