package com.boxdev.boxwallet.data.repository

import androidx.room.withTransaction
import com.boxdev.boxwallet.data.datastore.UserPreferences
import com.boxdev.boxwallet.data.local.database.BoxWalletDatabase
import com.boxdev.boxwallet.data.local.dao.BudgetMovementRow
import com.boxdev.boxwallet.data.local.entity.BudgetAlertEntity
import com.boxdev.boxwallet.data.local.entity.BudgetCategoryEntity
import com.boxdev.boxwallet.data.local.entity.BudgetEntity
import com.boxdev.boxwallet.data.local.entity.BudgetMonthEntity
import com.boxdev.boxwallet.data.rates.CurrencyChangeLock
import com.boxdev.boxwallet.domain.model.AccountColor
import com.boxdev.boxwallet.domain.model.Budget
import com.boxdev.boxwallet.domain.model.BudgetAlert
import com.boxdev.boxwallet.domain.model.BudgetMovements
import com.boxdev.boxwallet.domain.model.BudgetPeriod
import com.boxdev.boxwallet.domain.model.BudgetProgress
import com.boxdev.boxwallet.domain.model.LIMIT_PERCENT
import com.boxdev.boxwallet.domain.model.MonthlyExpense
import com.boxdev.boxwallet.domain.model.NEAR_PERCENT
import com.boxdev.boxwallet.domain.model.budgetProgress
import com.boxdev.boxwallet.domain.model.forList
import com.boxdev.boxwallet.domain.model.inForce
import com.boxdev.boxwallet.domain.model.monthsBetween
import com.boxdev.boxwallet.domain.model.toDomain
import com.boxdev.boxwallet.domain.money.Money
import com.boxdev.boxwallet.util.CurrentDay
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Currency
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock

/** A budget as the form leaves it; [id] is null for a new one. */
data class BudgetDraft(
    val id: Long? = null,
    val name: String,
    val icon: String,
    val color: AccountColor,
    /** Only read when creating: a budget never changes between global and by category. */
    val isGlobal: Boolean,
    /** In the main currency. */
    val limit: Money,
    /** At least one, or none for the global budget. */
    val categoryIds: Set<Long>,
    val notificationsEnabled: Boolean,
)

/** Anything but [Saved] means nothing was written. */
sealed interface BudgetSaveResult {
    data class Saved(val id: Long) : BudgetSaveResult

    /** Another active budget, [budgetName], already has this category. */
    data class CategoryTaken(val categoryId: Long, val budgetName: String) : BudgetSaveResult

    data object GlobalExists : BudgetSaveResult

