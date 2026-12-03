package com.example.ui.theme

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Reusable directional frosted-glass surface with a luminous top specular rim and
 * vertical obsidian-navy atmospheric depth. All shapes, borders, and brushes are
 * remembered to eliminate per-recomposition heap churn during LazyColumn scrolling.
 */
@Composable
fun ZephyrGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    accentColor: Color? = null,
    elevated: Boolean = false,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val borderStroke = remember(accentColor, borderWidth) {
        val borderBrush = if (accentColor != null) {
            Brush.verticalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.65f),
                    GlassRimSpecular.copy(alpha = 0.16f),
                    accentColor.copy(alpha = 0.22f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    GlassRimSpecular.copy(alpha = 0.28f),
                    GlassRimSpecular.copy(alpha = 0.10f),
                    GlassRimSpecular.copy(alpha = 0.05f)
                )
            )
        }
        BorderStroke(borderWidth, borderBrush)
    }
    val fillBrush = remember(accentColor, elevated) {
        val topFill = if (elevated) {
            GlassSurfaceElevatedTop.copy(alpha = 0.66f)
        } else {
            GlassSurfaceTop.copy(alpha = 0.52f)
        }
        val bottomFill = if (elevated) {
            GlassSurfaceElevatedBottom.copy(alpha = 0.78f)
        } else {
            GlassSurfaceBottom.copy(alpha = 0.66f)
        }
        Brush.verticalGradient(
            colors = listOf(
                if (accentColor != null) accentColor.copy(alpha = 0.12f) else topFill,
                topFill,
                bottomFill
            )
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
                .background(fillBrush),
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
            width = 0.9.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    tint.copy(alpha = 0.55f),
                    tint.copy(alpha = 0.18f)
                )
            )
        )
    }
    Surface(
        shape = CircleShape,
        color = tint.copy(alpha = 0.16f),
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
    val pillShape = remember { RoundedCornerShape(50) }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(pillShape)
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
                alpha = 0.85f
            )
        } else {
            drawRoundRect(
                color = Color.White.copy(alpha = 0.12f),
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

        val dotX = (size.width * clamped).coerceIn(barHeight, size.width - barHeight)
        val dotY = size.height / 2f
        drawCircle(
            color = Color(0xFF071324).copy(alpha = 0.85f),
            radius = 4.6.dp.toPx(),
            center = Offset(dotX, dotY)
        )
        drawCircle(
            color = Color.White,
            radius = 3.2.dp.toPx(),
            center = Offset(dotX, dotY)
        )
    }
}
