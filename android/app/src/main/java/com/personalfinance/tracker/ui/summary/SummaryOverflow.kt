package com.personalfinance.tracker.ui.summary

import com.personalfinance.tracker.domain.model.PeriodRange
import com.personalfinance.tracker.domain.summary.PeriodSummary
import com.personalfinance.tracker.domain.summary.SummaryService
import java.math.BigDecimal

internal suspend fun SummaryService.summarizeOrNullOnOverflow(
    range: PeriodRange,
    baseCurrency: String,
    rates: Map<String, BigDecimal>,
): PeriodSummary? = try {
    summarize(range, baseCurrency, rates)
} catch (_: ArithmeticException) {
    null
}
