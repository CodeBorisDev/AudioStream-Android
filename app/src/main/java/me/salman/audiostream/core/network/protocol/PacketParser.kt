package me.salman.audiostream.core.network.protocol

import me.salman.audiostream.model.ServerInfo
import java.nio.ByteBuffer
import java.nio.ByteOrder

object PacketParser {

    fun parseHeader(data: ByteArray, length: Int): WireHeader? {
        if (length < ProtocolVersion.HEADER_WIRE_SIZE) return null

        return try {
            val buffer = ByteBuffer.wrap(data, 0, length)
            buffer.order(ByteOrder.BIG_ENDIAN)

            val magic = buffer.short
            if (magic != ProtocolVersion.STREAM_MAGIC) return null

            val version = buffer.get()
            if (version != ProtocolVersion.STREAM_VERSION) return null

            val flags = buffer.get()
            val typeId = buffer.get()
            val packetType = PacketType.fromId(typeId) ?: return null

            val sessionId = buffer.int
            val sequence = buffer.int
            val timestamp = buffer.long
            val payloadSize = (buffer.short.toInt() and 0xFFFF)

            WireHeader(
                magic = magic,
                version = version,
                flags = flags,
                type = packetType,
                sessionId = sessionId,
                sequence = sequence,
                timestamp = timestamp,
                payloadSize = payloadSize
            )
        } catch (e: Exception) {
            null
        }
    }

    fun parseServerInfo(data: ByteArray, length: Int, senderIp: String): ServerInfo {
        val header = parseHeader(data, length)
        var serverName = "AudioStream Server"

        if (header != null && header.payloadSize > 0 && length >= ProtocolVersion.HEADER_WIRE_SIZE + header.payloadSize) {
            try {
                val payloadBytes = ByteArray(header.payloadSize)
                System.arraycopy(data, ProtocolVersion.HEADER_WIRE_SIZE, payloadBytes, 0, payloadBytes.size)
                val parsedName = String(payloadBytes, Charsets.UTF_8).trim()
                if (parsedName.isNotBlank()) {
                    serverName = parsedName
                }
            } catch (e: Exception) {}
        }

        return ServerInfo(
            serverName = serverName,
            ipAddress = senderIp,
            port = ProtocolVersion.DEFAULT_PORT,
            protocolVersion = "1.0",
            appVersion = "1.0.0",
            encryptionSupported = false,
            status = "Running",
            codec = "Opus Low Latency",
            sampleRate = "48,000 Hz / 24-bit",
            latencyMs = 6
        )
    }
}
