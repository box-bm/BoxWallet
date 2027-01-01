@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.boxdev.boxwallet.ui.components

import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.Fill
import com.boxdev.boxwallet.ui.theme.progressTrack
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.domain.model.AccountColor
import com.boxdev.boxwallet.domain.model.BudgetProgress
import com.boxdev.boxwallet.domain.model.BudgetState
import com.boxdev.boxwallet.ui.theme.BoxTheme
import com.boxdev.boxwallet.ui.theme.container
import com.boxdev.boxwallet.ui.theme.onContainer
import com.boxdev.boxwallet.util.DateFormats
import com.boxdev.boxwallet.util.categoryIconVector
import com.boxdev.boxwallet.util.rememberCurrencyFormatter
import java.time.YearMonth

/** The state's color: spending past the limit wears the expense role, never `error`. */
@Composable
fun BudgetState?.accent(): Color = when (this) {
    BudgetState.EXCEEDED -> BoxTheme.money.expense
    BudgetState.NEAR -> MaterialTheme.colorScheme.tertiary
    BudgetState.OK, null -> MaterialTheme.colorScheme.primary
}

/** A budget's icon on its color, always a circle: the other silhouettes belong to categories. */
@Composable
fun BudgetBadge(
    icon: String,
    color: AccountColor,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    interactionSource: MutableInteractionSource? = null,
) = CategoryBadge(
    category = null,
    fallbackIcon = categoryIconVector(icon),
    fallbackContainer = color.container(),
    fallbackContent = color.onContainer(),
    size = size,
    interactionSource = interactionSource,
    modifier = modifier,
)

/**
 * How much of the limit is spent, then, lighter, how much is committed; full from 100% on. Silent for screen
 * readers, which get the amounts.
 */
@Composable
fun BudgetLimitBar(progress: BudgetProgress, modifier: Modifier = Modifier) {
    val spent by animateFloatAsState(
        targetValue = progress.usedShare.coerceIn(0f, 1f),
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "budgetShare",
    )
    val committed by animateFloatAsState(
        targetValue = progress.committedShare,
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "budgetCommitted",
    )
    val accent = progress.state.accent()
    val track = MaterialTheme.colorScheme.progressTrack(BoxTheme.cardColor)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).clearAndSetSemantics {}) {
        val stroke = 1.5.dp.toPx()
        // What is only committed is drawn hollow, so it differs from what was spent by shape and not by shade.
        fun segment(from: Float, to: Float, hollow: Boolean) {
            val start = from.coerceIn(0f, 1f) * size.width
            val width = to.coerceIn(0f, 1f) * size.width - start
            if (width <= 0f) return
            val x = if (rtl) size.width - start - width else start
            val inset = if (hollow) stroke / 2 else 0f
            drawRoundRect(
                color = accent,
                topLeft = Offset(x + inset, inset),
                size = Size((width - 2 * inset).coerceAtLeast(0f), size.height - 2 * inset),
                cornerRadius = CornerRadius(size.height / 2),
                style = if (hollow) Stroke(stroke) else Fill,
            )
        }
        drawRect(track)
        val gap = if (spent > 0f) 2.dp.toPx() / size.width else 0f
        if (committed > 0f) segment(spent + gap, spent + committed, hollow = true)
        segment(0f, spent, hollow = false)
        // The dot marks the whole limit, like the other progress bars.
        val dot = size.height / 4
        if (size.width * (1f - spent - committed) > size.height) {
            drawCircle(accent, dot, Offset(if (rtl) size.height / 2 else size.width - size.height / 2, size.height / 2))
        }
    }
}

/** "Q800 left", "Q120 over" or what is committed will pass the limit by, with an icon once it needs attention so color is never the only sign. */
@Composable
fun BudgetStatusText(progress: BudgetProgress, modifier: Modifier = Modifier) {
    val remaining = progress.remainingMinor ?: return
    val formatter = rememberCurrencyFormatter()
    val expectedOver = progress.expectedOverMinor
    // Money already committed isn't left to spend: passing the limit because of it calls for the same attention as being near.
    val state = if (expectedOver != null && progress.state == BudgetState.OK) BudgetState.NEAR else progress.state
    val color = if (state == BudgetState.OK) MaterialTheme.colorScheme.onSurfaceVariant else state.accent()
    val icon = when (state) {
        BudgetState.EXCEEDED -> Icons.Outlined.ErrorOutline
        BudgetState.NEAR -> Icons.Outlined.WarningAmber
        else -> null
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(
            when {
                expectedOver != null -> stringResource(R.string.budget_expected_over, formatter.formatMain(expectedOver))
                remaining >= 0 -> stringResource(R.string.budget_remaining, formatter.formatMain(remaining))
                else -> stringResource(R.string.budget_over, formatter.formatMain(-remaining))
            },
            style = BoxTheme.moneyType.small,
            color = color,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A budget in a month: its bar, spent of the limit, what is left or exceeded, and what is committed. */
@Composable
fun BudgetCard(progress: BudgetProgress, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val formatter = rememberCurrencyFormatter()
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        color = BoxTheme.cardColor,
        shape = MaterialTheme.shapes.extraLarge,
        interactionSource = interaction,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                BudgetBadge(progress.budget.icon, progress.budget.color, interactionSource = interaction)
                Column(Modifier.weight(1f)) {
                    Text(
                        progress.budget.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    progress.limitMinor?.let { limit ->
                        Text(
                            stringResource(
                                R.string.budget_spent_of_limit, formatter.formatMain(progress.spentMinor), formatter.formatMain(limit),
                            ),
                            style = BoxTheme.moneyType.small,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                progress.percent?.let {
                    Text(
                        stringResource(R.string.budget_percent, it),
                        style = MaterialTheme.typography.titleMedium,
                        color = progress.state.accent(),
                    )
                }
            }
            BudgetLimitBar(progress)
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                BudgetStatusText(progress)
                if (progress.committedMinor > 0) {
                    Text(
                        stringResource(R.string.budget_committed_amount, formatter.formatMain(progress.committedMinor)),
                        style = BoxTheme.moneyType.small,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
