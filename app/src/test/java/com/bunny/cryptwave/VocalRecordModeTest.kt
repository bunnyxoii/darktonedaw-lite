package com.bunny.cryptwave

import com.bunny.cryptwave.engine.VocalRecordMode
import com.bunny.cryptwave.engine.VocalRecordModes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * V3.5: Record Vocals Alone (no music, silent by default) next to
 * Record Over Music. Bunny only saw "record vocals with music" and
 * the music played no matter what — alone must never play music.
 */
class VocalRecordModeTest {

    @Test
    fun aloneDefaultsAreSilent() {
        assertFalse(VocalRecordModes.defaultCountIn(VocalRecordMode.ALONE))
        assertFalse(VocalRecordModes.defaultMetronome(VocalRecordMode.ALONE))
        val plan = VocalRecordModes.plan(
            VocalRecordMode.ALONE,
            countIn = VocalRecordModes.defaultCountIn(VocalRecordMode.ALONE),
            metronome = VocalRecordModes.defaultMetronome(VocalRecordMode.ALONE)
        )
        assertFalse(plan.playMusic)
        assertFalse(plan.playOtherVocals)
        assertFalse(plan.countIn)
        assertFalse(plan.metronome)
        assertFalse(plan.replayAfterTake)
        assertTrue(plan.silentWhileRecording)
    }

    @Test
    fun aloneNeverPlaysMusicWhateverTheClickChoices() {
        for (countIn in listOf(false, true)) {
            for (metronome in listOf(false, true)) {
                val plan = VocalRecordModes.plan(
                    VocalRecordMode.ALONE, countIn, metronome
                )
                assertFalse("music must stay off", plan.playMusic)
                assertFalse("other vocals must stay off", plan.playOtherVocals)
                assertFalse("nothing auto-plays after", plan.replayAfterTake)
                assertEquals(countIn, plan.countIn)
                assertEquals(metronome, plan.metronome)
                assertEquals(
                    !countIn && !metronome, plan.silentWhileRecording
                )
            }
        }
    }

    @Test
    fun overMusicPlaysMusicAndOtherVocals() {
        assertTrue(VocalRecordModes.defaultCountIn(VocalRecordMode.OVER_MUSIC))
        assertFalse(VocalRecordModes.defaultMetronome(VocalRecordMode.OVER_MUSIC))
        val plan = VocalRecordModes.plan(
            VocalRecordMode.OVER_MUSIC, countIn = true, metronome = false
        )
        assertTrue(plan.playMusic)
        assertTrue(plan.playOtherVocals)
        assertTrue(plan.countIn)
        assertFalse(plan.metronome)
        assertFalse("Done stops; no auto-replay (V3.6)", plan.replayAfterTake)
        assertFalse(plan.silentWhileRecording)
        // Count-in off still plays the music straight away.
        val straight = VocalRecordModes.plan(
            VocalRecordMode.OVER_MUSIC, countIn = false, metronome = false
        )
        assertTrue(straight.playMusic)
        assertFalse(straight.countIn)
    }

    @Test
    fun metronomeBeatsAreExact() {
        // 120 BPM = 500 ms per beat.
        assertEquals(500L, VocalRecordModes.beatMs(120.0))
        assertEquals(-1, VocalRecordModes.metronomeBeat(-1L, 120.0))
        assertEquals(0, VocalRecordModes.metronomeBeat(0L, 120.0))
        assertEquals(0, VocalRecordModes.metronomeBeat(499L, 120.0))
        assertEquals(1, VocalRecordModes.metronomeBeat(500L, 120.0))
        assertEquals(3, VocalRecordModes.metronomeBeat(1999L, 120.0))
        assertEquals(4, VocalRecordModes.metronomeBeat(2000L, 120.0))
        // Tempo clamps like the song: 40..240 BPM.
        assertEquals(1500L, VocalRecordModes.beatMs(10.0))
        assertEquals(250L, VocalRecordModes.beatMs(999.0))
        assertTrue(VocalRecordModes.isAccentBeat(0))
        assertFalse(VocalRecordModes.isAccentBeat(1))
        assertFalse(VocalRecordModes.isAccentBeat(3))
        assertTrue(VocalRecordModes.isAccentBeat(4))
        assertFalse(VocalRecordModes.isAccentBeat(-1))
        assertEquals(4, VocalRecordModes.COUNT_IN_BEATS)
    }
}
