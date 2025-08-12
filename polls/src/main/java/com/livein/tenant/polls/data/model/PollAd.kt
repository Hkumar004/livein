package com.livein.tenant.polls.data.model

data class PollAd(
    val adId: String = "",
    val ctaLink: String = "",
    val title: String = "",
    val description: String = "",
    val imageUrl: String = ""
) {
    constructor() : this("", "", "", "", "")
}
