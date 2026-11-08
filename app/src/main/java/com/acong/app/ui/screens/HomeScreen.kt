package com.acong.app.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.acong.app.ui.formatCents
import com.acong.app.ui.model.DayGroup
import com.acong.app.ui.model.RecordType
import com.acong.app.ui.model.UiEntry
import com.acong.app.ui.model.categoryColor
import com.acong.app.ui.model.categoryEmoji
import com.acong.app.ui.theme.AppColors
import com.acong.app.ui.theme.AppTheme
import com.acong.app.ui.theme.GlassPanel
import com.acong.app.ui.theme.HeroMoneyText
import com.acong.app.ui.theme.MoneyText

@Composable
fun HomeScreen(
    monthExpenseText: String,
    budgetText: String,
    budgetUsedFraction: Float?,
    isOverBudget: Boolean,
    daysLeftInMonth: Int,
    dayGroups: List<DayGroup>,
    onEntryClick: (UiEntry) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    amountsHidden: Boolean,
    onToggleAmounts: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by rememberSaveable { mutableStateOf("") }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<UiEntry?>(null) }

    val filteredGroups = remember(dayGroups, query) {
        if (query.isBlank()) {
            dayGroups
        } else {
            val q = query.trim()
            dayGroups.mapNotNull { group ->
                val matched = group.entries.filter { entry ->
                    entry.category.contains(q, ignoreCase = true) ||
                        entry.note.contains(q, ignoreCase = true) ||
                        entry.amountText.contains(q, ignoreCase = true) ||
                        entry.accountName.contains(q, ignoreCase = true) ||
                        entry.destinationAccountName.contains(q, ignoreCase = true)
                }
                if (matched.isEmpty()) null else group.copy(entries = matched)
            }
        }
    }
    val collapsedDayCount = 7
    val visibleGroups = if (showAll) filteredGroups else filteredGroups.take(collapsedDayCount)
    val hiddenDayCount = filteredGroups.size - visibleGroups.size

    // 删除前先确认，避免点错图标就把记录删掉
    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            title = { Text("删除这条记录？") },
            text = {
                Text(
                    text = buildString {
                        append(target.type.label)
                        append(" · ").append(target.category)
                        append(" · ¥")
                        if (amountsHidden) {
                            append("****")
                        } else {
                            append(target.amountText.removePrefix("-"))
                        }
                        if (target.accountName.isNotBlank()) {
                            append("\n账户：").append(target.accountName)
                        }
                        if (target.destinationAccountName.isNotBlank()) {
                            append(" → ").append(target.destinationAccountName)
                        }
                        if (target.note.isNotBlank()) {
                            append("\n备注：").append(target.note)
                        }
                        append("\n\n删除后可以在提示条上点「撤销」找回。")
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteEntry(target.id)
                        pendingDelete = null
                    }
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("取消")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MonthExpenseCard(
                monthExpenseText = monthExpenseText,
                budgetText = budgetText,
                budgetUsedFraction = budgetUsedFraction,
                isOverBudget = isOverBudget,
                daysLeftInMonth = daysLeftInMonth,
                amountsHidden = amountsHidden,
                onToggleAmounts = onToggleAmounts,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            SearchField(
                query = query,
                onQueryChange = { query = it }
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (query.isBlank()) "全部记录" else "搜索结果",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (hiddenDayCount > 0 || showAll) {
                    TextButton(onClick = { showAll = !showAll }) {
                        Text(
                            if (showAll) "收起" else "再看 $hiddenDayCount 天"
                        )
                    }
                }
            }
        }

        if (visibleGroups.isEmpty()) {
            item {
                Text(
                    // 记账入口在底栏正中，不是「上方」
                    text = if (query.isBlank()) "还没有记录，点底部的 ＋ 记一笔吧" else "没有匹配的记录",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            // 整份流水装在一个玻璃面板里：以前每天一张卡，卡片之间 12dp 的缝隙
            // 让列表看起来像一堆独立的块，连续记账时反而看不清整体
            item {
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    visibleGroups.forEachIndexed { index, group ->
                        DayHeader(group = group, amountsHidden = amountsHidden)
                        group.entries.forEach { entry ->
                            EntryRow(
                                entry = entry,
                                amountsHidden = amountsHidden,
                                onEntryClick = onEntryClick,
                                onDeleteClick = { pendingDelete = it }
                            )
                            if (entry != group.entries.last()) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 60.dp, end = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
                                )
                            }
                        }
                        if (index != visibleGroups.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 6.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp)),
        placeholder = { Text("搜索分类 / 备注 / 金额") },
        singleLine = true,
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        // 有输入才给清除按钮，空的时候不占视觉
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Filled.Clear,
                        contentDescription = "清除搜索",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            null
        },
        shape = RoundedCornerShape(18.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.62f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.50f),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        )
    )
}

