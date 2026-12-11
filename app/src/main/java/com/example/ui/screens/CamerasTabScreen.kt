package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.SavedCityEntity
import com.example.data.TownWebcam
import com.example.data.TownWebcamsUiState
import com.example.data.WebcamRepository
import com.example.model.AppLanguage
import com.example.model.CityWeatherBundle
import com.example.model.WeatherUnits
import com.example.ui.components.TownWebcamFullscreenDialog
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.VioletStorm
import com.example.ui.theme.WeatherIcons
import com.example.ui.theme.ZephyrGlassCard
import com.example.ui.theme.ZephyrIconBadge
import com.example.ui.theme.zephyrSmoothReveal
import com.example.util.WebcamImageLoader
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Locale
import kotlin.math.roundToInt

private enum class CameraMapZoomPreset(
    val zoom: Int,
    val labelEn: String,
    val labelEl: String,
    val testTag: String
) {
    TOWN(11, "Town", "Πόλη", "cameras_zoom_town"),
    REGION(9, "Region", "Περιοχή", "cameras_zoom_region"),
    COUNTRY(7, "Country", "Χώρα", "cameras_zoom_country")
}

/**
 * Dedicated full-screen "Cameras" navigation tab combining:
 * 1) Always-working, zero-API-key interactive Live Town Webcams Map (Windy global webcam network)
 *    with Town / Region / Country zoom presets, recenter, and fullscreen viewer;
 * 2) Native Windy Webcams API v3 live snapshot gallery cards when configured;
 * 3) Live Sky & Visibility telemetry bar synced to the selected town.
 */
