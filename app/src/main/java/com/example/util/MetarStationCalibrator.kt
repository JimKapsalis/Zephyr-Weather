package com.example.util

import com.example.network.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ground-truth live airport weather station (METAR) observation fetched from NOAA Aviation Weather Center.
 * Used to gently Cressman-calibrate NWP ensemble forecasts against real thermometers, hygrometers,
 * barometers, and anemometers within 35 km and similar altitude.
 */
data class MetarStationObservation(
    val icaoId: String,
    val distanceKm: Double,
    val stationElevationM: Double,
    val elevationDiffM: Double,
    val tempC: Double?,
    val dewPointC: Double?,
    val relativeHumidity: Int?,
    val windSpeedKmh: Double?,
    val windGustKmh: Double?,
    val windDirectionDeg: Int?,
    val pressureMslHpa: Double?,
    val visibilityMeters: Double?,
    val wxString: String,
    val cressmanWeight: Double,
    val confirmsLiquidRain: Boolean,
    val confirmsSnow: Boolean,
    val confirmsThunderstorm: Boolean,
    val confirmsFog: Boolean,
    val observedAtEpochMs: Long
)

object MetarStationCalibrator {

    private const val CACHE_TTL_MS = 12 * 60 * 1000L
    private const val MAX_OBS_AGE_MS = 95 * 60 * 1000L
    private const val MAX_STATION_DISTANCE_KM = 35.0
    private const val MAX_ELEVATION_DIFF_M = 320.0
    private const val MAX_CRESSMAN_WEIGHT = 0.42
    private const val ENVIRONMENTAL_LAPSE_C_PER_M = 0.0065

    private data class CacheEntry(
        val fetchedAtMs: Long,
        val observation: MetarStationObservation?
    )

    private val stationCache = ConcurrentHashMap<String, CacheEntry>()

    fun trimMemoryCaches() {
        val now = System.currentTimeMillis()
        stationCache.entries.removeIf { (now - it.value.fetchedAtMs) > CACHE_TTL_MS }
    }

    fun clearMemoryCaches() {
        stationCache.clear()
    }

    /**
     * Queries NOAA Aviation Weather Center's free, zero-key public METAR JSON API within a ~0.42° bounding box
     * around ([latitude], [longitude]) and selects the highest-confidence fresh ground station.
     *
     * Returns null safely on timeout, network failure, or when no suitable nearby station exists
     * (e.g. high mountain villages far above lowland airports).
     */
    suspend fun fetchNearestLiveMetar(
        latitude: Double,
        longitude: Double,
        targetElevationM: Double
    ): MetarStationObservation? = withContext(Dispatchers.IO) {
        val cacheKey = String.format(
            Locale.US,
            "%.2f_%.2f_%d",
            latitude,
            longitude,
            (targetElevationM / 50.0).roundToInt() * 50
        )
        val nowMs = System.currentTimeMillis()
        stationCache[cacheKey]?.takeIf { (nowMs - it.fetchedAtMs) < CACHE_TTL_MS }?.let {
            return@withContext it.observation
        }

        val observation = runCatching {
            val dLat = 0.38
            val cosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.25)
            val dLon = (0.38 / cosLat).coerceAtMost(1.2)
            val minLat = (latitude - dLat).coerceIn(-89.5, 89.5)
            val maxLat = (latitude + dLat).coerceIn(-89.5, 89.5)
            val minLon = (longitude - dLon).coerceIn(-179.9, 179.9)
            val maxLon = (longitude + dLon).coerceIn(-179.9, 179.9)

            val url = String.format(
                Locale.US,
                "https://aviationweather.gov/api/data/metar?bbox=%.3f,%.3f,%.3f,%.3f&format=json&hours=2",
                minLat,
                minLon,
                maxLat,
                maxLon
            )
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "ZephyrWeatherAndroid/1.5.3.1")
                .build()

