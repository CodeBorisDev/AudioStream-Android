package me.salman.audiostream.core.network.receiver

import android.os.Process
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import me.salman.audiostream.core.LogManager
import me.salman.audiostream.core.audio.buffer.JitterBuffer
import me.salman.audiostream.core.network.protocol.AudioPacketParser
import me.salman.audiostream.model.LogLevel
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.util.concurrent.Executors

class UdpReceiver(
    private val jitterBuffer: JitterBuffer,
    private val receiveStatistics: ReceiveStatistics,
    private val logManager: LogManager? = null
) {
    private var isReceiving = false
    private var receiveJob: Job? = null

    // Dedicated single-thread dispatcher for high-priority UDP socket receiving
    private val dedicatedDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(dedicatedDispatcher)

    private val receiveBuffer = ByteArray(4096)
    private val datagramPacket = DatagramPacket(receiveBuffer, receiveBuffer.size)

    fun startReceiving(socket: DatagramSocket) {
        stopReceiving()
        isReceiving = true
        logManager?.log("[Audio Receiver] Dedicated THREAD_PRIORITY_URGENT_AUDIO UDP receiver started", LogLevel.SUCCESS)

        receiveJob = scope.launch {
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            } catch (e: Exception) {}

            while (isReceiving && !socket.isClosed) {
                try {
                    datagramPacket.length = receiveBuffer.size
                    socket.receive(datagramPacket)

                    val audioPacket = AudioPacketParser.parseAudioPacket(datagramPacket.data, datagramPacket.length)
                    if (audioPacket != null) {
                        jitterBuffer.push(audioPacket)
                    } else {
                        receiveStatistics.recordInvalidPacket()
                    }
                } catch (e: Exception) {
                    // Socket timeout or closed on disconnect
                }
            }
        }
    }

    fun stopReceiving() {
        if (isReceiving) {
            isReceiving = false
            receiveJob?.cancel()
            jitterBuffer.stop()
            logManager?.log("[Audio Receiver] UDP Audio Receiver stopped", LogLevel.INFO)
        }
    }
}
