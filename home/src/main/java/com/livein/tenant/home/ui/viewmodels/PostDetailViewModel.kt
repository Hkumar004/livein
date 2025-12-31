package com.livein.tenant.home.ui.viewmodels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import com.livein.tenant.home.data.model.SocialPost
import com.livein.tenant.home.data.repository.impl.SocialRepository
import kotlinx.coroutines.launch

class PostDetailViewModel(
    private val repository: SocialRepository = SocialRepository()
) : ViewModel() {
    private val auth = FirebaseAuth.getInstance()

    private val _post = MutableLiveData<SocialPost?>()
    val post: LiveData<SocialPost?> = _post

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _isLiked = MutableLiveData<Boolean>(false)
    val isLiked: LiveData<Boolean> = _isLiked

    // Real-time listeners
    private var likeCountListener: ListenerRegistration? = null
    private var commentCountListener: ListenerRegistration? = null

    /**
     * Load post details by ID
     */
    fun loadPost(postId: String) {
        _loading.value = true
        _error.value = null

        repository.getPostById(
            postId = postId,
            onSuccess = { post ->
                _loading.value = false
                _post.value = post
                if (post != null) {
                    checkLikeState(postId)
                    setupRealtimeListeners(postId)
                }
            },
            onError = { exception ->
                _loading.value = false
                _error.value = "Failed to load post: ${exception.message}"
            }
        )
    }

    /**
     * Check if current user has liked the post
     */
    private fun checkLikeState(postId: String) {
        val userId = auth.currentUser?.uid ?: return

        repository.checkIfLiked(
            postId = postId,
            userId = userId,
            onSuccess = { liked ->
                _isLiked.value = liked
            },
            onError = {
                _isLiked.value = false
            }
        )
    }

    /**
     * Toggle like on the post
     */
    fun toggleLike(postId: String) {
        val userId = auth.currentUser?.uid ?: run {
            _error.value = "User not logged in"
            return
        }

        val currentPost = _post.value ?: return
        val isCurrentlyLiked = _isLiked.value ?: false

        // Optimistic update
        _isLiked.value = !isCurrentlyLiked
        _post.value = currentPost.copy(
            likeCount = if (isCurrentlyLiked) currentPost.likeCount - 1 else currentPost.likeCount + 1
        )

        repository.toggleLike(
            postId = postId,
            userId = userId,
            isCurrentlyLiked = isCurrentlyLiked,
            onSuccess = {
                // Already updated optimistically
            },
            onError = { exception ->
                // Revert optimistic update
                _isLiked.value = isCurrentlyLiked
                _post.value = currentPost
                _error.value = "Failed to ${if (isCurrentlyLiked) "unlike" else "like"} post: ${exception.message}"
            }
        )
    }

    /**
     * Setup real-time listeners for like and comment counts
     */
    private fun setupRealtimeListeners(postId: String) {
        // Clear existing listeners
        likeCountListener?.remove()
        commentCountListener?.remove()

        // Like count listener
        likeCountListener = repository.listenToLikeCount(postId) { count ->
            val currentPost = _post.value ?: return@listenToLikeCount
            _post.value = currentPost.copy(likeCount = count)
        }

        // Comment count listener
        commentCountListener = repository.listenToCommentCount(postId) { count ->
            val currentPost = _post.value ?: return@listenToCommentCount
            _post.value = currentPost.copy(commentCount = count)
        }
    }

    /**
     * Clear error state
     */
    fun clearError() {
        _error.value = null
    }

    override fun onCleared() {
        super.onCleared()
        likeCountListener?.remove()
        commentCountListener?.remove()
    }
}

