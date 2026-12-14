package com.personalfinance.tracker.ui.reports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.personalfinance.tracker.FinanceApplication
import com.personalfinance.tracker.R
import com.personalfinance.tracker.data.csv.CreateCsvDocument
import com.personalfinance.tracker.data.csv.CreateSpreadsheetDocument
import com.personalfinance.tracker.data.csv.CsvFormat
import com.personalfinance.tracker.data.csv.ExportResult
import com.personalfinance.tracker.data.csv.ReportExportManager
import com.personalfinance.tracker.domain.model.PeriodRange
import com.personalfinance.tracker.domain.money.ExchangeRateService
import com.personalfinance.tracker.domain.summary.SummaryService
import com.personalfinance.tracker.domain.time.FinanceDateFormat
import com.personalfinance.tracker.ui.charts.CategoryBreakdownItem
import com.personalfinance.tracker.ui.charts.FinanceBar
import com.personalfinance.tracker.ui.charts.FinanceBarGroup
import com.personalfinance.tracker.ui.charts.FinanceCharts
import com.personalfinance.tracker.ui.common.FinanceIcon
import com.personalfinance.tracker.ui.common.formatMoney
import com.personalfinance.tracker.ui.summary.ExchangeRatePromptDialog
import com.personalfinance.tracker.ui.theme.FinanceButton as Button
import com.personalfinance.tracker.ui.theme.FinanceCard as Card
import com.personalfinance.tracker.ui.theme.FinanceOutlinedButton as OutlinedButton
import com.personalfinance.tracker.ui.theme.LocalAppTheme
import com.personalfinance.tracker.ui.theme.balanceAccentColors
import com.personalfinance.tracker.ui.theme.financeColors
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun ReportsScreen() {
    val context = LocalContext.current
    val resources = LocalResources.current
    val container = remember { (context.applicationContext as FinanceApplication).container }
    val repository = container.financeRepository
    val profile by repository.observeProfile().collectAsState(initial = null)
    val transactions by repository.observeTransactions(null).collectAsState(initial = emptyList())
    val categories by repository.observeCategories().collectAsState(initial = emptyList())
    val today = remember { LocalDate.now() }
    val todayExclusive = remember { today.plusDays(1) }
    val fallback = remember { PeriodRange(today.withDayOfMonth(1), todayExclusive) }
    var selectedRange by rememberSaveable(stateSaver = periodSaver) { mutableStateOf(fallback) }
    var initialized by rememberSaveable { mutableStateOf(false) }
    var startText by rememberSaveable { mutableStateOf("") }
    var endText by rememberSaveable { mutableStateOf("") }
    var state by remember { mutableStateOf<ReportUiState?>(null) }
    var showRateDialog by remember { mutableStateOf(false) }
    var exportResult by remember { mutableStateOf<ExportResult?>(null) }
    var spreadsheetResult by remember { mutableStateOf(false) }
    var dateError by rememberSaveable { mutableStateOf<Int?>(null) }
    var expandedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var exportMenu by remember { mutableStateOf(false) }
    var pendingStart by rememberSaveable { mutableStateOf("") }
    var pendingEndExclusive by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val rateRepository = container.rateRepository
    val baseCurrency = profile?.baseCurrency ?: "USD"
    val languageTag = profile?.languageTag ?: "en"
    val exchangeRateService = remember(rateRepository) { ExchangeRateService(rateRepository) }
    val viewModel = remember(repository, rateRepository) {
        ReportsViewModel(repository, exchangeRateService, SummaryService(repository))
    }
    val exportManager = remember(context, repository) {
        ReportExportManager(context.contentResolver, repository)
    }
    val savedRates by rateRepository.ratesFor(selectedRange, baseCurrency).collectAsState(initial = emptyMap())
    val createSpreadsheet = rememberLauncherForActivityResult(CreateSpreadsheetDocument()) { uri ->
        if (uri != null) {
            val requestRange = runCatching {
                PeriodRange(LocalDate.parse(pendingStart), LocalDate.parse(pendingEndExclusive))
            }.getOrNull()
            scope.launch {
                spreadsheetResult = true
                exportResult = if (requestRange != null)
                    exportManager.exportReport(requestRange, uri, spreadsheet = true)
                else ExportResult(false, resources.getString(R.string.reports_export_request_lost))
            }
        }
    }
    val createDocument = rememberLauncherForActivityResult(CreateCsvDocument()) { uri ->
        if (uri != null) {
            // The external picker may recreate this screen. Export the request the
            // user launched, not the newly initialized screen's range.
            // Reports always use the current format, including restored requests.
            val requestRange = runCatching {
                PeriodRange(LocalDate.parse(pendingStart), LocalDate.parse(pendingEndExclusive))
            }.getOrNull()
            scope.launch {
                spreadsheetResult = false
                exportResult = if (requestRange != null)
                    exportManager.exportReport(requestRange, uri, CsvFormat.CURRENT)
                else ExportResult(false, resources.getString(R.string.reports_export_request_lost))
            }
        }
    }

    LaunchedEffect(profile, transactions, categories, savedRates, selectedRange, initialized) {
        if (!initialized) {
            selectedRange = viewModel.defaultRange()
            startText = FinanceDateFormat.format(selectedRange.start)
            endText = FinanceDateFormat.format(selectedRange.endExclusive.minusDays(1))
            initialized = true
            return@LaunchedEffect
        }
        val currentProfile = profile ?: return@LaunchedEffect
        state = viewModel.load(selectedRange, currentProfile.baseCurrency, currentProfile.languageTag)
        showRateDialog = state?.missingCurrencies?.isNotEmpty() == true
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // Measure the restored scroll position only after the report is available.
        val scroll = rememberScrollState()
        if (state == null) return@Surface
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val current = state?.takeIf { it.range == selectedRange }
            val start = FinanceDateFormat.format(selectedRange.start)
            val end = FinanceDateFormat.format(selectedRange.endExclusive.minusDays(1))
            val exportable = current?.summary != null && dateError == null &&
                start == startText && end == endText
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.reports_title), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                Box {
                    val options = stringResource(R.string.report_export_options)
                    TextButton(onClick = { exportMenu = true }, enabled = exportable,
                        modifier = Modifier.testTag("report_export_menu").semantics { contentDescription = options }) {
                        FinanceIcon(R.drawable.ic_finance_backup)
                        Text(stringResource(R.string.report_export), Modifier.padding(start = 6.dp))
                    }
                    DropdownMenu(expanded = exportMenu, onDismissRequest = { exportMenu = false }) {
                        fun export(spreadsheet: Boolean) {
                            exportMenu = false
                            pendingStart = selectedRange.start.toString()
                            pendingEndExclusive = selectedRange.endExclusive.toString()
                            val filename = "finance_report_${selectedRange.start}_${selectedRange.endExclusive.minusDays(1)}"
                            if (spreadsheet) createSpreadsheet.launch("$filename.xlsx")
                            else createDocument.launch("$filename.csv")
                        }
                        DropdownMenuItem(text = { Text(stringResource(R.string.reports_export_csv)) },
                            enabled = exportable, onClick = { export(false) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.reports_export_spreadsheet)) },
                            enabled = exportable, onClick = { export(true) })
                    }
                }
            }
            exportResult?.let { result ->
                Text(
                    text = if (result.success) stringResource(if (spreadsheetResult) R.string.reports_spreadsheet_success else R.string.reports_export_success)
                    else if (result.message == "csv_export_limit") stringResource(R.string.csv_export_limit)
                    else stringResource(if (spreadsheetResult) R.string.reports_spreadsheet_error else R.string.reports_export_error, result.message.orEmpty()),
                    color = if (result.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
            Card(Modifier.fillMaxWidth()) {
                val period = stringResource(R.string.reports_period)
                val disclosure = stringResource(if (editing) R.string.chart_category_expanded else R.string.chart_category_collapsed)
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("report_period_toggle")
                    .semantics { contentDescription = period; stateDescription = disclosure }
                    .clickable(enabled = current != null, role = androidx.compose.ui.semantics.Role.Button) {
                        if (editing) {
                            startText = start
                            endText = end
                            dateError = null
                        }
                        editing = !editing
                    }.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    FinanceIcon(R.drawable.ic_finance_calendar)
                    Text("$start – $end", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    FinanceIcon(if (editing) R.drawable.ic_finance_collapse else R.drawable.ic_finance_expand)
                }
            }
            if (editing) {
                val first = current?.firstTransactionDate
                Text(first?.let { stringResource(R.string.reports_first_transaction, FinanceDateFormat.format(it)) }
                    ?: stringResource(R.string.reports_no_transactions))
                val message = dateError?.let {
                    if (it == R.string.reports_error_before_first) stringResource(it, first?.let(FinanceDateFormat::format).orEmpty())
                    else stringResource(it)
                }
                PeriodFields(startText, endText,
                    onStart = { startText = it; exportResult = null; dateError = null },
                    onEnd = { endText = it; exportResult = null; dateError = null },
                    error = message,
                    startError = dateError == R.string.reports_error_before_first || FinanceDateFormat.parse(startText) == null,
                )
                Button(
                    onClick = {
                        val start = FinanceDateFormat.parse(startText)
                        val endInclusive = FinanceDateFormat.parse(endText)
                        val firstDate = state?.firstTransactionDate
                        when (validateReportDates(startText, endText, firstDate)) {
                            ReportDateValidation.InvalidDates -> dateError = R.string.reports_error_invalid_dates
                            is ReportDateValidation.BeforeFirst -> dateError = R.string.reports_error_before_first
                            ReportDateValidation.InvalidRange -> dateError = R.string.reports_error_range
                            ReportDateValidation.Valid -> {
                                dateError = null
                                selectedRange = PeriodRange(requireNotNull(start), requireNotNull(endInclusive).plusDays(1))
                                startText = FinanceDateFormat.format(selectedRange.start)
                                endText = FinanceDateFormat.format(selectedRange.endExclusive.minusDays(1))
                                expandedCategory = null
                                editing = false
                                exportResult = null
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.reports_apply))
                }
            }
            current?.error?.let { error ->
                val message = when (error) {
                    ReportError.BeforeFirstTransaction -> stringResource(
                        R.string.reports_error_before_first,
                        current.firstTransactionDate?.let(FinanceDateFormat::format).orEmpty(),
                    )
                    ReportError.TotalOverflow -> stringResource(R.string.total_overflow)
                    ReportError.InvalidRange -> stringResource(R.string.reports_error_range)
                }
                Text(message, color = MaterialTheme.colorScheme.error)
            }
            if (current?.missingCurrencies?.isNotEmpty() == true) {
                Text(
                    stringResource(R.string.reports_need_rates, current.missingCurrencies.sorted().joinToString()),
                    color = MaterialTheme.colorScheme.error,
                )
                OutlinedButton(onClick = { showRateDialog = true }) {
                    Text(stringResource(R.string.exchange_rate_open))
                }
            } else if (current?.summary != null) {
                val summary = current.summary
                ReportComparison(current, baseCurrency)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.reports_categories), style = MaterialTheme.typography.titleLarge)
                        if (current.categories.isEmpty()) {
                            Text(stringResource(R.string.reports_no_expenses))
                        } else {
                            val breakdown = current.categories.map { category ->
                                CategoryBreakdownItem(
                                    label = category.name,
                                    iconKey = category.iconKey,
                                    valueMinorUnits = category.minorUnits,
                                    share = if (summary.expense.minorUnits <= 0L) 0f
                                        else (category.minorUnits.toDouble() / summary.expense.minorUnits).toFloat(),
                                    key = category.categoryId ?: "__uncategorized__",
                                )
                            }
                            ExpenseCategories(breakdown, summary.expense.minorUnits, baseCurrency,
                                expandedCategory, { expandedCategory = it }) { index, color ->
                                ExpensePreview(breakdown[index], baseCurrency, color, current.categories[index].details,
                                    period = "$start – $end") { detail ->
                                    val transaction = detail.transaction
                                    ExpenseRow(transaction.date, detail.convertedMinorUnits, baseCurrency,
                                        transaction.money, transaction.comment)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val missingCurrencies = state?.missingCurrencies.orEmpty()
    if (showRateDialog && missingCurrencies.isNotEmpty()) {
        ExchangeRatePromptDialog(
            baseCurrency = baseCurrency,
            sourceCurrencies = missingCurrencies,
            onSave = { entered ->
                scope.launch {
                    viewModel.saveRates(selectedRange, baseCurrency, entered)
                    state = viewModel.load(selectedRange, baseCurrency, languageTag)
                    showRateDialog = state?.missingCurrencies?.isNotEmpty() == true
                }
            },
            onDismiss = { showRateDialog = false },
        )
    }
}

@Composable
internal fun ReportComparison(current: ReportUiState, currency: String) {
    val summary = current.summary ?: return
    val previous = current.previousSummary
    val zero = previous != null && previous.income.minorUnits == 0L && previous.expense.minorUnits == 0L
    val accent = balanceAccentColors(LocalAppTheme.current)
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = accent.background, contentColor = accent.foreground) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.report_balance), style = MaterialTheme.typography.titleMedium)
            Text(formatMoney(summary.balance.minorUnits, currency, signed = true),
                style = MaterialTheme.typography.headlineLarge, color = accent.amount(summary.balance.minorUnits))
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.reports_comparison), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                Text(currency, style = MaterialTheme.typography.labelLarge)
            }
            val selectedLabel = stringResource(R.string.chart_selected_period)
            val previousLabel = stringResource(R.string.chart_previous_period)
            fun bars(value: Long, prior: Long?, color: androidx.compose.ui.graphics.Color) = buildList {
                add(FinanceBar(selectedLabel, value, color))
                if (!zero && prior != null) add(FinanceBar(previousLabel, prior, color.copy(alpha = .45f)))
            }
            if (summary.income.minorUnits != 0L || summary.expense.minorUnits != 0L ||
                (previous != null && !zero)
            ) FinanceCharts.GroupedColumnChart(
                groups = listOf(
                    FinanceBarGroup(stringResource(R.string.chart_income),
                        bars(summary.income.minorUnits, previous?.income?.minorUnits, financeColors.income)),
                    FinanceBarGroup(stringResource(R.string.chart_expense),
                        bars(summary.expense.minorUnits, previous?.expense?.minorUnits, financeColors.expense)),
                ), compact = zero || previous == null,
            )
            HorizontalDivider()
            current.previousRange?.let { range ->
                Text(stringResource(R.string.reports_previous_period_range,
                    FinanceDateFormat.format(range.start), FinanceDateFormat.format(range.endExclusive.minusDays(1))),
                    style = MaterialTheme.typography.labelLarge)
            }
            var expanded by rememberSaveable(current.range) { mutableStateOf(false) }
            if (previous == null) Text(stringResource(R.string.report_no_comparison))
            if (zero) {
                Text(stringResource(R.string.report_zero))
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.testTag("report_changes_toggle")) {
                    Text(stringResource(R.string.reports_comparison_previous), Modifier.weight(1f))
                    FinanceIcon(if (expanded) R.drawable.ic_finance_collapse else R.drawable.ic_finance_expand)
                }
            }
            if (previous != null && (!zero || expanded)) {
                Delta(R.string.reports_delta_income, summary.income.minorUnits, previous.income.minorUnits, currency)
                Delta(R.string.reports_delta_expense, summary.expense.minorUnits, previous.expense.minorUnits, currency)
                Delta(R.string.reports_delta_balance, summary.balance.minorUnits, previous.balance.minorUnits, currency)
            }
        }
    }
}

@Composable
private fun Delta(@androidx.annotation.StringRes label: Int, current: Long, previous: Long, currency: String) {
    val locale = LocalConfiguration.current.locales[0]
    val change = BigDecimal.valueOf(current).subtract(BigDecimal.valueOf(previous))
    val sign = when (change.signum()) { 1 -> "+"; -1 -> "−"; else -> "" }
    // A balance change between opposite signs can exceed Long even if both balances fit.
    val amount = java.text.NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(change.abs().movePointLeft(2))
    val percent = if (previous == 0L) {
        if (current == 0L) "0%" else stringResource(R.string.reports_new_value)
    } else {
        val ratio = change.divide(BigDecimal.valueOf(previous).abs(), 3, java.math.RoundingMode.HALF_UP)
        val formatted = java.text.NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 1 }.format(ratio)
        if (ratio.signum() > 0) "+$formatted" else formatted
    }
    Text(stringResource(label, "$sign$amount\u00A0$currency", percent))
}
