package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = GoldAccent,
    onPrimary = Color.White,
    primaryContainer = GoldContainerLight,
    onPrimaryContainer = OnGoldContainerLight,
    secondary = AravalliNavy,
    onSecondary = Color.White,
    secondaryContainer = AravalliNavyContainer,
    onSecondaryContainer = OnAravalliNavyContainer,
    tertiary = BrushedSteel,
    onTertiary = Color.White,
    tertiaryContainer = SteelContainer,
    onTertiaryContainer = OnSteelContainer,
    background = LightSettingsCanvas,
    onBackground = AppleDarkInk,
    surface = SurfaceWhite,
    onSurface = AppleDarkInk,
    surfaceVariant = AppleSurfacePill,
    onSurfaceVariant = AppleTextMuted,
    outline = AppleBorderLight,
    error = UdharRed,
    onError = Color.White,
    errorContainer = UdharRedBg,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = GoldAccentLight,
    onPrimary = Color(0xFF1F1600),
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = OnGoldContainerDark,
    secondary = Color(0xFF93C5FD),
    onSecondary = Color(0xFF0B1F38),
    secondaryContainer = DarkSurfaceHigh,
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFFCBD5E1),
    onTertiary = Color(0xFF0F172A),
    background = DarkCanvas,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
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
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AravalliShapes,
        content = content
    )
}
