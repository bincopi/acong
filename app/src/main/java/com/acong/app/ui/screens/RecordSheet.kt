package com.acong.app.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.acong.app.ui.model.RecordType
import com.acong.app.ui.theme.GlassPrimaryButton
import com.acong.app.ui.theme.tabular

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordSheet(
    initialType: RecordType,
    initialAccountId: Long,
    expenseCategories: List<String>,
    incomeCategories: List<String>,
    initialAmountText: String = "",
    initialNote: String = "",
    initialCategory: String? = null,
    initialTimestamp: Long? = null,
    title: String = "记一笔",
    onSave: (
        type: RecordType,
        accountId: Long,
        amountCents: Long,
        category: String,
        note: String,
        occurredAt: Long
    ) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // 用 rememberSaveable，转屏或系统重建后已输入的内容不会丢
    var type by rememberSaveable { mutableStateOf(initialType) }
    var amount by rememberSaveable { mutableStateOf(initialAmountText) }
    var note by rememberSaveable { mutableStateOf(initialNote) }
    val accountId = initialAccountId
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

    // 只在「用户主动切换支出/收入」或「分类列表已加载完」时才纠正分类。
    // 不能在首次组合就无条件纠正：编辑一条分类已被删除的历史记录时，这会把用户
    // 没动过的分类悄悄改成第一个分类；进程重建时分类还没异步加载完，也会被改成「其他」。
    val categoriesLoaded = categories.isNotEmpty()
    LaunchedEffect(type, categoriesLoaded) {
        if (!categoriesLoaded) return@LaunchedEffect
        // 编辑模式：保留原分类名，即使它已经不在列表里
        if (initialCategory != null && type == initialType) return@LaunchedEffect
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
                .verticalScroll(rememberScrollState())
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

            // 支出 / 收入切换放在金额上方，金额框自己承担视觉重量：
            // 记一笔时用户 90% 的注意力在金额上，其他字段应该让路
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

            val amountHasError = amount.isNotBlank() && (amountCents == null || amountCents <= 0L)
            // 大字号输入框用浮动 label 会把字挤乱，改成上方固定的小标题。
            // 不能只留 placeholder：一输入 placeholder 就消失，读屏也念不出这一栏是什么。
            Text(
                text = "金额",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("0.00") },
                prefix = {
                    Text(
                        text = "¥",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                textStyle = MaterialTheme.typography.headlineMedium.tabular(),
                shape = RoundedCornerShape(20.dp),
                singleLine = true,
                isError = amountHasError,
                supportingText = if (amountHasError) {
                    { Text("请输入大于 0 的金额") }
                } else {
                    null
                },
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
                    value = formatEntryDate(selectedDateMillis),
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
                    if (cents != null && cents > 0L && accountId > 0L) {
                        onSave(type, accountId, cents, category, note, selectedDateMillis)
                        onDismiss()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                enabled = amountCents != null && amountCents > 0L && accountId > 0L
            ) {
                Text("保存")
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = toDatePickerMillis(selectedDateMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let {
                            selectedDateMillis = fromDatePickerMillis(it)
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
