package com.livein.tenant.bookings.data.model

data class FacilityAd(
    val adId: String = "",
    val ctaLink: String = "",
    val title: String = "",
    val description: String = "",
    val images: List<String> = emptyList()
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("", "", "", "", emptyList())
}
