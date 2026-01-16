package com.livein.tenant.core.firebase

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.livein.tenant.core.media.MediaItem
import kotlinx.coroutines.tasks.await

/**
 * Handles Firestore post creation with proper error handling and validation.
 */
class FirestorePostWriter(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    companion object {
        private const val TAG = "FirestorePostWriter"
        private const val POSTS_COLLECTION = "posts"
    }

    /**
     * Data class for post creation
     */
    data class PostData(
        val postId: String,
        val societyId: String,
        val authorId: String,
        val authorName: String,
        val caption: String,
        val mediaItems: List<MediaItem>,
        val postType: String, // "text", "image", or "video"
        val hashtags: List<String> = emptyList(),
        val createdAt: Timestamp = Timestamp.now()
    )

    /**
     * Write post data to Firestore (simplified version for service).
     */
    suspend fun writePost(request: com.livein.tenant.core.media.VideoUploadRequest, mediaItems: List<MediaItem>) {
        val postData = hashMapOf(
            "postId" to request.requestId,
            "societyId" to request.societyId,
            "authorId" to request.authorId,
            "author" to hashMapOf("name" to request.authorName),
            "type" to "video",
            "caption" to request.caption,
            "media" to mediaItems.map { it.toMap() },
            "likeCount" to 0,
            "commentCount" to 0,
            "createdAt" to Timestamp.now()
        )

        val postRef = firestore.collection(POSTS_COLLECTION).document(request.requestId)
        postRef.set(postData).await()
        Log.d(TAG, "Post written to Firestore: ${request.requestId}")
    }

    private fun MediaItem.toMap(): Map<String, Any?> {
        return hashMapOf(
            "url" to url,
            "type" to type,
            "thumbnailUrl" to thumbnailUrl,
            "width" to width,
            "height" to height
        )
    }

    /**
     * Create a post document in Firestore.
     *
     * @param postData Post data to write
     * @return Document ID of the created post
     * @throws Exception if creation fails
     */
    suspend fun createPost(postData: PostData): String {
        Log.d(TAG, "Creating post for society: ${postData.societyId}, author: ${postData.authorId}")

        try {
            // Create the document data
            val documentData = hashMapOf(
                "postId" to postData.postId,
                "societyId" to postData.societyId,
                "authorId" to postData.authorId,
                "author" to mapOf(
                    "name" to postData.authorName,
                    "profilePhoto" to "" // Will be updated separately if needed
                ),
                "type" to postData.postType,
                "caption" to postData.caption,
                "media" to postData.mediaItems.map { mediaItem ->
                    mapOf(
                        "url" to mediaItem.url,
                        "type" to mediaItem.type,
                        "thumbnailUrl" to mediaItem.thumbnailUrl,
                        "width" to mediaItem.width,
                        "height" to mediaItem.height
                    )
                },
                "likeCount" to 0,
                "commentCount" to 0,
                "hashtags" to postData.hashtags,
                "createdAt" to postData.createdAt
            )

            // Create document reference
            val docRef = firestore.collection(POSTS_COLLECTION).document(postData.postId)

            // Write to Firestore
            docRef.set(documentData).await()

            Log.d(TAG, "Post created successfully: ${docRef.id}")
            return docRef.id

        } catch (e: Exception) {
            Log.e(TAG, "Failed to create post", e)
            throw Exception("Failed to create post in Firestore: ${e.message}", e)
        }
    }

    /**
     * Validate post data before creation.
     *
     * @param postData Post data to validate
     * @throws IllegalArgumentException if validation fails
     */
    fun validatePostData(postData: PostData) {
        require(postData.postId.isNotBlank()) { "postId cannot be blank" }
        require(postData.societyId.isNotBlank()) { "societyId cannot be blank" }
        require(postData.authorId.isNotBlank()) { "authorId cannot be blank" }
        require(postData.authorName.isNotBlank()) { "authorName cannot be blank" }
        require(postData.postType in listOf("text", "image", "video")) {
            "postType must be 'text', 'image', or 'video'"
        }

        // For media posts, ensure media items exist
        if (postData.postType != "text") {
            require(postData.mediaItems.isNotEmpty()) { "Media posts must have at least one media item" }
            postData.mediaItems.forEach { mediaItem ->
                require(mediaItem.url.isNotBlank()) { "Media URL cannot be blank" }
                require(mediaItem.type in listOf("image", "video")) { "Media type must be 'image' or 'video'" }
            }
        }

        // Validate hashtags (no empty strings)
        postData.hashtags.forEach { hashtag ->
            require(hashtag.isNotBlank()) { "Hashtags cannot be blank" }
        }
    }

    /**
     * Update post media URLs after upload completion.
     * Useful if you need to update URLs after initial post creation.
     *
     * @param postId Post document ID
     * @param mediaItems Updated media items with URLs
     */
    suspend fun updatePostMedia(postId: String, mediaItems: List<MediaItem>) {
        try {
            val docRef = firestore.collection(POSTS_COLLECTION).document(postId)

            val mediaData = mediaItems.map { mediaItem ->
                mapOf(
                    "url" to mediaItem.url,
                    "type" to mediaItem.type,
                    "thumbnailUrl" to mediaItem.thumbnailUrl,
                    "width" to mediaItem.width,
                    "height" to mediaItem.height
                )
            }

            docRef.update("media", mediaData).await()
            Log.d(TAG, "Post media updated: $postId")

        } catch (e: Exception) {
            Log.e(TAG, "Failed to update post media: $postId", e)
            throw Exception("Failed to update post media: ${e.message}", e)
        }
    }

    /**
     * Delete a post and its associated data.
     *
     * @param postId Post document ID
     * @param societyId Society ID for validation
     */
    suspend fun deletePost(postId: String, societyId: String) {
        try {
            val docRef = firestore.collection(POSTS_COLLECTION).document(postId)

            // First verify the post belongs to the society
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                throw Exception("Post not found: $postId")
            }

            val postSocietyId = snapshot.getString("societyId")
            if (postSocietyId != societyId) {
                throw Exception("Post does not belong to society: $societyId")
            }

            // Delete the document
            docRef.delete().await()
            Log.d(TAG, "Post deleted: $postId")

        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete post: $postId", e)
            throw Exception("Failed to delete post: ${e.message}", e)
        }
    }

    /**
     * Check if a post exists.
     *
     * @param postId Post document ID
     * @return true if post exists, false otherwise
     */
    suspend fun postExists(postId: String): Boolean {
        return try {
            val docRef = firestore.collection(POSTS_COLLECTION).document(postId)
            val snapshot = docRef.get().await()
            snapshot.exists()
        } catch (e: Exception) {
            Log.e(TAG, "Error checking if post exists: $postId", e)
            false
        }
    }
}
