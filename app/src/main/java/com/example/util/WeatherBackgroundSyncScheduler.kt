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
import com.example.data.WeatherBundleDiskCache
import com.example.data.WeatherDatabase
import com.example.data.WeatherPreferences
import com.example.data.WeatherRepository
import com.example.widget.ZephyrWidgetManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Ultra-low-power background weather synchronization using Android's Doze-aware [JobScheduler]
 * with flex-window radio coalescing and zero CPU wakelocks or [AlarmManager] wakeup alarms.
 *
 * Background fetches write the complete live [com.example.model.CityWeatherBundle] directly to
 * [WeatherBundleDiskCache], Room, and home-screen widgets so opening Zephyr renders up-to-date
 * weather immediately on frame 1 without waiting for a startup network round-trip.
 */
object WeatherBackgroundSyncScheduler {

    const val ACTION_BACKGROUND_WEATHER_SYNC = "com.jimkapsalis.zephyrweather.action.BACKGROUND_WEATHER_SYNC"
    private const val JOB_ID_WEATHER_SYNC = 4901
    private const val ALARM_REQUEST_CODE = 4902
    private const val MIN_BACKGROUND_FETCH_GAP_MS = 12 * 60 * 1000L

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
            10 * 60 * 1000L
        } else {
            5 * 60 * 1000L
        }

        // 1. Always cancel any legacy AlarmManager wakeup alarms so the phone never holds CPU wakelocks
        cancelLegacyWakeupAlarms(appContext)

        // 2. Schedule Doze-batched JobScheduler Periodic Sync with flex interval so Android coalesces radio wakes
        runCatching {
            val jobScheduler = appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                ?: return@runCatching
            val existingJob = jobScheduler.allPendingJobs.firstOrNull { it.id == JOB_ID_WEATHER_SYNC }
            val sameFlex = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                existingJob?.flexMillis == flexMs
            } else {
                true
            }
            if (!forceReschedule && existingJob != null && existingJob.intervalMillis == effectiveIntervalMs && sameFlex) {
                return@runCatching
            }

            val component = ComponentName(appContext, WeatherBackgroundJobService::class.java)
            val builder = JobInfo.Builder(JOB_ID_WEATHER_SYNC, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                builder.setPeriodic(effectiveIntervalMs, flexMs)
            } else {
                builder.setPeriodic(effectiveIntervalMs)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setRequiresBatteryNotLow(batterySaverOn)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                builder.setEstimatedNetworkBytes(24_000L, 4_000L)
                builder.setPrefetch(false)
            }

            jobScheduler.schedule(builder.build())
        }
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
     * + widget update + alert evaluation + system notification dispatch.
     */
    suspend fun performBackgroundWeatherCheckAndNotify(
        context: Context,
        forceNotification: Boolean = false
    ): Boolean {
        val appContext = context.applicationContext ?: context
        return withTimeoutOrNull(9_000L) {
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

                val bundle = repo.fetchWeatherForCity(
                    city = targetCity,
                    provider = provider,
                    forceRefresh = true,
                    lightweightBackgroundMode = true
                )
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
 * Boot/Broadcast receiver that ensures periodic [JobScheduler] sync is registered after reboot
 * without scheduling any wakeup alarms.
 */
class WeatherAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext ?: context
        WeatherBackgroundSyncScheduler.scheduleBackgroundSync(
            context = appContext,
            forceReschedule = false
        )
    }
}
