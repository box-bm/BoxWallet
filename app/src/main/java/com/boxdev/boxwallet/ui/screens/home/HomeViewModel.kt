package com.boxdev.boxwallet.ui.screens.home

import android.util.Log
import kotlinx.coroutines.CancellationException
import com.boxdev.boxwallet.ui.components.RECENT_MOVEMENTS_WIDE
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import com.boxdev.boxwallet.data.repository.AccountRepository
import com.boxdev.boxwallet.data.repository.BudgetRepository
import com.boxdev.boxwallet.data.repository.CategoryRepository
import com.boxdev.boxwallet.data.repository.InstallmentPlanRepository
import com.boxdev.boxwallet.data.repository.LoanRepository
import com.boxdev.boxwallet.data.repository.TransactionRepository
import com.boxdev.boxwallet.data.repository.TransferRepository
import com.boxdev.boxwallet.domain.model.Account
import com.boxdev.boxwallet.domain.model.AccountWithBalance
import com.boxdev.boxwallet.domain.model.BudgetProgress
import com.boxdev.boxwallet.domain.model.CardSummary
import com.boxdev.boxwallet.domain.model.closestToLimit
import com.boxdev.boxwallet.domain.model.Category
import com.boxdev.boxwallet.domain.model.FinancialSummary
import com.boxdev.boxwallet.domain.model.LoanType
import com.boxdev.boxwallet.domain.model.TotalBalance
import com.boxdev.boxwallet.domain.model.Transaction
import com.boxdev.boxwallet.domain.model.TransferPair
import com.boxdev.boxwallet.domain.money.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Currency
import javax.inject.Inject

data class HomeUiState(
    val financialSummary: FinancialSummary = FinancialSummary(),
    /** Enough for a wide window ([RECENT_MOVEMENTS_WIDE]); a phone shows the first few. */
    val latestTransactions: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    /** Total of the accounts counted in the total, in the main currency; replaces the summary's balance. */
    val totalBalance: TotalBalance = TotalBalance(Money(0, Currency.getInstance("USD")), approximate = false),
    /** Accounts not archived, with their balance; the row only shows with more than one. */
    val accounts: List<AccountWithBalance> = emptyList(),
    /** Card summaries by card id, for the card tiles' used amount and limit bar. */
    val cards: Map<Long, CardSummary> = emptyMap(),
    /** Every account by id, archived included, to name both sides of a transfer. */
    val accountsById: Map<Long, Account> = emptyMap(),
    /** Each transfer's two accounts by transferId. */
    val transferPairs: Map<String, TransferPair> = emptyMap(),
    /** Each installment plan's installment count by plan id, for a listed installment's "k/N". */
    val installmentCounts: Map<Long, Int> = emptyMap(),
    /** Each loan's direction by loan id, for a loan movement's label. */
    val loanTypes: Map<Long, LoanType> = emptyMap(),
    /** The active budgets closest to (or furthest past) their limit this month. */
    val budgets: List<BudgetProgress> = emptyList(),
    /** There is at least one budget, archived included. */
    val hasBudgets: Boolean = false,
    val isLoading: Boolean = true
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val loanRepository: LoanRepository,
    private val categoryRepository: CategoryRepository,
    accountRepository: AccountRepository,
    transferRepository: TransferRepository,
    installmentPlanRepository: InstallmentPlanRepository,
    budgetRepository: BudgetRepository,
) : ViewModel() {

    private class Balances(
        val total: TotalBalance,
        val active: List<AccountWithBalance>,
        val byId: Map<Long, Account>,
        val pairs: Map<String, TransferPair>,
        val cards: Map<Long, CardSummary>,
        val installmentCounts: Map<Long, Int>,
    )

    private val balances = combine(
        accountRepository.observeTotalBalance(),
        accountRepository.observeAccountsWithBalance(),
        transferRepository.observePairs(),
        accountRepository.observeCardSummaries(),
        installmentPlanRepository.observeInstallmentCounts(),
    ) { total, accounts, pairs, cards, counts ->
        Balances(
            total = total,
            // A card's second currency belongs to its card, never a row of its own.
            active = accounts.filter { !it.account.isArchived && it.account.parentAccountId == null },
            byId = accounts.associate { it.account.id to it.account },
            pairs = pairs,
            cards = cards,
            installmentCounts = counts,
        )
    }

    private val movements: Flow<HomeUiState> = combine(
        transactionRepository.getFinancialSummary(),
        transactionRepository.getLatestTransactions(RECENT_MOVEMENTS_WIDE),
        loanRepository.observeAll(),
        categoryRepository.getAllCategories(),
        balances,
    ) { summary, latest, loans, categories, balances ->
        HomeUiState(
            financialSummary = summary,
            latestTransactions = latest,
            loanTypes = loans.associate { it.id to it.loanType },
            categories = categories,
            totalBalance = balances.total,
            accounts = balances.active,
            cards = balances.cards,
            accountsById = balances.byId,
            transferPairs = balances.pairs,
            installmentCounts = balances.installmentCounts,
            isLoading = false
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        movements,
        budgetRepository.observeCurrentMonth(),
        budgetRepository.observeBudgets(),
    ) { state, month, all ->
        state.copy(budgets = month.closestToLimit(HOME_BUDGETS), hasBudgets = all.isNotEmpty())
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    /** Marks a movement as paid or received from its row; [onFailed] runs when it couldn't be saved. */
    fun settle(id: Long, onFailed: () -> Unit) {
        viewModelScope.launch {
            try {
                transactionRepository.settle(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("HomeViewModel", "Marking the movement failed", e)
                onFailed()
            }
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch { transactionRepository.deleteTransaction(id) }
    }
}
