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
        createAccountsTable(db)
        ensureDefaultAccount(db)
        createIndices(db)
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_records_category_id ON records(category_id)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_records_account_id ON records(account_id)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_records_destination_account_id " +
                "ON records(destination_account_id)"
        )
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
        if (oldVersion < 5) {
            createAccountsTable(db)
            db.execSQL("ALTER TABLE records ADD COLUMN account_id INTEGER")

            val initialBalance = db.rawQuery(
                "SELECT CAST(value AS INTEGER) FROM settings WHERE `key` = 'initial_balance_cents'",
                null
            ).use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else 0L
            }
            ensureDefaultAccount(db, initialBalance)

            // 旧版本的全部流水都属于原来的默认账户。
            db.execSQL(
                """
                UPDATE records SET account_id = (
                    SELECT id FROM accounts ORDER BY sort_order ASC, id ASC LIMIT 1
                ) WHERE account_id IS NULL
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_records_account_id ON records(account_id)"
            )
        }
        if (oldVersion < 6) {
            if (oldVersion >= 5) {
                db.execSQL(
                    "ALTER TABLE accounts ADD COLUMN type TEXT NOT NULL DEFAULT 'BANK_CARD'"
                )
            }
            db.execSQL("ALTER TABLE records ADD COLUMN destination_account_id INTEGER")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_records_destination_account_id " +
                    "ON records(destination_account_id)"
            )
        }
        if (oldVersion == 6) {
            /*
             * v0.7.0 把账户设置金额当成期初余额，导致旧流水又被扣了一次。
             * 升级时把该金额校准为当前余额；已有手动余额调整的账户保持不动。
             *
             * 只能对 oldVersion == 6 执行：v5 及更早的版本没有这个问题，
             * 挂成 `< 7` 会让 v0.5.x/v0.6.x 直升的用户被插一条反向校准，
             * 把全部历史流水的影响一次性抵消掉。
             */
            val now = System.currentTimeMillis()
            db.execSQL(
                """
                WITH account_effects AS (
                    SELECT
                        a.id AS account_id,
                        COALESCE(SUM(
                            CASE
                                WHEN r.type = 'INCOME' AND r.account_id = a.id
                                    THEN r.amount_cents
                                WHEN r.type = 'EXPENSE' AND r.account_id = a.id
                                    THEN -r.amount_cents
                                WHEN r.type = 'TRANSFER' AND r.account_id = a.id
                                    THEN -r.amount_cents
                                WHEN r.type = 'TRANSFER' AND r.destination_account_id = a.id
                                    THEN r.amount_cents
                                WHEN r.type = 'BALANCE_ADJUSTMENT' AND r.account_id = a.id
                                    THEN r.amount_cents
                                ELSE 0
                            END
                        ), 0) AS effect
                    FROM accounts a
                    LEFT JOIN records r
                        ON r.account_id = a.id OR r.destination_account_id = a.id
                    GROUP BY a.id
                )
                INSERT INTO records(
                    type, amount_cents, category, note, occurred_at,
                    created_at, updated_at, category_id, account_id,
                    destination_account_id
                )
                SELECT
                    'BALANCE_ADJUSTMENT', -e.effect, '余额调整',
                    '升级 v0.7.1 账户余额校准', ?, ?, ?, NULL, e.account_id, 0
                FROM account_effects e
                WHERE e.effect != 0
                  AND NOT EXISTS (
                      SELECT 1 FROM records r
                      WHERE r.account_id = e.account_id
                        AND r.type = 'BALANCE_ADJUSTMENT'
                  )
                """.trimIndent(),
                arrayOf(now.toString(), now.toString(), now.toString())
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
                category_id INTEGER,
                account_id INTEGER,
                destination_account_id INTEGER
            )
            """.trimIndent()
        )
    }

    private fun createAccountsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS accounts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                type TEXT NOT NULL DEFAULT 'BANK_CARD',
                initial_balance_cents INTEGER NOT NULL DEFAULT 0,
                sort_order INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    private fun ensureDefaultAccount(db: SQLiteDatabase, initialBalanceCents: Long = 0L) {
        val count = db.rawQuery("SELECT COUNT(*) FROM accounts", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
        if (count == 0) {
            db.execSQL(
                "INSERT INTO accounts(name, initial_balance_cents, sort_order) VALUES (?, ?, 0)",
                arrayOf("默认卡", initialBalanceCents)
            )
        }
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
        // 只建与当前表结构同期的索引。category_id 索引要等 v4 的 ALTER TABLE 之后才能建，
        // 放在这里会让 v1/v2 的库在 <3 分支报 "no such column: category_id"。
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_records_occurred_at ON records(occurred_at)"
        )
    }

    companion object {
        const val DATABASE_NAME = "simple_ledger.db"
        const val DATABASE_VERSION = 7
    }
}
