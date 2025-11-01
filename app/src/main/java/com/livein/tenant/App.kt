package com.livein.tenant

import android.util.Log
import androidx.multidex.MultiDexApplication
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.messaging.FirebaseMessaging
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.firebase.utils.FirebaseModule

class App : MultiDexApplication() {
    private val TAG = "App"

    override fun onCreate() {
        super.onCreate()
        // Preload critical classes to ensure they're available
        preloadCriticalClasses()
        FirebaseModule.initializeFirebase(this)
        SharedPrefManager.initialize(this)
    }
    
    /**
     * Preload critical classes that might be in secondary dex files.
     * This ensures they're loaded early and available when needed.
     */
    private fun preloadCriticalClasses() {
        try {
            // Preload binding classes from shops module
            Class.forName("com.livein.tenant.shops.databinding.FragmentExploreShopsBinding")
            
            // Preload fragment classes
            Class.forName("com.livein.tenant.shops.ui.fragments.ExploreShopsFragment")
            Class.forName("com.livein.tenant.onboarding.ui.fragments.LoginFragment")
            Class.forName("com.livein.tenant.onboarding.ui.fragments.RegisterFragment")
            Class.forName("com.livein.tenant.LocalShopsFragment")
            Class.forName("com.livein.tenant.CityShopsFragment")
            
            Log.d(TAG, "Critical classes preloaded successfully")
        } catch (e: ClassNotFoundException) {
            Log.w(TAG, "Failed to preload some classes (this may be normal in some builds): ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "Error preloading classes", e)
        }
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
