package com.livein.tenant.services.data.model

data class ServiceRequest(
    val requestId: String = "",
    val contactNo: String = "",
    val details: String = "",
    val flatDetails: String = "",
    val requestType: String = "",
    val requestedOn: String = "",
    val status: String = ""
) {
    constructor() : this("", "", "", "", "", "", "")
}
