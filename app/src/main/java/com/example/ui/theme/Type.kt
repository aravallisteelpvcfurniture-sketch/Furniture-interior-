package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.localization.AppLanguage

// Native high-DPI system sans-serif stack provides genuine hinted weights (400/500/600/700/800/900)
// for Latin (English), Devanagari (Hindi), and Gujarati — eliminating faux-bold blur completely.
val CrispDisplayFontFamily: FontFamily = FontFamily.SansSerif
val CrispBodyFontFamily: FontFamily = FontFamily.SansSerif

// Kept as crisp aliases for any existing references
val OutfitFontFamily: FontFamily = CrispDisplayFontFamily
val PlusJakartaSansFontFamily: FontFamily = CrispBodyFontFamily
val JetBrainsMonoFontFamily: FontFamily = FontFamily.SansSerif
val NotoSansDevanagariFontFamily: FontFamily = CrispBodyFontFamily
val NotoSansGujaratiFontFamily: FontFamily = CrispBodyFontFamily

// Razor-sharp tabular KPI numerals (21sp ExtraBold/Bold, zero faux-bold distortion)
val MonoMetricLarge = TextStyle(
    fontFamily = CrispDisplayFontFamily,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 21.sp,
    lineHeight = 25.sp,
    letterSpacing = (-0.3).sp,
    fontFeatureSettings = "tnum"
)

val MonoMetricMedium = TextStyle(
    fontFamily = CrispDisplayFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 15.sp,
    lineHeight = 20.sp,
    letterSpacing = (-0.15).sp,
    fontFeatureSettings = "tnum"
)

fun typographyFor(language: AppLanguage): Typography {
    // System variable sans-serif renders genuine bold Hindi, Gujarati, and English glyphs crisply
    val extraLineBoost = if (language == AppLanguage.HI || language == AppLanguage.GU) 2 else 0
    return Typography(
        displayLarge = TextStyle(
            fontFamily = CrispDisplayFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 32.sp,
            lineHeight = (38 + extraLineBoost).sp,
            letterSpacing = (-0.5).sp
        ),
        headlineLarge = TextStyle(
            fontFamily = CrispDisplayFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 25.sp,
            lineHeight = (30 + extraLineBoost).sp,
            letterSpacing = (-0.3).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = CrispDisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
            lineHeight = (27 + extraLineBoost).sp,
            letterSpacing = (-0.2).sp
        ),
        titleLarge = TextStyle(
            fontFamily = CrispDisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 19.sp,
            lineHeight = (24 + extraLineBoost).sp,
            letterSpacing = (-0.15).sp
        ),
        titleMedium = TextStyle(
            fontFamily = CrispBodyFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            lineHeight = (22 + extraLineBoost).sp,
            letterSpacing = 0.sp
        ),
        titleSmall = TextStyle(
            fontFamily = CrispBodyFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = (20 + extraLineBoost).sp,
            letterSpacing = 0.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = CrispBodyFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            lineHeight = (22 + extraLineBoost).sp,
            letterSpacing = 0.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = CrispBodyFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = (20 + extraLineBoost).sp,
            letterSpacing = 0.1.sp
        ),
        bodySmall = TextStyle(
            fontFamily = CrispBodyFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = (17 + extraLineBoost).sp,
            letterSpacing = 0.1.sp
        ),
        labelLarge = TextStyle(
            fontFamily = CrispBodyFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            lineHeight = (19 + extraLineBoost).sp,
            letterSpacing = 0.1.sp
        ),
        labelMedium = TextStyle(
            fontFamily = CrispBodyFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = (17 + extraLineBoost).sp,
            letterSpacing = 0.1.sp
        ),
        labelSmall = TextStyle(
            fontFamily = CrispBodyFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            lineHeight = (14 + extraLineBoost).sp,
            letterSpacing = 0.15.sp
        )
    )
}

// Default typography reference for compatibility
val Typography = typographyFor(AppLanguage.EN)
