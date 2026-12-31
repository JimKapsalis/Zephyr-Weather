package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.CityWeatherBundle
import com.example.model.HourlyChartMode
import com.example.model.HourlyForecastItem
import com.example.model.RadarLayerMode
import com.example.model.SkyParticleEffect
import com.example.model.WeatherVisualSpec
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CoralWarmth
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.VioletStorm
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.example.R
import com.example.util.rememberTownSatelliteImageBitmap

private val UNSCALED_SKY_BITMAP_CACHE = android.util.LruCache<Int, ImageBitmap>(4)

fun clearSkyBitmapCache() {
    UNSCALED_SKY_BITMAP_CACHE.evictAll()
}

@Composable
private fun rememberUnscaledSkyBitmap(resId: Int): ImageBitmap? {
    val appResources = LocalContext.current.applicationContext.resources
    val initial = remember(resId) { UNSCALED_SKY_BITMAP_CACHE.get(resId) }
    val loaded by androidx.compose.runtime.produceState(initialValue = initial, key1 = resId) {
        if (value == null) {
            val decoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                UNSCALED_SKY_BITMAP_CACHE.get(resId) ?: runCatching {
                    val boundsOpts = BitmapFactory.Options().apply {
                        inJustDecodeBounds = true
                        inScaled = false
                    }
                    BitmapFactory.decodeResource(appResources, resId, boundsOpts)
                    var sample = 1
                    val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
                    while (maxDim / (sample * 2) >= 1080) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply {
                        inScaled = false
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    BitmapFactory.decodeResource(appResources, resId, opts)?.asImageBitmap()
                }.getOrNull()?.also { bmp ->
                    UNSCALED_SKY_BITMAP_CACHE.put(resId, bmp)
                }
            }
            value = decoded
        }
    }
    return loaded
}

/**
 * Shared scroll-pause state (`true` while the active tab's LazyColumn is dragging or flinging).
 * Held as a [State] inside a static CompositionLocal so flipping scroll state triggers ZERO
 * recompositions anywhere in the tree; animation drivers observe it via `snapshotFlow`.
 */
val LocalWeatherAnimationsPaused = androidx.compose.runtime.staticCompositionLocalOf<State<Boolean>> {
    mutableStateOf(false)
}

/**
 * Immutable pre-computed particle descriptor so zero allocations occur during Canvas draw frames.
 */
data class WeatherParticleSpec(
    val id: Int,
    val baseX: Float,
    val baseY: Float,
    val speed: Float,
    val radiusFactor: Float,
    val baseAlpha: Float,
    val driftAmplitude: Float,
    val phaseOffset: Float,
    val layerIndex: Int
)

/**
 * Deterministically builds a list of particles tailored to the active [SkyParticleEffect].
 */
fun buildParticlesForEffect(
    effect: SkyParticleEffect,
    isCompactOverlay: Boolean
): List<WeatherParticleSpec> {
    val count = when (effect) {
        SkyParticleEffect.RAIN -> if (isCompactOverlay) 16 else 28
        SkyParticleEffect.THUNDER -> if (isCompactOverlay) 18 else 32
        SkyParticleEffect.SNOW -> if (isCompactOverlay) 16 else 26
        SkyParticleEffect.SNOW_STORM -> if (isCompactOverlay) 22 else 36
        SkyParticleEffect.CLOUDS -> if (isCompactOverlay) 6 else 10
        SkyParticleEffect.FOG -> if (isCompactOverlay) 8 else 14
        SkyParticleEffect.STARFIELD -> if (isCompactOverlay) 16 else 32
        SkyParticleEffect.SUNRISE_DAWN -> if (isCompactOverlay) 10 else 16
        SkyParticleEffect.SUNSET_DUSK -> if (isCompactOverlay) 10 else 18
        SkyParticleEffect.SUN_RAYS -> if (isCompactOverlay) 10 else 16
    }

    return List(count) { i ->
        val seed1 = ((i * 73 + 19) % 100) / 100f
        val seed2 = ((i * 41 + 11) % 100) / 100f
        val seed3 = ((i * 59 + 29) % 100) / 100f
        val layer = i % 3 // 0 = background, 1 = midground, 2 = foreground

        when (effect) {
            SkyParticleEffect.RAIN, SkyParticleEffect.THUNDER -> WeatherParticleSpec(
                id = i,
                baseX = seed1,
                baseY = seed2,
                speed = 2.0f + layer * 1.0f,
                radiusFactor = 1.05f + layer * 0.45f,
                baseAlpha = 0.42f + layer * 0.22f,
                driftAmplitude = 0.08f + layer * 0.025f,
                phaseOffset = seed3,
                layerIndex = layer
            )

            SkyParticleEffect.SNOW -> WeatherParticleSpec(
                id = i,
                baseX = seed1,
                baseY = seed2,
                speed = 1.0f + (i % 2),
                radiusFactor = 2.2f + layer * 1.35f,
                baseAlpha = 0.45f + layer * 0.20f,
                driftAmplitude = 16f + layer * 8f,
                phaseOffset = seed3 * (2f * PI.toFloat()),
                layerIndex = layer
            )

            SkyParticleEffect.SNOW_STORM -> WeatherParticleSpec(
                id = i,
                baseX = seed1,
                baseY = seed2,
                speed = 2.0f + layer * 1.0f,
                radiusFactor = 2.0f + layer * 1.4f,
                baseAlpha = 0.50f + layer * 0.22f,
                driftAmplitude = 0.18f + layer * 0.06f,
                phaseOffset = seed3 * (2f * PI.toFloat()),
                layerIndex = layer
            )

            SkyParticleEffect.CLOUDS -> WeatherParticleSpec(
                id = i,
                baseX = (i.toFloat() / count.coerceAtLeast(1)),
                baseY = 0.08f + (i % 5) * 0.10f,
                speed = if (i % 2 == 0) 1.0f else 2.0f,
                radiusFactor = 0.11f + (i % 3) * 0.035f,
                baseAlpha = 0.21f,
                driftAmplitude = 6f + (i % 3) * 4f,
                phaseOffset = seed3 * (2f * PI.toFloat()),
                layerIndex = layer
            )

            SkyParticleEffect.FOG -> WeatherParticleSpec(
                id = i,
                baseX = seed1,
                baseY = 0.12f + (i.toFloat() / count.coerceAtLeast(1)) * 0.78f,
                speed = 1.0f + (i % 2),
                radiusFactor = 0.16f + (i % 3) * 0.05f,
                baseAlpha = 0.12f + (i % 3) * 0.04f,
                driftAmplitude = 8f + (i % 3) * 5f,
                phaseOffset = seed3 * (2f * PI.toFloat()),
                layerIndex = layer
            )

            SkyParticleEffect.STARFIELD -> WeatherParticleSpec(
                id = i,
                baseX = seed1,
                baseY = seed2 * 0.76f,
                speed = 1.0f + (i % 3),
                radiusFactor = when {
                    i % 7 == 0 -> 3.2f
                    i % 3 == 0 -> 2.3f
                    else -> 1.5f
                },
                baseAlpha = 0.38f + (i % 4) * 0.14f,
                driftAmplitude = 0.32f,
                phaseOffset = seed3 * (2f * PI.toFloat()),
                layerIndex = layer
            )

            SkyParticleEffect.SUNRISE_DAWN -> WeatherParticleSpec(
                id = i,
                baseX = seed1,
                baseY = 0.14f + seed2 * 0.62f,
                speed = 1.0f,
                radiusFactor = 1.8f + (i % 3) * 0.8f,
                baseAlpha = 0.22f + (i % 3) * 0.10f,
                driftAmplitude = 8f + (i % 3) * 5f,
                phaseOffset = seed3 * (2f * PI.toFloat()),
                layerIndex = layer
            )

            SkyParticleEffect.SUNSET_DUSK -> WeatherParticleSpec(
                id = i,
                baseX = seed1,
                baseY = 0.06f + seed2 * 0.55f,
                speed = 1.0f,
                radiusFactor = if (i < 5) 0.13f + (i % 3) * 0.03f else 2.2f,
                baseAlpha = if (i < 5) 0.14f else 0.50f,
                driftAmplitude = 0.25f,
                phaseOffset = seed3 * (2f * PI.toFloat()),
                layerIndex = layer
            )

            SkyParticleEffect.SUN_RAYS -> WeatherParticleSpec(
                id = i,
                baseX = seed1,
                baseY = seed2 * 0.80f,
                speed = 1.0f,
                radiusFactor = 2.2f + (i % 3) * 1.4f,
                baseAlpha = 0.16f + (i % 3) * 0.08f,
                driftAmplitude = 10f + (i % 3) * 6f,
                phaseOffset = seed3 * (2f * PI.toFloat()),
                layerIndex = layer
            )
        }
    }
}

/**
 * Jetpack Compose Weather Particle System that renders subtle, condition-aware animations
 * (falling raindrops with splash ripples, drifting volumetric clouds, gently fluttering snowflakes,
 * twinkling night stars, sunset dusk clouds, and sunlit floating motes).
 *
 * State reads of [cyclePhaseState] happen strictly inside the [Canvas] DrawScope so zero
 * Composable recompositions are triggered during animation frames.
 */
@Composable
fun rememberIsAppResumed(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    return isResumed
}

/**
 * Smoothly advances an [Animatable] continuously from its current phase to `1f` and wraps seamlessly
 * back to `0f` without freezing after N cycles or jumping back to `0f` when resuming from a scroll pause.
 */
private suspend fun Animatable<Float, AnimationVector1D>.runContinuousLinearCycle(
    cycleDurationMs: Int
) {
    val startPhase = value.coerceIn(0f, 1f)
    val remaining = (1f - startPhase).coerceIn(0f, 1f)
    if (remaining > 0.002f) {
        val firstDuration = (remaining * cycleDurationMs).toInt().coerceAtLeast(16)
        animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = firstDuration, easing = LinearEasing)
        )
    }
    while (currentCoroutineContext().isActive) {
        snapTo(0f)
        animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = cycleDurationMs, easing = LinearEasing)
        )
    }
}

private const val SCROLL_RESUME_HYSTERESIS_MS = 280L
private const val BACKGROUND_PARTICLE_FRAME_STEP_NS = 16_000_000L // ~60fps silky-smooth sky particles
private const val ICON_ANIMATION_FRAME_STEP_NS = 28_000_000L // ~36fps smooth shared clock (cuts 120Hz GPU/CPU wakeups by ~70%)

/**
 * Maps live wind speed (km/h) to a smooth cloud-drift speed multiplier so calm air
 * yields a slow gentle drift while strong breezes and gales visibly sweep clouds faster.
 */
internal fun resolveCloudDriftSpeedMultiplier(windSpeedKmh: Double?): Float {
    val safeWind = (windSpeedKmh ?: 10.0).takeIf { it.isFinite() } ?: 10.0
    return (0.45 + safeWind.coerceIn(0.0, 80.0) * 0.039375).toFloat().coerceIn(0.45f, 3.60f)
}

