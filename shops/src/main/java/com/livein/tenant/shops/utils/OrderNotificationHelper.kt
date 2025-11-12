package com.livein.tenant.shops.utils

import android.util.Log
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.shops.data.model.Order
import com.livein.tenant.shops.data.model.Shop
import kotlinx.coroutines.tasks.await

/**
 * Helper class to send FCM notifications for order events.
 * 
 * This class writes notification requests to Firebase Realtime Database,
 * which can be processed by Cloud Functions to send actual FCM messages.
 * 
 * Alternatively, if you have a backend service, you can modify this to
 * send HTTP requests directly to your notification endpoint.
 */
object OrderNotificationHelper {
    private const val TAG = "OrderNotificationHelper"
    private val dbRef = FirebaseDatabase.getInstance().reference
    private val notificationQueueRef = dbRef.child("notification_queue")
    private val userTokensRef = dbRef.child("user_tokens")

    /**
     * Send notification to shop owner when a new order is placed
     */
    suspend fun notifyShopOwnerNewOrder(order: Order, shop: Shop) {
        try {
            val shopOwnerId = shop.ownerUserId
            if (shopOwnerId.isEmpty()) {
                Log.w(TAG, "Shop owner ID is empty, cannot send notification")
                return
            }

            // Get shop owner's FCM token
            val token = getFCMTokenForUser(shopOwnerId, shop.societyId)
            if (token == null) {
                Log.w(TAG, "No FCM token found for shop owner: $shopOwnerId")
                // Still queue the notification in case token is available later
            }

            // Create notification data
            val notificationData = mapOf(
                "type" to "new_order",
                "recipientUserId" to shopOwnerId,
                "recipientSocietyId" to shop.societyId,
                "title" to "New Order Received! 🛒",
                "body" to "You have a new order from ${order.customerName} for ₹${String.format("%.2f", order.totalPrice)}",
                "data" to mapOf(
                    "orderId" to order.orderId,
                    "shopId" to order.shopId,
                    "shopName" to shop.shopName,
                    "customerName" to order.customerName,
                    "totalPrice" to order.totalPrice,
                    "orderStatus" to order.orderStatus,
                    "timestamp" to order.timestamp,
                    "screen" to "shop_orders" // Navigate to shop orders page
                ),
                "fcmToken" to (token ?: ""),
                "timestamp" to System.currentTimeMillis()
            )

            // Write to notification queue (for Cloud Functions processing)
            val notificationId = notificationQueueRef.push().key
            if (notificationId != null) {
                notificationQueueRef.child(notificationId).setValue(notificationData).await()
                Log.d(TAG, "✅ Notification queued successfully for shop owner: $shopOwnerId")
                Log.d(TAG, "   Notification ID: $notificationId")
                Log.d(TAG, "   Order ID: ${order.orderId}, Shop ID: ${order.shopId}")
                Log.d(TAG, "   Token available: ${token != null}")
            } else {
                Log.e(TAG, "❌ Failed to generate notification ID for shop owner: $shopOwnerId")
            }

            // If token is available, also try to send directly via topic (fallback)
            if (token != null && shop.societyId.isNotEmpty()) {
                // Subscribe shop owner to a topic for their shop
                val shopTopic = "shop_${order.shopId}"
                // Note: Topic subscription should be done when shop is created
                // For now, we'll rely on the notification queue
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error sending notification to shop owner", e)
        }
    }

    /**
     * Send notification to customer when their order is completed
     */
    suspend fun notifyCustomerOrderCompleted(order: Order) {
        try {
            val customerId = order.customerUserId
            if (customerId.isEmpty()) {
                Log.w(TAG, "Customer ID is empty, cannot send notification")
                return
            }

            // Get customer's FCM token
            val token = getFCMTokenForUser(customerId, order.customerSocietyId)
            if (token == null) {
                Log.w(TAG, "No FCM token found for customer: $customerId")
                // Still queue the notification in case token is available later
            }

            // Create notification data
            val notificationData = mapOf(
                "type" to "order_completed",
                "recipientUserId" to customerId,
                "recipientSocietyId" to order.customerSocietyId,
                "title" to "Order Completed! ✅",
                "body" to "Your order from ${order.shopName} has been completed. Total: ₹${String.format("%.2f", order.totalPrice)}",
                "data" to mapOf(
                    "orderId" to order.orderId,
                    "shopId" to order.shopId,
                    "shopName" to order.shopName,
                    "totalPrice" to order.totalPrice,
                    "orderStatus" to order.orderStatus,
                    "timestamp" to order.timestamp,
                    "screen" to "customer_orders" // Navigate to customer orders page
                ),
                "fcmToken" to (token ?: ""),
                "timestamp" to System.currentTimeMillis()
            )

            // Write to notification queue (for Cloud Functions processing)
            val notificationId = notificationQueueRef.push().key
            if (notificationId != null) {
                notificationQueueRef.child(notificationId).setValue(notificationData).await()
                Log.d(TAG, "✅ Notification queued successfully for customer: $customerId")
                Log.d(TAG, "   Notification ID: $notificationId")
                Log.d(TAG, "   Order ID: ${order.orderId}, Status: ${order.orderStatus}")
                Log.d(TAG, "   Token available: ${token != null}")
            } else {
                Log.e(TAG, "❌ Failed to generate notification ID for customer: $customerId")
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error sending notification to customer", e)
        }
    }

    /**
     * Get FCM token for a user from Firebase
     * Tokens are stored at: user_tokens/{societyId}/{userId}
     */
    private suspend fun getFCMTokenForUser(userId: String, societyId: String): String? {
        return try {
            if (societyId.isEmpty()) {
                Log.w(TAG, "Society ID is empty, cannot fetch token")
                return null
            }

            val tokenSnapshot = userTokensRef.child(societyId).child(userId).get().await()
            tokenSnapshot.getValue(String::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching FCM token for user: $userId", e)
            null
        }
    }

    /**
     * Send notification when order is cancelled
     */
    suspend fun notifyCustomerOrderCancelled(order: Order) {
        try {
            val customerId = order.customerUserId
            if (customerId.isEmpty()) {
                Log.w(TAG, "Customer ID is empty, cannot send notification")
                return
            }

            val token = getFCMTokenForUser(customerId, order.customerSocietyId)

            val notificationData = mapOf(
                "type" to "order_cancelled",
                "recipientUserId" to customerId,
                "recipientSocietyId" to order.customerSocietyId,
                "title" to "Order Cancelled ❌",
                "body" to "Your order from ${order.shopName} has been cancelled.",
                "data" to mapOf(
                    "orderId" to order.orderId,
                    "shopId" to order.shopId,
                    "shopName" to order.shopName,
                    "orderStatus" to order.orderStatus,
                    "timestamp" to order.timestamp,
                    "screen" to "customer_orders"
                ),
                "fcmToken" to (token ?: ""),
                "timestamp" to System.currentTimeMillis()
            )

            val notificationId = notificationQueueRef.push().key
            if (notificationId != null) {
                notificationQueueRef.child(notificationId).setValue(notificationData).await()
                Log.d(TAG, "✅ Cancellation notification queued successfully for customer: $customerId")
                Log.d(TAG, "   Notification ID: $notificationId")
                Log.d(TAG, "   Order ID: ${order.orderId}")
                Log.d(TAG, "   Token available: ${token != null}")
            } else {
                Log.e(TAG, "❌ Failed to generate notification ID for cancellation: $customerId")
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error sending cancellation notification", e)
        }
    }
}

