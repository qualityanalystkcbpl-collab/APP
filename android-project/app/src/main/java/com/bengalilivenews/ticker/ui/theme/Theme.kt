package com.bengalilivenews.ticker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val BroadcastDarkBg = Color(0xFF090B10)
val BroadcastSurface = Color(0xFF121620)
val BroadcastSurfaceAlt = Color(0xFF191F2E)
val BroadcastBorder = Color(0xFF262E42)
val BroadcastRed = Color(0xFFDC2626)
val BroadcastYellow = Color(0xFFFACC15)
val BroadcastGreen = Color(0xFF16A34A)
val BroadcastTextPrimary = Color(0xFFF1F5F9)
val BroadcastTextMuted = Color(0xFF94A3B8)

private val DarkColorScheme = darkColorScheme(
    primary = BroadcastRed,
    onPrimary = Color.White,
    secondary = BroadcastYellow,
    onSecondary = Color(0xFF090B10),
    background = BroadcastDarkBg,
    onBackground = BroadcastTextPrimary,
    surface = BroadcastSurface,
    onSurface = BroadcastTextPrimary,
    surfaceVariant = BroadcastSurfaceAlt,
    onSurfaceVariant = BroadcastTextMuted,
    outline = BroadcastBorder
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun BengaliLiveNewsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = AppTypography,
        content = content
    )
}
