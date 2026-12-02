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
import androidx.compose.material3.LinearProgressIndicator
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
import java.math.BigDecimal
import java.text.NumberFormat

data class FinanceBar(val label: String, val valueMinorUnits: Long, val color: Color)

data class FinanceBarGroup(val label: String, val bars: List<FinanceBar>)

data class CategoryBreakdownItem(val label: String, val valueMinorUnits: Long, val share: Float, val iconKey: String = "other")

/** Scales nonnegative chart magnitudes without integer multiplication or division by zero. */
fun normalizedBarFraction(value: Long, maximum: Long): Float =
    if (value <= 0L || maximum <= 0L) 0f
    else (value.toDouble() / maximum.toDouble()).coerceIn(0.0, 1.0).toFloat()

internal fun categorySweepAngle(share: Float): Float =
    if (share.isFinite()) share.coerceIn(0f, 1f) * 360f else 0f

object FinanceCharts {
    @Composable
    fun CategoryRing(items: List<CategoryBreakdownItem>, totalLabel: String) {
        val slices = items.filter { categorySweepAngle(it.share) > 0f }
        if (slices.isEmpty()) return
        val palette = financeColors.chart
        val indices = chartColorIndices(slices.size, palette.size)
        val track = MaterialTheme.colorScheme.surfaceContainerHighest
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(132.dp).testTag("report_category_ring").clearAndSetSemantics {}) {
                val diameter = size.minDimension
                val stroke = diameter * .15f
                val origin = Offset((size.width - diameter + stroke) / 2f, (size.height - diameter + stroke) / 2f)
                val arcSize = Size(diameter - stroke, diameter - stroke)
                drawArc(track, 0f, 360f, false, origin, arcSize, style = Stroke(stroke))
                var start = -90f
                slices.forEachIndexed { index, item ->
                    val sweep = categorySweepAngle(item.share).coerceAtMost(270f - start)
                    if (sweep > 0f) {
                        val gap = minOf(sweep * .16f, 1.6f)
                        drawArc(palette[indices[index]], start + gap / 2f, sweep - gap, false, origin, arcSize, style = Stroke(stroke))
                    }
                    start += sweep
                }
            }
        }
        Text(totalLabel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }

    @Composable
    fun GroupedColumnChart(groups: List<FinanceBarGroup>, modifier: Modifier = Modifier) {
        val maximum = groups.flatMap { it.bars }.maxOfOrNull { it.valueMinorUnits } ?: 0L
        val chartDescription = stringResource(R.string.chart_income_expense_comparison)

        Column(modifier.fillMaxWidth().testTag("comparison_horizontal").semantics { contentDescription = chartDescription; isTraversalGroup = true }, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                groups.forEach { group ->
                    Text(group.label, style = MaterialTheme.typography.titleMedium)
                    group.bars.forEach { bar ->
                        val amount = formatChartAmount(bar.valueMinorUnits)
                        val description = stringResource(R.string.chart_value_description, group.label, bar.label, amount)
                        Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${bar.label}: $amount", style = MaterialTheme.typography.bodyMedium)
                            LinearProgressIndicator(progress = { normalizedBarFraction(bar.valueMinorUnits, maximum) }, modifier = Modifier.fillMaxWidth().height(20.dp), color = bar.color, trackColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                        }
                    }
                }
        }
    }

    @Composable
    fun CategoryBreakdownBars(items: List<CategoryBreakdownItem>, modifier: Modifier = Modifier,
        onCategoryClick: ((Int) -> Unit)? = null,
        isExpanded: (Int) -> Boolean = { false },
        details: @Composable (Int) -> Unit = {},
    ) {
        val palette = financeColors.chart
        val indices = chartColorIndices(items.size, palette.size)
        val chartDescription = stringResource(R.string.chart_category_breakdown)
        val locale = LocalConfiguration.current.locales[0]
        val percentFormat = NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 1 }
        Column(
            modifier = modifier.fillMaxWidth().semantics {
                contentDescription = chartDescription
                isTraversalGroup = true
            },
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items.forEachIndexed { index, item ->
                val amount = formatChartAmount(item.valueMinorUnits)
                val share = percentFormat.format(if (item.share.isFinite()) item.share.coerceIn(0f, 1f) else 0f)
                val shareLabel = stringResource(R.string.chart_category_share, share)
                val description = stringResource(R.string.chart_category_description, item.label, amount, shareLabel)
                val expanded = isExpanded(index)
                val disclosure = stringResource(if (expanded) R.string.chart_category_expanded else R.string.chart_category_collapsed)
                Column {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .then(if (onCategoryClick != null) Modifier.heightIn(min = 48.dp)
                            .clickable(role = androidx.compose.ui.semantics.Role.Button) { onCategoryClick(index) } else Modifier)
                        .clearAndSetSemantics {
                            contentDescription = description
                            if (onCategoryClick != null) stateDescription = disclosure
                        },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.personalfinance.tracker.ui.categories.CategoryIcon(item.iconKey)
                        Text(item.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(amount, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        if (onCategoryClick != null) {
                            FinanceIcon(
                                if (expanded) R.drawable.ic_finance_collapse else R.drawable.ic_finance_expand,
                                Modifier.size(20.dp),
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { categorySweepAngle(item.share) / 360f },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = palette[indices[index]],
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    Text(shareLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                details(index)
                }
            }
        }
    }
}

private fun formatChartAmount(minorUnits: Long): String =
    BigDecimal.valueOf(minorUnits, 2).setScale(2).toPlainString()
