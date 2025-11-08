package com.livein.tenant.firebase.messaging

import android.util.Log
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

/**
 * Centralized FCM Token Manager
 * Handles FCM token generation, storage, and retrieval
 */
object FCMTokenManager {
    private const val TAG = "FCMTokenManager"
    private val dbRef = FirebaseDatabase.getInstance().reference
    private val userTokensRef = dbRef.child("user_tokens")

    /**
     * Generate and save FCM token for the current user
     * Call this when user logs in or token needs to be refreshed
     * 
     * @param societyId The society ID of the user
     * @param userId The Firebase Auth UID of the user
     */
    suspend fun generateAndSaveToken(societyId: String, userId: String): String? {
        return try {
            if (societyId.isEmpty() || userId.isEmpty()) {
                Log.w(TAG, "Cannot save token: societyId or userId is empty")
                return null
            }

            Log.d(TAG, "Generating FCM token for user: $userId, society: $societyId")

            // Get FCM token
            val token = FirebaseMessaging.getInstance().token.await()
            
            if (token.isNotEmpty()) {
                // Save token to Firebase
                val tokenRef = userTokensRef.child(societyId).child(userId)
                tokenRef.setValue(token).await()
                
                Log.d(TAG, "✅ FCM token saved successfully to: user_tokens/$societyId/$userId")
                Log.d(TAG, "Token: ${token.substring(0, 30)}...")
                
                return token
            } else {
                Log.e(TAG, "❌ FCM token is empty")
                return null
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to generate and save FCM token", e)
            return null
        }
    }

    /**
     * Save FCM token to Firebase (for use in NotificationService.onNewToken)
     * 
     * @param token The FCM token to save
     * @param societyId The society ID of the user
     * @param userId The Firebase Auth UID of the user
     */
    suspend fun saveToken(token: String, societyId: String, userId: String): Boolean {
        return try {
            if (societyId.isEmpty() || userId.isEmpty()) {
                Log.w(TAG, "Cannot save token: societyId or userId is empty")
                return false
            }

            if (token.isEmpty()) {
                Log.w(TAG, "Cannot save empty token")
                return false
            }

            Log.d(TAG, "Saving FCM token for user: $userId, society: $societyId")

            // Save token to Firebase
            val tokenRef = userTokensRef.child(societyId).child(userId)
            tokenRef.setValue(token).await()
            
            Log.d(TAG, "✅ FCM token saved successfully to: user_tokens/$societyId/$userId")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to save FCM token", e)
            return false
        }
    }

    /**
     * Get FCM token from Firebase
     * 
     * @param societyId The society ID of the user
     * @param userId The Firebase Auth UID of the user
     * @return The FCM token or null if not found
     */
    suspend fun getToken(societyId: String, userId: String): String? {
        return try {
            if (societyId.isEmpty() || userId.isEmpty()) {
                Log.w(TAG, "Cannot get token: societyId or userId is empty")
                return null
            }

            val tokenSnapshot = userTokensRef.child(societyId).child(userId).get().await()
            val token = tokenSnapshot.getValue(String::class.java)
            
            if (token != null && token.isNotEmpty()) {
                Log.d(TAG, "✅ FCM token retrieved for user: $userId")
                return token
            } else {
                Log.w(TAG, "⚠️ No FCM token found for user: $userId")
                return null
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to get FCM token", e)
            return null
        }
    }

    /**
     * Delete FCM token from Firebase (for logout)
     * 
     * @param societyId The society ID of the user
     * @param userId The Firebase Auth UID of the user
     */
    suspend fun deleteToken(societyId: String, userId: String): Boolean {
        return try {
            if (societyId.isEmpty() || userId.isEmpty()) {
                return false
            }

            val tokenRef = userTokensRef.child(societyId).child(userId)
            tokenRef.removeValue().await()
            
            Log.d(TAG, "✅ FCM token deleted for user: $userId")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to delete FCM token", e)
            return false
        }
    }

    /**
     * Refresh FCM token (generate new one and save)
     * Call this when token might be invalid
     * 
     * @param societyId The society ID of the user
     * @param userId The Firebase Auth UID of the user
     */
    suspend fun refreshToken(societyId: String, userId: String): String? {
        Log.d(TAG, "Refreshing FCM token for user: $userId")
        return generateAndSaveToken(societyId, userId)
    }

    /**
     * Subscribe to society topic for notifications
     * 
     * @param societyId The society ID
     */
    suspend fun subscribeToSocietyTopic(societyId: String): Boolean {
        return try {
            if (societyId.isEmpty()) {
                return false
            }

            val topicName = "society_$societyId"
            FirebaseMessaging.getInstance().subscribeToTopic(topicName).await()
            
            Log.d(TAG, "✅ Subscribed to topic: $topicName")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to subscribe to topic", e)
            return false
        }
    }

    /**
     * Unsubscribe from society topic
     * 
     * @param societyId The society ID
     */
    suspend fun unsubscribeFromSocietyTopic(societyId: String): Boolean {
        return try {
            if (societyId.isEmpty()) {
                return false
            }

            val topicName = "society_$societyId"
            FirebaseMessaging.getInstance().unsubscribeFromTopic(topicName).await()
            
            Log.d(TAG, "✅ Unsubscribed from topic: $topicName")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to unsubscribe from topic", e)
            return false
        }
    }
}

