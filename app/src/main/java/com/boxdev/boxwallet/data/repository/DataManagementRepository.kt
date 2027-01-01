package com.boxdev.boxwallet.data.repository

import androidx.room.withTransaction
import com.boxdev.boxwallet.data.local.dao.CategoryDao
import com.boxdev.boxwallet.data.local.dao.LoanDao
import com.boxdev.boxwallet.data.local.dao.TransactionDao
import com.boxdev.boxwallet.data.local.database.BoxWalletDatabase
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataManagementRepository @Inject constructor(
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val loanDao: LoanDao,
    private val database: BoxWalletDatabase,
    private val budgets: BudgetRepository,
) {

    /** One transaction, so observers see a single change instead of several. */
    suspend fun clearAll() = database.withTransaction {
        transactionDao.deleteAll()
        loanDao.deleteAll()
        database.budgetDao().deleteAll()
        categoryDao.deleteAll()
    }

    /** Budgets stay, and their past months go back to zero with the movements. */
    suspend fun clearTransactions() = database.withTransaction {
        transactionDao.deleteAll()
        database.budgetDao().clearFrozenTotals()
    }

    /** Category budgets are archived with their history. */
    suspend fun clearCategories() = budgets.deleteCategories(null)
}
