package com.autopay.alerts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
    val list = remember(r, selected) { if (selected == null) r.txns else r.txns.filter { it.bank.code == selected } }
    val bank = banks.firstOrNull { it.code == selected }
    val accent = bank?.let { Color(it.color) } ?: AppColors.Brand
    val month = YearMonth.now()
    val mTx = list.filter { monthOf(it.date) == month }
    val inM = mTx.filter { it.type == TxnType.CREDIT }.sumOf { it.amount }
    val outM = mTx.filter { it.type == TxnType.DEBIT }.sumOf { it.amount }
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
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.7f))))
                        .padding(18.dp),
                ) {
                    Column {
                        Text(bank?.name ?: "All banks & wallets", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("${list.size} transactions scanned", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                        Spacer(Modifier.height(12.dp))
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text("In this month", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                                Text("+ " + Fmt.money(inM), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                            }
                            Column(Modifier.weight(1f)) {
                                Text("Out this month", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                                Text("− " + Fmt.money(outM), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                            }
                        }
                        if (lastBal != null && bank != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Last known balance: " + Fmt.money(lastBal.balance ?: 0.0) + " (" + Fmt.date(lastBal.date) + ")",
                                color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp,
                            )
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
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White).padding(horizontal = 14.dp)) {
                    TxnRow(t) { onTxn(t) }
                }
            }
        }
    }
}


@Composable
private fun BankChip(label: String, count: Int, code: String?, color: Long?, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) AppColors.TextMain else Color.White
    val fg = if (selected) Color.White else AppColors.TextMain
    Row(
        Modifier.height(40.dp).clip(RoundedCornerShape(50)).background(bg).iosPress(onClick).padding(start = if (code != null) 5.dp else 14.dp, end = 14.dp),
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
