package com.example.data

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.model.ActivitySuitability
import com.example.model.AirQualityTelemetry
import com.example.model.CityWeatherBundle
import com.example.model.CurrentWeatherTelemetry
import com.example.model.DailyForecastItem
import com.example.model.HourlyForecastItem
import com.example.model.HourlyRainPoint
import com.example.model.MetarCalibrationSummary
import com.example.model.Minutely15Point
import com.example.model.ModelConsensusSnapshot
import com.example.model.RainTimingOutlook
import com.example.model.SmartWeatherInsight
import com.example.model.WeatherProvider
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Ultra-fast, atomic, GZIP-compressed persistent disk cache for full [CityWeatherBundle] snapshots.
 *
 * Compresses JSON payloads by ~80-85% (~20-25 KB per city) in app-private `filesDir/zephyr_bundle_cache/`
 * and retains at most 6 recent bundles for ultra-small storage usage while preserving instant frame-1 startup.
 */
class WeatherBundleDiskCache(context: Context) {

    private val cacheDir: File = File((context.applicationContext ?: context).filesDir, CACHE_DIR_NAME)

    private val adapter by lazy {
        Moshi.Builder().build().adapter(CachedWeatherBundleDto::class.java)
    }

    private val writeLock = Any()

    fun saveBundle(bundle: CityWeatherBundle) {
        if (!bundle.isLiveNetwork) return
        synchronized(writeLock) {
            runCatching {
                if (!cacheDir.exists()) {
                    cacheDir.mkdirs()
                }
                val dto = bundle.toDiskDto()
                val jsonBytes = adapter.toJson(dto).toByteArray(Charsets.UTF_8)
                val targetFile = bundleFile(bundle.cityId, bundle.provider.id)
                val tmpFile = File(cacheDir, "${targetFile.name}.${System.nanoTime()}.tmp")
                try {
                    GZIPOutputStream(FileOutputStream(tmpFile)).use { gz ->
                        gz.write(jsonBytes)
                    }
                    if (!tmpFile.renameTo(targetFile)) {
                        GZIPOutputStream(FileOutputStream(targetFile)).use { gz ->
                            gz.write(jsonBytes)
                        }
                    }
                } finally {
                    if (tmpFile.exists()) {
                        tmpFile.delete()
                    }
                }
                // Remove legacy uncompressed file for the same city/provider if present
                legacyBundleFile(bundle.cityId, bundle.provider.id).takeIf { it.exists() }?.delete()

                // Keep disk storage minimal by retaining only the 6 most recently used compressed bundles
                val files = cacheDir.listFiles { f ->
                    f.isFile && (f.name.endsWith(".json.gz") || f.name.endsWith(".json"))
                }
                if (files != null && files.size > MAX_CACHED_FILES) {
                    files.sortedByDescending { it.lastModified() }
                        .drop(MAX_CACHED_FILES)
                        .forEach { it.delete() }
                }
            }
        }
    }

    fun loadBundle(cityId: Long, provider: WeatherProvider): CityWeatherBundle? {
        return readFile(bundleFile(cityId, provider.id))
            ?: readFile(legacyBundleFile(cityId, provider.id))
    }

    fun loadLatestBundleForCity(cityId: Long): CityWeatherBundle? {
        return runCatching {
            if (!cacheDir.exists()) return null
            val prefix = "bundle_${cityId}_"
            val candidates = cacheDir.listFiles { file ->
                file.isFile && file.name.startsWith(prefix) &&
                    (file.name.endsWith(".json.gz") || file.name.endsWith(".json"))
            } ?: return null
            candidates
                .sortedByDescending { it.lastModified() }
                .firstNotNullOfOrNull { readFile(it) }
        }.getOrNull()
    }

    fun clearCity(cityId: Long) {
        runCatching {
            if (!cacheDir.exists()) return
            val prefix = "bundle_${cityId}_"
            cacheDir.listFiles { file ->
                file.isFile && file.name.startsWith(prefix)
            }?.forEach { it.delete() }
        }
    }

