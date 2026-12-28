package com.example.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Clean Build 18 crystal-clear frosted dark-glass card surface.
 * Keeps the card interior completely free of background shapes or clutter so the
 * realistic live sky shines smoothly behind translucent glass while text remains razor-sharp.
 * All shapes, borders, and brushes are remembered for locked 60/120fps scrolling.
 */
private val GLASS_TOP_SHEEN_BRUSH = Brush.horizontalGradient(
    colors = listOf(
        Color.Transparent,
        Color.White.copy(alpha = 0.28f),
        CyanGlow.copy(alpha = 0.34f),
        Color.White.copy(alpha = 0.28f),
        Color.Transparent
    )
)

private val GLASS_BOTTOM_RIM_BRUSH = Brush.horizontalGradient(
    colors = listOf(
        Color.Transparent,
        Color.White.copy(alpha = 0.10f),
        Color.Transparent
    )
)

private val TELEMETRY_PILL_SHAPE = RoundedCornerShape(50)

@Composable
fun ZephyrGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    accentColor: Color? = null,
    elevated: Boolean = false,
    borderWidth: Dp = 1.05.dp,
    shimmerEnabled: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val sharedPhase = if (shimmerEnabled) {
        com.example.ui.components.LocalSharedWeatherIconPhase.current
    } else {
        null
    }

    val borderStroke = remember(accentColor, borderWidth) {
        val borderBrush = if (accentColor != null) {
            Brush.verticalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.68f),
                    GlassRimSpecular.copy(alpha = 0.30f),
                    accentColor.copy(alpha = 0.22f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    GlassRimSpecular.copy(alpha = 0.44f),
                    GlassRimSpecular.copy(alpha = 0.20f),
                    GlassRimSpecular.copy(alpha = 0.24f)
                )
            )
        }
        BorderStroke(borderWidth, borderBrush)
    }

    val fillBrush = remember(elevated) {
        val topFill = if (elevated) {
            Color.White.copy(alpha = 0.17f)
        } else {
            Color.White.copy(alpha = 0.13f)
        }
        val midFill = if (elevated) {
            GlassSurfaceElevatedTop.copy(alpha = 0.30f)
        } else {
            GlassSurfaceTop.copy(alpha = 0.23f)
        }
        val bottomFill = if (elevated) {
            GlassSurfaceElevatedBottom.copy(alpha = 0.38f)
        } else {
            GlassSurfaceBottom.copy(alpha = 0.30f)
        }
        Brush.verticalGradient(
            colors = listOf(topFill, midFill, bottomFill)
        )
    }

    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = borderStroke
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(fillBrush)
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val inset = cornerRadius.toPx().coerceAtMost(w * 0.25f)
                    val topY = 0.9.dp.toPx()
                    val topStroke = 1.1.dp.toPx()
                    val bottomY = h - 0.8.dp.toPx()
                    val bottomStroke = 0.85.dp.toPx()
                    val bandW = (w * 0.34f).coerceAtLeast(1f)
                    // Pre-compile the shimmer gradient ONCE per card size change (0 per-frame Skia shader allocs)
                    val cachedGlintBrush = if (shimmerEnabled && w > 0f && h > 0f) {
                        Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.08f),
                                CyanGlow.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            start = Offset(-bandW, 0f),
                            end = Offset(bandW, h * 0.65f)
                        )
                    } else {
                        null
                    }
                    onDrawBehind {
                        drawLine(
                            brush = GLASS_TOP_SHEEN_BRUSH,
                            start = Offset(inset, topY),
                            end = Offset(w - inset, topY),
                            strokeWidth = topStroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            brush = GLASS_BOTTOM_RIM_BRUSH,
                            start = Offset(inset, bottomY),
                            end = Offset(w - inset, bottomY),
                            strokeWidth = bottomStroke,
                            cap = StrokeCap.Round
                        )
                        val phaseVal = sharedPhase?.value
                        if (cachedGlintBrush != null && phaseVal != null) {
                            val sweepX = (-0.35f + phaseVal * 1.7f) * w
                            translate(left = sweepX) {
                                drawRect(
                                    brush = cachedGlintBrush,
                                    topLeft = Offset(-bandW, 0f),
                                    size = Size(bandW * 2f, h)
                                )
                            }
                        }
                    }
                },
            content = content
        )
    }
}

