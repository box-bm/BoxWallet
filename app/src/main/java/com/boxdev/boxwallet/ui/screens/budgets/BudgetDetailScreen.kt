@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.boxdev.boxwallet.ui.screens.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.domain.model.Budget
import com.boxdev.boxwallet.domain.model.BudgetProgress
import com.boxdev.boxwallet.domain.model.Transaction
import com.boxdev.boxwallet.ui.components.AmountText
import com.boxdev.boxwallet.ui.components.BackButton
import com.boxdev.boxwallet.ui.components.BudgetBadge
import com.boxdev.boxwallet.ui.components.BudgetLimitBar
import com.boxdev.boxwallet.ui.components.BudgetStatusText
import com.boxdev.boxwallet.ui.components.ConfirmDeleteDialog
import com.boxdev.boxwallet.ui.components.EmptyState
import com.boxdev.boxwallet.ui.components.MonthSwitcher
import com.boxdev.boxwallet.ui.components.PaneRow
import com.boxdev.boxwallet.ui.components.Panel
import com.boxdev.boxwallet.ui.components.SectionHeader
import com.boxdev.boxwallet.ui.components.TransactionItem
import com.boxdev.boxwallet.ui.components.accent
import com.boxdev.boxwallet.ui.components.charts.BudgetHistoryChart
import com.boxdev.boxwallet.ui.components.mainMoney
import com.boxdev.boxwallet.ui.theme.BoxTheme
import com.boxdev.boxwallet.util.rememberCurrencyFormatter

/**
 * A budget in one month: where it stands, its pace, the last six months, and the movements behind it.
 * Wide windows put the movements in a second column. Archiving, reactivating and deleting are in the menu.
 */
@Composable
fun BudgetDetailScreen(
    onNavigateBack: () -> Unit,
    onDeleted: () -> Unit,
    onEdit: (Long) -> Unit,
    onEditTransaction: (Long) -> Unit,
    onOpenInstallmentPlan: (Long) -> Unit,
    viewModel: BudgetDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val event by viewModel.event.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val currentOnDeleted by rememberUpdatedState(onDeleted)
    val progress = uiState.progress
    val budget = progress?.budget
    val twoPane = BoxTheme.layout.twoPane

    LaunchedEffect(event.deleted) { if (event.deleted) currentOnDeleted() }
    val message = event.message?.let { stringResource(it) }
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            viewModel.messageShown()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(budget?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onNavigateBack) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
                actions = {
                    if (budget != null) {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.action_more))
                            }
                            BudgetMenu(
                                budget = budget,
                                expanded = menuOpen,
                                onDismiss = { menuOpen = false },
                                onEdit = { onEdit(budget.id) },
                                onArchive = viewModel::archive,
                                onReactivate = viewModel::reactivate,
                                onDelete = { confirmDelete = true },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        when {
            uiState.isLoading || event.deleted ->
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { LoadingIndicator() }

            progress == null -> EmptyState(
                icon = Icons.Outlined.EventBusy,
                title = stringResource(R.string.budget_not_found),
                modifier = Modifier.padding(padding),
            )

            else -> {
                val overview: LazyListScope.() -> Unit = {
                    item(key = "month") {
                        MonthSwitcher(
                            month = uiState.month,
                            onChange = viewModel::showMonth,
                            hasPrevious = uiState.month > uiState.range.first,
                            hasNext = uiState.month < uiState.range.last,
                        )
                    }
                    item(key = "hero") { BudgetHero(progress, uiState.dailyAverageMinor, uiState.projectedMinor) }
                    item(key = "history") {
                        Panel(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text(stringResource(R.string.budget_history_title), style = MaterialTheme.typography.titleLarge)
                                BudgetHistoryChart(uiState.history)
                            }
                        }
                    }
                }
                val movements: LazyListScope.() -> Unit = {
                    if (progress.isFrozen) item(key = "frozen") { FrozenNote() }
                    movementSection(
                        "counted", R.string.budget_movements, uiState.movements.counted, uiState, onEditTransaction, onOpenInstallmentPlan,
                        firstSection = twoPane && !progress.isFrozen,
                    )
                    if (uiState.movements.counted.isEmpty()) {
                        item(key = "counted_empty") {
                            Text(
                                stringResource(R.string.budget_movements_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                            )
                        }
                    }
                    if (uiState.movements.committed.isNotEmpty()) {
                        movementSection(
                            "committed", R.string.budget_committed_movements, uiState.movements.committed, uiState,
                            onEditTransaction, onOpenInstallmentPlan,
                        )
                    }
                }
                val contentPadding = PaddingValues(
                    top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp,
                )
                PaneRow(
                    first = {
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
                            overview()
                            if (!twoPane) movements()
                        }
                    },
                    second = if (twoPane) {
                        { LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) { movements() } }
                    } else null,
                )
            }
        }
    }

    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.budget_delete_title),
            message = stringResource(R.string.budget_delete_message),
            onConfirm = viewModel::delete,
            onDismiss = { confirmDelete = false },
        )
    }
}

