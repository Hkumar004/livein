package com.livein.tenant.firebase.chef

/**
 * Data class for Chef Requests in Firebase Realtime Database
 * Note: Fields are var (mutable) to support Realtime Database transactions
 */
data class ChefRequest(
    var requestId: String = "",
    var tenantId: String = "",
    var tenantName: String = "",
    var tenantPhone: String = "",
    var societyId: String = "",
    var foodDescription: String = "",
    var quantity: Int = 1,
    var status: String = "PENDING", // PENDING, ACCEPTED, COMPLETED
    var acceptedByChefId: String? = null,
    var acceptedByChefName: String? = null,
    var acceptedByChefPhone: String? = null,
    var createdAt: Long = System.currentTimeMillis(),
    // Composite keys for efficient queries in Realtime Database
    var societyId_status: String = "", // Format: "societyId_PENDING"
    var acceptedByChefId_status: String = "" // Format: "chefId_ACCEPTED"
) {
    /**
     * Initialize composite keys based on current values
     */
    fun updateCompositeKeys() {
        societyId_status = "${societyId}_$status"
        if (acceptedByChefId != null) {
            acceptedByChefId_status = "${acceptedByChefId}_$status"
        } else {
            acceptedByChefId_status = ""
        }
    }
}


