package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CyberPhonkColorScheme =
  darkColorScheme(
    primary = AcidLime,
    onPrimary = VoidBlack,
    primaryContainer = ElevatedGraphite,
    onPrimaryContainer = AcidLime,
    secondary = HyperMagenta,
    onSecondary = VoidBlack,
    secondaryContainer = ElevatedGraphite,
    onSecondaryContainer = HyperMagenta,
    tertiary = CyberCyan,
    onTertiary = VoidBlack,
    tertiaryContainer = ElevatedGraphite,
    onTertiaryContainer = CyberCyan,
    background = VoidBlack,
    onBackground = OffWhite,
    surface = CarbonSurface,
    onSurface = OffWhite,
    surfaceVariant = ElevatedGraphite,
    onSurfaceVariant = MutedSlate,
    outline = GraphiteStroke,
    outlineVariant = DimSlate,
    error = DangerCrimson,
    onError = VoidBlack,
  )

val SoundPulseShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

@Composable
fun SoundPulseTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = CyberPhonkColorScheme,
    typography = Typography,
    shapes = SoundPulseShapes,
    content = content,
  )
}
