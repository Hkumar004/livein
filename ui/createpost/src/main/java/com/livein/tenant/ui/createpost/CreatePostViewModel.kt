package com.livein.tenant.ui.createpost

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.util.FileUtils
import kotlinx.coroutines.launch

/**
 * Minimal ViewModel for CreatePostFragment.
 * Only handles UI validation and user profile loading.
 * All upload logic is delegated to VideoUploadForegroundService.
 */
class CreatePostViewModel(application: Application) : AndroidViewModel(application) {

    data class UserProfile(
        val userId: String,
        val societyId: String,
        val name: String
    )

    // User profile data
    private val _userProfile = MutableLiveData<UserProfile?>()
    val userProfile: LiveData<UserProfile?> = _userProfile

    // Loading state
    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    // Error state
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    init {
        loadUserProfile()
    }

    /**
     * Load user profile from SharedPreferences.
     */
    private fun loadUserProfile() {
        try {
            val userId = SharedPrefManager.getString("userId")
            val societyId = SharedPrefManager.getString("societyId")
            val name = SharedPrefManager.getString("userName")

            if (userId.isNullOrBlank() || societyId.isNullOrBlank() || name.isNullOrBlank()) {
                _error.value = "User profile incomplete. Please restart the app."
                return
            }

            _userProfile.value = UserProfile(userId, societyId, name)
        } catch (e: Exception) {
            _error.value = "Failed to load user profile: ${e.message}"
        }
    }

    /**
     * Validate post data before starting upload.
     */
    fun validatePostData(caption: String, videoUri: Uri): Boolean {
        // Check caption length
        if (caption.length > 500) {
            _error.value = "Caption cannot exceed 500 characters"
            return false
        }

        // Check video file
        val context = getApplication<Application>()
        val fileSize = FileUtils.getFileSize(context, videoUri)

        if (fileSize == 0L) {
            _error.value = "Invalid video file"
            return false
        }

        // Check storage space (rough estimate: compressed video will be ~50% of original)
        val estimatedCompressedSize = fileSize / 2
        if (!FileUtils.hasEnoughStorage(context, estimatedCompressedSize)) {
            _error.value = "Not enough storage space for video compression"
            return false
        }

        // Check if video is too large (limit to 500MB for safety)
        val maxSizeBytes = 500L * 1024 * 1024
        if (fileSize > maxSizeBytes) {
            _error.value = "Video file is too large (max 500MB)"
            return false
        }

        return true
    }

    /**
     * Clear error state.
     */
    fun clearError() {
        _error.value = null
    }

    /**
     * Refresh user profile data.
     */
    fun refreshUserProfile() {
        loadUserProfile()
    }
}
