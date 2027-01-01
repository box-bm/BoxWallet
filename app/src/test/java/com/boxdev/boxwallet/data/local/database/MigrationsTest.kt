package com.boxdev.boxwallet.data.local.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationsTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), BoxWalletDatabase::class.java)

    @Test
    fun `migrating from 1 keeps accounts, categories and movements`() {
        helper.createDatabase(TEST_DB, 1).apply {
            execSQL(
                "INSERT INTO accounts (id, name, type, currencyCode, isArchived, sortOrder, createdAt) " +
                    "VALUES (1, 'Main', 'CHECKING', 'GTQ', 0, 0, 0)"
            )
            execSQL("INSERT INTO categories (id, name, description, icon, color) VALUES (2, 'Super', '', 'Category', 'TEAL')")
            execSQL(
                "INSERT INTO transactions (id, accountId, type, date, description, categoryId, originalAmountMinor, " +
                    "currencyCode, accountAmountMinor, accountRate, accountRateSource, amountMinor, mainRate, " +
                    "mainRateSource, isCleared, hasReminder, isRecurrent) " +
                    "VALUES (3, 1, 'EXPENSE', 0, 'Lunch', 2, 1000, 'USD', 7712, '7.712', 'MANUAL', 7712, '1', 'AUTO', 1, 0, 0)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 2, true, MIGRATION_1_2)

        db.query("SELECT name, currencyCode FROM accounts WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(listOf("Main", "GTQ"), listOf(c.getString(0), c.getString(1)))
        }
        db.query("SELECT name, color FROM categories WHERE id = 2").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(listOf("Super", "TEAL"), listOf(c.getString(0), c.getString(1)))
        }
        db.query("SELECT description, categoryId, amountMinor, accountRate, isCleared FROM transactions WHERE id = 3").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(listOf("Lunch", "2", "7712", "7.712", "1"), (0..4).map { c.getString(it) })
        }
        db.query("SELECT COUNT(*) FROM budgets").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
    }

    private companion object {
        const val TEST_DB = "migrations-test"
    }
}