@Composable
fun WeatherParticleSystem(
    visualSpec: WeatherVisualSpec,
    isCompactOverlay: Boolean = false,
    cloudCoverPercent: Int? = null,
    windSpeedKmh: Double? = null,
    modifier: Modifier = Modifier
) {
    val particles = remember(visualSpec.particleEffect, isCompactOverlay) {
        buildParticlesForEffect(visualSpec.particleEffect, isCompactOverlay)
    }

    val isResumed = rememberIsAppResumed()
    val pausedState = LocalWeatherAnimationsPaused.current
    val latestWindSpeedKmh = androidx.compose.runtime.rememberUpdatedState(windSpeedKmh)
    val cyclePhaseState = remember { mutableStateOf(0f) }
    val cloudPhaseState = remember { mutableStateOf(0f) }
    LaunchedEffect(visualSpec.particleEffect, isCompactOverlay, isResumed, pausedState) {
        if (!isResumed) return@LaunchedEffect
        val cycleDurationMs = when (visualSpec.particleEffect) {
            SkyParticleEffect.RAIN, SkyParticleEffect.THUNDER -> if (isCompactOverlay) 3600L else 2800L
            SkyParticleEffect.SNOW -> if (isCompactOverlay) 6800L else 5800L
            SkyParticleEffect.SNOW_STORM -> if (isCompactOverlay) 4800L else 3800L
            SkyParticleEffect.FOG, SkyParticleEffect.CLOUDS -> if (isCompactOverlay) 12000L else 11000L
            else -> if (isCompactOverlay) 9500L else 8500L
        }
        val cycleDurationNs = cycleDurationMs * 1_000_000.0
        val cloudBaseDurationNs = (if (isCompactOverlay) 12000L else 11000L) * 1_000_000.0
        var wasPaused = false
        snapshotFlow { pausedState.value }.collectLatest { isPaused ->
            if (isPaused) {
                wasPaused = true
                return@collectLatest
            }
            if (wasPaused) {
                // Keep GPU 100% free across consecutive scroll swipes before waking sky particles
                kotlinx.coroutines.delay(SCROLL_RESUME_HYSTERESIS_MS)
                wasPaused = false
            }
            var lastTickNs = 0L
            var accumPhase = cyclePhaseState.value.toDouble()
            var accumCloudPhase = cloudPhaseState.value.toDouble()
            while (currentCoroutineContext().isActive) {
                androidx.compose.runtime.withFrameNanos { frameNs ->
                    if (lastTickNs == 0L) {
                        lastTickNs = frameNs
                    } else {
                        val deltaNs = frameNs - lastTickNs
                        if (deltaNs >= BACKGROUND_PARTICLE_FRAME_STEP_NS) {
                            val windMultiplier = resolveCloudDriftSpeedMultiplier(latestWindSpeedKmh.value)
                            accumPhase = (accumPhase + deltaNs / cycleDurationNs) % 1.0
                            accumCloudPhase = (accumCloudPhase + (deltaNs / cloudBaseDurationNs) * windMultiplier) % 1.0
                            cyclePhaseState.value = accumPhase.toFloat()
                            cloudPhaseState.value = accumCloudPhase.toFloat()
                            lastTickNs = frameNs
                        }
                    }
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag(if (isCompactOverlay) "hero_weather_particle_system" else "sky_weather_particle_system")
    ) {
        val w = size.width
        val h = size.height
        val phase = cyclePhaseState.value
        val cloudPhase = cloudPhaseState.value
        val twoPi = (2.0 * PI).toFloat()

        when (visualSpec.particleEffect) {
            SkyParticleEffect.RAIN, SkyParticleEffect.THUNDER -> {
                val isThunder = visualSpec.particleEffect == SkyParticleEffect.THUNDER
                val isNightRain = visualSpec.isNight
                val flashWindow = (phase * 2f) % 1f
                val lightningIntensity = if (isThunder) {
                    when {
                        flashWindow in 0.10f..0.135f -> 0.28f
                        flashWindow in 0.155f..0.185f -> 0.16f
                        flashWindow in 0.62f..0.648f -> 0.22f
                        else -> 0f
                    }
                } else {
                    0f
                }

                // Distant moody storm-cloud banks rolling along top edge at live wind speed
                val stormCloudColor = if (isNightRain) Color(0xFF0F172A) else Color(0xFF334155)
                val stormCrest = if (lightningIntensity > 0f) Color(0xFFE0F2FE).copy(alpha = 0.26f) else Color(0xFF94A3B8).copy(alpha = 0.11f)
                val cDrift = ((cloudPhase * w * 1.4f) % (w * 1.4f)) - w * 0.2f
                drawRealisticVolumetricCloud(
                    centerX = cDrift,
                    centerY = h * 0.05f,
                    baseRadius = w * 0.18f,
                    crestColor = stormCrest,
                    bodyColor = stormCloudColor.copy(alpha = 0.18f),
                    shadowColor = Color(0xFF020617).copy(alpha = 0.24f),
                    rimLightColor = stormCrest
                )
                drawRealisticVolumetricCloud(
                    centerX = ((cDrift + w * 0.72f) % (w * 1.4f)) - w * 0.2f,
                    centerY = h * 0.08f,
                    baseRadius = w * 0.15f,
                    crestColor = stormCrest,
                    bodyColor = stormCloudColor.copy(alpha = 0.15f),
                    shadowColor = Color(0xFF020617).copy(alpha = 0.20f),
                    rimLightColor = stormCrest
                )

                // Authentic full-sky sheet-lightning atmospheric illumination + forked bolt during thunderstorms
                if (lightningIntensity > 0f) {
                    drawRect(
                        color = Color(0xFFE0F2FE).copy(alpha = lightningIntensity * 0.85f)
                    )
                    val boltSeed = if (flashWindow > 0.5f) 1 else 0
                    val boltOrigin = Offset(
                        x = w * (if (boltSeed == 0) 0.74f else 0.28f),
                        y = h * 0.04f
                    )
                    drawForkedLightningBolt(
                        origin = boltOrigin,
                        length = h * (if (boltSeed == 0) 0.36f else 0.30f),
                        alpha = (lightningIntensity * 3.4f).coerceIn(0f, 0.96f),
                        flipX = boltSeed == 1
                    )
                }

                // Multi-layer wind-slanted rain streaks with depth parallax & glowing catchlight tips
                val maxDropY = if (isCompactOverlay) h * 0.96f else h * 0.94f
                val dropColor = if (isNightRain) Color(0xFFBAE6FD) else Color(0xFFE0F2FE)
                for (idx in particles.indices) {
                    val p = particles[idx]
                    val progress = (p.baseY + phase * p.speed + p.phaseOffset) % 1f
                    val dropY = progress * maxDropY
                    val windShift = progress * w * p.driftAmplitude
                    val dropX = ((p.baseX * w - windShift) + w) % w
                    val streakLen = (if (isCompactOverlay) 24f else 54f) * p.radiusFactor
                    val slantX = streakLen * 0.20f
                    val startPt = Offset(dropX, dropY)
                    val endPt = Offset(dropX - slantX, dropY + streakLen)

                    val depthAlpha = (p.baseAlpha * (0.44f + p.layerIndex * 0.16f)).coerceIn(0.18f, 0.68f)
                    drawLine(
                        color = dropColor.copy(alpha = depthAlpha),
                        start = startPt,
                        end = endPt,
                        strokeWidth = 0.95f + p.layerIndex * 0.48f,
                        cap = StrokeCap.Round
                    )

                    if (p.layerIndex >= 1) {
                        val tipStart = Offset(dropX - slantX * 0.58f, dropY + streakLen * 0.58f)
                        drawLine(
                            color = Color.White.copy(alpha = (depthAlpha * 1.25f).coerceAtMost(0.82f)),
                            start = tipStart,
                            end = endPt,
                            strokeWidth = 0.90f + p.layerIndex * 0.34f,
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Expanding concentric rain splash ripples along the lower atmospheric horizon
                val rippleCount = if (isCompactOverlay) 3 else 6
                for (r in 0 until rippleCount) {
                    val rp = (phase * 3.0f + r * (1f / rippleCount)) % 1f
                    val rx = w * (((r * 37 + 11) % 90 + 5) / 100f)
                    val ry = h * (if (isCompactOverlay) 0.93f else (0.86f + (r % 3) * 0.035f))
                    val radW = (8f + rp * (if (isCompactOverlay) 22f else 36f))
                    val radH = radW * 0.28f
                    val rAlpha = (1f - rp) * 0.32f
                    drawOval(
                        color = dropColor.copy(alpha = rAlpha),
                        topLeft = Offset(rx - radW, ry - radH),
                        size = Size(radW * 2f, radH * 2f),
                        style = Stroke(width = 1.25f)
                    )
                }
            }

            SkyParticleEffect.CLOUDS -> {
                val isNightClouds = visualSpec.isNight
                val isOvercast = visualSpec.code == 3 || (visualSpec.code == 2 && (cloudCoverPercent ?: 0) >= 80)
                val shimmerPulse = 0.86f + 0.14f * sin(phase * twoPi)
                if (!isOvercast) {
                    if (isNightClouds) {
                        // Subtle dark-night moon glow + delicate stars peeking between dark drifting clouds
                        drawCircle(
                            color = Color(0xFF93C5FD).copy(alpha = 0.055f * shimmerPulse),
                            center = Offset(w * 0.78f, h * 0.13f),
                            radius = w * 0.26f
                        )
                        for (s in 0 until 18) {
                            val sx = ((s * 67 + 17) % 100) / 100f * w
                            val sy = ((s * 37 + 9) % 100) / 100f * (h * 0.42f)
                            val twinkle = 0.28f + 0.72f * abs(sin(phase * twoPi * (1 + (s % 2)) + s * 0.9f))
                            if (s % 5 == 0) {
                                drawFourPointStarSparkle(
                                    center = Offset(sx, sy),
                                    radius = 5.0f + twinkle * 2.2f,
                                    color = Color(0xFFE2E8F0).copy(alpha = 0.22f + 0.42f * twinkle)
                                )
                            } else {
                                drawCircle(
                                    color = Color(0xFFF1F5F9).copy(alpha = 0.14f + 0.34f * twinkle),
                                    radius = 1.35f,
                                    center = Offset(sx, sy)
                                )
                            }
                        }
                    } else {
                        val driftX = w * (0.76f + 0.05f * sin(phase * twoPi))
                        val driftY = h * 0.12f
                        drawCircle(
                            color = Color(0xFFFFFBEB).copy(alpha = 0.12f * shimmerPulse),
                            center = Offset(driftX, driftY),
                            radius = w * 0.30f
                        )
                        drawCircle(
                            color = Color(0xFFFEF9C3).copy(alpha = 0.10f * shimmerPulse),
                            center = Offset(driftX, driftY),
                            radius = w * 0.16f
                        )
                    }
                } else if (isNightClouds) {
                    // Very subtle dim midnight haze behind dark overcast clouds
                    drawCircle(
                        color = Color(0xFF475569).copy(alpha = 0.035f * shimmerPulse),
                        center = Offset(w * 0.62f, h * 0.18f),
                        radius = w * 0.38f
                    )
                }

                // Multi-layer parallax volumetric cumulus & alto cloud banks
                val cloudCount = when {
                    isOvercast && isNightClouds && isCompactOverlay -> 2
                    isOvercast && isNightClouds -> 4
                    isOvercast && isCompactOverlay -> 3
                    isOvercast -> 6
                    isCompactOverlay -> 2
                    else -> 4
                }
                val bodyTone = when {
                    isNightClouds && isOvercast -> Color(0xFF0F172A)
                    isNightClouds -> Color(0xFF1E293B)
                    isOvercast -> Color(0xFFCBD5E1)
                    else -> Color(0xFFE2E8F0)
                }
                val shadowTone = when {
                    isNightClouds -> Color(0xFF020617)
                    isOvercast -> Color(0xFF64748B)
                    else -> Color(0xFF94A3B8)
                }
                val crestTone = when {
                    isNightClouds && isOvercast -> Color(0xFF334155)
                    isNightClouds -> Color(0xFF475569)
                    isOvercast -> Color(0xFFF1F5F9)
                    else -> Color(0xFFFFFFFF)
                }
                val rimTone = when {
                    isNightClouds && isOvercast -> Color(0xFF475569)
                    isNightClouds -> Color(0xFF64748B)
                    isOvercast -> Color(0xFFFFFFFF)
                    else -> Color(0xFFFEF9C3)
                }
                val spacingY = when {
                    isOvercast && isNightClouds && isCompactOverlay -> 0.18f
                    isOvercast && isNightClouds -> 0.115f
                    isOvercast && isCompactOverlay -> 0.16f
                    isOvercast -> 0.085f
                    isCompactOverlay -> 0.18f
                    else -> 0.095f
                }
                for (c in 0 until cloudCount) {
                    val layerSpeed = if (c % 2 == 0) 1f else 2f
                    val progress = ((c * (1f / cloudCount.coerceAtLeast(1))) + cloudPhase * layerSpeed) % 1f
                    val cx = -w * 0.30f + progress * (w * 1.60f)
                    val cy = h * ((if (isOvercast) 0.06f else 0.09f) + c * spacingY) +
                        sin(cloudPhase * twoPi + c * 1.4f) * (h * 0.012f)
                    val rScale = when {
                        isOvercast && c % 2 == 0 -> 0.18f
                        isOvercast -> 0.135f
                        c % 2 == 0 -> 0.15f
                        else -> 0.11f
                    }
                    val alphaMul = when {
                        isNightClouds && isOvercast -> if (c % 2 == 0) 0.20f else 0.14f
                        isNightClouds -> if (c % 2 == 0) 0.16f else 0.11f
                        isOvercast -> if (c % 2 == 0) 0.29f else 0.21f
                        else -> if (c % 2 == 0) 0.25f else 0.17f
                    }
                    drawRealisticVolumetricCloud(
                        centerX = cx,
                        centerY = cy,
                        baseRadius = w * rScale,
                        crestColor = crestTone.copy(alpha = alphaMul),
                        bodyColor = bodyTone.copy(alpha = alphaMul * 0.90f),
                        shadowColor = shadowTone.copy(alpha = alphaMul * 0.85f),
                        rimLightColor = rimTone.copy(alpha = alphaMul * 0.72f)
                    )
                }
            }

            SkyParticleEffect.FOG -> {
                // Organic undulating multi-layer volumetric mist banks breathing slowly in opposite directions
                val mistLayers = if (isCompactOverlay) 3 else 5
                for (m in 0 until mistLayers) {
                    val dir = if (m % 2 == 0) 1f else -1f
                    val swayX = dir * sin(cloudPhase * twoPi + m * 1.15f) * (w * 0.16f)
                    val breatheY = cos(cloudPhase * twoPi + m * 0.85f) * (h * 0.018f)
                    val cx = w * (0.18f + (m * 0.19f) % 0.72f) + swayX
                    val cy = h * (0.16f + m * (if (isCompactOverlay) 0.24f else 0.14f)) + breatheY
                    val mistAlpha = if (m % 2 == 0) 0.125f else 0.095f
                    drawRealisticVolumetricCloud(
                        centerX = cx,
                        centerY = cy,
                        baseRadius = w * (0.20f + (m % 3) * 0.045f),
                        crestColor = Color(0xFFF1F5F9).copy(alpha = mistAlpha),
                        bodyColor = Color(0xFFCBD5E1).copy(alpha = mistAlpha * 0.85f),
                        shadowColor = Color(0xFF94A3B8).copy(alpha = mistAlpha * 0.50f),
                        rimLightColor = Color(0xFFFFFFFF).copy(alpha = mistAlpha * 0.90f)
                    )
                }
            }

            SkyParticleEffect.SNOW -> {
                // Soft bokeh depth flakes + rotating 6-point crystalline snowflakes
                val maxSnowY = if (isCompactOverlay) h * 0.96f else h * 0.93f
                for (idx in particles.indices) {
                    val p = particles[idx]
                    val progress = (p.baseY + phase * p.speed + p.phaseOffset / twoPi) % 1f
                    val snowY = progress * maxSnowY
                    val swayX = sin(progress * twoPi + p.phaseOffset) * p.driftAmplitude * 1.25f
                    val snowX = ((p.baseX * w + swayX) + w) % w
                    val centerPt = Offset(snowX, snowY)

                    if (p.layerIndex >= 1 && idx % 3 == 0) {
                        val rotRad = phase * twoPi * (if (idx % 2 == 0) 1f else -1f) + p.phaseOffset
                        drawSixPointCrystalSnowflake(
                            center = centerPt,
                            radius = (p.radiusFactor * 2.15f).coerceIn(4.5f, 11.5f),
                            rotationRad = rotRad,
                            color = Color.White.copy(alpha = (p.baseAlpha * 0.92f).coerceAtMost(0.88f))
                        )
                    } else {
                        drawCircle(
                            color = Color(0xFFE0F2FE).copy(alpha = p.baseAlpha * 0.30f),
                            radius = p.radiusFactor * 1.55f,
                            center = centerPt
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = (p.baseAlpha * 0.90f).coerceAtMost(0.86f)),
                            radius = p.radiusFactor * 0.84f,
                            center = centerPt
                        )
                    }
                }
            }

            SkyParticleEffect.SNOW_STORM -> {
                // Sweeping diagonal wind-gust vapor streaks + spinning crystalline blizzard flakes
                val gustCount = if (isCompactOverlay) 2 else 4
                for (g in 0 until gustCount) {
                    val gp = (phase * 2.2f + g * (1f / gustCount)) % 1f
                    val gx = w * (1.15f - gp * 1.55f)
                    val gy = h * (0.14f + g * (if (isCompactOverlay) 0.28f else 0.19f)) +
                        sin(phase * twoPi + g * 1.7f) * (h * 0.025f)
                    val gLen = w * (0.24f + (g % 2) * 0.10f)
                    val gAlpha = sin(gp * PI.toFloat()).coerceIn(0f, 1f) * 0.14f
                    drawLine(
                        color = Color(0xFFE0F2FE).copy(alpha = gAlpha),
                        start = Offset(gx + gLen, gy - gLen * 0.16f),
                        end = Offset(gx, gy),
                        strokeWidth = h * 0.016f,
                        cap = StrokeCap.Round
                    )
                }

                val maxSnowY = if (isCompactOverlay) h * 0.96f else h * 0.94f
                for (idx in particles.indices) {
                    val p = particles[idx]
                    val progress = (p.baseY + phase * p.speed + p.phaseOffset / twoPi) % 1f
                    val snowY = progress * maxSnowY
                    val windDrift = progress * w * p.driftAmplitude * 1.15f
                    val gustSway = sin(progress * twoPi + p.phaseOffset) * 14f
                    val snowX = ((p.baseX * w - windDrift + gustSway) + w * 2f) % w
                    val centerPt = Offset(snowX, snowY)

                    drawLine(
                        color = Color(0xFFE0F2FE).copy(alpha = p.baseAlpha * 0.44f),
                        start = Offset(snowX + p.radiusFactor * 2.4f, snowY - p.radiusFactor * 2.5f),
                        end = centerPt,
                        strokeWidth = p.radiusFactor * 0.65f,
                        cap = StrokeCap.Round
                    )
                    if (p.layerIndex >= 1 && idx % 3 == 0) {
                        drawSixPointCrystalSnowflake(
                            center = centerPt,
                            radius = (p.radiusFactor * 2.0f).coerceIn(4.2f, 10.5f),
                            rotationRad = phase * twoPi * 2f + p.phaseOffset,
                            color = Color.White.copy(alpha = (p.baseAlpha * 0.94f).coerceAtMost(0.92f))
                        )
                    } else {
                        drawCircle(
                            color = Color.White.copy(alpha = (p.baseAlpha * 0.92f).coerceAtMost(0.90f)),
                            radius = p.radiusFactor * 0.92f,
                            center = centerPt
                        )
                    }
                }
            }

            SkyParticleEffect.STARFIELD -> {
                // Soft luminous diagonal Milky Way / celestial aurora drift veil
                val veilPulse = 0.80f + 0.20f * sin(phase * twoPi)
                val veilDrift = sin(phase * twoPi) * (w * 0.05f)
                drawLine(
                    color = Color(0xFF38BDF8).copy(alpha = 0.055f * veilPulse),
                    start = Offset(w * 0.08f + veilDrift, h * 0.34f),
                    end = Offset(w * 0.92f + veilDrift, h * 0.06f),
                    strokeWidth = h * 0.14f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF818CF8).copy(alpha = 0.042f * veilPulse),
                    start = Offset(w * 0.18f - veilDrift * 0.6f, h * 0.28f),
                    end = Offset(w * 0.88f - veilDrift * 0.6f, h * 0.11f),
                    strokeWidth = h * 0.09f,
                    cap = StrokeCap.Round
                )

                // Colored 4-point cross-diffraction hero stars + delicate pinpoint starfield
                for (idx in particles.indices) {
                    val p = particles[idx]
                    val twinkle = 0.42f + 0.58f * sin(phase * twoPi * p.speed + p.phaseOffset)
                    val alpha = (p.baseAlpha * (0.34f + 0.66f * twinkle)).coerceIn(0.10f, 0.90f)
                    val starColor = when (p.id % 6) {
                        0 -> Color(0xFFFEF08A)
                        3 -> Color(0xFFBAE6FD)
                        5 -> Color(0xFFFDE68A)
                        else -> Color(0xFFF8FAFC)
                    }
                    val centerPt = Offset(p.baseX * w, p.baseY * h * 0.68f)
                    if (p.id % 5 == 0) {
                        drawFourPointStarSparkle(
                            center = centerPt,
                            radius = (p.radiusFactor * 2.1f) * (0.75f + 0.35f * twinkle),
                            color = starColor.copy(alpha = alpha)
                        )
                    } else {
                        drawCircle(
                            color = starColor.copy(alpha = alpha * 0.28f),
                            radius = p.radiusFactor * 1.45f,
                            center = centerPt
                        )
                        drawCircle(
                            color = starColor.copy(alpha = alpha),
                            radius = p.radiusFactor * 0.58f,
                            center = centerPt
                        )
                    }
                }

                // Dual staggered glowing meteors with tapered dual-layer tails
                if (!isCompactOverlay) {
                    val m1Active = phase in 0.18f..0.26f
                    val m2Active = phase in 0.70f..0.78f
                    if (m1Active || m2Active) {
                        val t = if (m1Active) (phase - 0.18f) / 0.08f else (phase - 0.70f) / 0.08f
                        val startX = if (m1Active) 0.18f else 0.78f
                        val dirX = if (m1Active) 1f else -1f
                        val headX = w * (startX + dirX * t * 0.38f)
                        val headY = h * ((if (m1Active) 0.08f else 0.11f) + t * 0.13f)
                        val tailLenX = w * 0.12f * (1f - t * 0.25f) * dirX
                        val tailLenY = h * 0.042f * (1f - t * 0.25f)
                        val mAlpha = sin(t * PI.toFloat()).coerceIn(0f, 1f)
                        drawLine(
                            color = Color(0xFF7DD3FC).copy(alpha = mAlpha * 0.42f),
                            start = Offset(headX - tailLenX, headY - tailLenY),
                            end = Offset(headX, headY),
                            strokeWidth = 3.6f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color.White.copy(alpha = mAlpha * 0.88f),
                            start = Offset(headX - tailLenX * 0.55f, headY - tailLenY * 0.55f),
                            end = Offset(headX, headY),
                            strokeWidth = 1.6f,
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = mAlpha * 0.95f),
                            radius = 2.6f,
                            center = Offset(headX, headY)
                        )
                    }
                }
            }

            SkyParticleEffect.SUNRISE_DAWN -> {
                val dawnPulse = 0.88f + 0.12f * sin(phase * twoPi)
                val horizonFocal = Offset(w * 0.66f, h * 0.44f)
                // Layered dawn bloom rings
                drawCircle(
                    color = Color(0xFFF472B6).copy(alpha = 0.065f * dawnPulse),
                    center = horizonFocal,
                    radius = w * 0.42f * dawnPulse
                )
                drawCircle(
                    color = Color(0xFFFDE68A).copy(alpha = 0.11f * dawnPulse),
                    center = horizonFocal,
                    radius = w * 0.24f
                )
                // Fanning soft crepuscular dawn rays ascending across the sky
                for (ray in 0 until 5) {
                    val angle = (-2.65f + ray * 0.28f + 0.05f * sin(phase * twoPi + ray)).toDouble()
                    val rAlpha = (0.045f + 0.032f * abs(sin(phase * twoPi + ray * 0.8f))) * dawnPulse
                    drawTaperedSunRay(
                        origin = horizonFocal,
                        angleRad = angle,
                        length = w * (0.58f + (ray % 2) * 0.18f),
                        baseWidth = w * 0.022f,
                        color = Color(0xFFFEF3C7).copy(alpha = rAlpha)
                    )
                }
                // Drifting backlit morning coral cloud wisp moving at live wind speed
                val wDrift = -w * 0.18f + cloudPhase * (w * 1.36f)
                drawRealisticVolumetricCloud(
                    centerX = wDrift,
                    centerY = h * 0.28f,
                    baseRadius = w * 0.12f,
                    crestColor = Color(0xFFFEF3C7).copy(alpha = 0.14f),
                    bodyColor = Color(0xFFFDBA74).copy(alpha = 0.10f),
                    shadowColor = Color(0xFFF472B6).copy(alpha = 0.07f),
                    rimLightColor = Color.White.copy(alpha = 0.16f)
                )
                // Rising golden dawn dust motes
                for (idx in particles.indices) {
                    val p = particles[idx]
                    val floatY = ((p.baseY - phase + 1f) % 1f) * (h * 0.78f)
                    val floatX = p.baseX * w + sin(phase * twoPi + p.phaseOffset) * (p.driftAmplitude * 0.72f)
                    val shimmer = 0.42f + 0.58f * abs(sin(phase * twoPi + p.phaseOffset))
                    drawCircle(
                        color = Color(0xFFFEF3C7).copy(alpha = p.baseAlpha * 0.72f * shimmer),
                        radius = p.radiusFactor * 0.70f,
                        center = Offset(floatX, floatY)
                    )
                }
            }

            SkyParticleEffect.SUNSET_DUSK -> {
                val glowPulse = 0.88f + 0.12f * sin(phase * twoPi)
                val sunsetFocal = Offset(w * 0.72f, h * 0.45f)
                // Layered crimson/amber sunset atmospheric bloom
                drawCircle(
                    color = Color(0xFFE11D48).copy(alpha = 0.075f * glowPulse),
                    center = sunsetFocal,
                    radius = w * 0.42f * glowPulse
                )
                drawCircle(
                    color = Color(0xFFFB923C).copy(alpha = 0.12f * glowPulse),
                    center = sunsetFocal,
                    radius = w * 0.25f
                )
                // Fanning golden-hour crepuscular rays
                for (ray in 0 until 5) {
                    val angle = (-2.75f + ray * 0.28f + 0.05f * cos(phase * twoPi + ray)).toDouble()
                    val rAlpha = (0.042f + 0.030f * abs(sin(phase * twoPi + ray * 0.75f))) * glowPulse
                    drawTaperedSunRay(
                        origin = sunsetFocal,
                        angleRad = angle,
                        length = w * (0.56f + (ray % 2) * 0.16f),
                        baseWidth = w * 0.022f,
                        color = Color(0xFFFDE68A).copy(alpha = rAlpha)
                    )
                }
                // Drifting backlit rose-gold dusk cloud bank moving at live wind speed
                val dDrift = w * 1.18f - cloudPhase * (w * 1.36f)
                drawRealisticVolumetricCloud(
                    centerX = dDrift,
                    centerY = h * 0.30f,
                    baseRadius = w * 0.13f,
                    crestColor = Color(0xFFFDE68A).copy(alpha = 0.13f),
                    bodyColor = Color(0xFFFB7185).copy(alpha = 0.095f),
                    shadowColor = Color(0xFF881337).copy(alpha = 0.07f),
                    rimLightColor = Color(0xFFFFEDD5).copy(alpha = 0.15f)
                )
                // Emerging twilight 4-point stars
                for (idx in particles.indices) {
                    val p = particles[idx]
                    if (p.id >= 6) {
                        val twinkle = 0.42f + 0.58f * abs(sin(phase * twoPi + p.phaseOffset))
                        val pt = Offset(p.baseX * w, (p.baseY * 0.34f) * h)
                        if (p.id % 4 == 0) {
                            drawFourPointStarSparkle(
                                center = pt,
                                radius = p.radiusFactor * 2.0f * (0.75f + 0.35f * twinkle),
                                color = Color(0xFFFFF7ED).copy(alpha = (p.baseAlpha * 0.72f) * twinkle)
                            )
                        } else {
                            drawCircle(
                                color = Color(0xFFFFF7ED).copy(alpha = (p.baseAlpha * 0.58f) * twinkle),
                                radius = p.radiusFactor * 0.68f,
                                center = pt
                            )
                        }
                    }
                }
            }

            SkyParticleEffect.SUN_RAYS -> {
                // Concentric breathing solar corona + tapered crepuscular god-rays + diagonal lens flare bokeh
                val pulse = 0.88f + 0.12f * sin(phase * twoPi)
                val sunGlowCenter = Offset(w * 0.84f, h * 0.11f)
                drawCircle(
                    color = Color(0xFFFDE68A).copy(alpha = 0.08f * pulse),
                    center = sunGlowCenter,
                    radius = w * 0.40f * pulse
                )
                drawCircle(
                    color = Color(0xFFFEF9C3).copy(alpha = 0.15f * pulse),
                    center = sunGlowCenter,
                    radius = w * 0.22f
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.12f * pulse),
                    center = sunGlowCenter,
                    radius = w * 0.11f
                )
                for (ray in 0 until 6) {
                    val baseAngleRad = (1.88f + ray * 0.21f + 0.06f * sin(phase * twoPi + ray * 0.8f)).toDouble()
                    val rayLen = w * (0.56f + (ray % 2) * 0.22f)
                    val rayAlpha = (0.048f + 0.036f * abs(sin(phase * twoPi + ray * 0.9f))) * pulse
                    drawTaperedSunRay(
                        origin = sunGlowCenter,
                        angleRad = baseAngleRad,
                        length = rayLen,
                        baseWidth = w * 0.024f,
                        color = Color(0xFFFEF9C3).copy(alpha = rayAlpha)
                    )
                }
                // Delicate drifting lens-flare bokeh orbs along sun-to-corner diagonal
                if (!isCompactOverlay) {
                    for (orb in 0 until 3) {
                        val t = 0.28f + orb * 0.22f + 0.025f * sin(phase * twoPi + orb)
                        val ox = sunGlowCenter.x * (1f - t) + w * 0.12f * t
                        val oy = sunGlowCenter.y * (1f - t) + h * 0.62f * t
                        val oRadius = w * (0.024f + (orb % 2) * 0.016f)
                        val oColor = when (orb) {
                            0 -> Color(0xFFFEF9C3)
                            1 -> Color(0xFFBAE6FD)
                            else -> Color(0xFFFDE68A)
                        }
                        drawCircle(
                            color = oColor.copy(alpha = 0.055f * pulse),
                            center = Offset(ox, oy),
                            radius = oRadius
                        )
                        drawCircle(
                            color = oColor.copy(alpha = 0.09f * pulse),
                            center = Offset(ox, oy),
                            radius = oRadius,
                            style = Stroke(width = 1.1f)
                        )
                    }
                }
                // Warm rising sunlit motes with shimmering halos
                for (idx in particles.indices) {
                    val p = particles[idx]
                    val floatY = ((p.baseY - phase + 1f) % 1f) * (h * 0.76f)
                    val floatX = p.baseX * w + sin(phase * twoPi + p.phaseOffset) * (p.driftAmplitude * 0.90f)
                    val shimmer = 0.40f + 0.60f * abs(sin(phase * twoPi + p.phaseOffset))
                    val pt = Offset(floatX, floatY)
                    drawCircle(
                        color = Color(0xFFFEF9C3).copy(alpha = (p.baseAlpha * 0.28f * shimmer).coerceAtMost(0.32f)),
                        radius = p.radiusFactor * 1.6f,
                        center = pt
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = (p.baseAlpha * 0.74f * shimmer).coerceAtMost(0.78f)),
                        radius = p.radiusFactor * 0.68f,
                        center = pt
                    )
                }
            }
        }

        // Only layer subtle ambient clouds during transitional dawn/dusk when clouds are genuinely present;
        // never overlay drifting cloud puffs on Clear Sky / Clear Night (codes 0-1) so sky visuals always match the hero icon & label.
        val ambientCover = cloudCoverPercent ?: 0
        val needsAmbientClouds = ambientCover >= 45 && visualSpec.code >= 2 && (
            visualSpec.particleEffect == SkyParticleEffect.SUNRISE_DAWN ||
                visualSpec.particleEffect == SkyParticleEffect.SUNSET_DUSK
            )
        if (needsAmbientClouds) {
            val isNightAmbient = visualSpec.isNight || visualSpec.particleEffect == SkyParticleEffect.STARFIELD
            val ambientCount = when {
                ambientCover >= 65 -> if (isCompactOverlay) 2 else 3
                ambientCover >= 45 -> 2
                else -> 1
            }
            val coverStrength = ((ambientCover - 20f) / 80f).coerceIn(0.25f, 1.0f)
            val crest = when {
                visualSpec.particleEffect == SkyParticleEffect.SUNRISE_DAWN -> Color(0xFFFEF3C7)
                visualSpec.particleEffect == SkyParticleEffect.SUNSET_DUSK -> Color(0xFFFDE68A)
                isNightAmbient -> Color(0xFF475569)
                else -> Color.White
            }
            val body = when {
                visualSpec.particleEffect == SkyParticleEffect.SUNRISE_DAWN -> Color(0xFFFDBA74)
                visualSpec.particleEffect == SkyParticleEffect.SUNSET_DUSK -> Color(0xFFFB7185)
                isNightAmbient -> Color(0xFF1E293B)
                else -> Color(0xFFE2E8F0)
            }
            val shadow = if (isNightAmbient) Color(0xFF020617) else Color(0xFF94A3B8)
            for (c in 0 until ambientCount) {
                val p = ((c * 0.37f) + cloudPhase * (if (c % 2 == 0) 1f else 0.7f)) % 1f
                val cx = -w * 0.25f + p * (w * 1.50f)
                val cy = h * (0.12f + c * (if (isCompactOverlay) 0.16f else 0.11f)) +
                    sin(cloudPhase * twoPi + c * 1.3f) * (h * 0.01f)
                val baseAlpha = (if (isNightAmbient) (0.09f + 0.09f * coverStrength) else (0.10f + 0.13f * coverStrength)) *
                    (if (c % 2 == 0) 1f else 0.78f)
                drawRealisticVolumetricCloud(
                    centerX = cx,
                    centerY = cy,
                    baseRadius = w * (0.11f + (c % 2) * 0.035f + coverStrength * 0.025f),
                    crestColor = crest.copy(alpha = baseAlpha),
                    bodyColor = body.copy(alpha = baseAlpha * 0.88f),
                    shadowColor = shadow.copy(alpha = baseAlpha * (if (isNightAmbient) 0.82f else 0.62f)),
                    rimLightColor = crest.copy(alpha = baseAlpha * (if (isNightAmbient) 0.70f else 1.08f))
                )
            }
        }
    }
}

private val CLOUD_LOBE_OFFSETS_X = floatArrayOf(-0.82f, -0.06f, 0.78f)
private val CLOUD_LOBE_OFFSETS_Y = floatArrayOf(0.08f, -0.22f, 0.10f)
private val CLOUD_LOBE_RADII = floatArrayOf(0.88f, 1.22f, 0.84f)
private val ICON_DROP_OFFSETS_X = floatArrayOf(-0.34f, -0.16f, 0.02f, 0.20f, 0.34f)
private val ICON_DROP_PHASES = floatArrayOf(0.00f, 0.42f, 0.18f, 0.66f, 0.84f)
private val ICON_FLAKE_OFFSETS_X = floatArrayOf(-0.34f, -0.17f, 0.02f, 0.20f, 0.34f)
private val ICON_FLAKE_PHASES = floatArrayOf(0.00f, 0.36f, 0.72f, 0.18f, 0.54f)
private val LIGHTNING_SEGMENTS_X = floatArrayOf(0f, -0.07f, 0.05f, -0.10f, 0.04f, -0.06f, 0.02f)
private val LIGHTNING_SEGMENTS_Y = floatArrayOf(0f, 0.17f, 0.31f, 0.49f, 0.64f, 0.82f, 1.00f)

/**
 * Zero-allocation rotating 6-point crystalline snowflake with delicate micro-barbs.
 */
private fun DrawScope.drawSixPointCrystalSnowflake(
    center: Offset,
    radius: Float,
    rotationRad: Float,
    color: Color
) {
    val mainStroke = (radius * 0.16f).coerceAtLeast(1.0f)
    val barbStroke = (mainStroke * 0.78f).coerceAtLeast(0.8f)
    val barbOffset = radius * 0.58f
    val barbLen = radius * 0.30f
    for (arm in 0 until 6) {
        val a = rotationRad + arm * (PI.toFloat() / 3f)
        val dx = cos(a)
        val dy = sin(a)
        val endPt = Offset(center.x + dx * radius, center.y + dy * radius)
        drawLine(color = color, start = center, end = endPt, strokeWidth = mainStroke, cap = StrokeCap.Round)
        val midX = center.x + dx * barbOffset
        val midY = center.y + dy * barbOffset
        val a1 = a + 0.68f
        val a2 = a - 0.68f
        drawLine(
            color = color.copy(alpha = (color.alpha * 0.82f).coerceIn(0f, 1f)),
            start = Offset(midX, midY),
            end = Offset(midX + cos(a1) * barbLen, midY + sin(a1) * barbLen),
            strokeWidth = barbStroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color.copy(alpha = (color.alpha * 0.82f).coerceIn(0f, 1f)),
            start = Offset(midX, midY),
            end = Offset(midX + cos(a2) * barbLen, midY + sin(a2) * barbLen),
            strokeWidth = barbStroke,
            cap = StrokeCap.Round
        )
    }
    drawCircle(color = Color.White.copy(alpha = (color.alpha * 0.95f).coerceIn(0f, 1f)), radius = mainStroke * 0.8f, center = center)
}

/**
 * Zero-allocation jagged forked lightning bolt with electric cyan outer glow and white-hot core.
 */
private fun DrawScope.drawForkedLightningBolt(
    origin: Offset,
    length: Float,
    alpha: Float,
    flipX: Boolean = false
) {
    if (alpha <= 0.01f || length <= 4f) return
    val xSign = if (flipX) -1f else 1f
    val glowColor = Color(0xFF7DD3FC).copy(alpha = (alpha * 0.50f).coerceIn(0f, 1f))
    val coreColor = Color.White.copy(alpha = alpha.coerceIn(0f, 1f))
    val glowStroke = (length * 0.022f).coerceIn(4f, 11f)
    val coreStroke = (glowStroke * 0.36f).coerceIn(1.5f, 3.8f)

    for (i in 0 until LIGHTNING_SEGMENTS_X.size - 1) {
        val p1 = Offset(origin.x + LIGHTNING_SEGMENTS_X[i] * length * xSign, origin.y + LIGHTNING_SEGMENTS_Y[i] * length)
        val p2 = Offset(origin.x + LIGHTNING_SEGMENTS_X[i + 1] * length * xSign, origin.y + LIGHTNING_SEGMENTS_Y[i + 1] * length)
        drawLine(color = glowColor, start = p1, end = p2, strokeWidth = glowStroke, cap = StrokeCap.Round)
        drawLine(color = coreColor, start = p1, end = p2, strokeWidth = coreStroke, cap = StrokeCap.Round)
    }

    // Primary side branch for unmistakable lightning silhouette
    val branchOrigin = Offset(
        origin.x + LIGHTNING_SEGMENTS_X[2] * length * xSign,
        origin.y + LIGHTNING_SEGMENTS_Y[2] * length
    )
    val branchMid = Offset(branchOrigin.x + length * 0.14f * xSign, branchOrigin.y + length * 0.19f)
    val branchTip = Offset(branchMid.x + length * 0.07f * xSign, branchMid.y + length * 0.18f)
    drawLine(color = glowColor.copy(alpha = glowColor.alpha * 0.72f), start = branchOrigin, end = branchMid, strokeWidth = glowStroke * 0.65f, cap = StrokeCap.Round)
    drawLine(color = coreColor.copy(alpha = coreColor.alpha * 0.85f), start = branchOrigin, end = branchMid, strokeWidth = coreStroke * 0.72f, cap = StrokeCap.Round)
    drawLine(color = glowColor.copy(alpha = glowColor.alpha * 0.50f), start = branchMid, end = branchTip, strokeWidth = glowStroke * 0.44f, cap = StrokeCap.Round)
    drawLine(color = coreColor.copy(alpha = coreColor.alpha * 0.65f), start = branchMid, end = branchTip, strokeWidth = coreStroke * 0.55f, cap = StrokeCap.Round)
}

/**
 * Zero-allocation feathered crepuscular sunbeam rendered as layered tapering strokes.
 */
private fun DrawScope.drawTaperedSunRay(
    origin: Offset,
    angleRad: Double,
    length: Float,
    baseWidth: Float,
    color: Color
) {
    val cosA = cos(angleRad).toFloat()
    val sinA = sin(angleRad).toFloat()
    // Three stacked segments from bright narrow source to wide soft feathered outer beam
    drawLine(
        color = color.copy(alpha = (color.alpha * 1.15f).coerceIn(0f, 1f)),
        start = origin,
        end = Offset(origin.x + cosA * length * 0.45f, origin.y + sinA * length * 0.45f),
        strokeWidth = baseWidth * 0.85f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color.copy(alpha = (color.alpha * 0.72f).coerceIn(0f, 1f)),
        start = origin,
        end = Offset(origin.x + cosA * length * 0.76f, origin.y + sinA * length * 0.76f),
        strokeWidth = baseWidth * 1.55f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color.copy(alpha = (color.alpha * 0.40f).coerceIn(0f, 1f)),
        start = Offset(origin.x + cosA * length * 0.15f, origin.y + sinA * length * 0.15f),
        end = Offset(origin.x + cosA * length, origin.y + sinA * length),
        strokeWidth = baseWidth * 2.35f,
        cap = StrokeCap.Round
    )
}

/**
 * Renders a realistic multi-lobe volumetric cloud bank using zero-allocation layered soft circles
 * and rounded condensation base puffs so scrolling stays locked at 60/120fps without Skia shader churn.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRealisticVolumetricCloud(
    centerX: Float,
    centerY: Float,
    baseRadius: Float,
    crestColor: Color,
    bodyColor: Color,
    shadowColor: Color,
    rimLightColor: Color
) {
    if (baseRadius <= 1f) return

    // 1. Soft flat condensation base & underbelly shadow (zero Brush allocation)
    val baseWidth = baseRadius * 3.1f
    val baseHeight = baseRadius * 0.70f
    val baseTopY = centerY + baseRadius * 0.10f
    drawRoundRect(
        color = shadowColor.copy(alpha = shadowColor.alpha * 0.42f),
        topLeft = Offset(centerX - baseWidth / 2f, baseTopY + baseHeight * 0.12f),
        size = Size(baseWidth, baseHeight * 0.88f),
        cornerRadius = CornerRadius(baseHeight / 2f, baseHeight / 2f)
    )
    drawRoundRect(
        color = bodyColor.copy(alpha = bodyColor.alpha * 0.52f),
        topLeft = Offset(centerX - baseWidth * 0.44f, baseTopY),
        size = Size(baseWidth * 0.88f, baseHeight * 0.72f),
        cornerRadius = CornerRadius(baseHeight / 2f, baseHeight / 2f)
    )

    // 2. Three billowing cumulus lobes with soft feathered concentric circles (0 native shader allocations)
    for (i in 0..2) {
        val lx = centerX + CLOUD_LOBE_OFFSETS_X[i] * baseRadius
        val ly = centerY + CLOUD_LOBE_OFFSETS_Y[i] * baseRadius
        val lr = baseRadius * CLOUD_LOBE_RADII[i] * 1.18f

        // Outer feathered halo
        drawCircle(
            color = shadowColor.copy(alpha = shadowColor.alpha * 0.22f),
            center = Offset(lx, ly + lr * 0.06f),
            radius = lr
        )
        // Mid volumetric cloud body
        drawCircle(
            color = bodyColor.copy(alpha = bodyColor.alpha * 0.56f),
            center = Offset(lx, ly),
            radius = lr * 0.78f
        )
        // Sunlit/moonlit upper crest highlight
        val highlightColor = if (i == 1) rimLightColor else crestColor
        drawCircle(
            color = highlightColor.copy(alpha = highlightColor.alpha * 0.64f),
            center = Offset(lx + lr * 0.10f, ly - lr * 0.14f),
            radius = lr * 0.50f
        )
    }
}

internal fun resolveSkyBackdropDrawableRes(
    visualSpec: WeatherVisualSpec,
    cloudCoverPercent: Int? = null
): Int {
    val isNightScene = visualSpec.isNight || visualSpec.particleEffect == SkyParticleEffect.STARFIELD
    val isSunriseScene = visualSpec.particleEffect == SkyParticleEffect.SUNRISE_DAWN
    val isSunsetScene = visualSpec.particleEffect == SkyParticleEffect.SUNSET_DUSK
    val isStormyScene = visualSpec.particleEffect == SkyParticleEffect.RAIN ||
        visualSpec.particleEffect == SkyParticleEffect.THUNDER
    val isSnowScene = visualSpec.particleEffect == SkyParticleEffect.SNOW ||
        visualSpec.particleEffect == SkyParticleEffect.SNOW_STORM
    val coverPct = cloudCoverPercent ?: 0
    val isCloudySpec = visualSpec.code in 2..3 ||
        visualSpec.particleEffect == SkyParticleEffect.CLOUDS ||
        visualSpec.particleEffect == SkyParticleEffect.FOG
    val isOvercastDay = !isNightScene && !isStormyScene && !isSnowScene && !isSunriseScene && !isSunsetScene &&
        (visualSpec.code == 3 || (visualSpec.code == 2 && coverPct >= 80))
    val isCloudyNight = isNightScene && !isStormyScene && !isSnowScene && isCloudySpec
    val isPartlyCloudyDay = !isNightScene && !isStormyScene && !isSnowScene && !isSunriseScene && !isSunsetScene &&
        isCloudySpec && !isOvercastDay
    return when {
        isSunriseScene -> R.drawable.img_sky_sunrise_dawn
        isSunsetScene -> R.drawable.img_sunset_dusk
        isCloudyNight -> R.drawable.img_sky_cloudy_night
        isNightScene -> R.drawable.img_night_moon
        isSnowScene -> R.drawable.img_sky_snow_winter
        isStormyScene -> R.drawable.img_sky_rain_storm
        isOvercastDay -> R.drawable.img_sky_overcast_day
        isPartlyCloudyDay -> R.drawable.img_sky_cloudy_day
        else -> R.drawable.img_sky_clear_day
    }
}

@Composable
fun WeatherSkyBackdrop(
    visualSpec: WeatherVisualSpec,
    solarTransitionProgress: Float = 0.5f,
    showLiveParticles: Boolean = true,
    cloudCoverPercent: Int? = null,
    windSpeedKmh: Double? = null,
    modifier: Modifier = Modifier
) {
    val topColor by animateColorAsState(
        targetValue = visualSpec.gradientTop,
        animationSpec = tween(durationMillis = 600),
        label = "sky_top_color"
    )
    val midColor by animateColorAsState(
        targetValue = visualSpec.gradientMid,
        animationSpec = tween(durationMillis = 600),
        label = "sky_mid_color"
    )
    val bottomColor by animateColorAsState(
        targetValue = visualSpec.gradientBottom,
        animationSpec = tween(durationMillis = 600),
        label = "sky_bottom_color"
    )

    val isNightScene = visualSpec.isNight || visualSpec.particleEffect == SkyParticleEffect.STARFIELD
    val isSunriseScene = visualSpec.particleEffect == SkyParticleEffect.SUNRISE_DAWN
    val isSunsetScene = visualSpec.particleEffect == SkyParticleEffect.SUNSET_DUSK
    val isStormyScene = visualSpec.particleEffect == SkyParticleEffect.RAIN ||
        visualSpec.particleEffect == SkyParticleEffect.THUNDER
    val isSnowScene = visualSpec.particleEffect == SkyParticleEffect.SNOW ||
        visualSpec.particleEffect == SkyParticleEffect.SNOW_STORM
    val coverPct = cloudCoverPercent ?: 0
    val isCloudySpec = visualSpec.code in 2..3 ||
        visualSpec.particleEffect == SkyParticleEffect.CLOUDS ||
        visualSpec.particleEffect == SkyParticleEffect.FOG
    val isOvercastDay = !isNightScene && !isStormyScene && !isSnowScene && !isSunriseScene && !isSunsetScene &&
        (visualSpec.code == 3 || (visualSpec.code == 2 && coverPct >= 80))
    val isCloudyNight = isNightScene && !isStormyScene && !isSnowScene && isCloudySpec
    val isPartlyCloudyDay = !isNightScene && !isStormyScene && !isSnowScene && !isSunriseScene && !isSunsetScene &&
        isCloudySpec && !isOvercastDay
    val clampedProgress = solarTransitionProgress.coerceIn(0f, 1f)

    val textureRes = resolveSkyBackdropDrawableRes(visualSpec, cloudCoverPercent)

    val isOvercastNight = isCloudyNight && (visualSpec.code == 3 || (visualSpec.code == 2 && coverPct >= 80))

    // Photorealistic exposure + live dawn/dusk depth grading so white frosted glass stays crisp
    val topScrimAlpha = when {
        isNightScene && (isStormyScene || isSnowScene) -> 0.68f
        isOvercastNight -> 0.70f
        isCloudyNight -> 0.58f
        isNightScene -> 0.40f
        isSunriseScene -> 0.32f - clampedProgress * 0.06f
        isSunsetScene -> 0.24f + clampedProgress * 0.14f
        isStormyScene -> 0.44f
        isSnowScene -> 0.44f
        isOvercastDay -> 0.44f
        else -> 0.38f
    }
    val midScrimAlpha = when {
        isNightScene && (isStormyScene || isSnowScene) -> 0.58f
        isOvercastNight -> 0.56f
        isCloudyNight -> 0.44f
        isNightScene -> 0.28f
        isSunriseScene -> 0.20f - clampedProgress * 0.04f
        isSunsetScene -> 0.18f + clampedProgress * 0.08f
        isStormyScene -> 0.32f
        isSnowScene -> 0.34f
        isOvercastDay -> 0.34f
        else -> 0.28f
    }
    val bottomScrimAlpha = when {
        isNightScene && (isStormyScene || isSnowScene) -> 0.84f
        isOvercastNight -> 0.86f
        isCloudyNight -> 0.78f
        isNightScene -> 0.66f
        isSunriseScene -> 0.54f
        isSunsetScene -> 0.56f + clampedProgress * 0.12f
        else -> 0.68f
    }

    val baseSkyBrush = remember(topColor, midColor, bottomColor) {
        Brush.verticalGradient(colors = listOf(topColor, midColor, bottomColor))
    }
    val scrimBrush = remember(topColor, bottomColor, topScrimAlpha, midScrimAlpha, bottomScrimAlpha) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF01040B).copy(alpha = topScrimAlpha),
                0.28f to topColor.copy(alpha = midScrimAlpha),
                0.68f to bottomColor.copy(alpha = (midScrimAlpha + 0.18f).coerceAtMost(0.76f)),
                1.00f to Color(0xFF010308).copy(alpha = bottomScrimAlpha)
            )
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Original 9:16 sky photography + live dawn/dusk glow isolated in a hardware RenderNode for locked 60/120fps scrolling
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer()
                .background(baseSkyBrush)
        ) {
            Crossfade(
                targetState = textureRes,
                animationSpec = tween(durationMillis = 420),
                label = "photorealistic_sky_crossfade"
            ) { activeSkyDrawable ->
                val unscaledBitmap = rememberUnscaledSkyBitmap(activeSkyDrawable)
                val photoAlpha = when {
                    isNightScene && (isStormyScene || isSnowScene) -> 0.50f
                    isOvercastNight -> 0.36f
                    isCloudyNight -> 0.44f
                    isNightScene -> 0.84f
                    else -> 0.84f
                }
                if (unscaledBitmap != null) {
                    Image(
                        bitmap = unscaledBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = photoAlpha,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // 2. Live solar horizon warmth progression during actual Sunrise & Sunset minutes (cached via drawWithCache)
            if (isSunriseScene || isSunsetScene) {
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val w = size.width
                            val h = size.height
                            val sunCenter = if (isSunriseScene) {
                                Offset(w * 0.64f, h * (0.58f - clampedProgress * 0.14f))
                            } else {
                                Offset(w * 0.72f, h * (0.44f + clampedProgress * 0.14f))
                            }
                            val radius = (w * if (isSunriseScene) 0.76f else 0.78f).coerceAtLeast(1f)
                            val glowBrush = if (isSunriseScene) {
                                val glowStrength = 0.14f + clampedProgress * 0.12f
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFEF3C7).copy(alpha = glowStrength),
                                        Color(0xFFFDBA74).copy(alpha = glowStrength * 0.58f),
                                        Color(0xFFF472B6).copy(alpha = glowStrength * 0.24f),
                                        Color.Transparent
                                    ),
                                    center = sunCenter,
                                    radius = radius
                                )
                            } else {
                                val glowStrength = (0.24f - clampedProgress * 0.08f).coerceAtLeast(0.10f)
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFDE68A).copy(alpha = glowStrength),
                                        Color(0xFFFB923C).copy(alpha = glowStrength * 0.62f),
                                        Color(0xFFE11D48).copy(alpha = glowStrength * 0.28f),
                                        Color.Transparent
                                    ),
                                    center = sunCenter,
                                    radius = radius
                                )
                            }
                            onDrawBehind {
                                drawCircle(brush = glowBrush, center = sunCenter, radius = radius)
                            }
                        }
                )
            }

            // 3. Subtle atmospheric readability vignette
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimBrush)
            )
        }

        // 4. Continuous live atmospheric particle layer on Forecast tab (0 GPU overhead on Cameras/Radar/Cities/Settings)
        if (showLiveParticles) {
            WeatherParticleSystem(
                visualSpec = visualSpec,
                isCompactOverlay = false,
                cloudCoverPercent = cloudCoverPercent,
                windSpeedKmh = windSpeedKmh,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Weather scene overlay rendered inside the Hero Weather Card with subtle continuous animated weather cues
 * synchronized to [LocalSharedWeatherIconPhase] (zero recompositions, zero per-frame allocations).
 */
@Composable
fun HeroWeatherSceneOverlay(
    visualSpec: WeatherVisualSpec,
    cloudCoverPercent: Int? = null,
    windSpeedKmh: Double? = null,
    modifier: Modifier = Modifier
) {
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 10f)) }
    val sharedPhase = LocalSharedWeatherIconPhase.current
    val isCloudyHeroEffect = visualSpec.particleEffect == SkyParticleEffect.CLOUDS ||
        visualSpec.particleEffect == SkyParticleEffect.FOG
    val isResumed = rememberIsAppResumed()
    val pausedState = LocalWeatherAnimationsPaused.current
    val latestWindSpeedKmh = androidx.compose.runtime.rememberUpdatedState(windSpeedKmh)
    val heroCloudPhaseState = remember { mutableStateOf(0.25f) }
    LaunchedEffect(isCloudyHeroEffect, isResumed, pausedState) {
        if (!isCloudyHeroEffect || !isResumed) return@LaunchedEffect
        val baseDurationNs = 12_000_000_000.0
        snapshotFlow { pausedState.value }.collectLatest { isPaused ->
            if (isPaused) return@collectLatest
            var lastTickNs = 0L
            var accumPhase = heroCloudPhaseState.value.toDouble()
            while (currentCoroutineContext().isActive) {
                androidx.compose.runtime.withFrameNanos { frameNs ->
                    if (lastTickNs == 0L) {
                        lastTickNs = frameNs
                    } else {
                        val deltaNs = frameNs - lastTickNs
                        if (deltaNs >= BACKGROUND_PARTICLE_FRAME_STEP_NS) {
                            val mult = resolveCloudDriftSpeedMultiplier(latestWindSpeedKmh.value)
                            accumPhase = (accumPhase + (deltaNs / baseDurationNs) * mult) % 1.0
                            heroCloudPhaseState.value = accumPhase.toFloat()
                            lastTickNs = frameNs
                        }
                    }
                }
            }
        }
    }
    val twoPi = (2.0 * PI).toFloat()

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val phase = sharedPhase?.value ?: 0.25f
            val breathe = sin(phase * twoPi)
            val focal = Offset(w * 0.84f, h * 0.32f)

            for (ring in 1..3) {
                val ringScale = 1f + 0.035f * sin(phase * twoPi + ring * 0.9f)
                drawCircle(
                    color = visualSpec.iconTint.copy(alpha = (0.12f / ring) * (0.85f + 0.15f * breathe)),
                    radius = w * 0.14f * ring * ringScale,
                    center = focal,
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        pathEffect = if (ring == 2) dashEffect else null
                    )
                )
            }

            val isNightHero = visualSpec.isNight || visualSpec.particleEffect == SkyParticleEffect.STARFIELD
            val isOvercastNightHero = isNightHero &&
                (visualSpec.code == 3 || (visualSpec.code == 2 && (cloudCoverPercent ?: 0) >= 80))
            if (isNightHero) {
                val pulse = 0.88f + 0.12f * breathe
                if (isOvercastNightHero) {
                    // Moody dim midnight glow without bright moon/shooting star
                    drawCircle(
                        color = Color(0xFF334155).copy(alpha = 0.08f * pulse),
                        center = focal,
                        radius = w * 0.30f
                    )
                } else {
                    drawCircle(
                        color = Color(0xFF38BDF8).copy(alpha = 0.09f * pulse),
                        center = focal,
                        radius = w * 0.34f
                    )
                    drawCircle(
                        color = Color(0xFFFEF9C3).copy(alpha = 0.12f * pulse),
                        center = focal,
                        radius = w * 0.18f
                    )
                    for (s in 0..6) {
                        val twinkle = 0.32f + 0.68f * abs(sin(phase * twoPi * 2f + s * 1.05f))
                        val sx = w * (0.52f + (s * 0.072f) % 0.44f)
                        val sy = h * (0.11f + (s % 3) * 0.20f)
                        if (s % 2 == 0) {
                            drawFourPointStarSparkle(
                                center = Offset(sx, sy),
                                radius = 5.2f + twinkle * 2.8f,
                                color = Color(0xFFFEF9C3).copy(alpha = 0.68f * twinkle)
                            )
                        } else {
                            drawCircle(
                                color = Color(0xFFBAE6FD).copy(alpha = 0.52f * twinkle),
                                radius = 1.8f,
                                center = Offset(sx, sy)
                            )
                        }
                    }
                    // Subtle gliding shooting star across upper-right corner of the hero card
                    if (phase in 0.45f..0.60f) {
                        val t = (phase - 0.45f) / 0.15f
                        val hx = w * (0.56f + t * 0.32f)
                        val hy = h * (0.08f + t * 0.14f)
                        val mAlpha = sin(t * PI.toFloat()).coerceIn(0f, 1f) * 0.72f
                        drawLine(
                            color = Color(0xFFE0F2FE).copy(alpha = mAlpha),
                            start = Offset(hx - 28f * (1f - t * 0.3f), hy - 12f * (1f - t * 0.3f)),
                            end = Offset(hx, hy),
                            strokeWidth = 1.6f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            when (visualSpec.particleEffect) {
                SkyParticleEffect.SUN_RAYS -> {
                    val pulse = 0.88f + 0.12f * breathe
                    drawCircle(
                        color = AmberSol.copy(alpha = 0.18f * pulse),
                        center = focal,
                        radius = w * 0.28f * pulse
                    )
                    for (ray in 0 until 4) {
                        val angle = (2.05f + ray * 0.32f + 0.08f * sin(phase * twoPi + ray)).toDouble()
                        drawTaperedSunRay(
                            origin = focal,
                            angleRad = angle,
                            length = w * 0.42f,
                            baseWidth = w * 0.022f,
                            color = Color(0xFFFEF9C3).copy(alpha = 0.075f * pulse)
                        )
                    }
                    // Tiny lens flare prism orb
                    val orbPt = Offset(w * (0.64f + 0.02f * breathe), h * (0.56f - 0.015f * breathe))
                    drawCircle(color = Color(0xFFFEF9C3).copy(alpha = 0.09f * pulse), center = orbPt, radius = 9.dp.toPx())
                    drawCircle(color = Color(0xFFFEF9C3).copy(alpha = 0.16f * pulse), center = orbPt, radius = 9.dp.toPx(), style = Stroke(1.dp.toPx()))
                }

                SkyParticleEffect.SUNRISE_DAWN, SkyParticleEffect.SUNSET_DUSK -> {
                    val pulse = 0.88f + 0.12f * breathe
                    drawCircle(
                        color = Color(0xFFE11D48).copy(alpha = 0.13f * pulse),
                        center = focal,
                        radius = w * 0.34f
                    )
                    drawCircle(
                        color = Color(0xFFFB923C).copy(alpha = 0.19f * pulse),
                        center = focal,
                        radius = w * 0.21f * pulse
                    )
                    for (ray in 0 until 4) {
                        val angle = (-2.75f + ray * 0.35f + 0.06f * sin(phase * twoPi + ray)).toDouble()
                        drawTaperedSunRay(
                            origin = focal,
                            angleRad = angle,
                            length = w * 0.40f,
                            baseWidth = w * 0.020f,
                            color = Color(0xFFFEF3C7).copy(alpha = 0.068f * pulse)
                        )
                    }
                }

                SkyParticleEffect.RAIN, SkyParticleEffect.THUNDER -> {
                    if (visualSpec.particleEffect == SkyParticleEffect.THUNDER &&
                        (phase in 0.14f..0.20f || phase in 0.62f..0.66f)
                    ) {
                        drawRect(color = Color(0xFFE0F2FE).copy(alpha = 0.14f))
                        drawForkedLightningBolt(
                            origin = Offset(w * 0.80f, h * 0.06f),
                            length = h * 0.62f,
                            alpha = 0.78f,
                            flipX = phase > 0.5f
                        )
                    }
                    for (i in 0..9) {
                        val dropProgress = (phase * 4f + i * 0.117f) % 1f
                        val rx = w * (0.44f + i * 0.056f) - dropProgress * 20f
                        val ry = h * (0.04f + dropProgress * 0.84f)
                        val alpha = (1f - abs(dropProgress - 0.5f) * 1.5f).coerceIn(0.16f, 0.52f)
                        drawLine(
                            color = CyanGlow.copy(alpha = alpha),
                            start = Offset(rx, ry),
                            end = Offset(rx - 7.5f, ry + 24f),
                            strokeWidth = 1.7f,
                            cap = StrokeCap.Round
                        )
                    }
                    // Splash ripples along lower edge of hero card
                    for (r in 0..2) {
                        val rp = (phase * 3f + r * 0.33f) % 1f
                        val rW = 6f + rp * 18f
                        drawOval(
                            color = CyanGlow.copy(alpha = (1f - rp) * 0.38f),
                            topLeft = Offset(w * (0.58f + r * 0.14f) - rW, h * 0.90f - rW * 0.25f),
                            size = Size(rW * 2f, rW * 0.50f),
                            style = Stroke(1.2f)
                        )
                    }
                }

                SkyParticleEffect.SNOW, SkyParticleEffect.SNOW_STORM -> {
                    for (i in 0..8) {
                        val flakeProgress = (phase * 2f + i * 0.12f) % 1f
                        val fx = w * (0.48f + i * 0.056f) + sin(flakeProgress * twoPi + i) * 12f
                        val fy = h * (0.06f + flakeProgress * 0.86f)
                        val alpha = (1f - abs(flakeProgress - 0.5f) * 1.5f).coerceIn(0.22f, 0.78f)
                        if (i % 2 == 0) {
                            drawSixPointCrystalSnowflake(
                                center = Offset(fx, fy),
                                radius = 5.5f + (i % 3) * 1.4f,
                                rotationRad = phase * twoPi + i * 0.7f,
                                color = Color.White.copy(alpha = alpha)
                            )
                        } else {
                            drawCircle(
                                color = Color.White.copy(alpha = alpha),
                                radius = 2.4f + (i % 3) * 0.8f,
                                center = Offset(fx, fy)
                            )
                        }
                    }
                }

                SkyParticleEffect.CLOUDS, SkyParticleEffect.FOG -> {
                    val isOvercastHero = visualSpec.code == 3 ||
                        (visualSpec.code == 2 && (cloudCoverPercent ?: 0) >= 80)
                    val drift = sin(heroCloudPhaseState.value * twoPi) * (w * 0.08f)
                    val heroCrest = if (isNightHero) Color(0xFF475569) else Color(0xFFE2E8F0)
                    val heroBody = if (isNightHero) Color(0xFF1E293B) else Color(0xFF94A3B8)
                    val heroShadow = if (isNightHero) Color(0xFF020617) else Color(0xFF475569)
                    val heroRim = if (isNightHero) Color(0xFF64748B) else Color.White
                    if (isOvercastHero) {
                        drawRealisticVolumetricCloud(
                            centerX = focal.x - w * 0.14f - drift * 0.6f,
                            centerY = focal.y + h * 0.02f,
                            baseRadius = w * 0.115f,
                            crestColor = heroCrest.copy(alpha = if (isNightHero) 0.18f else 0.17f),
                            bodyColor = heroBody.copy(alpha = if (isNightHero) 0.15f else 0.13f),
                            shadowColor = heroShadow.copy(alpha = if (isNightHero) 0.18f else 0.10f),
                            rimLightColor = heroRim.copy(alpha = if (isNightHero) 0.12f else 0.18f)
                        )
                    }
                    drawRealisticVolumetricCloud(
                        centerX = focal.x + drift,
                        centerY = focal.y + h * (if (isOvercastHero) 0.14f else 0.10f),
                        baseRadius = w * (if (isOvercastHero) 0.125f else 0.10f),
                        crestColor = (if (isNightHero) Color(0xFF334155) else Color.White).copy(alpha = if (isOvercastHero) 0.18f else 0.15f),
                        bodyColor = (if (isNightHero) Color(0xFF0F172A) else Color(0xFFE2E8F0)).copy(alpha = if (isOvercastHero) 0.16f else 0.12f),
                        shadowColor = heroShadow.copy(alpha = if (isNightHero) 0.18f else 0.09f),
                        rimLightColor = heroRim.copy(alpha = if (isNightHero) 0.12f else 0.20f)
                    )
                }

                else -> {
                    // Clear/sunny/starlit hero scenes intentionally stay free of overlapping cloud puffs
                    // so the hero icon, condition label, and backdrop always match.
                }
            }
        }
    }
}

/**
 * Dynamic Compose animation composable that renders real-time weather condition animations
 * (such as rotating golden sun rays, falling rain streaks with splash ripples, forked thunderstorm
 * lightning, drifting volumetric cumulus clouds, 6-point snow crystals, rolling fog banks, or
 * twinkling nocturnal stars) based on a WMO [weatherCode] and day/night state.
 *
 * Automatically pauses when the app leaves [Lifecycle.State.RESUMED] and performs all animation
 * state reads strictly inside [Canvas] draw phase so zero Composable recompositions occur.
 */
@Composable
fun WeatherConditionAnimation(
    weatherCode: Int,
    isDay: Boolean = true,
    isSunset: Boolean = false,
    modifier: Modifier = Modifier
) {
    val visualSpec = remember(weatherCode, isDay, isSunset) {
        com.example.model.WmoWeatherMapper.resolve(
            code = weatherCode,
            isDay = isDay,
            isSunset = isSunset
        )
    }
    WeatherConditionAnimation(
        visualSpec = visualSpec,
        modifier = modifier
    )
}

/**
 * Dynamic Compose animation composable that renders real-time weather condition animations
 * based on the resolved [WeatherVisualSpec].
 */
@Composable
fun WeatherConditionAnimation(
    visualSpec: WeatherVisualSpec,
    modifier: Modifier = Modifier
) {
    // Reuse shared phase ticker when available so Forecast LazyColumn adds ZERO duplicate animation loops
    val sharedPhase = LocalSharedWeatherIconPhase.current
    val phaseState: State<Float> = if (sharedPhase != null) {
        sharedPhase
    } else {
        val isResumed = rememberIsAppResumed()
        val pausedState = LocalWeatherAnimationsPaused.current
        val phaseAnim = remember { Animatable(0f) }
        LaunchedEffect(visualSpec.particleEffect, isResumed, pausedState) {
            if (!isResumed) return@LaunchedEffect
            var wasPaused = false
            snapshotFlow { pausedState.value }.collectLatest { isPaused ->
                if (isPaused) {
                    wasPaused = true
                    return@collectLatest
                }
                if (wasPaused) {
                    kotlinx.coroutines.delay(SCROLL_RESUME_HYSTERESIS_MS)
                    wasPaused = false
                }
                phaseAnim.runContinuousLinearCycle(cycleDurationMs = 5400)
            }
        }
        phaseAnim.asState()
    }

    val boltPath = remember { Path() }

    // Zero-allocation drawWithCache: compiles all banner Brushes ONCE per size/condition change
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("weather_condition_animation")
            .drawWithCache {
                val w = size.width
                val h = size.height
                val cornerPx = 14.dp.toPx()
                val bannerCorner = CornerRadius(cornerPx, cornerPx)
                val backdropBrush = Brush.horizontalGradient(
                    colors = listOf(
                        visualSpec.gradientTop.copy(alpha = 0.40f),
                        visualSpec.gradientBottom.copy(alpha = 0.54f),
                        visualSpec.iconTint.copy(alpha = 0.22f)
                    )
                )
                val sunCenter = Offset(w * 0.16f, h * 0.50f)
                val sunHaloBrush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFFBEB).copy(alpha = 0.62f),
                        AmberSol.copy(alpha = 0.30f),
                        Color.Transparent
                    ),
                    center = sunCenter,
                    radius = (h * 0.90f).coerceAtLeast(1f)
                )
                val cloudHaloColor = if (visualSpec.isNight) Color(0xFF93C5FD) else AmberSol
                val cloudHaloPos = Offset(w * 0.20f, h * 0.42f)
                val cloudHaloBrush = Brush.radialGradient(
                    colors = listOf(
                        cloudHaloColor.copy(alpha = if (visualSpec.isNight) 0.34f else 0.48f),
                        cloudHaloColor.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = cloudHaloPos,
                    radius = (h * 0.78f).coerceAtLeast(1f)
                )
                val isDawn = visualSpec.particleEffect == SkyParticleEffect.SUNRISE_DAWN
                val twilightSunCenter = Offset(w * (if (isDawn) 0.24f else 0.78f), h * 0.68f)
                val twilightSunBrush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFEF08A).copy(alpha = 0.76f),
                        (if (isDawn) Color(0xFFFDBA74) else Color(0xFFFB923C)).copy(alpha = 0.42f),
                        (if (isDawn) Color(0xFFF472B6) else Color(0xFFE11D48)).copy(alpha = 0.18f),
                        Color.Transparent
                    ),
                    center = twilightSunCenter,
                    radius = (h * 0.85f).coerceAtLeast(1f)
                )
                val fogRibbonBrush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFE2E8F0).copy(alpha = 0.30f),
                        Color.White.copy(alpha = 0.44f),
                        Color(0xFFE2E8F0).copy(alpha = 0.30f),
                        Color.Transparent
                    )
                )
                val sunRayBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFEF08A).copy(alpha = 0.55f),
                        AmberSol.copy(alpha = 0.20f),
                        Color.Transparent
                    ),
                    start = sunCenter,
                    end = Offset(sunCenter.x + h * 0.85f, sunCenter.y)
                )
                val beamBrush = Brush.verticalGradient(
                    colors = listOf(
                        AmberSol.copy(alpha = 0.24f),
                        Color(0xFFFEF08A).copy(alpha = 0.08f),
                        Color.Transparent
                    )
                )
                val rayStrokePx = 2.6.dp.toPx()
                val beamStrokePx = 14.dp.toPx()
                val boltStrokePx = 2.2.dp.toPx()
                val fogBandHeightPx = 8.dp.toPx()
                val fogCorner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                val twoPi = (2.0 * PI).toFloat()

                onDrawBehind {
                    val phase = phaseState.value

                    // Cached atmospheric horizon glow backdrop
                    drawRoundRect(
                        brush = backdropBrush,
                        cornerRadius = bannerCorner
                    )

                    when (visualSpec.particleEffect) {
                        SkyParticleEffect.SUN_RAYS -> {
                            val pulse = 0.92f + 0.08f * sin(phase * twoPi)
                            drawCircle(
                                brush = sunHaloBrush,
                                radius = h * 0.90f * pulse,
                                center = sunCenter
                            )

                            val rayCount = 12
                            val rotationOffset = phase * 360f
                            val rayStartOffset = h * 0.20f
                            val rayEndOffset = h * 0.82f
                            for (r in 0 until rayCount) {
                                val angleDeg = r * (360f / rayCount) + rotationOffset
                                rotate(degrees = angleDeg, pivot = sunCenter) {
                                    drawLine(
                                        brush = sunRayBrush,
                                        start = Offset(sunCenter.x + rayStartOffset, sunCenter.y),
                                        end = Offset(sunCenter.x + rayEndOffset, sunCenter.y),
                                        strokeWidth = rayStrokePx,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }

                            // Diagonal crepuscular sunbeams sweeping across the banner (cached gradient, 0 allocs)
                            for (beam in 0..3) {
                                val beamShift = ((phase + beam * 0.25f) % 1f)
                                val startX = w * (0.18f + beam * 0.20f) + sin(beamShift * twoPi) * 14f
                                drawLine(
                                    brush = beamBrush,
                                    start = Offset(startX, 0f),
                                    end = Offset(startX + w * 0.14f, h),
                                    strokeWidth = beamStrokePx,
                                    cap = StrokeCap.Round
                                )
                            }

                            drawCircle(
                                color = Color(0xFFFFFBEB),
                                radius = h * 0.22f * pulse,
                                center = sunCenter
                            )
                        }

                        SkyParticleEffect.RAIN, SkyParticleEffect.THUNDER -> {
                            val isThunder = visualSpec.particleEffect == SkyParticleEffect.THUNDER
                            val flashActive = isThunder && (phase in 0.12f..0.18f || phase in 0.56f..0.61f)

                            if (flashActive) {
                                drawRoundRect(
                                    color = Color(0xFFFEF08A).copy(alpha = 0.24f),
                                    cornerRadius = bannerCorner
                                )
                            }

                            for (c in 0..3) {
                                val progress = (c * 0.25f + phase) % 1f
                                val cx = (progress * 1.28f - 0.14f) * w
                                drawRealisticVolumetricCloud(
                                    centerX = cx,
                                    centerY = h * 0.18f,
                                    baseRadius = h * 0.62f,
                                    crestColor = if (flashActive) Color(0xFFFEF08A).copy(alpha = 0.45f) else Color(0xFFCBD5E1).copy(alpha = 0.28f),
                                    bodyColor = Color(0xFF475569).copy(alpha = 0.36f),
                                    shadowColor = Color(0xFF0F172A).copy(alpha = 0.44f),
                                    rimLightColor = CyanGlow.copy(alpha = 0.22f)
                                )
                            }

                            val dropCount = 18
                            for (i in 0 until dropCount) {
                                val seedX = ((i * 0.058f) + (i % 3) * 0.017f) % 1f
                                val speed = 1f + (i % 2)
                                val p = ((i * 0.13f) + phase * speed) % 1f
                                val dropX = ((seedX * w - p * w * 0.08f) + w) % w
                                val dropY = p * (h * 0.86f)
                                val len = h * (0.24f + (i % 3) * 0.05f)
                                val slant = len * 0.28f

                                drawLine(
                                    color = CyanZephyr.copy(alpha = 0.78f),
                                    start = Offset(dropX, dropY),
                                    end = Offset(dropX - slant, dropY + len),
                                    strokeWidth = 1.8f + (i % 2) * 0.6f,
                                    cap = StrokeCap.Round
                                )

                                if (p > 0.82f && i % 2 == 0) {
                                    val ripple = (p - 0.82f) / 0.18f
                                    drawCircle(
                                        color = CyanGlow.copy(alpha = (1f - ripple) * 0.50f),
                                        radius = 2f + ripple * 10f,
                                        center = Offset(dropX - slant, h * 0.90f),
                                        style = Stroke(width = 1.2f)
                                    )
                                }
                            }

                            if (isThunder) {
                                val boltAlpha = if (flashActive) 0.95f else 0.25f
                                val bx = w * 0.76f
                                boltPath.reset()
                                boltPath.moveTo(bx, h * 0.08f)
                                boltPath.lineTo(bx - 10f, h * 0.44f)
                                boltPath.lineTo(bx + 4f, h * 0.48f)
                                boltPath.lineTo(bx - 14f, h * 0.88f)
                                drawPath(
                                    path = boltPath,
                                    color = Color(0xFFFDE047).copy(alpha = boltAlpha),
                                    style = Stroke(width = boltStrokePx, cap = StrokeCap.Round)
                                )
                            }
                        }

                        SkyParticleEffect.CLOUDS -> {
                            drawCircle(
                                brush = cloudHaloBrush,
                                radius = h * 0.78f,
                                center = cloudHaloPos
                            )

                            for (c in 0..3) {
                                val progress = (c * 0.25f + phase * (1 + (c % 2))) % 1f
                                val cx = (progress * 1.32f - 0.16f) * w
                                val cy = h * (0.42f + (c % 2) * 0.16f) + sin(phase * twoPi + c) * 3f
                                drawRealisticVolumetricCloud(
                                    centerX = cx,
                                    centerY = cy,
                                    baseRadius = h * (0.52f + (c % 2) * 0.12f),
                                    crestColor = if (visualSpec.isNight) Color(0xFFE2E8F0).copy(alpha = 0.42f) else Color.White.copy(alpha = 0.52f),
                                    bodyColor = if (visualSpec.isNight) Color(0xFF64748B).copy(alpha = 0.34f) else Color(0xFFE2E8F0).copy(alpha = 0.36f),
                                    shadowColor = Color(0xFF334155).copy(alpha = 0.32f),
                                    rimLightColor = if (visualSpec.isNight) Color(0xFFBAE6FD).copy(alpha = 0.36f) else Color(0xFFFEF3C7).copy(alpha = 0.42f)
                                )
                            }
                        }

                        SkyParticleEffect.SNOW, SkyParticleEffect.SNOW_STORM -> {
                            val isStorm = visualSpec.particleEffect == SkyParticleEffect.SNOW_STORM
                            val flakeCount = if (isStorm) 20 else 14
                            for (i in 0 until flakeCount) {
                                val speed = if (isStorm) (2.0f + (i % 2)) else 1.0f
                                val p = ((i * 0.09f) + phase * speed) % 1f
                                val sway = sin(p * twoPi + i) * (if (isStorm) 14f else 7f)
                                val windShift = if (isStorm) p * w * 0.18f else 0f
                                val fx = (((i.toFloat() / flakeCount) * w - windShift + sway) + w) % w
                                val fy = p * (h * 0.90f)
                                val r = 2.2f + (i % 3) * 1.1f

                                drawCircle(
                                    color = Color.White.copy(alpha = 0.85f),
                                    radius = r,
                                    center = Offset(fx, fy)
                                )
                                if (i % 2 == 0) {
                                    val arm = r * 1.6f
                                    drawLine(
                                        color = Color(0xFFE0F2FE).copy(alpha = 0.90f),
                                        start = Offset(fx - arm, fy),
                                        end = Offset(fx + arm, fy),
                                        strokeWidth = 1.1f,
                                        cap = StrokeCap.Round
                                    )
                                    drawLine(
                                        color = Color(0xFFE0F2FE).copy(alpha = 0.90f),
                                        start = Offset(fx, fy - arm),
                                        end = Offset(fx, fy + arm),
                                        strokeWidth = 1.1f,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }

                        SkyParticleEffect.FOG -> {
                            for (band in 0..3) {
                                val dir = if (band % 2 == 0) 1f else -1f
                                val swayX = dir * sin(phase * twoPi + band) * (w * 0.08f)
                                val by = h * (0.18f + band * 0.20f)
                                drawRoundRect(
                                    brush = fogRibbonBrush,
                                    topLeft = Offset(w * 0.08f + swayX, by),
                                    size = Size(w * 0.84f, fogBandHeightPx),
                                    cornerRadius = fogCorner
                                )
                            }
                        }

                        SkyParticleEffect.SUNRISE_DAWN, SkyParticleEffect.SUNSET_DUSK -> {
                            drawCircle(
                                brush = twilightSunBrush,
                                radius = h * 0.85f,
                                center = twilightSunCenter
                            )
                            for (c in 0..2) {
                                val progress = (0.18f + c * 0.33f + phase) % 1f
                                val cx = (progress * 1.30f - 0.15f) * w
                                drawRealisticVolumetricCloud(
                                    centerX = cx,
                                    centerY = h * (0.36f + (c % 2) * 0.18f),
                                    baseRadius = h * 0.48f,
                                    crestColor = Color(0xFFFDE68A).copy(alpha = 0.42f),
                                    bodyColor = (if (isDawn) Color(0xFFFDBA74) else Color(0xFFFB923C)).copy(alpha = 0.30f),
                                    shadowColor = (if (isDawn) Color(0xFF6B21A8) else Color(0xFF881337)).copy(alpha = 0.24f),
                                    rimLightColor = Color(0xFFFEF08A).copy(alpha = 0.48f)
                                )
                            }
                        }

                        SkyParticleEffect.STARFIELD -> {
                            val moonCenter = Offset(w * 0.16f, h * 0.48f)
                            drawCircle(
                                color = Color(0xFFFEF9C3).copy(alpha = 0.25f),
                                radius = h * 0.46f,
                                center = moonCenter
                            )
                            drawCircle(
                                color = Color(0xFFFEF08A).copy(alpha = 0.90f),
                                radius = h * 0.24f,
                                center = moonCenter
                            )
                            for (s in 0..11) {
                                val sx = ((s * 0.083f + 0.26f) % 0.94f) * w
                                val sy = ((s * 0.19f + 0.14f) % 0.78f) * h
                                val twinkle = 0.45f + 0.55f * sin(phase * twoPi * (1 + (s % 2)) + s)
                                drawCircle(
                                    color = if (s % 3 == 0) Color(0xFFFEF08A).copy(alpha = twinkle) else Color.White.copy(alpha = twinkle),
                                    radius = if (s % 4 == 0) 2.4f else 1.6f,
                                    center = Offset(sx, sy)
                                )
                            }
                            for (c in 0..2) {
                                val progress = (0.16f + c * 0.33f + phase) % 1f
                                val cx = (progress * 1.32f - 0.16f) * w
                                drawRealisticVolumetricCloud(
                                    centerX = cx,
                                    centerY = h * (0.40f + (c % 2) * 0.18f),
                                    baseRadius = h * 0.46f,
                                    crestColor = Color(0xFFE0F2FE).copy(alpha = 0.38f),
                                    bodyColor = Color(0xFF64748B).copy(alpha = 0.28f),
                                    shadowColor = Color(0xFF0F172A).copy(alpha = 0.38f),
                                    rimLightColor = Color(0xFFFEF9C3).copy(alpha = 0.34f)
                                )
                            }
                        }
                    }
                }
            }
    )
}

/**
 * Shared CompositionLocal phase ticker (`0f..1f`) so all visible weather icons animate at a locked
 * 60fps from a single coroutine ticker without spawning duplicate animation loops.
 */
val LocalSharedWeatherIconPhase = androidx.compose.runtime.staticCompositionLocalOf<State<Float>?> { null }

private val ICON_TWO_PI = (2.0 * PI).toFloat()
private val ICON_SUN_YELLOW = Color(0xFFFEF08A)
private val ICON_MOON_BLUE = Color(0xFF93C5FD)
private val ICON_STAR_ICE = Color(0xFFBAE6FD)
private val ICON_CLOUD_MIST = Color(0xFFCBD5E1)
private val ICON_SUNSET_ORANGE = Color(0xFFFB923C)
private val ICON_FOG_MIST = Color(0xFFE2E8F0)

private val SUN_RAY_COS_6 = FloatArray(6) { cos(Math.toRadians(it * 60.0)).toFloat() }
private val SUN_RAY_SIN_6 = FloatArray(6) { sin(Math.toRadians(it * 60.0)).toFloat() }
private val SUN_RAY_COS_8 = FloatArray(8) { cos(Math.toRadians(it * 45.0)).toFloat() }
private val SUN_RAY_SIN_8 = FloatArray(8) { sin(Math.toRadians(it * 45.0)).toFloat() }
private val SUN_RAY_COS_10 = FloatArray(10) { cos(Math.toRadians(it * 36.0)).toFloat() }
private val SUN_RAY_SIN_10 = FloatArray(10) { sin(Math.toRadians(it * 36.0)).toFloat() }

@Composable
fun ProvideSharedWeatherIconAnimation(
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val isResumed = rememberIsAppResumed()
    val pausedState = LocalWeatherAnimationsPaused.current
    val sharedPhaseState = remember { mutableStateOf(0f) }
    LaunchedEffect(isResumed, enabled, pausedState) {
        if (!isResumed || !enabled) return@LaunchedEffect
        val cycleDurationNs = 6400.0 * 1_000_000.0
        var wasPaused = false
        snapshotFlow { pausedState.value }.collectLatest { isPaused ->
            if (isPaused) {
                wasPaused = true
                return@collectLatest
            }
            if (wasPaused) {
                kotlinx.coroutines.delay(SCROLL_RESUME_HYSTERESIS_MS)
                wasPaused = false
            }
            // Frame-paced ~36fps shared master clock: silky-smooth icon motion with zero 120Hz GPU/CPU churn
            var lastTickNs = 0L
            var accumPhase = sharedPhaseState.value.toDouble()
            while (currentCoroutineContext().isActive) {
                androidx.compose.runtime.withFrameNanos { frameNs ->
                    if (lastTickNs == 0L) {
                        lastTickNs = frameNs
                    } else {
                        val deltaNs = frameNs - lastTickNs
                        if (deltaNs >= ICON_ANIMATION_FRAME_STEP_NS) {
                            accumPhase = (accumPhase + deltaNs / cycleDurationNs) % 1.0
                            sharedPhaseState.value = accumPhase.toFloat()
                            lastTickNs = frameNs
                        }
                    }
                }
            }
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalSharedWeatherIconPhase provides sharedPhaseState,
        content = content
    )
}

private fun DrawScope.drawFourPointStarSparkle(
    center: Offset,
    radius: Float,
    color: Color
) {
    val stroke = (radius * 0.44f).coerceAtLeast(1.1f)
    drawLine(
        color = color,
        start = Offset(center.x - radius, center.y),
        end = Offset(center.x + radius, center.y),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(center.x, center.y - radius),
        end = Offset(center.x, center.y + radius),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color.White.copy(alpha = (color.alpha * 0.95f).coerceIn(0f, 1f)),
        radius = (radius * 0.34f).coerceAtLeast(0.9f),
        center = center
    )
}

private fun DrawScope.drawWeatherIconBackdropEffects(
    visualSpec: WeatherVisualSpec,
    phase: Float,
    isHeroSize: Boolean
) {
    val twoPi = ICON_TWO_PI
    val sin1 = sin(phase * twoPi)
    val cos1 = cos(phase * twoPi)
    val sin2 = sin(phase * twoPi * 2f)
    val w = size.width
    val h = size.height
    val center = Offset(w / 2f, h / 2f)
    val baseR = size.minDimension / 2f

    when (visualSpec.particleEffect) {
        SkyParticleEffect.SUN_RAYS -> {
            // Warm breathing solar corona + rotating golden rays (precomputed trig lookup = 0 Math.toRadians per frame)
            val pulseR = baseR * (0.78f + 0.14f * sin2)
            drawCircle(
                color = AmberSol.copy(alpha = 0.24f + 0.10f * sin2),
                radius = pulseR,
                center = center
            )
            drawCircle(
                color = ICON_SUN_YELLOW.copy(alpha = 0.14f + 0.08f * cos1),
                radius = baseR * (0.94f + 0.06f * cos1),
                center = center
            )
            rotate(degrees = phase * 360f, pivot = center) {
                val cosTable = if (isHeroSize) SUN_RAY_COS_10 else SUN_RAY_COS_8
                val sinTable = if (isHeroSize) SUN_RAY_SIN_10 else SUN_RAY_SIN_8
                val rayStroke = if (isHeroSize) 1.8.dp.toPx() else 1.25.dp.toPx()
                val inner = baseR * 0.66f
                val longOuter = baseR * (0.94f + 0.05f * sin2)
                val shortOuter = baseR * (0.82f + 0.04f * cos1)
                val longColor = AmberSol.copy(alpha = 0.72f)
                val shortColor = ICON_SUN_YELLOW.copy(alpha = 0.56f)
                for (ray in cosTable.indices) {
                    val cosA = cosTable[ray]
                    val sinA = sinTable[ray]
                    val isLong = (ray and 1) == 0
                    val outer = if (isLong) longOuter else shortOuter
                    drawLine(
                        color = if (isLong) longColor else shortColor,
                        start = Offset(center.x + cosA * inner, center.y + sinA * inner),
                        end = Offset(center.x + cosA * outer, center.y + sinA * outer),
                        strokeWidth = rayStroke,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        SkyParticleEffect.CLOUDS -> {
            val isPartlyCloudy = visualSpec.code in 1..2
            if (isPartlyCloudy && !visualSpec.isNight) {
                val sunCenter = Offset(
                    center.x - baseR * 0.26f + sin1 * baseR * 0.08f,
                    center.y - baseR * 0.24f + cos1 * baseR * 0.05f
                )
                drawCircle(
                    color = AmberSol.copy(alpha = 0.30f + 0.12f * sin2),
                    radius = baseR * (0.46f + 0.06f * sin2),
                    center = sunCenter
                )
                rotate(degrees = phase * 360f, pivot = sunCenter) {
                    val rayStroke = if (isHeroSize) 1.4.dp.toPx() else 1.0.dp.toPx()
                    val inner = baseR * 0.30f
                    val outer = baseR * 0.48f
                    val rayColor = ICON_SUN_YELLOW.copy(alpha = 0.62f)
                    for (r in SUN_RAY_COS_6.indices) {
                        val cA = SUN_RAY_COS_6[r]
                        val sA = SUN_RAY_SIN_6[r]
                        drawLine(
                            color = rayColor,
                            start = Offset(sunCenter.x + cA * inner, sunCenter.y + sA * inner),
                            end = Offset(sunCenter.x + cA * outer, sunCenter.y + sA * outer),
                            strokeWidth = rayStroke,
                            cap = StrokeCap.Round
                        )
                    }
                }
            } else if (isPartlyCloudy && visualSpec.isNight) {
                val moonGlow = Offset(center.x + baseR * 0.24f, center.y - baseR * 0.24f)
                drawCircle(
                    color = Color(0xFF93C5FD).copy(alpha = 0.24f + 0.09f * sin2),
                    radius = baseR * 0.46f,
                    center = moonGlow
                )
                val starR = (baseR * 0.12f).coerceAtLeast(1.8f)
                drawFourPointStarSparkle(
                    center = Offset(w * 0.80f, h * 0.22f),
                    radius = starR,
                    color = Color(0xFFFEF08A).copy(alpha = 0.35f + 0.65f * abs(sin2))
                )
                drawFourPointStarSparkle(
                    center = Offset(w * 0.20f, h * 0.24f),
                    radius = starR * 0.78f,
                    color = CyanGlow.copy(alpha = 0.30f + 0.70f * abs(cos(phase * twoPi * 2f)))
                )
            } else {
                // Overcast cloud parallax mist aura
                drawCircle(
                    color = Color(0xFFCBD5E1).copy(alpha = 0.18f + 0.06f * sin2),
                    radius = baseR * 0.72f,
                    center = Offset(center.x - sin1 * baseR * 0.12f, center.y)
                )
            }
        }

        SkyParticleEffect.SUNRISE_DAWN, SkyParticleEffect.SUNSET_DUSK -> {
            val isSunset = visualSpec.particleEffect == SkyParticleEffect.SUNSET_DUSK
            val glowColor = if (isSunset) Color(0xFFFB923C) else AmberSol
            val secondary = if (isSunset) CoralWarmth else Color(0xFFFEF08A)
            drawCircle(
                color = glowColor.copy(alpha = 0.30f + 0.12f * sin2),
                radius = baseR * (0.74f + 0.10f * sin2),
                center = Offset(center.x, center.y + baseR * 0.10f)
            )
            drawLine(
                color = secondary.copy(alpha = 0.55f + 0.20f * abs(sin1)),
                start = Offset(w * 0.16f, h * 0.78f),
                end = Offset(w * 0.84f, h * 0.78f),
                strokeWidth = if (isHeroSize) 1.7.dp.toPx() else 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        SkyParticleEffect.STARFIELD -> {
            drawCircle(
                color = Color(0xFFBAE6FD).copy(alpha = 0.18f + 0.08f * sin2),
                radius = baseR * (0.74f + 0.06f * sin2),
                center = center
            )
            val s1Alpha = 0.30f + 0.70f * abs(sin2)
            val s2Alpha = 0.28f + 0.72f * abs(cos(phase * twoPi * 2f))
            val s3Alpha = 0.25f + 0.75f * abs(sin(phase * twoPi * 2f + 1.3f))
            val s4Alpha = 0.25f + 0.75f * abs(cos(phase * twoPi * 2f + 0.8f))
            val r1 = (baseR * 0.14f).coerceAtLeast(2.0f)
            val r2 = (baseR * 0.11f).coerceAtLeast(1.6f)
            drawFourPointStarSparkle(Offset(w * 0.78f, h * 0.22f), r1, Color(0xFFFEF08A).copy(alpha = s1Alpha))
            drawFourPointStarSparkle(Offset(w * 0.20f, h * 0.26f), r2, Color(0xFFBAE6FD).copy(alpha = s2Alpha))
            drawFourPointStarSparkle(Offset(w * 0.76f, h * 0.74f), r2 * 0.9f, Color.White.copy(alpha = s3Alpha))
            if (isHeroSize) {
                drawFourPointStarSparkle(Offset(w * 0.24f, h * 0.72f), r2 * 0.85f, Color(0xFFE0F2FE).copy(alpha = s4Alpha))
                // Occasional crisp shooting star streak across upper arc
                if (phase in 0.76f..0.90f) {
                    val t = (phase - 0.76f) / 0.14f
                    val sx = w * (0.22f + t * 0.54f)
                    val sy = h * (0.18f + t * 0.26f)
                    val tailAlpha = (1f - abs(t - 0.5f) * 2f).coerceIn(0f, 1f) * 0.85f
                    drawLine(
                        color = Color.White.copy(alpha = tailAlpha),
                        start = Offset(sx, sy),
                        end = Offset(sx - w * 0.14f, sy - h * 0.07f),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        SkyParticleEffect.THUNDER -> {
            val flashPrimary = phase in 0.12f..0.19f || phase in 0.60f..0.66f
            val flashEcho = phase in 0.21f..0.24f || phase in 0.68f..0.71f
            if (flashPrimary || flashEcho) {
                drawCircle(
                    color = Color(0xFFFEF08A).copy(alpha = if (flashPrimary) 0.42f else 0.22f),
                    radius = baseR * (if (flashPrimary) 0.96f else 0.82f),
                    center = center
                )
            } else {
                drawCircle(
                    color = VioletStorm.copy(alpha = 0.16f + 0.06f * abs(sin1)),
                    radius = baseR * 0.76f,
                    center = center
                )
            }
        }

        SkyParticleEffect.RAIN -> {
            drawCircle(
                color = CyanZephyr.copy(alpha = 0.15f + 0.06f * abs(sin1)),
                radius = baseR * 0.74f,
                center = center
            )
        }

        SkyParticleEffect.SNOW, SkyParticleEffect.SNOW_STORM -> {
            val isStorm = visualSpec.particleEffect == SkyParticleEffect.SNOW_STORM
            drawCircle(
                color = Color(0xFFBAE6FD).copy(alpha = (if (isStorm) 0.26f else 0.18f) + 0.06f * sin2),
                radius = baseR * (0.78f + 0.08f * sin2),
                center = center
            )
        }

        SkyParticleEffect.FOG -> {
            drawCircle(
                color = Color(0xFFCBD5E1).copy(alpha = 0.16f + 0.06f * abs(sin1)),
                radius = baseR * 0.72f,
                center = center
            )
        }
    }
}

private fun DrawScope.drawWeatherIconForegroundEffects(
    visualSpec: WeatherVisualSpec,
    phase: Float,
    isHeroSize: Boolean
) {
    val twoPi = (2.0 * PI).toFloat()
    val sin1 = sin(phase * twoPi)
    val cos1 = cos(phase * twoPi)
    val w = size.width
    val h = size.height
    val center = Offset(w / 2f, h / 2f)

    when (visualSpec.particleEffect) {
        SkyParticleEffect.RAIN, SkyParticleEffect.THUNDER -> {
            val isThunder = visualSpec.particleEffect == SkyParticleEffect.THUNDER
            val dropCount = if (isHeroSize) 5 else 4
            val dropStroke = (size.minDimension * if (isHeroSize) 0.048f else 0.056f).coerceAtLeast(1.35f)
            for (i in 0 until dropCount) {
                val speed = if (isThunder) 4f else 3f
                val p = (phase * speed + ICON_DROP_PHASES[i]) % 1f
                val startY = h * 0.56f + p * (h * 0.34f)
                val slant = if (isThunder) 0.09f else 0.06f
                val startX = center.x + ICON_DROP_OFFSETS_X[i] * w * 0.78f - p * (w * slant)
                val dropAlpha = (1f - abs(p - 0.5f) * 1.9f).coerceIn(0.18f, 0.96f)
                val endX = startX - w * (if (isThunder) 0.06f else 0.045f)
                val endY = startY + h * (if (isThunder) 0.14f else 0.12f)
                drawLine(
                    color = CyanGlow.copy(alpha = dropAlpha),
                    start = Offset(startX, startY),
                    end = Offset(endX, endY),
                    strokeWidth = dropStroke,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color.White.copy(alpha = dropAlpha * 0.9f),
                    radius = dropStroke * 0.52f,
                    center = Offset(endX, endY)
                )
            }
            // Crisp animated zigzag lightning bolt on flash beats
            if (isThunder && (phase in 0.12f..0.19f || phase in 0.21f..0.24f || phase in 0.60f..0.66f)) {
                val boltAlpha = if (phase in 0.21f..0.24f) 0.65f else 0.98f
                val boltStroke = (size.minDimension * 0.065f).coerceAtLeast(1.6f)
                val p1 = Offset(w * 0.54f, h * 0.50f)
                val p2 = Offset(w * 0.44f, h * 0.68f)
                val p3 = Offset(w * 0.56f, h * 0.68f)
                val p4 = Offset(w * 0.45f, h * 0.90f)
                drawLine(Color(0xFFFEF08A).copy(alpha = boltAlpha), p1, p2, boltStroke, StrokeCap.Round)
                drawLine(Color(0xFFFEF08A).copy(alpha = boltAlpha), p2, p3, boltStroke, StrokeCap.Round)
                drawLine(Color(0xFFFEF08A).copy(alpha = boltAlpha), p3, p4, boltStroke, StrokeCap.Round)
            }
        }

        SkyParticleEffect.SNOW, SkyParticleEffect.SNOW_STORM -> {
            val isStorm = visualSpec.particleEffect == SkyParticleEffect.SNOW_STORM
            val flakeCount = if (isHeroSize) 5 else 4
            val flakeRadius = (size.minDimension * if (isHeroSize) 0.052f else 0.058f).coerceAtLeast(1.5f)
            for (i in 0 until flakeCount) {
                val speed = if (isStorm) 3f else 2f
                val p = (phase * speed + ICON_FLAKE_PHASES[i]) % 1f
                val fy = h * 0.56f + p * (h * 0.34f)
                val swayAmp = if (isStorm) 0.085f else 0.06f
                val fx = center.x + ICON_FLAKE_OFFSETS_X[i] * w * 0.78f + sin(p * twoPi + i) * (w * swayAmp)
                val alpha = (1f - abs(p - 0.5f) * 1.85f).coerceIn(0.22f, 0.96f)
                if (isHeroSize && i % 2 == 0) {
                    drawFourPointStarSparkle(
                        center = Offset(fx, fy),
                        radius = flakeRadius * 1.35f,
                        color = Color.White.copy(alpha = alpha)
                    )
                } else {
                    drawCircle(
                        color = Color.White.copy(alpha = alpha),
                        radius = flakeRadius,
                        center = Offset(fx, fy)
                    )
                }
            }
        }

        SkyParticleEffect.FOG -> {
            val drift = sin1 * (w * 0.11f)
            val mistStroke = (size.minDimension * 0.058f).coerceAtLeast(1.45f)
            drawLine(
                color = Color(0xFFE2E8F0).copy(alpha = 0.56f + 0.18f * abs(sin1)),
                start = Offset(w * 0.14f + drift, h * 0.63f),
                end = Offset(w * 0.74f + drift, h * 0.63f),
                strokeWidth = mistStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = CyanGlow.copy(alpha = 0.48f + 0.18f * abs(cos1)),
                start = Offset(w * 0.26f - drift * 0.85f, h * 0.75f),
                end = Offset(w * 0.86f - drift * 0.85f, h * 0.75f),
                strokeWidth = mistStroke * 0.90f,
                cap = StrokeCap.Round
            )
            if (isHeroSize) {
                drawLine(
                    color = Color.White.copy(alpha = 0.40f + 0.16f * abs(sin1)),
                    start = Offset(w * 0.20f + drift * 0.65f, h * 0.86f),
                    end = Offset(w * 0.78f + drift * 0.65f, h * 0.86f),
                    strokeWidth = mistStroke * 0.80f,
                    cap = StrokeCap.Round
                )
            }
        }

        else -> Unit
    }
}

/**
 * Dynamic GPU-accelerated animated weather icon built around the classic crisp vector [WeatherIcons].
 * Renders smooth, condition-authentic animated weather effects (rotating sunbeams, falling raindrops,
 * flashing zigzag lightning, swaying snowflakes, twinkling 4-point stars, and gliding mist ribbons)
 * across BOTH compact list rows (10-Day, 24-Hour, Cities, Rain) and Hero badges using the single
 * shared [LocalSharedWeatherIconPhase] clock (zero per-icon coroutines, paused cleanly while scrolling).
 */
@Composable
fun AnimatedWeatherStatusIcon(
    visualSpec: WeatherVisualSpec,
    iconSize: Dp = 22.dp,
    contentDescription: String? = visualSpec.label,
    animateContinuous: Boolean = false,
    modifier: Modifier = Modifier
) {
    val sharedPhase = LocalSharedWeatherIconPhase.current
    val twoPi = (2.0 * PI).toFloat()
    val phaseStagger = remember(visualSpec.code, visualSpec.isNight, animateContinuous) {
        if (animateContinuous) 0f
        else ((visualSpec.code * 17 + if (visualSpec.isNight) 13 else 0) % 100) / 100f
    }

    val phaseState: State<Float>? = if (sharedPhase != null) {
        sharedPhase
    } else if (animateContinuous) {
        val isResumed = rememberIsAppResumed()
        val pausedState = LocalWeatherAnimationsPaused.current
        val localPhaseAnim = remember { Animatable(0f) }
        LaunchedEffect(isResumed, pausedState) {
            if (!isResumed) return@LaunchedEffect
            snapshotFlow { pausedState.value }.collectLatest { isPaused ->
                if (!isPaused) {
                    localPhaseAnim.runContinuousLinearCycle(cycleDurationMs = 6400)
                }
            }
        }
        localPhaseAnim.asState()
    } else {
        null
    }

    val containerScale = if (animateContinuous) 1.38f else 1.28f
    val hasForegroundEffects = visualSpec.particleEffect == SkyParticleEffect.RAIN ||
        visualSpec.particleEffect == SkyParticleEffect.THUNDER ||
        visualSpec.particleEffect == SkyParticleEffect.SNOW ||
        visualSpec.particleEffect == SkyParticleEffect.SNOW_STORM ||
        visualSpec.particleEffect == SkyParticleEffect.FOG

    // Single collapsed Box + drawWithContent eliminates extra child Box nodes & cuts per-icon draw overhead in half
    Box(
        modifier = modifier
            .size(iconSize * containerScale)
            .drawWithContent {
                val rawPhase = phaseState?.value
                if (rawPhase != null) {
                    val phase = (rawPhase + phaseStagger) % 1f
                    drawWeatherIconBackdropEffects(
                        visualSpec = visualSpec,
                        phase = phase,
                        isHeroSize = animateContinuous
                    )
                }
                drawContent()
                if (hasForegroundEffects && rawPhase != null) {
                    val phase = (rawPhase + phaseStagger) % 1f
                    drawWeatherIconForegroundEffects(
                        visualSpec = visualSpec,
                        phase = phase,
                        isHeroSize = animateContinuous
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = visualSpec.icon,
            contentDescription = contentDescription,
            tint = visualSpec.resolvedIconTint(),
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    val rawPhase = phaseState?.value ?: return@graphicsLayer
                    val phase = (rawPhase + phaseStagger) % 1f
                    val sin1 = sin(phase * twoPi)
                    val cos1 = cos(phase * twoPi)
                    val sin2 = sin(phase * twoPi * 2f)
                    val dpScale = density

                    when (visualSpec.particleEffect) {
                        SkyParticleEffect.SUN_RAYS -> {
                            rotationZ = phase * 360f
                            val s = 1f + 0.075f * sin2
                            scaleX = s
                            scaleY = s
                        }
                        SkyParticleEffect.STARFIELD -> {
                            rotationZ = sin1 * 8.0f
                            translationY = cos1 * 1.6f * dpScale
                            val s = 1f + 0.055f * sin2
                            scaleX = s
                            scaleY = s
                        }
                        SkyParticleEffect.RAIN -> {
                            rotationZ = sin1 * 3.8f
                            translationX = cos1 * 0.9f * dpScale
                            translationY = -1.6f * dpScale + sin2 * 1.5f * dpScale
                            val s = 1f + 0.03f * cos1
                            scaleX = s
                            scaleY = s
                        }
                        SkyParticleEffect.THUNDER -> {
                            val flash = phase in 0.12f..0.19f || phase in 0.60f..0.66f
                            rotationZ = if (flash) sin2 * 7.5f else sin1 * 3.0f
                            val s = if (flash) 1.13f else 1f + 0.04f * cos1
                            scaleX = s
                            scaleY = s
                            translationX = if (flash) sin2 * 1.4f * dpScale else cos1 * 0.8f * dpScale
                            translationY = -1.8f * dpScale + sin2 * 1.4f * dpScale
                        }
                        SkyParticleEffect.SNOW, SkyParticleEffect.SNOW_STORM -> {
                            rotationZ = sin1 * 6.5f
                            translationX = sin1 * 2.0f * dpScale
                            translationY = -1.4f * dpScale + cos1 * 1.5f * dpScale
                            val s = 1f + 0.04f * sin2
                            scaleX = s
                            scaleY = s
                        }
                        SkyParticleEffect.CLOUDS, SkyParticleEffect.FOG -> {
                            translationX = (sin1 * 2.3f + sin2 * 0.5f) * dpScale
                            translationY = cos1 * 1.3f * dpScale
                            val s = 1f + 0.035f * sin2
                            scaleX = s
                            scaleY = s
                        }
                        SkyParticleEffect.SUNRISE_DAWN, SkyParticleEffect.SUNSET_DUSK -> {
                            translationY = sin1 * 2.0f * dpScale
                            val s = 1f + 0.06f * cos1
                            scaleX = s
                            scaleY = s
                        }
                    }
                }
        )
    }
}

/**
 * Dynamic animated hero weather badge featuring a seamless orbiting glass ring with comet trail,
 * crystal-clear frosted medallion, full condition-authentic animated icon, and spring entrance.
 */
@Composable
fun LottieStyleWeatherHeroBadge(
    visualSpec: WeatherVisualSpec,
    triggerKey: Int,
    modifier: Modifier = Modifier
) {
    val entranceScale = remember { Animatable(1f) }

    LaunchedEffect(triggerKey) {
        if (triggerKey > 1) {
            entranceScale.snapTo(0.82f)
            entranceScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val sharedPhase = LocalSharedWeatherIconPhase.current
    val phaseState: State<Float> = if (sharedPhase != null) {
        sharedPhase
    } else {
        val isResumed = rememberIsAppResumed()
        val pausedState = LocalWeatherAnimationsPaused.current
        val localOrbitPhase = remember { Animatable(0f) }
        LaunchedEffect(isResumed, pausedState) {
            if (!isResumed) return@LaunchedEffect
            snapshotFlow { pausedState.value }.collectLatest { isPaused ->
                if (!isPaused) {
                    localOrbitPhase.runContinuousLinearCycle(cycleDurationMs = 6400)
                }
            }
        }
        localOrbitPhase.asState()
    }

    val orbitalDash = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 10f)) }

    Box(
        modifier = modifier
            .size(82.dp)
            .testTag("hero_weather_icon_badge"),
        contentAlignment = Alignment.Center
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseRadius = size.minDimension / 2f - 5.dp.toPx()
                    val dashedStroke = Stroke(width = 1.35.dp.toPx(), pathEffect = orbitalDash)
                    val cometStroke = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
                    val shimmerStroke = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round)
                    val rimStroke = Stroke(width = 1.4.dp.toPx())
                    val outerArcTopLeft = Offset(center.x - baseRadius * 0.92f, center.y - baseRadius * 0.92f)
                    val outerArcSize = Size(baseRadius * 1.84f, baseRadius * 1.84f)
                    val innerArcTopLeft = Offset(center.x - baseRadius * 0.83f, center.y - baseRadius * 0.83f)
                    val innerArcSize = Size(baseRadius * 1.66f, baseRadius * 1.66f)
                    val satGlowRadius = 5.8.dp.toPx()
                    val satCoreRadius = 2.6.dp.toPx()
                    val auraColor = visualSpec.iconTint.copy(alpha = 0.22f)
                    val ringColor = visualSpec.iconTint.copy(alpha = 0.44f)
                    val cometColor = visualSpec.iconTint.copy(alpha = 0.62f)
                    val satHaloColor = visualSpec.iconTint.copy(alpha = 0.36f)
                    val shimmerColor = Color.White.copy(alpha = 0.38f)
                    val medallionLight = Color.White.copy(alpha = 0.16f)
                    val medallionTint = com.example.ui.theme.GlassSurfaceTop.copy(alpha = 0.20f)
                    val medallionRim = visualSpec.iconTint.copy(alpha = 0.66f)

                    onDrawBehind {
                        val phase = phaseState.value
                        val orbitAngleDeg = phase * 360f
                        val auraPulse = 1.0f + 0.06f * sin(phase * ICON_TWO_PI * 2f)

                        // Soft breathing atmospheric aura
                        drawCircle(
                            color = auraColor,
                            center = center,
                            radius = baseRadius * 1.08f * auraPulse
                        )

                        // Full 360-degree seamless rotating dashed orbital ring + comet trail
                        rotate(degrees = orbitAngleDeg, pivot = center) {
                            drawCircle(
                                color = ringColor,
                                radius = baseRadius * 0.92f,
                                center = center,
                                style = dashedStroke
                            )
                            drawArc(
                                color = cometColor,
                                startAngle = -42f,
                                sweepAngle = 42f,
                                useCenter = false,
                                topLeft = outerArcTopLeft,
                                size = outerArcSize,
                                style = cometStroke
                            )
                        }

                        // Orbiting luminous satellite dot + soft glow halo
                        val satRad = phase * ICON_TWO_PI
                        val satCenter = Offset(
                            center.x + baseRadius * 0.92f * cos(satRad),
                            center.y + baseRadius * 0.92f * sin(satRad)
                        )
                        drawCircle(color = satHaloColor, radius = satGlowRadius, center = satCenter)
                        drawCircle(color = Color.White, radius = satCoreRadius, center = satCenter)

                        // Counter-rotating inner luminous glass shimmer ring
                        rotate(degrees = -orbitAngleDeg * 0.7f, pivot = center) {
                            drawArc(
                                color = shimmerColor,
                                startAngle = 0f,
                                sweepAngle = 115f,
                                useCenter = false,
                                topLeft = innerArcTopLeft,
                                size = innerArcSize,
                                style = shimmerStroke
                            )
                        }

                        // Crystal-clear transparent frosted glass medallion
                        drawCircle(color = medallionLight, radius = baseRadius * 0.76f, center = center)
                        drawCircle(color = medallionTint, radius = baseRadius * 0.76f, center = center)
                        drawCircle(color = medallionRim, radius = baseRadius * 0.76f, center = center, style = rimStroke)
                    }
                }
        )

        androidx.compose.runtime.CompositionLocalProvider(
            LocalSharedWeatherIconPhase provides phaseState
        ) {
            AnimatedWeatherStatusIcon(
                visualSpec = visualSpec,
                iconSize = 38.dp,
                contentDescription = visualSpec.label,
                animateContinuous = true,
                modifier = Modifier.graphicsLayer {
                    scaleX = entranceScale.value
                    scaleY = entranceScale.value
                }
            )
        }
    }
}

internal val RadarLayerMode.accentColor: Color
    get() = when (this) {
        RadarLayerMode.RAIN -> CyanZephyr
        RadarLayerMode.WIND -> EmeraldBreeze
        RadarLayerMode.CLOUDS -> Color(0xFFCBD5E1)
        RadarLayerMode.TEMP -> AmberSol
        RadarLayerMode.PRESSURE -> VioletStorm
        RadarLayerMode.HUMIDITY -> CyanGlow
    }

private class WindStreamline(
    val pointsX: FloatArray,
    val pointsY: FloatArray,
    val localSpeedKmh: Float,
    val phaseOffset: Float
)

/**
 * Integrates 16 smooth aerodynamic streamlines through the real 5x5 Open-Meteo (u, v) wind vector
 * field so wind flow visibly bends around real coastlines, islands, valleys, and ridges.
 */
private fun buildRealWindStreamlines(
    grid: com.example.util.WeatherMapGridField?,
    hourIndex: Int,
    fallbackDirDeg: Int,
    fallbackSpeedKmh: Double
): List<WindStreamline> {
    val fallbackRad = Math.toRadians(fallbackDirDeg.toDouble())
    val fallbackU = (-fallbackSpeedKmh * sin(fallbackRad)).toFloat()
    val fallbackV = (fallbackSpeedKmh * cos(fallbackRad)).toFloat()
    val steps = 11
    val stepLen = 0.044f
    val result = ArrayList<WindStreamline>(16)

    for (row in 0 until 4) {
        for (col in 0 until 4) {
            val idx = row * 4 + col
            val startX = 0.12f + col * 0.25f + (if (row % 2 == 1) 0.06f else -0.02f)
            val startY = 0.12f + row * 0.25f + (if (col % 2 == 1) 0.05f else -0.02f)
            val xs = FloatArray(steps)
            val ys = FloatArray(steps)
            var cx = startX.coerceIn(0.04f, 0.96f)
            var cy = startY.coerceIn(0.04f, 0.96f)
            var speedAccum = 0f

            for (s in 0 until steps) {
                xs[s] = cx
                ys[s] = cy
                val u = grid?.sampleWindU(hourIndex, cx, cy) ?: fallbackU
                val v = grid?.sampleWindV(hourIndex, cx, cy) ?: fallbackV
                val mag = kotlin.math.hypot(u.toDouble(), v.toDouble()).toFloat()
                speedAccum += mag
                val invMag = if (mag > 0.15f) 1f / mag else 0f
                val dx = if (invMag > 0f) u * invMag else -sin(fallbackRad).toFloat()
                val dy = if (invMag > 0f) v * invMag else cos(fallbackRad).toFloat()
                // RK2 midpoint step for smooth curved streamlines through the real vector field
                val midX = (cx + dx * stepLen * 0.5f).coerceIn(0.02f, 0.98f)
                val midY = (cy + dy * stepLen * 0.5f).coerceIn(0.02f, 0.98f)
                val uMid = grid?.sampleWindU(hourIndex, midX, midY) ?: u
                val vMid = grid?.sampleWindV(hourIndex, midX, midY) ?: v
                val midMag = kotlin.math.hypot(uMid.toDouble(), vMid.toDouble()).toFloat()
                val mx = if (midMag > 0.15f) uMid / midMag else dx
                val my = if (midMag > 0.15f) vMid / midMag else dy
                cx = (cx + mx * stepLen).coerceIn(0.02f, 0.98f)
                cy = (cy + my * stepLen).coerceIn(0.02f, 0.98f)
            }

            result.add(
                WindStreamline(
                    pointsX = xs,
                    pointsY = ys,
                    localSpeedKmh = (speedAccum / steps).coerceAtLeast(1f),
                    phaseOffset = ((idx * 37) % 100) / 100f
                )
            )
        }
    }
    return result
}

private val RADAR_VIGNETTE_BRUSH = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to Color(0xFF040D1B).copy(alpha = 0.42f),
        0.20f to Color.Transparent,
        0.78f to Color.Transparent,
        1.0f to Color(0xFF040D1B).copy(alpha = 0.54f)
    )
)
private val RADAR_RING_DASH = PathEffect.dashPathEffect(floatArrayOf(7f, 9f))

/**
 * Modern full-width rounded interactive weather radar map displaying live Dark/Satellite/Street
 * map tiles, real RainViewer Doppler precipitation, real EUMETSAT Meteosat IR satellite clouds,
 * real Open-Meteo 5x5 spatial precipitation/cloud/wind/temperature grids, real curved vector wind
 * streamlines, and smooth pinch-zoom / pan / double-tap controls.
 */
@Composable
fun LiveWeatherRadarCanvas(
    bundle: CityWeatherBundle,
    layerMode: RadarLayerMode,
    timelineIndex: Int,
    language: AppLanguage,
    showSatellitePhoto: Boolean = true,
    satelliteOnlyMode: Boolean = false,
    satelliteZoom: Int = 10,
    mapStyle: com.example.util.SatelliteMapStyle = com.example.util.SatelliteMapStyle.DARK_RADAR,
    liveRadarOverlayBitmap: ImageBitmap? = null,
    liveGridOverlayBitmap: ImageBitmap? = null,
    liveGridField: com.example.util.WeatherMapGridField? = null,
    units: com.example.model.WeatherUnits = com.example.model.WeatherUnits(),
    zoomScale: Float = 1f,
    panOffset: Offset = Offset.Zero,
    overlayOpacity: Float = 0.85f,
    showWindOverlay: Boolean = false,
    showRangeRings: Boolean = true,
    showStormTrack: Boolean = true,
    probedNormalizedPoint: Offset? = null,
    onTapMapPoint: ((Offset) -> Unit)? = null,
    onZoomPanChange: ((Float, Offset) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isResumed = rememberIsAppResumed()
    val pausedState = LocalWeatherAnimationsPaused.current
    val flowPhaseState = remember { mutableStateOf(0f) }
    LaunchedEffect(satelliteOnlyMode, isResumed, pausedState) {
        if (!isResumed || satelliteOnlyMode) return@LaunchedEffect
        val cycleDurationNs = 3200.0 * 1_000_000.0
        var wasPaused = false
        snapshotFlow { pausedState.value }.collectLatest { isPaused ->
            if (isPaused) {
                wasPaused = true
                return@collectLatest
            }
            if (wasPaused) {
                kotlinx.coroutines.delay(SCROLL_RESUME_HYSTERESIS_MS)
                wasPaused = false
            }
            var lastTickNs = 0L
            var accumPhase = flowPhaseState.value.toDouble()
            while (currentCoroutineContext().isActive) {
                androidx.compose.runtime.withFrameNanos { frameNs ->
                    if (lastTickNs == 0L) {
                        lastTickNs = frameNs
                    } else {
                        val deltaNs = frameNs - lastTickNs
                        if (deltaNs >= BACKGROUND_PARTICLE_FRAME_STEP_NS) {
                            accumPhase = (accumPhase + deltaNs / cycleDurationNs) % 1.0
                            flowPhaseState.value = accumPhase.toFloat()
                            lastTickNs = frameNs
                        }
                    }
                }
            }
        }
    }
    val currentScaleState = rememberUpdatedState(zoomScale)
    val currentPanState = rememberUpdatedState(panOffset)
    val latestOnTapMapPoint by rememberUpdatedState(onTapMapPoint)

    val liveBaseMapBitmap = if (showSatellitePhoto) {
        rememberTownSatelliteImageBitmap(
            latitude = bundle.latitude,
            longitude = bundle.longitude,
            zoom = satelliteZoom,
            mapStyle = mapStyle
        )
    } else {
        null
    }

    val selectedHour = bundle.hourly.getOrNull(timelineIndex) ?: bundle.hourly.firstOrNull()
    val windSpeed = selectedHour?.windSpeedKmh ?: bundle.current.windSpeedKmh
    val windDirDeg = selectedHour?.windDirectionDeg ?: bundle.current.windDirectionDeg
    val mapShape = remember { RoundedCornerShape(24.dp) }
    val shouldDrawWindStreamlines = layerMode == RadarLayerMode.WIND || showWindOverlay

    // Precompute real curved spatial wind streamlines ONCE per grid/hour change (0 per-frame allocations)
    val windStreamlines = remember(liveGridField, timelineIndex, windDirDeg, windSpeed, shouldDrawWindStreamlines) {
        if (shouldDrawWindStreamlines) {
            buildRealWindStreamlines(
                grid = liveGridField,
                hourIndex = timelineIndex,
                fallbackDirDeg = windDirDeg,
                fallbackSpeedKmh = windSpeed
            )
        } else {
            emptyList()
        }
    }

    // Real regional summary for H/L pressure markers and real storm-motion vector
    val regionalSummary = remember(liveGridField, timelineIndex) {
        liveGridField?.computeRegionalSummary(timelineIndex)
    }

    // Active real meteorological bitmap for the current layer (RainViewer Live Doppler OR Real Satellite IR / Open-Meteo 5x5 Grid)
    val activeWeatherOverlayBitmap: ImageBitmap? = when (layerMode) {
        RadarLayerMode.RAIN -> liveRadarOverlayBitmap ?: liveGridOverlayBitmap
        RadarLayerMode.CLOUDS -> liveGridOverlayBitmap
        RadarLayerMode.WIND -> liveGridOverlayBitmap
        RadarLayerMode.TEMP -> liveGridOverlayBitmap
        RadarLayerMode.PRESSURE -> liveGridOverlayBitmap
        RadarLayerMode.HUMIDITY -> liveGridOverlayBitmap
    }
    val baseLayerAlpha = when (layerMode) {
        RadarLayerMode.RAIN -> if (liveRadarOverlayBitmap != null) 0.88f else 0.84f
        RadarLayerMode.CLOUDS -> 0.88f
        RadarLayerMode.WIND -> 0.72f
        RadarLayerMode.TEMP -> 0.88f
        RadarLayerMode.PRESSURE -> 0.88f
        RadarLayerMode.HUMIDITY -> 0.86f
    }
    val activeOverlayAlpha = (baseLayerAlpha * (overlayOpacity / 0.85f)).coerceIn(0.28f, 1.0f)

    Box(
        modifier = modifier
            .clip(mapShape)
            .background(Color(0xFF071323))
            .then(
                if (onZoomPanChange != null || onTapMapPoint != null) {
                    Modifier
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { tapOffset ->
                                    val callback = latestOnTapMapPoint ?: return@detectTapGestures
                                    if (size.width <= 0 || size.height <= 0) return@detectTapGestures
                                    val scale = currentScaleState.value.coerceAtLeast(1f)
                                    val pan = currentPanState.value
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    // Invert graphicsLayer transform (centered scale + translation) back to [0..1] map coordinates
                                    val unscaledX = ((tapOffset.x - cx - pan.x) / scale) + cx
                                    val unscaledY = ((tapOffset.y - cy - pan.y) / scale) + cy
                                    val nx = (unscaledX / size.width.toFloat()).coerceIn(0.02f, 0.98f)
                                    val ny = (unscaledY / size.height.toFloat()).coerceIn(0.02f, 0.98f)
                                    callback(Offset(nx, ny))
                                },
                                onDoubleTap = { tapOffset ->
                                    val zoomCb = onZoomPanChange ?: return@detectTapGestures
                                    val curScale = currentScaleState.value
                                    val nextScale = when {
                                        curScale < 1.8f -> 2.2f
                                        curScale < 3.2f -> 3.6f
                                        else -> 1.0f
                                    }
                                    if (nextScale <= 1.01f) {
                                        zoomCb(1.0f, Offset.Zero)
                                    } else {
                                        val center = Offset(size.width / 2f, size.height / 2f)
                                        val maxPanX = (size.width / 2f) * (nextScale - 1f) * 0.85f
                                        val maxPanY = (size.height / 2f) * (nextScale - 1f) * 0.85f
                                        val focusShift = (center - tapOffset) * 0.50f
                                        val clampedPan = Offset(
                                            focusShift.x.coerceIn(-maxPanX, maxPanX),
                                            focusShift.y.coerceIn(-maxPanY, maxPanY)
                                        )
                                        zoomCb(nextScale, clampedPan)
                                    }
                                }
                            )
                        }
                        .then(
                            if (onZoomPanChange != null) {
                                Modifier.pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        do {
                                            val event = awaitPointerEvent()
                                            val pressedCount = event.changes.count { it.pressed }
                                            val curScale = currentScaleState.value
                                            val curPan = currentPanState.value
                                            if (pressedCount >= 2 || curScale > 1.02f) {
                                                val zoomChange = if (pressedCount >= 2) event.calculateZoom() else 1f
                                                val panChange = event.calculatePan()
                                                if (zoomChange != 1f || panChange != Offset.Zero) {
                                                    val nextScale = (curScale * zoomChange).coerceIn(1.0f, 4.5f)
                                                    if (nextScale <= 1.01f) {
                                                        onZoomPanChange(1.0f, Offset.Zero)
                                                    } else {
                                                        val maxPanX = (size.width / 2f) * (nextScale - 1f) * 0.85f
                                                        val maxPanY = (size.height / 2f) * (nextScale - 1f) * 0.85f
                                                        val rawPan = curPan + panChange
                                                        val clampedPan = Offset(
                                                            rawPan.x.coerceIn(-maxPanX, maxPanX),
                                                            rawPan.y.coerceIn(-maxPanY, maxPanY)
                                                        )
                                                        onZoomPanChange(nextScale, clampedPan)
                                                    }
                                                    event.changes.forEach { change ->
                                                        if (change.positionChanged()) change.consume()
                                                    }
                                                }
                                            }
                                        } while (event.changes.any { it.pressed })
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        // Zoomable / pannable map + real meteorological layer stack
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = panOffset.x
                    translationY = panOffset.y
                },
            contentAlignment = Alignment.Center
        ) {
            // 1. Live Web Mercator Base Map (Dark Radar, Satellite Hybrid, or Street Terrain)
            if (showSatellitePhoto) {
                if (liveBaseMapBitmap != null) {
                    Image(
                        bitmap = liveBaseMapBitmap,
                        contentDescription = "Weather radar map of ${bundle.cityName}",
                        contentScale = ContentScale.Crop,
                        alpha = if (mapStyle == com.example.util.SatelliteMapStyle.HYBRID_SATELLITE) 0.90f else 0.96f,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF08172B)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val step = size.minDimension / 6f
                            var x = step
                            while (x < size.width) {
                                drawLine(
                                    color = CyanZephyr.copy(alpha = 0.08f),
                                    start = Offset(x, 0f),
                                    end = Offset(x, size.height),
                                    strokeWidth = 1f
                                )
                                x += step
                            }
                            var y = step
                            while (y < size.height) {
                                drawLine(
                                    color = CyanZephyr.copy(alpha = 0.08f),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1f
                                )
                                y += step
                            }
                        }
                        Text(
                            text = if (language == AppLanguage.GREEK) {
                                "Φόρτωση χάρτη για ${bundle.cityName}…"
                            } else {
                                "Loading map for ${bundle.cityName}…"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = CyanGlow.copy(alpha = 0.85f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF061322).copy(alpha = 0.78f))
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // 2. Real Live Meteorological Map Layer (RainViewer Doppler / EUMETSAT IR Clouds / Open-Meteo 5x5 Gridded Rain, Clouds, Wind, Thermal, Pressure Isobars, Humidity)
            if (!satelliteOnlyMode && activeWeatherOverlayBitmap != null) {
                Image(
                    bitmap = activeWeatherOverlayBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = activeOverlayAlpha,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 3. Vector Overlay: Real Curved Wind Streamlines + Concentric Range Rings + Doppler Pulse + Storm Track + City Beacon + Tap Crosshair
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val ringStroke = Stroke(width = 1.dp.toPx(), pathEffect = RADAR_RING_DASH)
                        val outerRingStroke = Stroke(width = 0.85.dp.toPx(), pathEffect = RADAR_RING_DASH)
                        val pulseStroke = Stroke(width = 1.6.dp.toPx())
                        val windBaseStroke = 1.35.dp.toPx()
                        val windParcelStroke = 2.15.dp.toPx()
                        val windDotR = 2.2.dp.toPx()
                        val pinOuterR = 14.dp.toPx()
                        val pinWhiteR = 6.dp.toPx()
                        val pinCoreR = 3.5.dp.toPx()
                        val probeOuterR = 13.dp.toPx()
                        val probeInnerR = 4.dp.toPx()
                        val probeStroke = Stroke(width = 1.6.dp.toPx())
                        val arrowStroke = 2.dp.toPx()

                        onDrawBehind {
                            val w = size.width
                            val h = size.height
                            val center = Offset(w / 2f, h / 2f)
                            val radiusRef = size.minDimension * 0.44f
                            val flowPhase = flowPhaseState.value

                            // Subtle edge vignette for crisp contrast with floating glass controls
                            drawRect(brush = RADAR_VIGNETTE_BRUSH)

                            // Real spatially-varying curved wind streamlines (on Wind layer OR stacked over any layer)
                            if (!satelliteOnlyMode && shouldDrawWindStreamlines && windStreamlines.isNotEmpty()) {
                                val overlayDim = if (layerMode == RadarLayerMode.WIND) 1.0f else 0.72f
                                for (idx in windStreamlines.indices) {
                                    val stream = windStreamlines[idx]
                                    val xs = stream.pointsX
                                    val ys = stream.pointsY
                                    val count = xs.size
                                    if (count < 2) continue

                                    val speedColor = when {
                                        stream.localSpeedKmh >= 50f -> CoralWarmth
                                        stream.localSpeedKmh >= 30f -> AmberSol
                                        stream.localSpeedKmh >= 16f -> EmeraldBreeze
                                        else -> CyanGlow
                                    }
                                    val pathColor = speedColor.copy(alpha = 0.36f * overlayDim)
                                    for (s in 0 until count - 1) {
                                        drawLine(
                                            color = pathColor,
                                            start = Offset(xs[s] * w, ys[s] * h),
                                            end = Offset(xs[s + 1] * w, ys[s + 1] * h),
                                            strokeWidth = windBaseStroke,
                                            cap = StrokeCap.Round
                                        )
                                    }

                                    val speedMult = (0.75f + stream.localSpeedKmh / 35f).coerceIn(0.75f, 2.2f)
                                    for (k in 0..1) {
                                        val t = (flowPhase * speedMult + stream.phaseOffset + k * 0.5f) % 1f
                                        val exactIdx = t * (count - 1)
                                        val seg = exactIdx.toInt().coerceIn(0, count - 2)
                                        val frac = exactIdx - seg
                                        val px = (xs[seg] + (xs[seg + 1] - xs[seg]) * frac) * w
                                        val py = (ys[seg] + (ys[seg + 1] - ys[seg]) * frac) * h

                                        val tailT = (t - 0.16f).coerceAtLeast(0f)
                                        val tailExact = tailT * (count - 1)
                                        val tailSeg = tailExact.toInt().coerceIn(0, count - 2)
                                        val tailFrac = tailExact - tailSeg
                                        val tx = (xs[tailSeg] + (xs[tailSeg + 1] - xs[tailSeg]) * tailFrac) * w
                                        val ty = (ys[tailSeg] + (ys[tailSeg + 1] - ys[tailSeg]) * tailFrac) * h

                                        val edgeFade = sin(t * PI.toFloat()).coerceIn(0f, 1f)
                                        drawLine(
                                            color = Color(0xFFE0F2FE).copy(alpha = 0.84f * edgeFade * overlayDim),
                                            start = Offset(tx, ty),
                                            end = Offset(px, py),
                                            strokeWidth = windParcelStroke,
                                            cap = StrokeCap.Round
                                        )
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.94f * edgeFade * overlayDim),
                                            radius = windDotR,
                                            center = Offset(px, py)
                                        )
                                    }
                                }
                            }

                            // Authentic concentric Doppler meteorological range rings + N/E/S/W azimuth hairs
                            if (showRangeRings) {
                                val innerR = radiusRef * 0.44f
                                val outerR = radiusRef * 0.86f
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.22f),
                                    radius = innerR,
                                    center = center,
                                    style = ringStroke
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.14f),
                                    radius = outerR,
                                    center = center,
                                    style = outerRingStroke
                                )
                                // Crisp short N/E/S/W compass ticks on outer range ring
                                val tickLen = 6.dp.toPx()
                                val tickColor = CyanGlow.copy(alpha = 0.42f)
                                drawLine(tickColor, Offset(center.x, center.y - outerR - tickLen), Offset(center.x, center.y - outerR + 2f), 1.4.dp.toPx())
                                drawLine(tickColor, Offset(center.x, center.y + outerR - 2f), Offset(center.x, center.y + outerR + tickLen), 1.2.dp.toPx())
                                drawLine(tickColor, Offset(center.x - outerR - tickLen, center.y), Offset(center.x - outerR + 2f, center.y), 1.2.dp.toPx())
                                drawLine(tickColor, Offset(center.x + outerR - 2f, center.y), Offset(center.x + outerR + tickLen, center.y), 1.2.dp.toPx())

                                // Subtle expanding Doppler scan pulse on Live Precipitation
                                if (!satelliteOnlyMode && layerMode == RadarLayerMode.RAIN) {
                                    val pulseR = radiusRef * (0.12f + flowPhase * 0.78f)
                                    val pulseAlpha = ((1f - flowPhase) * 0.26f).coerceIn(0f, 0.26f)
                                    drawCircle(
                                        color = CyanZephyr.copy(alpha = pulseAlpha),
                                        radius = pulseR,
                                        center = center,
                                        style = pulseStroke
                                    )
                                }
                            }

                            // Real Storm Cell Drift Arrow computed from actual steering wind vector
                            if (!satelliteOnlyMode && showStormTrack && (layerMode == RadarLayerMode.RAIN || layerMode == RadarLayerMode.CLOUDS) && windSpeed >= 5.0) {
                                // Wind FROM windDirDeg -> Storm drifts TOWARD (windDirDeg + 180)
                                val driftRad = Math.toRadians(((windDirDeg + 180) % 360).toDouble())
                                val dx = sin(driftRad).toFloat()
                                val dy = (-cos(driftRad)).toFloat()
                                val arrowLen = (radiusRef * (0.28f + (windSpeed.toFloat() / 90f).coerceIn(0f, 0.22f)))
                                val startPt = Offset(center.x + dx * (pinOuterR + 4f), center.y + dy * (pinOuterR + 4f))
                                val endPt = Offset(center.x + dx * arrowLen, center.y + dy * arrowLen)
                                drawLine(
                                    color = AmberSol.copy(alpha = 0.88f),
                                    start = startPt,
                                    end = endPt,
                                    strokeWidth = arrowStroke,
                                    cap = StrokeCap.Round
                                )
                                // Crisp arrowhead wings
                                val headSize = 7.dp.toPx()
                                val leftRad = driftRad + Math.toRadians(148.0)
                                val rightRad = driftRad - Math.toRadians(148.0)
                                drawLine(
                                    color = AmberSol,
                                    start = endPt,
                                    end = Offset(endPt.x + sin(leftRad).toFloat() * headSize, endPt.y - cos(leftRad).toFloat() * headSize),
                                    strokeWidth = arrowStroke,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = AmberSol,
                                    start = endPt,
                                    end = Offset(endPt.x + sin(rightRad).toFloat() * headSize, endPt.y - cos(rightRad).toFloat() * headSize),
                                    strokeWidth = arrowStroke,
                                    cap = StrokeCap.Round
                                )
                            }

                            // Crisp pulsing center city location pin
                            val beaconPulse = 0.88f + 0.12f * sin(flowPhase * ICON_TWO_PI)
                            drawCircle(
                                color = layerMode.accentColor.copy(alpha = 0.30f),
                                radius = pinOuterR * beaconPulse,
                                center = center
                            )
                            drawCircle(
                                color = Color.White,
                                radius = pinWhiteR,
                                center = center
                            )
                            drawCircle(
                                color = layerMode.accentColor,
                                radius = pinCoreR,
                                center = center
                            )

                            // Interactive Tap-to-Probe Target Crosshair Pin
                            if (probedNormalizedPoint != null) {
                                val probePt = Offset(
                                    probedNormalizedPoint.x.coerceIn(0.02f, 0.98f) * w,
                                    probedNormalizedPoint.y.coerceIn(0.02f, 0.98f) * h
                                )
                                // Dashed bearing line from city center to probed spot
                                drawLine(
                                    color = AmberSol.copy(alpha = 0.55f),
                                    start = center,
                                    end = probePt,
                                    strokeWidth = 1.2.dp.toPx(),
                                    pathEffect = RADAR_RING_DASH
                                )
                                drawCircle(
                                    color = AmberSol.copy(alpha = 0.24f),
                                    radius = probeOuterR,
                                    center = probePt
                                )
                                drawCircle(
                                    color = AmberSol,
                                    radius = probeOuterR * 0.72f,
                                    center = probePt,
                                    style = probeStroke
                                )
                                // Crosshair ticks
                                val arm = probeOuterR * 1.05f
                                val gap = probeInnerR * 1.45f
                                drawLine(Color.White, Offset(probePt.x - arm, probePt.y), Offset(probePt.x - gap, probePt.y), 1.3.dp.toPx())
                                drawLine(Color.White, Offset(probePt.x + gap, probePt.y), Offset(probePt.x + arm, probePt.y), 1.3.dp.toPx())
                                drawLine(Color.White, Offset(probePt.x, probePt.y - arm), Offset(probePt.x, probePt.y - gap), 1.3.dp.toPx())
                                drawLine(Color.White, Offset(probePt.x, probePt.y + gap), Offset(probePt.x, probePt.y + arm), 1.3.dp.toPx())
                                drawCircle(
                                    color = Color.White,
                                    radius = probeInnerR,
                                    center = probePt
                                )
                            }
                        }
                    }
            )
        }

        // 4. Real Regional Probes kept unscaled outside graphicsLayer for razor sharpness
        if (!satelliteOnlyMode && liveGridField != null && zoomScale <= 1.6f) {
            when (layerMode) {
                RadarLayerMode.TEMP -> {
                    val nwTemp = remember(liveGridField, timelineIndex, units) {
                        units.formatTemp(liveGridField.sampleTempC(timelineIndex, 0.22f, 0.24f).toDouble(), includeUnit = false)
                    }
                    val neTemp = remember(liveGridField, timelineIndex, units) {
                        units.formatTemp(liveGridField.sampleTempC(timelineIndex, 0.78f, 0.24f).toDouble(), includeUnit = false)
                    }
                    val swTemp = remember(liveGridField, timelineIndex, units) {
                        units.formatTemp(liveGridField.sampleTempC(timelineIndex, 0.22f, 0.74f).toDouble(), includeUnit = false)
                    }
                    val seTemp = remember(liveGridField, timelineIndex, units) {
                        units.formatTemp(liveGridField.sampleTempC(timelineIndex, 0.78f, 0.74f).toDouble(), includeUnit = false)
                    }
                    RadarMapProbeChip(label = nwTemp, modifier = Modifier.align(Alignment.TopStart).padding(start = 24.dp, top = 56.dp))
                    RadarMapProbeChip(label = neTemp, modifier = Modifier.align(Alignment.TopEnd).padding(end = 24.dp, top = 56.dp))
                    RadarMapProbeChip(label = swTemp, modifier = Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 60.dp))
                    RadarMapProbeChip(label = seTemp, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 62.dp, bottom = 60.dp))
                }

                RadarLayerMode.HUMIDITY -> {
                    val nwRh = remember(liveGridField, timelineIndex) { "${liveGridField.sampleHumidity(timelineIndex, 0.22f, 0.24f).roundToInt()}%" }
                    val neRh = remember(liveGridField, timelineIndex) { "${liveGridField.sampleHumidity(timelineIndex, 0.78f, 0.24f).roundToInt()}%" }
                    val swRh = remember(liveGridField, timelineIndex) { "${liveGridField.sampleHumidity(timelineIndex, 0.22f, 0.74f).roundToInt()}%" }
                    val seRh = remember(liveGridField, timelineIndex) { "${liveGridField.sampleHumidity(timelineIndex, 0.78f, 0.74f).roundToInt()}%" }
                    RadarMapProbeChip(label = nwRh, modifier = Modifier.align(Alignment.TopStart).padding(start = 24.dp, top = 56.dp))
                    RadarMapProbeChip(label = neRh, modifier = Modifier.align(Alignment.TopEnd).padding(end = 24.dp, top = 56.dp))
                    RadarMapProbeChip(label = swRh, modifier = Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 60.dp))
                    RadarMapProbeChip(label = seRh, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 62.dp, bottom = 60.dp))
                }

                RadarLayerMode.PRESSURE -> {
                    if (regionalSummary != null) {
                        val highLabel = "H ${units.formatPressure(regionalSummary.maxPressureHpa)}"
                        val lowLabel = "L ${units.formatPressure(regionalSummary.minPressureHpa)}"
                        RadarPressureSystemBadge(
                            letter = "H",
                            caption = units.formatPressure(regionalSummary.maxPressureHpa),
                            accent = AmberSol,
                            modifier = Modifier.align(Alignment.TopStart).padding(start = 22.dp, top = 58.dp)
                        )
                        RadarPressureSystemBadge(
                            letter = "L",
                            caption = units.formatPressure(regionalSummary.minPressureHpa),
                            accent = VioletStorm,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 60.dp, bottom = 62.dp)
                        )
                        // Avoid unused warning while keeping crisp readability
                        if (highLabel.isEmpty() && lowLabel.isEmpty()) Unit
                    }
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun RadarPressureSystemBadge(
    letter: String,
    caption: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.layout.Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF061322).copy(alpha = 0.80f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Black,
            color = accent
        )
        Text(
            text = caption,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
private fun RadarMapProbeChip(
    label: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.ExtraBold,
        color = Color.White,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF061322).copy(alpha = 0.68f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
fun InteractiveHourlyCurveChart(
    hourly: List<HourlyForecastItem>,
    mode: HourlyChartMode,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = remember(hourly) { hourly.take(24) }
    if (items.isEmpty()) return

    val values = remember(items, mode) {
        items.map { item ->
            when (mode) {
                HourlyChartMode.TEMPERATURE -> item.tempC.toFloat()
                HourlyChartMode.PRECIPITATION -> item.precipProbability.toFloat()
                HourlyChartMode.WIND_UV -> item.windSpeedKmh.toFloat()
            }
        }
    }
    val secondaryValues = remember(items, mode) {
        items.map { item ->
            when (mode) {
                HourlyChartMode.TEMPERATURE -> item.feelsLikeC.toFloat()
                HourlyChartMode.PRECIPITATION -> (item.precipMm * 10f).toFloat()
                HourlyChartMode.WIND_UV -> (item.uvIndex * 4f).toFloat()
            }
        }
    }

    val minVal = remember(values) { (values.minOrNull() ?: 0f) - 2f }
    val maxVal = remember(values) { (values.maxOrNull() ?: 30f) + 2f }
    val span = remember(minVal, maxVal) { (maxVal - minVal).coerceAtLeast(4f) }

    val lineColor = when (mode) {
        HourlyChartMode.TEMPERATURE -> AmberSol
        HourlyChartMode.PRECIPITATION -> CyanZephyr
        HourlyChartMode.WIND_UV -> EmeraldBreeze
    }

    val gridDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f)) }
    val secDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) }
    val activeDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) }
    val secPath = remember { Path() }
    val curvePath = remember { Path() }
    val fillPath = remember { Path() }
    val fillBrush = remember(lineColor) {
        Brush.verticalGradient(
            colors = listOf(
                lineColor.copy(alpha = 0.35f),
                lineColor.copy(alpha = 0.03f)
            )
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(155.dp)
            .pointerInput(items.size) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val idx = (fraction * (items.size - 1)).roundToInt().coerceIn(0, items.size - 1)
                    onSelectIndex(idx)
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val padTop = 22f
        val padBottom = 24f
        val usableH = (h - padTop - padBottom).coerceAtLeast(10f)
        val stepX = if (items.size > 1) w / (items.size - 1) else w

        for (g in 0..2) {
            val gy = padTop + usableH * (g / 2f)
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(0f, gy),
                end = Offset(w, gy),
                strokeWidth = 1.dp.toPx(),
                pathEffect = gridDashEffect
            )
        }

        if (mode != HourlyChartMode.PRECIPITATION && secondaryValues.size == items.size) {
            secPath.reset()
            secondaryValues.forEachIndexed { idx, v ->
                val x = idx * stepX
                val normalized = ((v - minVal) / span).coerceIn(0f, 1f)
                val y = padTop + usableH * (1f - normalized)
                if (idx == 0) secPath.moveTo(x, y) else secPath.lineTo(x, y)
            }
            drawPath(
                path = secPath,
                color = Color.White.copy(alpha = 0.30f),
                style = Stroke(
                    width = 1.8.dp.toPx(),
                    pathEffect = secDashEffect
                )
            )
        }

        curvePath.reset()
        fillPath.reset()
        var prevX = 0f
        var prevY = 0f
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val normalized = ((v - minVal) / span).coerceIn(0f, 1f)
            val y = padTop + usableH * (1f - normalized)
            if (idx == 0) {
                curvePath.moveTo(x, y)
                fillPath.moveTo(x, h - padBottom)
                fillPath.lineTo(x, y)
            } else {
                val cx = (prevX + x) / 2f
                curvePath.cubicTo(cx, prevY, cx, y, x, y)
                fillPath.cubicTo(cx, prevY, cx, y, x, y)
            }
            prevX = x
            prevY = y
        }
        fillPath.lineTo(prevX, h - padBottom)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = fillBrush
        )

        drawPath(
            path = curvePath,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        val safeSelected = selectedIndex.coerceIn(0, values.lastIndex)
        val activeX = safeSelected * stepX
        val activeNorm = ((values[safeSelected] - minVal) / span).coerceIn(0f, 1f)
        val activeY = padTop + usableH * (1f - activeNorm)
        val activePoint = Offset(activeX, activeY)

        drawLine(
            color = Color.White.copy(alpha = 0.45f),
            start = Offset(activePoint.x, padTop * 0.4f),
            end = Offset(activePoint.x, h - padBottom),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = activeDashEffect
        )

        drawCircle(
            color = lineColor.copy(alpha = 0.32f),
            radius = 11.dp.toPx(),
            center = activePoint
        )
        drawCircle(
            color = Color.White,
            radius = 5.5.dp.toPx(),
            center = activePoint
        )
        drawCircle(
            color = lineColor,
            radius = 3.5.dp.toPx(),
            center = activePoint
        )
    }
}

