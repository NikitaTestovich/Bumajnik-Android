package com.personalfinance.tracker.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

internal data class BalanceAccentColors(
    val background: Color,
    val foreground: Color,
    val positive: Color,
    val negative: Color,
) {
    fun amount(minorUnits: Long): Color = when {
        minorUnits > 0L -> positive
        minorUnits < 0L -> negative
        else -> foreground
    }
}

internal fun balanceAccentColors(theme: AppTheme): BalanceAccentColors {
    val scheme = themeColorScheme(theme)
    val background = if (theme.dark) {
        lerp(scheme.background, scheme.primary, 0.40f)
    } else {
        lerp(scheme.primary, Color.Black, 0.15f)
    }
    return BalanceAccentColors(
        background = background,
        foreground = Color.White,
        positive = Color(0xFFD8FFDA),
        negative = Color(0xFFFFDEDA),
    )
}
