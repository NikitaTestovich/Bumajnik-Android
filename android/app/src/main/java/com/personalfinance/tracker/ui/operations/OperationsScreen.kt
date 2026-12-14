package com.personalfinance.tracker.ui.operations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.personalfinance.tracker.FinanceApplication
import com.personalfinance.tracker.R
import com.personalfinance.tracker.domain.model.Category
import com.personalfinance.tracker.domain.model.FinanceTransaction
import com.personalfinance.tracker.domain.model.PeriodRange
import com.personalfinance.tracker.domain.model.TransactionType
import com.personalfinance.tracker.domain.money.ExchangeRateService
import com.personalfinance.tracker.domain.summary.PeriodSummary
import com.personalfinance.tracker.domain.summary.SummaryService
import com.personalfinance.tracker.ui.summary.summarizeOrNullOnOverflow
import com.personalfinance.tracker.domain.time.FinanceDateFormat
import com.personalfinance.tracker.ui.categories.CategoryIcon
import com.personalfinance.tracker.ui.common.FinanceIcon
import com.personalfinance.tracker.ui.common.formatMoney
import com.personalfinance.tracker.ui.summary.ExchangeRatePromptDialog
import com.personalfinance.tracker.ui.theme.FinanceButton as Button
import com.personalfinance.tracker.ui.theme.FinanceOutlinedButton as OutlinedButton
import com.personalfinance.tracker.ui.theme.financeColors
import java.time.LocalDate
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.launch

