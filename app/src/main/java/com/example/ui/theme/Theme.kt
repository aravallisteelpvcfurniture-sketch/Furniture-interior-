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
    primary = BrushedGold,
    onPrimary = Color.White,
    primaryContainer = GoldContainerLight,
    onPrimaryContainer = OnGoldContainerLight,
    secondary = EspressoBronzeStart,
    onSecondary = Color.White,
    secondaryContainer = WarmPillSurface,
    onSecondaryContainer = EspressoBronzeStart,
    tertiary = CopperBrass,
    onTertiary = Color.White,
    tertiaryContainer = CopperContainer,
    onTertiaryContainer = OnCopperContainer,
    background = WarmIvoryCanvas,
    onBackground = EspressoInk,
    surface = SurfaceWhite,
    onSurface = EspressoInk,
    surfaceVariant = WarmPillSurface,
    onSurfaceVariant = EspressoMutedText,
    outline = WarmCardBorder,
    error = CrispAlertRed,
    onError = Color.White,
    errorContainer = CrispAlertRedBg,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = BrushedGoldLight,
    onPrimary = EspressoBronzeEnd,
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = OnGoldContainerDark,
    secondary = Color(0xFFD7BE9B),
    onSecondary = EspressoBronzeEnd,
    secondaryContainer = EspressoDarkSurfaceHigh,
    onSecondaryContainer = EspressoDarkTextPrimary,
    tertiary = CopperBrassLight,
    onTertiary = EspressoBronzeEnd,
    background = EspressoDarkCanvas,
    onBackground = EspressoDarkTextPrimary,
    surface = EspressoDarkSurface,
    onSurface = EspressoDarkTextPrimary,
    surfaceVariant = EspressoDarkSurfaceHigh,
    onSurfaceVariant = EspressoDarkTextSecondary,
    outline = EspressoDarkOutline,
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
