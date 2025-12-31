package com.livein.tenant.home.data.model

import com.google.firebase.Timestamp

data class Like(
    val userId: String = "",
    val likedAt: Timestamp? = null
) {
    constructor() : this("", null)
}