@Composable
fun OperationsScreen(
    categories: List<Category>,
    languageTag: String,
    onAdd: (TransactionType) -> Unit,
    onEdit: (FinanceTransaction) -> Unit,
) {
    val application = LocalContext.current.applicationContext as FinanceApplication
    val repository = application.container.financeRepository
    val rateRepository = application.container.rateRepository
    val viewModel = remember(repository) { OperationsViewModel(repository) }
    val tabStore = application.operationsTabStore
    val selectedType by tabStore.selectedType.collectAsState()
    val pendingDeleteId by viewModel.pendingDeleteIdFlow.collectAsState()
    val profile by remember(repository) { repository.observeProfile() }.collectAsState(initial = null)
    val allTransactions by remember(repository) {
        repository.observeTransactions(null)
    }.collectAsState(initial = null)
    val transactions = remember(allTransactions, selectedType) {
        allTransactions.orEmpty().filter { it.type == selectedType }
    }
    val scope = rememberCoroutineScope()
    val monthStart = remember { LocalDate.now().withDayOfMonth(1) }
    val period = remember(monthStart) { PeriodRange(monthStart, monthStart.plusMonths(1)) }
    val baseCurrency = profile?.baseCurrency ?: "USD"
    val savedRates by remember(rateRepository, period, baseCurrency) {
        rateRepository.ratesFor(period, baseCurrency)
    }.collectAsState(initial = emptyMap())
    val exchangeRateService = remember(rateRepository) { ExchangeRateService(rateRepository) }
    val summaryService = remember(repository) { SummaryService(repository) }
    var overflow by remember(baseCurrency) { mutableStateOf(false) }
    var summary by remember(baseCurrency) { mutableStateOf<PeriodSummary?>(null) }
    var missingCurrencies by remember(baseCurrency) { mutableStateOf<Set<String>>(emptySet()) }
    var showRateDialog by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var categoryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val activeFilter = categoryFilter.takeIf { selectedType == TransactionType.EXPENSE }
    val days = remember(transactions, search, activeFilter) {
        operationDays(filterOperations(transactions, search, activeFilter))
    }
    // Restoration can happen before the bottom navigation has taken its final height.
    // Keep an edited row in view even if the viewport shrank by one row.
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var returningId by remember { mutableStateOf<String?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        returningId = editingId
        editingId = null
    }
    LaunchedEffect(returningId, allTransactions, days) {
        val id = returningId ?: return@LaunchedEffect
        if (allTransactions == null) return@LaunchedEffect
        val index = days.historyIndex(id, searchOpen)
        if (index != null) {
            androidx.compose.runtime.withFrameNanos { }
            val layout = listState.layoutInfo
            val row = layout.visibleItemsInfo.firstOrNull { it.key == "transaction:$id" }
            if (row == null || row.offset < layout.viewportStartOffset ||
                row.offset + row.size > layout.viewportEndOffset
            ) {
                listState.scrollToItem(index, -layout.viewportSize.height / 3)
            }
        }
        returningId = null
    }
    val categoriesById = remember(categories) { categories.associateBy { it.id } }
    val usedCategoryIds = remember(transactions) { transactions.mapNotNull { it.categoryId }.toSet() }

    LaunchedEffect(profile, allTransactions, savedRates) {
        val currentProfile = profile ?: return@LaunchedEffect
        val entries = allTransactions ?: return@LaunchedEffect
        val currencies = entries.asSequence()
            .filter { it.date >= period.start && it.date < period.endExclusive }
            .map { it.money.currencyCode }
            .toSet()
        val rates = exchangeRateService.getRates(period, currentProfile.baseCurrency, currencies)
        missingCurrencies = currencies - rates.keys
        summary = if (missingCurrencies.isEmpty()) {
            summaryService.summarizeOrNullOnOverflow(period, currentProfile.baseCurrency, rates)
        } else {
            showRateDialog = true
            null
        }
        overflow = summary == null && missingCurrencies.isEmpty()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            Button(
                onClick = { onAdd(selectedType) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                    .heightIn(min = 48.dp).testTag("operation_add_button"),
            ) {
                FinanceIcon(R.drawable.ic_finance_add, Modifier.padding(end = 8.dp))
                Text(
                    stringResource(if (selectedType == TransactionType.EXPENSE) R.string.home_add_expense else R.string.home_add_income),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.operations_title),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
                IconButton(
                    onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) {
                            search = ""
                            categoryFilter = null
                        }
                        listState.requestScrollToItem(0)
                    },
                    modifier = Modifier.size(48.dp).testTag("operation_search_toggle"),
                ) {
                    FinanceIcon(
                        if (searchOpen) R.drawable.ic_finance_close else R.drawable.ic_finance_search,
                        contentDescription = stringResource(
                            if (searchOpen) R.string.operation_search_close else R.string.operation_search_open,
                        ),
                    )
                }
            }
            OperationsTabs(selectedType) { type ->
                if (type != selectedType) {
                    tabStore.select(type)
                    listState.requestScrollToItem(0)
                }
            }
            // Do not measure the restored list against an empty placeholder while Room loads.
            if (allTransactions != null) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("operation_history"),
                    state = listState,
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    if (searchOpen) {
                        item(key = "search") {
                            OperationsSearch(
                                search = search,
                                onSearchChanged = { search = it },
                                categoryFilter = activeFilter,
                                onCategorySelected = { categoryFilter = it },
                                categories = categories.filter { !it.isArchived || it.id in usedCategoryIds },
                                showCategoryFilter = selectedType == TransactionType.EXPENSE,
                                languageTag = languageTag,
                            )
                        }
                    }
                    item(key = "month") {
                        val total = if (selectedType == TransactionType.INCOME) summary?.income else summary?.expense
                        if (overflow) {
                            Text(stringResource(R.string.total_overflow), Modifier.testTag("operation_month_overflow"),
                                color = MaterialTheme.colorScheme.error)
                        } else {
                            OperationsMonthTotal(baseCurrency, total?.minorUnits, missingCurrencies.isNotEmpty()) {
                                showRateDialog = true
                            }
                        }
                    }
                    if (days.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                stringResource(if (transactions.isEmpty()) R.string.operation_empty else R.string.operation_search_empty),
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    }
                    days.forEach { day ->
                        item(key = "day:${day.date}") {
                            OperationsDayHeading(day, selectedType)
                        }
                        itemsIndexed(
                            day.transactions,
                            key = { _, transaction -> "transaction:${transaction.id}" },
                        ) { index, transaction ->
                            TransactionRow(
                                transaction = transaction,
                                category = categoriesById[transaction.categoryId],
                                languageTag = languageTag,
                                showCurrency = day.totals.size > 1,
                                first = index == 0,
                                last = index == day.transactions.lastIndex,
                                onEdit = {
                                    editingId = transaction.id
                                    onEdit(transaction)
                                },
                                onDelete = { viewModel.requestDelete(transaction.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (pendingDeleteId != null) {
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text(stringResource(R.string.operation_delete_title)) },
            text = { Text(stringResource(R.string.operation_delete_message)) },
            confirmButton = {
                TextButton(onClick = { scope.launch { viewModel.confirmDelete() } }) {
                    Text(stringResource(R.string.operation_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelDelete) { Text(stringResource(R.string.operation_cancel)) }
            },
        )
    }

    if (showRateDialog && missingCurrencies.isNotEmpty()) {
        ExchangeRatePromptDialog(
            baseCurrency = baseCurrency,
            sourceCurrencies = missingCurrencies,
            onSave = { entered ->
                scope.launch {
                    val current = exchangeRateService.getRates(period, baseCurrency, missingCurrencies)
                    exchangeRateService.saveRates(period, baseCurrency, current + entered)
                }
                showRateDialog = false
            },
            onDismiss = { showRateDialog = false },
        )
    }
}

@Composable
private fun OperationsTabs(selectedType: TransactionType, onSelect: (TransactionType) -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().selectableGroup().padding(2.dp)) {
            listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEach { type ->
                val selected = selectedType == type
                Surface(
                    modifier = Modifier.weight(1f).selectable(selected, role = Role.Tab, onClick = { onSelect(type) }),
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                ) {
                    Text(
                        stringResource(if (type == TransactionType.EXPENSE) R.string.operation_expenses else R.string.operation_income),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 4.dp, vertical = 12.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun OperationsSearch(
    search: String,
    onSearchChanged: (String) -> Unit,
    categoryFilter: String?,
    onCategorySelected: (String?) -> Unit,
    categories: List<Category>,
    showCategoryFilter: Boolean,
    languageTag: String,
) {
    var categoryMenu by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        OutlinedTextField(
            value = search,
            onValueChange = onSearchChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.operation_search)) },
            singleLine = true,
            trailingIcon = if (search.isNotEmpty()) {
                {
                    IconButton(onClick = { onSearchChanged("") }) {
                        FinanceIcon(R.drawable.ic_finance_close, contentDescription = stringResource(R.string.operation_search_clear))
                    }
                }
            } else null,
        )
        if (showCategoryFilter) {
            Box {
                OutlinedButton(
                    onClick = { categoryMenu = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    FinanceIcon(R.drawable.ic_finance_filter, Modifier.size(20.dp))
                    Text(
                        categories.firstOrNull { it.id == categoryFilter }?.categoryLabel(languageTag)
                            ?: stringResource(R.string.operation_all_categories),
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    )
                    FinanceIcon(if (categoryMenu) R.drawable.ic_finance_collapse else R.drawable.ic_finance_expand, Modifier.size(20.dp))
                }
                DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.operation_all_categories)) },
                        onClick = {
                            onCategorySelected(null)
                            categoryMenu = false
                        },
                    )
                    categories.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(category.categoryLabel(languageTag)) },
                            onClick = {
                                onCategorySelected(category.id)
                                categoryMenu = false
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OperationsMonthTotal(
    baseCurrency: String,
    minorUnits: Long?,
    missingRates: Boolean,
    onOpenRates: () -> Unit,
) {
    if (missingRates) {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Text(stringResource(R.string.operation_month_total), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.operation_need_rates, baseCurrency), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onOpenRates) { Text(stringResource(R.string.exchange_rate_open)) }
        }
    } else if (minorUnits == null) {
        // Keep a measurable first item while Room loads so the first day does not
        // become the scroll anchor and push the monthly total above the viewport.
        androidx.compose.material3.LinearProgressIndicator(
            Modifier.fillMaxWidth().padding(vertical = 16.dp).testTag("operation_month_loading"),
        )
    } else {
        OperationsTotalHeading(
            label = stringResource(R.string.operation_month_total),
            amounts = listOf(formatMoney(minorUnits, baseCurrency)),
            modifier = Modifier.padding(vertical = 8.dp),
            day = false,
        )
    }
}

@Composable
private fun OperationsDayHeading(day: OperationDay, type: TransactionType) {
    OperationsTotalHeading(
        label = FinanceDateFormat.format(day.date),
        amounts = day.totals.map { (currency, minorUnits) ->
            val amount = if (type == TransactionType.EXPENSE) minorUnits.negate() else minorUnits
            formatMoney(amount, currency, signed = true)
        },
        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
        day = true,
    )
}

@Composable
private fun OperationsTotalHeading(label: String, amounts: List<String>, modifier: Modifier, day: Boolean) {
    val labelStyle = if (day) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium
    val amountStyle = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum")
    val labelModifier = if (day) Modifier.semantics { heading() } else Modifier
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(modifier.fillMaxWidth()) {
            Text(label, labelModifier, style = labelStyle)
            amounts.forEach { Text(it, Modifier.align(Alignment.End), style = amountStyle, textAlign = TextAlign.End) }
        }
    } else {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, labelModifier.weight(1f), style = labelStyle)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                amounts.forEach { Text(it, style = amountStyle, textAlign = TextAlign.End) }
            }
        }
    }
}

