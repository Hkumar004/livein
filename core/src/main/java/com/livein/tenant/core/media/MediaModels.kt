@file:OptIn(kotlinx.parcelize.Parcelize::class)

package com.livein.tenant.core.media

import android.net.Uri
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Models for media upload operations
 */
@Parcelize
data class VideoUploadRequest(
    val societyId: String,
    val authorId: String,
    val authorName: String,
    val caption: String,
    val videoUri: Uri,
    val requestId: String = java.util.UUID.randomUUID().toString()
) : Parcelable

@Parcelize
data class MediaItem(
    val url: String,
    val type: String, // "video" or "image"
    val thumbnailUrl: String? = null,
    val width: Int = 0,
    val height: Int = 0
) : Parcelable

enum class UploadStatus {
    IDLE,
    COMPRESSING,
    THUMBNAIL_GENERATING,
    UPLOADING_VIDEO,
    UPLOADING_THUMBNAIL,
    CREATING_POST,
    COMPLETED,
    FAILED
}

data class UploadProgress(
    val status: UploadStatus,
    val progress: Int, // 0-100
    val operation: String,
    val errorMessage: String? = null
)
