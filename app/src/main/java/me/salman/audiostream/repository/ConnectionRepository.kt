package me.salman.audiostream.repository

import kotlinx.coroutines.flow.StateFlow
import me.salman.audiostream.model.ConnectionState
import me.salman.audiostream.model.ServerInfo

interface ConnectionRepository {
    val connectionState: StateFlow<ConnectionState>
    val serverInfo: StateFlow<ServerInfo>
    val currentDeviceName: StateFlow<String>
    suspend fun connect(ip: String = "192.168.1.101", port: Int = 5000)
    suspend fun disconnect()
}
