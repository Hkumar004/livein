package com.livein.tenant.home.data.model

data class Announcement(
    val title: String = "",
    val description: String = "",
    val date: String = ""
) {
    // Firebase requires a no-argument constructor and the default values for fields
    constructor() : this("", "", "")

}
