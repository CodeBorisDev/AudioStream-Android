package me.salman.audiostream.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.salman.audiostream.core.storage.JsonStorageManager
import me.salman.audiostream.model.ApplicationSettings
import java.io.File

class DefaultSettingsRepository(
    private val storageFile: File? = null
) : SettingsRepository {

    private val _settings = MutableStateFlow(
        if (storageFile != null) JsonStorageManager.loadSettings(storageFile) else ApplicationSettings()
    )
    override val settings: StateFlow<ApplicationSettings> = _settings.asStateFlow()

    override suspend fun updateSettings(transform: (ApplicationSettings) -> ApplicationSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        if (storageFile != null) {
            JsonStorageManager.saveSettings(updated, storageFile)
        }
    }

    override suspend fun resetToDefaults() {
        val defaults = ApplicationSettings()
        _settings.value = defaults
        if (storageFile != null) {
            JsonStorageManager.saveSettings(defaults, storageFile)
        }
    }
}
