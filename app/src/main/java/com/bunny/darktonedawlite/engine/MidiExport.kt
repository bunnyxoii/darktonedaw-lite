package com.bunny.darktonedawlite.engine

import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Standard MIDI File export, written from scratch (pure Kotlin).
 *
 * Format 1: a conductor track (name, tempo, 4/4) plus one track per
 * channel row that has notes (as many rows as the song has — no
 * limit; duplicate instruments get their own tracks, and melodic
 * MIDI channels cycle through the 15 non-drum channels when there
 * are more rows than that). PPQ 480, one 16th-note step = 120 ticks.
 * Drums go on MIDI channel 10 with General-MIDI-style drum notes;
 * melodic rows get MIDI channels in turn (skipping 10) and a generic
 * program number so other music makers open the file sounding roughly right.
 *
 * Shape Sound / per-block pitch is written into the notes themselves
 * (rounded to the nearest semitone) for melodic rows; drum rows keep
 * their drum note, because changing it would change the drum. Block
 * volume becomes velocity, block length becomes note length, pan and
 * brightness/resonance become standard controllers. Distortion has no
 * standard MIDI meaning, so it does not travel in MIDI — export WAV or
 * stems to keep the exact sound. Vocal clips are audio, not MIDI.
 */
object MidiExport {

    const val PPQ = 480
    const val TICKS_PER_STEP = PPQ / 4   // 120

    private class Event(val tick: Long, val order: Int, val bytes: ByteArray)

    private class RowTrack(
        val rowIndex: Int,
        val channel: Channel,
        val notes: MutableList<Pair<Long, NoteEvent>> = mutableListOf()
    )

    private fun program(inst: InstrumentId): Int = when (inst.category) {
        InstrumentCategory.BASS -> 38
        InstrumentCategory.LEADS -> 81
        InstrumentCategory.PADS -> if (inst == InstrumentId.CHOIR ||
            inst == InstrumentId.CATHEDRAL_CHOIR) 52 else 89
        InstrumentCategory.PLUCKS -> 46
        InstrumentCategory.GUITAR -> 30
        InstrumentCategory.KEYS -> when (inst) {
            InstrumentId.CHURCH_ORGAN -> 19
            InstrumentId.DRAWBAR_ORGAN -> 16
            InstrumentId.RHODES -> 4
            InstrumentId.HARPSICHORD -> 6
            else -> 0
        }
        InstrumentCategory.FX -> 95
        InstrumentCategory.DRUMS -> 0
        InstrumentCategory.HELLEKTRO -> if (inst.isBassLike) 38 else 81
    }

    private fun drumNote(inst: InstrumentId, midi: Int): Int = when (inst) {
        InstrumentId.KICK, InstrumentId.EBM_KICK, InstrumentId.GABBER_KICK,
        InstrumentId.INDUSTRIAL_KICK, InstrumentId.HK_KICK -> 36
        InstrumentId.SNARE, InstrumentId.STEEL_SNARE -> 38
        InstrumentId.HAT, InstrumentId.TICK_HAT -> if (midi == 46) 46 else 42
        InstrumentId.OPEN_HAT -> 46
        InstrumentId.CLAP, InstrumentId.SNAP_CLAP -> 39
        InstrumentId.RIDE -> 51
        InstrumentId.CRASH -> 49
        InstrumentId.LOW_TOM -> 45
        InstrumentId.HIGH_TOM -> 50
        InstrumentId.RIM -> 37
        InstrumentId.SHAKER -> 70
        else -> 56   // pipe / anvil / chain / sweep: cowbell-ish metal
    }

