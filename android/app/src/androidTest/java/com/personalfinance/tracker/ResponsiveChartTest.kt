package com.personalfinance.tracker

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.personalfinance.tracker.domain.money.Money
import com.personalfinance.tracker.domain.model.PeriodRange
import com.personalfinance.tracker.domain.summary.PeriodSummary
import com.personalfinance.tracker.ui.reports.ReportComparison
import com.personalfinance.tracker.ui.reports.ReportUiState
import java.time.LocalDate
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.personalfinance.tracker.ui.charts.*
import com.personalfinance.tracker.ui.theme.*
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ResponsiveChartTest {
    @get:Rule val ui = createComposeRule()

    private fun amount(value: Long) = com.personalfinance.tracker.ui.common.moneyText(
        value, androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
            .targetContext.resources.configuration.locales[0],
    )

    @Test fun longValuesAndRussianAndEnglishLabelsStayWithinNarrowWidth() {
        ui.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, 1.6f),
            ) {
                FinanceTheme(AppThemeRegistry.resolve(2)) {
                    val groups = listOf("Доходы", "Expenses").map { group ->
                        FinanceBarGroup(group, listOf(FinanceBar("Alexander Александров", 987654321012345, financeColors.income)))
                    }
                    FinanceCharts.GroupedColumnChart(groups, Modifier.width(200.dp).testTag("narrow_chart"))
                }
            }
        }
        val bounds = ui.onNodeWithTag("narrow_chart").fetchSemanticsNode().boundsInRoot
        listOf("Доходы", "Expenses").forEach { group ->
            val bar = ui.onNodeWithContentDescription("$group, Alexander Александров: ${amount(987654321012345)}").fetchSemanticsNode().boundsInRoot
            assertTrue("$group exceeds chart width", bar.left >= bounds.left && bar.right <= bounds.right)
            assertTrue("$group has no visible width", bar.width > 0f)
        }
    }
    @Test fun categoryLabelRemainsVisibleBesideLargeAmount() {
        ui.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, 1.6f),
            ) {
                FinanceTheme(AppThemeRegistry.resolve(11)) {
                    FinanceCharts.CategoryBreakdownBars(
                        listOf(CategoryBreakdownItem("Здоровье", 9223372036854775807L, 1f)),
                        Modifier.width(200.dp).testTag("category_chart"),
                    )
                }
            }
        }
        val label = ui.onNodeWithText("Здоровье", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("category label must retain visible width", label.width > 1f)
        val amountBounds = ui.onNodeWithText(amount(Long.MAX_VALUE), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("category amount must retain visible width", amountBounds.width > 1f)
        listOf("Здоровье", amount(Long.MAX_VALUE)).forEach { value ->
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            ui.onNodeWithText(value, useUnmergedTree = true)
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertTrue("$value must not be clipped", !layouts.single().hasVisualOverflow)
        }
    }
    @Test fun allFamilyValuesFitWithoutHorizontalScrolling() {
        ui.setContent {
            FinanceTheme(AppThemeRegistry.resolve(2)) {
                val groups = listOf("Income", "Expense").map { group ->
                    FinanceBarGroup(group, listOf("Anna", "Boris", "Clara").map {
                        FinanceBar(it, 12345, financeColors.income)
                    })
                }
                FinanceCharts.GroupedColumnChart(groups, Modifier.width(240.dp).testTag("chart_bounds"))
            }
        }
        val bounds = ui.onNodeWithTag("chart_bounds").fetchSemanticsNode().boundsInRoot
        listOf("Income", "Expense").forEach { group ->
            listOf("Anna", "Boris", "Clara").forEach { owner ->
                val bar = ui.onNodeWithContentDescription("$group, $owner: ${amount(12345)}").fetchSemanticsNode().boundsInRoot
                assertTrue("$group $owner is clipped", bar.left >= bounds.left && bar.right <= bounds.right)
                assertTrue("$group $owner has no visible width", bar.width > 0f)
            }
        }
    }

    @Test fun categoryDisclosureReportsItsStateAndWorksWithTheRing() {
        ui.setContent {
            val expanded = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            FinanceTheme(AppThemeRegistry.resolve(11)) {
                androidx.compose.foundation.layout.Column {
                    val items = listOf(CategoryBreakdownItem("Groceries", 12345, 1f))
                    FinanceCharts.CategoryRing(items, "123.45 BYN", if (expanded.value) "Groceries" else null, "BYN")
                    FinanceCharts.CategoryBreakdownBars(
                        items,
                        onCategoryClick = { expanded.value = !expanded.value },
                        isExpanded = { expanded.value },
                        details = { if (expanded.value) androidx.compose.material3.Text("Demo receipt") },
                    )
                }
            }
        }
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val row = ui.onNodeWithContentDescription("Groceries", substring = true)
        val state = androidx.compose.ui.semantics.SemanticsProperties.StateDescription
        ui.onNodeWithText("123.45 BYN").assertExists()
        row.assert(SemanticsMatcher.expectValue(state, context.getString(R.string.chart_category_collapsed)))
        ui.onNodeWithText("Demo receipt").assertDoesNotExist()
        row.performClick()
        ui.onNodeWithText("Groceries").assertIsDisplayed()
        ui.onNodeWithTag("report_ring_focus").assertExists()
        row.assert(SemanticsMatcher.expectValue(state, context.getString(R.string.chart_category_expanded)))
        ui.onNodeWithText("Demo receipt").assertExists()
    }

    @Test fun onlyConfirmedZeroBaseCollapsesPreviousValuesAndPreservesChanges() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val today = LocalDate.now()
        fun summary(income: Long, expense: Long) =
            PeriodSummary(Money(income, "BYN"), Money(expense, "BYN"), Money(income - expense, "BYN"))
        val previous = androidx.compose.runtime.mutableStateOf<PeriodSummary?>(null)
        ui.setContent {
            FinanceTheme {
                Column(Modifier.width(320.dp).verticalScroll(rememberScrollState())) {
                    ReportComparison(ReportUiState(
                        PeriodRange(today, today.plusDays(1)), today, summary(1200, 400), emptyList(), emptySet(),
                        previousRange = PeriodRange(today.minusDays(1), today), previousSummary = previous.value,
                    ), "BYN")
                }
            }
        }
        val zero = ui.onNodeWithText(context.getString(R.string.report_zero))
        zero.assertDoesNotExist()
        ui.onNodeWithText(context.getString(R.string.report_no_comparison)).assertExists()
        ui.runOnIdle { previous.value = summary(0, 0) }
        zero.assertExists()
        val prior = hasContentDescription(context.getString(R.string.chart_previous_period), substring = true)
        ui.onAllNodes(prior).assertCountEquals(0)
        ui.onNodeWithTag("report_changes_toggle").performScrollTo().performClick()
        val change = context.getString(R.string.reports_delta_balance, "+${amount(800)}\u00a0BYN", context.getString(R.string.reports_new_value))
        ui.onNodeWithText(change).assertExists()
        for (base in listOf(summary(0, 100), summary(100, 0), summary(100, 100))) {
            ui.runOnIdle { previous.value = base }
            zero.assertDoesNotExist()
            ui.onAllNodes(prior).assertCountEquals(2)
        }
    }
}
