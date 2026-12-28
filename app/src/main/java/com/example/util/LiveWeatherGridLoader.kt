package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import com.example.model.RadarLayerMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh

/**
 * Real spatial meteorological grid fetched from Open-Meteo's multi-coordinate gridded forecast API
 * (ECMWF / ICON / GFS) aligned pixel-for-pixel to the active Web Mercator radar map viewport.
 */
@Immutable
data class WeatherMapGridField(
    val gridSize: Int,
    val hourCount: Int,
    val centerLat: Double,
    val centerLon: Double,
    val zoom: Int,
    val fetchedAtEpochMs: Long,
    val tempC: FloatArray,
    val cloudTotal: FloatArray,
    val cloudLow: FloatArray,
    val cloudMid: FloatArray,
    val cloudHigh: FloatArray,
    val windSpeedKmh: FloatArray,
    val windU: FloatArray,
    val windV: FloatArray,
    val precipMm: FloatArray,
    val snowfallCm: FloatArray
) {
    private fun clampHour(hourIndex: Int): Int =
        hourIndex.coerceIn(0, (hourCount - 1).coerceAtLeast(0))

    fun sampleBilinear(values: FloatArray, hourIndex: Int, nx: Float, ny: Float): Float {
        val h = clampHour(hourIndex)
        val n = gridSize
        val base = h * n * n
        if (base + n * n > values.size) return 0f

        val fx = nx.coerceIn(0f, 1f) * (n - 1)
        val fy = ny.coerceIn(0f, 1f) * (n - 1)
        val x0 = fx.toInt().coerceIn(0, n - 1)
        val y0 = fy.toInt().coerceIn(0, n - 1)
        val x1 = (x0 + 1).coerceAtMost(n - 1)
        val y1 = (y0 + 1).coerceAtMost(n - 1)
        val tx = fx - x0
        val ty = fy - y0

        val v00 = values[base + y0 * n + x0]
        val v10 = values[base + y0 * n + x1]
        val v01 = values[base + y1 * n + x0]
        val v11 = values[base + y1 * n + x1]

        val top = v00 + (v10 - v00) * tx
        val bottom = v01 + (v11 - v01) * tx
        return top + (bottom - top) * ty
    }

    fun sampleTempC(hourIndex: Int, nx: Float, ny: Float): Float =
        sampleBilinear(tempC, hourIndex, nx, ny)

    fun sampleCloudTotal(hourIndex: Int, nx: Float, ny: Float): Float =
        sampleBilinear(cloudTotal, hourIndex, nx, ny)

    fun sampleWindSpeed(hourIndex: Int, nx: Float, ny: Float): Float =
        sampleBilinear(windSpeedKmh, hourIndex, nx, ny)

    fun sampleWindU(hourIndex: Int, nx: Float, ny: Float): Float =
        sampleBilinear(windU, hourIndex, nx, ny)

    fun sampleWindV(hourIndex: Int, nx: Float, ny: Float): Float =
        sampleBilinear(windV, hourIndex, nx, ny)

    fun samplePrecipMm(hourIndex: Int, nx: Float, ny: Float): Float =
        sampleBilinear(precipMm, hourIndex, nx, ny)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WeatherMapGridField) return false
        return gridSize == other.gridSize &&
            hourCount == other.hourCount &&
            centerLat == other.centerLat &&
            centerLon == other.centerLon &&
            zoom == other.zoom &&
            fetchedAtEpochMs == other.fetchedAtEpochMs
    }

    override fun hashCode(): Int {
        var result = gridSize
        result = 31 * result + hourCount
        result = 31 * result + centerLat.hashCode()
        result = 31 * result + centerLon.hashCode()
        result = 31 * result + zoom
        result = 31 * result + fetchedAtEpochMs.hashCode()
        return result
    }
}

@Immutable
data class LiveGridOverlayResult(
    val bitmap: ImageBitmap?,
    val isLiveSatelliteIr: Boolean,
    val gridField: WeatherMapGridField?,
    val isLoading: Boolean = false
)

