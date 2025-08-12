package com.livein.tenant.community.data.model

data class Meeting(
    val id: String = "",
    val title: String = "",
    val location: String = "",
    val date: String = "",
    val time: String = "",
    val attendees: Map<String, String> = emptyMap() // List of user UIDs
) {
    // Firebase requires a no-argument constructor and the default values for fields
    constructor() : this("", "", "", "", "", emptyMap())
}
