package com.livein.tenant.bookings.data.model

data class CaptureResponse(
    val id: String,
    val entity: String,
    val amount: Int,
    val currency: String,
    val status: String
    // Add other fields as needed
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("","",0, "","")
}
