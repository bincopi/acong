package com.simplebook.screenshot

import com.simplebook.ui.model.RecordType

/**
 * 一行 OCR 结果。带位置是为了还原「账单列表」这种版面：
 * 同一行的文字纵向位置接近、横向用 left 区分，不同行上下分开。
 */
data class OcrLine(
    val text: String,
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0
) {
    val centerY: Int get() = (top + bottom) / 2
    val height: Int get() = (bottom - top).coerceAtLeast(1)
}

/** 从截图里解析出来、等待用户确认的一条记录 */
data class ImportCandidate(
    val id: Long,
    val type: RecordType,
    val amountCents: Long,
    val category: String,
    val note: String,
    val occurredAt: Long,
    val selected: Boolean = true,
    /** 识别出这条记录所依据的原始文字，方便用户核对 */
    val evidence: String = ""
)

data class ParseResult(
    val candidates: List<ImportCandidate>,
    val rawText: String,
    val hint: String? = null
)
