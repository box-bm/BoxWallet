package com.boxdev.boxwallet.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.boxdev.boxwallet.domain.money.RateSource
import com.google.gson.annotations.SerializedName
import java.math.BigDecimal

/**
 * A credit-card purchase split into installments (visacuotas). Each installment is a
 * [TransactionEntity] that points here; deleting the plan deletes them all.
 * The purchase converts to the account currency once: [accountRate] applies to every installment.
 *
 * The alternate names are the ones v1.0.0 (build 21) wrote in its backups, where R8 had renamed these fields.
 */
@Entity(
    tableName = "installment_plans",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("accountId"), Index("categoryId")],
)
data class InstallmentPlanEntity(
    @PrimaryKey(autoGenerate = true)
    @SerializedName(value = "id", alternate = ["a"])
    val id: Long = 0,
    @SerializedName(value = "accountId", alternate = ["b"])
    val accountId: Long,
    @SerializedName(value = "description", alternate = ["c"])
    val description: String,
    @SerializedName(value = "categoryId", alternate = ["d"])
    val categoryId: Long? = null,
    /** The purchase's original currency (ISO 4217) and amount in minor units. */
    @SerializedName(value = "currencyCode", alternate = ["e"])
    val currencyCode: String,
    @SerializedName(value = "originalMinor", alternate = ["f"])
    val originalMinor: Long,
    /** The purchase amount in the account's currency. */
    @SerializedName(value = "accountTotalMinor", alternate = ["g"])
    val accountTotalMinor: Long,
    @SerializedName(value = "accountRate", alternate = ["h"])
    val accountRate: BigDecimal,
    @SerializedName(value = "accountRateSource", alternate = ["i"])
    val accountRateSource: RateSource,
    @SerializedName(value = "installments", alternate = ["j"])
    val installments: Int,
    /** Local wall-clock time stored as if it were UTC, like `transactions.date`. */
    @SerializedName(value = "purchaseDate", alternate = ["k"])
    val purchaseDate: Long,
)
