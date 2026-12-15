package com.autopay.alerts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.MainViewModel
import com.autopay.alerts.data.DateParser
import com.autopay.alerts.data.MoneyCalc
import com.autopay.alerts.data.MoneyPrefs
import com.autopay.alerts.data.ScanResult
import com.autopay.alerts.data.Txn
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

fun monthOf(ms: Long): YearMonth = YearMonth.from(java.time.Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    r: ScanResult,
    vm: MainViewModel,
    onOpenBank: (String) -> Unit,
    onTxn: (Txn) -> Unit,
    onSeeUpcoming: () -> Unit,
    onSeeSafety: () -> Unit,
    onSeeInsights: () -> Unit,
    onSeeCredit: () -> Unit,
    onSeeBudget: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val mp = remember { MoneyPrefs(ctx) }
    val budgets = remember(r) { MoneyCalc.budgets(r.txns, mp) }
    val balances = remember(r) { MoneyCalc.balances(r.txns) }
    val month = remember(r) { YearMonth.now() }
    val monthTx = remember(r) { r.txns.filter { monthOf(it.date) == month } }
    val income = remember(monthTx) { monthTx.filter { it.isIncome }.sumOf { it.amount } }
    val spent = remember(monthTx) { monthTx.filter { it.isSpend }.sumOf { it.amount } }
    val week = remember(r) {
        val now = System.currentTimeMillis()
        r.upcoming.filter { DateParser.daysBetween(now, it.dueDate) in 0L..7L }
    }
    val risky = r.fraud.count { it.level != "LOW" }
    var upiOn by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.autopay.alerts.receivers.UpiNotificationListener.isEnabled(ctx)) }
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) upiOn = com.autopay.alerts.receivers.UpiNotificationListener.isEnabled(ctx)
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    val pull = rememberPullToRefreshState()
    if (pull.isRefreshing) LaunchedEffect(Unit) { vm.refresh(showScanner = false) }
    LaunchedEffect(vm.state.loading) { if (!vm.state.loading && pull.isRefreshing) pull.endRefresh() }

    Box(Modifier.fillMaxSize().nestedScroll(pull.nestedScrollConnection)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            // 1. Hero: this month at a glance
            item {
                Column(Modifier.fillMaxWidth().raised(RoundedCornerShape(24.dp), 14.dp).clip(RoundedCornerShape(24.dp)).background(Color.White).padding(18.dp)) {
                    Text(
                        month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " spending",
                        fontSize = 14.sp, color = AppColors.TextSub, fontWeight = FontWeight.SemiBold,
                    )
                    Text(Fmt.money(spent), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
                    Spacer(Modifier.height(12.dp))
                    Row {
                        MiniStat("Money in", Fmt.moneyShort(income), AppColors.Credit, Modifier.weight(1f))
                        MiniStat("Auto-debits", "${week.size} this week", AppColors.Warn, Modifier.weight(1f))
                        MiniStat("Banks", "${r.banks.size}", AppColors.Blue, Modifier.weight(1f))
                    }
                    budgets.firstOrNull { it.label == "Total" }?.let { b ->
                        Spacer(Modifier.height(14.dp))
                        ProgressBar(b.fraction, budgetColor(b.fraction), height = 8.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${(b.fraction * 100).toInt()}% of ${Fmt.money(b.budget)} budget",
                            fontSize = 12.sp, color = AppColors.TextSub, fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // 2. Quick actions
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    QuickAction(Icons.Filled.Savings, "Budget", AppColors.Credit) { onSeeBudget() }
                    QuickAction(Icons.Filled.Speed, "Credit score", AppColors.Indigo) { onSeeCredit() }
                    QuickAction(Icons.Filled.RecordVoiceOver, "Speak", AppColors.Purple) { vm.speakAllUpcoming(week) }
                    QuickAction(Icons.Filled.IosShare, "Export", AppColors.Blue) {
                        try { com.autopay.alerts.Exporter.shareCsv(ctx, r.txns) } catch (_: Exception) {}
                    }
                }
            }

            // Voice alert problems (permissions / battery) – the #1 reason alerts don't speak
            val problems = AlertHealth.problems(ctx)
            if (problems > 0 && upiOn) item {
                Row(
                    Modifier.fillMaxWidth().raised(RoundedCornerShape(16.dp), 6.dp).clip(RoundedCornerShape(16.dp)).background(AppColors.DebitBg)
                        .iosPress(onOpenSettings).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.VolumeOff, null, tint = AppColors.Debit)
                    Spacer(Modifier.width(10.dp))
                    Text("Voice alerts may not work · $problems setting(s) to fix", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AppColors.Debit, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.ChevronRight, null, tint = AppColors.Debit)
                }
            }
            // UPI notifications reminder (banks may skip SMS for ₹500 and below from Jan 2027)
            if (!upiOn) item {
                Row(
                    Modifier.fillMaxWidth().raised(RoundedCornerShape(16.dp), 6.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
                        .iosPress { openNotifAccess(ctx) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BubbleIcon(Icons.Filled.Payments, AppColors.Indigo, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Track ₹500 & below payments", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Banks may stop SMS for small UPI payments from 1 Jan 2027. Allow UPI app notifications.", fontSize = 13.sp, color = AppColors.TextSub)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = AppColors.Tertiary)
                }
            }

            // 3. Alert strip (only when needed)
            if (risky > 0) item {
                Row(
                    Modifier.fillMaxWidth().raised(RoundedCornerShape(16.dp), 6.dp).clip(RoundedCornerShape(16.dp)).background(AppColors.WarnBg).iosPress(onSeeSafety).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.GppMaybe, null, tint = AppColors.Warn)
                    Spacer(Modifier.width(10.dp))
                    Text("$risky suspicious messages · review now", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF8A4B00), modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.ChevronRight, null, tint = AppColors.Warn)
                }
            }

            // 4. Upcoming auto-debits
            item {
                SectionCard("Coming up", action = if (r.upcoming.isNotEmpty()) "See all" else null, onAction = onSeeUpcoming) {
                    if (week.isEmpty()) EmptyNote("No auto-debits in the next 7 days")
                    week.take(4).forEachIndexed { i, u ->
                        if (i > 0) Separator()
                        UpcomingRow(u) { vm.speakUpcoming(u) }
                    }
                }
            }

            // 5. Balances (compact)
            if (balances.isNotEmpty()) item {
                SectionCard("Balances", action = "Banks", onAction = { onOpenBank(balances.first().bank.code) }) {
                    balances.take(3).forEachIndexed { i, b ->
                        if (i > 0) Separator(54.dp)
                        Row(Modifier.fillMaxWidth().iosPress { onOpenBank(b.bank.code) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            BankLogo(b.bank.code, b.bank.color, 38.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(b.bank.short + (b.account?.let { " ••" + it.takeLast(4) } ?: ""), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(Fmt.dayShort(b.date), fontSize = 12.sp, color = AppColors.TextSub)
                            }
                            Text(
                                Fmt.money(b.balance), fontWeight = FontWeight.Bold, fontSize = 15.sp,
                                color = if (b.balance < mp.lowBalance) AppColors.Debit else AppColors.TextMain,
                            )
                        }
                    }
                }
            }

            // 6. Recent activity
            item {
                SectionCard("Recent", action = "Insights", onAction = onSeeInsights) {
                    if (r.txns.isEmpty()) EmptyNote("No bank transactions found yet")
                    r.txns.take(6).forEachIndexed { i, t ->
                        if (i > 0) Separator()
                        TxnRow(t) { onTxn(t) }
                    }
                }
            }

            // 7. Footer
            item {
                Text(
                    "${r.totalMessages} messages scanned · ${r.bankMessages} from banks · pull down to refresh",
                    fontSize = 12.sp, color = AppColors.Tertiary, modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        PullToRefreshContainer(
            state = pull,
            modifier = Modifier.align(Alignment.TopCenter),
            containerColor = Color.White,
            contentColor = AppColors.Blue,
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String, dot: Color, modifier: Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(dot))
            Spacer(Modifier.width(5.dp))
            Text(label, fontSize = 12.sp, color = AppColors.TextSub, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Column(Modifier.width(76.dp).iosPress(onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(58.dp).raised(RoundedCornerShape(19.dp), 9.dp).clip(RoundedCornerShape(19.dp))
                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFFFF4F8)))),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, label, tint = color, modifier = Modifier.size(26.dp)) }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
