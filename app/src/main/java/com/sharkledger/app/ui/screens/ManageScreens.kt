package com.sharkledger.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharkledger.app.data.Account
import com.sharkledger.app.data.Book
import com.sharkledger.app.data.Category
import com.sharkledger.app.data.LabelItem
import com.sharkledger.app.data.RecType
import com.sharkledger.app.data.RecordItem
import com.sharkledger.app.data.RecordTemplate
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.CategoryBadge
import com.sharkledger.app.ui.HLine
import com.sharkledger.app.ui.Ico
import com.sharkledger.app.ui.LocalRepo
import com.sharkledger.app.ui.Segmented
import com.sharkledger.app.ui.SubPageBar
import com.sharkledger.app.ui.centsToInput
import com.sharkledger.app.ui.dayTitle
import com.sharkledger.app.ui.money
import com.sharkledger.app.ui.parseAmountToCents
import com.sharkledger.app.ui.rememberData
import com.sharkledger.app.ui.toLocal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun SimpleBar(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    SubPageBar(title, onBack, action)
}

/* ---------------- 账本 ---------------- */

@Composable
fun BooksScreen(onBack: () -> Unit) {
    val repo = LocalRepo.current
    val scope = rememberCoroutineScope()
    val books = rememberData(initial = emptyList<Book>()) { repo.books() }
    var add by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Book?>(null) }
    var pendingDeleteBook by remember { mutableStateOf<Book?>(null) }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SimpleBar("我的账本", onBack) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { add = true },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.Add, "新建", Modifier.size(21.dp), tint = C.Ink) }
        }
        LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
            items(books, key = { it.id }) { b ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(14.dp)).background(Color.White)
                        .clickable {
                            if (!b.isDefault) scope.launch(Dispatchers.IO) { repo.setDefaultBook(b.id) }
                        }
                        .padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(C.BrandSoft),
                        contentAlignment = Alignment.Center
                    ) { Text("账", fontSize = 14.sp, color = Color(0xFF7A5B00)) }
                    Spacer(Modifier.width(12.dp))
                    Text(b.name, fontSize = 15.sp, color = C.Ink)
                    if (b.isDefault) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier.clip(RoundedCornerShape(8.dp)).background(C.Brand)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("当前", fontSize = 10.sp, color = C.Ink)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(
                        Icons.Outlined.Edit, "重命名", Modifier.size(18.dp)
                            .clickable { editing = b }.padding(end = 2.dp), tint = C.Ink3
                    )
                    Spacer(Modifier.width(14.dp))
                    if (books.size > 1) {
                        Icon(
                            Icons.Outlined.Delete, "删除", Modifier.size(19.dp)
                                .clickable { pendingDeleteBook = b }, tint = C.Ink3
                        )
                    }
                }
            }
        }
    }

    pendingDeleteBook?.let { b ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBook = null },
            title = { Text("删除账本「${b.name}」") },
            text = {
                Text(
                    "该账本下的所有记录、预算、模板与自动规则都会一并删除，无法撤销。",
                    fontSize = 13.sp,
                    color = C.Ink2
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = b.id
                    pendingDeleteBook = null
                    scope.launch(Dispatchers.IO) { repo.deleteBook(id) }
                }) { Text("删除", color = C.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBook = null }) { Text("取消", color = C.Ink2) }
            }
        )
    }

    if (add) {
        TextInputDialog(
            title = "新建账本",
            initial = "",
            placeholder = "账本名称",
            onDismiss = { add = false },
            onConfirm = { name ->
                add = false
                if (name.isNotBlank()) scope.launch(Dispatchers.IO) { repo.addBook(name) }
            }
        )
    }
    editing?.let { b ->
        TextInputDialog(
            title = "重命名账本",
            initial = b.name,
            placeholder = "账本名称",
            onDismiss = { editing = null },
            onConfirm = { name ->
                val id = b.id
                editing = null
                if (name.isNotBlank()) scope.launch(Dispatchers.IO) { repo.renameBook(id, name) }
            }
        )
    }
}

/* ---------------- 回收站 ---------------- */

