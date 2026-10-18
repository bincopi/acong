package com.simplebook.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 本地自动备份：把备份 JSON 写到应用私有目录，只保留最近几份。
 * 不需要任何权限，卸载应用会一起删掉（所以云端备份仍然是必要的补充）。
 */
object BackupManager {
    private const val DIR_NAME = "backups"
    private const val KEEP_FILES = 7

    fun backupDir(context: Context): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun backupDirPath(context: Context): String = File(context.filesDir, DIR_NAME).absolutePath

    fun listBackups(context: Context): List<File> =
        backupDir(context)
            .listFiles { file -> file.isFile && file.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    fun writeBackup(context: Context, json: String): File {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(backupDir(context), "ledger-$stamp.json")
        file.writeText(json, Charsets.UTF_8)
        listBackups(context).drop(KEEP_FILES).forEach { it.delete() }
        return file
    }

    fun latestBackupTime(context: Context): Long? =
        listBackups(context).firstOrNull()?.lastModified()
}
