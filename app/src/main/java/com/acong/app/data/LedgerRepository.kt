package com.acong.app.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LedgerRepository(
    private val dbHelper: LedgerDbHelper
) {

    suspend fun ensureCategoriesSeeded() = withContext(Dispatchers.IO) {
        seedCategoriesIfEmpty(dbHelper.writableDatabase)
    }

    suspend fun ensureAccountsSeeded() = withContext(Dispatchers.IO) {
        seedAccountsIfEmpty(dbHelper.writableDatabase)
    }

    private fun seedAccountsIfEmpty(db: SQLiteDatabase) {
        val count = db.rawQuery("SELECT COUNT(*) FROM accounts", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
        if (count == 0) {
            insertAccountInternal(
                db = db,
                name = DEFAULT_ACCOUNT_NAME,
                type = AccountType.BANK_CARD.storageName,
                initialBalanceCents = 0L,
                sortOrder = 0
            )
        }
    }

    suspend fun getAccounts(): List<AccountEntity> = withContext(Dispatchers.IO) {
        dbHelper.readableDatabase.query(
            TABLE_ACCOUNTS,
            null,
            null,
            null,
            null,
            null,
            "sort_order ASC, id ASC"
        ).use { buildAccounts(it) }
    }

    suspend fun addAccount(
        name: String,
        type: AccountType,
        initialBalanceCents: Long
    ): Long =
        withContext(Dispatchers.IO) {
            val db = dbHelper.writableDatabase
            val trimmed = name.trim()
            if (trimmed.isEmpty() || accountExists(db, trimmed)) {
                return@withContext -1L
            }
            val maxOrder = db.rawQuery(
                "SELECT MAX(sort_order) FROM accounts",
                null
            ).use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getInt(0) else -1
            }
            insertAccountInternal(
                db = db,
                name = trimmed,
                type = type.storageName,
                initialBalanceCents = initialBalanceCents.coerceAtLeast(0L),
                sortOrder = maxOrder + 1
            )
        }

    suspend fun updateAccount(
        id: Long,
        name: String,
        type: AccountType,
        targetBalanceCents: Long
    ): Boolean = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val trimmed = name.trim()
        if (trimmed.isEmpty() || accountExists(db, trimmed, excludeId = id)) {
            return@withContext false
        }
        db.beginTransaction()
        try {
            val updated = db.update(
                TABLE_ACCOUNTS,
                ContentValues().apply {
                    put(COL_ACCOUNT_NAME, trimmed)
                    put(COL_ACCOUNT_TYPE, type.storageName)
                },
                "id = ?",
                arrayOf(id.toString())
            ) > 0
            if (!updated) return@withContext false

            val current = calculateAccountBalance(db, id)
            val delta = targetBalanceCents - current
            if (delta != 0L) {
                insertBalanceAdjustmentInternal(
                    db = db,
                    accountId = id,
                    deltaCents = delta,
                    note = "账户余额校准",
                    occurredAt = System.currentTimeMillis()
                )
            }
            db.setTransactionSuccessful()
            true
        } finally {
            db.endTransaction()
        }
    }

    suspend fun updateTotalBalance(targetBalanceCents: Long): Boolean =
        withContext(Dispatchers.IO) {
            if (targetBalanceCents < 0L) return@withContext false
            val db = dbHelper.writableDatabase
            val accounts = db.query(
                TABLE_ACCOUNTS,
                null,
                null,
                null,
                null,
                null,
                "sort_order ASC, id ASC"
            ).use { buildAccounts(it) }
            val defaultAccountId = accounts.firstOrNull()?.id ?: return@withContext false
            val records = db.query(
                TABLE_RECORDS,
                null,
                null,
                null,
                null,
                null,
                null
            ).use { buildRecords(it) }
            val currentBalance = calculateAccountBalances(accounts, records).values.sum()
            val delta = targetBalanceCents - currentBalance
            if (delta == 0L) return@withContext true

            db.beginTransaction()
            try {
                insertBalanceAdjustmentInternal(
                    db = db,
                    accountId = defaultAccountId,
                    deltaCents = delta,
                    note = "总余额校准",
                    occurredAt = System.currentTimeMillis()
                )
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            true
        }

    /** 只允许删除没有流水的卡，最后一张卡始终保留。 */
    suspend fun deleteAccount(id: Long): Boolean = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val accountCount = db.rawQuery("SELECT COUNT(*) FROM accounts", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
        if (accountCount <= 1) return@withContext false

        val recordCount = db.rawQuery(
            "SELECT COUNT(*) FROM records WHERE account_id = ? OR destination_account_id = ?",
            arrayOf(id.toString(), id.toString())
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
        if (recordCount > 0) return@withContext false

        db.delete(TABLE_ACCOUNTS, "id = ?", arrayOf(id.toString())) > 0
    }

    private fun accountExists(
        db: SQLiteDatabase,
        name: String,
        excludeId: Long = 0L
    ): Boolean {
        return db.query(
            TABLE_ACCOUNTS,
            arrayOf("id"),
            "name = ? COLLATE NOCASE AND id != ?",
            arrayOf(name, excludeId.toString()),
            null,
            null,
            null
        ).use { cursor -> cursor.moveToFirst() }
    }

    /** 分类表为空时补上内置分类；备份恢复后也会调用一次做兜底。 */
    private fun seedCategoriesIfEmpty(db: SQLiteDatabase) {
        val count = db.rawQuery("SELECT COUNT(*) FROM categories", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
        if (count > 0) return

        db.beginTransaction()
        try {
            insertDefaultCategoriesInternal(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** 只做插入，不自己开事务；调用方负责事务边界。 */
    private fun insertDefaultCategoriesInternal(db: SQLiteDatabase) {
        val expenseNames = listOf("餐饮", "交通", "购物", "居住", "娱乐", "医疗", "教育", "其他")
        val incomeNames = listOf("工资", "奖金", "理财", "红包", "其他")
        expenseNames.forEachIndexed { index, name ->
            insertCategoryInternal(db, EXPENSE, name, index, true)
        }
        incomeNames.forEachIndexed { index, name ->
            insertCategoryInternal(db, INCOME, name, index, true)
        }
    }

    /** 供已在事务中的调用方使用，不嵌套 beginTransaction。 */
    private fun seedCategoriesIfEmptyInternal(db: SQLiteDatabase) {
        val count = db.rawQuery("SELECT COUNT(*) FROM categories", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
        if (count > 0) return
        insertDefaultCategoriesInternal(db)
    }

    suspend fun getCategories(type: String): List<CategoryEntity> = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        db.query(
            TABLE_CATEGORIES,
            null,
            "type = ?",
            arrayOf(type),
            null,
            null,
            "sort_order ASC, id ASC"
        ).use { cursor -> buildCategories(cursor) }
    }

    suspend fun addCategory(type: String, name: String): Long = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val trimmed = name.trim()
        // 重名分类会让记账弹窗里出现两个同名选项、同时高亮，这里直接拒绝
        if (trimmed.isEmpty() || categoryExists(db, type, trimmed)) {
            return@withContext -1L
        }
        val maxOrder = db.rawQuery(
            "SELECT MAX(sort_order) FROM categories WHERE type = ?",
            arrayOf(type)
        ).use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getInt(0) else 0
        }
        insertCategoryInternal(db, type, trimmed, maxOrder + 1, false)
    }

    private fun categoryExists(
        db: SQLiteDatabase,
        type: String,
        name: String,
        excludeId: Long = 0L
    ): Boolean {
        return db.query(
            TABLE_CATEGORIES,
            arrayOf("id"),
            "type = ? AND name = ? AND id != ?",
            arrayOf(type, name, excludeId.toString()),
            null,
            null,
            null
        ).use { cursor -> cursor.moveToFirst() }
    }

    suspend fun deleteCategory(id: Long) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete(
            TABLE_CATEGORIES,
            "id = ? AND is_system = 0",
            arrayOf(id.toString())
        )
    }

    /** 重命名分类，同时更新记录里的分类名快照（历史数据不会因此分裂） */
    suspend fun renameCategory(id: Long, newName: String): Boolean = withContext(Dispatchers.IO) {
        val name = newName.trim()
        if (name.isEmpty()) return@withContext false
        val db = dbHelper.writableDatabase
        val current = db.query(
            TABLE_CATEGORIES,
            arrayOf(COL_CATEGORY_TYPE, COL_CATEGORY_NAME),
            "id = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) to cursor.getString(1) else null
        } ?: return@withContext false
        val type = current.first
        val oldName = current.second
        if (categoryExists(db, type, name, excludeId = id)) return@withContext false

        db.beginTransaction()
        try {
            db.update(
                TABLE_CATEGORIES,
                ContentValues().apply { put(COL_CATEGORY_NAME, name) },
                "id = ?",
                arrayOf(id.toString())
            )
            // category_id 为空的老记录（v<4 升级时匹配不到名字的、恢复无 categories 字段的备份）
            // 只能靠名字快照兜底，否则改名后同一个分类会在统计里裂成两项
            db.update(
                TABLE_RECORDS,
                ContentValues().apply { put(COL_CATEGORY, name) },
                "category_id = ? OR (category_id IS NULL AND type = ? AND category = ?)",
                arrayOf(id.toString(), type, oldName)
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        true
    }

    /** 删除分类并把它的记录合并到目标分类 */
    suspend fun mergeCategory(sourceId: Long, targetId: Long) = withContext(Dispatchers.IO) {
        if (sourceId == targetId) return@withContext
        val db = dbHelper.writableDatabase
        val source = db.query(
            TABLE_CATEGORIES,
            arrayOf(COL_CATEGORY_TYPE, COL_CATEGORY_NAME),
            "id = ?",
            arrayOf(sourceId.toString()),
            null,
            null,
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) to cursor.getString(1) else null
        } ?: return@withContext
        val targetName = db.query(
            TABLE_CATEGORIES,
            arrayOf(COL_CATEGORY_NAME),
            "id = ?",
            arrayOf(targetId.toString()),
            null,
            null,
            null
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            ?: return@withContext

        db.beginTransaction()
        try {
            db.update(
                TABLE_RECORDS,
                ContentValues().apply {
                    put(COL_CATEGORY_ID, targetId)
                    put(COL_CATEGORY, targetName)
                },
                "category_id = ? OR (category_id IS NULL AND type = ? AND category = ?)",
                arrayOf(sourceId.toString(), source.first, source.second)
            )
            db.delete(
                TABLE_CATEGORIES,
                "id = ? AND is_system = 0",
                arrayOf(sourceId.toString())
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun categoryIdFor(db: SQLiteDatabase, type: String, name: String): Long? {
        return db.query(
            TABLE_CATEGORIES,
            arrayOf("id"),
            "type = ? AND name = ?",
            arrayOf(type, name),
            null,
            null,
            null
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null }
    }

    private fun resolveAccountId(db: SQLiteDatabase, accountId: Long): Long {
        if (accountId > 0L) {
            val exists = db.query(
                TABLE_ACCOUNTS,
                arrayOf("id"),
                "id = ?",
                arrayOf(accountId.toString()),
                null,
                null,
                null
            ).use { cursor -> cursor.moveToFirst() }
            if (exists) return accountId
        }
        seedAccountsIfEmpty(db)
        return db.query(
            TABLE_ACCOUNTS,
            arrayOf("id"),
            null,
            null,
            null,
            null,
            "sort_order ASC, id ASC",
            "1"
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }
    }

    private fun resolveDestinationAccountId(db: SQLiteDatabase, accountId: Long): Long {
        if (accountId <= 0L) return 0L
        val exists = db.query(
            TABLE_ACCOUNTS,
            arrayOf("id"),
            "id = ?",
            arrayOf(accountId.toString()),
            null,
            null,
            null
        ).use { cursor -> cursor.moveToFirst() }
        return if (exists) accountId else 0L
    }

    suspend fun getAllRecords(): List<RecordEntity> = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        db.query(
            TABLE_RECORDS,
            null,
            null,
            null,
            null,
            null,
            "occurred_at DESC"
        ).use { buildRecords(it) }
    }

    suspend fun addRecord(
        accountId: Long,
        destinationAccountId: Long = 0L,
        type: String,
        amountCents: Long,
        category: String,
        note: String,
        occurredAt: Long
    ): Long = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val now = System.currentTimeMillis()
        val values = recordValues(
            accountId = resolveAccountId(db, accountId),
            destinationAccountId = resolveDestinationAccountId(db, destinationAccountId),
            type = type,
            amountCents = amountCents,
            category = category,
            categoryId = categoryIdFor(db, type, category),
            note = note,
            occurredAt = occurredAt,
            now = now
        )
        db.insert(TABLE_RECORDS, null, values)
    }

    suspend fun updateRecord(
        id: Long,
        accountId: Long,
        destinationAccountId: Long = 0L,
        type: String,
        amountCents: Long,
        category: String,
        note: String,
        occurredAt: Long
    ) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val values = recordValues(
            accountId = resolveAccountId(db, accountId),
            destinationAccountId = resolveDestinationAccountId(db, destinationAccountId),
            type = type,
            amountCents = amountCents,
            category = category,
            categoryId = categoryIdFor(db, type, category),
            note = note,
            occurredAt = occurredAt,
            now = System.currentTimeMillis()
        )
        // 记录若已被别处删除，update 会静默影响 0 行；不在这里报错，用户会以为改动保存成功
        val updated = db.update(
            TABLE_RECORDS,
            values,
            "id = ?",
            arrayOf(id.toString())
        )
        if (updated == 0) throw IllegalStateException("这条记录已经不存在了")
    }

    suspend fun addTransfer(
        fromAccountId: Long,
        toAccountId: Long,
        amountCents: Long,
        note: String,
        occurredAt: Long
    ): Long = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val from = resolveAccountId(db, fromAccountId)
        val to = resolveDestinationAccountId(db, toAccountId)
        if (from <= 0L || to <= 0L || from == to || amountCents <= 0L) {
            throw IllegalArgumentException("请选择不同的转出和转入账户")
        }
        val now = System.currentTimeMillis()
        db.insert(
            TABLE_RECORDS,
            null,
            recordValues(
                accountId = from,
                destinationAccountId = to,
                type = TRANSFER,
                amountCents = amountCents,
                category = TRANSFER_CATEGORY,
                categoryId = null,
                note = note,
                occurredAt = occurredAt,
                now = now
            )
        )
    }

    suspend fun updateTransfer(
        id: Long,
        fromAccountId: Long,
        toAccountId: Long,
        amountCents: Long,
        note: String,
        occurredAt: Long
    ) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val from = resolveAccountId(db, fromAccountId)
        val to = resolveDestinationAccountId(db, toAccountId)
        if (from <= 0L || to <= 0L || from == to || amountCents <= 0L) {
            throw IllegalArgumentException("请选择不同的转出和转入账户")
        }
        db.update(
            TABLE_RECORDS,
            recordValues(
                accountId = from,
                destinationAccountId = to,
                type = TRANSFER,
                amountCents = amountCents,
                category = TRANSFER_CATEGORY,
                categoryId = null,
                note = note,
                occurredAt = occurredAt,
                now = System.currentTimeMillis()
            ),
            "id = ?",
            arrayOf(id.toString())
        )
    }

    suspend fun addBalanceAdjustment(
        accountId: Long,
        deltaCents: Long,
        note: String,
        occurredAt: Long
    ): Long = withContext(Dispatchers.IO) {
        if (deltaCents == 0L) throw IllegalArgumentException("余额没有变化")
        val db = dbHelper.writableDatabase
        insertBalanceAdjustmentInternal(
            db = db,
            accountId = resolveAccountId(db, accountId),
            deltaCents = deltaCents,
            note = note,
            occurredAt = occurredAt
        )
    }

    private fun calculateAccountBalance(db: SQLiteDatabase, accountId: Long): Long {
        val initial = db.query(
            TABLE_ACCOUNTS,
            arrayOf(COL_ACCOUNT_INITIAL_BALANCE_CENTS),
            "id = ?",
            arrayOf(accountId.toString()),
            null,
            null,
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
        val records = db.query(
            TABLE_RECORDS,
            null,
            "account_id = ? OR destination_account_id = ?",
            arrayOf(accountId.toString(), accountId.toString()),
            null,
            null,
            null
        ).use { buildRecords(it) }
        return initial + records.sumOf { it.balanceDeltaFor(accountId) }
    }

    private fun insertBalanceAdjustmentInternal(
        db: SQLiteDatabase,
        accountId: Long,
        deltaCents: Long,
        note: String,
        occurredAt: Long
    ): Long {
        return db.insert(
            TABLE_RECORDS,
            null,
            recordValues(
                accountId = accountId,
                destinationAccountId = 0L,
                type = BALANCE_ADJUSTMENT,
                amountCents = deltaCents,
                category = ADJUSTMENT_CATEGORY,
                categoryId = null,
                note = note,
                occurredAt = occurredAt,
                now = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteRecord(id: Long) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete(
            TABLE_RECORDS,
            "id = ?",
            arrayOf(id.toString())
        )
    }

    suspend fun getMonthlyBudgetCents(): Long = withContext(Dispatchers.IO) {
        dbHelper.readableDatabase.query(
            TABLE_SETTINGS,
            arrayOf(COL_VALUE),
            "`key` = ?",
            arrayOf(KEY_MONTHLY_BUDGET),
            null,
            null,
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
    }

    /** 按月预算：yyyy-MM -> 分值 */
    suspend fun getBudgetCents(month: String): Long = withContext(Dispatchers.IO) {
        dbHelper.readableDatabase.query(
            TABLE_BUDGETS,
            arrayOf(COL_BUDGET_CENTS),
            "$COL_BUDGET_MONTH = ?",
            arrayOf(month),
            null,
            null,
            null
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }
    }

    suspend fun setBudgetCents(month: String, cents: Long) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(COL_BUDGET_MONTH, month)
            put(COL_BUDGET_CENTS, cents)
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            TABLE_BUDGETS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    /** 导出 CSV（带 BOM，Excel 打开不乱码） */
    suspend fun buildCsv(): String = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        val accountNames = db.query(
            TABLE_ACCOUNTS,
            arrayOf("id", COL_ACCOUNT_NAME),
            null,
            null,
            null,
            null,
            "sort_order ASC, id ASC"
        ).use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    put(cursor.getLong(0), cursor.getString(1))
                }
            }
        }
        val records = db.query(
            TABLE_RECORDS,
            null,
            null,
            null,
            null,
            null,
            "occurred_at ASC"
        ).use { buildRecords(it) }

        val formatter = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
        val builder = StringBuilder("\uFEFF")
        builder.append("日期,类型,账户,对方账户,分类,金额(元),备注\n")
        records.forEach { record ->
            builder.append(formatter.format(java.util.Date(record.occurredAt))).append(',')
            builder.append(recordTypeLabel(record.type)).append(',')
            builder.append(csvCell(accountNames[record.accountId] ?: DEFAULT_ACCOUNT_NAME)).append(',')
            builder.append(
                csvCell(accountNames[record.destinationAccountId].orEmpty())
            ).append(',')
            builder.append(csvCell(record.category)).append(',')
            builder.append(String.format(java.util.Locale.US, "%.2f", record.amountCents / 100.0))
                .append(',')
            builder.append(csvCell(record.note)).append('\n')
        }
        builder.toString()
    }

    private fun recordTypeLabel(type: String): String = when (type) {
        EXPENSE -> "支出"
        INCOME -> "收入"
        TRANSFER -> "转账"
        BALANCE_ADJUSTMENT -> "余额调整"
        else -> type
    }

    private fun csvCell(value: String): String {
        if (value.none { it == ',' || it == '"' || it == '\n' }) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }
    suspend fun buildBackupJson(): String = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        val records = db.query(
            TABLE_RECORDS,
            null,
            null,
            null,
            null,
            null,
            "occurred_at DESC"
        ).use { buildRecords(it) }
        val categories = db.query(
            TABLE_CATEGORIES,
            null,
            null,
            null,
            null,
            null,
            "type ASC, sort_order ASC, id ASC"
        ).use { buildCategories(it) }
        val accounts = db.query(
            TABLE_ACCOUNTS,
            null,
            null,
            null,
            null,
            null,
            "sort_order ASC, id ASC"
        ).use { buildAccounts(it) }
        val budgets = db.query(
            TABLE_BUDGETS,
            arrayOf(COL_BUDGET_MONTH, COL_BUDGET_CENTS),
            null,
            null,
            null,
            null,
            "$COL_BUDGET_MONTH ASC"
        ).use { cursor ->
            linkedMapOf<String, Long>().apply {
                while (cursor.moveToNext()) {
                    put(cursor.getString(0), cursor.getLong(1))
                }
            }
        }

        val initialBalance = accounts.sumOf { it.initialBalanceCents }
        val legacyBudget = budgets[YearMonth.now().toString()] ?: getMonthlyBudgetCents()

        val root = org.json.JSONObject()
        root.put("version", 4)
        root.put("initialBalanceCents", initialBalance)
        // 保留旧字段，让 v0.5 之前的版本仍能恢复当前月预算
        root.put("monthlyBudgetCents", legacyBudget)
        val budgetObject = org.json.JSONObject()
        budgets.forEach { (month, cents) -> budgetObject.put(month, cents) }
        root.put("budgets", budgetObject)

        val recordArray = org.json.JSONArray()
        records.forEach { record ->
            val item = org.json.JSONObject()
            item.put("id", record.id)
            item.put("accountId", record.accountId)
            item.put("destinationAccountId", record.destinationAccountId)
            item.put("type", record.type)
            item.put("amountCents", record.amountCents)
            item.put("category", record.category)
            item.put("note", record.note)
            item.put("occurredAt", record.occurredAt)
            item.put("createdAt", record.createdAt)
            item.put("updatedAt", record.updatedAt)
            recordArray.put(item)
        }
        root.put("records", recordArray)

        val accountArray = org.json.JSONArray()
        accounts.forEach { account ->
            val item = org.json.JSONObject()
            item.put("id", account.id)
            item.put("name", account.name)
            item.put("type", account.type)
            item.put("initialBalanceCents", account.initialBalanceCents)
            item.put("sortOrder", account.sortOrder)
            accountArray.put(item)
        }
        root.put("accounts", accountArray)

        // 自定义分类必须一起备份，否则恢复后自建分类会全部丢失
        val categoryArray = org.json.JSONArray()
        categories.forEach { category ->
            val item = org.json.JSONObject()
            item.put("type", category.type)
            item.put("name", category.name)
            item.put("sortOrder", category.sortOrder)
            item.put("isSystem", category.isSystem)
            categoryArray.put(item)
        }
        root.put("categories", categoryArray)

        root.toString()
    }

    private data class BackupPayload(
        val initialBalanceCents: Long,
        val monthlyBudgetCents: Long,
        val budgets: Map<String, Long>,
        val records: List<ContentValues>,
        val categories: List<ContentValues>?,
        val accounts: List<ContentValues>
    )

    /**
     * 先完整解析、校验备份内容，任何一项不合法都会抛异常。
     * 这一步发生在删除数据之前，所以选错文件不会破坏现有账本。
     */
    private fun parseBackup(jsonText: String): BackupPayload {
        val root = org.json.JSONObject(jsonText)
        if (!root.has("records")) {
            throw IllegalArgumentException("缺少 records 字段，可能不是本应用的备份")
        }
        // 所有版本的导出都带 version；缺了基本可以判定不是本应用的文件
        if (!root.has("version")) {
            throw IllegalArgumentException("缺少 version 字段，可能不是本应用的备份")
        }
        val recordArray = root.getJSONArray("records")
        val categoryArray = root.optJSONArray("categories")
        val accountArray = root.optJSONArray("accounts")
        val budgetArray = root.optJSONObject("budgets")
        val budgets = linkedMapOf<String, Long>()
        budgetArray?.keys()?.forEach { month ->
            if (MONTH_PATTERN.matches(month)) {
                val cents = budgetArray.optLong(month, -1L)
                if (cents >= 0L) budgets[month] = cents
            }
        }
        val legacyBudget = root.optLong("monthlyBudgetCents", 0L)
        if (budgets.isEmpty() && legacyBudget > 0L) {
            // 老备份只有全局预算，导入到当前自然月
            budgets[YearMonth.now().toString()] = legacyBudget
        }

        val recordValues = ArrayList<ContentValues>(recordArray.length())
        for (i in 0 until recordArray.length()) {
            val item = recordArray.optJSONObject(i)
                ?: throw IllegalArgumentException("第 ${i + 1} 条记录不是有效对象")
            val type = item.optString("type")
            if (type !in setOf(EXPENSE, INCOME, TRANSFER, BALANCE_ADJUSTMENT)) {
                throw IllegalArgumentException("第 ${i + 1} 条记录的类型无效")
            }
            val amountCents = item.optLong("amountCents", -1L)
            if (
                (type == BALANCE_ADJUSTMENT && amountCents == 0L) ||
                (type != BALANCE_ADJUSTMENT && amountCents <= 0L)
            ) {
                throw IllegalArgumentException("第 ${i + 1} 条记录的金额不正确")
            }
            val occurredAt = item.optLong("occurredAt", 0L)
            if (occurredAt <= 0L) {
                throw IllegalArgumentException("第 ${i + 1} 条记录的日期不正确")
            }
            val now = System.currentTimeMillis()
            recordValues += ContentValues().apply {
                put(COL_ACCOUNT_ID, item.optLong("accountId", 0L))
                put(COL_DESTINATION_ACCOUNT_ID, item.optLong("destinationAccountId", 0L))
                put(COL_TYPE, type)
                put(COL_AMOUNT_CENTS, amountCents)
                put(COL_CATEGORY, item.optString("category"))
                put(COL_NOTE, item.optString("note"))
                put(COL_OCCURRED_AT, occurredAt)
                put(COL_CREATED_AT, item.optLong("createdAt", now))
                put(COL_UPDATED_AT, item.optLong("updatedAt", now))
            }
        }

        val categoryValues = categoryArray?.let { array ->
            val list = ArrayList<ContentValues>(array.length())
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val type = item.optString("type")
                val name = item.optString("name").trim()
                if ((type != EXPENSE && type != INCOME) || name.isEmpty()) continue
                list += ContentValues().apply {
                    put(COL_CATEGORY_TYPE, type)
                    put(COL_CATEGORY_NAME, name)
                    put(COL_CATEGORY_SORT_ORDER, item.optInt("sortOrder", list.size))
                    put(COL_CATEGORY_IS_SYSTEM, if (item.optBoolean("isSystem", false)) 1 else 0)
                }
            }
            list
        }

        val accountValues = ArrayList<ContentValues>(accountArray?.length() ?: 0)
        val accountNames = mutableSetOf<String>()
        val accountIds = mutableSetOf<Long>()
        accountArray?.let { array ->
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                if (name.isEmpty() || !accountNames.add(name.lowercase())) continue
                val id = item.optLong("id", 0L)
                if (id > 0L && !accountIds.add(id)) continue
                accountValues += ContentValues().apply {
                    if (id > 0L) put("id", id)
                    put(COL_ACCOUNT_NAME, name)
                    put(
                        COL_ACCOUNT_TYPE,
                        AccountType.fromStorageName(item.optString("type")).storageName
                    )
                    put(
                        COL_ACCOUNT_INITIAL_BALANCE_CENTS,
                        item.optLong("initialBalanceCents", 0L).coerceAtLeast(0L)
                    )
                    put(COL_ACCOUNT_SORT_ORDER, item.optInt("sortOrder", i))
                }
            }
        }
        if (accountValues.isEmpty()) {
            accountValues += ContentValues().apply {
                put(COL_ACCOUNT_NAME, DEFAULT_ACCOUNT_NAME)
                put(COL_ACCOUNT_TYPE, AccountType.BANK_CARD.storageName)
                put(COL_ACCOUNT_INITIAL_BALANCE_CENTS, root.optLong("initialBalanceCents", 0L))
                put(COL_ACCOUNT_SORT_ORDER, 0)
            }
        }

        // 只要记录和账户都为空就不接受，避免一个 {"records":[],"accounts":[]} 就把账本清空
        if (recordValues.isEmpty() && accountValues.isEmpty()) {
            throw IllegalArgumentException("备份文件里没有任何数据")
        }

        return BackupPayload(
            initialBalanceCents = root.optLong("initialBalanceCents", 0L),
            monthlyBudgetCents = legacyBudget,
            budgets = budgets,
            records = recordValues,
            categories = categoryValues,
            accounts = accountValues
        )
    }

    suspend fun importBackupJson(jsonText: String): ImportSummary = withContext(Dispatchers.IO) {
        // 先校验，确认是合法备份后才开始改动数据库
        val payload = parseBackup(jsonText)
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_RECORDS, null, null)
            db.delete(TABLE_ACCOUNTS, null, null)
            db.delete(TABLE_SETTINGS, null, null)
            db.delete(TABLE_BUDGETS, null, null)

            payload.accounts.forEach { db.insert(TABLE_ACCOUNTS, null, it) }
            seedAccountsIfEmpty(db)

            insertSetting(
                db,
                KEY_INITIAL_BALANCE,
                payload.initialBalanceCents.toString()
            )
            val currentMonth = YearMonth.now().toString()
            insertSetting(
                db,
                KEY_MONTHLY_BUDGET,
                (payload.budgets[currentMonth] ?: payload.monthlyBudgetCents).toString()
            )
            payload.budgets.forEach { (month, cents) ->
                db.insertWithOnConflict(
                    TABLE_BUDGETS,
                    null,
                    ContentValues().apply {
                        put(COL_BUDGET_MONTH, month)
                        put(COL_BUDGET_CENTS, cents)
                    },
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            payload.records.forEach { db.insert(TABLE_RECORDS, null, it) }

            // 老备份没有 accountId，恢复后统一归到第一张卡。
            db.execSQL(
                """
                UPDATE records SET account_id = (
                    SELECT id FROM accounts ORDER BY sort_order ASC, id ASC LIMIT 1
                ) WHERE account_id IS NULL OR account_id = 0 OR account_id NOT IN (
                    SELECT id FROM accounts
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                UPDATE records SET destination_account_id = (
                    SELECT id FROM accounts
                    WHERE id != records.account_id
                    ORDER BY sort_order ASC, id ASC LIMIT 1
                )
                WHERE type = 'TRANSFER' AND (
                    destination_account_id IS NULL OR destination_account_id = 0 OR
                    destination_account_id NOT IN (SELECT id FROM accounts) OR
                    destination_account_id = account_id
                )
                """.trimIndent()
            )
            // 账户被去重到只剩一个时，上面的子查询会返回 NULL：转出方照扣、转入方被忽略，
            // 总余额会凭空少一笔。这种情况宁愿拒绝导入，也不能静默改账。
            val orphanTransfers = db.rawQuery(
                """
                SELECT COUNT(*) FROM records
                WHERE type = 'TRANSFER' AND (
                    destination_account_id IS NULL OR destination_account_id = 0 OR
                    destination_account_id = account_id OR
                    destination_account_id NOT IN (SELECT id FROM accounts)
                )
                """.trimIndent(),
                null
            ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
            if (orphanTransfers > 0) {
                throw IllegalArgumentException(
                    "备份里有 $orphanTransfers 条转账缺少有效的转入账户，已取消恢复（原有数据未改动）"
                )
            }

            val categories = payload.categories
            if (categories != null) {
                db.delete(TABLE_CATEGORIES, null, null)
                categories.forEach { db.insert(TABLE_CATEGORIES, null, it) }
            }

            // 老版本备份没有 categories 字段，这里兜底保证内置分类还在。
            // 必须和上面的删表/插表在同一个事务里：否则进程若死在中间，
            // 会留下「记录已替换但 category_id 全为 NULL」的半截状态。
            seedCategoriesIfEmptyInternal(db)

            // 分类是导入时重建的，这里按名字把记录的 category_id 重新关联上
            db.execSQL(
                """
                UPDATE records SET category_id = (
                    SELECT c.id FROM categories c
                    WHERE c.type = records.type AND c.name = records.category
                )
                """.trimIndent()
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        ImportSummary(
            recordCount = payload.records.size,
            categoryCount = payload.categories?.size ?: -1,
            accountCount = payload.accounts.size
        )
    }

    private fun insertSetting(db: SQLiteDatabase, key: String, value: String) {
        val values = ContentValues().apply {
            put(COL_KEY, key)
            put(COL_VALUE, value)
        }
        db.insertWithOnConflict(TABLE_SETTINGS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }
    private fun recordValues(
        accountId: Long,
        destinationAccountId: Long,
        type: String,
        amountCents: Long,
        category: String,
        categoryId: Long?,
        note: String,
        occurredAt: Long,
        now: Long
    ): ContentValues {
        return ContentValues().apply {
            put(COL_ACCOUNT_ID, accountId)
            put(COL_DESTINATION_ACCOUNT_ID, destinationAccountId)
            put(COL_TYPE, type)
            put(COL_AMOUNT_CENTS, amountCents)
            put(COL_CATEGORY, category)
            put(COL_CATEGORY_ID, categoryId)
            put(COL_NOTE, note)
            put(COL_OCCURRED_AT, occurredAt)
            put(COL_CREATED_AT, now)
            put(COL_UPDATED_AT, now)
        }
    }

    private fun insertCategoryInternal(
        db: SQLiteDatabase,
        type: String,
        name: String,
        sortOrder: Int,
        isSystem: Boolean
    ): Long {
        val values = ContentValues().apply {
            put(COL_CATEGORY_TYPE, type)
            put(COL_CATEGORY_NAME, name)
            put(COL_CATEGORY_SORT_ORDER, sortOrder)
            put(COL_CATEGORY_IS_SYSTEM, if (isSystem) 1 else 0)
        }
        return db.insert(TABLE_CATEGORIES, null, values)
    }

    private fun insertAccountInternal(
        db: SQLiteDatabase,
        name: String,
        type: String,
        initialBalanceCents: Long,
        sortOrder: Int
    ): Long {
        val values = ContentValues().apply {
            put(COL_ACCOUNT_NAME, name)
            put(COL_ACCOUNT_TYPE, type)
            put(COL_ACCOUNT_INITIAL_BALANCE_CENTS, initialBalanceCents)
            put(COL_ACCOUNT_SORT_ORDER, sortOrder)
        }
        return db.insert(TABLE_ACCOUNTS, null, values)
    }

    private fun buildRecords(cursor: Cursor): List<RecordEntity> {
        val records = mutableListOf<RecordEntity>()
        while (cursor.moveToNext()) {
            records += RecordEntity(
                id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                accountId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ACCOUNT_ID)),
                destinationAccountId = cursor.getLong(
                    cursor.getColumnIndexOrThrow(COL_DESTINATION_ACCOUNT_ID)
                ),
                type = cursor.getString(cursor.getColumnIndexOrThrow(COL_TYPE)),
                amountCents = cursor.getLong(cursor.getColumnIndexOrThrow(COL_AMOUNT_CENTS)),
                category = cursor.getString(cursor.getColumnIndexOrThrow(COL_CATEGORY)),
                note = cursor.getString(cursor.getColumnIndexOrThrow(COL_NOTE)),
                occurredAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_OCCURRED_AT)),
                createdAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_CREATED_AT)),
                updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_UPDATED_AT))
            )
        }
        return records
    }

    private fun buildAccounts(cursor: Cursor): List<AccountEntity> {
        val accounts = mutableListOf<AccountEntity>()
        while (cursor.moveToNext()) {
            accounts += AccountEntity(
                id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                name = cursor.getString(cursor.getColumnIndexOrThrow(COL_ACCOUNT_NAME)),
                type = cursor.getString(cursor.getColumnIndexOrThrow(COL_ACCOUNT_TYPE)),
                initialBalanceCents = cursor.getLong(
                    cursor.getColumnIndexOrThrow(COL_ACCOUNT_INITIAL_BALANCE_CENTS)
                ),
                sortOrder = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ACCOUNT_SORT_ORDER))
            )
        }
        return accounts
    }

    private fun buildCategories(cursor: Cursor): List<CategoryEntity> {
        val categories = mutableListOf<CategoryEntity>()
        while (cursor.moveToNext()) {
            categories += CategoryEntity(
                id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                type = cursor.getString(cursor.getColumnIndexOrThrow(COL_CATEGORY_TYPE)),
                name = cursor.getString(cursor.getColumnIndexOrThrow(COL_CATEGORY_NAME)),
                sortOrder = cursor.getInt(cursor.getColumnIndexOrThrow(COL_CATEGORY_SORT_ORDER)),
                isSystem = cursor.getInt(cursor.getColumnIndexOrThrow(COL_CATEGORY_IS_SYSTEM)) == 1
            )
        }
        return categories
    }

    companion object {
        private val MONTH_PATTERN = Regex("""\d{4}-(0[1-9]|1[0-2])""")

        const val KEY_INITIAL_BALANCE = "initial_balance_cents"
        const val KEY_MONTHLY_BUDGET = "monthly_budget_cents"
        const val EXPENSE = RecordKinds.EXPENSE
        const val INCOME = RecordKinds.INCOME
        const val TRANSFER = RecordKinds.TRANSFER
        const val BALANCE_ADJUSTMENT = RecordKinds.BALANCE_ADJUSTMENT
        const val DEFAULT_ACCOUNT_NAME = "默认卡"
        private const val TRANSFER_CATEGORY = "转账"
        private const val ADJUSTMENT_CATEGORY = "余额调整"

        private const val TABLE_RECORDS = "records"
        private const val TABLE_SETTINGS = "settings"
        private const val TABLE_CATEGORIES = "categories"
        private const val TABLE_BUDGETS = "budgets"
        private const val TABLE_ACCOUNTS = "accounts"
        private const val COL_TYPE = "type"
        private const val COL_AMOUNT_CENTS = "amount_cents"
        private const val COL_CATEGORY = "category"
        private const val COL_CATEGORY_ID = "category_id"
        private const val COL_BUDGET_MONTH = "month"
        private const val COL_BUDGET_CENTS = "cents"
        private const val COL_NOTE = "note"
        private const val COL_OCCURRED_AT = "occurred_at"
        private const val COL_CREATED_AT = "created_at"
        private const val COL_UPDATED_AT = "updated_at"
        private const val COL_KEY = "key"
        private const val COL_VALUE = "value"
        private const val COL_CATEGORY_TYPE = "type"
        private const val COL_CATEGORY_NAME = "name"
        private const val COL_CATEGORY_SORT_ORDER = "sort_order"
        private const val COL_CATEGORY_IS_SYSTEM = "is_system"
        private const val COL_ACCOUNT_ID = "account_id"
        private const val COL_DESTINATION_ACCOUNT_ID = "destination_account_id"
        private const val COL_ACCOUNT_NAME = "name"
        private const val COL_ACCOUNT_TYPE = "type"
        private const val COL_ACCOUNT_INITIAL_BALANCE_CENTS = "initial_balance_cents"
        private const val COL_ACCOUNT_SORT_ORDER = "sort_order"
    }
}
