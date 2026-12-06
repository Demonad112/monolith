package com.edge.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object EdgeColors {
    val OledBlack = Color(0xFF000000)
    val SurfaceCard = Color(0xFF0B0D11)
    val SurfaceElevated = Color(0xFF11151C)
    val Hairline = Color(0xFF1C212B)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val OptimalEmerald = Color(0xFF10B981)
    val ModerateAmber = Color(0xFFF59E0B)
    val AlertCrimson = Color(0xFFEF4444)
    val StrainCyan = Color(0xFF38BDF8)
    val SleepIndigo = Color(0xFF818CF8)
    val BaselineBand = Color(0x2494A3B8)
}

private val EdgeDarkColorScheme = darkColorScheme(
    primary = EdgeColors.OptimalEmerald,
    secondary = EdgeColors.StrainCyan,
    tertiary = EdgeColors.SleepIndigo,
    background = EdgeColors.OledBlack,
    surface = EdgeColors.SurfaceCard,
    surfaceVariant = EdgeColors.SurfaceElevated,
    outline = EdgeColors.Hairline,
    onBackground = EdgeColors.TextPrimary,
    onSurface = EdgeColors.TextPrimary,
    onSurfaceVariant = EdgeColors.TextSecondary,
)

val EdgeTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.8.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
)

@Composable
fun EdgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EdgeDarkColorScheme,
        typography = EdgeTypography,
        content = content,
    )
}
