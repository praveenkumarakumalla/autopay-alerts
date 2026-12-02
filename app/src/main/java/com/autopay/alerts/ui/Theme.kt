package com.autopay.alerts.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.autopay.alerts.R

/** Apple (iOS) system colour palette — light appearance. */
object AppColors {
    val Blue = Color(0xFFD6336C)        // accent: berry rose (fits the baby-pink theme)
    val Indigo = Color(0xFF5856D6)
    val Purple = Color(0xFFAF52DE)
    val Teal = Color(0xFF30B0C7)
    val Brand = Blue
    val BrandDark = Color(0xFFB0244F)
    val Pink = Color(0xFFFF2D55)
    val Credit = Color(0xFF34C759)
    val CreditBg = Color(0xFFE8F8EC)
    val Debit = Color(0xFFFF3B30)
    val DebitBg = Color(0xFFFFEBEA)
    val Warn = Color(0xFFFF9500)
    val WarnBg = Color(0xFFFFF4E5)
    val Bg = Color(0xFFFCE9F0)          // baby pink background
    val Card = Color.White               // secondarySystemGroupedBackground
    val TextMain = Color(0xFF2A1520)     // deep plum-black
    val TextSub = Color(0xFF7A5E68)      // warm grey-mauve
    val Tertiary = Color(0xFFAEAEB2)
    val Line = Color(0xFFF3DCE5)         // separator
    val Fill = Color(0xFFF8DDE7)         // soft pink fill
    val Glow = Color(0xFFE07A9B)
    /** Pink-tinted shadow that makes cards & tabs look raised */
    val Shadow = Color(0xFFD9708F)

    // Apple Card / Wallet style gradients for hero cards
    val headerBrush = Brush.linearGradient(listOf(Color(0xFFFF7EB3), Color(0xFFD6336C), Color(0xFF8E44AD)))
    val bgBrush = Brush.verticalGradient(listOf(Color(0xFFFDEFF4), Color(0xFFFCE6EE), Color(0xFFF9E0EA)))
    val navBrush = Brush.linearGradient(listOf(Blue, Blue))
    val creditBrush = Brush.linearGradient(listOf(Color(0xFF30D158), Color(0xFF28A745)))
    val debitBrush = Brush.linearGradient(listOf(Color(0xFFFF453A), Color(0xFFE0245E)))
    val upcomingBrush = Brush.linearGradient(listOf(Color(0xFFFF9F0A), Color(0xFFFF6B00)))
}

/** Inter — open-source font closest to Apple's SF Pro (SIL Open Font License). */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold),
    Font(R.font.inter_extrabold, FontWeight.Black),
)

private val scheme = lightColorScheme(
    primary = AppColors.Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0EA),
    onPrimaryContainer = AppColors.BrandDark,
    secondary = AppColors.Indigo,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE0EA),
    onSecondaryContainer = AppColors.BrandDark,
    background = AppColors.Bg,
    onBackground = AppColors.TextMain,
    surface = Color.White,
    onSurface = AppColors.TextMain,
    surfaceVariant = AppColors.Fill,
    onSurfaceVariant = AppColors.TextSub,
    outline = AppColors.Line,
    error = AppColors.Debit,
)

// iOS Dynamic Type scale, slightly bolder
private fun s(size: Int, w: FontWeight, ls: Double = 0.0) =
    TextStyle(fontFamily = Inter, fontWeight = w, fontSize = size.sp, letterSpacing = ls.sp)

private val appTypography = Typography(
    displayLarge = s(34, FontWeight.ExtraBold, -0.4),
    displayMedium = s(28, FontWeight.ExtraBold, -0.3),
    displaySmall = s(22, FontWeight.Bold, -0.2),
    headlineLarge = s(28, FontWeight.ExtraBold, -0.3),
    headlineMedium = s(22, FontWeight.Bold, -0.2),
    headlineSmall = s(20, FontWeight.Bold, -0.2),
    titleLarge = s(20, FontWeight.Bold, -0.2),
    titleMedium = s(17, FontWeight.Bold, -0.2),
    titleSmall = s(15, FontWeight.Bold),
    bodyLarge = s(15, FontWeight.SemiBold, -0.2),
    bodyMedium = s(14, FontWeight.SemiBold, -0.1),
    bodySmall = s(12, FontWeight.SemiBold),
    labelLarge = s(16, FontWeight.Bold, -0.2),
    labelMedium = s(13, FontWeight.Bold),
    labelSmall = s(11, FontWeight.Bold),
)

/** Follows the phone's own font size setting (capped so layouts never break). */
@Composable
fun AutoPayTheme(content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(1.4f))) {
        MaterialTheme(colorScheme = scheme, typography = appTypography, content = content)
    }
}
