package com.simplebook.screenshot

import com.simplebook.ui.model.RecordType
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * 把 OCR 出来的文字行解析成记账候选。
 *
 * 覆盖两类截图：
 *  1. 单笔详情页（微信/支付宝的「支付成功」「账单详情」「转账」），通常只有一笔；
 *  2. 账单列表（月账单、银行卡流水），一张图里多笔、可能跨天。
 *
 * 这里只负责「尽量靠谱地猜」，最终一定先给用户确认页，所以宁可多猜也不要漏。
 */
object ScreenshotParser {

    val DEFAULT_EXPENSE_CATEGORIES = listOf("餐饮", "交通", "购物", "居住", "娱乐", "医疗", "教育", "其他")
    val DEFAULT_INCOME_CATEGORIES = listOf("工资", "奖金", "理财", "红包", "其他")

    // ---------------- 正则 ----------------

    /** 带 ¥/￥ 的金额，允许前面带 -/+ */
    /**
     * 带 ¥/￥ 的金额。中间允许夹 1~2 个杂字：
     * OCR 有时会把「¥17.00」读成「¥到7.00」，不能因此整条丢掉。
     */
    private val MONEY_WITH_SYMBOL = Regex(
        """[-+]?\s*[¥￥]\s*[^\d\s]{0,2}\s*(\d{1,3}(?:,\d{3})*(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)"""
    )

    /** 带明确正负号的金额，例如「-17.00」「+100.00」 */
    private val MONEY_WITH_SIGN =
        Regex("""(?<![\d.,])([-+])\s*(\d{1,3}(?:,\d{3})*(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)""")

    /** 光秃秃的两位小数金额，例如「17.00」 */
    private val MONEY_BARE =
        Regex("""(?<![\d.,])(\d{1,3}(?:,\d{3})*\.\d{2})(?![\d.])""")

    /** 2026-09-12 / 2026年9月12日 / 2026.09.12 */
    private val DATE_FULL = Regex("""(\d{4})\s*[-/年.]\s*(\d{1,2})\s*[-/月.]\s*(\d{1,2})\s*日?""")

    /** 9月12日 / 09-12 / 9/12（不认 17.00 这种小数） */
    private val DATE_MONTH_DAY = Regex("""(?<![\d:：.])(\d{1,2})\s*[-/月]\s*(\d{1,2})\s*日?(?![\d:：.])""")

    /** 12:30 / 12:30:15 */
    private val TIME_HHMM = Regex("""(?<![\d:：])(\d{1,2})[:：](\d{2})(?:[:：](\d{2}))?(?![\d])""")

    // ---------------- 关键词 ----------------

    private val EXPENSE_WORDS = listOf(
        "支付成功", "已支付", "付款成功", "已付款", "支出", "付款", "转出", "扣款",
        "消费", "实付", "还款", "充值", "缴费", "下单", "转账给"
    )
    private val INCOME_WORDS = listOf(
        "收款", "已收款", "收入", "退款", "转入", "红包", "工资", "奖金",
        "利息", "到账", "返现", "退款成功"
    )

    /** 这些行不该被当成商户名 */
    private val NOISE_WORDS = listOf(
        "账单", "明细", "全部", "收付款", "支付方式", "零钱", "余额", "银行卡",
        "订单号", "交易单号", "商户单号", "交易时间", "创建时间", "付款时间", "支付时间",
        "商品说明", "当前状态", "交易状态", "查看更多", "加载更多", "页面到底了",
        "微信支付", "支付宝", "云闪付", "账单详情", "交易记录", "累计", "统计",
        "筛选", "搜索", "我知道了", "常见问题", "联系客服", "投诉", "支付成功",
        "交易成功", "已到账", "收款成功", "查看", "收起", "展开", "订单", "商家",
        "付款方", "收款方", "对方", "备注", "状态", "时间", "金额", "类型", "收入", "支出"
    )

