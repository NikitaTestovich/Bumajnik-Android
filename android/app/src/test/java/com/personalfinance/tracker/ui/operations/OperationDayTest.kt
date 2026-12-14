package com.personalfinance.tracker.ui.operations

import com.personalfinance.tracker.domain.model.FinanceTransaction
import com.personalfinance.tracker.domain.model.TransactionType
import com.personalfinance.tracker.domain.money.Money
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class OperationDayTest {
    private val date = LocalDate.of(2026, 9, 30)
    private fun expense(id: String, amount: Long, currency: String = "BYN", date: LocalDate = this.date) =
        FinanceTransaction(id, "Demo", TransactionType.EXPENSE, date, Money(amount, currency), "groceries", id)

    @Test fun historyIndexAccountsForFilteredDaysAndOptionalSearch() {
        val days = operationDays(listOf(expense("a", 100), expense("b", 200),
            expense("c", 300, date = date.minusDays(1))))
        assertEquals(2, days.historyIndex("a", false))
        assertEquals(4, days.historyIndex("b", true))
        assertEquals(6, days.historyIndex("c", true))
        assertEquals(null, days.historyIndex("filtered out", true))
    }

    @Test
    fun subtotalsUseVisibleRowsAndKeepCurrenciesSeparate() {
        val history = listOf(
            expense("previous day", 220, date = date.minusDays(1)),
            expense("market supplies", 4486),
            expense("utilities", 3376),
            expense("health", 2266),
            expense("market cafe", 1156),
            expense("market import", 861, "USD"),
        )
        val days = operationDays(history)
        assertEquals(listOf(date, date.minusDays(1)), days.map { it.date })
        assertEquals(mapOf("BYN" to 11284.toBigInteger(), "USD" to 861.toBigInteger()), days.first().totals)
        assertEquals(history.drop(1), days.first().transactions)

        val matches = operationDays(filterOperations(history, "market", "groceries")).single()
        assertEquals(mapOf("BYN" to 5642.toBigInteger(), "USD" to 861.toBigInteger()), matches.totals)
        assertEquals(listOf("market supplies", "market cafe", "market import"), matches.transactions.map { it.id })
        assertEquals(emptyList<OperationDay>(), operationDays(filterOperations(history, "market", "not-matching")))
    }

    @Test
    fun totalsRemainExactBeyondTheRangeOfAnIndividualTransaction() {
        val largeAmount = Long.MAX_VALUE
        val day = operationDays(listOf(expense("one", largeAmount), expense("two", largeAmount))).single()
        assertEquals(largeAmount.toBigInteger() * 2.toBigInteger(), day.totals.getValue("BYN"))
    }
}
