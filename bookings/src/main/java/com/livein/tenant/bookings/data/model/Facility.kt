package com.livein.tenant.bookings.data.model

data class Facility(
    val facilityId: String = "",
    val name: String = "",
    val location: String = "",
    val rate: Int = 0,
    val images: List<String> = emptyList(),
    val lastBookingDate: String = ""
)
{
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("","","", 0, emptyList(),"")
}
