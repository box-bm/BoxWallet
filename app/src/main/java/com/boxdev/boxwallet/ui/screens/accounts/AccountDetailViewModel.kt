package com.boxdev.boxwallet.ui.screens.accounts

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.data.local.entity.TransactionType
import com.boxdev.boxwallet.data.repository.AccountRepository
import com.boxdev.boxwallet.data.repository.AccountRuleError
import com.boxdev.boxwallet.data.repository.CategoryRepository
import com.boxdev.boxwallet.data.repository.InstallmentPlanRepository
import com.boxdev.boxwallet.data.repository.TransactionRepository
import com.boxdev.boxwallet.data.repository.LoanRepository
import com.boxdev.boxwallet.data.repository.TransferRepository
import com.boxdev.boxwallet.domain.model.Account
import com.boxdev.boxwallet.domain.model.AccountWithBalance
import com.boxdev.boxwallet.domain.model.CardSummary
import com.boxdev.boxwallet.domain.model.Category
import com.boxdev.boxwallet.domain.model.InstallmentPlan
import com.boxdev.boxwallet.domain.model.Loan
import com.boxdev.boxwallet.domain.model.LoanType
import com.boxdev.boxwallet.domain.model.AccountType
import com.boxdev.boxwallet.domain.model.isFinished
import com.boxdev.boxwallet.domain.model.Transaction
import com.boxdev.boxwallet.domain.model.TransferPair
import com.boxdev.boxwallet.domain.money.MissingRateException
import com.boxdev.boxwallet.domain.money.Money
import com.boxdev.boxwallet.ui.navigation.MovementsFilterRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import javax.inject.Inject

data class AccountDetailUiState(
    val account: AccountWithBalance? = null,
    val isDefault: Boolean = false,
    val movements: List<Transaction> = emptyList(),
    val categories: Map<Long, Category> = emptyMap(),
    /** Every account by id, archived included, to name both sides of a transfer. */
    val accountsById: Map<Long, Account> = emptyMap(),
    /** Each transfer's two accounts by transferId. */
    val transferPairs: Map<String, TransferPair> = emptyMap(),
    /** At least two active accounts exist, so a transfer can be made. */
    val canTransfer: Boolean = false,
    /** The account's card summary (both currencies) when it is a credit card. */
    val card: CardSummary? = null,
    /**
     * Transfers between a card and its own second currency: money moved inside the card, listed once and
     * unsigned.
     */
    val internalTransfers: Set<String> = emptySet(),
    /** Where a card payment comes from: the last account that paid it, else the default account. */
    val cardPayer: Long? = null,
    /** A card's installment purchases (both currencies): the unfinished ones first, each group newest first. */
    val installmentPlans: List<InstallmentPlan> = emptyList(),
    /** Each of [installmentPlans]' installment count by plan id, for a listed installment's "k/N". */
    val installmentCounts: Map<Long, Int> = emptyMap(),
    /** Each loan's direction by loan id, for a loan movement's label. */
    val loanTypes: Map<Long, LoanType> = emptyMap(),
    /** The account's loans still open, newest first. */
    val activeLoans: List<Loan> = emptyList(),
    /** The account's paid-off loans, newest first. */
    val settledLoans: List<Loan> = emptyList(),
    /** Cards can't hold loans, so their detail has no loans section. */
    val canHaveLoans: Boolean = false,
    val isLoading: Boolean = true,
)

/**
 * What [AccountRepository.lastPayerOf] reads for card [cardId] (and its second currency [childId]): the
 * transfers coming in (id, date and source account) and which accounts are archived. Equal keys give the
 * same payer, so other changes (an expense, a rename, a new rate) don't query it again.
 */
internal data class CardPayerKey(
    val cardId: Long,
    val childId: Long?,
    val incoming: List<Triple<Long, LocalDateTime, Long?>>,
    val archived: Set<Long>,
)

