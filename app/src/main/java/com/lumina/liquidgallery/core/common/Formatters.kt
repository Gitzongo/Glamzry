package com.lumina.liquidgallery.core.common

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object Formatters {
    private val headerDateFormat = ThreadLocal.withInitial {
        SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
    }
    private val headerDateYearFormat = ThreadLocal.withInitial {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    }
    private val fullDateFormat = ThreadLocal.withInitial {
        SimpleDateFormat("MMMM d, yyyy 'at' h:mm a", Locale.getDefault())
    }
    private val monthYearFormat = ThreadLocal.withInitial {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    }
    private val yearFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy", Locale.getDefault())
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSeconds = TimeUnit.MILLISECONDS.toSeconds(durationMs)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatDateGroupHeader(timestampMs: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return when {
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) -> "Today"

            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR) == 1 -> "Yesterday"

            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) ->
                headerDateFormat.get()?.format(Date(timestampMs)).orEmpty()

            else -> headerDateYearFormat.get()?.format(Date(timestampMs)).orEmpty()
        }
    }

    fun formatMonthYear(timestampMs: Long): String =
        monthYearFormat.get()?.format(Date(timestampMs)).orEmpty()

    fun formatYear(timestampMs: Long): String =
        yearFormat.get()?.format(Date(timestampMs)).orEmpty()

    fun formatFullDate(timestampMs: Long): String =
        fullDateFormat.get()?.format(Date(timestampMs)).orEmpty()
}
