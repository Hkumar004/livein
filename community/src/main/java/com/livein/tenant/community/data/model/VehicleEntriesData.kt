package com.livein.tenant.community.data.model

data class VehicleEntriesData(
    val entries: List<VehicleEntry> = emptyList(),
    val totalEntries: Int = 0,
    val parkedCount: Int = 0,
    val exitedCount: Int = 0
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this(emptyList(),0,0,0)
}
