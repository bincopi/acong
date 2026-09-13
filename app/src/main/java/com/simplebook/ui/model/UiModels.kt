package com.simplebook.ui.model

enum class RecordType {
    EXPENSE,
    INCOME;

    val label: String
        get() = when (this) {
            EXPENSE -> "支出"
            INCOME -> "收入"
        }

    val storageName: String
        get() = when (this) {
            EXPENSE -> "EXPENSE"
            INCOME -> "INCOME"
        }

    companion object {
        fun fromStorageName(value: String): RecordType =
            if (value == INCOME.storageName) INCOME else EXPENSE
    }
}

data class UiEntry(
    val id: Long,
    val type: RecordType,
    val amountText: String,
    val category: String,
    val note: String = "",
    val timestamp: Long = 0L
)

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

data class DayExpenseStat(
    val day: Int,
    val amountCents: Long
)
