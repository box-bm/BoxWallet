@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.boxdev.boxwallet.ui.components

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.widthIn
import com.boxdev.boxwallet.ui.theme.progressTrack
import com.boxdev.boxwallet.util.DateFormats
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.FilledTonalButton
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.domain.model.Account
import com.boxdev.boxwallet.domain.model.AccountColor
import com.boxdev.boxwallet.domain.model.AccountType
import com.boxdev.boxwallet.domain.model.CardBalance
import com.boxdev.boxwallet.domain.model.CardSummary
import com.boxdev.boxwallet.domain.model.StatementStatus
import com.boxdev.boxwallet.domain.model.cardBalance
import com.boxdev.boxwallet.domain.model.cardSummary
import com.boxdev.boxwallet.domain.money.Money
import com.boxdev.boxwallet.ui.navigation.NavRoutes
import com.boxdev.boxwallet.ui.screens.accounts.AccountBadge
import com.boxdev.boxwallet.ui.theme.BoxTheme
import com.boxdev.boxwallet.ui.theme.BoxWalletTheme
import com.boxdev.boxwallet.util.CurrencyFormatter
import com.boxdev.boxwallet.util.rememberCurrencyFormatter
import java.math.BigDecimal
import java.time.LocalDate
import java.util.Currency
import java.util.Locale

/** What is left to pay of [balance]'s statement; null without a statement (or before the first one) or when paid. */
internal fun toPayOf(balance: CardBalance): Money? =
    balance.statement?.takeIf { !it.noStatementYet && it.toPayMinor > 0 }
        ?.let { Money(it.toPayMinor, balance.balance.currency) }

/**
 * What one currency of a card asks for right now: [amount] is what is left of the statement (or what is used, when
 * the card has no statement dates) and [status] replaces it when there is no amount to show. [detail] goes under
 * either: when to pay by, or the credit balance.
 */
data class StatementSummary(val amount: Money?, val status: String?, val detail: String?)

fun statementSummary(balance: CardBalance, formatter: CurrencyFormatter, resources: Resources): StatementSummary {
    val credit = balance.balance.takeIf { it.minor > 0 }
        ?.let { resources.getString(R.string.card_credit_amount, formatter.format(it)) }
    val statement = balance.statement
        ?: return StatementSummary(balance.usedMoney, null, credit ?: resources.getString(R.string.card_used))
    val toPay = toPayOf(balance)
    return when {
        toPay != null -> StatementSummary(
            toPay, null, resources.getString(R.string.card_pay_by, shortDate(statement.dueDate, resources.configuration.locales[0])),
        )
        statement.noStatementYet -> StatementSummary(null, resources.getString(R.string.card_no_statement_yet), credit)
        else -> StatementSummary(null, resources.getString(R.string.card_statement_paid), credit)
    }
}

/** Month and day in [locale]'s order ("Dec 5", "5 dic"), without the abbreviation's period. */
private fun shortDate(date: LocalDate, locale: Locale): String =
    DateFormats.shortDay(withYear = false, locale = locale).format(date).replace(".", "")

/**
 * A transfer from [payer] into [balance]'s account (the card or its second currency) that delivers what is
 * left of its statement; without one, or once it is paid, the amount is left to the user. A [payer] that is
 * one of [card]'s own accounts is dropped, so the form picks the default instead.
 */
fun payRoute(card: Account, balance: CardBalance, payer: Long?): String =
    NavRoutes.TransferForm.createRoute(
        from = payer?.takeIf { it != card.id && it != balance.account.id },
        to = balance.account.id,
        receive = toPayOf(balance)?.toMajor()?.toPlainString(),
    )

/**
 * Share of the limit taken (both currencies when the rate is known), pending installments included, or null
 * without a limit.
 */
fun usageFraction(summary: CardSummary): Float? {
    val limit = summary.limit?.minor?.takeIf { it > 0 } ?: return null
    val used = summary.available?.let { limit - it.minor }
        ?: (summary.primary.usedMinor + summary.primary.pendingInstallmentsMinor)
    return (used.toFloat() / limit).coerceIn(0f, 1f)
}

/** A thin bar of [fraction] of the limit in use, on the progress track; the dot at the end marks the whole limit. */
@Composable
fun CardUsageBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 4.dp) {
    LinearProgressIndicator(
        progress = { fraction },
        modifier = modifier.fillMaxWidth().height(height),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.progressTrack(BoxTheme.cardColor),
        gapSize = if (fraction <= 0f || fraction >= 1f) 0.dp else 2.dp,
    )
}

