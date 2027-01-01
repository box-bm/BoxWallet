package com.boxdev.boxwallet.ui.screens.transactions

import com.boxdev.boxwallet.R
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class UpcomingSectionsTest {

    private val today = LocalDate.of(2026, 12, 30)
    private val tomorrow = today.plusDays(1)
    private val yesterday = today.minusDays(1)

    @Test
    fun `newest first puts upcoming above today`() {
        val days = listOf(today.plusDays(5), tomorrow, today, yesterday)

        assertEquals(
            mapOf(days[0] to R.string.transactions_upcoming, today to R.string.transactions_until_today),
            upcomingSections(days, today),
        )
    }

    @Test
    fun `oldest first puts upcoming last`() {
        assertEquals(
            mapOf(tomorrow to R.string.transactions_upcoming, yesterday to R.string.transactions_until_today),
            upcomingSections(listOf(yesterday, today, tomorrow), today),
        )
    }

    @Test
    fun `no headings without upcoming days or when sorted by amount`() {
        assertEquals(emptyMap<LocalDate?, Int>(), upcomingSections(listOf(today, yesterday), today))
        assertEquals(emptyMap<LocalDate?, Int>(), upcomingSections(listOf(null), today))
    }
}