@Composable
private fun TransactionRow(
    transaction: FinanceTransaction,
    category: Category?,
    languageTag: String,
    showCurrency: Boolean,
    first: Boolean,
    last: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val expense = transaction.type == TransactionType.EXPENSE
    val typeLabel = stringResource(if (expense) R.string.operation_expense_label else R.string.operation_income_label)
    val label = category?.categoryLabel(languageTag) ?: typeLabel
    val amount = formatMoney(
        transaction.money.minorUnits.withSign(transaction.type),
        transaction.money.currencyCode.takeIf { showCurrency },
        signed = true,
    )
    val menuAmount = formatMoney(transaction.money.minorUnits.withSign(transaction.type), transaction.money.currencyCode, signed = true)
    val menuLabel = stringResource(R.string.operation_row_actions, label, menuAmount,
        FinanceDateFormat.format(transaction.date), transaction.comment)
    val amountStyle = MaterialTheme.typography.titleSmall.copy(
        color = if (expense) financeColors.expense else financeColors.income,
        fontFeatureSettings = "tnum",
    )
    val groupCorners = MaterialTheme.shapes.medium
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = groupCorners.copy(
            topStart = if (first) groupCorners.topStart else CornerSize(0.dp),
            topEnd = if (first) groupCorners.topEnd else CornerSize(0.dp),
            bottomEnd = if (last) groupCorners.bottomEnd else CornerSize(0.dp),
            bottomStart = if (last) groupCorners.bottomStart else CornerSize(0.dp),
        ),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f)
                        .testTag("operation_row_${transaction.id}")
                        .clickable(onClickLabel = stringResource(R.string.operation_edit), onClick = onEdit)
                        .heightIn(min = 48.dp)
                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (expense) {
                        CategoryIcon(category?.iconKey ?: "other", Modifier.size(20.dp))
                    } else {
                        FinanceIcon(R.drawable.ic_finance_add, Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        if (LocalDensity.current.fontScale > 1.3f) {
                            Text(label, style = MaterialTheme.typography.titleSmall)
                            Text(amount, style = amountStyle)
                        } else {
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val amountWidth = maxWidth * 0.55f
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                    Text(amount, Modifier.widthIn(max = amountWidth), style = amountStyle, textAlign = TextAlign.End)
                                }
                            }
                        }
                        if (transaction.comment.isNotBlank()) {
                            Text(
                                transaction.comment,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.size(48.dp).testTag("operation_menu_${transaction.id}"),
                    ) {
                        FinanceIcon(R.drawable.ic_finance_more, Modifier.graphicsLayer { rotationZ = 90f }, menuLabel)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.operation_edit)) },
                            onClick = {
                                menuOpen = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.operation_delete)) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            },
                        )
                    }
                }
            }
            if (!last) HorizontalDivider(Modifier.padding(start = 42.dp, end = 12.dp))
        }
    }
}

private fun Long.withSign(type: TransactionType): Long =
    if (type == TransactionType.EXPENSE && this > 0) -this else this
