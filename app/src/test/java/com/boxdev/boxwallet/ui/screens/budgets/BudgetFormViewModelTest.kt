package com.boxdev.boxwallet.ui.screens.budgets

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.analytics.AnalyticsHelper
import com.boxdev.boxwallet.data.datastore.UserPreferences
import com.boxdev.boxwallet.data.repository.BudgetDraft
import com.boxdev.boxwallet.data.repository.BudgetRepository
import com.boxdev.boxwallet.data.repository.BudgetSaveResult
import com.boxdev.boxwallet.data.repository.CategoryRepository
import com.boxdev.boxwallet.domain.model.AccountColor
import com.boxdev.boxwallet.domain.model.Budget
import com.boxdev.boxwallet.domain.model.BudgetProgress
import com.boxdev.boxwallet.domain.model.Category
import com.boxdev.boxwallet.domain.money.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth
import java.util.Currency

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BudgetFormViewModelTest {

    private val gtq = Currency.getInstance("GTQ")
    private val food = Category(id = 1, name = "Food", icon = "Restaurant", color = AccountColor.TEAL)
    private val home = Category(id = 2, name = "Home", icon = "Home", color = AccountColor.RED)
    private val fun_ = Category(id = 3, name = "Fun")
    private val homeBudget = budget(7, "Casa", setOf(2))
    private val budgets = mock<BudgetRepository>()
    private val categories = mock<CategoryRepository>()
    private val prefs = mock<UserPreferences>()

    private fun budget(id: Long, name: String, categoryIds: Set<Long>, isGlobal: Boolean = false, isArchived: Boolean = false) = Budget(
        id = id, name = name, icon = "Star", color = AccountColor.BLUE, isGlobal = isGlobal, notificationsEnabled = false,
        isArchived = isArchived, startMonth = YearMonth.of(2026, 1), categoryIds = categoryIds,
    )

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(StandardTestDispatcher())
        whenever(categories.getAllCategories()).thenReturn(flowOf(listOf(food, home, fun_)))
        whenever(budgets.observeBudgets()).thenReturn(flowOf(listOf(homeBudget)))
        whenever(budgets.observeHistory(eq(7L), any(), any())).thenReturn(
            flowOf(listOf(BudgetProgress(homeBudget, YearMonth.now(), 150_050, 0, 0, false))),
        )
        whenever(prefs.mainCurrency).thenReturn(flowOf(gtq))
        whenever(budgets.save(any())).thenReturn(BudgetSaveResult.Saved(1))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun vm(id: Long? = null) = BudgetFormViewModel(
        SavedStateHandle(if (id == null) emptyMap() else mapOf("id" to id)), budgets, categories, prefs, mock<AnalyticsHelper>(),
    )

    private suspend fun savedDraft(): BudgetDraft = argumentCaptor<BudgetDraft>().run { verify(budgets).save(capture()); firstValue }

    @Test
    fun `a new budget takes the first chosen category's name, icon and color`() = runTest {
        val vm = vm()
        advanceUntilIdle()
        vm.updateAmount("2000")
        vm.toggleCategory(3)
        vm.toggleCategory(1)
        vm.toggleCategory(3)

        vm.save("Total")
        advanceUntilIdle()

        assertTrue(vm.formState.value.isSaved)
        assertEquals(
            BudgetDraft(null, "Food", "Restaurant", AccountColor.TEAL, false, Money(200_000, gtq), setOf(1), true),
            savedDraft(),
        )
    }

    @Test
    fun `what the user typed or chose wins over the category`() = runTest {
        val vm = vm()
        advanceUntilIdle()
        vm.updateName(" Eating ")
        vm.updateIcon("Star")
        vm.updateColor(AccountColor.PINK)
        vm.updateAmount("1")
        vm.toggleCategory(1)

        vm.save("Total")
        advanceUntilIdle()

        val draft = savedDraft()
        assertEquals(Triple("Eating", "Star", AccountColor.PINK), Triple(draft.name, draft.icon, draft.color))
    }

    @Test
    fun `a category of another active budget can't be chosen`() = runTest {
        val vm = vm()
        advanceUntilIdle()

        vm.toggleCategory(2)

        assertEquals(mapOf(2L to "Casa"), vm.formState.value.taken)
        assertEquals(emptyList<Long>(), vm.formState.value.selected)
    }

    @Test
    fun `a limit and a category are required`() = runTest {
        val vm = vm()
        advanceUntilIdle()

        vm.updateAmount("0.00")
        vm.save("Total")
        assertEquals(R.string.budget_error_limit, vm.formState.value.error?.text)

        vm.updateAmount("5")
        vm.save("Total")
        assertEquals(R.string.budget_error_categories, vm.formState.value.error?.text)
        advanceUntilIdle()
        verify(budgets, never()).save(any())
    }

    @Test
    fun `a global budget needs no category and is named by default`() = runTest {
        val vm = vm()
        advanceUntilIdle()
        assertTrue(vm.formState.value.canBeGlobal)
        vm.toggleCategory(1)
        vm.updateGlobal(true)
        vm.updateAmount("5")

        vm.save("Total")
        advanceUntilIdle()

        val draft = savedDraft()
        assertTrue(draft.isGlobal)
        assertEquals("Total", draft.name)
    }

    @Test
    fun `a second global budget isn't offered, unless the first is archived`() = runTest {
        whenever(budgets.observeBudgets()).thenReturn(flowOf(listOf(budget(8, "All", emptySet(), isGlobal = true))))
        val blocked = vm()
        advanceUntilIdle()
        assertFalse(blocked.formState.value.canBeGlobal)

        whenever(budgets.observeBudgets()).thenReturn(flowOf(listOf(budget(8, "All", emptySet(), isGlobal = true, isArchived = true))))
        val free = vm()
        advanceUntilIdle()
        assertTrue(free.formState.value.canBeGlobal)
    }

    @Test
    fun `editing loads the budget and only real edits count as changes`() = runTest {
        val vm = vm(7)
        backgroundScope.launch { vm.hasUnsavedChanges.collect {} }
        advanceUntilIdle()

        val s = vm.formState.value
        assertEquals(listOf("Casa", "1500.50", "Star"), listOf(s.shownName, s.amount, s.shownIcon))
        assertEquals(listOf(2L), s.selected)
        assertFalse(s.notificationsEnabled)
        assertEquals(emptyMap<Long, String>(), s.taken)
        assertFalse(vm.hasUnsavedChanges.value)

        vm.toggleCategory(1)
        advanceUntilIdle()
        assertTrue(vm.hasUnsavedChanges.value)
    }

    @Test
    fun `a refused save keeps what was typed and shows the new currency`() = runTest {
        val vm = vm()
        advanceUntilIdle()
        vm.updateAmount("20")
        vm.toggleCategory(1)
        whenever(budgets.save(any())).thenReturn(BudgetSaveResult.CurrencyChanged)
        whenever(prefs.mainCurrency).thenReturn(flowOf(Currency.getInstance("USD")))

        vm.save("Total")
        advanceUntilIdle()

        val s = vm.formState.value
        assertEquals(R.string.budget_error_currency, s.error?.text)
        assertEquals("USD", s.currency.currencyCode)
        assertEquals("20", s.amount)
        assertFalse(s.isLoading || s.isSaved)
    }

    @Test
    fun `a failed save is reported and can be tried again`() = runTest {
        val vm = vm()
        advanceUntilIdle()
        vm.updateAmount("20")
        vm.toggleCategory(1)
        whenever(budgets.save(any())).thenThrow(NoSuchElementException())

        vm.save("Total")
        advanceUntilIdle()

        assertEquals(R.string.budget_error_save, vm.formState.value.error?.text)
        assertFalse(vm.formState.value.isLoading)
    }

    @Test
    fun `a budget that no longer exists can't be saved`() = runTest {
        val gone = vm(99)
        advanceUntilIdle()
        assertEquals(R.string.budget_not_found, gone.formState.value.error?.text)
        gone.save("Total")
        advanceUntilIdle()
        verify(budgets, never()).save(any())
    }
}
