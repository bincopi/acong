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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.acong.app.ui.theme.AppTheme
import com.acong.app.ui.theme.AppColors
import com.acong.app.ui.theme.GlassPanel

@Composable
fun HomeScreen(
    monthExpenseText: String,
    isOverBudget: Boolean,
    budgetText: String,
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
    val visibleGroups = if (showAll) filteredGroups else filteredGroups.take(7)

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
                amountsHidden = amountsHidden,
                onToggleAmounts = onToggleAmounts,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (isOverBudget) {
            item {
                BudgetWarningCard(budgetText = budgetText)
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                label = { Text("搜索分类 / 备注 / 金额") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                )
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "最近记录",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (filteredGroups.size > 7) {
                    TextButton(onClick = { showAll = !showAll }) {
                        Text(if (showAll) "收起" else "查看全部")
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
            visibleGroups.forEach { group ->
                item(key = "day-${group.dateTitle}-${group.entries.firstOrNull()?.id}") {
                    DaySection(
                        group = group,
                        onEntryClick = onEntryClick,
                        onDeleteClick = { entry -> pendingDelete = entry },
                        amountsHidden = amountsHidden
                    )
                }
            }
        }
    }
}

@Composable
private fun BudgetWarningCard(budgetText: String) {
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.20f),
        contentPadding = PaddingValues(16.dp)
    ) {
        Text(
            text = "本月支出已超过预算 ¥$budgetText",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    }
}
@Composable
private fun MonthExpenseCard(
    monthExpenseText: String,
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
        Text(
            text = "本月支出",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.72f)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (amountsHidden) "¥ ****" else "¥ $monthExpenseText",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (amountsHidden) "本月支出合计 · 点击显示" else "本月支出合计 · 点击隐藏",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.65f)
        )
    }
}

@Composable
private fun DaySection(
    group: DayGroup,
    onEntryClick: (UiEntry) -> Unit,
    onDeleteClick: (UiEntry) -> Unit,
    amountsHidden: Boolean
) {
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.dateTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (group.dateSubtitle.isNotBlank()) {
                        Text(
                            text = group.dateSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    // 金额隐藏时每日小计也要一起遮住：它是当天流水之和，
                    // 比单笔更容易暴露，只遮「本月支出」等于没遮
                    text = if (amountsHidden) "¥ ****" else dayTotalText(group.entries),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            group.entries.forEach { entry ->
                EntryRow(
                    entry = entry,
                    onEntryClick = onEntryClick,
                    onDeleteClick = onDeleteClick,
                    amountsHidden = amountsHidden
                )
                if (entry != group.entries.last()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 56.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                    )
                }
            }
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
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(color = typeColor.copy(alpha = 0.14f), shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = emoji, style = MaterialTheme.typography.bodyLarge)
        }

        Spacer(Modifier.width(12.dp))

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

        Text(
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
            },
            textAlign = TextAlign.End
        )

        Spacer(Modifier.width(4.dp))

        IconButton(onClick = { onDeleteClick(entry) }) {
            Icon(
                imageVector = Icons.Filled.Delete,
                // 隐藏金额时读屏也不能把金额念出来
                contentDescription = if (amountsHidden) {
                    "删除 ${title}"
                } else {
                    "删除 ${title} ${entry.amountText}"
                },
                tint = MaterialTheme.colorScheme.onSurfaceVariant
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
            isOverBudget = false,
            budgetText = "0.00",
            dayGroups = previewDayGroups,
            onEntryClick = {},
            onDeleteEntry = {},
            amountsHidden = false,
            onToggleAmounts = {}
        )
    }
}
