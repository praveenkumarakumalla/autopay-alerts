package com.autopay.alerts.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autopay.alerts.data.ScanProgress
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Cyan = Color(0xFF5EE7FF)
private val Violet = Color(0xFF8B5CF6)
private val Pinkish = Color(0xFFFF5CA8)
private val Mint = Color(0xFF34D399)

/** Pre-computed particles: angle, speed, phase, size, colour index. */
private data class Particle(val angle: Float, val speed: Float, val phase: Float, val size: Float, val c: Int)

private val particles = List(46) { i ->
    val r = java.util.Random(i * 7919L)
    Particle(r.nextFloat() * 360f, 0.6f + r.nextFloat() * 0.8f, r.nextFloat(), 1.6f + r.nextFloat() * 2.6f, i % 3)
}

@Composable
fun ScanningView(p: ScanProgress?) {
    val prog = p ?: ScanProgress()
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current

    // ---- time bases ----
    val inf = rememberInfiniteTransition(label = "scan")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "t")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "spin")
    val flow by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "flow")
    val breathe by inf.animateFloat(0.94f, 1.06f, infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe")
    val orbit by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(16000, easing = LinearEasing)), label = "orbit")

    val target = if (prog.done) 1f else if (prog.total > 0) prog.scanned.toFloat() / prog.total else 0.04f
    val fraction by animateFloatAsState(target, tween(600, easing = FastOutSlowInEasing), label = "frac")
    val doneAnim by animateFloatAsState(if (prog.done) 1f else 0f, tween(900, easing = FastOutSlowInEasing), label = "done")
    val burst = remember { Animatable(0f) }

    val scanned by animateIntAsState(prog.scanned, tween(500), label = "s")
    val txns by animateIntAsState(prog.txns, tween(500), label = "tx")
    val auto by animateIntAsState(prog.autoDebits, tween(500), label = "a")
    val fraud by animateIntAsState(prog.fraud, tween(500), label = "f")

    // ---- sounds & haptics ----
    LaunchedEffect(prog.bankCodes.size) { if (prog.bankCodes.isNotEmpty() && !prog.done) SoundFx.blip(ctx) }
    LaunchedEffect(prog.done) {
        if (prog.done) {
            SoundFx.chime(ctx)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            burst.snapTo(0f)
            burst.animateTo(1f, tween(1400, easing = LinearOutSlowInEasing))
        }
    }

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF070B1F), Color(0xFF140F3A), Color(0xFF250B36)))),
    ) {
        // ---- aurora blobs ----
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            fun blob(cx: Float, cy: Float, r: Float, c: Color) =
                drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.42f), Color.Transparent), center = Offset(cx, cy), radius = r), radius = r, center = Offset(cx, cy))
            val a = (t * 2 * PI).toFloat()
            blob(w * (0.25f + 0.12f * sin(a)), h * (0.22f + 0.06f * cos(a * 1.3f)), w * 0.75f, if (prog.done) Mint else Violet)
            blob(w * (0.82f + 0.10f * cos(a * 0.8f)), h * (0.45f + 0.08f * sin(a * 1.1f)), w * 0.65f, Pinkish)
            blob(w * (0.45f + 0.15f * sin(a * 0.6f + 1f)), h * (0.82f + 0.05f * cos(a)), w * 0.8f, Cyan.copy(alpha = 0.7f))
        }

        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(28.dp))
            Text(
                if (prog.done) "ALL SET" else "SYNCING",
                color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp,
            )
            Spacer(Modifier.height(18.dp))

            // ---- the orb ----
            Box(Modifier.size(290.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = center
                    val orbR = size.minDimension * 0.25f
                    val ringR = size.minDimension * 0.36f

                    // particles flying into the orb
                    if (!prog.done) particles.forEach { pt ->
                        val life = ((flow * pt.speed + pt.phase) % 1f)
                        val dist = ringR * 1.45f - (ringR * 1.45f - orbR) * life
                        val ang = Math.toRadians((pt.angle + life * 40f).toDouble())
                        val pos = Offset(c.x + (dist * cos(ang)).toFloat(), c.y + (dist * sin(ang)).toFloat())
                        val col = when (pt.c) { 0 -> Cyan; 1 -> Pinkish; else -> Color.White }
                        drawCircle(col.copy(alpha = (sin(life * PI).toFloat() * 0.9f)), radius = pt.size.dp.toPx() * (1f - life * 0.5f), center = pos)
                    }

                    // success burst rings
                    if (burst.value > 0f) for (k in 0..2) {
                        val bp = (burst.value - k * 0.15f).coerceIn(0f, 1f)
                        if (bp > 0f) drawCircle(
                            Mint.copy(alpha = (1f - bp) * 0.7f), radius = orbR + (size.minDimension * 0.42f) * bp,
                            center = c, style = Stroke(width = (6f * (1f - bp) + 1f).dp.toPx()),
                        )
                    }

                    // outer glow
                    drawCircle(
                        Brush.radialGradient(listOf((if (prog.done) Mint else Violet).copy(alpha = 0.55f), Color.Transparent), center = c, radius = ringR * 1.35f),
                        radius = ringR * 1.35f, center = c,
                    )

                    // progress track + gradient progress ring
                    val stroke = 9.dp.toPx()
                    val tl = Offset(c.x - ringR, c.y - ringR); val sz = Size(ringR * 2, ringR * 2)
                    drawArc(Color.White.copy(alpha = 0.10f), 0f, 360f, false, tl, sz, style = Stroke(stroke))
                    rotate(-90f, c) {
                        drawArc(
                            Brush.sweepGradient(listOf(Cyan, Violet, Pinkish, if (prog.done) Mint else Cyan), center = c),
                            0f, 360f * fraction, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                    }

                    // rotating comet ring
                    if (!prog.done) rotate(spin, c) {
                        val r2 = ringR - 18.dp.toPx()
                        drawArc(
                            Brush.sweepGradient(listOf(Color.Transparent, Color.Transparent, Cyan.copy(alpha = 0.9f)), center = c),
                            0f, 300f, false, Offset(c.x - r2, c.y - r2), Size(r2 * 2, r2 * 2),
                            style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
                        )
                        drawCircle(Color.White, radius = 3.5.dp.toPx(), center = Offset(c.x + r2 * cos(Math.toRadians(300.0)).toFloat(), c.y + r2 * sin(Math.toRadians(300.0)).toFloat()))
                    }

                    // the orb
                    val orbColor = androidx.compose.ui.graphics.lerp(Violet, Mint, doneAnim)
                    drawCircle(
                        Brush.radialGradient(
                            listOf(Color.White, androidx.compose.ui.graphics.lerp(Cyan, Mint, doneAnim), orbColor, orbColor.copy(alpha = 0.0f)),
                            center = Offset(c.x - orbR * 0.25f, c.y - orbR * 0.3f), radius = orbR * 1.6f,
                        ),
                        radius = orbR * (if (prog.done) 1f else breathe), center = c,
                    )
                    // glass highlight
                    drawOval(
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), startY = c.y - orbR, endY = c.y),
                        topLeft = Offset(c.x - orbR * 0.55f, c.y - orbR * 0.9f), size = Size(orbR * 1.1f, orbR * 0.75f),
                    )
                }

                // orbiting bank logos
                val codes = prog.bankCodes.take(6)
                codes.forEachIndexed { i, (code, color) -> key(code) {
                    val ang = Math.toRadians((orbit + i * (360.0 / codes.size.coerceAtLeast(1))))
                    val rad = 128f
                    var shown by remember(code) { mutableStateOf(false) }
                    LaunchedEffect(code) { shown = true }
                    val sc by animateFloatAsState(if (shown) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 300f), label = "logo$code")
                    Box(Modifier.offset(x = (rad * cos(ang)).toFloat().dp, y = (rad * sin(ang)).toFloat().dp).scale(sc)) {
                        Box(Modifier.size(42.dp).clip(Squircle).background(Color.White).padding(2.dp)) { BankLogo(code, color, 38.dp) }
                    }
                } }

                // centre content
                AnimatedContent(targetState = prog.done, transitionSpec = { (scaleIn(spring(dampingRatio = 0.5f)) + fadeIn()) togetherWith fadeOut() }, label = "centre") { done ->
                    if (done) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(64.dp))
                    else Text("${(fraction * 100).toInt()}%", color = Color(0xFF1B1446), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            Spacer(Modifier.height(10.dp))
            AnimatedContent(targetState = prog.done, transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) }, label = "title") { done ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (done) "Your money, all sorted" else "Reading your bank messages",
                        color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (done) "$txns transactions · ${prog.bankCodes.size.coerceAtLeast(prog.banks.size)} banks · $auto auto-debits"
                        else "%,d of %,d messages".format(scanned, prog.total.coerceAtLeast(scanned)),
                        color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // ---- stage checklist ----
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.07f)).padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Stage(Icons.Filled.Sms, "Reading messages", "%,d".format(scanned), fraction, 0.0f, prog.done)
                Stage(Icons.Filled.AccountBalance, "Finding banks", "${prog.bankCodes.size}", fraction, 0.25f, prog.done)
                Stage(Icons.Filled.EventRepeat, "Detecting auto-debits", "$auto", fraction, 0.5f, prog.done)
                Stage(Icons.Filled.Shield, "Checking for fraud", "$fraud", fraction, 0.75f, prog.done)
            }

            Spacer(Modifier.weight(1f))

            // live ticker
            AnimatedContent(
                targetState = if (prog.done) "" else prog.lastSender,
                transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) },
                label = "ticker",
            ) { sender ->
                Text(
                    if (sender.isEmpty()) "🔒 Processed only on your phone" else "Now reading · $sender",
                    color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun Stage(icon: ImageVector, label: String, value: String, fraction: Float, startsAt: Float, done: Boolean) {
    val active = fraction >= startsAt
    val complete = done || fraction >= startsAt + 0.25f
    val alpha by animateFloatAsState(if (active) 1f else 0.35f, tween(400), label = "a")
    val inf = rememberInfiniteTransition(label = "stage")
    val pulse by inf.animateFloat(0.4f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "p")
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(
                when {
                    complete -> Mint
                    active -> Cyan.copy(alpha = 0.25f + 0.35f * pulse)
                    else -> Color.White.copy(alpha = 0.10f)
                }
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (complete) Icons.Filled.Check else icon, null, tint = Color.White.copy(alpha = alpha), modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(label, color = Color.White.copy(alpha = alpha), fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        AnimatedVisibility(active, enter = fadeIn()) {
            Text(value, color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
