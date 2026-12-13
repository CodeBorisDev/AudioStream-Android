package me.salman.audiostream.core.audio.playback

import android.os.Process
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import me.salman.audiostream.core.LogManager
import me.salman.audiostream.core.audio.pcm.PCMFrameQueue
import me.salman.audiostream.model.LogLevel
import java.util.concurrent.Executors

class PlaybackWorker(
    private val pcmQueue: PCMFrameQueue,
    private val playbackEngine: PlaybackEngine,
    private val playbackStatistics: PlaybackStatistics,
    private val audioDeviceManager: AudioDeviceManager? = null,
    private val logManager: LogManager? = null
) {
    private var isWorking = false
    private var workerJob: Job? = null

    private val dedicatedDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(dedicatedDispatcher)

    fun startWorker(preBufferFrames: Int = 6) {
        stopWorker()
        pcmQueue.clear()
        isWorking = true
        audioDeviceManager?.updateActiveDevice()

        logManager?.log("[Playback Worker] Dedicated THREAD_PRIORITY_AUDIO 20ms playback worker initialized", LogLevel.SUCCESS)

        workerJob = scope.launch {
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            } catch (e: Exception) {}

            // Pre-buffer cushion before starting AudioTrack to prevent initial underrun
            val targetPreBuffer = preBufferFrames.coerceIn(1, 10)
            while (isWorking && pcmQueue.size() < targetPreBuffer) {
                try {
                    Thread.sleep(2L)
                } catch (_: InterruptedException) {
                    break
                }
            }

            if (!isWorking) return@launch

            if (!playbackEngine.start()) {
                logManager?.log("[Playback Worker] Failed to start PlaybackEngine", LogLevel.ERROR)
                return@launch
            }

            while (isWorking) {
                val frame = pcmQueue.poll(50L)
                if (frame != null) {
                    val startTime = System.currentTimeMillis()
                    val sizeToWrite = if (frame.dataSize > 0) frame.dataSize else frame.pcmData.size
                    var offset = 0
                    var writeFailed = false

                    while (isWorking && offset < sizeToWrite) {
                        val written = playbackEngine.write(frame.pcmData, offset, sizeToWrite - offset)
                        if (written > 0) {
                            offset += written
                        } else if (written == 0) {
                            try {
                                Thread.sleep(1L)
                            } catch (_: InterruptedException) {
                                writeFailed = true
                                break
                            }
                        } else {
                            writeFailed = true
                            break
                        }
                    }

                    val durationMs = (System.currentTimeMillis() - startTime).toFloat().coerceAtLeast(0.1f)
                    if (!writeFailed && offset > 0) {
                        playbackStatistics.recordFramePlayed(durationMs, pcmQueue.size())
                    } else if (writeFailed) {
                        playbackStatistics.recordFrameDropped()
                    }
                }
            }
        }
    }

    fun setVolume(volumePct: Float) {
        playbackEngine.setVolume(volumePct / 100f)
    }

    fun stopWorker() {
        if (isWorking) {
            isWorking = false
            workerJob?.cancel()
            workerJob = null
            pcmQueue.clear()
            playbackEngine.stop()
            logManager?.log("[Playback Worker] AudioTrack playback worker stopped", LogLevel.INFO)
        }
    }
}
