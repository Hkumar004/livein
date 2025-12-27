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
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(context, videoUri)

        // Grab frame at 1 second
        val bitmap = retriever.getFrameAtTime(
            1_000_000,
            MediaMetadataRetriever.OPTION_CLOSEST_SYNC
        ) ?: throw IllegalStateException("Failed to retrieve frame")

        retriever.release()

        val outputFile = File(
            context.cacheDir,
            "thumb_${System.currentTimeMillis()}.jpg"
        )

        FileOutputStream(outputFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
        }

        bitmap.recycle()

        return outputFile
    }
}
