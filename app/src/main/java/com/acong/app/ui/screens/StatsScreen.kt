package com.acong.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.acong.app.ui.model.CategoryStat
import com.acong.app.ui.theme.AppTheme
import com.acong.app.ui.theme.GlassPanel
import com.acong.app.ui.theme.MoneyText
import kotlin.math.min

@Composable
fun StatsScreen(
    monthLabel: String,
    expenseTotalText: String,
    incomeTotalText: String,
    expenseStats: List<CategoryStat>,
    incomeStats: List<CategoryStat>,
    dailyAverageText: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    amountsHidden: Boolean,
    onToggleAmounts: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MonthHeader(
                monthLabel = monthLabel,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth
            )
        }

        item {
            MonthSummaryCard(
                expenseTotalText = expenseTotalText,
                incomeTotalText = incomeTotalText,
                dailyAverageText = dailyAverageText,
                amountsHidden = amountsHidden,
                onToggleAmounts = onToggleAmounts
            )
        }

        item {
            CategorySection(
                title = "支出分类",
                emptyHint = "本月还没有支出记录",
                stats = expenseStats,
                amountsHidden = amountsHidden
            )
        }

        item {
            CategorySection(
                title = "收入分类",
                emptyHint = "本月还没有收入记录",
                stats = incomeStats,
                amountsHidden = amountsHidden
            )
        }
    }
}

/**
 * 月份切换：以前左右是两个 textButton 套「‹」「›」字符，点击区域和视觉都不稳；
 * 现在换成图标按钮 + 居中的月份文字，整行 44dp 高，满足触控最小尺寸。
 */
@Composable
private fun MonthHeader(
    monthLabel: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPreviousMonth) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "上个月",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = monthLabel,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onNextMonth) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "下个月",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * 月度三数：支出 / 收入 / 日均。
 *
 * 「结余 / 全部账户」整块去掉了——账户页已经有合计余额，
 * 统计页放同一份数据只是让页面更长。这里专注本月的流量。
 */
@Composable
private fun MonthSummaryCard(
    expenseTotalText: String,
    incomeTotalText: String,
    dailyAverageText: String,
    amountsHidden: Boolean,
    onToggleAmounts: () -> Unit
) {
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleAmounts() },
        shape = RoundedCornerShape(26.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SummaryMetric(
                label = "支出",
                value = if (amountsHidden) "¥ ****" else "¥$expenseTotalText",
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            MetricDivider()
            SummaryMetric(
                label = "收入",
                value = if (amountsHidden) "¥ ****" else "¥$incomeTotalText",
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            MetricDivider()
            SummaryMetric(
                label = "日均",
                value = if (amountsHidden) "¥ ****" else "¥$dailyAverageText",
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(34.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    )
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        MoneyText(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
private fun CategorySection(
    title: String,
    emptyHint: String,
    stats: List<CategoryStat>,
    amountsHidden: Boolean
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
        )
        if (stats.isEmpty()) {
            GlassPanel(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                contentPadding = PaddingValues(24.dp)
            ) {
                Text(
                    text = emptyHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            GlassPanel(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 环形图 + 中心最大的那块，一眼能看出主力分类
                    DonutChart(
                        stats = stats,
                        amountsHidden = amountsHidden,
                        modifier = Modifier.size(132.dp)
                    )
                    Spacer(Modifier.width(18.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val top = stats.first()
                        Text(
                            text = top.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MoneyText(
                            // amountText 自带 ¥，这里不要再加前缀
                            text = if (amountsHidden) "¥ ****" else top.amountText,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = pieColors[0]
                        )
                        Text(
                            text = "占本月${if (title.startsWith("支出")) "支出" else "收入"}的 ${top.percent}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                Spacer(Modifier.height(6.dp))

                stats.forEachIndexed { index, stat ->
                    CategoryLegendRow(
                        color = pieColors[index % pieColors.size],
                        stat = stat,
                        amountsHidden = amountsHidden
                    )
                }
            }
        }
    }
}

/** 环形图：比实心饼图留白更多，中间的空间给正文用。 */
@Composable
private fun DonutChart(
    stats: List<CategoryStat>,
    amountsHidden: Boolean,
    modifier: Modifier = Modifier
) {
    val totalPercent = stats.firstOrNull()?.percent ?: 0
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 22.dp.toPx()
            val diameter = min(size.width, size.height) - stroke
            val topLeft = Offset(
                (size.width - diameter) / 2f,
                (size.height - diameter) / 2f
            )
            val arcSize = Size(diameter, diameter)
            var startAngle = -90f

            stats.forEachIndexed { index, stat ->
                // 最后一块用剩余角度补齐，避免四舍五入在饼图上留下缺口
                val sweep = if (index == stats.lastIndex) {
                    360f - (startAngle + 90f)
                } else {
                    stat.fraction * 360f
                }
                if (sweep > 0f) {
                    drawArc(
                        color = pieColors[index % pieColors.size],
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke)
                    )
                }
                startAngle += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            MoneyText(
                text = if (amountsHidden) "****" else "$totalPercent%",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "最大项",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CategoryLegendRow(
    color: Color,
    stat: CategoryStat,
    amountsHidden: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .background(color = color, shape = CircleShape)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = stat.name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        // 用一条细比例条代替纯百分比：不读数字也能比出大小
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(stat.fraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Spacer(Modifier.width(10.dp))
        MoneyText(
            text = if (amountsHidden) "¥ ****" else stat.amountText,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

private val pieColors = listOf(
    Color(0xFF2F7D5B),
    Color(0xFFC9705C),
    Color(0xFFC9A24E),
    Color(0xFF6F94A8),
    Color(0xFF8E7BA8),
    Color(0xFF4E9C93),
    Color(0xFFB97F92),
    Color(0xFF8A9C91)
)

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun StatsScreenPreview() {
    AppTheme {
        StatsScreen(
            monthLabel = "2026年11月",
            expenseTotalText = "3286.00",
            incomeTotalText = "0.00",
            expenseStats = listOf(
                CategoryStat("餐饮", "1380.00", 0.42f, 42),
                CategoryStat("购物", "854.00", 0.26f, 26),
                CategoryStat("交通", "460.00", 0.14f, 14)
            ),
            incomeStats = emptyList(),
            dailyAverageText = "109.00",
            onPreviousMonth = {},
            onNextMonth = {},
            amountsHidden = false,
            onToggleAmounts = {}
        )
    }
}
