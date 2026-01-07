package com.livein.tenant.home.ui.viewmodels

import android.annotation.SuppressLint
import android.app.Application
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.livein.tenant.core.utils.ImageCompressor
import com.livein.tenant.core.utils.VideoCompressor
import com.livein.tenant.home.data.PostNotificationHelper
import com.livein.tenant.home.data.UploadStateManager
import com.livein.tenant.home.data.model.Author
import com.livein.tenant.home.data.model.LocalMedia
import com.livein.tenant.home.data.model.MediaItem
import com.livein.tenant.home.data.model.MediaType
import com.livein.tenant.home.data.model.SocialPost
import com.livein.tenant.core.utils.VideoThumbnailGenerator
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import java.util.concurrent.TimeoutException

class CreatePostViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val storage = FirebaseStorage.getInstance()
    
    // Application-scoped coroutine scope for long-running uploads (survives navigation)
    private val uploadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var societyId: String? = null

    private val _localMedia = MutableLiveData<List<LocalMedia>>(emptyList())
    val localMedia: LiveData<List<LocalMedia>> = _localMedia

    private val _posting = MutableLiveData(false)
    val posting: LiveData<Boolean> = _posting

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _postCreated = MutableLiveData<Unit>()
    val postCreated: LiveData<Unit> = _postCreated

    private val _uploadProgress = MutableLiveData<Int>(0)
    val uploadProgress: LiveData<Int> = _uploadProgress

    private val _compressionProgress = MutableLiveData<Int>(0)
    val compressionProgress: LiveData<Int> = _compressionProgress

    init {
        fetchSocietyId()
    }

    // Society ID

    private fun fetchSocietyId() {
        val uid = auth.currentUser?.uid ?: return

        FirebaseDatabase.getInstance()
            .getReference("users")
            .child(uid)
            .child("societyId")
            .get()
            .addOnSuccessListener {
                societyId = it.getValue(String::class.java)
            }
            .addOnFailureListener {
                _error.postValue("Failed to load society")
            }
    }

    // Media

    fun setLocalMedia(uris: List<Uri>, isVideo: Boolean) {
        _localMedia.value = uris.map {
            LocalMedia(
                uri = it,
                type = if (isVideo) MediaType.VIDEO else MediaType.IMAGE
            )
        }
    }

    // Create Post

    fun createPost(caption: String, authorName: String) {
        val uid = auth.currentUser?.uid ?: return
        val society = societyId ?: run {
            _error.value = "Society not loaded yet"
            return
        }

        val mediaList = _localMedia.value.orEmpty()
        val hashtags = extractHashtags(caption)

        _posting.value = true

        val postRef = firestore.collection("posts").document()
        val postId = postRef.id

        if (mediaList.isEmpty()) {
            // Save text-only post in background
            viewModelScope.launch {
                savePost(
                    postRef,
                    caption,
                    uid,
                    society,
                    authorName,
                    emptyList(),
                    "text",
                    hashtags
                )
            }
            return
        }

        // Start upload in background using application scope (survives navigation)
        uploadScope.launch {
            try {
                UploadStateManager.startUpload()
                val uploadedMedia = uploadMediaSequentially(
                    postId = postId,
                    societyId = society,
                    mediaList = mediaList
                )
                val postType = if (mediaList.any { it.type == MediaType.VIDEO }) "video" else "image"
                savePost(
                    postRef,
                    caption,
                    uid,
                    society,
                    authorName,
                    uploadedMedia,
                    postType,
                    hashtags
                )
                // Mark upload as complete after successful post save
                UploadStateManager.completeUpload()
                _posting.postValue(false)
            } catch (e: CancellationException) {
                // Handle cancellation gracefully - don't show error if user navigated away
                android.util.Log.d("CreatePostViewModel", "Upload cancelled: ${e.message}")
                UploadStateManager.setError("Upload was cancelled. Please try again.")
                _posting.postValue(false)
            } catch (e: Exception) {
                android.util.Log.e("CreatePostViewModel", "Upload failed", e)
                _posting.postValue(false)
                _error.postValue(e.message ?: "Upload failed")
                UploadStateManager.setError(e.message ?: "Upload failed")
            }
        }
    }

    // Upload Media
    
    /**
     * Retry a suspend function with exponential backoff
     * @param maxRetries Maximum number of retry attempts (default 3)
     * @param initialDelayMs Initial delay before first retry in milliseconds (default 1000)
     * @param maxDelayMs Maximum delay between retries in milliseconds (default 30000)
     * @param block The suspend function to retry
     */
    private suspend fun <T> retryWithBackoff(
        maxRetries: Int = 3,
        initialDelayMs: Long = 1000,
        maxDelayMs: Long = 30000,
        block: suspend () -> T
    ): T {
        var currentDelay = initialDelayMs
        var lastException: Exception? = null
        
        repeat(maxRetries) { attempt ->
            try {
                return block()
            } catch (e: CancellationException) {
                // Don't retry on cancellation
                throw e
            } catch (e: Exception) {
                lastException = e
                if (attempt < maxRetries - 1) {
                    android.util.Log.w("CreatePostViewModel", "Attempt ${attempt + 1} failed, retrying in ${currentDelay}ms: ${e.message}")
                    delay(currentDelay)
                    currentDelay = (currentDelay * 2).coerceAtMost(maxDelayMs)
                } else {
                    android.util.Log.e("CreatePostViewModel", "All $maxRetries attempts failed", e)
                }
            }
        }
        
        throw lastException ?: Exception("Retry failed")
    }

    private suspend fun uploadMediaSequentially(
        postId: String,
        societyId: String,
        mediaList: List<LocalMedia>
    ): List<MediaItem> {
        val uploaded = mutableListOf<MediaItem>()
        val context = getApplication<Application>()
        val totalMedia = mediaList.size

        for ((index, media) in mediaList.withIndex()) {
            try {
                // Calculate progress: compression is 30% of total, upload is 70%
                val compressionWeight = 0.3f
                val progressPerItem = 100f / totalMedia
                
                // Base progress is the progress from all completed items (0% for first, 50% for second if 2 items, etc.)
                val completedProgress = index * progressPerItem
                // Current item's compression range (30% of this item's progress)
                val itemCompressionStart = completedProgress
                val itemCompressionEnd = completedProgress + (progressPerItem * compressionWeight)
                // Current item's upload range (70% of this item's progress)
                val itemUploadStart = itemCompressionEnd
                val itemUploadEnd = completedProgress + progressPerItem
                
                android.util.Log.d("CreatePostViewModel", "Processing media ${index + 1}/$totalMedia: completed=$completedProgress, compression=$itemCompressionStart-$itemCompressionEnd, upload=$itemUploadStart-$itemUploadEnd")

                if (media.type == MediaType.IMAGE) {
                    // Compress image - show progress at start
                    UploadStateManager.updateCompressionProgress(
                        progress = itemCompressionStart.toInt(),
                        operation = "Compressing image ${index + 1}/$totalMedia"
                    )
                    _compressionProgress.postValue(itemCompressionStart.toInt())

                    val compressedUri = try {
                        ImageCompressor.compress(context, media.uri)
                    } catch (e: Exception) {
                        throw Exception("Failed to compress image ${index + 1}: ${e.message}", e)
                    }
                    
                    // Update progress after compression completes
                    UploadStateManager.updateCompressionProgress(
                        progress = itemCompressionEnd.toInt(),
                        operation = "Compressed image ${index + 1}/$totalMedia"
                    )
                    
                    // Upload image
                    val ref = storage.reference
                        .child("posts/$societyId/$postId/media_$index.jpg")
                
                    val uploadTask = ref.putFile(compressedUri)
                    
                    // Add progress listener for real-time updates
                    uploadTask.addOnProgressListener { taskSnapshot ->
                        val totalBytes = taskSnapshot.totalByteCount
                        if (totalBytes > 0) {
                            val uploadPercent = (100.0 * taskSnapshot.bytesTransferred / totalBytes).toInt()
                            // Calculate progress within the upload range for this item
                            val uploadProgress = itemUploadStart + ((itemUploadEnd - itemUploadStart) * (uploadPercent / 100f))
                            UploadStateManager.updateUploadProgress(
                                progress = uploadProgress.toInt().coerceAtMost(100),
                                operation = "Uploading image ${index + 1}/$totalMedia ($uploadPercent%)"
                            )
                        }
                    }
                    
                    // Wait for upload with timeout handling and retry (5 minutes per file)
                    retryWithBackoff(maxRetries = 3) {
                        try {
                            withTimeoutOrNull(5 * 60 * 1000L) {
                                uploadTask.await()
                            } ?: throw TimeoutException("Image upload timeout after 5 minutes")
                        } catch (e: TimeoutException) {
                            android.util.Log.e("CreatePostViewModel", "Image upload timeout: ${index + 1}/$totalMedia", e)
                            throw Exception("Image upload timed out. Please check your connection and try again.")
                        } catch (e: Exception) {
                            android.util.Log.e("CreatePostViewModel", "Image upload failed: ${index + 1}/$totalMedia", e)
                            throw Exception("Failed to upload image ${index + 1}: ${e.message}", e)
                        }
                    }
                    
                    val downloadUrl = retryWithBackoff(maxRetries = 3) {
                        try {
                            withTimeoutOrNull(30 * 1000L) { // 30 seconds for URL retrieval
                                ref.downloadUrl.await()
                            } ?: throw TimeoutException("Download URL timeout")
                        } catch (e: TimeoutException) {
                            android.util.Log.e("CreatePostViewModel", "Download URL timeout: ${index + 1}/$totalMedia", e)
                            throw Exception("Failed to get download URL for image ${index + 1}: Timeout")
                        } catch (e: Exception) {
                            android.util.Log.e("CreatePostViewModel", "Download URL failed: ${index + 1}/$totalMedia", e)
                            throw Exception("Failed to get download URL for image ${index + 1}: ${e.message}", e)
                        }
                    }
                    
                    uploaded.add(MediaItem(downloadUrl.toString(), "image"))
                    
                    // Update to show this item is complete
                    val currentProgress = itemUploadEnd.toInt().coerceAtMost(100)
                    _uploadProgress.postValue(currentProgress)
                    UploadStateManager.updateUploadProgress(
                        progress = currentProgress,
                        operation = "Uploaded ${index + 1}/$totalMedia"
                    )

                } else {
                    // Compress video - show progress at start
                    UploadStateManager.updateCompressionProgress(
                        progress = itemCompressionStart.toInt(),
                        operation = "Compressing video ${index + 1}/$totalMedia"
                    )
                    _compressionProgress.postValue(itemCompressionStart.toInt())

                    android.util.Log.d("CreatePostViewModel", "Starting video compression ${index + 1}/$totalMedia")
                    
                    val compressedVideoUri = try {
                        // Pass progress callback to video compressor
                        VideoCompressor.compress(
                            context, 
                            media.uri,
                            onProgress = { progressPercent ->
                                // Update progress during compression (0-100% of compression phase)
                                val compressionProgress = itemCompressionStart + ((itemCompressionEnd - itemCompressionStart) * (progressPercent / 100f))
                                UploadStateManager.updateCompressionProgress(
                                    progress = compressionProgress.toInt().coerceAtMost(itemCompressionEnd.toInt()),
                                    operation = "Compressing video ${index + 1}/$totalMedia ($progressPercent%)"
                                )
                                android.util.Log.d("CreatePostViewModel", "Video compression progress: $progressPercent% -> overall: ${compressionProgress.toInt()}%")
                            }
                        )
                    } catch (e: Exception) {
                        android.util.Log.e("CreatePostViewModel", "Video compression failed for ${index + 1}/$totalMedia", e)
                        throw Exception("Failed to compress video ${index + 1}: ${e.message}", e)
                    }
                    
                    android.util.Log.d("CreatePostViewModel", "Video compression completed for ${index + 1}/$totalMedia")
                    
                    // Update progress after compression completes
                    UploadStateManager.updateCompressionProgress(
                        progress = itemCompressionEnd.toInt(),
                        operation = "Compressed video ${index + 1}/$totalMedia"
                    )
                    
                    // Generate thumbnail
                    val thumbnailFile = try {
                        VideoThumbnailGenerator.generate(context, compressedVideoUri)
                    } catch (e: Exception) {
                        throw Exception("Failed to generate thumbnail for video ${index + 1}: ${e.message}", e)
                    }

                val videoRef = storage.reference
                    .child("posts/$societyId/$postId/video_$index.mp4")

                val thumbRef = storage.reference
                    .child("posts/$societyId/$postId/thumb_$index.jpg")

                    // Upload video (60% of upload phase)
                    val videoUploadStart = itemUploadStart
                    val videoUploadEnd = itemUploadStart + ((itemUploadEnd - itemUploadStart) * 0.6f)
                    
                    val videoUploadTask = videoRef.putFile(compressedVideoUri)
                    
                    // Add progress listener for video upload
                    videoUploadTask.addOnProgressListener { taskSnapshot ->
                        val totalBytes = taskSnapshot.totalByteCount
                        if (totalBytes > 0) {
                            val uploadPercent = (100.0 * taskSnapshot.bytesTransferred / totalBytes).toInt()
                            val uploadProgress = videoUploadStart + ((videoUploadEnd - videoUploadStart) * (uploadPercent / 100f))
                            UploadStateManager.updateUploadProgress(
                                progress = uploadProgress.toInt().coerceAtMost(100),
                                operation = "Uploading video ${index + 1}/$totalMedia ($uploadPercent%)"
                            )
                        }
                    }
                    
                    // Wait for video upload with timeout handling and retry (10 minutes for large videos)
                    retryWithBackoff(maxRetries = 3) {
                        try {
                            withTimeoutOrNull(10 * 60 * 1000L) { // 10 minutes for video upload
                                videoUploadTask.await()
                            } ?: throw TimeoutException("Video upload timeout after 10 minutes")
                        } catch (e: TimeoutException) {
                            android.util.Log.e("CreatePostViewModel", "Video upload timeout: ${index + 1}/$totalMedia", e)
                            throw Exception("Video upload timed out. Please check your connection and try again.")
                        } catch (e: Exception) {
                            android.util.Log.e("CreatePostViewModel", "Video upload failed: ${index + 1}/$totalMedia", e)
                            throw Exception("Failed to upload video ${index + 1}: ${e.message}", e)
                        }
                    }
                    
                    val videoUrl = retryWithBackoff(maxRetries = 3) {
                        try {
                            withTimeoutOrNull(30 * 1000L) { // 30 seconds for URL retrieval
                                videoRef.downloadUrl.await()
                            } ?: throw TimeoutException("Video URL timeout")
                        } catch (e: TimeoutException) {
                            android.util.Log.e("CreatePostViewModel", "Video URL timeout: ${index + 1}/$totalMedia", e)
                            throw Exception("Failed to get video URL ${index + 1}: Timeout")
                        } catch (e: Exception) {
                            android.util.Log.e("CreatePostViewModel", "Video URL failed: ${index + 1}/$totalMedia", e)
                            throw Exception("Failed to get video URL ${index + 1}: ${e.message}", e)
                        }
                    }

                    // Upload thumbnail (40% of upload phase)
                    val thumbUploadStart = videoUploadEnd
                    val thumbUploadEnd = itemUploadEnd
                    
                    val thumbUploadTask = thumbRef.putFile(thumbnailFile.toUri())
                    
                    // Add progress listener for thumbnail upload
                    thumbUploadTask.addOnProgressListener { taskSnapshot ->
                        val totalBytes = taskSnapshot.totalByteCount
                        if (totalBytes > 0) {
                            val uploadPercent = (100.0 * taskSnapshot.bytesTransferred / totalBytes).toInt()
                            val uploadProgress = thumbUploadStart + ((thumbUploadEnd - thumbUploadStart) * (uploadPercent / 100f))
                            UploadStateManager.updateUploadProgress(
                                progress = uploadProgress.toInt().coerceAtMost(100),
                                operation = "Uploading thumbnail ${index + 1}/$totalMedia ($uploadPercent%)"
                            )
                        }
                    }
                    
                    // Wait for thumbnail upload with timeout handling and retry
                    retryWithBackoff(maxRetries = 3) {
                        try {
                            withTimeoutOrNull(2 * 60 * 1000L) { // 2 minutes for thumbnail upload
                                thumbUploadTask.await()
                            } ?: throw TimeoutException("Thumbnail upload timeout")
                        } catch (e: TimeoutException) {
                            android.util.Log.e("CreatePostViewModel", "Thumbnail upload timeout: ${index + 1}/$totalMedia", e)
                            throw Exception("Thumbnail upload timed out. Please check your connection and try again.")
                        } catch (e: Exception) {
                            android.util.Log.e("CreatePostViewModel", "Thumbnail upload failed: ${index + 1}/$totalMedia", e)
                            throw Exception("Failed to upload thumbnail ${index + 1}: ${e.message}", e)
                        }
                    }
                    
                    val thumbUrl = retryWithBackoff(maxRetries = 3) {
                        try {
                            withTimeoutOrNull(30 * 1000L) { // 30 seconds for URL retrieval
                                thumbRef.downloadUrl.await()
                            } ?: throw TimeoutException("Thumbnail URL timeout")
                        } catch (e: TimeoutException) {
                            android.util.Log.e("CreatePostViewModel", "Thumbnail URL timeout: ${index + 1}/$totalMedia", e)
                            throw Exception("Failed to get thumbnail URL ${index + 1}: Timeout")
                        } catch (e: Exception) {
                            android.util.Log.e("CreatePostViewModel", "Thumbnail URL failed: ${index + 1}/$totalMedia", e)
                            throw Exception("Failed to get thumbnail URL ${index + 1}: ${e.message}", e)
                        }
                    }

                    uploaded.add(
                        MediaItem(
                            url = videoUrl.toString(),
                            type = "video",
                            thumbnailUrl = thumbUrl.toString()
                        )
                    )

                    // Update to show this item is complete
                    val currentProgress = itemUploadEnd.toInt().coerceAtMost(100)
                    _uploadProgress.postValue(currentProgress)
                    UploadStateManager.updateUploadProgress(
                        progress = currentProgress,
                        operation = "Uploaded ${index + 1}/$totalMedia"
                    )
                }
            } catch (e: Exception) {
                // Log error for this specific media item
                android.util.Log.e("CreatePostViewModel", "Failed to process media ${index + 1}/${totalMedia}: ${e.message}", e)
                // Re-throw to stop the entire upload
                throw Exception("Failed to upload media ${index + 1}/$totalMedia: ${e.message}", e)
            }
        }

        UploadStateManager.completeUpload()
        return uploaded
    }

    // Save Post

    private suspend fun savePost(
        postRef: DocumentReference,
        caption: String,
        authorId: String,
        societyId: String,
        authorName: String,
        media: List<MediaItem>,
        postType: String,
        hashtags: List<String>
    ) {
        val post = SocialPost(
            postId = postRef.id,
            societyId = societyId,
            authorId = authorId,
            author = Author(name = authorName),
            type = postType,
            caption = caption,
            media = media,
            hashtags = hashtags,
            likeCount = 0,
            commentCount = 0,
            createdAt = Timestamp.now()
        )

        try {
            UploadStateManager.updateUploadProgress(
                progress = 95,
                operation = "Saving post..."
            )
            postRef.set(post).await()
            
            // Send notifications to all society members
            val postPreview = if (caption.length > 100) caption.substring(0, 100) else caption
            val hasMedia = media.isNotEmpty()
            PostNotificationHelper.notifySocietyMembersNewPost(
                societyId = societyId,
                postId = postRef.id,
                authorName = authorName,
                postPreview = postPreview,
                hasMedia = hasMedia
            )
            
            _posting.postValue(false)
            _postCreated.postValue(Unit)
            UploadStateManager.completeUpload()
        } catch (e: Exception) {
            _posting.postValue(false)
            _error.postValue("Failed to create post: ${e.message}")
            UploadStateManager.setError("Failed to create post: ${e.message}")
        }
    }

    private fun extractHashtags(text: String): List<String> {
        return Regex("#(\\w+)")
            .findAll(text)
            .map { it.value.lowercase() }
            .distinct()
            .toList()
    }

    fun clearError() {
        _error.value = null
    }
}
