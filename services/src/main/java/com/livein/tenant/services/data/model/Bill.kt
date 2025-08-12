package com.livein.tenant.services.data.model

data class Bill(
    val id:String= "",
    val type: String = "",
    val month: String = "",
    val amount: String = "",
    val is_paid: Boolean = false,
    val transaction_id: String = "",
    val transaction_time: String = "",
    val transaction_date: String = ""
) {
    constructor() : this("","", "", "", false, "", "", "")
}
