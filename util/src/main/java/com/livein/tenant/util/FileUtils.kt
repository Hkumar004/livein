package com.livein.tenant.util

import android.content.Context
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.channels.FileChannel

/**
 * Utility functions for file operations in background services.
 */
object FileUtils {

    private const val TAG = "FileUtils"

    /**
     * Get available storage space in bytes.
     */
    fun getAvailableStorageBytes(context: Context): Long {
        return try {
            val cacheDir = context.cacheDir
            val stat = android.os.StatFs(cacheDir.path)
            val blockSize = stat.blockSizeLong
            val availableBlocks = stat.availableBlocksLong
            blockSize * availableBlocks
        } catch (e: Exception) {
            Log.w(TAG, "Failed to get available storage", e)
            0L
        }
    }

    /**
     * Check if there's enough storage for a file of given size.
     */
    fun hasEnoughStorage(context: Context, requiredBytes: Long, bufferPercent: Int = 20): Boolean {
        val available = getAvailableStorageBytes(context)
        val requiredWithBuffer = requiredBytes * (100 + bufferPercent) / 100
        return available >= requiredWithBuffer
    }

    /**
     * Get file size safely.
     */
    fun getFileSize(file: File): Long {
        return try {
            if (file.exists()) file.length() else 0L
        } catch (e: Exception) {
            Log.w(TAG, "Failed to get file size: ${file.path}", e)
            0L
        }
    }

    /**
     * Get file size from URI.
     */
    fun getFileSize(context: Context, uri: Uri): Long {
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                pfd.statSize
            } ?: 0L
        } catch (e: Exception) {
            Log.w(TAG, "Failed to get file size from URI: $uri", e)
            0L
        }
    }

    /**
     * Clean up old temp files in cache directory.
     */
    fun cleanupOldTempFiles(context: Context, olderThanMs: Long = 24 * 60 * 60 * 1000) { // 24 hours
        try {
            val cacheDir = context.cacheDir
            val currentTime = System.currentTimeMillis()

            cacheDir.listFiles()?.forEach { file ->
                if (file.name.startsWith("compressed_") ||
                    file.name.startsWith("video_") ||
                    file.name.startsWith("thumb_")) {

                    val fileAge = currentTime - file.lastModified()
                    if (fileAge > olderThanMs) {
                        val deleted = file.delete()
                        Log.d(TAG, "Cleaned up old temp file: ${file.name}, deleted: $deleted")
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to cleanup old temp files", e)
        }
    }

    /**
     * Copy file using efficient channel transfer.
     */
    fun copyFile(source: File, destination: File): Boolean {
        return try {
            FileInputStream(source).channel.use { sourceChannel ->
                FileOutputStream(destination).channel.use { destChannel ->
                    destChannel.transferFrom(sourceChannel, 0, sourceChannel.size())
                }
            }
            Log.d(TAG, "File copied: ${source.path} -> ${destination.path}")
            true
        } catch (e: IOException) {
            Log.e(TAG, "Failed to copy file: ${source.path} -> ${destination.path}", e)
            false
        }
    }

    /**
     * Safely delete a file with logging.
     */
    fun deleteFile(file: File): Boolean {
        return try {
            val deleted = file.delete()
            Log.d(TAG, "File deleted: ${file.path}, success: $deleted")
            deleted
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete file: ${file.path}", e)
            false
        }
    }

    /**
     * Delete multiple files safely.
     */
    fun deleteFiles(vararg files: File): Int {
        var deletedCount = 0
        files.forEach { file ->
            if (deleteFile(file)) deletedCount++
        }
        return deletedCount
    }

    /**
     * Generate a unique temp file name with timestamp.
     */
    fun generateTempFileName(prefix: String, extension: String = ""): String {
        val timestamp = System.currentTimeMillis()
        val random = kotlin.random.Random.nextInt(1000, 9999)
        return "${prefix}_${timestamp}_${random}${if (extension.isNotEmpty()) ".$extension" else ""}"
    }

    /**
     * Create a temp file in cache directory with unique name.
     */
    fun createTempFile(context: Context, prefix: String, extension: String = ""): File {
        val fileName = generateTempFileName(prefix, extension)
        return File(context.cacheDir, fileName)
    }

    /**
     * Validate that a file exists and is readable.
     */
    fun isValidFile(file: File): Boolean {
        return try {
            file.exists() && file.canRead() && file.length() > 0
        } catch (e: Exception) {
            Log.w(TAG, "File validation failed: ${file.path}", e)
            false
        }
    }

    /**
     * Get file extension from filename.
     */
    fun getFileExtension(fileName: String): String {
        val lastDotIndex = fileName.lastIndexOf('.')
        return if (lastDotIndex > 0 && lastDotIndex < fileName.length - 1) {
            fileName.substring(lastDotIndex + 1).lowercase()
        } else {
            ""
        }
    }

    /**
     * Format file size for display.
     */
    fun formatFileSize(bytes: Long): String {
        return when {
            bytes >= 1024 * 1024 * 1024 -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
            bytes >= 1024 * 1024 -> "%.2f MB".format(bytes / (1024.0 * 1024.0))
            bytes >= 1024 -> "%.2f KB".format(bytes / 1024.0)
            else -> "$bytes bytes"
        }
    }
}
