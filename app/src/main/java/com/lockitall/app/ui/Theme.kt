package com.lockitall.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lockitall.app.R

// LockItAll palette: warm ink, one signal amber, and colour only where it
// carries meaning (green = win, vermilion = lose or risk). The website uses
// the same values, so the app and the site read as one product.
val Ink = Color(0xFF0E0F0B)
val Panel = Color(0xFF15160F)
val PanelRaised = Color(0xFF1D1E15)
val LineColor = Color(0xFF2B2D21)
val LineStrong = Color(0xFF3E4131)
val Amber = Color(0xFFFFB31A)
val OnAmber = Color(0xFF1B1200)
val WinGreen = Color(0xFF8FE05A)
val Vermilion = Color(0xFFFF6A45)
val Paper = Color(0xFFF3EFE1)
val Muted = Color(0xFFA9A796)
val Faint = Color(0xFF83816F)

/** Condensed scoreboard face for headings, buttons, labels and numbers. */
val Display = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold)
)

private val ArcadeColors = darkColorScheme(
    primary = Amber,
    onPrimary = OnAmber,
    primaryContainer = Color(0xFF3A2A00),
    onPrimaryContainer = Amber,
    secondary = WinGreen,
    onSecondary = Ink,
    secondaryContainer = PanelRaised,
    onSecondaryContainer = WinGreen,
    tertiary = Vermilion,
    onTertiary = Ink,
    tertiaryContainer = PanelRaised,
    onTertiaryContainer = Vermilion,
    background = Ink,
    onBackground = Paper,
    surface = Panel,
    onSurface = Paper,
    surfaceVariant = PanelRaised,
    onSurfaceVariant = Muted,
    surfaceContainer = Panel,
    surfaceContainerHigh = PanelRaised,
    surfaceContainerHighest = PanelRaised,
    outline = LineStrong,
    outlineVariant = LineColor,
    error = Vermilion,
    onError = Ink
)

private val ArcadeTypography = Typography(
    displayLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 46.sp, lineHeight = 44.sp, letterSpacing = 0.5.sp),
    displayMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 38.sp, lineHeight = 36.sp, letterSpacing = 0.5.sp),
    displaySmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 32.sp, letterSpacing = 0.5.sp),
    headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 30.sp, letterSpacing = 0.5.sp),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 26.sp, letterSpacing = 0.5.sp),
    headlineSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp),
    titleLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 24.sp, letterSpacing = 0.8.sp),
    titleMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 22.sp, letterSpacing = 0.6.sp),
    titleSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 18.sp, letterSpacing = 0.6.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp, letterSpacing = 0.8.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp)
)

@Composable
fun LockItAllTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ArcadeColors, typography = ArcadeTypography, content = content)
}
