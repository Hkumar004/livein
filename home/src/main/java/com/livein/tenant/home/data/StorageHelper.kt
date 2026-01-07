package com.livein.tenant.home.data

import com.google.firebase.storage.FirebaseStorage
import com.livein.tenant.home.data.model.MediaItem
import kotlinx.coroutines.tasks.await

object StorageHelper {
    private val storage = FirebaseStorage.getInstance()

    /**
     * Delete all media files for a post from Firebase Storage
     * @param societyId Society ID
     * @param postId Post ID
     * @param mediaItems List of media items to extract file paths from
     */
    suspend fun deletePostMedia(
        societyId: String,
        postId: String,
        mediaItems: List<MediaItem>
    ) {
        try {
            // Delete files based on media items
            mediaItems.forEach { media ->
                // Extract file path from Storage URL
                val url = media.url
                if (url.isNotEmpty()) {
                    try {
                        val storageRef = storage.getReferenceFromUrl(url)
                        storageRef.delete().await()
                    } catch (e: Exception) {
                        // Log but continue - file might already be deleted
                        android.util.Log.w("StorageHelper", "Failed to delete media: ${e.message}")
                    }
                }

                // Delete thumbnail if it's a video
                if (media.type == "video" && media.thumbnailUrl.isNotEmpty()) {
                    try {
                        val thumbRef = storage.getReferenceFromUrl(media.thumbnailUrl)
                        thumbRef.delete().await()
                    } catch (e: Exception) {
                        android.util.Log.w("StorageHelper", "Failed to delete thumbnail: ${e.message}")
                    }
                }
            }

            // Also try to delete by pattern (in case media items don't have URLs)
            // This is a fallback to ensure all files are deleted
            val postStorageRef = storage.reference.child("posts/$societyId/$postId")
            
            try {
                val listResult = postStorageRef.listAll().await()
                listResult.items.forEach { item ->
                    try {
                        item.delete().await()
                    } catch (e: Exception) {
                        android.util.Log.w("StorageHelper", "Failed to delete file ${item.name}: ${e.message}")
                    }
                }
            } catch (e: Exception) {
                // Directory might not exist or be empty - that's okay
                android.util.Log.d("StorageHelper", "No files to delete or directory doesn't exist")
            }
        } catch (e: Exception) {
            android.util.Log.e("StorageHelper", "Error deleting post media: ${e.message}", e)
            throw e
        }
    }
}

