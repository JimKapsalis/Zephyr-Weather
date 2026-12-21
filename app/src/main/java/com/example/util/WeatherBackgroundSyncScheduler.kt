package com.example.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.CachedGitHubUpdateInfo
import com.example.data.WeatherBundleDiskCache
import com.example.data.WeatherDatabase
import com.example.data.WeatherPreferences
import com.example.data.WeatherRepository
import com.example.network.NetworkModule
import com.example.ui.WeatherViewModel
import com.example.widget.ZephyrWidgetManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Result of a background GitHub Releases update check.
 */
data class BackgroundUpdateCheckResult(
    val checked: Boolean,
    val hasNewerRelease: Boolean,
    val resolvedVersionTag: String? = null,
    val downloadUrl: String? = null,
    val notificationDispatched: Boolean = false
)

/**
 * Ultra-low-power background weather synchronization and GitHub Releases update checking
 * using Android's Doze-aware [JobScheduler] with flex-window radio coalescing and zero CPU wakelocks.
 *
 * Background fetches write the complete live [com.example.model.CityWeatherBundle] directly to
 * [WeatherBundleDiskCache], Room, and home-screen widgets so opening Zephyr renders up-to-date
 * weather immediately on frame 1 without waiting for a startup network round-trip.
 */
object WeatherBackgroundSyncScheduler {

    const val ACTION_BACKGROUND_WEATHER_SYNC = "com.jimkapsalis.zephyrweather.action.BACKGROUND_WEATHER_SYNC"
    private const val JOB_ID_WEATHER_SYNC = 4901
    private const val ALARM_REQUEST_CODE = 4902
    const val JOB_ID_APP_UPDATE_CHECK = 4903
    private const val MIN_BACKGROUND_FETCH_GAP_MS = 14 * 60 * 1000L
    // Background app update checks run every 12 hours (with 2h flex) and piggyback at most once every 6 hours
    private const val APP_UPDATE_PERIODIC_INTERVAL_MS = 12 * 60 * 60 * 1000L
    private const val APP_UPDATE_FLEX_INTERVAL_MS = 2 * 60 * 60 * 1000L
    private const val MIN_BACKGROUND_UPDATE_GAP_MS = 6 * 60 * 60 * 1000L

    fun scheduleBackgroundSync(
        context: Context,
        intervalMs: Long? = null,
        forceReschedule: Boolean = false
    ) {
        val appContext = context.applicationContext ?: context
        SevereWeatherNotifier.ensureChannelsCreated(appContext)
        val prefs = WeatherPreferences(appContext)
        val requestedInterval = intervalMs ?: prefs.loadRefreshInterval().intervalMs
        val batterySaverOn = prefs.loadBatterySaverSync()
        val effectiveIntervalMs = if (batterySaverOn) {
            requestedInterval.coerceAtLeast(30 * 60 * 1000L)
        } else {
            requestedInterval.coerceAtLeast(15 * 60 * 1000L)
        }
        val flexMs = if (batterySaverOn) {
            15 * 60 * 1000L
        } else {
            10 * 60 * 1000L
        }

        // 1. Always cancel any legacy AlarmManager wakeup alarms so the phone never holds CPU wakelocks
        cancelLegacyWakeupAlarms(appContext)

        // 2. Schedule Doze-batched JobScheduler Periodic Sync with generous flex interval so Android coalesces radio wakes
        runCatching {
            val jobScheduler = appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                ?: return@runCatching
            val existingJob = jobScheduler.allPendingJobs.firstOrNull { it.id == JOB_ID_WEATHER_SYNC }
            val sameFlex = existingJob?.flexMillis == flexMs
            if (!forceReschedule && existingJob != null && existingJob.intervalMillis == effectiveIntervalMs && sameFlex) {
                return@runCatching
            }

            val component = ComponentName(appContext, WeatherBackgroundJobService::class.java)
            val builder = JobInfo.Builder(JOB_ID_WEATHER_SYNC, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .setPeriodic(effectiveIntervalMs, flexMs)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setRequiresBatteryNotLow(true)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                builder.setEstimatedNetworkBytes(24_000L, 4_000L)
                builder.setPrefetch(false)
            }

            jobScheduler.schedule(builder.build())
        }
    }

