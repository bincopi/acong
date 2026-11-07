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
import com.acong.app.ui.model.AccountUiItem
import com.acong.app.ui.theme.GlassPrimaryButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferSheet(
    accounts: List<AccountUiItem>,
    initialFromAccountId: Long? = null,
    initialToAccountId: Long? = null,
    initialAmountText: String = "",
    initialNote: String = "",
    initialTimestamp: Long? = null,
    title: String = "转账",
    onSave: (
        fromAccountId: Long,
        toAccountId: Long,
        amountCents: Long,
        note: String,
        occurredAt: Long
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fromId by rememberSaveable {
        mutableStateOf(initialFromAccountId ?: accounts.firstOrNull()?.id ?: 0L)
    }
    var toId by rememberSaveable {
        mutableStateOf(
            initialToAccountId
                ?: accounts.firstOrNull { it.id != fromId }?.id
                ?: 0L
        )
    }
    var amount by rememberSaveable { mutableStateOf(initialAmountText) }
    var note by rememberSaveable { mutableStateOf(initialNote) }
    var selectedDateMillis by rememberSaveable {
        mutableStateOf(initialTimestamp ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(accounts) {
        if (accounts.none { it.id == fromId }) {
            fromId = accounts.firstOrNull()?.id ?: 0L
        }
        if (accounts.none { it.id == toId } || toId == fromId) {
            toId = accounts.firstOrNull { it.id != fromId }?.id ?: 0L
        }
    }

    val amountCents = parseAmountToCents(amount)
    val accountsValid = accounts.size >= 2 &&
        fromId > 0L &&
        toId > 0L &&
        fromId != toId
    val valid = accountsValid && amountCents != null && amountCents > 0L

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(onClick = onDismiss) {
                    Text("取消")
                }
            }

            Text(
                text = "转出账户",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AccountChips(
                accounts = accounts,
                selectedId = fromId,
                onSelect = { account ->
                    fromId = account.id
                    if (toId == fromId) {
                        toId = accounts.firstOrNull { it.id != fromId }?.id ?: 0L
                    }
                }
            )

            Text(
                text = "转入账户",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AccountChips(
                accounts = accounts,
                selectedId = toId,
                onSelect = { toId = it.id }
            )

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("转账金额") },
                leadingIcon = { Text("¥") },
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                isError = amount.isNotBlank() && (amountCents == null || amountCents <= 0L),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                )
            )

            DateField(
                millis = selectedDateMillis,
                onClick = { showDatePicker = true }
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("备注（选填）") },
                shape = RoundedCornerShape(16.dp),
                singleLine = true
            )

            if (accounts.size < 2) {
                Text(
                    text = "至少需要两个账户",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else if (fromId == toId) {
                Text(
                    text = "转出和转入账户不能相同",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            GlassPrimaryButton(
                onClick = {
                    val cents = amountCents
                    if (accountsValid && cents != null && cents > 0L) {
                        onSave(fromId, toId, cents, note, selectedDateMillis)
                        onDismiss()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                enabled = valid
            ) {
                Text("保存")
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    if (showDatePicker) {
        OperationDatePickerDialog(
            selectedMillis = selectedDateMillis,
            onDismiss = { showDatePicker = false },
            onSelect = {
                selectedDateMillis = it
                showDatePicker = false
            }
        )
    }
}

@Composable
private fun AccountChips(
    accounts: List<AccountUiItem>,
    selectedId: Long,
    onSelect: (AccountUiItem) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(accounts, key = { it.id }) { account ->
            FilterChip(
                selected = selectedId == account.id,
                onClick = { onSelect(account) },
                label = { Text(account.displayName) }
            )
        }
    }
}

@Composable
private fun DateField(
    millis: Long,
    onClick: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = formatEntryDate(millis),
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
            label = { Text("日期") },
            shape = RoundedCornerShape(16.dp),
            readOnly = true,
            singleLine = true
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(onClick = onClick)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OperationDatePickerDialog(
    selectedMillis: Long,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = toDatePickerMillis(selectedMillis)
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let {
                        onSelect(fromDatePickerMillis(it))
                    }
                }
            ) {
                Text("确定")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}
