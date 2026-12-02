package com.autopay.alerts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.data.ScanResult
import com.autopay.alerts.data.Txn
import com.autopay.alerts.data.TxnType
import java.time.YearMonth

@Composable
fun BanksScreen(r: ScanResult, selected: String?, onSelect: (String?) -> Unit, onTxn: (Txn) -> Unit) {
    val banks = r.banks
    val selIndex = if (selected == null) 0 else (banks.indexOfFirst { it.code == selected } + 1).coerceAtLeast(0)
    var query by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var flow by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) } // 0 all, 1 in, 2 out
    val bankList = remember(r, selected) { if (selected == null) r.txns else r.txns.filter { it.bank.code == selected } }
    val list = remember(bankList, query, flow) {
        val q = query.trim().lowercase()
        bankList.filter { t ->
            (flow == 0 || (flow == 1 && t.type == TxnType.CREDIT) || (flow == 2 && t.type == TxnType.DEBIT)) &&
                (q.isEmpty() || t.merchant.name.lowercase().contains(q) || (t.counterparty?.lowercase()?.contains(q) == true) ||
                    t.merchant.category.lowercase().contains(q) || t.bank.name.lowercase().contains(q) ||
                    (t.viaApp?.lowercase()?.contains(q) == true) || Fmt.money(t.amount).replace(",", "").contains(q.replace(",", "")) ||
                    t.amount.toLong().toString() == q)
        }
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val bank = banks.firstOrNull { it.code == selected }
    val accent = bank?.let { Color(it.color) } ?: AppColors.Brand
    val month = YearMonth.now()
    val mTx = list.filter { monthOf(it.date) == month }
    val inM = mTx.filter { it.isIncome }.sumOf { it.amount }
    val outM = mTx.filter { it.isSpend }.sumOf { it.amount }
    val accounts = remember(list) {
        list.mapNotNull { t -> t.account?.let { (t.bank.short + " " + it) } }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(6)
    }
    val lastBal = list.firstOrNull { it.balance != null }

    Column(Modifier.fillMaxSize()) {
        // iOS-style capsule filter chips with bank logos
        androidx.compose.foundation.lazy.LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { BankChip("All", r.txns.size, null, null, selIndex == 0) { onSelect(null) } }
            items(banks, key = { it.code }) { b ->
                BankChip(b.short, r.txns.count { it.bank.code == b.code }, b.code, b.color, selected == b.code) { onSelect(b.code) }
            }
        }
        // iOS search field + segmented control + export
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).height(42.dp).raised(RoundedCornerShape(14.dp), 5.dp).clip(RoundedCornerShape(14.dp)).background(Color.White).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(androidx.compose.material.icons.Icons.Filled.Search, null, tint = AppColors.TextSub, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Search name, app, amount", color = AppColors.TextSub, fontSize = 15.sp)
                    androidx.compose.foundation.text.BasicTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, fontFamily = Inter, fontWeight = FontWeight.SemiBold, color = AppColors.TextMain),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        androidx.compose.material.icons.Icons.Filled.Cancel, "Clear", tint = AppColors.Tertiary,
                        modifier = Modifier.size(18.dp).clip(RoundedCornerShape(50)).iosPress { query = "" },
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(42.dp).raised(RoundedCornerShape(14.dp), 5.dp).clip(RoundedCornerShape(14.dp)).background(Color.White).iosPress {
                    try { com.autopay.alerts.Exporter.shareCsv(ctx, list) } catch (_: Exception) {}
                },
                contentAlignment = Alignment.Center,
            ) { Icon(androidx.compose.material.icons.Icons.Filled.IosShare, "Export", tint = AppColors.Blue, modifier = Modifier.size(20.dp)) }
        }
        SegmentedControl(listOf("All", "Money in", "Money out"), flow, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) { flow = it }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Column(Modifier.fillMaxWidth().raised(RoundedCornerShape(20.dp), 12.dp).clip(RoundedCornerShape(20.dp)).background(Color.White).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (bank != null) BankLogo(bank.code, bank.color, 44.dp) else BubbleIcon(androidx.compose.material.icons.Icons.Filled.AccountBalance, AppColors.Blue, 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(bank?.name ?: "All banks & wallets", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                            Text(
                                "${list.size} transactions" + if (lastBal != null && bank != null) " · bal " + Fmt.money(lastBal.balance ?: 0.0) else "",
                                color = AppColors.TextSub, fontSize = 13.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row {
                        Column(Modifier.weight(1f)) {
                            Text("In this month", color = AppColors.TextSub, fontSize = 12.sp)
                            Text("+" + Fmt.money(inM), color = AppColors.Credit, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Out this month", color = AppColors.TextSub, fontSize = 12.sp)
                            Text("−" + Fmt.money(outM), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        }
                    }
                }
            }
            if (accounts.isNotEmpty()) item {
                SectionCard("Accounts & cards") {
                    accounts.forEach { (acc, n) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(acc, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Pill("$n txns", accent, accent.copy(alpha = 0.12f))
                        }
                    }
                }
            }
            if (list.isEmpty()) item { EmptyNote("No transactions for this bank.") }
            items(list.take(400), key = { it.id }) { t ->
                Box(Modifier.fillMaxWidth().raised(RoundedCornerShape(16.dp), 5.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(horizontal = 14.dp)) {
                    TxnRow(t) { onTxn(t) }
                }
            }
        }
    }
}


@Composable
private fun BankChip(label: String, count: Int, code: String?, color: Long?, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) AppColors.Blue else Color.White
    val fg = if (selected) Color.White else AppColors.TextMain
    Row(
        Modifier.padding(vertical = 4.dp).height(40.dp).raised(RoundedCornerShape(50), if (selected) 8.dp else 4.dp).clip(RoundedCornerShape(50)).background(bg).iosPress(onClick).padding(start = if (code != null) 5.dp else 14.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (code != null && color != null) {
            BankLogo(code, color, 30.dp)
            Spacer(Modifier.width(7.dp))
        }
        Text(label, color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.width(5.dp))
        Text("$count", color = if (selected) Color.White.copy(alpha = 0.7f) else AppColors.TextSub, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}
