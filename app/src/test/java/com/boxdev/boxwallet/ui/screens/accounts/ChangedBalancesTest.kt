package com.boxdev.boxwallet.ui.screens.accounts

import com.boxdev.boxwallet.domain.model.Account
import com.boxdev.boxwallet.domain.model.AccountType
import com.boxdev.boxwallet.domain.model.AccountWithBalance
import com.boxdev.boxwallet.domain.money.Money
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Currency

class ChangedBalancesTest {

    private val gtq = Currency.getInstance("GTQ")
    private val usd = Currency.getInstance("USD")

    private fun balance(id: Long, money: Money) = AccountWithBalance(
        Account(id = id, name = "Visa", type = AccountType.CREDIT_CARD, currency = money.currency, createdAt = 0), money,
    )

    private val card = listOf(balance(1, Money(-6_921_60, gtq)), balance(2, Money(-15_99, usd)))

    @Test
    fun `only the currency that changed is adjusted`() {
        assertEquals(mapOf(2L to Money(-20_00, usd)), changedBalances(card, listOf(Money(-6_921_60, gtq), Money(-20_00, usd))))
    }

    @Test
    fun `nothing is adjusted when every field stays as it was`() {
        assertEquals(emptyMap<Long, Money>(), changedBalances(card, card.map { it.balance }))
    }
}