            NetworkModule.sharedOkHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val body = response.body?.string()?.trim().orEmpty()
                if (body.isEmpty() || body == "[]" || !body.startsWith("[")) return@runCatching null
                parseBestStation(
                    jsonArray = JSONArray(body),
                    targetLat = latitude,
                    targetLon = longitude,
                    targetElevationM = targetElevationM,
                    nowMs = nowMs
                )
            }
        }.getOrNull()

        if (stationCache.size >= 24) {
            trimMemoryCaches()
            if (stationCache.size >= 24) stationCache.clear()
        }
        stationCache[cacheKey] = CacheEntry(fetchedAtMs = nowMs, observation = observation)
        observation
    }

    internal fun parseBestStation(
        jsonArray: JSONArray,
        targetLat: Double,
        targetLon: Double,
        targetElevationM: Double,
        nowMs: Long
    ): MetarStationObservation? {
        var best: MetarStationObservation? = null
        var bestScore = -1.0

        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.optJSONObject(i) ?: continue
            val icao = obj.optString("icaoId", "").trim()
            if (icao.length < 3) continue

            val stLat = obj.optDouble("lat", Double.NaN)
            val stLon = obj.optDouble("lon", Double.NaN)
            if (!stLat.isFinite() || !stLon.isFinite()) continue

            val obsEpochSec = obj.optLong("obsTime", 0L)
            val obsEpochMs = if (obsEpochSec > 1_000_000_000L) obsEpochSec * 1000L else nowMs
            val ageMs = (nowMs - obsEpochMs).coerceAtLeast(0L)
            if (ageMs > MAX_OBS_AGE_MS) continue

            val distKm = haversineKm(targetLat, targetLon, stLat, stLon)
            if (distKm > MAX_STATION_DISTANCE_KM) continue

            val stationElevM = obj.optDouble("elev", Double.NaN)
                .takeIf { it.isFinite() && it >= -100.0 && it <= 5500.0 }
                ?: targetElevationM
            val elevDiffM = abs(targetElevationM - stationElevM)
            if (elevDiffM > MAX_ELEVATION_DIFF_M) continue

            val rawTempC = obj.optDouble("temp", Double.NaN)
                .takeIf { it.isFinite() && it in -65.0..60.0 }
            val rawDewpC = obj.optDouble("dewp", Double.NaN)
                .takeIf { it.isFinite() && it in -75.0..45.0 }
            if (rawTempC == null && !obj.has("altim") && !obj.has("wspd")) continue

            // Standard environmental lapse-rate height adjustment from station altitude to city altitude
            val lapseAdjC = -(targetElevationM - stationElevM) * ENVIRONMENTAL_LAPSE_C_PER_M
            val adjustedTempC = rawTempC?.let { (it + lapseAdjC).coerceIn(-65.0, 60.0) }
            val adjustedDewpC = rawDewpC?.let { rawD ->
                val shifted = rawD + lapseAdjC * 0.85
                if (adjustedTempC != null) shifted.coerceAtMost(adjustedTempC) else shifted
            }

            // Compute exact relative humidity from measured thermometer & hygrometer (Magnus-Tetens)
            val measuredRh = if (rawTempC != null && rawDewpC != null) {
                val es = exp((17.625 * rawTempC) / (243.04 + rawTempC))
                val e = exp((17.625 * rawDewpC) / (243.04 + rawDewpC))
                ((e / es) * 100.0).roundToInt().coerceIn(5, 100)
            } else {
                null
            }

            // METAR wind speed is in knots (1 kt = 1.852 km/h)
            val windKmh = obj.optDouble("wspd", Double.NaN)
                .takeIf { it.isFinite() && it >= 0.0 && it <= 200.0 }
                ?.let { it * 1.852 }
            val gustKmh = obj.optDouble("wgst", Double.NaN)
                .takeIf { it.isFinite() && it >= 0.0 && it <= 250.0 }
                ?.let { it * 1.852 }
            val windDirRaw = obj.opt("wdir")
            val windDirDeg = when (windDirRaw) {
                is Number -> windDirRaw.toInt().takeIf { it in 0..360 }?.let { it % 360 }
                is String -> windDirRaw.toIntOrNull()?.takeIf { it in 0..360 }?.let { it % 360 }
                else -> null
            }

            // Aviation Weather API returns `altim` in hPa (standard QNH MSL pressure)
            val pressureHpa = obj.optDouble("altim", Double.NaN)
                .takeIf { it.isFinite() && it in 880.0..1075.0 }

            // `visib` may be numeric statute miles or "10+"
            val visMeters = parseVisibilityMeters(obj.opt("visib"))

            val wx = obj.optString("wxString", "").trim().uppercase(Locale.US)
            val closeEnoughForWx = distKm <= 18.0 && elevDiffM <= 240.0
            val confirmsThunder = closeEnoughForWx && wx.contains("TS")
            val confirmsSnow = closeEnoughForWx && (wx.contains("SN") || wx.contains("SG") || wx.contains("PL") || wx.contains("GR"))
            val confirmsRain = closeEnoughForWx && (wx.contains("RA") || wx.contains("DZ") || wx.contains("SH"))
            val confirmsFog = closeEnoughForWx && (wx.contains("FG") || wx.contains("BR"))

            // Cressman spatial + altitude + freshness weight:
            // Smoothly decays from MAX_CRESSMAN_WEIGHT (at 0 km, 0 m diff) to 0 at 35 km or 320 m diff.
            val distFactor = ((MAX_STATION_DISTANCE_KM * MAX_STATION_DISTANCE_KM - distKm * distKm) /
                (MAX_STATION_DISTANCE_KM * MAX_STATION_DISTANCE_KM + distKm * distKm)).coerceIn(0.0, 1.0)
            val elevFactor = (1.0 - (elevDiffM / MAX_ELEVATION_DIFF_M)).coerceIn(0.0, 1.0)
            val ageFactor = (1.0 - (ageMs.toDouble() / MAX_OBS_AGE_MS) * 0.45).coerceIn(0.45, 1.0)
            val weight = (MAX_CRESSMAN_WEIGHT * distFactor * elevFactor * ageFactor).coerceIn(0.0, MAX_CRESSMAN_WEIGHT)
            if (weight < 0.05) continue

            val score = weight + if (adjustedTempC != null) 0.25 else 0.0
            if (score > bestScore) {
                bestScore = score
                best = MetarStationObservation(
                    icaoId = icao,
                    distanceKm = distKm,
                    stationElevationM = stationElevM,
                    elevationDiffM = elevDiffM,
                    tempC = adjustedTempC,
                    dewPointC = adjustedDewpC,
                    relativeHumidity = measuredRh,
                    windSpeedKmh = windKmh,
                    windGustKmh = gustKmh,
                    windDirectionDeg = windDirDeg,
                    pressureMslHpa = pressureHpa,
                    visibilityMeters = visMeters,
                    wxString = wx,
                    cressmanWeight = weight,
                    confirmsLiquidRain = confirmsRain,
                    confirmsSnow = confirmsSnow,
                    confirmsThunderstorm = confirmsThunder,
                    confirmsFog = confirmsFog,
                    observedAtEpochMs = obsEpochMs
                )
            }
        }
        return best
    }

    private fun parseVisibilityMeters(raw: Any?): Double? {
        val miles = when (raw) {
            is Number -> raw.toDouble()
            is String -> raw.trim().removeSuffix("+").toDoubleOrNull()
            else -> null
        } ?: return null
        if (!miles.isFinite() || miles <= 0.0) return null
        return (miles * 1609.34).coerceIn(100.0, 40_000.0)
    }

    internal fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return r * c
    }
}
