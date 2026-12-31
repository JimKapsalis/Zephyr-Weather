package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SavedCityEntity
import com.example.model.AppLanguage
import com.example.model.CityWeatherBundle
import com.example.model.DailyForecastItem
import com.example.model.HourlyChartMode
import com.example.model.HourlyForecastItem
import com.example.model.SkyAtmospherePreset
import com.example.model.SkyParticleEffect
import com.example.model.WeatherProvider
import com.example.model.WeatherUnits
import com.example.model.WmoWeatherMapper
import com.example.ui.components.AirQualityArcCanvas
import com.example.ui.components.AnimatedWeatherStatusIcon
import com.example.ui.components.HomeCitySearchAndQuickSwitchCard
import com.example.ui.components.InteractiveHourlyCurveChart
import com.example.ui.components.LottieStyleWeatherHeroBadge
import com.example.ui.components.PrecisionObservatoryCard
import com.example.ui.components.RainExpectedCard
import com.example.ui.components.SevereWeatherAlertsDashboardSection
import com.example.ui.components.SolarHorizonCanvas
import com.example.ui.components.TenDayRangeBar
import com.example.ui.components.WindCompassCanvas
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CoralWarmth
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.GlassInnerDeep
import com.example.ui.theme.GlassRimSpecular
import com.example.ui.theme.GlassSurfaceBottom
import com.example.ui.theme.GlassSurfaceTop
import com.example.ui.theme.M3BodyText
import com.example.ui.theme.M3CardSurface
import com.example.ui.theme.M3CardSurfaceElevated
import com.example.ui.theme.M3IconTint
import com.example.ui.theme.M3PeriwinkleAction
import com.example.ui.theme.M3PillSelectedContainer
import com.example.ui.theme.M3PillUnselectedContainer
import com.example.ui.theme.M3SubtleBorder
import com.example.ui.theme.M3TitleText
import com.example.ui.theme.VioletStorm
import com.example.ui.theme.WeatherIcons
import com.example.ui.theme.ZephyrGlassCard
import com.example.ui.theme.ZephyrIconBadge
import com.example.ui.theme.ZephyrTelemetryBar
import com.example.ui.theme.ZephyrTrendSparkline
import com.example.data.TownWebcamsUiState
import com.example.ui.components.TownWebcamsDashboardSection
import com.example.ui.theme.zephyrSmoothReveal
import com.example.util.SevereWeatherAlertEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

@Composable
fun rememberLiveGreeceClock(timezoneId: String?): String {
    val effectiveZoneId = remember(timezoneId) {
        com.example.data.WeatherRepository.resolveEffectiveTimezoneId(timezoneId)
    }
    var currentClock by remember(effectiveZoneId) {
        mutableStateOf(formatClockInZone(effectiveZoneId))
    }
    val isResumed = com.example.ui.components.rememberIsAppResumed()
    LaunchedEffect(effectiveZoneId, isResumed) {
        if (!isResumed) return@LaunchedEffect
        while (true) {
            currentClock = formatClockInZone(effectiveZoneId)
            val millisUntilNextMinute = (60_000L - (System.currentTimeMillis() % 60_000L))
                .coerceIn(5_000L, 60_000L)
            delay(millisUntilNextMinute)
        }
    }
    return currentClock
}

