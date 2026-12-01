package com.autopay.alerts.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.data.BankRegistry
import com.autopay.alerts.data.ScanProgress

@Composable
fun ScanningView(p: ScanProgress?) {
    val prog = p ?: ScanProgress()
    val inf = rememberInfiniteTransition(label = "scan")
    val sweep by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "sweep")
    val pulse by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearOutSlowInEasing)), label = "pulse")
    val bob by inf.animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "bob")

    val scanned by animateIntAsState(prog.scanned, tween(350), label = "s")
    val bankSms by animateIntAsState(prog.bankSms, tween(350), label = "b")
    val txns by animateIntAsState(prog.txns, tween(350), label = "t")
    val auto by animateIntAsState(prog.autoDebits, tween(350), label = "a")
    val fraud by animateIntAsState(prog.fraud, tween(350), label = "f")
    val fraction by animateFloatAsState(
        if (prog.total > 0) prog.scanned.toFloat() / prog.total else 0f, tween(400), label = "p",
    )

    Column(
        Modifier.fillMaxSize().background(AppColors.headerBrush).padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(10.dp))
        // Radar
        Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                for (i in 0..2) {
                    val f = ((pulse + i / 3f) % 1f)
                    drawCircle(Color.White.copy(alpha = (1f - f) * 0.35f), radius = r * (0.35f + 0.65f * f), style = Stroke(2.dp.toPx()))
                }
                drawCircle(Color.White.copy(alpha = 0.08f), radius = r * 0.62f)
            }
            Canvas(Modifier.fillMaxSize().rotate(sweep)) {
                val r = size.minDimension / 2f
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.45f))),
                    startAngle = 270f, sweepAngle = 90f, useCenter = true,
                    topLeft = Offset(center.x - r * 0.9f, center.y - r * 0.9f),
                    size = androidx.compose.ui.geometry.Size(r * 1.8f, r * 1.8f),
                )
            }
            Box(
                Modifier.size(84.dp).scale(bob).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Sms, null, tint = AppColors.Brand, modifier = Modifier.size(42.dp)) }
        }
        Spacer(Modifier.height(14.dp))
        Text("Scanning your messages", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Text("Finding banks, transactions & auto-debits…", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        Text(
            "%,d".format(scanned) + if (prog.total > 0) " / " + "%,d".format(prog.total) + " SMS" else " SMS",
            color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold,
        )
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.2f))) {
            Box(
                Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(0xFFFFC531), Color.White))),
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ScanStat(Icons.Filled.AccountBalance, "Bank SMS", bankSms, Modifier.weight(1f))
            ScanStat(Icons.Filled.SwapVert, "Transactions", txns, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ScanStat(Icons.Filled.EventRepeat, "Auto-debits", auto, Modifier.weight(1f))
            ScanStat(Icons.Filled.GppMaybe, "Suspicious", fraud, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        if (prog.banks.isNotEmpty()) {
            Text("Banks found", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, modifier = Modifier.align(Alignment.Start))
            Spacer(Modifier.height(6.dp))
            LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(prog.banks, key = { it }) { b ->
                    var shown by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { shown = true }
                    AnimatedVisibility(shown, enter = scaleIn() + fadeIn()) {
                        val color = BankColor.of(b)
                        Text(
                            b, color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        // live message ticker
        AnimatedContent(
            targetState = prog.lastSender to prog.lastPreview,
            transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) },
            label = "ticker",
        ) { (sender, preview) ->
            if (sender.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.14f)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.MarkEmailRead, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(sender, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                        Text(preview.replace('\n', ' '), color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else Spacer(Modifier.height(1.dp))
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text("Processed on your phone only", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ScanStat(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: Int, modifier: Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.16f)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text("%,d".format(value), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
        }
    }
}

object BankColor {
    fun of(short: String): Color {
        val codes = listOf("HDFC", "SBI", "ICICI", "AXIS", "KOTAK", "UNION", "BOB", "IOB", "FEDERAL", "PNB", "CANARA", "BOI", "MOBIKWIK", "PAYTM")
        val b = codes.firstNotNullOfOrNull { c -> BankRegistry.byCode(c)?.takeIf { it.short == short } }
        return b?.let { Color(it.color) } ?: AppColors.Brand
    }
}
