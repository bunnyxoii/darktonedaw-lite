package com.bunny.darktonedawlite.ui

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.bunny.darktonedawlite.engine.AudioTools
import com.bunny.darktonedawlite.engine.ImportLimits
import com.bunny.darktonedawlite.engine.SAMPLE_RATE
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Decode audio files with Android's own decoders (MediaExtractor +
 * MediaCodec): MP3, M4A/AAC, OGG Vorbis/Opus, FLAC and friends — whatever
 * this phone can decode. Output is interleaved stereo float at 48 kHz.
 *
 * Honest limits, said plainly in the app: if the phone has no decoder for
 * a file (WMA, AIFF, ALAC, some FLAC flavours...), loading fails with a
 * plain message telling the user to export WAV/MP3 from the other app.
 * Nothing is faked and no outside codec library is bundled.
 */
object AudioDecoder {

    class Decoded(val stereo48k: FloatArray, val sourceDescription: String)

    fun decode(context: Context, uri: Uri, displayName: String): Decoded {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            return decodeWith(extractor, displayName)
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException(plainFail(displayName, e))
        } finally {
            try { extractor.release() } catch (e: Exception) { /* ignore */ }
        }
    }

    fun decodeFile(file: File, displayName: String): Decoded {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            return decodeWith(extractor, displayName)
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException(plainFail(displayName, e))
        } finally {
            try { extractor.release() } catch (e: Exception) { /* ignore */ }
        }
    }

    private fun plainFail(displayName: String, e: Exception): String =
        "This phone could not decode \"$displayName\" (${e.message ?: "unknown error"}). " +
            "StaticBlack DAW Lite can load WAV, MP3, M4A, OGG and FLAC when the phone has a decoder " +
            "for them. WMA, AIFF and some other formats cannot be loaded directly — " +
            "export WAV or MP3 from the other app first, then load that."

    private fun decodeWith(extractor: MediaExtractor, displayName: String): Decoded {
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = f
                break
            }
        }
        val trackFormat = format ?: throw IllegalArgumentException(
            "\"$displayName\" has no audio track in it, so there is nothing to load."
        )
        val mime = trackFormat.getString(MediaFormat.KEY_MIME) ?: "audio"
        val durationUs = if (trackFormat.containsKey(MediaFormat.KEY_DURATION)) {
            trackFormat.getLong(MediaFormat.KEY_DURATION)
        } else -1L
        if (durationUs > 0) {
            ImportLimits.checkClipSeconds(durationUs / 1_000_000.0, "\"$displayName\"")
        }
        extractor.selectTrack(trackIndex)

        val codec = try {
            MediaCodec.createDecoderByType(mime)
        } catch (e: Exception) {
            throw IllegalArgumentException(plainFail(displayName, e))
        }
        try {
            codec.configure(trackFormat, null, null, 0)
            codec.start()
            var sampleRate = if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else SAMPLE_RATE
            var channels = if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 2
            var pcmEncoding = android.media.AudioFormat.ENCODING_PCM_16BIT

            val chunks = ArrayList<FloatArray>()
            var totalFrames = 0L
            val maxFrames = (ImportLimits.MAX_CLIP_SECONDS * 192000).toLong()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var guard = 0
            while (!outputDone) {
                if (++guard > 2_000_000) {
                    throw IllegalArgumentException(
                        "Decoding \"$displayName\" took too long and was stopped. Try a shorter file."
                    )
                }
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val inBuf = codec.getInputBuffer(inIndex)
                        if (inBuf != null) {
                            val size = extractor.readSampleData(inBuf, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(
                                    inIndex, 0, 0, 0,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(
                                    inIndex, 0, size, extractor.sampleTime, 0
                                )
                                extractor.advance()
                            }
                        }
                    }
                }
                val outIndex = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = codec.outputFormat
                        if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    }
                    outIndex >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIndex)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val floats = pcmToFloats(outBuf, pcmEncoding)
                            chunks.add(floats)
                            totalFrames += floats.size / maxOf(1, channels)
                            if (totalFrames > maxFrames) {
                                throw IllegalArgumentException(
                                    "\"$displayName\" is longer than " +
                                        "${ImportLimits.MAX_CLIP_SECONDS.toInt()} seconds. " +
                                        "Trim it shorter first, or load a piece of it."
                                )
                            }
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            val totalSamples = chunks.sumOf { it.size }
            require(totalSamples > 0) {
                "No sound came out of \"$displayName\". The file may be damaged."
            }
            val joined = FloatArray(totalSamples)
            var pos = 0
            for (chunk in chunks) {
                chunk.copyInto(joined, pos)
                pos += chunk.size
            }
            val safeChannels = channels.coerceIn(1, 2)
            val seconds = joined.size.toDouble() / safeChannels / sampleRate
            ImportLimits.checkClipSeconds(seconds, "\"$displayName\"")
            val stereo = AudioTools.toStereo48k(joined, safeChannels, sampleRate)
            return Decoded(stereo, "$mime, $sampleRate Hz, $channels channel(s)")
        } finally {
            try { codec.stop() } catch (e: Exception) { /* ignore */ }
            try { codec.release() } catch (e: Exception) { /* ignore */ }
        }
    }

    private fun pcmToFloats(buffer: ByteBuffer, encoding: Int): FloatArray {
        buffer.order(ByteOrder.LITTLE_ENDIAN)
        return when (encoding) {
            android.media.AudioFormat.ENCODING_PCM_FLOAT -> {
                val count = buffer.remaining() / 4
                val out = FloatArray(count)
                val floats = buffer.asFloatBuffer()
                floats.get(out)
                out
            }
            android.media.AudioFormat.ENCODING_PCM_8BIT -> {
                val count = buffer.remaining()
                FloatArray(count) { ((buffer.get().toInt() and 0xFF) - 128) / 128f }
            }
            else -> { // 16-bit, the normal case
                val count = buffer.remaining() / 2
                val out = FloatArray(count)
                val shorts = buffer.asShortBuffer()
                for (i in 0 until count) out[i] = shorts.get(i) / 32768f
                out
            }
        }
    }
}
