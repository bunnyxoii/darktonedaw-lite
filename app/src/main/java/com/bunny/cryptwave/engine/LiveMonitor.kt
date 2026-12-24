package com.bunny.cryptwave.engine

import kotlin.math.abs
import kotlin.math.tanh

/**
 * Hear Myself Live (3.34 TEST): sing into the mic and hear your own
 * voice back in headphones, through ALL the vocal settings, while
 * you tweak them. The mic stream runs through the very same
 * [LiveVocalStackProcessor] the vocal preview / song playback use,
 * reading preset + params + layer stack fresh every small block, so
 * a slider move, preset change, Voice Pitcher move, rack knob or
 * layer change is heard on the next block — no restart.
 *
 * This file is the pure, testable core. Android mic/speaker plumbing
 * lives in MainActivity. Nothing here touches the project, the
 * pattern, the grid, synth or decks: monitoring can never change
 * the song (pattern changes by her hand only).
 *
 * Honest limits of live: Reverse cannot play a live voice backwards
 * (the future has not been sung yet), so it is ignored while
 * monitoring and still works on recordings. Normalize has no whole
 * clip to measure, so it uses a running peak of what she has sung
 * since turning it on. Everything else — preset, pitch, formant,
 * cluster/monster/grit/metal/space/words, distortion kind+drive,
 * pitch correction, harmonizer, chorus/delay/reverb/ring/bitcrush,
 * flanger/phaser/telephone/megaphone/whisper/growl/breathiness,
 * gate/de-ess/cleanup, stutter, vocoder, tone, layer stack — is the
 * same chain as playback.
 */
object LiveMonitor {
    /** Frames per monitor block: 256 @ 48 kHz = 5.33 ms. */
    const val BLOCK_FRAMES = 256

    /** Hard output ceiling: feedback can never blast past this. */
    const val CEILING = 0.89f

    /** Default Hear Myself volume (her own slider, 0..1.5). */
    const val DEFAULT_VOLUME = 0.8f

    fun blockMs(frames: Int = BLOCK_FRAMES): Double =
        frames * 1000.0 / SAMPLE_RATE

    /**
     * Plain-words latency note. The app adds one small block each
     * way plus the phone's own mic/speaker path, which only her
     * phone can prove; wired headphones are fastest.
     */
    fun latencyWords(): String =
        "Low delay: tiny ${BLOCK_FRAMES}-frame blocks " +
            "(${("%.1f").format(blockMs())} ms each). " +
            "Wired headphones hear you fastest; Bluetooth " +
            "adds its own delay."
}

/**
 * Who owns the one microphone. Android gives an app effectively one
 * live mic stream, so Hear Myself and vocal recording SHARE it:
 * whichever starts first opens the mic, the other taps that same
 * stream. Stopping one never stops the other, and the grid/song
 * playing is not part of this at all — it just keeps playing.
 */
class LiveMonitorState {
    enum class MicOwner { NONE, MONITOR, RECORDING }
    enum class StartAction { OPEN_MIC, TAP_EXISTING_MIC, ALREADY_ON }
    enum class StopAction { RELEASE_MIC, KEEP_MIC_FOR_OTHER, WAS_OFF }

    var monitorOn: Boolean = false
        private set
    var recording: Boolean = false
        private set
    var micOwner: MicOwner = MicOwner.NONE
        private set

    /** Grid/song playing is independent: tracked only to prove it. */
    var gridPlaying: Boolean = false

    fun startMonitor(): StartAction {
        if (monitorOn) return StartAction.ALREADY_ON
        monitorOn = true
        return if (micOwner == MicOwner.NONE) {
            micOwner = MicOwner.MONITOR
            StartAction.OPEN_MIC
        } else {
            // Recording already owns the mic: tap its stream.
            StartAction.TAP_EXISTING_MIC
        }
    }

