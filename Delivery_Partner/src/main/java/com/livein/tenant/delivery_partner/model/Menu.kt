package com.livein.tenant.delivery_partner.model

import com.google.firebase.database.IgnoreExtraProperties

@IgnoreExtraProperties
data class MenuRoot(
        var menuId: String = "",
        var societyId: String = "",
        var days: Map<String, DayEntry> = emptyMap(),
        var menuInfo: MenuInfo = MenuInfo(),
        var pricing: MenuPricing = MenuPricing()
)

@IgnoreExtraProperties data class DayEntry(var meals: Map<String, MealEntry> = emptyMap())

@IgnoreExtraProperties
data class MealEntry(
        @field:JvmField var isAvailable: Boolean = false,
        var items: List<FoodItem> = emptyList()
)

@IgnoreExtraProperties
data class FoodItem(
        var itemId: String = "",
        var name: String = "",
        var description: String = "",
        var type: String = "",
        var category: String = ""
)

@IgnoreExtraProperties
data class MenuInfo(
        var menuName: String = "",
        var version: String = "",
        @field:JvmField var isActive: Boolean = false,
        var createdBy: String = ""
)

@IgnoreExtraProperties data class MenuPricing(var lunchPrice: Int = 0, var totalDaily: Int = 0)

data class MenuUiItem(val foodItem: FoodItem, val mealType: String)
