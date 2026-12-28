package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.AppLanguage
import com.example.model.AppThemeSetting
import com.example.model.AutoRefreshInterval
import com.example.model.WeatherProvider
import com.example.model.WeatherUnits
import com.example.model.WordColorPalette
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CoralWarmth
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.WeatherIcons
import com.example.ui.theme.ZephyrGlassCard
import com.example.ui.theme.ZephyrIconBadge
import com.example.ui.theme.zephyrSmoothReveal

@Composable
fun SettingsTabScreen(
    bundle: com.example.model.CityWeatherBundle? = null,
    selectedProvider: WeatherProvider,
    selectedTheme: AppThemeSetting,
    selectedWordPalette: WordColorPalette,
    refreshInterval: AutoRefreshInterval,
    batterySaverSyncEnabled: Boolean,
    units: WeatherUnits,
    language: AppLanguage = AppLanguage.ENGLISH,
    emyAlertsEnabled: Boolean,
    rainAlertsEnabled: Boolean,
    isLocationPermissionGranted: Boolean = false,
    isNotificationPermissionGranted: Boolean = false,
    onNotificationPermissionDenied: () -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onSelectProvider: (WeatherProvider) -> Unit,
    onSelectTheme: (AppThemeSetting) -> Unit,
    onSelectWordPalette: (WordColorPalette) -> Unit,
    onSelectRefreshInterval: (AutoRefreshInterval) -> Unit,
    onToggleBatterySaverSync: () -> Unit,
    onToggleTemperatureUnit: () -> Unit,
    onToggleWindUnit: () -> Unit,
    onTogglePressureUnit: () -> Unit,
    onToggleClockFormat: () -> Unit = {},
    onToggleEmyAlerts: () -> Unit,
    onToggleRainAlerts: () -> Unit,
    onRequestGpsLocation: () -> Unit,
    onOpenLocationSetup: () -> Unit = {},
    onTriggerTestAlert: () -> Unit = {},
    isCheckingUpdates: Boolean = false,
    appVersionLabel: String = "v1.5.3.1 (Build 37)",
    lastUpdateCheckStatus: String? = null,
    githubRepoSlug: String = "JimKapsalis/Zephyr-Weather",
    latestReleaseTag: String = "v1.5.3.1",
    latestReleaseNotes: String? = null,
    isNewGitHubReleaseAvailable: Boolean = false,
    totalApkDownloads: Int = 0,
    backgroundUpdateCheckEnabled: Boolean = true,
    lastBackgroundUpdateCheckEpochMs: Long = 0L,
    onToggleBackgroundUpdateCheck: (Boolean) -> Unit = {},
    onOpenWhatsNewDialog: () -> Unit = {},
    onUpdateGitHubRepoSlug: (String) -> Unit = {},
    onOpenGitHubReleaseDownload: (directApk: Boolean) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onSendFeedbackEmail: (category: String, rating: Int, message: String) -> Unit = { _, _, _ -> },
    onJoinDiscord: () -> Unit = {},
    scrollToFeedbackPending: Boolean = false,
    onFeedbackScrollHandled: () -> Unit = {},
    onScrollingChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isGreek = language == AppLanguage.GREEK
    val listState = rememberLazyListState()
    val latestOnScrollingChanged by rememberUpdatedState(onScrollingChanged)
    val revealedSettingsKeys = remember { HashSet<Any>() }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                latestOnScrollingChanged(scrolling)
            }
    }
    LaunchedEffect(scrollToFeedbackPending) {
        if (scrollToFeedbackPending) {
            // Preceding items: intro, discord, language, gps, units, providers_header, providers[], refresh, alerts
            val feedbackItemIndex = 8 + WeatherProvider.entries.size
            listState.animateScrollToItem(feedbackItemIndex)
            onFeedbackScrollHandled()
        }
    }
    DisposableEffect(Unit) {
        onDispose { latestOnScrollingChanged(false) }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var hasNotificationPermission by remember(isNotificationPermissionGranted) {
        mutableStateOf(com.example.util.SevereWeatherNotifier.canPostNotifications(context))
    }
    var pendingAlertToggleAfterPermission by remember { mutableStateOf<String?>(null) }

    val openSystemNotificationSettings: () -> Unit = remember(context) {
        {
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

    DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = com.example.util.SevereWeatherNotifier.canPostNotifications(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val canPostNow = granted && com.example.util.SevereWeatherNotifier.canPostNotifications(context)
        hasNotificationPermission = canPostNow
        val pending = pendingAlertToggleAfterPermission
        pendingAlertToggleAfterPermission = null
        if (canPostNow) {
            when (pending) {
                "emy" -> if (!emyAlertsEnabled) onToggleEmyAlerts()
                "rain" -> if (!rainAlertsEnabled) onToggleRainAlerts()
            }
        } else {
            onNotificationPermissionDenied()
            openSystemNotificationSettings()
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_tab_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Intro Summary Text
        item(key = "settings_intro", contentType = "intro") {
            Text(
                text = if (isGreek) {
                    "Ενημερώσεις εφαρμογής, γλώσσα (EN / ΕΛ), μονάδες θερμοκρασίας (°C / °F) και μοντέλα πρόγνωσης."
                } else {
                    "App updates, language (EN / GR), temperature units (°C / °F), and forecast models."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.78f),
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .zephyrSmoothReveal(
                        revealKey = "settings_intro",
                        revealedKeys = revealedSettingsKeys,
                        delayMillis = 0,
                        slideDistanceDp = 10.dp
                    )
            )
        }

        // Top Section: Official Discord Community Server
        item(key = "settings_discord_community", contentType = "discord_community") {
            val discordBlurple = Color(0xFF5865F2)
            val discordBlurpleGlow = Color(0xFF8EA1E1)
            Column(
                modifier = Modifier.zephyrSmoothReveal(
                    revealKey = "settings_discord_community",
                    revealedKeys = revealedSettingsKeys,
                    delayMillis = 20
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingSectionHeader(
                    icon = WeatherIcons.Discord,
                    title = if (isGreek) "Κοινότητα Discord" else "Discord Community",
                    subtitle = if (isGreek) {
                        "Μπείτε στον server μας για σχόλια, ιδέες & υποστήριξη"
                    } else {
                        "Join our server for feedback, bug reports & community updates"
                    }
                )

                ZephyrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_discord_card"),
                    cornerRadius = 26.dp,
                    accentColor = discordBlurple,
                    elevated = true,
                    borderWidth = 1.4.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = discordBlurple.copy(alpha = 0.28f),
                                border = BorderStroke(1.dp, discordBlurpleGlow.copy(alpha = 0.65f)),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = WeatherIcons.Discord,
                                        contentDescription = "Discord",
                                        tint = Color.White,
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isGreek) "Επίσημος Discord Server" else "Official Zephyr Discord",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "discord.gg/KHAWxW5aq",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = discordBlurpleGlow
                                )
                            }
                        }

                        Text(
                            text = if (isGreek) {
                                "Στείλτε σχόλια απευθείας, αναφέρετε σφάλματα, προτείνετε νέες λειτουργίες και δείτε πρώτοι τις νέες εκδόσεις."
                            } else {
                                "Send feedback directly, report bugs, suggest features, and get notified first when new builds drop."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.84f)
                        )

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = discordBlurple,
                            border = BorderStroke(1.dp, discordBlurpleGlow.copy(alpha = 0.70f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onJoinDiscord() }
                                .testTag("settings_join_discord_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = WeatherIcons.Discord,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isGreek) "Είσοδος στο Discord" else "Join Discord Server",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = WeatherIcons.OpenInNew,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.90f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 1: App Language / Γλώσσα
        item(key = "settings_language", contentType = "language") {
            Column(
                modifier = Modifier.zephyrSmoothReveal(
                    revealKey = "settings_language",
                    revealedKeys = revealedSettingsKeys,
                    delayMillis = 40
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingSectionHeader(
                    icon = WeatherIcons.Public,
                    title = if (isGreek) "Γλώσσα Εφαρμογής / Language" else "App Language / Γλώσσα",
                    subtitle = if (isGreek) "Εναλλαγή μεταξύ Αγγλικών και Ελληνικών (Greek)" else "Switch between English and Greek (Ελληνικά)"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppLanguage.entries.forEach { langOption ->
                        val isSelected = langOption == language
                        val cardTitle = when (langOption) {
                            AppLanguage.ENGLISH -> "English"
                            AppLanguage.GREEK -> "Ελληνικά (Greek)"
                        }
                        ZephyrGlassCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { onSelectLanguage(langOption) }
                                .testTag("language_option_${langOption.code}"),
                            cornerRadius = 24.dp,
                            accentColor = if (isSelected) CyanZephyr else null,
                            elevated = isSelected,
                            borderWidth = if (isSelected) 1.4.dp else 1.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cardTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) CyanGlow else Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = langOption.shortBadge,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) CyanZephyr else Color.White.copy(alpha = 0.08f),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    if (isSelected) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = WeatherIcons.Check,
                                                contentDescription = null,
                                                tint = Color(0xFF071526),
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

        // Section 2: Automatic GPS Location
        item(key = "settings_gps", contentType = "gps") {
            Column(
                modifier = Modifier.zephyrSmoothReveal(
                    revealKey = "settings_gps",
                    revealedKeys = revealedSettingsKeys,
                    delayMillis = 80
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingSectionHeader(
                    icon = WeatherIcons.MyLocation,
                    title = if (isGreek) "Αυτόματη Τοποθεσία GPS" else "Automatic GPS Location",
                    subtitle = if (isGreek) "Αυτόματος εντοπισμός της τρέχουσας πόλης & μετεωρολογικού σταθμού" else "Detect your current city & weather station automatically"
                )

                ZephyrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gps_location_settings_card"),
                    cornerRadius = 26.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isGreek) "Ζωντανός Σταθμός Καιρού GPS" else "Live GPS Weather Station",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isGreek) {
                                        "Αυτόματος εντοπισμός τοποθεσίας ή άνοιγμα της οθόνης αναζήτησης"
                                    } else {
                                        "Auto-detect your current location or open the Location Setup search screen"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isLocationPermissionGranted) {
                                        if (isGreek) "Άδεια Τοποθεσίας GPS: Ενεργή" else "GPS Location Permission: Granted"
                                    } else {
                                        if (isGreek) "Άδεια Τοποθεσίας GPS: Δεν δόθηκε (Πατήστε GPS)" else "GPS Location Permission: Not Granted (Tap GPS)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLocationPermissionGranted) EmeraldBreeze else AmberSol
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = EmeraldBreeze.copy(alpha = 0.22f),
                                border = BorderStroke(1.2.dp, EmeraldBreeze),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onRequestGpsLocation() }
                                    .testTag("settings_gps_locate_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = WeatherIcons.MyLocation,
                                        contentDescription = null,
                                        tint = EmeraldBreeze,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "GPS",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = CyanZephyr.copy(alpha = 0.20f),
                            border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.50f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onOpenLocationSetup() }
                                .testTag("settings_open_location_setup_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = WeatherIcons.Search,
                                    contentDescription = null,
                                    tint = CyanGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (isGreek) {
                                        "Άνοιγμα Οθόνης Αναζήτησης & Τοποθεσίας"
                                    } else {
                                        "Open Location Setup & Search Screen"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 3: Measurement Units (°C / °F)
        item(key = "settings_units", contentType = "units") {
            Column(
                modifier = Modifier.zephyrSmoothReveal(
                    revealKey = "settings_units",
                    revealedKeys = revealedSettingsKeys,
                    delayMillis = 120
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingSectionHeader(
                    icon = WeatherIcons.Speed,
                    title = if (isGreek) "Μονάδες Μέτρησης (°C / °F)" else "Measurement Units (°C / °F)",
                    subtitle = if (isGreek) "Εναλλαγή μεταξύ Κελσίου (°C) και Fahrenheit (°F), με μόνιμη αποθήκευση" else "Toggle between Celsius (°C) and Fahrenheit (°F), saved persistently"
                )

                ZephyrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("units_settings_card"),
                    cornerRadius = 26.dp
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleTemperatureUnit() }
                                .testTag("toggle_temp_unit"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isGreek) "Κλίμακα Θερμοκρασίας" else "Temperature Scale",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (units.useFahrenheit) {
                                        if (isGreek) "Ενεργό: Fahrenheit (°F)" else "Active: Fahrenheit (°F)"
                                    } else {
                                        if (isGreek) "Ενεργό: Κελσίου (°C)" else "Active: Celsius (°C)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyanGlow
                                )
                            }
                            Switch(
                                checked = !units.useFahrenheit,
                                onCheckedChange = { onToggleTemperatureUnit() },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = CyanZephyr,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = Color(0xFF0A192F)
                                ),
                                modifier = Modifier.testTag("celsius_fahrenheit_switch")
                            )
                        }

                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.10f),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                        UnitToggleRow(
                            title = if (isGreek) "Μονάδα Ταχύτητας Ανέμου" else "Wind Speed Unit",
                            currentValue = if (units.useMph) "mph" else "km/h",
                            onToggle = onToggleWindUnit,
                            testTag = "toggle_wind_unit"
                        )
                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.10f),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                        UnitToggleRow(
                            title = if (isGreek) "Ατμοσφαιρική Πίεση" else "Atmospheric Pressure",
                            currentValue = if (units.useInHg) "inHg" else "hPa",
                            onToggle = onTogglePressureUnit,
                            testTag = "toggle_pressure_unit"
                        )
                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.10f),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                        UnitToggleRow(
                            title = if (isGreek) "Μορφή Ρολογιού" else "Clock Format",
                            currentValue = if (units.use24HourClock) "24h" else "12h",
                            onToggle = onToggleClockFormat,
                            testTag = "toggle_clock_format"
                        )
                    }
                }
            }
        }

        // Section 4: Weather Forecast Models (lazily composed per provider for smooth scrolling)
        item(key = "settings_providers_header", contentType = "section_header") {
            SettingSectionHeader(
                icon = WeatherIcons.CompassCalibration,
                title = if (isGreek) "Μετεωρολογικά Μοντέλα Πρόγνωσης" else "Weather Forecast Models",
                subtitle = if (isGreek) "Επιλέξτε από τα 5 κορυφαία παγκόσμια & ευρωπαϊκά μετεωρολογικά μοντέλα" else "Choose from the top 5 global & European meteorological models"
            )
        }

        items(
            items = WeatherProvider.entries,
            key = { provider -> "settings_provider_${provider.id}" },
            contentType = { "provider_card" }
        ) { provider ->
            val isSelected = provider == selectedProvider
            ZephyrGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .zephyrSmoothReveal(
                        revealKey = "settings_provider_${provider.id}",
                        revealedKeys = revealedSettingsKeys,
                        delayMillis = 20,
                        slideDistanceDp = 12.dp
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { onSelectProvider(provider) }
                    .testTag("provider_card_${provider.id}"),
                cornerRadius = 24.dp,
                accentColor = if (isSelected) CyanZephyr else null,
                elevated = isSelected,
                borderWidth = if (isSelected) 1.4.dp else 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = provider.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) CyanGlow else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) CyanZephyr.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f)
                            ) {
                                Text(
                                    text = provider.resolutionBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) CyanGlow else Color.White.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = provider.localizedSubtitle(language),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Surface(
                        shape = CircleShape,
                        color = if (isSelected) CyanZephyr else Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.size(28.dp)
                    ) {
                        if (isSelected) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = WeatherIcons.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF071526),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 5: Auto-Refresh & Battery Optimization
        item(key = "settings_refresh", contentType = "refresh") {
            Column(
                modifier = Modifier.zephyrSmoothReveal(
                    revealKey = "settings_refresh",
                    revealedKeys = revealedSettingsKeys,
                    delayMillis = 20
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingSectionHeader(
                    icon = WeatherIcons.Refresh,
                    title = if (isGreek) "Αυτόματη Ανανέωση & Βελτιστοποίηση Μπαταρίας" else "Auto-Refresh & Battery Optimization",
                    subtitle = if (isGreek) "Αυτόματη ανανέωση πρόγνωσης στο παρασκήνιο χωρίς κατανάλωση μπαταρίας" else "Automatic background forecast refresh without draining battery"
                )

                ZephyrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("battery_saver_sync_card"),
                    cornerRadius = 26.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AutoRefreshInterval.entries.forEach { interval ->
                                val isSelected = interval == refreshInterval
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) EmeraldBreeze.copy(alpha = 0.24f) else Color(0xFF0A192F).copy(alpha = 0.55f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) EmeraldBreeze else Color.White.copy(alpha = 0.18f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectRefreshInterval(interval) }
                                        .testTag("refresh_interval_card_${interval.id}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                    ) {
                                        Text(
                                            text = interval.badge,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.78f),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isGreek) "Συγχρονισμός Μηδενικής Κατανάλωσης" else "Zero-Drain Background Sync",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (isGreek) {
                                        "Παύση χρονιστών όταν η οθόνη είναι κλειστή."
                                    } else {
                                        "Pauses rapid timers when screen is off to save battery."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                            Switch(
                                checked = batterySaverSyncEnabled,
                                onCheckedChange = { onToggleBatterySaverSync() },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = EmeraldBreeze,
                                    uncheckedThumbColor = Color.White.copy(alpha = 0.80f),
                                    uncheckedTrackColor = Color(0xFF0A192F)
                                ),
                                modifier = Modifier.testTag("battery_saver_sync_switch")
                            )
                        }
                    }
                }
            }
        }

        // Section 6: Meteorological Alerts (EMY & Rain)
        item(key = "settings_alerts", contentType = "alerts") {
            Column(
                modifier = Modifier.zephyrSmoothReveal(
                    revealKey = "settings_alerts",
                    revealedKeys = revealedSettingsKeys,
                    delayMillis = 20
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingSectionHeader(
                    icon = WeatherIcons.NotificationsActive,
                    title = if (isGreek) "Ειδοποιήσεις ΕΜΥ & Βροχής" else "EMY & Rain Alerts",
                    subtitle = if (isGreek) "Ειδοποιήσεις έκτακτων φαινομένων ΕΜΥ και έναρξης βροχής" else "Hellenic National Meteorological Service warnings & rain onset alerts"
                )

                ZephyrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alerts_settings_card"),
                    cornerRadius = 26.dp
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isGreek) "Έκτακτα Δελτία ΕΜΥ" else "EMY Severe Weather Warnings",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (isGreek) {
                                        "Ειδοποιήσεις της Εθνικής Μετεωρολογικής Υπηρεσίας."
                                    } else {
                                        "Hellenic National Meteorological Service emergency bulletins."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                            Switch(
                                checked = emyAlertsEnabled && hasNotificationPermission,
                                onCheckedChange = { wantEnabled ->
                                    if (wantEnabled && !hasNotificationPermission) {
                                        val hasRuntimePerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                                        if (!hasRuntimePerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            pendingAlertToggleAfterPermission = "emy"
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            openSystemNotificationSettings()
                                        }
                                    } else {
                                        onToggleEmyAlerts()
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = CoralWarmth,
                                    uncheckedThumbColor = Color.White.copy(alpha = 0.80f),
                                    uncheckedTrackColor = Color(0xFF0A192F)
                                ),
                                modifier = Modifier.testTag("emy_alerts_switch")
                            )
                        }

                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.10f),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isGreek) "Ειδοποίηση Έναρξης Βροχής" else "Rain Onset & Storm Alerts",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (isGreek) {
                                        "Άμεση ειδοποίηση πριν την ανίχνευση βροχής στο ραντάρ."
                                    } else {
                                        "Instant notification before precipitation is detected on radar."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (hasNotificationPermission) {
                                        if (isGreek) "Άδεια Ειδοποιήσεων: Ενεργή" else "Notification Permission: Granted"
                                    } else {
                                        if (isGreek) "Άδεια Ειδοποιήσεων: Δεν δόθηκε" else "Notification Permission: Not Granted"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasNotificationPermission) EmeraldBreeze else AmberSol
                                )
                                val promotedSupported = remember(hasNotificationPermission) {
                                    com.example.util.SevereWeatherNotifier.isAndroid16Plus()
                                }
                                val promotedAllowed = remember(hasNotificationPermission) {
                                    com.example.util.SevereWeatherNotifier.canPostPromotedNotifications(context)
                                }
                                if (promotedSupported) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (promotedAllowed) {
                                            if (isGreek) "Android 16–18 Live Updates: Έτοιμο" else "Android 16–18 Live Updates: Ready"
                                        } else {
                                            if (isGreek) "Android 16–18 Live Updates: Τυπικές ειδοποιήσεις" else "Android 16–18 Live Updates: Standard alerts"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (promotedAllowed) CyanGlow else Color.White.copy(alpha = 0.65f)
                                    )
                                }
                            }
                            Switch(
                                checked = rainAlertsEnabled && hasNotificationPermission,
                                onCheckedChange = { wantEnabled ->
                                    if (wantEnabled && !hasNotificationPermission) {
                                        val hasRuntimePerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                                        if (!hasRuntimePerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            pendingAlertToggleAfterPermission = "rain"
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            openSystemNotificationSettings()
                                        }
                                    } else {
                                        onToggleRainAlerts()
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = CyanZephyr,
                                    uncheckedThumbColor = Color.White.copy(alpha = 0.80f),
                                    uncheckedTrackColor = Color(0xFF0A192F)
                                ),
                                modifier = Modifier.testTag("rain_alerts_switch")
                            )
                        }

                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.10f),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (hasNotificationPermission) CyanZephyr.copy(alpha = 0.22f) else AmberSol.copy(alpha = 0.22f),
                                border = BorderStroke(
                                    1.dp,
                                    if (hasNotificationPermission) CyanGlow.copy(alpha = 0.58f) else AmberSol.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        if (hasNotificationPermission) {
                                            onTriggerTestAlert()
                                        } else {
                                            val hasRuntimePerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                                            if (!hasRuntimePerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                pendingAlertToggleAfterPermission = null
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                openSystemNotificationSettings()
                                            }
                                        }
                                    }
                                    .testTag("settings_test_notification_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = WeatherIcons.NotificationsActive,
                                        contentDescription = null,
                                        tint = if (hasNotificationPermission) CyanGlow else AmberSol,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (hasNotificationPermission) {
                                            if (isGreek) "Δοκιμή Ειδοποίησης" else "Send Test Notification"
                                        } else {
                                            if (isGreek) "Ενεργοποίηση Ειδοποιήσεων" else "Enable Notifications"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { openSystemNotificationSettings() }
                                    .testTag("settings_open_notification_settings_button")
                            ) {
                                Text(
                                    text = if (isGreek) "Ρυθμίσεις" else "System",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.88f),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 7: App Feedback & Support (matching Screenshot 3)
        item(key = "settings_feedback", contentType = "feedback") {
            var selectedCategory by remember { mutableStateOf("General") }
            var rating by remember { mutableIntStateOf(5) }
            var feedbackMessage by remember { mutableStateOf("") }
            var feedbackSentConfirmation by remember { mutableStateOf(false) }

            val categories = remember(isGreek) {
                listOf(
                    "General" to (if (isGreek) "Γενικά" else "General"),
                    "Bug Report" to (if (isGreek) "Σφάλμα" else "Bug Report"),
                    "Weather Accuracy" to (if (isGreek) "Ακρίβεια..." else "Weather ..."),
                    "Feature Request" to (if (isGreek) "Πρόταση..." else "Feature ...")
                )
            }

            Column(
                modifier = Modifier.zephyrSmoothReveal(
                    revealKey = "settings_feedback",
                    revealedKeys = revealedSettingsKeys,
                    delayMillis = 20
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingSectionHeader(
                    icon = WeatherIcons.Send,
                    title = if (isGreek) "Σχόλια & Υποστήριξη Εφαρμογής" else "App Feedback & Support",
                    subtitle = if (isGreek) "Στείλτε τα σχόλια, αναφορές σφαλμάτων ή ιδέες σας απευθείας στο email μας" else "Send your feedback, bug reports, or ideas directly to our email"
                )

                ZephyrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feedback_settings_card"),
                    cornerRadius = 26.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isGreek) "Σχόλια &\nΥποστήριξη" else "In-App Feedback &\nSupport",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isGreek) {
                                        "Αποστολή απευθείας στο ${com.example.ui.WeatherViewModel.FEEDBACK_RECIPIENT_EMAIL}"
                                    } else {
                                        "Sent directly to ${com.example.ui.WeatherViewModel.FEEDBACK_RECIPIENT_EMAIL}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyanGlow
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                (1..5).forEach { star ->
                                    Surface(
                                        shape = CircleShape,
                                        color = if (star <= rating) AmberSol.copy(alpha = 0.22f) else Color(0xFF0A192F).copy(alpha = 0.70f),
                                        border = BorderStroke(1.2.dp, if (star <= rating) AmberSol else Color.White.copy(alpha = 0.16f)),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .clickable { rating = star }
                                            .testTag("feedback_star_$star")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "★",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (star <= rating) AmberSol else Color.White.copy(alpha = 0.45f)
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
                            categories.forEach { (id, label) ->
                                val isSelected = selectedCategory == id
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isSelected) CyanZephyr.copy(alpha = 0.28f) else Color(0xFF0A192F).copy(alpha = 0.55f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) CyanZephyr else Color.White.copy(alpha = 0.18f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(50))
                                        .clickable { selectedCategory = id }
                                        .testTag("feedback_category_${id.lowercase().replace(' ', '_')}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = feedbackMessage,
                            onValueChange = {
                                feedbackMessage = it
                                feedbackSentConfirmation = false
                            },
                            placeholder = {
                                Text(
                                    text = if (isGreek) {
                                        "Γράψτε τα σχόλιά σας, αναφορά σφάλματος ή προτάσεις για την εφαρμογή..."
                                    } else {
                                        "Write your feedback, bug report, or suggestions for the app..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.62f)
                                )
                            },
                            minLines = 3,
                            maxLines = 5,
                            shape = RoundedCornerShape(20.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedContainerColor = Color(0xFF0A192F).copy(alpha = 0.72f),
                                unfocusedContainerColor = Color(0xFF0A192F).copy(alpha = 0.58f),
                                focusedBorderColor = CyanZephyr,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.20f),
                                cursorColor = CyanZephyr
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_feedback_input")
                        )

                        if (feedbackSentConfirmation) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = EmeraldBreeze.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, EmeraldBreeze),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("feedback_sent_confirmation")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = WeatherIcons.Check,
                                        contentDescription = null,
                                        tint = EmeraldBreeze,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isGreek) {
                                            "Έτοιμο για αποστολή στο ${com.example.ui.WeatherViewModel.FEEDBACK_RECIPIENT_EMAIL}"
                                        } else {
                                            "Ready to send to ${com.example.ui.WeatherViewModel.FEEDBACK_RECIPIENT_EMAIL}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CyanZephyr.copy(alpha = 0.26f),
                            border = BorderStroke(1.2.dp, CyanZephyr),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    onSendFeedbackEmail(selectedCategory, rating, feedbackMessage)
                                    feedbackSentConfirmation = true
                                    feedbackMessage = ""
                                }
                                .testTag("settings_send_feedback_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 13.dp, horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = WeatherIcons.Send,
                                    contentDescription = null,
                                    tint = CyanGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isGreek) "Αποστολή μέσω Email" else "Send Feedback via Email",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 8: GitHub Releases App Updater (v1.5.3.1 Build 37)
        item(key = "settings_github_updater", contentType = "github_updater") {
            var repoInput by remember(githubRepoSlug) { mutableStateOf(githubRepoSlug) }
            val defaultChangelog = remember(isGreek) {
                if (isGreek) {
                    "## Zephyr Weather v1.5.3.1 (Build 37)\n• Ραντάρ: Προσθήκη διαδραστικής πιθανότητας βροχής για τις επόμενες 12 ώρες με μπάρες ανά ώρα.\n• Σταθερότητα & Crashes: Διόρθωση crashes σε μπάρες θερμοκρασίας/τηλεμετρίας, αρνητικές μοίρες ανέμου, αποστάσεις καμερών και αποδέσμευση bitmaps δορυφορικού χάρτη.\n• Πόλεις, Cache & Ζώνες Ώρας: Αποφυγή σύγκρουσης ομώνυμων πόλεων, συγχρονισμένες εγγραφές cache, σωστή ευθυγράμμιση ώρας/ήλιου σε widgets και επιδιόρθωση τάσης πίεσης 3ώρου.\n• Ώρα, Μονάδες & Ελληνικά: Πλήρης υποστήριξη 12ωρου ρολογιού & μονάδων inHg/in, ζωντανό ρολόι στο παρατηρητήριο, σωστή επιλογή νεότερου APK από GitHub και πλήρης ελληνική απόδοση."
                } else {
                    "## Zephyr Weather v1.5.3.1 (Build 37)\n• Radar Next 12h Rain Chance: Added an interactive 12-hour chance-of-rain breakdown with hourly bars and 12h peak/total summary right inside the Radar tab.\n• Stability & Crash Fixes: Fixed bounds crashes in 10-day range & telemetry bars, negative wind degree indexing, antipodal haversine NaN, and satellite tile bitmap recycling.\n• Cities, Cache & Sync: Fixed homonym city ID/deletion collisions, synchronized disk cache writes, wall-clock alignment for cached bundles & widgets, 3h pressure trend offsets, and model-switch job races.\n• Clock, Units, Localization & Updater: Fixed 12-hour clock formatting, inHg/inch units, live observatory clock ticking, widget unit/language sync, Greek alert/card labels, touch targets, and newest GitHub APK asset selection."
                }
            }

            Column(
                modifier = Modifier.zephyrSmoothReveal(
                    revealKey = "settings_github_updater",
                    revealedKeys = revealedSettingsKeys,
                    delayMillis = 20
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingSectionHeader(
                    icon = WeatherIcons.Refresh,
                    title = if (isGreek) "Ενημέρωση Εφαρμογής GitHub Releases" else "GitHub Releases App Updater",
                    subtitle = if (isGreek) "Έλεγχος GitHub Releases για νέες εκδόσεις APK & άμεση εγκατάσταση" else "Check GitHub Releases for new APK versions & direct updates"
                )

                ZephyrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_app_updater_card"),
                    cornerRadius = 26.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Zephyr Weather $appVersionLabel",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                val formattedDownloads = remember(totalApkDownloads) {
                                    java.text.NumberFormat.getIntegerInstance().format(totalApkDownloads)
                                }
                                Text(
                                    text = if (totalApkDownloads > 0) {
                                        if (isGreek) {
                                            "GitHub Release: $latestReleaseTag • $formattedDownloads Συνολικές Λήψεις APK"
                                        } else {
                                            "GitHub Release: $latestReleaseTag • $formattedDownloads Total APK Downloads"
                                        }
                                    } else {
                                        if (isGreek) {
                                            "GitHub Release: $latestReleaseTag • Συγχρονισμός λήψεων…"
                                        } else {
                                            "GitHub Release: $latestReleaseTag • Syncing live downloads…"
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyanGlow
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = EmeraldBreeze.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, EmeraldBreeze.copy(alpha = 0.65f))
                            ) {
                                Text(
                                    text = when {
                                        isCheckingUpdates -> if (isGreek) "ΕΛΕΓΧΟΣ" else "CHECKING"
                                        isNewGitHubReleaseAvailable -> if (isGreek) "ΝΕΑ" else "UPDATE"
                                        else -> "LATEST"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldBreeze,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (!lastUpdateCheckStatus.isNullOrBlank()) {
                            Text(
                                text = lastUpdateCheckStatus,
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldBreeze
                            )
                        } else {
                            Text(
                                text = if (isGreek) {
                                    "Ελέγχει αυτόματα το αποθετήριο GitHub Releases για νέες εκδόσεις APK και συγχρονίζει τα 4 μετεωρολογικά μοντέλα."
                                } else {
                                    "Automatically checks your GitHub Releases feed for new APK builds and syncs all 4 NWP forecast models."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }

                        // Background Auto-Update Search toggle row
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(
                                1.dp,
                                if (backgroundUpdateCheckEnabled) EmeraldBreeze.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.14f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isGreek) "Αυτόματη Αναζήτηση στο Παρασκήνιο" else "Background Update Search",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    val lastCheckText = remember(lastBackgroundUpdateCheckEpochMs, isGreek, units.use24HourClock) {
                                        if (lastBackgroundUpdateCheckEpochMs <= 0L) {
                                            null
                                        } else {
                                            val fmt = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US)
                                            val timeStr = units.formatClock(fmt.format(java.util.Date(lastBackgroundUpdateCheckEpochMs)))
                                            if (isGreek) "Τελευταίος έλεγχος $timeStr" else "Last checked $timeStr"
                                        }
                                    }
                                    Text(
                                        text = if (backgroundUpdateCheckEnabled) {
                                            val base = if (isGreek) "Έλεγχος κάθε 6–12 ώρες • Ειδοποίηση για νέο APK" else "Checks every 6–12h • Notifies on new APK"
                                            if (lastCheckText != null) "$base • $lastCheckText" else base
                                        } else {
                                            if (isGreek) "Σε παύση • Χειροκίνητος έλεγχος μόνο" else "Paused • Manual update checks only"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (backgroundUpdateCheckEnabled) EmeraldBreeze.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.65f)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Switch(
                                    checked = backgroundUpdateCheckEnabled,
                                    onCheckedChange = onToggleBackgroundUpdateCheck,
                                    modifier = Modifier.testTag("settings_background_updater_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFF04141F),
                                        checkedTrackColor = EmeraldBreeze,
                                        uncheckedThumbColor = Color.White.copy(alpha = 0.78f),
                                        uncheckedTrackColor = Color.White.copy(alpha = 0.16f)
                                    )
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF0A192F).copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenWhatsNewDialog() }
                                .testTag("settings_changelog_download_box")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isGreek) "Τι Νέο Υπάρχει ($latestReleaseTag)" else "What's New ($latestReleaseTag)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanGlow
                                    )
                                    Text(
                                        text = if (isGreek) "✨ Προβολή Αλλαγών" else "✨ View Changelog",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldBreeze
                                    )
                                }
                                Text(
                                    text = latestReleaseNotes?.takeIf { it.isNotBlank() } ?: defaultChangelog,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.90f),
                                    maxLines = 16,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        OutlinedTextField(
                            value = repoInput,
                            onValueChange = {
                                repoInput = it
                                onUpdateGitHubRepoSlug(it)
                            },
                            singleLine = true,
                            label = {
                                Text(
                                    text = if (isGreek) "Αποθετήριο GitHub Releases (owner/repo)" else "GitHub Releases Repository (owner/repo)",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedContainerColor = Color(0xFF0A192F).copy(alpha = 0.68f),
                                unfocusedContainerColor = Color(0xFF0A192F).copy(alpha = 0.55f),
                                focusedBorderColor = CyanZephyr,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                                focusedLabelColor = CyanGlow,
                                unfocusedLabelColor = Color.White.copy(alpha = 0.70f),
                                cursorColor = CyanZephyr
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_github_repo_input")
                        )

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = EmeraldBreeze.copy(alpha = 0.28f),
                            border = BorderStroke(1.2.dp, EmeraldBreeze),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .clickable(enabled = !isCheckingUpdates) { onCheckForUpdates() }
                                .testTag("settings_check_updates_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Start
                            ) {
                                Icon(
                                    imageVector = WeatherIcons.Refresh,
                                    contentDescription = null,
                                    tint = EmeraldBreeze,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = if (isCheckingUpdates) {
                                        if (isGreek) "Έλεγχος GitHub Releases για Νέα Ενημέρωση…" else "Checking GitHub Releases for New Update…"
                                    } else {
                                        if (isGreek) "Έλεγχος GitHub Releases για Νέα Ενημέρωση" else "Check GitHub Releases for New Update"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = CyanZephyr.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, CyanZephyr),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onOpenGitHubReleaseDownload(true) }
                                    .testTag("settings_github_release_download_button")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp)
                                ) {
                                    Text(
                                        text = if (isGreek) "Λήψη Τελευταίου APK" else "Download Latest APK",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onOpenGitHubReleaseDownload(false) }
                                    .testTag("settings_github_releases_page_button")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp)
                                ) {
                                    Text(
                                        text = "GitHub Releases",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanGlow,
                                        maxLines = 1,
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

@Composable
private fun SettingSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ZephyrIconBadge(
            icon = icon,
            tint = CyanZephyr,
            badgeSize = 36.dp,
            iconSize = 19.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f)
            )
        }
    }
}

@Composable
private fun UnitToggleRow(
    title: String,
    currentValue: String,
    onToggle: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = Color.White
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = CyanZephyr.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.45f))
        ) {
            Text(
                text = currentValue,
                style = MaterialTheme.typography.labelLarge,
                color = CyanGlow,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}
