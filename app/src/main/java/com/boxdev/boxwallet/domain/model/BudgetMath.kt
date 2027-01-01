package com.boxdev.boxwallet.domain.model

import com.boxdev.boxwallet.data.local.entity.BudgetMonthEntity
import java.time.LocalDate
import java.time.YearMonth

private const val NEAR_PERCENT = 80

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

    /** Rounded down, so 100 always means the limit was reached. */
    val percent: Int? get() = limitMinor?.let { (spentMinor * 100 / it).toInt() }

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

/** What the current month ends at if spending keeps its pace; null for any other month. */
fun projectedSpend(spentMinor: Long, month: YearMonth, today: LocalDate): Long? =
    if (month == YearMonth.from(today)) spentMinor * month.lengthOfMonth() / today.dayOfMonth else null

/** The global budget first, then the closest to (or furthest past) its limit. */
fun List<BudgetProgress>.forList(): List<BudgetProgress> = sortedWith(
    compareByDescending<BudgetProgress> { it.budget.isGlobal }
        .thenByDescending { p -> p.limitMinor?.let { p.spentMinor.toDouble() / it } ?: 0.0 }
        .thenBy { it.budget.name },
)
