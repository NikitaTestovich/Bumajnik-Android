package com.personalfinance.tracker.ui.reports

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.personalfinance.tracker.R
import com.personalfinance.tracker.domain.model.PeriodRange
import com.personalfinance.tracker.ui.common.DatePickerField
import java.time.LocalDate

internal val periodSaver = listSaver<PeriodRange, Long>(
    save = { listOf(it.start.toEpochDay(), it.endExclusive.toEpochDay()) },
    restore = { PeriodRange(LocalDate.ofEpochDay(it[0]), LocalDate.ofEpochDay(it[1])) },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PeriodFields(
    start: String,
    end: String,
    onStart: (String) -> Unit,
    onEnd: (String) -> Unit,
    error: String?,
    startError: Boolean,
    family: Boolean = false,
) {
    val from = remember { FocusRequester() }
    val through = remember { FocusRequester() }
    val hint = stringResource(R.string.reports_date_format)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        LaunchedEffect(error, startError) {
            if (error != null) (if (startError) from else through).requestFocus()
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = if (maxWidth < 360.dp * LocalDensity.current.fontScale) 1 else 2,
        ) {
            DatePickerField(
                value = start, onValueChange = onStart,
                modifier = Modifier.weight(1f).focusRequester(from),
                label = stringResource(if (family) R.string.family_from else R.string.reports_from),
                supportingText = hint,
                errorMessage = if (startError) error else null,
            )
            DatePickerField(
                value = end, onValueChange = onEnd,
                modifier = Modifier.weight(1f).focusRequester(through),
                label = stringResource(if (family) R.string.family_to else R.string.reports_to),
                supportingText = hint,
                errorMessage = if (!startError) error else null,
            )
        }
    }
}
