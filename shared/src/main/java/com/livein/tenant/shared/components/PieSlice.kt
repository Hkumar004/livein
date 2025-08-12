package com.livein.tenant.shared.components

import android.graphics.Color

data class PieSlice(
    val label: String,
    val amount: String,
    val color: Int = Color.WHITE
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("","",Color.WHITE)
}
