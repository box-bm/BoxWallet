package com.boxdev.boxwallet.data.local.dao

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.boxdev.boxwallet.data.local.database.BoxWalletDatabase
import com.boxdev.boxwallet.data.local.entity.AccountEntity
import com.boxdev.boxwallet.data.local.entity.InstallmentPlanEntity
import com.boxdev.boxwallet.data.local.entity.TransactionEntity
import com.boxdev.boxwallet.domain.money.RateSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TransactionDaoTest {

    private lateinit var db: BoxWalletDatabase
    private lateinit var dao: TransactionDao
    private lateinit var accountDao: AccountDao
    private var accountId: Long = 0

    @Before
    fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            BoxWalletDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = db.transactionDao()
        accountDao = db.accountDao()
        accountId = accountDao.insert(
            AccountEntity(name = "Main", type = "CHECKING", currencyCode = "GTQ", createdAt = 0L)
        )
    }

    @After
    fun tearDown() = db.close()

    private companion object {
        /** Start of "tomorrow" for these tests: cards count movements dated before it. */
        const val END_OF_TODAY = 86_400_000L
    }

    private fun tx(
        amountMinor: Long = 100,
        currencyCode: String = "GTQ",
        date: Long = 0L,
        type: String = "EXPENSE",
        isCleared: Boolean = true,
        installmentPlanId: Long? = null,
        loanId: Long? = null,
    ) = TransactionEntity(
        accountId = accountId,
        type = type,
        date = date,
        originalAmountMinor = amountMinor,
        currencyCode = currencyCode,
        accountAmountMinor = amountMinor,
        accountRate = BigDecimal.ONE,
        accountRateSource = RateSource.AUTO,
        amountMinor = amountMinor,
        mainRate = BigDecimal.ONE,
        mainRateSource = RateSource.AUTO,
        isCleared = isCleared,
        installmentPlanId = installmentPlanId,
        loanId = loanId,
    )

    @Test
    fun `sums use amountMinor`() = runTest {
        dao.insert(tx(amountMinor = 1050))
        dao.insert(tx(amountMinor = 250))

        assertEquals(1300L, dao.getTotalExpense(END_OF_TODAY).first())
    }

    @Test
    fun `adjustments do not change income or expense totals`() = runTest {
        dao.insert(tx(amountMinor = 1000, type = "INCOME"))
        dao.insert(tx(amountMinor = 300, type = "EXPENSE"))
        dao.insert(tx(amountMinor = 5000, type = "ADJUSTMENT_IN"))
        dao.insert(tx(amountMinor = 200, type = "ADJUSTMENT_OUT"))

        assertEquals(1000L, dao.getTotalIncome(END_OF_TODAY).first())
        assertEquals(300L, dao.getTotalExpense(END_OF_TODAY).first())
    }

    @Test
    fun `card movements count in totals whether cleared or not, up to today`() = runTest {
        val card = accountDao.insert(AccountEntity(name = "Visa", type = "CREDIT_CARD", currencyCode = "GTQ", createdAt = 0L))
        dao.insert(tx(amountMinor = 300, isCleared = false, date = 1_000L).copy(accountId = card))
        dao.insert(tx(amountMinor = 50, isCleared = false, date = END_OF_TODAY).copy(accountId = card)) // tomorrow
        dao.insert(tx(amountMinor = 70, isCleared = false, date = 1_000L)) // pending on a checking account
        dao.insert(tx(amountMinor = 20, isCleared = true, date = 1_000L))

        assertEquals(320L, dao.getTotalExpense(END_OF_TODAY).first())
        assertEquals(320L, dao.getTotalExpenseBetweenDates(0L, END_OF_TODAY + 10_000L, END_OF_TODAY).first())
    }

    @Test
    fun `card income counts in month totals whether cleared or not`() = runTest {
        val card = accountDao.insert(AccountEntity(name = "Visa", type = "CREDIT_CARD", currencyCode = "GTQ", createdAt = 0L))
        dao.insert(tx(amountMinor = 400, type = "INCOME", isCleared = false, date = 1_000L).copy(accountId = card))

        assertEquals(400L, dao.getTotalIncome(END_OF_TODAY).first())
        assertEquals(400L, dao.getTotalIncomeBetweenDates(0L, 2_000L, END_OF_TODAY).first())
    }

    @Test
    fun `recentCurrencies orders by uses then recency`() = runTest {
        repeat(3) { dao.insert(tx(currencyCode = "GTQ", date = 1_000L + it)) }
        dao.insert(tx(currencyCode = "USD", date = 5_000L))
        dao.insert(tx(currencyCode = "EUR", date = 100L))

        val codes = dao.recentCurrencies(limit = 10).first().map { it.currencyCode }

        assertEquals(listOf("GTQ", "USD", "EUR"), codes)
    }

    @Test(expected = SQLiteConstraintException::class)
    fun `account delete is restricted while transactions exist`() = runTest {
        dao.insert(tx())

        accountDao.deleteById(accountId)
    }

    @Test
    fun `a future installment is hidden and today's is listed`() = runTest {
        val plan = db.installmentPlanDao().insert(
            InstallmentPlanEntity(
                accountId = accountId, description = "TV", currencyCode = "GTQ", originalMinor = 200,
                accountTotalMinor = 200, accountRate = BigDecimal.ONE, accountRateSource = RateSource.AUTO,
                installments = 2, purchaseDate = 0L,
            )
        )
        val today = dao.insert(tx(date = END_OF_TODAY - 1, installmentPlanId = plan))
        dao.insert(tx(date = END_OF_TODAY, installmentPlanId = plan))
        val plainFuture = dao.insert(tx(date = END_OF_TODAY + 5_000))

        assertEquals(setOf(today, plainFuture), dao.getAllTransactions(END_OF_TODAY).first().map { it.id }.toSet())
        assertEquals(2, dao.observeByAccount(accountId, END_OF_TODAY).first().size)
        // Home's list stops at today, planned or not.
        assertEquals(listOf(today), dao.getLatestTransactions(10, END_OF_TODAY).first().map { it.id })
        assertEquals(2, dao.getTransactionsBetweenDates(0L, END_OF_TODAY * 3, END_OF_TODAY).first().size)
    }

    private suspend fun loan(): Long = db.loanDao().insert(
        com.boxdev.boxwallet.data.local.entity.LoanEntity(
            name = "Ana", totalAmountMinor = 1000, currencyCode = "GTQ", accountId = accountId, totalInstallments = 1,
            startDate = 0L, loanType = "EXPENSE", frequency = "MONTHLY",
        )
    )

    @Test
    fun `loan movements are listed by account and globally`() = runTest {
        val loanId = loan()
        val other = accountDao.insert(AccountEntity(name = "Other", type = "CHECKING", currencyCode = "GTQ", createdAt = 0L))
        val disbursement = dao.insert(tx(type = "LOAN_IN", loanId = loanId, date = 1_000L))
        val payment = dao.insert(tx(type = "LOAN_OUT", loanId = loanId, date = 2_000L))
        val plain = dao.insert(tx(date = 3_000L).copy(accountId = other))
        val all = setOf(disbursement, payment, plain)

        assertEquals(all, dao.getAllTransactions(END_OF_TODAY).first().map { it.id }.toSet())
        assertEquals(setOf(disbursement, payment), dao.observeByAccount(accountId, END_OF_TODAY).first().map { it.id }.toSet())
        assertEquals(all, dao.getLatestTransactions(10, END_OF_TODAY).first().map { it.id }.toSet())
        assertEquals(all, dao.getTransactionsBetweenDates(0L, 10_000L, END_OF_TODAY).first().map { it.id }.toSet())
    }

    @Test
    fun `income and expense totals leave loan movements out`() = runTest {
        val loanId = loan()
        dao.insert(tx(amountMinor = 1000, type = "INCOME"))
        dao.insert(tx(amountMinor = 300, type = "EXPENSE"))
        dao.insert(tx(amountMinor = 5000, type = "LOAN_IN", loanId = loanId))
        dao.insert(tx(amountMinor = 700, type = "LOAN_OUT", loanId = loanId))

        assertEquals(1000L, dao.getTotalIncome(END_OF_TODAY).first())
        assertEquals(300L, dao.getTotalExpense(END_OF_TODAY).first())
    }

    @Test
    fun `counted and scheduled split a period without overlap`() = runTest {
        val card = accountDao.insert(AccountEntity(name = "Visa", type = "CREDIT_CARD", currencyCode = "GTQ", createdAt = 0L))
        dao.insert(tx(amountMinor = 300, isCleared = false, date = 1_000L).copy(accountId = card)) // card, today
        dao.insert(tx(amountMinor = 50, isCleared = false, date = END_OF_TODAY).copy(accountId = card)) // card, tomorrow
        dao.insert(tx(amountMinor = 70, isCleared = false, date = 1_000L)) // pending on a checking account
        dao.insert(tx(amountMinor = 20, isCleared = true, date = 1_000L))
        dao.insert(tx(amountMinor = 9, isCleared = true, date = END_OF_TODAY * 2)) // the next period's first instant
        val end = END_OF_TODAY * 2

        val counted = dao.getCountedBetweenDates(0L, end, END_OF_TODAY).first()
        assertEquals(setOf(300L, 20L), counted.map { it.amountMinor }.toSet())
        assertEquals(counted.sumOf { it.amountMinor }, dao.getTotalExpenseBetweenDates(0L, end, END_OF_TODAY).first())
        assertEquals(120L, dao.getScheduledTotal("EXPENSE", 0L, end, END_OF_TODAY).first())
        assertEquals(null, dao.getScheduledTotal("INCOME", 0L, end, END_OF_TODAY).first())
    }

    @Test
    fun `the latest movements stop at today`() = runTest {
        val today = dao.insert(tx(date = 1_000L, isCleared = false))
        dao.insert(tx(date = END_OF_TODAY))

        assertEquals(listOf(today), dao.getLatestTransactions(5, END_OF_TODAY).first().map { it.id })
    }
}
