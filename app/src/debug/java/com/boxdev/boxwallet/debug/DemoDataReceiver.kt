package com.boxdev.boxwallet.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.boxdev.boxwallet.data.local.dao.BudgetDao
import com.boxdev.boxwallet.data.local.dao.LoanDao
import com.boxdev.boxwallet.data.local.dao.TransactionDao
import com.boxdev.boxwallet.data.local.entity.BudgetCategoryEntity
import com.boxdev.boxwallet.data.local.entity.BudgetEntity
import com.boxdev.boxwallet.data.local.entity.BudgetMonthEntity
import com.boxdev.boxwallet.data.local.entity.TransactionType
import com.boxdev.boxwallet.data.repository.AccountRepository
import com.boxdev.boxwallet.data.repository.CategoryRepository
import com.boxdev.boxwallet.data.repository.InstallmentPlanRepository
import com.boxdev.boxwallet.data.repository.LoanRepository
import com.boxdev.boxwallet.data.repository.NewInstallmentPlan
import com.boxdev.boxwallet.data.repository.SecondCurrencyInput
import com.boxdev.boxwallet.data.repository.TransactionRepository
import com.boxdev.boxwallet.data.repository.TransferRepository
import com.boxdev.boxwallet.domain.model.Account
import com.boxdev.boxwallet.domain.model.AccountColor
import com.boxdev.boxwallet.domain.model.AccountType
import com.boxdev.boxwallet.domain.model.BudgetPeriod
import com.boxdev.boxwallet.domain.model.Category
import com.boxdev.boxwallet.domain.model.Loan
import com.boxdev.boxwallet.domain.model.LoanPlan
import com.boxdev.boxwallet.domain.model.LoanType
import com.boxdev.boxwallet.domain.model.RecurrenceFrequency
import com.boxdev.boxwallet.domain.model.Transaction
import com.boxdev.boxwallet.domain.model.TransferDraft
import com.boxdev.boxwallet.domain.money.withAmounts
import com.boxdev.boxwallet.domain.money.AmountInput
import com.boxdev.boxwallet.domain.money.AmountResult
import com.boxdev.boxwallet.domain.money.ExchangeRate
import com.boxdev.boxwallet.domain.money.MissingRateException
import com.boxdev.boxwallet.domain.money.Money
import com.boxdev.boxwallet.domain.money.TransactionAmounts
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.Currency
import javax.inject.Inject

/** How many months before the current one have movements. */
private const val PAST_MONTHS = 5L

/**
 * DEBUG BUILDS ONLY. Fills an EMPTY database with synthetic sample data (in Spanish, no brands) for
 * design review and store screenshots: accounts, a card with a second currency and installment plans,
 * loans, transfers, budgets in every state and six months of movements ending today. Never overwrites
 * existing data.
 *
 * Finish the onboarding with Guatemala (GTQ) first, with a network so the rates of each day download.
 * Seed it late in the month: the current month's budgets and reports only count what already happened.
 *
 *   adb shell am broadcast -a com.boxdev.boxwallet.debug.SEED_DEMO -n com.boxdev.boxwallet/.debug.DemoDataReceiver
 */
