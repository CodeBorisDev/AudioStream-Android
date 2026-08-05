package me.salman.audiostream.core.network.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder

object PacketSerializer {

    fun serializeHeader(header: WireHeader, payloadSize: Int): ByteArray {
        val buffer = ByteBuffer.allocate(ProtocolVersion.HEADER_WIRE_SIZE)
        buffer.order(ByteOrder.BIG_ENDIAN)

        // 1. Magic (uint16)
        buffer.putShort(header.magic)
        // 2. Version (uint8)
        buffer.put(header.version)
        // 3. Flags (uint8)
        buffer.put(header.flags)
        // 4. Type (uint8)
        buffer.put(header.type.id)
        // 5. Session ID (uint32)
        buffer.putInt(header.sessionId)
        // 6. Sequence (uint32)
        buffer.putInt(header.sequence)
        // 7. Timestamp (uint64)
        buffer.putLong(header.timestamp)
        // 8. Payload Size (uint16)
        buffer.putShort(payloadSize.toShort())

        return buffer.array()
    }

    fun serializePacket(header: WireHeader, payload: ByteArray = ByteArray(0)): ByteArray {
        val headerBytes = serializeHeader(header, payload.size)
        val fullPacket = ByteArray(headerBytes.size + payload.size)
        System.arraycopy(headerBytes, 0, fullPacket, 0, headerBytes.size)
        if (payload.isNotEmpty()) {
            System.arraycopy(payload, 0, fullPacket, headerBytes.size, payload.size)
        }
        return fullPacket
    }

    fun serializeHello(deviceName: String, sessionId: Int = 1001): ByteArray {
        val nameBytes = deviceName.toByteArray(Charsets.UTF_8)
        val header = WireHeader(
            type = PacketType.HELLO,
            sessionId = sessionId,
            sequence = 1,
            timestamp = System.currentTimeMillis()
        )
        return serializePacket(header, nameBytes)
    }

    fun serializeHeartbeat(sequence: Int, sessionId: Int = 1001): ByteArray {
        val header = WireHeader(
            type = PacketType.HEARTBEAT,
            sessionId = sessionId,
            sequence = sequence,
            timestamp = System.currentTimeMillis()
        )
        return serializePacket(header)
    }

    fun serializeDiscovery(): ByteArray {
        val header = WireHeader(
            type = PacketType.DISCOVER_SERVER,
            sessionId = 0,
            sequence = 0,
            timestamp = System.currentTimeMillis()
        )
        return serializePacket(header)
    }

    fun serializeDisconnect(sessionId: Int = 1001): ByteArray {
        val header = WireHeader(
            type = PacketType.DISCONNECT,
            sessionId = sessionId,
            sequence = 0,
            timestamp = System.currentTimeMillis()
        )
        return serializePacket(header)
    }
}