@Composable
private fun MonthExpenseCard(
    monthExpenseText: String,
    budgetText: String,
    budgetUsedFraction: Float?,
    isOverBudget: Boolean,
    daysLeftInMonth: Int,
    amountsHidden: Boolean,
    onToggleAmounts: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassPanel(
        // 整张卡片可点：只把 clickable 挂在金额文字上时，点击区域太小，用户点了没反应
        modifier = modifier.clickable { onToggleAmounts() },
        shape = RoundedCornerShape(30.dp),
        tint = AppColors.Leaf,
        tintEnd = AppColors.LeafJade,
        strongTint = true,
        contentColor = Color.White,
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "本月支出",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.weight(1f)
            )
            // 隐藏状态用一个小字提示，比在金额下面写一整行更安静
            Text(
                text = if (amountsHidden) "点一下显示" else "点一下隐藏",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.55f)
            )
        }
        Spacer(Modifier.height(4.dp))
        HeroMoneyText(
            text = if (amountsHidden) "¥ ****" else "¥ $monthExpenseText",
            color = Color.White
        )

        if (budgetUsedFraction != null) {
            Spacer(Modifier.height(14.dp))
            BudgetProgress(
                usedFraction = budgetUsedFraction,
                budgetText = budgetText,
                isOverBudget = isOverBudget,
                daysLeftInMonth = daysLeftInMonth,
                amountsHidden = amountsHidden
            )
        }
    }
}

/**
 * 预算进度条。
 *
 * 以前超支只是一张单独的红卡片，没超支时预算完全不可见——用户没法判断
 * 「这个月还剩多少」。进度条把两件事合成一个视觉：已经用掉多少、还剩几天。
 */
@Composable
private fun BudgetProgress(
    usedFraction: Float,
    budgetText: String,
    isOverBudget: Boolean,
    daysLeftInMonth: Int,
    amountsHidden: Boolean
) {
    val track = Color.White.copy(alpha = 0.22f)
    val fill = if (isOverBudget) AppColors.ClayDark else Color.White.copy(alpha = 0.92f)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (amountsHidden) "预算 ¥ ****" else "预算 ¥$budgetText",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.78f),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = when {
                isOverBudget -> "已超支"
                daysLeftInMonth > 0 -> "还剩 $daysLeftInMonth 天"
                else -> "本月最后一天"
            },
            style = MaterialTheme.typography.labelMedium,
            color = if (isOverBudget) AppColors.ClayDark else Color.White.copy(alpha = 0.78f)
        )
    }
    Spacer(Modifier.height(6.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(track)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(usedFraction)
                .height(6.dp)
                .clip(CircleShape)
                .background(fill)
        )
    }
}

