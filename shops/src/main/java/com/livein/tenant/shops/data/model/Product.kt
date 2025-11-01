package com.livein.tenant.shops.data.model

data class Product(
    val productId: String = "",
    val shopId: String = "", // Foreign key to Shop.shopId
    val productName: String = "",
    val productImage: String = "", // URL from Firebase Storage
    val description: String = "",
    val price: Double = 0.0
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("", "", "", "", "", 0.0)
}
