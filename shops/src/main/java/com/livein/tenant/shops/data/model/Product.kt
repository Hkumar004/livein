package com.livein.tenant.shops.data.model

data class Product(
    val productId: String = "",
    val shopId: String = "", // Foreign key to Shop.shopId
    val productName: String = "",
    val productImage: String = "", // URL from Firebase Storage
    val description: String = "",
    val productModel: String = "", // Business model: "E_COMMERCE", "SERVICE", or "CLASSIFIED"
    val category: String = "" // Optional category tag (e.g., "Rice", "Dosas", "Pizza")
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("", "", "", "", "", "", "")
}
