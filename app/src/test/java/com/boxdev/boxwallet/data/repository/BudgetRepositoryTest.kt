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
import com.boxdev.boxwallet.domain.model.AccountColor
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    private fun draft(
        vararg categories: Long,
        id: Long? = null,
        name: String = "Food",
        limit: Long = 100_000,
        currency: Currency = gtq,
        isGlobal: Boolean = false,
    ) = BudgetDraft(
        id = id, name = name, icon = "Category", color = AccountColor.TEAL, isGlobal = isGlobal,
        limit = Money(limit, currency), categoryIds = categories.toSet(), notificationsEnabled = true,
    )

    private suspend fun saved(draft: BudgetDraft): Long = (repository.save(draft) as BudgetSaveResult.Saved).id

    private suspend fun budget(id: Long) = repository.observeBudgets().first().single { it.id == id }

    @Test
    fun `a new budget starts this month with its limit`() = runTest {
        val id = saved(draft(SUPER, DINING))

        val budget = budget(id)
        assertEquals(january, budget.startMonth)
        assertEquals(setOf(SUPER, DINING), budget.categoryIds)
        assertEquals(AccountColor.TEAL, budget.color)
        assertEquals(listOf(BudgetMonthEntity(id, "2027-01", 100_000)), db.budgetDao().getMonths())
    }

    @Test
    fun `a limit changed mid-month applies to this month and the next ones`() = runTest {
        val id = seedBudget(SUPER, start = YearMonth.of(2026, 11))

        saved(draft(SUPER, id = id, limit = 200_000))

        assertEquals(listOf<Long?>(100_000, 200_000, 200_000), listOf(december, january, february).map { progress(id, it).limitMinor })
    }

    /** A budget written as 350.00 EUR, seen after the main currency changed. */
    private suspend fun seedConverted(start: YearMonth): Long {
        val id = seedBudget(SUPER, start = start)
        db.budgetDao().upsertMonths(
            listOf(BudgetMonthEntity(id, start.toString(), 100_000, typedLimitMinor = 35_000, typedCurrencyCode = "EUR")),
        )
        return id
    }

    @Test
    fun `saving a budget without touching its limit keeps the amount it was written with`() = runTest {
        val id = seedConverted(january)

        saved(draft(SUPER, id = id, name = "Renamed", limit = 100_000))

        assertEquals(
            listOf(BudgetMonthEntity(id, "2027-01", 100_000, typedLimitMinor = 35_000, typedCurrencyCode = "EUR")),
            db.budgetDao().getMonths(),
        )
    }

    @Test
    fun `a new limit replaces the amount written in the old currency`() = runTest {
        val id = seedConverted(january)

        saved(draft(SUPER, id = id, limit = 200_000))

        assertEquals(listOf(BudgetMonthEntity(id, "2027-01", 200_000)), db.budgetDao().getMonths())
    }

    @Test
    fun `freezing past months keeps the amount their limit was written with`() = runTest {
        val id = seedConverted(YearMonth.of(2026, 11))

        saved(draft(DINING, id = id, limit = 100_000))

        assertEquals(
            listOf("2026-11", "2026-12", "2027-01").map { Triple(it, 35_000L, "EUR") },
            db.budgetDao().getMonths().map { Triple(it.month, it.typedLimitMinor, it.typedCurrencyCode) },
        )
    }

    @Test
    fun `a category of another active budget is refused, one of an archived budget is not`() = runTest {
        seedBudget(SUPER, name = "Food")
        seedBudget(FUN, name = "Old", isArchived = true)

        assertEquals(BudgetSaveResult.CategoryTaken(SUPER, "Food"), repository.save(draft(SUPER, DINING, name = "Other")))
        assertTrue(repository.save(draft(FUN, name = "Fun")) is BudgetSaveResult.Saved)
    }

    @Test
    fun `there is at most one active global budget`() = runTest {
        val first = saved(draft(name = "All", isGlobal = true))

        assertEquals(BudgetSaveResult.GlobalExists, repository.save(draft(name = "Again", isGlobal = true)))
        assertEquals(BudgetSaveResult.Saved(first), repository.save(draft(name = "Everything", isGlobal = true, id = first)))
    }

    @Test
    fun `a limit in a currency that is no longer the main one writes nothing`() = runTest {
        assertEquals(BudgetSaveResult.CurrencyChanged, repository.save(draft(SUPER, currency = Currency.getInstance("USD"))))
        assertEquals(emptyList<BudgetEntity>(), db.budgetDao().getBudgets())
    }

    @Test
    fun `changing the categories keeps the result of past months`() = runTest {
        val id = seedBudget(SUPER, DINING, start = december)
        movement(40_000, date = LocalDateTime.of(2026, 12, 5, 9, 0), categoryId = DINING)
        movement(5_000, date = LocalDateTime.of(2026, 12, 20, 9, 0), cleared = false)
        movement(7_000, categoryId = DINING)

        saved(draft(SUPER, id = id, limit = 300_000))

        val past = progress(id, december)
        assertEquals(40_000L to 5_000L, past.spentMinor to past.committedMinor)
        assertEquals(100_000L, past.limitMinor)
        assertTrue(past.isFrozen)
        assertEquals(0L, progress(id).spentMinor)
        assertFalse(progress(id).isFrozen)
    }

    @Test
    fun `saving the same categories freezes nothing`() = runTest {
        val id = seedBudget(SUPER, start = december)

        saved(draft(SUPER, id = id, name = "Groceries"))

        assertFalse(progress(id, december).isFrozen)
    }

    @Test
    fun `a frozen month is never rewritten`() = runTest {
        val id = seedBudget(SUPER, DINING, start = december)
        movement(40_000, date = LocalDateTime.of(2026, 12, 5, 9, 0), categoryId = DINING)
        saved(draft(SUPER, id = id))

        saved(draft(FUN, id = id))

        assertEquals(40_000L, progress(id, december).spentMinor)
    }

    @Test
    fun `reactivating leaves out taken categories and keeps the past`() = runTest {
        val old = seedBudget(SUPER, FUN, name = "Old", start = december, isArchived = true)
        movement(9_000, date = LocalDateTime.of(2026, 12, 5, 9, 0))
        seedBudget(SUPER, name = "Food")

        assertTrue(repository.reactivate(old))

        assertEquals(setOf(FUN), budget(old).categoryIds)
        assertFalse(budget(old).isArchived)
        assertEquals(9_000L, progress(old, december).spentMinor)
    }

    @Test
    fun `a budget that would end up empty or as a second global stays archived`() = runTest {
        val taken = seedBudget(SUPER, name = "Old", isArchived = true)
        seedBudget(SUPER, name = "Food")
        val oldGlobal = seedBudget(name = "Old all", isGlobal = true, isArchived = true)
        seedBudget(name = "All", isGlobal = true)

        assertFalse(repository.reactivate(taken))
        assertFalse(repository.reactivate(oldGlobal))
        assertTrue(budget(taken).isArchived && budget(oldGlobal).isArchived)
    }

    @Test
    fun `archiving hides a budget and keeps its history`() = runTest {
        val id = seedBudget(SUPER)
        movement(1_000)

        repository.archive(id)

        assertEquals(emptyList<BudgetProgress>(), repository.observeMonth(january).first())
        assertEquals(1_000L, progress(id).spentMinor)
    }

    @Test
    fun `deleting a budget removes its history`() = runTest {
        val id = seedBudget(SUPER)

        repository.delete(id)

        assertEquals(emptyList<BudgetEntity>(), db.budgetDao().getBudgets())
        assertEquals(emptyList<BudgetMonthEntity>(), db.budgetDao().getMonths())
    }

    /** (budget, threshold) of each notice due now. */
    private suspend fun alerts() = repository.claimAlerts().map { it.progress.budget.id to it.threshold }

    @Test
    fun `each threshold is announced once, even if the spending drops and comes back`() = runTest {
        val id = seedBudget(SUPER)
        movement(79_999)
        assertEquals(emptyList<Pair<Long, Int>>(), alerts())

        val tx = movement(1)
        assertEquals(listOf(id to 80), alerts())
        assertEquals(emptyList<Pair<Long, Int>>(), alerts())

        db.transactionDao().deleteById(tx)
        assertEquals(emptyList<Pair<Long, Int>>(), alerts())
        movement(1)
        assertEquals(emptyList<Pair<Long, Int>>(), alerts())

        movement(20_000)
        assertEquals(listOf(id to 100), alerts())
        assertEquals(emptyList<Pair<Long, Int>>(), alerts())
    }

    @Test
    fun `crossing both thresholds at once announces only the limit`() = runTest {
        val id = seedBudget(SUPER)
        movement(150_000)

        assertEquals(listOf(id to 100), alerts())
        assertEquals(emptyList<Pair<Long, Int>>(), alerts())
        assertEquals(setOf(80, 100), db.budgetDao().getAlerts().map { it.threshold }.toSet())
    }

    @Test
    fun `a new month announces again`() = runTest {
        val id = seedBudget(SUPER)
        movement(90_000)
        alerts()

        days.value = LocalDate.of(2027, 2, 1)
        movement(90_000, date = LocalDateTime.of(2027, 2, 1, 9, 0))

        assertEquals(listOf(id to 80), alerts())
    }

    @Test
    fun `scheduled expenses, past months and archived budgets announce nothing`() = runTest {
        seedBudget(SUPER, start = december)
        seedBudget(FUN, isArchived = true)
        movement(200_000, cleared = false)
        movement(200_000, date = LocalDateTime.of(2026, 12, 5, 9, 0))
        movement(200_000, categoryId = FUN)

        assertEquals(emptyList<Pair<Long, Int>>(), alerts())
    }

    @Test
    fun `a budget with notices off is marked without announcing`() = runTest {
        val id = saved(draft(SUPER).copy(notificationsEnabled = false))
        movement(90_000)
        assertEquals(emptyList<Pair<Long, Int>>(), alerts())

        saved(draft(SUPER, id = id))

        assertEquals(emptyList<Pair<Long, Int>>(), alerts())
    }

    @Test
    fun `saving or reactivating a budget already past a threshold doesn't announce it`() = runTest {
        movement(90_000)
        val id = saved(draft(SUPER))
        assertEquals(emptyList<Pair<Long, Int>>(), alerts())

        saved(draft(SUPER, id = id, limit = 50_000))
        assertEquals(emptyList<Pair<Long, Int>>(), alerts())

        val old = seedBudget(FUN, isArchived = true)
        movement(90_000, categoryId = FUN)
        repository.reactivate(old)
        assertEquals(emptyList<Pair<Long, Int>>(), alerts())
    }

    @Test
    fun `a budget's movements are split into counted and committed, newest first`() = runTest {
        val food = seedBudget(SUPER, DINING)
        val global = seedBudget(name = "All", isGlobal = true)
        val first = movement(1_000, date = LocalDateTime.of(2027, 1, 1, 0, 0))
        val second = movement(2_000, categoryId = DINING)
        val scheduled = movement(3_000, cleared = false)
        val charge = movement(4_000, date = LocalDateTime.of(2027, 1, 20, 0, 0), accountId = card)
        val other = movement(5_000, categoryId = null)
        movement(6_000, date = LocalDateTime.of(2027, 2, 1, 0, 0))
        movement(7_000, type = TransactionType.INCOME)

        val own = repository.observeMovements(food, january).first()
        assertEquals(listOf(second, first), own.counted.map { it.id })
        assertEquals(listOf(charge, scheduled), own.committed.map { it.id })
        assertTrue(other in repository.observeMovements(global, january).first().counted.map { it.id })
    }

    @Test
    fun `the current month follows the day`() = runTest {
        seedBudget(SUPER)
        assertEquals(january, repository.observeCurrentMonth().first().single().month)

        days.value = LocalDate.of(2027, 2, 1)

        assertEquals(february, repository.observeCurrentMonth().first().single().month)
    }

    private companion object {
        const val SUPER = 101L
        const val DINING = 102L
        const val FUN = 103L
    }
}
