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
        "餐饮" -> Color(0xFFC9705C)
        "交通" -> Color(0xFF6F94A8)
        "购物" -> Color(0xFFC9A24E)
        "居住" -> Color(0xFF4F8A6A)
        "娱乐" -> Color(0xFF8E7BA8)
        "医疗" -> Color(0xFFB97F92)
        "教育" -> Color(0xFF4E9C93)
        "工资" -> Color(0xFF2F7D5B)
        "奖金" -> Color(0xFFC9A24E)
        "理财" -> Color(0xFF6F94A8)
        "红包" -> Color(0xFFC9705C)
        else -> Color(0xFF8A9C91)
    }
}
