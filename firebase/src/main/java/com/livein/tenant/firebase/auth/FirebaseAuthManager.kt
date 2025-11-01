package com.livein.tenant.firebase.auth

import android.util.Log
import com.google.firebase.auth.*
import kotlinx.coroutines.tasks.await

object FirebaseAuthManager {

    private const val TAG = "FirebaseAuthManager"
    private val firebaseAuth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    suspend fun loginWithEmail(email: String, password: String): FirebaseUser? {
        return try {
            Log.d(TAG, "Attempting login for email: $email")
            val result = firebaseAuth.signInWithEmailAndPassword(email, password).await()
            Log.d(TAG, "Login successful for user: ${result.user?.uid}")
            result.user
        } catch (e: Exception) {
            Log.e(TAG, "Login failed for email: $email", e)
            Log.e(TAG, "Error message: ${e.message}")
            e.printStackTrace()
            null
        }
    }

    suspend fun registerWithEmail(email: String, password: String): FirebaseUser? {
        return try {
            Log.d(TAG, "Attempting registration for email: $email")
            val result = firebaseAuth.createUserWithEmailAndPassword(email, password).await()
            Log.d(TAG, "Registration successful for user: ${result.user?.uid}")
            result.user
        } catch (e: Exception) {
            Log.e(TAG, "Registration failed for email: $email", e)
            Log.e(TAG, "Error message: ${e.message}")
            e.printStackTrace()
            null
        }
    }

    fun logout() {
        Log.d(TAG, "User logged out")
        firebaseAuth.signOut()
    }

    fun getCurrentUser(): FirebaseUser? {
        val user = firebaseAuth.currentUser
        Log.d(TAG, "Current user: ${user?.uid ?: "No user logged in"}")
        return user
    }


    suspend fun sendPasswordResetEmail(email: String): Boolean {
        return try {
            Log.d(TAG, "Sending password reset email to: $email")
            firebaseAuth.sendPasswordResetEmail(email).await()
            Log.d(TAG, "Password reset email sent successfully")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send password reset email", e)
            e.printStackTrace()
            false
        }
    }

    fun getUserProfileIcon(): String? {
        return firebaseAuth.currentUser?.photoUrl?.toString()
    }
}
