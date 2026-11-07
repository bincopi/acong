package com.simplebook.ui.model

import com.simplebook.data.AccountType
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountUiItemTest {
    @Test
    fun `display name avoids repeating the account type`() {
        val wechat = account(name = "微信零钱", type = AccountType.WECHAT)
        val card = account(name = "建设银行", type = AccountType.BANK_CARD)

        assertEquals("微信零钱", wechat.displayName)
        assertEquals("银行卡 · 建设银行", card.displayName)
    }

    private fun account(name: String, type: AccountType) = AccountUiItem(
        id = 1L,
        name = name,
        type = type,
        balanceText = "0.00",
        recordCount = 0
    )
}
