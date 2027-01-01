package com.boxdev.boxwallet.ui.screens.analytics

import com.boxdev.boxwallet.analytics.AnalyticsHelper
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.data.local.entity.TransactionType
import com.boxdev.boxwallet.data.repository.AccountRepository
import com.boxdev.boxwallet.data.repository.BudgetRepository
import com.boxdev.boxwallet.data.repository.CategoryRepository
import com.boxdev.boxwallet.data.repository.InstallmentPlanRepository
import com.boxdev.boxwallet.data.repository.LoanRepository
import com.boxdev.boxwallet.data.repository.TransactionRepository
import com.boxdev.boxwallet.data.datastore.UserPreferences
import com.boxdev.boxwallet.util.ExcelReportGenerator
import com.boxdev.boxwallet.domain.model.Category
import com.boxdev.boxwallet.domain.model.Transaction
import com.boxdev.boxwallet.domain.model.ScheduledTotals
import com.boxdev.boxwallet.domain.model.inReports
import com.boxdev.boxwallet.domain.model.monthsBetween
import com.boxdev.boxwallet.domain.model.total
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import com.boxdev.boxwallet.ui.navigation.MovementsFilterRequest

enum class AnalyticsFrequency {
    DAILY, WEEKLY, MONTHLY, YEARLY
}

/** Amounts are minor units of the main currency, as in every Reports type below. */
data class MonthlyData(
    val month: YearMonth,
    val income: Long,
    val expense: Long
)

data class CategoryExpenseData(
    val categoryName: String,
    val iconName: String,
    val amount: Long,
    val percentage: Float,
    /** The category itself, so the UI can draw its shape token. Null for uncategorized or "Other". */
    val category: Category? = null,
    /** True for the bucket that folds the long tail of small categories together. */
    val isOther: Boolean = false,
)

/** Spending on one day of the period; [isFuture] days have not happened yet. */
data class DailySpend(
    val date: LocalDate,
    val amount: Long,
    val isFuture: Boolean,
)

data class FinancialMetrics(
    val savingsRate: Double,
    val avgDailySpending: Double,
    val burnRate: Double,
    /** Change between the two halves of the 12-month window; null when either half has no data. */
    val incomeGrowth: Double?,
    val expenseGrowth: Double?,
)

/** Which part of the report an insight belongs to, so it can sit beside the numbers it explains. */
enum class InsightKind { SAVINGS, INCOME_TREND, EXPENSE_TREND, CONCENTRATION, BURN_RATE }

data class SpendingInsight(
    val title: String,
    val message: String,
    val type: InsightType,
    val kind: InsightKind,
)

enum class InsightType {
    POSITIVE, WARNING, NEUTRAL, ALERT
}

private data class FilterState(
    val frequency: AnalyticsFrequency = AnalyticsFrequency.MONTHLY,
    val periodOffset: Int = 0
)

data class AnalyticsUiState(
    val frequency: AnalyticsFrequency = AnalyticsFrequency.MONTHLY,
    val periodOffset: Int = 0,
    val periodLabel: String = "",
    val periodIncome: Long = 0,
    val periodExpense: Long = 0,
    /** Totals for the period just before this one, for the "vs previous" deltas. */
    val previousIncome: Long = 0,
    val previousExpense: Long = 0,
    /** True while the period is in progress: the previous totals then cover the same elapsed days only. */
    val comparisonToDate: Boolean = false,
    /** The movements the totals above add up. */
    val transactionCount: Int = 0,
    /** What the period still has to count; kept apart from the totals. */
    val scheduled: ScheduledTotals = ScheduledTotals(),
    /** Expense per day across the period (weekly and monthly views only). */
    val dailySpending: List<DailySpend> = emptyList(),
    /** Expense divided by the days of the period that have already happened. */
    val avgDailyExpense: Long = 0,
    val topExpenses: List<Transaction> = emptyList(),
    /** Every movement of the day, newest first (Daily view only). */
    val dayMovements: List<Transaction> = emptyList(),
    val categories: Map<Long, Category> = emptyMap(),
    /** Each installment plan's installment count by plan id, for a listed installment's "k/N". */
    val installmentCounts: Map<Long, Int> = emptyMap(),
    /** Null when no loan moved in the period and none is open. */
    val loans: LoanFlows? = null,
    val categoryExpenses: List<CategoryExpenseData> = emptyList(),
    val monthlyTrendData: List<MonthlyData> = emptyList(),
    val yearlyMonthlySummary: List<MonthlyData> = emptyList(),
    val financialMetrics: FinancialMetrics? = null,
    val insights: List<SpendingInsight> = emptyList(),
    val isLoading: Boolean = true,
    val isExporting: Boolean = false,
    val exportFile: File? = null,
    val exportError: String? = null
)

