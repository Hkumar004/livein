package com.livein.tenant.bookings.data.model

data class TransferResponse(
    val id: String,
    val entity: String,
    val amount: Int,
    val currency: String,
    val status: String,
    // Add other response fields as needed
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("","",0, "","")
}