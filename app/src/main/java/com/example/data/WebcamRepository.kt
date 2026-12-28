package com.example.data

import com.example.BuildConfig
import com.example.network.WindyWebcamApiService
import com.example.network.WindyWebcamDto
import com.example.network.WindyWebcamNetwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class TownWebcam(
    val id: String,
    val title: String,
    val city: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val distanceKm: Double,
    val isActive: Boolean,
    val previewImageUrl: String,
    val fullImageUrl: String,
    val daylightImageUrl: String?,
    val playerUrl: String?,
    val detailUrl: String,
    val lastUpdatedLabel: String,
    val lastUpdatedEpochMs: Long? = null
)

sealed class TownWebcamsUiState {
    data object Idle : TownWebcamsUiState()
    data class Loading(val cityName: String) : TownWebcamsUiState()
    data class Ready(
        val cityName: String,
        val latitude: Double,
        val longitude: Double,
        val radiusKm: Int,
        val totalAvailable: Int,
        val cameras: List<TownWebcam>,
        val fetchedAtMs: Long
    ) : TownWebcamsUiState()

    data class Empty(
        val cityName: String,
        val latitude: Double,
        val longitude: Double
    ) : TownWebcamsUiState()

    data class ApiKeyNotConfigured(
        val cityName: String,
        val latitude: Double,
        val longitude: Double
    ) : TownWebcamsUiState()

    data class Error(
        val cityName: String,
        val latitude: Double,
        val longitude: Double,
        val message: String
    ) : TownWebcamsUiState()
}

/**
 * Fetches ALL real nearby live town & community webcams via Windy Webcams API v3.
 * Supports selectable radius up to 250 km and multi-page pagination (50 per page, up to 250 cameras).
 * Automatically respects the 10-minute free-tier token expiration by caching for 7 minutes max.
 */
