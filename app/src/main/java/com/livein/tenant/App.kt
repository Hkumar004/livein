package com.livein.tenant

import android.util.Log
import androidx.multidex.MultiDexApplication
import com.google.firebase.FirebaseApp
import com.livein.tenant.firebase.messaging.FCMTokenManager
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.firebase.utils.FirebaseModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class App : MultiDexApplication() {
    private val TAG = "App"
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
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

    /**
     * Register for notifications using FCMTokenManager
     * Call this method after user logs in
     */
    fun registerForNotifications(societyId: String, userId: String) {
        if (societyId.isNotEmpty() && userId.isNotEmpty()) {
            appScope.launch {
                try {
                    // Subscribe to society-specific topic
                    FCMTokenManager.subscribeToSocietyTopic(societyId)
                    
                    // Generate and save FCM token
                    val token = FCMTokenManager.generateAndSaveToken(societyId, userId)
                    if (token != null) {
                        Log.d(TAG, "✅ FCM token registered successfully via App.kt")
                    } else {
                        Log.e(TAG, "❌ Failed to register FCM token via App.kt")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Error registering for notifications", e)
                }
            }
        }
    }
}
