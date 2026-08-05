package me.salman.audiostream.repository

import kotlinx.coroutines.flow.StateFlow
import me.salman.audiostream.core.LogManager
import me.salman.audiostream.model.LogEntry
import me.salman.audiostream.model.LogLevel

class FakeLogRepository(
    private val logManager: LogManager = LogManager()
) : LogRepository {
    override val logs: StateFlow<List<LogEntry>> = logManager.logs

    override fun addLog(message: String, level: LogLevel) {
        logManager.log(message, level)
    }

    override fun clearLogs() {
        logManager.clear()
    }
}
