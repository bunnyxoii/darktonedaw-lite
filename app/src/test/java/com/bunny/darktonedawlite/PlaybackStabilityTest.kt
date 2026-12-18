package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.ChannelRows
import com.bunny.darktonedawlite.engine.DemoProject
import com.bunny.darktonedawlite.engine.InstrumentId
import com.bunny.darktonedawlite.engine.Loops
import com.bunny.darktonedawlite.engine.PlayMode
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.RenderSession
import com.bunny.darktonedawlite.engine.rmsOf
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Playback stability: loading loops into the song and playing,
 * and every warmth/EQ/comp combination, renders clean finite
 * audio block by block the way the player does.
 */
class PlaybackStabilityTest {

    private fun renderBlocks(session: RenderSession, blocks: Int): FloatArray {
        var all = FloatArray(0)
        repeat(blocks) { all += session.renderBlock(1024) }
        return all
    }

    private fun assertCleanAudible(name: String, audio: FloatArray) {
        assertTrue("$name produced no audio", audio.isNotEmpty())
        assertTrue(
            "$name produced a non-finite sample",
            audio.all { it.isFinite() }
        )
        assertTrue("$name was silent", rmsOf(audio) > 0.0005)
    }

    @Test
    fun everyLoopLoadsAndPlaysClean() {
        for (loop in Loops.library()) {
            val project = DemoProject.create()
            ChannelRows.padPatternToSongRows(project, loop)
            project.patterns.add(loop)
            val session = RenderSession(project)
            session.mode = PlayMode.PATTERN
            session.patternIndex = project.patterns.size - 1
            session.seekStep(0.0)
            // About two seconds of player-sized blocks.
            assertCleanAudible(loop.name, renderBlocks(session, 94))
        }
    }

    @Test
    fun demoSongPlaysCleanInPatternAndSongMode() {
        for (mode in listOf(PlayMode.PATTERN, PlayMode.SONG)) {
            val session = RenderSession(DemoProject.create())
            session.mode = mode
            session.patternIndex = 0
            session.seekStep(0.0)
            assertCleanAudible("demo $mode", renderBlocks(session, 188))
        }
    }

    @Test
    fun warmthEqCompCombinationsRenderClean() {
        // Off, each one alone, and all together.
        val combos = listOf(
            floatArrayOf(0f, 0f, 0f, 0f, 0f),
            floatArrayOf(0.8f, 0f, 0f, 0f, 0f),
            floatArrayOf(0f, 0.7f, -0.5f, 0.6f, 0f),
            floatArrayOf(0f, 0f, 0f, 0f, 0.8f),
            floatArrayOf(0.8f, 0.7f, -0.5f, 0.6f, 0.8f)
        )
        for ((index, combo) in combos.withIndex()) {
            val project = DemoProject.create()
            for (pattern in project.patterns) {
                for (channel in pattern.channels) {
                    channel.shape.warmth = combo[0]
                    channel.eqLow = combo[1]
                    channel.eqMid = combo[2]
                    channel.eqHigh = combo[3]
                    channel.compAmount = combo[4]
                }
            }
            val session = RenderSession(project)
            session.mode = PlayMode.PATTERN
            session.patternIndex = 0
            session.seekStep(0.0)
            assertCleanAudible("combo $index", renderBlocks(session, 94))
        }
    }

    @Test
    fun warmthTurnedUpWhileNoteSoundsStillWorks() {
        val project = Project(bpm = 140.0)
        val channel = project.patterns[0].channels.first {
            it.instrument == InstrumentId.LEAD
        }
        channel.shape.warmth = 0f
        val session = RenderSession(project)
        session.mode = PlayMode.PATTERN
        session.liveNoteOn(
            InstrumentId.LEAD, 69, 0.95f,
            project.patterns[0].channels.indexOf(channel)
        )
        assertCleanAudible("before warmth", renderBlocks(session, 24))
        // Warmth is read live: raising it mid-note must keep
        // sounding, cleanly.
        channel.shape.warmth = 0.9f
        assertCleanAudible("after warmth", renderBlocks(session, 24))
        session.liveNoteOff(InstrumentId.LEAD, 69)
    }
}
