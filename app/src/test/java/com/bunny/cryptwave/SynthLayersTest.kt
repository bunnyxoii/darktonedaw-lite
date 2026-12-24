package com.bunny.cryptwave

import com.bunny.cryptwave.engine.LayeredPresets
import com.bunny.cryptwave.engine.LayeredSynth
import com.bunny.cryptwave.engine.SynthArpMode
import com.bunny.cryptwave.engine.SynthArpPattern
import com.bunny.cryptwave.engine.SynthChord
import com.bunny.cryptwave.engine.SynthLayer
import com.bunny.cryptwave.engine.SynthNote
import com.bunny.cryptwave.engine.SynthPerform
import com.bunny.cryptwave.engine.SynthPlayer
import com.bunny.cryptwave.engine.SynthPortamento
import com.bunny.cryptwave.engine.SynthPresets
import com.bunny.cryptwave.engine.SynthSong
import com.bunny.cryptwave.engine.SynthSongIO
import com.bunny.cryptwave.engine.SynthVelocityCurve
import com.bunny.cryptwave.engine.SynthVoice
import com.bunny.cryptwave.engine.SynthWave
import com.bunny.cryptwave.ui.KeyboardLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * V3.8: layered synth (4 layers, zones, velocity ranges), synth key
 * sizes guaranteed in both rotations, and the performance toolkit
 * (velocity curves, bend/mod/aftertouch, portamento modes, strum,
 * humanize, morph/random, arp step patterns, wavetable position).
 */
class SynthLayersTest {

    private fun peak(player: SynthPlayer, blocks: Int = 8): Float {
        var peak = 0f
        repeat(blocks) {
            val out = FloatArray(1024 * 2)
            player.renderInto(out, 1024)
            peak = maxOf(peak, out.maxOf { abs(it) })
        }
        return peak
    }

    @Test
    fun layerZonesVelocityAndSwitch() {
        val low = SynthLayer(
            SynthPresets.byName("Factory Reese Bass"),
            zoneLow = 0, zoneHigh = 59
        )
        val high = SynthLayer(
            SynthPresets.byName("Cathedral Scream Lead"),
            zoneLow = 60, zoneHigh = 127
        )
        val soft = SynthLayer(
            SynthPresets.byName("Dark Pop Piano"), velocityHigh = 0.65f
        )
        val hard = SynthLayer(
            SynthPresets.byName("Synth Brass Stab"), velocityLow = 0.55f
        )
        val off = SynthLayer(enabled = false)
        assertTrue(low.gainFor(40, 0.9f) > 0.9f)
        assertEquals(0f, low.gainFor(72, 0.9f), 0.001f)
        assertTrue(high.gainFor(72, 0.9f) > 0.9f)
        assertEquals(0f, high.gainFor(40, 0.9f), 0.001f)
        assertTrue(soft.gainFor(60, 0.4f) > 0f)
        assertEquals(0f, soft.gainFor(60, 0.95f), 0.001f)
        assertTrue(hard.gainFor(60, 0.95f) > 0f)
        assertEquals(0f, hard.gainFor(60, 0.3f), 0.001f)
        assertEquals(0f, off.gainFor(60, 0.9f), 0.001f)
        // Edge crossfade: just inside a split is quieter than deep in.
        assertTrue(low.gainFor(59, 0.9f) < low.gainFor(40, 0.9f))
        // Clamp fixes reversed ranges.
        val reversed = SynthLayer(
            zoneLow = 90, zoneHigh = 30,
            velocityLow = 0.9f, velocityHigh = 0.2f
        ).clampAll()
        assertEquals(30, reversed.zoneLow)
        assertEquals(90, reversed.zoneHigh)
        assertTrue(reversed.velocityLow < reversed.velocityHigh)
    }

