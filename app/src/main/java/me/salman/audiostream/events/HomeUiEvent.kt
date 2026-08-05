package me.salman.audiostream.events

sealed interface HomeUiEvent {
    object ConnectClicked : HomeUiEvent
    data class ConnectWithDetails(val ip: String, val port: Int) : HomeUiEvent
    object DisconnectClicked : HomeUiEvent
    object ClearLogs : HomeUiEvent
    object DismissError : HomeUiEvent
}
