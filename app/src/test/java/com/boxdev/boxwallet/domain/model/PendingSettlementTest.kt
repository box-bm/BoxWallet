package com.boxdev.boxwallet.domain.model

import com.boxdev.boxwallet.data.local.entity.TransactionType
import com.boxdev.boxwallet.domain.money.Money
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.Currency

class PendingSettlementTest {

    private val now = LocalDateTime.of(2027, 1, 1, 12, 0)
    private fun movement(type: TransactionType = TransactionType.EXPENSE, date: LocalDateTime = now.minusDays(1), cleared: Boolean = false) =
        Transaction.singleCurrency(1, type, date, Money(45_00, Currency.getInstance("GTQ"))).copy(isCleared = cleared)

    @Test
    fun `what came due and was never marked is pending`() {
        assertTrue(movement().isPendingSettlement(onCard = false, now = now))
        assertTrue(movement(TransactionType.INCOME).isPendingSettlement(onCard = false, now = now))
    }

    @Test
    fun `what the balance already counts or has yet to come is not`() {
        assertFalse(movement(cleared = true).isPendingSettlement(onCard = false, now = now))
        assertFalse(movement(date = now.plusHours(1)).isPendingSettlement(onCard = false, now = now))
        assertFalse(movement().isPendingSettlement(onCard = true, now = now))
        assertFalse(movement(TransactionType.TRANSFER_OUT).isPendingSettlement(onCard = false, now = now))
        assertFalse(movement().copy(installmentPlanId = 4).isPendingSettlement(onCard = false, now = now))
    }
}