    /** Full song: every block, in place, one track per channel row. */
    fun exportSong(project: Project): ByteArray {
        val rows = LinkedHashMap<Int, RowTrack>()
        for (block in project.blocks.take(8192)) {
            val pattern = project.patterns.getOrNull(block.patternIndex) ?: continue
            val blockTick = block.startBar.coerceIn(0, 1023).toLong() *
                STEPS_PER_BAR * TICKS_PER_STEP
            for ((rowIndex, channel) in pattern.channels.withIndex()) {
                if (channel.notes.isEmpty()) continue
                val row = rows.getOrPut(rowIndex) { RowTrack(rowIndex, channel) }
                for (note in channel.notes) {
                    // Kept-but-past-the-grid notes do not play, so
                    // they do not export either (see Engine).
                    if (!note.startStep.isFinite() || note.startStep < 0 ||
                        note.startStep >= pattern.lengthSteps.coerceIn(1, 4096)) continue
                    if (row.notes.size >= 200000) continue
                    row.notes.add(
                        (blockTick + (note.startStep * TICKS_PER_STEP).roundToLong()) to note)
                }
            }
        }
        return buildFile(project.name, project.bpm, rows.values.toList())
    }

    /** A single pattern, as written (not looped). */
    fun exportPattern(project: Project, patternIndex: Int): ByteArray {
        val pattern = project.patterns.getOrNull(patternIndex)
            ?: throw IllegalArgumentException("No pattern at index $patternIndex")
        val rows = mutableListOf<RowTrack>()
        for ((rowIndex, channel) in pattern.channels.withIndex()) {
            if (channel.notes.isEmpty()) continue
            val row = RowTrack(rowIndex, channel)
            for (note in channel.notes) {
                if (!note.startStep.isFinite() || note.startStep < 0 ||
                    note.startStep >= pattern.lengthSteps.coerceIn(1, 4096)) continue
                if (row.notes.size >= 200000) continue
                row.notes.add(((note.startStep * TICKS_PER_STEP).roundToLong()) to note)
            }
            rows.add(row)
        }
        return buildFile(pattern.name, project.bpm, rows)
    }

