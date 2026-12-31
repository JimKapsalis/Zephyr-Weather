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
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ground-truth live airport weather station (METAR) observation fetched from NOAA Aviation Weather Center.
 *
 * v1.60 Multi-Station Fusion:
 * Combines up to 3 closest fresh aviation stations within 45 km & 350 m altitude difference using
 * Cressman spatial + elevation + freshness weighting and single-pass ISA lapse-rate normalization
 * (eliminating thermal outliers from isolated runway microclimates).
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
    val observedAtEpochMs: Long,
    val stationName: String = "",
    val rawTempC: Double? = tempC,
    val stationCount: Int = 1,
    val contributingIcaos: List<String> = listOf(icaoId)
)

object MetarStationCalibrator {

    private const val CACHE_TTL_MS = 12 * 60 * 1000L
    private const val MAX_OBS_AGE_MS = 95 * 60 * 1000L
    private const val MAX_STATION_DISTANCE_KM = 45.0
    private const val MAX_ELEVATION_DIFF_M = 350.0
    private const val MAX_CRESSMAN_WEIGHT = 0.45
    private const val ENVIRONMENTAL_LAPSE_C_PER_M = 0.0065
    private const val MAX_STATIONS_TO_FUSE = 3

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
     * Queries NOAA Aviation Weather Center's free, zero-key public METAR JSON API within a ~0.46° bounding box
     * around ([latitude], [longitude]) and fuses up to 3 closest fresh ground stations.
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
            val dLat = 0.46
            val cosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.25)
            val dLon = (0.46 / cosLat).coerceAtMost(1.4)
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
                .header("User-Agent", "ZephyrWeatherAndroid/1.60")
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
        // Deduplicate by ICAO, keeping the freshest observation for each airport station
        val bestPerIcao = LinkedHashMap<String, Pair<Double, MetarStationObservation>>()

        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.optJSONObject(i) ?: continue
            val icao = obj.optString("icaoId", "").trim().uppercase(Locale.US)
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

            // Single-pass ISA environmental lapse-rate height adjustment (clamped to ±2.2°C for inversion safety)
            val lapseAdjC = (-(targetElevationM - stationElevM) * ENVIRONMENTAL_LAPSE_C_PER_M)
                .coerceIn(-2.2, 2.2)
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
            val stationName = obj.optString("name", "").trim()

            val wx = obj.optString("wxString", "").trim().uppercase(Locale.US)
            val closeEnoughForWx = distKm <= 22.0 && elevDiffM <= 260.0
            val confirmsThunder = closeEnoughForWx && wx.contains("TS")
            val confirmsSnow = closeEnoughForWx && (wx.contains("SN") || wx.contains("SG") || wx.contains("PL") || wx.contains("GR"))
            val confirmsRain = closeEnoughForWx && (wx.contains("RA") || wx.contains("DZ") || wx.contains("SH"))
            val confirmsFog = closeEnoughForWx && (wx.contains("FG") || wx.contains("BR"))

            // Cressman spatial + altitude + freshness weight:
            val distFactor = ((MAX_STATION_DISTANCE_KM * MAX_STATION_DISTANCE_KM - distKm * distKm) /
                (MAX_STATION_DISTANCE_KM * MAX_STATION_DISTANCE_KM + distKm * distKm)).coerceIn(0.0, 1.0)
            val elevFactor = (1.0 - (elevDiffM / MAX_ELEVATION_DIFF_M)).coerceIn(0.0, 1.0)
            val ageFactor = (1.0 - (ageMs.toDouble() / MAX_OBS_AGE_MS) * 0.45).coerceIn(0.45, 1.0)
            val weight = (MAX_CRESSMAN_WEIGHT * distFactor * elevFactor * ageFactor).coerceIn(0.0, MAX_CRESSMAN_WEIGHT)
            if (weight < 0.05) continue

            val score = weight + if (adjustedTempC != null) 0.25 else 0.0
            val candidate = MetarStationObservation(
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
                observedAtEpochMs = obsEpochMs,
                stationName = stationName,
                rawTempC = rawTempC,
                stationCount = 1,
                contributingIcaos = listOf(icao)
            )
            val existing = bestPerIcao[icao]
            if (existing == null || obsEpochMs > existing.second.observedAtEpochMs ||
                (obsEpochMs == existing.second.observedAtEpochMs && score > existing.first)
            ) {
                bestPerIcao[icao] = score to candidate
            }
        }

        if (bestPerIcao.isEmpty()) return null
        val ranked = bestPerIcao.values
            .sortedByDescending { it.first }
            .map { it.second }
            .take(MAX_STATIONS_TO_FUSE)

        val primary = ranked.first()
        if (ranked.size == 1) return primary

        // Multi-station Cressman fusion with median outlier rejection for temperature & dew point
        val fusedTempC = fuseScalarWithOutlierFilter(
            samples = ranked.mapNotNull { st -> st.tempC?.let { it to st.cressmanWeight } },
            outlierThreshold = 4.5
        )
        val fusedDewpC = fuseScalarWithOutlierFilter(
            samples = ranked.mapNotNull { st -> st.dewPointC?.let { it to st.cressmanWeight } },
            outlierThreshold = 5.0
        )?.let { d -> if (fusedTempC != null) d.coerceAtMost(fusedTempC) else d }

        val fusedRh = if (fusedTempC != null && fusedDewpC != null) {
            val es = exp((17.625 * fusedTempC) / (243.04 + fusedTempC))
            val e = exp((17.625 * fusedDewpC) / (243.04 + fusedDewpC))
            ((e / es) * 100.0).roundToInt().coerceIn(5, 100)
        } else {
            fuseScalarWithOutlierFilter(
                samples = ranked.mapNotNull { st -> st.relativeHumidity?.let { it.toDouble() to st.cressmanWeight } },
                outlierThreshold = 20.0
            )?.roundToInt()?.coerceIn(5, 100)
        }

        val fusedWindKmh = fuseScalarWithOutlierFilter(
            samples = ranked.mapNotNull { st -> st.windSpeedKmh?.let { it to st.cressmanWeight } },
            outlierThreshold = 14.0
        )
        val fusedGustKmh = fuseScalarWithOutlierFilter(
            samples = ranked.mapNotNull { st -> st.windGustKmh?.let { it to st.cressmanWeight } },
            outlierThreshold = 18.0
        )
        val fusedPressureHpa = fuseScalarWithOutlierFilter(
            samples = ranked.mapNotNull { st -> st.pressureMslHpa?.let { it to st.cressmanWeight } },
            outlierThreshold = 6.0
        )
        val fusedVisMeters = fuseScalarWithOutlierFilter(
            samples = ranked.mapNotNull { st -> st.visibilityMeters?.let { it to st.cressmanWeight } },
            outlierThreshold = 8000.0
        )

        // Circular vector blend for wind direction across stations
        val windDirSamples = ranked.mapNotNull { st -> st.windDirectionDeg?.let { it to st.cressmanWeight } }
        val fusedWindDir = if (windDirSamples.isEmpty()) {
            primary.windDirectionDeg
        } else {
            var sumSin = 0.0
            var sumCos = 0.0
            for ((deg, w) in windDirSamples) {
                val rad = Math.toRadians(deg.toDouble())
                sumSin += sin(rad) * w
                sumCos += cos(rad) * w
            }
            ((Math.toDegrees(atan2(sumSin, sumCos)).roundToInt() % 360) + 360) % 360
        }

        // Combined confidence weight increases modestly when multiple independent nearby stations corroborate
        val secondarySupport = ranked.drop(1).sumOf { it.cressmanWeight } * 0.25
        val combinedWeight = (primary.cressmanWeight + secondarySupport).coerceIn(0.05, MAX_CRESSMAN_WEIGHT)

        return primary.copy(
            tempC = fusedTempC ?: primary.tempC,
            dewPointC = fusedDewpC ?: primary.dewPointC,
            relativeHumidity = fusedRh ?: primary.relativeHumidity,
            windSpeedKmh = fusedWindKmh ?: primary.windSpeedKmh,
            windGustKmh = fusedGustKmh ?: primary.windGustKmh,
            windDirectionDeg = fusedWindDir,
            pressureMslHpa = fusedPressureHpa ?: primary.pressureMslHpa,
            visibilityMeters = fusedVisMeters ?: primary.visibilityMeters,
            cressmanWeight = combinedWeight,
            confirmsLiquidRain = ranked.any { it.confirmsLiquidRain },
            confirmsSnow = ranked.any { it.confirmsSnow },
            confirmsThunderstorm = ranked.any { it.confirmsThunderstorm },
            confirmsFog = ranked.any { it.confirmsFog },
            stationCount = ranked.size,
            contributingIcaos = ranked.map { it.icaoId }
        )
    }

    private fun fuseScalarWithOutlierFilter(
        samples: List<Pair<Double, Double>>,
        outlierThreshold: Double
    ): Double? {
        if (samples.isEmpty()) return null
        if (samples.size == 1) return samples.first().first
        val sorted = samples.map { it.first }.sorted()
        val median = if (sorted.size % 2 == 1) {
            sorted[sorted.size / 2]
        } else {
            (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        }
        var sum = 0.0
        var totalW = 0.0
        for ((value, baseW) in samples) {
            val dev = abs(value - median)
            val damp = if (dev > outlierThreshold) {
                1.0 / (1.0 + (dev - outlierThreshold) * 0.85)
            } else {
                1.0
            }
            val w = baseW * damp
            sum += value * w
            totalW += w
        }
        return if (totalW > 0.0) sum / totalW else median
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
