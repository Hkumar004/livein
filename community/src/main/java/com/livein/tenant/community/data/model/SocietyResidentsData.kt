package com.livein.tenant.community.data.model

data class SocietyResidentsData(
    val residents: List<Resident> = emptyList(),
    val blocks: Set<String> = emptySet()
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this(emptyList(), emptySet())
}
