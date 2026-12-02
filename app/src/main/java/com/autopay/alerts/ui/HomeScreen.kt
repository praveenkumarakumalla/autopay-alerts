package com.autopay.alerts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.MainViewModel
import com.autopay.alerts.data.DateParser
import com.autopay.alerts.data.ScanResult
import com.autopay.alerts.data.Txn
import com.autopay.alerts.data.TxnType
import java.time.YearMonth
import java.time.ZoneId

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

    val ctx = androidx.compose.ui.platform.LocalContext.current
    val mp = remember { com.autopay.alerts.data.MoneyPrefs(ctx) }
    val budgets = remember(r) { com.autopay.alerts.data.MoneyCalc.budgets(r.txns, mp) }
    val balances = remember(r) { com.autopay.alerts.data.MoneyCalc.balances(r.txns) }
    val thisMonth = remember(r) { YearMonth.now() }
    val monthTx = remember(r) { r.txns.filter { monthOf(it.date) == thisMonth } }
    val credit = monthTx.filter { it.isIncome }.sumOf { it.amount }
    val debit = monthTx.filter { it.isSpend }.sumOf { it.amount }
    val autoDebit = monthTx.filter { it.isAutoPay }.sumOf { it.amount }
    val week = remember(r) {
        val now = System.currentTimeMillis()
        r.upcoming.filter { DateParser.daysBetween(now, it.dueDate) in 0L..7L }
    }
    val highFraud = r.fraud.count { it.level != "LOW" }
    val bankCounts = remember(r) { r.txns.groupingBy { it.bank.code }.eachCount() }

    val pull = rememberPullToRefreshState()
    if (pull.isRefreshing) {
        LaunchedEffect(Unit) { vm.refresh(showScanner = false) }
    }
    LaunchedEffect(vm.state.loading) {
        if (!vm.state.loading && pull.isRefreshing) pull.endRefresh()
    }
    Box(Modifier.fillMaxSize().nestedScroll(pull.nestedScrollConnection)) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            // Scan summary hero card
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(AppColors.headerBrush).padding(18.dp),
            ) {
                Column {
                    Text("This month · ${thisMonth.month.name.lowercase().replaceFirstChar { it.uppercase() }}", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Net " + (if (credit - debit >= 0) "+" else "−") + Fmt.money(kotlin.math.abs(credit - debit)), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HeroStat("Scanned SMS", r.totalMessages.toString(), Modifier.weight(1f))
                        HeroStat("Bank SMS", r.bankMessages.toString(), Modifier.weight(1f))
                        HeroStat("Banks", r.banks.size.toString(), Modifier.weight(1f))
                        HeroStat("Txns", r.txns.size.toString(), Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Received", Fmt.moneyShort(credit), AppColors.creditBrush, Icons.Filled.CallReceived, Modifier.weight(1f))
                StatTile("Spent", Fmt.moneyShort(debit), AppColors.debitBrush, Icons.Filled.CallMade, Modifier.weight(1f))
                StatTile("AutoPay", Fmt.moneyShort(autoDebit), AppColors.upcomingBrush, Icons.Filled.EventRepeat, Modifier.weight(1f))
            }
        }
        if (mp.let { com.autopay.alerts.data.Prefs(ctx).run { voiceEngine == "phone" || geminiKey.isBlank() } }) item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).iosPress(onOpenSettings).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BubbleIcon(Icons.Filled.RecordVoiceOver, AppColors.Purple, 36.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Voice sounds robotic?", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Turn on the natural human male voice (free Gemini key) in Settings → Voice type.", fontSize = 13.sp, color = AppColors.TextSub)
                }
                Icon(Icons.Filled.ChevronRight, null, tint = AppColors.Tertiary)
            }
        }
        item {
            val total = budgets.firstOrNull { it.label == "Total" }
            SectionCard("Budget", action = if (total == null) "Set" else "Edit", onAction = onSeeBudget) {
                if (total == null) {
                    Row(Modifier.fillMaxWidth().iosPress(onSeeBudget), verticalAlignment = Alignment.CenterVertically) {
                        BubbleIcon(Icons.Filled.Savings, AppColors.Credit, 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Set a monthly budget and get alerts before you overspend.", fontSize = 14.sp, color = AppColors.TextSub, modifier = Modifier.weight(1f))
                    }
                } else {
                    BudgetRow(total, big = true, onClick = onSeeBudget)
                    budgets.filter { it.label != "Total" }.sortedByDescending { it.fraction }.take(3).forEach { b ->
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(b.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(96.dp))
                            ProgressBar(b.fraction, budgetColor(b.fraction), Modifier.weight(1f))
                            Text("  ${(b.fraction * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = budgetColor(b.fraction))
                        }
                    }
                }
            }
        }
        if (balances.isNotEmpty()) item {
            SectionCard("Account balances") {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(Fmt.money(balances.sumOf { it.balance }), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
                    Text("  total", fontSize = 14.sp, color = AppColors.TextSub, modifier = Modifier.padding(bottom = 4.dp))
                }
                Spacer(Modifier.height(6.dp))
                balances.take(6).forEachIndexed { i, b ->
                    if (i > 0) Separator(56.dp)
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        BankLogo(b.bank.code, b.bank.color, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(b.bank.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                            Text((b.account?.let { "••" + it.takeLast(4) + " · " } ?: "") + "as of " + Fmt.dayShort(b.date), fontSize = 12.sp, color = AppColors.TextSub)
                        }
                        Text(
                            Fmt.money(b.balance), fontWeight = FontWeight.Bold, fontSize = 15.sp,
                            color = if (b.balance < mp.lowBalance) AppColors.Debit else AppColors.TextMain,
                        )
                    }
                }
                Text("From the last SMS of each account. Actual balance may differ.", fontSize = 11.sp, color = AppColors.Tertiary)
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF6366F1))))
                    .clickable { onSeeCredit() }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Speed, null, tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Check credit score FREE", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    Text("CIBIL · Experian · Equifax · CRIF + credit health", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Icon(Icons.Filled.ChevronRight, null, tint = Color.White)
            }
        }
        if (highFraud > 0) item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AppColors.WarnBg).clickable { onSeeSafety() }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.GppMaybe, null, tint = Color(0xFFB45309))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("$highFraud suspicious messages found", fontWeight = FontWeight.Bold, color = Color(0xFF92400E))
                    Text("Links, fake challans, KYC scams. Tap to review.", fontSize = 12.sp, color = Color(0xFFB45309))
                }
                Icon(Icons.Filled.ChevronRight, null, tint = Color(0xFFB45309))
            }
        }
        item {
            SectionCard("Upcoming auto-debits · next 7 days", action = if (r.upcoming.isNotEmpty()) "See all" else null, onAction = onSeeUpcoming) {
                if (week.isEmpty()) EmptyNote("No auto-debits due this week 🎉")
                week.forEach { u -> UpcomingRow(u) { vm.speakUpcoming(u) } }
                if (week.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    FilledTonalButton(onClick = { vm.speakAllUpcoming(week) }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) {
                        Icon(Icons.Filled.RecordVoiceOver, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Read this week's auto-debits aloud")
                    }
                }
            }
        }
        if (r.banks.isNotEmpty()) item {
            Column {
                Text("Your banks", fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(r.banks) { b ->
                        Column(
                            Modifier.padding(vertical = 8.dp).width(120.dp)
                                .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = Color(b.color).copy(alpha = 0.4f), spotColor = Color(b.color).copy(alpha = 0.5f))
                                .clip(RoundedCornerShape(22.dp)).background(Color.White).clickable { onOpenBank(b.code) }.padding(12.dp),
                        ) {
                            BankLogo(b.code, b.color, 50.dp)
                            Spacer(Modifier.height(8.dp))
                            Text(b.short, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                            Text("${bankCounts[b.code] ?: 0} txns", fontSize = 12.sp, color = AppColors.TextSub)
                        }
                    }
                }
            }
        }
        item {
            SectionCard("Last 10 transactions", action = "Insights", onAction = onSeeInsights) {
                if (r.txns.isEmpty()) EmptyNote("No bank transactions found in your SMS yet.")
                r.txns.take(10).forEachIndexed { i, t ->
                    if (i > 0) Separator()
                    TxnRow(t) { onTxn(t) }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
    PullToRefreshContainer(
        state = pull,
        modifier = Modifier.align(Alignment.TopCenter),
        containerColor = Color.White,
        contentColor = AppColors.Brand,
    )
    }
}


@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.16f)).padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, maxLines = 1)
    }
}
