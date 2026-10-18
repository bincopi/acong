package com.simplebook.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.provider.OpenableColumns
import android.widget.Toast
import com.simplebook.data.ImportOutcome
import com.simplebook.ui.model.RecordType
import com.simplebook.ui.model.UiEntry
import com.simplebook.ui.screens.CategoryManageSheet
import com.simplebook.ui.screens.HomeScreen
import com.simplebook.ui.screens.InitialDepositDialog
import com.simplebook.ui.screens.MonthlyBudgetDialog
import com.simplebook.ui.screens.RecordSheet
import com.simplebook.ui.screens.SettingsScreen
import com.simplebook.ui.screens.StatsScreen
import com.simplebook.ui.screens.WebDavDialog
import com.simplebook.ui.theme.LiquidBackground
import com.simplebook.ui.theme.LocalGlassHaze
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild

private data class BottomItem(
    val label: String,
    val icon: ImageVector
)

private val bottomItems = listOf(
    BottomItem("首页", Icons.Filled.Home),
    BottomItem("统计", Icons.Filled.List),
    BottomItem("设置", Icons.Filled.Settings)
)

/** 让「正在编辑的记录」在转屏/系统重建后还能恢复 */
private val uiEntrySaver: Saver<UiEntry?, Any> = Saver(
    save = { entry ->
        entry?.let {
            arrayListOf<Any>(
                it.id,
                it.type.name,
                it.amountText,
                it.category,
                it.note,
                it.timestamp
            )
        }
    },
    restore = { saved ->
        val values = saved as? List<*> ?: return@Saver null
        val id = values.getOrNull(0) as? Long ?: return@Saver null
        val typeName = values.getOrNull(1) as? String ?: return@Saver null
        val amountText = values.getOrNull(2) as? String ?: return@Saver null
        val category = values.getOrNull(3) as? String ?: return@Saver null
        val note = values.getOrNull(4) as? String ?: return@Saver null
        val timestamp = values.getOrNull(5) as? Long ?: return@Saver null
        UiEntry(
            id = id,
            type = runCatching { RecordType.valueOf(typeName) }.getOrNull()
                ?: return@Saver null,
            amountText = amountText,
            category = category,
            note = note,
            timestamp = timestamp
        )
    }
)

