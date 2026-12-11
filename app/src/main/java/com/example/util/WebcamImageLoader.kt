package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.network.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * Lightweight, zero-dependency image loader for live town webcam snapshots.
 * Uses the shared OkHttpClient, decodes in memory-efficient RGB_565, and bounds RAM usage.
 */
object WebcamImageLoader {
    private data class CachedSnapshot(
        val bitmap: ImageBitmap,
        val fetchedAtMs: Long
    )

    // Windy free-tier snapshot tokens expire after 10 minutes; refresh after 7 minutes
    private const val SNAPSHOT_TTL_MS = 7 * 60 * 1000L
    private const val MAX_DECODED_WIDTH_PX = 960

    private val cache = object : LruCache<String, CachedSnapshot>(14) {}

    fun clearCache() {
        cache.evictAll()
    }

    fun getCached(url: String): ImageBitmap? {
        if (url.isBlank()) return null
        val entry = cache.get(url) ?: return null
        return if (System.currentTimeMillis() - entry.fetchedAtMs <= SNAPSHOT_TTL_MS) {
            entry.bitmap
        } else {
            cache.remove(url)
            null
        }
    }

    suspend fun loadSnapshot(
        url: String,
        forceRefresh: Boolean = false
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        if (!forceRefresh) {
            getCached(url)?.let { return@withContext it }
        }
        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "ZephyrWeatherAndroid/1.4.8")
                .build()
            NetworkModule.sharedOkHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val bytes = response.body?.bytes() ?: return@use null
                if (bytes.isEmpty()) return@use null

                // Bounds decode first so high-res cameras never spike heap memory
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sampleSize = 1
                while (bounds.outWidth > 0 && (bounds.outWidth / sampleSize) > MAX_DECODED_WIDTH_PX) {
                    sampleSize *= 2
                }

                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    ?: return@use null
                val imageBitmap = decoded.asImageBitmap()
                cache.put(url, CachedSnapshot(imageBitmap, System.currentTimeMillis()))
                imageBitmap
            }
        }.getOrNull()
    }
}
