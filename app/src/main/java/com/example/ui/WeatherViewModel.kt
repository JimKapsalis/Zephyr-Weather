package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Looper
import androidx.core.net.toUri
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CachedGitHubUpdateInfo
import com.example.data.SavedCityEntity
import com.example.data.WeatherBundleDiskCache
import com.example.data.WeatherDatabase
import com.example.data.WeatherPreferences
import com.example.data.WeatherRepository
import com.example.model.AppLanguage
import com.example.model.AppThemeSetting
import com.example.model.AutoRefreshInterval
import com.example.model.CityWeatherBundle
import com.example.model.HourlyChartMode
import com.example.model.RadarLayerMode
import com.example.model.SkyAtmospherePreset
import com.example.model.WeatherProvider
import com.example.model.WeatherUnits
import com.example.model.WordColorPalette
import com.example.network.NetworkModule
import com.example.util.SatelliteTileLoader
import com.example.util.SevereWeatherAlertEvent
import com.example.util.SevereWeatherNotifier
import com.example.util.WeatherBackgroundSyncScheduler
import com.example.widget.ZephyrWidgetManager
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.roundToInt

sealed class LoadingState {
    data object Loading : LoadingState()
    data class Success(val bundle: CityWeatherBundle) : LoadingState()
    data class Error(val message: String) : LoadingState()
}

enum class WeatherNavTab {
    FORECAST,
    RADAR,
    CAMERAS,
    CITIES,
    SETTINGS
}

enum class DeferredInitStage {
    NOT_STARTED,
    SCHEDULED,
    COMPLETED
}

data class WeatherUiState(
    val loadingState: LoadingState = LoadingState.Loading,
    val activeTab: WeatherNavTab = WeatherNavTab.FORECAST,
    val savedCities: List<SavedCityEntity> = emptyList(),
    val suggestedCities: List<SavedCityEntity> = emptyList(),
    val selectedCityId: Long = -1L,
    val primaryBundle: CityWeatherBundle? = null,
    val chartMode: HourlyChartMode = HourlyChartMode.TEMPERATURE,
    val selectedHourIndex: Int = 0,
    val expandedDayIndex: Int? = null,
    val radarLayer: RadarLayerMode = RadarLayerMode.RAIN,
    val radarTimelineIndex: Int = 0,
    val skyAtmospherePreset: SkyAtmospherePreset = SkyAtmospherePreset.LIVE_GPS,
    val units: WeatherUnits = WeatherUnits(),
    val language: AppLanguage = AppLanguage.ENGLISH,
    val animationTriggerKey: Int = 1,
    val searchQuery: String = "",
    val searchResults: List<SavedCityEntity> = emptyList(),
    val isSearching: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLocatingGps: Boolean = false,
    val selectedProvider: WeatherProvider = WeatherProvider.BEST_MATCH,
    val selectedTheme: AppThemeSetting = AppThemeSetting.AEGEAN_NIGHT,
    val selectedWordPalette: WordColorPalette = WordColorPalette.STANDARD_WHITE,
    val refreshInterval: AutoRefreshInterval = AutoRefreshInterval.EVERY_15_MIN,
    val batterySaverSyncEnabled: Boolean = true,
    val emyAlertsEnabled: Boolean = true,
    val rainAlertsEnabled: Boolean = true,
    val isLocationPermissionGranted: Boolean = false,
    val isNotificationPermissionGranted: Boolean = false,
    val isLocationSetupOpen: Boolean = false,
    val isInitialDbLoaded: Boolean = false,
    val activeSevereAlert: SevereWeatherAlertEvent? = null,
    val activeSevereAlerts: List<SevereWeatherAlertEvent> = emptyList(),
    val dismissedAlertIds: Set<String> = emptySet(),
    val statusBanner: String? = null,
    val isCheckingUpdates: Boolean = false,
    val appVersionLabel: String = WeatherViewModel.CURRENT_APP_VERSION_LABEL,
    val lastUpdateCheckStatus: String? = null,
    val githubRepoSlug: String = WeatherPreferences.DEFAULT_GITHUB_REPO_SLUG,
    val latestReleaseTag: String = WeatherViewModel.CURRENT_APP_VERSION_TAG,
    val latestReleaseDownloadUrl: String = "https://github.com/${WeatherPreferences.DEFAULT_GITHUB_REPO_SLUG}/releases/latest",
    val latestReleasePageUrl: String = "https://github.com/${WeatherPreferences.DEFAULT_GITHUB_REPO_SLUG}/releases/latest",
    val latestReleaseNotes: String? = null,
    val isNewGitHubReleaseAvailable: Boolean = false,
    val totalApkDownloads: Int = 0,
    val backgroundUpdateCheckEnabled: Boolean = true,
    val lastBackgroundUpdateCheckEpochMs: Long = 0L,
    val showWhatsNewDialog: Boolean = false,
    val showUpcomingReleaseChangelogDialog: Boolean = false,
    val showFeedbackNoticeDialog: Boolean = false,
    val scrollToFeedbackPending: Boolean = false,
    val installedVersionReleaseNotes: String? = null,
    val townWebcamsState: com.example.data.TownWebcamsUiState = com.example.data.TownWebcamsUiState.Idle,
    val cameraSearchRadiusKm: Int = com.example.data.WebcamRepository.DEFAULT_RADIUS_KM,
    val cameraExploreCityName: String? = null,
    val cameraExploreLat: Double? = null,
    val cameraExploreLon: Double? = null,
    val cameraSearchQuery: String = "",
    val cameraSearchResults: List<SavedCityEntity> = emptyList(),
    val isSearchingCameraPlaces: Boolean = false
)

