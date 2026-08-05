package me.salman.audiostream.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatter {
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    fun currentTimestamp(): String {
        return timeFormat.format(Date())
    }

    fun formatTimestamp(date: Date): String {
        return timeFormat.format(date)
    }
}
