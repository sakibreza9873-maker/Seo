package com.example.core

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object MediaExportUtils {
    private const val TAG = "MediaExportUtils"

    /**
     * Saves a generated thumbnail cleanly to app-private filesDir/thumbnails/ with zero watermark.
     */
    suspend fun saveThumbnailPrivately(
        context: Context,
        bitmap: Bitmap,
        projectId: String,
        asJpg: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "thumbnails").apply { mkdirs() }
        val ext = if (asJpg) "jpg" else "png"
        val file = File(dir, "thumb_${DeviceUtils.sanitizeId(projectId)}_${System.currentTimeMillis()}.$ext")
        FileOutputStream(file).use { out ->
            if (asJpg) {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 96, out)
            } else {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
        file.absolutePath
    }

    fun loadBitmapFromPath(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap at $path", e)
            null
        }
    }

    /**
     * Zero-permission Gallery export via Android MediaStore (Play Policy compliant).
     */
    suspend fun exportThumbnailToGallery(
        context: Context,
        bitmap: Bitmap,
        fileNamePrefix: String,
        asJpg: Boolean = false
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val mimeType = if (asJpg) "image/jpeg" else "image/png"
            val ext = if (asJpg) "jpg" else "png"
            val safeName = "SKRIPZO_${DeviceUtils.sanitizeId(fileNamePrefix)}_${System.currentTimeMillis()}.$ext"

            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SKRIPZO")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Could not create MediaStore entry."))

            resolver.openOutputStream(uri)?.use { out ->
                val format = if (asJpg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
                val quality = if (asJpg) 96 else 100
                bitmap.compress(format, quality, out)
            } ?: return@withContext Result.failure(IllegalStateException("Could not open MediaStore stream."))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success(uri)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export thumbnail to gallery", e)
            Result.failure(e)
        }
    }

    fun shareThumbnailFile(context: Context, filePath: String, shareCaption: String) {
        try {
            val file = File(filePath)
            if (!file.exists()) return
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = if (filePath.endsWith(".jpg")) "image/jpeg" else "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, shareCaption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share SKRIPZO Thumbnail"))
        } catch (e: Exception) {
            Log.e(TAG, "Share failed", e)
        }
    }

    fun shareBackupJsonFile(context: Context, jsonContent: String): Result<String> {
        return try {
            val dir = File(context.filesDir, "backups").apply { mkdirs() }
            val file = File(dir, "skripzo_backup_${System.currentTimeMillis()}.json")
            file.writeText(jsonContent)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "SKRIPZO Projects Backup")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Save or Send SKRIPZO Backup"))
            Result.success(file.name)
        } catch (e: Exception) {
            Log.e(TAG, "Backup export failed", e)
            Result.failure(e)
        }
    }

    /**
     * Saves an archival JSON snapshot into Downloads/SKRIPZO (Android 10+ MediaStore, zero-permission)
     * and opens the native share sheet for immediate export.
     */
    suspend fun exportJsonToDownloadsAndShare(
        context: Context,
        fileName: String,
        jsonContent: String,
        shareTitle: String = "Save or Share SKRIPZO Database Snapshot"
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val safeFileName = if (fileName.endsWith(".json")) fileName else "$fileName.json"

            // 1. Save a copy to Downloads/SKRIPZO on Android 10+ (zero-permission MediaStore, best-effort on OEM quirks)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val resolver = context.contentResolver
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safeFileName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/json")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SKRIPZO")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val downloadUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (downloadUri != null) {
                        resolver.openOutputStream(downloadUri)?.use { out ->
                            out.write(jsonContent.toByteArray(Charsets.UTF_8))
                        }
                        values.clear()
                        values.put(MediaStore.Downloads.IS_PENDING, 0)
                        resolver.update(downloadUri, values, null, null)
                    }
                }.onFailure { err ->
                    Log.w(TAG, "MediaStore Downloads copy skipped, falling back to share sheet", err)
                }
            }

            // 2. Also write private backup copy & invoke native share/save chooser
            val dir = File(context.filesDir, "backups").apply { mkdirs() }
            val file = File(dir, safeFileName)
            file.writeText(jsonContent, Charsets.UTF_8)
            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            withContext(Dispatchers.Main) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_SUBJECT, safeFileName)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(intent, shareTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
            Result.success(safeFileName)
        } catch (e: Exception) {
            Log.e(TAG, "Database snapshot export failed", e)
            Result.failure(e)
        }
    }

    fun decodeUriToBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return null
                val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
                if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        raw,
                        (raw.width * scale).toInt().coerceAtLeast(1),
                        (raw.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    raw
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode URI to Bitmap", e)
            null
        }
    }
}