@Composable
fun TrashScreen(onBack: () -> Unit) {
    val repo = LocalRepo.current
    val scope = rememberCoroutineScope()
    val bookId = rememberData(initial = 0L) { repo.defaultBookId() }
    val items = rememberData(bookId, initial = emptyList<RecordItem>()) { repo.deletedRecords(bookId) }
    var clearAll by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SimpleBar("回收站", onBack) {
            if (items.isNotEmpty()) {
                Box(
                    Modifier.height(40.dp).clip(RoundedCornerShape(20.dp))
                        .clickable { clearAll = true }.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) { Text("清空", fontSize = 13.sp, color = C.Ink) }
            }
        }
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "回收站是空的。\n删除的记录会先放在这里，随时能恢复。",
                    fontSize = 12.sp,
                    color = C.Ink3
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
                items(items, key = { it.id }) { r ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(14.dp)).background(Color.White)
                            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(
                            if (r.type == RecType.TRANSFER) "transfer" else r.categoryIcon,
                            size = 34
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (r.type == RecType.TRANSFER) "转账" else r.categoryName,
                                fontSize = 14.sp, color = C.Ink
                            )
                            Text(
                                "${money(r.amount)} · ${dayTitle(toLocal(r.occurredAt).toLocalDate())}",
                                fontSize = 11.sp, color = C.Ink3
                            )
                        }
                        Text(
                            "恢复",
                            fontSize = 12.sp,
                            color = C.BrandInk,
                            modifier = Modifier.clickable {
                                val id = r.id
                                scope.launch(Dispatchers.IO) { repo.restoreRecord(id) }
                            }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                        Icon(
                            Icons.Outlined.Delete, "彻底删除", Modifier.size(18.dp)
                                .clickable {
                                    val id = r.id
                                    scope.launch(Dispatchers.IO) { repo.purgeRecord(id) }
                                }, tint = C.Ink3
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                }
            }
        }
    }

    if (clearAll) {
        AlertDialog(
            onDismissRequest = { clearAll = false },
            title = { Text("清空回收站") },
            text = { Text("这 ${items.size} 条记录将被彻底删除，无法恢复。", fontSize = 13.sp, color = C.Ink2) },
            confirmButton = {
                TextButton(onClick = {
                    clearAll = false
                    scope.launch(Dispatchers.IO) {
                        val targetBookId = if (bookId > 0L) bookId else repo.defaultBookId()
                        repo.purgeAllDeleted(targetBookId)
                    }
                }) {
                    Text("清空", color = C.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { clearAll = false }) { Text("取消", color = C.Ink2) }
            }
        )
    }
}

/* ---------------- 记账模板 ---------------- */

@Composable
fun TemplatesScreen(onBack: () -> Unit) {
    val repo = LocalRepo.current
    val scope = rememberCoroutineScope()
    val bookId = rememberData(initial = 0L) { repo.defaultBookId() }
    val templates = rememberData(bookId, initial = emptyList<RecordTemplate>()) { repo.templates(bookId) }
    var cleanup by remember { mutableStateOf<List<RecordTemplate>?>(null) }
    var hint by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SimpleBar("记账模板", onBack) {
            if (templates.isNotEmpty()) {
                Box(
                    Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).clickable {
                        scope.launch {
                            val stale = withContext(Dispatchers.IO) {
                                val targetBookId = if (bookId > 0L) bookId else repo.defaultBookId()
                                repo.staleTemplates(targetBookId, 90)
                            }
                            if (stale.isEmpty()) hint = "没有 90 天未使用的模板" else cleanup = stale
                        }
                    }.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) { Text("清理", fontSize = 13.sp, color = C.Ink) }
            }
        }
        if (templates.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "还没有模板。\n在明细里展开一笔记录，选「存为模板」，以后记同样的账一键带出。",
                    fontSize = 12.sp,
                    color = C.Ink3
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
                items(templates, key = { it.id }) { t ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(14.dp)).background(Color.White).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(t.categoryIcon, size = 34)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.name, fontSize = 14.sp, color = C.Ink)
                            Text(
                                "${t.categoryName} · 用了 ${t.useCount} 次 · ${agoText(t.usedAt, t.createdAt)}",
                                fontSize = 11.sp,
                                color = C.Ink3
                            )
                        }
                        Text(money(t.amount), fontSize = 14.sp, color = C.Ink)
                        Spacer(Modifier.width(14.dp))
                        Icon(
                            Icons.Outlined.Delete, "删除", Modifier.size(18.dp)
                                .clickable {
                                    val id = t.id
                                    scope.launch(Dispatchers.IO) { repo.deleteTemplate(id) }
                                }, tint = C.Ink3
                        )
                    }
                }
            }
        }
    }

    cleanup?.let { list ->
        AlertDialog(
            onDismissRequest = { cleanup = null },
            title = { Text("清理 ${list.size} 个模板") },
            text = {
                Text(
                    "以下模板超过 90 天没用过：\n\n" +
                        list.take(8).joinToString("\n") { "· ${it.name}" } +
                        if (list.size > 8) "\n… 还有 ${list.size - 8} 个" else "",
                    fontSize = 12.sp,
                    color = C.Ink2
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val ids = list.map { it.id }
                    cleanup = null
                    scope.launch(Dispatchers.IO) { repo.deleteTemplates(ids) }
                }) {
                    Text("删除", color = C.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { cleanup = null }) { Text("取消", color = C.Ink2) }
            }
        )
    }

    hint?.let { msg ->
        AlertDialog(
            onDismissRequest = { hint = null },
            title = { Text("清理") },
            text = { Text(msg, fontSize = 13.sp, color = C.Ink2) },
            confirmButton = { TextButton(onClick = { hint = null }) { Text("好", color = C.Ink) } }
        )
    }
}

