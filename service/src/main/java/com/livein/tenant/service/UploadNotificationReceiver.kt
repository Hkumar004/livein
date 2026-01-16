package com.livein.tenant.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.livein.tenant.service.notification.UploadNotificationManager

/**
 * Broadcast receiver for handling upload notification actions.
 */
class UploadNotificationReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "UploadNotificationReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            UploadNotificationManager.ACTION_OPEN_FEED -> {
                Log.d(TAG, "Opening feed from notification")
                // Start MainActivity and navigate to feed
                val mainIntent = Intent().apply {
                    setClassName(context, "com.livein.tenant.ui.main.MainActivity")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("navigate_to_feed", true)
                    // If there's a postId, add it to scroll to the post
                    intent.getStringExtra("postId")?.let { postId ->
                        putExtra("postId", postId)
                    }
                }
                context.startActivity(mainIntent)
            }

        }
    }
}
