package com.livein.tenant.core.utils

import java.text.SimpleDateFormat
import java.util.Locale

object DateAndTimeUtils {

    fun getRelativeTime(date: String, time: String): String {
        // Normalize the date string by replacing dashes with slashes.
        val normalizedDate = date.replace("-", "/")
        val dateTimeStr = "$normalizedDate $time"
        // Our expected format is now dd/MM/yyyy hh:mm a
        val formatter = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault())
        val pastDate = formatter.parse(dateTimeStr) ?: return ""
        val now = System.currentTimeMillis()
        val diff = now - pastDate.time

        val seconds = diff / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24
        val years = days / 365

        return when {
            seconds < 60 -> "Just now"
            minutes < 60 -> "$minutes minute${if (minutes > 1) "s" else ""} ago"
            hours < 24 -> "$hours hour${if (hours > 1) "s" else ""} ago"
            days < 365 -> "$days day${if (days > 1) "s" else ""} ago"
            else -> "$years year${if (years > 1) "s" else ""} ago"
        }
    }

    fun formatDayMonth(date: String): String {
        val inputFormatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val normalizedDate = date.replace("-", "/")
        val parsedDate = inputFormatter.parse(normalizedDate) ?: return ""
        val outputFormatter = SimpleDateFormat("dd MMM", Locale.ENGLISH)
        return outputFormatter.format(parsedDate)
    }
}