/**
 * Circular frosted-glass icon medallion used for card headers and Bento telemetry tiles.
 */
@Composable
fun ZephyrIconBadge(
    icon: ImageVector,
    tint: Color,
    contentDescription: String? = null,
    badgeSize: Dp = 32.dp,
    iconSize: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val badgeBorder = remember(tint) {
        BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    tint.copy(alpha = 0.60f),
                    tint.copy(alpha = 0.20f)
                )
            )
        )
    }
    Surface(
        shape = CircleShape,
        color = tint.copy(alpha = 0.18f),
        border = badgeBorder,
        modifier = modifier.size(badgeSize)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Sleek precision micro-gauge bar for Bento telemetry tiles (UV spectrum, Humidity, Wind, Pressure).
 */
@Composable
fun ZephyrTelemetryBar(
    progress: Float,
    gradientColors: List<Color>,
    showFullSpectrumTrack: Boolean = false,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0.03f, 0.97f)
    val gradientBrush = remember(gradientColors) { Brush.horizontalGradient(gradientColors) }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(TELEMETRY_PILL_SHAPE)
    ) {
        val barHeight = 5.dp.toPx()
        val barTop = (size.height - barHeight) / 2f
        val corner = CornerRadius(barHeight / 2f, barHeight / 2f)

        if (showFullSpectrumTrack) {
            drawRoundRect(
                brush = gradientBrush,
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barHeight),
                cornerRadius = corner,
                alpha = 0.88f
            )
        } else {
            drawRoundRect(
                color = Color.White.copy(alpha = 0.14f),
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barHeight),
                cornerRadius = corner
            )
            drawRoundRect(
                brush = gradientBrush,
                topLeft = Offset(0f, barTop),
                size = Size((size.width * clamped).coerceAtLeast(barHeight), barHeight),
                cornerRadius = corner
            )
        }

        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val maxDotX = (size.width - barHeight).coerceAtLeast(barHeight)
        val dotX = (size.width * clamped).coerceIn(barHeight, maxDotX)
        val dotY = size.height / 2f
        drawCircle(
            color = CyanGlow.copy(alpha = 0.42f),
            radius = 5.2.dp.toPx(),
            center = Offset(dotX, dotY)
        )
        drawCircle(
            color = Color.White,
            radius = 3.2.dp.toPx(),
            center = Offset(dotX, dotY)
        )
    }
}

/**
 * Sleek, zero-allocation live trend sparkline for Bento metric cards.
 * Plots a smooth cubic trend curve with a translucent gradient fill and glowing "now" anchor dot.
 */
