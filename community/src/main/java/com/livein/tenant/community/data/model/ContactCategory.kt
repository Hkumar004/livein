package com.livein.tenant.community.data.model

// Data class representing a daily help category (for example, "maid" or "milkman")
data class ContactCategory(
    val category_name: String = "",
    val contacts: Map<String, Contact> = emptyMap()
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("", emptyMap())
}
