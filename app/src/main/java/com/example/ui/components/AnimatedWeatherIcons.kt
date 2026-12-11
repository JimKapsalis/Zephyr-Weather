package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.model.SkyParticleEffect
import com.example.model.WeatherVisualSpec
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CyanGlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Pre-allocated stagger tables so icon Canvas draw frames perform ZERO heap allocations.
private val RAIN_X_LIGHT = floatArrayOf(0.32f, 0.52f, 0.72f)
private val RAIN_P_LIGHT = floatArrayOf(0.00f, 0.36f, 0.69f)

private val RAIN_X_STEADY = floatArrayOf(0.27f, 0.43f, 0.59f, 0.75f)
private val RAIN_P_STEADY = floatArrayOf(0.00f, 0.27f, 0.54f, 0.80f)

private val RAIN_X_HEAVY = floatArrayOf(0.22f, 0.36f, 0.50f, 0.64f, 0.78f)
private val RAIN_P_HEAVY = floatArrayOf(0.00f, 0.21f, 0.43f, 0.66f, 0.85f)

private val THUNDER_RAIN_X = floatArrayOf(0.23f, 0.35f, 0.69f, 0.80f)
private val THUNDER_RAIN_P = floatArrayOf(0.05f, 0.52f, 0.28f, 0.76f)

private val SNOW_X = floatArrayOf(0.26f, 0.44f, 0.62f, 0.77f)
private val SNOW_P = floatArrayOf(0.00f, 0.26f, 0.54f, 0.79f)

private val BLIZZARD_X = floatArrayOf(0.24f, 0.40f, 0.56f, 0.72f, 0.85f)
private val BLIZZARD_P = floatArrayOf(0.00f, 0.22f, 0.44f, 0.66f, 0.84f)

/**
 * Handcrafted, zero-allocation procedural animated weather icon renderer.
 * Draws crisp, multi-layered animated scenes for every WMO weather condition (day & night):
 * - Clear Sun / Mostly Sunny (rotating sculpted rays + pulsing corona)
 * - Clear Night / Moonlit Night (sculpted crescent moon + twinkling 4-point sparkle stars)
 * - Partly Cloudy Day (rotating golden sun behind independently gliding 3D cumulus cloud)
 * - Overcast / Cloudy Day (two-layer opposite-parallax drifting volumetric clouds)
 * - Moon & Clouds / Cloudy Night (crescent moon + twinkling stars + drifting moonlit night clouds)
 * - Foggy & Mist Day/Night (diffused sun or lunar haze + misty cloud + 3 oppositely flowing fog ribbons)
 * - Light / Steady / Heavy Rain (bobbing rain cloud + actively falling slanted cyan raindrops with smooth fade)
 * - Thunderstorm (illuminating storm cloud + falling rain flanks + dynamic flashing golden lightning bolt)
 * - Snowfall (frosted ice cloud + softly falling & swaying crystalline snowflakes)
 * - Snow Storm / Blizzard (winter storm cloud + sweeping icy gale streaks + wind-driven snow crystals)
 * - Golden Sunrise & Sunset (glowing horizon + rising/setting sun + optional pastel cloud)
 *
 * All periodic animations use integer phase harmonics (`1x, 2x, 3x, 4x, 5x`) on `phase in 0f..1f`
 * so loops wrap 100% seamlessly with zero visual jump.
 */
