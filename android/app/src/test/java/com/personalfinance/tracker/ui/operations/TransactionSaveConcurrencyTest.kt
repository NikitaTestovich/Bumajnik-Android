package com.personalfinance.tracker.ui.operations

import com.personalfinance.tracker.data.FakeFinanceRepository
import com.personalfinance.tracker.domain.model.Category
import com.personalfinance.tracker.domain.model.FinanceTransaction
import com.personalfinance.tracker.domain.model.TransactionType
import com.personalfinance.tracker.domain.money.Money
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class TransactionSaveConcurrencyTest {
    @Test
    fun overlappingSavesWriteOnceForEachTypeAndMode() = runBlocking {
        for (type in TransactionType.entries) {
            for (editing in listOf(false, true)) {
                val repository = DelayedRepository()
                val category = "groceries".takeIf { type == TransactionType.EXPENSE }
                val id = "existing".takeIf { editing }
                repository.saveCategory(Category("groceries", "Продукты", "Groceries", false))
                if (id != null) {
                    repository.seed(FinanceTransaction(id, "Alex", type, LocalDate.of(2026, 9, 29), Money(100, "USD"), category))
                }
                val model = TransactionFormViewModel(repository)
                val firstSave = async { model.save(id, type, "Alex", "30-09-2026", "5.20", "USD", category) }
                try {
                    withTimeout(5_000) { repository.entered.await() }
                    val secondResult = withTimeout(5_000) {
                        model.save(id, type, "Alex", "30-09-2026", "9", "USD", category)
                    }
                    assertEquals(TransactionSaveResult.InProgress, secondResult)
                } finally {
                    repository.release.complete(Unit)
                }
                assertEquals(TransactionSaveResult.Saved, firstSave.await())
                val saved = repository.observeTransactions(type).first().single()
                assertEquals(520L, saved.money.minorUnits)
                if (id != null) assertEquals(id, saved.id)
                assertEquals(1, repository.writes)
            }
        }
    }

    @Test
    fun failedWriteCanBeRetried() = runBlocking {
        val repository = object : FakeFinanceRepository() {
            private var fail = true
            override suspend fun saveTransaction(transaction: FinanceTransaction) {
                if (fail) {
                    fail = false
                    throw IOException("Synthetic failure")
                }
                super.saveTransaction(transaction)
            }
        }
        val model = TransactionFormViewModel(repository)
        suspend fun save() = model.save(null, TransactionType.INCOME, "Alex", "30-09-2026", "5.20", "USD", null)

        assertEquals(TransactionSaveResult.WriteFailed, save())
        assertEquals(emptyList<FinanceTransaction>(), repository.observeTransactions(null).first())
        assertEquals(TransactionSaveResult.Saved, save())
        assertEquals(520L, repository.observeTransactions(null).first().single().money.minorUnits)
    }

    private class DelayedRepository : FakeFinanceRepository() {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var writes = 0
            private set

        suspend fun seed(transaction: FinanceTransaction) = super.saveTransaction(transaction)

        override suspend fun saveTransaction(transaction: FinanceTransaction) {
            writes++
            entered.complete(Unit)
            release.await()
            super.saveTransaction(transaction)
        }
    }
}
