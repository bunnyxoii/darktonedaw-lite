package com.bunny.darktonedawlite.engine

import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Standard MIDI File export, written from scratch (pure Kotlin).
 *
 * Format 1: a conductor track (name, tempo, 4/4) plus one track per
 * instrument that has notes. PPQ 480, one 16th-note step = 120 ticks.
 * Drums go on MIDI channel 10 with General-MIDI-style drum notes
 * (kick 36, snare 38, hat 42/46, clap 39, pipe hit 56); melodic
 * instruments get their own channels and a generic program number so
 * other music makers open the file sounding roughly right.
 *
 * Notes only: vocal clips are audio, not MIDI, so they are not included.
 * Export those as the vocal stem WAV instead.
 */
object MidiExport {

    const val PPQ = 480
    const val TICKS_PER_STEP = PPQ / 4   // 120

    private class Event(val tick: Long, val order: Int, val bytes: ByteArray)

    private fun midiChannel(inst: InstrumentId): Int = when (inst) {
        InstrumentId.BASS -> 0
        InstrumentId.LEAD -> 1
        InstrumentId.PAD -> 2
        InstrumentId.PLUCK -> 3
        InstrumentId.CHOIR -> 4
        else -> 9   // drums: MIDI channel 10
    }

    private fun program(inst: InstrumentId): Int = when (inst) {
        InstrumentId.BASS -> 38    // synth bass
        InstrumentId.LEAD -> 81    // saw lead
        InstrumentId.PAD -> 89     // warm pad
        InstrumentId.PLUCK -> 46   // harp-ish pluck
        InstrumentId.CHOIR -> 52   // choir
        else -> 0
    }

    private fun exportNote(inst: InstrumentId, midi: Int): Int = when (inst) {
        InstrumentId.KICK -> 36
        InstrumentId.SNARE -> 38
        InstrumentId.HAT -> if (midi == 46) 46 else 42
        InstrumentId.CLAP -> 39
        InstrumentId.INDUSTRIAL -> 56
        else -> midi.coerceIn(0, 127)
    }

    /** Full song: every block, in place. */
    fun exportSong(project: Project): ByteArray {
        // instrument -> (tick, note) list, plus a representative channel for mix CCs
        val notes = HashMap<InstrumentId, MutableList<Pair<Long, NoteEvent>>>()
        val representative = HashMap<InstrumentId, Channel>()
        for (block in project.blocks) {
            val pattern = project.patterns.getOrNull(block.patternIndex) ?: continue
            val blockTick = block.startBar.toLong() * STEPS_PER_BAR * TICKS_PER_STEP
            for (channel in pattern.channels) {
                if (channel.notes.isEmpty()) continue
                representative.putIfAbsent(channel.instrument, channel)
                val list = notes.getOrPut(channel.instrument) { mutableListOf() }
                for (note in channel.notes) {
                    list.add((blockTick + (note.startStep * TICKS_PER_STEP).roundToLong()) to note)
                }
            }
        }
        return buildFile(project.name, project.bpm, notes, representative)
    }

    /** A single pattern, as written (not looped). */
    fun exportPattern(project: Project, patternIndex: Int): ByteArray {
        val pattern = project.patterns.getOrNull(patternIndex)
            ?: throw IllegalArgumentException("No pattern at index $patternIndex")
        val notes = HashMap<InstrumentId, MutableList<Pair<Long, NoteEvent>>>()
        val representative = HashMap<InstrumentId, Channel>()
        for (channel in pattern.channels) {
            if (channel.notes.isEmpty()) continue
            representative[channel.instrument] = channel
            val list = notes.getOrPut(channel.instrument) { mutableListOf() }
            for (note in channel.notes) {
                list.add(((note.startStep * TICKS_PER_STEP).roundToLong()) to note)
            }
        }
        return buildFile(pattern.name, project.bpm, notes, representative)
    }

