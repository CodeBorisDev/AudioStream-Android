package me.salman.audiostream.core.network.protocol

object ProtocolVersion {
    const val STREAM_MAGIC: Short = 0x4153 // 'A' 'S'
    const val STREAM_VERSION: Byte = 1
    const val HEADER_WIRE_SIZE: Int = 23
    const val DEFAULT_PORT: Int = 5000
    const val HEARTBEAT_INTERVAL_MS: Long = 2000L
    const val TIMEOUT_MS: Long = 6000L
}
