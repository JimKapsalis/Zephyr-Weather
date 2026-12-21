package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.TownWebcam
import com.example.data.TownWebcamsUiState
import com.example.data.WebcamRepository
import com.example.model.AppLanguage
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.WeatherIcons
import com.example.ui.theme.ZephyrGlassCard
import com.example.ui.theme.ZephyrIconBadge
import com.example.util.WebcamImageLoader
import java.util.Locale

/**
 * Liquid Glass "Live Town Cameras" dashboard section powered by Windy Webcams API v3.
 * Renders a horizontal carousel of nearby live snapshots plus a full-screen viewer modal.
 */
@Composable
fun TownWebcamsDashboardSection(
    cityName: String,
    latitude: Double,
    longitude: Double,
    webcamsState: TownWebcamsUiState,
    language: AppLanguage,
    onRefreshWebcams: () -> Unit,
    onOpenCamerasTab: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isGreek = language == AppLanguage.GREEK
    var selectedCameraId by remember { mutableStateOf<String?>(null) }
    val readyState = webcamsState as? TownWebcamsUiState.Ready
    val refreshEpoch = readyState?.fetchedAtMs ?: 0L
    val selectedCamera = remember(selectedCameraId, readyState?.cameras) {
        selectedCameraId?.let { id -> readyState?.cameras?.find { it.id == id } }
    }

    ZephyrGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("town_webcams_section_card"),
        cornerRadius = 28.dp,
        accentColor = CyanZephyr
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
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
                        badgeSize = 32.dp,
                        iconSize = 17.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGreek) "Ζωντανές Κάμερες Πόλης" else "Live Town Cameras",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = when (webcamsState) {
                            is TownWebcamsUiState.Ready -> if (isGreek) {
                                "${webcamsState.cameras.size} κάμερες κοντά σε $cityName (εντός ${webcamsState.radiusKm} km)"
                            } else {
                                "${webcamsState.cameras.size} live cams near $cityName (within ${webcamsState.radiusKm} km)"
                            }
                            is TownWebcamsUiState.Loading -> if (isGreek) {
                                "Αναζήτηση ζωντανών καμερών…"
                            } else {
                                "Searching nearby live cameras…"
                            }
                            else -> if (isGreek) {
                                "Ζωντανή εικόνα ουρανού • $cityName"
                            } else {
                                "Live sky views • $cityName"
                            }
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanGlow.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Refresh button (minimum 48dp touch target)
                IconButton(
                    onClick = onRefreshWebcams,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("refresh_webcams_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.35f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = WeatherIcons.Refresh,
                                contentDescription = if (isGreek) "Ανανέωση καμερών" else "Refresh cameras",
                                tint = CyanGlow,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Body Content per State
            when (webcamsState) {
                is TownWebcamsUiState.Idle,
                is TownWebcamsUiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.2.dp,
                            color = CyanZephyr
                        )
                        Text(
                            text = if (isGreek) {
                                "Φόρτωση ζωντανών καμερών για $cityName…"
                            } else {
                                "Loading live cameras around $cityName…"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }

                is TownWebcamsUiState.Ready -> {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("town_webcams_carousel")
                    ) {
                        items(
                            items = webcamsState.cameras,
                            key = { cam -> cam.id }
                        ) { camera ->
                            TownWebcamPreviewCard(
                                camera = camera,
                                refreshEpoch = refreshEpoch,
                                isGreek = isGreek,
                                onClick = { selectedCameraId = camera.id }
                            )
                        }
                    }
                }

                is TownWebcamsUiState.ApiKeyNotConfigured -> {
                    WebcamFallbackActionCard(
                        title = if (isGreek) {
                            "Ζωντανές Κάμερες για $cityName"
                        } else {
                            "Live Sky Cameras for $cityName"
                        },
                        body = if (isGreek) {
                            "Ανοίξτε τη νέα καρτέλα Κάμερες για να δείτε ζωντανά όλες τις κάμερες γύρω από $cityName μέσα στην εφαρμογή."
                        } else {
                            "Open the dedicated Cameras tab to browse live interactive webcams around $cityName right inside Zephyr Weather."
                        },
                        actionLabel = if (isGreek) "Άνοιγμα Καρτέλας Καμερών" else "Open Live Cameras Tab",
                        onAction = onOpenCamerasTab,
                        testTag = "webcam_open_windy_map_button"
                    )
                }

                is TownWebcamsUiState.Empty -> {
                    WebcamFallbackActionCard(
                        title = if (isGreek) {
                            "Δεν βρέθηκαν ενεργές κάμερες κοντά σε $cityName"
                        } else {
                            "No active cameras indexed near $cityName"
                        },
                        body = if (isGreek) {
                            "Μπορείτε να εξερευνήσετε ευρύτερες κάμερες στον διαδραστικό χάρτη του Windy."
                        } else {
                            "Explore wider regional cameras around this area on the interactive Windy webcam map."
                        },
                        actionLabel = if (isGreek) "Εξερεύνηση στο Windy.com" else "Explore on Windy.com",
                        onAction = {
                            openExternalUrl(context, WebcamRepository.buildWindyMapUrl(latitude, longitude))
                        },
                        testTag = "webcam_empty_open_map_button"
                    )
                }

                is TownWebcamsUiState.Error -> {
                    WebcamFallbackActionCard(
                        title = if (isGreek) {
                            "Προσωρινό σφάλμα φόρτωσης καμερών"
                        } else {
                            "Couldn't load live cameras right now"
                        },
                        body = webcamsState.message,
                        actionLabel = if (isGreek) "Δοκιμή Ξανά" else "Retry",
                        onAction = onRefreshWebcams,
                        testTag = "webcam_retry_button"
                    )
                }
            }

            // Required Windy Attribution Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isGreek) "Κάμερες από Windy.com" else "Webcams provided by Windy.com",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.62f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            openExternalUrl(context, WebcamRepository.buildWindyMapUrl(latitude, longitude))
                        }
                        .padding(vertical = 4.dp)
                        .testTag("windy_attribution_link")
                )

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onOpenCamerasTab() }
                        .testTag("open_windy_map_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = if (isGreek) "Όλες οι Κάμερες" else "All Cameras",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = CyanGlow
                        )
                        Icon(
                            imageVector = WeatherIcons.ArrowForward,
                            contentDescription = if (isGreek) "Άνοιγμα καρτέλας καμερών" else "Open cameras tab",
                            tint = CyanGlow,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }

    // Full-Screen Live Camera Viewer Dialog
    selectedCamera?.let { camera ->
        TownWebcamFullscreenDialog(
            camera = camera,
            refreshEpoch = refreshEpoch,
            isGreek = isGreek,
            onDismiss = { selectedCameraId = null },
            onRefreshRequested = {
                onRefreshWebcams()
            }
        )
    }
}

