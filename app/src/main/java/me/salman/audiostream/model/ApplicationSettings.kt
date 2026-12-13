package me.salman.audiostream.model

data class ApplicationSettings(
    val darkTheme: Boolean = true,
    val autoConnect: Boolean = false,
    val rememberLastDevice: Boolean = true,
    val keepScreenAwake: Boolean = false,
    val debugMode: Boolean = true,
    val bufferSizeMs: Float = 20f,
    val volume: Float = 85f,
    val serverIp: String = "192.168.1.101",
    val serverPort: Int = 5000,
    val timeoutSec: Int = 10,
    val connectionMode: ConnectionMode = ConnectionMode.WI_FI_UDP
)
