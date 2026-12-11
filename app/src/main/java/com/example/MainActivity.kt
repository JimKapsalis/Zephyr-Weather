package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.SavedCityEntity
import com.example.model.AppLanguage
import com.example.model.SkyAtmospherePreset
import com.example.model.SkyParticleEffect
import com.example.model.WmoWeatherMapper
import com.example.ui.LoadingState
import com.example.ui.WeatherNavTab
import com.example.ui.WeatherViewModel
import com.example.ui.components.LocalWeatherAnimationsPaused
import com.example.ui.components.ProvideSharedWeatherIconAnimation
import com.example.ui.components.SetupAboutAndCreatorCard
import com.example.ui.components.SetupContinueArrowButton
import com.example.ui.components.SetupStepProgressPills
import com.example.ui.components.WeatherSkyBackdrop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import com.example.ui.screens.CamerasTabScreen
import com.example.ui.screens.CitiesTabScreen
import com.example.ui.screens.ForecastTabScreen
import com.example.ui.screens.RadarTabScreen
import com.example.ui.screens.SettingsTabScreen
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.VioletStorm
import com.example.ui.theme.WeatherIcons
import com.example.ui.theme.zephyrSmoothReveal
import com.example.util.SevereWeatherNotifier
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            ZephyrWeatherApp()
        }
    }
}

