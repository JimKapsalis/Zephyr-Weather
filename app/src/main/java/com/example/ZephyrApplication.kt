package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import com.example.network.NetworkModule
import com.example.ui.components.clearSkyBitmapCache
import com.example.util.LiveWeatherGridLoader
import com.example.util.MetarStationCalibrator
import com.example.util.SatelliteTileLoader
import com.example.util.WebcamImageLoader

/**
 * Lightweight Application subclass that proactively releases sky backdrop, radar tile,
 * webcam snapshot, and idle socket caches whenever the app moves to the background or Android
 * signals memory pressure, keeping steady-state and background RAM minimal.
 */
class ZephyrApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        com.example.util.CrashRecoveryStore.install(applicationContext)
        runCatching {
            com.example.util.SevereWeatherNotifier.ensureChannelsCreated(applicationContext)
        }
        // Ensure Doze-friendly background GitHub release update check is registered even if launched via widget/receiver
        runCatching {
            com.example.util.WeatherBackgroundSyncScheduler.scheduleBackgroundUpdateCheck(
                context = applicationContext,
                forceReschedule = false
            )
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            SatelliteTileLoader.clearMemoryCaches()
            LiveWeatherGridLoader.clearMemoryCaches()
            MetarStationCalibrator.clearMemoryCaches()
            WebcamImageLoader.clearCache()
            clearSkyBitmapCache()
            runCatching { NetworkModule.sharedOkHttpClient.connectionPool.evictAll() }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        SatelliteTileLoader.clearMemoryCaches()
        LiveWeatherGridLoader.clearMemoryCaches()
        MetarStationCalibrator.clearMemoryCaches()
        WebcamImageLoader.clearCache()
        clearSkyBitmapCache()
        runCatching { NetworkModule.sharedOkHttpClient.connectionPool.evictAll() }
    }
}