    /**
     * Schedules (or cancels) a Doze-friendly periodic [JobScheduler] job that silently checks
     * GitHub Releases for newer Zephyr Weather APK builds in the background, saves discovered
     * release info to [WeatherPreferences], and alerts the user via a high-priority notification.
     */
    fun scheduleBackgroundUpdateCheck(
        context: Context,
        enabled: Boolean? = null,
        forceReschedule: Boolean = false
    ) {
        val appContext = context.applicationContext ?: context
        SevereWeatherNotifier.ensureChannelsCreated(appContext)
        val prefs = WeatherPreferences(appContext)
        val isEnabled = enabled ?: prefs.loadBackgroundUpdateCheckEnabled()

        runCatching {
            val jobScheduler = appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                ?: return@runCatching

            if (!isEnabled) {
                jobScheduler.cancel(JOB_ID_APP_UPDATE_CHECK)
                return@runCatching
            }

            val existingJob = jobScheduler.allPendingJobs.firstOrNull { it.id == JOB_ID_APP_UPDATE_CHECK }
            if (!forceReschedule && existingJob != null &&
                existingJob.intervalMillis == APP_UPDATE_PERIODIC_INTERVAL_MS &&
                existingJob.flexMillis == APP_UPDATE_FLEX_INTERVAL_MS
            ) {
                return@runCatching
            }

            val component = ComponentName(appContext, AppUpdateBackgroundJobService::class.java)
            val builder = JobInfo.Builder(JOB_ID_APP_UPDATE_CHECK, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .setPeriodic(APP_UPDATE_PERIODIC_INTERVAL_MS, APP_UPDATE_FLEX_INTERVAL_MS)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setRequiresBatteryNotLow(true)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                builder.setEstimatedNetworkBytes(12_000L, 2_000L)
                builder.setPrefetch(false)
            }

            jobScheduler.schedule(builder.build())
        }
    }

    /**
     * Performs a bounded, low-power background check against GitHub Releases.
     * Persists any discovered release metadata to [WeatherPreferences] so the app UI reflects it
     * immediately on next open, and dispatches a deduplicated update notification if a newer APK exists.
     */
    suspend fun performBackgroundAppUpdateCheck(
        context: Context,
        forceCheck: Boolean = false,
        apiService: com.example.network.GeoLocationLookupService = NetworkModule.geoLocationLookupService
    ): BackgroundUpdateCheckResult {
        val appContext = context.applicationContext ?: context
        return withTimeoutOrNull(8_500L) {
            runCatching {
                val prefs = WeatherPreferences(appContext)
                if (!forceCheck && !prefs.loadBackgroundUpdateCheckEnabled()) {
                    return@runCatching BackgroundUpdateCheckResult(checked = false, hasNewerRelease = false)
                }

                val now = System.currentTimeMillis()
                val lastCheckedMs = maxOf(
                    prefs.loadLastBackgroundUpdateCheckEpochMs(),
                    prefs.loadLastGitHubSyncEpochMs()
                )
                if (!forceCheck && lastCheckedMs > 0L && (now - lastCheckedMs) < MIN_BACKGROUND_UPDATE_GAP_MS) {
                    return@runCatching BackgroundUpdateCheckResult(checked = false, hasNewerRelease = false)
                }

                val repoSlug = prefs.loadGitHubRepoSlug().ifBlank { WeatherPreferences.DEFAULT_GITHUB_REPO_SLUG }
                val slugParts = repoSlug.split("/").filter { it.isNotBlank() }
                val owner = slugParts.getOrNull(0) ?: "JimKapsalis"
                val repo = slugParts.getOrNull(1) ?: "Zephyr-Weather"

                val allReleases = withTimeoutOrNull(4_500L) {
                    runCatching {
                        apiService.getAllGitHubReleases(
                            owner = owner,
                            repo = repo
                        )
                    }.getOrNull()
                }
                val fallbackLatest = if (allReleases.isNullOrEmpty()) {
                    withTimeoutOrNull(3_500L) {
                        runCatching {
                            apiService.getLatestGitHubRelease(
                                owner = owner,
                                repo = repo
                            )
                        }.getOrNull()
                    }
                } else {
                    null
                }

                val releases = when {
                    !allReleases.isNullOrEmpty() -> allReleases
                    fallbackLatest != null -> listOf(fallbackLatest)
                    else -> emptyList()
                }

                val checkedAt = System.currentTimeMillis()
                prefs.saveLastBackgroundUpdateCheckEpochMs(checkedAt)
                if (releases.isEmpty()) {
                    return@runCatching BackgroundUpdateCheckResult(checked = true, hasNewerRelease = false)
                }

                prefs.saveLastGitHubSyncEpochMs(checkedAt)
                val cachedDownloadsFallback = prefs.loadCachedGitHubUpdateInfo()?.totalDownloads ?: 0
                val resolvedInfo = WeatherViewModel.resolveBestGitHubRelease(
                    releases = releases,
                    owner = owner,
                    repo = repo,
                    fallbackDownloadFloor = cachedDownloadsFallback
                ) ?: return@runCatching BackgroundUpdateCheckResult(checked = true, hasNewerRelease = false)

                prefs.saveCachedGitHubUpdateInfo(
                    CachedGitHubUpdateInfo(
                        versionTag = resolvedInfo.versionTag,
                        downloadUrl = resolvedInfo.downloadUrl,
                        pageUrl = resolvedInfo.pageUrl,
                        releaseNotes = resolvedInfo.releaseNotes,
                        totalDownloads = resolvedInfo.totalDownloads,
                        checkedAtEpochMs = checkedAt
                    )
                )

                val hasNewer = WeatherViewModel.isRemoteVersionNewer(
                    remoteTag = resolvedInfo.versionTag,
                    currentTag = WeatherViewModel.CURRENT_APP_VERSION_TAG
                )

                var notified = false
                if (hasNewer) {
                    notified = SevereWeatherNotifier.dispatchAppUpdateNotificationIfPermitted(
                        context = appContext,
                        remoteVersionTag = resolvedInfo.versionTag,
                        downloadUrl = resolvedInfo.downloadUrl,
                        releaseNotes = resolvedInfo.releaseNotes,
                        language = prefs.loadLanguage(),
                        forceDispatch = false
                    )
                }

                BackgroundUpdateCheckResult(
                    checked = true,
                    hasNewerRelease = hasNewer,
                    resolvedVersionTag = resolvedInfo.versionTag,
                    downloadUrl = resolvedInfo.downloadUrl,
                    notificationDispatched = notified
                )
            }.getOrDefault(BackgroundUpdateCheckResult(checked = false, hasNewerRelease = false))
        } ?: BackgroundUpdateCheckResult(checked = false, hasNewerRelease = false)
    }

