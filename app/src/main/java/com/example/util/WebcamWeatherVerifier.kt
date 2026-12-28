package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.TownWebcam
import com.example.model.CityWeatherBundle
import com.example.network.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Optical sky/haze telemetry extracted from a single downsampled live webcam snapshot.
 */
data class WebcamOpticalMetrics(
    val meanSkyLuminance: Float,
    val blueSkyRatio: Float,
    val overcastGreyRatio: Float,
    val darkStormRatio: Float,
    val sceneContrastStdDev: Float,
    val sampledPixels: Int
)

enum class WebcamSkyCondition(
    val suggestedWmoCode: Int,
    val labelEn: String,
    val labelEl: String
) {
    CLEAR_SKY(0, "Clear Sky", "Αίθριος Ουρανός"),
    MOSTLY_SUNNY(1, "Mostly Sunny", "Ηλιοφάνεια"),
    PARTLY_CLOUDY(2, "Partly Cloudy", "Μερικώς Συννεφιασμένος"),
    OVERCAST(3, "Overcast", "Συννεφιά"),
    FOG_OR_HAZE(45, "Fog / Haze", "Ομίχλη / Θολούρα"),
    DARK_CLOUDS(3, "Heavy Clouds", "Πυκνή Συννεφιά")
}

data class WebcamSkyClassification(
    val condition: WebcamSkyCondition,
    val confidence: Float
)

data class WebcamVerificationResult(
    val verifiedCondition: WebcamSkyCondition,
    val refinedWmoCode: Int?,
    val confidence: Float,
    val camerasAnalyzed: Int,
    val verifiedAtEpochMs: Long = System.currentTimeMillis()
) {
    fun localizedLabel(isGreek: Boolean): String =
        if (isGreek) verifiedCondition.labelEl else verifiedCondition.labelEn
}

/**
 * Ultra-lightweight, zero-API-key, on-device optical sky verifier.
 *
 * Inspects 1–3 closest active, fresh, daytime outdoor webcam snapshots downloaded into tiny
 * ~9 KB (64×36) bitmaps that are recycled immediately after pixel sampling.
 *
 * Safety invariants:
 *  - Never overrides nighttime weather, temperature, wind, humidity, pressure, or precipitation.
 *  - Never overrides confirmed rain/snow/thunderstorm WMO codes (>= 51).
 *  - Rejects dark/night, blown-out glare, or stale (> 45 min) camera frames.
 *  - Only refines ambiguous daytime sky condition codes (0, 1, 2, 3, 45) at high confidence.
 */
object WebcamWeatherVerifier {

    private const val MAX_CAMERAS_TO_SAMPLE = 3
    private const val MAX_CAMERA_DISTANCE_KM = 45.0
    private const val MAX_CAMERA_AGE_MS = 45 * 60 * 1000L
    private const val TARGET_WIDTH = 64
    private const val TARGET_HEIGHT = 36
    private const val MIN_APPLY_CONFIDENCE = 0.58f
    private const val VERIFY_COOLDOWN_MS = 10 * 60 * 1000L

    private val AMBIGUOUS_DAY_SKY_CODES = setOf(0, 1, 2, 3, 45, 48)
    private val lastVerifiedByCity = java.util.concurrent.ConcurrentHashMap<Long, Long>()

    fun shouldVerifyNow(cityId: Long, nowMs: Long = System.currentTimeMillis(), force: Boolean = false): Boolean {
        if (force) return true
        val prev = lastVerifiedByCity[cityId] ?: 0L
        return (nowMs - prev) >= VERIFY_COOLDOWN_MS
    }

    fun selectCandidateCameras(
        cameras: List<TownWebcam>,
        maxCount: Int = MAX_CAMERAS_TO_SAMPLE,
        nowMs: Long = System.currentTimeMillis()
    ): List<TownWebcam> {
        return cameras
            .asSequence()
            .filter { cam ->
                cam.isActive &&
                    cam.distanceKm <= MAX_CAMERA_DISTANCE_KM &&
                    cam.previewImageUrl.startsWith("http") &&
                    (cam.lastUpdatedEpochMs == null || (nowMs - cam.lastUpdatedEpochMs) <= MAX_CAMERA_AGE_MS)
            }
            .sortedBy { it.distanceKm }
            .take(maxCount)
            .toList()
    }

