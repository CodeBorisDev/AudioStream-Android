package me.salman.audiostream.core

object LatencyFormatter {
    fun formatLatency(ms: Int): String {
        return when {
            ms <= 0 -> "< 1 ms"
            else -> "$ms ms"
        }
    }
}
