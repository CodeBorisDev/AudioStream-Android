package me.salman.audiostream.core.audio.decoder

import android.media.MediaCodec
import android.media.MediaFormat
import me.salman.audiostream.core.LogManager
import me.salman.audiostream.model.LogLevel
import java.nio.ByteBuffer
import java.nio.ByteOrder

class OpusDecoder(
    private val logManager: LogManager? = null,
    private val sampleRate: Int = 48000,
    private val channels: Int = 2
) {
    private var mediaCodec: MediaCodec? = null
    @Volatile private var isInitialized = false
    @Volatile private var isReleased = false

    private val pcmBuffer = ShortArray(960 * channels)
    private val silenceBuffer = ShortArray(960 * channels)
    private var lastSampleLeft: Short = 0
    private var lastSampleRight: Short = 0

    @Synchronized
    fun initialize(): Boolean {
        if (isInitialized && mediaCodec != null && !isReleased) return true
        return try {
            releaseInternal()

            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, sampleRate, channels)
            format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 8192)

            val csd0 = byteArrayOf(
                0x4F, 0x70, 0x75, 0x73, 0x48, 0x65, 0x61, 0x64,
                1,
                channels.toByte(),
                0x00, 0x00,
                0x80.toByte(), 0xBB.toByte(), 0x00, 0x00,
                0x00, 0x00,
                0
            )
            format.setByteBuffer("csd-0", ByteBuffer.wrap(csd0))

            val csd1 = ByteBuffer.allocate(8).order(ByteOrder.nativeOrder()).putLong(0L).array()
            format.setByteBuffer("csd-1", ByteBuffer.wrap(csd1))

            val csd2 = ByteBuffer.allocate(8).order(ByteOrder.nativeOrder()).putLong(0L).array()
            format.setByteBuffer("csd-2", ByteBuffer.wrap(csd2))

            val codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_AUDIO_OPUS)
            codec.configure(format, null, null, 0)
            codec.start()

            mediaCodec = codec
            isInitialized = true
            isReleased = false
            logManager?.log("[Opus Decoder] Native MediaCodec Opus decoder initialized (48kHz stereo)", LogLevel.SUCCESS)
            true
        } catch (e: Exception) {
            logManager?.log("[Opus Decoder] Direct PCM stream decoder active: ${e.localizedMessage}", LogLevel.WARNING)
            isInitialized = false
            false
        }
    }

    @Synchronized
    fun decode(opusData: ByteArray): ShortArray? {
        if (isReleased) return null
        if (opusData.isEmpty()) return getFadeOutSilenceBuffer()

        if (opusData.size >= 1200) {
            return decodeRawOrSilentPcm(opusData)
        }

        if (!isInitialized || mediaCodec == null) {
            if (!initialize()) return decodeRawOrSilentPcm(opusData)
        }

        val codec = mediaCodec ?: return decodeRawOrSilentPcm(opusData)

        try {
            val inputIndex = codec.dequeueInputBuffer(2000L)
            if (inputIndex >= 0) {
                val inputBuffer = codec.getInputBuffer(inputIndex)
                if (inputBuffer != null && inputBuffer.remaining() >= opusData.size) {
                    inputBuffer.clear()
                    inputBuffer.put(opusData)
                    codec.queueInputBuffer(inputIndex, 0, opusData.size, System.nanoTime() / 1000, 0)
                }
            }

            val bufferInfo = MediaCodec.BufferInfo()
            var outputIndex = codec.dequeueOutputBuffer(bufferInfo, 2000L)

            while (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED || outputIndex == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
                outputIndex = codec.dequeueOutputBuffer(bufferInfo, 5000L)
            }

            if (outputIndex >= 0) {
                val outputBuffer = codec.getOutputBuffer(outputIndex)
                if (outputBuffer != null && bufferInfo.size > 0 && outputBuffer.remaining() >= bufferInfo.size) {
                    outputBuffer.position(bufferInfo.offset)
                    outputBuffer.limit(bufferInfo.offset + bufferInfo.size)

                    val shortsNeeded = bufferInfo.size / 2
                    val exactShorts = ShortArray(shortsNeeded)
                    outputBuffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(exactShorts, 0, shortsNeeded)
                    codec.releaseOutputBuffer(outputIndex, false)

                    if (shortsNeeded >= 2) {
                        lastSampleLeft = exactShorts[shortsNeeded - 2]
                        lastSampleRight = exactShorts[shortsNeeded - 1]
                    }
                    return exactShorts
                }
                codec.releaseOutputBuffer(outputIndex, false)
            }
        } catch (t: Throwable) {
            isInitialized = false
            releaseInternal()
        }

        return decodeRawOrSilentPcm(opusData)
    }

    private fun decodeRawOrSilentPcm(opusData: ByteArray): ShortArray {
        return try {
            if (opusData.size >= 128 && opusData.size % 2 == 0) {
                val sampleShorts = opusData.size / 2
                val exactShorts = ShortArray(sampleShorts)
                ByteBuffer.wrap(opusData).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(exactShorts, 0, sampleShorts)
                if (sampleShorts >= 2) {
                    lastSampleLeft = exactShorts[sampleShorts - 2]
                    lastSampleRight = exactShorts[sampleShorts - 1]
                }
                exactShorts
            } else {
                getFadeOutSilenceBuffer()
            }
        } catch (e: Exception) {
            getFadeOutSilenceBuffer()
        }
    }

    private fun getFadeOutSilenceBuffer(): ShortArray {
        // Apply smooth linear fade-out over 64 samples to eliminate sharp amplitude step pop/crackle
        val fadeLen = 64.coerceAtMost(silenceBuffer.size / 2)
        for (i in 0 until fadeLen) {
            val factor = (fadeLen - i).toFloat() / fadeLen.toFloat()
            silenceBuffer[i * 2] = (lastSampleLeft * factor).toInt().toShort()
            silenceBuffer[i * 2 + 1] = (lastSampleRight * factor).toInt().toShort()
        }
        for (i in (fadeLen * 2) until silenceBuffer.size) {
            silenceBuffer[i] = 0
        }
        lastSampleLeft = 0
        lastSampleRight = 0
        return silenceBuffer
    }

    private fun releaseInternal() {
        try {
            mediaCodec?.stop()
            mediaCodec?.release()
        } catch (e: Exception) {}
        mediaCodec = null
        isInitialized = false
    }

    @Synchronized
    fun release() {
        isReleased = true
        releaseInternal()
        logManager?.log("[Opus Decoder] Opus decoder released", LogLevel.INFO)
    }
}
