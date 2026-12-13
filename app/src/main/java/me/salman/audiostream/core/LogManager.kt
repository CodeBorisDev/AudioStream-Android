package me.salman.audiostream.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import me.salman.audiostream.model.LogEntry
import me.salman.audiostream.model.LogLevel
import java.util.UUID

class LogManager(
    initialLogs: List<LogEntry> = PlaceholderDataFactory.createInitialLogs()
) {
    private val _logs = MutableStateFlow(initialLogs)
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    fun log(message: String, level: LogLevel = LogLevel.INFO) {
        val entry = LogEntry(
            id = UUID.randomUUID().toString(),
            timestamp = TimeFormatter.currentTimestamp(),
            message = message,
            level = level
        )
        _logs.update { current ->
            (current + entry).takeLast(MAX_LOG_ENTRIES)
        }
    }

    fun clear() {
        _logs.value = emptyList()
    }

    companion object {
        private const val MAX_LOG_ENTRIES = 150
    }
}
