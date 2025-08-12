package com.livein.tenant

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.livein.tenant.core.utils.SharedPrefManager

class NotificationService : FirebaseMessagingService() {
    private val TAG = "NotificationService"

    override fun onNewToken(token: String) {
        // Save the new token to Firebase
        val societyId = SharedPrefManager.getString("societyId")
        if (societyId.isNotEmpty()) {
            saveTokenToFirebase(token, societyId)
        }
    }

    private fun saveTokenToFirebase(token: String, societyId: String) {
        val userId = SharedPrefManager.getString("userId")
        val tokenRef = FirebaseDatabase.getInstance().getReference("user_tokens")
            .child(societyId)
            .child(userId.ifEmpty { "anonymous_${System.currentTimeMillis()}" })

        tokenRef.setValue(token)
            .addOnSuccessListener {
                Log.d(TAG, "Token saved successfully for society: $societyId")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to save token: ${e.message}")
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

            // Only show notification if society IDs match or if societyId is not specified
            if (messageSocietyId == null || messageSocietyId == userSocietyId) {
                showNotification(title, description)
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
}
