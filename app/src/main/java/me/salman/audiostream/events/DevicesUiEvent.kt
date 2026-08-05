package me.salman.audiostream.events

import me.salman.audiostream.model.Device
import me.salman.audiostream.model.DeviceType

sealed interface DevicesUiEvent {
    object RefreshDevices : DevicesUiEvent
    data class DeviceSelected(val device: Device) : DevicesUiEvent
    data class AddDevice(val name: String, val ip: String, val port: Int, val type: DeviceType) : DevicesUiEvent
    data class DeleteDevice(val deviceId: String) : DevicesUiEvent
    object DismissError : DevicesUiEvent
}
