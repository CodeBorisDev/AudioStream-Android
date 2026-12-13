package me.salman.audiostream.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.salman.audiostream.core.PlaceholderDataFactory
import me.salman.audiostream.model.ConnectionMode
import me.salman.audiostream.model.ConnectionState
import me.salman.audiostream.model.LogLevel
import me.salman.audiostream.model.ServerInfo

class FakeConnectionRepository(
    private val logRepository: LogRepository? = null
) : ConnectionRepository {
    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _connectionMode = MutableStateFlow(ConnectionMode.WI_FI_UDP)
    override val connectionMode: StateFlow<ConnectionMode> = _connectionMode.asStateFlow()

    private val _serverInfo = MutableStateFlow(
        PlaceholderDataFactory.createDefaultServerInfo().copy(
            ipAddress = "192.168.1.101",
            port = 5000
        )
    )
    override val serverInfo: StateFlow<ServerInfo> = _serverInfo.asStateFlow()

    private val _currentDeviceName = MutableStateFlow("Desktop-PC (192.168.1.101)")
    override val currentDeviceName: StateFlow<String> = _currentDeviceName.asStateFlow()

    override fun setConnectionMode(mode: ConnectionMode) {
        _connectionMode.value = mode
    }

    override suspend fun connect(ip: String, port: Int) {
        _connectionMode.value = ConnectionMode.WI_FI_UDP
        _currentDeviceName.value = "Desktop-PC ($ip)"
        _serverInfo.value = _serverInfo.value.copy(ipAddress = ip, port = port)
        _connectionState.value = ConnectionState.SEARCHING
        logRepository?.addLog("Searching for active server at $ip:$port...", LogLevel.INFO)

        _connectionState.value = ConnectionState.CONNECTING
        logRepository?.addLog("Handshake initiated with $ip:$port", LogLevel.WARNING)

        _connectionState.value = ConnectionState.STREAMING
        logRepository?.addLog("Connected to $ip:$port! Streaming Opus Audio", LogLevel.SUCCESS)
    }

    override suspend fun connectUsbDirect(port: Int) {
        _connectionMode.value = ConnectionMode.USB_DIRECT
        _currentDeviceName.value = "USB Direct (127.0.0.1:$port)"
        _serverInfo.value = _serverInfo.value.copy(ipAddress = "127.0.0.1", port = port)
        _connectionState.value = ConnectionState.STREAMING
    }

    override suspend fun disconnect() {
        _connectionState.value = ConnectionState.DISCONNECTED
        logRepository?.addLog("Disconnected from server", LogLevel.INFO)
    }
}
