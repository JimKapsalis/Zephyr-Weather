package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.model.ActivitySuitability
import com.example.model.AirQualityTelemetry
import com.example.model.CityWeatherBundle
import com.example.model.CurrentWeatherTelemetry
import com.example.model.DailyForecastItem
import com.example.model.HourlyForecastItem
import com.example.model.SmartWeatherInsight
import com.example.model.calculateDewPointCelsius
import com.example.network.DailyDto
import com.example.network.GeocodingCityDto
import com.example.network.NetworkModule
import com.example.network.OpenMeteoAirQualityService
import com.example.network.OpenMeteoForecastResponse
import com.example.network.OpenMeteoForecastService
import com.example.network.OpenMeteoGeocodingService
import com.example.network.OpenWeatherMapApiService
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class WeatherRepository(
    private val cityDao: CityDao,
    private val forecastService: OpenMeteoForecastService = NetworkModule.forecastService,
    private val airQualityService: OpenMeteoAirQualityService = NetworkModule.airQualityService,
    private val geocodingService: OpenMeteoGeocodingService = NetworkModule.geocodingService,
    private val geoLocationLookupService: com.example.network.GeoLocationLookupService = NetworkModule.geoLocationLookupService,
    private val openWeatherMapService: OpenWeatherMapApiService = NetworkModule.openWeatherMapService,
    private val diskCache: WeatherBundleDiskCache? = null
) {
    val savedCitiesFlow: Flow<List<SavedCityEntity>> = cityDao.observeAllCities()
        .catch { emit(emptyList()) }

    private val instantPreviewCache = java.util.concurrent.ConcurrentHashMap<String, CityWeatherBundle>()

    fun buildInstantPreviewBundle(
        city: SavedCityEntity,
        provider: com.example.model.WeatherProvider = com.example.model.WeatherProvider.BEST_MATCH
    ): CityWeatherBundle {
        val effectiveTz = resolveEffectiveTimezoneForCity(
            timezoneId = city.timezoneId,
            latitude = city.latitude,
            longitude = city.longitude,
            countryName = city.countryName
        )
        val previewDateKey = formatLiveDateIsoInTimezone(effectiveTz)
        val previewKey = "${city.id}_${provider.id}_${effectiveTz}_${previewDateKey}_${city.cachedTempC}_${city.cachedHighC}_${city.cachedLowC}_${city.cachedWeatherCode}_${city.cachedIsDay}_${city.cachedAqi}_${city.elevationMeters}"
        instantPreviewCache[previewKey]?.let { cached ->
            return cached.copy(
                cityId = city.id,
                cityName = city.name,
                regionName = city.regionName,
                countryName = city.countryName,
                provider = provider
            )
        }
        val defaultAqi = AirQualityTelemetry(
            usAqi = city.cachedAqi,
            europeanAqi = (city.cachedAqi * 0.8).roundToInt(),
            pm25 = 6.2,
            pm10 = 14.0,
            ozone = 56.0,
            nitrogenDioxide = 9.1,
            carbonMonoxide = 180.0
        )
        val built = buildResilientFallbackBundle(city, defaultAqi, provider)
        if (instantPreviewCache.size >= 8) {
            instantPreviewCache.clear()
        }
        instantPreviewCache[previewKey] = built
        return built
    }

    /**
     * Loads the latest REAL live-fetched [CityWeatherBundle] from RAM or persistent disk cache
     * in < 4 ms on [Dispatchers.IO], updating its displayed local clock & sun-arc position to
     * current wall time so app startup renders genuine background-synced weather on frame 1
     * without synthetic preview flashing or blocking network calls.
     */
    suspend fun loadCachedBundleFromDisk(
        city: SavedCityEntity,
        provider: com.example.model.WeatherProvider = com.example.model.WeatherProvider.BEST_MATCH
    ): CityWeatherBundle? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val effectiveCityTz = resolveEffectiveTimezoneForCity(
            timezoneId = city.timezoneId,
            latitude = city.latitude,
            longitude = city.longitude,
            countryName = city.countryName
        )
        val localDateKey = formatLiveDateIsoInTimezone(effectiveCityTz)
        val cacheKey = buildBundleCacheKey(city.id, provider, localDateKey, city.latitude, city.longitude)
        val mem = bundleCache[cacheKey]
        val disk = diskCache?.loadBundle(city.id, provider)
            ?: diskCache?.loadLatestBundleForCity(city.id)

        // Pick whichever snapshot (memory or disk written by background JobService) is fresher
        val freshest = when {
            mem != null && disk != null -> if (disk.fetchedAtEpochMs > mem.fetchedAtEpochMs) disk else mem
            disk != null -> disk
            else -> mem
        } ?: return@withContext null

        if (!isTimezoneGeographicallyPlausible(freshest.timezoneId, city.latitude, city.longitude)) {
            return@withContext null
        }

        val bundleDateKey = formatLiveDateIsoInTimezone(freshest.timezoneId)
        val refreshed = alignBundleToWallClock(freshest, bundleDateKey).copy(
            cityId = city.id,
            cityName = city.name,
            regionName = city.regionName,
            countryName = city.countryName
        )

        if (refreshed.isLiveNetwork &&
            refreshed.daily.firstOrNull()?.dateIso == bundleDateKey &&
            freshest.hourly.indexOfFirst { it.isoTime.startsWith(liveHourPrefixFor(freshest.timezoneId)) } <= 0
        ) {
            bundleCache[cacheKey] = refreshed
        }
        refreshed
    }

    private fun liveHourPrefixFor(timezoneId: String?): String {
        val effectiveTz = TimeZone.getTimeZone(resolveEffectiveTimezoneId(timezoneId))
        return SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.US).apply { timeZone = effectiveTz }
            .format(java.util.Date())
    }

    private fun alignBundleToWallClock(
        bundle: CityWeatherBundle,
        localDateKey: String
    ): CityWeatherBundle {
        val liveClock = formatLiveClockInTimezone(bundle.timezoneId)
        val liveHourPrefix = liveHourPrefixFor(bundle.timezoneId)
        val todayIndex = bundle.daily.indexOfFirst { it.dateIso == localDateKey }
        val alignedDaily = if (todayIndex > 0) {
            bundle.daily.drop(todayIndex).mapIndexed { idx, item ->
                if (idx == 0) item.copy(dayLabel = "Today") else item
            }
        } else {
            bundle.daily
        }
        val hourlyStartIdx = bundle.hourly.indexOfFirst { it.isoTime.startsWith(liveHourPrefix) }
        val alignedHourly = if (hourlyStartIdx > 0) {
            bundle.hourly.drop(hourlyStartIdx).mapIndexed { idx, item ->
                if (idx == 0) item.copy(displayHour = "Now") else item
            }
        } else {
            bundle.hourly
        }
        val todayItem = alignedDaily.firstOrNull()
        val liveSunProgress = if (todayItem != null) {
            computeSunProgress("${localDateKey}T$liveClock", todayItem.sunriseTime, todayItem.sunsetTime)
        } else {
            bundle.sunProgressFraction
        }
        val alignedCurrent = if (todayIndex > 0 && todayItem != null) {
            bundle.current.copy(
                highC = maxOf(todayItem.maxTempC, bundle.current.tempC),
                lowC = minOf(todayItem.minTempC, bundle.current.tempC)
            )
        } else {
            bundle.current
        }
        return bundle.copy(
            currentLocalTimeLabel = liveClock,
            sunProgressFraction = liveSunProgress,
            current = alignedCurrent,
            hourly = alignedHourly,
            daily = alignedDaily
        )
    }

    fun clearCityDiskCache(cityId: Long) {
        diskCache?.clearCity(cityId)
        val prefix = "${cityId}_"
        bundleCache.keys.removeIf { it.startsWith(prefix) }
        instantPreviewCache.keys.removeIf { it.startsWith(prefix) }
    }

    fun pruneExpiredDiskCache() {
        diskCache?.pruneExpired()
    }

    fun findNearestKnownCity(
        lat: Double,
        lon: Double,
        languageCode: String = "en"
    ): Triple<String, String, String>? {
        val isGreek = languageCode.startsWith("el", ignoreCase = true)
        val candidates = if (isGreek) {
            localGreekCityCatalog.map { it.first } + getSuggestedCitiesForSelection()
        } else {
            getSuggestedCitiesForSelection() + localGreekCityCatalog.map { it.first }
        }
        var bestCity: SavedCityEntity? = null
        var bestDistDeg = Double.MAX_VALUE
        for (candidate in candidates) {
            val dLat = candidate.latitude - lat
            val dLon = (candidate.longitude - lon) * cos(Math.toRadians(lat))
            val distDeg = kotlin.math.sqrt(dLat * dLat + dLon * dLon)
            if (distDeg < bestDistDeg) {
                bestDistDeg = distDeg
                bestCity = candidate
            }
        }
        // ~0.25 degrees is roughly 27 km
        if (bestCity != null && bestDistDeg <= 0.25) {
            val localizedName = if (!isGreek && bestCity.id == 258576L) {
                "Larissa"
            } else if (!isGreek && bestCity.id == 2643710L) {
                "Athens"
            } else if (!isGreek && bestCity.id == 734077L) {
                "Thessaloniki"
            } else if (!isGreek && bestCity.id == 251833L) {
                "Volos"
            } else if (!isGreek && bestCity.id == 252661L) {
                "Trikala"
            } else {
                bestCity.name
            }
            return Triple(localizedName, bestCity.regionName, bestCity.countryName)
        }
        return null
    }

    /**
     * Resolves canonical town-level coordinates and elevation so every user in the same city/village
     * (whether added via GPS or search) queries the exact same Open-Meteo grid point and receives identical weather data.
     */
    fun resolveCanonicalCoordinatesAndElevation(
        city: SavedCityEntity
    ): Triple<Double, Double, Double?> {
        val candidates = localGreekCityCatalog.map { it.first } + getSuggestedCitiesForSelection()
        val normalizedTargetName = normalizeGreekSearch(city.name)
        val exactMatch = candidates.firstOrNull { candidate ->
            candidate.id == city.id ||
                normalizeGreekSearch(candidate.name) == normalizedTargetName ||
                areCitiesSameLocation(candidate, city)
        } ?: candidates.minByOrNull { candidate ->
            val dLat = candidate.latitude - city.latitude
            val dLon = (candidate.longitude - city.longitude) * cos(Math.toRadians(city.latitude))
            kotlin.math.sqrt(dLat * dLat + dLon * dLon)
        }?.takeIf { candidate ->
            val dLat = candidate.latitude - city.latitude
            val dLon = (candidate.longitude - city.longitude) * cos(Math.toRadians(city.latitude))
            kotlin.math.sqrt(dLat * dLat + dLon * dLon) <= 0.05
        }

        if (exactMatch != null) {
            return Triple(
                exactMatch.latitude,
                exactMatch.longitude,
                exactMatch.elevationMeters.takeIf { it > 0.0 }
            )
        }
        // Snap unlisted villages/towns to a deterministic 0.02-degree (~2 km) grid with server-side 90m Copernicus DEM elevation
        val snappedLat = (city.latitude * 50.0).roundToInt() / 50.0
        val snappedLon = (city.longitude * 50.0).roundToInt() / 50.0
        return Triple(snappedLat, snappedLon, null)
    }

    suspend fun reverseGeocodeCoordinates(
        lat: Double,
        lon: Double,
        languageCode: String = "en"
    ): Triple<String, String, String>? {
        return runCatching {
            val resp = geoLocationLookupService.reverseGeocode(
                latitude = lat,
                longitude = lon,
                language = languageCode
            )
            val candidates = listOfNotNull(
                resp.locality?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("Dimos ", ignoreCase = true) && !it.startsWith("Δήμος ", ignoreCase = true) },
                resp.city?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("Dimos ", ignoreCase = true) && !it.startsWith("Δήμος ", ignoreCase = true) },
                resp.locality?.trim()?.takeIf { it.isNotBlank() },
                resp.city?.trim()?.takeIf { it.isNotBlank() }
            )
            val sanitizedName = candidates
                .map { sanitizeCityDisplayName(it) }
                .firstOrNull { it.isNotBlank() }

            val nearest = findNearestKnownCity(lat, lon, languageCode)
            val name = sanitizedName ?: nearest?.first ?: return@runCatching null
            if (name.isBlank()) return@runCatching null
            val country = resp.countryName?.trim()?.takeIf { it.isNotBlank() }
                ?: nearest?.third
                ?: ""
            val region = sanitizeCityDisplayName(resp.principalSubdivision?.trim().orEmpty())
                .ifBlank { nearest?.second.orEmpty() }
                .ifBlank { country.ifBlank { "Local" } }
            Triple(name, region, country.ifBlank { region })
        }.getOrElse {
            findNearestKnownCity(lat, lon, languageCode)
        }
    }

    suspend fun detectCurrentCityByIp(languageCode: String = "en"): SavedCityEntity? {
        val primaryIp = runCatching {
            val geo = geoLocationLookupService.detectIpLocation()
            val lat = geo.latitude?.toDoubleOrNull()
            val lon = geo.longitude?.toDoubleOrNull()
            if (lat != null && lon != null && lat.isFinite() && lon.isFinite()) {
                buildIpDetectedCity(
                    lat = lat,
                    lon = lon,
                    rawCity = geo.city,
                    rawRegion = geo.region,
                    rawCountry = geo.country,
                    rawTimezone = geo.timezone,
                    languageCode = languageCode
                )
            } else {
                null
            }
        }.getOrNull()

        if (primaryIp != null) return primaryIp

        return runCatching {
            val backup = geoLocationLookupService.detectIpLocationBackup()
            if (backup.success == false) return@runCatching null
            val lat = backup.latitude ?: return@runCatching null
            val lon = backup.longitude ?: return@runCatching null
            if (!lat.isFinite() || !lon.isFinite()) return@runCatching null
            buildIpDetectedCity(
                lat = lat,
                lon = lon,
                rawCity = backup.city,
                rawRegion = backup.region,
                rawCountry = backup.country,
                rawTimezone = backup.timezone?.id,
                languageCode = languageCode
            )
        }.getOrNull()
    }

    private suspend fun buildIpDetectedCity(
        lat: Double,
        lon: Double,
        rawCity: String?,
        rawRegion: String?,
        rawCountry: String?,
        rawTimezone: String?,
        languageCode: String
    ): SavedCityEntity? {
        if (abs(lat) < 0.01 && abs(lon) < 0.01) return null
        // Reject MaxMind US country-level fallback centroid (37.751, -97.822 in Cheney Reservoir / Ninnescah, KS)
        // and Android Emulator default Googleplex Mountain View coordinates (37.422, -122.084)
        if (lat in 37.65..37.85 && lon in -97.95..-97.70) return null
        if (lat in 37.30..37.50 && lon in -122.25..-121.95) return null

        val sanitizedCity = rawCity?.trim()?.takeIf { it.isNotBlank() }?.let { sanitizeCityDisplayName(it) }?.takeIf { it.isNotBlank() }
        val sanitizedRegion = rawRegion?.trim()?.takeIf { it.isNotBlank() }?.let { sanitizeCityDisplayName(it) }?.takeIf { it.isNotBlank() }
        val cleanCountry = rawCountry?.trim()?.takeIf { it.isNotBlank() }

        val reverse = if (sanitizedCity == null || cleanCountry == null) {
            reverseGeocodeCoordinates(lat, lon, languageCode)
        } else {
            null
        }
        val nearest = findNearestKnownCity(lat, lon, languageCode)

        val cityName = sanitizedCity ?: reverse?.first ?: nearest?.first ?: return null
        if (cityName.contains("Ninnescah", ignoreCase = true) || cityName.contains("Mountain View", ignoreCase = true)) {
            return null
        }
        val countryName = cleanCountry ?: reverse?.third ?: nearest?.third ?: ""
        val regionName = sanitizedRegion ?: reverse?.second ?: nearest?.second ?: countryName.ifBlank { "Local" }
        val effectiveTimezone = rawTimezone?.trim()
            ?.takeIf { isTimezoneGeographicallyPlausible(it, lat, lon) }
            ?.let { resolveEffectiveTimezoneId(it) }
            ?: "auto"

        val resolvedId = resolveCanonicalCityId(cityName, lat, lon)
        return SavedCityEntity(
            id = resolvedId,
            name = cityName,
            regionName = regionName,
            countryName = countryName.ifBlank { regionName },
            latitude = lat,
            longitude = lon,
            elevationMeters = 25.0,
            timezoneId = effectiveTimezone,
            isPinned = true,
            isCurrentGps = true,
            sortOrder = -1
        )
    }

    suspend fun ensureDefaultCitiesSeeded(preferences: WeatherPreferences? = null): List<SavedCityEntity> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val existing = cityDao.getAllCitiesOnce()
                preferences?.markAutoSeededCitiesCleared()
                if (existing.isEmpty()) {
                    return@runCatching emptyList()
                }

                val deletedIds = preferences?.loadDeletedCityIds().orEmpty()
                val deletedNames = preferences?.loadDeletedCityNames().orEmpty()
                val obsoletePresetIds = setOf(9036755L) + deletedIds

                val deduplicated = mutableListOf<SavedCityEntity>()
                for (rawCity in existing) {
                    val isBogusUsCentroid = rawCity.latitude in 37.65..37.85 && rawCity.longitude in -97.95..-97.70
                    val lowerName = rawCity.name.lowercase(Locale.ROOT).trim()

                    if (
                        rawCity.id in obsoletePresetIds ||
                        lowerName in deletedNames ||
                        isBogusUsCentroid ||
                        rawCity.name.contains("Ninnescah", ignoreCase = true) ||
                        rawCity.name.contains("Dimos", ignoreCase = true) ||
                        rawCity.name.contains("Δήμος", ignoreCase = true) ||
                        rawCity.name.contains("Poseidon", ignoreCase = true) ||
                        rawCity.name.contains("Ποσειδ", ignoreCase = true) ||
                        rawCity.name.contains("Mountain View", ignoreCase = true)
                    ) {
                        cityDao.deleteCityById(rawCity.id)
                        continue
                    }

                    var normalized = if (rawCity.id == GPS_CITY_ID) {
                        val canonicalId = resolveCanonicalCityId(rawCity.name, rawCity.latitude, rawCity.longitude)
                        if (canonicalId != GPS_CITY_ID) {
                            cityDao.deleteCityById(GPS_CITY_ID)
                            val migrated = rawCity.copy(id = canonicalId)
                            cityDao.upsertCity(migrated)
                            migrated
                        } else {
                            rawCity
                        }
                    } else {
                        rawCity
                    }

                    normalized = when {
                        normalized.id == 258577L || normalized.name.contains("Κάτω Παλαιοκαρυά", ignoreCase = true) || normalized.name.contains("Kato Palaiokar", ignoreCase = true) -> {
                            if (normalized.elevationMeters != 450.0) {
                                val updated = normalized.copy(latitude = 39.4278, longitude = 21.5714, elevationMeters = 450.0, timezoneId = "Europe/Athens")
                                cityDao.upsertCity(updated)
                                updated
                            } else normalized
                        }
                        normalized.id == 258578L || normalized.name.contains("Άνω Παλαιοκαρυά", ignoreCase = true) -> {
                            if (normalized.elevationMeters != 940.0) {
                                val updated = normalized.copy(latitude = 39.4117, longitude = 21.5358, elevationMeters = 940.0, timezoneId = "Europe/Athens")
                                cityDao.upsertCity(updated)
                                updated
                            } else normalized
                        }
                        normalized.id == 258579L || normalized.name.contains("Μέση Παλαιοκαρυά", ignoreCase = true) -> {
                            if (normalized.elevationMeters != 650.0) {
                                val updated = normalized.copy(latitude = 39.4192, longitude = 21.5528, elevationMeters = 650.0, timezoneId = "Europe/Athens")
                                cityDao.upsertCity(updated)
                                updated
                            } else normalized
                        }
                        else -> normalized
                    }

                    // Self-heal stale or default timezones (e.g., Europe/Athens previously saved on non-Greek cities)
                    if (normalized.timezoneId.isNotBlank() &&
                        !normalized.timezoneId.equals("auto", ignoreCase = true) &&
                        !isTimezoneGeographicallyPlausible(normalized.timezoneId, normalized.latitude, normalized.longitude)
                    ) {
                        val healed = normalized.copy(timezoneId = "auto")
                        cityDao.upsertCity(healed)
                        normalized = healed
                    }

                    // Preserve legitimate cached rain/weather codes across launches so instant preview matches reality.

                    val existingIdx = deduplicated.indexOfFirst { areCitiesSameLocation(it, normalized) }
                    if (existingIdx == -1) {
                        deduplicated.add(normalized)
                    } else {
                        val kept = deduplicated[existingIdx]
                        val preferCandidate = normalized.isCurrentGps && !kept.isCurrentGps
                        val winner = (if (preferCandidate) normalized else kept).copy(
                            isCurrentGps = kept.isCurrentGps || normalized.isCurrentGps,
                            isPinned = kept.isPinned || normalized.isPinned
                        )
                        val loser = if (preferCandidate) kept else normalized
                        if (loser.id != winner.id) {
                            cityDao.deleteCityById(loser.id)
                        }
                        if (winner != kept) {
                            cityDao.upsertCity(winner)
                        }
                        deduplicated[existingIdx] = winner
                    }
                }
                deduplicated
            }.getOrDefault(emptyList())
        }

    fun getSuggestedCitiesForSelection(): List<SavedCityEntity> = listOf(
        SavedCityEntity(
            id = 2643710L,
            name = "Athens",
            regionName = "Attica",
            countryName = "Greece",
            latitude = 37.9838,
            longitude = 23.7275,
            elevationMeters = 70.0,
            timezoneId = "Europe/Athens",
            isPinned = true,
            sortOrder = 1,
            cachedTempC = 19.0,
            cachedHighC = 22.0,
            cachedLowC = 14.0,
            cachedWeatherCode = 2,
            cachedIsDay = true,
            cachedAqi = 24
        ),
        SavedCityEntity(
            id = 734077L,
            name = "Thessaloniki",
            regionName = "Central Macedonia",
            countryName = "Greece",
            latitude = 40.6401,
            longitude = 22.9444,
            elevationMeters = 25.0,
            timezoneId = "Europe/Athens",
            isPinned = true,
            sortOrder = 2,
            cachedTempC = 15.0,
            cachedHighC = 18.0,
            cachedLowC = 10.0,
            cachedWeatherCode = 2,
            cachedIsDay = true,
            cachedAqi = 20
        ),
        SavedCityEntity(
            id = 251833L,
            name = "Volos",
            regionName = "Thessaly",
            countryName = "Greece",
            latitude = 39.3666,
            longitude = 22.9425,
            elevationMeters = 15.0,
            timezoneId = "Europe/Athens",
            isPinned = false,
            sortOrder = 3,
            cachedTempC = 20.0,
            cachedHighC = 23.0,
            cachedLowC = 13.0,
            cachedWeatherCode = 1,
            cachedIsDay = true,
            cachedAqi = 19
        ),
        SavedCityEntity(
            id = 252661L,
            name = "Trikala",
            regionName = "Thessaly",
            countryName = "Greece",
            latitude = 39.5557,
            longitude = 21.7679,
            elevationMeters = 115.0,
            timezoneId = "Europe/Athens",
            isPinned = false,
            sortOrder = 4,
            cachedTempC = 21.0,
            cachedHighC = 24.0,
            cachedLowC = 11.0,
            cachedWeatherCode = 2,
            cachedIsDay = true,
            cachedAqi = 18
        ),
        SavedCityEntity(
            id = 2643743L,
            name = "London",
            regionName = "England",
            countryName = "United Kingdom",
            latitude = 51.5074,
            longitude = -0.1278,
            elevationMeters = 35.0,
            timezoneId = "Europe/London",
            isPinned = false,
            sortOrder = 5,
            cachedTempC = 16.0,
            cachedHighC = 18.0,
            cachedLowC = 11.0,
            cachedWeatherCode = 2,
            cachedIsDay = true,
            cachedAqi = 21
        )
    )

    private val localGreekCityCatalog by lazy { listOf(
        Triple(
            SavedCityEntity(
                id = 258577L,
                name = "Κάτω Παλαιοκαρυά (Kato Palaiokarya)",
                regionName = "Πύλη, Τρίκαλα, Θεσσαλία",
                countryName = "Ελλάδα",
                latitude = 39.4278,
                longitude = 21.5714,
                elevationMeters = 450.0,
                timezoneId = "Europe/Athens",
                cachedTempC = 14.0,
                cachedHighC = 17.5,
                cachedLowC = 6.5,
                cachedWeatherCode = 2
            ),
            "κατω παλαιοκαρυα καωτ παλαιοκαρθα κατω παλαιοκαρθα παλαιοκαρθα παλαιοκαρυα kato palaiokarya kato palaiokarua kato palaiokartha kato paleokarya kato paleokarua palaiokaria paleokaria πυλη τρικαλων",
            "thessaly trikala pyli"
        ),
        Triple(
            SavedCityEntity(
                id = 258578L,
                name = "Άνω Παλαιοκαρυά (Ano Palaiokarya)",
                regionName = "Πύλη, Τρίκαλα, Θεσσαλία",
                countryName = "Ελλάδα",
                latitude = 39.4117,
                longitude = 21.5358,
                elevationMeters = 940.0,
                timezoneId = "Europe/Athens",
                cachedTempC = 11.0,
                cachedHighC = 14.5,
                cachedLowC = 3.5,
                cachedWeatherCode = 2
            ),
            "ανω παλαιοκαρυα ανω παλαιοκαρθα παλαιοκαρυα παλαιοκαρθα ano palaiokarya ano palaiokarua ano palaiokartha ano paleokarya πυλη τρικαλων",
            "thessaly trikala pyli"
        ),
        Triple(
            SavedCityEntity(
                id = 258579L,
                name = "Μέση Παλαιοκαρυά (Mesi Palaiokarya)",
                regionName = "Πύλη, Τρίκαλα, Θεσσαλία",
                countryName = "Ελλάδα",
                latitude = 39.4192,
                longitude = 21.5528,
                elevationMeters = 650.0,
                timezoneId = "Europe/Athens",
                cachedTempC = 12.5,
                cachedHighC = 16.0,
                cachedLowC = 5.0,
                cachedWeatherCode = 2
            ),
            "μεση παλαιοκαρυα μεση παλαιοκαρθα παλαιοκαρυα παλαιοκαρθα mesi palaiokarya mesi palaiokarua mesi palaiokartha mesi paleokarya πυλη τρικαλων",
            "thessaly trikala pyli"
        ),
        Triple(
            SavedCityEntity(
                id = 258580L,
                name = "Πύλη Τρικάλων",
                regionName = "Τρίκαλα, Θεσσαλία",
                countryName = "Ελλάδα",
                latitude = 39.4592,
                longitude = 21.6194,
                elevationMeters = 240.0,
                cachedTempC = 19.5,
                cachedHighC = 23.0,
                cachedLowC = 10.5,
                cachedWeatherCode = 1
            ),
            "πυλη τρικαλων πυλη pyli pili trikala",
            "thessaly trikala"
        ),
        Triple(
            SavedCityEntity(
                id = 258581L,
                name = "Ελάτη Τρικάλων",
                regionName = "Τρίκαλα, Θεσσαλία",
                countryName = "Ελλάδα",
                latitude = 39.5036,
                longitude = 21.5381,
                elevationMeters = 920.0,
                cachedTempC = 15.0,
                cachedHighC = 18.0,
                cachedLowC = 7.0,
                cachedWeatherCode = 2
            ),
            "ελατη τρικαλων ελατη elati trikala",
            "thessaly trikala"
        ),
        Triple(
            SavedCityEntity(
                id = 258582L,
                name = "Περτούλι",
                regionName = "Τρίκαλα, Θεσσαλία",
                countryName = "Ελλάδα",
                latitude = 39.5403,
                longitude = 21.4656,
                elevationMeters = 1150.0,
                cachedTempC = 13.5,
                cachedHighC = 16.5,
                cachedLowC = 5.5,
                cachedWeatherCode = 2
            ),
            "περτουλι pertouli τρικαλα",
            "thessaly trikala"
        ),
        Triple(
            SavedCityEntity(
                id = 258583L,
                name = "Καλαμπάκα (Μετέωρα)",
                regionName = "Τρίκαλα, Θεσσαλία",
                countryName = "Ελλάδα",
                latitude = 39.7044,
                longitude = 21.6269,
                elevationMeters = 240.0,
                cachedTempC = 20.0,
                cachedHighC = 23.5,
                cachedLowC = 11.0,
                cachedWeatherCode = 0
            ),
            "καλαμπακα μετεωρα kalabaka kalampaka meteora τρικαλα",
            "thessaly trikala"
        ),
        Triple(SavedCityEntity(id = 258590L, name = "Ροπωτό Τρικάλων", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.4231, longitude = 21.5833, elevationMeters = 650.0), "ροπωτο ropoto πυλη τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258591L, name = "Στουρναραίικα", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.4556, longitude = 21.4833, elevationMeters = 860.0), "στουρναραιικα στουρναρεικα stournaraiika stournareika πυλη τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258592L, name = "Βαθύρρευμα", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.4394, longitude = 21.4547, elevationMeters = 900.0), "βαθυρρευμα βαθυρευμα vathyrrevma vathyrevma πυλη τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258593L, name = "Βαλκάνο", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.4064, longitude = 21.4397, elevationMeters = 980.0), "βαλκανο valkano πυλη τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258594L, name = "Μοσχόφυτο", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.4028, longitude = 21.4044, elevationMeters = 1000.0), "μοσχοφυτο moschofyto mosxofyto πυλη τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258595L, name = "Μυρόφυλλο", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.3739, longitude = 21.3183, elevationMeters = 750.0), "μυροφυλλο myrofyllo mirofillo πυλη τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258596L, name = "Νεραϊδοχώρι", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.5467, longitude = 21.4258, elevationMeters = 1140.0), "νεραιδοχωρι neraidochori neraidoxori περτουλι τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258597L, name = "Πύρρα Τρικάλων", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.5206, longitude = 21.3983, elevationMeters = 1100.0), "πυρρα pyrra pirra τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258598L, name = "Δέση Τρικάλων", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.5067, longitude = 21.3647, elevationMeters = 1080.0), "δεση desi τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258599L, name = "Γαρδίκι Τρικάλων", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.5419, longitude = 21.3578, elevationMeters = 1050.0), "γαρδικι gardiki τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258600L, name = "Αθαμανία Τρικάλων", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.5322, longitude = 21.3756, elevationMeters = 980.0), "αθαμανια athamania τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258601L, name = "Παλαιομονάστηρο", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.4850, longitude = 21.6525, elevationMeters = 180.0), "παλαιομοναστηρο palaiomonastiro paleomonastiro πυλη τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258602L, name = "Γόμφοι Τρικάλων", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.4614, longitude = 21.6914, elevationMeters = 140.0), "γομφοι gomfoi gomfi πυλη τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258603L, name = "Πηγή Τρικάλων", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.5092, longitude = 21.6997, elevationMeters = 125.0), "πηγη pigi τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258604L, name = "Φήκη Τρικάλων", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.5178, longitude = 21.6442, elevationMeters = 145.0), "φηκη fiki τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258605L, name = "Πιαλεία Τρικάλων", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.5142, longitude = 21.6083, elevationMeters = 175.0), "πιαλεια pialeia pialia τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258606L, name = "Ελευθεροχώρι Τρικάλων", regionName = "Πύλη, Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.5275, longitude = 21.6258, elevationMeters = 160.0), "ελευθεροχωρι eleftherochori eleftheroxori τρικαλα", "thessaly trikala pyli"),
        Triple(SavedCityEntity(id = 258607L, name = "Φαρκαδόνα", regionName = "Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.5889, longitude = 22.0706, elevationMeters = 95.0), "φαρκαδονα farkadona τρικαλα", "thessaly trikala"),
        Triple(SavedCityEntity(id = 258608L, name = "Οιχαλία Τρικάλων", regionName = "Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.6075, longitude = 21.9781, elevationMeters = 105.0), "οιχαλια oichalia oixalia τρικαλα", "thessaly trikala"),
        Triple(SavedCityEntity(id = 258609L, name = "Καστράκι (Μετέωρα)", regionName = "Τρίκαλα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.7167, longitude = 21.6167, elevationMeters = 270.0), "καστρακι kastraki μετεωρα τρικαλα", "thessaly trikala"),
        Triple(SavedCityEntity(id = 258610L, name = "Λίμνη Πλαστήρα (Καλύβια Πεζούλας)", regionName = "Καρδίτσα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.3081, longitude = 21.7169, elevationMeters = 800.0), "λιμνη πλαστηρα καλυβια πεζουλας limni plastira kalyvia pezoulas καρδιτσα", "thessaly karditsa"),
        Triple(SavedCityEntity(id = 258611L, name = "Νεοχώρι Λίμνης Πλαστήρα", regionName = "Καρδίτσα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.2764, longitude = 21.7322, elevationMeters = 950.0), "νεοχωρι λιμνης πλαστηρα neochori plastira καρδιτσα", "thessaly karditsa"),
        Triple(SavedCityEntity(id = 258612L, name = "Παλαμάς Καρδίτσας", regionName = "Καρδίτσα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.4667, longitude = 22.0833, elevationMeters = 95.0), "παλαμας palamas καρδιτσα", "thessaly karditsa"),
        Triple(SavedCityEntity(id = 258613L, name = "Σοφάδες Καρδίτσας", regionName = "Καρδίτσα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.3333, longitude = 22.1000, elevationMeters = 110.0), "σοφαδες sofades καρδιτσα", "thessaly karditsa"),
        Triple(SavedCityEntity(id = 258614L, name = "Συκούριο Λάρισας", regionName = "Λάρισα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.7319, longitude = 22.5700, elevationMeters = 140.0), "συκουριο sykourio sikourio λαρισα", "thessaly larissa"),
        Triple(SavedCityEntity(id = 258615L, name = "Γόννοι Λάρισας", regionName = "Λάρισα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.8617, longitude = 22.4767, elevationMeters = 90.0), "γοννοι gonnoi gonni λαρισα", "thessaly larissa"),
        Triple(SavedCityEntity(id = 258616L, name = "Ραψάνη Λάρισας", regionName = "Λάρισα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.9014, longitude = 22.5494, elevationMeters = 500.0), "ραψανη rapsani λαρισα", "thessaly larissa"),
        Triple(SavedCityEntity(id = 258617L, name = "Αμπελώνας Λάρισας", regionName = "Λάρισα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.7469, longitude = 22.3611, elevationMeters = 75.0), "αμπελωνας ampelonas abelonas λαρισα", "thessaly larissa"),
        Triple(SavedCityEntity(id = 258618L, name = "Τσαριτσάνη Λάρισας", regionName = "Λάρισα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.8825, longitude = 22.2261, elevationMeters = 310.0), "τσαριτσανη tsaritsani λαρισα", "thessaly larissa"),
        Triple(SavedCityEntity(id = 258619L, name = "Πλατύκαμπος Λάρισας", regionName = "Λάρισα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.6228, longitude = 22.5314, elevationMeters = 65.0), "πλατυκαμπος platykampos platikampos λαρισα", "thessaly larissa"),
        Triple(SavedCityEntity(id = 258620L, name = "Νίκαια Λάρισας", regionName = "Λάρισα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.5658, longitude = 22.4675, elevationMeters = 90.0), "νικαια nikaia nikea λαρισα", "thessaly larissa"),
        Triple(SavedCityEntity(id = 258621L, name = "Πορταριά Πηλίου", regionName = "Μαγνησία, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.3908, longitude = 22.9992, elevationMeters = 610.0), "πορταρια πηλιο portaria pelion βολος", "thessaly magnesia"),
        Triple(SavedCityEntity(id = 258622L, name = "Μακρινίτσα Πηλίου", regionName = "Μαγνησία, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.4017, longitude = 22.9875, elevationMeters = 630.0), "μακρινιτσα πηλιο makrinitsa pelion βολος", "thessaly magnesia"),
        Triple(SavedCityEntity(id = 258623L, name = "Ζαγορά Πηλίου", regionName = "Μαγνησία, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.4422, longitude = 23.1031, elevationMeters = 460.0), "ζαγορα πηλιο zagora pelion βολος", "thessaly magnesia"),
        Triple(SavedCityEntity(id = 258624L, name = "Τσαγκαράδα Πηλίου", regionName = "Μαγνησία, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.3878, longitude = 23.1731, elevationMeters = 490.0), "τσαγκαραδα πηλιο tsagarada tsagkarada pelion βολος", "thessaly magnesia"),
        Triple(SavedCityEntity(id = 258625L, name = "Μηλιές Πηλίου", regionName = "Μαγνησία, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.3278, longitude = 23.1508, elevationMeters = 400.0), "μηλιες πηλιο milies pelion βολος", "thessaly magnesia"),
        Triple(SavedCityEntity(id = 258626L, name = "Αλμυρός Μαγνησίας", regionName = "Μαγνησία, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.1811, longitude = 22.7594, elevationMeters = 70.0), "αλμυρος almyros almiros βολος", "thessaly magnesia"),
        Triple(SavedCityEntity(id = 258627L, name = "Βελεστίνο", regionName = "Μαγνησία, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.3842, longitude = 22.7428, elevationMeters = 120.0), "βελεστινο velestino βολος", "thessaly magnesia"),
        Triple(SavedCityEntity(id = 258628L, name = "Μέτσοβο", regionName = "Ιωάννινα, Ήπειρος", countryName = "Ελλάδα", latitude = 39.7697, longitude = 21.1828, elevationMeters = 1160.0), "μετσοβο metsovo ηπειρος", "epirus ioannina"),
        Triple(SavedCityEntity(id = 258629L, name = "Αράχωβα", regionName = "Βοιωτία, Στερεά Ελλάδα", countryName = "Ελλάδα", latitude = 38.4800, longitude = 22.5839, elevationMeters = 970.0), "αραχωβα αραχοβα arachova arahova παρνασσος", "central greece"),
        Triple(SavedCityEntity(id = 258630L, name = "Καλάβρυτα", regionName = "Αχαΐα, Πελοπόννησος", countryName = "Ελλάδα", latitude = 38.0322, longitude = 22.1111, elevationMeters = 750.0), "καλαβρυτα kalavryta kalavrita", "achaia"),
        Triple(SavedCityEntity(id = 258631L, name = "Καρπενήσι", regionName = "Ευρυτανία, Στερεά Ελλάδα", countryName = "Ελλάδα", latitude = 38.9136, longitude = 21.7911, elevationMeters = 960.0), "καρπενησι karpenisi", "central greece"),
        Triple(SavedCityEntity(id = 258632L, name = "Νυμφαίο Φλώρινας", regionName = "Φλώρινα, Δυτική Μακεδονία", countryName = "Ελλάδα", latitude = 40.6458, longitude = 21.4944, elevationMeters = 1350.0), "νυμφαιο nymfaio nimfeon φλωρινα", "macedonia"),
        Triple(SavedCityEntity(id = 258633L, name = "Δημητσάνα", regionName = "Αρκαδία, Πελοπόννησος", countryName = "Ελλάδα", latitude = 37.5950, longitude = 22.0400, elevationMeters = 950.0), "δημητσανα dimitsana αρκαδια", "arcadia"),
        Triple(SavedCityEntity(id = 258634L, name = "Βυτίνα", regionName = "Αρκαδία, Πελοπόννησος", countryName = "Ελλάδα", latitude = 37.6694, longitude = 22.1825, elevationMeters = 1033.0), "βυτινα vytina vitina αρκαδια", "arcadia"),
        Triple(SavedCityEntity(id = 258576L, name = "Λάρισα", regionName = "Θεσσαλία", countryName = "Ελλάδα", latitude = 39.6390, longitude = 22.4191, elevationMeters = 72.0, isPinned = true, cachedTempC = 18.0, cachedHighC = 21.0, cachedLowC = 11.0, cachedWeatherCode = 2), "λαρισα larissa larisa θεσσαλια", "thessaly"),
        Triple(SavedCityEntity(id = 258584L, name = "Τύρναβος", regionName = "Λάρισα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.7442, longitude = 22.2881, elevationMeters = 90.0), "τυρναβος tyrnavos tirnavos λαρισα", "thessaly"),
        Triple(SavedCityEntity(id = 258585L, name = "Ελασσόνα", regionName = "Λάρισα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.8947, longitude = 22.1886, elevationMeters = 300.0), "ελασσονα elassona λαρισα", "thessaly"),
        Triple(SavedCityEntity(id = 258586L, name = "Φάρσαλα", regionName = "Λάρισα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.2947, longitude = 22.3847, elevationMeters = 160.0), "φαρσαλα farsala λαρισα", "thessaly"),
        Triple(SavedCityEntity(id = 258587L, name = "Αγιά Λάρισας", regionName = "Λάρισα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.7192, longitude = 22.7583, elevationMeters = 200.0), "αγια λαρισας agia larissa", "thessaly"),
        Triple(SavedCityEntity(id = 2643710L, name = "Αθήνα", regionName = "Αττική", countryName = "Ελλάδα", latitude = 37.9838, longitude = 23.7275, elevationMeters = 70.0), "αθηνα athens athina", "attica"),
        Triple(SavedCityEntity(id = 734077L, name = "Θεσσαλονίκη", regionName = "Κεντρική Μακεδονία", countryName = "Ελλάδα", latitude = 40.6401, longitude = 22.9444, elevationMeters = 25.0), "θεσσαλονικη thessaloniki salonika", "macedonia"),
        Triple(SavedCityEntity(id = 251833L, name = "Βόλος", regionName = "Θεσσαλία", countryName = "Ελλάδα", latitude = 39.3666, longitude = 22.9425, elevationMeters = 15.0), "βολος volos", "thessaly"),
        Triple(SavedCityEntity(id = 252661L, name = "Τρίκαλα", regionName = "Θεσσαλία", countryName = "Ελλάδα", latitude = 39.5557, longitude = 21.7679, elevationMeters = 115.0), "τρικαλα trikala", "thessaly"),
        Triple(SavedCityEntity(id = 260114L, name = "Καρδίτσα", regionName = "Θεσσαλία", countryName = "Ελλάδα", latitude = 39.3640, longitude = 21.9214, elevationMeters = 108.0), "καρδιτσα karditsa", "thessaly"),
        Triple(SavedCityEntity(id = 258588L, name = "Μουζάκι", regionName = "Καρδίτσα, Θεσσαλία", countryName = "Ελλάδα", latitude = 39.4319, longitude = 21.6636, elevationMeters = 180.0), "μουζακι mouzaki καρδιτσα τρικαλα", "thessaly"),
        Triple(SavedCityEntity(id = 255683L, name = "Πάτρα", regionName = "Δυτική Ελλάδα", countryName = "Ελλάδα", latitude = 38.2466, longitude = 21.7346, elevationMeters = 20.0), "πατρα patra patras", "achaia"),
        Triple(SavedCityEntity(id = 261745L, name = "Ηράκλειο", regionName = "Κρήτη", countryName = "Ελλάδα", latitude = 35.3387, longitude = 25.1442, elevationMeters = 35.0), "ηρακλειο heraklion irakleio", "crete"),
        Triple(SavedCityEntity(id = 261779L, name = "Ιωάννινα", regionName = "Ήπειρος", countryName = "Ελλάδα", latitude = 39.6650, longitude = 20.8537, elevationMeters = 480.0), "ιωαννινα γιαννενα ioannina", "epirus"),
        Triple(SavedCityEntity(id = 260413L, name = "Χανιά", regionName = "Κρήτη", countryName = "Ελλάδα", latitude = 35.5138, longitude = 24.0180, elevationMeters = 20.0), "χανια chania", "crete"),
        Triple(SavedCityEntity(id = 259656L, name = "Κατερίνη", regionName = "Κεντρική Μακεδονία", countryName = "Ελλάδα", latitude = 40.2723, longitude = 22.5024, elevationMeters = 35.0), "κατερινη katerini", "pieria"),
        Triple(SavedCityEntity(id = 259285L, name = "Κοζάνη", regionName = "Δυτική Μακεδονία", countryName = "Ελλάδα", latitude = 40.3006, longitude = 21.7889, elevationMeters = 710.0), "κοζανη kozani", "macedonia"),
        Triple(SavedCityEntity(id = 258700L, name = "Λαμία", regionName = "Στερεά Ελλάδα", countryName = "Ελλάδα", latitude = 38.8995, longitude = 22.4335, elevationMeters = 100.0), "λαμια lamia", "fthiotida"),
        Triple(SavedCityEntity(id = 259820L, name = "Καλαμάτα", regionName = "Πελοπόννησος", countryName = "Ελλάδα", latitude = 37.0389, longitude = 22.1142, elevationMeters = 15.0), "καλαματα kalamata", "messinia"),
        Triple(SavedCityEntity(id = 400666L, name = "Ρόδος", regionName = "Νότιο Αιγαίο", countryName = "Ελλάδα", latitude = 36.4341, longitude = 28.2176, elevationMeters = 20.0), "ροδος rhodes rodos", "aegean"),
        Triple(SavedCityEntity(id = 2463679L, name = "Κέρκυρα", regionName = "Ιόνια Νησιά", countryName = "Ελλάδα", latitude = 39.6243, longitude = 19.9217, elevationMeters = 18.0), "κερκυρα corfu kerkyra", "ionian")
    ) }

    private fun normalizeGreekSearch(input: String): String {
        return input.lowercase(Locale.ROOT)
            .replace('ά', 'α')
            .replace('έ', 'ε')
            .replace('ή', 'η')
            .replace('ί', 'ι')
            .replace('ϊ', 'ι')
            .replace('ΐ', 'ι')
            .replace('ό', 'ο')
            .replace('ύ', 'υ')
            .replace('ϋ', 'υ')
            .replace('ΰ', 'υ')
            .replace('ώ', 'ω')
            .replace('ς', 'σ')
            .replace("καωτ", "κατω")
            .replace("kawt", "kato")
            .replace("kaot", "kato")
            .replace("παλαιοκαρθα", "παλαιοκαρυα")
            .replace("καρθα", "καρυα")
            .replace("palaiokartha", "palaiokarya")
            .replace("paleokartha", "paleokarya")
            .trim()
    }

    /**
     * Converts any Greek, English, or Greeklish string (e.g., "Kato palaiokarua", "Kato Paleokarya",
     * "Κάτω Παλαιοκαρυά") into a unified phonetic Latin key so any spelling variation matches.
     */
    private fun toPhoneticGreeklishKey(input: String): String {
        var s = normalizeGreekSearch(input)
        val digraphs = listOf(
            "ου" to "u",
            "αι" to "e",
            "ει" to "i",
            "οι" to "i",
            "υι" to "i",
            "μπ" to "b",
            "ντ" to "d",
            "γκ" to "g",
            "γγ" to "g",
            "τσ" to "ts",
            "τζ" to "tz",
            "θ" to "th",
            "χ" to "ch",
            "ψ" to "ps",
            "ξ" to "ks"
        )
        for ((gr, lat) in digraphs) {
            s = s.replace(gr, lat)
        }
        val sb = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                'α' -> sb.append('a')
                'β' -> sb.append('v')
                'γ' -> sb.append('g')
                'δ' -> sb.append('d')
                'ε' -> sb.append('e')
                'ζ' -> sb.append('z')
                'η', 'ι', 'υ', 'y', 'u' -> sb.append('i')
                'κ', 'c', 'q' -> sb.append('k')
                'λ' -> sb.append('l')
                'μ' -> sb.append('m')
                'ν' -> sb.append('n')
                'ο', 'ω', 'w' -> sb.append('o')
                'π' -> sb.append('p')
                'ρ' -> sb.append('r')
                'σ' -> sb.append('s')
                'τ' -> sb.append('t')
                'φ' -> sb.append('f')
                'h', 'x' -> sb.append("ch")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
            .replace("ai", "e")
            .replace("ei", "i")
            .replace("oi", "i")
            .replace("ou", "i")
            .replace("ua", "ia")
            .replace("ya", "ia")
            .replace("ch", "k")
            .replace(Regex("(.)\\1+"), "$1")
            .trim()
    }

    /**
     * Transliterates Latin Greeklish queries (including 'u' for 'υ' like "Kato palaiokarua")
     * into Greek script so Open-Meteo and Nominatim find small Greek villages.
     */
    private fun greeklishToGreekText(input: String): String {
        var s = input.lowercase(Locale.ROOT).trim()
        val multi = listOf(
            "kato" to "κάτω",
            "ano" to "άνω",
            "mesi" to "μέση",
            "palaiokarua" to "παλαιοκαρυά",
            "palaiokarya" to "παλαιοκαρυά",
            "paleokarya" to "παλαιοκαρυά",
            "paleokarua" to "παλαιοκαρυά",
            "palaiokaria" to "παλαιοκαρυά",
            "paleokaria" to "παλαιοκαρυά",
            "palaio" to "παλαιο",
            "paleo" to "παλαιο",
            "karua" to "καρυά",
            "karya" to "καρυά",
            "karia" to "καρυά",
            "chori" to "χώρι",
            "xori" to "χώρι",
            "th" to "θ",
            "ch" to "χ",
            "ps" to "ψ",
            "ks" to "ξ",
            "ou" to "ου",
            "ai" to "αι",
            "ei" to "ει",
            "oi" to "οι",
            "mp" to "μπ",
            "nt" to "ντ",
            "gk" to "γκ",
            "ts" to "τσ",
            "tz" to "τζ"
        )
        for ((lat, gr) in multi) {
            s = s.replace(lat, gr)
        }
        val out = StringBuilder(s.length)
        for (ch in s) {
            when (ch) {
                'a' -> out.append('α')
                'b' -> out.append("μπ")
                'v' -> out.append('β')
                'g' -> out.append('γ')
                'd' -> out.append('δ')
                'e' -> out.append('ε')
                'z' -> out.append('ζ')
                'h' -> out.append('η')
                'i' -> out.append('ι')
                'k', 'c' -> out.append('κ')
                'l' -> out.append('λ')
                'm' -> out.append('μ')
                'n' -> out.append('ν')
                'x' -> out.append('χ')
                'o' -> out.append('ο')
                'p' -> out.append('π')
                'r' -> out.append('ρ')
                's' -> out.append('σ')
                't' -> out.append('τ')
                'y', 'u' -> out.append('υ')
                'f' -> out.append('φ')
                'w' -> out.append('ω')
                else -> out.append(ch)
            }
        }
        return out.toString().replace(Regex("σ(?=\\s|$)"), "ς")
    }

    private val bundleCache = java.util.concurrent.ConcurrentHashMap<String, CityWeatherBundle>()
    private val aqiCache = java.util.concurrent.ConcurrentHashMap<Long, Pair<Long, AirQualityTelemetry>>()
    private val cacheTtlMs = 5 * 60 * 1000L // 5 minutes in-memory cache to minimize network & battery usage
    private val aqiCacheTtlMs = 30 * 60 * 1000L // AQI updates hourly; avoid waking radio on every refresh
    private val aqiBackgroundCacheTtlMs = 2 * 60 * 60 * 1000L

    suspend fun searchGlobalCities(query: String): List<SavedCityEntity> = coroutineScope {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@coroutineScope emptyList()
        val normalized = normalizeGreekSearch(trimmed)
        val tokens = normalized.split(Regex("\\s+")).filter { it.isNotBlank() }
        val phoneticQuery = toPhoneticGreeklishKey(trimmed)
        val phoneticTokens = phoneticQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
        val hasGreekChars = trimmed.any { it in '\u0370'..'\u03FF' || it in '\u1F00'..'\u1FFF' }
        val searchLanguage = if (hasGreekChars) "el" else "en"

        val localMatches = localGreekCityCatalog.filter { (entity, keywords, regionKey) ->
            val searchableBlob = "${normalizeGreekSearch(entity.name)} ${normalizeGreekSearch(entity.regionName)} $keywords $regionKey"
            val phoneticBlob = toPhoneticGreeklishKey(searchableBlob)
            searchableBlob.contains(normalized) ||
                (tokens.isNotEmpty() && tokens.all { token -> searchableBlob.contains(token) }) ||
                (phoneticQuery.length >= 3 && phoneticBlob.contains(phoneticQuery)) ||
                (phoneticTokens.isNotEmpty() && phoneticTokens.all { pt -> pt.length >= 2 && phoneticBlob.contains(pt) })
        }.map { it.first }

        // Build query variations so Greeklish (e.g. "Kato palaiokarua") finds villages on Open-Meteo & Nominatim
        val latinNormalizedVariant = trimmed
            .replace(Regex("ua\\b", RegexOption.IGNORE_CASE), "ya")
            .replace(Regex("palaiokarua", RegexOption.IGNORE_CASE), "Palaiokarya")
            .replace(Regex("paleokarua", RegexOption.IGNORE_CASE), "Paleokarya")
        val greekTransliterated = if (!hasGreekChars) greeklishToGreekText(trimmed) else null

        val primaryOpenMeteoDeferred = async {
            runCatching {
                geocodingService.searchCities(
                    query = latinNormalizedVariant,
                    count = 15,
                    language = searchLanguage
                ).results.orEmpty()
            }.getOrDefault(emptyList())
        }

        val greekOpenMeteoDeferred = async {
            if (!greekTransliterated.isNullOrBlank() && greekTransliterated != trimmed) {
                runCatching {
                    geocodingService.searchCities(
                        query = greekTransliterated,
                        count = 12,
                        language = "el"
                    ).results.orEmpty()
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
        }

        // OpenStreetMap Nominatim lookup for small villages, hamlets, and towns
        val nominatimDeferred = async {
            runCatching {
                val primaryNom = geoLocationLookupService.searchVillagesAndTowns(
                    query = latinNormalizedVariant,
                    limit = 10,
                    acceptLanguage = "$searchLanguage,el,en"
                )
                if (primaryNom.isNotEmpty() || greekTransliterated.isNullOrBlank()) {
                    primaryNom
                } else {
                    geoLocationLookupService.searchVillagesAndTowns(
                        query = greekTransliterated,
                        limit = 10,
                        acceptLanguage = "el,en"
                    )
                }
            }.getOrDefault(emptyList())
        }

        val remoteOpenMeteo = (primaryOpenMeteoDeferred.await() + greekOpenMeteoDeferred.await())
            .filter {
                !it.name.contains("Poseidon", ignoreCase = true) &&
                    !it.name.contains("Ποσειδ", ignoreCase = true) &&
                    !it.name.equals("Dimos Larisa", ignoreCase = true) &&
                    !it.name.equals("Dimos Larissa", ignoreCase = true)
            }
            .map { dto -> dto.toSavedCityEntity() }

        val remoteNominatim = nominatimDeferred.await()
            .mapNotNull { place -> place.toSavedCityEntity() }
            .filter {
                !it.name.contains("Poseidon", ignoreCase = true) &&
                    !it.name.contains("Ποσειδ", ignoreCase = true) &&
                    !it.name.equals("Dimos Larisa", ignoreCase = true) &&
                    !it.name.equals("Dimos Larissa", ignoreCase = true)
            }

        val combined = mutableListOf<SavedCityEntity>()
        combined.addAll(localMatches)
        for (remote in (remoteOpenMeteo + remoteNominatim)) {
            if (combined.none { areCitiesSameLocation(it, remote) }) {
                combined.add(remote)
            }
        }
        combined.take(15)
    }

    suspend fun saveCity(city: SavedCityEntity) {
        runCatching { cityDao.upsertCity(city) }
    }

    suspend fun deleteCity(cityId: Long) {
        runCatching { cityDao.deleteCityById(cityId) }
        clearCityDiskCache(cityId)
        aqiCache.remove(cityId)
    }

    suspend fun togglePinCity(city: SavedCityEntity) {
        runCatching { cityDao.setCityPinned(city.id, !city.isPinned) }
    }

    suspend fun fetchWeatherForCity(
        city: SavedCityEntity,
        provider: com.example.model.WeatherProvider = com.example.model.WeatherProvider.BEST_MATCH,
        forceRefresh: Boolean = false,
        lightweightBackgroundMode: Boolean = false
    ): CityWeatherBundle = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val (queryLat, queryLon, queryElevation) = resolveCanonicalCoordinatesAndElevation(city)
        val effectiveCityTz = resolveEffectiveTimezoneForCity(
            timezoneId = city.timezoneId,
            latitude = queryLat,
            longitude = queryLon,
            countryName = city.countryName
        )
        val localDateKey = formatLiveDateIsoInTimezone(effectiveCityTz)
        val cacheKey = buildBundleCacheKey(city.id, provider, localDateKey, queryLat, queryLon)
        val nowMs = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = bundleCache[cacheKey]
            if (cached != null &&
                isTimezoneGeographicallyPlausible(cached.timezoneId, queryLat, queryLon) &&
                (nowMs - cached.fetchedAtEpochMs) < cacheTtlMs
            ) {
                val alignedCached = alignBundleToWallClock(cached, localDateKey)
                return@withContext alignedCached.copy(
                    cityId = city.id,
                    cityName = city.name,
                    regionName = city.regionName,
                    countryName = city.countryName,
                    provider = provider
                )
            }
            val diskCached = diskCache?.loadBundle(city.id, provider)
            if (diskCached != null &&
                diskCached.isLiveNetwork &&
                isTimezoneGeographicallyPlausible(diskCached.timezoneId, queryLat, queryLon) &&
                diskCached.daily.firstOrNull()?.dateIso == localDateKey &&
                (nowMs - diskCached.fetchedAtEpochMs) < cacheTtlMs
            ) {
                val refreshed = alignBundleToWallClock(diskCached, localDateKey).copy(
                    cityId = city.id,
                    cityName = city.name,
                    regionName = city.regionName,
                    countryName = city.countryName,
                    provider = provider,
                    currentLocalTimeLabel = formatLiveClockInTimezone(diskCached.timezoneId)
                )
                bundleCache[cacheKey] = refreshed
                return@withContext refreshed
            }
        }

        val ecmwfCurrentParams = "temperature_2m,relative_humidity_2m,dew_point_2m,apparent_temperature,is_day,precipitation,rain,showers,snowfall,weather_code,cloud_cover,pressure_msl,surface_pressure,wind_speed_10m,wind_direction_10m,wind_gusts_10m"
        val ecmwfHourlyParams = "temperature_2m,apparent_temperature,precipitation_probability,precipitation,rain,showers,snowfall,freezing_level_height,weather_code,is_day,wind_speed_10m,wind_gusts_10m,wind_direction_10m,cloud_cover,uv_index,relative_humidity_2m,pressure_msl,visibility"
        val ecmwfDailyParams = "weather_code,temperature_2m_max,temperature_2m_min,apparent_temperature_max,apparent_temperature_min,sunrise,sunset,daylight_duration,uv_index_max,precipitation_sum,snowfall_sum,precipitation_probability_max,wind_speed_10m_max"
        val minutely15NowcastParams = "precipitation,rain,snowfall,weather_code"

        // High-precision land-snapped fetch: uses `cell_selection = "land"` so coastal & island towns
        // never snap onto cooler/windier sea grid cells. Always sends `timezone = "auto"` so Open-Meteo
        // resolves the authoritative IANA timezone directly from (queryLat, queryLon) rather than
        // allowing a stale/default city.timezoneId to shift non-local cities into the wrong timezone.
        val requestTimezone = "auto"
        val isBestMatchForeground = provider == com.example.model.WeatherProvider.BEST_MATCH && !lightweightBackgroundMode
        val forecastDeferred = async {
            val isSpecificModel = provider != com.example.model.WeatherProvider.BEST_MATCH && provider.modelQuery != null
            suspend fun executeCanonicalForecastCall(): OpenMeteoForecastResponse? {
                return runCatching {
                    if (isSpecificModel) {
                        forecastService.getForecast(
                            latitude = queryLat,
                            longitude = queryLon,
                            elevation = queryElevation,
                            current = ecmwfCurrentParams,
                            minutely15 = null,
                            hourly = ecmwfHourlyParams,
                            daily = ecmwfDailyParams,
                            timezone = requestTimezone,
                            models = provider.modelQuery,
                            cellSelection = "land"
                        )
                    } else {
                        forecastService.getForecast(
                            latitude = queryLat,
                            longitude = queryLon,
                            elevation = queryElevation,
                            minutely15 = if (lightweightBackgroundMode) null else minutely15NowcastParams,
                            timezone = requestTimezone,
                            models = null,
                            cellSelection = "land"
                        )
                    }
                }.getOrNull()
            }

            val firstAttempt = kotlinx.coroutines.withTimeoutOrNull(7_000L) {
                executeCanonicalForecastCall()
            }
            if (firstAttempt?.current != null && firstAttempt.daily != null) {
                firstAttempt
            } else {
                kotlinx.coroutines.withTimeoutOrNull(5_000L) {
                    executeCanonicalForecastCall()
                }
            }
        }
        val secondaryEcmwfDeferred = async<OpenMeteoForecastResponse?> {
            if (!isBestMatchForeground) return@async null
            kotlinx.coroutines.withTimeoutOrNull(3_800L) {
                runCatching {
                    forecastService.getForecast(
                        latitude = queryLat,
                        longitude = queryLon,
                        elevation = queryElevation,
                        current = ecmwfCurrentParams,
                        minutely15 = null,
                        hourly = ecmwfHourlyParams,
                        daily = ecmwfDailyParams,
                        timezone = requestTimezone,
                        models = com.example.model.WeatherProvider.ECMWF.modelQuery,
                        cellSelection = "land"
                    )
                }.getOrNull()
            }
        }
        val tertiaryIconDeferred = async<OpenMeteoForecastResponse?> {
            if (!isBestMatchForeground) return@async null
            kotlinx.coroutines.withTimeoutOrNull(3_800L) {
                runCatching {
                    forecastService.getForecast(
                        latitude = queryLat,
                        longitude = queryLon,
                        elevation = queryElevation,
                        current = ecmwfCurrentParams,
                        minutely15 = null,
                        hourly = ecmwfHourlyParams,
                        daily = ecmwfDailyParams,
                        timezone = requestTimezone,
                        models = com.example.model.WeatherProvider.DWD_ICON.modelQuery,
                        cellSelection = "land"
                    )
                }.getOrNull()
            }
        }
        // Select the world's highest-resolution regional 4th super-model for this geographic region:
        // Europe/Med: Météo-France AROME (1.3-2.5km) + ARPEGE | East Asia: JMA MSM (5km) | Americas/Global: NOAA HRRR/GFS
        val regionalQuaternaryModel = when {
            queryLat in 29.0..71.0 && queryLon in -12.0..42.0 -> "meteofrance_seamless" to "AROME"
            queryLat in 20.0..50.0 && queryLon in 115.0..155.0 -> "jma_seamless" to "JMA"
            queryLat in 18.0..72.0 && queryLon in -168.0..-52.0 -> "gfs_seamless" to "HRRR/GFS"
            else -> "gfs_seamless" to "GFS"
        }
        val quaternaryGfsDeferred = async<OpenMeteoForecastResponse?> {
            if (!isBestMatchForeground) return@async null
            kotlinx.coroutines.withTimeoutOrNull(3_800L) {
                runCatching {
                    forecastService.getForecast(
                        latitude = queryLat,
                        longitude = queryLon,
                        elevation = queryElevation,
                        current = ecmwfCurrentParams,
                        minutely15 = null,
                        hourly = ecmwfHourlyParams,
                        daily = ecmwfDailyParams,
                        timezone = requestTimezone,
                        models = regionalQuaternaryModel.first,
                        cellSelection = "land"
                    )
                }.getOrNull()
            }
        }
        // 5th independent global/regional agency: UK Met Office (UKMO Seamless 1.5–10 km) — ranked #2 globally
        val quinaryUkmoDeferred = async<OpenMeteoForecastResponse?> {
            if (!isBestMatchForeground) return@async null
            kotlinx.coroutines.withTimeoutOrNull(3_800L) {
                runCatching {
                    forecastService.getForecast(
                        latitude = queryLat,
                        longitude = queryLon,
                        elevation = queryElevation,
                        current = ecmwfCurrentParams,
                        minutely15 = null,
                        hourly = ecmwfHourlyParams,
                        daily = ecmwfDailyParams,
                        timezone = requestTimezone,
                        models = com.example.model.WeatherProvider.UKMO.modelQuery,
                        cellSelection = "land"
                    )
                }.getOrNull()
            }
        }
        // Live ground-truth multi-station airport METAR weather station calibration (free NOAA Aviation Weather Center API,
        // automatically ignored for distant or mountain locations >350m elevation difference).
        val metarStationDeferred = async<com.example.util.MetarStationObservation?> {
            if (lightweightBackgroundMode) return@async null
            kotlinx.coroutines.withTimeoutOrNull(2_400L) {
                com.example.util.MetarStationCalibrator.fetchNearestLiveMetar(
                    latitude = queryLat,
                    longitude = queryLon,
                    targetElevationM = queryElevation ?: city.elevationMeters.takeIf { it > 0.0 } ?: 25.0
                )
            }
        }
        val effectiveAqiTtl = if (lightweightBackgroundMode) aqiBackgroundCacheTtlMs else aqiCacheTtlMs
        val cachedAqiEntry = aqiCache[city.id]?.takeIf { (nowMs - it.first) < effectiveAqiTtl }?.second
            ?: diskCache?.loadLatestBundleForCity(city.id)
                ?.takeIf { (nowMs - it.fetchedAtEpochMs) < effectiveAqiTtl }
                ?.airQuality
        val aqiDeferred = async {
            if (cachedAqiEntry != null) {
                null
            } else {
                kotlinx.coroutines.withTimeoutOrNull(3_000L) {
                    runCatching {
                        airQualityService.getAirQuality(
                            latitude = queryLat,
                            longitude = queryLon
                        )
                    }.getOrNull()
                }
            }
        }
        val openWeatherMapDeferred = async<com.example.network.OpenWeatherMapCurrentResponse?> { null }

        val forecastResponse = forecastDeferred.await()
        val secondaryResponse = secondaryEcmwfDeferred.await()
        val tertiaryResponse = tertiaryIconDeferred.await()
        val quaternaryResponse = quaternaryGfsDeferred.await()
        val quinaryResponse = quinaryUkmoDeferred.await()
        val metarStation = metarStationDeferred.await()
        val aqiResponse = aqiDeferred.await()
        val owmCurrent = openWeatherMapDeferred.await()

        val airQuality = if (aqiResponse?.current != null) {
            val c = aqiResponse.current
            AirQualityTelemetry(
                usAqi = (c.usAqi ?: city.cachedAqi).coerceAtLeast(5),
                europeanAqi = (c.europeanAqi ?: 20).coerceAtLeast(5),
                pm25 = c.pm25 ?: 5.8,
                pm10 = c.pm10 ?: 13.4,
                ozone = c.ozone ?: 54.0,
                nitrogenDioxide = c.nitrogenDioxide ?: 8.2,
                carbonMonoxide = c.carbonMonoxide ?: 175.0
            ).also { freshAqi ->
                aqiCache[city.id] = System.currentTimeMillis() to freshAqi
            }
        } else if (cachedAqiEntry != null) {
            cachedAqiEntry
        } else {
            AirQualityTelemetry(
                usAqi = city.cachedAqi,
                europeanAqi = (city.cachedAqi * 0.8).roundToInt(),
                pm25 = 6.2,
                pm10 = 14.0,
                ozone = 56.0,
                nitrogenDioxide = 9.1,
                carbonMonoxide = 180.0
            )
        }

        val activePrimary = forecastResponse?.takeIf { it.current != null && it.daily != null }
            ?: secondaryResponse?.takeIf { it.current != null && it.daily != null }
            ?: tertiaryResponse?.takeIf { it.current != null && it.daily != null }
            ?: quaternaryResponse?.takeIf { it.current != null && it.daily != null }
            ?: quinaryResponse?.takeIf { it.current != null && it.daily != null }

        val bundle = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            if (activePrimary != null) {
                mapLiveResponseToBundle(
                    city = city,
                    response = activePrimary,
                    secondaryResponse = secondaryResponse?.takeIf { it !== activePrimary && it.current != null },
                    tertiaryResponse = tertiaryResponse?.takeIf { it !== activePrimary && it.current != null },
                    quaternaryResponse = quaternaryResponse?.takeIf { it !== activePrimary && it.current != null },
                    quinaryResponse = quinaryResponse?.takeIf { it !== activePrimary && it.current != null },
                    quaternaryModelTag = regionalQuaternaryModel.second,
                    metarStation = metarStation,
                    airQuality = airQuality,
                    provider = provider,
                    openWeatherMapResponse = owmCurrent
                )
            } else {
                buildResilientFallbackBundle(city, airQuality, provider)
            }
        }

        // Never poison the memory cache, disk cache, or Room DB with synthetic offline fallback bundles;
        // if the network was briefly unavailable, the next request should retry live immediately.
        if (bundle.isLiveNetwork) {
            if (bundleCache.size >= 8 && !bundleCache.containsKey(cacheKey)) {
                val oldestKey = bundleCache.entries.minByOrNull { it.value.fetchedAtEpochMs }?.key
                if (oldestKey != null) bundleCache.remove(oldestKey)
            }
            bundleCache[cacheKey] = bundle
            diskCache?.saveBundle(bundle)

            // Always keep Room city cache synchronized with live bundle telemetry without thrashing SQLite on micro-float drift
            val hasMeaningfulChange = city.timezoneId != bundle.timezoneId ||
                city.cachedTempC.roundToInt() != bundle.current.tempC.roundToInt() ||
                city.cachedHighC.roundToInt() != bundle.current.highC.roundToInt() ||
                city.cachedLowC.roundToInt() != bundle.current.lowC.roundToInt() ||
                city.cachedWeatherCode != bundle.current.weatherCode ||
                city.cachedIsDay != bundle.current.isDay ||
                city.cachedAqi != bundle.airQuality.usAqi ||
                (System.currentTimeMillis() - city.lastUpdatedEpochMs) > 30 * 60 * 1000L
            if (hasMeaningfulChange) {
                val updatedEntity = city.copy(
                    cachedTempC = bundle.current.tempC,
                    cachedHighC = bundle.current.highC,
                    cachedLowC = bundle.current.lowC,
                    cachedWeatherCode = bundle.current.weatherCode,
                    cachedIsDay = bundle.current.isDay,
                    cachedAqi = bundle.airQuality.usAqi,
                    timezoneId = bundle.timezoneId,
                    elevationMeters = bundle.elevationMeters,
                    lastUpdatedEpochMs = System.currentTimeMillis()
                )
                runCatching { cityDao.upsertCity(updatedEntity) }
            }
        }

        bundle
    }

    private fun cloudCodeFromCover(cloudCover: Int): Int = when {
        cloudCover >= 80 -> 3
        cloudCover >= 40 -> 2
        cloudCover >= 15 -> 1
        else -> 0
    }

    internal fun resolveBestSnowAndWeatherCode(
        primaryCode: Int,
        secondaryCode: Int?,
        tertiaryCode: Int? = null,
        quaternaryCode: Int? = null,
        quinaryCode: Int? = null,
        tempC: Double,
        precipMm: Double,
        snowfallCm: Double,
        precipProb: Int,
        windSpeedKmh: Double,
        cloudCover: Int,
        freezingLevelM: Double?,
        elevationM: Double,
        hasStationRainConfirmation: Boolean = false
    ): Int {
        val pureSnowCodes = setOf(71, 73, 75, 77, 85, 86)
        val freezingRainCodes = setOf(56, 57, 66, 67)
        val stormSnowCodes = setOf(75, 86)
        val isBelowFreezingLevel = freezingLevelM != null && elevationM > 50.0 && freezingLevelM <= (elevationM + 100.0)
        val isColdEnoughForSnow = tempC <= 2.5 || isBelowFreezingLevel
        val hasActualSnowfall = snowfallCm >= 0.08 && isColdEnoughForSnow
        val isSnowCondition = (primaryCode in pureSnowCodes && isColdEnoughForSnow && (snowfallCm >= 0.05 || precipMm >= 0.20)) ||
            (primaryCode in freezingRainCodes && isColdEnoughForSnow && precipMm >= 0.20) ||
            (secondaryCode != null && secondaryCode in pureSnowCodes && isColdEnoughForSnow && (snowfallCm >= 0.08 || precipMm >= 0.25)) ||
            (tertiaryCode != null && tertiaryCode in pureSnowCodes && isColdEnoughForSnow && (snowfallCm >= 0.08 || precipMm >= 0.25)) ||
            (quinaryCode != null && quinaryCode in pureSnowCodes && isColdEnoughForSnow && (snowfallCm >= 0.08 || precipMm >= 0.25)) ||
            hasActualSnowfall ||
            (precipMm >= 0.35 && (tempC <= 1.5 || isBelowFreezingLevel))

        if (isSnowCondition) {
            val effectiveSnowCm = maxOf(
                snowfallCm,
                if (tempC <= 1.5 || isBelowFreezingLevel) precipMm * 0.75 else 0.0
            )
            return when {
                primaryCode in stormSnowCodes ||
                    (secondaryCode != null && secondaryCode in stormSnowCodes && effectiveSnowCm >= 0.25) ||
                    effectiveSnowCm >= 1.1 ||
                    (effectiveSnowCm >= 0.45 && windSpeedKmh >= 28.0) -> {
                    if (primaryCode == 86 || secondaryCode == 86) 86 else 75
                }
                effectiveSnowCm >= 0.22 || primaryCode == 73 || (secondaryCode == 73 && effectiveSnowCm >= 0.10) -> 73
                primaryCode in pureSnowCodes -> primaryCode
                primaryCode in freezingRainCodes && isColdEnoughForSnow -> primaryCode
                secondaryCode != null && secondaryCode in pureSnowCodes -> secondaryCode
                else -> 71
            }
        }

        // Preserve thunderstorm codes only when supported by real measurable precipitation
        if (primaryCode in 95..99 && (precipMm >= 0.30 || hasStationRainConfirmation || (precipProb >= 70 && precipMm >= 0.15))) {
            return primaryCode
        }
        if (secondaryCode != null && secondaryCode in 95..99 && precipProb >= 70 && precipMm >= 0.45) {
            return secondaryCode
        }

        var resolved = primaryCode

        // Downgrade dry/trace WMO rain, drizzle, shower, snow, or thunder codes when actual precipitation is negligible,
        // while preserving genuine light drizzle/rain (>= 0.12 mm/h, or >= 0.08 mm/h with multi-model / PoP confirmation).
        val isLiquidRainCode = resolved in 51..67 || resolved in 80..82
        if (isLiquidRainCode && !hasStationRainConfirmation) {
            val availableCodes = listOfNotNull(primaryCode, secondaryCode, tertiaryCode, quaternaryCode, quinaryCode)
            val agreeingRainModels = availableCodes.count { it in 51..67 || it in 80..89 || it in 95..99 }
            val hasMeasurableRain = precipMm >= 0.12 ||
                (precipMm >= 0.08 && (agreeingRainModels >= 2 || precipProb >= 55))
            if (!hasMeasurableRain) {
                resolved = cloudCodeFromCover(cloudCover)
            }
        } else if (resolved in pureSnowCodes && !isSnowCondition) {
            resolved = cloudCodeFromCover(cloudCover)
        } else if (resolved in 95..99 && !hasStationRainConfirmation && precipMm < 0.18) {
            resolved = cloudCodeFromCover(cloudCover)
        }

        if (resolved < 51 && (precipMm >= 0.35 || (precipProb >= 70 && precipMm >= 0.15))) {
            resolved = if (tempC <= 1.5) 71 else 61
        } else if (resolved in 0..2 && cloudCover >= 80) {
            resolved = 3
        } else if (resolved in 0..1 && cloudCover >= 55) {
            resolved = 2
        }
        return resolved
    }

    /**
     * Converts station/surface barometric pressure (hPa) at elevation [elevationMeters] and
     * ambient temperature [tempC] to equivalent Mean Sea-Level Pressure (MSLP) using the
     * standard hypsometric barometric reduction formula.
     */
    internal fun convertSurfacePressureToMsl(
        surfacePressureHpa: Double,
        elevationMeters: Double,
        tempC: Double
    ): Double {
        if (!surfacePressureHpa.isFinite() || surfacePressureHpa <= 0.0) return 1013.25
        val h = elevationMeters.coerceIn(0.0, 6000.0)
        if (h < 1.0) return surfacePressureHpa
        val lapseTerm = 0.0065 * h
        val denom = tempC.coerceIn(-60.0, 60.0) + lapseTerm + 273.15
        if (denom <= 100.0) return surfacePressureHpa
        val ratio = (1.0 - lapseTerm / denom).coerceIn(0.3, 1.0)
        return (surfacePressureHpa * Math.pow(ratio, -5.257)).coerceIn(870.0, 1085.0)
    }

    /**
     * Computes a physically realistic solar-arc + cloud-attenuated UV index fallback when
     * an upstream forecast model omits `uv_index`, preventing flat hardcoded daytime spikes.
     */
    internal fun estimateSolarUvFallback(
        sunProgress: Float,
        isDay: Boolean,
        dailyUvMax: Double,
        cloudCoverPercent: Int
    ): Double {
        if (!isDay || sunProgress <= 0.01f || sunProgress >= 0.99f) return 0.0
        val solarCurve = sin(Math.PI * sunProgress.toDouble()).coerceIn(0.0, 1.0)
        val cloudFraction = (cloudCoverPercent.coerceIn(0, 100) / 100.0)
        val cloudAttenuation = (1.0 - 0.72 * cloudFraction * cloudFraction * cloudFraction).coerceIn(0.22, 1.0)
        val raw = dailyUvMax.coerceIn(1.0, 13.0) * solarCurve * cloudAttenuation
        return ((raw * 10.0).roundToInt() / 10.0).coerceAtLeast(0.0)
    }

    /**
     * 5-Model Lead-Time-Adaptive Inverse-Spread Ensemble Consensus Fusion (v1.60):
     * - Short-range (0–48h): HR-LAM (0.30), ECMWF IFS (0.22), DWD ICON (0.18), Regional AROME/JMA/HRRR (0.16), UKMO (0.14).
     * - Extended-range (Days 3–10): ECMWF IFS (0.34), HR-LAM (0.24), UKMO (0.18), DWD ICON (0.14), Regional (0.10).
     * Down-weights any model that deviates from the ensemble median beyond [outlierThreshold].
     */
    internal fun blendMetric(
        primary: Double?,
        secondary: Double?,
        defaultVal: Double,
        useBlend: Boolean,
        tertiary: Double? = null,
        quaternary: Double? = null,
        quinary: Double? = null,
        isExtendedRange: Boolean = false,
        outlierThreshold: Double = 2.5,
        dampeningSlope: Double = 0.70
    ): Double {
        val p = primary?.takeIf { it.isFinite() }
        val s = secondary?.takeIf { it.isFinite() }
        val t = tertiary?.takeIf { it.isFinite() }
        val q = quaternary?.takeIf { it.isFinite() }
        val r = quinary?.takeIf { it.isFinite() }
        if (!useBlend) {
            return p ?: s ?: t ?: q ?: r ?: defaultVal
        }
        val wPrimary = if (isExtendedRange) 0.24 else 0.30
        val wSecondary = if (isExtendedRange) 0.34 else 0.22
        val wTertiary = if (isExtendedRange) 0.14 else 0.18
        val wQuaternary = if (isExtendedRange) 0.10 else 0.16
        val wQuinary = if (isExtendedRange) 0.18 else 0.14

        val samples = mutableListOf<Pair<Double, Double>>()
        if (p != null) samples.add(p to wPrimary)
        if (s != null) samples.add(s to wSecondary)
        if (t != null) samples.add(t to wTertiary)
        if (q != null) samples.add(q to wQuaternary)
        if (r != null) samples.add(r to wQuinary)
        if (samples.isEmpty()) return defaultVal
        if (samples.size == 1) return samples.first().first

        val sortedVals = samples.map { it.first }.sorted()
        val median = if (sortedVals.size % 2 == 1) {
            sortedVals[sortedVals.size / 2]
        } else {
            (sortedVals[sortedVals.size / 2 - 1] + sortedVals[sortedVals.size / 2]) / 2.0
        }

        var weightedSum = 0.0
        var totalWeight = 0.0
        for ((value, baseW) in samples) {
            val deviation = abs(value - median)
            // Inverse-variance outlier dampening tuned per meteorological variable
            val spreadDampening = if (deviation > outlierThreshold) {
                1.0 / (1.0 + (deviation - outlierThreshold) * dampeningSlope)
            } else {
                1.0
            }
            val w = baseW * spreadDampening
            weightedSum += value * w
            totalWeight += w
        }
        return if (totalWeight > 0.0) weightedSum / totalWeight else median
    }

    /**
     * Circular vector mean for wind direction angles (degrees 0..359) across up to 5 agencies
     * so North wrap-around (e.g. 355° and 5°) averages cleanly to 0° instead of 180°.
     */
    private fun blendWindDirectionDeg(
        primary: Int?,
        secondary: Int?,
        defaultVal: Int,
        useBlend: Boolean,
        tertiary: Int? = null,
        quaternary: Int? = null,
        quinary: Int? = null
    ): Int {
        if (!useBlend) return ((primary ?: secondary ?: tertiary ?: quaternary ?: quinary ?: defaultVal) % 360 + 360) % 360
        val samples = mutableListOf<Pair<Int, Double>>()
        if (primary != null) samples.add(primary to 0.30)
        if (secondary != null) samples.add(secondary to 0.22)
        if (tertiary != null) samples.add(tertiary to 0.18)
        if (quaternary != null) samples.add(quaternary to 0.16)
        if (quinary != null) samples.add(quinary to 0.14)
        if (samples.isEmpty()) return ((defaultVal % 360) + 360) % 360
        if (samples.size == 1) return ((samples.first().first % 360) + 360) % 360
        var sumSin = 0.0
        var sumCos = 0.0
        for ((deg, w) in samples) {
            val rad = Math.toRadians(deg.toDouble())
            sumSin += sin(rad) * w
            sumCos += cos(rad) * w
        }
        val avgDeg = Math.toDegrees(kotlin.math.atan2(sumSin, sumCos))
        return ((avgDeg.roundToInt() % 360) + 360) % 360
    }

    internal fun computeForecastConfidencePercent(
        activeModelCount: Int,
        ensembleSpreadTempC: Double,
        hasMetarLock: Boolean,
        metarStationCount: Int
    ): Int {
        val baseScore = when {
            activeModelCount >= 5 -> 93
            activeModelCount == 4 -> 90
            activeModelCount == 3 -> 87
            activeModelCount == 2 -> 83
            else -> 78
        }
        val spreadPenalty = when {
            ensembleSpreadTempC <= 0.5 -> 0
            ensembleSpreadTempC <= 1.2 -> 2
            ensembleSpreadTempC <= 2.2 -> 5
            ensembleSpreadTempC <= 3.5 -> 10
            else -> 16
        }
        val metarBonus = when {
            hasMetarLock && metarStationCount >= 2 -> 5
            hasMetarLock -> 3
            else -> 0
        }
        return (baseScore - spreadPenalty + metarBonus).coerceIn(58, 99)
    }

    private fun mapLiveResponseToBundle(
        city: SavedCityEntity,
        response: OpenMeteoForecastResponse,
        secondaryResponse: OpenMeteoForecastResponse?,
        tertiaryResponse: OpenMeteoForecastResponse? = null,
        quaternaryResponse: OpenMeteoForecastResponse? = null,
        quinaryResponse: OpenMeteoForecastResponse? = null,
        quaternaryModelTag: String = "GFS",
        metarStation: com.example.util.MetarStationObservation? = null,
        airQuality: AirQualityTelemetry,
        provider: com.example.model.WeatherProvider,
        openWeatherMapResponse: com.example.network.OpenWeatherMapCurrentResponse? = null
    ): CityWeatherBundle {
        val currentDto = response.current
            ?: throw IllegalStateException("Open-Meteo response missing current block")
        val dailyDto = response.daily
            ?: throw IllegalStateException("Open-Meteo response missing daily block")
        val hourlyDto = response.hourly
        val minutely15Dto = response.minutely15 ?: secondaryResponse?.minutely15 ?: tertiaryResponse?.minutely15
        val secondaryCurrent = secondaryResponse?.current
        val secondaryHourly = secondaryResponse?.hourly
        val secondaryDaily = secondaryResponse?.daily
        val tertiaryCurrent = tertiaryResponse?.current
        val tertiaryHourly = tertiaryResponse?.hourly
        val tertiaryDaily = tertiaryResponse?.daily
        val quaternaryCurrent = quaternaryResponse?.current
        val quaternaryHourly = quaternaryResponse?.hourly
        val quaternaryDaily = quaternaryResponse?.daily
        val quinaryCurrent = quinaryResponse?.current
        val quinaryHourly = quinaryResponse?.hourly
        val quinaryDaily = quinaryResponse?.daily
        val useEnsembleBlend = provider == com.example.model.WeatherProvider.BEST_MATCH &&
            (secondaryResponse != null || tertiaryResponse != null || quaternaryResponse != null || quinaryResponse != null)

        val effectiveElevation = (
            response.elevation?.takeIf { it > 0.0 }
                ?: city.elevationMeters.takeIf { it > 0.0 }
                ?: 25.0
            ).coerceAtLeast(5.0)
        // Re-verify METAR elevation proximity against the authoritative 90m Copernicus DEM altitude
        val activeMetar = metarStation?.takeIf {
            abs(effectiveElevation - it.stationElevationM) <= 350.0 && it.cressmanWeight >= 0.05
        }
        val metarWeight = activeMetar?.cressmanWeight ?: 0.0

        val participatingModelTags = mutableListOf<String>()
        if (provider == com.example.model.WeatherProvider.BEST_MATCH) {
            participatingModelTags.add("HR-LAM")
            if (secondaryCurrent != null) participatingModelTags.add("ECMWF")
            if (tertiaryCurrent != null) participatingModelTags.add("ICON")
            if (quaternaryCurrent != null) participatingModelTags.add(quaternaryModelTag)
            if (quinaryCurrent != null) participatingModelTags.add("UKMO")
        } else {
            participatingModelTags.add(provider.displayName.substringBefore(" ("))
        }
        if (activeMetar != null) {
            val stationSuffix = if (activeMetar.stationCount > 1) {
                "METAR ${activeMetar.icaoId}+${activeMetar.stationCount - 1}"
            } else {
                "METAR ${activeMetar.icaoId}"
            }
            participatingModelTags.add(stationSuffix)
        }
        val activeModelCount = participatingModelTags.size
        val activeModelsSummary = if (activeModelCount > 1) {
            "${activeModelCount}-Source Fusion • ${participatingModelTags.drop(1).joinToString(" + ")}"
        } else {
            participatingModelTags.firstOrNull() ?: "Open-Meteo"
        }

        // Use Open-Meteo's server-side 90m Copernicus DEM downscaled temperature directly (0 client drift across devices)
        val lapseRateCorrectionC = 0.0

        val baseTempC = blendMetric(
            currentDto.temperature2m,
            secondaryCurrent?.temperature2m,
            city.cachedTempC,
            useEnsembleBlend,
            tertiaryCurrent?.temperature2m,
            quaternaryCurrent?.temperature2m,
            quinaryCurrent?.temperature2m
        ) + lapseRateCorrectionC
        val tempSamples = listOfNotNull(
            currentDto.temperature2m,
            if (useEnsembleBlend) secondaryCurrent?.temperature2m else null,
            if (useEnsembleBlend) tertiaryCurrent?.temperature2m else null,
            if (useEnsembleBlend) quaternaryCurrent?.temperature2m else null,
            if (useEnsembleBlend) quinaryCurrent?.temperature2m else null,
            activeMetar?.tempC?.takeIf { abs(it - baseTempC) <= 8.0 }
        )
        val ensembleSpreadTempC = if (tempSamples.size >= 2) {
            (((tempSamples.max() - tempSamples.min()) / 2.0) * 10.0).roundToInt() / 10.0
        } else {
            0.0
        }
        // Apply Cressman ground-truth METAR thermometer calibration.
        // Note: MetarStationCalibrator.parseBestStation ALREADY applies the single-pass ISA environmental
        // lapse-rate height adjustment (clamped to ±2.2°C), so we never subtract lapse rate a second time here!
        val metarAdjustedTempC = activeMetar?.tempC?.let { lapseAdjustedObsT ->
            if (abs(lapseAdjustedObsT - baseTempC) <= 8.0) {
                baseTempC * (1.0 - metarWeight) + lapseAdjustedObsT * metarWeight
            } else {
                baseTempC
            }
        } ?: baseTempC
        val liveTempBiasC = (metarAdjustedTempC - baseTempC).coerceIn(-3.5, 3.5)
        val owmTemp = openWeatherMapResponse?.main?.temp?.let { it + lapseRateCorrectionC }
        val currentTempC = if (owmTemp != null) (metarAdjustedTempC * 0.65 + owmTemp * 0.35) else metarAdjustedTempC

        val baseFeelsC = blendMetric(
            currentDto.apparentTemperature,
            secondaryCurrent?.apparentTemperature,
            currentTempC,
            useEnsembleBlend,
            tertiaryCurrent?.apparentTemperature,
            quaternaryCurrent?.apparentTemperature,
            quinaryCurrent?.apparentTemperature,
            outlierThreshold = 2.5,
            dampeningSlope = 0.70
        ) + lapseRateCorrectionC + liveTempBiasC
        val owmFeels = openWeatherMapResponse?.main?.feelsLike?.let { it + lapseRateCorrectionC }
        val currentFeelsC = if (owmFeels != null) (baseFeelsC * 0.65 + owmFeels * 0.35) else baseFeelsC

        val baseHumidity = blendMetric(
            currentDto.relativeHumidity2m?.toDouble(),
            secondaryCurrent?.relativeHumidity2m?.toDouble(),
            58.0,
            useEnsembleBlend,
            tertiaryCurrent?.relativeHumidity2m?.toDouble(),
            quaternaryCurrent?.relativeHumidity2m?.toDouble(),
            quinaryCurrent?.relativeHumidity2m?.toDouble(),
            outlierThreshold = 15.0,
            dampeningSlope = 0.45
        )
        val metarCalibratedHumidity = activeMetar?.relativeHumidity?.let { obsRh ->
            (baseHumidity * (1.0 - metarWeight) + obsRh * metarWeight).roundToInt().coerceIn(5, 100)
        } ?: baseHumidity.roundToInt().coerceIn(5, 100)
        val liveHumidityBiasPct = (metarCalibratedHumidity - baseHumidity).coerceIn(-12.0, 12.0)
        val owmHumidity = openWeatherMapResponse?.main?.humidity?.coerceIn(5, 100)
        val currentHumidity = if (owmHumidity != null) {
            (metarCalibratedHumidity * 0.65 + owmHumidity * 0.35).roundToInt().coerceIn(5, 100)
        } else {
            metarCalibratedHumidity
        }

        val baseWindSpeed = blendMetric(
            currentDto.windSpeed10m,
            secondaryCurrent?.windSpeed10m,
            10.0,
            useEnsembleBlend,
            tertiaryCurrent?.windSpeed10m,
            quaternaryCurrent?.windSpeed10m,
            quinaryCurrent?.windSpeed10m,
            outlierThreshold = 7.0,
            dampeningSlope = 0.55
        ).coerceAtLeast(0.0)
        val metarCalibratedWind = activeMetar?.windSpeedKmh?.let { obsW ->
            val windW = metarWeight * 0.75
            (baseWindSpeed * (1.0 - windW) + obsW * windW).coerceAtLeast(0.0)
        } ?: baseWindSpeed
        // OpenWeatherMap returns metric wind speed in m/s — convert to km/h (* 3.6) before blending!
        val owmWindKmh = openWeatherMapResponse?.wind?.speed?.let { (it * 3.6).coerceAtLeast(0.0) }
        val currentWindSpeed = if (owmWindKmh != null) (metarCalibratedWind * 0.65 + owmWindKmh * 0.35) else metarCalibratedWind

        val blendedWindGusts = blendMetric(
            currentDto.windGusts10m,
            secondaryCurrent?.windGusts10m,
            currentWindSpeed * 1.32,
            useEnsembleBlend,
            tertiaryCurrent?.windGusts10m,
            quaternaryCurrent?.windGusts10m,
            quinaryCurrent?.windGusts10m,
            outlierThreshold = 10.0,
            dampeningSlope = 0.50
        )
        val metarCalibratedGusts = activeMetar?.windGustKmh?.let { obsG ->
            maxOf(blendedWindGusts * (1.0 - metarWeight * 0.65) + obsG * (metarWeight * 0.65), currentWindSpeed)
        } ?: blendedWindGusts
        val owmGustKmh = openWeatherMapResponse?.wind?.gust?.let { (it * 3.6).coerceAtLeast(0.0) }
        val currentWindGusts = (
            if (owmGustKmh != null) (metarCalibratedGusts * 0.65 + owmGustKmh * 0.35) else metarCalibratedGusts
        ).coerceAtLeast(currentWindSpeed)
        val currentWindDir = blendWindDirectionDeg(
            primary = currentDto.windDirection10m,
            secondary = secondaryCurrent?.windDirection10m,
            defaultVal = activeMetar?.windDirectionDeg ?: openWeatherMapResponse?.wind?.deg ?: 180,
            useBlend = useEnsembleBlend,
            tertiary = tertiaryCurrent?.windDirection10m,
            quaternary = quaternaryCurrent?.windDirection10m,
            quinary = quinaryCurrent?.windDirection10m
        )
        val currentCloudCover = blendMetric(
            currentDto.cloudCover?.toDouble(),
            secondaryCurrent?.cloudCover?.toDouble(),
            20.0,
            useEnsembleBlend,
            tertiaryCurrent?.cloudCover?.toDouble(),
            quaternaryCurrent?.cloudCover?.toDouble(),
            quinaryCurrent?.cloudCover?.toDouble(),
            outlierThreshold = 18.0,
            dampeningSlope = 0.40
        ).roundToInt().coerceIn(0, 100)
        val surfaceFallbackMsl = currentDto.surfacePressure
            ?.takeIf { it > 0.0 }
            ?.let { convertSurfacePressureToMsl(it, effectiveElevation, currentTempC) }

        val rawTodayHigh = blendMetric(
            dailyDto.temperature2mMax?.firstOrNull(),
            secondaryDaily?.temperature2mMax?.firstOrNull(),
            currentTempC + 3.0,
            useEnsembleBlend,
            tertiaryDaily?.temperature2mMax?.firstOrNull(),
            quaternaryDaily?.temperature2mMax?.firstOrNull(),
            quinaryDaily?.temperature2mMax?.firstOrNull()
        ) + lapseRateCorrectionC
        val rawTodayLow = blendMetric(
            dailyDto.temperature2mMin?.firstOrNull(),
            secondaryDaily?.temperature2mMin?.firstOrNull(),
            currentTempC - 3.0,
            useEnsembleBlend,
            tertiaryDaily?.temperature2mMin?.firstOrNull(),
            quaternaryDaily?.temperature2mMin?.firstOrNull(),
            quinaryDaily?.temperature2mMin?.firstOrNull()
        ) + lapseRateCorrectionC
        val todayHigh = maxOf(rawTodayHigh, currentTempC)
        val todayLow = minOf(rawTodayLow, currentTempC)

        val responseTz = response.timezone?.trim()
            ?.takeIf { isValidTimezoneId(it) }
            ?.let { resolveEffectiveTimezoneId(it) }
        val effectiveTimezone = responseTz ?: resolveEffectiveTimezoneForCity(
            timezoneId = city.timezoneId,
            latitude = city.latitude,
            longitude = city.longitude,
            countryName = city.countryName
        )
        val liveClockLabel = formatLiveClockInTimezone(effectiveTimezone)
        val liveDateIso = formatLiveDateIsoInTimezone(effectiveTimezone)

        val todaySunriseClock = extractClockTime(dailyDto.sunrise?.firstOrNull().orEmpty(), "06:30")
        val todaySunsetClock = extractClockTime(dailyDto.sunset?.firstOrNull().orEmpty(), "18:00")

        val tz = TimeZone.getTimeZone(effectiveTimezone)
        val nowCalendar = Calendar.getInstance(tz)
        val currentMinuteOfHour = nowCalendar.get(Calendar.MINUTE).coerceIn(0, 59)
        val quarterMinute = (currentMinuteOfHour / 15) * 15
        val liveHourPrefix = SimpleDateFormat("yyyy-MM-dd'T'HH", Locale.US).apply { timeZone = tz }
            .format(nowCalendar.time)
        val liveQuarterPrefix = String.format(Locale.US, "%s:%02d", liveHourPrefix, quarterMinute)
        val currentTimeStr = currentDto.time.orEmpty()

        val hourlyTimes = hourlyDto?.time.orEmpty()
        // Align strictly to Open-Meteo's authoritative server timestamp first so devices with
        // slightly different local clocks always display the exact same "Now" hour & precipitation probability.
        val serverHourPrefix = currentTimeStr.take(13).takeIf { it.length == 13 }
        val startIndex = resolveHourlyStartIndex(
            hourlyTimes = hourlyTimes,
            serverHourPrefix = serverHourPrefix,
            liveHourPrefix = liveHourPrefix,
            targetDateIso = currentTimeStr.take(10).takeIf { it.length == 10 } ?: liveDateIso
        )

        val resolvedCurrentIsDay = (currentDto.isDay ?: 1) == 1
        // Exact ISO-timestamp index offsets so secondary/tertiary/quaternary models stay 100% hour-aligned even across DST/midnight
        val primaryStartIso = hourlyTimes.getOrNull(startIndex).orEmpty()
        val secondaryTimeOffset = if (primaryStartIso.length >= 13 && secondaryHourly?.time != null) {
            val match = secondaryHourly.time.indexOfFirst { it.startsWith(primaryStartIso.take(13)) }
            if (match >= 0) match - startIndex else 0
        } else 0
        val tertiaryTimeOffset = if (primaryStartIso.length >= 13 && tertiaryHourly?.time != null) {
            val match = tertiaryHourly.time.indexOfFirst { it.startsWith(primaryStartIso.take(13)) }
            if (match >= 0) match - startIndex else 0
        } else 0
        val quaternaryTimeOffset = if (primaryStartIso.length >= 13 && quaternaryHourly?.time != null) {
            val match = quaternaryHourly.time.indexOfFirst { it.startsWith(primaryStartIso.take(13)) }
            if (match >= 0) match - startIndex else 0
        } else 0
        val quinaryTimeOffset = if (primaryStartIso.length >= 13 && quinaryHourly?.time != null) {
            val match = quinaryHourly.time.indexOfFirst { it.startsWith(primaryStartIso.take(13)) }
            if (match >= 0) match - startIndex else 0
        } else 0

        val modelPressure = blendMetric(
            currentDto.pressureMsl?.takeIf { it > 0.0 }
                ?: hourlyDto?.pressureMsl?.getOrNull(startIndex)?.takeIf { it > 0.0 }
                ?: surfaceFallbackMsl,
            secondaryCurrent?.pressureMsl?.takeIf { it > 0.0 }
                ?: secondaryHourly?.pressureMsl?.getOrNull(startIndex + secondaryTimeOffset)?.takeIf { it > 0.0 },
            1013.25,
            useEnsembleBlend,
            tertiaryCurrent?.pressureMsl?.takeIf { it > 0.0 }
                ?: tertiaryHourly?.pressureMsl?.getOrNull(startIndex + tertiaryTimeOffset)?.takeIf { it > 0.0 },
            quaternaryCurrent?.pressureMsl?.takeIf { it > 0.0 }
                ?: quaternaryHourly?.pressureMsl?.getOrNull(startIndex + quaternaryTimeOffset)?.takeIf { it > 0.0 },
            quinaryCurrent?.pressureMsl?.takeIf { it > 0.0 }
                ?: quinaryHourly?.pressureMsl?.getOrNull(startIndex + quinaryTimeOffset)?.takeIf { it > 0.0 },
            outlierThreshold = 3.0,
            dampeningSlope = 0.75
        )
        // Airport QNH barometers are calibrated to ±0.3 hPa and smoothly anchor MSL pressure over 45 km
        val currentPressure = activeMetar?.pressureMslHpa?.takeIf { abs(it - modelPressure) <= 18.0 }?.let { obsP ->
            val pWeight = (metarWeight * 1.15).coerceAtMost(0.50)
            modelPressure * (1.0 - pWeight) + obsP * pWeight
        } ?: modelPressure
        val liveSunProgressNow = computeSunProgress(
            currentTimeStr = "${liveDateIso}T$liveClockLabel",
            sunriseClock = todaySunriseClock,
            sunsetClock = todaySunsetClock
        )
        val todayDailyUvMaxEst = blendMetric(
            dailyDto.uvIndexMax?.firstOrNull(),
            secondaryDaily?.uvIndexMax?.firstOrNull(),
            5.0,
            useEnsembleBlend,
            tertiaryDaily?.uvIndexMax?.firstOrNull(),
            quaternaryDaily?.uvIndexMax?.firstOrNull(),
            quinaryDaily?.uvIndexMax?.firstOrNull()
        ).coerceAtLeast(1.0)
        val currentFallbackUv = estimateSolarUvFallback(
            sunProgress = liveSunProgressNow,
            isDay = resolvedCurrentIsDay,
            dailyUvMax = todayDailyUvMaxEst,
            cloudCoverPercent = currentCloudCover
        )
        val currentUv = if (!resolvedCurrentIsDay) {
            0.0
        } else {
            blendMetric(
                currentDto.uvIndex ?: hourlyDto?.uvIndex?.getOrNull(startIndex),
                secondaryHourly?.uvIndex?.getOrNull(startIndex + secondaryTimeOffset),
                currentFallbackUv,
                useEnsembleBlend,
                tertiaryHourly?.uvIndex?.getOrNull(startIndex + tertiaryTimeOffset),
                quaternaryHourly?.uvIndex?.getOrNull(startIndex + quaternaryTimeOffset),
                quinaryHourly?.uvIndex?.getOrNull(startIndex + quinaryTimeOffset)
            ).coerceAtLeast(0.0)
        }

        // Assimilate current 15-minute nowcast slot AND extract the next 2 hours (8 x 15-min slots) for Precision Observatory
        val minutelyTimes = minutely15Dto?.time.orEmpty()
        val minutelyIndex = minutelyTimes.indexOfFirst { it.startsWith(liveQuarterPrefix) }
            .takeIf { it >= 0 }
            ?: minutelyTimes.indexOfFirst { it.startsWith(liveHourPrefix) }.takeIf { it >= 0 }
            ?: 0
        val nowcastPrecipMm = minutely15Dto?.precipitation?.getOrNull(minutelyIndex) ?: 0.0
        val nowcastSnowCm = minutely15Dto?.snowfall?.getOrNull(minutelyIndex) ?: 0.0
        val nowcastCode = minutely15Dto?.weatherCode?.getOrNull(minutelyIndex)

        val minutely15Nowcast = buildList {
            if (minutely15Dto != null && minutelyTimes.isNotEmpty()) {
                val endIdx = minOf(minutelyIndex + 8, minutelyTimes.size)
                for (mIdx in minutelyIndex until endIdx) {
                    val rawSlotTime = minutelyTimes[mIdx]
                    val slotLabel = if (mIdx == minutelyIndex) {
                        "Now"
                    } else {
                        val clock = rawSlotTime.substringAfter('T', "").take(5)
                        clock.ifBlank { "+${(mIdx - minutelyIndex) * 15}m" }
                    }
                    // Open-Meteo `minutely_15` precipitation is mm per 15-min step -> multiply by 4 for mm/h rate
                    val stepMm = (minutely15Dto.precipitation.getOrNull(mIdx)
                        ?: minutely15Dto.rain.getOrNull(mIdx)
                        ?: 0.0).coerceAtLeast(0.0)
                    val rateMmPerHr = ((stepMm * 4.0) * 10.0).roundToInt() / 10.0
                    val snowStep = (minutely15Dto.snowfall?.getOrNull(mIdx) ?: 0.0).coerceAtLeast(0.0)
                    val slotCode = minutely15Dto.weatherCode.getOrNull(mIdx) ?: 0
                    add(
                        com.example.model.Minutely15Point(
                            timeLabel = slotLabel,
                            precipMmPerHour = rateMmPerHr,
                            snowfallCm = snowStep,
                            weatherCode = slotCode
                        )
                    )
                }
            }
        }

        val currentSnowfallCm = maxOf(
            currentDto.snowfall ?: 0.0,
            nowcastSnowCm,
            if (useEnsembleBlend) (secondaryCurrent?.snowfall ?: 0.0) else 0.0,
            if (useEnsembleBlend) (quinaryCurrent?.snowfall ?: 0.0) else 0.0
        )

        val primaryLivePrecipMm = maxOf(
            currentDto.precipitation ?: 0.0,
            currentDto.rain ?: 0.0,
            currentDto.showers ?: 0.0
        )
        val secondaryLivePrecipMm = maxOf(
            secondaryCurrent?.precipitation ?: 0.0,
            secondaryCurrent?.rain ?: 0.0,
            secondaryCurrent?.showers ?: 0.0
        )
        val tertiaryLivePrecipMm = maxOf(
            tertiaryCurrent?.precipitation ?: 0.0,
            tertiaryCurrent?.rain ?: 0.0,
            tertiaryCurrent?.showers ?: 0.0
        )
        val quaternaryLivePrecipMm = maxOf(
            quaternaryCurrent?.precipitation ?: 0.0,
            quaternaryCurrent?.rain ?: 0.0,
            quaternaryCurrent?.showers ?: 0.0
        )
        val quinaryLivePrecipMm = maxOf(
            quinaryCurrent?.precipitation ?: 0.0,
            quinaryCurrent?.rain ?: 0.0,
            quinaryCurrent?.showers ?: 0.0
        )
        val blendedLivePrecipMm = blendMetric(
            primary = primaryLivePrecipMm,
            secondary = if (useEnsembleBlend) secondaryLivePrecipMm else null,
            defaultVal = 0.0,
            useBlend = useEnsembleBlend,
            tertiary = if (useEnsembleBlend) tertiaryLivePrecipMm else null,
            quaternary = if (useEnsembleBlend) quaternaryLivePrecipMm else null,
            quinary = if (useEnsembleBlend) quinaryLivePrecipMm else null
        )

        val owmRain = openWeatherMapResponse?.rain?.rain1h ?: openWeatherMapResponse?.rain?.rain3h?.div(3.0)
        val hasMetarPrecipConfirmation = activeMetar != null &&
            (activeMetar.confirmsLiquidRain || activeMetar.confirmsSnow || activeMetar.confirmsThunderstorm)
        val hasStationRainConfirmation = (owmRain != null && owmRain >= 0.20) || hasMetarPrecipConfirmation
        val currentModelCodes = listOfNotNull(
            currentDto.weatherCode,
            if (useEnsembleBlend) secondaryCurrent?.weatherCode else null,
            if (useEnsembleBlend) tertiaryCurrent?.weatherCode else null,
            if (useEnsembleBlend) quaternaryCurrent?.weatherCode else null,
            if (useEnsembleBlend) quinaryCurrent?.weatherCode else null
        )
        val rainModelCount = currentModelCodes.count {
            it in 51..67 || it in 80..89 || it in 95..99
        }
        val activeMeasurableModels = listOfNotNull(
            primaryLivePrecipMm,
            if (useEnsembleBlend && secondaryCurrent != null) secondaryLivePrecipMm else null,
            if (useEnsembleBlend && tertiaryCurrent != null) tertiaryLivePrecipMm else null,
            if (useEnsembleBlend && quaternaryCurrent != null) quaternaryLivePrecipMm else null,
            if (useEnsembleBlend && quinaryCurrent != null) quinaryLivePrecipMm else null
        ).count { it >= 0.10 }

        // Convert 15-min precipitation step (mm per 15 min) to true hourly rate (mm/h) for direct comparison with hourly models
        val nowcastRateMmPerHr = (nowcastPrecipMm * 4.0).coerceAtLeast(0.0)
        // Prevent trace virga (< 0.16 mm/h) from overriding dry ground conditions while catching real sub-hourly rain onset
        val trustedNowcastPrecipMm = if (
            nowcastRateMmPerHr >= 0.25 ||
            (nowcastRateMmPerHr >= 0.16 && (blendedLivePrecipMm >= 0.08 || activeMeasurableModels >= 1 || !useEnsembleBlend))
        ) {
            nowcastRateMmPerHr
        } else {
            0.0
        }
        val fusedCurrentPrecipMm = when {
            hasStationRainConfirmation -> maxOf(blendedLivePrecipMm, trustedNowcastPrecipMm, owmRain ?: 0.0, 0.25).coerceAtLeast(0.0)
            useEnsembleBlend && currentModelCodes.size >= 2 && activeMeasurableModels == 0 && trustedNowcastPrecipMm < 0.25 -> 0.0
            trustedNowcastPrecipMm >= 0.25 && blendedLivePrecipMm >= 0.05 ->
                (trustedNowcastPrecipMm * 0.55 + blendedLivePrecipMm * 0.45).coerceAtLeast(0.0)
            else -> maxOf(blendedLivePrecipMm, trustedNowcastPrecipMm).coerceAtLeast(0.0)
        }

        val candidateProbs = listOfNotNull(
            hourlyDto?.precipitationProbability?.getOrNull(startIndex),
            if (useEnsembleBlend) secondaryHourly?.precipitationProbability?.getOrNull(startIndex + secondaryTimeOffset) else null,
            if (useEnsembleBlend) tertiaryHourly?.precipitationProbability?.getOrNull(startIndex + tertiaryTimeOffset) else null,
            if (useEnsembleBlend) quaternaryHourly?.precipitationProbability?.getOrNull(startIndex + quaternaryTimeOffset) else null,
            if (useEnsembleBlend) quinaryHourly?.precipitationProbability?.getOrNull(startIndex + quinaryTimeOffset) else null
        )
        val rawCurrentProb = if (candidateProbs.isNotEmpty()) {
            candidateProbs.average().roundToInt().coerceIn(0, 100)
        } else {
            if (fusedCurrentPrecipMm >= 0.15 || hasStationRainConfirmation) 80 else 0
        }
        val currentFreezingLevelM = hourlyDto?.freezingLevelHeight?.getOrNull(startIndex)
            ?: secondaryHourly?.freezingLevelHeight?.getOrNull(startIndex + secondaryTimeOffset)
            ?: tertiaryHourly?.freezingLevelHeight?.getOrNull(startIndex + tertiaryTimeOffset)
            ?: quaternaryHourly?.freezingLevelHeight?.getOrNull(startIndex + quaternaryTimeOffset)
            ?: quinaryHourly?.freezingLevelHeight?.getOrNull(startIndex + quinaryTimeOffset)

        val owmId = openWeatherMapResponse?.weather?.firstOrNull()?.id
        val owmWmoCode = if (owmId != null) com.example.network.mapOwmIdToWmoCode(owmId) else null
        val rawPrimaryCode = owmWmoCode ?: (currentDto.weatherCode ?: nowcastCode ?: 0)
        // Ground-truth airport METAR present-weather assimilation (within 35 km & 45 min)
        val metarObservedWmoCode = activeMetar?.takeIf {
            val ageMin = ((System.currentTimeMillis() - it.observedAtEpochMs) / 60_000L).coerceAtLeast(0L)
            it.distanceKm <= 35.0 && ageMin <= 45L
        }?.let { obs ->
            when {
                obs.confirmsThunderstorm -> 95
                obs.confirmsSnow -> if (fusedCurrentPrecipMm >= 1.8) 73 else 71
                obs.confirmsLiquidRain -> when {
                    fusedCurrentPrecipMm >= 6.0 -> 65
                    fusedCurrentPrecipMm >= 2.0 -> 63
                    else -> 61
                }
                else -> null
            }
        }
        val hasConfirmedCurrentRain = hasStationRainConfirmation ||
            fusedCurrentPrecipMm >= 0.12 ||
            (rainModelCount >= 2 && fusedCurrentPrecipMm >= 0.08) ||
            (currentModelCodes.size == 1 && rawPrimaryCode in 51..82 && primaryLivePrecipMm >= 0.12)
        val effectivePrimaryCurrentCode = when {
            metarObservedWmoCode != null -> metarObservedWmoCode
            (rawPrimaryCode in 51..67 || rawPrimaryCode in 80..82) && !hasConfirmedCurrentRain ->
                cloudCodeFromCover(currentCloudCover)
            rawPrimaryCode in 51..99 -> rawPrimaryCode
            nowcastCode != null && nowcastCode in 51..99 && trustedNowcastPrecipMm >= 0.25 -> nowcastCode
            rainModelCount >= 2 && fusedCurrentPrecipMm >= 0.12 ->
                currentModelCodes.firstOrNull { it in 51..99 } ?: rawPrimaryCode
            else -> rawPrimaryCode
        }

        val fusedCurrentCode = resolveBestSnowAndWeatherCode(
            primaryCode = effectivePrimaryCurrentCode,
            secondaryCode = if (useEnsembleBlend) secondaryCurrent?.weatherCode else null,
            tertiaryCode = if (useEnsembleBlend) tertiaryCurrent?.weatherCode else null,
            quaternaryCode = if (useEnsembleBlend) quaternaryCurrent?.weatherCode else null,
            quinaryCode = if (useEnsembleBlend) quinaryCurrent?.weatherCode else null,
            tempC = currentTempC,
            precipMm = fusedCurrentPrecipMm,
            snowfallCm = currentSnowfallCm,
            precipProb = rawCurrentProb,
            windSpeedKmh = currentWindSpeed,
            cloudCover = currentCloudCover,
            freezingLevelM = currentFreezingLevelM,
            elevationM = effectiveElevation,
            hasStationRainConfirmation = hasStationRainConfirmation
        )
        val fusedCurrentProb = when {
            fusedCurrentCode in 0..1 && fusedCurrentPrecipMm < 0.05 && currentCloudCover < 25 -> minOf(rawCurrentProb, 15)
            fusedCurrentCode in 51..82 && rawCurrentProb < 50 -> 50
            else -> rawCurrentProb
        }

        val hourlyList = mutableListOf<HourlyForecastItem>()
        val count = minOf(24, (hourlyTimes.size - startIndex).coerceAtLeast(0))
        for (i in 0 until count) {
            val idx = startIndex + i
            val sIdx = idx + secondaryTimeOffset
            val tIdx = idx + tertiaryTimeOffset
            val qIdx = idx + quaternaryTimeOffset
            val rIdx = idx + quinaryTimeOffset
            // Smooth Kalman-style 3-hour live-station bias decay so +1h, +2h & +3h glide seamlessly from Now
            val biasDecayWeight = when (i) {
                1 -> 0.60
                2 -> 0.30
                3 -> 0.12
                else -> 0.0
            }
            val decayingLiveBiasC = liveTempBiasC * biasDecayWeight
            val decayingHumidityBias = liveHumidityBiasPct * biasDecayWeight
            val rawTime = hourlyTimes.getOrNull(idx).orEmpty()
            val rawHourClock = formatIsoHourLabel(rawTime)
            val hourLabel = if (i == 0) "Now" else rawHourClock
            val apiIsDay = (hourlyDto?.isDay?.getOrNull(idx) ?: currentDto.isDay ?: 1) == 1
            val resolvedIsDay = if (i == 0) resolvedCurrentIsDay else apiIsDay

            val hTemp = if (i == 0) {
                currentTempC
            } else {
                blendMetric(
                    hourlyDto?.temperature2m?.getOrNull(idx),
                    secondaryHourly?.temperature2m?.getOrNull(sIdx),
                    currentTempC,
                    useEnsembleBlend,
                    tertiaryHourly?.temperature2m?.getOrNull(tIdx),
                    quaternaryHourly?.temperature2m?.getOrNull(qIdx),
                    quinaryHourly?.temperature2m?.getOrNull(rIdx)
                ) + lapseRateCorrectionC + decayingLiveBiasC
            }
            val hFeels = if (i == 0) {
                currentFeelsC
            } else {
                blendMetric(
                    hourlyDto?.apparentTemperature?.getOrNull(idx),
                    secondaryHourly?.apparentTemperature?.getOrNull(sIdx),
                    hTemp,
                    useEnsembleBlend,
                    tertiaryHourly?.apparentTemperature?.getOrNull(tIdx),
                    quaternaryHourly?.apparentTemperature?.getOrNull(qIdx),
                    quinaryHourly?.apparentTemperature?.getOrNull(rIdx)
                ) + lapseRateCorrectionC + decayingLiveBiasC
            }

            val hSnowCm = blendMetric(
                hourlyDto?.snowfall?.getOrNull(idx),
                secondaryHourly?.snowfall?.getOrNull(sIdx),
                0.0,
                useEnsembleBlend,
                tertiaryHourly?.snowfall?.getOrNull(tIdx),
                quaternaryHourly?.snowfall?.getOrNull(qIdx),
                quinaryHourly?.snowfall?.getOrNull(rIdx),
                outlierThreshold = 0.5,
                dampeningSlope = 0.95
            ).coerceAtLeast(0.0)
            val primaryHProb = blendMetric(
                hourlyDto?.precipitationProbability?.getOrNull(idx)?.toDouble(),
                secondaryHourly?.precipitationProbability?.getOrNull(sIdx)?.toDouble(),
                0.0,
                useEnsembleBlend,
                tertiaryHourly?.precipitationProbability?.getOrNull(tIdx)?.toDouble(),
                quaternaryHourly?.precipitationProbability?.getOrNull(qIdx)?.toDouble(),
                quinaryHourly?.precipitationProbability?.getOrNull(rIdx)?.toDouble(),
                outlierThreshold = 15.0,
                dampeningSlope = 0.45
            ).roundToInt().coerceIn(0, 100)
            val primaryHPrecip = blendMetric(
                hourlyDto?.precipitation?.getOrNull(idx) ?: hourlyDto?.rain?.getOrNull(idx),
                secondaryHourly?.precipitation?.getOrNull(sIdx),
                0.0,
                useEnsembleBlend,
                tertiaryHourly?.precipitation?.getOrNull(tIdx),
                quaternaryHourly?.precipitation?.getOrNull(qIdx),
                quinaryHourly?.precipitation?.getOrNull(rIdx),
                outlierThreshold = 0.8,
                dampeningSlope = 0.90
            ).coerceAtLeast(0.0)

            val hWindSpeed = if (i == 0) {
                currentWindSpeed
            } else {
                blendMetric(
                    hourlyDto?.windSpeed10m?.getOrNull(idx),
                    secondaryHourly?.windSpeed10m?.getOrNull(sIdx),
                    currentWindSpeed,
                    useEnsembleBlend,
                    tertiaryHourly?.windSpeed10m?.getOrNull(tIdx),
                    quaternaryHourly?.windSpeed10m?.getOrNull(qIdx),
                    quinaryHourly?.windSpeed10m?.getOrNull(rIdx),
                    outlierThreshold = 7.0,
                    dampeningSlope = 0.55
                ).coerceAtLeast(0.0)
            }
            val hWindGusts = if (i == 0) {
                currentWindGusts
            } else {
                blendMetric(
                    hourlyDto?.windGusts10m?.getOrNull(idx),
                    secondaryHourly?.windGusts10m?.getOrNull(sIdx),
                    hWindSpeed * 1.25,
                    useEnsembleBlend,
                    tertiaryHourly?.windGusts10m?.getOrNull(tIdx),
                    quaternaryHourly?.windGusts10m?.getOrNull(qIdx),
                    quinaryHourly?.windGusts10m?.getOrNull(rIdx),
                    outlierThreshold = 10.0,
                    dampeningSlope = 0.50
                ).coerceAtLeast(hWindSpeed)
            }
            val hWindDir = if (i == 0) {
                currentWindDir
            } else {
                blendWindDirectionDeg(
                    primary = hourlyDto?.windDirection10m?.getOrNull(idx),
                    secondary = secondaryHourly?.windDirection10m?.getOrNull(sIdx),
                    defaultVal = currentWindDir,
                    useBlend = useEnsembleBlend,
                    tertiary = tertiaryHourly?.windDirection10m?.getOrNull(tIdx),
                    quaternary = quaternaryHourly?.windDirection10m?.getOrNull(qIdx),
                    quinary = quinaryHourly?.windDirection10m?.getOrNull(rIdx)
                )
            }
            val hCloud = if (i == 0) {
                currentCloudCover
            } else {
                blendMetric(
                    hourlyDto?.cloudCover?.getOrNull(idx)?.toDouble(),
                    secondaryHourly?.cloudCover?.getOrNull(sIdx)?.toDouble(),
                    currentCloudCover.toDouble(),
                    useEnsembleBlend,
                    tertiaryHourly?.cloudCover?.getOrNull(tIdx)?.toDouble(),
                    quaternaryHourly?.cloudCover?.getOrNull(qIdx)?.toDouble(),
                    quinaryHourly?.cloudCover?.getOrNull(rIdx)?.toDouble(),
                    outlierThreshold = 18.0,
                    dampeningSlope = 0.40
                ).roundToInt().coerceIn(0, 100)
            }
            val hFreezingLevel = hourlyDto?.freezingLevelHeight?.getOrNull(idx)
                ?: secondaryHourly?.freezingLevelHeight?.getOrNull(sIdx)
                ?: tertiaryHourly?.freezingLevelHeight?.getOrNull(tIdx)
                ?: quaternaryHourly?.freezingLevelHeight?.getOrNull(qIdx)
                ?: quinaryHourly?.freezingLevelHeight?.getOrNull(rIdx)

            val hPrecipMm = if (i == 0) fusedCurrentPrecipMm else primaryHPrecip
            val hCode = if (i == 0) {
                fusedCurrentCode
            } else {
                resolveBestSnowAndWeatherCode(
                    primaryCode = hourlyDto?.weatherCode?.getOrNull(idx) ?: fusedCurrentCode,
                    secondaryCode = if (useEnsembleBlend) secondaryHourly?.weatherCode?.getOrNull(sIdx) else null,
                    tertiaryCode = if (useEnsembleBlend) tertiaryHourly?.weatherCode?.getOrNull(tIdx) else null,
                    quaternaryCode = if (useEnsembleBlend) quaternaryHourly?.weatherCode?.getOrNull(qIdx) else null,
                    quinaryCode = if (useEnsembleBlend) quinaryHourly?.weatherCode?.getOrNull(rIdx) else null,
                    tempC = hTemp,
                    precipMm = hPrecipMm,
                    snowfallCm = hSnowCm,
                    precipProb = primaryHProb,
                    windSpeedKmh = hWindSpeed,
                    cloudCover = hCloud,
                    freezingLevelM = hFreezingLevel,
                    elevationM = effectiveElevation
                )
            }
            val hProb = if (i == 0) {
                fusedCurrentProb
            } else if (hCode in 0..1 && hPrecipMm < 0.05 && hCloud < 25) {
                minOf(primaryHProb, 15)
            } else if (primaryHProb == 0 && hPrecipMm >= 0.20) {
                (hPrecipMm * 28.0).roundToInt().coerceIn(45, 85)
            } else {
                primaryHProb
            }
            val effectiveHPrecipMm = if (hCode < 51 && hPrecipMm < 0.05) 0.0 else hPrecipMm
            val hSunProgress = computeSunProgress(rawTime, todaySunriseClock, todaySunsetClock)
            val hFallbackUv = estimateSolarUvFallback(
                sunProgress = hSunProgress,
                isDay = resolvedIsDay,
                dailyUvMax = todayDailyUvMaxEst,
                cloudCoverPercent = hCloud
            )
            val hUv = if (i == 0) {
                currentUv
            } else if (!resolvedIsDay) {
                0.0
            } else {
                blendMetric(
                    hourlyDto?.uvIndex?.getOrNull(idx),
                    secondaryHourly?.uvIndex?.getOrNull(sIdx),
                    hFallbackUv,
                    useEnsembleBlend,
                    tertiaryHourly?.uvIndex?.getOrNull(tIdx),
                    quaternaryHourly?.uvIndex?.getOrNull(qIdx),
                    quinaryHourly?.uvIndex?.getOrNull(rIdx),
                    outlierThreshold = 1.5,
                    dampeningSlope = 0.65
                ).coerceAtLeast(0.0)
            }
            val hHumidity = if (i == 0) {
                currentHumidity
            } else {
                (blendMetric(
                    hourlyDto?.relativeHumidity2m?.getOrNull(idx)?.toDouble(),
                    secondaryHourly?.relativeHumidity2m?.getOrNull(sIdx)?.toDouble(),
                    currentHumidity.toDouble(),
                    useEnsembleBlend,
                    tertiaryHourly?.relativeHumidity2m?.getOrNull(tIdx)?.toDouble(),
                    quaternaryHourly?.relativeHumidity2m?.getOrNull(qIdx)?.toDouble(),
                    quinaryHourly?.relativeHumidity2m?.getOrNull(rIdx)?.toDouble(),
                    outlierThreshold = 15.0,
                    dampeningSlope = 0.45
                ) + decayingHumidityBias).roundToInt().coerceIn(5, 100)
            }

            hourlyList.add(
                HourlyForecastItem(
                    isoTime = rawTime,
                    displayHour = hourLabel,
                    tempC = hTemp,
                    feelsLikeC = hFeels,
                    precipProbability = hProb,
                    precipMm = effectiveHPrecipMm,
                    weatherCode = hCode,
                    isDay = resolvedIsDay,
                    windSpeedKmh = hWindSpeed,
                    uvIndex = hUv,
                    humidity = hHumidity,
                    windGustsKmh = hWindGusts,
                    windDirectionDeg = hWindDir,
                    cloudCoverPercent = hCloud
                )
            )
        }

        val dailyList = mutableListOf<DailyForecastItem>()
        val dailyDates = dailyDto.time.orEmpty()
        for (i in dailyDates.indices) {
            val isExtendedDay = i >= 2
            val dateStr = dailyDates[i]
            val sunriseRaw = dailyDto.sunrise?.getOrNull(i) ?: secondaryDaily?.sunrise?.getOrNull(i) ?: ""
            val sunsetRaw = dailyDto.sunset?.getOrNull(i) ?: secondaryDaily?.sunset?.getOrNull(i) ?: ""
            val daylightSecs = dailyDto.daylightDuration?.getOrNull(i)
                ?: secondaryDaily?.daylightDuration?.getOrNull(i)
                ?: 41400.0
            val dMax = if (i == 0) {
                todayHigh
            } else {
                blendMetric(
                    dailyDto.temperature2mMax?.getOrNull(i),
                    secondaryDaily?.temperature2mMax?.getOrNull(i),
                    todayHigh,
                    useEnsembleBlend,
                    tertiaryDaily?.temperature2mMax?.getOrNull(i),
                    quaternaryDaily?.temperature2mMax?.getOrNull(i),
                    quinaryDaily?.temperature2mMax?.getOrNull(i),
                    isExtendedRange = isExtendedDay
                ) + lapseRateCorrectionC
            }
            val dMin = if (i == 0) {
                todayLow
            } else {
                blendMetric(
                    dailyDto.temperature2mMin?.getOrNull(i),
                    secondaryDaily?.temperature2mMin?.getOrNull(i),
                    todayLow,
                    useEnsembleBlend,
                    tertiaryDaily?.temperature2mMin?.getOrNull(i),
                    quaternaryDaily?.temperature2mMin?.getOrNull(i),
                    quinaryDaily?.temperature2mMin?.getOrNull(i),
                    isExtendedRange = isExtendedDay
                ) + lapseRateCorrectionC
            }
            val rawDCode = dailyDto.weatherCode?.getOrNull(i) ?: fusedCurrentCode
            val secondaryDCode = if (useEnsembleBlend) secondaryDaily?.weatherCode?.getOrNull(i) else null
            val tertiaryDCode = if (useEnsembleBlend) tertiaryDaily?.weatherCode?.getOrNull(i) else null
            val rawDProb = blendMetric(
                dailyDto.precipitationProbabilityMax?.getOrNull(i)?.toDouble(),
                secondaryDaily?.precipitationProbabilityMax?.getOrNull(i)?.toDouble(),
                0.0,
                useEnsembleBlend,
                tertiaryDaily?.precipitationProbabilityMax?.getOrNull(i)?.toDouble(),
                quaternaryDaily?.precipitationProbabilityMax?.getOrNull(i)?.toDouble(),
                quinaryDaily?.precipitationProbabilityMax?.getOrNull(i)?.toDouble(),
                isExtendedRange = isExtendedDay
            ).roundToInt().coerceIn(0, 100)
            val rawDSumMm = blendMetric(
                dailyDto.precipitationSum?.getOrNull(i),
                secondaryDaily?.precipitationSum?.getOrNull(i),
                0.0,
                useEnsembleBlend,
                tertiaryDaily?.precipitationSum?.getOrNull(i),
                quaternaryDaily?.precipitationSum?.getOrNull(i),
                quinaryDaily?.precipitationSum?.getOrNull(i),
                isExtendedRange = isExtendedDay
            ).coerceAtLeast(0.0)
            val dailySnowSumCm = blendMetric(
                dailyDto.snowfallSum?.getOrNull(i),
                secondaryDaily?.snowfallSum?.getOrNull(i),
                0.0,
                useEnsembleBlend,
                tertiaryDaily?.snowfallSum?.getOrNull(i),
                quaternaryDaily?.snowfallSum?.getOrNull(i),
                quinaryDaily?.snowfallSum?.getOrNull(i),
                isExtendedRange = isExtendedDay
            ).coerceAtLeast(0.0)
            val dWindMax = blendMetric(
                dailyDto.windSpeed10mMax?.getOrNull(i),
                secondaryDaily?.windSpeed10mMax?.getOrNull(i),
                dailyDto.windMaxKmh(i),
                useEnsembleBlend,
                tertiaryDaily?.windSpeed10mMax?.getOrNull(i),
                quaternaryDaily?.windSpeed10mMax?.getOrNull(i),
                quinaryDaily?.windSpeed10mMax?.getOrNull(i),
                isExtendedRange = isExtendedDay
            ).coerceAtLeast(0.0)
            val dUvMax = blendMetric(
                dailyDto.uvIndexMax?.getOrNull(i),
                secondaryDaily?.uvIndexMax?.getOrNull(i),
                4.0,
                useEnsembleBlend,
                tertiaryDaily?.uvIndexMax?.getOrNull(i),
                quaternaryDaily?.uvIndexMax?.getOrNull(i),
                quinaryDaily?.uvIndexMax?.getOrNull(i),
                isExtendedRange = isExtendedDay
            ).coerceAtLeast(0.0)

            val dayHourly = mutableListOf<HourlyForecastItem>()
            var dayHourlySnowHours = 0
            var dayHourlyStormSnowHours = 0
            var dayHourlyMaxProb = rawDProb
            var dayHourlyTotalSnowCm = 0.0

            val daySunriseClock = extractClockTime(sunriseRaw, todaySunriseClock)
            val daySunsetClock = extractClockTime(sunsetRaw, todaySunsetClock)
            for (hIdx in hourlyTimes.indices) {
                val rawTime = hourlyTimes[hIdx]
                if (rawTime.startsWith(dateStr)) {
                    val sHIdx = hIdx + secondaryTimeOffset
                    val tHIdx = hIdx + tertiaryTimeOffset
                    val qHIdx = hIdx + quaternaryTimeOffset
                    val rHIdx = hIdx + quinaryTimeOffset
                    val hoursAhead = (hIdx - startIndex).coerceAtLeast(0)
                    val dayBiasDecayWeight = if (i == 0) {
                        when (hoursAhead) {
                            1 -> 0.60
                            2 -> 0.30
                            3 -> 0.12
                            else -> 0.0
                        }
                    } else {
                        0.0
                    }
                    val rawHourClock = formatIsoHourLabel(rawTime)
                    val isCurrentLiveHour = (i == 0 && hIdx == startIndex)
                    val displayLabel = if (isCurrentLiveHour) "Now" else rawHourClock
                    val apiIsDay = if (isCurrentLiveHour) resolvedCurrentIsDay else ((hourlyDto?.isDay?.getOrNull(hIdx) ?: 1) == 1)
                    val hTemp = if (isCurrentLiveHour) {
                        currentTempC
                    } else {
                        blendMetric(
                            hourlyDto?.temperature2m?.getOrNull(hIdx),
                            secondaryHourly?.temperature2m?.getOrNull(sHIdx),
                            (dMax + dMin) / 2.0,
                            useEnsembleBlend,
                            tertiaryHourly?.temperature2m?.getOrNull(tHIdx),
                            quaternaryHourly?.temperature2m?.getOrNull(qHIdx),
                            quinaryHourly?.temperature2m?.getOrNull(rHIdx),
                            isExtendedRange = isExtendedDay
                        ) + lapseRateCorrectionC + liveTempBiasC * dayBiasDecayWeight
                    }
                    val hFeels = if (isCurrentLiveHour) {
                        currentFeelsC
                    } else {
                        blendMetric(
                            hourlyDto?.apparentTemperature?.getOrNull(hIdx),
                            secondaryHourly?.apparentTemperature?.getOrNull(sHIdx),
                            hTemp,
                            useEnsembleBlend,
                            tertiaryHourly?.apparentTemperature?.getOrNull(tHIdx),
                            quaternaryHourly?.apparentTemperature?.getOrNull(qHIdx),
                            quinaryHourly?.apparentTemperature?.getOrNull(rHIdx),
                            isExtendedRange = isExtendedDay
                        ) + lapseRateCorrectionC + liveTempBiasC * dayBiasDecayWeight
                    }
                    val hSnowCm = blendMetric(
                        hourlyDto?.snowfall?.getOrNull(hIdx),
                        secondaryHourly?.snowfall?.getOrNull(sHIdx),
                        0.0,
                        useEnsembleBlend,
                        tertiaryHourly?.snowfall?.getOrNull(tHIdx),
                        quaternaryHourly?.snowfall?.getOrNull(qHIdx),
                        quinaryHourly?.snowfall?.getOrNull(rHIdx),
                        isExtendedRange = isExtendedDay,
                        outlierThreshold = 0.5,
                        dampeningSlope = 0.95
                    ).coerceAtLeast(0.0)
                    dayHourlyTotalSnowCm += hSnowCm
                    val rawHProb = blendMetric(
                        hourlyDto?.precipitationProbability?.getOrNull(hIdx)?.toDouble(),
                        secondaryHourly?.precipitationProbability?.getOrNull(sHIdx)?.toDouble(),
                        0.0,
                        useEnsembleBlend,
                        tertiaryHourly?.precipitationProbability?.getOrNull(tHIdx)?.toDouble(),
                        quaternaryHourly?.precipitationProbability?.getOrNull(qHIdx)?.toDouble(),
                        quinaryHourly?.precipitationProbability?.getOrNull(rHIdx)?.toDouble(),
                        isExtendedRange = isExtendedDay,
                        outlierThreshold = 15.0,
                        dampeningSlope = 0.45
                    ).roundToInt().coerceIn(0, 100)
                    val hPrecipMm = if (isCurrentLiveHour) {
                        fusedCurrentPrecipMm
                    } else {
                        blendMetric(
                            hourlyDto?.precipitation?.getOrNull(hIdx) ?: hourlyDto?.rain?.getOrNull(hIdx),
                            secondaryHourly?.precipitation?.getOrNull(sHIdx),
                            0.0,
                            useEnsembleBlend,
                            tertiaryHourly?.precipitation?.getOrNull(tHIdx),
                            quaternaryHourly?.precipitation?.getOrNull(qHIdx),
                            quinaryHourly?.precipitation?.getOrNull(rHIdx),
                            isExtendedRange = isExtendedDay,
                            outlierThreshold = 0.8,
                            dampeningSlope = 0.90
                        ).coerceAtLeast(0.0)
                    }
                    val hWindSpeed = if (isCurrentLiveHour) {
                        currentWindSpeed
                    } else {
                        blendMetric(
                            hourlyDto?.windSpeed10m?.getOrNull(hIdx),
                            secondaryHourly?.windSpeed10m?.getOrNull(sHIdx),
                            dWindMax * 0.72,
                            useEnsembleBlend,
                            tertiaryHourly?.windSpeed10m?.getOrNull(tHIdx),
                            quaternaryHourly?.windSpeed10m?.getOrNull(qHIdx),
                            quinaryHourly?.windSpeed10m?.getOrNull(rHIdx),
                            isExtendedRange = isExtendedDay,
                            outlierThreshold = 7.0,
                            dampeningSlope = 0.55
                        ).coerceAtLeast(0.0)
                    }
                    val hWindGusts = if (isCurrentLiveHour) {
                        currentWindGusts
                    } else {
                        blendMetric(
                            hourlyDto?.windGusts10m?.getOrNull(hIdx),
                            secondaryHourly?.windGusts10m?.getOrNull(sHIdx),
                            hWindSpeed * 1.25,
                            useEnsembleBlend,
                            tertiaryHourly?.windGusts10m?.getOrNull(tHIdx),
                            quaternaryHourly?.windGusts10m?.getOrNull(qHIdx),
                            quinaryHourly?.windGusts10m?.getOrNull(rHIdx),
                            isExtendedRange = isExtendedDay,
                            outlierThreshold = 10.0,
                            dampeningSlope = 0.50
                        ).coerceAtLeast(hWindSpeed)
                    }
                    val hWindDir = if (isCurrentLiveHour) {
                        currentWindDir
                    } else {
                        blendWindDirectionDeg(
                            primary = hourlyDto?.windDirection10m?.getOrNull(hIdx),
                            secondary = secondaryHourly?.windDirection10m?.getOrNull(sHIdx),
                            defaultVal = currentWindDir,
                            useBlend = useEnsembleBlend,
                            tertiary = tertiaryHourly?.windDirection10m?.getOrNull(tHIdx),
                            quaternary = quaternaryHourly?.windDirection10m?.getOrNull(qHIdx),
                            quinary = quinaryHourly?.windDirection10m?.getOrNull(rHIdx)
                        )
                    }
                    val hCloud = if (isCurrentLiveHour) {
                        currentCloudCover
                    } else {
                        blendMetric(
                            hourlyDto?.cloudCover?.getOrNull(hIdx)?.toDouble(),
                            secondaryHourly?.cloudCover?.getOrNull(sHIdx)?.toDouble(),
                            currentCloudCover.toDouble(),
                            useEnsembleBlend,
                            tertiaryHourly?.cloudCover?.getOrNull(tHIdx)?.toDouble(),
                            quaternaryHourly?.cloudCover?.getOrNull(qHIdx)?.toDouble(),
                            quinaryHourly?.cloudCover?.getOrNull(rHIdx)?.toDouble(),
                            isExtendedRange = isExtendedDay,
                            outlierThreshold = 18.0,
                            dampeningSlope = 0.40
                        ).roundToInt().coerceIn(0, 100)
                    }
                    val hFreezingLevel = hourlyDto?.freezingLevelHeight?.getOrNull(hIdx)
                        ?: secondaryHourly?.freezingLevelHeight?.getOrNull(sHIdx)
                        ?: tertiaryHourly?.freezingLevelHeight?.getOrNull(tHIdx)
                        ?: quaternaryHourly?.freezingLevelHeight?.getOrNull(qHIdx)
                        ?: quinaryHourly?.freezingLevelHeight?.getOrNull(rHIdx)

                    val hCode = if (isCurrentLiveHour) {
                        fusedCurrentCode
                    } else {
                        resolveBestSnowAndWeatherCode(
                            primaryCode = hourlyDto?.weatherCode?.getOrNull(hIdx) ?: rawDCode,
                            secondaryCode = if (useEnsembleBlend) secondaryHourly?.weatherCode?.getOrNull(sHIdx) else null,
                            tertiaryCode = if (useEnsembleBlend) tertiaryHourly?.weatherCode?.getOrNull(tHIdx) else null,
                            quaternaryCode = if (useEnsembleBlend) quaternaryHourly?.weatherCode?.getOrNull(qHIdx) else null,
                            quinaryCode = if (useEnsembleBlend) quinaryHourly?.weatherCode?.getOrNull(rHIdx) else null,
                            tempC = hTemp,
                            precipMm = hPrecipMm,
                            snowfallCm = hSnowCm,
                            precipProb = rawHProb,
                            windSpeedKmh = hWindSpeed,
                            cloudCover = hCloud,
                            freezingLevelM = hFreezingLevel,
                            elevationM = effectiveElevation
                        )
                    }
                    if (hCode in setOf(71, 73, 75, 77, 85, 86)) {
                        dayHourlySnowHours++
                        if (hCode in setOf(75, 86)) dayHourlyStormSnowHours++
                    }
                    val hProb = if (isCurrentLiveHour) {
                        fusedCurrentProb
                    } else if (hCode in 0..1 && hPrecipMm < 0.05 && hCloud < 25) {
                        minOf(rawHProb, 15)
                    } else if (rawHProb == 0 && hPrecipMm >= 0.20) {
                        (hPrecipMm * 28.0).roundToInt().coerceIn(45, 85)
                    } else {
                        rawHProb
                    }
                    val effectiveDayHPrecipMm = if (hCode < 51 && hPrecipMm < 0.05) 0.0 else hPrecipMm
                    dayHourlyMaxProb = maxOf(dayHourlyMaxProb, hProb)

                    val dayHourSunProgress = computeSunProgress(rawTime, daySunriseClock, daySunsetClock)
                    val dayHourUvFallback = estimateSolarUvFallback(
                        sunProgress = dayHourSunProgress,
                        isDay = apiIsDay,
                        dailyUvMax = dUvMax,
                        cloudCoverPercent = hCloud
                    )
                    val resolvedDayHourUv = if (isCurrentLiveHour) {
                        currentUv
                    } else if (!apiIsDay) {
                        0.0
                    } else {
                        blendMetric(
                            hourlyDto?.uvIndex?.getOrNull(hIdx),
                            secondaryHourly?.uvIndex?.getOrNull(sHIdx),
                            dayHourUvFallback,
                            useEnsembleBlend,
                            tertiaryHourly?.uvIndex?.getOrNull(tHIdx),
                            quaternaryHourly?.uvIndex?.getOrNull(qHIdx),
                            quinaryHourly?.uvIndex?.getOrNull(rHIdx),
                            isExtendedRange = isExtendedDay,
                            outlierThreshold = 1.5,
                            dampeningSlope = 0.65
                        ).coerceAtLeast(0.0)
                    }
                    val resolvedDayHourHumidity = if (isCurrentLiveHour) {
                        currentHumidity
                    } else {
                        (blendMetric(
                            hourlyDto?.relativeHumidity2m?.getOrNull(hIdx)?.toDouble(),
                            secondaryHourly?.relativeHumidity2m?.getOrNull(sHIdx)?.toDouble(),
                            currentHumidity.toDouble(),
                            useEnsembleBlend,
                            tertiaryHourly?.relativeHumidity2m?.getOrNull(tHIdx)?.toDouble(),
                            quaternaryHourly?.relativeHumidity2m?.getOrNull(qHIdx)?.toDouble(),
                            quinaryHourly?.relativeHumidity2m?.getOrNull(rHIdx)?.toDouble(),
                            isExtendedRange = isExtendedDay,
                            outlierThreshold = 15.0,
                            dampeningSlope = 0.45
                        ) + liveHumidityBiasPct * dayBiasDecayWeight).roundToInt().coerceIn(5, 100)
                    }

                    dayHourly.add(
                        HourlyForecastItem(
                            isoTime = rawTime,
                            displayHour = displayLabel,
                            tempC = hTemp,
                            feelsLikeC = hFeels,
                            precipProbability = hProb,
                            precipMm = effectiveDayHPrecipMm,
                            weatherCode = hCode,
                            isDay = apiIsDay,
                            windSpeedKmh = hWindSpeed,
                            uvIndex = resolvedDayHourUv,
                            humidity = resolvedDayHourHumidity,
                            windGustsKmh = hWindGusts,
                            windDirectionDeg = hWindDir,
                            cloudCoverPercent = hCloud
                        )
                    )
                }
            }

            val totalDaySnowCm = maxOf(dailySnowSumCm, dayHourlyTotalSnowCm)
            val isColdDayForSnow = dMin <= 2.5
            val dayAvgCloud = if (dayHourly.isNotEmpty()) {
                dayHourly.map { it.cloudCoverPercent }.average().roundToInt()
            } else {
                currentCloudCover
            }
            val preliminaryDayProb = when {
                rawDProb > 0 -> maxOf(rawDProb, dayHourlyMaxProb)
                dayHourlyMaxProb > 0 -> dayHourlyMaxProb
                else -> 0
            }
            val hasMeaningfulDailyRain = rawDSumMm >= 1.5 ||
                (preliminaryDayProb >= 25 && (rawDSumMm >= 0.50 || (rawDCode in 51..89 && rawDSumMm >= 0.25))) ||
                (preliminaryDayProb >= 60 && rawDSumMm >= 0.30)
            val dCode = when {
                isColdDayForSnow && (dayHourlyStormSnowHours >= 2 || totalDaySnowCm >= 3.5 || (rawDCode in setOf(75, 86) && totalDaySnowCm >= 0.5)) -> {
                    if (rawDCode == 86 || secondaryDCode == 86 || tertiaryDCode == 86) 86 else 75
                }
                isColdDayForSnow && (dayHourlySnowHours >= 2 || totalDaySnowCm >= 0.40 || (rawDCode in setOf(71, 73, 77, 85) && totalDaySnowCm >= 0.20)) -> {
                    if (totalDaySnowCm >= 1.2 || rawDCode == 73) 73 else 71
                }
                (rawDCode in 95..99 && rawDSumMm >= 0.25 && preliminaryDayProb >= 20) -> rawDCode
                hasMeaningfulDailyRain -> {
                    if (rawDCode in 51..89 || rawDCode in 95..99) rawDCode else 61
                }
                rawDCode in 51..99 -> cloudCodeFromCover(dayAvgCloud)
                rawDCode in 0..2 && dayAvgCloud >= 80 -> 3
                rawDCode in 0..1 && dayAvgCloud >= 55 -> 2
                else -> rawDCode
            }
            val dProb = when {
                dCode in 0..1 && rawDSumMm < 0.1 && dayAvgCloud < 25 -> minOf(rawDProb, 10)
                preliminaryDayProb > 0 -> preliminaryDayProb
                dCode >= 51 && rawDSumMm >= 0.5 -> (rawDSumMm * 18.0).roundToInt().coerceIn(45, 85)
                dCode >= 51 -> 50
                else -> 0
            }
            val dSumMm = if (dCode < 51 && rawDSumMm < 0.05) 0.0 else maxOf(rawDSumMm, totalDaySnowCm * 1.0)

            if (dayHourly.isEmpty()) {
                dayHourly.addAll(
                    synthesizeDailyHourlyItems(
                        dateStr = dateStr,
                        minTempC = dMin,
                        maxTempC = dMax,
                        weatherCode = dCode,
                        maxPrecipProb = dProb,
                        precipSumMm = dSumMm,
                        windMaxKmh = dWindMax,
                        uvMax = dUvMax
                    )
                )
            }

            val dApparentMax = blendMetric(
                dailyDto.apparentTemperatureMax?.getOrNull(i),
                secondaryDaily?.apparentTemperatureMax?.getOrNull(i),
                dMax,
                useEnsembleBlend,
                tertiaryDaily?.apparentTemperatureMax?.getOrNull(i),
                quaternaryDaily?.apparentTemperatureMax?.getOrNull(i),
                quinaryDaily?.apparentTemperatureMax?.getOrNull(i),
                isExtendedRange = isExtendedDay
            ) + lapseRateCorrectionC
            val dApparentMin = blendMetric(
                dailyDto.apparentTemperatureMin?.getOrNull(i),
                secondaryDaily?.apparentTemperatureMin?.getOrNull(i),
                dMin,
                useEnsembleBlend,
                tertiaryDaily?.apparentTemperatureMin?.getOrNull(i),
                quaternaryDaily?.apparentTemperatureMin?.getOrNull(i),
                quinaryDaily?.apparentTemperatureMin?.getOrNull(i),
                isExtendedRange = isExtendedDay
            ) + lapseRateCorrectionC

            dailyList.add(
                DailyForecastItem(
                    dateIso = dateStr,
                    dayLabel = if (i == 0) "Today" else formatDayOfWeek(dateStr),
                    fullDateLabel = formatMonthDay(dateStr),
                    weatherCode = dCode,
                    maxTempC = dMax,
                    minTempC = dMin,
                    apparentMaxC = dApparentMax,
                    apparentMinC = dApparentMin,
                    maxPrecipProb = dProb,
                    precipSumMm = dSumMm,
                    sunriseTime = extractClockTime(sunriseRaw, todaySunriseClock),
                    sunsetTime = extractClockTime(sunsetRaw, todaySunsetClock),
                    daylightHours = daylightSecs / 3600.0,
                    uvIndexMax = dUvMax,
                    windMaxKmh = dWindMax,
                    hourly = dayHourly
                )
            )
        }

        val fallbackVisMeters = when {
            fusedCurrentCode in setOf(45, 48) -> 1800.0
            fusedCurrentCode >= 71 -> 3800.0
            fusedCurrentCode >= 51 -> 8500.0
            currentHumidity >= 90 -> 9500.0
            else -> (24000.0 - airQuality.pm25 * 140.0).coerceIn(10000.0, 24000.0)
        }
        val modelVisibilityMeters = blendMetric(
            currentDto.visibility ?: hourlyDto?.visibility?.getOrNull(startIndex),
            secondaryHourly?.visibility?.getOrNull(startIndex + secondaryTimeOffset),
            fallbackVisMeters,
            useEnsembleBlend,
            tertiaryHourly?.visibility?.getOrNull(startIndex + tertiaryTimeOffset),
            quaternaryHourly?.visibility?.getOrNull(startIndex + quaternaryTimeOffset),
            quinaryHourly?.visibility?.getOrNull(startIndex + quinaryTimeOffset)
        )
        val currentVisibilityMeters = activeMetar?.visibilityMeters?.let { obsVis ->
            modelVisibilityMeters * (1.0 - metarWeight) + obsVis * metarWeight
        } ?: modelVisibilityMeters

        val blendedDewPointRaw = blendMetric(
            currentDto.dewPoint2m,
            secondaryCurrent?.dewPoint2m,
            calculateDewPointCelsius(currentTempC, currentHumidity) - lapseRateCorrectionC,
            useEnsembleBlend,
            tertiaryCurrent?.dewPoint2m,
            quaternaryCurrent?.dewPoint2m,
            quinaryCurrent?.dewPoint2m
        )
        val calibratedDewPoint = activeMetar?.dewPointC?.takeIf { abs(it - blendedDewPointRaw) <= 9.0 }?.let { obsD ->
            blendedDewPointRaw * (1.0 - metarWeight) + obsD * metarWeight
        } ?: if (abs(liveTempBiasC) > 0.1) {
            calculateDewPointCelsius(currentTempC, currentHumidity)
        } else {
            blendedDewPointRaw
        }
        val exactDewPointC = (calibratedDewPoint + lapseRateCorrectionC).coerceAtMost(currentTempC)

        // Compute real 3-hour barometric pressure tendency from live hourly MSL pressure series
        val plus3Idx = startIndex + 3
        val futurePressure3h = blendMetric(
            hourlyDto?.pressureMsl?.getOrNull(plus3Idx)?.takeIf { it > 0.0 },
            secondaryHourly?.pressureMsl?.getOrNull(plus3Idx + secondaryTimeOffset)?.takeIf { it > 0.0 },
            currentPressure,
            useEnsembleBlend,
            tertiaryHourly?.pressureMsl?.getOrNull(plus3Idx + tertiaryTimeOffset)?.takeIf { it > 0.0 },
            quaternaryHourly?.pressureMsl?.getOrNull(plus3Idx + quaternaryTimeOffset)?.takeIf { it > 0.0 },
            quinaryHourly?.pressureMsl?.getOrNull(plus3Idx + quinaryTimeOffset)?.takeIf { it > 0.0 }
        )
        val pressureDeltaHpa = (((futurePressure3h - currentPressure) * 10.0).roundToInt() / 10.0)
            .coerceIn(-25.0, 25.0)
        val pressureTrend = when {
            pressureDeltaHpa >= 1.2 -> "Rising"
            pressureDeltaHpa <= -1.2 -> "Falling"
            else -> "Steady"
        }

        val currentTelemetry = CurrentWeatherTelemetry(
            tempC = currentTempC,
            feelsLikeC = currentFeelsC,
            highC = todayHigh,
            lowC = todayLow,
            weatherCode = fusedCurrentCode,
            isDay = resolvedCurrentIsDay,
            humidity = currentHumidity,
            dewPointC = exactDewPointC,
            windSpeedKmh = currentWindSpeed,
            windGustsKmh = currentWindGusts,
            windDirectionDeg = currentWindDir,
            pressureHpa = currentPressure,
            visibilityKm = (currentVisibilityMeters / 1000.0).coerceIn(0.1, 80.0),
            cloudCoverPercent = currentCloudCover,
            uvIndex = currentUv,
            precipitationMm = fusedCurrentPrecipMm,
            pressureTrend = pressureTrend,
            pressureDeltaHpa = pressureDeltaHpa
        )

        val sunProgress = computeSunProgress(
            currentTimeStr = "${liveDateIso}T$liveClockLabel",
            sunriseClock = dailyList.firstOrNull()?.sunriseTime ?: todaySunriseClock,
            sunsetClock = dailyList.firstOrNull()?.sunsetTime ?: todaySunsetClock
        )

        val (activities, bestWindow) = evaluateActivities(currentTelemetry, hourlyList, airQuality)
        val insights = buildSmartInsights(currentTelemetry, hourlyList, dailyList, airQuality)
        val rainOutlook = buildRainTimingOutlook(currentTelemetry, hourlyList, dailyList)

        // Build per-agency live consensus snapshots for the v1.60 Zephyr Precision Observatory
        fun peakNext6hProb(hDto: com.example.network.HourlyDto?, offset: Int): Int {
            if (hDto?.precipitationProbability == null) return fusedCurrentProb
            val probs = (0 until 6).mapNotNull { step ->
                hDto.precipitationProbability.getOrNull(startIndex + offset + step)
            }
            return probs.maxOrNull()?.coerceIn(0, 100) ?: fusedCurrentProb
        }
        val modelSnapshots = buildList {
            if (provider == com.example.model.WeatherProvider.BEST_MATCH) {
                val activeWeights = mutableListOf<Pair<String, Double>>()
                activeWeights.add("best_match" to 0.30)
                if (secondaryCurrent != null) activeWeights.add("ecmwf" to 0.22)
                if (tertiaryCurrent != null) activeWeights.add("dwd_icon" to 0.18)
                if (quaternaryCurrent != null) activeWeights.add("regional" to 0.16)
                if (quinaryCurrent != null) activeWeights.add("ukmo" to 0.14)
                val totalW = activeWeights.sumOf { it.second }.coerceAtLeast(0.01)
                fun pctFor(key: String): Int =
                    ((activeWeights.firstOrNull { it.first == key }?.second ?: 0.0) / totalW * 100.0).roundToInt()

                add(
                    com.example.model.ModelConsensusSnapshot(
                        id = com.example.model.WeatherProvider.BEST_MATCH.id,
                        name = "HR-LAM Seamless",
                        shortTag = "HR-LAM",
                        resolutionLabel = "1.5–5 km Auto",
                        currentTempC = currentDto.temperature2m ?: currentTempC,
                        todayHighC = dailyDto.temperature2mMax?.firstOrNull() ?: todayHigh,
                        todayLowC = dailyDto.temperature2mMin?.firstOrNull() ?: todayLow,
                        rainProbNext6h = peakNext6hProb(hourlyDto, 0),
                        windSpeedKmh = currentDto.windSpeed10m ?: currentWindSpeed,
                        weatherCode = currentDto.weatherCode ?: fusedCurrentCode,
                        weightPercent = pctFor("best_match"),
                        isPrimary = true
                    )
                )
                secondaryCurrent?.let { sc ->
                    add(
                        com.example.model.ModelConsensusSnapshot(
                            id = com.example.model.WeatherProvider.ECMWF.id,
                            name = "ECMWF IFS",
                            shortTag = "ECMWF",
                            resolutionLabel = "0.25° Global #1",
                            currentTempC = sc.temperature2m ?: currentTempC,
                            todayHighC = secondaryDaily?.temperature2mMax?.firstOrNull() ?: todayHigh,
                            todayLowC = secondaryDaily?.temperature2mMin?.firstOrNull() ?: todayLow,
                            rainProbNext6h = peakNext6hProb(secondaryHourly, secondaryTimeOffset),
                            windSpeedKmh = sc.windSpeed10m ?: currentWindSpeed,
                            weatherCode = sc.weatherCode ?: fusedCurrentCode,
                            weightPercent = pctFor("ecmwf")
                        )
                    )
                }
                tertiaryCurrent?.let { tc ->
                    add(
                        com.example.model.ModelConsensusSnapshot(
                            id = com.example.model.WeatherProvider.DWD_ICON.id,
                            name = "DWD ICON",
                            shortTag = "ICON",
                            resolutionLabel = "2–7 km HD",
                            currentTempC = tc.temperature2m ?: currentTempC,
                            todayHighC = tertiaryDaily?.temperature2mMax?.firstOrNull() ?: todayHigh,
                            todayLowC = tertiaryDaily?.temperature2mMin?.firstOrNull() ?: todayLow,
                            rainProbNext6h = peakNext6hProb(tertiaryHourly, tertiaryTimeOffset),
                            windSpeedKmh = tc.windSpeed10m ?: currentWindSpeed,
                            weatherCode = tc.weatherCode ?: fusedCurrentCode,
                            weightPercent = pctFor("dwd_icon")
                        )
                    )
                }
                quaternaryCurrent?.let { qc ->
                    val regionalProviderId = if (quaternaryModelTag == "AROME") {
                        com.example.model.WeatherProvider.METEO_FRANCE.id
                    } else {
                        com.example.model.WeatherProvider.NOAA_GFS.id
                    }
                    val regionalName = when (quaternaryModelTag) {
                        "AROME" -> "Météo-France AROME"
                        "JMA" -> "JMA MSM HD"
                        "HRRR/GFS" -> "NOAA HRRR / GFS"
                        else -> "NOAA GFS"
                    }
                    val regionalRes = when (quaternaryModelTag) {
                        "AROME" -> "1.3–10 km Med"
                        "JMA" -> "5 km Asia HD"
                        else -> "3–13 km US/Global"
                    }
                    add(
                        com.example.model.ModelConsensusSnapshot(
                            id = regionalProviderId,
                            name = regionalName,
                            shortTag = quaternaryModelTag,
                            resolutionLabel = regionalRes,
                            currentTempC = qc.temperature2m ?: currentTempC,
                            todayHighC = quaternaryDaily?.temperature2mMax?.firstOrNull() ?: todayHigh,
                            todayLowC = quaternaryDaily?.temperature2mMin?.firstOrNull() ?: todayLow,
                            rainProbNext6h = peakNext6hProb(quaternaryHourly, quaternaryTimeOffset),
                            windSpeedKmh = qc.windSpeed10m ?: currentWindSpeed,
                            weatherCode = qc.weatherCode ?: fusedCurrentCode,
                            weightPercent = pctFor("regional")
                        )
                    )
                }
                quinaryCurrent?.let { rc ->
                    add(
                        com.example.model.ModelConsensusSnapshot(
                            id = com.example.model.WeatherProvider.UKMO.id,
                            name = "UK Met Office",
                            shortTag = "UKMO",
                            resolutionLabel = "1.5–10 km Global",
                            currentTempC = rc.temperature2m ?: currentTempC,
                            todayHighC = quinaryDaily?.temperature2mMax?.firstOrNull() ?: todayHigh,
                            todayLowC = quinaryDaily?.temperature2mMin?.firstOrNull() ?: todayLow,
                            rainProbNext6h = peakNext6hProb(quinaryHourly, quinaryTimeOffset),
                            windSpeedKmh = rc.windSpeed10m ?: currentWindSpeed,
                            weatherCode = rc.weatherCode ?: fusedCurrentCode,
                            weightPercent = pctFor("ukmo")
                        )
                    )
                }
            } else {
                add(
                    com.example.model.ModelConsensusSnapshot(
                        id = provider.id,
                        name = provider.displayName.substringBefore(" ("),
                        shortTag = provider.displayName.substringBefore(" "),
                        resolutionLabel = provider.resolutionBadge,
                        currentTempC = currentDto.temperature2m ?: currentTempC,
                        todayHighC = dailyDto.temperature2mMax?.firstOrNull() ?: todayHigh,
                        todayLowC = dailyDto.temperature2mMin?.firstOrNull() ?: todayLow,
                        rainProbNext6h = peakNext6hProb(hourlyDto, 0),
                        windSpeedKmh = currentDto.windSpeed10m ?: currentWindSpeed,
                        weatherCode = currentDto.weatherCode ?: fusedCurrentCode,
                        weightPercent = 100,
                        isPrimary = true
                    )
                )
            }
        }

        val nowEpochMs = System.currentTimeMillis()
        val metarSummary = activeMetar?.let { m ->
            val ageMin = ((nowEpochMs - m.observedAtEpochMs).coerceAtLeast(0L) / 60_000L).toInt().coerceAtMost(95)
            com.example.model.MetarCalibrationSummary(
                icaoId = m.icaoId,
                stationName = m.stationName,
                stationCount = m.stationCount,
                contributingIcaos = m.contributingIcaos,
                distanceKm = (m.distanceKm * 10.0).roundToInt() / 10.0,
                stationElevationM = m.stationElevationM,
                observedTempC = m.tempC,
                appliedTempDeltaC = (liveTempBiasC * 10.0).roundToInt() / 10.0,
                pressureHpa = m.pressureMslHpa,
                observedAgeMinutes = ageMin,
                cressmanWeightPercent = (m.cressmanWeight * 100.0).roundToInt().coerceIn(5, 45)
            )
        }
        val confidencePercent = computeForecastConfidencePercent(
            activeModelCount = modelSnapshots.size,
            ensembleSpreadTempC = ensembleSpreadTempC,
            hasMetarLock = activeMetar != null,
            metarStationCount = activeMetar?.stationCount ?: 0
        )

        return CityWeatherBundle(
            cityId = city.id,
            cityName = city.name,
            regionName = city.regionName,
            countryName = city.countryName,
            latitude = city.latitude,
            longitude = city.longitude,
            elevationMeters = effectiveElevation,
            timezoneId = effectiveTimezone,
            currentLocalTimeLabel = liveClockLabel,
            sunProgressFraction = sunProgress,
            current = currentTelemetry,
            hourly = hourlyList,
            daily = dailyList,
            airQuality = airQuality,
            rainOutlook = rainOutlook,
            insights = insights,
            activities = activities,
            bestOutdoorWindow = bestWindow,
            fetchedAtEpochMs = nowEpochMs,
            isLiveNetwork = true,
            provider = provider,
            activeModelCount = activeModelCount,
            activeModelsSummary = activeModelsSummary,
            ensembleSpreadTempC = ensembleSpreadTempC,
            forecastConfidencePercent = confidencePercent,
            modelSnapshots = modelSnapshots,
            metarCalibration = metarSummary,
            minutely15Nowcast = minutely15Nowcast
        )
    }

    private fun buildResilientFallbackBundle(
        city: SavedCityEntity,
        airQuality: AirQualityTelemetry,
        provider: com.example.model.WeatherProvider
    ): CityWeatherBundle {
        val effectiveTimezone = resolveEffectiveTimezoneForCity(
            timezoneId = city.timezoneId,
            latitude = city.latitude,
            longitude = city.longitude,
            countryName = city.countryName
        )
        val liveClockLabel = formatLiveClockInTimezone(effectiveTimezone)
        val liveDateIso = formatLiveDateIsoInTimezone(effectiveTimezone)
        val startHour = getCurrentHourInTimezone(effectiveTimezone)
        val isCurrentlyDay = if (city.lastUpdatedEpochMs > 0L) city.cachedIsDay else (startHour in 7..18)
        val effectiveWeatherCode = city.cachedWeatherCode
        val baseTemp = city.cachedTempC
        val high = maxOf(city.cachedHighC, baseTemp)
        val low = minOf(city.cachedLowC, baseTemp)
        val hourlyList = (0 until 24).map { h ->
            val hourNum = (startHour + h) % 24
            val isHourDay = if (h == 0) isCurrentlyDay else (hourNum in 7..18)
            val wave = sin((hourNum - 6) * Math.PI / 12.0)
            val t = if (h == 0) baseTemp else ((high + low) / 2.0) + ((high - low) / 2.0) * wave
            val hourCode = if (h == 0) {
                effectiveWeatherCode
            } else if (effectiveWeatherCode >= 51) {
                if (h <= 4) effectiveWeatherCode else 2
            } else {
                when (h % 4) {
                    0, 1 -> 0
                    2 -> 1
                    else -> 2
                }
            }
            val hProb = if (hourCode >= 51) (78 - (h * 4).coerceAtMost(35)) else 0
            val hPrecip = if (hourCode >= 51) (2.2 - (h * 0.2).coerceAtMost(1.4)) else 0.0
            val hWind = 14.0 + (h % 6) * 1.8
            HourlyForecastItem(
                isoTime = String.format(Locale.US, "%sT%02d:00", liveDateIso, hourNum),
                displayHour = if (h == 0) "Now" else String.format(Locale.US, "%02d:00", hourNum),
                tempC = t,
                feelsLikeC = t - 0.8,
                precipProbability = hProb,
                precipMm = hPrecip,
                weatherCode = hourCode,
                isDay = isHourDay,
                windSpeedKmh = hWind,
                uvIndex = if (isHourDay) (5.0 * sin(((hourNum - 6).coerceAtLeast(1)) * Math.PI / 12.0)).coerceAtLeast(1.0) else 0.0,
                humidity = if (hourCode >= 51) 84 else (55 - (wave * 14).roundToInt()).coerceIn(30, 88),
                windGustsKmh = hWind * 1.4,
                windDirectionDeg = 245,
                cloudCoverPercent = if (hourCode >= 51) 88 else 35
            )
        }

        val tz = TimeZone.getTimeZone(effectiveTimezone)
        val cal = Calendar.getInstance(tz)
        val sdfIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
        val sdfDay = SimpleDateFormat("EEE", Locale.US).apply { timeZone = tz }
        val sdfMonthDay = SimpleDateFormat("MMM d", Locale.US).apply { timeZone = tz }

        val dailyList = (0 until 10).map { d ->
            val dayCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, d) }
            val dMax = high + sin(d * 0.9) * 2.8
            val dMin = low + cos(d * 0.8) * 2.2
            val code = if (effectiveWeatherCode >= 51 && d == 0) {
                effectiveWeatherCode
            } else {
                when (d % 4) {
                    0, 1 -> 0
                    2 -> 1
                    else -> 2
                }
            }
            val dateIsoStr = sdfIso.format(dayCal.time)
            val dProb = if (code >= 51) 82 else 0
            val dSumMm = if (code >= 51) 6.4 else 0.0
            DailyForecastItem(
                dateIso = dateIsoStr,
                dayLabel = if (d == 0) "Today" else sdfDay.format(dayCal.time),
                fullDateLabel = sdfMonthDay.format(dayCal.time),
                weatherCode = code,
                maxTempC = dMax,
                minTempC = dMin,
                apparentMaxC = dMax - 0.5,
                apparentMinC = dMin - 1.0,
                maxPrecipProb = dProb,
                precipSumMm = dSumMm,
                sunriseTime = "06:44",
                sunsetTime = "17:29",
                daylightHours = 10.75,
                uvIndexMax = 5.5,
                windMaxKmh = 22.0,
                hourly = synthesizeDailyHourlyItems(
                    dateStr = dateIsoStr,
                    minTempC = dMin,
                    maxTempC = dMax,
                    weatherCode = code,
                    maxPrecipProb = dProb,
                    precipSumMm = dSumMm,
                    windMaxKmh = 22.0,
                    uvMax = 5.5
                )
            )
        }

        val isRainFallback = effectiveWeatherCode >= 51
        val currentHumidity = if (isRainFallback) 84 else 58
        val currentTelemetry = CurrentWeatherTelemetry(
            tempC = baseTemp,
            feelsLikeC = baseTemp - 0.7,
            highC = high,
            lowC = low,
            weatherCode = effectiveWeatherCode,
            isDay = isCurrentlyDay,
            humidity = currentHumidity,
            dewPointC = calculateDewPointCelsius(baseTemp, currentHumidity),
            windSpeedKmh = if (isRainFallback) 16.5 else 13.5,
            windGustsKmh = if (isRainFallback) 28.0 else 21.0,
            windDirectionDeg = 245,
            pressureHpa = if (isRainFallback) 1009.0 else 1016.0,
            visibilityKm = if (isRainFallback) 9.5 else 18.0,
            cloudCoverPercent = if (effectiveWeatherCode == 0) 8 else if (isRainFallback) 88 else 42,
            uvIndex = if (isCurrentlyDay) 3.2 else 0.0,
            precipitationMm = if (isRainFallback) 2.4 else 0.0
        )

        val sunProgress = computeSunProgress(
            currentTimeStr = "${liveDateIso}T$liveClockLabel",
            sunriseClock = "06:44",
            sunsetClock = "17:29"
        )

        val (activities, bestWindow) = evaluateActivities(currentTelemetry, hourlyList, airQuality)
        val insights = buildSmartInsights(currentTelemetry, hourlyList, dailyList, airQuality)
        val rainOutlook = buildRainTimingOutlook(currentTelemetry, hourlyList, dailyList)

        return CityWeatherBundle(
            cityId = city.id,
            cityName = city.name,
            regionName = city.regionName,
            countryName = city.countryName,
            latitude = city.latitude,
            longitude = city.longitude,
            elevationMeters = city.elevationMeters,
            timezoneId = effectiveTimezone,
            currentLocalTimeLabel = liveClockLabel,
            sunProgressFraction = sunProgress,
            current = currentTelemetry,
            hourly = hourlyList,
            daily = dailyList,
            airQuality = airQuality,
            rainOutlook = rainOutlook,
            insights = insights,
            activities = activities,
            bestOutdoorWindow = bestWindow,
            fetchedAtEpochMs = System.currentTimeMillis(),
            isLiveNetwork = false,
            provider = provider
        )
    }

    private fun buildRainTimingOutlook(
        current: CurrentWeatherTelemetry,
        hourly: List<HourlyForecastItem>,
        daily: List<DailyForecastItem>
    ): com.example.model.RainTimingOutlook {
        val rainPoints = hourly.take(48).map { item ->
            com.example.model.HourlyRainPoint(
                hourLabel = item.displayHour,
                probabilityPercent = item.precipProbability,
                precipMm = item.precipMm,
                tempC = item.tempC,
                windKmh = item.windSpeedKmh,
                isRaining = (item.precipProbability >= 60 && item.precipMm >= 0.25) ||
                    item.precipMm >= 0.35 ||
                    (item.weatherCode in listOf(61, 63, 65, 80, 81, 82, 95, 96, 99) && item.precipMm >= 0.20)
            )
        }

        val isCurrentlyRaining = (current.weatherCode in listOf(51, 53, 55, 61, 63, 65, 80, 81, 82, 95, 96, 99) &&
            current.precipitationMm >= 0.25) ||
            current.precipitationMm >= 0.50
        val firstRain = rainPoints.firstOrNull { it.isRaining || (it.probabilityPercent >= 65 && it.precipMm >= 0.25) }
        val peakRain = rainPoints.maxByOrNull { it.probabilityPercent }
        val peakProb = peakRain?.probabilityPercent ?: 0
        val totalRain7Days = daily.take(7).sumOf { it.precipSumMm }

        val nextRainOnsetLabel = if (isCurrentlyRaining) {
            "Precipitation active right now"
        } else if (firstRain != null) {
            "Rain expected around ${firstRain.hourLabel} (${firstRain.probabilityPercent}% chance, ${firstRain.tempC.roundToInt()}°C, wind ${firstRain.windKmh.roundToInt()} km/h)"
        } else {
            "No precipitation expected in the next 48 hours"
        }

        val peakRainWindow = if (peakRain != null && peakProb >= 55 && peakRain.precipMm >= 0.25) {
            "Peak rain chance: ${peakRain.hourLabel} at ${peakProb}% (${String.format(Locale.US, "%.1f", peakRain.precipMm)} mm, wind ${peakRain.windKmh.roundToInt()} km/h)"
        } else {
            "Clear, dry skies across the upcoming 7–10 day forecast horizon"
        }

        val riskLevel = when {
            peakProb >= 70 -> "High Rain Chance"
            peakProb >= 50 -> "Moderate Chance of Showers"
            peakProb >= 30 -> "Low / Spotty Showers"
            else -> "Dry Clear Horizon"
        }

        val rainAdvice = when {
            peakProb >= 65 -> "Rain showers likely. Expect reduced visibility and gusty surface winds."
            peakProb >= 45 -> "Scattered light showers possible. Check hourly rain radar before heading outdoors."
            else -> "Dry atmospheric conditions with clear skies and stable barometric pressure."
        }

        return com.example.model.RainTimingOutlook(
            hasRainInNext48h = isCurrentlyRaining || firstRain != null,
            nextRainOnsetLabel = nextRainOnsetLabel,
            peakRainWindowLabel = peakRainWindow,
            totalRainNext7DaysMm = totalRain7Days,
            peakPrecipProbability = peakProb,
            rainRiskLevel = riskLevel,
            rainAdvice = rainAdvice,
            hourlyRainTimeline = rainPoints.take(24)
        )
    }

    private fun buildSmartInsights(
        current: CurrentWeatherTelemetry,
        hourly: List<HourlyForecastItem>,
        daily: List<DailyForecastItem>,
        aqi: AirQualityTelemetry
    ): List<SmartWeatherInsight> {
        val insights = mutableListOf<SmartWeatherInsight>()

        // 1. Precipitation alert or clear window
        val peakRainHour = hourly.take(12).maxByOrNull { it.precipProbability }
        if (peakRainHour != null && peakRainHour.precipProbability >= 45) {
            insights.add(
                SmartWeatherInsight(
                    headline = "Rain Likely Around ${peakRainHour.displayHour} (${peakRainHour.precipProbability}%)",
                    detail = "Pack a waterproof shell or umbrella before heading out. Expect wet pavement and reduced visibility.",
                    tag = "PRECIPITATION"
                )
            )
        } else {
            insights.add(
                SmartWeatherInsight(
                    headline = "Dry Horizon Over the Next 12 Hours",
                    detail = "Precipitation probability stays below ${(peakRainHour?.precipProbability ?: 10)}%. Great conditions for commuting and outdoor errands.",
                    tag = "OUTLOOK"
                )
            )
        }

        // 2. Thermal & Clothing guidance
        val clothingAdvice = when {
            current.feelsLikeC < 8.0 -> "Chilly thermal feel (${current.feelsLikeC.roundToInt()}°C). Wear an insulated jacket and windproof outer layer."
            current.feelsLikeC < 16.0 -> "Crisp mild air. A breathable mid-layer or light sweater keeps you comfortable."
            current.feelsLikeC < 25.0 -> "Optimal thermal comfort zone. Light casual layers are ideal all day."
            else -> "Warm atmospheric conditions. Choose breathable fabrics and stay hydrated."
        }
        insights.add(
            SmartWeatherInsight(
                headline = "Thermal Comfort & Wardrobe",
                detail = clothingAdvice,
                tag = "FEELS LIKE"
            )
        )

        // 3. UV / Air Quality / Wind highlight
        if (current.uvIndex >= 6.0) {
            insights.add(
                SmartWeatherInsight(
                    headline = "High UV Radiation (Index ${String.format(Locale.US, "%.1f", current.uvIndex)})",
                    detail = "Apply broad-spectrum SPF 30+ sunscreen and wear UV-blocking sunglasses during midday hours.",
                    tag = "SOLAR UV"
                )
            )
        } else {
            insights.add(
                SmartWeatherInsight(
                    headline = "Air Quality is ${aqi.categoryLabel} (US AQI ${aqi.usAqi})",
                    detail = aqi.healthAdvice,
                    tag = "AIR QUALITY"
                )
            )
        }

        return insights
    }

    private fun evaluateActivities(
        current: CurrentWeatherTelemetry,
        hourly: List<HourlyForecastItem>,
        aqi: AirQualityTelemetry
    ): Pair<List<ActivitySuitability>, String> {
        val next12 = hourly.take(12).ifEmpty {
            listOf(
                HourlyForecastItem(
                    isoTime = "",
                    displayHour = "Now",
                    tempC = current.tempC,
                    feelsLikeC = current.feelsLikeC,
                    precipProbability = 10,
                    precipMm = 0.0,
                    weatherCode = current.weatherCode,
                    isDay = current.isDay,
                    windSpeedKmh = current.windSpeedKmh,
                    uvIndex = current.uvIndex,
                    humidity = current.humidity
                )
            )
        }

        // Find best 2-hour daytime outdoor window
        val bestHour = next12.minByOrNull { h ->
            val tempPenalty = abs(h.feelsLikeC - 19.0) * 2.2
            val rainPenalty = h.precipProbability * 0.9
            val windPenalty = (h.windSpeedKmh - 12.0).coerceAtLeast(0.0) * 1.4
            tempPenalty + rainPenalty + windPenalty + (if (!h.isDay) 15.0 else 0.0)
        } ?: next12.first()

        val bestWindowLabel = if (bestHour.displayHour == "Now") {
            "Right Now (Next 2 Hours)"
        } else {
            "Around ${bestHour.displayHour} (${bestHour.tempC.roundToInt()}°C, ${bestHour.precipProbability}% rain)"
        }

        val rainPenalty = (bestHour.precipProbability * 0.6).roundToInt()
        val aqiPenalty = ((aqi.usAqi - 35).coerceAtLeast(0) * 0.35).roundToInt()

        val runScore = (96 - abs(current.feelsLikeC - 16.0).roundToInt() * 2 - rainPenalty - aqiPenalty)
            .coerceIn(18, 99)
        val cycleScore = (94 - abs(current.feelsLikeC - 19.0).roundToInt() * 2 - (current.windSpeedKmh * 0.9).roundToInt() - rainPenalty)
            .coerceIn(15, 98)
        val photoScore = (92 - (if (current.cloudCoverPercent > 85) 20 else 0) - rainPenalty / 2)
            .coerceIn(25, 99)
        val stargazeScore = (98 - current.cloudCoverPercent - rainPenalty)
            .coerceIn(10, 99)
        val hikeScore = (95 - abs(current.feelsLikeC - 18.0).roundToInt() * 2 - rainPenalty - aqiPenalty)
            .coerceIn(20, 98)
        val patioScore = (95 - abs(current.feelsLikeC - 22.0).roundToInt() * 3 - (current.windSpeedKmh * 0.7).roundToInt() - rainPenalty)
            .coerceIn(15, 98)

        val list = listOf(
            ActivitySuitability(
                id = "running",
                name = "Outdoor Running",
                score = runScore,
                statusLabel = scoreLabel(runScore),
                recommendation = "Dew point ${current.dewPointC.roundToInt()}°C and ${current.windCardinal} breeze (${current.windSpeedKmh.roundToInt()} km/h) provide ${scoreLabel(runScore).lowercase()} pacing conditions.",
                bestTimeWindow = bestWindowLabel,
                accentColor = scoreColor(runScore)
            ),
            ActivitySuitability(
                id = "cycling",
                name = "Road & Gravel Cycling",
                score = cycleScore,
                statusLabel = scoreLabel(cycleScore),
                recommendation = "Sustained wind at ${current.windSpeedKmh.roundToInt()} km/h with gusts to ${current.windGustsKmh.roundToInt()} km/h from ${current.windDirectionDeg}° (${current.windCardinal}).",
                bestTimeWindow = bestWindowLabel,
                accentColor = scoreColor(cycleScore)
            ),
            ActivitySuitability(
                id = "photography",
                name = "Golden Hour Photography",
                score = photoScore,
                statusLabel = scoreLabel(photoScore),
                recommendation = "${current.cloudCoverPercent}% cloud cover creates dramatic diffused sky contrast with ${current.visibilityKm.roundToInt()} km visibility.",
                bestTimeWindow = "1 hr before Sunset",
                accentColor = scoreColor(photoScore)
            ),
            ActivitySuitability(
                id = "hiking",
                name = "Trail Hiking & Parks",
                score = hikeScore,
                statusLabel = scoreLabel(hikeScore),
                recommendation = "Air quality index is ${aqi.usAqi} (${aqi.categoryLabel}) with peak UV around ${String.format(Locale.US, "%.1f", current.uvIndex)}.",
                bestTimeWindow = bestWindowLabel,
                accentColor = scoreColor(hikeScore)
            ),
            ActivitySuitability(
                id = "stargazing",
                name = "Night Sky & Stargazing",
                score = stargazeScore,
                statusLabel = scoreLabel(stargazeScore),
                recommendation = "Sky transparency depends on ${current.cloudCoverPercent}% overhead cloud deck and ${current.humidity}% relative humidity.",
                bestTimeWindow = "After 21:30 Local",
                accentColor = scoreColor(stargazeScore)
            ),
            ActivitySuitability(
                id = "patio",
                name = "Al Fresco Dining & Patio",
                score = patioScore,
                statusLabel = scoreLabel(patioScore),
                recommendation = "Feels like ${current.feelsLikeC.roundToInt()}°C outside with ${bestHour.precipProbability}% chance of rain.",
                bestTimeWindow = bestWindowLabel,
                accentColor = scoreColor(patioScore)
            )
        )

        return list to bestWindowLabel
    }

    private fun scoreLabel(score: Int): String = when {
        score >= 82 -> "Ideal"
        score >= 65 -> "Good"
        score >= 45 -> "Fair"
        else -> "Poor"
    }

    private fun scoreColor(score: Int): Color = when {
        score >= 82 -> Color(0xFF34D399)
        score >= 65 -> Color(0xFF38BDF8)
        score >= 45 -> Color(0xFFFBBF24)
        else -> Color(0xFFFB7185)
    }

    private fun DailyDto.windMaxKmh(index: Int): Double {
        return this.windSpeed10mMax?.getOrNull(index) ?: 15.0
    }

    private fun synthesizeDailyHourlyItems(
        dateStr: String,
        minTempC: Double,
        maxTempC: Double,
        weatherCode: Int,
        maxPrecipProb: Int,
        precipSumMm: Double,
        windMaxKmh: Double,
        uvMax: Double
    ): List<HourlyForecastItem> {
        return (0 until 24 step 2).map { hourNum ->
            val isHourDay = hourNum in 7..18
            val wave = sin((hourNum - 6) * Math.PI / 12.0)
            val temp = ((maxTempC + minTempC) / 2.0) + ((maxTempC - minTempC) / 2.0) * wave
            val hProb = if (weatherCode >= 51) {
                (maxPrecipProb * (0.65 + 0.35 * abs(sin(hourNum * 0.4)))).roundToInt().coerceIn(20, 100)
            } else {
                maxPrecipProb
            }
            val hWind = (windMaxKmh * (0.60 + 0.35 * maxOf(0.0, wave))).coerceAtLeast(4.0)
            HourlyForecastItem(
                isoTime = String.format(Locale.US, "%sT%02d:00", dateStr, hourNum),
                displayHour = String.format(Locale.US, "%02d:00", hourNum),
                tempC = temp,
                feelsLikeC = temp - 0.6,
                precipProbability = hProb,
                precipMm = if (weatherCode >= 51) (precipSumMm / 12.0) else 0.0,
                weatherCode = weatherCode,
                isDay = isHourDay,
                windSpeedKmh = hWind,
                uvIndex = if (isHourDay) (uvMax * maxOf(0.15, wave)) else 0.0,
                humidity = if (weatherCode >= 51) 82 else 55,
                windGustsKmh = hWind * 1.35,
                windDirectionDeg = 240,
                cloudCoverPercent = if (weatherCode >= 51) 85 else if (weatherCode >= 2) 45 else 12
            )
        }
    }

    private fun GeocodingCityDto.toSavedCityEntity(): SavedCityEntity {
        val cleanName = sanitizeCityDisplayName(name).ifBlank { name }
        val cleanAdmin = admin1?.let { sanitizeCityDisplayName(it) }?.takeIf { it.isNotBlank() }
        val deterministicId = if (id != 0L) id else abs("${cleanName}_${latitude}_${longitude}".hashCode().toLong())
        return SavedCityEntity(
            id = deterministicId,
            name = cleanName,
            regionName = cleanAdmin ?: (country ?: "Global"),
            countryName = country?.takeIf { it.isNotBlank() } ?: (countryCode ?: ""),
            latitude = latitude,
            longitude = longitude,
            elevationMeters = elevation?.takeIf { it > 0.0 } ?: -1.0,
            timezoneId = timezone ?: "auto"
        )
    }

    private fun com.example.network.NominatimPlaceDto.toSavedCityEntity(): SavedCityEntity? {
        val latVal = lat.toDoubleOrNull() ?: return null
        val lonVal = lon.toDoubleOrNull() ?: return null
        if (!latVal.isFinite() || !lonVal.isFinite()) return null
        val addr = address
        val rawPlaceName = listOfNotNull(
            name?.trim()?.takeIf { it.isNotBlank() },
            addr?.village?.trim()?.takeIf { it.isNotBlank() },
            addr?.hamlet?.trim()?.takeIf { it.isNotBlank() },
            addr?.town?.trim()?.takeIf { it.isNotBlank() },
            addr?.suburb?.trim()?.takeIf { it.isNotBlank() },
            addr?.city?.trim()?.takeIf { it.isNotBlank() },
            displayName.substringBefore(",").trim().takeIf { it.isNotBlank() }
        ).firstOrNull() ?: return null

        val cleanName = sanitizeCityDisplayName(rawPlaceName).ifBlank { rawPlaceName }
        val regionParts = listOfNotNull(
            addr?.municipality?.let { sanitizeCityDisplayName(it) }?.takeIf { it.isNotBlank() && !it.equals(cleanName, ignoreCase = true) },
            addr?.county?.let { sanitizeCityDisplayName(it) }?.takeIf { it.isNotBlank() && !it.equals(cleanName, ignoreCase = true) },
            addr?.state?.let { sanitizeCityDisplayName(it) }?.takeIf { it.isNotBlank() && !it.equals(cleanName, ignoreCase = true) }
        ).distinct()
        val country = addr?.country?.trim()?.takeIf { it.isNotBlank() }
            ?: displayName.substringAfterLast(",").trim()
        val region = regionParts.joinToString(", ").ifBlank { country.ifBlank { "Local" } }
        val isGreece = addr?.countryCode.equals("gr", ignoreCase = true) ||
            country.contains("Ελλάδα", ignoreCase = true) ||
            country.contains("Greece", ignoreCase = true) ||
            (latVal in 34.8..41.8 && lonVal in 19.3..29.7)
        val matchedCatalogCity = localGreekCityCatalog.firstOrNull { (cat, _, _) ->
            abs(cat.latitude - latVal) < 0.015 && abs(cat.longitude - lonVal) < 0.015
        }?.first
        val idVal = matchedCatalogCity?.id ?: placeId.takeIf { it != 0L } ?: abs("${cleanName}_${latVal}_${lonVal}".hashCode().toLong())
        return SavedCityEntity(
            id = idVal,
            name = cleanName,
            regionName = region,
            countryName = country.ifBlank { if (isGreece) "Greece" else "Global" },
            latitude = latVal,
            longitude = lonVal,
            elevationMeters = matchedCatalogCity?.elevationMeters ?: -1.0,
            timezoneId = if (isGreece) "Europe/Athens" else "auto"
        )
    }

    private fun formatIsoHourLabel(isoTime: String): String {
        val tIndex = isoTime.indexOf('T')
        if (tIndex != -1 && isoTime.length >= tIndex + 6) {
            return isoTime.substring(tIndex + 1, tIndex + 6)
        }
        return isoTime
    }

    private fun extractClockTime(isoDateTime: String, fallback: String): String {
        val trimmed = isoDateTime.trim()
        val tIndex = trimmed.indexOf('T')
        if (tIndex != -1 && trimmed.length >= tIndex + 6) {
            return trimmed.substring(tIndex + 1, tIndex + 6)
        }
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx in 1..2 && trimmed.length >= colonIdx + 3) {
            val h = trimmed.substring(0, colonIdx).toIntOrNull()
            val m = trimmed.substring(colonIdx + 1, colonIdx + 3).toIntOrNull()
            if (h != null && h in 0..23 && m != null && m in 0..59) {
                return String.format(Locale.US, "%02d:%02d", h, m)
            }
        }
        return fallback
    }

    private fun computeSunProgress(currentTimeStr: String, sunriseClock: String, sunsetClock: String): Float {
        val currentMins = clockToMinutes(extractClockTime(currentTimeStr, "12:30"))
        val riseMins = clockToMinutes(sunriseClock)
        val setMins = clockToMinutes(sunsetClock)
        if (setMins <= riseMins) return 0.5f
        return ((currentMins - riseMins).toFloat() / (setMins - riseMins).toFloat()).coerceIn(0f, 1f)
    }

    private fun clockToMinutes(clock: String): Int {
        val parts = clock.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 12
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return h * 60 + m
    }

    private fun formatDayOfWeek(dateIso: String): String {
        return try {
            val utc = TimeZone.getTimeZone("UTC")
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utc }
            val date = parser.parse(dateIso) ?: return dateIso
            SimpleDateFormat("EEE", Locale.US).apply { timeZone = utc }.format(date)
        } catch (e: Exception) {
            dateIso
        }
    }

    private fun formatMonthDay(dateIso: String): String {
        return try {
            val utc = TimeZone.getTimeZone("UTC")
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utc }
            val date = parser.parse(dateIso) ?: return dateIso
            SimpleDateFormat("MMM d", Locale.US).apply { timeZone = utc }.format(date)
        } catch (e: Exception) {
            dateIso
        }
    }

    companion object {
        const val GPS_CITY_ID: Long = 999_999_001L

        fun canonicalCityNameKey(rawName: String): String {
            val cleaned = sanitizeCityDisplayName(rawName).ifBlank { rawName.trim() }
            var s = cleaned.lowercase(Locale.ROOT)
                .replace('ά', 'α')
                .replace('έ', 'ε')
                .replace('ή', 'η')
                .replace('ί', 'ι')
                .replace('ϊ', 'ι')
                .replace('ΐ', 'ι')
                .replace('ό', 'ο')
                .replace('ύ', 'υ')
                .replace('ϋ', 'υ')
                .replace('ΰ', 'υ')
                .replace('ώ', 'ω')
                .replace('ς', 'σ')
                .trim()
            val aliases = mapOf(
                "αθηνα" to "athens",
                "athina" to "athens",
                "athens" to "athens",
                "θεσσαλονικη" to "thessaloniki",
                "σαλονικη" to "thessaloniki",
                "salonika" to "thessaloniki",
                "thessaloniki" to "thessaloniki",
                "λαρισα" to "larissa",
                "λαρισαιων" to "larissa",
                "λαρισασ" to "larissa",
                "larisa" to "larissa",
                "larissa" to "larissa",
                "larisas" to "larissa",
                "βολοσ" to "volos",
                "volos" to "volos",
                "τρικαλα" to "trikala",
                "trikala" to "trikala",
                "καρδιτσα" to "karditsa",
                "karditsa" to "karditsa",
                "μουζακι" to "mouzaki",
                "mouzaki" to "mouzaki",
                "πατρα" to "patras",
                "patra" to "patras",
                "patras" to "patras",
                "ηρακλειο" to "heraklion",
                "irakleio" to "heraklion",
                "heraklion" to "heraklion",
                "ιωαννινα" to "ioannina",
                "γιαννενα" to "ioannina",
                "ioannina" to "ioannina",
                "χανια" to "chania",
                "chania" to "chania",
                "κατερινη" to "katerini",
                "katerini" to "katerini",
                "κοζανη" to "kozani",
                "kozani" to "kozani",
                "λαμια" to "lamia",
                "lamia" to "lamia",
                "καλαματα" to "kalamata",
                "kalamata" to "kalamata",
                "ροδοσ" to "rhodes",
                "rodos" to "rhodes",
                "rhodes" to "rhodes",
                "κερκυρα" to "corfu",
                "kerkyra" to "corfu",
                "corfu" to "corfu"
            )
            aliases[s]?.let { return it }

            val digraphs = listOf(
                "ου" to "u",
                "αι" to "e",
                "ει" to "i",
                "οι" to "i",
                "υι" to "i",
                "μπ" to "b",
                "ντ" to "d",
                "γκ" to "g",
                "γγ" to "g",
                "τσ" to "ts",
                "τζ" to "tz",
                "θ" to "th",
                "χ" to "ch",
                "ψ" to "ps",
                "ξ" to "ks"
            )
            for ((gr, lat) in digraphs) {
                s = s.replace(gr, lat)
            }
            val sb = StringBuilder(s.length)
            for (ch in s) {
                when (ch) {
                    'α' -> sb.append('a')
                    'β' -> sb.append('v')
                    'γ' -> sb.append('g')
                    'δ' -> sb.append('d')
                    'ε' -> sb.append('e')
                    'ζ' -> sb.append('z')
                    'η', 'ι', 'υ', 'y', 'u' -> sb.append('i')
                    'κ', 'c', 'q' -> sb.append('k')
                    'λ' -> sb.append('l')
                    'μ' -> sb.append('m')
                    'ν' -> sb.append('n')
                    'ο', 'ω', 'w' -> sb.append('o')
                    'π' -> sb.append('p')
                    'ρ' -> sb.append('r')
                    'σ' -> sb.append('s')
                    'τ' -> sb.append('t')
                    'φ' -> sb.append('f')
                    'h', 'x' -> sb.append("ch")
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
                .replace("ai", "e")
                .replace("ei", "i")
                .replace("oi", "i")
                .replace("ou", "i")
                .replace("ua", "ia")
                .replace("ya", "ia")
                .replace("ch", "k")
                .replace(Regex("(.)\\1+"), "$1")
                .trim()
        }

        fun resolveCanonicalCityId(name: String, lat: Double, lon: Double): Long {
            val key = canonicalCityNameKey(name)
            if (isGreeceLocation(null, lat, lon)) {
                when (key) {
                    "athens" -> return 2643710L
                    "larissa" -> return 258576L
                    "thessaloniki" -> return 734077L
                    "volos" -> return 251833L
                    "trikala" -> return 252661L
                    "karditsa" -> return 260114L
                    "patras" -> return 255683L
                    "heraklion" -> return 261745L
                    "ioannina" -> return 261779L
                    "chania" -> return 260413L
                    "katerini" -> return 259656L
                    "kozani" -> return 259285L
                    "lamia" -> return 258700L
                    "kalamata" -> return 259820L
                    "rhodes" -> return 400666L
                    "corfu" -> return 2463679L
                }
            }
            val seed = if (key.isNotBlank()) {
                val geoBucket = "${(lat * 4.0).roundToInt()}_${(lon * 4.0).roundToInt()}"
                abs("$key|$geoBucket".hashCode().toLong())
            } else {
                abs((lat * 1000).roundToInt().toLong() * 31L + (lon * 1000).roundToInt().toLong())
            }
            return 8_000_000L + (seed % 1_900_000L)
        }

        fun areCitiesSameLocation(a: SavedCityEntity, b: SavedCityEntity): Boolean {
            val dLat = abs(a.latitude - b.latitude)
            val dLon = abs(a.longitude - b.longitude)
            if (a.id == b.id && a.id != GPS_CITY_ID && dLat < 0.35 && dLon < 0.35) return true
            // Very close coordinates (~3.5 km) are always the same place
            if (dLat < 0.035 && dLon < 0.035) return true
            val keyA = canonicalCityNameKey(a.name)
            val keyB = canonicalCityNameKey(b.name)
            if (keyA.isNotBlank() && keyA == keyB) {
                // Same canonical city name (e.g., "Larissa" / "Larisa" / "Λάρισα" or "Athens" / "Αθήνα") within ~40 km
                if (dLat < 0.35 && dLon < 0.35) return true
                if (a.countryName.equals(b.countryName, ignoreCase = true)) return true
            }
            return false
        }

        fun sanitizeCityDisplayName(raw: String): String {
            var cleaned = raw.trim()
            if (cleaned.isEmpty()) return ""
            val exactRejections = setOf(
                "dimos larisa",
                "dimos larissa",
                "dimos larisas",
                "δήμος λαρισαίων",
                "δήμος λάρισας",
                "dimos",
                "δήμος"
            )
            if (cleaned.lowercase(Locale.ROOT) in exactRejections) {
                return ""
            }
            val prefixes = listOf(
                "Dimos ",
                "dimos ",
                "Δήμος ",
                "δήμος ",
                "Municipality of ",
                "municipality of ",
                "Δημοτική Ενότητα ",
                "Regional Unit of "
            )
            for (prefix in prefixes) {
                if (cleaned.startsWith(prefix, ignoreCase = true)) {
                    cleaned = cleaned.substring(prefix.length).trim()
                }
            }
            if (cleaned.equals("Larisa", ignoreCase = true) || cleaned.equals("Larisas", ignoreCase = true)) {
                return "Larissa"
            }
            if (cleaned.equals("Λαρισαίων", ignoreCase = true) || cleaned.equals("Λάρισας", ignoreCase = true)) {
                return "Λάρισα"
            }
            return cleaned
        }

        internal fun buildBundleCacheKey(
            cityId: Long,
            provider: com.example.model.WeatherProvider,
            localDateKey: String,
            latitude: Double,
            longitude: Double
        ): String {
            return "${cityId}_${provider.id}_${localDateKey}_${String.format(Locale.US, "%.3f_%.3f", latitude, longitude)}"
        }

        internal fun resolveHourlyStartIndex(
            hourlyTimes: List<String>,
            serverHourPrefix: String?,
            liveHourPrefix: String,
            targetDateIso: String
        ): Int {
            if (hourlyTimes.isEmpty()) return 0
            if (!serverHourPrefix.isNullOrBlank()) {
                val serverIdx = hourlyTimes.indexOfFirst { it.startsWith(serverHourPrefix) }
                if (serverIdx >= 0) return serverIdx
            }
            val liveIdx = hourlyTimes.indexOfFirst { it.startsWith(liveHourPrefix) }
            if (liveIdx >= 0) return liveIdx

            // Fallback: pick the closest available hour on the target date rather than jumping blindly to index 0
            val targetHour = liveHourPrefix.substringAfter('T', "").take(2).toIntOrNull()
            val sameDayIndices = hourlyTimes.indices.filter { hourlyTimes[it].startsWith(targetDateIso) }
            if (sameDayIndices.isNotEmpty()) {
                if (targetHour != null) {
                    val closestPastOrCurrent = sameDayIndices.lastOrNull { idx ->
                        val h = hourlyTimes[idx].substringAfter('T', "").take(2).toIntOrNull()
                        h != null && h <= targetHour
                    }
                    if (closestPastOrCurrent != null) return closestPastOrCurrent
                }
                return sameDayIndices.first()
            }
            return 0
        }

        private fun isExplicitUtcOrGmtId(id: String): Boolean {
            return id.equals("GMT", ignoreCase = true) ||
                id.equals("UTC", ignoreCase = true) ||
                id.equals("Etc/GMT", ignoreCase = true) ||
                id.equals("Etc/UTC", ignoreCase = true) ||
                id.startsWith("GMT+", ignoreCase = true) ||
                id.startsWith("GMT-", ignoreCase = true) ||
                id.startsWith("UTC+", ignoreCase = true) ||
                id.startsWith("UTC-", ignoreCase = true)
        }

        internal fun isValidTimezoneId(timezoneId: String?): Boolean {
            val clean = timezoneId?.trim().orEmpty()
            if (clean.isBlank() || clean.equals("auto", ignoreCase = true)) return false
            if (isExplicitUtcOrGmtId(clean)) return true
            val resolved = TimeZone.getTimeZone(clean)
            return !resolved.id.equals("GMT", ignoreCase = true)
        }

        fun isGreeceLocation(
            countryName: String?,
            latitude: Double,
            longitude: Double
        ): Boolean {
            if (latitude in 34.7..41.8 && longitude in 19.3..29.7) return true
            val mentionsGreece = !countryName.isNullOrBlank() && (
                countryName.contains("Greece", ignoreCase = true) ||
                    countryName.contains("Ελλάδ", ignoreCase = true) ||
                    countryName.contains("Hellas", ignoreCase = true)
                )
            return mentionsGreece && latitude in 34.0..42.5 && longitude in 18.5..30.5
        }

        fun isTimezoneGeographicallyPlausible(
            timezoneId: String?,
            latitude: Double,
            longitude: Double
        ): Boolean {
            if (!isValidTimezoneId(timezoneId)) return false
            if (!latitude.isFinite() || !longitude.isFinite()) return true
            if (abs(latitude) < 0.001 && abs(longitude) < 0.001) return true
            val clean = timezoneId!!.trim()
            if (clean.equals("Europe/Athens", ignoreCase = true) &&
                (longitude < 14.0 || longitude > 40.0 || latitude < 20.0)
            ) {
                return false
            }
            val tz = TimeZone.getTimeZone(resolveEffectiveTimezoneId(clean))
            val offsetHours = tz.rawOffset / 3_600_000.0
            val solarHours = longitude / 15.0
            val rawDiff = abs(offsetHours - solarHours) % 24.0
            val circularDiff = minOf(rawDiff, 24.0 - rawDiff)
            return circularDiff <= 4.5
        }

        fun resolveEffectiveTimezoneForCity(
            timezoneId: String?,
            latitude: Double,
            longitude: Double,
            countryName: String? = null
        ): String {
            val clean = timezoneId?.trim().orEmpty()
            if (clean.isNotBlank() &&
                !clean.equals("auto", ignoreCase = true) &&
                isTimezoneGeographicallyPlausible(clean, latitude, longitude)
            ) {
                return resolveEffectiveTimezoneId(clean)
            }
            if (isGreeceLocation(countryName, latitude, longitude)) {
                return "Europe/Athens"
            }
            val deviceTzId = TimeZone.getDefault().id
            if (isTimezoneGeographicallyPlausible(deviceTzId, latitude, longitude)) {
                return deviceTzId
            }
            if (latitude.isFinite() && longitude.isFinite() && (abs(latitude) >= 0.001 || abs(longitude) >= 0.001)) {
                val approxHours = (longitude / 15.0).roundToInt().coerceIn(-12, 14)
                return when {
                    approxHours == 0 -> "UTC"
                    approxHours > 0 -> String.format(Locale.US, "GMT+%02d:00", approxHours)
                    else -> String.format(Locale.US, "GMT-%02d:00", abs(approxHours))
                }
            }
            return resolveEffectiveTimezoneId(null)
        }

        fun resolveEffectiveTimezoneId(timezoneId: String?): String {
            val clean = timezoneId?.trim().orEmpty()
            if (clean.isBlank() || clean.equals("auto", ignoreCase = true)) {
                val deviceTzId = TimeZone.getDefault().id
                return if (deviceTzId.isNotBlank() && !deviceTzId.equals("auto", ignoreCase = true)) {
                    deviceTzId
                } else {
                    "UTC"
                }
            }
            if (isExplicitUtcOrGmtId(clean)) {
                return clean
            }
            val parsed = TimeZone.getTimeZone(clean)
            return if (!parsed.id.equals("GMT", ignoreCase = true)) {
                parsed.id
            } else {
                val deviceTzId = TimeZone.getDefault().id
                if (deviceTzId.isNotBlank() && !deviceTzId.equals("auto", ignoreCase = true)) {
                    deviceTzId
                } else {
                    "UTC"
                }
            }
        }

        fun formatLiveClockInTimezone(timezoneId: String?, epochMs: Long = System.currentTimeMillis()): String {
            val tz = TimeZone.getTimeZone(resolveEffectiveTimezoneId(timezoneId))
            val sdf = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = tz }
            return sdf.format(java.util.Date(epochMs))
        }

        fun formatLiveDateIsoInTimezone(timezoneId: String?, epochMs: Long = System.currentTimeMillis()): String {
            val tz = TimeZone.getTimeZone(resolveEffectiveTimezoneId(timezoneId))
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
            return sdf.format(java.util.Date(epochMs))
        }

        fun getCurrentHourInTimezone(timezoneId: String?, epochMs: Long = System.currentTimeMillis()): Int {
            val tz = TimeZone.getTimeZone(resolveEffectiveTimezoneId(timezoneId))
            val cal = Calendar.getInstance(tz).apply { timeInMillis = epochMs }
            return cal.get(Calendar.HOUR_OF_DAY)
        }
    }
}
