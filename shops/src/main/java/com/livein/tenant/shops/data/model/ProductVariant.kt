package com.livein.tenant.shops.data.model

import com.google.firebase.database.PropertyName

data class ProductVariant(
    @get:PropertyName("variantId")
    @set:PropertyName("variantId")
    var variantId: String = "",
    
    @get:PropertyName("productId")
    @set:PropertyName("productId")
    var productId: String = "", // Foreign key to Product.productId
    
    @get:PropertyName("shopId")
    @set:PropertyName("shopId")
    var shopId: String = "", // Foreign key to Shop.shopId
    
    @get:PropertyName("name")
    @set:PropertyName("name")
    var name: String = "", // Variant name (e.g., "100g", "Mini Pack", "Size: M / Color: Red")
    
    @get:PropertyName("price")
    @set:PropertyName("price")
    var price: Double = 0.0, // Price for this specific variant
    
    @get:PropertyName("stock")
    @set:PropertyName("stock")
    var stock: Int = 0, // Stock quantity for this variant
    
    @get:PropertyName("isAvailable")
    @set:PropertyName("isAvailable")
    var isAvailable: Boolean = true // Availability status - can be toggled by shop owner
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("", "", "", "", 0.0, 0, true)
}