@Composable
fun TenDayRangeBar(
    dayMinC: Double,
    dayMaxC: Double,
    overallMinC: Double,
    overallMaxC: Double,
    currentTempC: Double? = null,
    modifier: Modifier = Modifier
) {
    val totalSpan = (overallMaxC - overallMinC).coerceAtLeast(1.0)
    val targetStart = ((dayMinC - overallMinC) / totalSpan).toFloat().coerceIn(0f, 0.94f)
    val targetEnd = ((dayMaxC - overallMinC) / totalSpan).toFloat().coerceIn((targetStart + 0.06f).coerceAtMost(1f), 1f)
    // Read animated states strictly inside Canvas draw phase -> ZERO recompositions while bars settle
    val startFractionState = androidx.compose.animation.core.animateFloatAsState(
        targetValue = targetStart,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "ten_day_bar_start"
    )
    val endFractionState = androidx.compose.animation.core.animateFloatAsState(
        targetValue = targetEnd,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "ten_day_bar_end"
    )
    // Only Today's row (with currentTempC) subscribes to the live shared animation clock
    val sharedPhase = if (currentTempC != null) LocalSharedWeatherIconPhase.current else null
    val rangeBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(CyanZephyr, EmeraldBreeze, AmberSol, CoralWarmth)
        )
    }

    Canvas(modifier = modifier.height(10.dp)) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val barH = 7.dp.toPx()
        val barTop = (h - barH) / 2f
        val radius = CornerRadius(barH / 2f, barH / 2f)
        val startFraction = startFractionState.value
        val endFraction = endFractionState.value

        // Translucent frosted track
        drawRoundRect(
            color = Color.White.copy(alpha = 0.18f),
            topLeft = Offset(0f, barTop),
            size = Size(w, barH),
            cornerRadius = radius
        )

        val barStart = w * startFraction
        val barWidth = (w * (endFraction - startFraction)).coerceAtLeast(barH)

        // Subtle ambient thermal glow under the active temperature capsule
        drawRoundRect(
            brush = rangeBrush,
            topLeft = Offset((barStart - 1.dp.toPx()).coerceAtLeast(0f), (barTop - 1.5.dp.toPx()).coerceAtLeast(0f)),
            size = Size((barWidth + 2.dp.toPx()).coerceAtMost(w), barH + 3.dp.toPx()),
            cornerRadius = CornerRadius((barH + 3.dp.toPx()) / 2f, (barH + 3.dp.toPx()) / 2f),
            alpha = 0.28f
        )

        drawRoundRect(
            brush = rangeBrush,
            topLeft = Offset(barStart, barTop),
            size = Size(barWidth, barH),
            cornerRadius = radius
        )

        // Top specular glass highlight inside the thermal bar
        drawRoundRect(
            color = Color.White.copy(alpha = 0.36f),
            topLeft = Offset(barStart + 2.dp.toPx(), barTop + 1.dp.toPx()),
            size = Size((barWidth - 4.dp.toPx()).coerceAtLeast(2f), 1.6.dp.toPx()),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
        )

        if (currentTempC != null) {
            val dotFrac = ((currentTempC - overallMinC) / totalSpan).toFloat().coerceIn(0f, 1f)
            val minDotX = barH / 2f
            val maxDotX = (w - barH / 2f).coerceAtLeast(minDotX)
            val dotX = (w * dotFrac).coerceIn(minDotX, maxDotX)
            val p = sharedPhase?.value ?: 0f
            val pulse = 1.0f + 0.18f * sin(p * ICON_TWO_PI * 2f)
            drawCircle(
                color = CyanGlow.copy(alpha = 0.42f),
                radius = barH * 0.96f * pulse,
                center = Offset(dotX, h / 2f)
            )
            drawCircle(
                color = CyanZephyr.copy(alpha = 0.72f),
                radius = barH * 0.68f,
                center = Offset(dotX, h / 2f)
            )
            drawCircle(
                color = Color.White,
                radius = barH * 0.44f,
                center = Offset(dotX, h / 2f)
            )
        }
    }
}