/** 一天的分组头：左侧日期，右侧当天收支小计。 */
@Composable
private fun DayHeader(group: DayGroup, amountsHidden: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = group.dateTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (group.dateSubtitle.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = group.dateSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        MoneyText(
            // 金额隐藏时每日小计也要一起遮住：它是当天流水之和，
            // 比单笔更容易暴露，只遮「本月支出」等于没遮
            text = if (amountsHidden) "¥ ****" else dayTotalText(group.entries),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EntryRow(
    entry: UiEntry,
    amountsHidden: Boolean,
    onEntryClick: (UiEntry) -> Unit,
    onDeleteClick: (UiEntry) -> Unit
) {
    val isExpense = entry.type == RecordType.EXPENSE
    val isTransfer = entry.type == RecordType.TRANSFER
    val isAdjustment = entry.type == RecordType.BALANCE_ADJUSTMENT
    val color = categoryColor(entry.category)
    val emoji = when {
        isTransfer -> "⇄"
        isAdjustment -> "±"
        else -> categoryEmoji(entry.category, entry.type)
    }
    val typeColor = when {
        isTransfer || isAdjustment -> MaterialTheme.colorScheme.onSurfaceVariant
        isExpense -> color
        else -> MaterialTheme.colorScheme.primary
    }
    val title = when {
        isTransfer -> "转账"
        isAdjustment -> "余额调整"
        else -> entry.category
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isAdjustment) { onEntryClick(entry) }
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(color = typeColor.copy(alpha = 0.14f), shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = emoji, style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )
            val detail = listOfNotNull(
                entry.note.takeIf { it.isNotBlank() },
                if (isTransfer && entry.accountName.isNotBlank()) {
                    "${entry.accountName} → ${entry.destinationAccountName}"
                } else {
                    null
                }
            ).joinToString(" · ")
            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        MoneyText(
            text = if (amountsHidden) "¥ ****" else when {
                isExpense -> "-¥${entry.amountText}"
                entry.type == RecordType.INCOME -> "+¥${entry.amountText}"
                isTransfer -> "¥${entry.amountText}"
                entry.amountCents < 0L -> "-¥${entry.amountText.removePrefix("-")}"
                else -> "+¥${entry.amountText}"
            },
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = when {
                isExpense -> MaterialTheme.colorScheme.onSurface
                entry.type == RecordType.INCOME -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )

        IconButton(onClick = { onDeleteClick(entry) }) {
            Icon(
                imageVector = Icons.Filled.Delete,
                // 隐藏金额时读屏也不能把金额念出来
                contentDescription = if (amountsHidden) {
                    "删除 $title"
                } else {
                    "删除 $title ${entry.amountText}"
                },
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
    }
}

private fun dayTotalText(entries: List<UiEntry>): String {
    val expenseCents = entries
        .filter { it.type == RecordType.EXPENSE }
        .sumOf { it.amountCents }
    val incomeCents = entries
        .filter { it.type == RecordType.INCOME }
        .sumOf { it.amountCents }
    val parts = mutableListOf<String>()
    if (expenseCents > 0L) parts += "支出 ¥${formatTotalCents(expenseCents)}"
    if (incomeCents > 0L) parts += "收入 ¥${formatTotalCents(incomeCents)}"
    return parts.joinToString(" · ")
}

private fun formatTotalCents(cents: Long): String {
    val text = formatCents(cents)
    return if (text.endsWith(".00")) text.dropLast(3) else text
}

private val previewDayGroups = listOf(
    DayGroup(
        dateTitle = "今天",
        dateSubtitle = "周六",
        entries = listOf(
            UiEntry(
                id = 1,
                accountId = 1,
                type = RecordType.EXPENSE,
                amountCents = 3500L,
                amountText = "35.00",
                category = "餐饮",
                note = "午饭",
                timestamp = System.currentTimeMillis(),
                accountName = "日常卡"
            )
        )
    )
)

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun HomeScreenPreview() {
    AppTheme {
        HomeScreen(
            monthExpenseText = "3,286.00",
            budgetText = "5,000.00",
            budgetUsedFraction = 0.66f,
            isOverBudget = false,
            daysLeftInMonth = 12,
            dayGroups = previewDayGroups,
            onEntryClick = {},
            onDeleteEntry = {},
            amountsHidden = false,
            onToggleAmounts = {}
        )
    }
}
