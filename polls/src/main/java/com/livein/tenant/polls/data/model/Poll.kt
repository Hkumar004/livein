package com.livein.tenant.polls.data.model


data class Poll(
    val id: String = "",
    val title: String = "",
    val userName: String = "",
    val userId: String = "",
    val publishDate: String = "",
    val publishTime: String = "",
    val endDate: String = "",
    val endTime: String = "",
    val options: Map<String, PollOption> = emptyMap()
) {
    constructor() : this("","", "", "", "", "","", "", emptyMap())
}