private const val MAX_CATEGORY_SLICES = 7

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val budgetRepository: BudgetRepository,
    private val accountRepository: AccountRepository,
    private val loanRepository: LoanRepository,
    private val userPreferences: UserPreferences,
    @ApplicationContext private val context: Context,
    private val analyticsHelper: AnalyticsHelper,
    private val movementsFilter: MovementsFilterRequest,
    installmentPlanRepository: InstallmentPlanRepository,
) : ViewModel() {

    private val filterState = MutableStateFlow(FilterState())

    private val _exportState = MutableStateFlow(ExportState())

    private data class ExportState(
        val isExporting: Boolean = false,
        val file: File? = null,
        val error: String? = null
    )

    // Neither depends on the period on screen, so they stay subscribed across period changes.
    private val categoriesFlow = categoryRepository.getAllCategories()
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5000), replay = 1)

    val uiState: StateFlow<AnalyticsUiState> = filterState
        .flatMapLatest { filter ->
            val (startDate, endDate) = calculateDateRange(filter.frequency, filter.periodOffset)
            val (prevStart, fullPrevEnd) = calculateDateRange(filter.frequency, filter.periodOffset - 1)
            // A period still in progress is compared with the same number of days of the previous one,
            // never with all of it: 6 days of November against 6 days of October, not all of October.
            val comparison = comparisonRange(startDate, endDate, prevStart, fullPrevEnd, LocalDate.now())
            val inProgress = comparison.toDate
            val prevEnd = comparison.end
            val trendStart = LocalDate.now().minusMonths(11).withDayOfMonth(1)
            val trendEnd = LocalDate.now()

            val loansFlow = combine(
                loanRepository.observeMovementsBetween(startDate, endDate),
                loanRepository.observeAll(),
            ) { movements, loans ->
                val flows = loanFlows(movements, loans.associateBy { it.id })
                // Shown only when something moved in the period or a loan is still open.
                flows.takeIf { movements.isNotEmpty() || loans.any { !it.isSettled } }
            }

            // Every total counts what the balances count, so Reports agrees with Home and Budgets.
            val periodFlow = combine(
                transactionRepository.getTransactionsBetweenDates(startDate, endDate),
                transactionRepository.getCountedBetweenDates(startDate, endDate),
                transactionRepository.getScheduledTotals(startDate, endDate),
                ::Triple,
            )

            combine(
                periodFlow,
                transactionRepository.getCountedBetweenDates(prevStart, prevEnd),
                transactionRepository.getCountedBetweenDates(trendStart, trendEnd),
                categoriesFlow,
                loansFlow,
            ) { (listedTx, countedTx, scheduled), allPreviousTx, allTrendTx, categories, loans ->
                // Balance adjustments never count as income or expense in any report.
                val periodTx = countedTx.inReports()
                val previousTx = allPreviousTx.inReports()
                val trendTx = allTrendTx.inReports()
                val categoryMap = categories.associateBy { it.id }
                val today = LocalDate.now()
                val expenses = periodTx.filter { it.type == TransactionType.EXPENSE }
                val periodExpense = expenses.total(TransactionType.EXPENSE)
                val categoryExpenses = calculateCategoryExpenses(expenses, periodExpense, categoryMap)
                val dailySpending = if (filter.frequency == AnalyticsFrequency.WEEKLY || filter.frequency == AnalyticsFrequency.MONTHLY) {
                    val byDay = expenses.groupBy { it.date.toLocalDate() }
                    generateSequence(startDate) { it.plusDays(1) }
                        .takeWhile { !it.isAfter(endDate) }
                        .map { day -> DailySpend(day, byDay[day].orEmpty().sumOf { it.amount.minor }, day.isAfter(today)) }
                        .toList()
                } else emptyList()
                val elapsedDays = (ChronoUnit.DAYS.between(startDate, minOf(endDate, today)) + 1).coerceAtLeast(1)
                val monthlyTrendData = trendTx.monthlyTotals(
                    monthsBetween(YearMonth.from(trendStart), YearMonth.from(trendEnd))
                )
                val yearlyMonthlySummary = if (filter.frequency == AnalyticsFrequency.YEARLY) {
                    val year = startDate.year
                    periodTx.monthlyTotals(monthsBetween(YearMonth.of(year, 1), YearMonth.of(year, 12)))
                } else emptyList()

                val metrics = calculateFinancialMetrics(monthlyTrendData, trendStart, trendEnd)

                AnalyticsUiState(
                    frequency = filter.frequency,
                    periodOffset = filter.periodOffset,
                    periodLabel = formatPeriodLabel(filter.frequency, startDate, endDate),
                    periodIncome = periodTx.total(TransactionType.INCOME),
                    periodExpense = periodExpense,
                    previousIncome = previousTx.total(TransactionType.INCOME),
                    comparisonToDate = inProgress,
                    previousExpense = previousTx.total(TransactionType.EXPENSE),
                    transactionCount = periodTx.size,
                    scheduled = scheduled,
                    dailySpending = dailySpending,
                    avgDailyExpense = if (startDate.isAfter(today)) 0L else periodExpense / elapsedDays,
                    topExpenses = expenses.sortedByDescending { it.amount.minor }.take(5),
                    dayMovements = if (filter.frequency == AnalyticsFrequency.DAILY) listedTx.inReports().sortedByDescending { it.date } else emptyList(),
                    categories = categoryMap,
                    loans = loans,
                    categoryExpenses = categoryExpenses,
                    monthlyTrendData = monthlyTrendData,
                    yearlyMonthlySummary = yearlyMonthlySummary,
                    financialMetrics = metrics,
                    insights = generateInsights(monthlyTrendData, metrics, categoryExpenses),
                    isLoading = false
                )
            }
        }
        .flowOn(Dispatchers.Default)
        // Export state is merged last so export progress doesn't recompute the aggregates.
        .combine(_exportState) { state, export ->
            state.copy(isExporting = export.isExporting, exportFile = export.file, exportError = export.error)
        }
        .combine(installmentPlanRepository.observeInstallmentCounts()) { state, counts -> state.copy(installmentCounts = counts) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AnalyticsUiState())

    /** Asks the Movements tab to open filtered to [categoryId] in the period on screen; the screen then switches tabs. */
    fun openCategoryMovements(categoryId: Long) {
        val f = filterState.value
        val (start, end) = calculateDateRange(f.frequency, f.periodOffset)
        movementsFilter.request(categoryId, start, end)
    }

    fun updateFrequency(frequency: AnalyticsFrequency) {
        filterState.value = FilterState(frequency = frequency)
        analyticsHelper.logEvent("analytics_frequency_changed", mapOf("frequency" to frequency.name))
    }

    fun navigatePeriod(delta: Int) {
        val current = filterState.value
        val newOffset = current.periodOffset + delta
        if (newOffset > 0) return
        filterState.value = current.copy(periodOffset = newOffset)
    }

    fun setPeriodOffset(offset: Int) {
        val clamped = offset.coerceAtMost(0)
        filterState.value = filterState.value.copy(periodOffset = clamped)
    }

    private fun calculateDateRange(frequency: AnalyticsFrequency, offset: Int): Pair<LocalDate, LocalDate> {
        val today = LocalDate.now()
        return when (frequency) {
            AnalyticsFrequency.DAILY -> {
                val day = today.plusDays(offset.toLong())
                day to day
            }
            AnalyticsFrequency.WEEKLY -> {
                val thisMonday = today.with(DayOfWeek.MONDAY)
                val startOfWeek = thisMonday.plusWeeks(offset.toLong())
                startOfWeek to startOfWeek.plusDays(6)
            }
            AnalyticsFrequency.MONTHLY -> {
                val month = YearMonth.from(today).plusMonths(offset.toLong())
                month.atDay(1) to month.atEndOfMonth()
            }
            AnalyticsFrequency.YEARLY -> {
                val year = today.year + offset
                LocalDate.of(year, 1, 1) to LocalDate.of(year, 12, 31)
            }
        }
    }

    private fun formatPeriodLabel(frequency: AnalyticsFrequency, start: LocalDate, end: LocalDate): String {
        val locale = Locale.getDefault()
        return when (frequency) {
            AnalyticsFrequency.DAILY -> start.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", locale))
            AnalyticsFrequency.WEEKLY -> {
                val fmt = DateTimeFormatter.ofPattern("MMM d", locale)
                "${start.format(fmt)} - ${end.format(fmt)}, ${end.year}"
            }
            AnalyticsFrequency.MONTHLY -> start.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
            AnalyticsFrequency.YEARLY -> start.year.toString()
        }
    }

    /** [expenseTransactions] are the period's expenses, summing to [totalExpenses]. */
    private fun calculateCategoryExpenses(
        expenseTransactions: List<Transaction>,
        totalExpenses: Long,
        categoriesMap: Map<Long, Category>
    ): List<CategoryExpenseData> {
        if (totalExpenses == 0L) return emptyList()

        val categoryTotals = expenseTransactions
            .groupBy { it.categoryId }
            .mapValues { (_, txs) -> txs.sumOf { it.amount.minor } }

        val ranked = categoryTotals.entries.map { (catId, amount) ->
            val category = categoriesMap[catId]
            CategoryExpenseData(
                categoryName = category?.name ?: context.getString(R.string.analytics_uncategorized),
                iconName = category?.icon ?: "Category",
                amount = amount,
                percentage = ((amount.toDouble() / totalExpenses) * 100).toFloat(),
                category = category,
            )
        }.sortedByDescending { it.amount }

        // Keep the chart readable: the top ones, then everything else folded into "Other".
        if (ranked.size <= MAX_CATEGORY_SLICES + 1) return ranked
        val tail = ranked.drop(MAX_CATEGORY_SLICES)
        val otherAmount = tail.sumOf { it.amount }
        return ranked.take(MAX_CATEGORY_SLICES) + CategoryExpenseData(
            categoryName = context.getString(R.string.analytics_other),
            iconName = "MoreHoriz",
            amount = otherAmount,
            percentage = ((otherAmount.toDouble() / totalExpenses) * 100).toFloat(),
            isOther = true,
        )
    }

    private fun calculateFinancialMetrics(
        monthlyData: List<MonthlyData>,
        startDate: LocalDate,
        endDate: LocalDate
    ): FinancialMetrics? {
        if (monthlyData.isEmpty()) return null

        // Ratios only; the money inputs are main-currency minor units.
        val totalIncome = monthlyData.sumOf { it.income }.toDouble()
        val totalExpense = monthlyData.sumOf { it.expense }.toDouble()

        val savingsRate = if (totalIncome > 0) {
            ((totalIncome - totalExpense) / totalIncome) * 100
        } else 0.0

        val daysBetween = ChronoUnit.DAYS.between(startDate, endDate).toDouble()
        val avgDailySpending = if (daysBetween > 0) totalExpense / daysBetween else 0.0

        val netBalance = totalIncome - totalExpense
        val burnRate = if (avgDailySpending > 0 && netBalance < 0) {
            kotlin.math.abs(netBalance / avgDailySpending)
        } else Double.POSITIVE_INFINITY

        // Growth compares the second half of the window with the first, in percent.
        val midPoint = monthlyData.size / 2
        fun halfGrowth(selector: (MonthlyData) -> Long): Double? {
            val first = monthlyData.take(midPoint).sumOf(selector).toDouble()
            val second = monthlyData.drop(midPoint).sumOf(selector).toDouble()
            return if (first > 0 && second > 0) ((second - first) / first) * 100 else null
        }
        val incomeGrowth = halfGrowth { it.income }
        val expenseGrowth = halfGrowth { it.expense }

        return FinancialMetrics(
            savingsRate = savingsRate,
            avgDailySpending = avgDailySpending,
            burnRate = burnRate,
            incomeGrowth = incomeGrowth,
            expenseGrowth = expenseGrowth
        )
    }

    private fun generateInsights(
        monthlyData: List<MonthlyData>,
        metrics: FinancialMetrics?,
        categoryBreakdown: List<CategoryExpenseData>
    ): List<SpendingInsight> {
        if (metrics == null || monthlyData.isEmpty()) return emptyList()

        val totalIncome = monthlyData.sumOf { it.income }
        val totalExpense = monthlyData.sumOf { it.expense }
        val insights = mutableListOf<SpendingInsight>()
        fun add(title: Int, message: String, type: InsightType, kind: InsightKind) =
            insights.add(SpendingInsight(context.getString(title), message, type, kind))
        fun pct(v: Double, decimals: Int = 1) = String.format("%.${decimals}f", kotlin.math.abs(v))

        val rateStr = pct(metrics.savingsRate)
        when {
            metrics.savingsRate >= 20 -> add(R.string.analytics_insight_excellent_savings_title,
                context.getString(R.string.analytics_insight_excellent_savings_msg, rateStr), InsightType.POSITIVE, InsightKind.SAVINGS)
            metrics.savingsRate >= 10 -> add(R.string.analytics_insight_good_savings_title,
                context.getString(R.string.analytics_insight_good_savings_msg, rateStr), InsightType.NEUTRAL, InsightKind.SAVINGS)
            metrics.savingsRate > 0 -> add(R.string.analytics_insight_low_savings_title,
                context.getString(R.string.analytics_insight_low_savings_msg, rateStr), InsightType.WARNING, InsightKind.SAVINGS)
            totalExpense > totalIncome -> add(R.string.analytics_insight_overspending_title,
                context.getString(R.string.analytics_insight_overspending_msg), InsightType.ALERT, InsightKind.SAVINGS)
        }

        metrics.expenseGrowth?.let { g ->
            if (g > 15) add(R.string.analytics_insight_rising_expenses_title,
                context.getString(R.string.analytics_insight_rising_expenses_msg, pct(g)), InsightType.WARNING, InsightKind.EXPENSE_TREND)
            else if (g < -10) add(R.string.analytics_insight_reduced_spending_title,
                context.getString(R.string.analytics_insight_reduced_spending_msg, pct(g)), InsightType.POSITIVE, InsightKind.EXPENSE_TREND)
        }

        metrics.incomeGrowth?.let { g ->
            if (g > 10) add(R.string.analytics_insight_income_growth_title,
                context.getString(R.string.analytics_insight_income_growth_msg, pct(g)), InsightType.POSITIVE, InsightKind.INCOME_TREND)
            else if (g < -10) add(R.string.analytics_insight_declining_income_title,
                context.getString(R.string.analytics_insight_declining_income_msg, pct(g)), InsightType.WARNING, InsightKind.INCOME_TREND)
        }

        categoryBreakdown.firstOrNull { !it.isOther }?.let { top ->
            if (top.percentage > 40) add(R.string.analytics_insight_concentrated_title,
                context.getString(R.string.analytics_insight_concentrated_msg, top.categoryName, pct(top.percentage.toDouble(), 0)),
                InsightType.NEUTRAL, InsightKind.CONCENTRATION)
        }

        if (metrics.burnRate < 90 && metrics.burnRate > 0) {
            add(R.string.analytics_insight_burn_rate_title,
                context.getString(R.string.analytics_insight_burn_rate_msg, metrics.burnRate.toInt()), InsightType.ALERT, InsightKind.BURN_RATE)
        }

        return insights
    }


    fun exportToExcel(startDate: LocalDate, endDate: LocalDate) {
        viewModelScope.launch {
            _exportState.value = ExportState(isExporting = true)
            try {
                val (transactionList, counted, categories) = coroutineScope {
                    val tx = async { transactionRepository.getTransactionsBetweenDates(startDate, endDate).first() }
                    val inTotals = async { transactionRepository.getCountedBetweenDates(startDate, endDate).first() }
                    val cats = async { categoryRepository.getAllCategories().first().associate { it.id to it.name } }
                    Triple(tx.await(), inTotals.await(), cats.await())
                }
                val accounts = accountRepository.observeAccountsWithBalance().first()

                val mainCurrency = userPreferences.mainCurrency.first()
                val titles = ExcelReportGenerator.CurrencyTitles(
                    originalAmount = context.getString(R.string.report_col_original_amount),
                    currency = context.getString(R.string.report_col_currency),
                    rate = context.getString(R.string.report_col_rate),
                    mainAmount = context.getString(R.string.report_col_main_amount),
                )
                val budgets = budgetRepository.progressBetween(YearMonth.from(startDate), YearMonth.from(endDate))
                val budgetTitles = ExcelReportGenerator.BudgetTitles(
                    sheet = context.getString(R.string.report_budget_sheet),
                    month = context.getString(R.string.report_budget_month),
                    name = context.getString(R.string.report_budget_name),
                    limit = context.getString(R.string.report_budget_limit),
                    spent = context.getString(R.string.report_budget_spent),
                    committed = context.getString(R.string.report_budget_committed),
                    remaining = context.getString(R.string.report_budget_remaining),
                )
                val file = withContext(Dispatchers.IO) {
                    val reportsDir = File(context.cacheDir, "reports").also { if (!it.exists()) it.mkdirs() }
                    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    val f = File(reportsDir, "BoxWallet_Report_$timestamp.xlsx")
                    ExcelReportGenerator.create(f, transactionList, categories, accounts, startDate, endDate, mainCurrency, titles, budgets, budgetTitles, counted)
                }

                _exportState.value = ExportState(file = file)
                analyticsHelper.logEvent("analytics_exported")
            } catch (e: Exception) {
                _exportState.value = ExportState(error = context.getString(R.string.analytics_export_error, e.message ?: ""))
            }
        }
    }

    fun clearExportState() {
        _exportState.value = ExportState()
    }
}