@AndroidEntryPoint
class DemoDataReceiver : BroadcastReceiver() {
    @Inject lateinit var transactionDao: TransactionDao
    @Inject lateinit var loanDao: LoanDao
    @Inject lateinit var budgetDao: BudgetDao
    @Inject lateinit var accounts: AccountRepository
    @Inject lateinit var categories: CategoryRepository
    @Inject lateinit var transactions: TransactionRepository
    @Inject lateinit var transfers: TransferRepository
    @Inject lateinit var loans: LoanRepository
    @Inject lateinit var plans: InstallmentPlanRepository
    @Inject lateinit var amounts: TransactionAmounts

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (transactionDao.getAllTransactionsSync().isNotEmpty() || loanDao.getAllLoansSync().isNotEmpty()) {
                    Log.w(TAG, "Database not empty; demo data not inserted.")
                    return@launch
                }
                seed(LocalDate.now())
                Log.i(TAG, "Demo data inserted.")
            } catch (e: Exception) {
                Log.e(TAG, "Demo data failed; clear the app's data and try again.", e)
            } finally {
                pending.finish()
            }
        }
    }

    private val usd = Currency.getInstance("USD")

    private fun money(major: Double, currency: Currency) = Money.of(BigDecimal.valueOf(major), currency)

    private suspend fun add(
        account: Account,
        type: TransactionType,
        date: LocalDateTime,
        amount: Money,
        description: String,
        categoryId: Long? = null,
        cleared: Boolean = true,
        monthly: Boolean = false,
    ) {
        val main = accounts.defaultAccount().currency
        val ready = amounts.compute(AmountInput(amount, date.toLocalDate(), account.currency, main)) as? AmountResult.Ready
            ?: throw MissingRateException(amount.currency, main)
        transactions.insertTransaction(
            Transaction(
                accountId = account.id, type = type, date = date, description = description, categoryId = categoryId,
                original = amount, accountAmount = amount, accountRate = ExchangeRate.IDENTITY,
                amount = amount, mainRate = ExchangeRate.IDENTITY,
                isCleared = cleared, isRecurrent = monthly,
                recurrenceFrequency = if (monthly) RecurrenceFrequency.MONTHLY else null,
                recurrenceInterval = if (monthly) 1 else null,
            ).withAmounts(ready),
        )
    }

    private suspend fun seed(today: LocalDate) {
        val month = YearMonth.from(today)
        val firstMonth = month.minusMonths(PAST_MONTHS)
        val opening = firstMonth.atDay(1).atTime(8, 0)

        // Accounts
        val default = accounts.defaultAccount()
        val main = default.currency
        fun q(major: Double) = money(major, main)
        val checking = default.copy(
            name = "Cuenta monetaria", type = AccountType.CHECKING, icon = "AccountBalance", color = AccountColor.BLUE,
        ).also { accounts.update(it) }
        suspend fun account(
            order: Int, name: String, type: AccountType, currency: Currency, icon: String, color: AccountColor, openingBalance: Double,
        ): Account {
            val new = Account(
                name = name, type = type, currency = currency, sortOrder = order,
                createdAt = System.currentTimeMillis(), icon = icon, color = color,
            )
            return new.copy(id = accounts.create(new, null)).also {
                add(it, TransactionType.ADJUSTMENT_IN, opening, money(openingBalance, currency), "")
            }
        }
        add(checking, TransactionType.ADJUSTMENT_IN, opening, q(6250.0), "")
        val savings = account(1, "Ahorro", AccountType.SAVINGS, main, "Savings", AccountColor.GREEN, 12800.0)
        val cash = account(2, "Efectivo", AccountType.CASH, main, "Payments", AccountColor.AMBER, 850.0)
        val dollars = account(3, "Cuenta en dólares", AccountType.SAVINGS, usd, "AttachMoney", AccountColor.TEAL, 640.0)
        val newCard = Account(
            name = "Tarjeta de crédito", type = AccountType.CREDIT_CARD, currency = main, sortOrder = 4,
            createdAt = System.currentTimeMillis(), icon = "CreditCard", color = AccountColor.PURPLE,
            creditLimitMinor = q(25000.0).minor, statementClosingDay = CLOSING_DAY, paymentDueDay = DUE_DAY, dueReminderDaysBefore = 3,
        )
        val card = newCard.copy(id = accounts.create(newCard, null, SecondCurrencyInput(usd, null)))
        val cardUsd = accounts.secondCurrencyOf(card.id).first()!!

        // Categories
        suspend fun category(name: String, icon: String, color: AccountColor) =
            categories.insertCategory(Category(name = name, icon = icon, color = color))
        val groceries = category("Supermercado", "LocalGroceryStore", AccountColor.GREEN)
        val restaurants = category("Restaurantes", "Restaurant", AccountColor.ORANGE)
        val transport = category("Transporte", "DirectionsCar", AccountColor.BLUE)
        val salary = category("Salario", "Work", AccountColor.TEAL)
        val home = category("Hogar", "Home", AccountColor.INDIGO)
        val utilities = category("Servicios", "Bolt", AccountColor.AMBER)
        val health = category("Salud", "LocalHospital", AccountColor.RED)
        val coffee = category("Café", "LocalCafe", AccountColor.PURPLE)
        val phone = category("Internet y teléfono", "Wifi", AccountColor.CYAN)
        val freelance = category("Trabajos extra", "Computer", AccountColor.LIME)
        val leisure = category("Entretenimiento", "Movie", AccountColor.PINK)
        val education = category("Educación", "School", AccountColor.BLUE)
        val pets = category("Mascotas", "Pets", AccountColor.ORANGE)
        val clothes = category("Ropa", "Checkroom", AccountColor.PURPLE)
        val tech = category("Tecnología", "Devices", AccountColor.CYAN)
        val gifts = category("Regalos", "CardGiftcard", AccountColor.RED)

        // Card spending by day, to pay each statement with what it really charged.
        val charged = mutableListOf<Triple<Account, LocalDate, Long>>()
        suspend fun spend(account: Account, date: LocalDateTime, major: Double, description: String, category: Long, monthly: Boolean = false) {
            val day = date.toLocalDate()
            val amount = money(major, account.currency)
            add(account, TransactionType.EXPENSE, date, amount, description, category, cleared = !day.isAfter(today), monthly = monthly)
            if (account.type == AccountType.CREDIT_CARD) charged += Triple(account, day, amount.minor)
        }

        // Installment plans
        suspend fun plan(description: String, category: Long, total: Double, installments: Int, date: LocalDateTime) {
            plans.create(NewInstallmentPlan(card.id, description, category, q(total), installments, date))
            val first = date.toLocalDate().let { if (it.dayOfMonth <= CLOSING_DAY) YearMonth.from(it) else YearMonth.from(it).plusMonths(1) }
            repeat(installments) { charged += Triple(card, first.plusMonths(it.toLong()).atDay(CLOSING_DAY), q(total / installments).minor) }
        }
        plan("Refrigeradora", home, 6000.0, 10, month.minusMonths(4).atDay(6).atTime(16, 20))
        plan("Laptop para trabajo", tech, 7800.0, 12, month.minusMonths(2).atDay(9).atTime(11, 5))

        // Movements, oldest month first
        for (back in PAST_MONTHS downTo 0) {
            val m = month.minusMonths(back)
            val current = back == 0L
            fun at(day: Int, hour: Int, minute: Int = 0) = m.atDay(day.coerceAtMost(m.lengthOfMonth())).atTime(hour, minute)
            /** [values] by month, oldest first. */
            fun by(vararg values: Double) = values[(PAST_MONTHS - back).toInt()]

            add(checking, TransactionType.INCOME, at(1, 8), q(9800.0), "Salario", salary, monthly = current)
            spend(checking, at(2, 9), 3200.0, "Alquiler del apartamento", home, monthly = current)
            transfers.create(TransferDraft(checking.id, cash.id, q(700.0), at(2, 17, 30), "Retiro de cajero"))
            transfers.create(TransferDraft(checking.id, savings.id, q(by(1000.0, 1000.0, 1500.0, 1500.0, 1500.0, 4000.0)), at(3, 10), "Ahorro del mes"))
            spend(checking, at(4, 10), 289.0, "Internet residencial", phone)
            spend(checking, at(6, 10), 145.0, "Plan de celular", phone)
            spend(checking, at(7, 11), by(298.5, 342.1, 354.4, 333.4, 312.4, 361.75), "Energía eléctrica", utilities)
            spend(checking, at(8, 11), 96.0, "Agua potable", utilities)
            spend(cardUsd, at(10, 7), 15.99, "Suscripción de música", leisure, monthly = current)
            spend(card, at(5, 18), by(742.3, 768.9, 725.6, 785.6, 845.6, 865.4), "Supermercado del mes", groceries)
            spend(card, at(12, 18), by(395.0, 421.5, 482.0, 447.0, 412.0, 438.25), "Supermercado", groceries)
            spend(card, at(19, 18), by(310.0, 288.4, 301.75, 342.0, 297.5, 468.9), "Supermercado", groceries)
            spend(cash, at(26, 9), by(64.0, 72.0, 58.0, 81.0, 58.0, 94.0), "Mercado local", groceries)
            spend(card, at(13, 17), by(330.0, 345.0, 350.0, 350.0, 360.0, 350.0), "Gasolina", transport)
            spend(cash, at(16, 8), 45.0, "Parqueo", transport)
            spend(cash, at(9, 8), 28.0, "Café y pan dulce", coffee)
            spend(cash, at(21, 8), 32.0, "Café de la mañana", coffee)
            spend(card, at(17, 13), by(165.0, 210.0, 186.5, 224.0, 186.5, 192.0), "Almuerzo con el equipo", restaurants)
            spend(card, at(22, 16), by(239.0, 239.0, 245.0, 245.0, 239.0, 245.0), "Alimento para mascota", pets)
        }

        // What makes each month its own
        fun on(back: Long, day: Int, hour: Int) = month.minusMonths(back).let { it.atDay(day.coerceAtMost(it.lengthOfMonth())).atTime(hour, 15) }
        spend(card, on(5, 24, 19), 410.0, "Fin de semana en la playa", leisure)
        add(checking, TransactionType.INCOME, on(5, 14, 12), q(9800.0), "Bono 14", salary)
        spend(checking, on(5, 20, 10), 2400.0, "Reparación del carro", transport)
        add(dollars, TransactionType.INCOME, on(4, 18, 15), money(320.0, usd), "Diseño de logotipo", freelance)
        spend(checking, on(4, 11, 9), 1150.0, "Curso de inglés", education)
        spend(card, on(3, 20, 20), 275.0, "Cena de cumpleaños", restaurants)
        spend(cardUsd, on(3, 23, 21), 64.99, "Audífonos inalámbricos", tech)
        add(dollars, TransactionType.INCOME, on(2, 14, 15), money(280.0, usd), "Fotografía de evento", freelance)
        spend(card, on(2, 20, 17), 560.0, "Zapatos deportivos", clothes)
        spend(card, on(2, 27, 10), 420.0, "Veterinaria", pets)
        add(dollars, TransactionType.INCOME, on(1, 14, 15), money(450.0, usd), "Proyecto de diseño web", freelance)
        spend(checking, on(1, 9, 9), 350.0, "Consulta médica", health)
        spend(card, on(1, 21, 18), 120.0, "Cine en familia", leisure)
        add(checking, TransactionType.INCOME, on(0, 11, 12), q(9800.0), "Aguinaldo", salary)
        add(dollars, TransactionType.INCOME, on(0, 18, 15), money(380.0, usd), "Sesión de fotos navideña", freelance)
        spend(card, on(0, 14, 17), 187.25, "Farmacia", health)
        spend(card, on(0, 15, 19), 640.0, "Regalos de Navidad", gifts)
        spend(card, on(0, 20, 16), 520.0, "Ropa para las fiestas", clothes)
        spend(card, on(0, 20, 20), 300.0, "Concierto navideño", leisure)
        spend(card, on(0, 23, 20), 385.0, "Cena con amigos", restaurants)
        spend(cash, on(0, 27, 18), 120.0, "Cine en familia", leisure)
        spend(cash, on(0, 28, 21), 68.0, "Taxi", transport)
        spend(card, today.minusDays(1).atTime(18, 40), 236.8, "Supermercado", groceries)
        spend(cash, today.atTime(8, 10), 36.0, "Café con Ana", coffee)

        // Scheduled: still to come
        spend(checking, today.plusDays(1).atTime(19, 0), 450.0, "Cena de Año Nuevo", restaurants)
        add(checking, TransactionType.INCOME, month.plusMonths(1).atDay(1).atTime(8, 0), q(9800.0), "Salario", salary, cleared = false, monthly = true)

        // Each statement, paid in full on its due day
        for (back in PAST_MONTHS - 1 downTo 0) {
            val due = month.minusMonths(back).atDay(DUE_DAY)
            if (due.isAfter(today)) continue
            val closing = due.minusMonths(1).withDayOfMonth(CLOSING_DAY)
            fun statement(account: Account) = charged
                .filter { (a, day, _) -> a.id == account.id && day > closing.minusMonths(1) && day <= closing }
                .sumOf { it.third }
            statement(card).takeIf { it > 0 }?.let {
                transfers.create(TransferDraft(checking.id, card.id, Money(it, main), due.atTime(12, 0), "Pago de tarjeta"))
            }
            statement(cardUsd).takeIf { it > 0 }?.let {
                transfers.create(TransferDraft(dollars.id, cardUsd.id, Money(it, usd), due.atTime(12, 5), "Pago de tarjeta en dólares"))
            }
        }

        // Loans
        fun monthly(installments: Int, firstDue: LocalDate) = LoanPlan(installments, RecurrenceFrequency.MONTHLY, 1, firstDue)
        suspend fun loan(
            name: String, description: String, type: LoanType, total: Double, disbursed: Double, account: Account,
            date: LocalDateTime, plan: LoanPlan? = null, expected: LocalDate? = null,
        ) = loans.create(
            Loan(
                name = name, description = description, loanType = type, total = q(total), disbursed = q(disbursed),
                accountId = account.id, date = date, plan = plan, expectedDate = expected,
            ),
        )
        val personal = loan(
            "Préstamo personal", "Remodelación de la cocina", LoanType.EXPENSE, 14400.0, 12000.0, checking,
            on(5, 3, 10), monthly(12, month.minusMonths(4).atDay(3)),
        )
        (1..5).forEach { loans.payInstallment(personal, it, on(5L - it, 3, 9)) }
        spend(checking, on(5, 8, 11), 11400.0, "Remodelación de la cocina", home)
        val daniel = loan(
            "Préstamo a Daniel", "Para la reparación de su carro", LoanType.INCOME, 3000.0, 3000.0, checking,
            on(4, 10, 15), monthly(6, month.minusMonths(3).atDay(10)),
        )
        (1..4).forEach { loans.payInstallment(daniel, it, on(4L - it, 10, 18)) }
        val sofia = loan(
            "Préstamo a Sofía", "Boletos de avión", LoanType.INCOME, 1200.0, 1200.0, checking,
            on(2, 19, 10), expected = month.plusMonths(1).atDay(20),
        )
        loans.addPayment(sofia, q(400.0), on(1, 16, 12))
        loans.addPayment(sofia, q(350.0), on(0, 17, 12))
        val marta = loan(
            "Préstamo a Marta", "Libros de la universidad", LoanType.INCOME, 600.0, 600.0, checking,
            on(3, 12, 10), expected = month.atDay(1),
        )
        loans.addPayment(marta, q(600.0), on(1, 28, 12))

        // Budgets, backdated through the DAO so their charts have history: the repository starts them today.
        suspend fun budget(
            name: String, icon: String, color: AccountColor, limit: Double, vararg of: Long, previousLimit: Double? = null, archived: Boolean = false,
        ) {
            val id = budgetDao.insert(
                BudgetEntity(
                    name = name, icon = icon, color = color.key, isGlobal = of.isEmpty(), periodType = BudgetPeriod.MONTHLY.name,
                    notificationsEnabled = true, isArchived = archived, startMonth = firstMonth.toString(),
                ),
            )
            budgetDao.insertCategories(of.map { BudgetCategoryEntity(id, it) })
            budgetDao.upsertMonths(
                listOfNotNull(
                    BudgetMonthEntity(id, firstMonth.toString(), q(previousLimit ?: limit).minor),
                    previousLimit?.let { BudgetMonthEntity(id, month.minusMonths(1).toString(), q(limit).minor) },
                ),
            )
        }
        budget("Gasto del mes", "AccountBalanceWallet", AccountColor.INDIGO, 14000.0)
        budget("Comida", "LocalGroceryStore", AccountColor.GREEN, 3200.0, groceries, restaurants, coffee, previousLimit = 2000.0)
        budget("Casa y servicios", "Home", AccountColor.AMBER, 6200.0, home, utilities, phone)
        budget("Transporte", "DirectionsCar", AccountColor.BLUE, 900.0, transport)
        budget("Entretenimiento", "Movie", AccountColor.PINK, 500.0, leisure)
        budget("Estudios", "School", AccountColor.TEAL, 1200.0, education, archived = true)
    }

    private companion object {
        const val TAG = "DemoData"
        const val CLOSING_DAY = 15
        const val DUE_DAY = 5
    }
}
