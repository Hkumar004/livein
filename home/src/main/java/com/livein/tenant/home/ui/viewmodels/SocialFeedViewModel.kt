package com.livein.tenant.home.ui.viewmodels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import com.livein.tenant.home.data.model.SocialPost
import com.livein.tenant.home.data.repository.impl.SocialRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SocialFeedViewModel(
    private val repository: SocialRepository = SocialRepository()
) : ViewModel() {
    private val auth = FirebaseAuth.getInstance()
    private var societyId: String? = null
    private var lastVisibleDoc: DocumentSnapshot? = null
    private var isLastPage = false
    private var isLoading = false

    // Real-time listeners
    private val likeCountListeners: MutableMap<String, ListenerRegistration> = mutableMapOf()
    private val commentCountListeners: MutableMap<String, ListenerRegistration> = mutableMapOf()

    private val _posts = MutableLiveData<List<SocialPost>>(emptyList())
    val posts: LiveData<List<SocialPost>> = _posts

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _empty = MutableLiveData(false)
    val empty: LiveData<Boolean> = _empty

    // Like state tracking
    private val _likeStates = MutableLiveData<Map<String, Boolean>>(emptyMap())
    val likeStates: LiveData<Map<String, Boolean>> = _likeStates

    // Error handling
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    // Interaction loading states
    private val _interactionLoading = MutableLiveData<Set<String>>(emptySet())
    val interactionLoading: LiveData<Set<String>> = _interactionLoading

    // Retry state
    private val _retryAvailable = MutableLiveData<Boolean>(false)
    val retryAvailable: LiveData<Boolean> = _retryAvailable

    fun initFeed() {
        if (societyId != null) return

        val uid = auth.currentUser?.uid ?: return

        FirebaseDatabase.getInstance()
            .getReference("users")
            .child(uid)
            .child("societyId")
            .get()
            .addOnSuccessListener { snapshot ->
                societyId = snapshot.getValue(String::class.java)

                if (societyId != null) {
                    loadInitialFeed()
                } else {
                    _empty.value = true
                }
            }
    }

    fun loadInitialFeed() {
        val society = societyId ?: return
        if (isLoading) return

        isLoading = true
        isLastPage = false
        lastVisibleDoc = null
        _loading.value = true

        repository.fetchInitialPosts(
            societyId = society,
            onSuccess = { posts, lastDoc ->
                isLoading = false
                _loading.value = false

                lastVisibleDoc = lastDoc
                isLastPage = lastDoc == null

                _posts.value = posts
                _empty.value = posts.isEmpty()

                // Load like states for new posts
                loadLikeStates()
                // Setup real-time listeners
                setupRealtimeListeners()
            },
            onError = { exception ->
                isLoading = false
                _loading.value = false
                _error.value = "Failed to load feed: ${exception.message}"
                _retryAvailable.value = true
            }
        )
    }

    fun loadMore() {
        val society = societyId ?: return
        if (isLoading || isLastPage || lastVisibleDoc == null) return

        isLoading = true

        repository.fetchMorePosts(
            societyId = society,
            lastVisibleDoc = lastVisibleDoc!!,
            onSuccess = { newPosts, newLastDoc ->
                isLoading = false

                if (newPosts.isNotEmpty()) {
                    _posts.value = _posts.value.orEmpty() + newPosts
                    // Load like states for new posts
                    loadLikeStates()
                    // Setup listeners for new posts
                    setupRealtimeListeners()
                }

                lastVisibleDoc = newLastDoc
                isLastPage = newLastDoc == null
            },
            onError = { exception ->
                isLoading = false
                _error.value = "Failed to load more posts: ${exception.message}"
            }
        )
    }

    fun refresh() {
        isLastPage = false
        lastVisibleDoc = null
        _posts.value = emptyList()
        _error.value = null
        _retryAvailable.value = false
        // Clear listeners
        clearAllListeners()
        loadInitialFeed()
    }

    /**
     * Retry loading after error
     */
    fun retry() {
        _retryAvailable.value = false
        _error.value = null
        if (_posts.value.isNullOrEmpty()) {
            loadInitialFeed()
        } else {
            loadMore()
        }
    }

    /**
     * Toggle like on a post with optimistic UI update
     */
    fun toggleLike(postId: String) {
        val userId = auth.currentUser?.uid ?: run {
            _error.value = "User not logged in"
            return
        }

        val currentPosts = _posts.value ?: return
        val post = currentPosts.find { it.postId == postId } ?: return
        val currentLikeStates = _likeStates.value ?: emptyMap()
        val isCurrentlyLiked = currentLikeStates[postId] ?: false

        // Optimistic update - update UI immediately
        val updatedLikeStates = currentLikeStates.toMutableMap()
        updatedLikeStates[postId] = !isCurrentlyLiked
        _likeStates.value = updatedLikeStates

        val updatedPosts = currentPosts.map { p ->
            if (p.postId == postId) {
                p.copy(likeCount = if (isCurrentlyLiked) p.likeCount - 1 else p.likeCount + 1)
            } else {
                p
            }
        }
        _posts.value = updatedPosts

        // Mark as loading
        val loadingSet = _interactionLoading.value?.toMutableSet() ?: mutableSetOf()
        loadingSet.add(postId)
        _interactionLoading.value = loadingSet

        // Actual API call
        repository.toggleLike(
            postId = postId,
            userId = userId,
            isCurrentlyLiked = isCurrentlyLiked,
            onSuccess = { liked ->
                // Update is already done optimistically
                loadingSet.remove(postId)
                _interactionLoading.value = loadingSet
            },
            onError = { exception ->
                // Revert optimistic update on error
                val revertedLikeStates = currentLikeStates.toMutableMap()
                revertedLikeStates[postId] = isCurrentlyLiked
                _likeStates.value = revertedLikeStates

                val revertedPosts = currentPosts.map { p ->
                    if (p.postId == postId) {
                        p.copy(likeCount = if (isCurrentlyLiked) p.likeCount else p.likeCount - 1)
                    } else {
                        p
                    }
                }
                _posts.value = revertedPosts

                loadingSet.remove(postId)
                _interactionLoading.value = loadingSet
                _error.value = "Failed to ${if (isCurrentlyLiked) "unlike" else "like"} post: ${exception.message}"
            }
        )
    }

    /**
     * Load like states for all posts in the feed
     * Uses callbacks - checks likes for all posts and aggregates results
     */
    fun loadLikeStates() {
        val userId = auth.currentUser?.uid ?: return
        val posts = _posts.value ?: return

        if (posts.isEmpty()) return

        val likeStatesMap = mutableMapOf<String, Boolean>()
        var completedCount = 0
        val totalPosts = posts.size

        posts.forEach { post ->
            repository.checkIfLiked(
                postId = post.postId,
                userId = userId,
                onSuccess = { liked ->
                    likeStatesMap[post.postId] = liked
                    completedCount++
                    if (completedCount == totalPosts) {
                        _likeStates.value = likeStatesMap
                    }
                },
                onError = {
                    likeStatesMap[post.postId] = false
                    completedCount++
                    if (completedCount == totalPosts) {
                        _likeStates.value = likeStatesMap
                    }
                }
            )
        }
    }

    /**
     * Setup real-time listeners for like and comment counts
     */
    fun setupRealtimeListeners() {
        val posts = _posts.value ?: return

        // Clear existing listeners
        clearAllListeners()

        posts.forEach { post ->
            // Like count listener
            val likeListener = repository.listenToLikeCount(post.postId) { count ->
                val currentPosts = _posts.value ?: return@listenToLikeCount
                val updatedPosts = currentPosts.map { p ->
                    if (p.postId == post.postId) {
                        p.copy(likeCount = count)
                    } else {
                        p
                    }
                }
                _posts.value = updatedPosts
            }
            likeCountListeners[post.postId] = likeListener

            // Comment count listener
            val commentListener = repository.listenToCommentCount(post.postId) { count ->
                val currentPosts = _posts.value ?: return@listenToCommentCount
                val updatedPosts = currentPosts.map { p ->
                    if (p.postId == post.postId) {
                        p.copy(commentCount = count)
                    } else {
                        p
                    }
                }
                _posts.value = updatedPosts
            }
            commentCountListeners[post.postId] = commentListener
        }
    }

    /**
     * Clear all real-time listeners
     */
    private fun clearAllListeners() {
        likeCountListeners.values.forEach { it.remove() }
        commentCountListeners.values.forEach { it.remove() }
        likeCountListeners.clear()
        commentCountListeners.clear()
    }

    /**
     * Handle errors and provide retry mechanism
     */
    fun handleError(errorMessage: String?) {
        _error.value = errorMessage
    }

    /**
     * Clear error state
     */
    fun clearError() {
        _error.value = null
    }

    override fun onCleared() {
        super.onCleared()
        clearAllListeners()
    }
}