    private fun buildFile(title: String, bpm: Double, rows: List<RowTrack>): ByteArray {
        val out = ByteSink()
        out.ascii("MThd")
        out.int32(6)
        out.int16(1)
        out.int16(1 + rows.size)
        out.int16(PPQ)

        val conductor = ArrayList<Event>()
        conductor.add(Event(0, 0, metaText(0x03, title)))
        val safeBpm = if (bpm.isFinite()) bpm else 140.0
        val microsPerQuarter = (60_000_000.0 / safeBpm.coerceIn(20.0, 400.0)).roundToInt()
        conductor.add(Event(0, 1, byteArrayOf(
            0xFF.toByte(), 0x51, 0x03,
            ((microsPerQuarter shr 16) and 0xFF).toByte(),
            ((microsPerQuarter shr 8) and 0xFF).toByte(),
            (microsPerQuarter and 0xFF).toByte()
        )))
        conductor.add(Event(0, 2, byteArrayOf(
            0xFF.toByte(), 0x58, 0x04, 0x04, 0x02, 0x18, 0x08)))
        writeTrack(out, conductor)

        var nextMelodicChannel = 0
        for (row in rows) {
            val channel = row.channel
            val inst = channel.instrument
            val ch = if (inst.isDrum) 9 else {
                // Cycle 0..15 skipping 9 (drums), however many rows
                // there are: 0-8, 10-15, 0-8, 10-15, ...
                val c = nextMelodicChannel
                nextMelodicChannel = (nextMelodicChannel + 1) % 16
                if (nextMelodicChannel == 9) nextMelodicChannel = 10
                c
            }
            val events = ArrayList<Event>()
            events.add(Event(0, 0, metaText(0x03,
                "${row.rowIndex + 1}. ${channel.displayName()}")))
            if (!inst.isDrum) {
                events.add(Event(0, 1, byteArrayOf(
                    (0xC0 or ch).toByte(), program(inst).toByte())))
            }
            val vol = (finiteOr(channel.volume, 0.8f).coerceIn(0f, 1f) * 127).roundToInt()
            val pan = ((finiteOr(channel.pan, 0f).coerceIn(-1f, 1f) + 1f) * 63.5f).roundToInt()
            events.add(Event(0, 2, byteArrayOf((0xB0 or ch).toByte(), 7, vol.toByte())))
            events.add(Event(0, 3, byteArrayOf((0xB0 or ch).toByte(), 10, pan.toByte())))
            // Brightness (CC74) from cutoff+tone, resonance (CC71).
            val bright = ((finiteOr(channel.cutoff, 1f) +
                finiteOr(channel.shape.tone, 0f) * 0.4f)
                .coerceIn(0f, 1f) * 127).roundToInt()
            events.add(Event(0, 4, byteArrayOf((0xB0 or ch).toByte(), 74, bright.toByte())))
            val reso = (finiteOr(channel.shape.resonance, 0f).coerceIn(0f, 1f) * 127).roundToInt()
            events.add(Event(0, 4, byteArrayOf((0xB0 or ch).toByte(), 71, reso.toByte())))
            val reverb = (finiteOr(channel.reverbSend, 0f).coerceIn(0f, 1f) * 127).roundToInt()
            events.add(Event(0, 4, byteArrayOf((0xB0 or ch).toByte(), 91, reverb.toByte())))
            val chorus = (finiteOr(channel.chorusSend, 0f).coerceIn(0f, 1f) * 127).roundToInt()
            events.add(Event(0, 4, byteArrayOf((0xB0 or ch).toByte(), 93, chorus.toByte())))

            val pitchShift = finiteOr(channel.shape.pitchOffset(), 0.0).roundToInt()
            val sorted = row.notes.sortedBy { it.first }
            val nextOnSamePitch = HashMap<Int, Long>()
            val prepared = ArrayList<Triple<Long, Long, NoteEvent>>()
            for (i in sorted.indices.reversed()) {
                val (tick, note) = sorted[i]
                val pitch = if (inst.isDrum) drumNote(inst, note.midi)
                    else (note.midi.coerceIn(0, 127) + pitchShift +
                        finiteOr(note.blockPitch, 0.0).roundToInt())
                        .coerceIn(0, 127)
                var dur = (finiteOr(note.lengthSteps, 1.0).coerceIn(0.01, 4096.0) *
                    finiteOr(note.blockLength, 1.0).coerceIn(0.05, 8.0) *
                    TICKS_PER_STEP).roundToLong().coerceAtLeast(30)
                // Held Tone exports at its full chosen length, drums too.
                if (inst.isDrum && !note.held) dur = minOf(dur, TICKS_PER_STEP.toLong())
                val next = nextOnSamePitch[pitch]
                if (next != null && tick + dur > next) dur = maxOf(1, next - tick)
                nextOnSamePitch[pitch] = tick
                prepared.add(Triple(tick, dur, note))
            }
            for ((tick, dur, note) in prepared) {
                val pitch = if (inst.isDrum) drumNote(inst, note.midi)
                    else (note.midi.coerceIn(0, 127) + pitchShift +
                        finiteOr(note.blockPitch, 0.0).roundToInt())
                        .coerceIn(0, 127)
                if (note.blockPan != 0f) {
                    val blockPan = (((finiteOr(channel.pan, 0f) +
                        finiteOr(note.blockPan, 0f))
                        .coerceIn(-1f, 1f) + 1f) * 63.5f).roundToInt()
                    events.add(Event(tick, 8, byteArrayOf(
                        (0xB0 or ch).toByte(), 10, blockPan.toByte())))
                }
                val vel = (finiteOr(note.velocity, 0.8f).coerceIn(0.01f, 1f) * 127)
                    .roundToInt().coerceIn(1, 127)
                if (note.held && note.heldBendSemitones.isFinite() &&
                    note.heldBendSemitones != 0.0) {
                    // Held Tone bend as MIDI pitch bend: range set
                    // to 36 semitones (RPN 0), bend points every
                    // square following the chosen shape, reset after.
                    // (Pitch bend is per-channel in MIDI, so other
                    // notes sounding on this row at the same time
                    // bend with it in other programs — in DarkTone
                    // only the held tone bends.)
                    events.add(Event(tick, 6, byteArrayOf(
                        (0xB0 or ch).toByte(), 101, 0)))
                    events.add(Event(tick, 6, byteArrayOf(
                        (0xB0 or ch).toByte(), 100, 0)))
                    events.add(Event(tick, 6, byteArrayOf(
                        (0xB0 or ch).toByte(), 6, 36)))
                    events.add(Event(tick, 6, byteArrayOf(
                        (0xB0 or ch).toByte(), 38, 0)))
                    val steps = finiteOr(note.lengthSteps, 1.0)
                        .coerceIn(1.0, 4096.0).toInt()
                    for (k in 0..steps) {
                        val bend = HeldTone.bendSemitonesAt(
                            note, k.toDouble() / steps)
                        val value = (8192 + bend / 36.0 * 8191)
                            .roundToInt().coerceIn(0, 16383)
                        events.add(Event(
                            tick + dur * k / steps, 7, byteArrayOf(
                                (0xE0 or ch).toByte(),
                                (value and 0x7F).toByte(),
                                ((value shr 7) and 0x7F).toByte())))
                    }
                    events.add(Event(tick + dur, 6, byteArrayOf(
                        (0xE0 or ch).toByte(), 0, 64)))
                }
                events.add(Event(tick, 10, byteArrayOf(
                    (0x90 or ch).toByte(), pitch.toByte(), vel.toByte())))
                events.add(Event(tick + dur, 5, byteArrayOf(
                    (0x80 or ch).toByte(), pitch.toByte(), 0x40)))
            }
            writeTrack(out, events)
        }
        return out.toByteArray()
    }

