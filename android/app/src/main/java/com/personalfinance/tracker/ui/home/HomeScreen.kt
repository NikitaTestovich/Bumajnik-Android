package com.personalfinance.tracker.ui.home

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import com.personalfinance.tracker.ui.theme.LocalAppTheme
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import com.personalfinance.tracker.ui.common.FinanceIcon
import com.personalfinance.tracker.ui.theme.balanceAccentColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.personalfinance.tracker.ui.theme.FinanceButton as Button
import com.personalfinance.tracker.ui.theme.FinanceCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.personalfinance.tracker.ui.theme.FinanceOutlinedButton as OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.personalfinance.tracker.data.preferences.HomeLayoutStore
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.personalfinance.tracker.FinanceApplication
import com.personalfinance.tracker.R
import com.personalfinance.tracker.domain.time.FinanceDateFormat
import com.personalfinance.tracker.domain.money.ExchangeRateService
import com.personalfinance.tracker.domain.summary.SummaryService
import com.personalfinance.tracker.ui.summary.ExchangeRatePromptDialog
import com.personalfinance.tracker.ui.theme.financeColors
import com.personalfinance.tracker.ui.common.formatMoney
import kotlinx.coroutines.launch
import com.personalfinance.tracker.domain.goal.GoalProgress

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onAllOperations: () -> Unit,
    onOpenGoal: () -> Unit,
) {
    val theme = LocalAppTheme.current
    val paired = theme.id in listOf(6,8) && LocalDensity.current.fontScale < 1.3f && LocalConfiguration.current.screenWidthDp >= 360
    val context = LocalContext.current
    val container = remember { (context.applicationContext as FinanceApplication).container }
    val repository = container.financeRepository
    val rateRepository = container.rateRepository
    val profile by repository.observeProfile().collectAsState(initial = null)
    val transactions by repository.observeTransactions(null).collectAsState(initial = emptyList())
    val goal by repository.observeGoal().collectAsState(initial = null)
    val categories by repository.observeCategories().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val layoutStore = remember { HomeLayoutStore(context) }
    DisposableEffect(layoutStore) { onDispose { layoutStore.close() } }
    val layout by layoutStore.layout.collectAsState()
    var customizing by remember { mutableStateOf(false) }
    val viewModel = remember {
        HomeViewModel(
            repository = repository,
            exchangeRateService = ExchangeRateService(rateRepository),
            summaryService = SummaryService(repository),
        )
    }
    var range by remember { mutableStateOf(viewModel.currentMonthRange()) }
    var resumeVersion by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) { range = viewModel.currentMonthRange(); resumeVersion++ } }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val baseCurrency = profile?.baseCurrency ?: "USD"
    val savedRates by rateRepository.ratesFor(range, baseCurrency).collectAsState(initial = emptyMap())
    var state by remember(baseCurrency) { mutableStateOf<HomeUiState?>(null) }
    var showRateDialog by remember { mutableStateOf(false) }

    val visibleLayout = layout.filter { it.visible }
    val pairedBlocks = if (paired) visibleLayout.map { it.id }.windowed(2)
        .filter { it.toSet() == setOf(HomeBlock.GOAL, HomeBlock.LATEST) }
        .flatten().toSet() else emptySet()
    val financialVisible = layout.any { it.visible && it.id in setOf(HomeBlock.SUMMARY, HomeBlock.EXPENSES) }
    val summaryVisible = layout.any { it.visible && it.id == HomeBlock.SUMMARY }
    LaunchedEffect(profile, transactions, categories, goal, savedRates, range, resumeVersion, financialVisible) {
        val currentProfile = profile ?: return@LaunchedEffect
        state = viewModel.load(currentProfile.baseCurrency, currentProfile.languageTag)
        showRateDialog = financialVisible && ((state?.missingCurrencies?.isNotEmpty() == true) || (summaryVisible && state?.allTimeMissingCurrencies?.isNotEmpty() == true))
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MonthHeader(range.start) { customizing = true }
            if (layout.none { it.visible }) Text(stringResource(R.string.home_all_hidden))
            val current = state
            val summary = current?.summary
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
            visibleLayout.forEach { setting ->
            Column(Modifier.fillMaxWidth(if (setting.id in pairedBlocks) .48f else 1f).testTag("home_block_${setting.id.key}")) {
            when (setting.id) {
            HomeBlock.SUMMARY -> {
            if (current == null) {
                androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            } else if (current.monthOverflow) {
                Text(stringResource(R.string.total_overflow), color = MaterialTheme.colorScheme.error)
            } else if (summary == null) {
                Text(
                    stringResource(R.string.home_need_rates, baseCurrency),
                    color = MaterialTheme.colorScheme.error,
                )
                OutlinedButton(onClick = { showRateDialog = true }) {
                    Text(stringResource(R.string.exchange_rate_open))
                }
            } else {
                val accent = balanceAccentColors(theme)
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("home_balance_card"),
                    shape = MaterialTheme.shapes.extraLarge,
                    border = null,
                    colors = CardDefaults.cardColors(containerColor = accent.background, contentColor = accent.foreground),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.home_balance), style = MaterialTheme.typography.titleMedium)
                        Text(
                            formatMoney(summary.balance.minorUnits, summary.balance.currencyCode, signed = true),
                            modifier = Modifier.testTag("home_month_balance"),
                            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                            color = accent.amount(summary.balance.minorUnits),
                        )
                        SpendingMeter(summary.income.minorUnits, summary.expense.minorUnits, baseCurrency)
                        BalanceAmountRow(
                            R.drawable.ic_finance_income,
                            stringResource(R.string.home_income),
                            formatMoney(summary.income.minorUnits, summary.income.currencyCode),
                        )
                        BalanceAmountRow(
                            R.drawable.ic_finance_expense,
                            stringResource(R.string.home_expenses),
                            formatMoney(summary.expense.minorUnits, summary.expense.currencyCode),
                        )
                        HorizontalDivider(Modifier.padding(vertical = 2.dp), color = accent.foreground.copy(alpha = 0.45f))

                        val total = current.allTimeBalance
                        if (total == null && current.allTimeMissingCurrencies.isEmpty()) {
                            Text(stringResource(R.string.home_total_balance), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.total_overflow), color = accent.foreground)
                        } else if (total == null) {
                            Text(stringResource(R.string.home_total_balance), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.home_total_needs_rates), color = accent.foreground)
                            Button(
                                onClick = { showRateDialog = true },
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = accent.foreground,
                                    contentColor = accent.background,
                                ),
                            ) { Text(stringResource(R.string.exchange_rate_open)) }
                        } else {
                            val amount = formatMoney(total.minorUnits, total.currencyCode, signed = true)
                            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                itemVerticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.home_total_balance), Modifier.padding(end = 8.dp), style = MaterialTheme.typography.titleMedium)
                                Text(amount, modifier = Modifier.testTag("home_total_balance"),
                                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                    color = accent.amount(total.minorUnits))
                            }
                            if (current.allTimeUsesConversion) Text(stringResource(R.string.home_total_rate_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = accent.foreground)
                        }
                    }
                }
            }

            }
            HomeBlock.QUICK_ACTIONS -> {
                QuickActions(onAddExpense, onAddIncome)
            }
            HomeBlock.GOAL -> {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = financeColors.goal, contentColor = financeColors.goalInk)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FinanceIcon(R.drawable.ic_finance_goal, Modifier.size(22.dp))
                        Text(stringResource(R.string.home_goal), style = MaterialTheme.typography.titleMedium)
                    }
                    val currentGoal = current?.goal
                    if (currentGoal == null) {
                        Text(stringResource(R.string.home_no_goal))
                    } else {
                        val goalProgress = GoalProgress.calculate(currentGoal.target.minorUnits, currentGoal.saved.minorUnits)
                        val progress = goalProgress.segmentFractions.sum() / 4f
                        val progressLabel = stringResource(R.string.home_goal_progress, goalProgress.percent)
                        Text(
                            stringResource(
                                R.string.goal_progress,
                                formatMoney(currentGoal.saved.minorUnits, currentGoal.saved.currencyCode),
                                formatMoney(currentGoal.target.minorUnits, currentGoal.target.currencyCode),
                            ),
                        )
                        Text(progressLabel, style = MaterialTheme.typography.labelLarge, color = financeColors.goalInk)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(8.dp).semantics { contentDescription = progressLabel },
                            color = financeColors.goalInk,
                            trackColor = financeColors.goalInk.copy(alpha = 0.12f),
                        )
                    }
                    HomeLink(stringResource(if (currentGoal == null) R.string.home_set_goal else R.string.goal_open), onOpenGoal)
                }
            }
            }
            HomeBlock.LATEST -> {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = financeColors.latest, contentColor = financeColors.latestInk)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.home_latest), style = MaterialTheme.typography.titleMedium)
                    val latest = current?.latestTransaction
                    if (latest == null) {
                        Text(stringResource(R.string.operation_empty))
                    } else {
                        LatestEntry(latest, categories.firstOrNull { it.id == latest.categoryId }, profile?.languageTag ?: "en")
                    }
                    HorizontalDivider(color = financeColors.latestInk.copy(alpha = 0.18f))
                    HomeLink(stringResource(R.string.home_all_operations), onAllOperations)
                }
            }
            }
            HomeBlock.EXPENSES -> if (current?.monthOverflow == true) {
                Text(stringResource(R.string.total_overflow), color = MaterialTheme.colorScheme.error)
            } else MonthlyExpensesWidget(current?.expenses.orEmpty(), baseCurrency, profile?.languageTag ?: "en", current == null || current.missingCurrencies.isNotEmpty(), { showRateDialog = true })
            }
            }
            }
            }
            if (visibleLayout.none { it.id == HomeBlock.LATEST }) OutlinedButton(onClick = onAllOperations, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.home_all_operations))
            }
        }
    }

    if (customizing) HomeCustomizationSheet(layout, layoutStore::save, layoutStore::reset, { customizing = false })

    val missingCurrencies = state?.missingCurrencies.orEmpty() + if (summaryVisible) state?.allTimeMissingCurrencies.orEmpty() else emptySet()
    if (showRateDialog && missingCurrencies.isNotEmpty()) {
        ExchangeRatePromptDialog(
            baseCurrency = baseCurrency,
            sourceCurrencies = missingCurrencies,
            onSave = { entered ->
                scope.launch {
                    viewModel.saveRates(baseCurrency, entered)
                    state = viewModel.load(baseCurrency, profile?.languageTag ?: "en")
                    showRateDialog = (state?.missingCurrencies?.isNotEmpty() == true) || (summaryVisible && state?.allTimeMissingCurrencies?.isNotEmpty() == true)
                }
            },
            onDismiss = { showRateDialog = false },
        )
    }
}

@Composable
private fun BalanceAmountRow(@androidx.annotation.DrawableRes icon: Int, label: String, amount: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        FinanceIcon(icon, Modifier.size(18.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(amount, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), textAlign = TextAlign.End)
    }
}
