package com.boxdev.boxwallet.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.boxdev.boxwallet.data.local.entity.BudgetAlertEntity
import com.boxdev.boxwallet.data.local.entity.BudgetCategoryEntity
import com.boxdev.boxwallet.data.local.entity.BudgetEntity
import com.boxdev.boxwallet.data.local.entity.BudgetMonthEntity
import kotlinx.coroutines.flow.Flow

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
}
