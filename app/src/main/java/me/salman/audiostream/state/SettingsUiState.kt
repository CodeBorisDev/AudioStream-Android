package me.salman.audiostream.state

import me.salman.audiostream.model.ApplicationSettings

data class SettingsUiState(
    val settings: ApplicationSettings = ApplicationSettings(),
    val isSaving: Boolean = false,
    val errorState: ErrorState = ErrorState()
)
