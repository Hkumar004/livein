package com.livein.tenant.home.data.model

data class AnnouncementAd(
    val adId: String = "",
    val ctaLink: String = "",
    val title: String = "",
    val description: String = "",
    val date: String = ""
) {
    constructor() : this("", "", "", "", "")
}
