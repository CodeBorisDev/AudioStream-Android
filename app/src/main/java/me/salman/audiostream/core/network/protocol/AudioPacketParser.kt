package me.salman.audiostream.core.network.protocol

import me.salman.audiostream.core.audio.model.AudioPacket

object AudioPacketParser {

    fun parseAudioPacket(data: ByteArray, length: Int): AudioPacket? {
        val header = PacketParser.parseHeader(data, length) ?: return null

        if (header.type != PacketType.AUDIO) return null
        if (header.payloadSize <= 0 || length < ProtocolVersion.HEADER_WIRE_SIZE + header.payloadSize) return null

        return try {
            val payloadCopy = data.copyOfRange(ProtocolVersion.HEADER_WIRE_SIZE, ProtocolVersion.HEADER_WIRE_SIZE + header.payloadSize)
            AudioPacket(
                sequenceNumber = header.sequence.toLong() and 0xFFFFFFFFL,
                timestamp = header.timestamp,
                sessionId = header.sessionId,
                payload = payloadCopy,
                payloadSize = header.payloadSize,
                receiveTimeMs = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            null
        }
    }
}
