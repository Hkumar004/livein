package com.livein.tenant.home.data.model

data class PostAd(
    val adId: String = "",
    val ctaLink: String = "",
    val title: String = "",
    val description: String = "",
    val imageUrl: String = ""
) {
    constructor() : this("", "", "", "","")
}
