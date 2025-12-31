package com.livein.tenant.core.utils

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object VideoThumbnailGenerator {

    fun generate(
        context: Context,
        videoUri: Uri
    ): File {
        var retriever: MediaMetadataRetriever? = null
        try {
            retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, videoUri)

            // Try to grab frame at 1 second, if fails try at 0
            var bitmap = retriever.getFrameAtTime(
                1_000_000,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            )
            
            if (bitmap == null) {
                // Try at start of video
                bitmap = retriever.getFrameAtTime(
                    0,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
            }
            
            if (bitmap == null) {
                throw IllegalStateException("Failed to retrieve frame from video")
            }

            val outputFile = File(
                context.cacheDir,
                "thumb_${System.currentTimeMillis()}.jpg"
            )

            FileOutputStream(outputFile).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)) {
                    throw IllegalStateException("Failed to compress thumbnail")
                }
            }

            bitmap.recycle()
            return outputFile
        } catch (e: Exception) {
            throw Exception("Failed to generate video thumbnail: ${e.message}", e)
        } finally {
            retriever?.release()
        }
    }
}
