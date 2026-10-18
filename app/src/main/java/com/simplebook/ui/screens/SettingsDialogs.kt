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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.simplebook.ui.model.CategoryItem
import com.simplebook.data.WebDavConfig
import java.math.BigDecimal

@Composable
fun InitialDepositDialog(
    currentText: String,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var input by remember { mutableStateOf(currentText) }
    val cents = parseAmountToCents(input)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        title = { Text("修改初始存款") },
        text = {
            Column {
                Text(
                    text = "用于计算当前结余：初始存款 + 收入 - 支出",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("金额（元）") },
                    leadingIcon = { Text("¥") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    isError = input.isNotBlank() && (cents == null || cents < 0L),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val value = cents
                    if (value != null && value >= 0L) {
                        onConfirm(value)
                        onDismiss()
                    }
                },
                enabled = cents != null && cents >= 0L
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}


@Composable
fun MonthlyBudgetDialog(
    currentText: String,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    var input by remember { mutableStateOf(currentText) }
    val cents = parseAmountToCents(input)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        title = { Text("设置月度预算") },
        text = {
            Column {
                Text(
                    text = "预算按自然月统计，超支时会提醒",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("金额（元）") },
                    leadingIcon = { Text("¥") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    isError = input.isNotBlank() && (cents == null || cents < 0L),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val value = cents
                    if (value != null && value >= 0L) {
                        onConfirm(value)
                        onDismiss()
                    }
                },
                enabled = cents != null && cents >= 0L
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryManageSheet(
    categories: List<CategoryItem>,
    onAdd: (String) -> Unit,
    onRename: (Long, String, (Boolean) -> Unit) -> Unit,
    onMerge: (Long, Long) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<CategoryItem?>(null) }
    var deleting by remember { mutableStateOf<CategoryItem?>(null) }
    var editName by remember { mutableStateOf("") }
    var editError by remember { mutableStateOf<String?>(null) }
    val trimmedName = newName.trim()
    val duplicated = trimmedName.isNotEmpty() && categories.any { it.name == trimmedName }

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
                text = "支出分类",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("新分类名称") },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    isError = duplicated,
                    supportingText = if (duplicated) {
                        { Text("已存在同名分类") }
                    } else {
                        null
                    }
                )
                Button(
                    onClick = {
                        if (trimmedName.isNotEmpty() && !duplicated) {
                            onAdd(trimmedName)
                            newName = ""
                        }
                    },
                    enabled = trimmedName.isNotEmpty() && !duplicated
                ) {
                    Text("添加")
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.height(320.dp)
            ) {
                items(categories, key = { it.id }) { category ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !category.isSystem) {
                                editing = category
                                editName = category.name
                                editError = null
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = category.name,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        if (category.isSystem) {
                            Text(
                                text = "内置",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "编辑 ›",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    // 编辑分类：改名 / 合并到其他分类（历史记录会跟着走）/ 删除
    editing?.let { target ->
        val others = categories.filter { it.id != target.id }
        AlertDialog(
            onDismissRequest = { editing = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            title = { Text("编辑分类「${target.name}」") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it; editError = null },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("分类名称") },
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true
                    )
                    editError?.let { error ->
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (others.isNotEmpty()) {
                        Text(
                            text = "合并到其他分类（历史记录一起移动）：",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(
                            modifier = Modifier
                                .heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            others.forEach { other ->
                                TextButton(
                                    onClick = {
                                        onMerge(target.id, other.id)
                                        editing = null
                                    }
                                ) {
                                    Text("合并到「${other.name}」")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = editName.trim()
                        if (name.isEmpty()) {
                            editError = "名称不能为空"
                        } else {
                            onRename(target.id, name) { ok ->
                                if (ok) editing = null else editError = "重命名失败：名称重复或分类不存在"
                            }
                        }
                    }
                ) {
                    Text("重命名")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            deleting = target
                            editing = null
                        }
                    ) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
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
            tonalElevation = 0.dp,
            title = { Text("删除分类「${target.name}」？") },
            text = {
                Text("删除后该分类不再出现在记账选项中，已有记录会保留分类名称。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(target.id)
                        deleting = null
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

/**
 * WebDAV 网盘备份配置：坚果云 / Nextcloud 等。
 * 密码保存在应用私有目录（未额外加密），建议使用网盘的「应用密码」而不是登录密码。
 */
@Composable
fun WebDavDialog(
    initial: WebDavConfig?,
    onDismiss: () -> Unit,
    onSave: (WebDavConfig) -> Unit,
    onTest: (WebDavConfig, (String?) -> Unit) -> Unit,
    onUpload: (WebDavConfig, (String?) -> Unit) -> Unit,
    onDownload: (WebDavConfig, (Boolean, String?) -> Unit) -> Unit
) {
    var server by rememberSaveable {
        mutableStateOf(initial?.serverUrl ?: "https://dav.jianguoyun.com/dav/")
    }
    var user by rememberSaveable { mutableStateOf(initial?.username.orEmpty()) }
    var password by rememberSaveable { mutableStateOf(initial?.password.orEmpty()) }
    var remotePath by rememberSaveable {
        mutableStateOf(initial?.remotePath ?: "ledger-backup.json")
    }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    val config = WebDavConfig(server, user, password, remotePath)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        title = { Text("WebDAV 网盘备份") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "坚果云：服务器填 https://dav.jianguoyun.com/dav/，密码用「应用密码」。远程路径可只填文件名；使用子目录时请先在网盘创建文件夹。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = server,
                    onValueChange = { server = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("服务器地址") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true
                )
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("账号") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("应用密码") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
                OutlinedTextField(
                    value = remotePath,
                    onValueChange = { remotePath = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("远程文件路径") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true
                )
                if (status.isNotBlank()) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status.startsWith("失败")) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        enabled = !busy && config.isValid,
                        onClick = {
                            busy = true
                            onTest(config) { error ->
                                busy = false
                                status = if (error == null) "连接成功" else "失败：$error"
                            }
                        }
                    ) {
                        Text("测试连接")
                    }
                    TextButton(
                        enabled = !busy && config.isValid,
                        onClick = {
                            busy = true
                            onUpload(config) { error ->
                                busy = false
                                status = if (error == null) "已上传到网盘" else "失败：$error"
                            }
                        }
                    ) {
                        Text("立即上传")
                    }
                }
                TextButton(
                    enabled = !busy && config.isValid,
                    onClick = { showRestoreConfirm = true }
                ) {
                    Text("从云端恢复（覆盖本机）", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(config) },
                enabled = config.isValid
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            title = { Text("从云端恢复？") },
            text = {
                Text("这会用云端的 JSON 覆盖本机记录、预算和分类。恢复前会自动在本机保存一份当前账本备份。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestoreConfirm = false
                        busy = true
                        onDownload(config) { ok, error ->
                            busy = false
                            status = if (ok) "已从云端恢复" else "失败：${error ?: "未知错误"}"
                        }
                    }
                ) {
                    Text("恢复", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }
}

private fun parseAmountToCents(text: String): Long? {
    val clean = text.replace(",", "").replace("¥", "").trim()
    if (clean.isEmpty()) return null
    return try {
        val decimal = BigDecimal(clean)
        if (decimal < BigDecimal.ZERO) null else decimal.movePointRight(2).longValueExact()
    } catch (_: ArithmeticException) {
        null
    } catch (_: NumberFormatException) {
        null
    }
}