private fun agoText(usedAt: Long, createdAt: Long): String {
    val at = if (usedAt > 0) usedAt else createdAt
    if (at <= 0) return "从未使用"
    val date = java.time.Instant.ofEpochMilli(at)
        .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    val days = java.time.temporal.ChronoUnit.DAYS.between(date, java.time.LocalDate.now())
    return when {
        usedAt <= 0 -> "从未使用"
        days <= 0 -> "今天用过"
        days == 1L -> "昨天用过"
        else -> "${days} 天前用过"
    }
}

/* ---------------- 分类 ---------------- */

@Composable
fun CategoriesScreen(onBack: () -> Unit) {
    val repo = LocalRepo.current
    val scope = rememberCoroutineScope()
    var type by remember { mutableStateOf(RecType.EXPENSE) }
    val cats = rememberData(type, initial = emptyList<Category>()) { repo.categories(type) }
    val accounts = rememberData(initial = emptyList<Account>()) { repo.accounts() }
    val roots = remember(cats) { cats.filter { it.parentId == 0L } }
    val childrenOf = remember(cats) { cats.groupBy { it.parentId } }
    var editing by remember { mutableStateOf<Category?>(null) }
    var pendingDeleteCat by remember { mutableStateOf<Category?>(null) }
    var adding by remember { mutableStateOf(false) }
    var addParentId by remember { mutableStateOf(0L) }
    var managing by remember { mutableStateOf<Category?>(null) }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SimpleBar("分类管理", onBack) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { addParentId = 0L; adding = true },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.Add, "新增", Modifier.size(21.dp), tint = C.Ink) }
        }
        Column(Modifier.padding(16.dp, 12.dp)) {
            Segmented(listOf("支出", "收入"), if (type == RecType.EXPENSE) 0 else 1, {
                type = if (it == 0) RecType.EXPENSE else RecType.INCOME
            })
            Spacer(Modifier.height(8.dp))
            Text("点分类可编辑名称、图标与默认账户；有子类的进去管理子分类", fontSize = 10.sp, color = C.Ink3)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 8.dp, end = 8.dp, bottom = 24.dp)
        ) {
            items(roots, key = { it.id }) { cat ->
                val kids = childrenOf[cat.id].orEmpty()
                Column(
                    Modifier.padding(vertical = 10.dp).clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (kids.isEmpty()) editing = cat else managing = cat
                        }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CategoryBadge(cat.icon, size = 46)
                    Spacer(Modifier.height(6.dp))
                    Text(cat.name, fontSize = 12.sp, color = C.Ink2)
                    if (kids.isNotEmpty()) {
                        Text("${kids.size} 个子类", fontSize = 9.sp, color = C.Ink3)
                    }
                }
            }
        }
    }

    managing?.let { root ->
        val kids = childrenOf[root.id].orEmpty()
        AlertDialog(
            onDismissRequest = { managing = null },
            title = { Text("${root.name} 的子分类") },
            text = {
                Column {
                    Text(
                        "编辑「${root.name}」",
                        fontSize = 13.sp,
                        color = C.Ink3,
                        modifier = Modifier
                            .clickable { managing = null; editing = root }
                            .padding(vertical = 8.dp)
                    )
                    if (kids.isEmpty()) {
                        Text("还没有子分类", fontSize = 12.sp, color = C.Ink3)
                    }
                    kids.forEach { k ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { managing = null; editing = k }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryBadge(k.icon, size = 26)
                            Spacer(Modifier.width(10.dp))
                            Text(k.name, fontSize = 14.sp, color = C.Ink)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "+ 新增子分类",
                        fontSize = 13.sp,
                        color = C.BrandInk,
                        modifier = Modifier
                            .clickable { managing = null; addParentId = root.id; adding = true }
                            .padding(vertical = 8.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { managing = null }) { Text("关闭", color = C.Ink2) }
            }
        )
    }

    editing?.let { cat ->
        CategoryEditDialog(
            cat = cat,
            accounts = accounts,
            onDelete = { editing = null; pendingDeleteCat = cat },
            onAddChild = if (cat.parentId == 0L) {
                { editing = null; addParentId = cat.id; adding = true }
            } else null,
            parentAccountId = if (cat.parentId > 0L) {
                cats.firstOrNull { it.id == cat.parentId }?.defaultAccountId ?: 0L
            } else 0L,
            onCancel = { editing = null }
        ) { name, icon, accId ->
            val id = cat.id
            editing = null
            scope.launch(Dispatchers.IO) { repo.updateCategory(id, name, icon, accId) }
        }
    }
    pendingDeleteCat?.let { cat ->
        val used = rememberData(cat.id, initial = 0) { repo.categoryRecordCount(cat.id) }
        val kidCount = childrenOf[cat.id].orEmpty().size
        AlertDialog(
            onDismissRequest = { pendingDeleteCat = null },
            title = { Text("删除「${cat.name}」") },
            text = {
                Text(
                    buildString {
                        if (kidCount > 0) {
                            append("它下面的 $kidCount 个子分类会变成一级分类，记录保留。")
                            if (used > 0) append("\n")
                        }
                        if (used > 0) append("直接记在「${cat.name}」上的 $used 笔记录会变成「未分类」，不可撤销。")
                        if (used == 0 && kidCount == 0) append("该分类没有记录，可以直接删除。")
                    },
                    fontSize = 13.sp,
                    color = C.Ink2
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = cat.id
                    pendingDeleteCat = null
                    scope.launch(Dispatchers.IO) { repo.deleteCategory(id) }
                }) {
                    Text("删除", color = C.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCat = null }) { Text("取消", color = C.Ink2) }
            }
        )
    }
    if (adding) {
        // 新增子分类默认沿用父分类的图标，省得每个子类都重新挑
        val parentIcon = cats.firstOrNull { it.id == addParentId }?.icon.orEmpty()
        CategoryEditDialog(
            cat = null,
            accounts = accounts,
            titleOverride = if (addParentId > 0) "新增子分类" else null,
            defaultIcon = parentIcon.takeIf { it.isNotBlank() } ?: "other",
            parentAccountId = cats.firstOrNull { it.id == addParentId }?.defaultAccountId ?: 0L,
            onCancel = { adding = false; addParentId = 0L }
        ) { name, icon, accId ->
            val pid = addParentId
            adding = false
            addParentId = 0L
            scope.launch(Dispatchers.IO) { repo.addCategory(name, icon, type, pid, accId) }
        }
    }
}

