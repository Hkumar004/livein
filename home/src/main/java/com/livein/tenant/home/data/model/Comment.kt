package com.livein.tenant.home.data.model

import com.google.firebase.Timestamp

/**
 * Comment model for Firestore social posts
 * Used in posts/{postId}/comments/{commentId} subcollection
 */
data class SocialComment(
    val commentId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userProfilePhoto: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null
) {
    constructor() : this("", "", "", "", "", null)
}

/**
 * Legacy Comment model for Realtime Database posts
 * Kept for backward compatibility
 */
data class Comment(
    val commentId: String = "",
    val commentText: String = "",
    val date: String = "",
    val time: String = "",
    val flatDetails: String = "",
    val name: String = ""
) {
    constructor() : this("", "", "", "", "", "")
}
