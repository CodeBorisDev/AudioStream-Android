package me.salman.audiostream.events

import me.salman.audiostream.model.ConnectionMode

sealed interface HomeUiEvent {
    data class ConnectionModeChanged(val mode: ConnectionMode) : HomeUiEvent
    object TestUsbConnection : HomeUiEvent
    object RefreshUsbStatus : HomeUiEvent
    object ConnectClicked : HomeUiEvent
    data class ConnectWithDetails(val ip: String, val port: Int) : HomeUiEvent
    object DisconnectClicked : HomeUiEvent
    object ClearLogs : HomeUiEvent
    object DismissError : HomeUiEvent
}
