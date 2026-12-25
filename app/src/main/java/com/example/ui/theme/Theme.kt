package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class OpsSemanticColors(
  val info: Color,
  val infoContainer: Color,
  val warning: Color,
  val warningContainer: Color,
  val critical: Color,
  val criticalContainer: Color,
  val hook: Color,
  val hookContainer: Color,
  val healthy: Color,
  val healthyContainer: Color,
  val border: Color,
  val borderStrong: Color,
  val well: Color,
  val inkMuted: Color,
  val isDark: Boolean,
)

private val LightOpsColors = OpsSemanticColors(
  info = InfoSkyLight,
  infoContainer = InfoSkyContainerLight,
  warning = AmberWarnLight,
  warningContainer = AmberWarnContainerLight,
  critical = RoseCritLight,
  criticalContainer = RoseCritContainerLight,
  hook = VioletHookLight,
  hookContainer = VioletHookContainerLight,
  healthy = EmeraldLight,
  healthyContainer = EmeraldLightContainer,
  border = SlateBorderLight,
  borderStrong = SlateBorderStrongLight,
  well = SlateWellLight,
  inkMuted = SlateMutedLight,
  isDark = false,
)

private val DarkOpsColors = OpsSemanticColors(
  info = InfoSkyDark,
  infoContainer = InfoSkyContainerDark,
  warning = AmberWarnDark,
  warningContainer = AmberWarnContainerDark,
  critical = RoseCritDark,
  criticalContainer = RoseCritContainerDark,
  hook = VioletHookDark,
  hookContainer = VioletHookContainerDark,
  healthy = EmeraldDark,
  healthyContainer = EmeraldDarkContainer,
  border = SlateBorderDark,
  borderStrong = SlateBorderStrongDark,
  well = SlateRaisedDark,
  inkMuted = SlateMutedDark,
  isDark = true,
)

val LocalOpsColors = staticCompositionLocalOf { LightOpsColors }

private val DarkColorScheme = darkColorScheme(
  primary = EmeraldDark,
  onPrimary = Color(0xFF022C22),
  primaryContainer = EmeraldDarkContainer,
  onPrimaryContainer = OnEmeraldDarkContainer,
  secondary = SlateMutedDark,
  onSecondary = SlateCanvasDark,
  secondaryContainer = SlateRaisedDark,
  onSecondaryContainer = SlateInkDark,
  tertiary = InfoSkyDark,
  onTertiary = Color(0xFF082F49),
  tertiaryContainer = InfoSkyContainerDark,
  onTertiaryContainer = Color(0xFFBAE6FD),
  error = RoseCritDark,
  onError = Color(0xFF450A0A),
  errorContainer = RoseCritContainerDark,
  onErrorContainer = Color(0xFFFECACA),
  background = SlateCanvasDark,
  onBackground = SlateInkDark,
  surface = SlateSurfaceDark,
  onSurface = SlateInkDark,
  surfaceVariant = SlateRaisedDark,
  onSurfaceVariant = SlateMutedDark,
  outline = SlateBorderStrongDark,
  outlineVariant = SlateBorderDark,
)

private val LightColorScheme = lightColorScheme(
  primary = EmeraldLight,
  onPrimary = Color.White,
  primaryContainer = EmeraldLightContainer,
  onPrimaryContainer = OnEmeraldLightContainer,
  secondary = SlateMutedLight,
  onSecondary = Color.White,
  secondaryContainer = SlateWellLight,
  onSecondaryContainer = SlateInkLight,
  tertiary = InfoSkyLight,
  onTertiary = Color.White,
  tertiaryContainer = InfoSkyContainerLight,
  onTertiaryContainer = Color(0xFF0C4A6E),
  error = RoseCritLight,
  onError = Color.White,
  errorContainer = RoseCritContainerLight,
  onErrorContainer = Color(0xFF7F1D1D),
  background = SlateCanvasLight,
  onBackground = SlateInkLight,
  surface = SlateSurfaceLight,
  onSurface = SlateInkLight,
  surfaceVariant = SlateWellLight,
  onSurfaceVariant = SlateMutedLight,
  outline = SlateBorderStrongLight,
  outlineVariant = SlateBorderLight,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun OtAdminTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  content: @Composable () -> Unit,
) {
  val useDark = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }
  val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
  val opsColors = if (useDark) DarkOpsColors else LightOpsColors

  CompositionLocalProvider(LocalOpsColors provides opsColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AppTypography,
      shapes = AppShapes,
      content = content,
    )
  }
}

object OpsTheme {
  val colors: OpsSemanticColors
    @Composable get() = LocalOpsColors.current
}
