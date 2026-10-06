package com.simplebook.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.simplebook.ui.model.DayGroup
import com.simplebook.ui.model.RecordType
import com.simplebook.ui.model.UiEntry
import com.simplebook.ui.model.categoryColor
import com.simplebook.ui.model.categoryEmoji
import com.simplebook.ui.theme.AppTheme

@Composable
fun HomeScreen(
    monthExpenseText: String,
    isOverBudget: Boolean,
    budgetText: String,
    dayGroups: List<DayGroup>,
    onRecordClick: (RecordType) -> Unit,
    onEntryClick: (UiEntry) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onImportScreenshot: () -> Unit,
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
                        entry.amountText.contains(q, ignoreCase = true)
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
            title = { Text("删除这条记录？") },
            text = {
                Text(
                    text = buildString {
                        append(if (target.type == RecordType.EXPENSE) "支出" else "收入")
                        append(" · ").append(target.category)
                        append(" · ¥").append(target.amountText)
                        if (target.note.isNotBlank()) {
                            append("\n备注：").append(target.note)
                        }
                        append("\n\n删除后无法恢复。")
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
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MonthExpenseCard(
                monthExpenseText = monthExpenseText,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (isOverBudget) {
            item {
                BudgetWarningCard(budgetText = budgetText)
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { onRecordClick(RecordType.EXPENSE) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("记支出")
                }
                OutlinedButton(
                    onClick = { onRecordClick(RecordType.INCOME) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("记收入")
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onImportScreenshot,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("📷 从截图记账（自动识别金额）")
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("搜索分类 / 备注 / 金额") },
                singleLine = true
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
                    text = if (query.isBlank()) "还没有记录，点上方按钮开始记账吧" else "没有匹配的记录",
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
                        onDeleteClick = { entry -> pendingDelete = entry }
                    )
                }
            }
        }
    }
}

@Composable
private fun BudgetWarningCard(budgetText: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )
    ) {
        Text(
            text = "本月支出已超过预算 ¥$budgetText",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp)
        )
    }
}
@Composable
private fun MonthExpenseCard(monthExpenseText: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Text(
                text = "本月支出",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "¥ $monthExpenseText",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "本月支出合计",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun DaySection(
    group: DayGroup,
    onEntryClick: (UiEntry) -> Unit,
    onDeleteClick: (UiEntry) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp)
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
                    text = dayTotalText(group.entries),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            group.entries.forEach { entry ->
                EntryRow(
                    entry = entry,
                    onEntryClick = onEntryClick,
                    onDeleteClick = onDeleteClick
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
}

@Composable
private fun EntryRow(
    entry: UiEntry,
    onEntryClick: (UiEntry) -> Unit,
    onDeleteClick: (UiEntry) -> Unit
) {
    val isExpense = entry.type == RecordType.EXPENSE
    val color = categoryColor(entry.category)
    val emoji = categoryEmoji(entry.category, entry.type)
    val typeColor = if (isExpense) color else Color(0xFF2E7D32)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEntryClick(entry) }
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
                text = entry.category,
                style = MaterialTheme.typography.bodyLarge
            )
            if (entry.note.isNotBlank()) {
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Text(
            text = if (isExpense) "-¥${entry.amountText}" else "+¥${entry.amountText}",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = if (isExpense) {
                MaterialTheme.colorScheme.onSurface
            } else {
                Color(0xFF2E7D32)
            },
            textAlign = TextAlign.End
        )

        Spacer(Modifier.width(4.dp))

        IconButton(onClick = { onDeleteClick(entry) }) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "删除 ${entry.category} ${entry.amountText}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun dayTotalText(entries: List<UiEntry>): String {
    val expense = entries.filter { it.type == RecordType.EXPENSE }.sumOf { parseAmount(it.amountText) }
    val income = entries.filter { it.type == RecordType.INCOME }.sumOf { parseAmount(it.amountText) }
    val parts = mutableListOf<String>()
    if (expense > 0) parts += "支出 ¥${formatTotal(expense)}"
    if (income > 0) parts += "收入 ¥${formatTotal(income)}"
    return parts.joinToString(" · ")
}

private fun parseAmount(text: String): Double {
    return text.replace(",", "").toDoubleOrNull() ?: 0.0
}

private fun formatTotal(value: Double): String {
    return if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        "%.2f".format(value)
    }
}

private val previewDayGroups = listOf(
    DayGroup(
        dateTitle = "今天",
        dateSubtitle = "周六",
        entries = listOf(
            UiEntry(
                id = 1,
                type = RecordType.EXPENSE,
                amountText = "35.00",
                category = "餐饮",
                note = "午饭",
                timestamp = System.currentTimeMillis()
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
            onRecordClick = {},
            onEntryClick = {},
            onDeleteEntry = {},
            onImportScreenshot = {}
        )
    }
}
