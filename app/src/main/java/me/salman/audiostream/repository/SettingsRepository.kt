package me.salman.audiostream.repository

import kotlinx.coroutines.flow.StateFlow
import me.salman.audiostream.model.ApplicationSettings

interface SettingsRepository {
    val settings: StateFlow<ApplicationSettings>
    suspend fun updateSettings(transform: (ApplicationSettings) -> ApplicationSettings)
    suspend fun resetToDefaults()
}