/**
 * A card's detail block in place of the balance hero: used, the limit bar and available, then one [PayRow] per
 * currency. Paying is the one action here; the rest are in the screen's floating menu. [tags] fills the shared row.
 * Without [onPay] (an archived card) there is no Pay button.
 */
@Composable
fun CardBlock(
    summary: CardSummary,
    onPay: ((CardBalance) -> Unit)?,
    tags: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatter = rememberCurrencyFormatter()
    val balances = listOfNotNull(summary.primary, summary.second)
    Surface(
        color = BoxTheme.cardColor,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                AccountBadge(summary.card, size = 56)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Label(stringResource(R.string.card_used))
                    AmountText(amount = summary.primary.usedMoney, style = BoxTheme.moneyType.large, autoSize = true)
                    summary.second?.let { AmountText(amount = it.usedMoney, style = BoxTheme.moneyType.small) }
                    // Installments still to come already take credit: they sit beside Used and in the bar.
                    summary.pendingInstallments?.let { pending ->
                        Text(
                            stringResource(R.string.card_installments_pending, formatter.format(pending)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            // The bar shows whenever there is a limit, as on Home and the accounts list; Available needs the rate.
            val fraction = usageFraction(summary)
            if (fraction != null || summary.available != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    fraction?.let { CardUsageBar(it, height = 8.dp) }
                    summary.available?.let { available ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Label(stringResource(R.string.card_available), Modifier.weight(1f))
                            Text(
                                (if (summary.availableApproximate) "≈ " else "") + formatter.format(available),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            tags()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                balances.forEach { balance ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
                    PayRow(balance, formatter, onPay = onPay?.let { pay -> { pay(balance) } })
                }
            }
        }
    }
}

private val CardBalance.usedMoney: Money get() = Money(usedMinor, balance.currency)

/** One currency in a line: its code, what to pay and by when, and Pay, so two currencies read as a table. */
@Composable
private fun PayRow(balance: CardBalance, formatter: CurrencyFormatter, onPay: (() -> Unit)?) {
    val summary = statementSummary(balance, formatter, LocalContext.current.resources)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            balance.balance.currency.currencyCode,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 36.dp),
        )
        Column(Modifier.weight(1f)) {
            summary.amount?.let { AmountText(amount = it, autoSize = true) }
            summary.status?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
            summary.detail?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onPay != null) {
            val toPay = toPayOf(balance)
            val description = stringResource(
                R.string.card_pay_amount, toPay?.let(formatter::format) ?: balance.balance.currency.currencyCode,
            )
            val modifier = Modifier.semantics { contentDescription = description }
            val label: @Composable RowScope.() -> Unit = { Text(stringResource(R.string.card_pay)) }
            // Filled only while something is due, so the button that matters is the one that stands out.
            if (toPay != null) {
                Button(onClick = onPay, shapes = ButtonDefaults.shapes(), modifier = modifier, content = label)
            } else {
                FilledTonalButton(onClick = onPay, shapes = ButtonDefaults.shapes(), modifier = modifier, content = label)
            }
        }
    }
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@Composable
private fun CardBlockPreviewContent(paid: Boolean) {
    BoxWalletTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            val gtq = Currency.getInstance("GTQ")
            val usd = Currency.getInstance("USD")
            val card = Account(
                id = 1, name = "Visa BAC", type = AccountType.CREDIT_CARD, currency = gtq, createdAt = 0,
                color = AccountColor.PINK, icon = "CreditCard",
                creditLimitMinor = 15_000_00, statementClosingDay = 20, paymentDueDay = 5,
            )
            val child = card.copy(id = 2, currency = usd, parentAccountId = 1, creditLimitMinor = null)
            fun statement(debt: Long) = StatementStatus(
                lastClosing = LocalDate.of(2026, 11, 20),
                dueDate = LocalDate.of(2026, 12, 5),
                statementDebtMinor = debt,
                paidSinceMinor = if (paid) debt else 0,
                toPayMinor = if (paid) 0 else debt,
                noStatementYet = false,
            )
            CardBlock(
                summary = cardSummary(
                    card,
                    cardBalance(card, Money(if (paid) -420_50 else -2_500_00, gtq), statement(1_980_00), pendingInstallmentsMinor = 3_600_00),
                    cardBalance(child, Money(if (paid) 0 else -120_00, usd), statement(120_00)),
                    BigDecimal("7.75"),
                    approximate = false,
                ),
                onPay = {},
                tags = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "Dual currency, statement due", widthDp = 411)
@Composable
private fun CardBlockDualPreview() = CardBlockPreviewContent(paid = false)

@Preview(name = "Statement paid", widthDp = 411, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CardBlockPaidPreview() = CardBlockPreviewContent(paid = true)
