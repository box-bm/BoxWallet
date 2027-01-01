package com.boxdev.boxwallet.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.boxdev.boxwallet.data.local.dao.AccountDao
import com.boxdev.boxwallet.data.local.dao.AppMetaDao
import com.boxdev.boxwallet.data.local.dao.BudgetDao
import com.boxdev.boxwallet.data.local.dao.CategoryDao
import com.boxdev.boxwallet.data.local.dao.ExchangeRateDao
import com.boxdev.boxwallet.data.local.dao.InstallmentPlanDao
import com.boxdev.boxwallet.data.local.dao.LoanDao
import com.boxdev.boxwallet.data.local.dao.TransactionDao
import com.boxdev.boxwallet.data.local.entity.AccountEntity
import com.boxdev.boxwallet.data.local.entity.AppMetaEntity
import com.boxdev.boxwallet.data.local.entity.BudgetAlertEntity
import com.boxdev.boxwallet.data.local.entity.BudgetCategoryEntity
import com.boxdev.boxwallet.data.local.entity.BudgetEntity
import com.boxdev.boxwallet.data.local.entity.BudgetMonthEntity
import com.boxdev.boxwallet.data.local.entity.CategoryEntity
import com.boxdev.boxwallet.data.local.entity.ExchangeRateEntity
import com.boxdev.boxwallet.data.local.entity.InstallmentPlanEntity
import com.boxdev.boxwallet.data.local.entity.LoanEntity
import com.boxdev.boxwallet.data.local.entity.TransactionEntity

/** Every version bump needs a migration in Migrations.kt: user data is never dropped on an update. */
@Database(
    entities = [
        AccountEntity::class,
        TransactionEntity::class,
        CategoryEntity::class,
        LoanEntity::class,
        ExchangeRateEntity::class,
        AppMetaEntity::class,
        InstallmentPlanEntity::class,
        BudgetEntity::class,
        BudgetCategoryEntity::class,
        BudgetMonthEntity::class,
        BudgetAlertEntity::class,
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class BoxWalletDatabase : RoomDatabase() {

    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun loanDao(): LoanDao
    abstract fun exchangeRateDao(): ExchangeRateDao
    abstract fun appMetaDao(): AppMetaDao
    abstract fun installmentPlanDao(): InstallmentPlanDao
    abstract fun budgetDao(): BudgetDao

    companion object {
        const val DATABASE_NAME = "boxwallet.db"

        /** Pre multi-currency database (Double amounts); deleted on first start. */
        const val LEGACY_DATABASE_NAME = "boxwallet_database"
    }
}
