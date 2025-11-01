package com.livein.tenant.firebase.database

import android.util.Log
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await

object FirebaseDatabaseManager {

    // Made public so inline functions can access it
    const val TAG = "FirebaseDatabaseManager"

    @PublishedApi
    internal val databaseReference = FirebaseDatabase.getInstance().reference


    suspend fun writeData(path: String, data: Any): Boolean {
        return try {
            Log.d(TAG, "Writing data to path: $path")
            databaseReference.child(path).setValue(data).await()
            Log.d(TAG, "Data written successfully to path: $path")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write data to path: $path", e)
            Log.e(TAG, "Error message: ${e.message}")
            false
        }
    }


    suspend inline fun <reified T> readData(path: String): T? {
        return try {
            Log.d(TAG, "Reading data from path: $path")
            val snapshot = databaseReference.child(path).get().await()
            val data = snapshot.getValue(T::class.java)
            Log.d(TAG, "Data read successfully from path: $path")
            data
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read data from path: $path", e)
            Log.e(TAG, "Error message: ${e.message}")
            null
        }
    }


    fun generateKey(path: String): String? {
        return databaseReference.child(path).push().key
    }
}
