package com.livein.tenant.shops.data.model

data class CartItem(
    val productId: String = "",
    val variantId: String = "", // The actual variant being purchased (for E_COMMERCE) or serviceId (for SERVICE)
    val shopId: String = "", // Added shopId for better cart management
    val productName: String = "", // Parent product name
    val variantName: String = "", // Variant name (e.g., "100g", "Mini Pack", "Shirt")
    val productImage: String = "", // Product image URL for display in cart and orders
    val price: Double = 0.0, // Price of the variant/service
    val quantity: Int = 1,
    val category: String = "" // Product category tag (e.g., "Rice", "Dosas", "Pizza")
)
