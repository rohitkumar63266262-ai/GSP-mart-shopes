package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

object ImageCompressor {
    private const val MAX_DIM = 480
    private const val MAX_BASE64_LENGTH = 220_000

    // Thread-safe LRU cache holding decoded product/category bitmaps so LazyColumn/LazyRow scrolling stays 60fps
    private val bitmapCache = object : LruCache<String, ImageBitmap>(48) {}

    private fun cacheKey(dataUrl: String): String = "${dataUrl.length}_${dataUrl.hashCode()}"

    fun getCachedBitmap(dataUrl: String): ImageBitmap? {
        if (!dataUrl.startsWith("data:image")) return null
        return bitmapCache.get(cacheKey(dataUrl))
    }

    suspend fun decodeDataUrlAsync(dataUrl: String): ImageBitmap? {
        if (!dataUrl.startsWith("data:image")) return null
        val key = cacheKey(dataUrl)
        bitmapCache.get(key)?.let { return it }

        return withContext(Dispatchers.Default) {
            try {
                val commaIdx = dataUrl.indexOf(',')
                if (commaIdx < 0 || commaIdx >= dataUrl.lastIndex) return@withContext null
                val base64Part = dataUrl.substring(commaIdx + 1)
                val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                if (decoded != null) {
                    bitmapCache.put(key, decoded)
                }
                decoded
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun compressUriToDataUrl(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }

                val rawWidth = boundsOpts.outWidth
                val rawHeight = boundsOpts.outHeight
                if (rawWidth <= 0 || rawHeight <= 0) {
                    return@withContext Result.failure(IllegalArgumentException("Unable to read image dimensions"))
                }

                var sampleSize = 1
                while ((rawWidth / sampleSize) > MAX_DIM * 2 || (rawHeight / sampleSize) > MAX_DIM * 2) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext Result.failure(IllegalArgumentException("Unable to decode image"))

                val scale = min(
                    MAX_DIM.toFloat() / max(decoded.width, 1),
                    MAX_DIM.toFloat() / max(decoded.height, 1)
                ).coerceAtMost(1f)

                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                        if (it !== decoded) decoded.recycle()
                    }
                } else {
                    decoded
                }

                var quality = 65
                var encodedDataUrl = ""
                while (quality >= 25) {
                    val baos = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    val base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    val candidate = "data:image/jpeg;base64,$base64"
                    if (candidate.length <= MAX_BASE64_LENGTH) {
                        encodedDataUrl = candidate
                        break
                    }
                    quality -= 15
                }
                scaled.recycle()

                if (encodedDataUrl.isEmpty()) {
                    Result.failure(IllegalStateException("Selected photo is too large even after compression."))
                } else {
                    Result.success(encodedDataUrl)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
