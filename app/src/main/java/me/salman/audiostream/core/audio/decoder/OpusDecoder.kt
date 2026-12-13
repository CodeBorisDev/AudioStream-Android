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

            // Standard RFC 7845 OpusHead header for 48kHz stereo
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
            logManager?.log("[Opus Decoder] Failed to initialize MediaCodec Opus decoder: ${e.localizedMessage}", LogLevel.ERROR)
            isInitialized = false
            false
        }
    }

    /**
     * Decodes a compressed Opus packet into 16-bit stereo PCM samples.
     * Returns an empty ShortArray if the codec is priming/waiting for output, or null on decode failure.
     */
    @Synchronized
    fun decode(opusData: ByteArray): ShortArray? {
        if (isReleased) return null
        if (opusData.isEmpty()) return getFadeOutSilenceBuffer()

        if (!isInitialized || mediaCodec == null) {
            if (!initialize()) return null
        }

        val codec = mediaCodec ?: return null

        try {
            // Drain any pending output first if input queue is currently full
            var inputIndex = codec.dequeueInputBuffer(5000L)
            if (inputIndex < 0) {
                drainAvailableOutput(codec, 1000L)
                inputIndex = codec.dequeueInputBuffer(5000L)
            }

            if (inputIndex >= 0) {
                val inputBuffer = codec.getInputBuffer(inputIndex)
                if (inputBuffer != null && inputBuffer.remaining() >= opusData.size) {
                    inputBuffer.clear()
                    inputBuffer.put(opusData)
                    codec.queueInputBuffer(inputIndex, 0, opusData.size, System.nanoTime() / 1000L, 0)
                }
            }

            return drainAvailableOutput(codec, 5000L)
        } catch (t: Throwable) {
            logManager?.log("[Opus Decoder] Decode error, resetting MediaCodec: ${t.localizedMessage}", LogLevel.WARNING)
            isInitialized = false
            releaseInternal()
            return null
        }
    }

    private fun drainAvailableOutput(codec: MediaCodec, firstTimeoutUs: Long): ShortArray {
        val bufferInfo = MediaCodec.BufferInfo()
        val chunks = mutableListOf<ShortArray>()
        var totalShorts = 0
        var timeoutUs = firstTimeoutUs

        while (true) {
            val outputIndex = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
            when {
                outputIndex >= 0 -> {
                    val outputBuffer = codec.getOutputBuffer(outputIndex)
                    if (outputBuffer != null && bufferInfo.size > 0 && outputBuffer.remaining() >= bufferInfo.size) {
                        outputBuffer.position(bufferInfo.offset)
                        outputBuffer.limit(bufferInfo.offset + bufferInfo.size)

                        val shortsNeeded = bufferInfo.size / 2
                        val chunk = ShortArray(shortsNeeded)
                        outputBuffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(chunk, 0, shortsNeeded)
                        chunks.add(chunk)
                        totalShorts += shortsNeeded

                        if (shortsNeeded >= 2) {
                            lastSampleLeft = chunk[shortsNeeded - 2]
                            lastSampleRight = chunk[shortsNeeded - 1]
                        }
                    }
                    codec.releaseOutputBuffer(outputIndex, false)
                    // Subsequent drains should be non-blocking
                    timeoutUs = 0L
                }
                outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED ||
                    outputIndex == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> {
                    timeoutUs = 2000L
                }
                else -> break
            }
        }

        if (chunks.isEmpty()) return ShortArray(0)
        if (chunks.size == 1) return chunks[0]

        val combined = ShortArray(totalShorts)
        var offset = 0
        for (chunk in chunks) {
            System.arraycopy(chunk, 0, combined, offset, chunk.size)
            offset += chunk.size
        }
        return combined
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
