package com.simplebook.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountBalanceTest {
    private val card = AccountEntity(
        id = 1L,
        name = "工资卡",
        type = AccountType.BANK_CARD.storageName,
        initialBalanceCents = 10_000L
    )
    private val wallet = AccountEntity(
        id = 2L,
        name = "微信零钱",
        type = AccountType.WECHAT.storageName,
        initialBalanceCents = 2_000L
    )

    @Test
    fun `income expense and adjustment affect only their account`() {
        val records = listOf(
            record(accountId = 1L, type = RecordKinds.INCOME, amountCents = 5_000L),
            record(accountId = 1L, type = RecordKinds.EXPENSE, amountCents = 1_200L),
            record(accountId = 1L, type = RecordKinds.BALANCE_ADJUSTMENT, amountCents = -300L),
            record(accountId = 2L, type = RecordKinds.EXPENSE, amountCents = 500L)
        )

        val balances = calculateAccountBalances(listOf(card, wallet), records)

        assertEquals(13_500L, balances.getValue(1L))
        assertEquals(1_500L, balances.getValue(2L))
    }

    @Test
    fun `transfer subtracts from source and adds to destination`() {
        val transfer = RecordEntity(
            accountId = 1L,
            destinationAccountId = 2L,
            type = RecordKinds.TRANSFER,
            amountCents = 3_000L,
            category = "转账",
            note = "",
            occurredAt = 1L
        )

        val balances = calculateAccountBalances(listOf(card, wallet), listOf(transfer))

        assertEquals(7_000L, balances.getValue(1L))
        assertEquals(5_000L, balances.getValue(2L))
    }

    @Test
    fun `balance delta reports each side of a transfer`() {
        val transfer = RecordEntity(
            accountId = 1L,
            destinationAccountId = 2L,
            type = RecordKinds.TRANSFER,
            amountCents = 3_000L,
            category = "转账",
            note = "",
            occurredAt = 1L
        )

        assertEquals(-3_000L, transfer.balanceDeltaFor(1L))
        assertEquals(3_000L, transfer.balanceDeltaFor(2L))
        assertEquals(0L, transfer.balanceDeltaFor(99L))
    }

    @Test
    fun `v071 calibration restores the balance entered by the user`() {
        val enteredCurrentBalance = 20_622_622L
        val historicalEffect = -881_487L
        val migrated = card.copy(initialBalanceCents = enteredCurrentBalance)
        val records = listOf(
            record(
                accountId = 1L,
                type = RecordKinds.EXPENSE,
                amountCents = -historicalEffect
            ),
            record(
                accountId = 1L,
                type = RecordKinds.BALANCE_ADJUSTMENT,
                amountCents = -historicalEffect
            )
        )

        val balance = calculateAccountBalances(listOf(migrated), records).getValue(1L)

        assertEquals(enteredCurrentBalance, balance)
    }

    @Test
    fun `records for unknown accounts are ignored`() {
        val balances = calculateAccountBalances(
            listOf(card),
            listOf(record(accountId = 99L, type = RecordKinds.INCOME, amountCents = 500L))
        )

        assertEquals(mapOf(1L to 10_000L), balances)
    }

    private fun record(
        accountId: Long,
        type: String,
        amountCents: Long
    ) = RecordEntity(
        accountId = accountId,
        type = type,
        amountCents = amountCents,
        category = "测试",
        note = "",
        occurredAt = 1L
    )
}
