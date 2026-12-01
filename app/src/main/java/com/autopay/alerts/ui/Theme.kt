package com.autopay.alerts.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object AppColors {
    val Brand = Color(0xFF5B3DF5)
    val BrandDark = Color(0xFF4527D9)
    val Pink = Color(0xFFE8458B)
    val Credit = Color(0xFF16A34A)
    val CreditBg = Color(0xFFE7F8EE)
    val Debit = Color(0xFFE11D48)
    val DebitBg = Color(0xFFFDE8EE)
    val Warn = Color(0xFFF59E0B)
    val WarnBg = Color(0xFFFFF4DB)
    val Bg = Color(0xFFF4F5FA)
    val Card = Color.White
    val TextMain = Color(0xFF1A1B2E)
    val TextSub = Color(0xFF6B6F86)
    val Line = Color(0xFFE9EAF2)

    val headerBrush = Brush.linearGradient(listOf(Color(0xFF4527D9), Color(0xFF7B3DF5), Color(0xFFE8458B)))
    val creditBrush = Brush.linearGradient(listOf(Color(0xFF0EA372), Color(0xFF34D399)))
    val debitBrush = Brush.linearGradient(listOf(Color(0xFFE11D48), Color(0xFFFB7185)))
    val upcomingBrush = Brush.linearGradient(listOf(Color(0xFFFF8A00), Color(0xFFFFC531)))
}

private val scheme = lightColorScheme(
    primary = AppColors.Brand,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E4FF),
    onPrimaryContainer = AppColors.BrandDark,
    secondary = Color(0xFF00BFA6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9E4FF),
    onSecondaryContainer = AppColors.BrandDark,
    background = AppColors.Bg,
    onBackground = AppColors.TextMain,
    surface = Color.White,
    onSurface = AppColors.TextMain,
    surfaceVariant = Color(0xFFF0F1F7),
    onSurfaceVariant = AppColors.TextSub,
    error = AppColors.Debit,
)

private fun Typography.bolder(): Typography {
    fun TextStyle.b(w: FontWeight) = copy(fontWeight = w)
    return copy(
        displayLarge = displayLarge.b(FontWeight.Bold), displayMedium = displayMedium.b(FontWeight.Bold), displaySmall = displaySmall.b(FontWeight.Bold),
        headlineLarge = headlineLarge.b(FontWeight.Bold), headlineMedium = headlineMedium.b(FontWeight.Bold), headlineSmall = headlineSmall.b(FontWeight.Bold),
        titleLarge = titleLarge.b(FontWeight.Bold), titleMedium = titleMedium.b(FontWeight.Bold), titleSmall = titleSmall.b(FontWeight.Bold),
        bodyLarge = bodyLarge.b(FontWeight.Medium), bodyMedium = bodyMedium.b(FontWeight.Medium), bodySmall = bodySmall.b(FontWeight.Medium),
        labelLarge = labelLarge.b(FontWeight.SemiBold), labelMedium = labelMedium.b(FontWeight.SemiBold), labelSmall = labelSmall.b(FontWeight.SemiBold),
    )
}

private val appTypography = Typography().bolder()

@Composable
fun AutoPayTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = appTypography, content = content)
}
