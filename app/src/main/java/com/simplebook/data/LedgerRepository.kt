package com.simplebook.data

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

    /** 分类表为空时补上内置分类；备份恢复后也会调用一次做兜底。 */
    private fun seedCategoriesIfEmpty(db: SQLiteDatabase) {
        val count = db.rawQuery("SELECT COUNT(*) FROM categories", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
        if (count > 0) return

        val expenseNames = listOf("餐饮", "交通", "购物", "居住", "娱乐", "医疗", "教育", "其他")
        val incomeNames = listOf("工资", "奖金", "理财", "红包", "其他")
        db.beginTransaction()
        try {
            expenseNames.forEachIndexed { index, name ->
                insertCategoryInternal(db, EXPENSE, name, index, true)
            }
            incomeNames.forEachIndexed { index, name ->
                insertCategoryInternal(db, INCOME, name, index, true)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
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
        val type = db.query(
            TABLE_CATEGORIES,
            arrayOf(COL_CATEGORY_TYPE),
            "id = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            ?: return@withContext false
        if (categoryExists(db, type, name, excludeId = id)) return@withContext false

        db.beginTransaction()
        try {
            db.update(
                TABLE_CATEGORIES,
                ContentValues().apply { put(COL_CATEGORY_NAME, name) },
                "id = ?",
                arrayOf(id.toString())
            )
            db.update(
                TABLE_RECORDS,
                ContentValues().apply { put(COL_CATEGORY, name) },
                "category_id = ?",
                arrayOf(id.toString())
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
        type: String,
        amountCents: Long,
        category: String,
        note: String,
        occurredAt: Long
    ): Long = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val now = System.currentTimeMillis()
        val values = recordValues(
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
        type: String,
        amountCents: Long,
        category: String,
        note: String,
        occurredAt: Long
    ) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val values = recordValues(
            type = type,
            amountCents = amountCents,
            category = category,
            categoryId = categoryIdFor(db, type, category),
            note = note,
            occurredAt = occurredAt,
            now = System.currentTimeMillis()
        )
        db.update(
            TABLE_RECORDS,
            values,
            "id = ?",
            arrayOf(id.toString())
        )
    }

    suspend fun deleteRecord(id: Long) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete(
            TABLE_RECORDS,
            "id = ?",
            arrayOf(id.toString())
        )
    }

    suspend fun getInitialBalanceCents(): Long = withContext(Dispatchers.IO) {
        dbHelper.readableDatabase.query(
            TABLE_SETTINGS,
            arrayOf(COL_VALUE),
            "`key` = ?",
            arrayOf(KEY_INITIAL_BALANCE),
            null,
            null,
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
    }

    suspend fun setInitialBalanceCents(cents: Long) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(COL_KEY, KEY_INITIAL_BALANCE)
            put(COL_VALUE, cents.toString())
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            TABLE_SETTINGS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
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

    suspend fun setMonthlyBudgetCents(cents: Long) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(COL_KEY, KEY_MONTHLY_BUDGET)
            put(COL_VALUE, cents.toString())
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            TABLE_SETTINGS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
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
        val records = dbHelper.readableDatabase.query(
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
        builder.append("日期,类型,分类,金额(元),备注\n")
        records.forEach { record ->
            builder.append(formatter.format(java.util.Date(record.occurredAt))).append(',')
            builder.append(if (record.type == EXPENSE) "支出" else "收入").append(',')
            builder.append(csvCell(record.category)).append(',')
            builder.append(String.format(java.util.Locale.US, "%.2f", record.amountCents / 100.0))
                .append(',')
            builder.append(csvCell(record.note)).append('\n')
        }
        builder.toString()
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

        val initialBalance = getInitialBalanceCents()
        val legacyBudget = budgets[YearMonth.now().toString()] ?: getMonthlyBudgetCents()

        val root = org.json.JSONObject()
        root.put("version", 2)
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
        val categories: List<ContentValues>?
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
        val recordArray = root.getJSONArray("records")
        val categoryArray = root.optJSONArray("categories")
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
            if (type != EXPENSE && type != INCOME) {
                throw IllegalArgumentException("第 ${i + 1} 条记录的类型不是支出/收入")
            }
            val amountCents = item.optLong("amountCents", -1L)
            if (amountCents <= 0L) {
                throw IllegalArgumentException("第 ${i + 1} 条记录的金额不正确")
            }
            val occurredAt = item.optLong("occurredAt", 0L)
            if (occurredAt <= 0L) {
                throw IllegalArgumentException("第 ${i + 1} 条记录的日期不正确")
            }
            val now = System.currentTimeMillis()
            recordValues += ContentValues().apply {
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

        if (recordValues.isEmpty() && categoryValues.isNullOrEmpty()) {
            throw IllegalArgumentException("备份文件里没有任何数据")
        }

        return BackupPayload(
            initialBalanceCents = root.optLong("initialBalanceCents", 0L),
            monthlyBudgetCents = legacyBudget,
            budgets = budgets,
            records = recordValues,
            categories = categoryValues
        )
    }

    suspend fun importBackupJson(jsonText: String): ImportSummary = withContext(Dispatchers.IO) {
        // 先校验，确认是合法备份后才开始改动数据库
        val payload = parseBackup(jsonText)
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_RECORDS, null, null)
            db.delete(TABLE_SETTINGS, null, null)
            db.delete(TABLE_BUDGETS, null, null)

            insertSetting(db, KEY_INITIAL_BALANCE, payload.initialBalanceCents.toString())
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

            val categories = payload.categories
            if (categories != null) {
                db.delete(TABLE_CATEGORIES, null, null)
                categories.forEach { db.insert(TABLE_CATEGORIES, null, it) }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        // 老版本备份没有 categories 字段，这里兜底保证内置分类还在
        seedCategoriesIfEmpty(db)

        // 分类是导入时重建的，这里按名字把记录的 category_id 重新关联上
        db.execSQL(
            """
            UPDATE records SET category_id = (
                SELECT c.id FROM categories c
                WHERE c.type = records.type AND c.name = records.category
            )
            """.trimIndent()
        )

        ImportSummary(
            recordCount = payload.records.size,
            categoryCount = payload.categories?.size ?: -1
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
        type: String,
        amountCents: Long,
        category: String,
        categoryId: Long?,
        note: String,
        occurredAt: Long,
        now: Long
    ): ContentValues {
        return ContentValues().apply {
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

    private fun buildRecords(cursor: Cursor): List<RecordEntity> {
        val records = mutableListOf<RecordEntity>()
        while (cursor.moveToNext()) {
            records += RecordEntity(
                id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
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
        const val EXPENSE = "EXPENSE"
        const val INCOME = "INCOME"

        private const val TABLE_RECORDS = "records"
        private const val TABLE_SETTINGS = "settings"
        private const val TABLE_CATEGORIES = "categories"
        private const val TABLE_BUDGETS = "budgets"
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
    }
}
