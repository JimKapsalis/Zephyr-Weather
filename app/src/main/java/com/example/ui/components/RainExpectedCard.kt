package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.CityWeatherBundle
import com.example.model.WeatherUnits
import com.example.model.WmoWeatherMapper
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.ZephyrGlassCard
import java.util.Locale

private val RAIN_WMO_CODES = setOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82, 95, 96, 99)
private val SNOW_WMO_CODES = setOf(71, 73, 75, 77, 85, 86)
private val RAIN_BAR_SHAPE = RoundedCornerShape(7.dp)
private val BOTTOM_SCALE_ORIGIN = TransformOrigin(0.5f, 1f)

private fun isRainWmoCode(code: Int): Boolean = code in RAIN_WMO_CODES

private fun isSnowWmoCode(code: Int): Boolean = code in SNOW_WMO_CODES

private fun isPrecipWmoCode(code: Int): Boolean =
    isRainWmoCode(code) || isSnowWmoCode(code)

/**
 * Clean frosted-glass "Precipitation Outlook" card showing live rain/snow timing,
 * next expected precipitation window, and a 6-hour probability bar strip with one-tap radar access.
 */
@Composable
fun RainExpectedCard(
    bundle: CityWeatherBundle,
    language: AppLanguage,
    onNavigateToRadar: () -> Unit,
    modifier: Modifier = Modifier,
    units: WeatherUnits = WeatherUnits()
) {
    val isGreek = language == AppLanguage.GREEK
    val next24Hours = remember(bundle.hourly) { bundle.hourly.take(24) }
    val next6Hours = remember(bundle.hourly) { bundle.hourly.take(6) }

    val isSnowingNow = remember(bundle.current.weatherCode) {
        isSnowWmoCode(bundle.current.weatherCode)
    }
    val isPrecipActiveNow = remember(bundle.current.weatherCode, bundle.current.precipitationMm) {
        bundle.current.precipitationMm >= 0.12 || isPrecipWmoCode(bundle.current.weatherCode)
    }

    val nextPrecipHourIndex = remember(next24Hours) {
        next24Hours.indexOfFirst { hour ->
            hour.precipProbability >= 30 || hour.precipMm >= 0.12 || isPrecipWmoCode(hour.weatherCode)
        }
    }
    val nextPrecipHour = if (nextPrecipHourIndex >= 0) next24Hours.getOrNull(nextPrecipHourIndex) else null
    val nextPrecipIsSnow = nextPrecipHour != null && isSnowWmoCode(nextPrecipHour.weatherCode)

    val nextPrecipDay = remember(bundle.daily) {
        bundle.daily.drop(1).firstOrNull { day ->
            day.maxPrecipProb >= 35 || day.precipSumMm >= 0.4 || isPrecipWmoCode(day.weatherCode)
        }
    }

    val totalNext24hMm = remember(next24Hours) {
        next24Hours.sumOf { it.precipMm.coerceAtLeast(0.0) }
    }
    val peakNext24hProb = remember(next24Hours) {
        next24Hours.maxOfOrNull { it.precipProbability } ?: 0
    }

    val accentColor = when {
        isPrecipActiveNow -> CyanZephyr
        nextPrecipHour != null -> CyanZephyr
        nextPrecipDay != null -> AmberSol
        else -> EmeraldBreeze
    }

    val formatPrecipAmount: (Double) -> String = { mm ->
        if (units.useFahrenheit) {
            "${String.format(Locale.US, "%.2f", mm / 25.4)} in"
        } else {
            "${String.format(Locale.US, "%.1f", mm)} mm"
        }
    }

    val headlineText = when {
        isPrecipActiveNow -> {
            val rate = bundle.current.precipitationMm.coerceAtLeast(next24Hours.firstOrNull()?.precipMm ?: 0.0)
            if (isGreek) {
                val noun = if (isSnowingNow) "Χιονόπτωση" else "Βροχή"
                if (rate >= 0.1) {
                    "$noun σε εξέλιξη τώρα • ${formatPrecipAmount(rate)}/h"
                } else {
                    "$noun σε εξέλιξη τώρα • ${peakNext24hProb}% πιθανότητα"
                }
            } else {
                val noun = if (isSnowingNow) "Snowfall" else "Rain"
                if (rate >= 0.1) {
                    "$noun active right now • ${formatPrecipAmount(rate)}/h"
                } else {
                    "$noun active right now • ${peakNext24hProb}% chance"
                }
            }
        }

        nextPrecipHour != null -> {
            val timeLabel = units.formatHourlyLabel(nextPrecipHour.displayHour, isGreek = isGreek)
            val prob = nextPrecipHour.precipProbability.coerceIn(0, 100)
            if (isGreek) {
                val noun = if (nextPrecipIsSnow) "χιονόπτωση" else "βροχή"
                if (nextPrecipHourIndex == 0) {
                    "Πιθανή $noun αυτή την ώρα • $prob% πιθανότητα"
                } else {
                    "Αναμένεται $noun γύρω στις $timeLabel • $prob% πιθανότητα"
                }
            } else {
                val noun = if (nextPrecipIsSnow) "Snow" else "Rain"
                if (nextPrecipHourIndex == 0) {
                    "$noun possible this hour • $prob% chance"
                } else {
                    "$noun expected around $timeLabel • $prob% chance"
                }
            }
        }

        nextPrecipDay != null -> {
            val rawDay = nextPrecipDay.dayLabel
            val dayLabel = if (isGreek) {
                when (rawDay.trim().lowercase(Locale.US)) {
                    "today" -> "Σήμερα"
                    "tomorrow" -> "Αύριο"
                    "mon", "monday" -> "Δευτέρα"
                    "tue", "tuesday" -> "Τρίτη"
                    "wed", "wednesday" -> "Τετάρτη"
                    "thu", "thursday" -> "Πέμπτη"
                    "fri", "friday" -> "Παρασκευή"
                    "sat", "saturday" -> "Σάββατο"
                    "sun", "sunday" -> "Κυριακή"
                    else -> rawDay
                }
            } else {
                rawDay
            }
            val dayIsSnow = isSnowWmoCode(nextPrecipDay.weatherCode)
            if (isGreek) {
                val noun = if (dayIsSnow) "χιονόπτωση" else "βροχή"
                "Επόμενη $noun: $dayLabel • ${nextPrecipDay.maxPrecipProb}% (${formatPrecipAmount(nextPrecipDay.precipSumMm)})"
            } else {
                val noun = if (dayIsSnow) "snow" else "rain"
                "Next $noun expected $dayLabel • ${nextPrecipDay.maxPrecipProb}% (${formatPrecipAmount(nextPrecipDay.precipSumMm)})"
            }
        }

        else -> {
            if (isGreek) {
                "Δεν αναμένεται βροχή τις επόμενες 24 ώρες"
            } else {
                "No rain expected in the next 24 hours"
            }
        }
    }

    val subCaptionText = when {
        totalNext24hMm >= 0.2 -> {
            if (isGreek) {
                "Σύνολο 24ώρου: ${formatPrecipAmount(totalNext24hMm)} • Μέγιστη πιθανότητα $peakNext24hProb%"
            } else {
                "24h total: ${formatPrecipAmount(totalNext24hMm)} • Peak chance $peakNext24hProb%"
            }
        }

        peakNext24hProb >= 20 -> {
            if (isGreek) {
                "Μέγιστη πιθανότητα 24ώρου: $peakNext24hProb% • Νέφωση ${bundle.current.cloudCoverPercent}%"
            } else {
                "24h peak chance: $peakNext24hProb% • Cloud cover ${bundle.current.cloudCoverPercent}%"
            }
        }

        else -> {
            if (isGreek) {
                "Ξηρός καιρός • Υγρασία ${bundle.current.humidity}%"
            } else {
                "Dry conditions ahead • Humidity ${bundle.current.humidity}%"
            }
        }
    }

    ZephyrGlassCard(
        modifier = modifier.testTag("rain_expected_card"),
        cornerRadius = 26.dp,
        accentColor = if (isPrecipActiveNow) CyanZephyr else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val precipBadgeSpec = remember(isPrecipActiveNow, isSnowingNow, nextPrecipIsSnow, peakNext24hProb, bundle.current.weatherCode) {
                        val badgeCode = when {
                            bundle.current.weatherCode in setOf(95, 96, 99) -> 95
                            isSnowingNow || nextPrecipIsSnow -> 73
                            isPrecipActiveNow && bundle.current.precipitationMm >= 2.5 -> 65
                            isPrecipActiveNow || peakNext24hProb >= 60 -> 63
                            else -> 51
                        }
                        WmoWeatherMapper.resolve(code = badgeCode, isDay = true)
                    }
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.20f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.50f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AnimatedWeatherStatusIcon(
                                visualSpec = precipBadgeSpec,
                                iconSize = 22.dp,
                                contentDescription = if (isGreek) "Αναμένεται Βροχή" else "Rain Expected",
                                animateContinuous = false
                            )
                        }
                    }
                    Text(
                        text = if (isSnowingNow || nextPrecipIsSnow) {
                            if (isGreek) "Πρόγνωση Χιονόπτωσης" else "Snow Expected"
                        } else {
                            if (isGreek) "Αναμένεται Βροχή" else "Rain Expected"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onNavigateToRadar() }
                        .testTag("rain_expected_radar_button")
                ) {
                    Text(
                        text = if (isGreek) "Ραντάρ →" else "Radar →",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = headlineText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subCaptionText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (next6Hours.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White.copy(alpha = 0.10f),
                    border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        next6Hours.forEachIndexed { idx, hour ->
                            val prob = hour.precipProbability.coerceIn(0, 100)
                            val targetBarFraction = (prob / 100f).coerceIn(0.10f, 1f)
                            val animatedBarState = androidx.compose.animation.core.animateFloatAsState(
                                targetValue = targetBarFraction,
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = 360,
                                    delayMillis = idx * 25,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                                ),
                                label = "rain_bar_$idx"
                            )
                            val isHourSnow = isSnowWmoCode(hour.weatherCode)
                            val barColor = when {
                                isHourSnow -> Color(0xFFBAE6FD)
                                prob >= 60 -> CyanZephyr
                                prob >= 30 -> CyanZephyr.copy(alpha = 0.86f)
                                else -> Color.White.copy(alpha = 0.28f)
                            }
                            val slotLabel = if (idx == 0) {
                                if (isGreek) "Τώρα" else "Now"
                            } else {
                                units.formatHourlyLabel(hour.displayHour, isGreek = isGreek, compact12h = true)
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "$prob%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (prob >= 30) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (prob >= 30) barColor else Color.White.copy(alpha = 0.82f),
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .width(14.dp)
                                        .height(36.dp)
                                        .clip(RAIN_BAR_SHAPE)
                                        .background(Color.White.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                scaleY = animatedBarState.value
                                                transformOrigin = BOTTOM_SCALE_ORIGIN
                                            }
                                            .background(barColor, RAIN_BAR_SHAPE)
                                    )
                                }
                                Text(
                                    text = slotLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (idx == 0) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (idx == 0) Color.White else Color.White.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
