package com.simplebook.data

data class RecordEntity(
    val id: Long = 0L,
    val accountId: Long = 0L,
    val destinationAccountId: Long = 0L,
    val type: String,
    val amountCents: Long,
    val category: String,
    val note: String,
    val occurredAt: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

object RecordKinds {
    const val EXPENSE = "EXPENSE"
    const val INCOME = "INCOME"
    const val TRANSFER = "TRANSFER"
    const val BALANCE_ADJUSTMENT = "BALANCE_ADJUSTMENT"
}

/** 一条流水对指定账户余额的影响；账户维度余额计算都从这里出发。 */
fun RecordEntity.balanceDeltaFor(accountId: Long): Long = when (type) {
    RecordKinds.INCOME ->
        if (this.accountId == accountId) amountCents else 0L
    RecordKinds.EXPENSE ->
        if (this.accountId == accountId) -amountCents else 0L
    RecordKinds.TRANSFER -> when (accountId) {
        this.accountId -> -amountCents
        destinationAccountId -> amountCents
        else -> 0L
    }
    RecordKinds.BALANCE_ADJUSTMENT ->
        if (this.accountId == accountId) amountCents else 0L
    else -> 0L
}

/** 一次遍历汇总全部账户余额，避免每个账户都完整扫描一遍流水。 */
fun calculateAccountBalances(
    accounts: List<AccountEntity>,
    records: List<RecordEntity>
): Map<Long, Long> {
    val balances = accounts.associate { it.id to it.initialBalanceCents }.toMutableMap()

    fun add(accountId: Long, deltaCents: Long) {
        if (accountId in balances) {
            balances[accountId] = balances.getValue(accountId) + deltaCents
        }
    }

    records.forEach { record ->
        when (record.type) {
            RecordKinds.INCOME,
            RecordKinds.EXPENSE,
            RecordKinds.BALANCE_ADJUSTMENT ->
                add(record.accountId, record.balanceDeltaFor(record.accountId))
            RecordKinds.TRANSFER -> {
                add(record.accountId, -record.amountCents)
                add(record.destinationAccountId, record.amountCents)
            }
        }
    }
    return balances
}

data class AccountEntity(
    val id: Long = 0L,
    val name: String,
    val type: String = AccountType.BANK_CARD.storageName,
    val initialBalanceCents: Long,
    val sortOrder: Int = 0
)

enum class AccountType(val storageName: String, val label: String) {
    BANK_CARD("BANK_CARD", "银行卡"),
    CASH("CASH", "现金"),
    WECHAT("WECHAT", "微信"),
    ALIPAY("ALIPAY", "支付宝");

    companion object {
        fun fromStorageName(value: String): AccountType =
            entries.firstOrNull { it.storageName == value } ?: BANK_CARD
    }
}

data class CategoryEntity(
    val id: Long = 0L,
    val type: String,
    val name: String,
    val sortOrder: Int = 0,
    val isSystem: Boolean = false
)

data class ImportSummary(
    val recordCount: Int,
    val categoryCount: Int,
    val accountCount: Int
)

sealed interface ImportOutcome {
    data class Success(val summary: ImportSummary) : ImportOutcome
    data class Failure(val message: String) : ImportOutcome
}
