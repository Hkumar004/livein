package com.livein.tenant.bookings.data.model

data class TransferDetail(
    val account: String,
    val amount: Int,
    val currency: String = "INR",
    val notes: Map<String, String>? = null
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("",0,"INR", emptyMap())
}
