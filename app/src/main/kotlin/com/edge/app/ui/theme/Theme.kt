package com.edge.app.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object MonolithColors {
    val ObsidianVoid = Color(0xFF000000)
    val OxidizedPlate = Color(0xFF07080A)
    val CharcoalElevated = Color(0xFF111318)
    val TarnishedHairline = Color(0xFF27272A)

    val BoneReadout = Color(0xFFE5E7EB)
    val AshSilver = Color(0xFF9CA3AF)
    val MutedPewter = Color(0xFF525866)

    val OxbloodCore = Color(0xFF7F1D1D)
    val ArterialCrimson = Color(0xFFDC2626)

    // Derived translucent instrument layers strictly from token base
    val BaselineBand = MutedPewter.copy(alpha = 0.16f)
    val BaselineMeanLine = MutedPewter.copy(alpha = 0.40f)
    val OscilloscopeGrid = TarnishedHairline.copy(alpha = 0.55f)
}

object MonolithShapes {
    val Panel = CutCornerShape(6.dp)
    val Chip = CutCornerShape(4.dp)
    val Bar = CutCornerShape(2.dp)
    val Sheet = CutCornerShape(topStart = 8.dp, topEnd = 8.dp)

    val Material = Shapes(
        extraSmall = Bar,
        small = Chip,
        medium = Panel,
        large = Panel,
        extraLarge = CutCornerShape(8.dp),
    )
}

private val MonolithDarkColorScheme = darkColorScheme(
    primary = MonolithColors.ArterialCrimson,
    onPrimary = MonolithColors.BoneReadout,
    primaryContainer = MonolithColors.OxbloodCore,
    onPrimaryContainer = MonolithColors.BoneReadout,
    secondary = MonolithColors.AshSilver,
    onSecondary = MonolithColors.ObsidianVoid,
    secondaryContainer = MonolithColors.CharcoalElevated,
    onSecondaryContainer = MonolithColors.BoneReadout,
    tertiary = MonolithColors.OxbloodCore,
    onTertiary = MonolithColors.BoneReadout,
    background = MonolithColors.ObsidianVoid,
    onBackground = MonolithColors.BoneReadout,
    surface = MonolithColors.OxidizedPlate,
    onSurface = MonolithColors.BoneReadout,
    surfaceVariant = MonolithColors.CharcoalElevated,
    onSurfaceVariant = MonolithColors.AshSilver,
    outline = MonolithColors.TarnishedHairline,
    outlineVariant = MonolithColors.MutedPewter,
    error = MonolithColors.ArterialCrimson,
    onError = MonolithColors.BoneReadout,
)

// Condensed technical sans-serif for hero numerals; swap in a bundled condensed FontFamily if added to res/font.
private val HeroNumericFamily = FontFamily.SansSerif
private val TelemetryMonoFamily = FontFamily.Monospace

val MonolithTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = HeroNumericFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 46.sp,
        lineHeight = 50.sp,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = TelemetryMonoFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle(
        fontFamily = TelemetryMonoFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum",
    ),
    titleSmall = TextStyle(
        fontFamily = TelemetryMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.6.sp,
        fontFeatureSettings = "tnum",
    ),
    labelMedium = TextStyle(
        fontFamily = TelemetryMonoFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.0.sp,
        fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle(
        fontFamily = TelemetryMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.1.sp,
        fontFeatureSettings = "tnum",
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    ),
    bodySmall = TextStyle(
        fontFamily = TelemetryMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    ),
)

@Composable
fun MonolithTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MonolithDarkColorScheme,
        typography = MonolithTypography,
        shapes = MonolithShapes.Material,
        content = content,
    )
}