/* ---------------- 账户 ---------------- */

private val ACCOUNT_TYPES = listOf(
    0 to "现金",
    1 to "储蓄卡",
    2 to "信用卡",
    3 to "支付宝",
    4 to "微信",
    5 to "其他"
)

@Composable
fun AccountsScreen(onBack: () -> Unit) {
    val repo = LocalRepo.current
    val scope = rememberCoroutineScope()
    val bookId = rememberData(initial = 0L) { repo.defaultBookId() }
    val accounts = rememberData(initial = emptyList<Account>()) { repo.accounts() }
    val balances = rememberData(accounts, initial = emptyMap<Long, Long>()) { repo.accountBalances() }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Account?>(null) }
    var reconciling by remember { mutableStateOf<Account?>(null) }
    var reconcileMsg by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SimpleBar("账户管理", onBack) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { adding = true },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.Add, "新增", Modifier.size(21.dp), tint = C.Ink) }
        }
        val asset = accounts.sumOf { (balances[it.id] ?: 0L).coerceAtLeast(0L) }
        val debt = accounts.sumOf { (-(balances[it.id] ?: 0L)).coerceAtLeast(0L) }
        Column(Modifier.fillMaxWidth().background(C.Brand).padding(18.dp)) {
            Text("账户净值", fontSize = 11.sp, color = Color(0xB3000000))
            Spacer(Modifier.height(3.dp))
            Text(money(asset - debt), fontSize = 26.sp, fontWeight = FontWeight.Medium, color = C.Ink)
            Spacer(Modifier.height(10.dp))
            Row {
                Text("资产 ${money(asset)}", fontSize = 11.sp, color = Color(0x99000000))
                Spacer(Modifier.width(14.dp))
                Text("负债 ${money(debt)}", fontSize = 11.sp, color = Color(0x99000000))
            }
        }
        LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
            items(accounts, key = { it.id }) { a ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp))
                        .background(Color.White).clickable { editing = a }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(C.IconCircle),
                        contentAlignment = Alignment.Center
                    ) { Icon(Ico.account(a.type), null, Modifier.size(17.dp), tint = C.Ink) }
                    Spacer(Modifier.width(12.dp))
                    Text(a.name, fontSize = 15.sp, color = C.Ink)
                    Spacer(Modifier.weight(1f))
                    Text(money(balances[a.id] ?: 0), fontSize = 15.sp, color = C.Ink)
                }
            }
        }
    }

    if (adding) {
        AccountEditDialog(null, onCancel = { adding = false }) { name, type, initial ->
            adding = false
            scope.launch(Dispatchers.IO) { repo.addAccount(name, type, initial) }
        }
    }
    editing?.let { a ->
        AccountEditDialog(
            account = a,
            onReconcile = {
                editing = null
                reconciling = a
            },
            onCancel = { editing = null }
        ) { name, type, initial ->
            val id = a.id
            editing = null
            scope.launch(Dispatchers.IO) { repo.updateAccount(id, name, initial, type) }
        }
    }
    reconciling?.let { a ->
        ReconcileDialog(
            account = a,
            bookBalance = balances[a.id] ?: 0L
        ) { actual ->
            val accountId = a.id
            reconciling = null
            if (actual != null) {
                scope.launch {
                    val diff = withContext(Dispatchers.IO) {
                        val targetBookId = if (bookId > 0L) bookId else repo.defaultBookId()
                        repo.reconcileAccount(targetBookId, accountId, actual)
                    }
                    reconcileMsg = when {
                        diff == 0L -> "账面与实际一致，无需调整"
                        diff > 0 -> "已补记一笔收入 ${money(diff)}，分类为「余额调整」"
                        else -> "已补记一笔支出 ${money(-diff)}，分类为「余额调整」"
                    }
                }
            }
        }
    }
    reconcileMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { reconcileMsg = null },
            title = { Text("对账完成") },
            text = { Text(msg, fontSize = 13.sp, color = C.Ink2) },
            confirmButton = {
                TextButton(onClick = { reconcileMsg = null }) { Text("好", color = C.Ink) }
            }
        )
    }
}

