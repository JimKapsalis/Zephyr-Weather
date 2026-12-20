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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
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
 * Maps a horizontal pointer coordinate inside the dock track to a continuous tab position
 * in `0f .. (tabCount - 1).toFloat()` for smooth 1:1 drag-to-scrub capsule tracking.
 */
internal fun resolveNavDragFraction(
    pointerX: Float,
    containerWidthPx: Float,
    tabCount: Int
): Float {
    if (tabCount <= 1 || containerWidthPx <= 0f) return 0f
    val slotWidth = containerWidthPx / tabCount
    return ((pointerX - slotWidth * 0.5f) / slotWidth).coerceIn(0f, (tabCount - 1).toFloat())
}

/**
 * Maps a horizontal pointer coordinate inside the dock track to the nearest tab index.
 */
internal fun resolveNavTabIndex(
    pointerX: Float,
    containerWidthPx: Float,
    tabCount: Int
): Int {
    if (tabCount <= 1 || containerWidthPx <= 0f) return 0
    val slotWidth = containerWidthPx / tabCount
    return (pointerX / slotWidth).toInt().coerceIn(0, tabCount - 1)
}

/**
 * High-visibility Floating Frosted Liquid Glass Bottom Navigation Bar with:
 * - Rich translucent sapphire-glass contrast and shadowed labels so every icon & title is easy to read
 *   over sunny skies, clouds, radar maps, and live cameras
 * - Strictly upright, non-flipping icons (zero spinning, zero tilting, zero squash/stretch warping)
 * - Smooth horizontal drag-to-scrub across sections with 1:1 pill tracking and haptic detents on every tab
 * - Zero idle CPU cost (all animations settle and stop completely once finished)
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
    val coroutineScope = rememberCoroutineScope()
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
    val latestItems by rememberUpdatedState(items)
    val latestOnSelectTab by rememberUpdatedState(onSelectTab)
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)

    // Continuous spring-animated pill position (0f .. items.lastIndex)
    val pillIndexAnim = remember { Animatable(selectedIndex.toFloat()) }
    // One-shot micro-burst animation (0f -> 1f) whenever the user switches tabs
    val selectionBurstAnim = remember { Animatable(1f) }
    var lastAnimatedTabIndex by remember { mutableIntStateOf(selectedIndex) }

    // Continuous drag-to-scrub state
    var isDraggingBar by remember { mutableStateOf(false) }
    var dragPillFraction by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var hoveredDragIndex by remember { mutableIntStateOf(selectedIndex) }

    val highlightedIndex = if (isDraggingBar) hoveredDragIndex else selectedIndex
    val highlightedSpec = items[highlightedIndex.coerceIn(0, items.lastIndex)]

    LaunchedEffect(selectedIndex, isDraggingBar) {
        if (isDraggingBar) return@LaunchedEffect
        val isSwitch = selectedIndex != lastAnimatedTabIndex
        lastAnimatedTabIndex = selectedIndex
        launch {
            pillIndexAnim.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = 460f
                )
            )
        }
        if (isSwitch) {
            launch {
                selectionBurstAnim.snapTo(0f)
                selectionBurstAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    val activeAccentPrimary by animateColorAsState(
        targetValue = highlightedSpec.accentPrimary,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "navAccentPrimary"
    )
    val activeAccentSecondary by animateColorAsState(
        targetValue = highlightedSpec.accentSecondary,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "navAccentSecondary"
    )

    // High-contrast frosted Liquid Glass brushes (clearly visible on bright & dark screens without a harsh black strip)
    val barOuterBorder = remember(isDraggingBar) {
        BorderStroke(
            width = if (isDraggingBar) 1.5.dp else 1.3.dp,
            brush = Brush.linearGradient(
                colors = if (isDraggingBar) {
                    listOf(
                        Color.White.copy(alpha = 0.82f),
                        CyanGlow.copy(alpha = 0.78f),
                        Color.White.copy(alpha = 0.50f),
                        EmeraldBreeze.copy(alpha = 0.74f)
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.62f),
                        CyanGlow.copy(alpha = 0.56f),
                        Color.White.copy(alpha = 0.34f),
                        EmeraldBreeze.copy(alpha = 0.50f)
                    )
                }
            )
        )
    }
    val barGlassSheen = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                Color(0xFF15345C).copy(alpha = 0.18f),
                Color(0xFF06152B).copy(alpha = 0.42f)
            )
        )
    }
    val labelShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.58f),
            offset = Offset(0f, 1.2f),
            blurRadius = 3.5f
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
            color = Color(0xFF0A1D38).copy(alpha = 0.76f),
            border = barOuterBorder,
            shadowElevation = 6.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(barGlassSheen)
                    // Traveling luminous top caustic refraction glint aligned to the active/dragged pill
                    .drawBehind {
                        val slotCount = items.size.coerceAtLeast(1)
                        val padPx = 6.dp.toPx()
                        val usableWidth = (size.width - padPx * 2f).coerceAtLeast(1f)
                        val slotWidth = usableWidth / slotCount
                        val currentPos = if (isDraggingBar) dragPillFraction else pillIndexAnim.value
                        val glintCenterX = padPx + (currentPos + 0.5f) * slotWidth
                        val glintHalfW = slotWidth * 0.95f
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.72f),
                                    activeAccentPrimary.copy(alpha = 0.96f),
                                    Color.White.copy(alpha = 0.72f),
                                    Color.Transparent
                                ),
                                startX = glintCenterX - glintHalfW,
                                endX = glintCenterX + glintHalfW
                            ),
                            topLeft = Offset(0f, 0f),
                            size = Size(size.width, 1.8.dp.toPx())
                        )
                    }
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                ) {
                    val slotCount = items.size.coerceAtLeast(1)
                    val slotWidthDp = maxWidth / slotCount
                    val density = LocalDensity.current
                    val slotWidthPx = with(density) { slotWidthDp.toPx() }
                    val totalTrackWidthPx = (slotWidthPx * slotCount).coerceAtLeast(1f)
                    val navHeight = 64.dp

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(navHeight)
                            .pointerInput(slotCount, totalTrackWidthPx) {
                                val touchSlop = viewConfiguration.touchSlop
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val pointerId = down.id
                                    val startX = down.position.x
                                    var totalDx = 0f
                                    var totalDy = 0f
                                    var dragging = false
                                    var lastHapticIdx = latestSelectedIndex

                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                        if (!change.pressed) {
                                            if (dragging) {
                                                change.consume()
                                                val targetIdx = resolveNavTabIndex(
                                                    pointerX = change.position.x,
                                                    containerWidthPx = totalTrackWidthPx,
                                                    tabCount = slotCount
                                                )
                                                val targetFraction = dragPillFraction
                                                isDraggingBar = false
                                                hoveredDragIndex = targetIdx
                                                coroutineScope.launch {
                                                    pillIndexAnim.snapTo(targetFraction)
                                                    pillIndexAnim.animateTo(
                                                        targetValue = targetIdx.toFloat(),
                                                        animationSpec = spring(
                                                            dampingRatio = 0.84f,
                                                            stiffness = 480f
                                                        )
                                                    )
                                                }
                                                val currentTab = latestItems.getOrNull(targetIdx)?.tab
                                                if (currentTab != null && targetIdx != latestSelectedIndex) {
                                                    latestOnSelectTab(currentTab)
                                                }
                                            }
                                            break
                                        }

                                        val delta = change.positionChange()
                                        totalDx += delta.x
                                        totalDy += delta.y

                                        if (!dragging && abs(totalDx) > touchSlop && abs(totalDx) >= abs(totalDy) * 0.7f) {
                                            dragging = true
                                            isDraggingBar = true
                                            val initialIdx = resolveNavTabIndex(
                                                pointerX = startX,
                                                containerWidthPx = totalTrackWidthPx,
                                                tabCount = slotCount
                                            )
                                            lastHapticIdx = initialIdx
                                            hoveredDragIndex = initialIdx
                                            dragPillFraction = resolveNavDragFraction(
                                                pointerX = change.position.x,
                                                containerWidthPx = totalTrackWidthPx,
                                                tabCount = slotCount
                                            )
                                            coroutineScope.launch {
                                                pillIndexAnim.snapTo(dragPillFraction)
                                            }
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }

                                        if (dragging) {
                                            change.consume()
                                            val newFrac = resolveNavDragFraction(
                                                pointerX = change.position.x,
                                                containerWidthPx = totalTrackWidthPx,
                                                tabCount = slotCount
                                            )
                                            val newIdx = resolveNavTabIndex(
                                                pointerX = change.position.x,
                                                containerWidthPx = totalTrackWidthPx,
                                                tabCount = slotCount
                                            )
                                            dragPillFraction = newFrac
                                            hoveredDragIndex = newIdx
                                            if (newIdx != lastHapticIdx) {
                                                lastHapticIdx = newIdx
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    }

                                    // Safety cleanup if gesture was cancelled unexpectedly
                                    if (isDraggingBar) {
                                        val finalFrac = dragPillFraction
                                        val fallbackIdx = latestSelectedIndex
                                        isDraggingBar = false
                                        hoveredDragIndex = fallbackIdx
                                        coroutineScope.launch {
                                            pillIndexAnim.snapTo(finalFrac)
                                            pillIndexAnim.animateTo(
                                                targetValue = fallbackIdx.toFloat(),
                                                animationSpec = spring(
                                                    dampingRatio = 0.84f,
                                                    stiffness = 460f
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                    ) {
                        // 1. Crisp, Upright Gliding Glass Active Pill (zero warping, zero flipping)
                        Box(
                            modifier = Modifier
                                .width(slotWidthDp)
                                .height(navHeight)
                                .graphicsLayer {
                                    val currentPos = if (isDraggingBar) dragPillFraction else pillIndexAnim.value
                                    translationX = currentPos * slotWidthPx
                                }
                                .padding(horizontal = 2.dp, vertical = 2.dp)
                                .drawBehind {
                                    val cornerPx = 24.dp.toPx()
                                    val corner = CornerRadius(cornerPx, cornerPx)
                                    // Crisp high-visibility frosted pill fill
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                activeAccentPrimary.copy(alpha = if (isDraggingBar) 0.40f else 0.34f),
                                                activeAccentSecondary.copy(alpha = if (isDraggingBar) 0.24f else 0.18f),
                                                Color.White.copy(alpha = 0.10f)
                                            )
                                        ),
                                        cornerRadius = corner
                                    )
                                    // Luminous crisp glass rim border
                                    drawRoundRect(
                                        brush = Brush.linearGradient(
                                            colors = listOf(
                                                activeAccentPrimary.copy(alpha = 0.94f),
                                                Color.White.copy(alpha = 0.56f),
                                                activeAccentSecondary.copy(alpha = 0.82f)
                                            )
                                        ),
                                        cornerRadius = corner,
                                        style = Stroke(width = if (isDraggingBar) 1.55.dp.toPx() else 1.35.dp.toPx())
                                    )
                                    // Vivid bottom indicator bar inside the pill
                                    val barW = 24.dp.toPx()
                                    val barH = 3.2.dp.toPx()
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

                        // 2. Interactive Tab Row (tap directly OR drag horizontally across sections)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(navHeight),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items.forEachIndexed { index, item ->
                                val isSelected = index == selectedIndex
                                val isHighlighted = index == highlightedIndex
                                val interactionSource = remember(item.tab) { MutableInteractionSource() }
                                val isPressed by interactionSource.collectIsPressedAsState()

                                val pressScale by animateFloatAsState(
                                    targetValue = if (isPressed && !isDraggingBar) 0.93f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessHigh
                                    ),
                                    label = "navPress_${item.tab.name}"
                                )
                                val activeScale by animateFloatAsState(
                                    targetValue = when {
                                        isDraggingBar && isHighlighted -> 1.14f
                                        isHighlighted -> 1.09f
                                        else -> 0.96f
                                    },
                                    animationSpec = spring(
                                        dampingRatio = 0.82f,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "navScale_${item.tab.name}"
                                )
                                val activeLiftPx by animateFloatAsState(
                                    targetValue = if (isHighlighted) -2.5f else 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.85f,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "navLift_${item.tab.name}"
                                )
                                val labelColor by animateColorAsState(
                                    targetValue = if (isHighlighted) Color.White else Color.White.copy(alpha = 0.88f),
                                    animationSpec = tween(durationMillis = 150),
                                    label = "navLabelColor_${item.tab.name}"
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(24.dp))
                                        .semantics {
                                            role = Role.Tab
                                            selected = isSelected
                                        }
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
                                                    if (isHighlighted) {
                                                        val p = if (isSelected && !isDraggingBar) selectionBurstAnim.value else 1f
                                                        drawCircle(
                                                            brush = Brush.radialGradient(
                                                                colors = listOf(
                                                                    item.accentPrimary.copy(alpha = 0.42f),
                                                                    Color.Transparent
                                                                )
                                                            ),
                                                            radius = size.minDimension * 0.62f
                                                        )
                                                        if (p < 0.99f) {
                                                            val ringAlpha = ((1f - p) * 0.72f).coerceIn(0f, 1f)
                                                            val ringRadius = size.minDimension * (0.30f + 0.50f * p)
                                                            drawCircle(
                                                                color = item.accentPrimary.copy(alpha = ringAlpha),
                                                                radius = ringRadius,
                                                                style = Stroke(width = (2.dp.toPx() * (1f - p * 0.6f)).coerceAtLeast(0.6f))
                                                            )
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
                                                    .size(24.dp)
                                                    .graphicsLayer {
                                                        val p = if (isSelected && !isDraggingBar) selectionBurstAnim.value else 1f
                                                        val pop = if (p < 0.995f) sin(p * PI).toFloat() * 0.08f else 0f
                                                        // Strictly upright — NO flipping, NO spinning, NO tilting
                                                        scaleX = activeScale + pop
                                                        scaleY = activeScale + pop
                                                        rotationZ = 0f
                                                        translationY = activeLiftPx
                                                        alpha = if (isHighlighted) 1f else 0.92f
                                                    }
                                            )

                                            // Subtle glowing update badge on Settings when a newer GitHub Release is available
                                            if (item.tab == WeatherNavTab.SETTINGS && hasAppUpdateAvailable) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .align(Alignment.TopEnd)
                                                        .clip(CircleShape)
                                                        .background(EmeraldBreeze)
                                                        .border(1.2.dp, Color(0xFF06152B), CircleShape)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(2.dp))

                                        Text(
                                            text = item.label,
                                            style = TextStyle(
                                                fontSize = 11.sp,
                                                lineHeight = 12.5.sp,
                                                letterSpacing = (-0.1).sp,
                                                fontWeight = if (isHighlighted) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = labelColor,
                                                shadow = labelShadow
                                            ),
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
}
