package com.livein.tenant.home.domain.repository

import android.net.Uri
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.Post
import com.livein.tenant.home.data.model.Comment
import kotlinx.coroutines.flow.Flow

interface PostsRepository {
    fun getPosts(societyId: String): Flow<Resource<List<Post>>>
    fun getPostDetails(societyId: String, postId: String): Flow<Resource<Post>>
    suspend fun addComment(societyId: String, postId: String, comment: Comment): Boolean
    suspend fun createPost(
        societyId: String,
        postId: String,
        postData: Map<String, Any>,
        imageUri: Uri
    ): Resource<Boolean>
}