    /** 带这些字样的金额行不是一笔账（余额、优惠、合计……），直接跳过 */
    private val SKIP_AMOUNT_WORDS = listOf(
        "余额", "剩余", "可用", "额度", "累计", "合计", "总额", "小计",
        "优惠", "折扣", "立减", "已省", "待还", "利率", "账单日", "零钱通", "总资产"
    )

    private val EXPENSE_CATEGORY_KEYWORDS = listOf(
        "餐饮" to listOf(
            "餐", "饭", "面", "粉", "火锅", "烧烤", "咖啡", "奶茶", "茶", "肯德基", "麦当劳",
            "星巴克", "瑞幸", "蜜雪", "华莱士", "汉堡", "披萨", "美团", "饿了么", "外卖",
            "食堂", "小吃", "蛋糕", "烘焙", "快餐", "酒楼", "饭店", "早", "午", "晚", "零食", "水果"
        ),
        "交通" to listOf(
            "滴滴", "出行", "打车", "出租车", "地铁", "公交", "加油", "石油", "石化", "能源",
            "停车", "高速", "etc", "铁路", "12306", "航空", "机票", "火车", "单车", "哈啰",
            "青桔", "充电桩", "洗车", "违章", "车费", "车票"
        ),
        "购物" to listOf(
            "淘宝", "天猫", "京东", "拼多多", "唯品会", "超市", "便利", "商场", "优衣库",
            "服饰", "服装", "鞋", "数码", "苹果", "小米", "华为", "名创", "山姆", "盒马",
            "沃尔玛", "网购", "闲鱼", "得物", "苏宁", "国美", "专卖店", "旗舰店", "商城"
        ),
        "居住" to listOf(
            "房租", "租金", "物业", "水费", "电费", "燃气", "天然气", "暖气", "供暖",
            "宽带", "话费", "通讯", "中介", "家政", "维修", "装修", "房东", "网费"
        ),
        "娱乐" to listOf(
            "电影", "影院", "游戏", "steam", "ktv", "唱歌", "酒吧", "视频", "会员",
            "腾讯视频", "爱奇艺", "优酷", "哔哩", "b站", "音乐", "网易云", "剧本杀", "密室",
            "演出", "门票", "景区", "旅游", "酒店", "携程", "民宿", "按摩", "足疗", "spa", "健身"
        ),
        "医疗" to listOf(
            "医院", "药", "诊所", "门诊", "挂号", "体检", "口腔", "牙", "眼科", "医疗", "医保", "疫苗"
        ),
        "教育" to listOf(
            "学费", "培训", "课程", "书店", "图书", "文具", "学校", "网课", "得到", "考",
            "教育", "辅导", "知识", "读书"
        )
    )

    private val INCOME_CATEGORY_KEYWORDS = listOf(
        "工资" to listOf("工资", "薪", "代发", "月薪"),
        "奖金" to listOf("奖", "绩效", "年终", "提成"),
        "理财" to listOf("利息", "收益", "基金", "股票", "理财", "分红", "余额宝", "债券", "定期"),
        "红包" to listOf("红包", "礼", "返现", "返利")
    )

    // ---------------- 主入口 ----------------

