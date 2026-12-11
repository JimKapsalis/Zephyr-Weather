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
import com.example.model.WmoWeatherMapper
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.ZephyrGlassCard
import java.util.Locale

private fun isRainWmoCode(code: Int): Boolean =
    code in setOf(51, 53, 55, 61, 63, 65, 80, 81, 82, 95, 96, 99)

/**
 * Clean frosted-glass "Rain Expected" card showing live precipitation timing,
 * next expected rain window, and a 6-hour rain chance strip with one-tap radar access.
 */
@Composable
fun RainExpectedCard(
    bundle: CityWeatherBundle,
    language: AppLanguage,
    onNavigateToRadar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK
    val next24Hours = remember(bundle.hourly) { bundle.hourly.take(24) }
    val next6Hours = remember(bundle.hourly) { bundle.hourly.take(6) }

    val isRainingNow = remember(bundle.current.weatherCode, bundle.current.precipitationMm) {
        bundle.current.precipitationMm >= 0.15 || isRainWmoCode(bundle.current.weatherCode)
    }

    val nextRainHourIndex = remember(next24Hours) {
        next24Hours.indexOfFirst { hour ->
            hour.precipProbability >= 30 || hour.precipMm >= 0.15 || isRainWmoCode(hour.weatherCode)
        }
    }
    val nextRainHour = if (nextRainHourIndex >= 0) next24Hours.getOrNull(nextRainHourIndex) else null

    val nextRainDay = remember(bundle.daily) {
        bundle.daily.drop(1).firstOrNull { day ->
            day.maxPrecipProb >= 35 || day.precipSumMm >= 0.5
        }
    }

    val totalNext24hMm = remember(next24Hours) {
        next24Hours.sumOf { it.precipMm.coerceAtLeast(0.0) }
    }
    val peakNext24hProb = remember(next24Hours) {
        next24Hours.maxOfOrNull { it.precipProbability } ?: 0
    }

    val accentColor = when {
        isRainingNow -> CyanZephyr
        nextRainHour != null -> CyanZephyr
        nextRainDay != null -> AmberSol
        else -> EmeraldBreeze
    }

    val headlineText = when {
        isRainingNow -> {
            val rate = bundle.current.precipitationMm.coerceAtLeast(next24Hours.firstOrNull()?.precipMm ?: 0.0)
            if (isGreek) {
                if (rate >= 0.1) {
                    "Βροχή σε εξέλιξη τώρα • ${String.format(Locale.US, "%.1f", rate)} mm/h"
                } else {
                    "Βροχή σε εξέλιξη τώρα • ${peakNext24hProb}% πιθανότητα"
                }
            } else {
                if (rate >= 0.1) {
                    "Rain active right now • ${String.format(Locale.US, "%.1f", rate)} mm/h"
                } else {
                    "Rain active right now • ${peakNext24hProb}% chance"
                }
            }
        }

        nextRainHour != null -> {
            val timeLabel = nextRainHour.displayHour
            val prob = nextRainHour.precipProbability.coerceIn(0, 100)
            if (isGreek) {
                if (nextRainHourIndex == 0) {
                    "Πιθανή βροχή αυτή την ώρα • $prob% πιθανότητα"
                } else {
                    "Αναμένεται βροχή γύρω στις $timeLabel • $prob% πιθανότητα"
                }
            } else {
                if (nextRainHourIndex == 0) {
                    "Rain possible this hour • $prob% chance"
                } else {
                    "Rain expected around $timeLabel • $prob% chance"
                }
            }
        }

        nextRainDay != null -> {
            val dayLabel = nextRainDay.dayLabel
            if (isGreek) {
                "Επόμενη βροχή: $dayLabel • ${nextRainDay.maxPrecipProb}% (${String.format(Locale.US, "%.1f", nextRainDay.precipSumMm)} mm)"
            } else {
                "Next rain expected $dayLabel • ${nextRainDay.maxPrecipProb}% (${String.format(Locale.US, "%.1f", nextRainDay.precipSumMm)} mm)"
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
                "Σύνολο 24ώρου: ${String.format(Locale.US, "%.1f", totalNext24hMm)} mm • Μέγιστη πιθανότητα $peakNext24hProb%"
            } else {
                "24h total: ${String.format(Locale.US, "%.1f", totalNext24hMm)} mm • Peak chance $peakNext24hProb%"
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
        cornerRadius = 26.dp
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
                    val rainBadgeSpec = remember(isRainingNow, peakNext24hProb, bundle.current.weatherCode) {
                        val rainCode = when {
                            bundle.current.weatherCode in setOf(95, 96, 99) -> 95
                            isRainingNow && bundle.current.precipitationMm >= 2.5 -> 65
                            isRainingNow || peakNext24hProb >= 60 -> 63
                            else -> 51
                        }
                        WmoWeatherMapper.resolve(code = rainCode, isDay = true)
                    }
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.20f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AnimatedWeatherStatusIcon(
                                visualSpec = rainBadgeSpec,
                                iconSize = 22.dp,
                                contentDescription = if (isGreek) "Αναμένεται Βροχή" else "Rain Expected",
                                animateContinuous = false
                            )
                        }
                    }
                    Text(
                        text = if (isGreek) "Αναμένεται Βροχή" else "Rain Expected",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.50f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onNavigateToRadar() }
                        .testTag("rain_expected_radar_button")
                ) {
                    Text(
                        text = if (isGreek) "Ραντάρ →" else "Radar →",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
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
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (next6Hours.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    next6Hours.forEachIndexed { idx, hour ->
                        val prob = hour.precipProbability.coerceIn(0, 100)
                        val barFraction = (prob / 100f).coerceIn(0.10f, 1f)
                        val barColor = when {
                            prob >= 60 -> CyanZephyr
                            prob >= 30 -> CyanZephyr.copy(alpha = 0.78f)
                            else -> Color.White.copy(alpha = 0.24f)
                        }
                        val slotLabel = if (idx == 0) {
                            if (isGreek) "Τώρα" else "Now"
                        } else {
                            hour.displayHour
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "$prob%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (prob >= 30) FontWeight.Bold else FontWeight.Medium,
                                color = if (prob >= 30) CyanZephyr else Color.White.copy(alpha = 0.70f),
                                maxLines = 1
                            )
                            Box(
                                modifier = Modifier
                                    .width(12.dp)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((32f * barFraction).dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(barColor)
                                )
                            }
                            Text(
                                text = slotLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.78f),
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