    @Test
    fun layeredPresetsAreRealAndSoundTogether() {
        assertTrue(LayeredPresets.ALL.size >= 10)
        for (setup in LayeredPresets.ALL) {
            assertTrue(setup.name, setup.layers.size in 2..4)
            assertTrue(
                setup.name,
                setup.layers.any { it.enabled }
            )
            val player = SynthPlayer(48000)
            val sounded = player.noteOn(setup.copy(), 60, 0.9f)
            assertTrue(setup.name + " no layer at middle C", sounded >= 1)
            assertTrue(setup.name + " silent", peak(player) > 0.005f)
            player.allNotesOff()
        }
        // Split preset: different layers low vs high.
        val split = LayeredPresets.byName("Bass Split Lead")
        assertEquals(1, split.activeFor(40, 0.9f).size)
        assertEquals(1, split.activeFor(72, 0.9f).size)
        assertEquals(
            "Factory Reese Bass",
            split.activeFor(40, 0.9f).first().first.patch.name
        )
        // Four layers at once really stack voices.
        val stack = LayeredPresets.byName("Terror Stack")
        val player = SynthPlayer(48000)
        assertEquals(4, player.noteOn(stack, 60, 0.95f))
        assertTrue(player.activeVoiceCount() >= 4)
        assertTrue(peak(player) > 0.01f)
    }

    @Test
    fun layerAdjustmentsApply() {
        val layer = SynthLayer(
            SynthPresets.byName("Init Synth"),
            volume = 0.5f, pan = 0.8f, detuneCents = 25.0, octave = 1
        )
        val adjusted = layer.adjustedPatch(1f, 1f)
        assertEquals(0.4f, adjusted.volume, 0.01f) // 0.8 * 0.5
        assertEquals(0.8f, adjusted.pan, 0.01f)
        assertEquals(25.0, adjusted.detuneCents, 0.01)
        assertEquals(12, adjusted.transpose)
    }

    @Test
    fun layeredSongRoundTripAndPlayback() {
        val song = SynthSong(
            name = "Layered Song",
            patch = SynthPresets.byName("Grand Hall Piano"),
            bpm = 140.0, lengthSteps = 32, loop = false,
            layered = LayeredPresets.byName("Piano + Strings")
        )
        song.notes.add(SynthNote(60, 0.0, 8.0, 0.9f))
        song.notes.add(SynthNote(40, 8.0, 8.0, 0.8f))
        val decoded = SynthSongIO.decodeSongs(
            SynthSongIO.encodeSongs(listOf(song))
        )
        assertEquals(1, decoded.size)
        val layered = decoded[0].layered
        assertTrue(layered != null)
        assertEquals("Piano + Strings", layered!!.name)
        assertEquals(2, layered.layers.size)
        assertEquals("Grand Hall Piano", layered.layers[0].patch.name)
        assertEquals("String Ensemble", layered.layers[1].patch.name)
        // Old songs without layers still decode (no layered setup).
        val plain = SynthSong(name = "Plain")
        plain.notes.add(SynthNote(60, 0.0, 4.0, 0.9f))
        val plainDecoded = SynthSongIO.decodeSongs(
            SynthSongIO.encodeSongs(listOf(plain))
        )
        assertEquals(null, plainDecoded[0].layered)
        // Layered song renders offline + MIDI has layer channels.
        val player = SynthPlayer(48000)
        val out = player.renderSongOffline(song)
        assertTrue(out.maxOf { abs(it) } > 0.01f)
        assertTrue(out.all { abs(it) <= 1f })
        val midi = player.midiBytes(song)
        assertEquals("MThd", String(midi.copyOfRange(0, 4)))
        // Standalone layered encode/decode (saved setups).
        val setup = LayeredPresets.byName("Bass Split Arp")
        val back = SynthSongIO.decodeLayered(
            SynthSongIO.encodeLayered(setup)
        )
        assertEquals("Bass Split Arp", back!!.name)
        assertEquals(55, back.layers[0].zoneHigh)
        assertEquals(56, back.layers[1].zoneLow)
    }

