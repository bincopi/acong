package com.acong.app.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 等宽数字（tabular figures）。
 *
 * 列表里右侧的金额一列，用比例数字时 1 和 0 的宽度不同，逐行看下来是参差的；
 * 换成等宽数字后小数点竖直对齐，扫视成本明显降低。
 * 系统默认字体（Roboto / Noto Sans）都带 tnum 特性，不用打包字体文件。
 */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** 金额文本：等宽数字。列表、卡片里的所有金额都应该用它。 */
@Composable
fun MoneyText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null
) {
    Text(
        text = text,
        modifier = modifier,
        style = style.tabular(),
        color = color,
        fontWeight = fontWeight
    )
}

/** 页面顶部的主金额：更大、字距更紧，长数字不至于撑出卡片。 */
@Composable
fun HeroMoneyText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.displaySmall
            .copy(fontFeatureSettings = "tnum", letterSpacing = (-1.2).sp),
        color = color,
        fontWeight = FontWeight.Bold
    )
}
