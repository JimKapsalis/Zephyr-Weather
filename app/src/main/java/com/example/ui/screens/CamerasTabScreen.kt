package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SavedCityEntity
import com.example.data.TownWebcam
import com.example.data.TownWebcamsUiState
import com.example.data.WebcamRepository
import com.example.model.AppLanguage
import com.example.model.CityWeatherBundle
import com.example.model.WeatherUnits
import com.example.ui.components.TownWebcamFullscreenDialog
import com.example.ui.components.rememberIsAppResumed
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.VioletStorm
import com.example.ui.theme.WeatherIcons
import com.example.ui.theme.ZephyrGlassCard
import com.example.ui.theme.zephyrSmoothReveal
import com.example.util.WebcamImageLoader
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

/**
 * Pure, zero-clutter Live Town & Worldwide Cameras Gallery powered by Windy Webcams API v3.
 * Fetches ALL available cameras across Athens, Piraeus, suburbs/communities, Larissa, and every
 * city/town in the world via paginated queries up to 250 km, with instant community filter chips
 * and fullscreen HD viewing.
 */
@Composable
fun CamerasTabScreen(
    bundle: CityWeatherBundle?,
    savedCities: List<SavedCityEntity>,
    selectedCityId: Long,
    units: WeatherUnits,
    language: AppLanguage,
    webcamsState: TownWebcamsUiState,
    cameraSearchRadiusKm: Int,
    cameraExploreCityName: String?,
    cameraSearchQuery: String,
    cameraSearchResults: List<SavedCityEntity>,
    isSearchingCameraPlaces: Boolean,
    onSelectCity: (SavedCityEntity) -> Unit,
    onSelectCameraExploreLocation: (name: String, lat: Double, lon: Double) -> Unit,
    onSelectCameraRadius: (Int) -> Unit,
    onCameraSearchQueryChange: (String) -> Unit,
    onRefreshWebcams: () -> Unit,
    onAutoRefreshWebcams: () -> Unit = onRefreshWebcams,
    onScrollingChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK
    val isAppResumed = rememberIsAppResumed()
    val keyboardController = LocalSoftwareKeyboardController.current
    val activeSavedCity = savedCities.find { it.id == selectedCityId } ?: savedCities.firstOrNull()
    val displayCityName = cameraExploreCityName
        ?: bundle?.cityName
        ?: activeSavedCity?.name
        ?: if (isGreek) "Αθήνα" else "Athens"

    var selectedFullscreenWebcamId by remember { mutableStateOf<String?>(null) }
    var selectedCommunityFilter by remember(displayCityName, cameraSearchRadiusKm) { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val revealedKeys = remember { mutableSetOf<Any>() }

    val readyState = webcamsState as? TownWebcamsUiState.Ready
    val allLoadedCameras = readyState?.cameras ?: emptyList()
    val cameraRefreshEpoch = readyState?.fetchedAtMs ?: 0L
    val latestAutoRefresh by rememberUpdatedState(onAutoRefreshWebcams)
    val latestRefreshEpoch by rememberUpdatedState(cameraRefreshEpoch)
    var relativeClockMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var lastMinuteTickMs by remember { mutableStateOf(0L) }
    val effectiveRefreshEpoch = maxOf(cameraRefreshEpoch, lastMinuteTickMs)

    // Automatically refresh all live cameras immediately if stale on resume, then strictly every 60 seconds
    LaunchedEffect(isAppResumed, displayCityName, cameraSearchRadiusKm) {
        if (!isAppResumed) return@LaunchedEffect
        val now = System.currentTimeMillis()
        relativeClockMs = now
        if (latestRefreshEpoch > 0L && (now - latestRefreshEpoch) >= 55_000L) {
            lastMinuteTickMs = now
            latestAutoRefresh()
        }
        while (isActive) {
            delay(60_000L)
            val tickNow = System.currentTimeMillis()
            relativeClockMs = tickNow
            lastMinuteTickMs = tickNow
            latestAutoRefresh()
        }
    }

    LaunchedEffect(cameraRefreshEpoch) {
        if (cameraRefreshEpoch > 0L) {
            relativeClockMs = System.currentTimeMillis()
        }
    }

    val latestOnScrollingChanged by rememberUpdatedState(onScrollingChanged)
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling -> latestOnScrollingChanged(scrolling) }
    }
    DisposableEffect(Unit) {
        onDispose { latestOnScrollingChanged(false) }
    }

    val selectedFullscreenWebcam = remember(selectedFullscreenWebcamId, allLoadedCameras) {
        selectedFullscreenWebcamId?.let { id -> allLoadedCameras.find { it.id == id } }
    }

    // Extract distinct communities/towns with camera counts so users can browse ALL or jump to any community
    val communityCounts by remember(allLoadedCameras) {
        derivedStateOf {
            allLoadedCameras
                .map { it.city.ifBlank { it.region }.trim() }
                .filter { it.isNotBlank() }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(18)
                .map { it.key to it.value }
        }
    }

    val filteredCameras by remember(allLoadedCameras, selectedCommunityFilter) {
        derivedStateOf {
            val filter = selectedCommunityFilter
            if (filter.isNullOrBlank()) {
                allLoadedCameras
            } else {
                allLoadedCameras.filter { cam ->
                    val camCommunity = cam.city.ifBlank { cam.region }.trim()
                    camCommunity.equals(filter, ignoreCase = true)
                }
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("cameras_tab_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Worldwide Town & Community Camera Search Bar
        item(key = "cameras_global_search", contentType = "search") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF0A1D38).copy(alpha = 0.86f),
                    border = BorderStroke(
                        1.dp,
                        if (cameraSearchQuery.isNotBlank()) CyanGlow.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.22f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("cameras_search_input_container")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = WeatherIcons.Search,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(20.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (cameraSearchQuery.isEmpty()) {
                                Text(
                                    text = if (isGreek) {
                                        "Αναζήτηση κάμερας σε κάθε πόλη & δήμο..."
                                    } else {
                                        "Search cameras in any town or city worldwide..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.56f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = cameraSearchQuery,
                                onValueChange = onCameraSearchQueryChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                cursorBrush = SolidColor(CyanGlow),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cameras_search_input")
                            )
                        }
                        if (isSearchingCameraPlaces) {
                            CircularProgressIndicator(
                                color = CyanGlow,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else if (cameraSearchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onCameraSearchQueryChange("") },
                                modifier = Modifier.testTag("cameras_search_clear_button")
                            ) {
                                Icon(
                                    imageVector = WeatherIcons.Close,
                                    contentDescription = if (isGreek) "Καθαρισμός" else "Clear",
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Instant Worldwide Search Dropdown Results
                AnimatedVisibility(
                    visible = cameraSearchResults.isNotEmpty(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFF081931).copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.42f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            cameraSearchResults.take(7).forEachIndexed { idx, place ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            keyboardController?.hide()
                                            onSelectCameraExploreLocation(place.name, place.latitude, place.longitude)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("camera_search_result_$idx"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = WeatherIcons.Videocam,
                                        contentDescription = null,
                                        tint = CyanGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = place.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = listOf(place.regionName, place.countryName)
                                            .filter { it.isNotBlank() }
                                            .joinToString(", ")
                                        if (sub.isNotBlank()) {
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.68f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = WeatherIcons.ArrowForward,
                                        contentDescription = null,
                                        tint = CyanGlow.copy(alpha = 0.8f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                if (idx < cameraSearchResults.take(7).lastIndex) {
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Saved Cities Quick Switcher (shown only when user has multiple saved cities or is exploring a searched location)
        if (savedCities.size > 1 || (cameraExploreCityName != null && savedCities.isNotEmpty())) {
            item(key = "cameras_saved_cities", contentType = "city_switcher") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(savedCities, key = { "saved_${it.id}" }) { city ->
                        val isSelected = cameraExploreCityName == null && city.id == selectedCityId
                        QuickTownCameraPill(
                            label = city.name,
                            isSelected = isSelected,
                            isGps = city.isCurrentGps,
                            onClick = { onSelectCity(city) },
                            modifier = Modifier.testTag("camera_saved_city_${city.id}")
                        )
                    }
                }
            }
        }

        // 3. Compact Pure Cameras Header + Radius Selector (25 km / 75 km / 250 km)
        item(key = "cameras_header_controls", contentType = "header") {
            ZephyrGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .zephyrSmoothReveal("cameras_header_controls", revealedKeys, delayMillis = 0),
                cornerRadius = 24.dp,
                accentColor = CyanGlow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                CyanZephyr.copy(alpha = 0.28f),
                                                VioletStorm.copy(alpha = 0.28f)
                                            )
                                        )
                                    )
                                    .border(1.dp, CyanGlow.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = WeatherIcons.Videocam,
                                    contentDescription = null,
                                    tint = CyanGlow,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Text(
                                        text = displayCityName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (webcamsState is TownWebcamsUiState.Ready) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = Color(0xFF062C22).copy(alpha = 0.88f),
                                            border = BorderStroke(1.dp, EmeraldBreeze.copy(alpha = 0.82f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(EmeraldBreeze)
                                                )
                                                Text(
                                                    text = if (isGreek) {
                                                        "${webcamsState.cameras.size} ΚΑΜΕΡΕΣ"
                                                    } else {
                                                        "${webcamsState.cameras.size} LIVE"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFFD1FAE5)
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = when (webcamsState) {
                                        is TownWebcamsUiState.Ready -> {
                                            val rawSyncedAt = WebcamRepository.formatEpochToLocalTime(webcamsState.fetchedAtMs)
                                            val syncedAt = if (rawSyncedAt.isNotBlank()) units.formatClock(rawSyncedAt) else ""
                                            if (isGreek) {
                                                if (syncedAt.isNotBlank()) {
                                                    "Ανανέωση κάθε 1 λ. • Έλεγχος $syncedAt • ${webcamsState.radiusKm} km"
                                                } else {
                                                    "Ενημέρωση κάθε 1 λεπτό • ${webcamsState.radiusKm} km • Windy.com"
                                                }
                                            } else {
                                                if (syncedAt.isNotBlank()) {
                                                    "Auto-checks every 1m • Synced $syncedAt • ${webcamsState.radiusKm} km"
                                                } else {
                                                    "Auto-updates every 1 min • ${webcamsState.radiusKm} km • Windy.com"
                                                }
                                            }
                                        }
                                        is TownWebcamsUiState.Loading -> if (isGreek) {
                                            "Αναζήτηση όλων των διαθέσιμων καμερών..."
                                        } else {
                                            "Fetching all available cameras..."
                                        }
                                        else -> if (isGreek) {
                                            "Ζωντανές κάμερες πόλεων & δήμων παγκοσμίως"
                                        } else {
                                            "Live town & community webcams worldwide"
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.82f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = onRefreshWebcams,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cameras_refresh_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                            ) {
                                Box(
                                    modifier = Modifier.size(38.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = WeatherIcons.Refresh,
                                        contentDescription = if (isGreek) "Ανανέωση καμερών" else "Refresh cameras",
                                        tint = CyanGlow,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Radius Selector Pills (25 km Town / 75 km Metro & Communities / 250 km Wide)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CameraRadiusPill(
                            label = if (isGreek) "Πόλη • 25 km" else "Town • 25 km",
                            selected = cameraSearchRadiusKm == WebcamRepository.TOWN_RADIUS_KM,
                            onClick = { onSelectCameraRadius(WebcamRepository.TOWN_RADIUS_KM) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cameras_radius_25")
                        )
                        CameraRadiusPill(
                            label = if (isGreek) "Δήμοι • 75 km" else "Area • 75 km",
                            selected = cameraSearchRadiusKm == WebcamRepository.DEFAULT_RADIUS_KM,
                            onClick = { onSelectCameraRadius(WebcamRepository.DEFAULT_RADIUS_KM) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cameras_radius_75")
                        )
                        CameraRadiusPill(
                            label = if (isGreek) "Όλες • 250 km" else "All • 250 km",
                            selected = cameraSearchRadiusKm == WebcamRepository.MAX_RADIUS_KM,
                            onClick = { onSelectCameraRadius(WebcamRepository.MAX_RADIUS_KM) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cameras_radius_250")
                        )
                    }
                }
            }
        }

        // 4. Community / Town Filter Chips (All, Athens, Piraeus, Glyfada, Larissa, Volos, etc.)
        if (communityCounts.size > 1) {
            item(key = "cameras_community_filters", contentType = "community_chips") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item(key = "community_all") {
                        CommunityFilterChip(
                            label = if (isGreek) "Όλες (${allLoadedCameras.size})" else "All (${allLoadedCameras.size})",
                            selected = selectedCommunityFilter == null,
                            onClick = { selectedCommunityFilter = null },
                            modifier = Modifier.testTag("camera_community_all")
                        )
                    }
                    items(communityCounts, key = { "community_${it.first}" }) { (community, count) ->
                        CommunityFilterChip(
                            label = "$community ($count)",
                            selected = selectedCommunityFilter.equals(community, ignoreCase = true),
                            onClick = {
                                selectedCommunityFilter = if (selectedCommunityFilter.equals(community, ignoreCase = true)) {
                                    null
                                } else {
                                    community
                                }
                            }
                        )
                    }
                }
            }
        }

        // 5. Pure Live Cameras Feed States
        when (webcamsState) {
            is TownWebcamsUiState.Idle,
            is TownWebcamsUiState.Loading -> {
                item(key = "cameras_loading_state") {
                    ZephyrGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                        accentColor = CyanGlow
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = CyanGlow,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = if (isGreek) {
                                    "Φόρτωση όλων των διαθέσιμων καμερών για $displayCityName..."
                                } else {
                                    "Loading all available cameras around $displayCityName..."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.86f)
                            )
                        }
                    }
                }
            }

            is TownWebcamsUiState.Ready -> {
                itemsIndexed(
                    items = filteredCameras,
                    key = { _, cam -> "cam_${cam.id}" },
                    contentType = { _, _ -> "live_camera_card" }
                ) { index, webcam ->
                    FullWidthLiveCameraCard(
                        webcam = webcam,
                        refreshEpoch = effectiveRefreshEpoch,
                        relativeClockMs = relativeClockMs,
                        isGreek = isGreek,
                        onClick = { selectedFullscreenWebcamId = webcam.id },
                        modifier = Modifier
                            .fillMaxWidth()
                            .zephyrSmoothReveal(
                                revealKey = "cam_card_${webcam.id}",
                                revealedKeys = revealedKeys,
                                delayMillis = (index.coerceAtMost(4)) * 28,
                                durationMillis = 280,
                                slideDistanceDp = 12.dp
                            )
                            .testTag("live_camera_card_${webcam.id}")
                    )
                }

                item(key = "cameras_attribution_footer") {
                    Text(
                        text = if (isGreek) {
                            "Εμφανίζονται ${filteredCameras.size} από ${webcamsState.totalAvailable} διαθέσιμες κάμερες • Παροχή από Windy.com"
                        } else {
                            "Showing ${filteredCameras.size} of ${webcamsState.totalAvailable} available cameras • Webcams provided by Windy.com"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.62f),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }

            is TownWebcamsUiState.Empty -> {
                item(key = "cameras_empty_state") {
                    ZephyrGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                        accentColor = AmberSol
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = WeatherIcons.Videocam,
                                contentDescription = null,
                                tint = AmberSol,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = if (isGreek) {
                                    "Δεν βρέθηκαν ενεργές κάμερες κοντά σε $displayCityName"
                                } else {
                                    "No active webcams indexed near $displayCityName"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = if (isGreek) {
                                    "Δοκιμάστε ακτίνα 250 km ή αναζητήστε οποιαδήποτε πόλη παραπάνω (π.χ. Αθήνα, Πειραιάς, Λάρισα)."
                                } else {
                                    "Try expanding to 250 km or search any town above (e.g., Athens, Piraeus, Larissa)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.74f)
                            )
                        }
                    }
                }
            }

            is TownWebcamsUiState.ApiKeyNotConfigured -> {
                item(key = "cameras_api_key_state") {
                    ZephyrGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                        accentColor = CyanGlow
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isGreek) {
                                    "Απαιτείται κλειδί Windy Webcams API"
                                } else {
                                    "Windy Webcams API Key Required"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = if (isGreek) {
                                    "Προσθέστε το WINDY_WEBCAMS_API_KEY στο αρχείο .env (ή στο GitHub → Settings → Secrets → Actions για τα GitHub Release APK) και ξαναχτίστε το APK για να φορτώσουν όλες οι ζωντανές κάμερες παγκοσμίως."
                                } else {
                                    "Add WINDY_WEBCAMS_API_KEY to your .env build config (and in GitHub → Settings → Secrets → Actions for Release APKs), then rebuild to unlock all live webcams worldwide."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val context = androidx.compose.ui.platform.LocalContext.current
                            val fallbackUrl = remember(webcamsState.latitude, webcamsState.longitude) {
                                com.example.data.WebcamRepository.buildWindyMapUrl(
                                    latitude = webcamsState.latitude,
                                    longitude = webcamsState.longitude
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = CyanZephyr.copy(alpha = 0.24f),
                                border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        runCatching {
                                            val intent = android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse(fallbackUrl)
                                            ).apply {
                                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(intent)
                                        }
                                    }
                                    .testTag("cameras_open_windy_map_fallback_button")
                            ) {
                                Text(
                                    text = if (isGreek) "Άνοιγμα Ζωντανού Χάρτη Windy" else "Open Windy Live Map",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            is TownWebcamsUiState.Error -> {
                item(key = "cameras_error_state") {
                    ZephyrGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                        accentColor = AmberSol
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (isGreek) "Προσωρινό σφάλμα φόρτωσης καμερών" else "Could not load live cameras",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = webcamsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = CyanZephyr.copy(alpha = 0.24f),
                                border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onRefreshWebcams() }
                                    .testTag("cameras_retry_button")
                            ) {
                                Text(
                                    text = if (isGreek) "Επανάληψη" else "Retry",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedFullscreenWebcam?.let { webcam ->
        TownWebcamFullscreenDialog(
            camera = webcam,
            refreshEpoch = effectiveRefreshEpoch,
            isGreek = isGreek,
            onRefreshRequested = onRefreshWebcams,
            onSilentRefreshRequested = {},
            onDismiss = { selectedFullscreenWebcamId = null }
        )
    }
}

@Composable
private fun QuickTownCameraPill(
    label: String,
    isSelected: Boolean,
    isGps: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isSelected) CyanZephyr.copy(alpha = 0.28f) else Color(0xFF091A32).copy(alpha = 0.80f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) CyanGlow.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.18f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (isGps) {
                Icon(
                    imageVector = WeatherIcons.MyLocation,
                    contentDescription = null,
                    tint = EmeraldBreeze,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.82f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CameraRadiusPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) CyanZephyr.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) CyanGlow.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.15f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.76f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CommunityFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) Color(0xFF062C22).copy(alpha = 0.88f) else Color(0xFF0A1D38).copy(alpha = 0.78f),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) EmeraldBreeze.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.18f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) Color(0xFFD1FAE5) else Color.White.copy(alpha = 0.88f),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

private val CAMERA_BOTTOM_SCRIM_BRUSH = Brush.verticalGradient(
    listOf(Color.Transparent, Color(0xD8040C18))
)

@Composable
private fun FullWidthLiveCameraCard(
    webcam: TownWebcam,
    refreshEpoch: Long,
    relativeClockMs: Long,
    isGreek: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var imageBitmap by remember(webcam.id) {
        mutableStateOf<ImageBitmap?>(
            WebcamImageLoader.getCached(webcam.previewImageUrl, minFetchedAtMs = refreshEpoch)
                ?: WebcamImageLoader.getCached(webcam.previewImageUrl)
        )
    }
    var lastLoadedEpoch by remember(webcam.id) {
        mutableStateOf(
            if (WebcamImageLoader.getCached(webcam.previewImageUrl, minFetchedAtMs = refreshEpoch) != null) {
                refreshEpoch
            } else {
                0L
            }
        )
    }
    LaunchedEffect(webcam.previewImageUrl, refreshEpoch) {
        val needsFreshFetch = imageBitmap == null || lastLoadedEpoch != refreshEpoch
        if (needsFreshFetch) {
            val isSilentRefresh = imageBitmap != null
            if (!isSilentRefresh) {
                // Skip network/decode churn for cards scrolled past during a fast fling
                delay(80L)
            }
            val fresh = WebcamImageLoader.loadSnapshot(
                url = webcam.previewImageUrl,
                forceRefresh = isSilentRefresh || lastLoadedEpoch != refreshEpoch,
                minFetchedAtMs = refreshEpoch,
                fallbackUrl = webcam.daylightImageUrl
            )
            if (fresh != null) {
                imageBitmap = fresh
                lastLoadedEpoch = refreshEpoch
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF08182E).copy(alpha = 0.90f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Crisp 16:9 Live Camera Frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF051122))
            ) {
                val loadedBmp = imageBitmap
                if (loadedBmp != null) {
                    Image(
                        bitmap = loadedBmp,
                        contentDescription = webcam.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = CyanGlow.copy(alpha = 0.75f),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // Bottom cinematic gradient for clean badge readability
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .align(Alignment.BottomCenter)
                        .background(CAMERA_BOTTOM_SCRIM_BRUSH)
                )

                // Top-left LIVE indicator pill
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xCC061529),
                    border = BorderStroke(1.dp, EmeraldBreeze.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (webcam.isActive) EmeraldBreeze else AmberSol)
                        )
                        Text(
                            text = if (webcam.isActive) "LIVE" else if (isGreek) "ΑΝΕΝΕΡΓΗ" else "OFFLINE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }

                // Top-right exact distance badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xCC061529),
                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.50f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f km", webcam.distanceKm),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = CyanGlow,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }

                // Bottom-right expand fullscreen affordance
                Surface(
                    shape = CircleShape,
                    color = Color(0xB8061529),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = WeatherIcons.Fullscreen,
                            contentDescription = if (isGreek) "Πλήρης οθόνη" else "Fullscreen",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Camera Metadata Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = webcam.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val locationLine = listOf(webcam.city, webcam.region, webcam.country)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(" • ")
                    Text(
                        text = locationLine.ifBlank { if (isGreek) "Ζωντανή κάμερα ουρανού" else "Live sky camera" },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.70f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val freshnessLabel = WebcamRepository.formatCameraFreshnessLabel(
                    lastUpdatedEpochMs = webcam.lastUpdatedEpochMs,
                    fallbackLabel = webcam.lastUpdatedLabel,
                    isGreek = isGreek,
                    nowMs = relativeClockMs
                )
                if (freshnessLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = freshnessLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = CyanGlow.copy(alpha = 0.88f)
                    )
                }
            }
        }
    }
}
