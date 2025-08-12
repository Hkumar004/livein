package com.livein.tenant.home.domain.usecase

import com.livein.tenant.home.data.model.Comment
import com.livein.tenant.home.domain.repository.PostsRepository

class AddCommentUseCase(private val repository: PostsRepository) {
    suspend operator fun invoke(societyId: String, postId: String, comment: Comment): Boolean =
        repository.addComment(societyId, postId, comment)
}
