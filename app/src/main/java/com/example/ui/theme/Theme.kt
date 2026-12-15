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
    primary = AravalliNavy,
    onPrimary = Color.White,
    primaryContainer = AravalliNavyContainer,
    onPrimaryContainer = OnAravalliNavyContainer,
    secondary = CopperBrass,
    onSecondary = Color.White,
    secondaryContainer = CopperContainer,
    onSecondaryContainer = OnCopperContainer,
    tertiary = BrushedSteel,
    onTertiary = Color.White,
    tertiaryContainer = SteelContainer,
    onTertiaryContainer = OnSteelContainer,
    background = AlabasterCanvas,
    onBackground = TextPrimaryInk,
    surface = SurfaceWhite,
    onSurface = TextPrimaryInk,
    surfaceVariant = SurfaceVariantWarm,
    onSurfaceVariant = TextSecondaryInk,
    outline = OutlineSubtle,
    error = UdharRed,
    onError = Color.White,
    errorContainer = UdharRedBg,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = CopperBrassLight,
    onPrimary = Color(0xFF2B1402),
    primaryContainer = AravalliNavy,
    onPrimaryContainer = Color(0xFFE0EDFA),
    secondary = Color(0xFF7BB2DC),
    onSecondary = Color(0xFF0A2438),
    secondaryContainer = DarkSurfaceHigh,
    onSecondaryContainer = Color(0xFFD6E8F8),
    tertiary = Color(0xFF9FB5C9),
    onTertiary = Color(0xFF132433),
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