class WeatherViewModel(
    private val repository: WeatherRepository,
    private val preferences: WeatherPreferences? = null,
    private val appContext: Context? = null,
    private val webcamRepository: com.example.data.WebcamRepository = com.example.data.WebcamRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        WeatherUiState(
            loadingState = LoadingState.Loading,
            savedCities = emptyList(),
            suggestedCities = repository.getSuggestedCitiesForSelection(),
            selectedCityId = -1L,
            primaryBundle = null,
            isRefreshing = false,
            isLocatingGps = false,
            githubRepoSlug = WeatherPreferences.DEFAULT_GITHUB_REPO_SLUG,
            latestReleaseDownloadUrl = "https://github.com/${WeatherPreferences.DEFAULT_GITHUB_REPO_SLUG}/releases/latest",
            latestReleasePageUrl = "https://github.com/${WeatherPreferences.DEFAULT_GITHUB_REPO_SLUG}/releases/latest"
        )
    )
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    private val _deferredInitStage = MutableStateFlow(DeferredInitStage.NOT_STARTED)
    val deferredInitStage: StateFlow<DeferredInitStage> = _deferredInitStage.asStateFlow()

    private var initialSeedJob: Job? = null
    private var deferredInitJob: Job? = null
    private var searchJob: Job? = null
    private var cameraSearchJob: Job? = null
    private var autoRefreshJob: Job? = null
    private var gpsLocateJob: Job? = null
    private var activeWeatherLoadJob: Job? = null
    private var webcamLoadJob: Job? = null
    private var backgroundCleanupJob: Job? = null
    private var widgetUpdateJob: Job? = null
    private var isAppInForeground: Boolean = true
    @Volatile
    private var lastLiveFetchCompletedAtMs: Long = 0L
    @Volatile
    private var lastOtherCitiesRefreshAtMs: Long = 0L
    @Volatile
    private var lastWidgetUpdateSignature: String? = null
    private var hasAutoDetectedOnLoad: Boolean = false
    private var hasDispatchedInitialWeatherNotification: Boolean = false
    private val deferredServicesStarted = AtomicBoolean(false)

    init {
        // Essential cold-start path ONLY: load persisted preferences, saved cities, and cached weather on Dispatchers.IO
        // so the ViewModel constructor performs zero disk/IPC work on the main UI thread.
        initialSeedJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val loadedProvider = preferences?.loadProvider() ?: WeatherProvider.BEST_MATCH
                val loadedUnits = preferences?.loadUnits() ?: WeatherUnits()
                val loadedLanguage = preferences?.loadLanguage() ?: AppLanguage.ENGLISH
                val loadedTheme = preferences?.loadTheme() ?: AppThemeSetting.AEGEAN_NIGHT
                val loadedWordPalette = preferences?.loadWordPalette() ?: WordColorPalette.STANDARD_WHITE
                val loadedRefreshInterval = preferences?.loadRefreshInterval() ?: AutoRefreshInterval.EVERY_15_MIN
                val loadedBatterySaver = preferences?.loadBatterySaverSync() ?: true
                val loadedEmyAlerts = preferences?.loadEmyAlerts() ?: true
                val loadedRainAlerts = preferences?.loadRainAlerts() ?: true
                val loadedRepoSlug = preferences?.loadGitHubRepoSlug() ?: WeatherPreferences.DEFAULT_GITHUB_REPO_SLUG
                val loadedBgUpdateEnabled = preferences?.loadBackgroundUpdateCheckEnabled() ?: true
                val loadedLastBgUpdateMs = preferences?.loadLastBackgroundUpdateCheckEpochMs() ?: 0L
                val cachedUpdate = preferences?.loadCachedGitHubUpdateInfo()
                val newerUpdate = cachedUpdate?.takeIf {
                    isRemoteVersionNewer(it.versionTag, CURRENT_APP_VERSION_TAG)
                }
                val cachedHasNewer = newerUpdate != null
                val cachedTag = newerUpdate?.versionTag ?: CURRENT_APP_VERSION_TAG
                val cachedDownloadUrl = newerUpdate?.downloadUrl?.takeIf { it.isNotBlank() }
                    ?: "https://github.com/$loadedRepoSlug/releases/latest"
                val cachedPageUrl = newerUpdate?.pageUrl?.takeIf { it.isNotBlank() }
                    ?: "https://github.com/$loadedRepoSlug/releases/latest"
                val cachedNotes = newerUpdate?.releaseNotes
                val cachedDownloads = cachedUpdate?.totalDownloads?.takeIf { it > 0 } ?: 0
                val cachedStatus = if (cachedHasNewer) {
                    if (loadedLanguage == AppLanguage.GREEK) {
                        "🚀 Νέα έκδοση διαθέσιμη στο GitHub Releases: $cachedTag ($cachedDownloads λήψεις)! Πατήστε για λήψη APK."
                    } else {
                        "🚀 New release available on GitHub Releases: $cachedTag ($cachedDownloads downloads)! Tap to download APK."
                    }
                } else null

                val initialCities = repository.ensureDefaultCitiesSeeded(preferences)
                val lastSeenBuild = preferences?.loadLastSeenAppVersionCode() ?: 0
                if (preferences != null && lastSeenBuild < CURRENT_APP_BUILD_NUMBER) {
                    preferences.saveLastSeenAppVersionCode(CURRENT_APP_BUILD_NUMBER)
                }
                val shouldShowFeedbackNotice = preferences != null && !preferences.hasSeenFeedbackNotice()
                val matchingInstalledNotes = cachedUpdate
                    ?.takeIf { it.versionTag.equals(CURRENT_APP_VERSION_TAG, ignoreCase = true) }
                    ?.releaseNotes
                    ?.takeIf { it.isNotBlank() }
                if (initialCities.isNotEmpty()) {
                    preferences?.markInitialGpsSetupCompleted()
                    val shouldShowWhatsNew = false
                    val preferredId = preferences?.loadSelectedCityId() ?: -1L
                    val primaryCity = initialCities.find { it.id == preferredId }
                        ?: initialCities.first()
                    preferences?.saveSelectedCityId(primaryCity.id)
                    val diskBundle = repository.loadCachedBundleFromDisk(primaryCity, loadedProvider)
                    val openingBundle = diskBundle ?: repository.buildInstantPreviewBundle(primaryCity, loadedProvider)
                    val initialAlerts = if (diskBundle != null) {
                        withContext(Dispatchers.Default) {
                            SevereWeatherNotifier.evaluateAllActiveAlerts(
                                bundle = diskBundle,
                                units = loadedUnits,
                                language = loadedLanguage,
                                emyAlertsEnabled = loadedEmyAlerts,
                                rainAlertsEnabled = loadedRainAlerts
                            )
                        }
                    } else {
                        emptyList()
                    }
                    _uiState.update {
                        it.copy(
                            loadingState = LoadingState.Success(openingBundle),
                            primaryBundle = it.primaryBundle ?: openingBundle,
                            savedCities = initialCities,
                            selectedCityId = primaryCity.id,
                            units = loadedUnits,
                            language = loadedLanguage,
                            selectedProvider = loadedProvider,
                            selectedTheme = loadedTheme,
                            selectedWordPalette = loadedWordPalette,
                            refreshInterval = loadedRefreshInterval,
                            batterySaverSyncEnabled = loadedBatterySaver,
                            emyAlertsEnabled = loadedEmyAlerts,
                            rainAlertsEnabled = loadedRainAlerts,
                            githubRepoSlug = loadedRepoSlug,
                            latestReleaseTag = cachedTag,
                            latestReleaseDownloadUrl = cachedDownloadUrl,
                            latestReleasePageUrl = cachedPageUrl,
                            latestReleaseNotes = cachedNotes,
                            isNewGitHubReleaseAvailable = cachedHasNewer,
                            totalApkDownloads = cachedDownloads,
                            lastUpdateCheckStatus = cachedStatus ?: it.lastUpdateCheckStatus,
                            backgroundUpdateCheckEnabled = loadedBgUpdateEnabled,
                            lastBackgroundUpdateCheckEpochMs = loadedLastBgUpdateMs,
                            showWhatsNewDialog = shouldShowWhatsNew,
                            showFeedbackNoticeDialog = shouldShowFeedbackNotice,
                            installedVersionReleaseNotes = matchingInstalledNotes,
                            activeSevereAlert = initialAlerts.firstOrNull() ?: it.activeSevereAlert,
                            activeSevereAlerts = if (initialAlerts.isNotEmpty()) initialAlerts else it.activeSevereAlerts,
                            isInitialDbLoaded = true,
                            isLocationSetupOpen = false,
                            isLocatingGps = false
                        )
                    }

                    // Refresh live weather after the opening frame and launch animation settle completely
                    activeWeatherLoadJob?.cancel()
                    activeWeatherLoadJob = viewModelScope.launch(Dispatchers.IO) {
                        delay(450L)
                        if (!isAppInForeground) return@launch
                        loadWeatherForCity(
                            city = primaryCity,
                            forceRefresh = true
                        )
                        refreshOtherSavedCitiesSilently(primaryCity.id)
                    }
                } else {
                    preferences?.saveSelectedCityId(-1L)
                    // Queue What's New so brand-new/reinstalled users also see this version's changelog right after finishing setup
                    _uiState.update {
                        it.copy(
                            savedCities = emptyList(),
                            selectedCityId = -1L,
                            units = loadedUnits,
                            language = loadedLanguage,
                            selectedProvider = loadedProvider,
                            selectedTheme = loadedTheme,
                            selectedWordPalette = loadedWordPalette,
                            refreshInterval = loadedRefreshInterval,
                            batterySaverSyncEnabled = loadedBatterySaver,
                            emyAlertsEnabled = loadedEmyAlerts,
                            rainAlertsEnabled = loadedRainAlerts,
                            githubRepoSlug = loadedRepoSlug,
                            latestReleaseTag = cachedTag,
                            latestReleaseDownloadUrl = cachedDownloadUrl,
                            latestReleasePageUrl = cachedPageUrl,
                            latestReleaseNotes = cachedNotes,
                            isNewGitHubReleaseAvailable = cachedHasNewer,
                            totalApkDownloads = cachedDownloads,
                            backgroundUpdateCheckEnabled = loadedBgUpdateEnabled,
                            lastBackgroundUpdateCheckEpochMs = loadedLastBgUpdateMs,
                            showWhatsNewDialog = false,
                            showFeedbackNoticeDialog = shouldShowFeedbackNotice,
                            installedVersionReleaseNotes = matchingInstalledNotes,
                            isInitialDbLoaded = true
                        )
                    }
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isInitialDbLoaded = true,
                        showFeedbackNoticeDialog = preferences != null && !preferences.hasSeenFeedbackNotice()
                    )
                }
            }
        }

        viewModelScope.launch(Dispatchers.Default) {
            runCatching {
                repository.savedCitiesFlow.collect { cities ->
                    if (cities.isNotEmpty()) {
                        val deduplicated = ArrayList<SavedCityEntity>(cities.size)
                        val duplicateIdsToDelete = mutableListOf<Long>()
                        for (candidate in cities) {
                            val existingIdx = deduplicated.indexOfFirst {
                                WeatherRepository.areCitiesSameLocation(it, candidate)
                            }
                            if (existingIdx == -1) {
                                deduplicated.add(candidate)
                            } else {
                                val kept = deduplicated[existingIdx]
                                val preferCandidate = candidate.isCurrentGps && !kept.isCurrentGps
                                val winner = (if (preferCandidate) candidate else kept).copy(
                                    isCurrentGps = kept.isCurrentGps || candidate.isCurrentGps,
                                    isPinned = kept.isPinned || candidate.isPinned
                                )
                                val loser = if (preferCandidate) kept else candidate
                                if (loser.id != winner.id) {
                                    duplicateIdsToDelete.add(loser.id)
                                }
                                deduplicated[existingIdx] = winner
                            }
                        }
                        if (duplicateIdsToDelete.isNotEmpty()) {
                            withContext(Dispatchers.IO) {
                                for (dupId in duplicateIdsToDelete) {
                                    repository.deleteCity(dupId)
                                }
                            }
                        }
                        _uiState.update { state ->
                            val validSelectedId = if (deduplicated.any { it.id == state.selectedCityId }) {
                                state.selectedCityId
                            } else {
                                val fallbackId = deduplicated.first().id
                                preferences?.saveSelectedCityId(fallbackId)
                                fallbackId
                            }
                            if (areSavedCitiesEquivalentForUi(state.savedCities, deduplicated) && state.selectedCityId == validSelectedId) {
                                state
                            } else {
                                state.copy(
                                    savedCities = deduplicated,
                                    selectedCityId = validSelectedId
                                )
                            }
                        }
                    } else {
                        _uiState.update { state ->
                            if (state.savedCities.isEmpty() && state.selectedCityId == -1L) {
                                state
                            } else {
                                state.copy(
                                    savedCities = emptyList(),
                                    selectedCityId = -1L
                                )
                            }
                        }
                    }
                }
            }
        }

        // Non-essential services (legacy DB cleanup, disk cache pruning, notification channels,
        // JobScheduler background sync, auto-refresh loop, GitHub Releases sync) are intentionally
        // deferred until MainActivity invokes onFirstFrameRendered() after frame 1 commits.
    }

    /**
     * Deferred initialization entry point invoked after the first Compose frame renders.
     * Runs non-essential services in three staggered background IO phases so cold launch
     * keeps the main UI thread completely unblocked and responsive.
     */
    fun onFirstFrameRendered() {
        if (!deferredServicesStarted.compareAndSet(false, true)) return
        _deferredInitStage.value = DeferredInitStage.SCHEDULED
        deferredInitJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                // Phase 1: Lightweight storage maintenance after opening animation settles
                delay(350L)
                appContext?.let { ctx ->
                    WeatherDatabase.cleanupLegacyDatabasesIfNeeded(ctx)
                }
                repository.pruneExpiredDiskCache()

                // Phase 2: Non-critical system Binder IPC (notification channels & periodic sync)
                delay(900L)
                appContext?.let { ctx ->
                    SevereWeatherNotifier.ensureChannelsCreated(ctx)
                    WeatherBackgroundSyncScheduler.scheduleBackgroundSync(
                        context = ctx,
                        intervalMs = _uiState.value.refreshInterval.intervalMs
                    )
                    WeatherBackgroundSyncScheduler.scheduleBackgroundUpdateCheck(
                        context = ctx,
                        enabled = _uiState.value.backgroundUpdateCheckEnabled
                    )
                }
                restartAutoRefreshLoop()

                // Phase 3: Remote GitHub Releases metadata sync (foreground-only, throttled)
                syncLiveGitHubReleaseStats()
            }
            _deferredInitStage.value = DeferredInitStage.COMPLETED
        }
    }

    override fun onCleared() {
        deferredInitJob?.cancel()
        initialSeedJob?.cancel()
        activeWeatherLoadJob?.cancel()
        backgroundCleanupJob?.cancel()
        widgetUpdateJob?.cancel()
        autoRefreshJob?.cancel()
        gpsLocateJob?.cancel()
        searchJob?.cancel()
        super.onCleared()
    }

    private fun syncLiveGitHubReleaseStats() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val nowMs = System.currentTimeMillis()
                val lastSyncedMs = preferences?.loadLastGitHubSyncEpochMs() ?: 0L
                if (lastSyncedMs > 0L && (nowMs - lastSyncedMs) < GITHUB_SYNC_THROTTLE_MS) {
                    return@launch
                }
                // Defer non-critical GitHub release check well past app launch so startup is zero-lag
                delay(4_000L)
                if (!isAppInForeground) return@launch
                val repoSlug = _uiState.value.githubRepoSlug.ifBlank { WeatherPreferences.DEFAULT_GITHUB_REPO_SLUG }
                val slugParts = repoSlug.split("/").filter { it.isNotBlank() }
                val owner = slugParts.getOrNull(0) ?: "JimKapsalis"
                val repo = slugParts.getOrNull(1) ?: "Zephyr-Weather"
                val allReleases = withTimeoutOrNull(5_000L) {
                    runCatching {
                        NetworkModule.geoLocationLookupService.getAllGitHubReleases(
                            owner = owner,
                            repo = repo
                        )
                    }.getOrNull()
                }
                val fallbackLatest = if (allReleases.isNullOrEmpty()) {
                    withTimeoutOrNull(4_500L) {
                        runCatching {
                            NetworkModule.geoLocationLookupService.getLatestGitHubRelease(
                                owner = owner,
                                repo = repo
                            )
                        }.getOrNull()
                    }
                } else null

                val releasesList = when {
                    !allReleases.isNullOrEmpty() -> allReleases
                    fallbackLatest != null -> listOf(fallbackLatest)
                    else -> emptyList()
                }

                if (releasesList.isNotEmpty()) {
                    preferences?.saveLastGitHubSyncEpochMs(System.currentTimeMillis())
                    val resolvedInfo = resolveBestGitHubRelease(
                        releases = releasesList,
                        owner = owner,
                        repo = repo,
                        fallbackDownloadFloor = _uiState.value.totalApkDownloads
                    )
                    if (resolvedInfo != null) {
                        val hasNewerRelease = isRemoteVersionNewer(resolvedInfo.versionTag, CURRENT_APP_VERSION_TAG)
                        val isRemoteSameOrNewer = hasNewerRelease ||
                            resolvedInfo.versionTag.equals(CURRENT_APP_VERSION_TAG, ignoreCase = true)
                        val resolvedTag = if (isRemoteSameOrNewer) resolvedInfo.versionTag else CURRENT_APP_VERSION_TAG

                        val currentLang = _uiState.value.language
                        val updateStatus = if (hasNewerRelease) {
                            if (currentLang == AppLanguage.GREEK) {
                                "🚀 Νέα έκδοση διαθέσιμη στο GitHub Releases: $resolvedTag (${resolvedInfo.totalDownloads} λήψεις)! Πατήστε για λήψη APK."
                            } else {
                                "🚀 New release available on GitHub Releases: $resolvedTag (${resolvedInfo.totalDownloads} downloads)! Tap to download APK."
                            }
                        } else {
                            _uiState.value.lastUpdateCheckStatus
                        }

                        val checkedNow = System.currentTimeMillis()
                        preferences?.saveCachedGitHubUpdateInfo(
                            CachedGitHubUpdateInfo(
                                versionTag = resolvedInfo.versionTag,
                                downloadUrl = resolvedInfo.downloadUrl,
                                pageUrl = resolvedInfo.pageUrl,
                                releaseNotes = resolvedInfo.releaseNotes,
                                totalDownloads = resolvedInfo.totalDownloads,
                                checkedAtEpochMs = checkedNow
                            )
                        )

                        _uiState.update { state ->
                            state.copy(
                                totalApkDownloads = resolvedInfo.totalDownloads,
                                latestReleaseTag = resolvedTag,
                                latestReleaseDownloadUrl = resolvedInfo.downloadUrl,
                                latestReleasePageUrl = resolvedInfo.pageUrl,
                                latestReleaseNotes = if (isRemoteSameOrNewer) (resolvedInfo.releaseNotes ?: state.latestReleaseNotes) else null,
                                isNewGitHubReleaseAvailable = hasNewerRelease,
                                lastUpdateCheckStatus = updateStatus,
                                lastBackgroundUpdateCheckEpochMs = checkedNow
                            )
                        }

                        if (hasNewerRelease) {
                            appContext?.let { ctx ->
                                SevereWeatherNotifier.dispatchAppUpdateNotificationIfPermitted(
                                    context = ctx,
                                    remoteVersionTag = resolvedTag,
                                    downloadUrl = resolvedInfo.downloadUrl,
                                    releaseNotes = resolvedInfo.releaseNotes,
                                    language = currentLang,
                                    forceDispatch = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun areSavedCitiesEquivalentForUi(
        previous: List<SavedCityEntity>,
        next: List<SavedCityEntity>
    ): Boolean {
        if (previous.size != next.size) return false
        for (i in previous.indices) {
            val a = previous[i]
            val b = next[i]
            if (a.id != b.id ||
                a.name != b.name ||
                a.regionName != b.regionName ||
                a.countryName != b.countryName ||
                a.isPinned != b.isPinned ||
                a.isCurrentGps != b.isCurrentGps ||
                a.sortOrder != b.sortOrder ||
                a.cachedTempC.roundToInt() != b.cachedTempC.roundToInt() ||
                a.cachedHighC.roundToInt() != b.cachedHighC.roundToInt() ||
                a.cachedLowC.roundToInt() != b.cachedLowC.roundToInt() ||
                a.cachedWeatherCode != b.cachedWeatherCode ||
                a.cachedIsDay != b.cachedIsDay ||
                a.cachedAqi != b.cachedAqi ||
                a.timezoneId != b.timezoneId ||
                a.latitude != b.latitude ||
                a.longitude != b.longitude ||
                a.elevationMeters != b.elevationMeters
            ) {
                return false
            }
        }
        return true
    }

    private fun hasActiveBundleDayRolledOver(bundle: CityWeatherBundle?): Boolean {
        if (bundle == null) return false
        val firstDayIso = bundle.daily.firstOrNull()?.dateIso?.takeIf { it.isNotBlank() } ?: return false
        val liveTodayIso = WeatherRepository.formatLiveDateIsoInTimezone(bundle.timezoneId)
        if (firstDayIso != liveTodayIso) return true
        val tz = java.util.TimeZone.getTimeZone(WeatherRepository.resolveEffectiveTimezoneId(bundle.timezoneId))
        val fetchedDateIso = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
            timeZone = tz
        }.format(java.util.Date(bundle.fetchedAtEpochMs))
        return fetchedDateIso != liveTodayIso
    }

    private fun restartAutoRefreshLoop() {
        autoRefreshJob?.cancel()
        autoRefreshJob = null
        if (!isAppInForeground) return
        autoRefreshJob = viewModelScope.launch {
            while (isActive && isAppInForeground) {
                val intervalMs = _uiState.value.refreshInterval.intervalMs
                delay(intervalMs)
                if (!isAppInForeground) break
                val daySwitched = hasActiveBundleDayRolledOver(_uiState.value.primaryBundle)
                refreshCurrentWeatherSilently(forceRefresh = daySwitched)
            }
        }
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        val wasBackground = !isAppInForeground
        isAppInForeground = inForeground
        val currentState = _uiState.value
        if (!inForeground) {
            // Immediately stop all foreground timers, network refreshes, GPS, camera, and search coroutines.
            // Dispatch full memory & socket eviction and JobScheduler IPC strictly off the main thread
            // so background RAM and radio battery impact drop to near zero.
            autoRefreshJob?.cancel()
            autoRefreshJob = null
            searchJob?.cancel()
            searchJob = null
            cameraSearchJob?.cancel()
            cameraSearchJob = null
            webcamLoadJob?.cancel()
            webcamLoadJob = null
            activeWeatherLoadJob?.cancel()
            activeWeatherLoadJob = null
            if (currentState.isLocatingGps) {
                gpsLocateJob?.cancel()
                gpsLocateJob = null
                _uiState.update { it.copy(isLocatingGps = false) }
            }
            val intervalMs = currentState.refreshInterval.intervalMs
            val bgUpdateEnabled = currentState.backgroundUpdateCheckEnabled
            val ctx = appContext
            backgroundCleanupJob?.cancel()
            backgroundCleanupJob = viewModelScope.launch(Dispatchers.IO) {
                SatelliteTileLoader.clearMemoryCaches()
                com.example.util.LiveWeatherGridLoader.clearMemoryCaches()
                com.example.util.WebcamImageLoader.clearCache()
                com.example.util.MetarStationCalibrator.clearMemoryCaches()
                com.example.ui.components.clearSkyBitmapCache()
                com.example.network.NetworkModule.sharedOkHttpClient.connectionPool.evictAll()
                if (ctx != null) {
                    WeatherBackgroundSyncScheduler.scheduleBackgroundSync(
                        context = ctx,
                        intervalMs = intervalMs,
                        forceReschedule = false
                    )
                    WeatherBackgroundSyncScheduler.scheduleBackgroundUpdateCheck(
                        context = ctx,
                        enabled = bgUpdateEnabled,
                        forceReschedule = false
                    )
                }
            }
            return
        }

        backgroundCleanupJob?.cancel()
        backgroundCleanupJob = null

        if (wasBackground) {
            hydrateCachedGitHubUpdateFromDisk()
            restartAutoRefreshLoop()

            // Immediately refresh live webcams if stale (>= 55s) or expired tokens on foreground resume,
            // independent of the 3-minute weather fast-path throttle.
            val camStateOnResume = currentState.townWebcamsState
            val isCamStaleOnResume = camStateOnResume is com.example.data.TownWebcamsUiState.Ready &&
                (System.currentTimeMillis() - camStateOnResume.fetchedAtMs) >= 55_000L
            val shouldRefreshCamsOnResume = isCamStaleOnResume ||
                (currentState.activeTab == WeatherNavTab.CAMERAS &&
                    (camStateOnResume is com.example.data.TownWebcamsUiState.Idle ||
                        camStateOnResume is com.example.data.TownWebcamsUiState.Error))
            if (shouldRefreshCamsOnResume) {
                refreshTownWebcams(silent = true)
            }

            if (currentState.isLocatingGps) return
            val existingBundle = currentState.primaryBundle
            val nowMs = System.currentTimeMillis()
            val daySwitchedNow = hasActiveBundleDayRolledOver(existingBundle)
            val sinceLastLiveMs = nowMs - lastLiveFetchCompletedAtMs
            val bundleAgeMs = if (existingBundle != null && existingBundle.isLiveNetwork) {
                nowMs - existingBundle.fetchedAtEpochMs
            } else {
                Long.MAX_VALUE
            }
            // Fast path: if current live data is fresh (< 3 minutes old) and the calendar day has not changed,
            // do ZERO disk JSON decoding, ZERO network fetches, and ZERO UI recompositions on resume!
            if (existingBundle != null &&
                existingBundle.isLiveNetwork &&
                !daySwitchedNow &&
                sinceLastLiveMs < RESUME_REFRESH_MIN_GAP_MS &&
                bundleAgeMs < RESUME_REFRESH_MIN_GAP_MS
            ) {
                return
            }

            activeWeatherLoadJob?.cancel()
            activeWeatherLoadJob = viewModelScope.launch(Dispatchers.IO) {
                // Wait for the Activity resume transition and initial touch/scroll gesture to settle cleanly
                delay(650L)
                if (!isAppInForeground) return@launch

                val activeCity = _uiState.value.savedCities.find { it.id == _uiState.value.selectedCityId }
                    ?: _uiState.value.savedCities.firstOrNull()
                    ?: return@launch
                val currentBundle = _uiState.value.primaryBundle
                val provider = _uiState.value.selectedProvider

                // Check if background JobService saved a fresher full bundle while closed
                val diskBundle = repository.loadCachedBundleFromDisk(activeCity, provider)
                val appliedBundle = if (diskBundle != null &&
                    (currentBundle == null || diskBundle.fetchedAtEpochMs > currentBundle.fetchedAtEpochMs + 30_000L)
                ) {
                    val alerts = withContext(Dispatchers.Default) {
                        val st = _uiState.value
                        SevereWeatherNotifier.evaluateAllActiveAlerts(
                            bundle = diskBundle,
                            units = st.units,
                            language = st.language,
                            emyAlertsEnabled = st.emyAlertsEnabled,
                            rainAlertsEnabled = st.rainAlertsEnabled
                        )
                    }
                    _uiState.update { state ->
                        state.copy(
                            loadingState = LoadingState.Success(diskBundle),
                            primaryBundle = diskBundle,
                            activeSevereAlert = alerts.firstOrNull(),
                            activeSevereAlerts = alerts,
                            isRefreshing = false
                        )
                    }
                    diskBundle
                } else {
                    currentBundle
                }

                val daySwitched = hasActiveBundleDayRolledOver(appliedBundle)
                val refreshedGapMs = System.currentTimeMillis() - lastLiveFetchCompletedAtMs
                val appliedAgeMs = if (appliedBundle != null && appliedBundle.isLiveNetwork) {
                    System.currentTimeMillis() - appliedBundle.fetchedAtEpochMs
                } else {
                    Long.MAX_VALUE
                }
                if (appliedBundle == null || !appliedBundle.isLiveNetwork || daySwitched ||
                    (refreshedGapMs >= RESUME_REFRESH_MIN_GAP_MS && appliedAgeMs >= RESUME_REFRESH_MIN_GAP_MS)
                ) {
                    if (!isAppInForeground) return@launch
                    loadWeatherForCity(activeCity, forceRefresh = true, showRefreshConfirmation = false)
                    refreshOtherSavedCitiesSilently(activeCity.id)
                }
            }
        }
    }

    private suspend fun refreshOtherSavedCitiesSilently(activeCityId: Long) {
        val nowMs = System.currentTimeMillis()
        if (lastOtherCitiesRefreshAtMs > 0L && (nowMs - lastOtherCitiesRefreshAtMs) < OTHER_CITIES_REFRESH_THROTTLE_MS) {
            return
        }
        lastOtherCitiesRefreshAtMs = nowMs
        val provider = _uiState.value.selectedProvider
        val others = _uiState.value.savedCities.filter { it.id != activeCityId }
        for (otherCity in others) {
            if (!isAppInForeground) break
            delay(450L)
            if (!isAppInForeground) break
            runCatching {
                repository.fetchWeatherForCity(
                    city = otherCity,
                    provider = provider,
                    forceRefresh = false,
                    lightweightBackgroundMode = true
                )
            }
        }
    }

    fun setRefreshInterval(interval: AutoRefreshInterval) {
        if (_uiState.value.refreshInterval == interval) return
        preferences?.saveRefreshInterval(interval)
        appContext?.let { ctx ->
            WeatherBackgroundSyncScheduler.scheduleBackgroundSync(
                context = ctx,
                intervalMs = interval.intervalMs,
                forceReschedule = true
            )
        }
        val lang = _uiState.value.language
        val msg = if (lang == AppLanguage.GREEK) {
            "Αυτόματη ανανέωση: ${interval.localizedName(lang)}"
        } else {
            "Auto-refresh set to ${interval.localizedName(lang)} (Zero-Wakelock Sync)"
        }
        _uiState.update {
            it.copy(
                refreshInterval = interval,
                statusBanner = msg
            )
        }
        restartAutoRefreshLoop()
    }

    fun toggleBatterySaverSync() {
        val next = !_uiState.value.batterySaverSyncEnabled
        preferences?.saveBatterySaverSync(next)
        appContext?.let { ctx ->
            WeatherBackgroundSyncScheduler.scheduleBackgroundSync(
                context = ctx,
                intervalMs = _uiState.value.refreshInterval.intervalMs,
                forceReschedule = true
            )
        }
        val lang = _uiState.value.language
        _uiState.update { state ->
            state.copy(
                batterySaverSyncEnabled = next,
                statusBanner = if (lang == AppLanguage.GREEK) {
                    if (next) "Έξυπνη εξοικονόμηση μπαταρίας ενεργή" else "Κανονικός συγχρονισμός παρασκηνίου"
                } else {
                    if (next) "Smart Battery Saver enabled" else "Standard background sync active"
                }
            )
        }
    }

    private fun refreshCurrentWeatherSilently(forceRefresh: Boolean = false) {
        val currentCity = _uiState.value.savedCities.find { it.id == _uiState.value.selectedCityId }
            ?: _uiState.value.savedCities.firstOrNull()
            ?: return
        activeWeatherLoadJob?.cancel()
        activeWeatherLoadJob = viewModelScope.launch {
            loadWeatherForCity(currentCity, forceRefresh = forceRefresh)
        }
    }

    fun selectTab(tab: WeatherNavTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == WeatherNavTab.CAMERAS) {
            val state = _uiState.value
            val camState = state.townWebcamsState
            val isStaleReady = camState is com.example.data.TownWebcamsUiState.Ready &&
                (System.currentTimeMillis() - camState.fetchedAtMs) >= 55_000L
            val needsLoad = camState is com.example.data.TownWebcamsUiState.Idle ||
                camState is com.example.data.TownWebcamsUiState.Error ||
                isStaleReady
            if (needsLoad) {
                val activeCity = state.savedCities.find { it.id == state.selectedCityId }
                    ?: state.savedCities.firstOrNull()
                val targetName = state.cameraExploreCityName ?: state.primaryBundle?.cityName ?: activeCity?.name
                val targetLat = state.cameraExploreLat ?: state.primaryBundle?.latitude ?: activeCity?.latitude
                val targetLon = state.cameraExploreLon ?: state.primaryBundle?.longitude ?: activeCity?.longitude
                if (targetName != null && targetLat != null && targetLon != null) {
                    loadWebcamsForCity(
                        cityName = targetName,
                        latitude = targetLat,
                        longitude = targetLon,
                        requestedRadiusKm = state.cameraSearchRadiusKm,
                        forceRefresh = isStaleReady,
                        silentRefresh = isStaleReady
                    )
                }
            }
        }
    }

    private fun hydrateCachedGitHubUpdateFromDisk() {
        val prefs = preferences ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val cached = prefs.loadCachedGitHubUpdateInfo() ?: return@launch
                val lastChecked = maxOf(cached.checkedAtEpochMs, prefs.loadLastBackgroundUpdateCheckEpochMs())
                val hasNewer = isRemoteVersionNewer(cached.versionTag, CURRENT_APP_VERSION_TAG)
                val matchingCurrentNotes = cached
                    .takeIf { it.versionTag.equals(CURRENT_APP_VERSION_TAG, ignoreCase = true) }
                    ?.releaseNotes
                    ?.takeIf { it.isNotBlank() }
                val currentLang = _uiState.value.language
                _uiState.update { state ->
                    val statusMsg = if (hasNewer) {
                        if (currentLang == AppLanguage.GREEK) {
                            "🚀 Νέα έκδοση διαθέσιμη στο GitHub Releases: ${cached.versionTag} (${cached.totalDownloads} λήψεις)! Πατήστε για λήψη APK."
                        } else {
                            "🚀 New release available on GitHub Releases: ${cached.versionTag} (${cached.totalDownloads} downloads)! Tap to download APK."
                        }
                    } else state.lastUpdateCheckStatus
                    state.copy(
                        latestReleaseTag = if (hasNewer) cached.versionTag else state.latestReleaseTag,
                        latestReleaseDownloadUrl = if (hasNewer) cached.downloadUrl else state.latestReleaseDownloadUrl,
                        latestReleasePageUrl = if (hasNewer && cached.pageUrl.isNotBlank()) cached.pageUrl else state.latestReleasePageUrl,
                        latestReleaseNotes = if (hasNewer) (cached.releaseNotes ?: state.latestReleaseNotes) else state.latestReleaseNotes,
                        installedVersionReleaseNotes = matchingCurrentNotes ?: state.installedVersionReleaseNotes,
                        isNewGitHubReleaseAvailable = hasNewer || state.isNewGitHubReleaseAvailable,
                        totalApkDownloads = cached.totalDownloads.takeIf { it > 0 } ?: state.totalApkDownloads,
                        lastBackgroundUpdateCheckEpochMs = maxOf(state.lastBackgroundUpdateCheckEpochMs, lastChecked),
                        lastUpdateCheckStatus = statusMsg
                    )
                }
            }
        }
    }

    fun selectRadarLayer(layer: RadarLayerMode) {
        _uiState.update { it.copy(radarLayer = layer) }
    }

    fun selectRadarTimelineIndex(index: Int) {
        _uiState.update { it.copy(radarTimelineIndex = index) }
    }

    fun setSkyAtmospherePreset(preset: SkyAtmospherePreset) {
        _uiState.update { state ->
            state.copy(
                skyAtmospherePreset = preset,
                animationTriggerKey = state.animationTriggerKey + 1
            )
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        if (_uiState.value.language == language) return
        preferences?.saveLanguage(language)
        _uiState.update { state ->
            val updatedAlerts = state.primaryBundle?.let { bundle ->
                SevereWeatherNotifier.evaluateAllActiveAlerts(
                    bundle = bundle,
                    units = state.units,
                    language = language,
                    emyAlertsEnabled = state.emyAlertsEnabled,
                    rainAlertsEnabled = state.rainAlertsEnabled
                )
            } ?: state.activeSevereAlerts
            state.copy(
                language = language,
                activeSevereAlert = updatedAlerts.firstOrNull() ?: state.activeSevereAlert,
                activeSevereAlerts = updatedAlerts,
                statusBanner = if (language == AppLanguage.GREEK) {
                    "Η γλώσσα ορίστηκε σε Ελληνικά (ΕΛ)"
                } else {
                    "Language set to English (EN)"
                }
            )
        }
        pushWidgetsFromCurrentState()
    }

    fun toggleAppLanguage() {
        val next = if (_uiState.value.language == AppLanguage.GREEK) {
            AppLanguage.ENGLISH
        } else {
            AppLanguage.GREEK
        }
        setAppLanguage(next)
    }

    fun openLocationSetup() {
        _uiState.update {
            it.copy(
                isLocationSetupOpen = true,
                searchQuery = "",
                searchResults = emptyList()
            )
        }
    }

    fun closeLocationSetup() {
        _uiState.update {
            it.copy(
                isLocationSetupOpen = false,
                searchQuery = "",
                searchResults = emptyList()
            )
        }
    }

    fun buildFallbackPreviewForUi(city: SavedCityEntity): CityWeatherBundle {
        return repository.buildInstantPreviewBundle(city, _uiState.value.selectedProvider)
    }

    fun selectCity(city: SavedCityEntity, switchToForecastTab: Boolean = true) {
        preferences?.saveSelectedCityId(city.id)
        val provider = _uiState.value.selectedProvider
        activeWeatherLoadJob?.cancel()
        activeWeatherLoadJob = viewModelScope.launch(Dispatchers.IO) {
            val diskBundle = repository.loadCachedBundleFromDisk(city, provider)
            val immediateBundle = diskBundle ?: repository.buildInstantPreviewBundle(city, provider)
            _uiState.update {
                it.copy(
                    loadingState = LoadingState.Success(immediateBundle),
                    primaryBundle = immediateBundle,
                    selectedCityId = city.id,
                    selectedHourIndex = 0,
                    expandedDayIndex = null,
                    isLocationSetupOpen = false,
                    isLocatingGps = false,
                    activeTab = if (switchToForecastTab) WeatherNavTab.FORECAST else it.activeTab,
                    isRefreshing = false,
                    dismissedAlertIds = emptySet(),
                    cameraExploreCityName = null,
                    cameraExploreLat = null,
                    cameraExploreLon = null,
                    cameraSearchQuery = "",
                    cameraSearchResults = emptyList()
                )
            }
            val nowMs = System.currentTimeMillis()
            val isDiskVeryRecent = diskBundle != null &&
                diskBundle.isLiveNetwork &&
                !hasActiveBundleDayRolledOver(diskBundle) &&
                (nowMs - diskBundle.fetchedAtEpochMs) < 30_000L
            if (isDiskVeryRecent || _uiState.value.activeTab == WeatherNavTab.CAMERAS) {
                loadWebcamsForCity(
                    cityName = city.name,
                    latitude = city.latitude,
                    longitude = city.longitude,
                    requestedRadiusKm = _uiState.value.cameraSearchRadiusKm,
                    forceRefresh = false
                )
            }
            if (!isDiskVeryRecent) {
                delay(150L)
                loadWeatherForCity(city, forceRefresh = true)
            }
        }
    }

    fun refreshCurrentWeather() {
        val currentCity = _uiState.value.savedCities.find { it.id == _uiState.value.selectedCityId }
            ?: _uiState.value.savedCities.firstOrNull()
        _uiState.update {
            it.copy(
                isRefreshing = currentCity != null,
                selectedHourIndex = 0,
                animationTriggerKey = it.animationTriggerKey + 1,
                dismissedAlertIds = emptySet(),
                statusBanner = null
            )
        }
        if (currentCity == null) return
        activeWeatherLoadJob?.cancel()
        activeWeatherLoadJob = viewModelScope.launch {
            loadWeatherForCity(currentCity, forceRefresh = true, showRefreshConfirmation = true)
        }
    }

    private suspend fun loadWeatherForCity(
        city: SavedCityEntity,
        forceRefresh: Boolean = false,
        showRefreshConfirmation: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val bundle = repository.fetchWeatherForCity(city, _uiState.value.selectedProvider, forceRefresh = forceRefresh)
        if (bundle.isLiveNetwork) {
            lastLiveFetchCompletedAtMs = System.currentTimeMillis()
        }
        val latestSelectedId = _uiState.value.selectedCityId
        if (latestSelectedId != -1L && latestSelectedId != city.id) {
            return@withContext
        }
        val currentState = _uiState.value
        val evaluatedAlerts = withContext(Dispatchers.Default) {
            SevereWeatherNotifier.evaluateAllActiveAlerts(
                bundle = bundle,
                units = currentState.units,
                language = currentState.language,
                emyAlertsEnabled = currentState.emyAlertsEnabled,
                rainAlertsEnabled = currentState.rainAlertsEnabled
            )
        }
        val primaryAlert = evaluatedAlerts.firstOrNull()
        val notificationAlert = evaluatedAlerts.firstOrNull {
            it.type == com.example.util.SevereAlertType.THUNDERSTORM ||
                it.type == com.example.util.SevereAlertType.HEAVY_RAIN ||
                it.type == com.example.util.SevereAlertType.RAIN_ONSET
        } ?: primaryAlert

        _uiState.update { state ->
            if (state.selectedCityId != -1L && state.selectedCityId != city.id) {
                return@update state
            }
            val refreshMsg = if (showRefreshConfirmation) {
                val formattedClock = state.units.formatClock(bundle.currentLocalTimeLabel)
                if (state.language == AppLanguage.GREEK) {
                    "Η πρόγνωση ενημερώθηκε • ${bundle.cityName} ($formattedClock)"
                } else {
                    "Forecast updated • ${bundle.cityName} ($formattedClock)"
                }
            } else {
                null
            }
            state.copy(
                loadingState = LoadingState.Success(bundle),
                primaryBundle = bundle,
                activeSevereAlert = primaryAlert,
                activeSevereAlerts = evaluatedAlerts,
                isRefreshing = false,
                isLocatingGps = false,
                isLocationSetupOpen = false,
                statusBanner = refreshMsg,
                animationTriggerKey = if (showRefreshConfirmation) state.animationTriggerKey + 1 else state.animationTriggerKey
            )
        }

        // Load nearby live town webcams asynchronously for the active city unless user is exploring another town
        if (_uiState.value.cameraExploreCityName == null) {
            loadWebcamsForCity(
                cityName = bundle.cityName,
                latitude = bundle.latitude,
                longitude = bundle.longitude,
                forceRefresh = showRefreshConfirmation
            )
        }

        if (appContext != null) {
            val widgetSig = "${bundle.cityId}_${bundle.timezoneId}_${bundle.current.tempC.roundToInt()}_${bundle.current.weatherCode}_${bundle.current.isDay}_${currentState.units.useFahrenheit}_${currentState.units.use24HourClock}_${currentState.language.code}_${primaryAlert?.id}"
            widgetUpdateJob?.cancel()
            widgetUpdateJob = viewModelScope.launch(Dispatchers.IO) {
                val alertsEnabled = currentState.emyAlertsEnabled || currentState.rainAlertsEnabled
                if (notificationAlert != null && alertsEnabled && notificationAlert.isSevereOrRainActive) {
                    hasDispatchedInitialWeatherNotification = true
                    SevereWeatherNotifier.dispatchSystemNotificationIfPermitted(
                        context = appContext,
                        alert = notificationAlert,
                        forceDispatch = false
                    )
                }
                if (widgetSig != lastWidgetUpdateSignature) {
                    // Stagger widget RemoteViews IPC well past opening/resume animations
                    delay(1_200L)
                    lastWidgetUpdateSignature = widgetSig
                    ZephyrWidgetManager.updateAllWidgetsFromBundle(
                        context = appContext,
                        bundle = bundle,
                        units = currentState.units,
                        language = currentState.language,
                        alert = primaryAlert
                    )
                }
            }
        }
    }

    fun dismissSevereAlert(alertId: String) {
        _uiState.update { state ->
            state.copy(
                dismissedAlertIds = state.dismissedAlertIds + alertId
            )
        }
    }

    fun restoreDismissedAlerts() {
        _uiState.update { state ->
            state.copy(
                dismissedAlertIds = emptySet()
            )
        }
    }

    fun triggerLiveSevereWeatherAlertTest(context: Context) {
        val state = _uiState.value
        val testAlerts = SevereWeatherNotifier.buildLiveTestAlertList(
            bundle = state.primaryBundle,
            units = state.units,
            language = state.language
        )
        val primaryTestAlert = testAlerts.first()
        val posted = SevereWeatherNotifier.dispatchSystemNotificationIfPermitted(
            context = context,
            alert = primaryTestAlert,
            forceDispatch = true
        )
        val bannerMsg = if (state.language == AppLanguage.GREEK) {
            if (posted) {
                "Εστάλη ειδοποίηση συστήματος & ${testAlerts.size} κάρτες προειδοποίησης για ${primaryTestAlert.cityName}!"
            } else {
                "Ενεργοποιήθηκαν ${testAlerts.size} κάρτες ακραίων φαινομένων για ${primaryTestAlert.cityName}."
            }
        } else {
            if (posted) {
                "Dispatched system notification & ${testAlerts.size} severe weather alert cards for ${primaryTestAlert.cityName}!"
            } else {
                "Triggered ${testAlerts.size} live severe weather alert cards for ${primaryTestAlert.cityName}."
            }
        }
        _uiState.update {
            it.copy(
                activeSevereAlert = primaryTestAlert,
                activeSevereAlerts = testAlerts,
                dismissedAlertIds = emptySet(),
                statusBanner = bannerMsg
            )
        }
    }

    fun setWeatherProvider(provider: WeatherProvider) {
        preferences?.saveProvider(provider)
        val lang = _uiState.value.language
        _uiState.update { state ->
            val updatedBundle = state.primaryBundle?.copy(provider = provider)
            state.copy(
                selectedProvider = provider,
                primaryBundle = updatedBundle,
                loadingState = if (updatedBundle != null) LoadingState.Success(updatedBundle) else state.loadingState,
                isRefreshing = true,
                statusBanner = if (lang == AppLanguage.GREEK) {
                    "Μοντέλο πρόγνωσης: ${provider.displayName} (${provider.resolutionBadge})"
                } else {
                    "Switched model to ${provider.displayName} (${provider.resolutionBadge})"
                }
            )
        }
        val currentCity = _uiState.value.savedCities.find { it.id == _uiState.value.selectedCityId }
            ?: _uiState.value.savedCities.firstOrNull()
        if (currentCity != null) {
            activeWeatherLoadJob?.cancel()
            activeWeatherLoadJob = viewModelScope.launch {
                loadWeatherForCity(currentCity, forceRefresh = true)
            }
        }
    }

    fun setAppTheme(theme: AppThemeSetting) {
        preferences?.saveTheme(theme)
        _uiState.update { it.copy(selectedTheme = theme) }
    }

    fun setWordColorPalette(palette: WordColorPalette) {
        preferences?.saveWordPalette(palette)
        _uiState.update { it.copy(selectedWordPalette = palette) }
    }

    fun toggleEmyAlerts() {
        val next = !_uiState.value.emyAlertsEnabled
        preferences?.saveEmyAlerts(next)
        val lang = _uiState.value.language
        val currentBundle = _uiState.value.primaryBundle
        val updatedAlerts = if (currentBundle != null) {
            SevereWeatherNotifier.evaluateAllActiveAlerts(
                bundle = currentBundle,
                units = _uiState.value.units,
                language = lang,
                emyAlertsEnabled = next,
                rainAlertsEnabled = _uiState.value.rainAlertsEnabled
            )
        } else {
            _uiState.value.activeSevereAlerts
        }
        val primaryAlert = updatedAlerts.firstOrNull()
        if (next && appContext != null && primaryAlert != null && primaryAlert.isSevereOrRainActive) {
            SevereWeatherNotifier.dispatchSystemNotificationIfPermitted(
                context = appContext,
                alert = primaryAlert,
                forceDispatch = false
            )
        }
        _uiState.update { state ->
            state.copy(
                emyAlertsEnabled = next,
                activeSevereAlert = primaryAlert,
                activeSevereAlerts = updatedAlerts,
                dismissedAlertIds = emptySet(),
                statusBanner = if (lang == AppLanguage.GREEK) {
                    if (next) "Ειδοποιήσεις ΕΜΥ ενεργές (μόνο για ακραία φαινόμενα)" else "Ειδοποιήσεις ΕΜΥ σε σίγαση"
                } else {
                    if (next) "EMY Severe Weather Alerts active (severe events only)" else "EMY alerts muted"
                }
            )
        }
    }

    fun toggleRainAlerts() {
        val next = !_uiState.value.rainAlertsEnabled
        preferences?.saveRainAlerts(next)
        val lang = _uiState.value.language
        val currentBundle = _uiState.value.primaryBundle
        val updatedAlerts = if (currentBundle != null) {
            SevereWeatherNotifier.evaluateAllActiveAlerts(
                bundle = currentBundle,
                units = _uiState.value.units,
                language = lang,
                emyAlertsEnabled = _uiState.value.emyAlertsEnabled,
                rainAlertsEnabled = next
            )
        } else {
            _uiState.value.activeSevereAlerts
        }
        val primaryAlert = updatedAlerts.firstOrNull()
        if (next && appContext != null && primaryAlert != null && primaryAlert.isSevereOrRainActive) {
            SevereWeatherNotifier.dispatchSystemNotificationIfPermitted(
                context = appContext,
                alert = primaryAlert,
                forceDispatch = false
            )
        }
        _uiState.update { state ->
            state.copy(
                rainAlertsEnabled = next,
                activeSevereAlert = primaryAlert,
                activeSevereAlerts = updatedAlerts,
                dismissedAlertIds = emptySet(),
                statusBanner = if (lang == AppLanguage.GREEK) {
                    if (next) "Ειδοποιήσεις έντονης βροχής ενεργές" else "Ειδοποιήσεις βροχής σε σίγαση"
                } else {
                    if (next) "Heavy Rain Notifications active" else "Rain alerts muted"
                }
            )
        }
    }

    fun updatePermissions(locationGranted: Boolean, notificationGranted: Boolean) {
        _uiState.update {
            if (it.isLocationPermissionGranted == locationGranted &&
                it.isNotificationPermissionGranted == notificationGranted
            ) {
                it
            } else {
                it.copy(
                    isLocationPermissionGranted = locationGranted,
                    isNotificationPermissionGranted = notificationGranted
                )
            }
        }
    }

    fun hasPromptedNotificationPermission(context: Context): Boolean {
        return (preferences ?: WeatherPreferences(context.applicationContext)).hasPromptedNotificationPermission()
    }

    fun markNotificationPermissionPrompted(context: Context) {
        (preferences ?: WeatherPreferences(context.applicationContext)).markNotificationPermissionPrompted()
    }

    fun onNotificationPermissionGranted(context: Context) {
        val appCtx = context.applicationContext ?: context
        SevereWeatherNotifier.ensureChannelsCreated(appCtx)
        WeatherBackgroundSyncScheduler.scheduleBackgroundSync(
            context = appCtx,
            intervalMs = _uiState.value.refreshInterval.intervalMs,
            forceReschedule = false
        )
        WeatherBackgroundSyncScheduler.scheduleBackgroundUpdateCheck(
            context = appCtx,
            enabled = _uiState.value.backgroundUpdateCheckEnabled,
            forceReschedule = false
        )
        _uiState.update { it.copy(isNotificationPermissionGranted = true) }
        val state = _uiState.value
        val alert = state.activeSevereAlerts.firstOrNull { it.isSevereOrRainActive }
            ?: state.activeSevereAlert?.takeIf { it.isSevereOrRainActive }
        if (alert != null) {
            hasDispatchedInitialWeatherNotification = true
            SevereWeatherNotifier.dispatchSystemNotificationIfPermitted(
                context = appCtx,
                alert = alert,
                forceDispatch = false
            )
        }
    }

    fun onNotificationPermissionDenied() {
        val lang = _uiState.value.language
        val msg = if (lang == AppLanguage.GREEK) {
            "Δεν δόθηκε άδεια ειδοποιήσεων • Ενεργοποιήστε την άδεια στις ρυθμίσεις"
        } else {
            "Notification permission not granted • Allow notifications in system settings"
        }
        _uiState.update {
            it.copy(
                isNotificationPermissionGranted = false,
                statusBanner = msg
            )
        }
    }

    fun setChartMode(mode: HourlyChartMode) {
        _uiState.update { it.copy(chartMode = mode) }
    }

    fun selectHourIndex(index: Int) {
        _uiState.update { it.copy(selectedHourIndex = index) }
    }

    fun toggleExpandedDay(index: Int) {
        _uiState.update { state ->
            state.copy(expandedDayIndex = if (state.expandedDayIndex == index) null else index)
        }
    }

    fun toggleTemperatureUnit() {
        val nextFahrenheit = !_uiState.value.units.useFahrenheit
        setUseFahrenheit(nextFahrenheit)
    }

    fun setUseFahrenheit(useFahrenheit: Boolean) {
        preferences?.saveUseFahrenheit(useFahrenheit)
        val lang = _uiState.value.language
        _uiState.update { state ->
            state.copy(
                units = state.units.copy(useFahrenheit = useFahrenheit),
                statusBanner = if (lang == AppLanguage.GREEK) {
                    if (useFahrenheit) "Μονάδα θερμοκρασίας: Fahrenheit (°F)" else "Μονάδα θερμοκρασίας: Κελσίου (°C)"
                } else {
                    if (useFahrenheit) "Temperature unit saved: Fahrenheit (°F)" else "Temperature unit saved: Celsius (°C)"
                }
            )
        }
        pushWidgetsFromCurrentState()
    }

    fun toggleWindUnit() {
        val nextMph = !_uiState.value.units.useMph
        preferences?.saveUseMph(nextMph)
        _uiState.update { state ->
            state.copy(units = state.units.copy(useMph = nextMph))
        }
        pushWidgetsFromCurrentState()
    }

    fun togglePressureUnit() {
        val nextInHg = !_uiState.value.units.useInHg
        preferences?.saveUseInHg(nextInHg)
        _uiState.update { state ->
            state.copy(units = state.units.copy(useInHg = nextInHg))
        }
        pushWidgetsFromCurrentState()
    }

    fun toggleClockFormat() {
        val next24Hour = !_uiState.value.units.use24HourClock
        preferences?.saveUse24HourClock(next24Hour)
        _uiState.update { state ->
            state.copy(units = state.units.copy(use24HourClock = next24Hour))
        }
        pushWidgetsFromCurrentState()
    }

    private fun pushWidgetsFromCurrentState() {
        val ctx = appContext ?: return
        val snapshot = _uiState.value
        val bundle = snapshot.primaryBundle ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                com.example.widget.ZephyrWidgetManager.updateAllWidgetsFromBundle(
                    context = ctx,
                    bundle = bundle,
                    units = snapshot.units,
                    language = snapshot.language
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true) }
            delay(280)
            val results = runCatching {
                repository.searchGlobalCities(query)
            }.getOrDefault(emptyList())
            _uiState.update { it.copy(searchResults = results, isSearching = false) }
        }
    }

    fun addAndSelectCity(city: SavedCityEntity) {
        viewModelScope.launch {
            val cleanName = WeatherRepository.sanitizeCityDisplayName(city.name).ifBlank { city.name }
            val candidate = city.copy(name = cleanName)

            // Check if this city already exists in savedCities (including an auto-detected GPS entry for the same city, e.g., Larissa / Λάρισα)
            val existingMatches = _uiState.value.savedCities.filter { existing ->
                WeatherRepository.areCitiesSameLocation(existing, candidate)
            }
            val primaryExisting = existingMatches.firstOrNull { it.isCurrentGps } ?: existingMatches.firstOrNull()

            // Remove any extra duplicate rows if more than one match existed
            for (extra in existingMatches) {
                if (primaryExisting != null && extra.id != primaryExisting.id) {
                    repository.deleteCity(extra.id)
                }
            }

            val saved = if (primaryExisting != null) {
                primaryExisting.copy(
                    name = cleanName,
                    regionName = candidate.regionName.ifBlank { primaryExisting.regionName },
                    countryName = candidate.countryName.ifBlank { primaryExisting.countryName },
                    elevationMeters = if (candidate.elevationMeters > 0.0) candidate.elevationMeters else primaryExisting.elevationMeters,
                    lastUpdatedEpochMs = System.currentTimeMillis()
                )
            } else {
                candidate.copy(
                    isCurrentGps = false,
                    sortOrder = _uiState.value.savedCities.size,
                    lastUpdatedEpochMs = System.currentTimeMillis()
                )
            }

            preferences?.removeDeletedCityId(saved.id)
            preferences?.removeDeletedCityId(city.id)
            preferences?.removeDeletedCityName(city.name)
            preferences?.removeDeletedCityName(cleanName)
            preferences?.saveSelectedCityId(saved.id)
            preferences?.markInitialGpsSetupCompleted()

            repository.saveCity(saved)
            val instantBundle = repository.buildInstantPreviewBundle(saved, _uiState.value.selectedProvider)
            _uiState.update { state ->
                val updatedList = state.savedCities
                    .filterNot { WeatherRepository.areCitiesSameLocation(it, saved) && it.id != saved.id }
                    .let { list ->
                        if (list.any { it.id == saved.id }) {
                            list.map { if (it.id == saved.id) saved else it }
                        } else {
                            list + saved
                        }
                    }
                state.copy(
                    loadingState = LoadingState.Success(instantBundle),
                    primaryBundle = instantBundle,
                    savedCities = updatedList,
                    searchQuery = "",
                    searchResults = emptyList(),
                    selectedCityId = saved.id,
                    isLocationSetupOpen = false,
                    isLocatingGps = false,
                    activeTab = WeatherNavTab.FORECAST,
                    isRefreshing = false
                )
            }
            activeWeatherLoadJob?.cancel()
            activeWeatherLoadJob = viewModelScope.launch {
                loadWeatherForCity(saved)
            }
        }
    }

    fun sendFeedbackEmail(
        context: Context,
        category: String,
        rating: Int,
        message: String
    ) {
        val state = _uiState.value
        val lang = state.language
        val trimmedMessage = message.trim()
        val emailIntent = buildFeedbackEmailIntent(
            recipient = FEEDBACK_RECIPIENT_EMAIL,
            category = category,
            rating = rating,
            message = trimmedMessage,
            appVersion = CURRENT_APP_VERSION_LABEL,
            cityName = state.primaryBundle?.cityName,
            providerName = state.selectedProvider.name
        )

        val chooserTitle = if (lang == AppLanguage.GREEK) {
            "Αποστολή σχολίων μέσω Email"
        } else {
            "Send Feedback via Email"
        }

        val launched = runCatching {
            val pm = context.packageManager
            val canResolveMailto = emailIntent.resolveActivity(pm) != null
            val targetIntent = if (canResolveMailto) {
                Intent.createChooser(emailIntent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                val fallbackSend = Intent(Intent.ACTION_SEND).apply {
                    type = "message/rfc822"
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(FEEDBACK_RECIPIENT_EMAIL))
                    putExtra(Intent.EXTRA_SUBJECT, emailIntent.getStringExtra(Intent.EXTRA_SUBJECT))
                    putExtra(Intent.EXTRA_TEXT, emailIntent.getStringExtra(Intent.EXTRA_TEXT))
                }
                if (fallbackSend.resolveActivity(pm) != null) {
                    Intent.createChooser(fallbackSend, chooserTitle).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                } else {
                    null
                }
            }
            if (targetIntent != null) {
                context.startActivity(targetIntent)
                true
            } else {
                false
            }
        }.getOrDefault(false)

        val banner = if (launched) {
            if (lang == AppLanguage.GREEK) {
                "Άνοιγμα email προς $FEEDBACK_RECIPIENT_EMAIL ($category • $rating/5 ★)"
            } else {
                "Opening email to $FEEDBACK_RECIPIENT_EMAIL ($category • $rating/5 ★)"
            }
        } else {
            runCatching {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clipText = buildString {
                    appendLine("To: $FEEDBACK_RECIPIENT_EMAIL")
                    appendLine("Subject: ${emailIntent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()}")
                    appendLine()
                    append(emailIntent.getStringExtra(Intent.EXTRA_TEXT).orEmpty())
                }
                clipboard?.setPrimaryClip(ClipData.newPlainText("Zephyr Feedback", clipText))
            }
            if (lang == AppLanguage.GREEK) {
                "Δεν βρέθηκε εφαρμογή email. Αντιγράφηκε για αποστολή στο $FEEDBACK_RECIPIENT_EMAIL"
            } else {
                "No email app found. Copied feedback to send to $FEEDBACK_RECIPIENT_EMAIL"
            }
        }
        _uiState.update { it.copy(statusBanner = banner) }
    }

    fun updateGitHubRepoSlug(slug: String) {
        val cleaned = slug.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .trim('/')
            .ifBlank { WeatherPreferences.DEFAULT_GITHUB_REPO_SLUG }
        if (!cleaned.contains("/")) return
        preferences?.saveGitHubRepoSlug(cleaned)
        _uiState.update {
            it.copy(
                githubRepoSlug = cleaned,
                latestReleaseDownloadUrl = "https://github.com/$cleaned/releases/latest",
                latestReleasePageUrl = "https://github.com/$cleaned/releases/latest"
            )
        }
    }

    fun openGitHubReleaseDownload(context: Context, directApk: Boolean = true) {
        val state = _uiState.value
        val lang = state.language
        val repoSlug = state.githubRepoSlug.ifBlank { WeatherPreferences.DEFAULT_GITHUB_REPO_SLUG }

        if (!directApk) {
            val pageUrl = state.latestReleasePageUrl.ifBlank {
                "https://github.com/$repoSlug/releases/latest"
            }
            runCatching {
                val viewIntent = Intent(Intent.ACTION_VIEW, pageUrl.toUri()).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(viewIntent)
            }
            val pageMsg = if (lang == AppLanguage.GREEK) {
                "Άνοιγμα σελίδας GitHub Releases…"
            } else {
                "Opening GitHub Releases page…"
            }
            _uiState.update { it.copy(statusBanner = pageMsg) }
            return
        }

        val initialTargetName = state.latestReleaseDownloadUrl
            .substringAfterLast('/')
            .takeIf { it.endsWith(".apk", ignoreCase = true) }
            ?: CURRENT_APK_FILENAME
        val startingMsg = if (lang == AppLanguage.GREEK) {
            "⬇ Έναρξη λήψης $initialTargetName…"
        } else {
            "⬇ Starting download of $initialTargetName…"
        }
        _uiState.update {
            it.copy(
                statusBanner = startingMsg,
                lastUpdateCheckStatus = startingMsg
            )
        }

        viewModelScope.launch {
            val slugParts = repoSlug.split("/").filter { it.isNotBlank() }
            val owner = slugParts.getOrNull(0) ?: "JimKapsalis"
            val repo = slugParts.getOrNull(1) ?: "Zephyr-Weather"

            // Resolve the newest release and APK asset URL from GitHub Releases
            val resolvedInfo = withTimeoutOrNull(4_200L) {
                withContext(Dispatchers.IO) {
                    val all = runCatching {
                        NetworkModule.geoLocationLookupService.getAllGitHubReleases(owner = owner, repo = repo)
                    }.getOrNull()
                    val list = if (!all.isNullOrEmpty()) {
                        all
                    } else {
                        runCatching {
                            listOf(NetworkModule.geoLocationLookupService.getLatestGitHubRelease(owner = owner, repo = repo))
                        }.getOrDefault(emptyList())
                    }
                    resolveBestGitHubRelease(
                        releases = list,
                        owner = owner,
                        repo = repo,
                        fallbackDownloadFloor = _uiState.value.totalApkDownloads
                    )
                }
            }

            val fallbackPageUrl = resolvedInfo?.pageUrl?.takeIf { it.isNotBlank() }
                ?: "https://github.com/$owner/$repo/releases/latest"
            val downloadUrl = resolvedInfo?.downloadUrl?.takeIf { it.isNotBlank() }
                ?: state.latestReleaseDownloadUrl.takeIf { it.isNotBlank() }
                ?: fallbackPageUrl
            val isDirectApkUrl = downloadUrl
                .substringBefore('?')
                .substringBefore('#')
                .endsWith(".apk", ignoreCase = true)
            val rawFileName = resolvedInfo?.apkFileName
                ?: downloadUrl.substringAfterLast('/').takeIf { it.endsWith(".apk", ignoreCase = true) }
                ?: CURRENT_APK_FILENAME
            val fileName = sanitizeApkFileName(rawFileName)

            var enqueuedViaDownloadManager = false
            if (isDirectApkUrl) {
                runCatching {
                    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? android.app.DownloadManager
                    if (dm != null) {
                        val baseRequest = android.app.DownloadManager.Request(downloadUrl.toUri())
                            .setTitle(fileName)
                            .setDescription("Zephyr Weather Official Android Package ($fileName)")
                            .setMimeType("application/vnd.android.package-archive")
                            .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setAllowedOverMetered(true)
                            .setAllowedOverRoaming(true)

                        val downloadId = runCatching {
                            baseRequest.setDestinationInExternalPublicDir(
                                android.os.Environment.DIRECTORY_DOWNLOADS,
                                fileName
                            )
                            dm.enqueue(baseRequest)
                        }.getOrElse {
                            // Fallback to app-specific external downloads dir if public dir throws on restricted storage
                            val fallbackReq = android.app.DownloadManager.Request(downloadUrl.toUri())
                                .setTitle(fileName)
                                .setDescription("Zephyr Weather Official Android Package ($fileName)")
                                .setMimeType("application/vnd.android.package-archive")
                                .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                .setAllowedOverMetered(true)
                                .setAllowedOverRoaming(true)
                                .setDestinationInExternalFilesDir(
                                    context,
                                    android.os.Environment.DIRECTORY_DOWNLOADS,
                                    fileName
                                )
                            dm.enqueue(fallbackReq)
                        }
                        if (downloadId > 0L) {
                            enqueuedViaDownloadManager = true
                        }
                    }
                }
            }

            // If DownloadManager could not enqueue or the resolved URL is the releases page, open via ACTION_VIEW
            if (!enqueuedViaDownloadManager) {
                runCatching {
                    val viewIntent = Intent(Intent.ACTION_VIEW, downloadUrl.toUri()).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(viewIntent)
                }
            }

            val doneMsg = if (lang == AppLanguage.GREEK) {
                when {
                    enqueuedViaDownloadManager -> "✓ Η λήψη $fileName ξεκίνησε στις Λήψεις (Downloads)!"
                    isDirectApkUrl -> "⬇ Λήψη $fileName από το GitHub Releases…"
                    else -> "Άνοιγμα τελευταίας έκδοσης στο GitHub Releases…"
                }
            } else {
                when {
                    enqueuedViaDownloadManager -> "✓ Downloading $fileName to your Downloads folder!"
                    isDirectApkUrl -> "⬇ Downloading $fileName from GitHub Releases…"
                    else -> "Opening latest release on GitHub Releases…"
                }
            }
            _uiState.update { current ->
                current.copy(
                    latestReleaseTag = resolvedInfo?.versionTag ?: current.latestReleaseTag,
                    latestReleaseDownloadUrl = downloadUrl,
                    latestReleasePageUrl = resolvedInfo?.pageUrl ?: current.latestReleasePageUrl,
                    totalApkDownloads = resolvedInfo?.totalDownloads ?: current.totalApkDownloads,
                    lastUpdateCheckStatus = doneMsg,
                    statusBanner = doneMsg
                )
            }
        }
    }

    fun checkForAppAndWeatherUpdates(context: Context) {
        if (_uiState.value.isCheckingUpdates) return
        val lang = _uiState.value.language
        val repoSlug = _uiState.value.githubRepoSlug.ifBlank { WeatherPreferences.DEFAULT_GITHUB_REPO_SLUG }
        val checkingMsg = if (lang == AppLanguage.GREEK) {
            "Έλεγχος GitHub Releases ($repoSlug) & ενημέρωση ζωντανής πρόγνωσης…"
        } else {
            "Checking GitHub Releases ($repoSlug) & updating live forecast…"
        }
        _uiState.update {
            it.copy(
                isCheckingUpdates = true,
                lastUpdateCheckStatus = checkingMsg,
                statusBanner = checkingMsg
            )
        }
        viewModelScope.launch {
            var remoteTag: String? = null
            var remoteDownloadUrl: String? = null
            var remotePageUrl: String? = null
            var remoteNotes: String? = null
            var hasNewerRelease = false
            var resolvedTotalDownloads = _uiState.value.totalApkDownloads
            var checkErrorKind: GitHubCheckErrorKind? = null
            var checkErrorCode: Int? = null

            runCatching {
                val appCtx = context.applicationContext ?: context
                // 1. Check GitHub Releases API for latest tag and APK asset across all releases
                val slugParts = repoSlug.split("/").filter { it.isNotBlank() }
                val owner = slugParts.getOrNull(0) ?: "JimKapsalis"
                val repo = slugParts.getOrNull(1) ?: "Zephyr-Weather"

                var fetchError: Throwable? = null
                val allReleases = withTimeoutOrNull(7_000L) {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            NetworkModule.geoLocationLookupService.getAllGitHubReleases(
                                owner = owner,
                                repo = repo
                            )
                        }.onFailure { fetchError = it }.getOrNull()
                    }
                }
                val fallbackRelease = if (allReleases.isNullOrEmpty()) {
                    withTimeoutOrNull(6_000L) {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                NetworkModule.geoLocationLookupService.getLatestGitHubRelease(
                                    owner = owner,
                                    repo = repo
                                )
                            }.onFailure { if (fetchError == null) fetchError = it }.getOrNull()
                        }
                    }
                } else null

                val releaseList = when {
                    !allReleases.isNullOrEmpty() -> allReleases
                    fallbackRelease != null -> listOf(fallbackRelease)
                    else -> emptyList()
                }

                val resolvedInfo = resolveBestGitHubRelease(
                    releases = releaseList,
                    owner = owner,
                    repo = repo,
                    fallbackDownloadFloor = resolvedTotalDownloads
                )

                if (resolvedInfo == null) {
                    val err = fetchError
                    when (err) {
                        is retrofit2.HttpException -> {
                            checkErrorCode = err.code()
                            checkErrorKind = if (err.code() == 403 || err.code() == 429) {
                                GitHubCheckErrorKind.RATE_LIMITED
                            } else if (err.code() == 404) {
                                GitHubCheckErrorKind.NOT_FOUND
                            } else {
                                GitHubCheckErrorKind.HTTP_ERROR
                            }
                        }
                        null -> {
                            checkErrorKind = if (allReleases == null && fallbackRelease == null) {
                                GitHubCheckErrorKind.NETWORK_ERROR
                            } else {
                                GitHubCheckErrorKind.NO_PUBLISHED_RELEASES
                            }
                        }
                        else -> {
                            checkErrorKind = GitHubCheckErrorKind.NETWORK_ERROR
                        }
                    }
                } else {
                    remoteTag = resolvedInfo.versionTag
                    remoteDownloadUrl = resolvedInfo.downloadUrl
                    remotePageUrl = resolvedInfo.pageUrl
                    remoteNotes = resolvedInfo.releaseNotes
                    resolvedTotalDownloads = resolvedInfo.totalDownloads
                    hasNewerRelease = isRemoteVersionNewer(resolvedInfo.versionTag, CURRENT_APP_VERSION_TAG)
                    val checkedAt = System.currentTimeMillis()
                    preferences?.saveLastGitHubSyncEpochMs(checkedAt)
                    preferences?.saveCachedGitHubUpdateInfo(
                        CachedGitHubUpdateInfo(
                            versionTag = resolvedInfo.versionTag,
                            downloadUrl = resolvedInfo.downloadUrl,
                            pageUrl = resolvedInfo.pageUrl,
                            releaseNotes = resolvedInfo.releaseNotes,
                            totalDownloads = resolvedInfo.totalDownloads,
                            checkedAtEpochMs = checkedAt
                        )
                    )
                }

                // 2. Sync village & elevation database
                val updatedCities = repository.ensureDefaultCitiesSeeded(preferences)
                // 3. Ensure Doze-safe background sync & background updater are registered without resetting timer
                WeatherBackgroundSyncScheduler.scheduleBackgroundSync(
                    context = appCtx,
                    intervalMs = _uiState.value.refreshInterval.intervalMs,
                    forceReschedule = false
                )
                WeatherBackgroundSyncScheduler.scheduleBackgroundUpdateCheck(
                    context = appCtx,
                    enabled = _uiState.value.backgroundUpdateCheckEnabled,
                    forceReschedule = false
                )
                // 4. Refresh active city with 4-model ensemble
                val activeCity = updatedCities.find { it.id == _uiState.value.selectedCityId }
                    ?: updatedCities.firstOrNull()
                if (activeCity != null) {
                    loadWeatherForCity(activeCity, forceRefresh = true, showRefreshConfirmation = false)
                } else {
                    delay(450)
                }
            }

            val currentLang = _uiState.value.language
            val fetchedRemoteTag = remoteTag
            val isRemoteSameOrNewer = fetchedRemoteTag != null && (
                hasNewerRelease || fetchedRemoteTag.equals(CURRENT_APP_VERSION_TAG, ignoreCase = true)
            )
            val resolvedTag = if (isRemoteSameOrNewer) fetchedRemoteTag else CURRENT_APP_VERSION_TAG
            val doneStatus = formatGitHubUpdateCheckStatus(
                currentTag = CURRENT_APP_VERSION_TAG,
                resolvedTag = resolvedTag,
                totalDownloads = resolvedTotalDownloads,
                hasNewerRelease = hasNewerRelease,
                remoteResolved = fetchedRemoteTag != null,
                errorKind = checkErrorKind,
                errorCode = checkErrorCode,
                isGreek = currentLang == AppLanguage.GREEK
            )
            val checkedNow = System.currentTimeMillis()
            _uiState.update { state ->
                state.copy(
                    isCheckingUpdates = false,
                    lastUpdateCheckStatus = doneStatus,
                    statusBanner = doneStatus,
                    latestReleaseTag = resolvedTag,
                    latestReleaseDownloadUrl = remoteDownloadUrl
                        ?: "https://github.com/${state.githubRepoSlug}/releases/latest",
                    latestReleasePageUrl = remotePageUrl
                        ?: "https://github.com/${state.githubRepoSlug}/releases/latest",
                    latestReleaseNotes = if (isRemoteSameOrNewer) remoteNotes else null,
                    isNewGitHubReleaseAvailable = hasNewerRelease,
                    totalApkDownloads = resolvedTotalDownloads,
                    lastBackgroundUpdateCheckEpochMs = checkedNow,
                    animationTriggerKey = state.animationTriggerKey + 1
                )
            }
            if (hasNewerRelease) {
                val resolvedDownload = remoteDownloadUrl
                    ?: "https://github.com/${_uiState.value.githubRepoSlug}/releases/latest"
                SevereWeatherNotifier.dispatchAppUpdateNotificationIfPermitted(
                    context = context.applicationContext,
                    remoteVersionTag = resolvedTag,
                    downloadUrl = resolvedDownload,
                    releaseNotes = remoteNotes,
                    language = currentLang,
                    forceDispatch = true
                )
            }
        }
    }

    fun toggleBackgroundUpdateCheck(enabled: Boolean) {
        preferences?.saveBackgroundUpdateCheckEnabled(enabled)
        appContext?.let { ctx ->
            WeatherBackgroundSyncScheduler.scheduleBackgroundUpdateCheck(
                context = ctx,
                enabled = enabled,
                forceReschedule = true
            )
        }
        val isGreek = _uiState.value.language == AppLanguage.GREEK
        _uiState.update {
            it.copy(
                backgroundUpdateCheckEnabled = enabled,
                statusBanner = if (enabled) {
                    if (isGreek) "Αυτόματος έλεγχος ενημερώσεων στο παρασκήνιο ενεργός (κάθε 6 ώρες)"
                    else "Background update search enabled (checks every 6h)"
                } else {
                    if (isGreek) "Ο έλεγχος ενημερώσεων στο παρασκήνιο τέθηκε σε παύση"
                    else "Background update search paused"
                }
            )
        }
    }

    fun openWhatsNewDialog() {
        _uiState.update {
            it.copy(
                showWhatsNewDialog = true,
                showUpcomingReleaseChangelogDialog = false
            )
        }
    }

    fun dismissWhatsNewDialog() {
        preferences?.saveLastSeenAppVersionCode(CURRENT_APP_BUILD_NUMBER)
        _uiState.update { it.copy(showWhatsNewDialog = false) }
    }

    fun openUpcomingReleaseChangelogDialog() {
        _uiState.update { it.copy(showUpcomingReleaseChangelogDialog = true) }
    }

    fun dismissUpcomingReleaseChangelogDialog() {
        _uiState.update { it.copy(showUpcomingReleaseChangelogDialog = false) }
    }

    fun openDiscordServer(context: Context) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DISCORD_SERVER_INVITE_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun openDiscordFromNotice(context: Context) {
        preferences?.markFeedbackNoticeSeen()
        _uiState.update {
            it.copy(
                showWhatsNewDialog = false,
                showFeedbackNoticeDialog = false
            )
        }
        openDiscordServer(context)
    }

    fun openFeedbackFromNotice() {
        preferences?.markFeedbackNoticeSeen()
        _uiState.update {
            it.copy(
                showWhatsNewDialog = false,
                showFeedbackNoticeDialog = false,
                activeTab = WeatherNavTab.SETTINGS,
                scrollToFeedbackPending = true
            )
        }
    }

    fun dismissFeedbackNoticeDialog() {
        preferences?.markFeedbackNoticeSeen()
        _uiState.update { it.copy(showFeedbackNoticeDialog = false) }
    }

    fun clearFeedbackScrollPending() {
        _uiState.update { it.copy(scrollToFeedbackPending = false) }
    }

    fun togglePinCity(city: SavedCityEntity) {
        viewModelScope.launch {
            repository.togglePinCity(city)
        }
    }

    fun removeCity(city: SavedCityEntity) {
        viewModelScope.launch {
            preferences?.addDeletedCityId(city.id)
            preferences?.addDeletedCityName(city.name)
            val isGreekAthens = city.id == 2643710L || (
                (city.name.equals("Athens", ignoreCase = true) || city.name.equals("Αθήνα", ignoreCase = true)) &&
                    WeatherRepository.isGreeceLocation(city.countryName, city.latitude, city.longitude)
                )
            if (isGreekAthens) {
                preferences?.addDeletedCityId(2643710L)
                preferences?.addDeletedCityName("Athens")
                preferences?.addDeletedCityName("Αθήνα")
            }
            if (_uiState.value.selectedCityId == city.id) {
                activeWeatherLoadJob?.cancel()
            }
            repository.deleteCity(city.id)
            repository.clearCityDiskCache(city.id)
            val remaining = _uiState.value.savedCities.filter { it.id != city.id }
            if (remaining.isEmpty()) {
                preferences?.saveSelectedCityId(-1L)
                _uiState.update {
                    it.copy(
                        savedCities = emptyList(),
                        selectedCityId = -1L,
                        primaryBundle = null,
                        loadingState = LoadingState.Loading,
                        isRefreshing = false,
                        isLocatingGps = false,
                        isLocationSetupOpen = true
                    )
                }
            } else if (_uiState.value.selectedCityId == city.id) {
                val nextCity = remaining.first()
                selectCity(nextCity, switchToForecastTab = false)
            } else {
                _uiState.update { it.copy(savedCities = remaining) }
            }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    /**
     * Automatically detects the user's location via Android Location Services ONLY on initial setup
     * when no city is saved yet. If the user already has a saved city, loads it directly without re-running GPS setup.
     */
    fun autoDetectLocationOnLoad(context: Context, hasLocationPermission: Boolean) {
        _uiState.update {
            it.copy(isLocationPermissionGranted = hasLocationPermission)
        }
        if (hasAutoDetectedOnLoad) return
        hasAutoDetectedOnLoad = true

        viewModelScope.launch(Dispatchers.IO) {
            initialSeedJob?.join()
            val saved = _uiState.value.savedCities.ifEmpty {
                repository.ensureDefaultCitiesSeeded(preferences)
            }
            if (saved.isNotEmpty()) {
                preferences?.markInitialGpsSetupCompleted()
                val activeCity = saved.find { it.id == _uiState.value.selectedCityId }
                    ?: saved.first()
                if (_uiState.value.primaryBundle == null) {
                    val diskBundle = repository.loadCachedBundleFromDisk(activeCity, _uiState.value.selectedProvider)
                    val openingBundle = diskBundle ?: repository.buildInstantPreviewBundle(activeCity, _uiState.value.selectedProvider)
                    _uiState.update {
                        it.copy(
                            loadingState = LoadingState.Success(openingBundle),
                            primaryBundle = openingBundle,
                            savedCities = saved,
                            selectedCityId = activeCity.id,
                            isInitialDbLoaded = true,
                            isLocationSetupOpen = false,
                            isLocatingGps = false
                        )
                    }
                    val nowMs = System.currentTimeMillis()
                    val freshnessMs = _uiState.value.refreshInterval.intervalMs.coerceAtLeast(5 * 60 * 1000L)
                    val isDiskFresh = diskBundle != null &&
                        diskBundle.isLiveNetwork &&
                        !hasActiveBundleDayRolledOver(diskBundle) &&
                        (nowMs - diskBundle.fetchedAtEpochMs) < freshnessMs
                    if (!isDiskFresh) {
                        delay(350L)
                        loadWeatherForCity(activeCity)
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isInitialDbLoaded = true,
                            isLocationSetupOpen = false,
                            isLocatingGps = false
                        )
                    }
                }
                return@launch
            }

            val alreadyCompletedInitialSetup = preferences?.hasCompletedInitialGpsSetup() == true
            preferences?.markInitialGpsSetupCompleted()
            if (hasLocationPermission && !alreadyCompletedInitialSetup) {
                detectGpsLocation(context)
            } else {
                _uiState.update {
                    it.copy(
                        isInitialDbLoaded = true,
                        isLocatingGps = false,
                        isLocationSetupOpen = true
                    )
                }
            }
        }
    }

    private fun hasLocationPermission(context: Context): Boolean {
        return runCatching {
            val fine = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            fine || coarse
        }.getOrDefault(false)
    }

    fun onFusedLocationSearchStarted() {
        val lang = _uiState.value.language
        hasAutoDetectedOnLoad = true
        preferences?.markInitialGpsSetupCompleted()
        _uiState.update { state ->
            if (state.primaryBundle == null) {
                state.copy(
                    loadingState = LoadingState.Loading,
                    isLocationPermissionGranted = true,
                    isLocatingGps = true,
                    statusBanner = null
                )
            } else {
                state.copy(
                    isLocationPermissionGranted = true,
                    isLocatingGps = true,
                    statusBanner = if (lang == AppLanguage.GREEK) {
                        "Εντοπισμός συντεταγμένων GPS…"
                    } else {
                        "Fetching GPS coordinates…"
                    }
                )
            }
        }
    }

    fun onGpsCoordinatesResolved(
        context: Context,
        latitude: Double,
        longitude: Double,
        altitude: Double = 0.0,
        shouldRefineInBackground: Boolean = false
    ) {
        val appCtx = context.applicationContext ?: context
        hasAutoDetectedOnLoad = true
        preferences?.markInitialGpsSetupCompleted()
        gpsLocateJob?.cancel()
        gpsLocateJob = viewModelScope.launch {
            runCatching {
                applyResolvedCoordinates(
                    context = appCtx,
                    lat = latitude,
                    lon = longitude,
                    altitude = altitude
                )
                if (shouldRefineInBackground) {
                    launch {
                        refineStaleLocationSilently(appCtx, latitude, longitude)
                    }
                }
            }.onFailure {
                detectGpsLocation(appCtx)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun refineStaleLocationSilently(
        context: Context,
        initialLat: Double,
        initialLon: Double
    ) {
        if (!hasLocationPermission(context)) return
        val fresh = requestLiveFixRace(
            context = context,
            timeoutMs = 3500L,
            includeFusedLast = false
        ) ?: return
        val distMeters = FloatArray(1)
        Location.distanceBetween(initialLat, initialLon, fresh.latitude, fresh.longitude, distMeters)
        if (distMeters[0] > 2500f) {
            runCatching {
                applyResolvedCoordinates(
                    context = context,
                    lat = fresh.latitude,
                    lon = fresh.longitude,
                    altitude = fresh.altitude
                )
            }
        }
    }

    fun onLocationPermissionDenied() {
        val lang = _uiState.value.language
        hasAutoDetectedOnLoad = true
        preferences?.markInitialGpsSetupCompleted()
        gpsLocateJob?.cancel()
        val msg = if (lang == AppLanguage.GREEK) {
            "Δεν δόθηκε άδεια τοποθεσίας GPS • Παρακαλώ δώστε άδεια ή επιλέξτε πόλη χειροκίνητα"
        } else {
            "GPS location permission not granted • Please allow permission or select a city manually"
        }
        _uiState.update { state ->
            state.copy(
                isLocationPermissionGranted = false,
                isLocatingGps = false,
                isRefreshing = false,
                isLocationSetupOpen = state.primaryBundle == null,
                statusBanner = msg
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun detectGpsLocation(context: Context) {
        val appCtx = context.applicationContext ?: context
        val lang = _uiState.value.language
        val permitted = hasLocationPermission(appCtx)
        if (!permitted) {
            onLocationPermissionDenied()
            return
        }
        hasAutoDetectedOnLoad = true
        preferences?.markInitialGpsSetupCompleted()
        gpsLocateJob?.cancel()
        _uiState.update { state ->
            if (state.primaryBundle == null) {
                state.copy(
                    loadingState = LoadingState.Loading,
                    isLocationPermissionGranted = true,
                    isLocatingGps = true,
                    statusBanner = null
                )
            } else {
                state.copy(
                    isLocationPermissionGranted = true,
                    isLocatingGps = true,
                    statusBanner = if (lang == AppLanguage.GREEK) {
                        "Εντοπισμός τοποθεσίας μέσω GPS…"
                    } else {
                        "Locating via GPS Location Services…"
                    }
                )
            }
        }

        gpsLocateJob = viewModelScope.launch {
            runCatching {
                // Pre-warm IP geolocation concurrently at t=0 so indoor fallback adds ZERO extra latency
                // if GNSS/Wi-Fi hardware providers cannot acquire a lock within the fast window.
                val ipFallbackDeferred = async(Dispatchers.IO) {
                    withTimeoutOrNull(1800L) {
                        repository.detectCurrentCityByIp(lang.code)
                    }?.takeIf {
                        !isDefaultEmulatorMockCoords(it.latitude, it.longitude)
                    }
                }

                val deviceLocation = if (permitted) {
                    resolveBestDeviceLocation(appCtx)
                } else {
                    null
                }

                if (deviceLocation != null && !isDefaultEmulatorMockCoords(deviceLocation.latitude, deviceLocation.longitude)) {
                    ipFallbackDeferred.cancel()
                    val fixAgeMs = System.currentTimeMillis() - deviceLocation.time
                    applyResolvedCoordinates(
                        context = appCtx,
                        lat = deviceLocation.latitude,
                        lon = deviceLocation.longitude,
                        altitude = deviceLocation.altitude
                    )
                    if (fixAgeMs > 10 * 60 * 1000L) {
                        launch {
                            refineStaleLocationSilently(appCtx, deviceLocation.latitude, deviceLocation.longitude)
                        }
                    }
                    return@runCatching
                }

                // Fallback: Use the already-warmed network IP geolocation immediately without waiting another 2+ seconds.
                val ipDetectedCity = ipFallbackDeferred.await()

                if (ipDetectedCity != null) {
                    applyResolvedCoordinates(
                        context = appCtx,
                        lat = ipDetectedCity.latitude,
                        lon = ipDetectedCity.longitude,
                        altitude = ipDetectedCity.elevationMeters
                    )
                    return@runCatching
                }

                // Do NOT force Larissa or Athens when GPS cannot resolve a real fix.
                // Let the user keep their existing saved city or search for any town/village on their own.
                val noSignalMsg = if (lang == AppLanguage.GREEK) {
                    "Δεν βρέθηκε σήμα GPS • Ενεργοποιήστε την Τοποθεσία ή αναζητήστε την πόλη/χωριό σας"
                } else {
                    "GPS signal unavailable • Turn on Location Services or search for your city/village"
                }
                val existingCity = _uiState.value.savedCities.find { it.id == _uiState.value.selectedCityId }
                    ?: _uiState.value.savedCities.firstOrNull()
                if (existingCity != null && _uiState.value.primaryBundle == null) {
                    loadWeatherForCity(existingCity)
                    _uiState.update { it.copy(statusBanner = noSignalMsg, isLocatingGps = false) }
                } else {
                    _uiState.update { state ->
                        state.copy(
                            isLocatingGps = false,
                            isRefreshing = false,
                            isLocationSetupOpen = state.primaryBundle == null,
                            statusBanner = noSignalMsg
                        )
                    }
                }
            }.onFailure {
                val noSignalMsg = if (lang == AppLanguage.GREEK) {
                    "Αδυναμία εντοπισμού GPS • Αναζητήστε την πόλη ή το χωριό σας"
                } else {
                    "Unable to get GPS fix • Search for your city or village"
                }
                _uiState.update { state ->
                    state.copy(
                        isLocatingGps = false,
                        isRefreshing = false,
                        isLocationSetupOpen = state.primaryBundle == null,
                        statusBanner = noSignalMsg
                    )
                }
            }
        }
    }

    private fun isDefaultEmulatorMockCoords(lat: Double, lon: Double): Boolean {
        val isEmulator = Build.FINGERPRINT.contains("generic", ignoreCase = true) ||
            Build.FINGERPRINT.contains("emulator", ignoreCase = true) ||
            Build.MODEL.contains("sdk", ignoreCase = true) ||
            Build.MODEL.contains("Emulator", ignoreCase = true) ||
            Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
            Build.HARDWARE.contains("goldfish", ignoreCase = true)
        val isUsCountryCentroidMock = lat in 37.45..37.90 && lon in -98.35..-97.30
        val isGoogleplexMock = isEmulator && lat in 37.41..37.44 && lon in -122.10..-122.07
        val isZeroIsland = kotlin.math.abs(lat) < 0.01 && kotlin.math.abs(lon) < 0.01
        return isUsCountryCentroidMock || isGoogleplexMock || isZeroIsland
    }

    private fun hasFineLocationPermission(context: Context): Boolean {
        return runCatching {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveBestDeviceLocation(context: Context): Location? {
        val hasFine = hasFineLocationPermission(context)
        val locManager = runCatching {
            context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        }.getOrNull()

        // 1. Instant synchronous check of Android LocationManager lastKnownLocation (< 2ms).
        // Accept fixes up to 24h old for zero-wait UI; stale fixes (>10m) refine silently in background.
        val managerLast = runCatching {
            if (locManager == null) return@runCatching null
            val providers = buildList {
                if (hasFine) {
                    add(LocationManager.GPS_PROVIDER)
                    add(LocationManager.PASSIVE_PROVIDER)
                }
                add(LocationManager.NETWORK_PROVIDER)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    add(LocationManager.FUSED_PROVIDER)
                }
            }
            providers.mapNotNull { provider ->
                runCatching { locManager.getLastKnownLocation(provider) }.getOrNull()
            }.filter { !isDefaultEmulatorMockCoords(it.latitude, it.longitude) }
                .maxByOrNull { it.time }
        }.getOrNull()

        if (managerLast != null && (System.currentTimeMillis() - managerLast.time) < 24 * 60 * 60 * 1000L) {
            return managerLast
        }

        // 2. Race Fused lastLocation (~15ms), Fused Balanced (Wi-Fi/cell ~200ms), Fused High Accuracy,
        // and Android LocationManager simultaneously in one tight 1400ms window — fastest valid fix wins!
        val fastestFix = requestLiveFixRace(
            context = context,
            timeoutMs = 1400L,
            includeFusedLast = true
        )
        return fastestFix ?: managerLast
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestLiveFixRace(
        context: Context,
        timeoutMs: Long,
        includeFusedLast: Boolean
    ): Location? {
        val hasFine = hasFineLocationPermission(context)
        val fusedClient = runCatching { LocationServices.getFusedLocationProviderClient(context) }.getOrNull()
        val locManager = runCatching {
            context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        }.getOrNull()

        return withTimeoutOrNull(timeoutMs) {
            coroutineScope {
                val firstValidFix = CompletableDeferred<Location?>()
                val sourceCount = if (includeFusedLast) 4 else 3
                val remainingSources = java.util.concurrent.atomic.AtomicInteger(sourceCount)

                fun onCandidateLocation(loc: Location?) {
                    val valid = loc?.takeIf { !isDefaultEmulatorMockCoords(it.latitude, it.longitude) }
                    if (valid != null) {
                        firstValidFix.complete(valid)
                    } else if (remainingSources.decrementAndGet() <= 0) {
                        firstValidFix.complete(null)
                    }
                }

                val fusedLastJob = if (includeFusedLast) {
                    launch {
                        if (fusedClient == null) {
                            onCandidateLocation(null)
                            return@launch
                        }
                        val loc = suspendCancellableCoroutine<Location?> { cont ->
                            val resumed = AtomicBoolean(false)
                            fun safeResume(value: Location?) {
                                if (resumed.compareAndSet(false, true) && cont.isActive) {
                                    cont.resume(value)
                                }
                            }
                            runCatching {
                                fusedClient.lastLocation
                                    .addOnSuccessListener { safeResume(it) }
                                    .addOnFailureListener { safeResume(null) }
                                    .addOnCanceledListener { safeResume(null) }
                            }.onFailure {
                                safeResume(null)
                            }
                        }
                        onCandidateLocation(loc)
                    }
                } else {
                    null
                }

                val balancedJob = launch {
                    if (fusedClient == null) {
                        onCandidateLocation(null)
                        return@launch
                    }
                    val tokenSource = CancellationTokenSource()
                    try {
                        val loc = suspendCancellableCoroutine<Location?> { cont ->
                            val resumed = AtomicBoolean(false)
                            fun safeResume(value: Location?) {
                                if (resumed.compareAndSet(false, true) && cont.isActive) {
                                    cont.resume(value)
                                }
                            }
                            cont.invokeOnCancellation { runCatching { tokenSource.cancel() } }
                            runCatching {
                                fusedClient.getCurrentLocation(
                                    Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                                    tokenSource.token
                                )
                                    .addOnSuccessListener { safeResume(it) }
                                    .addOnFailureListener { safeResume(null) }
                                    .addOnCanceledListener { safeResume(null) }
                            }.onFailure {
                                safeResume(null)
                            }
                        }
                        onCandidateLocation(loc)
                    } finally {
                        runCatching { tokenSource.cancel() }
                    }
                }

                val highAccJob = launch {
                    if (fusedClient == null) {
                        onCandidateLocation(null)
                        return@launch
                    }
                    val tokenSource = CancellationTokenSource()
                    try {
                        val loc = suspendCancellableCoroutine<Location?> { cont ->
                            val resumed = AtomicBoolean(false)
                            fun safeResume(value: Location?) {
                                if (resumed.compareAndSet(false, true) && cont.isActive) {
                                    cont.resume(value)
                                }
                            }
                            cont.invokeOnCancellation { runCatching { tokenSource.cancel() } }
                            runCatching {
                                val priority = if (hasFine) {
                                    Priority.PRIORITY_HIGH_ACCURACY
                                } else {
                                    Priority.PRIORITY_BALANCED_POWER_ACCURACY
                                }
                                fusedClient.getCurrentLocation(priority, tokenSource.token)
                                    .addOnSuccessListener { safeResume(it) }
                                    .addOnFailureListener { safeResume(null) }
                                    .addOnCanceledListener { safeResume(null) }
                            }.onFailure {
                                safeResume(null)
                            }
                        }
                        onCandidateLocation(loc)
                    } finally {
                        runCatching { tokenSource.cancel() }
                    }
                }

                val managerLiveJob = launch {
                    val loc = requestFreshFixFromLocationManager(context, locManager, hasFine, timeoutMs - 50L)
                    onCandidateLocation(loc)
                }

                val winningLocation = runCatching { firstValidFix.await() }.getOrNull()
                fusedLastJob?.cancel()
                balancedJob.cancel()
                highAccJob.cancel()
                managerLiveJob.cancel()
                winningLocation
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFreshFixFromLocationManager(
        context: Context,
        locManager: LocationManager?,
        hasFinePermission: Boolean,
        timeoutMs: Long = 1350L
    ): Location? {
        if (locManager == null) return null
        val cancellationSignals = java.util.concurrent.CopyOnWriteArrayList<android.os.CancellationSignal>()
        var activeListener: LocationListener? = null
        val executorContext = appContext ?: context.applicationContext ?: context
        return try {
            withTimeoutOrNull(timeoutMs.coerceAtLeast(400L)) {
                suspendCancellableCoroutine { cont ->
                    val resumed = AtomicBoolean(false)
                    fun safeResume(value: Location?) {
                        if (resumed.compareAndSet(false, true) && cont.isActive) {
                            cont.resume(value)
                        }
                    }

                    val candidateProviders = buildList {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            add(LocationManager.FUSED_PROVIDER)
                        }
                        add(LocationManager.NETWORK_PROVIDER)
                        if (hasFinePermission) {
                            add(LocationManager.GPS_PROVIDER)
                        }
                    }.filter { provider ->
                        runCatching { locManager.isProviderEnabled(provider) }.getOrDefault(false)
                    }

                    if (candidateProviders.isEmpty()) {
                        safeResume(null)
                        return@suspendCancellableCoroutine
                    }

                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            if (!isDefaultEmulatorMockCoords(location.latitude, location.longitude)) {
                                runCatching { locManager.removeUpdates(this) }
                                safeResume(location)
                            }
                        }
                        @Deprecated("Deprecated in Android API")
                        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                        override fun onProviderEnabled(provider: String) {}
                        override fun onProviderDisabled(provider: String) {}
                    }
                    activeListener = listener

                    cont.invokeOnCancellation {
                        runCatching { locManager.removeUpdates(listener) }
                        cancellationSignals.forEach { sig -> runCatching { sig.cancel() } }
                    }

                    val pendingCallbacks = java.util.concurrent.atomic.AtomicInteger(0)
                    var registeredAny = false
                    for (provider in candidateProviders) {
                        if (resumed.get()) break
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            runCatching {
                                val signal = android.os.CancellationSignal()
                                cancellationSignals.add(signal)
                                pendingCallbacks.incrementAndGet()
                                locManager.getCurrentLocation(
                                    provider,
                                    signal,
                                    ContextCompat.getMainExecutor(executorContext),
                                    { loc ->
                                        if (loc != null && !isDefaultEmulatorMockCoords(loc.latitude, loc.longitude)) {
                                            runCatching { locManager.removeUpdates(listener) }
                                            cancellationSignals.forEach { sig -> runCatching { sig.cancel() } }
                                            safeResume(loc)
                                        } else if (pendingCallbacks.decrementAndGet() <= 0) {
                                            safeResume(null)
                                        }
                                    }
                                )
                                registeredAny = true
                            }.onFailure {
                                pendingCallbacks.decrementAndGet()
                            }
                        } else {
                            runCatching {
                                locManager.requestLocationUpdates(
                                    provider,
                                    1500L,
                                    5f,
                                    listener,
                                    Looper.getMainLooper()
                                )
                                registeredAny = true
                            }
                        }
                    }

                    if (!registeredAny) {
                        safeResume(null)
                    }
                }
            }
        } finally {
            activeListener?.let { listener ->
                runCatching { locManager.removeUpdates(listener) }
            }
            cancellationSignals.forEach { sig ->
                runCatching { sig.cancel() }
            }
        }
    }

    private suspend fun reverseGeocodeWithAndroidGeocoder(
        context: Context,
        lat: Double,
        lon: Double,
        locale: Locale
    ): Address? = withContext(Dispatchers.IO) {
        withTimeoutOrNull(1200L) {
            runCatching {
                val geocoder = Geocoder(context, locale)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        val resumed = AtomicBoolean(false)
                        fun safeResume(addr: Address?) {
                            if (resumed.compareAndSet(false, true) && cont.isActive) {
                                cont.resume(addr)
                            }
                        }
                        runCatching {
                            geocoder.getFromLocation(lat, lon, 1) { addresses ->
                                safeResume(addresses.firstOrNull())
                            }
                        }.onFailure {
                            safeResume(null)
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                }
            }.getOrNull()
        }
    }

    private suspend fun applyResolvedCoordinates(
        context: Context,
        lat: Double,
        lon: Double,
        altitude: Double
    ) = coroutineScope {
        val lang = _uiState.value.language
        val locale = if (lang == AppLanguage.GREEK) Locale.forLanguageTag("el-GR") else Locale.US

        // Instant <1ms in-memory lookup + parallel reverse geocoders with a strict 480ms UI gate
        // so live weather starts immediately instead of stalling 1.3s+ on slow reverse-geocoding servers.
        val nearestKnown = repository.findNearestKnownCity(lat, lon, lang.code)
        val localDeferred = async { reverseGeocodeWithAndroidGeocoder(context, lat, lon, locale) }
        val remoteDeferred = viewModelScope.async(Dispatchers.IO) {
            withTimeoutOrNull(1800L) {
                repository.reverseGeocodeCoordinates(lat, lon, lang.code)
            }
        }

        // Wait at most 480ms for either Android Geocoder or remote reverse-geocoder to reply.
        val localAddress = withTimeoutOrNull(460L) { localDeferred.await() }
        val remoteGeoFast = withTimeoutOrNull(460L) { remoteDeferred.await() }

        val fallbackName = nearestKnown?.first
            ?: if (lang == AppLanguage.GREEK) "Τρέχουσα Τοποθεσία" else "Current Location"
        val resolvedName = remoteGeoFast?.first?.let { WeatherRepository.sanitizeCityDisplayName(it) }?.takeIf { it.isNotBlank() }
            ?: localAddress?.locality?.let { WeatherRepository.sanitizeCityDisplayName(it) }?.takeIf { it.isNotBlank() }
            ?: localAddress?.subLocality?.let { WeatherRepository.sanitizeCityDisplayName(it) }?.takeIf { it.isNotBlank() }
            ?: nearestKnown?.first?.takeIf { it.isNotBlank() }
            ?: localAddress?.subAdminArea?.let { WeatherRepository.sanitizeCityDisplayName(it) }?.takeIf { it.isNotBlank() }
            ?: localAddress?.adminArea?.let { WeatherRepository.sanitizeCityDisplayName(it) }?.takeIf { it.isNotBlank() }
            ?: fallbackName
        val resolvedCountry = remoteGeoFast?.third?.takeIf { it.isNotBlank() }
            ?: localAddress?.countryName?.takeIf { it.isNotBlank() }
            ?: nearestKnown?.third?.takeIf { it.isNotBlank() }
            ?: ""
        val resolvedRegion = remoteGeoFast?.second?.let { WeatherRepository.sanitizeCityDisplayName(it) }?.takeIf { it.isNotBlank() }
            ?: localAddress?.adminArea?.let { WeatherRepository.sanitizeCityDisplayName(it) }?.takeIf { it.isNotBlank() }
            ?: nearestKnown?.second?.takeIf { it.isNotBlank() }
            ?: resolvedCountry.ifBlank { "GPS" }

        val existingCurrent = _uiState.value.primaryBundle?.current
        val canonicalId = WeatherRepository.resolveCanonicalCityId(resolvedName, lat, lon)
        val rawGpsCity = SavedCityEntity(
            id = canonicalId,
            name = resolvedName,
            regionName = resolvedRegion,
            countryName = resolvedCountry.ifBlank { resolvedRegion },
            latitude = lat,
            longitude = lon,
            elevationMeters = if (altitude > 0.0) altitude else 25.0,
            timezoneId = "auto",
            isPinned = true,
            isCurrentGps = true,
            sortOrder = -1,
            cachedTempC = existingCurrent?.tempC ?: 18.0,
            cachedHighC = existingCurrent?.highC ?: 21.0,
            cachedLowC = existingCurrent?.lowC ?: 11.0,
            cachedWeatherCode = existingCurrent?.weatherCode ?: 2,
            cachedIsDay = existingCurrent?.isDay ?: true
        )
        val (canonicalLat, canonicalLon, canonicalElev) = repository.resolveCanonicalCoordinatesAndElevation(rawGpsCity)
        val gpsCity = rawGpsCity.copy(
            latitude = canonicalLat,
            longitude = canonicalLon,
            elevationMeters = canonicalElev ?: rawGpsCity.elevationMeters
        )
        activateResolvedGpsCity(gpsCity)

        // If remote reverse geocoding didn't finish within the 460ms fast window, let it polish
        // the town/village display label seamlessly in the background without blocking weather load.
        if (remoteGeoFast == null) {
            viewModelScope.launch {
                val lateGeo = runCatching { remoteDeferred.await() }.getOrNull() ?: return@launch
                val refinedName = WeatherRepository.sanitizeCityDisplayName(lateGeo.first).takeIf { it.isNotBlank() }
                    ?: return@launch
                val refinedRegion = lateGeo.second.let { WeatherRepository.sanitizeCityDisplayName(it) }
                    .takeIf { it.isNotBlank() } ?: gpsCity.regionName
                val refinedCountry = lateGeo.third.takeIf { it.isNotBlank() } ?: gpsCity.countryName
                if (refinedName != gpsCity.name || refinedRegion != gpsCity.regionName) {
                    val latestCity = _uiState.value.savedCities.find { it.id == gpsCity.id } ?: gpsCity
                    val polishedCity = latestCity.copy(
                        name = refinedName,
                        regionName = refinedRegion,
                        countryName = refinedCountry
                    )
                    repository.saveCity(polishedCity)
                    _uiState.update { state ->
                        val updatedCities = state.savedCities.map {
                            if (it.id == polishedCity.id) it.copy(
                                name = refinedName,
                                regionName = refinedRegion,
                                countryName = refinedCountry
                            ) else it
                        }
                        val updatedBundle = if (state.primaryBundle?.cityId == polishedCity.id) {
                            state.primaryBundle.copy(
                                cityName = refinedName,
                                regionName = refinedRegion,
                                countryName = refinedCountry
                            )
                        } else {
                            state.primaryBundle
                        }
                        state.copy(
                            savedCities = updatedCities,
                            primaryBundle = updatedBundle
                        )
                    }
                }
            }
        }
    }

    private suspend fun activateResolvedGpsCity(gpsCity: SavedCityEntity) {
        preferences?.removeDeletedCityId(gpsCity.id)
        preferences?.removeDeletedCityName(gpsCity.name)
        preferences?.saveSelectedCityId(gpsCity.id)

        // Only remove true duplicates of the SAME city (e.g., if Larissa was already saved under another ID) or invalid "Dimos" rows.
        // Keep all other saved cities (such as Athens) intact, simply clearing their isCurrentGps flag!
        val currentCities = _uiState.value.savedCities
        val preservedOtherCities = mutableListOf<SavedCityEntity>()
        for (city in currentCities) {
            val isInvalidDimos = city.name.contains("Dimos", ignoreCase = true) || city.name.contains("Δήμος", ignoreCase = true)
            val isSameCity = WeatherRepository.areCitiesSameLocation(city, gpsCity)
            if (isInvalidDimos || (isSameCity && city.id != gpsCity.id)) {
                repository.deleteCity(city.id)
            } else if (!isSameCity) {
                val fixedId = if (city.id == WeatherRepository.GPS_CITY_ID) {
                    val newId = WeatherRepository.resolveCanonicalCityId(city.name, city.latitude, city.longitude)
                    repository.deleteCity(WeatherRepository.GPS_CITY_ID)
                    newId
                } else {
                    city.id
                }
                val demoted = city.copy(
                    id = fixedId,
                    isCurrentGps = false,
                    sortOrder = preservedOtherCities.size + 1
                )
                repository.saveCity(demoted)
                preservedOtherCities.add(demoted)
            }
        }

        repository.saveCity(gpsCity)
        val instantBundle = repository.buildInstantPreviewBundle(gpsCity, _uiState.value.selectedProvider)
        _uiState.update { state ->
            val updatedList = listOf(gpsCity) + preservedOtherCities
            state.copy(
                loadingState = LoadingState.Success(instantBundle),
                primaryBundle = instantBundle,
                savedCities = updatedList,
                selectedCityId = gpsCity.id,
                selectedHourIndex = 0,
                isLocatingGps = false,
                isLocationSetupOpen = false,
                isRefreshing = true
            )
        }
        activeWeatherLoadJob?.cancel()
        loadWeatherForCity(gpsCity, forceRefresh = true, showRefreshConfirmation = false)
    }

    fun refreshTownWebcams(silent: Boolean = false) {
        val state = _uiState.value
        val activeCity = state.savedCities.find { it.id == state.selectedCityId }
            ?: state.savedCities.firstOrNull()
        val targetName = state.cameraExploreCityName ?: state.primaryBundle?.cityName ?: activeCity?.name ?: return
        val targetLat = state.cameraExploreLat ?: state.primaryBundle?.latitude ?: activeCity?.latitude ?: return
        val targetLon = state.cameraExploreLon ?: state.primaryBundle?.longitude ?: activeCity?.longitude ?: return
        if (!silent) {
            com.example.util.WebcamImageLoader.clearCache()
        }
        loadWebcamsForCity(
            cityName = targetName,
            latitude = targetLat,
            longitude = targetLon,
            requestedRadiusKm = state.cameraSearchRadiusKm,
            forceRefresh = true,
            silentRefresh = silent
        )
    }

    fun selectCameraSearchRadius(radiusKm: Int) {
        val clamped = radiusKm.coerceIn(
            com.example.data.WebcamRepository.TOWN_RADIUS_KM,
            com.example.data.WebcamRepository.MAX_RADIUS_KM
        )
        _uiState.update { it.copy(cameraSearchRadiusKm = clamped) }
        val state = _uiState.value
        val targetName = state.cameraExploreCityName
            ?: state.primaryBundle?.cityName
            ?: state.savedCities.find { it.id == state.selectedCityId }?.name
            ?: return
        val targetLat = state.cameraExploreLat
            ?: state.primaryBundle?.latitude
            ?: state.savedCities.find { it.id == state.selectedCityId }?.latitude
            ?: return
        val targetLon = state.cameraExploreLon
            ?: state.primaryBundle?.longitude
            ?: state.savedCities.find { it.id == state.selectedCityId }?.longitude
            ?: return
        loadWebcamsForCity(
            cityName = targetName,
            latitude = targetLat,
            longitude = targetLon,
            requestedRadiusKm = clamped,
            forceRefresh = false
        )
    }

    fun updateCameraSearchQuery(query: String) {
        _uiState.update { it.copy(cameraSearchQuery = query) }
        cameraSearchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(cameraSearchResults = emptyList(), isSearchingCameraPlaces = false) }
            return
        }
        cameraSearchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearchingCameraPlaces = true) }
            delay(250L)
            val results = runCatching { repository.searchGlobalCities(query) }.getOrDefault(emptyList())
            _uiState.update { it.copy(cameraSearchResults = results, isSearchingCameraPlaces = false) }
        }
    }

    fun selectCameraExploreLocation(cityName: String, latitude: Double, longitude: Double) {
        val cleanName = WeatherRepository.sanitizeCityDisplayName(cityName).ifBlank { cityName }
        _uiState.update {
            it.copy(
                cameraExploreCityName = cleanName,
                cameraExploreLat = latitude,
                cameraExploreLon = longitude,
                cameraSearchQuery = "",
                cameraSearchResults = emptyList(),
                isSearchingCameraPlaces = false
            )
        }
        loadWebcamsForCity(
            cityName = cleanName,
            latitude = latitude,
            longitude = longitude,
            requestedRadiusKm = _uiState.value.cameraSearchRadiusKm,
            forceRefresh = false
        )
    }

    private fun loadWebcamsForCity(
        cityName: String,
        latitude: Double,
        longitude: Double,
        requestedRadiusKm: Int = _uiState.value.cameraSearchRadiusKm,
        forceRefresh: Boolean = false,
        silentRefresh: Boolean = false
    ) {
        val langCode = _uiState.value.language.code
        webcamLoadJob?.cancel()
        webcamLoadJob = viewModelScope.launch {
            if (!webcamRepository.isApiKeyConfigured()) {
                _uiState.update {
                    it.copy(
                        townWebcamsState = com.example.data.TownWebcamsUiState.ApiKeyNotConfigured(
                            cityName = cityName,
                            latitude = latitude,
                            longitude = longitude
                        )
                    )
                }
                return@launch
            }
            val keepExistingReady = silentRefresh && _uiState.value.townWebcamsState is com.example.data.TownWebcamsUiState.Ready
            if (!keepExistingReady) {
                _uiState.update {
                    it.copy(townWebcamsState = com.example.data.TownWebcamsUiState.Loading(cityName))
                }
            }
            val result = webcamRepository.fetchNearbyWebcams(
                cityName = cityName,
                latitude = latitude,
                longitude = longitude,
                languageCode = langCode,
                requestedRadiusKm = requestedRadiusKm,
                forceRefresh = forceRefresh
            )
            _uiState.update { state ->
                val expectedTargetName = state.cameraExploreCityName ?: state.primaryBundle?.cityName
                if (expectedTargetName != null && !expectedTargetName.equals(cityName, ignoreCase = true)) {
                    state
                } else if (keepExistingReady && result !is com.example.data.TownWebcamsUiState.Ready) {
                    // During silent 1-minute auto-refreshes, keep existing cameras visible if a transient network glitch occurs
                    state
                } else {
                    state.copy(townWebcamsState = result)
                }
            }

            // Silently verify current daytime sky conditions using 1–3 closest active outdoor webcams
            if (result is com.example.data.TownWebcamsUiState.Ready && _uiState.value.cameraExploreCityName == null) {
                val activeBundle = _uiState.value.primaryBundle
                if (activeBundle != null && activeBundle.current.isDay && activeBundle.cityName.equals(cityName, ignoreCase = true)) {
                    val isGreek = _uiState.value.language == AppLanguage.GREEK
                    val verification = com.example.util.WebcamWeatherVerifier.verifyFromWebcams(
                        cityId = activeBundle.cityId,
                        cameras = result.cameras,
                        currentWmoCode = activeBundle.current.weatherCode,
                        isDay = activeBundle.current.isDay,
                        force = forceRefresh
                    )
                    if (verification != null) {
                        val refinedBundle = com.example.util.WebcamWeatherVerifier.applyVerificationToBundle(
                            bundle = activeBundle,
                            verification = verification,
                            isGreek = isGreek
                        )
                        appContext?.let { ctx ->
                            viewModelScope.launch(Dispatchers.IO) {
                                runCatching {
                                    com.example.data.WeatherBundleDiskCache(ctx).saveBundle(refinedBundle)
                                }
                            }
                        }
                        _uiState.update { st ->
                            if (st.primaryBundle?.cityId == refinedBundle.cityId) {
                                st.copy(
                                    primaryBundle = refinedBundle,
                                    loadingState = if (st.loadingState is LoadingState.Success) {
                                        LoadingState.Success(refinedBundle)
                                    } else {
                                        st.loadingState
                                    }
                                )
                            } else {
                                st
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val FEEDBACK_RECIPIENT_EMAIL = "kapsalesdemetres11@gmail.com"
        const val DISCORD_SERVER_INVITE_URL = "https://discord.gg/KHAWxW5aq"

        fun buildFeedbackEmailIntent(
            recipient: String = FEEDBACK_RECIPIENT_EMAIL,
            category: String,
            rating: Int,
            message: String,
            appVersion: String = CURRENT_APP_VERSION_LABEL,
            cityName: String? = null,
            providerName: String? = null
        ): Intent {
            val clampedRating = rating.coerceIn(1, 5)
            val subject = "[Zephyr Weather $appVersion] $category ($clampedRating/5 ★)"
            val body = buildString {
                appendLine("Category: $category")
                appendLine("Rating: $clampedRating / 5 ★")
                appendLine()
                appendLine(
                    message.ifBlank { "(No additional comment provided)" }
                )
                appendLine()
                appendLine("---")
                appendLine("App: Zephyr Weather $appVersion")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})")
                if (!cityName.isNullOrBlank()) {
                    appendLine("Active City: $cityName")
                }
                if (!providerName.isNullOrBlank()) {
                    appendLine("Forecast Engine: $providerName")
                }
            }
            val mailtoUri = Uri.parse(
                "mailto:$recipient" +
                    "?subject=${Uri.encode(subject)}" +
                    "&body=${Uri.encode(body)}"
            )
            return Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
        }

        val CURRENT_APP_VERSION_TAG: String
            get() = "v${com.example.BuildConfig.VERSION_NAME}"
        val CURRENT_APP_BUILD_NUMBER: Int
            get() = com.example.BuildConfig.VERSION_CODE
        val CURRENT_APP_VERSION_LABEL: String
            get() = "v${com.example.BuildConfig.VERSION_NAME} (Build ${com.example.BuildConfig.VERSION_CODE})"
        val CURRENT_APK_FILENAME: String
            get() = "ZephyrWeather.${com.example.BuildConfig.VERSION_NAME}.apk"
        private const val GITHUB_SYNC_THROTTLE_MS = 12L * 60L * 60L * 1000L
        private const val RESUME_REFRESH_MIN_GAP_MS = 3L * 60L * 1000L
        private const val OTHER_CITIES_REFRESH_THROTTLE_MS = 15L * 60L * 1000L
        private val STRICT_SEMVER_TAG_REGEX = Regex("""^v\d+\.\d+(?:\.\d+){0,2}$""")

        enum class GitHubCheckErrorKind {
            RATE_LIMITED,
            NOT_FOUND,
            HTTP_ERROR,
            NO_PUBLISHED_RELEASES,
            NETWORK_ERROR
        }

        fun formatGitHubUpdateCheckStatus(
            currentTag: String,
            resolvedTag: String,
            totalDownloads: Int,
            hasNewerRelease: Boolean,
            remoteResolved: Boolean,
            errorKind: GitHubCheckErrorKind?,
            errorCode: Int? = null,
            isGreek: Boolean
        ): String {
            if (hasNewerRelease) {
                return if (isGreek) {
                    "🚀 Νέα έκδοση διαθέσιμη στο GitHub Releases: $resolvedTag ($totalDownloads λήψεις)! Πατήστε «Λήψη Τελευταίου APK»."
                } else {
                    "🚀 New release available on GitHub Releases: $resolvedTag ($totalDownloads downloads)! Tap 'Download Latest APK' below."
                }
            }
            if (remoteResolved) {
                return if (isGreek) {
                    "✓ Εγκατεστημένη η τελευταία έκδοση $currentTag • $totalDownloads Συνολικές Λήψεις APK"
                } else {
                    "✓ Up to date ($currentTag) • $totalDownloads Total APK Downloads"
                }
            }
            return when (errorKind) {
                GitHubCheckErrorKind.RATE_LIMITED -> if (isGreek) {
                    "⚠ Το GitHub περιόρισε προσωρινά τα αιτήματα. Δοκιμάστε ξανά σε λίγο."
                } else {
                    "⚠ GitHub API rate limit reached. Please try again in a few minutes."
                }
                GitHubCheckErrorKind.NOT_FOUND -> if (isGreek) {
                    "⚠ Δεν βρέθηκε αποθετήριο ή δημοσιευμένη έκδοση στο GitHub Releases."
                } else {
                    "⚠ No published release or repository found on GitHub Releases."
                }
                GitHubCheckErrorKind.NO_PUBLISHED_RELEASES -> if (isGreek) {
                    "⚠ Δεν υπάρχουν ακόμη δημοσιευμένες εκδόσεις στο GitHub Releases (πρόχειρες/prerelease παραλείπονται)."
                } else {
                    "⚠ No published releases found on GitHub Releases yet (drafts and prereleases are skipped)."
                }
                GitHubCheckErrorKind.HTTP_ERROR -> {
                    val codeLabel = errorCode?.let { " ($it)" }.orEmpty()
                    if (isGreek) {
                        "⚠ Αποτυχία ελέγχου GitHub$codeLabel. Δοκιμάστε ξανά."
                    } else {
                        "⚠ GitHub update check failed$codeLabel. Please try again."
                    }
                }
                else -> if (isGreek) {
                    "⚠ Αδυναμία σύνδεσης με το GitHub Releases. Ελέγξτε το δίκτυο και δοκιμάστε ξανά."
                } else {
                    "⚠ Could not reach GitHub Releases. Check your connection and try again."
                }
            }
        }

        fun extractSemanticVersionToken(raw: String): String? {
            // Prefer explicit APK or "v"-prefixed version tokens so file sizes like "2.4 MB" never masquerade as versions.
            val apkRegex = Regex("""ZephyrWeather[._-](\d+\.\d+(?:\.\d+)*)(?=\.apk|\b)""", RegexOption.IGNORE_CASE)
            apkRegex.find(raw)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { return "v$it" }

            val vPrefixedRegex = Regex("""(?:^|[^A-Za-z0-9])[vV](\d+\.\d+(?:\.\d+)*)(?![.\d])""")
            vPrefixedRegex.find(raw)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { return "v$it" }

            val bareRegex = Regex("""(?<![.\d])(\d+\.\d+(?:\.\d+)*)(?![.\d])(?!\s*(?:KB|MB|GB|TB|ms|px|dp)\b)""", RegexOption.IGNORE_CASE)
            val bareMatch = bareRegex.find(raw)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
            return "v$bareMatch"
        }

        fun compareSemanticVersions(tagA: String, tagB: String): Int {
            val normA = extractSemanticVersionToken(tagA) ?: tagA
            val normB = extractSemanticVersionToken(tagB) ?: tagB
            val partsA = normA.trim().removePrefix("v").removePrefix("V")
                .substringBefore("-")
                .split(".")
                .map { it.toIntOrNull() ?: 0 }
            val partsB = normB.trim().removePrefix("v").removePrefix("V")
                .substringBefore("-")
                .split(".")
                .map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(partsA.size, partsB.size)
            for (i in 0 until maxLen) {
                val a = partsA.getOrElse(i) { 0 }
                val b = partsB.getOrElse(i) { 0 }
                if (a != b) return a.compareTo(b)
            }
            return 0
        }

        fun isRemoteVersionNewer(remoteTag: String, currentTag: String): Boolean {
            return compareSemanticVersions(remoteTag, currentTag) > 0
        }

        fun sanitizeApkFileName(rawName: String): String {
            val cleaned = rawName.trim()
                .substringAfterLast('/')
                .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
                .ifBlank { CURRENT_APK_FILENAME }
            return if (cleaned.endsWith(".apk", ignoreCase = true)) {
                cleaned
            } else {
                "$cleaned.apk"
            }
        }

        data class ResolvedGitHubReleaseInfo(
            val versionTag: String,
            val apkFileName: String,
            val downloadUrl: String,
            val pageUrl: String,
            val releaseNotes: String?,
            val totalDownloads: Int
        )

        fun resolveBestGitHubRelease(
            releases: List<com.example.network.GitHubReleaseResponse>,
            owner: String,
            repo: String,
            fallbackDownloadFloor: Int = 0
        ): ResolvedGitHubReleaseInfo? {
            val validReleases = releases.filter {
                !it.draft && !it.prerelease &&
                    (it.tagName.isNotBlank() || !it.name.isNullOrBlank() || !it.assets.isNullOrEmpty())
            }
            if (validReleases.isEmpty()) return null

            val rawTotalDownloads = validReleases.sumOf { rel ->
                rel.assets?.sumOf { it.downloadCount.coerceAtLeast(0) } ?: 0
            }
            val resolvedTotalDownloads = if (rawTotalDownloads > 0) {
                rawTotalDownloads
            } else {
                fallbackDownloadFloor.coerceAtLeast(0)
            }

            data class ScoredRelease(
                val release: com.example.network.GitHubReleaseResponse,
                val apkAsset: com.example.network.GitHubReleaseAssetDto?,
                val extractedVersion: String,
                val hasStrictTag: Boolean
            )

            val scored = validReleases.map { rel ->
                val tagSemver = rel.tagName.trim()
                    .takeIf { STRICT_SEMVER_TAG_REGEX.matches(it) }
                    ?.let { extractSemanticVersionToken(it) }
                val apkAssetsWithUrl = rel.assets.orEmpty().filter {
                    it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
                }
                val apk = (if (tagSemver != null) {
                    apkAssetsWithUrl.firstOrNull { asset ->
                        extractSemanticVersionToken(asset.name)?.let {
                            compareSemanticVersions(it, tagSemver) == 0
                        } == true
                    }
                } else {
                    null
                }) ?: apkAssetsWithUrl.maxWithOrNull(
                    Comparator { a, b ->
                        val aVer = extractSemanticVersionToken(a.name)
                        val bVer = extractSemanticVersionToken(b.name)
                        when {
                            aVer != null && bVer != null -> compareSemanticVersions(aVer, bVer)
                            aVer != null -> 1
                            bVer != null -> -1
                            else -> 0
                        }
                    }
                ) ?: rel.assets?.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true)
                }

                val versionCandidate = listOfNotNull(
                    rel.tagName.takeIf { STRICT_SEMVER_TAG_REGEX.matches(it.trim()) },
                    apk?.name,
                    rel.name,
                    rel.tagName,
                    rel.body?.lineSequence()?.firstOrNull()
                ).firstNotNullOfOrNull { extractSemanticVersionToken(it) }
                    ?: rel.tagName.trim().ifBlank { CURRENT_APP_VERSION_TAG }

                ScoredRelease(
                    release = rel,
                    apkAsset = apk,
                    extractedVersion = versionCandidate,
                    hasStrictTag = STRICT_SEMVER_TAG_REGEX.matches(rel.tagName.trim())
                )
            }

            val best = scored.maxWithOrNull(
                Comparator { a, b ->
                    val verCmp = compareSemanticVersions(a.extractedVersion, b.extractedVersion)
                    if (verCmp != 0) {
                        verCmp
                    } else {
                        val strictCmp = a.hasStrictTag.compareTo(b.hasStrictTag)
                        if (strictCmp != 0) {
                            strictCmp
                        } else {
                            val aHasApk = if (a.apkAsset != null) 1 else 0
                            val bHasApk = if (b.apkAsset != null) 1 else 0
                            aHasApk.compareTo(bHasApk)
                        }
                    }
                }
            ) ?: scored.first()

            val versionDigits = best.extractedVersion.removePrefix("v").removePrefix("V")
            val expectedApkName = if (versionDigits.matches(Regex("""\d+\.\d+(?:\.\d+)?"""))) {
                "ZephyrWeather.$versionDigits.apk"
            } else {
                CURRENT_APK_FILENAME
            }
            val resolvedFileName = sanitizeApkFileName(
                best.apkAsset?.name?.takeIf { it.isNotBlank() } ?: expectedApkName
            )
            val resolvedDownloadUrl = best.apkAsset?.browserDownloadUrl?.takeIf { it.isNotBlank() }
                ?: if (best.release.tagName.isNotBlank()) {
                    "https://github.com/$owner/$repo/releases/download/${best.release.tagName.trim()}/$resolvedFileName"
                } else {
                    "https://github.com/$owner/$repo/releases/latest"
                }
            val resolvedPageUrl = best.release.htmlUrl?.takeIf { it.isNotBlank() }
                ?: "https://github.com/$owner/$repo/releases/latest"

            return ResolvedGitHubReleaseInfo(
                versionTag = best.extractedVersion,
                apkFileName = resolvedFileName,
                downloadUrl = resolvedDownloadUrl,
                pageUrl = resolvedPageUrl,
                releaseNotes = best.release.body?.trim()?.takeIf { it.isNotBlank() },
                totalDownloads = resolvedTotalDownloads
            )
        }

        fun provideFactory(context: Context): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appContext = context.applicationContext
                    val db = WeatherDatabase.getInstance(appContext)
                    val diskCache = WeatherBundleDiskCache(appContext)
                    val repo = WeatherRepository(db.cityDao(), diskCache = diskCache)
                    val prefs = WeatherPreferences(appContext)
                    return WeatherViewModel(repo, prefs, appContext) as T
                }
            }
        }
    }
}
