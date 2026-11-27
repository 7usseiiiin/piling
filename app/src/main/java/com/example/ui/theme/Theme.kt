package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

data class PilingExtendedColors(
  val isFieldMode: Boolean,
  val isDark: Boolean,
  val lineBorder: Color,
  val centerColumnBg: Color,
  val dotEmptyBorder: Color,
  val mutedText: Color,
  val panelBg: Color,
  val boardBg: Color,
  val accentBadgeBg: Color,
)

val LocalPilingColors =
  staticCompositionLocalOf {
    PilingExtendedColors(
      isFieldMode = false,
      isDark = false,
      lineBorder = LightLine,
      centerColumnBg = CenterTintLight,
      dotEmptyBorder = LightLine,
      mutedText = LightMute,
      panelBg = LightPanel,
      boardBg = LightBg,
      accentBadgeBg = AccentTeal,
    )
  }

private val LightColors =
  lightColorScheme(
    primary = DeepSlate,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE1E8E6),
    onPrimaryContainer = DeepSlate,
    secondary = AccentTeal,
    onSecondary = DeepSlate,
    secondaryContainer = CenterTintLight,
    onSecondaryContainer = DeepSlate,
    tertiary = LevelTeal,
    onTertiary = Color.White,
    background = LightBg,
    onBackground = DeepSlate,
    surface = LightPanel,
    onSurface = DeepSlate,
    surfaceVariant = LightBg,
    onSurfaceVariant = LightMute,
    outline = LightLine,
    outlineVariant = Color(0xFFE3E9E7),
    error = StatusBadRed,
    onError = Color.White,
  )

private val FieldHighContrastColors =
  lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8ECEB),
    onPrimaryContainer = Color.Black,
    secondary = AccentTeal,
    onSecondary = Color.Black,
    secondaryContainer = CenterTintLight,
    onSecondaryContainer = Color.Black,
    tertiary = LevelTeal,
    onTertiary = Color.White,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF3F5F4),
    onSurfaceVariant = Color(0xFF333333),
    outline = Color(0xFF8C9693),
    outlineVariant = Color(0xFFB0B8B6),
    error = StatusBadRed,
    onError = Color.White,
  )

private val DarkColors =
  darkColorScheme(
    primary = AccentTeal,
    onPrimary = DeepSlate,
    primaryContainer = Color(0xFF233842),
    onPrimaryContainer = DarkText,
    secondary = AccentTeal,
    onSecondary = DeepSlate,
    secondaryContainer = CenterTintDark,
    onSecondaryContainer = AccentTeal,
    tertiary = LevelTeal,
    onTertiary = Color.White,
    background = DeepSlateDark,
    onBackground = DarkText,
    surface = DarkPanel,
    onSurface = DarkText,
    surfaceVariant = DeepSlateDark,
    onSurfaceVariant = DarkMute,
    outline = DarkLine,
    outlineVariant = Color(0xFF21323A),
    error = Color(0xFFFF6B6B),
    onError = DeepSlate,
  )

val PilingShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp),
  )

@Composable
fun PilingNotesTheme(
  themeMode: String = "system",
  fieldMode: Boolean = false,
  language: String = "ar",
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val isDark =
    when {
      fieldMode -> false
      themeMode == "dark" -> true
      themeMode == "light" -> false
      else -> systemDark
    }

  val colorScheme =
    when {
      fieldMode -> FieldHighContrastColors
      isDark -> DarkColors
      else -> LightColors
    }

  val extended =
    when {
      fieldMode ->
        PilingExtendedColors(
          isFieldMode = true,
          isDark = false,
          lineBorder = Color(0xFF9EA7A5),
          centerColumnBg = Color(0xFFDFF3F0),
          dotEmptyBorder = Color(0xFF7D8684),
          mutedText = Color(0xFF3A4448),
          panelBg = Color.White,
          boardBg = Color.White,
          accentBadgeBg = AccentTeal,
        )
      isDark ->
        PilingExtendedColors(
          isFieldMode = false,
          isDark = true,
          lineBorder = DarkLine,
          centerColumnBg = CenterTintDark,
          dotEmptyBorder = DarkLine,
          mutedText = DarkMute,
          panelBg = DarkPanel,
          boardBg = DeepSlateDark,
          accentBadgeBg = AccentTeal,
        )
      else ->
        PilingExtendedColors(
          isFieldMode = false,
          isDark = false,
          lineBorder = LightLine,
          centerColumnBg = CenterTintLight,
          dotEmptyBorder = LightLine,
          mutedText = LightMute,
          panelBg = LightPanel,
          boardBg = LightBg,
          accentBadgeBg = AccentTeal,
        )
    }

  CompositionLocalProvider(
    LocalPilingColors provides extended,
    LocalLayoutDirection provides
      if (AppLanguage.from(language) == AppLanguage.EN) LayoutDirection.Ltr
      else LayoutDirection.Rtl,
    LocalAppStrings provides stringsFor(language),
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = PilingTypography,
      shapes = PilingShapes,
      content = content,
    )
  }
}
