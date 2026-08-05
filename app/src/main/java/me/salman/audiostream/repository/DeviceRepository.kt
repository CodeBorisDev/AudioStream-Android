package me.salman.audiostream.repository

import kotlinx.coroutines.flow.StateFlow
import me.salman.audiostream.model.Device

interface DeviceRepository {
    val devices: StateFlow<List<Device>>
    val selectedDevice: StateFlow<Device?>
    suspend fun refreshDevices()
    suspend fun selectDevice(device: Device)
    suspend fun addDevice(device: Device)
    suspend fun updateSelectedDevice(ip: String, port: Int)
    suspend fun deleteDevice(deviceId: String)
}