    fun parse(
        lines: List<OcrLine>,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
        expenseCategories: List<String> = DEFAULT_EXPENSE_CATEGORIES,
        incomeCategories: List<String> = DEFAULT_INCOME_CATEGORIES
    ): ParseResult {
        val validLines = lines.filter { it.text.isNotBlank() }
        val rawText = validLines.joinToString("\n") { it.text.trim() }.trim()
        if (validLines.isEmpty()) {
            return ParseResult(emptyList(), rawText, "这张图里没有识别到文字")
        }

        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val rows = groupIntoRows(validLines)
        val amountRowCount = rows.count { findAmount(it.joinToString(" ") { l -> l.text }) != null }
        // 整屏只有一笔时，需要往金额下面找商户名（微信/支付宝的详情页就是这么排的）
        val singleTransaction = amountRowCount == 1

        // 详情页里「交易时间」往往排在金额下面，这里先扫一遍整屏的日期/时间做兜底
        val screenDate = rows.asSequence()
            .map { row -> row.joinToString(" ") { it.text } }
            .mapNotNull { extractDate(it, today) }
            .firstOrNull()
        val screenTime = rows.asSequence()
            .filter { row ->
                val text = row.joinToString(" ") { it.text }
                findAmount(text) == null
            }
            .mapNotNull { row -> extractTime(row.joinToString(" ") { it.text }) }
            .firstOrNull()

        val screenExpenseScore = EXPENSE_WORDS.count { rawText.contains(it) }
        val screenIncomeScore = INCOME_WORDS.count { rawText.contains(it) }

        val candidates = mutableListOf<ImportCandidate>()
        var dateContext: LocalDate? = null
        var lastName: String? = null
        var nextId = 0L

        rows.forEachIndexed { index, rowLines ->
            val rowText = rowLines.joinToString(" ") { it.text }.trim()
            if (rowText.isEmpty()) return@forEachIndexed

            val explicitDate = extractDate(rowText, today)
            if (explicitDate != null) dateContext = explicitDate

            val amount = findAmount(rowText)
            if (amount != null && SKIP_AMOUNT_WORDS.any { rowText.contains(it) }) {
                return@forEachIndexed
            }
            if (amount == null) {
                // 不是金额行：可能是日期分组标题，也可能是下一行的商户名
                val cleaned = cleanName(rowText)
                if (cleaned.isNotBlank() && explicitDate == null) lastName = cleaned
                return@forEachIndexed
            }

            val time = extractTime(rowText)
            val baseDate = explicitDate ?: dateContext ?: today
            val occurredAt = when {
                explicitDate != null && time != null -> LocalDateTime.of(baseDate, time)
                explicitDate != null -> LocalDateTime.of(baseDate, LocalTime.of(12, 0))
                time != null -> LocalDateTime.of(baseDate, time)
                dateContext != null -> LocalDateTime.of(baseDate, LocalTime.of(12, 0))
                screenDate != null -> LocalDateTime.of(screenDate, screenTime ?: LocalTime.of(12, 0))
                else -> Instant.ofEpochMilli(now).atZone(zone).toLocalDateTime()
            }.atZone(zone).toInstant().toEpochMilli()

            val type = when {
                amount.negative -> RecordType.EXPENSE
                amount.plus -> RecordType.INCOME
                containsAny(rowText, INCOME_WORDS) -> RecordType.INCOME
                containsAny(rowText, EXPENSE_WORDS) -> RecordType.EXPENSE
                screenIncomeScore > screenExpenseScore -> RecordType.INCOME
                else -> RecordType.EXPENSE
            }

            var merchant = extractName(rowText, amount)
            if (merchant.isBlank()) {
                merchant = lastName.orEmpty()
            }
            if (merchant.isBlank() && singleTransaction) {
                merchant = lookAheadName(rows, index)
            }
            lastName = null

            val category = if (type == RecordType.INCOME) {
                guessIncomeCategory(merchant, incomeCategories)
            } else {
                guessExpenseCategory(merchant, expenseCategories)
            }

            // 同一笔被 OCR 拆成多行识别时，去掉重复
            val duplicated = candidates.any {
                it.type == type &&
                    it.amountCents == amount.cents &&
                    kotlin.math.abs(it.occurredAt - occurredAt) <= 60_000L
            }
            if (duplicated) return@forEachIndexed

            nextId += 1
            candidates += ImportCandidate(
                id = nextId,
                type = type,
                amountCents = amount.cents,
                category = category,
                note = merchant,
                occurredAt = occurredAt,
                evidence = rowText
            )
        }

        val missingName = candidates.count { it.note.isBlank() }
        val hint = when {
            candidates.isEmpty() ->
                "没从这张图里认出金额。可以手动记一笔，或者把这张截图发我看看，我把规则补上。"
            missingName > 0 ->
                "有 $missingName 条没识别到商户，确认页里可以自己补。"
            else -> null
        }
        return ParseResult(candidates, rawText, hint)
    }

    // ---------------- 版面切分 ----------------

