package com.aaron.foodlog.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaron.foodlog.R

/** Neon-on-black palette. */
object Neon {
    val Bg = Color(0xFF05060B)
    val Panel = Color(0xFF0A0D18)
    val PanelHi = Color(0xFF111628)
    val Line = Color(0xFF1B2540)

    val Cyan = Color(0xFF00F0FF)
    val Magenta = Color(0xFFFF2BD6)
    val Yellow = Color(0xFFFCEE0A)
    val Green = Color(0xFF39FF88)
    val Orange = Color(0xFFFF7A1A)
    val Red = Color(0xFFFF3B5C)
    val Violet = Color(0xFF9D5CFF)

    val Text = Color(0xFFD8F7FF)
    val TextDim = Color(0xFF7FA3B5)
}

val Orbitron = FontFamily(
    Font(R.font.orbitron_medium, FontWeight.Medium),
    Font(R.font.orbitron_bold, FontWeight.Bold),
    Font(R.font.orbitron_black, FontWeight.Black),
)

val TechMono = FontFamily(Font(R.font.share_tech_mono, FontWeight.Normal))

private val CyberColors = darkColorScheme(
    primary = Neon.Cyan,
    onPrimary = Color(0xFF001316),
    primaryContainer = Color(0xFF00363D),
    onPrimaryContainer = Neon.Cyan,
    secondary = Neon.Magenta,
    onSecondary = Color(0xFF1C0017),
    secondaryContainer = Color(0xFF003A42),
    onSecondaryContainer = Neon.Cyan,
    tertiary = Neon.Yellow,
    onTertiary = Color(0xFF1A1800),
    tertiaryContainer = Color(0xFF3A3600),
    onTertiaryContainer = Neon.Yellow,
    error = Neon.Red,
    onError = Color(0xFF1A0006),
    background = Neon.Bg,
    onBackground = Neon.Text,
    surface = Neon.Panel,
    onSurface = Neon.Text,
    surfaceVariant = Neon.PanelHi,
    onSurfaceVariant = Neon.TextDim,
    surfaceTint = Neon.Cyan,
    outline = Color(0xFF1F6F7A),
    outlineVariant = Neon.Line,
    inverseSurface = Neon.Cyan,
    inverseOnSurface = Neon.Bg,
    inversePrimary = Color(0xFF006A75),
    scrim = Color(0xCC000000),
    surfaceBright = Neon.PanelHi,
    surfaceDim = Neon.Bg,
    surfaceContainerLowest = Neon.Bg,
    surfaceContainerLow = Neon.Panel,
    surfaceContainer = Neon.Panel,
    surfaceContainerHigh = Color(0xFF0E1222),
    surfaceContainerHighest = Neon.PanelHi,
)

private val base = Typography()

private val CyberType = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = Orbitron, fontWeight = FontWeight.Black),
    displayMedium = base.displayMedium.copy(fontFamily = Orbitron, fontWeight = FontWeight.Black),
    displaySmall = base.displaySmall.copy(fontFamily = Orbitron, fontWeight = FontWeight.Bold),
    headlineLarge = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
    headlineMedium = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    headlineSmall = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = 1.5.sp),
    titleMedium = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 1.5.sp),
    titleSmall = TextStyle(fontFamily = Orbitron, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.5.sp),
    bodyLarge = TextStyle(fontFamily = TechMono, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = TechMono, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = TechMono, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = TechMono, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 1.sp),
    labelMedium = TextStyle(fontFamily = TechMono, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 1.sp),
    labelSmall = TextStyle(fontFamily = TechMono, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 1.5.sp),
)

/** Chamfered corners everywhere instead of rounded ones. */
private val CyberShapes = Shapes(
    extraSmall = CutCornerShape(3.dp),
    small = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp),
    medium = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
    large = CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp),
    extraLarge = CutCornerShape(topEnd = 20.dp, bottomStart = 20.dp),
)

/** Always dark: the neon look depends on it. */
@Composable
fun FoodLogTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = CyberColors, typography = CyberType, shapes = CyberShapes, content = content)
}

@Composable
fun deficitColor(): Color = Neon.Green

@Composable
fun surplusColor(): Color = Neon.Orange
