package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.localization.AppLanguage

private val LightColorScheme = lightColorScheme(
    primary = MorningGloryBlueDark,
    onPrimary = Color.White,
    primaryContainer = SoftSkySurface,
    onPrimaryContainer = MorningGloryBlueDark,
    secondary = BrushedGold,
    onSecondary = OnBrushedGold,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = OnGoldContainerLight,
    tertiary = MorningGloryBlue,
    onTertiary = Color.White,
    tertiaryContainer = SoftSkySurface,
    onTertiaryContainer = MorningGloryInk,
    background = MorningGloryCanvas,
    onBackground = MorningGloryInk,
    surface = SurfaceWhite,
    onSurface = MorningGloryInk,
    surfaceVariant = SoftSkySurface,
    onSurfaceVariant = MorningGloryMutedText,
    outline = MorningGloryCardBorder,
    error = CrispAlertRed,
    onError = Color.White,
    errorContainer = CrispAlertRedBg,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = MorningGlorySky,
    onPrimary = Color.White,
    primaryContainer = MorningGloryDarkSurfaceHigh,
    onPrimaryContainer = MorningGloryDarkTextPrimary,
    secondary = BrushedGoldLight,
    onSecondary = OnBrushedGold,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = OnGoldContainerDark,
    tertiary = Color(0xFF60A5FA),
    onTertiary = MorningGloryDarkCanvas,
    background = MorningGloryDarkCanvas,
    onBackground = MorningGloryDarkTextPrimary,
    surface = MorningGloryDarkSurface,
    onSurface = MorningGloryDarkTextPrimary,
    surfaceVariant = MorningGloryDarkSurfaceHigh,
    onSurfaceVariant = MorningGloryDarkTextSecondary,
    outline = MorningGloryDarkOutline,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C1515),
    onErrorContainer = Color(0xFFFECACA)
)

val AravalliShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AravalliXSaleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    language: AppLanguage = AppLanguage.EN,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val localizedTypography = remember(language) { typographyFor(language) }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = localizedTypography,
        shapes = AravalliShapes,
        content = content
    )
}
