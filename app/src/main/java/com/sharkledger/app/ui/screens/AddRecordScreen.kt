package com.sharkledger.app.ui.screens

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharkledger.app.data.Account
import com.sharkledger.app.data.Category
import com.sharkledger.app.data.LabelItem
import com.sharkledger.app.data.RecType
import com.sharkledger.app.data.RecordItem
import com.sharkledger.app.data.RecordTemplate
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.CategoryBadge
import com.sharkledger.app.ui.Ico
import com.sharkledger.app.ui.LocalRepo
import com.sharkledger.app.ui.centsToInput
import com.sharkledger.app.ui.fromLocal
import com.sharkledger.app.ui.joinIds
import com.sharkledger.app.ui.money
import com.sharkledger.app.ui.parseAmountToCents
import com.sharkledger.app.ui.parseIdList
import com.sharkledger.app.ui.rememberData
import com.sharkledger.app.ui.toLocal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun AddRecordScreen(recordId: Long = -1L, onDone: () -> Unit) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var existing by remember(recordId) { mutableStateOf<RecordItem?>(null) }
    var loaded by remember(recordId) { mutableStateOf(recordId <= 0L) }

    var type by remember { mutableStateOf(RecType.EXPENSE) }
    var selected by remember { mutableStateOf<Category?>(null) }
    var stage by remember { mutableStateOf(Stage.PICK) }
    var buffer by remember { mutableStateOf("0") }
    var acc by remember { mutableStateOf<Long?>(null) }
    // 用户手动改过账户之后，就不再让「分类 → 默认账户」把它覆盖回去
    var accTouched by remember { mutableStateOf(false) }
    var toAcc by remember { mutableStateOf<Long?>(null) }
    var alertMsg by remember { mutableStateOf<String?>(null) }
    var accOp by remember { mutableStateOf<String?>(null) }
    var accumulator by remember { mutableStateOf<Long?>(null) }
    var note by remember { mutableStateOf("") }
    var noteEdit by remember { mutableStateOf(false) }
    var labelPicker by remember { mutableStateOf(false) }
    var selectedLabels by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showDate by remember { mutableStateOf(false) }
    var templateMsg by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var time by remember { mutableStateOf(LocalTime.now()) }

    LaunchedEffect(recordId) {
        if (recordId > 0L) {
            val rec = withContext(Dispatchers.IO) { repo.recordById(recordId) }
            if (rec != null) {
                existing = rec
                type = rec.type
                buffer = centsToInput(rec.amount).ifEmpty { "0" }
                acc = rec.accountId.takeIf { it > 0L }
                accTouched = true
                toAcc = rec.toAccountId.takeIf { it > 0L }
                note = rec.note
                selectedLabels = parseIdList(rec.labels).toSet()
                val dt = toLocal(rec.occurredAt)
                date = dt.toLocalDate()
                time = dt.toLocalTime()
                stage = Stage.INPUT
            }
            loaded = true
        }
    }

    val bookId = rememberData(initial = 0L) { repo.defaultBookId() }
    val cats = rememberData(type, initial = emptyList<Category>()) { repo.categories(type) }
    val roots = remember(cats) { cats.filter { it.parentId == 0L } }
    val childrenOf = remember(cats) { cats.groupBy { it.parentId } }
    var subPick by remember { mutableStateOf<Category?>(null) }
    val templates = rememberData(bookId, type, existing?.id, initial = emptyList<RecordTemplate>()) {
        if (existing != null || recordId > 0L) emptyList() else repo.templates(bookId, type)
    }
    val allLabels = rememberData(initial = emptyList<LabelItem>()) { repo.labels() }
    val accounts = rememberData(initial = emptyList<Account>()) { repo.accounts() }
    val account = accounts.firstOrNull { it.id == acc } ?: accounts.firstOrNull()

    /** 子分类没单独指定账户时，跟随父分类的绑定。 */
    fun boundAccountId(c: Category): Long {
        if (c.defaultAccountId > 0L) return c.defaultAccountId
        if (c.parentId > 0L) return cats.firstOrNull { it.id == c.parentId }?.defaultAccountId ?: 0L
        return 0L
    }

    /** 选分类统一走这里：顺带把绑定的默认账户带上，用户手动改过账户就不再覆盖。 */
    fun pickCategory(c: Category) {
        selected = c
        stage = Stage.INPUT
        if (!accTouched) {
            val bound = boundAccountId(c)
            acc = bound.takeIf { it > 0L }
        }
    }

    LaunchedEffect(cats, existing) {
        val rec = existing
        if (selected == null && rec != null && rec.type == type) {
            selected = cats.firstOrNull { it.id == rec.categoryId }
        }
    }

    LaunchedEffect(showDate) {
        if (showDate) {
            DatePickerDialog(
                context,
                { _, y, m, d ->
                    date = LocalDate.of(y, m + 1, d)
                    showDate = false
                },
                date.year, date.monthValue - 1, date.dayOfMonth
            ).apply {
                setOnDismissListener { showDate = false }
                show()
            }
        }
    }

    if (!loaded) {
        Box(Modifier.fillMaxSize().background(Color.White))
        return
    }

    fun result(): Long {
        val cur = parseAmountToCents(buffer)
        val base = accumulator
        val o = accOp
        return if (base != null && o != null) {
            if (o == "+") base + cur else (base - cur).coerceAtLeast(0L)
        } else cur
    }

    fun press(key: String) {
        when (key) {
            "DEL" -> buffer = if (buffer.length <= 1) "0" else buffer.dropLast(1)
            "." -> if (!buffer.contains(".")) buffer = if (buffer == "0") "0." else "$buffer."
            "+", "-" -> {
                accumulator = result()
                accOp = key
                buffer = "0"
            }
            "DATE" -> showDate = true
            else -> {
                if (buffer == "0") buffer = key
                else if (buffer.length < 9) {
                    val dot = buffer.indexOf(".")
                    if (dot < 0 || buffer.length - dot <= 2) buffer += key
                }
            }
        }
    }

    fun commit() {
        if (saving) return
        val cents = result()
        if (cents <= 0L) {
            alertMsg = "请输入大于 0 的金额"
            return
        }
        val at = fromLocal(LocalDateTime.of(date, time))
        val isTransfer = type == RecType.TRANSFER
        val rec = existing
        val fromId = acc ?: account?.id ?: rec?.accountId ?: 0L
        val toId = toAcc ?: 0L
        if (isTransfer && (fromId <= 0L || toId <= 0L || fromId == toId)) {
            alertMsg = "请选择不同的转出与转入账户"
            return
        }
        saving = true
        scope.launch {
            withContext(Dispatchers.IO) {
                val targetBookId = if (bookId > 0L) bookId else repo.defaultBookId()
                if (rec != null) {
                    repo.updateRecord(
                        id = rec.id,
                        type = type,
                        amount = cents,
                        categoryId = if (isTransfer) 0L else (selected?.id ?: rec.categoryId),
                        accountId = fromId.takeIf { it > 0L } ?: rec.accountId,
                        note = note,
                        labels = joinIds(selectedLabels),
                        occurredAt = at,
                        excluded = rec.excluded,
                        toAccountId = if (isTransfer) toId else 0L
                    )
                } else {
                    repo.addRecord(
                        bookId = targetBookId,
                        type = type,
                        amount = cents,
                        categoryId = if (isTransfer) 0L else (selected?.id ?: 0L),
                        accountId = fromId,
                        toAccountId = if (isTransfer) toId else 0L,
                        note = note,
                        labels = joinIds(selectedLabels),
                        occurredAt = at
                    )
                }
            }
            saving = false
            onDone()
        }
    }

    BackHandler {
        when {
            stage == Stage.INPUT && existing == null -> stage = Stage.PICK
            stage == Stage.INPUT -> onDone()
            else -> onDone()
        }
    }

    Box(Modifier.fillMaxSize().background(Color.White)) {

        Column(Modifier.fillMaxSize().statusBarsPadding()) {

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.width(12.dp))
                TypeTab("支出", type == RecType.EXPENSE) {
                    if (type != RecType.EXPENSE) { selected = null; stage = Stage.PICK }
                    type = RecType.EXPENSE
                }
                Spacer(Modifier.width(26.dp))
                TypeTab("收入", type == RecType.INCOME) {
                    if (type != RecType.INCOME) { selected = null; stage = Stage.PICK }
                    type = RecType.INCOME
                }
                Spacer(Modifier.width(26.dp))
                TypeTab("转账", type == RecType.TRANSFER) {
                    type = RecType.TRANSFER
                    stage = Stage.INPUT
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "取消",
                    fontSize = 14.sp,
                    color = C.Ink2,
                    modifier = Modifier.clickable { onDone() }.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }

            if (templates.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    templates.forEach { t ->
                        Row(
                            Modifier.clip(RoundedCornerShape(16.dp)).background(C.BrandSoft)
                                .clickable {
                                    val cat = cats.firstOrNull { it.id == t.categoryId }
                                    if (cat == null) {
                                        templateMsg = "「${t.name}」的分类已不存在，请重新选一个分类"
                                    } else {
                                        selected = cat
                                        buffer = centsToInput(t.amount).ifEmpty { "0" }
                                        acc = t.accountId.takeIf { it > 0L }
                                        accTouched = t.accountId > 0L
                                        note = t.note
                                        selectedLabels = parseIdList(t.labels).toSet()
                                        scope.launch(Dispatchers.IO) { repo.touchTemplate(t.id) }
                                        stage = Stage.INPUT
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(t.name, fontSize = 12.sp, color = C.BrandInk)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                money(t.amount, symbol = false),
                                fontSize = 11.sp, color = C.Ink3
                            )
                        }
                    }
                }
            }

            if (type == RecType.TRANSFER) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 40.dp)
                ) {
                    items(accounts, key = { it.id }) { a ->
                        Column(
                            Modifier.padding(vertical = 9.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    acc = a.id
                                    accTouched = true
                                    stage = Stage.INPUT
                                }.padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier.size(50.dp).clip(RoundedCornerShape(16.dp))
                                    .background(if (acc == a.id) C.Brand else C.IconCircle),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Ico.account(a.type), null, Modifier.size(22.dp), tint = C.Ink)
                            }
                            Spacer(Modifier.height(7.dp))
                            Text(a.name, fontSize = 12.sp, color = if (acc == a.id) C.Ink else C.Ink2)
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 40.dp)
                ) {
                    items(roots, key = { it.id }) { cat ->
                        val kids = childrenOf[cat.id].orEmpty()
                        val hit = selected?.let { it.id == cat.id || it.parentId == cat.id } == true
                        Column(
                            Modifier.padding(vertical = 9.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (kids.isEmpty()) {
                                        pickCategory(cat)
                                    } else {
                                        subPick = cat
                                    }
                                }.padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CategoryBadge(cat.icon, size = 50, selected = hit)
                            Spacer(Modifier.height(7.dp))
                            Text(
                                cat.name,
                                fontSize = 12.sp,
                                color = if (hit) C.Ink else C.Ink2,
                                fontWeight = if (hit) FontWeight.Medium else FontWeight.Normal
                            )
                            if (kids.isNotEmpty()) {
                                Text("${kids.size} 个子类", fontSize = 9.sp, color = C.Ink3)
                            }
                        }
                    }
                }
            }
        }

        if (stage == Stage.INPUT) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.34f))
                    .clickable { stage = Stage.PICK }
            )
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(Color.White)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (type == RecType.TRANSFER) {
                            CategoryBadge("transfer", size = 30, selected = true)
                            Spacer(Modifier.width(8.dp))
                            Text("转账", fontSize = 15.sp, color = C.Ink)
                        } else {
                            val badgeIcon = selected?.icon
                                ?: existing?.takeIf { it.type == type }?.categoryIcon
                                ?: "other"
                            CategoryBadge(badgeIcon, size = 30, selected = true)
                            Spacer(Modifier.width(8.dp))
                            val labelText = if (selected != null) {
                                val parentName = selected?.takeIf { it.parentId > 0L }
                                    ?.let { s -> cats.firstOrNull { it.id == s.parentId }?.name }
                                listOfNotNull(parentName, selected?.name).joinToString(" · ")
                            } else {
                                existing?.takeIf { it.type == type }?.categoryName?.ifBlank { "未分类" } ?: "未分类"
                            }
                            Text(labelText, fontSize = 15.sp, color = C.Ink)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (accumulator != null && accOp != null) {
                        Text(
                            "${money(accumulator!!, symbol = false)} $accOp",
                            fontSize = 13.sp,
                            color = C.Ink3,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                    Text(
                        money(parseAmountToCents(buffer), symbol = false),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Medium,
                        color = C.Ink
                    )
                }

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (type == RecType.TRANSFER) {
                        AccountChip(account, accounts) { picked -> acc = picked.id; accTouched = true }
                        Text("→", fontSize = 13.sp, color = C.Ink2, modifier = Modifier.padding(horizontal = 6.dp))
                        AccountChip(
                            accounts.firstOrNull { it.id == toAcc },
                            accounts.filter { it.id != account?.id }
                        ) { picked -> toAcc = picked.id }
                    } else {
                        AccountChip(account, accounts) { picked -> acc = picked.id; accTouched = true }
                        Spacer(Modifier.width(8.dp))
                        LabelChip(
                            count = selectedLabels.size,
                            onClick = { labelPicker = true }
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f).clickable { noteEdit = true }) {
                        if (note.isBlank()) {
                            Text("备注：点击填写", fontSize = 13.sp, color = C.Ink3)
                        } else {
                            Text(note, fontSize = 13.sp, color = C.Ink, maxLines = 1)
                        }
                    }
                }

                Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))

                Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                    Row(Modifier.fillMaxWidth()) {
                        NumKey("7", Modifier.weight(1f)) { press("7") }
                        NumKey("8", Modifier.weight(1f)) { press("8") }
                        NumKey("9", Modifier.weight(1f)) { press("9") }
                        DateKey(date = date, time = time) { showDate = true }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        NumKey("4", Modifier.weight(1f)) { press("4") }
                        NumKey("5", Modifier.weight(1f)) { press("5") }
                        NumKey("6", Modifier.weight(1f)) { press("6") }
                        OpKey("+", Modifier.weight(1f)) { press("+") }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        NumKey("1", Modifier.weight(1f)) { press("1") }
                        NumKey("2", Modifier.weight(1f)) { press("2") }
                        NumKey("3", Modifier.weight(1f)) { press("3") }
                        OpKey("−", Modifier.weight(1f)) { press("-") }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        NumKey(".", Modifier.weight(1f)) { press(".") }
                        NumKey("0", Modifier.weight(1f)) { press("0") }
                        Box(
                            Modifier.weight(1f).height(56.dp).clickable { press("DEL") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Backspace, "删除", Modifier.size(20.dp), tint = C.Ink)
                        }
                        Box(
                            Modifier.weight(1f).height(56.dp).background(C.Brand)
                                .clickable(enabled = !saving) { commit() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("完成", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                        }
                    }
                }
            }
        }
    }

    if (noteEdit) {
        var temp by remember(note) { mutableStateOf(note) }
        AlertDialog(
            onDismissRequest = { noteEdit = false },
            title = { Text("备注") },
            text = {
                OutlinedTextField(
                    value = temp,
                    onValueChange = { if (it.length <= 60) temp = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    textStyle = TextStyle(fontSize = 14.sp)
                )
            },
            confirmButton = {
                TextButton(onClick = { note = temp.trim(); noteEdit = false }) { Text("确定", color = C.Ink) }
            },
            dismissButton = { TextButton(onClick = { noteEdit = false }) { Text("取消", color = C.Ink2) } }
        )
    }

    subPick?.let { root ->
        val kids = childrenOf[root.id].orEmpty()
        AlertDialog(
            onDismissRequest = { subPick = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryBadge(root.icon, size = 26)
                    Spacer(Modifier.width(8.dp))
                    Text(root.name)
                }
            },
            text = {
                Column {
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { subPick = null; pickCategory(root) }
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("不分子类，直接记在「${root.name}」", fontSize = 13.sp, color = C.Ink3)
                    }
                    kids.forEach { k ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { subPick = null; pickCategory(k) }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryBadge(k.icon, size = 26)
                            Spacer(Modifier.width(10.dp))
                            Text(k.name, fontSize = 14.sp, color = C.Ink)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { subPick = null }) { Text("取消", color = C.Ink2) }
            }
        )
    }

    alertMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { alertMsg = null },
            title = { Text("无法保存") },
            text = { Text(msg, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { alertMsg = null }) { Text("好", color = C.Ink) }
            }
        )
    }

    templateMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { templateMsg = null },
            title = { Text("模板不可用") },
            text = { Text(msg, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { templateMsg = null }) { Text("好", color = C.Ink) }
            }
        )
    }

    if (labelPicker) {
        LabelPickerDialog(
            labels = allLabels,
            selected = selectedLabels,
            onDismiss = { labelPicker = false },
            onConfirm = { picked -> selectedLabels = picked; labelPicker = false },
            onCreate = { name -> scope.launch(Dispatchers.IO) { repo.addLabel(name) } }
        )
    }
}

