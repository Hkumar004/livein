package com.livein.tenant.home.data.repository.impl

import com.google.firebase.Timestamp
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ListenerRegistration
import com.livein.tenant.home.data.model.SocialPost
import com.livein.tenant.home.data.model.Like
import com.livein.tenant.home.data.model.SocialComment

class SocialRepository {

    private val firestore = FirebaseFirestore.getInstance()
    private val pageSize = 10

    fun fetchInitialPosts(
        societyId: String,
        onSuccess: (List<SocialPost>, DocumentSnapshot?) -> Unit,
        onError: (Exception) -> Unit
    ) {
        firestore.collection("posts")
            .whereEqualTo("societyId", societyId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(pageSize.toLong())
            .get()
            .addOnSuccessListener { snapshot ->

                val posts = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(SocialPost::class.java)?.copy(
                        postId = doc.id
                    )
                }

                val lastVisibleDoc = snapshot.documents.lastOrNull()
                onSuccess(posts, lastVisibleDoc)
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }

    fun fetchMorePosts(
        societyId: String,
        lastVisibleDoc: DocumentSnapshot,
        onSuccess: (List<SocialPost>, DocumentSnapshot?) -> Unit,
        onError: (Exception) -> Unit
    ) {
        firestore.collection("posts")
            .whereEqualTo("societyId", societyId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .startAfter(lastVisibleDoc)
            .limit(pageSize.toLong())
            .get()
            .addOnSuccessListener { snapshot ->

                val posts = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(SocialPost::class.java)?.copy(
                        postId = doc.id
                    )
                }

                val newLastVisibleDoc = snapshot.documents.lastOrNull()
                onSuccess(posts, newLastVisibleDoc)
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }

    // Like Functionality

    /**
     * Toggle like on a post (optimistic update)
     * Returns true if liked, false if unliked
     */
    fun toggleLike(
        postId: String,
        userId: String,
        isCurrentlyLiked: Boolean,
        onSuccess: (Boolean) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val likeRef = firestore
            .collection("posts")
            .document(postId)
            .collection("likes")
            .document(userId)

        val postRef = firestore.collection("posts").document(postId)

        if (isCurrentlyLiked) {
            // Unlike: Remove from likes subcollection and decrement count
            likeRef.delete()
                .continueWithTask {
                    postRef.update("likeCount", FieldValue.increment(-1))
                }
                .addOnSuccessListener {
                    onSuccess(false)
                }
                .addOnFailureListener { exception ->
                    onError(exception)
                }
        } else {
            // Like: Add to likes subcollection and increment count
            val like = Like(userId = userId, likedAt = Timestamp.now())
            likeRef.set(like)
                .continueWithTask {
                    postRef.update("likeCount", FieldValue.increment(1))
                }
                .addOnSuccessListener {
                    onSuccess(true)
                }
                .addOnFailureListener { exception ->
                    onError(exception)
                }
        }
    }

    /**
     * Check if user has liked a post
     */
    fun checkIfLiked(
        postId: String,
        userId: String,
        onSuccess: (Boolean) -> Unit,
        onError: (Exception) -> Unit
    ) {
        firestore
            .collection("posts")
            .document(postId)
            .collection("likes")
            .document(userId)
            .get()
            .addOnSuccessListener { snapshot ->
                onSuccess(snapshot.exists())
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }

    /**
     * Get all likes for a post (for post detail view)
     */
    fun getLikes(
        postId: String,
        onSuccess: (List<Like>) -> Unit,
        onError: (Exception) -> Unit
    ) {
        firestore
            .collection("posts")
            .document(postId)
            .collection("likes")
            .orderBy("likedAt", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { snapshot ->
                val likes = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(Like::class.java)
                }
                onSuccess(likes)
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }

    /**
     * Real-time listener for like count changes
     */
    fun listenToLikeCount(
        postId: String,
        onUpdate: (Int) -> Unit
    ): ListenerRegistration {
        return firestore
            .collection("posts")
            .document(postId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val likeCount = snapshot?.getLong("likeCount")?.toInt() ?: 0
                onUpdate(likeCount)
            }
    }

    // Comment Functionality

    /**
     * Add a comment to a post
     */
    fun addComment(
        postId: String,
        comment: SocialComment,
        onSuccess: (String) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val commentRef = firestore
            .collection("posts")
            .document(postId)
            .collection("comments")
            .document()

        val postRef = firestore.collection("posts").document(postId)

        val commentWithId = comment.copy(
            commentId = commentRef.id,
            createdAt = Timestamp.now()
        )

        commentRef.set(commentWithId)
            .continueWithTask {
                postRef.update("commentCount", FieldValue.increment(1))
            }
            .addOnSuccessListener {
                onSuccess(commentRef.id)
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }

    /**
     * Get comments for a post with pagination
     */
    fun getComments(
        postId: String,
        lastVisibleDoc: DocumentSnapshot? = null,
        onSuccess: (List<SocialComment>, DocumentSnapshot?) -> Unit,
        onError: (Exception) -> Unit
    ) {
        var query = firestore
            .collection("posts")
            .document(postId)
            .collection("comments")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(20)

        if (lastVisibleDoc != null) {
            query = query.startAfter(lastVisibleDoc)
        }

        query.get()
            .addOnSuccessListener { snapshot ->
                val comments = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(SocialComment::class.java)?.copy(
                        commentId = doc.id
                    )
                }
                val newLastVisibleDoc = snapshot.documents.lastOrNull()
                onSuccess(comments, newLastVisibleDoc)
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }

    /**
     * Real-time listener for comments
     */
    fun listenToComments(
        postId: String,
        onUpdate: (List<SocialComment>) -> Unit
    ): ListenerRegistration {
        return firestore
            .collection("posts")
            .document(postId)
            .collection("comments")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val comments = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(SocialComment::class.java)?.copy(
                        commentId = doc.id
                    )
                } ?: emptyList()
                onUpdate(comments)
            }
    }

    /**
     * Real-time listener for comment count changes
     */
    fun listenToCommentCount(
        postId: String,
        onUpdate: (Int) -> Unit
    ): ListenerRegistration {
        return firestore
            .collection("posts")
            .document(postId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val commentCount = snapshot?.getLong("commentCount")?.toInt() ?: 0
                onUpdate(commentCount)
            }
    }

    /**
     * Get a single post by ID (for post detail view)
     */
    fun getPostById(
        postId: String,
        onSuccess: (SocialPost?) -> Unit,
        onError: (Exception) -> Unit
    ) {
        firestore
            .collection("posts")
            .document(postId)
            .get()
            .addOnSuccessListener { snapshot ->
                val post = snapshot.toObject(SocialPost::class.java)?.copy(
                    postId = snapshot.id
                )
                onSuccess(post)
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }

    // Profile and Post Management

    /**
     * Fetch posts created by a specific user
     * Note: We fetch all posts and sort in memory to avoid requiring a composite index
     */
    fun fetchUserPosts(
        authorId: String,
        lastVisibleDoc: DocumentSnapshot?,
        onSuccess: (List<SocialPost>, DocumentSnapshot?) -> Unit,
        onError: (Exception) -> Unit
    ) {
        // Fetch posts without orderBy to avoid index requirement, then sort in memory
        firestore.collection("posts")
            .whereEqualTo("authorId", authorId)
            .get()
            .addOnSuccessListener { snapshot ->
                val allPosts = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(SocialPost::class.java)?.copy(
                        postId = doc.id
                    )
                }
                
                // Sort by createdAt descending in memory
                val sortedPosts = allPosts.sortedByDescending { post ->
                    post.createdAt?.seconds ?: 0L
                }
                
                // Handle pagination manually
                val startIndex = if (lastVisibleDoc != null) {
                    // Find the index of the last visible document
                    val lastPostId = lastVisibleDoc.id
                    sortedPosts.indexOfFirst { it.postId == lastPostId } + 1
                } else {
                    0
                }
                
                val paginatedPosts = sortedPosts.drop(startIndex).take(10)
                val newLastVisibleDoc = if (paginatedPosts.isNotEmpty() && startIndex + paginatedPosts.size < sortedPosts.size) {
                    // Create a dummy document snapshot for pagination
                    // We'll use the last post's ID to track pagination
                    snapshot.documents.find { it.id == paginatedPosts.last().postId }
                } else {
                    null
                }
                
                onSuccess(paginatedPosts, newLastVisibleDoc)
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }

    /**
     * Update post caption
     */
    fun updatePostCaption(
        postId: String,
        newCaption: String,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        // Extract hashtags from new caption
        val hashtags = Regex("#(\\w+)")
            .findAll(newCaption)
            .map { it.value.lowercase() }
            .distinct()
            .toList()

        firestore.collection("posts")
            .document(postId)
            .update(
                mapOf(
                    "caption" to newCaption,
                    "hashtags" to hashtags
                )
            )
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }

    /**
     * Delete a post and all its associated data
     * This includes:
     * - Post document
     * - All likes subcollection
     * - All comments subcollection
     * Note: Storage files should be deleted separately using StorageHelper
     */
    fun deletePost(
        postId: String,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val postRef = firestore.collection("posts").document(postId)

        // First, delete all likes
        postRef.collection("likes")
            .get()
            .addOnSuccessListener { likesSnapshot ->
                val deleteLikesTasks = likesSnapshot.documents.map { it.reference.delete() }
                
                // Then, delete all comments
                postRef.collection("comments")
                    .get()
                    .addOnSuccessListener { commentsSnapshot ->
                        val deleteCommentsTasks = commentsSnapshot.documents.map { it.reference.delete() }
                        
                        // Wait for all likes and comments to be deleted, then delete the post
                        com.google.android.gms.tasks.Tasks.whenAll(deleteLikesTasks + deleteCommentsTasks)
                            .continueWithTask {
                                postRef.delete()
                            }
                            .addOnSuccessListener {
                                onSuccess()
                            }
                            .addOnFailureListener { exception ->
                                onError(exception)
                            }
                    }
                    .addOnFailureListener { exception ->
                        onError(exception)
                    }
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }

    // Profile Management

    /**
     * Update profile photo URL in Realtime Database
     */
    fun updateProfilePhoto(
        userId: String,
        photoUrl: String,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        FirebaseDatabase.getInstance()
            .getReference("users")
            .child(userId)
            .child("profilePhoto")
            .setValue(photoUrl)
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }

    /**
     * Update user name in Realtime Database
     */
    fun updateUserName(
        userId: String,
        newName: String,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        FirebaseDatabase.getInstance()
            .getReference("users")
            .child(userId)
            .child("name")
            .setValue(newName)
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }

    /**
     * Update user bio in Realtime Database
     */
    fun updateBio(
        userId: String,
        newBio: String,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        FirebaseDatabase.getInstance()
            .getReference("users")
            .child(userId)
            .child("bio")
            .setValue(newBio)
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }
}
