@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.boxdev.boxwallet.ui.screens.loans

import com.boxdev.boxwallet.domain.model.LoanTotals
import com.boxdev.boxwallet.ui.navigation.TabReselectEffect
import com.boxdev.boxwallet.ui.navigation.NavRoutes
import com.boxdev.boxwallet.ui.components.mainMoney
import com.boxdev.boxwallet.ui.components.AppSearchBar
import com.boxdev.boxwallet.ui.components.AmountText
import com.boxdev.boxwallet.ui.components.AmountKind
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Surface
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.domain.model.Loan
import com.boxdev.boxwallet.ui.components.EmptyState
import com.boxdev.boxwallet.ui.components.LoanCard
import com.boxdev.boxwallet.ui.components.SectionHeader
import com.boxdev.boxwallet.ui.theme.BoxTheme

/**
 * The Loans tab: what is outstanding in each direction, then what people owe me, what I owe and the settled
 * ones. Tapping a loan opens its detail; the shell's floating button adds one.
 */
@Composable
fun LoansScreen(
    onNavigateToSearch: () -> Unit,
    onOpenLoan: (Long) -> Unit,
    viewModel: LoansViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val groups = uiState.groups
    val margin = BoxTheme.layout.margin

    val listState = rememberLazyListState()
    TabReselectEffect(NavRoutes.Loans.route) { listState.animateScrollToItem(0) }
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
        topBar = {
            AppSearchBar(onClick = onNavigateToSearch)
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }

                groups.isEmpty -> EmptyState(
                    icon = Icons.Outlined.Payments,
                    title = stringResource(R.string.loans_no_loans),
                    message = stringResource(R.string.loans_add_from_account),
                    modifier = Modifier.padding(top = 48.dp),
                )

                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    // The bottom clears the floating button.
                    contentPadding = PaddingValues(start = margin, end = margin, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (groups.owedToMe.isNotEmpty() || groups.iOwe.isNotEmpty()) item(key = "totals") { LoanTotalsCard(uiState.totals) }
                    loanSection("owed", R.string.loans_group_owed_to_me, groups.owedToMe, onOpenLoan)
                    loanSection("owe", R.string.loans_group_i_owe, groups.iOwe, onOpenLoan)
                    loanSection("settled", R.string.loans_group_settled, groups.settled, onOpenLoan)
                }
            }
        }
    }
}

/** What is still open in each direction, never netted: money owed to me doesn't pay what I owe. */
@Composable
private fun LoanTotalsCard(totals: LoanTotals) {
    Surface(color = BoxTheme.cardColor, shape = MaterialTheme.shapes.extraLargeIncreased, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LoanTotal(stringResource(R.string.loan_left_to_collect), totals.toCollect, AmountKind.Income, Modifier.weight(1f))
            LoanTotal(stringResource(R.string.loan_left_to_pay), totals.toPay, AmountKind.Expense, Modifier.weight(1f))
        }
    }
}

@Composable
private fun LoanTotal(label: String, amount: Long, kind: AmountKind, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AmountText(mainMoney(amount), kind = kind, style = BoxTheme.moneyType.large, autoSize = true)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.loanSection(
    key: String,
    title: Int,
    loans: List<Loan>,
    onOpenLoan: (Long) -> Unit,
) {
    if (loans.isEmpty()) return
    item(key = "header_$key") { SectionHeader(title = stringResource(title)) }
    items(loans, key = { "${key}_${it.id}" }) { loan ->
        LoanCard(loan = loan, onClick = { onOpenLoan(loan.id) }, modifier = Modifier.animateItem())
    }
}