internal fun cardPayerKey(
    cardId: Long,
    childId: Long?,
    movements: List<Transaction>,
    pairs: Map<String, TransferPair>,
    accounts: List<AccountWithBalance>,
) = CardPayerKey(
    cardId = cardId,
    childId = childId,
    incoming = movements.filter { it.type == TransactionType.TRANSFER_IN }
        .map { Triple(it.id, it.date, it.transferId?.let(pairs::get)?.fromAccountId) },
    archived = accounts.filter { it.account.isArchived }.mapTo(HashSet()) { it.account.id },
)

@HiltViewModel
class AccountDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    categoryRepository: CategoryRepository,
    transferRepository: TransferRepository,
    installmentPlanRepository: InstallmentPlanRepository,
    loanRepository: LoanRepository,
    private val movementsFilter: MovementsFilterRequest,
) : ViewModel() {

    /** From the nav route on phones; set with [bind] when the detail lives in a pane. */
    private val accountId = MutableStateFlow(savedStateHandle.get<Long>("accountId"))

    fun bind(id: Long) {
        if (accountId.value == id) return
        accountId.value = id
        _confirmDelete.value = false
    }

    /**
     * [id]'s movements, newest first, with those of its card's second currency when it has one. A transfer
     * between the two currencies has a leg on each side; it lists once, as its outgoing leg.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun movementsOf(id: Long): Flow<List<Transaction>> =
        accountRepository.secondCurrencyOf(id).map { it?.id }.distinctUntilChanged().flatMapLatest { childId ->
            if (childId == null) {
                transactionRepository.observeByAccount(id)
            } else {
                combine(transactionRepository.observeByAccount(id), transactionRepository.observeByAccount(childId)) { own, child ->
                    val merged = (own + child).sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.id })
                    val outgoing = merged.filter { it.type == TransactionType.TRANSFER_OUT }.mapNotNullTo(HashSet()) { it.transferId }
                    merged.filter { it.type != TransactionType.TRANSFER_IN || it.transferId !in outgoing }
                }
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<AccountDetailUiState> = accountId.filterNotNull().flatMapLatest { id ->
        // The last payer is only looked up again when something it depends on changes.
        var payerKey: CardPayerKey? = null
        var lastPayer: Long? = null
        combine(
            combine(accountRepository.observeAccountsWithBalance(), accountRepository.observeDefaultAccountId(), ::Pair),
            movementsOf(id),
            categoryRepository.getAllCategories(),
            combine(transferRepository.observePairs(), installmentPlanRepository.observePlansOfCard(id), loanRepository.observeByAccount(id), ::Triple),
            accountRepository.observeCardSummaries(),
        ) { (accounts, defaultId), movements, categories, (pairs, plans, loans), cards ->
            val card = cards[id]
            val account = accounts.firstOrNull { it.account.id == id }
            val canHaveLoans = account != null && account.account.type != AccountType.CREDIT_CARD
            val key = card?.let { cardPayerKey(id, it.second?.account?.id, movements, pairs, accounts) }
            if (key != payerKey) {
                lastPayer = key?.let { accountRepository.lastPayerOf(it.cardId, it.childId) }
                payerKey = key
            }
            AccountDetailUiState(
                account = account,
                isDefault = defaultId == id,
                movements = movements,
                categories = categories.associateBy { it.id },
                accountsById = accounts.associate { it.account.id to it.account },
                transferPairs = pairs,
                loanTypes = loans.associate { it.id to it.loanType },
                activeLoans = if (canHaveLoans) loans.filterNot { it.isSettled } else emptyList(),
                settledLoans = if (canHaveLoans) loans.filter { it.isSettled } else emptyList(),
                canHaveLoans = canHaveLoans,
                canTransfer = accounts.count { !it.account.isArchived } >= 2,
                card = card,
                cardPayer = card?.let { lastPayer ?: defaultId },
                internalTransfers = card?.second?.account?.id?.let { childId ->
                    val family = setOf(id, childId)
                    pairs.values.filter { it.fromAccountId in family && it.toAccountId in family }.mapTo(HashSet()) { it.transferId }
                }.orEmpty(),
                // Only a card has plans; sortedBy is stable, so each group keeps the newest-first order.
                installmentPlans = if (card != null) plans.sortedBy { it.isFinished } else emptyList(),
                installmentCounts = if (card != null) plans.associate { it.id to it.installments } else emptyMap(),
                isLoading = false,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountDetailUiState())

    /** A one-off message for the snackbar; cleared with [messageShown]. */
    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message.asStateFlow()

    /** True while the delete confirmation should show; only set once the rules allow the delete. */
    private val _confirmDelete = MutableStateFlow(false)
    val confirmDelete: StateFlow<Boolean> = _confirmDelete.asStateFlow()

    /** Set once the account is gone, so the screen can leave it. */
    private val deletedId = MutableStateFlow<Long?>(null)

    /** True only for the bound account, so a pane reused for the next account is never closed by a stale flag. */
    val deleted: StateFlow<Boolean> = combine(deletedId, accountId) { gone, bound -> gone != null && gone == bound }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun messageShown() {
        _message.value = null
    }

    /** Asks the Movements tab to open filtered to this account; the screen then switches tabs. */
    fun seeInMovements() {
        accountId.value?.let(movementsFilter::requestAccount)
    }

    /** Adjusts the bound account, or the currencies of a card: [balances] by id, the account's own or its second currency's. */
    fun adjustBalances(balances: Map<Long, Money>) = onAccount { id ->
        val child = accountRepository.secondCurrencyOf(id).first()
        require(balances.keys.all { it == id || it == child?.id }) { "Accounts ${balances.keys} aren't part of account $id" }
        balances.forEach { (target, real) -> accountRepository.adjustBalance(target, real) }
    }

    fun setDefault() = onAccount { accountRepository.setDefault(it) }

    fun setArchived(archived: Boolean) = onAccount { accountRepository.archive(it, archived) }

    fun deleteAdjustment(adjustment: Transaction) {
        viewModelScope.launch {
            try {
                transactionRepository.deleteTransaction(adjustment.id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _message.value = R.string.account_error_generic
            }
        }
    }

    /** Marks a movement as paid or received from its row. */
    fun settle(id: Long) {
        viewModelScope.launch {
            try {
                transactionRepository.settle(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _message.value = R.string.transaction_mark_failed
            }
        }
    }

    /** Checks the delete rules first, so the user is never asked to confirm a delete that would fail. */
    fun requestDelete() = onAccount { id ->
        val rule = when {
            accountRepository.observeDefaultAccountId().first() == id -> AccountRuleError.IsDefault
            accountRepository.count() <= 1 -> AccountRuleError.LastAccount
            // A card's second currency goes with it, so its movements count too.
            accountRepository.hasNonAdjustmentMovements(id) ||
                accountRepository.secondCurrencyOf(id).first()?.let { accountRepository.hasNonAdjustmentMovements(it.id) } == true ->
                AccountRuleError.HasMovements
            else -> null
        }
        if (rule != null) throw rule
        _confirmDelete.value = true
    }

    fun dismissDelete() {
        _confirmDelete.value = false
    }

    fun delete() = onAccount { id ->
        _confirmDelete.value = false
        accountRepository.delete(id)
        deletedId.value = id
    }

    /** Runs [action] on the bound account, turning the rules it can break into a message. */
    private fun onAccount(action: suspend (Long) -> Unit) {
        val id = accountId.value ?: return
        viewModelScope.launch {
            try {
                action(id)
            } catch (e: AccountRuleError) {
                _message.value = messageFor(e)
            } catch (_: MissingRateException) {
                _message.value = R.string.account_error_missing_rate
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _message.value = R.string.account_error_generic
            }
        }
    }

    @StringRes
    private fun messageFor(error: AccountRuleError): Int = when (error) {
        AccountRuleError.IsDefault -> R.string.account_error_is_default
        AccountRuleError.LastAccount -> R.string.account_error_last
        AccountRuleError.HasMovements -> R.string.account_error_has_movements
        AccountRuleError.SecondCurrencyHasMovements -> R.string.account_error_second_currency_has_movements
        AccountRuleError.RemoveSecondCurrencyFirst -> R.string.account_error_remove_second_currency_first
        AccountRuleError.HasPendingInstallments -> R.string.account_error_has_pending_installments
        AccountRuleError.HasLoans -> R.string.account_error_has_loans
    }
}
