package com.livein.tenant.shops.data.model

import com.google.firebase.database.PropertyName

/**
 * Data class representing an advertisement from Firebase Realtime Database.
 * Maps to the `/ads` path structure.
 */
data class AdData(
    @get:PropertyName("title")
    @set:PropertyName("title")
    var title: String = "",

    @get:PropertyName("redirectUrl")
    @set:PropertyName("redirectUrl")
    var redirectUrl: String? = null,

    @get:PropertyName("section")
    @set:PropertyName("section")
    var section: String = "", // enum: 'home', 'events', 'profile'

    @get:PropertyName("mediaType")
    @set:PropertyName("mediaType")
    var mediaType: String = "", // enum: 'imageAd', 'videoAd'

    @get:PropertyName("imageUrl")
    @set:PropertyName("imageUrl")
    var imageUrl: String? = null,

    @get:PropertyName("videoUrl")
    @set:PropertyName("videoUrl")
    var videoUrl: String? = null,

    @get:PropertyName("startDate")
    @set:PropertyName("startDate")
    var startDate: String = "", // ISO 8601 string

    @get:PropertyName("endDate")
    @set:PropertyName("endDate")
    var endDate: String = "", // ISO 8601 string

    @get:PropertyName("isActive")
    @set:PropertyName("isActive")
    var isActive: Boolean = false
) {
    /**
     * Check if the ad is currently valid (active and within date range)
     */
    fun isValid(): Boolean {
        if (!isActive) return false

        val now = System.currentTimeMillis()
        val start = parseDate(startDate) ?: return false
        val end = parseDate(endDate) ?: return false

        return now >= start && now <= end
    }

    /**
     * Check if the ad has valid media URL based on mediaType
     * If mediaType is missing, infer it from imageUrl/videoUrl presence
     */
    fun hasValidMedia(): Boolean {
        // If mediaType is not set, infer it from URL presence
        val inferredMediaType = if (mediaType.isBlank()) {
            when {
                !imageUrl.isNullOrBlank() -> "imageAd"
                !videoUrl.isNullOrBlank() -> "videoAd"
                else -> ""
            }
        } else {
            mediaType
        }
        
        return when (inferredMediaType.lowercase()) {
            "imagead" -> !imageUrl.isNullOrBlank()
            "videoad" -> !videoUrl.isNullOrBlank()
            else -> false
        }
    }
    
    /**
     * Get the effective media type (inferred if not set)
     */
    fun getEffectiveMediaType(): String {
        return if (mediaType.isBlank()) {
            when {
                !imageUrl.isNullOrBlank() -> "imageAd"
                !videoUrl.isNullOrBlank() -> "videoAd"
                else -> ""
            }
        } else {
            mediaType
        }
    }

    /**
     * Parse ISO 8601 date string to milliseconds
     * Supports multiple date formats for compatibility
     */
    private fun parseDate(dateString: String): Long? {
        if (dateString.isBlank()) return null
        
        return try {
            // Try modern Java 8+ Instant parsing first
            java.time.Instant.parse(dateString).toEpochMilli()
        } catch (e: Exception) {
            // Fallback to SimpleDateFormat for various formats
            try {
                // Try with milliseconds and Z
                java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
                    .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                    .parse(dateString)?.time
            } catch (e2: Exception) {
                try {
                    // Try without milliseconds
                    java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
                        .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
                        .parse(dateString)?.time
                } catch (e3: Exception) {
                    try {
                        // Try with timezone offset (e.g., +05:30)
                        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US)
                            .parse(dateString)?.time
                    } catch (e4: Exception) {
                        try {
                            // Try simple date format (yyyy-MM-dd)
                            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                                .parse(dateString)?.time
                        } catch (e5: Exception) {
                            // If all parsing fails, return null
                            null
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val SECTION_HOME = "home"
        const val SECTION_EVENTS = "events"
        const val SECTION_PROFILE = "profile"

        const val MEDIA_TYPE_IMAGE = "imageAd"
        const val MEDIA_TYPE_VIDEO = "videoAd"
    }
}

