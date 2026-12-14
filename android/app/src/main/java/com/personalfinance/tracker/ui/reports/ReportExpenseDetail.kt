package com.personalfinance.tracker.ui.reports

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personalfinance.tracker.R
import com.personalfinance.tracker.domain.money.Money
import com.personalfinance.tracker.domain.time.FinanceDateFormat
import com.personalfinance.tracker.ui.categories.CategoryIcon
import com.personalfinance.tracker.ui.charts.CategoryBreakdownItem
import com.personalfinance.tracker.ui.charts.FinanceCharts
import com.personalfinance.tracker.ui.charts.categoryShare
import com.personalfinance.tracker.ui.charts.chartColorIndices
import com.personalfinance.tracker.ui.common.FinanceIcon
import com.personalfinance.tracker.ui.common.formatMoney
import com.personalfinance.tracker.ui.theme.LocalAppTheme
import com.personalfinance.tracker.ui.theme.balanceAccentColors
import com.personalfinance.tracker.ui.theme.financeColors
import java.time.LocalDate

@Composable
internal fun ExpenseRow(
    date: LocalDate, converted: Long, currency: String, original: Money, comment: String, owner: String? = null,
) {
    ReportExpenseDetail(
        FinanceDateFormat.format(date), formatMoney(converted, currency), comment,
        if (original.currencyCode != currency) formatMoney(original.minorUnits, original.currencyCode) else null,
        owner,
    )
}

@Composable
fun ReportExpenseDetail(date: String, amount: String, comment: String, originalAmount: String?, owner: String? = null) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        val identity: @Composable () -> Unit = {
            Column {
                if (owner != null) Text(owner, style = MaterialTheme.typography.titleMedium)
                Text(date, style = if (owner == null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                    color = if (owner == null) LocalContentColor.current else secondary)
            }
        }
        val amounts: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.End) {
                Text(amount, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
                if (originalAmount != null) Text(originalAmount, style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.End, color = secondary)
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = (120 + maxOf(amount.length, originalAmount?.length ?: 0) * 10).dp
            if (maxWidth < width * LocalDensity.current.fontScale) {
                Column(Modifier.fillMaxWidth()) {
                    identity()
                    Box(Modifier.align(Alignment.End)) { amounts() }
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { identity() }
                    amounts()
                }
            }
        }
        if (comment.isNotBlank()) Text(comment, Modifier.testTag("expense_detail_comment"),
            style = MaterialTheme.typography.bodyMedium, color = secondary)
        HorizontalDivider(Modifier.padding(top = 10.dp).testTag("expense_detail_separator"))
    }
}

@Composable
internal fun ExpenseCategories(
    items: List<CategoryBreakdownItem>,
    total: Long,
    currency: String,
    expanded: String?,
    onExpand: (String?) -> Unit,
    details: @Composable (Int, Color) -> Unit,
) {
    val palette = financeColors.chart
    val indices = chartColorIndices(items.size, palette.size)
    FinanceCharts.CategoryRing(items, formatMoney(total, currency), expanded, currency)
    FinanceCharts.CategoryBreakdownBars(
        items,
        isExpanded = { items[it].key == expanded },
        onCategoryClick = { index -> onExpand(items[index].key.takeUnless { it == expanded }) },
        details = { index ->
            if (items[index].key == expanded) details(index, palette[indices[index]])
        },
    )
}

private const val PreviewCount = 3

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ExpensePreview(
    category: CategoryBreakdownItem,
    currency: String,
    color: Color,
    entries: List<T>,
    memberCount: Int? = null,
    period: String? = null,
    row: @Composable (T) -> Unit,
) {
    var showAll by rememberSaveable(category.key) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).drawBehind {
        drawLine(color, Offset.Zero, Offset(0f, size.height), strokeWidth = 3.dp.toPx())
    }.padding(start = 16.dp)) {
        entries.take(PreviewCount).forEach { row(it) }
        if (entries.size > PreviewCount) {
            TextButton(onClick = { showAll = true }, modifier = Modifier.fillMaxWidth().testTag("report_show_all")) {
                Text(pluralStringResource(R.plurals.report_all, entries.size, entries.size), Modifier.weight(1f))
                FinanceIcon(R.drawable.ic_finance_next)
            }
        }
    }
    if (showAll && entries.size > PreviewCount) {
        Dialog(onDismissRequest = { showAll = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                val listState = rememberLazyListState()
                val pastSummary by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { showAll = false }, modifier = Modifier.testTag("report_list_back")) {
                            FinanceIcon(R.drawable.ic_finance_next, Modifier.rotate(180f), stringResource(R.string.family_back))
                        }
                        Text(
                            if (pastSummary) category.label else stringResource(
                                if (memberCount != null) R.string.family_open else R.string.reports_categories,
                            ),
                            modifier = Modifier.testTag("report_list_title"),
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                    LazyColumn(Modifier.fillMaxSize().testTag("report_all_expenses"), state = listState) {
                        item {
                            if (period != null) Text(period, style = MaterialTheme.typography.bodyMedium)
                            val accent = balanceAccentColors(LocalAppTheme.current)
                            Surface(Modifier.fillMaxWidth().padding(vertical = 12.dp), shape = MaterialTheme.shapes.medium,
                                color = accent.background, contentColor = accent.foreground) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CategoryIcon(category.iconKey)
                                        Text(category.label, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                                        Text(categoryShare(category.share))
                                    }
                                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(formatMoney(category.valueMinorUnits, currency), style = MaterialTheme.typography.headlineSmall)
                                        if (memberCount != null) Text(pluralStringResource(R.plurals.report_members, memberCount, memberCount))
                                    }
                                }
                            }
                        }
                        itemsIndexed(entries) { index, entry ->
                            val corner = 12.dp
                            val top = if (index == 0) corner else 0.dp
                            val bottom = if (index == entries.lastIndex) corner else 0.dp
                            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(top, top, bottom, bottom)) {
                                Box(Modifier.padding(horizontal = 16.dp)) { row(entry) }
                            }
                        }
                    }
                }
            }
        }
    }
}
