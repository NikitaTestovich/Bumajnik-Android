package com.personalfinance.tracker.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.personalfinance.tracker.R
import com.personalfinance.tracker.domain.model.Category
import com.personalfinance.tracker.domain.model.FinanceTransaction
import com.personalfinance.tracker.domain.model.TransactionType
import com.personalfinance.tracker.domain.time.FinanceDateFormat
import com.personalfinance.tracker.ui.categories.CategoryIcon
import com.personalfinance.tracker.ui.common.FinanceIcon
import com.personalfinance.tracker.ui.common.formatMoney
import com.personalfinance.tracker.ui.theme.LocalAppTheme
import com.personalfinance.tracker.ui.theme.balanceAccentColors
import com.personalfinance.tracker.ui.theme.financeColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MonthHeader(date: LocalDate, customize: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val title = date.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
        .replaceFirstChar { it.titlecase(locale) }
    FlowRow(
        Modifier.fillMaxWidth().testTag("home_month_header"),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        FilledTonalButton(
            onClick = customize,
            modifier = Modifier.heightIn(min = 48.dp).testTag("home_customize"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) {
            FinanceIcon(R.drawable.ic_finance_settings, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.home_customize))
        }
    }
}

@Composable
internal fun SpendingMeter(income: Long, expense: Long, currency: String) {
    val share = spendingShare(income, expense, LocalConfiguration.current.locales[0]) ?: return
    val accent = balanceAccentColors(LocalAppTheme.current)
    val label = if (share.over) {
        stringResource(R.string.home_overspent, share.percent, formatMoney(expense - income, currency))
    } else {
        stringResource(R.string.home_spent, share.percent)
    }
    Column(Modifier.fillMaxWidth().testTag("home_spending"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(accent.positive)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(share.fraction).background(accent.negative))
            if (share.fraction > 0f && share.fraction < 1f) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(share.fraction)) {
                    Spacer(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(2.dp).background(accent.background))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.size(9.dp).background(accent.negative, CircleShape))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = accent.foreground)
        }
    }
}

@Composable
internal fun LatestEntry(entry: FinanceTransaction, category: Category?, language: String) {
    val income = entry.type == TransactionType.INCOME
    val color = if (income) financeColors.income else financeColors.expense
    val title = stringResource(if (income) R.string.latest_income else R.string.latest_expense)
    val amount = formatMoney(if (income) entry.money.minorUnits else -entry.money.minorUnits, entry.money.currencyCode, signed = true)
    val date = FinanceDateFormat.format(entry.date)
    val label = category?.let { if (language == "ru") it.nameRu ?: it.nameEn else it.nameEn ?: it.nameRu }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stack = maxWidth < 270.dp || LocalDensity.current.fontScale > 1.15f || amount.length > 16
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompositionLocalProvider(LocalContentColor provides color) {
                    Box(
                        Modifier.size(24.dp).border(2.dp, color, CircleShape)
                            .testTag(if (income) "latest_plus" else "latest_minus"),
                        contentAlignment = Alignment.Center,
                    ) {
                        FinanceIcon(if (income) R.drawable.ic_finance_add else R.drawable.ic_finance_remove, Modifier.size(18.dp))
                    }
                }
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (!stack) LatestAmount(amount, color)
            }
            if (stack) LatestAmount(amount, color)
            if (!income && category != null && !label.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryIcon(category.iconKey, Modifier.size(18.dp))
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!stack && entry.comment.isNotBlank()) Text(entry.comment, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(date, style = MaterialTheme.typography.bodySmall)
            }
            if (stack && entry.comment.isNotBlank()) Text(entry.comment, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun LatestAmount(amount: String, color: androidx.compose.ui.graphics.Color) {
    Text(amount, Modifier.testTag("latest_amount"), color = color, textAlign = TextAlign.End,
        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
}

@Composable
internal fun HomeLink(label: String, onClick: () -> Unit) {
    TextButton(onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
        contentPadding = PaddingValues(0.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Start)
        FinanceIcon(R.drawable.ic_finance_next, Modifier.size(20.dp))
    }
}

@Composable
internal fun QuickActions(expense: () -> Unit, income: () -> Unit) {
    val theme = LocalAppTheme.current
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(false, true).forEach { isIncome ->
            Button(
                onClick = if (isIncome) income else expense,
                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 54.dp),
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                colors = if (theme.id == 8) ButtonDefaults.buttonColors(
                    containerColor = financeColors.latest, contentColor = financeColors.latestInk,
                ) else ButtonDefaults.buttonColors(),
            ) {
                FinanceIcon(if (isIncome) R.drawable.ic_finance_add else R.drawable.ic_finance_remove, Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(if (isIncome) R.string.home_add_income else R.string.home_add_expense), textAlign = TextAlign.Center)
            }
        }
    }
}
