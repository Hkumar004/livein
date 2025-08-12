package com.livein.tenant.models

data class Visitor(
    val id: String = "",
    val name: String = "",
    val generatedCode: String = "",
    val relation: String = "",
    val status: String = "",
    val visitDate: String = "",
    val visitTime: String = ""
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("","","", "","", "","")
}