    private fun cancelLegacyWakeupAlarms(appContext: Context) {
        runCatching {
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                ?: return@runCatching
            val intent = Intent(appContext, WeatherAlarmReceiver::class.java).apply {
                action = ACTION_BACKGROUND_WEATHER_SYNC
            }
            val pendingFlags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                ALARM_REQUEST_CODE,
                intent,
                pendingFlags
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    /**
     * Executes a single bounded, low-power background weather fetch + persistent disk bundle save
     * + widget update + alert evaluation + system notification dispatch, plus opportunistic
     * throttled GitHub Releases background update check while the radio is already active.
     */
    suspend fun performBackgroundWeatherCheckAndNotify(
        context: Context,
        forceNotification: Boolean = false
    ): Boolean {
        val appContext = context.applicationContext ?: context
        val weatherOk = withTimeoutOrNull(9_000L) {
            runCatching {
                SevereWeatherNotifier.ensureChannelsCreated(appContext)
                val prefs = WeatherPreferences(appContext)
                val emyEnabled = prefs.loadEmyAlerts()
                val rainEnabled = prefs.loadRainAlerts()
                val units = prefs.loadUnits()
                val language = prefs.loadLanguage()
                val provider = prefs.loadProvider()

                val db = WeatherDatabase.getInstance(appContext)
                val diskCache = WeatherBundleDiskCache(appContext)
                val repo = WeatherRepository(db.cityDao(), diskCache = diskCache)
                val cities = repo.ensureDefaultCitiesSeeded(prefs)
                val selectedId = prefs.loadSelectedCityId()
                val targetCity = cities.find { it.id == selectedId }
                    ?: cities.firstOrNull()
                    ?: return@runCatching false

                val now = System.currentTimeMillis()
                val existingDiskBundle = diskCache.loadBundle(targetCity.id, provider)
                val newestTimestamp = maxOf(
                    targetCity.lastUpdatedEpochMs,
                    existingDiskBundle?.fetchedAtEpochMs ?: 0L
                )
                if (!forceNotification && existingDiskBundle != null &&
                    newestTimestamp > 0L && (now - newestTimestamp) < MIN_BACKGROUND_FETCH_GAP_MS
                ) {
                    return@runCatching true
                }

                var bundle = repo.fetchWeatherForCity(
                    city = targetCity,
                    provider = provider,
                    forceRefresh = true,
                    lightweightBackgroundMode = true
                )
                // Lightweight optional sky verification from closest daytime webcam when key is configured
                if (bundle.current.isDay && !prefs.loadBatterySaverSync()) {
                    val webcamRepo = com.example.data.WebcamRepository()
                    if (webcamRepo.isApiKeyConfigured()) {
                        val camState = withTimeoutOrNull(2_500L) {
                            runCatching {
                                webcamRepo.fetchNearbyWebcams(
                                    cityName = targetCity.name,
                                    latitude = targetCity.latitude,
                                    longitude = targetCity.longitude,
                                    languageCode = language.code,
                                    requestedRadiusKm = com.example.data.WebcamRepository.TOWN_RADIUS_KM,
                                    forceRefresh = false
                                )
                            }.getOrNull()
                        }
                        if (camState is com.example.data.TownWebcamsUiState.Ready) {
                            val verification = WebcamWeatherVerifier.verifyFromWebcams(
                                cityId = bundle.cityId,
                                cameras = camState.cameras,
                                currentWmoCode = bundle.current.weatherCode,
                                isDay = bundle.current.isDay,
                                maxCameras = 1,
                                timeoutMs = 2_000L
                            )
                            if (verification != null) {
                                bundle = WebcamWeatherVerifier.applyVerificationToBundle(
                                    bundle = bundle,
                                    verification = verification,
                                    isGreek = language == com.example.model.AppLanguage.GREEK
                                )
                                diskCache.saveBundle(bundle)
                            }
                        }
                    }
                }
                diskCache.pruneExpired()

                val alerts = SevereWeatherNotifier.evaluateAllActiveAlerts(
                    bundle = bundle,
                    units = units,
                    language = language,
                    emyAlertsEnabled = emyEnabled,
                    rainAlertsEnabled = rainEnabled
                )
                val primaryAlert = alerts.firstOrNull {
                    it.type == SevereAlertType.THUNDERSTORM ||
                        it.type == SevereAlertType.HEAVY_RAIN ||
                        it.type == SevereAlertType.RAIN_ONSET ||
                        it.type == SevereAlertType.GALE_WIND
                } ?: alerts.firstOrNull()

                ZephyrWidgetManager.updateAllWidgetsFromBundle(
                    context = appContext,
                    bundle = bundle,
                    units = units,
                    language = language,
                    alert = primaryAlert
                )

                if (primaryAlert != null && primaryAlert.isSevereOrRainActive && (emyEnabled || rainEnabled || forceNotification)) {
                    SevereWeatherNotifier.dispatchSystemNotificationIfPermitted(
                        context = appContext,
                        alert = primaryAlert,
                        forceDispatch = forceNotification
                    )
                }
                true
            }.getOrDefault(false)
        } ?: false

        // Piggyback a throttled (6h) GitHub Releases check while network is warm
        runCatching {
            performBackgroundAppUpdateCheck(context = appContext, forceCheck = false)
        }
        // Immediately drop idle TLS connections so the background process releases modem & native memory
        runCatching {
            NetworkModule.sharedOkHttpClient.connectionPool.evictAll()
        }
        return weatherOk
    }
}

/**
 * Doze-friendly [JobService] that releases its job wakelock immediately after a bounded check
 * without recursively re-scheduling itself.
 */
class WeatherBackgroundJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        activeJob = serviceScope.launch {
            try {
                WeatherBackgroundSyncScheduler.performBackgroundWeatherCheckAndNotify(
                    context = applicationContext,
                    forceNotification = false
                )
            } finally {
                activeJob = null
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        val wasRunning = activeJob?.isActive == true
        activeJob?.cancel()
        activeJob = null
        return wasRunning
    }

    override fun onDestroy() {
        activeJob?.cancel()
        activeJob = null
        serviceScope.cancel()
        super.onDestroy()
    }
}

/**
 * Dedicated Doze-friendly [JobService] that checks GitHub Releases every 12 hours (or piggybacks every 6h) in the background
 * for new Zephyr Weather APK versions and dispatches a one-tap update notification when found.
 */
class AppUpdateBackgroundJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        activeJob = serviceScope.launch {
            try {
                WeatherBackgroundSyncScheduler.performBackgroundAppUpdateCheck(
                    context = applicationContext,
                    forceCheck = false
                )
            } finally {
                runCatching { NetworkModule.sharedOkHttpClient.connectionPool.evictAll() }
                activeJob = null
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        val wasRunning = activeJob?.isActive == true
        activeJob?.cancel()
        activeJob = null
        return wasRunning
    }

    override fun onDestroy() {
        activeJob?.cancel()
        activeJob = null
        serviceScope.cancel()
        super.onDestroy()
    }
}

/**
 * Boot/Broadcast receiver that ensures periodic [JobScheduler] sync & background update checks
 * are registered after reboot or app upgrade without scheduling any wakeup alarms.
 */
class WeatherAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != WeatherBackgroundSyncScheduler.ACTION_BACKGROUND_WEATHER_SYNC &&
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val appContext = context.applicationContext ?: context
        WeatherBackgroundSyncScheduler.scheduleBackgroundSync(
            context = appContext,
            forceReschedule = false
        )
        WeatherBackgroundSyncScheduler.scheduleBackgroundUpdateCheck(
            context = appContext,
            forceReschedule = false
        )
    }
}