    fun pruneExpired(maxAgeMs: Long = MAX_DISK_CACHE_AGE_MS) {
        runCatching {
            if (!cacheDir.exists()) return
            val cutoff = System.currentTimeMillis() - maxAgeMs
            cacheDir.listFiles()?.forEach { file ->
                if (file.isFile && (file.name.endsWith(".tmp") || file.lastModified() < cutoff)) {
                    file.delete()
                }
            }
        }
    }

    private fun bundleFile(cityId: Long, providerId: String): File {
        val safeProvider = providerId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(cacheDir, "bundle_${cityId}_${safeProvider}.json.gz")
    }

    private fun legacyBundleFile(cityId: Long, providerId: String): File {
        val safeProvider = providerId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(cacheDir, "bundle_${cityId}_${safeProvider}.json")
    }

    private fun readFile(file: File): CityWeatherBundle? {
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            val raw = if (file.name.endsWith(".gz")) {
                GZIPInputStream(FileInputStream(file)).bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                file.readText(Charsets.UTF_8)
            }
            if (raw.isBlank()) return null
            val dto = adapter.fromJson(raw) ?: return null
            if (dto.schemaVersion != SCHEMA_VERSION) return null
            if ((System.currentTimeMillis() - dto.fetchedAtEpochMs) > MAX_DISK_CACHE_AGE_MS) return null
            dto.toDomain()
        }.getOrNull()
    }

    companion object {
        private const val CACHE_DIR_NAME = "zephyr_bundle_cache"
        private const val SCHEMA_VERSION = 3
        private const val MAX_DISK_CACHE_AGE_MS = 48L * 60L * 60L * 1000L // 48 hours
        private const val MAX_CACHED_FILES = 6
    }
}

@JsonClass(generateAdapter = true)
internal data class CachedWeatherBundleDto(
    val schemaVersion: Int = 3,
    val cityId: Long,
    val cityName: String,
    val regionName: String,
    val countryName: String,
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Double,
    val timezoneId: String,
    val currentLocalTimeLabel: String,
    val sunProgressFraction: Float,
    val current: CachedCurrentTelemetryDto,
    val hourly: List<CachedHourlyForecastDto>,
    val daily: List<CachedDailyForecastDto>,
    val airQuality: CachedAirQualityDto,
    val rainOutlook: CachedRainOutlookDto,
    val insights: List<CachedSmartInsightDto>,
    val activities: List<CachedActivitySuitabilityDto>,
    val bestOutdoorWindow: String,
    val fetchedAtEpochMs: Long,
    val isLiveNetwork: Boolean,
    val providerId: String,
    val activeModelCount: Int = 1,
    val activeModelsSummary: String = "Open-Meteo",
    val ensembleSpreadTempC: Double = 0.0,
    val webcamVerifiedSkyLabel: String? = null,
    val webcamVerifiedCount: Int = 0,
    val forecastConfidencePercent: Int = 88,
    val modelSnapshots: List<CachedModelSnapshotDto> = emptyList(),
    val metarCalibration: CachedMetarCalibrationDto? = null,
    val minutely15Nowcast: List<CachedMinutely15PointDto> = emptyList()
)

@JsonClass(generateAdapter = true)
internal data class CachedModelSnapshotDto(
    val id: String,
    val name: String,
    val shortTag: String,
    val resolutionLabel: String,
    val currentTempC: Double,
    val todayHighC: Double,
    val todayLowC: Double,
    val rainProbNext6h: Int,
    val windSpeedKmh: Double,
    val weatherCode: Int,
    val weightPercent: Int,
    val isPrimary: Boolean = false
)

@JsonClass(generateAdapter = true)
internal data class CachedMetarCalibrationDto(
    val icaoId: String,
    val stationName: String = "",
    val stationCount: Int = 1,
    val contributingIcaos: List<String> = emptyList(),
    val distanceKm: Double,
    val stationElevationM: Double,
    val observedTempC: Double?,
    val appliedTempDeltaC: Double,
    val pressureHpa: Double?,
    val observedAgeMinutes: Int,
    val cressmanWeightPercent: Int
)

@JsonClass(generateAdapter = true)
internal data class CachedMinutely15PointDto(
    val timeLabel: String,
    val precipMmPerHour: Double,
    val snowfallCm: Double = 0.0,
    val weatherCode: Int = 0
)

