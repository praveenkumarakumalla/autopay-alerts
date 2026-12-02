package com.autopay.alerts.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.data.MerchantRegistry
import com.autopay.alerts.data.ScanResult
import com.autopay.alerts.data.Txn
import com.autopay.alerts.data.TxnType
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val categoryColors = mapOf(
    "Entertainment" to Color(0xFFE50914), "Food" to Color(0xFFFC8019), "Shopping" to Color(0xFF2874F0),
    "Travel" to Color(0xFF111111), "Bills" to Color(0xFFFFA000), "Recharge" to Color(0xFFE40000),
    "Wallet" to Color(0xFF5F259F), "Finance" to Color(0xFF1C1C1C), "Investment" to Color(0xFF00B386),
    "Loan" to Color(0xFF6D4C41), "Insurance" to Color(0xFF00897B), "Transfer" to Color(0xFF5B3DF5),
    "Fuel" to Color(0xFFFF6F00), "Grocery" to Color(0xFF84C225), "ATM" to Color(0xFF455A64),
    "Other" to Color(0xFF9E9E9E),
)

@Composable
fun InsightsScreen(r: ScanResult, onTxn: (Txn) -> Unit) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val oldest = remember(r) { r.txns.minOfOrNull { it.date }?.let { monthOf(it) } ?: YearMonth.now() }
    val mTx = remember(r, month) { r.txns.filter { monthOf(it.date) == month } }
    val credits = remember(mTx) { mTx.filter { it.type == TxnType.CREDIT } }
    val debits = remember(mTx) { mTx.filter { it.type == TxnType.DEBIT } }
    val inSum = remember(mTx) { credits.sumOf { it.amount } }
    val outSum = remember(mTx) { debits.sumOf { it.amount } }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { month = month.minusMonths(1) }, enabled = month.isAfter(oldest)) {
                    Icon(Icons.Filled.ChevronLeft, "Previous month")
                }
                Text(
                    month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.year,
                    fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                IconButton(onClick = { month = month.plusMonths(1) }, enabled = month.isBefore(YearMonth.now())) {
                    Icon(Icons.Filled.ChevronRight, "Next month")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Credited", Fmt.moneyShort(inSum), AppColors.creditBrush, Icons.Filled.CallReceived, Modifier.weight(1f))
                StatTile("Debited", Fmt.moneyShort(outSum), AppColors.debitBrush, Icons.Filled.CallMade, Modifier.weight(1f))
                StatTile("Count", "${mTx.size}", androidx.compose.ui.graphics.Brush.linearGradient(listOf(AppColors.BrandDark, AppColors.Brand)), Icons.Filled.Receipt, Modifier.weight(1f))
            }
        }
        item {
            SectionCard("Day-wise money flow") {
                val days = month.lengthOfMonth()
                val c = FloatArray(days); val d = FloatArray(days)
                mTx.forEach {
                    val day = java.time.Instant.ofEpochMilli(it.date).atZone(java.time.ZoneId.systemDefault()).dayOfMonth - 1
                    if (it.type == TxnType.CREDIT) c[day] += it.amount.toFloat() else d[day] += it.amount.toFloat()
                }
                PairBars(c.toList(), d.toList(), (1..days).map { if (it == 1 || it % 5 == 0) "$it" else "" })
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Legend(AppColors.Credit, "Credit")
                    Legend(AppColors.Debit, "Debit")
                }
                val busiest = remember(mTx) { mTx.groupBy { Fmt.dayShort(it.date) }.maxByOrNull { e -> e.value.sumOf { it.amount } } }
                busiest?.let {
                    Spacer(Modifier.height(8.dp))
                    Text("Busiest day: ${it.key} · ${it.value.size} txns · ${Fmt.money(it.value.sumOf { t -> t.amount })}", fontSize = 12.sp, color = AppColors.TextSub)
                }
            }
        }
        item {
            SectionCard("Spending by category") {
                val cats = remember(mTx) { debits.groupBy { it.merchant.category }.mapValues { e -> e.value.sumOf { it.amount } }
                    .entries.sortedByDescending { it.value } }
                if (cats.isEmpty()) EmptyNote("No spends this month.") else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(130.dp), contentAlignment = Alignment.Center) {
                            Donut(cats.map { (categoryColors[it.key] ?: Color.Gray) to it.value.toFloat() }, Modifier.fillMaxSize())
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Spent", fontSize = 11.sp, color = AppColors.TextSub)
                                Text(Fmt.moneyShort(outSum), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            cats.take(6).forEach { (cat, v) ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Legend(categoryColors[cat] ?: Color.Gray, cat)
                                    Spacer(Modifier.weight(1f))
                                    Text(Fmt.moneyShort(v), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionCard("Where your money went (apps & merchants)") {
                val top = remember(mTx) { debits.groupBy { it.merchant.key }.values.map { l -> l.first() to l.sumOf { it.amount } to l.size }
                    .sortedByDescending { it.first.second }.take(10) }
                val max = top.maxOfOrNull { it.first.second } ?: 1.0
                if (top.isEmpty()) EmptyNote("No spends this month.")
                top.forEach { (pair, n) ->
                    val (t, sum) = pair
                    BarLine(t.merchant.name, t.merchant.color, t.merchant.category, "$n txns", sum, (sum / max).toFloat(), AppColors.Debit)
                }
            }
        }
        item {
            SectionCard("Who sent you money") {
                val top = remember(mTx) { credits.groupBy { it.counterparty ?: it.merchant.name }.entries
                    .map { e -> e.key to e.value }.sortedByDescending { p -> p.second.sumOf { it.amount } }.take(8) }
                val max = top.maxOfOrNull { p -> p.second.sumOf { it.amount } } ?: 1.0
                if (top.isEmpty()) EmptyNote("No credits this month.")
                top.forEach { (name, l) ->
                    val sum = l.sumOf { it.amount }
                    val via = l.firstNotNullOfOrNull { it.viaApp }
                    BarLine(name, MerchantRegistry.colorFor(name), "Transfer", listOfNotNull("${l.size} txns", via).joinToString(" · "), sum, (sum / max).toFloat(), AppColors.Credit)
                }
            }
        }
        item {
            SectionCard("By bank") {
                val byBank = remember(mTx) { mTx.groupBy { it.bank.code }.values.sortedByDescending { l -> l.sumOf { it.amount } } }
                if (byBank.isEmpty()) EmptyNote("No transactions this month.")
                val max = byBank.maxOfOrNull { l -> maxOf(l.filter { it.type == TxnType.CREDIT }.sumOf { it.amount }, l.filter { it.type == TxnType.DEBIT }.sumOf { it.amount }) } ?: 1.0
                byBank.forEach { l ->
                    val b = l.first().bank
                    val ci = l.filter { it.type == TxnType.CREDIT }.sumOf { it.amount }
                    val de = l.filter { it.type == TxnType.DEBIT }.sumOf { it.amount }
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BankBadge(b.short, b.color)
                            Spacer(Modifier.width(8.dp))
                            Text(b.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${l.size} txns", fontSize = 12.sp, color = AppColors.TextSub)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProgressBar((ci / max).toFloat(), AppColors.Credit, Modifier.weight(1f))
                            Text("  +" + Fmt.moneyShort(ci), fontSize = 12.sp, color = AppColors.Credit, modifier = Modifier.width(78.dp))
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProgressBar((de / max).toFloat(), AppColors.Debit, Modifier.weight(1f))
                            Text("  −" + Fmt.moneyShort(de), fontSize = 12.sp, color = AppColors.Debit, modifier = Modifier.width(78.dp))
                        }
                    }
                }
            }
        }
        item {
            SectionCard("By account / card") {
                val byAcc = remember(mTx) { mTx.filter { it.account != null }.groupBy { it.bank.short + " · " + it.account }.entries.sortedByDescending { it.value.size } }
                if (byAcc.isEmpty()) EmptyNote("No account numbers found in this month's SMS.")
                byAcc.take(10).forEach { (acc, l) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CreditCard, null, tint = Color(l.first().bank.color), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(acc, modifier = Modifier.weight(1f), fontSize = 14.sp)
                        Text("+" + Fmt.moneyShort(l.filter { it.type == TxnType.CREDIT }.sumOf { it.amount }), color = AppColors.Credit, fontSize = 12.sp)
                        Spacer(Modifier.width(10.dp))
                        Text("−" + Fmt.moneyShort(l.filter { it.type == TxnType.DEBIT }.sumOf { it.amount }), color = AppColors.Debit, fontSize = 12.sp)
                    }
                }
            }
        }
        item {
            SectionCard("Last 6 months") {
                val months = (5 downTo 0).map { YearMonth.now().minusMonths(it.toLong()) }
                val c = remember(r) { months.map { m -> r.txns.filter { it.type == TxnType.CREDIT && monthOf(it.date) == m }.sumOf { it.amount }.toFloat() } }
                val d = remember(r) { months.map { m -> r.txns.filter { it.type == TxnType.DEBIT && monthOf(it.date) == m }.sumOf { it.amount }.toFloat() } }
                PairBars(c, d, months.map { it.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) })
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Legend(AppColors.Credit, "Credit")
                    Legend(AppColors.Debit, "Debit")
                }
            }
        }
        item {
            Text(
                "All transactions in ${month.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}",
                fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, modifier = Modifier.padding(start = 6.dp, top = 4.dp),
            )
            if (mTx.isEmpty()) EmptyNote("Nothing here.")
        }
        items(mTx.take(300), key = { it.id }) { t ->
            Box(
                Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                    .background(Color.White).padding(horizontal = 8.dp),
            ) { TxnRow(t) { onTxn(t) } }
        }
    }
}

@Composable
private fun BarLine(name: String, color: Long, category: String, sub: String, sum: Double, fraction: Float, barColor: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        BrandAvatar(name, color, category, 46.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(Fmt.money(sum), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = barColor)
            }
            Spacer(Modifier.height(4.dp))
            ProgressBar(fraction, Color(color), height = 6.dp)
            Spacer(Modifier.height(2.dp))
            Text(sub, fontSize = 11.sp, color = AppColors.TextSub)
        }
    }
}
