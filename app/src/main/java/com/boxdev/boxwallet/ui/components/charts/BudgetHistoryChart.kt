package com.boxdev.boxwallet.ui.components.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.domain.model.BudgetProgress
import com.boxdev.boxwallet.domain.model.BudgetState
import com.boxdev.boxwallet.ui.components.AmountText
import com.boxdev.boxwallet.ui.components.mainMoney
import com.boxdev.boxwallet.ui.theme.BoxTheme
import com.boxdev.boxwallet.util.DateFormats
import com.boxdev.boxwallet.util.rememberCurrencyFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * Spent per month as bars, each under a line at that month's own limit; a bar past its limit takes the
 * expense role. Tap a month to read its amounts above the plot; the last month starts selected.
 */
@Composable
fun BudgetHistoryChart(data: List<BudgetProgress>, modifier: Modifier = Modifier, plotHeight: Dp = 160.dp) {
    if (data.isEmpty()) return
    var selected by remember(data.first().month, data.size) { mutableIntStateOf(data.lastIndex) }
    val formatter = rememberCurrencyFormatter()
    val reveal = rememberChartReveal(data.first().month)
    val measurer = rememberTextMeasurer()
    val within = MaterialTheme.colorScheme.primary
    val over = BoxTheme.money.expense
    val withinMuted = mutedOnCard(within)
    val overMuted = mutedOnCard(over)
    val limitColor = MaterialTheme.colorScheme.onSurface
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    val axisStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val selectedAxisStyle = axisStyle.copy(color = MaterialTheme.colorScheme.onSurface)
    val previousLabel = stringResource(R.string.chart_a11y_previous)
    val nextLabel = stringResource(R.string.chart_a11y_next)

    val point = data[selected]
    val monthName = point.month.format(DateFormats.monthYear).replaceFirstChar { it.titlecase() }
    val limitText = point.limitMinor?.let { stringResource(R.string.budget_history_limit, formatter.formatMain(it)) }
        ?: stringResource(R.string.budget_history_no_limit)
    val max = data.maxOf { maxOf(it.spentMinor, it.limitMinor ?: 0L) }.coerceAtLeast(1L)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(monthName, style = MaterialTheme.typography.titleMedium)
                Text(limitText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AmountText(
                amount = mainMoney(point.spentMinor),
                color = if (point.state == BudgetState.EXCEEDED) over else MaterialTheme.colorScheme.onSurface,
            )
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(plotHeight)
                .semantics {
                    contentDescription = "$monthName: ${formatter.formatMain(point.spentMinor)}. $limitText"
                    customActions = listOf(
                        CustomAccessibilityAction(previousLabel) { (selected > 0).also { if (it) selected-- } },
                        CustomAccessibilityAction(nextLabel) { (selected < data.lastIndex).also { if (it) selected++ } },
                    )
                }
                .pointerInput(data.size) {
                    detectTapGestures { selected = (it.x / (size.width / data.size)).toInt().coerceIn(0, data.lastIndex) }
                },
        ) {
            val plotH = size.height - 22.dp.toPx()
            // Headroom, so a limit line at the top isn't cut.
            val scaleH = plotH - 6.dp.toPx()
            val slot = size.width / data.size
            val barW = (slot * 0.5f).coerceAtMost(32.dp.toPx())
            drawRoundRect(
                highlight,
                topLeft = Offset(slot * selected + slot * 0.06f, 0f),
                size = Size(slot * 0.88f, plotH),
                cornerRadius = CornerRadius(10.dp.toPx()),
            )
            data.forEachIndexed { i, month ->
                val center = slot * i + slot / 2f
                val exceeded = month.state == BudgetState.EXCEEDED
                if (month.spentMinor > 0) {
                    drawTopRoundedBar(
                        color = when {
                            i == selected -> if (exceeded) over else within
                            else -> if (exceeded) overMuted else withinMuted
                        },
                        left = center - barW / 2f,
                        bottom = plotH,
                        width = barW,
                        height = (month.spentMinor.toDouble() / max * scaleH).toFloat().coerceAtLeast(3.dp.toPx()) * reveal(),
                        radius = 8.dp.toPx(),
                    )
                }
                month.limitMinor?.let { limit ->
                    val y = plotH - (limit.toDouble() / max * scaleH).toFloat()
                    drawLine(
                        limitColor, Offset(center - slot * 0.38f, y), Offset(center + slot * 0.38f, y),
                        strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round,
                    )
                }
                val label = measurer.measure(
                    month.month.month.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault()),
                    if (i == selected) selectedAxisStyle else axisStyle,
                )
                drawText(label, topLeft = Offset(center - label.size.width / 2f, size.height - label.size.height))
            }
        }
    }
}