@JsonClass(generateAdapter = true)
internal data class CachedCurrentTelemetryDto(
    val tempC: Double,
    val feelsLikeC: Double,
    val highC: Double,
    val lowC: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val humidity: Int,
    val dewPointC: Double,
    val windSpeedKmh: Double,
    val windGustsKmh: Double,
    val windDirectionDeg: Int,
    val pressureHpa: Double,
    val visibilityKm: Double,
    val cloudCoverPercent: Int,
    val uvIndex: Double,
    val precipitationMm: Double,
    val pressureTrend: String = "Steady",
    val pressureDeltaHpa: Double = 0.0
)

@JsonClass(generateAdapter = true)
internal data class CachedHourlyForecastDto(
    val isoTime: String,
    val displayHour: String,
    val tempC: Double,
    val feelsLikeC: Double,
    val precipProbability: Int,
    val precipMm: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val windSpeedKmh: Double,
    val uvIndex: Double,
    val humidity: Int,
    val windGustsKmh: Double,
    val windDirectionDeg: Int,
    val cloudCoverPercent: Int
)

@JsonClass(generateAdapter = true)
internal data class CachedDailyForecastDto(
    val dateIso: String,
    val dayLabel: String,
    val fullDateLabel: String,
    val weatherCode: Int,
    val maxTempC: Double,
    val minTempC: Double,
    val apparentMaxC: Double,
    val apparentMinC: Double,
    val maxPrecipProb: Int,
    val precipSumMm: Double,
    val sunriseTime: String,
    val sunsetTime: String,
    val daylightHours: Double,
    val uvIndexMax: Double,
    val windMaxKmh: Double,
    val hourly: List<CachedHourlyForecastDto> = emptyList()
)

@JsonClass(generateAdapter = true)
internal data class CachedAirQualityDto(
    val usAqi: Int,
    val europeanAqi: Int,
    val pm25: Double,
    val pm10: Double,
    val ozone: Double,
    val nitrogenDioxide: Double,
    val carbonMonoxide: Double
)

@JsonClass(generateAdapter = true)
internal data class CachedHourlyRainPointDto(
    val hourLabel: String,
    val probabilityPercent: Int,
    val precipMm: Double,
    val tempC: Double,
    val windKmh: Double,
    val isRaining: Boolean
)

@JsonClass(generateAdapter = true)
internal data class CachedRainOutlookDto(
    val hasRainInNext48h: Boolean,
    val nextRainOnsetLabel: String,
    val peakRainWindowLabel: String,
    val totalRainNext7DaysMm: Double,
    val peakPrecipProbability: Int,
    val rainRiskLevel: String,
    val rainAdvice: String,
    val hourlyRainTimeline: List<CachedHourlyRainPointDto>
)

@JsonClass(generateAdapter = true)
internal data class CachedSmartInsightDto(
    val headline: String,
    val detail: String,
    val tag: String
)

@JsonClass(generateAdapter = true)
internal data class CachedActivitySuitabilityDto(
    val id: String,
    val name: String,
    val score: Int,
    val statusLabel: String,
    val recommendation: String,
    val bestTimeWindow: String,
    val accentColorArgb: Long
)

private fun HourlyForecastItem.toDiskDto() = CachedHourlyForecastDto(
    isoTime = isoTime,
    displayHour = displayHour,
    tempC = tempC,
    feelsLikeC = feelsLikeC,
    precipProbability = precipProbability,
    precipMm = precipMm,
    weatherCode = weatherCode,
    isDay = isDay,
    windSpeedKmh = windSpeedKmh,
    uvIndex = uvIndex,
    humidity = humidity,
    windGustsKmh = windGustsKmh,
    windDirectionDeg = windDirectionDeg,
    cloudCoverPercent = cloudCoverPercent
)

private fun CachedHourlyForecastDto.toDomain() = HourlyForecastItem(
    isoTime = isoTime,
    displayHour = displayHour,
    tempC = tempC,
    feelsLikeC = feelsLikeC,
    precipProbability = precipProbability,
    precipMm = precipMm,
    weatherCode = weatherCode,
    isDay = isDay,
    windSpeedKmh = windSpeedKmh,
    uvIndex = uvIndex,
    humidity = humidity,
    windGustsKmh = windGustsKmh,
    windDirectionDeg = windDirectionDeg,
    cloudCoverPercent = cloudCoverPercent
)

