package com.simplebook.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import android.provider.OpenableColumns
import android.widget.Toast
import com.simplebook.data.ImportOutcome
import com.simplebook.ui.model.RecordType
import com.simplebook.ui.model.UiEntry
import com.simplebook.ui.screens.CategoryManageSheet
import com.simplebook.ui.screens.HomeScreen
import com.simplebook.ui.screens.ImportReviewScreen
import com.simplebook.ui.screens.InitialDepositDialog
import com.simplebook.ui.screens.MonthlyBudgetDialog
import com.simplebook.ui.screens.RecordSheet
import com.simplebook.ui.screens.SettingsScreen
import com.simplebook.ui.screens.StatsScreen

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
    val importState by viewModel.importState.collectAsState()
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

    val pickScreenshots = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importFromScreenshots(uris)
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
            onDelete = { id -> viewModel.deleteCategory(id) },
            onDismiss = { showCategoryManager = false }
        )
    }

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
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

    if (importState !is ImportUiState.Idle) {
        BackHandler { viewModel.cancelImport() }
        ImportReviewScreen(
            state = importState,
            expenseCategories = uiState.expenseCategories,
            incomeCategories = uiState.incomeCategories,
            onToggle = viewModel::toggleImportCandidate,
            onSelectAll = viewModel::setAllImportCandidatesSelected,
            onUpdate = viewModel::updateImportCandidate,
            onRemove = viewModel::removeImportCandidate,
            onSave = {
                viewModel.saveImportCandidates { count ->
                    Toast.makeText(context, "已保存 $count 笔", Toast.LENGTH_SHORT).show()
                }
            },
            onCancel = viewModel::cancelImport
        )
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                bottomItems.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label
                            )
                        },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)

        when (selectedTab) {
            0 -> HomeScreen(
                monthExpenseText = uiState.homeMonthExpenseText,
                isOverBudget = uiState.isOverBudget,
                budgetText = uiState.budgetText,
                dayGroups = uiState.dayGroups,
                onRecordClick = { pendingRecordType = it },
                onEntryClick = { editingEntry = it },
                onDeleteEntry = { id -> viewModel.deleteRecord(id) },
                onImportScreenshot = {
                    pickScreenshots.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = contentModifier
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
                modifier = contentModifier
            )
            else -> SettingsScreen(
                initialDepositText = uiState.initialBalanceText,
                budgetText = uiState.budgetText,
                onEditInitialDeposit = { showInitialDeposit = true },
                onEditBudget = { showBudgetDialog = true },
                onManageCategories = { showCategoryManager = true },
                onBackup = { backupLauncher.launch("scallionbook-backup.json") },
                onRestore = { showRestoreConfirm = true },
                modifier = contentModifier
            )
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
