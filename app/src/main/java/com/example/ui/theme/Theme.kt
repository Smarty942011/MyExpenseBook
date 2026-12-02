package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
data class FinanceExtendedColors(
    val income: Color,
    val incomeSoft: Color,
    val expense: Color,
    val expenseSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val transfer: Color,
    val transferSoft: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val borderStrong: Color,
    val textMuted: Color
)

val LocalFinanceColors = staticCompositionLocalOf {
    FinanceExtendedColors(
        income = LightIncome,
        incomeSoft = LightIncomeSoft,
        expense = LightExpense,
        expenseSoft = LightExpenseSoft,
        warning = LightWarning,
        warningSoft = LightWarningSoft,
        transfer = LightTransfer,
        transferSoft = LightTransferSoft,
        surfaceSubtle = LightSurfaceSubtle,
        border = LightBorder,
        borderStrong = LightBorderStrong,
        textMuted = LightTextMuted
    )
}

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightIncome,
    onSecondary = Color.White,
    secondaryContainer = LightIncomeSoft,
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = LightTransfer,
    onTertiary = Color.White,
    tertiaryContainer = LightTransferSoft,
    onTertiaryContainer = Color(0xFF1E3A8A),
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceSubtle,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorderStrong,
    outlineVariant = LightBorder,
    error = LightExpense,
    onError = Color.White,
    errorContainer = LightExpenseSoft,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkIncome,
    onSecondary = Color(0xFF022C22),
    secondaryContainer = DarkIncomeSoft,
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = DarkTransfer,
    onTertiary = Color(0xFF0B1F44),
    tertiaryContainer = DarkTransferSoft,
    onTertiaryContainer = Color(0xFFBFDBFE),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceSubtle,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorderStrong,
    outlineVariant = DarkBorder,
    error = DarkExpense,
    onError = Color(0xFF450A0A),
    errorContainer = DarkExpenseSoft,
    onErrorContainer = Color(0xFFFECACA)
)

private val LightExtendedColors = FinanceExtendedColors(
    income = LightIncome,
    incomeSoft = LightIncomeSoft,
    expense = LightExpense,
    expenseSoft = LightExpenseSoft,
    warning = LightWarning,
    warningSoft = LightWarningSoft,
    transfer = LightTransfer,
    transferSoft = LightTransferSoft,
    surfaceSubtle = LightSurfaceSubtle,
    border = LightBorder,
    borderStrong = LightBorderStrong,
    textMuted = LightTextMuted
)

private val DarkExtendedColors = FinanceExtendedColors(
    income = DarkIncome,
    incomeSoft = DarkIncomeSoft,
    expense = DarkExpense,
    expenseSoft = DarkExpenseSoft,
    warning = DarkWarning,
    warningSoft = DarkWarningSoft,
    transfer = DarkTransfer,
    transferSoft = DarkTransferSoft,
    surfaceSubtle = DarkSurfaceSubtle,
    border = DarkBorder,
    borderStrong = DarkBorderStrong,
    textMuted = DarkTextMuted
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun MyExpenseBookTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalFinanceColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}

object FinanceTheme {
    val colors: FinanceExtendedColors
        @Composable get() = LocalFinanceColors.current
}
