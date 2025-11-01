package com.livein.tenant.shops.data.model

import com.google.firebase.database.PropertyName

data class Order(
    val orderId: String = "",
    val shopId: String = "",       // Shop being ordered from
    val shopName: String = "",     // Shop name for easy reference
    val customerUserId: String = "", // User who placed the order
    // Enhanced user details
    val customerName: String = "",
    val customerContact: String = "",
    val customerEmail: String = "",
    val customerSocietyId: String = "",
    val customerSocietyName: String = "",
    val customerFlatDetails: String = "",
    // Order items and pricing
    val items: List<CartItem> = emptyList(),
    val totalPrice: Double = 0.0,
    // Order status and timing
    val orderStatus: String = "placed", // "placed", "completed", "cancelled"
    val timestamp: Long = 0L,
    // Pre-order support
    // Note: Firebase stores this as "preOrder" (without "is" prefix) in the database
    // Using PropertyName to map isPreOrder <-> preOrder for Firebase serialization
    @get:PropertyName("preOrder") @set:PropertyName("preOrder")
    var isPreOrder: Boolean = false,
    val preOrderDate: Long = 0L,      // Scheduled date (timestamp)
    val preOrderTime: String = "",    // Scheduled time (e.g., "14:30" or "Afternoon")
    val preOrderNote: String = ""      // Additional notes for pre-order
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this(
        "", "", "", "", "", "", "", "", "", "", 
        emptyList(), 0.0, "placed", 0L, 
        false, 0L, "", ""
    )
}
