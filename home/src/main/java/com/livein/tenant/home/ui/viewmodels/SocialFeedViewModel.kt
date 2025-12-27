package com.livein.tenant.home.ui.viewmodels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.livein.tenant.home.data.model.SocialPost
import com.livein.tenant.home.data.repository.impl.SocialRepository

class SocialFeedViewModel(
    private val repository: SocialRepository = SocialRepository()
) : ViewModel() {
    private val auth = FirebaseAuth.getInstance()
    private var societyId: String? = null
    private var lastVisibleDoc: DocumentSnapshot? = null
    private var isLastPage = false
    private var isLoading = false

    private val _posts = MutableLiveData<List<SocialPost>>(emptyList())
    val posts: LiveData<List<SocialPost>> = _posts

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _empty = MutableLiveData(false)
    val empty: LiveData<Boolean> = _empty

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
            },
            onError = {
                isLoading = false
                _loading.value = false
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
                }

                lastVisibleDoc = newLastDoc
                isLastPage = newLastDoc == null
            },
            onError = {
                isLoading = false
            }
        )
    }

    fun refresh() {
        isLastPage = false
        lastVisibleDoc = null
        _posts.value = emptyList()
        loadInitialFeed()
    }
}