package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AppLanguage
import com.example.ui.WeatherViewModel
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.AmberSol
import com.example.ui.theme.WeatherIcons

@Immutable
internal data class ChangelogHighlight(
    val icon: ImageVector,
    val accent: Color,
    val titleEn: String,
    val titleEl: String,
    val bodyEn: String,
    val bodyEl: String
)

/**
 * Liquid Glass "What's New" Changelog dialog automatically presented once whenever ANY user
 * updates Zephyr Weather to a newer version/build, also accessible anytime from Settings,
 * and reusable to preview incoming GitHub Release changelogs before downloading an update.
 */
@Composable
fun WhatsNewChangelogDialog(
    language: AppLanguage,
    versionLabel: String = WeatherViewModel.CURRENT_APP_VERSION_LABEL,
    remoteReleaseNotes: String? = null,
    isUpcomingUpdatePreview: Boolean = false,
    onDownloadUpdate: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val isGreek = language == AppLanguage.GREEK
    val defaultHighlights = remember {
        listOf(
            ChangelogHighlight(
                icon = WeatherIcons.Public,
                accent = CyanGlow,
                titleEn = "Pro 6-Layer Interactive Radar & Fullscreen",
                titleEl = "Επαγγελματικό Ραντάρ 6 Επιπέδων & Πλήρης Οθόνη",
                bodyEn = "Added Pressure Isobars (H/L) & Humidity layers, Tap-to-Probe live telemetry HUD, wind streamline stacking, Doppler range rings, storm drift vector, 2h 15-min storm tracker, regional extremes, and Fullscreen radar.",
                bodyEl = "Νέα επίπεδα Ισοβαρών Πίεσης (H/L) & Υγρασίας, πάτημα στον χάρτη για ζωντανή τηλεμετρία, δακτύλιοι Doppler, πορεία καταιγίδας, 2ωρος ιχνηλάτης βροχής, περιφερειακά άκρα & πλήρης οθόνη."
            ),
            ChangelogHighlight(
                icon = WeatherIcons.WaterDrop,
                accent = EmeraldBreeze,
                titleEn = "Most Accurate 5-Agency + METAR Engine Ever",
                titleEl = "Η Πιο Ακριβής Μηχανή 5 Μοντέλων + METAR",
                bodyEn = "Added UK Met Office (UKMO), lead-time adaptive fusion across 10-day hourly rows, 3-station airport METAR live weather assimilation, exact 15-min mm/h nowcast rates, and Precision Observatory at the bottom of the dashboard.",
                bodyEl = "Προσθήκη UK Met Office (UKMO), δυναμική σύντηξη και στις 10ήμερες ωριαίες γραμμές, ζωντανή επαλήθευση καιρού METAR, ακριβείς ρυθμοί βροχής ανά 15' και Παρατηρητήριο Ακρίβειας στο τέλος της αρχικής."
            ),
            ChangelogHighlight(
                icon = WeatherIcons.NotificationsActive,
                accent = CyanZephyr,
                titleEn = "Compact Live Alerts & Instant Sky Continuity",
                titleEl = "Συμπαγείς Ζωντανές Ειδοποιήσεις & Ομαλή Ανανέωση",
                bodyEn = "Live weather alert banners are now sleeker and more compact, and refreshing or resetting preserves active rain/sky visuals without flashing clouds.",
                bodyEl = "Οι ζωντανές ειδοποιήσεις καιρού είναι πλέον πιο κομψές και συμπαγείς, ενώ η ανανέωση διατηρεί τη βροχή χωρίς να αναβοσβήνουν σύννεφα."
            ),
            ChangelogHighlight(
                icon = WeatherIcons.AutoAwesome,
                accent = AmberSol,
                titleEn = "Happy New Year 2027!",
                titleEl = "Καλή Χρονιά 2027!",
                bodyEn = "From the owner of the app, we wish you a Happy New Year! Thank you for making 2026 unforgettable for Zephyr Weather.",
                bodyEl = "Από τον δημιουργό της εφαρμογής, σας ευχόμαστε Καλή Χρονιά! Σας ευχαριστούμε που κάνατε το 2026 αξέχαστο για το Zephyr Weather."
            )
        )
    }

    val parsedRemoteHighlights = remember(remoteReleaseNotes) {
        parseMarkdownReleaseHighlights(remoteReleaseNotes)
    }
    val highlights = remember(parsedRemoteHighlights, defaultHighlights, isUpcomingUpdatePreview) {
        if (parsedRemoteHighlights.isNotEmpty() && (isUpcomingUpdatePreview || !versionLabel.contains("1.60"))) {
            parsedRemoteHighlights
        } else {
            defaultHighlights
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xF50B1C36),
                                Color(0xF5071225)
                            )
                        )
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                CyanGlow.copy(alpha = 0.65f),
                                Color.White.copy(alpha = 0.16f),
                                EmeraldBreeze.copy(alpha = 0.45f)
                            )
                        ),
                        shape = RoundedCornerShape(30.dp)
                    )
                    .testTag("whats_new_changelog_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    // Top header row with version badge + close button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = EmeraldBreeze.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, EmeraldBreeze.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = WeatherIcons.AutoAwesome,
                                    contentDescription = null,
                                    tint = EmeraldBreeze,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = when {
                                        isUpcomingUpdatePreview && isGreek -> "ΔΙΑΘΕΣΙΜΗ ΕΝΗΜΕΡΩΣΗ • $versionLabel"
                                        isUpcomingUpdatePreview -> "UPDATE READY • $versionLabel"
                                        isGreek -> "ΝΕΑ ΕΚΔΟΣΗ • $versionLabel"
                                        else -> "UPDATED • $versionLabel"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldBreeze
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("whats_new_close_button")
                        ) {
                            Icon(
                                imageVector = WeatherIcons.Close,
                                contentDescription = if (isGreek) "Κλείσιμο" else "Close",
                                tint = Color.White.copy(alpha = 0.80f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = if (isGreek) "Τι Νέο Υπάρχει στο Zephyr" else "What's New in Zephyr Weather",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when {
                            isUpcomingUpdatePreview && isGreek ->
                                "Δείτε τις αλλαγές που φέρνει η νέα έκδοση $versionLabel πριν την ενημέρωση:"
                            isUpcomingUpdatePreview ->
                                "Preview everything included in the new $versionLabel release before updating:"
                            isGreek ->
                                "Ευχαριστούμε για την ενημέρωση! Δείτε τι καινούργιο φέρνει η έκδοση $versionLabel:"
                            else ->
                                "Thanks for updating! Here is everything new in $versionLabel:"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.78f)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Scrollable feature highlights list
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        highlights.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(1.dp, item.accent.copy(alpha = 0.28f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(item.accent.copy(alpha = 0.16f))
                                            .border(1.dp, item.accent.copy(alpha = 0.45f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = item.accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isGreek) item.titleEl else item.titleEn,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = if (isGreek) item.bodyEl else item.bodyEn,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.80f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    if (isUpcomingUpdatePreview && onDownloadUpdate != null) {
                        Button(
                            onClick = {
                                onDismiss()
                                onDownloadUpdate()
                            },
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldBreeze,
                                contentColor = Color(0xFF04141F)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("whats_new_download_update_button")
                        ) {
                            Text(
                                text = if (isGreek) "Λήψη Ενημέρωσης ($versionLabel)" else "Download Update ($versionLabel)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = WeatherIcons.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldBreeze,
                                contentColor = Color(0xFF04141F)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("whats_new_dismiss_button")
                        ) {
                            Text(
                                text = if (isGreek) "Συνέχεια στην Πρόγνωση" else "Continue to Forecast",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = WeatherIcons.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun parseMarkdownReleaseHighlights(markdown: String?): List<ChangelogHighlight> {
    if (markdown.isNullOrBlank()) return emptyList()
    val accents = listOf(CyanGlow, EmeraldBreeze, AmberSol, CyanZephyr)
    val icons = listOf(WeatherIcons.AutoAwesome, WeatherIcons.Refresh, WeatherIcons.WbSunny, WeatherIcons.Videocam)
    val result = mutableListOf<ChangelogHighlight>()
    markdown.lineSequence()
        .map { it.trim() }
        .filter { line ->
            line.startsWith("- ") || line.startsWith("• ") || line.startsWith("* ")
        }
        .forEach { rawBullet ->
            val cleaned = rawBullet
                .removePrefix("- ")
                .removePrefix("• ")
                .removePrefix("* ")
                .replace("**", "")
                .replace("`", "")
                .trim()
            if (cleaned.length < 8) return@forEach
            val colonIdx = cleaned.indexOf(':')
            val (title, body) = if (colonIdx in 3..64) {
                cleaned.substring(0, colonIdx).trim() to cleaned.substring(colonIdx + 1).trim()
            } else {
                cleaned.take(44) to cleaned
            }
            if (body.isNotBlank()) {
                val idx = result.size
                result += ChangelogHighlight(
                    icon = icons[idx % icons.size],
                    accent = accents[idx % accents.size],
                    titleEn = title,
                    titleEl = title,
                    bodyEn = body,
                    bodyEl = body
                )
            }
        }
    return result.take(6)
}

