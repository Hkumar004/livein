package com.livein.tenant.home.data

import android.content.Context
import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.storage.FirebaseStorage
import com.livein.tenant.core.utils.ImageCompressor
import kotlinx.coroutines.tasks.await

object ProfilePhotoHelper {
    private val storage = FirebaseStorage.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance()

    /**
     * Upload profile photo to Firebase Storage and update Realtime Database
     * @param context Application context
     * @param photoUri URI of the photo to upload
     * @param onProgress Callback for upload progress (0-100)
     * @return Download URL of the uploaded photo
     */
    suspend fun uploadProfilePhoto(
        context: Context,
        photoUri: Uri,
        onProgress: ((Int) -> Unit)? = null
    ): String {
        val userId = auth.currentUser?.uid ?: throw Exception("User not authenticated")
        
        try {
            // Compress image before upload
            val compressedUri = ImageCompressor.compress(context, photoUri)
            
            // Upload to Storage: profile_photos/{userId}.jpg
            val storageRef = storage.reference.child("profile_photos/$userId.jpg")
            val uploadTask = storageRef.putFile(compressedUri)
            
            // Track upload progress
            uploadTask.addOnProgressListener { taskSnapshot ->
                val totalBytes = taskSnapshot.totalByteCount
                if (totalBytes > 0) {
                    val progress = ((100.0 * taskSnapshot.bytesTransferred / totalBytes)).toInt()
                    onProgress?.invoke(progress)
                }
            }
            
            // Wait for upload to complete
            uploadTask.await()
            
            // Get download URL
            val downloadUrl = storageRef.downloadUrl.await()
            val photoUrl = downloadUrl.toString()
            
            // Update Realtime Database
            database.reference
                .child("users")
                .child(userId)
                .child("profilePhoto")
                .setValue(photoUrl)
                .await()
            
            return photoUrl
        } catch (e: Exception) {
            android.util.Log.e("ProfilePhotoHelper", "Failed to upload profile photo: ${e.message}", e)
            throw Exception("Failed to upload profile photo: ${e.message}", e)
        }
    }

    /**
     * Remove profile photo from Storage and Database
     */
    suspend fun removeProfilePhoto() {
        val userId = auth.currentUser?.uid ?: throw Exception("User not authenticated")
        
        try {
            // Delete from Storage
            val storageRef = storage.reference.child("profile_photos/$userId.jpg")
            storageRef.delete().await()
            
            // Remove URL from Database
            database.reference
                .child("users")
                .child(userId)
                .child("profilePhoto")
                .removeValue()
                .await()
        } catch (e: Exception) {
            android.util.Log.e("ProfilePhotoHelper", "Failed to remove profile photo: ${e.message}", e)
            throw Exception("Failed to remove profile photo: ${e.message}", e)
        }
    }
}