@Composable
private fun TownWebcamPreviewCard(
    camera: TownWebcam,
    refreshEpoch: Long,
    isGreek: Boolean,
    onClick: () -> Unit
) {
    var snapshot by remember(camera.id) {
        mutableStateOf<ImageBitmap?>(
            WebcamImageLoader.getCached(camera.previewImageUrl, minFetchedAtMs = refreshEpoch)
                ?: WebcamImageLoader.getCached(camera.previewImageUrl)
        )
    }
    var lastLoadedEpoch by remember(camera.id) {
        mutableStateOf(
            if (WebcamImageLoader.getCached(camera.previewImageUrl, minFetchedAtMs = refreshEpoch) != null) {
                refreshEpoch
            } else {
                0L
            }
        )
    }
    var isLoading by remember(camera.id) {
        mutableStateOf(snapshot == null)
    }

    LaunchedEffect(camera.previewImageUrl, refreshEpoch) {
        if (snapshot == null || lastLoadedEpoch != refreshEpoch) {
            val hadFrame = snapshot != null
            if (!hadFrame) isLoading = true
            val fresh = WebcamImageLoader.loadSnapshot(
                url = camera.previewImageUrl,
                forceRefresh = hadFrame,
                minFetchedAtMs = refreshEpoch,
                fallbackUrl = camera.daylightImageUrl
            )
            if (fresh != null) {
                snapshot = fresh
                lastLoadedEpoch = refreshEpoch
            }
            isLoading = false
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0A192E).copy(alpha = 0.78f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = Modifier
            .width(248.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() }
            .testTag("webcam_card_${camera.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10.5f)
        ) {
            val loadedBitmap = snapshot
            if (loadedBitmap != null) {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Image(
                        bitmap = loadedBitmap,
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
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF0F2442), Color(0xFF081426))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = CyanZephyr
                        )
                    } else {
                        Icon(
                            imageVector = WeatherIcons.Videocam,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.45f),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            // Top & Bottom readability scrims
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF040B16).copy(alpha = 0.56f),
                                Color.Transparent,
                                Color(0xFF040B16).copy(alpha = 0.88f)
                            )
                        )
                    )
            )

            // Top Badges: LIVE status + Distance
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF061526).copy(alpha = 0.78f),
                    border = BorderStroke(
                        1.dp,
                        if (camera.isActive) EmeraldBreeze.copy(alpha = 0.60f) else AmberSol.copy(alpha = 0.50f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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
                            text = if (camera.isActive) {
                                if (isGreek) "ΖΩΝΤΑΝΑ" else "LIVE"
                            } else {
                                if (isGreek) "ΑΡΧΕΙΟ" else "RECENT"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            fontSize = 10.sp
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF061526).copy(alpha = 0.76f)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f km", camera.distanceKm),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = CyanGlow,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Bottom Caption: Title & Region
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = camera.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val locationLine = listOf(camera.city, camera.region)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(", ")
                if (locationLine.isNotBlank()) {
                    Text(
                        text = locationLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun WebcamFallbackActionCard(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF0D213B).copy(alpha = 0.56f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.76f),
                lineHeight = 18.sp
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = CyanZephyr.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.55f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onAction() }
                    .testTag(testTag)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = WeatherIcons.OpenInNew,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
internal fun TownWebcamFullscreenDialog(
    camera: TownWebcam,
    isGreek: Boolean,
    onDismiss: () -> Unit,
    onRefreshRequested: () -> Unit,
    refreshEpoch: Long = 0L,
    onSilentRefreshRequested: () -> Unit = onRefreshRequested
) {
    val context = LocalContext.current
    var showDaylight by remember(camera.id) { mutableStateOf(false) }
    val activeUrl = if (showDaylight && !camera.daylightImageUrl.isNullOrBlank()) {
        camera.daylightImageUrl
    } else {
        camera.fullImageUrl
    }
    var fullBitmap by remember(camera.id, showDaylight) {
        mutableStateOf<ImageBitmap?>(
            WebcamImageLoader.getCached(activeUrl, minFetchedAtMs = refreshEpoch)
                ?: WebcamImageLoader.getCached(activeUrl)
        )
    }
    var isLoading by remember(camera.id, showDaylight) { mutableStateOf(fullBitmap == null) }
    var reloadNonce by remember { mutableStateOf(0) }
    var relativeClockMs by remember { mutableStateOf(System.currentTimeMillis()) }
    val isResumed = rememberIsAppResumed()
    val latestSilentRefresh by rememberUpdatedState(onSilentRefreshRequested)

    LaunchedEffect(activeUrl, refreshEpoch, reloadNonce) {
        val hadExistingFrame = fullBitmap != null
        if (!hadExistingFrame) isLoading = true
        val fresh = WebcamImageLoader.loadSnapshot(
            url = activeUrl,
            forceRefresh = reloadNonce > 0 || hadExistingFrame,
            minFetchedAtMs = refreshEpoch,
            fallbackUrl = if (showDaylight) camera.fullImageUrl else camera.daylightImageUrl
        )
        if (fresh != null) {
            fullBitmap = fresh
        }
        relativeClockMs = System.currentTimeMillis()
        isLoading = false
    }

    LaunchedEffect(camera.id, showDaylight, isResumed) {
        if (!isResumed) return@LaunchedEffect
        while (kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive != false) {
            kotlinx.coroutines.delay(60_000L)
            relativeClockMs = System.currentTimeMillis()
            latestSilentRefresh()
            reloadNonce += 1
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF081527),
            border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("webcam_fullscreen_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = camera.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildString {
                            if (camera.city.isNotBlank()) append(camera.city)
                            if (camera.region.isNotBlank() && camera.region != camera.city) {
                                if (isNotEmpty()) append(", ")
                                append(camera.region)
                            }
                            if (isNotEmpty()) append(" • ")
                            append(String.format(Locale.US, "%.1f km", camera.distanceKm))
                            val freshness = WebcamRepository.formatCameraFreshnessLabel(
                                lastUpdatedEpochMs = camera.lastUpdatedEpochMs,
                                fallbackLabel = camera.lastUpdatedLabel,
                                isGreek = isGreek,
                                nowMs = relativeClockMs
                            )
                            if (freshness.isNotBlank()) {
                                append(" • ")
                                append(freshness)
                            }
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanGlow
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_webcam_dialog_button")
                    ) {
                        Icon(
                            imageVector = WeatherIcons.Close,
                            contentDescription = if (isGreek) "Κλείσιμο" else "Close",
                            tint = Color.White
                        )
                    }
                }

                // Full Snapshot Viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0D2038)),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = fullBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = camera.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.5.dp,
                            color = CyanZephyr
                        )
                    }
                }

                // Live vs Daylight Toggle (if available)
                if (!camera.daylightImageUrl.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ModeChip(
                            label = if (isGreek) "Τώρα" else "Live Now",
                            selected = !showDaylight,
                            onClick = { showDaylight = false },
                            modifier = Modifier.weight(1f)
                        )
                        ModeChip(
                            label = if (isGreek) "Ημέρα" else "Daylight",
                            selected = showDaylight,
                            onClick = { showDaylight = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Action Buttons Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                reloadNonce++
                                onRefreshRequested()
                            }
                            .testTag("webcam_dialog_refresh_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = WeatherIcons.Refresh,
                                contentDescription = null,
                                tint = CyanGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isGreek) "Ανανέωση" else "Refresh",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    val targetUrl = camera.playerUrl ?: camera.detailUrl
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = CyanZephyr.copy(alpha = 0.26f),
                        border = BorderStroke(1.dp, CyanZephyr),
                        modifier = Modifier
                            .weight(1.3f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { openExternalUrl(context, targetUrl) }
                            .testTag("webcam_dialog_watch_player_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = WeatherIcons.OpenInNew,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isGreek) "Timelapse / Live" else "Watch Timelapse",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                Text(
                    text = if (isGreek) "Κάμερες από Windy.com" else "Webcams provided by Windy.com",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.56f),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) CyanZephyr.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, if (selected) CyanZephyr else Color.White.copy(alpha = 0.16f)),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.72f)
            )
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
