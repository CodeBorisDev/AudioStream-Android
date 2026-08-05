package me.salman.audiostream.core.audio.decoder

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class DecoderStatisticsData(
    val isDecoderRunning: Boolean = false,
    val framesDecoded: Long = 0,
    val decodeErrors: Long = 0,
    val decoderLatencyMs: Float = 0f,
    val maxDecodeLatencyMs: Float = 0f,
    val decoderFps: Float = 0f,
    val decodeQueueSize: Int = 0,
    val sampleRate: Int = 48000,
    val channels: Int = 2,
    val pcmQueueFillPct: Float = 0f
)

class DecoderStatistics {
    private val _stats = MutableStateFlow(DecoderStatisticsData())
    val stats: StateFlow<DecoderStatisticsData> = _stats.asStateFlow()

    private var lastCalcTime = System.currentTimeMillis()
    private var framesSinceCalc = 0
    private var maxDecodeMs = 0f

    @Synchronized
    fun recordFrameDecoded(latencyMs: Float, pcmQueueFillPct: Float, rawQueueSize: Int = 0) {
        val now = System.currentTimeMillis()
        framesSinceCalc++

        if (latencyMs > maxDecodeMs) {
            maxDecodeMs = latencyMs
        }

        val elapsed = now - lastCalcTime
        if (elapsed >= 1000) {
            val fps = (framesSinceCalc * 1000f) / elapsed.toFloat()
            _stats.update { current ->
                current.copy(
                    framesDecoded = current.framesDecoded + framesSinceCalc,
                    decoderLatencyMs = latencyMs,
                    maxDecodeLatencyMs = maxDecodeMs,
                    decoderFps = fps,
                    decodeQueueSize = rawQueueSize,
                    pcmQueueFillPct = pcmQueueFillPct
                )
            }
            lastCalcTime = now
            framesSinceCalc = 0
        } else {
            _stats.update { current ->
                current.copy(
                    framesDecoded = current.framesDecoded + 1,
                    decoderLatencyMs = latencyMs,
                    maxDecodeLatencyMs = maxDecodeMs,
                    decodeQueueSize = rawQueueSize,
                    pcmQueueFillPct = pcmQueueFillPct
                )
            }
        }
    }

    fun setRunning(running: Boolean) {
        _stats.update { it.copy(isDecoderRunning = running) }
    }

    fun recordDecodeError() {
        _stats.update { current ->
            current.copy(decodeErrors = current.decodeErrors + 1)
        }
    }

    fun reset() {
        lastCalcTime = System.currentTimeMillis()
        framesSinceCalc = 0
        maxDecodeMs = 0f
        _stats.value = DecoderStatisticsData()
    }
}
