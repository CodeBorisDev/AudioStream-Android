package me.salman.audiostream.repository

import kotlinx.coroutines.flow.StateFlow
import me.salman.audiostream.model.ConnectionMode
import me.salman.audiostream.model.ConnectionState
import me.salman.audiostream.model.ServerInfo

interface ConnectionRepository {
    val connectionState: StateFlow<ConnectionState>
    val connectionMode: StateFlow<ConnectionMode>
    val serverInfo: StateFlow<ServerInfo>
    val currentDeviceName: StateFlow<String>
    fun setConnectionMode(mode: ConnectionMode)
    suspend fun connect(ip: String = "192.168.1.101", port: Int = 5000)
    suspend fun connectUsbDirect(port: Int = 5000)
    suspend fun disconnect()
}