    /** 把文字行按纵向位置合并成「视觉行」，同一行内按横向排序 */
    private fun groupIntoRows(lines: List<OcrLine>): List<List<OcrLine>> {
        val sorted = lines.sortedWith(compareBy({ it.centerY }, { it.left }))
        val rows = mutableListOf<MutableList<OcrLine>>()
        var current = mutableListOf<OcrLine>()
        var centerY = 0
        var tolerance = 8

        sorted.forEach { line ->
            if (current.isEmpty()) {
                current = mutableListOf(line)
                centerY = line.centerY
                tolerance = (line.height * 0.6f).toInt().coerceAtLeast(8)
            } else if (kotlin.math.abs(line.centerY - centerY) <= tolerance) {
                current += line
                centerY = (centerY * (current.size - 1) + line.centerY) / current.size
                tolerance = maxOf(tolerance, (line.height * 0.6f).toInt().coerceAtLeast(8))
            } else {
                rows += current
                current = mutableListOf(line)
                centerY = line.centerY
                tolerance = (line.height * 0.6f).toInt().coerceAtLeast(8)
            }
        }
        if (current.isNotEmpty()) rows += current
        return rows.map { row -> row.sortedBy { it.left } }
    }

    // ---------------- 金额 ----------------

    private data class AmountHit(
        val cents: Long,
        val negative: Boolean,
        val plus: Boolean,
        val matched: String
    )

    private fun findAmount(text: String): AmountHit? {
        MONEY_WITH_SYMBOL.find(text)?.let { m ->
            val cents = parseCents(m.groupValues[1])
            if (cents != null) {
                return AmountHit(
                    cents = cents,
                    negative = m.value.contains('-'),
                    plus = m.value.contains('+'),
                    matched = m.value
                )
            }
        }
        MONEY_WITH_SIGN.find(text)?.let { m ->
            val cents = parseCents(m.groupValues[2])
            if (cents != null) {
                return AmountHit(
                    cents = cents,
                    negative = m.groupValues[1] == "-",
                    plus = m.groupValues[1] == "+",
                    matched = m.value
                )
            }
        }
        MONEY_BARE.find(text)?.let { m ->
            val cents = parseCents(m.groupValues[1])
            if (cents != null) {
                return AmountHit(cents, negative = false, plus = false, matched = m.value)
            }
        }
        return null
    }

    private fun parseCents(raw: String): Long? {
        val clean = raw.replace(",", "").trim()
        if (clean.isEmpty()) return null
        return try {
            val cents = BigDecimal(clean)
                .movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
            // 0 元、以及大得离谱的数字（订单号之类）都不当成金额
            if (cents <= 0L || cents > 10_000_000_000L) null else cents
        } catch (_: ArithmeticException) {
            null
        } catch (_: NumberFormatException) {
            null
        }
    }

    // ---------------- 日期时间 ----------------

    private fun extractDate(text: String, today: LocalDate): LocalDate? {
        DATE_FULL.find(text)?.let { m ->
            val date = safeDate(
                m.groupValues[1].toIntOrNull() ?: return@let,
                m.groupValues[2].toIntOrNull() ?: return@let,
                m.groupValues[3].toIntOrNull() ?: return@let
            )
            if (date != null) return date
        }
        DATE_MONTH_DAY.find(text)?.let { m ->
            val month = m.groupValues[1].toIntOrNull() ?: return@let
            val day = m.groupValues[2].toIntOrNull() ?: return@let
            val date = safeDate(today.year, month, day) ?: return@let
            // 账单截图里一般不会出现未来日期，落到未来就当成去年
            return if (date.isAfter(today.plusDays(1))) date.minusYears(1) else date
        }
        return when {
            RELATIVE_TODAY.any { text.contains(it) } -> today
            RELATIVE_YESTERDAY.any { text.contains(it) } -> today.minusDays(1)
            RELATIVE_BEFORE_YESTERDAY.any { text.contains(it) } -> today.minusDays(2)
            else -> null
        }
    }

