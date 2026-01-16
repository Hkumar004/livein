package com.livein.tenant.core.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileOutputStream

/**
 * Generates high-quality thumbnails from video files.
 * Designed for background service execution with proper resource management.
 */
object VideoThumbnailGenerator {

    private const val TAG = "VideoThumbnailGenerator"
    private const val THUMBNAIL_QUALITY = 85 // JPEG quality 0-100
    private const val MAX_THUMBNAIL_SIZE = 1024 // Max dimension for thumbnail

    /**
     * Generate a thumbnail from video at the specified time.
     *
     * @param context Android context
     * @param videoUri Video file URI
     * @param timeUs Time in microseconds (default: 1 second)
     * @param maxDimension Maximum width/height (maintains aspect ratio)
     * @return File containing the thumbnail JPEG
     * @throws Exception if thumbnail generation fails
     */
    fun generate(
        context: Context,
        videoUri: Uri,
        timeUs: Long = 1_000_000L, // 1 second
        maxDimension: Int = MAX_THUMBNAIL_SIZE
    ): File {
        var retriever: MediaMetadataRetriever? = null

        try {
            retriever = MediaMetadataRetriever().apply {
                setDataSource(context, videoUri)
            }

            // Try to get frame at specified time, fallback to start if needed
            var bitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)

            if (bitmap == null) {
                Log.w(TAG, "Could not get frame at ${timeUs}us, trying at start")
                bitmap = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }

            if (bitmap == null) {
                throw IllegalStateException("Failed to extract any frame from video")
            }

            // Scale bitmap if needed
            val scaledBitmap = scaleBitmap(bitmap, maxDimension)
            if (scaledBitmap !== bitmap) {
                bitmap.recycle()
            }

            // Create output file
            val outputFile = File(context.cacheDir, "thumb_${System.currentTimeMillis()}.jpg")

            // Compress and save
            FileOutputStream(outputFile).use { out ->
                val success = scaledBitmap.compress(Bitmap.CompressFormat.JPEG, THUMBNAIL_QUALITY, out)
                if (!success) {
                    throw IllegalStateException("Failed to compress thumbnail bitmap")
                }
                out.flush()
            }

            scaledBitmap.recycle()

            Log.d(TAG, "Thumbnail generated successfully: ${outputFile.absolutePath}")
            return outputFile

        } catch (e: Exception) {
            Log.e(TAG, "Thumbnail generation failed", e)
            throw Exception("Failed to generate video thumbnail: ${e.message}", e)
        } finally {
            retriever?.release()
        }
    }

    /**
     * Generate multiple thumbnails from different time points in the video.
     *
     * @param context Android context
     * @param videoUri Video file URI
     * @param timePoints Array of time points in microseconds
     * @param maxDimension Maximum dimension for thumbnails
     * @return List of thumbnail files
     */
    fun generateMultiple(
        context: Context,
        videoUri: Uri,
        timePoints: LongArray = longArrayOf(1_000_000L, 5_000_000L), // 1s and 5s
        maxDimension: Int = MAX_THUMBNAIL_SIZE
    ): List<File> {
        return timePoints.toList().mapNotNull { timeUs ->
            try {
                generate(context, videoUri, timeUs, maxDimension)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to generate thumbnail at ${timeUs}us", e)
                null
            }
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height

        if (width <= maxDimension && height <= maxDimension) {
            return bitmap // No scaling needed
        }

        val scaleFactor = maxDimension.toFloat() / maxOf(width, height)
        val newWidth = (width * scaleFactor).toInt()
        val newHeight = (height * scaleFactor).toInt()

        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }
}
