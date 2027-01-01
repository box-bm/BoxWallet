package com.boxdev.boxwallet.domain.model

import com.boxdev.boxwallet.data.local.entity.BudgetMonthEntity
import java.time.LocalDate
import java.time.YearMonth

/** The share of the limit from which a budget is near it. */
const val NEAR_PERCENT = 80

/** The share at which the limit is reached. */
const val LIMIT_PERCENT = 100

/**
 * The expenses of one [month] (`yyyy-MM`) and category (null: none), in minor units of the main currency.
 * [spentMinor] is what the balances already count; [committedMinor] is the rest (scheduled, or still to be charged).
 */
data class MonthlyExpense(val month: String, val categoryId: Long?, val spentMinor: Long, val committedMinor: Long)

/** How a budget does in [month]. Without a [limitMinor] (before it started) only the amounts are known. */
data class BudgetProgress(
    val budget: Budget,
    val month: YearMonth,
    val limitMinor: Long?,
    val spentMinor: Long,
    val committedMinor: Long,
    /** The amounts were stored before the budget's categories changed; they no longer follow the movements. */
    val isFrozen: Boolean,
) {
    /** Negative once the limit is passed. */
    val remainingMinor: Long? get() = limitMinor?.let { it - spentMinor }

    /** How far what is committed will take it past the limit; null while it fits, or once the limit is already passed. */
    val expectedOverMinor: Long?
        get() = remainingMinor?.takeIf { it >= 0 && committedMinor > it }?.let { committedMinor - it }

    /** Rounded down, so 100 always means the limit was reached. */
    val percent: Int? get() = limitMinor?.let { (spentMinor * 100 / it).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() }

    /** Spent over the limit, 1 at the limit and more past it; 0 without one. */
    val usedShare: Float get() = limitMinor?.let { (spentMinor.toDouble() / it).toFloat() } ?: 0f

    /** Committed over the limit, cut to what is left of it, so that spent and committed never pass a full bar. */
    val committedShare: Float
        get() = limitMinor?.let { (committedMinor.toDouble() / it).toFloat().coerceIn(0f, (1f - usedShare).coerceAtLeast(0f)) } ?: 0f

    val state: BudgetState?
        get() = limitMinor?.let {
            when {
                spentMinor >= it -> BudgetState.EXCEEDED
                spentMinor * 100 >= it * NEAR_PERCENT -> BudgetState.NEAR
                else -> BudgetState.OK
            }
        }
}

/** The row of one budget whose limit applies in [month]: its own, or else the last one before it. */
fun List<BudgetMonthEntity>.inForce(month: YearMonth): BudgetMonthEntity? {
    // "yyyy-MM" sorts as text in date order.
    val key = month.toString()
    return filter { it.month <= key }.maxByOrNull { it.month }
}

/** [months] are this budget's rows, in any order; [expenses] may cover other months and categories. */
fun budgetProgress(
    budget: Budget,
    months: List<BudgetMonthEntity>,
    expenses: List<MonthlyExpense>,
    month: YearMonth,
): BudgetProgress {
    val key = month.toString()
    val limit = if (month < budget.startMonth) null else months.inForce(month)?.limitMinor
    val frozen = months.firstOrNull { it.month == key && it.spentMinor != null }
    val counted = expenses.filter { it.month == key && (budget.isGlobal || it.categoryId in budget.categoryIds) }
    return BudgetProgress(
        budget = budget,
        month = month,
        limitMinor = limit,
        spentMinor = frozen?.spentMinor ?: counted.sumOf { it.spentMinor },
        committedMinor = if (frozen != null) frozen.committedMinor ?: 0 else counted.sumOf { it.committedMinor },
        isFrozen = frozen != null,
    )
}

/** Spent per day so far, or over the whole month once it ended; null for a month that hasn't started. */
fun dailyAverage(spentMinor: Long, month: YearMonth, today: LocalDate): Long? {
    val current = YearMonth.from(today)
    return when {
        month > current -> null
        month == current -> spentMinor / today.dayOfMonth
        else -> spentMinor / month.lengthOfMonth()
    }
}

/**
 * What the current month ends at if spending keeps its pace and what is committed is paid too; null for any
 * other month.
 */
fun projectedSpend(spentMinor: Long, committedMinor: Long, month: YearMonth, today: LocalDate): Long? =
    if (month == YearMonth.from(today)) spentMinor * month.lengthOfMonth() / today.dayOfMonth + committedMinor else null

/** The [count] budgets that used most of their limit, global or not, most used first. */
fun List<BudgetProgress>.closestToLimit(count: Int): List<BudgetProgress> =
    sortedWith(compareByDescending<BudgetProgress> { it.usedShare }.thenBy { it.budget.name }).take(count)

/** The global budget first, then the closest to (or furthest past) its limit. */
fun List<BudgetProgress>.forList(): List<BudgetProgress> = sortedWith(
    compareByDescending<BudgetProgress> { it.budget.isGlobal }
        .thenByDescending { it.usedShare }
        .thenBy { it.budget.name },
)

/** A budget that reached [threshold] percent of its limit for the first time this month. */
data class BudgetAlert(val progress: BudgetProgress, val threshold: Int)

/** A budget's expenses in one month, newest first: those already spent and those still to be paid or charged. */
data class BudgetMovements(val counted: List<Transaction> = emptyList(), val committed: List<Transaction> = emptyList())
