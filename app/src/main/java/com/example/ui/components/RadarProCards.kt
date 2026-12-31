package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AppLanguage
import com.example.model.CityWeatherBundle
import com.example.model.RadarLayerMode
import com.example.model.WeatherUnits
import com.example.model.WmoWeatherMapper
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CoralWarmth
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.GlassSurfaceTop
import com.example.ui.theme.VioletStorm
import com.example.ui.theme.WeatherIcons
import com.example.util.RadarMapProbeTelemetry
import com.example.util.RadarRegionalSummary
import com.example.util.SatelliteMapStyle
import com.example.util.WeatherMapGridField
import java.util.Locale
import kotlin.math.roundToInt

private fun degToCardinal(deg: Int): String {
    val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val norm = ((deg % 360) + 360) % 360
    return dirs[((norm + 22.5) / 45.0).toInt() % 8]
}

/**
 * Floating Tap-to-Probe telemetry HUD card showing real interpolated meteorological readings
 * at any tapped point on the 5x5 Open-Meteo spatial radar grid.
 */
@Composable
fun RadarTapProbeHudBanner(
    probe: RadarMapProbeTelemetry,
    units: WeatherUnits,
    language: AppLanguage,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK
    val bearingStr = degToCardinal(probe.bearingFromCityDeg)
    val distKmLabel = if (units.useMph) {
        String.format(Locale.US, "%.1f mi %s", probe.distanceFromCityKm * 0.621371, bearingStr)
    } else {
        String.format(Locale.US, "%.1f km %s", probe.distanceFromCityKm, bearingStr)
    }
    val coordLabel = String.format(Locale.US, "%.2f°N, %.2f°E", probe.latitude, probe.longitude)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("radar_tap_probe_hud"),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF071527).copy(alpha = 0.92f),
        border = BorderStroke(1.2.dp, CyanGlow.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = WeatherIcons.MyLocation,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGreek) "Σημείο Μέτρησης • $distKmLabel" else "Live Probe • $distKmLabel",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = coordLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.70f),
                            maxLines = 1
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("radar_probe_close_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = WeatherIcons.Close,
                                contentDescription = if (isGreek) "Κλείσιμο μέτρησης" else "Close probe",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProbeReadingChip(
                    label = if (isGreek) "ΘΕΡΜ" else "TEMP",
                    value = units.formatTemp(probe.tempC),
                    accent = AmberSol,
                    modifier = Modifier.weight(1f)
                )
                ProbeReadingChip(
                    label = if (isGreek) "ΒΡΟΧΗ" else "RAIN",
                    value = String.format(Locale.US, "%.1f mm", probe.precipMmPerHour),
                    accent = CyanZephyr,
                    modifier = Modifier.weight(1f)
                )
                ProbeReadingChip(
                    label = if (isGreek) "ΑΝΕΜΟΣ" else "WIND",
                    value = "${units.formatWind(probe.windSpeedKmh)} ${degToCardinal(probe.windDirectionDeg)}",
                    accent = EmeraldBreeze,
                    modifier = Modifier.weight(1.25f)
                )
            }

            Spacer(modifier = Modifier.height(5.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProbeReadingChip(
                    label = if (isGreek) "ΠΙΕΣΗ" else "PRESSURE",
                    value = units.formatPressure(probe.pressureMslHpa),
                    accent = VioletStorm,
                    modifier = Modifier.weight(1.1f)
                )
                ProbeReadingChip(
                    label = if (isGreek) "ΥΓΡΑΣΙΑ" else "HUMIDITY",
                    value = "${probe.humidityPercent}%",
                    accent = CyanGlow,
                    modifier = Modifier.weight(0.95f)
                )
                ProbeReadingChip(
                    label = if (isGreek) "ΝΕΦΩΣΗ" else "CLOUDS",
                    value = "${probe.cloudCoverPercent}%",
                    accent = Color(0xFFCBD5E1),
                    modifier = Modifier.weight(0.95f)
                )
            }
        }
    }
}

