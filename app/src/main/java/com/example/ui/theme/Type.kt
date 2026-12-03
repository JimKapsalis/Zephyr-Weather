package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Single-weight Normal (400) font registrations allow Android & Jetpack Compose's
 * FontSynthesis.All to synthesize genuine bold/heavy filled strokes whenever
 * SemiBold (600), Bold (700), ExtraBold (800), or Black (900) is requested.
 */
val ZephyrDisplayFontFamily = FontFamily(
    Font(R.font.manrope, FontWeight.Normal)
)

val ZephyrBodyFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal)
)

private val DisplayInkShadow = Shadow(
    color = Color(0x7A020814),
    offset = Offset(0f, 3f),
    blurRadius = 8f
)

private val HeadingInkShadow = Shadow(
    color = Color(0x5A020814),
    offset = Offset(0f, 1.5f),
    blurRadius = 4f
)

private val BodyInkShadow = Shadow(
    color = Color(0x42020814),
    offset = Offset(0f, 1f),
    blurRadius = 2.5f
)

val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = ZephyrDisplayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSynthesis = FontSynthesis.All,
        fontSize = 56.sp,
        lineHeight = 60.sp,
        letterSpacing = (-1.4).sp,
        fontFeatureSettings = "tnum",
        shadow = DisplayInkShadow
    ),
    displaySmall = TextStyle(
        fontFamily = ZephyrDisplayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSynthesis = FontSynthesis.All,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
        shadow = HeadingInkShadow
    ),
    headlineMedium = TextStyle(
        fontFamily = ZephyrDisplayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSynthesis = FontSynthesis.All,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
        shadow = HeadingInkShadow
    ),
    headlineSmall = TextStyle(
        fontFamily = ZephyrDisplayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSynthesis = FontSynthesis.All,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.25).sp,
        fontFeatureSettings = "tnum",
        shadow = HeadingInkShadow
    ),
    titleLarge = TextStyle(
        fontFamily = ZephyrDisplayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSynthesis = FontSynthesis.All,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
        shadow = HeadingInkShadow
    ),
    titleMedium = TextStyle(
        fontFamily = ZephyrDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSynthesis = FontSynthesis.All,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
        shadow = BodyInkShadow
    ),
    titleSmall = TextStyle(
        fontFamily = ZephyrDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSynthesis = FontSynthesis.All,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum",
        shadow = BodyInkShadow
    ),
    bodyLarge = TextStyle(
        fontFamily = ZephyrBodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSynthesis = FontSynthesis.All,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        shadow = BodyInkShadow
    ),
    bodyMedium = TextStyle(
        fontFamily = ZephyrBodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSynthesis = FontSynthesis.All,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        shadow = BodyInkShadow
    ),
    bodySmall = TextStyle(
        fontFamily = ZephyrBodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSynthesis = FontSynthesis.All,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        shadow = BodyInkShadow
    ),
    labelLarge = TextStyle(
        fontFamily = ZephyrBodyFontFamily,
        fontWeight = FontWeight.Bold,
        fontSynthesis = FontSynthesis.All,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
        shadow = BodyInkShadow
    ),
    labelMedium = TextStyle(
        fontFamily = ZephyrBodyFontFamily,
        fontWeight = FontWeight.Bold,
        fontSynthesis = FontSynthesis.All,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
        shadow = BodyInkShadow
    ),
    labelSmall = TextStyle(
        fontFamily = ZephyrBodyFontFamily,
        fontWeight = FontWeight.Bold,
        fontSynthesis = FontSynthesis.All,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum",
        shadow = BodyInkShadow
    )
)
