package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Helper to compress a picked gallery avatar/logo into a small Firestore-safe JPEG data URI
 * (<= ~35KB) and decode data URIs back into Bitmaps for display in Account & Edit Profile.
 */
object ProfileAvatarHelper {
    private const val MAX_DIM_PX = 224
    private const val MAX_DATA_URI_LEN = 48_000

    fun compressImageToDataUri(context: Context, uri: Uri): String? = runCatching {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return null
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
        val maxSide = max(decoded.width, decoded.height).coerceAtLeast(1)
        val scale = if (maxSide > MAX_DIM_PX) MAX_DIM_PX.toFloat() / maxSide.toFloat() else 1f
        val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        var quality = 78
        var dataUri = ""
        while (quality >= 40) {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            dataUri = "data:image/jpeg;base64,$b64"
            if (dataUri.length <= MAX_DATA_URI_LEN) break
            quality -= 12
        }
        scaled.recycle()
        dataUri.takeIf { it.length <= MAX_DATA_URI_LEN }
    }.getOrNull()

    fun decodeDataUriBitmap(dataUri: String): Bitmap? {
        if (!dataUri.startsWith("data:image/")) return null
        val commaIdx = dataUri.indexOf(',')
        if (commaIdx <= 0 || commaIdx >= dataUri.lastIndex) return null
        return runCatching {
            val bytes = Base64.decode(dataUri.substring(commaIdx + 1), Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
}
