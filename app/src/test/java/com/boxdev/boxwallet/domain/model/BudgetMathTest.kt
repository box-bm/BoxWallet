package com.boxdev.boxwallet.domain.model

import com.boxdev.boxwallet.data.local.entity.BudgetMonthEntity
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetMathTest {

    private val january = YearMonth.of(2027, 1)

    private fun budget(id: Long = 1, categories: Set<Long> = setOf(1), isGlobal: Boolean = false, start: YearMonth = january) =
        Budget(
            id = id, name = "Food", icon = "Category", color = AccountColor.DEFAULT, isGlobal = isGlobal,
            notificationsEnabled = true, startMonth = start, categoryIds = categories,
        )

    private fun limit(month: String, minor: Long, spent: Long? = null, committed: Long? = null) =
        BudgetMonthEntity(1, month, minor, spent, committed)

    private fun spending(spent: Long, committed: Long = 0, categoryId: Long? = 1, month: YearMonth = january) =
        MonthlyExpense(month.toString(), categoryId, spent, committed)

    private fun progress(spent: Long, committed: Long = 0) =
        budgetProgress(budget(), listOf(limit("2027-01", 100_000)), listOf(spending(spent, committed)), january)

    @Test
    fun `a tenth spent leaves the rest`() {
        val p = progress(10_000)

        assertEquals(10, p.percent)
        assertEquals(90_000L, p.remainingMinor)
        assertEquals(BudgetState.OK, p.state)
    }

    @Test
    fun `states change exactly at 80 and 100 percent`() {
        assertEquals(79 to BudgetState.OK, progress(79_999).let { it.percent to it.state })
        assertEquals(80 to BudgetState.NEAR, progress(80_000).let { it.percent to it.state })
        assertEquals(99 to BudgetState.NEAR, progress(99_999).let { it.percent to it.state })
        assertEquals(100 to BudgetState.EXCEEDED, progress(100_000).let { it.percent to it.state })
    }

    @Test
    fun `the committed segment never takes the bar past full`() {
        assertEquals(0.3f, progress(10_000, committed = 30_000).committedShare, 0.001f)
        assertEquals(0.1f, progress(90_000, committed = 30_000).committedShare, 0.001f)
        assertEquals(0f, progress(120_000, committed = 30_000).committedShare, 0.001f)
    }

    @Test
    fun `what is committed says when it won't fit in what is left`() {
        assertEquals(2_635L, progress(57_635, committed = 45_000).expectedOverMinor)
        assertNull(progress(55_000, committed = 45_000).expectedOverMinor)
        assertNull(progress(10_000).expectedOverMinor)
        // Already over: that is what has to be said.
        assertNull(progress(112_000, committed = 45_000).expectedOverMinor)
    }

    @Test
    fun `going over the limit leaves a negative remainder`() {
        assertEquals(-12_000L, progress(112_000).remainingMinor)
    }

    @Test
    fun `committed expenses don't count as spent`() {
        val p = progress(10_000, committed = 95_000)

        assertEquals(95_000L, p.committedMinor)
        assertEquals(10_000L, p.spentMinor)
        assertEquals(90_000L, p.remainingMinor)
        assertEquals(BudgetState.OK, p.state)
    }

    @Test
    fun `a category budget sums its categories and the global one sums everything`() {
        val months = listOf(limit("2027-01", 100_000))
        val expenses = listOf(
            spending(1_000, 10, categoryId = 1), spending(2_000, 20, categoryId = 2),
            spending(4_000, 40, categoryId = 3), spending(8_000, 80, categoryId = null),
            spending(16_000, 160, categoryId = 1, month = january.plusMonths(1)),
        )

        val grouped = budgetProgress(budget(categories = setOf(1, 2)), months, expenses, january)
        val global = budgetProgress(budget(categories = emptySet(), isGlobal = true), months, expenses, january)

        assertEquals(3_000L to 30L, grouped.spentMinor to grouped.committedMinor)
        assertEquals(15_000L to 150L, global.spentMinor to global.committedMinor)
    }

    @Test
    fun `a limit lasts until the next one`() {
        val october = YearMonth.of(2026, 10)
        val months = listOf(limit("2026-12", 200_000), limit("2026-10", 100_000))

        val limits = (0L..3L).map { budgetProgress(budget(start = october), months, emptyList(), october.plusMonths(it)).limitMinor }

        assertEquals(listOf<Long?>(100_000, 100_000, 200_000, 200_000), limits)
    }

    @Test
    fun `a frozen month keeps its stored totals`() {
        val p = budgetProgress(budget(), listOf(limit("2027-01", 100_000, spent = 70_000, committed = 5_000)), listOf(spending(1)), january)

        assertEquals(70_000L to 5_000L, p.spentMinor to p.committedMinor)
        assertTrue(p.isFrozen)
        assertFalse(progress(1).isFrozen)
    }

    @Test
    fun `months before the budget started have spending but no limit`() {
        val december = january.minusMonths(1)
        val p = budgetProgress(budget(), listOf(limit("2027-01", 100_000)), listOf(spending(5_000, month = december)), december)

        assertEquals(5_000L, p.spentMinor)
        assertNull(p.limitMinor)
        assertNull(p.remainingMinor)
        assertNull(p.percent)
        assertNull(p.state)
    }

    @Test
    fun `average and projection follow the elapsed days of the current month`() {
        val today = LocalDate.of(2027, 1, 10)

        assertEquals(3_000L, dailyAverage(30_000, january, today))
        assertEquals(93_000L, projectedSpend(30_000, 0, january, today))
        assertEquals(143_000L, projectedSpend(30_000, 50_000, january, today))
    }

    @Test
    fun `a finished month averages over all its days and has no projection`() {
        val today = LocalDate.of(2027, 1, 10)
        val december = january.minusMonths(1)

        assertEquals(1_000L, dailyAverage(31_000, december, today))
        assertNull(projectedSpend(31_000, 500, december, today))
    }

    @Test
    fun `a future month has neither average nor projection`() {
        val today = LocalDate.of(2027, 1, 10)

        assertNull(dailyAverage(0, january.plusMonths(1), today))
        assertNull(projectedSpend(0, 500, january.plusMonths(1), today))
    }

    @Test
    fun `home shows the budgets furthest along, global or not`() {
        fun item(id: Long, spent: Long, isGlobal: Boolean = false) =
            BudgetProgress(budget(id = id, isGlobal = isGlobal), january, 100_000, spent, 0, isFrozen = false)
        val items = listOf(item(1, 10_000, isGlobal = true), item(2, 90_000), item(3, 120_000), item(4, 50_000))

        assertEquals(listOf(3L, 2L, 4L), items.closestToLimit(3).map { it.budget.id })
        assertEquals(listOf(1L), items.take(1).closestToLimit(3).map { it.budget.id })
    }

    @Test
    fun `the list puts the global budget first and then the most used`() {
        fun item(id: Long, spent: Long, isGlobal: Boolean = false) =
            BudgetProgress(budget(id = id, isGlobal = isGlobal), january, 100_000, spent, 0, isFrozen = false)

        val ordered = listOf(item(1, 10_000), item(2, 90_000), item(3, 5_000, isGlobal = true), item(4, 50_000)).forList()

        assertEquals(listOf(3L, 2L, 4L, 1L), ordered.map { it.budget.id })
    }
}
