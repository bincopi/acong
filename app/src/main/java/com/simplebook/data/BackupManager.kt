package com.simplebook.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 本地手动备份：只有用户主动点击时才写入应用私有目录。
 * 现有历史备份不会自动删除；手动创建时仍只保留最近几份。
 */
object BackupManager {
    private const val DIR_NAME = "backups"
    private const val KEEP_FILES = 7

    fun backupDir(context: Context): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun listBackups(context: Context): List<File> =
        backupDir(context)
            .listFiles { file -> file.isFile && file.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    fun writeManualBackup(context: Context, json: String): File {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(backupDir(context), "ledger-$stamp.json")
        file.writeText(json, Charsets.UTF_8)
        listBackups(context).drop(KEEP_FILES).forEach { it.delete() }
        return file
    }
}
