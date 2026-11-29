package com.example.ui.theme

import android.content.res.Configuration
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.util.Locale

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
      accentBadgeBg = AccentIndigo,
    )
  }

private val LightColors =
  lightColorScheme(
    primary = AccentIndigo,
    onPrimary = Color.White,
    primaryContainer = LavenderTint,
    onPrimaryContainer = DeepSlate,
    secondary = AccentIndigoSoft,
    onSecondary = Color.White,
    secondaryContainer = CenterTintLight,
    onSecondaryContainer = DeepSlate,
    tertiary = MintGreen,
    onTertiary = DeepSlate,
    background = LightBg,
    onBackground = DeepSlate,
    surface = LightPanel,
    onSurface = DeepSlate,
    surfaceVariant = LavenderTint,
    onSurfaceVariant = LightMute,
    outline = LightLine,
    outlineVariant = Color(0xFFF1EEFB),
    error = StatusBadRed,
    onError = Color.White,
  )

private val FieldHighContrastColors =
  lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    primaryContainer = LavenderTint,
    onPrimaryContainer = Color.Black,
    secondary = AccentIndigoDark,
    onSecondary = Color.White,
    secondaryContainer = CenterTintLight,
    onSecondaryContainer = Color.Black,
    tertiary = LevelTeal,
    onTertiary = Color.White,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF5F3FC),
    onSurfaceVariant = Color(0xFF333333),
    outline = Color(0xFF8C9693),
    outlineVariant = Color(0xFFB0B8B6),
    error = StatusBadRed,
    onError = Color.White,
  )

private val DarkColors =
  darkColorScheme(
    primary = AccentIndigoSoft,
    onPrimary = DeepSlateDark,
    primaryContainer = Color(0xFF2A2456),
    onPrimaryContainer = DarkText,
    secondary = MintGreen,
    onSecondary = DeepSlateDark,
    secondaryContainer = CenterTintDark,
    onSecondaryContainer = Color(0xFFCFC6FF),
    tertiary = Color(0xFF7BDCCB),
    onTertiary = DeepSlateDark,
    background = DeepSlateDark,
    onBackground = DarkText,
    surface = DarkPanel,
    onSurface = DarkText,
    surfaceVariant = Color(0xFF14112B),
    onSurfaceVariant = DarkMute,
    outline = DarkLine,
    outlineVariant = Color(0xFF241F48),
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
          centerColumnBg = Color(0xFFEFEBFF),
          dotEmptyBorder = Color(0xFF7D8684),
          mutedText = Color(0xFF3A4448),
          panelBg = Color.White,
          boardBg = Color.White,
          accentBadgeBg = AccentIndigo,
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
          accentBadgeBg = AccentIndigo,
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
          accentBadgeBg = AccentIndigo,
        )
    }

  val appLanguage = AppLanguage.from(language)
  val locale = Locale.forLanguageTag(appLanguage.code)
  val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
  val baseContext = LocalContext.current
  val baseConfiguration = LocalConfiguration.current
  val localizedConfiguration =
    remember(locale, baseConfiguration) {
      Configuration(baseConfiguration).apply {
        setLocale(locale)
        setLayoutDirection(locale)
      }
    }
  val localizedContext =
    remember(baseContext, localizedConfiguration) {
      baseContext.createConfigurationContext(localizedConfiguration)
    }

  CompositionLocalProvider(
    LocalActivityResultRegistryOwner provides activityResultRegistryOwner,
    LocalContext provides localizedContext,
    LocalConfiguration provides localizedConfiguration,
    LocalPilingColors provides extended,
    LocalLayoutDirection provides
      if (appLanguage == AppLanguage.EN) LayoutDirection.Ltr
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
