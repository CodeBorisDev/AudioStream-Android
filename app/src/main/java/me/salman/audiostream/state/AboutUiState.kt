package me.salman.audiostream.state

data class AboutUiState(
    val appName: String = "AudioStream",
    val version: String = "1.0.0 (Build 100)",
    val developer: String = "AudioStream Open Source Team",
    val protocolVersion: String = "v2.1 (UDP Low-Latency)",
    val license: String = "MIT License",
    val description: String = "AudioStream delivers high-fidelity, ultra-low-latency real-time wireless audio transmission between your PC and Android devices over local Wi-Fi and Ethernet networks."
)
