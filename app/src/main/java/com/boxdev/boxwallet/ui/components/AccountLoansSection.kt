@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.boxdev.boxwallet.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.domain.model.Loan

/**
 * An account's loans under its balance: one row per open loan, paid-off ones folded behind "Show settled (n)".
 * Nothing shows without loans; a new one starts from the screen's floating button.
 */
@Composable
fun AccountLoansSection(
    /** Keys the "show settled" choice, so another account's detail starts folded. */
    accountId: Long,
    active: List<Loan>,
    settled: List<Loan>,
    onOpenLoan: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (active.isEmpty() && settled.isEmpty()) return
    var showSettled by rememberSaveable(accountId) { mutableStateOf(false) }
    val shown = if (showSettled) active + settled else active
    Column(modifier) {
        SectionHeader(
            title = stringResource(R.string.account_loans_title),
            actionLabel = if (settled.isNotEmpty()) {
                if (showSettled) stringResource(R.string.account_loans_hide_settled)
                else stringResource(R.string.account_loans_show_settled, settled.size)
            } else null,
            onAction = { showSettled = !showSettled },
        )
        shown.forEachIndexed { index, loan ->
            LoanRow(loan = loan, index = index, count = shown.size, onClick = { onOpenLoan(loan.id) })
        }
    }
}
