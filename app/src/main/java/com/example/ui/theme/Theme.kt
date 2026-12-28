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
  val heroStart: Color,
  val heroEnd: Color,
  val heroBorder: Color,
  val ambientGlow: Color,
  val isDark: Boolean,
)

private val LightOpsColors = OpsSemanticColors(
  info = InfoBlueLight,
  infoContainer = InfoBlueContainerLight,
  warning = AmberWarnLight,
  warningContainer = AmberWarnContainerLight,
  critical = CrimsonCritLight,
  criticalContainer = CrimsonCritContainerLight,
  hook = VioletHookLight,
  hookContainer = VioletHookContainerLight,
  healthy = EmeraldHealthyLight,
  healthyContainer = EmeraldHealthyContainerLight,
  border = GraphiteBorderLight,
  borderStrong = GraphiteBorderStrongLight,
  well = GraphiteWellLight,
  inkMuted = GraphiteMutedLight,
  heroStart = GraphiteSurfaceLight,
  heroEnd = IndigoHeroEndLight,
  heroBorder = IndigoLight.copy(alpha = 0.22f),
  ambientGlow = IndigoLight.copy(alpha = 0.08f),
  isDark = false,
)

private val DarkOpsColors = OpsSemanticColors(
  info = InfoBlueDark,
  infoContainer = InfoBlueContainerDark,
  warning = AmberWarnDark,
  warningContainer = AmberWarnContainerDark,
  critical = CrimsonCritDark,
  criticalContainer = CrimsonCritContainerDark,
  hook = VioletHookDark,
  hookContainer = VioletHookContainerDark,
  healthy = EmeraldHealthyDark,
  healthyContainer = EmeraldHealthyContainerDark,
  border = GraphiteBorderDark,
  borderStrong = GraphiteBorderStrongDark,
  well = GraphiteRaisedDark,
  inkMuted = GraphiteMutedDark,
  heroStart = GraphiteSurfaceDark,
  heroEnd = IndigoHeroEndDark,
  heroBorder = IndigoDark.copy(alpha = 0.28f),
  ambientGlow = IndigoDark.copy(alpha = 0.14f),
  isDark = true,
)

val LocalOpsColors = staticCompositionLocalOf { LightOpsColors }

private val DarkColorScheme = darkColorScheme(
  primary = IndigoDark,
  onPrimary = IndigoDarkOnPrimary,
  primaryContainer = IndigoDarkContainer,
  onPrimaryContainer = OnIndigoDarkContainer,
  secondary = GraphiteMutedDark,
  onSecondary = GraphiteCanvasDark,
  secondaryContainer = GraphiteRaisedDark,
  onSecondaryContainer = GraphiteInkDark,
  tertiary = InfoBlueDark,
  onTertiary = InfoBlueOnTertiaryDark,
  tertiaryContainer = InfoBlueContainerDark,
  onTertiaryContainer = OnInfoBlueContainerDark,
  error = CrimsonCritDark,
  onError = CrimsonOnErrorDark,
  errorContainer = CrimsonCritContainerDark,
  onErrorContainer = OnCrimsonContainerDark,
  background = GraphiteCanvasDark,
  onBackground = GraphiteInkDark,
  surface = GraphiteSurfaceDark,
  onSurface = GraphiteInkDark,
  surfaceVariant = GraphiteRaisedDark,
  onSurfaceVariant = GraphiteMutedDark,
  surfaceContainerLowest = GraphiteCanvasDark,
  surfaceContainerLow = GraphiteSurfaceDark,
  surfaceContainer = GraphiteSurfaceDark,
  surfaceContainerHigh = GraphiteRaisedDark,
  surfaceContainerHighest = GraphiteBorderDark,
  outline = GraphiteBorderStrongDark,
  outlineVariant = GraphiteBorderDark,
)

private val LightColorScheme = lightColorScheme(
  primary = IndigoLight,
  onPrimary = Color.White,
  primaryContainer = IndigoLightContainer,
  onPrimaryContainer = OnIndigoLightContainer,
  secondary = GraphiteMutedLight,
  onSecondary = Color.White,
  secondaryContainer = GraphiteWellLight,
  onSecondaryContainer = GraphiteInkLight,
  tertiary = InfoBlueLight,
  onTertiary = Color.White,
  tertiaryContainer = InfoBlueContainerLight,
  onTertiaryContainer = OnInfoBlueContainerLight,
  error = CrimsonCritLight,
  onError = Color.White,
  errorContainer = CrimsonCritContainerLight,
  onErrorContainer = OnCrimsonContainerLight,
  background = GraphiteCanvasLight,
  onBackground = GraphiteInkLight,
  surface = GraphiteSurfaceLight,
  onSurface = GraphiteInkLight,
  surfaceVariant = GraphiteWellLight,
  onSurfaceVariant = GraphiteMutedLight,
  surfaceContainerLowest = GraphiteSurfaceLight,
  surfaceContainerLow = GraphiteCanvasLight,
  surfaceContainer = GraphiteWellLight,
  surfaceContainerHigh = GraphiteWellLight,
  surfaceContainerHighest = GraphiteBorderLight,
  outline = GraphiteBorderStrongLight,
  outlineVariant = GraphiteBorderLight,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun OtAdminTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  languageMode: com.example.core.AppLanguageMode = com.example.core.AppLanguageMode.SYSTEM,
  content: @Composable () -> Unit,
) {
  val useDark = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }
  val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
  val opsColors = if (useDark) DarkOpsColors else LightOpsColors

  val baseContext = androidx.compose.ui.platform.LocalContext.current
  val baseConfig = androidx.compose.ui.platform.LocalConfiguration.current
  val localizedConfig = androidx.compose.runtime.remember(baseConfig, languageMode) {
    com.example.core.AppLocaleHelper.localizedConfig(baseConfig, languageMode)
  }
  val localizedContext = androidx.compose.runtime.remember(baseContext, baseConfig, languageMode) {
    com.example.core.AppLocaleHelper.wrapContextPreservingBase(baseContext, languageMode)
  }
  val isBangla = androidx.compose.runtime.remember(languageMode, baseConfig) {
    com.example.core.AppLocaleHelper.isBanglaResolved(languageMode)
  }
  val typography = if (isBangla) BengaliAppTypography else AppTypography

  CompositionLocalProvider(
    LocalOpsColors provides opsColors,
    androidx.compose.ui.platform.LocalConfiguration provides localizedConfig,
    androidx.compose.ui.platform.LocalContext provides localizedContext,
    androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = typography,
      shapes = AppShapes,
      content = content,
    )
  }
}

object OpsTheme {
  val colors: OpsSemanticColors
    @Composable get() = LocalOpsColors.current
}