    @Test
    fun synthKeySizesGuaranteedBothRotations() {
        // Defaults and clamps.
        assertEquals(280, KeyboardLayout.synthDefaultKeyHeightDp(false))
        assertEquals(140, KeyboardLayout.synthDefaultKeyHeightDp(true))
        assertEquals(
            180, KeyboardLayout.clampSynthKeyHeightDp(10, false)
        )
        assertEquals(
            340, KeyboardLayout.clampSynthKeyHeightDp(999, false)
        )
        assertEquals(
            110, KeyboardLayout.clampSynthKeyHeightDp(10, true)
        )
        assertEquals(
            180, KeyboardLayout.clampSynthKeyHeightDp(999, true)
        )
        // 3.31 first screen: compact picker + ALL record/play
        // buttons fixed above the keys; keys shrink to fit the
        // real content height instead of running off the bottom.
        assertEquals(218, KeyboardLayout.synthAboveKeyboardDp(false))
        assertEquals(98, KeyboardLayout.synthAboveKeyboardDp(true))
        assertTrue(KeyboardLayout.synthKeysFitContent(502, false, 340))
        assertTrue(KeyboardLayout.synthKeysFitContent(250, true, 180))
        assertTrue(KeyboardLayout.synthKeysFitContent(532, false, 280))
        assertTrue(KeyboardLayout.synthKeysFitContent(301, true, 140))
        // Count/width clamps; at least 4 white keys always visible.
        assertEquals(11, KeyboardLayout.clampSynthWhiteKeyCount(12))
        assertEquals(7, KeyboardLayout.clampSynthWhiteKeyCount(1))
        assertEquals(21, KeyboardLayout.clampSynthWhiteKeyCount(99))
        assertEquals(
            0.6f, KeyboardLayout.clampSynthKeyWidthScale(0.1f), 0.001f
        )
        assertEquals(
            1.8f, KeyboardLayout.clampSynthKeyWidthScale(9f), 0.001f
        )
        assertTrue(KeyboardLayout.synthVisibleWhiteKeys(7, 1.8f) >= 4)
        assertEquals(11, KeyboardLayout.synthVisibleWhiteKeys(11, 1.0f))
        assertTrue(
            KeyboardLayout.synthVisibleWhiteKeys(21, 1.8f) <
                KeyboardLayout.synthVisibleWhiteKeys(21, 0.6f)
        )
    }

    @Test
    fun velocityCurvesAndMorphAndRandom() {
        assertTrue(
            SynthPerform.applyVelocityCurve(
                SynthVelocityCurve.SOFT, 0.4f
            ) > 0.4f
        )
        assertTrue(
            SynthPerform.applyVelocityCurve(
                SynthVelocityCurve.HARD, 0.4f
            ) < 0.4f
        )
        assertEquals(
            0.9f,
            SynthPerform.applyVelocityCurve(
                SynthVelocityCurve.FIXED, 0.2f
            ), 0.001f
        )
        val a = SynthPresets.byName("Sub Pulse Bass")
        val b = SynthPresets.byName("Glass Lead")
        val mid = SynthPerform.morph(a, b, 0.5f)
        assertTrue(mid.cutoff > minOf(a.cutoff, b.cutoff))
        assertTrue(mid.cutoff < maxOf(a.cutoff, b.cutoff))
        assertEquals(
            a.name, SynthPerform.morph(a, b, 0f).name
        )
        assertEquals(
            b.name, SynthPerform.morph(a, b, 1f).name
        )
        val random = SynthPerform.randomLayered(Random(42))
        assertEquals(3, random.layers.size)
        assertTrue(random.layers.all { it.enabled })
        val player = SynthPlayer(48000)
        player.noteOn(random, 60, 0.9f)
        assertTrue(peak(player) > 0.005f)
    }

