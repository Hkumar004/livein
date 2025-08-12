package com.livein.tenant.community.data.model

data class Resident(
    val apartment_no: String = "",
    val block: String = "",
    val contact_no: String = "",
    val document_url: String = "",
    val email: String = "",
    val name: String = "",
    val request_date: String = "",
    val role: String = "",
    val societyId: String = "",
    val societyName: String = "",
    val status: String = ""
)
{
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("","","", "","","",  "","","","","")
}
