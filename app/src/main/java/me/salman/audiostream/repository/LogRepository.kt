package me.salman.audiostream.repository

import kotlinx.coroutines.flow.StateFlow
import me.salman.audiostream.model.LogEntry
import me.salman.audiostream.model.LogLevel

interface LogRepository {
    val logs: StateFlow<List<LogEntry>>
    fun addLog(message: String, level: LogLevel = LogLevel.INFO)
    fun clearLogs()
}
