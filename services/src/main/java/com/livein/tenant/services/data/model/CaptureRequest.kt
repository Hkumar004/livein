package com.livein.tenant.services.data.model

data class CaptureRequest(
    val amount: Int,
    val currency: String = "INR"
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this(0,"INR")
}
