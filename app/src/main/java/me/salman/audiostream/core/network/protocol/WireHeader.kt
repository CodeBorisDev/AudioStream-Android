package me.salman.audiostream.core.network.protocol

data class WireHeader(
    val magic: Short = ProtocolVersion.STREAM_MAGIC,
    val version: Byte = ProtocolVersion.STREAM_VERSION,
    val flags: Byte = 0,
    val type: PacketType,
    val sessionId: Int = 1001,
    val sequence: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val payloadSize: Int = 0
)
