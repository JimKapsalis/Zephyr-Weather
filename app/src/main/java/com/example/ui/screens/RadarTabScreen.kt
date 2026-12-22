package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.CityWeatherBundle
import com.example.model.RadarLayerMode
import com.example.model.WeatherUnits
import com.example.ui.components.LiveWeatherRadarCanvas
import com.example.ui.components.WindCompassCanvas
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CoralWarmth
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.WeatherIcons
import com.example.ui.theme.ZephyrGlassCard
import com.example.ui.theme.ZephyrIconBadge
import com.example.ui.theme.zephyrSmoothReveal
import com.example.util.SatelliteMapStyle
import com.example.util.rememberLiveWeatherMapOverlay
import com.example.util.rememberRainViewerOverlayBitmap
import com.example.util.rememberRainViewerTimeline
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarTabScreen(
    bundle: CityWeatherBundle,
    units: WeatherUnits,
    language: AppLanguage,
    selectedLayer: RadarLayerMode,
    selectedTimelineIndex: Int,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onSelectLayer: (RadarLayerMode) -> Unit,
    onSelectTimelineIndex: (Int) -> Unit,
    onScrollingChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK
    val forecastHours = remember(bundle.hourly) { bundle.hourly.take(12) }
    val safeTimelineIdx = selectedTimelineIndex.coerceIn(0, (forecastHours.size - 1).coerceAtLeast(0))
    val activeHour = forecastHours.getOrNull(safeTimelineIdx)
    val pullToRefreshState = rememberPullToRefreshState()
    val radarListState = rememberLazyListState()
    val latestOnScrollingChanged by rememberUpdatedState(onScrollingChanged)

    LaunchedEffect(radarListState) {
        snapshotFlow { radarListState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                latestOnScrollingChanged(scrolling)
            }
    }
    DisposableEffect(Unit) {
        onDispose { latestOnScrollingChanged(false) }
    }

    // Live RainViewer Doppler precipitation timeline (free global past 2h frames at 10-min intervals)
    val rainViewerTimeline = rememberRainViewerTimeline()
    val liveFrames = remember(rainViewerTimeline, selectedLayer) {
        if (selectedLayer == RadarLayerMode.RAIN) {
            rainViewerTimeline?.radarFrames.orEmpty()
        } else {
            emptyList()
        }
    }

    var useLiveRadarLoop by remember { mutableStateOf(true) }
    var liveFrameIdx by remember { mutableIntStateOf(0) }
    var isLoopPlaying by remember { mutableStateOf(false) }
    val timelineListState = rememberLazyListState()

    // Keep liveFrameIdx pointing to the latest actual observation when frames arrive
    LaunchedEffect(liveFrames.size) {
        if (liveFrames.isNotEmpty()) {
            val latestObserved = liveFrames.indexOfLast { !it.isNowcast }
            liveFrameIdx = if (latestObserved >= 0) latestObserved else liveFrames.lastIndex
        }
    }

    val isUsingRealLiveFrames = useLiveRadarLoop && liveFrames.isNotEmpty() && selectedLayer == RadarLayerMode.RAIN
    val activeLiveFrame = if (isUsingRealLiveFrames) {
        liveFrames.getOrNull(liveFrameIdx.coerceIn(0, liveFrames.lastIndex))
    } else {
        null
    }

    // Keep active live/forecast frame chip smoothly visible inside the timeline row
    LaunchedEffect(isUsingRealLiveFrames, liveFrameIdx, safeTimelineIdx, liveFrames.size) {
        val targetIdx = if (isUsingRealLiveFrames) {
            liveFrameIdx.coerceIn(0, (liveFrames.size - 1).coerceAtLeast(0))
        } else {
            safeTimelineIdx.coerceIn(0, (forecastHours.size - 1).coerceAtLeast(0))
        }
        runCatching { timelineListState.animateScrollToItem(targetIdx) }
    }

    // Map presentation controls (default to Satellite Hybrid for rich real-world imagery + roads & city labels)
    var mapStyle by remember { mutableStateOf(SatelliteMapStyle.HYBRID_SATELLITE) }
    var mapZoomLevel by remember { mutableIntStateOf(9) } // 7=Country, 9=Region, 11=City, 13=Town
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(bundle.cityId) {
        zoomScale = 1.0f
        panOffset = Offset.Zero
        isLoopPlaying = false
    }

    val latestTimelineIdx by rememberUpdatedState(safeTimelineIdx)
    val latestLiveFrameIdx by rememberUpdatedState(liveFrameIdx)

    // Animated playback loop for either Live Doppler frames or 12-Hour Forecast frames
    LaunchedEffect(isLoopPlaying, isUsingRealLiveFrames, liveFrames.size, forecastHours.size) {
        if (!isLoopPlaying) return@LaunchedEffect
        while (isLoopPlaying) {
            delay(950L)
            if (isUsingRealLiveFrames && liveFrames.isNotEmpty()) {
                liveFrameIdx = (latestLiveFrameIdx + 1) % liveFrames.size
            } else if (forecastHours.isNotEmpty()) {
                onSelectTimelineIndex((latestTimelineIdx + 1) % forecastHours.size)
            }
        }
    }

    val liveRadarOverlayBitmap = rememberRainViewerOverlayBitmap(
        host = if (isUsingRealLiveFrames) rainViewerTimeline?.host else null,
        framePath = activeLiveFrame?.path,
        latitude = bundle.latitude,
        longitude = bundle.longitude,
        zoom = mapZoomLevel,
        isInfrared = false
    )

    // Real 5x5 Open-Meteo spatial meteorological grid (Clouds, Wind Vectors, Temperature, Forecast Rain)
    // + Real-time EUMETSAT Meteosat IR 10.8µm live satellite cloud overlay when viewing Cloud Cover
    val liveGridOverlay = rememberLiveWeatherMapOverlay(
        latitude = bundle.latitude,
        longitude = bundle.longitude,
        zoom = mapZoomLevel,
        layerMode = selectedLayer,
        hourIndex = safeTimelineIdx,
        preferLiveSatelliteClouds = useLiveRadarLoop
    )

    // Physical Marshall-Palmer radar reflectivity estimate (Z = 200 * R^1.6 -> dBZ)
    val activePrecipRateMmH = (activeHour?.precipMm ?: bundle.current.precipitationMm).coerceAtLeast(0.0)
    val activeCloudPct = activeHour?.cloudCoverPercent ?: bundle.current.cloudCoverPercent
    val activeRainProb = activeHour?.precipProbability ?: 0
    val liveReflectivityDbz = remember(activePrecipRateMmH, activeCloudPct, activeRainProb) {
        when {
            activePrecipRateMmH >= 0.05 -> {
                val z = 200.0 * activePrecipRateMmH.pow(1.6)
                (10.0 * log10(z.coerceAtLeast(1.0))).coerceIn(8.0, 62.0).roundToInt()
            }
            activeRainProb >= 30 || activeCloudPct >= 65 -> {
                (6.0 + activeRainProb * 0.14 + activeCloudPct * 0.06).roundToInt().coerceIn(5, 22)
            }
            else -> (activeCloudPct * 0.08).roundToInt().coerceIn(0, 10)
        }
    }

    val frameStatusBadgeText = when {
        selectedLayer == RadarLayerMode.RAIN && activeLiveFrame != null -> {
            val clock = activeLiveFrame.formatClockLabel(bundle.timezoneId)
            if (activeLiveFrame.isNowcast) {
                if (isGreek) "ΠΡΟΒΛΕΨΗ ΡΑΝΤΑΡ • $clock" else "RADAR NOWCAST • $clock"
            } else {
                if (isGreek) "ΖΩΝΤΑΝΟ ΡΑΝΤΑΡ • $clock" else "LIVE DOPPLER • $clock"
            }
        }
        selectedLayer == RadarLayerMode.CLOUDS && liveGridOverlay.isLiveSatelliteIr -> {
            if (isGreek) "ΖΩΝΤΑΝΟΣ ΔΟΡΥΦΟΡΟΣ IR" else "LIVE SATELLITE IR"
        }
        selectedLayer == RadarLayerMode.CLOUDS -> {
            val hLabel = if (safeTimelineIdx == 0 && isGreek) "Τώρα" else (activeHour?.displayHour ?: "LIVE")
            if (isGreek) "ΝΕΦΩΣΗ ΠΕΔΙΟΥ • $hLabel" else "LIVE CLOUD GRID • $hLabel"
        }
        selectedLayer == RadarLayerMode.WIND -> {
            val hLabel = if (safeTimelineIdx == 0 && isGreek) "Τώρα" else (activeHour?.displayHour ?: "LIVE")
            if (isGreek) "ΠΕΔΙΟ ΑΝΕΜΩΝ • $hLabel" else "LIVE WIND FIELD • $hLabel"
        }
        selectedLayer == RadarLayerMode.TEMP -> {
            val hLabel = if (safeTimelineIdx == 0 && isGreek) "Τώρα" else (activeHour?.displayHour ?: "LIVE")
            if (isGreek) "ΘΕΡΜΙΚΟΣ ΧΑΡΤΗΣ • $hLabel" else "LIVE THERMAL MAP • $hLabel"
        }
        else -> {
            val hLabel = if (safeTimelineIdx == 0 && isGreek) "Τώρα" else (activeHour?.displayHour ?: "LIVE")
            if (isGreek) "ΠΡΟΓΝΩΣΗ ΠΕΔΙΟΥ • $hLabel" else "GRID FORECAST • $hLabel"
        }
    }

    val mapStyleLabel = when (mapStyle) {
        SatelliteMapStyle.DARK_RADAR -> if (isGreek) "Σκοτεινός" else "Dark"
        SatelliteMapStyle.HYBRID_SATELLITE -> if (isGreek) "Δορυφόρος" else "Satellite"
        SatelliteMapStyle.STREET_TERRAIN -> if (isGreek) "Χάρτης" else "Streets"
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullToRefreshState,
                isRefreshing = isRefreshing,
                containerColor = Color(0xFF0E223B),
                color = CyanZephyr,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .testTag("radar_pull_to_refresh_indicator")
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("radar_pull_to_refresh")
    ) {
        LazyColumn(
            state = radarListState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("radar_tab_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Reworked Full-Width Interactive Weather Radar Card
            item {
                ZephyrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zephyrSmoothReveal(
                            revealKey = "live_radar_card_${bundle.cityId}",
                            durationMillis = 260,
                            slideDistanceDp = 14.dp
                        )
                        .testTag("live_radar_card"),
                    cornerRadius = 30.dp
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Clean Header Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(if (isUsingRealLiveFrames) EmeraldBreeze else CyanZephyr)
                                    )
                                    Text(
                                        text = if (isGreek) "Ραντάρ Καιρού" else "Weather Radar",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = listOf(bundle.cityName, bundle.regionName)
                                        .filter { it.isNotBlank() }
                                        .distinct()
                                        .joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CyanGlow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            // Live vs Forecast mode toggle pill (only when Rain/Clouds live tiles exist)
                            if (liveFrames.isNotEmpty() && (selectedLayer == RadarLayerMode.RAIN || selectedLayer == RadarLayerMode.CLOUDS)) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (useLiveRadarLoop) EmeraldBreeze.copy(alpha = 0.22f) else CyanZephyr.copy(alpha = 0.20f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (useLiveRadarLoop) EmeraldBreeze.copy(alpha = 0.65f) else CyanZephyr.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            useLiveRadarLoop = !useLiveRadarLoop
                                            isLoopPlaying = false
                                        }
                                        .testTag("radar_source_toggle")
                                ) {
                                    Text(
                                        text = if (useLiveRadarLoop) {
                                            if (isGreek) "Ζωντανό" else "Live"
                                        } else {
                                            if (isGreek) "12ω Πρόγνωση" else "12h Forecast"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = CyanZephyr.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.1f×", zoomScale),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // 2x2 Clean Layer Selector Pills (Precipitation, Wind Flow, Cloud Cover, Temperature)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadarLayerMode.entries.chunked(2).forEach { rowModes ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowModes.forEach { mode ->
                                        val selected = mode == selectedLayer
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onSelectLayer(mode) },
                                            shape = RoundedCornerShape(50),
                                            label = {
                                                Text(
                                                    text = mode.localizedTitle(language),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = CyanZephyr.copy(alpha = 0.30f),
                                                selectedLabelColor = Color.White,
                                                containerColor = Color.White.copy(alpha = 0.06f),
                                                labelColor = Color.White.copy(alpha = 0.90f)
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = Color.White.copy(alpha = 0.14f),
                                                selectedBorderColor = CyanZephyr.copy(alpha = 0.85f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("radar_layer_${mode.id}")
                                        )
                                    }
                                }
                            }
                        }

                        // Full-Width Rounded Interactive Weather Map Viewport with Floating Glass Controls
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(336.dp)
                        ) {
                            LiveWeatherRadarCanvas(
                                bundle = bundle,
                                layerMode = selectedLayer,
                                timelineIndex = safeTimelineIdx,
                                language = language,
                                showSatellitePhoto = true,
                                satelliteOnlyMode = false,
                                satelliteZoom = mapZoomLevel,
                                mapStyle = mapStyle,
                                liveRadarOverlayBitmap = liveRadarOverlayBitmap,
                                liveGridOverlayBitmap = liveGridOverlay.bitmap,
                                liveGridField = liveGridOverlay.gridField,
                                units = units,
                                zoomScale = zoomScale,
                                panOffset = panOffset,
                                onZoomPanChange = { newScale, newPan ->
                                    zoomScale = newScale.coerceIn(1.0f, 4.5f)
                                    panOffset = if (zoomScale <= 1.01f) Offset.Zero else newPan
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("radar_sweep_canvas")
                            )

                            // Top-Left: Live Timestamp / Frame Badge
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF061322).copy(alpha = 0.82f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (activeLiveFrame != null) EmeraldBreeze else CyanZephyr)
                                    )
                                    Text(
                                        text = frameStatusBadgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Top-Right: Map Style Switcher (Dark / Satellite / Streets)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF061322).copy(alpha = 0.84f),
                                border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.50f)),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        mapStyle = when (mapStyle) {
                                            SatelliteMapStyle.DARK_RADAR -> SatelliteMapStyle.HYBRID_SATELLITE
                                            SatelliteMapStyle.HYBRID_SATELLITE -> SatelliteMapStyle.STREET_TERRAIN
                                            SatelliteMapStyle.STREET_TERRAIN -> SatelliteMapStyle.DARK_RADAR
                                        }
                                    }
                                    .testTag("radar_mode_satellite_hybrid")
                            ) {
                                Text(
                                    text = mapStyleLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }

                            // Bottom-Left: Active Layer Scale Pill
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF061322).copy(alpha = 0.80f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val legendBrush = remember(selectedLayer) {
                                        val colors = when (selectedLayer) {
                                            RadarLayerMode.RAIN -> listOf(CyanZephyr, EmeraldBreeze, AmberSol, CoralWarmth)
                                            RadarLayerMode.WIND -> listOf(CyanZephyr, EmeraldBreeze, AmberSol, CoralWarmth)
                                            RadarLayerMode.CLOUDS -> listOf(Color(0xFF64748B), Color(0xFFCBD5E1), Color.White)
                                            RadarLayerMode.TEMP -> listOf(Color(0xFF3B82F6), Color(0xFF38BDF8), EmeraldBreeze, AmberSol, CoralWarmth)
                                        }
                                        Brush.horizontalGradient(colors)
                                    }
                                    val legendCaption = when (selectedLayer) {
                                        RadarLayerMode.RAIN -> "$liveReflectivityDbz dBZ"
                                        RadarLayerMode.WIND -> units.formatWind(activeHour?.windSpeedKmh ?: bundle.current.windSpeedKmh)
                                        RadarLayerMode.CLOUDS -> "$activeCloudPct%"
                                        RadarLayerMode.TEMP -> units.formatTemp(activeHour?.tempC ?: bundle.current.tempC)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(54.dp)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(legendBrush)
                                    )
                                    Text(
                                        text = legendCaption,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Bottom-Right: Compact Floating Glass Zoom Controls (+ / 1x / -)
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                RadarFloatingControlButton(
                                    label = "+",
                                    onClick = { zoomScale = (zoomScale + 0.6f).coerceIn(1.0f, 4.5f) },
                                    modifier = Modifier.testTag("radar_zoom_in_button")
                                )
                                RadarFloatingControlButton(
                                    label = "1×",
                                    highlighted = zoomScale > 1.05f,
                                    onClick = {
                                        zoomScale = 1.0f
                                        panOffset = Offset.Zero
                                    },
                                    modifier = Modifier.testTag("radar_zoom_reset_button")
                                )
                                RadarFloatingControlButton(
                                    label = "−",
                                    onClick = {
                                        val next = (zoomScale - 0.6f).coerceIn(1.0f, 4.5f)
                                        zoomScale = next
                                        if (next <= 1.05f) panOffset = Offset.Zero
                                    },
                                    modifier = Modifier.testTag("radar_zoom_out_button")
                                )
                            }
                        }

                        // Map Coverage Range Selector (Country / Region / City / Town)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                7 to (if (isGreek) "Χώρα" else "Country"),
                                9 to (if (isGreek) "Περιοχή" else "Region"),
                                11 to (if (isGreek) "Πόλη" else "City"),
                                13 to (if (isGreek) "Γειτονιά" else "Town")
                            ).forEach { (zoomVal, label) ->
                                val isSelected = mapZoomLevel == zoomVal
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isSelected) EmeraldBreeze.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) EmeraldBreeze else Color.White.copy(alpha = 0.14f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            mapZoomLevel = zoomVal
                                            zoomScale = 1.0f
                                            panOffset = Offset.Zero
                                        }
                                        .testTag("radar_satellite_zoom_$zoomVal")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.86f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Play / Pause + Timeline Strip (Live Doppler Frames or 12-Hour Forecast)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isLoopPlaying) EmeraldBreeze.copy(alpha = 0.30f) else CyanZephyr.copy(alpha = 0.24f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isLoopPlaying) EmeraldBreeze else CyanZephyr
                                ),
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable { isLoopPlaying = !isLoopPlaying }
                                    .testTag("radar_play_pause_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (isLoopPlaying) "❚❚" else "▶",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White
                                    )
                                }
                            }

                            LazyRow(
                                state = timelineListState,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("radar_timeline_row")
                            ) {
                                if (isUsingRealLiveFrames) {
                                    itemsIndexed(liveFrames) { idx, frame ->
                                        val isSelected = idx == liveFrameIdx
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (isSelected) {
                                                if (frame.isNowcast) AmberSol.copy(alpha = 0.28f) else EmeraldBreeze.copy(alpha = 0.28f)
                                            } else {
                                                Color.White.copy(alpha = 0.06f)
                                            },
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = if (isSelected) {
                                                    if (frame.isNowcast) AmberSol else EmeraldBreeze
                                                } else {
                                                    Color.White.copy(alpha = 0.12f)
                                                }
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .clickable {
                                                    isLoopPlaying = false
                                                    liveFrameIdx = idx
                                                }
                                        ) {
                                            Text(
                                                text = frame.formatClockLabel(bundle.timezoneId),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                } else {
                                    itemsIndexed(forecastHours) { idx, h ->
                                        val isSelected = idx == safeTimelineIdx
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (isSelected) CyanZephyr.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f),
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = if (isSelected) CyanZephyr else Color.White.copy(alpha = 0.12f)
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .clickable {
                                                    isLoopPlaying = false
                                                    onSelectTimelineIndex(idx)
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = if (idx == 0 && isGreek) "Τώρα" else h.displayHour,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color.White,
                                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                                )
                                                if (h.precipProbability > 0) {
                                                    Text(
                                                        text = "${h.precipProbability}%",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = CyanGlow,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Compact Live Readout Strip
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val rainProb = activeHour?.precipProbability ?: 0
                                val precipMm = activeHour?.precipMm ?: bundle.current.precipitationMm
                                val windSpd = activeHour?.windSpeedKmh ?: bundle.current.windSpeedKmh
                                val tempVal = activeHour?.tempC ?: bundle.current.tempC

                                RadarMiniStat(
                                    label = if (isGreek) "ΒΡΟΧΗ" else "RAIN",
                                    value = "$rainProb% • ${String.format(Locale.US, "%.1f", precipMm)} mm",
                                    accent = CyanZephyr,
                                    modifier = Modifier.weight(1.25f)
                                )
                                RadarMiniStat(
                                    label = if (isGreek) "ΑΝΕΜΟΣ" else "WIND",
                                    value = "${units.formatWind(windSpd)} ${bundle.current.windCardinal}",
                                    accent = EmeraldBreeze,
                                    modifier = Modifier.weight(1.1f)
                                )
                                RadarMiniStat(
                                    label = if (isGreek) "ΘΕΡΜ." else "TEMP",
                                    value = units.formatTemp(tempVal),
                                    accent = AmberSol,
                                    modifier = Modifier.weight(0.75f)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Wind & Pressure Observatory Card
            item {
                ZephyrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wind_compass_card"),
                    cornerRadius = 28.dp
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ZephyrIconBadge(
                                icon = WeatherIcons.Air,
                                tint = CyanZephyr,
                                badgeSize = 32.dp,
                                iconSize = 17.dp
                            )
                            Text(
                                text = if (isGreek) "Άνεμος & Πίεση" else "Wind & Pressure",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                WindCompassCanvas(windDirectionDeg = bundle.current.windDirectionDeg)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = bundle.current.windCardinal,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${bundle.current.windDirectionDeg}°",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanGlow
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = bundle.current.beaufortLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CyanGlow
                                )
                                RadarDetailRow(
                                    label = if (isGreek) "Ταχύτητα Ανέμου" else "Wind Speed",
                                    value = units.formatWind(bundle.current.windSpeedKmh)
                                )
                                RadarDetailRow(
                                    label = if (isGreek) "Ριπές" else "Wind Gusts",
                                    value = units.formatWind(bundle.current.windGustsKmh)
                                )
                                RadarDetailRow(
                                    label = if (isGreek) "Νεφοκάλυψη" else "Cloud Cover",
                                    value = "${bundle.current.cloudCoverPercent}%"
                                )
                                RadarDetailRow(
                                    label = if (isGreek) "Ατμοσφαιρική Πίεση" else "Pressure",
                                    value = units.formatPressure(bundle.current.pressureHpa)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Precipitation & Visibility Summary Card
            item {
                ZephyrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("radar_rain_summary_card"),
                    cornerRadius = 28.dp
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ZephyrIconBadge(
                                icon = WeatherIcons.WaterDrop,
                                tint = CyanZephyr,
                                badgeSize = 34.dp,
                                iconSize = 18.dp
                            )
                            Column {
                                Text(
                                    text = if (isGreek) "Βροχή & Ορατότητα" else "Precipitation & Visibility",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = bundle.rainOutlook.nextRainOnsetLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CyanGlow
                                )
                            }
                        }

                        RadarDetailRow(
                            label = if (isGreek) "Μέγιστη Πιθανότητα Βροχής" else "Peak Rain Chance",
                            value = "${bundle.rainOutlook.peakPrecipProbability}%"
                        )
                        RadarDetailRow(
                            label = if (isGreek) "Συνολική Βροχή 7 Ημερών" else "7-Day Precipitation",
                            value = String.format(Locale.US, "%.1f mm", bundle.rainOutlook.totalRainNext7DaysMm)
                        )
                        RadarDetailRow(
                            label = if (isGreek) "Ορατότητα" else "Visibility",
                            value = "${bundle.current.visibilityKm.roundToInt()} km"
                        )
                        RadarDetailRow(
                            label = if (isGreek) "Ποιότητα Αέρα" else "Air Quality",
                            value = "${bundle.airQuality.usAqi} • ${bundle.airQuality.localizedCategory(language)}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarFloatingControlButton(
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = if (highlighted) CyanZephyr.copy(alpha = 0.34f) else Color(0xFF061322).copy(alpha = 0.84f),
        border = BorderStroke(
            1.dp,
            if (highlighted) CyanGlow else Color.White.copy(alpha = 0.22f)
        ),
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun RadarMiniStat(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun RadarDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.82f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            maxLines = 1
        )
    }
}
