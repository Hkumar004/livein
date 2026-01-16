package com.livein.tenant.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import com.livein.tenant.core.firebase.FirestorePostWriter
import com.livein.tenant.core.firebase.StorageUploader
import com.livein.tenant.core.media.MediaItem
import com.livein.tenant.core.media.VideoUploadRequest
import com.livein.tenant.service.notification.UploadNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground Service that uploads video files directly to Firebase Storage.
 * NO compression, NO GPU processing, NO MediaCodec usage.
 */
class VideoUploadForegroundService : Service() {

    companion object {
        private const val TAG = "VideoUploadService"
        const val ACTION_START_UPLOAD = "com.livein.tenant.START_VIDEO_UPLOAD"
        const val EXTRA_UPLOAD_REQUEST = "upload_request"
        private const val WAKE_LOCK_TAG = "VideoUploadService:WakeLock"
    }

    private lateinit var notificationManager: UploadNotificationManager
    private lateinit var storageUploader: StorageUploader
    private lateinit var firestoreWriter: FirestorePostWriter

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var currentUploadJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Service created")

        // Initialize components
        notificationManager = UploadNotificationManager(this)
        storageUploader = StorageUploader()
        firestoreWriter = FirestorePostWriter()

        // Acquire wake lock to prevent device sleep during upload
        acquireWakeLock()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand: ${intent?.action}")

        when (intent?.action) {
            ACTION_START_UPLOAD -> {
                val request = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_UPLOAD_REQUEST, VideoUploadRequest::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_UPLOAD_REQUEST)
                }

                if (request != null) {
                    startVideoUpload(request)
                } else {
                    Log.e(TAG, "No upload request provided")
                    stopSelf()
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        Log.d(TAG, "Service destroyed")
        releaseWakeLock()
        serviceScope.cancel()
        notificationManager.cancelNotifications()
        super.onDestroy()
    }

    private fun startVideoUpload(request: VideoUploadRequest) {
        if (currentUploadJob?.isActive == true) {
            Log.w(TAG, "Upload already in progress")
            return
        }

        val initialNotification = notificationManager.createForegroundNotification("Preparing upload...")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                UploadNotificationManager.NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(UploadNotificationManager.NOTIFICATION_ID, initialNotification)
        }

        currentUploadJob = serviceScope.launch {
            try {
                performVideoUpload(request)
                notificationManager.showSuccessNotification("Upload completed!")
                stopSelf()
            } catch (e: Exception) {
                Log.e(TAG, "Upload failed", e)
                notificationManager.showErrorNotification("Upload failed: ${e.message}")
                stopSelf()
            }
        }
    }

    private suspend fun performVideoUpload(request: VideoUploadRequest) {
        Log.d(TAG, "Starting upload for ${request.requestId}")

        // Upload video to Storage
        notificationManager.updateNotification("Uploading video...")
        val videoStoragePath = "posts/${request.societyId}/${request.requestId}/video.mp4"
        val videoDownloadUrl = storageUploader.uploadFile(
            fileUri = request.videoUri,
            storagePath = videoStoragePath,
            onProgress = { progress ->
                notificationManager.updateNotification("Uploading video: $progress%")
            }
        )

        // Write post to Firestore
        notificationManager.updateNotification("Finalizing...")
        val mediaItem = MediaItem(
            url = videoDownloadUrl.toString(),
            type = "video"
        )

        firestoreWriter.writePost(request, listOf(mediaItem))
        Log.d(TAG, "Upload completed for ${request.requestId}")
    }


    /**
     * Acquire partial wake lock to prevent device sleep during upload.
     */
    private fun acquireWakeLock() {
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            WAKE_LOCK_TAG
        ).apply {
            acquire(10 * 60 * 1000L) // 10 minutes timeout
        }
        Log.d(TAG, "Wake lock acquired")
    }

    /**
     * Release the wake lock.
     */
    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
                Log.d(TAG, "Wake lock released")
            }
        }
        wakeLock = null
    }

}
