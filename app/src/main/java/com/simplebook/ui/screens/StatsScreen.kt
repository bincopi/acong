package com.simplebook.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.simplebook.ui.model.CategoryStat
import com.simplebook.ui.theme.AppTheme
import kotlin.math.min

@Composable
fun StatsScreen(
    monthLabel: String,
    expenseTotalText: String,
    incomeTotalText: String,
    expenseStats: List<CategoryStat>,
    incomeStats: List<CategoryStat>,
    balanceText: String,
    initialBalanceText: String,
    dailyAverageText: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAmount by rememberSaveable { mutableStateOf(true) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onPreviousMonth) {
                    Text("‹", style = MaterialTheme.typography.headlineSmall)
                }
                Text(
                    text = monthLabel,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onNextMonth) {
                    Text("›", style = MaterialTheme.typography.headlineSmall)
                }
            }
        }

        item {
            MonthOverviewCard(
                expenseTotalText = expenseTotalText,
                incomeTotalText = incomeTotalText
            )
        }

        item {
            BalanceSection(
                balanceText = balanceText,
                initialBalanceText = initialBalanceText,
                showAmount = showAmount,
                onToggleShow = { showAmount = !showAmount }
            )
        }

        item {
            DailySummaryCard(
                expenseTotalText = expenseTotalText,
                dailyAverageText = dailyAverageText
            )
        }

        item {
            Text(
                text = "支出分类",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            if (expenseStats.isEmpty()) {
                EmptyStatsHint("本月还没有支出记录")
            } else {
                CategoryPieCard(expenseStats)
            }
        }

        item {
            Text(
                text = "收入分类",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            if (incomeStats.isEmpty()) {
                EmptyStatsHint("本月还没有收入记录")
            } else {
                CategoryPieCard(incomeStats)
            }
        }
    }
}

@Composable
private fun EmptyStatsHint(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        )
    }
}

@Composable
private fun DailySummaryCard(
    expenseTotalText: String,
    dailyAverageText: String
) {
    val avg = dailyAverageText.toDoubleOrNull() ?: 0.0
    val hasExpense = expenseTotalText != "0.00"
    val message = when {
        !hasExpense -> "这个月还没花钱，继续保持！"
        avg >= 100.0 -> "你每天都要用 ¥$dailyAverageText，太浪费了吧！"
        avg > 0.0 -> "你每天大约花 ¥$dailyAverageText，要省着点哦。"
        else -> "你每天大约花 ¥$dailyAverageText，省得惊人！"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "日均支出（按已过天数）",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun BalanceSection(
    balanceText: String,
    initialBalanceText: String,
    showAmount: Boolean,
    onToggleShow: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleShow() }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "结余",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (showAmount) "点击隐藏" else "点击显示",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
            )

            BalanceRow(
                label = "初始存款",
                amountText = if (showAmount) "¥ $initialBalanceText" else "¥ ****"
            )
            Spacer(Modifier.height(8.dp))
            BalanceRow(
                label = "当前结余",
                amountText = if (showAmount) "¥ $balanceText" else "¥ ****",
                amountColor = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Text(
                text = "当前结余 = 初始存款 + 总收入 - 总支出",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}

@Composable
private fun BalanceRow(
    label: String,
    amountText: String,
    amountColor: Color = Color.Unspecified
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = amountText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = amountColor
        )
    }
}

@Composable
private fun MonthOverviewCard(
    expenseTotalText: String,
    incomeTotalText: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            OverviewItem(
                label = "支出",
                amount = "¥ $expenseTotalText",
                color = MaterialTheme.colorScheme.error
            )
            OverviewItem(
                label = "收入",
                amount = "¥ $incomeTotalText",
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun OverviewItem(
    label: String,
    amount: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = amount,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
private fun CategoryPieCard(stats: List<CategoryStat>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PieChart(stats = stats)
            Spacer(Modifier.height(12.dp))
            stats.forEachIndexed { index, stat ->
                PieLegendRow(
                    color = pieColors[index % pieColors.size],
                    stat = stat
                )
            }
        }
    }
}

@Composable
private fun PieChart(stats: List<CategoryStat>) {
    if (stats.isEmpty()) return
    Canvas(
        modifier = Modifier.size(180.dp)
    ) {
        val stroke = 42.dp.toPx()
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
}

@Composable
private fun PieLegendRow(color: Color, stat: CategoryStat) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color = color, shape = CircleShape)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stat.name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stat.amountText,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "${stat.percent}%",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private val pieColors = listOf(
    Color(0xFFE57373),
    Color(0xFF64B5F6),
    Color(0xFFFFB74D),
    Color(0xFF81C784),
    Color(0xFFBA68C8),
    Color(0xFF4DB6AC),
    Color(0xFFF06292),
    Color(0xFFA1887F)
)

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun StatsScreenPreview() {
    AppTheme {
        StatsScreen(
            monthLabel = "2026年9月",
            expenseTotalText = "0.00",
            incomeTotalText = "0.00",
            expenseStats = emptyList(),
            incomeStats = emptyList(),
            balanceText = "0.00",
            initialBalanceText = "0.00",
            dailyAverageText = "0.00",
            onPreviousMonth = {},
            onNextMonth = {}
        )
    }
}
