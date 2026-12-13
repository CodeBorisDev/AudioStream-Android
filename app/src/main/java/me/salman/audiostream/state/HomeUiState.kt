package me.salman.audiostream.state

import me.salman.audiostream.core.audio.decoder.DecoderStatisticsData
import me.salman.audiostream.core.audio.playback.PlaybackStatisticsData
import me.salman.audiostream.core.network.receiver.ReceiveStatisticsData
import me.salman.audiostream.model.ConnectionMode
import me.salman.audiostream.model.ConnectionState
import me.salman.audiostream.model.LogEntry
import me.salman.audiostream.model.ServerInfo
import me.salman.audiostream.model.UsbDiagnosticsState

data class HomeUiState(
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val connectionMode: ConnectionMode = ConnectionMode.WI_FI_UDP,
    val serverInfo: ServerInfo = ServerInfo(),
    val currentDevice: String = "Not Connected",
    val recentLogs: List<LogEntry> = emptyList(),
    val isLoading: Boolean = false,
    val debugMode: Boolean = true,
    val receiveStats: ReceiveStatisticsData = ReceiveStatisticsData(),
    val decoderStats: DecoderStatisticsData = DecoderStatisticsData(),
    val playbackStats: PlaybackStatisticsData = PlaybackStatisticsData(),
    val usbDiagnostics: UsbDiagnosticsState = UsbDiagnosticsState(),
    val errorState: ErrorState = ErrorState()
)
