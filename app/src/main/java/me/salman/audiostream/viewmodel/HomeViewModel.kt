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
import me.salman.audiostream.core.network.protocol.ProtocolVersion
import me.salman.audiostream.events.HomeUiEvent
import me.salman.audiostream.model.ConnectionMode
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
        connectionRepository.connectionMode,
        connectionRepository.serverInfo,
        connectionRepository.currentDeviceName,
        logRepository.logs,
        settingsRepository.settings
    ) { values ->
        val connState = values[0] as me.salman.audiostream.model.ConnectionState
        val connMode = values[1] as ConnectionMode
        val serverInfo = values[2] as ServerInfo
        val deviceName = values[3] as String
        @Suppress("UNCHECKED_CAST")
        val logs = values[4] as List<me.salman.audiostream.model.LogEntry>
        val settings = values[5] as me.salman.audiostream.model.ApplicationSettings

        HomeUiState(
            connectionState = connState,
            connectionMode = connMode,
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
        AppContainer.playbackStatistics.stats,
        AppContainer.usbDiagnosticsManager.state
    ) { values ->
        val baseState = values[0] as HomeUiState
        val selectedDevice = values[1] as me.salman.audiostream.model.Device?
        val receiveStats = values[2] as me.salman.audiostream.core.network.receiver.ReceiveStatisticsData
        val decoderStats = values[3] as me.salman.audiostream.core.audio.decoder.DecoderStatisticsData
        val playbackStats = values[4] as me.salman.audiostream.core.audio.playback.PlaybackStatisticsData
        val usbDiag = values[5] as me.salman.audiostream.model.UsbDiagnosticsState

        val isUsbDirect = baseState.connectionMode == ConnectionMode.USB_DIRECT

        val effectiveDeviceName = when {
            isUsbDirect -> baseState.currentDevice
            selectedDevice != null -> "${selectedDevice.name} (${selectedDevice.ipAddress}:${selectedDevice.port})"
            else -> "No Server Selected"
        }

        val effectiveServerInfo = when {
            isUsbDirect -> baseState.serverInfo
            selectedDevice != null -> baseState.serverInfo.copy(
                serverName = selectedDevice.name,
                ipAddress = selectedDevice.ipAddress,
                port = selectedDevice.port
            )
            else -> ServerInfo(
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
            playbackStats = playbackStats,
            usbDiagnostics = usbDiag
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
            is HomeUiEvent.ConnectionModeChanged -> {
                viewModelScope.launch {
                    connectionRepository.setConnectionMode(event.mode)
                    settingsRepository.updateSettings { it.copy(connectionMode = event.mode) }
                    if (event.mode == ConnectionMode.USB_DIRECT) {
                        AppContainer.usbDiagnosticsManager.refreshHardwareStatus()
                    }
                }
            }
            HomeUiEvent.TestUsbConnection -> {
                AppContainer.usbDiagnosticsManager.testUsbConnection(ProtocolVersion.DEFAULT_PORT)
            }
            HomeUiEvent.RefreshUsbStatus -> {
                AppContainer.usbDiagnosticsManager.refreshHardwareStatus()
            }
            HomeUiEvent.ConnectClicked -> {
                if (connectionRepository.connectionMode.value == ConnectionMode.USB_DIRECT) {
                    connectUsbDirect(ProtocolVersion.DEFAULT_PORT)
                } else {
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
            }
            is HomeUiEvent.ConnectWithDetails -> {
                viewModelScope.launch {
                    if (connectionRepository.connectionMode.value == ConnectionMode.USB_DIRECT) {
                        connectUsbDirect(event.port)
                    } else {
                        settingsRepository.updateSettings {
                            it.copy(serverIp = event.ip, serverPort = event.port)
                        }
                        deviceRepository.updateSelectedDevice(event.ip, event.port)
                        connect(event.ip, event.port)
                    }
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

    private fun connectUsbDirect(port: Int) {
        viewModelScope.launch {
            _isLoading.value = true
            connectionRepository.connectUsbDirect(port = port)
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
