package com.boxdev.boxwallet.data.local.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Adds the budget tables; nothing existing changes. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`icon` TEXT NOT NULL, `color` TEXT NOT NULL, `isGlobal` INTEGER NOT NULL, `periodType` TEXT NOT NULL, " +
                "`notificationsEnabled` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `startMonth` TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `budget_categories` (`budgetId` INTEGER NOT NULL, `categoryId` INTEGER NOT NULL, " +
                "PRIMARY KEY(`budgetId`, `categoryId`), " +
                "FOREIGN KEY(`budgetId`) REFERENCES `budgets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_budget_categories_categoryId` ON `budget_categories` (`categoryId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `budget_months` (`budgetId` INTEGER NOT NULL, `month` TEXT NOT NULL, " +
                "`limitMinor` INTEGER NOT NULL, `spentMinor` INTEGER, `committedMinor` INTEGER, " +
                "`typedLimitMinor` INTEGER, `typedCurrencyCode` TEXT, " +
                "PRIMARY KEY(`budgetId`, `month`), " +
                "FOREIGN KEY(`budgetId`) REFERENCES `budgets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `budget_alerts` (`budgetId` INTEGER NOT NULL, `month` TEXT NOT NULL, " +
                "`threshold` INTEGER NOT NULL, PRIMARY KEY(`budgetId`, `month`, `threshold`), " +
                "FOREIGN KEY(`budgetId`) REFERENCES `budgets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
    }
}
