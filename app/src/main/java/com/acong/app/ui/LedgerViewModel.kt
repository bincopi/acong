package com.acong.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.acong.app.data.AccountEntity
import com.acong.app.data.AccountType
import com.acong.app.data.BackupManager
import com.acong.app.data.CategoryEntity
import com.acong.app.data.ImportOutcome
import com.acong.app.data.LedgerRepository
import com.acong.app.data.RecordEntity
import com.acong.app.data.WebDavClient
import com.acong.app.data.WebDavConfig
import com.acong.app.data.calculateAccountBalances
import com.acong.app.ui.model.CategoryItem
import com.acong.app.ui.model.CategoryStat
import com.acong.app.ui.model.DayGroup
import com.acong.app.ui.model.AccountUiItem
import com.acong.app.ui.model.RecordType
import com.acong.app.ui.model.UiEntry
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 一次性事件：Snackbar 提示、撤销删除等 */
sealed interface UiEvent {
    data class Message(val text: String, val isError: Boolean = false) : UiEvent
    /**
     * 删除后可撤销。generation 是删除时账本的世代号：恢复备份 / 云同步会换一代，
     * 此时旧事件对应的记录已不属于当前账本，撤销必须失效。
     */
    data class Deleted(val entry: UiEntry, val generation: Int) : UiEvent
}

data class LedgerUiState(
    val accounts: List<AccountUiItem> = emptyList(),
    val defaultAccountId: Long? = null,
    val balanceText: String = "0.00",
    val homeMonthExpenseText: String = "0.00",
    val dayGroups: List<DayGroup> = emptyList(),
    val expenseCategories: List<String> = emptyList(),
    val incomeCategories: List<String> = emptyList(),
    val expenseCategoryItems: List<CategoryItem> = emptyList(),
    val budgetCents: Long = 0L,
    val budgetText: String = "未设置",
    val isOverBudget: Boolean = false,
    /** 本月预算已用比例 0f..1f，进度条用；没设预算时为 null */
    val budgetUsedFraction: Float? = null,
    /** 本月已经过去的天数，用于「还剩 N 天」这类提示 */
    val daysLeftInMonth: Int = 0,
    val statsYear: Int = YearMonth.now().year,
    val statsMonthValue: Int = YearMonth.now().monthValue,
    val statsMonthLabel: String = "${YearMonth.now().year}年${YearMonth.now().monthValue}月",
    val statsExpenseTotalText: String = "0.00",
    val statsIncomeTotalText: String = "0.00",
    val statsDailyAverageText: String = "0.00",
    val statsExpenseCategories: List<CategoryStat> = emptyList(),
    val statsIncomeCategories: List<CategoryStat> = emptyList(),
    val manualBackupDirText: String = "",
    val webDavConfigured: Boolean = false,
    /** 金额隐藏是全局状态：首页、统计、设置三处必须一致，并持久化到下次启动 */
    val amountsHidden: Boolean = false
)

