package com.nafis.calories.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Primary = Color(0xFF16A34A)
val PrimaryVariant = Color(0xFF15803D)
val PrimaryAccent = Color(0xFFF59E0B)
val PrimarySoft = Color(0xFFDCFCE7)

val LightBackground = Color(0xFFF8FAF7)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF1F5F2)
val LightTextPrimary = Color(0xFF142318)
val LightTextSecondary = Color(0xFF475569)

val DarkBackground = Color(0xFF0D1611)
val DarkSurface = Color(0xFF131F17)
val DarkSurfaceVariant = Color(0xFF1C2E23)
val DarkTextPrimary = Color(0xFFF0FDF4)
val DarkTextSecondary = Color(0xFF94A3B8)

val CarbColor = Color(0xFFEAB308)
val CarbBgColor: Color @Composable get() = if (isSystemInDarkTheme()) Color(0xFF2B220B) else Color(0xFFFEF9C3)

val ProteinColor = Color(0xFFF43F5E)
val ProteinBgColor: Color @Composable get() = if (isSystemInDarkTheme()) Color(0xFF2E1318) else Color(0xFFFFF1F2)

val FatColor = Color(0xFFFB923C)
val FatBgColor: Color @Composable get() = if (isSystemInDarkTheme()) Color(0xFF2C180C) else Color(0xFFFFF7ED)

val WaterColor = Color(0xFF0284C7)
val WaterBgColor: Color @Composable get() = if (isSystemInDarkTheme()) Color(0xFF0C2A3A) else Color(0xFFE0F2FE)

val DangerColor = Color(0xFFE11D48)
val DangerBgColor: Color @Composable get() = if (isSystemInDarkTheme()) Color(0xFF32141A) else Color(0xFFFFF1F2)

val PrimaryDark = Color(0xFF4ADE80)

val HeroCardBackground = Color(0xFF14281D)
val HeroCardText = Color(0xFFF0FDF4)
val HeroCardAccent = Color(0xFFFBBF24)
val HeroCardMuted = Color(0xFF86EFAC)

object CameraColors {
    val Background = Color(0xFF050A07)
    val Scrim = Color(0xFF050A07)
    val Glass = Color.White.copy(alpha = 0.14f)
    val GlassBorder = Color.White.copy(alpha = 0.18f)
    val Panel = Color(0xFF101A14).copy(alpha = 0.94f)
    val Content = Color.White
    val ContentMuted = Color.White.copy(alpha = 0.72f)
    val Accent = PrimaryDark
    val OnAccent = DarkBackground
    val Warning = HeroCardAccent
    val Frame = Color.White.copy(alpha = 0.85f)
}