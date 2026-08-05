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
import me.salman.audiostream.events.DevicesUiEvent
import me.salman.audiostream.model.Device
import me.salman.audiostream.model.DeviceType
import me.salman.audiostream.repository.DeviceRepository
import me.salman.audiostream.state.DevicesUiState
import me.salman.audiostream.state.ErrorState
import java.util.UUID

class DevicesViewModel(
    private val deviceRepository: DeviceRepository = AppContainer.deviceRepository
) : ViewModel() {

    private val _isRefreshing = MutableStateFlow(false)
    private val _errorState = MutableStateFlow(ErrorState())

    val uiState: StateFlow<DevicesUiState> = combine(
        deviceRepository.devices,
        deviceRepository.selectedDevice,
        _isRefreshing,
        _errorState
    ) { devices, selected, refreshing, error ->
        DevicesUiState(
            deviceList = devices,
            selectedDevice = selected,
            isRefreshing = refreshing,
            errorState = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DevicesUiState()
    )

    fun onEvent(event: DevicesUiEvent) {
        when (event) {
            DevicesUiEvent.RefreshDevices -> refresh()
            is DevicesUiEvent.DeviceSelected -> selectDevice(event.device)
            is DevicesUiEvent.AddDevice -> addDevice(event.name, event.ip, event.port, event.type)
            is DevicesUiEvent.DeleteDevice -> deleteDevice(event.deviceId)
            DevicesUiEvent.DismissError -> _errorState.update { it.copy(isVisible = false) }
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            deviceRepository.refreshDevices()
            _isRefreshing.value = false
        }
    }

    private fun selectDevice(device: Device) {
        viewModelScope.launch {
            deviceRepository.selectDevice(device)
        }
    }

    private fun addDevice(name: String, ip: String, port: Int, type: DeviceType) {
        viewModelScope.launch {
            val newDevice = Device(
                id = UUID.randomUUID().toString(),
                name = if (name.isBlank()) "Audio Server ($ip)" else name,
                ipAddress = ip,
                port = port,
                status = "Online",
                pingMs = 5,
                type = type,
                isSelected = true
            )
            deviceRepository.addDevice(newDevice)
        }
    }

    private fun deleteDevice(deviceId: String) {
        viewModelScope.launch {
            deviceRepository.deleteDevice(deviceId)
        }
    }
}