private enum class Stage { PICK, INPUT }

@Composable
private fun TypeTab(text: String, active: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable { onClick() }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text,
            fontSize = 16.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            color = if (active) C.Ink else C.Ink3
        )
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier.width(if (active) 22.dp else 16.dp).height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (active) C.Ink else Color.Transparent)
        )
    }
}

@Composable
private fun AccountChip(account: Account?, accounts: List<Account>, onPick: (Account) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.clip(RoundedCornerShape(20.dp)).background(C.IconCircle).clickable { open = true }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(account?.name ?: "账户", fontSize = 12.sp, color = C.Ink2)
        Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(14.dp), tint = C.Ink2)
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("选择账户") },
            text = {
                Column {
                    accounts.forEach { a ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(a); open = false }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(a.name, fontSize = 14.sp, color = if (a.id == account?.id) C.Ink else C.Ink2)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("关闭", color = C.Ink2) } }
        )
    }
}

@Composable
private fun NumKey(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(56.dp).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 22.sp, color = C.Ink)
    }
}

@Composable
private fun OpKey(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(56.dp).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 20.sp, color = C.Ink2)
    }
}

@Composable
private fun DateKey(date: LocalDate, time: LocalTime, onClick: () -> Unit) {
    Row(
        Modifier.width(96.dp).height(56.dp).clickable { onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(15.dp), tint = C.Ink2)
        Spacer(Modifier.width(4.dp))
        Text(dateLabel(date), fontSize = 12.sp, color = C.Ink)
    }
}