@Composable
fun ZephyrTrendSparkline(
    values: List<Float>,
    accentColor: Color,
    endAccentColor: Color = CyanGlow,
    modifier: Modifier = Modifier
) {
    val linePath = remember { androidx.compose.ui.graphics.Path() }
    val fillPath = remember { androidx.compose.ui.graphics.Path() }
    val lineBrush = remember(accentColor, endAccentColor) {
        Brush.horizontalGradient(listOf(accentColor, endAccentColor))
    }
    val fillBrush = remember(accentColor) {
        Brush.verticalGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.30f),
                accentColor.copy(alpha = 0.06f),
                Color.Transparent
            )
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
    ) {
        val pts = if (values.size >= 2) values else listOf(0.5f, 0.5f)
        val w = size.width
        val h = size.height
        val padX = 4.dp.toPx()
        val padTop = 4.dp.toPx()
        val padBottom = 4.dp.toPx()
        val usableW = (w - padX * 2f).coerceAtLeast(8f)
        val usableH = (h - padTop - padBottom).coerceAtLeast(6f)

        val minV = pts.minOrNull() ?: 0f
        val maxV = pts.maxOrNull() ?: 1f
        val span = (maxV - minV).let { if (it < 0.001f) 1f else it }
        val isFlat = (maxV - minV) < 0.001f

        // Subtle horizon baseline
        drawLine(
            color = Color.White.copy(alpha = 0.10f),
            start = Offset(padX, h - padBottom),
            end = Offset(w - padX, h - padBottom),
            strokeWidth = 0.8.dp.toPx()
        )

        fun pointX(i: Int): Float = padX + (i.toFloat() / (pts.size - 1).coerceAtLeast(1)) * usableW
        fun pointY(v: Float): Float {
            val norm = if (isFlat) 0.5f else ((v - minV) / span).coerceIn(0f, 1f)
            return padTop + (1f - norm) * usableH
        }

        linePath.reset()
        fillPath.reset()

        val firstX = pointX(0)
        val firstY = pointY(pts[0])
        linePath.moveTo(firstX, firstY)
        fillPath.moveTo(firstX, h - padBottom)
        fillPath.lineTo(firstX, firstY)

        for (i in 1 until pts.size) {
            val prevX = pointX(i - 1)
            val prevY = pointY(pts[i - 1])
            val currX = pointX(i)
            val currY = pointY(pts[i])
            val midX = (prevX + currX) * 0.5f
            linePath.cubicTo(midX, prevY, midX, currY, currX, currY)
            fillPath.cubicTo(midX, prevY, midX, currY, currX, currY)
        }

        val lastX = pointX(pts.lastIndex)
        val lastY = pointY(pts.last())
        fillPath.lineTo(lastX, h - padBottom)
        fillPath.close()

        drawPath(path = fillPath, brush = fillBrush)
        drawPath(
            path = linePath,
            brush = lineBrush,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 2.0.dp.toPx(),
                cap = StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round
            )
        )

        // Glowing current-time anchor dot (left) + forecast endpoint dot (right)
        drawCircle(
            color = accentColor.copy(alpha = 0.34f),
            radius = 5.2.dp.toPx(),
            center = Offset(firstX, firstY)
        )
        drawCircle(
            color = Color.White,
            radius = 2.6.dp.toPx(),
            center = Offset(firstX, firstY)
        )
        drawCircle(
            color = endAccentColor,
            radius = 2.2.dp.toPx(),
            center = Offset(lastX, lastY)
        )
    }
}

private val ZephyrEmphasizedDecelerateEasing = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

/**
 * Hardware-accelerated, zero-recomposition entrance reveal that smoothly fades and glides cards
 * in with a flagship Emphasized Decelerate curve strictly inside the GPU `graphicsLayer` draw pass.
 *
 * Alpha leads slightly ahead of the subtle vertical glide & scale settle for crisp 120Hz responsiveness,
 * and once an item's [revealKey] begins settling, it is recorded in [revealedKeys] so fast scrolling
 * back and forth never causes re-blinking or stuck invisible cards.
 */
@Composable
fun Modifier.zephyrSmoothReveal(
    revealKey: Any,
    revealedKeys: MutableSet<Any>? = null,
    delayMillis: Int = 0,
    durationMillis: Int = 260,
    slideDistanceDp: Dp = 12.dp
): Modifier {
    val pausedState = com.example.ui.components.LocalWeatherAnimationsPaused.current
    val skipReveal = remember(revealKey, revealedKeys) {
        val isAlreadyDone = revealedKeys?.contains(revealKey) == true
        if (isAlreadyDone) {
            true
        } else {
            val isCurrentlyScrolling = androidx.compose.runtime.snapshots.Snapshot.withoutReadObservation {
                pausedState.value
            }
            if (isCurrentlyScrolling) {
                revealedKeys?.add(revealKey)
                true
            } else {
                false
            }
        }
    }
    if (skipReveal) return this

    val progress = remember(revealKey) { Animatable(0f) }
    val slidePx = with(LocalDensity.current) { slideDistanceDp.toPx() }

    LaunchedEffect(revealKey) {
        try {
            if (delayMillis > 0) {
                delay(delayMillis.coerceAtMost(90).toLong())
            }
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = durationMillis.coerceIn(160, 280),
                    easing = ZephyrEmphasizedDecelerateEasing
                )
            )
        } finally {
            revealedKeys?.add(revealKey)
        }
    }

    return this.graphicsLayer {
        val p = progress.value
        if (p < 0.999f) {
            alpha = (p / 0.72f).coerceIn(0f, 1f)
            translationY = (1f - p) * slidePx
            val scale = 0.988f + 0.012f * p
            scaleX = scale
            scaleY = scale
        }
    }
}



