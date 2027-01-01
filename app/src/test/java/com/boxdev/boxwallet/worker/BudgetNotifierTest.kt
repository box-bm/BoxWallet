package com.boxdev.boxwallet.worker

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.boxdev.boxwallet.data.datastore.UserPreferences
import com.boxdev.boxwallet.data.repository.BudgetRepository
import com.boxdev.boxwallet.domain.model.AccountColor
import com.boxdev.boxwallet.domain.model.Budget
import com.boxdev.boxwallet.domain.model.BudgetAlert
import com.boxdev.boxwallet.domain.model.BudgetProgress
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.YearMonth
import java.util.Currency

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BudgetNotifierTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = shadowOf(context.getSystemService(NotificationManager::class.java))
    private val budgets = mock<BudgetRepository>()
    private val prefs = mock<UserPreferences>()
    private val notifier = BudgetNotifier(context, budgets, prefs)

    @Before
    fun setUp() {
        whenever(prefs.mainCurrency).thenReturn(flowOf(Currency.getInstance("USD")))
    }

    private fun alert(id: Long, spent: Long, threshold: Int) = BudgetAlert(
        BudgetProgress(
            Budget(
                id = id, name = "Food", icon = "Category", color = AccountColor.TEAL, isGlobal = false,
                notificationsEnabled = true, startMonth = YearMonth.of(2027, 1), categoryIds = setOf(1),
            ),
            YearMonth.of(2027, 1), limitMinor = 100_000, spentMinor = spent, committedMinor = 0, isFrozen = false,
        ),
        threshold,
    )

    private fun shown() = manager.allNotifications.map {
        it.extras.getString(Notification.EXTRA_TITLE) to it.extras.getString(Notification.EXTRA_TEXT)
    }

    @Test
    fun `each notice says where the budget stands`() = runTest {
        whenever(budgets.claimAlerts()).thenReturn(listOf(alert(1, 82_000, 80), alert(2, 112_000, 100), alert(3, 100_000, 100)))

        notifier.check()

        assertEquals(
            setOf(
                "Food is near its limit" to "You\'ve spent $820.00 of $1,000.00.",
                "Food reached its limit" to "You went $120.00 over your $1,000.00 limit.",
                "Food reached its limit" to "You\'ve spent all of your $1,000.00 limit.",
            ),
            shown().toSet(),
        )
    }

    @Test
    fun `with notifications off the notices are still claimed but not shown`() = runTest {
        manager.setNotificationsEnabled(false)
        whenever(budgets.claimAlerts()).thenReturn(listOf(alert(1, 82_000, 80)))

        notifier.check()

        verify(budgets).claimAlerts()
        assertEquals(emptyList<Any>(), shown())
    }

    @Test
    fun `a failed check doesn't reach the caller`() = runTest {
        whenever(budgets.claimAlerts()).thenThrow(IllegalStateException("boom"))

        notifier.check()

        assertEquals(emptyList<Any>(), shown())
    }
}
