package com.livein.tenant.home.data.model

data class CollectionItem(
    val type: String = "",
    val from: String = "",
    val date: String = "",
    val amount: String = ""
) {
    constructor() : this("", "", "", "")
}