@Composable
fun WindCompassCanvas(
    windDirectionDeg: Int,
    modifier: Modifier = Modifier
) {
    val arrowHead = remember { Path() }
    Box(
        modifier = modifier.size(136.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 8.dp.toPx()

            drawCircle(
                color = Color.White.copy(alpha = 0.12f),
                radius = radius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            for (deg in 0 until 360 step 15) {
                val rad = Math.toRadians((deg - 90).toDouble())
                val isCardinal = deg % 90 == 0
                val innerR = if (isCardinal) radius - 10.dp.toPx() else radius - 5.dp.toPx()
                val sx = center.x + (innerR * cos(rad)).toFloat()
                val sy = center.y + (innerR * sin(rad)).toFloat()
                val ex = center.x + (radius * cos(rad)).toFloat()
                val ey = center.y + (radius * sin(rad)).toFloat()
                drawLine(
                    color = if (deg == 0) CoralWarmth else Color.White.copy(alpha = if (isCardinal) 0.65f else 0.25f),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = if (isCardinal) 2.5.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            rotate(degrees = windDirectionDeg.toFloat(), pivot = center) {
                val tipY = center.y - radius * 0.72f
                val tailY = center.y + radius * 0.62f
                drawLine(
                    color = CyanZephyr,
                    start = Offset(center.x, tailY),
                    end = Offset(center.x, tipY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                arrowHead.reset()
                arrowHead.moveTo(center.x, tipY - 4.dp.toPx())
                arrowHead.lineTo(center.x - 6.dp.toPx(), tipY + 10.dp.toPx())
                arrowHead.lineTo(center.x + 6.dp.toPx(), tipY + 10.dp.toPx())
                arrowHead.close()
                drawPath(path = arrowHead, color = CyanZephyr)
            }

            drawCircle(
                color = Color(0xFF0B192C),
                radius = 18.dp.toPx(),
                center = center
            )
            drawCircle(
                color = CyanZephyr.copy(alpha = 0.5f),
                radius = 18.dp.toPx(),
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}

@Composable
fun SolarHorizonCanvas(
    sunProgress: Float,
    isDay: Boolean,
    moonPhaseFraction: Float = 0.5f,
    moonProgress: Float = 0.72f,
    isMoonAboveHorizon: Boolean = !isDay,
    modifier: Modifier = Modifier
) {
    val horizonDash = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 7f)) }
    val altitudeDash = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 5f)) }
    val moonArcDash = remember { PathEffect.dashPathEffect(floatArrayOf(4f, 6f)) }
    val fullArc = remember { Path() }
    val activeArc = remember { Path() }
    val moonArcPath = remember { Path() }
    val filledAreaPath = remember { Path() }
    val mountainPath = remember { Path() }
    val moonClipPath = remember { Path() }
    val activeArcBrush = remember(isDay) {
        if (isDay) {
            Brush.horizontalGradient(listOf(AmberSol, Color(0xFFFB923C), CoralWarmth))
        } else {
            Brush.horizontalGradient(listOf(CyanZephyr, Color(0xFFC4B5FD), Color(0xFFE2E8F0)))
        }
    }
    val daylightFillBrush = remember(isDay) {
        if (isDay) {
            Brush.verticalGradient(
                colors = listOf(
                    AmberSol.copy(alpha = 0.28f),
                    Color(0xFFFB923C).copy(alpha = 0.12f),
                    Color.Transparent
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFC4B5FD).copy(alpha = 0.22f),
                    CyanZephyr.copy(alpha = 0.08f),
                    Color.Transparent
                )
            )
        }
    }
    val mountainBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1E3A5F).copy(alpha = 0.55f),
                Color(0xFF071222).copy(alpha = 0.90f)
            )
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(132.dp)
    ) {
        val w = size.width
        val h = size.height
        val horizonY = h * 0.78f
        val leftX = 22.dp.toPx()
        val rightX = w - 22.dp.toPx()
        val arcWidth = (rightX - leftX).coerceAtLeast(10f)
        val peakY = h * 0.16f
        val clampedSun = sunProgress.coerceIn(0.03f, 0.97f)
        val clampedMoon = moonProgress.coerceIn(0.06f, 0.94f)

        // Subtle zenith elevation guide lines
        drawLine(
            color = Color.White.copy(alpha = 0.06f),
            start = Offset(leftX, peakY + (horizonY - peakY) * 0.5f),
            end = Offset(rightX, peakY + (horizonY - peakY) * 0.5f),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Color.White.copy(alpha = 0.07f),
            start = Offset(w * 0.5f, peakY - 4.dp.toPx()),
            end = Offset(w * 0.5f, horizonY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = altitudeDash
        )

        // Ambient twilight / nocturnal star sparkles
        val starAlpha = if (isDay) 0.18f else 0.62f
        drawCircle(Color.White.copy(alpha = starAlpha), 1.4.dp.toPx(), Offset(w * 0.11f, h * 0.22f))
        drawCircle(CyanGlow.copy(alpha = starAlpha * 0.9f), 1.1.dp.toPx(), Offset(w * 0.22f, h * 0.14f))
        drawCircle(Color(0xFFE2E8F0).copy(alpha = starAlpha * 0.85f), 1.2.dp.toPx(), Offset(w * 0.42f, h * 0.10f))
        drawCircle(Color.White.copy(alpha = starAlpha), 1.5.dp.toPx(), Offset(w * 0.84f, h * 0.18f))
        drawCircle(AmberSol.copy(alpha = starAlpha * 0.85f), 1.2.dp.toPx(), Offset(w * 0.91f, h * 0.30f))

        // Full dotted solar trajectory arc
        fullArc.reset()
        val fullSteps = 44
        for (s in 0..fullSteps) {
            val t = s / fullSteps.toFloat()
            val x = leftX + arcWidth * t
            val y = horizonY - sin(t * PI).toFloat() * (horizonY - peakY)
            if (s == 0) fullArc.moveTo(x, y) else fullArc.lineTo(x, y)
        }
        drawPath(
            path = fullArc,
            color = Color.White.copy(alpha = 0.18f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, pathEffect = altitudeDash)
        )

        // Secondary subtle lunar orbit guide arc slightly below solar zenith when Moon is visible
        val moonPeakY = peakY + (horizonY - peakY) * 0.16f
        if (isMoonAboveHorizon || !isDay) {
            moonArcPath.reset()
            for (s in 0..36) {
                val t = s / 36f
                val x = leftX + arcWidth * t
                val y = horizonY - sin(t * PI).toFloat() * (horizonY - moonPeakY)
                if (s == 0) moonArcPath.moveTo(x, y) else moonArcPath.lineTo(x, y)
            }
            drawPath(
                path = moonArcPath,
                color = Color(0xFFC4B5FD).copy(alpha = if (isDay) 0.24f else 0.38f),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, pathEffect = moonArcDash)
            )
        }

        // Primary luminous arc fill (Sun during day, Moon at night)
        val primaryProgress = if (isDay) clampedSun else clampedMoon
        val primaryPeak = if (isDay) peakY else moonPeakY
        val primaryX = leftX + arcWidth * primaryProgress
        val primaryY = horizonY - sin(primaryProgress * PI).toFloat() * (horizonY - primaryPeak)

        activeArc.reset()
        filledAreaPath.reset()
        filledAreaPath.moveTo(leftX, horizonY)
        val activeSteps = 28
        for (s in 0..activeSteps) {
            val t = (s / activeSteps.toFloat()) * primaryProgress
            val x = leftX + arcWidth * t
            val y = horizonY - sin(t * PI).toFloat() * (horizonY - primaryPeak)
            if (s == 0) activeArc.moveTo(x, y) else activeArc.lineTo(x, y)
            filledAreaPath.lineTo(x, y)
        }
        filledAreaPath.lineTo(primaryX, horizonY)
        filledAreaPath.close()
        drawPath(path = filledAreaPath, brush = daylightFillBrush)

        // Soft mountain ridge silhouette resting along the horizon
        mountainPath.reset()
        mountainPath.moveTo(0f, h)
        mountainPath.lineTo(0f, horizonY + 8.dp.toPx())
        mountainPath.lineTo(w * 0.16f, horizonY - 3.dp.toPx())
        mountainPath.lineTo(w * 0.34f, horizonY + 4.dp.toPx())
        mountainPath.lineTo(w * 0.56f, horizonY - 6.dp.toPx())
        mountainPath.lineTo(w * 0.78f, horizonY + 3.dp.toPx())
        mountainPath.lineTo(w * 0.92f, horizonY - 2.dp.toPx())
        mountainPath.lineTo(w, horizonY + 6.dp.toPx())
        mountainPath.lineTo(w, h)
        mountainPath.close()
        drawPath(path = mountainPath, brush = mountainBrush)

        // Crisp dashed horizon reference line
        drawLine(
            color = Color.White.copy(alpha = 0.28f),
            start = Offset(10.dp.toPx(), horizonY),
            end = Offset(w - 10.dp.toPx(), horizonY),
            strokeWidth = 1.3.dp.toPx(),
            pathEffect = horizonDash
        )

        // Completed luminous arc path
        drawPath(
            path = activeArc,
            brush = activeArcBrush,
            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
        )

        // Sunrise & Sunset glowing horizon beacon dots
        drawCircle(AmberSol.copy(alpha = 0.28f), 6.5.dp.toPx(), Offset(leftX, horizonY))
        drawCircle(AmberSol, 3.2.dp.toPx(), Offset(leftX, horizonY))
        drawCircle(CyanGlow.copy(alpha = 0.28f), 6.5.dp.toPx(), Offset(rightX, horizonY))
        drawCircle(CyanGlow, 3.2.dp.toPx(), Offset(rightX, horizonY))

        // Render the Moon orb on the horizon sky (prominent at night, subtle silver crescent/disc during daytime if above horizon)
        val moonX = leftX + arcWidth * clampedMoon
        val moonY = if (isMoonAboveHorizon || !isDay) {
            horizonY - sin(clampedMoon * PI).toFloat() * (horizonY - moonPeakY)
        } else {
            horizonY + 10.dp.toPx()
        }
        val moonR = if (!isDay) 8.5.dp.toPx() else 6.2.dp.toPx()
        val moonAlpha = when {
            !isDay -> 1.0f
            isMoonAboveHorizon -> 0.85f
            else -> 0.55f
        }
        if (!isDay) {
            drawLine(
                color = Color(0xFFC4B5FD).copy(alpha = 0.45f),
                start = Offset(moonX, moonY + moonR + 2.dp.toPx()),
                end = Offset(moonX, horizonY),
                strokeWidth = 1.3.dp.toPx(),
                pathEffect = altitudeDash
            )
        }
        drawLunarOrb(
            center = Offset(moonX, moonY),
            radius = moonR,
            phaseFraction = moonPhaseFraction,
            alpha = moonAlpha,
            clipPath = moonClipPath
        )

        // Render the Sun orb (prominent during daylight; warm below-horizon twilight glow at night)
        if (isDay) {
            val sunX = leftX + arcWidth * clampedSun
            val sunY = horizonY - sin(clampedSun * PI).toFloat() * (horizonY - peakY)
            drawLine(
                color = AmberSol.copy(alpha = 0.42f),
                start = Offset(sunX, sunY + 7.dp.toPx()),
                end = Offset(sunX, horizonY),
                strokeWidth = 1.3.dp.toPx(),
                pathEffect = altitudeDash
            )
            drawCircle(
                color = AmberSol.copy(alpha = 0.14f),
                radius = 21.dp.toPx(),
                center = Offset(sunX, sunY)
            )
            drawCircle(
                color = AmberSol.copy(alpha = 0.30f),
                radius = 13.5.dp.toPx(),
                center = Offset(sunX, sunY)
            )
            drawCircle(
                color = AmberSol,
                radius = 7.5.dp.toPx(),
                center = Offset(sunX, sunY)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.90f),
                radius = 3.4.dp.toPx(),
                center = Offset(sunX - 1.5.dp.toPx(), sunY - 1.5.dp.toPx())
            )
        }
    }
}

