package com.livein.tenant.home.data.model

data class ExpenseItem(
    val type: String = "",
    val beneficiary: String = "",
    val date: String = "",
    val amount: String = ""
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("","","", "")
}
