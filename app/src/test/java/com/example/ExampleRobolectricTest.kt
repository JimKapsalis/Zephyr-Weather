package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.SavedCityEntity
import com.example.data.WeatherDatabase
import com.example.data.WeatherPreferences
import com.example.data.WeatherRepository
import com.example.model.AppLanguage
import com.example.model.RadarLayerMode
import com.example.model.WeatherUnits
import com.example.ui.theme.WeatherIcons
import com.example.util.SevereAlertSeverity
import com.example.util.SevereAlertType
import com.example.util.SevereWeatherNotifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Zephyr Weather", appName)
    }

    @Test
    fun `verify WMO weather mapper clear sky label in English and Greek`() {
        val spec = com.example.model.WmoWeatherMapper.resolve(0, isDay = true)
        assertEquals("Clear Sky", spec.localizedLabel(AppLanguage.ENGLISH))
        assertEquals("Αίθριος Ουρανός", spec.localizedLabel(AppLanguage.GREEK))
    }

    @Test
    fun `verify weather units fahrenheit conversion and persistent storage`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = WeatherPreferences(context)
        prefs.saveUseFahrenheit(true)
        val loadedUnits = prefs.loadUnits()
        assertTrue(loadedUnits.useFahrenheit)
        assertEquals("68°F", loadedUnits.formatTemp(20.0))

        prefs.saveUseFahrenheit(false)
        assertFalse(prefs.loadUnits().useFahrenheit)
        assertEquals("20°C", prefs.loadUnits().formatTemp(20.0))
    }

    @Test
    fun `verify initial default language is English and language preference persists`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = WeatherPreferences(context)
        assertEquals(AppLanguage.ENGLISH, prefs.loadLanguage())

        prefs.saveLanguage(AppLanguage.GREEK)
        assertEquals(AppLanguage.GREEK, prefs.loadLanguage())

        prefs.saveLanguage(AppLanguage.ENGLISH)
        assertEquals(AppLanguage.ENGLISH, prefs.loadLanguage())
    }

    @Test
    fun `verify radar layer modes localized titles`() {
        assertEquals(6, RadarLayerMode.entries.size)
        assertEquals("Βροχή", RadarLayerMode.RAIN.localizedTitle(AppLanguage.GREEK))
        assertEquals("Precipitation", RadarLayerMode.RAIN.localizedTitle(AppLanguage.ENGLISH))
        assertEquals("Άνεμος", RadarLayerMode.WIND.localizedTitle(AppLanguage.GREEK))
        assertEquals("Wind Flow", RadarLayerMode.WIND.localizedTitle(AppLanguage.ENGLISH))
        assertEquals("Νεφοκάλυψη", RadarLayerMode.CLOUDS.localizedTitle(AppLanguage.GREEK))
        assertEquals("Cloud Cover", RadarLayerMode.CLOUDS.localizedTitle(AppLanguage.ENGLISH))
        assertEquals("Θερμοκρασία", RadarLayerMode.TEMP.localizedTitle(AppLanguage.GREEK))
        assertEquals("Temperature", RadarLayerMode.TEMP.localizedTitle(AppLanguage.ENGLISH))
        assertEquals("Πίεση", RadarLayerMode.PRESSURE.localizedTitle(AppLanguage.GREEK))
        assertEquals("Pressure", RadarLayerMode.PRESSURE.localizedTitle(AppLanguage.ENGLISH))
        assertEquals("Υγρασία", RadarLayerMode.HUMIDITY.localizedTitle(AppLanguage.GREEK))
        assertEquals("Humidity", RadarLayerMode.HUMIDITY.localizedTitle(AppLanguage.ENGLISH))
    }

    @Test
    fun `verify severe weather notifier detects thunderstorm and heavy rain`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = WeatherRepository(WeatherDatabase.getInstance(context).cityDao())
        val stormCity = SavedCityEntity(
            id = 258576L,
            name = "Larissa",
            regionName = "Thessaly",
            countryName = "Greece",
            latitude = 39.6390,
            longitude = 22.4191,
            cachedWeatherCode = 95,
            cachedTempC = 19.0
        )
        val stormBundle = repo.buildInstantPreviewBundle(stormCity)
        val alert = SevereWeatherNotifier.evaluateBundleForAlerts(
            bundle = stormBundle,
            units = WeatherUnits(),
            language = AppLanguage.ENGLISH
        )
        assertEquals(SevereAlertType.THUNDERSTORM, alert.type)
        assertEquals(SevereAlertSeverity.CRITICAL, alert.severity)
        assertTrue(alert.isSevereOrRainActive)
        assertEquals(39.6390, alert.latitude, 0.001)
        assertEquals(22.4191, alert.longitude, 0.001)
    }

    @Test
    fun `verify weather providers count and model queries`() {
        val providers = com.example.model.WeatherProvider.entries
        assertEquals(6, providers.size)
        assertEquals(null, com.example.model.WeatherProvider.BEST_MATCH.modelQuery)
        assertEquals("ecmwf_ifs025", com.example.model.WeatherProvider.ECMWF.modelQuery)
        assertEquals("icon_seamless", com.example.model.WeatherProvider.DWD_ICON.modelQuery)
        assertEquals("meteofrance_seamless", com.example.model.WeatherProvider.METEO_FRANCE.modelQuery)
        assertEquals("gfs_seamless", com.example.model.WeatherProvider.NOAA_GFS.modelQuery)
        assertEquals("ukmo_seamless", com.example.model.WeatherProvider.UKMO.modelQuery)
    }

    @Test
    fun `verify all weather codes map strictly to the multi-color weather icons including Partly Cloudy, Foggy, Snow Clouds, and Snow Storm`() {
        val allowedIcons = setOf(
            WeatherIcons.WbSunny,
            WeatherIcons.PartlySunny,
            WeatherIcons.CloudyOvercast,
            WeatherIcons.Foggy,
            WeatherIcons.Grain,
            WeatherIcons.SnowCloud,
            WeatherIcons.SnowStorm,
            WeatherIcons.Thunderstorm
        )
        val codes = listOf(0, 1, 2, 3, 45, 48, 51, 61, 65, 71, 73, 75, 77, 80, 85, 86, 95, 99)
        codes.forEach { code ->
            val spec = com.example.model.WmoWeatherMapper.resolve(code, isDay = true)
            assertTrue("Code $code should map to one of the multi-color weather icons", spec.icon in allowedIcons)
            assertEquals(Color.Unspecified, spec.resolvedIconTint())
        }
        val partlyCloudySpec = com.example.model.WmoWeatherMapper.resolve(2, isDay = true)
        assertEquals(WeatherIcons.PartlySunny, partlyCloudySpec.icon)
        assertEquals(com.example.model.SkyParticleEffect.CLOUDS, partlyCloudySpec.particleEffect)

        val foggySpec = com.example.model.WmoWeatherMapper.resolve(45, isDay = true)
        assertEquals(WeatherIcons.Foggy, foggySpec.icon)
        assertEquals(com.example.model.SkyParticleEffect.FOG, foggySpec.particleEffect)

        val snowCloudsSpec = com.example.model.WmoWeatherMapper.resolve(73, isDay = true)
        assertEquals(WeatherIcons.SnowCloud, snowCloudsSpec.icon)
        assertEquals(com.example.model.SkyParticleEffect.SNOW, snowCloudsSpec.particleEffect)

        val snowStormSpec = com.example.model.WmoWeatherMapper.resolve(75, isDay = true)
        assertEquals(WeatherIcons.SnowStorm, snowStormSpec.icon)
        assertEquals(com.example.model.SkyParticleEffect.SNOW_STORM, snowStormSpec.particleEffect)
    }

    @Test
    fun `verify auto refresh interval defaults to 15 minutes and battery saver is enabled by default`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = WeatherPreferences(context)
        val intervals = com.example.model.AutoRefreshInterval.entries
        assertEquals(4, intervals.size)
        assertEquals(com.example.model.AutoRefreshInterval.EVERY_15_MIN, prefs.loadRefreshInterval())
        assertTrue(prefs.loadBatterySaverSync())
    }

    @Test
    fun `verify distinct severe weather alert cards and no swipe instructions in alert messages`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = WeatherRepository(WeatherDatabase.getInstance(context).cityDao())
        val stormCity = SavedCityEntity(
            id = 258576L,
            name = "Larissa",
            regionName = "Thessaly",
            countryName = "Greece",
            latitude = 39.6390,
            longitude = 22.4191,
            cachedWeatherCode = 95,
            cachedTempC = 19.0
        )
        val stormBundle = repo.buildInstantPreviewBundle(stormCity)
        val alerts = SevereWeatherNotifier.evaluateAllActiveAlerts(
            bundle = stormBundle,
            units = WeatherUnits(),
            language = AppLanguage.GREEK
        )
        assertTrue(alerts.isNotEmpty())
        assertEquals(alerts.size, alerts.map { it.id }.distinct().size)
        alerts.forEach { alert ->
            assertFalse("Should not contain Σύρετε δίπλα", alert.message.contains("Σύρετε δίπλα"))
        }

        val liveTestCards = SevereWeatherNotifier.buildLiveTestAlertList(
            bundle = stormBundle,
            units = WeatherUnits(),
            language = AppLanguage.GREEK
        )
        assertEquals(2, liveTestCards.size)
        assertNotEquals(liveTestCards[0].id, liveTestCards[1].id)
        assertEquals(SevereAlertType.THUNDERSTORM, liveTestCards[0].type)
        assertEquals(SevereAlertType.HEAVY_RAIN, liveTestCards[1].type)
    }

    @Test
    fun `verify sky atmosphere presets resolve live, sunrise, sunset, snow clouds, snow storm, and night moon background weather conditions`() {
        val presets = com.example.model.SkyAtmospherePreset.entries
        assertEquals(11, presets.size)

        val overcastPresetSpec = com.example.model.SkyAtmospherePreset.OVERCAST_CLOUDS.resolveVisualSpec(liveCode = 0, liveIsDay = true)
        assertEquals(WeatherIcons.CloudyOvercast, overcastPresetSpec.icon)
        assertEquals(com.example.model.SkyParticleEffect.CLOUDS, overcastPresetSpec.particleEffect)

        val liveSpec = com.example.model.SkyAtmospherePreset.LIVE_GPS.resolveVisualSpec(liveCode = 65, liveIsDay = true)
        assertEquals(com.example.model.SkyParticleEffect.RAIN, liveSpec.particleEffect)

        val sunriseSpec = com.example.model.SkyAtmospherePreset.SUNRISE_DAWN.resolveVisualSpec(liveCode = 0, liveIsDay = true)
        assertEquals(com.example.model.SkyParticleEffect.SUNRISE_DAWN, sunriseSpec.particleEffect)

        val liveSunriseSpec = com.example.model.SkyAtmospherePreset.LIVE_GPS.resolveVisualSpec(
            liveCode = 1,
            liveIsDay = true,
            liveIsSunrise = true
        )
        assertEquals(com.example.model.SkyParticleEffect.SUNRISE_DAWN, liveSunriseSpec.particleEffect)
        assertTrue(com.example.model.WmoWeatherMapper.isSunriseClockTime("06:40", "06:30"))
        assertFalse(com.example.model.WmoWeatherMapper.isSunriseClockTime("13:00", "06:30"))

        val sunsetSpec = com.example.model.SkyAtmospherePreset.SUNSET_TWILIGHT.resolveVisualSpec(liveCode = 0, liveIsDay = true)
        assertEquals(com.example.model.SkyParticleEffect.SUNSET_DUSK, sunsetSpec.particleEffect)
        assertTrue(com.example.model.WmoWeatherMapper.isSunsetClockTime("19:45", "20:05"))
        assertFalse(com.example.model.WmoWeatherMapper.isSunsetClockTime("14:00", "20:05"))

        val stormSpec = com.example.model.SkyAtmospherePreset.THUNDERSTORM.resolveVisualSpec(liveCode = 0, liveIsDay = true)
        assertEquals(com.example.model.SkyParticleEffect.THUNDER, stormSpec.particleEffect)

        val snowSpec = com.example.model.SkyAtmospherePreset.SNOW_CRYSTALS.resolveVisualSpec(liveCode = 0, liveIsDay = true)
        assertEquals(com.example.model.SkyParticleEffect.SNOW, snowSpec.particleEffect)
        assertEquals(WeatherIcons.SnowCloud, snowSpec.icon)

        val snowStormSpec = com.example.model.SkyAtmospherePreset.SNOW_STORM.resolveVisualSpec(liveCode = 0, liveIsDay = true)
        assertEquals(com.example.model.SkyParticleEffect.SNOW_STORM, snowStormSpec.particleEffect)
        assertEquals(WeatherIcons.SnowStorm, snowStormSpec.icon)

        val nightSpec = com.example.model.SkyAtmospherePreset.STARLIT_NIGHT.resolveVisualSpec(liveCode = 0, liveIsDay = true)
        assertEquals(com.example.model.SkyParticleEffect.STARFIELD, nightSpec.particleEffect)
        assertEquals(WeatherIcons.NightsStay, nightSpec.icon)
    }

    @Test
    fun `verify weather icons mapping for sun, sun with clouds, foggy mist, clouds with rain, thunderstorm, and night moon`() {
        val clearSpec = com.example.model.WmoWeatherMapper.resolve(0, isDay = true)
        val mostlySunnySpec = com.example.model.WmoWeatherMapper.resolve(1, isDay = true)
        val partlySunnySpec = com.example.model.WmoWeatherMapper.resolve(2, isDay = true)
        val cloudySpec = com.example.model.WmoWeatherMapper.resolve(3, isDay = true)
        val fogSpec = com.example.model.WmoWeatherMapper.resolve(48, isDay = true)
        val rainSpec = com.example.model.WmoWeatherMapper.resolve(61, isDay = true)
        val thunderSpec = com.example.model.WmoWeatherMapper.resolve(95, isDay = true)
        val clearNightSpec = com.example.model.WmoWeatherMapper.resolve(0, isDay = false)
        val cloudyNightSpec = com.example.model.WmoWeatherMapper.resolve(2, isDay = false)
        val overcastNightSpec = com.example.model.WmoWeatherMapper.resolve(3, isDay = false)

        assertEquals(WeatherIcons.WbSunny, clearSpec.icon)
        assertEquals(WeatherIcons.WbSunny, mostlySunnySpec.icon)
        assertEquals(WeatherIcons.PartlySunny, partlySunnySpec.icon)
        assertEquals(WeatherIcons.CloudyOvercast, cloudySpec.icon)
        assertEquals(WeatherIcons.CloudyOvercast, WeatherIcons.Cloud)
        assertEquals(WeatherIcons.Foggy, fogSpec.icon)
        assertEquals(WeatherIcons.Grain, rainSpec.icon)
        assertEquals(WeatherIcons.Thunderstorm, thunderSpec.icon)
        assertEquals(WeatherIcons.NightsStay, clearNightSpec.icon)
        assertEquals(WeatherIcons.PartlyCloudyNight, cloudyNightSpec.icon)
        assertEquals(WeatherIcons.OvercastNight, overcastNightSpec.icon)
        assertEquals(com.example.model.SkyParticleEffect.CLOUDS, cloudySpec.particleEffect)
        assertEquals(com.example.model.SkyParticleEffect.CLOUDS, cloudyNightSpec.particleEffect)
        assertEquals(com.example.model.SkyParticleEffect.CLOUDS, overcastNightSpec.particleEffect)
        assertTrue(com.example.model.WmoWeatherMapper.isNightHourLabel("22:00"))
        assertTrue(com.example.model.WmoWeatherMapper.isNightHourLabel("03:00"))
        assertFalse(com.example.model.WmoWeatherMapper.isNightHourLabel("11:58"))
        assertEquals(Color.Unspecified, partlySunnySpec.resolvedIconTint())
        assertEquals(Color.Unspecified, cloudySpec.resolvedIconTint())
        assertEquals(Color.Unspecified, fogSpec.resolvedIconTint())
        assertEquals(Color.Unspecified, rainSpec.resolvedIconTint())
        assertEquals(Color.Unspecified, thunderSpec.resolvedIconTint())
        assertEquals(Color.Unspecified, clearNightSpec.resolvedIconTint())
        assertEquals(Color.Unspecified, cloudyNightSpec.resolvedIconTint())
        assertEquals(Color.Unspecified, overcastNightSpec.resolvedIconTint())
    }

    @Test
    fun `verify home screen widgets update and persist bundle state including night moon icon and Greece timezone`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = WeatherRepository(WeatherDatabase.getInstance(context).cityDao())
        val city = SavedCityEntity(
            id = 258576L,
            name = "Larissa",
            regionName = "Thessaly",
            countryName = "Greece",
            latitude = 39.6390,
            longitude = 22.4191,
            cachedWeatherCode = 0,
            cachedTempC = 24.0
        )
        val bundle = repo.buildInstantPreviewBundle(city)
        assertEquals("Europe/Athens", bundle.timezoneId)
        com.example.widget.ZephyrWidgetManager.updateAllWidgetsFromBundle(
            context = context,
            bundle = bundle,
            units = WeatherUnits(),
            language = AppLanguage.ENGLISH,
            alert = null
        )
        assertEquals(R.drawable.ic_widget_sun, com.example.widget.ZephyrWidgetManager.iconResForCode(0, isDay = true))
        assertEquals(R.drawable.ic_widget_moon, com.example.widget.ZephyrWidgetManager.iconResForCode(0, isDay = false))
        assertEquals(R.drawable.ic_widget_partly_cloudy_night, com.example.widget.ZephyrWidgetManager.iconResForCode(2, isDay = false))
        assertEquals(R.drawable.ic_widget_partly_sunny, com.example.widget.ZephyrWidgetManager.iconResForCode(2, isDay = true))
        assertEquals(R.drawable.ic_widget_cloudy, com.example.widget.ZephyrWidgetManager.iconResForCode(3, isDay = true))
        assertEquals(R.drawable.ic_widget_overcast_night, com.example.widget.ZephyrWidgetManager.iconResForCode(3, isDay = false))
        assertEquals(R.drawable.ic_widget_fog, com.example.widget.ZephyrWidgetManager.iconResForCode(45, isDay = true))
        assertEquals(R.drawable.ic_widget_rain, com.example.widget.ZephyrWidgetManager.iconResForCode(61, isDay = true))
        assertEquals(R.drawable.ic_widget_thunderstorm, com.example.widget.ZephyrWidgetManager.iconResForCode(95, isDay = false))
        // Verify dynamic weather-reactive Liquid Glass backgrounds
        assertEquals(
            R.drawable.bg_liquid_glass_clear,
            com.example.widget.ZephyrWidgetManager.resolveLiquidGlassBackgroundRes(0, isDay = true, clockLabel = "13:00")
        )
        assertEquals(
            R.drawable.bg_liquid_glass_sunset,
            com.example.widget.ZephyrWidgetManager.resolveLiquidGlassBackgroundRes(0, isDay = true, clockLabel = "19:20", sunsetLabel = "19:30")
        )
        assertEquals(
            R.drawable.bg_liquid_glass_rain,
            com.example.widget.ZephyrWidgetManager.resolveLiquidGlassBackgroundRes(63, isDay = true, clockLabel = "13:00")
        )
        assertEquals(
            R.drawable.bg_liquid_glass_night,
            com.example.widget.ZephyrWidgetManager.resolveLiquidGlassBackgroundRes(0, isDay = false, clockLabel = "23:00")
        )
    }

    @Test
    fun `verify pull to refresh resets selected hour index and no default city is forced on startup`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = WeatherDatabase.getInstance(context)
        val repo = WeatherRepository(db.cityDao())
        val prefs = WeatherPreferences(context)
        val viewModel = com.example.ui.WeatherViewModel(repo, prefs, context.applicationContext)

        assertTrue("Initial savedCities should be empty so no hardcoded default city is forced", viewModel.uiState.value.savedCities.isEmpty())
        viewModel.selectHourIndex(5)
        assertEquals(5, viewModel.uiState.value.selectedHourIndex)

        val initialKey = viewModel.uiState.value.animationTriggerKey
        viewModel.refreshCurrentWeather()

        assertEquals(0, viewModel.uiState.value.selectedHourIndex)
        assertTrue(viewModel.uiState.value.animationTriggerKey > initialKey)
    }

    @Test
    fun `verify MainActivity launches and renders without crashing`() {
        org.robolectric.Robolectric.buildActivity(MainActivity::class.java).use { controller ->
            controller.create().start().resume()
            val activity = controller.get()
            assertTrue(activity != null)
        }
    }

    @Test
    fun `verify weather particle system builds valid particle specs for all weather conditions`() {
        com.example.model.SkyParticleEffect.entries.forEach { effect ->
            val fullParticles = com.example.ui.components.buildParticlesForEffect(effect, isCompactOverlay = false)
            val compactParticles = com.example.ui.components.buildParticlesForEffect(effect, isCompactOverlay = true)
            assertTrue("Full particles for $effect should not be empty", fullParticles.isNotEmpty())
            assertTrue("Compact particles for $effect should not be empty", compactParticles.isNotEmpty())
            assertTrue(fullParticles.size >= compactParticles.size)
            fullParticles.forEach { p ->
                assertTrue(p.baseX in 0f..1f)
                assertTrue(p.baseY in 0f..1f)
                assertTrue(p.speed > 0f)
                assertTrue(p.baseAlpha > 0f)
            }
        }
    }

    @Test
    fun `verify AdMob banner and app id string resources are configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appId = context.getString(R.string.admob_app_id)
        val bannerId = context.getString(R.string.admob_banner_unit_id)
        assertTrue(appId.startsWith("ca-app-pub-"))
        assertTrue(bannerId.startsWith("ca-app-pub-"))
    }

    @Test
    fun `verify worldwide timezones and IP geolocation city detection resolve accurately`() = kotlinx.coroutines.test.runTest {
        assertEquals("America/New_York", WeatherRepository.resolveEffectiveTimezoneId("America/New_York"))
        assertEquals("Asia/Tokyo", WeatherRepository.resolveEffectiveTimezoneId("Asia/Tokyo"))
        assertEquals("Europe/London", WeatherRepository.resolveEffectiveTimezoneId("Europe/London"))
        assertEquals("GMT", WeatherRepository.resolveEffectiveTimezoneId("GMT"))
        assertEquals("UTC", WeatherRepository.resolveEffectiveTimezoneId("UTC"))
        val expectedDefaultTz = java.util.TimeZone.getDefault().id.takeIf { it.isNotBlank() } ?: "UTC"
        assertEquals(expectedDefaultTz, WeatherRepository.resolveEffectiveTimezoneId("auto"))
        assertEquals(expectedDefaultTz, WeatherRepository.resolveEffectiveTimezoneId(""))
        assertEquals(expectedDefaultTz, WeatherRepository.resolveEffectiveTimezoneId("Not/A_Real_Zone"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val fakeGeoService = object : com.example.network.GeoLocationLookupService {
            override suspend fun detectIpLocation() = com.example.network.GeoIpLocationResponse(
                city = "Tokyo",
                region = "Tokyo",
                country = "Japan",
                latitude = "35.6895",
                longitude = "139.6917",
                timezone = "Asia/Tokyo"
            )

            override suspend fun detectIpLocationBackup() = com.example.network.IpWhoIsResponse(
                success = true,
                city = "Tokyo",
                region = "Tokyo",
                country = "Japan",
                latitude = 35.6895,
                longitude = 139.6917,
                timezone = com.example.network.IpWhoIsTimezoneDto(id = "Asia/Tokyo")
            )

            override suspend fun reverseGeocode(latitude: Double, longitude: Double, language: String) =
                com.example.network.ReverseGeocodeResponse(
                    city = "Tokyo",
                    locality = "Shinjuku",
                    principalSubdivision = "Tokyo",
                    countryName = "Japan"
                )

            override suspend fun searchVillagesAndTowns(
                query: String,
                format: String,
                addressDetails: Int,
                limit: Int,
                acceptLanguage: String,
                userAgent: String
            ) = emptyList<com.example.network.NominatimPlaceDto>()

            override suspend fun getLatestGitHubRelease(
                owner: String,
                repo: String,
                accept: String,
                userAgent: String
            ) = com.example.network.GitHubReleaseResponse(tagName = "v1.2")
        }
        val repo = WeatherRepository(
            cityDao = WeatherDatabase.getInstance(context).cityDao(),
            geoLocationLookupService = fakeGeoService
        )
        val detected = repo.detectCurrentCityByIp("en")
        assertTrue(detected != null)
        assertEquals("Tokyo", detected?.name)
        assertEquals("Japan", detected?.countryName)
        assertEquals("Asia/Tokyo", detected?.timezoneId)
        assertTrue(detected?.isCurrentGps == true)
    }

    @Test
    fun `verify ViewModel detectGpsLocation executes safely without forcing a default city`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = WeatherDatabase.getInstance(context)
        val repo = WeatherRepository(db.cityDao())
        val prefs = WeatherPreferences(context)
        val viewModel = com.example.ui.WeatherViewModel(repo, prefs, context.applicationContext)

        viewModel.detectGpsLocation(context)
        assertTrue(viewModel.uiState.value.suggestedCities.isNotEmpty())
    }

    @Test
    fun `verify initial startup state starts with LoadingState Loading and delays weather fetch until GPS callback`() = kotlinx.coroutines.test.runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = WeatherDatabase.getInstance(context)
        val repo = WeatherRepository(db.cityDao())
        val prefs = WeatherPreferences(context)

        // Default provider must be Multi-Model + Live Radar (BEST_MATCH)
        assertEquals(com.example.model.WeatherProvider.BEST_MATCH, prefs.loadProvider())

        val viewModel = com.example.ui.WeatherViewModel(repo, prefs, context.applicationContext)
        val initialState = viewModel.uiState.value
        assertEquals(com.example.model.WeatherProvider.BEST_MATCH, initialState.selectedProvider)
        assertTrue(
            "Initial loadingState must be LoadingState.Loading so MainActivity starts with an empty scaffold rather than hardcoded weather values",
            initialState.loadingState is com.example.ui.LoadingState.Loading
        )
        assertEquals(null, initialState.primaryBundle)
        assertEquals(
            "Non-essential services must remain deferred until the first UI frame renders",
            com.example.ui.DeferredInitStage.NOT_STARTED,
            viewModel.deferredInitStage.value
        )
        viewModel.onFirstFrameRendered()
        assertTrue(
            "Calling onFirstFrameRendered() should schedule or complete deferred non-essential services",
            viewModel.deferredInitStage.value == com.example.ui.DeferredInitStage.SCHEDULED ||
                viewModel.deferredInitStage.value == com.example.ui.DeferredInitStage.COMPLETED
        )
    }

    @Test
    fun `verify selected weather model persists across sessions and updates active bundle badge`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = WeatherDatabase.getInstance(context)
        val repo = WeatherRepository(db.cityDao())
        val prefs = WeatherPreferences(context)
        val viewModel = com.example.ui.WeatherViewModel(repo, prefs, context.applicationContext)

        viewModel.setWeatherProvider(com.example.model.WeatherProvider.NOAA_GFS)
        assertEquals(com.example.model.WeatherProvider.NOAA_GFS, viewModel.uiState.value.selectedProvider)
        assertEquals(com.example.model.WeatherProvider.NOAA_GFS, prefs.loadProvider())

        viewModel.setWeatherProvider(com.example.model.WeatherProvider.BEST_MATCH)
        assertEquals(com.example.model.WeatherProvider.BEST_MATCH, viewModel.uiState.value.selectedProvider)
        assertEquals(com.example.model.WeatherProvider.BEST_MATCH, prefs.loadProvider())
    }

    @Test
    fun `verify severe weather notifier posts real system notification to NotificationManager`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val application = ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val testAlert = SevereWeatherNotifier.buildLiveTestAlert(
            bundle = null,
            units = WeatherUnits(),
            language = AppLanguage.ENGLISH
        )
        val posted = SevereWeatherNotifier.dispatchSystemNotificationIfPermitted(
            context = context,
            alert = testAlert,
            forceDispatch = true
        )
        assertTrue("Notification should be posted when POST_NOTIFICATIONS is granted", posted)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val shadowNotificationManager = org.robolectric.Shadows.shadowOf(notificationManager)
        assertTrue("Active notifications in NotificationManager should not be empty", shadowNotificationManager.allNotifications.isNotEmpty())
    }

    @Test
    fun `verify 24-hour hourly forecast list provides 24 hours of temperatures and condition icons`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = WeatherRepository(WeatherDatabase.getInstance(context).cityDao())
        val city = repo.getSuggestedCitiesForSelection().first()
        val bundle = repo.buildInstantPreviewBundle(city)

        assertEquals(24, bundle.hourly.size)
        assertEquals("Now", bundle.hourly.first().displayHour)
        bundle.hourly.forEach { hourItem ->
            assertTrue(hourItem.displayHour.isNotBlank())
            assertTrue(hourItem.tempC.isFinite())
            val isNight = !hourItem.isDay || (hourItem.displayHour != "Now" && com.example.model.WmoWeatherMapper.isNightHourLabel(hourItem.displayHour))
            val spec = com.example.model.WmoWeatherMapper.resolve(hourItem.weatherCode, isDay = !isNight)
            assertTrue(spec.localizedLabel(AppLanguage.ENGLISH).isNotBlank())
            assertEquals(Color.Unspecified, spec.resolvedIconTint())
        }
    }

    @Test
    fun `verify Dimos Larisa and municipality prefixes are stripped and removed`() {
        assertEquals("", WeatherRepository.sanitizeCityDisplayName("Dimos Larisa"))
        assertEquals("", WeatherRepository.sanitizeCityDisplayName("Dimos Larissa"))
        assertEquals("", WeatherRepository.sanitizeCityDisplayName("Δήμος Λαρισαίων"))
        assertEquals("Larissa", WeatherRepository.sanitizeCityDisplayName("Larisa"))
        assertEquals("Larissa", WeatherRepository.sanitizeCityDisplayName("Larissa"))
        assertEquals("Λάρισα", WeatherRepository.sanitizeCityDisplayName("Λάρισα"))
        assertEquals("Athens", WeatherRepository.sanitizeCityDisplayName("Dimos Athens"))
        assertEquals("Volos", WeatherRepository.sanitizeCityDisplayName("Municipality of Volos"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = WeatherRepository(WeatherDatabase.getInstance(context).cityDao())
        val nearestLarissa = repo.findNearestKnownCity(39.6390, 22.4191, "en")
        assertEquals("Larissa", nearestLarissa?.first)
        val nearestLarissaEl = repo.findNearestKnownCity(39.6390, 22.4191, "el")
        assertEquals("Λάρισα", nearestLarissaEl?.first)
    }

    @Test
    fun `verify Kato palaiokarua and Καωτ παλαιοκαρθα village search, no Larissa in suggested defaults, and deleted Athens persistence`() = kotlinx.coroutines.test.runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = WeatherPreferences(context)
        val offlineGeocoding = object : com.example.network.OpenMeteoGeocodingService {
            override suspend fun searchCities(query: String, count: Int, language: String, format: String) =
                com.example.network.GeocodingSearchResponse(emptyList())
        }
        val offlineGeoLookup = object : com.example.network.GeoLocationLookupService {
            override suspend fun detectIpLocation() = com.example.network.GeoIpLocationResponse()
            override suspend fun detectIpLocationBackup() = com.example.network.IpWhoIsResponse(success = false)
            override suspend fun reverseGeocode(latitude: Double, longitude: Double, language: String) =
                com.example.network.ReverseGeocodeResponse()
            override suspend fun searchVillagesAndTowns(
                query: String,
                format: String,
                addressDetails: Int,
                limit: Int,
                acceptLanguage: String,
                userAgent: String
            ) = emptyList<com.example.network.NominatimPlaceDto>()

            override suspend fun getLatestGitHubRelease(
                owner: String,
                repo: String,
                accept: String,
                userAgent: String
            ) = com.example.network.GitHubReleaseResponse(tagName = "v1.2")
        }
        val repo = WeatherRepository(
            cityDao = WeatherDatabase.getInstance(context).cityDao(),
            geocodingService = offlineGeocoding,
            geoLocationLookupService = offlineGeoLookup
        )

        assertFalse(
            "Suggested default quick-select cities must not include Larissa",
            repo.getSuggestedCitiesForSelection().any { it.name.equals("Larissa", ignoreCase = true) }
        )

        val resultsGreeklish = repo.searchGlobalCities("Kato palaiokarua")
        assertTrue(
            "Searching 'Kato palaiokarua' must find Κάτω Παλαιοκαρυά",
            resultsGreeklish.any { it.name.contains("Παλαιοκαρυά", ignoreCase = true) || it.name.contains("Palaiokarya", ignoreCase = true) }
        )

        val resultsTypo = repo.searchGlobalCities("Καωτ παλαιοκαρθα")
        assertTrue(
            "Searching 'Καωτ παλαιοκαρθα' must find Κάτω Παλαιοκαρυά",
            resultsTypo.any { it.name.contains("Κάτω Παλαιοκαρυά", ignoreCase = true) }
        )

        val resultsGreek = repo.searchGlobalCities("Κάτω Παλαιοκαρυά")
        assertTrue(
            "Searching 'Κάτω Παλαιοκαρυά' must find Κάτω Παλαιοκαρυά",
            resultsGreek.any { it.name.contains("Παλαιοκαρυά", ignoreCase = true) }
        )

        val village = resultsTypo.first { it.name.contains("Κάτω Παλαιοκαρυά", ignoreCase = true) }
        assertEquals(450.0, village.elevationMeters, 1.0)
        val bundle = repo.buildInstantPreviewBundle(village)
        assertEquals(10, bundle.daily.size)
        bundle.daily.forEach { dayItem ->
            assertTrue("Each day in 10-day forecast must have hourly items for expanded daily hourly forecast window", dayItem.hourly.isNotEmpty())
        }

        prefs.addDeletedCityName("Athens")
        assertTrue(prefs.loadDeletedCityNames().contains("athens"))
        prefs.markInitialGpsSetupCompleted()
        assertTrue(prefs.hasCompletedInitialGpsSetup())
    }

    @Test
    fun `verify location setup screen state and New Year 2026 greeting dismiss`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = WeatherDatabase.getInstance(context)
        val repo = WeatherRepository(db.cityDao())
        val prefs = WeatherPreferences(context)
        val viewModel = com.example.ui.WeatherViewModel(repo, prefs, context.applicationContext)

        viewModel.openLocationSetup()
        assertTrue(viewModel.uiState.value.isLocationSetupOpen)

        viewModel.closeLocationSetup()
        assertFalse(viewModel.uiState.value.isLocationSetupOpen)

        viewModel.dismissNewYearGreetingDialog()
        assertFalse(viewModel.uiState.value.showNewYearGreetingDialog)
        assertTrue(prefs.hasSeenNewYearGreeting2026())
    }

    @Test
    fun `verify background weather sync scheduler does not insert default city when empty`() = kotlinx.coroutines.test.runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = WeatherDatabase.getInstance(context)
        val repo = WeatherRepository(db.cityDao())
        val prefs = WeatherPreferences(context)

        com.example.util.WeatherBackgroundSyncScheduler.scheduleBackgroundSync(context, 15 * 60 * 1000L)
        // When no city is saved, background sync must not insert any default city
        val syncedWhenEmpty = com.example.util.WeatherBackgroundSyncScheduler.performBackgroundWeatherCheckAndNotify(
            context = context,
            forceNotification = true
        )
        assertFalse(syncedWhenEmpty)
        assertTrue(repo.ensureDefaultCitiesSeeded(prefs).isEmpty())
    }

    @Test
    fun `verify Web Mercator satellite tile computation and optimized sky drawable resource`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val drawable = androidx.core.content.ContextCompat.getDrawable(context, R.drawable.img_sky_clear_day)
        assertTrue("Optimized sky backdrop drawable should exist", drawable != null)
        com.example.model.SkyParticleEffect.entries.forEach { effect ->
            assertTrue(
                "Particle field should populate for $effect",
                com.example.ui.components.buildParticlesForEffect(effect, isCompactOverlay = false).isNotEmpty()
            )
        }
        com.example.util.WebcamImageLoader.trimCache()
        com.example.util.WebcamImageLoader.clearCache()
        com.example.util.SatelliteTileLoader.trimMemoryCaches()
        com.example.util.SatelliteTileLoader.clearMemoryCaches()

        val tile = com.example.util.SatelliteTileLoader.computeWebMercatorTile(
            lat = 37.9838,
            lon = 23.7275,
            zoom = 13
        )
        assertEquals(13, tile.zoom)
        assertTrue(tile.centerTileX > 0)
        assertTrue(tile.centerTileY > 0)
        assertTrue(tile.offsetPxX in 0f..256f)
        assertTrue(tile.offsetPxY in 0f..256f)

        // Verify all 4 brand-new Liquid Glass widget labels and formatting helpers
        assertEquals("Zephyr Glance (2×2)", context.getString(R.string.widget_glance_label))
        assertEquals("Zephyr Chrono (4×2)", context.getString(R.string.widget_chrono_label))
        assertEquals("Zephyr Horizon (4×2)", context.getString(R.string.widget_horizon_label))
        assertEquals("Zephyr Command (4×3)", context.getString(R.string.widget_command_label))
        assertEquals("Afternoon", com.example.widget.ZephyrWidgetManager.formatDayPeriodLabel(15, isGreek = false))
        assertEquals("Μεσημέρι", com.example.widget.ZephyrWidgetManager.formatDayPeriodLabel(15, isGreek = true))
        assertEquals("4 km/h", com.example.widget.ZephyrWidgetManager.formatCompactWindSpeed(4.0, WeatherUnits()))
    }

    @Test
    fun `export release apk and verify package id and version tags`() {
        assertEquals("com.jimkapsalis.zephyrweather", BuildConfig.APPLICATION_ID)
        assertEquals("1.60", BuildConfig.VERSION_NAME)
        assertEquals(40, BuildConfig.VERSION_CODE)
        assertEquals("v1.60", com.example.ui.WeatherViewModel.CURRENT_APP_VERSION_TAG)
        assertEquals(40, com.example.ui.WeatherViewModel.CURRENT_APP_BUILD_NUMBER)
        assertEquals("ZephyrWeather.1.60.apk", com.example.ui.WeatherViewModel.CURRENT_APK_FILENAME)
        assertEquals("v1.60", com.example.ui.WeatherViewModel.extractSemanticVersionToken("ZephyrWeather.1.60.apk"))
        assertEquals("v1.6", com.example.ui.WeatherViewModel.extractSemanticVersionToken("Zephyr Weather v1.6 — Official Release"))
        assertTrue(com.example.ui.WeatherViewModel.isRemoteVersionNewer("v1.60", "v1.54"))
        assertTrue(com.example.ui.WeatherViewModel.isRemoteVersionNewer("v1.61", "v1.60"))
        assertTrue(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.61.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("v1.60", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.60.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("v1.54", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.54.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.53.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.52.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.5.10.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.5.4.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.5.3.1.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.5.3.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.5.1.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.5.0.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.4.8.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.4.7.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.4.6.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.4.5.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.4.1.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.4.0.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.3.8.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.3.7.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZephyrWeather.1.2.apk", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("zephyrweather148", "v1.60"))
        assertFalse(com.example.ui.WeatherViewModel.isRemoteVersionNewer("ZEPHYRWEATHER", "v1.60"))

        // Verify drag-to-scrub bottom navigation bar coordinate mapping & clamping
        assertEquals(0, com.example.ui.components.resolveNavTabIndex(-40f, 500f, 5))
        assertEquals(0, com.example.ui.components.resolveNavTabIndex(50f, 500f, 5))
        assertEquals(2, com.example.ui.components.resolveNavTabIndex(250f, 500f, 5))
        assertEquals(4, com.example.ui.components.resolveNavTabIndex(450f, 500f, 5))
        assertEquals(4, com.example.ui.components.resolveNavTabIndex(900f, 500f, 5))
        assertEquals(0f, com.example.ui.components.resolveNavDragFraction(0f, 500f, 5), 0.001f)
        assertEquals(0f, com.example.ui.components.resolveNavDragFraction(50f, 500f, 5), 0.001f)
        assertEquals(2f, com.example.ui.components.resolveNavDragFraction(250f, 500f, 5), 0.001f)
        assertEquals(4f, com.example.ui.components.resolveNavDragFraction(450f, 500f, 5), 0.001f)
        assertEquals(4f, com.example.ui.components.resolveNavDragFraction(700f, 500f, 5), 0.001f)

        // Verify live sunshine remaining / sunrise countdown formatting
        val daySolar = com.example.ui.screens.computeNextSolarCountdown("15:30", "07:00", "18:00", "07:01", isGreek = false)
        assertTrue(daySolar.isDaytime)
        assertEquals(150, daySolar.minutesRemaining)
        assertEquals("Sunset in 2h 30m", daySolar.shortBadgeLabel)
        assertEquals("Sunshine left: 2h 30m • Sunset at 18:00", daySolar.detailLabel)

        val nightSolar = com.example.ui.screens.computeNextSolarCountdown("22:00", "07:00", "18:00", "07:01", isGreek = true)
        assertFalse(nightSolar.isDaytime)
        assertEquals(541, nightSolar.minutesRemaining)
        assertEquals("Ανατολή σε 9ώ 1λ", nightSolar.shortBadgeLabel)

        val preDawnSolar = com.example.ui.screens.computeNextSolarCountdown("05:15", "07:00", "18:00", "07:01", isGreek = false)
        assertFalse(preDawnSolar.isDaytime)
        assertEquals(105, preDawnSolar.minutesRemaining)
        assertEquals("Sunrise in 1h 45m", preDawnSolar.shortBadgeLabel)

        // Verify reworked radar layer titles and dark radar map style
        assertEquals("Precipitation", com.example.model.RadarLayerMode.RAIN.localizedTitle(com.example.model.AppLanguage.ENGLISH))
        assertEquals("Βροχή", com.example.model.RadarLayerMode.RAIN.localizedTitle(com.example.model.AppLanguage.GREEK))
        assertEquals("Wind Flow", com.example.model.RadarLayerMode.WIND.localizedTitle(com.example.model.AppLanguage.ENGLISH))
        assertEquals("dark_radar", com.example.util.SatelliteMapStyle.DARK_RADAR.id)

        // Verify LunarAstronomy real-time moon phase calculations (New Moon, First Quarter, Full Moon)
        val refNewMoonMs = 947_182_440_000L
        val synodicMs = (29.53058867 * 86_400_000.0).toLong()
        val newMoon = com.example.util.LunarAstronomy.compute("06:30", "19:30", "Europe/Athens", refNewMoonMs)
        assertEquals(0, newMoon.illuminationPercent)
        assertEquals("New Moon", newMoon.localizedPhaseName(false))
        assertEquals("Νέα Σελήνη", newMoon.localizedPhaseName(true))

        val fullMoon = com.example.util.LunarAstronomy.compute("06:30", "19:30", "Europe/Athens", refNewMoonMs + synodicMs / 2L)
        assertEquals(100, fullMoon.illuminationPercent)
        assertEquals("Full Moon", fullMoon.localizedPhaseName(false))
        assertEquals("Πανσέληνος", fullMoon.localizedPhaseName(true))

        // Verify cached rain weather code and day/night flag are preserved in instant preview bundle (Build 15 fix)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = WeatherRepository(WeatherDatabase.getInstance(context).cityDao())
        val rainyCity = SavedCityEntity(
            id = 991001L,
            name = "Ioannina",
            regionName = "Epirus",
            countryName = "Greece",
            latitude = 39.6650,
            longitude = 20.8537,
            cachedTempC = 14.0,
            cachedHighC = 17.0,
            cachedLowC = 10.0,
            cachedWeatherCode = 63,
            cachedIsDay = false,
            lastUpdatedEpochMs = System.currentTimeMillis()
        )
        val previewBundle = repo.buildInstantPreviewBundle(rainyCity)
        assertEquals(63, previewBundle.current.weatherCode)
        assertFalse(previewBundle.current.isDay)
        assertEquals(63, previewBundle.hourly.first().weatherCode)
        assertFalse(previewBundle.isLiveNetwork)

        // Verify GPS Auto-Detected Larissa and Searched Larisa / Λάρισα are recognized as the same city (preventing duplicates)
        val gpsLarissa = SavedCityEntity(
            id = WeatherRepository.GPS_CITY_ID,
            name = "Larissa",
            regionName = "Thessaly",
            countryName = "Greece",
            latitude = 39.6390,
            longitude = 22.4191,
            isCurrentGps = true
        )
        val searchedLarisa = SavedCityEntity(
            id = 258576L,
            name = "Larisa",
            regionName = "Thessaly",
            countryName = "Greece",
            latitude = 39.6372,
            longitude = 22.4203,
            isCurrentGps = false
        )
        val searchedGreekLarissa = SavedCityEntity(
            id = 888123L,
            name = "Λάρισα",
            regionName = "Θεσσαλία",
            countryName = "Ελλάδα",
            latitude = 39.6415,
            longitude = 22.4160,
            isCurrentGps = false
        )
        assertTrue(WeatherRepository.areCitiesSameLocation(gpsLarissa, searchedLarisa))
        assertTrue(WeatherRepository.areCitiesSameLocation(gpsLarissa, searchedGreekLarissa))
        assertTrue(WeatherRepository.areCitiesSameLocation(searchedLarisa, searchedGreekLarissa))
        assertEquals("larissa", WeatherRepository.canonicalCityNameKey("Larisa"))
        assertEquals("larissa", WeatherRepository.canonicalCityNameKey("Larissa"))
        assertEquals("larissa", WeatherRepository.canonicalCityNameKey("Λάρισα"))
    }

    @Test
    fun `verify WebcamRepository sanitizes quoted or prefixed Windy API keys`() {
        assertEquals("abc123XYZ", com.example.data.WebcamRepository.sanitizeApiKey("  abc123XYZ \n"))
        assertEquals("abc123XYZ", com.example.data.WebcamRepository.sanitizeApiKey("\"abc123XYZ\""))
        assertEquals("abc123XYZ", com.example.data.WebcamRepository.sanitizeApiKey("WINDY_WEBCAMS_API_KEY=abc123XYZ"))
        assertTrue(com.example.data.WebcamRepository(apiKeyProvider = { "WINDY_WEBCAMS_API_KEY=abc123XYZ" }).isApiKeyConfigured())
        assertFalse(com.example.data.WebcamRepository(apiKeyProvider = { "placeholder" }).isApiKeyConfigured())
    }

    @Test
    fun `verify Windy API v3 Moshi parser handles numeric webcamId and nested player live object`() {
        val sampleJson = """
            {
              "total": 1,
              "webcams": [
                {
                  "webcamId": 1358084658,
                  "status": "active",
                  "title": "Larissa Central Square",
                  "lastUpdatedOn": "2026-12-12T10:15:00.000Z",
                  "location": {
                    "city": "Larissa",
                    "region": "Thessaly",
                    "country": "Greece",
                    "latitude": 39.6390,
                    "longitude": 22.4191
                  },
                  "images": {
                    "current": {
                      "preview": "https://images-webcams.windy.com/58/1358084658/current/preview/1358084658.jpg?token=abc",
                      "toDay": "https://images-webcams.windy.com/58/1358084658/current/today/1358084658.jpg?token=abc"
                    }
                  },
                  "player": {
                    "day": "https://webcams.windy.com/webcams/public/embed/player/1358084658/day",
                    "live": {
                      "embed": "https://webcams.windy.com/webcams/public/embed/player/1358084658/live",
                      "type": "hls"
                    }
                  },
                  "urls": {
                    "detail": "https://www.windy.com/webcams/1358084658"
                  }
                }
              ]
            }
        """.trimIndent()
        val adapter = com.example.network.WindyWebcamNetwork.moshi
            .adapter(com.example.network.WindyWebcamsResponse::class.java)
        val parsed = adapter.fromJson(sampleJson)
        val dto = parsed?.webcams?.firstOrNull()
        assertEquals("1358084658", dto?.webcamId)
        assertEquals(
            "https://webcams.windy.com/webcams/public/embed/player/1358084658/live",
            dto?.player?.live
        )
        assertEquals(
            "https://webcams.windy.com/webcams/public/embed/player/1358084658/day",
            dto?.player?.day
        )
        val mapped = com.example.data.WebcamRepository().mapDtoToWebcam(dto!!, 39.6390, 22.4191)
        assertEquals("Larissa Central Square", mapped?.title)
        assertEquals(
            "https://webcams.windy.com/webcams/public/embed/player/1358084658/live",
            mapped?.playerUrl
        )
    }

    @Test
    fun `verify GitHub Releases app updater selects highest semantic version and resolves valid APK download URL`() {
        val releases = listOf(
            com.example.network.GitHubReleaseResponse(
                tagName = "v1.3.8",
                name = "Zephyr Weather v1.3.8",
                assets = listOf(
                    com.example.network.GitHubReleaseAssetDto(
                        name = "ZephyrWeather.1.3.8.apk",
                        browserDownloadUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v1.3.8/ZephyrWeather.1.3.8.apk",
                        downloadCount = 420
                    )
                )
            ),
            com.example.network.GitHubReleaseResponse(
                tagName = "v2.0.0",
                name = "Zephyr Weather v2.0.0 (Build 34)",
                body = "Next release improvements",
                htmlUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v2.0.0",
                assets = listOf(
                    com.example.network.GitHubReleaseAssetDto(
                        name = "ZephyrWeather.2.0.0.apk",
                        browserDownloadUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v2.0.0/ZephyrWeather.2.0.0.apk",
                        downloadCount = 1510
                    )
                )
            ),
            com.example.network.GitHubReleaseResponse(
                tagName = "v1.5.0",
                name = "Zephyr Weather v1.5.0 (Build 24)",
                assets = listOf(
                    com.example.network.GitHubReleaseAssetDto(
                        name = "ZephyrWeather.1.5.0.apk",
                        browserDownloadUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v1.5.0/ZephyrWeather.1.5.0.apk",
                        downloadCount = 310
                    )
                )
            )
        )

        val resolved = com.example.ui.WeatherViewModel.resolveBestGitHubRelease(
            releases = releases,
            owner = "JimKapsalis",
            repo = "Zephyr-Weather",
            fallbackDownloadFloor = 1803
        )
        assertTrue(resolved != null)
        assertEquals("v2.0.0", resolved!!.versionTag)
        assertEquals("ZephyrWeather.2.0.0.apk", resolved.apkFileName)
        assertEquals(
            "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v2.0.0/ZephyrWeather.2.0.0.apk",
            resolved.downloadUrl
        )
        assertEquals(2240, resolved.totalDownloads)
        val exactSmallTotal = com.example.ui.WeatherViewModel.resolveBestGitHubRelease(
            releases = listOf(
                com.example.network.GitHubReleaseResponse(
                    tagName = "v1.5.6",
                    assets = listOf(
                        com.example.network.GitHubReleaseAssetDto(
                            name = "ZephyrWeather.1.5.6.apk",
                            browserDownloadUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v1.5.6/ZephyrWeather.1.5.6.apk",
                            downloadCount = 87
                        )
                    )
                ),
                com.example.network.GitHubReleaseResponse(
                    tagName = "v1.5.5",
                    assets = listOf(
                        com.example.network.GitHubReleaseAssetDto(
                            name = "ZephyrWeather.1.5.5.apk",
                            browserDownloadUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v1.5.5/ZephyrWeather.1.5.5.apk",
                            downloadCount = 38
                        )
                    )
                )
            ),
            owner = "JimKapsalis",
            repo = "Zephyr-Weather"
        )
        assertEquals(125, exactSmallTotal?.totalDownloads)
        assertTrue(
            com.example.ui.WeatherViewModel.isRemoteVersionNewer(
                resolved.versionTag,
                com.example.ui.WeatherViewModel.CURRENT_APP_VERSION_TAG
            )
        )
        assertEquals(
            "ZephyrWeather.1.5.0.apk",
            com.example.ui.WeatherViewModel.sanitizeApkFileName("path/to/ZephyrWeather.1.5.0.apk")
        )

        // Verify clean v1.5.0 tag always wins over messy legacy tags like zephyrweather150
        val messyVsClean = com.example.ui.WeatherViewModel.resolveBestGitHubRelease(
            releases = listOf(
                com.example.network.GitHubReleaseResponse(
                    tagName = "zephyrweather150",
                    name = "ZephyrWeather 1.5.0",
                    assets = listOf(
                        com.example.network.GitHubReleaseAssetDto(
                            name = "ZephyrWeather.1.5.0.apk",
                            browserDownloadUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/zephyrweather150/ZephyrWeather.1.5.0.apk",
                            downloadCount = 10
                        )
                    )
                ),
                com.example.network.GitHubReleaseResponse(
                    tagName = "v1.5.0",
                    name = "Zephyr Weather v1.5.0 (Build 24)",
                    assets = listOf(
                        com.example.network.GitHubReleaseAssetDto(
                            name = "ZephyrWeather.1.5.0.apk",
                            browserDownloadUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v1.5.0/ZephyrWeather.1.5.0.apk",
                            downloadCount = 20
                        )
                    )
                )
            ),
            owner = "JimKapsalis",
            repo = "Zephyr-Weather"
        )
        assertEquals("v1.5.0", messyVsClean?.versionTag)
        assertEquals(
            "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v1.5.0/ZephyrWeather.1.5.0.apk",
            messyVsClean?.downloadUrl
        )

        // Verify v1.52 beats v1.5.11 and draft/prerelease entries are ignored
        val filtered = com.example.ui.WeatherViewModel.resolveBestGitHubRelease(
            releases = listOf(
                com.example.network.GitHubReleaseResponse(
                    tagName = "v9.9.9",
                    draft = true,
                    assets = listOf(
                        com.example.network.GitHubReleaseAssetDto(
                            name = "ZephyrWeather.9.9.9.apk",
                            browserDownloadUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v9.9.9/ZephyrWeather.9.9.9.apk",
                            downloadCount = 999
                        )
                    )
                ),
                com.example.network.GitHubReleaseResponse(
                    tagName = "v8.0.0",
                    prerelease = true,
                    assets = listOf(
                        com.example.network.GitHubReleaseAssetDto(
                            name = "ZephyrWeather.8.0.0.apk",
                            browserDownloadUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v8.0.0/ZephyrWeather.8.0.0.apk",
                            downloadCount = 500
                        )
                    )
                ),
                com.example.network.GitHubReleaseResponse(
                    tagName = "v1.52",
                    name = "Zephyr Weather v1.52 (Build 34)",
                    assets = listOf(
                        com.example.network.GitHubReleaseAssetDto(
                            name = "ZephyrWeather.1.52.apk",
                            browserDownloadUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v1.52/ZephyrWeather.1.52.apk",
                            downloadCount = 42
                        )
                    )
                ),
                com.example.network.GitHubReleaseResponse(
                    tagName = "v1.5.11",
                    name = "Zephyr Weather v1.5.11 (Build 33)",
                    assets = listOf(
                        com.example.network.GitHubReleaseAssetDto(
                            name = "ZephyrWeather.1.5.11.apk",
                            browserDownloadUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v1.5.11/ZephyrWeather.1.5.11.apk",
                            downloadCount = 100
                        )
                    )
                )
            ),
            owner = "JimKapsalis",
            repo = "Zephyr-Weather"
        )
        assertEquals("v1.52", filtered?.versionTag)
        assertEquals("ZephyrWeather.1.52.apk", filtered?.apkFileName)
        assertEquals(142, filtered?.totalDownloads)

        // Verify error outcomes never falsely report "Up to date"
        val rateLimitedMsg = com.example.ui.WeatherViewModel.formatGitHubUpdateCheckStatus(
            currentTag = "v1.52",
            resolvedTag = "v1.52",
            totalDownloads = 0,
            hasNewerRelease = false,
            remoteResolved = false,
            errorKind = com.example.ui.WeatherViewModel.Companion.GitHubCheckErrorKind.RATE_LIMITED,
            errorCode = 403,
            isGreek = false
        )
        assertFalse(rateLimitedMsg.contains("Up to date", ignoreCase = true))
        assertTrue(rateLimitedMsg.contains("rate limit", ignoreCase = true))

        val networkMsgEl = com.example.ui.WeatherViewModel.formatGitHubUpdateCheckStatus(
            currentTag = "v1.52",
            resolvedTag = "v1.52",
            totalDownloads = 0,
            hasNewerRelease = false,
            remoteResolved = false,
            errorKind = com.example.ui.WeatherViewModel.Companion.GitHubCheckErrorKind.NETWORK_ERROR,
            isGreek = true
        )
        assertFalse(networkMsgEl.contains("τελευταία έκδοση", ignoreCase = true))
        assertTrue(networkMsgEl.contains("GitHub", ignoreCase = true))

        val upToDateMsg = com.example.ui.WeatherViewModel.formatGitHubUpdateCheckStatus(
            currentTag = "v1.52",
            resolvedTag = "v1.52",
            totalDownloads = 142,
            hasNewerRelease = false,
            remoteResolved = true,
            errorKind = null,
            isGreek = false
        )
        assertTrue(upToDateMsg.contains("Up to date (v1.52)"))
    }

    @Test
    fun `verify nocturnal rain at 18_34 resolves night scene and consistent active precipitation outlook`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = WeatherRepository(WeatherDatabase.getInstance(context).cityDao())
        val isNightAt1834 = com.example.ui.screens.resolveIsNightForClock(
            apiIsDay = false,
            clockLabel = "18:34",
            sunriseLabel = "07:32",
            sunsetLabel = "17:05"
        )
        assertTrue("18:34 after 17:05 sunset must resolve as night", isNightAt1834)

        val nightRainSpec = com.example.model.SkyAtmospherePreset.LIVE_GPS.resolveVisualSpec(
            liveCode = 61,
            liveIsDay = !isNightAt1834,
            liveIsSunset = false,
            liveIsSunrise = false
        )
        assertTrue("Night rain visualSpec must have isNight = true", nightRainSpec.isNight)
        assertEquals(com.example.model.SkyParticleEffect.RAIN, nightRainSpec.particleEffect)
        assertEquals("Clouds & Rain", nightRainSpec.localizedLabel(AppLanguage.ENGLISH))

        val rainyNightLarissa = SavedCityEntity(
            id = 258576L,
            name = "Larissa",
            regionName = "Thessalia",
            countryName = "Greece",
            latitude = 39.6390,
            longitude = 22.4191,
            elevationMeters = 72.0,
            cachedTempC = 4.0,
            cachedHighC = 6.0,
            cachedLowC = 0.0,
            cachedWeatherCode = 61,
            cachedIsDay = false,
            lastUpdatedEpochMs = System.currentTimeMillis()
        )
        val bundle = repo.buildInstantPreviewBundle(rainyNightLarissa)
        assertEquals("Precipitation active right now", bundle.rainOutlook.nextRainOnsetLabel)
    }

    @Test
    fun `verify dry or trace model rain codes downgrade to clouds and never falsely report rain`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = WeatherRepository(WeatherDatabase.getInstance(context).cityDao())

        // Open-Meteo often sends WMO 61/51 with 0.0 mm or 0.08 mm trace virga when it is dry outside
        val dryOvercastResolved = repo.resolveBestSnowAndWeatherCode(
            primaryCode = 61,
            secondaryCode = 3,
            tertiaryCode = 3,
            quaternaryCode = 2,
            tempC = 11.0,
            precipMm = 0.0,
            snowfallCm = 0.0,
            precipProb = 35,
            windSpeedKmh = 12.0,
            cloudCover = 88,
            freezingLevelM = 2200.0,
            elevationM = 72.0
        )
        assertEquals("Dry WMO 61 with 0.0 mm must downgrade to overcast (3)", 3, dryOvercastResolved)

        val traceDrizzleResolved = repo.resolveBestSnowAndWeatherCode(
            primaryCode = 51,
            secondaryCode = 2,
            tertiaryCode = 2,
            quaternaryCode = 1,
            tempC = 14.0,
            precipMm = 0.08,
            snowfallCm = 0.0,
            precipProb = 40,
            windSpeedKmh = 10.0,
            cloudCover = 55,
            freezingLevelM = 2600.0,
            elevationM = 72.0
        )
        assertEquals("Trace 0.08 mm drizzle must downgrade to partly cloudy (2)", 2, traceDrizzleResolved)

        // Genuine measurable rain (>= 0.45 mm) must still accurately report rain
        val realRainResolved = repo.resolveBestSnowAndWeatherCode(
            primaryCode = 61,
            secondaryCode = 61,
            tertiaryCode = 61,
            quaternaryCode = 3,
            tempC = 9.0,
            precipMm = 1.2,
            snowfallCm = 0.0,
            precipProb = 80,
            windSpeedKmh = 18.0,
            cloudCover = 95,
            freezingLevelM = 2100.0,
            elevationM = 72.0
        )
        assertEquals("Real measurable 1.2 mm rain must preserve rain code 61", 61, realRainResolved)
    }

    @Test
    fun `verify repeated background and foreground resume cycles stay stable without errors`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = WeatherDatabase.getInstance(context)
        val repo = WeatherRepository(db.cityDao(), diskCache = com.example.data.WeatherBundleDiskCache(context))
        val prefs = com.example.data.WeatherPreferences(context)
        val vm = com.example.ui.WeatherViewModel(repo, prefs, context)

        // Simulate user leaving and returning to the app 4 times in a row
        repeat(4) {
            vm.onAppForegroundChanged(false)
            vm.onAppForegroundChanged(true)
        }
        assertFalse(vm.uiState.value.isLocatingGps)
    }

    @Test
    fun `verify two users in the same town resolve identical canonical coordinates and elevation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = WeatherRepository(WeatherDatabase.getInstance(context).cityDao())

        // Phone A (GPS fix on east side of Larissa with noisy altitude 84m) vs Phone B (searched Larisa with 0m altitude)
        val phoneALarissa = SavedCityEntity(
            id = WeatherRepository.GPS_CITY_ID,
            name = "Larissa",
            regionName = "Thessaly",
            countryName = "Greece",
            latitude = 39.6442,
            longitude = 22.4258,
            elevationMeters = 84.0,
            isCurrentGps = true
        )
        val phoneBLarisa = SavedCityEntity(
            id = 258576L,
            name = "Larisa",
            regionName = "Thessaly",
            countryName = "Greece",
            latitude = 39.6355,
            longitude = 22.4140,
            elevationMeters = 0.0,
            isCurrentGps = false
        )
        assertEquals(
            "Both phones in Larissa must query the exact same canonical coordinates and elevation",
            repo.resolveCanonicalCoordinatesAndElevation(phoneALarissa),
            repo.resolveCanonicalCoordinatesAndElevation(phoneBLarisa)
        )

        // Phone A and Phone B in an unlisted small village ~800m apart with different GPS altitudes
        val phoneAVillage = SavedCityEntity(
            id = 700001L,
            name = "SmallVillageTest",
            regionName = "Epirus",
            countryName = "Greece",
            latitude = 40.1231,
            longitude = 21.3418,
            elevationMeters = 512.0,
            isCurrentGps = true
        )
        val phoneBVillage = SavedCityEntity(
            id = 700002L,
            name = "SmallVillageTest",
            regionName = "Epirus",
            countryName = "Greece",
            latitude = 40.1182,
            longitude = 21.3374,
            elevationMeters = 485.0,
            isCurrentGps = false
        )
        val canonicalA = repo.resolveCanonicalCoordinatesAndElevation(phoneAVillage)
        val canonicalB = repo.resolveCanonicalCoordinatesAndElevation(phoneBVillage)
        assertEquals("Both phones in the same unlisted village must snap to the exact same 0.02° grid point", canonicalA, canonicalB)
        assertEquals("Unlisted villages must delegate elevation to server-side Copernicus DEM (null)", null, canonicalA.third)
    }

    @Test
    fun `verify WebcamRepository checks API key, expands search radius, and sorts closest cameras first`() = kotlinx.coroutines.test.runTest {
        val unconfiguredRepo = com.example.data.WebcamRepository(
            apiKeyProvider = { "placeholder" }
        )
        assertFalse(unconfiguredRepo.isApiKeyConfigured())
        val unconfiguredState = unconfiguredRepo.fetchNearbyWebcams("Larissa", 39.6390, 22.4191)
        assertTrue(unconfiguredState is com.example.data.TownWebcamsUiState.ApiKeyNotConfigured)

        val requestedRadii = mutableListOf<String>()
        val requestedOffsets = mutableListOf<Int>()
        val fakeWindyApi = object : com.example.network.WindyWebcamApiService {
            override suspend fun getNearbyWebcams(
                apiKey: String,
                nearby: String,
                include: String,
                limit: Int,
                offset: Int,
                lang: String?
            ): com.example.network.WindyWebcamsResponse {
                requestedRadii.add(nearby)
                requestedOffsets.add(offset)
                return if (nearby.endsWith(",75")) {
                    com.example.network.WindyWebcamsResponse(total = 0, webcams = emptyList())
                } else {
                    // Simulate 60 cameras paginated across offset=0 (50 items) and offset=50 (10 items)
                    val totalCount = 60
                    val pageItems = if (offset == 0) {
                        (1..50).map { idx ->
                            com.example.network.WindyWebcamDto(
                                webcamId = "cam_$idx",
                                title = if (idx == 1) "Larissa Central Square" else "Thessaly Community Cam #$idx",
                                status = "active",
                                lastUpdatedOn = "2026-12-11T10:20:00Z",
                                location = com.example.network.WindyWebcamLocationDto(
                                    city = if (idx % 2 == 0) "Volos" else "Larissa",
                                    region = "Thessaly",
                                    country = "Greece",
                                    latitude = 39.6390 + (idx * 0.005),
                                    longitude = 22.4191 + (idx * 0.005)
                                ),
                                images = com.example.network.WindyWebcamImagesDto(
                                    current = com.example.network.WindyWebcamImageSetDto(
                                        preview = "https://images-webcams.windy.com/preview/$idx.jpg",
                                        full = "https://images-webcams.windy.com/full/$idx.jpg"
                                    )
                                ),
                                player = com.example.network.WindyWebcamPlayerDto(day = "https://webcams.windy.com/player/$idx/day"),
                                urls = com.example.network.WindyWebcamUrlsDto(detail = "https://www.windy.com/webcams/cam_$idx")
                            )
                        }
                    } else {
                        (51..60).map { idx ->
                            com.example.network.WindyWebcamDto(
                                webcamId = "cam_$idx",
                                title = "Piraeus / Port Cam #$idx",
                                status = "active",
                                lastUpdatedOn = "2026-12-11T10:25:00Z",
                                location = com.example.network.WindyWebcamLocationDto(
                                    city = "Piraeus",
                                    region = "Attica",
                                    country = "Greece",
                                    latitude = 39.6390 + (idx * 0.005),
                                    longitude = 22.4191 + (idx * 0.005)
                                ),
                                images = com.example.network.WindyWebcamImagesDto(
                                    current = com.example.network.WindyWebcamImageSetDto(
                                        preview = "https://images-webcams.windy.com/preview/$idx.jpg",
                                        full = "https://images-webcams.windy.com/full/$idx.jpg"
                                    )
                                )
                            )
                        }
                    }
                    com.example.network.WindyWebcamsResponse(total = totalCount, webcams = pageItems)
                }
            }
        }

        val configuredRepo = com.example.data.WebcamRepository(
            apiService = fakeWindyApi,
            apiKeyProvider = { "test-valid-key-123" }
        )
        assertTrue(configuredRepo.isApiKeyConfigured())
        val state = configuredRepo.fetchNearbyWebcams("Larissa", 39.6390, 22.4191, "en")
        assertTrue(state is com.example.data.TownWebcamsUiState.Ready)
        val ready = state as com.example.data.TownWebcamsUiState.Ready
        assertEquals(com.example.data.WebcamRepository.EXPANDED_RADIUS_KM, ready.radiusKm)
        assertEquals(60, ready.totalAvailable)
        assertEquals(60, ready.cameras.size)
        assertEquals("cam_1", ready.cameras.first().id)
        assertTrue(ready.cameras[0].distanceKm < ready.cameras.last().distanceKm)
        org.junit.Assert.assertNotNull(ready.cameras.first().lastUpdatedEpochMs)
        val athensZone = java.time.ZoneId.of("Europe/Athens")
        assertEquals(
            "12:20",
            com.example.data.WebcamRepository.formatLocalTimeLabel("2026-12-11T10:20:00Z", athensZone)
        )
        val capturedEpochMs = ready.cameras.first().lastUpdatedEpochMs!!
        assertEquals(
            "12:20 • 2m ago",
            com.example.data.WebcamRepository.formatCameraFreshnessLabel(
                lastUpdatedEpochMs = capturedEpochMs,
                fallbackLabel = "",
                isGreek = false,
                nowMs = capturedEpochMs + 120_000L,
                zoneId = athensZone
            )
        )
        assertEquals(
            "12:20 • πριν 2 λ.",
            com.example.data.WebcamRepository.formatCameraFreshnessLabel(
                lastUpdatedEpochMs = capturedEpochMs,
                fallbackLabel = "",
                isGreek = true,
                nowMs = capturedEpochMs + 120_000L,
                zoneId = athensZone
            )
        )
        assertTrue("Pagination must request offset 50 for page 2", requestedOffsets.contains(50))

        // Verify dynamic markdown changelog parser for all future GitHub releases
        val parsedHighlights = com.example.ui.components.parseMarkdownReleaseHighlights(
            "- **All Town Cameras**: View every available camera across Athens, Piraeus, Larissa and worldwide.\n" +
                "- **Fluid Motion**: Upgraded Emphasized Decelerate transitions across every tab."
        )
        assertEquals(2, parsedHighlights.size)
        assertEquals("All Town Cameras", parsedHighlights[0].titleEn)
        assertTrue(parsedHighlights[0].bodyEn.contains("Athens"))
    }

    @Test
    fun `verify background GitHub updater scheduling, end-to-end release check, and What's New version tracking`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = WeatherPreferences(context)

        // 1. Default enabled + schedules JOB_ID_APP_UPDATE_CHECK in JobScheduler
        assertTrue(prefs.loadBackgroundUpdateCheckEnabled())
        com.example.util.WeatherBackgroundSyncScheduler.scheduleBackgroundUpdateCheck(
            context = context,
            enabled = true,
            forceReschedule = true
        )
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as android.app.job.JobScheduler
        val scheduledJob = scheduler.allPendingJobs.firstOrNull {
            it.id == com.example.util.WeatherBackgroundSyncScheduler.JOB_ID_APP_UPDATE_CHECK
        }
        org.junit.Assert.assertNotNull("Background update JobInfo must be scheduled when enabled", scheduledJob)
        assertEquals(
            com.example.util.AppUpdateBackgroundJobService::class.java.name,
            scheduledJob?.service?.className
        )

        // 2. End-to-end background GitHub Releases check discovers a newer release & persists it to disk
        val fakeGitHubApi = object : com.example.network.GeoLocationLookupService {
            override suspend fun detectIpLocation(): com.example.network.GeoIpLocationResponse =
                com.example.network.GeoIpLocationResponse()
            override suspend fun detectIpLocationBackup(): com.example.network.IpWhoIsResponse =
                com.example.network.IpWhoIsResponse()
            override suspend fun reverseGeocode(
                latitude: Double,
                longitude: Double,
                language: String
            ): com.example.network.ReverseGeocodeResponse = com.example.network.ReverseGeocodeResponse()
            override suspend fun searchVillagesAndTowns(
                query: String,
                format: String,
                addressDetails: Int,
                limit: Int,
                acceptLanguage: String,
                userAgent: String
            ): List<com.example.network.NominatimPlaceDto> = emptyList()
            override suspend fun getLatestGitHubRelease(
                owner: String,
                repo: String,
                accept: String,
                userAgent: String
            ): com.example.network.GitHubReleaseResponse = com.example.network.GitHubReleaseResponse(
                tagName = "v2.0.0",
                name = "Zephyr Weather v2.0.0",
                body = "New mountain radar layers and storm alerts",
                htmlUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v2.0.0",
                assets = listOf(
                    com.example.network.GitHubReleaseAssetDto(
                        name = "ZephyrWeather.2.0.0.apk",
                        browserDownloadUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v2.0.0/ZephyrWeather.2.0.0.apk",
                        size = 2_200_000L,
                        downloadCount = 1_420
                    )
                )
            )
            override suspend fun getAllGitHubReleases(
                owner: String,
                repo: String,
                perPage: Int,
                accept: String,
                userAgent: String
            ): List<com.example.network.GitHubReleaseResponse> = listOf(
                getLatestGitHubRelease(owner, repo, accept, userAgent),
                com.example.network.GitHubReleaseResponse(
                    tagName = "v1.5.0",
                    assets = listOf(
                        com.example.network.GitHubReleaseAssetDto(
                            name = "ZephyrWeather.1.5.0.apk",
                            browserDownloadUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v1.5.0/ZephyrWeather.1.5.0.apk",
                            downloadCount = 1_080
                        )
                    )
                )
            )
        }

        val checkResult = com.example.util.WeatherBackgroundSyncScheduler.performBackgroundAppUpdateCheck(
            context = context,
            forceCheck = true,
            apiService = fakeGitHubApi
        )
        assertTrue("Background updater must execute check", checkResult.checked)
        assertTrue("Background updater must detect v2.0.0 as newer than v1.52", checkResult.hasNewerRelease)
        assertEquals("v2.0.0", checkResult.resolvedVersionTag)
        val persistedUpdate = prefs.loadCachedGitHubUpdateInfo()
        org.junit.Assert.assertNotNull("CachedGitHubUpdateInfo must be saved after background discovery", persistedUpdate)
        assertEquals("v2.0.0", persistedUpdate?.versionTag)
        assertEquals(
            "https://github.com/JimKapsalis/Zephyr-Weather/releases/download/v2.0.0/ZephyrWeather.2.0.0.apk",
            persistedUpdate?.downloadUrl
        )
        assertEquals(2_500, persistedUpdate?.totalDownloads)
        assertTrue("Last checked timestamp must be recorded", prefs.loadLastBackgroundUpdateCheckEpochMs() > 0L)

        // 3. Disabling cancels the scheduled job and skips non-forced background checks
        prefs.saveBackgroundUpdateCheckEnabled(false)
        com.example.util.WeatherBackgroundSyncScheduler.scheduleBackgroundUpdateCheck(
            context = context,
            enabled = false,
            forceReschedule = true
        )
        org.junit.Assert.assertNull(
            "Background update JobInfo must be cancelled when disabled",
            scheduler.allPendingJobs.firstOrNull {
                it.id == com.example.util.WeatherBackgroundSyncScheduler.JOB_ID_APP_UPDATE_CHECK
            }
        )
        val skippedResult = com.example.util.WeatherBackgroundSyncScheduler.performBackgroundAppUpdateCheck(
            context = context,
            forceCheck = false,
            apiService = fakeGitHubApi
        )
        assertFalse("Background updater must skip cleanly when user disabled it", skippedResult.checked)

        // 4. What's New last-seen build number tracks upgrades accurately
        assertEquals(0, prefs.loadLastSeenAppVersionCode())
        prefs.saveLastSeenAppVersionCode(com.example.ui.WeatherViewModel.CURRENT_APP_BUILD_NUMBER)
        assertEquals(com.example.ui.WeatherViewModel.CURRENT_APP_BUILD_NUMBER, prefs.loadLastSeenAppVersionCode())

        assertFalse(prefs.hasSeenNewYearGreeting2026())
        prefs.markNewYearGreeting2026Seen()
        assertTrue(prefs.hasSeenNewYearGreeting2026())

        // 5. Verify 5-tab navigation dock & dedicated Cameras tab icons instantiate cleanly
        assertEquals(
            listOf(
                com.example.ui.WeatherNavTab.FORECAST,
                com.example.ui.WeatherNavTab.RADAR,
                com.example.ui.WeatherNavTab.CAMERAS,
                com.example.ui.WeatherNavTab.CITIES,
                com.example.ui.WeatherNavTab.SETTINGS
            ),
            com.example.ui.WeatherNavTab.entries
        )
        org.junit.Assert.assertNotNull(com.example.ui.theme.WeatherIcons.NavCamerasActive)
        org.junit.Assert.assertNotNull(com.example.ui.theme.WeatherIcons.Fullscreen)
    }

    @Test
    fun `verify meteorological accuracy upgrades for pressure, UV, drizzle, Beaufort scale, and Golden Hour`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.WeatherDatabase.getInstance(context)
        val repo = com.example.data.WeatherRepository(db.cityDao())

        // 1. Hypsometric mountain surface pressure -> sea-level pressure reduction (Metsovo ~940m)
        val mslFromMountain = repo.convertSurfacePressureToMsl(
            surfacePressureHpa = 908.0,
            elevationMeters = 940.0,
            tempC = 12.0
        )
        assertTrue(
            "Mountain surface pressure 908 hPa at 940m must reduce to ~1013-1020 hPa MSL (got $mslFromMountain)",
            mslFromMountain in 1012.0..1022.0
        )
        val mslAtSeaLevel = repo.convertSurfacePressureToMsl(1014.5, 0.0, 20.0)
        assertEquals(1014.5, mslAtSeaLevel, 0.01)

        // 2. Solar-arc cloud-attenuated UV fallback
        assertEquals(0.0, repo.estimateSolarUvFallback(0.5f, isDay = false, dailyUvMax = 8.0, cloudCoverPercent = 0), 0.01)
        assertEquals(0.0, repo.estimateSolarUvFallback(0.0f, isDay = true, dailyUvMax = 8.0, cloudCoverPercent = 0), 0.01)
        val clearNoonUv = repo.estimateSolarUvFallback(0.5f, isDay = true, dailyUvMax = 8.0, cloudCoverPercent = 0)
        val overcastNoonUv = repo.estimateSolarUvFallback(0.5f, isDay = true, dailyUvMax = 8.0, cloudCoverPercent = 100)
        assertEquals(8.0, clearNoonUv, 0.1)
        assertTrue("Overcast noon UV ($overcastNoonUv) must be strongly attenuated below clear noon UV ($clearNoonUv)", overcastNoonUv in 1.8..2.6)

        // 3. Light drizzle (0.15 mm) preserved while 0.0 mm dry virga is downgraded to cloud cover
        val preservedDrizzle = repo.resolveBestSnowAndWeatherCode(
            primaryCode = 51,
            secondaryCode = 51,
            tempC = 14.0,
            precipMm = 0.15,
            snowfallCm = 0.0,
            precipProb = 60,
            windSpeedKmh = 12.0,
            cloudCover = 90,
            freezingLevelM = 2500.0,
            elevationM = 50.0
        )
        assertEquals(51, preservedDrizzle)

        val downgradedVirga = repo.resolveBestSnowAndWeatherCode(
            primaryCode = 61,
            secondaryCode = 3,
            tempC = 18.0,
            precipMm = 0.0,
            snowfallCm = 0.0,
            precipProb = 15,
            windSpeedKmh = 8.0,
            cloudCover = 85,
            freezingLevelM = 3000.0,
            elevationM = 50.0
        )
        assertEquals(3, downgradedVirga)

        // 4. Exact WMO Beaufort scale labels
        fun telemetryWithWind(kmh: Double) = com.example.model.CurrentWeatherTelemetry(
            tempC = 20.0, feelsLikeC = 20.0, highC = 24.0, lowC = 15.0,
            weatherCode = 0, isDay = true, humidity = 50, dewPointC = 9.0,
            windSpeedKmh = kmh, windGustsKmh = kmh, windDirectionDeg = 0,
            pressureHpa = 1015.0, visibilityKm = 20.0, cloudCoverPercent = 10,
            uvIndex = 5.0, precipitationMm = 0.0
        )
        assertEquals("Calm (Force 0)", telemetryWithWind(0.5).beaufortLabel)
        assertEquals("Light Air (Force 1)", telemetryWithWind(4.0).beaufortLabel)
        assertEquals("Gentle Breeze (Force 3)", telemetryWithWind(16.0).beaufortLabel)
        assertEquals("Fresh Breeze (Force 5)", telemetryWithWind(34.0).beaufortLabel)
        assertEquals("Near Gale (Force 7)", telemetryWithWind(55.0).beaufortLabel)
        assertEquals("Storm Force (Force 10+)", telemetryWithWind(95.0).beaufortLabel)

        // 5. Golden Hour evening clock (45 minutes before sunset)
        assertEquals("18:45", com.example.ui.screens.computeGoldenHourClock("19:30"))
        assertEquals("17:20", com.example.ui.screens.computeGoldenHourClock("18:05"))
    }

    @Test
    fun `verify v4 notification channels, Windy key sanitization, and webcam sky verification`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

        // 1. Upgraded v4 notification channels use HIGH/DEFAULT importance for heads-up alerts
        SevereWeatherNotifier.ensureChannelsCreated(context)
        val severeChannel = nm.getNotificationChannel(SevereWeatherNotifier.CHANNEL_SEVERE_ALERTS)
        val rainChannel = nm.getNotificationChannel(SevereWeatherNotifier.CHANNEL_RAIN_ALERTS)
        val updateChannel = nm.getNotificationChannel(SevereWeatherNotifier.CHANNEL_APP_UPDATES)
        assertEquals(android.app.NotificationManager.IMPORTANCE_HIGH, severeChannel?.importance)
        assertEquals(android.app.NotificationManager.IMPORTANCE_DEFAULT, rainChannel?.importance)
        assertEquals(android.app.NotificationManager.IMPORTANCE_HIGH, updateChannel?.importance)
        assertTrue(severeChannel?.shouldVibrate() == true)

        // 2. Notification permission prompt flag persists properly
        val prefs = com.example.data.WeatherPreferences(context)
        assertFalse(prefs.hasPromptedNotificationPermission())
        prefs.markNotificationPermissionPrompted()
        assertTrue(prefs.hasPromptedNotificationPermission())

        // 3. Windy API key sanitization handles both key names, quotes, whitespace, and placeholders
        assertEquals("xyz987", com.example.data.WebcamRepository.sanitizeApiKey("WINDY_API_KEY=\"xyz987\"\n"))
        assertEquals("abc123", com.example.data.WebcamRepository.sanitizeApiKey(" 'WINDY_WEBCAMS_API_KEY=abc123' "))
        assertFalse(com.example.data.WebcamRepository(apiKeyProvider = { "placeholder" }).isApiKeyConfigured())
        assertFalse(com.example.data.WebcamRepository(apiKeyProvider = { "your_api_key_here" }).isApiKeyConfigured())
        assertFalse(com.example.data.WebcamRepository(apiKeyProvider = { "WINDY_API_KEY=" }).isApiKeyConfigured())
        assertTrue(com.example.data.WebcamRepository(apiKeyProvider = { "WINDY_API_KEY=realKey12345" }).isApiKeyConfigured())

        // 4. WebcamWeatherVerifier sky classification & safety invariants
        fun buildTestPixels(width: Int, height: Int, skyColor: Int, lowerA: Int, lowerB: Int): IntArray {
            val arr = IntArray(width * height)
            val skyRows = (height * 0.42f).toInt()
            for (y in 0 until height) {
                for (x in 0 until width) {
                    arr[y * width + x] = if (y < skyRows) skyColor else if ((x + y) % 2 == 0) lowerA else lowerB
                }
            }
            return arr
        }

        val clearPixels = buildTestPixels(64, 36, android.graphics.Color.rgb(58, 136, 224), android.graphics.Color.rgb(45, 90, 50), android.graphics.Color.rgb(120, 140, 100))
        val clearMetrics = com.example.util.WebcamWeatherVerifier.analyzePixels(clearPixels, 64, 36)!!
        val clearClass = com.example.util.WebcamWeatherVerifier.classifySkyMetrics(clearMetrics)!!
        assertEquals(com.example.util.WebcamSkyCondition.CLEAR_SKY, clearClass.condition)

        val overcastPixels = buildTestPixels(64, 36, android.graphics.Color.rgb(168, 172, 176), android.graphics.Color.rgb(50, 58, 60), android.graphics.Color.rgb(118, 124, 126))
        val overcastMetrics = com.example.util.WebcamWeatherVerifier.analyzePixels(overcastPixels, 64, 36)!!
        val overcastClass = com.example.util.WebcamWeatherVerifier.classifySkyMetrics(overcastMetrics)!!
        assertEquals(com.example.util.WebcamSkyCondition.OVERCAST, overcastClass.condition)

        val fogPixels = buildTestPixels(64, 36, android.graphics.Color.rgb(196, 198, 200), android.graphics.Color.rgb(184, 186, 188), android.graphics.Color.rgb(208, 210, 212))
        val fogMetrics = com.example.util.WebcamWeatherVerifier.analyzePixels(fogPixels, 64, 36)!!
        val fogClass = com.example.util.WebcamWeatherVerifier.classifySkyMetrics(fogMetrics)!!
        assertEquals(com.example.util.WebcamSkyCondition.FOG_OR_HAZE, fogClass.condition)

        val stormPixels = buildTestPixels(64, 36, android.graphics.Color.rgb(72, 76, 84), android.graphics.Color.rgb(30, 35, 38), android.graphics.Color.rgb(92, 98, 102))
        val stormMetrics = com.example.util.WebcamWeatherVerifier.analyzePixels(stormPixels, 64, 36)!!
        val stormClass = com.example.util.WebcamWeatherVerifier.classifySkyMetrics(stormMetrics)!!
        assertEquals(com.example.util.WebcamSkyCondition.DARK_CLOUDS, stormClass.condition)

        val nightPixels = buildTestPixels(64, 36, android.graphics.Color.rgb(8, 12, 22), android.graphics.Color.rgb(10, 14, 18), android.graphics.Color.rgb(20, 24, 30))
        val nightMetrics = com.example.util.WebcamWeatherVerifier.analyzePixels(nightPixels, 64, 36)!!
        org.junit.Assert.assertNull(com.example.util.WebcamWeatherVerifier.classifySkyMetrics(nightMetrics))

        // Must refine ambiguous daytime sky code (3 -> 0) when confident, but NEVER override thunderstorm (95) or night
        val refinedFromOvercast = com.example.util.WebcamWeatherVerifier.combineClassifications(
            classifications = listOf(clearClass, clearClass),
            currentWmoCode = 3,
            isDay = true
        )
        assertEquals(0, refinedFromOvercast?.refinedWmoCode)

        val thunderstormProtected = com.example.util.WebcamWeatherVerifier.combineClassifications(
            classifications = listOf(clearClass, clearClass),
            currentWmoCode = 95,
            isDay = true
        )
        org.junit.Assert.assertNull(thunderstormProtected?.refinedWmoCode)

        org.junit.Assert.assertNull(
            com.example.util.WebcamWeatherVerifier.combineClassifications(
                classifications = listOf(clearClass, clearClass),
                currentWmoCode = 3,
                isDay = false
            )
        )
    }

    @Test
    fun `clock format defaults to 24h and converts cleanly to 12h with widget and android 16-18 helpers`() = kotlinx.coroutines.runBlocking {
        val defaultUnits = WeatherUnits()
        assertTrue(defaultUnits.use24HourClock)
        assertEquals("00:15", defaultUnits.formatClock("00:15"))
        assertEquals("15:30", defaultUnits.formatClock("15:30"))
        assertEquals("15:00", com.example.widget.ZephyrWidgetManager.formatCompactWidgetHour("15:00", defaultUnits))

        val units12 = WeatherUnits(use24HourClock = false)
        assertEquals("12:15 AM", units12.formatClock("00:15"))
        assertEquals("7:05 AM", units12.formatClock("07:05"))
        assertEquals("12:00 PM", units12.formatClock("12:00"))
        assertEquals("3:30 PM", units12.formatClock("15:30"))
        assertEquals("11:59 PM", units12.formatClock("23:59"))
        assertEquals("3 PM", com.example.widget.ZephyrWidgetManager.formatCompactWidgetHour("15:00", units12))

        assertEquals(R.drawable.bg_liquid_chip_good, com.example.widget.ZephyrWidgetManager.resolveAqiBadgeColors(30).first)
        assertEquals(R.drawable.bg_liquid_chip_mod, com.example.widget.ZephyrWidgetManager.resolveAqiBadgeColors(75).first)
        assertEquals(R.drawable.bg_liquid_chip_high, com.example.widget.ZephyrWidgetManager.resolveAqiBadgeColors(140).first)

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val promotedOk = com.example.util.SevereWeatherNotifier.canPostPromotedNotifications(context)
        assertFalse(promotedOk && !com.example.util.SevereWeatherNotifier.isAndroid16Plus())

        val seenIncludes = mutableListOf<String>()
        val fakeService = object : com.example.network.WindyWebcamApiService {
            override suspend fun getNearbyWebcams(
                apiKey: String,
                nearby: String,
                include: String,
                limit: Int,
                offset: Int,
                lang: String?
            ): com.example.network.WindyWebcamsResponse {
                seenIncludes.add(include)
                if (include != "images,location") {
                    throw retrofit2.HttpException(
                        retrofit2.Response.error<com.example.network.WindyWebcamsResponse>(
                            400,
                            okhttp3.ResponseBody.run {
                                """{"error":"bad include"}""".toByteArray().let { bytes ->
                                    object : okhttp3.ResponseBody() {
                                        override fun contentType(): okhttp3.MediaType? = null
                                        override fun contentLength(): Long = bytes.size.toLong()
                                        override fun source(): okio.BufferedSource = okio.Buffer().write(bytes)
                                    }
                                }
                            }
                        )
                    )
                }
                return com.example.network.WindyWebcamsResponse(
                    total = 1,
                    webcams = listOf(
                        com.example.network.WindyWebcamDto(
                            webcamId = "fallback-cam-1",
                            title = "Athens Center",
                            status = "active",
                            location = com.example.network.WindyWebcamLocationDto(
                                city = "Athens",
                                country = "Greece",
                                latitude = 37.98,
                                longitude = 23.72
                            ),
                            images = com.example.network.WindyWebcamImagesDto(
                                current = com.example.network.WindyWebcamImageSetDto(
                                    preview = "https://images-webcams.windy.com/fallback.jpg"
                                )
                            )
                        )
                    )
                )
            }
        }
        val repo = com.example.data.WebcamRepository(
            apiService = fakeService,
            apiKeyProvider = { "valid-test-windy-key-123456" }
        )
        val result = repo.fetchNearbyWebcams("Athens", 37.98, 23.72, forceRefresh = true)
        assertTrue(result is com.example.data.TownWebcamsUiState.Ready)
        assertEquals(listOf("images,location,player,urls", "images,location,urls", "images,location"), seenIncludes)
    }

    @Test
    fun `verify crash recovery store persists reports, tracks loops, clears state, and onboarding icons load`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.util.CrashRecoveryStore.markHealthyLaunch(context)
        org.junit.Assert.assertNull(com.example.util.CrashRecoveryStore.getPendingCrashReport(context))
        assertEquals(0, com.example.util.CrashRecoveryStore.getConsecutiveCrashCount(context))

        val err = IllegalStateException("Test region setup crash")
        com.example.util.CrashRecoveryStore.recordCrash(context, "main", err, nowMs = 1_000_000L)
        val firstReport = com.example.util.CrashRecoveryStore.getPendingCrashReport(context)
        org.junit.Assert.assertNotNull(firstReport)
        assertTrue(firstReport!!.contains("Test region setup crash"))
        assertTrue(firstReport.contains("v${BuildConfig.VERSION_NAME}"))
        assertEquals(1, com.example.util.CrashRecoveryStore.getConsecutiveCrashCount(context))

        com.example.util.CrashRecoveryStore.recordCrash(context, "main", err, nowMs = 1_010_000L)
        assertEquals(2, com.example.util.CrashRecoveryStore.getConsecutiveCrashCount(context))

        val prefs = WeatherPreferences(context)
        prefs.saveUseFahrenheit(true)
        com.example.util.CrashRecoveryStore.clearSavedAppState(context)
        assertFalse(prefs.loadUnits().useFahrenheit)
        org.junit.Assert.assertNull(com.example.util.CrashRecoveryStore.getPendingCrashReport(context))
        assertEquals(0, com.example.util.CrashRecoveryStore.getConsecutiveCrashCount(context))

        // Ensure every WeatherIcons vector used in onboarding Step 0 & Step 1 builds cleanly
        listOf(
            WeatherIcons.ArrowForward,
            WeatherIcons.ArrowBack,
            WeatherIcons.AutoAwesome,
            WeatherIcons.NavRadarActive,
            WeatherIcons.NotificationsActive,
            WeatherIcons.PartlySunny,
            WeatherIcons.Videocam,
            WeatherIcons.MyLocation,
            WeatherIcons.Search,
            WeatherIcons.Clear,
            WeatherIcons.Close,
            WeatherIcons.LocationOn,
            WeatherIcons.AddCircle
        ).forEach { icon ->
            org.junit.Assert.assertNotNull(icon)
        }
    }

    @Test
    fun `verify sky backdrop, cloud cover reconciliation, and daily rain icons never contradict each other`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = WeatherRepository(WeatherDatabase.getInstance(context).cityDao())

        // 1. Sky backdrop must always match the displayed visualSpec instead of swapping Clear Sky to dark overcast clouds
        val clearDaySpec = com.example.model.WmoWeatherMapper.resolve(code = 0, isDay = true)
        val clearNightSpec = com.example.model.WmoWeatherMapper.resolve(code = 0, isDay = false)
        val partlyCloudyDaySpec = com.example.model.WmoWeatherMapper.resolve(code = 2, isDay = true)
        val overcastDaySpec = com.example.model.WmoWeatherMapper.resolve(code = 3, isDay = true)
        val cloudyNightSpec = com.example.model.WmoWeatherMapper.resolve(code = 2, isDay = false)

        assertEquals(
            com.example.R.drawable.img_sky_clear_day,
            com.example.ui.components.resolveSkyBackdropDrawableRes(clearDaySpec, cloudCoverPercent = 85)
        )
        assertEquals(
            com.example.R.drawable.img_night_moon,
            com.example.ui.components.resolveSkyBackdropDrawableRes(clearNightSpec, cloudCoverPercent = 70)
        )
        assertEquals(
            com.example.R.drawable.img_sky_cloudy_day,
            com.example.ui.components.resolveSkyBackdropDrawableRes(partlyCloudyDaySpec, cloudCoverPercent = 55)
        )
        assertEquals(
            com.example.R.drawable.img_sky_overcast_day,
            com.example.ui.components.resolveSkyBackdropDrawableRes(overcastDaySpec, cloudCoverPercent = 90)
        )
        assertEquals(
            com.example.R.drawable.img_sky_cloudy_night,
            com.example.ui.components.resolveSkyBackdropDrawableRes(cloudyNightSpec, cloudCoverPercent = 65)
        )

        // 2. High cloud cover reconciles stale clear-sky codes so hero text/icon/chip/backdrop stay aligned
        assertEquals(
            3,
            repo.resolveBestSnowAndWeatherCode(
                primaryCode = 0, secondaryCode = null, tempC = 9.0, precipMm = 0.0,
                snowfallCm = 0.0, precipProb = 1, windSpeedKmh = 10.0,
                cloudCover = 82, freezingLevelM = 1800.0, elevationM = 40.0
            )
        )
        assertEquals(
            2,
            repo.resolveBestSnowAndWeatherCode(
                primaryCode = 0, secondaryCode = null, tempC = 9.0, precipMm = 0.0,
                snowfallCm = 0.0, precipProb = 1, windSpeedKmh = 10.0,
                cloudCover = 60, freezingLevelM = 1800.0, elevationM = 40.0
            )
        )
        assertEquals(
            0,
            repo.resolveBestSnowAndWeatherCode(
                primaryCode = 0, secondaryCode = null, tempC = 9.0, precipMm = 0.0,
                snowfallCm = 0.0, precipProb = 1, windSpeedKmh = 10.0,
                cloudCover = 18, freezingLevelM = 1800.0, elevationM = 40.0
            )
        )

        // 3. Negligible daily rain odds (e.g. 1% with <0.8 mm) must not render a rain-cloud icon
        assertEquals(
            2,
            com.example.model.WmoWeatherMapper.resolveDisplayDailyWeatherCode(
                weatherCode = 61, maxPrecipProb = 1, precipSumMm = 0.0
            )
        )
        assertEquals(
            2,
            com.example.model.WmoWeatherMapper.resolveDisplayDailyWeatherCode(
                weatherCode = 51, maxPrecipProb = 10, precipSumMm = 0.5
            )
        )
        assertEquals(
            61,
            com.example.model.WmoWeatherMapper.resolveDisplayDailyWeatherCode(
                weatherCode = 61, maxPrecipProb = 92, precipSumMm = 4.2
            )
        )
        assertEquals(
            73,
            com.example.model.WmoWeatherMapper.resolveDisplayDailyWeatherCode(
                weatherCode = 73, maxPrecipProb = 10, precipSumMm = 0.4
            )
        )

        // 4. Background & hero cloud drift speed scales smoothly with live wind speed (km/h)
        val calmSpeed = com.example.ui.components.resolveCloudDriftSpeedMultiplier(0.0)
        val breezeSpeed = com.example.ui.components.resolveCloudDriftSpeedMultiplier(15.0)
        val strongSpeed = com.example.ui.components.resolveCloudDriftSpeedMultiplier(45.0)
        val galeSpeed = com.example.ui.components.resolveCloudDriftSpeedMultiplier(110.0)
        val fallbackSpeed = com.example.ui.components.resolveCloudDriftSpeedMultiplier(null)
        assertTrue("Expected calm ($calmSpeed) < breeze ($breezeSpeed)", calmSpeed < breezeSpeed)
        assertTrue("Expected breeze ($breezeSpeed) < strong ($strongSpeed)", breezeSpeed < strongSpeed)
        assertTrue("Expected strong ($strongSpeed) < gale ($galeSpeed)", strongSpeed < galeSpeed)
        assertEquals(0.45f, calmSpeed, 0.01f)
        assertEquals(3.60f, galeSpeed, 0.01f)
        assertTrue("Fallback wind speed must stay finite and positive", fallbackSpeed in 0.45f..3.60f)
    }

    @Test
    fun `verify timezone, 12h clock, widget snow icons, startIndex, rain localization, cache key, and version parser fixes`() {
        // 1. Widget snow vs rain icon mapping
        listOf(56, 57, 66, 67, 71, 73, 75, 77, 85, 86).forEach { snowCode ->
            assertEquals(
                "Snow/freezing code $snowCode must use ic_widget_snow",
                R.drawable.ic_widget_snow,
                com.example.widget.ZephyrWidgetManager.iconResForCode(snowCode, isDay = true)
            )
            assertEquals(
                "Night snow/freezing code $snowCode must use ic_widget_snow",
                R.drawable.ic_widget_snow,
                com.example.widget.ZephyrWidgetManager.iconResForCode(snowCode, isDay = false)
            )
        }
        listOf(51, 61, 65, 80, 82).forEach { rainCode ->
            assertEquals(
                "Liquid rain code $rainCode must use ic_widget_rain",
                R.drawable.ic_widget_rain,
                com.example.widget.ZephyrWidgetManager.iconResForCode(rainCode, isDay = true)
            )
        }

        // 2. Widget Greek short day names & city date/period resolution
        assertEquals("Σήμ", com.example.widget.ZephyrWidgetManager.shortDayName("Today", 0, isGreek = true))
        assertEquals("Δευ", com.example.widget.ZephyrWidgetManager.shortDayName("Mon", 1, isGreek = true))
        assertEquals("Παρ", com.example.widget.ZephyrWidgetManager.shortDayName("Fri", 5, isGreek = true))
        assertEquals("Mon", com.example.widget.ZephyrWidgetManager.shortDayName("Mon", 1, isGreek = false))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = WeatherRepository(WeatherDatabase.getInstance(context).cityDao())
        val tokyoBundle = repo.buildInstantPreviewBundle(
            SavedCityEntity(
                id = 999L,
                name = "Tokyo",
                regionName = "Tokyo",
                countryName = "Japan",
                latitude = 35.6895,
                longitude = 139.6917,
                timezoneId = "Asia/Tokyo"
            )
        )
        // 2026-12-26T05:00:00Z -> 14:00 in Asia/Tokyo (Afternoon), 05:00 in GMT (Night/Morning boundary -> Morning)
        val utcInstantMs = 1_798_261_200_000L // 2026-12-26T05:00:00Z
        val tokyoPeriod = com.example.widget.ZephyrWidgetManager.resolveCityDateAndPeriod(tokyoBundle, isGreek = false, nowMillis = utcInstantMs).second
        val gmtPeriod = com.example.widget.ZephyrWidgetManager.resolveCityDateAndPeriod(tokyoBundle.copy(timezoneId = "GMT"), isGreek = false, nowMillis = utcInstantMs).second
        assertEquals("Afternoon", tokyoPeriod)
        assertEquals("Morning", gmtPeriod)

        // 3. 12-hour & 24-hour hourly label formatting and "Now" localization
        val units12 = WeatherUnits(use24HourClock = false)
        val units24 = WeatherUnits(use24HourClock = true)
        assertEquals("Now", units12.formatHourlyLabel("Now", isGreek = false))
        assertEquals("Τώρα", units12.formatHourlyLabel("Now", isGreek = true))
        assertEquals("2:00 PM", units12.formatHourlyLabel("14:00", isGreek = false))
        assertEquals("2 PM", units12.formatHourlyLabel("14:00", isGreek = false, compact12h = true))
        assertEquals("14:00", units24.formatHourlyLabel("14:00", isGreek = false))

        // 4. Solar countdown respects 12-hour clock mode
        val solar12 = com.example.ui.screens.computeNextSolarCountdown("15:30", "07:00", "18:00", "07:01", isGreek = false, use24HourClock = false)
        assertEquals("Sunshine left: 2h 30m • Sunset at 6:00 PM", solar12.detailLabel)

        // 5. RainTimingOutlook localization + 12h clock formatting
        val rainOutlook = com.example.model.RainTimingOutlook(
            hasRainInNext48h = true,
            nextRainOnsetLabel = "Rain expected around 14:00 (80% chance, 12°C, wind 15 km/h)",
            peakRainWindowLabel = "",
            totalRainNext7DaysMm = 6.0,
            peakPrecipProbability = 80,
            rainRiskLevel = "High Rain Chance",
            rainAdvice = "",
            hourlyRainTimeline = listOf(
                com.example.model.HourlyRainPoint("14:00", 80, 1.4, 12.0, 15.0, isRaining = true)
            )
        )
        assertEquals(
            "Rain expected around 2:00 PM (80% chance, 12°C, wind 15 km/h)",
            rainOutlook.localizedOnsetLabel(AppLanguage.ENGLISH, units12)
        )
        assertEquals(
            "Βροχή γύρω στις 2:00 PM (80%, 12°C, άνεμος 15 km/h)",
            rainOutlook.localizedOnsetLabel(AppLanguage.GREEK, units12)
        )
        assertEquals(
            "Βροχή γύρω στις 14:00 (80%, 12°C, άνεμος 15 km/h)",
            rainOutlook.localizedOnsetLabel(AppLanguage.GREEK, units24)
        )

        // 6. startIndex fallback chooses closest past hour on target date instead of jumping blindly to 0
        val sampleTimes = listOf(
            "2026-12-25T23:00",
            "2026-12-26T00:00",
            "2026-12-26T03:00",
            "2026-12-26T06:00",
            "2026-12-26T09:00",
            "2026-12-26T12:00"
        )
        assertEquals(4, WeatherRepository.resolveHourlyStartIndex(sampleTimes, "2026-12-26T09", "2026-12-26T08", "2026-12-26"))
        assertEquals(3, WeatherRepository.resolveHourlyStartIndex(sampleTimes, "2026-12-26T08", "2026-12-26T08", "2026-12-26"))
        assertEquals(1, WeatherRepository.resolveHourlyStartIndex(sampleTimes, null, "2026-12-26T01", "2026-12-26"))

        // 7. Cache key helper produces identical keys for startup & fetch
        val keyA = WeatherRepository.buildBundleCacheKey(10L, com.example.model.WeatherProvider.BEST_MATCH, "2026-12-26", 37.9838, 23.7271)
        val keyB = WeatherRepository.buildBundleCacheKey(10L, com.example.model.WeatherProvider.BEST_MATCH, "2026-12-26", 37.9839, 23.7274)
        assertEquals(keyA, keyB)

        // 8. Version parser ignores file sizes and handles 4-part / prerelease tokens cleanly
        assertEquals("v1.53", com.example.ui.WeatherViewModel.extractSemanticVersionToken("Download 2.4 MB — ZephyrWeather.1.53.apk"))
        assertEquals(null, com.example.ui.WeatherViewModel.extractSemanticVersionToken("APK size 14.2 MB"))
        assertEquals("v1.52.0.1", com.example.ui.WeatherViewModel.extractSemanticVersionToken("v1.52.0.1"))
        assertTrue(com.example.ui.WeatherViewModel.compareSemanticVersions("v1.52.0.1", "v1.52.0") > 0)
        assertEquals(0, com.example.ui.WeatherViewModel.compareSemanticVersions("v1.52-beta", "v1.52"))
    }

    @Test
    fun `verify Florencia Colombia never gets Greece Time and stale Europe Athens rows self heal`() = kotlinx.coroutines.test.runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = WeatherDatabase.getInstance(context)
        val cityDao = db.cityDao()
        cityDao.deleteAllCities()

        // 1. Default SavedCityEntity timezone must be "auto", never hardcoded "Europe/Athens"
        val defaultFlorencia = SavedCityEntity(
            id = 3682465L,
            name = "Florencia",
            regionName = "Caquetá",
            countryName = "Colombia",
            latitude = 1.6144,
            longitude = -75.6062
        )
        assertEquals("auto", defaultFlorencia.timezoneId)
        assertFalse(WeatherRepository.isGreeceLocation("Colombia", 1.6144, -75.6062))
        assertTrue(WeatherRepository.isGreeceLocation("Greece", 37.9838, 23.7275))

        // 2. Plausibility guard rejects Europe/Athens for Colombia and accepts America/Bogota
        assertFalse(WeatherRepository.isTimezoneGeographicallyPlausible("Europe/Athens", 1.6144, -75.6062))
        assertTrue(WeatherRepository.isTimezoneGeographicallyPlausible("America/Bogota", 1.6144, -75.6062))
        assertTrue(WeatherRepository.isTimezoneGeographicallyPlausible("Europe/Athens", 37.9838, 23.7275))
        assertTrue(WeatherRepository.isTimezoneGeographicallyPlausible("Asia/Shanghai", 39.4677, 75.9938)) // Xinjiang UTC+8

        // 3. Coordinate-aware resolver never assigns Europe/Athens to Colombia
        val prevTz = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/Bogota"))
            assertEquals(
                "America/Bogota",
                WeatherRepository.resolveEffectiveTimezoneForCity("Europe/Athens", 1.6144, -75.6062, "Colombia")
            )
            assertEquals(
                "America/Bogota",
                WeatherRepository.resolveEffectiveTimezoneForCity("auto", 1.6144, -75.6062, "Colombia")
            )
            val radarFrame = com.example.util.RainViewerFrame(
                timestampSec = 1_766_750_400L, // 2025-12-26 12:00 UTC -> 07:00 America/Bogota
                path = "/v2/radar/test",
                isNowcast = false
            )
            assertEquals("07:00", radarFrame.formatClockLabel("auto", use24HourClock = true))

            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Athens"))
            assertEquals(
                "GMT-05:00",
                WeatherRepository.resolveEffectiveTimezoneForCity("Europe/Athens", 1.6144, -75.6062, "Colombia")
            )
            assertEquals(
                "Europe/Athens",
                WeatherRepository.resolveEffectiveTimezoneForCity("auto", 39.6390, 22.4191, "Greece")
            )
        } finally {
            java.util.TimeZone.setDefault(prevTz)
        }

        // 4. Existing Room row + disk cache poisoned with Europe/Athens from v1.53 self-heal on startup & fetch
        val poisonedFlorencia = defaultFlorencia.copy(timezoneId = "Europe/Athens")
        cityDao.upsertCity(poisonedFlorencia)
        val diskCache = com.example.data.WeatherBundleDiskCache(context)
        val capturedRequestTimezones = mutableListOf<String>()
        val fakeForecast = object : com.example.network.OpenMeteoForecastService {
            override suspend fun getForecast(
                latitude: Double,
                longitude: Double,
                elevation: Double?,
                current: String,
                minutely15: String?,
                hourly: String,
                daily: String,
                timezone: String,
                forecastDays: Int,
                models: String?,
                cellSelection: String
            ): com.example.network.OpenMeteoForecastResponse {
                capturedRequestTimezones.add(timezone)
                val resolvedTz = if (timezone == "auto") "America/Bogota" else timezone
                val todayIso = WeatherRepository.formatLiveDateIsoInTimezone(resolvedTz)
                return com.example.network.OpenMeteoForecastResponse(
                    latitude = latitude,
                    longitude = longitude,
                    elevation = 242.0,
                    timezone = resolvedTz,
                    current = com.example.network.CurrentDto(
                        time = "${todayIso}T09:00",
                        temperature2m = 27.0,
                        relativeHumidity2m = 72,
                        apparentTemperature = 29.0,
                        isDay = 1,
                        precipitation = 0.0,
                        weatherCode = 2,
                        cloudCover = 45,
                        pressureMsl = 1012.0,
                        windSpeed10m = 8.0,
                        windDirection10m = 120,
                        windGusts10m = 14.0
                    ),
                    hourly = com.example.network.HourlyDto(
                        time = listOf("${todayIso}T09:00", "${todayIso}T10:00"),
                        temperature2m = listOf(27.0, 28.0),
                        apparentTemperature = listOf(29.0, 30.0),
                        precipitationProbability = listOf(20, 25),
                        precipitation = listOf(0.0, 0.0),
                        weatherCode = listOf(2, 2),
                        isDay = listOf(1, 1),
                        windSpeed10m = listOf(8.0, 9.0),
                        uvIndex = listOf(6.0, 7.0),
                        relativeHumidity2m = listOf(72, 70),
                        windGusts10m = listOf(14.0, 15.0),
                        windDirection10m = listOf(120, 125),
                        cloudCover = listOf(45, 50)
                    ),
                    daily = com.example.network.DailyDto(
                        time = listOf(todayIso),
                        weatherCode = listOf(2),
                        temperature2mMax = listOf(31.0),
                        temperature2mMin = listOf(22.0),
                        sunrise = listOf("${todayIso}T05:55"),
                        sunset = listOf("${todayIso}T17:58"),
                        uvIndexMax = listOf(9.0),
                        precipitationSum = listOf(0.5),
                        precipitationProbabilityMax = listOf(30),
                        windSpeed10mMax = listOf(14.0)
                    )
                )
            }
        }
        val fakeAqi = object : com.example.network.OpenMeteoAirQualityService {
            override suspend fun getAirQuality(
                latitude: Double,
                longitude: Double,
                current: String,
                timezone: String
            ): com.example.network.OpenMeteoAirQualityResponse = com.example.network.OpenMeteoAirQualityResponse()
        }
        val repo = WeatherRepository(
            cityDao = cityDao,
            forecastService = fakeForecast,
            airQualityService = fakeAqi,
            diskCache = diskCache
        )

        // Save a poisoned Europe/Athens bundle to disk cache and verify loadCachedBundleFromDisk rejects it
        val poisonedBundle = repo.buildInstantPreviewBundle(defaultFlorencia).copy(
            timezoneId = "Europe/Athens",
            isLiveNetwork = true
        )
        diskCache.saveBundle(poisonedBundle)
        assertEquals(null, repo.loadCachedBundleFromDisk(poisonedFlorencia))

        // Startup seeding heals the Room row from Europe/Athens -> auto
        val healedCities = repo.ensureDefaultCitiesSeeded()
        val healedFlorencia = healedCities.first { it.id == defaultFlorencia.id }
        assertEquals("auto", healedFlorencia.timezoneId)

        // Live fetch sends timezone="auto" even if called with poisoned entity, resolves America/Bogota, and saves it to Room
        val liveBundle = repo.fetchWeatherForCity(poisonedFlorencia, lightweightBackgroundMode = true)
        assertTrue(capturedRequestTimezones.isNotEmpty())
        assertTrue(capturedRequestTimezones.all { it == "auto" })
        assertEquals("America/Bogota", liveBundle.timezoneId)
        val persistedAfterFetch = cityDao.getAllCitiesOnce().first { it.id == defaultFlorencia.id }
        assertEquals("America/Bogota", persistedAfterFetch.timezoneId)
        assertEquals("America/Bogota", repo.loadCachedBundleFromDisk(persistedAfterFetch)?.timezoneId)
    }

    @Test
    fun `verify audit regression fixes across models, repository, astronomy, alerts, and updater`() {
        // 1. Negative wind direction must normalize cleanly without ArrayIndexOutOfBoundsException
        val negWind = com.example.model.CurrentWeatherTelemetry(
            tempC = 20.0,
            feelsLikeC = 20.0,
            highC = 24.0,
            lowC = 14.0,
            humidity = 50,
            dewPointC = 9.0,
            windSpeedKmh = 12.0,
            windGustsKmh = 20.0,
            windDirectionDeg = -45,
            pressureHpa = 1015.0,
            visibilityKm = 10.0,
            uvIndex = 3.0,
            cloudCoverPercent = 10,
            precipitationMm = 0.0,
            weatherCode = 0,
            isDay = true
        )
        assertEquals("NW", negWind.windCardinal)
        assertEquals("N", negWind.copy(windDirectionDeg = -360).windCardinal)

        // 2. Non-Greek homonym "Athens, Georgia" must NOT collide with Athens, Greece (2643710L)
        val athensGreeceId = WeatherRepository.resolveCanonicalCityId("Athens", 37.9838, 23.7275)
        val athensGeorgiaId = WeatherRepository.resolveCanonicalCityId("Athens", 33.9519, -83.3576)
        assertEquals(2643710L, athensGreeceId)
        assertTrue("Athens GA must not collide with Athens Greece", athensGeorgiaId != 2643710L)
        assertTrue("Canonical city ID must always be positive", athensGeorgiaId > 0L)

        // 3. Haversine distance must remain finite for identical and antipodal coordinates
        val samePoint = com.example.data.WebcamRepository.haversineDistanceKm(37.98, 23.72, 37.98, 23.72)
        val antipodal = com.example.data.WebcamRepository.haversineDistanceKm(0.0, 0.0, 0.0, 180.0)
        assertTrue(samePoint.isFinite() && samePoint == 0.0)
        assertTrue(antipodal.isFinite() && antipodal > 19_900.0)

        // 4. LunarAstronomy must parse ISO sunrise/sunset timestamps without silently falling back
        val lunarIso = com.example.util.LunarAstronomy.compute(
            sunriseLabel = "2026-05-01T06:24",
            sunsetLabel = "2026-05-01T20:18",
            timezoneId = "Europe/Athens"
        )
        val lunarPlain = com.example.util.LunarAstronomy.compute(
            sunriseLabel = "06:24",
            sunsetLabel = "20:18",
            timezoneId = "Europe/Athens"
        )
        assertEquals(lunarPlain.moonriseTime, lunarIso.moonriseTime)
        assertEquals(lunarPlain.moonsetTime, lunarIso.moonsetTime)

        // 5. GitHub release selector must pick the newer release's own APK over an older CURRENT_APK_FILENAME asset
        val mixedRelease = com.example.network.GitHubReleaseResponse(
            tagName = "v1.61",
            name = "Zephyr Weather v1.61",
            htmlUrl = "https://github.com/JimKapsalis/Zephyr-Weather/releases/tag/v1.61",
            assets = listOf(
                com.example.network.GitHubReleaseAssetDto(
                    name = com.example.ui.WeatherViewModel.CURRENT_APK_FILENAME,
                    browserDownloadUrl = "https://example.com/old.apk",
                    downloadCount = 10
                ),
                com.example.network.GitHubReleaseAssetDto(
                    name = "ZephyrWeather.1.61.apk",
                    browserDownloadUrl = "https://example.com/new-1.61.apk",
                    downloadCount = 5
                )
            )
        )
        val resolved = com.example.ui.WeatherViewModel.resolveBestGitHubRelease(
            releases = listOf(mixedRelease),
            owner = "JimKapsalis",
            repo = "Zephyr-Weather"
        )
        assertTrue(resolved != null)
        assertEquals("ZephyrWeather.1.61.apk", resolved!!.apkFileName)
        assertEquals("https://example.com/new-1.61.apk", resolved.downloadUrl)

        // 6. SevereWeatherNotifier must respect 12h clock mode and Greek localization for upcoming onset hours
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = WeatherDatabase.getInstance(context)
        val repo = WeatherRepository(db.cityDao())
        val athensEntity = SavedCityEntity(
            id = 2643710L,
            name = "Athens",
            regionName = "Attica",
            countryName = "Greece",
            latitude = 37.9838,
            longitude = 23.7275,
            timezoneId = "Europe/Athens"
        )
        val baseBundle = repo.buildInstantPreviewBundle(athensEntity)
        val stormHour = baseBundle.hourly.first().copy(
            displayHour = "18:00",
            weatherCode = 95,
            precipProbability = 90,
            precipMm = 8.5,
            windSpeedKmh = 35.0,
            windGustsKmh = 55.0
        )
        val stormBundle = baseBundle.copy(
            current = baseBundle.current.copy(weatherCode = 1, precipitationMm = 0.0, windSpeedKmh = 12.0, windGustsKmh = 18.0),
            hourly = listOf(
                baseBundle.hourly.first().copy(displayHour = "Now", weatherCode = 1, precipProbability = 10, precipMm = 0.0),
                stormHour
            )
        )
        val alerts12hEn = com.example.util.SevereWeatherNotifier.evaluateAllActiveAlerts(
            bundle = stormBundle,
            units = WeatherUnits(use24HourClock = false),
            language = com.example.model.AppLanguage.ENGLISH,
            emyAlertsEnabled = true,
            rainAlertsEnabled = true
        )
        assertTrue(
            "12h English alert should format 18:00 as 6:00 PM, got: ${alerts12hEn.map { it.message }}",
            alerts12hEn.any { it.message.contains("6:00 PM") }
        )
        val alertsGr = com.example.util.SevereWeatherNotifier.evaluateAllActiveAlerts(
            bundle = stormBundle,
            units = WeatherUnits(use24HourClock = true),
            language = com.example.model.AppLanguage.GREEK,
            emyAlertsEnabled = true,
            rainAlertsEnabled = true
        )
        assertTrue(
            "Greek alert should localize onset time without raw 'Soon'",
            alertsGr.isNotEmpty() && alertsGr.none { it.message.contains("Soon") }
        )
    }

    @Test
    fun `verify v1_60 5-agency lead-time fusion, multi-station METAR, confidence score, and observatory disk cache`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = WeatherDatabase.getInstance(context)
        val repo = WeatherRepository(db.cityDao())

        // 1. 5-agency lead-time adaptive weighting: short range favors primary HR-LAM, extended favors ECMWF + UKMO
        val shortRangeTemp = repo.blendMetric(
            primary = 20.0,
            secondary = 22.0,
            defaultVal = 20.0,
            useBlend = true,
            tertiary = 20.5,
            quaternary = 20.2,
            quinary = 22.0,
            isExtendedRange = false
        )
        val extendedRangeTemp = repo.blendMetric(
            primary = 20.0,
            secondary = 22.0,
            defaultVal = 20.0,
            useBlend = true,
            tertiary = 20.5,
            quaternary = 20.2,
            quinary = 22.0,
            isExtendedRange = true
        )
        assertTrue(
            "Extended range ($extendedRangeTemp) must shift higher toward ECMWF/UKMO than short range ($shortRangeTemp)",
            extendedRangeTemp > shortRangeTemp
        )

        // 2. Multi-station Cressman METAR fusion: deduplicates duplicate ICAO keeping freshest, filters temperature outlier, applies single-pass lapse rate
        val nowMs = System.currentTimeMillis()
        val nowSec = nowMs / 1000L
        val metarJson = """
            [
              {"icaoId":"LGAV","name":"Athens Intl","lat":37.936,"lon":23.944,"elev":94,"obsTime":${nowSec - 1800},"temp":15.0,"dewp":8.0,"wspd":10,"wdir":180,"altim":1016.0},
              {"icaoId":"LGAV","name":"Athens Intl","lat":37.936,"lon":23.944,"elev":94,"obsTime":${nowSec - 300},"temp":18.0,"dewp":9.0,"wspd":12,"wdir":190,"altim":1017.0},
              {"icaoId":"LGEL","name":"Elefsis AB","lat":38.064,"lon":23.556,"elev":44,"obsTime":${nowSec - 400},"temp":18.4,"dewp":9.2,"wspd":10,"wdir":200,"altim":1016.8},
              {"icaoId":"LGTT","name":"Tatoi Bad Sensor","lat":38.109,"lon":23.784,"elev":239,"obsTime":${nowSec - 300},"temp":29.5,"dewp":5.0,"wspd":8,"wdir":170,"altim":1016.5}
            ]
        """.trimIndent()
        val parsedMetar = com.example.util.MetarStationCalibrator.parseBestStation(
            jsonArray = org.json.JSONArray(metarJson),
            targetLat = 37.9838,
            targetLon = 23.7275,
            targetElevationM = 100.0,
            nowMs = nowMs
        )
        org.junit.Assert.assertNotNull("Multi-station METAR must parse valid nearby airports", parsedMetar)
        assertEquals("LGAV", parsedMetar!!.icaoId) // Closest elevation match (94m vs 100m) + freshest report beats lower-elevation LGEL
        assertEquals(3, parsedMetar.stationCount)
        assertTrue("Contributing ICAOs must include LGAV, LGEL, and LGTT", parsedMetar.contributingIcaos.containsAll(listOf("LGAV", "LGEL", "LGTT")))
        assertTrue("Outlier station 29.5°C must be rejected; blended temp should stay near ~18°C (got ${parsedMetar.tempC})", parsedMetar.tempC!! in 17.5..18.6)

        // 3. Confidence score reflects 5 models + multi-station METAR + tight spread
        val highConfidence = repo.computeForecastConfidencePercent(
            activeModelCount = 5,
            ensembleSpreadTempC = 0.4,
            hasMetarLock = true,
            metarStationCount = 2
        )
        val lowConfidence = repo.computeForecastConfidencePercent(
            activeModelCount = 2,
            ensembleSpreadTempC = 4.5,
            hasMetarLock = false,
            metarStationCount = 0
        )
        assertTrue("5-model tight spread + 2 METAR stations ($highConfidence%) must exceed 2-model wide spread ($lowConfidence%)", highConfidence >= 92 && lowConfidence <= 75)

        // 4. WeatherBundleDiskCache round-trip preserves v1.60 Precision Observatory fields
        val athensEntity = SavedCityEntity(
            id = 2643710L,
            name = "Athens",
            regionName = "Attica",
            countryName = "Greece",
            latitude = 37.9838,
            longitude = 23.7275,
            timezoneId = "Europe/Athens"
        )
        val enrichedBundle = repo.buildInstantPreviewBundle(athensEntity).copy(
            isLiveNetwork = true,
            forecastConfidencePercent = 95,
            modelSnapshots = listOf(
                com.example.model.ModelConsensusSnapshot(
                    id = "ecmwf",
                    name = "ECMWF IFS",
                    shortTag = "ECMWF",
                    resolutionLabel = "0.25°",
                    currentTempC = 18.2,
                    todayHighC = 22.0,
                    todayLowC = 13.5,
                    rainProbNext6h = 10,
                    windSpeedKmh = 14.0,
                    weatherCode = 1,
                    weightPercent = 34,
                    isPrimary = false
                )
            ),
            metarCalibration = com.example.model.MetarCalibrationSummary(
                icaoId = "LGEL",
                stationName = "Elefsis AB",
                stationCount = 2,
                contributingIcaos = listOf("LGEL", "LGAV"),
                distanceKm = 17.5,
                stationElevationM = 44.0,
                observedTempC = 18.0,
                appliedTempDeltaC = -0.3,
                pressureHpa = 1016.9,
                observedAgeMinutes = 6,
                cressmanWeightPercent = 72
            ),
            minutely15Nowcast = listOf(
                com.example.model.Minutely15Point(timeLabel = "14:00", precipMmPerHour = 0.4, snowfallCm = 0.0, weatherCode = 51),
                com.example.model.Minutely15Point(timeLabel = "14:15", precipMmPerHour = 1.6, snowfallCm = 0.0, weatherCode = 61)
            )
        )
        val diskCache = com.example.data.WeatherBundleDiskCache(context)
        diskCache.saveBundle(enrichedBundle)
        val loaded = diskCache.loadBundle(athensEntity.id, enrichedBundle.provider)
        org.junit.Assert.assertNotNull("Disk cache must reload v1.60 enriched bundle", loaded)
        assertEquals(95, loaded!!.forecastConfidencePercent)
        assertEquals(1, loaded.modelSnapshots.size)
        assertEquals("ECMWF IFS", loaded.modelSnapshots.first().name)
        assertEquals("LGEL", loaded.metarCalibration?.icaoId)
        assertEquals(2, loaded.metarCalibration?.stationCount)
        assertEquals(2, loaded.minutely15Nowcast.size)
        assertEquals(1.6, loaded.minutely15Nowcast[1].precipMmPerHour, 0.001)
        diskCache.clearCity(athensEntity.id)
    }

    @Test
    fun `verify v1_60 pro radar 25-point spatial probing, regional extremes, and persisted rain sky across resets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = WeatherPreferences(context)
        val repo = WeatherRepository(WeatherDatabase.getInstance(context).cityDao())

        // 1. Persisted last known sky condition preserves active rain across cold restarts / resets
        prefs.saveLastSkyCondition(weatherCode = 61, isDay = true, cloudCoverPercent = 95)
        val savedSky = prefs.loadLastSkyCondition()
        org.junit.Assert.assertNotNull("Saved sky snapshot must not be null", savedSky)
        assertEquals(61, savedSky!!.weatherCode)
        assertTrue(savedSky.isDay)
        assertEquals(95, savedSky.cloudCoverPercent)

        // 2. Resilient instant preview bundle preserves active rain on Day 0 (never flashing cloudy)
        val rainyCity = SavedCityEntity(
            id = 771002L,
            name = "Larissa",
            regionName = "Thessaly",
            countryName = "Greece",
            latitude = 39.6390,
            longitude = 22.4191,
            cachedWeatherCode = 63,
            cachedTempC = 12.5,
            cachedIsDay = true
        )
        val previewBundle = repo.buildInstantPreviewBundle(rainyCity)
        assertEquals(63, previewBundle.current.weatherCode)
        assertEquals(63, previewBundle.daily.first().weatherCode)

        // 3. 5x5 spatial radar grid probe + regional extremes compute real telemetry
        val size = 5
        val cellCount = size * size
        val temp = FloatArray(cellCount) { idx -> 10f + (idx % size) * 2f }
        val cloud = FloatArray(cellCount) { 70f }
        val windSpeed = FloatArray(cellCount) { idx -> if (idx == 12) 42f else 14f }
        val windU = FloatArray(cellCount) { 8f }
        val windV = FloatArray(cellCount) { -6f }
        val precip = FloatArray(cellCount) { idx -> if (idx == 6) 4.8f else 0.2f }
        val snowfall = FloatArray(cellCount) { 0f }
        val pressure = FloatArray(cellCount) { idx -> 1006f + (idx / size) * 3f }
        val humidity = FloatArray(cellCount) { idx -> 55f + (idx % size) * 8f }
        val windGusts = FloatArray(cellCount) { idx -> if (idx == 12) 64f else 22f }

        val grid = com.example.util.WeatherMapGridField(
            gridSize = size,
            hourCount = 1,
            centerLat = 39.6390,
            centerLon = 22.4191,
            zoom = 9,
            fetchedAtEpochMs = System.currentTimeMillis(),
            tempC = temp,
            cloudTotal = cloud,
            cloudLow = cloud,
            cloudMid = cloud,
            cloudHigh = cloud,
            windSpeedKmh = windSpeed,
            windU = windU,
            windV = windV,
            precipMm = precip,
            snowfallCm = snowfall,
            pressureMslHpa = pressure,
            humidityPercent = humidity,
            windGustsKmh = windGusts
        )

        val centerProbe = grid.sampleProbeAt(0, 0.5f, 0.5f)
        assertEquals(39.6390, centerProbe.latitude, 0.05)
        assertEquals(22.4191, centerProbe.longitude, 0.05)
        assertEquals(14.0, centerProbe.tempC, 0.2)
        assertEquals(42.0, centerProbe.windSpeedKmh, 0.5)
        assertEquals(64.0, centerProbe.windGustsKmh, 0.5)
        assertEquals(1012.0, centerProbe.pressureMslHpa, 0.5)

        val summary = grid.computeRegionalSummary(0)
        assertEquals(10.0, summary.minTempC, 0.01)
        assertEquals(18.0, summary.maxTempC, 0.01)
        assertEquals(42.0, summary.maxWindKmh, 0.01)
        assertEquals(64.0, summary.maxGustKmh, 0.01)
        assertEquals(4.8, summary.maxPrecipMmPerHour, 0.05)
        assertEquals(1006.0, summary.minPressureHpa, 0.01)
        assertEquals(1018.0, summary.maxPressureHpa, 0.01)
        assertTrue("Viewport width in km must be positive", grid.viewportWidthKm() > 50.0)
    }

    private fun syncRealAppScreenshots(assetsDir: java.io.File) {
        val screenshotsDir = java.io.File(assetsDir, "screenshots")
        val mappings = listOf(
            "forecast_hero.jpg" to "screenshot_1_forecast.jpg",
            "hourly_bento.jpg" to "screenshot_2_radar.jpg",
            "settings_updater.jpg" to "screenshot_3_widgets.jpg"
        )
        mappings.forEach { (sourceName, targetName) ->
            val src = java.io.File(screenshotsDir, sourceName)
            if (src.exists() && src.length() > 1000L) {
                src.copyTo(java.io.File(assetsDir, targetName), overwrite = true)
            }
        }
    }
}



