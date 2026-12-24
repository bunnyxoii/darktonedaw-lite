package com.bunny.cryptwave

import com.bunny.cryptwave.engine.OutputStage
import com.bunny.cryptwave.engine.SynthNote
import com.bunny.cryptwave.engine.SynthPatch
import com.bunny.cryptwave.engine.SynthPlayer
import com.bunny.cryptwave.engine.SynthPresets
import com.bunny.cryptwave.engine.SynthSong
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Dense / generated-song-equivalent synth playback audit
 * (Bunny Dec 20 2026: generated songs choppy/glitchy in the
 * sister app — check this one for the same family).
 *
 * Four synth-song lanes at once (the Play Together worst case),
 * each a dense generated-style song: a note on every 16th at
 * 160 BPM with chord/unison-heavy patches, looping for ~30 s
 * of blocks, plus live layered keys on top. Measures, per
 * 1024-frame block (21.3 ms of audio at 48 kHz):
 *  - render CPU time vs the block budget (underrun risk),
 *  - voice pile-up vs the live voice cap,
 *  - peak after the output soft limiter (clipping),
 *  - silent/dropout blocks and non-finite samples,
 *  - voices draining to zero after stop (leak check).
 */
class DenseSynthPlaybackTest {

    private fun denseSong(name: String, patch: SynthPatch, root: Int): SynthSong {
        val notes = mutableListOf<SynthNote>()
        for (step in 0 until 64) {
            notes.add(SynthNote(
                root + (step % 12), step.toDouble(), 3.0, 0.9f))
            if (step % 2 == 0) {
                notes.add(SynthNote(
                    root - 12, step.toDouble(), 2.0, 0.85f))
            }
        }
        return SynthSong(name, patch, notes, 160.0, 64, 0.9f, true, null)
    }

    @Test fun denseSynthLanesStayUnderBlockBudget() {
        val patches = listOf(
            "Cathedral Scream Lead", "Glass Lead",
            SynthPresets.ALL[40].name, SynthPresets.ALL[120].name
        ).map { SynthPresets.byName(it) }
        val lanes = patches.mapIndexed { i, patch ->
            SynthPlayer().apply {
                voiceCap = 48 // live cap the audio player starts at
                playSong(denseSong("Dense $i", patch, 48 + i * 5))
            }
        }
        val live = SynthPlayer().apply { voiceCap = 48 }
        val frames = 1024
        val blockBudgetMs = frames * 1000.0 / 48000.0
        val blocks = 1400 // ~30 s of audio
        var cpuTotalMs = 0.0
        var cpuWorstMs = 0.0
        var measured = 0
        var settledTotalMs = 0.0
        var settled = 0
        var cpuPercent = 0f // mirrors AudioPlayer's guard
        var peak = 0f
        var silentBlocks = 0
        var maxVoices = 0
        var energy = 0.0
        for (block in 0 until blocks) {
            if (block % 47 == 0) { // live keys hammered on top
                live.noteOn(patches[block / 47 % patches.size],
                    60 + (block / 47 % 12), 0.9f)
            }
            val out = FloatArray(frames * 2)
            val start = cpuNanos()
            for (lane in lanes) lane.renderInto(out, frames)
            live.renderInto(out, frames)
            val cpuMs = (cpuNanos() - start) / 1_000_000.0
            if (block >= 50) { // skip warm-up
                cpuTotalMs += cpuMs
                if (cpuMs > cpuWorstMs) cpuWorstMs = cpuMs
                measured++
                if (block >= blocks - 500) {
                    settledTotalMs += cpuMs; settled++
                }
            }
            // Same resource guard as AudioPlayer: shed synth
            // voices as render CPU climbs toward real time.
            val instant = (cpuMs / blockBudgetMs * 100.0).toFloat()
            cpuPercent = cpuPercent * 0.92f + instant * 0.08f
            val cap = when {
                cpuPercent > 85f -> 16
                cpuPercent > 65f -> 24
                cpuPercent > 45f -> 32
                else -> 48
            }
            for (lane in lanes) lane.voiceCap = cap
            live.voiceCap = cap
            var blockPeak = 0f
            for (v in out) {
                assertTrue("non-finite sample", v.isFinite())
                val limited = abs(OutputStage.softLimitSample(v))
                if (limited > blockPeak) blockPeak = limited
                energy += (v * v).toDouble()
            }
            if (blockPeak > peak) peak = blockPeak
            if (block >= 50 && blockPeak < 0.001f) silentBlocks++
            val voices = lanes.sumOf { it.activeVoiceCount() } +
                live.activeVoiceCount()
            if (voices > maxVoices) maxVoices = voices
        }
        val avgMs = cpuTotalMs / measured
        val settledMs = settledTotalMs / settled
        val rms = sqrt(energy / (blocks * frames * 2))
        println(
            "dense synth: avg ${"%.2f".format(avgMs)}ms/block " +
                "settled ${"%.2f".format(settledMs)}ms/block " +
                "worst ${"%.2f".format(cpuWorstMs)}ms " +
                "budget ${"%.1f".format(blockBudgetMs)}ms " +
                "maxVoices $maxVoices peak $peak rms $rms " +
                "silent $silentBlocks")
        // Once the guard has shed voices, render must sit under
        // real time or the 8-block AudioTrack buffer underruns
        // and playback goes choppy. (This box is a shared,
        // throttled CPU, slower per core than Bunny's phone, so
        // the settled figure is the honest live measure.)
        assertTrue("settled render ${settledMs}ms over budget",
            settledMs < blockBudgetMs)
        assertTrue("no audio rendered", rms > 0.01)
        assertTrue("dropout/silent blocks: $silentBlocks",
            silentBlocks == 0)
        assertTrue("peak past limiter: $peak", peak <= 1.0f)
        // 5 lanes x 48 cap, plus one block of spawn burst.
        assertTrue("voice pile-up: $maxVoices", maxVoices <= 5 * 48 + 48)

        // Leak check: stop everything, voices must drain to zero.
        for (lane in lanes) lane.stopSong()
        live.allNotesOff()
        var drained = false
        for (block in 0 until 600) { // ~13 s of release tail
            val out = FloatArray(frames * 2)
            for (lane in lanes) lane.renderInto(out, frames)
            live.renderInto(out, frames)
            val voices = lanes.sumOf { it.activeVoiceCount() } +
                live.activeVoiceCount()
            if (voices == 0) { drained = true; break }
        }
        assertTrue("voices never drained (leak)", drained)
    }
}
