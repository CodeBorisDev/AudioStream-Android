package me.salman.audiostream.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.salman.audiostream.core.AppContainer
import me.salman.audiostream.events.SettingsUiEvent
import me.salman.audiostream.repository.SettingsRepository
import me.salman.audiostream.state.ErrorState
import me.salman.audiostream.state.SettingsUiState

class SettingsViewModel(
    private val settingsRepository: SettingsRepository = AppContainer.settingsRepository
) : ViewModel() {

    private val _isSaving = MutableStateFlow(false)
    private val _saveSuccessMessage = MutableStateFlow<String?>(null)
    val saveSuccessMessage: StateFlow<String?> = _saveSuccessMessage

    private val _errorState = MutableStateFlow(ErrorState())

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        _isSaving,
        _errorState
    ) { settings, saving, error ->
        SettingsUiState(
            settings = settings,
            isSaving = saving,
            errorState = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState()
    )

    fun onEvent(event: SettingsUiEvent) {
        when (event) {
            is SettingsUiEvent.UpdateTheme -> update { it.copy(darkTheme = event.darkTheme) }
            is SettingsUiEvent.UpdateAutoConnect -> update { it.copy(autoConnect = event.autoConnect) }
            is SettingsUiEvent.UpdateRememberLastDevice -> update { it.copy(rememberLastDevice = event.remember) }
            is SettingsUiEvent.UpdateKeepScreenAwake -> update { it.copy(keepScreenAwake = event.keepAwake) }
            is SettingsUiEvent.UpdateDebugMode -> update { it.copy(debugMode = event.debugMode) }
            is SettingsUiEvent.UpdateBufferSize -> update { it.copy(bufferSizeMs = event.sizeMs) }
            is SettingsUiEvent.UpdateVolume -> update { it.copy(volume = event.volume) }
            is SettingsUiEvent.UpdateServerIp -> update { it.copy(serverIp = event.ip) }
            is SettingsUiEvent.UpdateServerPort -> update { it.copy(serverPort = event.port) }
            is SettingsUiEvent.UpdateTimeout -> update { it.copy(timeoutSec = event.timeoutSec) }
            SettingsUiEvent.SaveSettings -> saveExplicitly()
            SettingsUiEvent.ResetToDefaults -> reset()
            SettingsUiEvent.DismissError -> _errorState.update { it.copy(isVisible = false) }
        }
    }

    fun dismissSaveSuccess() {
        _saveSuccessMessage.value = null
    }

    private fun saveExplicitly() {
        viewModelScope.launch {
            _isSaving.value = true
            settingsRepository.updateSettings { it }
            _isSaving.value = false
            _saveSuccessMessage.value = "Settings saved successfully to settings.json"
        }
    }

    private fun update(transform: (me.salman.audiostream.model.ApplicationSettings) -> me.salman.audiostream.model.ApplicationSettings) {
        viewModelScope.launch {
            _isSaving.value = true
            settingsRepository.updateSettings(transform)
            _isSaving.value = false
        }
    }

    private fun reset() {
        viewModelScope.launch {
            _isSaving.value = true
            settingsRepository.resetToDefaults()
            _isSaving.value = false
            _saveSuccessMessage.value = "Settings reset to defaults"
        }
    }
}
