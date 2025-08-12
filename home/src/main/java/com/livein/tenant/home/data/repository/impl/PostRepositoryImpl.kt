package com.livein.tenant.home.data.repository.impl

import android.net.Uri
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.storage.FirebaseStorage
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.Post
import com.livein.tenant.home.data.model.Comment
import com.livein.tenant.home.domain.repository.PostsRepository
import com.livein.tenant.firebase.database.FirebaseDatabaseManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Locale

class PostRepositoryImpl : PostsRepository {
    override fun getPosts(societyId: String): Flow<Resource<List<Post>>> = callbackFlow {
        trySend(Resource.Loading)

        val ref = FirebaseDatabase.getInstance().getReference("posts").child(societyId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val postsList = mutableListOf<Post>()
                snapshot.children.forEach { postSnapshot ->
                    val postId = postSnapshot.key ?: return@forEach
                    val post = postSnapshot.getValue(Post::class.java)
                    post?.let { postsList.add(it.copy(postId = postId)) }
                }

                // Sort posts by date and time in descending order (latest first)
                val sortedPosts = postsList.sortedByDescending { post ->
                    val dateFormat = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault())
                    val dateTimeStr = "${post.date.replace("-", "/")} ${post.time}"
                    dateFormat.parse(dateTimeStr)?.time ?: 0
                }

                trySend(Resource.Success(sortedPosts))
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override fun getPostDetails(societyId: String, postId: String): Flow<Resource<Post>> = callbackFlow {
        trySend(Resource.Loading)
        val ref = FirebaseDatabase.getInstance().getReference("posts").child(societyId).child(postId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val post = snapshot.getValue(Post::class.java)
                if (post != null) {
                    trySend(Resource.Success(post.copy(postId = postId)))
                } else {
                    trySend(Resource.Error("Post not found", Exception("Post not found")))
                }
            }
            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun addComment(societyId: String, postId: String, comment: Comment): Boolean {
        val path = "posts/$societyId/$postId/comments"
        val key = FirebaseDatabaseManager.generateKey(path)
        return if (key != null) {
            val commentWithId = comment.copy(commentId = key)
            FirebaseDatabaseManager.writeData("$path/$key", commentWithId)
        } else {
            false
        }
    }

    override suspend fun createPost(
        societyId: String,
        postId: String,
        postData: Map<String, Any>,
        imageUri: Uri
    ): Resource<Boolean> {
        return try {
            // Upload image to Firebase Storage
            val storageRef = FirebaseStorage.getInstance().reference.child("posts/$societyId/$postId.jpg")
            // Upload image and wait for completion
            storageRef.putFile(imageUri).await()
            // Get download URL for the uploaded image
            val imageUrl = storageRef.downloadUrl.await().toString()
            // Append imageUrl to the post data
            val completePostData = postData.toMutableMap().apply {
                put("imageUrl", imageUrl)
            }
            // Store post data in Firebase Realtime Database
            FirebaseDatabase.getInstance().getReference("posts")
                .child(societyId)
                .child(postId)
                .setValue(completePostData)
                .await()
            Resource.Success(true)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Unknown error", e)
        }
    }
}
