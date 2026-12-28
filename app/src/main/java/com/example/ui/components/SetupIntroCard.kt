package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.ui.theme.AmberSol
import com.example.ui.theme.CoralWarmth
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanZephyr
import com.example.ui.theme.EmeraldBreeze
import com.example.ui.theme.WeatherIcons

/**
 * Step progress indicator pills used at the top of the 2-step first-setup flow.
 */
@Composable
fun SetupStepProgressPills(
    currentStep: Int,
    totalSteps: Int = 2,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(totalSteps) { index ->
            val isActive = index == currentStep
            Box(
                modifier = Modifier
                    .height(6.dp)
                    .width(if (isActive) 24.dp else 8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isActive) {
                            Brush.horizontalGradient(listOf(CyanZephyr, EmeraldBreeze))
                        } else {
                            Brush.horizontalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.28f),
                                    Color.White.copy(alpha = 0.28f)
                                )
                            )
                        }
                    )
            )
        }
    }
}

/**
 * Prominent glowing arrow CTA button at the bottom of Step 0 (About Zephyr Weather)
 * that advances the user to Step 1 (Location & GPS Setup).
 */
@Composable
fun SetupContinueArrowButton(
    language: AppLanguage,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.4.dp,
            brush = Brush.horizontalGradient(listOf(CyanZephyr, EmeraldBreeze))
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        CyanZephyr.copy(alpha = 0.30f),
                        EmeraldBreeze.copy(alpha = 0.28f)
                    )
                )
            )
            .clickable { onContinue() }
            .testTag("setup_next_arrow_button")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isGreek) "Επιλέξτε την Τοποθεσία σας" else "Set Up Your Location",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isGreek) {
                        "Με GPS ή αναζήτηση σε όλο τον κόσμο"
                    } else {
                        "Use GPS or search any city worldwide"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanGlow.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Tactile luminous right-arrow circle button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(CyanZephyr, EmeraldBreeze)
                        )
                    )
            ) {
                Icon(
                    imageVector = WeatherIcons.ArrowForward,
                    contentDescription = if (isGreek) "Επόμενο" else "Next",
                    tint = Color(0xFF061526),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/**
 * Polished Liquid Glass showcase card shown as Step 1 of first setup,
 * introducing Zephyr Weather's key capabilities and its creator, Jim Kapsalis.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupAboutAndCreatorCard(
    language: AppLanguage,
    appVersionLabel: String = "v1.5.3.1",
    modifier: Modifier = Modifier
) {
    val isGreek = language == AppLanguage.GREEK

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("setup_about_app_card"),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF0B1A2E).copy(alpha = 0.64f)
        ),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    // Subtle atmospheric cyan & emerald radial aurora wash
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CyanZephyr.copy(alpha = 0.24f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.92f, size.height * 0.08f),
                            radius = size.maxDimension * 0.55f
                        ),
                        radius = size.maxDimension * 0.55f,
                        center = Offset(size.width * 0.92f, size.height * 0.08f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                EmeraldBreeze.copy(alpha = 0.16f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.08f, size.height * 0.92f),
                            radius = size.maxDimension * 0.48f
                        ),
                        radius = size.maxDimension * 0.48f,
                        center = Offset(size.width * 0.08f, size.height * 0.92f)
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Pill Row: Meet Zephyr + Version / Open-Source Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = CyanZephyr.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.42f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = WeatherIcons.AutoAwesome,
                                contentDescription = null,
                                tint = CyanGlow,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isGreek) "ΓΝΩΡΙΣΤΕ ΤΟ ZEPHYR" else "MEET ZEPHYR WEATHER",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = CyanGlow,
                                letterSpacing = 0.6.sp
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                    ) {
                        Text(
                            text = "$appVersionLabel • Open Source",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.86f),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // Brand Emblem + Welcome Headline & Mission Description
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF133357),
                        border = BorderStroke(
                            1.4.dp,
                            Brush.linearGradient(listOf(CyanZephyr, EmeraldBreeze))
                        ),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = WeatherIcons.PartlySunny,
                                contentDescription = null,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGreek) "Ο καιρός, όπως πρέπει." else "Weather, done right.",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = CyanGlow
                        )
                        Text(
                            text = "Zephyr Weather",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }

                Text(
                    text = if (isGreek) {
                        "Ακριβείς προγνώσεις σε πραγματικό χρόνο, ζωντανές κάμερες από πόλεις σε όλο τον κόσμο, διαδραστικό ραντάρ βροχής & ανέμου και άμεσες ειδοποιήσεις—γρήγορο, καθαρό και χωρίς καμία διαφήμιση."
                    } else {
                        "Real-time forecasts, live sky cameras from towns around the world, interactive rain & wind radar, and instant storm alerts—built to feel effortless, fast, and completely ad-free."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.82f),
                    lineHeight = 20.sp
                )

                // 2x2 Feature Bento Grid
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SetupFeatureTile(
                            icon = WeatherIcons.PartlySunny,
                            iconTint = Color.Unspecified,
                            accentColor = CyanZephyr,
                            title = if (isGreek) "Ακριβείς Προγνώσεις" else "Hyper-Local Forecasts",
                            subtitle = if (isGreek) "Ωριαία & 10ήμερη για κάθε πόλη ή χωριό" else "Hourly & 10-day outlook for any place",
                            modifier = Modifier.weight(1f)
                        )
                        SetupFeatureTile(
                            icon = WeatherIcons.Videocam,
                            iconTint = EmeraldBreeze,
                            accentColor = EmeraldBreeze,
                            title = if (isGreek) "Ζωντανές Κάμερες" else "Live World Cameras",
                            subtitle = if (isGreek) "Εικόνα ουρανού με ανανέωση κάθε λεπτό" else "Real-time sky views updated every min",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SetupFeatureTile(
                            icon = WeatherIcons.NavRadarActive,
                            iconTint = Color.Unspecified,
                            accentColor = AmberSol,
                            title = if (isGreek) "Ζωντανό Ραντάρ" else "Interactive Radar",
                            subtitle = if (isGreek) "Βροχή, άνεμος & νέφωση ζωντανά" else "Live precipitation, wind & clouds",
                            modifier = Modifier.weight(1f)
                        )
                        SetupFeatureTile(
                            icon = WeatherIcons.NotificationsActive,
                            iconTint = CoralWarmth,
                            accentColor = CoralWarmth,
                            title = if (isGreek) "Ειδοποιήσεις & Widgets" else "Alerts & Widgets",
                            subtitle = if (isGreek) "Προειδοποιήσεις & ζωντανά widgets" else "Storm warnings & sky-aware widgets",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.padding(vertical = 2.dp)
                )

                // Meet the Creator Spotlight Panel
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF102744).copy(alpha = 0.62f),
                    border = BorderStroke(1.dp, CyanZephyr.copy(alpha = 0.30f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_creator_spotlight_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Luminous Gradient Monogram Badge
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                Color(0xFF0E3A64),
                                                Color(0xFF0B2545)
                                            )
                                        )
                                    )
                                    .border(
                                        width = 1.6.dp,
                                        brush = Brush.linearGradient(
                                            colors = listOf(CyanZephyr, EmeraldBreeze, AmberSol)
                                        ),
                                        shape = CircleShape
                                    )
                            ) {
                                Text(
                                    text = "JK",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    letterSpacing = 0.8.sp
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isGreek) "ΔΗΜΙΟΥΡΓΟΣ" else "CRAFTED BY",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = EmeraldBreeze,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = "Jim Kapsalis",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (isGreek) {
                                        "Δημιουργός & Android Developer • Ελλάδα"
                                    } else {
                                        "Creator & Android Developer • Greece"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.74f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Text(
                            text = if (isGreek) {
                                "«Έφτιαξα το Zephyr Weather για να είναι η εφαρμογή καιρού που πάντα ήθελα—αληθινή ακρίβεια, ζωντανές κάμερες, ομαλές κινήσεις και καμία διαφήμιση. Κάθε λεπτομέρεια έχει φτιαχτεί με μεράκι στην Ελλάδα και μοιράζεται ανοιχτά με όλους.»"
                            } else {
                                "\"I built Zephyr Weather to be the weather app I always wanted—honest forecasts, live cameras, smooth animations, and zero ads or bloat. Every detail is made with care in Greece and shared openly with everyone.\""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.86f),
                            lineHeight = 19.sp
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CreatorMetaChip(
                                text = "GitHub • JimKapsalis/Zephyr-Weather",
                                accent = CyanGlow
                            )
                            CreatorMetaChip(
                                text = if (isGreek) "Χωρίς Διαφημίσεις • MIT" else "100% Free & Ad-Free • MIT",
                                accent = EmeraldBreeze
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupFeatureTile(
    icon: ImageVector,
    iconTint: Color,
    accentColor: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF10243F).copy(alpha = 0.56f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.24f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.16f),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.70f),
                maxLines = 2,
                lineHeight = 14.sp,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CreatorMetaChip(
    text: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.34f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.90f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