object LiveWeatherGridLoader {
    private const val GRID_SIZE = 5 // 5x5 = 25 real geographic coordinates spanning visible map
    private const val HOURS_TO_FETCH = 12
    private const val OVERLAY_DIM = 128 // 128x128 (64 KB) smoothly GPU-filtered to fill 512x512 map
    private const val GRID_CACHE_TTL_MS = 10 * 60 * 1000L
    private const val EUMETSAT_WMS_BASE = "https://view.eumetsat.int/geoserver/wms"
    private const val EARTH_HALF_CIRCUMFERENCE = 20037508.342789244

    private val httpClient: OkHttpClient by lazy {
        com.example.network.NetworkModule.sharedOkHttpClient.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(16, TimeUnit.SECONDS)
            .build()
    }

    private val gridFieldCache = LruCache<String, WeatherMapGridField>(12)

    // Tiny KB-bounded bitmap cache (max 2 MB total = ~32 synthesized 128x128 overlays)
    private val overlayBitmapCache = object : LruCache<String, Bitmap>(2048) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    private val eumetsatCloudCache = object : LruCache<String, Bitmap>(1536) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    fun trimMemoryCaches() {
        overlayBitmapCache.trimToSize(512)
        eumetsatCloudCache.trimToSize(384)
    }

    fun clearMemoryCaches() {
        gridFieldCache.evictAll()
        overlayBitmapCache.evictAll()
        eumetsatCloudCache.evictAll()
    }

    private fun tileXToLon(tileX: Double, zoom: Int): Double {
        val n = 2.0.pow(zoom.toDouble())
        return ((tileX / n) * 360.0 - 180.0).coerceIn(-180.0, 180.0)
    }

    private fun tileYToLat(tileY: Double, zoom: Int): Double {
        val n = 2.0.pow(zoom.toDouble())
        val rad = atan(sinh(PI * (1.0 - 2.0 * tileY / n)))
        return Math.toDegrees(rad).coerceIn(-85.0, 85.0)
    }

    private fun tileXToMercatorX(tileX: Double, zoom: Int): Double {
        val n = 2.0.pow(zoom.toDouble())
        return (tileX / n) * (2.0 * EARTH_HALF_CIRCUMFERENCE) - EARTH_HALF_CIRCUMFERENCE
    }

    private fun tileYToMercatorY(tileY: Double, zoom: Int): Double {
        val n = 2.0.pow(zoom.toDouble())
        return EARTH_HALF_CIRCUMFERENCE - (tileY / n) * (2.0 * EARTH_HALF_CIRCUMFERENCE)
    }

    private fun gridCacheKey(lat: Double, lon: Double, zoom: Int): String =
        String.format(Locale.US, "grid_%.2f_%.2f_%d", lat, lon, zoom)

    fun getCachedGridField(lat: Double, lon: Double, zoom: Int): WeatherMapGridField? {
        val cached = gridFieldCache.get(gridCacheKey(lat, lon, zoom)) ?: return null
        return if (System.currentTimeMillis() - cached.fetchedAtEpochMs < GRID_CACHE_TTL_MS) cached else null
    }

    fun supportsEumetsatLiveIr(latitude: Double, longitude: Double): Boolean =
        latitude in -56.0..68.0 && longitude in -56.0..68.0

