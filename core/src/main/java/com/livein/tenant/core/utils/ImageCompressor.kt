package com.livein.tenant.core.utils

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

object ImageCompressor {

    private const val MAX_SIZE_KB = 200
    private const val MIN_QUALITY = 40

    /**
     * Compress image on background thread using coroutines
     * @return Uri of compressed image file
     * @throws Exception if compression fails
     */
    suspend fun compress(
        context: Context,
        uri: Uri
    ): Uri = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver

        val bitmap = loadScaledBitmap(resolver, uri)

        val outputFile = File(
            context.cacheDir,
            "img_${System.currentTimeMillis()}.jpg"
        )

        var quality = 90
        do {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)

            outputFile.writeBytes(stream.toByteArray())
            quality -= 5
        } while (
            outputFile.length() > MAX_SIZE_KB * 1024 &&
            quality > MIN_QUALITY
        )

        outputFile.toUri()
    }

    /**
     * Loads a scaled bitmap to avoid OOM
     */
    private fun loadScaledBitmap(
        resolver: ContentResolver,
        uri: Uri
    ): Bitmap {
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }

        resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }

        options.inSampleSize = calculateInSampleSize(
            options,
            reqWidth = 1280,
            reqHeight = 1280
        )

        options.inJustDecodeBounds = false

        return resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: throw IllegalStateException("Failed to decode bitmap")
    }

    private fun calculateInSampleSize(
        options: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        val (height: Int, width: Int) = options.outHeight to options.outWidth
        var inSampleSize = 1

        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2

            while (
                (halfHeight / inSampleSize) >= reqHeight &&
                (halfWidth / inSampleSize) >= reqWidth
            ) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}