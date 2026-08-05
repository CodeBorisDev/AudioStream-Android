package me.salman.audiostream.model

data class ServerInfo(
    val serverName: String = "AudioStream Server",
    val ipAddress: String = "192.168.1.105",
    val port: Int = 8910,
    val protocolVersion: String = "2.1",
    val appVersion: String = "1.0.4-beta",
    val encryptionSupported: Boolean = true,
    val status: String = "Ready",
    val codec: String = "Opus Low Latency",
    val sampleRate: String = "48,000 Hz / 24-bit",
    val latencyMs: Int = 12,
    val protocol: String = "AudioStream UDP v2.1",
    val encryption: String = "AES-256-GCM"
)
