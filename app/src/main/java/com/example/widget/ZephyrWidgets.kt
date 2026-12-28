package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.WeatherBundleDiskCache
import com.example.data.WeatherDatabase
import com.example.data.WeatherPreferences
import com.example.data.WeatherRepository
import com.example.model.AppLanguage
import com.example.model.CityWeatherBundle
import com.example.model.WeatherUnits
import com.example.model.WmoWeatherMapper
import com.example.util.SevereWeatherAlertEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * Coordinates all 4 brand-new weather-reactive Liquid Glass Home Screen Widgets:
 * - [ZephyrGlanceWidgetProvider] (2×2)
 * - [ZephyrChronoWidgetProvider] (4×2)
 * - [ZephyrHorizonWidgetProvider] (4×2)
 * - [ZephyrCommandWidgetProvider] (4×3)
 */
object ZephyrWidgetManager {

    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = Mutex()

    fun resolveLiquidGlassBackgroundRes(
        weatherCode: Int,
        isDay: Boolean,
        clockLabel: String = "",
        sunriseLabel: String = "06:45",
        sunsetLabel: String = "19:30"
    ): Int {
        if (weatherCode >= 51) return R.drawable.bg_liquid_glass_rain
        if (clockLabel.isNotBlank() && (
                WmoWeatherMapper.isSunriseClockTime(clockLabel, sunriseLabel) ||
                WmoWeatherMapper.isSunsetClockTime(clockLabel, sunsetLabel)
            )
        ) {
            return R.drawable.bg_liquid_glass_sunset
        }
        return if (isDay) R.drawable.bg_liquid_glass_clear else R.drawable.bg_liquid_glass_night
    }

    fun iconResForCode(code: Int, isDay: Boolean): Int = when (code) {
        0, 1 -> if (isDay) R.drawable.ic_widget_sun else R.drawable.ic_widget_moon
        2 -> if (isDay) R.drawable.ic_widget_partly_sunny else R.drawable.ic_widget_partly_cloudy_night
        3 -> if (isDay) R.drawable.ic_widget_cloudy else R.drawable.ic_widget_overcast_night
        45, 48 -> R.drawable.ic_widget_fog
        56, 57, 66, 67, 71, 73, 75, 77, 85, 86 -> R.drawable.ic_widget_snow
        in 51..65, in 80..82 -> R.drawable.ic_widget_rain
        95, 96, 99 -> R.drawable.ic_widget_thunderstorm
        else -> if (isDay) R.drawable.ic_widget_cloudy else R.drawable.ic_widget_overcast_night
    }

    fun formatCompactWindSpeed(windKmh: Double, units: WeatherUnits): String {
        return if (units.useMph) {
            "${(windKmh * 0.621371).roundToInt()} mph"
        } else {
            "${windKmh.roundToInt()} km/h"
        }
    }

    fun formatDayPeriodLabel(hour24: Int, isGreek: Boolean): String = when (hour24) {
        in 5..11 -> if (isGreek) "Πρωί" else "Morning"
        in 12..16 -> if (isGreek) "Μεσημέρι" else "Afternoon"
        in 17..20 -> if (isGreek) "Απόγευμα" else "Evening"
        else -> if (isGreek) "Νύχτα" else "Night"
    }

    fun formatCompactWidgetHour(rawHHmm: String, units: WeatherUnits): String {
        if (units.use24HourClock) return rawHHmm
        val formatted = units.formatClock(rawHHmm, includeAmPm = true)
        return formatted.replace(":00 ", " ")
    }

    internal fun resolveAqiBadgeColors(usAqi: Int): Pair<Int, Int> = when {
        usAqi <= 50 -> R.drawable.bg_liquid_chip_good to 0xFFA7F3D0.toInt()
        usAqi <= 100 -> R.drawable.bg_liquid_chip_mod to 0xFFFDE68A.toInt()
        else -> R.drawable.bg_liquid_chip_high to 0xFFFCA5A5.toInt()
    }

    private fun applyClockFormat(
        views: RemoteViews,
        textClockId: Int,
        units: WeatherUnits,
        timezoneId: String? = null
    ) {
        val pattern = if (units.use24HourClock) "HH:mm" else "h:mm a"
        views.setCharSequence(textClockId, "setFormat12Hour", pattern)
        views.setCharSequence(textClockId, "setFormat24Hour", pattern)
        if (!timezoneId.isNullOrBlank()) {
            val effectiveTz = WeatherRepository.resolveEffectiveTimezoneId(timezoneId)
            views.setString(textClockId, "setTimeZone", effectiveTz)
        }
    }

