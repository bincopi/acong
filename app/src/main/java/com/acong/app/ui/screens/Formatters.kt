package com.acong.app.ui.screens

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

/**
 * 解析用户输入的金额为「分」。
 *
 * 逗号只作为千分位分隔符处理（必须成组出现），不能无条件删除：
 * 有些输入法的 Decimal 键盘用逗号当小数点，`0,5` 若被当成去掉千分位会变成 `05` → 5.00 元，
 * 比用户想输入的 0.50 元放大 10 倍。
 */
internal fun parseAmountToCents(
    text: String,
    allowNegative: Boolean = false
): Long? {
    val clean = text
        .replace("¥", "")
        .replace("￥", "")
        .trim()
    if (clean.isEmpty()) return null

    val normalized = when {
        // 纯数字或小数：原样交给 BigDecimal（含 "12.5"、".5"、"12"）
        !clean.contains(',') -> clean
        // 合法千分位分组：1,234 / 12,345,678.90
        THOUSANDS_PATTERN.matches(clean) -> clean.replace(",", "")
        // 其余含逗号的形式一律视为非法，避免把逗号小数点误读成千分位
        else -> return null
    }

    return try {
        val decimal = BigDecimal(normalized)
        if (!allowNegative && decimal < BigDecimal.ZERO) {
            null
        } else {
            decimal.movePointRight(2).longValueExact()
        }
    } catch (_: ArithmeticException) {
        null
    } catch (_: NumberFormatException) {
        null
    }
}

/** 千分位分组的金额：整数部分每三位一个逗号，可选两位以内小数。 */
private val THOUSANDS_PATTERN =
    Regex("""^-?\d{1,3}(,\d{3})+(\.\d{1,2})?$""")

internal fun formatEntryDate(millis: Long): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.CHINA)
    val datePart = "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
    return if (date == today) "今天 · $weekday" else "$datePart $weekday"
}

/** Material DatePicker 使用所选日期的 UTC 零点表示日期。 */
internal fun toDatePickerMillis(localMillis: Long): Long {
    val date = Instant.ofEpochMilli(localMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

internal fun fromDatePickerMillis(pickerMillis: Long): Long {
    val date = Instant.ofEpochMilli(pickerMillis).atZone(ZoneOffset.UTC).toLocalDate()
    return date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
