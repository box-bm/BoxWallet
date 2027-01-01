package com.boxdev.boxwallet.data.local.dao

import androidx.room.*
import com.boxdev.boxwallet.data.local.entity.TransactionEntity
import com.boxdev.boxwallet.domain.model.TransferPair
import kotlinx.coroutines.flow.Flow

/** A local date (epoch day) and a currency that a movement on that day converts from. */
data class DayCurrency(val day: Long, val code: String)

data class CurrencyUsage(val currencyCode: String, val uses: Int, val lastUsed: Long)

/** Installments still to come on one account, in the account's currency. */
data class PendingInstallmentsRow(val accountId: Long, val pendingMinor: Long)

/** One movement of a card account; [accountAmountMinor] is unsigned, in the account's currency. */
data class CardMovementRow(val accountId: Long, val date: Long, val type: String, val accountAmountMinor: Long)

@Dao
interface TransactionDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Update
    suspend fun updateAll(transactions: List<TransactionEntity>)

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Everything but balance adjustments, loan installments included. */
    @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :accountId AND type NOT IN ('ADJUSTMENT_IN','ADJUSTMENT_OUT')")
    suspend fun countNonAdjustmentByAccount(accountId: Long): Int

    @Query("SELECT * FROM transactions WHERE accountId = :accountId AND type IN ('ADJUSTMENT_IN','ADJUSTMENT_OUT')")
    suspend fun getAdjustmentsByAccount(accountId: Long): List<TransactionEntity>

    @Query("DELETE FROM transactions WHERE accountId = :accountId AND type IN ('ADJUSTMENT_IN','ADJUSTMENT_OUT')")
    suspend fun deleteAdjustmentsByAccount(accountId: Long)

    /** The installments of one visacuotas plan, in date order. */
    @Query("SELECT * FROM transactions WHERE installmentPlanId = :planId ORDER BY date ASC, installmentNumber ASC")
    suspend fun getByPlanId(planId: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE installmentPlanId = :planId ORDER BY date ASC, installmentNumber ASC")
    fun observeByPlanId(planId: Long): Flow<List<TransactionEntity>>

    /** Every plan installment of the given accounts. */
    @Query("SELECT * FROM transactions WHERE installmentPlanId IS NOT NULL AND accountId IN (:accountIds)")
    fun observePlanInstallmentsOfAccounts(accountIds: List<Long>): Flow<List<TransactionEntity>>

    @Query("UPDATE transactions SET description = :description, categoryId = :categoryId WHERE installmentPlanId = :planId")
    suspend fun updateDetailsByPlanId(planId: Long, description: String, categoryId: Long?)

    /** Both legs of a transfer. */
    @Query("SELECT * FROM transactions WHERE transferId = :transferId")
    suspend fun getByTransferId(transferId: String): List<TransactionEntity>

    @Query("DELETE FROM transactions WHERE transferId = :transferId")
    suspend fun deleteByTransferId(transferId: String)

    /** Source and destination account of every transfer (its OUT row joined with its IN row). */
    @Query(
        "SELECT o.transferId AS transferId, o.accountId AS fromAccountId, i.accountId AS toAccountId " +
            "FROM transactions o JOIN transactions i ON i.transferId = o.transferId AND i.type = 'TRANSFER_IN' " +
            "WHERE o.type = 'TRANSFER_OUT'"
    )
    fun observeTransferPairs(): Flow<List<TransferPair>>

    /** Every movement of a `CREDIT_CARD` account dated before [endOfToday] (start of tomorrow), installments included. */
    @Query(
        "SELECT t.accountId AS accountId, t.date AS date, t.type AS type, t.accountAmountMinor AS accountAmountMinor " +
            "FROM transactions t JOIN accounts a ON a.id = t.accountId " +
            "WHERE a.type = 'CREDIT_CARD' AND t.date < :endOfToday"
    )
    fun observeCardMovements(endOfToday: Long): Flow<List<CardMovementRow>>

    /** Installment rows of [accountIds] dated from [endOfToday] (start of tomorrow) on, plan by plan in order. */
    @Query(
        "SELECT * FROM transactions WHERE installmentPlanId IS NOT NULL AND accountId IN (:accountIds) " +
            "AND date >= :endOfToday ORDER BY installmentPlanId, installmentNumber"
    )
    suspend fun getPendingInstallments(accountIds: List<Long>, endOfToday: Long): List<TransactionEntity>

    /** Installments of plans dated from [endOfToday] (start of tomorrow) on, summed per account. */
    @Query(
        "SELECT accountId AS accountId, SUM(accountAmountMinor) AS pendingMinor FROM transactions " +
            "WHERE installmentPlanId IS NOT NULL AND date >= :endOfToday GROUP BY accountId"
    )
    fun observePendingInstallments(endOfToday: Long): Flow<List<PendingInstallmentsRow>>

    /**
     * Source account of the newest transfer into any of [cardIds] whose source isn't archived and isn't one of
     * [cardIds] itself (moving money between a card's two currencies isn't paying it).
     */
    @Query(
        "SELECT o.accountId FROM transactions i " +
            "JOIN transactions o ON o.transferId = i.transferId AND o.type = 'TRANSFER_OUT' " +
            "JOIN accounts a ON a.id = o.accountId " +
            "WHERE i.type = 'TRANSFER_IN' AND i.accountId IN (:cardIds) AND o.accountId NOT IN (:cardIds) " +
            "AND a.isArchived = 0 " +
            "ORDER BY i.date DESC, i.id DESC LIMIT 1"
    )
    suspend fun lastPayerAccountId(cardIds: List<Long>): Long?

    @Query("DELETE FROM transactions WHERE loanId = :loanId")
    suspend fun deleteByLoanId(loanId: Long)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE (installmentPlanId IS NULL OR date < :endOfToday) ORDER BY date DESC")
    fun getAllTransactions(endOfToday: Long): Flow<List<TransactionEntity>>

    /** One account's movements, newest first; future plan installments are left out like in the global list. */
    @Query("SELECT * FROM transactions WHERE accountId = :accountId AND (installmentPlanId IS NULL OR date < :endOfToday) ORDER BY date DESC")
    fun observeByAccount(accountId: Long, endOfToday: Long): Flow<List<TransactionEntity>>

    /** Newest movements for Home, up to today: what is scheduled hasn't happened yet. A transfer counts once, by its TRANSFER_OUT row. */
    @Query("SELECT * FROM transactions WHERE type != 'TRANSFER_IN' AND date < :endOfToday ORDER BY date DESC LIMIT :limit")
    fun getLatestTransactions(limit: Int, endOfToday: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE date >= :startDate AND date < :endDate AND (installmentPlanId IS NULL OR date < :endOfToday) ORDER BY date DESC")
    fun getTransactionsBetweenDates(startDate: Long, endDate: Long, endOfToday: Long): Flow<List<TransactionEntity>>

    // Income and expense totals count what the balances count (AccountDao's COUNTED): cleared movements,
    // plus every card movement dated before :endOfToday, cleared or not.

    /** The movements the balances count, dated in [startDate, endDate), newest first. Reports total these. */
    @Query("SELECT t.* FROM transactions t JOIN accounts a ON a.id = t.accountId WHERE $COUNTED AND t.date >= :startDate AND t.date < :endDate ORDER BY t.date DESC")
    fun getCountedBetweenDates(startDate: Long, endDate: Long, endOfToday: Long): Flow<List<TransactionEntity>>

    /** The rest of [type] in [startDate, endDate): scheduled, pending, or installments still to be charged. */
    @Query("SELECT SUM(t.amountMinor) FROM transactions t JOIN accounts a ON a.id = t.accountId WHERE t.type = :type AND NOT $COUNTED AND t.date >= :startDate AND t.date < :endDate")
    fun getScheduledTotal(type: String, startDate: Long, endDate: Long, endOfToday: Long): Flow<Long?>

    @Query("SELECT SUM(t.amountMinor) FROM transactions t JOIN accounts a ON a.id = t.accountId WHERE t.type = 'INCOME' AND $COUNTED")
    fun getTotalIncome(endOfToday: Long): Flow<Long?>

    @Query("SELECT SUM(t.amountMinor) FROM transactions t JOIN accounts a ON a.id = t.accountId WHERE t.type = 'EXPENSE' AND $COUNTED")
    fun getTotalExpense(endOfToday: Long): Flow<Long?>

    /** Disbursements and payments of every loan dated in the range. */
    @Query("SELECT * FROM transactions WHERE loanId IS NOT NULL AND date BETWEEN :startDate AND :endDate ORDER BY date ASC, id ASC")
    fun getLoanMovementsBetweenDates(startDate: Long, endDate: Long): Flow<List<TransactionEntity>>

    @Query("SELECT SUM(t.amountMinor) FROM transactions t JOIN accounts a ON a.id = t.accountId WHERE t.type = 'INCOME' AND $COUNTED AND t.date >= :startDate AND t.date < :endDate")
    fun getTotalIncomeBetweenDates(startDate: Long, endDate: Long, endOfToday: Long): Flow<Long?>

    @Query("SELECT SUM(t.amountMinor) FROM transactions t JOIN accounts a ON a.id = t.accountId WHERE t.type = 'EXPENSE' AND $COUNTED AND t.date >= :startDate AND t.date < :endDate")
    fun getTotalExpenseBetweenDates(startDate: Long, endDate: Long, endOfToday: Long): Flow<Long?>

    @Query("SELECT * FROM transactions WHERE hasReminder = 1 AND reminderDate > :currentTime ORDER BY reminderDate ASC")
    fun getUpcomingReminders(currentTime: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactionsSync(): List<TransactionEntity>

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Query("SELECT * FROM transactions WHERE isRecurrent = 1 AND loanId IS NULL ORDER BY date DESC")
    fun getRecurrentTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE nextOccurrenceDate <= :currentDate AND isRecurrent = 1")
    suspend fun getTransactionsDueForRecurrence(currentDate: Long): List<TransactionEntity>

    @Query(
        "SELECT currencyCode, COUNT(*) AS uses, MAX(date) AS lastUsed FROM transactions " +
            "GROUP BY currencyCode ORDER BY uses DESC, lastUsed DESC LIMIT :limit"
    )
    fun recentCurrencies(limit: Int): Flow<List<CurrencyUsage>>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun countAll(): Int

    @Query("SELECT * FROM transactions WHERE accountRateSource = 'APPROXIMATE' OR mainRateSource = 'APPROXIMATE'")
    suspend fun getWithApproximateRates(): List<TransactionEntity>

    /** Local dates (as epoch days) of movements whose currency is not [code]. */
    @Query("SELECT DISTINCT date / 86400000 FROM transactions WHERE currencyCode != :code ORDER BY 1")
    suspend fun distinctEpochDaysWhereCurrencyNot(code: String): List<Long>

    /** Days and original currencies of movements whose currency is not [code]. */
    @Query("SELECT DISTINCT date / 86400000 AS day, currencyCode AS code FROM transactions WHERE currencyCode != :code")
    suspend fun distinctDayCurrenciesWhereCurrencyNot(code: String): List<DayCurrency>

    /** Days and account currencies of movements whose account is not in [code]. */
    @Query(
        "SELECT DISTINCT t.date / 86400000 AS day, a.currencyCode AS code FROM transactions t " +
            "JOIN accounts a ON a.id = t.accountId WHERE a.currencyCode != :code"
    )
    suspend fun distinctDayAccountCurrenciesWhereAccountNot(code: String): List<DayCurrency>
}
