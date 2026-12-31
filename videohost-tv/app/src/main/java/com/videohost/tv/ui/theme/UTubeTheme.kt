package com.videohost.tv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object UTubeColors {
    val BrandRed = Color(0xFFE03131)
    val ErrorRed = Color(0xFFEF4444)
    val Background = Color(0xFF0F0F10)
    val Surface = Color(0xFF181818)
    val SurfaceVariant = Color(0xFF1F1F23)
    val CardFocused = Color(0xFF2F2F35)
    val Border = Color(0xFF313131)
    val Scrim = Color(0xCC000000)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xB3FFFFFF)
    val TextMuted = Color(0x80FFFFFF)
    val Success = Color(0xFF10B981)
    val Favorite = Color(0xFFF59E0B)
}

val UTubeTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        color = UTubeColors.TextPrimary,
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        color = UTubeColors.TextPrimary,
    ),
    titleLarge = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        color = UTubeColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
        color = UTubeColors.TextPrimary,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = UTubeColors.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = UTubeColors.TextPrimary,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
        color = UTubeColors.TextPrimary,
    ),
    labelMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
        color = UTubeColors.TextPrimary,
    ),
    labelSmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = UTubeColors.TextSecondary,
    ),
)

private val UTubeDarkColorScheme = darkColorScheme(
    primary = UTubeColors.BrandRed,
    onPrimary = Color.White,
    primaryContainer = UTubeColors.BrandRed,
    onPrimaryContainer = Color.White,
    secondary = UTubeColors.Favorite,
    onSecondary = Color.Black,
    background = UTubeColors.Background,
    onBackground = UTubeColors.TextPrimary,
    surface = UTubeColors.Surface,
    onSurface = UTubeColors.TextPrimary,
    surfaceVariant = UTubeColors.SurfaceVariant,
    onSurfaceVariant = UTubeColors.TextSecondary,
    outline = UTubeColors.Border,
    error = UTubeColors.ErrorRed,
    onError = Color.White,
)

@Composable
fun UTubeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = UTubeDarkColorScheme,
        typography = UTubeTypography,
        content = content,
    )
}
