package com.autopay.alerts.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.MainViewModel
import com.autopay.alerts.data.DateParser
import com.autopay.alerts.data.ScanResult
import com.autopay.alerts.data.Txn

@Composable
fun AutoPayScreen(r: ScanResult, vm: MainViewModel, onTxn: (Txn) -> Unit) {
    val now = System.currentTimeMillis()
    val week = remember(r) { r.upcoming.filter { DateParser.daysBetween(now, it.dueDate) in 0L..7L } }
    val later = remember(r) { r.upcoming.filter { DateParser.daysBetween(now, it.dueDate) > 7L } }
    val history = remember(r) { r.txns.filter { it.isAutoPay } }
    val monthly = remember(r) { r.upcoming.sumOf { it.amount } }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("This week", "${week.size} due", AppColors.debitBrush, Icons.Filled.Alarm, Modifier.weight(1f))
                StatTile("Upcoming total", Fmt.moneyShort(monthly), AppColors.upcomingBrush, Icons.Filled.EventRepeat, Modifier.weight(1f))
            }
        }
        item {
            SectionCard("Due in the next 7 days") {
                if (week.isEmpty()) EmptyNote("Nothing due this week.")
                week.forEach { UpcomingRow(it) { vm.speakUpcoming(it) } }
                Spacer(Modifier.height(6.dp))
                Button(onClick = { vm.speakAllUpcoming(week) }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)) {
                    Icon(Icons.Filled.RecordVoiceOver, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Speak reminders now")
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Voice reminders play automatically 2 days before, 1 day before and on the due day (morning & evening).",
                    fontSize = 12.sp, color = AppColors.TextSub,
                )
            }
        }
        item {
            val subs = remember(r) { com.autopay.alerts.data.MoneyCalc.subscriptions(r.txns) }
            SectionCard("Subscriptions") {
                if (subs.isEmpty()) EmptyNote("No active subscriptions found in the last 3 months.")
                else {
                    val monthly = subs.sumOf { it.monthly }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
                        Text(Fmt.money(monthly), fontSize = 26.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
                        Text("  / month", fontSize = 14.sp, color = AppColors.TextSub, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    Text("That's ${Fmt.money(monthly * 12)} a year. Cancel the ones you don't use.", fontSize = 13.sp, color = AppColors.TextSub)
                    Spacer(Modifier.height(6.dp))
                    subs.forEachIndexed { i, sub ->
                        if (i > 0) Separator(58.dp)
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            BrandAvatar(sub.merchant.name, sub.merchant.color, sub.merchant.category, 42.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(sub.merchant.name, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                                Text("${sub.bankShort} · last paid ${Fmt.dayShort(sub.lastDate)}", fontSize = 12.sp, color = AppColors.TextSub)
                            }
                            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                                Text(Fmt.money(sub.monthly), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 15.sp)
                                Text(Fmt.money(sub.monthly * 12) + "/yr", fontSize = 12.sp, color = AppColors.TextSub)
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionCard("Later") {
                if (later.isEmpty()) EmptyNote("No other auto-debits detected yet.")
                later.forEach { UpcomingRow(it) { vm.speakUpcoming(it) } }
            }
        }
        item {
            SectionCard("AutoPay history") {
                if (history.isEmpty()) EmptyNote("No auto-debit / mandate payments found in SMS.")
                history.take(60).forEachIndexed { i, t ->
                    if (i > 0) Separator()
                    TxnRow(t) { onTxn(t) }
                }
            }
        }
    }
}