@Composable
private fun ProbeReadingChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.36f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Live Storm Cell, Doppler Reflectivity & 2-Hour 15-Minute Nowcast Tracker Card.
 * Built strictly from real Marshall-Palmer dBZ reflectivity, Open-Meteo 5x5 storm cell scan,
 * steering wind vector, and 15-minute `minutely_15` precipitation nowcast.
 */
@Composable
fun RadarStormTrackerCard(
    bundle: CityWeatherBundle,
    regionalSummary: RadarRegionalSummary?,
    radarDbz: Int,
    steeringWindDirDeg: Int,
    steeringWindSpeedKmh: Double,
    units: WeatherUnits,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK
    val motionToDeg = (steeringWindDirDeg + 180) % 360
    val motionCardinal = degToCardinal(motionToDeg)
    val dbzCategory = when {
        radarDbz >= 50 -> if (isGreek) "Ισχυρή Καταιγίδα / Χαλάζι" else "Severe Core / Hail"
        radarDbz >= 40 -> if (isGreek) "Έντονη Βροχόπτωση" else "Heavy Rain Cell"
        radarDbz >= 28 -> if (isGreek) "Μέτρια Βροχή" else "Moderate Rain"
        radarDbz >= 15 -> if (isGreek) "Ασθενής Βροχή / Ψιχάλα" else "Light Rain / Drizzle"
        else -> if (isGreek) "Καθαρή Ηχώ Ραντάρ" else "Clear Radar Echo"
    }
    val dbzAccent = when {
        radarDbz >= 50 -> VioletStorm
        radarDbz >= 40 -> CoralWarmth
        radarDbz >= 28 -> AmberSol
        radarDbz >= 15 -> CyanZephyr
        else -> EmeraldBreeze
    }
    val peakCellMm = regionalSummary?.maxPrecipMmPerHour ?: bundle.current.precipitationMm
    val peakCellStatus = if (regionalSummary != null && peakCellMm >= 0.15) {
        val peakBearingStr = degToCardinal(regionalSummary.maxPrecipBearingDeg)
        val distLabel = if (units.useMph) {
            String.format(Locale.US, "%.0f mi %s", regionalSummary.maxPrecipDistanceKm * 0.621371, peakBearingStr)
        } else {
            String.format(Locale.US, "%.0f km %s", regionalSummary.maxPrecipDistanceKm, peakBearingStr)
        }
        String.format(Locale.US, "%.1f mm/h • %s", peakCellMm, distLabel)
    } else {
        if (isGreek) "Χωρίς ενεργό πυρήνα εντός κάδρου" else "No active storm core in viewport"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("radar_storm_tracker_card"),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF0A192D).copy(alpha = 0.72f),
        border = BorderStroke(1.dp, dbzAccent.copy(alpha = 0.42f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = WeatherIcons.Thunderstorm,
                        contentDescription = null,
                        tint = dbzAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isGreek) "Ιχνηλάτης Καταιγίδων & Nowcast 2h" else "Storm Cell & 2h Nowcast Tracker",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = dbzAccent.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, dbzAccent.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "$radarDbz dBZ",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Reflectivity intensity progress bar
            val dbzProgress = (radarDbz / 60f).coerceIn(0.04f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(dbzProgress)
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(CyanZephyr, EmeraldBreeze, AmberSol, CoralWarmth, VioletStorm)
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (isGreek) "ΑΝΑΚΛΑΣΤΙΚΟΤΗΤΑ" else "DOPPLER ECHO",
                            style = MaterialTheme.typography.labelSmall,
                            color = dbzAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = dbzCategory,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = peakCellStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(0.85f),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (isGreek) "ΚΙΝΗΣΗ ΝΕΦΩΝ" else "CELL MOTION",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanGlow,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "→ $motionCardinal ($motionToDeg°)",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = units.formatWind(steeringWindSpeedKmh),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1
                        )
                    }
                }
            }

            if (bundle.minutely15Nowcast.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (isGreek) "Υετός ανά 15 λεπτά (Επόμενες 2 ώρες)" else "15-Minute Precipitation Nowcast (Next 2h)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.86f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                val maxRate = remember(bundle.minutely15Nowcast) {
                    bundle.minutely15Nowcast.maxOfOrNull { it.precipMmPerHour }?.coerceAtLeast(1.0) ?: 1.0
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 1.dp)
                ) {
                    itemsIndexed(bundle.minutely15Nowcast) { idx, point ->
                        val frac = (point.precipMmPerHour / maxRate).toFloat().coerceIn(0.08f, 1f)
                        val barColor = when {
                            point.precipMmPerHour >= 6.0 -> CoralWarmth
                            point.precipMmPerHour >= 2.0 -> AmberSol
                            point.precipMmPerHour >= 0.15 -> CyanZephyr
                            else -> Color.White.copy(alpha = 0.22f)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (idx == 0) CyanZephyr.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(
                                0.8.dp,
                                if (idx == 0) CyanGlow.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(56.dp)
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (point.precipMmPerHour >= 0.1) {
                                        String.format(Locale.US, "%.1f", point.precipMmPerHour)
                                    } else {
                                        "0"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (point.precipMmPerHour >= 0.15) Color.White else Color.White.copy(alpha = 0.55f),
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(12.dp)
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.White.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height((28f * frac).dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(barColor)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (point.timeLabel == "Now" && isGreek) "Τώρα" else point.timeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (idx == 0) CyanGlow else Color.White.copy(alpha = 0.72f),
                                    fontWeight = if (idx == 0) FontWeight.ExtraBold else FontWeight.Medium,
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

/**
 * Live Regional Extremes & Barometric Gradient Telemetry Card derived directly
 * from the 25-point spatial Open-Meteo grid covering the active radar viewport.
 */
@Composable
fun RadarRegionalExtremesCard(
    summary: RadarRegionalSummary,
    viewportWidthKm: Double,
    units: WeatherUnits,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK
    val spanLabel = if (units.useMph) {
        String.format(Locale.US, "~%.0f mi", viewportWidthKm * 0.621371)
    } else {
        String.format(Locale.US, "~%.0f km", viewportWidthKm)
    }
    val deltaHpa = (summary.maxPressureHpa - summary.minPressureHpa).coerceAtLeast(0.0)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("radar_regional_extremes_card"),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF0A192D).copy(alpha = 0.72f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = WeatherIcons.Public,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isGreek) "Περιφερειακά Άκρα & Ισοβαρείς" else "Regional Extremes & Isobars",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = CyanZephyr.copy(alpha = 0.16f),
                    border = BorderStroke(0.8.dp, CyanGlow.copy(alpha = 0.40f))
                ) {
                    Text(
                        text = spanLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanGlow,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RegionalMetricTile(
                    title = if (isGreek) "ΘΕΡΜΟΚΡΑΣΙΑ" else "TEMP RANGE",
                    primary = "${units.formatTemp(summary.minTempC)} .. ${units.formatTemp(summary.maxTempC)}",
                    secondary = if (isGreek) "Εύρος 25 σημείων" else "25-pt spatial span",
                    accent = AmberSol,
                    modifier = Modifier.weight(1f)
                )
                RegionalMetricTile(
                    title = if (isGreek) "ΜΕΓ. ΑΝΕΜΟΣ / ΡΙΠΕΣ" else "PEAK WIND / GUST",
                    primary = units.formatWind(summary.maxWindKmh),
                    secondary = if (isGreek) {
                        "Ριπές ${units.formatWind(summary.maxGustKmh)}"
                    } else {
                        "Gusts ${units.formatWind(summary.maxGustKmh)}"
                    },
                    accent = EmeraldBreeze,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RegionalMetricTile(
                    title = if (isGreek) "ΒΑΡΟΜΕΤΡΙΚΗ ΒΑΘΜΙΔΑ" else "PRESSURE GRADIENT",
                    primary = String.format(Locale.US, "L %.0f – H %.0f", summary.minPressureHpa, summary.maxPressureHpa),
                    secondary = String.format(Locale.US, "Δ %.1f hPa", deltaHpa),
                    accent = VioletStorm,
                    modifier = Modifier.weight(1f)
                )
                RegionalMetricTile(
                    title = if (isGreek) "ΜΕΣΗ ΥΓΡΑΣΙΑ / ΝΕΦΗ" else "AVG HUMIDITY / CLOUD",
                    primary = "${summary.avgHumidityPercent}% RH",
                    secondary = if (isGreek) "Νέφωση ${summary.avgCloudPercent}%" else "Clouds ${summary.avgCloudPercent}%",
                    accent = CyanGlow,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RegionalMetricTile(
    title: String,
    primary: String,
    secondary: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = primary,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = secondary,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Edge-to-edge Fullscreen Interactive Pro Radar Modal with 6 layers, Tap-to-Probe,
 * Wind Streamlines overlay, Doppler Range Rings, Opacity, Playback Speed, and Timeline Scrubber.
 */
@Composable
fun FullscreenInteractiveRadarDialog(
    bundle: CityWeatherBundle,
    units: WeatherUnits,
    language: AppLanguage,
    selectedLayer: RadarLayerMode,
    timelineIndex: Int,
    satelliteZoom: Int,
    mapStyle: SatelliteMapStyle,
    liveRadarOverlayBitmap: ImageBitmap?,
    liveGridOverlayBitmap: ImageBitmap?,
    liveGridField: WeatherMapGridField?,
    isPlaying: Boolean,
    playbackSpeedMultiplier: Float,
    overlayOpacity: Float,
    showWindOverlay: Boolean,
    showRangeRings: Boolean,
    showStormTrack: Boolean,
    zoomScale: Float,
    panOffset: Offset,
    probedPoint: Offset?,
    probeTelemetry: RadarMapProbeTelemetry?,
    frameLabel: String,
    isLiveDoppler: Boolean,
    onSelectLayer: (RadarLayerMode) -> Unit,
    onCycleMapStyle: () -> Unit,
    onTogglePlay: () -> Unit,
    onCycleSpeed: () -> Unit,
    onCycleOpacity: () -> Unit,
    onToggleWindOverlay: () -> Unit,
    onToggleRangeRings: () -> Unit,
    onToggleStormTrack: () -> Unit,
    onZoomPanChange: (Float, Offset) -> Unit,
    onTapPoint: (Offset) -> Unit,
    onDismissProbe: () -> Unit,
    onDismiss: () -> Unit
) {
    val isGreek = language == AppLanguage.GREEK
    val mapStyleText = when (mapStyle) {
        SatelliteMapStyle.DARK_RADAR -> if (isGreek) "Σκοτεινός" else "Dark"
        SatelliteMapStyle.HYBRID_SATELLITE -> if (isGreek) "Δορυφόρος" else "Satellite"
        SatelliteMapStyle.STREET_TERRAIN -> if (isGreek) "Χάρτης" else "Streets"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040D1A))
                .testTag("radar_fullscreen_dialog")
        ) {
            LiveWeatherRadarCanvas(
                bundle = bundle,
                layerMode = selectedLayer,
                timelineIndex = timelineIndex,
                language = language,
                showSatellitePhoto = true,
                satelliteOnlyMode = false,
                satelliteZoom = satelliteZoom,
                mapStyle = mapStyle,
                liveRadarOverlayBitmap = liveRadarOverlayBitmap,
                liveGridOverlayBitmap = liveGridOverlayBitmap,
                liveGridField = liveGridField,
                units = units,
                zoomScale = zoomScale,
                panOffset = panOffset,
                overlayOpacity = overlayOpacity,
                showWindOverlay = showWindOverlay,
                showRangeRings = showRangeRings,
                showStormTrack = showStormTrack,
                probedNormalizedPoint = probedPoint,
                onTapMapPoint = onTapPoint,
                onZoomPanChange = onZoomPanChange,
                modifier = Modifier.fillMaxSize()
            )

            // Top bar overlay (City + Status + Close)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF040C1A).copy(alpha = 0.88f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isLiveDoppler) EmeraldBreeze else selectedLayer.accentColor)
                        )
                        Text(
                            text = "${bundle.cityName} • ${selectedLayer.localizedTitle(language)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = frameLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanGlow,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable { onCycleMapStyle() }
                            .testTag("fullscreen_radar_map_style_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF061326).copy(alpha = 0.82f),
                            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.50f))
                        ) {
                            Text(
                                text = mapStyleText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("fullscreen_radar_close_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF061326).copy(alpha = 0.86f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = WeatherIcons.Close,
                                    contentDescription = if (isGreek) "Κλείσιμο πλήρους οθόνης" else "Exit fullscreen",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom floating control deck + Tap-to-Probe HUD
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color(0xFF040C1A).copy(alpha = 0.92f)
                            )
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (probeTelemetry != null) {
                    RadarTapProbeHudBanner(
                        probe = probeTelemetry,
                        units = units,
                        language = language,
                        onDismiss = onDismissProbe
                    )
                }

                // 6 Layer chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(RadarLayerMode.entries) { _, mode ->
                        val active = mode == selectedLayer
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectLayer(mode) }
                                .testTag("fullscreen_layer_${mode.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (active) mode.accentColor.copy(alpha = 0.28f) else GlassSurfaceTop.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    if (active) 1.2.dp else 0.8.dp,
                                    if (active) mode.accentColor else Color.White.copy(alpha = 0.22f)
                                )
                            ) {
                                Text(
                                    text = mode.localizedTitle(language),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Pro toggles & playback bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FullscreenMiniToggle(
                            label = if (isPlaying) "❚❚" else "▶",
                            active = isPlaying,
                            accent = CyanGlow,
                            onClick = onTogglePlay,
                            tag = "fullscreen_play_button"
                        )
                        FullscreenMiniToggle(
                            label = "${playbackSpeedMultiplier}×",
                            active = playbackSpeedMultiplier != 1f,
                            accent = AmberSol,
                            onClick = onCycleSpeed,
                            tag = "fullscreen_speed_button"
                        )
                        FullscreenMiniToggle(
                            label = if (isGreek) "+Άνεμος" else "+Wind",
                            active = showWindOverlay,
                            accent = EmeraldBreeze,
                            onClick = onToggleWindOverlay,
                            tag = "fullscreen_wind_overlay_toggle"
                        )
                        FullscreenMiniToggle(
                            label = if (isGreek) "Δακτύλιοι" else "Rings",
                            active = showRangeRings,
                            accent = CyanZephyr,
                            onClick = onToggleRangeRings,
                            tag = "fullscreen_rings_toggle"
                        )
                        FullscreenMiniToggle(
                            label = if (isGreek) "Πορεία" else "Drift",
                            active = showStormTrack,
                            accent = CoralWarmth,
                            onClick = onToggleStormTrack,
                            tag = "fullscreen_drift_toggle"
                        )
                        FullscreenMiniToggle(
                            label = "${(overlayOpacity * 100).roundToInt()}%",
                            active = overlayOpacity != 0.85f,
                            accent = VioletStorm,
                            onClick = onCycleOpacity,
                            tag = "fullscreen_opacity_toggle"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenMiniToggle(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .clickable { onClick() }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = if (active) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, if (active) accent else Color.White.copy(alpha = 0.22f))
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
            )
        }
    }
}
