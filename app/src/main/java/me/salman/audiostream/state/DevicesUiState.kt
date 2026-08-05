package me.salman.audiostream.state

import me.salman.audiostream.model.Device

data class DevicesUiState(
    val deviceList: List<Device> = emptyList(),
    val selectedDevice: Device? = null,
    val isRefreshing: Boolean = false,
    val errorState: ErrorState = ErrorState()
)
