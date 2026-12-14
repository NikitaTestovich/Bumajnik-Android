package com.personalfinance.tracker

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.personalfinance.tracker.ui.reports.PeriodFields
import com.personalfinance.tracker.ui.theme.FinanceTheme
import org.junit.Rule
import org.junit.Test

class PeriodFieldsTest {
    @get:Rule val ui = createComposeRule()

    @Test fun restoredStartErrorFocusesFirstFieldOnInitialDisplay() = checkRestoredError(true)
    @Test fun restoredEndErrorFocusesLastFieldOnInitialDisplay() = checkRestoredError(false)

    private fun checkRestoredError(startError: Boolean) {
        ui.setContent {
            FinanceTheme {
                PeriodFields(
                    start = if (startError) "invalid" else "01-10-2026",
                    end = if (startError) "31-10-2026" else "invalid",
                    onStart = {}, onEnd = {}, error = "Invalid date", startError = startError,
                )
            }
        }
        ui.onNode(hasSetTextAction() and hasText("invalid")).assertIsFocused()
    }
}
