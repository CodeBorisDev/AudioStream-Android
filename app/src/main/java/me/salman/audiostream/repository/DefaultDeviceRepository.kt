package me.salman.audiostream.repository

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.salman.audiostream.core.AppContainer
import me.salman.audiostream.core.network.connection.ConnectionManager
import me.salman.audiostream.core.network.discovery.DiscoveryManager
import me.salman.audiostream.core.storage.JsonStorageManager
import me.salman.audiostream.model.ConnectionMode
import me.salman.audiostream.model.Device
import me.salman.audiostream.model.DeviceType
import me.salman.audiostream.model.LogLevel
import java.io.File

class DefaultDeviceRepository(
    private val discoveryManager: DiscoveryManager = DiscoveryManager(),
    private val connectionManager: ConnectionManager? = null,
    private val storageFile: File? = null,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) : DeviceRepository {

    private val defaultList = listOf(
        Device(
            id = "dev_default_desktop",
            name = "AudioStream Desktop Server",
            ipAddress = "192.168.1.101",
            port = 5000,
            status = "Checking...",
            pingMs = 0,
            type = DeviceType.DESKTOP,
            isSelected = true
        )
    )

    private val initialList: List<Device> = if (storageFile != null && storageFile.exists()) {
        val loaded = JsonStorageManager.loadDevices(storageFile)
        if (loaded.isNotEmpty()) loaded else defaultList
    } else {
        defaultList
    }

    private val _devices = MutableStateFlow(initialList)
    override val devices: StateFlow<List<Device>> = _devices.asStateFlow()

    private val _selectedDevice = MutableStateFlow<Device?>(initialList.firstOrNull { it.isSelected } ?: initialList.firstOrNull())
    override val selectedDevice: StateFlow<Device?> = _selectedDevice.asStateFlow()

    init {
        val initial = _selectedDevice.value
        val settings = AppContainer.settingsRepository.settings.value
        if (connectionManager != null) {
            connectionManager.setConnectionMode(settings.connectionMode)
            if (initial != null) {
                connectionManager.setTargetServer(initial.ipAddress, initial.port, initial.name)
            }

            // Auto Connect functionality on startup if enabled in settings
            scope.launch {
                if (settings.autoConnect) {
                    if (settings.connectionMode == ConnectionMode.USB_DIRECT) {
                        AppContainer.logManager.log("[Auto Connect] Initiating startup USB Direct connection to 127.0.0.1:${settings.serverPort}", LogLevel.INFO)
                        connectionManager.connectUsbDirect(settings.serverPort)
                    } else if (initial != null) {
                        AppContainer.logManager.log("[Auto Connect] Initiating startup connection to ${initial.name} (${initial.ipAddress}:${initial.port})", LogLevel.INFO)
                        connectionManager.connect(initial.ipAddress, initial.port, initial.name)
                    }
                }
            }
        }
        if (settings.connectionMode == ConnectionMode.WI_FI_UDP) {
            scope.launch {
                refreshDevices()
            }
        }
    }

    private fun persistDevices() {
        if (storageFile != null) {
            JsonStorageManager.saveDevices(_devices.value, storageFile)
        }
    }

    override suspend fun refreshDevices() {
        val currentList = _devices.value
        if (currentList.isNotEmpty()) {
            val pingedList = discoveryManager.pingAllDevices(currentList)
            _devices.value = pingedList

            val currentSelected = _selectedDevice.value
            if (currentSelected != null) {
                val updatedSelected = pingedList.firstOrNull { it.id == currentSelected.id } ?: pingedList.firstOrNull()
                _selectedDevice.value = updatedSelected
            }
            persistDevices()
        }
    }

    override suspend fun selectDevice(device: Device) {
        val pinged = discoveryManager.pingDevice(device)
        _devices.update { list ->
            list.map { item ->
                if (item.id == pinged.id) pinged.copy(isSelected = true) else item.copy(isSelected = false)
            }
        }
        val selected = pinged.copy(isSelected = true)
        _selectedDevice.value = selected
        persistDevices()

        AppContainer.settingsRepository.updateSettings { it.copy(connectionMode = ConnectionMode.WI_FI_UDP) }
        AppContainer.logRepository.clearLogs()
        AppContainer.logManager.log("Selected & connecting to: ${selected.name} (${selected.ipAddress}:${selected.port})", LogLevel.INFO)

        connectionManager?.connect(
            ip = selected.ipAddress,
            port = selected.port,
            deviceName = selected.name
        )
    }

    override suspend fun addDevice(device: Device) {
        val pinged = discoveryManager.pingDevice(device)
        val newDeviceWithSelection = pinged.copy(isSelected = true)

        _devices.update { list ->
            val unselectedList = list.map { it.copy(isSelected = false) }
            unselectedList + newDeviceWithSelection
        }
        _selectedDevice.value = newDeviceWithSelection
        persistDevices()

        AppContainer.settingsRepository.updateSettings { it.copy(connectionMode = ConnectionMode.WI_FI_UDP) }
        AppContainer.logRepository.clearLogs()
        AppContainer.logManager.log("Added & connecting to: ${newDeviceWithSelection.name} (${newDeviceWithSelection.ipAddress}:${newDeviceWithSelection.port})", LogLevel.INFO)

        connectionManager?.connect(
            ip = newDeviceWithSelection.ipAddress,
            port = newDeviceWithSelection.port,
            deviceName = newDeviceWithSelection.name
        )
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
            persistDevices()
            connectionManager?.setTargetServer(ip, port, updated.name)
        } else {
            val newDev = Device(
                id = "dev_${System.currentTimeMillis()}",
                name = "AudioStream Desktop Server",
                ipAddress = ip,
                port = port,
                status = "Checking...",
                pingMs = 0,
                type = DeviceType.DESKTOP,
                isSelected = true
            )
            addDevice(newDev)
        }
    }

    override suspend fun deleteDevice(deviceId: String) {
        _devices.update { list ->
            list.filterNot { it.id == deviceId }
        }
        val remainingList = _devices.value

        if (_selectedDevice.value?.id == deviceId) {
            if (remainingList.isNotEmpty()) {
                val nextSelected = remainingList.first().copy(isSelected = true)
                _devices.update { list ->
                    list.map { item -> item.copy(isSelected = (item.id == nextSelected.id)) }
                }
                _selectedDevice.value = nextSelected
                AppContainer.logRepository.clearLogs()
                AppContainer.logManager.log("Switched to target device: ${nextSelected.name} (${nextSelected.ipAddress}:${nextSelected.port})", LogLevel.INFO)
                connectionManager?.disconnect()
                connectionManager?.setTargetServer(
                    ip = nextSelected.ipAddress,
                    port = nextSelected.port,
                    deviceName = nextSelected.name
                )
            } else {
                _selectedDevice.value = null
                AppContainer.logRepository.clearLogs()
                AppContainer.logManager.log("All target devices deleted", LogLevel.WARNING)
                connectionManager?.clearTargetServer()
            }
        }
        persistDevices()
    }
}
