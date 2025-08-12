package com.livein.tenant.home.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.Post
import com.livein.tenant.home.data.model.Comment
import com.livein.tenant.home.domain.usecase.GetPostDetailsUseCase
import com.livein.tenant.home.domain.usecase.AddCommentUseCase
import com.livein.tenant.home.data.repository.impl.PostRepositoryImpl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PostDetailsViewModel : ViewModel() {

    // In a real project, you might inject these dependencies via Hilt.
    private val postsRepository = PostRepositoryImpl()
    private val getPostDetailsUseCase = GetPostDetailsUseCase(postsRepository)
    private val addCommentUseCase = AddCommentUseCase(postsRepository)

    private val _postDetails = MutableStateFlow<Resource<Post>>(Resource.Loading)
    val postDetails: StateFlow<Resource<Post>> = _postDetails

    fun fetchPostDetails(societyId: String, postId: String) {
        viewModelScope.launch {
            getPostDetailsUseCase(societyId, postId).collect { resource ->
                _postDetails.value = resource
            }
        }
    }

    fun addComment(societyId: String, postId: String, comment: Comment, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = addCommentUseCase(societyId, postId, comment)
            onResult(result)
        }
    }
}
