package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import com.example.ui.components.clearSkyBitmapCache
import com.example.util.SatelliteTileLoader
import com.example.util.WebcamImageLoader

/**
 * Lightweight Application subclass that proactively releases sky backdrop, radar tile,
 * and webcam snapshot bitmap caches whenever the app moves to the background or Android
 * signals memory pressure, keeping steady-state and background RAM minimal.
 */
class ZephyrApplication : Application() {

    override fun onCreate() {
        super.onCreate()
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
            SatelliteTileLoader.trimMemoryCaches()
            WebcamImageLoader.trimCache()
        }
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            SatelliteTileLoader.clearMemoryCaches()
            WebcamImageLoader.clearCache()
            clearSkyBitmapCache()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        SatelliteTileLoader.clearMemoryCaches()
        WebcamImageLoader.clearCache()
        clearSkyBitmapCache()
    }
}
