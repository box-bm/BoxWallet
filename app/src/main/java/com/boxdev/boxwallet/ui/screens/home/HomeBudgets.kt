@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.boxdev.boxwallet.ui.screens.home

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.domain.model.BudgetProgress
import com.boxdev.boxwallet.ui.components.BudgetBadge
import com.boxdev.boxwallet.ui.components.BudgetLimitBar
import com.boxdev.boxwallet.ui.components.BudgetStatusText
import com.boxdev.boxwallet.ui.components.Panel
import com.boxdev.boxwallet.ui.components.SectionHeader
import com.boxdev.boxwallet.ui.components.segmentShapes
import com.boxdev.boxwallet.ui.theme.BoxTheme

/** How many budgets Home lists. */
internal const val HOME_BUDGETS = 3

/** The budgets closest to their limit, one line each; with none active, an invitation to create one. */
@Composable
fun HomeBudgets(
    budgets: List<BudgetProgress>,
    /** True when there is a list to see, archived budgets included. */
    hasAny: Boolean,
    onOpenBudget: (Long) -> Unit,
    onSeeAll: () -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SectionHeader(
            title = stringResource(R.string.budgets_title),
            actionLabel = stringResource(R.string.home_see_all).takeIf { hasAny },
            onAction = onSeeAll,
        )
        if (budgets.isEmpty()) {
            Panel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.budget_empty_message), style = MaterialTheme.typography.bodyLarge)
                    FilledTonalButton(onClick = onCreate, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.budget_create)) }
                }
            }
            return
        }
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            budgets.forEachIndexed { index, progress ->
                val interaction = remember { MutableInteractionSource() }
                SegmentedListItem(
                    onClick = { onOpenBudget(progress.budget.id) },
                    shapes = segmentShapes(index, budgets.size),
                    colors = ListItemDefaults.colors(containerColor = BoxTheme.cardColor),
                    interactionSource = interaction,
                    leadingContent = { BudgetBadge(progress.budget.icon, progress.budget.color, interactionSource = interaction) },
                    supportingContent = { BudgetLimitBar(progress, Modifier.padding(top = 8.dp, bottom = 4.dp)) },
                ) {
                    // What is left moves under the name when both don't fit, so a large font cuts neither.
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(progress.budget.name, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 8.dp))
                        BudgetStatusText(progress)
                    }
                }
            }
        }
    }
}