private fun dateLabel(d: LocalDate): String {
    val today = LocalDate.now()
    return when (d) {
        today -> "今天"
        today.minusDays(1) -> "昨天"
        else -> "${d.monthValue}/${d.dayOfMonth}"
    }
}

@Composable
private fun LabelChip(count: Int, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(20.dp)).background(C.IconCircle).clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (count > 0) "标签 $count" else "标签",
            fontSize = 12.sp,
            color = if (count > 0) C.Ink else C.Ink2
        )
        Icon(
            Icons.Outlined.ArrowDropDown, null, Modifier.size(14.dp),
            tint = if (count > 0) C.Ink else C.Ink2
        )
    }
}

@Composable
private fun LabelPickerDialog(
    labels: List<LabelItem>,
    selected: Set<Long>,
    onDismiss: () -> Unit,
    onConfirm: (Set<Long>) -> Unit,
    onCreate: (String) -> Unit
) {
    var checked by remember(selected) { mutableStateOf(selected) }
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择标签") },
        text = {
            Column {
                if (labels.isEmpty()) {
                    Text("还没有标签，在下面输入框新建一个", fontSize = 12.sp, color = C.Ink3)
                    Spacer(Modifier.height(8.dp))
                }
                Column(
                    Modifier.heightIn(max = 210.dp).verticalScroll(rememberScrollState())
                ) {
                    labels.forEach { l ->
                        val on = checked.contains(l.id)
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                checked = if (on) checked - l.id else checked + l.id
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(20.dp).clip(RoundedCornerShape(6.dp))
                                    .background(if (on) C.Brand else C.IconCircle),
                                contentAlignment = Alignment.Center
                            ) {
                                if (on) {
                                    Icon(Icons.Outlined.Check, null, Modifier.size(13.dp), tint = C.Ink)
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text("# ${l.name}", fontSize = 14.sp, color = C.Ink)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { if (it.length <= 12) newName = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        textStyle = TextStyle(fontSize = 13.sp),
                        placeholder = { Text("新建标签名", fontSize = 12.sp) }
                    )
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = {
                        val n = newName.trim()
                        if (n.isNotEmpty()) {
                            onCreate(n)
                            newName = ""
                        }
                    }) { Text("添加", color = C.Ink, fontSize = 13.sp) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(checked) }) { Text("完成", color = C.Ink) }
        },
        dismissButton = {
            TextButton(onClick = { onConfirm(emptySet()) }) { Text("清空", color = C.Ink2) }
        }
    )
}
