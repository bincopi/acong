package com.simplebook.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.simplebook.ui.model.RecordType
import com.simplebook.ui.theme.GlassPrimaryButton
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordSheet(
    initialType: RecordType,
    expenseCategories: List<String>,
    incomeCategories: List<String>,
    initialAmountText: String = "",
    initialNote: String = "",
    initialCategory: String? = null,
    initialTimestamp: Long? = null,
    title: String = "记一笔",
    onSave: (type: RecordType, amountCents: Long, category: String, note: String, occurredAt: Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // 用 rememberSaveable，转屏或系统重建后已输入的内容不会丢
    var type by rememberSaveable { mutableStateOf(initialType) }
    var amount by rememberSaveable { mutableStateOf(initialAmountText) }
    var note by rememberSaveable { mutableStateOf(initialNote) }
    var selectedDateMillis by rememberSaveable {
        mutableStateOf(initialTimestamp ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var category by rememberSaveable {
        mutableStateOf(
            initialCategory
                ?: if (initialType == RecordType.EXPENSE) {
                    expenseCategories.firstOrNull() ?: "其他"
                } else {
                    incomeCategories.firstOrNull() ?: "其他"
                }
        )
    }

    val categories = if (type == RecordType.EXPENSE) {
        expenseCategories
    } else {
        incomeCategories
    }

    LaunchedEffect(type) {
        if (category !in categories) {
            category = categories.firstOrNull() ?: "其他"
        }
    }

    val amountCents = remember(amount) { parseAmountToCents(amount) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = onDismiss) {
                    Text("取消")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = type == RecordType.EXPENSE,
                    onClick = { type = RecordType.EXPENSE },
                    label = { Text("支出") }
                )
                FilterChip(
                    selected = type == RecordType.INCOME,
                    onClick = { type = RecordType.INCOME },
                    label = { Text("收入") }
                )
            }

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("金额") },
                leadingIcon = { Text("¥") },
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                isError = amount.isNotBlank() && (amountCents == null || amountCents <= 0L),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                )
            )

            Text(
                text = if (type == RecordType.EXPENSE) "支出分类" else "收入分类",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { item ->
                    FilterChip(
                        selected = category == item,
                        onClick = { category = item },
                        label = { Text(item) }
                    )
                }
            }

            // 只读输入框会自己吃掉点击事件，套一层透明点击区才能点开日期选择
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = formatDate(selectedDateMillis),
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("日期") },
                    trailingIcon = { Text(text = "📅") },
                    shape = RoundedCornerShape(16.dp),
                    readOnly = true,
                    singleLine = true
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable { showDatePicker = true }
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("备注（选填）") },
                shape = RoundedCornerShape(16.dp),
                singleLine = true
            )

            GlassPrimaryButton(
                onClick = {
                    val cents = amountCents
                    if (cents != null && cents > 0L) {
                        onSave(type, cents, category, note, selectedDateMillis)
                        onDismiss()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                enabled = amountCents != null && amountCents > 0L
            ) {
                Text("保存")
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = toPickerMillis(selectedDateMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            selectedDateMillis = fromPickerMillis(it)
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
            DatePicker(state = datePickerState)
        }
    }
}

private fun formatDate(millis: Long): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.CHINA)
    val datePart = "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
    return if (date == today) {
        "今天 · $weekday"
    } else {
        "$datePart $weekday"
    }
}

/**
 * 日期选择器里的日期是「所选日期的 UTC 零点」时间戳，直接当记账时间存，
 * 在 UTC 负偏移时区会差一天，所以这里做两次换算。
 */
private fun toPickerMillis(localMillis: Long): Long {
    val date = Instant.ofEpochMilli(localMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

private fun fromPickerMillis(pickerMillis: Long): Long {
    val date = Instant.ofEpochMilli(pickerMillis).atZone(ZoneOffset.UTC).toLocalDate()
    return date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

private fun parseAmountToCents(text: String): Long? {
    val clean = text.replace(",", "").replace("¥", "").trim()
    if (clean.isEmpty()) return null
    return try {
        val decimal = BigDecimal(clean)
        if (decimal < BigDecimal.ZERO) {
            null
        } else {
            decimal.movePointRight(2).longValueExact()
        }
    } catch (_: ArithmeticException) {
        null
    } catch (_: NumberFormatException) {
        null
    }
}
