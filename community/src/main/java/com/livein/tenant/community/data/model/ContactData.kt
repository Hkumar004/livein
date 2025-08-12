package com.livein.tenant.community.data.model

data class ContactData(
    val categories: Map<String, ContactCategory> = emptyMap(),
    val categoryKeys: List<String> = emptyList()
)