    fun startRecording(): StartAction {
        if (recording) return StartAction.ALREADY_ON
        recording = true
        return if (micOwner == MicOwner.NONE) {
            micOwner = MicOwner.RECORDING
            StartAction.OPEN_MIC
        } else {
            // Hear Myself already owns the mic: record from its tap,
            // so she keeps hearing herself while the take records.
            StartAction.TAP_EXISTING_MIC
        }
    }

    fun stopMonitor(): StopAction {
        if (!monitorOn) return StopAction.WAS_OFF
        monitorOn = false
        return if (micOwner == MicOwner.MONITOR && !recording) {
            micOwner = MicOwner.NONE
            StopAction.RELEASE_MIC
        } else if (micOwner == MicOwner.MONITOR && recording) {
            // Hand the mic to the recording: it keeps going.
            micOwner = MicOwner.RECORDING
            StopAction.KEEP_MIC_FOR_OTHER
        } else {
            StopAction.KEEP_MIC_FOR_OTHER
        }
    }

    fun stopRecording(): StopAction {
        if (!recording) return StopAction.WAS_OFF
        recording = false
        return if (micOwner == MicOwner.RECORDING && !monitorOn) {
            micOwner = MicOwner.NONE
            StopAction.RELEASE_MIC
        } else if (micOwner == MicOwner.RECORDING && monitorOn) {
            micOwner = MicOwner.MONITOR
            StopAction.KEEP_MIC_FOR_OTHER
        } else {
            StopAction.KEEP_MIC_FOR_OTHER
        }
    }

    /** Mic failed to open: roll the request back cleanly. */
    fun micOpenFailed(forMonitor: Boolean) {
        if (forMonitor) {
            monitorOn = false
            if (micOwner == MicOwner.MONITOR && !recording) {
                micOwner = MicOwner.NONE
            }
        } else {
            recording = false
            if (micOwner == MicOwner.RECORDING && !monitorOn) {
                micOwner = MicOwner.NONE
            }
        }
    }
}

/**
 * Bounded tap queue between the mic owner and the other consumer.
 * Drop-oldest on overflow: for live hearing, fresh sound beats a
 * growing delay, every time.
 */
class LiveMonitorTap(capacityFrames: Int = LiveMonitor.BLOCK_FRAMES * 8) {
    private val buf = ShortArray(maxOf(1, capacityFrames))
    private var head = 0
    private var size = 0
    var droppedFrames: Long = 0
        private set

    @Synchronized
    fun offer(input: ShortArray, count: Int) {
        val n = minOf(count, input.size)
        for (i in 0 until n) {
            if (size == buf.size) {
                head = (head + 1) % buf.size
                size--
                droppedFrames++
            }
            buf[(head + size) % buf.size] = input[i]
            size++
        }
    }

    /** Take up to [out].size frames; returns how many were taken. */
    @Synchronized
    fun poll(out: ShortArray): Int {
        val n = minOf(out.size, size)
        for (i in 0 until n) {
            out[i] = buf[(head + i) % buf.size]
        }
        head = (head + n) % buf.size
        size -= n
        return n
    }

    @Synchronized
    fun clear() {
        head = 0
        size = 0
    }

    @Synchronized
    fun queued(): Int = size
}

/**
 * Streaming monitor processor: raw mic shorts in, effected stereo
 * shorts out, one small block at a time. Settings are passed fresh
 * per block by the caller. Safety for ears + feedback: soft ceiling
 * below full scale, gentle fade-in when turned on (no blast), and a
 * howl guard that ducks the monitor if the output sits pinned at
 * the ceiling (speaker feeding the mic) and recovers when it calms.
 */
