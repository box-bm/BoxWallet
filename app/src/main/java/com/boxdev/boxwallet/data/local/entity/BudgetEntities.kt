package com.boxdev.boxwallet.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A spending limit per period, for some categories or (when [isGlobal]) for every expense. */
@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val icon: String,
    /** An [com.boxdev.boxwallet.domain.model.AccountColor] key. */
    val color: String,
    val isGlobal: Boolean,
    /** A [com.boxdev.boxwallet.domain.model.BudgetPeriod] name. */
    val periodType: String,
    val notificationsEnabled: Boolean,
    val isArchived: Boolean,
    /** The month it was created in, as `yyyy-MM`; earlier months have no limit. */
    val startMonth: String,
)

/** A category is in at most one active budget; BudgetRepository enforces it, since archived ones keep theirs. */
@Entity(
    tableName = "budget_categories",
    primaryKeys = ["budgetId", "categoryId"],
    foreignKeys = [
        ForeignKey(
            entity = BudgetEntity::class,
            parentColumns = ["id"],
            childColumns = ["budgetId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("categoryId")],
)
data class BudgetCategoryEntity(val budgetId: Long, val categoryId: Long)

/**
 * The limit from [month] (`yyyy-MM`) on, until a later row replaces it. [spentMinor] and [committedMinor]
 * are null while the month is computed from its movements; they are set (frozen) when the budget's
 * categories change after the month ended. Amounts are in minor units of the main currency.
 *
 * [typedLimitMinor] and [typedCurrencyCode] are the limit as the user wrote it, set only while the main
 * currency is another one: every conversion starts from them, so going back gives the same limit.
 */
@Entity(
    tableName = "budget_months",
    primaryKeys = ["budgetId", "month"],
    foreignKeys = [
        ForeignKey(
            entity = BudgetEntity::class,
            parentColumns = ["id"],
            childColumns = ["budgetId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class BudgetMonthEntity(
    val budgetId: Long,
    val month: String,
    val limitMinor: Long,
    val spentMinor: Long? = null,
    val committedMinor: Long? = null,
    val typedLimitMinor: Long? = null,
    val typedCurrencyCode: String? = null,
)

/** The [threshold] (80 or 100) was already announced for that month; never announced twice. */
@Entity(
    tableName = "budget_alerts",
    primaryKeys = ["budgetId", "month", "threshold"],
    foreignKeys = [
        ForeignKey(
            entity = BudgetEntity::class,
            parentColumns = ["id"],
            childColumns = ["budgetId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class BudgetAlertEntity(val budgetId: Long, val month: String, val threshold: Int)
