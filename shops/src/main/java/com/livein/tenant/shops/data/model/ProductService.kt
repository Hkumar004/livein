package com.livein.tenant.shops.data.model

data class ProductService(
    val serviceId: String = "",
    val shopId: String = "", // Foreign key to Shop.shopId
    val itemName: String = "", // Service item name (e.g., "Shirt", "Pant")
    val price: Double = 0.0 // Price per item (e.g., 10 for Shirt, 15 for Pant)
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("", "", "", 0.0)
}

