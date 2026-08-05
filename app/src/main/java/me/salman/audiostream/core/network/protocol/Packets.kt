package me.salman.audiostream.core.network.protocol

data class DiscoveryPacket(
    val type: PacketType = PacketType.DISCOVER_SERVER,
    val clientName: String = "Android Client"
)

data class HandshakePacket(
    val type: PacketType = PacketType.HELLO,
    val clientName: String = "Android Client",
    val protocolVersion: String = "1.0",
    val timestamp: Long = System.currentTimeMillis()
)

data class HeartbeatPacket(
    val type: PacketType = PacketType.HEARTBEAT,
    val sequenceNumber: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)

data class DisconnectPacket(
    val type: PacketType = PacketType.DISCONNECT,
    val reason: String = "User Disconnected"
)
