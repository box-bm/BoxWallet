package com.boxdev.boxwallet.ui.screens.budgets

import androidx.lifecycle.SavedStateHandle
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.analytics.AnalyticsHelper
import com.boxdev.boxwallet.data.repository.BudgetRepository
import com.boxdev.boxwallet.data.repository.CategoryRepository
import com.boxdev.boxwallet.data.repository.InstallmentPlanRepository
import com.boxdev.boxwallet.domain.model.AccountColor
import com.boxdev.boxwallet.domain.model.Budget
import com.boxdev.boxwallet.domain.model.BudgetMovements
import com.boxdev.boxwallet.domain.model.BudgetProgress
import com.boxdev.boxwallet.domain.model.monthsBetween
import com.boxdev.boxwallet.util.CurrentDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetScreensViewModelTest {

    private val january = YearMonth.of(2027, 1)
    private val november = YearMonth.of(2026, 11)
    private val days = MutableStateFlow(LocalDate.of(2027, 1, 10))
    private val budgets = mock<BudgetRepository>()
    private val categories = mock<CategoryRepository>()
    private val plans = mock<InstallmentPlanRepository>()

    private fun budget(id: Long, isArchived: Boolean = false, isGlobal: Boolean = false) = Budget(
        id = id, name = "B$id", icon = "Star", color = AccountColor.BLUE, isGlobal = isGlobal, notificationsEnabled = true,
        isArchived = isArchived, startMonth = november, categoryIds = setOf(id),
    )

    private fun progress(budget: Budget, month: YearMonth) = BudgetProgress(budget, month, 100_000, 31_000, 0, isFrozen = false)

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        whenever(budgets.observeBudgets()).thenReturn(flowOf(listOf(budget(1), budget(2, isArchived = true))))
        whenever(budgets.observeMonth(any())).thenAnswer { flowOf(listOf(progress(budget(1), it.getArgument(0)))) }
        whenever(budgets.observeHistory(any(), any(), any())).thenAnswer { call ->
            flowOf(monthsBetween(call.getArgument(1), call.getArgument(2)).map { progress(budget(1), it) })
        }
        whenever(budgets.observeMovements(any(), any())).thenReturn(flowOf(BudgetMovements()))
        whenever(categories.getAllCategories()).thenReturn(flowOf(emptyList()))
        whenever(plans.observeInstallmentCounts()).thenReturn(flowOf(emptyMap()))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun detail(month: String? = null) = BudgetDetailViewModel(
        SavedStateHandle(mapOf("budgetId" to 1L, "month" to month)), budgets, categories, plans, CurrentDay(days), mock<AnalyticsHelper>(),
    )

    @Test
    fun `the list follows the current month until the arrows move it, within its range`() = runTest {
        val vm = BudgetsViewModel(budgets, CurrentDay(days))
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(january, vm.uiState.value.month)
        assertEquals(listOf(2L), vm.uiState.value.archived.map { it.id })

        days.value = LocalDate.of(2027, 2, 1)
        advanceUntilIdle()
        assertEquals(YearMonth.of(2027, 2), vm.uiState.value.month)

        vm.showMonth(november.minusMonths(1))
        advanceUntilIdle()
        assertEquals(november, vm.uiState.value.month)
        assertEquals(november, vm.uiState.value.budgets.single().month)
    }

    @Test
    fun `the detail shows its month with the average, the projection and six months`() = runTest {
        val vm = detail()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val s = vm.uiState.value
        assertEquals(january, s.progress?.month)
        assertEquals(6, s.history.size)
        assertEquals(3_100L, s.dailyAverageMinor)
        assertEquals(96_100L, s.projectedMinor)
    }

    @Test
    fun `opened on a past month it has no projection`() = runTest {
        val vm = detail("2026-12")
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(YearMonth.of(2026, 12), vm.uiState.value.month)
        assertEquals(1_000L, vm.uiState.value.dailyAverageMinor)
        assertNull(vm.uiState.value.projectedMinor)
    }

    @Test
    fun `a refused reactivation says why`() = runTest {
        whenever(budgets.reactivate(eq(1L))).thenReturn(false)
        val vm = detail()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.reactivate()
        advanceUntilIdle()
        assertEquals(R.string.budget_reactivate_refused, vm.event.value.message)

        vm.messageShown()
        assertNull(vm.event.value.message)
    }

    @Test
    fun `deleting leaves the screen`() = runTest {
        val vm = detail()
        vm.delete()
        advanceUntilIdle()
        assertTrue(vm.event.value.deleted)
    }
}
