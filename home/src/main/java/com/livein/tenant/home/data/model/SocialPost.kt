package com.livein.tenant.home.data.model

import com.google.firebase.Timestamp

data class SocialPost(
    val postId: String = "",
    val societyId: String = "",
    val authorId: String = "",
    val author: Author = Author(),
    val type: String = "text",
    val caption: String = "",
    val media: List<MediaItem> = emptyList(),
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val hashtags: List<String> = emptyList(),
    val createdAt: Timestamp? = null
)

data class Author(
    val name: String = "",
    val profilePhoto: String = ""
)

data class MediaItem(
    val url: String = "",
    val type: String = "",
    val thumbnailUrl: String = "",
    val width: Int = 0,
    val height: Int = 0
)