    private fun metaText(type: Int, text: String): ByteArray {
        val bytes = text.take(1000).toByteArray(Charsets.UTF_8)
        val sink = ByteSink()
        sink.byte(0xFF); sink.byte(type); sink.vlq(bytes.size.toLong()); sink.bytes(bytes)
        return sink.toByteArray()
    }

    private fun writeTrack(out: ByteSink, events: List<Event>) {
        val sorted = events.sortedWith(compareBy({ it.tick }, { it.order }))
        val body = ByteSink()
        var lastTick = 0L
        for (e in sorted) {
            body.vlq(maxOf(0, e.tick - lastTick))
            body.bytes(e.bytes)
            lastTick = e.tick
        }
        body.vlq(0)
        body.bytes(byteArrayOf(0xFF.toByte(), 0x2F, 0x00)) // end of track
        out.ascii("MTrk")
        out.int32(body.size)
        out.bytes(body.toByteArray())
    }

    private class ByteSink {
        private var buf = ByteArray(1024)
        var size = 0
            private set

        private fun ensure(n: Int) {
            if (size + n > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, size + n))
        }

        fun byte(v: Int) { ensure(1); buf[size++] = v.toByte() }
        fun bytes(b: ByteArray) { ensure(b.size); b.copyInto(buf, size); size += b.size }
        fun ascii(s: String) { for (c in s) byte(c.code) }
        fun int16(v: Int) { byte(v shr 8); byte(v) }
        fun int32(v: Int) { byte(v shr 24); byte(v shr 16); byte(v shr 8); byte(v) }

        fun vlq(value: Long) {
            var v = value
            val stack = IntArray(8)
            var n = 0
            stack[n++] = (v and 0x7F).toInt()
            v = v shr 7
            while (v > 0) {
                stack[n++] = ((v and 0x7F) or 0x80).toInt()
                v = v shr 7
            }
            for (i in n - 1 downTo 0) byte(stack[i])
        }