/**
 * High-precision static Canvas disc rendering the exact illuminated lunar phase
 * (New -> Waxing Crescent -> First Quarter -> Waxing Gibbous -> Full -> Waning)
 * with zero per-frame animations for 120fps scrolling.
 */
@Composable
fun MoonPhaseDiscCanvas(
    phaseFraction: Float,
    modifier: Modifier = Modifier
) {
    val clipPath = remember { Path() }
    Canvas(modifier = modifier.size(46.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.38f
        drawLunarOrb(
            center = center,
            radius = radius,
            phaseFraction = phaseFraction,
            alpha = 1f,
            clipPath = clipPath
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLunarOrb(
    center: Offset,
    radius: Float,
    phaseFraction: Float,
    alpha: Float,
    clipPath: Path
) {
    val p = phaseFraction.coerceIn(0f, 1f)
    val litColor = Color(0xFFF8FAFC).copy(alpha = alpha)
    val warmTint = Color(0xFFFEF9C3).copy(alpha = alpha * 0.45f)
    val darkColor = Color(0xFF0B1628).copy(alpha = 0.96f * alpha)
    val glowColor = Color(0xFFC4B5FD)

    // Soft silver-lavender lunar halo
    drawCircle(
        color = glowColor.copy(alpha = 0.14f * alpha),
        radius = radius * 1.95f,
        center = center
    )
    drawCircle(
        color = glowColor.copy(alpha = 0.24f * alpha),
        radius = radius * 1.35f,
        center = center
    )

    // Unlit lunar disc base
    drawCircle(
        color = darkColor,
        radius = radius,
        center = center
    )

    // Exact 3D spherical terminator projection clipped to the lunar circle
    clipPath.reset()
    clipPath.addOval(
        androidx.compose.ui.geometry.Rect(
            left = center.x - radius,
            top = center.y - radius,
            right = center.x + radius,
            bottom = center.y + radius
        )
    )
    clipPath(clipPath) {
        val theta = p * 2.0 * PI
        val tx = (cos(theta) * radius).toFloat()
        val absTx = abs(tx)
        val fullRect = androidx.compose.ui.geometry.Rect(
            left = center.x - radius,
            top = center.y - radius,
            right = center.x + radius,
            bottom = center.y + radius
        )

        if (p <= 0.5f) {
            // Waxing: right semicircle illuminated
            drawArc(
                color = litColor,
                startAngle = -90f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = fullRect.topLeft,
                size = fullRect.size
            )
            val ovalColor = if (p < 0.25f) darkColor else litColor
            if (absTx > 0.4f) {
                drawOval(
                    color = ovalColor,
                    topLeft = Offset(center.x - absTx, center.y - radius),
                    size = Size(absTx * 2f, radius * 2f)
                )
            }
        } else {
            // Waning: left semicircle illuminated
            drawArc(
                color = litColor,
                startAngle = 90f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = fullRect.topLeft,
                size = fullRect.size
            )
            val ovalColor = if (p <= 0.75f) litColor else darkColor
            if (absTx > 0.4f) {
                drawOval(
                    color = ovalColor,
                    topLeft = Offset(center.x - absTx, center.y - radius),
                    size = Size(absTx * 2f, radius * 2f)
                )
            }
        }

        // Subtle warm moonlight sheen & soft crater texture inside the disc
        drawCircle(
            color = warmTint,
            radius = radius,
            center = center,
            alpha = 0.16f
        )
        drawCircle(
            color = Color(0xFF94A3B8).copy(alpha = 0.22f * alpha),
            radius = radius * 0.22f,
            center = Offset(center.x + radius * 0.22f, center.y - radius * 0.18f)
        )
        drawCircle(
            color = Color(0xFF94A3B8).copy(alpha = 0.16f * alpha),
            radius = radius * 0.15f,
            center = Offset(center.x - radius * 0.24f, center.y + radius * 0.20f)
        )
    }

    // Crisp silver lunar rim so slim crescents and New Moon remain sharp
    drawCircle(
        color = Color(0xFFE2E8F0).copy(alpha = 0.52f * alpha),
        radius = radius,
        center = center,
        style = Stroke(width = 1.1.dp.toPx())
    )
}

@Composable
fun AirQualityArcCanvas(
    usAqi: Int,
    badgeColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(116.dp)) {
        val stroke = 10.dp.toPx()
        val arcSize = Size(size.width - stroke * 2, size.height - stroke * 2)
        val topLeft = Offset(stroke, stroke)

        drawArc(
            color = Color.White.copy(alpha = 0.12f),
            startAngle = 140f,
            sweepAngle = 260f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )

        val normalized = (usAqi / 220f).coerceIn(0.05f, 1f)
        drawArc(
            brush = Brush.sweepGradient(
                colors = listOf(EmeraldBreeze, AmberSol, CoralWarmth, badgeColor)
            ),
            startAngle = 140f,
            sweepAngle = 260f * normalized,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}
