package com.livein.tenant.home.data.model

data class BillAd(
    val adId: String = "",
    val ctaLink: String = "",
    val title: String = "",
    val description: String = ""
) {
    constructor() : this("", "", "", "")
}

