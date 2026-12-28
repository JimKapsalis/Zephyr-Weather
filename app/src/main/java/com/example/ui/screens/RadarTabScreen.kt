package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.example.ui.components.accentColor
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CoralWarmth
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.WeatherIcons
import com.example.ui.theme.ZephyrGlassCard
import com.example.ui.theme.ZephyrIconBadge
import com.example.ui.theme.zephyrSmoothReveal
import com.example.util.LiveWeatherGridLoader
import com.example.util.SatelliteMapStyle
import com.example.util.SatelliteTileLoader
import com.example.util.rememberLiveWeatherMapOverlay
import com.example.util.rememberRainViewerOverlayBitmap
import com.example.util.rememberRainViewerTimeline
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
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

    var radarRefreshKey by remember { mutableIntStateOf(0) }

    // Live RainViewer Doppler precipitation timeline (past 80 min + nowcast)
    val rainViewerTimeline = rememberRainViewerTimeline(refreshKey = radarRefreshKey)
    val liveFrames = remember(rainViewerTimeline, selectedLayer) {
        if (selectedLayer == RadarLayerMode.RAIN) {
            rainViewerTimeline?.radarFrames.orEmpty()
        } else {
            emptyList()
        }
    }
    val supportsLiveCloudIr = remember(bundle.latitude, bundle.longitude) {
        LiveWeatherGridLoader.supportsEumetsatLiveIr(bundle.latitude, bundle.longitude)
    }

    var useLiveRadarLoop by remember { mutableStateOf(true) }
    var liveFrameIdx by remember { mutableIntStateOf(0) }
    var isLoopPlaying by remember { mutableStateOf(false) }
    val timelineListState = rememberLazyListState()

    val latestObservedLiveIdx = remember(liveFrames) {
        if (liveFrames.isEmpty()) 0
        else liveFrames.indexOfLast { !it.isNowcast }.let { if (it >= 0) it else liveFrames.lastIndex }
    }

    // Snap liveFrameIdx cleanly to the latest observation whenever timeline updates or city changes
    LaunchedEffect(liveFrames, bundle.cityId) {
        if (liveFrames.isNotEmpty()) {
            liveFrameIdx = latestObservedLiveIdx
        }
    }

    val isUsingRealLiveFrames = useLiveRadarLoop && liveFrames.isNotEmpty() && selectedLayer == RadarLayerMode.RAIN
    val safeLiveFrameIdx = if (liveFrames.isNotEmpty()) liveFrameIdx.coerceIn(0, liveFrames.lastIndex) else 0
    val activeLiveFrame = if (isUsingRealLiveFrames) liveFrames.getOrNull(safeLiveFrameIdx) else null

    val hasLiveToggle = (selectedLayer == RadarLayerMode.RAIN && liveFrames.isNotEmpty()) ||
        (selectedLayer == RadarLayerMode.CLOUDS && supportsLiveCloudIr)

    // Map presentation controls
    var mapStyle by remember { mutableStateOf(SatelliteMapStyle.HYBRID_SATELLITE) }
    var mapZoomLevel by remember { mutableIntStateOf(9) } // 7=Country, 9=Region, 11=City, 13=Town
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(bundle.cityId) {
        zoomScale = 1.0f
        panOffset = Offset.Zero
        isLoopPlaying = false
    }

    // Prefetch live RainViewer frames in the background so playback glides with zero blank flicker
    LaunchedEffect(isUsingRealLiveFrames, rainViewerTimeline?.host, liveFrames, bundle.latitude, bundle.longitude, mapZoomLevel) {
        val host = rainViewerTimeline?.host
        if (isUsingRealLiveFrames && !host.isNullOrBlank() && liveFrames.size > 1) {
            SatelliteTileLoader.prefetchRainViewerFrames(
                host = host,
                frames = liveFrames,
                latitude = bundle.latitude,
                longitude = bundle.longitude,
                zoom = mapZoomLevel
            )
        }
    }

    // Keep active frame pill scrolled cleanly into view inside the timeline row
    LaunchedEffect(isUsingRealLiveFrames, safeLiveFrameIdx, safeTimelineIdx, liveFrames.size, forecastHours.size) {
        val targetIdx = if (isUsingRealLiveFrames) {
            safeLiveFrameIdx
        } else {
            safeTimelineIdx
        }
        val maxIdx = if (isUsingRealLiveFrames) liveFrames.lastIndex else forecastHours.lastIndex
        if (maxIdx >= 0 && targetIdx in 0..maxIdx) {
            runCatching { timelineListState.animateScrollToItem(targetIdx) }
        }
    }

    val latestTimelineIdx by rememberUpdatedState(safeTimelineIdx)
    val latestLiveFrameIdx by rememberUpdatedState(safeLiveFrameIdx)

    // Animated playback loop for Live Doppler frames or 12-Hour Forecast frames
    LaunchedEffect(isLoopPlaying, isUsingRealLiveFrames, liveFrames.size, forecastHours.size) {
        if (!isLoopPlaying) return@LaunchedEffect
        while (isLoopPlaying) {
            delay(850L)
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

    // Real 5x5 Open-Meteo spatial grid + EUMETSAT Meteosat IR 10.8µm live cloud deck when resting on Now
    val liveGridOverlay = rememberLiveWeatherMapOverlay(
        latitude = bundle.latitude,
        longitude = bundle.longitude,
        zoom = mapZoomLevel,
        layerMode = selectedLayer,
        hourIndex = safeTimelineIdx,
        preferLiveSatelliteClouds = useLiveRadarLoop,
        isLoopPlaying = isLoopPlaying,
        refreshKey = radarRefreshKey
    )

    // Selected-hour meteorological values (updates compass, stats, and legend dynamically as user scrubs)
    val activeTempC = activeHour?.tempC ?: bundle.current.tempC
    val activeWindSpeedKmh = activeHour?.windSpeedKmh ?: bundle.current.windSpeedKmh
    val activeWindGustsKmh = activeHour?.windGustsKmh ?: bundle.current.windGustsKmh
    val activeWindDeg = activeHour?.windDirectionDeg ?: bundle.current.windDirectionDeg
    val activeWindCardinal = remember(activeWindDeg) { degreeToCardinalLabel(activeWindDeg) }
    val activePrecipRateMmH = (activeHour?.precipMm ?: bundle.current.precipitationMm).coerceAtLeast(0.0)
    val activeCloudPct = activeHour?.cloudCoverPercent ?: bundle.current.cloudCoverPercent
    val activeRainProb = activeHour?.precipProbability ?: 0

    // Physical Marshall-Palmer radar reflectivity estimate (Z = 200 * R^1.6 -> dBZ)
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

    val isNotAtLiveFrame = if (isUsingRealLiveFrames) {
        safeLiveFrameIdx != latestObservedLiveIdx
    } else {
        safeTimelineIdx != 0
    }

    val formattedActiveHourLabel = remember(activeHour, safeTimelineIdx, isGreek, units.use24HourClock) {
        when {
            safeTimelineIdx == 0 && isGreek -> "Τώρα"
            safeTimelineIdx == 0 -> if (isGreek) "Τώρα" else "Now"
            activeHour == null -> "LIVE"
            else -> formatRadarHourLabel(activeHour.displayHour, units.use24HourClock)
        }
    }

    val frameStatusBadgeText = when {
        selectedLayer == RadarLayerMode.RAIN && activeLiveFrame != null -> {
            val clock = activeLiveFrame.formatClockLabel(bundle.timezoneId, units.use24HourClock)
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
            if (isGreek) "ΝΕΦΩΣΗ ΠΕΔΙΟΥ • $formattedActiveHourLabel" else "CLOUD GRID • $formattedActiveHourLabel"
        }
        selectedLayer == RadarLayerMode.WIND -> {
            if (isGreek) "ΠΕΔΙΟ ΑΝΕΜΩΝ • $formattedActiveHourLabel" else "WIND FIELD • $formattedActiveHourLabel"
        }
        selectedLayer == RadarLayerMode.TEMP -> {
            if (isGreek) "ΘΕΡΜΙΚΟΣ ΧΑΡΤΗΣ • $formattedActiveHourLabel" else "THERMAL MAP • $formattedActiveHourLabel"
        }
        else -> {
            if (isGreek) "ΠΡΟΓΝΩΣΗ ΒΡΟΧΗΣ • $formattedActiveHourLabel" else "RAIN FORECAST • $formattedActiveHourLabel"
        }
    }

    val mapStyleLabel = when (mapStyle) {
        SatelliteMapStyle.DARK_RADAR -> if (isGreek) "Σκοτεινός" else "Dark"
        SatelliteMapStyle.HYBRID_SATELLITE -> if (isGreek) "Δορυφόρος" else "Satellite"
        SatelliteMapStyle.STREET_TERRAIN -> if (isGreek) "Χάρτης" else "Streets"
    }

    val isLiveStatusDot = activeLiveFrame?.isNowcast == false || liveGridOverlay.isLiveSatelliteIr
    val activeDotColor = when {
        activeLiveFrame?.isNowcast == true -> AmberSol
        isLiveStatusDot -> EmeraldBreeze
        else -> CyanZephyr
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            radarRefreshKey++
            onRefresh()
        },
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
            // 1. Reworked Full-Width Interactive Weather Radar Observatory Card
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
                        // Header Row: Live indicator + city + source toggle / zoom badge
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
                                            .background(activeDotColor)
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

                            if (hasLiveToggle) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (useLiveRadarLoop) EmeraldBreeze.copy(alpha = 0.22f) else CyanZephyr.copy(alpha = 0.20f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (useLiveRadarLoop) EmeraldBreeze.copy(alpha = 0.72f) else CyanZephyr.copy(alpha = 0.62f)
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            useLiveRadarLoop = !useLiveRadarLoop
                                            isLoopPlaying = false
                                            if (useLiveRadarLoop && selectedLayer == RadarLayerMode.CLOUDS) {
                                                onSelectTimelineIndex(0)
                                            }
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
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = CyanZephyr.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.48f))
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.1f×", zoomScale),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        // 2x2 Layer Selector Pills with Material icons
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
                                        val iconVector = when (mode) {
                                            RadarLayerMode.RAIN -> WeatherIcons.WaterDrop
                                            RadarLayerMode.WIND -> WeatherIcons.Air
                                            RadarLayerMode.CLOUDS -> WeatherIcons.Cloud
                                            RadarLayerMode.TEMP -> WeatherIcons.WbSunny
                                        }
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                if (mode != selectedLayer) {
                                                    isLoopPlaying = false
                                                    onSelectLayer(mode)
                                                }
                                            },
                                            shape = RoundedCornerShape(50),
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = iconVector,
                                                    contentDescription = null,
                                                    tint = if (selected) mode.accentColor else Color.White.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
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
                                                selectedContainerColor = mode.accentColor.copy(alpha = 0.24f),
                                                selectedLabelColor = Color.White,
                                                containerColor = Color.White.copy(alpha = 0.06f),
                                                labelColor = Color.White.copy(alpha = 0.90f)
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = Color.White.copy(alpha = 0.14f),
                                                selectedBorderColor = mode.accentColor.copy(alpha = 0.85f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("radar_layer_${mode.id}")
                                        )
                                    }
                                }
                            }
                        }

                        // Full-Width Rounded Interactive Weather Map Viewport
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(364.dp)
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

                            // Top-Left: Live Timestamp / Frame Badge + optional loading spinner
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF061322).copy(alpha = 0.84f),
                                border = BorderStroke(1.dp, activeDotColor.copy(alpha = 0.42f)),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (liveGridOverlay.isLoading) {
                                        CircularProgressIndicator(
                                            color = CyanGlow,
                                            strokeWidth = 1.8.dp,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(activeDotColor)
                                        )
                                    }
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
                                color = Color(0xFF061322).copy(alpha = 0.86f),
                                border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .minimumInteractiveComponentSize()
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
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = WeatherIcons.Public,
                                        contentDescription = null,
                                        tint = CyanGlow,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = mapStyleLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            // Bottom-Left: Active Layer Scale Pill with min/max tick context
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF061322).copy(alpha = 0.84f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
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
                                            RadarLayerMode.TEMP -> listOf(Color(0xFF6366F1), Color(0xFF38BDF8), EmeraldBreeze, AmberSol, CoralWarmth)
                                        }
                                        Brush.horizontalGradient(colors)
                                    }
                                    val legendCaption = when (selectedLayer) {
                                        RadarLayerMode.RAIN -> "$liveReflectivityDbz dBZ"
                                        RadarLayerMode.WIND -> units.formatWind(activeWindSpeedKmh)
                                        RadarLayerMode.CLOUDS -> "$activeCloudPct%"
                                        RadarLayerMode.TEMP -> units.formatTemp(activeTempC)
                                    }
                                    val minLabel = when (selectedLayer) {
                                        RadarLayerMode.RAIN -> "5"
                                        RadarLayerMode.WIND -> "0"
                                        RadarLayerMode.CLOUDS -> "0%"
                                        RadarLayerMode.TEMP -> if (units.useFahrenheit) "20°" else "-5°"
                                    }
                                    val maxLabel = when (selectedLayer) {
                                        RadarLayerMode.RAIN -> "60+"
                                        RadarLayerMode.WIND -> if (units.useMph) "50" else "80"
                                        RadarLayerMode.CLOUDS -> "100%"
                                        RadarLayerMode.TEMP -> if (units.useFahrenheit) "105°" else "40°"
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .width(64.dp)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(legendBrush)
                                        )
                                        Row(
                                            modifier = Modifier.width(64.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = minLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.62f)
                                            )
                                            Text(
                                                text = maxLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.62f)
                                            )
                                        }
                                    }
                                    Text(
                                        text = legendCaption,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Bottom-Right: Accessible Floating Glass Zoom Rail (48.dp touch targets)
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp),
                                verticalArrangement = Arrangement.spacedBy(0.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                RadarFloatingControlButton(
                                    label = "+",
                                    contentDesc = if (isGreek) "Μεγέθυνση" else "Zoom in",
                                    onClick = { zoomScale = (zoomScale + 0.6f).coerceIn(1.0f, 4.5f) },
                                    modifier = Modifier.testTag("radar_zoom_in_button")
                                )
                                RadarFloatingControlButton(
                                    label = "1×",
                                    contentDesc = if (isGreek) "Επαναφορά ζουμ" else "Reset zoom",
                                    highlighted = zoomScale > 1.05f,
                                    onClick = {
                                        zoomScale = 1.0f
                                        panOffset = Offset.Zero
                                    },
                                    modifier = Modifier.testTag("radar_zoom_reset_button")
                                )
                                RadarFloatingControlButton(
                                    label = "−",
                                    contentDesc = if (isGreek) "Σμίκρυνση" else "Zoom out",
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
                                        .minimumInteractiveComponentSize()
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
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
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

                        // Play / Pause + Timeline Strip + optional snap-to-Live pill
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { isLoopPlaying = !isLoopPlaying }
                                    .semantics {
                                        contentDescription = if (isLoopPlaying) {
                                            if (isGreek) "Παύση ραντάρ" else "Pause radar loop"
                                        } else {
                                            if (isGreek) "Αναπαραγωγή ραντάρ" else "Play radar loop"
                                        }
                                    }
                                    .testTag("radar_play_pause_button")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isLoopPlaying) EmeraldBreeze.copy(alpha = 0.30f) else CyanZephyr.copy(alpha = 0.24f),
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (isLoopPlaying) EmeraldBreeze else CyanZephyr
                                    ),
                                    modifier = Modifier.size(42.dp)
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
                            }

                            LazyRow(
                                state = timelineListState,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("radar_timeline_row")
                            ) {
                                if (isUsingRealLiveFrames) {
                                    itemsIndexed(liveFrames) { idx, frame ->
                                        val isSelected = idx == safeLiveFrameIdx
                                        val accent = if (frame.isNowcast) AmberSol else EmeraldBreeze
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (isSelected) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f),
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = if (isSelected) accent else Color.White.copy(alpha = 0.12f)
                                            ),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(50))
                                                .clickable {
                                                    isLoopPlaying = false
                                                    liveFrameIdx = idx
                                                }
                                        ) {
                                            Text(
                                                text = frame.formatClockLabel(bundle.timezoneId, units.use24HourClock),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)
                                            )
                                        }
                                    }
                                } else {
                                    itemsIndexed(forecastHours) { idx, h ->
                                        val isSelected = idx == safeTimelineIdx
                                        val chipLabel = when {
                                            idx == 0 && isGreek -> "Τώρα"
                                            idx == 0 -> if (isGreek) "Τώρα" else "Now"
                                            else -> formatRadarHourLabel(h.displayHour, units.use24HourClock)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = if (isSelected) CyanZephyr.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f),
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = if (isSelected) CyanZephyr else Color.White.copy(alpha = 0.12f)
                                            ),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(50))
                                                .clickable {
                                                    isLoopPlaying = false
                                                    onSelectTimelineIndex(idx)
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = chipLabel,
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

                            AnimatedVisibility(
                                visible = isNotAtLiveFrame && !isLoopPlaying,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = EmeraldBreeze.copy(alpha = 0.20f),
                                    border = BorderStroke(1.dp, EmeraldBreeze.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            isLoopPlaying = false
                                            if (isUsingRealLiveFrames) {
                                                liveFrameIdx = latestObservedLiveIdx
                                            } else {
                                                onSelectTimelineIndex(0)
                                            }
                                        }
                                        .testTag("radar_snap_now_button")
                                ) {
                                    Text(
                                        text = if (isGreek) "Τώρα" else "Now",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = EmeraldBreeze,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        // Compact Live Readout Strip synced to the selected timeline hour
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadarMiniStat(
                                    label = if (isGreek) "ΒΡΟΧΗ" else "RAIN",
                                    value = "$activeRainProb% • ${formatPrecipitationAmount(activePrecipRateMmH, units)}",
                                    accent = CyanZephyr,
                                    modifier = Modifier.weight(1.2f)
                                )
                                RadarMiniStat(
                                    label = if (isGreek) "ΑΝΕΜΟΣ" else "WIND",
                                    value = "${units.formatWind(activeWindSpeedKmh)} $activeWindCardinal",
                                    accent = EmeraldBreeze,
                                    modifier = Modifier.weight(1.1f)
                                )
                                RadarMiniStat(
                                    label = if (isGreek) "ΘΕΡΜ." else "TEMP",
                                    value = units.formatTemp(activeTempC),
                                    accent = AmberSol,
                                    modifier = Modifier.weight(0.7f)
                                )
                                RadarMiniStat(
                                    label = if (selectedLayer == RadarLayerMode.RAIN) "dBZ" else if (isGreek) "ΝΕΦΗ" else "CLOUD",
                                    value = if (selectedLayer == RadarLayerMode.RAIN) "$liveReflectivityDbz" else "$activeCloudPct%",
                                    accent = Color(0xFFCBD5E1),
                                    modifier = Modifier.weight(0.7f)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Wind & Pressure Observatory Card (synced live to selected timeline hour)
            item {
                ZephyrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wind_compass_card"),
                    cornerRadius = 28.dp
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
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
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.28f))
                            ) {
                                Text(
                                    text = formattedActiveHourLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CyanGlow,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                WindCompassCanvas(windDirectionDeg = activeWindDeg)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = activeWindCardinal,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "$activeWindDeg°",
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
                                    text = formatBeaufortSummary(activeWindSpeedKmh, isGreek),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CyanGlow
                                )
                                RadarDetailRow(
                                    label = if (isGreek) "Ταχύτητα Ανέμου" else "Wind Speed",
                                    value = units.formatWind(activeWindSpeedKmh)
                                )
                                RadarDetailRow(
                                    label = if (isGreek) "Ριπές" else "Wind Gusts",
                                    value = units.formatWind(activeWindGustsKmh)
                                )
                                RadarDetailRow(
                                    label = if (isGreek) "Νεφοκάλυψη" else "Cloud Cover",
                                    value = "$activeCloudPct%"
                                )
                                RadarDetailRow(
                                    label = if (isGreek) "Πίεση" else "Pressure",
                                    value = "${units.formatPressure(bundle.current.pressureHpa)} • ${bundle.current.localizedPressureTrend(language)}"
                                )
                            }
                        }
                    }
                }
            }

            // 3. Precipitation & Visibility Summary Card (unit-aware)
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
                                    text = bundle.rainOutlook.localizedOnsetLabel(language, units),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CyanGlow
                                )
                            }
                        }

                        val next12hPeakRainProb = remember(forecastHours) {
                            forecastHours.maxOfOrNull { it.precipProbability } ?: 0
                        }
                        val next12hRainTotalMm = remember(forecastHours) {
                            forecastHours.sumOf { it.precipMm.coerceAtLeast(0.0) }
                        }

                        if (forecastHours.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("radar_next_12h_rain_section"),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isGreek) "ΠΙΘΑΝΟΤΗΤΑ ΒΡΟΧΗΣ • ΕΠΟΜΕΝΕΣ 12 ΩΡΕΣ" else "CHANCE OF RAIN • NEXT 12 HOURS",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        text = if (next12hRainTotalMm >= 0.1) {
                                            if (isGreek) {
                                                "Μέγ $next12hPeakRainProb% • ${formatPrecipitationAmount(next12hRainTotalMm, units)}"
                                            } else {
                                                "Peak $next12hPeakRainProb% • ${formatPrecipitationAmount(next12hRainTotalMm, units)}"
                                            }
                                        } else {
                                            if (isGreek) "Μέγ $next12hPeakRainProb%" else "Peak $next12hPeakRainProb%"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanGlow
                                    )
                                }

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("radar_next_12h_rain_strip")
                                ) {
                                    itemsIndexed(forecastHours) { idx, hourItem ->
                                        val isSelected = !isUsingRealLiveFrames && idx == safeTimelineIdx
                                        val prob = hourItem.precipProbability.coerceIn(0, 100)
                                        val barFillFraction = (prob / 100f).coerceIn(0.08f, 1f)
                                        val barColor = when {
                                            prob >= 70 -> CoralWarmth
                                            prob >= 40 -> CyanZephyr
                                            prob >= 15 -> CyanGlow
                                            else -> Color.White.copy(alpha = 0.28f)
                                        }
                                        val hourLabel = if (idx == 0) {
                                            if (isGreek) "Τώρα" else "Now"
                                        } else {
                                            formatRadarHourLabel(hourItem.displayHour, units.use24HourClock)
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (isSelected) CyanZephyr.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = if (isSelected) CyanGlow else Color.White.copy(alpha = 0.12f)
                                            ),
                                            modifier = Modifier
                                                .widthIn(min = 52.dp)
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable {
                                                    isLoopPlaying = false
                                                    useLiveRadarLoop = false
                                                    onSelectTimelineIndex(idx)
                                                }
                                                .testTag("radar_rain_12h_hour_$idx")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = "$prob%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (prob >= 20) CyanGlow else Color.White.copy(alpha = 0.72f),
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .width(12.dp)
                                                        .height(42.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color.White.copy(alpha = 0.10f)),
                                                    contentAlignment = Alignment.BottomCenter
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .fillMaxHeight(barFillFraction)
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(barColor)
                                                    )
                                                }
                                                Text(
                                                    text = hourLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.78f),
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        RadarDetailRow(
                            label = if (isGreek) "Πιθανότητα Βροχής (12ώρο)" else "Next 12h Rain Chance",
                            value = if (next12hRainTotalMm >= 0.1) {
                                "$next12hPeakRainProb% • ${formatPrecipitationAmount(next12hRainTotalMm, units)}"
                            } else {
                                "$next12hPeakRainProb%"
                            }
                        )
                        RadarDetailRow(
                            label = if (isGreek) "Μέγιστη Πιθανότητα Βροχής" else "Peak Rain Chance",
                            value = "${bundle.rainOutlook.peakPrecipProbability}%"
                        )
                        RadarDetailRow(
                            label = if (isGreek) "Συνολική Βροχή 7 Ημερών" else "7-Day Precipitation",
                            value = formatPrecipitationAmount(bundle.rainOutlook.totalRainNext7DaysMm, units)
                        )
                        RadarDetailRow(
                            label = if (isGreek) "Ορατότητα" else "Visibility",
                            value = formatVisibilityDistance(bundle.current.visibilityKm, units)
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
    contentDesc: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = contentDesc }
    ) {
        Surface(
            shape = CircleShape,
            color = if (highlighted) CyanZephyr.copy(alpha = 0.36f) else Color(0xFF061322).copy(alpha = 0.86f),
            border = BorderStroke(
                1.dp,
                if (highlighted) CyanGlow else Color.White.copy(alpha = 0.24f)
            ),
            modifier = Modifier.size(38.dp)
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
}

@Composable
private fun RadarMiniStat(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.widthIn(min = 0.dp),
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

private fun formatRadarHourLabel(rawDisplayHour: String, use24HourClock: Boolean): String {
    if (use24HourClock || rawDisplayHour.equals("Now", ignoreCase = true) || rawDisplayHour.equals("Τώρα", ignoreCase = true)) {
        return rawDisplayHour
    }
    val digits = rawDisplayHour.substringBefore(':').toIntOrNull() ?: return rawDisplayHour
    val suffix = if (digits < 12) "AM" else "PM"
    val h12 = when {
        digits == 0 -> 12
        digits > 12 -> digits - 12
        else -> digits
    }
    return "$h12 $suffix"
}

private fun degreeToCardinalLabel(deg: Int): String {
    val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val normalized = ((deg % 360) + 360) % 360
    return dirs[((normalized + 22.5) / 45.0).toInt() % 8]
}

private fun formatPrecipitationAmount(mm: Double, units: WeatherUnits): String =
    if (units.useFahrenheit) {
        String.format(Locale.US, "%.2f in", mm / 25.4)
    } else {
        String.format(Locale.US, "%.1f mm", mm)
    }

private fun formatVisibilityDistance(km: Double, units: WeatherUnits): String =
    if (units.useMph) {
        String.format(Locale.US, "%.1f mi", km * 0.621371)
    } else {
        "${km.roundToInt()} km"
    }

private fun formatBeaufortSummary(windKmh: Double, isGreek: Boolean): String {
    val force = when {
        windKmh < 1.0 -> 0
        windKmh <= 5.5 -> 1
        windKmh <= 11.5 -> 2
        windKmh <= 19.5 -> 3
        windKmh <= 28.5 -> 4
        windKmh <= 38.5 -> 5
        windKmh <= 49.5 -> 6
        windKmh <= 61.5 -> 7
        windKmh <= 74.5 -> 8
        windKmh <= 88.5 -> 9
        windKmh <= 102.5 -> 10
        windKmh <= 117.5 -> 11
        else -> 12
    }
    val label = if (isGreek) {
        when (force) {
            0 -> "Άπνοια"
            1 -> "Σχεδόν άπνοια"
            2 -> "Πολύ ασθενής"
            3 -> "Ασθενής"
            4 -> "Μέτριος"
            5 -> "Ισχυρός"
            6 -> "Σχεδόν θυελλώδης"
            7 -> "Θυελλώδης"
            8 -> "Πολύ θυελλώδης"
            else -> "Θύελλα"
        }
    } else {
        when (force) {
            0 -> "Calm"
            1 -> "Light Air"
            2 -> "Light Breeze"
            3 -> "Gentle Breeze"
            4 -> "Moderate Breeze"
            5 -> "Fresh Breeze"
            6 -> "Strong Breeze"
            7 -> "Near Gale"
            8 -> "Gale"
            else -> "Severe Gale"
        }
    }
    return if (isGreek) "$label • $force Μποφόρ" else "$label • $force Beaufort"
}
