package com.livein.tenant.home.domain.usecase


import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.domain.repository.PostsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CreatePostUseCase(private val repository: PostsRepository) {
    operator fun invoke(
        societyId: String,
        userId: String,
        userName: String,
        flatDetails: String,
        description: String,
        imageUri: android.net.Uri
    ): Flow<Resource<Boolean>> = flow {
        // Emit loading state
        emit(Resource.Loading)
        // Generate a post id
        val postId = "post_${System.currentTimeMillis()}"
        // Format current date and time
        val currentDate = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
        val currentTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
        // Create post data (without imageUrl yet)
        val postData = mapOf(
            "description" to description,
            "flatDetails" to flatDetails,
            "name" to userName,
            "time" to currentTime,
            "date" to currentDate,
            "userId" to userId
        )
        // Delegate to repository
        val result = repository.createPost(societyId, postId, postData, imageUri)
        emit(result)
    }
}
