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
    /** 叶尖深绿，用于文字和重色块 */
    val LeafDeep = Color(0xFF12351F)
    /** 主色：葱叶的翠绿 */
    val Leaf = Color(0xFF2E7D4F)
    /** 嫩叶的亮绿，用于强调和图表 */
    val LeafLight = Color(0xFF6FBF8B)
    /** 被光透过的浅绿，用于容器底色 */
    val LeafMist = Color(0xFFDCEFE0)
    /** 葱白 */
    val ScallionWhite = Color(0xFFFBFDF9)
    /** 根须的暖米黄 */
    val RootCream = Color(0xFFF1EAD7)
    /** 陶土红，用于错误/超支 */
    val Clay = Color(0xFFC4553B)
    val ClayDark = Color(0xFFF08C74)
}

private val LightColors = lightColorScheme(
    primary = AppColors.Leaf,
    onPrimary = Color.White,
    primaryContainer = AppColors.LeafMist,
    onPrimaryContainer = Color(0xFF0C2A18),
    secondary = Color(0xFF4E9A6A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6F4EA),
    onSecondaryContainer = Color(0xFF0C2A18),
    tertiary = Color(0xFF8A9E72),
    error = AppColors.Clay,
    onError = Color.White,
    errorContainer = Color(0xFFFBE6E0),
    onErrorContainer = Color(0xFF4A160C),
    background = Color(0xFFF7FAF5),
    onBackground = AppColors.LeafDeep,
    surface = Color(0xFFFFFFFF),
    onSurface = AppColors.LeafDeep,
    surfaceVariant = Color(0xFFE8F0E6),
    onSurfaceVariant = Color(0xFF5C6B60),
    outline = Color(0xFFC3D2C5),
    outlineVariant = Color(0xFFDCE7DD)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FD6A6),
    onPrimary = Color(0xFF0B2016),
    primaryContainer = Color(0xFF1E4530),
    onPrimaryContainer = Color(0xFFC8EDD5),
    secondary = Color(0xFF6FBF8B),
    onSecondary = Color(0xFF0B2016),
    secondaryContainer = Color(0xFF173828),
    onSecondaryContainer = Color(0xFFC8EDD5),
    tertiary = Color(0xFFB8C99B),
    error = AppColors.ClayDark,
    onError = Color.White,
    errorContainer = Color(0xFF4A1C12),
    onErrorContainer = Color(0xFFFBD9CF),
    background = Color(0xFF08130D),
    onBackground = Color(0xFFE8F2EA),
    surface = Color(0xFF101E16),
    onSurface = Color(0xFFE8F2EA),
    surfaceVariant = Color(0xFF1B2A21),
    onSurfaceVariant = Color(0xFFA6B8AB),
    outline = Color(0xFF33463A),
    outlineVariant = Color(0xFF1F2E25)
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
