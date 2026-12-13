package me.salman.audiostream.core.network.connection

import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.salman.audiostream.core.LogManager
import me.salman.audiostream.core.audio.buffer.JitterBuffer
import me.salman.audiostream.core.audio.decoder.DecoderWorker
import me.salman.audiostream.core.audio.model.AudioPacket
import me.salman.audiostream.core.audio.playback.PlaybackWorker
import me.salman.audiostream.core.network.protocol.PacketParser
import me.salman.audiostream.core.network.protocol.PacketSerializer
import me.salman.audiostream.core.network.protocol.PacketType
import me.salman.audiostream.core.network.protocol.ProtocolVersion
import me.salman.audiostream.core.network.receiver.ReceiveStatistics
import me.salman.audiostream.core.network.receiver.TcpReceiver
import me.salman.audiostream.core.network.receiver.UdpReceiver
import me.salman.audiostream.model.ConnectionMode
import me.salman.audiostream.model.ConnectionState
import me.salman.audiostream.model.LogLevel
import me.salman.audiostream.model.ServerInfo
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

class ConnectionManager(
    private val logManager: LogManager? = null,
    private val udpReceiver: UdpReceiver? = null,
    private val tcpReceiver: TcpReceiver? = null,
    private val jitterBuffer: JitterBuffer? = null,
    private val receiveStatistics: ReceiveStatistics? = null,
    private val decoderWorker: DecoderWorker? = null,
    private val playbackWorker: PlaybackWorker? = null,
    private val usbDiagnosticsManager: UsbDiagnosticsManager? = null,
    private val onStreamingActive: (() -> Unit)? = null,
    private val onStreamingStopped: (() -> Unit)? = null,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _connectionMode = MutableStateFlow(ConnectionMode.WI_FI_UDP)
    val connectionMode: StateFlow<ConnectionMode> = _connectionMode.asStateFlow()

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
    private var tcpSocket: Socket? = null
    private var targetIp: String = "192.168.1.101"
    private var targetPort: Int = ProtocolVersion.DEFAULT_PORT
    private var sessionId: Int = 1001

    fun setConnectionMode(mode: ConnectionMode) {
        if (_connectionMode.value == mode) return
        _connectionMode.value = mode
        if (_connectionState.value == ConnectionState.DISCONNECTED || _connectionState.value == ConnectionState.FAILED) {
            if (mode == ConnectionMode.USB_DIRECT) {
                usbDiagnosticsManager?.refreshHardwareStatus()
                _currentDeviceName.value = "USB Direct (127.0.0.1:${ProtocolVersion.DEFAULT_PORT})"
                _serverInfo.value = _serverInfo.value.copy(
                    serverName = "USB Direct Server",
                    ipAddress = "127.0.0.1",
                    port = ProtocolVersion.DEFAULT_PORT,
                    protocol = "AudioStream TCP (USB Direct)",
                    encryption = "USB / ADB Tunnel",
                    status = "Ready (USB)"
                )
            } else {
                _currentDeviceName.value = "${_serverInfo.value.serverName} ($targetIp:$targetPort)"
                _serverInfo.value = _serverInfo.value.copy(
                    ipAddress = targetIp,
                    port = targetPort,
                    protocol = "AudioStream UDP v1",
                    encryption = "None (LAN UDP)",
                    status = "Ready"
                )
            }
        }
    }

    fun setTargetServer(ip: String, port: Int, deviceName: String) {
        targetIp = ip
        targetPort = port
        if (_connectionMode.value == ConnectionMode.WI_FI_UDP) {
            _currentDeviceName.value = "$deviceName ($ip:$port)"
            _connectionState.value = ConnectionState.DISCONNECTED
            _serverInfo.value = _serverInfo.value.copy(
                serverName = deviceName,
                ipAddress = ip,
                port = port,
                protocol = "AudioStream UDP v1",
                status = "Ready"
            )
        }
    }

    fun clearTargetServer() {
        stopAllPipelines(sendDisconnect = true)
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

    private fun stopAllPipelines(sendDisconnect: Boolean) {
        heartbeatJob?.cancel()
        heartbeatJob = null
        if (sendDisconnect) {
            sendDisconnectPacket()
        }
        udpReceiver?.stopReceiving()
        tcpReceiver?.stopReceiving()
        decoderWorker?.stopWorker()
        playbackWorker?.stopWorker()
        receiveStatistics?.reset()
        try {
            if (socket != null && !socket!!.isClosed) {
                socket?.close()
            }
        } catch (_: Exception) {}
        socket = null
        try {
            if (tcpSocket != null && !tcpSocket!!.isClosed) {
                tcpSocket?.close()
            }
        } catch (_: Exception) {}
        tcpSocket = null
    }

    fun connectUsbDirect(port: Int = ProtocolVersion.DEFAULT_PORT) {
        _connectionMode.value = ConnectionMode.USB_DIRECT
        val usbHost = "127.0.0.1"
        _currentDeviceName.value = "USB Direct ($usbHost:$port)"

        scope.launch {
            stopAllPipelines(sendDisconnect = false)

            val hwStatus = usbDiagnosticsManager?.refreshHardwareStatus()
            if (hwStatus != null && !hwStatus.isUsbCableConnected) {
                val msg = "USB cable is not connected to PC. Plug in a USB data cable to use USB Direct."
                _connectionState.value = ConnectionState.FAILED
                _serverInfo.value = _serverInfo.value.copy(
                    serverName = "USB Direct Server",
                    ipAddress = usbHost,
                    port = port,
                    protocol = "AudioStream TCP (USB Direct)",
                    encryption = "USB / ADB Tunnel",
                    status = "USB Not Connected"
                )
                usbDiagnosticsManager?.markTunnelFailed(msg)
                logManager?.log("[USB Direct] $msg", LogLevel.ERROR)
                return@launch
            }

            if (hwStatus != null && (!hwStatus.isDeveloperOptionsEnabled || !hwStatus.isUsbDebuggingEnabled)) {
                val msg = "USB Debugging is disabled on this phone. Enable Developer Options & USB Debugging."
                _connectionState.value = ConnectionState.FAILED
                _serverInfo.value = _serverInfo.value.copy(
                    serverName = "USB Direct Server",
                    ipAddress = usbHost,
                    port = port,
                    protocol = "AudioStream TCP (USB Direct)",
                    encryption = "USB / ADB Tunnel",
                    status = "USB Debugging Off"
                )
                usbDiagnosticsManager?.markTunnelFailed(msg)
                logManager?.log("[USB Direct] $msg", LogLevel.ERROR)
                return@launch
            }

            _connectionState.value = ConnectionState.CONNECTING
            _serverInfo.value = _serverInfo.value.copy(
                serverName = "USB Direct Server",
                ipAddress = usbHost,
                port = port,
                protocol = "AudioStream TCP (USB Direct)",
                encryption = "USB / ADB Tunnel",
                codec = "Opus (48kHz Stereo)",
                sampleRate = "48,000 Hz / 16-bit",
                status = "Connecting..."
            )
            logManager?.log("[USB Direct] Connecting TCP socket to $usbHost:$port (tcpNoDelay=true)...", LogLevel.INFO)

            try {
                val newTcpSocket = Socket()
                newTcpSocket.tcpNoDelay = true
                newTcpSocket.receiveBufferSize = 256 * 1024
                newTcpSocket.soTimeout = 2500
                newTcpSocket.connect(InetSocketAddress(usbHost, port), 2500)
                tcpSocket = newTcpSocket

                val deviceLabel = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android Client"
                val helloBytes = PacketSerializer.serializeHello(deviceLabel, sessionId)
                val handshakeStartMs = System.currentTimeMillis()

                val outputStream = newTcpSocket.getOutputStream()
                outputStream.write(helloBytes)
                outputStream.flush()
                logManager?.log("[USB Direct] Sent HELLO ($deviceLabel, session=$sessionId) to $usbHost:$port", LogLevel.INFO)

                // Verify server actually responds with SERVER_INFO or AUDIO before claiming STREAMING
                val inputStream = DataInputStream(BufferedInputStream(newTcpSocket.getInputStream(), 65536))
                val headerBuf = ByteArray(ProtocolVersion.HEADER_WIRE_SIZE)
                inputStream.readFully(headerBuf)
                val firstHeader = PacketParser.parseHeader(headerBuf, ProtocolVersion.HEADER_WIRE_SIZE)
                    ?: throw IllegalStateException("Invalid response header from $usbHost:$port")

                val firstPayload = if (firstHeader.payloadSize > 0) {
                    ByteArray(firstHeader.payloadSize).also { inputStream.readFully(it) }
                } else {
                    ByteArray(0)
                }

                val rtt = (System.currentTimeMillis() - handshakeStartMs).toInt().coerceAtLeast(1)
                var resolvedServerName = "AudioStream Server (USB)"
                if (firstHeader.type == PacketType.SERVER_INFO && firstPayload.isNotEmpty()) {
                    resolvedServerName = String(firstPayload, Charsets.UTF_8).trim().ifBlank { resolvedServerName }
                } else if (firstHeader.type == PacketType.DISCONNECT) {
                    throw IllegalStateException("Server disconnected immediately")
                }

                // Handshake verified! Switch to blocking read mode for streaming loop
                newTcpSocket.soTimeout = 0
                jitterBuffer?.setBufferDelay(20L)

                _currentDeviceName.value = "$resolvedServerName ($usbHost:$port)"
                _serverInfo.value = _serverInfo.value.copy(
                    serverName = resolvedServerName,
                    ipAddress = usbHost,
                    port = port,
                    status = "Streaming",
                    latencyMs = rtt
                )
                _connectionState.value = ConnectionState.STREAMING
                onStreamingActive?.invoke()
                usbDiagnosticsManager?.markTunnelVerified(resolvedServerName, rtt)
                logManager?.log("[USB Direct] Connected to '$resolvedServerName' (${rtt}ms RTT)", LogLevel.SUCCESS)

                if (firstHeader.type == PacketType.AUDIO && firstPayload.isNotEmpty()) {
                    jitterBuffer?.push(
                        AudioPacket(
                            sequenceNumber = firstHeader.sequence.toLong() and 0xFFFFFFFFL,
                            timestamp = firstHeader.timestamp,
                            sessionId = firstHeader.sessionId,
                            payload = firstPayload,
                            payloadSize = firstHeader.payloadSize,
                            receiveTimeMs = System.currentTimeMillis()
                        )
                    )
                }

                decoderWorker?.startWorker()
                playbackWorker?.startWorker(preBufferFrames = 2)
                tcpReceiver?.startReceiving(
                    socket = newTcpSocket,
                    existingInputStream = inputStream,
                    onServerInfo = { serverName ->
                        _currentDeviceName.value = "$serverName ($usbHost:$port)"
                        _serverInfo.value = _serverInfo.value.copy(serverName = serverName)
                        usbDiagnosticsManager?.markTunnelVerified(serverName, _serverInfo.value.latencyMs)
                    },
                    onDisconnected = { reason ->
                        scope.launch {
                            decoderWorker?.stopWorker()
                            playbackWorker?.stopWorker()
                            try {
                                tcpSocket?.close()
                            } catch (_: Exception) {}
                            tcpSocket = null

                            if (reason == null) {
                                _connectionState.value = ConnectionState.DISCONNECTED
                                _serverInfo.value = _serverInfo.value.copy(status = "Disconnected")
                            } else {
                                _connectionState.value = ConnectionState.CONNECTION_LOST
                                _serverInfo.value = _serverInfo.value.copy(status = "Connection Lost")
                                usbDiagnosticsManager?.markTunnelFailed("USB stream ended: $reason")
                                logManager?.log("[USB Direct] Connection lost: $reason", LogLevel.WARNING)
                            }
                            onStreamingStopped?.invoke()
                        }
                    }
                )
            } catch (e: Exception) {
                try {
                    tcpSocket?.close()
                } catch (_: Exception) {}
                tcpSocket = null
                val reason = "ADB tunnel 127.0.0.1:$port unreachable (${e.localizedMessage}). Start AudioStream Server on PC and allow USB debugging."
                _connectionState.value = ConnectionState.FAILED
                _serverInfo.value = _serverInfo.value.copy(status = "USB Connection Failed")
                usbDiagnosticsManager?.markTunnelFailed(reason)
                logManager?.log("[USB Direct] $reason", LogLevel.ERROR)
            }
        }
    }

    fun connect(ip: String = targetIp, port: Int = targetPort, deviceName: String = "AudioStream Server") {
        _connectionMode.value = ConnectionMode.WI_FI_UDP
        targetIp = ip
        targetPort = port
        _currentDeviceName.value = "$deviceName ($ip:$port)"

        scope.launch {
            stopAllPipelines(sendDisconnect = false)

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
                val deviceLabel = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android Client"
                val helloBytes = PacketSerializer.serializeHello(deviceLabel, sessionId)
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
                            protocol = "AudioStream UDP v1",
                            encryption = "None (LAN UDP)",
                            status = "Streaming",
                            latencyMs = realRtt
                        )

                        _connectionState.value = ConnectionState.STREAMING
                        onStreamingActive?.invoke()
                        logManager?.log("[Connected] Server ($ip:$port) acknowledged handshake (${realRtt}ms RTT)", LogLevel.SUCCESS)

                        jitterBuffer?.setBufferDelay(80L)
                        udpReceiver?.startReceiving(newSocket)
                        decoderWorker?.startWorker()
                        playbackWorker?.startWorker(preBufferFrames = 6)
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
            stopAllPipelines(sendDisconnect = true)
            _connectionState.value = ConnectionState.DISCONNECTED
            _serverInfo.value = _serverInfo.value.copy(status = "Disconnected")
            onStreamingStopped?.invoke()
            logManager?.log("[Disconnected] Disconnected from server", LogLevel.INFO)
        }
    }

    private fun sendDisconnectPacket() {
        try {
            val disconnectBytes = PacketSerializer.serializeDisconnect(sessionId)
            if (tcpSocket != null && !tcpSocket!!.isClosed && tcpSocket!!.isConnected) {
                val out = tcpSocket?.getOutputStream()
                out?.write(disconnectBytes)
                out?.flush()
            }
            if (socket != null && !socket!!.isClosed) {
                val destAddr = InetAddress.getByName(targetIp)
                val packet = DatagramPacket(disconnectBytes, disconnectBytes.size, destAddr, targetPort)
                socket?.send(packet)
            }
        } catch (_: Exception) {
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
