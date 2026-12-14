package com.personalfinance.tracker

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.Instrumentation
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.view.inputmethod.InputMethodManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.personalfinance.tracker.data.csv.FamilyReportCalculator
import com.personalfinance.tracker.data.csv.FinanceCsvCodec
import com.personalfinance.tracker.domain.model.FinanceTransaction
import com.personalfinance.tracker.domain.model.PeriodRange
import com.personalfinance.tracker.domain.model.SavingsGoal
import com.personalfinance.tracker.domain.model.TransactionType
import com.personalfinance.tracker.domain.money.Money
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Runs against MainActivity, its application container, and the on-device Room database. */
@RunWith(AndroidJUnit4::class)
class FinanceTrackerAcceptanceTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app get() = instrumentation.targetContext.applicationContext as FinanceApplication
    private val repository get() = app.container.financeRepository
    private var scenario: ActivityScenario<MainActivity>? = null
    private var originalLocales: androidx.core.os.LocaleListCompat? = null
    private val temporaryCsvUris = mutableListOf<Uri>()
    private var prepared = false

    @Before fun resetLocalStateAndLaunch() {
        val emulated = android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand("getprop ro.kernel.qemu"))
            .use { it.readBytes().toString(Charsets.UTF_8).trim() }
        assumeTrue("This suite resets data and requires a disposable emulator", isDisposableEmulator(emulated, android.os.Build.HARDWARE))
        prepared = true
        // The empty rule does not launch an activity before this reset.
        app.container.database.clearAllTables()
        instrumentation.runOnMainSync {
            originalLocales = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitText(R.string.welcome_title)
    }

    @After fun closeAndReset() {
        if (!prepared) return
        scenario?.close()
        temporaryCsvUris.forEach { app.contentResolver.delete(it, null, null) }
        temporaryCsvUris.clear()
        instrumentation.runOnMainSync {
            originalLocales?.let { androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(it) }
        }
        app.container.database.clearAllTables()
    }

    @Test fun settingsShowsProfileThenCategoriesAndReturnsFromProfile() {
        onboard()
        navigate(R.string.navigation_more)
        val profileRow = ui.onNodeWithTag("open_PROFILE").assertIsDisplayed()
        val categoryRow = ui.onNodeWithTag("open_CATEGORIES").assertIsDisplayed()
        assertTrue(profileRow.fetchSemanticsNode().boundsInRoot.top < categoryRow.fetchSemanticsNode().boundsInRoot.top)
        profileRow.performClick()
        awaitText(R.string.profile_currency)
        ui.onNodeWithTag("open_THEMES").performScrollTo().assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBack()
        ui.onNodeWithTag("open_PROFILE").assertIsDisplayed()
    }

    @Test fun freshWindowProtectsScreenshotsWithoutAnAppCode() {
        val isolatedName = "screenshot-default-${UUID.randomUUID()}"
        val isolated = object : android.content.ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int) = app.getSharedPreferences(isolatedName, mode)
        }
        try {
            val store = com.personalfinance.tracker.data.preferences.ScreenshotProtectionStore(isolated)
            assertTrue(store.enabled.value)
            store.setEnabled(false)
            assertTrue(!com.personalfinance.tracker.data.preferences.ScreenshotProtectionStore(isolated).enabled.value)
        } finally {
            app.deleteSharedPreferences(isolatedName)
        }
        instrumentation.runOnMainSync { app.screenshotProtection.setEnabled(true) }
        onboard()
        assertTrue(!app.appLock.state.value.enabled)
        scenario!!.onActivity {
            assertTrue(it.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE != 0)
        }
    }

    @Test fun screenshotToggleAppliesImmediatelyAndSurvivesRecreation() {
        onboard()
        val protection = app.screenshotProtection
        val before = protection.enabled.value
        try {
            instrumentation.runOnMainSync { protection.setEnabled(true) }
            navigate(R.string.navigation_more)
            ui.onNodeWithTag("open_SECURITY").performClick()
            val toggle = ui.onNodeWithTag("screenshot_protection").performScrollTo()
            toggle.assertIsOn().performClick().assertIsOff()
            ui.waitForIdle()
            scenario!!.onActivity {
                assertTrue(it.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE == 0)
                assertTrue(!it.appLock.state.value.enabled)
            }
            assertTrue(!com.personalfinance.tracker.data.preferences.ScreenshotProtectionStore(app).enabled.value)
            scenario!!.recreate()
            scenario!!.onActivity {
                assertTrue(it.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE == 0)
            }
            if (ui.onAllNodes(hasTestTag("screenshot_protection")).fetchSemanticsNodes().isEmpty()) {
                navigate(R.string.navigation_more)
                ui.onNodeWithTag("open_SECURITY").performClick()
            }
            ui.onNodeWithTag("screenshot_protection").performScrollTo().assertIsOff().performClick().assertIsOn()
            ui.waitForIdle()
            scenario!!.onActivity {
                assertTrue(it.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE != 0)
            }
        } finally {
            instrumentation.runOnMainSync { protection.setEnabled(before) }
        }
    }

    @Test fun screenshotToggleDoesNotDisableAnExistingAppCode() {
        onboard()
        val protection = app.screenshotProtection
        val before = protection.enabled.value
        try {
            instrumentation.runOnMainSync { protection.setEnabled(true) }
            assertEquals(com.personalfinance.tracker.security.LockResult.SUCCESS,
                runBlocking { app.appLock.enable("Ab12", biometrics = false, deviceSecure = true) })
            navigate(R.string.navigation_more)
            ui.onNodeWithTag("open_SECURITY").performClick()
            val toggle = ui.onNodeWithTag("screenshot_protection").performScrollTo()
            toggle.assertIsOn().performClick().assertIsOff()
            ui.waitForIdle()
            scenario!!.onActivity {
                assertTrue(it.appLock.state.value.enabled)
                assertTrue(it.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE == 0)
            }
            toggle.performClick().assertIsOn()
            ui.waitForIdle()
            scenario!!.onActivity {
                assertTrue(it.appLock.state.value.enabled)
                assertTrue(it.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE != 0)
            }
        } finally {
            runBlocking { app.appLock.recoverAfterDeviceCredential(app.appLock.generation) }
            instrumentation.runOnMainSync { protection.setEnabled(before) }
        }
    }

    @Test fun onboardingPersistsProfileAndBottomNavigationOpensEveryDestination() {
        button(R.string.welcome_continue).assertIsNotEnabled()
        onboard()
        val profile = runBlocking { repository.observeProfile().first() }!!
        assertEquals("Acceptance User", profile.name)
        assertEquals("USD", profile.baseCurrency)
        assertTrue(profile.onboardingComplete)
        assertTrue(runBlocking { repository.observeCategories().first() }.isNotEmpty())
        navigate(R.string.navigation_operations)
        awaitText(R.string.operation_empty)
        navigate(R.string.navigation_reports)
        awaitReportControl("report_period_toggle")
        navigate(R.string.navigation_more)
        ui.onNodeWithTag("open_PROFILE").performClick()
        awaitText(R.string.profile_title)
        navigate(R.string.navigation_home)
        awaitText(R.string.home_balance)
        scenario!!.recreate()
        awaitText(R.string.home_balance)
        ui.onNodeWithText(text(R.string.welcome_title)).assertDoesNotExist()
    }

    private val tabRole = androidx.compose.ui.test.SemanticsMatcher.expectValue(
        androidx.compose.ui.semantics.SemanticsProperties.Role,
        androidx.compose.ui.semantics.Role.Tab,
    )

    @Test fun incomeCanBeCreatedEditedAndDeletedOnlyAfterConfirmation() {
        onboard()
        click(R.string.home_add_income)
        awaitTransactionForm(R.string.operation_new_title)
        ui.onNode(hasText(text(R.string.operation_currency)) and hasSetTextAction()).assertDoesNotExist()
        fill(R.string.operation_date, "21-10-2026")
        fill(R.string.operation_amount, "123.45")
        saveTransaction()
        navigate(R.string.navigation_operations)
        ui.onNode(hasText(text(R.string.operation_income)) and tabRole).performClick()
        awaitLiteral("+123.45\u00a0USD")
        awaitLiteral("21-10-2026")
        var stored = runBlocking { repository.observeTransactions(null).first() }.single()
        val id = stored.id
        assertEquals(TransactionType.INCOME, stored.type)
        assertEquals(java.time.LocalDate.of(2026, 10, 21), stored.date)
        assertEquals(12345L, stored.money.minorUnits)
        ui.onNodeWithTag("operation_row_$id").performClick()
        awaitTransactionForm(R.string.operation_edit_title)
        fill(R.string.operation_amount, "87.65")
        saveTransaction()
        ui.onNode(hasText(text(R.string.operation_income)) and tabRole).performClick()
        awaitLiteral("+87.65\u00a0USD")
        stored = runBlocking { repository.observeTransactions(null).first() }.single()
        assertEquals(id, stored.id)
        assertEquals(8765L, stored.money.minorUnits)
        ui.onNodeWithTag("operation_menu_$id").performClick()
        click(R.string.operation_delete)
        awaitText(R.string.operation_delete_title)
        assertEquals(1, runBlocking { repository.observeTransactions(null).first() }.size)
        click(R.string.operation_cancel)
        awaitLiteral("+87.65\u00a0USD")
        assertEquals(1, runBlocking { repository.observeTransactions(null).first() }.size)
        ui.onNodeWithTag("operation_menu_$id").performClick()
        click(R.string.operation_delete)
        awaitText(R.string.operation_delete_title)
        // The row and dialog both say Delete; restrict the action to the dialog subtree.
        ui.onNode(hasText(text(R.string.operation_delete_confirm)) and
            androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog()))
            .performClick()
        awaitText(R.string.operation_empty)
        assertTrue(runBlocking { repository.observeTransactions(null).first() }.isEmpty())
    }

    @Test fun searchFiltersIncomeAndExpenseCommentsAndAmountsOnOperationsScreen() {
        onboard()
        val categories = runBlocking { repository.observeCategories().first() }.take(2)
        val language = runBlocking { repository.observeProfile().first() }!!.languageTag
        val firstCategoryName = if (language == "ru") categories[0].nameRu!! else categories[0].nameEn!!
        val previousDate = LocalDate.now().minusDays(1)
        runBlocking {
            listOf(
                FinanceTransaction(UUID.randomUUID().toString(), "Acceptance User", TransactionType.INCOME, previousDate, Money(12345, "USD"), null, "Salary unique"),
                FinanceTransaction(UUID.randomUUID().toString(), "Acceptance User", TransactionType.INCOME, LocalDate.now(), Money(67890, "USD"), null, "Bonus unique"),
                FinanceTransaction(UUID.randomUUID().toString(), "Acceptance User", TransactionType.EXPENSE, LocalDate.now(), Money(23456, "USD"), categories[0].id, "First expense unique"),
                FinanceTransaction(UUID.randomUUID().toString(), "Acceptance User", TransactionType.EXPENSE, LocalDate.now(), Money(34567, "USD"), categories[1].id, "Second expense unique"),
            ).forEach { repository.saveTransaction(it) }
        }
        navigate(R.string.navigation_operations)
        ui.onNode(hasText(text(R.string.operation_income)) and tabRole).performClick()
        awaitLiteral("Salary unique")
        ui.onNodeWithTag("operation_search_toggle").performClick()
        fill(R.string.operation_search, "Salary unique")
        awaitLiteral("Salary unique")
        ui.onNodeWithText("Bonus unique").assertDoesNotExist()
        fill(R.string.operation_search, "678.90")
        awaitLiteral("Bonus unique")
        ui.onNodeWithText("Salary unique").assertDoesNotExist()
        fill(R.string.operation_search, previousDate.format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")))
        awaitLiteral("Salary unique")
        ui.onNodeWithText("Bonus unique").assertDoesNotExist()
        fill(R.string.operation_search, "expense unique")
        ui.onNode(hasText(text(R.string.operation_expenses)) and tabRole).performClick()
        awaitLiteral("Second expense unique")
        click(R.string.operation_all_categories)
        ui.onNode(
            hasText(firstCategoryName) and hasClickAction() and hasAnyAncestor(androidx.compose.ui.test.isPopup()),
        ).performClick()
        awaitLiteral("First expense unique")
        fill(R.string.operation_search, "Second expense unique")
        awaitText(R.string.operation_search_empty)
        fill(R.string.operation_search, "missing unique")
        awaitText(R.string.operation_search_empty)
    }

    @Test fun homeSummaryUsesThemeAndKeepsTransactionAndGoalDetails() {
        onboard()
        val profile = runBlocking { repository.observeProfile().first() }!!
        val today = LocalDate.now()
        runBlocking {
            repository.saveTransaction(FinanceTransaction(
                id = UUID.randomUUID().toString(), owner = profile.name, type = TransactionType.INCOME,
                date = today.withDayOfMonth(1), money = Money(100_000, "USD"), categoryId = null,
            ))
            repository.saveTransaction(FinanceTransaction(
                id = UUID.randomUUID().toString(), owner = profile.name, type = TransactionType.EXPENSE,
                date = today, money = Money(20_000, "USD"), categoryId = "groceries",
            ))
            repository.saveGoal(SavingsGoal(target = Money(100_000, "USD"), saved = Money(25_000, "USD")))
        }
        awaitLiteral("+800.00\u00a0USD")
        ui.onNodeWithTag("home_month_balance").performScrollTo().assertIsDisplayed().assertTextEquals("+800.00\u00a0USD")
        val inBalanceCard = hasAnyAncestor(hasTestTag("home_balance_card"))
        listOf(text(R.string.home_income), "1,000.00\u00a0USD", text(R.string.home_expenses), "200.00\u00a0USD").forEach { label ->
            ui.onNode(hasText(label) and inBalanceCard).performScrollTo().assertIsDisplayed()
        }
        ui.onNodeWithText(text(R.string.home_latest)).performScrollTo().assertIsDisplayed()
        ui.onNode(hasText("−200.00\u00a0USD") and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("home_block_latest")))
            .performScrollTo().assertIsDisplayed()
        val progress = text(R.string.goal_progress, "250.00\u00a0USD", "1,000.00\u00a0USD")
        ui.onNodeWithText(progress).performScrollTo().assertIsDisplayed()
        ui.onNodeWithContentDescription(text(R.string.home_goal_progress, 25))
            .performScrollTo().assertIsDisplayed()
            .assertRangeInfoEquals(ProgressBarRangeInfo(0.25f, 0f..1f))
    }

    @Test fun dateFieldOpensPickerAndStillAcceptsManualInput() {
        onboard()
        click(R.string.home_add_income)
        awaitTransactionForm(R.string.operation_new_title)
        ui.onNodeWithContentDescription(text(R.string.date_picker_open)).performClick()
        awaitText(R.string.date_picker_title)
        ui.onNode(
            hasText(text(R.string.date_picker_cancel)) and
                hasAnyAncestor(androidx.compose.ui.test.isDialog()),
        ).performClick()
        fill(R.string.operation_date, "21-10-2026")
        fill(R.string.operation_amount, "10")
        saveTransaction()
        val saved = runBlocking { repository.observeTransactions(null).first() }.single()
        assertEquals(LocalDate.of(2026, 10, 21), saved.date)
    }

    @Test fun expenseRequiresCategoryAndSavesSelectedCategory() {
        onboard()
        click(R.string.home_add_expense)
        awaitTransactionForm(R.string.operation_new_title)
        awaitText(R.string.operation_category_profile_hint)
        fill(R.string.operation_amount, "12.34")
        button(R.string.operation_save).performClick()
        awaitText(R.string.operation_error_category)
        click(R.string.operation_select_category)
        val category = runBlocking { repository.observeCategories().first() }.first()
        val profile = runBlocking { repository.observeProfile().first() }!!
        val label = if (profile.languageTag == "ru") category.nameRu!! else category.nameEn!!
        ui.onNodeWithText(label).performClick()
        saveTransaction()
        navigate(R.string.navigation_operations)
        awaitLiteral("−12.34\u00a0USD")
        val stored = runBlocking { repository.observeTransactions(null).first() }.single()
        assertEquals(TransactionType.EXPENSE, stored.type)
        assertEquals(category.id, stored.categoryId)
    }

    @Test fun profileSavesNameCurrencyAndBothLanguagesAcrossRecreation() {
        onboard()
        navigate(R.string.navigation_more)
        ui.onNodeWithTag("open_PROFILE").performClick()
        awaitText(R.string.profile_title)
        fill(R.string.profile_name, "Updated User")
        ui.onNodeWithText("Русский").performClick()
        ui.onNodeWithTag("profile_currency_picker").performClick()
        ui.onNodeWithTag("profile_currency_USD").assertIsSelected()
        listOf("BYN", "RUB", "USD", "EUR").forEach { ui.onNodeWithTag("profile_currency_$it").assertExists() }
        ui.onNodeWithTag("profile_currency_EUR").performClick()
        click(R.string.profile_save_changes)
        awaitProfile("ru", "EUR")
        // Locale changes recreate MainActivity; navigate again using its current resources.
        navigate(R.string.navigation_more)
        ui.onNodeWithTag("open_PROFILE").performClick()
        awaitText(R.string.profile_title)
        ui.onNodeWithText("Русский").assertIsSelected()
        ui.onNode(hasTestTag("profile_currency_picker") and hasText("EUR", substring = true)).assertIsDisplayed()
        assertEquals("Updated User", runBlocking { repository.observeProfile().first() }!!.name)
        ui.onNodeWithText("English").performClick()
        click(R.string.profile_save_changes)
        awaitProfile("en", "EUR")
        scenario!!.recreate()
        navigate(R.string.navigation_more)
        ui.onNodeWithTag("open_PROFILE").performClick()
        awaitText(R.string.profile_title)
        ui.onNodeWithText("English").assertIsSelected()
        ui.onNode(hasTestTag("profile_currency_picker") and hasText("EUR", substring = true)).assertIsDisplayed()
        assertEquals("Updated User", runBlocking { repository.observeProfile().first() }!!.name)
    }

    @Test fun goalShowsEmptyStateThenPersistsProgressWithoutInventingForecast() {
        onboard()
        awaitText(R.string.home_no_goal)
        click(R.string.home_set_goal)
        awaitText(R.string.goal_create_hint)
        button(R.string.goal_save).assertIsNotEnabled()
        fill(R.string.goal_target, "1000", "USD")
        fill(R.string.goal_saved, "250", "USD")
        click(R.string.goal_save)
        awaitText(R.string.goal_no_completed_months)
        val progress = text(R.string.goal_progress, "250.00 USD", "1000.00 USD")
        ui.onNodeWithText(progress).performScrollTo().assertIsDisplayed()
        val goal = runBlocking { repository.observeGoal().first() }!!
        assertEquals(100000L, goal.target.minorUnits)
        assertEquals(25000L, goal.saved.minorUnits)
        click(R.string.family_back)
        navigate(R.string.navigation_more)
        click(R.string.goal_open)
        awaitText(R.string.goal_no_completed_months)
        ui.onNodeWithText(progress).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(text(R.string.goal_create_hint)).assertDoesNotExist()
    }

    @Test fun goalScreenShowsAccessibleProgressAndExistingForecastStates() {
        onboard()
        runBlocking { repository.saveGoal(SavingsGoal(Money(100_000L, "USD"), Money(25_000L, "USD"))) }
        click(R.string.goal_open)
        awaitText(R.string.goal_no_completed_months)
        val progress = text(R.string.goal_progress, "250.00 USD", "1000.00 USD")
        ui.onNodeWithText(progress).performScrollTo().assertIsDisplayed()
        ui.onNodeWithContentDescription(progress, substring = true).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(text(R.string.goal_estimate, 0)).assertDoesNotExist()

        val profile = runBlocking { repository.observeProfile().first() }!!
        val previousMonth = LocalDate.now().withDayOfMonth(1).minusMonths(1)
        val income = FinanceTransaction(UUID.randomUUID().toString(), profile.name,
            TransactionType.INCOME, previousMonth, Money(100_000L, "USD"), null)
        val expense = FinanceTransaction(UUID.randomUUID().toString(), profile.name,
            TransactionType.EXPENSE, previousMonth, Money(75_000L, "USD"), "groceries")
        runBlocking {
            repository.saveTransaction(income)
            repository.saveTransaction(expense)
        }
        awaitLiteral(text(R.string.goal_estimate, 3))
        ui.onNodeWithText(text(R.string.goal_average_surplus, "250.00", "USD"))
            .performScrollTo().assertIsDisplayed()

        runBlocking { repository.saveTransaction(expense.copy(money = Money(100_000L, "USD"))) }
        awaitText(R.string.goal_no_positive_surplus)
        ui.onNodeWithText(text(R.string.goal_estimate, 3)).assertDoesNotExist()
        ui.onNodeWithText(text(R.string.goal_estimate, 0)).assertDoesNotExist()

        runBlocking { repository.saveGoal(SavingsGoal(Money(100_000L, "USD"), Money(125_000L, "USD"))) }
        awaitText(R.string.goal_reached)
        val reached = text(R.string.goal_progress, "1250.00 USD", "1000.00 USD")
        ui.onNodeWithContentDescription(reached, substring = true).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(text(R.string.goal_estimate, 0)).assertDoesNotExist()
    }

    @Test fun homeRequestsRateForHistoricalCurrencyAndRecalculatesOverallBalance() {
        onboard()
        val profile = runBlocking { repository.observeProfile().first() }!!
        runBlocking {
            repository.saveTransaction(FinanceTransaction(UUID.randomUUID().toString(), profile.name,
                TransactionType.INCOME, LocalDate.now().minusMonths(2), Money(10000L, "EUR"), null))
            repository.saveTransaction(FinanceTransaction(UUID.randomUUID().toString(), profile.name,
                TransactionType.EXPENSE, LocalDate.now(), Money(2500L, "USD"), "groceries"))
        }
        awaitText(R.string.exchange_rate_title)
        ui.onNode(hasText(text(R.string.exchange_rate_label, "EUR", "USD")) and hasSetTextAction()).performTextReplacement("2")
        ui.onNodeWithText(text(R.string.exchange_rate_save)).performClick()
        awaitLiteral("+175.00\u00a0USD")
        awaitLiteral("−25.00\u00a0USD")
        awaitText(R.string.home_total_rate_hint)
    }

    @Test fun homeShowsMonthlyAndOverallBalanceForPersonalHistory() {
        onboard()
        val profile = runBlocking { repository.observeProfile().first() }!!
        runBlocking {
            repository.saveTransaction(FinanceTransaction(UUID.randomUUID().toString(), profile.name,
                TransactionType.INCOME, LocalDate.now().minusMonths(2), Money(10000L, "USD"), null))
            repository.saveTransaction(FinanceTransaction(UUID.randomUUID().toString(), profile.name,
                TransactionType.EXPENSE, LocalDate.now(), Money(2500L, "USD"), "groceries"))
        }
        awaitText(R.string.home_total_balance)
        awaitLiteral("+75.00\u00a0USD")
        awaitLiteral("−25.00\u00a0USD")
        ui.onNodeWithText(text(R.string.home_add_expense)).assertIsDisplayed()
        ui.onNodeWithText(text(R.string.home_add_income)).assertIsDisplayed()
    }

    @Test fun calculatorAppliesToIncomeAndCancellationPreservesExpenseAmount() {
        onboard()
        click(R.string.home_add_income)
        awaitText(R.string.operation_amount)
        ui.onNodeWithContentDescription(text(R.string.calculator_open)).performClick()
        listOf("8", "0", "+", "4", "5").forEach { ui.onNodeWithText(it).performClick() }
        ui.onNodeWithText("=").performClick()
        ui.onNodeWithText("125.00").assertIsDisplayed()
        ui.onNodeWithText(text(R.string.calculator_apply)).performClick()
        ui.onNodeWithText("125.00").assertIsDisplayed()
        click(R.string.operation_cancel)
        click(R.string.home_add_expense)
        fill(R.string.operation_amount, "10")
        ui.onNodeWithContentDescription(text(R.string.calculator_open)).performClick()
        ui.onNodeWithText("C").performClick()
        ui.onNode(hasText(text(R.string.operation_cancel)) and hasAnyAncestor(isDialog())).performClick()
        ui.onNodeWithText("10").assertIsDisplayed()
        ui.onNodeWithContentDescription(text(R.string.calculator_open)).performClick()
        ui.onNodeWithText("C").performClick()
        listOf("4", "+", "5").forEach { ui.onNodeWithText(it).performClick() }
        ui.onNodeWithText("=").performClick()
        ui.onNodeWithText(text(R.string.calculator_apply)).performClick()
        ui.onNodeWithText("9.00").assertIsDisplayed()
        click(R.string.operation_select_category)
        val category = runBlocking { repository.observeCategories().first() }.first()
        val profile = runBlocking { repository.observeProfile().first() }!!
        ui.onNodeWithText(if (profile.languageTag == "ru") category.nameRu!! else category.nameEn!!).performClick()
        saveTransaction()
        val saved = runBlocking { repository.observeTransactions(null).first() }.single()
        assertEquals(TransactionType.EXPENSE, saved.type)
        assertEquals(900L, saved.money.minorUnits)
    }

    @Test fun reportScreenShowsFirstDateInHintAndInvalidRangeMessage() {
        onboard()
        val profile = runBlocking { repository.observeProfile().first() }!!
        val first = LocalDate.now().minusMonths(2).withDayOfMonth(15)
        val format = java.time.format.DateTimeFormatter.ofPattern("dd-MM-uuuu")
        runBlocking {
            repository.saveTransaction(FinanceTransaction(UUID.randomUUID().toString(), profile.name,
                TransactionType.INCOME, first, Money(10000L, "USD"), null))
        }
        navigate(R.string.navigation_reports)
        awaitReportControl("report_period_toggle").performClick()
        val available = text(R.string.reports_first_transaction, first.format(format))
        awaitLiteral(available)
        fill(R.string.reports_from, first.minusDays(1).format(format))
        click(R.string.reports_apply)
        val error = text(R.string.reports_error_before_first, first.format(format))
        awaitLiteral(error)
    }

    @Test fun reportScreenShowsPairedPeriodColumnsAndCategoryShares() {
        onboard()
        val profile = runBlocking { repository.observeProfile().first() }!!
        val categories = runBlocking { repository.observeCategories().first() }.take(2)
        val start = LocalDate.now().withDayOfMonth(1)
        runBlocking {
            listOf(
                Triple(start, TransactionType.INCOME, 200_000L),
                Triple(start.minusDays(1), TransactionType.INCOME, 100_000L),
                Triple(start.minusDays(1), TransactionType.EXPENSE, 10_000L),
            ).forEach { (date, type, amount) ->
                repository.saveTransaction(FinanceTransaction(UUID.randomUUID().toString(), profile.name,
                    type, date, Money(amount, "USD"), if (type == TransactionType.EXPENSE) categories[0].id else null))
            }
            categories.forEachIndexed { index, category ->
                repository.saveTransaction(FinanceTransaction(UUID.randomUUID().toString(), profile.name,
                    TransactionType.EXPENSE, start, Money(if (index == 0) 30_000L else 10_000L, "USD"), category.id))
            }
        }
        navigate(R.string.navigation_reports)
        awaitReportControl("report_period_toggle").performClick()
        // Apply an explicit range so this test does not depend on initial effect timing.
        fill(R.string.reports_to, LocalDate.now().plusDays(1)
            .format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-uuuu")))
        click(R.string.reports_apply)
        awaitText(R.string.reports_comparison)
        listOf(
            Triple(R.string.chart_income, R.string.chart_selected_period, "2,000.00"),
            Triple(R.string.chart_income, R.string.chart_previous_period, "1,000.00"),
            Triple(R.string.chart_expense, R.string.chart_selected_period, "400.00"),
            Triple(R.string.chart_expense, R.string.chart_previous_period, "100.00"),
        ).forEach { (metric, period, amount) ->
            ui.onNodeWithContentDescription(text(R.string.chart_value_description, text(metric), text(period), amount))
                .performScrollTo().assertIsDisplayed()
        }
        val percent = java.text.NumberFormat.getPercentInstance(app.resources.configuration.locales[0])
        categories.forEachIndexed { index, category ->
            val name = if (profile.languageTag == "ru") category.nameRu!! else category.nameEn!!
            val amount = if (index == 0) "300.00" else "100.00"
            val share = text(R.string.chart_category_share, percent.format(if (index == 0) 0.75 else 0.25))
            ui.onNodeWithContentDescription(text(R.string.chart_category_description, name, amount, share))
                .performScrollTo().assertIsDisplayed()
        }
    }

    @Test fun emptyProfileReportInitializesWithoutApplyingPeriod() {
        onboard()
        navigate(R.string.navigation_reports)
        awaitText(R.string.reports_no_expenses)
        ui.onNodeWithText(text(R.string.reports_no_expenses)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithContentDescription(text(R.string.chart_category_breakdown)).assertDoesNotExist()
        ui.onNodeWithContentDescription(text(R.string.chart_income_expense_comparison)).assertDoesNotExist()
        awaitReportControl("report_export_menu").performClick()
        button(R.string.reports_export_csv).assertIsEnabled()
    }

    @Test fun reportWithoutExpensesKeepsEmptyCategoryState() {
        onboard()
        val profile = runBlocking { repository.observeProfile().first() }!!
        runBlocking {
            repository.saveTransaction(FinanceTransaction(UUID.randomUUID().toString(), profile.name,
                TransactionType.INCOME, LocalDate.now(), Money(10_000L, "USD"), null))
        }
        navigate(R.string.navigation_reports)
        awaitText(R.string.reports_no_expenses)
        ui.onNodeWithText(text(R.string.reports_no_expenses)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithContentDescription(text(R.string.chart_category_breakdown)).assertDoesNotExist()
    }

    @Test fun reportWithMissingRatesHidesChartsAndKeepsRatePrompt() {
        onboard()
        val profile = runBlocking { repository.observeProfile().first() }!!
        runBlocking {
            repository.saveTransaction(FinanceTransaction(UUID.randomUUID().toString(), profile.name,
                TransactionType.INCOME, LocalDate.now(), Money(10_000L, "EUR"), null))
        }
        navigate(R.string.navigation_reports)
        awaitText(R.string.exchange_rate_title)
        ui.onNodeWithContentDescription(text(R.string.chart_income_expense_comparison)).assertDoesNotExist()
        ui.onNodeWithContentDescription(text(R.string.chart_category_breakdown)).assertDoesNotExist()
        click(R.string.operation_cancel)
        awaitLiteral(text(R.string.reports_need_rates, "EUR"))
        ui.onNodeWithText(text(R.string.reports_need_rates, "EUR")).performScrollTo().assertIsDisplayed()
    }

    @Test fun reportExportLaunchesCreateDocumentAndCancelReturnsToReport() {
        onboard()
        navigate(R.string.navigation_reports)
        awaitReportControl("report_export_menu").performClick()
        launchPickerAndCancel(R.string.reports_export_csv, Intent.ACTION_CREATE_DOCUMENT) { intent ->
            assertEquals("text/csv", intent.type)
            assertTrue(intent.getStringExtra(Intent.EXTRA_TITLE)!!.endsWith(".csv"))
        }
        awaitReportControl("report_export_menu")
    }

    @Test fun familyImportLaunchesOpenDocumentAndCancelKeepsEmptyState() {
        onboard()
        navigate(R.string.navigation_more)
        click(R.string.family_open)
        awaitText(R.string.family_no_records)
        launchPickerAndCancel(R.string.family_import, Intent.ACTION_OPEN_DOCUMENT) { intent ->
            assertTrue(intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)!!.contains("text/csv"))
        }
        awaitText(R.string.family_no_records)
        assertTrue(runBlocking { repository.observeTransactions(null).first() }.isEmpty())
    }

    @Test fun reportExportWritesAValidCsvToTheSelectedDocument() {
        onboard()
        val profile = runBlocking { repository.observeProfile().first() }!!
        val groceries = runBlocking { repository.observeCategories().first() }.first { it.id == "groceries" }
        val today = LocalDate.now()
        val income = FinanceTransaction(
            id = UUID.randomUUID().toString(), owner = profile.name, type = TransactionType.INCOME,
            date = today, money = Money(125_000, "USD"), categoryId = null,
            comment = "Salary, \"bonus\"\n😀",
        )
        val expense = FinanceTransaction(
            id = UUID.randomUUID().toString(), owner = profile.name, type = TransactionType.EXPENSE,
            date = today, money = Money(1_730, "USD"), categoryId = groceries.id,
        )
        runBlocking {
            repository.saveTransaction(income)
            repository.saveTransaction(expense)
        }

        navigate(R.string.navigation_reports)
        awaitReportControl("report_export_menu").performClick()
        val destination = createTemporaryCsv("report", ByteArray(0))
        launchPickerAndReturnUri(R.string.reports_export_csv, Intent.ACTION_CREATE_DOCUMENT, destination) { intent ->
            assertEquals("text/csv", intent.type)
            assertTrue(intent.getStringExtra(Intent.EXTRA_TITLE)!!.endsWith(".csv"))
        }
        awaitText(R.string.reports_export_success)

        val exported = app.contentResolver.openInputStream(destination)!!.use { it.readBytes() }
        val decoded = FinanceCsvCodec.decode(exported)
        assertTrue(decoded.errors.toString(), decoded.errors.isEmpty())
        assertEquals(2, decoded.records.size)
        val exportedIncome = decoded.records.single { it.type == TransactionType.INCOME }
        val exportedExpense = decoded.records.single { it.type == TransactionType.EXPENSE }
        assertEquals(profile.name, exportedIncome.owner)
        assertEquals(today, exportedIncome.date)
        assertEquals(Money(125_000, "USD"), exportedIncome.amount)
        assertEquals(income.comment, exportedIncome.comment)
        val familyImporter = com.personalfinance.tracker.data.csv.FamilyImportManager(app.container.familyRepository) { exported }
        val preview = familyImporter.previewBytes(exported)
        assertEquals(2, runBlocking { familyImporter.import(preview, "USD", emptyMap()) }.addedCount)
        assertEquals(2, runBlocking { familyImporter.import(preview, "USD", emptyMap()) }.duplicateCount)
        val imported = runBlocking { app.container.familyRepository.observeFamilyTransactions(PeriodRange(today, today.plusDays(1))).first() }
        assertEquals(income.comment, imported.single { it.id == income.id }.comment)
        val backupManager = com.personalfinance.tracker.data.csv.PersonalBackupManager(repository, { exported }, { _, _ -> })
        runBlocking {
            repository.deleteTransaction(income.id)
            assertEquals(1, backupManager.restoreBytes(exported).addedCount)
            assertEquals(2, backupManager.restoreBytes(exported).duplicateCount)
        }
        assertEquals(income.comment, runBlocking { repository.observeTransactions(null).first().single { it.id == income.id }.comment })
        assertEquals(today, exportedExpense.date)
        assertEquals(Money(1_730, "USD"), exportedExpense.amount)
        assertEquals(
            if (profile.languageTag == "ru") groceries.nameRu else groceries.nameEn,
            exportedExpense.categoryName,
        )
    }

    @Test fun familyThreeMonthCsvUsesRealSystemDocumentPicker() {
        assumeTrue(android.os.Build.HARDWARE in listOf("ranchu", "goldfish"))
        onboard()
        val csv = instrumentation.context.assets.open("fixtures-120/person-3.csv").use { it.readBytes() }
        val source = createTemporaryCsv("real-picker-family", csv)
        val name = app.contentResolver.query(source, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)!!.use {
            check(it.moveToFirst()); it.getString(0)
        }
        navigate(R.string.navigation_more)
        click(R.string.family_open)
        awaitText(R.string.family_no_records)
        click(R.string.family_import)
        if (clickSystemDocumentNode(listOf(name, "FinanceTrackerTests")) != name) clickSystemDocumentNode(listOf(name))
        awaitLiteral(text(R.string.family_import_done, 420, 0))
        val range = PeriodRange(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 10, 1))
        assertEquals(420, runBlocking { app.container.familyRepository.observeFamilyTransactions(range).first() }.size)
    }

    @Test fun cancelBackupPasswordDoesNotLaunchCreateDocument() {
        onboard()
        navigate(R.string.navigation_more)
        ui.onNodeWithTag("open_BACKUP").performScrollTo().performClick()
        val launched = java.util.concurrent.atomic.AtomicBoolean(false)
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action == Intent.ACTION_CREATE_DOCUMENT) {
                    launched.set(true)
                    return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
                }
                return null
            }
        }
        instrumentation.addMonitor(monitor)
        try {
            click(R.string.full_backup_export)
            awaitText(R.string.full_backup_password_create)
            assertFalse(launched.get())
            ui.onNode(hasText(text(R.string.operation_cancel)) and hasAnyAncestor(androidx.compose.ui.test.isDialog())).performClick()
            ui.waitForIdle()
            assertFalse(launched.get())
        } finally { instrumentation.removeMonitor(monitor) }
    }

    @Test fun cancelBackupFilePickerClearsPasswordBeforeRetry() {
        onboard()
        navigate(R.string.navigation_more)
        ui.onNodeWithTag("open_BACKUP").performScrollTo().performClick()
        val launched = java.util.concurrent.atomic.AtomicBoolean(false)
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action == Intent.ACTION_CREATE_DOCUMENT) {
                    launched.set(true)
                    return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
                }
                return null
            }
        }
        instrumentation.addMonitor(monitor)
        try {
            click(R.string.full_backup_export)
            enterBackupPassword(export = true)
            ui.waitUntil(10_000) { launched.get() }
            click(R.string.full_backup_export)
            awaitText(R.string.full_backup_password_create)
            ui.onNode(hasText(text(android.R.string.ok)) and hasAnyAncestor(androidx.compose.ui.test.isDialog())).assertIsNotEnabled()
            ui.onNode(hasText(text(R.string.operation_cancel)) and hasAnyAncestor(androidx.compose.ui.test.isDialog())).performClick()
        } finally { instrumentation.removeMonitor(monitor) }
    }

    @Test fun fullBackupUsesRealSystemDocumentPicker() {
        assumeTrue(android.os.Build.HARDWARE in listOf("ranchu", "goldfish"))
        onboard()
        val original = FinanceTransaction(
            id = UUID.randomUUID().toString(), owner = "Acceptance User", type = TransactionType.INCOME,
            date = LocalDate.of(2026, 8, 12), money = Money(32100, "USD"), categoryId = null,
        )
        runBlocking { repository.saveTransaction(original) }
        navigate(R.string.navigation_more)
        ui.onNodeWithTag("open_BACKUP").performScrollTo().performClick()
        val backupName = "finance-test-${UUID.randomUUID()}.ftb"
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action == Intent.ACTION_CREATE_DOCUMENT) intent.putExtra(Intent.EXTRA_TITLE, backupName)
                return null
            }
        }
        instrumentation.addMonitor(monitor)
        try {
            click(R.string.full_backup_export)
            enterBackupPassword(export = true)
            clickSystemDocumentNode(listOf("Save", "SAVE", "Сохранить", "СОХРАНИТЬ"))
        } finally { instrumentation.removeMonitor(monitor) }
        awaitText(R.string.full_backup_export_done)
        runBlocking { repository.saveTransaction(original.copy(id = UUID.randomUUID().toString())) }
        click(R.string.full_backup_restore)
        clickSystemDocumentNode(listOf(backupName))
        enterBackupPassword(export = false)
        awaitText(R.string.full_backup_confirm_title)
        ui.onNode(hasText(text(R.string.full_backup_restore)) and hasAnyAncestor(androidx.compose.ui.test.isDialog())).performClick()
        awaitText(R.string.full_backup_restore_done)
        assertEquals(listOf(original.id), runBlocking { repository.observeTransactions(null).first() }.map { it.id })
    }

    private fun enterBackupPassword(export: Boolean, password: String = "test backup password") {
        awaitText(if (export) R.string.full_backup_password_create else R.string.full_backup_password_enter)
        ui.onNodeWithText(text(R.string.full_backup_password)).performTextInput(password)
        if (export) ui.onNodeWithText(text(R.string.full_backup_password_confirm)).performTextInput(password)
        ui.onNode(hasText(text(android.R.string.ok)) and hasAnyAncestor(androidx.compose.ui.test.isDialog())).performClick()
    }

    private fun clickSystemDocumentNode(labels: List<String>): String {
        var found: AccessibilityNodeInfo? = null
        fun clickableAncestor(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            var current = node
            repeat(8) {
                if (current == null) return null
                if (current!!.isClickable) return current
                current = current!!.parent
            }
            return null
        }
        try { ui.waitUntil(15_000) {
            val root = instrumentation.uiAutomation.rootInActiveWindow
            if (root == null || root.packageName == app.packageName) false else {
                found = labels.asSequence().flatMap { label ->
                    root.findAccessibilityNodeInfosByText(label).asSequence().filter { it.text?.toString() == label }
                }.firstOrNull { it.isVisibleToUser && clickableAncestor(it) != null }
                if (found == null) root.findAccessibilityNodeInfosByViewId("com.google.android.documentsui:id/dir_list")
                    .firstOrNull()?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                found != null
            }
        } } catch (error: Throwable) {
            fun describe(node: AccessibilityNodeInfo?, depth: Int = 0): String {
                if (node == null || depth > 20) return ""
                return "[${node.text}|${node.contentDescription}|${node.viewIdResourceName}|click=${node.isClickable}]" +
                    (0 until node.childCount).joinToString("") { describe(node.getChild(it), depth + 1) }
            }
            val tree = describe(instrumentation.uiAutomation.rootInActiveWindow)
            cancelSystemPicker()
            throw AssertionError("System document selection failed for $labels: $tree", error)
        }
        val node = requireNotNull(found)
        val label = node.text.toString()
        assertTrue(requireNotNull(clickableAncestor(node)).performAction(AccessibilityNodeInfo.ACTION_CLICK))
        return label
    }

    @Test fun fullBackupUiRejectsCorruptionAndRestoresOnlyAfterConfirmation() {
        onboard()
        val liveLayout = com.personalfinance.tracker.data.preferences.HomeLayoutStore(app)
        val savedLayout = liveLayout.layout.value.map {
            if (it.id == com.personalfinance.tracker.ui.home.HomeBlock.EXPENSES) it.copy(visible = false) else it
        }
        liveLayout.save(savedLayout)
        val original = FinanceTransaction(
            id = UUID.randomUUID().toString(), owner = "Acceptance User", type = TransactionType.INCOME,
            date = LocalDate.of(2026, 9, 1), money = Money(12345, "USD"), categoryId = null,
        )
        runBlocking { repository.saveTransaction(original) }
        navigate(R.string.navigation_more)
        ui.onNodeWithTag("open_BACKUP").performScrollTo().performClick()
        val destination = createTemporaryCsv("full-backup", ByteArray(0))
        launchPickerAndReturnUri(R.string.full_backup_export, Intent.ACTION_CREATE_DOCUMENT, destination,
            trigger = { click(R.string.full_backup_export); enterBackupPassword(export = true) }) { intent ->
            assertEquals("application/octet-stream", intent.type)
            assertTrue(intent.getStringExtra(Intent.EXTRA_TITLE)!!.endsWith(".ftb"))
        }
        awaitText(R.string.full_backup_export_done)
        assertTrue(app.contentResolver.openInputStream(destination)!!.use { it.readBytes().isNotEmpty() })

        val encryptedBytes = app.contentResolver.openInputStream(destination)!!.use { it.readBytes() }
        val legacyBytes = com.personalfinance.tracker.data.backup.EncryptedBackup.decrypt(encryptedBytes, "test backup password".toCharArray())
        val legacy = createTemporaryCsv("legacy-backup", legacyBytes)
        val damagedBytes = encryptedBytes.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        val damagedEncrypted = createTemporaryCsv("damaged-encrypted", damagedBytes)

        val addedLater = original.copy(id = UUID.randomUUID().toString(), money = Money(500, "USD"))
        runBlocking { repository.saveTransaction(addedLater) }
        liveLayout.save(savedLayout.map {
            if (it.id == com.personalfinance.tracker.ui.home.HomeBlock.EXPENSES) it.copy(visible = true) else it
        })
        val invalid = createTemporaryCsv("invalid-backup", "damaged".toByteArray())
        launchPickerAndReturnUri(R.string.full_backup_restore, Intent.ACTION_OPEN_DOCUMENT, invalid) { }
        awaitText(R.string.full_backup_invalid)
        assertEquals(2, runBlocking { repository.observeTransactions(null).first() }.size)

        launchPickerAndReturnUri(R.string.full_backup_restore, Intent.ACTION_OPEN_DOCUMENT, legacy) { }
        awaitText(R.string.full_backup_confirm_title)
        ui.onNode(hasText(text(R.string.full_backup_restore)) and hasAnyAncestor(androidx.compose.ui.test.isDialog())).performClick()
        awaitText(R.string.full_backup_restore_done)
        assertEquals(listOf(original.id), runBlocking { repository.observeTransactions(null).first() }.map { it.id })
        runBlocking { repository.saveTransaction(addedLater) }
        launchPickerAndReturnUri(R.string.full_backup_restore, Intent.ACTION_OPEN_DOCUMENT, damagedEncrypted) { }
        enterBackupPassword(export = false)
        awaitText(R.string.full_backup_password_error)
        assertEquals(2, runBlocking { repository.observeTransactions(null).first() }.size)
        ui.onNode(hasText(text(R.string.operation_cancel)) and hasAnyAncestor(androidx.compose.ui.test.isDialog())).performClick()
        launchPickerAndReturnUri(R.string.full_backup_restore, Intent.ACTION_OPEN_DOCUMENT, destination) { }
        enterBackupPassword(export = false, password = "wrong password")
        awaitText(R.string.full_backup_password_error)
        assertEquals(2, runBlocking { repository.observeTransactions(null).first() }.size)
        enterBackupPassword(export = false)
        awaitText(R.string.full_backup_confirm_title)
        ui.onNode(hasText(text(R.string.operation_cancel)) and hasAnyAncestor(androidx.compose.ui.test.isDialog())).performClick()
        assertEquals(2, runBlocking { repository.observeTransactions(null).first() }.size)
        launchPickerAndReturnUri(R.string.full_backup_restore, Intent.ACTION_OPEN_DOCUMENT, destination) { }
        enterBackupPassword(export = false)
        awaitText(R.string.full_backup_confirm_title)
        ui.onNode(hasText(text(R.string.full_backup_restore)) and hasAnyAncestor(androidx.compose.ui.test.isDialog())).performClick()
        awaitText(R.string.full_backup_restore_done)
        assertEquals(listOf(original.id), runBlocking { repository.observeTransactions(null).first() }.map { it.id })
        ui.waitUntil(10_000) { liveLayout.layout.value == savedLayout }
        liveLayout.reset()
        liveLayout.close()
    }

    @Test fun familyThreeMonthFixtureImportsAndSkipsDuplicates() {
        onboard()
        navigate(R.string.navigation_more)
        click(R.string.family_open)
        awaitText(R.string.family_no_records)
        val csv = instrumentation.context.assets.open("fixtures-120/person-3.csv").use { it.readBytes() }
        val source = createTemporaryCsv("three-month-fixture", csv)
        launchPickerAndReturnUri(R.string.family_import, Intent.ACTION_OPEN_DOCUMENT, source) { }
        awaitLiteral(text(R.string.family_import_done, 420, 0))
        launchPickerAndReturnUri(R.string.family_import, Intent.ACTION_OPEN_DOCUMENT, source) { }
        awaitLiteral(text(R.string.family_import_done, 0, 420))
        val range = PeriodRange(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 10, 1))
        assertEquals(420, runBlocking { app.container.familyRepository.observeFamilyTransactions(range).first() }.size)
    }

    @Test fun familyCsvImportConvertsTotalsAndSkipsTheSameFileOnRepeat() {
        onboard()
        navigate(R.string.navigation_more)
        click(R.string.family_open)
        awaitText(R.string.family_no_records)
        val csv = instrumentation.context.assets.open("wife-anna-rub.csv").use { it.readBytes() }
        val source = createTemporaryCsv("wife-anna-rub", csv)

        launchPickerAndReturnUri(R.string.family_import, Intent.ACTION_OPEN_DOCUMENT, source) { intent ->
            assertTrue(intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)!!.contains("text/csv"))
        }
        awaitText(R.string.exchange_rate_title)
        fill(R.string.exchange_rate_label, "0.01", "RUB", "USD")
        click(R.string.exchange_rate_save)
        awaitLiteral(text(R.string.family_import_done, 9, 0))

        val range = PeriodRange(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 1))
        var imported = runBlocking { app.container.familyRepository.observeFamilyTransactions(range).first() }
        assertEquals(9, imported.size)
        assertTrue(imported.all { it.owner == "Анна Иванова" })
        assertTrue(imported.all { it.importBaseCurrency == "USD" && it.importRate == BigDecimal("0.01") })
        val totals = FamilyReportCalculator.calculate(imported, "USD", emptyMap())
        assertEquals(83_500L, totals.incomeMinorUnits)
        assertEquals(48_700L, totals.expensesMinorUnits)

        launchPickerAndReturnUri(R.string.family_import, Intent.ACTION_OPEN_DOCUMENT, source) { intent ->
            assertTrue(intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)!!.contains("text/csv"))
        }
        awaitText(R.string.exchange_rate_title)
        fill(R.string.exchange_rate_label, "0.01", "RUB", "USD")
        click(R.string.exchange_rate_save)
        awaitLiteral(text(R.string.family_import_done, 0, 9))
        imported = runBlocking { app.container.familyRepository.observeFamilyTransactions(range).first() }
        assertEquals(9, imported.size)
    }

    @Test fun familyReportShowsPerMemberComparisonAndCategoryShares() {
        onboard()
        navigate(R.string.navigation_more)
        click(R.string.family_open)
        awaitText(R.string.family_no_records)
        val owner = "Family Member"
        val longCategory = "Education and professional development for the whole family"
        val csv = FinanceCsvCodec.encode(listOf(
            FinanceTransaction(UUID.randomUUID().toString(), owner, TransactionType.INCOME,
                LocalDate.now(), Money(100_000L, "EUR"), null),
            FinanceTransaction(UUID.randomUUID().toString(), owner, TransactionType.EXPENSE,
                LocalDate.now(), Money(30_000L, "EUR"), "food"),
            FinanceTransaction(UUID.randomUUID().toString(), owner, TransactionType.EXPENSE,
                LocalDate.now(), Money(10_000L, "EUR"), "education"),
        ), owner, mapOf("food" to "Groceries", "education" to longCategory))
        val source = createTemporaryCsv("family-chart", csv)
        launchPickerAndReturnUri(R.string.family_import, Intent.ACTION_OPEN_DOCUMENT, source) { }
        awaitText(R.string.exchange_rate_title)
        fill(R.string.exchange_rate_label, "2", "EUR", "USD")
        click(R.string.exchange_rate_save)
        awaitLiteral(text(R.string.family_import_done, 3, 0))
        ui.onNodeWithText(owner).performScrollTo().assertIsDisplayed()
        listOf(R.string.chart_income to "2,000.00", R.string.chart_expense to "800.00").forEach { (metric, amount) ->
            ui.onNodeWithContentDescription(text(R.string.chart_value_description, text(metric), owner, amount))
                .performScrollTo().assertIsDisplayed()
        }
        val percent = java.text.NumberFormat.getPercentInstance(app.resources.configuration.locales[0])
        listOf(Triple("Groceries", "600.00", 0.75), Triple(longCategory, "200.00", 0.25)).forEach { (name, amount, fraction) ->
            val share = text(R.string.chart_category_share, percent.format(fraction))
            ui.onNodeWithContentDescription(text(R.string.chart_category_description, name, amount, share))
                .performScrollTo().assertIsDisplayed()
        }
        val personalId = UUID.randomUUID().toString()
        runBlocking {
            repository.saveTransaction(FinanceTransaction(personalId, "Acceptance User", TransactionType.INCOME,
                LocalDate.now(), Money(12_300L, "USD"), null, "Personal must remain"))
        }
        click(R.string.family_clear_member)
        awaitText(R.string.family_clear_title)
        click(R.string.operation_cancel)
        assertEquals(3, runBlocking { app.container.familyRepository.observeFamilyTransactions(
            PeriodRange(LocalDate.now().withDayOfMonth(1), LocalDate.now().plusDays(1))).first() }.size)
        click(R.string.family_clear_member)
        click(R.string.family_clear_confirm)
        ui.waitUntil(10_000) { runBlocking { app.container.familyRepository.observeFamilyTransactions(
            PeriodRange(LocalDate.now().withDayOfMonth(1), LocalDate.now().plusDays(1))).first().isEmpty() } }
        awaitLiteral("123.00\u00a0USD")
        val remainingPersonal = runBlocking { repository.observeTransactions(null).first() }
        assertEquals(listOf(personalId), remainingPersonal.map { it.id })
        assertEquals("Personal must remain", remainingPersonal.single().comment)
    }

    @Test fun familyWithForeignPersonalRecordsHidesChartsUntilRatesProvided() {
        onboard()
        val profile = runBlocking { repository.observeProfile().first() }!!
        runBlocking {
            repository.saveTransaction(FinanceTransaction(UUID.randomUUID().toString(), profile.name,
                TransactionType.INCOME, LocalDate.now(), Money(10_000L, "EUR"), null))
        }
        navigate(R.string.navigation_more)
        click(R.string.family_open)
        awaitLiteral(text(R.string.family_need_rates, "EUR", "USD"))
        ui.onNodeWithContentDescription(text(R.string.chart_income_expense_comparison)).assertDoesNotExist()
        ui.onNodeWithContentDescription(text(R.string.chart_category_breakdown)).assertDoesNotExist()
        click(R.string.exchange_rate_open)
        awaitText(R.string.exchange_rate_title)
        fill(R.string.exchange_rate_label, "2", "EUR", "USD")
        click(R.string.exchange_rate_save)
        ui.waitUntil(10_000) { ui.onAllNodesWithText(text(R.string.exchange_rate_title)).fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty() }
        ui.onNodeWithContentDescription(text(R.string.chart_income_expense_comparison)).performScrollTo()
        ui.onNodeWithContentDescription(text(R.string.chart_value_description, text(R.string.chart_income), profile.name, "200.00"))
            .performScrollTo().assertIsDisplayed()
    }

    private fun onboard() {
        fill(R.string.profile_name, "Acceptance User")
        // The soft keyboard can still be resizing the window after hideSoftInputFromWindow.
        // Wait for dismissal before clicking the centered Continue button.
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        button(R.string.welcome_continue).performScrollTo().assertIsEnabled().assertIsDisplayed().performClick()
        awaitText(R.string.home_balance)
    }

    private fun navigate(@StringRes destination: Int) {
        val label = text(destination)
        ui.waitUntil(10_000) {
            ui.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNode(hasText(label) and hasClickAction()).performClick().assertIsSelected()
    }

    private fun text(@StringRes resource: Int, vararg args: Any): String {
        var value = ""
        scenario!!.onActivity { value = it.getString(resource, *args) }
        return value
    }

    private fun button(@StringRes resource: Int) = ui.onNode(hasText(text(resource)) and hasClickAction())

    private fun click(@StringRes resource: Int) {
        val matcher = hasText(text(resource)) and hasClickAction()
        if (ui.onAllNodes(matcher and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) {
            ui.onNode(matcher).performScrollTo()
        }
        ui.onNode(matcher).performClick()
    }

    private fun fill(@StringRes resource: Int, value: String, vararg args: Any) {
        val matcher = hasText(text(resource, *args)) and hasSetTextAction()
        if (ui.onAllNodes(matcher and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) {
            ui.onNode(matcher).performScrollTo()
        }
        ui.onNode(matcher).performTextReplacement(value)
        scenario!!.onActivity { activity ->
            val keyboard = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            keyboard.hideSoftInputFromWindow(activity.window.decorView.windowToken, 0)
        }
        ui.waitForIdle()
    }

    private fun awaitTransactionForm(@StringRes title: Int) {
        awaitText(title)
        // Save becomes enabled only after the asynchronous draft load has finished.
        // Entering text before that point allows the loaded draft to overwrite it.
        val saveLabel = text(R.string.operation_save)
        ui.waitUntil(10_000) {
            ui.onAllNodes(hasText(saveLabel) and androidx.compose.ui.test.isEnabled())
                .fetchSemanticsNodes().isNotEmpty()
        }
        button(R.string.operation_save).assertIsEnabled()
    }

    private fun saveTransaction() {
        button(R.string.operation_save).assertIsEnabled().performClick()
        ui.waitUntil(10_000) {
            ui.onAllNodesWithText(text(R.string.operation_save)).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun awaitText(@StringRes resource: Int) = awaitLiteral(text(resource))

    private fun awaitReportControl(tag: String): androidx.compose.ui.test.SemanticsNodeInteraction {
        val matcher = hasTestTag(tag) and androidx.compose.ui.test.isEnabled()
        ui.waitUntil(15_000) { ui.onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        return ui.onNode(matcher).performScrollTo().assertIsDisplayed()
    }

    private fun awaitLiteral(value: String) {
        try { ui.waitUntil(10_000) { ui.onAllNodesWithText(value).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() } }
        catch (error: Throwable) {
            fun describe(node: AccessibilityNodeInfo?, depth: Int = 0): String {
                if (node == null || depth > 20) return ""
                return "[${node.text}|${node.contentDescription}|${node.viewIdResourceName}|click=${node.isClickable}]" +
                    (0 until node.childCount).joinToString("") { describe(node.getChild(it), depth + 1) }
            }
            val tree = describe(instrumentation.uiAutomation.rootInActiveWindow)
            throw AssertionError("Awaited $value; current window: $tree", error)
        }
    }

    private fun awaitProfile(language: String, currency: String) {
        ui.waitUntil(10_000) {
            val profile = runBlocking { repository.observeProfile().first() }
            var activeLanguage: String? = null
            scenario!!.onActivity { activeLanguage = it.resources.configuration.locales[0].language }
            profile?.languageTag == language && profile.baseCurrency == currency && activeLanguage == language
        }
    }

    /** Observe the actual outgoing intent and external window, then cancel the system picker. */
    private fun launchPickerAndCancel(
        @StringRes action: Int,
        expectedAction: String,
        assertContract: (Intent) -> Unit,
    ) {
        val probe = Intent(expectedAction).addCategory(Intent.CATEGORY_OPENABLE).setType(
            if (expectedAction == Intent.ACTION_CREATE_DOCUMENT) "text/csv" else "*/*",
        )
        assumeTrue("This device has no system document picker", probe.resolveActivity(app.packageManager) != null)
        val captured = AtomicReference<Intent>()
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action == expectedAction) captured.set(Intent(intent))
                return null // Let Android open the real system picker.
            }
        }
        instrumentation.addMonitor(monitor)
        try {
            click(action)
            ui.waitUntil(10_000) { captured.get() != null }
            val intent = captured.get()
            assertNotNull(intent)
            assertTrue("Captured intent did not include OPENABLE: action=${intent.action}, type=${intent.type}, categories=${intent.categories}", intent.hasCategory(Intent.CATEGORY_OPENABLE))
            assertContract(intent)
            ui.waitUntil(10_000) {
                val root = instrumentation.uiAutomation.rootInActiveWindow
                root != null && root.packageName != app.packageName
            }
            cancelSystemPicker()
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

    private fun cancelSystemPicker() {
        var lastBack = 0L
        ui.waitUntil(15_000) {
            val owner = instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString()
            if (owner == app.packageName) true else {
                val now = android.os.SystemClock.elapsedRealtime()
                if (owner?.contains("documentsui") == true && now - lastBack >= 1_000) {
                    assertTrue(instrumentation.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
                    lastBack = now
                }
                false
            }
        }
    }

    private fun launchPickerAndReturnUri(
        @StringRes action: Int,
        expectedAction: String,
        selectedUri: Uri,
        trigger: (() -> Unit)? = null,
        assertContract: (Intent) -> Unit,
    ) {
        val captured = AtomicReference<Intent>()
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action != expectedAction) return null
                captured.set(Intent(intent))
                val result = Intent().setData(selectedUri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                return Instrumentation.ActivityResult(Activity.RESULT_OK, result)
            }
        }
        instrumentation.addMonitor(monitor)
        try {
            if (trigger != null) trigger() else click(action)
            ui.waitUntil(10_000) { captured.get() != null }
            val intent = captured.get()
            assertContract(intent)
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

    private fun createTemporaryCsv(name: String, contents: ByteArray): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "finance-test-$name-${UUID.randomUUID()}.csv")
            put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/FinanceTrackerTests")
        }
        val uri = requireNotNull(app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
        app.contentResolver.openOutputStream(uri, "w")!!.use { it.write(contents) }
        temporaryCsvUris += uri
        return uri
    }
}
