package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class PaisaExtendedColors(
    val cardBackground: Color,
    val cardBorder: Color,
    val income: Color,
    val incomeSoft: Color,
    val expense: Color,
    val expenseSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val textSecondary: Color,
    val isDark: Boolean
)

val LocalPaisaColors = staticCompositionLocalOf {
    PaisaExtendedColors(
        cardBackground = PaisaColors.DarkCard,
        cardBorder = PaisaColors.DarkBorder,
        income = PaisaColors.IncomeGreen,
        incomeSoft = PaisaColors.IncomeGreenSoft,
        expense = PaisaColors.ExpenseRed,
        expenseSoft = PaisaColors.ExpenseRedSoft,
        warning = PaisaColors.WarningAmber,
        warningSoft = PaisaColors.WarningAmberSoft,
        textSecondary = PaisaColors.DarkTextSecondary,
        isDark = true
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = PaisaColors.PrimaryPurple,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2D1F5E),
    onPrimaryContainer = Color(0xFFE9DDFF),
    secondary = PaisaColors.PrimaryBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF172B4D),
    onSecondaryContainer = Color(0xFFD6E4FF),
    tertiary = PaisaColors.AccentCyan,
    onTertiary = Color.Black,
    background = PaisaColors.DarkBg,
    onBackground = PaisaColors.DarkTextPrimary,
    surface = PaisaColors.DarkSurface,
    onSurface = PaisaColors.DarkTextPrimary,
    surfaceVariant = PaisaColors.DarkCard,
    onSurfaceVariant = PaisaColors.DarkTextSecondary,
    outline = PaisaColors.DarkBorder,
    outlineVariant = Color(0xFF1D273B),
    error = PaisaColors.ExpenseRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = PaisaColors.PrimaryPurple,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = PaisaColors.PrimaryBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = PaisaColors.AccentCyan,
    onTertiary = Color.White,
    background = PaisaColors.LightBg,
    onBackground = PaisaColors.LightTextPrimary,
    surface = PaisaColors.LightSurface,
    onSurface = PaisaColors.LightTextPrimary,
    surfaceVariant = PaisaColors.LightCard,
    onSurfaceVariant = PaisaColors.LightTextSecondary,
    outline = PaisaColors.LightBorder,
    outlineVariant = Color(0xFFF1F5F9),
    error = PaisaColors.ExpenseRed,
    onError = Color.White
)

private val PaisaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun PaisaManagerTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        PaisaExtendedColors(
            cardBackground = PaisaColors.DarkCard,
            cardBorder = PaisaColors.DarkBorder,
            income = PaisaColors.IncomeGreen,
            incomeSoft = PaisaColors.IncomeGreenSoft,
            expense = PaisaColors.ExpenseRed,
            expenseSoft = PaisaColors.ExpenseRedSoft,
            warning = PaisaColors.WarningAmber,
            warningSoft = PaisaColors.WarningAmberSoft,
            textSecondary = PaisaColors.DarkTextSecondary,
            isDark = true
        )
    } else {
        PaisaExtendedColors(
            cardBackground = PaisaColors.LightCard,
            cardBorder = PaisaColors.LightBorder,
            income = PaisaColors.IncomeGreen,
            incomeSoft = PaisaColors.IncomeGreenSoft,
            expense = PaisaColors.ExpenseRed,
            expenseSoft = PaisaColors.ExpenseRedSoft,
            warning = PaisaColors.WarningAmber,
            warningSoft = PaisaColors.WarningAmberSoft,
            textSecondary = PaisaColors.LightTextSecondary,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalPaisaColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PaisaTypography,
            shapes = PaisaShapes,
            content = content
        )
    }
}