    /**
     * Fetches a real 5x5 gridded meteorological field (Temperature, Multi-level Clouds, Wind Vector,
     * Precipitation & Snowfall) for the exact visible Web Mercator viewport in ONE single Open-Meteo batch call.
     */
    suspend fun fetchViewportWeatherGrid(
        latitude: Double,
        longitude: Double,
        zoom: Int,
        forceRefresh: Boolean = false
    ): WeatherMapGridField? = withContext(Dispatchers.IO) {
        val safeZoom = zoom.coerceIn(5, 14)
        val cacheKey = gridCacheKey(latitude, longitude, safeZoom)
        if (!forceRefresh) {
            getCachedGridField(latitude, longitude, safeZoom)?.let { return@withContext it }
        }

        runCatching {
            val centerCoord = SatelliteTileLoader.computeWebMercatorTile(latitude, longitude, safeZoom)
            // Output 512x512 mosaic spans exactly 2.0 tiles wide x 2.0 tiles tall centered on (exactTileX, exactTileY)
            val halfSpanTiles = 1.0
            val lats = StringBuilder()
            val lons = StringBuilder()

            for (gy in 0 until GRID_SIZE) {
                val fy = gy.toDouble() / (GRID_SIZE - 1) // 0.0 (top/north) .. 1.0 (bottom/south)
                val tileY = centerCoord.exactTileY - halfSpanTiles + fy * (2.0 * halfSpanTiles)
                val ptLat = tileYToLat(tileY, safeZoom)
                for (gx in 0 until GRID_SIZE) {
                    val fx = gx.toDouble() / (GRID_SIZE - 1) // 0.0 (left/west) .. 1.0 (right/east)
                    val tileX = centerCoord.exactTileX - halfSpanTiles + fx * (2.0 * halfSpanTiles)
                    val ptLon = tileXToLon(tileX, safeZoom)
                    if (lats.isNotEmpty()) {
                        lats.append(',')
                        lons.append(',')
                    }
                    lats.append(String.format(Locale.US, "%.4f", ptLat))
                    lons.append(String.format(Locale.US, "%.4f", ptLon))
                }
            }

            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lats" +
                "&longitude=$lons" +
                "&hourly=temperature_2m,cloud_cover,cloud_cover_low,cloud_cover_mid,cloud_cover_high,wind_speed_10m,wind_direction_10m,precipitation,snowfall" +
                "&forecast_hours=$HOURS_TO_FETCH" +
                "&timezone=auto"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "ZephyrWeatherAndroid/1.5.3.1")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string()?.trim() ?: return@use null
                if (!body.startsWith("[")) return@use null

                val arr = JSONArray(body)
                val pointCount = GRID_SIZE * GRID_SIZE
                if (arr.length() < pointCount) return@use null

                val totalCells = HOURS_TO_FETCH * pointCount
                val tempC = FloatArray(totalCells)
                val cloudTotal = FloatArray(totalCells)
                val cloudLow = FloatArray(totalCells)
                val cloudMid = FloatArray(totalCells)
                val cloudHigh = FloatArray(totalCells)
                val windSpeed = FloatArray(totalCells)
                val windU = FloatArray(totalCells)
                val windV = FloatArray(totalCells)
                val precipMm = FloatArray(totalCells)
                val snowfallCm = FloatArray(totalCells)

                var actualHours = HOURS_TO_FETCH
                var validPoints = 0
                for (ptIdx in 0 until pointCount) {
                    val locObj: JSONObject = arr.optJSONObject(ptIdx) ?: continue
                    val hourly = locObj.optJSONObject("hourly") ?: continue
                    val temps = hourly.optJSONArray("temperature_2m")
                    val cTot = hourly.optJSONArray("cloud_cover")
                    val cLow = hourly.optJSONArray("cloud_cover_low")
                    val cMid = hourly.optJSONArray("cloud_cover_mid")
                    val cHigh = hourly.optJSONArray("cloud_cover_high")
                    val wSpd = hourly.optJSONArray("wind_speed_10m")
                    val wDir = hourly.optJSONArray("wind_direction_10m")
                    val prec = hourly.optJSONArray("precipitation")
                    val snow = hourly.optJSONArray("snowfall")

                    val count = (temps?.length() ?: 0).coerceAtMost(HOURS_TO_FETCH)
                    if (count <= 0) continue
                    validPoints++
                    if (count < actualHours) actualHours = count

                    for (h in 0 until count) {
                        val idx = h * pointCount + ptIdx
                        tempC[idx] = temps?.optDouble(h, 15.0)?.toFloat() ?: 15f
                        cloudTotal[idx] = (cTot?.optDouble(h, 0.0)?.toFloat() ?: 0f).coerceIn(0f, 100f)
                        cloudLow[idx] = (cLow?.optDouble(h, 0.0)?.toFloat() ?: 0f).coerceIn(0f, 100f)
                        cloudMid[idx] = (cMid?.optDouble(h, 0.0)?.toFloat() ?: 0f).coerceIn(0f, 100f)
                        cloudHigh[idx] = (cHigh?.optDouble(h, 0.0)?.toFloat() ?: 0f).coerceIn(0f, 100f)
                        val spd = (wSpd?.optDouble(h, 0.0)?.toFloat() ?: 0f).coerceAtLeast(0f)
                        val dirDeg = (wDir?.optDouble(h, 0.0)?.toFloat() ?: 0f)
                        // Meteorological wind direction = FROM where wind blows (0° = North -> blows South/+Y in screen space)
                        val dirRad = Math.toRadians(dirDeg.toDouble())
                        windSpeed[idx] = spd
                        windU[idx] = (-spd * sin(dirRad)).toFloat()
                        windV[idx] = (spd * cos(dirRad)).toFloat()
                        precipMm[idx] = (prec?.optDouble(h, 0.0)?.toFloat() ?: 0f).coerceAtLeast(0f)
                        snowfallCm[idx] = (snow?.optDouble(h, 0.0)?.toFloat() ?: 0f).coerceAtLeast(0f)
                    }
                }

                if (validPoints == 0 || actualHours <= 0) return@use null
                WeatherMapGridField(
                    gridSize = GRID_SIZE,
                    hourCount = actualHours,
                    centerLat = latitude,
                    centerLon = longitude,
                    zoom = safeZoom,
                    fetchedAtEpochMs = System.currentTimeMillis(),
                    tempC = tempC,
                    cloudTotal = cloudTotal,
                    cloudLow = cloudLow,
                    cloudMid = cloudMid,
                    cloudHigh = cloudHigh,
                    windSpeedKmh = windSpeed,
                    windU = windU,
                    windV = windV,
                    precipMm = precipMm,
                    snowfallCm = snowfallCm
                ).also { gridFieldCache.put(cacheKey, it) }
            }
        }.getOrNull()
    }

    /**
     * Fetches real-time EUMETSAT Meteosat Infrared (IR 10.8µm) satellite cloud imagery via OGC WMS
     * for Europe / Mediterranean / Africa / Middle East, converting cold cloud-top thermal radiance
     * into a crystal-transparent alpha cloud deck aligned pixel-for-pixel to our Web Mercator map.
     */
    suspend fun fetchEumetsatLiveCloudOverlay(
        latitude: Double,
        longitude: Double,
        zoom: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        // EUMETSAT Meteosat Full Disk reliable coverage region
        if (!supportsEumetsatLiveIr(latitude, longitude)) return@withContext null

        val safeZoom = zoom.coerceIn(5, 13)
        // Bucket timestamp to 15-minute Meteosat scan slots
        val scanBucket = System.currentTimeMillis() / (15 * 60 * 1000L)
        val key = String.format(Locale.US, "eum_ir_%.3f_%.3f_%d_%d", latitude, longitude, safeZoom, scanBucket)
        eumetsatCloudCache.get(key)?.let { return@withContext it }

        runCatching {
            val coord = SatelliteTileLoader.computeWebMercatorTile(latitude, longitude, safeZoom)
            val minX = tileXToMercatorX(coord.exactTileX - 1.0, safeZoom)
            val maxX = tileXToMercatorX(coord.exactTileX + 1.0, safeZoom)
            val minY = tileYToMercatorY(coord.exactTileY + 1.0, safeZoom)
            val maxY = tileYToMercatorY(coord.exactTileY - 1.0, safeZoom)

            val bbox = String.format(Locale.US, "%.2f,%.2f,%.2f,%.2f", minX, minY, maxX, maxY)
            val url = "$EUMETSAT_WMS_BASE?SERVICE=WMS&VERSION=1.1.1&REQUEST=GetMap" +
                "&LAYERS=msg_fes:ir108&STYLES=&FORMAT=image/png&TRANSPARENT=TRUE" +
                "&SRS=EPSG:3857&BBOX=$bbox&WIDTH=256&HEIGHT=256"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "ZephyrWeatherAndroid/1.5.3.1")
                .header("Accept", "image/png,image/*")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val contentType = response.header("Content-Type").orEmpty()
                if (contentType.contains("xml", ignoreCase = true) || contentType.contains("text", ignoreCase = true)) {
                    return@use null
                }
                val bytes = response.body?.bytes() ?: return@use null
                if (bytes.size < 400) return@use null
                val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@use null
                try {
                    val w = raw.width
                    val h = raw.height
                    if (w < 64 || h < 64) return@use null
                    val pixels = IntArray(w * h)
                    raw.getPixels(pixels, 0, w, 0, 0, w, h)

                    // Inspect luminance distribution to reject solid error frames
                    var minLum = 255
                    var maxLum = 0
                    for (i in pixels.indices step 17) {
                        val c = pixels[i]
                        if (Color.alpha(c) < 20) continue
                        val lum = (Color.red(c) * 30 + Color.green(c) * 59 + Color.blue(c) * 11) / 100
                        if (lum < minLum) minLum = lum
                        if (lum > maxLum) maxLum = lum
                    }
                    if (maxLum - minLum < 4 && maxLum > 240) return@use null

                    // Convert Meteosat IR10.8 greyscale (dark = warm ground/sea, bright = cold cloud tops)
                    // into a translucent satellite cloud overlay (warm clear land/sea becomes 100% transparent)
                    for (i in pixels.indices) {
                        val c = pixels[i]
                        val srcAlpha = Color.alpha(c)
                        if (srcAlpha < 20) {
                            pixels[i] = Color.TRANSPARENT
                            continue
                        }
                        val lum = (Color.red(c) * 30 + Color.green(c) * 59 + Color.blue(c) * 11) / 100
                        // Ground/sea radiance generally sits below ~118; clouds climb from 118 -> 255
                        val norm = ((lum - 116f) / 132f).coerceIn(0f, 1f)
                        if (norm <= 0.02f) {
                            pixels[i] = Color.TRANSPARENT
                        } else {
                            // Smooth gamma curve for feathery cloud edges + crisp bright convective tops
                            val curved = norm.pow(1.15f)
                            val outAlpha = (curved * 218f).toInt().coerceIn(0, 224)
                            val r = (224 + (31 * curved)).toInt().coerceIn(0, 255)
                            val g = (234 + (21 * curved)).toInt().coerceIn(0, 255)
                            val b = (246 + (9 * curved)).toInt().coerceIn(0, 255)
                            pixels[i] = Color.argb(outAlpha, r, g, b)
                        }
                    }

                    val out = createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    out.setPixels(pixels, 0, w, 0, 0, w, h)
                    eumetsatCloudCache.put(key, out)
                    out
                } finally {
                    raw.recycle()
                }
            }
        }.getOrNull()
    }

    /**
     * Renders a crisp, smooth bilinearly-interpolated 128x128 meteorological heatmap bitmap
     * directly from the real 5x5 Open-Meteo grid for [layerMode] at [hourIndex].
     * Executes in < 2ms on Dispatchers.Default and uses only 64 KB of RAM per cached bitmap.
     */
    suspend fun renderGridOverlayBitmap(
        grid: WeatherMapGridField,
        layerMode: RadarLayerMode,
        hourIndex: Int
    ): Bitmap = withContext(Dispatchers.Default) {
        val safeHour = hourIndex.coerceIn(0, (grid.hourCount - 1).coerceAtLeast(0))
        val cacheKey = "${grid.centerLat}_${grid.centerLon}_${grid.zoom}_${grid.fetchedAtEpochMs}_${layerMode.id}_$safeHour"
        overlayBitmapCache.get(cacheKey)?.let { return@withContext it }

        val dim = OVERLAY_DIM
        val pixels = IntArray(dim * dim)
        val invDim = 1f / (dim - 1).toFloat()

        when (layerMode) {
            RadarLayerMode.CLOUDS -> {
                for (py in 0 until dim) {
                    val ny = py * invDim
                    val rowOff = py * dim
                    for (px in 0 until dim) {
                        val nx = px * invDim
                        val total = grid.sampleBilinear(grid.cloudTotal, safeHour, nx, ny)
                        val high = grid.sampleBilinear(grid.cloudHigh, safeHour, nx, ny)
                        val low = grid.sampleBilinear(grid.cloudLow, safeHour, nx, ny)

                        // Deterministic wispy texture modulated strictly by real cloud cover (0% stays 0%)
                        val density = (total / 100f).coerceIn(0f, 1f)
                        if (density < 0.04f) {
                            pixels[rowOff + px] = Color.TRANSPARENT
                        } else {
                            val wisp = 0.88f + 0.12f * sin(nx * 21f + ny * 9f) * cos(ny * 17f - nx * 7f)
                            val eff = (density * wisp).coerceIn(0f, 1f)
                            val highRatio = (high / 100f).coerceIn(0f, 1f)
                            val lowRatio = (low / 100f).coerceIn(0f, 1f)
                            val alpha = (eff.pow(1.08f) * 206f).toInt().coerceIn(0, 212)
                            // High cirrus clouds are luminous pure white; low stratus has cool silver-slate depth
                            val r = (212 + 43 * highRatio - 14 * lowRatio * (1f - highRatio)).toInt().coerceIn(185, 255)
                            val g = (224 + 31 * highRatio - 10 * lowRatio * (1f - highRatio)).toInt().coerceIn(198, 255)
                            val b = (238 + 17 * highRatio).toInt().coerceIn(215, 255)
                            pixels[rowOff + px] = Color.argb(alpha, r, g, b)
                        }
                    }
                }
            }

            RadarLayerMode.TEMP -> {
                for (py in 0 until dim) {
                    val ny = py * invDim
                    val rowOff = py * dim
                    for (px in 0 until dim) {
                        val nx = px * invDim
                        val t = grid.sampleTempC(safeHour, nx, ny)
                        pixels[rowOff + px] = temperatureToThermalArgb(t)
                    }
                }
            }

            RadarLayerMode.WIND -> {
                for (py in 0 until dim) {
                    val ny = py * invDim
                    val rowOff = py * dim
                    for (px in 0 until dim) {
                        val nx = px * invDim
                        val u = grid.sampleWindU(safeHour, nx, ny)
                        val v = grid.sampleWindV(safeHour, nx, ny)
                        val spd = hypot(u.toDouble(), v.toDouble()).toFloat()
                        pixels[rowOff + px] = windSpeedToArgb(spd)
                    }
                }
            }

            RadarLayerMode.RAIN -> {
                for (py in 0 until dim) {
                    val ny = py * invDim
                    val rowOff = py * dim
                    for (px in 0 until dim) {
                        val nx = px * invDim
                        val mm = grid.samplePrecipMm(safeHour, nx, ny)
                        val snow = grid.sampleBilinear(grid.snowfallCm, safeHour, nx, ny)
                        pixels[rowOff + px] = precipToDopplerArgb(mm, snow)
                    }
                }
            }
        }

        val bitmap = createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, dim, 0, 0, dim, dim)
        overlayBitmapCache.put(cacheKey, bitmap)
        bitmap
    }

    private fun lerpColor(c0: Int, c1: Int, t: Float, alpha: Int): Int {
        val f = t.coerceIn(0f, 1f)
        val r = (Color.red(c0) + (Color.red(c1) - Color.red(c0)) * f).toInt().coerceIn(0, 255)
        val g = (Color.green(c0) + (Color.green(c1) - Color.green(c0)) * f).toInt().coerceIn(0, 255)
        val b = (Color.blue(c0) + (Color.blue(c1) - Color.blue(c0)) * f).toInt().coerceIn(0, 255)
        return Color.argb(alpha, r, g, b)
    }

    // Authentic meteorological temperature scale (-10°C -> 42°C) with translucent readability alpha
    private fun temperatureToThermalArgb(tempC: Float): Int {
        val alpha = 118 // ~46% alpha so satellite coastlines, roads, and city labels stay razor-sharp
        return when {
            tempC <= -5f -> Color.argb(alpha, 99, 102, 241) // Deep indigo freeze
            tempC <= 2f -> lerpColor(Color.rgb(99, 102, 241), Color.rgb(59, 130, 246), (tempC + 5f) / 7f, alpha)
            tempC <= 10f -> lerpColor(Color.rgb(59, 130, 246), Color.rgb(56, 189, 248), (tempC - 2f) / 8f, alpha)
            tempC <= 17f -> lerpColor(Color.rgb(56, 189, 248), Color.rgb(52, 211, 153), (tempC - 10f) / 7f, alpha)
            tempC <= 24f -> lerpColor(Color.rgb(52, 211, 153), Color.rgb(251, 191, 36), (tempC - 17f) / 7f, alpha)
            tempC <= 31f -> lerpColor(Color.rgb(251, 191, 36), Color.rgb(249, 115, 22), (tempC - 24f) / 7f, alpha)
            else -> lerpColor(Color.rgb(249, 115, 22), Color.rgb(239, 68, 68), ((tempC - 31f) / 9f).coerceIn(0f, 1f), alpha)
        }
    }

    // Authentic Beaufort wind intensity tint (transparent in calm air -> vivid emerald/amber/coral in gales)
    private fun windSpeedToArgb(speedKmh: Float): Int {
        if (speedKmh < 6f) return Color.TRANSPARENT
        return when {
            speedKmh < 18f -> {
                val t = (speedKmh - 6f) / 12f
                Color.argb((22 + t * 44).toInt(), 56, 189, 248) // Light breeze sky cyan
            }
            speedKmh < 34f -> {
                val t = (speedKmh - 18f) / 16f
                lerpColor(Color.rgb(56, 189, 248), Color.rgb(52, 211, 153), t, (66 + t * 28).toInt())
            }
            speedKmh < 54f -> {
                val t = (speedKmh - 34f) / 20f
                lerpColor(Color.rgb(52, 211, 153), Color.rgb(251, 191, 36), t, (94 + t * 28).toInt())
            }
            else -> {
                val t = ((speedKmh - 54f) / 30f).coerceIn(0f, 1f)
                lerpColor(Color.rgb(251, 191, 36), Color.rgb(244, 63, 94), t, (122 + t * 34).toInt())
            }
        }
    }

    // Authentic Doppler precipitation scale (transparent dry -> cyan light -> emerald moderate -> amber heavy -> coral storm)
    private fun precipToDopplerArgb(precipMm: Float, snowfallCm: Float): Int {
        if (precipMm < 0.05f && snowfallCm < 0.03f) return Color.TRANSPARENT
        if (snowfallCm >= 0.05f) {
            val t = (snowfallCm / 1.8f).coerceIn(0f, 1f)
            return lerpColor(Color.rgb(186, 230, 253), Color.rgb(233, 213, 255), t, (95 + t * 115).toInt())
        }
        return when {
            precipMm < 0.6f -> {
                val t = ((precipMm - 0.05f) / 0.55f).coerceIn(0f, 1f)
                Color.argb((75 + t * 75).toInt(), 56, 189, 248)
            }
            precipMm < 2.2f -> {
                val t = (precipMm - 0.6f) / 1.6f
                lerpColor(Color.rgb(56, 189, 248), Color.rgb(52, 211, 153), t, (150 + t * 38).toInt())
            }
            precipMm < 6.5f -> {
                val t = (precipMm - 2.2f) / 4.3f
                lerpColor(Color.rgb(52, 211, 153), Color.rgb(251, 191, 36), t, (188 + t * 22).toInt())
            }
            else -> {
                val t = ((precipMm - 6.5f) / 10f).coerceIn(0f, 1f)
                lerpColor(Color.rgb(251, 191, 36), Color.rgb(239, 68, 68), t, 215)
            }
        }
    }
}

