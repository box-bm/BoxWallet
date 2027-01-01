package com.boxdev.boxwallet.ui.screens.budgets

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.analytics.AnalyticsHelper
import com.boxdev.boxwallet.data.repository.BudgetRepository
import com.boxdev.boxwallet.data.repository.CategoryRepository
import com.boxdev.boxwallet.data.repository.InstallmentPlanRepository
import com.boxdev.boxwallet.domain.model.BudgetMovements
import com.boxdev.boxwallet.domain.model.BudgetProgress
import com.boxdev.boxwallet.domain.model.Category
import com.boxdev.boxwallet.domain.model.dailyAverage
import com.boxdev.boxwallet.domain.model.projectedSpend
import com.boxdev.boxwallet.util.CurrentDay
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

/** Months in the chart, the shown one included. */
private const val HISTORY_MONTHS = 6L

data class BudgetDetailUiState(
    val month: YearMonth = YearMonth.now(),
    val range: MonthRange = MonthRange(month, month),
    /** The shown month; null while loading and once the budget is gone. */
    val progress: BudgetProgress? = null,
    /** The last [HISTORY_MONTHS] months up to the shown one. */
    val history: List<BudgetProgress> = emptyList(),
    val movements: BudgetMovements = BudgetMovements(),
    val dailyAverageMinor: Long? = null,
    /** Only for the current month. */
    val projectedMinor: Long? = null,
    val categories: Map<Long, Category> = emptyMap(),
    val installmentCounts: Map<Long, Int> = emptyMap(),
    val isLoading: Boolean = true,
)

/** What the screen must react to once. */
data class BudgetDetailEvent(val deleted: Boolean = false, @param:StringRes val message: Int? = null)

@HiltViewModel
class BudgetDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val budgetRepository: BudgetRepository,
    categoryRepository: CategoryRepository,
    installmentPlanRepository: InstallmentPlanRepository,
    currentDay: CurrentDay,
    private val analyticsHelper: AnalyticsHelper,
) : ViewModel() {

    private val budgetId: Long = checkNotNull(savedStateHandle["budgetId"])

    /** Null follows the current month. */
    private val picked = MutableStateFlow(
        savedStateHandle.get<String>("month")?.let { runCatching { YearMonth.parse(it) }.getOrNull() },
    )

    private val _event = MutableStateFlow(BudgetDetailEvent())
    val event: StateFlow<BudgetDetailEvent> = _event

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<BudgetDetailUiState> = combine(picked, currentDay.days) { month, today ->
        (month ?: YearMonth.from(today)) to today
    }.flatMapLatest { (month, today) ->
        combine(
            budgetRepository.observeHistory(budgetId, month.minusMonths(HISTORY_MONTHS - 1), month),
            budgetRepository.observeMovements(budgetId, month),
            categoryRepository.getAllCategories(),
            installmentPlanRepository.observeInstallmentCounts(),
        ) { history, movements, categories, counts ->
            val progress = history.lastOrNull()
            BudgetDetailUiState(
                month = month,
                range = budgetMonths(listOfNotNull(progress?.budget?.startMonth), YearMonth.from(today)),
                progress = progress,
                history = history,
                movements = movements,
                dailyAverageMinor = progress?.let { dailyAverage(it.spentMinor, month, today) },
                projectedMinor = progress?.let { projectedSpend(it.spentMinor, it.committedMinor, month, today) },
                categories = categories.associateBy { it.id },
                installmentCounts = counts,
                isLoading = false,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetDetailUiState())

    fun showMonth(month: YearMonth) {
        picked.value = uiState.value.range.clamp(month)
    }

    fun archive() = act {
        budgetRepository.archive(budgetId)
        analyticsHelper.logEvent("budget_archived")
    }

    fun reactivate() = act {
        val isGlobal = uiState.value.progress?.budget?.isGlobal == true
        if (!budgetRepository.reactivate(budgetId)) {
            _event.update {
                it.copy(message = if (isGlobal) R.string.budget_error_global_exists else R.string.budget_reactivate_refused)
            }
        }
    }

    fun delete() = act {
        budgetRepository.delete(budgetId)
        analyticsHelper.logEvent("budget_deleted")
        _event.update { it.copy(deleted = true) }
    }

    fun messageShown() = _event.update { it.copy(message = null) }

    private fun act(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("BudgetDetail", "The budget action failed", e)
                _event.update { it.copy(message = R.string.budget_action_failed) }
            }
        }
    }
}
