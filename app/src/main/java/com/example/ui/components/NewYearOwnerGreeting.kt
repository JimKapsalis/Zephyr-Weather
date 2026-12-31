package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AppLanguage
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.WeatherIcons

private val ChampagneGold = Color(0xFFFDE68A)
private val FestiveAmber = Color(0xFFF59E0B)
private val MidnightIndigoTop = Color(0xF5121B3A)
private val MidnightIndigoBottom = Color(0xF5070E22)

/**
 * Festive New Year greeting card displayed prominently at the top of Settings
 * for the final 2026 release (v1.60), replacing Discord & Feedback.
 */
@Composable
fun NewYearOwnerGreetingCard(
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xE8162144),
                        Color(0xE80A1530),
                        Color(0xE81E1A2F)
                    )
                )
            )
            .border(
                width = 1.4.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        ChampagneGold.copy(alpha = 0.85f),
                        FestiveAmber.copy(alpha = 0.55f),
                        CyanGlow.copy(alpha = 0.45f)
                    )
                ),
                shape = RoundedCornerShape(28.dp)
            )
            .testTag("settings_new_year_greeting_card")
    ) {
        // Subtle celebratory starlight sparkles backdrop
        StarlightCelebrationBackdrop(modifier = Modifier.matchParentSize())

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = FestiveAmber.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.72f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = WeatherIcons.AutoAwesome,
                            contentDescription = if (isGreek) "Καλή Χρονιά" else "Happy New Year",
                            tint = ChampagneGold,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = FestiveAmber.copy(alpha = 0.20f),
                        border = BorderStroke(0.9.dp, ChampagneGold.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = if (isGreek) "ΤΕΛΕΥΤΑΙΑ ΕΚΔΟΣΗ 2026 • v1.60" else "2026 FINALE UPDATE • v1.60",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = ChampagneGold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isGreek) "Καλή Χρονιά 2027!" else "Happy New Year 2027!",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }

            Text(
                text = if (isGreek) {
                    "Από τον δημιουργό της εφαρμογής, σας ευχόμαστε Καλή Χρονιά!"
                } else {
                    "From the owner of the app, we wish you a Happy New Year!"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ChampagneGold,
                modifier = Modifier.testTag("settings_new_year_greeting_message")
            )

            Text(
                text = if (isGreek) {
                    "Σας ευχαριστούμε που ήσασταν μαζί μας όλο το 2026. Η έκδοση v1.60 φέρνει το νέο Παρατηρητήριο Ακρίβειας 5 μοντέλων, πρόγνωση βροχής ανά 15 λεπτά και ζωντανή βαθμονόμηση σταθμών METAR για την πιο ακριβή πρόγνωση μέχρι σήμερα. Καθαρούς ουρανούς το 2027!"
                } else {
                    "Thank you for being part of Zephyr Weather throughout 2026. This finale v1.60 release brings our biggest upgrade yet — the 5-Agency Super-Ensemble Precision Observatory, 15-minute rain nowcasting, and multi-station live METAR calibration. Wishing you clear skies and a wonderful 2027!"
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.86f)
            )
        }
    }
}

/**
 * One-time celebratory Liquid Glass modal shown once when opening v1.60,
 * greeting users from the app owner for the New Year.
 */
@Composable
fun NewYearOwnerGreetingDialog(
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    val isGreek = language == AppLanguage.GREEK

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
                    .widthIn(max = 480.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MidnightIndigoTop,
                                MidnightIndigoBottom
                            )
                        )
                    )
                    .border(
                        width = 1.4.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                ChampagneGold.copy(alpha = 0.88f),
                                FestiveAmber.copy(alpha = 0.55f),
                                CyanGlow.copy(alpha = 0.45f)
                            )
                        ),
                        shape = RoundedCornerShape(30.dp)
                    )
                    .testTag("new_year_greeting_dialog")
            ) {
                StarlightCelebrationBackdrop(modifier = Modifier.matchParentSize())

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = FestiveAmber.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.70f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = WeatherIcons.AutoAwesome,
                                    contentDescription = null,
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isGreek) "ΚΑΛΗ ΧΡΟΝΙΑ • v1.60" else "HAPPY NEW YEAR • v1.60",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ChampagneGold
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("new_year_greeting_close_button")
                        ) {
                            Icon(
                                imageVector = WeatherIcons.Close,
                                contentDescription = if (isGreek) "Κλείσιμο" else "Close",
                                tint = Color.White.copy(alpha = 0.82f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = if (isGreek) {
                            "Από τον δημιουργό της εφαρμογής, σας ευχόμαστε Καλή Χρονιά!"
                        } else {
                            "From the owner of the app, we wish you a Happy New Year!"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.testTag("new_year_greeting_dialog_title")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = if (isGreek) {
                            "Καλωσορίζουμε τη νέα χρονιά με τη μεγαλύτερη αναβάθμιση του 2026: το νέο Παρατηρητήριο Ακρίβειας με 5 παγκόσμια μοντέλα, υπερ-τοπική πρόγνωση βροχής 15 λεπτών και ζωντανή βαθμονόμηση από πολλαπλούς σταθμούς METAR."
                        } else {
                            "Celebrating our biggest 2026 finale update: introducing the live 5-Agency Precision Observatory, 15-minute rain nowcasting, and multi-station airport METAR calibration for our most accurate forecasts ever."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.86f)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, EmeraldBreeze.copy(alpha = 0.32f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isGreek) "Τι φέρνει η μεγάλη έκδοση v1.60:" else "Highlights in v1.60:",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = ChampagneGold
                            )
                            Text(
                                text = if (isGreek) {
                                    "• Νέο Παρατηρητήριο Ακρίβειας (σύγκριση 5 μοντέλων live)\n• Προσθήκη UK Met Office (UKMO) & βελτιστοποιημένα βάρη\n• Πρόγνωση βροχής ανά 15 λεπτά & πολυ-σταθμικό METAR"
                                } else {
                                    "• Live 5-Agency Precision Observatory on Forecast\n• Added UK Met Office (UKMO) & lead-time adaptive fusion\n• 15-min precipitation nowcast & multi-station METAR lock"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.84f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberSol,
                            contentColor = Color(0xFF1A1204)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("new_year_greeting_continue_button")
                    ) {
                        Icon(
                            imageVector = WeatherIcons.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isGreek) "Καλή Χρονιά • Συνέχεια" else "Happy New Year • Continue",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StarlightCelebrationBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // Soft champagne-gold ambient corner glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    FestiveAmber.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                center = Offset(w * 0.88f, h * 0.14f),
                radius = w * 0.45f
            ),
            radius = w * 0.45f,
            center = Offset(w * 0.88f, h * 0.14f)
        )
        // Delicate static golden 4-point star sparkles (zero frame overhead)
        val stars = listOf(
            Triple(0.84f, 0.18f, 7.dp.toPx()),
            Triple(0.92f, 0.34f, 4.5.dp.toPx()),
            Triple(0.74f, 0.10f, 4.dp.toPx()),
            Triple(0.14f, 0.86f, 5.dp.toPx()),
            Triple(0.90f, 0.78f, 3.8.dp.toPx())
        )
        stars.forEach { (fx, fy, r) ->
            val cx = w * fx
            val cy = h * fy
            val starColor = ChampagneGold.copy(alpha = 0.55f)
            drawLine(
                color = starColor,
                start = Offset(cx - r, cy),
                end = Offset(cx + r, cy),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = starColor,
                start = Offset(cx, cy - r),
                end = Offset(cx, cy + r),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.75f),
                radius = 1.6.dp.toPx(),
                center = Offset(cx, cy)
            )
        }
    }
}
