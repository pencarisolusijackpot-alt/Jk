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

private val DarkColorScheme =
  darkColorScheme(
    primary = SignalOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A1B08),
    onPrimaryContainer = SignalOrangeSoft,
    secondary = TacticalEmerald,
    onSecondary = Color(0xFF032113),
    secondaryContainer = Color(0xFF0D2E1F),
    onSecondaryContainer = Color(0xFF9DF5C8),
    tertiary = PhosphorAmber,
    onTertiary = Color(0xFF2B1B00),
    background = ObsidianBg,
    onBackground = TitaniumText,
    surface = GunmetalSurface,
    onSurface = TitaniumText,
    surfaceVariant = GunmetalElevated,
    onSurfaceVariant = SlateMuted,
    outline = GunmetalBorder,
    error = AlertRed,
    onError = Color.White,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = SignalOrangeDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE1D0),
    onPrimaryContainer = Color(0xFF471700),
    secondary = TacticalEmeraldDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFF7E2),
    onSecondaryContainer = Color(0xFF002B16),
    tertiary = PhosphorAmber,
    onTertiary = Color(0xFF281800),
    background = AnodizedBg,
    onBackground = CarbonInk,
    surface = AnodizedSurface,
    onSurface = CarbonInk,
    surfaceVariant = AnodizedElevated,
    onSurfaceVariant = CarbonMuted,
    outline = AnodizedBorder,
    error = AlertRed,
    onError = Color.White,
  )

private val HTLokalShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun HTLokalTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = HTLokalTypography,
    shapes = HTLokalShapes,
    content = content,
  )
}
