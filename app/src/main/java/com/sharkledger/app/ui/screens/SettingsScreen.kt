package com.sharkledger.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharkledger.app.data.AutoBackup
import com.sharkledger.app.data.Backup
import com.sharkledger.app.data.Downloads
import com.sharkledger.app.data.Security
import com.sharkledger.app.data.Xlsx
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.HLine
import com.sharkledger.app.ui.LocalRepo
import com.sharkledger.app.ui.SubPageBar
import com.sharkledger.app.ui.appVersion
import com.sharkledger.app.ui.monthRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenSecurity: () -> Unit) {
    val repo = LocalRepo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var autoEnabled by remember { mutableStateOf(AutoBackup.isEnabled(context)) }
    var lastText by remember { mutableStateOf(AutoBackup.lastAtText(context)) }
    var backupList by remember { mutableStateOf<List<AutoBackup.BackupFile>>(emptyList()) }
    var showList by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<AutoBackup.BackupFile?>(null) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }

    fun exportExcel() {
        scope.launch {
            message = withContext(Dispatchers.IO) {
                runCatching {
                    val (f, t) = monthRange(YearMonth.now())
                    val records = repo.recordsBetween(repo.defaultBookId(), f, t)
                    val labelMap = repo.labelMap()
                    val name = "账单-${YearMonth.now()}.xlsx"
                    val bytes = Xlsx.build(Backup.toXlsxRows(records, labelMap), "本月账单")
                    val saved = Downloads.save(
                        context, name,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", bytes
                    )
                    if (saved != null) "已导出 ${records.size} 条记录到「下载」" else "导出失败"
                }.getOrElse { "导出失败：${it.message}" }
            }
        }
    }

    fun doBackup() {
        scope.launch {
            message = withContext(Dispatchers.IO) {
                runCatching {
                    val json = Backup.export(repo)
                    val name = "sharkledger-backup-${java.time.LocalDate.now()}.json"
                    val saved = Downloads.save(context, name, "application/json", json.toByteArray())
                    if (saved != null) "备份已保存到「下载」" else "备份失败"
                }.getOrElse { "备份失败：${it.message}" }
            }
        }
    }

    val restoreFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingImportUri = uri
        }
    }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SubPageBar("设置", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {

            GroupTitle("安全")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)) {
                SettingRow("安全锁（PIN / 手势 / 指纹）") { onOpenSecurity() }
            }

            Spacer(Modifier.height(16.dp))
            GroupTitle("数据")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("自动备份", fontSize = 14.sp, color = C.Ink)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "上次 $lastText · 保留最近 ${AutoBackup.KEEP} 份",
                            fontSize = 11.sp,
                            color = C.Ink3
                        )
                    }
                    Switch(
                        checked = autoEnabled,
                        onCheckedChange = {
                            AutoBackup.setEnabled(context, it)
                            autoEnabled = it
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = C.Brand)
                    )
                }
                HLine()
                SettingRow("立即备份一次") {
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { AutoBackup.maybeRun(context, repo, force = true) }
                        lastText = AutoBackup.lastAtText(context)
                        message = if (ok) "已备份到「下载」" else "备份失败"
                    }
                }
                HLine()
                SettingRow("导出本月账单（Excel）") { exportExcel() }
                HLine()
                SettingRow("备份全部数据（JSON）") { doBackup() }
                HLine()
                SettingRow("从自动备份恢复") {
                    scope.launch {
                        val list = withContext(Dispatchers.IO) { AutoBackup.recent(context) }
                        backupList = list
                        if (list.isEmpty()) message = "还没有自动备份，退出应用后会自动生成"
                        else showList = true
                    }
                }
                HLine()
                SettingRow("从备份恢复") {
                    Security.suppressNextLock()
                    restoreFile.launch(arrayOf("application/json", "*/*"))
                }
            }

            Spacer(Modifier.height(16.dp))
            GroupTitle("关于")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("鲨鱼账本", fontSize = 14.sp, color = C.Ink)
                        Spacer(Modifier.height(2.dp))
                        Text("本地优先，数据不离开这台设备", fontSize = 11.sp, color = C.Ink3)
                    }
                    Text("v${appVersion(context)}", fontSize = 12.sp, color = C.Ink3)
                }
            }

            Spacer(Modifier.height(30.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("所有金额以「分」为单位存储", fontSize = 11.sp, color = C.Ink3)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showList) {
        AlertDialog(
            onDismissRequest = { showList = false },
            title = { Text("选择要恢复的备份") },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    backupList.forEach { f ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { showList = false; pendingRestore = f }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(f.timeText, fontSize = 13.sp, color = C.Ink, modifier = Modifier.weight(1f))
                            Text("恢复", fontSize = 12.sp, color = C.BrandInk)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showList = false }) { Text("取消", color = C.Ink2) }
            }
        )
    }

    pendingRestore?.let { f ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("恢复 ${f.timeText} 的备份") },
            text = {
                Text(
                    "当前数据会被这份备份完全覆盖，恢复后无法撤销。",
                    fontSize = 13.sp, color = C.Ink2
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val file = f
                    pendingRestore = null
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { AutoBackup.restore(context, repo, file) }
                        lastText = AutoBackup.lastAtText(context)
                        message = if (ok) "已恢复到 ${file.timeText} 的备份" else "恢复失败，文件可能已损坏"
                    }
                }) { Text("恢复", color = C.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text("取消", color = C.Ink2) }
            }
        )
    }

    pendingImportUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text("确认从所选文件恢复") },
            text = {
                Text(
                    "当前数据会被所选备份完全覆盖，恢复后无法撤销。",
                    fontSize = 13.sp, color = C.Ink2
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingImportUri = null
                    scope.launch {
                        message = withContext(Dispatchers.IO) {
                            runCatching {
                                val text = context.contentResolver.openInputStream(uri)
                                    ?.bufferedReader()?.use { it.readText() } ?: ""
                                if (Backup.import(repo, text)) "恢复成功" else "文件格式不正确或缺少账本数据"
                            }.getOrElse { "恢复失败：${it.message}" }
                        }
                    }
                }) { Text("恢复", color = C.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportUri = null }) { Text("取消", color = C.Ink2) }
            }
        )
    }

    message?.let {
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("提示") },
            text = { Text(it, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { message = null }) { Text("好", color = C.Ink) }
            }
        )
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(
        text,
        fontSize = 11.sp,
        color = C.Ink3,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingRow(label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp, color = C.Ink)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = C.Ink3)
    }
}
