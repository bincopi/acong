package com.simplebook.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.simplebook.screenshot.ImportCandidate
import com.simplebook.ui.ImportUiState
import com.simplebook.ui.formatCents
import com.simplebook.ui.model.RecordType
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * 截图记账的确认页：
 * 识别只是「猜」，所以每一条都允许改金额、类型、分类、日期、备注，也可以整条删掉，
 * 勾选后再一次性保存。
 */
@Composable
fun ImportReviewScreen(
    state: ImportUiState,
    expenseCategories: List<String>,
    incomeCategories: List<String>,
    onToggle: (Long) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onUpdate: (ImportCandidate) -> Unit,
    onRemove: (Long) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        // 这一页是自己铺满全屏的，要自己避让状态栏 / 手势条 / 输入法
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            when (state) {
                is ImportUiState.Idle -> Unit
                is ImportUiState.Working -> WorkingContent(state, onCancel)
            is ImportUiState.Failed -> FailedContent(state.message, state.rawText, onCancel)
                is ImportUiState.Review -> ReviewContent(
                    state = state,
                    expenseCategories = expenseCategories,
                    incomeCategories = incomeCategories,
                    onToggle = onToggle,
                    onSelectAll = onSelectAll,
                    onUpdate = onUpdate,
                    onRemove = onRemove,
                    onSave = onSave,
                    onCancel = onCancel
                )
            }
        }
    }
}

@Composable
private fun Header(title: String, onCancel: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onCancel) {
            Icon(Icons.Filled.Close, contentDescription = "关闭")
        }
    }
}

@Composable
private fun WorkingContent(state: ImportUiState.Working, onCancel: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Header("识别中", onCancel)
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
            val current = (state.done + 1).coerceAtMost(state.total.coerceAtLeast(1))
            Text("正在识别第 $current / ${state.total} 张截图")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "识别在手机本地完成，截图不会上传",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FailedContent(message: String, rawText: String, onCancel: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Header("截图记账", onCancel)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(32.dp))
            Text(text = message, textAlign = TextAlign.Center)

            if (rawText.isNotBlank()) {
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "识别到的文字：",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = rawText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(20.dp))
            Button(onClick = onCancel) { Text("知道了") }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ReviewContent(
    state: ImportUiState.Review,
    expenseCategories: List<String>,
    incomeCategories: List<String>,
    onToggle: (Long) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onUpdate: (ImportCandidate) -> Unit,
    onRemove: (Long) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    val selectedCount = state.candidates.count { it.selected }
    val allSelected = state.candidates.isNotEmpty() && selectedCount == state.candidates.size
    var showRawText by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Header("确认要记的账（${state.candidates.size} 笔）", onCancel)

        state.hint?.let { hint ->
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { onSelectAll(!allSelected) }) {
                Text(if (allSelected) "取消全选" else "全选")
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showRawText = !showRawText }) {
                Text(if (showRawText) "收起识别原文" else "看识别原文")
            }
        }

        if (showRawText) {
            Text(
                text = state.rawText.ifBlank { "（没有文字）" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 140.dp)
                    .padding(horizontal = 16.dp)
                    .verticalScroll(rememberScrollState())
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(state.candidates, key = { it.id }) { candidate ->
                CandidateCard(
                    candidate = candidate,
                    expenseCategories = expenseCategories,
                    incomeCategories = incomeCategories,
                    onToggle = onToggle,
                    onUpdate = onUpdate,
                    onRemove = onRemove
                )
            }
        }

        Surface(tonalElevation = 3.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "已选 $selectedCount 笔",
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = onSave, enabled = selectedCount > 0) {
                    Text("保存这 $selectedCount 笔")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CandidateCard(
    candidate: ImportCandidate,
    expenseCategories: List<String>,
    incomeCategories: List<String>,
    onToggle: (Long) -> Unit,
    onUpdate: (ImportCandidate) -> Unit,
    onRemove: (Long) -> Unit
) {
    var amountText by remember(candidate.id) { mutableStateOf(formatCents(candidate.amountCents)) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    val categories = if (candidate.type == RecordType.INCOME) incomeCategories else expenseCategories

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = candidate.selected, onCheckedChange = { onToggle(candidate.id) })
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { text ->
                        amountText = text
                        parseImportAmount(text)?.let { cents ->
                            if (cents > 0L) onUpdate(candidate.copy(amountCents = cents))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    label = { Text("金额") },
                    prefix = { Text("¥") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                IconButton(onClick = { onRemove(candidate.id) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "删掉这一条")
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = candidate.type == RecordType.EXPENSE,
                    onClick = {
                        onUpdate(
                            candidate.copy(
                                type = RecordType.EXPENSE,
                                category = pickImportCategory(candidate.category, expenseCategories)
                            )
                        )
                    },
                    label = { Text("支出") }
                )
                FilterChip(
                    selected = candidate.type == RecordType.INCOME,
                    onClick = {
                        onUpdate(
                            candidate.copy(
                                type = RecordType.INCOME,
                                category = pickImportCategory(candidate.category, incomeCategories)
                            )
                        )
                    },
                    label = { Text("收入") }
                )

                Box {
                    TextButton(onClick = { categoryMenuExpanded = true }) {
                        Text(candidate.category)
                    }
                    DropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false }
                    ) {
                        categories.forEach { name ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = {
                                    categoryMenuExpanded = false
                                    onUpdate(candidate.copy(category = name))
                                }
                            )
                        }
                    }
                }

                TextButton(onClick = { showDatePicker = true }) {
                    Text(formatImportDate(candidate.occurredAt))
                }
            }

            OutlinedTextField(
                value = candidate.note,
                onValueChange = { onUpdate(candidate.copy(note = it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("备注 / 商户") },
                singleLine = true
            )

            if (candidate.evidence.isNotBlank()) {
                Text(
                    text = "识别依据：${candidate.evidence}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = toUtcPickerMillis(candidate.occurredAt)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { picked ->
                            onUpdate(
                                candidate.copy(
                                    occurredAt = fromUtcPickerMillis(picked, candidate.occurredAt)
                                )
                            )
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("取消")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun pickImportCategory(current: String, known: List<String>): String = when {
    known.contains(current) -> current
    known.contains("其他") -> "其他"
    else -> known.firstOrNull() ?: current
}

private fun formatImportDate(millis: Long): String {
    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when (date) {
        today -> "今天"
        today.minusDays(1) -> "昨天"
        else -> "${date.monthValue}月${date.dayOfMonth}日"
    }
}

/** 日期选择器用的是 UTC 零点，这里做两次换算 */
private fun toUtcPickerMillis(localMillis: Long): Long {
    val date = Instant.ofEpochMilli(localMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

private fun fromUtcPickerMillis(pickerMillis: Long, keepTimeFrom: Long): Long {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(pickerMillis).atZone(ZoneOffset.UTC).toLocalDate()
    val time = Instant.ofEpochMilli(keepTimeFrom).atZone(zone).toLocalTime()
    return date.atTime(time).atZone(zone).toInstant().toEpochMilli()
}

private fun parseImportAmount(text: String): Long? {
    val clean = text.replace(",", "").replace("¥", "").trim()
    if (clean.isEmpty()) return null
    return try {
        BigDecimal(clean)
            .movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
            .takeIf { it >= 0L }
    } catch (_: Exception) {
        null
    }
}
