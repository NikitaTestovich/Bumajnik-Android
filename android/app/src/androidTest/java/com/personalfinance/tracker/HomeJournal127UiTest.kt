package com.personalfinance.tracker

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.personalfinance.tracker.domain.model.Category
import com.personalfinance.tracker.domain.model.FinanceTransaction
import com.personalfinance.tracker.domain.model.TransactionType
import com.personalfinance.tracker.domain.money.Money
import com.personalfinance.tracker.ui.home.LatestEntry
import com.personalfinance.tracker.ui.home.SpendingMeter
import com.personalfinance.tracker.ui.theme.AppThemeRegistry
import com.personalfinance.tracker.ui.theme.FinanceTheme
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test

class HomeJournal127UiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun signedAmountsAndDistinctSymbolsRemainVisibleInEveryTheme() {
        val theme = mutableStateOf(AppThemeRegistry.default)
        val income = FinanceTransaction("fixture", "Demo", TransactionType.INCOME,
            LocalDate.of(2026, 12, 2), Money(34000, "BYN"), null, "Pay")
        val food = Category("food", "Продукты", "Food", false, iconKey = "groceries")
        val expense = income.copy(type = TransactionType.EXPENSE, categoryId = food.id, comment = "Market")
        val latest = mutableStateOf(income)
        ui.setContent { FinanceTheme(theme.value) {
            Column { LatestEntry(latest.value, if (latest.value == expense) food else null, "en") }
        } }
        AppThemeRegistry.available.forEach { selected ->
            ui.runOnIdle { theme.value = selected; latest.value = income }
            ui.onNodeWithTag("latest_plus").assertIsDisplayed()
            ui.onNodeWithTag("latest_minus").assertDoesNotExist()
            ui.onNodeWithTag("latest_amount").assertTextContains("+340", substring = true).assertIsDisplayed()
            ui.onNodeWithText("Pay").assertIsDisplayed()
            ui.runOnIdle { latest.value = expense }
            ui.onNodeWithTag("latest_minus").assertIsDisplayed()
            ui.onNodeWithTag("latest_plus").assertDoesNotExist()
            ui.onNodeWithTag("latest_amount").assertTextContains("−340", substring = true).assertIsDisplayed()
            ui.onNodeWithText("Food").assertIsDisplayed()
            ui.onNodeWithText("Market").assertIsDisplayed()
        }
    }

    @Test fun spendingNeedsIncomeAndReportsExcessInMoney() {
        val income = mutableStateOf(0L)
        ui.setContent { FinanceTheme { SpendingMeter(income.value, 12500, "BYN") } }
        ui.onNodeWithTag("home_spending").assertDoesNotExist()
        ui.runOnIdle { income.value = 10000 }
        ui.onNode(hasText("125", substring = true) and (hasText("25.00", substring = true) or hasText("25,00", substring = true))
            and hasText("BYN", substring = true)).assertIsDisplayed()
        ui.runOnIdle { income.value = 25000 }
        ui.onNodeWithText("50", substring = true).assertIsDisplayed()
        ui.onNodeWithText("BYN", substring = true).assertDoesNotExist()
    }
}