@Composable
fun CamerasTabScreen(
    bundle: CityWeatherBundle?,
    savedCities: List<SavedCityEntity>,
    selectedCityId: Long,
    units: WeatherUnits,
    language: AppLanguage,
    webcamsState: TownWebcamsUiState,
    onSelectCity: (SavedCityEntity) -> Unit,
    onRefreshWebcams: () -> Unit,
    onScrollingChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isGreek = language == AppLanguage.GREEK
    val listState = rememberLazyListState()
    val latestOnScrollingChanged by rememberUpdatedState(onScrollingChanged)
    val revealedKeys = remember { HashSet<Any>() }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling -> latestOnScrollingChanged(scrolling) }
    }
    DisposableEffect(Unit) {
        onDispose { latestOnScrollingChanged(false) }
    }

    val activeCity = remember(savedCities, selectedCityId, bundle) {
        savedCities.find { it.id == selectedCityId } ?: savedCities.firstOrNull()
    }
    val cityName = bundle?.cityName ?: activeCity?.name ?: if (isGreek) "Ελλάδα" else "Greece"
    val latitude = bundle?.latitude ?: activeCity?.latitude ?: 39.6390
    val longitude = bundle?.longitude ?: activeCity?.longitude ?: 22.4191

    var zoomPreset by remember { mutableStateOf(CameraMapZoomPreset.TOWN) }
    var mapReloadNonce by remember { mutableIntStateOf(0) }
    var showFullscreenMap by remember { mutableStateOf(false) }
    var selectedSnapshotCam by remember { mutableStateOf<TownWebcam?>(null) }

    val mapUrl = remember(latitude, longitude, zoomPreset) {
        WebcamRepository.buildWindyMapUrl(latitude, longitude, zoomPreset.zoom)
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("cameras_tab_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Saved Cities Quick-Switcher Strip
        if (savedCities.size > 1) {
            item(key = "cameras_city_switcher", contentType = "city_switcher") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cameras_city_switcher_row")
                ) {
                    items(items = savedCities, key = { it.id }) { city ->
                        val isSelected = city.id == selectedCityId
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) CyanZephyr.copy(alpha = 0.28f) else Color(0xFF0A192F).copy(alpha = 0.65f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) CyanGlow.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectCity(city) }
                                .testTag("cameras_city_pill_${city.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (city.isCurrentGps) {
                                    Icon(
                                        imageVector = WeatherIcons.MyLocation,
                                        contentDescription = null,
                                        tint = EmeraldBreeze,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = city.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Hero Live Town Cameras Header + Live Sky Telemetry Strip
        item(key = "cameras_hero_header", contentType = "cameras_header") {
            ZephyrGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .zephyrSmoothReveal("cameras_hero_header", revealedKeys, delayMillis = 0)
                    .testTag("cameras_hero_header_card"),
                cornerRadius = 26.dp,
                accentColor = CyanZephyr
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                            ZephyrIconBadge(
                                icon = WeatherIcons.Videocam,
                                tint = CyanGlow,
                                badgeSize = 38.dp,
                                iconSize = 20.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (isGreek) "Ζωντανές Κάμερες • $cityName" else "Live Cameras • $cityName",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = EmeraldBreeze.copy(alpha = 0.20f),
                                        border = BorderStroke(1.dp, EmeraldBreeze.copy(alpha = 0.65f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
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
                                                text = "LIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = EmeraldBreeze,
                                                fontSize = 9.sp
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        if (isGreek) "Πατήστε οποιαδήποτε κάμερα στον χάρτη • %.3f°, %.3f°" else "Tap any camera pin on the map • %.3f°, %.3f°",
                                        latitude,
                                        longitude
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanGlow.copy(alpha = 0.82f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                mapReloadNonce++
                                onRefreshWebcams()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cameras_tab_refresh_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.40f)),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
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

                    // Live Sky & Visibility Telemetry Pills (compare real sky camera with live metrics!)
                    if (bundle != null) {
                        val current = bundle.current
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CameraSkyMetricChip(
                                label = if (isGreek) "Θερμοκρασία" else "Temp",
                                value = units.formatTemp(current.tempC),
                                accent = AmberSol,
                                modifier = Modifier.weight(1f)
                            )
                            CameraSkyMetricChip(
                                label = if (isGreek) "Νεφοκάλυψη" else "Clouds",
                                value = "${current.cloudCoverPercent}%",
                                accent = CyanGlow,
                                modifier = Modifier.weight(1f)
                            )
                            CameraSkyMetricChip(
                                label = if (isGreek) "Ορατότητα" else "Visibility",
                                value = "${current.visibilityKm.roundToInt()} km",
                                accent = EmeraldBreeze,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 3. Always-Working Interactive Live Town Webcams Map Card
        item(key = "cameras_interactive_map", contentType = "cameras_map") {
            ZephyrGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .zephyrSmoothReveal("cameras_interactive_map", revealedKeys, delayMillis = 35)
                    .testTag("cameras_interactive_map_card"),
                cornerRadius = 28.dp,
                accentColor = VioletStorm
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Range Presets + Recenter + Fullscreen Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            CameraMapZoomPreset.entries.forEach { preset ->
                                val selected = zoomPreset == preset
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) CyanZephyr.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) CyanZephyr else Color.White.copy(alpha = 0.16f)
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { zoomPreset = preset }
                                        .testTag(preset.testTag)
                                ) {
                                    Text(
                                        text = if (isGreek) preset.labelEl else preset.labelEn,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { mapReloadNonce++ },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("cameras_recenter_button")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = EmeraldBreeze.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, EmeraldBreeze.copy(alpha = 0.45f)),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = WeatherIcons.MyLocation,
                                            contentDescription = if (isGreek) "Επανακέντρωση σε $cityName" else "Recenter on $cityName",
                                            tint = EmeraldBreeze,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { showFullscreenMap = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("cameras_fullscreen_map_button")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = CyanZephyr.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.50f)),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = WeatherIcons.Fullscreen,
                                            contentDescription = if (isGreek) "Πλήρης οθόνη" else "Fullscreen cameras",
                                            tint = CyanGlow,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Embedded Live Windy Webcams Map Viewport (works immediately with ZERO API key!)
                    LiveWindyWebcamsViewport(
                        url = mapUrl,
                        reloadNonce = mapReloadNonce,
                        isGreek = isGreek,
                        cityName = cityName,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(440.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .testTag("cameras_live_webview_container")
                    )

                    // Required Attribution & External Open Footer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isGreek) "Ζωντανές κάμερες από Windy.com" else "Webcams provided by Windy.com",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { openCameraExternalUrl(context, mapUrl) }
                                .testTag("cameras_external_map_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = if (isGreek) "Άνοιγμα σε Browser" else "Open in Browser",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CyanGlow
                                )
                                Icon(
                                    imageVector = WeatherIcons.OpenInNew,
                                    contentDescription = null,
                                    tint = CyanGlow,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Native Windy Webcams API v3 Snapshots Section (when API key is active & cameras returned)
        when (webcamsState) {
            is TownWebcamsUiState.Ready -> {
                item(key = "cameras_native_header", contentType = "section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isGreek) {
                                "Κοντινά Στιγμιότυπα (${webcamsState.cameras.size} εντός ${webcamsState.radiusKm} km)"
                            } else {
                                "Nearby Snapshots (${webcamsState.cameras.size} within ${webcamsState.radiusKm} km)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (isGreek) "Πατήστε για πλήρη οθόνη" else "Tap to expand",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanGlow.copy(alpha = 0.80f)
                        )
                    }
                }
                items(
                    items = webcamsState.cameras,
                    key = { cam -> "cam_tab_card_${cam.id}" },
                    contentType = { "native_camera_card" }
                ) { camera ->
                    NativeTownCameraWideCard(
                        camera = camera,
                        isGreek = isGreek,
                        onClick = { selectedSnapshotCam = camera }
                    )
                }
            }

            is TownWebcamsUiState.Loading -> {
                item(key = "cameras_api_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = CyanZephyr
                        )
                        Text(
                            text = if (isGreek) "Φόρτωση στιγμιότυπων HD κοντά σε $cityName…" else "Loading HD snapshots near $cityName…",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                }
            }

            else -> Unit
        }
    }

    // Full-screen Live Interactive Webcams Map Dialog
    if (showFullscreenMap) {
        Dialog(
            onDismissRequest = { showFullscreenMap = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFF061326),
                border = BorderStroke(1.2.dp, CyanZephyr.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 20.dp)
                    .testTag("cameras_fullscreen_map_dialog")
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isGreek) "Ζωντανές Κάμερες • $cityName" else "Live Town Cameras • $cityName",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isGreek) "Πατήστε οποιαδήποτε κάμερα για live/timelapse" else "Tap any camera pin for live sky & timelapse",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanGlow
                            )
                        }
                        IconButton(
                            onClick = { showFullscreenMap = false },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cameras_fullscreen_close_button")
                        ) {
                            Icon(
                                imageVector = WeatherIcons.Close,
                                contentDescription = if (isGreek) "Κλείσιμο" else "Close",
                                tint = Color.White
                            )
                        }
                    }

                    LiveWindyWebcamsViewport(
                        url = mapUrl,
                        reloadNonce = mapReloadNonce,
                        isGreek = isGreek,
                        cityName = cityName,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                }
            }
        }
    }

    // Full-screen Native Snapshot Dialog (Windy Webcams API v3)
    selectedSnapshotCam?.let { cam ->
        TownWebcamFullscreenDialog(
            camera = cam,
            isGreek = isGreek,
            onDismiss = { selectedSnapshotCam = null },
            onRefreshRequested = onRefreshWebcams
        )
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun LiveWindyWebcamsViewport(
    url: String,
    reloadNonce: Int,
    isGreek: Boolean,
    cityName: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPageLoading by remember(url, reloadNonce) { mutableStateOf(true) }
    var loadError by remember(url, reloadNonce) { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedKey by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.apply {
                    stopLoading()
                    onPause()
                    destroy()
                }
            }
            webViewRef = null
        }
    }

    Box(
        modifier = modifier
            .background(Color(0xFF071324))
    ) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.parseColor("#071324"))
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        builtInZoomControls = false
                        displayZoomControls = false
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        cacheMode = WebSettings.LOAD_DEFAULT
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                            isPageLoading = true
                            loadError = false
                        }

                        override fun onPageFinished(view: WebView?, pageUrl: String?) {
                            isPageLoading = false
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                isPageLoading = false
                                loadError = true
                            }
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val target = request?.url ?: return false
                            val host = target.host?.lowercase(Locale.US).orEmpty()
                            if (target.scheme != "https" && target.scheme != "http") {
                                return true
                            }
                            if (host.endsWith("windy.com") || host.endsWith("windytv.com")) {
                                return false
                            }
                            openCameraExternalUrl(ctx, target.toString())
                            return true
                        }
                    }
                    // Allow smooth panning & pinching inside the live camera map without LazyColumn stealing touches
                    setOnTouchListener { v, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                v.parent?.requestDisallowInterceptTouchEvent(false)
                            }
                        }
                        false
                    }
                    webViewRef = this
                }
            },
            update = { webView ->
                val targetKey = "$url#$reloadNonce"
                if (lastLoadedKey != targetKey) {
                    lastLoadedKey = targetKey
                    loadError = false
                    isPageLoading = true
                    webView.loadUrl(url)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isPageLoading) {
            LinearProgressIndicator(
                color = CyanZephyr,
                trackColor = Color(0xFF0A1D37),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.TopCenter)
            )
        }

        if (loadError) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xEB071324))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = WeatherIcons.Videocam,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = if (isGreek) "Δεν ήταν δυνατή η φόρτωση του χάρτη καμερών για $cityName" else "Couldn't load live cameras for $cityName",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = EmeraldBreeze.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, EmeraldBreeze),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    loadError = false
                                    isPageLoading = true
                                    webViewRef?.loadUrl(url)
                                }
                                .testTag("cameras_webview_retry_button")
                        ) {
                            Text(
                                text = if (isGreek) "Δοκιμή Ξανά" else "Retry",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CyanZephyr.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, CyanZephyr),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { openCameraExternalUrl(context, url) }
                        ) {
                            Text(
                                text = if (isGreek) "Άνοιγμα σε Browser" else "Open Browser",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraSkyMetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0A1B33).copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun NativeTownCameraWideCard(
    camera: TownWebcam,
    isGreek: Boolean,
    onClick: () -> Unit
) {
    var snapshot by remember(camera.previewImageUrl) {
        mutableStateOf<ImageBitmap?>(WebcamImageLoader.getCached(camera.previewImageUrl))
    }
    var isLoading by remember(camera.previewImageUrl) { mutableStateOf(snapshot == null) }

    LaunchedEffect(camera.previewImageUrl) {
        if (snapshot == null) {
            isLoading = true
            snapshot = WebcamImageLoader.loadSnapshot(camera.previewImageUrl)
            isLoading = false
        }
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF0A192E).copy(alpha = 0.80f),
        border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable { onClick() }
            .testTag("cameras_tab_snapshot_${camera.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9.5f)
        ) {
            val bmp = snapshot
            if (bmp != null) {
                AnimatedVisibility(visible = true, enter = fadeIn(), modifier = Modifier.fillMaxSize()) {
                    Image(
                        bitmap = bmp,
                        contentDescription = camera.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF0F2442), Color(0xFF081426)))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = CyanZephyr
                        )
                    } else {
                        Icon(
                            imageVector = WeatherIcons.Videocam,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF040B16).copy(alpha = 0.54f),
                                Color.Transparent,
                                Color(0xFF040B16).copy(alpha = 0.88f)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF061526).copy(alpha = 0.80f),
                    border = BorderStroke(
                        1.dp,
                        if (camera.isActive) EmeraldBreeze.copy(alpha = 0.65f) else AmberSol.copy(alpha = 0.55f)
                    )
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
                                .background(if (camera.isActive) EmeraldBreeze else AmberSol)
                        )
                        Text(
                            text = if (camera.isActive) (if (isGreek) "ΖΩΝΤΑΝΑ" else "LIVE") else (if (isGreek) "ΑΡΧΕΙΟ" else "RECENT"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            fontSize = 10.sp
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF061526).copy(alpha = 0.80f)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f km", camera.distanceKm),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = CyanGlow,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
                    .padding(14.dp)
            ) {
                Text(
                    text = camera.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = listOf(camera.city, camera.region, camera.lastUpdatedLabel)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun openCameraExternalUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