@Composable
fun MainScreen(viewModel: LedgerViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var pendingRecordType by rememberSaveable { mutableStateOf<RecordType?>(null) }
    var editingEntry by rememberSaveable(stateSaver = uiEntrySaver) {
        mutableStateOf<UiEntry?>(null)
    }
    var showInitialDeposit by rememberSaveable { mutableStateOf(false) }
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }
    var showCategoryManager by rememberSaveable { mutableStateOf(false) }
    var showRestoreConfirm by rememberSaveable { mutableStateOf(false) }
    var showWebDavDialog by rememberSaveable { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Message -> snackbarHostState.showSnackbar(event.text)
                is UiEvent.Deleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "已删除这笔记录",
                        actionLabel = "撤销",
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restoreRecord(event.entry)
                    }
                }
            }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCsv { csv ->
                if (csv == null) {
                    Toast.makeText(context, "导出失败", Toast.LENGTH_SHORT).show()
                } else {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(csv.toByteArray(Charsets.UTF_8))
                        }
                        Toast.makeText(context, "已导出 CSV", Toast.LENGTH_SHORT).show()
                    } catch (_: Exception) {
                        Toast.makeText(context, "导出失败：无法写入文件", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup { json ->
                if (json == null) {
                    Toast.makeText(context, "导出备份失败：无法生成备份数据", Toast.LENGTH_SHORT).show()
                    return@exportBackup
                }
                try {
                    val output = context.contentResolver.openOutputStream(uri)
                    if (output == null) {
                        Toast.makeText(context, "导出备份失败：无法写入文件", Toast.LENGTH_SHORT).show()
                    } else {
                        output.use { stream -> stream.write(json.toByteArray(Charsets.UTF_8)) }
                        val name = queryDisplayName(context, uri) ?: "备份文件"
                        Toast.makeText(context, "备份成功：$name", Toast.LENGTH_SHORT).show()
                    }
                } catch (_: Exception) {
                    Toast.makeText(context, "导出备份失败", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                if (text.isNullOrBlank()) {
                    Toast.makeText(
                        context,
                        "恢复失败：备份文件为空，原有数据未改动",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    viewModel.importBackup(text) { outcome ->
                        val message = when (outcome) {
                            is ImportOutcome.Success -> {
                                val categoryPart = if (outcome.summary.categoryCount >= 0) {
                                    "、${outcome.summary.categoryCount} 个分类"
                                } else {
                                    ""
                                }
                                "恢复成功：${outcome.summary.recordCount} 条记录$categoryPart"
                            }
                            is ImportOutcome.Failure ->
                                "恢复失败：${outcome.message}（原有数据未改动）"
                        }
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (_: Exception) {
                Toast.makeText(
                    context,
                    "恢复失败：无法读取文件，原有数据未改动",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    pendingRecordType?.let { type ->
        RecordSheet(
            initialType = type,
            expenseCategories = uiState.expenseCategories,
            incomeCategories = uiState.incomeCategories,
            title = "记一笔",
            onSave = { saveType, cents, category, note, occurredAt ->
                viewModel.addRecord(
                    type = saveType,
                    amountCents = cents,
                    category = category,
                    note = note,
                    occurredAt = occurredAt
                )
            },
            onDismiss = { pendingRecordType = null }
        )
    }

    editingEntry?.let { entry ->
        RecordSheet(
            initialType = entry.type,
            expenseCategories = uiState.expenseCategories,
            incomeCategories = uiState.incomeCategories,
            initialAmountText = entry.amountText,
            initialNote = entry.note,
            initialCategory = entry.category,
            initialTimestamp = entry.timestamp,
            title = "编辑记录",
            onSave = { saveType, cents, category, note, occurredAt ->
                viewModel.updateRecord(
                    id = entry.id,
                    type = saveType,
                    amountCents = cents,
                    category = category,
                    note = note,
                    occurredAt = occurredAt
                )
            },
            onDismiss = { editingEntry = null }
        )
    }

    if (showInitialDeposit) {
        InitialDepositDialog(
            currentText = uiState.initialBalanceText,
            onDismiss = { showInitialDeposit = false },
            onConfirm = { cents -> viewModel.setInitialBalance(cents) }
        )
    }

    if (showBudgetDialog) {
        MonthlyBudgetDialog(
            currentText = if (uiState.budgetCents > 0L) uiState.budgetText else "0.00",
            onDismiss = { showBudgetDialog = false },
            onConfirm = { cents -> viewModel.setMonthlyBudget(cents) }
        )
    }

    if (showCategoryManager) {
        CategoryManageSheet(
            categories = uiState.expenseCategoryItems,
            onAdd = { name -> viewModel.addExpenseCategory(name) },
            onRename = { id, name, callback -> viewModel.renameCategory(id, name, callback) },
            onMerge = { source, target -> viewModel.mergeCategory(source, target) },
            onDelete = { id -> viewModel.deleteCategory(id) },
            onDismiss = { showCategoryManager = false }
        )
    }

    if (showWebDavDialog) {
        WebDavDialog(
            initial = viewModel.currentWebDavConfig(),
            onDismiss = { showWebDavDialog = false },
            onSave = { config ->
                viewModel.saveWebDavConfig(config)
                showWebDavDialog = false
            },
            onTest = { config, callback -> viewModel.testWebDav(config, callback) },
            onUpload = { config, callback -> viewModel.uploadToWebDav(config, callback) },
            onDownload = { config, callback -> viewModel.downloadFromWebDav(config, callback) }
        )
    }

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            title = { Text("恢复备份") },
            text = {
                Text(
                    "恢复会用备份文件覆盖当前的全部数据（记录、初始存款、预算、自定义分类），" +
                        "并且无法撤销。\n\n建议先在「设置 - 导出备份」保存一份当前数据。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestoreConfirm = false
                        restoreLauncher.launch(arrayOf("application/json", "*/*"))
                    }
                ) {
                    Text("选择备份文件")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }

    val hazeState = remember { HazeState() }

    CompositionLocalProvider(LocalGlassHaze provides hazeState) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 模糊源：整页背景 + 内容，玻璃面板会把它们磨砂化
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .haze(hazeState)
            ) {
                LiquidBackground()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    when (selectedTab) {
                        0 -> HomeScreen(
                            monthExpenseText = uiState.homeMonthExpenseText,
                            isOverBudget = uiState.isOverBudget,
                            budgetText = uiState.budgetText,
                            dayGroups = uiState.dayGroups,
                            onRecordClick = { pendingRecordType = it },
                            onEntryClick = { editingEntry = it },
                            onDeleteEntry = { id -> viewModel.deleteRecord(id) },
                            modifier = Modifier.fillMaxSize()
                        )
                        1 -> StatsScreen(
                            monthLabel = uiState.statsMonthLabel,
                            expenseTotalText = uiState.statsExpenseTotalText,
                            incomeTotalText = uiState.statsIncomeTotalText,
                            expenseStats = uiState.statsExpenseCategories,
                            incomeStats = uiState.statsIncomeCategories,
                            balanceText = uiState.balanceText,
                            initialBalanceText = uiState.initialBalanceText,
                            dailyAverageText = uiState.statsDailyAverageText,
                            onPreviousMonth = { viewModel.previousMonth() },
                            onNextMonth = { viewModel.nextMonth() },
                            modifier = Modifier.fillMaxSize()
                        )
                        else -> SettingsScreen(
                            initialDepositText = uiState.initialBalanceText,
                            budgetText = uiState.budgetText,
                            autoBackupText = uiState.autoBackupText,
                            autoBackupDirText = uiState.autoBackupDirText,
                            webDavConfigured = uiState.webDavConfigured,
                            onEditInitialDeposit = { showInitialDeposit = true },
                            onEditBudget = { showBudgetDialog = true },
                            onManageCategories = { showCategoryManager = true },
                            onBackup = { backupLauncher.launch("scallionbook-backup.json") },
                            onRestore = { showRestoreConfirm = true },
                            onBackupNow = { viewModel.backupNow() },
                            onExportCsv = { csvLauncher.launch("一把小葱-记账明细.csv") },
                            onWebDav = { showWebDavDialog = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            GlassNavBar(
                selected = selectedTab,
                onSelect = { selectedTab = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 26.dp)
                    .padding(bottom = 10.dp)
            )

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 92.dp)
            )
        }
    }
}

/** 悬浮在底部的玻璃导航条（胶囊形） */
@Composable
private fun GlassNavBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val hazeState = LocalGlassHaze.current
    val shape = RoundedCornerShape(32.dp)
    val fill = if (dark) Color(0xFF13251B).copy(alpha = 0.66f) else Color.White.copy(alpha = 0.66f)
    val glass = if (hazeState != null) {
        Modifier.hazeChild(
            state = hazeState,
            shape = shape,
            style = HazeStyle(tint = fill, blurRadius = 28.dp, noiseFactor = 0.04f)
        )
    } else {
        Modifier
    }
    val borderBrush = if (dark) {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.04f)))
    } else {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.30f)))
    }

    Row(
        modifier = modifier
            .then(glass)
            .shadow(
                elevation = 22.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.18f)
            )
            .clip(shape)
            .background(if (dark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.14f))
            .border(1.dp, borderBrush, shape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        bottomItems.forEachIndexed { index, item ->
            val active = index == selected
            Row(
                modifier = Modifier
                    .height(46.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        if (active) MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.26f else 0.14f)
                        else Color.Transparent
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = if (active) 16.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    modifier = Modifier.size(20.dp),
                    tint = if (active) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (active) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private fun queryDisplayName(
    context: android.content.Context,
    uri: android.net.Uri
): String? {
    return try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else {
                null
            }
        }
    } catch (_: Exception) {
        uri.lastPathSegment
    }
}
