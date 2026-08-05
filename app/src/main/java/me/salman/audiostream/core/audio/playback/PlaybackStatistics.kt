package me.salman.audiostream.core.audio.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PlaybackStatisticsData(
    val isPlaybackRunning: Boolean = false,
    val playbackState: String = "Idle",
    val framesPlayed: Long = 0,
    val framesDropped: Long = 0,
    val underruns: Int = 0,
    val playbackLatencyMs: Float = 0f,
    val maxWriteDurationMs: Float = 0f,
    val audioTrackWritesPerSec: Float = 0f,
    val audioTrackWriteDurationMs: Float = 0f,
    val pcmQueueSize: Int = 0,
    val currentAudioDevice: String = "Phone Speaker",
    val currentVolume: Float = 85f,
    val sampleRate: Int = 48000
)

class PlaybackStatistics {
    private val _stats = MutableStateFlow(PlaybackStatisticsData())
    val stats: StateFlow<PlaybackStatisticsData> = _stats.asStateFlow()

    private var lastCalcTime = System.currentTimeMillis()
    private var writesSinceCalc = 0
    private var maxWriteMs = 0f

    @Synchronized
    fun recordFramePlayed(writeDurationMs: Float, qSize: Int = 0) {
        val now = System.currentTimeMillis()
        writesSinceCalc++

        if (writeDurationMs > maxWriteMs) {
            maxWriteMs = writeDurationMs
        }

        val elapsed = now - lastCalcTime
        if (elapsed >= 1000) {
            val wps = (writesSinceCalc * 1000f) / elapsed.toFloat()
            _stats.update { current ->
                current.copy(
                    framesPlayed = current.framesPlayed + writesSinceCalc,
                    playbackLatencyMs = writeDurationMs,
                    maxWriteDurationMs = maxWriteMs,
                    audioTrackWritesPerSec = wps,
                    audioTrackWriteDurationMs = writeDurationMs,
                    pcmQueueSize = qSize
                )
            }
            lastCalcTime = now
            writesSinceCalc = 0
        } else {
            _stats.update { current ->
                current.copy(
                    framesPlayed = current.framesPlayed + 1,
                    playbackLatencyMs = writeDurationMs,
                    maxWriteDurationMs = maxWriteMs,
                    audioTrackWriteDurationMs = writeDurationMs,
                    pcmQueueSize = qSize
                )
            }
        }
    }

    fun setPlaybackState(running: Boolean, state: String) {
        _stats.update { it.copy(isPlaybackRunning = running, playbackState = state) }
    }

    fun setAudioDevice(deviceName: String) {
        _stats.update { it.copy(currentAudioDevice = deviceName) }
    }

    fun setVolume(volume: Float) {
        _stats.update { it.copy(currentVolume = volume) }
    }

    fun recordUnderrun() {
        _stats.update { current ->
            current.copy(underruns = current.underruns + 1)
        }
    }

    fun recordFrameDropped() {
        _stats.update { current ->
            current.copy(framesDropped = current.framesDropped + 1)
        }
    }

    fun reset() {
        lastCalcTime = System.currentTimeMillis()
        writesSinceCalc = 0
        maxWriteMs = 0f
        _stats.value = PlaybackStatisticsData()
    }
}
