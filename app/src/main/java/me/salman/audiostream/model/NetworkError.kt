package me.salman.audiostream.model

sealed class NetworkError(val title: String, val message: String, val recoverable: Boolean = true) {
    object ServerNotFound : NetworkError("Server Not Found", "No active AudioStream Server responded on the local network.")
    object Timeout : NetworkError("Connection Timeout", "The server failed to respond within the timeout interval.")
    data class VersionMismatch(val serverVer: String, val clientVer: String) : NetworkError(
        "Protocol Mismatch",
        "Server protocol ($serverVer) is incompatible with client ($clientVer)."
    )
    object ConnectionRefused : NetworkError("Connection Refused", "The server refused the connection handshake request.")
    object UnknownHost : NetworkError("Unknown Host", "The specified server IP address could not be resolved.")
}
