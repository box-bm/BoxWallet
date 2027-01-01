package com.boxdev.boxwallet.ui.screens.budgets

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.analytics.AnalyticsHelper
import com.boxdev.boxwallet.data.datastore.UserPreferences
import com.boxdev.boxwallet.data.repository.BudgetDraft
import com.boxdev.boxwallet.data.repository.BudgetRepository
import com.boxdev.boxwallet.data.repository.BudgetSaveResult
import com.boxdev.boxwallet.data.repository.CategoryRepository
import com.boxdev.boxwallet.domain.model.AccountColor
import com.boxdev.boxwallet.domain.model.Budget
import com.boxdev.boxwallet.domain.model.Category
import com.boxdev.boxwallet.domain.money.Money
import com.boxdev.boxwallet.domain.money.parseMajor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.util.Currency
import javax.inject.Inject

/** Why the form can't save; [arg] fills the text's placeholder. */
data class BudgetFormError(@param:StringRes val text: Int, val arg: String? = null)

data class BudgetFormState(
    /** Null for a new budget. */
    val id: Long? = null,
    val isGlobal: Boolean = false,
    /** A new budget can be global only while no other active one is. */
    val canBeGlobal: Boolean = false,
    /** As typed; null until then, and the first category's name shows instead. */
    val name: String? = null,
    /** Typed in major units of [currency]. */
    val amount: String = "",
    val currency: Currency = Currency.getInstance("USD"),
    /** In the order they were chosen. */
    val selected: List<Long> = emptyList(),
    /** Null until chosen: the first category's. */
    val icon: String? = null,
    val color: AccountColor? = null,
    val notificationsEnabled: Boolean = true,
    val categories: List<Category> = emptyList(),
    /** Categories of other active budgets, with that budget's name. */
    val taken: Map<Long, String> = emptyMap(),
    val isLoading: Boolean = false,
    val isSaved: Boolean = false,
    val error: BudgetFormError? = null,
) {
    val isEditing: Boolean get() = id != null

    val limit: Money? get() = parseMajor(amount, currency)?.takeIf { it.minor > 0 }

    private val first: Category?
        get() = if (isGlobal) null else selected.firstOrNull()?.let { id -> categories.firstOrNull { it.id == id } }

    val shownName: String get() = name ?: first?.name.orEmpty()
    val shownIcon: String get() = icon ?: first?.icon ?: if (isGlobal) GLOBAL_ICON else "Category"
    val shownColor: AccountColor get() = color ?: first?.color ?: AccountColor.DEFAULT

    /** What it is saved as: a blank name falls back to the first category's, or to [globalName]. */
    fun savedName(globalName: String): String =
        name?.trim()?.takeIf { it.isNotEmpty() } ?: first?.name ?: globalName

    fun differsFrom(initial: BudgetFormState): Boolean =
        isGlobal != initial.isGlobal || name != initial.name || amount != initial.amount ||
            selected.toSet() != initial.selected.toSet() || icon != initial.icon || color != initial.color ||
            notificationsEnabled != initial.notificationsEnabled

    private companion object {
        const val GLOBAL_ICON = "AccountBalanceWallet"
    }
}

