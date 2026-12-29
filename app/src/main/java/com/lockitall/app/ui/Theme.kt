package com.lockitall.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lockitall.app.R

// LockItAll palette, built on the Duolingo app look: bright candy colours on
// white paper, chunky buttons with a darker bottom lip, soft 16dp cards with
// a 2dp light-grey border, and one friendly mascot (Loki the Lock).
// Each colour keeps its old meaning: green = go / win, red = lose or risk,
// blue = info / links, orange = streaks, yellow = rewards.
val Ink = Color(0xFFFFFFFF)          // page canvas
val Panel = Color(0xFFFFFFFF)        // card fill
val PanelRaised = Color(0xFFF7F7F7)  // tinted inner surface (Polar)
val LineColor = Color(0xFFE5E5E5)    // Swan border
val LineStrong = Color(0xFFD4D4D4)   // slightly stronger border
val Amber = Color(0xFF58CC02)        // Feather Green: primary actions, wins
val OnAmber = Color(0xFFFFFFFF)
val AmberLip = Color(0xFF58A700)     // darker lip under green buttons
val AmberWash = Color(0xFFD7FFB8)    // light green fill
val WinGreen = Color(0xFF58A700)     // positive text on white
val Vermilion = Color(0xFFFF4B4B)    // Cardinal Red: lose or risk
val VermilionLip = Color(0xFFE03D3D)
val VermilionWash = Color(0xFFFFDFE0)
val Blue = Color(0xFF1CB0F6)         // Macaw Blue: info, links, active tab
val BlueLip = Color(0xFF1899D6)
val BlueWash = Color(0xFFDDF4FF)
val Gold = Color(0xFFFFC800)         // Bee Yellow: rewards
val Flame = Color(0xFFFF9600)        // Fox Orange: streaks
val Paper = Color(0xFF4B4B4B)        // Eel: main text
val Muted = Color(0xFF777777)        // Wolf: secondary text
val Faint = Color(0xFFAFAFAF)        // Hare: faint text

/** Condensed bold face for headings, buttons, labels and numbers. */
val Display = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold)
)

private val DayColors = lightColorScheme(
    primary = Amber,
    onPrimary = OnAmber,
    primaryContainer = AmberWash,
    onPrimaryContainer = Color(0xFF2B5B00),
    secondary = Blue,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = BlueWash,
    onSecondaryContainer = Color(0xFF0B4A6B),
    tertiary = Flame,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = PanelRaised,
    onTertiaryContainer = Paper,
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
    onError = Color(0xFFFFFFFF)
)

private val GameTypography = Typography(
    displayLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 46.sp, lineHeight = 44.sp, letterSpacing = 0.5.sp),
    displayMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 38.sp, lineHeight = 36.sp, letterSpacing = 0.5.sp),
    displaySmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 32.sp, letterSpacing = 0.5.sp),
    headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 30.sp, letterSpacing = 0.5.sp),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 26.sp, letterSpacing = 0.5.sp),
    headlineSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp),
    titleLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 24.sp, letterSpacing = 0.7.sp),
    titleMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 22.sp, letterSpacing = 0.6.sp),
    titleSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 18.sp, letterSpacing = 0.6.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 20.sp, letterSpacing = 0.8.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp)
)

@Composable
fun LockItAllTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DayColors, typography = GameTypography, content = content)
}