    /** The main currency changed while the form was open, so the limit is in the old one. */
    data object CurrencyChanged : BudgetSaveResult
}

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
        val budgets = budgets()
        val months = dao.getMonths()
        val expenses = expenses(from, to, currentDay.days.first())
        return monthsBetween(from, to).flatMap { month ->
            budgets.filter { it.startMonth <= month }.map { budgetProgress(it, months.of(it), expenses, month) }
        }
    }

    /** [observeMonth] of the current month; it moves on when the month does. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeCurrentMonth(): Flow<List<BudgetProgress>> =
        currentDay.days.map { YearMonth.from(it) }.distinctUntilChanged().flatMapLatest(::observeMonth)

    /** The expenses of [month] in the budget's current categories; empty once it is deleted. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeMovements(budgetId: Long, month: YearMonth): Flow<BudgetMovements> {
        val rows = currentDay.days.flatMapLatest { today ->
            dao.observeExpenses(month.startMillis(), month.plusMonths(1).startMillis(), today.plusDays(1).startMillis())
        }
        return combine(observeBudgets(), rows, database.accountDao().observeAll(), prefs.mainCurrency) { budgets, expenses, accounts, main ->
            val budget = budgets.firstOrNull { it.id == budgetId } ?: return@combine BudgetMovements()
            val currencies = accounts.associate { it.id to Currency.getInstance(it.currencyCode) }
            val (counted, committed) = expenses
                .filter { budget.isGlobal || it.transaction.categoryId in budget.categoryIds }
                .partition { it.isCounted }
            fun List<BudgetMovementRow>.toDomain() =
                map { it.transaction.toDomain(currencies[it.transaction.accountId] ?: main, main) }
            BudgetMovements(counted.toDomain(), committed.toDomain())
        }
    }

    /**
     * Marks the thresholds reached this month and returns the notices to show: the highest new one of each
     * budget with notices on. A mark is never removed within the month, so each threshold is returned once.
     */
    suspend fun claimAlerts(): List<BudgetAlert> = write { today ->
        markThresholds(today).filter { it.progress.budget.notificationsEnabled }
    }

    private suspend fun markThresholds(today: LocalDate, budgetId: Long? = null): List<BudgetAlert> {
        val month = YearMonth.from(today)
        val active = budgets().filter { !it.isArchived && it.startMonth <= month && (budgetId == null || it.id == budgetId) }
        if (active.isEmpty()) return emptyList()
        val months = dao.getMonths()
        val expenses = expenses(month, month, today)
        val marked = dao.getAlerts().filter { it.month == month.toString() }.groupBy({ it.budgetId }, { it.threshold })
        return active.mapNotNull { budget ->
            val progress = budgetProgress(budget, months.of(budget), expenses, month)
            val new = listOf(NEAR_PERCENT, LIMIT_PERCENT)
                .filter { (progress.percent ?: 0) >= it && it !in marked[budget.id].orEmpty() }
            dao.insertAlerts(new.map { BudgetAlertEntity(budget.id, month.toString(), it) })
            new.maxOrNull()?.let { BudgetAlert(progress, it) }
        }
    }

    /** Creates or edits a budget. The limit applies from the current month on; earlier months keep theirs. */
    suspend fun save(draft: BudgetDraft): BudgetSaveResult = write { today ->
        val name = draft.name.trim()
        require(name.isNotEmpty()) { "A budget needs a name" }
        require(draft.limit.minor > 0) { "A budget needs a limit" }
        if (draft.limit.currency != prefs.mainCurrency.first()) return@write BudgetSaveResult.CurrencyChanged

        val budgets = budgets()
        val previous = draft.id?.let { id -> budgets.first { it.id == id } }
        val isGlobal = previous?.isGlobal ?: draft.isGlobal
        val categoryIds = if (isGlobal) emptySet() else draft.categoryIds
        require(isGlobal || categoryIds.isNotEmpty()) { "A budget needs a category" }

        val others = budgets.filter { !it.isArchived && it.id != draft.id }
        if (isGlobal && others.any { it.isGlobal }) return@write BudgetSaveResult.GlobalExists
        categoryIds.forEach { category ->
            others.firstOrNull { category in it.categoryIds }
                ?.let { return@write BudgetSaveResult.CategoryTaken(category, it.name) }
        }

        val month = YearMonth.from(today)
        val entity = BudgetEntity(
            id = previous?.id ?: 0,
            name = name,
            icon = draft.icon,
            color = draft.color.key,
            isGlobal = isGlobal,
            periodType = (previous?.period ?: BudgetPeriod.MONTHLY).name,
            notificationsEnabled = draft.notificationsEnabled,
            isArchived = previous?.isArchived ?: false,
            startMonth = (previous?.startMonth ?: month).toString(),
        )
        val id = if (previous == null) {
            dao.insert(entity).also { id -> dao.insertCategories(categoryIds.map { BudgetCategoryEntity(id, it) }) }
        } else {
            replaceCategories(previous, categoryIds, today)
            dao.update(entity)
            previous.id
        }
        // An untouched limit keeps the amount and currency it was written with.
        val unchanged = previous?.let { dao.getMonths().of(it).inForce(month) }?.takeIf { it.limitMinor == draft.limit.minor }
        dao.upsertMonths(
            listOf(
                unchanged?.copy(month = month.toString(), spentMinor = null, committedMinor = null)
                    ?: BudgetMonthEntity(id, month.toString(), draft.limit.minor),
            ),
        )
        // The user is looking at it: a threshold it is already past isn't news.
        markThresholds(today, id)
        BudgetSaveResult.Saved(id)
    }

    /** Hides the budget and frees its categories for others; its history stays. */
    suspend fun archive(id: Long) = write { setArchived(id, true) }

    /**
     * Makes an archived budget active again without the categories another active one took meanwhile.
     * False, with nothing written, when none is left or there is already an active global budget.
     */
    suspend fun reactivate(id: Long): Boolean = write { today ->
        val budgets = budgets()
        val budget = budgets.firstOrNull { it.id == id } ?: return@write false
        val active = budgets.filter { !it.isArchived && it.id != id }
        val free = budget.categoryIds - active.flatMap { it.categoryIds }.toSet()
        val blocked = if (budget.isGlobal) active.any { it.isGlobal } else free.isEmpty()
        if (blocked) return@write false
        replaceCategories(budget, free, today)
        setArchived(id, false)
        markThresholds(today, id)
        true
    }

    /** Deletes the budget with its history. */
    suspend fun delete(id: Long) = write { dao.deleteById(id) }

    /**
     * Deletes the categories [ids] (null: all of them). Their budgets, archived included, keep the
     * result of past months; an active one left without categories is archived.
     */
    suspend fun deleteCategories(ids: Set<Long>?) = write { today ->
        budgets().filter { !it.isGlobal }.forEach { budget ->
            val kept = if (ids == null) emptySet() else budget.categoryIds - ids
            replaceCategories(budget, kept, today)
            if (kept.isEmpty()) setArchived(budget.id, true)
        }
        if (ids == null) database.categoryDao().deleteAll() else ids.forEach { database.categoryDao().deleteById(it) }
    }

    /** Every write runs under the lock, so a frozen total or a limit never mixes two main currencies. */
    private suspend fun <T> write(block: suspend (today: LocalDate) -> T): T {
        val today = currentDay.days.first()
        return lock.mutex.withLock { database.withTransaction { block(today) } }
    }

    private suspend fun budgets(): List<Budget> = toBudgets(dao.getBudgets(), dao.getCategories())

    private suspend fun setArchived(id: Long, archived: Boolean) {
        dao.getById(id)?.let { dao.update(it.copy(isArchived = archived)) }
    }

    private suspend fun replaceCategories(budget: Budget, categoryIds: Set<Long>, today: LocalDate) {
        if (categoryIds == budget.categoryIds) return
        freezePast(budget, today)
        dao.deleteCategoriesOf(budget.id)
        dao.insertCategories(categoryIds.map { BudgetCategoryEntity(budget.id, it) })
    }

    /** Stores the totals of the finished months that still follow the movements, before the categories change. */
    private suspend fun freezePast(budget: Budget, today: LocalDate) {
        val last = YearMonth.from(today).minusMonths(1)
        if (last < budget.startMonth) return
        val rows = dao.getMonths().of(budget)
        val expenses = expenses(budget.startMonth, last, today)
        dao.upsertMonths(
            monthsBetween(budget.startMonth, last)
                .map { budgetProgress(budget, rows, expenses, it) }
                .filterNot { it.isFrozen }
                .mapNotNull { p ->
                    rows.inForce(p.month)
                        ?.copy(month = p.month.toString(), spentMinor = p.spentMinor, committedMinor = p.committedMinor)
                },
        )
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