private fun formatClockInZone(zoneId: String): String {
    return runCatching {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone(zoneId)
        sdf.format(Date())
    }.getOrDefault("12:00")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForecastTabScreen(
    bundle: CityWeatherBundle?,
    savedCities: List<SavedCityEntity>,
    suggestedCities: List<SavedCityEntity> = emptyList(),
    selectedCityId: Long,
    selectedProvider: WeatherProvider = bundle?.provider ?: WeatherProvider.BEST_MATCH,
    chartMode: HourlyChartMode,
    selectedHourIndex: Int,
    expandedDayIndex: Int?,
    units: WeatherUnits,
    language: AppLanguage = AppLanguage.ENGLISH,
    skyAtmospherePreset: SkyAtmospherePreset = SkyAtmospherePreset.LIVE_GPS,
    isRefreshing: Boolean = false,
    isLocatingGps: Boolean = false,
    searchQuery: String = "",
    searchResults: List<SavedCityEntity> = emptyList(),
    isSearching: Boolean = false,
    animationTriggerKey: Int = 1,
    activeSevereAlert: SevereWeatherAlertEvent? = null,
    activeSevereAlerts: List<SevereWeatherAlertEvent> = emptyList(),
    dismissedAlertIds: Set<String> = emptySet(),
    webcamsState: TownWebcamsUiState = TownWebcamsUiState.Idle,
    onRefresh: () -> Unit = {},
    onRefreshWebcams: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onAddAndSelectCity: (SavedCityEntity) -> Unit = {},
    onRequestGpsLocation: () -> Unit = {},
    onTriggerTestAlert: () -> Unit = {},
    onDismissAlert: (String) -> Unit = {},
    onRestoreDismissedAlerts: () -> Unit = {},
    onSelectSkyPreset: (SkyAtmospherePreset) -> Unit = {},
    onSelectCity: (SavedCityEntity) -> Unit,
    onSelectChartMode: (HourlyChartMode) -> Unit,
    onSelectHourIndex: (Int) -> Unit,
    onToggleExpandDay: (Int) -> Unit,
    onNavigateToRadar: () -> Unit,
    onOpenCamerasTab: () -> Unit = {},
    onSelectProvider: (WeatherProvider) -> Unit = {},
    onScrollingChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val resolvedAlerts = remember(activeSevereAlerts, activeSevereAlert) {
        val raw = if (activeSevereAlerts.isNotEmpty()) {
            activeSevereAlerts
        } else {
            listOfNotNull(activeSevereAlert)
        }
        raw.filter { it.isSevereOrRainActive }
    }

    val pullToRefreshState = rememberPullToRefreshState()
    val latestOnScrollingChanged by rememberUpdatedState(onScrollingChanged)
    val latestCities by rememberUpdatedState(savedCities)
    val latestSelectedId by rememberUpdatedState(selectedCityId)
    val latestOnSelectCity by rememberUpdatedState(onSelectCity)

    // Track pager & list scrolling outside Compose state so starting/stopping a scroll triggers ZERO recompositions
    val scrollFlags = remember { BooleanArray(2) } // [0] = pager, [1] = list
    val notifyScrollState: () -> Unit = remember {
        { latestOnScrollingChanged(scrollFlags[0] || scrollFlags[1]) }
    }
    val onListScrollingChanged: (Boolean) -> Unit = remember {
        { scrolling ->
            if (scrollFlags[1] != scrolling) {
                scrollFlags[1] = scrolling
                notifyScrollState()
            }
        }
    }

    val selectedCityIndex = remember(savedCities, selectedCityId) {
        savedCities.indexOfFirst { it.id == selectedCityId }.coerceAtLeast(0)
    }
    val hasMultipleCities = savedCities.size > 1
    val cityPagerState = rememberPagerState(
        initialPage = selectedCityIndex.coerceIn(0, (savedCities.size - 1).coerceAtLeast(0)),
        pageCount = { savedCities.size.coerceAtLeast(1) }
    )

    // Sync external selectedCityId changes (e.g. clicking a chip or Cities tab) -> HorizontalPager
    LaunchedEffect(selectedCityIndex, savedCities.size) {
        if (hasMultipleCities &&
            !cityPagerState.isScrollInProgress &&
            selectedCityIndex in 0 until cityPagerState.pageCount &&
            cityPagerState.currentPage != selectedCityIndex
        ) {
            cityPagerState.animateScrollToPage(selectedCityIndex)
        }
    }

    // Sync user horizontal swipe -> selectedCityId in ViewModel without mid-swipe bounce
    LaunchedEffect(cityPagerState, hasMultipleCities) {
        if (!hasMultipleCities) {
            if (scrollFlags[0]) {
                scrollFlags[0] = false
                notifyScrollState()
            }
            return@LaunchedEffect
        }
        snapshotFlow { Pair(cityPagerState.settledPage, cityPagerState.isScrollInProgress) }
            .distinctUntilChanged()
            .collect { (settled, scrolling) ->
                if (scrollFlags[0] != scrolling) {
                    scrollFlags[0] = scrolling
                    notifyScrollState()
                }
                if (!scrolling) {
                    val targetCity = latestCities.getOrNull(settled)
                    if (targetCity != null && targetCity.id != latestSelectedId) {
                        latestOnSelectCity(targetCity)
                    }
                }
            }
    }

    DisposableEffect(Unit) {
        onDispose {
            scrollFlags[0] = false
            scrollFlags[1] = false
            latestOnScrollingChanged(false)
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullToRefreshState,
                isRefreshing = isRefreshing,
                containerColor = Color(0xFF0E223A),
                color = CyanGlow,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .testTag("forecast_pull_to_refresh_indicator")
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("forecast_pull_to_refresh")
    ) {
        HorizontalPager(
            state = cityPagerState,
            beyondViewportPageCount = 0,
            userScrollEnabled = hasMultipleCities,
            key = { page -> savedCities.getOrNull(page)?.id ?: page },
            modifier = Modifier
                .fillMaxSize()
                .testTag("forecast_city_swipe_pager")
        ) { page ->
            val pageCity = savedCities.getOrNull(page)
            val pageBundle = remember(bundle, pageCity, selectedProvider) {
                when {
                    bundle == null -> null
                    pageCity == null || pageCity.id == bundle.cityId -> bundle
                    else -> bundle.copy(
                        cityId = pageCity.id,
                        cityName = pageCity.name,
                        regionName = pageCity.regionName,
                        countryName = pageCity.countryName,
                        latitude = pageCity.latitude,
                        longitude = pageCity.longitude,
                        elevationMeters = pageCity.elevationMeters,
                        provider = selectedProvider,
                        current = bundle.current.copy(
                            tempC = pageCity.cachedTempC,
                            highC = pageCity.cachedHighC,
                            lowC = pageCity.cachedLowC,
                            weatherCode = pageCity.cachedWeatherCode,
                            isDay = pageCity.cachedIsDay
                        ),
                        airQuality = bundle.airQuality.copy(
                            usAqi = pageCity.cachedAqi
                        )
                    )
                }
            }
            val isActivePage = pageCity == null || pageCity.id == selectedCityId
            ForecastCityPageColumn(
                bundle = pageBundle,
                savedCities = savedCities,
                selectedCityId = selectedCityId,
                selectedProvider = selectedProvider,
                chartMode = chartMode,
                selectedHourIndex = if (isActivePage) selectedHourIndex else 0,
                expandedDayIndex = if (isActivePage) expandedDayIndex else null,
                units = units,
                language = language,
                skyAtmospherePreset = skyAtmospherePreset,
                isRefreshing = isRefreshing,
                isLocatingGps = isLocatingGps,
                searchQuery = searchQuery,
                searchResults = searchResults,
                isSearching = isSearching,
                animationTriggerKey = animationTriggerKey,
                resolvedAlerts = if (isActivePage) resolvedAlerts else emptyList(),
                dismissedAlertIds = dismissedAlertIds,
                webcamsState = if (isActivePage) webcamsState else TownWebcamsUiState.Idle,
                onRefresh = onRefresh,
                onRefreshWebcams = onRefreshWebcams,
                onSearchQueryChange = onSearchQueryChange,
                onAddAndSelectCity = onAddAndSelectCity,
                onRequestGpsLocation = onRequestGpsLocation,
                onTriggerTestAlert = onTriggerTestAlert,
                onDismissAlert = onDismissAlert,
                onRestoreDismissedAlerts = onRestoreDismissedAlerts,
                onSelectCity = onSelectCity,
                onSelectChartMode = onSelectChartMode,
                onSelectHourIndex = onSelectHourIndex,
                onToggleExpandDay = onToggleExpandDay,
                onNavigateToRadar = onNavigateToRadar,
                onOpenCamerasTab = onOpenCamerasTab,
                onSelectProvider = onSelectProvider,
                onScrollingChanged = onListScrollingChanged
            )
        }
    }
}

@Composable
private fun ForecastCityPageColumn(
    bundle: CityWeatherBundle?,
    savedCities: List<SavedCityEntity>,
    selectedCityId: Long,
    selectedProvider: WeatherProvider,
    chartMode: HourlyChartMode,
    selectedHourIndex: Int,
    expandedDayIndex: Int?,
    units: WeatherUnits,
    language: AppLanguage,
    skyAtmospherePreset: SkyAtmospherePreset,
    isRefreshing: Boolean,
    isLocatingGps: Boolean,
    searchQuery: String,
    searchResults: List<SavedCityEntity>,
    isSearching: Boolean,
    animationTriggerKey: Int,
    resolvedAlerts: List<SevereWeatherAlertEvent>,
    dismissedAlertIds: Set<String>,
    webcamsState: TownWebcamsUiState,
    onRefresh: () -> Unit,
    onRefreshWebcams: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddAndSelectCity: (SavedCityEntity) -> Unit,
    onRequestGpsLocation: () -> Unit,
    onTriggerTestAlert: () -> Unit,
    onDismissAlert: (String) -> Unit,
    onRestoreDismissedAlerts: () -> Unit,
    onSelectCity: (SavedCityEntity) -> Unit,
    onSelectChartMode: (HourlyChartMode) -> Unit,
    onSelectHourIndex: (Int) -> Unit,
    onToggleExpandDay: (Int) -> Unit,
    onNavigateToRadar: () -> Unit,
    onOpenCamerasTab: () -> Unit = {},
    onSelectProvider: (WeatherProvider) -> Unit = {},
    onScrollingChanged: (Boolean) -> Unit
) {
    val listState = rememberLazyListState()
    val latestOnScrollingChanged by rememberUpdatedState(onScrollingChanged)

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                latestOnScrollingChanged(scrolling)
            }
    }

    val dailyOverallMin = remember(bundle?.daily) {
        bundle?.daily?.minOfOrNull { it.minTempC } ?: 5.0
    }
    val dailyOverallMax = remember(bundle?.daily) {
        bundle?.daily?.maxOfOrNull { it.maxTempC } ?: 28.0
    }
    val hourly24 = remember(bundle?.hourly) {
        bundle?.hourly?.take(24).orEmpty()
    }
    val revealedItemKeys = remember(bundle?.cityId ?: selectedCityId) { HashSet<Any>() }

    val activeHeroClock = rememberLiveGreeceClock(bundle?.timezoneId)
    val activeSunrise = bundle?.daily?.firstOrNull()?.sunriseTime ?: "06:42"
    val activeSunset = bundle?.daily?.firstOrNull()?.sunsetTime ?: "19:30"
    val activeHeroSpec = remember(bundle?.current?.weatherCode, bundle?.current?.isDay, activeHeroClock, activeSunrise, activeSunset, skyAtmospherePreset) {
        if (bundle != null) {
            val isNight = resolveIsNightForClock(
                apiIsDay = bundle.current.isDay,
                clockLabel = activeHeroClock,
                sunriseLabel = activeSunrise,
                sunsetLabel = activeSunset
            )
            skyAtmospherePreset.resolveVisualSpec(
                liveCode = bundle.current.weatherCode,
                liveIsDay = !isNight,
                liveIsSunset = WmoWeatherMapper.isSunsetClockTime(activeHeroClock, activeSunset),
                liveIsSunrise = WmoWeatherMapper.isSunriseClockTime(activeHeroClock, activeSunrise)
            )
        } else {
            null
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("forecast_tab_list"),
        contentPadding = PaddingValues(top = 6.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.Top
    ) {
            // 0. Quick City Chips Row (city search lives in the Cities tab)
            if (savedCities.isNotEmpty()) {
                item(key = "home_search_and_chips", contentType = "search_bar") {
                    HomeCitySearchAndQuickSwitchCard(
                        savedCities = savedCities,
                        selectedCityId = selectedCityId,
                        searchQuery = searchQuery,
                        searchResults = searchResults,
                        isSearching = isSearching,
                        isLocatingGps = isLocatingGps,
                        units = units,
                        language = language,
                        onSearchQueryChange = onSearchQueryChange,
                        onSelectCity = onSelectCity,
                        onAddAndSelectCity = onAddAndSelectCity,
                        onRequestGpsLocation = onRequestGpsLocation,
                        activeBundle = bundle,
                        activeHeroSpec = activeHeroSpec,
                        modifier = Modifier.zephyrSmoothReveal(
                            revealKey = "home_search_and_chips",
                            revealedKeys = revealedItemKeys,
                            delayMillis = 0,
                            durationMillis = 220,
                            slideDistanceDp = 10.dp
                        )
                    )
                }
            }

            if (bundle == null) {
                item(key = "weather_loading_skeleton", contentType = "loading_skeleton") {
                    WeatherLoadingSkeletonCard(
                        selectedProvider = selectedProvider,
                        language = language,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                            .zephyrSmoothReveal(
                                revealKey = "weather_loading_skeleton",
                                revealedKeys = revealedItemKeys,
                                delayMillis = 30
                            )
                    )
                }
                return@LazyColumn
            }

            // 1. Hero Weather Card (full screen swiping handled cleanly by parent HorizontalPager)
            item(key = "hero_weather_pager_section", contentType = "hero_pager") {
                CurrentWeatherHeroSection(
                    bundle = bundle,
                    selectedProvider = selectedProvider,
                    units = units,
                    language = language,
                    skyAtmospherePreset = skyAtmospherePreset,
                    animationTriggerKey = animationTriggerKey,
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    onNavigateToRadar = onNavigateToRadar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                        .zephyrSmoothReveal(
                            revealKey = "hero_${bundle.cityId}",
                            revealedKeys = revealedItemKeys,
                            delayMillis = 35,
                            durationMillis = 280,
                            slideDistanceDp = 16.dp
                        )
                )
            }

            // 1b. One-by-one Horizontal Swipeable Severe Weather Alert Cards on Dashboard
            if (resolvedAlerts.isNotEmpty()) {
                item(key = "severe_weather_alerts_section", contentType = "severe_alerts") {
                    SevereWeatherAlertsDashboardSection(
                        alerts = resolvedAlerts,
                        dismissedAlertIds = dismissedAlertIds,
                        language = language,
                        units = units,
                        onDismissAlert = onDismissAlert,
                        onRestoreDismissedAlerts = onRestoreDismissedAlerts,
                        onTriggerTestAlert = onTriggerTestAlert,
                        onNavigateToRadar = onNavigateToRadar,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                            .zephyrSmoothReveal(
                                revealKey = "alerts_${bundle.cityId}",
                                revealedKeys = revealedItemKeys,
                                delayMillis = 55,
                                durationMillis = 250,
                                slideDistanceDp = 14.dp
                            )
                    )
                }
            }

            // 2. 10-Day Temperature Range Bar Forecast (lazily sliced per day for zero scroll frame spikes)
            item(key = "ten_day_forecast_header", contentType = "ten_day_header") {
                val tenDayTrend = remember(bundle.daily, language) {
                    val todayMax = bundle.daily.firstOrNull()?.maxTempC
                    val nextDays = bundle.daily.drop(1).take(3)
                    val avgNext = if (nextDays.isNotEmpty()) nextDays.map { it.maxTempC }.average() else todayMax
                    val delta = if (todayMax != null && avgNext != null) avgNext - todayMax else 0.0
                    when {
                        delta >= 1.5 -> (if (language == AppLanguage.GREEK) "↑ Θέρμανση" else "↑ Warming") to AmberSol
                        delta <= -1.5 -> (if (language == AppLanguage.GREEK) "↓ Ψύχρα" else "↓ Cooling") to CyanGlow
                        else -> (if (language == AppLanguage.GREEK) "→ Σταθερά" else "→ Steady") to EmeraldBreeze
                    }
                }
                val (tenDayTrendLabel, tenDayTrendColor) = tenDayTrend

                TenDayGlassSlice(
                    isFirst = true,
                    isLast = bundle.daily.isEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                        .zephyrSmoothReveal(
                            revealKey = "ten_day_header_${bundle.cityId}",
                            revealedKeys = revealedItemKeys,
                            delayMillis = 70,
                            durationMillis = 240,
                            slideDistanceDp = 12.dp
                        )
                        .testTag("ten_day_forecast_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            ZephyrIconBadge(
                                icon = activeHeroSpec?.icon ?: WeatherIcons.WbSunny,
                                tint = activeHeroSpec?.iconTint ?: AmberSol,
                                badgeSize = 30.dp,
                                iconSize = 16.dp
                            )
                            Text(
                                text = if (language == AppLanguage.GREEK) "Πρόγνωση 10 Ημερών" else "10-Day Forecast",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = tenDayTrendColor.copy(alpha = 0.14f),
                            border = BorderStroke(0.9.dp, tenDayTrendColor.copy(alpha = 0.38f)),
                            modifier = Modifier.testTag("ten_day_trend_pill")
                        ) {
                            Text(
                                text = tenDayTrendLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = tenDayTrendColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = bundle.daily,
                key = { idx, day -> "ten_day_row_${idx}_${day.dateIso}" },
                contentType = { _, _ -> "ten_day_row" }
            ) { idx, day ->
                val isLastDay = idx == bundle.daily.lastIndex
                TenDayGlassSlice(
                    isFirst = false,
                    isLast = isLastDay,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 18.dp,
                                end = 18.dp,
                                bottom = if (isLastDay) 16.dp else 0.dp
                            )
                    ) {
                        if (idx > 0) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.07f),
                                modifier = Modifier.padding(vertical = 3.dp)
                            )
                        }
                        DailyRangeRow(
                            day = day,
                            isToday = idx == 0,
                            currentTempC = if (idx == 0) bundle.current.tempC else null,
                            overallMinC = dailyOverallMin,
                            overallMaxC = dailyOverallMax,
                            isExpanded = expandedDayIndex == idx,
                            units = units,
                            language = language,
                            onToggleExpand = { onToggleExpandDay(idx) }
                        )
                    }
                }
            }

            // 3. Interactive 24-Hour Curve & Hourly Scrubber Card
            item(key = "hourly_curve_section", contentType = "hourly_curve") {
                val safeHourIdx = selectedHourIndex.coerceIn(0, (bundle.hourly.size - 1).coerceAtLeast(0))
                val inspectedHour = bundle.hourly.getOrNull(safeHourIdx)

                ZephyrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                        .zephyrSmoothReveal(
                            revealKey = "hourly_curve_${bundle.cityId}",
                            revealedKeys = revealedItemKeys,
                            durationMillis = 260,
                            slideDistanceDp = 16.dp
                        )
                        .testTag("hourly_curve_card"),
                    cornerRadius = 28.dp
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ZephyrIconBadge(
                                icon = WeatherIcons.AutoAwesome,
                                tint = CyanZephyr,
                                badgeSize = 30.dp,
                                iconSize = 16.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (language == AppLanguage.GREEK) "Ωριαία Πρόγνωση 24 Ωρών" else "24-Hour Horizon Curve",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (inspectedHour != null) {
                                    val feelsWord = if (language == AppLanguage.GREEK) "Αίσθηση" else "Feels"
                                    val rainWord = if (language == AppLanguage.GREEK) "βροχή" else "rain"
                                    val rhWord = if (language == AppLanguage.GREEK) "υγρασία" else "RH"
                                    val inspectedHourLabel = units.formatHourlyLabel(
                                        inspectedHour.displayHour,
                                        isGreek = language == AppLanguage.GREEK
                                    )
                                    Text(
                                        text = "$inspectedHourLabel: ${units.formatTemp(inspectedHour.tempC)} ($feelsWord ${units.formatTemp(inspectedHour.feelsLikeC)}) • ${inspectedHour.precipProbability}% $rainWord • ${units.formatWind(inspectedHour.windSpeedKmh)} • ${inspectedHour.humidity}% $rhWord",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanGlow,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            HourlyChartMode.entries.forEach { mode ->
                                val selected = mode == chartMode
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) CyanZephyr.copy(alpha = 0.24f) else GlassInnerDeep.copy(alpha = 0.42f),
                                    border = BorderStroke(
                                        width = if (selected) 1.15.dp else 0.9.dp,
                                        color = if (selected) CyanZephyr.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.14f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(50))
                                        .clickable { onSelectChartMode(mode) }
                                        .testTag("chart_mode_${mode.name.lowercase()}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = mode.localizedTitle(language),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color.White else Color.White.copy(alpha = 0.90f),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        InteractiveHourlyCurveChart(
                            hourly = bundle.hourly,
                            mode = chartMode,
                            selectedIndex = safeHourIdx,
                            onSelectIndex = onSelectHourIndex
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("hourly_items_row")
                        ) {
                            itemsIndexed(
                                items = hourly24,
                                key = { idx, hourItem -> "${idx}_${hourItem.displayHour}" },
                                contentType = { _, _ -> "hourly_pill" }
                            ) { idx, hourItem ->
                                HourlyPillItem(
                                    item = hourItem,
                                    isSelected = idx == safeHourIdx,
                                    units = units,
                                    language = language,
                                    onClick = { onSelectHourIndex(idx) }
                                )
                            }
                        }
                    }
                }
            }

            // 3b. Rain Expected Card (directly below the 24-Hour Hourly card)
            item(key = "rain_expected_section", contentType = "rain_expected") {
                RainExpectedCard(
                    bundle = bundle,
                    units = units,
                    language = language,
                    onNavigateToRadar = onNavigateToRadar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                        .zephyrSmoothReveal(
                            revealKey = "rain_expected_${bundle.cityId}",
                            revealedKeys = revealedItemKeys,
                            durationMillis = 260,
                            slideDistanceDp = 16.dp
                        )
                )
            }

            // 4. Clean Frosted-Glass Environmental Bento Grid with Live Trend Curves (Wind, Humidity, UV, Pressure)
            item(key = "environmental_bento_grid", contentType = "environmental_bento") {
                val windProgress = (bundle.current.windSpeedKmh / 65.0).toFloat().coerceIn(0.05f, 0.97f)
                val humidityProgress = (bundle.current.humidity / 100f).coerceIn(0.04f, 0.97f)
                val uvProgress = (bundle.current.uvIndex / 11.0).toFloat().coerceIn(0.04f, 0.97f)
                val pressureProgress = ((bundle.current.pressureHpa - 980.0) / 60.0).toFloat().coerceIn(0.05f, 0.96f)

                val nextHours = remember(bundle.hourly) { bundle.hourly.take(10) }

                val windSeries = remember(nextHours, bundle.current.windSpeedKmh) {
                    if (nextHours.size >= 2) nextHours.map { it.windSpeedKmh.toFloat() }
                    else listOf(bundle.current.windSpeedKmh.toFloat(), bundle.current.windSpeedKmh.toFloat())
                }
                val windTrend = remember(windSeries, language) {
                    computeMetricTrendBadge(
                        values = windSeries,
                        riseThreshold = 2.5f,
                        fallThreshold = -2.5f,
                        language = language,
                        risingColor = AmberSol,
                        fallingColor = EmeraldBreeze,
                        steadyColor = CyanGlow
                    )
                }

                val humiditySeries = remember(nextHours, bundle.current.humidity) {
                    if (nextHours.size >= 2) nextHours.map { it.humidity.toFloat() }
                    else listOf(bundle.current.humidity.toFloat(), bundle.current.humidity.toFloat())
                }
                val humidityTrend = remember(humiditySeries, language) {
                    computeMetricTrendBadge(
                        values = humiditySeries,
                        riseThreshold = 4f,
                        fallThreshold = -4f,
                        language = language,
                        risingColor = CyanGlow,
                        fallingColor = AmberSol,
                        steadyColor = EmeraldBreeze
                    )
                }

                val uvSeries = remember(nextHours, bundle.current.uvIndex) {
                    if (nextHours.size >= 2) nextHours.map { it.uvIndex.toFloat() }
                    else listOf(bundle.current.uvIndex.toFloat(), bundle.current.uvIndex.toFloat())
                }
                val uvTrend = remember(uvSeries, language) {
                    computeMetricTrendBadge(
                        values = uvSeries,
                        riseThreshold = 0.8f,
                        fallThreshold = -0.8f,
                        language = language,
                        risingColor = CoralWarmth,
                        fallingColor = EmeraldBreeze,
                        steadyColor = AmberSol
                    )
                }

                val pressureSeries = remember(bundle.current.pressureHpa, bundle.current.pressureTrend) {
                    val base = bundle.current.pressureHpa.toFloat()
                    when (bundle.current.pressureTrend) {
                        "Rising" -> listOf(base - 2.4f, base - 2.0f, base - 1.5f, base - 1.1f, base - 0.6f, base - 0.2f, base, base + 0.5f)
                        "Falling" -> listOf(base + 2.4f, base + 2.0f, base + 1.5f, base + 1.0f, base + 0.6f, base + 0.2f, base, base - 0.5f)
                        else -> listOf(base - 0.2f, base, base + 0.2f, base + 0.1f, base - 0.1f, base, base + 0.1f, base)
                    }
                }
                val pressureTrend = remember(bundle.current.pressureTrend, language) {
                    when (bundle.current.pressureTrend) {
                        "Rising" -> TrendBadgeSpec(
                            label = if (language == AppLanguage.GREEK) "↑ Άνοδος" else "↑ Rising",
                            color = EmeraldBreeze
                        )
                        "Falling" -> TrendBadgeSpec(
                            label = if (language == AppLanguage.GREEK) "↓ Πτώση" else "↓ Falling",
                            color = CoralWarmth
                        )
                        else -> TrendBadgeSpec(
                            label = if (language == AppLanguage.GREEK) "→ Σταθερό" else "→ Steady",
                            color = CyanGlow
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                        .zephyrSmoothReveal(
                            revealKey = "bento_grid_${bundle.cityId}",
                            revealedKeys = revealedItemKeys,
                            durationMillis = 260,
                            slideDistanceDp = 16.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(178.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickMetricBentoCard(
                            title = if (language == AppLanguage.GREEK) "ΑΝΕΜΟΣ" else "WIND & GUSTS",
                            primaryValue = units.formatWind(bundle.current.windSpeedKmh),
                            subtitle = if (language == AppLanguage.GREEK) {
                                "${bundle.current.windCardinal} (${bundle.current.windDirectionDeg}°) • Ριπές ${units.formatWind(bundle.current.windGustsKmh)}"
                            } else {
                                "${bundle.current.windCardinal} (${bundle.current.windDirectionDeg}°) • Gusts ${units.formatWind(bundle.current.windGustsKmh)}"
                            },
                            icon = WeatherIcons.Air,
                            accent = CyanZephyr,
                            gaugeProgress = windProgress,
                            gaugeColors = BENTO_WIND_COLORS,
                            trendValues = windSeries,
                            trendBadge = windTrend,
                            onClick = onNavigateToRadar,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("bento_wind_card")
                        )
                        QuickMetricBentoCard(
                            title = if (language == AppLanguage.GREEK) "ΥΓΡΑΣΙΑ" else "HUMIDITY",
                            primaryValue = "${bundle.current.humidity}%",
                            subtitle = if (language == AppLanguage.GREEK) {
                                "Δρόσος ${units.formatTemp(bundle.current.dewPointC)} • ${dewPointComfortLabel(bundle.current.dewPointC, language)}"
                            } else {
                                "Dew ${units.formatTemp(bundle.current.dewPointC)} • ${dewPointComfortLabel(bundle.current.dewPointC, language)}"
                            },
                            icon = WeatherIcons.WaterDrop,
                            accent = EmeraldBreeze,
                            gaugeProgress = humidityProgress,
                            gaugeColors = BENTO_HUMIDITY_COLORS,
                            trendValues = humiditySeries,
                            trendBadge = humidityTrend,
                            onClick = onNavigateToRadar,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("bento_humidity_card")
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(178.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val todayPeakUv = bundle.daily.firstOrNull()?.uvIndexMax ?: bundle.current.uvIndex
                        QuickMetricBentoCard(
                            title = if (language == AppLanguage.GREEK) "ΔΕΙΚΤΗΣ UV" else "UV INDEX",
                            primaryValue = String.format(Locale.US, "%.1f", bundle.current.uvIndex),
                            subtitle = if (language == AppLanguage.GREEK) {
                                "${uvCategoryDescription(bundle.current.uvIndex, language)} • Μέγ ${String.format(Locale.US, "%.1f", todayPeakUv)}"
                            } else {
                                "${uvCategoryDescription(bundle.current.uvIndex, language)} • Peak ${String.format(Locale.US, "%.1f", todayPeakUv)}"
                            },
                            icon = WeatherIcons.WbSunny,
                            accent = AmberSol,
                            gaugeProgress = uvProgress,
                            gaugeColors = BENTO_UV_COLORS,
                            showFullSpectrumTrack = true,
                            trendValues = uvSeries,
                            trendBadge = uvTrend,
                            onClick = onNavigateToRadar,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("bento_uv_card")
                        )
                        val deltaSign = if (bundle.current.pressureDeltaHpa > 0.05) "+" else ""
                        val deltaText = if (kotlin.math.abs(bundle.current.pressureDeltaHpa) >= 0.1) {
                            if (units.useInHg) {
                                val deltaInHg = bundle.current.pressureDeltaHpa * 0.02953
                                "${deltaSign}${String.format(Locale.US, "%.2f", deltaInHg)} inHg/3h"
                            } else {
                                "${deltaSign}${String.format(Locale.US, "%.1f", bundle.current.pressureDeltaHpa)} hPa/3h"
                            }
                        } else {
                            if (language == AppLanguage.GREEK) "Σταθερή τάση" else "Steady 3h"
                        }
                        QuickMetricBentoCard(
                            title = if (language == AppLanguage.GREEK) "ΠΙΕΣΗ" else "PRESSURE",
                            primaryValue = units.formatPressure(bundle.current.pressureHpa),
                            subtitle = if (language == AppLanguage.GREEK) {
                                "$deltaText • Ορατ ${bundle.current.visibilityKm.roundToInt()} km"
                            } else {
                                "$deltaText • Vis ${bundle.current.visibilityKm.roundToInt()} km"
                            },
                            icon = WeatherIcons.Speed,
                            accent = CyanGlow,
                            gaugeProgress = pressureProgress,
                            gaugeColors = BENTO_PRESSURE_COLORS,
                            showFullSpectrumTrack = true,
                            trendValues = pressureSeries,
                            trendBadge = pressureTrend,
                            onClick = onNavigateToRadar,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("bento_pressure_card")
                        )
                    }
                }
            }

            // 6. Circular Solar Horizon, Wind Compass & Air Quality Observatory Card
            item(key = "circular_observatory_section", contentType = "circular_observatory") {
                CircularObservatoryDashboardCard(
                    bundle = bundle,
                    units = units,
                    language = language,
                    onNavigateToRadar = onNavigateToRadar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                        .zephyrSmoothReveal(
                            revealKey = "observatory_${bundle.cityId}",
                            revealedKeys = revealedItemKeys,
                            durationMillis = 260,
                            slideDistanceDp = 16.dp
                        )
                )
            }

            // 7. Zephyr Precision Observatory (Last on Dashboard — 5-Agency Consensus, 15-Min Rain & METAR Live)
            item(key = "precision_observatory_section", contentType = "precision_observatory") {
                PrecisionObservatoryCard(
                    bundle = bundle,
                    units = units,
                    language = language,
                    onSelectProvider = onSelectProvider,
                    onNavigateToRadar = onNavigateToRadar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                        .zephyrSmoothReveal(
                            revealKey = "precision_observatory_${bundle.cityId}",
                            revealedKeys = revealedItemKeys,
                            durationMillis = 260,
                            slideDistanceDp = 16.dp
                        )
                )
            }
    }
}

private val TEN_DAY_SLICE_FILL = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.13f),
        GlassSurfaceTop.copy(alpha = 0.22f),
        GlassSurfaceBottom.copy(alpha = 0.28f)
    )
)

private val TEN_DAY_TOP_SHEEN = Brush.horizontalGradient(
    colors = listOf(
        Color.Transparent,
        Color.White.copy(alpha = 0.36f),
        CyanGlow.copy(alpha = 0.44f),
        Color.White.copy(alpha = 0.36f),
        Color.Transparent
    )
)

private val TEN_DAY_TOP_SHAPE = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val TEN_DAY_BOTTOM_SHAPE = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
private val TEN_DAY_FULL_SHAPE = RoundedCornerShape(28.dp)
private val HOURLY_PILL_SHAPE = RoundedCornerShape(24.dp)
private val DAILY_ROW_SHAPE = RoundedCornerShape(20.dp)
private val TODAY_ROW_BRUSH = Brush.horizontalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.14f),
        CyanZephyr.copy(alpha = 0.18f),
        Color.White.copy(alpha = 0.08f)
    )
)
private val TODAY_ROW_BORDER_BRUSH = Brush.horizontalGradient(
    colors = listOf(
        CyanGlow.copy(alpha = 0.45f),
        Color.White.copy(alpha = 0.20f)
    )
)
private val BENTO_WIND_COLORS = listOf(CyanZephyr, EmeraldBreeze, AmberSol)
private val BENTO_HUMIDITY_COLORS = listOf(EmeraldBreeze, CyanZephyr)
private val BENTO_UV_COLORS = listOf(EmeraldBreeze, AmberSol, Color(0xFFFB923C), CoralWarmth, VioletStorm)
private val BENTO_PRESSURE_COLORS = listOf(CyanZephyr, CyanGlow, AmberSol)

