package com.bunny.cryptwave.engine

/**
 * Live performance event queue (3.36).
 *
 * The UI thread (fingers sliding/hammering keys, MIDI) must
 * never block on the audio render lock: in 3.35 every
 * note-on/off/aftertouch took the same lock the render
 * thread holds for a whole 1024-frame block, so a fast
 * slide stalled touch handling and bunched events up.
 *
 * Now the UI only offers events here (a short lock, no
 * rendering) and the audio thread drains ALL of them at
 * the start of each block, in order, spreading note onsets
 * across the block so slide timing is preserved.
 *
 * Every note-on and note-off is kept — nothing musical is
 * ever dropped or coalesced. Only continuous controllers
 * (aftertouch per key, pitch bend, mod wheel) coalesce to
 * their latest value, which is how they are heard anyway.
 */
class LiveEventQueue {

    enum class Type {
        SYNTH_ON_PATCH, SYNTH_ON_LAYERED, SYNTH_OFF,
        SYNTH_AFTERTOUCH, SYNTH_BEND, SYNTH_MOD,
        SYNTH_ALL_OFF, LIVE_ON, LIVE_OFF,
        SONG_PLAY, SONG_STOP, SONG_VOLUME
    }

    class Event(
        val type: Type,
        val patch: SynthPatch? = null,
        val layered: LayeredSynth? = null,
        val instrument: InstrumentId? = null,
        val midi: Int = 0,
        val velocity: Float = 0f,
        val channelIndex: Int = -1,
        val amount: Float = 0f,
        val song: SynthSong? = null,
        val name: String? = null
    )

    private val lock = Any()
    private var pending = ArrayList<Event>(64)

    /** Accounting for tests: notes offered vs coalesced. */
    var offeredNoteOns: Long = 0
        private set
    var offeredNoteOffs: Long = 0
        private set
    var coalescedControllers: Long = 0
        private set

    fun offer(event: Event) {
        synchronized(lock) {
            when (event.type) {
                Type.SYNTH_ON_PATCH, Type.SYNTH_ON_LAYERED,
                Type.LIVE_ON -> offeredNoteOns++
                Type.SYNTH_OFF, Type.LIVE_OFF -> offeredNoteOffs++
                Type.SYNTH_AFTERTOUCH, Type.SYNTH_BEND,
                Type.SYNTH_MOD -> {
                    // Latest value wins; drop the stale pending
                    // controller event (never a note).
                    val iter = pending.iterator()
                    while (iter.hasNext()) {
                        val e = iter.next()
                        if (e.type == event.type &&
                            (event.type != Type.SYNTH_AFTERTOUCH ||
                                e.midi == event.midi)
                        ) {
                            iter.remove()
                            coalescedControllers++
                        }
                    }
                }
                else -> {}
            }
            pending.add(event)
        }
    }

    /** Take every pending event, in order. Audio thread. */
    fun drain(): List<Event> {
        synchronized(lock) {
            if (pending.isEmpty()) return emptyList()
            val out = pending
            pending = ArrayList(64)
            return out
        }
    }

    fun clear() {
        synchronized(lock) { pending.clear() }
    }

    fun size(): Int = synchronized(lock) { pending.size }
}
