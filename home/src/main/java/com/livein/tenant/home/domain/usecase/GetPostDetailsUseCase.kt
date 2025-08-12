package com.livein.tenant.home.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.Post
import com.livein.tenant.home.domain.repository.PostsRepository
import kotlinx.coroutines.flow.Flow

class GetPostDetailsUseCase(private val repository: PostsRepository) {
    operator fun invoke(societyId: String, postId: String): Flow<Resource<Post>> =
        repository.getPostDetails(societyId, postId)
}
