package com.livein.tenant.home.data

import android.os.Handler
import android.os.Looper
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

/**
 * Application-scoped singleton to track ongoing upload state
 * Survives navigation and can be observed by MainActivity
 */
object UploadStateManager {
    
    enum class UploadStatus {
        IDLE,
        COMPRESSING,
        UPLOADING,
        COMPLETE,
        ERROR
    }
    
    data class UploadState(
        val status: UploadStatus = UploadStatus.IDLE,
        val progress: Int = 0, // 0-100
        val currentOperation: String = "",
        val errorMessage: String? = null
    )
    
    private val _uploadState = MutableLiveData<UploadState>(UploadState())
    val uploadState: LiveData<UploadState> = _uploadState
    
    private val mainHandler = Handler(Looper.getMainLooper())
    
    /**
     * Ensure updates are posted to main thread
     */
    private fun updateState(update: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            update()
        } else {
            mainHandler.post { update() }
        }
    }
    
    /**
     * Start a new upload session
     */
    fun startUpload() {
        updateState {
            _uploadState.value = UploadState(
                status = UploadStatus.COMPRESSING,
                progress = 0,
                currentOperation = "Preparing..."
            )
        }
    }
    
    /**
     * Update compression progress
     */
    fun updateCompressionProgress(progress: Int, operation: String) {
        updateState {
            _uploadState.value = _uploadState.value?.copy(
                status = UploadStatus.COMPRESSING,
                progress = progress,
                currentOperation = operation
            ) ?: UploadState(
                status = UploadStatus.COMPRESSING,
                progress = progress,
                currentOperation = operation
            )
        }
    }
    
    /**
     * Update upload progress
     */
    fun updateUploadProgress(progress: Int, operation: String) {
        updateState {
            _uploadState.value = _uploadState.value?.copy(
                status = UploadStatus.UPLOADING,
                progress = progress,
                currentOperation = operation
            ) ?: UploadState(
                status = UploadStatus.UPLOADING,
                progress = progress,
                currentOperation = operation
            )
        }
    }
    
    /**
     * Mark upload as complete
     */
    fun completeUpload() {
        updateState {
            _uploadState.value = _uploadState.value?.copy(
                status = UploadStatus.COMPLETE,
                progress = 100,
                currentOperation = "Upload complete!"
            )
        }
    }
    
    /**
     * Mark upload as error
     */
    fun setError(message: String) {
        updateState {
            _uploadState.value = _uploadState.value?.copy(
                status = UploadStatus.ERROR,
                errorMessage = message,
                currentOperation = "Upload failed"
            )
        }
    }
    
    /**
     * Reset upload state to IDLE
     */
    fun reset() {
        updateState {
            _uploadState.value = UploadState()
        }
    }
    
    /**
     * Check if upload is in progress
     */
    fun isUploading(): Boolean {
        val state = _uploadState.value
        return state?.status == UploadStatus.COMPRESSING || 
               state?.status == UploadStatus.UPLOADING
    }
    
    /**
     * Get current error message
     */
    fun getErrorMessage(): String? {
        return _uploadState.value?.errorMessage
    }
    
    /**
     * Check if upload has error
     */
    fun hasError(): Boolean {
        return _uploadState.value?.status == UploadStatus.ERROR
    }
}

