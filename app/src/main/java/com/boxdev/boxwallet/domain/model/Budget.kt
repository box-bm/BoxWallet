package com.boxdev.boxwallet.domain.model

import com.boxdev.boxwallet.data.local.entity.BudgetEntity
import java.time.YearMonth

/** Only monthly for now; stored so other periods can be added. */
enum class BudgetPeriod { MONTHLY }

/** Under 80% of the limit, from 80% on, and from 100% on. */
enum class BudgetState { OK, NEAR, EXCEEDED }

data class Budget(
    val id: Long = 0,
    val name: String,
    val icon: String,
    val color: AccountColor,
    /** Counts every expense, whatever its category; [categoryIds] is empty. */
    val isGlobal: Boolean,
    val period: BudgetPeriod = BudgetPeriod.MONTHLY,
    val notificationsEnabled: Boolean,
    val isArchived: Boolean = false,
    /** The month it was created in; it has no limit before. */
    val startMonth: YearMonth,
    val categoryIds: Set<Long>,
)

fun BudgetEntity.toDomain(categoryIds: Set<Long>): Budget = Budget(
    id = id,
    name = name,
    icon = icon,
    color = AccountColor.fromKey(color),
    isGlobal = isGlobal,
    period = BudgetPeriod.entries.firstOrNull { it.name == periodType } ?: BudgetPeriod.MONTHLY,
    notificationsEnabled = notificationsEnabled,
    isArchived = isArchived,
    startMonth = YearMonth.parse(startMonth),
    categoryIds = categoryIds,
)
