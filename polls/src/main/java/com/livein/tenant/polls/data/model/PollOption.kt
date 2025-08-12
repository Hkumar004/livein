package com.livein.tenant.polls.data.model

data class PollOption(
    val id: String = "",
    val text: String = "",
    val selected_users: Map<String, String> = emptyMap()
) {
    constructor() : this("","", emptyMap())
}
