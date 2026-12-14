package com.personalfinance.tracker

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.personalfinance.tracker.domain.model.*
import com.personalfinance.tracker.domain.money.Money
import com.personalfinance.tracker.ui.common.moneyText
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class OperationsSelectionTest {
 @get:Rule val ui = createEmptyComposeRule()
 private val app get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FinanceApplication
 private var scenario: ActivityScenario<MainActivity>? = null
 private var prepared = false
 @Before fun prepare() {
  Assume.assumeTrue(android.os.Build.HARDWARE in listOf("ranchu", "goldfish"))
  prepared = true
  runBlocking { app.appLock.recoverAfterDeviceCredential(app.appLock.generation) }
  app.container.database.clearAllTables()
  app.operationsTabStore.select(TransactionType.EXPENSE)
  runBlocking {
   app.container.financeRepository.saveProfile(UserProfile("Operations Demo", "en", "USD", true))
   app.container.financeRepository.saveCategory(Category("groceries", "Продукты", "Groceries", false, iconKey = "groceries"))
  }
  scenario = ActivityScenario.launch(MainActivity::class.java)
  waitText(R.string.navigation_operations)
 }
 @After fun cleanup() {
  if (!prepared) return
  scenario?.close()
  app.operationsTabStore.select(TransactionType.EXPENSE)
  app.container.database.clearAllTables()
 }
 private fun waitText(id: Int) {
  ui.waitUntil(10000) { ui.onAllNodesWithText(app.getString(id)).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
 }
 private fun tab(id: Int) = ui.onNode(hasText(app.getString(id)) and SemanticsMatcher.expectValue(
  androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab,
 ))
 private fun click(id: Int) {
  if (id == R.string.operation_income || id == R.string.operation_expenses) tab(id).performClick()
  else ui.onNodeWithText(app.getString(id)).performClick()
 }
 private fun selected(id: Int) { tab(id).assertIsSelected() }
 @Test fun tabsFillEqualWidthAndSelectionSurvivesNavigationAndRecreation() {
  click(R.string.navigation_operations)
  val expense = ui.onNodeWithText(app.getString(R.string.operation_expenses)).fetchSemanticsNode().boundsInRoot
  val income = ui.onNodeWithText(app.getString(R.string.operation_income)).fetchSemanticsNode().boundsInRoot
  assertEquals(expense.width, income.width, 1f)
  val root = ui.onRoot().fetchSemanticsNode().boundsInRoot
  assertTrue("Tabs span available row", income.right > root.right * .9f)
  click(R.string.operation_income)
  click(R.string.navigation_home)
  click(R.string.navigation_operations)
  selected(R.string.operation_income)
  scenario!!.recreate()
  waitText(R.string.navigation_operations)
  if (ui.onAllNodesWithText(app.getString(R.string.operation_month_total)).fetchSemanticsNodes().isEmpty()) click(R.string.navigation_operations)
  selected(R.string.operation_income)
 }
 @Test fun homeSavesSelectTheirTypeAndCancelPreservesSelection() {
  click(R.string.navigation_operations)
  click(R.string.operation_expenses)
  click(R.string.navigation_home)
  click(R.string.home_add_income)
  waitText(R.string.operation_amount)
  ui.onNodeWithText(app.getString(R.string.operation_cancel)).performScrollTo().performClick()
  click(R.string.navigation_operations)
  selected(R.string.operation_expenses)
  click(R.string.navigation_home)
  saveFromHome(R.string.home_add_income, "10")
  click(R.string.navigation_operations)
  selected(R.string.operation_income)
  click(R.string.navigation_home)
  saveFromHome(R.string.home_add_expense, "3", expense = true)
  click(R.string.navigation_operations)
  selected(R.string.operation_expenses)
  assertEquals(2, runBlocking { app.container.financeRepository.observeTransactions(null).first().size })
 }
 @Test fun operationsAddEditAndCancelRetainCorrectType() {
  click(R.string.navigation_operations)
  for (income in listOf(true, false)) {
   val tab = if (income) R.string.operation_income else R.string.operation_expenses
   click(tab)
   ui.onNodeWithTag("operation_add_button").performClick()
   saveForm("12", !income)
   selected(tab)
   editRecord(income)
   waitText(R.string.operation_amount)
   ui.onNodeWithText(app.getString(R.string.operation_amount)).performTextReplacement("14")
   ui.onNodeWithText(app.getString(R.string.operation_save)).performScrollTo().performClick()
   waitText(R.string.operation_month_total)
   selected(tab)
   editRecord(income)
   ui.onNodeWithText(app.getString(R.string.operation_cancel)).performScrollTo().performClick()
   selected(tab)
  }
  assertTrue(runBlocking { app.container.financeRepository.observeTransactions(null).first().all { it.money.minorUnits == 1400L } })
 }
 @Test fun systemBackFromHomeIncomeAndExpenseKeepsPreviousSelectionAndRecords() {
  for (income in listOf(true, false)) {
   val previousTab = if (income) R.string.operation_expenses else R.string.operation_income
   click(R.string.navigation_operations)
   click(previousTab)
   val before = records()
   click(R.string.navigation_home)
   click(if (income) R.string.home_add_income else R.string.home_add_expense)
   waitText(R.string.operation_amount)
   ui.onNodeWithText(app.getString(R.string.operation_amount)).performTextInput("93")
   systemBackFromForm()
   waitText(R.string.navigation_operations)
   click(R.string.navigation_operations)
   selected(previousTab)
   assertEquals(before, records())
   click(R.string.navigation_home)
  }
 }
 @Test fun systemBackFromOperationsAddAndEditKeepsPreviousSelectionAndRecords() {
  click(R.string.navigation_operations)
  for (income in listOf(true, false)) {
   val tab = if (income) R.string.operation_income else R.string.operation_expenses
   click(tab)
   ui.onNodeWithTag("operation_add_button").performClick()
   saveForm("12", !income)
   val before = records()
   ui.onNodeWithTag("operation_add_button").performClick()
   waitText(R.string.operation_amount)
   ui.onNodeWithText(app.getString(R.string.operation_amount)).performTextInput("93")
   systemBackFromForm()
   waitText(R.string.operation_month_total)
   selected(tab)
   assertEquals(before, records())
   editRecord(income)
   waitText(R.string.operation_amount)
   ui.onNodeWithText(app.getString(R.string.operation_amount)).performTextReplacement("94")
   systemBackFromForm()
   waitText(R.string.operation_month_total)
   selected(tab)
   assertEquals(before, records())
  }
 }
 @Test fun missingCategoryStaysInTheFormAndFocusesTheSelector() {
  click(R.string.navigation_operations)
  ui.onNodeWithTag("operation_add_button").assertTextContains(app.getString(R.string.home_add_expense)).performClick()
  waitText(R.string.operation_amount)
  ui.onNodeWithTag("transaction_amount").performTextInput("12")
  ui.onNodeWithTag("transaction_save").performScrollTo().performClick()
  ui.onNodeWithTag("expense_category").assertIsFocused().assert(
   SemanticsMatcher.expectValue(
    androidx.compose.ui.semantics.SemanticsProperties.Error,
    app.getString(R.string.operation_error_category),
   ),
  )
  assertTrue(records().isEmpty())
  ui.onNodeWithTag("expense_category").performScrollTo().performClick()
  ui.onNodeWithText("Groceries").performClick()
  ui.onNodeWithTag("transaction_save").performScrollTo().performClick()
  waitText(R.string.operation_month_total)
  assertEquals("groceries", records().single().categoryId)
 }

 @Test fun daySubtotalsShowEachCurrencyAndFollowSearch() {
  val day = LocalDate.now().withDayOfMonth(1).minusDays(1)
  val amounts = listOf(4486L, 3376L, 2266L, 1156L)
  runBlocking {
   amounts.forEachIndexed { index, amount ->
    val comment = if (index < 2) "Market purchase" else "Other purchase"
    seedExpense("byn-$index", day, amount, "BYN", comment)
   }
   seedExpense("usd", day, 861L, "USD", "Market import")
  }
  click(R.string.navigation_operations)
  waitText(R.string.operation_month_total)
  ui.onNodeWithText(moneyText(-11284, Locale.ENGLISH, "BYN", signed = true)).assertIsDisplayed()
  val usdTotal = moneyText(-861, Locale.ENGLISH, "USD", signed = true)
  assertTrue(ui.onAllNodesWithText(usdTotal).fetchSemanticsNodes().size >= 2)

  ui.onNodeWithTag("operation_search_toggle").performClick()
  ui.onNodeWithText(app.getString(R.string.operation_search)).performTextInput("market")
  androidx.test.espresso.Espresso.closeSoftKeyboard()
  ui.onNodeWithText(moneyText(-7862, Locale.ENGLISH, "BYN", signed = true)).assertExists()
  ui.onNodeWithText(moneyText(-11284, Locale.ENGLISH, "BYN", signed = true)).assertDoesNotExist()
  ui.onNodeWithText("Other purchase").assertDoesNotExist()
  ui.onNodeWithContentDescription(app.getString(R.string.operation_search_clear)).performClick()
  ui.onNodeWithText(moneyText(-11284, Locale.ENGLISH, "BYN", signed = true)).assertExists()
 }

 @Test fun searchAndScrollSurviveEditingTheLastResult() {
  val latest = LocalDate.now().withDayOfMonth(1).minusDays(1)
  runBlocking {
   for (index in 0..24) {
    seedExpense("history-$index", latest.minusDays(index.toLong()), 100L + index, "USD", "History purchase $index")
   }
   seedExpense("excluded", latest, 25L, "USD", "Unmatched")
  }
  click(R.string.navigation_operations)
  waitText(R.string.operation_month_total)
  ui.onNodeWithTag("operation_search_toggle").performClick()
  ui.onNodeWithText(app.getString(R.string.operation_search)).performTextInput("History purchase")
  androidx.test.espresso.Espresso.closeSoftKeyboard()
  val history = ui.onNodeWithTag("operation_history")
  val lastId = fixtureId("history-24")
  history.performScrollToKey("transaction:$lastId")
  ui.onNodeWithTag("operation_row_$lastId").assertIsDisplayed().performClick()
  waitText(R.string.operation_amount)
  ui.onNodeWithTag("transaction_amount").performTextReplacement("14")
  ui.onNodeWithTag("transaction_save").performScrollTo().performClick()
  ui.waitUntil(10000) {
   ui.onAllNodesWithTag("operation_row_$lastId").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
  }
  ui.onNodeWithTag("operation_row_$lastId").assertIsDisplayed()
  assertEquals(1400L, records().single { it.id == lastId }.money.minorUnits)
  history.performScrollToIndex(0)
  ui.onNodeWithText("History purchase").assertIsDisplayed()
  ui.onNodeWithText("Unmatched").assertDoesNotExist()
 }

 private fun fixtureId(key: String) = java.util.UUID.nameUUIDFromBytes(key.toByteArray()).toString()
 private suspend fun seedExpense(id: String, date: LocalDate, minorUnits: Long, currency: String, comment: String) {
  app.container.financeRepository.saveTransaction(
   FinanceTransaction(fixtureId(id), "Operations Demo", TransactionType.EXPENSE, date, Money(minorUnits, currency), "groceries", comment),
  )
 }

 private fun editRecord(income: Boolean) {
  val type = if (income) TransactionType.INCOME else TransactionType.EXPENSE
  val record = records().single { it.type == type }
  val rowTag = "operation_row_${record.id}"
  ui.waitUntil(10000) { ui.onAllNodesWithTag(rowTag).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
  ui.onNodeWithTag(rowTag).performClick()
 }

 private fun records() = runBlocking { app.container.financeRepository.observeTransactions(null).first() }
 private fun systemBackFromForm() {
  // Close the IME first: the following real BACK key must pop the form, not just its keyboard.
  androidx.test.espresso.Espresso.closeSoftKeyboard()
  InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
  ui.waitForIdle()
 }
 private fun saveFromHome(id: Int, amount: String, expense: Boolean = false) {
  click(id)
  saveForm(amount, expense)
 }
 private fun saveForm(amount: String, expense: Boolean) {
  waitText(R.string.operation_amount)
  ui.onNodeWithText(app.getString(R.string.operation_amount)).performTextInput(amount)
  if (expense) {
   ui.onNodeWithTag("expense_category").performScrollTo().performClick()
   ui.onNodeWithText("Groceries").performClick()
  }
  ui.onNodeWithText(app.getString(R.string.operation_save)).performScrollTo().performClick()
  waitText(R.string.navigation_operations)
 }
}
