package com.livein.tenant.firebase.chef

import android.util.Log
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Helper class to send FCM notifications for chef request status changes
 * Uses the same notification_queue pattern as OrderNotificationHelper for consistency
 */
object ChefNotificationHelper {
    private const val TAG = "ChefNotificationHelper"
    private val db = FirebaseDatabase.getInstance()
    private val notificationQueueRef = db.getReference("notification_queue")

    /**
     * Send notification to all chefs in a society when a new food request is created
     * Uses notification_queue pattern compatible with existing Cloud Functions
     */
    suspend fun notifyChefsNewRequest(societyId: String, tenantName: String, foodDescription: String) {
        try {
            if (societyId.isEmpty()) {
                Log.w(TAG, "Cannot notify chefs: societyId is empty")
                return
            }

            // Get all chefs in the society from Realtime Database
            val usersRef = db.getReference("users")
            val chefsSnapshot = usersRef
                .orderByChild("societyId")
                .equalTo(societyId)
                .get()
                .await()

            val chefIds = mutableListOf<String>()
            chefsSnapshot.children.forEach { child ->
                val role = (child.child("role").value as? String) ?: ""
                if (role.trim().lowercase() == "chef") {
                    val chefId = child.key ?: ""
                    if (chefId.isNotEmpty()) {
                        chefIds.add(chefId)
                    }
                }
            }

            if (chefIds.isEmpty()) {
                Log.d(TAG, "No chefs found in society $societyId")
                return
            }

            // Create notification for each chef using notification_queue pattern
            val title = "New Food Request"
            val body = "$tenantName wants: $foodDescription"
            
            chefIds.forEach { chefId ->
                try {
                    val notificationId = UUID.randomUUID().toString()
                    val notificationData = mapOf(
                        "type" to "chef_request_new",
                        "recipientUserId" to chefId,
                        "recipientSocietyId" to societyId,
                        "title" to title,
                        "body" to body,
                        "data" to mapOf(
                            "screen" to "chef_dashboard",
                            "societyId" to societyId,
                            "tenantName" to tenantName,
                            "foodDescription" to foodDescription
                        ),
                        "timestamp" to System.currentTimeMillis(),
                        "processed" to false
                    )
                    
                    notificationQueueRef.child(notificationId).setValue(notificationData).await()
                    Log.d(TAG, "✅ Queued notification for chef $chefId")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to queue notification for chef $chefId", e)
                }
            }

            Log.d(TAG, "✅ Queued notifications for ${chefIds.size} chefs about new request")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to notify chefs about new request", e)
        }
    }

    /**
     * Send notification to tenant when their request is accepted by a chef
     * Uses notification_queue pattern compatible with existing Cloud Functions
     */
    suspend fun notifyTenantRequestAccepted(
        tenantId: String,
        societyId: String,
        chefName: String,
        chefPhone: String,
        foodDescription: String
    ) {
        try {
            if (tenantId.isEmpty() || societyId.isEmpty()) {
                Log.w(TAG, "Cannot notify tenant: tenantId or societyId is empty")
                return
            }

            val notificationId = UUID.randomUUID().toString()
            val title = "Request Accepted!"
            val body = "$chefName has accepted your request for: $foodDescription"
            
            val notificationData = mapOf(
                "type" to "chef_request_accepted",
                "recipientUserId" to tenantId,
                "recipientSocietyId" to societyId,
                "title" to title,
                "body" to body,
                "data" to mapOf(
                    "screen" to "request_food",
                    "chefName" to chefName,
                    "chefPhone" to chefPhone,
                    "societyId" to societyId,
                    "foodDescription" to foodDescription
                ),
                "timestamp" to System.currentTimeMillis(),
                "processed" to false
            )
            
            notificationQueueRef.child(notificationId).setValue(notificationData).await()
            Log.d(TAG, "✅ Queued notification for tenant $tenantId about accepted request")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to notify tenant about accepted request", e)
        }
    }

    /**
     * Send notification to tenant when their request is completed by a chef
     * Uses notification_queue pattern compatible with existing Cloud Functions
     */
    suspend fun notifyTenantRequestCompleted(
        tenantId: String,
        societyId: String,
        chefName: String,
        foodDescription: String
    ) {
        try {
            if (tenantId.isEmpty() || societyId.isEmpty()) {
                Log.w(TAG, "Cannot notify tenant: tenantId or societyId is empty")
                return
            }

            val notificationId = UUID.randomUUID().toString()
            val title = "Order Completed!"
            val body = "$chefName has completed your order: $foodDescription"
            
            val notificationData = mapOf(
                "type" to "chef_request_completed",
                "recipientUserId" to tenantId,
                "recipientSocietyId" to societyId,
                "title" to title,
                "body" to body,
                "data" to mapOf(
                    "screen" to "request_food",
                    "chefName" to chefName,
                    "societyId" to societyId,
                    "foodDescription" to foodDescription
                ),
                "timestamp" to System.currentTimeMillis(),
                "processed" to false
            )
            
            notificationQueueRef.child(notificationId).setValue(notificationData).await()
            Log.d(TAG, "✅ Queued notification for tenant $tenantId about completed request")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to notify tenant about completed request", e)
        }
    }
}

