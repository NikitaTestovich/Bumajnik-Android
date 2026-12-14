package com.personalfinance.tracker

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import com.personalfinance.tracker.ui.reports.ExpensePreview
import com.personalfinance.tracker.ui.reports.ReportExpenseDetail
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.personalfinance.tracker.ui.charts.CategoryBreakdownItem
import com.personalfinance.tracker.ui.charts.FinanceCharts
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryDrilldownTest {
    @get:Rule val ui = createComposeRule()
    @Test fun tappingCategoryOpensAndClosesDetails() {
        ui.setContent {
            var open by remember { mutableStateOf(false) }
            FinanceCharts.CategoryBreakdownBars(listOf(CategoryBreakdownItem("Health", 10000, 1f)),
                onCategoryClick = { open = !open }, details = { if (open) Text("Doctor visit") })
        }
        ui.onNodeWithText("Doctor visit").assertDoesNotExist()
        ui.onNode(hasContentDescription("Health", substring = true) and hasClickAction()).performClick()
        ui.onNodeWithText("Doctor visit").assertExists()
        ui.onNode(hasContentDescription("Health", substring = true) and hasClickAction()).performClick()
        ui.onNodeWithText("Doctor visit").assertDoesNotExist()
    }

    @Test fun previewStopsAtThreeAndLazyListReturnsToSamePosition() {
        val count = mutableIntStateOf(0)
        ui.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(1000.dp))
                ExpensePreview(
                    CategoryBreakdownItem("Food", count.intValue * 100L, 1f),
                    "BYN", Color.Blue, List(count.intValue) { it },
                ) { index ->
                    ReportExpenseDetail("01-01-2026", "1.00 BYN", "Receipt $index", null)
                }
            }
        }
        for (size in listOf(0, 1, 3, 4, 36, 1000)) {
            ui.runOnIdle { count.intValue = size }
            ui.onAllNodesWithTag("expense_detail_comment").assertCountEquals(minOf(3, size))
            if (size <= 3) {
                ui.onNodeWithTag("report_show_all").assertDoesNotExist()
                continue
            }
            ui.onNodeWithText("Receipt 3").assertDoesNotExist()
            val more = ui.onNodeWithTag("report_show_all").performScrollTo()
            val position = more.fetchSemanticsNode().boundsInRoot
            more.performClick()
            if (size == 1000) ui.onNodeWithText("Receipt 999").assertDoesNotExist()
            ui.onNodeWithTag("report_all_expenses").performScrollToIndex(size)
            ui.onNodeWithText("Receipt ${size - 1}").assertIsDisplayed()
            if (size >= 36) ui.onNodeWithTag("report_list_title").assertTextEquals("Food").assertIsDisplayed()
            ui.onNodeWithTag("report_list_back").performClick()
            ui.onNodeWithTag("report_all_expenses").assertDoesNotExist()
            org.junit.Assert.assertEquals(position, more.fetchSemanticsNode().boundsInRoot)
        }
    }
}
