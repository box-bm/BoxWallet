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
import com.boxdev.boxwallet.data.local.entity.TransactionType
import com.boxdev.boxwallet.data.rates.CurrencyChangeLock
import com.boxdev.boxwallet.data.rates.MovementWriteGuard
import com.boxdev.boxwallet.domain.model.BudgetProgress
import com.boxdev.boxwallet.domain.money.ExchangeRateResolver
import com.boxdev.boxwallet.domain.money.Money
import com.boxdev.boxwallet.domain.money.RateLookup
import com.boxdev.boxwallet.domain.money.RateSource
import com.boxdev.boxwallet.domain.money.TransactionAmounts
import com.boxdev.boxwallet.util.CurrentDay
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Currency
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
class BudgetRepositoryTest {

    private val gtq = Currency.getInstance("GTQ")
    private val december = YearMonth.of(2026, 12)
    private val january = YearMonth.of(2027, 1)
    private val february = YearMonth.of(2027, 2)
    private val days = MutableStateFlow(LocalDate.of(2027, 1, 15))

    private lateinit var db: BoxWalletDatabase
    private lateinit var prefs: UserPreferences
    private lateinit var repository: BudgetRepository
    private var cash = 0L
    private var card = 0L

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BoxWalletDatabase::class.java).allowMainThreadQueries().build()
        prefs = UserPreferences(context)
        prefs.setMainCurrency("GTQ")
        repository = BudgetRepository(db, prefs, CurrencyChangeLock(), CurrentDay(days))
        cash = db.accountDao().insert(AccountEntity(name = "Cash", type = "CASH", currencyCode = "GTQ", createdAt = 0L))
        card = db.accountDao().insert(
            AccountEntity(name = "Visa", type = "CREDIT_CARD", currencyCode = "GTQ", createdAt = 0L, statementClosingDay = 20, paymentDueDay = 5),
        )
        listOf(SUPER to "Super", DINING to "Restaurants", FUN to "Fun").forEach { (id, name) ->
            db.categoryDao().insert(CategoryEntity(id = id, name = name))
        }
    }

    /** DataStore outlives the test; leave it as other tests expect it (main USD). */
    @After
    fun tearDown() = runTest {
        prefs.setMainCurrency("USD")
        db.close()
    }

    /** A stored budget, past [start] included, without going through the repository. */
    private suspend fun seedBudget(
        vararg categories: Long,
        name: String = "Food",
        start: YearMonth = january,
        limit: Long = 100_000,
        isGlobal: Boolean = false,
        isArchived: Boolean = false,
    ): Long {
        val id = db.budgetDao().insert(
            BudgetEntity(
                name = name, icon = "Category", color = "DEFAULT", isGlobal = isGlobal, periodType = "MONTHLY",
                notificationsEnabled = true, isArchived = isArchived, startMonth = start.toString(),
            ),
        )
        db.budgetDao().insertCategories(categories.map { BudgetCategoryEntity(id, it) })
        db.budgetDao().upsertMonths(listOf(BudgetMonthEntity(id, start.toString(), limit)))
        return id
    }

    private suspend fun movement(
        amount: Long,
        date: LocalDateTime = LocalDateTime.of(2027, 1, 10, 9, 0),
        categoryId: Long? = SUPER,
        type: TransactionType = TransactionType.EXPENSE,
        cleared: Boolean = true,
        accountId: Long = cash,
    ): Long = db.transactionDao().insert(
        TransactionEntity(
            accountId = accountId, type = type.name, date = date.toInstant(ZoneOffset.UTC).toEpochMilli(),
            categoryId = categoryId, originalAmountMinor = amount, currencyCode = "GTQ", accountAmountMinor = amount,
            accountRate = BigDecimal.ONE, accountRateSource = RateSource.AUTO, amountMinor = amount,
            mainRate = BigDecimal.ONE, mainRateSource = RateSource.AUTO, isCleared = cleared,
        ),
    )

    private suspend fun progress(id: Long, month: YearMonth = january): BudgetProgress =
        repository.observeHistory(id, month, month).first().single()

    private suspend fun amounts(id: Long, month: YearMonth = january): Pair<Long, Long> =
        progress(id, month).let { it.spentMinor to it.committedMinor }

    @Test
    fun `a paid expense in the category is spent`() = runTest {
        val id = seedBudget(SUPER)
        movement(10_000)

        val p = progress(id)

        assertEquals(10, p.percent)
        assertEquals(90_000L, p.remainingMinor)
    }

    @Test
    fun `a foreign expense adds its frozen amount in the main currency`() = runTest {
        val id = seedBudget(SUPER)
        val tx = movement(1_000)
        db.transactionDao().update(
            db.transactionDao().getById(tx)!!.copy(currencyCode = "USD", accountAmountMinor = 7_700, amountMinor = 7_700, accountRate = BigDecimal("7.7")),
        )

        assertEquals(7_700L, progress(id).spentMinor)
    }

    @Test
    fun `only expenses count`() = runTest {
        val food = seedBudget(SUPER)
        val global = seedBudget(name = "All", isGlobal = true)
        (TransactionType.entries - TransactionType.EXPENSE).forEach { movement(5_000, type = it) }

        assertEquals(0L to 0L, amounts(food))
        assertEquals(0L to 0L, amounts(global))
    }

    @Test
    fun `a scheduled expense is committed until it is paid`() = runTest {
        val id = seedBudget(SUPER)
        val tx = movement(25_000, date = LocalDateTime.of(2027, 1, 20, 8, 0), cleared = false)
        assertEquals(0L to 25_000L, amounts(id))

        db.transactionDao().update(db.transactionDao().getById(tx)!!.copy(isCleared = true))

        assertEquals(25_000L to 0L, amounts(id))
    }

    @Test
    fun `a card expense is spent once its day comes`() = runTest {
        val id = seedBudget(SUPER)
        movement(1_000, date = LocalDateTime.of(2027, 1, 10, 9, 0), cleared = false, accountId = card)
        movement(2_000, date = LocalDateTime.of(2027, 1, 20, 9, 0), cleared = false, accountId = card)
        assertEquals(1_000L to 2_000L, amounts(id))

        days.value = LocalDate.of(2027, 1, 20)

        assertEquals(3_000L to 0L, amounts(id))
    }

    @Test
    fun `each installment counts in the month of its closing`() = runTest {
        val id = seedBudget(SUPER)
        val lookup = object : RateLookup {
            override suspend fun exact(day: LocalDate, code: String) = BigDecimal.ONE
            override suspend fun nearest(day: LocalDate, code: String) = BigDecimal.ONE
            override suspend fun download(day: LocalDate) = false
        }
        val resolver = ExchangeRateResolver(lookup) { days.value }
        val amounts = TransactionAmounts(resolver)
        InstallmentPlanRepository(
            db, db.installmentPlanDao(), db.transactionDao(), db.accountDao(), amounts, resolver,
            MovementWriteGuard(CurrencyChangeLock(), prefs, db.accountDao(), amounts), prefs, CurrentDay(days),
        ).create(NewInstallmentPlan(card, "TV", SUPER, Money(120_000, gtq), 3, LocalDateTime.of(2027, 1, 5, 10, 0)))

        assertEquals(List(3) { 0L to 40_000L }, (0L..2L).map { amounts(id, january.plusMonths(it)) })

        days.value = LocalDate.of(2027, 3, 20)

        assertEquals(List(3) { 40_000L to 0L }, (0L..2L).map { amounts(id, january.plusMonths(it)) })
    }

    @Test
    fun `an account left out of the total counts too`() = runTest {
        val id = seedBudget(SUPER)
        db.accountDao().update(db.accountDao().getById(cash)!!.copy(includeInTotal = false))
        movement(3_000)

        assertEquals(3_000L, progress(id).spentMinor)
    }

    @Test
    fun `an expense without category only counts in the global budget`() = runTest {
        val food = seedBudget(SUPER)
        val global = seedBudget(name = "All", isGlobal = true)
        movement(3_000, categoryId = null)

        assertEquals(0L, progress(food).spentMinor)
        assertEquals(3_000L, progress(global).spentMinor)
    }

    @Test
    fun `midnight on the 1st belongs to the new month and the old one keeps its result`() = runTest {
        val id = seedBudget(SUPER)
        movement(30_000, date = LocalDateTime.of(2027, 1, 31, 23, 59))
        days.value = LocalDate.of(2027, 2, 1)
        assertEquals(0L, progress(id, february).spentMinor)

        movement(4_000, date = LocalDateTime.of(2027, 2, 1, 0, 0))

        assertEquals(4_000L, progress(id, february).spentMinor)
        assertEquals(30_000L, progress(id, january).spentMinor)
    }

    @Test
    fun `a month lists the active budgets that had started, global first`() = runTest {
        seedBudget(SUPER, name = "Food")
        seedBudget(DINING, name = "Later", start = february)
        seedBudget(FUN, name = "Old", isArchived = true)
        seedBudget(name = "All", isGlobal = true)
        movement(1_000)

        assertEquals(listOf("All", "Food"), repository.observeMonth(january).first().map { it.budget.name })
    }

    @Test
    fun `the range report starts with each budget and includes archived ones`() = runTest {
        seedBudget(SUPER, name = "Food", start = december)
        seedBudget(FUN, name = "Old", isArchived = true)
        movement(1_000, date = LocalDateTime.of(2026, 12, 5, 9, 0))

        val rows = repository.progressBetween(YearMonth.of(2026, 11), january)

        assertEquals(
            listOf(Triple(december, "Food", 1_000L), Triple(january, "Food", 0L), Triple(january, "Old", 0L)),
            rows.map { Triple(it.month, it.budget.name, it.spentMinor) },
        )
    }

    private companion object {
        const val SUPER = 101L
        const val DINING = 102L
        const val FUN = 103L
    }
}
