package com.personalfinance.tracker.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceAccentColorsTest {
    @Test fun allThemesHaveADistinctBalanceCardWithReadableContent() {
        AppThemeRegistry.available.forEach { theme ->
            val accent = balanceAccentColors(theme)
            val scheme = themeColorScheme(theme)
            assertTrue("Theme ${theme.id}: card too close to the screen background",
                contrast(accent.background, scheme.background) >= 1.7)
            listOf(accent.foreground, accent.positive, accent.negative).forEach { foreground ->
                assertTrue("Theme ${theme.id}: insufficient contrast for $foreground",
                    contrast(foreground, accent.background) >= 4.5)
            }
        }
    }

    private fun contrast(a: Color, b: Color): Double {
        val x = a.luminance().toDouble()
        val y = b.luminance().toDouble()
        return (maxOf(x, y) + .05) / (minOf(x, y) + .05)
    }
}
