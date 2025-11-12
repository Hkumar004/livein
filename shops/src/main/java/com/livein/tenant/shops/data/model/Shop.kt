package com.livein.tenant.shops.data.model

data class Shop(
    val shopId: String = "",
    val ownerUserId: String = "", // Links to FirebaseUser.uid
    val shopName: String = "",
    val shopImage: String = "", // URL from Firebase Storage
    val location: String = "",
    val phoneNumber: String = "", // WhatsApp number for orders
    val status: String = "pending", // "pending", "approved", "rejected"
    val shopType: String = "society_shop", // "society_shop" or "city_shop"
    val societyId: String = "", // Society ID of the user who created the shop
    val catalogType: String = "" // Catalog type from PDF: "Rentals", "Used Cars", "Iron Clothes", "Flowers", "Bakery", "Nuts", "Ladies Fashions", "Male Fashions", "Kids Fashion", "Vegetables", "Travels", "Restaurant Section"
) {
    // Firebase requires a no-argument constructor and default values for fields
    constructor() : this("", "", "", "", "", "", "pending", "society_shop", "", "")
}
