package com.livein.tenant.services.data.model

data class TransferRequest(
    val transfers: List<TransferDetail>
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this(emptyList())
}