@Composable
private fun ReconcileDialog(
    account: Account,
    bookBalance: Long,
    onDone: (Long?) -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text("${account.name} 对账") },
        text = {
            Column {
                Text("账面余额 ${money(bookBalance)}", fontSize = 12.sp, color = C.Ink3)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { v ->
                        if (v.isEmpty() || v.matches(Regex("^-?\\d{0,9}(\\.\\d{0,2})?$"))) text = v
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    placeholder = { Text("实际余额（可为负）", fontSize = 13.sp) }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "系统会按差额自动记一笔「余额调整」，把账面补齐到实际值。",
                    fontSize = 11.sp,
                    color = C.Ink3
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmed = text.trim()
                if (trimmed.isEmpty() || trimmed == "-" || trimmed == "." || trimmed == "-.") {
                    onDone(null)
                } else {
                    onDone(parseAmountToCents(trimmed))
                }
            }) { Text("对账", color = C.Ink) }
        },
        dismissButton = {
            TextButton(onClick = { onDone(null) }) { Text("取消", color = C.Ink2) }
        }
    )
}

/* ---------------- 标签 ---------------- */

@Composable
fun LabelsScreen(onBack: () -> Unit) {
    val repo = LocalRepo.current
    val scope = rememberCoroutineScope()
    val labels = rememberData(initial = emptyList<LabelItem>()) { repo.labels() }
    var adding by remember { mutableStateOf(false) }
    var pendingDeleteLabel by remember { mutableStateOf<LabelItem?>(null) }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SimpleBar("标签管理", onBack) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { adding = true },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.Add, "新增", Modifier.size(21.dp), tint = C.Ink) }
        }
        if (labels.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(40.dp), contentAlignment = Alignment.Center) {
                Text("给记录打标签，方便按场景统计", fontSize = 12.sp, color = C.Ink3)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
                items(labels, key = { it.id }) { l ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp))
                            .background(Color.White).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("# ${l.name}", fontSize = 14.sp, color = C.Ink)
                        Spacer(Modifier.weight(1f))
                        Icon(
                            Icons.Outlined.Delete, "删除", Modifier.size(18.dp)
                                .clickable { pendingDeleteLabel = l }, tint = C.Ink3
                        )
                    }
                }
            }
        }
    }

    pendingDeleteLabel?.let { l ->
        AlertDialog(
            onDismissRequest = { pendingDeleteLabel = null },
            title = { Text("删除标签「${l.name}」") },
            text = { Text("相关记录和模板上的此标签也会一并移除。", fontSize = 13.sp, color = C.Ink2) },
            confirmButton = {
                TextButton(onClick = {
                    val id = l.id
                    pendingDeleteLabel = null
                    scope.launch(Dispatchers.IO) { repo.deleteLabel(id) }
                }) { Text("删除", color = C.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteLabel = null }) { Text("取消", color = C.Ink2) }
            }
        )
    }

    if (adding) {
        TextInputDialog(
            title = "新增标签",
            initial = "",
            placeholder = "标签名",
            onDismiss = { adding = false },
            onConfirm = { name ->
                adding = false
                if (name.isNotBlank()) scope.launch(Dispatchers.IO) { repo.addLabel(name) }
            }
        )
    }
}

