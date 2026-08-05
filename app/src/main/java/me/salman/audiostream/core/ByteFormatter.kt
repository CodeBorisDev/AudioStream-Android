package me.salman.audiostream.core

import java.util.Locale

object ByteFormatter {
    fun formatBitrate(kbps: Int): String {
        return if (kbps >= 1000) {
            String.format(Locale.getDefault(), "%.1f Mbps", kbps / 1000.0)
        } else {
            "$kbps Kbps"
        }
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1_073_741_824 -> String.format(Locale.getDefault(), "%.2f GB", bytes / 1_073_741_824.0)
            bytes >= 1_048_576 -> String.format(Locale.getDefault(), "%.1f MB", bytes / 1_048_576.0)
            bytes >= 1024 -> String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
