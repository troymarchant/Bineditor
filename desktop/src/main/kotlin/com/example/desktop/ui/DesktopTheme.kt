package com.example.desktop.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object DesktopColors {
  val CyberCyan = Color(0xFF00E5FF)
  val CyberTeal = Color(0xFF00F5D4)
  val NeonEmerald = Color(0xFF10B981)
  val NeonAmber = Color(0xFFF59E0B)
  val NeonPurple = Color(0xFFA855F7)
  val NeonRose = Color(0xFFF43F5E)

  val DarkBg = Color(0xFF0A0F1D)
  val DarkSurface = Color(0xFF111827)
  val DarkSurfaceCard = Color(0xFF1A2234)
  val DarkBorder = Color(0xFF2E3D5B)

  val LightBg = Color(0xFFF3F4F6)
  val LightSurface = Color(0xFFFFFFFF)
  val LightSurfaceVariant = Color(0xFFE5E7EB)
}

private val DesktopDarkColors = darkColorScheme(
  primary = DesktopColors.CyberCyan,
  onPrimary = Color.Black,
  secondary = DesktopColors.NeonEmerald,
  onSecondary = Color.Black,
  tertiary = DesktopColors.NeonAmber,
  background = DesktopColors.DarkBg,
  onBackground = Color(0xFFE2E8F0),
  surface = DesktopColors.DarkSurface,
  onSurface = Color(0xFFE2E8F0),
  surfaceVariant = DesktopColors.DarkSurfaceCard,
  onSurfaceVariant = Color(0xFF94A3B8),
  outline = DesktopColors.DarkBorder,
  error = DesktopColors.NeonRose,
)

private val DesktopLightColors = lightColorScheme(
  primary = Color(0xFF0284C7),
  onPrimary = Color.White,
  secondary = Color(0xFF059669),
  tertiary = Color(0xFFD97706),
  background = DesktopColors.LightBg,
  onBackground = Color(0xFF0F172A),
  surface = DesktopColors.LightSurface,
  onSurface = Color(0xFF0F172A),
  surfaceVariant = DesktopColors.LightSurfaceVariant,
  onSurfaceVariant = Color(0xFF475569),
  outline = Color(0xFFCBD5E1),
  error = Color(0xFFE11D48),
)

@Composable
fun DesktopWorkstationTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = if (darkTheme) DesktopDarkColors else DesktopLightColors,
    content = content
  )
}
