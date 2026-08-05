package me.salman.audiostream.model

enum class DeviceType {
    DESKTOP,
    LAPTOP,
    SERVER,
    UNKNOWN
}

data class Device(
    val id: String,
    val name: String,
    val ipAddress: String,
    val port: Int = 8910,
    val status: String,
    val pingMs: Int,
    val type: DeviceType = DeviceType.DESKTOP,
    val isSelected: Boolean = false
)
