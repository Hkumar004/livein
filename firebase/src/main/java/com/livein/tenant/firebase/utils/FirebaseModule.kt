package com.livein.tenant.firebase.utils


import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.database.FirebaseDatabase

object FirebaseModule {
    private const val TAG = "FirebaseModule"
    
    fun initializeFirebase(context: Context) {
        try {
            // Check if Firebase is already initialized
            val apps = FirebaseApp.getApps(context)
            if (apps.isNotEmpty()) {
                Log.d(TAG, "Firebase already initialized")
                return
            }
            
            // Try to initialize with default options
            try {
                FirebaseApp.initializeApp(context)
                Log.d(TAG, "Firebase initialized with default options")
            } catch (e: IllegalStateException) {
                // If default initialization fails (no google-services.json), try with minimal options
                if (e.message?.contains("no default options") == true) {
                    Log.w(TAG, "No google-services.json found. Firebase features will be disabled.")
                    Log.w(TAG, "To enable Firebase, add google-services.json to app/src/main/")
                    return
                }
                throw e
            }
            
            // Get Firebase Database instance (only if initialized)
            try {
                val database = FirebaseDatabase.getInstance()
                
                // Disable offline persistence to avoid caching old rules
                database.setPersistenceEnabled(false)
                
                // Force database to go online
                database.goOnline()
                
                Log.d(TAG, "Firebase initialized successfully")
                Log.d(TAG, "Database URL: ${database.reference.database.app.options.databaseUrl}")
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Firebase Database not available: ${e.message}")
            }
            // Note: setLogLevel() removed as it must be called before any database usage
            // and Firebase might already be initialized elsewhere
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing Firebase", e)
        }
    }
    
    fun isFirebaseInitialized(): Boolean {
        return try {
            FirebaseApp.getInstance() != null
        } catch (e: IllegalStateException) {
            false
        }
    }
}
