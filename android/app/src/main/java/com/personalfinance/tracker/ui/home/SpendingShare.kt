package com.personalfinance.tracker.ui.home

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

internal data class SpendingShare(val percent: String, val fraction: Float, val over: Boolean)

internal fun spendingShare(income: Long, expense: Long, locale: Locale): SpendingShare? {
    if (income <= 0L || expense < 0L) return null
    val percentage = BigDecimal.valueOf(expense).movePointRight(2)
        .divide(BigDecimal.valueOf(income), 1, RoundingMode.HALF_UP)
    val display = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }
    return SpendingShare(
        percent = display.format(percentage),
        fraction = (expense.toDouble() / income).coerceIn(0.0, 1.0).toFloat(),
        over = expense > income,
    )
}