    fun requestPinWidget(
        context: Context,
        providerClass: Class<out AppWidgetProvider>
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return@runCatching false
            val component = ComponentName(context, providerClass)
            manager.requestPinAppWidget(component, null, null)
        }.getOrDefault(false)
    }

    fun updateAllWidgetsFromBundle(
        context: Context,
        bundle: CityWeatherBundle,
        units: WeatherUnits,
        language: AppLanguage,
        @Suppress("UNUSED_PARAMETER") alert: SevereWeatherAlertEvent? = null
    ) {
        val appContext = context.applicationContext ?: context
        val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull() ?: return

        val glanceIds = safeWidgetIds(manager, appContext, ZephyrGlanceWidgetProvider::class.java)
        if (glanceIds.isNotEmpty()) {
            val rv = buildGlanceViews(appContext, bundle, units, language)
            glanceIds.forEach { manager.updateAppWidget(it, rv) }
        }

        val chronoIds = safeWidgetIds(manager, appContext, ZephyrChronoWidgetProvider::class.java)
        if (chronoIds.isNotEmpty()) {
            val rv = buildChronoViews(appContext, bundle, units, language)
            chronoIds.forEach { manager.updateAppWidget(it, rv) }
        }

        val horizonIds = safeWidgetIds(manager, appContext, ZephyrHorizonWidgetProvider::class.java)
        if (horizonIds.isNotEmpty()) {
            val rv = buildHorizonViews(appContext, bundle, units, language)
            horizonIds.forEach { manager.updateAppWidget(it, rv) }
        }

        val commandIds = safeWidgetIds(manager, appContext, ZephyrCommandWidgetProvider::class.java)
        if (commandIds.isNotEmpty()) {
            val rv = buildCommandViews(appContext, bundle, units, language)
            commandIds.forEach { manager.updateAppWidget(it, rv) }
        }
    }

    suspend fun syncAndPushWidgetStateSuspend(
        context: Context,
        timeoutMs: Long = 8_000L
    ): Boolean {
        val appContext = context.applicationContext ?: context
        return withTimeoutOrNull(timeoutMs) {
            refreshMutex.withLock {
                runCatching {
                    val prefs = WeatherPreferences(appContext)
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

                    val effectiveCityTz = WeatherRepository.resolveEffectiveTimezoneForCity(
                        timezoneId = targetCity.timezoneId,
                        latitude = targetCity.latitude,
                        longitude = targetCity.longitude,
                        countryName = targetCity.countryName
                    )
                    val cached = repo.loadCachedBundleFromDisk(targetCity, provider)
                    val cacheHasPlausibleTz = cached != null && WeatherRepository.isTimezoneGeographicallyPlausible(
                        timezoneId = cached.timezoneId,
                        latitude = targetCity.latitude,
                        longitude = targetCity.longitude
                    )
                    val cachedDateKey = cached?.let { WeatherRepository.formatLiveDateIsoInTimezone(it.timezoneId) }
                    val cacheFreshAndSameDay = cacheHasPlausibleTz &&
                        cached.daily.firstOrNull()?.dateIso == cachedDateKey &&
                        (System.currentTimeMillis() - cached.fetchedAtEpochMs) < 30 * 60 * 1000L
                    val bundle = if (cacheFreshAndSameDay) {
                        cached
                    } else {
                        runCatching {
                            repo.fetchWeatherForCity(
                                city = targetCity,
                                provider = provider,
                                forceRefresh = false,
                                lightweightBackgroundMode = true
                            )
                        }.getOrNull()
                            ?: cached
                            ?: repo.buildInstantPreviewBundle(targetCity, provider)
                    }

                    updateAllWidgetsFromBundle(appContext, bundle, units, language)
                    true
                }.getOrDefault(false)
            }
        } ?: false
    }

    internal fun triggerAsyncWidgetRefresh(
        context: Context,
        pendingResult: BroadcastReceiverPendingResult?
    ) {
        val appContext = context.applicationContext ?: context
        val finished = AtomicBoolean(false)
        fun finishOnce() {
            if (finished.compareAndSet(false, true)) {
                runCatching { pendingResult?.finish() }
            }
        }
        widgetScope.launch {
            try {
                val timeoutMs = if (pendingResult != null) 6_500L else 8_000L
                syncAndPushWidgetStateSuspend(appContext, timeoutMs = timeoutMs)
            } finally {
                finishOnce()
            }
        }
    }

    private fun safeWidgetIds(
        manager: AppWidgetManager,
        context: Context,
        clazz: Class<out AppWidgetProvider>
    ): IntArray = runCatching {
        manager.getAppWidgetIds(ComponentName(context, clazz))
    }.getOrDefault(intArrayOf())

    private fun openAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, 4091, intent, flags)
    }

    internal fun resolveCityDateAndPeriod(
        bundle: CityWeatherBundle,
        isGreek: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<String, String> {
        val effectiveTzId = WeatherRepository.resolveEffectiveTimezoneId(bundle.timezoneId)
        val tz = runCatching { TimeZone.getTimeZone(effectiveTzId) }.getOrDefault(TimeZone.getDefault())
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        val locale = if (isGreek) Locale.forLanguageTag("el-GR") else Locale.US
        val dateStr = runCatching {
            SimpleDateFormat("EEE, MMM d", locale).apply { timeZone = tz }.format(Date(nowMillis))
        }.getOrDefault("Today")
        val period = formatDayPeriodLabel(cal.get(Calendar.HOUR_OF_DAY), isGreek)
        return dateStr to period
    }

    internal fun shortDayName(dayLabel: String, index: Int, isGreek: Boolean): String {
        if (index == 0) return if (isGreek) "Σήμ" else "Today"
        val clean = dayLabel.trim()
        if (isGreek) {
            return when (clean.lowercase(Locale.US).take(3)) {
                "tod" -> "Σήμ"
                "mon" -> "Δευ"
                "tue" -> "Τρί"
                "wed" -> "Τετ"
                "thu" -> "Πέμ"
                "fri" -> "Παρ"
                "sat" -> "Σάβ"
                "sun" -> "Κυρ"
                else -> if (clean.length <= 3) clean else clean.take(3)
            }
        }
        return if (clean.length <= 3) clean else clean.take(3)
    }

    private fun shortCondition(bundle: CityWeatherBundle, language: AppLanguage): String {
        return WmoWeatherMapper.resolve(bundle.current.weatherCode, bundle.current.isDay)
            .localizedLabel(language)
    }

    private fun resolveBgRes(bundle: CityWeatherBundle): Int {
        val today = bundle.daily.firstOrNull()
        return resolveLiquidGlassBackgroundRes(
            weatherCode = bundle.current.weatherCode,
            isDay = bundle.current.isDay,
            clockLabel = bundle.currentLocalTimeLabel,
            sunriseLabel = today?.sunriseTime ?: "06:45",
            sunsetLabel = today?.sunsetTime ?: "19:30"
        )
    }

    // 1. Zephyr Glance (2×2)
    internal fun buildGlanceViews(
        context: Context,
        bundle: CityWeatherBundle,
        units: WeatherUnits,
        language: AppLanguage
    ): RemoteViews {
        val isGreek = language == AppLanguage.GREEK
        val views = RemoteViews(context.packageName, R.layout.widget_liquid_glance)
        views.setInt(R.id.widget_glance_root, "setBackgroundResource", resolveBgRes(bundle))
        views.setOnClickPendingIntent(R.id.widget_glance_root, openAppPendingIntent(context))

        views.setTextViewText(R.id.widget_glance_city, bundle.cityName)
        views.setImageViewResource(
            R.id.widget_glance_icon,
            iconResForCode(bundle.current.weatherCode, bundle.current.isDay)
        )
        views.setTextViewText(R.id.widget_glance_temp, units.formatTemp(bundle.current.tempC, false))
        views.setTextViewText(R.id.widget_glance_condition, shortCondition(bundle, language))

        val highStr = units.formatTemp(bundle.current.highC, false)
        val lowStr = units.formatTemp(bundle.current.lowC, false)
        val hiLoLabel = if (isGreek) "Μέγ $highStr · Ελάχ $lowStr" else "H $highStr · L $lowStr"
        views.setTextViewText(R.id.widget_glance_hi_lo, hiLoLabel)

        val rainProb = bundle.hourly.firstOrNull()?.precipProbability
            ?: bundle.daily.firstOrNull()?.maxPrecipProb
            ?: 0
        views.setTextViewText(R.id.widget_glance_rain, "💧 $rainProb%")
        return views
    }

    // 2. Zephyr Chrono (4×2)
    internal fun buildChronoViews(
        context: Context,
        bundle: CityWeatherBundle,
        units: WeatherUnits,
        language: AppLanguage
    ): RemoteViews {
        val isGreek = language == AppLanguage.GREEK
        val views = RemoteViews(context.packageName, R.layout.widget_liquid_chrono)
        views.setInt(R.id.widget_chrono_root, "setBackgroundResource", resolveBgRes(bundle))
        views.setOnClickPendingIntent(R.id.widget_chrono_root, openAppPendingIntent(context))

        applyClockFormat(views, R.id.widget_chrono_clock, units, bundle.timezoneId)
        val (dateStr, period) = resolveCityDateAndPeriod(bundle, isGreek)
        views.setTextViewText(R.id.widget_chrono_date, "$dateStr · $period")
        views.setImageViewResource(
            R.id.widget_chrono_icon,
            iconResForCode(bundle.current.weatherCode, bundle.current.isDay)
        )
        views.setTextViewText(R.id.widget_chrono_temp, units.formatTemp(bundle.current.tempC, false))
        views.setTextViewText(
            R.id.widget_chrono_city_cond,
            "${bundle.cityName} · ${shortCondition(bundle, language)}"
        )

        val timeIds = intArrayOf(
            R.id.widget_chrono_h1_time, R.id.widget_chrono_h2_time,
            R.id.widget_chrono_h3_time, R.id.widget_chrono_h4_time, R.id.widget_chrono_h5_time
        )
        val iconIds = intArrayOf(
            R.id.widget_chrono_h1_icon, R.id.widget_chrono_h2_icon,
            R.id.widget_chrono_h3_icon, R.id.widget_chrono_h4_icon, R.id.widget_chrono_h5_icon
        )
        val tempIds = intArrayOf(
            R.id.widget_chrono_h1_temp, R.id.widget_chrono_h2_temp,
            R.id.widget_chrono_h3_temp, R.id.widget_chrono_h4_temp, R.id.widget_chrono_h5_temp
        )
        val rainIds = intArrayOf(
            R.id.widget_chrono_h1_rain, R.id.widget_chrono_h2_rain,
            R.id.widget_chrono_h3_rain, R.id.widget_chrono_h4_rain, R.id.widget_chrono_h5_rain
        )

        val hours = bundle.hourly.take(5)
        for (i in 0 until 5) {
            val h = hours.getOrNull(i)
            if (h != null) {
                val label = if (i == 0) (if (isGreek) "Τώρα" else "Now") else formatCompactWidgetHour(h.displayHour, units)
                views.setTextViewText(timeIds[i], label)
                views.setImageViewResource(iconIds[i], iconResForCode(h.weatherCode, h.isDay))
                views.setTextViewText(tempIds[i], units.formatTemp(h.tempC, false))
                views.setTextViewText(rainIds[i], "${h.precipProbability}%")
            }
        }
        return views
    }

    // 3. Zephyr Horizon (4×2)
    internal fun buildHorizonViews(
        context: Context,
        bundle: CityWeatherBundle,
        units: WeatherUnits,
        language: AppLanguage
    ): RemoteViews {
        val isGreek = language == AppLanguage.GREEK
        val views = RemoteViews(context.packageName, R.layout.widget_liquid_horizon)
        views.setInt(R.id.widget_horizon_root, "setBackgroundResource", resolveBgRes(bundle))
        views.setOnClickPendingIntent(R.id.widget_horizon_root, openAppPendingIntent(context))

        views.setTextViewText(R.id.widget_horizon_city, bundle.cityName)
        val today = bundle.daily.firstOrNull()
        val solarSpan = if (today != null && today.sunriseTime.isNotBlank() && today.sunsetTime.isNotBlank()) {
            val sr = units.formatClock(today.sunriseTime, includeAmPm = !units.use24HourClock)
            val ss = units.formatClock(today.sunsetTime, includeAmPm = !units.use24HourClock)
            " · $sr–$ss"
        } else {
            ""
        }
        views.setTextViewText(R.id.widget_horizon_meta, "${shortCondition(bundle, language)}$solarSpan")
        val aqiVal = bundle.airQuality.usAqi
        val (aqiBgRes, aqiTextColor) = resolveAqiBadgeColors(aqiVal)
        views.setInt(R.id.widget_horizon_aqi, "setBackgroundResource", aqiBgRes)
        views.setTextColor(R.id.widget_horizon_aqi, aqiTextColor)
        views.setTextViewText(R.id.widget_horizon_aqi, "AQI $aqiVal")
        views.setTextViewText(R.id.widget_horizon_temp, units.formatTemp(bundle.current.tempC, false))
        val sunPct = (bundle.sunProgressFraction * 100f).roundToInt().coerceIn(0, 100)
        views.setProgressBar(R.id.widget_horizon_solar_progress, 100, sunPct, false)

        val nameIds = intArrayOf(
            R.id.widget_horizon_d1_name, R.id.widget_horizon_d2_name,
            R.id.widget_horizon_d3_name, R.id.widget_horizon_d4_name, R.id.widget_horizon_d5_name
        )
        val iconIds = intArrayOf(
            R.id.widget_horizon_d1_icon, R.id.widget_horizon_d2_icon,
            R.id.widget_horizon_d3_icon, R.id.widget_horizon_d4_icon, R.id.widget_horizon_d5_icon
        )
        val tempIds = intArrayOf(
            R.id.widget_horizon_d1_temps, R.id.widget_horizon_d2_temps,
            R.id.widget_horizon_d3_temps, R.id.widget_horizon_d4_temps, R.id.widget_horizon_d5_temps
        )
        val rainIds = intArrayOf(
            R.id.widget_horizon_d1_rain, R.id.widget_horizon_d2_rain,
            R.id.widget_horizon_d3_rain, R.id.widget_horizon_d4_rain, R.id.widget_horizon_d5_rain
        )

        val days = bundle.daily.take(5)
        for (i in 0 until 5) {
            val d = days.getOrNull(i)
            if (d != null) {
                views.setTextViewText(nameIds[i], shortDayName(d.dayLabel, i, isGreek))
                views.setImageViewResource(iconIds[i], iconResForCode(d.weatherCode, true))
                val hi = units.formatTemp(d.maxTempC, false)
                val lo = units.formatTemp(d.minTempC, false)
                views.setTextViewText(tempIds[i], "$hi/$lo")
                views.setTextViewText(rainIds[i], "${d.maxPrecipProb}%")
            }
        }
        return views
    }

    // 4. Zephyr Command (4×3)
    internal fun buildCommandViews(
        context: Context,
        bundle: CityWeatherBundle,
        units: WeatherUnits,
        language: AppLanguage
    ): RemoteViews {
        val isGreek = language == AppLanguage.GREEK
        val views = RemoteViews(context.packageName, R.layout.widget_liquid_command)
        views.setInt(R.id.widget_cmd_root, "setBackgroundResource", resolveBgRes(bundle))
        views.setOnClickPendingIntent(R.id.widget_cmd_root, openAppPendingIntent(context))

        applyClockFormat(views, R.id.widget_cmd_clock, units, bundle.timezoneId)
        val (dateStr, _) = resolveCityDateAndPeriod(bundle, isGreek)
        views.setTextViewText(R.id.widget_cmd_city_date, "${bundle.cityName} · $dateStr")
        views.setImageViewResource(
            R.id.widget_cmd_icon,
            iconResForCode(bundle.current.weatherCode, bundle.current.isDay)
        )
        views.setTextViewText(R.id.widget_cmd_temp, units.formatTemp(bundle.current.tempC, false))
        val hi = units.formatTemp(bundle.current.highC, false)
        val lo = units.formatTemp(bundle.current.lowC, false)
        views.setTextViewText(
            R.id.widget_cmd_cond_hl,
            "${shortCondition(bundle, language)} · $hi/$lo"
        )

        // Telemetry row
        views.setTextViewText(R.id.widget_cmd_feels_label, if (isGreek) "ΑΙΣΘΗΣΗ" else "FEELS LIKE")
        views.setTextViewText(R.id.widget_cmd_feels_val, units.formatTemp(bundle.current.feelsLikeC, false))
        views.setTextViewText(R.id.widget_cmd_wind_label, if (isGreek) "ΑΝΕΜΟΣ" else "WIND")
        views.setTextViewText(R.id.widget_cmd_wind_val, formatCompactWindSpeed(bundle.current.windSpeedKmh, units))
        val cmdAqi = bundle.airQuality.usAqi
        val (cmdAqiBg, cmdAqiColor) = resolveAqiBadgeColors(cmdAqi)
        views.setInt(R.id.widget_cmd_aqi_box, "setBackgroundResource", cmdAqiBg)
        views.setTextColor(R.id.widget_cmd_hum_val, cmdAqiColor)
        views.setTextViewText(R.id.widget_cmd_hum_label, if (isGreek) "ΥΓΡ · AQI" else "HUM · AQI")
        views.setTextViewText(R.id.widget_cmd_hum_val, "${bundle.current.humidity}% · $cmdAqi")

        // 4-hour strip
        val hTimeIds = intArrayOf(
            R.id.widget_cmd_h1_time, R.id.widget_cmd_h2_time,
            R.id.widget_cmd_h3_time, R.id.widget_cmd_h4_time
        )
        val hIconIds = intArrayOf(
            R.id.widget_cmd_h1_icon, R.id.widget_cmd_h2_icon,
            R.id.widget_cmd_h3_icon, R.id.widget_cmd_h4_icon
        )
        val hTempIds = intArrayOf(
            R.id.widget_cmd_h1_temp, R.id.widget_cmd_h2_temp,
            R.id.widget_cmd_h3_temp, R.id.widget_cmd_h4_temp
        )
        val hours = bundle.hourly.take(4)
        for (i in 0 until 4) {
            val h = hours.getOrNull(i)
            if (h != null) {
                val label = if (i == 0) (if (isGreek) "Τώρα" else "Now") else formatCompactWidgetHour(h.displayHour, units)
                views.setTextViewText(hTimeIds[i], label)
                views.setImageViewResource(hIconIds[i], iconResForCode(h.weatherCode, h.isDay))
                val t = units.formatTemp(h.tempC, false)
                views.setTextViewText(hTempIds[i], "$t · ${h.precipProbability}%")
            }
        }

        // 4-day outlook row
        val dNameIds = intArrayOf(
            R.id.widget_cmd_d1_name, R.id.widget_cmd_d2_name,
            R.id.widget_cmd_d3_name, R.id.widget_cmd_d4_name
        )
        val dIconIds = intArrayOf(
            R.id.widget_cmd_d1_icon, R.id.widget_cmd_d2_icon,
            R.id.widget_cmd_d3_icon, R.id.widget_cmd_d4_icon
        )
        val dTempIds = intArrayOf(
            R.id.widget_cmd_d1_temps, R.id.widget_cmd_d2_temps,
            R.id.widget_cmd_d3_temps, R.id.widget_cmd_d4_temps
        )
        val nextDays = if (bundle.daily.size >= 5) bundle.daily.drop(1).take(4) else bundle.daily.take(4)
        for (i in 0 until 4) {
            val d = nextDays.getOrNull(i)
            if (d != null) {
                val localizedDay = shortDayName(d.dayLabel, index = if (bundle.daily.size >= 5) i + 1 else i, isGreek = isGreek)
                views.setTextViewText(dNameIds[i], localizedDay)
                views.setImageViewResource(dIconIds[i], iconResForCode(d.weatherCode, true))
                val dHi = units.formatTemp(d.maxTempC, false).replace("°", "")
                val dLo = units.formatTemp(d.minTempC, false).replace("°", "")
                views.setTextViewText(dTempIds[i], "$dHi/$dLo")
            }
        }
        return views
    }
}

internal typealias BroadcastReceiverPendingResult = android.content.BroadcastReceiver.PendingResult

abstract class BaseLiquidWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = runCatching { goAsync() }.getOrNull()
        ZephyrWidgetManager.triggerAsyncWidgetRefresh(context, pendingResult)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val pendingResult = runCatching { goAsync() }.getOrNull()
        ZephyrWidgetManager.triggerAsyncWidgetRefresh(context, pendingResult)
    }
}

class ZephyrGlanceWidgetProvider : BaseLiquidWidgetProvider()

class ZephyrChronoWidgetProvider : BaseLiquidWidgetProvider()

class ZephyrHorizonWidgetProvider : BaseLiquidWidgetProvider()

class ZephyrCommandWidgetProvider : BaseLiquidWidgetProvider()
