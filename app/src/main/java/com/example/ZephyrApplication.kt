package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import com.example.ui.components.clearSkyBitmapCache
import com.example.util.SatelliteTileLoader

/**
 * Lightweight Application subclass that proactively releases sky backdrop and radar tile
 * bitmap caches whenever the app moves to the background or Android signals memory pressure,
 * keeping steady-state and background RAM minimal.
 */
class ZephyrApplication : Application() {

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            SatelliteTileLoader.clearMemoryCaches()
            clearSkyBitmapCache()
        } else if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            SatelliteTileLoader.trimMemoryCaches()
            clearSkyBitmapCache()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        SatelliteTileLoader.clearMemoryCaches()
        clearSkyBitmapCache()
    }
}
