package com.livein.tenant.community.data.model

data class EventAd(
    val adId: String = "",
    val ctaLink: String = "",
    val title: String = "",
    val description: String = "",
    val imageUrl: String = "",
    val tags: List<String> = emptyList()
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("", "", "", "", "", emptyList())
}
