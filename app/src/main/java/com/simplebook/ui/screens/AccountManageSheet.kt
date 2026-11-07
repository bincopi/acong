package com.simplebook.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.simplebook.data.AccountType
import com.simplebook.ui.model.AccountUiItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountManageSheet(
    accounts: List<AccountUiItem>,
    onAdd: (String, AccountType, Long, (Boolean) -> Unit) -> Unit,
    onUpdate: (Long, String, AccountType, Long, (Boolean) -> Unit) -> Unit,
    onDelete: (Long, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by rememberSaveable { mutableStateOf("") }
    var newType by rememberSaveable { mutableStateOf(AccountType.BANK_CARD) }
    var newInitial by rememberSaveable { mutableStateOf("0.00") }
    var editing by remember { mutableStateOf<AccountUiItem?>(null) }
    var deleting by remember { mutableStateOf<AccountUiItem?>(null) }
    var editName by remember { mutableStateOf("") }
    var editType by remember { mutableStateOf(AccountType.BANK_CARD) }
    var editInitial by remember { mutableStateOf("") }
    var editError by remember { mutableStateOf<String?>(null) }

    val newCents = parseAmountToCents(newInitial)
    val newDuplicate = newName.trim().let { name ->
        name.isNotEmpty() && accounts.any { it.name.equals(name, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .imePadding()
        ) {
            Text(
                text = "账户",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "${accounts.size} 个账户 · 每个账户独立计算余额",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.heightIn(max = 330.dp)
            ) {
                items(accounts, key = { it.id }) { account ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editing = account
                                editName = account.name
                                editType = account.type
                                editInitial = account.balanceText
                                editError = null
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = account.displayName,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = "当前余额 ¥${account.balanceText} · ${account.recordCount} 笔",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "编辑",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "添加账户",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(Modifier.height(8.dp))
            AccountTypeSelector(
                selected = newType,
                onSelect = { newType = it }
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("账户名称") },
                placeholder = { Text("例如：工资卡") },
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                isError = newDuplicate,
                supportingText = if (newDuplicate) {
                    { Text("已存在同名账户") }
                } else {
                    null
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newInitial,
                    onValueChange = { newInitial = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("当前余额") },
                    leadingIcon = { Text("¥") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    isError = newInitial.isNotBlank() && newCents == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                TextButton(
                    onClick = {
                        val cents = newCents ?: return@TextButton
                        onAdd(newName.trim(), newType, cents) { ok ->
                            if (ok) {
                                newName = ""
                                newInitial = "0.00"
                            }
                        }
                    },
                    enabled = newName.trim().isNotEmpty() && !newDuplicate && newCents != null
                ) {
                    Text("添加")
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    editing?.let { target ->
        val cents = parseAmountToCents(editInitial)
        val duplicate = editName.trim().let { name ->
            name.isNotEmpty() && accounts.any {
                it.id != target.id && it.name.equals(name, ignoreCase = true)
            }
        }
        AlertDialog(
            onDismissRequest = { editing = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("编辑「${target.name}」") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it; editError = null },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("账户名称") },
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                        isError = duplicate
                    )
                    AccountTypeSelector(
                        selected = editType,
                        onSelect = { editType = it }
                    )
                    OutlinedTextField(
                        value = editInitial,
                        onValueChange = { editInitial = it; editError = null },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("当前余额") },
                        leadingIcon = { Text("¥") },
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                        isError = editInitial.isNotBlank() && cents == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    if (duplicate) {
                        Text(
                            text = "已存在同名账户",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    editError?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val value = cents
                        if (value == null || duplicate) {
                            editError = "请检查名称和当前余额"
                        } else {
                            onUpdate(target.id, editName.trim(), editType, value) { ok ->
                                if (ok) {
                                    editing = null
                                } else {
                                    editError = "保存失败：名称重复或账户不存在"
                                }
                            }
                        }
                    }
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                Row {
                    if (accounts.size > 1 && target.recordCount == 0) {
                        TextButton(
                            onClick = {
                                deleting = target
                                editing = null
                            }
                        ) {
                            Text("删除", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { editing = null }) {
                        Text("取消")
                    }
                }
            }
        )
    }

    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("删除「${target.name}」？") },
            text = { Text("这个账户没有流水，删除后不会影响其他账户。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(target.id) { ok ->
                            if (ok) {
                                deleting = null
                            }
                        }
                    }
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun AccountTypeSelector(
    selected: AccountType,
    onSelect: (AccountType) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(AccountType.entries, key = { it.storageName }) { type ->
            FilterChip(
                selected = selected == type,
                onClick = { onSelect(type) },
                label = { Text(type.label) }
            )
        }
    }
}
