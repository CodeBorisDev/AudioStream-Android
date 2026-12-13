package me.salman.audiostream.core.network.receiver

import android.os.Process
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import me.salman.audiostream.core.LogManager
import me.salman.audiostream.core.audio.buffer.JitterBuffer
import me.salman.audiostream.core.audio.model.AudioPacket
import me.salman.audiostream.core.network.protocol.PacketParser
import me.salman.audiostream.core.network.protocol.PacketType
import me.salman.audiostream.core.network.protocol.ProtocolVersion
import me.salman.audiostream.model.LogLevel
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.net.Socket
import java.util.concurrent.Executors

class TcpReceiver(
    private val jitterBuffer: JitterBuffer,
    private val receiveStatistics: ReceiveStatistics,
    private val logManager: LogManager? = null
) {
    @Volatile
    private var isReceiving = false
    private var receiveJob: Job? = null

    private val dedicatedDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(dedicatedDispatcher)

    fun startReceiving(
        socket: Socket,
        existingInputStream: DataInputStream? = null,
        onServerInfo: (String) -> Unit,
        onDisconnected: (String?) -> Unit
    ) {
        stopReceiving()
        isReceiving = true
        logManager?.log("[USB Direct] Dedicated THREAD_PRIORITY_URGENT_AUDIO TCP receiver started", LogLevel.SUCCESS)

        receiveJob = scope.launch {
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            } catch (_: Exception) {}

            val headerBuffer = ByteArray(ProtocolVersion.HEADER_WIRE_SIZE)

            try {
                val inputStream = existingInputStream
                    ?: DataInputStream(BufferedInputStream(socket.getInputStream(), 65536))

                while (isReceiving && !socket.isClosed) {
                    inputStream.readFully(headerBuffer)
                    val header = PacketParser.parseHeader(headerBuffer, ProtocolVersion.HEADER_WIRE_SIZE)

                    if (header == null) {
                        receiveStatistics.recordInvalidPacket()
                        logManager?.log("[USB Direct] Invalid packet header received (magic/version mismatch)", LogLevel.ERROR)
                        if (isReceiving) {
                            isReceiving = false
                            jitterBuffer.stop()
                            onDisconnected("Invalid TCP frame header")
                        }
                        break
                    }

                    val payload = if (header.payloadSize > 0) {
                        ByteArray(header.payloadSize).also { inputStream.readFully(it) }
                    } else {
                        ByteArray(0)
                    }

                    when (header.type) {
                        PacketType.SERVER_INFO -> {
                            val serverName = if (payload.isNotEmpty()) {
                                String(payload, Charsets.UTF_8).trim().ifBlank { "AudioStream Server (USB)" }
                            } else {
                                "AudioStream Server (USB)"
                            }
                            onServerInfo(serverName)
                        }

                        PacketType.AUDIO -> {
                            if (payload.isNotEmpty()) {
                                val audioPacket = AudioPacket(
                                    sequenceNumber = header.sequence.toLong() and 0xFFFFFFFFL,
                                    timestamp = header.timestamp,
                                    sessionId = header.sessionId,
                                    payload = payload,
                                    payloadSize = header.payloadSize,
                                    receiveTimeMs = System.currentTimeMillis()
                                )
                                jitterBuffer.push(audioPacket)
                            } else {
                                receiveStatistics.recordInvalidPacket()
                            }
                        }

                        PacketType.DISCONNECT -> {
                            logManager?.log("[USB Direct] Server closed session (DISCONNECT)", LogLevel.INFO)
                            if (isReceiving) {
                                isReceiving = false
                                jitterBuffer.stop()
                                onDisconnected(null)
                            }
                            break
                        }

                        PacketType.HEARTBEAT,
                        PacketType.DISCOVER_SERVER,
                        PacketType.HELLO -> {
                            // Control packets acknowledged without audio jitter tracking
                        }
                    }
                }
            } catch (_: EOFException) {
                if (isReceiving) {
                    isReceiving = false
                    jitterBuffer.stop()
                    onDisconnected("Server closed USB TCP connection")
                }
            } catch (e: Exception) {
                if (isReceiving) {
                    isReceiving = false
                    jitterBuffer.stop()
                    onDisconnected(e.localizedMessage ?: "USB TCP connection error")
                }
            }
        }
    }

    fun stopReceiving() {
        if (isReceiving) {
            isReceiving = false
            receiveJob?.cancel()
            receiveJob = null
            jitterBuffer.stop()
            logManager?.log("[USB Direct] TCP Audio Receiver stopped", LogLevel.INFO)
        }
    }
}
