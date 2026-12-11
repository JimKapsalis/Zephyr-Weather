package com.example.data

import com.example.BuildConfig
import com.example.network.WindyWebcamApiService
import com.example.network.WindyWebcamDto
import com.example.network.WindyWebcamNetwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    val lastUpdatedLabel: String
)

sealed class TownWebcamsUiState {
    data object Idle : TownWebcamsUiState()
    data class Loading(val cityName: String) : TownWebcamsUiState()
    data class Ready(
        val cityName: String,
        val latitude: Double,
        val longitude: Double,
        val radiusKm: Int,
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
 * Fetches real nearby live town webcams via Windy Webcams API v3.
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

    private val memoryCache = ConcurrentHashMap<String, CachedWebcamBatch>()

    fun isApiKeyConfigured(): Boolean {
        val key = apiKeyProvider().trim()
        return key.isNotEmpty() &&
            !key.equals("placeholder", ignoreCase = true) &&
            !key.startsWith("WINDY_WEBCAMS_API_KEY", ignoreCase = true)
    }

    suspend fun fetchNearbyWebcams(
        cityName: String,
        latitude: Double,
        longitude: Double,
        languageCode: String = "en",
        forceRefresh: Boolean = false
    ): TownWebcamsUiState = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured()) {
            return@withContext TownWebcamsUiState.ApiKeyNotConfigured(
                cityName = cityName,
                latitude = latitude,
                longitude = longitude
            )
        }

        val cacheKey = buildCacheKey(latitude, longitude, languageCode)
        if (!forceRefresh) {
            val cached = memoryCache[cacheKey]
            if (cached != null && System.currentTimeMillis() - cached.fetchedAtMs <= CACHE_TTL_MS) {
                return@withContext cached.state.copy(cityName = cityName)
            }
        }

        val apiKey = apiKeyProvider().trim()
        val lang = if (languageCode.equals("el", ignoreCase = true)) "el" else "en"

        runCatching {
            // Query local 50 km town radius first; expand to 120 km if no nearby cameras are indexed
            var searchRadiusKm = PRIMARY_RADIUS_KM
            var rawList = queryWindyRadius(apiKey, latitude, longitude, searchRadiusKm, lang)
            if (rawList.isEmpty()) {
                searchRadiusKm = EXPANDED_RADIUS_KM
                rawList = queryWindyRadius(apiKey, latitude, longitude, searchRadiusKm, lang)
            }

            val mapped = rawList
                .mapNotNull { dto -> mapDtoToWebcam(dto, latitude, longitude) }
                .sortedWith(
                    compareByDescending<TownWebcam> { it.isActive }
                        .thenBy { it.distanceKm }
                )
                .take(10)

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
                    cameras = mapped,
                    fetchedAtMs = now
                )
                memoryCache[cacheKey] = CachedWebcamBatch(ready, now)
                ready
            }
        }.getOrElse { error ->
            TownWebcamsUiState.Error(
                cityName = cityName,
                latitude = latitude,
                longitude = longitude,
                message = error.localizedMessage ?: "Unable to load nearby cameras"
            )
        }
    }

    private suspend fun queryWindyRadius(
        apiKey: String,
        lat: Double,
        lon: Double,
        radiusKm: Int,
        lang: String
    ): List<WindyWebcamDto> {
        val nearbyParam = String.format(Locale.US, "%.4f,%.4f,%d", lat, lon, radiusKm)
        val response = apiService.getNearbyWebcams(
            apiKey = apiKey,
            nearby = nearbyParam,
            include = "images,location,player,urls",
            limit = 12,
            lang = lang
        )
        return response.webcams ?: response.result?.webcams ?: emptyList()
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
            ?: dto.images?.daylight?.preview?.takeIf { it.isNotBlank() }
            ?: return null
        val full = dto.images?.current?.full?.takeIf { it.isNotBlank() }
            ?: preview
        val daylight = dto.images?.daylight?.full?.takeIf { it.isNotBlank() }
            ?: dto.images?.daylight?.preview?.takeIf { it.isNotBlank() }
        val camLat = dto.location?.latitude ?: originLat
        val camLon = dto.location?.longitude ?: originLon
        val distanceKm = haversineDistanceKm(originLat, originLon, camLat, camLon)
        val rawUpdated = dto.lastUpdatedOn ?: dto.updatedAt ?: ""
        val formattedTime = extractShortTimeLabel(rawUpdated)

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
            lastUpdatedLabel = formattedTime
        )
    }

    companion object {
        private const val PRIMARY_RADIUS_KM = 50
        private const val EXPANDED_RADIUS_KM = 120
        private const val CACHE_TTL_MS = 7 * 60 * 1000L

        fun buildWindyMapUrl(latitude: Double, longitude: Double, zoom: Int = 10): String {
            val safeZoom = zoom.coerceIn(5, 14)
            return String.format(Locale.US, "https://www.windy.com/?webcams,%.4f,%.4f,%d", latitude, longitude, safeZoom)
        }

        fun buildCacheKey(latitude: Double, longitude: Double, languageCode: String): String {
            val snappedLat = (latitude * 50.0).roundToInt() / 50.0
            val snappedLon = (longitude * 50.0).roundToInt() / 50.0
            return String.format(Locale.US, "%.2f_%.2f_%s", snappedLat, snappedLon, languageCode.lowercase(Locale.US))
        }

        fun haversineDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2.0) * sin(dLon / 2.0)
            val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
            return r * c
        }

        private fun extractShortTimeLabel(isoTimestamp: String): String {
            val tIndex = isoTimestamp.indexOf('T')
            if (tIndex in 0 until isoTimestamp.length - 5) {
                return isoTimestamp.substring(tIndex + 1, tIndex + 6) + " UTC"
            }
            return ""
        }
    }
}
