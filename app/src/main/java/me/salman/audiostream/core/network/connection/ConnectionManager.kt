package me.salman.audiostream.core.network.connection

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.salman.audiostream.core.LogManager
import me.salman.audiostream.core.audio.decoder.DecoderWorker
import me.salman.audiostream.core.audio.playback.PlaybackWorker
import me.salman.audiostream.core.network.protocol.PacketParser
import me.salman.audiostream.core.network.protocol.PacketSerializer
import me.salman.audiostream.core.network.protocol.ProtocolVersion
import me.salman.audiostream.core.network.receiver.ReceiveStatistics
import me.salman.audiostream.core.network.receiver.UdpReceiver
import me.salman.audiostream.model.ConnectionState
import me.salman.audiostream.model.LogLevel
import me.salman.audiostream.model.ServerInfo
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

class ConnectionManager(
    private val logManager: LogManager? = null,
    private val udpReceiver: UdpReceiver? = null,
    private val receiveStatistics: ReceiveStatistics? = null,
    private val decoderWorker: DecoderWorker? = null,
    private val playbackWorker: PlaybackWorker? = null,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _serverInfo = MutableStateFlow(
        ServerInfo(
            serverName = "AudioStream Server",
            ipAddress = "192.168.1.101",
            port = 5000
        )
    )
    val serverInfo: StateFlow<ServerInfo> = _serverInfo.asStateFlow()

    private val _currentDeviceName = MutableStateFlow("AudioStream Server (192.168.1.101:5000)")
    val currentDeviceName: StateFlow<String> = _currentDeviceName.asStateFlow()

    private var heartbeatJob: Job? = null
    private var socket: DatagramSocket? = null
    private var targetIp: String = "192.168.1.101"
    private var targetPort: Int = ProtocolVersion.DEFAULT_PORT
    private var sessionId: Int = 1001

    fun setTargetServer(ip: String, port: Int, deviceName: String) {
        targetIp = ip
        targetPort = port
        _currentDeviceName.value = "$deviceName ($ip:$port)"
        _connectionState.value = ConnectionState.DISCONNECTED
        _serverInfo.value = _serverInfo.value.copy(
            serverName = deviceName,
            ipAddress = ip,
            port = port,
            status = "Ready"
        )
    }

    fun clearTargetServer() {
        heartbeatJob?.cancel()
        sendDisconnectPacket()
        udpReceiver?.stopReceiving()
        decoderWorker?.stopWorker()
        playbackWorker?.stopWorker()
        receiveStatistics?.reset()
        try {
            socket?.close()
        } catch (e: Exception) {}
        socket = null
        _connectionState.value = ConnectionState.DISCONNECTED
        _currentDeviceName.value = "No Server Selected"
        _serverInfo.value = ServerInfo(
            serverName = "No Server Selected",
            ipAddress = "--",
            port = 0,
            status = "No Server"
        )
        logManager?.log("No target server selected", LogLevel.INFO)
    }

    private fun isValidIpv4(ip: String): Boolean {
        val parts = ip.split(".")
        if (parts.size != 4) return false
        return parts.all { part ->
            val num = part.toIntOrNull()
            num != null && num in 0..255
        }
    }

    fun connect(ip: String = targetIp, port: Int = targetPort, deviceName: String = "AudioStream Server") {
        targetIp = ip
        targetPort = port
        _currentDeviceName.value = "$deviceName ($ip:$port)"

        scope.launch {
            heartbeatJob?.cancel()
            heartbeatJob = null
            udpReceiver?.stopReceiving()
            decoderWorker?.stopWorker()
            playbackWorker?.stopWorker()
            receiveStatistics?.reset()

            try {
                if (socket != null && !socket!!.isClosed) {
                    socket?.close()
                }
            } catch (e: Exception) {}
            socket = null

            _connectionState.value = ConnectionState.SEARCHING
            logManager?.log("[App -> Server] Initiating UDP handshake to $ip:$port", LogLevel.INFO)

            if (!isValidIpv4(ip)) {
                _connectionState.value = ConnectionState.FAILED
                _serverInfo.value = _serverInfo.value.copy(status = "Invalid IP Syntax")
                logManager?.log("[Connection Error] '$ip' is not a valid IPv4 address (octets 0-255)", LogLevel.ERROR)
                return@launch
            }

            delay(150)
            _connectionState.value = ConnectionState.CONNECTING
            logManager?.log("[UDP Sent] HELLO packet (Type 3, Magic 0x4153) sent to $ip:$port...", LogLevel.INFO)

            try {
                val newSocket = DatagramSocket()
                newSocket.receiveBufferSize = 1024 * 1024 // 1 MB OS kernel socket buffer to prevent packet drops
                newSocket.soTimeout = 1500
                socket = newSocket

                val destAddr = InetAddress.getByName(ip)
                val helloBytes = PacketSerializer.serializeHello("Android Client", sessionId)
                val helloPacket = DatagramPacket(helloBytes, helloBytes.size, destAddr, port)

                val startTime = System.currentTimeMillis()
                newSocket.send(helloPacket)

                val receiveBuffer = ByteArray(1024)
                val receivePacket = DatagramPacket(receiveBuffer, receiveBuffer.size)

                try {
                    newSocket.receive(receivePacket)
                    val senderIp = receivePacket.address.hostAddress
                    val header = PacketParser.parseHeader(receivePacket.data, receivePacket.length)

                    if (header != null && (senderIp == ip || senderIp == destAddr.hostAddress)) {
                        val realRtt = (System.currentTimeMillis() - startTime).toInt().coerceAtLeast(1)
                        val parsedInfo = PacketParser.parseServerInfo(receivePacket.data, receivePacket.length, ip)

                        _serverInfo.value = _serverInfo.value.copy(
                            serverName = if (parsedInfo.serverName.isNotBlank()) parsedInfo.serverName else deviceName,
                            ipAddress = ip,
                            port = port,
                            status = "Streaming",
                            latencyMs = realRtt
                        )

                        _connectionState.value = ConnectionState.STREAMING
                        logManager?.log("[Connected] Server ($ip:$port) acknowledged handshake (${realRtt}ms RTT)", LogLevel.SUCCESS)

                        // Start UDP Audio Receiver, Opus Decoder, and AudioTrack Playback Engine
                        udpReceiver?.startReceiving(newSocket)
                        decoderWorker?.startWorker()
                        playbackWorker?.startWorker()
                        startHeartbeatLoop()
                    } else {
                        _connectionState.value = ConnectionState.FAILED
                        _serverInfo.value = _serverInfo.value.copy(
                            serverName = deviceName,
                            ipAddress = ip,
                            port = port,
                            status = "Invalid Response"
                        )
                        logManager?.log("[Connection Failed] Unexpected packet response from $senderIp (expected $ip)", LogLevel.ERROR)
                    }
                } catch (e: SocketTimeoutException) {
                    _connectionState.value = ConnectionState.FAILED
                    _serverInfo.value = _serverInfo.value.copy(
                        serverName = deviceName,
                        ipAddress = ip,
                        port = port,
                        status = "No Response"
                    )
                    logManager?.log("[Connection Failed] No AudioStream server responded at $ip:$port (Timeout after 1.5s)", LogLevel.ERROR)
                }
            } catch (e: Exception) {
                _connectionState.value = ConnectionState.FAILED
                _serverInfo.value = _serverInfo.value.copy(
                    serverName = deviceName,
                    ipAddress = ip,
                    port = port,
                    status = "Unreachable"
                )
                logManager?.log("[Connection Failed] Network error reaching $ip:$port - ${e.localizedMessage}", LogLevel.ERROR)
            }
        }
    }

    fun disconnect() {
        scope.launch {
            heartbeatJob?.cancel()
            sendDisconnectPacket()
            udpReceiver?.stopReceiving()
            decoderWorker?.stopWorker()
            playbackWorker?.stopWorker()
            receiveStatistics?.reset()
            try {
                socket?.close()
            } catch (e: Exception) {}
            socket = null
            _connectionState.value = ConnectionState.DISCONNECTED
            logManager?.log("[Disconnected] Disconnected from server", LogLevel.INFO)
        }
    }

    private fun sendDisconnectPacket() {
        try {
            if (socket != null && !socket!!.isClosed) {
                val destAddr = InetAddress.getByName(targetIp)
                val disconnectBytes = PacketSerializer.serializeDisconnect(sessionId)
                val packet = DatagramPacket(disconnectBytes, disconnectBytes.size, destAddr, targetPort)
                socket?.send(packet)
            }
        } catch (e: Exception) {
            // Ignore socket error on close
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            var seq = 0
            while (_connectionState.value == ConnectionState.CONNECTED || _connectionState.value == ConnectionState.STREAMING) {
                delay(ProtocolVersion.HEARTBEAT_INTERVAL_MS)
                seq++
                try {
                    val destAddr = InetAddress.getByName(targetIp)
                    val pingBytes = PacketSerializer.serializeHeartbeat(seq, sessionId)
                    val packet = DatagramPacket(pingBytes, pingBytes.size, destAddr, targetPort)
                    
                    val startTime = System.currentTimeMillis()
                    socket?.send(packet)
                    val realRtt = (System.currentTimeMillis() - startTime).toInt().coerceAtLeast(1)

                    _serverInfo.value = _serverInfo.value.copy(latencyMs = realRtt)
                    logManager?.log("[Heartbeat] Ping #$seq delivered to $targetIp:$targetPort (${realRtt}ms RTT)", LogLevel.DEBUG)
                } catch (e: Exception) {
                    logManager?.log("[Heartbeat Timeout] Heartbeat failed for $targetIp:$targetPort", LogLevel.WARNING)
                    handleReconnect()
                    break
                }
            }
        }
    }

    private fun handleReconnect() {
        scope.launch {
            _connectionState.value = ConnectionState.RECONNECTING
            logManager?.log("[Reconnect] Reconnecting to $targetIp:$targetPort...", LogLevel.WARNING)
            delay(2000)
            connect(targetIp, targetPort, _serverInfo.value.serverName)
        }
    }
}
