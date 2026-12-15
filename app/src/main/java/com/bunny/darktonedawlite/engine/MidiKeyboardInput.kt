package com.bunny.darktonedawlite.engine

/**
 * Physical MIDI keyboard/controller input, kept separate from Android
 * so the byte parser and note routing can be tested exactly.
 *
 * Android delivers a raw MIDI byte stream. This parser accepts running
 * status, several messages in one packet, messages split across
 * packets, SysEx, clock/active-sensing and malformed bytes without
 * letting any of them disturb the notes that follow.
 */
sealed class MidiKeyboardEvent {
    data class NoteOn(val channel: Int, val note: Int, val velocity: Int) :
        MidiKeyboardEvent()

    data class NoteOff(val channel: Int, val note: Int, val velocity: Int) :
        MidiKeyboardEvent()

    data class ControlChange(val channel: Int, val controller: Int, val value: Int) :
        MidiKeyboardEvent()

    /** Pitch bend as -1.0 (full down) to just under +1.0 (full up). */
    data class PitchBend(val channel: Int, val value: Float) :
        MidiKeyboardEvent()
}

class MidiKeyboardParser {
    private var runningStatus = 0
    private var pendingStatus = 0
    private var pendingData = IntArray(2)
    private var pendingCount = 0
    private var pendingNeeded = 0
    private var inSysEx = false

    fun reset() {
        runningStatus = 0
        pendingStatus = 0
        pendingCount = 0
        pendingNeeded = 0
        inSysEx = false
    }

    fun feed(bytes: ByteArray, offset: Int = 0, count: Int = bytes.size): List<MidiKeyboardEvent> {
        val events = mutableListOf<MidiKeyboardEvent>()
        val start = offset.coerceIn(0, bytes.size)
        val end = (start + count.coerceAtLeast(0)).coerceAtMost(bytes.size)
        for (index in start until end) {
            val byte = bytes[index].toInt() and 0xFF
            // Real-time bytes may appear anywhere, even inside SysEx or
            // between the data bytes of a note. They change nothing.
            if (byte >= 0xF8) continue
            if (inSysEx) {
                if (byte == 0xF7) {
                    inSysEx = false
                } else if (byte < 0x80) {
                    continue
                } else {
                    // A new status aborts a broken SysEx message.
                    inSysEx = false
                }
            }
            if (byte >= 0x80) {
                startStatus(byte)
            } else {
                acceptData(byte)?.let(events::add)
            }
        }
        return events
    }

    private fun startStatus(status: Int) {
        pendingStatus = 0
        pendingCount = 0
        pendingNeeded = 0
        when {
            status in 0x80..0xEF -> {
                runningStatus = status
                pendingStatus = status
                pendingNeeded = dataLength(status)
            }
            status == 0xF0 -> {
                runningStatus = 0
                inSysEx = true
            }
            status == 0xF1 || status == 0xF3 -> {
                runningStatus = 0
                pendingStatus = status
                pendingNeeded = 1
            }
            status == 0xF2 -> {
                runningStatus = 0
                pendingStatus = status
                pendingNeeded = 2
            }
            else -> {
                // F4/F5 are undefined; F6/F7 carry no data here. All of
                // them safely clear running status.
                runningStatus = 0
            }
        }
    }

    private fun acceptData(byte: Int): MidiKeyboardEvent? {
        if (pendingStatus == 0) {
            if (runningStatus == 0) return null // stray/malformed data
            pendingStatus = runningStatus
            pendingNeeded = dataLength(runningStatus)
            pendingCount = 0
        }
        if (pendingCount >= pendingNeeded) return null
        pendingData[pendingCount++] = byte
        if (pendingCount < pendingNeeded) return null

        val status = pendingStatus
        val first = pendingData[0]
        val second = if (pendingNeeded > 1) pendingData[1] else 0
        pendingStatus = 0
        pendingCount = 0
        pendingNeeded = 0
        if (status >= 0xF0) return null

        val channel = status and 0x0F
        return when (status and 0xF0) {
            0x80 -> MidiKeyboardEvent.NoteOff(channel, first, second)
            0x90 -> if (second == 0) {
                MidiKeyboardEvent.NoteOff(channel, first, 0)
            } else {
                MidiKeyboardEvent.NoteOn(channel, first, second)
            }
            0xB0 -> MidiKeyboardEvent.ControlChange(channel, first, second)
            0xE0 -> {
                val raw = (second shl 7) or first
                MidiKeyboardEvent.PitchBend(
                    channel,
                    ((raw - 8192) / 8192f).coerceIn(-1f, 1f)
                )
            }
            else -> null // aftertouch/program/channel pressure: safely ignored
        }
    }

