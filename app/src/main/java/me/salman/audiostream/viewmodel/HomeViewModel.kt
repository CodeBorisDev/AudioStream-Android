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
import me.salman.audiostream.events.HomeUiEvent
import me.salman.audiostream.model.ServerInfo
import me.salman.audiostream.repository.ConnectionRepository
import me.salman.audiostream.repository.DeviceRepository
import me.salman.audiostream.repository.LogRepository
import me.salman.audiostream.repository.SettingsRepository
import me.salman.audiostream.state.ErrorState
import me.salman.audiostream.state.HomeUiState

class HomeViewModel(
    private val logRepository: LogRepository = AppContainer.logRepository,
    private val settingsRepository: SettingsRepository = AppContainer.settingsRepository,
    private val connectionRepository: ConnectionRepository = AppContainer.connectionRepository,
    private val deviceRepository: DeviceRepository = AppContainer.deviceRepository
) : ViewModel() {

    private val _errorState = MutableStateFlow(ErrorState())
    private val _isLoading = MutableStateFlow(false)

    private val _baseUiState = combine(
        connectionRepository.connectionState,
        connectionRepository.serverInfo,
        connectionRepository.currentDeviceName,
        logRepository.logs,
        settingsRepository.settings
    ) { connState, serverInfo, deviceName, logs, settings ->
        HomeUiState(
            connectionState = connState,
            serverInfo = serverInfo,
            currentDevice = deviceName,
            recentLogs = logs,
            debugMode = settings.debugMode
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        _baseUiState,
        deviceRepository.selectedDevice,
        AppContainer.receiveStatistics.stats,
        AppContainer.decoderStatistics.stats,
        AppContainer.playbackStatistics.stats
    ) { baseState, selectedDevice, receiveStats, decoderStats, playbackStats ->
        val effectiveDeviceName = if (selectedDevice != null) {
            "${selectedDevice.name} (${selectedDevice.ipAddress}:${selectedDevice.port})"
        } else {
            "No Server Selected"
        }

        val effectiveServerInfo = if (selectedDevice != null) {
            baseState.serverInfo.copy(
                serverName = selectedDevice.name,
                ipAddress = selectedDevice.ipAddress,
                port = selectedDevice.port
            )
        } else {
            ServerInfo(
                serverName = "No Server Selected",
                ipAddress = "--",
                port = 0,
                status = "No Server Selected"
            )
        }

        baseState.copy(
            serverInfo = effectiveServerInfo,
            currentDevice = effectiveDeviceName,
            receiveStats = receiveStats,
            decoderStats = decoderStats,
            playbackStats = playbackStats
        )
    }.combine(_isLoading) { state, loading ->
        state.copy(isLoading = loading)
    }.combine(_errorState) { state, error ->
        state.copy(errorState = error)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun onEvent(event: HomeUiEvent) {
        when (event) {
            HomeUiEvent.ConnectClicked -> {
                val selected = deviceRepository.selectedDevice.value
                if (selected != null) {
                    connect(selected.ipAddress, selected.port)
                } else {
                    _errorState.value = ErrorState(
                        title = "No Server Selected",
                        message = "Please select or add an audio server on the Devices tab before connecting.",
                        isVisible = true
                    )
                }
            }
            is HomeUiEvent.ConnectWithDetails -> {
                viewModelScope.launch {
                    settingsRepository.updateSettings { 
                        it.copy(serverIp = event.ip, serverPort = event.port) 
                    }
                    deviceRepository.updateSelectedDevice(event.ip, event.port)
                    connect(event.ip, event.port)
                }
            }
            HomeUiEvent.DisconnectClicked -> disconnect()
            HomeUiEvent.ClearLogs -> logRepository.clearLogs()
            HomeUiEvent.DismissError -> _errorState.update { it.copy(isVisible = false) }
        }
    }

    private fun connect(ip: String, port: Int) {
        viewModelScope.launch {
            _isLoading.value = true
            connectionRepository.connect(ip = ip, port = port)
            _isLoading.value = false
        }
    }

    private fun disconnect() {
        viewModelScope.launch {
            _isLoading.value = true
            connectionRepository.disconnect()
            _isLoading.value = false
        }
    }
}
