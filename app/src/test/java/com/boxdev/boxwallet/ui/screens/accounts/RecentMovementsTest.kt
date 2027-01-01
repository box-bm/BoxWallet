package com.boxdev.boxwallet.ui.screens.accounts

import com.boxdev.boxwallet.data.local.entity.TransactionType
import com.boxdev.boxwallet.domain.model.Transaction
import com.boxdev.boxwallet.domain.money.Money
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.util.Currency

class RecentMovementsTest {

    private val now = LocalDateTime.of(2026, 12, 30, 9, 41)

    private fun movement(id: Long, days: Long) = Transaction.singleCurrency(
        1, TransactionType.EXPENSE, now.plusDays(days), Money(5_00, Currency.getInstance("GTQ")),
    ).copy(id = id)

    @Test
    fun `the three latest that already happened show, never what is scheduled`() {
        val movements = listOf(movement(1, 2), movement(2, 0), movement(3, -1), movement(4, -2), movement(5, -3))
        assertEquals(listOf(2L, 3L, 4L), recentMovements(movements, now.toLocalDate()).map { it.id })
    }

    @Test
    fun `an account with only scheduled movements shows those`() {
        assertEquals(listOf(1L), recentMovements(listOf(movement(1, 2)), now.toLocalDate()).map { it.id })
    }
}
