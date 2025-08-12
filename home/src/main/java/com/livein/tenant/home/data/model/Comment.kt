package com.livein.tenant.home.data.model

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
