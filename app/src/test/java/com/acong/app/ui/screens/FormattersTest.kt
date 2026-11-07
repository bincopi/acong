package com.acong.app.ui.screens

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FormattersTest {
    @Test
    fun `amount parser keeps exact cents`() {
        assertEquals(123_456L, parseAmountToCents("1,234.56"))
        assertEquals(1_000L, parseAmountToCents("¥10"))
        assertEquals(1L, parseAmountToCents("0.01"))
    }

    @Test
    fun `amount parser rejects invalid precision and negative values by default`() {
        assertNull(parseAmountToCents("1.001"))
        assertNull(parseAmountToCents("-1.00"))
        assertEquals(-100L, parseAmountToCents("-1.00", allowNegative = true))
    }

    @Test
    fun `amount parser only strips commas when they form thousands groups`() {
        // 合法千分位
        assertEquals(1_234_567_890L, parseAmountToCents("12,345,678.90"))
        assertEquals(123_400L, parseAmountToCents("1,234"))
        // 逗号当小数点（部分输入法的 Decimal 键盘）：必须拒绝，不能放大 10 倍
        assertNull(parseAmountToCents("0,5"))
        assertNull(parseAmountToCents("12,5"))
        assertNull(parseAmountToCents("1,2"))
        // 分组位数不对
        assertNull(parseAmountToCents("12,34"))
    }

    @Test
    fun `amount parser accepts full width yuan sign`() {
        assertEquals(1_500L, parseAmountToCents("￥15"))
        assertEquals(1_500L, parseAmountToCents("¥15"))
    }

    @Test
    fun `date picker conversion round trips the same local date`() {
        val source = Instant.parse("2026-10-21T04:30:00Z").toEpochMilli()

        val restored = fromDatePickerMillis(toDatePickerMillis(source))

        val expectedDate = Instant.ofEpochMilli(source)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val restoredDate = Instant.ofEpochMilli(restored)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        assertEquals(expectedDate, restoredDate)
        assertNotNull(formatEntryDate(restored))
    }
}