    private fun dataLength(status: Int): Int = when (status and 0xF0) {
        0xC0, 0xD0 -> 1
        else -> 2
    }
}

enum class MidiKeyboardTarget { KEYS, SYNTH }

interface MidiKeyboardCallbacks {
    fun noteOn(target: MidiKeyboardTarget, note: Int, velocity: Float)
    fun noteOff(target: MidiKeyboardTarget, note: Int)
    fun sustain(target: MidiKeyboardTarget, on: Boolean) {}
    fun pitchBend(value: Float) {}
    fun modWheel(value: Float) {}
    fun masterVolume(value: Float) {}
    fun learnCaptured(controller: Int) {}
}

/**
 * Routes parsed MIDI through the same note handlers as the touch keys.
 * Held notes remember which side started them. Switching sides,
 * disconnecting, or an all-notes-off message releases every held note,
 * so a note can never drone on the wrong side or after unplugging.
 */
class MidiKeyboardRouter(
    private val callbacks: MidiKeyboardCallbacks,
    initialTarget: MidiKeyboardTarget = MidiKeyboardTarget.KEYS,
    learnedMasterVolumeCc: Int = -1
) {
    var target: MidiKeyboardTarget = initialTarget
        private set
    var learnedMasterVolumeCc: Int = learnedMasterVolumeCc
        private set
    var learningMasterVolume: Boolean = false
        private set
    var pedalDown: Boolean = false
        private set

    private val held = linkedMapOf<Pair<Int, Int>, MidiKeyboardTarget>()

    val heldNoteCount: Int get() = held.size

    fun setTarget(newTarget: MidiKeyboardTarget) {
        if (newTarget == target) return
        releaseAll()
        target = newTarget
    }

    fun restoreLearnedMasterVolume(controller: Int) {
        learnedMasterVolumeCc = controller.coerceIn(-1, 127)
    }

    fun startLearningMasterVolume() {
        learningMasterVolume = true
    }

    fun cancelLearningMasterVolume() {
        learningMasterVolume = false
    }

    fun clearLearnedMasterVolume() {
        learningMasterVolume = false
        learnedMasterVolumeCc = -1
    }

    fun handle(event: MidiKeyboardEvent) {
        when (event) {
            is MidiKeyboardEvent.NoteOn -> {
                val key = event.channel to event.note
                held.remove(key)?.let { callbacks.noteOff(it, event.note) }
                held[key] = target
                callbacks.noteOn(
                    target,
                    event.note,
                    (event.velocity.coerceIn(1, 127) / 127f)
                )
            }
            is MidiKeyboardEvent.NoteOff -> {
                val heldTarget = held.remove(event.channel to event.note)
                if (heldTarget != null) callbacks.noteOff(heldTarget, event.note)
            }
            is MidiKeyboardEvent.PitchBend -> {
                if (target == MidiKeyboardTarget.SYNTH) {
                    callbacks.pitchBend(event.value.coerceIn(-1f, 1f))
                }
            }
            is MidiKeyboardEvent.ControlChange -> handleControl(event)
        }
    }

    fun handleAll(events: Iterable<MidiKeyboardEvent>) {
        for (event in events) handle(event)
    }

    private fun handleControl(event: MidiKeyboardEvent.ControlChange) {
        val controller = event.controller
        val value = event.value.coerceIn(0, 127)
        if (learningMasterVolume && controller != 64 &&
            controller != 120 && controller != 123
        ) {
            learnedMasterVolumeCc = controller
            learningMasterVolume = false
            callbacks.learnCaptured(controller)
            callbacks.masterVolume(value / 127f)
            return
        }
        when {
            controller == learnedMasterVolumeCc && controller >= 0 ->
                callbacks.masterVolume(value / 127f)
            controller == 64 -> {
                val down = value >= 64
                if (down != pedalDown) {
                    pedalDown = down
                    callbacks.sustain(target, down)
                }
            }
            controller == 1 && target == MidiKeyboardTarget.SYNTH ->
                callbacks.modWheel(value / 127f)
            controller == 120 || controller == 123 -> releaseAll()
        }
    }

    /** Disconnect, target switch and panic safety all land here. */
    fun releaseAll() {
        val notes = held.entries.toList()
        held.clear()
        for ((key, heldTarget) in notes) {
            callbacks.noteOff(heldTarget, key.second)
        }
        if (pedalDown) {
            pedalDown = false
            callbacks.sustain(target, false)
        }
        if (target == MidiKeyboardTarget.SYNTH) {
            callbacks.pitchBend(0f)
            callbacks.modWheel(0f)
        }
    }
}
