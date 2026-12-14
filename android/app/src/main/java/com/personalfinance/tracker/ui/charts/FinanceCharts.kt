package com.personalfinance.tracker.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.stateDescription
import com.personalfinance.tracker.ui.theme.financeColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import com.personalfinance.tracker.ui.categories.CategoryIcon
import com.personalfinance.tracker.ui.common.formatMoney
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.personalfinance.tracker.R
import com.personalfinance.tracker.ui.common.FinanceIcon
import java.text.NumberFormat

data class FinanceBar(val label: String, val valueMinorUnits: Long, val color: Color)

data class FinanceBarGroup(val label: String, val bars: List<FinanceBar>)

data class CategoryBreakdownItem(val label: String, val valueMinorUnits: Long, val share: Float, val iconKey: String = "other", val key: String = label)

/** Scales nonnegative chart magnitudes without integer multiplication or division by zero. */
fun normalizedBarFraction(value: Long, maximum: Long): Float =
    if (value <= 0L || maximum <= 0L) 0f
    else (value.toDouble() / maximum.toDouble()).coerceIn(0.0, 1.0).toFloat()

internal fun categorySweepAngle(share: Float): Float =
    if (share.isFinite()) share.coerceIn(0f, 1f) * 360f else 0f

@Composable
internal fun categoryShare(share: Float): String =
    NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0])
        .apply { maximumFractionDigits = 1 }
        .format(if (share.isFinite()) share.coerceIn(0f, 1f) else 0f)

object FinanceCharts {
    @Composable
    fun CategoryRing(
        items: List<CategoryBreakdownItem>,
        totalLabel: String,
        selectedKey: String? = null,
        currency: String? = null,
    ) {
        if (items.isEmpty()) return
        val palette = financeColors.chart
        val indices = chartColorIndices(items.size, palette.size)
        val track = MaterialTheme.colorScheme.surfaceContainerHighest
        val selected = items.indexOfFirst { it.key == selectedKey }
        val focused = items.getOrNull(selected)
        val ring: @Composable () -> Unit = {
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(116.dp).testTag("report_category_ring").clearAndSetSemantics {}) {
                    val diameter = size.minDimension
                    val stroke = diameter * .14f
                    val origin = Offset((size.width - diameter + stroke) / 2f, (size.height - diameter + stroke) / 2f)
                    val arcSize = Size(diameter - stroke, diameter - stroke)
                    drawArc(track, 0f, 360f, false, origin, arcSize, style = Stroke(stroke))
                    var start = -90f
                    items.forEachIndexed { index, item ->
                        val sweep = categorySweepAngle(item.share).coerceAtMost(270f - start)
                        if (sweep > 0f) {
                            val gap = if (items.size == 1) 0f else minOf(sweep * .16f, 1.6f)
                            val color = palette[indices[index]]
                            drawArc(if (focused == null || index == selected) color else color.copy(alpha = .22f),
                                start + gap / 2f, sweep - gap, false, origin, arcSize, style = Stroke(stroke))
                        }
                        start += sweep
                    }
                }
                if (focused != null) {
                    CompositionLocalProvider(LocalContentColor provides palette[indices[selected]]) {
                        CategoryIcon(focused.iconKey, Modifier.testTag("report_ring_focus"))
                    }
                }
            }
        }
        val label: @Composable () -> Unit = {
            Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(focused?.label ?: stringResource(R.string.report_total), style = MaterialTheme.typography.titleMedium)
                Text(if (focused != null) formatMoney(focused.valueMinorUnits, currency) else totalLabel,
                    style = MaterialTheme.typography.titleLarge)
                Text(if (focused != null) stringResource(R.string.chart_category_share, categoryShare(focused.share))
                    else stringResource(R.string.report_categories_count, items.size),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth < 136.dp + 170.dp * LocalDensity.current.fontScale) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { ring(); label() }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ring()
                    label()
                }
            }
        }
    }

    @Composable
    fun GroupedColumnChart(
        groups: List<FinanceBarGroup>,
        modifier: Modifier = Modifier,
        compact: Boolean = false,
    ) {
        val maximum = groups.flatMap { it.bars }.maxOfOrNull { it.valueMinorUnits } ?: 0L
        val chartDescription = stringResource(R.string.chart_income_expense_comparison)
        Column(modifier.fillMaxWidth().testTag("comparison_horizontal").semantics {
            contentDescription = chartDescription
            isTraversalGroup = true
        }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            groups.forEach { group ->
                if (!compact) Text(group.label, style = MaterialTheme.typography.titleMedium)
                group.bars.forEach { bar ->
                    val amount = formatMoney(bar.valueMinorUnits)
                    val description = stringResource(R.string.chart_value_description, group.label, bar.label, amount)
                    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val label = if (compact) group.label else bar.label
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            if (maxWidth < (130 + amount.length * 10).dp * LocalDensity.current.fontScale) {
                                Column {
                                    Text(label)
                                    Text(amount, style = MaterialTheme.typography.titleMedium)
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(label, Modifier.weight(1f))
                                    Text(amount, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                        val fraction = normalizedBarFraction(bar.valueMinorUnits, maximum)
                        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                            if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).height(10.dp).background(bar.color))
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun CategoryBreakdownBars(
        items: List<CategoryBreakdownItem>,
        modifier: Modifier = Modifier,
        onCategoryClick: ((Int) -> Unit)? = null,
        isExpanded: (Int) -> Boolean = { false },
        details: @Composable (Int) -> Unit = {},
    ) {
        val palette = financeColors.chart
        val indices = chartColorIndices(items.size, palette.size)
        val chartDescription = stringResource(R.string.chart_category_breakdown)
        Column(modifier.fillMaxWidth().semantics {
            contentDescription = chartDescription
            isTraversalGroup = true
        }) {
            items.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider()
                val amount = formatMoney(item.valueMinorUnits)
                val share = categoryShare(item.share)
                val shareLabel = stringResource(R.string.chart_category_share, share)
                val description = stringResource(R.string.chart_category_description, item.label, amount, shareLabel)
                val expanded = isExpanded(index)
                val disclosure = stringResource(if (expanded) R.string.chart_category_expanded else R.string.chart_category_collapsed)
                val color = palette[indices[index]]
                BoxWithConstraints(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .then(if (expanded) Modifier.background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small) else Modifier)
                        .then(if (onCategoryClick != null) Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) {
                            onCategoryClick(index)
                        } else Modifier)
                        .clearAndSetSemantics {
                            contentDescription = description
                            if (onCategoryClick != null) stateDescription = disclosure
                        }.padding(vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val stack = maxWidth < 60.dp + (140 + amount.length * 10).dp * LocalDensity.current.fontScale
                    Column(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompositionLocalProvider(LocalContentColor provides color) { CategoryIcon(item.iconKey) }
                            if (stack) {
                                Text(share, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                            } else {
                                Text(item.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text(share, style = MaterialTheme.typography.labelMedium)
                                Text(amount, style = MaterialTheme.typography.titleMedium)
                            }
                            if (onCategoryClick != null) {
                                FinanceIcon(if (expanded) R.drawable.ic_finance_collapse else R.drawable.ic_finance_expand,
                                    Modifier.size(20.dp))
                            }
                        }
                        if (stack) {
                            Text(item.label, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium)
                            Text(amount, Modifier.fillMaxWidth(), textAlign = TextAlign.End, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                details(index)
            }
        }
    }
}
