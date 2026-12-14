package com.personalfinance.tracker.ui.reports

import com.personalfinance.tracker.data.repository.FinanceRepository
import com.personalfinance.tracker.domain.model.PeriodRange
import com.personalfinance.tracker.domain.money.ExchangeRateService
import com.personalfinance.tracker.domain.summary.PeriodSummary
import com.personalfinance.tracker.domain.summary.SummaryService
import com.personalfinance.tracker.ui.summary.summarizeOrNullOnOverflow
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import kotlinx.coroutines.flow.first

data class CategoryDetail(val transaction: com.personalfinance.tracker.domain.model.FinanceTransaction, val convertedMinorUnits: Long)
data class CategoryExpense(val name: String, val minorUnits: Long, val categoryId: String? = null, val iconKey: String = "other", val details: List<CategoryDetail> = emptyList())

enum class ReportError { BeforeFirstTransaction, InvalidRange, TotalOverflow }

sealed interface ReportDateValidation {
    data object Valid : ReportDateValidation
    data object InvalidDates : ReportDateValidation
    data object InvalidRange : ReportDateValidation
    data class BeforeFirst(val firstDate: LocalDate) : ReportDateValidation
}

fun validateReportDates(startText: String, endText: String, firstDate: LocalDate?): ReportDateValidation {
    val start = com.personalfinance.tracker.domain.time.FinanceDateFormat.parse(startText)
        ?: return ReportDateValidation.InvalidDates
    val end = com.personalfinance.tracker.domain.time.FinanceDateFormat.parse(endText)
        ?: return ReportDateValidation.InvalidDates
    if (firstDate != null && start < firstDate) return ReportDateValidation.BeforeFirst(firstDate)
    if (start > end || end == LocalDate.MAX) return ReportDateValidation.InvalidRange
    return ReportDateValidation.Valid
}

data class ReportUiState(
    val range: PeriodRange,
    val firstTransactionDate: LocalDate?,
    val summary: PeriodSummary?,
    val categories: List<CategoryExpense>,
    val missingCurrencies: Set<String>,
    val error: ReportError? = null,
    val previousRange: PeriodRange? = null,
    val previousSummary: PeriodSummary? = null,
)

class ReportsViewModel(
    private val repository: FinanceRepository,
    private val exchangeRateService: ExchangeRateService,
    private val summaryService: SummaryService,
    private val today: LocalDate = LocalDate.now(),
) {
    suspend fun firstTransactionDate(): LocalDate? =
        repository.observeTransactions(null).first().minOfOrNull { it.date }

    suspend fun defaultRange(): PeriodRange {
        val first = firstTransactionDate()
        val firstOfMonth = today.withDayOfMonth(1)
        val start = if (first != null && first > firstOfMonth) first else firstOfMonth
        val defaultEndExclusive = today.plusDays(1)
        val endExclusive = if (start < defaultEndExclusive) defaultEndExclusive else start.plusDays(1)
        return PeriodRange(start, endExclusive)
    }

    suspend fun load(
        range: PeriodRange,
        baseCurrency: String,
        languageTag: String,
    ): ReportUiState {
        val first = firstTransactionDate()
        if (first != null && range.start < first) {
            return ReportUiState(range, first, null, emptyList(), emptySet(), ReportError.BeforeFirstTransaction)
        }
        val transactions = repository.transactionsBetween(range, null)
        val durationDays = range.endExclusive.toEpochDay() - range.start.toEpochDay()
        val previousRange = PeriodRange(range.start.minusDays(durationDays), range.start)
        val previousTransactions = repository.transactionsBetween(previousRange, null)
        val currencies = (transactions + previousTransactions).mapTo(mutableSetOf()) { it.money.currencyCode }
        val rates = exchangeRateService.getRates(range, baseCurrency, currencies)
        val missing = currencies - rates.keys
        if (missing.isNotEmpty()) {
            return ReportUiState(range, first, null, emptyList(), missing)
        }

        fun overflow() = ReportUiState(range, first, null, emptyList(), emptySet(), ReportError.TotalOverflow)
        val summary = summaryService.summarizeOrNullOnOverflow(range, baseCurrency, rates) ?: return overflow()
        val previousSummary = summaryService.summarizeOrNullOnOverflow(previousRange, baseCurrency, rates) ?: return overflow()
        val categoriesById = repository.observeCategories().first().associateBy { it.id }
        val expensesByCategory = transactions.asSequence()
            .filter { it.type.name == "EXPENSE" }
            .groupBy { it.categoryId }
            .map { (categoryId, entries) ->
                val category = categoriesById[categoryId]
                val name = category?.let { if (languageTag == "ru") it.nameRu ?: it.nameEn else it.nameEn ?: it.nameRu }.orEmpty()
                val details = entries.map { transaction ->
                    val rate = rates.getValue(transaction.money.currencyCode)
                    val converted = BigDecimal.valueOf(transaction.money.minorUnits)
                        .multiply(rate)
                        .setScale(0, RoundingMode.HALF_UP)
                        .longValueExact()
                    CategoryDetail(transaction, converted)
                }
                val total = details.fold(0L) { acc, detail -> Math.addExact(acc, detail.convertedMinorUnits) }
                CategoryExpense(name.ifBlank { if (languageTag == "ru") "Без категории" else "Uncategorized" }, total,
                    categoryId, com.personalfinance.tracker.domain.model.CategoryIcons.resolve(category?.iconKey ?: "other"), details.sortedByDescending { it.transaction.date })
            }
            .sortedWith(compareByDescending<CategoryExpense> { it.minorUnits }.thenBy { it.categoryId.orEmpty() })

        return ReportUiState(
            range, first, summary, expensesByCategory, emptySet(),
            previousRange = previousRange,
            previousSummary = previousSummary,
        )
    }

    suspend fun saveRates(range: PeriodRange, baseCurrency: String, rates: Map<String, BigDecimal>) {
        exchangeRateService.saveRates(range, baseCurrency, rates)
    }
}
