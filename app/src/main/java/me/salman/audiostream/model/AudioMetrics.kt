package me.salman.audiostream.model

data class AudioMetrics(
    val latencyMs: Int = 12,
    val codec: String = "Opus (Low Latency)",
    val sampleRate: String = "48,000 Hz / 24-bit",
    val connectionType: String = "UDP Unicast (Low Overhead)"
)
