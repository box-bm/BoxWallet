package com.boxdev.boxwallet.domain.model

import com.boxdev.boxwallet.data.local.entity.AccountEntity
import com.boxdev.boxwallet.data.local.entity.BudgetAlertEntity
import com.boxdev.boxwallet.data.local.entity.BudgetCategoryEntity
import com.boxdev.boxwallet.data.local.entity.BudgetEntity
import com.boxdev.boxwallet.data.local.entity.BudgetMonthEntity
import com.boxdev.boxwallet.data.local.entity.CategoryEntity
import com.boxdev.boxwallet.data.local.entity.InstallmentPlanEntity
import com.boxdev.boxwallet.data.local.entity.LoanEntity
import com.boxdev.boxwallet.data.local.entity.TransactionEntity

/**
 * Backup file contents (spec 6.3), written in [CURRENT_VERSION]. Files from [OLDEST_READABLE_VERSION] on can
 * be restored; any other is refused (7 added the category color, 8 the budgets). Exchange rates are not backed up; they are downloaded again.
 */
data class BackupData(
    val version: Int = CURRENT_VERSION,
    val createdAt: Long = System.currentTimeMillis(),
    /** Main currency the stored main-currency amounts (`amountMinor`) are expressed in. */
    val mainCurrencyCode: String,
    val accounts: List<AccountEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val installmentPlans: List<InstallmentPlanEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val budgetCategories: List<BudgetCategoryEntity> = emptyList(),
    val budgetMonths: List<BudgetMonthEntity> = emptyList(),
    val budgetAlerts: List<BudgetAlertEntity> = emptyList(),
    /** The account new movements default to. */
    val defaultAccountId: Long? = null,
    /** The category new movements are pre-selected with, if any. */
    val defaultCategoryId: Long? = null,
) {
    companion object {
        const val CURRENT_VERSION = 8
        const val OLDEST_READABLE_VERSION = 7
    }
}