    private fun buildFile(
        title: String, bpm: Double,
        notes: Map<InstrumentId, List<Pair<Long, NoteEvent>>>,
        representative: Map<InstrumentId, Channel>
    ): ByteArray {
        val instruments = InstrumentId.values().filter { notes[it]?.isNotEmpty() == true }
        val out = ByteSink()
        // Header: format 1, conductor + instrument tracks, PPQ division.
        out.ascii("MThd")
        out.int32(6)
        out.int16(1)
        out.int16(1 + instruments.size)
        out.int16(PPQ)

        // Conductor track.
        val conductor = ArrayList<Event>()
        conductor.add(Event(0, 0, metaText(0x03, title)))
        val microsPerQuarter = (60_000_000.0 / bpm.coerceIn(20.0, 400.0)).roundToInt()
        conductor.add(Event(0, 1, byteArrayOf(
            0xFF.toByte(), 0x51, 0x03,
            ((microsPerQuarter shr 16) and 0xFF).toByte(),
            ((microsPerQuarter shr 8) and 0xFF).toByte(),
            (microsPerQuarter and 0xFF).toByte()
        )))
        conductor.add(Event(0, 2, byteArrayOf(
            0xFF.toByte(), 0x58, 0x04, 0x04, 0x02, 0x18, 0x08))) // 4/4
        writeTrack(out, conductor)

        for (inst in instruments) {
            val ch = midiChannel(inst)
            val events = ArrayList<Event>()
            events.add(Event(0, 0, metaText(0x03, inst.displayName)))
            if (!inst.isDrum) {
                events.add(Event(0, 1, byteArrayOf((0xC0 or ch).toByte(), program(inst).toByte())))
            }
            val rep = representative[inst]
            if (rep != null) {
                val vol = (rep.volume.coerceIn(0f, 1f) * 127).roundToInt()
                val pan = ((rep.pan.coerceIn(-1f, 1f) + 1f) * 63.5f).roundToInt()
                events.add(Event(0, 2, byteArrayOf((0xB0 or ch).toByte(), 7, vol.toByte())))
                events.add(Event(0, 3, byteArrayOf((0xB0 or ch).toByte(), 10, pan.toByte())))
            }
            val sorted = notes[inst]!!.sortedBy { it.first }
            // Truncate a note if the same pitch retriggers before it ends.
            val nextOnSamePitch = HashMap<Int, Long>()
            for (i in sorted.indices.reversed()) {
                val (tick, note) = sorted[i]
                val pitch = exportNote(inst, note.midi)
                var dur = (note.lengthSteps * TICKS_PER_STEP).roundToLong().coerceAtLeast(30)
                if (inst.isDrum) dur = minOf(dur, TICKS_PER_STEP.toLong())
                val next = nextOnSamePitch[pitch]
                if (next != null && tick + dur > next) dur = maxOf(1, next - tick)
                nextOnSamePitch[pitch] = tick
                val vel = (note.velocity.coerceIn(0.01f, 1f) * 127).roundToInt().coerceIn(1, 127)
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
        val bytes = text.toByteArray(Charsets.UTF_8)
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
        var pos = 8 + u32(4)
        var noteOns = 0
        var tempoBpm = 0.0
        val names = ArrayList<String>()
        var tracksSeen = 0
        while (pos + 8 <= bytes.size && tracksSeen < trackCount) {
            require(asciiAt(pos, 4) == "MTrk") { "Missing MTrk at $pos" }
            val len = u32(pos + 4)
            var p = pos + 8
            val end = minOf(bytes.size, p + len)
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
                        val type = bytes[p].toInt() and 0xFF; p++
                        var metaLen = 0
                        while (true) {
                            val b = bytes[p].toInt() and 0xFF; p++
                            metaLen = (metaLen shl 7) or (b and 0x7F)
                            if (b and 0x80 == 0) break
                        }
                        if (type == 0x51 && metaLen == 3) {
                            val micros = ((bytes[p].toInt() and 0xFF) shl 16) or
                                ((bytes[p + 1].toInt() and 0xFF) shl 8) or
                                (bytes[p + 2].toInt() and 0xFF)
                            if (micros > 0) tempoBpm = 60_000_000.0 / micros
                        }
                        if (type == 0x03) {
                            names.add(String(bytes, p, metaLen, Charsets.UTF_8))
                        }
                        p += metaLen
                    }
                    status == 0xF0 || status == 0xF7 -> {
                        var sysexLen = 0
                        while (true) {
                            val b = bytes[p].toInt() and 0xFF; p++
                            sysexLen = (sysexLen shl 7) or (b and 0x7F)
                            if (b and 0x80 == 0) break
                        }
                        p += sysexLen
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
