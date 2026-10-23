package com.sharkledger.app.data

import org.json.JSONArray
import org.json.JSONObject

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

    fun export(repo: Repo): String {
        val root = JSONObject()
        root.put("format", "sharkledger-backup")
        root.put("version", 4)
        root.put("exportedAt", System.currentTimeMillis())
        val db = repo.db.readableDatabase
        tables.forEach { (table, cols) ->
            val arr = JSONArray()
            db.rawQuery("SELECT ${cols.joinToString(",")} FROM $table", null).use { c ->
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
            root.put(table, arr)
        }
        return root.toString(2)
    }

    fun import(repo: Repo, text: String): Boolean {
        return try {
            val root = JSONObject(text)
            if (root.optString("format") != "sharkledger-backup") return false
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
                        db.insert(table, null, values)
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            repo.version.value = repo.version.value + 1
            true
        } catch (e: Exception) {
            false
        }
    }

    fun toXlsxRows(records: List<RecordItem>): List<List<Xlsx.Cell>> {
        val rows = mutableListOf<List<Xlsx.Cell>>()
        rows += listOf("日期", "时间", "类型", "分类", "金额", "账户", "备注").map { Xlsx.Cell.Text(it) }
        records.forEach { r ->
            val dt = com.sharkledger.app.ui.toLocal(r.occurredAt)
            rows += listOf(
                Xlsx.Cell.Text(dt.toLocalDate().toString()),
                Xlsx.Cell.Text(String.format("%02d:%02d", dt.hour, dt.minute)),
                Xlsx.Cell.Text(if (r.type == RecType.INCOME) "收入" else if (r.type == RecType.TRANSFER) "转账" else "支出"),
                Xlsx.Cell.Text(r.categoryName),
                Xlsx.Cell.Number(String.format(java.util.Locale.CHINA, "%.2f", r.amount / 100.0)),
                Xlsx.Cell.Text(r.accountName),
                Xlsx.Cell.Text(r.note)
            )
        }
        return rows
    }
}
