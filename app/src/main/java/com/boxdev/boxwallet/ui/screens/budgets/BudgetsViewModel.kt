package com.boxdev.boxwallet.ui.screens.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boxdev.boxwallet.data.repository.BudgetRepository
import com.boxdev.boxwallet.domain.model.Budget
import com.boxdev.boxwallet.domain.model.BudgetProgress
import com.boxdev.boxwallet.util.CurrentDay
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import javax.inject.Inject

/** How far ahead the month arrows go: enough to see committed installments. */
private const val MONTHS_AHEAD = 12L

/** The months the arrows can reach. */
data class MonthRange(val first: YearMonth, val last: YearMonth) {
    fun clamp(month: YearMonth): YearMonth = month.coerceIn(first, last)
}

/** From the earliest of [starts] (at most the [current] month) to [MONTHS_AHEAD] months from now. */
fun budgetMonths(starts: List<YearMonth>, current: YearMonth): MonthRange =
    MonthRange(minOf(starts.minOrNull() ?: current, current), current.plusMonths(MONTHS_AHEAD))

data class BudgetsUiState(
    val month: YearMonth = YearMonth.now(),
    val range: MonthRange = MonthRange(month, month),
    val budgets: List<BudgetProgress> = emptyList(),
    val archived: List<Budget> = emptyList(),
    /** There are no budgets at all, in any month. */
    val isEmpty: Boolean = false,
    val isLoading: Boolean = true,
)

@HiltViewModel
class BudgetsViewModel @Inject constructor(
    budgetRepository: BudgetRepository,
    currentDay: CurrentDay,
) : ViewModel() {

    /** Null follows the current month. */
    private val picked = MutableStateFlow<YearMonth?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<BudgetsUiState> = combine(picked, currentDay.days.map { YearMonth.from(it) }) { month, current ->
        (month ?: current) to current
    }.flatMapLatest { (month, current) ->
        combine(budgetRepository.observeMonth(month), budgetRepository.observeBudgets()) { progress, all ->
            BudgetsUiState(
                month = month,
                range = budgetMonths(all.map { it.startMonth }, current),
                budgets = progress,
                archived = all.filter { it.isArchived }.sortedBy { it.name },
                isEmpty = all.isEmpty(),
                isLoading = false,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetsUiState())

    fun showMonth(month: YearMonth) {
        picked.value = uiState.value.range.clamp(month)
    }
}
