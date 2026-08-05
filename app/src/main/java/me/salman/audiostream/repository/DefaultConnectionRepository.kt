package me.salman.audiostream.repository

import kotlinx.coroutines.flow.StateFlow
import me.salman.audiostream.core.network.connection.ConnectionManager
import me.salman.audiostream.model.ConnectionState
import me.salman.audiostream.model.ServerInfo

class DefaultConnectionRepository(
    private val connectionManager: ConnectionManager
) : ConnectionRepository {

    override val connectionState: StateFlow<ConnectionState> = connectionManager.connectionState
    override val serverInfo: StateFlow<ServerInfo> = connectionManager.serverInfo
    override val currentDeviceName: StateFlow<String> = connectionManager.currentDeviceName

    override suspend fun connect(ip: String, port: Int) {
        connectionManager.connect(ip = ip, port = port)
    }

    override suspend fun disconnect() {
        connectionManager.disconnect()
    }
}
