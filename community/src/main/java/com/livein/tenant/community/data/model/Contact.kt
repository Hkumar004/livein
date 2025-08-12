package com.livein.tenant.community.data.model

data class Contact(
    val designation: String = "",
    val mobile_number: String = "",
    val name: String = ""
)
{
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("","","")
}
