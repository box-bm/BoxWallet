package com.boxdev.boxwallet.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.boxdev.boxwallet.data.datastore.UserPreferences
import com.boxdev.boxwallet.data.local.database.BoxWalletDatabase
import com.boxdev.boxwallet.data.local.entity.BudgetCategoryEntity
import com.boxdev.boxwallet.data.local.entity.BudgetEntity
import com.boxdev.boxwallet.data.local.entity.BudgetMonthEntity
import com.boxdev.boxwallet.data.local.entity.CategoryEntity
import com.boxdev.boxwallet.data.rates.CurrencyChangeLock
import com.boxdev.boxwallet.util.CurrentDay
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DataManagementRepositoryTest {

    private lateinit var db: BoxWalletDatabase
    private lateinit var budgets: BudgetRepository
    private lateinit var repository: DataManagementRepository

    /** "Food" (id 1, one category) and the global "All" (id 2), both with December frozen at 40,000. */
    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BoxWalletDatabase::class.java).allowMainThreadQueries().build()
        budgets = BudgetRepository(db, UserPreferences(context), CurrencyChangeLock(), CurrentDay(flowOf(LocalDate.of(2027, 1, 15))))
        repository = DataManagementRepository(db.transactionDao(), db.categoryDao(), db.loanDao(), db, budgets)
        db.categoryDao().insert(CategoryEntity(id = 1, name = "Super"))
        listOf(1L to false, 2L to true).forEach { (id, global) ->
            db.budgetDao().insert(
                BudgetEntity(
                    id = id, name = if (global) "All" else "Food", icon = "Category", color = "DEFAULT", isGlobal = global,
                    periodType = "MONTHLY", notificationsEnabled = true, isArchived = false, startMonth = "2026-12",
                ),
            )
            db.budgetDao().upsertMonths(listOf(BudgetMonthEntity(id, "2026-12", 100_000, spentMinor = 40_000, committedMinor = 0)))
        }
        db.budgetDao().insertCategories(listOf(BudgetCategoryEntity(1, 1)))
    }

    @After
    fun tearDown() = db.close()

    private suspend fun archivedById() = budgets.observeBudgets().first().associate { it.id to it.isArchived }

    private suspend fun decemberSpent(id: Long) =
        YearMonth.of(2026, 12).let { budgets.observeHistory(id, it, it).first().single().spentMinor }

    @Test
    fun `clearing categories archives the category budgets only`() = runTest {
        repository.clearCategories()

        assertEquals(mapOf(1L to true, 2L to false), archivedById())
        assertEquals(40_000L, decemberSpent(1))
        assertEquals(emptyList<CategoryEntity>(), db.categoryDao().getAllCategoriesSync())
    }

    @Test
    fun `clearing everything deletes the budgets`() = runTest {
        repository.clearAll()

        assertEquals(emptyMap<Long, Boolean>(), archivedById())
        assertEquals(emptyList<CategoryEntity>(), db.categoryDao().getAllCategoriesSync())
    }

    @Test
    fun `clearing movements keeps the budgets with nothing spent`() = runTest {
        repository.clearTransactions()

        assertEquals(mapOf(1L to false, 2L to false), archivedById())
        assertEquals(0L, decemberSpent(1))
    }
}
