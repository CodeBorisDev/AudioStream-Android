package me.salman.audiostream.repository

import kotlinx.coroutines.flow.StateFlow
import me.salman.audiostream.core.network.connection.ConnectionManager
import me.salman.audiostream.model.ConnectionMode
import me.salman.audiostream.model.ConnectionState
import me.salman.audiostream.model.ServerInfo

class DefaultConnectionRepository(
    private val connectionManager: ConnectionManager
) : ConnectionRepository {

    override val connectionState: StateFlow<ConnectionState> = connectionManager.connectionState
    override val connectionMode: StateFlow<ConnectionMode> = connectionManager.connectionMode
    override val serverInfo: StateFlow<ServerInfo> = connectionManager.serverInfo
    override val currentDeviceName: StateFlow<String> = connectionManager.currentDeviceName

    override fun setConnectionMode(mode: ConnectionMode) {
        connectionManager.setConnectionMode(mode)
    }

    override suspend fun connect(ip: String, port: Int) {
        connectionManager.connect(ip = ip, port = port)
    }

    override suspend fun connectUsbDirect(port: Int) {
        connectionManager.connectUsbDirect(port = port)
    }

    override suspend fun disconnect() {
        connectionManager.disconnect()
    }
}
