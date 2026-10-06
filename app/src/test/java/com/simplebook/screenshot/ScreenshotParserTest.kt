package com.simplebook.screenshot

import com.simplebook.ui.model.RecordType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotParserTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val now: Long = LocalDate.of(2026, 9, 20).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun line(text: String, top: Int, left: Int = 0) =
        OcrLine(text = text, left = left, top = top, right = left + 400, bottom = top + 60)

    @Test
    fun wechatPaymentSingleTransaction() {
        val result = ScreenshotParser.parse(
            listOf(
                line("微信支付", 0),
                line("支付成功", 120),
                line("¥17.00", 240, 400),
                line("肯德基(万达广场店)", 400),
                line("付款方式 零钱", 520),
                line("2026-09-12 12:30:15", 640)
            ),
            now = now,
            zone = zone
        )

        assertEquals(1, result.candidates.size)
        val c = result.candidates.first()
        assertEquals(RecordType.EXPENSE, c.type)
        assertEquals(1700L, c.amountCents)
        assertEquals("餐饮", c.category)
        assertTrue("商户名应识别到肯德基，实际：${c.note}", c.note.contains("肯德基"))
        assertEquals(
            LocalDateTime.of(2026, 9, 12, 12, 30, 15),
            Instant.ofEpochMilli(c.occurredAt).atZone(zone).toLocalDateTime()
        )
    }

    @Test
    fun billListWithDateHeaders() {
        val result = ScreenshotParser.parse(
            listOf(
                line("微信支付账单", 0),
                line("9月12日", 100),
                line("肯德基(万达广场店)", 200),
                line("12:30", 200, 700),
                line("-17.00", 200, 900),
                line("滴滴出行", 300),
                line("08:15", 300, 700),
                line("-24.50", 300, 900),
                line("9月11日", 400),
                line("张三 转账", 500),
                line("18:20", 500, 700),
                line("+100.00", 500, 900)
            ),
            now = now,
            zone = zone
        )

        assertEquals(3, result.candidates.size)

        val kfc = result.candidates[0]
        assertEquals(1700L, kfc.amountCents)
        assertEquals(RecordType.EXPENSE, kfc.type)
        assertEquals("餐饮", kfc.category)
        assertEquals(
            LocalDateTime.of(2026, 9, 12, 12, 30),
            Instant.ofEpochMilli(kfc.occurredAt).atZone(zone).toLocalDateTime()
        )

        val didi = result.candidates[1]
        assertEquals(2450L, didi.amountCents)
        assertEquals("交通", didi.category)
        assertEquals(
            LocalDateTime.of(2026, 9, 12, 8, 15),
            Instant.ofEpochMilli(didi.occurredAt).atZone(zone).toLocalDateTime()
        )

        val transfer = result.candidates[2]
        assertEquals(10000L, transfer.amountCents)
        assertEquals(RecordType.INCOME, transfer.type)
        assertTrue("备注应包含张三，实际：${transfer.note}", transfer.note.contains("张三"))
        assertEquals(
            LocalDateTime.of(2026, 9, 11, 18, 20),
            Instant.ofEpochMilli(transfer.occurredAt).atZone(zone).toLocalDateTime()
        )
    }

    @Test
    fun alipayListWithRefund() {
        val result = ScreenshotParser.parse(
            listOf(
                line("账单详情", 0),
                line("2026年9月", 100),
                line("美团外卖", 200),
                line("09-05 19:30", 200, 600),
                line("-32.50", 200, 950),
                line("星巴克", 300),
                line("09-05 12:00", 300, 600),
                line("-38.00", 300, 950),
                line("退款", 400),
                line("09-03 09:10", 400, 600),
                line("+19.90", 400, 950)
            ),
            now = now,
            zone = zone
        )

        assertEquals(3, result.candidates.size)
        assertEquals(3250L, result.candidates[0].amountCents)
        assertEquals("餐饮", result.candidates[0].category)
        assertEquals(3800L, result.candidates[1].amountCents)
        assertEquals("餐饮", result.candidates[1].category)
        assertEquals(RecordType.INCOME, result.candidates[2].type)
        assertEquals(1990L, result.candidates[2].amountCents)
        assertEquals(
            LocalDateTime.of(2026, 9, 5, 19, 30),
            Instant.ofEpochMilli(result.candidates[0].occurredAt).atZone(zone).toLocalDateTime()
        )
    }

    @Test
    fun balanceAndOrderNumberAreIgnored() {
        val result = ScreenshotParser.parse(
            listOf(
                line("账单详情", 0),
                line("当前余额 ¥1,000.00", 100),
                line("订单号 202609120012345678", 200),
                line("云支付 肯德基", 300),
                line("¥17.00", 300, 600),
                line("2026-09-12 12:30:15", 400)
            ),
            now = now,
            zone = zone
        )

        assertEquals(1, result.candidates.size)
        val c = result.candidates.first()
        assertEquals(1700L, c.amountCents)
        assertEquals("餐饮", c.category)
        assertEquals(
            LocalDateTime.of(2026, 9, 12, 12, 30, 15),
            Instant.ofEpochMilli(c.occurredAt).atZone(zone).toLocalDateTime()
        )
    }

    @Test
    fun incomingTransfer() {
        val result = ScreenshotParser.parse(
            listOf(
                line("转账", 0),
                line("收款成功", 120),
                line("+¥100.00", 240, 300),
                line("来自 张三", 400, 300),
                line("2026-09-11 09:05:00", 520, 300)
            ),
            now = now,
            zone = zone
        )

        assertEquals(1, result.candidates.size)
        val c = result.candidates.first()
        assertEquals(RecordType.INCOME, c.type)
        assertEquals(10000L, c.amountCents)
        assertTrue("备注应包含张三，实际：${c.note}", c.note.contains("张三"))
    }

    @Test
    fun monthDayInTheFutureFallsBackToLastYear() {
        val result = ScreenshotParser.parse(
            listOf(
                line("12月31日", 0),
                line("餐饮 12:00 -10.00", 120)
            ),
            now = now,
            zone = zone
        )

        assertEquals(1, result.candidates.size)
        assertEquals(
            2025,
            Instant.ofEpochMilli(result.candidates.first().occurredAt).atZone(zone).year
        )
    }

    @Test
    fun textWithoutAmountProducesHint() {
        val result = ScreenshotParser.parse(
            listOf(line("今天天气不错", 0)),
            now = now,
            zone = zone
        )

        assertEquals(0, result.candidates.size)
        assertTrue("没有金额时应该给出提示", result.hint != null)
    }

    /**
     * OCR 实测踩到的坑：ML Kit 中文模型把「¥17.00」读成了「¥到7.00」，
     * 金额符号后面夹了个汉字，不能因此整条丢掉（金额本身只能人工核对）。
     */
    @Test
    fun amountWithStrayCharacterAfterSymbolIsRecognized() {
        val result = ScreenshotParser.parse(
            listOf(
                line("微信支付", 0),
                line("支付成功", 100),
                line("¥到7.00", 200),
                line("肯德基(万达广场店)", 300),
                line("2026-09-12 12:30:15", 400)
            ),
            now = now,
            zone = zone
        )

        assertEquals(1, result.candidates.size)
        val c = result.candidates.first()
        assertEquals(RecordType.EXPENSE, c.type)
        assertEquals(700L, c.amountCents)
        assertEquals("餐饮", c.category)
        assertTrue("备注应包含肯德基，实际：${c.note}", c.note.contains("肯德基"))
    }

    @Test
    fun bareAmountAfterNonSpaceCharacterIsRecognized() {
        val result = ScreenshotParser.parse(
            listOf(line("到7.00 肯德基", 0)),
            now = now,
            zone = zone
        )

        assertEquals(1, result.candidates.size)
        assertEquals(700L, result.candidates.first().amountCents)
    }

    /** 放宽金额边界后，日期时间不能被误当成金额 */
    @Test
    fun dateAndTimeAreNotTreatedAsAmount() {
        val result = ScreenshotParser.parse(
            listOf(line("2026-09-12 12:30:15", 0), line("09-12 08:15", 100)),
            now = now,
            zone = zone
        )

        assertEquals(0, result.candidates.size)
    }
}
