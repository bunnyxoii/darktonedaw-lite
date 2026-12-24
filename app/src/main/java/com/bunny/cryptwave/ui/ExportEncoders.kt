package com.bunny.cryptwave.ui

import com.bunny.cryptwave.engine.OutputStage

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Small-file audio export using the phone's own encoders (MediaCodec).
 *
 * - M4A: AAC-LC in an MPEG-4 container via MediaMuxer. Every Android phone
 *   has an AAC encoder, so this is the reliable small-file choice.
 * - MP3: only offered when MediaCodecList shows a real audio/mpeg encoder
 *   on this device. Most Android phones do not have one; the UI says so
 *   plainly instead of showing a dead button. When present, the encoder's
 *   raw MP3 frames are written straight to the .mp3 file.
 */
object ExportEncoders {

    private const val MIME_AAC = "audio/mp4a-latm"
    private const val MIME_MP3 = "audio/mpeg"
    private const val BIT_RATE = 192_000

    /** True only if this phone really has an MP3 encoder. */
    fun hasMp3Encoder(): Boolean {
        return try {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            list.codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { type ->
                    type.equals(MIME_MP3, ignoreCase = true)
                }
            }
        } catch (e: Exception) {
            false
        }
    }

    /** Encode interleaved stereo float PCM to an .m4a file (AAC). */
    fun encodeM4a(stereo: FloatArray, sampleRate: Int, outFile: File) {
        encode(stereo, sampleRate, MIME_AAC, outFile, useMuxer = true)
    }

    /** Encode interleaved stereo float PCM to a raw .mp3 file. */
    fun encodeMp3(stereo: FloatArray, sampleRate: Int, outFile: File) {
        encode(stereo, sampleRate, MIME_MP3, outFile, useMuxer = false)
    }

    private fun encode(
        stereo: FloatArray,
        sampleRate: Int,
        mime: String,
        outFile: File,
        useMuxer: Boolean
    ) {
        val pcm = floatToPcm16(stereo)
        val format = MediaFormat.createAudioFormat(mime, sampleRate, 2)
        format.setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
        format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
        if (mime == MIME_AAC) {
            format.setInteger(
                MediaFormat.KEY_AAC_PROFILE,
                MediaCodecInfo.CodecProfileLevel.AACObjectLC
            )
        }
        val codec = MediaCodec.createEncoderByType(mime)
        var muxer: MediaMuxer? = null
        var rawOut: FileOutputStream? = null
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            if (useMuxer) {
                muxer = MediaMuxer(
                    outFile.absolutePath,
                    MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
                )
            } else {
                rawOut = FileOutputStream(outFile)
            }

            val bufferInfo = MediaCodec.BufferInfo()
            var inputOffset = 0
            var inputDone = false
            var outputDone = false
            var muxerTrack = -1
            var muxerStarted = false
            val bytesPerSecond = sampleRate * 2 * 2 // stereo PCM16
            var fedBytes = 0L

            while (!outputDone) {
                // Feed input.
                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(10_000)
                    if (inputIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputIndex)
                        if (inputBuffer != null) {
                            inputBuffer.clear()
                            val remaining = pcm.size - inputOffset
                            val chunk = minOf(remaining, inputBuffer.capacity())
                            if (chunk > 0) {
                                inputBuffer.put(pcm, inputOffset, chunk)
                                inputOffset += chunk
                            }
                            val presentationTimeUs = fedBytes * 1_000_000L / bytesPerSecond
                            fedBytes += chunk
                            if (inputOffset >= pcm.size) {
                                codec.queueInputBuffer(
                                    inputIndex, 0, chunk, presentationTimeUs,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(
                                    inputIndex, 0, chunk, presentationTimeUs, 0
                                )
                            }
                        }
                    }
                }

                // Drain output.
                val outputIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                when {
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (useMuxer && !muxerStarted) {
                            muxerTrack = muxer!!.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outputIndex >= 0 -> {
                        val outputBuffer = codec.getOutputBuffer(outputIndex)
                        if (outputBuffer != null && bufferInfo.size > 0) {
                            val isCodecConfig =
                                bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                            if (useMuxer) {
                                // The muxer gets codec config from the format;
                                // writing config buffers as samples corrupts it.
                                if (!isCodecConfig && muxerStarted) {
                                    outputBuffer.position(bufferInfo.offset)
                                    outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                                    muxer!!.writeSampleData(muxerTrack, outputBuffer, bufferInfo)
                                }
                            } else {
                                val bytes = ByteArray(bufferInfo.size)
                                outputBuffer.position(bufferInfo.offset)
                                outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                                outputBuffer.get(bytes)
                                rawOut!!.write(bytes)
                            }
                        }
                        codec.releaseOutputBuffer(outputIndex, false)
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                    else -> {
                        // INFO_TRY_AGAIN_LATER etc.: keep looping. The input
                        // side always makes progress, so this terminates.
                        if (inputDone && outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                            // Brief pause to avoid a busy spin while the
                            // encoder flushes its last frames.
                            Thread.sleep(5)
                        }
                    }
                }
            }
        } finally {
            try {
                codec.stop()
            } catch (e: Exception) {
                // ignore
            }
            try {
                codec.release()
            } catch (e: Exception) {
                // ignore
            }
            try {
                muxer?.stop()
            } catch (e: Exception) {
                // ignore
            }
            try {
                muxer?.release()
            } catch (e: Exception) {
                // ignore
            }
            try {
                rawOut?.close()
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    private fun floatToPcm16(stereo: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(stereo.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in stereo) {
            val value = (OutputStage.softLimitSample(sample) * 32767f).toInt()
            buffer.putShort(value.toShort())
        }
        return buffer.array()
    }
}
