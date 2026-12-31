package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.CityWeatherBundle
import com.example.model.MetarCalibrationSummary
import com.example.model.Minutely15Point
import com.example.model.ModelConsensusSnapshot
import com.example.model.WeatherProvider
import com.example.model.WeatherUnits
import com.example.model.WmoWeatherMapper
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CoralWarmth
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.GlassInnerDeep
import com.example.ui.theme.VioletStorm
import com.example.ui.theme.WeatherIcons
import com.example.ui.theme.ZephyrGlassCard
import com.example.ui.theme.ZephyrIconBadge
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class ObservatoryLens {
    MODELS,
    NOWCAST_15M,
    METAR_GROUND
}

private val AGENCY_COLORS = listOf(
    CyanZephyr,
    EmeraldBreeze,
    AmberSol,
    VioletStorm,
    CoralWarmth
)

private val NOWCAST_BAR_SHAPE = RoundedCornerShape(7.dp)
private val NOWCAST_BOTTOM_ORIGIN = TransformOrigin(0.5f, 1f)

/**
 * Zephyr Precision Observatory (v1.60 Signature Feature):
 * Live 5-Agency Super-Ensemble Consensus Lab, 2-Hour 15-Minute Hyper-Local Rain Nowcast,
 * and Real-Time Aviation METAR Ground-Station Calibration readout.
 */