/**
 * Loads the real 5x5 Open-Meteo spatial weather grid + optional real-time EUMETSAT Meteosat IR
 * cloud layer for the visible radar map viewport.
 */
@Composable
fun rememberLiveWeatherMapOverlay(
    latitude: Double,
    longitude: Double,
    zoom: Int,
    layerMode: RadarLayerMode,
    hourIndex: Int,
    preferLiveSatelliteClouds: Boolean,
    isLoopPlaying: Boolean = false,
    refreshKey: Int = 0
): LiveGridOverlayResult {
    var gridField by remember(latitude, longitude, zoom) {
        mutableStateOf(LiveWeatherGridLoader.getCachedGridField(latitude, longitude, zoom))
    }
    // Retain last rendered overlay across hourIndex changes to eliminate flicker during playback.
    var overlayBitmap by remember(latitude, longitude, zoom, layerMode) {
        mutableStateOf<ImageBitmap?>(null)
    }
    var isLiveSatIr by remember(latitude, longitude, zoom, layerMode) {
        mutableStateOf(false)
    }
    var isLoading by remember(latitude, longitude, zoom, layerMode) {
        mutableStateOf(false)
    }

    // 1. Fetch real 5x5 Open-Meteo spatial grid once per viewport (cached 10 minutes across all layers & 12 hours)
    LaunchedEffect(latitude, longitude, zoom, refreshKey) {
        isLoading = gridField == null
        val fetched = LiveWeatherGridLoader.fetchViewportWeatherGrid(
            latitude = latitude,
            longitude = longitude,
            zoom = zoom,
            forceRefresh = refreshKey > 0
        )
        if (fetched != null) {
            gridField = fetched
        }
        isLoading = false
    }

    // 2. Render or fetch the exact real meteorological overlay for the selected layer + hour
    LaunchedEffect(gridField, latitude, longitude, zoom, layerMode, hourIndex, preferLiveSatelliteClouds, isLoopPlaying) {
        if (layerMode == RadarLayerMode.CLOUDS && preferLiveSatelliteClouds && !isLoopPlaying && hourIndex == 0) {
            // Use real-time EUMETSAT Meteosat IR 10.8µm live satellite cloud deck when resting on Now
            val eumBmp = LiveWeatherGridLoader.fetchEumetsatLiveCloudOverlay(latitude, longitude, zoom)
            if (eumBmp != null) {
                overlayBitmap = eumBmp.asImageBitmap()
                isLiveSatIr = true
                return@LaunchedEffect
            }
        }
        isLiveSatIr = false
        val activeGrid = gridField
        if (activeGrid != null) {
            val rendered = LiveWeatherGridLoader.renderGridOverlayBitmap(
                grid = activeGrid,
                layerMode = layerMode,
                hourIndex = hourIndex
            )
            overlayBitmap = rendered.asImageBitmap()
        } else {
            overlayBitmap = null
        }
    }

    return LiveGridOverlayResult(
        bitmap = overlayBitmap,
        isLiveSatelliteIr = isLiveSatIr,
        gridField = gridField,
        isLoading = isLoading && overlayBitmap == null
    )
}
