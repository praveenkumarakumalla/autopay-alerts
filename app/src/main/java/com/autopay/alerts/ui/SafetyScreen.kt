package com.autopay.alerts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.MainViewModel
import com.autopay.alerts.data.FraudAlert
import com.autopay.alerts.data.ScanResult

@Composable
fun SafetyScreen(r: ScanResult, vm: MainViewModel) {
    val high = r.fraud.count { it.level == "HIGH" }
    val med = r.fraud.count { it.level == "MEDIUM" }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(if (r.fraud.isEmpty()) AppColors.creditBrush else AppColors.upcomingBrush)
                    .padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (r.fraud.isEmpty()) Icons.Filled.VerifiedUser else Icons.Filled.GppMaybe, null,
                        tint = Color.White, modifier = Modifier.size(40.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            if (r.fraud.isEmpty()) "You're safe" else "${r.fraud.size} suspicious messages",
                            color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp,
                        )
                        Text(
                            if (r.fraud.isEmpty()) "No scam links, fake challans or KYC frauds found in the last 120 days."
                            else "$high high risk · $med medium risk · last 120 days",
                            color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp,
                        )
                    }
                }
            }
        }
        item {
            SectionCard("Stay safe") {
                listOf(
                    "Banks never ask for OTP, PIN, CVV or KYC through SMS links.",
                    "Check challans only on echallan.parivahan.gov.in.",
                    "Never install apps (APK / AnyDesk) sent in messages.",
                    "Report fraud: call 1930 or cybercrime.gov.in",
                ).forEach {
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Icon(Icons.Filled.CheckCircle, null, tint = AppColors.Credit, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(it, fontSize = 13.sp)
                    }
                }
            }
        }
        items(r.fraud, key = { it.id }) { f -> FraudCard(f) { vm.dismissFraud(f.id) } }
    }
}

@Composable
private fun FraudCard(f: FraudAlert, onDismiss: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val (fg, bg) = when (f.level) {
        "HIGH" -> AppColors.Debit to AppColors.DebitBg
        "MEDIUM" -> Color(0xFFB45309) to AppColors.WarnBg
        else -> AppColors.Brand to Color(0xFFEDE9FF)
    }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Warning, null, tint = fg, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(f.sender, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(Fmt.dateTime(f.date), fontSize = 11.sp, color = AppColors.TextSub)
                }
                Pill("${f.level} RISK", fg, bg)
            }
            Spacer(Modifier.height(8.dp))
            Text(f.body, fontSize = 13.sp, maxLines = if (expanded) 30 else 3, color = AppColors.TextMain)
            if (f.links.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                f.links.take(3).forEach {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LinkOff, null, tint = AppColors.Debit, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(it, fontSize = 12.sp, color = AppColors.Debit, fontFamily = FontFamily.Monospace, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(f.reasons.joinToString("  •  "), fontSize = 12.sp, color = fg, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row {
                Text("Don't click links in this message.", fontSize = 11.sp, color = AppColors.TextSub, modifier = Modifier.weight(1f).align(Alignment.CenterVertically))
                TextButton(onClick = onDismiss) { Text("Mark safe") }
            }
        }
    }
}