@Composable
fun PrecisionObservatoryCard(
    bundle: CityWeatherBundle,
    units: WeatherUnits,
    language: AppLanguage,
    onSelectProvider: (WeatherProvider) -> Unit = {},
    onNavigateToRadar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK
    var activeLens by remember(bundle.cityId) { mutableStateOf(ObservatoryLens.MODELS) }

    val confidence = bundle.forecastConfidencePercent.coerceIn(50, 99)
    val confidenceColor = when {
        confidence >= 88 -> EmeraldBreeze
        confidence >= 76 -> CyanGlow
        else -> AmberSol
    }
    val confidenceLabel = when {
        confidence >= 90 -> if (isGreek) "$confidence% • Υψηλή" else "$confidence% • High"
        confidence >= 78 -> if (isGreek) "$confidence% • Καλή" else "$confidence% • Good"
        else -> if (isGreek) "$confidence% • Μεταβλητή" else "$confidence% • Mixed"
    }

    val effectiveSnapshots = remember(bundle.modelSnapshots, bundle.current, bundle.daily, bundle.provider) {
        if (bundle.modelSnapshots.isNotEmpty()) {
            bundle.modelSnapshots
        } else {
            val today = bundle.daily.firstOrNull()
            listOf(
                ModelConsensusSnapshot(
                    id = bundle.provider.id,
                    name = bundle.provider.displayName.substringBefore(" ("),
                    shortTag = bundle.provider.displayName.substringBefore(" "),
                    resolutionLabel = bundle.provider.resolutionBadge,
                    currentTempC = bundle.current.tempC,
                    todayHighC = today?.maxTempC ?: bundle.current.highC,
                    todayLowC = today?.minTempC ?: bundle.current.lowC,
                    rainProbNext6h = bundle.hourly.take(6).maxOfOrNull { it.precipProbability } ?: 0,
                    windSpeedKmh = bundle.current.windSpeedKmh,
                    weatherCode = bundle.current.weatherCode,
                    weightPercent = 100,
                    isPrimary = true
                )
            )
        }
    }

    val spreadText = remember(bundle.ensembleSpreadTempC, units.useFahrenheit) {
        val spreadDisplay = if (units.useFahrenheit) bundle.ensembleSpreadTempC * 1.8 else bundle.ensembleSpreadTempC
        val unitSym = if (units.useFahrenheit) "°F" else "°C"
        String.format(Locale.US, "±%.1f%s", spreadDisplay, unitSym)
    }

    ZephyrGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("precision_observatory_card"),
        cornerRadius = 28.dp,
        accentColor = CyanZephyr,
        elevated = true,
        borderWidth = 1.2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row: Title + Confidence Gauge Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    ZephyrIconBadge(
                        icon = WeatherIcons.CompassCalibration,
                        tint = CyanGlow,
                        badgeSize = 34.dp,
                        iconSize = 18.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGreek) "Παρατηρητήριο Ακρίβειας" else "Precision Observatory",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val agencyCount = effectiveSnapshots.size
                        val subtitle = if (isGreek) {
                            if (agencyCount > 1) "$agencyCount μοντέλα σε σύντηξη • $spreadText"
                            else "${bundle.provider.resolutionBadge} • $spreadText"
                        } else {
                            if (agencyCount > 1) "$agencyCount-Agency Fusion • $spreadText spread"
                            else "${bundle.provider.resolutionBadge} • $spreadText"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = CyanGlow.copy(alpha = 0.90f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = confidenceColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, confidenceColor.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("observatory_confidence_pill")
                ) {
                    Text(
                        text = confidenceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = confidenceColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Segmented Lens Selector (>= 48.dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val lenses = listOf(
                    Triple(
                        ObservatoryLens.MODELS,
                        if (isGreek) "Μοντέλα (${effectiveSnapshots.size})" else "Models (${effectiveSnapshots.size})",
                        "observatory_tab_models"
                    ),
                    Triple(
                        ObservatoryLens.NOWCAST_15M,
                        if (isGreek) "Βροχή 15'" else "15-Min Rain",
                        "observatory_tab_nowcast"
                    ),
                    Triple(
                        ObservatoryLens.METAR_GROUND,
                        if (bundle.metarCalibration != null) {
                            "METAR ${bundle.metarCalibration.icaoId}"
                        } else {
                            if (isGreek) "Σταθμός METAR" else "METAR Live"
                        },
                        "observatory_tab_metar"
                    )
                )
                lenses.forEach { (lens, label, tag) ->
                    val selected = activeLens == lens
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) CyanZephyr.copy(alpha = 0.26f) else GlassInnerDeep.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = if (selected) 1.2.dp else 0.9.dp,
                            color = if (selected) CyanGlow.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { activeLens = lens }
                            .testTag(tag)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Animated Lens Content
            AnimatedContent(
                targetState = activeLens,
                transitionSpec = {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                },
                label = "observatory_lens_content"
            ) { lens ->
                when (lens) {
                    ObservatoryLens.MODELS -> ModelsConsensusLens(
                        snapshots = effectiveSnapshots,
                        fusedTempC = bundle.current.tempC,
                        activeProvider = bundle.provider,
                        units = units,
                        isGreek = isGreek,
                        onSelectProvider = onSelectProvider
                    )
                    ObservatoryLens.NOWCAST_15M -> Minutely15NowcastLens(
                        bundle = bundle,
                        units = units,
                        isGreek = isGreek,
                        onNavigateToRadar = onNavigateToRadar
                    )
                    ObservatoryLens.METAR_GROUND -> MetarGroundStationLens(
                        metar = bundle.metarCalibration,
                        cityElevationM = bundle.elevationMeters,
                        fusedTempC = bundle.current.tempC,
                        units = units,
                        isGreek = isGreek
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelsConsensusLens(
    snapshots: List<ModelConsensusSnapshot>,
    fusedTempC: Double,
    activeProvider: WeatherProvider,
    units: WeatherUnits,
    isGreek: Boolean,
    onSelectProvider: (WeatherProvider) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Multi-Agency Temperature Spread Bar
        if (snapshots.size >= 2) {
            val minT = minOf(snapshots.minOf { it.currentTempC }, fusedTempC)
            val maxT = maxOf(snapshots.maxOf { it.currentTempC }, fusedTempC)
            val span = (maxT - minT).coerceAtLeast(1.0)

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.06f),
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isGreek) "Σύγκλιση Θερμοκρασίας Μοντέλων" else "Live Model Temperature Consensus",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                        Text(
                            text = "${units.formatTemp(minT)} – ${units.formatTemp(maxT)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = CyanGlow
                        )
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                    ) {
                        val trackY = size.height / 2f
                        val padX = 12.dp.toPx()
                        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    CyanZephyr.copy(alpha = 0.35f),
                                    EmeraldBreeze.copy(alpha = 0.45f),
                                    AmberSol.copy(alpha = 0.45f)
                                )
                            ),
                            topLeft = Offset(padX, trackY - 3.dp.toPx()),
                            size = Size(usableW, 6.dp.toPx()),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                        snapshots.forEachIndexed { idx, snap ->
                            val frac = ((snap.currentTempC - minT) / span).toFloat().coerceIn(0f, 1f)
                            val cx = padX + frac * usableW
                            val dotColor = AGENCY_COLORS[idx % AGENCY_COLORS.size]
                            drawCircle(
                                color = dotColor.copy(alpha = 0.35f),
                                radius = 8.dp.toPx(),
                                center = Offset(cx, trackY)
                            )
                            drawCircle(
                                color = dotColor,
                                radius = 4.5.dp.toPx(),
                                center = Offset(cx, trackY)
                            )
                        }
                        // Fused consensus diamond/ring marker
                        val fusedFrac = ((fusedTempC - minT) / span).toFloat().coerceIn(0f, 1f)
                        val fusedX = padX + fusedFrac * usableW
                        drawCircle(
                            color = Color.White,
                            radius = 6.dp.toPx(),
                            center = Offset(fusedX, trackY)
                        )
                        drawCircle(
                            color = Color(0xFF071526),
                            radius = 2.6.dp.toPx(),
                            center = Offset(fusedX, trackY)
                        )
                    }
                }
            }
        }

        // Individual Agency Comparison Rows
        snapshots.forEachIndexed { idx, snap ->
            val accent = AGENCY_COLORS[idx % AGENCY_COLORS.size]
            val deltaC = snap.currentTempC - fusedTempC
            val deltaStr = if (abs(deltaC) < 0.15) {
                if (isGreek) "Σύμφωνο" else "Exact"
            } else {
                val dDisplay = if (units.useFahrenheit) deltaC * 1.8 else deltaC
                String.format(Locale.US, "%+.1f°", dDisplay)
            }
            val visualSpec = remember(snap.weatherCode) {
                WmoWeatherMapper.resolve(code = snap.weatherCode, isDay = true)
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = if (snap.isPrimary) 0.10f else 0.055f),
                border = BorderStroke(
                    width = if (snap.isPrimary) 1.dp else 0.8.dp,
                    color = if (snap.isPrimary) accent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("observatory_model_row_${snap.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    AnimatedWeatherStatusIcon(
                        visualSpec = visualSpec,
                        iconSize = 22.dp,
                        contentDescription = snap.name,
                        animateContinuous = false
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = snap.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = accent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${snap.weightPercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = "${snap.resolutionLabel} • ${snap.rainProbNext6h}% ${if (isGreek) "βροχή" else "rain"} • ${units.formatWind(snap.windSpeedKmh)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = units.formatTemp(snap.currentTempC),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = deltaStr,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (abs(deltaC) < 0.8) EmeraldBreeze else AmberSol
                        )
                    }
                }
            }
        }

        if (activeProvider != WeatherProvider.BEST_MATCH) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldBreeze.copy(alpha = 0.20f),
                border = BorderStroke(1.dp, EmeraldBreeze.copy(alpha = 0.60f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onSelectProvider(WeatherProvider.BEST_MATCH) }
                    .testTag("observatory_enable_auto_fusion_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = if (isGreek) {
                            "Ενεργοποίηση Υπερ-Σύντηξης 5 Μοντέλων (Auto)"
                        } else {
                            "Switch to 5-Agency Super-Ensemble (Auto)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = EmeraldBreeze,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun Minutely15NowcastLens(
    bundle: CityWeatherBundle,
    units: WeatherUnits,
    isGreek: Boolean,
    onNavigateToRadar: () -> Unit
) {
    val points = remember(bundle.minutely15Nowcast, bundle.hourly) {
        if (bundle.minutely15Nowcast.isNotEmpty()) {
            bundle.minutely15Nowcast.take(8)
        } else {
            // Graceful fallback derived from first 2 hourly slots when single-provider omits minutely_15
            val h0 = bundle.hourly.getOrNull(0)
            val h1 = bundle.hourly.getOrNull(1) ?: h0
            (0 until 8).map { idx ->
                val src = if (idx < 4) h0 else h1
                Minutely15Point(
                    timeLabel = if (idx == 0) "Now" else "+${idx * 15}m",
                    precipMmPerHour = src?.precipMm ?: 0.0,
                    weatherCode = src?.weatherCode ?: bundle.current.weatherCode
                )
            }
        }
    }

    var selectedIdx by remember(bundle.cityId) { mutableIntStateOf(0) }
    val safeIdx = selectedIdx.coerceIn(0, (points.size - 1).coerceAtLeast(0))
    val peakRate = remember(points) { points.maxOfOrNull { it.precipMmPerHour } ?: 0.0 }
    val hasActiveRain = peakRate >= 0.2
    val inspected = points.getOrNull(safeIdx)

    fun formatRate(mmPerHr: Double): String {
        return if (units.useFahrenheit) {
            String.format(Locale.US, "%.2f in/h", mmPerHr / 25.4)
        } else {
            String.format(Locale.US, "%.1f mm/h", mmPerHr)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val summaryHeadline = when {
            !hasActiveRain -> if (isGreek) {
                "Ξηρές συνθήκες για τις επόμενες 2 ώρες (ανά 15')"
            } else {
                "Dry conditions for the next 2 hours (15-min precision)"
            }
            else -> {
                val peakPt = points.maxByOrNull { it.precipMmPerHour }
                val peakLabel = peakPt?.timeLabel?.let { lbl ->
                    if (lbl.equals("Now", ignoreCase = true)) {
                        if (isGreek) "Τώρα" else "Now"
                    } else lbl
                } ?: ""
                if (isGreek) {
                    "Κορύφωση βροχόπτωσης στις $peakLabel • ${formatRate(peakRate)}"
                } else {
                    "Peak precipitation around $peakLabel • ${formatRate(peakRate)}"
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summaryHeadline,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (hasActiveRain) CyanGlow else EmeraldBreeze,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (inspected != null) {
                    val slotName = if (inspected.timeLabel.equals("Now", ignoreCase = true)) {
                        if (isGreek) "Τώρα" else "Now"
                    } else {
                        inspected.timeLabel
                    }
                    Text(
                        text = if (isGreek) {
                            "Επιλεγμένο: $slotName • ${formatRate(inspected.precipMmPerHour)}"
                        } else {
                            "Selected: $slotName • ${formatRate(inspected.precipMmPerHour)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
            }
        }

        // 8-bar interactive 15-minute timeline
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White.copy(alpha = 0.08f),
            border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                val maxScale = maxOf(peakRate, 4.0)
                points.forEachIndexed { idx, pt ->
                    val isSelected = idx == safeIdx
                    val targetFrac = if (pt.precipMmPerHour < 0.05) {
                        0.08f
                    } else {
                        (pt.precipMmPerHour / maxScale).toFloat().coerceIn(0.16f, 1.0f)
                    }
                    val animFrac by animateFloatAsState(
                        targetValue = targetFrac,
                        animationSpec = tween(320, delayMillis = idx * 20, easing = FastOutSlowInEasing),
                        label = "nowcast_15m_bar_$idx"
                    )
                    val barColor = when {
                        pt.precipMmPerHour >= 4.0 -> CoralWarmth
                        pt.precipMmPerHour >= 1.2 -> CyanZephyr
                        pt.precipMmPerHour >= 0.2 -> CyanGlow
                        else -> Color.White.copy(alpha = 0.26f)
                    }
                    val label = if (idx == 0) {
                        if (isGreek) "Τώρα" else "Now"
                    } else {
                        pt.timeLabel
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 76.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable { selectedIdx = idx }
                            .padding(vertical = 4.dp)
                            .testTag("observatory_nowcast_bar_$idx"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = if (pt.precipMmPerHour >= 0.1) {
                                String.format(Locale.US, "%.1f", pt.precipMmPerHour)
                            } else {
                                "0"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected || pt.precipMmPerHour >= 0.2) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (pt.precipMmPerHour >= 0.2) barColor else Color.White.copy(alpha = 0.65f),
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .width(14.dp)
                                .height(42.dp)
                                .clip(NOWCAST_BAR_SHAPE)
                                .background(Color.White.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleY = animFrac
                                        transformOrigin = NOWCAST_BOTTOM_ORIGIN
                                    }
                                    .background(barColor, NOWCAST_BAR_SHAPE)
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CyanZephyr.copy(alpha = 0.20f),
            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(18.dp))
                .clickable { onNavigateToRadar() }
                .testTag("observatory_open_radar_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (isGreek) "Άνοιγμα Ζωντανού Ραντάρ Βροχής →" else "Open Live Doppler Rain Radar →",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun MetarGroundStationLens(
    metar: MetarCalibrationSummary?,
    cityElevationM: Double,
    fusedTempC: Double,
    units: WeatherUnits,
    isGreek: Boolean
) {
    if (metar == null) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White.copy(alpha = 0.06f),
            border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("observatory_metar_unavailable")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (isGreek) {
                        "Καθαρή 90m DEM + 5-Μοντέλων Σύντηξη Ενεργή"
                    } else {
                        "Pure 90m DEM + 5-Agency Super-Ensemble Active"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldBreeze
                )
                Text(
                    text = if (isGreek) {
                        "Δεν υπάρχει μετεωρολογικός σταθμός αεροδρομίου (METAR) σε ακτίνα 45 km και παρόμοιο υψόμετρο (${cityElevationM.roundToInt()} m). Το Zephyr αποφεύγει τη βαθμονόμηση από πεδινούς σταθμούς για να προστατεύσει την ορεινή/τοπική ακρίβεια."
                    } else {
                        "No live airport METAR ground station sits within 45 km & 350 m altitude of this location (${cityElevationM.roundToInt()} m). Zephyr automatically skips distant lowland stations to protect local microclimate accuracy."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.80f)
                )
            }
        }
        return
    }

    val deltaDisplay = if (units.useFahrenheit) metar.appliedTempDeltaC * 1.8 else metar.appliedTempDeltaC
    val unitSym = if (units.useFahrenheit) "°F" else "°C"
    val deltaLabel = String.format(Locale.US, "%+.1f%s", deltaDisplay, unitSym)
    val stationListText = if (metar.contributingIcaos.size > 1) {
        metar.contributingIcaos.joinToString(" + ")
    } else {
        metar.icaoId
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("observatory_metar_active"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EmeraldBreeze.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, EmeraldBreeze.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(EmeraldBreeze)
                        )
                        Text(
                            text = if (metar.stationCount > 1) {
                                if (isGreek) "Σταθμοί METAR: $stationListText" else "METAR Lock: $stationListText"
                            } else {
                                if (isGreek) "Ζωντανός Σταθμός METAR • ${metar.icaoId}" else "Live Airport METAR • ${metar.icaoId}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                    Text(
                        text = if (isGreek) "πριν ${metar.observedAgeMinutes}λ" else "${metar.observedAgeMinutes}m ago",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldBreeze
                    )
                }

                if (metar.stationName.isNotBlank()) {
                    Text(
                        text = metar.stationName,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.84f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = if (isGreek) {
                        "Απόσταση ${String.format(Locale.US, "%.1f", metar.distanceKm)} km • Υψόμετρο ${metar.stationElevationM.roundToInt()} m • Βάρος Cressman ${metar.cressmanWeightPercent}%"
                    } else {
                        "${String.format(Locale.US, "%.1f", metar.distanceKm)} km away • Station elev ${metar.stationElevationM.roundToInt()} m • Cressman weight ${metar.cressmanWeightPercent}%"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f)
                )
            }
        }

        // 3 Telemetry Tiles: Station Temp, Calibration Delta, Live QNH Pressure
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetarMetricMiniTile(
                label = if (isGreek) "Θερμόμετρο" else "Ground Temp",
                value = metar.observedTempC?.let { units.formatTemp(it) } ?: units.formatTemp(fusedTempC),
                accent = CyanGlow,
                modifier = Modifier.weight(1f)
            )
            MetarMetricMiniTile(
                label = if (isGreek) "Διόρθωση" else "Bias Shift",
                value = deltaLabel,
                accent = EmeraldBreeze,
                modifier = Modifier.weight(1f)
            )
            MetarMetricMiniTile(
                label = if (isGreek) "Βαρόμετρο" else "QNH Press",
                value = metar.pressureHpa?.let { units.formatPressure(it) } ?: "--",
                accent = AmberSol,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetarMetricMiniTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
