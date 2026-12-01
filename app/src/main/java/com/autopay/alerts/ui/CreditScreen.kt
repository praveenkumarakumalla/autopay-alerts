package com.autopay.alerts.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.data.Bureau
import com.autopay.alerts.data.Bureaus
import com.autopay.alerts.data.CreditProviders
import com.autopay.alerts.data.ScanResult
import com.autopay.alerts.data.ScoreEntry
import com.autopay.alerts.data.ScoreStore
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.sin

private fun scoreColor(s: Int): Color = when {
    s >= 750 -> Color(0xFF16A34A)
    s >= 700 -> Color(0xFF65A30D)
    s >= 650 -> Color(0xFFF59E0B)
    s >= 550 -> Color(0xFFEA580C)
    else -> Color(0xFFE11D48)
}

private fun scoreLabel(s: Int): String = when {
    s >= 750 -> "Excellent"
    s >= 700 -> "Good"
    s >= 650 -> "Fair"
    s >= 550 -> "Needs work"
    else -> "Poor"
}

@Composable
fun CreditScreen(r: ScanResult) {
    val ctx = LocalContext.current
    val store = remember { ScoreStore(ctx) }
    var scores by remember { mutableStateOf(store.load()) }
    var showAdd by remember { mutableStateOf<Bureau?>(null) }
    val latest = scores.lastOrNull()
    val h = r.credit
    val year = LocalDate.now().year

    fun open(b: Bureau) {
        store.markOpened(b.code)
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(b.freeReportUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Gauge hero
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(AppColors.headerBrush).padding(18.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("Your credit score", color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    ScoreGauge(latest?.score, Modifier.fillMaxWidth().height(150.dp))
                    if (latest != null) {
                        Text(
                            "${scoreLabel(latest.score)} · ${Bureaus.byCode(latest.bureau)?.short ?: latest.bureau} · ${Fmt.date(latest.date)}",
                            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        )
                    } else {
                        Text(
                            "Get your free report below, then tap \"Save my score\" to track it here.",
                            color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        item {
            SectionCard("Get your FREE credit report") {
                Text(
                    "RBI rule: every credit bureau must give you 1 free full credit report with score each calendar year. " +
                        "That's 4 free reports a year. Use one every 3 months to keep a check.",
                    fontSize = 13.sp, color = AppColors.TextSub,
                )
                Spacer(Modifier.height(10.dp))
                Bureaus.all.forEach { b ->
                    val opened = store.lastOpened(b.code)
                    val usedThisYear = opened > 0 && Instant.ofEpochMilli(opened).atZone(ZoneId.systemDefault()).year == year
                    BureauRow(b, usedThisYear, onOpen = { open(b) }, onSave = { showAdd = b })
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFEDE9FF)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Info, null, tint = AppColors.Brand, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Opens the bureau's official site. Enter your name, mobile & PAN there and verify with OTP. " +
                            "AutoPay Alerts never sees your PAN or OTP.",
                        fontSize = 12.sp, color = AppColors.BrandDark,
                    )
                }
                if (CreditProviders.api == null) {
                    Spacer(Modifier.height(6.dp))
                    Text("One-tap in-app fetch: coming soon", fontSize = 12.sp, color = AppColors.TextSub, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            SectionCard("Credit health from your SMS") {
                val issues = h.lateFeeMsgs + h.bounceMsgs + h.overdueMsgs
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (issues == 0) AppColors.CreditBg else AppColors.WarnBg).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (issues == 0) Icons.Filled.VerifiedUser else Icons.Filled.Warning, null,
                        tint = if (issues == 0) AppColors.Credit else Color(0xFFB45309),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (issues == 0) "No late fees, bounces or overdue alerts found. Great for your score!"
                        else "$issues warning signs found that can lower your score.",
                        fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        color = if (issues == 0) Color(0xFF166534) else Color(0xFF92400E),
                    )
                }
                Spacer(Modifier.height(10.dp))
                HealthLine(Icons.Filled.CreditCard, "Credit cards seen", h.creditCards.size.toString(), h.creditCards.take(3).joinToString(", ").ifEmpty { "None found" })
                HealthLine(Icons.Filled.RequestQuote, "EMIs paid (90 days)", h.emiCount90d.toString(), if (h.emiAmount90d > 0) Fmt.money(h.emiAmount90d) else "—")
                HealthLine(Icons.Filled.Receipt, "Card bills due (35 days)", h.cardBillsDue.toString(), "Pay full amount before due date")
                HealthLine(Icons.Filled.MoneyOff, "Late fee charges", h.lateFeeMsgs.toString(), if (h.lateFeeMsgs > 0) "Hurts score" else "Good", bad = h.lateFeeMsgs > 0)
                HealthLine(Icons.Filled.SyncProblem, "Bounced / NACH returned", h.bounceMsgs.toString(), if (h.bounceMsgs > 0) "Hurts score" else "Good", bad = h.bounceMsgs > 0)
                HealthLine(Icons.Filled.EventBusy, "Overdue reminders", h.overdueMsgs.toString(), if (h.overdueMsgs > 0) "Clear dues quickly" else "Good", bad = h.overdueMsgs > 0)
                HealthLine(Icons.Filled.ManageSearch, "Loan / card applications", h.loanEnquiries.toString(), if (h.loanEnquiries > 3) "Too many enquiries" else "OK", bad = h.loanEnquiries > 3)
                if (h.recentFlags.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Recent warnings", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    h.recentFlags.take(5).forEach { (d, t) ->
                        Text("• $t — ${Fmt.date(d)}", fontSize = 12.sp, color = Color(0xFFB45309))
                    }
                }
            }
        }

        item {
            SectionCard("Tips to improve your score") {
                listOf(
                    "Pay credit card bills & EMIs on or before the due date. Set AutoPay.",
                    "Keep card usage below 30% of the credit limit.",
                    "Don't apply for many loans / cards in a short time.",
                    "Keep old credit cards open; long history helps.",
                    "Check reports for errors and raise a dispute with the bureau.",
                ).forEach {
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Icon(Icons.Filled.CheckCircle, null, tint = AppColors.Credit, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(it, fontSize = 13.sp)
                    }
                }
            }
        }

        if (scores.isNotEmpty()) item {
            SectionCard("Score history") {
                ScoreHistory(scores, Modifier.fillMaxWidth().height(120.dp))
                Spacer(Modifier.height(8.dp))
                scores.asReversed().take(10).forEach { e ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(scoreColor(e.score)))
                        Spacer(Modifier.width(8.dp))
                        Text("${e.score}", fontWeight = FontWeight.ExtraBold, color = scoreColor(e.score), modifier = Modifier.width(48.dp))
                        Text(Bureaus.byCode(e.bureau)?.short ?: e.bureau, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(Fmt.date(e.date), fontSize = 12.sp, color = AppColors.TextSub)
                        IconButton(onClick = { store.remove(e); scores = store.load() }) {
                            Icon(Icons.Filled.DeleteOutline, "Remove", tint = AppColors.TextSub, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    showAdd?.let { b ->
        AddScoreDialog(b, onDismiss = { showAdd = null }) { s ->
            store.add(ScoreEntry(b.code, s, System.currentTimeMillis()))
            scores = store.load()
            showAdd = null
        }
    }
}

@Composable
private fun BureauRow(b: Bureau, usedThisYear: Boolean, onOpen: () -> Unit, onSave: () -> Unit) {
    val c = Color(b.color)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = c.copy(alpha = 0.07f)),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
                Text(b.short.take(2).uppercase(), color = Color.White, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(b.name, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text(b.note, fontSize = 12.sp, color = AppColors.TextSub)
                if (usedThisYear) Text("Opened this year", fontSize = 11.sp, color = c, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Button(onClick = onOpen, colors = ButtonDefaults.buttonColors(containerColor = c), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                    Text("Get free", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Save my score", fontSize = 11.sp, color = c, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onSave() }.padding(4.dp),
                )
            }
        }
    }
}

@Composable
private fun HealthLine(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, sub: String, bad: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (bad) AppColors.Debit else AppColors.Brand, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(sub, fontSize = 11.sp, color = if (bad) AppColors.Debit else AppColors.TextSub, maxLines = 1)
        }
        Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = if (bad) AppColors.Debit else AppColors.TextMain)
    }
}

@Composable
private fun AddScoreDialog(b: Bureau, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var text by remember { mutableStateOf("") }
    val v = text.toIntOrNull()
    val valid = v != null && v in 300..900
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save ${b.short} score", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column {
                Text("Enter the score shown in your ${b.name} report (300–900).", fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { t -> text = t.filter { it.isDigit() }.take(3) },
                    label = { Text("Score") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = text.isNotEmpty() && !valid,
                )
            }
        },
        confirmButton = { Button(onClick = { v?.let(onSave) }, enabled = valid) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        containerColor = Color.White,
    )
}

@Composable
private fun ScoreGauge(score: Int?, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 18.dp.toPx()
            val d = minOf(size.width, size.height * 2f) - stroke
            val topLeft = Offset((size.width - d) / 2f, size.height - d / 2f - stroke / 2f)
            drawArc(
                brush = Brush.sweepGradient(
                    0.5f to Color(0xFFE11D48), 0.65f to Color(0xFFF59E0B), 0.8f to Color(0xFF84CC16), 1f to Color(0xFF16A34A),
                    center = Offset(size.width / 2f, topLeft.y + d / 2f),
                ),
                startAngle = 180f, sweepAngle = 180f, useCenter = false,
                topLeft = topLeft, size = Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round),
            )
            if (score != null) {
                val frac = ((score - 300f) / 600f).coerceIn(0f, 1f)
                val ang = Math.toRadians((180.0 + 180.0 * frac))
                val cx = size.width / 2f
                val cy = topLeft.y + d / 2f
                val rr = d / 2f
                drawCircle(Color.White, radius = stroke * 0.7f, center = Offset(cx + (rr * cos(ang)).toFloat(), cy + (rr * sin(ang)).toFloat()))
                drawCircle(scoreColor(score), radius = stroke * 0.45f, center = Offset(cx + (rr * cos(ang)).toFloat(), cy + (rr * sin(ang)).toFloat()))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 4.dp)) {
            Text(score?.toString() ?: "—", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
            Text("300 ─────── 900", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ScoreHistory(scores: List<ScoreEntry>, modifier: Modifier) {
    Canvas(modifier) {
        if (scores.isEmpty()) return@Canvas
        val minS = (scores.minOf { it.score } - 30).coerceAtLeast(300)
        val maxS = (scores.maxOf { it.score } + 30).coerceAtMost(900)
        val range = (maxS - minS).coerceAtLeast(1)
        val n = scores.size
        val pts = scores.mapIndexed { i, e ->
            val x = if (n == 1) size.width / 2f else size.width * i / (n - 1)
            val y = size.height - (e.score - minS).toFloat() / range * size.height
            Offset(x, y)
        }
        for (i in 0 until pts.size - 1) drawLine(AppColors.Brand, pts[i], pts[i + 1], 5f, cap = StrokeCap.Round)
        pts.forEachIndexed { i, p ->
            drawCircle(Color.White, 9f, p)
            drawCircle(scoreColor(scores[i].score), 6f, p)
        }
    }
}
