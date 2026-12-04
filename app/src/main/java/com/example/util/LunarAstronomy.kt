package com.example.util

import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Snapshot of real-time astronomical lunar phase, illumination, rise/set timing,
 * and horizon trajectory progress for a city's local timezone.
 */
data class LunarSnapshot(
    val cycleFraction: Float,          // 0.0 = New Moon, 0.25 = First Quarter, 0.50 = Full Moon, 0.75 = Last Quarter
    val illuminationPercent: Int,      // 0..100
    val ageDays: Double,               // 0.0..29.53
    val daysToFullMoon: Int,           // 0 = Full Moon tonight
    val moonriseTime: String,          // "HH:mm"
    val moonsetTime: String,           // "HH:mm"
    val moonProgressFraction: Float,   // 0f..1f across the visible horizon arc
    val isMoonAboveHorizon: Boolean,
    val phaseNameEn: String,
    val phaseNameEl: String
) {
    fun localizedPhaseName(isGreek: Boolean): String = if (isGreek) phaseNameEl else phaseNameEn

    fun localizedFullMoonCountdown(isGreek: Boolean): String {
        return when {
            daysToFullMoon == 0 || illuminationPercent >= 98 ->
                if (isGreek) "Πανσέληνος απόψε" else "Full Moon tonight"
            daysToFullMoon == 1 ->
                if (isGreek) "Πανσέληνος αύριο" else "Full Moon tomorrow"
            else ->
                if (isGreek) "Πανσέληνος σε $daysToFullMoon ημ." else "Full Moon in ${daysToFullMoon}d"
        }
    }
}

object LunarAstronomy {
    // Reference astronomical New Moon: 2000-01-06 18:14 UTC (Unix epoch ms)
    private const val REFERENCE_NEW_MOON_MS = 947_182_440_000L
    private const val SYNODIC_MONTH_DAYS = 29.53058867
    private const val MS_PER_DAY = 86_400_000.0

    /**
     * Computes live lunar phase, illumination, moonrise/moonset, and horizon progress.
     */
    fun compute(
        sunriseLabel: String,
        sunsetLabel: String,
        timezoneId: String?,
        nowMillis: Long = System.currentTimeMillis()
    ): LunarSnapshot {
        val daysSinceRef = (nowMillis - REFERENCE_NEW_MOON_MS) / MS_PER_DAY
        val cycles = daysSinceRef / SYNODIC_MONTH_DAYS
        val rawFraction = cycles - floor(cycles)
        val fraction = rawFraction.toFloat().coerceIn(0f, 0.9999f)

        val illumination = (((1.0 - cos(2.0 * PI * rawFraction)) * 0.5) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
        val ageDays = rawFraction * SYNODIC_MONTH_DAYS

        val fullMoonTarget = 0.5
        val deltaToFull = if (rawFraction <= fullMoonTarget) {
            fullMoonTarget - rawFraction
        } else {
            1.0 - rawFraction + fullMoonTarget
        }
        val daysToFull = (deltaToFull * SYNODIC_MONTH_DAYS).roundToInt().coerceAtLeast(0)

        // Moonrise lags Sunrise by approximately (cycleFraction * 24h) across the synodic month
        val sunriseMins = parseClockMinutes(sunriseLabel, 6 * 60 + 40)
        val sunsetMins = parseClockMinutes(sunsetLabel, 18 * 60 + 20)
        val phaseLagMins = (rawFraction * 1440.0).roundToInt()
        val moonriseMins = (sunriseMins + phaseLagMins) % 1440
        // Average lunar visible arc is ~12h 25m (745 minutes)
        val lunarSpanMins = ((sunsetMins - sunriseMins).let { if (it <= 0) it + 1440 else it }
            .coerceIn(540, 900) + 25)
        val moonsetMins = (moonriseMins + lunarSpanMins) % 1440

        val localNowMins = currentMinutesInZone(timezoneId, nowMillis)
        val elapsedSinceRise = (localNowMins - moonriseMins + 1440) % 1440
        val isAboveHorizon = elapsedSinceRise <= lunarSpanMins
        val progress = if (isAboveHorizon) {
            (elapsedSinceRise.toFloat() / lunarSpanMins.toFloat()).coerceIn(0.04f, 0.96f)
        } else {
            // Gently park near horizon edge when below horizon
            if (elapsedSinceRise > lunarSpanMins && elapsedSinceRise < lunarSpanMins + 180) 0.95f else 0.05f
        }

        val (nameEn, nameEl) = phaseNamesFor(rawFraction)

        return LunarSnapshot(
            cycleFraction = fraction,
            illuminationPercent = illumination,
            ageDays = ageDays,
            daysToFullMoon = daysToFull,
            moonriseTime = formatClockMinutes(moonriseMins),
            moonsetTime = formatClockMinutes(moonsetMins),
            moonProgressFraction = progress,
            isMoonAboveHorizon = isAboveHorizon,
            phaseNameEn = nameEn,
            phaseNameEl = nameEl
        )
    }

    private fun phaseNamesFor(fraction: Double): Pair<String, String> = when {
        fraction < 0.035 || fraction >= 0.965 -> "New Moon" to "Νέα Σελήνη"
        fraction < 0.215 -> "Waxing Crescent" to "Αύξων Μηνίσκος"
        fraction < 0.285 -> "First Quarter" to "Πρώτο Τέταρτο"
        fraction < 0.465 -> "Waxing Gibbous" to "Αύξων Αμφίκυρτος"
        fraction < 0.535 -> "Full Moon" to "Πανσέληνος"
        fraction < 0.715 -> "Waning Gibbous" to "Φθίνων Αμφίκυρτος"
        fraction < 0.785 -> "Last Quarter" to "Τελευταίο Τέταρτο"
        else -> "Waning Crescent" to "Φθίνων Μηνίσκος"
    }

    private fun parseClockMinutes(label: String, fallback: Int): Int {
        val parts = label.trim().split(":")
        if (parts.size < 2) return fallback
        val h = parts[0].toIntOrNull() ?: return fallback
        val m = parts[1].take(2).toIntOrNull() ?: return fallback
        return (h.coerceIn(0, 23) * 60) + m.coerceIn(0, 59)
    }

    private fun formatClockMinutes(totalMinutes: Int): String {
        val wrapped = ((totalMinutes % 1440) + 1440) % 1440
        val h = wrapped / 60
        val m = wrapped % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    private fun currentMinutesInZone(timezoneId: String?, nowMillis: Long): Int {
        val tz = runCatching {
            val cleaned = timezoneId?.trim().orEmpty()
            if (cleaned.isBlank() || cleaned.equals("auto", ignoreCase = true)) {
                TimeZone.getDefault()
            } else {
                TimeZone.getTimeZone(cleaned)
            }
        }.getOrDefault(TimeZone.getDefault())
        val offsetMillis = tz.getOffset(nowMillis)
        val localDayMillis = ((nowMillis + offsetMillis) % 86_400_000L + 86_400_000L) % 86_400_000L
        return (localDayMillis / 60_000L).toInt().coerceIn(0, 1439)
    }
}
