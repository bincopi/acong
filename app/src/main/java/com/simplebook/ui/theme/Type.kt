package com.simplebook.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.unit.sp

/**
 * 偏 iOS 的字面气质：字距收得更紧一点，标题更重。
 * 字体本身用系统默认（Roboto），不额外打包字体文件。
 */
private val base = Typography()

val Typography = Typography(
    displayLarge = base.displayLarge.copy(letterSpacing = (-1.6).sp),
    headlineLarge = base.headlineLarge.copy(letterSpacing = (-0.8).sp),
    headlineMedium = base.headlineMedium.copy(letterSpacing = (-0.6).sp),
    headlineSmall = base.headlineSmall.copy(letterSpacing = (-0.4).sp),
    titleLarge = base.titleLarge.copy(letterSpacing = (-0.2).sp),
    titleMedium = base.titleMedium.copy(letterSpacing = (-0.1).sp),
    bodyLarge = base.bodyLarge.copy(letterSpacing = (-0.1).sp),
    bodyMedium = base.bodyMedium.copy(letterSpacing = (-0.05).sp),
    labelLarge = base.labelLarge.copy(letterSpacing = 0.1.sp)
)
