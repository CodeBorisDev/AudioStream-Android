package me.salman.audiostream.core

import me.salman.audiostream.model.ApplicationSettings
import me.salman.audiostream.model.Device
import me.salman.audiostream.model.DeviceType
import me.salman.audiostream.model.LogEntry
import me.salman.audiostream.model.LogLevel
import me.salman.audiostream.model.ServerInfo

object PlaceholderDataFactory {
    fun createDefaultServerInfo(): ServerInfo {
        return ServerInfo(
            ipAddress = "192.168.1.105",
            port = 8910,
            protocol = "AudioStream UDP v2.1",
            encryption = "AES-256-GCM",
            codec = "Opus (Low Latency)",
            sampleRate = "48,000 Hz / 24-bit",
            latencyMs = 12
        )
    }

    fun createPlaceholderDevices(): List<Device> {
        return listOf(
            Device(
                id = "dev_1",
                name = "Desktop-PC",
                ipAddress = "192.168.1.105",
                port = 8910,
                status = "Connected",
                pingMs = 3,
                type = DeviceType.DESKTOP,
                isSelected = true
            ),
            Device(
                id = "dev_2",
                name = "Gaming Laptop",
                ipAddress = "192.168.1.120",
                port = 8910,
                status = "Online",
                pingMs = 8,
                type = DeviceType.LAPTOP,
                isSelected = false
            ),
            Device(
                id = "dev_3",
                name = "Office PC",
                ipAddress = "192.168.1.140",
                port = 8910,
                status = "Online",
                pingMs = 12,
                type = DeviceType.DESKTOP,
                isSelected = false
            ),
            Device(
                id = "dev_4",
                name = "Unknown Device",
                ipAddress = "192.168.1.200",
                port = 8910,
                status = "Offline",
                pingMs = 99,
                type = DeviceType.UNKNOWN,
                isSelected = false
            )
        )
    }

    fun createInitialLogs(): List<LogEntry> {
        return listOf(
            LogEntry("1", TimeFormatter.currentTimestamp(), "AudioStream engine initialized", LogLevel.INFO),
            LogEntry("2", TimeFormatter.currentTimestamp(), "Scanning local subnet 192.168.1.0/24...", LogLevel.INFO),
            LogEntry("3", TimeFormatter.currentTimestamp(), "Discovered Desktop-PC (192.168.1.105:8910)", LogLevel.SUCCESS),
            LogEntry("4", TimeFormatter.currentTimestamp(), "Established AES-256 encrypted handshake", LogLevel.INFO),
            LogEntry("5", TimeFormatter.currentTimestamp(), "Connected. Streaming 48kHz Opus Audio", LogLevel.SUCCESS)
        )
    }

    fun createDefaultSettings(): ApplicationSettings {
        return ApplicationSettings()
    }
}
