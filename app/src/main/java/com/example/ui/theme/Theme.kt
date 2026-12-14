package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SoundPulseColorScheme =
  darkColorScheme(
    primary = AcidLime,
    onPrimary = VoidBlack,
    primaryContainer = ElevatedGraphite,
    onPrimaryContainer = OffWhite,
    secondary = AcidLimeMuted,
    onSecondary = VoidBlack,
    secondaryContainer = ElevatedGraphite,
    onSecondaryContainer = OffWhite,
    tertiary = LikedMint,
    onTertiary = VoidBlack,
    tertiaryContainer = ElevatedGraphite,
    onTertiaryContainer = OffWhite,
    background = VoidBlack,
    onBackground = OffWhite,
    surface = CarbonSurface,
    onSurface = OffWhite,
    surfaceVariant = ElevatedGraphite,
    onSurfaceVariant = MutedSlate,
    outline = GraphiteStroke,
    outlineVariant = DimSlate,
    error = DangerCrimson,
    onError = OffWhite,
  )

val SoundPulseShapes =
  Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun SoundPulseTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = SoundPulseColorScheme,
    typography = Typography,
    shapes = SoundPulseShapes,
    content = content,
  )
}