    @Test
    fun performanceControlsChangeSound() {
        val patch = SynthPresets.byName("Cathedral Scream Lead")
        patch.chord = SynthChord.OFF
        patch.arpMode = SynthArpMode.OFF
        // Pitch bend + mod + aftertouch render finite and audible.
        val player = SynthPlayer(48000)
        player.noteOn(patch, 60, 0.9f)
        player.setPitchBend(2f)
        player.setModWheel(1f)
        player.setAftertouch(60, 1f)
        assertTrue(peak(player) > 0.01f)
        player.setPitchBend(99f) // clamped, never crashes
        assertEquals(2f, player.performance.pitchBendSemitones, 0.001f)
        // Wavetable position changes the tone (different samples).
        fun renderWave(position: Float): FloatArray {
            val p = SynthPresets.byName("Init Synth")
            p.wave1 = SynthWave.WAVETABLE
            p.oscMix = 0f; p.subLevel = 0f; p.chorus = 0f
            p.delay = 0f; p.reverb = 0f
            p.wavetablePosition = position
            val voice = SynthVoice(p, 60, 0.9f, 48000)
            val out = FloatArray(4800 * 2)
            voice.renderInto(out, 4800)
            return out
        }
        val mellow = renderWave(0f)
        val bright = renderWave(1f)
        assertTrue(mellow.maxOf { abs(it) } > 0.01f)
        assertTrue(bright.maxOf { abs(it) } > 0.01f)
        assertTrue(
            mellow.indices.any { abs(mellow[it] - bright[it]) > 0.01f }
        )
    }

    @Test
    fun strumHumanizeArpPatternPortamento() {
        // Strummed chord: notes staggered, still all sound.
        val strumPatch = SynthPresets.byName("Grand Hall Piano")
        strumPatch.chord = SynthChord.MAJOR
        strumPatch.strumMs = 80f
        val strumPlayer = SynthPlayer(48000)
        strumPlayer.noteOn(strumPatch, 60, 0.9f)
        assertEquals(3, strumPlayer.activeVoiceCount())
        assertTrue(peak(strumPlayer, 24) > 0.01f)
        // Humanize never silences or crashes.
        val humanPatch = SynthPresets.byName("Crypt Pluck")
        humanPatch.humanize = 1f
        val humanPlayer = SynthPlayer(48000)
        humanPlayer.noteOn(humanPatch, 60, 0.9f)
        assertTrue(peak(humanPlayer, 16) > 0.005f)
        // Arp step pattern with rests sounds fewer notes than ALL.
        fun arpVoices(pattern: SynthArpPattern): Int {
            val p = SynthPresets.byName("Factory Arp")
            p.arpPattern = pattern
            val player = SynthPlayer(48000)
            player.noteOn(p, 60, 0.9f)
            return player.activeVoiceCount()
        }
        assertTrue(
            arpVoices(SynthArpPattern.SPARSE) <
                arpVoices(SynthArpPattern.ALL)
        )
        assertTrue(arpVoices(SynthArpPattern.OFFBEAT) > 0)
        // Legato portamento slides the held voice, no new voice.
        val legato = SynthPresets.byName("Widow Lead")
        legato.chord = SynthChord.OFF
        legato.arpMode = SynthArpMode.OFF
        legato.portamento = SynthPortamento.LEGATO
        legato.glide = 0.6f
        val legatoPlayer = SynthPlayer(48000)
        legatoPlayer.noteOn(legato, 60, 0.9f)
        val before = legatoPlayer.activeVoiceCount()
        legatoPlayer.noteOn(legato, 67, 0.9f)
        assertEquals(before, legatoPlayer.activeVoiceCount())
        assertTrue(peak(legatoPlayer) > 0.01f)
        legatoPlayer.noteOff(67)
        // New patch fields survive save/load; old text still loads.
        val patch = SynthPresets.byName("Init Synth")
        patch.wavetablePosition = 0.83f
        patch.velocityCurve = SynthVelocityCurve.HARD
        patch.portamento = SynthPortamento.LEGATO
        patch.strumMs = 55f
        patch.humanize = 0.4f
        patch.arpPattern = SynthArpPattern.GALLOP
        val decoded = SynthSongIO.decodePatch(
            SynthSongIO.encodePatch(patch)
        )
        assertEquals(0.83f, decoded.wavetablePosition, 0.001f)
        assertEquals(SynthVelocityCurve.HARD, decoded.velocityCurve)
        assertEquals(SynthPortamento.LEGATO, decoded.portamento)
        assertEquals(55f, decoded.strumMs, 0.001f)
        assertEquals(SynthArpPattern.GALLOP, decoded.arpPattern)
        val old = SynthSongIO.decodePatch("name=Old;cutoff=0.5")
        assertEquals("Old", old.name)
        assertEquals(SynthVelocityCurve.LINEAR, old.velocityCurve)
    }
}
