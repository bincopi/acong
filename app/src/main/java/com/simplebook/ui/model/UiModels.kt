package com.simplebook.ui.model

import com.simplebook.data.AccountType

enum class RecordType {
    EXPENSE,
    INCOME,
    TRANSFER,
    BALANCE_ADJUSTMENT;

    val label: String
        get() = when (this) {
            EXPENSE -> "支出"
            INCOME -> "收入"
            TRANSFER -> "转账"
            BALANCE_ADJUSTMENT -> "余额调整"
        }

    val storageName: String
        get() = when (this) {
            EXPENSE -> "EXPENSE"
            INCOME -> "INCOME"
            TRANSFER -> "TRANSFER"
            BALANCE_ADJUSTMENT -> "BALANCE_ADJUSTMENT"
        }

    companion object {
        fun fromStorageName(value: String): RecordType =
            entries.firstOrNull { it.storageName == value } ?: EXPENSE
    }
}

data class UiEntry(
    val id: Long,
    val accountId: Long,
    val destinationAccountId: Long = 0L,
    val type: RecordType,
    val amountCents: Long,
    val amountText: String,
    val category: String,
    val note: String = "",
    val timestamp: Long = 0L,
    val accountName: String = "",
    val destinationAccountName: String = ""
)

data class AccountUiItem(
    val id: Long,
    val name: String,
    val type: AccountType,
    val balanceText: String,
    val recordCount: Int
) {
    val displayName: String
        get() = if (name.startsWith(type.label)) name else "${type.label} · $name"
}

data class DayGroup(
    val dateTitle: String,
    val dateSubtitle: String = "",
    val entries: List<UiEntry>
)

data class CategoryStat(
    val name: String,
    val amountText: String,
    /** 真实占比 0f..1f，用于画饼图，避免整数百分比造成的累计误差 */
    val fraction: Float,
    /** 仅用于显示的整数百分比 */
    val percent: Int
)

data class CategoryItem(
    val id: Long,
    val name: String,
    val isSystem: Boolean
)