private fun CityWeatherBundle.toDiskDto() = CachedWeatherBundleDto(
    schemaVersion = 3,
    cityId = cityId,
    cityName = cityName,
    regionName = regionName,
    countryName = countryName,
    latitude = latitude,
    longitude = longitude,
    elevationMeters = elevationMeters,
    timezoneId = timezoneId,
    currentLocalTimeLabel = currentLocalTimeLabel,
    sunProgressFraction = sunProgressFraction,
    current = CachedCurrentTelemetryDto(
        tempC = current.tempC,
        feelsLikeC = current.feelsLikeC,
        highC = current.highC,
        lowC = current.lowC,
        weatherCode = current.weatherCode,
        isDay = current.isDay,
        humidity = current.humidity,
        dewPointC = current.dewPointC,
        windSpeedKmh = current.windSpeedKmh,
        windGustsKmh = current.windGustsKmh,
        windDirectionDeg = current.windDirectionDeg,
        pressureHpa = current.pressureHpa,
        visibilityKm = current.visibilityKm,
        cloudCoverPercent = current.cloudCoverPercent,
        uvIndex = current.uvIndex,
        precipitationMm = current.precipitationMm,
        pressureTrend = current.pressureTrend,
        pressureDeltaHpa = current.pressureDeltaHpa
    ),
    hourly = hourly.map { it.toDiskDto() },
    daily = daily.map { day ->
        CachedDailyForecastDto(
            dateIso = day.dateIso,
            dayLabel = day.dayLabel,
            fullDateLabel = day.fullDateLabel,
            weatherCode = day.weatherCode,
            maxTempC = day.maxTempC,
            minTempC = day.minTempC,
            apparentMaxC = day.apparentMaxC,
            apparentMinC = day.apparentMinC,
            maxPrecipProb = day.maxPrecipProb,
            precipSumMm = day.precipSumMm,
            sunriseTime = day.sunriseTime,
            sunsetTime = day.sunsetTime,
            daylightHours = day.daylightHours,
            uvIndexMax = day.uvIndexMax,
            windMaxKmh = day.windMaxKmh,
            hourly = day.hourly.map { it.toDiskDto() }
        )
    },
    airQuality = CachedAirQualityDto(
        usAqi = airQuality.usAqi,
        europeanAqi = airQuality.europeanAqi,
        pm25 = airQuality.pm25,
        pm10 = airQuality.pm10,
        ozone = airQuality.ozone,
        nitrogenDioxide = airQuality.nitrogenDioxide,
        carbonMonoxide = airQuality.carbonMonoxide
    ),
    rainOutlook = CachedRainOutlookDto(
        hasRainInNext48h = rainOutlook.hasRainInNext48h,
        nextRainOnsetLabel = rainOutlook.nextRainOnsetLabel,
        peakRainWindowLabel = rainOutlook.peakRainWindowLabel,
        totalRainNext7DaysMm = rainOutlook.totalRainNext7DaysMm,
        peakPrecipProbability = rainOutlook.peakPrecipProbability,
        rainRiskLevel = rainOutlook.rainRiskLevel,
        rainAdvice = rainOutlook.rainAdvice,
        hourlyRainTimeline = rainOutlook.hourlyRainTimeline.map { pt ->
            CachedHourlyRainPointDto(
                hourLabel = pt.hourLabel,
                probabilityPercent = pt.probabilityPercent,
                precipMm = pt.precipMm,
                tempC = pt.tempC,
                windKmh = pt.windKmh,
                isRaining = pt.isRaining
            )
        }
    ),
    insights = insights.map {
        CachedSmartInsightDto(headline = it.headline, detail = it.detail, tag = it.tag)
    },
    activities = activities.map {
        CachedActivitySuitabilityDto(
            id = it.id,
            name = it.name,
            score = it.score,
            statusLabel = it.statusLabel,
            recommendation = it.recommendation,
            bestTimeWindow = it.bestTimeWindow,
            accentColorArgb = it.accentColor.toArgb().toLong()
        )
    },
    bestOutdoorWindow = bestOutdoorWindow,
    fetchedAtEpochMs = fetchedAtEpochMs,
    isLiveNetwork = isLiveNetwork,
    providerId = provider.id,
    activeModelCount = activeModelCount,
    activeModelsSummary = activeModelsSummary,
    ensembleSpreadTempC = ensembleSpreadTempC,
    webcamVerifiedSkyLabel = webcamVerifiedSkyLabel,
    webcamVerifiedCount = webcamVerifiedCount,
    forecastConfidencePercent = forecastConfidencePercent,
    modelSnapshots = modelSnapshots.map { m ->
        CachedModelSnapshotDto(
            id = m.id,
            name = m.name,
            shortTag = m.shortTag,
            resolutionLabel = m.resolutionLabel,
            currentTempC = m.currentTempC,
            todayHighC = m.todayHighC,
            todayLowC = m.todayLowC,
            rainProbNext6h = m.rainProbNext6h,
            windSpeedKmh = m.windSpeedKmh,
            weatherCode = m.weatherCode,
            weightPercent = m.weightPercent,
            isPrimary = m.isPrimary
        )
    },
    metarCalibration = metarCalibration?.let { mc ->
        CachedMetarCalibrationDto(
            icaoId = mc.icaoId,
            stationName = mc.stationName,
            stationCount = mc.stationCount,
            contributingIcaos = mc.contributingIcaos,
            distanceKm = mc.distanceKm,
            stationElevationM = mc.stationElevationM,
            observedTempC = mc.observedTempC,
            appliedTempDeltaC = mc.appliedTempDeltaC,
            pressureHpa = mc.pressureHpa,
            observedAgeMinutes = mc.observedAgeMinutes,
            cressmanWeightPercent = mc.cressmanWeightPercent
        )
    },
    minutely15Nowcast = minutely15Nowcast.map { pt ->
        CachedMinutely15PointDto(
            timeLabel = pt.timeLabel,
            precipMmPerHour = pt.precipMmPerHour,
            snowfallCm = pt.snowfallCm,
            weatherCode = pt.weatherCode
        )
    }
)