@HiltViewModel
class BudgetFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val budgetRepository: BudgetRepository,
    private val categoryRepository: CategoryRepository,
    private val userPreferences: UserPreferences,
    private val analyticsHelper: AnalyticsHelper,
) : ViewModel() {

    private val _formState = MutableStateFlow(BudgetFormState(isLoading = true))
    val formState: StateFlow<BudgetFormState> = _formState.asStateFlow()

    /** The form as it stood when loading finished; null while loading. */
    private val initial = MutableStateFlow<BudgetFormState?>(null)

    val hasUnsavedChanges: StateFlow<Boolean> = combine(_formState, initial) { state, base ->
        base != null && state.differsFrom(base)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    init {
        val id = savedStateHandle.get<Long>("id")?.takeIf { it != -1L }
        viewModelScope.launch { load(id) }
    }

    private suspend fun load(id: Long?) {
        val currency = userPreferences.mainCurrency.first()
        val categories = categoryRepository.getAllCategories().first()
        val budgets = budgetRepository.observeBudgets().first()
        val base = BudgetFormState(currency = currency, categories = categories).withOthers(budgets, id)
        if (id == null) {
            _formState.value = base
            initial.value = base
            return
        }
        val budget = budgets.firstOrNull { it.id == id }
        if (budget == null) {
            _formState.value = base.copy(error = BudgetFormError(R.string.budget_not_found))
            return
        }
        val month = YearMonth.now()
        val limit = budgetRepository.observeHistory(id, month, month).first().firstOrNull()?.limitMinor
        val loaded = base.copy(
            id = id,
            isGlobal = budget.isGlobal,
            name = budget.name,
            amount = limit?.let { Money(it, currency).toMajor().toPlainString() }.orEmpty(),
            selected = categories.map { it.id }.filter { it in budget.categoryIds },
            icon = budget.icon,
            color = budget.color,
            notificationsEnabled = budget.notificationsEnabled,
        )
        _formState.value = loaded
        initial.value = loaded
    }

    private fun BudgetFormState.withOthers(budgets: List<Budget>, id: Long?): BudgetFormState {
        val others = budgets.filter { !it.isArchived && it.id != id }
        return copy(
            canBeGlobal = id == null && others.none { it.isGlobal },
            taken = others.flatMap { b -> b.categoryIds.map { it to b.name } }.toMap(),
        )
    }

    fun updateGlobal(value: Boolean) = _formState.update { if (it.isEditing) it else it.copy(isGlobal = value, error = null) }
    fun updateName(value: String) = _formState.update { it.copy(name = value) }
    fun updateAmount(value: String) {
        if (value.matches(Regex("^\\d*\\.?\\d*$"))) _formState.update { it.copy(amount = value, error = null) }
    }
    fun toggleCategory(id: Long) = _formState.update {
        when (id) {
            in it.selected -> it.copy(selected = it.selected - id, error = null)
            in it.taken -> it
            else -> it.copy(selected = it.selected + id, error = null)
        }
    }
    fun updateIcon(value: String) = _formState.update { it.copy(icon = value) }
    fun updateColor(value: AccountColor) = _formState.update { it.copy(color = value) }
    fun updateNotifications(value: Boolean) = _formState.update { it.copy(notificationsEnabled = value) }

    /** [globalName] names a budget for all spending that was left without one. */
    fun save(globalName: String) {
        val s = _formState.value
        // Without a loaded form there is nothing to save; a second tap must not save again.
        if (s.isLoading || s.isSaved || initial.value == null) return
        val limit = s.limit
        val invalid = when {
            limit == null -> R.string.budget_error_limit
            !s.isGlobal && s.selected.isEmpty() -> R.string.budget_error_categories
            else -> null
        }
        if (limit == null || invalid != null) {
            _formState.update { it.copy(error = invalid?.let(::BudgetFormError)) }
            return
        }
        _formState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                val result = budgetRepository.save(
                    BudgetDraft(
                        id = s.id,
                        name = s.savedName(globalName),
                        icon = s.shownIcon,
                        color = s.shownColor,
                        isGlobal = s.isGlobal,
                        limit = limit,
                        categoryIds = s.selected.toSet(),
                        notificationsEnabled = s.notificationsEnabled,
                    ),
                )
                when (result) {
                    is BudgetSaveResult.Saved -> {
                        analyticsHelper.logEvent(
                            if (s.isEditing) "budget_updated" else "budget_created",
                            mapOf("global" to s.isGlobal, "categories" to s.selected.size),
                        )
                        _formState.update { it.copy(isLoading = false, isSaved = true) }
                    }
                    is BudgetSaveResult.CategoryTaken -> refuse(BudgetFormError(R.string.budget_error_taken, result.budgetName))
                    BudgetSaveResult.GlobalExists -> refuse(BudgetFormError(R.string.budget_error_global_exists))
                    BudgetSaveResult.CurrencyChanged -> refuse(BudgetFormError(R.string.budget_error_currency))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("BudgetForm", "Saving the budget failed", e)
                _formState.update { it.copy(isLoading = false, error = BudgetFormError(R.string.budget_error_save)) }
            }
        }
    }

    /** Something changed while the form was open: shows [error] over the current data, keeping what was typed. */
    private suspend fun refuse(error: BudgetFormError) {
        val currency = userPreferences.mainCurrency.first()
        val budgets = budgetRepository.observeBudgets().first()
        _formState.update { it.copy(currency = currency, isLoading = false, error = error).withOthers(budgets, it.id) }
    }
}
