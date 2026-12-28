package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

enum class SatelliteMapStyle(val id: String) {
    DARK_RADAR("dark_radar"),
    HYBRID_SATELLITE("hybrid_satellite"),
    STREET_TERRAIN("street_terrain")
}

data class RainViewerFrame(
    val timestampSec: Long,
    val path: String,
    val isNowcast: Boolean
) {
    fun formatClockLabel(timezoneId: String?, use24HourClock: Boolean = true): String {
        return runCatching {
            val pattern = if (use24HourClock) "HH:mm" else "h:mm a"
            val sdf = SimpleDateFormat(pattern, Locale.US)
            if (!timezoneId.isNullOrBlank()) {
                val effectiveTz = com.example.data.WeatherRepository.resolveEffectiveTimezoneId(timezoneId)
                sdf.timeZone = TimeZone.getTimeZone(effectiveTz)
            }
            sdf.format(Date(timestampSec * 1000L))
        }.getOrDefault("LIVE")
    }
}

data class RainViewerTimeline(
    val host: String,
    val radarFrames: List<RainViewerFrame>,
    val infraredFrames: List<RainViewerFrame>,
    val fetchedAtEpochMs: Long
)

object SatelliteTileLoader {
    private const val TILE_SIZE = 256
    private const val OUTPUT_SIZE = 512
    private const val GRID_SPAN = 3 // 3x3 tiles (768x768) cropped to 512x512 around exact city lat/lon
    private const val RAINVIEWER_API_URL = "https://api.rainviewer.com/public/weather-maps.json"
    private const val RAINVIEWER_CACHE_TTL_MS = 5 * 60 * 1000L
    // RainViewer public free API caps radar tiles at max zoom 7 (higher zooms return error placards)
    private const val RAINVIEWER_MAX_ZOOM = 7

    private val httpClient: OkHttpClient by lazy {
        com.example.network.NetworkModule.sharedOkHttpClient.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    // KB-bounded caches: max 2.5 MB opaque base maps + 1.5 MB transparent radar overlays for ultra-low RAM
    private val bitmapCache = object : LruCache<String, Bitmap>(2560) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }
    private val radarOverlayCache = object : LruCache<String, Bitmap>(1536) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    fun trimMemoryCaches() {
        bitmapCache.trimToSize(512)
        radarOverlayCache.trimToSize(256)
    }

    fun clearMemoryCaches() {
        bitmapCache.evictAll()
        radarOverlayCache.evictAll()
    }

    @Volatile
    private var cachedTimeline: RainViewerTimeline? = null

    data class TileCoordinate(
        val zoom: Int,
        val exactTileX: Double,
        val exactTileY: Double,
        val centerTileX: Int,
        val centerTileY: Int,
        val offsetPxX: Float,
        val offsetPxY: Float
    )

    fun computeWebMercatorTile(lat: Double, lon: Double, zoom: Int): TileCoordinate {
        val safeZoom = zoom.coerceIn(3, 17)
        val n = 2.0.pow(safeZoom.toDouble())
        val clampedLat = lat.coerceIn(-85.0511, 85.0511)
        val latRad = clampedLat * PI / 180.0
        val exactX = ((lon + 180.0) / 360.0) * n
        val exactY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
        val tileX = floor(exactX).toInt().coerceIn(0, n.toInt() - 1)
        val tileY = floor(exactY).toInt().coerceIn(0, n.toInt() - 1)
        val fracX = (exactX - tileX).toFloat()
        val fracY = (exactY - tileY).toFloat()
        return TileCoordinate(
            zoom = safeZoom,
            exactTileX = exactX,
            exactTileY = exactY,
            centerTileX = tileX,
            centerTileY = tileY,
            offsetPxX = fracX * TILE_SIZE,
            offsetPxY = fracY * TILE_SIZE
        )
    }

