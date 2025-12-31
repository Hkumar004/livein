package com.livein.tenant.home.data

import android.util.Log
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

/**
 * Helper class to send FCM notifications for new social media posts.
 * 
 * Sends notifications to all society members when a new post is created.
 * Uses Firebase topic messaging for efficient delivery to all society members.
 */
object PostNotificationHelper {
    private const val TAG = "PostNotificationHelper"
    private val dbRef = FirebaseDatabase.getInstance().reference
    private val notificationQueueRef = dbRef.child("notification_queue")
    private val usersRef = dbRef.child("users")

    /**
     * Send notification to all society members when a new post is created
     * 
     * @param societyId The society ID where the post was created
     * @param postId The post ID
     * @param authorName The name of the post author
     * @param postPreview First 100 characters of the post caption
     * @param hasMedia Whether the post contains images/videos
     */
    suspend fun notifySocietyMembersNewPost(
        societyId: String,
        postId: String,
        authorName: String,
        postPreview: String,
        hasMedia: Boolean
    ) {
        try {
            if (societyId.isEmpty()) {
                Log.w(TAG, "Society ID is empty, cannot send notifications")
                return
            }

            // Truncate preview to 100 characters
            val truncatedPreview = if (postPreview.length > 100) {
                postPreview.substring(0, 97) + "..."
            } else {
                postPreview
            }

            // Use topic messaging to send to all society members at once
            // Topic name format: "society_{societyId}"
            val topicName = "society_$societyId"
            
            // Create notification data for topic messaging
            val notificationData = mapOf(
                "type" to "new_post",
                "societyId" to societyId,
                "postId" to postId,
                "authorName" to authorName,
                "postPreview" to truncatedPreview,
                "hasMedia" to hasMedia,
                "timestamp" to System.currentTimeMillis()
            )

            // Write to notification queue with topic-based delivery
            // Cloud Functions will send to the topic instead of individual tokens
            val notificationId = notificationQueueRef.push().key
            if (notificationId != null) {
                val queueData = mapOf(
                    "type" to "new_post",
                    "recipientSocietyId" to societyId,
                    "topic" to topicName, // Indicate this should be sent to topic
                    "title" to "$authorName shared a new post",
                    "body" to truncatedPreview,
                    "data" to notificationData,
                    "timestamp" to System.currentTimeMillis()
                )
                
                notificationQueueRef.child(notificationId).setValue(queueData).await()
                Log.d(TAG, "✅ Post notification queued successfully for society: $societyId")
                Log.d(TAG, "   Notification ID: $notificationId")
                Log.d(TAG, "   Post ID: $postId, Author: $authorName")
                Log.d(TAG, "   Topic: $topicName")
            } else {
                Log.e(TAG, "❌ Failed to generate notification ID for society: $societyId")
            }

            // Alternative: Send to individual members (fallback if topic messaging not available)
            // This is more resource-intensive but ensures delivery
            try {
                sendToIndividualMembers(
                    societyId = societyId,
                    postId = postId,
                    authorName = authorName,
                    postPreview = truncatedPreview,
                    hasMedia = hasMedia
                )
            } catch (e: Exception) {
                Log.w(TAG, "Failed to send individual notifications, topic notification should still work", e)
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error sending post notification to society members", e)
        }
    }

    /**
     * Fallback: Send notifications to individual society members
     * This ensures delivery even if topic messaging fails
     */
    private suspend fun sendToIndividualMembers(
        societyId: String,
        postId: String,
        authorName: String,
        postPreview: String,
        hasMedia: Boolean
    ) {
        try {
            // Get all users in the society
            val usersSnapshot = usersRef
                .orderByChild("societyId")
                .equalTo(societyId)
                .get()
                .await()

            val memberIds = mutableListOf<String>()
            usersSnapshot.children.forEach { child ->
                val userId = child.key ?: ""
                if (userId.isNotEmpty()) {
                    memberIds.add(userId)
                }
            }

            if (memberIds.isEmpty()) {
                Log.d(TAG, "No members found in society $societyId")
                return
            }

            Log.d(TAG, "Sending notifications to ${memberIds.size} members in society $societyId")

            // Create notification for each member
            val notificationData = mapOf(
                "type" to "new_post",
                "postId" to postId,
                "societyId" to societyId,
                "authorName" to authorName,
                "postPreview" to postPreview,
                "hasMedia" to hasMedia,
                "timestamp" to System.currentTimeMillis()
            )

            // Batch create notifications (limit to avoid overwhelming the queue)
            val batchSize = 50
            memberIds.chunked(batchSize).forEach { batch ->
                batch.forEach { userId ->
                    val notificationId = notificationQueueRef.push().key
                    if (notificationId != null) {
                        val queueData = mapOf(
                            "type" to "new_post",
                            "recipientUserId" to userId,
                            "recipientSocietyId" to societyId,
                            "title" to "$authorName shared a new post",
                            "body" to postPreview,
                            "data" to notificationData,
                            "timestamp" to System.currentTimeMillis()
                        )
                        notificationQueueRef.child(notificationId).setValue(queueData).await()
                    }
                }
            }

            Log.d(TAG, "✅ Individual notifications queued for ${memberIds.size} members")

        } catch (e: Exception) {
            Log.e(TAG, "Error sending individual notifications", e)
            throw e
        }
    }
}

