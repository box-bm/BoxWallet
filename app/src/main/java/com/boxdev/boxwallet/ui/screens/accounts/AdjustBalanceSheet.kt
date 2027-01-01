@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.boxdev.boxwallet.ui.screens.accounts

import com.boxdev.boxwallet.domain.model.AccountWithBalance
import androidx.compose.runtime.key
import androidx.compose.runtime.MutableState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconToggleButton
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.domain.money.CurrencyCatalog
import com.boxdev.boxwallet.domain.money.Money
import com.boxdev.boxwallet.ui.components.SheetHeader
import java.util.Locale

/** The balance typed for one account, before it is checked. */
private class BalanceInput(text: MutableState<String>, negative: MutableState<Boolean>) {
    var text by text
    var negative by negative
    var showError by mutableStateOf(false)
}

@Composable
private fun rememberBalanceInput(current: Money): BalanceInput {
    val text = rememberSaveable { mutableStateOf(current.toMajor().abs().toPlainString()) }
    val negative = rememberSaveable { mutableStateOf(current.minor < 0) }
    return remember { BalanceInput(text, negative) }
}

/** The balances that differ from what the app had, by account id: a field left as it was adjusts nothing. */
internal fun changedBalances(current: List<AccountWithBalance>, typed: List<Money>): Map<Long, Money> =
    current.zip(typed).filter { (item, real) -> item.balance != real }.associate { (item, real) -> item.account.id to real }

/**
 * Asks for the real balance of each of [balances], prefilled with the current one: a single account, or a card with
 * one field per currency. [onSave] gets only the ones that changed, each in its account's currency; the caller adds
 * the adjustment for the difference.
 */
@Composable
fun AdjustBalanceSheet(
    balances: List<AccountWithBalance>,
    onSave: (Map<Long, Money>) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val locale = remember { Locale.getDefault() }
    val inputs = balances.map { key(it.account.id) { rememberBalanceInput(it.balance) } }
    val submit = {
        val typed = balances.zip(inputs) { item, input ->
            signedBalance(input.text, item.balance.currency, input.negative).also { input.showError = it == null }
        }
        if (typed.none { it == null }) onSave(changedBalances(balances, typed.filterNotNull()))
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.imePadding().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SheetHeader(title = stringResource(R.string.account_adjust_balance))
            Text(
                stringResource(R.string.account_adjust_help),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            balances.forEachIndexed { index, item ->
                val input = inputs[index]
                val currency = item.balance.currency
                val isLast = index == balances.lastIndex
                OutlinedTextField(
                    value = input.text,
                    onValueChange = { value ->
                        if (isBalanceInput(value)) {
                            input.text = value
                            input.showError = false
                        }
                    },
                    label = {
                        Text(
                            if (balances.size == 1) stringResource(R.string.account_balance_label)
                            else stringResource(R.string.account_balance_in, currency.currencyCode)
                        )
                    },
                    leadingIcon = { BalanceSignToggle(input.negative) { input.negative = it; input.showError = false } },
                    prefix = { Text(CurrencyCatalog.symbol(currency, locale)) },
                    isError = input.showError,
                    supportingText = if (input.showError) ({ Text(stringResource(R.string.account_balance_invalid)) }) else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = if (isLast) ImeAction.Done else ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    shape = MaterialTheme.shapes.extraLarge,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End)) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(onClick = submit, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.action_save)) }
            }
        }
    }
}

/**
 * The "−/+" control at the start of a balance field. Decimal keyboards often have no minus key,
 * so the sign is a toggle of its own; checked means the typed amount is negative.
 */
@Composable
internal fun BalanceSignToggle(negative: Boolean, onToggle: (Boolean) -> Unit) {
    val label = stringResource(R.string.account_balance_negative)
    IconToggleButton(
        checked = negative,
        onCheckedChange = onToggle,
        modifier = Modifier.semantics { contentDescription = label },
    ) {
        Text(if (negative) "\u2212" else "+", style = MaterialTheme.typography.titleLarge)
    }
}
