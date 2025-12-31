package com.livein.tenant

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.livein.tenant.firebase.messaging.FCMTokenManager
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.ui.main.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NotificationService : FirebaseMessagingService() {
    private val TAG = "NotificationService"
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "🔄 New FCM token received: ${token.substring(0, 30)}...")
        
        // Save the new token to Firebase using FCMTokenManager
        val societyId = SharedPrefManager.getString("societyId")
        val userId = SharedPrefManager.getString("userId")
        
        if (societyId.isNotEmpty() && userId.isNotEmpty()) {
            serviceScope.launch {
                val success = FCMTokenManager.saveToken(token, societyId, userId)
                if (success) {
                    Log.d(TAG, "✅ New token saved successfully")
                } else {
                    Log.e(TAG, "❌ Failed to save new token")
                }
            }
        } else {
            Log.w(TAG, "⚠️ Cannot save token: societyId or userId is empty")
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        Log.d(TAG, "Message received from: ${remoteMessage.from}")

        // Check if message contains notification payload
        remoteMessage.notification?.let { notification ->
            showNotification(
                title = notification.title ?: "New Announcement",
                content = notification.body ?: "Check the latest updates"
            )
        }

        // Check if message contains data payload
        if (remoteMessage.data.isNotEmpty()) {
            val title = remoteMessage.data["title"] ?: "New Notification"
            val description = remoteMessage.data["description"] ?: "You have a new notification"
            val messageSocietyId = remoteMessage.data["societyId"]
            val userSocietyId = SharedPrefManager.getString("societyId")
            
            // Check if this is an order notification
            val notificationType = remoteMessage.data["type"]
            val screen = remoteMessage.data["screen"]
            val orderId = remoteMessage.data["orderId"]
            val shopId = remoteMessage.data["shopId"]
            
            // Check if this is a post notification
            val postId = remoteMessage.data["postId"]
            val authorName = remoteMessage.data["authorName"]
            val postPreview = remoteMessage.data["postPreview"]

            // Only show notification if society IDs match or if societyId is not specified
            if (messageSocietyId == null || messageSocietyId == userSocietyId) {
                // Handle post notifications with expanded layout
                if (notificationType == "new_post" && postId != null) {
                    showPostNotification(
                        title = title,
                        postPreview = postPreview ?: description,
                        postId = postId,
                        authorName = authorName ?: "Someone"
                    )
                }
                // Handle order-specific notifications with navigation
                else if (notificationType != null && screen != null) {
                    showOrderNotification(
                        title = title,
                        content = description,
                        screen = screen,
                        orderId = orderId,
                        shopId = shopId
                    )
                } else {
                    showNotification(title, description)
                }
            }
        }
    }

    private fun showNotification(title: String, content: String) {
        val notificationId = System.currentTimeMillis().toInt()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, "announcements_channel")
            .setSmallIcon(R.drawable.ic_notifications)
            .setContentTitle(title)
            .setContentText(content)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }

    /**
     * Show order-specific notification with proper navigation
     */
    private fun showOrderNotification(
        title: String,
        content: String,
        screen: String?,
        orderId: String?,
        shopId: String?
    ) {
        val notificationId = System.currentTimeMillis().toInt()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            // Add extras for navigation
            putExtra("notification_screen", screen)
            putExtra("notification_orderId", orderId)
            putExtra("notification_shopId", shopId)
        }

        val pendingIntent = PendingIntent.getActivity(
            this, notificationId, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, "announcements_channel")
            .setSmallIcon(R.drawable.ic_notifications)
            .setContentTitle(title)
            .setContentText(content)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }

    /**
     * Show post notification with expanded layout (BigTextStyle) showing post preview
     */
    private fun showPostNotification(
        title: String,
        postPreview: String,
        postId: String,
        authorName: String
    ) {
        val notificationId = postId.hashCode() // Use postId for consistent notification ID
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            // Add postId for navigation
            putExtra("notification_postId", postId)
            putExtra("notification_type", "new_post")
        }

        val pendingIntent = PendingIntent.getActivity(
            this, notificationId, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Create expanded notification with BigTextStyle
        val bigTextStyle = NotificationCompat.BigTextStyle()
            .bigText(postPreview)
            .setBigContentTitle(title)
            .setSummaryText("Tap to view post")

        val notification = NotificationCompat.Builder(this, "announcements_channel")
            .setSmallIcon(R.drawable.ic_notifications)
            .setContentTitle(title)
            .setContentText(postPreview)
            .setStyle(bigTextStyle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }
}