    /**
     * Pure JVM-testable pixel analyzer working on ARGB integer arrays of dimensions [width] x [height].
     */
    fun analyzePixels(pixels: IntArray, width: Int, height: Int): WebcamOpticalMetrics? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null
        val skyEndRow = max(1, (height * 0.42f).toInt())

        var skyCount = 0
        var skyLumSum = 0.0
        var blueSkyCount = 0
        var overcastCount = 0
        var darkStormCount = 0

        var sceneLumSum = 0.0
        var sceneLumSqSum = 0.0
        var sceneCount = 0

        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val argb = pixels[rowOffset + x]
                val r = ((argb shr 16) and 0xFF) / 255f
                val g = ((argb shr 8) and 0xFF) / 255f
                val b = (argb and 0xFF) / 255f
                val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b

                if (y < skyEndRow) {
                    val maxC = max(r, max(g, b))
                    val minC = min(r, min(g, b))
                    val delta = maxC - minC
                    val sat = if (maxC <= 0.001f) 0f else delta / maxC
                    val hue = computeHueDegrees(r, g, b, maxC, delta)

                    skyLumSum += lum
                    skyCount++

                    // Clear blue sky (natural cerulean/azure hue band)
                    if (hue in 188f..248f && sat >= 0.18f && lum >= 0.26f && b > r + 0.06f) {
                        blueSkyCount++
                    } else if (sat <= 0.19f && lum in 0.48f..0.94f) {
                        // Neutral bright/grey cloud deck
                        overcastCount++
                    } else if (sat <= 0.24f && lum in 0.18f..0.44f) {
                        // Heavy dark daytime clouds
                        darkStormCount++
                    }
                } else {
                    sceneLumSum += lum
                    sceneLumSqSum += (lum * lum)
                    sceneCount++
                }
            }
        }

        if (skyCount == 0 || sceneCount == 0) return null
        val meanSceneLum = sceneLumSum / sceneCount
        val variance = (sceneLumSqSum / sceneCount) - (meanSceneLum * meanSceneLum)
        val stdDev = sqrt(max(0.0, variance)).toFloat()

        return WebcamOpticalMetrics(
            meanSkyLuminance = (skyLumSum / skyCount).toFloat(),
            blueSkyRatio = blueSkyCount.toFloat() / skyCount,
            overcastGreyRatio = overcastCount.toFloat() / skyCount,
            darkStormRatio = darkStormCount.toFloat() / skyCount,
            sceneContrastStdDev = stdDev,
            sampledPixels = skyCount + sceneCount
        )
    }

    /**
     * Classifies optical sky metrics into a daytime sky condition or returns null if frame
     * appears to be night, blown-out glare, or ambiguous indoor/obstructed scene.
     */
    fun classifySkyMetrics(metrics: WebcamOpticalMetrics): WebcamSkyClassification? {
        // Reject nighttime / very dark frames
        if (metrics.meanSkyLuminance < 0.16f) return null
        // Reject blown-out white glare or blank solid-color camera errors
        if (metrics.meanSkyLuminance > 0.96f && metrics.sceneContrastStdDev < 0.03f) return null
        if (metrics.sceneContrastStdDev < 0.02f) return null

        val cloudRatio = metrics.overcastGreyRatio + metrics.darkStormRatio

        // Dense low-contrast bright haze/fog across both sky & lower scene
        if (metrics.sceneContrastStdDev in 0.02f..0.095f &&
            metrics.overcastGreyRatio >= 0.58f &&
            metrics.blueSkyRatio <= 0.12f &&
            metrics.meanSkyLuminance >= 0.45f
        ) {
            val conf = (0.55f + (0.095f - metrics.sceneContrastStdDev) * 3.0f).coerceIn(0.55f, 0.85f)
            return WebcamSkyClassification(WebcamSkyCondition.FOG_OR_HAZE, conf)
        }

        // Dominant dark storm cloud deck during daytime
        if (metrics.darkStormRatio >= 0.52f && metrics.blueSkyRatio <= 0.10f) {
            val conf = (0.55f + (metrics.darkStormRatio - 0.52f) * 0.8f).coerceIn(0.55f, 0.90f)
            return WebcamSkyClassification(WebcamSkyCondition.DARK_CLOUDS, conf)
        }

        // Clear blue sky
        if (metrics.blueSkyRatio >= 0.58f && cloudRatio <= 0.28f) {
            val conf = (0.62f + (metrics.blueSkyRatio - 0.58f) * 0.8f).coerceIn(0.62f, 0.95f)
            return WebcamSkyClassification(WebcamSkyCondition.CLEAR_SKY, conf)
        }

        // Mostly sunny with light scattered clouds
        if (metrics.blueSkyRatio >= 0.36f && cloudRatio <= 0.48f) {
            val conf = (0.58f + (metrics.blueSkyRatio - 0.36f) * 0.6f).coerceIn(0.58f, 0.88f)
            return WebcamSkyClassification(WebcamSkyCondition.MOSTLY_SUNNY, conf)
        }

        // Overcast grey/white cloud deck
        if (metrics.overcastGreyRatio >= 0.62f && metrics.blueSkyRatio <= 0.14f) {
            val conf = (0.60f + (metrics.overcastGreyRatio - 0.62f) * 0.8f).coerceIn(0.60f, 0.92f)
            return WebcamSkyClassification(WebcamSkyCondition.OVERCAST, conf)
        }

        // Partly cloudy mix of blue sky and clouds
        if (metrics.blueSkyRatio >= 0.14f && cloudRatio >= 0.28f) {
            val conf = (0.55f + min(metrics.blueSkyRatio, cloudRatio) * 0.6f).coerceIn(0.55f, 0.82f)
            return WebcamSkyClassification(WebcamSkyCondition.PARTLY_CLOUDY, conf)
        }

        return null
    }

    /**
     * Combines multiple camera classifications via confidence-weighted majority vote
     * and decides whether to refine the weather bundle's current sky WMO code.
     */
    fun combineClassifications(
        classifications: List<WebcamSkyClassification>,
        currentWmoCode: Int,
        isDay: Boolean
    ): WebcamVerificationResult? {
        if (!isDay || classifications.isEmpty()) return null

        val scoreByCondition = mutableMapOf<WebcamSkyCondition, Float>()
        var totalScore = 0f
        for (item in classifications) {
            scoreByCondition[item.condition] = (scoreByCondition[item.condition] ?: 0f) + item.confidence
            totalScore += item.confidence
        }
        val winner = scoreByCondition.maxByOrNull { it.value } ?: return null
        val agreementFraction = if (totalScore > 0f) winner.value / totalScore else 0f
        val avgConfidence = winner.value / classifications.count { it.condition == winner.key }.coerceAtLeast(1)
        val combinedConfidence = (avgConfidence * (0.55f + 0.45f * agreementFraction)).coerceIn(0f, 1f)

        if (combinedConfidence < MIN_APPLY_CONFIDENCE) return null

        // Only refine ambiguous dry/cloudy/fog codes — never override rain, snow, or thunderstorms!
        val canRefineCode = currentWmoCode in AMBIGUOUS_DAY_SKY_CODES &&
            (classifications.size >= 2 || combinedConfidence >= 0.68f)
        val refinedCode = if (canRefineCode) winner.key.suggestedWmoCode else null

        return WebcamVerificationResult(
            verifiedCondition = winner.key,
            refinedWmoCode = refinedCode,
            confidence = combinedConfidence,
            camerasAnalyzed = classifications.size
        )
    }

    /**
     * Fetches tiny downsampled snapshots from the closest active outdoor webcams and runs
     * sky verification safely on IO dispatcher with a strict timeout and zero leaked bitmaps.
     */
    suspend fun verifyFromWebcams(
        cityId: Long,
        cameras: List<TownWebcam>,
        currentWmoCode: Int,
        isDay: Boolean,
        maxCameras: Int = MAX_CAMERAS_TO_SAMPLE,
        timeoutMs: Long = 3_800L,
        force: Boolean = false
    ): WebcamVerificationResult? = withContext(Dispatchers.IO) {
        if (!isDay || cameras.isEmpty()) return@withContext null
        if (!shouldVerifyNow(cityId, force = force)) return@withContext null
        val candidates = selectCandidateCameras(cameras, maxCount = maxCameras)
        if (candidates.isEmpty()) return@withContext null

        val classifications = withTimeoutOrNull(timeoutMs) {
            val results = mutableListOf<WebcamSkyClassification>()
            for (cam in candidates) {
                val cls = runCatching { downloadAndClassify(cam.previewImageUrl) }.getOrNull()
                if (cls != null) {
                    results.add(cls)
                }
            }
            results
        } ?: return@withContext null

        val verification = combineClassifications(
            classifications = classifications,
            currentWmoCode = currentWmoCode,
            isDay = isDay
        )
        if (verification != null) {
            lastVerifiedByCity[cityId] = System.currentTimeMillis()
        }
        verification
    }

    /**
     * Applies a verified optical sky check to a [CityWeatherBundle] without ever altering
     * measured temperature, wind, humidity, pressure, or precipitation values.
     */
    fun applyVerificationToBundle(
        bundle: CityWeatherBundle,
        verification: WebcamVerificationResult,
        isGreek: Boolean
    ): CityWeatherBundle {
        val nextCode = verification.refinedWmoCode ?: bundle.current.weatherCode
        val updatedCurrent = if (nextCode != bundle.current.weatherCode) {
            bundle.current.copy(weatherCode = nextCode)
        } else {
            bundle.current
        }
        return bundle.copy(
            current = updatedCurrent,
            webcamVerifiedSkyLabel = verification.localizedLabel(isGreek),
            webcamVerifiedCount = verification.camerasAnalyzed
        )
    }

    private fun downloadAndClassify(url: String): WebcamSkyClassification? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "ZephyrWeatherAndroid/1.5.3.1")
            .build()
        return NetworkModule.sharedOkHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val bytes = response.body?.bytes() ?: return@use null
            if (bytes.isEmpty() || bytes.size > 1_500_000) return@use null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sampleSize = 1
            while (bounds.outWidth > 0 && (bounds.outWidth / sampleSize) > TARGET_WIDTH * 2) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@use null
            val scaledBitmap = if (rawBitmap.width != TARGET_WIDTH || rawBitmap.height != TARGET_HEIGHT) {
                Bitmap.createScaledBitmap(rawBitmap, TARGET_WIDTH, TARGET_HEIGHT, false).also {
                    if (it !== rawBitmap) rawBitmap.recycle()
                }
            } else {
                rawBitmap
            }
            try {
                val pixels = IntArray(TARGET_WIDTH * TARGET_HEIGHT)
                scaledBitmap.getPixels(pixels, 0, TARGET_WIDTH, 0, 0, TARGET_WIDTH, TARGET_HEIGHT)
                val metrics = analyzePixels(pixels, TARGET_WIDTH, TARGET_HEIGHT) ?: return@use null
                classifySkyMetrics(metrics)
            } finally {
                scaledBitmap.recycle()
            }
        }
    }

    private fun computeHueDegrees(r: Float, g: Float, b: Float, maxC: Float, delta: Float): Float {
        if (delta <= 0.0001f) return 0f
        val hue = when (maxC) {
            r -> 60f * (((g - b) / delta) % 6f)
            g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        return if (hue < 0f) hue + 360f else hue
    }
}