@SuppressLint("MissingPermission")
fun fetchCurrentCoordinatesWithFusedClient(
    context: Context,
    fusedLocationClient: FusedLocationProviderClient,
    viewModel: WeatherViewModel
) {
    val hasFine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val hasCoarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    if (!hasFine && !hasCoarse) {
        viewModel.onLocationPermissionDenied()
        return
    }

    viewModel.onFusedLocationSearchStarted()

    // Fast-path #1: Check synchronous Android LocationManager lastKnownLocation (< 5ms)
    val locManager = runCatching {
        context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
    }.getOrNull()
    val fastCachedLoc = runCatching {
        if (locManager == null) return@runCatching null
        val providers = buildList {
            if (hasFine) {
                add(android.location.LocationManager.GPS_PROVIDER)
            }
            add(android.location.LocationManager.PASSIVE_PROVIDER)
            add(android.location.LocationManager.NETWORK_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(android.location.LocationManager.FUSED_PROVIDER)
            }
        }
        providers.mapNotNull { provider ->
            runCatching { locManager.getLastKnownLocation(provider) }.getOrNull()
        }.filter { loc ->
            val isZero = kotlin.math.abs(loc.latitude) < 0.01 && kotlin.math.abs(loc.longitude) < 0.01
            val isEmulator = Build.FINGERPRINT.contains("generic", ignoreCase = true) ||
                Build.FINGERPRINT.contains("emulator", ignoreCase = true) ||
                Build.MODEL.contains("sdk", ignoreCase = true) ||
                Build.MODEL.contains("Emulator", ignoreCase = true) ||
                Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
                Build.HARDWARE.contains("goldfish", ignoreCase = true)
            val isUsCentroidMock = loc.latitude in 37.45..37.90 && loc.longitude in -98.35..-97.30
            val isGoogleplexMock = isEmulator && loc.latitude in 37.41..37.44 && loc.longitude in -122.10..-122.07
            !isZero && !isUsCentroidMock && !isGoogleplexMock
        }.maxByOrNull { it.time }
    }.getOrNull()

    if (fastCachedLoc != null && (System.currentTimeMillis() - fastCachedLoc.time) < 12 * 60 * 60 * 1000L) {
        viewModel.onGpsCoordinatesResolved(
            context = context,
            latitude = fastCachedLoc.latitude,
            longitude = fastCachedLoc.longitude,
            altitude = fastCachedLoc.altitude
        )
        return
    }

    // Delegate to ViewModel's multi-provider GPS engine (Fused lastLocation + High Accuracy + Balanced + LocationManager + IP fallback)
    viewModel.detectGpsLocation(context)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZephyrWeatherApp(
    viewModel: WeatherViewModel = viewModel(factory = WeatherViewModel.provideFactory(LocalContext.current)),
    fusedLocationClient: FusedLocationProviderClient? = null
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val resolveFusedClient: () -> FusedLocationProviderClient = remember(context, fusedLocationClient) {
        var cachedClient: FusedLocationProviderClient? = fusedLocationClient
        {
            cachedClient ?: LocationServices.getFusedLocationProviderClient(context.applicationContext)
                .also { cachedClient = it }
        }
    }

    var pendingTestAlertAfterNotifPermission by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.updatePermissions(
            locationGranted = hasFine || hasCoarse,
            notificationGranted = granted
        )
        if (granted) {
            if (pendingTestAlertAfterNotifPermission) {
                pendingTestAlertAfterNotifPermission = false
                viewModel.triggerLiveSevereWeatherAlertTest(context)
            } else {
                viewModel.onNotificationPermissionGranted(context)
            }
        } else {
            viewModel.onNotificationPermissionDenied()
            if (pendingTestAlertAfterNotifPermission) {
                pendingTestAlertAfterNotifPermission = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    runCatching {
                        val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(settingsIntent)
                    }
                }
            }
        }
    }

    val triggerTestAlertWithPermission: () -> Unit = {
        val hasNotifPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val canPostNow = SevereWeatherNotifier.canPostNotifications(context)
        if (hasNotifPerm && canPostNow) {
            viewModel.triggerLiveSevereWeatherAlertTest(context)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
            pendingTestAlertAfterNotifPermission = true
            runCatching {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }.onFailure {
                pendingTestAlertAfterNotifPermission = false
                viewModel.triggerLiveSevereWeatherAlertTest(context)
            }
        } else {
            // Permission granted at manifest level, but disabled in Android system notification settings
            viewModel.triggerLiveSevereWeatherAlertTest(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching {
                    val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(settingsIntent)
                }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        viewModel.updatePermissions(
            locationGranted = granted,
            notificationGranted = notifGranted
        )
        if (granted) {
            fetchCurrentCoordinatesWithFusedClient(
                context = context,
                fusedLocationClient = resolveFusedClient(),
                viewModel = viewModel
            )
        } else {
            viewModel.onLocationPermissionDenied()
        }
    }

    val triggerGpsLocate: () -> Unit = {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            fetchCurrentCoordinatesWithFusedClient(
                context = context,
                fusedLocationClient = resolveFusedClient(),
                viewModel = viewModel
            )
        } else {
            runCatching {
                val perms = arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
                locationPermissionLauncher.launch(perms)
            }.onFailure {
                viewModel.onLocationPermissionDenied()
            }
        }
    }

    // Wait until Compose commits the very first frame before kicking off deferred non-essential services
    // and launch-time permission/location sync so cold start keeps the UI thread completely responsive.
    LaunchedEffect(viewModel) {
        androidx.compose.runtime.withFrameNanos { }
        viewModel.onFirstFrameRendered()
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        viewModel.updatePermissions(
            locationGranted = hasFine || hasCoarse,
            notificationGranted = hasNotif
        )
        viewModel.autoDetectLocationOnLoad(context, hasFine || hasCoarse)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppForegroundChanged(true)
                Lifecycle.Event.ON_RESUME -> {
                    val hasFine = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val hasCoarse = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                    } else {
                        true
                    }
                    viewModel.updatePermissions(
                        locationGranted = hasFine || hasCoarse,
                        notificationGranted = hasNotif
                    )
                }
                Lifecycle.Event.ON_STOP -> viewModel.onAppForegroundChanged(false)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BackHandler(enabled = state.isLocationSetupOpen) {
        viewModel.closeLocationSetup()
    }

    BackHandler(enabled = !state.isLocationSetupOpen && state.activeTab != WeatherNavTab.FORECAST) {
        viewModel.selectTab(WeatherNavTab.FORECAST)
    }

    MyApplicationTheme(
        themeSetting = state.selectedTheme,
        wordColorPalette = state.selectedWordPalette
    ) {
        val currentLoadingState = state.loadingState
        val activeBundle = state.primaryBundle ?: (currentLoadingState as? LoadingState.Success)?.bundle
        val liveClock = com.example.ui.screens.rememberLiveGreeceClock(activeBundle?.timezoneId)
        val todayDaily = activeBundle?.daily?.firstOrNull()
        val sunriseTime = todayDaily?.sunriseTime ?: "06:42"
        val sunsetTime = todayDaily?.sunsetTime ?: "19:30"
        val activeDisplayClock = liveClock
        val visualSpec = remember(activeBundle?.current?.weatherCode, activeBundle?.current?.isDay, liveClock, sunriseTime, sunsetTime, state.skyAtmospherePreset) {
            if (activeBundle != null) {
                val isLiveNight = com.example.ui.screens.resolveIsNightForClock(
                    apiIsDay = activeBundle.current.isDay,
                    clockLabel = liveClock,
                    sunriseLabel = sunriseTime,
                    sunsetLabel = sunsetTime
                )
                val isLiveSunrise = WmoWeatherMapper.isSunriseClockTime(liveClock, sunriseTime)
                val isLiveSunset = WmoWeatherMapper.isSunsetClockTime(liveClock, sunsetTime)
                state.skyAtmospherePreset.resolveVisualSpec(
                    liveCode = activeBundle.current.weatherCode,
                    liveIsDay = !isLiveNight,
                    liveIsSunset = isLiveSunset,
                    liveIsSunrise = isLiveSunrise
                )
            } else {
                val isDefaultNight = WmoWeatherMapper.isNightHourLabel(liveClock)
                state.skyAtmospherePreset.resolveVisualSpec(
                    liveCode = 1,
                    liveIsDay = !isDefaultNight,
                    liveIsSunset = false,
                    liveIsSunrise = false
                )
            }
        }
        val solarTransitionProgress = remember(visualSpec.particleEffect, activeDisplayClock, sunriseTime, sunsetTime, state.skyAtmospherePreset) {
            when {
                state.skyAtmospherePreset == SkyAtmospherePreset.SUNRISE_DAWN -> 0.55f
                state.skyAtmospherePreset == SkyAtmospherePreset.SUNSET_TWILIGHT -> 0.55f
                visualSpec.particleEffect == SkyParticleEffect.SUNRISE_DAWN ->
                    WmoWeatherMapper.computeSolarEventProgress(activeDisplayClock, sunriseTime, 35, 50)
                visualSpec.particleEffect == SkyParticleEffect.SUNSET_DUSK ->
                    WmoWeatherMapper.computeSolarEventProgress(activeDisplayClock, sunsetTime, 50, 40)
                else -> 0.5f
            }
        }

        // Automatically dismiss any status banner once shown so it never stays stuck on screen
        LaunchedEffect(state.statusBanner) {
            if (state.statusBanner != null) {
                delay(2200)
                viewModel.dismissBanner()
            }
        }

        val animationsPausedState = remember { mutableStateOf(false) }
        LaunchedEffect(state.activeTab) {
            animationsPausedState.value = false
        }
        val onTabScrollingChanged: (Boolean) -> Unit = remember {
            { scrolling -> animationsPausedState.value = scrolling }
        }
        val rootBackdropBrush = remember(visualSpec.gradientTop, visualSpec.gradientMid, visualSpec.gradientBottom) {
            Brush.verticalGradient(
                colors = listOf(
                    visualSpec.gradientTop,
                    visualSpec.gradientMid,
                    visualSpec.gradientBottom
                )
            )
        }
        val logoBorderBrush = remember {
            Brush.verticalGradient(
                colors = listOf(
                    CyanGlow.copy(alpha = 0.65f),
                    CyanZephyr.copy(alpha = 0.30f)
                )
            )
        }
        val topBarScrimBrush = remember {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF040C1A).copy(alpha = 0.96f),
                    Color(0xFF061224).copy(alpha = 0.82f),
                    Color(0xFF061224).copy(alpha = 0.0f)
                )
            )
        }
        val isSetupScreenVisible = state.isLocationSetupOpen ||
            (state.isInitialDbLoaded && state.primaryBundle == null && state.savedCities.isEmpty())

        CompositionLocalProvider(LocalWeatherAnimationsPaused provides animationsPausedState) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(rootBackdropBrush)
        ) {
            WeatherSkyBackdrop(
                visualSpec = visualSpec,
                solarTransitionProgress = solarTransitionProgress,
                showLiveParticles = state.activeTab == WeatherNavTab.FORECAST && !isSetupScreenVisible,
                modifier = Modifier.fillMaxSize()
            )

            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .then(
                                        if (!isSetupScreenVisible) {
                                            Modifier.clickable { viewModel.openLocationSetup() }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .testTag("app_brand_logo_header")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF0A182D).copy(alpha = 0.82f),
                                    border = BorderStroke(
                                        width = 1.2.dp,
                                        brush = logoBorderBrush
                                    ),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                            contentDescription = stringResource(R.string.app_name),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val topBarCityName = activeBundle?.cityName
                                        ?: state.savedCities.find { it.id == state.selectedCityId }?.name
                                        ?: state.savedCities.firstOrNull()?.name
                                    if (!topBarCityName.isNullOrBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(EmeraldBreeze)
                                            )
                                            Text(
                                                text = "$topBarCityName • $liveClock",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CyanGlow,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        actions = {
                            // Location Setup / Search Quick Button (hidden while already in Setup)
                            if (!isSetupScreenVisible) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF082524).copy(alpha = 0.72f),
                                    border = BorderStroke(1.1.dp, EmeraldBreeze.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable { viewModel.openLocationSetup() }
                                        .testTag("top_bar_location_setup_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = WeatherIcons.MyLocation,
                                            contentDescription = "Setup Location",
                                            tint = EmeraldBreeze,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                            // Language Quick Toggle Pill (EN / ΕΛ)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF0A203B).copy(alpha = 0.72f),
                                border = BorderStroke(1.1.dp, CyanZephyr.copy(alpha = 0.62f)),
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { viewModel.toggleAppLanguage() }
                                    .testTag("language_toggle_button")
                            ) {
                                Text(
                                    text = state.language.shortBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = CyanGlow,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }

                            // Unit Toggle Pill Button (°C / °F)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF231D10).copy(alpha = 0.72f),
                                border = BorderStroke(1.1.dp, AmberSol.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { viewModel.toggleTemperatureUnit() }
                                    .testTag("unit_toggle_button")
                            ) {
                                Text(
                                    text = if (state.units.useFahrenheit) "°F" else "°C",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AmberSol,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            titleContentColor = Color.White
                        ),
                        modifier = Modifier
                            .background(topBarScrimBrush)
                            .testTag("weather_top_bar")
                    )
                },
                bottomBar = {
                    if (!isSetupScreenVisible) {
                        ZephyrBottomNavBar(
                            activeTab = state.activeTab,
                            language = state.language,
                            hasAppUpdateAvailable = state.isNewGitHubReleaseAvailable,
                            onSelectTab = { viewModel.selectTab(it) }
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                        .clipToBounds()
                ) {
                    if (state.isLocationSetupOpen) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("location_setup_modal_container")
                        ) {
                            LocationSetupSearchingScreen(
                                language = state.language,
                                isLocatingGps = state.isLocatingGps,
                                isLocationPermissionGranted = state.isLocationPermissionGranted,
                                searchQuery = state.searchQuery,
                                searchResults = state.searchResults,
                                isSearching = state.isSearching,
                                suggestedCities = state.suggestedCities,
                                canDismiss = state.primaryBundle != null || state.savedCities.isNotEmpty(),
                                onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                onSelectCity = { viewModel.addAndSelectCity(it) },
                                onRequestGpsLocation = triggerGpsLocate,
                                onDismiss = {
                                    if (state.primaryBundle != null) {
                                        viewModel.closeLocationSetup()
                                    } else {
                                        state.savedCities.firstOrNull()?.let { viewModel.selectCity(it) }
                                    }
                                }
                            )
                        }
                    } else {
                        ProvideSharedWeatherIconAnimation(
                            enabled = state.activeTab == WeatherNavTab.FORECAST || state.activeTab == WeatherNavTab.CITIES
                        ) {
                        val tabEasing = remember { CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f) }
                        AnimatedContent(
                            targetState = state.activeTab,
                            transitionSpec = {
                                val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                (fadeIn(animationSpec = tween(durationMillis = 220, easing = tabEasing)) +
                                    slideInHorizontally(
                                        animationSpec = tween(durationMillis = 240, easing = tabEasing),
                                        initialOffsetX = { fullWidth -> direction * (fullWidth / 18) }
                                    ) +
                                    scaleIn(
                                        initialScale = 0.988f,
                                        animationSpec = tween(durationMillis = 240, easing = tabEasing)
                                    )) togetherWith
                                    fadeOut(animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing))
                            },
                            label = "mainTabFluidTransition"
                        ) { targetTab ->
                        when (targetTab) {
                            WeatherNavTab.FORECAST -> {
                                when (currentLoadingState) {
                                    is LoadingState.Loading -> {
                                        val fallbackCity = state.savedCities.find { it.id == state.selectedCityId }
                                            ?: state.savedCities.firstOrNull()
                                        val resolvedBundle = state.primaryBundle
                                            ?: fallbackCity?.let { viewModel.buildFallbackPreviewForUi(it) }

                                        if (resolvedBundle != null) {
                                            ForecastTabScreen(
                                                bundle = resolvedBundle,
                                                savedCities = state.savedCities,
                                                suggestedCities = state.suggestedCities,
                                                selectedCityId = state.selectedCityId,
                                                selectedProvider = state.selectedProvider,
                                                chartMode = state.chartMode,
                                                selectedHourIndex = state.selectedHourIndex,
                                                expandedDayIndex = state.expandedDayIndex,
                                                units = state.units,
                                                language = state.language,
                                                skyAtmospherePreset = state.skyAtmospherePreset,
                                                isRefreshing = state.isRefreshing,
                                                isLocatingGps = state.isLocatingGps,
                                                searchQuery = state.searchQuery,
                                                searchResults = state.searchResults,
                                                isSearching = state.isSearching,
                                                animationTriggerKey = state.animationTriggerKey,
                                                activeSevereAlert = state.activeSevereAlert,
                                                activeSevereAlerts = state.activeSevereAlerts,
                                                dismissedAlertIds = state.dismissedAlertIds,
                                                webcamsState = state.townWebcamsState,
                                                onRefresh = { viewModel.refreshCurrentWeather() },
                                                onRefreshWebcams = { viewModel.refreshTownWebcams() },
                                                onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                                onAddAndSelectCity = { viewModel.addAndSelectCity(it) },
                                                onRequestGpsLocation = triggerGpsLocate,
                                                onTriggerTestAlert = triggerTestAlertWithPermission,
                                                onDismissAlert = { viewModel.dismissSevereAlert(it) },
                                                onRestoreDismissedAlerts = { viewModel.restoreDismissedAlerts() },
                                                onSelectSkyPreset = { viewModel.setSkyAtmospherePreset(it) },
                                                onSelectCity = { viewModel.selectCity(it, switchToForecastTab = false) },
                                                onSelectChartMode = { viewModel.setChartMode(it) },
                                                onSelectHourIndex = { viewModel.selectHourIndex(it) },
                                                onToggleExpandDay = { viewModel.toggleExpandedDay(it) },
                                                onNavigateToRadar = { viewModel.selectTab(WeatherNavTab.RADAR) },
                                                onOpenCamerasTab = { viewModel.selectTab(WeatherNavTab.CAMERAS) },
                                                onScrollingChanged = onTabScrollingChanged
                                            )
                                        } else if (state.isInitialDbLoaded && state.savedCities.isEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .testTag("loading_empty_scaffold")
                                            ) {
                                                LocationSetupSearchingScreen(
                                                    language = state.language,
                                                    isLocatingGps = state.isLocatingGps,
                                                    isLocationPermissionGranted = state.isLocationPermissionGranted,
                                                    searchQuery = state.searchQuery,
                                                    searchResults = state.searchResults,
                                                    isSearching = state.isSearching,
                                                    suggestedCities = state.suggestedCities,
                                                    canDismiss = state.savedCities.isNotEmpty(),
                                                    onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                                    onSelectCity = { viewModel.addAndSelectCity(it) },
                                                    onRequestGpsLocation = triggerGpsLocate,
                                                    onDismiss = {
                                                        state.savedCities.firstOrNull()?.let { viewModel.selectCity(it) }
                                                    }
                                                )
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .testTag("loading_empty_scaffold")
                                            )
                                        }
                                    }

                                    is LoadingState.Error -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .testTag("loading_error_scaffold"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = currentLoadingState.message,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White.copy(alpha = 0.75f)
                                            )
                                        }
                                    }

                                    is LoadingState.Success -> {
                                        ForecastTabScreen(
                                            bundle = currentLoadingState.bundle,
                                            savedCities = state.savedCities,
                                            suggestedCities = state.suggestedCities,
                                            selectedCityId = state.selectedCityId,
                                            selectedProvider = state.selectedProvider,
                                            chartMode = state.chartMode,
                                            selectedHourIndex = state.selectedHourIndex,
                                            expandedDayIndex = state.expandedDayIndex,
                                            units = state.units,
                                            language = state.language,
                                            skyAtmospherePreset = state.skyAtmospherePreset,
                                            isRefreshing = state.isRefreshing,
                                            isLocatingGps = state.isLocatingGps,
                                            searchQuery = state.searchQuery,
                                            searchResults = state.searchResults,
                                            isSearching = state.isSearching,
                                            animationTriggerKey = state.animationTriggerKey,
                                            activeSevereAlert = state.activeSevereAlert,
                                            activeSevereAlerts = state.activeSevereAlerts,
                                            dismissedAlertIds = state.dismissedAlertIds,
                                            webcamsState = state.townWebcamsState,
                                            onRefresh = { viewModel.refreshCurrentWeather() },
                                            onRefreshWebcams = { viewModel.refreshTownWebcams() },
                                            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                            onAddAndSelectCity = { viewModel.addAndSelectCity(it) },
                                            onRequestGpsLocation = triggerGpsLocate,
                                            onTriggerTestAlert = triggerTestAlertWithPermission,
                                            onDismissAlert = { viewModel.dismissSevereAlert(it) },
                                            onRestoreDismissedAlerts = { viewModel.restoreDismissedAlerts() },
                                            onSelectSkyPreset = { viewModel.setSkyAtmospherePreset(it) },
                                            onSelectCity = { viewModel.selectCity(it, switchToForecastTab = false) },
                                            onSelectChartMode = { viewModel.setChartMode(it) },
                                            onSelectHourIndex = { viewModel.selectHourIndex(it) },
                                            onToggleExpandDay = { viewModel.toggleExpandedDay(it) },
                                            onNavigateToRadar = { viewModel.selectTab(WeatherNavTab.RADAR) },
                                            onOpenCamerasTab = { viewModel.selectTab(WeatherNavTab.CAMERAS) },
                                            onScrollingChanged = onTabScrollingChanged
                                        )
                                    }
                                }
                            }

                            WeatherNavTab.RADAR -> {
                                val fallbackCity = state.savedCities.find { it.id == state.selectedCityId }
                                    ?: state.savedCities.firstOrNull()
                                val resolvedRadarBundle = (currentLoadingState as? LoadingState.Success)?.bundle
                                    ?: state.primaryBundle
                                    ?: fallbackCity?.let { viewModel.buildFallbackPreviewForUi(it) }
                                if (resolvedRadarBundle != null) {
                                    RadarTabScreen(
                                        bundle = resolvedRadarBundle,
                                        units = state.units,
                                        language = state.language,
                                        selectedLayer = state.radarLayer,
                                        selectedTimelineIndex = state.radarTimelineIndex,
                                        isRefreshing = state.isRefreshing,
                                        onRefresh = { viewModel.refreshCurrentWeather() },
                                        onSelectLayer = { viewModel.selectRadarLayer(it) },
                                        onSelectTimelineIndex = { viewModel.selectRadarTimelineIndex(it) },
                                        onScrollingChanged = onTabScrollingChanged
                                    )
                                } else if (state.isInitialDbLoaded) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("loading_empty_scaffold")
                                    ) {
                                        LocationSetupSearchingScreen(
                                            language = state.language,
                                            isLocatingGps = state.isLocatingGps,
                                            isLocationPermissionGranted = state.isLocationPermissionGranted,
                                            searchQuery = state.searchQuery,
                                            searchResults = state.searchResults,
                                            isSearching = state.isSearching,
                                            suggestedCities = state.suggestedCities,
                                            canDismiss = state.savedCities.isNotEmpty(),
                                            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                            onSelectCity = { viewModel.addAndSelectCity(it) },
                                            onRequestGpsLocation = triggerGpsLocate,
                                            onDismiss = {
                                                state.savedCities.firstOrNull()?.let { viewModel.selectCity(it) }
                                            }
                                        )
                                    }
                                } else {
                                    Box(modifier = Modifier.fillMaxSize())
                                }
                            }

                            WeatherNavTab.CAMERAS -> {
                                val fallbackCity = state.savedCities.find { it.id == state.selectedCityId }
                                    ?: state.savedCities.firstOrNull()
                                val resolvedCamBundle = (currentLoadingState as? LoadingState.Success)?.bundle
                                    ?: state.primaryBundle
                                    ?: fallbackCity?.let { viewModel.buildFallbackPreviewForUi(it) }
                                CamerasTabScreen(
                                    bundle = resolvedCamBundle,
                                    savedCities = state.savedCities,
                                    selectedCityId = state.selectedCityId,
                                    units = state.units,
                                    language = state.language,
                                    webcamsState = state.townWebcamsState,
                                    cameraSearchRadiusKm = state.cameraSearchRadiusKm,
                                    cameraExploreCityName = state.cameraExploreCityName,
                                    cameraSearchQuery = state.cameraSearchQuery,
                                    cameraSearchResults = state.cameraSearchResults,
                                    isSearchingCameraPlaces = state.isSearchingCameraPlaces,
                                    onSelectCity = { viewModel.selectCity(it, switchToForecastTab = false) },
                                    onSelectCameraExploreLocation = { name, lat, lon ->
                                        viewModel.selectCameraExploreLocation(name, lat, lon)
                                    },
                                    onSelectCameraRadius = { viewModel.selectCameraSearchRadius(it) },
                                    onCameraSearchQueryChange = { viewModel.updateCameraSearchQuery(it) },
                                    onRefreshWebcams = { viewModel.refreshTownWebcams(silent = false) },
                                    onAutoRefreshWebcams = { viewModel.refreshTownWebcams(silent = true) },
                                    onScrollingChanged = onTabScrollingChanged
                                )
                            }

                            WeatherNavTab.CITIES -> CitiesTabScreen(
                                savedCities = state.savedCities,
                                suggestedCities = state.suggestedCities,
                                selectedCityId = state.selectedCityId,
                                searchQuery = state.searchQuery,
                                searchResults = state.searchResults,
                                isSearching = state.isSearching,
                                isRefreshing = state.isRefreshing,
                                units = state.units,
                                language = state.language,
                                onRefresh = { viewModel.refreshCurrentWeather() },
                                onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                onAddCity = { viewModel.addAndSelectCity(it) },
                                onSelectCity = { viewModel.selectCity(it, switchToForecastTab = true) },
                                onTogglePinCity = { viewModel.togglePinCity(it) },
                                onRemoveCity = { viewModel.removeCity(it) },
                                onScrollingChanged = onTabScrollingChanged
                            )

                            WeatherNavTab.SETTINGS -> SettingsTabScreen(
                                bundle = state.primaryBundle,
                                selectedProvider = state.selectedProvider,
                                selectedTheme = state.selectedTheme,
                                selectedWordPalette = state.selectedWordPalette,
                                refreshInterval = state.refreshInterval,
                                batterySaverSyncEnabled = state.batterySaverSyncEnabled,
                                units = state.units,
                                language = state.language,
                                emyAlertsEnabled = state.emyAlertsEnabled,
                                rainAlertsEnabled = state.rainAlertsEnabled,
                                isLocationPermissionGranted = state.isLocationPermissionGranted,
                                isNotificationPermissionGranted = state.isNotificationPermissionGranted,
                                onNotificationPermissionDenied = { viewModel.onNotificationPermissionDenied() },
                                onSelectLanguage = { viewModel.setAppLanguage(it) },
                                onSelectProvider = { viewModel.setWeatherProvider(it) },
                                onSelectTheme = { viewModel.setAppTheme(it) },
                                onSelectWordPalette = { viewModel.setWordColorPalette(it) },
                                onSelectRefreshInterval = { viewModel.setRefreshInterval(it) },
                                onToggleBatterySaverSync = { viewModel.toggleBatterySaverSync() },
                                onToggleTemperatureUnit = { viewModel.toggleTemperatureUnit() },
                                onToggleWindUnit = { viewModel.toggleWindUnit() },
                                onTogglePressureUnit = { viewModel.togglePressureUnit() },
                                onToggleEmyAlerts = { viewModel.toggleEmyAlerts() },
                                onToggleRainAlerts = { viewModel.toggleRainAlerts() },
                                onRequestGpsLocation = triggerGpsLocate,
                                onOpenLocationSetup = { viewModel.openLocationSetup() },
                                onTriggerTestAlert = triggerTestAlertWithPermission,
                                isCheckingUpdates = state.isCheckingUpdates,
                                appVersionLabel = state.appVersionLabel,
                                lastUpdateCheckStatus = state.lastUpdateCheckStatus,
                                githubRepoSlug = state.githubRepoSlug,
                                latestReleaseTag = state.latestReleaseTag,
                                latestReleaseNotes = state.latestReleaseNotes,
                                isNewGitHubReleaseAvailable = state.isNewGitHubReleaseAvailable,
                                totalApkDownloads = state.totalApkDownloads,
                                backgroundUpdateCheckEnabled = state.backgroundUpdateCheckEnabled,
                                lastBackgroundUpdateCheckEpochMs = state.lastBackgroundUpdateCheckEpochMs,
                                onToggleBackgroundUpdateCheck = { viewModel.toggleBackgroundUpdateCheck(it) },
                                onOpenWhatsNewDialog = { viewModel.openWhatsNewDialog() },
                                onUpdateGitHubRepoSlug = { viewModel.updateGitHubRepoSlug(it) },
                                onOpenGitHubReleaseDownload = { directApk ->
                                    viewModel.openGitHubReleaseDownload(context, directApk)
                                },
                                onCheckForUpdates = { viewModel.checkForAppAndWeatherUpdates(context) },
                                onSendFeedbackEmail = { category, rating, message ->
                                    viewModel.sendFeedbackEmail(context, category, rating, message)
                                },
                                onScrollingChanged = onTabScrollingChanged
                            )
                        }
                        }
                        }
                    }

                    if (state.showWhatsNewDialog && state.isInitialDbLoaded && !state.isLocationSetupOpen) {
                        com.example.ui.components.WhatsNewChangelogDialog(
                            language = state.language,
                            versionLabel = state.appVersionLabel,
                            remoteReleaseNotes = state.installedVersionReleaseNotes,
                            onDismiss = { viewModel.dismissWhatsNewDialog() }
                        )
                    } else if (state.showUpcomingReleaseChangelogDialog && state.isNewGitHubReleaseAvailable) {
                        com.example.ui.components.WhatsNewChangelogDialog(
                            language = state.language,
                            versionLabel = state.latestReleaseTag,
                            remoteReleaseNotes = state.latestReleaseNotes,
                            isUpcomingUpdatePreview = true,
                            onDownloadUpdate = {
                                viewModel.openGitHubReleaseDownload(context, directApk = true)
                            },
                            onDismiss = { viewModel.dismissUpcomingReleaseChangelogDialog() }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                    ) {
                        AnimatedVisibility(
                            visible = state.isNewGitHubReleaseAvailable,
                            enter = slideInVertically() + fadeIn(),
                            exit = slideOutVertically() + fadeOut()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = Color(0xFF0A2E26).copy(alpha = 0.96f),
                                border = BorderStroke(1.2.dp, Color(0xFF34D399).copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .clickable {
                                        viewModel.openGitHubReleaseDownload(context, directApk = true)
                                    }
                                    .testTag("new_app_update_available_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = WeatherIcons.Refresh,
                                            contentDescription = null,
                                            tint = Color(0xFF34D399),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (state.language == AppLanguage.GREEK) {
                                                "🚀 Νέα ενημέρωση (${state.latestReleaseTag})!"
                                            } else {
                                                "🚀 New Update (${state.latestReleaseTag})!"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 2
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.White.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable { viewModel.openUpcomingReleaseChangelogDialog() }
                                            .testTag("banner_view_changelog_button")
                                    ) {
                                        Text(
                                            text = if (state.language == AppLanguage.GREEK) "ΑΛΛΑΓΕΣ" else "NOTES",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = CyanGlow,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xFF10B981).copy(alpha = 0.25f),
                                        border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = if (state.language == AppLanguage.GREEK) "ΛΗΨΗ" else "GET APK",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF6EE7B7),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = state.statusBanner != null,
                            enter = slideInVertically() + fadeIn(),
                            exit = slideOutVertically() + fadeOut()
                        ) {
                        state.statusBanner?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = Color(0xFF132A46).copy(alpha = 0.95f),
                                border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .testTag("status_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = WeatherIcons.LocationOn,
                                            contentDescription = null,
                                            tint = CyanZephyr,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.dismissBanner() },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = WeatherIcons.Close,
                                            contentDescription = "Dismiss",
                                            tint = Color.White.copy(alpha = 0.7f),
                                            modifier = Modifier.size(16.dp)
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
}

@Composable
fun ZephyrBottomNavBar(
    activeTab: WeatherNavTab,
    language: AppLanguage = AppLanguage.ENGLISH,
    hasAppUpdateAvailable: Boolean = false,
    onSelectTab: (WeatherNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = remember(language) {
        listOf(
            NavigationItemData(
                tab = WeatherNavTab.FORECAST,
                label = if (language == AppLanguage.GREEK) "Καιρός" else "Forecast",
                activeIcon = WeatherIcons.PartlySunny,
                inactiveIcon = WeatherIcons.PartlySunny,
                tag = "nav_tab_forecast",
                multiColorWhenActive = true
            ),
            NavigationItemData(
                tab = WeatherNavTab.RADAR,
                label = if (language == AppLanguage.GREEK) "Ραντάρ" else "Radar",
                activeIcon = WeatherIcons.NavRadarActive,
                inactiveIcon = WeatherIcons.NavRadarActive,
                tag = "nav_tab_radar",
                multiColorWhenActive = true
            ),
            NavigationItemData(
                tab = WeatherNavTab.CAMERAS,
                label = if (language == AppLanguage.GREEK) "Κάμερες" else "Cameras",
                activeIcon = WeatherIcons.NavCamerasActive,
                inactiveIcon = WeatherIcons.NavCamerasActive,
                tag = "nav_tab_cameras",
                multiColorWhenActive = true
            ),
            NavigationItemData(
                tab = WeatherNavTab.CITIES,
                label = if (language == AppLanguage.GREEK) "Πόλεις" else "Cities",
                activeIcon = WeatherIcons.NavCitiesActive,
                inactiveIcon = WeatherIcons.NavCitiesActive,
                tag = "nav_tab_cities",
                multiColorWhenActive = true
            ),
            NavigationItemData(
                tab = WeatherNavTab.SETTINGS,
                label = if (language == AppLanguage.GREEK) "Ρυθμίσεις" else "Settings",
                activeIcon = WeatherIcons.NavSettingsActive,
                inactiveIcon = WeatherIcons.NavSettingsActive,
                tag = "nav_tab_settings",
                multiColorWhenActive = true
            )
        )
    }

    // Luminous chromatic crystal glass outer rim
    val barOuterBorder = remember {
        BorderStroke(
            width = 1.25.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    AmberSol.copy(alpha = 0.60f),
                    CyanGlow.copy(alpha = 0.60f),
                    VioletStorm.copy(alpha = 0.54f),
                    EmeraldBreeze.copy(alpha = 0.60f)
                )
            )
        )
    }
    // Layered vertical Liquid Glass sheen + crisp deep obsidian frost (zero bleed-through)
    val barGlassSheen = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.14f),
                Color(0xFF0B1F3B).copy(alpha = 0.72f),
                Color(0xFF040D1B).copy(alpha = 0.86f)
            )
        )
    }
    val topCausticHighlight = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.50f),
                CyanGlow.copy(alpha = 0.62f),
                Color.White.copy(alpha = 0.44f),
                Color.Transparent
            )
        )
    }
    val bottomBarBackdropBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFF030B17).copy(alpha = 0.82f),
                Color(0xFF020813).copy(alpha = 0.96f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(bottomBarBackdropBrush)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("weather_bottom_bar")
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = Color(0xFF06152B).copy(alpha = 0.95f),
            border = barOuterBorder,
            shadowElevation = 14.dp,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(barGlassSheen)
            ) {
                // Specular top caustic rim glint across the floating glass capsule
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(1.dp)
                        .align(Alignment.TopCenter)
                        .background(topCausticHighlight)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 5.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val isSelected = activeTab == item.tab
                        val activeIndicatorBrush = remember(item.tab) {
                            when (item.tab) {
                                WeatherNavTab.FORECAST -> Brush.horizontalGradient(listOf(AmberSol, CyanZephyr))
                                WeatherNavTab.RADAR -> Brush.horizontalGradient(listOf(CyanZephyr, EmeraldBreeze))
                                WeatherNavTab.CAMERAS -> Brush.horizontalGradient(listOf(CyanZephyr, VioletStorm))
                                WeatherNavTab.CITIES -> Brush.horizontalGradient(listOf(EmeraldBreeze, AmberSol))
                                WeatherNavTab.SETTINGS -> Brush.horizontalGradient(listOf(CyanGlow, VioletStorm))
                            }
                        }
                        val glowTint = when (item.tab) {
                            WeatherNavTab.FORECAST -> AmberSol
                            WeatherNavTab.RADAR -> CyanZephyr
                            WeatherNavTab.CAMERAS -> VioletStorm
                            WeatherNavTab.CITIES -> EmeraldBreeze
                            WeatherNavTab.SETTINGS -> CyanGlow
                        }
                        val activeCapsuleBorder = remember(item.tab) {
                            BorderStroke(
                                width = 1.0.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        glowTint.copy(alpha = 0.72f),
                                        Color.White.copy(alpha = 0.34f),
                                        CyanZephyr.copy(alpha = 0.55f)
                                    )
                                )
                            )
                        }
                        val activeCapsuleFill = remember(item.tab) {
                            Brush.verticalGradient(
                                colors = listOf(
                                    glowTint.copy(alpha = 0.24f),
                                    Color.White.copy(alpha = 0.08f)
                                )
                            )
                        }
                        val indicatorWidth by animateDpAsState(
                            targetValue = if (isSelected) 20.dp else 0.dp,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "navTabIndicator_${item.tab.name}"
                        )
                        val selectionScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.12f else 0.94f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "navTabIconScale_${item.tab.name}"
                        )
                        val iconLiftPx by animateFloatAsState(
                            targetValue = if (isSelected) -3.5f else 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "navTabLift_${item.tab.name}"
                        )

                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color.Transparent,
                            border = if (isSelected) activeCapsuleBorder else null,
                            shadowElevation = 0.dp,
                            tonalElevation = 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(24.dp))
                                .then(
                                    if (isSelected) Modifier.background(activeCapsuleFill) else Modifier
                                )
                                .clickable { onSelectTab(item.tab) }
                                .testTag(item.tag)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 7.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier.size(28.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(27.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.radialGradient(
                                                        colors = listOf(
                                                            glowTint.copy(alpha = 0.36f),
                                                            Color.Transparent
                                                        )
                                                    )
                                                )
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isSelected) item.activeIcon else item.inactiveIcon,
                                        contentDescription = item.label,
                                        tint = Color.Unspecified,
                                        modifier = Modifier
                                            .size(23.dp)
                                            .graphicsLayer {
                                                scaleX = selectionScale
                                                scaleY = selectionScale
                                                translationY = iconLiftPx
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
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.label,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    letterSpacing = (-0.2).sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .width(indicatorWidth)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(activeIndicatorBrush)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class NavigationItemData(
    val tab: WeatherNavTab,
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
    val tag: String,
    val multiColorWhenActive: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocationSetupSearchingScreen(
    language: AppLanguage,
    isLocatingGps: Boolean,
    isLocationPermissionGranted: Boolean = false,
    searchQuery: String,
    searchResults: List<SavedCityEntity>,
    isSearching: Boolean,
    suggestedCities: List<SavedCityEntity>,
    canDismiss: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectCity: (SavedCityEntity) -> Unit,
    onRequestGpsLocation: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK
    val isResumed = com.example.ui.components.rememberIsAppResumed()
    val pulseProgress = if (isResumed && isLocatingGps) {
        val infiniteTransition = rememberInfiniteTransition(label = "locationSetupRadar")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulseProgress"
        )
        animated
    } else {
        0.35f
    }

    val revealedSetupKeys = remember { HashSet<Any>() }
    var setupStep by remember { mutableIntStateOf(0) }

    BackHandler(enabled = setupStep == 1) {
        setupStep = 0
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, top = 10.dp)
            .testTag("location_setup_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Shared Top Bar: Back Arrow (on Step 2) + Step Indicator Dots + Optional Close Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (setupStep == 1) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { setupStep = 0 }
                        .testTag("setup_back_arrow_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = WeatherIcons.ArrowBack,
                            contentDescription = if (isGreek) "Πίσω" else "Back",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isGreek) "Εισαγωγή" else "Intro",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            } else {
                Text(
                    text = if (isGreek) "Βήμα 1 από 2" else "Step 1 of 2",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }

            SetupStepProgressPills(
                currentStep = setupStep,
                totalSteps = 2
            )

            if (canDismiss) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onDismiss() }
                        .testTag("setup_close_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = WeatherIcons.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isGreek) "Κλείσιμο" else "Close",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(68.dp))
            }
        }

        AnimatedContent(
            targetState = setupStep,
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInHorizontally(
                        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                        initialOffsetX = { fullWidth -> fullWidth / 3 }
                    ) + fadeIn(animationSpec = tween(260))) togetherWith
                        (slideOutHorizontally(
                            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                            targetOffsetX = { fullWidth -> -fullWidth / 3 }
                        ) + fadeOut(animationSpec = tween(200)))
                } else {
                    (slideInHorizontally(
                        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                        initialOffsetX = { fullWidth -> -fullWidth / 3 }
                    ) + fadeIn(animationSpec = tween(260))) togetherWith
                        (slideOutHorizontally(
                            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                            targetOffsetX = { fullWidth -> fullWidth / 3 }
                        ) + fadeOut(animationSpec = tween(200)))
                }
            },
            label = "setupOnboardingStepTransition",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { currentStep ->
            if (currentStep == 0) {
                // STEP 1: About Zephyr Weather & Meet the Creator — tap the arrow button to go next
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 28.dp)
                        .testTag("setup_step_about_page"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SetupAboutAndCreatorCard(
                        language = language,
                        appVersionLabel = WeatherViewModel.CURRENT_APP_VERSION_TAG,
                        modifier = Modifier.zephyrSmoothReveal(
                            revealKey = "setup_about_creator_card",
                            revealedKeys = revealedSetupKeys,
                            delayMillis = 0,
                            slideDistanceDp = 14.dp
                        )
                    )

                    SetupContinueArrowButton(
                        language = language,
                        onContinue = { setupStep = 1 },
                        modifier = Modifier.zephyrSmoothReveal(
                            revealKey = "setup_next_arrow_cta",
                            revealedKeys = revealedSetupKeys,
                            delayMillis = 90,
                            slideDistanceDp = 14.dp
                        )
                    )
                }
            } else {
                // STEP 2: GPS Location Detection, Search, and Popular Destinations
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 28.dp)
                        .testTag("setup_step_location_page"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
        // 1. Atmospheric Hero Onboarding Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .zephyrSmoothReveal(
                    revealKey = "setup_hero_card",
                    revealedKeys = revealedSetupKeys,
                    delayMillis = 0,
                    slideDistanceDp = 12.dp
                ),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF0C1829).copy(alpha = 0.66f)
            ),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Image(
                    painter = painterResource(id = R.drawable.img_sky_clear_day),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.22f,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(28.dp))
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.06f),
                                    Color(0xFF0E294B).copy(alpha = 0.34f),
                                    Color(0xFF081426).copy(alpha = 0.62f)
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Animated Radar / Weather Beacon
                    Box(
                        modifier = Modifier.size(92.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val maxR = size.minDimension / 2f
                            val r1 = maxR * (0.38f + 0.62f * pulseProgress)
                            val r2 = maxR * (0.38f + 0.62f * ((pulseProgress + 0.5f) % 1f))
                            drawCircle(
                                color = CyanZephyr.copy(alpha = (1f - pulseProgress) * 0.35f),
                                radius = r1
                            )
                            drawCircle(
                                color = EmeraldBreeze.copy(alpha = (1f - ((pulseProgress + 0.5f) % 1f)) * 0.30f),
                                radius = r2
                            )
                            drawCircle(
                                color = Color(0xFF102A49),
                                radius = maxR * 0.46f
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF14355B),
                            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier.size(50.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isLocatingGps) WeatherIcons.MyLocation else WeatherIcons.PartlySunny,
                                    contentDescription = null,
                                    tint = if (isLocatingGps) CyanGlow else Color.Unspecified,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isLocationPermissionGranted) {
                            EmeraldBreeze.copy(alpha = 0.16f)
                        } else {
                            AmberSol.copy(alpha = 0.16f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isLocationPermissionGranted) {
                                EmeraldBreeze.copy(alpha = 0.45f)
                            } else {
                                AmberSol.copy(alpha = 0.45f)
                            }
                        )
                    ) {
                        Text(
                            text = if (isGreek) {
                                if (isLocationPermissionGranted) {
                                    "ΑΔΕΙΑ ΤΟΠΟΘΕΣΙΑΣ GPS: ΕΝΕΡΓΗ"
                                } else {
                                    "ΑΠΑΙΤΕΙΤΑΙ ΑΔΕΙΑ ΤΟΠΟΘΕΣΙΑΣ GPS"
                                }
                            } else {
                                if (isLocationPermissionGranted) {
                                    "GPS LOCATION PERMISSION: GRANTED"
                                } else {
                                    "GPS LOCATION PERMISSION REQUIRED"
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isLocationPermissionGranted) EmeraldBreeze else AmberSol,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Text(
                        text = if (isGreek) {
                            if (isLocatingGps) "Εντοπισμός Τοποθεσίας…" else "Πού θέλετε να δείτε τον καιρό;"
                        } else {
                            if (isLocatingGps) "Finding Your Location…" else "Where Should We Check First?"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )

                    Text(
                        text = if (isGreek) {
                            if (isLocatingGps) {
                                "Λήψη σήματος GPS και υψομέτρου… Μπορείτε επίσης να αναζητήσετε πόλη παρακάτω."
                            } else {
                                "Εντοπίστε αυτόματα το σημείο σας με GPS για άμεσο τοπικό καιρό ή αναζητήστε οποιαδήποτε πόλη ή χωριό στον κόσμο."
                            }
                        } else {
                            if (isLocatingGps) {
                                "Locking onto your GPS signal and local elevation… You can also search for a city below."
                            } else {
                                "Pinpoint your exact spot with GPS for instant local weather, or search any city, town, or village worldwide."
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.80f)
                    )

                    // Primary Auto-Detect GPS Action Button inside the Hero Card
                    Button(
                        onClick = onRequestGpsLocation,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldBreeze.copy(alpha = 0.25f)
                        ),
                        border = BorderStroke(1.3.dp, EmeraldBreeze),
                        shape = RoundedCornerShape(22.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 13.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_detect_gps_button")
                    ) {
                        if (isLocatingGps) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = EmeraldBreeze
                            )
                        } else {
                            Icon(
                                imageVector = WeatherIcons.MyLocation,
                                contentDescription = null,
                                tint = EmeraldBreeze,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = if (isGreek) {
                                    if (isLocatingGps) "Εντοπισμός GPS…" else "Χρήση Τρέχουσας Τοποθεσίας"
                                } else {
                                    if (isLocatingGps) "Locating via GPS…" else "Use My Current Location"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = if (isGreek) {
                                    "Άμεση τοπική πρόγνωση, υψόμετρο & κοντινές κάμερες"
                                } else {
                                    "Instant local forecast, elevation & nearby cameras"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBreeze
                            )
                        }
                    }
                }
            }
        }

        // 2. Search Any City, Town, or Village Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .zephyrSmoothReveal(
                    revealKey = "setup_search_card",
                    revealedKeys = revealedSetupKeys,
                    delayMillis = 120,
                    slideDistanceDp = 16.dp
                ),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF10243E).copy(alpha = 0.48f)
            ),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = WeatherIcons.Search,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isGreek) {
                            "Αναζήτηση Πόλης ή Χωριού"
                        } else {
                            "Search Any City, Town, or Village"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = if (isGreek) {
                                "Πληκτρολογήστε πόλη ή χωριό (π.χ. Κάτω Παλαιοκαρυά)..."
                            } else {
                                "Type any city, town, or village (e.g. Kato Palaiokarya)..."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = WeatherIcons.Search,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = CyanZephyr
                            )
                        } else if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = WeatherIcons.Clear,
                                    contentDescription = "Clear",
                                    tint = Color.White.copy(alpha = 0.75f)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color(0xFF0A182B).copy(alpha = 0.52f),
                        unfocusedContainerColor = Color(0xFF0A182B).copy(alpha = 0.42f),
                        focusedBorderColor = CyanZephyr,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
                        cursorColor = CyanZephyr
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_location_search_input")
                )

                // Live Search Results inside the Search Card
                if (searchResults.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_search_results_card"),
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF0A182B).copy(alpha = 0.56f),
                        border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            searchResults.forEachIndexed { idx, city ->
                                if (idx > 0) {
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectCity(city) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("setup_search_result_${city.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = CyanZephyr.copy(alpha = 0.16f),
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = WeatherIcons.LocationOn,
                                                    contentDescription = null,
                                                    tint = CyanGlow,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = city.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                            val elevLabel = if (city.elevationMeters > 0.0) {
                                                if (isGreek) " • Υψόμετρο ${city.elevationMeters.toInt()} m" else " • Elev ${city.elevationMeters.toInt()} m"
                                            } else ""
                                            Text(
                                                text = "${city.regionName}, ${city.countryName}$elevLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.72f)
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = WeatherIcons.AddCircle,
                                        contentDescription = "Select location",
                                        tint = EmeraldBreeze,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Popular Locations (Rich Interactive Cards with Weather Icons & Elevation)
        if (suggestedCities.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .zephyrSmoothReveal(
                        revealKey = "setup_popular_card",
                        revealedKeys = revealedSetupKeys,
                        delayMillis = 170,
                        slideDistanceDp = 16.dp
                    ),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF0E2138).copy(alpha = 0.46f)
                ),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isGreek) {
                                "Δημοφιλείς Προορισμοί (Άμεση Επιλογή)"
                            } else {
                                "Popular Destinations (Quick Select)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = CyanGlow,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (isGreek) "Πατήστε για επιλογή" else "Tap to open",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.58f)
                        )
                    }

                    suggestedCities.forEach { city ->
                        val spec = WmoWeatherMapper.resolve(city.cachedWeatherCode, city.cachedIsDay)
                        val elevBadge = if (city.elevationMeters > 0.0) {
                            if (isGreek) " • Υψόμετρο ${city.elevationMeters.toInt()} m" else " • Elev ${city.elevationMeters.toInt()} m"
                        } else ""

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF132B49).copy(alpha = 0.46f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onSelectCity(city) }
                                .testTag("setup_quick_city_${city.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFF0B1A2E),
                                        border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.35f)),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = spec.icon,
                                                contentDescription = null,
                                                tint = Color.Unspecified,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = city.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "${city.regionName}, ${city.countryName}$elevBadge",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.72f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = CyanZephyr.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            text = if (isGreek) "Επιλογή" else "Select",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = CyanGlow,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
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
    }
}
