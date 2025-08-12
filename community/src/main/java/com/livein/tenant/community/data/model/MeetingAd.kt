package com.livein.tenant.community.data.model

data class MeetingAd(
    val adId: String = "",
    val ctaLink: String = "",
    val title: String = "",
    val description: String = "",
) {
    // Firebase requires a no-argument constructor and the default values for fields
    constructor() : this("", "", "", "")
}
