package com.simplebook.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * 配色取自真实的小葱：
 * 叶尖的深绿、叶身的翠绿、葱白的乳白，以及根须的一点米黄。
 */
object AppColors {
    /** 墨绿，用于正文和深色文字 */
    val LeafDeep = Color(0xFF092A1A)
    /** 主卡的深玉色 */
    val Leaf = Color(0xFF0D4A30)
    /** 主卡渐变的另一端，透亮的翡翠绿 */
    val LeafJade = Color(0xFF168454)
    /** 鲜艳但不过分荧光的葱叶绿 */
    val LeafLight = Color(0xFF55C77F)
    /** 被光透过的薄荷绿，用于容器和填充 */
    val LeafMist = Color(0xFFDDF6E7)
    /** 葱白 */
    val ScallionWhite = Color(0xFFFDFEFB)
    /** 根须的暖米白 */
    val RootCream = Color(0xFFF7EEDB)
    /** 少量金色点缀，提升精致感 */
    val Gold = Color(0xFFC6A45D)
    /** 陶土红，用于错误/超支 */
    val Clay = Color(0xFFC65A43)
    val ClayDark = Color(0xFFF39A84)
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF147A4B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE1F7E9),
    onPrimaryContainer = Color(0xFF07301D),
    secondary = Color(0xFF3E9C68),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAF8EF),
    onSecondaryContainer = Color(0xFF07301D),
    tertiary = AppColors.Gold,
    error = AppColors.Clay,
    onError = Color.White,
    errorContainer = Color(0xFFFCE9E4),
    onErrorContainer = Color(0xFF4A160C),
    background = Color(0xFFFBFFF9),
    onBackground = AppColors.LeafDeep,
    surface = Color(0xFFFDFFFC),
    onSurface = AppColors.LeafDeep,
    surfaceVariant = Color(0xFFEDF8F0),
    onSurfaceVariant = Color(0xFF61766A),
    outline = Color(0xFFC6DCCC),
    outlineVariant = Color(0xFFE1EEE4)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF89E5AB),
    onPrimary = Color(0xFF052414),
    primaryContainer = Color(0xFF12462B),
    onPrimaryContainer = Color(0xFFD4FAE1),
    secondary = Color(0xFF62C98A),
    onSecondary = Color(0xFF052414),
    secondaryContainer = Color(0xFF0F3822),
    onSecondaryContainer = Color(0xFFD4FAE1),
    tertiary = Color(0xFFE1C37B),
    error = AppColors.ClayDark,
    onError = Color(0xFF2D0700),
    errorContainer = Color(0xFF4A1C12),
    onErrorContainer = Color(0xFFFBD9CF),
    background = Color(0xFF05130C),
    onBackground = Color(0xFFEDF9F1),
    surface = Color(0xFF0A1F14),
    onSurface = Color(0xFFEDF9F1),
    surfaceVariant = Color(0xFF153024),
    onSurfaceVariant = Color(0xFFACC1B3),
    outline = Color(0xFF34533F),
    outlineVariant = Color(0xFF1C3627)
)

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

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
