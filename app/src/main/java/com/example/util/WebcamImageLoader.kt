package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.network.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.Request

/**
 * Lightweight, zero-dependency image loader for live town webcam snapshots.
 * Uses the shared OkHttpClient, decodes in memory-efficient RGB_565, and bounds RAM usage.
 */
object WebcamImageLoader {
    private data class CachedSnapshot(
        val bitmap: ImageBitmap,
        val sizeKb: Int,
        val fetchedAtMs: Long
    )

    // Auto-refresh live cameras every 60 seconds; expire cached frame just before next tick
    private const val SNAPSHOT_TTL_MS = 55 * 1000L
    private const val MAX_DECODED_WIDTH_PX = 640
    private const val MAX_CACHE_KB = 2560 // Tight 2.5 MB RAM ceiling for webcam snapshots

    private val cache = object : LruCache<String, CachedSnapshot>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: CachedSnapshot): Int = value.sizeKb
    }

    private val imageClient by lazy {
        NetworkModule.sharedOkHttpClient.newBuilder()
            .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
            .callTimeout(18, java.util.concurrent.TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun trimCache() {
        cache.trimToSize(512)
    }

    fun clearCache() {
        cache.evictAll()
    }

    fun getCached(url: String, minFetchedAtMs: Long = 0L): ImageBitmap? {
        if (url.isBlank()) return null
        val entry = cache.get(url) ?: return null
        val ageMs = System.currentTimeMillis() - entry.fetchedAtMs
        return if (ageMs <= SNAPSHOT_TTL_MS && entry.fetchedAtMs >= minFetchedAtMs) {
            entry.bitmap
        } else {
            if (ageMs > SNAPSHOT_TTL_MS) {
                cache.remove(url)
            }
            null
        }
    }

    suspend fun loadSnapshot(
        url: String,
        forceRefresh: Boolean = false,
        minFetchedAtMs: Long = 0L,
        fallbackUrl: String? = null
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank() && fallbackUrl.isNullOrBlank()) return@withContext null
        val candidates = buildList {
            if (url.isNotBlank()) add(url)
            if (!fallbackUrl.isNullOrBlank() && fallbackUrl != url) add(fallbackUrl)
        }
        for (candidate in candidates) {
            if (!forceRefresh) {
                getCached(candidate, minFetchedAtMs = minFetchedAtMs)?.let { return@withContext it }
            } else {
                cache.remove(candidate)
            }
            val loaded = fetchSingleSnapshot(candidate, forceRefresh)
            if (loaded != null) {
                return@withContext loaded
            }
        }
        null
    }

    private fun fetchSingleSnapshot(
        url: String,
        forceRefresh: Boolean
    ): ImageBitmap? = runCatching {
        val requestBuilder = Request.Builder()
            .url(url)
            .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
            .header("User-Agent", "ZephyrWeatherAndroid/1.5.3.1")
        if (forceRefresh) {
            requestBuilder
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Cache-Control", "no-cache, no-store, max-age=0")
                .header("Pragma", "no-cache")
        }
        val request = requestBuilder.build()
        imageClient.newCall(request).execute().use { response ->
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
            val sizeKb = (decoded.allocationByteCount / 1024).coerceAtLeast(1)
            val imageBitmap = decoded.asImageBitmap()
            cache.put(url, CachedSnapshot(imageBitmap, sizeKb, System.currentTimeMillis()))
            imageBitmap
        }
    }.getOrNull()
}
