package com.livein.tenant.home.data.model


import com.livein.tenant.shared.components.PieSlice

data class CollectionsData(
    val collectionItems: List<CollectionItem>,
    val pieSlices: List<PieSlice>
)  {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this(emptyList(), emptyList())
}

