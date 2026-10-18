package com.simplebook.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

/** iOS 系统色，Liquid Glass 整套视觉的基调 */
object AppColors {
    val Blue = Color(0xFF007AFF)
    val BlueDark = Color(0xFF0A84FF)
    val Green = Color(0xFF34C759)
    val GreenDark = Color(0xFF30D158)
    val Red = Color(0xFFFF3B30)
    val RedDark = Color(0xFFFF453A)
    val Orange = Color(0xFFFF9500)
    val Purple = Color(0xFFAF52DE)
    val Teal = Color(0xFF5AC8FA)
}

private val LightColors = lightColorScheme(
    primary = AppColors.Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBFF),
    onPrimaryContainer = Color(0xFF002B5C),
    secondary = AppColors.Green,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCF7E4),
    onSecondaryContainer = Color(0xFF04361A),
    tertiary = AppColors.Purple,
    error = AppColors.Red,
    onError = Color.White,
    errorContainer = Color(0xFFFFE1DF),
    onErrorContainer = Color(0xFF5A0B06),
    background = Color(0xFFF5F6FB),
    onBackground = Color(0xFF1C1C1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1C1E),
    surfaceVariant = Color(0xFFE9E9EE),
    onSurfaceVariant = Color(0xFF6C6C70),
    outline = Color(0xFFC7C7CC),
    outlineVariant = Color(0xFFDCDCE0)
)

private val DarkColors = darkColorScheme(
    primary = AppColors.BlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0A2A55),
    onPrimaryContainer = Color(0xFFBBD6FF),
    secondary = AppColors.GreenDark,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF0F3A21),
    onSecondaryContainer = Color(0xFFB7F5C8),
    tertiary = Color(0xFFC77DFF),
    error = AppColors.RedDark,
    onError = Color.White,
    errorContainer = Color(0xFF4A0F0B),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0B0B10),
    onBackground = Color(0xFFF2F2F7),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFF2F2F7),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFAEAEB2),
    outline = Color(0xFF3A3A3C),
    outlineVariant = Color(0xFF2C2C2E)
)

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
    ) {
        // 页面里有些文字直接放在背景上（不在卡片里），这里统一给出正确的内容色，
        // 否则深色模式下会继承到默认的黑色文字。
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
            content = content
        )
    }
}
