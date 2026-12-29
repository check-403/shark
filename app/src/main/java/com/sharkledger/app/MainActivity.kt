package com.sharkledger.app

import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sharkledger.app.data.AutoBackup
import com.sharkledger.app.data.Security
import com.sharkledger.app.ui.C
import com.sharkledger.app.ui.LocalRepo
import com.sharkledger.app.ui.SharkTheme
import com.sharkledger.app.ui.screens.AccountsScreen
import com.sharkledger.app.ui.screens.AddRecordScreen
import com.sharkledger.app.ui.screens.AssetScreen
import com.sharkledger.app.ui.screens.AutoRecordScreen
import com.sharkledger.app.ui.screens.BooksScreen
import com.sharkledger.app.ui.screens.BudgetScreen
import com.sharkledger.app.ui.screens.CalendarScreen
import com.sharkledger.app.ui.screens.CategoriesScreen
import com.sharkledger.app.ui.screens.ChartScreen
import com.sharkledger.app.ui.screens.DiscoverScreen
import com.sharkledger.app.ui.screens.LabelsScreen
import com.sharkledger.app.ui.screens.LockOverlay
import com.sharkledger.app.ui.screens.MeScreen
import com.sharkledger.app.ui.screens.MonthBillScreen
import com.sharkledger.app.ui.screens.RecordsScreen
import com.sharkledger.app.ui.screens.SearchScreen
import com.sharkledger.app.ui.screens.SecurityScreen
import com.sharkledger.app.ui.screens.SettingsScreen
import com.sharkledger.app.ui.screens.TemplatesScreen
import com.sharkledger.app.ui.screens.TrashScreen
import com.sharkledger.app.ui.screens.YearBillScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : FragmentActivity() {

    private var lockEnabled by mutableStateOf(false)
    private var unlocked by mutableStateOf(true)
    private var suppressedStopAt: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as SharkApp).repo
        val enabled = Security.isEffectivelyEnabled(this)
        lockEnabled = enabled
        unlocked = !enabled
        updateSecureFlag(enabled)

        setContent {
            val liveLockEnabled by Security.enabledFlow.collectAsState()
            LaunchedEffect(liveLockEnabled) {
                lockEnabled = liveLockEnabled
                updateSecureFlag(liveLockEnabled)
                if (!liveLockEnabled) unlocked = true
            }

            var hasUnlockedOnce by remember { mutableStateOf(!enabled) }
            LaunchedEffect(unlocked, liveLockEnabled) {
                if (unlocked || !liveLockEnabled) hasUnlockedOnce = true
            }

            val locked = lockEnabled && !unlocked

            SharkTheme {
                CompositionLocalProvider(LocalRepo provides repo) {
                    Box(Modifier.fillMaxSize()) {
                        if (hasUnlockedOnce) {
                            Box(
                                Modifier.fillMaxSize()
                                    .then(if (locked) Modifier.clearAndSetSemantics {} else Modifier)
                            ) {
                                AppRoot()
                            }
                        }
                        if (locked) {
                            LaunchedEffect(Unit) { promptBiometric() }
                            LockOverlay(
                                biometricEnabled = Security.isBiometric(this@MainActivity),
                                onUnlocked = { unlocked = true },
                                onRequestBiometric = { promptBiometric() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val enabled = Security.isEffectivelyEnabled(this)
        lockEnabled = enabled
        updateSecureFlag(enabled)
        if (!enabled) {
            unlocked = true
            suppressedStopAt = 0L
        } else if (suppressedStopAt > 0L) {
            if (SystemClock.elapsedRealtime() - suppressedStopAt > 60_000L) {
                unlocked = false
            }
            suppressedStopAt = 0L
        }
    }

    override fun onStop() {
        super.onStop()
        if (Security.isEffectivelyEnabled(this)) {
            if (Security.consumeSuppressNextLock()) {
                suppressedStopAt = SystemClock.elapsedRealtime()
            } else {
                suppressedStopAt = 0L
                unlocked = false
            }
        }
        val app = application as SharkApp
        app.scope.launch { AutoBackup.maybeRun(applicationContext, app.repo) }
    }

    private fun updateSecureFlag(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun promptBiometric() {
        if (!Security.isBiometric(this)) return
        val manager = BiometricManager.from(this)
        if (manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) !=
            BiometricManager.BIOMETRIC_SUCCESS
        ) return

        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    Security.resetFailures(this@MainActivity)
                    unlocked = true
                }
            }
        )
        runCatching {
            prompt.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle("解锁鲨鱼账本")
                    .setSubtitle("使用已录入的指纹")
                    .setNegativeButtonText("使用密码解锁")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    .build()
            )
        }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("records", "明细", Icons.Outlined.ReceiptLong),
    Tab("chart", "图表", Icons.Outlined.PieChart),
    Tab("discover", "发现", Icons.Outlined.Explore),
    Tab("me", "我的", Icons.Outlined.Person)
)

@Composable
fun AppRoot() {
    val repo = LocalRepo.current
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "records"
    val showBar = route in listOf("records", "chart", "discover", "me")

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { repo.runDueAuto() }
    }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        // 有底部 Tab 时由工具栏自己吃掉导航栏高度；子页没有工具栏，得在这里留，
        // 否则列表最后一行会被系统的三键导航压住
        Box(
            Modifier.weight(1f)
                .then(if (showBar) Modifier else Modifier.navigationBarsPadding())
        ) {
            NavHost(nav, startDestination = "records", modifier = Modifier.fillMaxSize()) {
                composable("records") {
                    RecordsScreen(
                        onOpenAdd = { nav.navigate("add?recordId=-1") },
                        onEdit = { id -> nav.navigate("add?recordId=$id") },
                        onOpenCalendar = { nav.navigate("calendar") },
                        onOpenSearch = { nav.navigate("search") },
                        onOpenBudget = { nav.navigate("budget") },
                        onOpenBooks = { nav.navigate("books") },
                        onOpenChart = { nav.navigate("chart") },
                        onOpenAssets = { nav.navigate("assets") }
                    )
                }
                composable("chart") {
                    ChartScreen(onBack = { nav.popBackStack() }, onOpenCategory = { })
                }
                composable("discover") {
                    DiscoverScreen(
                        onOpenBudget = { nav.navigate("budget") },
                        onOpenAccounts = { nav.navigate("accounts") },
                        onOpenAssets = { nav.navigate("assets") },
                        onOpenCalendar = { nav.navigate("calendar") },
                        onOpenSearch = { nav.navigate("search") },
                        onOpenChart = { nav.navigate("chart") },
                        onOpenYearBill = { nav.navigate("yearbill") }
                    )
                }
                composable("me") {
                    MeScreen(
                        onOpenBooks = { nav.navigate("books") },
                        onOpenCategories = { nav.navigate("categories") },
                        onOpenAccounts = { nav.navigate("accounts") },
                        onOpenLabels = { nav.navigate("labels") },
                        onOpenSettings = { nav.navigate("settings") },
                        onOpenBudget = { nav.navigate("budget") },
                        onOpenAuto = { nav.navigate("auto") },
                        onOpenYearBill = { nav.navigate("yearbill") },
                        onOpenTemplates = { nav.navigate("templates") },
                        onOpenTrash = { nav.navigate("trash") },
                        onOpenMonthBill = { nav.navigate("monthbill") }
                    )
                }
                composable(
                    "add?recordId={recordId}",
                    arguments = listOf(navArgument("recordId") { type = NavType.LongType; defaultValue = -1L })
                ) { entry ->
                    AddRecordScreen(
                        recordId = entry.arguments?.getLong("recordId") ?: -1L,
                        onDone = { nav.popBackStack() }
                    )
                }
                composable("calendar") { CalendarScreen(onBack = { nav.popBackStack() }) }
                composable("search") { SearchScreen(onBack = { nav.popBackStack() }) }
                composable("budget") { BudgetScreen(onBack = { nav.popBackStack() }) }
                composable("books") { BooksScreen(onBack = { nav.popBackStack() }) }
                composable("categories") { CategoriesScreen(onBack = { nav.popBackStack() }) }
                composable("accounts") { AccountsScreen(onBack = { nav.popBackStack() }) }
                composable("assets") {
                    AssetScreen(
                        onBack = { nav.popBackStack() },
                        onOpenAccounts = { nav.navigate("accounts") }
                    )
                }
                composable("labels") { LabelsScreen(onBack = { nav.popBackStack() }) }
                composable("templates") { TemplatesScreen(onBack = { nav.popBackStack() }) }
                composable("trash") { TrashScreen(onBack = { nav.popBackStack() }) }
                composable("monthbill") { MonthBillScreen(onBack = { nav.popBackStack() }) }
                composable("settings") {
                    SettingsScreen(
                        onBack = { nav.popBackStack() },
                        onOpenSecurity = { nav.navigate("security") }
                    )
                }
                composable("security") { SecurityScreen(onBack = { nav.popBackStack() }) }
                composable("auto") { AutoRecordScreen(onBack = { nav.popBackStack() }) }
                composable("yearbill") { YearBillScreen(onBack = { nav.popBackStack() }) }
            }
        }
        if (showBar) {
            SharkBottomBar(route, onTab = { target ->
                nav.navigate(target) {
                    popUpTo("records") { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }, onAdd = { nav.navigate("add?recordId=-1") })
        }
    }
}

@Composable
private fun SharkBottomBar(current: String, onTab: (String) -> Unit, onAdd: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
        Row(
            Modifier.fillMaxWidth().height(58.dp).padding(top = 1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                if (index == 2) {
                    Box(Modifier.weight(1f))
                }
                val active = tab.route == current
                Column(
                    Modifier.weight(1f).fillMaxWidth().clickable { onTab(tab.route) }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        tab.icon,
                        tab.label,
                        Modifier.size(22.dp),
                        tint = if (active) C.Ink else C.Ink3
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        tab.label,
                        fontSize = 10.sp,
                        color = if (active) C.Ink else C.Ink3,
                        fontWeight = if (active) FontWeight.Medium else FontWeight.Normal
                    )
                }
            }
        }
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = (-24).dp)
                .size(60.dp).clip(CircleShape).background(C.Brand).clickable { onAdd() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Add, "记账", Modifier.size(30.dp), tint = C.Ink)
        }
    }
}