        fun toByteArray(): ByteArray = buf.copyOf(size)
    }

    // -- Minimal reader, for verifying our own exports (and UI sanity checks).

    data class MidiInfo(
        val format: Int,
        val trackCount: Int,
        val ppq: Int,
        val noteOnCount: Int,
        val tempoBpm: Double,
        val trackNames: List<String>
    )

    fun readInfo(bytes: ByteArray): MidiInfo {
        require(bytes.size >= 14) { "Too small to be a MIDI file" }
        fun asciiAt(o: Int, n: Int) = String(bytes, o, n, Charsets.US_ASCII)
        fun u16(o: Int) = ((bytes[o].toInt() and 0xFF) shl 8) or (bytes[o + 1].toInt() and 0xFF)
        fun u32(o: Int) = ((bytes[o].toInt() and 0xFF) shl 24) or
            ((bytes[o + 1].toInt() and 0xFF) shl 16) or
            ((bytes[o + 2].toInt() and 0xFF) shl 8) or (bytes[o + 3].toInt() and 0xFF)
        require(asciiAt(0, 4) == "MThd") { "Missing MThd header" }
        val format = u16(8)
        val trackCount = u16(10)
        val ppq = u16(12)
        require(u32(4) in 6..1048576) { "Bad MIDI header size" }
        var pos = 8 + u32(4)
        var noteOns = 0
        var tempoBpm = 0.0
        val names = ArrayList<String>()
        var tracksSeen = 0
        while (pos + 8 <= bytes.size && tracksSeen < trackCount) {
            require(asciiAt(pos, 4) == "MTrk") { "Missing MTrk at $pos" }
            val len = u32(pos + 4)
            require(len >= 0) { "Bad MIDI track size" }
            var p = pos + 8
            val end = minOf(bytes.size.toLong(), p.toLong() + len).toInt()
            var runningStatus = 0
            while (p < end) {
                // delta time VLQ
                while (p < end && (bytes[p].toInt() and 0x80) != 0) p++
                p++
                if (p >= end) break
                var status = bytes[p].toInt() and 0xFF
                if (status < 0x80) {
                    status = runningStatus
                } else {
                    p++
                    if (status < 0xF0) runningStatus = status
                }
                when {
                    status == 0xFF -> {
                        require(p < end) { "Truncated MIDI meta event" }
                        val type = bytes[p].toInt() and 0xFF; p++
                        var metaLen = 0L
                        while (true) {
                            require(p < end) { "Truncated MIDI meta length" }
                            val b = bytes[p].toInt() and 0xFF; p++
                            metaLen = (metaLen shl 7) or (b and 0x7F).toLong()
                            require(metaLen <= 1048576) { "MIDI meta event too big" }
                            if (b and 0x80 == 0) break
                        }
                        if (type == 0x51 && metaLen == 3L && p + 2 < end) {
                            val micros = ((bytes[p].toInt() and 0xFF) shl 16) or
                                ((bytes[p + 1].toInt() and 0xFF) shl 8) or
                                (bytes[p + 2].toInt() and 0xFF)
                            if (micros > 0) tempoBpm = 60_000_000.0 / micros
                        }
                        if (type == 0x03 && p + metaLen <= end) {
                            names.add(String(bytes, p, metaLen.toInt(), Charsets.UTF_8))
                        }
                        p = minOf(end.toLong(), p + metaLen).toInt()
                    }
                    status == 0xF0 || status == 0xF7 -> {
                        var sysexLen = 0L
                        while (true) {
                            require(p < end) { "Truncated MIDI SysEx length" }
                            val b = bytes[p].toInt() and 0xFF; p++
                            sysexLen = (sysexLen shl 7) or (b and 0x7F).toLong()
                            require(sysexLen <= 1048576) { "MIDI SysEx too big" }
                            if (b and 0x80 == 0) break
                        }
                        p = minOf(end.toLong(), p + sysexLen).toInt()
                    }
                    else -> {
                        val kind = status and 0xF0
                        val dataBytes = if (kind == 0xC0 || kind == 0xD0) 1 else 2
                        if (kind == 0x90 && p + 1 < end && bytes[p + 1].toInt() != 0) noteOns++
                        p += dataBytes
                    }
                }
            }
            tracksSeen++
            pos = end
        }
        return MidiInfo(format, trackCount, ppq, noteOns, tempoBpm, names)
    }
}
