package com.sharkledger.app.data

import com.sharkledger.app.ui.parseIdList
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs

/** 整库 JSON 备份 / 恢复（用于换机迁移，不涉及网络）。 */
object Backup {

    private val tables = linkedMapOf(
        "book" to listOf("id", "name", "color", "sort", "is_default"),
        "category" to listOf(
            "id", "book_id", "name", "icon", "type", "sort", "archived",
            "parent_id", "default_account_id"
        ),
        "account" to listOf("id", "name", "type", "initial", "sort", "archived"),
        "asset" to listOf("id", "name", "icon", "value", "note", "sort", "created_at"),
        "record" to listOf(
            "id", "book_id", "type", "amount", "category_id", "account_id", "to_account_id",
            "note", "labels", "occurred_at", "created_at", "updated_at", "excluded", "deleted_at"
        ),
        "budget" to listOf("id", "book_id", "category_id", "month", "amount"),
        "label" to listOf("id", "name", "sort"),
        "auto_record" to listOf(
            "id", "book_id", "type", "amount", "category_id", "account_id", "note",
            "cycle", "day_of_week", "day_of_month", "next_at", "enabled", "interval", "end_at"
        ),
        "template" to listOf(
            "id", "book_id", "name", "type", "category_id", "account_id", "amount", "note",
            "sort", "labels", "use_count", "used_at", "created_at"
        )
    )

    /** 确定性导出全部表数据（按 id 排序），供整库备份与自动备份指纹共用。 */
    fun exportTables(repo: Repo): JSONObject {
        val data = JSONObject()
        val db = repo.db.readableDatabase
        tables.forEach { (table, cols) ->
            val arr = JSONArray()
            db.rawQuery("SELECT ${cols.joinToString(",")} FROM $table ORDER BY id", null).use { c ->
                while (c.moveToNext()) {
                    val o = JSONObject()
                    cols.forEachIndexed { i, col ->
                        when (c.getType(i)) {
                            android.database.Cursor.FIELD_TYPE_INTEGER -> o.put(col, c.getLong(i))
                            android.database.Cursor.FIELD_TYPE_FLOAT -> o.put(col, c.getDouble(i))
                            android.database.Cursor.FIELD_TYPE_NULL -> o.put(col, JSONObject.NULL)
                            else -> o.put(col, c.getString(i))
                        }
                    }
                    arr.put(o)
                }
            }
            data.put(table, arr)
        }
        return data
    }

    fun export(repo: Repo, tableData: JSONObject = exportTables(repo)): String {
        val root = JSONObject()
        root.put("format", "sharkledger-backup")
        root.put("version", 4)
        root.put("exportedAt", System.currentTimeMillis())
        tables.keys.forEach { table ->
            root.put(table, tableData.optJSONArray(table) ?: JSONArray())
        }
        return root.toString(2)
    }

    fun import(repo: Repo, text: String): Boolean {
        return try {
            val root = JSONObject(text)
            if (root.optString("format") != "sharkledger-backup") return false
            val bookArr = root.optJSONArray("book") ?: return false
            if (bookArr.length() == 0) return false
            val db = repo.db.writableDatabase
            db.beginTransaction()
            try {
                tables.keys.forEach { db.delete(it, null, null) }
                tables.forEach { (table, cols) ->
                    val arr = root.optJSONArray(table) ?: return@forEach
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val values = android.content.ContentValues()
                        cols.forEach { col ->
                            if (o.has(col) && !o.isNull(col)) {
                                val v = o.get(col)
                                when (v) {
                                    is Int, is Long -> values.put(col, o.getLong(col))
                                    is Double -> values.put(col, o.getDouble(col))
                                    else -> values.put(col, o.getString(col))
                                }
                            }
                        }
                        db.insertOrThrow(table, null, values)
                    }
                }
                val hasDefault = db.rawQuery("SELECT COUNT(*) FROM book WHERE is_default=1", null).use {
                    it.moveToFirst() && it.getInt(0) > 0
                }
                if (!hasDefault) {
                    db.execSQL("UPDATE book SET is_default=1 WHERE id=(SELECT id FROM book ORDER BY sort, id LIMIT 1)")
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            repo.notifyChanged()
            true
        } catch (e: Exception) {
            false
        }
    }

    fun toXlsxRows(
        records: List<RecordItem>,
        labelMap: Map<Long, String> = emptyMap()
    ): List<List<Xlsx.Cell>> {
        val rows = mutableListOf<List<Xlsx.Cell>>()
        rows += listOf("日期", "时间", "类型", "分类", "金额", "账户", "转入账户", "标签", "备注")
            .map { Xlsx.Cell.Text(it) }
        records.forEach { r ->
            val dt = com.sharkledger.app.ui.toLocal(r.occurredAt)
            val sign = if (r.amount < 0L) "-" else ""
            val mag = if (r.amount == Long.MIN_VALUE) Long.MAX_VALUE else abs(r.amount)
            val amountStr = String.format(Locale.US, "%s%d.%02d", sign, mag / 100L, mag % 100L)
            val categoryText = if (r.type == RecType.TRANSFER) "转账" else r.categoryName.ifBlank { "未分类" }
            val labelsText = parseIdList(r.labels)
                .mapNotNull { labelMap[it] }
                .joinToString(" ") { "#$it" }
            rows += listOf(
                Xlsx.Cell.Text(dt.toLocalDate().toString()),
                Xlsx.Cell.Text(String.format(Locale.US, "%02d:%02d", dt.hour, dt.minute)),
                Xlsx.Cell.Text(
                    when (r.type) {
                        RecType.INCOME -> "收入"
                        RecType.TRANSFER -> "转账"
                        else -> "支出"
                    }
                ),
                Xlsx.Cell.Text(categoryText),
                Xlsx.Cell.Number(amountStr),
                Xlsx.Cell.Text(r.accountName),
                Xlsx.Cell.Text(if (r.type == RecType.TRANSFER) r.toAccountName else ""),
                Xlsx.Cell.Text(labelsText),
                Xlsx.Cell.Text(r.note)
            )
        }
        return rows
    }
}
