package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PrismDarkColorScheme =
  darkColorScheme(
    primary = PrismCyan,
    onPrimary = StudioBg,
    primaryContainer = StudioSurfaceHighlight,
    onPrimaryContainer = PrismCyan,
    secondary = PrismCrimson,
    onSecondary = TextPrimary,
    secondaryContainer = StudioSurfaceElevated,
    onSecondaryContainer = PrismCrimson,
    tertiary = PrismAmber,
    onTertiary = StudioBg,
    background = StudioBg,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = StudioBorder,
    outlineVariant = TextMuted,
  )

private val PrismShapes =
  Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
  )

@Composable
fun PrismCutTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = PrismDarkColorScheme,
    typography = Typography,
    shapes = PrismShapes,
    content = content,
  )
}
