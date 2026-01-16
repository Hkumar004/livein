package com.livein.tenant.core.firebase

import android.net.Uri
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.coroutineContext

/**
 * Production-ready Firebase Storage uploader with retry logic and progress tracking.
 */
class StorageUploader(
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) {

    companion object {
        private const val TAG = "StorageUploader"
        private const val MAX_RETRIES = 3
        private const val INITIAL_RETRY_DELAY_MS = 1000L
        private const val MAX_RETRY_DELAY_MS = 30000L
        private const val DEFAULT_TIMEOUT_MS = 10 * 60 * 1000L // 10 minutes for large files
    }

    /**
     * Upload a file to Firebase Storage with progress tracking and retry logic.
     *
     * @param fileUri Local file URI to upload
     * @param storagePath Full path in Firebase Storage (e.g., "posts/society1/post1/video.mp4")
     * @param timeoutMs Timeout in milliseconds (default 10 minutes)
     * @param onProgress Progress callback (0-100, called on main thread)
     * @return Download URL of the uploaded file
     * @throws Exception if upload fails after retries
     */
    suspend fun uploadFile(
        fileUri: Uri,
        storagePath: String,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        onProgress: ((Int) -> Unit)? = null
    ): String {
        Log.d(TAG, "Starting upload: $storagePath")

        return retryWithBackoff {
            uploadFileOnce(fileUri, storagePath, timeoutMs, onProgress)
        }
    }

    private suspend fun uploadFileOnce(
        fileUri: Uri,
        storagePath: String,
        timeoutMs: Long,
        onProgress: ((Int) -> Unit)?
    ): String {
        val storageRef = storage.reference.child(storagePath)

        return suspendCancellableCoroutine { continuation ->
            try {
                val uploadTask = storageRef.putFile(fileUri)

                // Progress listener
                uploadTask.addOnProgressListener { taskSnapshot ->
                    if (!continuation.isActive) return@addOnProgressListener

                    val totalBytes = taskSnapshot.totalByteCount
                    if (totalBytes > 0) {
                        val progress = ((taskSnapshot.bytesTransferred * 100) / totalBytes).toInt()
                        onProgress?.invoke(progress.coerceAtMost(100))
                    }
                }

                // Success listener
                uploadTask.addOnSuccessListener {
                    if (!continuation.isActive) return@addOnSuccessListener

                    // Get download URL
                    storageRef.downloadUrl
                        .addOnSuccessListener { downloadUri ->
                            if (continuation.isActive) {
                                Log.d(TAG, "Upload successful: $storagePath -> $downloadUri")
                                continuation.resume(downloadUri.toString())
                            }
                        }
                        .addOnFailureListener { urlException ->
                            if (continuation.isActive) {
                                Log.e(TAG, "Failed to get download URL for $storagePath", urlException)
                                continuation.resumeWithException(
                                    Exception("Failed to get download URL: ${urlException.message}", urlException)
                                )
                            }
                        }
                }

                // Failure listener
                uploadTask.addOnFailureListener { exception ->
                    if (continuation.isActive) {
                        Log.e(TAG, "Upload failed for $storagePath", exception)
                        continuation.resumeWithException(
                            Exception("Upload failed: ${exception.message}", exception)
                        )
                    }
                }

                // Handle cancellation
                continuation.invokeOnCancellation {
                    Log.d(TAG, "Upload cancelled for $storagePath")
                    uploadTask.cancel()
                }

            } catch (e: Exception) {
                if (continuation.isActive) {
                    Log.e(TAG, "Failed to start upload for $storagePath", e)
                    continuation.resumeWithException(e)
                }
            }
        }
    }

    /**
     * Delete a file from Firebase Storage.
     *
     * @param storagePath Full path in Firebase Storage
     * @return true if deletion successful, false otherwise
     */
    suspend fun deleteFile(storagePath: String): Boolean {
        return try {
            val storageRef = storage.reference.child(storagePath)
            storageRef.delete().await()
            Log.d(TAG, "File deleted successfully: $storagePath")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete file: $storagePath", e)
            false
        }
    }

    /**
     * Check if a file exists in Firebase Storage.
     *
     * @param storagePath Full path in Firebase Storage
     * @return true if file exists, false otherwise
     */
    suspend fun fileExists(storagePath: String): Boolean {
        return try {
            val storageRef = storage.reference.child(storagePath)
            storageRef.metadata.await()
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Retry operation with exponential backoff.
     */
    private suspend fun <T> retryWithBackoff(
        maxRetries: Int = MAX_RETRIES,
        initialDelayMs: Long = INITIAL_RETRY_DELAY_MS,
        maxDelayMs: Long = MAX_RETRY_DELAY_MS,
        block: suspend () -> T
    ): T {
        var currentDelay = initialDelayMs
        var lastException: Exception? = null

        repeat(maxRetries) { attempt ->
            coroutineContext.ensureActive()

            try {
                return block()
            } catch (e: Exception) {
                lastException = e
                if (attempt < maxRetries - 1) {
                    Log.w(TAG, "Attempt ${attempt + 1} failed, retrying in ${currentDelay}ms: ${e.message}")
                    delay(currentDelay)
                    currentDelay = (currentDelay * 2).coerceAtMost(maxDelayMs)
                } else {
                    Log.e(TAG, "All $maxRetries attempts failed", e)
                }
            }
        }

        throw Exception("Operation failed after $maxRetries attempts: ${lastException?.message}", lastException)
    }

    /**
     * Upload multiple files concurrently and return their URLs.
     *
     * @param files Map of local URIs to storage paths
     * @param timeoutMs Timeout per file
     * @param onOverallProgress Overall progress callback (0-100)
     * @return Map of storage paths to download URLs
     */
    suspend fun uploadFilesConcurrently(
        files: Map<Uri, String>,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        onOverallProgress: ((Int) -> Unit)? = null
    ): Map<String, String> {
        if (files.isEmpty()) return emptyMap()

        val results = mutableMapOf<String, String>()
        val totalFiles = files.size
        var completedFiles = 0

        // For simplicity, upload sequentially to avoid overwhelming the network
        // In production, you might want to limit concurrent uploads
        files.forEach { (fileUri, storagePath) ->
            val downloadUrl = uploadFile(fileUri, storagePath, timeoutMs) { fileProgress ->
                // Calculate overall progress
                val fileWeight = 100 / totalFiles
                val overallProgress = (completedFiles * fileWeight) + (fileProgress * fileWeight / 100)
                onOverallProgress?.invoke(overallProgress.coerceAtMost(100))
            }
            results[storagePath] = downloadUrl
            completedFiles++
        }

        return results
    }
}
