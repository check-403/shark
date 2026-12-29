package com.sharkledger.app.ui.screens

import androidx.biometric.BiometricManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharkledger.app.data.Security
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.HLine
import com.sharkledger.app.ui.SubPageBar

private enum class PendingSecurityAction {
    DISABLE_LOCK,
    EDIT_PATTERN,
    EDIT_PIN
}

@Composable
fun SecurityScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(Security.isEnabled(context)) }
    var biometric by remember { mutableStateOf(Security.isBiometric(context)) }
    var hasPattern by remember { mutableStateOf(Security.hasPattern(context)) }
    var hasPin by remember { mutableStateOf(Security.hasPin(context)) }
    var setupPattern by remember { mutableStateOf(false) }
    var setupPin by remember { mutableStateOf(false) }
    var pendingVerify by remember { mutableStateOf<PendingSecurityAction?>(null) }
    var hint by remember { mutableStateOf<String?>(null) }

    val biometricSupported = remember {
        BiometricManager.from(context)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    fun requireVerifyOrRun(action: PendingSecurityAction, runImmediately: () -> Unit) {
        if (Security.isEffectivelyEnabled(context)) {
            pendingVerify = action
        } else {
            runImmediately()
        }
    }

    fun performDisableLock() {
        Security.setEnabled(context, false)
        Security.setBiometric(context, false)
        enabled = false
        biometric = false
        hint = "安全锁已关闭"
    }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        SubPageBar("安全锁", onBack)

        Column(Modifier.fillMaxSize().padding(12.dp)) {

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("开启安全锁", fontSize = 14.sp, color = C.Ink)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (enabled) "每次从后台回到应用都需要解锁" else "关闭时不校验任何密码",
                            fontSize = 11.sp,
                            color = C.Ink3
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { on ->
                            if (on) {
                                if (Security.hasPattern(context) || Security.hasPin(context)) {
                                    Security.setEnabled(context, true)
                                    enabled = true
                                } else {
                                    setupPin = true
                                }
                            } else {
                                requireVerifyOrRun(PendingSecurityAction.DISABLE_LOCK) {
                                    performDisableLock()
                                }
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = C.Brand)
                    )
                }

                HLine()

                Row(
                    Modifier.fillMaxWidth()
                        .clickable {
                            if (hasPattern) {
                                requireVerifyOrRun(PendingSecurityAction.EDIT_PATTERN) {
                                    setupPattern = true
                                }
                            } else {
                                setupPattern = true
                            }
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.Gesture, null,
                        Modifier.size(19.dp),
                        tint = if (enabled) C.Ink else C.Ink3
                    )
                    Spacer(Modifier.size(12.dp))
                    Text(
                        "手势密码",
                        fontSize = 14.sp,
                        color = if (enabled) C.Ink else C.Ink3,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (hasPattern) "已设置，点击重设" else "未设置",
                        fontSize = 12.sp,
                        color = C.Ink3
                    )
                    Icon(Icons.Outlined.ChevronRight, null, Modifier.size(17.dp), tint = C.Ink3)
                }

                HLine()

                Row(
                    Modifier.fillMaxWidth()
                        .clickable {
                            if (hasPin) {
                                requireVerifyOrRun(PendingSecurityAction.EDIT_PIN) {
                                    setupPin = true
                                }
                            } else {
                                setupPin = true
                            }
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.Password, null,
                        Modifier.size(19.dp),
                        tint = if (enabled) C.Ink else C.Ink3
                    )
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "PIN 码",
                            fontSize = 14.sp,
                            color = if (enabled) C.Ink else C.Ink3
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (hasPin) "${Security.pinLength(context)} 位数字" else "4 到 6 位数字",
                            fontSize = 11.sp,
                            color = C.Ink3
                        )
                    }
                    Text(
                        if (hasPin) "已设置，点击修改" else "未设置",
                        fontSize = 12.sp,
                        color = C.Ink3
                    )
                    Icon(Icons.Outlined.ChevronRight, null, Modifier.size(17.dp), tint = C.Ink3)
                }

                HLine()

                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.Fingerprint, null,
                        Modifier.size(19.dp),
                        tint = if (enabled && biometricSupported) C.Ink else C.Ink3
                    )
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "指纹解锁",
                            fontSize = 14.sp,
                            color = if (enabled && biometricSupported) C.Ink else C.Ink3
                        )
                        if (!biometricSupported) {
                            Spacer(Modifier.height(2.dp))
                            Text("此设备未录入可用指纹", fontSize = 11.sp, color = C.Ink3)
                        }
                    }
                    Switch(
                        checked = biometric && biometricSupported,
                        onCheckedChange = { on ->
                            Security.setBiometric(context, on)
                            biometric = on
                            if (on) hint = "解锁页会优先弹出指纹，失败可改用手势或 PIN"
                        },
                        enabled = enabled && biometricSupported,
                        colors = SwitchDefaults.colors(checkedTrackColor = C.Brand)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                hint ?: "提示：手势与 PIN 均采用随机盐 PBKDF2 哈希存储，应用无法还原原始内容。",
                fontSize = 11.sp,
                color = C.Ink3,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }
    }

    pendingVerify?.let { action ->
        val title = when (action) {
            PendingSecurityAction.DISABLE_LOCK -> "验证身份以关闭安全锁"
            PendingSecurityAction.EDIT_PATTERN -> "验证身份以重设手势密码"
            PendingSecurityAction.EDIT_PIN -> "验证身份以修改 PIN 码"
        }
        VerifyLockDialog(
            title = title,
            onDismiss = { pendingVerify = null },
            onVerified = {
                pendingVerify = null
                when (action) {
                    PendingSecurityAction.DISABLE_LOCK -> performDisableLock()
                    PendingSecurityAction.EDIT_PATTERN -> setupPattern = true
                    PendingSecurityAction.EDIT_PIN -> setupPin = true
                }
            }
        )
    }

    if (setupPattern) {
        PatternSetupDialog(onDismiss = { setupPattern = false }) { seq ->
            Security.setPattern(context, seq)
            Security.setEnabled(context, true)
            hasPattern = true
            enabled = true
            setupPattern = false
            hint = "手势密码已保存"
        }
    }

    if (setupPin) {
        PinSetupDialog(
            hasExisting = hasPin,
            onDismiss = { setupPin = false },
            onDone = { code ->
                Security.setPin(context, code)
                Security.setEnabled(context, true)
                hasPin = true
                enabled = true
                setupPin = false
                hint = "PIN 码已保存"
            },
            onRemove = {
                Security.clearPin(context)
                hasPin = false
                setupPin = false
                if (Security.hasPattern(context)) {
                    hint = "PIN 码已移除"
                } else {
                    Security.setEnabled(context, false)
                    Security.setBiometric(context, false)
                    enabled = false
                    biometric = false
                    hint = "PIN 码已移除，没有剩余解锁方式，安全锁已关闭"
                }
            }
        )
    }
}
