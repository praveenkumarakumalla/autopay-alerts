package com.autopay.alerts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.autopay.alerts.MainViewModel
import com.autopay.alerts.ReminderScheduler
import com.autopay.alerts.data.Prefs
import com.autopay.alerts.data.Txn
import com.autopay.alerts.data.TxnType

private data class NavItem(val label: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem("Home", Icons.Filled.Home),
    NavItem("Banks", Icons.Filled.AccountBalance),
    NavItem("Insights", Icons.Filled.Insights),
    NavItem("AutoPay", Icons.Filled.EventRepeat),
    NavItem("Safety", Icons.Filled.Shield),
)

@Composable
fun AppRoot(vm: MainViewModel) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var hasSms by remember { mutableStateOf(Perms.hasSms(ctx)) }
    var onboarded by remember { mutableStateOf(prefs.onboarded) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) hasSms = Perms.hasSms(ctx) }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    if (!hasSms || !onboarded) {
        PermissionScreen(onContinue = {
            prefs.onboarded = true
            onboarded = true
            hasSms = Perms.hasSms(ctx)
            vm.refresh()
        })
    } else {
        LaunchedEffect(Unit) {
            if (vm.state.result == null) vm.refresh()
            try { ReminderScheduler.scheduleNext(ctx) } catch (_: Throwable) {}
        }
        if (vm.state.loading || vm.state.result == null) ScanningView(vm.progress) else MainScaffold(vm)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(vm: MainViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var selectedBank by rememberSaveable { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<Txn?>(null) }
    val st = vm.state
    val titles = listOf("AutoPay Alerts", "Banks & Wallets", "Insights", "Auto-debits", "Fraud Shield", "Settings", "Credit Score")

    Scaffold(
        containerColor = AppColors.Bg,
        topBar = {
            Box(Modifier.fillMaxWidth().background(AppColors.headerBrush).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (tab >= 5) {
                        IconButton(onClick = { tab = 0 }) { Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White) }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(titles[tab], color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                        st.result?.let {
                            Text(
                                if (st.loading) "Scanning messages…" else "Updated " + Fmt.dateTime(it.scannedAt),
                                color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp,
                            )
                        }
                    }
                    IconButton(onClick = { tab = 6 }) { Icon(Icons.Filled.Speed, "Credit score", tint = Color.White) }
                    IconButton(onClick = { vm.refresh() }, enabled = !st.loading) { Icon(Icons.Filled.Refresh, "Rescan", tint = Color.White) }
                    IconButton(onClick = { tab = 5 }) { Icon(Icons.Filled.Settings, "Settings", tint = Color.White) }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 4.dp) {
                navItems.forEachIndexed { i, item ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = {
                            val fraudCount = st.result?.fraud?.size ?: 0
                            if (i == 4 && fraudCount > 0) {
                                BadgedBox(badge = { Badge { Text("$fraudCount") } }) { Icon(item.icon, item.label) }
                            } else Icon(item.icon, item.label)
                        },
                        label = { Text(item.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AppColors.Brand,
                            selectedTextColor = AppColors.Brand,
                            indicatorColor = Color(0xFFEDE9FF),
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            val r = st.result
            if (r == null) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = AppColors.Brand)
                    Spacer(Modifier.height(14.dp))
                    Text("Scanning your bank messages…", color = AppColors.TextSub)
                }
            } else when (tab) {
                0 -> HomeScreen(
                    r, vm,
                    onOpenBank = { selectedBank = it; tab = 1 },
                    onTxn = { detail = it },
                    onSeeUpcoming = { tab = 3 },
                    onSeeSafety = { tab = 4 },
                    onSeeInsights = { tab = 2 },
                    onSeeCredit = { tab = 6 },
                )
                1 -> BanksScreen(r, selectedBank, onSelect = { selectedBank = it }, onTxn = { detail = it })
                2 -> InsightsScreen(r, onTxn = { detail = it })
                3 -> AutoPayScreen(r, vm, onTxn = { detail = it })
                4 -> SafetyScreen(r, vm)
                6 -> CreditScreen(r)
                else -> SettingsScreen(vm)
            }
            if (st.loading && r != null) {
                LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter), color = AppColors.Pink)
            }
        }
    }

    detail?.let { t -> TxnDialog(t, onSpeak = { vm.speakTxn(t) }) { detail = null } }
}

@Composable
private fun TxnDialog(t: Txn, onSpeak: () -> Unit, onClose: () -> Unit) {
    val isCredit = t.type == TxnType.CREDIT
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
        dismissButton = {
            TextButton(onClick = onSpeak) {
                Icon(Icons.Filled.VolumeUp, null); Spacer(Modifier.width(6.dp)); Text("Speak")
            }
        },
        icon = { BrandAvatar(t.merchant.name, t.merchant.color, t.merchant.category, 52.dp) },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text((if (isCredit) "+ " else "− ") + Fmt.money(t.amount), color = if (isCredit) AppColors.Credit else AppColors.Debit, fontWeight = FontWeight.ExtraBold)
                Text(if (isCredit) (t.counterparty ?: t.merchant.name) else t.merchant.name, fontSize = 15.sp, color = AppColors.TextSub)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DetailLine("Bank", t.bank.name)
                t.account?.let { DetailLine("Account / card", it) }
                DetailLine("Type", if (isCredit) "Credit" else "Debit")
                DetailLine("Mode", t.mode + if (t.isAutoPay) " · AutoPay" else "")
                t.viaApp?.let { DetailLine("App", it) }
                DetailLine("Category", t.merchant.category)
                DetailLine("Date", Fmt.dateTime(t.date))
                t.balance?.let { DetailLine("Balance after", Fmt.money(it)) }
                DetailLine("Sender", t.sender)
                Spacer(Modifier.height(10.dp))
                Text(
                    t.body,
                    fontSize = 12.sp,
                    color = AppColors.TextMain,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFF4F5FA)).padding(10.dp),
                )
            }
        },
        containerColor = Color.White,
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = AppColors.TextSub, fontSize = 13.sp, modifier = Modifier.width(110.dp))
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}
