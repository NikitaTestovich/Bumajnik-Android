package com.personalfinance.tracker

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.personalfinance.tracker.ui.reports.ReportExpenseDetail
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReportExpenseDetailTest {
    @get:Rule val ui = createComposeRule()

    @Test fun dateAndAmountShareRowWithCommentBelow() {
        ui.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
                ReportExpenseDetail("14-11-2026", "30,00 BYN", "Анализы", null)
            }
        }
        val date = ui.onNodeWithText("14-11-2026").fetchSemanticsNode().boundsInRoot
        val amount = ui.onNodeWithText("30,00 BYN").fetchSemanticsNode().boundsInRoot
        val comment = ui.onNodeWithText("Анализы").fetchSemanticsNode().boundsInRoot
        assertTrue(amount.left > date.left)
        assertTrue(amount.top == date.top)
        assertTrue(comment.top >= date.bottom)
        ui.onNodeWithTag("expense_detail_separator").assertExists()
    }

    @Test fun doubleFontPlacesAmountBelowDateAndAboveCommentOnNarrowScreen() {
        ui.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                androidx.compose.foundation.layout.Box(Modifier.width(320.dp)) {
                    ReportExpenseDetail("14-11-2026", "30,00 BYN", "Анализы", null)
                }
            }
        }
        val date = ui.onNodeWithText("14-11-2026").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val amount = ui.onNodeWithText("30,00 BYN").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val comment = ui.onNodeWithText("Анализы").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(amount.top >= date.bottom)
        assertTrue(comment.top >= amount.bottom)
    }

    @Test fun blankCommentIsNotDisplayedAndOriginalCurrencyRemainsVisible() {
        ui.setContent { ReportExpenseDetail("14-11-2026", "30,00 BYN", "", "10,00 USD") }
        ui.onNodeWithTag("expense_detail_comment").assertDoesNotExist()
        ui.onNodeWithText("10,00 USD").assertExists()
    }

    @Test fun longCommentWrapsBeforeDividerOnNarrowLargeTextScreen() {
        val comment = "Long medical expense comment with many words to verify wrapping across several lines"
        ui.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.6f)) {
                androidx.compose.foundation.layout.Box(Modifier.width(200.dp)) {
                    ReportExpenseDetail("14-11-2026", "30,00 BYN", comment, null)
                }
            }
        }
        val date = ui.onNodeWithText("14-11-2026").fetchSemanticsNode().boundsInRoot
        val commentBounds = ui.onNodeWithTag("expense_detail_comment").fetchSemanticsNode().boundsInRoot
        val divider = ui.onNodeWithTag("expense_detail_separator").fetchSemanticsNode().boundsInRoot
        assertTrue("long comment should wrap", commentBounds.height > date.height * 1.5f)
        assertTrue("divider must follow the comment", divider.top >= commentBounds.bottom)
    }
    @Test fun largeAmountDoesNotHideDateOnNarrowScreen() {
        val amount = "92233720368547758.07 BYN"
        ui.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.6f)) {
                androidx.compose.foundation.layout.Box(Modifier.width(200.dp)) {
                    ReportExpenseDetail("14-11-2026", amount, "", null)
                }
            }
        }
        val date = ui.onNodeWithText("14-11-2026").fetchSemanticsNode().boundsInRoot
        assertTrue("date must remain visible", date.width > 0f)
        ui.onNodeWithText(amount).assertIsDisplayed()
    }

    @Test fun longFamilyMemberKeepsConvertedAmountAboveOriginal() {
        val owner = "Мария Пример с очень длинным именем"
        ui.setContent {
            androidx.compose.foundation.layout.Box(Modifier.width(320.dp)) {
                ReportExpenseDetail("21-09-2026", "25,83 BYN", "", "8,61 USD", owner)
            }
        }
        ui.onNodeWithText(owner).assertIsDisplayed()
        val converted = ui.onNodeWithText("25,83 BYN").fetchSemanticsNode().boundsInRoot
        val original = ui.onNodeWithText("8,61 USD").fetchSemanticsNode().boundsInRoot
        assertTrue(converted.right == original.right && converted.bottom <= original.top)
        ui.onNodeWithTag("expense_detail_comment").assertDoesNotExist()
    }
}
