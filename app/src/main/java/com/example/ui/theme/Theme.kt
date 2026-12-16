package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val CreatorDarkColorScheme =
  darkColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    primaryContainer = ElectricVioletContainer,
    onPrimaryContainer = OnElectricVioletContainer,
    secondary = CineAmber,
    onSecondary = Color(0xFF1A1100),
    secondaryContainer = CineAmberContainer,
    onSecondaryContainer = OnCineAmberContainer,
    tertiary = EmeraldCue,
    onTertiary = Color(0xFF001F14),
    tertiaryContainer = EmeraldCueContainer,
    onTertiaryContainer = OnEmeraldCueContainer,
    error = StudioCoral,
    errorContainer = StudioCoralContainer,
    onErrorContainer = OnStudioCoralContainer,
    background = ObsidianVoid,
    onBackground = StudioWhite,
    surface = ObsidianSurface,
    onSurface = StudioWhite,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = StudioMuted,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceBright,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF232B40),
  )

private val CreatorLightColorScheme =
  lightColorScheme(
    primary = VioletLightPrimary,
    onPrimary = Color.White,
    primaryContainer = VioletLightContainer,
    onPrimaryContainer = Color(0xFF1D0D6E),
    secondary = AmberLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = AmberLightContainer,
    onSecondaryContainer = Color(0xFF331D00),
    tertiary = Color(0xFF058A61),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD6FAED),
    onTertiaryContainer = Color(0xFF00291B),
    background = PaperCanvas,
    onBackground = InkPrimary,
    surface = PaperSurface,
    onSurface = InkPrimary,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = PaperOutline,
    outlineVariant = Color(0xFFE2E7F2),
  )

val CreatorOSShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun CreatorOSTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) CreatorDarkColorScheme else CreatorLightColorScheme
  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
      }
    }
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = CreatorOSTypography,
    shapes = CreatorOSShapes,
    content = content,
  )
}
