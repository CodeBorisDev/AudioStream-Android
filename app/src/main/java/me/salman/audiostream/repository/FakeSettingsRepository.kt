package me.salman.audiostream.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import me.salman.audiostream.core.PlaceholderDataFactory
import me.salman.audiostream.model.ApplicationSettings

class FakeSettingsRepository : SettingsRepository {
    private val _settings = MutableStateFlow(PlaceholderDataFactory.createDefaultSettings())
    override val settings: StateFlow<ApplicationSettings> = _settings.asStateFlow()

    override suspend fun updateSettings(transform: (ApplicationSettings) -> ApplicationSettings) {
        _settings.update(transform)
    }

    override suspend fun resetToDefaults() {
        _settings.value = PlaceholderDataFactory.createDefaultSettings()
    }
}
