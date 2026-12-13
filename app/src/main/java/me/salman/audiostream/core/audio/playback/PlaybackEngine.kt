package me.salman.audiostream.core.audio.playback

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import me.salman.audiostream.core.LogManager
import me.salman.audiostream.model.LogLevel

class PlaybackEngine(
    private val logManager: LogManager? = null,
    private val playbackStatistics: PlaybackStatistics? = null,
    private val sampleRate: Int = 48000,
    private val channels: Int = 2
) {
    private var audioTrack: AudioTrack? = null
    private var isPlaying = false
    private var volume = 1.0f

    fun initialize(): Boolean {
        if (audioTrack != null) return true

        return try {
            val channelConfig = AudioFormat.CHANNEL_OUT_STEREO
            val encoding = AudioFormat.ENCODING_PCM_16BIT
            val minBufferSize = AudioTrack.getMinBufferSize(sampleRate, channelConfig, encoding)
            // minBuffer * 4 (~120ms hardware buffer) to guarantee glitch-free playback
            val bufferSize = (minBufferSize * 4).coerceAtLeast(24576)

            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()

            val format = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setChannelMask(channelConfig)
                .setEncoding(encoding)
                .build()

            val builder = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }

            audioTrack = builder.build()
            setVolume(volume)

            logManager?.log("[AudioTrack Engine] Low-latency 48kHz AudioTrack flywheel initialized (buffer: ${bufferSize}B / ~120ms)", LogLevel.SUCCESS)
            true
        } catch (e: Exception) {
            logManager?.log("[AudioTrack Engine] Error initializing AudioTrack: ${e.localizedMessage}", LogLevel.ERROR)
            false
        }
    }

    fun start(): Boolean {
        if (!initialize()) return false
        return try {
            audioTrack?.play()
            isPlaying = true
            playbackStatistics?.setPlaybackState(true, "Playing")
            logManager?.log("[AudioTrack Engine] AudioTrack hardware playback started", LogLevel.SUCCESS)
            true
        } catch (e: Exception) {
            logManager?.log("[AudioTrack Engine] Error starting AudioTrack: ${e.localizedMessage}", LogLevel.ERROR)
            false
        }
    }

    fun write(pcmData: ShortArray, offset: Int = 0, size: Int = pcmData.size - offset): Int {
        val track = audioTrack ?: return -1
        if (size <= 0 || offset >= pcmData.size) return 0
        return try {
            val writeMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                AudioTrack.WRITE_NON_BLOCKING
            } else {
                AudioTrack.WRITE_BLOCKING
            }
            val safeSize = size.coerceAtMost(pcmData.size - offset)
            val written = track.write(pcmData, offset, safeSize, writeMode)
            if (written < 0) {
                playbackStatistics?.recordUnderrun()
                logManager?.log("[AudioTrack Engine] Write underrun code: $written", LogLevel.WARNING)
            }
            written
        } catch (e: Exception) {
            playbackStatistics?.recordUnderrun()
            -1
        }
    }

    fun setVolume(vol: Float) {
        this.volume = vol.coerceIn(0f, 1f)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                audioTrack?.setVolume(volume)
            } else {
                @Suppress("DEPRECATION")
                audioTrack?.setStereoVolume(volume, volume)
            }
            playbackStatistics?.setVolume(volume * 100f)
        } catch (e: Exception) {}
    }

    fun pause() {
        try {
            audioTrack?.pause()
            isPlaying = false
            playbackStatistics?.setPlaybackState(false, "Paused")
            logManager?.log("[AudioTrack Engine] Playback paused", LogLevel.INFO)
        } catch (e: Exception) {}
    }

    fun stop() {
        try {
            audioTrack?.stop()
            audioTrack?.flush()
            isPlaying = false
            playbackStatistics?.setPlaybackState(false, "Stopped")
            logManager?.log("[AudioTrack Engine] Playback stopped", LogLevel.INFO)
        } catch (e: Exception) {}
    }

    fun release() {
        stop()
        try {
            audioTrack?.release()
        } catch (e: Exception) {}
        audioTrack = null
        isPlaying = false
        playbackStatistics?.setPlaybackState(false, "Idle")
        logManager?.log("[AudioTrack Engine] AudioTrack released", LogLevel.INFO)
    }
}
