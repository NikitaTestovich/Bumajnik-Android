package com.personalfinance.tracker.ui.operations

import com.personalfinance.tracker.domain.model.FinanceTransaction
import java.math.BigInteger
import java.time.LocalDate

internal data class OperationDay(
    val date: LocalDate,
    val transactions: List<FinanceTransaction>,
    val totals: Map<String, BigInteger>,
)

internal fun operationDays(transactions: List<FinanceTransaction>): List<OperationDay> =
    transactions.groupBy { it.date }.toSortedMap(reverseOrder()).map { (date, entries) ->
        val totals = entries.groupBy { it.money.currencyCode }.toSortedMap().mapValues { (_, rows) ->
            rows.fold(BigInteger.ZERO) { total, row -> total + row.money.minorUnits.toBigInteger() }
        }
        OperationDay(date, entries, totals)
    }

/** The history includes the optional search form, one month total and one heading per day. */
internal fun List<OperationDay>.historyIndex(id: String, searchOpen: Boolean): Int? {
    var position = if (searchOpen) 2 else 1
    for (day in this) {
        position++
        val offset = day.transactions.indexOfFirst { it.id == id }
        if (offset >= 0) return position + offset
        position += day.transactions.size
    }
    return null
}