/* ---------------- 通用弹窗 ---------------- */

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    placeholder: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text(placeholder, fontSize = 13.sp) }
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()) }) { Text("确定", color = C.Ink) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = C.Ink2) } }
    )
}

@Composable
private fun AccountEditDialog(
    account: Account?,
    onReconcile: (() -> Unit)? = null,
    onCancel: () -> Unit,
    onDone: (String, Int, Long) -> Unit
) {
    var name by remember { mutableStateOf(account?.name ?: "") }
    var type by remember { mutableStateOf(account?.type ?: 0) }
    var initial by remember { mutableStateOf(account?.let { centsToInput(it.initial) } ?: "") }
    AlertDialog(
        onDismissRequest = { onCancel() },
        title = { Text(if (account == null) "新增账户" else "编辑账户") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    placeholder = { Text("账户名称", fontSize = 13.sp) }
                )
                Spacer(Modifier.height(10.dp))
                Text("账户类型", fontSize = 11.sp, color = C.Ink3)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ACCOUNT_TYPES.chunked(3).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowItems.forEach { (code, label) ->
                                val on = type == code
                                Text(
                                    label,
                                    fontSize = 12.sp,
                                    color = if (on) C.Ink else C.Ink2,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (on) C.Brand else C.IconCircle)
                                        .clickable { type = code }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = initial,
                    onValueChange = { v ->
                        if (v.isEmpty() || v.matches(Regex("^-?\\d{0,9}(\\.\\d{0,2})?$"))) initial = v
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    placeholder = { Text("初始余额（可为负）", fontSize = 13.sp) }
                )
                if (onReconcile != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "按实际余额对账 →",
                        fontSize = 12.sp,
                        color = C.BrandInk,
                        modifier = Modifier.clickable { onReconcile() }.padding(vertical = 6.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) {
                    onDone(name.trim(), type, parseAmountToCents(initial))
                } else onCancel()
            }) { Text("保存", color = C.Ink) }
        },
        dismissButton = { TextButton(onClick = { onCancel() }) { Text("取消", color = C.Ink2) } }
    )
}

