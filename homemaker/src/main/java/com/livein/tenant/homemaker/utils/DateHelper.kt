package com.livein.tenant.homemaker.utils

import java.text.SimpleDateFormat
import java.util.*

/**
 * Utility class for date formatting and manipulation
 */
object DateHelper {
    private const val FIREBASE_DATE_FORMAT = "yyyy-MM-dd"
    private const val DISPLAY_DATE_FORMAT = "MMM dd, yyyy"
    
    private val firebaseDateFormatter = SimpleDateFormat(FIREBASE_DATE_FORMAT, Locale.getDefault())
    
    private val displayDateFormatter = SimpleDateFormat(DISPLAY_DATE_FORMAT, Locale.getDefault())
    
    /**
     * Get today's date in yyyy-MM-dd format
     */
    fun getTodayDateString(): String {
        return firebaseDateFormatter.format(Date())
    }
    
    /**
     * Convert yyyy-MM-dd to display format (e.g., "Feb 15, 2026")
     */
    fun formatDateForDisplay(dateString: String): String {
        return try {
            val date = firebaseDateFormatter.parse(dateString)
            date?.let { displayDateFormatter.format(it) } ?: dateString
        } catch (e: Exception) {
            dateString
        }
    }
    
    /**
     * Get weekday key from date string (monday, tuesday, etc.)
     */
    fun getWeekdayKey(dateString: String): String {
        return try {
            val date = firebaseDateFormatter.parse(dateString) ?: return ""
            val calendar = Calendar.getInstance()
            calendar.time = date
            
            when (calendar.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> "monday"
                Calendar.TUESDAY -> "tuesday"
                Calendar.WEDNESDAY -> "wednesday"
                Calendar.THURSDAY -> "thursday"
                Calendar.FRIDAY -> "friday"
                Calendar.SATURDAY -> "saturday"
                Calendar.SUNDAY -> "sunday"
                else -> ""
            }
        } catch (e: Exception) {
            ""
        }
    }
    
    /**
     * Check if date is Sunday
     */
    fun isSunday(dateString: String): Boolean {
        return getWeekdayKey(dateString) == "sunday"
    }
    
    /**
     * Convert Date to Firebase format string
     */
    fun dateToFirebaseString(date: Date): String {
        return firebaseDateFormatter.format(date)
    }
    
    /**
     * Parse Firebase date string to Date
     */
    fun firebaseStringToDate(dateString: String): Date? {
        return try {
            firebaseDateFormatter.parse(dateString)
        } catch (e: Exception) {
            null
        }
    }
}
