package com.livein.tenant.shops.data.model

data class CartItem(
    val productId: String = "",
    val shopId: String = "", // Added shopId for better cart management
    val productName: String = "",
    val price: Double = 0.0,
    val quantity: Int = 1
)