@Composable
private fun CategoryEditDialog(
    cat: Category?,
    accounts: List<Account>,
    onDelete: (() -> Unit)? = null,
    onAddChild: (() -> Unit)? = null,
    titleOverride: String? = null,
    defaultIcon: String = "other",
    /** 父分类绑定的账户；子分类未单独指定时跟随它 */
    parentAccountId: Long = 0L,
    onCancel: () -> Unit,
    onDone: (String, String, Long) -> Unit
) {
    var name by remember { mutableStateOf(cat?.name ?: "") }
    // 老数据里可能有空图标，不能当成"已选中某个 key"，否则保存会把图标写空
    var icon by remember { mutableStateOf(cat?.icon?.takeIf { it.isNotBlank() } ?: defaultIcon) }
    var accountId by remember { mutableStateOf(cat?.defaultAccountId ?: 0L) }
    var pickAccount by remember { mutableStateOf(false) }
    val isChild = cat != null && cat.parentId > 0L
    val accountName = accounts.firstOrNull { it.id == accountId }?.name
    val parentAccountName = accounts.firstOrNull { it.id == parentAccountId }?.name

    AlertDialog(
        onDismissRequest = { onCancel() },
        title = { Text(titleOverride ?: if (cat == null) "新增分类" else "编辑分类") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 8) name = it },
                    singleLine = true,
                    placeholder = { Text("分类名称", fontSize = 13.sp) }
                )
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.layout.Box(Modifier.height(220.dp)) {
                    LazyVerticalGrid(columns = GridCells.Fixed(7)) {
                        items(Ico.keys) { key ->
                            Box(
                                Modifier.padding(4.dp).size(40.dp).clip(CircleShape)
                                    .background(if (key == icon) C.Brand else Color.Transparent)
                                    .clickable { icon = key },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Ico.category(key), null, Modifier.size(20.dp), tint = C.Ink)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .clickable { pickAccount = true }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("默认账户", fontSize = 12.sp, color = C.Ink3)
                    Spacer(Modifier.weight(1f))
                    Text(
                        when {
                            accountName != null -> accountName
                            isChild -> "跟随父分类" + (parentAccountName?.let { "（$it）" } ?: "")
                            else -> "不指定"
                        },
                        fontSize = 12.sp,
                        color = if (accountName != null || (isChild && parentAccountName != null)) C.BrandInk else C.Ink3
                    )
                    Icon(
                        Icons.Outlined.ChevronRight, null, Modifier.size(16.dp),
                        tint = C.Ink3
                    )
                }
                if (onAddChild != null) {
                    Text(
                        "＋ 新增子分类",
                        fontSize = 12.sp,
                        color = C.BrandInk,
                        modifier = Modifier.clickable { onAddChild() }.padding(vertical = 6.dp)
                    )
                }
                if (onDelete != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "删除这个分类",
                        fontSize = 12.sp,
                        color = C.Danger,
                        modifier = Modifier.clickable { onDelete() }.padding(vertical = 6.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) onDone(name.trim(), icon, accountId) else onCancel()
            }) { Text("保存", color = C.Ink) }
        },
        dismissButton = { TextButton(onClick = { onCancel() }) { Text("取消", color = C.Ink2) } }
    )

    if (pickAccount) {
        AlertDialog(
            onDismissRequest = { pickAccount = false },
            title = { Text("默认账户") },
            text = {
                Column {
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { accountId = 0L; pickAccount = false }
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isChild) "跟随父分类（${parentAccountName ?: "不指定"}）" else "不指定",
                            fontSize = 14.sp,
                            color = if (accountId == 0L) C.BrandInk else C.Ink
                        )
                    }
                    accounts.forEach { a ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { accountId = a.id; pickAccount = false }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                a.name, fontSize = 14.sp,
                                color = if (accountId == a.id) C.BrandInk else C.Ink
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickAccount = false }) { Text("关闭", color = C.Ink2) }
            }
        )
    }
}
