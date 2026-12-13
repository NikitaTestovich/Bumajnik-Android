package com.personalfinance.tracker.ui.operations

import com.personalfinance.tracker.data.repository.FinanceRepository
import com.personalfinance.tracker.domain.model.FinanceTransaction
import com.personalfinance.tracker.domain.model.TransactionType
import com.personalfinance.tracker.domain.model.IncomeComment
import com.personalfinance.tracker.domain.money.Money
import com.personalfinance.tracker.domain.money.SupportedCurrencies
import com.personalfinance.tracker.domain.time.FinanceDateFormat
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex

enum class TransactionSaveResult {
    Saved, CategoryRequired, InvalidDate, InvalidAmount, InvalidCurrency, InvalidComment, NotFound, InProgress, WriteFailed,
}

data class TransactionDraft(
    val id: String?,
    val owner: String,
    val type: TransactionType,
    val dateText: String,
    val amountText: String,
    val currencyCode: String,
    val categoryId: String?,
    val comment: String = "",
)

class TransactionFormViewModel(private val repository: FinanceRepository) {
    private val saveLock = Mutex()

    suspend fun load(
        transactionId: String?,
        type: TransactionType,
        defaultCurrency: String,
    ): TransactionDraft? {
        val profile = repository.observeProfile().first()
        val owner = profile?.name.orEmpty()
        if (transactionId == null) {
            return TransactionDraft(
                id = null,
                owner = owner,
                type = type,
                dateText = FinanceDateFormat.format(LocalDate.now()),
                amountText = "",
                currencyCode = defaultCurrency,
                categoryId = null,
            )
        }
        val transaction = repository.observeTransactions(null).first().firstOrNull { it.id == transactionId }
            ?: return null
        return TransactionDraft(
            id = transaction.id,
            owner = transaction.owner,
            type = transaction.type,
            dateText = FinanceDateFormat.format(transaction.date),
            amountText = BigDecimal.valueOf(transaction.money.minorUnits, 2).toPlainString(),
            currencyCode = transaction.money.currencyCode,
            categoryId = transaction.categoryId,
            comment = transaction.comment,
        )
    }

    suspend fun save(
        transactionId: String?,
        type: TransactionType,
        owner: String,
        dateText: String,
        amountText: String,
        currencyCode: String,
        categoryId: String?,
        comment: String = "",
    ): TransactionSaveResult {
        if (!saveLock.tryLock()) return TransactionSaveResult.InProgress
        return try {
            saveDraft(TransactionDraft(transactionId, owner, type, dateText, amountText, currencyCode, categoryId, comment))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            TransactionSaveResult.WriteFailed
        } finally {
            saveLock.unlock()
        }
    }

    private suspend fun saveDraft(draft: TransactionDraft): TransactionSaveResult {
        val date = FinanceDateFormat.parse(draft.dateText)
            ?: return TransactionSaveResult.InvalidDate
        val minorUnits = runCatching {
            BigDecimal(draft.amountText.trim().replace(',', '.'))
                .setScale(2, RoundingMode.UNNECESSARY)
                .movePointRight(2)
                .longValueExact()
        }.getOrNull()?.takeIf { it > 0 } ?: return TransactionSaveResult.InvalidAmount

        if (!IncomeComment.isValid(draft.comment)) return TransactionSaveResult.InvalidComment
        if (draft.type == TransactionType.EXPENSE && draft.categoryId.isNullOrBlank()) {
            return TransactionSaveResult.CategoryRequired
        }

        val existing = draft.id?.let { id ->
            repository.observeTransactions(null).first().firstOrNull { it.id == id }
                ?: return TransactionSaveResult.NotFound
        }
        if (draft.type == TransactionType.EXPENSE) {
            val category = repository.observeCategories().first().firstOrNull { it.id == draft.categoryId }
                ?: return TransactionSaveResult.CategoryRequired
            if (category.isArchived && existing?.categoryId != category.id) return TransactionSaveResult.CategoryRequired
        }
        // Existing entries keep the currency they were recorded in, even if the
        // profile's main currency changed. New entries use the profile currency.
        val savedCurrencyCode = existing?.money?.currencyCode ?: draft.currencyCode
        if (savedCurrencyCode !in SupportedCurrencies.codes) return TransactionSaveResult.InvalidCurrency
        repository.saveTransaction(
            FinanceTransaction(
                id = existing?.id ?: UUID.randomUUID().toString(),
                owner = draft.owner,
                type = draft.type,
                date = date,
                money = Money(minorUnits, savedCurrencyCode),
                categoryId = if (draft.type == TransactionType.EXPENSE) draft.categoryId else null,
                comment = draft.comment,
            ),
        )
        return TransactionSaveResult.Saved
    }
}
