@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.boxdev.boxwallet.ui.screens.budgets

import com.boxdev.boxwallet.ui.components.rememberHideOnScroll
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import com.boxdev.boxwallet.ui.components.solidTopBarColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.ui.components.BackButton
import com.boxdev.boxwallet.ui.components.BudgetBadge
import com.boxdev.boxwallet.ui.components.BudgetCard
import com.boxdev.boxwallet.ui.components.EmptyState
import com.boxdev.boxwallet.ui.components.MonthSwitcher
import com.boxdev.boxwallet.ui.components.SectionHeader
import com.boxdev.boxwallet.ui.components.segmentShapes
import com.boxdev.boxwallet.ui.theme.BoxTheme
import java.time.YearMonth

/** The active budgets of a month, with arrows to other months, and the archived ones at the end. */
@Composable
fun BudgetsScreen(
    onNavigateBack: () -> Unit,
    onOpenBudget: (Long, YearMonth?) -> Unit,
    onNewBudget: () -> Unit,
    viewModel: BudgetsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val margin = BoxTheme.layout.margin
    val fullRow: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

    val fabScroll = rememberHideOnScroll()
    Scaffold(
        modifier = Modifier.nestedScroll(fabScroll),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.budgets_title)) },
                navigationIcon = { BackButton(onNavigateBack) },
                colors = solidTopBarColors(),
            )
        },
        floatingActionButton = {
            // The empty state has its own button for it.
            AnimatedVisibility(
                visible = !uiState.isLoading && !uiState.isEmpty && fabScroll.visible,
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut(),
            ) {
                ExtendedFloatingActionButton(
                    onClick = onNewBudget,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.budget_new)) },
                )
            }
        },
    ) { padding ->
        when {
            uiState.isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { LoadingIndicator() }

            uiState.isEmpty -> EmptyState(
                icon = Icons.Outlined.Savings,
                title = stringResource(R.string.budget_empty_title),
                message = stringResource(R.string.budget_empty_message),
                action = {
                    Button(onClick = onNewBudget, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.budget_create)) }
                },
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
            )

            // As many columns as fit, so an unfolded phone or a tablet shows cards side by side.
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 340.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = margin, end = margin,
                    top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "month", span = fullRow) {
                    MonthSwitcher(
                        month = uiState.month,
                        onChange = viewModel::showMonth,
                        hasPrevious = uiState.month > uiState.range.first,
                        hasNext = uiState.month < uiState.range.last,
                    )
                }
                if (uiState.budgets.isEmpty()) {
                    item(key = "month_empty", span = fullRow) {
                        EmptyState(icon = Icons.Outlined.Savings, title = stringResource(R.string.budget_month_empty))
                    }
                }
                items(
                    uiState.budgets,
                    key = { it.budget.id },
                    span = { if (it.budget.isGlobal) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                ) { progress ->
                    BudgetCard(
                        progress,
                        onClick = { onOpenBudget(progress.budget.id, progress.month) },
                        modifier = Modifier.animateItem(),
                    )
                }
                if (uiState.archived.isNotEmpty()) {
                    item(key = "archived", span = fullRow) {
                        SectionHeader(stringResource(R.string.budget_archived_section), Modifier.padding(top = 16.dp))
                    }
                    item(key = "archived_rows", span = fullRow) {
                        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                            uiState.archived.forEachIndexed { index, budget ->
                                SegmentedListItem(
                                    onClick = { onOpenBudget(budget.id, null) },
                                    shapes = segmentShapes(index, uiState.archived.size),
                                    colors = ListItemDefaults.colors(containerColor = BoxTheme.cardColor),
                                    leadingContent = { BudgetBadge(budget.icon, budget.color) },
                                ) { Text(budget.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            }
                        }
                    }
                }
            }
        }
    }
}
