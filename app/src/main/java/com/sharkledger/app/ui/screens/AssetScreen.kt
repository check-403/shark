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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharkledger.app.data.Asset
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.Ico
import com.sharkledger.app.ui.LocalRepo
import com.sharkledger.app.ui.SubPageBar
import com.sharkledger.app.ui.centsToInput
import com.sharkledger.app.ui.money
import com.sharkledger.app.ui.parseAmountToCents
import com.sharkledger.app.ui.rememberData

private val ASSET_ICONS = listOf(
    "house" to "房产",
    "car" to "车",
    "digital" to "数码",
    "gift" to "收藏",
    "invest" to "投资",
    "other" to "其他"
)

/**
 * 资产页：账户净值 + 非账户资产（房、车、数码、收藏…）合起来才是净资产。
 * 非账户资产只记估值，不参与记账流水，也不用记账。
 */
@Composable
fun AssetScreen(onBack: () -> Unit, onOpenAccounts: () -> Unit) {
    val repo = LocalRepo.current
    val scope = rememberCoroutineScope()
    val accounts = rememberData(initial = emptyList<com.sharkledger.app.data.Account>()) { repo.accounts() }
    val balances = rememberData(accounts, initial = emptyMap<Long, Long>()) { repo.accountBalances() }
    val assets = rememberData(initial = emptyList<Asset>()) { repo.assets() }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Asset?>(null) }

    val accountAsset = accounts.sumOf { (balances[it.id] ?: 0L).coerceAtLeast(0L) }
    val debt = accounts.sumOf { (-(balances[it.id] ?: 0L)).coerceAtLeast(0L) }
    val accountNet = accountAsset - debt
    val extraAsset = assets.sumOf { it.value }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SubPageBar("资产", onBack) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { adding = true },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.Add, "新增资产", Modifier.size(21.dp), tint = C.Ink) }
        }

        Column(Modifier.fillMaxWidth().background(C.Brand).padding(18.dp)) {
            Text("净资产", fontSize = 11.sp, color = Color(0xB3000000))
            Spacer(Modifier.height(3.dp))
            Text(
                money(accountNet + extraAsset),
                fontSize = 26.sp,
                fontWeight = FontWeight.Medium,
                color = C.Ink
            )
            Spacer(Modifier.height(10.dp))
            Row {
                Text("账户净值 ${money(accountNet)}", fontSize = 11.sp, color = Color(0x99000000))
                Spacer(Modifier.width(14.dp))
                Text("其他资产 ${money(extraAsset)}", fontSize = 11.sp, color = Color(0x99000000))
            }
        }

        LazyColumn(Modifier.fillMaxSize().padding(12.dp)) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("账户", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.clip(RoundedCornerShape(12.dp)).clickable { onOpenAccounts() }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("管理", fontSize = 11.sp, color = C.Ink3)
                        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(15.dp), tint = C.Ink3)
                    }
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White)
                ) {
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenAccounts() }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("账户净值", fontSize = 13.sp, color = C.Ink2)
                        Spacer(Modifier.weight(1f))
                        Text(
                            money(accountNet),
                            fontSize = 15.sp,
                            color = if (accountNet >= 0) C.Ink else C.Danger
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("其他资产", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = C.Ink)
                    Spacer(Modifier.width(6.dp))
                    Text("房、车、数码等，只记估值", fontSize = 10.sp, color = C.Ink3)
                }
            }

            if (assets.isEmpty()) {
                item {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White)
                            .padding(vertical = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "还没有其他资产。\n右上角「＋」记下房、车、数码等的估值。",
                            fontSize = 12.sp,
                            color = C.Ink3
                        )
                    }
                }
            } else {
                items(assets, key = { it.id }) { a ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(14.dp)).background(Color.White)
                            .clickable { editing = a }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(C.IconCircle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Ico.category(a.icon), null, Modifier.size(17.dp), tint = C.Ink)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.name, fontSize = 15.sp, color = C.Ink)
                            if (a.note.isNotBlank()) {
                                Text(a.note, fontSize = 11.sp, color = C.Ink3, maxLines = 1)
                            }
                        }
                        Text(money(a.value), fontSize = 15.sp, color = C.Ink)
                    }
                }
            }
        }
    }

    if (adding) {
        AssetEditDialog(asset = null, onCancel = { adding = false }) { name, icon, value, note ->
            adding = false
            scope.launch(Dispatchers.IO) { repo.addAsset(name, icon, value, note) }
        }
    }
    editing?.let { a ->
        AssetEditDialog(
            asset = a,
            onDelete = {
                val id = a.id
                editing = null
                scope.launch(Dispatchers.IO) { repo.deleteAsset(id) }
            },
            onCancel = { editing = null }
        ) { name, icon, value, note ->
            val id = a.id
            editing = null
            scope.launch(Dispatchers.IO) { repo.updateAsset(id, name, icon, value, note) }
        }
    }
}

@Composable
private fun AssetEditDialog(
    asset: Asset?,
    onDelete: (() -> Unit)? = null,
    onCancel: () -> Unit,
    onDone: (String, String, Long, String) -> Unit
) {
    var name by remember { mutableStateOf(asset?.name ?: "") }
    var icon by remember { mutableStateOf(asset?.icon?.takeIf { it.isNotBlank() } ?: "other") }
    var amountText by remember { mutableStateOf(asset?.let { centsToInput(it.value) } ?: "") }
    var note by remember { mutableStateOf(asset?.note ?: "") }

    AlertDialog(
        onDismissRequest = { onCancel() },
        title = { Text(if (asset == null) "新增资产" else "编辑资产") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 12) name = it },
                    singleLine = true,
                    placeholder = { Text("名称，如「房子」", fontSize = 13.sp) }
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ASSET_ICONS.forEach { (key, label) ->
                        val on = key == icon
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp))
                                .background(if (on) C.Brand else Color.Transparent)
                                .clickable { icon = key }
                                .padding(horizontal = 5.dp, vertical = 4.dp)
                        ) {
                            Box(
                                Modifier.size(30.dp).clip(CircleShape).background(C.IconCircle),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Ico.category(key), null, Modifier.size(15.dp), tint = C.Ink)
                            }
                            Text(label, fontSize = 9.sp, color = C.Ink2)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { v ->
                        if (v.isEmpty() || v.matches(Regex("^\\d{0,9}(\\.\\d{0,2})?$"))) amountText = v
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    placeholder = { Text("当前估值（元）", fontSize = 13.sp) }
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 20) note = it },
                    singleLine = true,
                    placeholder = { Text("备注，可留空", fontSize = 13.sp) }
                )
                if (onDelete != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Delete, null,
                            Modifier.size(16.dp), tint = C.Danger
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "删除这个资产",
                            fontSize = 12.sp,
                            color = C.Danger,
                            modifier = Modifier.clickable { onDelete() }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) onDone(name.trim(), icon, parseAmountToCents(amountText), note.trim())
                else onCancel()
            }) { Text("保存", color = C.Ink) }
        },
        dismissButton = { TextButton(onClick = { onCancel() }) { Text("取消", color = C.Ink2) } }
    )
}