    /**
     * Fetches live global Doppler radar & infrared satellite frame metadata from RainViewer's
     * public weather maps endpoint (zero API key required, cached for 5 minutes).
     */
    suspend fun fetchRainViewerTimeline(forceRefresh: Boolean = false): RainViewerTimeline? =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val existing = cachedTimeline
            if (!forceRefresh && existing != null && (now - existing.fetchedAtEpochMs) < RAINVIEWER_CACHE_TTL_MS) {
                return@withContext existing
            }

            runCatching {
                val requestBuilder = Request.Builder()
                    .url(RAINVIEWER_API_URL)
                    .header("User-Agent", "ZephyrWeatherAndroid/1.5.3.1")
                if (forceRefresh) {
                    requestBuilder
                        .cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
                        .header("Cache-Control", "no-cache")
                }
                val request = requestBuilder.build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body?.string()?.takeIf { it.isNotBlank() } ?: return@use null
                    val root = JSONObject(body)
                    val host = root.optString("host", "https://tilecache.rainviewer.com")
                        .ifBlank { "https://tilecache.rainviewer.com" }

                    val radarFrames = mutableListOf<RainViewerFrame>()
                    val radarObj = root.optJSONObject("radar")
                    if (radarObj != null) {
                        val past = radarObj.optJSONArray("past")
                        if (past != null) {
                            val startIdx = (past.length() - 8).coerceAtLeast(0)
                            for (i in startIdx until past.length()) {
                                val item = past.optJSONObject(i) ?: continue
                                val ts = item.optLong("time", 0L)
                                val path = item.optString("path", "")
                                if (ts > 0L && path.isNotBlank()) {
                                    radarFrames.add(RainViewerFrame(ts, path, isNowcast = false))
                                }
                            }
                        }
                        val nowcast = radarObj.optJSONArray("nowcast")
                        if (nowcast != null) {
                            val count = nowcast.length().coerceAtMost(3)
                            for (i in 0 until count) {
                                val item = nowcast.optJSONObject(i) ?: continue
                                val ts = item.optLong("time", 0L)
                                val path = item.optString("path", "")
                                if (ts > 0L && path.isNotBlank()) {
                                    radarFrames.add(RainViewerFrame(ts, path, isNowcast = true))
                                }
                            }
                        }
                    }

                    val irFrames = mutableListOf<RainViewerFrame>()
                    val satObj = root.optJSONObject("satellite")
                    val irArr = satObj?.optJSONArray("infrared")
                    if (irArr != null) {
                        val startIdx = (irArr.length() - 4).coerceAtLeast(0)
                        for (i in startIdx until irArr.length()) {
                            val item = irArr.optJSONObject(i) ?: continue
                            val ts = item.optLong("time", 0L)
                            val path = item.optString("path", "")
                            if (ts > 0L && path.isNotBlank()) {
                                irFrames.add(RainViewerFrame(ts, path, isNowcast = false))
                            }
                        }
                    }

                    if (radarFrames.isEmpty() && irFrames.isEmpty()) return@use null
                    RainViewerTimeline(
                        host = host,
                        radarFrames = radarFrames,
                        infraredFrames = irFrames,
                        fetchedAtEpochMs = now
                    ).also { cachedTimeline = it }
                }
            }.getOrNull()
        }

    /**
     * Fetches a live RainViewer Doppler precipitation or Infrared cloud tile mosaic aligned
     * precisely to the same Web Mercator viewport as [fetchTownSatelliteMosaic] for [latitude]/[longitude]/[zoom].
     */
    fun getCachedRainViewerOverlay(
        framePath: String?,
        latitude: Double,
        longitude: Double,
        zoom: Int,
        isInfrared: Boolean
    ): Bitmap? {
        if (isInfrared || framePath.isNullOrBlank()) return null
        val safeBaseZoom = zoom.coerceIn(5, 16)
        val key = String.format(
            Locale.US,
            "rv2_%s_%.3f_%.3f_%d",
            framePath,
            latitude,
            longitude,
            safeBaseZoom
        )
        return radarOverlayCache.get(key)
    }

    /**
     * Warm adjacent RainViewer Doppler frames in the background so playback loops smoothly
     * without blanking between timestamps.
     */
    suspend fun prefetchRainViewerFrames(
        host: String,
        frames: List<RainViewerFrame>,
        latitude: Double,
        longitude: Double,
        zoom: Int
    ) = withContext(Dispatchers.IO) {
        if (host.isBlank() || frames.isEmpty()) return@withContext
        frames.forEach { frame ->
            if (getCachedRainViewerOverlay(frame.path, latitude, longitude, zoom, isInfrared = false) == null) {
                fetchRainViewerOverlayMosaic(
                    host = host,
                    framePath = frame.path,
                    latitude = latitude,
                    longitude = longitude,
                    zoom = zoom,
                    isInfrared = false
                )
            }
        }
    }

    fun getCachedTownSatelliteMosaic(
        latitude: Double,
        longitude: Double,
        zoom: Int = 10,
        mapStyle: SatelliteMapStyle = SatelliteMapStyle.DARK_RADAR
    ): Bitmap? {
        val key = String.format(Locale.US, "v7_%s_%.4f_%.4f_%d", mapStyle.id, latitude, longitude, zoom)
        return bitmapCache.get(key)
    }

    suspend fun fetchRainViewerOverlayMosaic(
        host: String,
        framePath: String,
        latitude: Double,
        longitude: Double,
        zoom: Int,
        isInfrared: Boolean
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (isInfrared) {
            // RainViewer discontinued satellite IR feeds on the free public API
            return@withContext null
        }
        val safeBaseZoom = zoom.coerceIn(5, 16)
        val radarZoom = safeBaseZoom.coerceAtMost(RAINVIEWER_MAX_ZOOM)
        val key = String.format(
            Locale.US,
            "rv2_%s_%.3f_%.3f_%d",
            framePath,
            latitude,
            longitude,
            safeBaseZoom
        )
        radarOverlayCache.get(key)?.let { return@withContext it }

        runCatching {
            val coord = computeWebMercatorTile(latitude, longitude, radarZoom)
            val maxTileIndex = (1 shl coord.zoom) - 1

            data class OverlayTile(val gx: Int, val gy: Int, val bmp: Bitmap?)

            val tiles = coroutineScope {
                val jobs = mutableListOf<Deferred<OverlayTile>>()
                for (gy in 0 until GRID_SPAN) {
                    for (gx in 0 until GRID_SPAN) {
                        val tx = (coord.centerTileX + (gx - 1)).coerceIn(0, maxTileIndex)
                        val ty = (coord.centerTileY + (gy - 1)).coerceIn(0, maxTileIndex)
                        // Color scheme 2 (Universal Blue) is the supported public RainViewer palette
                        val url = "$host$framePath/$TILE_SIZE/${coord.zoom}/$tx/$ty/2/1_1.png"
                        jobs.add(async {
                            val raw = downloadTile(url)
                            if (raw != null && !isValidRainViewerTile(raw)) {
                                raw.recycle()
                                OverlayTile(gx, gy, null)
                            } else {
                                OverlayTile(gx, gy, raw)
                            }
                        })
                    }
                }
                jobs.map { it.await() }
            }

            if (tiles.all { it.bmp == null }) return@runCatching null

            val fullGridSize = TILE_SIZE * GRID_SPAN
            val fullGrid = createBitmap(fullGridSize, fullGridSize, Bitmap.Config.ARGB_8888)
            try {
                val fullCanvas = Canvas(fullGrid)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

                for (t in tiles) {
                    val bmp = t.bmp ?: continue
                    fullCanvas.drawBitmap(bmp, t.gx * TILE_SIZE.toFloat(), t.gy * TILE_SIZE.toFloat(), paint)
                    bmp.recycle()
                }

                // Compute exact sub-window when base map zoom exceeds RainViewer's native max zoom (7)
                val zoomScaleRatio = 2.0.pow((safeBaseZoom - radarZoom).toDouble()).toFloat()
                val cropSpan = (OUTPUT_SIZE / zoomScaleRatio).roundToInt().coerceIn(4, fullGridSize)
                val exactCenterX = TILE_SIZE + coord.offsetPxX
                val exactCenterY = TILE_SIZE + coord.offsetPxY
                val cropLeft = (exactCenterX - cropSpan / 2f).roundToInt().coerceIn(0, fullGridSize - cropSpan)
                val cropTop = (exactCenterY - cropSpan / 2f).roundToInt().coerceIn(0, fullGridSize - cropSpan)

                val output = createBitmap(OUTPUT_SIZE, OUTPUT_SIZE, Bitmap.Config.ARGB_8888)
                val outCanvas = Canvas(output)
                outCanvas.drawBitmap(
                    fullGrid,
                    Rect(cropLeft, cropTop, cropLeft + cropSpan, cropTop + cropSpan),
                    Rect(0, 0, OUTPUT_SIZE, OUTPUT_SIZE),
                    paint
                )
                radarOverlayCache.put(key, output)
                output
            } finally {
                tiles.forEach { t ->
                    t.bmp?.takeIf { !it.isRecycled }?.recycle()
                }
                fullGrid.recycle()
            }
        }.getOrNull()
    }

    /**
     * Fetches a 3x3 Web Mercator map tile mosaic centered on [latitude], [longitude],
     * supporting Dark Meteorological Map, Hybrid Satellite (imagery + roads + labels),
     * and Street/Terrain map styles, cropped to 512x512 with the city dead-center.
     */
    suspend fun fetchTownSatelliteMosaic(
        latitude: Double,
        longitude: Double,
        zoom: Int = 10,
        mapStyle: SatelliteMapStyle = SatelliteMapStyle.DARK_RADAR
    ): Bitmap? = withContext(Dispatchers.IO) {
        val key = String.format(Locale.US, "v7_%s_%.4f_%.4f_%d", mapStyle.id, latitude, longitude, zoom)
        bitmapCache.get(key)?.let { return@withContext it }

        runCatching {
            val coord = computeWebMercatorTile(latitude, longitude, zoom)
            val maxTileIndex = (1 shl coord.zoom) - 1

            data class GridTileResult(
                val gx: Int,
                val gy: Int,
                val baseBitmap: Bitmap?,
                val roadsBitmap: Bitmap?,
                val labelBitmap: Bitmap?
            )

            val results = coroutineScope {
                val jobs = mutableListOf<Deferred<GridTileResult>>()
                for (gy in 0 until GRID_SPAN) {
                    for (gx in 0 until GRID_SPAN) {
                        val tx = (coord.centerTileX + (gx - 1)).coerceIn(0, maxTileIndex)
                        val ty = (coord.centerTileY + (gy - 1)).coerceIn(0, maxTileIndex)
                        jobs.add(
                            async {
                                when (mapStyle) {
                                    SatelliteMapStyle.DARK_RADAR -> {
                                        // Use detailed street/terrain map rendered through a high-contrast
                                        // midnight-navy radar ColorMatrix so roads, coastlines, and city names pop cleanly.
                                        val streetSource = downloadValidTile(
                                            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/${coord.zoom}/$ty/$tx"
                                        ) ?: downloadValidTile(
                                            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/${coord.zoom}/$ty/$tx"
                                        ) ?: downloadValidTile(
                                            "https://tile.openstreetmap.org/${coord.zoom}/$tx/$ty.png"
                                        )
                                        GridTileResult(gx, gy, streetSource, null, null)
                                    }

                                    SatelliteMapStyle.STREET_TERRAIN -> {
                                        val streetBase = downloadValidTile(
                                            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/${coord.zoom}/$ty/$tx"
                                        ) ?: downloadValidTile(
                                            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/${coord.zoom}/$ty/$tx"
                                        ) ?: downloadValidTile(
                                            "https://tile.openstreetmap.org/${coord.zoom}/$tx/$ty.png"
                                        )
                                        GridTileResult(gx, gy, streetBase, null, null)
                                    }

                                    SatelliteMapStyle.HYBRID_SATELLITE -> {
                                        val satBase = downloadValidTile(
                                            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/${coord.zoom}/$ty/$tx"
                                        ) ?: downloadValidTile(
                                            "https://services.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/${coord.zoom}/$ty/$tx"
                                        ) ?: downloadValidTile(
                                            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/${coord.zoom}/$ty/$tx"
                                        )
                                        val roads = if (satBase != null) {
                                            downloadTile(
                                                "https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/${coord.zoom}/$ty/$tx"
                                            )
                                        } else {
                                            null
                                        }
                                        val label = if (satBase != null) {
                                            downloadTile(
                                                "https://services.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/${coord.zoom}/$ty/$tx"
                                            )
                                        } else {
                                            null
                                        }
                                        GridTileResult(gx, gy, satBase, roads, label)
                                    }
                                }
                            }
                        )
                    }
                }
                jobs.map { it.await() }
            }

            // Require at least the center tile and majority of tiles so one slow edge tile never blanks the map
            val loadedCount = results.count { it.baseBitmap != null }
            val hasCenterTile = results.any { it.gx == 1 && it.gy == 1 && it.baseBitmap != null }
            if (!hasCenterTile || loadedCount < 5) {
                results.forEach {
                    it.baseBitmap?.recycle()
                    it.roadsBitmap?.recycle()
                    it.labelBitmap?.recycle()
                }
                return@runCatching null
            }

            val fullGridSize = TILE_SIZE * GRID_SPAN // 768x768
            // Opaque map mosaics use RGB_565 (50% less RAM than ARGB_8888 with identical map clarity)
            val fullGridBitmap = createBitmap(fullGridSize, fullGridSize, Bitmap.Config.RGB_565)
            try {
                val fullCanvas = Canvas(fullGridBitmap)
                val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    if (mapStyle == SatelliteMapStyle.DARK_RADAR) {
                        // Transform bright street map into a sleek midnight-navy meteorological dark radar map
                        // with crisp silver roads/labels and rich deep-blue oceans.
                        colorFilter = ColorMatrixColorFilter(
                            ColorMatrix(
                                floatArrayOf(
                                    -0.78f, 0.00f, 0.00f, 0f, 212f,
                                    0.00f, -0.74f, 0.00f, 0f, 218f,
                                    0.00f, 0.00f, -0.62f, 0f, 232f,
                                    0.00f, 0.00f, 0.00f, 1f, 0f
                                )
                            )
                        )
                    }
                }
                val roadPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = 225
                }
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = 255
                }

                fullCanvas.drawColor(0xFF0A1628.toInt())

                for (tile in results) {
                    val left = tile.gx * TILE_SIZE.toFloat()
                    val top = tile.gy * TILE_SIZE.toFloat()
                    val bmp = tile.baseBitmap
                    if (bmp != null) {
                        fullCanvas.drawBitmap(bmp, left, top, basePaint)
                        bmp.recycle()
                    }
                    tile.roadsBitmap?.let { roads ->
                        fullCanvas.drawBitmap(roads, left, top, roadPaint)
                        roads.recycle()
                    }
                    tile.labelBitmap?.let { label ->
                        fullCanvas.drawBitmap(label, left, top, labelPaint)
                        label.recycle()
                    }
                }

                val exactCenterX = TILE_SIZE + coord.offsetPxX
                val exactCenterY = TILE_SIZE + coord.offsetPxY
                val cropLeft = (exactCenterX - OUTPUT_SIZE / 2f).roundToInt()
                    .coerceIn(0, fullGridSize - OUTPUT_SIZE)
                val cropTop = (exactCenterY - OUTPUT_SIZE / 2f).roundToInt()
                    .coerceIn(0, fullGridSize - OUTPUT_SIZE)

                val cropped = createBitmap(OUTPUT_SIZE, OUTPUT_SIZE, Bitmap.Config.RGB_565)
                val cropCanvas = Canvas(cropped)
                val cropPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                cropCanvas.drawBitmap(
                    fullGridBitmap,
                    Rect(cropLeft, cropTop, cropLeft + OUTPUT_SIZE, cropTop + OUTPUT_SIZE),
                    Rect(0, 0, OUTPUT_SIZE, OUTPUT_SIZE),
                    cropPaint
                )

                bitmapCache.put(key, cropped)
                cropped
            } finally {
                results.forEach { tile ->
                    tile.baseBitmap?.takeIf { !it.isRecycled }?.recycle()
                    tile.roadsBitmap?.takeIf { !it.isRecycled }?.recycle()
                    tile.labelBitmap?.takeIf { !it.isRecycled }?.recycle()
                }
                fullGridBitmap.recycle()
            }
        }.getOrNull()
    }

    private fun isValidTileBitmap(bmp: Bitmap?): Boolean {
        if (bmp == null || bmp.width < 128 || bmp.height < 128) return false
        val samplePoints = listOf(32 to 32, 224 to 32, 128 to 128, 32 to 224, 224 to 224)
        val firstPixel = bmp[32, 32]
        val r0 = Color.red(firstPixel)
        val g0 = Color.green(firstPixel)
        val b0 = Color.blue(firstPixel)
        var maxDiff = 0
        for ((sx, sy) in samplePoints) {
            val px = bmp[sx.coerceAtMost(bmp.width - 1), sy.coerceAtMost(bmp.height - 1)]
            val diff = abs(Color.red(px) - r0) + abs(Color.green(px) - g0) + abs(Color.blue(px) - b0)
            if (diff > maxDiff) maxDiff = diff
        }
        val isUniformGreyPlaceholder = maxDiff < 3 && abs(r0 - g0) <= 2 && abs(g0 - b0) <= 2 && r0 in 180..245
        return !isUniformGreyPlaceholder
    }

    /**
     * Rejects RainViewer error placards (e.g., opaque dark-grey "Zoom Level Not Supported" tiles)
     * while accepting genuine transparent radar tiles (alpha == 0 in dry areas, Universal Blue echoes in rain).
     */
    private fun isValidRainViewerTile(bmp: Bitmap?): Boolean {
        if (bmp == null || bmp.width < 64 || bmp.height < 64) return false
        val w = bmp.width - 1
        val h = bmp.height - 1
        val probes = listOf(
            (w * 0.25f).toInt() to (h * 0.25f).toInt(),
            (w * 0.50f).toInt() to (h * 0.50f).toInt(),
            (w * 0.75f).toInt() to (h * 0.50f).toInt(),
            (w * 0.35f).toInt() to (h * 0.50f).toInt(),
            (w * 0.65f).toInt() to (h * 0.50f).toInt(),
            (w * 0.50f).toInt() to (h * 0.42f).toInt(),
            (w * 0.50f).toInt() to (h * 0.58f).toInt()
        )
        var opaqueDarkNeutralCount = 0
        for ((px, py) in probes) {
            val c = bmp[px.coerceIn(0, w), py.coerceIn(0, h)]
            val a = Color.alpha(c)
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            val isNeutralDark = a >= 180 && r < 95 && g < 95 && b < 95 && abs(r - g) < 12 && abs(g - b) < 12
            if (isNeutralDark) opaqueDarkNeutralCount++
        }
        return opaqueDarkNeutralCount < 4
    }

    private fun downloadValidTile(url: String): Bitmap? {
        val firstTry = downloadTile(url, preferRgb565 = true)
        if (isValidTileBitmap(firstTry)) return firstTry
        firstTry?.recycle()
        val retry = downloadTile(url, preferRgb565 = true)
        return if (isValidTileBitmap(retry)) {
            retry
        } else {
            retry?.recycle()
            null
        }
    }

    private fun downloadTile(url: String, preferRgb565: Boolean = false): Bitmap? {
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "ZephyrWeatherAndroid/1.5.3.1 (Android)")
                .header("Accept", "image/png,image/jpeg,image/*")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val bytes = response.body?.bytes() ?: return@use null
                if (bytes.isEmpty()) return@use null
                val opts = if (preferRgb565) {
                    BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                } else {
                    null
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            }
        }.getOrNull()
    }
}

