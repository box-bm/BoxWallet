package com.boxdev.boxwallet.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.boxdev.boxwallet.R
import com.boxdev.boxwallet.data.datastore.UserPreferences
import com.boxdev.boxwallet.data.repository.BudgetRepository
import com.boxdev.boxwallet.domain.model.BudgetAlert
import com.boxdev.boxwallet.domain.model.LIMIT_PERCENT
import com.boxdev.boxwallet.util.CurrencyFormatter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Notifies when a budget nears or reaches its limit. [BudgetRepository.claimAlerts] marks a notice before
 * it is shown, so none repeats; with the app's notifications off it is marked and never shown.
 */
@Singleton
class BudgetNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val budgets: BudgetRepository,
    private val prefs: UserPreferences,
) {
    /** Checks after every change that can move a budget, for as long as the app lives. */
    suspend fun watch() {
        budgets.observeCurrentMonth()
            .catch { Log.e(TAG, "Watching the budgets failed", it) }
            .conflate()
            .collect { check() }
    }

    suspend fun check() {
        try {
            val alerts = budgets.claimAlerts()
            if (alerts.isEmpty()) return
            val manager = NotificationManagerCompat.from(context)
            if (!manager.areNotificationsEnabled()) return
            val formatter = CurrencyFormatter(prefs.mainCurrency.first())
            alerts.forEach { show(it, formatter) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Checking the budgets failed", e)
        }
    }

    private fun show(alert: BudgetAlert, formatter: CurrencyFormatter) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.budget_channel_name), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = context.getString(R.string.budget_channel_description) },
        )
        val progress = alert.progress
        val limit = progress.limitMinor ?: return
        val reached = alert.threshold >= LIMIT_PERCENT
        val over = progress.spentMinor - limit
        val text = when {
            reached && over > 0 -> context.getString(R.string.budget_alert_over_text, formatter.formatMain(over), formatter.formatMain(limit))
            reached -> context.getString(R.string.budget_alert_reached_text, formatter.formatMain(limit))
            else -> context.getString(R.string.budget_alert_near_text, formatter.formatMain(progress.spentMinor), formatter.formatMain(limit))
        }
        val title = context.getString(
            if (reached) R.string.budget_alert_reached_title else R.string.budget_alert_near_title,
            progress.budget.name,
        )
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        // The tag keeps the ids apart from the reminders', which are movement ids.
        manager.notify(CHANNEL_ID, progress.budget.id.toInt(), notification)
    }

    companion object {
        const val CHANNEL_ID = "budget_alerts"
        private const val TAG = "BudgetNotifier"
    }
}
