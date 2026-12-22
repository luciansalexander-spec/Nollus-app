package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
  SYSTEM("Sistem"),
  DARK("Gelap"),
  LIGHT("Terang"),
  AMOLED("AMOLED"),
}

@Immutable
data class PerisaiExtraColors(
  val bg: Color,
  val surface2: Color,
  val textMuted: Color,
  val tor: Color,
  val onTor: Color,
  val warning: Color,
  val danger: Color,
  val success: Color,
)

val LocalPerisaiColors = staticCompositionLocalOf {
  PerisaiExtraColors(
    bg = DarkBg,
    surface2 = DarkSurface2,
    textMuted = DarkTextMuted,
    tor = DarkTor,
    onTor = DarkOnTor,
    warning = DarkWarning,
    danger = DarkDanger,
    success = DarkAccent,
  )
}

private val DarkColorScheme = darkColorScheme(
  primary = DarkAccent,
  onPrimary = DarkOnAccent,
  secondary = DarkTor,
  onSecondary = DarkOnTor,
  tertiary = DarkWarning,
  background = DarkBg,
  onBackground = DarkText,
  surface = DarkSurface,
  onSurface = DarkText,
  surfaceVariant = DarkSurface2,
  onSurfaceVariant = DarkTextMuted,
  outline = DarkOutline,
  outlineVariant = DarkOutline,
  error = DarkDanger,
  onError = DarkOnAccent,
)

private val AmoledColorScheme = DarkColorScheme.copy(
  background = AmoledBg,
  surface = AmoledSurface,
  surfaceVariant = AmoledSurface2,
  outline = AmoledOutline,
  outlineVariant = AmoledOutline,
)

private val LightColorScheme = lightColorScheme(
  primary = LightAccent,
  onPrimary = LightOnAccent,
  secondary = LightTor,
  onSecondary = LightOnTor,
  tertiary = LightWarning,
  background = LightBg,
  onBackground = LightText,
  surface = LightSurface,
  onSurface = LightText,
  surfaceVariant = LightSurface2,
  onSurfaceVariant = LightTextMuted,
  outline = LightOutline,
  outlineVariant = LightOutline,
  error = LightDanger,
  onError = Color.White,
)

// Design Doc Section 10.4 radii: chip 8, input 12, card 16, sheet 24
val PerisaiShapes = Shapes(
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(16.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun PerisaiTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  dynamicColor: Boolean = false,
  torMode: Boolean = false,
  content: @Composable () -> Unit,
) {
  val isSystemDark = isSystemInDarkTheme()
  val useDark = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemDark
    ThemeMode.DARK, ThemeMode.AMOLED -> true
    ThemeMode.LIGHT -> false
  }

  val baseScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val ctx = LocalContext.current
      if (useDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    }
    themeMode == ThemeMode.AMOLED -> AmoledColorScheme
    useDark -> DarkColorScheme
    else -> LightColorScheme
  }

  val finalScheme = if (torMode) {
    val torPrimary = if (useDark) DarkTor else LightTor
    val torOnPrimary = if (useDark) DarkOnTor else LightOnTor
    baseScheme.copy(primary = torPrimary, onPrimary = torOnPrimary)
  } else {
    baseScheme
  }

  val extra = if (useDark) {
    PerisaiExtraColors(
      bg = if (themeMode == ThemeMode.AMOLED) AmoledBg else DarkBg,
      surface2 = if (themeMode == ThemeMode.AMOLED) AmoledSurface2 else DarkSurface2,
      textMuted = DarkTextMuted,
      tor = DarkTor,
      onTor = DarkOnTor,
      warning = DarkWarning,
      danger = DarkDanger,
      success = DarkAccent,
    )
  } else {
    PerisaiExtraColors(
      bg = LightBg,
      surface2 = LightSurface2,
      textMuted = LightTextMuted,
      tor = LightTor,
      onTor = LightOnTor,
      warning = LightWarning,
      danger = LightDanger,
      success = LightAccent,
    )
  }

  CompositionLocalProvider(LocalPerisaiColors provides extra) {
    MaterialTheme(
      colorScheme = finalScheme,
      typography = PerisaiTypography,
      shapes = PerisaiShapes,
      content = content,
    )
  }
}

object PerisaiTokens {
  val colors: PerisaiExtraColors
    @Composable get() = LocalPerisaiColors.current
}
