package com.boxdev.boxwallet.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.boxdev.boxwallet.data.datastore.UserPreferences
import com.boxdev.boxwallet.data.local.database.BoxWalletDatabase
import com.boxdev.boxwallet.data.local.entity.AccountEntity
import com.boxdev.boxwallet.data.local.entity.BudgetCategoryEntity
import com.boxdev.boxwallet.data.local.entity.BudgetEntity
import com.boxdev.boxwallet.data.local.entity.BudgetMonthEntity
import com.boxdev.boxwallet.data.local.entity.CategoryEntity
import com.boxdev.boxwallet.data.local.entity.TransactionEntity
import com.boxdev.boxwallet.data.rates.CurrencyChangeLock
import com.boxdev.boxwallet.domain.model.AccountColor
import com.boxdev.boxwallet.domain.model.Category
import com.boxdev.boxwallet.domain.money.RateSource
import com.boxdev.boxwallet.util.CurrentDay
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CategoryRepositoryTest {

    private lateinit var db: BoxWalletDatabase
    private lateinit var repository: CategoryRepository
    private lateinit var budgets: BudgetRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BoxWalletDatabase::class.java).allowMainThreadQueries().build()
        budgets = BudgetRepository(db, UserPreferences(context), CurrencyChangeLock(), CurrentDay(flowOf(LocalDate.of(2027, 1, 15))))
        repository = CategoryRepository(db.categoryDao(), budgets)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `a category keeps its color`() = runTest {
        repository.insertCategory(Category(name = "Super", icon = "ShoppingCart", color = AccountColor.ORANGE))

        assertEquals(AccountColor.ORANGE, repository.getAllCategories().first().single().color)
    }

    @Test
    fun `a category without a color reads as DEFAULT`() = runTest {
        db.categoryDao().insert(CategoryEntity(name = "X"))

        assertEquals(AccountColor.DEFAULT, repository.getAllCategories().first().single().color)
    }

    @Test
    fun `an unknown color key reads as DEFAULT`() = runTest {
        db.categoryDao().insert(CategoryEntity(name = "X", color = "MAUVE"))

        assertEquals(AccountColor.DEFAULT, repository.getAllCategories().first().single().color)
    }

    private suspend fun budgetSince(month: String, isArchived: Boolean, vararg categories: Long): Long {
        val id = db.budgetDao().insert(
            BudgetEntity(
                name = "Food", icon = "Category", color = "DEFAULT", isGlobal = false, periodType = "MONTHLY",
                notificationsEnabled = true, isArchived = isArchived, startMonth = month,
            ),
        )
        db.budgetDao().insertCategories(categories.map { BudgetCategoryEntity(id, it) })
        db.budgetDao().upsertMonths(listOf(BudgetMonthEntity(id, month, 100_000)))
        return id
    }

    private suspend fun spendInDecember(categoryId: Long) {
        val cash = db.accountDao().insert(AccountEntity(name = "Cash", type = "CASH", currencyCode = "GTQ", createdAt = 0L))
        db.transactionDao().insert(
            TransactionEntity(
                accountId = cash, type = "EXPENSE", categoryId = categoryId,
                date = LocalDate.of(2026, 12, 5).atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
                originalAmountMinor = 40_000, currencyCode = "GTQ", accountAmountMinor = 40_000, accountRate = BigDecimal.ONE,
                accountRateSource = RateSource.AUTO, amountMinor = 40_000, mainRate = BigDecimal.ONE,
                mainRateSource = RateSource.AUTO, isCleared = true,
            ),
        )
    }

    private suspend fun decemberSpent(id: Long): Long =
        YearMonth.of(2026, 12).let { budgets.observeHistory(id, it, it).first().single().spentMinor }

    private suspend fun twoCategories() =
        db.categoryDao().insertAll(listOf(CategoryEntity(id = 1, name = "Super"), CategoryEntity(id = 2, name = "Dining")))

    @Test
    fun `deleting a category takes it out of its budget and keeps past months`() = runTest {
        twoCategories()
        val id = budgetSince("2026-12", false, 1, 2)
        spendInDecember(1)

        repository.deleteCategory(1)

        val budget = budgets.observeBudgets().first().single()
        assertEquals(setOf(2L), budget.categoryIds)
        assertFalse(budget.isArchived)
        assertEquals(40_000L, decemberSpent(id))
        assertEquals(listOf(2L), repository.getAllCategories().first().map { it.id })
    }

    @Test
    fun `a budget left without categories is archived`() = runTest {
        twoCategories()
        budgetSince("2026-12", false, 1)

        repository.deleteCategory(1)

        assertTrue(budgets.observeBudgets().first().single().isArchived)
    }

    @Test
    fun `an archived budget keeps its history when its category is deleted`() = runTest {
        twoCategories()
        val id = budgetSince("2026-12", true, 1)
        spendInDecember(1)

        repository.deleteCategory(1)

        assertEquals(40_000L, decemberSpent(id))
    }

    @Test
    fun `categories used last come first, and the unused ones by name`() = runTest {
        db.categoryDao().insertAll(
            listOf("Zoo", "Alpha", "Dining", "Super").mapIndexed { i, name -> CategoryEntity(id = i + 1L, name = name) },
        )
        spendInDecember(4)
        spendInDecember(3)

        assertEquals(listOf("Dining", "Super", "Alpha", "Zoo"), repository.getCategoriesByRecentUse().first().map { it.name })
    }
}
