package com.livein.tenant.navigation.coordinators

import com.livein.tenant.core.navigation.Destination

/**
 * NotificationNavigator parses intent extras and maps them to existing
 * destinations. It does NOT perform navigation; MainActivity remains the
 * executor to preserve behavior.
 *
 * Behavior preserved:
 * - Extras: notification_screen, notification_shopId
 * - Supported screens: "shop_orders", "customer_orders"
 */
object NotificationNavigator {

    sealed class NotificationAction {
        data class Navigate(val destination: Destination) : NotificationAction()
        object None : NotificationAction()
    }

    fun resolve(
        screen: String?,
        shopId: String?
    ): NotificationAction {
        if (screen == null) return NotificationAction.None
        return when (screen) {
            "shop_orders" -> {
                if (!shopId.isNullOrEmpty()) {
                    NotificationAction.Navigate(Destination.ShopOrders(shopId))
                } else {
                    NotificationAction.None
                }
            }
            "customer_orders" -> {
                NotificationAction.Navigate(Destination.CustomerOrders)
            }
            else -> NotificationAction.None
        }
    }
}


