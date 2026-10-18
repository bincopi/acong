package com.simplebook.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

/**
 * 把 HazeState 往下传，页面里的玻璃卡片就不用一层层传参数。
 */
val LocalGlassHaze = staticCompositionLocalOf<HazeState?> { null }

/**
 * 整页的"液体"背景：柔和渐变 + 几团大光斑。
 * 放在 haze 作用域里，滚动内容会在这个背景之上被玻璃面板模糊。
 */
@Composable
fun LiquidBackground(modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val gradient = if (dark) {
        Brush.linearGradient(
            listOf(Color(0xFF030D08), Color(0xFF071E12), Color(0xFF04130B))
        )
    } else {
        Brush.linearGradient(
            listOf(Color(0xFFFDFFFB), Color(0xFFE7F8EE), Color(0xFFFBFDF4))
        )
    }

    Box(modifier.fillMaxSize().background(gradient)) {
        // 光斑用径向渐变绘制，边缘自然淡出。
        // 之前用的 blur 会被图层边界裁切，屏幕左侧会出现直角硬边。
        Box(
            Modifier
                .size(560.dp)
                .offset(x = (-200).dp, y = (-220).dp)
                .background(
                    Brush.radialGradient(
                        listOf(
                            if (dark) Color(0xFF128452).copy(alpha = 0.55f)
                            else Color(0xFF6FE0A0).copy(alpha = 0.50f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            Modifier
                .size(520.dp)
                .align(Alignment.TopEnd)
                .offset(x = 140.dp, y = 120.dp)
                .background(
                    Brush.radialGradient(
                        listOf(
                            if (dark) Color(0xFF2AB66B).copy(alpha = 0.32f)
                            else Color(0xFFEAF6C8).copy(alpha = 0.80f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            Modifier
                .size(480.dp)
                .align(Alignment.BottomStart)
                .offset(x = (-110).dp, y = 90.dp)
                .background(
                    Brush.radialGradient(
                        listOf(
                            if (dark) Color(0xFF6A5123).copy(alpha = 0.24f)
                            else Color(0xFFF4E7CB).copy(alpha = 0.75f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

/**
 * 玻璃面板：iOS 那种半透明磨砂卡片 —— 背景模糊 + 半透明填充 + 一圈高光描边 + 柔和投影。
 * tint 可以给主题色（比如支出卡片用蓝色），不传就是中性的白/深灰玻璃。
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    tint: Color? = null,
    tintEnd: Color? = null,
    strongTint: Boolean = false,
    contentColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = isSystemInDarkTheme()
    val baseColor = tint?.copy(alpha = 1f) ?: if (dark) Color(0xFF12241A) else Color.White
    val topAlpha = when {
        strongTint && tint != null -> 1f
        tint != null -> 0.42f
        dark -> 0.76f
        else -> 0.84f
    }
    val bottomAlpha = when {
        strongTint && tint != null -> 0.90f
        tint != null -> 0.26f
        dark -> 0.62f
        else -> 0.60f
    }
    val fillBrush = if (tint != null && tintEnd != null) {
        Brush.linearGradient(
            listOf(tint.copy(alpha = topAlpha), tintEnd.copy(alpha = bottomAlpha))
        )
    } else {
        Brush.verticalGradient(
            listOf(baseColor.copy(alpha = topAlpha), baseColor.copy(alpha = bottomAlpha))
        )
    }
    val borderBrush = if (dark) {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.03f)))
    } else {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.92f), Color.White.copy(alpha = 0.28f)))
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = 18.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.10f)
            )
            .clip(shape)
            .background(fillBrush)
            .border(1.dp, borderBrush, shape)
    ) {
        CompositionLocalProvider(
            LocalContentColor provides (contentColor ?: MaterialTheme.colorScheme.onSurface)
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    }
}

/** 主按钮：实心葱绿胶囊 */
@Composable
fun GlassPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(22.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
    ) {
        content()
    }
}

/** 次按钮：玻璃胶囊（半透明 + 细描边） */
@Composable
fun GlassSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(22.dp)
    val fill = if (dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.62f)
    val stroke = if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.85f)

    Box(
        modifier = modifier
            .clip(shape)
            .background(fill.copy(alpha = if (enabled) fill.alpha else fill.alpha * 0.5f))
            .border(1.dp, stroke.copy(alpha = if (enabled) stroke.alpha else stroke.alpha * 0.5f), shape)
    ) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxSize(),
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                disabledContainerColor = Color.Transparent,
                disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
        ) {
            content()
        }
    }
}

/** 圆形玻璃图标按钮 */
@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val fill = if (dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.60f)
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, Color.White.copy(alpha = if (dark) 0.14f else 0.85f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = PaddingValues(0.dp)
        ) {
            content()
        }
    }
}
