package com.sharkledger.app.data

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import java.io.File
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 自动备份：全库数据指纹变化后，离开应用即写一份 JSON 到系统「下载」，只保留最近 [KEEP] 份。
 * 指纹 = 全部 9 张表规范化 JSON 的 SHA-256，因此任意表的增删改都会触发备份，且无变化时不重复写入。
 */
object AutoBackup {

    private const val PREF = "autobackup"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LAST_AT = "last_at"
    private const val KEY_LAST_FP = "last_fp"

    const val KEEP = 7
    private const val PREFIX = "sharkledger-auto-"

    private val lock = Any()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun lastAt(context: Context): Long = prefs(context).getLong(KEY_LAST_AT, 0L)

    /** 全库指纹：基于全部表的确定性 JSON 计算 SHA-256。 */
    fun fingerprint(repo: Repo): String = sha256(Backup.exportTables(repo).toString())

    private fun sha256(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** 返回 true 表示本次确实写了文件。force 用于「立即备份」。 */
    fun maybeRun(context: Context, repo: Repo, force: Boolean = false): Boolean = synchronized(lock) {
        if (!force && !isEnabled(context)) return false
        val tableData = runCatching { Backup.exportTables(repo) }.getOrNull() ?: return false
        val fp = sha256(tableData.toString())
        if (!force && fp == prefs(context).getString(KEY_LAST_FP, null)) return false
        val now = System.currentTimeMillis()
        val json = runCatching { Backup.export(repo, tableData) }.getOrNull() ?: return false
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        val name = "$PREFIX$stamp.json"
        val saved = Downloads.save(context, name, "application/json", json.toByteArray()) ?: return false
        prefs(context).edit().putLong(KEY_LAST_AT, now).putString(KEY_LAST_FP, fp).apply()
        prune(context, KEEP)
        saved.isNotEmpty()
    }

    private fun prune(context: Context, keep: Int) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME)
                val rows = mutableListOf<Long>()
                context.contentResolver.query(
                    collection,
                    projection,
                    "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
                    arrayOf("$PREFIX%"),
                    "${MediaStore.MediaColumns.DISPLAY_NAME} DESC"
                )?.use { c ->
                    while (c.moveToNext()) rows += c.getLong(0)
                }
                rows.drop(keep).forEach { id ->
                    context.contentResolver.delete(ContentUris.withAppendedId(collection, id), null, null)
                }
            } else {
                val dir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: return
                dir.listFiles { f -> f.name.startsWith(PREFIX) }
                    ?.sortedByDescending { it.name }
                    ?.drop(keep)
                    ?.forEach { it.delete() }
            }
        }
    }

    /** 删除全部自动备份（用于彻底清理）。 */
    fun clearAll(context: Context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.delete(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
                    arrayOf("$PREFIX%")
                )
            } else {
                val dir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: return
                dir.listFiles { f: File -> f.name.startsWith(PREFIX) }?.forEach { it.delete() }
            }
            prefs(context).edit().remove(KEY_LAST_AT).remove(KEY_LAST_FP).apply()
        }
    }

    /** 一条可恢复的自动备份。 */
    data class BackupFile(val name: String, val uri: android.net.Uri) {
        val timeText: String
            get() = name.removePrefix(PREFIX).removeSuffix(".json")
                .let { if (it.length == 15) "${it.substring(4, 6)}-${it.substring(6, 8)} ${it.substring(9, 11)}:${it.substring(11, 13)}" else it }
    }

    /** 按时间倒序列出已有的自动备份，供 App 内直接恢复（不依赖文件选择器）。 */
    fun recent(context: Context): List<BackupFile> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME)
            val out = mutableListOf<BackupFile>()
            context.contentResolver.query(
                collection, projection,
                "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
                arrayOf("$PREFIX%"),
                "${MediaStore.MediaColumns.DISPLAY_NAME} DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1) ?: continue
                    out += BackupFile(name, ContentUris.withAppendedId(collection, c.getLong(0)))
                }
            }
            out
        } else {
            val dir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
                ?: return emptyList()
            dir.listFiles { f -> f.name.startsWith(PREFIX) }
                ?.sortedByDescending { it.name }
                ?.map { BackupFile(it.name, android.net.Uri.fromFile(it)) }
                ?: emptyList()
        }
    }.getOrDefault(emptyList())

    fun restore(context: Context, repo: Repo, file: BackupFile): Boolean = runCatching {
        val text = context.contentResolver.openInputStream(file.uri)
            ?.bufferedReader()?.use { it.readText() } ?: return false
        Backup.import(repo, text)
    }.getOrDefault(false)

    fun lastAtText(context: Context): String {
        val at = lastAt(context)
        if (at <= 0L) return "尚未备份"
        val dt = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(at), java.time.ZoneId.systemDefault())
        return dt.format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
    }
}