/** An archived budget is reactivated before it can be edited. */
@Composable
private fun BudgetMenu(
    budget: Budget,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onReactivate: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (budget.isArchived) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.budget_reactivate)) },
                onClick = { onDismiss(); onReactivate() },
            )
        } else {
            DropdownMenuItem(text = { Text(stringResource(R.string.budget_edit_title)) }, onClick = { onDismiss(); onEdit() })
            DropdownMenuItem(text = { Text(stringResource(R.string.budget_archive)) }, onClick = { onDismiss(); onArchive() })
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
            onClick = { onDismiss(); onDelete() },
        )
    }
}

@Composable
private fun BudgetHero(progress: BudgetProgress, dailyAverage: Long?, projected: Long?) {
    val formatter = rememberCurrencyFormatter()
    Panel(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLargeIncreased) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                BudgetBadge(progress.budget.icon, progress.budget.color, size = 56.dp)
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.budget_spent),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    AmountText(mainMoney(progress.spentMinor), style = BoxTheme.moneyType.large, autoSize = true)
                }
                progress.percent?.let {
                    Text(
                        stringResource(R.string.budget_percent, it),
                        style = MaterialTheme.typography.titleLarge,
                        color = progress.state.accent(),
                    )
                }
            }
            val limit = progress.limitMinor
            if (limit == null) {
                Text(
                    stringResource(R.string.budget_history_no_limit),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                BudgetLimitBar(progress)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BudgetStatusText(progress)
                    Text(
                        stringResource(R.string.budget_history_limit, formatter.formatMain(limit)),
                        style = BoxTheme.moneyType.small,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (progress.committedMinor > 0) Figure(R.string.budget_committed, progress.committedMinor)
            if (dailyAverage != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Figure(R.string.budget_daily_average, dailyAverage, Modifier.weight(1f))
                    if (projected != null) {
                        Figure(
                            R.string.budget_projection, projected, Modifier.weight(1f),
                            color = if (limit != null && projected > limit) BoxTheme.money.expense else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Figure(label: Int, minor: Long, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Column(modifier) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AmountText(mainMoney(minor), color = color, autoSize = true)
    }
}

@Composable
private fun FrozenNote() {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, top = 16.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text(
            stringResource(R.string.budget_frozen_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun LazyListScope.movementSection(
    key: String,
    title: Int,
    movements: List<Transaction>,
    uiState: BudgetDetailUiState,
    onEditTransaction: (Long) -> Unit,
    onOpenInstallmentPlan: (Long) -> Unit,
    firstSection: Boolean = false,
) {
    item(key = "${key}_header") {
        SectionHeader(stringResource(title), Modifier.padding(top = if (firstSection) 0.dp else 16.dp))
    }
    itemsIndexed(movements, key = { _, t -> "${key}_${t.id}" }) { index, transaction ->
        TransactionItem(
            transaction = transaction,
            category = transaction.categoryId?.let(uiState.categories::get),
            index = index,
            count = movements.size,
            installmentCount = transaction.installmentPlanId?.let(uiState.installmentCounts::get),
            onClick = {
                val plan = transaction.installmentPlanId
                if (plan != null) onOpenInstallmentPlan(plan) else onEditTransaction(transaction.id)
            },
            modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap),
        )
    }
}
