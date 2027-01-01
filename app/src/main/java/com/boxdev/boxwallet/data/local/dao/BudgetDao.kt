package com.boxdev.boxwallet.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.boxdev.boxwallet.data.local.entity.BudgetAlertEntity
import com.boxdev.boxwallet.data.local.entity.BudgetCategoryEntity
import com.boxdev.boxwallet.data.local.entity.BudgetEntity
import com.boxdev.boxwallet.data.local.entity.BudgetMonthEntity
import com.boxdev.boxwallet.data.local.entity.TransactionEntity
import com.boxdev.boxwallet.domain.model.MonthlyExpense
import kotlinx.coroutines.flow.Flow

/**
 * Expenses dated in [start, end) by month and category. What the balances count ([COUNTED]) is spent;
 * the rest is committed.
 */
private const val MONTHLY_EXPENSES =
    "SELECT strftime('%Y-%m', t.date / 1000, 'unixepoch') AS month, t.categoryId AS categoryId, " +
        "SUM(CASE WHEN $COUNTED THEN t.amountMinor ELSE 0 END) AS spentMinor, " +
        "SUM(CASE WHEN $COUNTED THEN 0 ELSE t.amountMinor END) AS committedMinor " +
        "FROM transactions t JOIN accounts a ON a.id = t.accountId " +
        "WHERE t.type = 'EXPENSE' AND t.date >= :start AND t.date < :end " +
        "GROUP BY month, t.categoryId"

/** An expense and whether it is already spent ([COUNTED]) or still committed. */
data class BudgetMovementRow(@Embedded val transaction: TransactionEntity, val isCounted: Boolean)

@Dao
interface BudgetDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(budget: BudgetEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(budgets: List<BudgetEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategories(categories: List<BudgetCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAlerts(alerts: List<BudgetAlertEntity>)

    @Upsert
    suspend fun upsertMonths(months: List<BudgetMonthEntity>)

    @Update
    suspend fun update(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM budget_categories WHERE budgetId = :budgetId")
    suspend fun deleteCategoriesOf(budgetId: Long)

    /** Past months are computed from their movements again. */
    @Query("UPDATE budget_months SET spentMinor = NULL, committedMinor = NULL")
    suspend fun clearFrozenTotals()

    /** Categories, months and alerts go by cascade. */
    @Query("DELETE FROM budgets")
    suspend fun deleteAll()

    @Query("SELECT * FROM budgets WHERE id = :id")
    suspend fun getById(id: Long): BudgetEntity?

    @Query("SELECT * FROM budgets ORDER BY id")
    fun observeBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets ORDER BY id")
    suspend fun getBudgets(): List<BudgetEntity>

    @Query("SELECT * FROM budget_categories")
    fun observeCategories(): Flow<List<BudgetCategoryEntity>>

    @Query("SELECT * FROM budget_categories")
    suspend fun getCategories(): List<BudgetCategoryEntity>

    @Query("SELECT * FROM budget_months ORDER BY budgetId, month")
    fun observeMonths(): Flow<List<BudgetMonthEntity>>

    @Query("SELECT * FROM budget_months ORDER BY budgetId, month")
    suspend fun getMonths(): List<BudgetMonthEntity>

    @Query("SELECT * FROM budget_alerts")
    fun observeAlerts(): Flow<List<BudgetAlertEntity>>

    @Query("SELECT * FROM budget_alerts")
    suspend fun getAlerts(): List<BudgetAlertEntity>

    @Query(MONTHLY_EXPENSES)
    fun observeMonthlyExpenses(start: Long, end: Long, endOfToday: Long): Flow<List<MonthlyExpense>>

    @Query(MONTHLY_EXPENSES)
    suspend fun getMonthlyExpenses(start: Long, end: Long, endOfToday: Long): List<MonthlyExpense>

    /** The expenses [MONTHLY_EXPENSES] adds up, newest first. */
    @Query(
        "SELECT t.*, CASE WHEN $COUNTED THEN 1 ELSE 0 END AS isCounted " +
            "FROM transactions t JOIN accounts a ON a.id = t.accountId " +
            "WHERE t.type = 'EXPENSE' AND t.date >= :start AND t.date < :end ORDER BY t.date DESC, t.id DESC"
    )
    fun observeExpenses(start: Long, end: Long, endOfToday: Long): Flow<List<BudgetMovementRow>>
}
