package com.livein.tenant.homemaker.utils

import android.graphics.Color

/**
 * Helper class for homemaker assignment status badge display
 */
object HomemakerStatusHelper {
    
    data class StatusBadge(
        val displayText: String,
        val color: Int
    )
    
    // Colors
    private val COLOR_ORANGE = Color.parseColor("#FF9800")
    private val COLOR_GREEN = Color.parseColor("#4CAF50")
    
    /**
     * Get status badge for homemaker assignment
     * preparedStyle = true (for homemaker)
     */
    fun getStatusBadge(status: String): StatusBadge {
        return when (status) {
            "food_in_progress" -> StatusBadge("In progress", COLOR_ORANGE)
            "food_making_completed" -> StatusBadge("Making completed", COLOR_ORANGE)
            "food_delivery_completed_to_partner" -> StatusBadge("Handed to delivery", COLOR_GREEN)
            "prepared" -> StatusBadge("Prepared", COLOR_GREEN)
            else -> StatusBadge("Pending", COLOR_ORANGE)
        }
    }
}
