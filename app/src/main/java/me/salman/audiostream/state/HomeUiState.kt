package me.salman.audiostream.state

import me.salman.audiostream.core.audio.decoder.DecoderStatisticsData
import me.salman.audiostream.core.audio.playback.PlaybackStatisticsData
import me.salman.audiostream.core.network.receiver.ReceiveStatisticsData
import me.salman.audiostream.model.ConnectionState
import me.salman.audiostream.model.LogEntry
import me.salman.audiostream.model.ServerInfo

data class HomeUiState(
    val connectionState: ConnectionState = ConnectionState.CONNECTED,
    val serverInfo: ServerInfo = ServerInfo(),
    val currentDevice: String = "Desktop-PC (192.168.1.105)",
    val recentLogs: List<LogEntry> = emptyList(),
    val isLoading: Boolean = false,
    val debugMode: Boolean = true,
    val receiveStats: ReceiveStatisticsData = ReceiveStatisticsData(),
    val decoderStats: DecoderStatisticsData = DecoderStatisticsData(),
    val playbackStats: PlaybackStatisticsData = PlaybackStatisticsData(),
    val errorState: ErrorState = ErrorState()
)
