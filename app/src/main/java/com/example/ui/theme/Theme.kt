package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.model.AppThemeSetting
import com.example.model.WordColorPalette

private val AegeanNightColorScheme = darkColorScheme(
    primary = CyanZephyr,
    onPrimary = SkyAbyss,
    primaryContainer = Color(0xFF0E3A5D),
    onPrimaryContainer = CyanGlow,
    secondary = AmberSol,
    onSecondary = SkyAbyss,
    secondaryContainer = Color(0xFF423006),
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = EmeraldBreeze,
    onTertiary = SkyAbyss,
    background = SkyAbyss,
    onBackground = TextPrimaryDark,
    surface = SkyMidnight,
    onSurface = TextPrimaryDark,
    surfaceVariant = SkySlateSurface,
    onSurfaceVariant = TextSecondaryDark,
    outline = SkyBorderSubtle,
    error = CoralWarmth
)

private val MediterraneanDawnColorScheme = darkColorScheme(
    primary = Color(0xFFFBBF24),
    onPrimary = Color(0xFF1B1A3A),
    primaryContainer = Color(0xFF5A3A10),
    onPrimaryContainer = Color(0xFFFDE68A),
    secondary = Color(0xFFFB7185),
    onSecondary = Color(0xFF1B1A3A),
    secondaryContainer = Color(0xFF4C1D24),
    onSecondaryContainer = Color(0xFFFECDD3),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF1B1A3A),
    background = Color(0xFF131126),
    onBackground = Color(0xFFFFF7ED),
    surface = Color(0xFF1C1938),
    onSurface = Color(0xFFFFF7ED),
    surfaceVariant = Color(0xFF28234D),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF4A3B69),
    error = Color(0xFFF43F5E)
)

private val CycladicCobaltColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF031633),
    primaryContainer = Color(0xFF073763),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF031633),
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF031633),
    background = Color(0xFF021226),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF061E3D),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF0C2C57),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF1D4E89),
    error = Color(0xFFFB7185)
)

private val OnyxMinimalColorScheme = darkColorScheme(
    primary = Color(0xFFCBD5E1),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF1E293B),
    onPrimaryContainer = Color(0xFFF1F5F9),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF000000),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF0A0A0A),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF171717),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF262626),
    error = Color(0xFFEF4444)
)

private val EmeraldAuroraColorScheme = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF022C22),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF022C22),
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF022C22),
    background = Color(0xFF021B17),
    onBackground = Color(0xFFECFDF5),
    surface = Color(0xFF042F29),
    onSurface = Color(0xFFECFDF5),
    surfaceVariant = Color(0xFF064E3B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF047857),
    error = Color(0xFFFB7185)
)

private val SunsetCrimsonColorScheme = darkColorScheme(
    primary = Color(0xFFFB7185),
    onPrimary = Color(0xFF4C0519),
    primaryContainer = Color(0xFF881337),
    onPrimaryContainer = Color(0xFFFECDD3),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF4C0519),
    secondaryContainer = Color(0xFF78350F),
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = Color(0xFFE879F9),
    onTertiary = Color(0xFF4C0519),
    background = Color(0xFF19030A),
    onBackground = Color(0xFFFFF1F2),
    surface = Color(0xFF2D0613),
    onSurface = Color(0xFFFFF1F2),
    surfaceVariant = Color(0xFF4C0519),
    onSurfaceVariant = Color(0xFFFDA4AF),
    outline = Color(0xFF9F1239),
    error = Color(0xFFF43F5E)
)

private val CyberpunkNeonColorScheme = darkColorScheme(
    primary = Color(0xFFE879F9),
    onPrimary = Color(0xFF3B0764),
    primaryContainer = Color(0xFF701A75),
    onPrimaryContainer = Color(0xFFF5D0FE),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF031633),
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF031633),
    background = Color(0xFF0F071F),
    onBackground = Color(0xFFFAF5FF),
    surface = Color(0xFF1E1035),
    onSurface = Color(0xFFFAF5FF),
    surfaceVariant = Color(0xFF3B0764),
    onSurfaceVariant = Color(0xFFD8B4FE),
    outline = Color(0xFFA855F7),
    error = Color(0xFFFB7185)
)

@Composable
fun MyApplicationTheme(
    themeSetting: AppThemeSetting = AppThemeSetting.AEGEAN_NIGHT,
    wordColorPalette: WordColorPalette = WordColorPalette.STANDARD_WHITE,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeSetting) {
        AppThemeSetting.AEGEAN_NIGHT -> AegeanNightColorScheme
        AppThemeSetting.MEDITERRANEAN_DAWN -> MediterraneanDawnColorScheme
        AppThemeSetting.CYCLADIC_COBALT -> CycladicCobaltColorScheme
        AppThemeSetting.ONYX_MINIMAL -> OnyxMinimalColorScheme
        AppThemeSetting.EMERALD_AURORA -> EmeraldAuroraColorScheme
        AppThemeSetting.SUNSET_CRIMSON -> SunsetCrimsonColorScheme
        AppThemeSetting.CYBERPUNK_NEON -> CyberpunkNeonColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
