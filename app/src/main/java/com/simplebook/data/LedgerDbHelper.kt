package com.simplebook.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class LedgerDbHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    override fun onCreate(db: SQLiteDatabase) {
        createRecordsTable(db)
        createCategoriesTable(db)
        createSettingsTable(db)
        createBudgetsTable(db)
        createIndices(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 建表语句都带 IF NOT EXISTS，按版本号依次补齐缺失的表即可，不会动到已有数据
        if (oldVersion < 2) {
            createCategoriesTable(db)
        }
        if (oldVersion < 3) {
            createSettingsTable(db)
            createIndices(db)
        }
        if (oldVersion < 4) {
            // 记录改成按分类 id 关联（同时保留分类名快照，改名不影响历史显示）
            db.execSQL("ALTER TABLE records ADD COLUMN category_id INTEGER")
            createBudgetsTable(db)
            db.execSQL(
                """
                UPDATE records SET category_id = (
                    SELECT c.id FROM categories c
                    WHERE c.type = records.type AND c.name = records.category
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_records_category_id ON records(category_id)"
            )
            // 旧的全局预算迁移到当前月份
            db.execSQL(
                """
                INSERT OR IGNORE INTO budgets(month, cents)
                SELECT strftime('%Y-%m','now','localtime'), CAST(value AS INTEGER)
                FROM settings WHERE key = 'monthly_budget_cents'
                """.trimIndent()
            )
        }
    }

    private fun createRecordsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS records (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                type TEXT NOT NULL,
                amount_cents INTEGER NOT NULL,
                category TEXT NOT NULL,
                note TEXT NOT NULL,
                occurred_at INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                category_id INTEGER
            )
            """.trimIndent()
        )
    }

    private fun createBudgetsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS budgets (
                month TEXT PRIMARY KEY,
                cents INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun createCategoriesTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS categories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                type TEXT NOT NULL,
                name TEXT NOT NULL,
                sort_order INTEGER NOT NULL,
                is_system INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    private fun createSettingsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS settings (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun createIndices(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_records_occurred_at ON records(occurred_at)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_records_category_id ON records(category_id)"
        )
    }

    companion object {
        const val DATABASE_NAME = "simple_ledger.db"
        const val DATABASE_VERSION = 4
    }
}
