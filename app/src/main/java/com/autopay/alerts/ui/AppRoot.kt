package com.autopay.alerts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
        if (vm.state.result == null || (vm.state.loading && vm.state.showScanner)) ScanningView(vm.progress) else MainScaffold(vm)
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

    val fraudCount = st.result?.fraud?.size ?: 0
    Box(Modifier.fillMaxSize().background(AppColors.bgBrush)) {
        Column(Modifier.fillMaxSize()) {
            // ---- curved gradient header with floating bubbles ----
            Box(
                Modifier
                    .fillMaxWidth()
                    .shadow(12.dp, RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp), spotColor = AppColors.Glow)
                    .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                    .background(AppColors.headerBrush)
                    .drawBehind {
                        drawCircle(Color.White.copy(alpha = 0.10f), radius = size.height * 0.9f, center = Offset(size.width * 0.95f, -size.height * 0.1f))
                        drawCircle(Color.White.copy(alpha = 0.08f), radius = size.height * 0.45f, center = Offset(size.width * 0.12f, size.height * 1.05f))
                        drawCircle(Color.White.copy(alpha = 0.12f), radius = size.height * 0.12f, center = Offset(size.width * 0.62f, size.height * 0.22f))
                    }
                    .statusBarsPadding(),
            ) {
                Row(Modifier.fillMaxWidth().height(66.dp).padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (tab >= 5) {
                        IconButton(onClick = { tab = 0 }) { Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White) }
                    }
                    Column(Modifier.weight(1f)) {
                        AnimatedContent(targetState = titles[tab], transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) }, label = "title") { t ->
                            Text(t, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                        }
                        st.result?.let {
                            Text(
                                if (st.loading) "Scanning messages…" else "Updated " + Fmt.dateTime(it.scannedAt),
                                color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    HeaderBubble(Icons.Filled.Speed, "Credit score") { tab = 6 }
                    HeaderBubble(Icons.Filled.Refresh, "Rescan") { if (!st.loading) vm.refresh() }
                    HeaderBubble(Icons.Filled.Settings, "Settings") { tab = 5 }
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                val r = st.result
                if (r != null) {
                    Crossfade(targetState = tab, animationSpec = tween(220), label = "tabs") { t ->
                        Box(Modifier.fillMaxSize()) {
                            when (t) {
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
                        }
                    }
                }
                if (st.loading && r != null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter), color = AppColors.Pink)
                }
            }
        }

        // ---- floating glass bottom bar ----
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .fillMaxWidth()
                .height(72.dp)
                .shadow(18.dp, RoundedCornerShape(33.dp), ambientColor = AppColors.Glow.copy(alpha = 0.4f), spotColor = AppColors.Glow.copy(alpha = 0.5f))
                .clip(RoundedCornerShape(33.dp))
                .background(Color.White.copy(alpha = 0.97f))
                .border(1.dp, Brush.linearGradient(listOf(Color(0xFFE4DCFF), Color(0xFFFBE0F0))), RoundedCornerShape(33.dp))
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            navItems.forEachIndexed { i, item ->
                NavBubble(item.icon, item.label, selected = tab == i, badge = if (i == 4) fraudCount else 0, modifier = Modifier.weight(1f)) { tab = i }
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
        Text(value, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}


@Composable
private fun HeaderBubble(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier
            .padding(horizontal = 3.dp)
            .size(42.dp)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.14f))))
            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = Color.White, modifier = Modifier.size(23.dp)) }
}

@Composable
private fun NavBubble(icon: ImageVector, label: String, selected: Boolean, badge: Int, modifier: Modifier, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (selected) 1.0f else 0.88f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "s")
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        modifier
            .fillMaxHeight()
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                Modifier
                    .size(width = 52.dp, height = 34.dp)
                    .scale(scale)
                    .then(
                        if (selected) Modifier
                            .shadow(8.dp, RoundedCornerShape(16.dp), ambientColor = AppColors.Glow, spotColor = AppColors.Glow)
                            .clip(RoundedCornerShape(16.dp))
                            .background(AppColors.navBrush)
                        else Modifier
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, label, tint = if (selected) Color.White else AppColors.TextSub, modifier = Modifier.size(25.dp))
            }
            if (badge > 0) {
                Box(
                    Modifier.offset(x = 4.dp, y = (-4).dp).size(18.dp).clip(CircleShape).background(AppColors.Debit).border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text(if (badge > 99) "99" else "$badge", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold) }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 10.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold, color = if (selected) AppColors.Brand else AppColors.TextSub, maxLines = 1)
    }
}