class LedgerViewModel(
    private val repository: LedgerRepository,
    private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(LedgerUiState())
    val uiState: StateFlow<LedgerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var selectedMonth: YearMonth = YearMonth.now()

    /** 每次整体替换账本（恢复备份、云端恢复）自增，用于让过期的撤销事件失效 */
    private var ledgerGeneration = 0
    private var manualBackupDirText: String = ""

    init {
        _uiState.value = _uiState.value.copy(
            amountsHidden = readAmountsHidden(),
            webDavConfigured = currentWebDavConfig() != null
        )
        viewModelScope.launch {
            try {
                repository.ensureCategoriesSeeded()
                repository.ensureAccountsSeeded()
            } catch (e: Exception) {
                _events.emit(UiEvent.Message("数据库初始化失败：${e.message ?: "未知错误"}", true))
            }
            refresh()
        }
    }

    private fun uiPrefs() = appContext.getSharedPreferences("ui", Context.MODE_PRIVATE)

    private fun readAmountsHidden(): Boolean = uiPrefs().getBoolean(KEY_AMOUNTS_HIDDEN, false)

    /** 三处页面共用一个开关，并跨启动记住 */
    fun toggleAmountsHidden() {
        val next = !_uiState.value.amountsHidden
        uiPrefs().edit().putBoolean(KEY_AMOUNTS_HIDDEN, next).apply()
        _uiState.value = _uiState.value.copy(amountsHidden = next)
    }

    /** 统一包一层：失败时给用户一个明确提示，而不是静默失败 */
    private fun launchGuarded(errorPrefix: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                _events.emit(
                    UiEvent.Message("$errorPrefix：${e.message ?: "未知错误"}", isError = true)
                )
            }
        }
    }

    fun addRecord(
        accountId: Long,
        type: RecordType,
        amountCents: Long,
        category: String,
        note: String,
        occurredAt: Long = System.currentTimeMillis()
    ) {
        launchGuarded("保存失败") {
            repository.addRecord(
                accountId = accountId,
                type = type.storageName,
                amountCents = amountCents,
                category = category,
                note = note.trim(),
                occurredAt = occurredAt
            )
            refresh()
        }
    }

    fun updateRecord(
        id: Long,
        accountId: Long,
        type: RecordType,
        amountCents: Long,
        category: String,
        note: String,
        occurredAt: Long
    ) {
        launchGuarded("修改失败") {
            repository.updateRecord(
                id = id,
                accountId = accountId,
                type = type.storageName,
                amountCents = amountCents,
                category = category,
                note = note.trim(),
                occurredAt = occurredAt
            )
            refresh()
        }
    }

    fun addTransfer(
        fromAccountId: Long,
        toAccountId: Long,
        amountCents: Long,
        note: String,
        occurredAt: Long
    ) {
        launchGuarded("保存转账失败") {
            repository.addTransfer(
                fromAccountId = fromAccountId,
                toAccountId = toAccountId,
                amountCents = amountCents,
                note = note.trim(),
                occurredAt = occurredAt
            )
            refresh()
            _events.emit(UiEvent.Message("已保存转账"))
        }
    }

    fun updateTransfer(
        id: Long,
        fromAccountId: Long,
        toAccountId: Long,
        amountCents: Long,
        note: String,
        occurredAt: Long
    ) {
        launchGuarded("修改转账失败") {
            repository.updateTransfer(
                id = id,
                fromAccountId = fromAccountId,
                toAccountId = toAccountId,
                amountCents = amountCents,
                note = note.trim(),
                occurredAt = occurredAt
            )
            refresh()
        }
    }

    fun deleteRecord(id: Long) {
        val entry = _uiState.value.dayGroups.flatMap { it.entries }.firstOrNull { it.id == id }
        launchGuarded("删除失败") {
            repository.deleteRecord(id)
            refresh()
            if (entry != null) {
                _events.emit(UiEvent.Deleted(entry, ledgerGeneration))
            }
        }
    }

    /** 撤销删除：把刚才那条记录重新写回去 */
    fun restoreRecord(entry: UiEntry, generation: Int) = launchGuarded("撤销失败") {
        if (generation != ledgerGeneration) {
            _events.emit(UiEvent.Message("账本已整体替换，这条删除无法撤销", true))
            return@launchGuarded
        }
        when (entry.type) {
            RecordType.EXPENSE,
            RecordType.INCOME -> repository.addRecord(
                accountId = entry.accountId,
                type = entry.type.storageName,
                amountCents = entry.amountCents,
                category = entry.category,
                note = entry.note,
                occurredAt = entry.timestamp
            )
            RecordType.TRANSFER -> repository.addTransfer(
                fromAccountId = entry.accountId,
                toAccountId = entry.destinationAccountId,
                amountCents = entry.amountCents,
                note = entry.note,
                occurredAt = entry.timestamp
            )
            RecordType.BALANCE_ADJUSTMENT -> repository.addBalanceAdjustment(
                accountId = entry.accountId,
                deltaCents = entry.amountCents,
                note = entry.note,
                occurredAt = entry.timestamp
            )
        }
        refresh()
        _events.emit(UiEvent.Message("已恢复这笔记录"))
    }

    fun addAccount(
        name: String,
        type: AccountType,
        initialBalanceCents: Long,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = try {
                repository.addAccount(name, type, initialBalanceCents) > 0L
            } catch (_: Exception) {
                false
            }
            refresh()
            if (!ok) {
                _events.emit(UiEvent.Message("添加账户失败：名称重复或无效", true))
            }
            onResult(ok)
        }
    }

    fun updateAccount(
        id: Long,
        name: String,
        type: AccountType,
        initialBalanceCents: Long,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = try {
                repository.updateAccount(id, name, type, initialBalanceCents)
            } catch (_: Exception) {
                false
            }
            refresh()
            if (!ok) {
                _events.emit(UiEvent.Message("保存账户失败：名称重复或无效", true))
            }
            onResult(ok)
        }
    }

    fun deleteAccount(id: Long, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = try {
                repository.deleteAccount(id)
            } catch (_: Exception) {
                false
            }
            refresh()
            if (!ok) {
                _events.emit(UiEvent.Message("只能删除没有流水的账户", true))
            }
            onResult(ok)
        }
    }

    fun setTotalBalance(amountCents: Long, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = try {
                repository.updateTotalBalance(amountCents)
            } catch (_: Exception) {
                false
            }
            refresh()
            if (!ok) {
                _events.emit(UiEvent.Message("保存总余额失败", true))
            }
            onResult(ok)
        }
    }

    fun setMonthlyBudget(amountCents: Long) {
        launchGuarded("保存预算失败") {
            repository.setBudgetCents(YearMonth.now().toString(), amountCents)
            refresh()
        }
    }

    fun previousMonth() {
        selectedMonth = selectedMonth.minusMonths(1)
        refresh()
    }

    fun nextMonth() {
        selectedMonth = selectedMonth.plusMonths(1)
        refresh()
    }

    fun addExpenseCategory(name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) {
            viewModelScope.launch {
                repository.addCategory(LedgerRepository.EXPENSE, trimmed)
                refresh()
            }
        }
    }

    fun deleteCategory(id: Long) {
        launchGuarded("删除分类失败") {
            repository.deleteCategory(id)
            refresh()
        }
    }

    fun renameCategory(id: Long, newName: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = try {
                repository.renameCategory(id, newName)
            } catch (_: Exception) {
                false
            }
            refresh()
            if (!ok) {
                _events.emit(UiEvent.Message("重命名失败：名称重复或分类不存在", true))
            }
            onResult(ok)
        }
    }

    fun mergeCategory(sourceId: Long, targetId: Long) = launchGuarded("合并分类失败") {
        repository.mergeCategory(sourceId, targetId)
        refresh()
        _events.emit(UiEvent.Message("已合并分类"))
    }

    // ---------------- 备份 / 导出 / WebDAV ----------------

    private fun webDavPrefs() = appContext.getSharedPreferences("webdav", Context.MODE_PRIVATE)

    fun backupNow(onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            manualBackupDirText = ""
            _uiState.value = _uiState.value.copy(manualBackupDirText = "")
            val directory = try {
                withContext(Dispatchers.IO) {
                    BackupManager.writeManualBackup(
                        appContext,
                        repository.buildBackupJson()
                    ).parentFile?.absolutePath.orEmpty()
                }
            } catch (e: Exception) {
                _events.emit(UiEvent.Message("备份失败：${e.message ?: "未知错误"}", true))
                null
            }
            if (!directory.isNullOrBlank()) {
                manualBackupDirText = directory
                _uiState.value = _uiState.value.copy(manualBackupDirText = directory)
                _events.emit(UiEvent.Message("备份成功"))
            }
            onResult(!directory.isNullOrBlank())
        }
    }

    fun exportCsv(onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val csv = try {
                repository.buildCsv()
            } catch (e: Exception) {
                _events.emit(UiEvent.Message("导出失败：${e.message ?: "未知错误"}", true))
                null
            }
            onResult(csv)
        }
    }

    fun currentWebDavConfig(): WebDavConfig? {
        val prefs = webDavPrefs()
        return WebDavConfig(
            serverUrl = prefs.getString("server", "").orEmpty(),
            username = prefs.getString("user", "").orEmpty(),
            password = prefs.getString("password", "").orEmpty(),
            remotePath = prefs.getString("path", "ledger-backup.json").orEmpty()
        ).takeIf { it.isValid }
    }

    fun saveWebDavConfig(config: WebDavConfig) {
        webDavPrefs().edit()
            .putString("server", config.serverUrl.trim())
            .putString("user", config.username.trim())
            .putString("password", config.password)
            .putString("path", config.remotePath.trim().ifBlank { "ledger-backup.json" })
            .apply()
        _uiState.value = _uiState.value.copy(webDavConfigured = config.isValid)
    }

    fun testWebDav(config: WebDavConfig, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) {
                WebDavClient.test(config).exceptionOrNull()?.message
            }
            onResult(error)
        }
    }

    fun uploadToWebDav(config: WebDavConfig, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val error = try {
                val json = repository.buildBackupJson()
                withContext(Dispatchers.IO) {
                    WebDavClient.upload(config, json).exceptionOrNull()?.message
                }
            } catch (e: Exception) {
                e.message
            }
            onResult(error)
        }
    }

    fun downloadFromWebDav(config: WebDavConfig, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    WebDavClient.download(config).getOrThrow()
                }
                // 弹窗里承诺了「恢复前会自动在本机保存一份」——真的先存一份，
                // 否则云端文件是旧的就再也回不来了
                val safetyCopy = withContext(Dispatchers.IO) {
                    BackupManager.writeManualBackup(appContext, repository.buildBackupJson())
                }
                try {
                    withContext(Dispatchers.IO) {
                        repository.importBackupJson(json)
                    }
                    ledgerGeneration++
                } catch (e: Exception) {
                    throw IllegalStateException(
                        "云端备份无法恢复（本机已保存一份到 ${safetyCopy.name}）：${e.message ?: "未知错误"}"
                    )
                }
                refresh()
                onResult(true, null)
            } catch (e: Exception) {
                onResult(false, e.message ?: "未知错误")
            }
        }
    }

    private var refreshTicket = 0

    fun refresh() {
        val ticket = ++refreshTicket
        viewModelScope.launch {
            // refresh 不能把异常抛给默认 handler，否则数据库一旦读失败整个 App 会崩，
            // 用户看不到任何提示。这里统一转成 Snackbar。
            try {
                // 在主线程取快照，避免 withContext 里跨线程读可变字段
                val month = selectedMonth
                val hiddenSnapshot = _uiState.value.amountsHidden
                val records = repository.getAllRecords()
                val accounts = repository.getAccounts()
                val budget = repository.getBudgetCents(YearMonth.now().toString())
                val expenseCategories = repository.getCategories(LedgerRepository.EXPENSE)
                val incomeCategories = repository.getCategories(LedgerRepository.INCOME)
                // buildState 要遍历全部流水做汇总、分组和格式化，放到默认调度器，
                // 否则账目多了会卡主线程
                val state = withContext(Dispatchers.Default) {
                    buildState(
                        records = records,
                        accounts = accounts,
                        budgetCents = budget,
                        expenseCategories = expenseCategories,
                        incomeCategories = incomeCategories,
                        month = month,
                        amountsHidden = hiddenSnapshot,
                        webDavWasConfigured = _uiState.value.webDavConfigured
                    )
                }
                // 只有最后一次发起的刷新才允许写状态，避免连续操作时旧数据覆盖新数据
                if (ticket == refreshTicket) {
                    _uiState.value = state
                }
            } catch (e: Exception) {
                _events.emit(UiEvent.Message("读取账本失败：${e.message ?: "未知错误"}", true))
            }
        }
    }

    private fun buildState(
        records: List<RecordEntity>,
        accounts: List<AccountEntity>,
        budgetCents: Long,
        expenseCategories: List<CategoryEntity>,
        incomeCategories: List<CategoryEntity>,
        month: YearMonth,
        amountsHidden: Boolean,
        webDavWasConfigured: Boolean
    ): LedgerUiState {
        val accountsById = accounts.associateBy { it.id }
        val entries = records.map { record ->
            record.toUiEntry(
                accountName = accountsById[record.accountId]?.name.orEmpty(),
                destinationAccountName = accountsById[record.destinationAccountId]?.name.orEmpty()
            )
        }
        val accountBalanceById = calculateAccountBalances(accounts, records)
        val balanceCents = accountBalanceById.values.sum()

        val currentMonth = YearMonth.now()
        val currentMonthExpenseTotal = records
            .filter { it.type == RecordType.EXPENSE.storageName && isInYearMonth(it.occurredAt, currentMonth) }
            .sumOf { it.amountCents }

        val monthRecords = records.filter { record ->
            YearMonth.from(
                Instant.ofEpochMilli(record.occurredAt)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
            ) == month
        }
        val monthExpenseTotal = monthRecords
            .filter { it.type == RecordType.EXPENSE.storageName }
            .sumOf { it.amountCents }
        val monthIncomeTotal = monthRecords
            .filter { it.type == RecordType.INCOME.storageName }
            .sumOf { it.amountCents }

        val recordCounts = mutableMapOf<Long, Int>()
        records.forEach { record ->
            recordCounts[record.accountId] = recordCounts.getOrDefault(record.accountId, 0) + 1
            if (record.destinationAccountId > 0L && record.destinationAccountId != record.accountId) {
                recordCounts[record.destinationAccountId] =
                    recordCounts.getOrDefault(record.destinationAccountId, 0) + 1
            }
        }
        val accountItems = accounts.map { account ->
            AccountUiItem(
                id = account.id,
                name = account.name,
                type = AccountType.fromStorageName(account.type),
                balanceText = formatCents(accountBalanceById[account.id] ?: 0L),
                recordCount = recordCounts[account.id] ?: 0
            )
        }

        return LedgerUiState(
            accounts = accountItems,
            defaultAccountId = accounts.firstOrNull()?.id,
            balanceText = formatCents(balanceCents),
            homeMonthExpenseText = formatCents(currentMonthExpenseTotal),
            dayGroups = buildDayGroups(entries),
            expenseCategories = expenseCategories.map { it.name },
            incomeCategories = incomeCategories.map { it.name },
            expenseCategoryItems = expenseCategories.map { CategoryItem(id = it.id, name = it.name, isSystem = it.isSystem) },
            budgetCents = budgetCents,
            budgetText = if (budgetCents > 0L) formatCents(budgetCents) else "未设置",
            isOverBudget = budgetCents > 0L && currentMonthExpenseTotal > budgetCents,
            budgetUsedFraction = if (budgetCents > 0L) {
                (currentMonthExpenseTotal.toFloat() / budgetCents.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            },
            daysLeftInMonth = currentMonth.lengthOfMonth() - LocalDate.now().dayOfMonth,
            statsYear = month.year,
            statsMonthValue = month.monthValue,
            statsMonthLabel = "${month.year}年${month.monthValue}月",
            statsExpenseTotalText = formatCents(monthExpenseTotal),
            statsIncomeTotalText = formatCents(monthIncomeTotal),
            statsDailyAverageText = if (monthExpenseTotal > 0L) {
                val days = if (month == YearMonth.now()) {
                    LocalDate.now().dayOfMonth
                } else {
                    month.lengthOfMonth()
                }
                formatCents(monthExpenseTotal / days)
            } else {
                "0.00"
            },
            statsExpenseCategories = buildCategoryStats(
                records = monthRecords,
                type = RecordType.EXPENSE.storageName,
                totalCents = monthExpenseTotal
            ),
            statsIncomeCategories = buildCategoryStats(
                records = monthRecords,
                type = RecordType.INCOME.storageName,
                totalCents = monthIncomeTotal
            ),
            manualBackupDirText = manualBackupDirText,
            // 保持上一次的值：prefs 不能在后台线程读，配置变更时由 saveWebDavConfig 直接更新
            webDavConfigured = webDavWasConfigured,
            amountsHidden = amountsHidden
        )
    }

    private fun buildCategoryStats(
        records: List<RecordEntity>,
        type: String,
        totalCents: Long
    ): List<CategoryStat> {
        if (totalCents <= 0L) return emptyList()

        val grouped = records
            .filter { it.type == type }
            .groupBy { it.category }
            .mapValues { (_, items) -> items.sumOf { it.amountCents } }
            .toList()
            .sortedByDescending { it.second }

        return grouped.map { (name, cents) ->
            // fraction 用浮点保留真实占比（画饼图用），percent 只用于显示
            val fraction = cents.toFloat() / totalCents.toFloat()
            CategoryStat(
                name = name,
                amountText = "¥${formatCents(cents)}",
                fraction = fraction,
                percent = (fraction * 100f).roundToInt()
            )
        }
    }

    private fun isInYearMonth(millis: Long, yearMonth: YearMonth): Boolean {
        val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
        return YearMonth.from(date) == yearMonth
    }

    fun exportBackup(onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val json = try {
                repository.buildBackupJson()
            } catch (_: Exception) {
                null
            }
            onResult(json)
        }
    }

    fun importBackup(json: String, onResult: (ImportOutcome) -> Unit = {}) {
        viewModelScope.launch {
            val outcome = try {
                ImportOutcome.Success(repository.importBackupJson(json)).also {
                    ledgerGeneration++
                }
            } catch (e: Exception) {
                ImportOutcome.Failure(e.message ?: "备份文件无法解析")
            }
            refresh()
            onResult(outcome)
        }
    }
    private companion object {
        const val KEY_AMOUNTS_HIDDEN = "amounts_hidden"
    }

    class Factory(
        private val repository: LedgerRepository,
        private val appContext: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(LedgerViewModel::class.java)) {
                return LedgerViewModel(repository, appContext) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

private fun RecordEntity.toUiEntry(
    accountName: String,
    destinationAccountName: String
): UiEntry {
    return UiEntry(
        id = id,
        accountId = accountId,
        destinationAccountId = destinationAccountId,
        type = RecordType.fromStorageName(type),
        amountCents = amountCents,
        amountText = formatCents(amountCents),
        category = category,
        note = note,
        timestamp = occurredAt,
        accountName = accountName,
        destinationAccountName = destinationAccountName
    )
}

private fun buildDayGroups(entries: List<UiEntry>): List<DayGroup> {
    val today = LocalDate.now()
    val yesterday = today.minusDays(1)
    val zone = ZoneId.systemDefault()

    val map = LinkedHashMap<LocalDate, MutableList<UiEntry>>()
    entries.forEach { entry ->
        val date = Instant.ofEpochMilli(entry.timestamp).atZone(zone).toLocalDate()
        map.getOrPut(date) { mutableListOf() }.add(entry)
    }

    return map.map { (date, items) ->
        val title = when {
            date == today -> "今天"
            date == yesterday -> "昨天"
            date.year == today.year -> "${date.monthValue}月${date.dayOfMonth}日"
            else -> "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
        }
        val subtitle = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.CHINA)
        DayGroup(
            dateTitle = title,
            dateSubtitle = subtitle,
            entries = items
        )
    }
}

fun formatCents(cents: Long): String {
    val sign = if (cents < 0) "-" else ""
    val absCents = abs(cents)
    val yuan = absCents / 100
    val fen = absCents % 100
    return "$sign$yuan.${fen.toString().padStart(2, '0')}"
}
