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
import com.example.widget.ZephyrDailyForecastWidgetProvider
import com.example.widget.ZephyrGlassTimeWidgetProvider
import com.example.widget.ZephyrGlassWeatherWidgetProvider
import com.example.widget.ZephyrHourlyClockWidgetProvider
import com.example.widget.ZephyrWeatherWidgetProvider

private data class WidgetGalleryEntry(
    val id: String,
    val titleEn: String,
    val titleGr: String,
    val descEn: String,
    val descGr: String,
    val sizeBadge: String,
    val accent: Color,
    val previewLine: String,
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
    val tempLabel = bundle?.let { units.formatTemp(it.current.tempC) } ?: "22°C"
    val shortTemp = bundle?.let { units.formatTemp(it.current.tempC, false) } ?: "22°"
    val highLow = bundle?.let {
        if (isGreek) {
            "Μέγ ${units.formatTemp(it.current.highC, false)} · Ελάχ ${units.formatTemp(it.current.lowC, false)}"
        } else {
            "H ${units.formatTemp(it.current.highC, false)} · L ${units.formatTemp(it.current.lowC, false)}"
        }
    } ?: if (isGreek) "Μέγ 25° · Ελάχ 13°" else "H 25° · L 13°"
    val condLabel = bundle?.let {
        WmoWeatherMapper.resolve(it.current.weatherCode, it.current.isDay).localizedLabel(language)
    } ?: if (isGreek) "Αίθριος" else "Clear Sky"
    val aqiVal = bundle?.airQuality?.usAqi ?: 34
    val windCompact = bundle?.let {
        ZephyrWeatherWidgetProvider.formatCompactWindSpeed(it.current.windSpeedKmh, units)
    } ?: "12 km/h"
    val clockLabel = bundle?.currentLocalTimeLabel ?: "15:05"

    val entries = remember(cityName, tempLabel, shortTemp, highLow, condLabel, aqiVal, windCompact, clockLabel, isGreek) {
        listOf(
            WidgetGalleryEntry(
                id = "master",
                titleEn = "Full Forecast & Clock",
                titleGr = "Πλήρης Πρόγνωση & Ρολόι",
                descEn = "Live clock, Feels/Humidity/Wind bar, 4-hour rain strip, and 4-day outlook",
                descGr = "Ρολόι, μπάρα Αίσθησης/Υγρασίας/Ανέμου, 4ωρη και 4ήμερη πρόγνωση",
                sizeBadge = "4×3",
                accent = CyanZephyr,
                previewLine = "$clockLabel · $cityName · $tempLabel · $highLow",
                providerClass = ZephyrWeatherWidgetProvider::class.java
            ),
            WidgetGalleryEntry(
                id = "hourly",
                titleEn = "Hourly Forecast & Clock",
                titleGr = "Ωριαία Πρόγνωση & Ρολόι",
                descEn = "Live clock paired with current weather and next 5 hours with rain %",
                descGr = "Ζωντανό ρολόι με τρέχοντα καιρό και τις επόμενες 5 ώρες με % βροχής",
                sizeBadge = "4×2",
                accent = CyanGlow,
                previewLine = "$clockLabel · $tempLabel · $condLabel · 5h",
                providerClass = ZephyrHourlyClockWidgetProvider::class.java
            ),
            WidgetGalleryEntry(
                id = "daily",
                titleEn = "5-Day Forecast",
                titleGr = "Πρόγνωση 5 Ημερών",
                descEn = "Live clock, current conditions, and 5-day high/low temps with rain %",
                descGr = "Ρολόι, τρέχουσες συνθήκες και 5ήμερη πρόγνωση με μέγιστες/ελάχιστες",
                sizeBadge = "4×2",
                accent = AmberSol,
                previewLine = "$cityName · $highLow · 5d",
                providerClass = ZephyrDailyForecastWidgetProvider::class.java
            ),
            WidgetGalleryEntry(
                id = "glass_time",
                titleEn = "Glass Clock",
                titleGr = "Γυάλινο Ρολόι",
                descEn = "Frosted-glass digital clock with day period badge, live temp, and day progress",
                descGr = "Ψηφιακό ρολόι frosted glass με θερμοκρασία, ημερομηνία και πρόοδο ημέρας",
                sizeBadge = "2×2",
                accent = Color(0xFF93C5FD),
                previewLine = "$clockLabel · $cityName · $condLabel · $shortTemp",
                providerClass = ZephyrGlassTimeWidgetProvider::class.java
            ),
            WidgetGalleryEntry(
                id = "glass_weather",
                titleEn = "Glass Weather",
                titleGr = "Γυάλινος Καιρός",
                descEn = "Frosted-glass weather tile with temperature, high/low, US AQI, and wind",
                descGr = "Συμπαγές πλακίδιο καιρού frosted glass με θερμοκρασία, AQI και άνεμο",
                sizeBadge = "2×2",
                accent = EmeraldBreeze,
                previewLine = "$cityName · $shortTemp · AQI $aqiVal · $windCompact",
                providerClass = ZephyrGlassWeatherWidgetProvider::class.java
            )
        )
    }

    ZephyrGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_screen_widgets_gallery_card"),
        cornerRadius = 26.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            entries.forEach { entry ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0A192F).copy(alpha = 0.62f),
                    border = BorderStroke(1.dp, entry.accent.copy(alpha = 0.34f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("widget_gallery_item_${entry.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        entry.accent.copy(alpha = 0.14f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = entry.accent.copy(alpha = 0.20f),
                                    border = BorderStroke(0.8.dp, entry.accent.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = entry.sizeBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = entry.accent,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (isGreek) entry.descGr else entry.descEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.74f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.12f))
                            ) {
                                Text(
                                    text = entry.previewLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanGlow,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = entry.accent.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, entry.accent.copy(alpha = 0.72f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    val requested = ZephyrWeatherWidgetProvider.requestPinWidget(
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
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = WeatherIcons.AddCircle,
                                    contentDescription = if (isGreek) "Προσθήκη widget" else "Add widget",
                                    tint = entry.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isGreek) "Προσθήκη" else "Add",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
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
