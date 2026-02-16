package com.livein.tenant.homemaker.model

import com.google.firebase.database.IgnoreExtraProperties

/**
 * Data model for homemaker assignments from Firebase Realtime Database.
 * Path: homemaker_assignments/{homemakerUid}/{yyyy-MM-dd}/{assignmentId}
 */
@IgnoreExtraProperties
data class HomemakerAssignment(
    var id: String = "",
    var childName: String = "",
    var societyId: String = "",
    var subscriptionId: String = "",
    var date: String = "",
    var status: String = "pending"
) {
    companion object {
        // Status constants
        const val STATUS_PENDING = "pending"
        const val STATUS_FOOD_IN_PROGRESS = "food_in_progress"
        const val STATUS_FOOD_MAKING_COMPLETED = "food_making_completed"
        const val STATUS_FOOD_DELIVERY_COMPLETED = "food_delivery_completed_to_partner"
        const val STATUS_PREPARED = "prepared" // legacy
        
        /**
         * Check if assignment is completed
         */
        fun isCompleted(status: String): Boolean {
            return status == STATUS_FOOD_DELIVERY_COMPLETED || status == STATUS_PREPARED
        }
    }
}
