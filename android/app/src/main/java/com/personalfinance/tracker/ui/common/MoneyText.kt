package com.personalfinance.tracker.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import java.math.BigDecimal
import java.math.BigInteger
import java.text.NumberFormat
import java.util.Locale

/** Display only. CSV, stored amounts and editable decimals retain their existing formats. */
fun moneyText(
    minorUnits: Long,
    locale: Locale,
    currency: String? = null,
    signed: Boolean = false,
): String = moneyText(BigInteger.valueOf(minorUnits), locale, currency, signed)

fun moneyText(
    minorUnits: BigInteger,
    locale: Locale,
    currency: String? = null,
    signed: Boolean = false,
): String {
    val magnitude = BigDecimal(minorUnits, 2).abs()
    val number = NumberFormat.getNumberInstance(locale).apply {
        isGroupingUsed = true
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(magnitude)
    val sign = when {
        minorUnits.signum() < 0 -> "−"
        signed && minorUnits.signum() > 0 -> "+"
        else -> ""
    }
    return sign + number + (currency?.let { "\u00a0$it" } ?: "")
}

@Composable
fun formatMoney(minorUnits: Long, currency: String? = null, signed: Boolean = false): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(minorUnits, locale, currency, signed) { moneyText(minorUnits, locale, currency, signed) }
}

@Composable
fun formatMoney(minorUnits: BigInteger, currency: String? = null, signed: Boolean = false): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(minorUnits, locale, currency, signed) { moneyText(minorUnits, locale, currency, signed) }
}