class WebcamRepository(
    private val apiService: WindyWebcamApiService = WindyWebcamNetwork.service,
    private val apiKeyProvider: () -> String = { BuildConfig.WINDY_WEBCAMS_API_KEY }
) {
    private data class CachedWebcamBatch(
        val state: TownWebcamsUiState.Ready,
        val fetchedAtMs: Long
    )

    private data class PaginatedWindyResult(
        val totalAvailable: Int,
        val rawDtos: List<WindyWebcamDto>
    )

    private val memoryCache = ConcurrentHashMap<String, CachedWebcamBatch>()

    fun isApiKeyConfigured(): Boolean {
        val key = sanitizeApiKey(apiKeyProvider())
        return key.isNotEmpty() &&
            !key.equals("placeholder", ignoreCase = true) &&
            !key.equals("your_api_key_here", ignoreCase = true) &&
            !key.startsWith("WINDY_WEBCAMS_API_KEY", ignoreCase = true) &&
            !key.startsWith("WINDY_API_KEY", ignoreCase = true)
    }

    suspend fun fetchNearbyWebcams(
        cityName: String,
        latitude: Double,
        longitude: Double,
        languageCode: String = "en",
        requestedRadiusKm: Int = DEFAULT_RADIUS_KM,
        forceRefresh: Boolean = false
    ): TownWebcamsUiState = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext TownWebcamsUiState.ApiKeyNotConfigured(
                cityName = cityName,
                latitude = latitude,
                longitude = longitude
            )
        }

        val clampedRadiusKm = requestedRadiusKm.coerceIn(10, MAX_RADIUS_KM)
        val cacheKey = buildCacheKey(latitude, longitude, languageCode, clampedRadiusKm)
        if (!forceRefresh) {
            val cached = memoryCache[cacheKey]
            if (cached != null && System.currentTimeMillis() - cached.fetchedAtMs <= CACHE_TTL_MS) {
                return@withContext cached.state.copy(cityName = cityName)
            }
        }

        val apiKey = sanitizeApiKey(apiKeyProvider())
        val lang = if (languageCode.equals("el", ignoreCase = true)) "el" else "en"

        runCatching {
            // Query requested radius first; automatically expand up to 250 km if no cameras exist closer
            var searchRadiusKm = clampedRadiusKm
            var pageResult = queryAllWindyPagesInRadius(apiKey, latitude, longitude, searchRadiusKm, lang)
            if (pageResult.rawDtos.isEmpty() && searchRadiusKm < EXPANDED_RADIUS_KM) {
                searchRadiusKm = EXPANDED_RADIUS_KM
                pageResult = queryAllWindyPagesInRadius(apiKey, latitude, longitude, searchRadiusKm, lang)
            }
            if (pageResult.rawDtos.isEmpty() && searchRadiusKm < MAX_RADIUS_KM) {
                searchRadiusKm = MAX_RADIUS_KM
                pageResult = queryAllWindyPagesInRadius(apiKey, latitude, longitude, searchRadiusKm, lang)
            }

            val dedupedById = LinkedHashMap<String, TownWebcam>(pageResult.rawDtos.size)
            for (dto in pageResult.rawDtos) {
                val mappedCam = mapDtoToWebcam(dto, latitude, longitude) ?: continue
                if (!dedupedById.containsKey(mappedCam.id)) {
                    dedupedById[mappedCam.id] = mappedCam
                }
            }

            val mapped = dedupedById.values
                .sortedWith(
                    compareByDescending<TownWebcam> { it.isActive }
                        .thenBy { it.distanceKm }
                )

            if (mapped.isEmpty()) {
                TownWebcamsUiState.Empty(
                    cityName = cityName,
                    latitude = latitude,
                    longitude = longitude
                )
            } else {
                val now = System.currentTimeMillis()
                val ready = TownWebcamsUiState.Ready(
                    cityName = cityName,
                    latitude = latitude,
                    longitude = longitude,
                    radiusKm = searchRadiusKm,
                    totalAvailable = maxOf(pageResult.totalAvailable, mapped.size),
                    cameras = mapped,
                    fetchedAtMs = now
                )
                if (memoryCache.size >= 32) {
                    val expiryCutoff = now - CACHE_TTL_MS
                    memoryCache.entries.removeIf { it.value.fetchedAtMs < expiryCutoff }
                    if (memoryCache.size >= 32) {
                        val oldestKey = memoryCache.entries.minByOrNull { it.value.fetchedAtMs }?.key
                        if (oldestKey != null) memoryCache.remove(oldestKey)
                    }
                }
                memoryCache[cacheKey] = CachedWebcamBatch(ready, now)
                ready
            }
        }.getOrElse { error ->
            val httpCode = (error as? retrofit2.HttpException)?.code()
            val friendlyMessage = when (httpCode) {
                401, 403 -> "Windy API key was rejected (HTTP $httpCode). Verify WINDY_WEBCAMS_API_KEY."
                429 -> "Windy Webcams rate limit reached (HTTP 429). Please try again shortly."
                400, 404, 422 -> "Windy Webcams query was rejected (HTTP $httpCode). Tap Retry to refresh."
                else -> error.localizedMessage ?: "Unable to load nearby cameras"
            }
            TownWebcamsUiState.Error(
                cityName = cityName,
                latitude = latitude,
                longitude = longitude,
                message = friendlyMessage
            )
        }
    }

    private suspend fun queryAllWindyPagesInRadius(
        apiKey: String,
        lat: Double,
        lon: Double,
        radiusKm: Int,
        lang: String
    ): PaginatedWindyResult {
        val nearbyParam = String.format(Locale.US, "%.4f,%.4f,%d", lat, lon, radiusKm)
        val collected = mutableListOf<WindyWebcamDto>()
        var offset = 0
        var reportedTotal = 0

        for (pageIndex in 0 until MAX_PAGES_PER_QUERY) {
            val response = try {
                apiService.getNearbyWebcams(
                    apiKey = apiKey,
                    nearby = nearbyParam,
                    include = "images,location,player,urls",
                    limit = PAGE_SIZE,
                    offset = offset,
                    lang = lang
                )
            } catch (httpError: retrofit2.HttpException) {
                if (httpError.code() == 400 || httpError.code() == 422) {
                    // Retry with minimal compatible include set for restricted or legacy keys
                    try {
                        apiService.getNearbyWebcams(
                            apiKey = apiKey,
                            nearby = nearbyParam,
                            include = "images,location,urls",
                            limit = PAGE_SIZE,
                            offset = offset,
                            lang = null
                        )
                    } catch (retryError: retrofit2.HttpException) {
                        if (retryError.code() == 400 || retryError.code() == 422) {
                            apiService.getNearbyWebcams(
                                apiKey = apiKey,
                                nearby = nearbyParam,
                                include = "images,location",
                                limit = PAGE_SIZE.coerceAtMost(50),
                                offset = offset,
                                lang = null
                            )
                        } else {
                            throw retryError
                        }
                    }
                } else {
                    throw httpError
                }
            }
            val batch = response.webcams ?: response.result?.webcams ?: emptyList()
            val responseTotal = response.total ?: response.result?.total ?: batch.size
            if (pageIndex == 0) {
                reportedTotal = responseTotal
            }
            if (batch.isEmpty()) break
            collected.addAll(batch)
            offset += batch.size

            // Stop once we have retrieved all available webcams in this radius or hit our safe memory cap
            if (batch.size < PAGE_SIZE || collected.size >= reportedTotal || collected.size >= MAX_CAMERAS_PER_QUERY) {
                break
            }
        }
        return PaginatedWindyResult(
            totalAvailable = maxOf(reportedTotal, collected.size),
            rawDtos = collected
        )
    }

    internal fun mapDtoToWebcam(
        dto: WindyWebcamDto,
        originLat: Double,
        originLon: Double
    ): TownWebcam? {
        val id = dto.webcamId?.takeIf { it.isNotBlank() }
            ?: dto.id?.takeIf { it.isNotBlank() }
            ?: return null
        val preview = dto.images?.current?.preview?.takeIf { it.isNotBlank() }
            ?: dto.images?.current?.full?.takeIf { it.isNotBlank() }
            ?: dto.images?.current?.toDay?.takeIf { it.isNotBlank() }
            ?: dto.images?.current?.thumbnail?.takeIf { it.isNotBlank() }
            ?: dto.images?.daylight?.preview?.takeIf { it.isNotBlank() }
            ?: dto.images?.daylight?.full?.takeIf { it.isNotBlank() }
            ?: dto.images?.current?.icon?.takeIf { it.isNotBlank() }
            ?: return null
        val full = dto.images?.current?.full?.takeIf { it.isNotBlank() }
            ?: dto.images?.current?.preview?.takeIf { it.isNotBlank() }
            ?: preview
        val daylight = dto.images?.daylight?.full?.takeIf { it.isNotBlank() }
            ?: dto.images?.daylight?.preview?.takeIf { it.isNotBlank() }
            ?: dto.images?.current?.toDay?.takeIf { it.isNotBlank() }
        val camLat = dto.location?.latitude ?: originLat
        val camLon = dto.location?.longitude ?: originLon
        val distanceKm = haversineDistanceKm(originLat, originLon, camLat, camLon)
        val rawUpdated = dto.lastUpdatedOn ?: dto.updatedAt ?: ""
        val updatedEpochMs = parseIsoTimestampToEpochMs(rawUpdated)
        val formattedTime = formatLocalTimeLabel(rawUpdated)

        return TownWebcam(
            id = id,
            title = dto.title?.trim()?.takeIf { it.isNotBlank() } ?: "Live Town Camera",
            city = dto.location?.city?.trim().orEmpty(),
            region = dto.location?.region?.trim().orEmpty(),
            country = dto.location?.country?.trim().orEmpty(),
            latitude = camLat,
            longitude = camLon,
            distanceKm = (distanceKm * 10.0).roundToInt() / 10.0,
            isActive = dto.status.equals("active", ignoreCase = true) || dto.status.isNullOrBlank(),
            previewImageUrl = preview,
            fullImageUrl = full,
            daylightImageUrl = daylight,
            playerUrl = dto.player?.live?.takeIf { it.isNotBlank() }
                ?: dto.player?.day?.takeIf { it.isNotBlank() },
            detailUrl = dto.urls?.detail?.takeIf { it.isNotBlank() }
                ?: "https://www.windy.com/webcams/$id",
            lastUpdatedLabel = formattedTime,
            lastUpdatedEpochMs = updatedEpochMs
        )
    }

    companion object {
        const val TOWN_RADIUS_KM = 25
        const val DEFAULT_RADIUS_KM = 75
        const val EXPANDED_RADIUS_KM = 150
        const val MAX_RADIUS_KM = 250
        private const val PAGE_SIZE = 50
        private const val MAX_PAGES_PER_QUERY = 5
        private const val MAX_CAMERAS_PER_QUERY = 250
        private const val CACHE_TTL_MS = 55 * 1000L
        private val LOCAL_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

        fun buildWindyMapUrl(latitude: Double, longitude: Double, zoom: Int = 10): String {
            val safeZoom = zoom.coerceIn(5, 14)
            return String.format(Locale.US, "https://www.windy.com/?webcams,%.4f,%.4f,%d", latitude, longitude, safeZoom)
        }

        fun buildCacheKey(
            latitude: Double,
            longitude: Double,
            languageCode: String,
            radiusKm: Int = DEFAULT_RADIUS_KM
        ): String {
            val snappedLat = (latitude * 50.0).roundToInt() / 50.0
            val snappedLon = (longitude * 50.0).roundToInt() / 50.0
            return String.format(Locale.US, "%.2f_%.2f_%s_%d", snappedLat, snappedLon, languageCode.lowercase(Locale.US), radiusKm)
        }

        fun haversineDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = (sin(dLat / 2.0) * sin(dLat / 2.0) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2.0) * sin(dLon / 2.0)).coerceIn(0.0, 1.0)
            val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
            return r * c
        }

        fun sanitizeApiKey(rawKey: String): String {
            var cleaned = rawKey.replace("\r", "").replace("\n", "").trim()
            if (cleaned.length >= 2 &&
                ((cleaned.startsWith("\"") && cleaned.endsWith("\"")) ||
                    (cleaned.startsWith("'") && cleaned.endsWith("'")))
            ) {
                cleaned = cleaned.substring(1, cleaned.length - 1).trim()
            }
            if (cleaned.startsWith("WINDY_WEBCAMS_API_KEY=", ignoreCase = true) ||
                cleaned.startsWith("WINDY_API_KEY=", ignoreCase = true)
            ) {
                cleaned = cleaned.substringAfter('=').trim()
            }
            if (cleaned.length >= 2 &&
                ((cleaned.startsWith("\"") && cleaned.endsWith("\"")) ||
                    (cleaned.startsWith("'") && cleaned.endsWith("'")))
            ) {
                cleaned = cleaned.substring(1, cleaned.length - 1).trim()
            }
            return cleaned
        }

        fun parseIsoTimestampToEpochMs(isoTimestamp: String): Long? {
            val trimmed = isoTimestamp.trim()
            if (trimmed.isEmpty()) return null
            runCatching { return Instant.parse(trimmed).toEpochMilli() }
            runCatching { return OffsetDateTime.parse(trimmed).toInstant().toEpochMilli() }
            runCatching {
                val normalized = trimmed.replace(' ', 'T')
                return LocalDateTime.parse(normalized).toInstant(ZoneOffset.UTC).toEpochMilli()
            }
            return null
        }

        fun formatLocalTimeLabel(
            isoTimestamp: String,
            zoneId: ZoneId = ZoneId.systemDefault()
        ): String {
            val epochMs = parseIsoTimestampToEpochMs(isoTimestamp)
            if (epochMs != null) {
                return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(LOCAL_TIME_FORMATTER)
            }
            val tIndex = isoTimestamp.indexOf('T')
            if (tIndex in 0 until isoTimestamp.length - 5) {
                return isoTimestamp.substring(tIndex + 1, tIndex + 6)
            }
            return ""
        }

        fun formatEpochToLocalTime(
            epochMs: Long,
            zoneId: ZoneId = ZoneId.systemDefault()
        ): String {
            if (epochMs <= 0L) return ""
            return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(LOCAL_TIME_FORMATTER)
        }

        fun formatCameraFreshnessLabel(
            lastUpdatedEpochMs: Long?,
            fallbackLabel: String,
            isGreek: Boolean,
            nowMs: Long = System.currentTimeMillis(),
            zoneId: ZoneId = ZoneId.systemDefault()
        ): String {
            if (lastUpdatedEpochMs == null || lastUpdatedEpochMs <= 0L) {
                return fallbackLabel
            }
            val localTime = formatEpochToLocalTime(lastUpdatedEpochMs, zoneId)
            val ageMinutes = ((nowMs - lastUpdatedEpochMs).coerceAtLeast(0L) / 60_000L).toInt()
            val relative = when {
                ageMinutes < 1 -> if (isGreek) "μόλις τώρα" else "just now"
                ageMinutes < 60 -> if (isGreek) "πριν $ageMinutes λ." else "${ageMinutes}m ago"
                ageMinutes < 24 * 60 -> {
                    val hours = ageMinutes / 60
                    if (isGreek) "πριν $hours ώ." else "${hours}h ago"
                }
                else -> {
                    val days = ageMinutes / (24 * 60)
                    if (isGreek) "πριν $days ημ." else "${days}d ago"
                }
            }
            return if (localTime.isNotBlank()) "$localTime • $relative" else relative
        }
    }
}
