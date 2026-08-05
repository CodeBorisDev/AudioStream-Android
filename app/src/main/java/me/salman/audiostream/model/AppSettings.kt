package me.salman.audiostream.model

data class AppSettings(
    val darkTheme: Boolean = true,
    val autoConnect: Boolean = true,
    val rememberLastDevice: Boolean = true,
    val keepScreenAwake: Boolean = false,
    val showDebugInfo: Boolean = true,
    val audioBufferSizeMs: Float = 20f, // 5ms - 100ms
    val volume: Float = 85f, // 0 - 100
    val serverPort: Int = 8910,
    val connectionTimeoutSec: Int = 10
)
