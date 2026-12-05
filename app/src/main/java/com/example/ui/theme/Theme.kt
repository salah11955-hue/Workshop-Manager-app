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

private val DarkColorScheme = darkColorScheme(
    primary = RacingOrangeLight,
    onPrimary = Color(0xFF1A0900),
    primaryContainer = Color(0xFF5C2200),
    onPrimaryContainer = RacingOrangeContainer,
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF0A1929),
    secondaryContainer = Color(0xFF1E3A5F),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF022C22),
    background = SurfaceDark,
    onBackground = OnSurfaceDark,
    surface = CardDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = Color(0xFF0A0F15),
    surfaceContainerLow = Color(0xFF121A24),
    surfaceContainer = CardDark,
    surfaceContainerHigh = Color(0xFF1C2735),
    surfaceContainerHighest = Color(0xFF243244),
    outline = OutlineDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

private val LightColorScheme = lightColorScheme(
    primary = NavyDeep,
    onPrimary = Color.White,
    primaryContainer = NavySoft,
    onPrimaryContainer = NavyDeep,
    secondary = RacingOrange,
    onSecondary = Color.White,
    secondaryContainer = RacingOrangeContainer,
    onSecondaryContainer = RacingOrangeOnContainer,
    tertiary = StatusEmerald,
    onTertiary = Color.White,
    tertiaryContainer = StatusEmeraldBg,
    onTertiaryContainer = Color(0xFF064E3B),
    background = SurfaceLight,
    onBackground = OnSurfaceLight,
    surface = CardLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = CardLight,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = SurfaceLight,
    surfaceContainerHigh = CardLight,
    surfaceContainerHighest = SurfaceVariantLight,
    outline = OutlineLight,
    error = StatusCrimson,
    onError = Color.White
)

val WorkshopShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun WorkshopTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = WorkshopShapes,
        content = content
    )
}
