package me.salman.audiostream.state

data class ErrorState(
    val title: String = "Error",
    val message: String = "",
    val recoverable: Boolean = true,
    val isVisible: Boolean = false
)
