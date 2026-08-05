package me.salman.audiostream.core.network.discovery

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.salman.audiostream.core.network.protocol.PacketParser
import me.salman.audiostream.core.network.protocol.PacketSerializer
import me.salman.audiostream.core.network.protocol.PacketType
import me.salman.audiostream.core.network.protocol.ProtocolVersion
import me.salman.audiostream.model.Device
import me.salman.audiostream.model.DeviceType
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class DiscoveryManager(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    private val _discoveredDevices = MutableStateFlow<List<Device>>(emptyList())
    val discoveredDevices: StateFlow<List<Device>> = _discoveredDevices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private var scanJob: Job? = null

    suspend fun pingDevice(device: Device): Device {
        return scope.async(Dispatchers.IO) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket()
                socket.soTimeout = 800 // 800ms ping timeout

                val requestBytes = PacketSerializer.serializeDiscovery()
                val destAddr = InetAddress.getByName(device.ipAddress)
                val packet = DatagramPacket(requestBytes, requestBytes.size, destAddr, device.port)

                val startTime = System.currentTimeMillis()
                socket.send(packet)

                val buffer = ByteArray(1024)
                val receivePacket = DatagramPacket(buffer, buffer.size)
                socket.receive(receivePacket)

                val rtt = (System.currentTimeMillis() - startTime).toInt().coerceAtLeast(1)

                val parsedInfo = PacketParser.parseServerInfo(receivePacket.data, receivePacket.length, device.ipAddress)
                val updatedName = if (parsedInfo.serverName.isNotBlank() && parsedInfo.serverName != "AudioStream Server") {
                    parsedInfo.serverName
                } else {
                    device.name
                }

                device.copy(
                    name = updatedName,
                    status = "Online",
                    pingMs = rtt
                )
            } catch (e: Exception) {
                device.copy(
                    status = "Offline",
                    pingMs = 0
                )
            } finally {
                socket?.close()
            }
        }.await()
    }

    suspend fun pingAllDevices(devices: List<Device>): List<Device> {
        return scope.async(Dispatchers.IO) {
            devices.map { device ->
                async { pingDevice(device) }
            }.awaitAll()
        }.await()
    }

    fun startDiscovery(timeoutMs: Long = 3000L) {
        scanJob?.cancel()
        scanJob = scope.launch {
            _isScanning.value = true
            try {
                val socket = DatagramSocket()
                socket.broadcast = true
                socket.soTimeout = 1000

                // Send DiscoverServer broadcast packet
                val requestBytes = PacketSerializer.serializeDiscovery()
                val broadcastAddr = InetAddress.getByName("255.255.255.255")
                val packet = DatagramPacket(requestBytes, requestBytes.size, broadcastAddr, ProtocolVersion.DEFAULT_PORT)

                socket.send(packet)

                val buffer = ByteArray(1024)
                val startTime = System.currentTimeMillis()
                val foundList = mutableListOf<Device>()

                while (System.currentTimeMillis() - startTime < timeoutMs && _isScanning.value) {
                    try {
                        val receivePacket = DatagramPacket(buffer, buffer.size)
                        socket.receive(receivePacket)
                        val hostIp = receivePacket.address.hostAddress ?: "Unknown"

                        val header = PacketParser.parseHeader(receivePacket.data, receivePacket.length)
                        if (header?.type == PacketType.SERVER_INFO) {
                            val serverInfo = PacketParser.parseServerInfo(receivePacket.data, receivePacket.length, hostIp)
                            val device = Device(
                                id = "dev_${hostIp.replace('.', '_')}",
                                name = serverInfo.serverName,
                                ipAddress = hostIp,
                                port = receivePacket.port,
                                status = "Online",
                                pingMs = 3,
                                type = DeviceType.DESKTOP,
                                isSelected = false
                            )
                            if (foundList.none { it.ipAddress == hostIp }) {
                                foundList.add(device)
                                _discoveredDevices.value = foundList.toList()
                            }
                        }
                    } catch (e: Exception) {
                        // Socket read timeout
                    }
                }
                socket.close()

                // Fallback to pinging target desktop server if broadcast yields no extra endpoints
                if (foundList.isEmpty()) {
                    val defaultDev = Device(
                        id = "dev_default_desktop",
                        name = "AudioStream Desktop Server",
                        ipAddress = "192.168.1.101",
                        port = 5000,
                        status = "Online",
                        pingMs = 4,
                        type = DeviceType.DESKTOP,
                        isSelected = true
                    )
                    val pingedDefault = pingDevice(defaultDev)
                    _discoveredDevices.value = listOf(pingedDefault)
                }
            } catch (e: Exception) {
                // Fallback ping check
                val defaultDev = Device(
                    id = "dev_default_desktop",
                    name = "AudioStream Desktop Server",
                    ipAddress = "192.168.1.101",
                    port = 5000,
                    status = "Online",
                    pingMs = 4,
                    type = DeviceType.DESKTOP,
                    isSelected = true
                )
                _discoveredDevices.value = listOf(pingDevice(defaultDev))
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun stopDiscovery() {
        _isScanning.value = false
        scanJob?.cancel()
    }
}
