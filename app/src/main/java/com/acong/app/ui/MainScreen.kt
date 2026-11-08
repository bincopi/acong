package com.acong.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.dp
import android.provider.OpenableColumns
import android.widget.Toast
import com.acong.app.data.ImportOutcome
import com.acong.app.ui.model.RecordType
import com.acong.app.ui.model.UiEntry
import com.acong.app.ui.screens.AccountManageSheet
import com.acong.app.ui.screens.AccountsScreen
import com.acong.app.ui.screens.CategoryManageSheet
import com.acong.app.ui.screens.HomeScreen
import com.acong.app.ui.screens.MonthlyBudgetDialog
import com.acong.app.ui.screens.RecordSheet
import com.acong.app.ui.screens.SettingsScreen
import com.acong.app.ui.screens.StatsScreen
import com.acong.app.ui.screens.TotalBalanceDialog
import com.acong.app.ui.screens.TransferSheet
import com.acong.app.ui.screens.WebDavDialog
import com.acong.app.ui.theme.LiquidBackground
import com.acong.app.ui.theme.LocalGlassHaze
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild

private data class BottomItem(
    val label: String,
    val icon: ImageVector
)

// 底栏是「首页 / 统计 / ＋ / 账户 / 设置」五格等宽，＋ 正好在正中。
// 第 4 格以前是「余额」，点开只是弹校准框——导航栏里放写操作语义不对，
// 而且账户管理、新建转账当时没有任何入口；现在改成真正的账户页。
private val bottomItems = listOf(
    BottomItem("首页", Icons.Filled.Home),
    BottomItem("统计", Icons.AutoMirrored.Filled.List),
    BottomItem("账户", Icons.Filled.AccountBox),
    BottomItem("设置", Icons.Filled.Settings)
)

/** 让「正在编辑的记录」在转屏/系统重建后还能恢复 */
private val uiEntrySaver: Saver<UiEntry?, Any> = Saver(
    save = { entry ->
        entry?.let {
            arrayListOf<Any>(
                it.id,
                it.accountId,
                it.destinationAccountId,
                it.type.name,
                it.amountCents,
                it.amountText,
                it.category,
                it.note,
                it.timestamp,
                it.accountName,
                it.destinationAccountName
            )
        }
    },
    restore = { saved ->
        val values = saved as? List<*> ?: return@Saver null
        val id = values.getOrNull(0) as? Long ?: return@Saver null
        val accountId = values.getOrNull(1) as? Long ?: return@Saver null
        val destinationAccountId = values.getOrNull(2) as? Long ?: 0L
        val typeName = values.getOrNull(3) as? String ?: return@Saver null
        val amountCents = values.getOrNull(4) as? Long ?: return@Saver null
        val amountText = values.getOrNull(5) as? String ?: return@Saver null
        val category = values.getOrNull(6) as? String ?: return@Saver null
        val note = values.getOrNull(7) as? String ?: return@Saver null
        val timestamp = values.getOrNull(8) as? Long ?: return@Saver null
        val accountName = values.getOrNull(9) as? String ?: return@Saver null
        val destinationAccountName = values.getOrNull(10) as? String ?: return@Saver null
        UiEntry(
            id = id,
            accountId = accountId,
            destinationAccountId = destinationAccountId,
            type = runCatching { RecordType.valueOf(typeName) }.getOrNull()
                ?: return@Saver null,
            amountCents = amountCents,
            amountText = amountText,
            category = category,
            note = note,
            timestamp = timestamp,
            accountName = accountName,
            destinationAccountName = destinationAccountName
        )
    }
)

