package com.livein.tenant.firebase.utils


import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.database.FirebaseDatabase

object FirebaseModule {
    private const val TAG = "FirebaseModule"
    
    fun initializeFirebase(context: Context) {
        try {
            FirebaseApp.initializeApp(context)
            
            // Get Firebase Database instance
            val database = FirebaseDatabase.getInstance()
            
            // Disable offline persistence to avoid caching old rules
            database.setPersistenceEnabled(false)
            
            // Force database to go online
            database.goOnline()
            
            Log.d(TAG, "Firebase initialized successfully")
            Log.d(TAG, "Database URL: ${database.reference.database.app.options.databaseUrl}")
            // Note: setLogLevel() removed as it must be called before any database usage
            // and Firebase might already be initialized elsewhere
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing Firebase", e)
        }
    }
}
