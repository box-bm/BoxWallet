package com.boxdev.boxwallet.data.repository

import com.boxdev.boxwallet.data.datastore.UserPreferences
import com.boxdev.boxwallet.data.local.database.BoxWalletDatabase
import com.boxdev.boxwallet.data.local.entity.BudgetCategoryEntity
import com.boxdev.boxwallet.data.local.entity.BudgetEntity
import com.boxdev.boxwallet.data.local.entity.BudgetMonthEntity
import com.boxdev.boxwallet.data.rates.CurrencyChangeLock
import com.boxdev.boxwallet.domain.model.Budget
import com.boxdev.boxwallet.domain.model.BudgetProgress
import com.boxdev.boxwallet.domain.model.MonthlyExpense
import com.boxdev.boxwallet.domain.model.budgetProgress
import com.boxdev.boxwallet.domain.model.forList
import com.boxdev.boxwallet.domain.model.monthsBetween
import com.boxdev.boxwallet.domain.model.toDomain
import com.boxdev.boxwallet.util.CurrentDay
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest

/** Budgets and how much of each is spent, always computed from the movements except for frozen months. */
@Singleton
class BudgetRepository @Inject constructor(
    private val database: BoxWalletDatabase,
    private val prefs: UserPreferences,
    private val lock: CurrencyChangeLock,
    private val currentDay: CurrentDay,
) {
    private val dao = database.budgetDao()

    /** Every budget, archived included. */
    fun observeBudgets(): Flow<List<Budget>> = combine(dao.observeBudgets(), dao.observeCategories(), ::toBudgets)

    /** The active budgets that had started by [month], in list order. */
    fun observeMonth(month: YearMonth): Flow<List<BudgetProgress>> =
        combine(observeBudgets(), dao.observeMonths(), observeExpenses(month, month)) { budgets, months, expenses ->
            budgets.filter { !it.isArchived && it.startMonth <= month }
                .map { budgetProgress(it, months.of(it), expenses, month) }
                .forList()
        }

    /** One entry per month from [from] to [to], months before the budget started included; empty once it is deleted. */
    fun observeHistory(budgetId: Long, from: YearMonth, to: YearMonth): Flow<List<BudgetProgress>> =
        combine(observeBudgets(), dao.observeMonths(), observeExpenses(from, to)) { budgets, months, expenses ->
            val budget = budgets.firstOrNull { it.id == budgetId } ?: return@combine emptyList()
            monthsBetween(from, to).map { budgetProgress(budget, months.of(budget), expenses, it) }
        }

    /** Every budget (archived included) in each month of the range since it started, month by month. */
    suspend fun progressBetween(from: YearMonth, to: YearMonth): List<BudgetProgress> {
        val budgets = toBudgets(dao.getBudgets(), dao.getCategories())
        val months = dao.getMonths()
        val expenses = expenses(from, to, currentDay.days.first())
        return monthsBetween(from, to).flatMap { month ->
            budgets.filter { it.startMonth <= month }.map { budgetProgress(it, months.of(it), expenses, month) }
        }
    }

    /** Follows the day, so a card expense or installment moves from committed to spent when its date comes. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeExpenses(from: YearMonth, to: YearMonth): Flow<List<MonthlyExpense>> =
        currentDay.days.flatMapLatest { today ->
            dao.observeMonthlyExpenses(from.startMillis(), to.plusMonths(1).startMillis(), today.plusDays(1).startMillis())
        }

    private suspend fun expenses(from: YearMonth, to: YearMonth, today: LocalDate): List<MonthlyExpense> =
        dao.getMonthlyExpenses(from.startMillis(), to.plusMonths(1).startMillis(), today.plusDays(1).startMillis())

    private fun toBudgets(budgets: List<BudgetEntity>, categories: List<BudgetCategoryEntity>): List<Budget> {
        val byBudget = categories.groupBy({ it.budgetId }, { it.categoryId })
        return budgets.map { it.toDomain(byBudget[it.id].orEmpty().toSet()) }
    }

    private fun List<BudgetMonthEntity>.of(budget: Budget) = filter { it.budgetId == budget.id }

    /** Movements store local wall-clock time as if it were UTC. */
    private fun LocalDate.startMillis(): Long = atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun YearMonth.startMillis(): Long = atDay(1).startMillis()
}
