package me.salman.audiostream.model

enum class LogLevel {
    INFO, SUCCESS, WARNING, ERROR, DEBUG
}

data class LogEntry(
    val id: String,
    val timestamp: String,
    val message: String,
    val level: LogLevel = LogLevel.INFO
)
