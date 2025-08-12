package com.livein.tenant.home.ui.viewmodels

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.domain.usecase.CreatePostUseCase
import com.livein.tenant.home.data.repository.impl.PostRepositoryImpl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class NewPostViewModel : ViewModel() {

    // Instantiate repository and use case internally.
    private val postsRepository = PostRepositoryImpl()
    private val createPostUseCase = CreatePostUseCase(postsRepository)

    private val _createPostResult = MutableStateFlow<Resource<Boolean>>(Resource.Loading)
    val createPostResult: StateFlow<Resource<Boolean>> = _createPostResult

    fun createPost(
        societyId: String,
        userId: String,
        userName: String,
        flatDetails: String,
        description: String,
        imageUri: Uri
    ) {
        viewModelScope.launch {
            createPostUseCase(societyId, userId, userName, flatDetails, description, imageUri)
                .collect { resource ->
                    _createPostResult.value = resource
                }
        }
    }
}
