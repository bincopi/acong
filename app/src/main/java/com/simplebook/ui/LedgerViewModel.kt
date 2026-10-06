package com.simplebook.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.simplebook.data.CategoryEntity
import com.simplebook.data.ImportOutcome
import com.simplebook.data.LedgerRepository
import com.simplebook.data.RecordEntity
import com.simplebook.ui.model.CategoryItem
import com.simplebook.ui.model.CategoryStat
import com.simplebook.ui.model.DayGroup
import com.simplebook.ui.model.RecordType
import com.simplebook.ui.model.UiEntry
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LedgerUiState(
    val balanceText: String = "0.00",
    val homeMonthExpenseText: String = "0.00",
    val dayGroups: List<DayGroup> = emptyList(),
    val expenseCategories: List<String> = emptyList(),
    val incomeCategories: List<String> = emptyList(),
    val expenseCategoryItems: List<CategoryItem> = emptyList(),
    val initialBalanceText: String = "0.00",
    val budgetCents: Long = 0L,
    val budgetText: String = "未设置",
    val isOverBudget: Boolean = false,
    val statsYear: Int = YearMonth.now().year,
    val statsMonthValue: Int = YearMonth.now().monthValue,
    val statsMonthLabel: String = "${YearMonth.now().year}年${YearMonth.now().monthValue}月",
    val statsExpenseTotalText: String = "0.00",
    val statsIncomeTotalText: String = "0.00",
    val statsDailyAverageText: String = "0.00",
    val statsExpenseCategories: List<CategoryStat> = emptyList(),
    val statsIncomeCategories: List<CategoryStat> = emptyList()
)

class LedgerViewModel(
    private val repository: LedgerRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LedgerUiState())
    val uiState: StateFlow<LedgerUiState> = _uiState.asStateFlow()

    private var selectedMonth: YearMonth = YearMonth.now()

    init {
        viewModelScope.launch {
            repository.ensureCategoriesSeeded()
            refresh()
        }
    }

    fun addRecord(
        type: RecordType,
        amountCents: Long,
        category: String,
        note: String,
        occurredAt: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            repository.addRecord(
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
        type: RecordType,
        amountCents: Long,
        category: String,
        note: String,
        occurredAt: Long
    ) {
        viewModelScope.launch {
            repository.updateRecord(
                id = id,
                type = type.storageName,
                amountCents = amountCents,
                category = category,
                note = note.trim(),
                occurredAt = occurredAt
            )
            refresh()
        }
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch {
            repository.deleteRecord(id)
            refresh()
        }
    }

    fun setInitialBalance(amountCents: Long) {
        viewModelScope.launch {
            repository.setInitialBalanceCents(amountCents)
            refresh()
        }
    }

    fun setMonthlyBudget(amountCents: Long) {
        viewModelScope.launch {
            repository.setMonthlyBudgetCents(amountCents)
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
        viewModelScope.launch {
            repository.deleteCategory(id)
            refresh()
        }
    }

    private var refreshTicket = 0

    fun refresh() {
        val ticket = ++refreshTicket
        viewModelScope.launch {
            val records = repository.getAllRecords()
            val initialBalance = repository.getInitialBalanceCents()
            val budget = repository.getMonthlyBudgetCents()
            val expenseCategories = repository.getCategories(LedgerRepository.EXPENSE)
            val incomeCategories = repository.getCategories(LedgerRepository.INCOME)
            val state = buildState(
                records = records,
                initialBalanceCents = initialBalance,
                budgetCents = budget,
                expenseCategories = expenseCategories,
                incomeCategories = incomeCategories
            )
            // 只有最后一次发起的刷新才允许写状态，避免连续操作时旧数据覆盖新数据
            if (ticket == refreshTicket) {
                _uiState.value = state
            }
        }
    }

    private fun buildState(
        records: List<RecordEntity>,
        initialBalanceCents: Long,
        budgetCents: Long,
        expenseCategories: List<CategoryEntity>,
        incomeCategories: List<CategoryEntity>
    ): LedgerUiState {
        val entries = records.map { it.toUiEntry() }
        val totalIncome = records
            .filter { it.type == RecordType.INCOME.storageName }
            .sumOf { it.amountCents }
        val totalExpense = records
            .filter { it.type == RecordType.EXPENSE.storageName }
            .sumOf { it.amountCents }
        val balanceCents = initialBalanceCents + totalIncome - totalExpense

        val currentMonth = YearMonth.now()
        val currentMonthExpenseTotal = records
            .filter { it.type == RecordType.EXPENSE.storageName && isInYearMonth(it.occurredAt, currentMonth) }
            .sumOf { it.amountCents }

        val monthRecords = records.filter { record ->
            YearMonth.from(
                Instant.ofEpochMilli(record.occurredAt)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
            ) == selectedMonth
        }
        val monthExpenseTotal = monthRecords
            .filter { it.type == RecordType.EXPENSE.storageName }
            .sumOf { it.amountCents }
        val monthIncomeTotal = monthRecords
            .filter { it.type == RecordType.INCOME.storageName }
            .sumOf { it.amountCents }

        return LedgerUiState(
            balanceText = formatCents(balanceCents),
            homeMonthExpenseText = formatCents(currentMonthExpenseTotal),
            dayGroups = buildDayGroups(entries),
            expenseCategories = expenseCategories.map { it.name },
            incomeCategories = incomeCategories.map { it.name },
            expenseCategoryItems = expenseCategories.map { CategoryItem(id = it.id, name = it.name, isSystem = it.isSystem) },
            initialBalanceText = formatCents(initialBalanceCents),
            budgetCents = budgetCents,
            budgetText = if (budgetCents > 0L) formatCents(budgetCents) else "未设置",
            isOverBudget = budgetCents > 0L && currentMonthExpenseTotal > budgetCents,
            statsYear = selectedMonth.year,
            statsMonthValue = selectedMonth.monthValue,
            statsMonthLabel = "${selectedMonth.year}年${selectedMonth.monthValue}月",
            statsExpenseTotalText = formatCents(monthExpenseTotal),
            statsIncomeTotalText = formatCents(monthIncomeTotal),
            statsDailyAverageText = if (monthExpenseTotal > 0L) {
                val days = if (selectedMonth == YearMonth.now()) {
                    LocalDate.now().dayOfMonth
                } else {
                    selectedMonth.lengthOfMonth()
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
            )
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
                ImportOutcome.Success(repository.importBackupJson(json))
            } catch (e: Exception) {
                ImportOutcome.Failure(e.message ?: "备份文件无法解析")
            }
            refresh()
            onResult(outcome)
        }
    }
    class Factory(private val repository: LedgerRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(LedgerViewModel::class.java)) {
                return LedgerViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

private fun RecordEntity.toUiEntry(): UiEntry {
    return UiEntry(
        id = id,
        type = RecordType.fromStorageName(type),
        amountText = formatCents(amountCents),
        category = category,
        note = note,
        timestamp = occurredAt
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