@Composable
fun rememberTownSatelliteImageBitmap(
    latitude: Double,
    longitude: Double,
    zoom: Int = 10,
    mapStyle: SatelliteMapStyle = SatelliteMapStyle.HYBRID_SATELLITE
): ImageBitmap? {
    // Include zoom and mapStyle in remember keys so style/range switches read the exact cached tile immediately.
    var imageBitmap by remember(latitude, longitude, zoom, mapStyle) {
        val cached = SatelliteTileLoader.getCachedTownSatelliteMosaic(latitude, longitude, zoom, mapStyle)
        mutableStateOf<ImageBitmap?>(cached?.asImageBitmap())
    }

    LaunchedEffect(latitude, longitude, zoom, mapStyle) {
        val cached = SatelliteTileLoader.getCachedTownSatelliteMosaic(latitude, longitude, zoom, mapStyle)
        if (cached != null) {
            imageBitmap = cached.asImageBitmap()
            return@LaunchedEffect
        }
        val fetched = SatelliteTileLoader.fetchTownSatelliteMosaic(
            latitude = latitude,
            longitude = longitude,
            zoom = zoom,
            mapStyle = mapStyle
        )
        if (fetched != null) {
            imageBitmap = fetched.asImageBitmap()
        }
    }

    return imageBitmap
}

