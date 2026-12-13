package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.ui.WeatherNavTab
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.VioletStorm
import com.example.ui.theme.WeatherIcons
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.launch

private data class NavBarTabSpec(
    val tab: WeatherNavTab,
    val label: String,
    val icon: ImageVector,
    val tag: String,
    val accentPrimary: Color,
    val accentSecondary: Color
)

/**
 * Floating Liquid Glass Bottom Navigation Bar with:
 * - Spring-physics gliding glass capsule with subtle liquid-droplet velocity stretch
 * - Traveling top caustic light glint tracking the active tab
 * - Distinct per-tab micro-animations (sunbeam tilt, radar sweep spin, shutter snap, pin hop, gear detent)
 *   plus an expanding radial luminous halo burst on selection
 * - Zero idle CPU cost (all micro-animations settle and stop completely once finished)
 */
@Composable
fun ZephyrBottomNavBar(
    activeTab: WeatherNavTab,
    language: AppLanguage = AppLanguage.ENGLISH,
    hasAppUpdateAvailable: Boolean = false,
    onSelectTab: (WeatherNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val items = remember(language) {
        listOf(
            NavBarTabSpec(
                tab = WeatherNavTab.FORECAST,
                label = if (language == AppLanguage.GREEK) "Καιρός" else "Forecast",
                icon = WeatherIcons.PartlySunny,
                tag = "nav_tab_forecast",
                accentPrimary = AmberSol,
                accentSecondary = CyanZephyr
            ),
            NavBarTabSpec(
                tab = WeatherNavTab.RADAR,
                label = if (language == AppLanguage.GREEK) "Ραντάρ" else "Radar",
                icon = WeatherIcons.NavRadarActive,
                tag = "nav_tab_radar",
                accentPrimary = CyanZephyr,
                accentSecondary = EmeraldBreeze
            ),
            NavBarTabSpec(
                tab = WeatherNavTab.CAMERAS,
                label = if (language == AppLanguage.GREEK) "Κάμερες" else "Cameras",
                icon = WeatherIcons.NavCamerasActive,
                tag = "nav_tab_cameras",
                accentPrimary = VioletStorm,
                accentSecondary = CyanZephyr
            ),
            NavBarTabSpec(
                tab = WeatherNavTab.CITIES,
                label = if (language == AppLanguage.GREEK) "Πόλεις" else "Cities",
                icon = WeatherIcons.NavCitiesActive,
                tag = "nav_tab_cities",
                accentPrimary = EmeraldBreeze,
                accentSecondary = AmberSol
            ),
            NavBarTabSpec(
                tab = WeatherNavTab.SETTINGS,
                label = if (language == AppLanguage.GREEK) "Ρυθμίσεις" else "Settings",
                icon = WeatherIcons.NavSettingsActive,
                tag = "nav_tab_settings",
                accentPrimary = CyanGlow,
                accentSecondary = VioletStorm
            )
        )
    }

    val selectedIndex = items.indexOfFirst { it.tab == activeTab }.coerceAtLeast(0)
    val selectedSpec = items[selectedIndex]

    // Continuous spring-animated pill position (0f .. items.lastIndex)
    val pillIndexAnim = remember { Animatable(selectedIndex.toFloat()) }
    // One-shot micro-burst animation (0f -> 1f) whenever the user switches tabs
    val selectionBurstAnim = remember { Animatable(1f) }
    var lastAnimatedTabIndex by remember { mutableIntStateOf(selectedIndex) }

    LaunchedEffect(selectedIndex) {
        val isSwitch = selectedIndex != lastAnimatedTabIndex
        lastAnimatedTabIndex = selectedIndex
        launch {
            pillIndexAnim.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = 430f
                )
            )
        }
        if (isSwitch) {
            launch {
                selectionBurstAnim.snapTo(0f)
                selectionBurstAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 440, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    val activeAccentPrimary by animateColorAsState(
        targetValue = selectedSpec.accentPrimary,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "navAccentPrimary"
    )
    val activeAccentSecondary by animateColorAsState(
        targetValue = selectedSpec.accentSecondary,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "navAccentSecondary"
    )

    // Pre-allocated transparent crystal Liquid Glass brushes (zero black backdrop, zero per-frame allocations)
    val barOuterBorder = remember {
        BorderStroke(
            width = 1.15.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.50f),
                    CyanGlow.copy(alpha = 0.44f),
                    Color.White.copy(alpha = 0.24f),
                    EmeraldBreeze.copy(alpha = 0.42f)
                )
            )
        )
    }
    val barGlassSheen = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.08f),
                Color(0xFF0E2542).copy(alpha = 0.18f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("weather_bottom_bar"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = Color(0xFF122947).copy(alpha = 0.26f),
            border = barOuterBorder,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(barGlassSheen)
                    // Traveling luminous top caustic refraction glint aligned to the gliding pill
                    .drawBehind {
                        val slotCount = items.size.coerceAtLeast(1)
                        val padPx = 5.dp.toPx()
                        val usableWidth = (size.width - padPx * 2f).coerceAtLeast(1f)
                        val slotWidth = usableWidth / slotCount
                        val glintCenterX = padPx + (pillIndexAnim.value + 0.5f) * slotWidth
                        val glintHalfW = slotWidth * 0.90f
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.65f),
                                    activeAccentPrimary.copy(alpha = 0.88f),
                                    Color.White.copy(alpha = 0.65f),
                                    Color.Transparent
                                ),
                                startX = glintCenterX - glintHalfW,
                                endX = glintCenterX + glintHalfW
                            ),
                            topLeft = Offset(0f, 0f),
                            size = Size(size.width, 1.4.dp.toPx())
                        )
                    }
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 5.dp, vertical = 5.dp)
                ) {
                    val slotCount = items.size.coerceAtLeast(1)
                    val slotWidthDp = maxWidth / slotCount
                    val density = LocalDensity.current
                    val slotWidthPx = with(density) { slotWidthDp.toPx() }
                    val navHeight = 60.dp

                    // 1. Gliding Liquid Glass Active Pill (GPU-translated + liquid velocity stretch)
                    Box(
                        modifier = Modifier
                            .width(slotWidthDp)
                            .height(navHeight)
                            .graphicsLayer {
                                val currentPos = pillIndexAnim.value
                                val travelDelta = abs(selectedIndex - currentPos).coerceIn(0f, 1.5f)
                                translationX = currentPos * slotWidthPx
                                // Tactile liquid-droplet horizontal stretch while sliding between tabs
                                scaleX = 1f + travelDelta * 0.13f
                                scaleY = 1f - travelDelta * 0.055f
                            }
                            .padding(horizontal = 2.dp, vertical = 1.dp)
                            .drawBehind {
                                val cornerPx = 23.dp.toPx()
                                val corner = CornerRadius(cornerPx, cornerPx)
                                // Soft ambient glow inside the gliding capsule
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            activeAccentPrimary.copy(alpha = 0.27f),
                                            activeAccentSecondary.copy(alpha = 0.12f),
                                            Color.White.copy(alpha = 0.05f)
                                        )
                                    ),
                                    cornerRadius = corner
                                )
                                // Crisp refractive glass rim border
                                drawRoundRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            activeAccentPrimary.copy(alpha = 0.78f),
                                            Color.White.copy(alpha = 0.36f),
                                            activeAccentSecondary.copy(alpha = 0.62f)
                                        )
                                    ),
                                    cornerRadius = corner,
                                    style = Stroke(width = 1.05.dp.toPx())
                                )
                                // Sleek luminous bottom indicator bar that glides inside the pill
                                val barW = 20.dp.toPx()
                                val barH = 3.dp.toPx()
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(activeAccentPrimary, activeAccentSecondary)
                                    ),
                                    topLeft = Offset((size.width - barW) / 2f, size.height - barH - 4.dp.toPx()),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(barH, barH)
                                )
                            }
                    )

                    // 2. Interactive Tab Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(navHeight),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEachIndexed { index, item ->
                            val isSelected = index == selectedIndex
                            val interactionSource = remember(item.tab) { MutableInteractionSource() }
                            val isPressed by interactionSource.collectIsPressedAsState()

                            val pressScale by animateFloatAsState(
                                targetValue = if (isPressed) 0.90f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessHigh
                                ),
                                label = "navPress_${item.tab.name}"
                            )
                            val activeScale by animateFloatAsState(
                                targetValue = if (isSelected) 1.12f else 0.94f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "navScale_${item.tab.name}"
                            )
                            val activeLiftPx by animateFloatAsState(
                                targetValue = if (isSelected) -3.5f else 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "navLift_${item.tab.name}"
                            )
                            val labelColor by animateColorAsState(
                                targetValue = if (isSelected) Color.White else Color.White.copy(alpha = 0.76f),
                                animationSpec = tween(durationMillis = 180),
                                label = "navLabelColor_${item.tab.name}"
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null
                                    ) {
                                        if (!isSelected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onSelectTab(item.tab)
                                    }
                                    .testTag(item.tag),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = 6.dp, bottom = 9.dp, start = 2.dp, end = 2.dp)
                                        .graphicsLayer {
                                            scaleX = pressScale
                                            scaleY = pressScale
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .drawBehind {
                                                // Subtle steady radial aura + crisp expanding selection halo burst
                                                if (isSelected) {
                                                    val p = selectionBurstAnim.value
                                                    drawCircle(
                                                        brush = Brush.radialGradient(
                                                            colors = listOf(
                                                                item.accentPrimary.copy(alpha = 0.34f),
                                                                Color.Transparent
                                                            )
                                                        ),
                                                        radius = size.minDimension * 0.56f
                                                    )
                                                    if (p < 0.99f) {
                                                        val ringAlpha = ((1f - p) * 0.72f).coerceIn(0f, 1f)
                                                        val ringRadius = size.minDimension * (0.28f + 0.54f * p)
                                                        drawCircle(
                                                            color = item.accentPrimary.copy(alpha = ringAlpha),
                                                            radius = ringRadius,
                                                            style = Stroke(width = (2.1.dp.toPx() * (1f - p * 0.65f)).coerceAtLeast(0.6f))
                                                        )
                                                        // Extra crisp camera flash glint on Cameras tab selection
                                                        if (item.tab == WeatherNavTab.CAMERAS && p < 0.45f) {
                                                            val flashAlpha = sin((p / 0.45f) * PI).toFloat() * 0.55f
                                                            drawCircle(
                                                                color = Color.White.copy(alpha = flashAlpha),
                                                                radius = size.minDimension * 0.42f
                                                            )
                                                        }
                                                    }
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = item.label,
                                            tint = Color.Unspecified,
                                            modifier = Modifier
                                                .size(23.dp)
                                                .graphicsLayer {
                                                    val p = if (isSelected) selectionBurstAnim.value else 1f
                                                    val burstActive = isSelected && p < 0.995f
                                                    var extraScaleX = 1f
                                                    var extraScaleY = 1f
                                                    var extraRotation = 0f
                                                    var extraTranslateY = 0f

                                                    if (burstActive) {
                                                        when (item.tab) {
                                                            WeatherNavTab.FORECAST -> {
                                                                // Joyful sunbeam tilt & gentle bounce
                                                                extraRotation = sin(p * 2f * PI).toFloat() * (1f - p) * 15f
                                                                val hop = sin(p * PI).toFloat()
                                                                extraTranslateY = -4.5f * hop
                                                                extraScaleX = 1f + 0.08f * hop
                                                                extraScaleY = 1f + 0.08f * hop
                                                            }
                                                            WeatherNavTab.RADAR -> {
                                                                // Crisp 360° radar sweep spin
                                                                extraRotation = p * 360f
                                                                val pulse = sin(p * PI).toFloat()
                                                                extraScaleX = 1f + 0.07f * pulse
                                                                extraScaleY = 1f + 0.07f * pulse
                                                            }
                                                            WeatherNavTab.CAMERAS -> {
                                                                // Playful shutter snap squash & pop
                                                                val snap = if (p < 0.32f) {
                                                                    1f - 0.16f * sin((p / 0.32f) * PI).toFloat()
                                                                } else {
                                                                    1f + 0.12f * sin(((p - 0.32f) / 0.68f) * PI).toFloat()
                                                                }
                                                                extraScaleX = snap
                                                                extraScaleY = snap
                                                            }
                                                            WeatherNavTab.CITIES -> {
                                                                // Bouncy map-pin hop & elastic settle
                                                                val hop = sin(p * PI).toFloat()
                                                                extraTranslateY = -8.5f * hop
                                                                extraScaleX = 1f - 0.07f * hop
                                                                extraScaleY = 1f + 0.10f * hop
                                                            }
                                                            WeatherNavTab.SETTINGS -> {
                                                                // Precision mechanical gear quarter-turn
                                                                extraRotation = p * 90f
                                                            }
                                                        }
                                                    }

                                                    scaleX = activeScale * extraScaleX
                                                    scaleY = activeScale * extraScaleY
                                                    rotationZ = extraRotation
                                                    translationY = activeLiftPx + extraTranslateY
                                                    alpha = if (isSelected) 1f else 0.84f
                                                }
                                        )

                                        // Subtle glowing update badge on Settings when a newer GitHub Release is available
                                        if (item.tab == WeatherNavTab.SETTINGS && hasAppUpdateAvailable) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .align(Alignment.TopEnd)
                                                    .clip(CircleShape)
                                                    .background(EmeraldBreeze)
                                                    .border(1.dp, Color(0xFF06152B), CircleShape)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(1.dp))

                                    Text(
                                        text = item.label,
                                        fontSize = 10.5.sp,
                                        lineHeight = 12.sp,
                                        letterSpacing = (-0.15).sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = labelColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
