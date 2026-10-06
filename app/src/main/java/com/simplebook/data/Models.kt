package com.simplebook.data

data class RecordEntity(
    val id: Long = 0L,
    val type: String,
    val amountCents: Long,
    val category: String,
    val note: String,
    val occurredAt: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class CategoryEntity(
    val id: Long = 0L,
    val type: String,
    val name: String,
    val sortOrder: Int = 0,
    val isSystem: Boolean = false
)

data class ImportSummary(
    val recordCount: Int,
    val categoryCount: Int
)

sealed interface ImportOutcome {
    data class Success(val summary: ImportSummary) : ImportOutcome
    data class Failure(val message: String) : ImportOutcome
}

/** 待写入数据库的一条记录（截图记账批量保存时用） */
data class NewRecord(
    val type: String,
    val amountCents: Long,
    val category: String,
    val note: String,
    val occurredAt: Long
)
