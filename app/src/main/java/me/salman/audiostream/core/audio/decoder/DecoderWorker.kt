package me.salman.audiostream.core.audio.decoder

import android.os.Process
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import me.salman.audiostream.core.LogManager
import me.salman.audiostream.core.audio.buffer.ReceivedPacketQueue
import me.salman.audiostream.core.audio.pcm.PCMFrame
import me.salman.audiostream.core.audio.pcm.PCMFrameQueue
import me.salman.audiostream.model.LogLevel
import java.util.concurrent.Executors

class DecoderWorker(
    private val packetQueue: ReceivedPacketQueue,
    private val pcmQueue: PCMFrameQueue,
    private val opusDecoder: OpusDecoder,
    private val decoderStatistics: DecoderStatistics,
    private val logManager: LogManager? = null
) {
    private var isWorking = false
    private var workerJob: Job? = null

    // Dedicated single-thread dispatcher for Opus decoding
    private val dedicatedDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(dedicatedDispatcher)

    private val framePool = Array(20) { PCMFrame() }
    private var poolIndex = 0

    fun startWorker() {
        stopWorker()
        packetQueue.clear()
        isWorking = true
        opusDecoder.initialize()
        decoderStatistics.setRunning(true)
        logManager?.log("[Decoder Worker] Dedicated THREAD_PRIORITY_AUDIO decoder started", LogLevel.SUCCESS)

        workerJob = scope.launch {
            // Set real-time Linux kernel thread priority (-16)
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            } catch (e: Exception) {}

            while (isWorking) {
                val packet = packetQueue.poll(50L)
                if (packet != null) {
                    val startTime = System.currentTimeMillis()
                    val decodedPcm = opusDecoder.decode(packet.payload)
                    val decodeLatency = (System.currentTimeMillis() - startTime).toFloat().coerceAtLeast(0.1f)

                    if (decodedPcm != null) {
                        if (decodedPcm.isNotEmpty()) {
                            val frame = PCMFrame()
                            frame.copyFrom(decodedPcm, decodedPcm.size, packet.timestamp)
                            pcmQueue.offer(frame)
                            decoderStatistics.recordFrameDecoded(decodeLatency, pcmQueue.fillPercentage(), packetQueue.size())
                        }
                    } else {
                        decoderStatistics.recordDecodeError()
                    }
                }
            }
        }
    }

    fun stopWorker() {
        if (isWorking) {
            isWorking = false
            workerJob?.cancel()
            workerJob = null
            packetQueue.clear()
            opusDecoder.release()
            decoderStatistics.setRunning(false)
            logManager?.log("[Decoder Worker] Opus decoder worker stopped", LogLevel.INFO)
        }
    }
}
