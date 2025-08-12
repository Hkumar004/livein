package com.livein.tenant.firebase.database

import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await

object FirebaseDatabaseManager {

    @PublishedApi
    internal val databaseReference = FirebaseDatabase.getInstance().reference


    suspend fun writeData(path: String, data: Any): Boolean {
        return try {
            databaseReference.child(path).setValue(data).await()
            true
        } catch (e: Exception) {
            // Log the exception or handle it as needed
            false
        }
    }


    suspend inline fun <reified T> readData(path: String): T? {
        return try {
            val snapshot = databaseReference.child(path).get().await()
            snapshot.getValue(T::class.java)
        } catch (e: Exception) {
            // Log the exception or handle it as needed
            null
        }
    }


    fun generateKey(path: String): String? {
        return databaseReference.child(path).push().key
    }
}