private fun CachedWeatherBundleDto.toDomain(): CityWeatherBundle {
    val resolvedProvider = WeatherProvider.entries.find { it.id == providerId }
        ?: WeatherProvider.BEST_MATCH
    return CityWeatherBundle(
        cityId = cityId,
        cityName = cityName,
        regionName = regionName,
        countryName = countryName,
        latitude = latitude,
        longitude = longitude,
        elevationMeters = elevationMeters,
        timezoneId = timezoneId,
        currentLocalTimeLabel = currentLocalTimeLabel,
        sunProgressFraction = sunProgressFraction,
        current = CurrentWeatherTelemetry(
            tempC = current.tempC,
            feelsLikeC = current.feelsLikeC,
            highC = current.highC,
            lowC = current.lowC,
            weatherCode = current.weatherCode,
            isDay = current.isDay,
            humidity = current.humidity,
            dewPointC = current.dewPointC,
            windSpeedKmh = current.windSpeedKmh,
            windGustsKmh = current.windGustsKmh,
            windDirectionDeg = current.windDirectionDeg,
            pressureHpa = current.pressureHpa,
            visibilityKm = current.visibilityKm,
            cloudCoverPercent = current.cloudCoverPercent,
            uvIndex = current.uvIndex,
            precipitationMm = current.precipitationMm,
            pressureTrend = current.pressureTrend,
            pressureDeltaHpa = current.pressureDeltaHpa
        ),
        hourly = hourly.map { it.toDomain() },
        daily = daily.map { day ->
            DailyForecastItem(
                dateIso = day.dateIso,
                dayLabel = day.dayLabel,
                fullDateLabel = day.fullDateLabel,
                weatherCode = day.weatherCode,
                maxTempC = day.maxTempC,
                minTempC = day.minTempC,
                apparentMaxC = day.apparentMaxC,
                apparentMinC = day.apparentMinC,
                maxPrecipProb = day.maxPrecipProb,
                precipSumMm = day.precipSumMm,
                sunriseTime = day.sunriseTime,
                sunsetTime = day.sunsetTime,
                daylightHours = day.daylightHours,
                uvIndexMax = day.uvIndexMax,
                windMaxKmh = day.windMaxKmh,
                hourly = day.hourly.map { it.toDomain() }
            )
        },
        airQuality = AirQualityTelemetry(
            usAqi = airQuality.usAqi,
            europeanAqi = airQuality.europeanAqi,
            pm25 = airQuality.pm25,
            pm10 = airQuality.pm10,
            ozone = airQuality.ozone,
            nitrogenDioxide = airQuality.nitrogenDioxide,
            carbonMonoxide = airQuality.carbonMonoxide
        ),
        rainOutlook = RainTimingOutlook(
            hasRainInNext48h = rainOutlook.hasRainInNext48h,
            nextRainOnsetLabel = rainOutlook.nextRainOnsetLabel,
            peakRainWindowLabel = rainOutlook.peakRainWindowLabel,
            totalRainNext7DaysMm = rainOutlook.totalRainNext7DaysMm,
            peakPrecipProbability = rainOutlook.peakPrecipProbability,
            rainRiskLevel = rainOutlook.rainRiskLevel,
            rainAdvice = rainOutlook.rainAdvice,
            hourlyRainTimeline = rainOutlook.hourlyRainTimeline.map { pt ->
                HourlyRainPoint(
                    hourLabel = pt.hourLabel,
                    probabilityPercent = pt.probabilityPercent,
                    precipMm = pt.precipMm,
                    tempC = pt.tempC,
                    windKmh = pt.windKmh,
                    isRaining = pt.isRaining
                )
            }
        ),
        insights = insights.map {
            SmartWeatherInsight(headline = it.headline, detail = it.detail, tag = it.tag)
        },
        activities = activities.map {
            ActivitySuitability(
                id = it.id,
                name = it.name,
                score = it.score,
                statusLabel = it.statusLabel,
                recommendation = it.recommendation,
                bestTimeWindow = it.bestTimeWindow,
                accentColor = Color(it.accentColorArgb.toInt())
            )
        },
        bestOutdoorWindow = bestOutdoorWindow,
        fetchedAtEpochMs = fetchedAtEpochMs,
        isLiveNetwork = isLiveNetwork,
        provider = resolvedProvider,
        activeModelCount = activeModelCount,
        activeModelsSummary = activeModelsSummary,
        ensembleSpreadTempC = ensembleSpreadTempC,
        webcamVerifiedSkyLabel = webcamVerifiedSkyLabel,
        webcamVerifiedCount = webcamVerifiedCount,
        forecastConfidencePercent = forecastConfidencePercent,
        modelSnapshots = modelSnapshots.map { m ->
            ModelConsensusSnapshot(
                id = m.id,
                name = m.name,
                shortTag = m.shortTag,
                resolutionLabel = m.resolutionLabel,
                currentTempC = m.currentTempC,
                todayHighC = m.todayHighC,
                todayLowC = m.todayLowC,
                rainProbNext6h = m.rainProbNext6h,
                windSpeedKmh = m.windSpeedKmh,
                weatherCode = m.weatherCode,
                weightPercent = m.weightPercent,
                isPrimary = m.isPrimary
            )
        },
        metarCalibration = metarCalibration?.let { mc ->
            MetarCalibrationSummary(
                icaoId = mc.icaoId,
                stationName = mc.stationName,
                stationCount = mc.stationCount,
                contributingIcaos = mc.contributingIcaos,
                distanceKm = mc.distanceKm,
                stationElevationM = mc.stationElevationM,
                observedTempC = mc.observedTempC,
                appliedTempDeltaC = mc.appliedTempDeltaC,
                pressureHpa = mc.pressureHpa,
                observedAgeMinutes = mc.observedAgeMinutes,
                cressmanWeightPercent = mc.cressmanWeightPercent
            )
        },
        minutely15Nowcast = minutely15Nowcast.map { pt ->
            Minutely15Point(
                timeLabel = pt.timeLabel,
                precipMmPerHour = pt.precipMmPerHour,
                snowfallCm = pt.snowfallCm,
                weatherCode = pt.weatherCode
            )
        }
    )
}
