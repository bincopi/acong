package com.simplebook.ui.screens

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

internal fun parseAmountToCents(
    text: String,
    allowNegative: Boolean = false
): Long? {
    val clean = text.replace(",", "").replace("¥", "").trim()
    if (clean.isEmpty()) return null
    return try {
        val decimal = BigDecimal(clean)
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
