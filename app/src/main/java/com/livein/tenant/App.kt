package com.livein.tenant

import android.app.Application
import android.util.Log
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.messaging.FirebaseMessaging
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.firebase.utils.FirebaseModule

class App : Application() {
    private val TAG = "App"

    override fun onCreate() {
        super.onCreate()
        FirebaseModule.initializeFirebase(this)
        SharedPrefManager.initialize(this)
    }

    // Call this method after user logs in
    fun registerForNotifications(societyId: String, userId: String) {
        if (societyId.isNotEmpty()) {
            // Subscribe to society-specific topic
            val topicName = "society_$societyId"
            FirebaseMessaging.getInstance().subscribeToTopic(topicName)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Log.d(TAG, "Subscribed to topic: $topicName")
                    } else {
                        Log.e(TAG, "Failed to subscribe to topic: $topicName")
                    }
                }

            // Get and save FCM token
            FirebaseMessaging.getInstance().token
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val token = task.result

                        // Save token to Firebase
                        val database = FirebaseDatabase.getInstance()
                        val tokenRef = database.getReference("user_tokens")
                            .child(societyId)
                            .child(userId.ifEmpty { "anonymous_${System.currentTimeMillis()}" })

                        tokenRef.setValue(token)
                            .addOnSuccessListener {
                                Log.d(TAG, "Token saved successfully")
                            }
                            .addOnFailureListener { e ->
                                Log.e(TAG, "Failed to save token: ${e.message}")
                            }
                    } else {
                        Log.e(TAG, "Failed to get FCM token", task.exception)
                    }
                }
        }
    }
}
