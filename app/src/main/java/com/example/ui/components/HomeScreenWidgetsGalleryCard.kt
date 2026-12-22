package com.example.ui.components

import android.appwidget.AppWidgetProvider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.CityWeatherBundle
import com.example.model.WeatherUnits
import com.example.model.WmoWeatherMapper
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.WeatherIcons
import com.example.ui.theme.ZephyrGlassCard
import com.example.widget.ZephyrChronoWidgetProvider
import com.example.widget.ZephyrCommandWidgetProvider
import com.example.widget.ZephyrGlanceWidgetProvider
import com.example.widget.ZephyrHorizonWidgetProvider
import com.example.widget.ZephyrWidgetManager

private data class LiquidWidgetStudioEntry(
    val id: String,
    val titleEn: String,
    val titleGr: String,
    val descEn: String,
    val descGr: String,
    val sizeBadge: String,
    val accent: Color,
    val providerClass: Class<out AppWidgetProvider>
)

@Composable
fun HomeScreenWidgetsGalleryCard(
    bundle: CityWeatherBundle?,
    units: WeatherUnits,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isGreek = language == AppLanguage.GREEK
    var pinFeedback by remember { mutableStateOf<String?>(null) }

    val cityName = bundle?.cityName ?: if (isGreek) "Αθήνα" else "Athens"
    val shortTemp = bundle?.let { units.formatTemp(it.current.tempC, false) } ?: "22°"
    val feelsTemp = bundle?.let { units.formatTemp(it.current.feelsLikeC, false) } ?: "21°"
    val highStr = bundle?.let { units.formatTemp(it.current.highC, false) } ?: "25°"
    val lowStr = bundle?.let { units.formatTemp(it.current.lowC, false) } ?: "14°"
    val condLabel = bundle?.let {
        WmoWeatherMapper.resolve(it.current.weatherCode, it.current.isDay).localizedLabel(language)
    } ?: if (isGreek) "Αίθριος" else "Clear Sky"
    val aqiVal = bundle?.airQuality?.usAqi ?: 32
    val humidity = bundle?.current?.humidity ?: 48
    val windCompact = bundle?.let {
        ZephyrWidgetManager.formatCompactWindSpeed(it.current.windSpeedKmh, units)
    } ?: "12 km/h"
    val clockLabel = units.formatClock(bundle?.currentLocalTimeLabel ?: "14:30")
    val rainNow = bundle?.hourly?.firstOrNull()?.precipProbability
        ?: bundle?.daily?.firstOrNull()?.maxPrecipProb
        ?: 10
    val solarWindow = bundle?.daily?.firstOrNull()?.let {
        if (it.sunriseTime.isNotBlank() && it.sunsetTime.isNotBlank()) {
            "${units.formatClock(it.sunriseTime)}–${units.formatClock(it.sunsetTime)}"
        } else null
    } ?: "${units.formatClock("06:55")}–${units.formatClock("19:35")}"
    val sunPct = ((bundle?.sunProgressFraction ?: 0.58f)).coerceIn(0f, 1f)

    val entries = remember {
        listOf(
            LiquidWidgetStudioEntry(
                id = "glance",
                titleEn = "Zephyr Glance",
                titleGr = "Zephyr Glance",
                descEn = "Weather-reactive liquid glass tile with live temp, condition, high/low, and rain %",
                descGr = "Γυάλινο πλακίδιο που προσαρμόζεται στον καιρό με θερμοκρασία, μέγ/ελάχ και % βροχής",
                sizeBadge = "2×2",
                accent = CyanZephyr,
                providerClass = ZephyrGlanceWidgetProvider::class.java
            ),
            LiquidWidgetStudioEntry(
                id = "chrono",
                titleEn = "Zephyr Chrono",
                titleGr = "Zephyr Chrono",
                descEn = "Live digital clock paired with current weather and a 5-hour liquid glass strip",
                descGr = "Ζωντανό ψηφιακό ρολόι με τρέχοντα καιρό και 5ωρη γυάλινη λωρίδα πρόγνωσης",
                sizeBadge = "4×2",
                accent = CyanGlow,
                providerClass = ZephyrChronoWidgetProvider::class.java
            ),
            LiquidWidgetStudioEntry(
                id = "horizon",
                titleEn = "Zephyr Horizon",
                titleGr = "Zephyr Horizon",
                descEn = "Current temp, sunrise/sunset window, US AQI chip, and 5-day liquid glass outlook",
                descGr = "Θερμοκρασία, ανατολή/δύση, δείκτης AQI και 5ήμερη γυάλινη πρόγνωση",
                sizeBadge = "4×2",
                accent = AmberSol,
                providerClass = ZephyrHorizonWidgetProvider::class.java
            ),
            LiquidWidgetStudioEntry(
                id = "command",
                titleEn = "Zephyr Command",
                titleGr = "Zephyr Command",
                descEn = "Flagship dashboard: clock, feels-like, wind, humidity/AQI, 4-hour & 4-day outlook",
                descGr = "Πλήρης πίνακας: ρολόι, αίσθηση, άνεμος, υγρασία/AQI, 4ωρη & 4ήμερη πρόγνωση",
                sizeBadge = "4×3",
                accent = EmeraldBreeze,
                providerClass = ZephyrCommandWidgetProvider::class.java
            )
        )
    }

    ZephyrGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_screen_widgets_gallery_card"),
        cornerRadius = 30.dp,
        accentColor = CyanZephyr,
        elevated = true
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = WeatherIcons.AutoAwesome,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isGreek) "Liquid Glass Widget Studio" else "Liquid Glass Widget Studio",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = CyanZephyr.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = if (isGreek) "4 ΑΝΑΝΕΩΜΕΝΑ WIDGETS" else "4 REDESIGNED",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = CyanGlow,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            entries.forEach { entry ->
                val itemBorderBrush = remember(entry.accent) {
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.52f),
                            entry.accent.copy(alpha = 0.62f),
                            Color.White.copy(alpha = 0.16f),
                            entry.accent.copy(alpha = 0.36f)
                        )
                    )
                }
                val itemFillBrush = remember(entry.accent) {
                    Brush.linearGradient(
                        colors = listOf(
                            entry.accent.copy(alpha = 0.20f),
                            Color(0xFF0E2542).copy(alpha = 0.58f),
                            Color(0xFF061326).copy(alpha = 0.72f)
                        )
                    )
                }

                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.15.dp, itemBorderBrush),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("widget_gallery_item_${entry.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(itemFillBrush)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Top Row: Title + Size Badge + Add Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (isGreek) entry.titleGr else entry.titleEn,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = entry.accent.copy(alpha = 0.24f),
                                        border = BorderStroke(0.9.dp, entry.accent.copy(alpha = 0.65f))
                                    ) {
                                        Text(
                                            text = entry.sizeBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = entry.accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (isGreek) entry.descGr else entry.descEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.80f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = entry.accent.copy(alpha = 0.28f),
                                border = BorderStroke(
                                    width = 1.15.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.68f),
                                            entry.accent.copy(alpha = 0.88f)
                                        )
                                    )
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        val requested = ZephyrWidgetManager.requestPinWidget(
                                            context = context,
                                            providerClass = entry.providerClass
                                        )
                                        pinFeedback = if (requested) {
                                            if (isGreek) {
                                                "Άνοιξε το παράθυρο προσθήκης για «${entry.titleGr}»."
                                            } else {
                                                "Opened Home Screen prompt for \"${entry.titleEn}\"."
                                            }
                                        } else {
                                            if (isGreek) {
                                                "Πατήστε παρατεταμένα στην Αρχική Οθόνη → Widgets → Zephyr Weather."
                                            } else {
                                                "Long-press your Home Screen → Widgets → Zephyr Weather to place it."
                                            }
                                        }
                                    }
                                    .testTag("pin_widget_button_${entry.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = WeatherIcons.AddCircle,
                                        contentDescription = if (isGreek) "Προσθήκη widget" else "Add widget",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isGreek) "Προσθήκη" else "Add",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Live Mini Liquid Glass Preview Tile
                        LiquidWidgetMiniPreview(
                            id = entry.id,
                            accent = entry.accent,
                            cityName = cityName,
                            shortTemp = shortTemp,
                            feelsTemp = feelsTemp,
                            highStr = highStr,
                            lowStr = lowStr,
                            condLabel = condLabel,
                            clockLabel = clockLabel,
                            rainNow = rainNow,
                            aqiVal = aqiVal,
                            humidity = humidity,
                            windCompact = windCompact,
                            solarWindow = solarWindow,
                            sunFraction = sunPct,
                            isGreek = isGreek
                        )
                    }
                }
            }

            if (!pinFeedback.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CyanZephyr.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = pinFeedback.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidWidgetMiniPreview(
    id: String,
    accent: Color,
    cityName: String,
    shortTemp: String,
    feelsTemp: String,
    highStr: String,
    lowStr: String,
    condLabel: String,
    clockLabel: String,
    rainNow: Int,
    aqiVal: Int,
    humidity: Int,
    windCompact: String,
    solarWindow: String,
    sunFraction: Float,
    isGreek: Boolean
) {
    val aqiAccent = when {
        aqiVal <= 50 -> EmeraldBreeze
        aqiVal <= 100 -> AmberSol
        else -> MaterialTheme.colorScheme.error
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF06162B).copy(alpha = 0.84f),
        border = BorderStroke(1.1.dp, accent.copy(alpha = 0.50f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        when (id) {
            "glance" -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 13.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(cityName, style = MaterialTheme.typography.labelSmall, color = CyanGlow, fontWeight = FontWeight.Bold)
                        Text(shortTemp, style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Light)
                        Text(condLabel, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.80f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.11f),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.24f))
                        ) {
                            Text(
                                text = "H $highStr · L $lowStr",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CyanZephyr.copy(alpha = 0.26f),
                            border = BorderStroke(0.8.dp, CyanGlow.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = "💧 $rainNow%",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanGlow,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            "chrono" -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(clockLabel, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(22.dp)
                                .background(Color.White.copy(alpha = 0.24f))
                        )
                        Text("$shortTemp · $cityName", style = MaterialTheme.typography.labelMedium, color = CyanGlow, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        listOf(
                            (if (isGreek) "Τώρα" else "Now") to shortTemp,
                            "+1h" to shortTemp,
                            "+2h" to highStr,
                            "+3h" to shortTemp,
                            "+4h" to lowStr
                        ).forEachIndexed { idx, (label, temp) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (idx == 0) CyanZephyr.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(0.9.dp, if (idx == 0) CyanGlow else Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1)
                                    Text(temp, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            "horizon" -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "$cityName · $solarWindow",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanGlow,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = aqiAccent.copy(alpha = 0.22f),
                            border = BorderStroke(0.8.dp, aqiAccent.copy(alpha = 0.65f))
                        ) {
                            Text(
                                "AQI $aqiVal",
                                style = MaterialTheme.typography.labelSmall,
                                color = aqiAccent,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(shortTemp, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    // Solar daylight progress bar mirror
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.18f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(sunFraction)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(listOf(CyanZephyr, AmberSol))
                                )
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val days = if (isGreek) listOf("Σήμ", "Δευ", "Τρι", "Τετ", "Πεμ") else listOf("Today", "Mon", "Tue", "Wed", "Thu")
                        days.forEachIndexed { idx, d ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (idx == 0) CyanZephyr.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(0.8.dp, if (idx == 0) CyanGlow else Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    Text(d, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("$highStr/$lowStr", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("$clockLabel · $cityName", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(Color.White.copy(alpha = 0.22f))
                        )
                        Text("$shortTemp · $highStr/$lowStr", style = MaterialTheme.typography.labelMedium, color = CyanGlow, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            Triple(if (isGreek) "Αίσθηση" else "Feels", feelsTemp, Color.White.copy(alpha = 0.10f)),
                            Triple(if (isGreek) "Άνεμος" else "Wind", windCompact, Color.White.copy(alpha = 0.10f)),
                            Triple("HUM · AQI", "$humidity% · $aqiVal", aqiAccent.copy(alpha = 0.22f))
                        ).forEachIndexed { idx, (k, v, bg) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = bg,
                                border = BorderStroke(
                                    0.8.dp,
                                    if (idx == 2) aqiAccent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.18f)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp)
                                ) {
                                    Text(k, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f), maxLines = 1)
                                    Text(
                                        v,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (idx == 2) aqiAccent else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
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
