package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VexoraDarkColorScheme = darkColorScheme(
  primary = VexoraPurple,
  onPrimary = Color.White,
  primaryContainer = VexoraPurpleDeep,
  onPrimaryContainer = VexoraTextPrimaryDark,
  secondary = VexoraElectricBlue,
  onSecondary = VexoraObsidian,
  secondaryContainer = VexoraCardElevated,
  onSecondaryContainer = VexoraElectricBlue,
  tertiary = VexoraPurpleBright,
  onTertiary = VexoraObsidian,
  background = VexoraObsidian,
  onBackground = VexoraTextPrimaryDark,
  surface = VexoraSurfaceDark,
  onSurface = VexoraTextPrimaryDark,
  surfaceVariant = VexoraCardDark,
  onSurfaceVariant = VexoraTextSecondaryDark,
  outline = VexoraOutlineDark,
  error = VexoraError,
  onError = Color.White
)

private val VexoraLightColorScheme = lightColorScheme(
  primary = VexoraPurpleDeep,
  onPrimary = Color.White,
  primaryContainer = VexoraLightCard,
  onPrimaryContainer = VexoraPurpleDeep,
  secondary = Color(0xFF0284C7),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFE0F2FE),
  onSecondaryContainer = Color(0xFF0369A1),
  tertiary = VexoraPurple,
  onTertiary = Color.White,
  background = VexoraLightBg,
  onBackground = VexoraTextPrimaryLight,
  surface = VexoraLightSurface,
  onSurface = VexoraTextPrimaryLight,
  surfaceVariant = Color(0xFFEAEAF4),
  onSurfaceVariant = VexoraTextSecondaryLight,
  outline = VexoraLightOutline,
  error = VexoraError,
  onError = Color.White
)

val VexoraShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VexoraTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit
) {
  val colorScheme = if (darkTheme) VexoraDarkColorScheme else VexoraLightColorScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = VexoraShapes,
    content = content
  )
}
