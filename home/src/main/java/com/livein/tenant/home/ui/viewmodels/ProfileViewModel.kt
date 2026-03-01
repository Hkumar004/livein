package com.livein.tenant.home.ui.viewmodels

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.DocumentSnapshot
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.home.data.ProfilePhotoHelper
import com.livein.tenant.home.data.StorageHelper
import com.livein.tenant.home.data.model.SocialPost
import com.livein.tenant.home.data.repository.impl.SocialRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ProfileViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: SocialRepository = SocialRepository()
    private val auth = FirebaseAuth.getInstance()
    private val database = FirebaseDatabase.getInstance()
    private var currentUserId: String? = null
    private var lastVisibleDoc: DocumentSnapshot? = null
    private var isLastPage = false
    private var isLoading = false

    private val _posts = MutableLiveData<List<SocialPost>>(emptyList())
    val posts: LiveData<List<SocialPost>> = _posts

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _empty = MutableLiveData(false)
    val empty: LiveData<Boolean> = _empty

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _userName = MutableLiveData<String>("")
    val userName: LiveData<String> = _userName

    private val _profilePhoto = MutableLiveData<String>("")
    val profilePhoto: LiveData<String> = _profilePhoto

    private val _bio = MutableLiveData<String>("")
    val bio: LiveData<String> = _bio

    private val _societyName = MutableLiveData<String>("")
    val societyName: LiveData<String> = _societyName

    private val _flatDetails = MutableLiveData<String>("")
    val flatDetails: LiveData<String> = _flatDetails

    private val _followersCount = MutableLiveData<Int>(0)
    val followersCount: LiveData<Int> = _followersCount

    private val _followingCount = MutableLiveData<Int>(0)
    val followingCount: LiveData<Int> = _followingCount

    private val _uploadingPhoto = MutableLiveData<Boolean>(false)
    val uploadingPhoto: LiveData<Boolean> = _uploadingPhoto

    private val _photoUploadProgress = MutableLiveData<Int>(0)
    val photoUploadProgress: LiveData<Int> = _photoUploadProgress

    private val _deleting = MutableLiveData<Set<String>>(emptySet())
    val deleting: LiveData<Set<String>> = _deleting

    private val _editing = MutableLiveData<Set<String>>(emptySet())
    val editing: LiveData<Set<String>> = _editing

    init {
        loadUserProfile()
    }

    fun loadUserProfile() {
        val uid = auth.currentUser?.uid ?: return
        currentUserId = uid

        // Load from SharedPreferences first (quick)
        _userName.value = SharedPrefManager.getString("userName") ?: ""
        _societyName.value = SharedPrefManager.getString("societyName") ?: ""
        _flatDetails.value = SharedPrefManager.getString("flatDetails") ?: ""

        // Load full profile from Firebase Realtime Database
        val userRef = database.getReference("users").child(uid)
        userRef.addListenerForSingleValueEvent(
                object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        if (snapshot.exists()) {
                            snapshot.child("name").getValue(String::class.java)?.let {
                                _userName.postValue(it)
                            }
                            snapshot.child("profilePhoto").getValue(String::class.java)?.let {
                                _profilePhoto.postValue(it)
                            }
                            snapshot.child("bio").getValue(String::class.java)?.let {
                                _bio.postValue(it)
                            }
                            snapshot.child("societyName").getValue(String::class.java)?.let {
                                _societyName.postValue(it)
                            }
                            val block = snapshot.child("block").getValue(String::class.java) ?: ""
                            val apartmentNo =
                                    snapshot.child("apartment_no").getValue(String::class.java)
                                            ?: ""
                            if (block.isNotEmpty() && apartmentNo.isNotEmpty()) {
                                _flatDetails.postValue("$block - $apartmentNo")
                            }
                        }
                    }

                    override fun onCancelled(error: DatabaseError) {
                        android.util.Log.e(
                                "ProfileViewModel",
                                "Failed to load user profile: ${error.message}"
                        )
                    }
                }
        )
    }

    fun loadUserPosts() {
        val userId: String =
                currentUserId
                        ?: run {
                            val uid = auth.currentUser?.uid
                            if (uid == null) {
                                _error.value = "User not logged in"
                                return
                            }
                            currentUserId = uid
                            loadUserProfile()
                            uid
                        }

        if (isLoading) return

        isLoading = true
        isLastPage = false
        lastVisibleDoc = null
        _loading.value = true

        repository.fetchUserPosts(
                authorId = userId,
                lastVisibleDoc = null,
                onSuccess = { posts, lastDoc ->
                    isLoading = false
                    _loading.value = false

                    lastVisibleDoc = lastDoc
                    isLastPage = lastDoc == null

                    _posts.value = posts
                    _empty.value = posts.isEmpty()
                },
                onError = { exception ->
                    isLoading = false
                    _loading.value = false
                    _error.value = "Failed to load posts: ${exception.message}"
                }
        )
    }

    fun loadMore() {
        val userId = currentUserId ?: return
        if (isLoading || isLastPage || lastVisibleDoc == null) return

        isLoading = true

        repository.fetchUserPosts(
                authorId = userId,
                lastVisibleDoc = lastVisibleDoc,
                onSuccess = { newPosts, newLastDoc ->
                    isLoading = false

                    if (newPosts.isNotEmpty()) {
                        _posts.value = _posts.value.orEmpty() + newPosts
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
        loadUserPosts()
    }

    fun updatePostCaption(postId: String, newCaption: String) {
        val currentPosts = _posts.value ?: return
        val post = currentPosts.find { it.postId == postId } ?: return

        // Mark as editing
        val editingSet = _editing.value?.toMutableSet() ?: mutableSetOf()
        editingSet.add(postId)
        _editing.value = editingSet

        // Optimistic update
        val updatedPosts =
                currentPosts.map { p ->
                    if (p.postId == postId) {
                        p.copy(caption = newCaption)
                    } else {
                        p
                    }
                }
        _posts.value = updatedPosts

        repository.updatePostCaption(
                postId = postId,
                newCaption = newCaption,
                onSuccess = {
                    editingSet.remove(postId)
                    _editing.value = editingSet
                },
                onError = { exception ->
                    // Revert optimistic update
                    _posts.value = currentPosts
                    editingSet.remove(postId)
                    _editing.value = editingSet
                    _error.value = "Failed to update post: ${exception.message}"
                }
        )
    }

    fun deletePost(postId: String, societyId: String) {
        val currentPosts = _posts.value ?: return
        val post = currentPosts.find { it.postId == postId } ?: return

        // Mark as deleting
        val deletingSet = _deleting.value?.toMutableSet() ?: mutableSetOf()
        deletingSet.add(postId)
        _deleting.value = deletingSet

        // Optimistic update - remove from list
        val updatedPosts = currentPosts.filter { it.postId != postId }
        _posts.value = updatedPosts

        viewModelScope.launch {
            try {
                // Delete storage files first
                withContext(Dispatchers.IO) {
                    StorageHelper.deletePostMedia(societyId, postId, post.media)
                }

                // Then delete Firestore data
                repository.deletePost(
                        postId = postId,
                        onSuccess = {
                            deletingSet.remove(postId)
                            _deleting.value = deletingSet
                            if (updatedPosts.isEmpty()) {
                                _empty.value = true
                            }
                        },
                        onError = { exception ->
                            // Revert optimistic update
                            _posts.value = currentPosts
                            deletingSet.remove(postId)
                            _deleting.value = deletingSet
                            _error.value = "Failed to delete post: ${exception.message}"
                        }
                )
            } catch (e: Exception) {
                // Revert optimistic update
                _posts.value = currentPosts
                deletingSet.remove(postId)
                _deleting.value = deletingSet
                _error.value = "Failed to delete post: ${e.message}"
            }
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun updateProfilePhoto(photoUri: Uri) {
        val userId =
                currentUserId
                        ?: run {
                            val uid = auth.currentUser?.uid
                            if (uid == null) {
                                _error.value = "User not logged in"
                                return
                            }
                            currentUserId = uid
                            uid
                        }

        _uploadingPhoto.value = true
        _photoUploadProgress.value = 0

        viewModelScope.launch {
            try {
                val photoUrl =
                        withContext(Dispatchers.IO) {
                            ProfilePhotoHelper.uploadProfilePhoto(
                                    context = getApplication<android.app.Application>(),
                                    photoUri = photoUri,
                                    onProgress = { progress ->
                                        _photoUploadProgress.postValue(progress)
                                    }
                            )
                        }
                _profilePhoto.postValue(photoUrl)
                _uploadingPhoto.postValue(false)
                _photoUploadProgress.postValue(0)
            } catch (e: Exception) {
                _uploadingPhoto.postValue(false)
                _photoUploadProgress.postValue(0)
                _error.postValue("Failed to upload photo: ${e.message}")
            }
        }
    }

    fun removeProfilePhoto() {
        val userId = currentUserId ?: return

        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { ProfilePhotoHelper.removeProfilePhoto() }
                _profilePhoto.postValue("")
            } catch (e: Exception) {
                _error.postValue("Failed to remove photo: ${e.message}")
            }
        }
    }

    fun updateName(newName: String) {
        val userId = currentUserId ?: return
        if (newName.isBlank()) {
            _error.value = "Name cannot be empty"
            return
        }
        if (newName.length > 50) {
            _error.value = "Name cannot exceed 50 characters"
            return
        }

        // Optimistic update
        _userName.value = newName

        repository.updateUserName(
                userId = userId,
                newName = newName,
                onSuccess = {
                    // Update SharedPreferences
                    SharedPrefManager.putString("userName", newName)
                },
                onError = { exception ->
                    // Revert optimistic update
                    loadUserProfile()
                    _error.value = "Failed to update name: ${exception.message}"
                }
        )
    }

    fun updateBio(newBio: String) {
        val userId = currentUserId ?: return
        if (newBio.length > 150) {
            _error.value = "Bio cannot exceed 150 characters"
            return
        }

        // Optimistic update
        _bio.value = newBio

        repository.updateBio(
                userId = userId,
                newBio = newBio,
                onSuccess = {
                    // Success - already updated
                },
                onError = { exception ->
                    // Revert optimistic update
                    loadUserProfile()
                    _error.value = "Failed to update bio: ${exception.message}"
                }
        )
    }
}
