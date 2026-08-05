package me.salman.audiostream.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import me.salman.audiostream.model.Device
import me.salman.audiostream.model.DeviceType

class FakeDeviceRepository : DeviceRepository {
    private val initialList = listOf(
        Device(
            id = "dev_1",
            name = "AudioStream Desktop Server",
            ipAddress = "192.168.1.101",
            port = 5000,
            status = "Online",
            pingMs = 3,
            type = DeviceType.DESKTOP,
            isSelected = true
        )
    )

    private val _devices = MutableStateFlow(initialList)
    override val devices: StateFlow<List<Device>> = _devices.asStateFlow()

    private val _selectedDevice = MutableStateFlow<Device?>(initialList.first())
    override val selectedDevice: StateFlow<Device?> = _selectedDevice.asStateFlow()

    override suspend fun refreshDevices() {
        _devices.update { current ->
            current.map { device ->
                device.copy(pingMs = (2..15).random())
            }
        }
    }

    override suspend fun selectDevice(device: Device) {
        _devices.update { currentList ->
            currentList.map { item ->
                item.copy(isSelected = (item.id == device.id))
            }
        }
        _selectedDevice.value = device.copy(isSelected = true)
    }

    override suspend fun addDevice(device: Device) {
        _devices.update { list ->
            list + device
        }
    }

    override suspend fun updateSelectedDevice(ip: String, port: Int) {
        val currentSelected = _selectedDevice.value
        if (currentSelected != null) {
            val updated = currentSelected.copy(ipAddress = ip, port = port)
            _devices.update { list ->
                list.map { item ->
                    if (item.id == updated.id) updated else item
                }
            }
            _selectedDevice.value = updated
        }
    }

    override suspend fun deleteDevice(deviceId: String) {
        _devices.update { list ->
            list.filterNot { it.id == deviceId }
        }
    }
}
