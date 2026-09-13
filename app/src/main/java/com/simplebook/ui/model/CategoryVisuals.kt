package com.simplebook.ui.model

import androidx.compose.ui.graphics.Color

fun categoryEmoji(name: String, type: RecordType = RecordType.EXPENSE): String {
    if (type == RecordType.INCOME) {
        return when (name) {
            "工资" -> "💼"
            "奖金" -> "🧧"
            "理财" -> "📈"
            "红包" -> "🧧"
            else -> "💰"
        }
    }
    return when (name) {
        "餐饮" -> "🍜"
        "交通" -> "🚇"
        "购物" -> "🛍️"
        "居住" -> "🏠"
        "娱乐" -> "🎮"
        "医疗" -> "💊"
        "教育" -> "📚"
        else -> "📦"
    }
}

fun categoryColor(name: String): Color {
    return when (name) {
        "餐饮" -> Color(0xFFE57373)
        "交通" -> Color(0xFF64B5F6)
        "购物" -> Color(0xFFFFB74D)
        "居住" -> Color(0xFF81C784)
        "娱乐" -> Color(0xFFBA68C8)
        "医疗" -> Color(0xFFF06292)
        "教育" -> Color(0xFF4DB6AC)
        "工资" -> Color(0xFF2E7D32)
        "奖金" -> Color(0xFFFFB74D)
        "理财" -> Color(0xFF64B5F6)
        "红包" -> Color(0xFFE57373)
        else -> Color(0xFF90A4AE)
    }
}