@Composable
fun rememberRainViewerTimeline(refreshKey: Int = 0): RainViewerTimeline? {
    var timeline by remember { mutableStateOf<RainViewerTimeline?>(null) }
    LaunchedEffect(refreshKey) {
        val fetched = SatelliteTileLoader.fetchRainViewerTimeline(forceRefresh = refreshKey > 0)
        if (fetched != null) {
            timeline = fetched
        }
    }
    return timeline
}

@Composable
fun rememberRainViewerOverlayBitmap(
    host: String?,
    framePath: String?,
    latitude: Double,
    longitude: Double,
    zoom: Int,
    isInfrared: Boolean
): ImageBitmap? {
    // Retain the last drawn frame while a new timestamp loads so loop playback never blinks blank.
    var overlayBitmap by remember(latitude, longitude, zoom, isInfrared) {
        val cached = SatelliteTileLoader.getCachedRainViewerOverlay(framePath, latitude, longitude, zoom, isInfrared)
        mutableStateOf<ImageBitmap?>(cached?.asImageBitmap())
    }

    LaunchedEffect(host, framePath, latitude, longitude, zoom, isInfrared) {
        if (host.isNullOrBlank() || framePath.isNullOrBlank()) {
            overlayBitmap = null
            return@LaunchedEffect
        }
        val cached = SatelliteTileLoader.getCachedRainViewerOverlay(framePath, latitude, longitude, zoom, isInfrared)
        if (cached != null) {
            overlayBitmap = cached.asImageBitmap()
            return@LaunchedEffect
        }
        val fetched = SatelliteTileLoader.fetchRainViewerOverlayMosaic(
            host = host,
            framePath = framePath,
            latitude = latitude,
            longitude = longitude,
            zoom = zoom,
            isInfrared = isInfrared
        )
        if (fetched != null) {
            overlayBitmap = fetched.asImageBitmap()
        }
    }

    return overlayBitmap
}