    private fun extractTime(text: String): LocalTime? {
        TIME_HHMM.find(text)?.let { m ->
            val hour = m.groupValues[1].toIntOrNull() ?: return@let
            val minute = m.groupValues[2].toIntOrNull() ?: return@let
            val second = m.groupValues.getOrNull(3)?.toIntOrNull() ?: 0
            if (hour in 0..23 && minute in 0..59 && second in 0..59) {
                return LocalTime.of(hour, minute, second)
            }
        }
        return null
    }

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? = try {
        LocalDate.of(year, month, day)
    } catch (_: Exception) {
        null
    }

    // ---------------- 名称 / 分类 ----------------

    private fun extractName(rowText: String, amount: AmountHit): String {
        var text = rowText.replace(amount.matched, " ")
        text = DATE_FULL.replace(text, " ")
        text = DATE_MONTH_DAY.replace(text, " ")
        text = TIME_HHMM.replace(text, " ")
        text = text.replace(Regex("""[¥￥+\-—–]"""), " ")
        return cleanName(text)
    }

    private fun lookAheadName(rows: List<List<OcrLine>>, index: Int): String {
        for (i in index + 1 until rows.size) {
            val text = rows[i].joinToString(" ") { it.text }.trim()
            if (text.isEmpty()) continue
            if (findAmount(text) != null) continue
            val cleaned = cleanName(text)
            if (cleaned.isNotBlank()) return cleaned
        }
        return ""
    }

    private fun cleanName(text: String): String {
        var cleaned = text
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('*', '·', '.', ',', ':', '：', '-', '—', '|', '(', ')', '（', '）', '[', ']', '【', '】')
            .trim()
        cleaned = cleaned
            .replace(Regex("""^(来自|商家|商户|对方|收款方|付款方|转入|转出|转账)\s*[:：\-—]?\s*"""), "")
            .trim()
        if (cleaned.length < 2) return ""
        if (isNoise(cleaned)) return ""
        if (DATE_FULL.containsMatchIn(cleaned) && DATE_FULL.matchEntire(cleaned) != null) return ""
        if (DATE_MONTH_DAY.matchEntire(cleaned) != null) return ""
        if (TIME_HHMM.matchEntire(cleaned) != null) return ""
        if (cleaned.all { !it.isLetterOrDigit() }) return ""
        return cleaned.take(30)
    }

    private fun isNoise(text: String): Boolean {
        val compact = text.replace(Regex("""\s+"""), "")
        if (compact.isEmpty()) return true
        if (compact.length <= 6 && NOISE_WORDS.any { it == compact }) return true
        if (compact.all { it.isDigit() || it == '.' || it == ',' }) return true
        if (compact.length >= 12 && compact.all { it.isDigit() || it.isLetter() }) {
            // 订单号 / 流水号这种长串
            if (compact.count { it.isDigit() } >= 8) return true
        }
        return false
    }

    private fun guessExpenseCategory(name: String, known: List<String>): String {
        if (name.isBlank()) return fallbackCategory(known)
        val lower = name.lowercase()
        EXPENSE_CATEGORY_KEYWORDS.forEach { (category, keywords) ->
            if (keywords.any { lower.contains(it) }) {
                return if (known.contains(category)) category else fallbackCategory(known)
            }
        }
        return fallbackCategory(known)
    }

    private fun guessIncomeCategory(name: String, known: List<String>): String {
        if (name.isBlank()) return fallbackCategory(known)
        val lower = name.lowercase()
        INCOME_CATEGORY_KEYWORDS.forEach { (category, keywords) ->
            if (keywords.any { lower.contains(it) }) {
                return if (known.contains(category)) category else fallbackCategory(known)
            }
        }
        return fallbackCategory(known)
    }

    private fun fallbackCategory(known: List<String>): String =
        if (known.contains("其他")) "其他" else known.firstOrNull() ?: "其他"

    private fun containsAny(text: String, words: List<String>) = words.any { text.contains(it) }

    private val RELATIVE_TODAY = listOf("今天", "今日", "刚刚")
    private val RELATIVE_YESTERDAY = listOf("昨天", "昨日")
    private val RELATIVE_BEFORE_YESTERDAY = listOf("前天")
}
