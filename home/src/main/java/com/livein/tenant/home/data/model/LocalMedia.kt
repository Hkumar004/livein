package com.livein.tenant.home.data.model

import android.net.Uri

data class LocalMedia(
    val uri: Uri,
    val type: MediaType
)

enum class MediaType {
    IMAGE, VIDEO
}