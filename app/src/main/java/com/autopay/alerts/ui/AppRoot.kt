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
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
    NavItem("Summary", Icons.Filled.Home),
    NavItem("Banks", Icons.Filled.AccountBalance),
    NavItem("Insights", Icons.Filled.PieChart),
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
            vm.checkUpdate()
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
    var showVolume by remember { mutableStateOf(false) }
    val st = vm.state
    val titles = listOf("Summary", "Banks", "Insights", "AutoPay", "Fraud Shield", "Settings", "Credit Score", "Budget & Alerts")
    val fraudCount = st.result?.fraud?.size ?: 0
    val haptic = LocalHapticFeedback.current
    val ctx = LocalContext.current

    Column(Modifier.fillMaxSize().background(AppColors.bgBrush)) {
        // ---- iOS large-title navigation bar ----
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 18.dp, end = 10.dp, top = 6.dp)) {
            Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                if (tab >= 5) {
                    Row(
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable { tab = 0 }.padding(end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.ChevronLeft, "Back", tint = AppColors.Blue, modifier = Modifier.size(30.dp))
                        Text("Summary", color = AppColors.Blue, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (st.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = AppColors.TextSub)
                NavIcon(if (Privacy.hidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "Hide amounts") {
                    Privacy.hidden = !Privacy.hidden
                    com.autopay.alerts.data.MoneyPrefs(ctx).hideAmounts = Privacy.hidden
                }
                NavIcon(Icons.Filled.VolumeUp, "Alert volume") { showVolume = true }
                NavIcon(Icons.Filled.Settings, "Settings") { tab = 5 }
            }
            AnimatedContent(targetState = titles[tab], transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "title") { t ->
                Text(t, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp, color = AppColors.TextMain)
            }
            Spacer(Modifier.height(6.dp))
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            val r = st.result
            if (r != null) {
                Crossfade(targetState = tab, animationSpec = tween(200), label = "tabs") { t ->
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
                                onSeeBudget = { tab = 7 },
                                onOpenSettings = { tab = 5 },
                            )
                            1 -> BanksScreen(r, selectedBank, onSelect = { selectedBank = it }, onTxn = { detail = it })
                            2 -> InsightsScreen(r, onTxn = { detail = it })
                            3 -> AutoPayScreen(r, vm, onTxn = { detail = it })
                            4 -> SafetyScreen(r, vm)
                            6 -> CreditScreen(r)
                            7 -> BudgetScreen(r)
                            else -> SettingsScreen(vm)
                        }
                    }
                }
            }
        }

        // ---- raised floating tab bar ----
        Row(
            Modifier
                .navigationBarsPadding()
                .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 10.dp)
                .fillMaxWidth()
                .height(68.dp)
                .raised(RoundedCornerShape(26.dp), 16.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFFFF5F9))))
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            navItems.forEachIndexed { i, item ->
                TabItem(item.icon, item.label, selected = tab == i, badge = if (i == 4) fraudCount else 0, modifier = Modifier.weight(1f)) {
                    if (tab != i) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    tab = i
                }
            }
        }
    }

    if (showVolume) VolumeDialog(vm) { showVolume = false }
    UpdateDialog(vm)
    detail?.let { t -> TxnSheet(t, onSpeak = { vm.speakTxn(t) }) { detail = null } }
}

@Composable
private fun NavIcon(icon: ImageVector, desc: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, desc, tint = AppColors.Blue, modifier = Modifier.size(25.dp)) }
}

@Composable
private fun TabItem(icon: ImageVector, label: String, selected: Boolean, badge: Int, modifier: Modifier, onClick: () -> Unit) {
    val color by animateColorAsState(if (selected) Color.White else AppColors.TextSub, label = "tab")
    val lift by androidx.compose.animation.core.animateDpAsState(if (selected) (-3).dp else 0.dp, spring(dampingRatio = 0.5f, stiffness = 500f), label = "lift")
    val sc by animateFloatAsState(if (selected) 1f else 0.94f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "s")
    Box(
        modifier.fillMaxHeight().clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .offset(y = lift)
                .scale(sc)
                .then(
                    if (selected) Modifier
                        .raised(RoundedCornerShape(18.dp), 10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFF6FA3), AppColors.Blue)))
                    else Modifier
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(icon, label, tint = color, modifier = Modifier.size(24.dp))
                if (badge > 0) {
                    Box(
                        Modifier.offset(x = 10.dp, y = (-6).dp).defaultMinSize(minWidth = 17.dp).height(17.dp)
                            .clip(RoundedCornerShape(50)).background(if (selected) Color.White else AppColors.Debit).padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (badge > 99) "99+" else "$badge", color = if (selected) AppColors.Debit else Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TxnSheet(t: Txn, onSpeak: () -> Unit, onClose: () -> Unit) {
    val isCredit = t.type == TxnType.CREDIT
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheet,
        containerColor = AppColors.Bg,
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        dragHandle = { Box(Modifier.padding(top = 8.dp, bottom = 6.dp).size(width = 36.dp, height = 5.dp).clip(RoundedCornerShape(50)).background(Color(0xFFC7C7CC))) },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BrandAvatar(t.merchant.name, t.merchant.color, t.merchant.category, 72.dp, badgeKey = t.viaApp)
            Spacer(Modifier.height(10.dp))
            Text(if (isCredit) (t.counterparty ?: t.merchant.name) else t.merchant.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                (if (isCredit) "+" else "−") + Fmt.money(t.amount),
                fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp,
                color = if (isCredit) AppColors.Credit else AppColors.TextMain,
            )
            Text(Fmt.dateTime(t.date), color = AppColors.TextSub, fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White).padding(horizontal = 16.dp)) {
                DetailLine("Status", if (isCredit) "Received" else "Paid")
                HorizontalDivider(thickness = 0.6.dp, color = AppColors.Line)
                DetailLine("Bank", t.bank.name)
                t.account?.let { HorizontalDivider(thickness = 0.6.dp, color = AppColors.Line); DetailLine("Account", it) }
                HorizontalDivider(thickness = 0.6.dp, color = AppColors.Line)
                DetailLine("Method", t.mode + if (t.isAutoPay) " · AutoPay" else "")
                t.viaApp?.let { HorizontalDivider(thickness = 0.6.dp, color = AppColors.Line); DetailLine("App", it) }
                HorizontalDivider(thickness = 0.6.dp, color = AppColors.Line)
                DetailLine("Category", t.merchant.category)
                t.balance?.let { HorizontalDivider(thickness = 0.6.dp, color = AppColors.Line); DetailLine("Balance after", Fmt.money(it)) }
            }
            Spacer(Modifier.height(14.dp))
            Text("MESSAGE", fontSize = 13.sp, color = AppColors.TextSub, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().padding(start = 16.dp, bottom = 6.dp))
            Text(
                t.body, fontSize = 14.sp, color = AppColors.TextMain, fontWeight = FontWeight.Medium,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White).padding(14.dp),
            )
            Text("From ${t.sender}", fontSize = 12.sp, color = AppColors.TextSub, modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 6.dp))
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onSpeak, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Blue),
            ) {
                Icon(Icons.Filled.VolumeUp, null); Spacer(Modifier.width(8.dp)); Text("Read aloud", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = AppColors.TextSub, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2)
    }
}
