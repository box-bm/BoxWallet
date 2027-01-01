package com.boxdev.boxwallet.di

import android.content.Context
import androidx.room.Room
import com.boxdev.boxwallet.data.local.dao.AccountDao
import com.boxdev.boxwallet.data.local.dao.AppMetaDao
import com.boxdev.boxwallet.data.local.dao.BudgetDao
import com.boxdev.boxwallet.data.local.dao.CategoryDao
import com.boxdev.boxwallet.data.local.dao.ExchangeRateDao
import com.boxdev.boxwallet.data.local.dao.InstallmentPlanDao
import com.boxdev.boxwallet.data.local.dao.LoanDao
import com.boxdev.boxwallet.data.local.dao.TransactionDao
import com.boxdev.boxwallet.data.local.database.BoxWalletDatabase
import com.boxdev.boxwallet.data.local.database.MIGRATION_1_2
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BoxWalletDatabase {
        // The old schema stored Double amounts; testers restore from a Drive backup instead.
        context.deleteDatabase(BoxWalletDatabase.LEGACY_DATABASE_NAME)
        return Room.databaseBuilder(context, BoxWalletDatabase::class.java, BoxWalletDatabase.DATABASE_NAME)
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
            .build()
    }

    @Provides
    fun provideAccountDao(db: BoxWalletDatabase): AccountDao = db.accountDao()

    @Provides
    fun provideTransactionDao(db: BoxWalletDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideCategoryDao(db: BoxWalletDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideLoanDao(db: BoxWalletDatabase): LoanDao = db.loanDao()

    @Provides
    fun provideExchangeRateDao(db: BoxWalletDatabase): ExchangeRateDao = db.exchangeRateDao()

    @Provides
    fun provideAppMetaDao(db: BoxWalletDatabase): AppMetaDao = db.appMetaDao()

    @Provides
    fun provideInstallmentPlanDao(db: BoxWalletDatabase): InstallmentPlanDao = db.installmentPlanDao()

    @Provides
    fun provideBudgetDao(db: BoxWalletDatabase): BudgetDao = db.budgetDao()
}
