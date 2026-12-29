package com.sharkledger.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

internal fun computeNextOccurrence(
    cycle: Int,
    interval: Int,
    dayOfMonth: Int,
    fromAt: Long,
    zone: ZoneId = ZoneId.systemDefault()
): Long {
    val dt = Instant.ofEpochMilli(fromAt).atZone(zone).toLocalDateTime()
    val n = interval.coerceAtLeast(1).toLong()
    val next = when (cycle) {
        0 -> dt.plusDays(n)
        1 -> dt.plusWeeks(n)
        2 -> {
            val targetYm = YearMonth.from(dt.toLocalDate()).plusMonths(n)
            val anchor = if (dayOfMonth in 1..31) dayOfMonth else dt.dayOfMonth
            LocalDateTime.of(targetYm.atDay(anchor.coerceAtMost(targetYm.lengthOfMonth())), dt.toLocalTime())
        }
        else -> {
            val targetYm = YearMonth.of(dt.year + n.toInt(), dt.month)
            val anchor = if (dayOfMonth in 1..31) dayOfMonth else dt.dayOfMonth
            LocalDateTime.of(targetYm.atDay(anchor.coerceAtMost(targetYm.lengthOfMonth())), dt.toLocalTime())
        }
    }
    return next.atZone(zone).toInstant().toEpochMilli()
}

class Db(context: Context) : SQLiteOpenHelper(context.applicationContext, NAME, null, VERSION) {

