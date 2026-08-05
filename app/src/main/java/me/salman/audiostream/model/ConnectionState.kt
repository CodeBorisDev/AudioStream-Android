package me.salman.audiostream.model

enum class ConnectionState(val label: String) {
    DISCONNECTED("Disconnected"),
    SEARCHING("Searching..."),
    CONNECTING("Connecting..."),
    CONNECTED("Connected"),
    STREAMING("Streaming Audio"),
    RECONNECTING("Reconnecting..."),
    CONNECTION_LOST("Connection Lost"),
    FAILED("Connection Failed")
}