/**
 * Seamless crystal-clear transparent glass card slice that allows the 10-Day Forecast to render
 * as one continuous translucent glass sheet while composing and measuring each day lazily.
 */
@Composable
private fun TenDayGlassSlice(
    isFirst: Boolean,
    isLast: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = when {
        isFirst && isLast -> TEN_DAY_FULL_SHAPE
        isFirst -> TEN_DAY_TOP_SHAPE
        isLast -> TEN_DAY_BOTTOM_SHAPE
        else -> androidx.compose.ui.graphics.RectangleShape
    }
    val sharedPhase = if (isFirst) {
        com.example.ui.components.LocalSharedWeatherIconPhase.current
    } else {
        null
    }
    Column(
        modifier = modifier
            .clip(shape)
            .background(TEN_DAY_SLICE_FILL)
            .drawWithCache {
                val strokePx = 1.05.dp.toPx()
                val halfStroke = strokePx / 2f
                val sideColor = GlassRimSpecular.copy(alpha = 0.28f)
                val bottomRimColor = GlassRimSpecular.copy(alpha = 0.22f)
                val cornerPx = 28.dp.toPx()
                val topSheenY = 0.9.dp.toPx()
                val topSheenStroke = 1.1.dp.toPx()
                val startY = if (isFirst) cornerPx else 0f
                val endY = if (isLast) (size.height - cornerPx).coerceAtLeast(startY) else size.height
                val inset = cornerPx.coerceAtMost(size.width * 0.25f)
                val bandHalfW = (size.width * 0.26f).coerceAtLeast(1f)
                // Pre-compile header glint brush ONCE per size change (0 per-frame Skia shader allocations)
                val cachedHeaderGlint = if (isFirst && size.width > 0f) {
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.12f),
                            CyanGlow.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        startX = -bandHalfW,
                        endX = bandHalfW
                    )
                } else {
                    null
                }
                onDrawBehind {
                    drawLine(sideColor, Offset(halfStroke, startY), Offset(halfStroke, endY), strokePx)
                    drawLine(sideColor, Offset(size.width - halfStroke, startY), Offset(size.width - halfStroke, endY), strokePx)
                    if (isFirst) {
                        drawLine(
                            brush = TEN_DAY_TOP_SHEEN,
                            start = Offset(inset, topSheenY),
                            end = Offset(size.width - inset, topSheenY),
                            strokeWidth = topSheenStroke,
                            cap = StrokeCap.Round
                        )
                        val phaseVal = sharedPhase?.value
                        if (cachedHeaderGlint != null && phaseVal != null) {
                            val glintX = (-0.25f + phaseVal * 1.5f) * size.width
                            translate(left = glintX) {
                                drawRect(
                                    brush = cachedHeaderGlint,
                                    topLeft = Offset(-bandHalfW, 0f),
                                    size = Size(bandHalfW * 2f, size.height)
                                )
                            }
                        }
                    }
                    if (isLast) {
                        drawLine(
                            color = bottomRimColor,
                            start = Offset(inset, size.height - halfStroke),
                            end = Offset(size.width - inset, size.height - halfStroke),
                            strokeWidth = strokePx
                        )
                    }
                }
            },
        content = content
    )
}