    companion object {
        const val NAME = "sharkledger.db"
        const val VERSION = 9
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE book(
              id INTEGER PRIMARY KEY AUTOINCREMENT,
              name TEXT NOT NULL,
              color INTEGER NOT NULL DEFAULT 0,
              sort INTEGER NOT NULL DEFAULT 0,
              is_default INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE category(
              id INTEGER PRIMARY KEY AUTOINCREMENT,
              book_id INTEGER NOT NULL DEFAULT 0,
              name TEXT NOT NULL,
              icon TEXT NOT NULL DEFAULT 'other',
              type INTEGER NOT NULL DEFAULT 0,
              sort INTEGER NOT NULL DEFAULT 0,
              archived INTEGER NOT NULL DEFAULT 0,
              parent_id INTEGER NOT NULL DEFAULT 0,
              default_account_id INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE account(
              id INTEGER PRIMARY KEY AUTOINCREMENT,
              name TEXT NOT NULL,
              type INTEGER NOT NULL DEFAULT 0,
              initial INTEGER NOT NULL DEFAULT 0,
              sort INTEGER NOT NULL DEFAULT 0,
              archived INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE record(
              id INTEGER PRIMARY KEY AUTOINCREMENT,
              book_id INTEGER NOT NULL,
              type INTEGER NOT NULL,
              amount INTEGER NOT NULL,
              category_id INTEGER NOT NULL DEFAULT 0,
              account_id INTEGER NOT NULL DEFAULT 0,
              to_account_id INTEGER NOT NULL DEFAULT 0,
              note TEXT NOT NULL DEFAULT '',
              labels TEXT NOT NULL DEFAULT '',
              occurred_at INTEGER NOT NULL,
              created_at INTEGER NOT NULL,
              updated_at INTEGER NOT NULL,
              excluded INTEGER NOT NULL DEFAULT 0,
              deleted_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_record_book_time ON record(book_id, occurred_at)")
        db.execSQL(
            """
            CREATE TABLE budget(
              id INTEGER PRIMARY KEY AUTOINCREMENT,
              book_id INTEGER NOT NULL,
              category_id INTEGER NOT NULL DEFAULT 0,
              month TEXT NOT NULL,
              amount INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE label(
              id INTEGER PRIMARY KEY AUTOINCREMENT,
              name TEXT NOT NULL,
              sort INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE auto_record(
              id INTEGER PRIMARY KEY AUTOINCREMENT,
              book_id INTEGER NOT NULL,
              type INTEGER NOT NULL DEFAULT 0,
              amount INTEGER NOT NULL,
              category_id INTEGER NOT NULL DEFAULT 0,
              account_id INTEGER NOT NULL DEFAULT 0,
              note TEXT NOT NULL DEFAULT '',
              cycle INTEGER NOT NULL DEFAULT 2,
              day_of_week INTEGER NOT NULL DEFAULT 1,
              day_of_month INTEGER NOT NULL DEFAULT 1,
              next_at INTEGER NOT NULL DEFAULT 0,
              enabled INTEGER NOT NULL DEFAULT 1,
              interval INTEGER NOT NULL DEFAULT 1,
              end_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        createTemplateTable(db)
        createAssetTable(db)
        seed(db)
    }

    private fun createAssetTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS asset(
              id INTEGER PRIMARY KEY AUTOINCREMENT,
              name TEXT NOT NULL,
              icon TEXT NOT NULL DEFAULT 'other',
              value INTEGER NOT NULL DEFAULT 0,
              note TEXT NOT NULL DEFAULT '',
              sort INTEGER NOT NULL DEFAULT 0,
              created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    private fun createTemplateTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS template(
              id INTEGER PRIMARY KEY AUTOINCREMENT,
              book_id INTEGER NOT NULL DEFAULT 0,
              name TEXT NOT NULL,
              type INTEGER NOT NULL DEFAULT 0,
              category_id INTEGER NOT NULL DEFAULT 0,
              account_id INTEGER NOT NULL DEFAULT 0,
              amount INTEGER NOT NULL DEFAULT 0,
              note TEXT NOT NULL DEFAULT '',
              sort INTEGER NOT NULL DEFAULT 0,
              labels TEXT NOT NULL DEFAULT '',
              use_count INTEGER NOT NULL DEFAULT 0,
              used_at INTEGER NOT NULL DEFAULT 0,
              created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    private fun seed(db: SQLiteDatabase) {
        val now = System.currentTimeMillis()
        db.insert("book", null, ContentValues().apply {
            put("name", "日常账本")
            put("color", 0xFFCB05)
            put("sort", 0)
            put("is_default", 1)
        })

        var sort = 0
        Defaults.expense.forEach { (name, icon) ->
            db.insert("category", null, ContentValues().apply {
                put("name", name); put("icon", icon); put("type", RecType.EXPENSE); put("sort", sort++)
            })
        }
        sort = 0
        Defaults.income.forEach { (name, icon) ->
            db.insert("category", null, ContentValues().apply {
                put("name", name); put("icon", icon); put("type", RecType.INCOME); put("sort", sort++)
            })
        }

        Defaults.accounts.forEachIndexed { index, (name, type) ->
            db.insert("account", null, ContentValues().apply {
                put("name", name); put("type", type); put("sort", index); put("initial", 0L)
            })
        }

        seedLabels(db)
    }

    private fun seedLabels(db: SQLiteDatabase) {
        val empty = db.rawQuery("SELECT COUNT(*) FROM label", null).use {
            it.moveToFirst() && it.getInt(0) == 0
        }
        if (!empty) return
        Defaults.labels.forEachIndexed { index, name ->
            db.insert("label", null, ContentValues().apply {
                put("name", name); put("sort", index)
            })
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) seedLabels(db)
        if (oldVersion < 3) createTemplateTable(db)
        if (oldVersion < 4) {
            // v2 直接升到 v4 时，createTemplateTable 已按新结构建表，这里只补缺失列
            createTemplateTable(db)
            addColumnIfMissing(db, "template", "labels", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(db, "template", "use_count", "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "template", "used_at", "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "template", "created_at", "INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 5) {
            addColumnIfMissing(db, "record", "deleted_at", "INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 6) {
            addColumnIfMissing(db, "auto_record", "interval", "INTEGER NOT NULL DEFAULT 1")
            addColumnIfMissing(db, "auto_record", "end_at", "INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 7) {
            addColumnIfMissing(db, "category", "parent_id", "INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 8) {
            addColumnIfMissing(db, "category", "default_account_id", "INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 9) {
            createAssetTable(db)
        }
    }

    private fun addColumnIfMissing(db: SQLiteDatabase, table: String, column: String, ddl: String) {
        val exists = db.rawQuery("PRAGMA table_info($table)", null).use { c ->
            var found = false
            while (c.moveToNext()) if (c.getString(1) == column) found = true
            found
        }
        if (!exists) db.execSQL("ALTER TABLE $table ADD COLUMN $column $ddl")
    }
}

class Repo(context: Context) {

    val db = Db(context)
    val version = MutableStateFlow(0)

    private fun bump() {
        version.update { it + 1 }
    }

    fun notifyChanged() = bump()

    private fun writable(): SQLiteDatabase = db.writableDatabase

    // ---------------- 基础查询 ----------------

    fun books(): List<Book> {
        val list = mutableListOf<Book>()
        writable().rawQuery("SELECT id,name,color,sort,is_default FROM book ORDER BY sort, id", null).use { c ->
            while (c.moveToNext()) {
                list += Book(c.getLong(0), c.getString(1), c.getLong(2), c.getInt(3), c.getInt(4) == 1)
            }
        }
        return list
    }

    fun defaultBookId(): Long = books().firstOrNull { it.isDefault }?.id ?: books().firstOrNull()?.id ?: 1L

    fun categories(type: Int? = null, includeArchived: Boolean = false): List<Category> {
        val list = mutableListOf<Category>()
        val where = buildString {
            append(" WHERE 1=1")
            if (type != null) append(" AND type=$type")
            if (!includeArchived) append(" AND archived=0")
        }
        writable().rawQuery("SELECT id,book_id,name,icon,type,sort,archived,parent_id,default_account_id FROM category$where ORDER BY type, sort, id", null).use { c ->
            while (c.moveToNext()) {
                list += Category(
                    c.getLong(0), c.getLong(1), c.getString(2), c.getString(3),
                    c.getInt(4), c.getInt(5), c.getInt(6) == 1, c.getLong(7), c.getLong(8)
                )
            }
        }
        return list
    }

    fun accounts(includeArchived: Boolean = false): List<Account> {
        val list = mutableListOf<Account>()
        val where = if (includeArchived) "" else " WHERE archived=0"
        writable().rawQuery("SELECT id,name,type,initial,sort,archived FROM account$where ORDER BY sort, id", null).use { c ->
            while (c.moveToNext()) {
                list += Account(c.getLong(0), c.getString(1), c.getInt(2), c.getLong(3), c.getInt(4), c.getInt(5) == 1)
            }
        }
        return list
    }

    fun labels(): List<LabelItem> {
        val list = mutableListOf<LabelItem>()
        writable().rawQuery("SELECT id,name,sort FROM label ORDER BY sort, id", null).use { c ->
            while (c.moveToNext()) list += LabelItem(c.getLong(0), c.getString(1), c.getInt(2))
        }
        return list
    }

    fun labelMap(): Map<Long, String> {
        val map = HashMap<Long, String>()
        writable().rawQuery("SELECT id,name FROM label", null).use { c ->
            while (c.moveToNext()) map[c.getLong(0)] = c.getString(1)
        }
        return map
    }

    /** 按当前账本取模板，最近使用过的排在前面；没用过的按创建顺序。 */
    fun templates(bookId: Long, type: Int? = null): List<RecordTemplate> {
        val sb = StringBuilder(
            """SELECT t.id,t.name,t.type,t.category_id,IFNULL(c.name,'未分类'),IFNULL(c.icon,'other'),
                      t.account_id,t.amount,t.note,IFNULL(t.labels,''),t.use_count,t.used_at,t.created_at
               FROM template t LEFT JOIN category c ON c.id=t.category_id
               WHERE t.book_id=?"""
        )
        val args = mutableListOf(bookId.toString())
        if (type != null) { sb.append(" AND t.type=?"); args += type.toString() }
        sb.append(" ORDER BY t.used_at DESC, t.sort, t.id")
        val list = mutableListOf<RecordTemplate>()
        writable().rawQuery(sb.toString(), args.toTypedArray()).use { c ->
            while (c.moveToNext()) list += RecordTemplate(
                c.getLong(0), c.getString(1), c.getInt(2), c.getLong(3),
                c.getString(4), c.getString(5), c.getLong(6), c.getLong(7), c.getString(8) ?: "",
                c.getString(9) ?: "", c.getInt(10), c.getLong(11), c.getLong(12)
            )
        }
        return list
    }

    /** 超过 [days] 天没用过的模板（从未用过的按创建时间算），用于清理提示。 */
    fun staleTemplates(bookId: Long, days: Int): List<RecordTemplate> {
        val cutoff = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
        val list = mutableListOf<RecordTemplate>()
        writable().rawQuery(
            """SELECT t.id,t.name,t.type,t.category_id,IFNULL(c.name,'未分类'),IFNULL(c.icon,'other'),
                      t.account_id,t.amount,t.note,IFNULL(t.labels,''),t.use_count,t.used_at,t.created_at
               FROM template t LEFT JOIN category c ON c.id=t.category_id
               WHERE t.book_id=? AND (CASE WHEN t.used_at>0 THEN t.used_at ELSE t.created_at END) < CAST(? AS INTEGER)
               ORDER BY t.used_at, t.created_at""",
            // rawQuery 只接受字符串参数；CASE 表达式没有类型亲和性，
            // 不 CAST 会退化成文本比较，导致所有行都被判为过期
            arrayOf(bookId.toString(), cutoff.toString())
        ).use { c ->
            while (c.moveToNext()) list += RecordTemplate(
                c.getLong(0), c.getString(1), c.getInt(2), c.getLong(3),
                c.getString(4), c.getString(5), c.getLong(6), c.getLong(7), c.getString(8) ?: "",
                c.getString(9) ?: "", c.getInt(10), c.getLong(11), c.getLong(12)
            )
        }
        return list
    }

    fun touchTemplate(id: Long) {
        writable().execSQL(
            "UPDATE template SET use_count=use_count+1, used_at=? WHERE id=?",
            arrayOf<Any>(System.currentTimeMillis(), id)
        )
        bump()
    }

    fun deleteTemplates(ids: List<Long>) {
        if (ids.isEmpty()) return
        val w = writable()
        w.beginTransaction()
        try {
            ids.forEach { w.delete("template", "id=?", arrayOf(it.toString())) }
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
        bump()
    }

    fun addTemplate(
        name: String, type: Int, categoryId: Long, accountId: Long,
        amount: Long, note: String, bookId: Long, labels: String
    ) {
        val maxSort = writable().rawQuery("SELECT IFNULL(MAX(sort),0) FROM template", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
        val now = System.currentTimeMillis()
        writable().insert("template", null, ContentValues().apply {
            put("book_id", bookId); put("name", name); put("type", type)
            put("category_id", categoryId); put("account_id", accountId)
            put("amount", amount); put("note", note); put("sort", maxSort + 1)
            put("labels", labels); put("use_count", 0); put("used_at", 0); put("created_at", now)
        })
        bump()
    }

    fun deleteTemplate(id: Long) {
        writable().delete("template", "id=?", arrayOf(id.toString()))
        bump()
    }

    // ---------------- 流水 ----------------

    private fun mapRecords(sql: String, args: Array<String>): List<RecordItem> {
        val list = mutableListOf<RecordItem>()
        writable().rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                list += RecordItem(
                    id = c.getLong(0),
                    bookId = c.getLong(1),
                    type = c.getInt(2),
                    amount = c.getLong(3),
                    categoryId = c.getLong(4),
                    categoryName = c.getString(5),
                    categoryIcon = c.getString(6),
                    accountId = c.getLong(7),
                    accountName = c.getString(8),
                    toAccountId = c.getLong(9),
                    note = c.getString(10),
                    labels = c.getString(11),
                    occurredAt = c.getLong(12),
                    excluded = c.getInt(13) == 1,
                    toAccountName = c.getString(14) ?: ""
                )
            }
        }
        return list
    }

    private val recordSelect = """
        SELECT r.id, r.book_id, r.type, r.amount, r.category_id,
               IFNULL(c.name,''), IFNULL(c.icon,'other'), r.account_id, IFNULL(a.name,''),
               r.to_account_id, r.note, r.labels, r.occurred_at, r.excluded, IFNULL(b.name,'')
        FROM record r
        LEFT JOIN category c ON c.id = r.category_id
        LEFT JOIN account a ON a.id = r.account_id
        LEFT JOIN account b ON b.id = r.to_account_id
    """.trimIndent()

    fun recordsBetween(bookId: Long, from: Long, to: Long): List<RecordItem> =
        mapRecords(
            "$recordSelect WHERE r.deleted_at=0 AND r.book_id=? AND r.occurred_at>=? AND r.occurred_at<? ORDER BY r.occurred_at DESC, r.id DESC",
            arrayOf(bookId.toString(), from.toString(), to.toString())
        )

    fun recordById(id: Long): RecordItem? =
        mapRecords("$recordSelect WHERE r.id=? AND r.deleted_at=0", arrayOf(id.toString())).firstOrNull()

    fun search(
        bookId: Long,
        keyword: String,
        type: Int?,
        categoryId: Long?,
        from: Long?,
        to: Long?,
        labelId: Long? = null
    ): List<RecordItem> {
        val sb = StringBuilder("$recordSelect WHERE r.book_id=? AND r.deleted_at=0")
        val args = mutableListOf(bookId.toString())
        if (keyword.isNotBlank()) {
            sb.append(" AND (r.note LIKE ? OR c.name LIKE ?)")
            args += "%$keyword%"; args += "%$keyword%"
        }
        if (type != null) { sb.append(" AND r.type=?"); args += type.toString() }
        if (categoryId != null && categoryId > 0) {
            val ids = linkedSetOf(categoryId)
            val queue = ArrayDeque(listOf(categoryId))
            while (queue.isNotEmpty()) {
                val pid = queue.removeFirst()
                writable().rawQuery("SELECT id FROM category WHERE parent_id=?", arrayOf(pid.toString())).use { c ->
                    while (c.moveToNext()) {
                        val cid = c.getLong(0)
                        if (ids.add(cid)) queue.addLast(cid)
                    }
                }
            }
            val placeholders = ids.joinToString(",") { "?" }
            sb.append(" AND r.category_id IN ($placeholders)")
            ids.forEach { args += it.toString() }
        }
        if (from != null) { sb.append(" AND r.occurred_at>=?"); args += from.toString() }
        if (to != null) { sb.append(" AND r.occurred_at<?"); args += to.toString() }
        if (labelId != null) {
            sb.append(" AND (',' || IFNULL(r.labels,'') || ',') LIKE ?")
            args += "%,$labelId,%"
        }
        sb.append(" ORDER BY r.occurred_at DESC, r.id DESC LIMIT 500")
        return mapRecords(sb.toString(), args.toTypedArray())
    }

    /**
     * 标签维度汇总。labels 存的是逗号分隔 id，SQLite 无法拆分，
     * 因此先用 WHERE 把范围压到当前区间，再按 labels 组合分组后聚合。
     * 一笔记录可属于多个标签，金额会在各标签下各计一次；未打标签的归入「未标记」。
     */
    fun labelTotals(bookId: Long, from: Long, to: Long, type: Int): List<CategoryTotal> {
        val nameById = labelMap()
        val acc = HashMap<Long, Long>()
        var untagged = 0L
        writable().rawQuery(
            """SELECT IFNULL(labels,''), SUM(amount) FROM record
               WHERE book_id=? AND type=? AND occurred_at>=? AND occurred_at<? AND excluded=0 AND deleted_at=0
               GROUP BY labels""",
            arrayOf(bookId.toString(), type.toString(), from.toString(), to.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val raw = c.getString(0) ?: ""
                val sum = c.getLong(1)
                val validIds = if (raw.isBlank()) emptyList()
                else raw.split(',').mapNotNull { it.trim().toLongOrNull() }.filter { nameById.containsKey(it) }
                if (validIds.isEmpty()) untagged += sum
                else validIds.forEach { id -> acc[id] = (acc[id] ?: 0L) + sum }
            }
        }
        val list = acc.entries
            .mapNotNull { (id, total) -> nameById[id]?.let { CategoryTotal(id, it, "", total) } }
            .sortedByDescending { it.total }
            .toMutableList()
        if (untagged > 0) list += CategoryTotal(-1L, "未标记", "", untagged)
        return list
    }

    fun summary(bookId: Long, from: Long, to: Long): MonthSummary {
        writable().rawQuery(
            """SELECT IFNULL(SUM(CASE WHEN type=1 THEN amount ELSE 0 END),0),
                      IFNULL(SUM(CASE WHEN type=0 THEN amount ELSE 0 END),0)
               FROM record WHERE book_id=? AND occurred_at>=? AND occurred_at<? AND excluded=0 AND deleted_at=0""",
            arrayOf(bookId.toString(), from.toString(), to.toString())
        ).use { c ->
            return if (c.moveToFirst()) MonthSummary(c.getLong(0), c.getLong(1)) else MonthSummary(0, 0)
        }
    }

    fun categoryTotals(bookId: Long, from: Long, to: Long, type: Int): List<CategoryTotal> {
        val raw = mutableListOf<CategoryTotal>()
        writable().rawQuery(
            """SELECT r.category_id, IFNULL(c.name,'未分类'), IFNULL(c.icon,'other'), SUM(r.amount) t
               FROM record r LEFT JOIN category c ON c.id=r.category_id
               WHERE r.book_id=? AND r.type=? AND r.occurred_at>=? AND r.occurred_at<? AND r.excluded=0 AND r.deleted_at=0
               GROUP BY r.category_id ORDER BY t DESC""",
            arrayOf(bookId.toString(), type.toString(), from.toString(), to.toString())
        ).use { c ->
            while (c.moveToNext()) raw += CategoryTotal(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3))
        }
        // 二级分类的金额并入一级，图表与预算看到的是一级口径
        val cats = categories(type, includeArchived = true).associateBy { it.id }
        val agg = LinkedHashMap<Long, Long>()
        raw.forEach { t ->
            val self = cats[t.categoryId]
            val rootId = when {
                self == null -> t.categoryId
                self.parentId > 0L && cats.containsKey(self.parentId) -> self.parentId
                else -> self.id
            }
            agg[rootId] = (agg[rootId] ?: 0L) + t.total
        }
        return agg.map { (id, sum) ->
            val c = cats[id]
            CategoryTotal(id, c?.name ?: "未分类", c?.icon ?: "other", sum)
        }.sortedByDescending { it.total }
    }

    /** 当月超支的预算项：总预算（category_id=0）与各分类预算，按超支金额降序。 */
    fun budgetOvers(bookId: Long, from: Long, to: Long, month: String): List<BudgetOver> {
        val totals = categoryTotals(bookId, from, to, RecType.EXPENSE)
        val spentTotal = totals.sumOf { it.total }
        val byCat = totals.associateBy { it.categoryId }
        val list = mutableListOf<BudgetOver>()
        budgets(bookId, month).forEach { b ->
            if (b.amount <= 0) return@forEach
            if (b.categoryId == 0L) {
                if (spentTotal > b.amount) list += BudgetOver("本月总预算", b.amount, spentTotal)
            } else {
                val spent = byCat[b.categoryId]?.total ?: 0L
                if (spent > b.amount) list += BudgetOver(byCat[b.categoryId]?.name ?: "分类", b.amount, spent)
            }
        }
        return list.sortedByDescending { it.over }
    }

    fun dayTotals(bookId: Long, from: Long, to: Long): List<DayTotal> {
        val list = mutableListOf<DayTotal>()
        writable().rawQuery(
            """SELECT CAST(strftime('%d', r.occurred_at/1000, 'unixepoch', 'localtime') AS INTEGER) d,
                      IFNULL(SUM(CASE WHEN type=1 THEN amount ELSE 0 END),0),
                      IFNULL(SUM(CASE WHEN type=0 THEN amount ELSE 0 END),0)
               FROM record r WHERE r.book_id=? AND r.occurred_at>=? AND r.occurred_at<? AND r.excluded=0 AND r.deleted_at=0
               GROUP BY d ORDER BY d""",
            arrayOf(bookId.toString(), from.toString(), to.toString())
        ).use { c ->
            while (c.moveToNext()) list += DayTotal(c.getInt(0), c.getLong(1), c.getLong(2))
        }
        return list
    }

    /** 每日净支出序列，用于折线图（按所选粒度聚合）。 */
    fun trend(bookId: Long, from: Long, to: Long, type: Int, buckets: Int, stepMillis: Long): List<Long> {
        val arr = LongArray(buckets)
        writable().rawQuery(
            "SELECT occurred_at, amount FROM record WHERE book_id=? AND type=? AND occurred_at>=? AND occurred_at<? AND excluded=0 AND deleted_at=0",
            arrayOf(bookId.toString(), type.toString(), from.toString(), to.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val idx = ((c.getLong(0) - from) / stepMillis).toInt()
                if (idx in 0 until buckets) arr[idx] += c.getLong(1)
            }
        }
        return arr.toList()
    }

    /** 账户余额：initial + 收入 - 支出 ± 转账。 */
    fun accountBalances(): Map<Long, Long> {
        val map = HashMap<Long, Long>()
        writable().rawQuery(
            """SELECT account_id, SUM(delta) FROM (
                 SELECT account_id, CASE WHEN type=1 THEN amount ELSE -amount END AS delta
                   FROM record WHERE type IN (0,1) AND deleted_at=0
                 UNION ALL SELECT account_id, -amount FROM record WHERE type=2 AND deleted_at=0
                 UNION ALL SELECT to_account_id, amount FROM record WHERE type=2 AND to_account_id>0 AND deleted_at=0
               ) GROUP BY account_id""",
            null
        ).use { c ->
            while (c.moveToNext()) map[c.getLong(0)] = c.getLong(1)
        }
        val result = HashMap<Long, Long>()
        accounts(true).forEach { a -> result[a.id] = a.initial + (map[a.id] ?: 0L) }
        return result
    }

    // ---------------- 写入 ----------------

    fun addRecord(
        bookId: Long, type: Int, amount: Long, categoryId: Long, accountId: Long,
        toAccountId: Long = 0, note: String, labels: String, occurredAt: Long, excluded: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val id = writable().insert("record", null, ContentValues().apply {
            put("book_id", bookId); put("type", type); put("amount", amount)
            put("category_id", categoryId); put("account_id", accountId); put("to_account_id", toAccountId)
            put("note", note); put("labels", labels); put("occurred_at", occurredAt)
            put("created_at", now); put("updated_at", now); put("excluded", if (excluded) 1 else 0)
        })
        bump()
        return id
    }

    fun updateRecord(
        id: Long, type: Int, amount: Long, categoryId: Long, accountId: Long,
        note: String, labels: String, occurredAt: Long, excluded: Boolean,
        toAccountId: Long = 0
    ) {
        writable().update("record", ContentValues().apply {
            put("type", type); put("amount", amount); put("category_id", categoryId)
            put("account_id", accountId); put("to_account_id", toAccountId)
            put("note", note); put("labels", labels)
            put("occurred_at", occurredAt); put("updated_at", System.currentTimeMillis())
            put("excluded", if (excluded) 1 else 0)
        }, "id=?", arrayOf(id.toString()))
        bump()
    }

    /** 软删除：进回收站，可恢复。 */
    fun deleteRecord(id: Long) {
        val now = System.currentTimeMillis()
        writable().update(
            "record",
            ContentValues().apply { put("deleted_at", now); put("updated_at", now) },
            "id=?", arrayOf(id.toString())
        )
        bump()
    }

    fun deletedRecords(bookId: Long): List<RecordItem> = mapRecords(
        "$recordSelect WHERE r.book_id=? AND r.deleted_at>0 ORDER BY r.deleted_at DESC",
        arrayOf(bookId.toString())
    )

    fun restoreRecord(id: Long) {
        writable().update(
            "record",
            ContentValues().apply { put("deleted_at", 0); put("updated_at", System.currentTimeMillis()) },
            "id=?", arrayOf(id.toString())
        )
        bump()
    }

    /** 彻底删除，不可恢复。 */
    fun purgeRecord(id: Long) {
        writable().delete("record", "id=?", arrayOf(id.toString()))
        bump()
    }

    fun purgeAllDeleted(bookId: Long): Int {
        val count = writable().delete("record", "book_id=? AND deleted_at>0", arrayOf(bookId.toString()))
        if (count > 0) bump()
        return count
    }

    fun addCategory(name: String, icon: String, type: Int, parentId: Long = 0L, defaultAccountId: Long = 0L) {
        val maxSort = writable().rawQuery("SELECT IFNULL(MAX(sort),0) FROM category WHERE type=$type", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
        // 图标为空时兜底：子分类跟父分类同图标，一级分类用 other，避免界面出现空图标
        val fallbackIcon = if (parentId > 0L) {
            writable().rawQuery("SELECT icon FROM category WHERE id=$parentId", null).use {
                if (it.moveToFirst()) it.getString(0).orEmpty() else ""
            }
        } else ""
        val realIcon = icon.ifBlank { fallbackIcon }.ifBlank { "other" }
        writable().insert("category", null, ContentValues().apply {
            put("book_id", 0); put("name", name); put("icon", realIcon); put("type", type)
            put("sort", maxSort + 1); put("parent_id", parentId); put("default_account_id", defaultAccountId)
        })
        bump()
    }

    fun categoryRecordCount(id: Long): Int =
        writable().rawQuery("SELECT COUNT(*) FROM record WHERE category_id=? AND deleted_at=0", arrayOf(id.toString())).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }

    /** 删分类：其下记录转为「未分类」，并清掉绑定的预算，避免预算里留下孤儿条目。 */
    fun deleteCategory(id: Long) {
        val w = writable()
        w.beginTransaction()
        try {
            w.execSQL("UPDATE record SET category_id=0 WHERE category_id=?", arrayOf<Any>(id))
            w.execSQL("UPDATE category SET parent_id=0 WHERE parent_id=?", arrayOf<Any>(id))
            w.execSQL("UPDATE auto_record SET category_id=0 WHERE category_id=?", arrayOf<Any>(id))
            w.delete("budget", "category_id=?", arrayOf(id.toString()))
            w.delete("category", "id=?", arrayOf(id.toString()))
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
        bump()
    }

    fun updateCategory(id: Long, name: String, icon: String, defaultAccountId: Long) {
        val values = ContentValues().apply {
            put("name", name)
            put("default_account_id", defaultAccountId)
            // 图标传空就保留原值，别把已有图标刷成空字符串
            if (icon.isNotBlank()) put("icon", icon)
        }
        writable().update("category", values, "id=?", arrayOf(id.toString()))
        bump()
    }

    fun setCategoryArchived(id: Long, archived: Boolean) {
        writable().update("category", ContentValues().apply { put("archived", if (archived) 1 else 0) }, "id=?", arrayOf(id.toString()))
        bump()
    }

    fun addAccount(name: String, type: Int, initial: Long) {
        val maxSort = writable().rawQuery("SELECT IFNULL(MAX(sort),0) FROM account", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
        writable().insert("account", null, ContentValues().apply {
            put("name", name); put("type", type); put("initial", initial); put("sort", maxSort + 1)
        })
        bump()
    }

    fun updateAccount(id: Long, name: String, initial: Long, type: Int? = null) {
        val values = ContentValues().apply {
            put("name", name)
            put("initial", initial)
            if (type != null) put("type", type)
        }
        writable().update("account", values, "id=?", arrayOf(id.toString()))
        bump()
    }

    /* ---------- 非账户资产 ---------- */

    fun assets(): List<Asset> {
        val list = mutableListOf<Asset>()
        writable().rawQuery("SELECT id,name,icon,value,note,sort FROM asset ORDER BY sort, id", null).use { c ->
            while (c.moveToNext()) {
                list += Asset(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3), c.getString(4), c.getInt(5))
            }
        }
        return list
    }

    fun assetTotal(): Long = writable().rawQuery("SELECT IFNULL(SUM(value),0) FROM asset", null).use {
        if (it.moveToFirst()) it.getLong(0) else 0L
    }

    fun addAsset(name: String, icon: String, value: Long, note: String) {
        val maxSort = writable().rawQuery("SELECT IFNULL(MAX(sort),0) FROM asset", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
        writable().insert("asset", null, ContentValues().apply {
            put("name", name)
            put("icon", icon.ifBlank { "other" })
            put("value", value)
            put("note", note)
            put("sort", maxSort + 1)
            put("created_at", System.currentTimeMillis())
        })
        bump()
    }

    fun updateAsset(id: Long, name: String, icon: String, value: Long, note: String) {
        writable().update("asset", ContentValues().apply {
            put("name", name)
            put("icon", icon.ifBlank { "other" })
            put("value", value)
            put("note", note)
        }, "id=?", arrayOf(id.toString()))
        bump()
    }

    fun deleteAsset(id: Long) {
        writable().delete("asset", "id=?", arrayOf(id.toString()))
        bump()
    }

    /** 取或建「余额调整」分类，按方向分支出/收入两条，避免混进正常分类的同名项。 */
    private fun adjustCategoryId(type: Int): Long {
        categories(type).firstOrNull { it.name == "余额调整" }?.let { return it.id }
        return writable().insert("category", null, ContentValues().apply {
            put("name", "余额调整"); put("icon", "other"); put("type", type); put("sort", 99)
        })
    }

    /**
     * 对账：把账户账面余额拉到实际值，返回差额（分）。
     * 正数补一笔收入，负数补一笔支出，都记在「余额调整」分类下，计入收支统计。
     */
    fun reconcileAccount(bookId: Long, accountId: Long, actual: Long): Long {
        val book = accountBalances()[accountId] ?: 0L
        val diff = actual - book
        if (diff == 0L) return 0L
        val type = if (diff > 0) RecType.INCOME else RecType.EXPENSE
        addRecord(
            bookId = bookId,
            type = type,
            amount = if (diff > 0) diff else -diff,
            categoryId = adjustCategoryId(type),
            accountId = accountId,
            note = "对账调整",
            labels = "",
            occurredAt = System.currentTimeMillis()
        )
        return diff
    }

    fun addBook(name: String) {
        val maxSort = writable().rawQuery("SELECT IFNULL(MAX(sort),0) FROM book", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
        writable().insert("book", null, ContentValues().apply {
            put("name", name); put("color", 0xFFCB05); put("sort", maxSort + 1); put("is_default", 0)
        })
        bump()
    }

    fun renameBook(id: Long, name: String) {
        writable().update("book", ContentValues().apply { put("name", name) }, "id=?", arrayOf(id.toString()))
        bump()
    }

    /** 切换当前账本：只有一条记录的 is_default=1，其余清零。 */
    fun setDefaultBook(id: Long) {
        val w = writable()
        w.beginTransaction()
        try {
            w.execSQL("UPDATE book SET is_default=0")
            w.execSQL("UPDATE book SET is_default=1 WHERE id=?", arrayOf<Any>(id))
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
        bump()
    }

    fun deleteBook(id: Long) {
        val list = books()
        if (list.size <= 1) return
        val wasDefault = list.firstOrNull { it.id == id }?.isDefault == true
        val w = writable()
        w.beginTransaction()
        try {
            w.delete("record", "book_id=?", arrayOf(id.toString()))
            w.delete("budget", "book_id=?", arrayOf(id.toString()))
            w.delete("template", "book_id=?", arrayOf(id.toString()))
            w.delete("auto_record", "book_id=?", arrayOf(id.toString()))
            w.delete("book", "id=?", arrayOf(id.toString()))
            if (wasDefault) {
                list.firstOrNull { it.id != id }?.let { next ->
                    w.execSQL("UPDATE book SET is_default=1 WHERE id=?", arrayOf<Any>(next.id))
                }
            }
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
        bump()
    }

    fun addLabel(name: String) {
        val maxSort = writable().rawQuery("SELECT IFNULL(MAX(sort),0) FROM label", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
        writable().insert("label", null, ContentValues().apply { put("name", name); put("sort", maxSort + 1) })
        bump()
    }

    fun deleteLabel(id: Long) {
        val w = writable()
        val now = System.currentTimeMillis()
        val pattern = "%,$id,%"
        w.beginTransaction()
        try {
            w.delete("label", "id=?", arrayOf(id.toString()))
            stripLabelFromTable(w, "record", pattern, id, touchUpdatedAt = now)
            stripLabelFromTable(w, "template", pattern, id, touchUpdatedAt = null)
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
        bump()
    }

    private fun stripLabelFromTable(
        w: SQLiteDatabase,
        table: String,
        pattern: String,
        labelId: Long,
        touchUpdatedAt: Long?
    ) {
        val updates = mutableListOf<Pair<Long, String>>()
        w.rawQuery(
            "SELECT id, IFNULL(labels,'') FROM $table WHERE (',' || IFNULL(labels,'') || ',') LIKE ?",
            arrayOf(pattern)
        ).use { c ->
            while (c.moveToNext()) {
                val rowId = c.getLong(0)
                val cleaned = c.getString(1)
                    .split(',')
                    .mapNotNull { it.trim().toLongOrNull() }
                    .filter { it != labelId }
                    .joinToString(",")
                updates += rowId to cleaned
            }
        }
        updates.forEach { (rowId, cleaned) ->
            val values = ContentValues().apply {
                put("labels", cleaned)
                if (touchUpdatedAt != null) put("updated_at", touchUpdatedAt)
            }
            w.update(table, values, "id=?", arrayOf(rowId.toString()))
        }
    }

    // ---------------- 预算 ----------------

    fun budgets(bookId: Long, month: String): List<Budget> {
        val list = mutableListOf<Budget>()
        writable().rawQuery(
            "SELECT id,book_id,category_id,month,amount FROM budget WHERE book_id=? AND month=?",
            arrayOf(bookId.toString(), month)
        ).use { c ->
            while (c.moveToNext()) list += Budget(c.getLong(0), c.getLong(1), c.getLong(2), c.getString(3), c.getLong(4))
        }
        return list
    }

    fun setBudget(bookId: Long, categoryId: Long, month: String, amount: Long) {
        val w = writable()
        if (amount <= 0) {
            w.delete("budget", "book_id=? AND category_id=? AND month=?", arrayOf(bookId.toString(), categoryId.toString(), month))
        } else {
            val exists = w.rawQuery(
                "SELECT id FROM budget WHERE book_id=? AND category_id=? AND month=?",
                arrayOf(bookId.toString(), categoryId.toString(), month)
            ).use { it.moveToFirst() }
            if (exists) {
                w.update("budget", ContentValues().apply { put("amount", amount) }, "book_id=? AND category_id=? AND month=?",
                    arrayOf(bookId.toString(), categoryId.toString(), month))
            } else {
                w.insert("budget", null, ContentValues().apply {
                    put("book_id", bookId); put("category_id", categoryId); put("month", month); put("amount", amount)
                })
            }
        }
        bump()
    }

    // ---------------- 账单统计 ----------------

    /** 有记录的最早时间 */
    fun firstRecordAt(bookId: Long): Long? =
        writable().rawQuery("SELECT MIN(occurred_at) FROM record WHERE book_id=? AND deleted_at=0", arrayOf(bookId.toString())).use {
            if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null
        }

    fun recordCount(bookId: Long): Int =
        writable().rawQuery("SELECT COUNT(*) FROM record WHERE book_id=? AND deleted_at=0", arrayOf(bookId.toString())).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }

    fun activeDayCount(bookId: Long): Int =
        writable().rawQuery(
            "SELECT COUNT(DISTINCT strftime('%Y-%m-%d', occurred_at/1000, 'unixepoch', 'localtime')) FROM record WHERE book_id=? AND deleted_at=0",
            arrayOf(bookId.toString())
        ).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    fun maxUpdatedAt(): Long =
        writable().rawQuery("SELECT IFNULL(MAX(updated_at),0) FROM record", null).use {
            if (it.moveToFirst()) it.getLong(0) else 0L
        }

    // ---------------- 自动记账 ----------------

    fun autoRecords(): List<AutoRecord> {
        val list = mutableListOf<AutoRecord>()
        writable().rawQuery(
            """SELECT id,book_id,type,amount,category_id,account_id,note,cycle,day_of_week,day_of_month,next_at,enabled,
                      IFNULL(interval,1),IFNULL(end_at,0)
               FROM auto_record ORDER BY id""",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += AutoRecord(
                    c.getLong(0), c.getLong(1), c.getInt(2), c.getLong(3), c.getLong(4), c.getLong(5),
                    c.getString(6), c.getInt(7), c.getInt(8), c.getInt(9), c.getLong(10), c.getInt(11) == 1,
                    c.getInt(12).coerceAtLeast(1), c.getLong(13)
                )
            }
        }
        return list
    }

    /** cycle: 0 每天 1 每周 2 每月 3 每年；interval 为间隔倍数；endAt 为 0 表示不结束 */
    fun addAuto(
        bookId: Long, type: Int, amount: Long, categoryId: Long, accountId: Long,
        note: String, cycle: Int, dayOfMonth: Int, interval: Int = 1, endAt: Long = 0L
    ) {
        if (amount <= 0L) return
        val safeInterval = interval.coerceAtLeast(1)
        val anchorDay = dayOfMonth.coerceIn(1, 31)
        val baseMillis = fromLocalMillis(LocalDateTime.of(LocalDate.now(), LocalTime.of(9, 0)))
        val next = computeNextOccurrence(cycle, safeInterval, anchorDay, baseMillis)
        writable().insert("auto_record", null, ContentValues().apply {
            put("book_id", bookId); put("type", type); put("amount", amount)
            put("category_id", categoryId); put("account_id", accountId); put("note", note)
            put("cycle", cycle); put("day_of_week", LocalDate.now().dayOfWeek.value); put("day_of_month", anchorDay)
            put("next_at", next); put("enabled", 1)
            put("interval", safeInterval); put("end_at", endAt)
        })
        bump()
    }

    fun setAutoEnabled(id: Long, enabled: Boolean) {
        writable().update("auto_record", ContentValues().apply { put("enabled", if (enabled) 1 else 0) }, "id=?", arrayOf(id.toString()))
        bump()
    }

    fun deleteAuto(id: Long) {
        writable().delete("auto_record", "id=?", arrayOf(id.toString()))
        bump()
    }

    /** 补齐所有到期规则（可连续补多期），返回新建条数。到期日之后的规则自动停用。 */
    fun runDueAuto(): Int {
        val now = System.currentTimeMillis()
        var created = 0
        var changed = false
        val w = writable()
        w.beginTransaction()
        try {
            val bookIds = books().map { it.id }.toSet()
            val due = autoRecords().filter { it.enabled && it.amount > 0L && it.nextAt in 1..now }
            due.forEach { rule ->
                if (rule.bookId !in bookIds) {
                    w.update(
                        "auto_record",
                        ContentValues().apply { put("enabled", 0) },
                        "id=?", arrayOf(rule.id.toString())
                    )
                    changed = true
                    return@forEach
                }
                var cursor = rule.nextAt
                var guard = 0
                while (cursor in 1..now && guard < 366) {
                    if (rule.endAt > 0 && cursor > rule.endAt) break
                    w.insert("record", null, ContentValues().apply {
                        put("book_id", rule.bookId); put("type", rule.type); put("amount", rule.amount)
                        put("category_id", rule.categoryId); put("account_id", rule.accountId)
                        put("note", rule.note); put("labels", ""); put("occurred_at", cursor)
                        put("created_at", now); put("updated_at", now); put("excluded", 0)
                    })
                    created++
                    cursor = computeNextOccurrence(rule.cycle, rule.interval, rule.dayOfMonth, cursor)
                    guard++
                }
                val stopped = rule.endAt > 0L && cursor > rule.endAt
                w.update(
                    "auto_record",
                    ContentValues().apply {
                        put("next_at", cursor)
                        if (stopped) put("enabled", 0)
                    },
                    "id=?", arrayOf(rule.id.toString())
                )
                changed = true
            }
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
        if (created > 0 || changed) bump()
        return created
    }

    private fun fromLocalMillis(dt: LocalDateTime): Long =
        dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun mutate(block: () -> Unit) {
        block(); bump()
    }
}