internal fun DrawScope.drawProceduralAnimatedWeatherIcon(
    visualSpec: WeatherVisualSpec,
    phase: Float,
    reusablePath: Path,
    reusableHighlightPath: Path,
    highDetail: Boolean
) {
    val w = size.width
    val h = size.height
    val s = size.minDimension
    if (s <= 1f) return

    val twoPi = (2.0 * PI).toFloat()
    val sin1 = sin(phase * twoPi)
    val cos1 = cos(phase * twoPi)
    val sin2 = sin(phase * twoPi * 2f)
    val cos2 = cos(phase * twoPi * 2f)

    val code = visualSpec.code
    val isNight = visualSpec.isNight

    when (visualSpec.particleEffect) {
        SkyParticleEffect.SUN_RAYS -> {
            val sunCx = w * 0.50f
            val sunCy = h * 0.50f
            val sunR = s * 0.23f * (1f + 0.045f * sin2)
            drawAnimatedSun(
                cx = sunCx,
                cy = sunCy,
                coreRadius = sunR,
                phase = phase,
                sin2 = sin2,
                rayCount = 8,
                rayOuterFactor = 1.82f,
                glowAlpha = 0.24f
            )
            // Code 1 ("Mostly Sunny"): subtle small sunlit cloud wisp gliding near lower-right
            if (code == 1) {
                drawSculptedCloud(
                    cx = w * 0.64f + sin1 * s * 0.055f,
                    cy = h * 0.68f + cos1 * s * 0.015f,
                    cloudWidth = s * 0.44f,
                    shadowColor = Color(0xFF94A3B8).copy(alpha = 0.72f),
                    bodyColor = Color(0xFFE2E8F0).copy(alpha = 0.90f),
                    crestColor = Color.White.copy(alpha = 0.96f)
                )
            }
        }

        SkyParticleEffect.STARFIELD -> {
            if (code == 2) {
                // Moon & Clouds (Partly Cloudy Night)
                val moonCx = w * 0.36f
                val moonCy = h * 0.35f + cos1 * s * 0.02f
                drawCircle(
                    color = Color(0xFF93C5FD).copy(alpha = 0.16f + 0.06f * sin2),
                    radius = s * 0.30f,
                    center = Offset(moonCx, moonCy)
                )
                drawCrescentMoon(
                    cx = moonCx,
                    cy = moonCy,
                    radius = s * 0.23f,
                    tiltDeg = sin1 * 5.0f,
                    outerPath = reusablePath,
                    innerPath = reusableHighlightPath
                )
                // Two twinkling night stars
                drawTwinkleStar(
                    cx = w * 0.76f,
                    cy = h * 0.23f,
                    radius = s * 0.085f,
                    alpha = 0.32f + 0.68f * abs(sin2),
                    color = Color(0xFFFEF08A)
                )
                drawTwinkleStar(
                    cx = w * 0.18f,
                    cy = h * 0.22f,
                    radius = s * 0.058f,
                    alpha = 0.28f + 0.72f * abs(cos2),
                    color = Color(0xFFBAE6FD)
                )
                // Moonlit drifting cloud in front of the lower moon edge
                drawSculptedCloud(
                    cx = w * 0.56f + sin1 * s * 0.068f,
                    cy = h * 0.64f + cos1 * s * 0.022f,
                    cloudWidth = s * 0.66f,
                    shadowColor = Color(0xFF334155),
                    bodyColor = Color(0xFF94A3B8),
                    crestColor = Color(0xFFE2E8F0)
                )
            } else if (code == 3) {
                // Cloudy Night (Overcast Night): lunar glow + peeking crescent + 2 parallax night clouds
                val moonCx = w * 0.31f
                val moonCy = h * 0.30f
                drawCircle(
                    color = Color(0xFF93C5FD).copy(alpha = 0.15f + 0.05f * sin2),
                    radius = s * 0.28f,
                    center = Offset(moonCx, moonCy)
                )
                drawCrescentMoon(
                    cx = moonCx,
                    cy = moonCy,
                    radius = s * 0.17f,
                    tiltDeg = sin1 * 4.0f,
                    outerPath = reusablePath,
                    innerPath = reusableHighlightPath
                )
                drawTwinkleStar(
                    cx = w * 0.80f,
                    cy = h * 0.20f,
                    radius = s * 0.062f,
                    alpha = 0.30f + 0.70f * abs(sin2),
                    color = Color(0xFFBAE6FD)
                )
                // Back cloud drifting left
                drawSculptedCloud(
                    cx = w * 0.60f - sin1 * s * 0.055f,
                    cy = h * 0.46f - cos1 * s * 0.018f,
                    cloudWidth = s * 0.56f,
                    shadowColor = Color(0xFF1E293B),
                    bodyColor = Color(0xFF64748B),
                    crestColor = Color(0xFFCBD5E1)
                )
                // Front moonlit cloud drifting right
                drawSculptedCloud(
                    cx = w * 0.46f + sin1 * s * 0.072f,
                    cy = h * 0.65f + cos1 * s * 0.022f,
                    cloudWidth = s * 0.70f,
                    shadowColor = Color(0xFF334155),
                    bodyColor = Color(0xFF94A3B8),
                    crestColor = Color(0xFFE2E8F0)
                )
            } else {
                // Clear Night / Moonlit Night (code 0, 1)
                val moonCx = w * 0.46f
                val moonCy = h * 0.52f + cos1 * s * 0.028f
                drawCircle(
                    color = Color(0xFF93C5FD).copy(alpha = 0.16f + 0.07f * sin2),
                    radius = s * 0.38f,
                    center = Offset(moonCx, moonCy)
                )
                drawCrescentMoon(
                    cx = moonCx,
                    cy = moonCy,
                    radius = s * 0.31f,
                    tiltDeg = sin1 * 6.0f,
                    outerPath = reusablePath,
                    innerPath = reusableHighlightPath
                )
                // 3 twinkling 4-point sparkle stars
                drawTwinkleStar(
                    cx = w * 0.77f,
                    cy = h * 0.25f,
                    radius = s * 0.105f,
                    alpha = 0.35f + 0.65f * abs(sin2),
                    color = Color(0xFFFEF08A)
                )
                drawTwinkleStar(
                    cx = w * 0.68f,
                    cy = h * 0.48f,
                    radius = s * 0.072f,
                    alpha = 0.30f + 0.70f * abs(cos2),
                    color = Color(0xFFBAE6FD)
                )
                drawTwinkleStar(
                    cx = w * 0.23f,
                    cy = h * 0.26f,
                    radius = s * 0.056f,
                    alpha = 0.25f + 0.75f * abs(sin(phase * twoPi * 2f + 1.35f)),
                    color = Color.White
                )
            }
        }

        SkyParticleEffect.CLOUDS -> {
            if (code == 3) {
                // Overcast / Cloudy Sky: two-layer parallax drifting volumetric clouds
                val glowColor = if (isNight) Color(0xFF93C5FD) else Color(0xFFFEF3C7)
                drawCircle(
                    color = glowColor.copy(alpha = 0.16f + 0.06f * sin2),
                    radius = s * 0.30f,
                    center = Offset(w * 0.36f, h * 0.34f)
                )
                // Back cloud layer drifting left
                drawSculptedCloud(
                    cx = w * 0.59f - sin1 * s * 0.060f,
                    cy = h * 0.43f - cos1 * s * 0.018f,
                    cloudWidth = s * 0.58f,
                    shadowColor = if (isNight) Color(0xFF1E293B) else Color(0xFF64748B),
                    bodyColor = if (isNight) Color(0xFF64748B) else Color(0xFFCBD5E1),
                    crestColor = if (isNight) Color(0xFFCBD5E1) else Color(0xFFF1F5F9)
                )
                // Foreground cumulus deck drifting right
                drawSculptedCloud(
                    cx = w * 0.45f + sin1 * s * 0.075f,
                    cy = h * 0.62f + cos1 * s * 0.024f,
                    cloudWidth = s * 0.72f,
                    shadowColor = if (isNight) Color(0xFF334155) else Color(0xFF94A3B8),
                    bodyColor = if (isNight) Color(0xFF94A3B8) else Color(0xFFE2E8F0),
                    crestColor = if (isNight) Color(0xFFE2E8F0) else Color.White
                )
            } else {
                // Partly Cloudy (code 2): rotating golden sun peeking behind gliding bright white cloud
                drawAnimatedSun(
                    cx = w * 0.34f,
                    cy = h * 0.35f,
                    coreRadius = s * 0.175f * (1f + 0.04f * sin2),
                    phase = phase,
                    sin2 = sin2,
                    rayCount = 8,
                    rayOuterFactor = 1.68f,
                    glowAlpha = 0.24f
                )
                drawSculptedCloud(
                    cx = w * 0.56f + sin1 * s * 0.068f,
                    cy = h * 0.62f + cos1 * s * 0.024f,
                    cloudWidth = s * 0.68f,
                    shadowColor = Color(0xFF94A3B8),
                    bodyColor = Color(0xFFE2E8F0),
                    crestColor = Color.White
                )
            }
        }

        SkyParticleEffect.FOG -> {
            // Day vs Night aware diffused horizon glow behind misty cloud
            if (isNight) {
                drawCircle(
                    color = Color(0xFF93C5FD).copy(alpha = 0.18f + 0.06f * sin2),
                    radius = s * 0.25f,
                    center = Offset(w * 0.31f, h * 0.29f)
                )
                drawCrescentMoon(
                    cx = w * 0.31f,
                    cy = h * 0.28f,
                    radius = s * 0.145f,
                    tiltDeg = sin1 * 3.5f,
                    outerPath = reusablePath,
                    innerPath = reusableHighlightPath
                )
            } else {
                drawCircle(
                    color = AmberSol.copy(alpha = 0.22f + 0.07f * sin2),
                    radius = s * 0.26f,
                    center = Offset(w * 0.31f, h * 0.29f)
                )
                drawCircle(
                    color = Color(0xFFFDE68A).copy(alpha = 0.86f),
                    radius = s * 0.135f * (1f + 0.04f * sin2),
                    center = Offset(w * 0.31f, h * 0.29f)
                )
            }

            // Misty upper cloud bank floating gently
            drawSculptedCloud(
                cx = w * 0.52f + sin1 * s * 0.045f,
                cy = h * 0.40f + cos1 * s * 0.015f,
                cloudWidth = s * 0.68f,
                shadowColor = if (isNight) Color(0xFF334155) else Color(0xFF94A3B8),
                bodyColor = if (isNight) Color(0xFF94A3B8) else Color(0xFFE2E8F0),
                crestColor = if (isNight) Color(0xFFE2E8F0) else Color.White
            )

            // 3 smoothly rolling horizontal fog/mist ribbons moving in alternating directions
            val ribbonStroke = (s * 0.088f).coerceAtLeast(1.6f)
            val d1 = sin1 * w * 0.095f
            val d2 = -sin1 * w * 0.105f
            val d3 = sin(phase * twoPi + 1.15f) * w * 0.085f

            drawLine(
                color = Color(0xFFE2E8F0).copy(alpha = 0.66f + 0.28f * abs(sin1)),
                start = Offset(w * 0.16f + d1, h * 0.66f),
                end = Offset(w * 0.80f + d1, h * 0.66f),
                strokeWidth = ribbonStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFBAE6FD).copy(alpha = 0.60f + 0.32f * abs(cos1)),
                start = Offset(w * 0.20f + d2, h * 0.79f),
                end = Offset(w * 0.84f + d2, h * 0.79f),
                strokeWidth = ribbonStroke * 0.94f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFF94A3B8).copy(alpha = 0.52f + 0.30f * abs(sin2)),
                start = Offset(w * 0.26f + d3, h * 0.91f),
                end = Offset(w * 0.74f + d3, h * 0.91f),
                strokeWidth = ribbonStroke * 0.84f,
                cap = StrokeCap.Round
            )
        }

        SkyParticleEffect.RAIN -> {
            val isLight = code in 51..55
            val isHeavy = code == 65 || code == 82
            val dropXs = when {
                isLight -> RAIN_X_LIGHT
                isHeavy -> RAIN_X_HEAVY
                else -> RAIN_X_STEADY
            }
            val dropPs = when {
                isLight -> RAIN_P_LIGHT
                isHeavy -> RAIN_P_HEAVY
                else -> RAIN_P_STEADY
            }
            val speedHarmonic = when {
                isLight -> 3f
                isHeavy -> 5f
                else -> 4f
            }

            // Subtle atmospheric rain aura behind cloud
            drawCircle(
                color = Color(0xFF38BDF8).copy(alpha = if (isHeavy) 0.18f else 0.12f),
                radius = s * 0.36f,
                center = Offset(w * 0.50f, h * 0.52f)
            )

            // Actively falling slanted raindrops streaming from beneath the cloud
            val dropStroke = (s * (if (isLight) 0.068f else 0.078f)).coerceAtLeast(1.35f)
            val streakLen = h * (if (isHeavy) 0.19f else 0.155f)
            val slantX = streakLen * (if (isHeavy) 0.34f else 0.28f)
            val travelStartY = h * 0.54f
            val travelSpanY = h * 0.34f

            for (i in dropXs.indices) {
                val p = (phase * speedHarmonic + dropPs[i]) % 1f
                // Smooth sine fade envelope: emerges cleanly from cloud base and dissolves at bottom
                val alpha = (sin(p * PI.toFloat()) * 0.98f).coerceIn(0f, 0.96f)
                if (alpha > 0.04f) {
                    val startX = w * dropXs[i] - p * w * 0.07f
                    val startY = travelStartY + p * travelSpanY
                    val endX = startX - slantX
                    val endY = startY + streakLen
                    drawLine(
                        color = Color(0xFF38BDF8).copy(alpha = alpha),
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = dropStroke,
                        cap = StrokeCap.Round
                    )
                    // Bright cyan-white droplet catchlight tip
                    if (highDetail || s >= 20f) {
                        drawLine(
                            color = Color(0xFFE0F2FE).copy(alpha = (alpha * 0.85f).coerceAtMost(0.90f)),
                            start = Offset(startX - slantX * 0.55f, startY + streakLen * 0.55f),
                            end = Offset(endX, endY),
                            strokeWidth = dropStroke * 0.65f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Sculpted rain cloud floating above the falling rain
            val cloudShadow = when {
                isNight -> Color(0xFF334155)
                isHeavy -> Color(0xFF475569)
                else -> Color(0xFF64748B)
            }
            val cloudBody = when {
                isNight -> Color(0xFF94A3B8)
                isHeavy -> Color(0xFFCBD5E1)
                else -> Color(0xFFE2E8F0)
            }
            val cloudCrest = if (isNight) Color(0xFFE2E8F0) else Color.White
            drawSculptedCloud(
                cx = w * 0.50f + sin1 * s * 0.035f,
                cy = h * 0.37f + cos1 * s * 0.022f,
                cloudWidth = s * 0.76f,
                shadowColor = cloudShadow,
                bodyColor = cloudBody,
                crestColor = cloudCrest
            )
        }

        SkyParticleEffect.THUNDER -> {
            // Double-strike natural lightning flash windows (100% seamless on 0..1 cycle)
            val flashStrength = when {
                phase in 0.12f..0.17f -> 1.0f
                phase in 0.19f..0.23f -> 0.72f
                phase in 0.60f..0.65f -> 0.95f
                else -> 0f
            }

            // Golden electric flash halo behind storm cloud during lightning strikes
            if (flashStrength > 0f) {
                drawCircle(
                    color = Color(0xFFFDE047).copy(alpha = 0.32f * flashStrength),
                    radius = s * 0.44f,
                    center = Offset(w * 0.50f, h * 0.52f)
                )
            }

            // Slanted rain streaks flanking left and right sides of the lightning bolt
            val dropStroke = (s * 0.070f).coerceAtLeast(1.3f)
            val streakLen = h * 0.155f
            val slantX = streakLen * 0.30f
            for (i in THUNDER_RAIN_X.indices) {
                val p = (phase * 4f + THUNDER_RAIN_P[i]) % 1f
                val alpha = (sin(p * PI.toFloat()) * 0.92f).coerceIn(0f, 0.92f)
                if (alpha > 0.04f) {
                    val startX = w * THUNDER_RAIN_X[i] - p * w * 0.06f
                    val startY = h * 0.54f + p * h * 0.32f
                    drawLine(
                        color = CyanGlow.copy(alpha = alpha),
                        start = Offset(startX, startY),
                        end = Offset(startX - slantX, startY + streakLen),
                        strokeWidth = dropStroke,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Sculpted storm cloud (brightens warmly on flash + slight rumble tremor)
            val tremorX = if (flashStrength > 0f) sin2 * s * 0.025f else sin1 * s * 0.028f
            drawSculptedCloud(
                cx = w * 0.50f + tremorX,
                cy = h * 0.35f + cos1 * s * 0.018f,
                cloudWidth = s * 0.76f,
                shadowColor = if (flashStrength > 0f) Color(0xFF64748B) else Color(0xFF334155),
                bodyColor = if (flashStrength > 0f) Color(0xFFE2E8F0) else Color(0xFF94A3B8),
                crestColor = if (flashStrength > 0f) Color(0xFFFEF9C3) else Color(0xFFE2E8F0)
            )

            // Dynamic electric golden lightning bolt (stays visible at charged amber idle, blazes white-gold on strike)
            val boltAlpha = if (flashStrength > 0f) 1.0f else (0.74f + 0.14f * abs(sin2))
            val boltScale = if (flashStrength > 0f) 1.08f else 1.0f
            val bx = w * 0.50f
            val by = h * 0.47f
            val bw = s * 0.24f * boltScale
            val bh = s * 0.44f * boltScale

            reusablePath.reset()
            reusablePath.moveTo(bx + bw * 0.16f, by)
            reusablePath.lineTo(bx - bw * 0.50f, by + bh * 0.54f)
            reusablePath.lineTo(bx - bw * 0.04f, by + bh * 0.54f)
            reusablePath.lineTo(bx - bw * 0.24f, by + bh)
            reusablePath.lineTo(bx + bw * 0.52f, by + bh * 0.42f)
            reusablePath.lineTo(bx + bw * 0.08f, by + bh * 0.42f)
            reusablePath.close()

            if (flashStrength > 0f) {
                drawCircle(
                    color = Color(0xFFFEF08A).copy(alpha = 0.45f * flashStrength),
                    radius = s * 0.20f,
                    center = Offset(bx, by + bh * 0.48f)
                )
            }
            drawPath(
                path = reusablePath,
                color = (if (flashStrength > 0f) Color(0xFFFEF08A) else Color(0xFFFACC15)).copy(alpha = boltAlpha)
            )
        }

        SkyParticleEffect.SNOW -> {
            drawCircle(
                color = Color(0xFFBAE6FD).copy(alpha = 0.14f + 0.05f * sin2),
                radius = s * 0.36f,
                center = Offset(w * 0.50f, h * 0.52f)
            )

            // 4 gently falling & horizontally fluttering crystalline snowflakes (2x integer harmonic)
            val flakeR = (s * 0.058f).coerceAtLeast(1.25f)
            val armLen = flakeR * 1.65f
            for (i in SNOW_X.indices) {
                val p = (phase * 2f + SNOW_P[i]) % 1f
                val alpha = (sin(p * PI.toFloat()) * 0.98f).coerceIn(0f, 0.96f)
                if (alpha > 0.04f) {
                    val sway = sin(p * twoPi + i * 1.4f) * w * 0.055f
                    val fx = w * SNOW_X[i] + sway
                    val fy = h * 0.56f + p * h * 0.35f
                    // Soft icy halo
                    drawCircle(
                        color = Color(0xFF7DD3FC).copy(alpha = alpha * 0.45f),
                        radius = flakeR * 1.45f,
                        center = Offset(fx, fy)
                    )
                    // Crystal cross-arms on medium & hero sizes
                    if (highDetail || s >= 22f) {
                        val armStroke = (s * 0.034f).coerceAtLeast(0.95f)
                        drawLine(
                            color = Color(0xFFE0F2FE).copy(alpha = alpha * 0.88f),
                            start = Offset(fx - armLen, fy),
                            end = Offset(fx + armLen, fy),
                            strokeWidth = armStroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color(0xFFE0F2FE).copy(alpha = alpha * 0.88f),
                            start = Offset(fx, fy - armLen),
                            end = Offset(fx, fy + armLen),
                            strokeWidth = armStroke,
                            cap = StrokeCap.Round
                        )
                    }
                    // Pure white crystal center
                    drawCircle(
                        color = Color.White.copy(alpha = alpha),
                        radius = flakeR,
                        center = Offset(fx, fy)
                    )
                }
            }

            // Frosted ice-blue & pure snow-white cloud floating gently above
            drawSculptedCloud(
                cx = w * 0.50f + sin1 * s * 0.040f,
                cy = h * 0.37f + cos1 * s * 0.020f,
                cloudWidth = s * 0.76f,
                shadowColor = Color(0xFF7DD3FC),
                bodyColor = Color(0xFFE0F2FE),
                crestColor = Color.White
            )
        }

        SkyParticleEffect.SNOW_STORM -> {
            drawCircle(
                color = Color(0xFF7DD3FC).copy(alpha = 0.18f + 0.06f * sin2),
                radius = s * 0.38f,
                center = Offset(w * 0.50f, h * 0.52f)
            )

            // 2 sweeping icy blizzard wind gust ribbons beneath the storm cloud
            val gustStroke = (s * 0.064f).coerceAtLeast(1.3f)
            val g1 = (phase * 2f) % 1f
            val g2 = (phase * 2f + 0.5f) % 1f
            val g1Alpha = (sin(g1 * PI.toFloat()) * 0.86f).coerceIn(0f, 0.86f)
            val g2Alpha = (sin(g2 * PI.toFloat()) * 0.82f).coerceIn(0f, 0.82f)
            val g1x = w * (0.20f + g1 * 0.36f)
            val g2x = w * (0.14f + g2 * 0.40f)
            drawLine(
                color = Color(0xFF38BDF8).copy(alpha = g1Alpha),
                start = Offset(g1x, h * 0.68f),
                end = Offset(g1x + w * 0.32f, h * 0.65f),
                strokeWidth = gustStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFF7DD3FC).copy(alpha = g2Alpha),
                start = Offset(g2x, h * 0.82f),
                end = Offset(g2x + w * 0.34f, h * 0.79f),
                strokeWidth = gustStroke * 0.9f,
                cap = StrokeCap.Round
            )

            // 5 wind-driven diagonal snow crystals streaking across (3x integer harmonic)
            val flakeR = (s * 0.052f).coerceAtLeast(1.15f)
            for (i in BLIZZARD_X.indices) {
                val p = (phase * 3f + BLIZZARD_P[i]) % 1f
                val alpha = (sin(p * PI.toFloat()) * 0.98f).coerceIn(0f, 0.98f)
                if (alpha > 0.04f) {
                    val fx = w * BLIZZARD_X[i] - p * w * 0.22f
                    val fy = h * 0.55f + p * h * 0.37f
                    drawLine(
                        color = Color(0xFFBAE6FD).copy(alpha = alpha * 0.60f),
                        start = Offset(fx + s * 0.06f, fy - s * 0.05f),
                        end = Offset(fx, fy),
                        strokeWidth = flakeR * 1.1f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = alpha),
                        radius = flakeR,
                        center = Offset(fx, fy)
                    )
                }
            }

            // Brooding winter gale cloud
            drawSculptedCloud(
                cx = w * 0.50f + sin1 * s * 0.045f,
                cy = h * 0.36f + cos1 * s * 0.018f,
                cloudWidth = s * 0.76f,
                shadowColor = Color(0xFF475569),
                bodyColor = Color(0xFFCBD5E1),
                crestColor = Color(0xFFF8FAFC)
            )
        }

        SkyParticleEffect.SUNRISE_DAWN, SkyParticleEffect.SUNSET_DUSK -> {
            val isSunset = visualSpec.particleEffect == SkyParticleEffect.SUNSET_DUSK
            val primaryColor = if (isSunset) Color(0xFFFB923C) else Color(0xFFFBBF24)
            val rimColor = if (isSunset) Color(0xFFF43F5E) else Color(0xFFF59E0B)
            val sunCy = h * 0.54f + sin1 * s * 0.045f

            // Atmospheric horizon bloom
            drawCircle(
                color = rimColor.copy(alpha = 0.24f + 0.08f * sin2),
                radius = s * 0.40f,
                center = Offset(w * 0.50f, sunCy)
            )
            drawAnimatedSun(
                cx = w * 0.50f,
                cy = sunCy,
                coreRadius = s * 0.20f * (1f + 0.04f * sin2),
                phase = phase,
                sin2 = sin2,
                rayCount = 8,
                rayOuterFactor = 1.65f,
                glowAlpha = 0.20f,
                outerColor = rimColor,
                bodyColor = primaryColor
            )
            // Glowing horizon line + soft reflection line
            val barStroke = (s * 0.082f).coerceAtLeast(1.6f)
            drawLine(
                color = Color(0xFFFEF08A).copy(alpha = 0.85f + 0.12f * sin2),
                start = Offset(w * 0.12f, h * 0.74f),
                end = Offset(w * 0.88f, h * 0.74f),
                strokeWidth = barStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = primaryColor.copy(alpha = 0.55f + 0.20f * abs(cos1)),
                start = Offset(w * 0.26f + sin1 * w * 0.04f, h * 0.87f),
                end = Offset(w * 0.74f + sin1 * w * 0.04f, h * 0.87f),
                strokeWidth = barStroke * 0.78f,
                cap = StrokeCap.Round
            )
            // Optional pastel twilight cloud if partly/mostly cloudy
            if (code >= 2) {
                drawSculptedCloud(
                    cx = w * 0.64f + sin1 * s * 0.055f,
                    cy = h * 0.58f + cos1 * s * 0.015f,
                    cloudWidth = s * 0.48f,
                    shadowColor = if (isSunset) Color(0xFF9F1239).copy(alpha = 0.65f) else Color(0xFF94A3B8),
                    bodyColor = if (isSunset) Color(0xFFFDBA74) else Color(0xFFFDE68A),
                    crestColor = Color(0xFFFFFBEB)
                )
            }
        }
    }
}

private fun DrawScope.drawAnimatedSun(
    cx: Float,
    cy: Float,
    coreRadius: Float,
    phase: Float,
    sin2: Float,
    rayCount: Int,
    rayOuterFactor: Float,
    glowAlpha: Float,
    outerColor: Color = Color(0xFFF59E0B),
    bodyColor: Color = Color(0xFFFBBF24)
) {
    val center = Offset(cx, cy)
    // Soft solar corona halo
    drawCircle(
        color = outerColor.copy(alpha = glowAlpha + 0.08f * sin2),
        radius = coreRadius * (1.72f + 0.12f * sin2),
        center = center
    )

    // Smoothly rotating 360-degree golden sun rays (1x integer harmonic — seamless wrap)
    val rayStroke = (coreRadius * 0.34f).coerceAtLeast(1.35f)
    rotate(degrees = phase * 360f, pivot = center) {
        val stepDeg = 360.0 / rayCount
        for (i in 0 until rayCount) {
            val angleRad = Math.toRadians(i * stepDeg)
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()
            val innerR = coreRadius * 1.24f
            val outerR = coreRadius * (rayOuterFactor + if (i % 2 == 0) 0.10f else -0.05f)
            drawLine(
                color = outerColor.copy(alpha = 0.92f),
                start = Offset(cx + cosA * innerR, cy + sinA * innerR),
                end = Offset(cx + cosA * outerR, cy + sinA * outerR),
                strokeWidth = rayStroke,
                cap = StrokeCap.Round
            )
        }
    }

    // 3-layer sculpted golden solar sphere
    drawCircle(color = outerColor, radius = coreRadius, center = center)
    drawCircle(color = bodyColor, radius = coreRadius * 0.88f, center = center)
    drawCircle(
        color = Color(0xFFFEF9C3),
        radius = coreRadius * 0.48f,
        center = Offset(cx - coreRadius * 0.22f, cy - coreRadius * 0.22f)
    )
}

/**
 * Draws a sculpted 3-layer cumulus cloud using pure circles + rounded base pill (0 Path/Brush allocations).
 */
private fun DrawScope.drawSculptedCloud(
    cx: Float,
    cy: Float,
    cloudWidth: Float,
    shadowColor: Color,
    bodyColor: Color,
    crestColor: Color
) {
    val ch = cloudWidth * 0.56f
    val pillRadius = ch * 0.35f

    // 1. Soft atmospheric underside shadow
    val shY = cy + ch * 0.09f
    drawCloudSilhouette(cx, shY, cloudWidth, ch, pillRadius, shadowColor)

    // 2. Mid volumetric cloud body
    drawCloudSilhouette(cx, cy, cloudWidth * 0.96f, ch * 0.94f, pillRadius * 0.94f, bodyColor)

    // 3. Sunlit/moonlit upper dome crest
    drawCloudSilhouette(
        cx - cloudWidth * 0.015f,
        cy - ch * 0.07f,
        cloudWidth * 0.88f,
        ch * 0.84f,
        pillRadius * 0.84f,
        crestColor
    )
}

private fun DrawScope.drawCloudSilhouette(
    cx: Float,
    cy: Float,
    cw: Float,
    ch: Float,
    cornerR: Float,
    color: Color
) {
    // Base rounded condensation deck
    val baseW = cw * 0.96f
    val baseH = ch * 0.58f
    drawRoundRect(
        color = color,
        topLeft = Offset(cx - baseW / 2f, cy - baseH * 0.14f),
        size = Size(baseW, baseH),
        cornerRadius = CornerRadius(cornerR, cornerR)
    )
    // Left puff
    drawCircle(
        color = color,
        radius = cw * 0.22f,
        center = Offset(cx - cw * 0.24f, cy + ch * 0.04f)
    )
    // Tall central cumulus dome
    drawCircle(
        color = color,
        radius = cw * 0.285f,
        center = Offset(cx - cw * 0.02f, cy - ch * 0.15f)
    )
    // Right shoulder puff
    drawCircle(
        color = color,
        radius = cw * 0.21f,
        center = Offset(cx + cw * 0.24f, cy + ch * 0.05f)
    )
}

/**
 * Draws a crisp golden-silver crescent moon using reused [outerPath] and [innerPath]
 * (zero per-frame Path allocations, transparent-background safe).
 */
private fun DrawScope.drawCrescentMoon(
    cx: Float,
    cy: Float,
    radius: Float,
    tiltDeg: Float,
    outerPath: Path,
    innerPath: Path
) {
    // Normalize exact sculpted crescent proportions from 24x24 viewport centered at (12, 12)
    val scale = radius / 9.2f
    fun mx(vx: Float) = cx + (vx - 12.2f) * scale
    fun my(vy: Float) = cy + (vy - 12.2f) * scale

    outerPath.reset()
    outerPath.moveTo(mx(12.6f), my(3.0f))
    outerPath.cubicTo(mx(8.0f), my(3.6f), mx(4.5f), my(7.5f), mx(4.5f), my(12.2f))
    outerPath.cubicTo(mx(4.5f), my(17.3f), mx(8.7f), my(21.5f), mx(13.8f), my(21.5f))
    outerPath.cubicTo(mx(17.3f), my(21.5f), mx(20.3f), my(19.6f), mx(21.8f), my(16.7f))
    outerPath.cubicTo(mx(21.0f), my(17.0f), mx(20.1f), my(17.1f), mx(19.2f), my(17.1f))
    outerPath.cubicTo(mx(14.5f), my(17.1f), mx(10.7f), my(13.3f), mx(10.7f), my(8.6f))
    outerPath.cubicTo(mx(10.7f), my(6.5f), mx(11.4f), my(4.6f), mx(12.6f), my(3.0f))
    outerPath.close()

    innerPath.reset()
    innerPath.moveTo(mx(10.8f), my(5.2f))
    innerPath.cubicTo(mx(7.9f), my(6.4f), mx(6.0f), my(9.1f), mx(6.0f), my(12.2f))
    innerPath.cubicTo(mx(6.0f), my(16.3f), mx(9.3f), my(19.6f), mx(13.4f), my(19.6f))
    innerPath.cubicTo(mx(15.4f), my(19.6f), mx(17.2f), my(18.8f), mx(18.5f), my(17.5f))
    innerPath.cubicTo(mx(14.2f), my(17.0f), mx(10.5f), my(13.4f), mx(10.5f), my(8.8f))
    innerPath.cubicTo(mx(10.5f), my(7.5f), mx(10.6f), my(6.3f), mx(10.8f), my(5.2f))
    innerPath.close()

    rotate(degrees = tiltDeg, pivot = Offset(cx, cy)) {
        drawPath(path = outerPath, color = Color(0xFFFACC15))
        drawPath(path = innerPath, color = Color(0xFFFEF9C3))
    }
}

/**
 * Draws a crisp twinkling 4-point star using pure crossed strokes + luminous core dot.
 */
private fun DrawScope.drawTwinkleStar(
    cx: Float,
    cy: Float,
    radius: Float,
    alpha: Float,
    color: Color
) {
    val a = alpha.coerceIn(0f, 1f)
    val scaledR = radius * (0.72f + 0.34f * a)
    val strokeW = (scaledR * 0.42f).coerceAtLeast(1.0f)
    drawLine(
        color = color.copy(alpha = a),
        start = Offset(cx - scaledR, cy),
        end = Offset(cx + scaledR, cy),
        strokeWidth = strokeW,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color.copy(alpha = a),
        start = Offset(cx, cy - scaledR),
        end = Offset(cx, cy + scaledR),
        strokeWidth = strokeW,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color.White.copy(alpha = (a * 0.95f).coerceAtMost(1f)),
        radius = scaledR * 0.32f,
        center = Offset(cx, cy)
    )
}
