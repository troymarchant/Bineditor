package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
  primary = CyberCyan,
  onPrimary = Color(0xFF00363D),
  primaryContainer = Color(0xFF004F58),
  onPrimaryContainer = Color(0xFF97F0FF),
  secondary = NeonEmerald,
  onSecondary = Color(0xFF003822),
  secondaryContainer = Color(0xFF005234),
  onSecondaryContainer = Color(0xFF75F8B8),
  tertiary = NeonAmber,
  onTertiary = Color(0xFF452B00),
  tertiaryContainer = Color(0xFF633F00),
  onTertiaryContainer = Color(0xFFFFDDB3),
  background = DarkBg,
  onBackground = Color(0xFFE2E8F0),
  surface = DarkSurface,
  onSurface = Color(0xFFE2E8F0),
  surfaceVariant = DarkSurfaceCard,
  onSurfaceVariant = Color(0xFF94A3B8),
  outline = DarkBorder,
)

private val LightColorScheme = lightColorScheme(
  primary = Color(0xFF0284C7),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFBAE6FD),
  onPrimaryContainer = Color(0xFF0369A1),
  secondary = Color(0xFF059669),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFA7F3D0),
  onSecondaryContainer = Color(0xFF047857),
  tertiary = Color(0xFFD97706),
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFFDE68A),
  onTertiaryContainer = Color(0xFFB45309),
  background = LightBg,
  onBackground = LightTextPrimary,
  surface = LightSurface,
  onSurface = LightTextPrimary,
  surfaceVariant = Color(0xFFE2E8F0),
  onSurfaceVariant = LightTextSecondary,
  outline = Color(0xFFCBD5E1),
  error = Color(0xFFE11D48),
)

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false, // Keep intentional cyber palette by default
  content: @Composable () -> Unit,
) {
  val colorScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> DarkColorScheme
    else -> LightColorScheme
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    content = content,
  )
}
