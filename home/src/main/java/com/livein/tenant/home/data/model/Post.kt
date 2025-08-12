package com.livein.tenant.home.data.model

data class Post(
    val postId: String = "",
    val name: String = "",
    val date: String = "",
    val time: String = "",
    val description: String = "",
    val flatDetails: String = "",
    val imageUrl: String = "",
    val userId: String = "",
    val comments: Map<String, Comment> = emptyMap()
) {
    constructor() : this("", "", "", "","","","","", emptyMap())
}