@Composable
fun MainScreen(viewModel: LedgerViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    // ActivityResult 回调运行在主线程，大账本时整文件读写会卡 UI 甚至 ANR
    val ioScope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var pendingRecordType by rememberSaveable { mutableStateOf<RecordType?>(null) }
    var editingEntry by rememberSaveable(stateSaver = uiEntrySaver) {
        mutableStateOf<UiEntry?>(null)
    }
    var showBalanceDialog by rememberSaveable { mutableStateOf(false) }
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }
    var showCategoryManager by rememberSaveable { mutableStateOf(false) }
    var showAccountManager by rememberSaveable { mutableStateOf(false) }
    var showNewTransfer by rememberSaveable { mutableStateOf(false) }
    var showRestoreConfirm by rememberSaveable { mutableStateOf(false) }
    var showWebDavDialog by rememberSaveable { mutableStateOf(false) }

    // 在统计/设置页按返回键先回首页，而不是直接退出应用。
    // 弹窗和 sheet 会自己消费返回事件，这里只处理 tab 层级。
    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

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
                        viewModel.restoreRecord(event.entry, event.generation)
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
                    ioScope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            runCatching {
                                context.contentResolver.openOutputStream(uri)?.use { stream ->
                                    stream.write(csv.toByteArray(Charsets.UTF_8))
                                } ?: error("无法打开输出流")
                            }.isSuccess
                        }
                        Toast.makeText(
                            context,
                            if (ok) "已导出 CSV" else "导出失败：无法写入文件",
                            Toast.LENGTH_SHORT
                        ).show()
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
                ioScope.launch {
                    val name = queryDisplayName(context, uri) ?: "备份文件"
                    val ok = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openOutputStream(uri)?.use { stream ->
                                stream.write(json.toByteArray(Charsets.UTF_8))
                            } ?: error("无法打开输出流")
                        }.isSuccess
                    }
                    Toast.makeText(
                        context,
                        if (ok) "备份成功：$name" else "导出备份失败：无法写入文件",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ioScope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)
                            ?.bufferedReader()
                            ?.use { it.readText() }
                    }.getOrNull()
                }
                if (text == null) {
                    Toast.makeText(
                        context,
                        "恢复失败：无法读取文件，原有数据未改动",
                        Toast.LENGTH_LONG
                    ).show()
                } else if (text.isBlank()) {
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
                                "恢复成功：${outcome.summary.recordCount} 条记录$categoryPart、" +
                                    "${outcome.summary.accountCount} 个账户"
                            }
                            is ImportOutcome.Failure ->
                                "恢复失败：${outcome.message}（原有数据未改动）"
                        }
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    pendingRecordType?.let { type ->
        RecordSheet(
            initialType = type,
            initialAccountId = uiState.defaultAccountId ?: 0L,
            expenseCategories = uiState.expenseCategories,
            incomeCategories = uiState.incomeCategories,
            title = "记一笔",
            onSave = { saveType, accountId, cents, category, note, occurredAt ->
                viewModel.addRecord(
                    accountId = accountId,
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
        when (entry.type) {
            RecordType.EXPENSE,
            RecordType.INCOME -> RecordSheet(
                initialType = entry.type,
                initialAccountId = entry.accountId,
                expenseCategories = uiState.expenseCategories,
                incomeCategories = uiState.incomeCategories,
                initialAmountText = entry.amountText,
                initialNote = entry.note,
                initialCategory = entry.category,
                initialTimestamp = entry.timestamp,
                title = "编辑记录",
                onSave = { saveType, accountId, cents, category, note, occurredAt ->
                    viewModel.updateRecord(
                        id = entry.id,
                        accountId = accountId,
                        type = saveType,
                        amountCents = cents,
                        category = category,
                        note = note,
                        occurredAt = occurredAt
                    )
                },
                onDismiss = { editingEntry = null }
            )
            RecordType.TRANSFER -> TransferSheet(
                accounts = uiState.accounts,
                initialFromAccountId = entry.accountId,
                initialToAccountId = entry.destinationAccountId,
                initialAmountText = entry.amountText,
                initialNote = entry.note,
                initialTimestamp = entry.timestamp,
                title = "编辑转账",
                onSave = { fromId, toId, cents, note, occurredAt ->
                    viewModel.updateTransfer(
                        id = entry.id,
                        fromAccountId = fromId,
                        toAccountId = toId,
                        amountCents = cents,
                        note = note,
                        occurredAt = occurredAt
                    )
                },
                onDismiss = { editingEntry = null }
            )
            RecordType.BALANCE_ADJUSTMENT -> Unit
        }
    }

    if (showBalanceDialog) {
        TotalBalanceDialog(
            currentText = uiState.balanceText,
            onDismiss = { showBalanceDialog = false },
            onConfirm = { cents -> viewModel.setTotalBalance(cents) }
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

    if (showAccountManager) {
        AccountManageSheet(
            accounts = uiState.accounts,
            onAdd = { name, type, cents, callback ->
                viewModel.addAccount(name, type, cents, callback)
            },
            onUpdate = { id, name, type, cents, callback ->
                viewModel.updateAccount(id, name, type, cents, callback)
            },
            onDelete = { id, callback -> viewModel.deleteAccount(id, callback) },
            onDismiss = { showAccountManager = false }
        )
    }

    // 新建转账：只从账户页进来。编辑已有转账仍走 editingEntry 那一支。
    if (showNewTransfer) {
        TransferSheet(
            accounts = uiState.accounts,
            title = "新建转账",
            onSave = { fromId, toId, cents, note, occurredAt ->
                viewModel.addTransfer(fromId, toId, cents, note, occurredAt)
            },
            onDismiss = { showNewTransfer = false }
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
                    "恢复会用备份文件覆盖当前的全部数据（记录、账户、预算、自定义分类），" +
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .haze(hazeState)
            ) {
                LiquidBackground()
            }

            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .statusBarsPadding()
                ) {
                    // 用 SaveableStateHolder 保住每个 tab 自己的 rememberSaveable：
                    // 否则切走再回来，首页的搜索词、统计页的金额隐藏状态都会被重置
                    val tabStateHolder = rememberSaveableStateHolder()
                    tabStateHolder.SaveableStateProvider(selectedTab) {
                    when (selectedTab) {
                        0 -> HomeScreen(
                            monthExpenseText = uiState.homeMonthExpenseText,
                            budgetText = uiState.budgetText,
                            budgetUsedFraction = uiState.budgetUsedFraction,
                            isOverBudget = uiState.isOverBudget,
                            daysLeftInMonth = uiState.daysLeftInMonth,
                            dayGroups = uiState.dayGroups,
                            onEntryClick = { editingEntry = it },
                            onDeleteEntry = { id -> viewModel.deleteRecord(id) },
                            amountsHidden = uiState.amountsHidden,
                            onToggleAmounts = { viewModel.toggleAmountsHidden() },
                            modifier = Modifier.fillMaxSize()
                        )
                        1 -> StatsScreen(
                            monthLabel = uiState.statsMonthLabel,
                            expenseTotalText = uiState.statsExpenseTotalText,
                            incomeTotalText = uiState.statsIncomeTotalText,
                            expenseStats = uiState.statsExpenseCategories,
                            incomeStats = uiState.statsIncomeCategories,
                            dailyAverageText = uiState.statsDailyAverageText,
                            onPreviousMonth = { viewModel.previousMonth() },
                            onNextMonth = { viewModel.nextMonth() },
                            amountsHidden = uiState.amountsHidden,
                            onToggleAmounts = { viewModel.toggleAmountsHidden() },
                            modifier = Modifier.fillMaxSize()
                        )
                        2 -> AccountsScreen(
                            accounts = uiState.accounts,
                            totalBalanceText = uiState.balanceText,
                            amountsHidden = uiState.amountsHidden,
                            onToggleAmounts = { viewModel.toggleAmountsHidden() },
                            onManageAccounts = { showAccountManager = true },
                            onNewTransfer = { showNewTransfer = true },
                            onEditBalance = { showBalanceDialog = true },
                            modifier = Modifier.fillMaxSize()
                        )
                        else -> SettingsScreen(
                            totalBalanceText = uiState.balanceText,
                            budgetText = uiState.budgetText,
                            manualBackupDirText = uiState.manualBackupDirText,
                            webDavConfigured = uiState.webDavConfigured,
                            onEditBalance = { showBalanceDialog = true },
                            onEditBudget = { showBudgetDialog = true },
                            onManageCategories = { showCategoryManager = true },
                            onBackup = { backupLauncher.launch("acong-backup.json") },
                            onRestore = { showRestoreConfirm = true },
                            onBackupNow = { viewModel.backupNow() },
                            onExportCsv = { csvLauncher.launch("啊葱-记账明细.csv") },
                            onWebDav = { showWebDavDialog = true },
                            amountsHidden = uiState.amountsHidden,
                            onToggleAmounts = { viewModel.toggleAmountsHidden() },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    }
                }

                PersistentBottomBar(
                    selected = selectedTab,
                    onSelect = { selectedTab = it },
                    onAddRecord = { pendingRecordType = RecordType.EXPENSE },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 94.dp)
            )
        }
    }
}

/** 固定底栏：常驻布局，不再悬浮遮挡页面内容。 */
@Composable
private fun PersistentBottomBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    onAddRecord: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val hazeState = LocalGlassHaze.current
    val fill = if (dark) Color(0xFF102219).copy(alpha = 0.88f) else Color(0xFFF7FBF7).copy(alpha = 0.92f)
    val glass = if (hazeState != null) {
        Modifier.hazeChild(
            state = hazeState,
            shape = RectangleShape,
            style = HazeStyle(tint = fill, blurRadius = 24.dp, noiseFactor = 0.03f)
        )
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .then(glass)
            .background(fill)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomBarItem(
                item = bottomItems[0],
                selected = selected == 0,
                onClick = { onSelect(0) },
                modifier = Modifier.weight(1f)
            )
            BottomBarItem(
                item = bottomItems[1],
                selected = selected == 1,
                onClick = { onSelect(1) },
                modifier = Modifier.weight(1f)
            )
            AddRecordButton(
                onClick = onAddRecord,
                modifier = Modifier.weight(1f)
            )
            BottomBarItem(
                item = bottomItems[2],
                selected = selected == 2,
                onClick = { onSelect(2) },
                modifier = Modifier.weight(1f)
            )
            BottomBarItem(
                item = bottomItems[3],
                selected = selected == 3,
                onClick = { onSelect(3) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomBarItem(
    item: BottomItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                else Color.Transparent
            )
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                modifier = Modifier.size(23.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(modifier = Modifier.height(5.dp))
    }
}

@Composable
private fun AddRecordButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "记一笔",
                modifier = Modifier.size(30.dp),
                tint = MaterialTheme.colorScheme.onPrimary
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
