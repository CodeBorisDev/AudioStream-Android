package me.salman.audiostream.core.network.protocol

enum class PacketType(val id: Byte) {
    DISCOVER_SERVER(1),
    SERVER_INFO(2),
    HELLO(3),
    HEARTBEAT(4),
    AUDIO(5),
    DISCONNECT(6);

    companion object {
        fun fromId(id: Byte): PacketType? {
            return values().firstOrNull { it.id == id }
        }
    }
}
