package com.personalfinance.tracker.ui.operations

import com.personalfinance.tracker.domain.model.FinanceTransaction
import com.personalfinance.tracker.domain.time.FinanceDateFormat
import com.personalfinance.tracker.domain.model.TransactionType
import java.math.BigDecimal

private val amountQuery = Regex("""([+−-]?) *([0-9., ]+?) *([A-Za-z]{3})?""")
private val groupedEnglish = Regex("""[0-9]{1,3}(,[0-9]{3})+(\.[0-9]*)?""")

fun filterOperations(entries: List<FinanceTransaction>, query: String, categoryId: String?): List<FinanceTransaction> {
    val needle = query.trim()
    val amount = amountQuery.matchEntire(needle.replace('\u00a0', ' ').replace('\u202f', ' '))
    val sign = amount?.groupValues?.get(1)
    val currency = amount?.groups?.get(3)?.value
    val amountNeedle = amount?.groupValues?.get(2)?.replace(" ", "")?.let {
        if (groupedEnglish.matches(it)) it.replace(",", "") else it.replace(',', '.')
    }
    return entries.filter { entry ->
        (categoryId == null || entry.categoryId == categoryId) &&
            (needle.isEmpty() || entry.comment.contains(needle, ignoreCase = true) ||
                FinanceDateFormat.format(entry.date).contains(needle) ||
                (amountNeedle != null &&
                    (sign.isNullOrEmpty() || (sign == "+") == (entry.type == TransactionType.INCOME)) &&
                    (currency == null || currency.equals(entry.money.currencyCode, ignoreCase = true)) &&
                    BigDecimal.valueOf(entry.money.minorUnits, 2).toPlainString().contains(amountNeedle)))
    }
}