@Composable
fun EmptyLocationPickerCard(
    suggestedCities: List<SavedCityEntity>,
    units: WeatherUnits,
    language: AppLanguage,
    onAddAndSelectCity: (SavedCityEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK

    Card(
        modifier = modifier.testTag("empty_location_picker_card"),
        shape = RoundedCornerShape(30.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF0E2138).copy(alpha = 0.50f)
        ),
        border = BorderStroke(1.2.dp, CyanZephyr.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = CyanZephyr.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.50f)),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = WeatherIcons.PartlySunny,
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isGreek) "Επιλέξτε την Τοποθεσία σας" else "Choose Your Location",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = if (isGreek) {
                            "Αναζητήστε οποιαδήποτε πόλη ή χωριό παραπάνω ή επιλέξτε μία πόλη από τη λίστα."
                        } else {
                            "Search for any city or village above, or select a location below to view live weather."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.76f)
                    )
                }
            }

            if (suggestedCities.isNotEmpty()) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                Text(
                    text = if (isGreek) "ΔΗΜΟΦΙΛΕΙΣ ΠΟΛΕΙΣ" else "POPULAR LOCATIONS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = CyanGlow
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    suggestedCities.forEach { city ->
                        val spec = WmoWeatherMapper.resolve(city.cachedWeatherCode, city.cachedIsDay)
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onAddAndSelectCity(city) }
                                .testTag("quick_pick_city_${city.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AnimatedWeatherStatusIcon(
                                        visualSpec = spec,
                                        iconSize = 24.dp,
                                        contentDescription = spec.localizedLabel(language)
                                    )
                                    Column {
                                        Text(
                                            text = city.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "${city.regionName}, ${city.countryName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.68f)
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = units.formatTemp(city.cachedTempC),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanGlow
                                    )
                                    Icon(
                                        imageVector = WeatherIcons.AddCircle,
                                        contentDescription = if (isGreek) "Προσθήκη" else "Add",
                                        tint = CyanZephyr,
                                        modifier = Modifier.size(22.dp)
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

/**
 * Horizontal Pager wrapping the Hero Weather Card so the user can swipe left or right
 * to smoothly switch between their saved cities (`savedCities`), without pagination dots.
 */
@Composable
fun SwipeableCityHeroPager(
    bundle: CityWeatherBundle,
    savedCities: List<SavedCityEntity>,
    selectedCityId: Long,
    selectedProvider: WeatherProvider = bundle.provider,
    units: WeatherUnits,
    language: AppLanguage,
    skyAtmospherePreset: SkyAtmospherePreset,
    animationTriggerKey: Int,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onSelectCity: (SavedCityEntity) -> Unit,
    onNavigateToRadar: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (savedCities.size <= 1) {
        CurrentWeatherHeroSection(
            bundle = bundle,
            selectedProvider = selectedProvider,
            units = units,
            language = language,
            skyAtmospherePreset = skyAtmospherePreset,
            animationTriggerKey = animationTriggerKey,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            onNavigateToRadar = onNavigateToRadar,
            modifier = modifier.padding(horizontal = 16.dp)
        )
        return
    }

    val selectedIndex = remember(savedCities, selectedCityId) {
        savedCities.indexOfFirst { it.id == selectedCityId }.coerceAtLeast(0)
    }

    val pagerState = rememberPagerState(
        initialPage = selectedIndex,
        pageCount = { savedCities.size }
    )

    val latestCities by rememberUpdatedState(savedCities)
    val latestSelectedId by rememberUpdatedState(selectedCityId)
    val latestOnSelectCity by rememberUpdatedState(onSelectCity)

    // Sync external selectedCityId changes (e.g. clicking a chip) -> Pager page
    LaunchedEffect(selectedIndex) {
        if (pagerState.currentPage != selectedIndex) {
            pagerState.animateScrollToPage(selectedIndex)
        }
    }

    // Sync user swipe on HorizontalPager -> selectedCityId in ViewModel without mid-scroll bounce
    LaunchedEffect(pagerState) {
        snapshotFlow { Pair(pagerState.settledPage, pagerState.isScrollInProgress) }
            .collect { (settled, scrolling) ->
                if (!scrolling) {
                    val targetCity = latestCities.getOrNull(settled)
                    if (targetCity != null && targetCity.id != latestSelectedId) {
                        latestOnSelectCity(targetCity)
                    }
                }
            }
    }

    HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 0,
        key = { page -> savedCities.getOrNull(page)?.id ?: page },
        contentPadding = PaddingValues(horizontal = 16.dp),
        pageSpacing = 12.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("hero_city_pager")
    ) { page ->
        val pageCity = savedCities.getOrNull(page)
        val pageBundle = if (pageCity == null || pageCity.id == bundle.cityId || page == selectedIndex) {
            bundle
        } else {
            bundle.copy(
                cityId = pageCity.id,
                cityName = pageCity.name,
                regionName = pageCity.regionName,
                countryName = pageCity.countryName,
                latitude = pageCity.latitude,
                longitude = pageCity.longitude,
                elevationMeters = pageCity.elevationMeters,
                provider = selectedProvider,
                current = bundle.current.copy(
                    tempC = pageCity.cachedTempC,
                    highC = pageCity.cachedHighC,
                    lowC = pageCity.cachedLowC,
                    weatherCode = pageCity.cachedWeatherCode,
                    isDay = pageCity.cachedIsDay
                )
            )
        }

        CurrentWeatherHeroSection(
            bundle = pageBundle,
            selectedProvider = selectedProvider,
            units = units,
            language = language,
            skyAtmospherePreset = skyAtmospherePreset,
            animationTriggerKey = animationTriggerKey,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            onNavigateToRadar = onNavigateToRadar,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun CircularObservatoryDashboardCard(
    bundle: CityWeatherBundle,
    units: WeatherUnits,
    language: AppLanguage,
    onNavigateToRadar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK
    val today = bundle.daily.firstOrNull()
    val sunrise = today?.sunriseTime ?: "06:42"
    val sunset = today?.sunsetTime ?: "18:05"
    val daylightHrs = today?.daylightHours ?: 11.4
    val sunPct = (bundle.sunProgressFraction * 100f).roundToInt().coerceIn(0, 100)
    val liveLocalNowClock = rememberLiveGreeceClock(bundle.timezoneId).ifBlank {
        bundle.currentLocalTimeLabel.ifBlank { "14:00" }
    }
    val isLiveDay = remember(bundle.current.isDay, liveLocalNowClock, sunrise, sunset) {
        !resolveIsNightForClock(
            apiIsDay = bundle.current.isDay,
            clockLabel = liveLocalNowClock,
            sunriseLabel = sunrise,
            sunsetLabel = sunset
        )
    }
    val nextSunrise = bundle.daily.getOrNull(1)?.sunriseTime ?: sunrise
    val solarCountdown = remember(liveLocalNowClock, sunrise, sunset, nextSunrise, isGreek, units.use24HourClock) {
        computeNextSolarCountdown(
            nowClockLabel = liveLocalNowClock,
            sunriseClock = sunrise,
            sunsetClock = sunset,
            nextSunriseClock = nextSunrise,
            isGreek = isGreek,
            use24HourClock = units.use24HourClock
        )
    }
    val lunar = remember(sunrise, sunset, bundle.timezoneId, bundle.cityId, liveLocalNowClock) {
        com.example.util.LunarAstronomy.compute(
            sunriseLabel = sunrise,
            sunsetLabel = sunset,
            timezoneId = bundle.timezoneId
        )
    }

    ZephyrGlassCard(
        modifier = modifier.testTag("circular_observatory_card"),
        cornerRadius = 28.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                // Header Row: Sunset, Solar & Moon Horizon Title + Sunset Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = AmberSol.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, AmberSol.copy(alpha = 0.45f)),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = WeatherIcons.WbTwilight,
                                    contentDescription = null,
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = if (isGreek) "Ηλιοβασίλεμα, Ήλιος & Σελήνη" else "Sunset, Solar & Moon Horizon",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isGreek) {
                                    "Ημέρα ${String.format(Locale.US, "%.1f", daylightHrs)} ώρες • $sunPct% • Σελήνη ${lunar.illuminationPercent}%"
                                } else {
                                    "Daylight ${String.format(Locale.US, "%.1f", daylightHrs)} hrs • $sunPct% • Moon ${lunar.illuminationPercent}%"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFDBA74),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val pillTint = if (solarCountdown.isDaytime) AmberSol else CyanGlow
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = pillTint.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, pillTint.copy(alpha = 0.48f))
                    ) {
                        Text(
                            text = solarCountdown.shortBadgeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = pillTint,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("solar_countdown_badge")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Solar & Lunar Horizon Trajectory Arc Panel (Transparent Liquid Glass)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White.copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        SolarHorizonCanvas(
                            sunProgress = bundle.sunProgressFraction,
                            isDay = isLiveDay,
                            moonPhaseFraction = lunar.cycleFraction,
                            moonProgress = lunar.moonProgressFraction,
                            isMoonAboveHorizon = lunar.isMoonAboveHorizon
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Live Sunshine Remaining / Next Sunrise Countdown Banner
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (solarCountdown.isDaytime) AmberSol.copy(alpha = 0.12f) else CyanGlow.copy(alpha = 0.12f),
                            border = BorderStroke(
                                1.dp,
                                if (solarCountdown.isDaytime) AmberSol.copy(alpha = 0.34f) else CyanGlow.copy(alpha = 0.32f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("solar_countdown_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (solarCountdown.isDaytime) WeatherIcons.WbSunny else WeatherIcons.WbTwilight,
                                    contentDescription = null,
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = solarCountdown.detailLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // 3-Column Sunrise / Golden Hour / Sunset Breakdown
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.05f),
                                border = BorderStroke(1.dp, AmberSol.copy(alpha = 0.22f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (isGreek) "ΑΝΑΤΟΛΗ" else "SUNRISE",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White.copy(alpha = 0.90f),
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = units.formatClock(sunrise),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = AmberSol,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.05f),
                                border = BorderStroke(1.dp, Color(0xFFFB923C).copy(alpha = 0.28f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                val goldenHourClock = remember(sunset) {
                                    computeGoldenHourClock(sunset)
                                }
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (isGreek) "ΧΡΥΣΗ ΩΡΑ" else "GOLDEN HOUR",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White.copy(alpha = 0.90f),
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = units.formatClock(goldenHourClock),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFFDBA74),
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.05f),
                                border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.25f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (isGreek) "ΔΥΣΗ ΗΛΙΟΥ" else "SUNSET",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White.copy(alpha = 0.90f),
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = units.formatClock(sunset),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CyanGlow,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Dedicated Live Moon Phase, Illumination & Moonrise/Moonset Panel (Transparent Frost)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White.copy(alpha = 0.09f),
                            border = BorderStroke(1.dp, Color(0xFFC4B5FD).copy(alpha = 0.34f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("moon_phase_panel")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    com.example.ui.components.MoonPhaseDiscCanvas(
                                        phaseFraction = lunar.cycleFraction,
                                        modifier = Modifier.testTag("moon_phase_disc")
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = lunar.localizedPhaseName(isGreek),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = if (isGreek) {
                                                "${lunar.illuminationPercent}% φωτεινότητα • ${lunar.localizedFullMoonCountdown(true)}"
                                            } else {
                                                "${lunar.illuminationPercent}% illuminated • ${lunar.localizedFullMoonCountdown(false)}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFFD8D4FE),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xFFC4B5FD).copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, Color(0xFFC4B5FD).copy(alpha = 0.36f))
                                    ) {
                                        Text(
                                            text = "${lunar.illuminationPercent}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFE9E5FF),
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.White.copy(alpha = 0.05f),
                                        border = BorderStroke(1.dp, Color(0xFFC4B5FD).copy(alpha = 0.22f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 7.dp, horizontal = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = if (isGreek) "ΑΝΑΤΟΛΗ ΣΕΛΗΝΗΣ" else "MOONRISE",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White.copy(alpha = 0.85f),
                                                maxLines = 1
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = units.formatClock(lunar.moonriseTime),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFE2E8F0),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.White.copy(alpha = 0.05f),
                                        border = BorderStroke(1.dp, Color(0xFFA78BFA).copy(alpha = 0.24f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 7.dp, horizontal = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = if (isGreek) "ΔΥΣΗ ΣΕΛΗΝΗΣ" else "MOONSET",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White.copy(alpha = 0.85f),
                                                maxLines = 1
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = units.formatClock(lunar.moonsetTime),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFC4B5FD),
                                                maxLines = 1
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
}

@Composable
fun CurrentWeatherHeroSection(
    bundle: CityWeatherBundle?,
    selectedProvider: WeatherProvider = bundle?.provider ?: WeatherProvider.BEST_MATCH,
    units: WeatherUnits = WeatherUnits(),
    language: AppLanguage = AppLanguage.ENGLISH,
    skyAtmospherePreset: SkyAtmospherePreset = SkyAtmospherePreset.LIVE_GPS,
    animationTriggerKey: Int = 1,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onNavigateToRadar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val liveClockLabel = rememberLiveGreeceClock(bundle?.timezoneId)
    val sunriseTime = bundle?.daily?.firstOrNull()?.sunriseTime ?: "06:42"
    val sunsetTime = bundle?.daily?.firstOrNull()?.sunsetTime ?: "19:30"
    val isLiveSunrise = remember(liveClockLabel, sunriseTime) {
        WmoWeatherMapper.isSunriseClockTime(liveClockLabel, sunriseTime)
    }
    val isLiveSunset = remember(liveClockLabel, sunsetTime) {
        WmoWeatherMapper.isSunsetClockTime(liveClockLabel, sunsetTime)
    }
    val isLiveNight = remember(bundle?.current?.isDay, liveClockLabel, sunriseTime, sunsetTime) {
        if (bundle != null) {
            resolveIsNightForClock(
                apiIsDay = bundle.current.isDay,
                clockLabel = liveClockLabel,
                sunriseLabel = sunriseTime,
                sunsetLabel = sunsetTime
            )
        } else {
            WmoWeatherMapper.isNightHourLabel(liveClockLabel)
        }
    }

    val visualSpec = remember(bundle?.current?.weatherCode, isLiveNight, isLiveSunset, isLiveSunrise, skyAtmospherePreset) {
        skyAtmospherePreset.resolveVisualSpec(
            liveCode = bundle?.current?.weatherCode ?: 2,
            liveIsDay = !isLiveNight,
            liveIsSunset = isLiveSunset,
            liveIsSunrise = isLiveSunrise
        )
    }

    val cityTitle = bundle?.cityName?.takeIf { it.isNotBlank() }
        ?: "Zephyr Weather"
    val displayClockLabel = remember(liveClockLabel, units.use24HourClock) {
        units.formatClock(liveClockLabel)
    }
    val locationSubtitle = if (bundle != null) {
        val isAthensZone = bundle.timezoneId.equals("Europe/Athens", ignoreCase = true) &&
            com.example.data.WeatherRepository.isGreeceLocation(
                countryName = bundle.countryName,
                latitude = bundle.latitude,
                longitude = bundle.longitude
            )
        val localLabel = if (isAthensZone) {
            if (language == AppLanguage.GREEK) "Ώρα Ελλάδας" else "Greece Time"
        } else {
            if (language == AppLanguage.GREEK) "Τοπική Ώρα" else "Local Time"
        }
        val elevText = if (bundle.elevationMeters > 0.0) {
            if (language == AppLanguage.GREEK) {
                " • Υψόμετρο ${bundle.elevationMeters.roundToInt()} m"
            } else {
                " • Elev ${bundle.elevationMeters.roundToInt()} m"
            }
        } else {
            ""
        }
        "${bundle.regionName}, ${bundle.countryName}$elevText • $localLabel $displayClockLabel"
    } else {
        if (language == AppLanguage.GREEK) "Zephyr Weather • Τοπική Ώρα $displayClockLabel" else "Zephyr Weather • Local Time $displayClockLabel"
    }

    val temperatureDisplay = remember(bundle?.current?.tempC, units.useFahrenheit) {
        if (bundle != null) {
            units.formatTemp(bundle.current.tempC)
        } else {
            "--°C"
        }
    }

    val feelsLikeDisplay = remember(bundle?.current, units, language) {
        if (bundle != null) {
            if (language == AppLanguage.GREEK) {
                "Αίσθηση ${units.formatTemp(bundle.current.feelsLikeC)}  •  Μέγ: ${units.formatTemp(bundle.current.highC, false)}  Ελάχ: ${units.formatTemp(bundle.current.lowC, false)}"
            } else {
                "Feels like ${units.formatTemp(bundle.current.feelsLikeC)}  •  H: ${units.formatTemp(bundle.current.highC, false)}  L: ${units.formatTemp(bundle.current.lowC, false)}"
            }
        } else {
            "Feels like --°  •  H: --°  L: --°"
        }
    }
    val conditionLabel = if (bundle != null) {
        visualSpec.localizedLabel(language)
    } else {
        "Zephyr Weather"
    }
    val conditionDescription = if (bundle != null) {
        visualSpec.localizedSummary(language)
    } else {
        if (language == AppLanguage.GREEK) {
            "Πρόγνωση καιρού υψηλής ακρίβειας για την πόλη σας."
        } else {
            "High-precision weather forecast for your city."
        }
    }

    ZephyrGlassCard(
        modifier = modifier.testTag("hero_weather_card"),
        cornerRadius = 32.dp,
        borderWidth = 1.15.dp,
        shimmerEnabled = true
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            com.example.ui.components.HeroWeatherSceneOverlay(
                visualSpec = visualSpec,
                cloudCoverPercent = bundle?.current?.cloudCoverPercent,
                windSpeedKmh = bundle?.current?.windSpeedKmh,
                modifier = Modifier.matchParentSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                // Full-width City Header Row + Live Local Clock Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ZephyrIconBadge(
                        icon = WeatherIcons.LocationOn,
                        tint = CyanZephyr,
                        contentDescription = "Active city",
                        badgeSize = 34.dp,
                        iconSize = 18.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cityTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("hero_city_name_text")
                        )
                        Text(
                            text = locationSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.94f),
                            maxLines = 2,
                            softWrap = true,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("hero_location_subtitle_text")
                        )
                    }
                    val clockBorderStroke = remember {
                        BorderStroke(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    AmberSol.copy(alpha = 0.65f),
                                    CyanZephyr.copy(alpha = 0.45f)
                                )
                            )
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.14f),
                        border = clockBorderStroke,
                        modifier = Modifier.testTag("hero_live_clock_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isLiveNight) WeatherIcons.NightsStay else WeatherIcons.WbSunny,
                                contentDescription = null,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = displayClockLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Editorial Hero Temperature + Rain % + Animated Weather Badge
                val baseDisplayLarge = MaterialTheme.typography.displayLarge
                val heroTempStyle = remember(baseDisplayLarge) {
                    baseDisplayLarge.copy(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.36f),
                            offset = Offset(0f, 4f),
                            blurRadius = 12f
                        )
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = temperatureDisplay,
                            transitionSpec = {
                                (slideInVertically(
                                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                                    initialOffsetY = { it / 3 }
                                ) + fadeIn(animationSpec = tween(220))) togetherWith
                                    (slideOutVertically(
                                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                        targetOffsetY = { -it / 3 }
                                    ) + fadeOut(animationSpec = tween(160)))
                            },
                            label = "hero_temp_roll"
                        ) { animatedTemp ->
                            Text(
                                text = animatedTemp,
                                style = heroTempStyle,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("hero_temperature_text")
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.End
                    ) {
                        val heroRainProb = remember(bundle) {
                            bundle?.let {
                                val currentHourProb = it.hourly.firstOrNull()?.precipProbability ?: 0
                                val todayProb = it.daily.firstOrNull()?.maxPrecipProb ?: currentHourProb
                                val directProb = if (it.current.weatherCode in 51..99 || it.current.precipitationMm >= 0.15) {
                                    maxOf(currentHourProb, todayProb)
                                } else {
                                    currentHourProb
                                }
                                directProb.coerceIn(0, 100)
                            } ?: 0
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = CyanZephyr.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.52f)),
                                modifier = Modifier.testTag("hero_rain_percent_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = WeatherIcons.WaterDrop,
                                        contentDescription = "Rain probability",
                                        tint = CyanZephyr,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "$heroRainProb%",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanGlow,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Box(modifier = Modifier.testTag("hero_condition_icon")) {
                                LottieStyleWeatherHeroBadge(
                                    visualSpec = visualSpec,
                                    triggerKey = animationTriggerKey
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = conditionLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("hero_condition_label")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Frosted Glass Feels Like / H-L & AQI Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = feelsLikeDisplay,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = CyanGlow,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                                .testTag("hero_feels_like_text")
                        )
                    }

                    if (bundle != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = bundle.airQuality.badgeColor.copy(alpha = 0.16f),
                            border = BorderStroke(0.9.dp, bundle.airQuality.badgeColor.copy(alpha = 0.50f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onNavigateToRadar() }
                                .testTag("hero_aqi_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(bundle.airQuality.badgeColor)
                                )
                                Text(
                                    text = "AQI ${bundle.airQuality.usAqi}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = conditionDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.95f),
                    modifier = Modifier.testTag("hero_condition_description")
                )

                if (bundle != null && bundle.rainOutlook.hasRainInNext48h) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CyanZephyr.copy(alpha = 0.16f),
                            border = BorderStroke(0.8.dp, CyanZephyr.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = WeatherIcons.WaterDrop,
                                    contentDescription = null,
                                    tint = CyanZephyr,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = bundle.rainOutlook.localizedOnsetLabel(language, units),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanGlow,
                                    fontWeight = FontWeight.Bold,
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

/**
 * Displays live temperature, weather conditions, and humidity based on the user's current location coordinates.
 */
@Composable
fun CurrentWeather(
    temperatureText: String,
    conditionText: String,
    humidityPercent: Int,
    latitude: Double,
    longitude: Double,
    elevationMeters: Double = 0.0,
    language: AppLanguage = AppLanguage.ENGLISH,
    visualSpec: com.example.model.WeatherVisualSpec = WmoWeatherMapper.resolve(2, isDay = true),
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK
    val elevationBadgeLabel = remember(elevationMeters, isGreek) {
        if (elevationMeters > 0.0) {
            val elevWord = if (isGreek) "Υψόμετρο" else "Elevation"
            "$elevWord ${elevationMeters.roundToInt()} m"
        } else {
            if (isGreek) "Ενεργή Τηλεμετρία" else "Active Telemetry"
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0A1628).copy(alpha = 0.72f),
        border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("current_weather_composable")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Live location telemetry header row (no raw GPS coordinates)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = WeatherIcons.MyLocation,
                        contentDescription = null,
                        tint = EmeraldBreeze,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isGreek) "Ζωντανός Καιρός Τοποθεσίας" else "Live Location Weather",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldBreeze
                    )
                }
                Text(
                    text = elevationBadgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("current_weather_coordinates_text")
                )
            }

            // Dynamic Weather Condition Animation Banner (Sun Rays, Falling Rain, Snow, Clouds, Thunder, Stars)
            com.example.ui.components.WeatherConditionAnimation(
                visualSpec = visualSpec,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
            )

            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            // 3-Column Telemetry Strip: Temperature, Conditions, Humidity
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. Temperature
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = if (isGreek) "ΘΕΡΜΟΚΡΑΣΙΑ" else "TEMPERATURE",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.64f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = temperatureText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = AmberSol,
                        modifier = Modifier.testTag("current_weather_temperature_value")
                    )
                }

                // 2. Conditions
                Column(
                    modifier = Modifier.weight(1.3f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isGreek) "ΣΥΝΘΗΚΕΣ" else "CONDITIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.64f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        AnimatedWeatherStatusIcon(
                            visualSpec = visualSpec,
                            iconSize = 18.dp,
                            contentDescription = conditionText
                        )
                        Text(
                            text = conditionText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("current_weather_condition_value")
                        )
                    }
                }

                // 3. Humidity
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = if (isGreek) "ΥΓΡΑΣΙΑ" else "HUMIDITY",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.64f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = WeatherIcons.WaterDrop,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$humidityPercent%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = CyanGlow,
                            modifier = Modifier.testTag("current_weather_humidity_value")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyPillItem(
    item: HourlyForecastItem,
    isSelected: Boolean,
    units: WeatherUnits,
    language: AppLanguage,
    onClick: () -> Unit
) {
    val isGreek = language == AppLanguage.GREEK
    val isNightHour = !item.isDay || (item.displayHour != "Now" && WmoWeatherMapper.isNightHourLabel(item.displayHour))
    val spec = remember(item.weatherCode, isNightHour) {
        WmoWeatherMapper.resolve(item.weatherCode, isDay = !isNightHour)
    }
    val rainPercent = if (item.weatherCode >= 51 && item.precipProbability == 0) 60 else item.precipProbability
    val showRainPercent = rainPercent > 0 || item.weatherCode >= 51
    val hourText = units.formatHourlyLabel(item.displayHour, isGreek = isGreek, compact12h = true)

    val pillFillColor = if (isSelected) CyanZephyr.copy(alpha = 0.26f) else GlassInnerDeep.copy(alpha = 0.48f)
    val pillBorderColor = if (isSelected) CyanZephyr.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.14f)

    Column(
        modifier = Modifier
            .width(80.dp)
            .clip(HOURLY_PILL_SHAPE)
            .background(pillFillColor)
            .border(
                width = if (isSelected) 1.2.dp else 0.9.dp,
                color = pillBorderColor,
                shape = HOURLY_PILL_SHAPE
            )
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = hourText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.92f),
            maxLines = 1,
            softWrap = false
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AnimatedWeatherStatusIcon(
                visualSpec = spec,
                iconSize = 20.dp,
                contentDescription = spec.localizedLabel(language),
                animateContinuous = false
            )
            if (showRainPercent) {
                Text(
                    text = "$rainPercent%",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanGlow,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        Text(
            text = units.formatTemp(item.tempC, includeUnit = false),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun DailyRangeRow(
    day: DailyForecastItem,
    isToday: Boolean,
    currentTempC: Double?,
    overallMinC: Double,
    overallMaxC: Double,
    isExpanded: Boolean,
    units: WeatherUnits,
    language: AppLanguage,
    onToggleExpand: () -> Unit
) {
    val rainPercent = if (day.maxPrecipProb > 0) {
        day.maxPrecipProb
    } else if (day.precipSumMm >= 0.3) {
        (day.precipSumMm * 18.0).roundToInt().coerceIn(20, 85)
    } else {
        0
    }
    val displayWeatherCode = remember(day.weatherCode, rainPercent, day.precipSumMm) {
        WmoWeatherMapper.resolveDisplayDailyWeatherCode(
            weatherCode = day.weatherCode,
            maxPrecipProb = rainPercent,
            precipSumMm = day.precipSumMm
        )
    }
    val spec = remember(displayWeatherCode) { WmoWeatherMapper.resolve(displayWeatherCode, isDay = true) }
    val showRainPercent = rainPercent >= 10 || displayWeatherCode >= 51
    val localizedDay = localizeDayLabel(day.dayLabel, language)

    val sharedPhase = if (isToday) com.example.ui.components.LocalSharedWeatherIconPhase.current else null
    // Read animation states strictly in draw/layer phase -> ZERO row recompositions during expand/collapse
    val chevronRotationState = animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "ten_day_chevron_rotation"
    )
    val rowHighlightColorState = animateColorAsState(
        targetValue = if (isExpanded) Color.White.copy(alpha = 0.12f) else Color.Transparent,
        animationSpec = tween(durationMillis = 200),
        label = "ten_day_row_tint"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DAILY_ROW_SHAPE)
            .then(
                if (isToday) {
                    Modifier
                        .background(TODAY_ROW_BRUSH)
                        .border(
                            width = 0.9.dp,
                            brush = TODAY_ROW_BORDER_BRUSH,
                            shape = DAILY_ROW_SHAPE
                        )
                } else {
                    Modifier.drawBehind { drawRect(rowHighlightColorState.value) }
                }
            )
            .clickable(onClick = onToggleExpand)
            .padding(vertical = 10.dp, horizontal = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.width(66.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isToday) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .graphicsLayer {
                                    val p = sharedPhase?.value ?: 0f
                                    val pulse = 0.78f + 0.32f * kotlin.math.sin(p * 2.0 * kotlin.math.PI * 2.0).toFloat()
                                    scaleX = pulse
                                    scaleY = pulse
                                }
                                .background(CyanGlow, CircleShape)
                        )
                    }
                    Text(
                        text = localizedDay,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Bold,
                        color = if (isToday) CyanGlow else Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = day.fullDateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.width(74.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                AnimatedWeatherStatusIcon(
                    visualSpec = spec,
                    iconSize = 22.dp,
                    contentDescription = spec.localizedLabel(language)
                )
                if (showRainPercent) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = CyanZephyr.copy(alpha = 0.18f),
                        border = BorderStroke(0.7.dp, CyanGlow.copy(alpha = 0.40f))
                    ) {
                        Text(
                            text = "$rainPercent%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = CyanGlow,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Text(
                text = units.formatTemp(day.minTempC, includeUnit = false),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.End,
                modifier = Modifier.width(32.dp)
            )

            TenDayRangeBar(
                dayMinC = day.minTempC,
                dayMaxC = day.maxTempC,
                overallMinC = overallMinC,
                overallMaxC = overallMaxC,
                currentTempC = currentTempC,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
            )

            Text(
                text = units.formatTemp(day.maxTempC, includeUnit = false),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Start,
                modifier = Modifier.width(32.dp)
            )

            Icon(
                imageVector = WeatherIcons.ExpandMore,
                contentDescription = if (isExpanded) "Collapse day details" else "Expand day details",
                tint = if (isExpanded) CyanGlow else Color.White.copy(alpha = 0.86f),
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = chevronRotationState.value }
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(animationSpec = tween(durationMillis = 200)),
            exit = shrinkVertically(
                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(durationMillis = 140))
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.36f),
                            spec.iconTint.copy(alpha = 0.28f)
                        )
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.12f),
                                    spec.gradientTop.copy(alpha = 0.22f),
                                    Color.White.copy(alpha = 0.06f)
                                )
                            )
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Airy transparent frosted glass hourly window (zero dark/black boxes)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.09f),
                            border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.24f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_expanded_hourly_window")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AnimatedWeatherStatusIcon(
                                            visualSpec = spec,
                                            iconSize = 17.dp,
                                            contentDescription = spec.localizedLabel(language)
                                        )
                                        Text(
                                            text = if (language == AppLanguage.GREEK) {
                                                "Ωριαία Πρόγνωση • $localizedDay"
                                            } else {
                                                "Daily Hourly • $localizedDay"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = spec.iconTint.copy(alpha = 0.18f),
                                        border = BorderStroke(0.8.dp, spec.iconTint.copy(alpha = 0.40f))
                                    ) {
                                        Text(
                                            text = spec.localizedLabel(language),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.92f),
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                if (day.hourly.isNotEmpty()) {
                                    LazyRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        contentPadding = PaddingValues(horizontal = 2.dp)
                                    ) {
                                        itemsIndexed(
                                            items = day.hourly,
                                            key = { idx, hItem -> "${hItem.isoTime}_$idx" }
                                        ) { _, hItem ->
                                            DailyCompactHourChip(
                                                item = hItem,
                                                sunriseTime = day.sunriseTime,
                                                sunsetTime = day.sunsetTime,
                                                units = units,
                                                language = language
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DayDetailMiniStat(
                                label = if (language == AppLanguage.GREEK) "Αίσθηση" else "Feels H/L",
                                value = "${units.formatTemp(day.apparentMaxC, false)} / ${units.formatTemp(day.apparentMinC, false)}",
                                modifier = Modifier.weight(1f)
                            )
                            DayDetailMiniStat(
                                label = if (language == AppLanguage.GREEK) "Υετός" else "Precip Sum",
                                value = String.format(Locale.US, "%.1f mm", day.precipSumMm),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DayDetailMiniStat(
                                label = if (language == AppLanguage.GREEK) "Ανατολή/Δύση" else "Sunrise / Set",
                                value = "${units.formatClock(day.sunriseTime)} • ${units.formatClock(day.sunsetTime)}",
                                modifier = Modifier.weight(1f)
                            )
                            DayDetailMiniStat(
                                label = if (language == AppLanguage.GREEK) "UV / Άνεμος" else "Peak UV / Wind",
                                value = "UV ${day.uvIndexMax.roundToInt()} • ${units.formatWind(day.windMaxKmh)}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyCompactHourChip(
    item: HourlyForecastItem,
    sunriseTime: String,
    sunsetTime: String,
    units: WeatherUnits,
    language: AppLanguage
) {
    val spec = remember(item.weatherCode, item.isDay, item.displayHour, sunriseTime, sunsetTime) {
        val isNightHour = resolveIsNightForClock(item.isDay, item.displayHour, sunriseTime, sunsetTime)
        val isSunriseHour = WmoWeatherMapper.isSunriseClockTime(item.displayHour, sunriseTime)
        val isSunsetHour = WmoWeatherMapper.isSunsetClockTime(item.displayHour, sunsetTime)
        WmoWeatherMapper.resolve(
            code = item.weatherCode,
            isDay = !isNightHour,
            isSunset = isSunsetHour,
            isSunrise = isSunriseHour
        )
    }
    val precipPct = if (item.weatherCode >= 51 && item.precipProbability == 0) 65 else item.precipProbability
    val showPrecip = precipPct > 0 || item.weatherCode >= 51
    val isSnowCode = item.weatherCode in 71..77 || item.weatherCode in 85..86 || item.weatherCode in 56..57 || item.weatherCode in 66..67

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(
            width = 0.8.dp,
            color = if (isSnowCode) Color(0xFFBAE6FD).copy(alpha = 0.38f) else Color.White.copy(alpha = 0.12f)
        ),
        modifier = Modifier.width(56.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = units.formatHourlyLabel(
                    item.displayHour,
                    isGreek = language == AppLanguage.GREEK,
                    compact12h = true
                ),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                softWrap = false
            )
            AnimatedWeatherStatusIcon(
                visualSpec = spec,
                iconSize = 18.dp,
                contentDescription = spec.localizedLabel(language)
            )
            if (showPrecip) {
                Text(
                    text = "$precipPct%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isSnowCode) Color(0xFFBAE6FD) else CyanZephyr,
                    maxLines = 1,
                    softWrap = false
                )
            } else {
                Spacer(modifier = Modifier.height(14.dp))
            }
            Text(
                text = units.formatTemp(item.tempC, includeUnit = false),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun localizeDayLabel(raw: String, language: AppLanguage): String {
    if (language == AppLanguage.ENGLISH) return raw
    return when (raw) {
        "Today" -> "Σήμερα"
        "Mon" -> "Δευ"
        "Tue" -> "Τρί"
        "Wed" -> "Τετ"
        "Thu" -> "Πέμ"
        "Fri" -> "Παρ"
        "Sat" -> "Σάβ"
        "Sun" -> "Κυρ"
        else -> raw
    }
}

@Composable
private fun DayDetailMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.10f),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.20f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 2,
                softWrap = true,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WeatherLoadingSkeletonCard(
    selectedProvider: WeatherProvider,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK
    Card(
        modifier = modifier.testTag("weather_loading_skeleton_card"),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.14f)),
        border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isGreek) "Συγχρονισμός ζωντανών δεδομένων καιρού..." else "Synchronizing live weather telemetry...",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.08f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(18.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.06f))
            )
        }
    }
}

private data class TrendBadgeSpec(
    val label: String,
    val color: Color
)

private fun computeMetricTrendBadge(
    values: List<Float>,
    riseThreshold: Float,
    fallThreshold: Float,
    language: AppLanguage,
    risingColor: Color,
    fallingColor: Color,
    steadyColor: Color
): TrendBadgeSpec {
    if (values.size < 2) {
        return TrendBadgeSpec(
            label = if (language == AppLanguage.GREEK) "→ Σταθερό" else "→ Steady",
            color = steadyColor
        )
    }
    val nowVal = values.first()
    val futureWindow = values.drop(1).take(5)
    val futureAvg = futureWindow.average().toFloat()
    val delta = futureAvg - nowVal
    return when {
        delta >= riseThreshold -> TrendBadgeSpec(
            label = if (language == AppLanguage.GREEK) "↑ Άνοδος" else "↑ Rising",
            color = risingColor
        )
        delta <= fallThreshold -> TrendBadgeSpec(
            label = if (language == AppLanguage.GREEK) "↓ Πτώση" else "↓ Falling",
            color = fallingColor
        )
        else -> TrendBadgeSpec(
            label = if (language == AppLanguage.GREEK) "→ Σταθερό" else "→ Steady",
            color = steadyColor
        )
    }
}

@Composable
private fun QuickMetricBentoCard(
    title: String,
    primaryValue: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    gaugeProgress: Float = 0.5f,
    gaugeColors: List<Color> = listOf(accent, CyanGlow),
    showFullSpectrumTrack: Boolean = false,
    trendValues: List<Float> = emptyList(),
    trendBadge: TrendBadgeSpec? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ZephyrGlassCard(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick),
        cornerRadius = 26.dp,
        accentColor = accent
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ZephyrIconBadge(
                    icon = icon,
                    tint = accent,
                    contentDescription = title,
                    badgeSize = 26.dp,
                    iconSize = 14.dp
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White.copy(alpha = 0.94f),
                    letterSpacing = 0.3.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = primaryValue,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (trendBadge != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = trendBadge.color.copy(alpha = 0.16f),
                            border = BorderStroke(0.8.dp, trendBadge.color.copy(alpha = 0.42f))
                        ) {
                            Text(
                                text = trendBadge.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = trendBadge.color,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (trendValues.size >= 2) {
                    ZephyrTrendSparkline(
                        values = trendValues,
                        accentColor = accent,
                        endAccentColor = trendBadge?.color ?: CyanGlow
                    )
                } else {
                    ZephyrTelemetryBar(
                        progress = gaugeProgress,
                        gradientColors = gaugeColors,
                        showFullSpectrumTrack = showFullSpectrumTrack
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.90f),
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

internal fun resolveIsNightForClock(
    apiIsDay: Boolean,
    clockLabel: String,
    sunriseLabel: String?,
    sunsetLabel: String?
): Boolean {
    val nowMin = parseHourMinuteToMinutes(clockLabel)
    val riseMin = parseHourMinuteToMinutes(sunriseLabel)
    val setMin = parseHourMinuteToMinutes(sunsetLabel)
    if (nowMin != null && riseMin != null && setMin != null && setMin > riseMin) {
        return nowMin < riseMin || nowMin >= setMin
    }
    return !apiIsDay
}

private fun parseHourMinuteToMinutes(hhMm: String?): Int? {
    val parts = hhMm?.trim()?.split(":") ?: return null
    if (parts.size < 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].take(2).toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}

internal fun computeGoldenHourClock(sunsetClock: String): String {
    val sunsetMins = parseHourMinuteToMinutes(sunsetClock) ?: return sunsetClock
    val goldenMins = (sunsetMins - 45).coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", goldenMins / 60, goldenMins % 60)
}

internal data class SolarCountdownInfo(
    val isDaytime: Boolean,
    val minutesRemaining: Int,
    val shortBadgeLabel: String,
    val detailLabel: String
)

internal fun computeNextSolarCountdown(
    nowClockLabel: String,
    sunriseClock: String,
    sunsetClock: String,
    nextSunriseClock: String = sunriseClock,
    isGreek: Boolean = false,
    use24HourClock: Boolean = true
): SolarCountdownInfo {
    val nowMin = parseHourMinuteToMinutes(nowClockLabel) ?: 720
    val riseMin = parseHourMinuteToMinutes(sunriseClock) ?: 402
    val setMin = parseHourMinuteToMinutes(sunsetClock) ?: 1085
    val nextRiseMin = parseHourMinuteToMinutes(nextSunriseClock) ?: riseMin

    val isDaytime = setMin > riseMin && nowMin in riseMin until setMin
    val remainingMinutes = when {
        isDaytime -> (setMin - nowMin).coerceAtLeast(0)
        nowMin < riseMin -> (riseMin - nowMin).coerceAtLeast(0)
        else -> ((1440 - nowMin) + nextRiseMin).coerceAtLeast(0)
    }
    val rawTargetClock = when {
        isDaytime -> sunsetClock
        nowMin < riseMin -> sunriseClock
        else -> nextSunriseClock
    }
    val targetClock = WeatherUnits(use24HourClock = use24HourClock).formatClock(rawTargetClock)
    val hours = remainingMinutes / 60
    val mins = remainingMinutes % 60
    val durationText = when {
        remainingMinutes <= 0 -> if (isGreek) "< 1λ" else "< 1m"
        hours == 0 -> if (isGreek) "${mins}λ" else "${mins}m"
        mins == 0 -> if (isGreek) "${hours}ώ" else "${hours}h"
        else -> if (isGreek) "${hours}ώ ${mins}λ" else "${hours}h ${mins}m"
    }
    val shortBadge = if (isDaytime) {
        if (isGreek) "Δύση σε $durationText" else "Sunset in $durationText"
    } else {
        if (isGreek) "Ανατολή σε $durationText" else "Sunrise in $durationText"
    }
    val detail = if (isDaytime) {
        if (isGreek) {
            "Ήλιος ακόμα $durationText • Δύση στις $targetClock"
        } else {
            "Sunshine left: $durationText • Sunset at $targetClock"
        }
    } else {
        if (isGreek) {
            "Ο ήλιος ανατέλλει σε $durationText • Στις $targetClock"
        } else {
            "Sun rises in $durationText • At $targetClock"
        }
    }
    return SolarCountdownInfo(
        isDaytime = isDaytime,
        minutesRemaining = remainingMinutes,
        shortBadgeLabel = shortBadge,
        detailLabel = detail
    )
}

private fun dewPointComfortLabel(dewPointC: Double, language: AppLanguage): String =
    if (language == AppLanguage.GREEK) {
        when {
            dewPointC < 10.0 -> "Ξηρός"
            dewPointC < 16.0 -> "Άνετος"
            dewPointC < 20.0 -> "Υγρός"
            else -> "Αποπνικτικός"
        }
    } else {
        when {
            dewPointC < 10.0 -> "Crisp"
            dewPointC < 16.0 -> "Comfy"
            dewPointC < 20.0 -> "Humid"
            else -> "Muggy"
        }
    }

private fun uvCategoryDescription(uv: Double, language: AppLanguage): String =
    if (language == AppLanguage.GREEK) {
        when {
            uv < 3.0 -> "Χαμηλό UV"
            uv < 6.0 -> "Μέτριο UV • SPF 30+"
            uv < 8.0 -> "Υψηλό UV • Σκιά"
            else -> "Πολύ Υψηλό UV"
        }
    } else {
        when {
            uv < 3.0 -> "Low UV"
            uv < 6.0 -> "Moderate • SPF 30+"
            uv < 8.0 -> "High • Seek shade"
            else -> "Very High UV"
        }
    }