class LiveMonitorProcessor(
    private val sampleRate: Int = SAMPLE_RATE
) {
    private val stack = LiveVocalStackProcessor(sampleRate)

    /** Grid voices sounding alongside (3.39): set by the
     *  caller while music plays, so monitoring over a busy
     *  song renders cheaper inside instead of the two
     *  threads together missing their deadlines. */
    @Volatile var externalGridVoices: Int = 0
    private var inBuf = FloatArray(0)
    private var outBuf = FloatArray(0)

    /** Running peak of the raw voice, for the normalize knob. */
    var rawPeak: Float = 0f
        private set

    /** Peak of the last output block (meter / howl guard). */
    var lastOutputPeak: Float = 0f
        private set

    /** 0..1 howl-guard duck amount currently applied. */
    var duck: Float = 0f
        private set

    private var fade = 0f
    private var pinnedBlocks = 0

    fun reset() {
        rawPeak = 0f
        lastOutputPeak = 0f
        duck = 0f
        fade = 0f
        pinnedBlocks = 0
        stack.reset()
    }

    /**
     * Process [count] mono mic frames from [input] into interleaved
     * stereo [out] (needs count*2). [volume] 0..1.5 is her Hear
     * Myself slider. Returns frames written.
     */
    fun processBlock(
        input: ShortArray, count: Int,
        clip: VocalClip?,
        preset: VocalPreset, params: VocalParams,
        bpm: Double, volume: Float,
        out: ShortArray,
        bypass: Boolean = false
    ): Int {
        val n = minOf(count, input.size, out.size / 2)
        if (n <= 0) return 0
        if (inBuf.size < n) {
            inBuf = FloatArray(n)
            outBuf = FloatArray(n * 2)
        }
        var blockPeak = 0f
        for (i in 0 until n) {
            val x = input[i] / 32768f
            inBuf[i] = x
            val a = abs(x)
            if (a > blockPeak) blockPeak = a
        }
        if (blockPeak > rawPeak) rawPeak = blockPeak
        stack.rawPeak = rawPeak
        // Crowded tier from the layer count she is monitoring:
        // a big stack renders cheaper inside instead of
        // underrunning the tiny monitor blocks (3.37). One
        // plain vocal stays full quality.
        stack.quality = VocalQuality.forLoad(
            stack.layerUnits(clip), externalGridVoices
        )
        // Reverse is impossible live; never let it mute/confuse.
        val liveParams = if (params.reverse) {
            params.copy().also { it.reverse = false }
        } else {
            params
        }
        stack.processBlock(
            inBuf, 0, n, clip, preset, liveParams, bpm,
            outBuf, 0, bypassAll = bypass
        )
        val vol = if (volume.isFinite()) volume.coerceIn(0f, 1.5f) else 0f
        // ~60 ms fade-in so turning it on never blasts.
        val fadeStep = 1f / (0.060f * sampleRate) // per sample
        var peak = 0f
        for (i in 0 until n) {
            if (fade < 1f) fade = minOf(1f, fade + fadeStep)
            val g = vol * fade * (1f - duck)
            for (ch in 0..1) {
                var v = outBuf[i * 2 + ch]
                if (!v.isFinite()) v = 0f
                // Soft ceiling: loud stays loud, never a square blast.
                v = (tanh((v * g / LiveMonitor.CEILING).toDouble()) *
                    LiveMonitor.CEILING).toFloat()
                val a = abs(v)
                if (a > peak) peak = a
                out[i * 2 + ch] =
                    (v.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
            }
        }
        lastOutputPeak = peak
        // Howl guard: mic pinned at full scale (speaker feeding
        // back into it, clipping) or output pinned near the
        // ceiling, block after block. Duck fast, recover slow.
        // A loud sung note clips a block or two, never 8 straight.
        if (blockPeak > 0.99f || peak > LiveMonitor.CEILING * 0.9f) {
            pinnedBlocks++
            if (pinnedBlocks >= 8) {
                duck = minOf(0.85f, duck + 0.15f)
            }
        } else {
            pinnedBlocks = 0
            if (duck > 0f) duck = maxOf(0f, duck - 0.01f)
        }
        return n
    }
}
