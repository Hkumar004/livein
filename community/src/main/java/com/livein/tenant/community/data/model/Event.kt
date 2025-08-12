package com.livein.tenant.community.data.model

data class Event(
    val id: String = "",
    val title: String = "",
    val details: String = "",
    val location: String = "",
    val eventTime: String = "",
    val eventDate: String = "",
    val capacity: Int = 0,
    val attendees: Map<String, String> = emptyMap(),
    val tags: List<String> = emptyList(),
    val eventImg: String = "",
    val inquiryMobileNo: String = "",
    val organizerName: String = "",
    val streamLink: String = ""
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("","","", "","","", 0, emptyMap(), emptyList(), "","","","")
}
