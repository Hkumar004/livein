package com.livein.tenant.shops.data.model

data class ProductVariant(
    val variantId: String = "",
    val productId: String = "", // Foreign key to Product.productId
    val shopId: String = "", // Foreign key to Shop.shopId
    val name: String = "", // Variant name (e.g., "100g", "Mini Pack", "Size: M / Color: Red")
    val price: Double = 0.0, // Price for this specific variant
    val stock: Int = 0 // Stock quantity for this variant
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("", "", "", "", 0.0, 0)
}

